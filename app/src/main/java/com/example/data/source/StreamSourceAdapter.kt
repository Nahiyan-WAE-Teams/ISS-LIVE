package com.example.data.source

import com.example.domain.model.StreamAvailability
import com.example.domain.model.StreamSource
import com.example.domain.repository.StreamResolutionResult

data class SourceAvailabilityCheck(
    val availability: StreamAvailability,
    val statusNote: String? = null
)

interface StreamSourceAdapter {
    fun supports(source: StreamSource): Boolean
    suspend fun checkAvailability(source: StreamSource): SourceAvailabilityCheck
    suspend fun resolve(source: StreamSource): StreamResolutionResult
}
