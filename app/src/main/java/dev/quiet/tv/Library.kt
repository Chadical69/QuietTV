package dev.quiet.tv

data class App(val id: String, val name: String, val activity: String = "", val updated: Long = 0)

fun search(apps: List<App>, query: String): List<App> {
    val term = query.trim()
    return apps.filter { it.name.contains(term, ignoreCase = true) }.sortedWith(
        compareByDescending<App> { it.name.startsWith(term, ignoreCase = true) }
            .thenBy { it.name.lowercase() }.thenBy { it.id }
    )
}

data class Library(
    val pins: List<String> = emptyList(),
    val favorites: List<String> = emptyList(),
    val hidden: Set<String> = emptySet()
) {
    fun pin(id: String) = copy(pins = (pins + id).distinct(), hidden = hidden - id)
    fun unpin(id: String) = copy(pins = pins - id)
    fun favorite(id: String) = copy(
        favorites = if (id in favorites) favorites - id else favorites + id,
        hidden = hidden - id
    )
    fun hide(id: String) = Library(pins - id, favorites - id, hidden + id)
    fun show(id: String) = copy(hidden = hidden - id)

    fun move(id: String, neighbor: String, inFavorites: Boolean): Library {
        val row = (if (inFavorites) favorites else pins).toMutableList()
        val a = row.indexOf(id)
        val b = row.indexOf(neighbor)
        if (a < 0 || b < 0) return this
        java.util.Collections.swap(row, a, b)
        return if (inFavorites) copy(favorites = row) else copy(pins = row)
    }
}
