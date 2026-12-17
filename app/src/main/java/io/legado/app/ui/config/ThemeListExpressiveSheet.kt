package io.legado.app.ui.config

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.help.config.ThemeConfig
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ExpressiveSettingRow
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

@Composable
internal fun ThemeListExpressiveSheet(
    configs: List<ThemeConfig.Config>,
    amoledPureBlack: Boolean,
    onDismiss: () -> Unit,
    onApplyTheme: (ThemeConfig.Config) -> Unit,
    onShareTheme: (Int) -> Unit,
    onDeleteTheme: (Int) -> Unit,
    onImportFromClipboard: () -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onDismiss() })
                    },
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = ExpressiveMaxOverlayWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                SteplessOverlaySheet(
                    initialHeight = 380.dp,
                    minHeight = 200.dp,
                    maxHeight = 560.dp,
                    applySystemAndImeInsets = true,
                    onDismissByDrag = onDismiss,
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "theme_list_header") {
                            ExpressiveSectionHeader(
                                title = stringResource(R.string.theme_list),
                                trailing = {
                                    TextButton(onClick = onImportFromClipboard) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentPasteGo,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(text = stringResource(R.string.import_str))
                                    }
                                },
                            )
                        }

                        if (configs.isEmpty()) {
                            item(key = "theme_list_empty") {
                                ExpressiveEmptyState(
                                    icon = Icons.Rounded.Palette,
                                    title = stringResource(R.string.empty),
                                )
                            }
                        } else {
                            item(key = "theme_list_card") {
                                ExpressiveSectionCard(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    configs.forEachIndexed { index, config ->
                                        if (index > 0) ExpressiveItemDivider(startIndent = false)
                                        val swatchColor = remember(config.primaryColor) {
                                            runCatching {
                                                Color(AndroidColor.parseColor(config.primaryColor))
                                            }.getOrElse { Color.Gray }
                                        }
                                        val accentSwatch = remember(config.accentColor) {
                                            runCatching {
                                                Color(AndroidColor.parseColor(config.accentColor))
                                            }.getOrElse { Color.DarkGray }
                                        }
                                        ExpressiveSettingRow(
                                            title = config.themeName,
                                            subtitle = if (config.isNightTheme) {
                                                stringResource(R.string.night_theme)
                                            } else {
                                                null
                                            },
                                            onClick = { onApplyTheme(config) },
                                            trailing = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(swatchColor),
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(accentSwatch),
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .clickable { onShareTheme(index) },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Share,
                                                            contentDescription = stringResource(R.string.share),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .clickable { onDeleteTheme(index) },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = stringResource(R.string.delete),
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            },
                                        )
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
