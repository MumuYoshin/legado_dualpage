package io.legado.app.ui.book.changecover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.R
import io.legado.app.data.entities.SearchBook
import io.legado.app.ui.compose.components.ExpressiveHubFab
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.SteplessOverlaySheet
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme
import io.legado.app.ui.widget.image.CoverImageView

/**
 * Non-modal bottom overlay sheet for selecting a book cover with fixed 0.72 aspect-ratio
 * cards and a same-hue progress-ring refresh FAB.
 */
@Composable
fun ChangeCoverExpressiveSheet(
    items: List<SearchBook>,
    searchState: Int,
    amoledPureBlack: Boolean,
    onSelectCover: (String) -> Unit,
    onStartOrStopSearch: () -> Unit,
    onDismiss: () -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onDismiss() })
                    },
            )
            SteplessOverlaySheet(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = ExpressiveMaxOverlayWidth)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                initialHeight = 460.dp,
                minHeight = 240.dp,
                maxHeight = 560.dp,
                applySystemAndImeInsets = true,
                onDismissByDrag = onDismiss,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.change_cover_source),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val (fabIcon, fabDescRes) = when (searchState) {
                        1 -> Icons.Rounded.Stop to R.string.stop
                        2 -> Icons.Rounded.PlayArrow to R.string.resume
                        else -> Icons.Rounded.Refresh to R.string.refresh
                    }
                    ExpressiveHubFab(
                        icon = fabIcon,
                        contentDescription = stringResource(fabDescRes),
                        size = 46.dp,
                        isBusy = searchState == 1,
                        onClick = onStartOrStopSearch,
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(
                        items = items,
                        key = { index, item -> "${item.origin}\u0000${item.coverUrl}\u0000$index" },
                    ) { _, item ->
                        CoverOptionTile(
                            item = item,
                            onClick = {
                                val cover = item.coverUrl
                                if (!cover.isNullOrBlank()) {
                                    onSelectCover(cover)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverOptionTile(
    item: SearchBook,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { ctx ->
                    CoverImageView(ctx)
                },
                update = { coverView ->
                    coverView.load(
                        path = item.coverUrl,
                        name = item.name,
                        author = item.author,
                        sourceOrigin = item.origin,
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
            // Nonlinear bottom scrim (`thumb-first-expressive-ui` Principle 5)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.50f to Color.Transparent,
                            0.78f to Color.Black.copy(alpha = 0.55f),
                            1.0f to Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
            )
            Text(
                text = item.originName,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}
