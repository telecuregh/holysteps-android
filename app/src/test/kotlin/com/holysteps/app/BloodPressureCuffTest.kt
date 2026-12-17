package com.holysteps.app

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Vectors are the web app's (test/webappAudioBt.test.ts), so the phone and the browser read a cuff the same way. */
class BloodPressureCuffTest {
    private fun b(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun sfloatExamplesAndSpecialValues() {
        assertEquals(114.0, BpParser.sfloat(0x0072)!!, 0.0)
        for (v in intArrayOf(0x07FF, 0x0800, 0x07FE, 0x0802, 0x0801)) assertNull("0x${v.toString(16)}", BpParser.sfloat(v))
        assertEquals(16.0, BpParser.sfloat(0xF0A0)!!, 1e-9)      // mantissa 160, exponent -1
        assertEquals(125.0, BpParser.sfloat(0xF4E2)!!, 1e-9)     // mantissa 1250, exponent -1
        assertEquals(-1.0, BpParser.sfloat(0x0FFF)!!, 0.0)       // mantissa -1, exponent 0
        assertEquals(70.0, BpParser.sfloat(0x1007)!!, 1e-9)      // mantissa 7, exponent 1
        assertEquals(0.0, BpParser.sfloat(0x0000)!!, 0.0)
        assertEquals(2045.0, BpParser.sfloat(0x07FD)!!, 0.0) // largest finite mantissa below the special values
    }

    @Test fun mmHgWithTimeStampPulseUserAndStatus() {
        val r = BpParser.parseMeasurement(b(0x1E, 0x78, 0x00, 0x50, 0x00, 0x5D, 0x00, 0xEA, 0x07, 0x0C, 0x10, 0x07, 0x1E, 0x05, 0x48, 0x00, 0x01, 0x0C, 0x00))!!
        assertFalse(r.kpa)
        assertEquals(120, r.sys); assertEquals(80, r.dia); assertEquals(93.0, r.map!!, 0.0); assertEquals(72, r.pulse); assertEquals(1, r.userId)
        assertEquals(LocalDateTime.of(2026, 12, 16, 7, 30, 5), r.time)
        assertTrue(r.status!!.irregularPulse); assertEquals("high", r.status!!.pulseRange); assertFalse(r.status!!.bodyMovement)
        val zone = ZoneId.of("America/New_York")
        val want = LocalDateTime.of(2026, 12, 16, 7, 30, 5).atZone(zone).toInstant().toEpochMilli()
        assertEquals(want, BpParser.readingTime(r, want + 86_400_000L, zone))
    }

    @Test fun kPaConvertsToMmHgAndUnknownMapIsNull() {
        val r = BpParser.parseMeasurement(b(0x01, 0xA0, 0xF0, 0x6B, 0xF0, 0xFF, 0x07))!!
        assertTrue(r.kpa)
        assertEquals(120, r.sys)   // 16.0 kPa x 7.500617
        assertEquals(80, r.dia)    // 10.7 kPa
        assertNull(r.map); assertNull(r.time); assertNull(r.pulse)
        assertEquals(555L, BpParser.readingTime(r, 555L))   // no clock: now
    }

    @Test fun nanAndInfinitiesGiveNoPressure() {
        // systolic NaN (0x07FF), diastolic NRes (0x0800), MAP +INF (0x07FE)
        val r = BpParser.parseMeasurement(b(0x00, 0xFF, 0x07, 0x00, 0x08, 0xFE, 0x07))!!
        assertNull(r.sys); assertNull(r.dia); assertNull(r.map)
        assertFalse(BpParser.saveable(r))
        // -INF (0x0802) systolic, valid diastolic
        val q = BpParser.parseMeasurement(b(0x00, 0x02, 0x08, 0x50, 0x00, 0x5D, 0x00))!!
        assertNull(q.sys); assertEquals(80, q.dia); assertFalse(BpParser.saveable(q))
    }

    @Test fun unknownDateAndPulseWithoutTimeAndTruncation() {
        val r = BpParser.parseMeasurement(b(0x06, 0x72, 0x00, 0x4C, 0x00, 0x56, 0x00, 0, 0, 0, 0, 0, 0, 0, 0x40, 0x00))!!
        assertEquals(114, r.sys); assertEquals(76, r.dia); assertEquals(64, r.pulse); assertNull(r.time)
        assertNull(BpParser.parseMeasurement(b(0x02, 0x78, 0x00, 0x50, 0x00, 0x5D, 0x00, 0xEA, 0x07)))   // time stamp cut
        assertNull(BpParser.parseMeasurement(b(0x00, 0x78)))
        assertNull(BpParser.parseMeasurement(null))
        assertNull(BpParser.parseMeasurement(b(0x04, 0x78, 0x00, 0x50, 0x00, 0x5D, 0x00, 0x48)))         // pulse cut
        assertNull(BpParser.parseMeasurement(b(0x08, 0x78, 0x00, 0x50, 0x00, 0x5D, 0x00)))               // user id cut
        assertNull(BpParser.parseMeasurement(b(0x10, 0x78, 0x00, 0x50, 0x00, 0x5D, 0x00, 0x01)))         // status cut
        // a cuff clock ahead of now (year 2100) or before 2000 is not trusted
        val ahead = BpParser.parseMeasurement(b(0x02, 0x78, 0x00, 0x50, 0x00, 0x5D, 0x00, 0x34, 0x08, 1, 1, 0, 0, 0))!!
        assertEquals(1_000L, BpParser.readingTime(ahead, 1_000L))
        val old = BpParser.parseMeasurement(b(0x02, 0x78, 0x00, 0x50, 0x00, 0x5D, 0x00, 0xCF, 0x07, 1, 1, 0, 0, 0))!!   // 1999
        assertEquals(1_000L, BpParser.readingTime(old, 1_000L))
    }

    @Test fun userIdNotAvailableAndStatusFlags() {
        val r = BpParser.parseMeasurement(b(0x18, 0x78, 0x00, 0x50, 0x00, 0x5D, 0x00, 0xFF, 0x23, 0x00))!!
        assertNull(r.userId)
        assertTrue(r.status!!.bodyMovement && r.status!!.cuffLoose && !r.status!!.irregularPulse && r.status!!.badPosition)
        assertEquals("ok", r.status!!.pulseRange)
    }

    @Test fun intermediateCuffPressure() {
        assertEquals(85, BpParser.parseIntermediate(b(0x00, 0x55, 0x00, 0xFF, 0x07, 0xFF, 0x07)))
        assertEquals(120, BpParser.parseIntermediate(b(0x01, 0xA0, 0xF0, 0xFF, 0x07, 0xFF, 0x07)))   // 16.0 kPa
        assertNull(BpParser.parseIntermediate(b(0x00, 0xFF, 0x07, 0, 0, 0, 0)))
        assertNull(BpParser.parseIntermediate(b(0x00, 0x55)))
    }

    @Test fun saveLimitsMatchTypedReadings() {
        fun r(s: Int?, d: Int?) = CuffReading(false, s?.toDouble(), d?.toDouble(), null, s, d, null, null, null, null)
        assertTrue(BpParser.saveable(r(120, 80))); assertFalse(BpParser.saveable(r(59, 40))); assertFalse(BpParser.saveable(r(120, 29)))
        assertFalse(BpParser.saveable(r(80, 80))); assertFalse(BpParser.saveable(r(261, 80))); assertFalse(BpParser.saveable(r(null, 80)))
        assertEquals(72, BpParser.pulseOrNull(CuffReading(false, null, null, null, null, null, null, 72, null, null)))
        assertNull(BpParser.pulseOrNull(CuffReading(false, null, null, null, null, null, null, 20, null, null)))
    }
}
