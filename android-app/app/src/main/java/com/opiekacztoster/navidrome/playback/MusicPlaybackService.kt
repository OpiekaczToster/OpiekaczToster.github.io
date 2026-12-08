package com.opiekacztoster.navidrome.playback

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlin.math.sqrt

class MusicPlaybackService : MediaSessionService() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var players: List<ExoPlayer>
    private lateinit var mediaSession: MediaSession
    private lateinit var audioManager: AudioManager
    private lateinit var audioFocusRequest: AudioFocusRequest
    private var activePlayerIndex = 0
    private var transitioning = false
    private var hasAudioFocus = false
    private var handlingAudioFocusChange = false
    private var resumeOnAudioFocusGain = false
    private var transitionStartMs = 0L
    private var transitionDurationMs = 0L
    private var scheduledForIndex = C.INDEX_UNSET

    private val activePlayer: ExoPlayer
        get() = players[activePlayerIndex]
    private val incomingPlayer: ExoPlayer
        get() = players[1 - activePlayerIndex]

    private val transitionTick = object : Runnable {
        override fun run() {
            if (!transitioning) return
            val progress = (
                (SystemClock.elapsedRealtime() - transitionStartMs).toFloat() /
                    transitionDurationMs
                ).coerceIn(0f, 1f)
            activePlayer.volume = sqrt(1f - progress)
            incomingPlayer.volume = sqrt(progress)

            if (progress >= 1f) {
                finishTransition()
            } else {
                handler.postDelayed(this, CROSSFADE_TICK_MS)
            }
        }
    }

    private val queueMonitor = object : Runnable {
        override fun run() {
            maybeStartTransition()
            handler.postDelayed(this, QUEUE_CHECK_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val focusAudioAttributes = android.media.AudioAttributes.Builder()
            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(focusAudioAttributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(::onAudioFocusChange, handler)
            .build()
        players = List(2) {
            ExoPlayer.Builder(this).build().apply {
                setAudioAttributes(audioAttributes, false)
                setHandleAudioBecomingNoisy(true)
                addListener(createPlayerListener(this))
            }
        }
        mediaSession = MediaSession.Builder(this, activePlayer)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult {
                    return if (controller.isTrusted) {
                        super.onConnect(session, controller)
                    } else {
                        MediaSession.ConnectionResult.reject()
                    }
                }
            })
            .build()
        handler.post(queueMonitor)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession =
        mediaSession

    override fun onDestroy() {
        handler.removeCallbacks(queueMonitor)
        handler.removeCallbacks(transitionTick)
        audioManager.abandonAudioFocusRequest(audioFocusRequest)
        players.forEach(ExoPlayer::release)
        mediaSession.release()
        super.onDestroy()
    }

    private fun maybeStartTransition() {
        if (transitioning && !PlaybackPreferences.adaptiveTransitionsEnabled(this)) {
            cancelTransition()
            return
        }
        if (
            transitioning ||
            !PlaybackPreferences.adaptiveTransitionsEnabled(this) ||
            !activePlayer.isPlaying
        ) {
            return
        }
        val nextIndex = activePlayer.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET || nextIndex == scheduledForIndex) return

        val durationMs = activePlayer.duration
        if (durationMs <= 0L || durationMs == C.TIME_UNSET) return

        val currentItem = activePlayer.currentMediaItem ?: return
        val nextItem = activePlayer.getMediaItemAt(nextIndex)
        val crossfadeMs = AdaptiveTransitionPlanner.durationMs(
            currentItem.mediaMetadata.extras?.getInt(EXTRA_BPM)?.takeIf { it > 0 },
            nextItem.mediaMetadata.extras?.getInt(EXTRA_BPM)?.takeIf { it > 0 },
            PlaybackPreferences.transitionScale(this),
        )
        if (durationMs - activePlayer.currentPosition > crossfadeMs) return

        scheduledForIndex = nextIndex
        startTransition(nextIndex, crossfadeMs)
    }

    private fun startTransition(nextIndex: Int, durationMs: Long) {
        val outgoing = activePlayer
        val incoming = incomingPlayer
        val outgoingIndex = outgoing.currentMediaItemIndex
        val playlist = List(outgoing.mediaItemCount) { outgoing.getMediaItemAt(it) }
        incoming.setMediaItems(playlist, nextIndex, 0L)
        incoming.volume = 0f
        transitioning = true
        transitionDurationMs = durationMs

        incoming.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState != Player.STATE_READY) return
                incoming.removeListener(this)
                if (
                    !transitioning ||
                    activePlayer !== outgoing ||
                    (!outgoing.isPlaying && outgoing.playbackState != Player.STATE_ENDED) ||
                    outgoing.currentMediaItemIndex != outgoingIndex
                ) {
                    cancelTransition()
                    return
                }
                if (outgoing.playbackState == Player.STATE_ENDED) {
                    incoming.play()
                    finishTransition()
                    return
                }
                val remainingMs = outgoing.duration - outgoing.currentPosition
                if (remainingMs <= 0L) {
                    cancelTransition()
                    return
                }
                transitionDurationMs = minOf(transitionDurationMs, remainingMs)
                transitionStartMs = SystemClock.elapsedRealtime()
                incoming.play()
                handler.post(transitionTick)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                incoming.removeListener(this)
                cancelTransition()
            }
        })
        incoming.prepare()
    }

    private fun finishTransition() {
        val outgoing = activePlayer
        val incoming = incomingPlayer
        transitioning = false
        outgoing.pause()
        outgoing.volume = 1f
        incoming.volume = 1f
        activePlayerIndex = 1 - activePlayerIndex
        mediaSession.setPlayer(activePlayer)
        scheduledForIndex = C.INDEX_UNSET
    }

    private fun cancelTransition() {
        if (!transitioning) return
        handler.removeCallbacks(transitionTick)
        transitioning = false
        scheduledForIndex = C.INDEX_UNSET
        activePlayer.volume = 1f
        incomingPlayer.pause()
        incomingPlayer.volume = 1f
        incomingPlayer.clearMediaItems()
    }

    private fun updateAudioFocus() {
        if (handlingAudioFocusChange) return
        val playbackRequested = transitioning || players.any {
            it.playWhenReady && it.playbackState != Player.STATE_ENDED
        }
        if (playbackRequested) {
            if (hasAudioFocus) return
            hasAudioFocus = audioManager.requestAudioFocus(audioFocusRequest) ==
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (!hasAudioFocus) {
                handlingAudioFocusChange = true
                players.forEach(ExoPlayer::pause)
                handlingAudioFocusChange = false
            }
        } else if (hasAudioFocus) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest)
            hasAudioFocus = false
        }
    }

    private fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                if (resumeOnAudioFocusGain) {
                    resumeOnAudioFocusGain = false
                    activePlayer.play()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            AudioManager.AUDIOFOCUS_LOSS,
            -> {
                resumeOnAudioFocusGain = focusChange != AudioManager.AUDIOFOCUS_LOSS &&
                    players.any { it.playWhenReady && it.playbackState != Player.STATE_ENDED }
                hasAudioFocus = false
                handlingAudioFocusChange = true
                if (transitioning) cancelTransition()
                players.forEach(ExoPlayer::pause)
                handlingAudioFocusChange = false
                if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
                    resumeOnAudioFocusGain = false
                    audioManager.abandonAudioFocusRequest(audioFocusRequest)
                }
            }
        }
    }

    private fun createPlayerListener(player: ExoPlayer) = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            updateAudioFocus()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateAudioFocus()
        }

        override fun onEvents(playerWithEvents: Player, events: Player.Events) {
            if (
                player === activePlayer &&
                transitioning &&
                (events.contains(Player.EVENT_TIMELINE_CHANGED) || !playerWithEvents.isPlaying)
            ) {
                if (playerWithEvents.playbackState == Player.STATE_ENDED) {
                    if (incomingPlayer.isPlaying) finishTransition()
                } else {
                    cancelTransition()
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (player !== activePlayer) return
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && transitioning) {
                cancelTransition()
            }
            scheduledForIndex = C.INDEX_UNSET
        }
    }

    private companion object {
        const val EXTRA_BPM = "com.opiekacztoster.navidrome.BPM"
        const val CROSSFADE_TICK_MS = 50L
        const val QUEUE_CHECK_INTERVAL_MS = 250L
    }
}
