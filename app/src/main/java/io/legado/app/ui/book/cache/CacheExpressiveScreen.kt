package io.legado.app.ui.book.cache

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.main.bookshelf.style3.cover.LegadoBookCoverThumbnail

@Composable
internal fun CacheExpressiveScreen(
    uiState: CacheExpressiveUiState,
    onBack: () -> Unit,
    onToggleSelectBook: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleBookDownload: (CacheBookUiItem) -> Unit,
    onExportBook: (Int) -> Unit,
    onPrimaryDownloadAction: () -> Unit,
    onDownloadAllAction: () -> Unit,
    onSelectGroup: (BookGroup) -> Unit,
    onExportAll: () -> Unit,
    onSelectExportFolder: () -> Unit,
    onEditExportFileName: () -> Unit,
    onSelectExportType: () -> Unit,
    onSelectExportCharset: () -> Unit,
    onToggleExportUseReplace: () -> Unit,
    onToggleCustomExport: () -> Unit,
    onToggleNoChapterName: () -> Unit,
    onToggleExportWebDav: () -> Unit,
    onToggleExportPics: () -> Unit,
    onToggleParallelExport: () -> Unit,
    onOpenLog: () -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
        var activeOverlay by remember { mutableStateOf(CacheOverlayType.None) }

        BackHandler {
            when (resolveCacheBackAction(activeOverlay, uiState.selectedUrls.size)) {
                CacheBackAction.DismissOverlay -> activeOverlay = CacheOverlayType.None
                CacheBackAction.ClearSelection -> onClearSelection()
                CacheBackAction.Exit -> onBack()
            }
        }

        ThumbFirstScaffold(
            hasActiveOverlay = activeOverlay != CacheOverlayType.None,
            onDismissOverlay = { activeOverlay = CacheOverlayType.None },
            bottomContentReserve = 96.dp,
            overlaySlot = {
                when (activeOverlay) {
                    CacheOverlayType.None -> Unit
                    CacheOverlayType.Groups -> CacheGroupsSheet(
                        groups = uiState.groups,
                        selectedGroupId = uiState.groupId,
                        onDismiss = { activeOverlay = CacheOverlayType.None },
                        onSelectGroup = { group ->
                            activeOverlay = CacheOverlayType.None
                            onSelectGroup(group)
                        },
                    )

                    CacheOverlayType.Options -> CacheOptionsSheet(
                        uiState = uiState,
                        onDismiss = { activeOverlay = CacheOverlayType.None },
                        onDownloadAllAction = {
                            activeOverlay = CacheOverlayType.None
                            onDownloadAllAction()
                        },
                        onExportAll = {
                            activeOverlay = CacheOverlayType.None
                            onExportAll()
                        },
                        onSelectExportFolder = {
                            activeOverlay = CacheOverlayType.None
                            onSelectExportFolder()
                        },
                        onEditExportFileName = {
                            activeOverlay = CacheOverlayType.None
                            onEditExportFileName()
                        },
                        onSelectExportType = {
                            activeOverlay = CacheOverlayType.None
                            onSelectExportType()
                        },
                        onSelectExportCharset = {
                            activeOverlay = CacheOverlayType.None
                            onSelectExportCharset()
                        },
                        onToggleExportUseReplace = onToggleExportUseReplace,
                        onToggleCustomExport = onToggleCustomExport,
                        onToggleNoChapterName = onToggleNoChapterName,
                        onToggleExportWebDav = onToggleExportWebDav,
                        onToggleExportPics = onToggleExportPics,
                        onToggleParallelExport = onToggleParallelExport,
                        onOpenLog = {
                            activeOverlay = CacheOverlayType.None
                            onOpenLog()
                        },
                    )
                }
            },
            bottomBar = {
                ExpressiveBottomActionBar(
                    isLeftHanded = uiState.isLeftHanded,
                    fab = { hubHeight ->
                        ExpressiveHubFab(
                            icon = if (uiState.isDownloadingAny) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isDownloadingAny) {
                                stringResource(R.string.stop)
                            } else {
                                stringResource(R.string.download_start)
                            },
                            size = hubHeight,
                            isBusy = uiState.isDownloadingAny,
                            isHighlighted = uiState.isDownloadingAny,
                            onClick = onPrimaryDownloadAction,
                        )
                    },
                ) {
                    val backButton: @Composable () -> Unit = {
                        ExpressiveBottomBackButton(
                            onClick = onBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                    val groupButton: @Composable () -> Unit = {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    activeOverlay = if (activeOverlay == CacheOverlayType.Groups) {
                                        CacheOverlayType.None
                                    } else {
                                        CacheOverlayType.Groups
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = uiState.groupName.ifBlank { stringResource(R.string.cache_export) },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (uiState.selectedUrls.isNotEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = "${uiState.selectedUrls.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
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
                    val optionsButton: @Composable () -> Unit = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    activeOverlay = if (activeOverlay == CacheOverlayType.Options) {
                                        CacheOverlayType.None
                                    } else {
                                        CacheOverlayType.Options
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.more_menu),
                                tint = if (activeOverlay == CacheOverlayType.Options) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (uiState.isLeftHanded) {
                        optionsButton()
                        selectAllButton()
                        groupButton()
                        backButton()
                    } else {
                        backButton()
                        groupButton()
                        selectAllButton()
                        optionsButton()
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
                        icon = Icons.Rounded.Download,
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    items = uiState.books,
                    key = { _, item -> item.bookUrl },
                ) { index, item ->
                    CacheBookCard(
                        item = item,
                        selected = item.bookUrl in uiState.selectedUrls,
                        onToggleSelect = { onToggleSelectBook(item.bookUrl) },
                        onToggleDownload = { onToggleBookDownload(item) },
                        onExport = { onExportBook(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CacheBookCard(
    item: CacheBookUiItem,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onToggleDownload: () -> Unit,
    onExport: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onToggleSelect),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        tonalElevation = if (selected) 2.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onToggleSelect() },
                )
                LegadoBookCoverThumbnail(
                    bookName = item.name,
                    coverUrl = item.coverUrl,
                    sourceOrigin = item.origin,
                    modifier = Modifier
                        .width(44.dp)
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.author_show, item.author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val statusText = when {
                        item.isLocal -> stringResource(R.string.local_book)
                        item.isLoadingCacheCount -> stringResource(R.string.loading)
                        else -> stringResource(R.string.download_count, item.cachedCount, item.totalChapters)
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
                if (!item.isLocal) {
                    Surface(
                        shape = CircleShape,
                        color = if (item.isDownloading) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleDownload),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (item.isDownloading) Icons.Rounded.Stop else Icons.Rounded.Download,
                                contentDescription = if (item.isDownloading) {
                                    stringResource(R.string.stop)
                                } else {
                                    stringResource(R.string.download_start)
                                },
                                tint = if (item.isDownloading) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onExport),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = stringResource(R.string.export),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { item.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
        }
    }
}

@Composable
private fun CacheGroupsSheet(
    groups: List<BookGroup>,
    selectedGroupId: Long,
    onDismiss: () -> Unit,
    onSelectGroup: (BookGroup) -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 300.dp,
        minHeight = 160.dp,
        maxHeight = 460.dp,
        onDismissByDrag = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "cache_groups_header") {
                ExpressiveSectionHeader(title = stringResource(R.string.group))
            }
            item(key = "cache_groups_card") {
                ExpressiveSectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    groups.forEachIndexed { index, group ->
                        if (index > 0) ExpressiveItemDivider(startIndent = false)
                        ExpressiveSettingRow(
                            title = group.groupName,
                            trailing = if (group.groupId == selectedGroupId) {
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
        }
    }
}

@Composable
private fun CacheOptionsSheet(
    uiState: CacheExpressiveUiState,
    onDismiss: () -> Unit,
    onDownloadAllAction: () -> Unit,
    onExportAll: () -> Unit,
    onSelectExportFolder: () -> Unit,
    onEditExportFileName: () -> Unit,
    onSelectExportType: () -> Unit,
    onSelectExportCharset: () -> Unit,
    onToggleExportUseReplace: () -> Unit,
    onToggleCustomExport: () -> Unit,
    onToggleNoChapterName: () -> Unit,
    onToggleExportWebDav: () -> Unit,
    onToggleExportPics: () -> Unit,
    onToggleParallelExport: () -> Unit,
    onOpenLog: () -> Unit,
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
            item(key = "cache_actions") {
                ExpressiveSectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    ExpressiveSettingRow(
                        title = stringResource(R.string.menu_download_all),
                        leadingIcon = Icons.Rounded.Download,
                        onClick = onDownloadAllAction,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.export_all),
                        leadingIcon = Icons.Rounded.FileUpload,
                        onClick = onExportAll,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.export_folder),
                        leadingIcon = Icons.Rounded.FolderOpen,
                        onClick = onSelectExportFolder,
                    )
                    ExpressiveItemDivider()
                    ExpressiveSettingRow(
                        title = stringResource(R.string.export_type),
                        subtitle = uiState.exportTypeLabel,
                        onClick = onSelectExportType,
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSettingRow(
                        title = stringResource(R.string.export_charset),
                        subtitle = uiState.exportCharset,
                        onClick = onSelectExportCharset,
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSettingRow(
                        title = stringResource(R.string.export_file_name),
                        onClick = onEditExportFileName,
                    )
                }
            }
            item(key = "cache_toggles") {
                ExpressiveSectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.replace_purify),
                        checked = uiState.exportUseReplace,
                        onCheckedChange = { onToggleExportUseReplace() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.custom_export_section),
                        checked = uiState.enableCustomExport,
                        onCheckedChange = { onToggleCustomExport() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.export_no_chapter_name),
                        checked = uiState.exportNoChapterName,
                        onCheckedChange = { onToggleNoChapterName() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.export_to_web_dav),
                        checked = uiState.exportToWebDav,
                        onCheckedChange = { onToggleExportWebDav() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.export_pics_file),
                        checked = uiState.exportPictureFile,
                        onCheckedChange = { onToggleExportPics() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSwitchRow(
                        title = stringResource(R.string.parallel_export_book),
                        checked = uiState.parallelExportBook,
                        onCheckedChange = { onToggleParallelExport() },
                    )
                    ExpressiveItemDivider(startIndent = false)
                    ExpressiveSettingRow(
                        title = stringResource(R.string.log),
                        leadingIcon = Icons.Rounded.Terminal,
                        onClick = onOpenLog,
                    )
                }
            }
        }
    }
}
