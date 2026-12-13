package com.example.playback.api

import android.content.Context
import android.view.View
import com.example.domain.model.EngineType
import com.example.domain.model.PlaybackError
import com.example.domain.model.PlaybackState
import com.example.domain.model.ResolvedStream
import com.example.domain.model.StreamQualityOption
import kotlinx.coroutines.flow.StateFlow

interface PlaybackSurfaceHost {
    fun createSurfaceView(context: Context): View
    fun detachSurfaceView(view: View)
}

interface StreamPlayer : PlaybackSurfaceHost {
    val engineType: EngineType
    val playbackState: StateFlow<PlaybackState>
    val playbackError: StateFlow<PlaybackError?>
    val availableQualities: StateFlow<List<StreamQualityOption>>

    fun play(stream: ResolvedStream, preferredQualityId: String? = null)
    fun pause()
    fun resume()
    fun setVolume(volume: Float)
    fun selectQuality(qualityId: String?)
    fun stop()
    fun release()
}
