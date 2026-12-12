package io.legado.app.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class SheetDragState(
    val heightDp: Float,
    val overDragDownDp: Float = 0f,
)

internal fun reduceSheetVerticalDrag(
    state: SheetDragState,
    dragAmountDp: Float,
    minHeightDp: Float,
    maxHeightDp: Float,
    canDismiss: Boolean,
): SheetDragState {
    // Overdrag only exists at the minimum, so upward motion pays it back before resizing.
    val dragDp = if (canDismiss) state.overDragDownDp + dragAmountDp else dragAmountDp
    val heightDp = state.heightDp.coerceIn(minHeightDp, maxHeightDp)
    return SheetDragState(
        heightDp = (heightDp - dragDp).coerceIn(minHeightDp, maxHeightDp),
        overDragDownDp = if (canDismiss) {
            (dragDp - (heightDp - minHeightDp)).coerceAtLeast(0f)
        } else {
            0f
        },
    )
}

internal fun shouldDismissSheetOnDragEnd(
    state: SheetDragState,
    velocityDownDpPerSec: Float,
    dismissOverDragThresholdDp: Float = 32f,
    dismissVelocityThresholdDpPerSec: Float = 900f,
    minHeightDp: Float,
): Boolean = state.overDragDownDp >= dismissOverDragThresholdDp ||
    (state.heightDp <= minHeightDp + 12f && velocityDownDpPerSec >= dismissVelocityThresholdDpPerSec)

/**
 * Non-modal bottom overlay sheet with stepless drag-handle resizing.
 *
 * Designed for the Unified Overlay Slot in `legado-thumb-first-spec`:
 * - Grows directly above the bottom control hub with NO full-screen dimming scrim.
 * - Supports stepless resizing between [minHeight] and [maxHeight], dynamically clamped
 *   against the current viewport height and IME height so short landscape tablets never clip.
 * - Can optionally apply `NavigationBar ∪ IME` padding when hosted standalone.
 */
@Composable
fun SteplessOverlaySheet(
    modifier: Modifier = Modifier,
    initialHeight: Dp = 280.dp,
    minHeight: Dp = 112.dp,
    maxHeight: Dp = 560.dp,
    applySystemAndImeInsets: Boolean = false,
    onDismissByDrag: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val imeBottomDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val chromeReserve = if (applySystemAndImeInsets) 64.dp else 132.dp
    val availableViewportHeight = (screenHeightDp - imeBottomDp - chromeReserve).coerceAtLeast(minHeight)
    val effectiveMaxHeight = minOf(
        maxHeight,
        (availableViewportHeight * 0.78f).coerceAtLeast(minHeight),
    )
    val effectiveInitialHeight = initialHeight.coerceIn(minHeight, effectiveMaxHeight)

    var currentHeight by remember(initialHeight) {
        mutableStateOf(effectiveInitialHeight)
    }
    val clampedHeight = currentHeight.coerceIn(minHeight, effectiveMaxHeight)

    val insetModifier = if (applySystemAndImeInsets) {
        Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(insetModifier)
            .heightIn(min = minHeight, max = effectiveMaxHeight)
            .height(clampedHeight),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Drag handle area supporting stepless vertical resizing
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(initialHeight, minHeight, effectiveMaxHeight, onDismissByDrag) {
                        val canDismiss = onDismissByDrag != null
                        val velocityTracker = VelocityTracker()
                        var dragState = SheetDragState(currentHeight.value)

                        fun resetDrag() {
                            dragState = SheetDragState(currentHeight.value)
                            velocityTracker.resetTracking()
                        }

                        detectVerticalDragGestures(
                            onDragEnd = {
                                val shouldDismiss = canDismiss && shouldDismissSheetOnDragEnd(
                                    state = dragState,
                                    velocityDownDpPerSec = velocityTracker.calculateVelocity().y.toDp().value,
                                    minHeightDp = minHeight.value,
                                )
                                resetDrag()
                                if (shouldDismiss) onDismissByDrag.invoke()
                            },
                            onDragCancel = ::resetDrag,
                            onVerticalDrag = { change, dragAmountPx ->
                                velocityTracker.addPointerInputChange(change)
                                dragState = reduceSheetVerticalDrag(
                                    state = dragState,
                                    dragAmountDp = dragAmountPx.toDp().value,
                                    minHeightDp = minHeight.value,
                                    maxHeightDp = effectiveMaxHeight.value,
                                    canDismiss = canDismiss,
                                )
                                currentHeight = dragState.heightDp.dp
                            },
                        )
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                )
            }
            content()
        }
    }
}
