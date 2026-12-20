package de.mm20.launcher2.ui.settings.searchactions

import de.mm20.launcher2.searchactions.builders.CustomWebsearchActionBuilder
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchActionListTest {

    @Test
    fun replacingActionWithChangedKeyIsIdempotent() {
        val other = CustomWebsearchActionBuilder(
            label = "Other",
            urlTemplate = "https://example.org/?q=\${1}",
        )
        val old = CustomWebsearchActionBuilder(
            label = "SSH",
            urlTemplate = "https://example.com/?q=\${1}",
        )
        val new = old.copy(queryRegex = "^ssh\\s+(.+)$")

        val once = replaceAction(listOf(other, old), old, new)
        val twice = replaceAction(once, old, new)

        assertEquals(listOf(other, new), once)
        assertEquals(once, twice)
    }

    @Test
    fun replacingActionDeduplicatesOldAndNewKeys() {
        val old = CustomWebsearchActionBuilder(
            label = "SSH",
            urlTemplate = "https://example.com/?q=\${1}",
        )
        val new = old.copy(queryRegex = "^ssh\\s+(.+)$")

        val result = replaceAction(listOf(old, new), old, new)

        assertEquals(listOf(new), result)
    }
}
