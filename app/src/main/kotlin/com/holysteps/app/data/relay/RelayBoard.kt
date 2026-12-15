package com.holysteps.app.data.relay

import android.content.Context
import com.holysteps.app.data.LocalCrypto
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
    private val box = RelayCrypto.box(secret, 0)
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
                if (file.exists()) {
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
        val tmp = File(file.parentFile, file.name + ".tmp")
        LocalCrypto.writeText(tmp, j.toString())
        if (!tmp.renameTo(file)) { LocalCrypto.writeText(file, j.toString()); tmp.delete() }
    }

    /** How an incoming item changes the board: posts replace by id (an edit), "tomb" removes, others are kept as items. */
    internal fun applyItem(m: JSONObject) {
        val id = m.optString("id"); if (id.isBlank()) return
        if (m.optString("t") == "tomb") {
            val target = _items.value[id]
            // Only the item's author (same author tag) may remove it.
            if (target == null || target.optString("ah") == m.optString("ah")) { tombs.add(id); _items.value = _items.value - id }
            return
        }
        if (id in tombs) return
        val prev = _items.value[id]
        if (prev != null && prev.optString("ah").isNotBlank() && prev.optString("ah") != m.optString("ah")) return
        if (!m.has("exp")) m.put("exp", m.optLong("at", System.currentTimeMillis()) + keepMs)
        _items.value = _items.value + (id to m)
    }

    /** Puts one item ([ttlSec] on the server, 7 days at most); applied here first. */
    suspend fun put(m: JSONObject, ttlSec: Long = 7L * 86_400): Boolean {
        load()
        if (!m.has("at")) m.put("at", System.currentTimeMillis())
        mutex.withLock { applyItem(JSONObject(m.toString())); persist() }
        if (!RelayGroups.allowed()) return false
        val sealed = RelayCrypto.seal(box, m) ?: return false
        return try { RelayApi.put(box, listOf(sealed to ttlSec.coerceIn(60, 7L * 86_400))); true }
        catch (e: RelayApi.RelayError) {
            if (e.code == 404) runCatching { RelayApi.open(box, 0); RelayApi.put(box, listOf(sealed to ttlSec.coerceIn(60, 7L * 86_400))) }.isSuccess else false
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

    fun clearLocal() { synchronized(this) { _items.value = emptyMap(); seq = 0; tombs.clear(); file.delete() } }

    /** Hides one item on this phone (a report or a block); RELAY-API.md "reports" covers the moderators' copy. */
    fun hideLocally(id: String) { synchronized(this) { tombs.add(id); _items.value = _items.value - id; runCatching { persist() } } }

    companion object {
        private val boards = HashMap<String, RelayBoard>()
        fun get(ctx: Context, name: String, secret: String, keepDays: Int): RelayBoard = synchronized(boards) {
            boards.getOrPut(name) { RelayBoard(ctx.applicationContext, name, secret, keepDays * 86_400_000L) }
        }
    }
}
