package io.legado.app.ui.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StarOutline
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
import io.legado.app.ui.compose.components.ExpressiveBottomBackButton
import io.legado.app.ui.compose.components.ExpressiveItemDivider
import io.legado.app.ui.compose.components.ExpressiveMaxOverlayWidth
import io.legado.app.ui.compose.components.ExpressiveSectionCard
import io.legado.app.ui.compose.components.ExpressiveSectionHeader
import io.legado.app.ui.compose.components.ExpressiveSettingRow
import io.legado.app.ui.compose.components.ThumbFirstScaffold
import io.legado.app.ui.compose.theme.LegadoExpressiveTheme

enum class AboutAction {
    CONTRIBUTORS,
    UPDATE_LOG,
    CHECK_UPDATE,
    CHECK_BETA_UPDATE,
    CRASH_LOG,
    SAVE_LOG,
    CREATE_HEAP_DUMP,
    PRIVACY_POLICY,
    LICENSE,
    DISCLAIMER,
}

@Composable
fun AboutExpressiveScreen(
    versionName: String,
    amoledPureBlack: Boolean,
    isLeftHanded: Boolean,
    onBack: () -> Unit,
    onRate: () -> Unit,
    onShare: () -> Unit,
    onAction: (AboutAction) -> Unit,
) {
    LegadoExpressiveTheme(amoledPureBlack = amoledPureBlack) {
        ThumbFirstScaffold(
            bottomBar = {
                ExpressiveBottomActionBar(isLeftHanded = isLeftHanded) {
                    ExpressiveBottomBackButton(
                        onClick = onBack,
                        contentDescription = stringResource(R.string.back),
                    )
                    Text(
                        text = stringResource(R.string.about),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onRate),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StarOutline,
                            contentDescription = stringResource(R.string.scoring),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onShare),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.share),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            },
        ) { contentPadding ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = ExpressiveMaxOverlayWidth)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = contentPadding.calculateTopPadding() + 4.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "hero") {
                        ExpressiveSectionCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${stringResource(R.string.version)} $versionName",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.about_description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }

                    item(key = "updates_and_community") {
                        ExpressiveSectionCard {
                            ExpressiveSettingRow(
                                title = stringResource(R.string.contributors),
                                subtitle = stringResource(R.string.contributors_summary),
                                leadingIcon = Icons.Rounded.Group,
                                onClick = { onAction(AboutAction.CONTRIBUTORS) },
                            )
                            ExpressiveItemDivider()
                            ExpressiveSettingRow(
                                title = stringResource(R.string.update_log),
                                subtitle = "${stringResource(R.string.version)} $versionName",
                                leadingIcon = Icons.Rounded.History,
                                onClick = { onAction(AboutAction.UPDATE_LOG) },
                            )
                            ExpressiveItemDivider()
                            ExpressiveSettingRow(
                                title = stringResource(R.string.check_update),
                                leadingIcon = Icons.Rounded.Download,
                                onClick = { onAction(AboutAction.CHECK_UPDATE) },
                            )
                            ExpressiveItemDivider()
                            ExpressiveSettingRow(
                                title = stringResource(R.string.check_beta_update),
                                leadingIcon = Icons.Rounded.Download,
                                onClick = { onAction(AboutAction.CHECK_BETA_UPDATE) },
                            )
                        }
                    }

                    item(key = "other") {
                        Column {
                            ExpressiveSectionHeader(title = stringResource(R.string.other))
                            ExpressiveSectionCard {
                                ExpressiveSettingRow(
                                    title = stringResource(R.string.crash_log),
                                    leadingIcon = Icons.Rounded.BugReport,
                                    onClick = { onAction(AboutAction.CRASH_LOG) },
                                )
                                ExpressiveItemDivider()
                                ExpressiveSettingRow(
                                    title = stringResource(R.string.save_log),
                                    leadingIcon = Icons.Rounded.SaveAlt,
                                    onClick = { onAction(AboutAction.SAVE_LOG) },
                                )
                                ExpressiveItemDivider()
                                ExpressiveSettingRow(
                                    title = stringResource(R.string.create_heap_dump),
                                    leadingIcon = Icons.Rounded.Memory,
                                    onClick = { onAction(AboutAction.CREATE_HEAP_DUMP) },
                                )
                                ExpressiveItemDivider()
                                ExpressiveSettingRow(
                                    title = stringResource(R.string.privacy_policy),
                                    leadingIcon = Icons.Rounded.PrivacyTip,
                                    onClick = { onAction(AboutAction.PRIVACY_POLICY) },
                                )
                                ExpressiveItemDivider()
                                ExpressiveSettingRow(
                                    title = stringResource(R.string.license),
                                    leadingIcon = Icons.Rounded.Description,
                                    onClick = { onAction(AboutAction.LICENSE) },
                                )
                                ExpressiveItemDivider()
                                ExpressiveSettingRow(
                                    title = stringResource(R.string.disclaimer),
                                    leadingIcon = Icons.Rounded.Gavel,
                                    onClick = { onAction(AboutAction.DISCLAIMER) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
