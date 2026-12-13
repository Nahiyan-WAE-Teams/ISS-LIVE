package com.example.feature.live.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BubbleButton
import com.example.core.designsystem.BubbleButtonStyle
import com.example.core.designsystem.BubbleIconButton
import com.example.core.designsystem.IssTokens
import com.example.core.designsystem.LocalIssColors
import com.example.core.designsystem.SpaceNavyBackground
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusTone
import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackErrorType
import com.example.domain.model.PlaybackState
import com.example.playback.api.PlaybackSurfaceHost
import com.example.playback.ui.PlaybackSurface
import kotlinx.coroutines.delay

@Composable
fun VideoBubblePlayer(
    surfaceHost: PlaybackSurfaceHost,
    playbackState: PlaybackState,
    activeEngine: EngineType,
    isMuted: Boolean,
    isFullscreen: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = IssTokens.LargeBubbleRadius,
    streamTitle: String? = null
) {
    var controlsVisible by remember { mutableStateOf(true) }
    val isActivelyPlaying = playbackState is PlaybackState.Playing

    LaunchedEffect(controlsVisible, playbackState) {
        if (controlsVisible && isActivelyPlaying) {
            delay(3_500L)
            controlsVisible = false
        }
    }

    val issColors = LocalIssColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            issColors.highlightRim.copy(alpha = 0.75f),
            issColors.subtleBorder.copy(alpha = 0.85f)
        )
    )

    Surface(
        modifier = modifier
            .then(
                if (isFullscreen) {
                    Modifier
                } else {
                    Modifier.shadow(
                        elevation = 14.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.4f)
                    )
                }
            )
            .clip(shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { controlsVisible = !controlsVisible }
            ),
        shape = shape,
        color = SpaceNavyBackground,
        border = if (isFullscreen) null else BorderStroke(1.25.dp, rimBrush)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val showVideoSurface = playbackState is PlaybackState.Connecting ||
                playbackState is PlaybackState.Buffering ||
                playbackState is PlaybackState.Playing ||
                playbackState is PlaybackState.Paused

            if (showVideoSurface) {
                PlaybackSurface(
                    surfaceHost = surfaceHost,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_orbital_backdrop),
                    contentDescription = stringResource(R.string.idle_prompt_title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x55060B15),
                                    Color(0xD6060B15)
                                )
                            )
                        )
                )
            }

            // Center state overlays
            when (playbackState) {
                is PlaybackState.Idle -> {
                    IdleOverlay(
                        onPlay = onTogglePlayPause,
                        isFullscreen = isFullscreen,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is PlaybackState.Resolving,
                is PlaybackState.Connecting,
                is PlaybackState.Buffering,
                is PlaybackState.Reconnecting -> {
                    val label = when (playbackState) {
                        is PlaybackState.Resolving -> stringResource(R.string.msg_resolving_source)
                        is PlaybackState.Connecting -> stringResource(R.string.msg_connecting)
                        is PlaybackState.Buffering -> stringResource(R.string.msg_buffering)
                        is PlaybackState.Reconnecting -> stringResource(R.string.msg_reconnecting)
                    }
                    LoadingOverlay(
                        message = label,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is PlaybackState.Unavailable -> {
                    ErrorOrUnavailableOverlay(
                        title = stringResource(R.string.status_unavailable),
                        message = playbackState.message,
                        isOffline = false,
                        onRetry = onRetry,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is PlaybackState.Failed -> {
                    val isOffline = playbackState.error.type == PlaybackErrorType.NETWORK_OFFLINE
                    ErrorOrUnavailableOverlay(
                        title = if (isOffline) {
                            stringResource(R.string.network_offline)
                        } else {
                            stringResource(R.string.status_offline)
                        },
                        message = playbackState.error.message,
                        isOffline = isOffline,
                        onRetry = onRetry,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is PlaybackState.Playing,
                is PlaybackState.Paused -> Unit
            }

            // Tap-to-show bubble overlay controls
            val showInteractiveOverlay = controlsVisible && (
                playbackState is PlaybackState.Playing ||
                    playbackState is PlaybackState.Paused ||
                    playbackState is PlaybackState.Buffering ||
                    playbackState is PlaybackState.Connecting
                )

            AnimatedVisibility(
                visible = showInteractiveOverlay,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xA6060B15),
                                    Color(0x18060B15),
                                    Color(0xB8060B15)
                                )
                            )
                        )
                        .padding(IssTokens.Space16)
                ) {
                    // Top bar inside video bubble
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(IssTokens.Space8),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val (statusText, statusTone) = playbackStatusBadge(playbackState)
                            StatusPill(text = statusText, tone = statusTone)
                            StatusPill(
                                text = if (activeEngine == EngineType.MEDIA3) {
                                    stringResource(R.string.settings_backend_media3)
                                } else {
                                    stringResource(R.string.settings_backend_libvlc)
                                },
                                tone = StatusTone.NEUTRAL,
                                showDot = false
                            )
                        }

                        if (isFullscreen && !streamTitle.isNullOrBlank()) {
                            Text(
                                text = streamTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = IssTokens.Space12)
                            )
                        }
                    }

                    // Center sculpted double-ring Play/Pause bubble
                    if (playbackState is PlaybackState.Playing || playbackState is PlaybackState.Paused) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(Color(0x5572C8F5))
                                .padding(5.dp)
                                .clip(CircleShape)
                                .background(Color(0xDF111D2F))
                                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                                .testTag(if (isFullscreen) "play_pause_button" else "video_overlay_play_pause")
                                .clickable(onClick = onTogglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (playbackState is PlaybackState.Playing) {
                                    Icons.Rounded.Pause
                                } else {
                                    Icons.Rounded.PlayArrow
                                },
                                contentDescription = if (playbackState is PlaybackState.Playing) {
                                    stringResource(R.string.action_pause)
                                } else {
                                    stringResource(R.string.action_resume)
                                },
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    // Bottom floating Bubble-Box capsule controls
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xCC0D1727),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BubbleIconButton(
                                icon = if (isMuted) {
                                    Icons.AutoMirrored.Rounded.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = if (isMuted) {
                                    stringResource(R.string.action_unmute)
                                } else {
                                    stringResource(R.string.action_mute)
                                },
                                onClick = onToggleMute,
                                containerColor = Color(0x881F324B),
                                iconTint = Color.White,
                                borderColor = Color.White.copy(alpha = 0.18f),
                                size = 44.dp,
                                cornerRadius = 16.dp,
                                modifier = Modifier.testTag(
                                    if (isFullscreen) "mute_button" else "overlay_mute_button"
                                )
                            )

                            BubbleIconButton(
                                icon = if (isFullscreen) {
                                    Icons.Rounded.FullscreenExit
                                } else {
                                    Icons.Rounded.Fullscreen
                                },
                                contentDescription = if (isFullscreen) {
                                    stringResource(R.string.action_exit_fullscreen)
                                } else {
                                    stringResource(R.string.action_fullscreen)
                                },
                                onClick = onToggleFullscreen,
                                containerColor = Color(0x881F324B),
                                iconTint = Color.White,
                                borderColor = Color.White.copy(alpha = 0.18f),
                                size = 44.dp,
                                cornerRadius = 16.dp,
                                modifier = Modifier.testTag(
                                    if (isFullscreen) "fullscreen_button" else "overlay_fullscreen_button"
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IdleOverlay(
    onPlay: () -> Unit,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(IssTokens.Space20),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                .padding(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .testTag(if (isFullscreen) "play_pause_button" else "video_idle_play_button")
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.action_play),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(modifier = Modifier.height(IssTokens.Space12))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xB809101D),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.idle_prompt_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.idle_prompt_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD5E1F0),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LoadingOverlay(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.padding(IssTokens.Space16),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xD9111D2F),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = IssTokens.Space20, vertical = IssTokens.Space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(IssTokens.Space12))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )
        }
    }
}

@Composable
private fun ErrorOrUnavailableOverlay(
    title: String,
    message: String,
    isOffline: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .padding(IssTokens.Space16)
            .fillMaxWidth(0.9f),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xDB0E1828),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = IssTokens.Space16, vertical = IssTokens.Space16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isOffline) {
                            LocalIssColors.current.warningContainer
                        } else {
                            LocalIssColors.current.errorContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isOffline) Icons.Rounded.WifiOff else Icons.Rounded.SensorsOff,
                    contentDescription = null,
                    tint = if (isOffline) LocalIssColors.current.warning else LocalIssColors.current.error,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(IssTokens.Space8))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(IssTokens.Space4))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD5E1F0),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(IssTokens.Space12))
            BubbleButton(
                text = stringResource(R.string.action_retry),
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
                style = BubbleButtonStyle.PRIMARY,
                cornerRadius = IssTokens.PillRadius,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier.testTag("retry_button")
            )
        }
    }
}

@Composable
fun playbackStatusBadge(playbackState: PlaybackState): Pair<String, StatusTone> {
    return when (playbackState) {
        is PlaybackState.Idle -> stringResource(R.string.status_ready) to StatusTone.NEUTRAL
        is PlaybackState.Resolving -> stringResource(R.string.status_resolving) to StatusTone.ACTIVE
        is PlaybackState.Connecting -> stringResource(R.string.status_connecting) to StatusTone.ACTIVE
        is PlaybackState.Buffering -> stringResource(R.string.status_buffering) to StatusTone.WARNING
        is PlaybackState.Playing -> {
            if (playbackState.isLive) {
                stringResource(R.string.status_live) to StatusTone.LIVE
            } else {
                stringResource(R.string.status_ready) to StatusTone.LIVE
            }
        }
        is PlaybackState.Paused -> stringResource(R.string.status_paused) to StatusTone.NEUTRAL
        is PlaybackState.Reconnecting -> stringResource(R.string.status_reconnecting) to StatusTone.WARNING
        is PlaybackState.Unavailable -> stringResource(R.string.status_unavailable) to StatusTone.WARNING
        is PlaybackState.Failed -> stringResource(R.string.status_offline) to StatusTone.ERROR
    }
}
