package com.holysteps.app.audio

import com.holysteps.app.i18n.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which recordings a listener hears (VoicePacks.effectiveVoice / fallbackVoice), above all in Spanish. */
class SpanishVoiceFallbackTest {
    @After fun english() = I18n.useForTest(null, "en")

    @Test fun spanishPlaysGracesEnglishRecordingOnlyWhenTheServerHasNoSpanishOne() {
        I18n.useForTest(null, "es")
        // In Spanish every narrator is Grace's Spanish recordings...
        val voice = VoicePacks.effectiveVoice("af_heart", "j_decl_morning_01")
        assertEquals(VoicePacks.SPANISH_NARRATOR, voice)
        assertEquals(VoicePacks.SPANISH_NARRATOR, VoicePacks.effectiveVoice("am_michael", "j_bold_morning"))
        // ...and when the voice index has no Spanish pack for the session, her English one plays instead of nothing.
        assertEquals("af_heart", VoicePacks.fallbackVoice(voice, notOnServer = true))
        // Offline with nothing saved, or a download that failed: no fallback, the same as before.
        assertNull(VoicePacks.fallbackVoice(voice, notOnServer = false))

        // The preacher and the Bible chapters keep their own recordings, and never fall back.
        assertEquals(VoicePacks.PREACHER, VoicePacks.effectiveVoice(VoicePacks.PREACHER, "j_sermon_faith_01"))
        assertEquals("af_heart", VoicePacks.effectiveVoice("af_heart", "bkjv_gen_1"))
        assertNull(VoicePacks.fallbackVoice(VoicePacks.PREACHER, notOnServer = true))
        assertNull(VoicePacks.fallbackVoice("af_heart", notOnServer = true))
    }

    @Test fun englishIsUnchanged() {
        I18n.useForTest(null, "en")
        assertEquals("af_heart", VoicePacks.effectiveVoice("af_heart", "j_decl_morning_01"))
        assertEquals("am_michael", VoicePacks.effectiveVoice("am_michael", "j_bold_morning"))
        assertNull(VoicePacks.fallbackVoice(VoicePacks.effectiveVoice("am_michael", "j_bold_morning"), notOnServer = true))
    }
}
