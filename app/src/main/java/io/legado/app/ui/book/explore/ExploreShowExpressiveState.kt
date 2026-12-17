package io.legado.app.ui.book.explore

import io.legado.app.data.entities.SearchBook

internal enum class ExploreShowOverlayType {
    None,
    Categories,
    Options,
}

internal enum class ExploreShowBackAction {
    DismissOverlay,
    Exit,
}

internal data class ExploreShowBookUiItem(
    val id: String,
    val name: String,
    val author: String,
    val bookUrl: String,
    val coverUrl: String?,
    val sourceOrigin: String,
    val latestChapter: String?,
    val intro: String?,
    val kinds: List<String>,
    val isInBookshelf: Boolean,
    val hasReadRecord: Boolean,
    val rawBook: SearchBook,
)

internal data class ExploreShowExpressiveUiState(
    val title: String = "",
    val books: List<ExploreShowBookUiItem> = emptyList(),
    val isLoading: Boolean = false,
    val hasMore: Boolean = true,
    val currentPage: Int = 1,
    val firstPage: Int = 1,
    val errorMessage: String? = null,
    val categories: List<ExploreCategory> = emptyList(),
    val selectedCategory: ExploreCategory? = null,
    val isDiscoveryEntry: Boolean = false,
    val showExploreCategories: Boolean = false,
    val showReadRecord: Boolean = true,
    val addBooksBusy: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

internal fun resolveExploreShowBackAction(
    activeOverlay: ExploreShowOverlayType,
): ExploreShowBackAction =
    if (activeOverlay != ExploreShowOverlayType.None) {
        ExploreShowBackAction.DismissOverlay
    } else {
        ExploreShowBackAction.Exit
    }

internal fun mapExploreBookToUiItem(
    book: SearchBook,
    trimmedIntro: String?,
    isInBookshelf: Boolean,
    hasReadRecord: Boolean,
): ExploreShowBookUiItem = ExploreShowBookUiItem(
    id = "${book.bookUrl}\u0000${book.name}",
    name = book.name,
    author = book.author,
    bookUrl = book.bookUrl,
    coverUrl = book.coverUrl,
    sourceOrigin = book.origin,
    latestChapter = book.latestChapterTitle?.takeIf { it.isNotBlank() },
    intro = trimmedIntro?.takeIf { it.isNotBlank() },
    kinds = book.getKindList().take(3),
    isInBookshelf = isInBookshelf,
    hasReadRecord = hasReadRecord,
    rawBook = book,
)
