package com.holysteps.app.data

import android.content.Context
import android.os.Bundle
import com.holysteps.app.data.net.Net
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Anonymous usage counts (owner decision Dec 15; METRICS-API.md). The phone keeps a counter per feature per day in its
 * encrypted store, and once a day sends one batch for each finished day to `POST /holysteps/api/metrics/daily`:
 * {day, app, ver, os, cc, plan, counts}. No id of any kind (no account, install, device or advertising id, no session
 * code), no time finer than the day, counts capped at 999, sent at a random time after midnight.
 *
 * - On by default in every country; "Share anonymous usage counts" in Profile → Privacy turns it off and deletes the
 *   waiting counts. The switch explains what is counted.
 * - Never counted at all in Teen Mode or while a Kids Profile is open.
 * - Never anything a person writes or logs: only that a feature was used.
 * - Wellness areas (owner decision Dec 15): only "opened", as a 0/1 flag per area per day ([AREA_FLAGS]: Cycle, baby,
 *   Freedom, other wellness), never how often, never a sub-feature or anything logged inside them.
 * - Problem codes (an audio file that failed) stay on the phone for "Share with support"; they are never sent.
 * - v2 (analytics-events.md, UsageEvents.kt): feature events ("e:kind.id"), opens by local hour ("h:id.hh"), a crash flag
 *   ("x:crash") are kept per day in the same sealed store under "v:<day>", and sent as ev / hr / crash, plus seg labels
 *   worked out at send time (never an id). The same quiet / off checks guard every one of them.
 */
object FeatureUse {
    const val FLAG = "usage_analytics"
    private const val PREFS = "feature_use_v2"
    private const val K_ON = "on"
    private const val K_NOTICE = "notice_shown"
    private const val MAX_NAMES = 80
    private const val CAP = 999
    private const val KEEP_DAYS = 7
    private const val K_FIRST = "firstDay"
    private const val K_SEEN = "seen"
    private const val K_STEPS = "steps"
    private const val K_SRC = "src"
    private const val K_CK = "ck"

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
        "backup_made", "backup_restored", "web_linked", "paywall_viewed", "plan_page", "purchase_made", "purchase_restored",
        // The Today card (TODAY-SPEC.md): fixed ids only, never which verse, tip or thought.
        "today_open", "today_word_done", "today_walk_done", "today_care_done", "today_complete", "today_upsell_shown", "today_upsell_tap",
    )

    /** Wellness areas: at most once a day each (0/1), never a count of opens and never anything inside them. */
    val AREA_FLAGS: Set<String> = setOf("cycle_opened", "baby_opened", "freedom_opened", "wellness_opened")

    /** Feature-use keys from inside a wellness area: never counted (only the area's "opened" flag, from its screen). */
    private val AREA_KEY_PREFIXES = listOf("cycle", "period", "fertil", "preg", "baby", "np_", "new_parent", "postpartum", "freedom",
        "women", "men_care", "wellness", "health", "body", "mood", "sleep", "headache", "migraine", "symptom", "temp", "bp_", "epds", "skin", "med")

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
            ScreenKeys.isHealthBase(base) -> "wellness_opened"   // before journal/trends: nothing inside an area by name
            base.contains("journal") -> "journal_opened"
            base == "trends" || base == "weekly_report" -> "trends_opened"
            base == "bible" || base == "bible_reader" -> "bible_read"
            base == "devotional" || base == "devotionals" || base == "journeys" -> "devotional_opened"
            base == "testimonies" || base == "testimony_wall" || base == "prayer_wall" -> "prayer_wall_opened"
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
            k in AREA_FLAGS -> null                                    // only from opening the area's screen
            AREA_KEY_PREFIXES.any { k.startsWith(it) } -> null         // nothing inside a wellness area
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

    /**
     * Pure (tested): the install's first local day as yyyy-MM-dd, from the time the phone says the app was first
     * installed ([firstInstallMs], ms since 1970) in the phone's own [zone]. Falls back to [today] only when that time
     * is missing, not a real time, or later than today (a wrong clock at install).
     */
    fun firstDayFrom(firstInstallMs: Long?, zone: java.time.ZoneId, today: java.time.LocalDate): String {
        if (firstInstallMs == null || firstInstallMs <= 0L) return today.toString()
        val day = runCatching { java.time.Instant.ofEpochMilli(firstInstallMs).atZone(zone).toLocalDate() }.getOrNull() ?: return today.toString()
        return (if (day.isAfter(today)) today else day).toString()
    }

    private val sending = java.util.concurrent.atomic.AtomicBoolean()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var app: Context? = null
    private val problems = ArrayList<String>()

    /** Never in Teen Mode or a child's space: nothing is even counted there. */
    private val quiet: Boolean get() = KidsMode.active || TeenMode.isTeen || TeenMode.band.value == null

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

    private val lock = Any()
    /** The feature on screen now (null: none, or a Kids Profile screen). In memory only. */
    @Volatile private var currentFeature: String? = null
    @Volatile private var lockedThisOpen = false
    @Volatile private var navAt = 0L

    fun init(ctx: Context) {
        val c = ctx.applicationContext
        app = c
        LinkedUsage.init(c)
        // The old per-launch analytics file is dropped (nothing from it is ever sent).
        runCatching { c.deleteSharedPreferences("feature_use") }
        // The install's first local day: kept only to bucket "age" on the batches (never sent as a date).
        // On a phone that already had the app (an update to the build that first keeps this), it is the day the app was
        // installed, as the phone itself records it, so an update never looks like a first-day install. Read from this
        // app's own package record; nothing new is sent.
        runCatching {
            val p = prefs(c)
            if (!p.contains(K_FIRST)) {
                val installedAt = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).firstInstallTime }.getOrNull()
                p.edit().putString(K_FIRST, firstDayFrom(installedAt, java.time.ZoneId.systemDefault(), java.time.LocalDate.now())).apply()
            }
        }
        // A request to holysteps.org that failed (a network error or a 5xx), by route.
        Net.onFailure = { url -> fail(url) }
        // An uncaught exception leaves a "crashed on this day" marker (no stack, no message), then the old handler runs.
        val old = Thread.getDefaultUncaughtExceptionHandler()
        if (old !is CrashMarker) Thread.setDefaultUncaughtExceptionHandler(CrashMarker(old))
    }

    private class CrashMarker(val old: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            runCatching { crashed() }
            old?.uncaughtException(t, e)
        }
    }

    /** Kept for the remote-config loader: the console's switch no longer matters (the person's switch does). */
    fun setFlag(ctx: Context, on: Boolean) = Unit
    fun flagOn(): Boolean = app?.let { isOn(it) } ?: false

    fun isOn(ctx: Context): Boolean = prefs(ctx).getBoolean(K_ON, true)

    fun setOn(ctx: Context, on: Boolean) {
        synchronized(lock) {
            prefs(ctx).edit().putBoolean(K_ON, on).putBoolean(K_NOTICE, true).apply()
            if (!on) clearPending(ctx)
        }
        if (!on && AccountActivityCounts.answered(ctx)) AccountActivityCounts.choose(ctx,false)
        if (!on) LinkedUsage.forget(ctx) else LinkedUsage.recompute()   // counts off: the linked ID is deleted on the server and here
    }

    fun clearPending(ctx: Context) = synchronized(lock) {
        val p = prefs(ctx)
        val e = p.edit().remove(K_SRC).remove(K_CK)
        for (k in p.all.keys) if (k.startsWith("d:") || k.startsWith("v:")) e.remove(k)
        e.apply()
        currentFeature = null
        lockedThisOpen = false
    }

    /** The usage notice: true until it has been shown (never in Teen Mode or a Kids Profile). */
    fun noticeDue(ctx: Context): Boolean = !quiet && !prefs(ctx).getBoolean(K_NOTICE, false)
    fun noticeShown(ctx: Context) { prefs(ctx).edit().putBoolean(K_NOTICE, true).apply(); step("notice_ok"); LinkedUsage.recompute() }   // (no step when counts were turned off first)

    fun recentProblems(): List<String> = synchronized(problems) { problems.toList() }

    fun problem(kind: String, detail: String = "") {
        synchronized(problems) { problems += if (detail.isBlank()) kind else "$kind: ${detail.take(80)}"; while (problems.size > 20) problems.removeAt(0) }
        handledError()   // a handled failure on the screen the person is on (the code and detail stay here, never sent)
    }

    fun open(route: String?, args: Bundle?) {
        val r = route ?: return
        counterForRoute(r)?.let { count(it) }
        LinkedUsage.screen(r)
        screenOpen(UsageEvents.featureForRoute(r))
    }

    fun use(key: String) { counterForUse(key)?.let { count(it) } }

    private fun today(): String = java.time.LocalDate.now().toString()

    /** Days since this install's first local day (for the linked usage tenure bucket; never sent as a date). */
    fun daysSinceSetup(ctx: Context): Double {
        val first = runCatching { java.time.LocalDate.parse(prefs(ctx).getString(K_FIRST, null)) }.getOrNull() ?: return 0.0
        return java.time.temporal.ChronoUnit.DAYS.between(first, java.time.LocalDate.now()).toDouble().coerceAtLeast(0.0)
    }

    /** Adds one to [name] for today. */
    fun count(name: String) {
        val c = app ?: return
        if (!quiet && name=="today_open") AccountActivityCounts.report(c,name)
        if (quiet || name !in ALLOWED || !isOn(c)) return
        synchronized(lock) {
            if (allowedCtx() == null) return
            val day = today()
            val p = prefs(c)
            val o = runCatching { JSONObject(p.getString("d:$day", "{}")) }.getOrDefault(JSONObject())
            if (!o.has(name) && o.length() >= MAX_NAMES) return
            if (name in AREA_FLAGS && o.has(name)) return                     // a 0/1 flag per area per day
            o.put(name, if (name in AREA_FLAGS) 1 else (o.optInt(name) + 1).coerceAtMost(CAP))
            p.edit().putString("d:$day", o.toString()).apply()
        }
        LinkedUsage.record(name)
        UsageEvents.useFeatureForCounter(name)?.let { event("use", it) }
        if (name == "backup_made") step("first_backup")
        if (name == "reminder_set") step("first_reminder")
    }

    // ── v2 events (UsageEvents.kt). Every entry point checks Teen Mode / Kids Profile / the off switch first. ─────

    private fun allowedCtx(): Context? { val c = app ?: return null; return if (quiet || !isOn(c)) null else c }

    /** Adds to today's "v:" store: [key] +1 (or =1 for a flag). Called under [lock]. */
    private fun bumpV(c: Context, key: String, flag: Boolean) {
        if (allowedCtx() == null) return
        val p = prefs(c); val k = "v:${today()}"
        val o = runCatching { JSONObject(p.getString(k, "{}")) }.getOrDefault(JSONObject())
        if (!o.has(key) && o.length() >= UsageEvents.MAX_EV + UsageEvents.MAX_HR + 1) return
        o.put(key, if (flag) 1 else (o.optInt(key) + 1).coerceAtMost(UsageEvents.MAX_VALUE))
        p.edit().putString(k, o.toString()).apply()
    }

    /** One feature event for today ("e:<kind>.<id>"). Only fixed names from the lists; wellness areas never get "use". */
    fun event(kind: String, id: String) {
        if (!quiet && kind=="open" && UsageEvents.allowedEvent(kind,id)) app?.let { AccountActivityCounts.report(it,id) }
        val c = allowedCtx() ?: return
        if (!UsageEvents.allowedEvent(kind, id)) return
        synchronized(lock) { bumpV(c, "e:$kind.$id", UsageEvents.isFlag(kind, id)) }
        LinkedUsage.featureEvent(kind, id, currentFeature)

    }

    private fun readSet(c: Context, key: String): MutableSet<String> = prefs(c).getString(key, "").orEmpty().split(',').filter { it.isNotBlank() }.toMutableSet()

    /** A once-per-install milestone (a sealed set of done steps; sent once, on the day it happens). */
    fun step(id: String) {
        val c = allowedCtx() ?: return
        if (id !in UsageEvents.STEPS) return
        synchronized(lock) {
            val done = readSet(c, K_STEPS)
            if (!done.add(id)) return
            prefs(c).edit().putString(K_STEPS, done.joinToString(",")).apply()
        }
        event("step", id)
    }

    /** A feature's screen was opened: its open, its hour (not for wellness areas), first use and the first-feature steps. */
    private fun screenOpen(feature: String?, overlay: Boolean = false) {
        val prev = currentFeature
        if (!overlay) {
            currentFeature = null
            lockedThisOpen = false
        }
        val c = allowedCtx() ?: return
        if (!overlay) currentFeature = feature
        if (feature == null) return
        event("open", feature)
        if (feature == "plans") {
            count("plan_page")
            plansOpened(prev)
        }
        if (feature !in UsageEvents.HEALTH) hour(c, feature)
        var firstTime = false; var real = 0
        synchronized(lock) {
            val seen = readSet(c, K_SEEN)
            if (seen.add(feature)) { prefs(c).edit().putString(K_SEEN, seen.joinToString(",")).apply(); firstTime = true }
            real = seen.count { it !in UsageEvents.FRAME }
        }
        if (firstTime) {
            event("first", feature)
            if (feature !in UsageEvents.FRAME && real >= 1) step("first_feature")
            if (feature !in UsageEvents.FRAME && real >= 3) step("three_features")
        }
    }

    private fun hour(c: Context, id: String) {
        val hh = "%02d".format(java.time.LocalTime.now().hour)
        synchronized(lock) { bumpV(c, "h:$id.$hh", false) }
    }

    /** A navigation just started (the slow-screen clock). */
    fun navStarted() { navAt = android.os.SystemClock.elapsedRealtime() }

    /** The screen drew its first content: slower than 1.5 s after the navigation counts as a slow screen. */
    fun contentShown() {
        val f = currentFeature ?: return
        val t = navAt.takeIf { it > 0 } ?: return
        navAt = 0
        if (android.os.SystemClock.elapsedRealtime() - t > UsageEvents.SLOW_MS) event("slow", f)
    }

    /** A plan lock was shown on the current screen (once per screen open). */
    fun lock() {
        val f = currentFeature ?: return
        if (lockedThisOpen || f == "plans" || allowedCtx() == null) return
        lockedThisOpen = true
        count("paywall_viewed")
        event("lock", f)
        LinkedUsage.record("paywall_hit", mapOf("feature" to f))
    }

    /** The plans sheet was shown over the current screen; [afterLock]: because a locked thing was tapped (not a plain "see plans"). */
    fun paywallShown(afterLock: Boolean) {
        if (allowedCtx() == null) return
        if (afterLock && currentFeature != null && currentFeature != "plans") lock()
        else count("paywall_viewed")
        screenOpen("plans", overlay = true)
    }

    /** A handled error shown on [feature]'s screen (the current screen by default). Never a message. */
    fun handledError(feature: String? = null) {
        val f = feature ?: currentFeature ?: return
        event("err", f)
    }

    /** The Plans screen opened, from the feature shown before it ("profile" from Settings/Profile or when unknown). */
    fun plansOpened(from: String? = currentFeature) {
        val c = allowedCtx() ?: return
        val f = from?.takeIf { it != "plans" && it in UsageEvents.FEATURE_SET } ?: "profile"
        event("plans", f)
        synchronized(lock) {
            if (allowedCtx() != null) prefs(c).edit().putString(K_SRC, "$f|${System.currentTimeMillis()}").apply()
        }
        step("first_plans_view")
    }

    private fun readAt(c: Context, key: String): List<String>? = prefs(c).getString(key, null)?.split('|')?.takeIf { it.size >= 2 }

    /** A Play or browser checkout started for [productId]: attributed to the feature that opened Plans (within 2 days). */
    fun checkoutStarted(productId: String, website: Boolean = false) {
        val c = allowedCtx() ?: return
        val now = System.currentTimeMillis()
        val src = readAt(c, K_SRC)?.let { s -> s[0].takeIf { now - (s[1].toLongOrNull() ?: 0L) in 0L until UsageEvents.ATTRIBUTION_MS && it in UsageEvents.FEATURE_SET } } ?: "profile"
        val g = UsageEvents.planGroupOf(productId)
        event("checkout", src); event("ckplan", g)
        synchronized(lock) {
            if (allowedCtx() == null) return
            // Browser handoffs have no verified purchase callback here. Only Play
            // checkouts can be claimed by a Play purchase.
            if (!website) prefs(c).edit().putString(K_CK, "$src|$now|$g").apply()
        }
        step("first_checkout")
    }

    /** A purchase completed (not a restore): credited like the checkout that started it, if that was within 2 days. */
    fun planBought(productId: String) {
        // Claim once, even if Play delivers the same purchase on two callbacks.
        val ck = synchronized(lock) {
            val c = allowedCtx() ?: return
            val pending = readAt(c, K_CK)?.takeIf { it.size >= 3 } ?: return
            val age = System.currentTimeMillis() - (pending[1].toLongOrNull() ?: return)
            if (age !in 0L..UsageEvents.ATTRIBUTION_MS || pending[0] !in UsageEvents.FEATURE_SET ||
                productId.isBlank() ||
                pending[2] != UsageEvents.planGroupOf(productId)) return
            prefs(c).edit().remove(K_CK).apply()
            pending
        }
        count("purchase_made")
        event("buy", ck[0]); event("buyplan", ck[2])
        LinkedUsage.record("upgrade", mapOf("plan" to ck[2], "src" to ck[0]))
        step("first_paid")
    }

    /** A request to holysteps.org failed (network error or 5xx): counted by route only, never the address. */
    fun fail(url: String) {
        val r = UsageEvents.routeOf(url) ?: return
        event("fail", r)
    }

    /** The app crashed today: a 0/1 marker (no stack, no message, no time). Written at once, since the process is ending. */
    private fun crashed() {
        val c = allowedCtx() ?: return
        synchronized(lock) {
            if (allowedCtx() == null) return
            val p = prefs(c); val k = "v:${today()}"
            val o = runCatching { JSONObject(p.getString(k, "{}")) }.getOrDefault(JSONObject())
            o.put("x:crash", 1)
            p.edit().putString(k, o.toString()).commit()
        }
    }

    // Each New York day gets an independent random receipt. No account, advertising or hardware identifier.
    private val checkingPresence = java.util.concurrent.atomic.AtomicBoolean()
    fun checkPresence() {
        val c = allowedCtx() ?: return
        if (com.holysteps.app.BuildConfig.DEBUG || !checkingPresence.compareAndSet(false, true)) return
        scope.launch {
            try { runCatching {
                val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("America/New_York")
                }.format(java.util.Date())
                val p = c.sealedPrefs("hs_daily_presence")
                if (p.getString("sent", null) == day) return@runCatching
                val code = if (p.getString("day", null) == day) p.getString("code", null) else null
                val receipt = code ?: ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
                if (code == null && !p.edit().putString("day",day).putString("code",receipt).commit()) return@runCatching
                val pass = runCatching { com.holysteps.app.data.relay.IntegrityPass.get(c) }.getOrNull()
                if (allowedCtx() == null) return@runCatching
                val body = org.json.JSONObject().put("app","android").put("day",day).put("receipt",receipt)
                    .put("build",com.holysteps.app.BuildConfig.VERSION_CODE.toString())
                    .put("first",!p.contains("sent")).put("warning",AppIntegrity.tampered)
                val r = Net.post("v2/integrity/presence",body.toString(),if(pass==null) emptyMap() else mapOf("X-HS-Integrity" to pass))
                if (r.code == 200) p.edit().putString("sent",day).apply()
            } } finally { checkingPresence.set(false) }
        }
    }

    fun appForeground() {
        app?.let { AccountActivityCounts.opened(it) }
        checkPresence()
        count("app_opened")
        val c = app ?: return
        LinkedUsage.flushIfDue()
        if (allowedCtx() != null) { hour(c, "app"); step("first_open") }
        if (sending.compareAndSet(false, true)) scope.launch {
            try { runCatching { sendDue(c) } } finally { sending.set(false) }
        }
    }

    fun appBackground() { AccountActivityCounts.background(); LinkedUsage.flushIfDue(force = true) }

    /** Pure: the batch for one finished day (tested: no identifier of any kind). [v2]: the stored "e:" / "h:" / "x:" values. */
    fun batch(day: String, ver: String, os: String, cc: String, paid: Boolean, counts: Map<String, Int>,
              v2: Map<String, Int> = emptyMap(), seg: UsageEvents.Seg? = null): JSONObject {
        val c = JSONObject()
        for ((k, v) in counts) if (k in ALLOWED) c.put(k, if (k in AREA_FLAGS) v.coerceIn(0, 1) else v.coerceIn(0, CAP))
        val b = JSONObject().put("day", day).put("app", "android").put("ver", ver).put("os", os).put("cc", cc).put("plan", if (paid) "paid" else "free").put("counts", c)
        return if (v2.isEmpty() && seg == null) b else UsageEvents.addV2(b, v2, seg)
    }

    /**
     * Pure: the country (METRICS-API `cc`): the Play billing country, else the device's locale region, else "ZZ". Never
     * the SIM, the network or the connection. Tested.
     */
    fun country(playCountry: String?, localeRegion: String?): String {
        val ok = Regex("^[A-Z]{2}$")
        return listOfNotNull(playCountry, localeRegion).map { it.trim().uppercase(java.util.Locale.US) }.firstOrNull { ok.matches(it) } ?: "ZZ"
    }

    /** Pure: the app version in the server's format (digits.digits[.digits]), or null. */
    fun version(name: String): String? = Regex("^(\\d{1,3}\\.\\d{1,3}(?:\\.\\d{1,4})?)").find(name)?.groupValues?.get(1)

    /**
     * Sends each finished day (not today), at most once a day, after a random wait of 0-6 hours past midnight that is
     * picked per day. Days older than 7 days are dropped unsent. A day is deleted only after the server accepted it (204)
     * or refused it for good (400); a 403 (integrity or update needed), 429, a 5xx or a network error keeps it for a later
     * open (analytics-events.md section 0). Sent with the integrity pass (X-HS-Integrity) or else a proof-of-work stamp.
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
        if (System.currentTimeMillis() < p.getLong("retryAt", 0L)) return
        val ver = version(com.holysteps.app.BuildConfig.VERSION_NAME) ?: return
        val os = android.os.Build.VERSION.RELEASE.substringBefore('.').filter { it.isDigit() }.take(2).ifBlank { "0" }
        val cc = country(com.holysteps.app.billing.PurchaseRegion.playCountry, java.util.Locale.getDefault().country)
        val active = LocalAccount.read(ctx).toDoc().planEnds().active(PlanClock.now())
        val paid = active.isNotEmpty()
        val pid = UsageEvents.pidOf(active.map { it.key }.toSet())
        val mode = runCatching { ContentMode.fromName(ctx.applicationContext.holyDataStore.data.first()[PrefKeys.CONTENT_MODE]) }.getOrDefault(ContentMode.FAITH)
        val lang = UsageEvents.langOf(java.util.Locale.getDefault().language)
        val firstDay = p.getString(K_FIRST, null) ?: today.toString()
        // Days: every "d:" (v1 counters) and "v:" (v2 events) key, each day once.
        for (k in p.all.keys.filter { it.startsWith("wait:") }) {
            val d = runCatching { java.time.LocalDate.parse(k.substringAfter(':')) }.getOrNull()
            if (d == null || d.isBefore(today)) p.edit().remove(k).apply()
        }
        val days = p.all.keys.filter { it.startsWith("d:") || it.startsWith("v:") }.map { it.substringAfter(':') }.toSortedSet()
        var pass: String? = null; var passAsked = false
        for (day in days) {
            fun drop() { p.edit().remove("d:$day").remove("v:$day").apply() }
            val d = runCatching { java.time.LocalDate.parse(day) }.getOrNull() ?: run { drop(); null } ?: continue
            if (!d.isBefore(today)) continue
            if (d.isBefore(today.minusDays(KEEP_DAYS.toLong()))) { drop(); continue }
            val o = runCatching { JSONObject(p.getString("d:$day", "{}")) }.getOrDefault(JSONObject())
            val counts = o.keys().asSequence().associateWith { o.optInt(it) }.filterKeys { it in ALLOWED }
            val vo = runCatching { JSONObject(p.getString("v:$day", "{}")) }.getOrDefault(JSONObject())
            val v2 = vo.keys().asSequence().associateWith { vo.optInt(it) }
            val body = batch(day, ver, os, cc, paid, counts, v2, UsageEvents.Seg(pid, mode.name.lowercase(), lang, UsageEvents.ageBucket(day, firstDay))).toString()
            // Nothing a v2 batch could keep (no counters, and no event the server accepts): nothing to send.
            val b = JSONObject(body)
            if (counts.isEmpty() && !b.has("ev") && !b.has("hr") && !b.has("crash")) { drop(); continue }
            if (!passAsked) { passAsked = true; pass = runCatching { com.holysteps.app.data.relay.IntegrityPass.get(ctx) }.getOrNull() }
            val v = UsageEvents.deliver(pass) { h ->
                check(allowedCtx() != null && (p.contains("d:$day") || p.contains("v:$day")))
                Net.post("metrics/daily", body, h)
            }
            when (v) {
                UsageEvents.Verdict.Delete -> drop()                    // 204 or 400: done with this day
                UsageEvents.Verdict.KeepStop -> { p.edit().putLong("retryAt", System.currentTimeMillis() + RETRY_MS).apply(); return }
                else -> { p.edit().putLong("retryAt", System.currentTimeMillis() + RETRY_MS).apply(); return }   // 429, 5xx, network: keep, later open
            }
        }
        p.edit().putString("sentOn", today.toString()).apply()
    }

    private const val RETRY_MS = 20 * 60_000L
}
