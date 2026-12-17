package io.legado.app.ui.book.manage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SyncDisabled
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookGroup
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveBottomBackButton
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ExpressiveSettingRow
import io.legado.app.ui.compose.components.ExpressiveSwitchRow
import io.legado.app.ui.compose.components.InvertedSearchInputBar
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.main.bookshelf.style3.cover.LegadoBookCoverThumbnail

@Composable
internal fun BookshelfManageExpressiveScreen(
    uiState: BookshelfManageExpressiveUiState,
    onBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSelectBook: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onSelectInterval: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenBookInfo: (Book) -> Unit,
    onSelectGroup: (BookGroup) -> Unit,
    onOpenGroupManage: () -> Unit,
    onToggleOpenInfoByTitle: () -> Unit,
    onExportAllUseBookSource: () -> Unit,
    onBatchMoveToGroup: () -> Unit,
    onBatchAddToGroup: () -> Unit,
    onBatchRemoveFromGroup: () -> Unit,
    onBatchChangeSource: () -> Unit,
    onBatchClearCache: () -> Unit,
    onBatchEnableUpdate: () -> Unit,
    onBatchDisableUpdate: () -> Unit,
    onBatchUpdateToc: () -> Unit,
    onBatchPersistCovers: () -> Unit,
    onBatchRestoreNetworkCovers: () -> Unit,
    onBatchRestoreSourceCovers: () -> Unit,
    onBatchCreateUpdateTasks: () -> Unit,
    onBatchDelete: () -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
        var activeOverlay by remember { mutableStateOf(ManageOverlayType.None) }

        BackHandler {
            when (
                resolveManageBackAction(
                    activeOverlay = activeOverlay,
                    selectedCount = uiState.selectedUrls.size,
                    searchQuery = uiState.searchQuery,
                )
            ) {
                ManageBackAction.DismissOverlay -> activeOverlay = ManageOverlayType.None
                ManageBackAction.ClearSelection -> onClearSelection()
                ManageBackAction.ClearSearch -> onSearchQueryChange("")
                ManageBackAction.Exit -> onBack()
            }
        }

        ThumbFirstScaffold(
            hasActiveOverlay = activeOverlay != ManageOverlayType.None,
            onDismissOverlay = { activeOverlay = ManageOverlayType.None },
            bottomContentReserve = 96.dp,
            overlaySlot = {
                when (activeOverlay) {
                    ManageOverlayType.None -> Unit
                    ManageOverlayType.BatchActions -> ManageBatchActionsSheet(
                        selectedCount = uiState.selectedUrls.size,
                        onDismiss = { activeOverlay = ManageOverlayType.None },
                        onMoveToGroup = {
                            activeOverlay = ManageOverlayType.None
                            onBatchMoveToGroup()
                        },
                        onAddToGroup = {
                            activeOverlay = ManageOverlayType.None
                            onBatchAddToGroup()
                        },
                        onRemoveFromGroup = {
                            activeOverlay = ManageOverlayType.None
                            onBatchRemoveFromGroup()
                        },
                        onChangeSource = {
                            activeOverlay = ManageOverlayType.None
                            onBatchChangeSource()
                        },
                        onClearCache = {
                            activeOverlay = ManageOverlayType.None
                            onBatchClearCache()
                        },
                        onEnableUpdate = {
                            activeOverlay = ManageOverlayType.None
                            onBatchEnableUpdate()
                        },
                        onDisableUpdate = {
                            activeOverlay = ManageOverlayType.None
                            onBatchDisableUpdate()
                        },
                        onUpdateToc = {
                            activeOverlay = ManageOverlayType.None
                            onBatchUpdateToc()
                        },
                        onPersistCovers = {
                            activeOverlay = ManageOverlayType.None
                            onBatchPersistCovers()
                        },
                        onRestoreNetworkCovers = {
                            activeOverlay = ManageOverlayType.None
                            onBatchRestoreNetworkCovers()
                        },
                        onRestoreSourceCovers = {
                            activeOverlay = ManageOverlayType.None
                            onBatchRestoreSourceCovers()
                        },
                        onSelectInterval = {
                            activeOverlay = ManageOverlayType.None
                            onSelectInterval()
                        },
                        onInvertSelection = {
                            activeOverlay = ManageOverlayType.None
                            onInvertSelection()
                        },
                        onCreateUpdateTasks = {
                            activeOverlay = ManageOverlayType.None
                            onBatchCreateUpdateTasks()
                        },
                        onDelete = {
                            activeOverlay = ManageOverlayType.None
                            onBatchDelete()
                        },
                    )

                    ManageOverlayType.GroupsAndOptions -> ManageGroupsAndOptionsSheet(
                        uiState = uiState,
                        onDismiss = { activeOverlay = ManageOverlayType.None },
                        onSelectGroup = { group ->
                            activeOverlay = ManageOverlayType.None
                            onSelectGroup(group)
                        },
                        onOpenGroupManage = {
                            activeOverlay = ManageOverlayType.None
                            onOpenGroupManage()
                        },
                        onToggleOpenInfoByTitle = onToggleOpenInfoByTitle,
                        onExportAllUseBookSource = {
                            activeOverlay = ManageOverlayType.None
                            onExportAllUseBookSource()
                        },
                    )
                }
            },
            bottomBar = {
                ExpressiveBottomActionBar(
                    isLeftHanded = uiState.isLeftHanded,
                    fab = { hubHeight ->
                        val hasSelection = uiState.selectedUrls.isNotEmpty()
                        ExpressiveHubFab(
                            icon = Icons.Rounded.Tune,
                            contentDescription = if (hasSelection) {
                                stringResource(R.string.move_to_group)
                            } else {
                                stringResource(R.string.group)
                            },
                            size = hubHeight,
                            selectionCount = uiState.selectedUrls.size,
                            isHighlighted = activeOverlay != ManageOverlayType.None,
                            onClick = {
                                val target = if (hasSelection) {
                                    ManageOverlayType.BatchActions
                                } else {
                                    ManageOverlayType.GroupsAndOptions
                                }
                                activeOverlay = if (activeOverlay == target) {
                                    ManageOverlayType.None
                                } else {
                                    target
                                }
                            },
                        )
                    },
                ) {
                    val backButton: @Composable () -> Unit = {
                        ExpressiveBottomBackButton(
                            onClick = onBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                    val searchBar: @Composable () -> Unit = {
                        InvertedSearchInputBar(
                            query = uiState.searchQuery,
                            onQueryChange = onSearchQueryChange,
                            placeholder = "${stringResource(R.string.screen)} · ${uiState.groupName}",
                            clearContentDescription = stringResource(R.string.clear),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    val selectAllButton: @Composable () -> Unit = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleSelectAll),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SelectAll,
                                contentDescription = stringResource(R.string.select_all),
                                tint = if (uiState.selectedUrls.isNotEmpty()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    val groupButton: @Composable () -> Unit = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    activeOverlay = if (activeOverlay == ManageOverlayType.GroupsAndOptions) {
                                        ManageOverlayType.None
                                    } else {
                                        ManageOverlayType.GroupsAndOptions
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = stringResource(R.string.group),
                                tint = if (activeOverlay == ManageOverlayType.GroupsAndOptions) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (uiState.isLeftHanded) {
                        groupButton()
                        selectAllButton()
                        searchBar()
                        backButton()
                    } else {
                        backButton()
                        searchBar()
                        selectAllButton()
                        groupButton()
                    }
                }
            },
        ) { contentPadding ->
            if (uiState.books.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.Folder,
                        title = stringResource(R.string.no_book),
                    )
                }
                return@ThumbFirstScaffold
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = contentPadding.calculateTopPadding() + 6.dp,
                    bottom = contentPadding.calculateBottomPadding() + 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = uiState.books,
                    key = { it.bookUrl },
                ) { book ->
                    ManageBookCard(
                        book = book,
                        selected = book.bookUrl in uiState.selectedUrls,
                        openInfoByTitle = uiState.openBookInfoByClickTitle,
                        onToggleSelect = { onToggleSelectBook(book.bookUrl) },
                        onOpenBookInfo = { onOpenBookInfo(book) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ManageBookCard(
    book: Book,
    selected: Boolean,
    openInfoByTitle: Boolean,
    onToggleSelect: () -> Unit,
    onOpenBookInfo: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleSelect),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        tonalElevation = if (selected) 2.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggleSelect() },
            )
            LegadoBookCoverThumbnail(
                bookName = book.name,
                coverUrl = book.getDisplayCover(),
                sourceOrigin = book.origin,
                modifier = Modifier
                    .width(42.dp)
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (openInfoByTitle) Modifier.clickable(onClick = onOpenBookInfo) else Modifier),
            ) {
                Text(
                    text = book.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${book.author} · ${book.originName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenBookInfo),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = book.name,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun ManageBatchActionsSheet(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onMoveToGroup: () -> Unit,
    onAddToGroup: () -> Unit,
    onRemoveFromGroup: () -> Unit,
    onChangeSource: () -> Unit,
    onClearCache: () -> Unit,
    onEnableUpdate: () -> Unit,
    onDisableUpdate: () -> Unit,
    onUpdateToc: () -> Unit,
    onPersistCovers: () -> Unit,
    onRestoreNetworkCovers: () -> Unit,
    onRestoreSourceCovers: () -> Unit,
    onSelectInterval: () -> Unit,
    onInvertSelection: () -> Unit,
    onCreateUpdateTasks: () -> Unit,
    onDelete: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 380.dp,
        minHeight = 180.dp,
        maxHeight = 520.dp,
        onDismissByDrag = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "batch_header") {
                ExpressiveSectionHeader(
                    title = "${stringResource(R.string.bookshelf_management)} ($selectedCount)",
                    trailing = {
                        TextButton(onClick = onInvertSelection) {
                            Text(text = stringResource(R.string.revert_selection))
                        }
                    },
                )
            }
            item(key = "batch_primary") {
                ExpressiveSectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    ExpressiveSettingRow(
                        title = stringResource(R.string.move_to_group),
                        leadingIcon = Icons.AutoMirrored.Rounded.DriveFileMove,
                        onClick = onMoveToGroup,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.add_to_group),
                        leadingIcon = Icons.Rounded.AddCircleOutline,
                        onClick = onAddToGroup,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.remove_group),
                        leadingIcon = Icons.Rounded.RemoveCircleOutline,
                        onClick = onRemoveFromGroup,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.change_source_batch),
                        leadingIcon = Icons.Rounded.SwapHoriz,
                        onClick = onChangeSource,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.clear_cache),
                        leadingIcon = Icons.Rounded.CleaningServices,
                        onClick = onClearCache,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.delete),
                        leadingIcon = Icons.Rounded.DeleteOutline,
                        leadingIconTint = MaterialTheme.colorScheme.error,
                        onClick = onDelete,
                    )
                }
            }
            item(key = "batch_secondary") {
                ExpressiveSectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    ExpressiveSettingRow(
                        title = stringResource(R.string.update_book_info_toc),
                        leadingIcon = Icons.Rounded.Update,
                        onClick = onUpdateToc,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.allow_update),
                        leadingIcon = Icons.Rounded.Sync,
                        onClick = onEnableUpdate,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.disable_update),
                        leadingIcon = Icons.Rounded.SyncDisabled,
                        onClick = onDisableUpdate,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.check_selected_interval),
                        leadingIcon = Icons.Rounded.LinearScale,
                        onClick = onSelectInterval,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.persist_network_covers),
                        leadingIcon = Icons.Rounded.Image,
                        onClick = onPersistCovers,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.restore_network_covers),
                        leadingIcon = Icons.Rounded.Image,
                        onClick = onRestoreNetworkCovers,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.restore_source_covers),
                        leadingIcon = Icons.Rounded.Image,
                        onClick = onRestoreSourceCovers,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.create_book_update_task),
                        leadingIcon = Icons.Rounded.Schedule,
                        onClick = onCreateUpdateTasks,
                    )
                }
            }
        }
    }
}

@Composable
private fun ManageGroupsAndOptionsSheet(
    uiState: BookshelfManageExpressiveUiState,
    onDismiss: () -> Unit,
    onSelectGroup: (BookGroup) -> Unit,
    onOpenGroupManage: () -> Unit,
    onToggleOpenInfoByTitle: () -> Unit,
    onExportAllUseBookSource: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 340.dp,
        minHeight = 180.dp,
        maxHeight = 500.dp,
        onDismissByDrag = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "manage_groups_header") {
                ExpressiveSectionHeader(
                    title = stringResource(R.string.group),
                    trailing = {
                        TextButton(onClick = onOpenGroupManage) {
                            Text(text = stringResource(R.string.group_manage))
                        }
                    },
                )
            }
            item(key = "manage_groups_card") {
                ExpressiveSectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    uiState.groups.forEachIndexed { index, group ->
                        if (index > 0) ExpressiveItemDivider(startIndent = false)
                        ExpressiveSettingRow(
                            title = group.groupName,
                            trailing = if (group.groupId == uiState.groupId) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else null,
                            onClick = { onSelectGroup(group) },
                        )
                    }
                }
            }
            item(key = "manage_options_card") {
                ExpressiveSectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.open_book_info_by_click_title),
                        checked = uiState.openBookInfoByClickTitle,
                        onCheckedChange = { onToggleOpenInfoByTitle() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSettingRow(
                        title = stringResource(R.string.export_all_use_book_source),
                        leadingIcon = Icons.Rounded.FileUpload,
                        onClick = onExportAllUseBookSource,
                    )
                }
            }
        }
    }
}
