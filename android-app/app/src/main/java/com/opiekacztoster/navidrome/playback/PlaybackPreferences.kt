package com.opiekacztoster.navidrome.playback

import android.content.Context

object PlaybackPreferences {
    private const val PREFERENCES_NAME = "playback_preferences"
    private const val KEY_ADAPTIVE_TRANSITIONS = "adaptive_transitions"
    private const val KEY_TRANSITION_SCALE = "transition_scale"

    fun adaptiveTransitionsEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ADAPTIVE_TRANSITIONS, true)

    fun transitionScale(context: Context): Float =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_TRANSITION_SCALE, 1f)
            .coerceIn(0.5f, 1.5f)

    fun setAdaptiveTransitionsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ADAPTIVE_TRANSITIONS, enabled)
            .apply()
    }

    fun setTransitionScale(context: Context, scale: Float) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_TRANSITION_SCALE, scale.coerceIn(0.5f, 1.5f))
            .apply()
    }
}
