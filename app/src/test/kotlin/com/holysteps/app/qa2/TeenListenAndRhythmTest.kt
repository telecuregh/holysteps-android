package com.holysteps.app.qa2

import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.data.ContentMode
import com.holysteps.app.data.ListenPlanner
import com.holysteps.app.data.SanctuaryMoment
import com.holysteps.app.data.TeenProfile
import com.holysteps.app.data.sessionsFor
import com.holysteps.app.i18n.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA round 2, owner report "teen bible reading and others not working" (Dec 10).
 *  - A teen item's "Listen with Grace" opened a player that only said "Audio not available yet" while Grace's teen packs
 *    aren't recorded (RECORD-TEEN.md), or when the server can't be reached. The button now shows only when the recording
 *    is on the phone or listed in the voice index; otherwise the item is its text, with nothing that plays silence.
 *  - The Sanctuary's daily rhythm ("Your morning prayer is ready") picked from every session, so in Teen Mode it could
 *    pick one Teen Mode hides, and the reminder then opened the "What's in Teen Mode?" page.
 */
class TeenListenAndRhythmTest {
    private fun src(path: String): String = (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()

    @After fun english() { I18n.useForTest(null, "en") }

    @Test fun theVoicesThePlayerTriesAreTheOnesChecked() {
        I18n.useForTest(null, "en")
        assertEquals(listOf("af_heart", "am_michael"), VoicePacks.voicesTried("af_heart", "j_teen_dev_01"))
        assertEquals(listOf("am_michael", "af_heart"), VoicePacks.voicesTried("am_michael", "j_teen_dev_01"))
        I18n.useForTest(null, "es")
        assertEquals(listOf("es_heart", "af_heart", "am_michael"), VoicePacks.voicesTried("af_heart", "j_teen_dev_01"))
    }

    @Test fun listedOnlyWhenTheIndexHasIt() {
        val voices = listOf("es_heart", "af_heart", "am_michael")
        assertFalse(VoicePacks.listedUnder(emptyMap(), voices, "j_teen_dev_01"))
        assertFalse(VoicePacks.listedUnder(mapOf("af_heart" to setOf("j_study_prayer")), voices, "j_teen_dev_01"))
        assertTrue(VoicePacks.listedUnder(mapOf("af_heart" to setOf("j_teen_dev_01")), voices, "j_teen_dev_01"))
        assertTrue(VoicePacks.listedUnder(mapOf("es_heart" to setOf("j_teen_dev_01")), voices, "j_teen_dev_01"))
        assertFalse(VoicePacks.listedUnder(mapOf("es_heart" to setOf("j_teen_dev_01")), listOf("af_heart"), "j_teen_dev_01"))
    }

    @Test fun theTeenItemShowsListenOnlyWhenARecordingExists() {
        val s = src("ui/screens/TeenScreens.kt")
        val item = s.substringAfter("fun TeenItemScreen(").substringBefore("// ── 7.")
        assertTrue(item.contains("com.holysteps.app.audio.VoicePacks.recorded(ctx, voice, com.holysteps.app.data.TeenNarration.packId(e.id))"))
        assertTrue(item.contains("if (e.narrated && canListen) TeenButton(\"Listen with Grace\""))
        // The text is always on screen, recorded or not.
        assertTrue(item.contains("text.split(Regex(\"\\n\\\\s*\\n\")).filter { it.isNotBlank() }.forEach"))
        // Unknown (offline, no saved index, server down) counts as not recorded.
        val v = src("audio/VoicePacks.kt").substringAfter("suspend fun recorded(").substringBefore("\n    }\n")
        assertTrue(v.contains("val idx = runCatching { loadIndex(app) }.getOrNull() ?: return@withContext false"))
    }

    @Test fun aTeensDailyRhythmOnlyPicksSessionsATeenMayOpen() {
        val all = sessionsFor(ContentMode.FAITH) + sessionsFor(ContentMode.WELLNESS)
        listOf(SanctuaryMoment.MORNING, SanctuaryMoment.MIDDAY, SanctuaryMoment.EVENING).forEach { m ->
            listOf(true, false).forEach { premiumOk ->
                val teen = ListenPlanner.poolOf(all, m, premiumOk, teen = true)
                assertTrue("$m has something for a teen", teen.isNotEmpty())
                teen.forEach { assertTrue(it.id, TeenProfile.allowsSession(it.id)) }
                // Adults keep the full list.
                val adult = ListenPlanner.poolOf(all, m, premiumOk, teen = false)
                assertTrue(adult.size >= teen.size)
            }
        }
        assertTrue(src("data/ListenPlanner.kt").contains("(!TeenMode.isTeen || TeenProfile.allowsSession(it.id))"))
    }
}
