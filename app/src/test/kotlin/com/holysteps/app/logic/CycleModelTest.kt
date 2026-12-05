package com.holysteps.app.logic

import com.holysteps.app.data.Backup
import com.holysteps.app.data.BcMethod
import com.holysteps.app.data.CycleForecast
import com.holysteps.app.data.CycleGoal
import com.holysteps.app.data.CycleModel
import com.holysteps.app.data.CyclePhase
import com.holysteps.app.data.CycleRegularity
import com.holysteps.app.data.CycleSigns
import com.holysteps.app.data.GynCondition
import com.holysteps.app.data.PeriodDays
import com.holysteps.app.data.PredictionRange
import com.holysteps.app.data.SeasonDates
import com.holysteps.app.data.cyclePhaseFor
import com.holysteps.app.ui.screens.HerCycleCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Birth control gating, the phase from the forecast, long cycles, flow levels, the partner code and cycle backups. */
class CycleModelTest {
    private val noSigns = emptyMap<String, CycleSigns.Day>()

    // ── Birth control ───────────────────────────────────────────────────────

    @Test fun hormonalMethodsHideOvulationAndFertility() {
        val hormonal = listOf(BcMethod.COMBINED, BcMethod.MINIPILL, BcMethod.DROSP, BcMethod.PATCH, BcMethod.RING, BcMethod.SHOT, BcMethod.IUD, BcMethod.IMPLANT)
        for (m in hormonal) {
            assertTrue(m.name, CycleModel.hormonal(m))
            assertFalse(m.name, CycleModel.showsOvulation(m))
            assertFalse(m.name, CycleModel.showsFertilityChances(CycleGoal.CONCEIVE, m))
            assertNotNull("a kind explanation for $m", CycleModel.methodNote(m))
        }
        assertTrue("the pill's bleed is a withdrawal bleed", CycleModel.methodNote(BcMethod.COMBINED)!!.contains("withdrawal bleed"))
        assertEquals("Next bleed", CycleModel.bleedLabel(BcMethod.RING))
        // On a hormonal method only bleeding days are a phase of their own: no ovulation or luteal phase.
        assertEquals(CyclePhase.MENSTRUAL, cyclePhaseFor(3, 5, 28, hormonal = true))
        assertEquals(CyclePhase.FOLLICULAR, cyclePhaseFor(15, 5, 28, ovDay = 15, hormonal = true))
        assertEquals(CyclePhase.FOLLICULAR, cyclePhaseFor(24, 5, 28, hormonal = true))
    }

    @Test fun copperIudKeepsPredictionsButNoChances() {
        assertFalse(CycleModel.hormonal(BcMethod.COPPER_IUD))
        assertTrue(CycleModel.showsOvulation(BcMethod.COPPER_IUD))
        assertFalse(CycleModel.showsFertilityChances(CycleGoal.CONCEIVE, BcMethod.COPPER_IUD))
        assertNotNull(CycleModel.methodNote(BcMethod.COPPER_IUD))
        assertEquals("Next period", CycleModel.bleedLabel(BcMethod.COPPER_IUD))
    }

    @Test fun fertilityChancesOnlyWhileTryingToConceive() {
        assertTrue(CycleModel.showsFertilityChances(CycleGoal.CONCEIVE, BcMethod.NONE))
        for (g in CycleGoal.values().filter { it != CycleGoal.CONCEIVE }) assertFalse(g.name, CycleModel.showsFertilityChances(g, BcMethod.NONE))
        assertNull(CycleModel.methodNote(BcMethod.NONE))
        assertTrue(CycleModel.showsOvulation(BcMethod.NONE))
    }

    // ── One ovulation answer ────────────────────────────────────────────────

    @Test fun phaseComesFromTheForecastNotDay14() {
        // A late surge: positive test on cycle day 19, so ovulation is cycle day 20.
        val p = CycleForecast.forecast("2026-11-01", 28, 5, "2026-11-30", listOf("2026-11-01"), setOf("2026-11-19"), noSigns)!!.prediction
        val ov = CycleModel.ovulationDay("2026-11-01", p.ovulationDate)
        assertEquals(20, ov)
        assertEquals(CyclePhase.FOLLICULAR, cyclePhaseFor(15, 5, 28, ov, p.lutealDays))   // the day-14 rule said "Ovulation"
        assertEquals(CyclePhase.OVULATION, cyclePhaseFor(20, 5, 28, ov, p.lutealDays))
        assertEquals(CyclePhase.LUTEAL, cyclePhaseFor(22, 5, 28, ov, p.lutealDays))
        assertEquals(CyclePhase.MENSTRUAL, cyclePhaseFor(2, 5, 28, ov, p.lutealDays))
    }

    @Test fun calendarPhaseUsesHerLutealLength() {
        assertEquals(13, CycleForecast.DEFAULT_LUTEAL)
        // No signs: ovulation 13 days before a 28-day cycle ends, cycle day 15, the same day the forecast shows.
        val p = CycleForecast.forecast("2026-11-01", 28, 5, "2026-11-05", listOf("2026-11-01"), emptySet(), noSigns)!!.prediction
        assertEquals(15, CycleModel.ovulationDay("2026-11-01", p.ovulationDate))
        assertEquals(CyclePhase.FOLLICULAR, cyclePhaseFor(13, 5, 28))
        assertEquals(CyclePhase.OVULATION, cyclePhaseFor(14, 5, 28))
        assertEquals(CyclePhase.OVULATION, cyclePhaseFor(16, 5, 28))
        assertEquals(CyclePhase.LUTEAL, cyclePhaseFor(17, 5, 28))
        // A learned 11-day luteal phase moves ovulation to day 17 even without this cycle's forecast.
        assertEquals(CyclePhase.FOLLICULAR, cyclePhaseFor(15, 5, 28, luteal = 11))
        assertEquals(CyclePhase.OVULATION, cyclePhaseFor(17, 5, 28, luteal = 11))
        // Dates that aren't in the cycle are ignored.
        assertNull(CycleModel.ovulationDay("2026-11-01", "—"))
        assertNull(CycleModel.ovulationDay("2026-11-01", "2026-10-20"))
    }

    // ── Long and irregular cycles ───────────────────────────────────────────

    private fun starts(vararg gaps: Int): List<String> {
        var s = "2025-01-01"; val out = mutableListOf(s)
        gaps.forEach { s = SeasonDates.plusDays(s, it); out += s }
        return out
    }

    @Test fun cyclesOver90DaysAreKeptAndFlagged() {
        val st = starts(35, 120, 40, 38)
        assertFalse(120 in CycleSigns.cycleLengths(st))                 // still left out of the length to predict with
        assertTrue(120 in CycleSigns.allCycleLengths(st))
        assertEquals(1, CycleSigns.longCycleCount(st))
        val n = CycleSigns.normals(st, 5, 38)
        val cycle = n.first { it.label == "Cycle length" }
        assertEquals("58 days (from 4 cycles)", cycle.value)            // the 120-day cycle isn't hidden from the average
        assertFalse(cycle.ok)
        val longest = n.first { it.label == "Longest cycle" }
        assertFalse(longest.ok)
        assertEquals(CycleSigns.LONG_CYCLE_NOTE, longest.note)
        // The window keeps the long cycle and says so, with low confidence.
        assertTrue(120 in PredictionRange.typicalLengths(st))
        val r = PredictionRange.forNext(st, SeasonDates.plusDays(st.last(), 38), irregular = false, perimenopause = false)!!
        assertEquals(PredictionRange.Confidence.LOW, r.confidence)
        assertTrue(r.why.contains("90 days"))
        assertTrue("an honest, wide window", r.widthDays > 14)
    }

    @Test fun irregularOrPcosKeepsEveryCycle() {
        val st = starts(28, 29, 28, 60, 28, 28)
        assertFalse(60 in PredictionRange.typicalLengths(st))           // a regular cycle drops a one-off
        assertTrue(60 in PredictionRange.typicalLengths(st, irregular = true))
        assertTrue(CycleModel.irregular(CycleRegularity.REGULAR, setOf(GynCondition.PCOS)))
        assertTrue(CycleModel.irregular(CycleRegularity.IRREGULAR, emptySet()))
        assertFalse(CycleModel.irregular(CycleRegularity.REGULAR, emptySet()))
    }

    @Test fun teensGetTeenRanges() {
        val st = starts(40, 42, 41)
        assertEquals(15, CycleSigns.ageFrom(2011, "2026-12-05"))
        assertNull(CycleSigns.ageFrom(0, "2026-12-05"))
        assertTrue(CycleSigns.normals(st, 5, 41, age = 15).first { it.label == "Cycle length" }.ok)
        assertEquals("21–45 days", CycleSigns.normals(st, 5, 41, age = 15).first().typical)
        assertFalse(CycleSigns.normals(st, 5, 41, age = 30).first { it.label == "Cycle length" }.ok)
        assertFalse(CycleSigns.normals(st, 5, 41).first { it.label == "Cycle length" }.ok)
    }

    // ── Flow ────────────────────────────────────────────────────────────────

    @Test fun flowHasNoneAndVeryHeavy() {
        assertEquals(listOf("None", "Spotting", "Light", "Medium", "Heavy", "Very heavy"), PeriodDays.SLIDER_LABELS)
        assertEquals(PeriodDays.VERY_HEAVY, PeriodDays.fromLabel("Very heavy"))
        assertTrue(PeriodDays.isBleeding(PeriodDays.VERY_HEAVY))
        assertNull("None is never stored as a day", PeriodDays.fromLabel("None"))
        assertTrue(PeriodDays.isNoneLabel(" none "))
        val days = mapOf("2026-11-01" to PeriodDays.VERY_HEAVY, "2026-11-02" to PeriodDays.HEAVY)
        assertEquals(days, PeriodDays.parse(PeriodDays.serialize(days)))
    }

    // ── Partner code ────────────────────────────────────────────────────────

    @Test fun partnerCodeIsSealedWithTheSharingKey() {
        val key = HerCycleCode.newKey()
        val share = HerCycleCode.Share(20393L, 30, 5, 20460L, fertile = false, luteal = 12, ovDay = 18, hormonal = false)
        val code = HerCycleCode.encode(share, key)
        assertTrue(code.startsWith(HerCycleCode.PREFIX))
        val inside = String(com.holysteps.app.data.B64Url.decode(code.removePrefix(HerCycleCode.PREFIX))!!, Charsets.ISO_8859_1)
        assertFalse("her period start can't be read from the code", inside.contains("20393"))
        assertEquals(share, HerCycleCode.decode("Here it is: $code thanks", HerCycleCode.cleanKey(HerCycleCode.showKey(key).lowercase())!!))
        assertNull(HerCycleCode.decode(code, HerCycleCode.newKey()))
        assertNull("old readable codes are refused", HerCycleCode.find("HS-FOO.1.2-AB"))
        // Her partner's screen agrees with hers: ovulation on day 18, luteal after.
        assertEquals(CyclePhase.OVULATION, HerCycleCode.phase(share, 20393L + 17))
        assertEquals(CyclePhase.LUTEAL, HerCycleCode.phase(share, 20393L + 20))
        assertFalse(HerCycleCode.fertileToday(share, 20393L + 17))      // she didn't share fertile days
    }

    // ── Backups ─────────────────────────────────────────────────────────────

    @Test fun cycleRecordsLeaveTheBackupWhenTheServerHoldsTheCode() {
        val skip = Backup.skipKeys(leaveCycleOut = true)
        for (k in listOf("period_days", "period_starts", "cycle_signs", "lh_positive_days", "pregnancy_due", "cycle_goal")) assertTrue(k, k in skip)
        assertTrue(Backup.DEVICE_KEYS.all { it in skip })
        assertFalse("period_days" in Backup.skipKeys(leaveCycleOut = false))
        assertTrue(Backup.CYCLE_FILES.all { it in Backup.SHARED_FILES })
        assertTrue("loss_prefs" in Backup.CYCLE_FILES && "preg_tools" in Backup.CYCLE_FILES)
        val (escrowTitle, escrow) = Backup.cyclePrivacyLine(cloudOn = true, escrow = true)
        assertTrue(escrowTitle.contains("separately locked") && escrow.contains("second key") && escrow.contains("never gets it"))
        assertTrue(Backup.cyclePrivacyLine(cloudOn = false, escrow = true).second.contains("doesn't upload"))
        val (title, e2e) = Backup.cyclePrivacyLine(cloudOn = true, escrow = false)
        assertTrue(title.contains("encrypted backup") && e2e.contains("can't read"))
        assertTrue(Backup.cyclePrivacyLine(cloudOn = false, escrow = false).second.contains("doesn't upload"))
    }

    @Test fun cycleSectionOpensOnlyWithTheOnPhoneKey() {
        val key = com.holysteps.app.data.Vault.randomBytes(32)
        val section = org.json.JSONObject()
            .put("main", org.json.JSONObject().put("period_days", org.json.JSONArray().put("s").put("2026-11-02:medium")).put("not_cycle", org.json.JSONArray().put("s").put("x")))
            .put("shared", org.json.JSONObject().put("loss_prefs", org.json.JSONObject().put("a", org.json.JSONArray().put("b").put(true))))
        val sealed = com.holysteps.app.data.CycleBackupKey.seal(key, section)
        assertFalse("the records can't be read from the sealed section", sealed.contains("2026-11-02") || sealed.contains("loss_prefs"))
        assertNull(com.holysteps.app.data.CycleBackupKey.open(com.holysteps.app.data.Vault.randomBytes(32), sealed))
        assertEquals(section.toString(), com.holysteps.app.data.CycleBackupKey.open(key, sealed).toString())
        // The fingerprint is stable (so an unchanged hour uploads nothing) and depends on the key.
        assertEquals(com.holysteps.app.data.CycleBackupKey.tag(key, section), com.holysteps.app.data.CycleBackupKey.tag(key, section))
        assertNotEquals(com.holysteps.app.data.CycleBackupKey.tag(key, section), com.holysteps.app.data.CycleBackupKey.tag(com.holysteps.app.data.Vault.randomBytes(32), section))

        val snap = org.json.JSONObject().put("cycleLeftOut", true).put("cycleSealed", sealed).put("cycleTag", "abc")
            .put("main", org.json.JSONObject().put("faith_stage", org.json.JSONArray().put("s").put("GROWING")))
            .put("shared", org.json.JSONObject())
        assertFalse("the local fingerprint never leaves the phone", Backup.forUpload(snap).has("cycleTag"))
        // With the key the section goes back into the backup; only cycle keys and files are taken from it.
        val opened = Backup.withCycleSection(snap, key)
        assertFalse(opened.has("cycleSealed") || opened.has("cycleLeftOut"))
        assertEquals("2026-11-02:medium", opened.getJSONObject("main").getJSONArray("period_days").getString(1))
        assertFalse(opened.getJSONObject("main").has("not_cycle"))
        assertTrue(opened.getJSONObject("main").has("faith_stage") && opened.getJSONObject("shared").has("loss_prefs"))
        // Without it (or with the wrong one) nothing changes, so restore keeps the phone's own cycle records.
        assertTrue(Backup.withCycleSection(snap, null).optBoolean("cycleLeftOut"))
        assertTrue(Backup.withCycleSection(snap, com.holysteps.app.data.Vault.randomBytes(32)).has("cycleSealed"))
    }
}
