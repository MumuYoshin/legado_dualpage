package io.legado.app.ui.qrcode

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.TopNonlinearScrim

data class QrCodeExpressiveState(
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

/**
 * Edge-to-edge Expressive scanner overlay (`TopNonlinearScrim` + bottom gallery/back hub)
 * for [QrCodeActivity] (`Tier 5.4`), keeping the camera scanning core untouched.
 */
@Composable
fun QrCodeExpressiveOverlay(
    state: QrCodeExpressiveState,
    onBack: () -> Unit,
    onPickFromGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        TopNonlinearScrim(
            color = Color(0xFF0A0B0E),
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(
                    horizontal = io.legado.app.ui.compose.components.ExpressiveBottomBarHorizontalPadding,
                    vertical = io.legado.app.ui.compose.components.ExpressiveBottomBarVerticalPadding,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ExpressiveBottomActionBar(
                modifier = Modifier.widthIn(max = ExpressiveMaxOverlayWidth),
                isLeftHanded = state.isLeftHanded,
                fab = { hubHeight ->
                    ExpressiveHubFab(
                        icon = Icons.Rounded.PhotoLibrary,
                        contentDescription = stringResource(R.string.gallery),
                        onClick = onPickFromGallery,
                        size = hubHeight,
                    )
                },
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.scan_qr_code),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                )
            }
        }
    }
}
