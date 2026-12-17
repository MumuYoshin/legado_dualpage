package io.legado.app.ui.book.cache

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup

internal enum class CacheOverlayType {
    None,
    Groups,
    Options,
}

internal enum class CacheBackAction {
    DismissOverlay,
    ClearSelection,
    Exit,
}

internal data class CacheBookUiItem(
    val bookUrl: String,
    val name: String,
    val author: String,
    val coverUrl: String?,
    val origin: String,
    val isLocal: Boolean,
    val isLoadingCacheCount: Boolean,
    val cachedCount: Int,
    val totalChapters: Int,
    val isDownloading: Boolean,
    val book: Book,
) {
    val progressFraction: Float
        get() = computeCacheProgress(cachedCount, totalChapters, isLocal)
}

internal data class CacheExpressiveUiState(
    val groupName: String = "",
    val groupId: Long = -1L,
    val groups: List<BookGroup> = emptyList(),
    val books: List<CacheBookUiItem> = emptyList(),
    val selectedUrls: Set<String> = emptySet(),
    val isDownloadingAny: Boolean = false,
    val exportTypeLabel: String = "txt",
    val exportCharset: String = "UTF-8",
    val exportUseReplace: Boolean = true,
    val enableCustomExport: Boolean = false,
    val exportNoChapterName: Boolean = false,
    val exportToWebDav: Boolean = false,
    val exportPictureFile: Boolean = false,
    val parallelExportBook: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

internal fun computeCacheProgress(
    cachedCount: Int,
    totalChapters: Int,
    isLocal: Boolean,
): Float {
    if (isLocal) return 1f
    if (totalChapters <= 0) return 0f
    return (cachedCount.toFloat() / totalChapters.toFloat()).coerceIn(0f, 1f)
}

internal fun resolveCacheBackAction(
    activeOverlay: CacheOverlayType,
    selectedCount: Int,
): CacheBackAction = when {
    activeOverlay != CacheOverlayType.None -> CacheBackAction.DismissOverlay
    selectedCount > 0 -> CacheBackAction.ClearSelection
    else -> CacheBackAction.Exit
}

internal fun toggleCacheSelection(
    current: Set<String>,
    bookUrl: String,
): Set<String> = if (bookUrl in current) current - bookUrl else current + bookUrl

internal fun toggleSelectAllCache(
    current: Set<String>,
    allUrls: List<String>,
): Set<String> {
    if (allUrls.isEmpty()) return emptySet()
    val allSet = allUrls.toSet()
    return if (current.size >= allSet.size && current.containsAll(allSet)) {
        emptySet()
    } else {
        allSet
    }
}
