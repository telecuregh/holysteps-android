package com.holysteps.app.data

import android.content.Context
import android.os.Bundle
import com.holysteps.app.data.net.Net
import com.holysteps.app.data.relay.RelayPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Anonymous usage counts (owner decision Dec 15; METRICS-API.md). The phone keeps a counter per feature per day in its
 * encrypted store, and once a day sends one batch for each finished day to `POST /holysteps/api/metrics/daily`:
 * {day, app, ver, os, cc, plan, counts}. No id of any kind (no account, install, device or advertising id, no session
 * code), no time finer than the day, counts capped at 999, sent at a random time after midnight.
 *
 * - On by default in every country; "Share anonymous usage counts" in Profile → Privacy turns it off and deletes the
 *   waiting counts. A one-time notice on first launch says so, with a "Turn off" button.
 * - Never counted at all in Teen Mode or while a Kids Profile is open.
 * - Never anything a person writes or logs: only that a feature was used. The whole Cycle area is one coarse counter,
 *   `cycle_opened`; other wellness logs are `wellness_opened`.
 * - Problem codes (an audio file that failed) stay on the phone for "Share with support"; they are never sent.
 */
object FeatureUse {
    const val FLAG = "usage_analytics"
    private const val PREFS = "feature_use_v2"
    private const val K_ON = "on"
    private const val K_NOTICE = "notice_shown"
    private const val MAX_NAMES = 80
    private const val CAP = 999
    private const val KEEP_DAYS = 7

    const val NOTICE = "HolySteps counts how often features are used, with nothing that identifies you. You can turn this off in Settings."
    const val NOTICE_OFF = "Turn off"
    const val SETTING = "Share anonymous usage counts"
    const val SETTING_ON = "On: once a day, counts of which features were used (no name, no account, no device id, nothing you write)."
    const val SETTING_OFF = "Off: nothing is counted or sent."

    /** The names the server keeps (metrics.ts allow-list). Anything else is never counted. */
    val ALLOWED: Set<String> = setOf(
        "app_opened", "onboarding_done", "settings_opened", "widget_added", "reminder_set", "devotional_opened",
        "bible_read", "prayer_logged", "sermon_played", "audio_sanctuary_played", "verse_memorized", "reading_plan_day",
        "walk_started", "treadmill_session", "workout_started", "form_coach_used", "program_day", "cycle_opened",
        "wellness_opened", "trends_opened", "journal_opened", "freedom_opened", "baby_opened", "community_opened",
        "group_opened", "group_posted", "group_joined", "prayer_wall_opened", "prayer_wall_posted", "duel_played",
        "league_opened", "walk_safety_opened", "live_room_joined", "faith_family_opened", "ai_request", "ai_on_device",
        "backup_made", "backup_restored", "web_linked", "paywall_viewed", "purchase_made", "purchase_restored",
    )

    private val CYCLE_ROUTES = setOf("cycle", "cycle_log", "cycle_headaches", "cycle_circles", "symptom_severity", "her_cycle", "partner_coaching",
        "preg_tools", "teen_cycle", "women_care")

    /** Pure: the counter for a screen route (null = not counted). Tested. */
    fun counterForRoute(route: String): String? {
        val base = route.substringBefore('?').substringBefore('/').lowercase()
        return when {
            base.isBlank() || base.startsWith("kids") -> null
            base in CYCLE_ROUTES -> "cycle_opened"
            base.startsWith("baby") || base.startsWith("np_") || base == "new_parents" -> "baby_opened"
            base.startsWith("freedom") -> "freedom_opened"
            base.contains("journal") -> "journal_opened"
            base == "trends" || base == "weekly_report" -> "trends_opened"
            ScreenKeys.isHealthBase(base) -> "wellness_opened"
            base.startsWith("bible") -> "bible_read"
            base == "devotionals" || base == "journeys" -> "devotional_opened"
            base == "testimonies" -> "prayer_wall_opened"
            base == "leagues" -> "league_opened"
            base == "community" || base == "circles" -> "community_opened"
            base == "church" || base.endsWith("_group") || base == "habit_circles" || base == "family_relay" || base == "reading_together" -> "group_opened"
            base == "settings" || base == "profile" -> "settings_opened"
            base == "plans" || base == "paywall" -> "paywall_viewed"
            base == "form_coach" -> "form_coach_used"
            base == "faith_family" -> "faith_family_opened"
            base.startsWith("safety") || base == "walk_safety" -> "walk_safety_opened"
            else -> null
        }
    }

    /** Pure: the counter for a feature use reported by name (null = not counted). Tested. */
    fun counterForUse(key: String): String? {
        val k = key.lowercase()
        return when {
            k in ALLOWED -> k
            k == "listen_bible" -> "bible_read"
            k.startsWith("listen_sermon") -> "sermon_played"
            k.startsWith("listen_") -> "audio_sanctuary_played"
            k.startsWith("duel_challenge_played") -> "duel_played"
            k.contains("joined") -> "group_joined"
            k.contains("started") -> "group_posted"
            else -> null
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var app: Context? = null
    private val problems = ArrayList<String>()

    /** Never in Teen Mode or a child's space: nothing is even counted there. */
    private val quiet: Boolean get() = KidsMode.active || TeenMode.isTeen

    private fun prefs(ctx: Context) = RelayPrefs.of(ctx, PREFS)

    fun init(ctx: Context) {
        val c = ctx.applicationContext
        app = c
        // The old per-launch analytics file is dropped (nothing from it is ever sent).
        runCatching { c.deleteSharedPreferences("feature_use") }
    }

    /** Kept for the remote-config loader: the console's switch no longer matters (the person's switch does). */
    fun setFlag(ctx: Context, on: Boolean) = Unit
    fun flagOn(): Boolean = app?.let { isOn(it) } ?: false

    fun isOn(ctx: Context): Boolean = prefs(ctx).getBoolean(K_ON, true)

    fun setOn(ctx: Context, on: Boolean) {
        val e = prefs(ctx).edit().putBoolean(K_ON, on)
        if (!on) for (k in prefs(ctx).all.keys) if (k.startsWith("d:")) e.remove(k)
        e.apply()
    }

    /** The one-time first-launch notice: true until it has been shown (never in Teen Mode or a Kids Profile). */
    fun noticeDue(ctx: Context): Boolean = !quiet && !prefs(ctx).getBoolean(K_NOTICE, false)
    fun noticeShown(ctx: Context) { prefs(ctx).edit().putBoolean(K_NOTICE, true).apply() }

    fun recentProblems(): List<String> = synchronized(problems) { problems.toList() }

    fun problem(kind: String, detail: String = "") {
        synchronized(problems) { problems += if (detail.isBlank()) kind else "$kind: ${detail.take(80)}"; while (problems.size > 20) problems.removeAt(0) }
    }

    fun open(route: String?, args: Bundle?) { counterForRoute(route ?: return)?.let { count(it) } }

    fun use(key: String) { counterForUse(key)?.let { count(it) } }

    private fun today(): String = java.time.LocalDate.now().toString()

    /** Adds one to [name] for today. */
    fun count(name: String) {
        val c = app ?: return
        if (quiet || name !in ALLOWED || !isOn(c)) return
        val day = today()
        val p = prefs(c)
        val o = runCatching { JSONObject(p.getString("d:$day", "{}")) }.getOrDefault(JSONObject())
        if (!o.has(name) && o.length() >= MAX_NAMES) return
        o.put(name, (o.optInt(name) + 1).coerceAtMost(CAP))
        p.edit().putString("d:$day", o.toString()).apply()
    }

    fun appForeground() {
        count("app_opened")
        val c = app ?: return
        scope.launch { runCatching { sendDue(c) } }
    }

    fun appBackground() = Unit

    /** Pure: the batch for one finished day (tested: no identifier of any kind). */
    fun batch(day: String, ver: String, os: String, cc: String, paid: Boolean, counts: Map<String, Int>): JSONObject {
        val c = JSONObject()
        for ((k, v) in counts) if (k in ALLOWED) c.put(k, v.coerceIn(0, CAP))
        return JSONObject().put("day", day).put("app", "android").put("ver", ver).put("os", os).put("cc", cc).put("plan", if (paid) "paid" else "free").put("counts", c)
    }

    /** Pure: the app version in the server's format (digits.digits[.digits]), or null. */
    fun version(name: String): String? = Regex("^(\\d{1,3}\\.\\d{1,3}(?:\\.\\d{1,4})?)").find(name)?.groupValues?.get(1)

    /**
     * Sends each finished day (not today), at most once a day, after a random wait of 0-6 hours past midnight that is
     * picked per day. Days older than 7 days are dropped unsent.
     */
    suspend fun sendDue(ctx: Context) {
        if (quiet || !isOn(ctx)) return
        val p = prefs(ctx)
        val now = java.time.LocalDateTime.now()
        val today = now.toLocalDate()
        val waitKey = "wait:$today"
        val waitMin = p.getInt(waitKey, -1).takeIf { it >= 0 } ?: java.security.SecureRandom().nextInt(360).also { p.edit().putInt(waitKey, it).apply() }
        if (now.hour * 60 + now.minute < waitMin) return
        if (p.getString("sentOn", "") == today.toString()) return
        val ver = version(com.holysteps.app.BuildConfig.VERSION_NAME) ?: return
        val os = android.os.Build.VERSION.RELEASE.substringBefore('.').filter { it.isDigit() }.take(2).ifBlank { "0" }
        // Country (METRICS-API cc): the SIM's or network's country, else the device region, else "ZZ".
        val tm = runCatching { ctx.getSystemService(android.telephony.TelephonyManager::class.java) }.getOrNull()
        val cc = listOfNotNull(runCatching { tm?.simCountryIso }.getOrNull(), runCatching { tm?.networkCountryIso }.getOrNull())
            .map { it.uppercase() }.firstOrNull { Regex("^[A-Z]{2}$").matches(it) }
            ?: java.util.Locale.getDefault().country.uppercase().takeIf { Regex("^[A-Z]{2}$").matches(it) } ?: "ZZ"
        val paid = LocalAccount.read(ctx).toDoc().planEnds().active(PlanClock.now()).isNotEmpty()
        val e = p.edit()
        for (k in p.all.keys.filter { it.startsWith("d:") || it.startsWith("wait:") }) {
            val day = k.substringAfter(':')
            val d = runCatching { java.time.LocalDate.parse(day) }.getOrNull() ?: run { e.remove(k); null } ?: continue
            if (k.startsWith("wait:")) { if (d.isBefore(today)) e.remove(k); continue }
            if (!d.isBefore(today)) continue
            if (d.isBefore(today.minusDays(KEEP_DAYS.toLong()))) { e.remove(k); continue }
            val o = runCatching { JSONObject(p.getString(k, "{}")) }.getOrDefault(JSONObject())
            val counts = o.keys().asSequence().associateWith { o.optInt(it) }.filterKeys { it in ALLOWED }
            if (counts.isEmpty()) { e.remove(k); continue }
            val r = runCatching { Net.post("metrics/daily", batch(day, ver, os, cc, paid, counts).toString()) }.getOrNull()
            if (r == null || r.code >= 500) { e.apply(); return }   // retry on a later open
            e.remove(k)                                              // 204, 400 or 429: done with this day
        }
        e.putString("sentOn", today.toString()).apply()
    }
}
