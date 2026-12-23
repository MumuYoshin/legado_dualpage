package io.legado.app.ui.book.info

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.TopNonlinearScrim
import io.legado.app.ui.compose.theme.LocalSameHueColors

/**
 * Thumb-First Expressive BookInfo screen (`ui/book/info/`):
 * - Low-saturation tonal backdrop + nonlinear scrim at top (zero solid AppBar)
 * - Crisp `0.72` ratio cover badge, title, author, status/kind pills
 * - Tonal `ExpressiveSectionCard`s for Intro, Latest Chapter / TOC, Source & Group
 * - Floating thumb-anchored bottom hub capped at `560.dp` with primary circular Read button
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookInfoExpressiveScreen(
    state: BookInfoExpressiveState,
    onBack: () -> Unit,
    onReadClick: () -> Unit,
    onToggleBookshelf: () -> Unit,
    onChangeSource: () -> Unit,
    onOpenToc: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: () -> Unit,
    onSelectGroup: () -> Unit,
    onChangeCover: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onToggleIntroExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val sameHue = LocalSameHueColors.current
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.35f),
                                    bgColor,
                                ),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            // 0.72 ratio cover placeholder / initial badge (same-hue derived)
                            Surface(
                                modifier = Modifier
                                    .width(96.dp)
                                    .aspectRatio(0.72f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onChangeCover),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                tonalElevation = 4.dp,
                                shadowElevation = 6.dp,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = state.displayTitle.firstOrNull()?.toString() ?: "書",
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = state.displayTitle,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.author.isNotBlank()) {
                                    Text(
                                        text = state.author,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (state.inBookshelf) {
                                        InfoPill(
                                            text = stringResource(R.string.remove_from_bookshelf),
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                    state.kinds.take(4).forEach { kind ->
                                        InfoPill(
                                            text = kind,
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.hasIntro) {
                item(key = "intro_card") {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        io.legado.app.ui.compose.components.ExpressiveSectionHeader(
                            title = stringResource(R.string.book_info),
                        )
                        ExpressiveSectionCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .animateContentSize(
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                    .clickable(enabled = state.canToggleIntro, onClick = onToggleIntroExpanded),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = state.intro,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = if (state.introExpanded || !state.canToggleIntro) Int.MAX_VALUE else 5,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.canToggleIntro) {
                                    Text(
                                        text = if (state.introExpanded) "收起" else "展開全部",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "toc_source_card") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    io.legado.app.ui.compose.components.ExpressiveSectionHeader(
                        title = stringResource(R.string.chapter_list),
                    )
                    ExpressiveSectionCard {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (!state.isWebFile) {
                                InfoRow(
                                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                    label = state.tocSummary.ifBlank { stringResource(R.string.toc_s, stringResource(R.string.loading)) },
                                    subLabel = state.latestChapterTitle.takeIf { it.isNotBlank() },
                                    onClick = onOpenToc,
                                )
                            }
                            if (state.originName.isNotBlank()) {
                                InfoRow(
                                    icon = Icons.Rounded.SwapHoriz,
                                    label = state.originName,
                                    subLabel = if (state.canChangeSource) stringResource(R.string.change_origin) else null,
                                    onClick = if (state.canChangeSource) onChangeSource else null,
                                )
                            }
                            if (state.groupName.isNotBlank()) {
                                InfoRow(
                                    icon = Icons.Rounded.Folder,
                                    label = state.groupName,
                                    onClick = onSelectGroup,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "quick_tools") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    io.legado.app.ui.compose.components.ExpressiveSectionHeader(
                        title = stringResource(R.string.more_menu),
                    )
                    ExpressiveSectionCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QuickToolChip(
                                icon = Icons.Rounded.Refresh,
                                label = stringResource(R.string.refresh),
                                onClick = onRefresh,
                                modifier = Modifier.weight(1f),
                            )
                            QuickToolChip(
                                icon = Icons.Rounded.Edit,
                                label = stringResource(R.string.edit),
                                onClick = onEdit,
                                modifier = Modifier.weight(1f),
                            )
                            QuickToolChip(
                                icon = Icons.Rounded.Image,
                                label = stringResource(R.string.change_cover_source),
                                onClick = onChangeCover,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        TopNonlinearScrim(
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Floating thumb-anchored action hub
        val hubHeight = io.legado.app.ui.compose.components.rememberExpressiveBottomHubHeight()
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(
                    horizontal = io.legado.app.ui.compose.components.ExpressiveBottomBarHorizontalPadding,
                    vertical = io.legado.app.ui.compose.components.ExpressiveBottomBarVerticalPadding,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(io.legado.app.ui.compose.components.ExpressiveBottomHubGap),
            ) {
                val actionCapsule: @Composable (Modifier) -> Unit = { capMod ->
                    Surface(
                        modifier = capMod.height(hubHeight),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 4.dp,
                        shadowElevation = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            HubMiniAction(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                onClick = onBack,
                            )
                            HubMiniAction(
                                icon = if (state.inBookshelf) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                contentDescription = stringResource(
                                    if (state.inBookshelf) R.string.remove_from_bookshelf else R.string.add_to_bookshelf,
                                ),
                                highlighted = state.inBookshelf,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleBookshelf()
                                },
                            )
                            if (state.canChangeSource) {
                                HubMiniAction(
                                    icon = Icons.Rounded.SwapHoriz,
                                    contentDescription = stringResource(R.string.change_origin),
                                    onClick = onChangeSource,
                                )
                            }
                            if (!state.isWebFile) {
                                HubMiniAction(
                                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                    contentDescription = stringResource(R.string.chapter_list),
                                    onClick = onOpenToc,
                                )
                            }
                            HubMiniAction(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.more_menu),
                                onClick = onOpenMoreMenu,
                            )
                        }
                    }
                }

                val readOrb: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier.size(hubHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onReadClick()
                                },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shadowElevation = 6.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.start_read),
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.fillMaxSize(),
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = sameHue.progressRingTrack,
                            )
                        }
                    }
                }

                if (state.isLeftHanded) {
                    readOrb()
                    actionCapsule(Modifier.weight(1f))
                } else {
                    actionCapsule(Modifier.weight(1f))
                    readOrb()
                }
            }
        }
    }
}

@Composable
private fun InfoPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    subLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuickToolChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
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

@Composable
private fun HubMiniAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(
                if (highlighted) MaterialTheme.colorScheme.secondaryContainer
                else Color.Transparent,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
