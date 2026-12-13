package com.example.playback.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryPolicyTest {

    @Test
    fun `respects bounded maxAttempts`() {
        val policy = RetryPolicy(maxAttempts = 3)
        assertTrue(policy.canRetry(0))
        assertTrue(policy.canRetry(1))
        assertTrue(policy.canRetry(2))
        assertFalse(policy.canRetry(3))
    }

    @Test
    fun `computes capped exponential backoff with deterministic jitter`() {
        val noJitterMid = RetryPolicy(
            maxAttempts = 4,
            baseDelayMs = 1_000L,
            maxDelayMs = 5_000L,
            jitterFraction = 0.2,
            randomDouble = { 0.5 }
        )
        assertEquals(1_000L, noJitterMid.nextDelayMs(0))
        assertEquals(2_000L, noJitterMid.nextDelayMs(1))
        assertEquals(4_000L, noJitterMid.nextDelayMs(2))
        assertEquals(5_000L, noJitterMid.nextDelayMs(3))
    }
}
