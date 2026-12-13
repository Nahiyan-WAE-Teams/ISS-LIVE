package com.example.playback.api

import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random

class RetryPolicy(
    val maxAttempts: Int = 3,
    private val baseDelayMs: Long = 1_500L,
    private val maxDelayMs: Long = 12_000L,
    private val jitterFraction: Double = 0.2,
    private val randomDouble: () -> Double = { Random.nextDouble() }
) {
    fun canRetry(attemptIndex: Int): Boolean {
        return attemptIndex in 0 until maxAttempts
    }

    fun nextDelayMs(attemptIndex: Int): Long {
        val safeAttempt = attemptIndex.coerceAtLeast(0)
        val exponential = (baseDelayMs * 2.0.pow(safeAttempt.toDouble())).toLong()
        val capped = min(exponential, maxDelayMs)
        val jitterRange = capped * jitterFraction
        val offset = ((randomDouble() * 2.0) - 1.0) * jitterRange
        return (capped + offset).roundToLong().coerceAtLeast(500L)
    }
}
