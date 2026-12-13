package com.example.feature.sources.ui

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BubbleCard
import com.example.core.designsystem.BubbleIconButton
import com.example.core.designsystem.IssTokens
import com.example.core.designsystem.LocalIssColors
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusTone
import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamSource
import com.example.feature.live.ui.sourceAvailabilityVisuals
import com.example.feature.sources.viewmodel.SourcesUiState

@Composable
fun SourcesScreen(
    uiState: SourcesUiState,
    onSelectSource: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val issColors = LocalIssColors.current
    val availableCount = uiState.sources.count { it.availability == StreamAvailability.AVAILABLE }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = IssTokens.ScreenHorizontalPadding),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(IssTokens.Space12),
            contentPadding = PaddingValues(top = IssTokens.Space16, bottom = 108.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sources_screen_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(IssTokens.Space4))
                        Text(
                            text = stringResource(R.string.sources_screen_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(IssTokens.Space12))
                        StatusPill(
                            text = stringResource(
                                R.string.sources_summary_available,
                                availableCount,
                                uiState.sources.size
                            ),
                            tone = if (availableCount > 0) StatusTone.LIVE else StatusTone.NEUTRAL,
                            icon = Icons.Rounded.Sensors
                        )
                    }
                    Spacer(modifier = Modifier.width(IssTokens.Space12))
                    if (uiState.isRefreshing) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, issColors.subtleBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        BubbleIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh_sources),
                            onClick = onRefresh,
                            containerColor = MaterialTheme.colorScheme.surface,
                            iconTint = MaterialTheme.colorScheme.primary,
                            borderColor = issColors.highlightRim.copy(alpha = 0.5f),
                            size = 48.dp,
                            cornerRadius = 18.dp,
                            modifier = Modifier.testTag("refresh_sources_button")
                        )
                    }
                }
            }

            if (!uiState.isOnline) {
                item {
                    BubbleCard(
                        containerColor = issColors.warningContainer,
                        borderColor = issColors.warning.copy(alpha = 0.55f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(IssTokens.Space12)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(issColors.warning.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WifiOff,
                                    contentDescription = null,
                                    tint = issColors.warning
                                )
                            }
                            Text(
                                text = stringResource(R.string.msg_network_offline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            items(uiState.sources, key = { it.id }) { source ->
                DetailedSourceCard(
                    source = source,
                    isSelected = source.id == uiState.selectedSourceId,
                    onClick = { onSelectSource(source.id) }
                )
            }
        }
    }
}

@Composable
private fun DetailedSourceCard(
    source: StreamSource,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val issColors = LocalIssColors.current
    val isOfflineOrUnavailable = source.availability == StreamAvailability.UNAVAILABLE ||
        source.availability == StreamAvailability.TEMPORARILY_OFFLINE

    BubbleCard(
        modifier = Modifier.testTag("sources_list_item_${source.id}"),
        containerColor = if (isSelected) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        borderColor = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            issColors.subtleBorder
        },
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(IssTokens.Space12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        issColors.recessedTrack
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        } else {
                            issColors.subtleBorder
                        }
                    ),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SatelliteAlt,
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = source.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = source.provider,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(IssTokens.Space8))
            val (label, tone, icon) = sourceAvailabilityVisuals(source.availability)
            StatusPill(text = label, tone = tone, icon = icon)
        }

        if (!source.description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(IssTokens.Space12))
            Text(
                text = source.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isOfflineOrUnavailable) {
            Spacer(modifier = Modifier.height(IssTokens.Space12))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = issColors.warningContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, issColors.warning.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(IssTokens.Space8)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = issColors.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = source.statusNote ?: stringResource(R.string.source_unavailable_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = issColors.warning
                    )
                }
            }
        } else if (!source.statusNote.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(IssTokens.Space8))
            Text(
                text = source.statusNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(IssTokens.Space12))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelected) {
                StatusPill(
                    text = stringResource(R.string.source_selected_badge),
                    tone = StatusTone.ACTIVE,
                    icon = Icons.Rounded.CheckCircle
                )
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            source.lastCheckedEpochMs?.let { checked ->
                val relative = DateUtils.getRelativeTimeSpanString(
                    checked,
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS
                ).toString()
                Surface(
                    shape = RoundedCornerShape(IssTokens.PillRadius),
                    color = issColors.recessedTrack,
                    border = BorderStroke(1.dp, issColors.subtleBorder.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = stringResource(R.string.label_last_checked_format, relative),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
