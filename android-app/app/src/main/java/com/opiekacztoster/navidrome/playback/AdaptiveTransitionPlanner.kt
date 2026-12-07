package com.opiekacztoster.navidrome.playback

import kotlin.math.abs
import kotlin.math.roundToLong

object AdaptiveTransitionPlanner {
    const val FALLBACK_DURATION_MS = 4_500L
    private const val MIN_DURATION_MS = 2_500L
    private const val MAX_DURATION_MS = 10_000L

    fun durationMs(currentBpm: Int?, nextBpm: Int?, scale: Float = 1f): Long {
        val safeScale = if (scale.isFinite()) scale.coerceIn(0.5f, 1.5f) else 1f
        if (
            currentBpm == null ||
            nextBpm == null ||
            currentBpm !in BPM_RANGE ||
            nextBpm !in BPM_RANGE
        ) {
            return (FALLBACK_DURATION_MS * safeScale).roundToLong()
                .coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
        }

        val fasterBpm = maxOf(currentBpm, nextBpm)
        val similarity = 1.0 - abs(currentBpm - nextBpm).toDouble() / fasterBpm
        val beats = 4.0 + 12.0 * similarity
        val duration = 60_000.0 / fasterBpm * beats * safeScale
        return duration.roundToLong().coerceIn(MIN_DURATION_MS, MAX_DURATION_MS)
    }

    private val BPM_RANGE = 40..240
}
