package com.holysteps.app.data.relay

import android.content.Context
import com.holysteps.app.data.LocalCrypto
import com.holysteps.app.data.SealedKeys
import com.holysteps.app.data.Vault
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File

/**
 * A broadcast mailbox (RELAY-API.md "boards"): the Prayer Wall, the live-duel lobby, a league cohort and the Church Cup.
 * Anyone with the board's secret reads and writes it; the server holds only ciphertext, each item until its ttl (7 days
 * at most), with no readers to wait for. History stays on the phone, as long as each item's own expiry.
 *
 * A board whose secret is built into the app (the Prayer Wall, the lobby) is public to every HolySteps user: the
 * ciphertext keeps it out of server logs and backups, but it is not private from us. The screens say so.
 */
class RelayBoard(private val ctx: Context, val name: String, secret: String, private val keepMs: Long) {
    private val box = RelayCrypto.box(secret, 0, 0)   // a public board: cap 0
    private val mutex = Mutex()
    private val file = File(File(ctx.applicationContext.filesDir, "relay_boards").apply { mkdirs() },
        Vault.hex(Vault.sha256("board|$name".toByteArray())).take(24) + ".b")
    private val _items = MutableStateFlow<Map<String, JSONObject>>(emptyMap())
    val items: StateFlow<Map<String, JSONObject>> get() { load(); return _items }
    @Volatile private var loaded = false
    private var seq = 0L
    private var tombs = HashSet<String>()

    private fun load() {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            runCatching {
                if (LocalCrypto.exists(file)) {
                    val j = JSONObject(LocalCrypto.readText(file))
                    seq = j.optLong("seq")
                    val it = j.optJSONObject("items") ?: JSONObject()
                    _items.value = it.keys().asSequence().mapNotNull { k -> it.optJSONObject(k)?.let { k to it } }.toMap()
                    j.optJSONArray("tombs")?.let { a -> for (i in 0 until a.length()) tombs.add(a.optString(i)) }
                }
            }
            loaded = true
        }
    }

    private fun persist() {
        val now = System.currentTimeMillis()
        val live = _items.value.filterValues { it.optLong("exp", Long.MAX_VALUE) > now }
        _items.value = live
        val j = JSONObject().put("seq", seq).put("items", JSONObject(live as Map<*, *>)).put("tombs", org.json.JSONArray(tombs.toList().takeLast(2000)))
        LocalCrypto.writeText(file, j.toString())   // atomic; kept in memory and retried if it can't be sealed now
    }

    private val pendingTombs = HashMap<String, String>()   // id → the tomb's ah, for an item not seen yet

    /**
     * How an incoming item changes the board: posts replace by id (an edit), "tomb" removes, others are kept as items.
     * Edits and tombs of an item that has an author hash must prove the author cap ([BoardCap.accepts]); the value they
     * carry becomes the new hash, so a value readers saw never works twice.
     */
    internal fun applyItem(m: JSONObject) {
        _items.value = BoardRules.apply(_items.value, tombs, pendingTombs, m, keepMs, System.currentTimeMillis())
    }

    /**
     * Puts this phone's own item [m] under its author cap (RELAY-API "Boards v1 / author cap"): the first version
     * publishes H^N(cap0), each later version (an edit, a re-put or a tomb) the next value down the chain. [shared]
     * instead gives a cap every author of the item shares (a church's Cup row), stepped by the hour.
     */
    suspend fun putMine(m: JSONObject, ttlSec: Long = 7L * 86_400, n: Int = BoardCap.N, shared: String? = null): Boolean {
        val id = m.optString("id")
        val v = if (shared != null) BoardCap.sharedVersion(shared, System.currentTimeMillis()) else BoardCap.next(ctx, name, id, n) ?: return false
        m.put("ah", v.ah); if (v.k == 0) m.put("n", v.n)
        return put(m, ttlSec, serverAh = v.ah, onSeq = { seq -> if (shared == null) BoardCap.rememberSeq(ctx, name, id, seq, v.unputAc) })
    }

    /** Removes this phone's own item [id] on every phone, and asks the server to delete its copies now. */
    suspend fun tombMine(id: String, ttlSec: Long = 7L * 86_400): Boolean {
        val v = BoardCap.next(ctx, name, id, BoardCap.N, mustExist = true) ?: return false
        val ok = put(JSONObject().put("t", "tomb").put("id", id).put("ah", v.ah), ttlSec)
        if (RelayGroups.allowed()) for ((seq, ac) in BoardCap.seqs(ctx, name, id)) runCatching { RelayApi.unput(box, seq, ac) }
        BoardCap.forget(ctx, name, id)
        return ok
    }

    fun ownsCap(id: String): Boolean = BoardCap.has(ctx, name, id)

    /** Puts one item ([ttlSec] on the server, 7 days at most); applied here first. */
    suspend fun put(m: JSONObject, ttlSec: Long = 7L * 86_400, serverAh: String? = null, onSeq: (Long) -> Unit = {}): Boolean {
        load()
        if (!m.has("at")) m.put("at", System.currentTimeMillis())
        mutex.withLock { applyItem(JSONObject(m.toString())); persist() }
        if (!RelayGroups.allowed()) return false
        val sealed = RelayCrypto.seal(box, m) ?: return false
        val ttl = ttlSec.coerceIn(60, 7L * 86_400)
        val ahs = listOf(serverAh)
        return try { RelayApi.put(box, listOf(sealed to ttl), ahs).firstOrNull()?.let(onSeq); true }
        catch (e: RelayApi.RelayError) {
            if (e.code == 404) runCatching { RelayApi.open(box, 0); RelayApi.put(box, listOf(sealed to ttl), ahs).firstOrNull()?.let(onSeq) }.isSuccess else false
        }
        catch (e: Exception) { false }
    }

    /** Fetches what's new; returns how many items arrived. */
    suspend fun sync(): Int {
        load()
        if (!RelayGroups.allowed()) return 0
        val rt = box.readerTag(LocalIdentity.readerSeed(ctx))
        val (got, _) = try { RelayApi.get(box, rt, seq) } catch (e: RelayApi.RelayError) {
            if (e.code == 404) runCatching { RelayApi.open(box, 0) }
            if (e.code == 403 || e.code == 404) runCatching { RelayApi.join(box, rt) }
            return 0
        } catch (e: Exception) { return 0 }
        if (got.isEmpty()) return 0
        mutex.withLock {
            for (g in got) {
                seq = maxOf(seq, g.seq)
                RelayCrypto.open(box, g.box)?.let { applyItem(it) }
            }
            persist()
        }
        return got.size
    }

    fun clearLocal() { synchronized(this) { _items.value = emptyMap(); seq = 0; tombs.clear(); pendingTombs.clear(); LocalCrypto.delete(file) } }

    /** Hides one item on this phone (a report or a block); RELAY-API.md "reports" covers the moderators' copy. */
    fun hideLocally(id: String) { synchronized(this) { tombs.add(id); _items.value = _items.value - id; runCatching { persist() } } }

    companion object {
        private val boards = HashMap<String, RelayBoard>()
        fun get(ctx: Context, name: String, secret: String, keepDays: Int): RelayBoard = synchronized(boards) {
            boards.getOrPut(name) { RelayBoard(ctx.applicationContext, name, secret, keepDays * 86_400_000L) }
        }
    }
}

/** How a board's items change (pure, tested): see [RelayBoard.applyItem]. */
object BoardRules {
    fun apply(items: Map<String, JSONObject>, tombs: MutableSet<String>, pendingTombs: MutableMap<String, String>, m: JSONObject,
              keepMs: Long, now: Long): Map<String, JSONObject> {
        val id = m.optString("id"); if (id.isBlank()) return items
        if (m.optString("t") == "tomb") {
            val target = items[id]
            if (target == null) { if (id !in tombs) m.optString("ah").takeIf { it.isNotBlank() }?.let { pendingTombs[id] = it }; return items }
            if (BoardCap.accepts(target.optString("ah"), m.optString("ah"))) { tombs.add(id); return items - id }
            return items
        }
        if (id in tombs) return items
        val prev = items[id]
        if (prev != null) {
            val held = prev.optString("ah")
            if (held.isNotBlank() && !BoardCap.accepts(held, m.optString("ah"))) return items
        }
        if (!m.has("exp")) m.put("exp", m.optLong("at", now) + keepMs)
        // A tomb that came before its item: applied now, if it proves the author cap.
        pendingTombs.remove(id)?.let { t -> if (BoardCap.accepts(m.optString("ah"), t)) { tombs.add(id); return items - id } }
        return items + (id to m)
    }
}

/**
 * Board author caps (RELAY-API "Boards v1 / author cap"; SECURITY-REVIEW finding 4). H(s) = hex(SHA256(UTF8(s))).
 * The author keeps cap0 (sealed); version k of an item carries ah = H^(N-k)(cap0). Readers hold the last ah and accept
 * a new one only if hashing it 1..[WINDOW] times gives the held one. The server deletes an item early for whoever shows
 * ac with H(ac) == the ah it was put with: H^(N-k-1)(cap0), which no reader has seen.
 */
object BoardCap {
    const val N = 1024
    const val WINDOW = 512
    /** Shared caps step once an hour from this hour (2026-01-01T00:00Z) over [SHARED_N] hours (about 15 years). */
    const val SHARED_BASE_HOUR = 490_896L
    const val SHARED_N = 1 shl 17

    data class Version(val ah: String, val k: Int, val n: Int, val unputAc: String)

    fun h(s: String): String = Vault.hex(Vault.sha256(s.toByteArray(Charsets.UTF_8)))
    fun hn(s: String, times: Int): String { var x = s; repeat(times) { x = h(x) }; return x }

    /** True when [proof] walks up to [held] in 1..WINDOW steps. Nothing held: nothing to prove. */
    fun accepts(held: String, proof: String): Boolean {
        if (held.isBlank()) return true
        if (proof.isBlank()) return false
        var x = proof
        for (j in 1..WINDOW) { x = h(x); if (x == held) return true }
        return false
    }

    fun newCap(): String = Vault.hex(Vault.randomBytes(32))

    /** Pure: version [k] of a chain from [cap0] of length [n]. */
    fun version(cap0: String, n: Int, k: Int): Version {
        val ah = hn(cap0, n - k)
        return Version(ah, k, n, if (n - k - 1 >= 0) hn(cap0, n - k - 1) else "")
    }

    /** Pure: the shared cap's version for the hour of [nowMs]. */
    fun sharedVersion(cap0: String, nowMs: Long): Version {
        val k = (nowMs / 3_600_000L - SHARED_BASE_HOUR).coerceIn(0, SHARED_N - 2L).toInt()
        return version(cap0, SHARED_N, k)
    }

    private fun key(board: String, id: String) = "bcap:$board|$id"

    fun has(ctx: Context, board: String, id: String) = SealedKeys.str(ctx, key(board, id)) != null

    /** Sets up a cap for an item that already published H^n(cap0) some other way (older Prayer Wall posts: n = 1). */
    fun adopt(ctx: Context, board: String, id: String, cap0: String, n: Int) {
        if (!has(ctx, board, id)) SealedKeys.setStr(ctx, key(board, id), JSONObject().put("c", cap0).put("n", n).put("k", 0).toString())
    }

    /** The next version of this phone's item (the first one makes the cap); null when the chain is used up or [mustExist] and none. */
    @Synchronized fun next(ctx: Context, board: String, id: String, n: Int, mustExist: Boolean = false): Version? {
        val cur = SealedKeys.str(ctx, key(board, id))?.let { runCatching { JSONObject(it) }.getOrNull() }
        if (cur == null && mustExist) return null
        val o = cur ?: JSONObject().put("c", newCap()).put("n", n).put("k", -1)
        val k = o.optInt("k", -1) + 1
        if (k > o.optInt("n")) return null
        SealedKeys.setStr(ctx, key(board, id), o.put("k", k).toString())
        return version(o.getString("c"), o.optInt("n"), k)
    }

    fun rememberSeq(ctx: Context, board: String, id: String, seq: Long, ac: String) {
        if (ac.isBlank()) return
        val k = key(board, id)
        val o = SealedKeys.str(ctx, k)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return
        val a = o.optJSONArray("s") ?: org.json.JSONArray()
        a.put(org.json.JSONArray().put(seq).put(ac))
        while (a.length() > 64) a.remove(0)
        SealedKeys.setStr(ctx, k, o.put("s", a).toString())
    }

    fun seqs(ctx: Context, board: String, id: String): List<Pair<Long, String>> {
        val o = SealedKeys.str(ctx, key(board, id))?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return emptyList()
        val a = o.optJSONArray("s") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.let { it.optLong(0) to it.optString(1) } }
    }

    fun forget(ctx: Context, board: String, id: String) = SealedKeys.setStr(ctx, key(board, id), null)
}
