package com.holysteps.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.SleepClassifyEvent
import com.google.android.gms.location.SleepSegmentEvent
import com.google.android.gms.location.SleepSegmentRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The rules behind "Sleep from this phone", kept free of Android so they can be tested.
 *
 * Google Play services watches the phone's movement and the room's light and tells us two things: once you are up,
 * the night it believes you slept (a "segment"); and every few minutes, how likely it is that you are asleep
 * (a "reading"). The segment is used when there is one. When there isn't, the night is worked out here from the
 * readings: the longest unbroken stretch in which they said "asleep".
 */
object PhoneSleepLogic {
    const val SRC_API = "segment"
    const val SRC_READINGS = "readings"

    /** Anything shorter is a nap or a mistake, not a night. */
    const val MIN_MINUTES = 120
    const val MAX_NIGHTS = 90
    /** A reading at or above this (0 to 100) counts as asleep. */
    const val ASLEEP = 50
    /** Readings further apart than this don't belong to the same stretch of sleep. */
    const val MAX_GAP_MS = 45 * 60_000L
    /** One or two awake readings in a row (turning over, checking the time) don't end the night. */
    const val STIR_READINGS = 2
    /** Readings older than this are dropped. */
    const val KEEP_READINGS_MS = 36 * 3_600_000L

    data class Night(val startMs: Long, val endMs: Long, val source: String) {
        val minutes: Int get() = ((endMs - startMs) / 60_000L).toInt().coerceAtLeast(0)
    }

    data class Reading(val atMs: Long, val confidence: Int)

    /** The longest stretch of "asleep" readings, or null when there is no stretch long enough to be a night. */
    fun fromReadings(readings: List<Reading>): Night? {
        var best: Night? = null
        var start = -1L
        var lastAsleep = -1L
        var prev = -1L
        var stirs = 0
        fun close() {
            if (start >= 0 && lastAsleep > start) {
                val n = Night(start, lastAsleep, SRC_READINGS)
                if (n.minutes >= MIN_MINUTES && n.minutes > (best?.minutes ?: 0)) best = n
            }
            start = -1L; lastAsleep = -1L; stirs = 0
        }
        for (r in readings.sortedBy { it.atMs }) {
            if (prev >= 0 && r.atMs - prev > MAX_GAP_MS) close()
            prev = r.atMs
            if (r.confidence >= ASLEEP) {
                if (start < 0) start = r.atMs
                lastAsleep = r.atMs
                stirs = 0
            } else if (start >= 0) {
                stirs++
                if (stirs > STIR_READINGS) close()
            }
        }
        close()
        return best
    }

    private fun overlaps(a: Night, b: Night) = a.startMs < b.endMs && b.startMs < a.endMs

    /**
     * Adds a night, replacing any kept night it overlaps. A night worked out from readings never replaces one that
     * came as a segment, because the segment is the better answer for the same hours.
     */
    fun merge(nights: List<Night>, add: Night): List<Night> {
        if (add.minutes < MIN_MINUTES) return nights
        val clash = nights.filter { overlaps(it, add) }
        if (add.source != SRC_API && clash.any { it.source == SRC_API }) return nights
        return (nights - clash.toSet() + add).sortedBy { it.endMs }.takeLast(MAX_NIGHTS)
    }

    /** The night that ended in the 18 hours before [now], if any: "last night". */
    fun lastNight(nights: List<Night>, now: Long): Night? =
        nights.filter { it.endMs <= now && now - it.endMs <= 18 * 3_600_000L }.maxByOrNull { it.minutes }

    /** Average minutes asleep over the latest [n] nights; null until there are at least three. */
    fun average(nights: List<Night>, n: Int = 7): Int? =
        nights.takeLast(n).takeIf { it.size >= 3 }?.map { it.minutes }?.average()?.toInt()

    fun trimReadings(readings: List<Reading>, now: Long): List<Reading> =
        readings.filter { now - it.atMs in 0..KEEP_READINGS_MS }.sortedBy { it.atMs }

    // Kept as plain text ("start,end,source;…") so nothing here needs Android's JSON classes.
    fun serialize(nights: List<Night>): String = nights.joinToString(";") { "${it.startMs},${it.endMs},${it.source}" }

    fun parse(raw: String?): List<Night> = raw.orEmpty().split(';').mapNotNull { part ->
        val f = part.split(',')
        val s = f.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
        val e = f.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
        if (e <= s) null else Night(s, e, if (f.getOrNull(2) == SRC_API) SRC_API else SRC_READINGS)
    }.sortedBy { it.endMs }.takeLast(MAX_NIGHTS)

    fun serializeReadings(readings: List<Reading>): String = readings.joinToString(";") { "${it.atMs},${it.confidence}" }

    fun parseReadings(raw: String?): List<Reading> = raw.orEmpty().split(';').mapNotNull { part ->
        val f = part.split(',')
        val t = f.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
        val c = f.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
        Reading(t, c.coerceIn(0, 100))
    }
}

/**
 * Sleep from this phone, for people without a ring or watch. Off until the person turns it on. Everything is worked
 * out and kept on the phone: the hours of each night, never sound, never location. Costs nothing to run.
 */
object PhoneSleep {
    private const val PREFS = "phone_sleep"          // included in the encrypted backup
    private const val K_ON = "on"
    private const val K_NIGHTS = "nights"
    private const val K_READINGS = "readings"
    private const val REQUEST = 4917

    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on.asStateFlow()
    private val _nights = MutableStateFlow<List<PhoneSleepLogic.Night>>(emptyList())
    val nights: StateFlow<List<PhoneSleepLogic.Night>> = _nights.asStateFlow()
    /** Set when Google Play services refused to start sleep updates, so the card can say so. */
    private val _failed = MutableStateFlow(false)
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Called when the app starts (which also happens after a restart of the phone): picks the updates up again. */
    fun init(ctx: Context) {
        val p = prefs(ctx)
        _on.value = p.getBoolean(K_ON, false)
        _nights.value = PhoneSleepLogic.parse(p.getString(K_NIGHTS, null))
        if (_on.value) register(ctx)
    }

    /** Android 10 or newer with Google Play services. */
    fun available(ctx: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && runCatching {
        com.google.android.gms.common.GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(ctx) ==
            com.google.android.gms.common.ConnectionResult.SUCCESS
    }.getOrDefault(false)

    fun permitted(ctx: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    fun setOn(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean(K_ON, value).apply()
        _on.value = value
        if (value) register(ctx) else unregister(ctx)
    }

    private fun pending(ctx: Context): PendingIntent {
        // Play services fills the events into the intent, so on Android 12 and newer it has to be mutable.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(ctx.applicationContext, REQUEST, Intent(ctx.applicationContext, PhoneSleepReceiver::class.java), flags)
    }

    @SuppressLint("MissingPermission")   // checked by permitted()
    fun register(ctx: Context) {
        if (!_on.value || !available(ctx) || !permitted(ctx)) return
        runCatching {
            ActivityRecognition.getClient(ctx.applicationContext)
                .requestSleepSegmentUpdates(pending(ctx), SleepSegmentRequest.getDefaultSleepSegmentRequest())
                .addOnSuccessListener { _failed.value = false }
                .addOnFailureListener { _failed.value = true }
        }.onFailure { _failed.value = true }
    }

    @SuppressLint("MissingPermission")
    private fun unregister(ctx: Context) {
        runCatching { ActivityRecognition.getClient(ctx.applicationContext).removeSleepSegmentUpdates(pending(ctx)) }
    }

    private fun readings(ctx: Context) = PhoneSleepLogic.parseReadings(prefs(ctx).getString(K_READINGS, null))

    private fun keep(ctx: Context, nights: List<PhoneSleepLogic.Night>) {
        prefs(ctx).edit().putString(K_NIGHTS, PhoneSleepLogic.serialize(nights)).apply()
        _nights.value = nights
    }

    private fun loaded(ctx: Context): List<PhoneSleepLogic.Night> =
        _nights.value.ifEmpty { PhoneSleepLogic.parse(prefs(ctx).getString(K_NIGHTS, null)) }

    /** A night reported once the person is up. [ok] is false when Play services couldn't tell. */
    @Synchronized fun onSegments(ctx: Context, segments: List<Triple<Long, Long, Boolean>>) {
        if (!prefs(ctx).getBoolean(K_ON, false)) return
        var list = loaded(ctx)
        segments.filter { it.third }.forEach { list = PhoneSleepLogic.merge(list, PhoneSleepLogic.Night(it.first, it.second, PhoneSleepLogic.SRC_API)) }
        // No usable segment: work the night out from the readings instead.
        if (segments.none { it.third }) PhoneSleepLogic.fromReadings(readings(ctx))?.let { list = PhoneSleepLogic.merge(list, it) }
        keep(ctx, list)
    }

    @Synchronized fun onReadings(ctx: Context, fresh: List<PhoneSleepLogic.Reading>) {
        if (!prefs(ctx).getBoolean(K_ON, false)) return
        val all = PhoneSleepLogic.trimReadings(readings(ctx) + fresh, System.currentTimeMillis())
        prefs(ctx).edit().putString(K_READINGS, PhoneSleepLogic.serializeReadings(all)).apply()
    }

    /**
     * Called when the Sleep screen opens. If the morning's segment never came, the night is worked out from the
     * readings, but only once the sleep has been over for half an hour, so a night still going on isn't cut short.
     */
    @Synchronized fun catchUp(ctx: Context, now: Long = System.currentTimeMillis()) {
        if (!prefs(ctx).getBoolean(K_ON, false)) return
        val n = PhoneSleepLogic.fromReadings(readings(ctx)) ?: return
        if (now - n.endMs < 30 * 60_000L) return
        val merged = PhoneSleepLogic.merge(loaded(ctx), n)
        if (merged != _nights.value) keep(ctx, merged)
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(K_NIGHTS).remove(K_READINGS).apply()
        _nights.value = emptyList()
    }
}

/** Receives the night and the readings from Google Play services. */
class PhoneSleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching {
            if (SleepClassifyEvent.hasEvents(intent)) {
                PhoneSleep.onReadings(context, SleepClassifyEvent.extractEvents(intent).map { PhoneSleepLogic.Reading(it.timestampMillis, it.confidence) })
            }
            if (SleepSegmentEvent.hasEvents(intent)) {
                PhoneSleep.onSegments(context, SleepSegmentEvent.extractEvents(intent).map {
                    Triple(it.startTimeMillis, it.endTimeMillis, it.status == SleepSegmentEvent.STATUS_SUCCESSFUL)
                })
            }
        }
    }
}
