package com.example.domain.repository

import com.example.domain.model.ResolvedStream
import com.example.domain.model.StreamSource
import kotlinx.coroutines.flow.StateFlow

sealed interface StreamResolutionResult {
    data class Success(val stream: ResolvedStream) : StreamResolutionResult
    data class Unavailable(
        val reason: String,
        val isTemporary: Boolean = true
    ) : StreamResolutionResult
    data class NetworkError(val message: String) : StreamResolutionResult
}

interface StreamRepository {
    val sources: StateFlow<List<StreamSource>>
    suspend fun refreshAvailability(force: Boolean = false)
    suspend fun resolveStream(sourceId: String): StreamResolutionResult
    fun getSourceById(sourceId: String): StreamSource?
}
