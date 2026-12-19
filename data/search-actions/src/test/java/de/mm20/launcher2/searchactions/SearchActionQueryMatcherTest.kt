package de.mm20.launcher2.searchactions

import org.junit.Assert
import org.junit.Test

class SearchActionQueryMatcherTest {

    @Test
    fun emptyPatternDoesNotProduceMatch() {
        Assert.assertNull(SearchActionQueryMatcher.match("todo", null, SearchActionMatchMode.Entire))
        Assert.assertNull(SearchActionQueryMatcher.match("todo", " ", SearchActionMatchMode.Entire))
    }

    @Test
    fun entireModeMatchesWholeQuery() {
        val match = SearchActionQueryMatcher.match(
            "todo write tests",
            "todo\\s+(.+)",
            SearchActionMatchMode.Entire,
        )

        Assert.assertNotNull(match)
        Assert.assertEquals("write tests", match?.group(1))
        Assert.assertNull(
            SearchActionQueryMatcher.match(
                "x todo write tests",
                "todo\\s+(.+)",
                SearchActionMatchMode.Entire,
            )
        )
    }

    @Test
    fun partialModeFindsFirstMatch() {
        val match = SearchActionQueryMatcher.match(
            "todo one todo two",
            "todo\\s+(\\w+)",
            SearchActionMatchMode.Partial,
        )

        Assert.assertNotNull(match)
        Assert.assertEquals("todo one", match?.value)
        Assert.assertEquals("one", match?.group(1))
    }

    @Test
    fun noMatchReturnsNull() {
        Assert.assertNull(
            SearchActionQueryMatcher.match(
                "call bob",
                "todo\\s+(.+)",
                SearchActionMatchMode.Entire,
            )
        )
    }

    @Test
    fun invalidPatternIsRejected() {
        Assert.assertNull(
            SearchActionQueryMatcher.match("todo", "(", SearchActionMatchMode.Entire)
        )
        Assert.assertFalse(SearchActionQueryMatcher.isValid("(", "\${1}"))
    }

    @Test
    fun legacyPlaceholderUsesFullQuery() {
        val query = "todo write tests"
        val match = SearchActionQueryMatcher.match(
            query,
            "todo\\s+(.+)",
            SearchActionMatchMode.Entire,
        )

        val resolved = SearchActionQueryMatcher.resolve(
            "https://example.com?q=\${1}&match=\${g0}&value=\${g1}",
            query,
            match,
        )

        Assert.assertEquals(
            "https://example.com?q=todo write tests&match=todo write tests&value=write tests",
            resolved,
        )
    }

    @Test
    fun multipleGroupsAreResolved() {
        val query = "todo write tests"
        val match = SearchActionQueryMatcher.match(
            query,
            "(\\w+)\\s+(.+)",
            SearchActionMatchMode.Entire,
        )

        val resolved = SearchActionQueryMatcher.resolve(
            "\${g2}:\${g1}:\${g0}",
            query,
            match,
        )

        Assert.assertEquals("write tests:todo:todo write tests", resolved)
    }

    @Test
    fun optionalUnmatchedGroupBecomesEmpty() {
        val match = SearchActionQueryMatcher.match(
            "b",
            "(a)|(b)",
            SearchActionMatchMode.Entire,
        )

        val resolved = SearchActionQueryMatcher.resolve("\${g1}\${g2}", "b", match)

        Assert.assertEquals("b", resolved)
    }

    @Test
    fun missingGroupInvalidatesTemplate() {
        val match = SearchActionQueryMatcher.match("a", "(a)", SearchActionMatchMode.Entire)

        Assert.assertNull(SearchActionQueryMatcher.resolve("\${g2}", "a", match))
        Assert.assertFalse(SearchActionQueryMatcher.isValid("(a)", "\${g2}"))
        Assert.assertTrue(SearchActionQueryMatcher.isValid("(a)", "\${g1}"))
    }

    @Test
    fun groupPlaceholderRequiresPattern() {
        Assert.assertFalse(SearchActionQueryMatcher.isValid(null, "\${g1}"))
        Assert.assertNull(SearchActionQueryMatcher.resolve("\${g1}", "query", null))
        Assert.assertTrue(SearchActionQueryMatcher.isValid(null, "https://example.com?q=\${1}"))
    }

    @Test
    fun resolutionIsSinglePass() {
        val query = "\${g1}"
        val match = SearchActionQueryMatcher.match(query, "(.*)", SearchActionMatchMode.Entire)

        val resolved = SearchActionQueryMatcher.resolve("\${1}|\${g1}", query, match)

        Assert.assertEquals("\${g1}|\${g1}", resolved)
    }

    @Test
    fun matchModeSerializationIsStable() {
        Assert.assertEquals(SearchActionMatchMode.Entire, SearchActionMatchMode.fromInt(0))
        Assert.assertEquals(SearchActionMatchMode.Partial, SearchActionMatchMode.fromInt(1))
        Assert.assertEquals(SearchActionMatchMode.Entire, SearchActionMatchMode.fromInt(null))
        Assert.assertEquals(0, SearchActionMatchMode.Entire.toInt())
        Assert.assertEquals(1, SearchActionMatchMode.Partial.toInt())
    }
}
