package io.legado.app.ui.book.info.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.book.info.BookInfoEditExpressiveState
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ThumbFirstScaffold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookInfoEditExpressiveScreen(
    state: BookInfoEditExpressiveState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onTypeChange: (Int) -> Unit,
    onCoverUrlChange: (String) -> Unit,
    onIntroChange: (String) -> Unit,
    onChangeCover: () -> Unit,
    onSelectLocalCover: () -> Unit,
    onRefreshCover: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typeLabels = listOf("文字", "有聲", "圖片", "影片")

    ThumbFirstScaffold(
        modifier = modifier,
        bottomBar = {
            ExpressiveBottomActionBar(
                isLeftHanded = state.isLeftHanded,
                fab = { height ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(height / 2))
                            .clickable(enabled = state.canSave, onClick = onSave),
                        shape = RoundedCornerShape(height / 2),
                        color = if (state.canSave) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (state.canSave) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        shadowElevation = 6.dp,
                    ) {
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.action_save),
                            )
                        }
                    }
                },
                capsuleContent = {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onBack),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(R.string.book_info_edit),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
            )
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Text(
                    text = stringResource(R.string.book_info_edit),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            item(key = "basic") {
                Column {
                    ExpressiveSectionHeader(title = stringResource(R.string.book_info))
                    ExpressiveSectionCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = state.name,
                                onValueChange = onNameChange,
                                label = { Text(stringResource(R.string.book_name)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = state.author,
                                onValueChange = onAuthorChange,
                                label = { Text(stringResource(R.string.author)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                typeLabels.forEachIndexed { index, label ->
                                    FilterChip(
                                        selected = state.typeIndex == index,
                                        onClick = { onTypeChange(index) },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "cover") {
                Column {
                    ExpressiveSectionHeader(title = stringResource(R.string.cover_path))
                    ExpressiveSectionCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = state.coverUrl,
                                onValueChange = onCoverUrlChange,
                                label = { Text(stringResource(R.string.cover_path)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CoverToolChip(
                                    icon = Icons.Rounded.Image,
                                    label = stringResource(R.string.change_cover_source),
                                    onClick = onChangeCover,
                                    modifier = Modifier.weight(1f),
                                )
                                CoverToolChip(
                                    icon = Icons.Rounded.FolderOpen,
                                    label = stringResource(R.string.select_local_image),
                                    onClick = onSelectLocalCover,
                                    modifier = Modifier.weight(1f),
                                )
                                CoverToolChip(
                                    icon = Icons.Rounded.Refresh,
                                    label = stringResource(R.string.refresh),
                                    onClick = onRefreshCover,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "intro") {
                Column {
                    ExpressiveSectionHeader(title = stringResource(R.string.book_intro))
                    ExpressiveSectionCard {
                        OutlinedTextField(
                            value = state.intro,
                            onValueChange = onIntroChange,
                            minLines = 4,
                            maxLines = 10,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverToolChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}
