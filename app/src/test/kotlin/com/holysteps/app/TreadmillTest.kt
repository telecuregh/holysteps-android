package com.holysteps.app

import com.holysteps.app.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TreadmillTest {
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    private fun vectors(): JSONObject {
        val f = File("src/test/resources/treadmill-vectors.json").takeIf { it.exists() } ?: File("app/src/test/resources/treadmill-vectors.json")
        return JSONObject(f.readText())
    }

    @Test fun sharedVectorsParseToTheExpectedValues() {
        val arr = vectors().getJSONArray("vectors")
        assertTrue(arr.length() >= 8)
        for (i in 0 until arr.length()) {
            val v = arr.getJSONObject(i); val e = v.getJSONObject("expect"); val n = v.getString("name")
            val r = FtmsParser.parseTreadmillData(hex(v.getString("hex")))
            assertNotNull(n, r); r!!
            fun d(key: String, actual: Double?) { if (e.has(key)) assertEquals("$n $key", e.getDouble(key), actual!!, 0.001) else assertNull("$n $key", actual) }
            fun i(key: String, actual: Int?) { if (e.has(key)) assertEquals("$n $key", e.getInt(key), actual) else assertNull("$n $key", actual) }
            d("speedKmh", r.speedKmh); d("avgSpeedKmh", r.avgSpeedKmh); i("distanceM", r.distanceM); d("inclinePct", r.inclinePct); d("rampDeg", r.rampDeg)
            d("posGainM", r.elevGainM); d("negGainM", r.elevLossM); d("paceKmPerMin", r.paceKmPerMin); d("avgPaceKmPerMin", r.avgPaceKmPerMin); i("energyKcal", r.energyKcal); i("energyPerHour", r.energyPerHour)
            i("heartRate", r.heartRate); d("met", r.met); i("elapsedS", r.elapsedSec); i("remainingS", r.remainingSec); i("forceN", r.forceN); i("powerW", r.powerW)
        }
    }

    @Test fun sharedRejectVectorsAreRejected() {
        val arr = vectors().getJSONArray("reject")
        for (i in 0 until arr.length()) assertNull(arr.getJSONObject(i).getString("name"), FtmsParser.parseTreadmillData(hex(arr.getJSONObject(i).getString("hex"))))
        assertNull(FtmsParser.parseTreadmillData(null))
    }

    @Test fun heartRateAndFeatureVectors() {
        val hr = vectors().getJSONArray("heartRateMeasurement_0x2A37")
        for (i in 0 until hr.length()) {
            val v = hr.getJSONObject(i)
            val want = if (v.isNull("expectBpm")) null else v.getInt("expectBpm")
            assertEquals(v.getString("name"), want, FtmsParser.parseHeartRate(hex(v.getString("hex"))))
        }
        val f = FtmsParser.parseFeatures(hex("0D14000000000000"))!!
        assertTrue(f.avgSpeed && f.totalDistance && f.inclination && f.heartRate && f.elapsedTime); assertFalse(f.expendedEnergy)
        assertNull(FtmsParser.parseFeatures(bytes(1, 2)))
    }

    @Test fun handBuiltSpeedOnly() {   // flags 0, 12.34 km/h = 1234 = 0x04D2
        assertEquals(12.34, FtmsParser.parseTreadmillData(bytes(0, 0, 0xD2, 0x04))!!.speedKmh!!, 0.0001)
    }

    @Test fun handBuiltSpeedDistanceInclineElapsed() {   // flags: distance(2)+incline(3)+elapsed(10) = 0x040C
        val r = FtmsParser.parseTreadmillData(bytes(0x0C, 0x04, 0x20, 0x03, 0x40, 0x0D, 0x03, 0x19, 0x00, 0x00, 0x00, 0x2C, 0x01))!!
        assertEquals(8.0, r.speedKmh!!, 0.001); assertEquals(0x030D40, r.distanceM)   // 200000 m is 24 bits wide
        assertEquals(2.5, r.inclinePct!!, 0.001); assertEquals(0.0, r.rampDeg!!, 0.001); assertEquals(300, r.elapsedSec)
    }

    @Test fun withHeartRateAndNotAvailableValues() {   // flags: hr(8) + inclination(3) = 0x0108
        val r = FtmsParser.parseTreadmillData(bytes(0x08, 0x01, 0x64, 0x00, 0xFF, 0x7F, 0xFF, 0x7F, 0x8C))!!
        assertEquals(1.0, r.speedKmh!!, 0.001); assertNull(r.inclinePct); assertNull(r.rampDeg); assertEquals(140, r.heartRate)
    }

    @Test fun truncatedPacketsNeverCrash() {
        val full = hex("0C048A02D2040019000E00F202")
        for (n in 0 until full.size) assertNull("len $n", FtmsParser.parseTreadmillData(full.copyOf(n)))
        assertNotNull(FtmsParser.parseTreadmillData(full))
    }

    @Test fun dirConFramingRoundTrips() {
        val msg = DirCon.encode(DirCon.MSG_ENABLE_NOTIFICATIONS, 7, DirCon.enablePayload(Ftms.CHAR_TREADMILL_DATA, true))
        val (m, used) = DirCon.decode(msg, msg.size)!!
        assertEquals(msg.size, used); assertEquals(5, m.id); assertEquals(7, m.seq); assertEquals(17, m.payload.size)
        assertNull(DirCon.decode(msg, msg.size - 1))      // not complete yet
        val note = DirCon.encode(DirCon.MSG_NOTIFICATION, 0, DirCon.uuidBytes(Ftms.CHAR_TREADMILL_DATA) + hex("0000F401"))
        val (c, v) = DirCon.notification(DirCon.decode(note, note.size)!!.first)!!
        assertEquals(Ftms.CHAR_TREADMILL_DATA, c); assertEquals(5.0, FtmsParser.parseTreadmillData(v)!!.speedKmh!!, 0.001)
        assertNull(DirCon.decode(bytes(9, 1, 0, 0, 0, 0), 6))   // wrong version
    }

    // ── Sessions ──
    private val body = WalkBody(weightKg = 70, heightCm = 170)

    @Test fun trackerBuildsAnIndoorWalkFromReadings() {
        val t = TreadmillTracker(body, 0L)
        // 10 minutes at 6 km/h reported once a second, with the machine's own odometer and clock.
        for (s in 0..600) t.onReading(s * 1000L, TreadmillReading(speedKmh = 6.0, distanceM = (s * 6.0 / 3.6).toInt(), elapsedSec = s, inclinePct = 1.0, heartRate = 120))
        val rec = t.toRecord("tm1", 600_000L)!!
        assertEquals(WalkVenue.INDOOR, rec.venue)
        assertEquals(600, rec.activeSec); assertEquals(1000.0, rec.distanceM.toDouble(), 5.0); assertEquals(6.0, rec.avgKmh, 0.1)
        assertTrue(rec.steps in 1100..1700); assertTrue(rec.kcal > 20); assertFalse(rec.hasRoute)
        assertEquals(120, t.live().avgHeartRate!!)
        assertTrue(isSafeWalkId(rec.id))
    }

    @Test fun trackerWithoutOdometerIntegratesSpeedAndSurvivesAStall() {
        val t = TreadmillTracker(body, 0L)
        for (s in 0..60) t.onReading(s * 1000L, TreadmillReading(speedKmh = 7.2))     // 2 m/s for 60 s = 120 m
        t.onReading(500_000L, TreadmillReading(speedKmh = 7.2))                         // a long silence is not walked
        assertEquals(120.0, t.live().distanceM.toDouble(), 3.0)
    }

    @Test fun tooLittleIsNotSaved() {
        val t = TreadmillTracker(body, 0L)
        for (s in 0..10) t.onReading(s * 1000L, TreadmillReading(speedKmh = 5.0))
        assertNull(t.toRecord("tm2", 10_000L))
    }

    @Test fun typedSessionUsesSpeedTimesTimeAndIsClamped() {
        val r = TreadmillRecords.fromTyped("tm3", 10_000_000L, 30, 6.0, 2.0, null, body)!!
        assertEquals(3000, r.distanceM); assertEquals(1800, r.activeSec); assertEquals(WalkVenue.INDOOR, r.venue)
        assertNull(TreadmillRecords.fromTyped("tm4", 1L, 0, 6.0, 0.0, null, body))
        assertEquals(600 * 60, TreadmillRecords.fromTyped("tm5", 1L, 9999, 1.0, 0.0, null, body)!!.activeSec)
        assertEquals(1500, TreadmillRecords.fromTyped("tm6", 1L, 20, 99.0, 0.0, 1500, body)!!.distanceM)
        assertEquals(1.5, parseTypedNumber("1,5")!!, 0.0001); assertNull(parseTypedNumber("abc")); assertNull(parseTypedNumber("-3"))
    }

    @Test fun importedWorkoutHasAStableIdSoItIsNotDuplicated() {
        val a = TreadmillRecords.fromImport("hc-key-1", 0L, 1_800_000L, 3000, 4000, body)!!
        val b = TreadmillRecords.fromImport("hc-key-1", 0L, 1_800_000L, 3000, 4000, body)!!
        assertEquals(a.id, b.id); assertTrue(isSafeWalkId(a.id)); assertEquals(4000, a.steps)
        assertEquals(1, addWalkRecord(addWalkRecord(emptyList(), a).first, b).first.size)
        assertNotEquals(a.id, TreadmillRecords.fromImport("hc-key-2", 0L, 1_800_000L, 3000, null, body)!!.id)
        assertNull(TreadmillRecords.fromImport("k", 0L, 1_800_000L, null, null, body))
        assertNotNull(TreadmillRecords.fromImport("k", 0L, 1_800_000L, null, 4000, body))   // distance from steps
    }
}
