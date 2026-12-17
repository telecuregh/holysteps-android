package com.holysteps.app.data

// ═════════════════════════════════════════════════════════════════════════════
// Bluetooth Fitness Machine Service (FTMS 1.0), read only. Pure Kotlin: no Android types, so it is unit-tested on the JVM.
// Treadmill Data (0x2ACD), Fitness Machine Feature (0x2ACC) and Heart Rate Measurement (0x2A37, a strap or a treadmill that
// shares one). All values are little-endian. Nothing here ever writes to a machine.
//
// PACE VERDICT (checked 2026-12-17): Instantaneous Pace and Average Pace are each ONE byte (uint8), DecimalExponent -1, and the
// unit in the Bluetooth SIG GATT XML (org.bluetooth.characteristic.treadmill_data, mirrored by oesmith/gatt-xml) is
// "org.bluetooth.unit.velocity.kilometre_per_minute", described as "Kilometer per minute with a resolution of 0.1". The FTMS 1.0.1
// text (sections 4.4.1.8, 4.4.1.9) only says the value is "directly related to the speed ... but presented with different units".
// So the raw value / 10 is kilometers per MINUTE (a speed), NOT minutes per kilometer. 0.1 km/min = 6 km/h steps, far too coarse
// for walking, and qdomyos-zwift's treadmill parser just skips both bytes (index += 1). Earlier code (and the shared vectors) read
// raw/10 as min/km, which no source supports. We keep the literal unit (paceKmPerMin) but never display it: the app shows speed
// and derives min per km from speed itself. Other platforms should match: raw uint8 / 10 = km/min, 0 and 0xFF = not available.
// ═════════════════════════════════════════════════════════════════════════════

object Ftms {
    const val SERVICE_FITNESS_MACHINE = "00001826-0000-1000-8000-00805f9b34fb"
    const val CHAR_TREADMILL_DATA = "00002acd-0000-1000-8000-00805f9b34fb"
    const val CHAR_FEATURE = "00002acc-0000-1000-8000-00805f9b34fb"
    const val SERVICE_HEART_RATE = "0000180d-0000-1000-8000-00805f9b34fb"
    const val CHAR_HEART_RATE = "00002a37-0000-1000-8000-00805f9b34fb"
    const val CCCD = "00002902-0000-1000-8000-00805f9b34fb"
}

/** One Treadmill Data notification. A null field means the machine did not send it (or sent its "not available" value). */
data class TreadmillReading(
    val speedKmh: Double? = null,
    val avgSpeedKmh: Double? = null,
    val distanceM: Int? = null,
    val inclinePct: Double? = null,
    val rampDeg: Double? = null,
    val elevGainM: Double? = null,
    val elevLossM: Double? = null,
    /** Instantaneous Pace exactly as the spec defines it: kilometers PER MINUTE (a speed-like unit), 0.1 resolution. See the verdict at the top of this file. Not shown in the app. */
    val paceKmPerMin: Double? = null,
    /** Average Pace, same unit as [paceKmPerMin]. */
    val avgPaceKmPerMin: Double? = null,
    val energyKcal: Int? = null,
    val energyPerHour: Int? = null,
    val heartRate: Int? = null,
    val met: Double? = null,
    val elapsedSec: Int? = null,
    val remainingSec: Int? = null,
    val forceN: Int? = null,
    val powerW: Int? = null
)

/** What the machine says it can report, from Fitness Machine Feature (0x2ACC). */
data class FtmsFeatures(
    val avgSpeed: Boolean, val totalDistance: Boolean, val inclination: Boolean, val elevationGain: Boolean,
    val pace: Boolean, val stepCount: Boolean, val expendedEnergy: Boolean, val heartRate: Boolean,
    val metabolicEquivalent: Boolean, val elapsedTime: Boolean, val remainingTime: Boolean, val power: Boolean
)

object FtmsParser {
    private class Cursor(val b: ByteArray, var i: Int = 0) {
        fun need(n: Int) = i + n <= b.size
        fun u8(): Int { val v = b[i].toInt() and 0xFF; i += 1; return v }
        fun u16(): Int { val v = (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8); i += 2; return v }
        fun s16(): Int = u16().toShort().toInt()
        fun u24(): Int { val v = (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8) or ((b[i + 2].toInt() and 0xFF) shl 16); i += 3; return v }
    }

    /**
     * Treadmill Data. Returns null for a packet too short for the fields its own flags promise (never throws).
     * Flag bits: 0 More Data (inverted: speed is present when it is 0), 1 average speed, 2 total distance, 3 inclination and
     * ramp angle, 4 elevation gain, 5 instantaneous pace, 6 average pace, 7 expended energy, 8 heart rate, 9 metabolic
     * equivalent, 10 elapsed time, 11 remaining time, 12 force on belt and power output.
     */
    fun parseTreadmillData(bytes: ByteArray?): TreadmillReading? {
        if (bytes == null || bytes.size < 2) return null
        val c = Cursor(bytes)
        val flags = c.u16()
        fun has(bit: Int) = (flags shr bit) and 1 == 1
        var speed: Double? = null; var avg: Double? = null; var dist: Int? = null
        var incline: Double? = null; var ramp: Double? = null; var gain: Double? = null; var loss: Double? = null
        var pace: Double? = null; var avgPace: Double? = null; var kcal: Int? = null; var kcalH: Int? = null; var hr: Int? = null; var met: Double? = null
        var elapsed: Int? = null; var remaining: Int? = null; var force: Int? = null; var power: Int? = null
        if (!has(0)) { if (!c.need(2)) return null; speed = c.u16() / 100.0 }
        if (has(1)) { if (!c.need(2)) return null; avg = c.u16() / 100.0 }
        if (has(2)) { if (!c.need(3)) return null; dist = c.u24() }
        if (has(3)) {
            if (!c.need(4)) return null
            val inc = c.s16(); val rp = c.s16()
            if (inc != 0x7FFF) incline = inc / 10.0
            if (rp != 0x7FFF) ramp = rp / 10.0
        }
        if (has(4)) {
            if (!c.need(4)) return null
            val g = c.u16(); val l = c.u16()
            if (g != 0xFFFF) gain = g / 10.0
            if (l != 0xFFFF) loss = l / 10.0
        }
        if (has(5)) { if (!c.need(1)) return null; val p = c.u8(); if (p != 0xFF && p > 0) pace = p / 10.0 }
        if (has(6)) { if (!c.need(1)) return null; val p = c.u8(); if (p != 0xFF && p > 0) avgPace = p / 10.0 }
        if (has(7)) {
            if (!c.need(5)) return null
            val total = c.u16(); val perHour = c.u16(); c.u8()
            if (total != 0xFFFF) kcal = total
            if (perHour != 0xFFFF) kcalH = perHour
        }
        if (has(8)) { if (!c.need(1)) return null; val h = c.u8(); if (h in 1..254) hr = h }
        if (has(9)) { if (!c.need(1)) return null; val m = c.u8(); if (m != 0xFF) met = m / 10.0 }
        if (has(10)) { if (!c.need(2)) return null; val e = c.u16(); if (e != 0xFFFF) elapsed = e }
        if (has(11)) { if (!c.need(2)) return null; val r = c.u16(); if (r != 0xFFFF) remaining = r }
        if (has(12)) { if (!c.need(4)) return null; val f = c.s16(); val p = c.s16(); if (f != 0x7FFF) force = f; if (p != 0x7FFF) power = p }
        return TreadmillReading(speed, avg, dist, incline, ramp, gain, loss, pace, avgPace, kcal, kcalH, hr, met, elapsed, remaining, force, power)
    }

    /** Heart Rate Measurement (0x2A37): bit 0 of the flags picks an 8 or 16 bit value. Null if short or 0 (not worn). */
    fun parseHeartRate(bytes: ByteArray?): Int? {
        if (bytes == null || bytes.size < 2) return null
        val wide = (bytes[0].toInt() and 1) == 1
        val v = if (wide) { if (bytes.size < 3) return null; (bytes[1].toInt() and 0xFF) or ((bytes[2].toInt() and 0xFF) shl 8) } else bytes[1].toInt() and 0xFF
        return v.takeIf { it in 1..254 }
    }

    /** Fitness Machine Feature (0x2ACC): the first uint32 is what the machine reports. Null if shorter than 4 bytes. */
    fun parseFeatures(bytes: ByteArray?): FtmsFeatures? {
        if (bytes == null || bytes.size < 4) return null
        val v = (bytes[0].toLong() and 0xFF) or ((bytes[1].toLong() and 0xFF) shl 8) or ((bytes[2].toLong() and 0xFF) shl 16) or ((bytes[3].toLong() and 0xFF) shl 24)
        fun b(n: Int) = (v shr n) and 1L == 1L
        return FtmsFeatures(avgSpeed = b(0), totalDistance = b(2), inclination = b(3), elevationGain = b(4), pace = b(5), stepCount = b(6),
            expendedEnergy = b(9), heartRate = b(10), metabolicEquivalent = b(11), elapsedTime = b(12), remainingTime = b(13), power = b(14))
    }
}

/**
 * Wahoo "Direct Connect" (DirCon) framing: the same FTMS characteristics carried over a local TCP socket, found over mDNS as
 * `_wahoo-fitness-tnp._tcp`. Message: version (1), id, sequence, response code, length (uint16, big endian), then the payload.
 * Written from the openly published description used by community clients; not confirmed against a real machine here.
 */
object DirCon {
    const val MDNS_TYPE = "_wahoo-fitness-tnp._tcp."
    const val VERSION = 1
    const val MSG_DISCOVER_SERVICES = 1
    const val MSG_DISCOVER_CHARACTERISTICS = 2
    const val MSG_READ = 3
    const val MSG_ENABLE_NOTIFICATIONS = 5
    const val MSG_NOTIFICATION = 6
    const val HEADER = 6

    class Message(val id: Int, val seq: Int, val response: Int, val payload: ByteArray)

    /** The 16 bytes a DirCon message uses for a 128-bit UUID, in wire order. */
    fun uuidBytes(uuid: String): ByteArray {
        val hex = uuid.replace("-", "")
        require(hex.length == 32)
        return ByteArray(16) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    fun uuidString(b: ByteArray, off: Int = 0): String? {
        if (b.size < off + 16) return null
        val h = (0 until 16).joinToString("") { "%02x".format(b[off + it].toInt() and 0xFF) }
        return "${h.substring(0, 8)}-${h.substring(8, 12)}-${h.substring(12, 16)}-${h.substring(16, 20)}-${h.substring(20)}"
    }

    fun encode(id: Int, seq: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val out = ByteArray(HEADER + payload.size)
        out[0] = VERSION.toByte(); out[1] = id.toByte(); out[2] = seq.toByte(); out[3] = 0
        out[4] = (payload.size shr 8).toByte(); out[5] = payload.size.toByte()
        payload.copyInto(out, HEADER)
        return out
    }

    /** Reads one message from the front of [buf] (first [len] bytes). Returns it and how many bytes it used, or null when not complete yet or not a DirCon frame. */
    fun decode(buf: ByteArray, len: Int): Pair<Message, Int>? {
        if (len < HEADER || buf[0].toInt() != VERSION) return null
        val n = ((buf[4].toInt() and 0xFF) shl 8) or (buf[5].toInt() and 0xFF)
        if (len < HEADER + n) return null
        return Message(buf[1].toInt() and 0xFF, buf[2].toInt() and 0xFF, buf[3].toInt() and 0xFF, buf.copyOfRange(HEADER, HEADER + n)) to (HEADER + n)
    }

    fun enablePayload(charUuid: String, on: Boolean): ByteArray = uuidBytes(charUuid) + byteArrayOf(if (on) 1 else 0)

    /** A notification's characteristic and value, or null if short. */
    fun notification(m: Message): Pair<String, ByteArray>? {
        if (m.id != MSG_NOTIFICATION || m.payload.size < 16) return null
        return (uuidString(m.payload) ?: return null) to m.payload.copyOfRange(16, m.payload.size)
    }
}
