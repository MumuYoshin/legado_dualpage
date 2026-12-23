package io.legado.app.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveBottomBarHorizontalPadding
import io.legado.app.ui.compose.components.ExpressiveBottomBarVerticalPadding
import io.legado.app.ui.compose.components.ExpressiveBottomHubGap
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.rememberExpressiveBottomHubHeight
import io.legado.app.ui.main.bookshelf.style3.MainTabDestination

/**
 * Shared floating navigation capsule rendered by [MainActivity] when Expressive mode is active
 * on non-bookshelf tabs (`Explore`, `RSS`, `Settings`).
 *
 * Matches the geometry, handedness mirroring, and `560.dp` wide-screen cap of
 * `BottomNavigationHub` so switching between Bookshelf and sibling tabs never jumps back
 * to the legacy XML `BottomNavigationView`.
 */
@Composable
fun MainExpressiveNavBar(
    activeDestination: MainTabDestination,
    showDiscoveryTab: Boolean,
    showRssTab: Boolean,
    isLeftHanded: Boolean,
    onSelectTab: (MainTabDestination) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val navPlusIme = WindowInsets.navigationBars.union(WindowInsets.ime)
    val hubHeight = rememberExpressiveBottomHubHeight()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(navPlusIme)
            .padding(
                horizontal = ExpressiveBottomBarHorizontalPadding,
                vertical = ExpressiveBottomBarVerticalPadding,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ExpressiveBottomHubGap),
        ) {
            val capsule: @Composable (Modifier) -> Unit = { capsuleMod ->
                Surface(
                    modifier = capsuleMod.height(hubHeight),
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
                        val settingsBtn: @Composable () -> Unit = {
                            MainHubIconButton(
                                icon = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.thumb_nav_settings),
                                selected = activeDestination == MainTabDestination.SETTINGS,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(MainTabDestination.SETTINGS)
                                },
                            )
                        }
                        val rssBtn: @Composable () -> Unit = {
                            MainHubIconButton(
                                icon = Icons.Rounded.RssFeed,
                                contentDescription = stringResource(R.string.thumb_nav_rss),
                                selected = activeDestination == MainTabDestination.RSS,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(MainTabDestination.RSS)
                                },
                            )
                        }
                        val exploreBtn: @Composable () -> Unit = {
                            MainHubIconButton(
                                icon = Icons.Rounded.Explore,
                                contentDescription = stringResource(R.string.thumb_nav_explore),
                                selected = activeDestination == MainTabDestination.EXPLORE,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(MainTabDestination.EXPLORE)
                                },
                            )
                        }
                        val bookshelfBtn: @Composable () -> Unit = {
                            MainHubIconButton(
                                icon = Icons.Rounded.AutoStories,
                                contentDescription = stringResource(R.string.thumb_nav_bookshelf),
                                selected = activeDestination == MainTabDestination.BOOKSHELF,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(MainTabDestination.BOOKSHELF)
                                },
                            )
                        }

                        if (isLeftHanded) {
                            bookshelfBtn()
                            if (showDiscoveryTab) exploreBtn()
                            if (showRssTab) rssBtn()
                            settingsBtn()
                        } else {
                            settingsBtn()
                            if (showRssTab) rssBtn()
                            if (showDiscoveryTab) exploreBtn()
                            bookshelfBtn()
                        }
                    }
                }
            }

            val searchOrb: @Composable () -> Unit = {
                Surface(
                    modifier = Modifier
                        .size(hubHeight)
                        .clip(CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSearchClick()
                        },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shadowElevation = 6.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            if (isLeftHanded) {
                searchOrb()
                capsule(Modifier.weight(1f))
            } else {
                capsule(Modifier.weight(1f))
                searchOrb()
            }
        }
    }
}

@Composable
private fun MainHubIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "main_hub_icon_bg",
    )
    val tint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "main_hub_icon_tint",
    )
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}
