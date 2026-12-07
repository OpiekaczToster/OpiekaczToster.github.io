package com.opiekacztoster.navidrome.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveTransitionPlannerTest {
    @Test
    fun similarTemposGetLongerTransitionsThanDistantTempos() {
        val similar = AdaptiveTransitionPlanner.durationMs(120, 118)
        val distant = AdaptiveTransitionPlanner.durationMs(120, 60)

        assertTrue(similar > distant)
        assertTrue(similar in 2_500L..10_000L)
        assertTrue(distant in 2_500L..10_000L)
    }

    @Test
    fun missingOrOutOfRangeTempoUsesSafeFallback() {
        assertEquals(AdaptiveTransitionPlanner.FALLBACK_DURATION_MS, AdaptiveTransitionPlanner.durationMs(null, 120))
        assertEquals(AdaptiveTransitionPlanner.FALLBACK_DURATION_MS, AdaptiveTransitionPlanner.durationMs(20, 120))
    }

    @Test
    fun userScaleAdjustsTransitionLengthWithinSafeBounds() {
        val shorter = AdaptiveTransitionPlanner.durationMs(120, 120, 0.5f)
        val default = AdaptiveTransitionPlanner.durationMs(120, 120)
        val longer = AdaptiveTransitionPlanner.durationMs(120, 120, 1.5f)

        assertTrue(shorter < default)
        assertTrue(longer > default)
        assertTrue(AdaptiveTransitionPlanner.durationMs(120, 120, Float.NaN) in 2_500L..10_000L)
    }
}
