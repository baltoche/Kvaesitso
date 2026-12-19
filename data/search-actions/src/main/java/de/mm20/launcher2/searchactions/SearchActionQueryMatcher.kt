package de.mm20.launcher2.searchactions

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

enum class SearchActionMatchMode {
    Entire,
    Partial;

    fun toInt(): Int = when (this) {
        Entire -> 0
        Partial -> 1
    }

    companion object {
        fun fromInt(value: Int?): SearchActionMatchMode = when (value) {
            1 -> Partial
            else -> Entire
        }
    }
}

data class SearchActionQueryMatch internal constructor(
    val value: String,
    private val groups: List<String?>,
) {
    val groupCount: Int
        get() = groups.size - 1

    fun group(index: Int): String? = groups.getOrNull(index)
}

object SearchActionQueryMatcher {
    private val placeholderRegex = Regex("\\$\\{(1|g(\\d+))\\}")
    private val groupPlaceholderRegex = Regex("\\$\\{g(\\d+)\\}")

    fun match(
        query: String,
        pattern: String?,
        mode: SearchActionMatchMode,
    ): SearchActionQueryMatch? {
        if (pattern.isNullOrBlank()) return null

        val compiled = compile(pattern) ?: return null
        val matcher = compiled.matcher(query)
        val matched = when (mode) {
            SearchActionMatchMode.Entire -> matcher.matches()
            SearchActionMatchMode.Partial -> matcher.find()
        }
        if (!matched) return null

        val groups = (0..matcher.groupCount()).map { matcher.group(it) }
        return SearchActionQueryMatch(matcher.group(0) ?: "", groups)
    }

    fun isValid(pattern: String?, template: String?): Boolean {
        val compiled = if (pattern.isNullOrBlank()) {
            null
        } else {
            compile(pattern) ?: return false
        }

        val groupIndexes = groupPlaceholderRegex.findAll(template.orEmpty())
            .map { it.groupValues[1].toIntOrNull() }
            .toList()
        if (groupIndexes.any { it == null }) return false
        if (groupIndexes.isEmpty()) return true
        if (compiled == null) return false

        val groupCount = compiled.matcher("").groupCount()
        return groupIndexes.all { it != null && it <= groupCount }
    }

    fun hasGroupPlaceholders(template: String): Boolean =
        groupPlaceholderRegex.containsMatchIn(template)

    fun resolve(
        template: String,
        query: String,
        match: SearchActionQueryMatch?,
        transform: (String) -> String = { it },
    ): String? {
        var valid = true
        val resolved = placeholderRegex.replace(template) { placeholder ->
            val token = placeholder.groupValues[1]
            if (token == "1") {
                transform(query)
            } else {
                val index = token.substring(1).toIntOrNull()
                if (index == null || match == null || index > match.groupCount) {
                    valid = false
                    ""
                } else {
                    transform(match.group(index) ?: "")
                }
            }
        }
        return if (valid) resolved else null
    }

    private fun compile(pattern: String): Pattern? = try {
        Pattern.compile(pattern)
    } catch (_: PatternSyntaxException) {
        null
    }
}
