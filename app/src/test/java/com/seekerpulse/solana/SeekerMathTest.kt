package com.seekerpulse.solana

import org.junit.Assert.assertEquals
import org.junit.Test

class SeekerMathTest {
    @Test
    fun base58EncodesKnown32ByteZeroPubkey() {
        val zeros = ByteArray(32) { 0 }
        assertEquals("11111111111111111111111111111111", Base58.encode(zeros))
    }

    @Test
    fun poolDepthGradingThresholdsAreStrict() {
        assertEquals("Deep Pool", SeekerDataClient.gradePoolDepth(750_000.0))
        assertEquals("Moderate Depth", SeekerDataClient.gradePoolDepth(120_000.0))
        assertEquals("Thin — Small Clips", SeekerDataClient.gradePoolDepth(18_000.0))
    }
}
