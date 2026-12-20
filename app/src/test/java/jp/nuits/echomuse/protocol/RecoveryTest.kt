package jp.nuits.echomuse.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class RecoveryTest {
    @Test
    fun delaysDoubleUpToTheLimitAndStartOverAfterSuccess() {
        val backoff = RecoveryBackoff(firstMs = 5_000L, maxMs = 30_000L)
        assertEquals(listOf(5_000L, 10_000L, 20_000L, 30_000L, 30_000L), List(5) { backoff.next() })
        backoff.reset()
        assertEquals(5_000L, backoff.next())
    }

    @Test
    fun restartsOnlyWhenNothingElseIsRetrying() {
        assertEquals(RecoveryStep.RESTART_LINK, recoveryStep(paired = true, linkConnected = true, voiceReady = false))
        assertEquals(RecoveryStep.CLEAR_ERROR, recoveryStep(paired = true, linkConnected = true, voiceReady = true))
        assertEquals(RecoveryStep.NONE, recoveryStep(paired = true, linkConnected = false, voiceReady = false))
        assertEquals(RecoveryStep.NONE, recoveryStep(paired = false, linkConnected = true, voiceReady = true))
    }
}
