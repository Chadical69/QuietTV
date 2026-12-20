package dev.quiet.tv

import org.junit.Test

class LibraryTest {
    @Test fun sortsAndPrioritizesPrefixes() {
        val apps = listOf(App("z", "Z TV"), App("a", "alpha"), App("t", "tv Guide"))
        check(search(apps, "").map { it.id } == listOf("a", "t", "z"))
        check(search(apps, " TV ").map { it.id } == listOf("t", "z"))
    }

    @Test fun pinsAreUniqueAndOrdered() {
        val row = Library().pin("a").pin("b").pin("a")
        check(row.pins == listOf("a", "b"))
        check(row.move("b", "a", false).pins == listOf("b", "a"))
        check(row.move("a", "missing", false) == row)
        check(row.unpin("a").pins == listOf("b"))
    }

    @Test fun hidingClearsBothRowsAndPinningRestoresVisibility() {
        val hidden = Library().pin("a").favorite("a").hide("a")
        check(hidden == Library(hidden = setOf("a")))
        check(hidden.show("a") == Library())
        check(hidden.pin("a") == Library(listOf("a")))
    }
}
