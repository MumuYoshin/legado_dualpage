package io.legado.app.ui.compose.components

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.utils.getPrefBoolean

/**
 * Hides a legacy XML [titleBar], applies edge-to-edge status-bar top + bottom-hub clearance
 * insets to [contentRoot], and mounts a canonical floating [ExpressiveBottomActionBar] onto the
 * Activity's `android.R.id.content` FrameLayout.
 */
fun Activity.attachExpressiveFloatingBottomBar(
    titleBar: View?,
    contentRoot: View,
    bottomReserveDp: Int = 92,
    fab: (@Composable (height: Dp) -> Unit)? = null,
    capsuleContent: @Composable RowScope.() -> Unit,
): ComposeView {
    titleBar?.visibility = View.GONE
    val density = resources.displayMetrics.density
    val bottomReservePx = (bottomReserveDp * density).toInt()
    val initLeft = contentRoot.paddingLeft
    val initRight = contentRoot.paddingRight
    if (contentRoot is android.view.ViewGroup) {
        contentRoot.clipToPadding = false
    }
    ViewCompat.setOnApplyWindowInsetsListener(contentRoot) { view, insets ->
        val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.setPadding(initLeft, sysBars.top, initRight, sysBars.bottom + bottomReservePx)
        insets
    }
    ViewCompat.requestApplyInsets(contentRoot)

    val isLeftHanded = getPrefBoolean("thumbFirstLeftHanded", false)
    val amoledPureBlack = getPrefBoolean("thumbFirstAmoledBlack", false)
    val composeView = ComposeView(this).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(
                            horizontal = ExpressiveBottomBarHorizontalPadding,
                            vertical = ExpressiveBottomBarVerticalPadding,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveBottomActionBar(
                        modifier = Modifier
                            .widthIn(max = ExpressiveMaxOverlayWidth)
                            .fillMaxWidth(),
                        isLeftHanded = isLeftHanded,
                        fab = fab,
                        capsuleContent = capsuleContent,
                    )
                }
            }
        }
    }
    val decorContent = findViewById<FrameLayout>(android.R.id.content)
    decorContent.addView(
        composeView,
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM,
        ),
    )
    return composeView
}

@Composable
fun ExpressiveCircularFab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ExpressiveHubFab(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        size = size,
    )
}

@Composable
fun ExpressiveCapsuleIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.IconButton(
        onClick = onClick,
        modifier = modifier,
    ) {
        androidx.compose.material3.Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
        )
    }
}
