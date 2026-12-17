package io.legado.app.ui.main.explore

import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.rule.ExploreKind

internal enum class ExploreOverlayType {
    None,
    Groups,
    SourceActions,
}

internal enum class ExploreBackAction {
    DismissOverlay,
    ClearSearchOrGroup,
    CollapseExpanded,
    PassThrough,
}

internal data class ExploreExpressiveUiState(
    val sources: List<BookSourcePart> = emptyList(),
    val groups: List<String> = emptyList(),
    val searchQuery: String = "",
    val selectedGroup: String? = null,
    val expandedSourceUrl: String? = null,
    val loadingSourceUrl: String? = null,
    val loadedKinds: Map<String, List<ExploreKind>> = emptyMap(),
    val scrollToTopSignal: Int = 0,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

/**
 * Onion-layer back navigation priority for Explore tab (`thumb-first-expressive-ui` Principle 6):
 * 1. Dismiss any open bottom overlay (group picker / source actions).
 * 2. Clear active search query or group filter.
 * 3. Collapse the currently expanded source card.
 * 4. Otherwise allow default navigation.
 */
internal fun resolveExploreBackAction(
    activeOverlay: ExploreOverlayType,
    searchQuery: String,
    selectedGroup: String?,
    expandedSourceUrl: String?,
): ExploreBackAction = when {
    activeOverlay != ExploreOverlayType.None -> ExploreBackAction.DismissOverlay
    searchQuery.isNotBlank() || selectedGroup != null -> ExploreBackAction.ClearSearchOrGroup
    expandedSourceUrl != null -> ExploreBackAction.CollapseExpanded
    else -> ExploreBackAction.PassThrough
}

/**
 * Splits a source's [ExploreKind] list into virtualized rows for `LazyColumn` rendering
 * so sources with hundreds of categories never trigger monolithic layout thrash.
 */
internal fun chunkExploreKindsForRows(
    kinds: List<ExploreKind>,
    columnsPerRow: Int = 3,
): List<List<ExploreKind>> {
    if (kinds.isEmpty()) return emptyList()
    val safeColumns = columnsPerRow.coerceAtLeast(1)
    val rows = mutableListOf<List<ExploreKind>>()
    var currentRow = mutableListOf<ExploreKind>()

    for (kind in kinds) {
        val isHeaderOnly = kind.url.isNullOrBlank()
        val flexBasis = kind.style().layout_flexBasisPercent
        val isFullWidth = isHeaderOnly || flexBasis >= 0.85f
        if (isFullWidth) {
            if (currentRow.isNotEmpty()) {
                rows.add(currentRow)
                currentRow = mutableListOf()
            }
            rows.add(listOf(kind))
        } else {
            currentRow.add(kind)
            if (currentRow.size >= safeColumns) {
                rows.add(currentRow)
                currentRow = mutableListOf()
            }
        }
    }
    if (currentRow.isNotEmpty()) {
        rows.add(currentRow)
    }
    return rows
}

/**
 * Builds the underlying DAO query string compatible with `ExploreFragment`'s existing
 * `group:<name>` convention.
 */
internal fun buildExploreDaoQuery(searchQuery: String, selectedGroup: String?): String? = when {
    !selectedGroup.isNullOrBlank() -> "group:$selectedGroup"
    searchQuery.isNotBlank() -> searchQuery.trim()
    else -> null
}
