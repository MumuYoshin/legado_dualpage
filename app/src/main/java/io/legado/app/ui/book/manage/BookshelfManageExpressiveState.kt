package io.legado.app.ui.book.manage

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup

internal enum class ManageOverlayType {
    None,
    BatchActions,
    GroupsAndOptions,
}

internal enum class ManageBackAction {
    DismissOverlay,
    ClearSelection,
    ClearSearch,
    Exit,
}

internal data class BookshelfManageExpressiveUiState(
    val groupId: Long = -1L,
    val groupName: String = "",
    val groups: List<BookGroup> = emptyList(),
    val searchQuery: String = "",
    val books: List<Book> = emptyList(),
    val selectedUrls: Set<String> = emptySet(),
    val openBookInfoByClickTitle: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

internal fun resolveManageBackAction(
    activeOverlay: ManageOverlayType,
    selectedCount: Int,
    searchQuery: String,
): ManageBackAction = when {
    activeOverlay != ManageOverlayType.None -> ManageBackAction.DismissOverlay
    selectedCount > 0 -> ManageBackAction.ClearSelection
    searchQuery.isNotBlank() -> ManageBackAction.ClearSearch
    else -> ManageBackAction.Exit
}

internal fun toggleManageSelection(
    current: Set<String>,
    bookUrl: String,
): Set<String> = if (bookUrl in current) current - bookUrl else current + bookUrl

internal fun toggleManageSelectAll(
    current: Set<String>,
    visibleUrls: List<String>,
): Set<String> {
    if (visibleUrls.isEmpty()) return emptySet()
    val visibleSet = visibleUrls.toSet()
    return if (current.containsAll(visibleSet)) {
        current - visibleSet
    } else {
        current + visibleSet
    }
}

internal fun invertManageSelection(
    current: Set<String>,
    visibleUrls: List<String>,
): Set<String> {
    val visibleSet = visibleUrls.toSet()
    val unselectedVisible = visibleSet - current
    val keptHidden = current - visibleSet
    return keptHidden + unselectedVisible
}

/**
 * Checks all visible items between the first and last currently selected visible item
 * (matching legacy `BookAdapter.checkSelectedInterval`).
 */
internal fun selectIntervalBetweenChecked(
    current: Set<String>,
    visibleUrls: List<String>,
): Set<String> {
    val firstIndex = visibleUrls.indexOfFirst { it in current }
    val lastIndex = visibleUrls.indexOfLast { it in current }
    if (firstIndex < 0 || lastIndex <= firstIndex) return current
    return current + visibleUrls.subList(firstIndex, lastIndex + 1)
}
