package dev.quiet.tv

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.util.LruCache
import android.widget.ImageView
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

fun Context.installed(): List<App> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
    val apps = packageManager.queryIntentActivities(intent, 0)
        .filter { it.activityInfo.packageName != packageName }
        .distinctBy { it.activityInfo.packageName }
        .mapNotNull {
            val id = it.activityInfo.packageName
            try {
                App(id, it.loadLabel(packageManager).toString(), it.activityInfo.name,
                    packageManager.getPackageInfo(id, 0).lastUpdateTime)
            } catch (_: PackageManager.NameNotFoundException) { null }
        }
    return search(apps, "")
}

class Artwork(context: Context) {
    private val pm = context.packageManager
    private val workers = Semaphore(2)
    private val cache = object : LruCache<App, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: App, value: Bitmap) = value.allocationByteCount
    }

    fun bind(scope: CoroutineScope, view: ImageView, app: App, width: Int, height: Int) {
        view.setImageResource(R.drawable.mark)
        val bounds = Rect()
        var job: Job? = null
        fun loadVisible() {
            if (!view.getGlobalVisibleRect(bounds)) {
                job?.cancel()
                job = null
                view.setImageDrawable(null)
            } else if (job == null) {
                job = request(scope, view, app, width, height)
            }
        }
        val scroll = android.view.ViewTreeObserver.OnScrollChangedListener { loadVisible() }
        view.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: android.view.View) {
                v.viewTreeObserver.addOnScrollChangedListener(scroll)
                v.post { if (v.isAttachedToWindow) loadVisible() }
            }
            override fun onViewDetachedFromWindow(v: android.view.View) {
                v.viewTreeObserver.removeOnScrollChangedListener(scroll)
                job?.cancel()
                job = null
            }
        })
    }

    private fun request(scope: CoroutineScope, view: ImageView, app: App, width: Int, height: Int) =
        scope.launch {
            view.setImageResource(R.drawable.mark)
            val bitmap = cache.get(app) ?: withContext(Dispatchers.IO) {
                workers.withPermit {
                    try {
                        load(app, width, height)?.also { cache.put(app, it) }
                    } catch (_: PackageManager.NameNotFoundException) { null }
                    catch (_: RuntimeException) { null } // Broken or disappearing package resources.
                    catch (_: java.io.IOException) { null }
                }
            }
            if (bitmap != null) view.setImageBitmap(bitmap)
        }

    private fun load(app: App, width: Int, height: Int): Bitmap? {
        val info = pm.getActivityInfo(android.content.ComponentName(app.id, app.activity), 0)
        val res = pm.getResourcesForApplication(info.applicationInfo)
        val banner = info.banner.takeIf { it != 0 } ?: info.applicationInfo.banner
        val id = banner.takeIf { it != 0 } ?: info.iconResource
        if (id == 0) return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false; inSampleSize = 1 }
        BitmapFactory.decodeResource(res, id, options)
        while (options.outWidth / options.inSampleSize > width * 2 ||
            options.outHeight / options.inSampleSize > height * 2) {
            options.inSampleSize *= 2
        }
        options.inJustDecodeBounds = false
        val source = if (options.outWidth > 0) BitmapFactory.decodeResource(res, id, options) else null
        val drawable = source?.let { android.graphics.drawable.BitmapDrawable(res, it) }
            ?: res.getDrawable(id, null)
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val w = drawable.intrinsicWidth.coerceAtLeast(1)
        val h = drawable.intrinsicHeight.coerceAtLeast(1)
        val factor = if (banner != 0) maxOf(width.toFloat()/w, height.toFloat()/h)
            else height * 0.78f / maxOf(w, h)
        canvas.translate(width/2f, height/2f)
        canvas.scale(factor, factor)
        drawable.setBounds(-w/2, -h/2, w - w/2, h - h/2)
        drawable.draw(canvas)
        return result
    }
}
