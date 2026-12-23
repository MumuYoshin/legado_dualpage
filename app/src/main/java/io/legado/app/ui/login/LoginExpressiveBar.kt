package io.legado.app.ui.login

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth

data class LoginExpressiveState(
    val title: String = "",
    val isChecking: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
)

/**
 * Bottom-anchored Expressive login bar for [WebViewLoginFragment] (`Tier 5.4`),
 * keeping WebView session and CookieStore handling untouched.
 */
@Composable
fun LoginExpressiveBar(
    state: LoginExpressiveState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onConfirmCookie: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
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
                    icon = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.ok),
                    onClick = onConfirmCookie,
                    size = hubHeight,
                    isBusy = state.isChecking,
                    isHighlighted = true,
                )
            },
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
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
                text = state.title.ifBlank { stringResource(R.string.login) },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.refresh),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
