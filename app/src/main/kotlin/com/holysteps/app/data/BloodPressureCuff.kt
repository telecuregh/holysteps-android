package com.holysteps.app.data

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

// ═════════════════════════════════════════════════════════════════════════════
// Bluetooth blood-pressure cuff, read only. Pure Kotlin (no Android types) so it is unit-tested on the JVM.
// The standard Blood Pressure service (0x1810): Blood Pressure Measurement (0x2A35, sent by INDICATION) and the optional
// Intermediate Cuff Pressure (0x2A36, sent by notification while the cuff inflates). Values are IEEE 11073-20601 16-bit
// SFLOAT, little-endian. Same parser as the web app (webapp/src/features/bp/ble.ts) and its test vectors. Nothing is ever
// written to the cuff.
// ═════════════════════════════════════════════════════════════════════════════

object BpGatt {
    const val SERVICE_BLOOD_PRESSURE = "00001810-0000-1000-8000-00805f9b34fb"
    const val CHAR_MEASUREMENT = "00002a35-0000-1000-8000-00805f9b34fb"
    const val CHAR_INTERMEDIATE = "00002a36-0000-1000-8000-00805f9b34fb"
    const val KPA_TO_MMHG = 7.500617
}

data class CuffStatus(val bodyMovement: Boolean, val cuffLoose: Boolean, val irregularPulse: Boolean, val pulseRange: String?, val badPosition: Boolean)

/** One Blood Pressure Measurement. A null field means the cuff did not send it (or sent NaN / NRes / infinity). */
data class CuffReading(
    val kpa: Boolean,
    val systolic: Double?, val diastolic: Double?, val map: Double?,
    /** Whole mmHg (kPa converted); null when the cuff sent no value. */
    val sys: Int?, val dia: Int?,
    /** The cuff's own clock (local time, no zone), or null when it sent none or "unknown". */
    val time: LocalDateTime?,
    val pulse: Int?, val userId: Int?, val status: CuffStatus?
)

object BpParser {
    /** IEEE 11073 SFLOAT: 4-bit signed exponent over a 12-bit signed mantissa. NaN 0x07FF, NRes 0x0800, +INF 0x07FE, -INF 0x0802, reserved 0x0801 give null. */
    fun sfloat(raw: Int): Double? {
        val v = raw and 0xFFFF
        if (v == 0x07FF || v == 0x0800 || v == 0x07FE || v == 0x0802 || v == 0x0801) return null
        var mantissa = v and 0x0FFF
        var exponent = v shr 12
        if (mantissa >= 0x0800) mantissa -= 0x1000
        if (exponent >= 0x8) exponent -= 0x10
        return mantissa * Math.pow(10.0, exponent.toDouble())
    }

    private fun u16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
    private fun u8(b: ByteArray, o: Int) = b[o].toInt() and 0xFF
    private fun toMmHg(x: Double?, kpa: Boolean): Int? = x?.takeIf { it.isFinite() }?.let { (if (kpa) it * BpGatt.KPA_TO_MMHG else it).roundToInt() }

    /** Blood Pressure Measurement (0x2A35). Null when the packet is too short for what its own flags promise (never throws). */
    fun parseMeasurement(b: ByteArray?): CuffReading? {
        if (b == null || b.size < 7) return null
        val flags = u8(b, 0)
        val kpa = flags and 0x01 != 0
        var o = 1
        val sys = sfloat(u16(b, o)); o += 2
        val dia = sfloat(u16(b, o)); o += 2
        val map = sfloat(u16(b, o)); o += 2
        var time: LocalDateTime? = null
        if (flags and 0x02 != 0) {
            if (o + 7 > b.size) return null
            val year = u16(b, o); val mo = u8(b, o + 2); val day = u8(b, o + 3)
            val h = u8(b, o + 4); val mi = u8(b, o + 5); val s = u8(b, o + 6)
            o += 7
            if (year >= 1582 && mo in 1..12 && day in 1..31 && h <= 23 && mi <= 59 && s <= 59)
                time = runCatching { LocalDateTime.of(year, mo, day, h, mi, s) }.getOrNull()
        }
        var pulse: Int? = null
        if (flags and 0x04 != 0) { if (o + 2 > b.size) return null; pulse = sfloat(u16(b, o))?.roundToInt(); o += 2 }
        var user: Int? = null
        if (flags and 0x08 != 0) { if (o + 1 > b.size) return null; user = u8(b, o).takeIf { it != 0xFF }; o += 1 }
        var status: CuffStatus? = null
        if (flags and 0x10 != 0) {
            if (o + 2 > b.size) return null
            val s = u16(b, o); o += 2
            val range = (s shr 3) and 0x3
            status = CuffStatus(s and 0x01 != 0, s and 0x02 != 0, s and 0x04 != 0, when (range) { 0 -> "ok"; 1 -> "high"; 2 -> "low"; else -> null }, s and 0x20 != 0)
        }
        return CuffReading(kpa, sys, dia, map, toMmHg(sys, kpa), toMmHg(dia, kpa), time, pulse, user, status)
    }

    /** Intermediate Cuff Pressure (0x2A36): the cuff pressure in mmHg while it inflates (same layout, first field only). */
    fun parseIntermediate(b: ByteArray?): Int? {
        if (b == null || b.size < 3) return null
        return toMmHg(sfloat(u16(b, 1)), u8(b, 0) and 0x01 != 0)
    }

    /** The reading's time in ms: the cuff's clock read as local time, unless it is missing, before 2000 or more than a minute ahead of [now]. */
    fun readingTime(r: CuffReading, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val t = r.time?.atZone(zone)?.toInstant()?.toEpochMilli() ?: return now
        return if (t >= 946_684_800_000L && t <= now + 60_000L) t else now
    }

    /** Same limits as typing a reading in: top 60-260, bottom 30-180, top above bottom. */
    fun saveable(r: CuffReading): Boolean { val s = r.sys; val d = r.dia; return s != null && d != null && s in 60..260 && d in 30..180 && s > d }
    fun pulseOrNull(r: CuffReading): Int? = r.pulse?.takeIf { it in 30..220 }
}
