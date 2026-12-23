package io.legado.app.ui.book.source.edit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.ui.compose.components.ExpressiveBottomActionBar
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.SteplessOverlaySheet

/**
 * Default quick-insert rule syntax tokens shown above the keyboard in the Book Source
 * multi-field editor (`Tier 5.3c`).
 */
val DefaultRuleQuickInsertTokens: List<String> = listOf(
    "&&", "||", "%%", "##", "{{}}", "@js:", "@css:", "text", "href", "src", "class.", "tag.", "id.",
)

data class BookSourceEditExpressiveState(
    val sourceTitle: String = "",
    val hasLogin: Boolean = false,
    val isMoreSheetOpen: Boolean = false,
    val isLeftHanded: Boolean = false,
    val amoledPureBlack: Boolean = false,
    val quickTokens: List<String> = DefaultRuleQuickInsertTokens,
)

data class BookSourceEditExpressiveActions(
    val onBack: () -> Unit,
    val onSave: () -> Unit,
    val onDebug: () -> Unit,
    val onFullscreenEdit: () -> Unit,
    val onInsertToken: (String) -> Unit,
    val onToggleMoreSheet: () -> Unit,
    val onCopySource: () -> Unit,
    val onPasteSource: () -> Unit,
    val onShareStr: () -> Unit,
    val onShareQr: () -> Unit,
    val onImportQr: () -> Unit,
    val onClearCookie: () -> Unit,
    val onSetVariable: () -> Unit,
    val onLogin: () -> Unit,
    val onSearch: () -> Unit,
    val onShowLog: () -> Unit,
    val onShowHelp: () -> Unit,
)

/**
 * Bottom-anchored Expressive editor frame + quick-insert rule token strip for
 * [BookSourceEditActivity] (`Tier 5.3c`), leaving the multi-field rule editor core intact.
 */
@Composable
fun BookSourceEditExpressiveBar(
    state: BookSourceEditExpressiveState,
    actions: BookSourceEditExpressiveActions,
    modifier: Modifier = Modifier,
) {
    val navPlusIme = WindowInsets.navigationBars.union(WindowInsets.ime)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(navPlusIme)
            .padding(
                horizontal = io.legado.app.ui.compose.components.ExpressiveBottomBarHorizontalPadding,
                vertical = io.legado.app.ui.compose.components.ExpressiveBottomBarVerticalPadding,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = state.isMoreSheetOpen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth(),
        ) {
            SteplessOverlaySheet(
                initialHeight = 340.dp,
                minHeight = 200.dp,
                maxHeight = 480.dp,
                onDismissByDrag = actions.onToggleMoreSheet,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.sourceTitle.ifBlank { stringResource(R.string.edit_book_source) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = actions.onToggleMoreSheet) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    if (state.hasLogin) {
                        EditSourceMoreItem(stringResource(R.string.login)) {
                            actions.onToggleMoreSheet(); actions.onLogin()
                        }
                    }
                    EditSourceMoreItem(stringResource(R.string.search)) {
                        actions.onToggleMoreSheet(); actions.onSearch()
                    }
                    EditSourceMoreItem(stringResource(R.string.copy_source)) {
                        actions.onToggleMoreSheet(); actions.onCopySource()
                    }
                    EditSourceMoreItem(stringResource(R.string.paste_source)) {
                        actions.onToggleMoreSheet(); actions.onPasteSource()
                    }
                    EditSourceMoreItem(stringResource(R.string.set_source_variable)) {
                        actions.onToggleMoreSheet(); actions.onSetVariable()
                    }
                    EditSourceMoreItem(stringResource(R.string.cookie)) {
                        actions.onToggleMoreSheet(); actions.onClearCookie()
                    }
                    EditSourceMoreItem(stringResource(R.string.import_by_qr_code)) {
                        actions.onToggleMoreSheet(); actions.onImportQr()
                    }
                    EditSourceMoreItem(stringResource(R.string.str_share)) {
                        actions.onToggleMoreSheet(); actions.onShareStr()
                    }
                    EditSourceMoreItem(stringResource(R.string.qr_share)) {
                        actions.onToggleMoreSheet(); actions.onShareQr()
                    }
                    EditSourceMoreItem(stringResource(R.string.log)) {
                        actions.onToggleMoreSheet(); actions.onShowLog()
                    }
                    EditSourceMoreItem(stringResource(R.string.help)) {
                        actions.onToggleMoreSheet(); actions.onShowHelp()
                    }
                }
            }
        }

        // Thumb-friendly quick-insert rule token strip sitting flush above the bottom bar / IME
        Row(
            modifier = Modifier
                .widthIn(max = ExpressiveMaxOverlayWidth)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            state.quickTokens.forEach { token ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { actions.onInsertToken(token) },
                ) {
                    Text(
                        text = token,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        ExpressiveBottomActionBar(
            modifier = Modifier.widthIn(max = ExpressiveMaxOverlayWidth),
            isLeftHanded = state.isLeftHanded,
            fab = { hubHeight ->
                ExpressiveHubFab(
                    icon = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.action_save),
                    onClick = actions.onSave,
                    size = hubHeight,
                    isHighlighted = true,
                )
            },
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onBack),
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
                text = state.sourceTitle.ifBlank { stringResource(R.string.edit_book_source) },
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
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onFullscreenEdit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = stringResource(R.string.edit_content),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onDebug),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = stringResource(R.string.debug_source),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = actions.onToggleMoreSheet),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.more_menu),
                    tint = if (state.isMoreSheetOpen) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun EditSourceMoreItem(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        )
    }
}
