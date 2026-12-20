package dev.quiet.tv

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.*
import android.os.Bundle
import android.provider.Settings
import android.text.*
import android.view.*
import android.view.ViewGroup.LayoutParams.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.io.IOException

class HomeActivity : Activity() {
    private enum class Page { HOME, ALL, SEARCH, SETTINGS }
    private val scope = MainScope()
    private val artScope = MainScope()
    private val artwork by lazy { Artwork(this) }
    private val font by lazy { Typeface.createFromAsset(assets, "InterVariable.ttf") }
    private val network by lazy { getSystemService(ConnectivityManager::class.java)!! }
    private var networkLabel: TextView? = null
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) = refreshNetwork()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = refreshNetwork()
    }
    private var home = Home(Library())
    private var apps = emptyList<App>()
    private var loaded = false
    private var refresh: Job? = null
    private var page = Page.HOME
    private var previousKey: String? = null
    private var query = ""
    private lateinit var ui: Views
    private lateinit var body: LinearLayout
    private val rows = mutableListOf<List<View>>()
    private var menu: AlertDialog? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.decorView
        window.insetsControllerCompat()
        setContentView(TextView(this).apply {
            text = "Quiet TV"
            gravity = Gravity.CENTER
            textSize = 24f
        })
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(0) { back() }
        }
    }

    private fun Window.insetsControllerCompat() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            insetsController?.hide(WindowInsets.Type.systemBars())
        } else decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN
    }

    override fun onStart() {
        super.onStart()
        network.registerDefaultNetworkCallback(callback)
        refreshNetwork()
    }

    override fun onResume() {
        super.onResume()
        refresh?.cancel()
        refresh = scope.launch {
            val found = withContext(Dispatchers.IO) { installed() }
            if (!loaded) {
                val prefs = try { store.data.first() } catch (_: IOException) {
                    message("Cannot read settings")
                    emptyPreferences()
                }
                home = prefs.home(found.take(5).map { it.id })
                loaded = true
            } else if (apps == found) return@launch
            apps = found
            render(currentFocus?.tag as? String)
            window.decorView.post { reportFullyDrawn() }
        }
    }

    override fun onStop() {
        network.unregisterNetworkCallback(callback)
        super.onStop()
    }

    override fun onDestroy() {
        menu?.dismiss()
        scope.cancel()
        artScope.cancel()
        super.onDestroy()
    }

    private fun refreshNetwork() {
        runOnUiThread {
            val caps = network.getNetworkCapabilities(network.activeNetwork)
            networkLabel?.text = when {
                caps == null -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                else -> "Connected"
            }
        }
    }

    private fun message(value: String) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

    private fun update(next: Home) {
        home = next
        render(currentFocus?.tag as? String)
        scope.launch {
            try { save(next) } catch (_: IOException) { message("Changes could not be saved") }
        }
    }

    private fun open(target: Page) {
        previousKey = currentFocus?.tag as? String
        page = target
        query = ""
        render()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        menu?.dismiss()
        if (page != Page.HOME) back()
    }

    override fun onBackPressed() = back()

    private fun back() {
        if (page != Page.HOME) {
            page = Page.HOME
            render(previousKey)
        } else if (!intent.hasCategory(Intent.CATEGORY_HOME)) finish()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code == KeyEvent.KEYCODE_VOICE_ASSIST || code == KeyEvent.KEYCODE_ASSIST) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                if (!launch(Intent(Intent.ACTION_VOICE_COMMAND)) && !launch(Intent(Intent.ACTION_ASSIST)))
                    message("No assistant available")
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            val view = currentFocus
            val r = rows.indexOfFirst { view in it }
            if (r >= 0) {
                val c = rows[r].indexOf(view)
                when (code) {
                    KeyEvent.KEYCODE_DPAD_UP -> return focus(r - 1, c)
                    KeyEvent.KEYCODE_DPAD_DOWN -> return focus(r + 1, c)
                    KeyEvent.KEYCODE_DPAD_LEFT -> if (view !is EditText) return focus(r, c - 1)
                    KeyEvent.KEYCODE_DPAD_RIGHT -> if (view !is EditText) return focus(r, c + 1)
                    KeyEvent.KEYCODE_MENU -> if (view!!.isLongClickable) return view.performLongClick()
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun focus(r: Int, c: Int): Boolean {
        val row = rows.getOrNull(r) ?: return true
        row[c.coerceIn(row.indices)].requestFocus()
        return true
    }

    private fun launch(intent: Intent): Boolean {
        return try {
            startActivity(intent)
            true
        } catch (_: android.content.ActivityNotFoundException) { false }
        catch (_: SecurityException) { false }
    }

    private fun render(key: String? = null) {
        rows.clear()
        artScope.coroutineContext.cancelChildren()
        networkLabel = null
        ui = Views(this, home, font)
        val root = ui.line(true).apply {
            background = ui.background()
            setPadding(dp(44), dp(26), dp(44), dp(18))
        }
        body = ui.line(true)
        when (page) {
            Page.HOME -> {
                header(root)
                val byId = apps.associateBy { it.id }
                val pins = home.library.pins.mapNotNull(byId::get)
                val favorites = home.library.favorites.mapNotNull(byId::get)
                heading("Pinned")
                if (pins.isEmpty()) body.addView(ui.text("Hold Select on an app in All Apps to pin it here."))
                else shelf(pins, "pin")
                if (favorites.isNotEmpty()) {
                    heading("Favorites")
                    shelf(favorites, "fav")
                }
            }
            Page.ALL -> {
                root.addView(ui.text("All Apps", 26))
                grid(apps)
            }
            Page.SEARCH -> searchBox(root)
            Page.SETTINGS -> {
                root.addView(ui.text("Settings", 26))
                settings()
            }
        }
        root.addView(ScrollView(this).apply {
            isFocusable = false
            isSmoothScrollingEnabled = ui.animate
            isVerticalScrollBarEnabled = false
            addView(body, MATCH_PARENT, WRAP_CONTENT)
        }, MATCH_PARENT, MATCH_PARENT)
        setContentView(root)
        val target = rows.flatten().firstOrNull { it.tag == key }
            ?: rows.getOrNull(if (page == Page.HOME && rows.size > 1) 1 else 0)?.firstOrNull()
        target?.requestFocusFromTouch()
    }

    private fun header(root: LinearLayout) {
        val bar = ui.line()
        val controls = listOf(
            ui.button("All Apps") { open(Page.ALL) },
            ui.button("Search") { open(Page.SEARCH) },
            ui.button("Settings") { open(Page.SETTINGS) }
        )
        controls.forEach {
            bar.addView(it, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                marginEnd = dp(10)
            })
        }
        rows.add(controls)
        networkLabel = ui.text("", 14).apply { gravity = Gravity.END; setTextColor(ui.accent) }
        bar.addView(networkLabel, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        refreshNetwork()
        val pattern = if (home.clock24) "HH:mm" else "h:mm a"
        bar.addView(TextClock(this).apply {
            format12Hour = pattern
            format24Hour = pattern
            typeface = font
            setTextColor(ui.ink)
            textSize = 21f
            setPadding(dp(22), 0, 0, 0)
        })
        root.addView(bar, MATCH_PARENT, WRAP_CONTENT)
    }

    private fun heading(title: String) {
        body.addView(ui.text(title, 21).apply { setPadding(dp(8), dp(26), 0, dp(4)) })
    }

    private fun shelf(items: List<App>, prefix: String) {
        val line = ui.line()
        rows.add(items.map { app ->
            tile(app, prefix).also { line.addView(it, ui.width, WRAP_CONTENT) }
        })
        body.addView(HorizontalScrollView(this).apply {
            isFocusable = false
            isHorizontalScrollBarEnabled = false
            isSmoothScrollingEnabled = ui.animate
            addView(line)
        }, MATCH_PARENT, WRAP_CONTENT)
    }

    private fun tile(app: App, prefix: String) =
        ui.tile(app, "$prefix/${app.id}", app.id in home.library.hidden) {
            artwork.bind(artScope, it, app, ui.width, ui.height)
        }.apply {
            setOnClickListener {
                val intent = Intent(Intent.ACTION_MAIN)
                    .setClassName(app.id, app.activity)
                    .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                if (!launch(intent)) message("App unavailable")
            }
            setOnLongClickListener { options(app); true }
        }


    private fun grid(items: List<App>) {
        body.removeAllViews()
        artScope.coroutineContext.cancelChildren()
        if (page == Page.SEARCH) while (rows.size > 1) rows.removeAt(rows.lastIndex)
        if (items.isEmpty()) heading(if (page == Page.ALL) "No TV apps installed" else "No matches")
        items.chunked(5).forEach { group ->
            val line = ui.line()
            rows.add(group.map { app ->
                tile(app, "grid").also { line.addView(it, ui.width, WRAP_CONTENT) }
            })
            body.addView(line)
        }
    }

    private fun searchBox(root: LinearLayout) {
        val field = EditText(this).apply {
            tag = "query"
            hint = "Search apps"
            typeface = font
            setTextColor(ui.ink)
            setHintTextColor(ui.ink)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setText(query)
            setSelection(length())
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    query = s.toString()
                    results()
                }
            })
            setOnEditorActionListener { _, _, _ ->
                getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(windowToken, 0)
                focus(1, 0)
            }
        }
        rows.add(listOf(field))
        root.addView(field, MATCH_PARENT, WRAP_CONTENT)
        results()
    }

    private fun results() = grid(search(apps.filterNot { it.id in home.library.hidden }, query))

    private fun settings() {
        fun option(name: String, value: String, change: () -> Home) {
            val button = ui.button("$name    ·    $value", name) { update(change()) }
            body.addView(button, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)).apply {
                topMargin = dp(12)
            })
            rows.add(listOf(button))
        }
        option("Clock", if (home.clock24) "24 hour" else "12 hour") { home.copy(clock24 = !home.clock24) }
        option("Wallpaper", listOf("Charcoal", "Dusk", "Light")[home.wallpaper]) {
            home.copy(wallpaper = (home.wallpaper + 1) % 3)
        }
        option("Motion", listOf("Full", "Reduced", "Off")[home.motion]) {
            home.copy(motion = (home.motion + 1) % 3)
        }
        option("Focus scale", "+${home.scale}%") {
            home.copy(scale = when (home.scale) { 0 -> 4; 4 -> 8; 8 -> 10; else -> 0 })
        }
        option("Performance mode", if (home.performance) "On" else "Off") {
            home.copy(performance = !home.performance)
        }
        val system = ui.button("Device settings") {
            if (!launch(Intent(Settings.ACTION_SETTINGS))) message("Settings unavailable")
        }
        body.addView(system, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)).apply { topMargin = dp(12) })
        rows.add(listOf(system))
    }

    private fun options(app: App) {
        val lib = home.library
        val id = app.id
        val actions = linkedMapOf<String, () -> Unit>()
        fun change(label: String, value: Library) {
            actions[label] = { update(home.copy(library = value)) }
        }
        if (id in lib.pins) change("Unpin", lib.unpin(id)) else change("Pin", lib.pin(id))
        change(if (id in lib.favorites) "Remove from Favorites" else "Add to Favorites", lib.favorite(id))
        fun moves(name: String, ids: List<String>, favorite: Boolean) {
            val visible = ids.filter { item -> apps.any { it.id == item } }
            val index = visible.indexOf(id)
            if (index < 0) return
            visible.getOrNull(index - 1)?.let { change("Move left in $name", lib.move(id, it, favorite)) }
            visible.getOrNull(index + 1)?.let { change("Move right in $name", lib.move(id, it, favorite)) }
        }
        moves("Pinned", lib.pins, false)
        moves("Favorites", lib.favorites, true)
        if (id in lib.hidden) change("Unhide", lib.show(id)) else change("Hide", lib.hide(id))
        actions["Uninstall"] = {
            if (!launch(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", id, null))))
                message("Uninstall unavailable")
        }
        menu = AlertDialog.Builder(this).setTitle(app.name)
            .setItems(actions.keys.toTypedArray()) { _, index -> actions.values.elementAt(index)() }
            .show()
    }
}
