package io.legado.app.ui.book.searchContent

internal enum class ContentSearchBackAction {
    StopSearch,
    Exit,
}

internal data class SearchContentExpressiveUiState(
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val statusMessage: String? = null,
    val isSearching: Boolean = false,
    val replaceEnabled: Boolean = true,
    val regexEnabled: Boolean = false,
    val scope: ContentSearchScope = ContentSearchScope.ALL,
    val initialScrollIndex: Int = 0,
    val isDarkTheme: Boolean = false,
    val isLeftHanded: Boolean = false,
)

internal fun resolveContentSearchBackAction(isSearching: Boolean): ContentSearchBackAction =
    if (isSearching) ContentSearchBackAction.StopSearch else ContentSearchBackAction.Exit

/**
 * Finds the highlighted match range inside [resultText] for Compose [AnnotatedString] rendering,
 * mirroring the 20-character context-window offset used by [SearchResult.getHtmlCompat].
 */
internal fun findContentMatchRange(
    resultText: String,
    query: String,
    isRegex: Boolean,
): IntRange? {
    if (query.isBlank() || resultText.isEmpty()) return null
    val preferredStart = if (resultText.length > 20) 20 else 0
    return if (isRegex) {
        runCatching {
            val regex = Regex(query)
            (regex.find(resultText, preferredStart) ?: regex.find(resultText))
                ?.range
                ?.takeIf { !it.isEmpty() }
        }.getOrNull()
    } else {
        val index = resultText.indexOf(query, startIndex = preferredStart)
            .takeIf { it >= 0 }
            ?: resultText.indexOf(query)
        if (index >= 0) index until (index + query.length) else null
    }
}
