package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The sealed mailbox calls of My Faith Family (TREE-CONTRACT.md §3.6, §4.2). Every call is a plain JSON POST with **no
 * Authorization, no cookie and no app or device id header**: the server can't tell who is calling. Bodies hold only the
 * contract's keys. Errors are silent (the phone keeps what it knows; the next app open tries again).
 *
 * When: once per calendar day on app foreground, 5 seconds in: read the boxes of this phone's invites (padded with decoy
 * ids), then the parent slot's put after a random 2–20 minute wait (never in the same burst as the read), and the weekly
 * tally. Teens, Kids profiles and the owner's switch off: nothing at all.
 */
object FaithFamilySync {
    const val BASE = "https://holysteps.org/holysteps/api/family"
    private const val TIMEOUT_MS = 15_000
    private const val PREFS = "faith_family_sync"      // this phone's own timing; not in the backup
    private const val K_DAY = "lastSyncDay"
    private const val K_UNSENT_DELETE = "unsentDelete"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var putJob: Job? = null
    private val rnd = java.security.SecureRandom()
    private val _failed = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** The last read didn't reach the server: the screen says it shows what this phone already knows. */
    val failed: kotlinx.coroutines.flow.StateFlow<Boolean> = _failed

    // ── Requests (pure, tested) ──────────────────────────────────────────────

    /** One mailbox call: the address, the body and the only header it carries. */
    data class Req(val url: String, val body: JSONObject) {
        val headers: Map<String, String> get() = mapOf("Content-Type" to "application/json")
    }

    fun slotReq(b: String, w: String, box: String) = Req("$BASE/slot", JSONObject().put("v", 1).put("b", b).put("w", w).put("box", box))
    fun deleteReq(b: String, w: String) = Req("$BASE/slot/delete", JSONObject().put("v", 1).put("b", b).put("w", w))
    fun readReq(ids: List<String>) = Req("$BASE/read", JSONObject().put("v", 1).put("ids", JSONArray(ids)))
    fun tallyReq(week: String, bucket: String) = Req("$BASE/tally", JSONObject().put("v", 1).put("week", week).put("bucket", bucket))

    /** The connection for [r], not yet connected: no caches, no cookies, no redirects, only Content-Type. */
    fun connection(r: Req, timeoutMs: Int = TIMEOUT_MS): HttpURLConnection {
        val c = URL(r.url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.useCaches = false; c.instanceFollowRedirects = false
        c.connectTimeout = timeoutMs; c.readTimeout = timeoutMs
        r.headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        return c
    }

    /** Parses a read answer `{v:1, boxes:{b:[{s,box}]}}` into b → [(s, box)]. */
    fun parseRead(json: String): Map<String, List<Pair<String, String>>> = runCatching {
        val boxes = JSONObject(json).optJSONObject("boxes") ?: return emptyMap()
        boxes.keys().asSequence().filter { FaithFamily.isBoxId(it) }.associateWith { b ->
            val a = boxes.optJSONArray(b) ?: JSONArray()
            (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { it.optString("s") to it.optString("box") } }
        }
    }.getOrDefault(emptyMap())

    private fun send(r: Req, timeoutMs: Int = TIMEOUT_MS): Pair<Int, String>? = runCatching {
        // A phone's cookie store, if any library set one, is never used for these calls.
        val c = connection(r, timeoutMs)
        try {
            c.outputStream.use { it.write(r.body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            code to (if (code in 200..299) runCatching { c.inputStream.bufferedReader().use { it.readText() } }.getOrDefault("") else "")
        } finally { c.disconnect() }
    }.getOrNull()

    // ── On the phone ─────────────────────────────────────────────────────────

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** May this phone make any family call now? Not in Teen Mode, a Kids profile, or with the switch off. */
    fun allowed(): Boolean = FaithFamily.active()

    /** On app foreground: once per calendar day, 5 seconds in. */
    fun onForeground(ctx: Context) {
        val app = ctx.applicationContext
        if (!allowed()) return
        val today = FaithFamily.today()
        if (prefs(app).getString(K_DAY, "") == today) return
        prefs(app).edit().putString(K_DAY, today).apply()
        scope.launch {
            delay(5_000)
            if (!allowed()) return@launch
            runCatching { retryDelete(app) }
            runCatching { read(app) }
            if (FaithFamily.putDue(FaithFamily.load(app), FaithFamily.today())) schedulePut(app)
            runCatching { tally(app) }
        }
    }

    /** Reads every box worth reading, at most 64 real ids per request, each request padded to a multiple of 8. */
    suspend fun read(ctx: Context) {
        val today = FaithFamily.today()
        val s = FaithFamily.load(ctx)
        val ids = FaithFamily.toRead(s, today).map { it.b }.distinct()
        for (chunk in ids.chunked(64)) {
            val res = send(readReq(FaithFamily.padIds(chunk)))
            if (res == null || res.first !in 200..299) { _failed.value = true; return }
            _failed.value = false
            val read = parseRead(res.second)
            FaithFamily.update(ctx) { FaithFamily.applyReads(it, read, chunk.toSet(), FaithFamily.today()) }
        }
    }

    /** The parent slot's put, after a random 2–20 minute wait while the app runs (else at a later open). */
    fun schedulePut(ctx: Context) {
        if (putJob?.isActive == true) return
        val app = ctx.applicationContext
        putJob = scope.launch {
            delay(120_000L + (rnd.nextDouble() * 18 * 60_000L).toLong())
            if (allowed() && FaithFamily.putDue(FaithFamily.load(app), FaithFamily.today())) put(app)
        }
    }

    /** Right after "Yes, they brought me": the first put (n = 0, k = 0). */
    fun putNow(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch { if (allowed()) runCatching { put(app) } }
    }

    private fun put(ctx: Context): Boolean {
        val s = FaithFamily.load(ctx)
        val p = s.parent ?: return false
        val (n, k) = FaithFamily.myCounts(s)
        val box = FaithFamily.sealSlot(FaithFamily.boxKey(p.t, p.b), p.b, n, k, p.jw.ifEmpty { FaithFamily.isoWeek(FaithFamily.today()) })
        val res = send(slotReq(p.b, p.w, box)) ?: return false
        if (res.first !in 200..299) return false
        FaithFamily.update(ctx) { st -> st.copy(parent = st.parent?.takeIf { it.w == p.w }?.copy(lastPut = FaithFamily.today(), lastN = n, lastK = k) ?: st.parent) }
        return true
    }

    private fun tally(ctx: Context) {
        val today = FaithFamily.today()
        val bucket = FaithFamily.tallyDue(FaithFamily.load(ctx), today) ?: return
        val week = FaithFamily.isoWeek(today)
        val res = send(tallyReq(week, bucket)) ?: return
        if (res.first in 200..299) FaithFamily.update(ctx) { it.copy(lastTallyWeek = week) }
    }

    /** "Remove who brought me": the slot is deleted on the server, then the parent is dropped here. */
    suspend fun removeParent(ctx: Context) {
        val app = ctx.applicationContext
        val p = FaithFamily.load(app).parent ?: return
        putJob?.cancel()
        val ok = kotlinx.coroutines.withContext(Dispatchers.IO) { send(deleteReq(p.b, p.w))?.first?.let { it in 200..299 } == true }
        if (!ok) prefs(app).edit().putString(K_UNSENT_DELETE, JSONObject().put("b", p.b).put("w", p.w).toString()).apply()
        FaithFamily.update(app) { it.copy(parent = null) }
    }

    private fun retryDelete(ctx: Context) {
        val o = runCatching { JSONObject(prefs(ctx).getString(K_UNSENT_DELETE, null) ?: return) }.getOrNull() ?: return
        val b = o.optString("b"); val w = o.optString("w")
        if (!FaithFamily.isBoxId(b) || !FaithFamily.isSlotSecret(w)) { prefs(ctx).edit().remove(K_UNSENT_DELETE).apply(); return }
        if (send(deleteReq(b, w))?.first?.let { it in 200..299 } == true) prefs(ctx).edit().remove(K_UNSENT_DELETE).apply()
    }

    /**
     * Account deletion (§3.11): the parent slot is deleted first (best effort, 5 seconds), then everything of the tree on
     * this phone. Rows the phone couldn't delete expire on their own and hold nothing tied to the account.
     */
    suspend fun forgetAll(ctx: Context) {
        val app = ctx.applicationContext
        putJob?.cancel()
        val p = FaithFamily.load(app).parent
        if (p != null) withTimeoutOrNull(5_000) { kotlinx.coroutines.withContext(Dispatchers.IO) { send(deleteReq(p.b, p.w), 5_000) } }
        prefs(app).edit().clear().apply()
        FaithFamily.eraseLocal(app)
    }
}
