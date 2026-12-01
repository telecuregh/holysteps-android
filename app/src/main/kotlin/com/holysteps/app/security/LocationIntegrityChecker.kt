package com.holysteps.app.security

import android.content.Context
import android.location.Location
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import com.holysteps.app.blocker.DnsVpnService
import com.holysteps.app.data.haversineM

/**
 * What a recorded walk's GPS fixes are worth. One thing is proof and drops the fix: Android itself marking it as
 * coming from a mock-location app. The rest are signs that go into the trust report and are never held against the
 * walk on their own, because honest walks run into them too:
 *
 *  - a jump no vehicle could make (a tunnel exit, a cold start between tall buildings);
 *  - the GPS moving while the phone's motion sensor says it lies perfectly still (a smooth ride with the walk still
 *    running, or a GPS faker that hides its mock flag);
 *  - a VPN that isn't HolySteps' own site filter, and developer options being on.
 *
 * The walk recorder has its own filters for bad fixes (speed, accuracy, "footsteps have stopped"); this class does
 * not second-guess them. The decisions are in [LocationRules], which has no Android in it and is unit-tested.
 */
class LocationIntegrityChecker(private val ctx: Context) {

    enum class Flag { MOCK_LOCATION, GPS_TELEPORT, ACCEL_GPS_MISMATCH, EXTERNAL_VPN, DEV_OPTIONS_ON }

    /** [drop]: leave this fix out of the walk. [flags]: what was seen on it. */
    data class Verdict(val drop: Boolean, val flags: Set<Flag>)

    private val rules = LocationRules()
    private val seen = HashSet<Flag>()
    @Volatile private var staticFlags: Set<Flag> = emptySet()
    @Volatile private var lastStaticAt = 0L

    /** The VPN and developer-options checks, which need no GPS fix. Re-read once a minute while fixes arrive. */
    fun evaluateStaticRisks() {
        val flags = HashSet<Flag>()
        if (isExternalVpnActive()) flags += Flag.EXTERNAL_VPN
        if (isDeveloperOptionsOn()) flags += Flag.DEV_OPTIONS_ON
        staticFlags = flags
        lastStaticAt = SystemClock.elapsedRealtime()
    }

    /** Judges one GPS fix. Call from the location callback, on whatever thread it runs. */
    @Synchronized
    fun onLocation(location: Location): Verdict {
        val now = SystemClock.elapsedRealtime()
        if (now - lastStaticAt > 60_000L) evaluateStaticRisks()
        val r = rules.onFix(
            mock = isMock(location), lat = location.latitude, lon = location.longitude,
            fixMs = location.elapsedRealtimeNanos / 1_000_000L, speedMps = if (location.hasSpeed()) location.speed else null, nowMs = now
        )
        val flags = HashSet<Flag>(staticFlags)
        if (r.mock) flags += Flag.MOCK_LOCATION
        if (r.teleport) flags += Flag.GPS_TELEPORT
        if (r.stillButMoving) flags += Flag.ACCEL_GPS_MISMATCH
        if (r.mock) Log.w(TAG, "mock location fix dropped (provider=${location.provider})")
        seen += flags
        return Verdict(drop = r.mock, flags = flags)
    }

    /** One accelerometer reading: the length of the acceleration vector minus gravity, in m/s². */
    fun onAccelSample(magnitude: Float) = rules.onAccel(magnitude, SystemClock.elapsedRealtime())

    /** Everything seen since the last successful report, by name. */
    @Synchronized fun seenFlags(): Set<String> = seen.map { it.name }.toSet()
    @Synchronized fun clearSeen(sent: Set<String>) { seen.removeAll { it.name in sent } }

    @Suppress("DEPRECATION")
    private fun isMock(loc: Location): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) loc.isMock else loc.isFromMockProvider

    /** A VPN is up and it is not HolySteps' own site filter (which is a local VPN). */
    private fun isExternalVpnActive(): Boolean = try {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && !runCatching { DnsVpnService.running.value }.getOrDefault(false)
    } catch (_: Exception) { false }

    private fun isDeveloperOptionsOn(): Boolean = try {
        Settings.Global.getInt(ctx.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
    } catch (_: Exception) { false }

    companion object {
        private const val TAG = "LocIntegrity"
        /** Gravity, to turn an accelerometer vector's length into movement (m/s²). */
        const val GRAVITY_MS2 = 9.81f
    }
}

/** The decisions behind [LocationIntegrityChecker], on plain numbers. All times are the monotonic clock in milliseconds. */
internal class LocationRules {
    data class Result(val mock: Boolean, val teleport: Boolean, val stillButMoving: Boolean)

    private var prevLat = 0.0
    private var prevLon = 0.0
    private var prevMs = -1L

    // The motion sensor's last few seconds.
    private val accel = FloatArray(ACCEL_WINDOW)
    private val accelAt = LongArray(ACCEL_WINDOW)
    private var accelCount = 0
    private var accelHead = 0
    private var mismatchSince = -1L

    @Synchronized
    fun onAccel(magnitude: Float, nowMs: Long) {
        accel[accelHead] = magnitude; accelAt[accelHead] = nowMs
        accelHead = (accelHead + 1) % ACCEL_WINDOW
        if (accelCount < ACCEL_WINDOW) accelCount++
    }

    /**
     * How much the phone itself moved in the last few seconds (variance of the readings, m²/s⁴), or null when the
     * sensor hasn't said anything recent enough to judge by: with the screen off some phones deliver its readings in
     * late batches, and an old "lying still" must not be held against a walk that has since begun.
     */
    @Synchronized
    fun recentMotion(nowMs: Long): Float? {
        var n = 0; var sum = 0.0; var oldest = Long.MAX_VALUE; var newest = Long.MIN_VALUE
        for (i in 0 until accelCount) {
            val at = accelAt[i]
            if (nowMs - at > ACCEL_FRESH_MS) continue
            n++; sum += accel[i]; if (at < oldest) oldest = at; if (at > newest) newest = at
        }
        if (n < ACCEL_MIN_SAMPLES || newest - oldest < ACCEL_MIN_SPAN_MS || nowMs - newest > ACCEL_NEWEST_MS) return null
        val mean = sum / n
        var sq = 0.0
        for (i in 0 until accelCount) if (nowMs - accelAt[i] <= ACCEL_FRESH_MS) { val d = accel[i] - mean; sq += d * d }
        return (sq / n).toFloat()
    }

    @Synchronized
    fun onFix(mock: Boolean, lat: Double, lon: Double, fixMs: Long, speedMps: Float?, nowMs: Long): Result {
        var teleport = false
        if (prevMs >= 0) {
            val dt = (fixMs - prevMs) / 1000.0
            if (dt in 1.0..300.0) teleport = haversineM(prevLat, prevLon, lat, lon) / dt * 3.6 > TELEPORT_KPH
        }
        prevLat = lat; prevLon = lon; prevMs = fixMs

        // Moving by GPS while the phone itself is still: only when it has lasted, on fresh sensor readings.
        val motion = recentMotion(nowMs)
        val mismatch = motion != null && speedMps != null && speedMps > MOVING_MPS && motion < STILL_VARIANCE
        if (!mismatch) mismatchSince = -1L else if (mismatchSince < 0) mismatchSince = nowMs
        val stillButMoving = mismatch && nowMs - mismatchSince >= MISMATCH_HOLD_MS
        return Result(mock, teleport, stillButMoving)
    }

    companion object {
        /** Faster than this between two fixes is no vehicle on the ground. */
        const val TELEPORT_KPH = 300.0
        const val MOVING_MPS = 1.5f
        /** A phone on a table reads under this; one on a walking person reads 0.5 and up. */
        const val STILL_VARIANCE = 0.02f
        const val MISMATCH_HOLD_MS = 30_000L
        const val ACCEL_WINDOW = 32
        const val ACCEL_FRESH_MS = 6_000L
        const val ACCEL_NEWEST_MS = 2_000L
        const val ACCEL_MIN_SAMPLES = 10
        const val ACCEL_MIN_SPAN_MS = 2_000L
    }
}
