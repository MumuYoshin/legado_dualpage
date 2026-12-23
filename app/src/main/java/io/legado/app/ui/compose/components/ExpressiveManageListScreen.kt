package io.legado.app.ui.compose.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FlipToBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R

@Immutable
data class ManageListItemUi(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val badge: String = "",
    val statusDotColor: Color? = null,
    val enabled: Boolean? = null,
)

@Immutable
data class ManageOverlayAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val isDestructive: Boolean = false,
    val isSelected: Boolean = false,
)

enum class ManageOverlayMode {
    NONE,
    SEARCH,
    GROUPS,
    MORE,
    BATCH,
}

/**
 * Shared pure-Compose Thumb-First management screen for rules, sources, and tasks
 * (`TxtTocRule`, `DictRule`, `ReplaceRule`, `HighlightRule`, `AutoTask`, `RssSource`, `BookSource`).
 *
 * Eliminates legacy XML `TitleBar`, `RecyclerView`, and `SelectActionBar` while enforcing
 * canonical bottom hub height/FAB sizing, non-modal overlays, and onion-layer back navigation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressiveManageListScreen(
    title: String,
    items: List<ManageListItemUi>,
    selectedIds: Set<String>,
    isLeftHanded: Boolean,
    onBack: () -> Unit,
    onAddClick: () -> Unit,
    onItemClick: (ManageListItemUi) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleCount: String = items.size.toString(),
    searchEnabled: Boolean = true,
    searchQuery: String = "",
    searchPlaceholder: String = stringResource(R.string.search),
    onSearchQueryChange: (String) -> Unit = {},
    groups: List<String> = emptyList(),
    selectedGroup: String = "",
    onSelectGroup: (String) -> Unit = {},
    isBusy: Boolean = false,
    emptyText: String = stringResource(R.string.empty),
    onToggleEnabled: ((ManageListItemUi, Boolean) -> Unit)? = null,
    onEditItem: ((ManageListItemUi) -> Unit)? = null,
    itemMenuActions: List<ManageOverlayAction> = emptyList(),
    onItemMenuAction: (ManageListItemUi, String) -> Unit = { _, _ -> },
    moreActions: List<ManageOverlayAction> = emptyList(),
    onMoreAction: (String) -> Unit = {},
    batchActions: List<ManageOverlayAction> = emptyList(),
    onBatchAction: (String) -> Unit = {},
    onBatchDelete: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    var activeOverlay by remember { mutableStateOf(ManageOverlayMode.NONE) }
    val isSelectionMode = selectedIds.isNotEmpty()

    if (!isSelectionMode && activeOverlay == ManageOverlayMode.BATCH) {
        activeOverlay = ManageOverlayMode.NONE
    }

    val hasAnyFilter = searchQuery.isNotBlank() || selectedGroup.isNotBlank()

    BackHandler(enabled = activeOverlay != ManageOverlayMode.NONE || isSelectionMode || hasAnyFilter) {
        when {
            activeOverlay != ManageOverlayMode.NONE -> activeOverlay = ManageOverlayMode.NONE
            isSelectionMode -> onClearSelection()
            searchQuery.isNotBlank() -> onSearchQueryChange("")
            selectedGroup.isNotBlank() -> onSelectGroup("")
        }
    }

    ThumbFirstScaffold(
        modifier = modifier,
        hasActiveOverlay = activeOverlay != ManageOverlayMode.NONE,
        onDismissOverlay = { activeOverlay = ManageOverlayMode.NONE },
        bottomContentReserve = 104.dp,
        overlaySlot = {
            AnimatedVisibility(
                visible = activeOverlay != ManageOverlayMode.NONE,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                when (activeOverlay) {
                    ManageOverlayMode.NONE -> Unit

                    ManageOverlayMode.SEARCH -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 4.dp,
                            shadowElevation = 6.dp,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (groups.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item(key = "all") {
                                            FilterChip(
                                                selected = selectedGroup.isEmpty(),
                                                onClick = { onSelectGroup("") },
                                                label = { Text(stringResource(R.string.all)) },
                                            )
                                        }
                                        items(groups, key = { it }) { group ->
                                            FilterChip(
                                                selected = selectedGroup == group,
                                                onClick = { onSelectGroup(group) },
                                                label = { Text(group, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            )
                                        }
                                    }
                                }
                                InvertedSearchInputBar(
                                    query = searchQuery,
                                    onQueryChange = onSearchQueryChange,
                                    placeholder = searchPlaceholder,
                                    onSearch = { onSearchQueryChange(searchQuery) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    ManageOverlayMode.GROUPS -> {
                        SteplessOverlaySheet(
                            initialHeight = 260.dp,
                            minHeight = 140.dp,
                            maxHeight = 460.dp,
                            onDismissByDrag = { activeOverlay = ManageOverlayMode.NONE },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.group),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                IconButton(
                                    onClick = { activeOverlay = ManageOverlayMode.NONE },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                item(key = "all_group") {
                                    FilterChip(
                                        selected = selectedGroup.isEmpty(),
                                        onClick = {
                                            onSelectGroup("")
                                            activeOverlay = ManageOverlayMode.NONE
                                        },
                                        label = { Text(stringResource(R.string.all)) },
                                    )
                                }
                                items(groups.chunked(3), key = { it.joinToString("|") }) { rowGroups ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        rowGroups.forEach { group ->
                                            FilterChip(
                                                selected = selectedGroup == group,
                                                onClick = {
                                                    onSelectGroup(group)
                                                    activeOverlay = ManageOverlayMode.NONE
                                                },
                                                label = {
                                                    Text(group, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(3 - rowGroups.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ManageOverlayMode.MORE -> {
                        ManageActionsSheet(
                            title = title,
                            actions = moreActions,
                            onAction = { id ->
                                activeOverlay = ManageOverlayMode.NONE
                                onMoreAction(id)
                            },
                            onDismiss = { activeOverlay = ManageOverlayMode.NONE },
                        )
                    }

                    ManageOverlayMode.BATCH -> {
                        ManageBatchOverlay(
                            selectedCount = selectedIds.size,
                            totalCount = items.size,
                            batchActions = batchActions,
                            onSelectAll = onSelectAll,
                            onInvertSelection = onInvertSelection,
                            onClearSelection = {
                                onClearSelection()
                                activeOverlay = ManageOverlayMode.NONE
                            },
                            onBatchAction = { id ->
                                activeOverlay = ManageOverlayMode.NONE
                                onBatchAction(id)
                            },
                            onBatchDelete = onBatchDelete?.let { deleteFn ->
                                {
                                    activeOverlay = ManageOverlayMode.NONE
                                    deleteFn()
                                }
                            },
                        )
                    }
                }
            }
        },
        bottomBar = {
            ExpressiveBottomActionBar(
                isLeftHanded = isLeftHanded,
                fab = { hubHeight ->
                    ExpressiveHubFab(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.add),
                        size = hubHeight,
                        isBusy = isBusy,
                        selectionCount = selectedIds.size,
                        isHighlighted = activeOverlay == ManageOverlayMode.BATCH,
                        onClick = {
                            if (isSelectionMode) {
                                activeOverlay = if (activeOverlay == ManageOverlayMode.BATCH) {
                                    ManageOverlayMode.NONE
                                } else {
                                    ManageOverlayMode.BATCH
                                }
                            } else {
                                activeOverlay = ManageOverlayMode.NONE
                                onAddClick()
                            }
                        },
                    )
                },
            ) {
                ExpressiveBottomBackButton(
                    onClick = {
                        when {
                            activeOverlay != ManageOverlayMode.NONE -> activeOverlay = ManageOverlayMode.NONE
                            isSelectionMode -> onClearSelection()
                            else -> onBack()
                        }
                    },
                    contentDescription = stringResource(R.string.back),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = selectedGroup.ifBlank { title },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitleCount.isNotBlank()) {
                        Text(
                            text = subtitleCount,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (groups.isNotEmpty()) {
                    ManageBarIconButton(
                        icon = Icons.Rounded.FilterList,
                        contentDescription = stringResource(R.string.group),
                        highlighted = selectedGroup.isNotBlank() || activeOverlay == ManageOverlayMode.GROUPS,
                        onClick = {
                            activeOverlay = if (activeOverlay == ManageOverlayMode.GROUPS) {
                                ManageOverlayMode.NONE
                            } else {
                                ManageOverlayMode.GROUPS
                            }
                        },
                    )
                }
                if (searchEnabled) {
                    ManageBarIconButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.search),
                        highlighted = searchQuery.isNotBlank() || activeOverlay == ManageOverlayMode.SEARCH,
                        onClick = {
                            activeOverlay = if (activeOverlay == ManageOverlayMode.SEARCH) {
                                ManageOverlayMode.NONE
                            } else {
                                ManageOverlayMode.SEARCH
                            }
                        },
                    )
                }
                if (moreActions.isNotEmpty()) {
                    ManageBarIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_menu),
                        highlighted = activeOverlay == ManageOverlayMode.MORE,
                        onClick = {
                            activeOverlay = if (activeOverlay == ManageOverlayMode.MORE) {
                                ManageOverlayMode.NONE
                            } else {
                                ManageOverlayMode.MORE
                            }
                        },
                    )
                }
            }
        },
    ) { contentPadding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = contentPadding.calculateTopPadding() + 4.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = items, key = { it.id }) { item ->
                    val isSelected = item.id in selectedIds
                    ManageListItemCard(
                        item = item,
                        isSelected = isSelected,
                        isSelectionMode = isSelectionMode,
                        onClick = {
                            if (isSelectionMode) {
                                onToggleSelect(item.id)
                            } else {
                                onItemClick(item)
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleSelect(item.id)
                        },
                        onToggleEnabled = onToggleEnabled?.let { cb -> { checked -> cb(item, checked) } },
                        onEdit = onEditItem?.let { cb -> { cb(item) } },
                        menuActions = itemMenuActions,
                        onMenuAction = { actionId -> onItemMenuAction(item, actionId) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ManageListItemCard(
    item: ManageListItemUi,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleEnabled: ((Boolean) -> Unit)?,
    onEdit: (() -> Unit)?,
    menuActions: List<ManageOverlayAction>,
    onMenuAction: (String) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        tonalElevation = if (isSelected) 3.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp),
                )
            } else if (item.statusDotColor != null) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(item.statusDotColor),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.badge.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = item.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (item.enabled != null && onToggleEnabled != null) {
                Switch(
                    checked = item.enabled,
                    onCheckedChange = onToggleEnabled,
                )
            }

            if (onEdit != null && !isSelectionMode) {
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            if (menuActions.isNotEmpty() && !isSelectionMode) {
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.more_menu),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        menuActions.forEach { action ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = action.label,
                                        color = if (action.isDestructive) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = action.icon,
                                        contentDescription = null,
                                        tint = if (action.isDestructive) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMenuAction(action.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (highlighted) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (highlighted) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ManageActionsSheet(
    title: String,
    actions: List<ManageOverlayAction>,
    onAction: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 280.dp,
        minHeight = 160.dp,
        maxHeight = 480.dp,
        onDismissByDrag = onDismiss,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(actions, key = { it.id }) { action ->
                Surface(
                    onClick = { onAction(action.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        action.isDestructive -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        action.isSelected -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            tint = when {
                                action.isDestructive -> MaterialTheme.colorScheme.onErrorContainer
                                action.isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (action.isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = when {
                                action.isDestructive -> MaterialTheme.colorScheme.onErrorContainer
                                action.isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageBatchOverlay(
    selectedCount: Int,
    totalCount: Int,
    batchActions: List<ManageOverlayAction>,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchAction: (String) -> Unit,
    onBatchDelete: (() -> Unit)?,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "$selectedCount / $totalCount",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onSelectAll, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onInvertSelection, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.FlipToBack, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onClearSelection, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(batchActions, key = { it.id }) { action ->
                    Surface(
                        onClick = { onBatchAction(action.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (action.isDestructive) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (action.isDestructive) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(action.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(action.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
                if (onBatchDelete != null) {
                    item(key = "batch_delete") {
                        Surface(
                            onClick = onBatchDelete,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(stringResource(R.string.delete), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
