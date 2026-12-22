package io.legado.app.ui.book.source.manage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet

enum class BookSourceOverlaySlot {
    NONE,
    GROUPS,
    BATCH_ACTIONS,
    ADD_MENU,
}

data class BookSourceExpressiveState(
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val groups: List<String> = emptyList(),
    val selectedCount: Int = 0,
    val totalCount: Int = 0,
    val isCheckingSources: Boolean = false,
    val activeOverlay: BookSourceOverlaySlot = BookSourceOverlaySlot.NONE,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    val hasActiveOverlay: Boolean get() = activeOverlay != BookSourceOverlaySlot.NONE
    val activeGroupLabel: String?
        get() = searchQuery.takeIf { it.startsWith("group:") }?.removePrefix("group:")
}

/**
 * Pure state machine for Book Source management Expressive chrome (`Tier 5.3a`).
 * Implements onion-layer back priority:
 * `Active Sheet -> Search Expanded -> Clear Selection -> Clear Query -> Exit`.
 */
object BookSourceExpressiveReducer {

    fun toggleOverlay(
        state: BookSourceExpressiveState,
        slot: BookSourceOverlaySlot,
    ): BookSourceExpressiveState {
        val next = if (state.activeOverlay == slot) BookSourceOverlaySlot.NONE else slot
        return state.copy(activeOverlay = next)
    }

    fun selectGroupFilter(
        state: BookSourceExpressiveState,
        group: String?,
    ): BookSourceExpressiveState {
        val query = if (group.isNullOrBlank()) "" else "group:$group"
        return state.copy(
            searchQuery = query,
            activeOverlay = BookSourceOverlaySlot.NONE,
        )
    }

    fun canHandleBack(state: BookSourceExpressiveState): Boolean =
        state.hasActiveOverlay || state.isSearchExpanded || state.selectedCount > 0 || state.searchQuery.isNotEmpty()

    fun dismissTopLayer(state: BookSourceExpressiveState): BookSourceExpressiveState = when {
        state.hasActiveOverlay -> state.copy(activeOverlay = BookSourceOverlaySlot.NONE)
        state.isSearchExpanded -> state.copy(isSearchExpanded = false)
        state.searchQuery.isNotEmpty() -> state.copy(searchQuery = "")
        else -> state
    }
}

data class BookSourceExpressiveActions(
    val onBack: () -> Unit,
    val onToggleSearch: () -> Unit,
    val onSearchQueryChange: (String) -> Unit,
    val onToggleOverlay: (BookSourceOverlaySlot) -> Unit,
    val onDismissOverlay: () -> Unit,
    val onSelectGroup: (String?) -> Unit,
    val onFabClick: () -> Unit,
    val onAddBookSource: () -> Unit,
    val onAddJsSource: () -> Unit,
    val onImportLocal: () -> Unit,
    val onImportOnline: () -> Unit,
    val onImportQr: () -> Unit,
    val onOpenGroupManage: () -> Unit,
    val onSelectAll: () -> Unit,
    val onRevertSelection: () -> Unit,
    val onCheckSelected: () -> Unit,
    val onEnableSelected: () -> Unit,
    val onDisableSelected: () -> Unit,
    val onAddSelectedToGroup: () -> Unit,
    val onRemoveSelectedFromGroup: () -> Unit,
    val onExportSelected: () -> Unit,
    val onShareSelected: () -> Unit,
    val onDeleteSelected: () -> Unit,
)

/**
 * Bottom-anchored Thumb-First Expressive hub for [BookSourceActivity] (`Tier 5.3a`).
 *
 * Features inverted search bar, non-modal group filter sheet, and a state-morphing
 * FAB that becomes a selection counter orb triggering batch verification/enable/delete.
 */
@Composable
fun BookSourceExpressiveBar(
    state: BookSourceExpressiveState,
    actions: BookSourceExpressiveActions,
    modifier: Modifier = Modifier,
) {
    val navPlusIme = WindowInsets.navigationBars.union(WindowInsets.ime)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(navPlusIme)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = state.hasActiveOverlay,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
        ) {
            when (state.activeOverlay) {
                BookSourceOverlaySlot.GROUPS -> BookSourceGroupSheet(
                    state = state,
                    onSelectGroup = actions.onSelectGroup,
                    onOpenGroupManage = {
                        actions.onDismissOverlay()
                        actions.onOpenGroupManage()
                    },
                    onClose = actions.onDismissOverlay,
                )
                BookSourceOverlaySlot.BATCH_ACTIONS -> BookSourceBatchSheet(
                    state = state,
                    actions = actions,
                    onClose = actions.onDismissOverlay,
                )
                BookSourceOverlaySlot.ADD_MENU -> BookSourceAddSheet(
                    actions = actions,
                    onClose = actions.onDismissOverlay,
                )
                BookSourceOverlaySlot.NONE -> Unit
            }
        }

        AnimatedVisibility(
            visible = state.isSearchExpanded,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
        ) {
            InvertedSearchInputBar(
                query = state.searchQuery,
                onQueryChange = actions.onSearchQueryChange,
                placeholder = stringResource(R.string.search),
                onSearch = { actions.onSearchQueryChange(state.searchQuery) },
            )
        }

        ExpressiveBottomActionBar(
            modifier = Modifier.widthIn(max = ExpressiveMaxOverlayWidth),
            isLeftHanded = state.isLeftHanded,
            fab = { hubHeight ->
                ExpressiveHubFab(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add_book_source),
                    onClick = actions.onFabClick,
                    size = hubHeight,
                    isBusy = state.isCheckingSources,
                    selectionCount = state.selectedCount,
                    isHighlighted = state.activeOverlay == BookSourceOverlaySlot.ADD_MENU ||
                        state.activeOverlay == BookSourceOverlaySlot.BATCH_ACTIONS,
                )
            },
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = state.activeGroupLabel ?: stringResource(R.string.book_source),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.totalCount > 0) {
                    Text(
                        text = if (state.selectedCount > 0) {
                            "${state.selectedCount} / ${state.totalCount}"
                        } else {
                            "${state.totalCount}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable { actions.onToggleOverlay(BookSourceOverlaySlot.GROUPS) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = stringResource(R.string.group_manage),
                    tint = if (state.activeOverlay == BookSourceOverlaySlot.GROUPS || state.activeGroupLabel != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onToggleSearch),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = if (state.isSearchExpanded || state.searchQuery.isNotBlank()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookSourceGroupSheet(
    state: BookSourceExpressiveState,
    onSelectGroup: (String?) -> Unit,
    onOpenGroupManage: () -> Unit,
    onClose: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 280.dp,
        minHeight = 160.dp,
        maxHeight = 460.dp,
        onDismissByDrag = onClose,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.group_manage),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.setting),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenGroupManage)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = state.searchQuery.isBlank(),
                    onClick = { onSelectGroup(null) },
                    label = { Text(stringResource(R.string.all)) },
                )
                state.groups.forEach { group ->
                    FilterChip(
                        selected = state.activeGroupLabel == group,
                        onClick = { onSelectGroup(group) },
                        label = { Text(group, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookSourceBatchSheet(
    state: BookSourceExpressiveState,
    actions: BookSourceExpressiveActions,
    onClose: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 320.dp,
        minHeight = 180.dp,
        maxHeight = 460.dp,
        onDismissByDrag = onClose,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${stringResource(R.string.book_source)} (${state.selectedCount}/${state.totalCount})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = actions.onSelectAll,
                    label = { Text(stringResource(R.string.select_all)) },
                )
                FilterChip(
                    selected = false,
                    onClick = actions.onRevertSelection,
                    label = { Text(stringResource(R.string.revert_selection)) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onClose(); actions.onCheckSelected() },
                    label = { Text(stringResource(R.string.check_select_source)) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onClose(); actions.onEnableSelected() },
                    label = { Text(stringResource(R.string.enable_selection)) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onClose(); actions.onDisableSelected() },
                    label = { Text(stringResource(R.string.disable_selection)) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onClose(); actions.onAddSelectedToGroup() },
                    label = { Text(stringResource(R.string.add_group)) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onClose(); actions.onRemoveSelectedFromGroup() },
                    label = { Text(stringResource(R.string.remove_group)) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onClose(); actions.onExportSelected() },
                    label = { Text(stringResource(R.string.export_selection)) },
                )
                FilterChip(
                    selected = false,
                    onClick = { onClose(); actions.onShareSelected() },
                    label = { Text(stringResource(R.string.share_selected_source)) },
                )
                FilterChip(
                    selected = true,
                    onClick = { onClose(); actions.onDeleteSelected() },
                    label = { Text(stringResource(R.string.delete)) },
                )
            }
        }
    }
}

@Composable
private fun BookSourceAddSheet(
    actions: BookSourceExpressiveActions,
    onClose: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 310.dp,
        minHeight = 180.dp,
        maxHeight = 420.dp,
        onDismissByDrag = onClose,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.add_book_source),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BookSourceActionRow(stringResource(R.string.add_book_source)) {
                onClose(); actions.onAddBookSource()
            }
            BookSourceActionRow("JS ${stringResource(R.string.add_book_source)}") {
                onClose(); actions.onAddJsSource()
            }
            BookSourceActionRow(stringResource(R.string.import_local)) {
                onClose(); actions.onImportLocal()
            }
            BookSourceActionRow(stringResource(R.string.import_on_line)) {
                onClose(); actions.onImportOnline()
            }
            BookSourceActionRow(stringResource(R.string.import_by_qr_code)) {
                onClose(); actions.onImportQr()
            }
            BookSourceActionRow(stringResource(R.string.group_manage)) {
                onClose(); actions.onOpenGroupManage()
            }
        }
    }
}

@Composable
private fun BookSourceActionRow(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
        )
    }
}
