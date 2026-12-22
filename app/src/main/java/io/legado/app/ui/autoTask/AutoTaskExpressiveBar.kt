package io.legado.app.ui.autoTask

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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

enum class AutoTaskOverlaySlot {
    NONE,
    BATCH_ACTIONS,
    MORE_MENU,
}

data class AutoTaskExpressiveState(
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val selectedCount: Int = 0,
    val totalCount: Int = 0,
    val activeOverlay: AutoTaskOverlaySlot = AutoTaskOverlaySlot.NONE,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
) {
    val hasActiveOverlay: Boolean get() = activeOverlay != AutoTaskOverlaySlot.NONE
}

/**
 * Bottom-anchored Expressive toolbar with selection orb FAB for [AutoTaskActivity] (`Tier 5.4`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoTaskExpressiveBar(
    state: AutoTaskExpressiveState,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleOverlay: (AutoTaskOverlaySlot) -> Unit,
    onDismissOverlay: () -> Unit,
    onFabClick: () -> Unit,
    onImportLocal: () -> Unit,
    onImportOnline: () -> Unit,
    onExportAll: () -> Unit,
    onShowHelp: () -> Unit,
    onSelectAll: () -> Unit,
    onRevertSelection: () -> Unit,
    onEnableSelected: () -> Unit,
    onDisableSelected: () -> Unit,
    onBatchCron: () -> Unit,
    onExportSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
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
            SteplessOverlaySheet(
                initialHeight = 240.dp,
                minHeight = 150.dp,
                maxHeight = 360.dp,
                onDismissByDrag = onDismissOverlay,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (state.activeOverlay == AutoTaskOverlaySlot.BATCH_ACTIONS) {
                            "${stringResource(R.string.auto_task_manage)} (${state.selectedCount}/${state.totalCount})"
                        } else {
                            stringResource(R.string.auto_task_manage)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismissOverlay) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
                    }
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.activeOverlay == AutoTaskOverlaySlot.BATCH_ACTIONS) {
                        FilterChip(selected = false, onClick = onSelectAll, label = { Text(stringResource(R.string.select_all)) })
                        FilterChip(selected = false, onClick = onRevertSelection, label = { Text(stringResource(R.string.revert_selection)) })
                        FilterChip(selected = false, onClick = { onDismissOverlay(); onEnableSelected() }, label = { Text(stringResource(R.string.enable_selection)) })
                        FilterChip(selected = false, onClick = { onDismissOverlay(); onDisableSelected() }, label = { Text(stringResource(R.string.disable_selection)) })
                        FilterChip(selected = false, onClick = { onDismissOverlay(); onBatchCron() }, label = { Text(stringResource(R.string.auto_task_batch_cron)) })
                        FilterChip(selected = false, onClick = { onDismissOverlay(); onExportSelected() }, label = { Text(stringResource(R.string.export_selection)) })
                        FilterChip(selected = true, onClick = { onDismissOverlay(); onDeleteSelected() }, label = { Text(stringResource(R.string.delete)) })
                    } else {
                        FilterChip(selected = false, onClick = { onDismissOverlay(); onImportLocal() }, label = { Text(stringResource(R.string.import_local)) })
                        FilterChip(selected = false, onClick = { onDismissOverlay(); onImportOnline() }, label = { Text(stringResource(R.string.import_on_line)) })
                        FilterChip(selected = false, onClick = { onDismissOverlay(); onExportAll() }, label = { Text(stringResource(R.string.export)) })
                        FilterChip(selected = false, onClick = { onDismissOverlay(); onShowHelp() }, label = { Text(stringResource(R.string.help)) })
                    }
                }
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
                onQueryChange = onSearchQueryChange,
                placeholder = stringResource(R.string.search),
            )
        }

        ExpressiveBottomActionBar(
            modifier = Modifier.widthIn(max = ExpressiveMaxOverlayWidth),
            isLeftHanded = state.isLeftHanded,
            fab = { hubHeight ->
                ExpressiveHubFab(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.add),
                    onClick = onFabClick,
                    size = hubHeight,
                    selectionCount = state.selectedCount,
                )
            },
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = stringResource(R.string.auto_task_manage),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleSearch),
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
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable { onToggleOverlay(AutoTaskOverlaySlot.MORE_MENU) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.more_menu),
                    tint = if (state.activeOverlay == AutoTaskOverlaySlot.MORE_MENU) {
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
