package de.mm20.launcher2.searchactions.builders

import android.content.Context
import android.content.Intent
import de.mm20.launcher2.searchactions.CustomIntentTarget
import de.mm20.launcher2.searchactions.SearchActionMatchMode
import de.mm20.launcher2.searchactions.SearchActionQueryMatcher
import de.mm20.launcher2.searchactions.TextClassificationResult
import de.mm20.launcher2.searchactions.actions.CustomIntentAction
import de.mm20.launcher2.searchactions.actions.SearchAction
import de.mm20.launcher2.searchactions.actions.SearchActionIcon

data class CustomIntentActionBuilder(
    override val label: String,
    /**
     * The extra of the intent to put the query in. If null, the query will be passed in the data URI.
     */
    val queryKey: String?,
    val queryTemplate: String? = null,
    val baseIntent: Intent,
    override val icon: SearchActionIcon = SearchActionIcon.Custom,
    override val iconColor: Int = 1,
    override val customIcon: String? = null,
    val queryRegex: String? = null,
    val queryMatchMode: SearchActionMatchMode = SearchActionMatchMode.Entire,
    val target: CustomIntentTarget = CustomIntentTarget.Activity,
) : CustomizableSearchActionBuilder {
    override val key: String
        get() = buildString {
            append("intent://").append(baseIntent.toUri(0))
            if (target == CustomIntentTarget.Service) {
                append("|target=1")
            }
            if (!queryRegex.isNullOrBlank()) {
                append("|regex=").append(queryRegex)
                append("|mode=").append(queryMatchMode.toInt())
            }
        }

    override fun build(context: Context, classifiedQuery: TextClassificationResult): SearchAction? {
        val query = classifiedQuery.text
        val hasRegex = !queryRegex.isNullOrBlank()
        val match = SearchActionQueryMatcher.match(query, queryRegex, queryMatchMode)
        if (hasRegex && match == null) return null

        val resolvedQuery = if (queryTemplate.isNullOrBlank()) {
            query
        } else {
            SearchActionQueryMatcher.resolve(queryTemplate, query, match) ?: return null
        }

        return CustomIntentAction(
            label,
            resolvedQuery,
            queryKey,
            null,
            baseIntent,
            icon,
            iconColor,
            customIcon,
            target,
        )
    }
}
