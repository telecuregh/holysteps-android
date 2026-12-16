package com.holysteps.app.logic

import com.holysteps.app.data.AiAge
import com.holysteps.app.data.AuditC
import com.holysteps.app.data.BloodPressure
import com.holysteps.app.data.CrisisLine
import com.holysteps.app.data.CrisisWords
import com.holysteps.app.data.GAD7
import com.holysteps.app.data.UserGender
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** The shared crisis list file, GAD-7, AUDIT-C, the one blood pressure store and the AI age rule. */
class HealthMergeTest {

    /** assets/crisis_words.json is what the iPhone app reads: it must be exactly CrisisWords' list. */
    @Test fun crisisWordFileMatchesTheAppList() {
        val f = listOf(File("src/main/assets/crisis_words.json"), File("app/src/main/assets/crisis_words.json")).first { it.isFile }
        val o = JSONObject(f.readText())
        val words = o.getJSONArray("words").let { a -> (0 until a.length()).map { a.getString(it) } }
        val patterns = o.getJSONArray("patterns").let { a -> (0 until a.length()).map { a.getString(it) } }
        assertEquals(CrisisWords.WORDS, words)
        assertEquals(CrisisWords.PATTERNS.map { it.pattern }, patterns)
        assertEquals(CrisisLine.DIRECTORY, o.getString("directory"))
        assertFalse("no phone numbers in the shared list", Regex("""\d{3}""").containsMatchIn(words.joinToString(" ")))
        // Every word is already in normalized form, so iOS can match it the same way.
        words.forEach { assertEquals(it, CrisisWords.normalize(it)) }
    }

    @Test fun gad7ScoresAndBands() {
        assertEquals(0, GAD7.score(List(7) { 0 }))
        assertEquals(21, GAD7.score(List(7) { 3 }))
        assertEquals("Minimal", GAD7.band(4)); assertEquals("Mild", GAD7.band(5)); assertEquals("Mild", GAD7.band(9))
        assertEquals("Moderate", GAD7.band(10)); assertEquals("Moderate", GAD7.band(14)); assertEquals("Severe", GAD7.band(15))
        assertFalse(GAD7.worthFollowUp(9)); assertTrue(GAD7.worthFollowUp(10))
        assertEquals(7, GAD7.ITEMS.size)
    }

    @Test fun auditCUsesTheCutOffForSex() {
        assertEquals(0, AuditC.score(listOf(0, 4, 4)))   // "Never" ends it
        assertTrue(AuditC.onlyFirstQuestion(listOf(0, null, null)))
        assertEquals(3, AuditC.score(listOf(2, 1, 0)))
        assertTrue(AuditC.positive(3, UserGender.FEMALE))
        assertFalse(AuditC.positive(3, UserGender.MALE))
        assertTrue(AuditC.positive(4, UserGender.MALE))
        assertTrue("unknown sex gets the lower cut-off", AuditC.positive(3, UserGender.UNSET))
        assertTrue(AuditC.advice(1, UserGender.FEMALE, pregnant = true).contains("pregnancy"))
        assertTrue(AuditC.advice(9, UserGender.MALE).contains("doctor"))
        assertEquals(12, AuditC.score(listOf(4, 4, 4)))
    }

    @Test fun knowYourNumbersBloodPressureMovesIntoTheOneStore() {
        val zone = ZoneId.of("America/Chicago")
        val noon = LocalDate.parse("2026-11-30").atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val have = listOf(BloodPressure.Reading(noon - 3_600_000L, 128, 82))
        val legacy = listOf(Triple("2026-11-30", 150, 95), Triple("2026-12-01", 118, 76), Triple("bad", 1, 1), Triple("2026-12-02", 0, 80))
        val merged = BloodPressure.merged(have, legacy, zone)
        assertEquals(3, merged.size)
        assertEquals(noon, merged.first { it.sys == 150 }.atMs)
        // Running the move again (after a crash before the old list was cleared) adds nothing.
        assertEquals(merged, BloodPressure.merged(merged, legacy, zone))
        // Today's reading is now; an earlier day's counts at noon.
        val now = LocalDate.parse("2026-12-05").atTime(8, 15).atZone(zone).toInstant().toEpochMilli()
        assertEquals(now, BloodPressure.timeForDay("2026-12-05", now, zone))
        assertEquals(LocalDate.parse("2026-12-04").atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), BloodPressure.timeForDay("2026-12-04", now, zone))
    }

    @Test fun oneHighReadingIsNotAClassification() {
        val now = System.currentTimeMillis()
        val one = listOf(BloodPressure.Reading(now - 60_000L, 145, 92))
        val text = BloodPressure.summary(one, perinatal = false, now = now)!!
        assertTrue(text, text.contains("One reading can't tell"))
        // A week of sittings: the average decides.
        val week = (0 until 7).flatMap { d -> listOf(0L, 12 * 3_600_000L).map { h -> BloodPressure.Reading(now - d * 86_400_000L - h - 60_000L, 134, 84) } }
        assertTrue(BloodPressure.summary(week, false, now)!!.contains("130–139 / 80–89 range"))
        // In pregnancy a high reading is said at once.
        assertTrue(BloodPressure.summary(one, perinatal = true, now = now)!!.contains("pregnancy"))
    }

    @Test fun aiChatIsForAdults() {
        assertEquals(1990, AiAge.year(1990, 2001))
        assertEquals(2001, AiAge.year(0, 2001))
        assertEquals(0, AiAge.year(0, 0))
        assertTrue(AiAge.adult(2008, 2026)); assertFalse(AiAge.adult(2009, 2026))
        assertFalse(AiAge.valid(2030, 2026)); assertFalse(AiAge.valid(18, 2026)); assertTrue(AiAge.valid(1975, 2026))
        assertFalse(Regex("""\d{3}-\d{4}|\b988\b|\b911\b""").containsMatchIn(AiAge.UNDER_18 + AiAge.ASK_BODY))
    }
}
