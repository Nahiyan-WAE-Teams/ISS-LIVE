package com.example.playback.ui

import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.playback.api.PlaybackSurfaceHost

@Composable
fun PlaybackSurface(
    surfaceHost: PlaybackSurfaceHost,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        key(surfaceHost) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    surfaceHost.createSurfaceView(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                onRelease = { view ->
                    surfaceHost.detachSurfaceView(view)
                }
            )
        }
    }
}
