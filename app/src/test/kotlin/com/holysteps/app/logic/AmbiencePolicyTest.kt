package com.holysteps.app.logic

import com.holysteps.app.audio.AmbiencePolicy
import com.holysteps.app.audio.AmbiencePolicy.FocusAction
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Ambience (rain and the other soundscapes) never plays with nothing on screen: a paused session stays silent when
 * another sound ducks it, other audio stops or ducks it, and whatever can be heard is in the Now playing bar.
 */
class AmbiencePolicyTest {

    @Test fun matchesAndroidsFocusValues() {
        assertEquals(android.media.AudioManager.AUDIOFOCUS_GAIN, AmbiencePolicy.GAIN)
        assertEquals(android.media.AudioManager.AUDIOFOCUS_LOSS, AmbiencePolicy.LOSS)
        assertEquals(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AmbiencePolicy.LOSS_TRANSIENT)
        assertEquals(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, AmbiencePolicy.LOSS_TRANSIENT_CAN_DUCK)
    }

    @Test fun aPausedSessionIsNeverMadeAudibleByADuck() {
        // The bug: a voice prompt ducked a paused session, which set its muted rain to 30%, and nothing showed it.
        assertEquals(FocusAction.NONE, AmbiencePolicy.onFocusChange(AmbiencePolicy.LOSS_TRANSIENT_CAN_DUCK, playing = false, pausedByFocus = false))
        assertEquals(FocusAction.NONE, AmbiencePolicy.onFocusChange(AmbiencePolicy.GAIN, playing = false, pausedByFocus = false))
        assertEquals(FocusAction.NONE, AmbiencePolicy.onFocusChange(AmbiencePolicy.LOSS_TRANSIENT, playing = false, pausedByFocus = false))
        assertEquals(FocusAction.NONE, AmbiencePolicy.onFocusChange(AmbiencePolicy.LOSS, playing = false, pausedByFocus = false))
    }

    @Test fun otherAudioDucksOrStopsWhatIsPlaying() {
        assertEquals(FocusAction.DUCK, AmbiencePolicy.onFocusChange(AmbiencePolicy.LOSS_TRANSIENT_CAN_DUCK, playing = true, pausedByFocus = false))
        assertEquals(FocusAction.RESTORE, AmbiencePolicy.onFocusChange(AmbiencePolicy.GAIN, playing = true, pausedByFocus = false))
        assertEquals(FocusAction.PAUSE_FOR_NOW, AmbiencePolicy.onFocusChange(AmbiencePolicy.LOSS_TRANSIENT, playing = true, pausedByFocus = false))
        assertEquals(FocusAction.RESUME, AmbiencePolicy.onFocusChange(AmbiencePolicy.GAIN, playing = false, pausedByFocus = true))
        assertEquals(FocusAction.STOP, AmbiencePolicy.onFocusChange(AmbiencePolicy.LOSS, playing = true, pausedByFocus = false))
        // Paused for a call, then another app takes over for good: it does not come back afterwards.
        assertEquals(FocusAction.STOP, AmbiencePolicy.onFocusChange(AmbiencePolicy.LOSS, playing = false, pausedByFocus = true))
        assertEquals(FocusAction.NONE, AmbiencePolicy.onFocusChange(42, playing = true, pausedByFocus = false))
        assertTrue(AmbiencePolicy.DUCK_LEVEL in 0.1f..0.5f)
    }

    @Test fun whatCanBeHeardIsShownWithItsName() {
        // Narrating: the session's title. Afterglow (narration done, rain left): the soundscape's name.
        val narrating = AmbiencePolicy.sanctuary(active = true, playing = true, ambientOnly = false, title = "Morning Light", soundscapeLabel = "Gentle rain", journeyId = "morning_1")
        assertEquals("Morning Light", narrating.label)
        assertEquals("sanctuary/morning_1", narrating.openRoute)
        val rain = AmbiencePolicy.sanctuary(active = true, playing = true, ambientOnly = true, title = "Morning Light", soundscapeLabel = "Gentle rain", journeyId = "morning_1")
        assertEquals("Gentle rain", rain.label)
        assertTrue(rain.audible)
        // Paused or stopped: nothing to show (and nothing can be heard: pause stops the ambience).
        assertFalse(AmbiencePolicy.sanctuary(active = true, playing = false, ambientOnly = true, title = "x", soundscapeLabel = "Gentle rain", journeyId = "").audible)
        assertFalse(AmbiencePolicy.sanctuary(active = false, playing = true, ambientOnly = false, title = "x", soundscapeLabel = "", journeyId = "").audible)

        val spatial = AmbiencePolicy.Playing(AmbiencePolicy.Source.SPATIAL, audible = true, label = "Spatial Sanctuary")
        val sleep = AmbiencePolicy.Playing(AmbiencePolicy.Source.SLEEP_SOUNDS, audible = true, label = "Gentle rain")
        assertEquals(rain, AmbiencePolicy.pick(listOf(rain, spatial, sleep)))
        assertEquals(sleep, AmbiencePolicy.pick(listOf(rain.copy(audible = false), spatial.copy(audible = false), sleep)))
        assertNull(AmbiencePolicy.pick(listOf(rain.copy(audible = false))))
        assertNull(AmbiencePolicy.pick(listOf(sleep.copy(label = " "))))
    }

    /** Source checks: the players are wired to the rules (pause stops the ambience; the bar lists every ambience). */
    @Test fun playersFollowTheRules() {
        fun src(path: String) = (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()
        val engine = src("audio/SanctuaryEngine.kt")
        val pause = engine.substring(engine.indexOf("fun pause()"), engine.indexOf("fun retryRecording()"))
        assertFalse("pause must not just mute the ambience", pause.contains("synth.setVolume(0f)"))
        assertTrue(pause.contains("synth.stop()"))
        assertTrue(engine.contains("AmbiencePolicy.onFocusChange"))
        val bar = src("ui/components/GlobalNowPlayingBar.kt")
        for (s in listOf("SANCTUARY", "SPATIAL", "SLEEP_SOUNDS")) assertTrue(s, bar.contains("AmbiencePolicy.Source.$s"))
        val spatial = src("ui/screens/FaithExtras.kt")
        assertTrue(spatial.contains("Lifecycle.Event.ON_STOP") && spatial.contains("AmbiencePolicy.onFocusChange"))
        val service = src("audio/SanctuaryPlaybackService.kt")
        assertTrue(service.contains("Notification.MediaStyle()") && service.contains("setMediaSession"))
        assertTrue(service.contains("\"Stop\""))
    }
}
