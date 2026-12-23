package io.legado.app.ui.main.my

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ExpressiveSettingRow
import io.legado.app.ui.compose.components.ExpressiveSwitchRow
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

/**
 * Thumb-First Expressive UI for the "My" tab (`ui/main/my`).
 *
 * - Zero solid top AppBar; uses [ThumbFirstScaffold] with nonlinear top scrim.
 * - Borderless tonal [ExpressiveSectionCard] groupings matching `pref_main.xml`.
 * - Non-modal bottom [SteplessOverlaySheet] pickers for Theme Mode and Customize My items.
 */
@Composable
fun MyExpressiveScreen(
    uiState: MyUiState,
    onItemClick: (MyItemSpec) -> Unit,
    onWebServiceToggle: (Boolean) -> Unit,
    onWebServiceAddressAction: () -> Unit,
    onMcpServiceToggle: (Boolean) -> Unit,
    onMcpServiceAddressAction: () -> Unit,
    onAutoTaskServiceToggle: (Boolean) -> Unit,
    onSelectThemeMode: (String) -> Unit,
    onToggleHiddenInMore: (String, Boolean) -> Unit,
    onHelpClick: () -> Unit,
) {
    var activeOverlay by remember { mutableStateOf<MyOverlay>(MyOverlay.None) }
    val sections = remember(uiState.hiddenInMoreKeys) {
        buildVisibleMySections(uiState.hiddenInMoreKeys)
    }
    val themeModeEntries = stringArrayResource(R.array.theme_mode)
    val themeModeValues = stringArrayResource(R.array.theme_mode_v)
    val currentThemeModeLabel = remember(uiState.themeModeValue, themeModeEntries, themeModeValues) {
        val idx = themeModeValues.indexOf(uiState.themeModeValue)
        if (idx in themeModeEntries.indices) themeModeEntries[idx] else themeModeEntries.firstOrNull().orEmpty()
    }

    LegadoExpressiveTheme(amoledPureBlack = uiState.amoledPureBlack) {
        val mainNavClearance = io.legado.app.ui.compose.components.rememberExpressiveBottomHubHeight() + 12.dp
        ThumbFirstScaffold(
            hasActiveOverlay = activeOverlay !is MyOverlay.None,
            onDismissOverlay = { activeOverlay = MyOverlay.None },
            bottomContentReserve = 96.dp,
            bottomBar = {
                Spacer(modifier = Modifier.height(mainNavClearance))
            },
            overlaySlot = {
                AnimatedContent(
                    targetState = activeOverlay,
                    transitionSpec = {
                        val enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 3 }
                        val exit = fadeOut(tween(120)) + slideOutVertically(tween(160)) { it / 3 }
                        enter togetherWith exit
                    },
                    label = "my_overlay_slot",
                ) { overlay ->
                    when (overlay) {
                        MyOverlay.None -> Unit
                        MyOverlay.ThemeModePicker -> {
                            ThemeModePickerSheet(
                                entries = themeModeEntries,
                                values = themeModeValues,
                                selectedValue = uiState.themeModeValue,
                                onSelect = { value ->
                                    onSelectThemeMode(value)
                                    activeOverlay = MyOverlay.None
                                },
                                onDismiss = { activeOverlay = MyOverlay.None },
                            )
                        }
                        MyOverlay.CustomizeItems -> {
                            CustomizeMySheet(
                                hiddenKeys = uiState.hiddenInMoreKeys,
                                onToggleKey = onToggleHiddenInMore,
                                onDismiss = { activeOverlay = MyOverlay.None },
                            )
                        }
                    }
                }
            },
        ) { contentPadding ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = ExpressiveMaxOverlayWidth)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = contentPadding.calculateTopPadding() + 4.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "header") {
                        MyHeaderBar(
                            onCustomizeClick = { activeOverlay = MyOverlay.CustomizeItems },
                            onHelpClick = onHelpClick,
                        )
                    }

                    items(items = sections, key = { it.id.name }) { section ->
                        Column {
                            sectionTitleRes(section.id)?.let { titleRes ->
                                ExpressiveSectionHeader(title = stringResource(titleRes))
                            }
                            ExpressiveSectionCard {
                                section.items.forEachIndexed { index, spec ->
                                    MyItemRow(
                                        spec = spec,
                                        uiState = uiState,
                                        currentThemeModeLabel = currentThemeModeLabel,
                                        onItemClick = onItemClick,
                                        onOpenThemeModePicker = { activeOverlay = MyOverlay.ThemeModePicker },
                                        onWebServiceToggle = onWebServiceToggle,
                                        onWebServiceAddressAction = onWebServiceAddressAction,
                                        onMcpServiceToggle = onMcpServiceToggle,
                                        onMcpServiceAddressAction = onMcpServiceAddressAction,
                                        onAutoTaskServiceToggle = onAutoTaskServiceToggle,
                                    )
                                    if (index < section.items.lastIndex) {
                                        ExpressiveItemDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyHeaderBar(
    onCustomizeClick: () -> Unit,
    onHelpClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.my),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeaderPillIconButton(
                icon = Icons.Rounded.Tune,
                contentDescription = stringResource(R.string.customize_my),
                onClick = onCustomizeClick,
            )
            HeaderPillIconButton(
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                contentDescription = stringResource(R.string.help),
                onClick = onHelpClick,
            )
        }
    }
}

@Composable
private fun HeaderPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun MyItemRow(
    spec: MyItemSpec,
    uiState: MyUiState,
    currentThemeModeLabel: String,
    onItemClick: (MyItemSpec) -> Unit,
    onOpenThemeModePicker: () -> Unit,
    onWebServiceToggle: (Boolean) -> Unit,
    onWebServiceAddressAction: () -> Unit,
    onMcpServiceToggle: (Boolean) -> Unit,
    onMcpServiceAddressAction: () -> Unit,
    onAutoTaskServiceToggle: (Boolean) -> Unit,
) {
    val icon = itemIcon(spec)
    val title = stringResource(itemTitleRes(spec))

    when (spec) {
        MyItemSpec.AUTO_TASK_SERVICE -> {
            ExpressiveSwitchRow(
                title = title,
                subtitle = stringResource(R.string.auto_task_service_desc),
                leadingIcon = icon,
                checked = uiState.autoTaskServiceEnabled,
                onCheckedChange = onAutoTaskServiceToggle,
            )
        }

        MyItemSpec.WEB_SERVICE -> {
            val subtitle = if (uiState.webServiceRunning && uiState.webServiceAddress.isNotBlank()) {
                uiState.webServiceAddress
            } else {
                stringResource(R.string.web_service_desc)
            }
            ExpressiveSettingRow(
                title = title,
                subtitle = subtitle,
                leadingIcon = icon,
                onClick = {
                    if (uiState.webServiceRunning) {
                        onWebServiceAddressAction()
                    } else {
                        onWebServiceToggle(true)
                    }
                },
                trailing = {
                    Switch(
                        checked = uiState.webServiceRunning,
                        onCheckedChange = onWebServiceToggle,
                    )
                },
            )
        }

        MyItemSpec.MCP_SERVICE -> {
            val subtitle = if (uiState.mcpServiceRunning && uiState.mcpServiceAddress.isNotBlank()) {
                uiState.mcpServiceAddress
            } else {
                stringResource(R.string.mcp_service_desc)
            }
            ExpressiveSettingRow(
                title = title,
                subtitle = subtitle,
                leadingIcon = icon,
                onClick = {
                    if (uiState.mcpServiceRunning) {
                        onMcpServiceAddressAction()
                    } else {
                        onMcpServiceToggle(true)
                    }
                },
                trailing = {
                    Switch(
                        checked = uiState.mcpServiceRunning,
                        onCheckedChange = onMcpServiceToggle,
                    )
                },
            )
        }

        MyItemSpec.THEME_MODE -> {
            ExpressiveSettingRow(
                title = title,
                subtitle = currentThemeModeLabel.ifBlank { stringResource(R.string.theme_mode_desc) },
                leadingIcon = icon,
                onClick = onOpenThemeModePicker,
            )
        }

        else -> {
            val subtitleRes = itemSubtitleRes(spec)
            ExpressiveSettingRow(
                title = title,
                subtitle = subtitleRes?.let { stringResource(it) },
                leadingIcon = icon,
                onClick = { onItemClick(spec) },
            )
        }
    }
}

@Composable
private fun ThemeModePickerSheet(
    entries: Array<String>,
    values: Array<String>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    SteplessOverlaySheet(
        initialHeight = 290.dp,
        minHeight = 160.dp,
        maxHeight = 360.dp,
        onDismissByDrag = onDismiss,
    ) {
        Text(
            text = stringResource(R.string.theme_mode),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            items(entries.indices.toList(), key = { values.getOrNull(it) ?: it.toString() }) { index ->
                val value = values.getOrNull(index) ?: return@items
                val selected = value == selectedValue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelect(value) }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (selected) {
                            Icons.Rounded.RadioButtonChecked
                        } else {
                            Icons.Rounded.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = entries[index],
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomizeMySheet(
    hiddenKeys: Set<String>,
    onToggleKey: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val items = remember { customizableMyItems() }
    SteplessOverlaySheet(
        initialHeight = 360.dp,
        minHeight = 180.dp,
        maxHeight = 520.dp,
        onDismissByDrag = onDismiss,
    ) {
        Text(
            text = stringResource(R.string.my_more_items),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            items(items, key = { it.key }) { spec ->
                val isHiddenInMore = spec.key in hiddenKeys
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onToggleKey(spec.key, !isHiddenInMore) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = isHiddenInMore,
                        onCheckedChange = { checked -> onToggleKey(spec.key, checked) },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(itemTitleRes(spec)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

private fun sectionTitleRes(sectionId: MySectionId): Int? = when (sectionId) {
    MySectionId.SOURCES_AND_RULES -> null
    MySectionId.SERVICES -> R.string.web_service
    MySectionId.SETTINGS -> R.string.setting
    MySectionId.OTHER -> R.string.other
}

private fun itemTitleRes(spec: MyItemSpec): Int = when (spec) {
    MyItemSpec.BOOK_SOURCE_MANAGE -> R.string.book_source_manage
    MyItemSpec.AUTO_TASK_MANAGE -> R.string.auto_task_manage
    MyItemSpec.AUTO_TASK_SERVICE -> R.string.auto_task_service
    MyItemSpec.TXT_TOC_RULE_MANAGE -> R.string.txt_toc_rule
    MyItemSpec.REPLACE_MANAGE -> R.string.replace_purify
    MyItemSpec.DICT_RULE_MANAGE -> R.string.dict_rule
    MyItemSpec.THEME_MODE -> R.string.theme_mode
    MyItemSpec.WEB_SERVICE -> R.string.web_service
    MyItemSpec.MCP_SERVICE -> R.string.mcp_service
    MyItemSpec.WEB_DAV_SETTING -> R.string.backup_restore
    MyItemSpec.THEME_SETTING -> R.string.theme_setting
    MyItemSpec.OTHER_SETTING -> R.string.other_setting
    MyItemSpec.BOOKMARK -> R.string.bookmark
    MyItemSpec.READ_RECORD -> R.string.read_record
    MyItemSpec.FILE_MANAGE -> R.string.file_manage
    MyItemSpec.ABOUT -> R.string.about
    MyItemSpec.CHECK_UPDATE -> R.string.check_update
    MyItemSpec.CHECK_BETA_UPDATE -> R.string.check_beta_update
    MyItemSpec.MY_MORE -> R.string.reader_menu_more
    MyItemSpec.EXIT -> R.string.exit
}

private fun itemSubtitleRes(spec: MyItemSpec): Int? = when (spec) {
    MyItemSpec.BOOK_SOURCE_MANAGE -> R.string.book_source_manage_desc
    MyItemSpec.AUTO_TASK_MANAGE -> R.string.auto_task_manage_desc
    MyItemSpec.TXT_TOC_RULE_MANAGE -> R.string.config_txt_toc_rule
    MyItemSpec.REPLACE_MANAGE -> R.string.replace_purify_desc
    MyItemSpec.DICT_RULE_MANAGE -> R.string.config_dict_rule
    MyItemSpec.WEB_DAV_SETTING -> R.string.web_dav_set_import_old
    MyItemSpec.THEME_SETTING -> R.string.theme_setting_s
    MyItemSpec.OTHER_SETTING -> R.string.other_setting_s
    MyItemSpec.BOOKMARK -> R.string.all_bookmark
    MyItemSpec.READ_RECORD -> R.string.read_record_summary
    MyItemSpec.FILE_MANAGE -> R.string.file_manage_summary
    else -> null
}

private fun itemIcon(spec: MyItemSpec): ImageVector = when (spec) {
    MyItemSpec.BOOK_SOURCE_MANAGE -> Icons.Rounded.Source
    MyItemSpec.AUTO_TASK_MANAGE -> Icons.Rounded.Schedule
    MyItemSpec.AUTO_TASK_SERVICE -> Icons.Rounded.AutoMode
    MyItemSpec.TXT_TOC_RULE_MANAGE -> Icons.AutoMirrored.Rounded.FormatListBulleted
    MyItemSpec.REPLACE_MANAGE -> Icons.Rounded.FindReplace
    MyItemSpec.DICT_RULE_MANAGE -> Icons.Rounded.Translate
    MyItemSpec.THEME_MODE -> Icons.Rounded.Palette
    MyItemSpec.WEB_SERVICE -> Icons.Rounded.Language
    MyItemSpec.MCP_SERVICE -> Icons.Rounded.Hub
    MyItemSpec.WEB_DAV_SETTING -> Icons.Rounded.CloudSync
    MyItemSpec.THEME_SETTING -> Icons.Rounded.Palette
    MyItemSpec.OTHER_SETTING -> Icons.Rounded.Settings
    MyItemSpec.BOOKMARK -> Icons.Rounded.BookmarkBorder
    MyItemSpec.READ_RECORD -> Icons.Rounded.History
    MyItemSpec.FILE_MANAGE -> Icons.Rounded.FolderOpen
    MyItemSpec.ABOUT -> Icons.Rounded.Info
    MyItemSpec.CHECK_UPDATE -> Icons.Rounded.Download
    MyItemSpec.CHECK_BETA_UPDATE -> Icons.Rounded.Download
    MyItemSpec.MY_MORE -> Icons.Rounded.MoreHoriz
    MyItemSpec.EXIT -> Icons.AutoMirrored.Rounded.ExitToApp
}
