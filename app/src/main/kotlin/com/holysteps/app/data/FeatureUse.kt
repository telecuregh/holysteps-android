package com.holysteps.app.data

import android.content.Context
import android.os.Bundle
import com.google.firebase.auth.FirebaseAuth
import com.holysteps.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Which parts of HolySteps get opened, and the problems the app runs into, so the team can see what to fix.
 *
 * Nothing at all unless the console's "Usage analytics & monitoring" switch is on (app-config flag "usage_analytics").
 * Then, as the privacy policy says:
 *  - Everyone: counts and problem codes are sent with no sign-in and no device id, so they can't be tied to anyone; and
 *    while the app is open, which screen is showing, with a random code made at each launch (the console's live view).
 *  - Since 1.4.392 nothing is ever sent with a sign-in: the old "Share how I use HolySteps" timeline is gone, and a
 *    phone that had it on asks the server once to delete what was kept under the account.
 * Never anything a person writes, logs or prays: only screen names, times, counts and problem codes.
 */
object FeatureUse {
    const val FLAG = "usage_analytics"
    private const val PREFS = "feature_use"
    private const val URL_USAGE = "https://$UPDATE_HOST/holysteps/api/usage"
    private const val URL_FORGET = "https://$UPDATE_HOST/holysteps/api/usage/forget"
    private const val URL_LIVE = "https://$UPDATE_HOST/holysteps/api/usage/live"
    private const val SEND_GAP_MS = 30 * 60_000L
    /** People who share: their timeline goes up about once a minute while the app is open. */
    private const val SHARE_GAP_MS = 60_000L
    private const val HEARTBEAT_MS = 110_000L
    private const val MAX_EVENTS = 300
    private const val MAX_KEYS = 80
    private const val MAX_PROBLEMS = 20

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    @Volatile private var app: Context? = null
    @Volatile private var flagOn = false
    /** Nothing is counted or sent while a child's space is open (KidsMode) or in Teen Mode (teen-13plus.md §5.2: for
     *  teens only anonymous crash reports, no usage events or live view). */
    private val quiet: Boolean get() = KidsMode.active || TeenMode.isTeen
    private val counts = LinkedHashMap<String, Int>()
    private val problems = ArrayList<Pair<String, String>>()
    /** People who share: (screen, time) not yet sent. */
    private val events = ArrayList<Pair<String, Long>>()
    /** A new random code each time the app starts: the live view counts people with it, never names them. */
    private val session = java.util.UUID.randomUUID().toString()
    @Volatile private var current = ""
    @Volatile private var lastPingAt = 0L
    @Volatile private var lastPingKey = ""
    private var heartbeat: kotlinx.coroutines.Job? = null
    private val sending = AtomicBoolean(false)

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val c = ctx.applicationContext
        app = c
        val p = prefs(c)
        flagOn = p.getBoolean("flag", false)
        synchronized(lock) {
            runCatching { JSONObject(p.getString("counts", null) ?: "{}").let { o -> o.keys().forEach { k -> counts[k] = o.optInt(k) } } }
            runCatching {
                val a = JSONArray(p.getString("problems", null) ?: "[]")
                for (i in 0 until a.length()) a.optJSONObject(i)?.let { problems += it.optString("k") to it.optString("d") }
            }
            runCatching {
                val a = JSONArray(p.getString("events", null) ?: "[]")
                for (i in 0 until a.length()) a.optJSONObject(i)?.let { events += it.optString("k") to it.optLong("t") }
            }
        }
        // Subpoena-free (1.4.392): the account-linked timeline is gone. Someone who had it on: delete it once.
        if (p.getBoolean("share", false)) {
            p.edit().putBoolean("share", false).apply()
            synchronized(lock) { events.clear() }
            forget(c)
        } else if (p.getBoolean("forgetPending", false)) forget(c)
    }

    /** The console's switch, read from app-config. Off: nothing is kept or sent, and anything waiting is dropped. */
    fun setFlag(ctx: Context, on: Boolean) {
        flagOn = on
        prefs(ctx).edit().putBoolean("flag", on).apply()
        if (!on) {
            synchronized(lock) { counts.clear(); problems.clear(); events.clear() }
            save(ctx)
        }
    }

    fun flagOn(): Boolean = flagOn

    /** Problem codes noted since the last send (for "Share with support"); names content, never what the person wrote. */
    fun recentProblems(): List<String> = synchronized(lock) { problems.map { (k, d) -> if (d.isBlank()) k else "$k: $d" } }

    /** true = share with my account (Profile → Your data), false or null = anonymous only. */
    fun shareChoice(ctx: Context): Boolean? = if (prefs(ctx).contains("share")) false else null

    fun setShare(ctx: Context, on: Boolean) {
        val was = shareChoice(ctx)
        prefs(ctx).edit().putBoolean("share", on).apply()
        if (!on) { synchronized(lock) { events.clear() }; save(ctx) }
        if (!on && was == true) forget(ctx)
    }

    /**
     * A screen was opened (a NavHost route); arguments are dropped. Health screens (cycle, pregnancy, mental health,
     * Freedom, health readings...) are only ever counted as "health", never by name (the monitoring contract, ScreenKeys).
     */
    fun open(route: String?, args: Bundle?) {
        val r = route?.takeIf { it.isNotBlank() } ?: return
        // A child's space is never counted (KidsMode): the route itself is dropped, before the flag is even set.
        if (r.startsWith("kids_mode")) return
        if (ScreenKeys.isHealthBase(ScreenKeys.base(r))) { use(ScreenKeys.HEALTH); return }
        use(r.substringBefore('?').substringBefore('/'))
    }

    /** One use of a feature that isn't a screen of its own (listening to a sermon, a hymn, a Bible chapter). */
    fun use(key: String) {
        val c = app ?: return
        if (!flagOn || quiet) return
        val k = key.lowercase().replace(Regex("[^a-z0-9_]"), "_").take(40).ifBlank { return }
        val now = System.currentTimeMillis()
        val sharing = shareChoice(c) == true
        synchronized(lock) {
            if (counts.size < MAX_KEYS || k in counts) counts[k] = (counts[k] ?: 0) + 1
            if (sharing) note(k, now)
        }
        save(c)
        if (!k.startsWith("listen_")) { current = k; ping(false) }
        if (sharing) maybeFlush()
    }

    /** One timeline entry (people who share); the same thing twice within two seconds is one. Call with [lock] held. */
    private fun note(k: String, t: Long) {
        val last = events.lastOrNull()
        if (last != null && last.first == k && t - last.second < 2_000) return
        events += k to t
        while (events.size > MAX_EVENTS) events.removeAt(0)
    }

    /** The app came to the front: "opened the app" on the timeline, and the live view hears from it every ~2 minutes. */
    fun appForeground() {
        val c = app ?: return
        if (!flagOn || quiet) return
        if (shareChoice(c) == true) { synchronized(lock) { note("app_open", System.currentTimeMillis()) }; save(c) }
        heartbeat?.cancel()
        heartbeat = scope.launch {
            while (true) {
                ping(true)
                maybeFlush()
                kotlinx.coroutines.delay(HEARTBEAT_MS)
            }
        }
    }

    /** The app went to the background: "closed the app", leave the live view, and send what's waiting. */
    fun appBackground() {
        val c = app ?: return
        heartbeat?.cancel(); heartbeat = null
        if (!flagOn) return
        if (shareChoice(c) == true) { synchronized(lock) { note("app_close", System.currentTimeMillis()) }; save(c) }
        scope.launch { post(URL_LIVE, JSONObject().put("s", session).put("leave", true), null) }
        lastPingAt = 0L; lastPingKey = ""
        flush()
    }

    /** Tells the live view which screen is open: when it changes (at most every 15 s) and every ~2 minutes. */
    private fun ping(heartbeatTick: Boolean) {
        val k = current.ifBlank { "home" }
        val now = System.currentTimeMillis()
        val due = if (heartbeatTick) now - lastPingAt >= HEARTBEAT_MS - 5_000 else (k != lastPingKey && now - lastPingAt >= 15_000)
        if (!flagOn || !due || quiet) return
        lastPingAt = now; lastPingKey = k
        scope.launch { post(URL_LIVE, JSONObject().put("s", session).put("k", k).put("p", "android"), null) }
    }

    /** People who share: their timeline goes up about once a minute while they use the app. */
    private fun maybeFlush() {
        val c = app ?: return
        if (!flagOn || shareChoice(c) != true) return
        val pending = synchronized(lock) { events.isNotEmpty() }
        if (pending && System.currentTimeMillis() - prefs(c).getLong("sentAt", 0L) >= SHARE_GAP_MS) flush()
    }

    /** POST [body] as JSON; returns (status, response text). */
    private fun post(url: String, body: JSONObject, token: String?): Pair<Int, String> = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"; conn.connectTimeout = 8000; conn.readTimeout = 8000; conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            code to (runCatching { conn.inputStream.bufferedReader().use { it.readText() } }.getOrNull() ?: "")
        } finally { conn.disconnect() }
    }.getOrDefault(0 to "")

    /**
     * Something went wrong that the person can't fix themselves: narration that isn't recorded, audio that won't play.
     * [kind] is a code (voice_missing, pack_failed, audio_failed, sermon_audio); [detail] names the content, never
     * anything the person wrote.
     */
    fun problem(kind: String, detail: String = "") {
        val c = app ?: return
        if (!flagOn || quiet) return
        synchronized(lock) {
            if (problems.size >= MAX_PROBLEMS) return
            val item = kind to detail.take(160)
            if (problems.count { it == item } >= 2) return
            problems += item
        }
        save(c)
    }

    /** Sends what's waiting: at most every 30 minutes, sooner when a problem is waiting. Called as the app goes to the background. */
    fun flush() {
        val c = app ?: return
        if (!flagOn || quiet) return
        val p = prefs(c)
        val now = System.currentTimeMillis()
        val sharing = shareChoice(c) == true
        val (sentCounts, sentProblems) = synchronized(lock) { HashMap(counts) to ArrayList(problems) }
        val sentEvents = if (sharing) synchronized(lock) { ArrayList(events) } else arrayListOf()
        if (sentCounts.isEmpty() && sentProblems.isEmpty() && sentEvents.isEmpty()) return
        val gap = if (sharing) SHARE_GAP_MS / 2 else SEND_GAP_MS
        if (sentProblems.isEmpty() && now - p.getLong("sentAt", 0L) < gap) return
        if (!sending.compareAndSet(false, true)) return
        scope.launch {
            try {
                // Never with a sign-in: counts and problem codes only, tied to no one.
                val token: String? = null
                val body = JSONObject()
                    .put("features", JSONObject().also { o -> sentCounts.forEach { (k, n) -> o.put(k, n) } })
                    .put("problems", JSONArray().also { a -> sentProblems.forEach { (k, d) -> a.put(JSONObject().put("kind", k).put("detail", d)) } })
                    .put("events", JSONArray().also { a -> if (token != null) sentEvents.forEach { (k, t) -> a.put(JSONObject().put("k", k).put("t", t)) } })
                    .put("share", token != null)
                    .put("platform", "android")
                    .put("version", BuildConfig.VERSION_NAME)
                val (code, text) = post(URL_USAGE, body, token)
                if (code !in 200..299) return@launch
                if (runCatching { JSONObject(text).optBoolean("off") }.getOrDefault(false)) { setFlag(c, false); return@launch }
                synchronized(lock) {
                    for ((k, n) in sentCounts) { val left = (counts[k] ?: 0) - n; if (left > 0) counts[k] = left else counts.remove(k) }
                    repeat(sentProblems.size) { if (problems.isNotEmpty()) problems.removeAt(0) }
                    // Sent entries are the oldest ones (new ones are only ever added at the end).
                    if (token != null) repeat(sentEvents.size) { if (events.isNotEmpty()) events.removeAt(0) }
                }
                p.edit().putLong("sentAt", now).apply()
                save(c)
            } catch (_: Exception) {
            } finally { sending.set(false) }
        }
    }

    /** Stopped sharing: asks the server to delete what was kept under this account (tried again next launch if offline). */
    private fun forget(ctx: Context) {
        val p = prefs(ctx)
        p.edit().putBoolean("forgetPending", true).apply()
        scope.launch {
            runCatching {
                val token = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token
                if (token == null) { p.edit().remove("forgetPending").apply(); return@runCatching }   // no account: nothing was kept
                val conn = URL(URL_FORGET).openConnection() as HttpURLConnection
                val code = try {
                    conn.requestMethod = "POST"; conn.connectTimeout = 8000; conn.readTimeout = 8000; conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("Authorization", "Bearer $token")
                    conn.outputStream.use { it.write("{}".toByteArray()) }
                    conn.responseCode
                } finally { conn.disconnect() }
                if (code in 200..299) p.edit().remove("forgetPending").apply()
            }
        }
    }

    private fun save(ctx: Context) {
        val (o, a, e) = synchronized(lock) {
            Triple(
                JSONObject().also { j -> counts.forEach { (k, n) -> j.put(k, n) } },
                JSONArray().also { j -> problems.forEach { (k, d) -> j.put(JSONObject().put("k", k).put("d", d)) } },
                JSONArray().also { j -> events.forEach { (k, t) -> j.put(JSONObject().put("k", k).put("t", t)) } })
        }
        prefs(ctx).edit().putString("counts", o.toString()).putString("problems", a.toString()).putString("events", e.toString()).apply()
    }
}
