package com.holysteps.app.audio

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState

/**
 * Headphone, Bluetooth, car and watch buttons for a playing service, as Hallow, Calm and Spotify have them: a tap on
 * the earbuds pauses or resumes, and next/previous skip where the player has tracks. Uses Android's own media
 * session (no extra library). Active only while its service runs; [release] gives the buttons back to other apps.
 */
class MediaButtons(
    context: Context,
    tag: String,
    private val onPlay: () -> Unit,
    private val onPause: () -> Unit,
    private val onStop: () -> Unit,
    private val onNext: (() -> Unit)? = null,
    private val onPrevious: (() -> Unit)? = null,
) {
    private val session: MediaSession? = runCatching {
        MediaSession(context.applicationContext, tag).apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = this@MediaButtons.onPlay()
                override fun onPause() = this@MediaButtons.onPause()
                override fun onStop() = this@MediaButtons.onStop()
                override fun onSkipToNext() { onNext?.invoke() }
                override fun onSkipToPrevious() { onPrevious?.invoke() }
            })
            isActive = true
        }
    }.getOrNull()

    /** For a media-style notification, so the lock screen shows the controls. */
    val token: MediaSession.Token? get() = session?.sessionToken

    private var last: Pair<String, Boolean>? = null

    /** Shows what's playing to the buttons' owners (car screens, watches) and which buttons work right now. */
    fun update(title: String, subtitle: String, playing: Boolean) {
        val s = session ?: return
        if (last == title to playing) return
        last = title to playing
        var actions = PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or
            (if (playing) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY)
        if (onNext != null) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        if (onPrevious != null) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        runCatching {
            s.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(actions)
                    .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (playing) 1f else 0f)
                    .build()
            )
            s.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
                    .build()
            )
        }
    }

    fun release() {
        session?.let { runCatching { it.isActive = false; it.release() } }
    }
}
