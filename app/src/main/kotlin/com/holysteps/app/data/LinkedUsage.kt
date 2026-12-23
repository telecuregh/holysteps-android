package com.holysteps.app.data

import android.content.Context
import com.holysteps.app.data.net.Net
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

/**
 * Linked usage details ("Screens and features I use"), the phone side of linked-analytics.md. OFF unless the server says so
 * (`GET v2/config` `linked_analytics: true`, the owner's console switch); while it is off nothing is queued, no ID exists and
 * the notice never shows. Sends only for an adult with "Share anonymous usage counts" on, after the person taps OK on the
 * one-time notice; never in Teen Mode or a Kids Profile, never before the age band is known. The random 32-character ID is
 * made only after OK, kept in the encrypted store, and left out of backups and exports (it lives in its own sealed file).
 * Turning the feature or usage counts off, a teen age band, or "Delete my account" asks the server to delete it, then forgets it.
 * The rules (what an event may hold, which areas are never named) are in [LinkedRules]; what is sent never includes anything
 * the person wrote or logged, and wellness areas are only ever "health_area".
 */
object LinkedUsage {
    private const val PREFS = "linked_usage"
    private const val K_ID = "id"; private const val K_OK = "ok"; private const val K_OFF = "off"; private const val K_Q = "q"
    private const val K_NAME = "name"
    private const val K_LAST = "last"; private const val K_SCR = "scr"; private const val K_SCR_AT = "scrAt"
    private const val CHECK_MS = 6 * 3600_000L
    private const val FLUSH_EVERY_MS = 5 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    @Volatile private var app: Context? = null
    @Volatile private var serverOn = false
    @Volatile private var checkedAt = 0L
    @Volatile private var keepDays = 90
    @Volatile private var lastFlushAt = 0L
    @Volatile private var waitUntil = 0L

    private val _noticeDue = MutableStateFlow(false)
    /** True while the one-time notice should be on screen. */
    val noticeDue: StateFlow<Boolean> = _noticeDue.asStateFlow()
    private val _switchShown = MutableStateFlow(false)
    /** True while the Privacy switch should be shown (the server has the feature on, for an adult). */
    val switchShown: StateFlow<Boolean> = _switchShown.asStateFlow()
    private val _supportId = MutableStateFlow<String?>(null)
    /** The Support ID in groups of four, only while linked details are on. */
    val supportId: StateFlow<String?> = _supportId.asStateFlow()
    private val _name = MutableStateFlow<String?>(null)
    /** The name the person chose for support (kept only on this phone and with the ID on the server), or null. */
    val name: StateFlow<String?> = _name.asStateFlow()
    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on.asStateFlow()

    fun init(ctx: Context) { app = ctx.applicationContext; recompute() }
    private fun prefs(c: Context) = c.applicationContext.sealedPrefs(PREFS)

    private val adult: Boolean get() = TeenMode.band.value == AgeBand.ADULT
    private val kids: Boolean get() = KidsMode.active
    private fun countsOn(c: Context) = FeatureUse.isOn(c)
    private fun countsNoticed(c: Context) = !FeatureUse.noticeDue(c)

    fun keepDays(): Int = keepDays

    private fun ok(c: Context) = prefs(c).getBoolean(K_OK, false) && prefs(c).getString(K_ID, null)?.let { LinkedRules.ID_RE.matches(it) } == true
    private fun off(c: Context) = prefs(c).getBoolean(K_OFF, false)

    private fun isAllowed(c: Context) = LinkedRules.allowed(serverOn, adult, kids, countsOn(c), countsNoticed(c), off(c), ok(c))

    /** Recomputes what the screens show. Call after anything it depends on changes. */
    fun recompute() {
        val c = app ?: return
        val due = LinkedRules.noticeDue(serverOn, adult, kids, countsOn(c), countsNoticed(c), off(c), ok(c))
        _noticeDue.value = due
        _switchShown.value = serverOn && adult && !kids
        val allowed = isAllowed(c)
        _on.value = allowed
        _name.value = if (allowed) prefs(c).getString(K_NAME, null) else null
        _supportId.value = if (allowed) LinkedRules.supportId(prefs(c).getString(K_ID, null)) else null
    }

    // ── The server's switch ──────────────────────────────────────────────────

    /** From the app config answer (AppConfig.refresh). A missing answer keeps it off. */
    fun onConfig(cfg: JSONObject?) {
        serverOn = LinkedRules.serverOn(cfg); keepDays = LinkedRules.keepDays(cfg); checkedAt = System.currentTimeMillis()
        if (!serverOn) dropQueueOnly()
        recompute()
    }

    /** Asks the server again if the last answer is over 6 hours old. A failure counts as off. */
    suspend fun checkServer() {
        if (System.currentTimeMillis() - checkedAt < CHECK_MS && checkedAt != 0L) return
        checkedAt = System.currentTimeMillis()
        val cfg = runCatching { Net.get("v2/config").takeIf { it.code == 200 }?.let { JSONObject(it.body) } }.getOrNull()
        onConfig(cfg)
    }

    // ── The notice ───────────────────────────────────────────────────────────

    /** "OK": this phone gets its random ID (only now). */
    fun accept(ctx: Context) {
        val p = prefs(ctx)
        val existing = p.getString(K_ID, null)?.takeIf { LinkedRules.ID_RE.matches(it) }
        val id = existing ?: LinkedRules.newId(ByteArray(16).also { SecureRandom().nextBytes(it) })
        p.edit().putString(K_ID, id).putBoolean(K_OK, true).putBoolean(K_OFF, false).apply()
        recompute()
    }

    /** "No thanks", or the notice closed: it stays off; the anonymous counts go on as before. */
    fun decline(ctx: Context) { AccountActivityCounts.end(); forgetNow(ctx); prefs(ctx).edit().putBoolean(K_OFF, true).apply(); recompute() }

    /** The Privacy switch turned on again: ask again with the notice (the OK is the consent). */
    fun askAgain(ctx: Context) { prefs(ctx).edit().putBoolean(K_OFF, false).putBoolean(K_OK, false).apply(); recompute() }

    /** The Privacy switch turned off: delete on the server, forget the ID. */
    fun switchOff(ctx: Context) = decline(ctx)

    // ── Recording ────────────────────────────────────────────────────────────

    private fun readQueue(c: Context): MutableList<LinkedRules.Event> {
        val a = runCatching { JSONArray(prefs(c).getString(K_Q, "[]")) }.getOrDefault(JSONArray())
        val out = ArrayList<LinkedRules.Event>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val p = o.optJSONObject("p")?.let { po -> po.keys().asSequence().associateWith { po.optString(it) } }.orEmpty()
            LinkedRules.sanitize(o.optString("n"), o.optLong("t"), p)?.let { out += it }
        }
        return out
    }
    private fun writeQueue(c: Context, q: List<LinkedRules.Event>) {
        val a = JSONArray()
        q.takeLast(LinkedRules.MAX_QUEUE).forEach { e -> a.put(JSONObject().put("n", e.n).put("t", e.t).also { o -> if (e.p.isNotEmpty()) o.put("p", JSONObject(e.p)) }) }
        prefs(c).edit().putString(K_Q, a.toString()).apply()
    }

    /** Queues one event if all the gates hold. Returns true when queued. */
    fun record(n: String, p: Map<String, String> = emptyMap(), now: Long = System.currentTimeMillis()): Boolean {
        val c = app ?: return false
        if (!serverOn || !isAllowed(c)) return false
        val e = LinkedRules.sanitize(n, now, p) ?: return false
        var size = 0
        synchronized(lock) {
            val q = readQueue(c)
            val last = prefs(c).getLong(K_LAST, 0L)
            if (last == 0L || now - last > LinkedRules.SESSION_GAP_MS) q += LinkedRules.Event("session_start", now)
            prefs(c).edit().putLong(K_LAST, now).apply()
            q += e
            writeQueue(c, q); size = q.size
        }
        if (size >= LinkedRules.FLUSH_AT) flushLater()
        return true
    }

    /** Pure: a route pattern as the slug that may be sent. The app's own health-area routes (Cycle, blood pressure, headaches, calm check ...) are never named. */
    fun screenSlug(route: String?): String? {
        val slug = LinkedRules.slugForRoute(route) ?: return null
        return if (ScreenKeys.isHealthBase(slug)) LinkedRules.HEALTH_AREA else slug
    }

    /** A screen was opened (from its route pattern, never its arguments): "screen" with where it came from and how long that was open. */
    fun screen(route: String?, now: Long = System.currentTimeMillis()) {
        val c = app ?: return
        if (!serverOn || !isAllowed(c)) return
        val id = screenSlug(route) ?: return
        val p = prefs(c)
        val prev = p.getString(K_SCR, null); val prevAt = p.getLong(K_SCR_AT, 0L)
        if (prev == id) return
        val props = LinkedHashMap<String, String>(); props["s"] = id
        if (prev != null && now - prevAt < LinkedRules.SESSION_GAP_MS * 4) { props["from"] = prev; props["d"] = LinkedRules.durationBucket(now - prevAt) }
        p.edit().putString(K_SCR, id).putLong(K_SCR_AT, now).apply()
        record("screen", props, now)
    }

    /** One aggregate-analytics feature event (kind and id) as a linked event; the id goes in feature, code (fail, step) or plan (plan groups). */
    fun featureEvent(kind: String, id: String, screenId: String? = null) {
        val key = if (kind == "fail" || kind == "step") "code" else if (kind == "ckplan" || kind == "buyplan") "plan" else "feature"
        val p = LinkedHashMap<String, String>(); p[key] = id
        screenId?.let { if (LinkedRules.isSlug(it)) p["s"] = it }
        record(kind, p)
    }

    // ── Sending ──────────────────────────────────────────────────────────────

    private fun flushLater() { scope.launch { runCatching { flush() } } }

    /** From the app going to the background and a periodic check: sends what is waiting when 40+ events are queued or 5 minutes have passed. */
    fun flushIfDue(force: Boolean = false) {
        val c = app ?: return
        if (!serverOn && !force) return
        if (!force && System.currentTimeMillis() - lastFlushAt < FLUSH_EVERY_MS && readQueue(c).size < LinkedRules.FLUSH_AT) return
        flushLater()
    }

    suspend fun flush() {
        val c = app ?: return
        checkServer()
        if (System.currentTimeMillis() < waitUntil) return
        if (!isAllowed(c)) { if (!serverOn) dropQueueOnly(); return }
        lastFlushAt = System.currentTimeMillis()
        val id = prefs(c).getString(K_ID, null) ?: return
        val ver = FeatureUse.version(com.holysteps.app.BuildConfig.VERSION_NAME) ?: return
        val paid = runCatching { LocalAccount.read(c).toDoc().planEnds().active(PlanClock.now()).isNotEmpty() }.getOrDefault(false)
        val lang = if (java.util.Locale.getDefault().language.lowercase().startsWith("es")) "es" else "en"   // the server accepts en or es only
        val tenure = LinkedRules.tenure(FeatureUse.daysSinceSetup(c))
        for (i in 0 until 3) {
            val q = synchronized(lock) { readQueue(c) }
            if (q.isEmpty()) return
            val now = System.currentTimeMillis()
            val body = LinkedRules.payload(id, ver, if (paid) "paid" else "free", lang, tenure, q, now)
            val sent = q.take(LinkedRules.BATCH).size
            if (body.getJSONArray("events").length() == 0) { synchronized(lock) { writeQueue(c, readQueue(c).drop(sent)) }; continue }
            val r = runCatching { Net.post("v2/la/events", body.toString()) }.getOrNull() ?: return
            when (LinkedRules.verdict(r.code)) {
                LinkedRules.Verdict.KEEP -> return
                LinkedRules.Verdict.DROP_OFF -> { serverOn = false; dropQueueOnly(); recompute(); return }
                LinkedRules.Verdict.DROP_WAIT -> { synchronized(lock) { writeQueue(c, readQueue(c).drop(sent)) }; waitUntil = System.currentTimeMillis() + 15 * 60_000L; return }
                LinkedRules.Verdict.DROP_SENT -> synchronized(lock) { writeQueue(c, readQueue(c).drop(sent)) }
            }
        }
    }

    // ── Forgetting ───────────────────────────────────────────────────────────

    private fun dropQueueOnly() { val c = app ?: return; prefs(c).edit().remove(K_Q).apply() }

    /** Asks the server to delete [id] (best effort, 4 seconds). */
    suspend fun deleteRemote(id: String): Boolean {
        if (!LinkedRules.ID_RE.matches(id)) return false
        return withTimeoutOrNull(4_000L) { runCatching { Net.post("v2/la/delete", JSONObject().put("id", id).toString()).code == 204 }.getOrDefault(false) } ?: false
    }

    /** Deletes the ID on the server (in the background) and forgets it and the queue here. */
    private fun forgetNow(ctx: Context) {
        val p = prefs(ctx)
        val id = p.getString(K_ID, null)
        p.edit().clear().apply()
        if (id != null) scope.launch { runCatching { deleteRemote(id) } }
        recompute()
    }

    /** Usage counts turned off, a teen age band, or any other reason to stop: the ID is deleted on the server and here. */
    fun forget(ctx: Context) = forgetNow(ctx)

    /** "Delete my account": waits up to 4 seconds for the server, then forgets. Call before the data is wiped. */
    suspend fun forgetAndWait(ctx: Context) {
        val p = prefs(ctx)
        val id = p.getString(K_ID, null)
        p.edit().clear().apply()
        if (id != null) deleteRemote(id)
        recompute()
    }

    enum class NameResult { SAVED, CLEARED, INVALID, UNAVAILABLE }

    /**
     * Saves (or clears, with "") the optional name for support: POST v2/la/name {id, app, name}. Only for an adult who said OK
     * with the switch on, and only what the person typed. 404 `off` hides the field; the name is never sent anywhere else.
     */
    suspend fun saveName(ctx: Context, raw: String): NameResult {
        val check = LinkedRules.checkName(raw)
        if (check is LinkedRules.NameCheck.Invalid) return NameResult.INVALID
        if (!isAllowed(ctx)) return NameResult.UNAVAILABLE
        val id = prefs(ctx).getString(K_ID, null) ?: return NameResult.UNAVAILABLE
        val name = (check as? LinkedRules.NameCheck.Ok)?.name ?: ""
        val r = runCatching { Net.post("v2/la/name", LinkedRules.namePayload(id, name).toString()) }.getOrNull() ?: return NameResult.UNAVAILABLE
        return when {
            r.code == 404 -> { serverOn = false; dropQueueOnly(); recompute(); NameResult.UNAVAILABLE }
            r.code == 400 -> NameResult.INVALID
            r.code in 200..299 -> { if (name.isEmpty()) prefs(ctx).edit().remove(K_NAME).apply() else prefs(ctx).edit().putString(K_NAME, name).apply(); recompute(); if (name.isEmpty()) NameResult.CLEARED else NameResult.SAVED }
            else -> NameResult.UNAVAILABLE
        }
    }
}
