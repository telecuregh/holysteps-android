package com.holysteps.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Home blood pressure, the way the AHA/ACC 2025 guideline and Target: BP ask it to be done: a reading is the average
 * of 2 readings 1 minute apart, morning (before medicine) and evening; before a doctor visit, twice a day for 7 days.
 * Categories are the guideline's (unchanged from 2017): normal <120/<80, elevated 120–129/<80, stage 1 130–139 or
 * 80–89, stage 2 ≥140 or ≥90; above 180/120 is severe. Pregnancy and the year after birth use the ACOG limits
 * (Numbers.judge). Readings stay on this phone, sealed. Education, never a diagnosis.
 */
object BloodPressure {
    data class Reading(val atMs: Long, val sys: Int, val dia: Int, val pulse: Int? = null, val note: String = "")
    /** Readings taken within 10 minutes of each other are one sitting; the sitting's value is their average. */
    data class Sitting(val atMs: Long, val sys: Int, val dia: Int, val pulse: Int?, val count: Int, val morning: Boolean)
    data class Avg(val sys: Int, val dia: Int, val sittings: Int)
    data class Alert(val level: Numbers.Band, val title: String, val words: String)

    private const val PREFS = "blood_pressure"
    private const val CHANNEL_ID = "bp_reminders"
    const val SITTING_MS = 10 * 60_000L

    private val _readings = MutableStateFlow<List<Reading>>(emptyList())
    val readings: StateFlow<List<Reading>> = _readings.asStateFlow()
    data class Reminders(val on: Boolean = false, val morning: Int = 7 * 60, val evening: Int = 19 * 60)
    private val _reminders = MutableStateFlow(Reminders())
    val reminders: StateFlow<Reminders> = _reminders.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        val arr = runCatching { JSONArray(LocalCrypto.openString(p.getString("r", null)) ?: "[]") }.getOrElse { JSONArray() }
        _readings.value = (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { o ->
            Reading(o.getLong("t"), o.getInt("s"), o.getInt("d"), o.optInt("p").takeIf { it > 0 }, o.optString("n")) } }.sortedBy { it.atMs }
        _reminders.value = Reminders(p.getBoolean("on", false), p.getInt("am", 7 * 60), p.getInt("pm", 19 * 60))
    }

    private fun save(ctx: Context) {
        val arr = JSONArray()
        _readings.value.forEach { r -> arr.put(JSONObject().put("t", r.atMs).put("s", r.sys).put("d", r.dia).apply { r.pulse?.let { put("p", it) }; if (r.note.isNotBlank()) put("n", r.note) }) }
        prefs(ctx).edit().putString("r", LocalCrypto.sealString(arr.toString())).apply()
    }

    fun add(ctx: Context, r: Reading) { _readings.value = (_readings.value + r).sortedBy { it.atMs }.takeLast(2000); save(ctx) }
    fun remove(ctx: Context, r: Reading) { _readings.value = _readings.value - r; save(ctx) }

    fun setReminders(ctx: Context, rem: Reminders) {
        _reminders.value = rem
        prefs(ctx).edit().putBoolean("on", rem.on).putInt("am", rem.morning).putInt("pm", rem.evening).apply()
        schedule(ctx)
    }

    // ── pure logic ──────────────────────────────────────────────────────────

    fun sittings(list: List<Reading>, zone: ZoneId = ZoneId.systemDefault()): List<Sitting> {
        val out = mutableListOf<Sitting>(); var group = mutableListOf<Reading>()
        fun flush() {
            if (group.isEmpty()) return
            val h = Instant.ofEpochMilli(group.first().atMs).atZone(zone).hour
            val pulses = group.mapNotNull { it.pulse }
            out += Sitting(group.first().atMs, group.map { it.sys }.average().roundToInt(), group.map { it.dia }.average().roundToInt(),
                pulses.takeIf { it.isNotEmpty() }?.average()?.roundToInt(), group.size, h < 12)
            group = mutableListOf()
        }
        for (r in list.sortedBy { it.atMs }) { if (group.isNotEmpty() && r.atMs - group.first().atMs > SITTING_MS) flush(); group += r }
        flush(); return out
    }

    fun average(s: List<Sitting>): Avg? = if (s.isEmpty()) null else Avg(s.map { it.sys }.average().roundToInt(), s.map { it.dia }.average().roundToInt(), s.size)

    fun window(s: List<Sitting>, days: Int, endMs: Long = System.currentTimeMillis()) = s.filter { it.atMs > endMs - days * 86_400_000L && it.atMs <= endMs }

    fun category(sys: Int, dia: Int): String = when {
        sys > 180 || dia > 120 -> "Severe"
        sys >= 140 || dia >= 90 -> "Stage 2 high"
        sys >= 130 || dia >= 80 -> "Stage 1 high"
        sys >= 120 -> "Elevated"
        else -> "Normal"
    }

    /**
     * What the person should know now, most serious first: a severe or (in pregnancy) high reading, a high 7-day home
     * average, a steady rise over the last two weeks, or low readings. Null when nothing needs attention.
     */
    fun alert(list: List<Reading>, perinatal: Boolean, now: Long = System.currentTimeMillis()): Alert? {
        val s = sittings(list)
        val last = s.lastOrNull()
        if (last != null && now - last.atMs < 24 * 3_600_000L) {
            val v = Numbers.judge(BodyBasics.NumberKind.BP, last.sys.toDouble(), last.dia.toDouble(), perinatal = perinatal)
            if (v?.band == Numbers.Band.URGENT) return Alert(Numbers.Band.URGENT, "Your last reading was very high", v.words)
            if (perinatal && v?.band == Numbers.Band.HIGH) return Alert(Numbers.Band.HIGH, "High for pregnancy or after birth", v.words)
            if (last.sys < 90 && last.dia < 60) return Alert(Numbers.Band.WATCH, "Your last reading was low",
                "Low readings are fine for some people. If you feel dizzy, faint, confused or very tired, call your doctor; if you faint or have chest pain, call your local emergency number.")
        }
        val week = window(s, 7, now)
        val avg = average(week)
        if (avg != null && week.size >= 6) {
            if (avg.sys >= 140 || avg.dia >= 90) return Alert(Numbers.Band.HIGH, "Your 7-day average is ${avg.sys}/${avg.dia}",
                "That's stage 2 high at home. Make an appointment with your doctor soon and bring this report.")
            if (avg.sys >= 130 || avg.dia >= 80) return Alert(Numbers.Band.HIGH, "Your 7-day average is ${avg.sys}/${avg.dia}",
                "That's stage 1 high at home (130/80 or more). Talk with your doctor; walking, less salt and less alcohol all lower it.")
        }
        val recent = average(window(s, 14, now)); val before = average(window(s, 14, now - 14 * 86_400_000L))
        if (recent != null && before != null && recent.sittings >= 6 && before.sittings >= 6 && recent.sys - before.sys >= 7 && recent.sys >= 125)
            return Alert(Numbers.Band.WATCH, "Rising over the last two weeks",
                "Your average went from ${before.sys}/${before.dia} to ${recent.sys}/${recent.dia}. Keep measuring twice a day, and mention it to your doctor.")
        return null
    }

    /** Pure: average on days all medicines were taken vs days a dose was missed (needs 3+ sittings of each). */
    fun medicineEffect(list: List<Reading>, meds: List<HealthHelper.Medicine>, taken: List<HealthHelper.Taken>, zone: ZoneId = ZoneId.systemDefault()): Pair<Avg, Avg>? {
        if (meds.isEmpty()) return null
        val doses = meds.sumOf { it.times.size }
        val takenByDay = taken.groupBy { it.date }.mapValues { it.value.size }
        val s = sittings(list)
        val first = taken.minOfOrNull { it.date } ?: return null
        val (on, off) = s.filter { Instant.ofEpochMilli(it.atMs).atZone(zone).toLocalDate().toString() >= first }
            .partition { (takenByDay[Instant.ofEpochMilli(it.atMs).atZone(zone).toLocalDate().toString()] ?: 0) >= doses }
        if (on.size < 3 || off.size < 3) return null
        return average(on)!! to average(off)!!
    }

    /** Before a doctor visit: sittings in the last 7 days, morning and evening (goal 7 of each). */
    fun weekCheck(list: List<Reading>, now: Long = System.currentTimeMillis()): Pair<Int, Int> {
        val w = window(sittings(list), 7, now)
        return w.count { it.morning } to w.count { !it.morning }
    }

    fun report(list: List<Reading>, meds: List<HealthHelper.Medicine>, zone: ZoneId = ZoneId.systemDefault()): String {
        val s = sittings(list)
        val fmt = java.time.format.DateTimeFormatter.ofPattern("EEE MMM d, h:mm a", java.util.Locale.US)
        return buildString {
            appendLine("Home blood pressure report (HolySteps)")
            listOf(7, 30).forEach { d -> average(window(s, d))?.let { a -> appendLine("${d}-day average: ${a.sys}/${a.dia} mmHg from ${a.sittings} sittings (${category(a.sys, a.dia)})") } }
            average(window(s, 30).filter { it.morning })?.let { appendLine("Morning average (30 days): ${it.sys}/${it.dia}") }
            average(window(s, 30).filter { !it.morning })?.let { appendLine("Evening average (30 days): ${it.sys}/${it.dia}") }
            if (meds.isNotEmpty()) appendLine("Medicines: " + meds.joinToString { it.name })
            appendLine(); appendLine("Readings (last 30 days; each is the average of the readings taken together):")
            window(s, 30).reversed().forEach { x ->
                appendLine("${Instant.ofEpochMilli(x.atMs).atZone(zone).format(fmt)}  ${x.sys}/${x.dia}" + (x.pulse?.let { "  pulse $it" } ?: "") + if (x.count > 1) "  (${x.count} readings)" else "")
            }
            appendLine(); append("Measured at home. Not a diagnosis.")
        }
    }

    // ── reminders: morning and evening, skipped when that sitting is already done ──

    fun schedule(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        val wm = runCatching { WorkManager.getInstance(ctx) }.getOrNull() ?: return
        val r = _reminders.value
        for ((tag, minute) in listOf("am" to r.morning, "pm" to r.evening)) {
            val name = "bp_$tag"
            if (!r.on) { wm.cancelUniqueWork(name); continue }
            var at = now.toLocalDate().atStartOfDay().plusMinutes(minute.toLong())
            if (!at.isAfter(now)) at = at.plusDays(1)
            wm.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<BpReminderWorker>()
                .setInputData(workDataOf("tag" to tag)).setInitialDelay(java.time.Duration.between(now, at).toMillis(), TimeUnit.MILLISECONDS).build())
        }
    }

    internal fun fire(ctx: Context, tag: String) {
        if (_readings.value.isEmpty()) init(ctx)
        if (!_reminders.value.on) return
        val zone = ZoneId.systemDefault(); val today = LocalDate.now()
        val morning = tag == "am"
        val done = sittings(_readings.value).any { Instant.ofEpochMilli(it.atMs).atZone(zone).toLocalDate() == today && it.morning == morning }
        if (done || !NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, tr("Blood pressure reminders"), NotificationManager.IMPORTANCE_DEFAULT))
        val id = if (morning) 1801 else 1802
        val open = PendingIntent.getActivity(ctx, id, Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW)
            .putExtra("open_route", "blood_pressure").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr(if (morning) "Morning blood pressure" else "Evening blood pressure"))
            .setContentText(tr(if (morning) "Before medicine and coffee: sit 5 minutes, then take 2 readings 1 minute apart." else "Sit quietly 5 minutes, then take 2 readings 1 minute apart."))
            .setContentIntent(open).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (_: SecurityException) { }
    }
}

class BpReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val tag = inputData.getString("tag") ?: return Result.success()
        BloodPressure.fire(applicationContext, tag)
        BloodPressure.schedule(applicationContext, LocalDateTime.now().plusMinutes(5))
        return Result.success()
    }
}
