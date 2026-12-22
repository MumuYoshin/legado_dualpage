package io.legado.app.ui.book.changesource

/**
 * Pure UI state & filter helper for the Expressive ChangeBookSource overlay.
 */
data class ChangeSourceCandidate(
    val id: String,
    val origin: String,
    val originName: String,
    val latestChapterTitle: String,
    val chapterCount: Int = 0,
    val respondTimeMs: Long = 0L,
    val isCurrentSource: Boolean = false,
)

data class ChangeBookSourceExpressiveState(
    val bookName: String = "",
    val author: String = "",
    val query: String = "",
    val selectedGroup: String = "",
    val groups: List<String> = emptyList(),
    val candidates: List<ChangeSourceCandidate> = emptyList(),
    val isSearching: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    val filteredCandidates: List<ChangeSourceCandidate>
        get() {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return candidates
            return candidates.filter { item ->
                item.originName.contains(trimmed, ignoreCase = true) ||
                    item.latestChapterTitle.contains(trimmed, ignoreCase = true)
            }
        }
}
