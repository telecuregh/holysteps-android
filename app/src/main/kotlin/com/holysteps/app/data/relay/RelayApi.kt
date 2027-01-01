package com.holysteps.app.data.relay

import android.content.Context
import com.holysteps.app.data.net.Net
import com.holysteps.app.data.UsageEvents
import org.json.JSONArray
import org.json.JSONObject

/**
 * The relay's HTTP calls (server src/localOnly/relay.ts; RELAY-API.md). All POST, JSON, no account, no cookie, no
 * Authorization header; the mailbox and caps go only in the body. Each call carries the integrity pass (X-HS-Integrity,
 * [IntegrityPass]) when the phone has one.
 */
object RelayApi {
    const val BASE = "v2/relay"

    class RelayError(val code: Int, msg: String) : Exception(msg)

    data class Got(val seq: Long, val box: String)

    @Volatile var appContext: Context? = null

    private suspend fun call(route: String, body: JSONObject): JSONObject {
        val headers = HashMap<String, String>()
        appContext?.let { c -> IntegrityPass.get(c)?.let { headers["X-HS-Integrity"] = it } }
        val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            Net.post(if (route.startsWith("v2/")) route else "$BASE/$route", body.toString(), headers)
        }
        if (r.code !in 200..299) com.holysteps.app.data.ErrorLog.record("relay_${route.substringAfterLast('/')}_${r.code}")
        if (r.code !in 200..299) throw RelayError(r.code, runCatching { JSONObject(r.body).optString("code") }.getOrNull().orEmpty().ifBlank { "http ${r.code}" })
        return runCatching { JSONObject(r.body) }.getOrElse { JSONObject() }
    }

    private fun today(): String = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()
    @Volatile private var powNeed = 20

    /**
     * Opens a mailbox ([cap] 2-200 readers; 0 = a public board). Already open is fine. [oc]: the opener's owner close
     * cap (RelayClose), sent so only this phone can close the mailbox later; the server keeps only its hash.
     */
    suspend fun open(b: RelayCrypto.Box, cap: Int, live: Boolean = false, oc: String? = null) {
        val day = today()
        val pow = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { RelayCrypto.solvePow(b.mb, day, powNeed) }
        val body = JSONObject().put("mb", b.mb).put("w", b.write).put("r", b.read).put("cap", cap).put("day", day).put("pow", pow)
        if (live) body.put("l", b.live)
        if (oc != null && cap > 0) body.put("oc", oc)
        try { call("open", body) } catch (e: RelayError) {
            when {
                e.code == 409 -> Unit                                            // already there
                e.code == 403 && e.message == "pow_required" && powNeed < 28 -> { powNeed += 2; open(b, cap, live, oc) }
                else -> throw e
            }
        }
    }

    /** Registers this phone as a reader. Returns the seq it starts after. 404 = no such mailbox; 409 = full. */
    suspend fun join(b: RelayCrypto.Box, readerTag: String): Long =
        call("join", JSONObject().put("mb", b.mb).put("r", b.read).put("rt", readerTag)).optLong("since", 0L)

    /** Puts sealed boxes (16 at most per call), each with its server lifetime in seconds (7 days at most). */
    suspend fun put(b: RelayCrypto.Box, boxes: List<Pair<String, Long>>, ah: List<String?>? = null): List<Long> {
        val out = ArrayList<Long>()
        for ((ci, chunk) in boxes.chunked(16).withIndex()) {
            val arr = JSONArray()
            chunk.forEachIndexed { i, (box, ttl) ->
                val o = JSONObject().put("box", box).put("ttl", ttl)
                // The board author cap's hash (RELAY-API "Boards v1 / author cap"): lets only the author delete it early.
                ah?.getOrNull(ci * 16 + i)?.let { o.put("ah", it) }
                arr.put(o)
            }
            val j = call("put", JSONObject().put("mb", b.mb).put("w", b.write).put("items", arr))
            j.optJSONArray("seqs")?.let { a -> for (i in 0 until a.length()) out += a.optLong(i) }
        }
        return out
    }

    /** Items after [since], oldest first (every page). Second: whether the mailbox was closed. */
    suspend fun get(b: RelayCrypto.Box, readerTag: String, since: Long): Pair<List<Got>, Boolean> {
        val out = ArrayList<Got>()
        var from = since
        var closed = false
        for (page in 0 until 20) {
            val j = call("get", JSONObject().put("mb", b.mb).put("r", b.read).put("rt", readerTag).put("since", from))
            val arr = j.optJSONArray("items") ?: JSONArray()
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o -> out += Got(o.optLong("seq"), o.optString("box")); from = maxOf(from, o.optLong("seq")) }
            closed = j.optBoolean("closed", false)
            if (!j.optBoolean("more", false) || arr.length() == 0) break
        }
        return out to closed
    }

    suspend fun ack(b: RelayCrypto.Box, readerTag: String, seq: Long) {
        call("ack", JSONObject().put("mb", b.mb).put("r", b.read).put("rt", readerTag).put("seq", seq))
    }

    suspend fun leave(b: RelayCrypto.Box, readerTag: String) {
        call("leave", JSONObject().put("mb", b.mb).put("r", b.read).put("rt", readerTag))
    }

    /** Deletes one public-board item early with its author cap ([ac] hashes to the `ah` it was put with). */
    suspend fun unput(b: RelayCrypto.Box, seq: Long, ac: String) {
        call("unput", JSONObject().put("mb", b.mb).put("seq", seq).put("ac", ac))
    }

    /**
     * Closes a private mailbox for good: `close {mb, c}` with the owner close cap it was opened with (RelayClose).
     * Without one nobody can close it (the server answers 404 to w or r), so nothing is sent.
     */
    suspend fun close(b: RelayCrypto.Box, oc: String?) { if (oc != null) close(b.mb, oc) }

    suspend fun close(mb: String, oc: String) { call("close", JSONObject().put("mb", mb).put("c", oc)) }

    /**
     * A league's board secret for one week: made from the secret league code (shared only by invite), never from public
     * values, so neither the server nor strangers can read it (RELAY-API "Leagues v1 / league code"; policy N6).
     */
    fun leagueSecret(code: String, weekStart: String): String = "holysteps-league-v1|$code|$weekStart"

}

/**
 * The integrity pass (server src/localOnly/integrity.ts): a Play Integrity token for a one-use server nonce becomes an
 * HMAC-signed "real app on a real phone" pass, good for 6 hours, that names no device. Sent as X-HS-Integrity on relay
 * and AI calls. Debug and non-Play builds have none (the server then counts the request but, in report mode, allows it).
 */
object IntegrityPass {
    @Volatile private var pass: String? = null
    @Volatile private var exp = 0L
    @Volatile private var retryAfter = 0L
    private val lock = kotlinx.coroutines.sync.Mutex()

    suspend fun get(ctx: Context): String? {
        if (pass != null && exp - System.currentTimeMillis() > 10 * 60_000L) return pass
        return lock.withLockOrNull {
            if (pass != null && exp - System.currentTimeMillis() > 10 * 60_000L) return@withLockOrNull pass
            if (android.os.SystemClock.elapsedRealtime() < retryAfter) return@withLockOrNull null
            // Keep the server in charge of enforcement. Never synthesize an integrity pass.
            retryAfter = android.os.SystemClock.elapsedRealtime() + 60_000L
            runCatching {
                val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val first = Net.post("v2/integrity/nonce", "{}", Net.APP_VERSION)
                    val verdict = UsageEvents.verdict(first.code, first.body)
                    if (verdict is UsageEvents.Verdict.Pow && verdict.bits in 0..22 && verdict.slot > 0) {
                        val stamp = UsageEvents.solveStamp("integrity-nonce", verdict.bits, verdict.slot, UsageEvents.randomPrefix())
                        Net.post("v2/integrity/nonce", "{}", Net.APP_VERSION + ("X-HS-Pow" to stamp))
                    } else first
                }
                if (n.code != 200) return@runCatching null
                val challenge = JSONObject(n.body)
                if (!challenge.optBoolean("androidAvailable", true)) {
                    retryAfter = android.os.SystemClock.elapsedRealtime() + 300_000L
                    return@runCatching null
                }
                val nonce = challenge.optString("nonce").ifBlank { return@runCatching null }
                val token = com.holysteps.app.security.PlayIntegrity.token(ctx, nonce) ?: return@runCatching null
                val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    Net.post("v2/integrity/android", JSONObject().put("token", token).put("nonce", nonce).toString(), Net.APP_VERSION)
                }
                if (r.code == 403 && r.body.contains("update_required")) com.holysteps.app.data.AppConfig.serverSaysUpdate()
                if (r.code != 200) { com.holysteps.app.data.ErrorLog.record("integrity_${r.code}"); return@runCatching null }
                val j = JSONObject(r.body)
                pass = j.optString("ipass").ifBlank { null }; exp = j.optLong("exp")
                pass
            }.getOrNull()
        }
    }

    private suspend fun <T> kotlinx.coroutines.sync.Mutex.withLockOrNull(block: suspend () -> T?): T? {
        lock(); try { return block() } finally { unlock() }
    }
}
