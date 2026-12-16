package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Keys for the app's paid content (owner, Dec 15; RELAY-API "Paid content (re-lockable)"). Paid files are downloaded
 * encrypted ([PaidContent]) and opened only with keys from `GET v2/content/keys`, which the server gives only with a
 * valid plan pass (X-HS-Pass) and a passing Play Integrity check (X-HS-Integrity):
 * `{v:1, keys:[{kid, plan, key}], current, rotatesAt}`, this month's and last month's keys for the plans in the pass.
 * Keys are kept sealed; they are dropped when the plan ends or the gate closes (EntitlementGate), when the server
 * refuses (401/402/403), and replaced when they rotate (asked again after `rotatesAt` or for an unknown kid).
 * `426 update_required` locks paid features (AppConfig).
 */
object ContentKeys {
    private const val ROUTE = "v2/content/keys"
    private const val PREFS = "content_keys"
    private const val K_SET = "set"

    data class Key(val kid: String, val plan: String, val key: ByteArray)
    data class KeySet(val keys: List<Key>, val current: String, val rotatesAt: Long)

    @Volatile private var mem: KeySet? = null
    private val lock = Mutex()

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)
    private fun unb64u(s: String): ByteArray? = runCatching { java.util.Base64.getUrlDecoder().decode(s.trimEnd('=')) }.getOrNull()

    /** Pure (tested): the server's answer as a key set (bad keys are skipped). */
    fun parse(body: String): KeySet? = runCatching {
        val j = JSONObject(body)
        val a = j.optJSONArray("keys") ?: return@runCatching null
        val keys = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val k = unb64u(o.optString("key")) ?: return@mapNotNull null
            if (k.size != 32 || o.optString("kid").length != 7) null else Key(o.optString("kid"), o.optString("plan"), k)
        }
        KeySet(keys, j.optString("current"), j.optLong("rotatesAt"))
    }.getOrNull()

    private fun cached(ctx: Context): KeySet? {
        if (EntitlementGate.closed) return null
        mem?.let { return it }
        val s = prefs(ctx).getString(K_SET, null) ?: return null
        return parse(s)?.also { mem = it }
    }

    /** The key for [kid] and [plan]: cached, or asked for when missing, rotated or unknown. Null when not entitled. */
    suspend fun keyFor(ctx: Context, kid: String, plan: String): ByteArray? {
        val app = ctx.applicationContext
        if (EntitlementGate.closed) { clear(app); return null }
        fun find(s: KeySet?) = s?.keys?.firstOrNull { it.kid == kid && it.plan == plan }?.key
        val now = PlanClock.now()
        cached(app)?.let { s -> if (now < s.rotatesAt || s.rotatesAt == 0L) find(s)?.let { return it } }
        return lock.withLock { fetch(app); find(cached(app)) }
    }

    private suspend fun fetch(app: Context) = withContext(Dispatchers.IO) {
        val pass = ContentPass.get(app) ?: run { clear(app); return@withContext }
        val headers = HashMap(com.holysteps.app.data.net.Net.APP_VERSION).apply {
            put("X-HS-Pass", pass)
            com.holysteps.app.data.relay.IntegrityPass.get(app)?.let { put("X-HS-Integrity", it) }
        }
        val r = runCatching { com.holysteps.app.data.net.Net.get(ROUTE, headers) }.getOrNull() ?: return@withContext
        if (r.code != 200) ErrorLog.record("content_keys_${r.code}")
        when (r.code) {
            200 -> parse(r.body)?.let { s -> prefs(app).edit().putString(K_SET, r.body).apply(); mem = s }
            426 -> { AppConfig.serverSaysUpdate(); clear(app) }
            401, 402, 403 -> clear(app)   // pass expired, no plan, or failed the tamper check: lock paid content now
            else -> Unit                  // offline / 5xx: keep what we have until the plan ends
        }
    }

    /** Forget every key (the plan ended, or the server says this copy is no longer entitled). */
    fun clear(ctx: Context) { mem = null; prefs(ctx).edit().remove(K_SET).apply() }
}
