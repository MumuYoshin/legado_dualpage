package io.legado.app.ui.font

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.book.read.compose.ReaderEyeCareTheme
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

/**
 * Pure matcher checking whether a font entry corresponds to the currently selected font path.
 */
fun isFontItemSelected(curFontPath: String, docPath: String, docName: String): Boolean {
    if (curFontPath.isBlank()) return false
    return curFontPath == docPath || curFontPath.endsWith("/$docName") || curFontPath == docName
}

@Composable
fun FontSelectExpressiveSheet(
    items: List<FontItem>,
    curFontPath: String,
    useEyeCareTheme: Boolean,
    isDarkTheme: Boolean,
    amoledPureBlack: Boolean,
    onSelectFont: (FontItem) -> Unit,
    onSelectDefault: () -> Unit,
    onSelectFolder: () -> Unit,
    onImportFont: () -> Unit,
    onDismiss: () -> Unit,
) {
    val body: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onDismiss() })
                    },
            )
            SteplessOverlaySheet(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = ExpressiveMaxOverlayWidth)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                initialHeight = 400.dp,
                minHeight = 220.dp,
                maxHeight = 560.dp,
                applySystemAndImeInsets = true,
                onDismissByDrag = onDismiss,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.select_font),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = onSelectDefault) {
                        Text(stringResource(R.string.default_font))
                    }
                }

                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.FontDownload,
                            title = stringResource(R.string.empty),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        itemsIndexed(
                            items = items,
                            key = { index, item -> "${item.doc}\u0000$index" },
                        ) { index, item ->
                            val selected = isFontItemSelected(
                                curFontPath = curFontPath,
                                docPath = item.doc.toString(),
                                docName = item.doc.name,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable { onSelectFont(item) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.doc.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            if (index < items.lastIndex) {
                                ExpressiveItemDivider(startIndent = false)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = onSelectFolder) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.select_folder))
                    }
                    FilledTonalButton(onClick = onImportFont) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.import_str))
                    }
                }
            }
        }
    }

    if (useEyeCareTheme) {
        ReaderEyeCareTheme(darkTheme = isDarkTheme, content = body)
    } else {
        LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack, content = body)
    }
}
