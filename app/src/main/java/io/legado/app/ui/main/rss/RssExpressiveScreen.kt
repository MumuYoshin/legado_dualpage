package io.legado.app.ui.main.rss

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveEmptyState
import io.legado.app.ui.compose.components.TopNonlinearScrim

data class RssSourceUiItem(
    val sourceUrl: String,
    val sourceName: String,
    val sourceGroup: String,
)

data class RssExpressiveState(
    val items: List<RssSourceUiItem> = emptyList(),
    val groups: List<String> = emptyList(),
    val selectedGroup: String = "",
    val amoledPureBlack: Boolean = false,
) {
    val filteredItems: List<RssSourceUiItem>
        get() = if (selectedGroup.isEmpty()) items
        else items.filter { it.sourceGroup.contains(selectedGroup) }
}

/**
 * Thumb-First Expressive RSS tab screen (`ui/main/rss/`).
 * Leaves bottom padding for MainActivity's shared floating [MainExpressiveNavBar].
 */
@Composable
fun RssExpressiveScreen(
    state: RssExpressiveState,
    onOpenSource: (String) -> Unit,
    onOpenRuleSub: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSourceManage: () -> Unit,
    onSelectGroup: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleItems = state.filteredItems

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header") {
                Text(
                    text = stringResource(R.string.rss),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }

            item(key = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RssQuickActionCard(
                        icon = Icons.Rounded.CloudDownload,
                        label = stringResource(R.string.rule_subscription),
                        onClick = onOpenRuleSub,
                        modifier = Modifier.weight(1f),
                    )
                    RssQuickActionCard(
                        icon = Icons.Rounded.Bookmark,
                        label = stringResource(R.string.favorite),
                        onClick = onOpenFavorites,
                        modifier = Modifier.weight(1f),
                    )
                    RssQuickActionCard(
                        icon = Icons.Rounded.Settings,
                        label = stringResource(R.string.rss_source),
                        onClick = onOpenSourceManage,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (state.groups.isNotEmpty()) {
                item(key = "group_chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "all") {
                            FilterChip(
                                selected = state.selectedGroup.isEmpty(),
                                onClick = { onSelectGroup("") },
                                label = { Text(stringResource(R.string.all)) },
                            )
                        }
                        items(state.groups, key = { it }) { group ->
                            FilterChip(
                                selected = state.selectedGroup == group,
                                onClick = { onSelectGroup(group) },
                                label = { Text(group) },
                            )
                        }
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                item(key = "empty") {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.RssFeed,
                        title = stringResource(R.string.empty),
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }
            } else {
                items(visibleItems, key = { it.sourceUrl }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenSource(item.sourceUrl) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RssFeed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.sourceName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (item.sourceGroup.isNotBlank()) {
                                    Text(
                                        text = item.sourceGroup,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        TopNonlinearScrim(modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun RssQuickActionCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
