package dev.quiet.tv

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore

val Context.store by preferencesDataStore("home")

data class Home(
    val library: Library,
    val clock24: Boolean = true,
    val wallpaper: Int = 0,
    val motion: Int = 0,
    val scale: Int = 8,
    val performance: Boolean = false
)

private val pins = stringPreferencesKey("pins")
private val favorites = stringPreferencesKey("favorites")
private val hidden = stringSetPreferencesKey("hidden")
private val clock = booleanPreferencesKey("clock")
private val wallpaperKey = intPreferencesKey("wallpaper")
private val motion = intPreferencesKey("motion")
private val scale = intPreferencesKey("scale")
private val performance = booleanPreferencesKey("performance")

fun Preferences.home(defaultPins: List<String>): Home {
    fun ids(key: Preferences.Key<String>) = this[key]?.split(',')?.filter(String::isNotEmpty)
    return Home(
        Library(ids(pins) ?: defaultPins, ids(favorites).orEmpty(), this[hidden].orEmpty()),
        this[clock] ?: true, this[wallpaperKey] ?: 0, this[motion] ?: 0,
        this[scale] ?: 8, this[performance] ?: false
    )
}

suspend fun Context.save(home: Home) {
    store.edit {
        it[pins] = home.library.pins.joinToString(",")
        it[favorites] = home.library.favorites.joinToString(",")
        it[hidden] = home.library.hidden
        it[clock] = home.clock24
        it[wallpaperKey] = home.wallpaper
        it[motion] = home.motion
        it[scale] = home.scale
        it[performance] = home.performance
    }
}
