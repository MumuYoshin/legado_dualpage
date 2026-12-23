package io.legado.app.ui.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared maximum width cap for bottom floating hubs and non-modal overlay sheets
 * so wide tablets and dual-page landscape layouts stay balanced and ergonomic.
 */
val ExpressiveMaxOverlayWidth: Dp = 560.dp

/**
 * Canonical outer horizontal padding for all bottom floating capsule + FAB hubs.
 */
val ExpressiveBottomBarHorizontalPadding: Dp = 14.dp

/**
 * Canonical outer vertical padding for all bottom floating capsule + FAB hubs.
 */
val ExpressiveBottomBarVerticalPadding: Dp = 10.dp

/**
 * Canonical horizontal gap between the floating capsule and the circular FAB.
 */
val ExpressiveBottomHubGap: Dp = 10.dp

/**
 * Computes the thumb-zone bottom hub height (~8% of viewport height, clamped to 56..64dp)
 * per `thumb-first-expressive-ui` Principle 2.
 */
fun computeBottomHubHeightDp(screenHeightDp: Int): Float =
    (screenHeightDp * 0.08f).coerceIn(56f, 64f)

/**
 * Resolves the canonical bottom floating capsule height & circular FAB diameter for the current
 * window so every screen shares identical vertical capsule height and FAB size.
 */
@Composable
fun rememberExpressiveBottomHubHeight(): Dp =
    computeBottomHubHeightDp(LocalConfiguration.current.screenHeightDp).dp

/**
 * Mirrors an ordered list of horizontal capsule controls when left-handed mode is enabled
 * so the highest-frequency actions always remain closest to the thumb FAB.
 */
fun <T> resolveHandednessOrder(isLeftHanded: Boolean, items: List<T>): List<T> =
    if (isLeftHanded) items.asReversed() else items

/**
 * Edge-to-edge Thumb-First screen scaffold shared across Library, Discovery, Search,
 * Details, Settings, and Management screens.
 *
 * Provides:
 * - Zero solid top AppBar; automatic [TopNonlinearScrim] protecting status bar legibility.
 * - Non-modal Unified Overlay Slot directly above the bottom hub with tap-outside dismissal
 *   so exposed content cannot be accidentally clicked while an overlay is open.
 * - `NavigationBar ∪ IME` union insets so bottom controls sit flush above the keyboard.
 * - [ExpressiveMaxOverlayWidth] width cap for dual-page / tablet landscape balance.
 */
@Composable
fun ThumbFirstScaffold(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.background,
    showTopScrim: Boolean = true,
    topScrimExtraFeather: Dp = 14.dp,
    bottomBarVisible: Boolean = true,
    hasActiveOverlay: Boolean = false,
    onDismissOverlay: () -> Unit = {},
    bottomContentReserve: Dp = 92.dp,
    overlaySlot: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable BoxScope.(contentPadding: PaddingValues) -> Unit,
) {
    val navPlusIme = WindowInsets.navigationBars.union(WindowInsets.ime)
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = navPlusIme.asPaddingValues().calculateBottomPadding()
    val contentPadding = PaddingValues(
        top = statusBarTop + if (showTopScrim) topScrimExtraFeather else 0.dp,
        bottom = bottomInset + bottomContentReserve,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(containerColor),
    ) {
        content(contentPadding)

        if (showTopScrim) {
            TopNonlinearScrim(
                modifier = Modifier.align(Alignment.TopCenter),
                color = containerColor,
                extraFeather = topScrimExtraFeather,
            )
        }

        // Non-modal anti-misclick layer: tapping exposed content dismisses the active overlay
        // without triggering item clicks underneath (`legado-thumb-first-spec` Section 4.2).
        if (hasActiveOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(hasActiveOverlay) {
                        detectTapGestures(onTap = { onDismissOverlay() })
                    },
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth()
                .windowInsetsPadding(navPlusIme)
                .padding(
                    horizontal = ExpressiveBottomBarHorizontalPadding,
                    vertical = ExpressiveBottomBarVerticalPadding,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            overlaySlot()
            if (hasActiveOverlay) {
                Spacer(modifier = Modifier.height(8.dp))
            }
            PersistentBottomCollapse(visible = bottomBarVisible || hasActiveOverlay) {
                bottomBar()
            }
        }
    }
}
