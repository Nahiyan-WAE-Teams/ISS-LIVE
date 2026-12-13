package com.example.feature.live.ui

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BubbleCard
import com.example.core.designsystem.BubbleIconButton
import com.example.core.designsystem.BubbleTileButton
import com.example.core.designsystem.IssTokens
import com.example.core.designsystem.LocalIssColors
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusTone
import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackState
import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamSource
import com.example.feature.live.viewmodel.LiveUiState
import com.example.playback.api.PlaybackSurfaceHost

@Composable
fun LiveScreen(
    uiState: LiveUiState,
    surfaceHost: PlaybackSurfaceHost,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onRetry: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onSelectSource: (String) -> Unit,
    onOpenAllSources: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = IssTokens.ScreenHorizontalPadding)
    ) {
        LiveTopBar(
            isOnline = uiState.isOnline,
            onOpenSettings = onOpenSettings
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isWideLayout = maxWidth >= 720.dp

            if (isWideLayout) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(IssTokens.Space20)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.35f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(IssTokens.Space12)
                    ) {
                        VideoBubblePlayer(
                            surfaceHost = surfaceHost,
                            playbackState = uiState.playbackState,
                            activeEngine = uiState.activeEngine,
                            isMuted = uiState.isMuted,
                            isFullscreen = false,
                            onTogglePlayPause = onTogglePlayPause,
                            onToggleMute = onToggleMute,
                            onToggleFullscreen = onOpenFullscreen,
                            onRetry = onRetry,
                            streamTitle = uiState.selectedSource?.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        )
                        QuickActionBubbleDock(
                            playbackState = uiState.playbackState,
                            isMuted = uiState.isMuted,
                            onTogglePlayPause = onTogglePlayPause,
                            onToggleMute = onToggleMute,
                            onRetry = onRetry,
                            onOpenFullscreen = onOpenFullscreen
                        )
                        CurrentStreamBubble(
                            source = uiState.selectedSource,
                            playbackState = uiState.playbackState,
                            activeEngine = uiState.activeEngine,
                            statusNotice = uiState.statusNotice
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("live_scroll_list"),
                        verticalArrangement = Arrangement.spacedBy(IssTokens.Space12),
                        contentPadding = PaddingValues(bottom = 104.dp)
                    ) {
                        item {
                            SectionHeader(
                                title = stringResource(R.string.section_available_sources),
                                actionLabel = stringResource(R.string.action_view_all_sources),
                                actionIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                                onActionClick = onOpenAllSources,
                                modifier = Modifier.testTag("view_all_sources_button")
                            )
                        }
                        items(uiState.sources, key = { it.id }) { source ->
                            CompactSourceBubble(
                                source = source,
                                isSelected = source.id == uiState.selectedSourceId,
                                onClick = { onSelectSource(source.id) }
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 600.dp)
                            .testTag("live_scroll_list"),
                        verticalArrangement = Arrangement.spacedBy(IssTokens.Space12),
                        contentPadding = PaddingValues(bottom = 108.dp)
                    ) {
                        item {
                            VideoBubblePlayer(
                                surfaceHost = surfaceHost,
                                playbackState = uiState.playbackState,
                                activeEngine = uiState.activeEngine,
                                isMuted = uiState.isMuted,
                                isFullscreen = false,
                                onTogglePlayPause = onTogglePlayPause,
                                onToggleMute = onToggleMute,
                                onToggleFullscreen = onOpenFullscreen,
                                onRetry = onRetry,
                                streamTitle = uiState.selectedSource?.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                            )
                        }

                        item {
                            QuickActionBubbleDock(
                                playbackState = uiState.playbackState,
                                isMuted = uiState.isMuted,
                                onTogglePlayPause = onTogglePlayPause,
                                onToggleMute = onToggleMute,
                                onRetry = onRetry,
                                onOpenFullscreen = onOpenFullscreen
                            )
                        }

                        item {
                            CurrentStreamBubble(
                                source = uiState.selectedSource,
                                playbackState = uiState.playbackState,
                                activeEngine = uiState.activeEngine,
                                statusNotice = uiState.statusNotice
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(IssTokens.Space4))
                            SectionHeader(
                                title = stringResource(R.string.section_available_sources),
                                actionLabel = stringResource(R.string.action_view_all_sources),
                                actionIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                                onActionClick = onOpenAllSources,
                                modifier = Modifier.testTag("view_all_sources_button")
                            )
                        }

                        items(uiState.sources, key = { it.id }) { source ->
                            CompactSourceBubble(
                                source = source,
                                isSelected = source.id == uiState.selectedSourceId,
                                onClick = { onSelectSource(source.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTopBar(
    isOnline: Boolean,
    onOpenSettings: () -> Unit
) {
    val issColors = LocalIssColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = IssTokens.Space12),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IssTokens.Space12)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IssTokens.Space8)
        ) {
            StatusPill(
                text = if (isOnline) {
                    stringResource(R.string.network_online)
                } else {
                    stringResource(R.string.network_offline)
                },
                tone = if (isOnline) StatusTone.ACTIVE else StatusTone.WARNING,
                icon = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff
            )
            BubbleIconButton(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.action_settings),
                onClick = onOpenSettings,
                containerColor = MaterialTheme.colorScheme.surface,
                iconTint = MaterialTheme.colorScheme.onSurface,
                borderColor = issColors.highlightRim.copy(alpha = 0.5f),
                size = 46.dp,
                cornerRadius = 16.dp,
                modifier = Modifier.testTag("settings_button")
            )
        }
    }
}

@Composable
private fun QuickActionBubbleDock(
    playbackState: PlaybackState,
    isMuted: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onRetry: () -> Unit,
    onOpenFullscreen: () -> Unit
) {
    val isPlayingOrLoading = playbackState is PlaybackState.Playing ||
        playbackState is PlaybackState.Buffering ||
        playbackState is PlaybackState.Connecting
    val playLabel = when (playbackState) {
        is PlaybackState.Playing,
        is PlaybackState.Buffering,
        is PlaybackState.Connecting -> stringResource(R.string.dock_pause)
        is PlaybackState.Paused -> stringResource(R.string.dock_resume)
        else -> stringResource(R.string.dock_play)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(IssTokens.Space8)
    ) {
        BubbleTileButton(
            label = playLabel,
            icon = if (isPlayingOrLoading) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            onClick = onTogglePlayPause,
            highlighted = isPlayingOrLoading || playbackState is PlaybackState.Idle,
            modifier = Modifier
                .weight(1f)
                .testTag("play_pause_button")
        )
        BubbleTileButton(
            label = if (isMuted) {
                stringResource(R.string.dock_muted)
            } else {
                stringResource(R.string.dock_mute)
            },
            icon = if (isMuted) {
                Icons.AutoMirrored.Rounded.VolumeOff
            } else {
                Icons.AutoMirrored.Rounded.VolumeUp
            },
            onClick = onToggleMute,
            highlighted = isMuted,
            modifier = Modifier
                .weight(1f)
                .testTag("mute_button")
        )
        BubbleTileButton(
            label = stringResource(R.string.dock_retry),
            icon = Icons.Rounded.Refresh,
            onClick = onRetry,
            highlighted = false,
            modifier = Modifier
                .weight(1f)
                .testTag("quick_retry_button")
        )
        BubbleTileButton(
            label = stringResource(R.string.dock_expand),
            icon = Icons.Rounded.Fullscreen,
            onClick = onOpenFullscreen,
            highlighted = false,
            modifier = Modifier
                .weight(1f)
                .testTag("fullscreen_button")
        )
    }
}

@Composable
private fun CurrentStreamBubble(
    source: StreamSource?,
    playbackState: PlaybackState,
    activeEngine: EngineType,
    statusNotice: String?
) {
    val issColors = LocalIssColors.current
    BubbleCard {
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
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SatelliteAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.section_current_stream),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = source?.title ?: stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (source != null) {
                        Text(
                            text = source.provider,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(IssTokens.Space8))
            val (badgeText, badgeTone) = playbackStatusBadge(playbackState)
            StatusPill(text = badgeText, tone = badgeTone)
        }

        Spacer(modifier = Modifier.height(IssTokens.Space12))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(IssTokens.Space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val engineLabel = when (activeEngine) {
                EngineType.MEDIA3 -> stringResource(R.string.settings_backend_media3)
                EngineType.LIBVLC -> stringResource(R.string.settings_backend_libvlc)
            }
            StatusPill(
                text = stringResource(R.string.label_backend_format, engineLabel),
                tone = StatusTone.NEUTRAL,
                icon = Icons.Rounded.Tune,
                modifier = Modifier
            )

            source?.lastCheckedEpochMs?.let { checkedMs ->
                val relative = DateUtils.getRelativeTimeSpanString(
                    checkedMs,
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (!statusNotice.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(IssTokens.Space8))
            Text(
                text = statusNotice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CompactSourceBubble(
    source: StreamSource,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val issColors = LocalIssColors.current
    BubbleCard(
        modifier = Modifier.testTag("source_card_${source.id}"),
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
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IssTokens.Space12)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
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
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSelected) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = if (isSelected) {
                                stringResource(R.string.source_selected_badge)
                            } else {
                                null
                            },
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = source.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = source.provider,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(IssTokens.Space8))
            val (statusLabel, tone, icon) = sourceAvailabilityVisuals(source.availability)
            StatusPill(
                text = statusLabel,
                tone = tone,
                icon = icon
            )
        }
    }
}

@Composable
fun sourceAvailabilityVisuals(
    availability: StreamAvailability
): Triple<String, StatusTone, androidx.compose.ui.graphics.vector.ImageVector> {
    return when (availability) {
        StreamAvailability.AVAILABLE -> Triple(
            stringResource(R.string.status_available),
            StatusTone.LIVE,
            Icons.Rounded.CloudDone
        )
        StreamAvailability.RESOLVING -> Triple(
            stringResource(R.string.status_resolving),
            StatusTone.ACTIVE,
            Icons.Rounded.HourglassTop
        )
        StreamAvailability.TEMPORARILY_OFFLINE -> Triple(
            stringResource(R.string.status_offline),
            StatusTone.WARNING,
            Icons.Rounded.SensorsOff
        )
        StreamAvailability.UNAVAILABLE -> Triple(
            stringResource(R.string.status_unavailable),
            StatusTone.ERROR,
            Icons.Rounded.CloudOff
        )
        StreamAvailability.UNKNOWN -> Triple(
            stringResource(R.string.status_unknown),
            StatusTone.NEUTRAL,
            Icons.Rounded.Sensors
        )
    }
}
