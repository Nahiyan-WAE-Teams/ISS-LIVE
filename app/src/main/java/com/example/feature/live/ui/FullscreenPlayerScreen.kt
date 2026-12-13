package com.example.feature.live.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.core.designsystem.SpaceNavyBackground
import com.example.feature.live.viewmodel.LiveUiState
import com.example.playback.api.PlaybackSurfaceHost

@Composable
fun FullscreenPlayerScreen(
    uiState: LiveUiState,
    surfaceHost: PlaybackSurfaceHost,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onRetry: () -> Unit,
    onExitFullscreen: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    BackHandler(onBack = onExitFullscreen)

    DisposableEffect(context, view) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation
            ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }

        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        controller?.apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = previousOrientation
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpaceNavyBackground)
    ) {
        VideoBubblePlayer(
            surfaceHost = surfaceHost,
            playbackState = uiState.playbackState,
            activeEngine = uiState.activeEngine,
            isMuted = uiState.isMuted,
            isFullscreen = true,
            onTogglePlayPause = onTogglePlayPause,
            onToggleMute = onToggleMute,
            onToggleFullscreen = onExitFullscreen,
            onRetry = onRetry,
            cornerRadius = 0.dp,
            streamTitle = uiState.selectedSource?.title,
            modifier = Modifier.fillMaxSize()
        )
    }
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
