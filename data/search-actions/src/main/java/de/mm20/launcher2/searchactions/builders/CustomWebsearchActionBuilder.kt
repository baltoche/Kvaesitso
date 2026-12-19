package de.mm20.launcher2.searchactions.builders

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import de.mm20.launcher2.searchactions.SearchActionMatchMode
import de.mm20.launcher2.searchactions.SearchActionQueryMatcher
import de.mm20.launcher2.searchactions.TextClassificationResult
import de.mm20.launcher2.searchactions.actions.OpenUrlAction
import de.mm20.launcher2.searchactions.actions.SearchAction
import de.mm20.launcher2.searchactions.actions.SearchActionIcon
import java.net.URLEncoder

data class CustomWebsearchActionBuilder(
    override val label: String,
    val urlTemplate: String,
    override val icon: SearchActionIcon = SearchActionIcon.Search,
    override val iconColor: Int = 0,
    override val customIcon: String? = null,
    val encoding: QueryEncoding = QueryEncoding.UrlEncode,
    val queryRegex: String? = null,
    val queryMatchMode: SearchActionMatchMode = SearchActionMatchMode.Entire,
) : CustomizableSearchActionBuilder {

    override val key: String
        get() = buildString {
            append("web://").append(urlTemplate)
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

        val url = SearchActionQueryMatcher.resolve(
            urlTemplate,
            query,
            match,
        ) { encodeQuery(it, encoding) } ?: return null

        return OpenUrlAction(
            label = label,
            url = url.toUri(),
            icon = icon,
            customIcon = customIcon,
            iconColor = iconColor,
        )
    }


    private fun encodeQuery(query: String, encoding: QueryEncoding): String {
        return when (encoding) {
            QueryEncoding.UrlEncode -> Uri.encode(query)
            QueryEncoding.FormData -> URLEncoder.encode(query, "UTF-8")
            QueryEncoding.None -> query
        }
    }

    enum class QueryEncoding {
        UrlEncode,
        FormData,
        None;

        fun toInt(): Int {
            return when (this) {
                UrlEncode -> 0
                FormData -> 1
                None -> 2
            }
        }

        companion object {
            fun fromInt(value: Int?): QueryEncoding {
                return when (value) {
                    1 -> FormData
                    2 -> None
                    else -> UrlEncode
                }
            }
        }
    }
}
