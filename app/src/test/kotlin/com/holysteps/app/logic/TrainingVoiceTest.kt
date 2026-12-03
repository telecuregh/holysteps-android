package com.holysteps.app.logic

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * The coach's voice is Grace's recordings (VoicePacks, the GraceExtras.COACH pack), not the phone's text-to-speech, so
 * there is no TTS language to check any more. This replaces TrainingCuesTest.theVoiceChecksItsLanguageDucksMusicAndTellsWhenItIsMute,
 * which looked for the old TextToSpeech code in TrainingVoice.kt.
 */
class TrainingVoiceTest {
    private fun src(path: String): String =
        listOf(File("src/main/kotlin/$path"), File("app/src/main/kotlin/$path")).first { it.exists() }.readText()

    @Test fun theVoiceChecksItsLanguageDucksMusicAndTellsWhenItIsMute() {
        val voice = src("com/holysteps/app/audio/TrainingVoice.kt")
        val packs = src("com/holysteps/app/audio/VoicePacks.kt")
        val views = src("com/holysteps/app/ui/screens/TrainingVoiceViews.kt")

        // Language: Grace's Spanish recording first when the app is in Spanish, then the English one; never the phone's TTS.
        assertTrue(voice.contains("I18n.spanish && VoicePacks.playCue(app, p, tr(text))"))
        assertTrue(voice.contains("VoicePacks.playCue(app, p, text)"))
        assertFalse(voice.contains("TextToSpeech"))

        // Music: every spoken cue asks for focus that only ducks other audio, and hands it back when the line ends.
        assertTrue(packs.contains("AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)"))
        assertTrue(packs.contains("am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)"))
        assertTrue(packs.contains("abandonAudioFocusRequest(request)"))

        // Mute: the media volume is read, and the workout screens say so (and say when the recordings couldn't be had).
        assertTrue(voice.contains("getStreamVolume(AudioManager.STREAM_MUSIC) == 0"))
        assertTrue(views.contains("voice.mediaVolumeIsZero()"))
        assertTrue(views.contains("Your media volume is off. Turn it up to hear the coach."))
        assertTrue(views.contains("TrainingVoice.Status.NO_VOICE"))
    }
}
