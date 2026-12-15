package io.legado.app.ui.compose.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.ui.compose.theme.LocalSameHueColors

/**
 * Generic Thumb-First floating bottom action hub for sub-screens (Search, Explore,
 * Details, Settings, Management, etc.).
 *
 * Consists of a full-width floating pill capsule paired with an optional circular FAB,
 * automatically mirroring left/right positions according to [isLeftHanded].
 */
@Composable
fun ExpressiveBottomActionBar(
    modifier: Modifier = Modifier,
    isLeftHanded: Boolean = false,
    fab: (@Composable (height: Dp) -> Unit)? = null,
    capsuleContent: @Composable RowScope.() -> Unit,
) {
    val hubHeight = computeBottomHubHeightDp(LocalConfiguration.current.screenHeightDp).dp

    val capsule: @Composable (Modifier) -> Unit = { capsuleModifier ->
        Surface(
            modifier = capsuleModifier.height(hubHeight),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                content = capsuleContent,
            )
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (fab == null) {
            capsule(Modifier.fillMaxWidth())
        } else if (isLeftHanded) {
            fab(hubHeight)
            Spacer(modifier = Modifier.width(10.dp))
            capsule(Modifier.weight(1f))
        } else {
            capsule(Modifier.weight(1f))
            Spacer(modifier = Modifier.width(10.dp))
            fab(hubHeight)
        }
    }
}

/**
 * Circular action FAB supporting the same-hue state machine (`thumb-first-expressive-ui`
 * Principle 4): normal icon, active/expanded container, selection counter orb, and
 * non-blocking outer progress ring when [isBusy] is true.
 */
@Composable
fun ExpressiveHubFab(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    isBusy: Boolean = false,
    selectionCount: Int = 0,
    isHighlighted: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val sameHue = LocalSameHueColors.current
    val isSelectionMode = selectionCount > 0

    val targetContainerColor = when {
        isSelectionMode -> MaterialTheme.colorScheme.secondaryContainer
        isHighlighted -> sameHue.deepConfirm
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val targetContentColor = when {
        isSelectionMode -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "expressive_fab_bg",
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            shape = CircleShape,
            color = containerColor,
            contentColor = targetContentColor,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isSelectionMode) {
                    Text(
                        text = selectionCount.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = sameHue.progressRingTrack,
                strokeWidth = 3.dp,
            )
        }
    }
}

/**
 * Thumb-zone back button placed inside [ExpressiveBottomActionBar] so users can navigate
 * back with one hand instead of reaching the top-left corner.
 */
@Composable
fun ExpressiveBottomBackButton(
    onClick: () -> Unit,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
        )
    }
}
