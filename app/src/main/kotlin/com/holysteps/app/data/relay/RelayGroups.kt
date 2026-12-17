package com.holysteps.app.data.relay

import android.content.Context
import android.util.Log
import com.holysteps.app.data.LocalCrypto
import com.holysteps.app.data.SealedCrypto
import com.holysteps.app.data.SealedKeys
import com.holysteps.app.data.Vault
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * This phone's member id in groups: 20 random characters made here and kept only here (sealed). It replaces the old
 * Firebase account id; nobody can link it to a person or a phone.
 */
object LocalIdentity {
    private const val FILE = "hs_identity"
    @Volatile private var cached: String? = null

    /**
     * This phone's member id: the hash of its P-256 identity key (RelaySign.idOf), so every message's `from` can be
     * checked against its signature. Not linkable to a person; kept (sealed) with the key and in the encrypted backup.
     */
    fun id(ctx: Context): String {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val id = RelaySign.idOf(SealedKeys.myPub(ctx)) ?: throw IllegalStateException("No identity key.")
            cached = id
            return id
        }
    }

    /** The random id this phone used before ids were key hashes (null when it never had one): its groups move over with `was`. */
    fun legacyId(ctx: Context): String? =
        com.holysteps.app.data.SealedPrefs.of(ctx, FILE).getString("id", null)?.takeIf { it != id(ctx) }

    /** The seed for this phone's reader tags (one per mailbox, unlinkable across mailboxes). */
    fun readerSeed(ctx: Context): String {
        val p = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)
        return p.getString("seed", null) ?: Vault.hex(Vault.randomBytes(32)).also { p.edit().putString("seed", it).commit() }
    }
}

/**
 * The phone's copy of every group: the only copy of its history (LOCAL-ONLY-CONTRACT 6). One sealed file per group in
 * the app's private storage. Pure data + JSON, so the merge rules are unit-tested ([RelayModel]).
 */
data class LocalGroup(
    val gid: String,
    val kind: String,
    val epoch: Int,
    val owner: String,
    val admins: List<String>,
    val members: List<String>,
    val inviteCode: String,
    val gate: Int,
    val meta: JSONObject?,
    val at: Long,
    val cap: Int,
    val cards: Map<String, JSONObject>,         // uid → {data, pub, kid}
    val items: Map<String, JSONObject>,         // id → {ch, data, at, from, exp, mine}
    val state: Map<String, JSONObject>,         // sid → {data, at, exp}
    val tombs: Set<String> = emptySet(),
    val lastSeq: Long = 0,
    val closed: Boolean = false,
    val removed: Boolean = false,
    val snapFor: Set<String> = emptySet(),      // members this phone already sent a snapshot for
    val metaAt: Long = 0,                       // `at` of the last meta applied (older or replayed metas are ignored)
) {
    fun toJson(): JSONObject = JSONObject().put("gid", gid).put("kind", kind).put("epoch", epoch).put("owner", owner)
        .put("admins", JSONArray(admins)).put("members", JSONArray(members)).put("code", inviteCode).put("gate", gate)
        .put("meta", meta ?: JSONObject.NULL).put("at", at).put("cap", cap)
        .put("cards", JSONObject(cards as Map<*, *>)).put("items", JSONObject(items as Map<*, *>)).put("state", JSONObject(state as Map<*, *>))
        .put("tombs", JSONArray(tombs.toList())).put("seq", lastSeq).put("closed", closed).put("removed", removed)
        .put("snapFor", JSONArray(snapFor.toList())).put("metaAt", metaAt)

    companion object {
        private fun strs(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.optString(it) }.filter { it.isNotBlank() }
        private fun objs(o: JSONObject?): Map<String, JSONObject> =
            o?.keys()?.asSequence()?.mapNotNull { k -> o.optJSONObject(k)?.let { k to it } }?.toMap().orEmpty()

        fun fromJson(j: JSONObject) = LocalGroup(
            gid = j.optString("gid"), kind = j.optString("kind"), epoch = j.optInt("epoch"), owner = j.optString("owner"),
            admins = strs(j.optJSONArray("admins")), members = strs(j.optJSONArray("members")), inviteCode = j.optString("code"),
            gate = j.optInt("gate"), meta = j.optJSONObject("meta"), at = j.optLong("at"), cap = j.optInt("cap", 50),
            cards = objs(j.optJSONObject("cards")), items = objs(j.optJSONObject("items")), state = objs(j.optJSONObject("state")),
            tombs = strs(j.optJSONArray("tombs")).toSet(), lastSeq = j.optLong("seq"), closed = j.optBoolean("closed"),
            removed = j.optBoolean("removed"), snapFor = strs(j.optJSONArray("snapFor")).toSet(), metaAt = j.optLong("metaAt"),
        )
    }

    fun isSteward(uid: String) = uid in members && (uid == owner || uid in admins || owner !in members)
    fun live(now: Long): LocalGroup = copy(
        items = items.filterValues { it.optLong("exp", Long.MAX_VALUE) > now },
        state = state.filterValues { it.optLong("exp", Long.MAX_VALUE) > now },
    )
}

/**
 * How a group's copy changes when a relay message arrives. Pure and deterministic: every phone that applies the same
 * messages ends with the same group. Message kinds (inside the sealed box): card, meta, post, tomb, state, unstate,
 * leave, remove, rekey, snap. "from" is the sender's member id.
 */
object RelayModel {
    const val MAX_SNAPSHOT_ITEMS = 40
    /** Item fields that name the author: always set to the proven sender. */
    val AUTHOR_FIELDS = listOf("from", "authorUid", "fromUid")

    data class Effect(val group: LocalGroup?, val rekey: JSONObject? = null, val sendSnapshotFor: String? = null)

    fun apply(g: LocalGroup, m: JSONObject, me: String, now: Long): Effect {
        val from = m.optString("from")
        val at = m.optLong("at", now)
        return when (m.optString("t")) {
            "card" -> {
                // `from` is proven by the signature (RelaySign.open): the card's key must be the one the id is the hash of,
                // so a member's key can never be swapped. A phone with a new key is a new member (re-invite).
                val pub = m.optString("pub")
                if (!RelaySign.verifiedCard(from, pub)) return Effect(g)
                val held = g.cards[from]?.optString("pub").orEmpty()
                if (held.isNotBlank() && held != pub) return Effect(g)
                val card = JSONObject().put("data", m.optJSONObject("data") ?: JSONObject()).put("pub", pub).put("kid", g.epoch)
                // A member moving from an older id (a migrated account or a pre-v1 random id) names it once ("was"). Only
                // honoured when the old id's card holds this same key: nobody can claim someone else's place.
                val was = m.optString("was")
                if (was.isNotBlank() && was != from && was in g.members && g.cards[was]?.optString("pub") == pub) {
                    val swap = { u: String -> if (u == was) from else u }
                    return Effect(g.copy(members = g.members.map(swap).distinct(), owner = swap(g.owner), admins = g.admins.map(swap).distinct(),
                        cards = (g.cards - was) + (from to card)))
                }
                val isNew = from !in g.members
                if (isNew && g.members.size >= g.cap) return Effect(g)
                val ng = g.copy(cards = g.cards + (from to card), members = if (isNew) g.members + from else g.members,
                    owner = g.owner.ifBlank { from }, at = maxOf(g.at, at))
                // Someone new: a member who holds the group's state sends a snapshot (once per newcomer per phone).
                val snap = if (from != me && from !in g.snapFor && g.meta != null && me in g.members) from else null
                Effect(ng, sendSnapshotFor = snap)
            }
            "meta" -> {
                // Only a steward (or the very first meta, from the creator) may change the name; only the current owner may
                // change the owner or the leaders. Older or replayed metas are ignored.
                if (g.meta != null && !g.isSteward(from)) return Effect(g)
                if (g.meta != null && at <= g.metaAt) return Effect(g)
                val meta = m.optJSONObject("meta") ?: return Effect(g)
                val owner = m.optString("owner").ifBlank { g.owner }
                val admins = m.optJSONArray("admins")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: g.admins
                if (g.meta != null && (owner != g.owner || admins.toSet() != g.admins.toSet()) && from != g.owner) return Effect(g)
                Effect(g.copy(meta = meta, owner = owner, admins = admins, kind = meta.optString("kind").ifBlank { g.kind }, at = maxOf(g.at, at), metaAt = at))
            }
            "post" -> {
                val id = m.optString("id")
                if (id.isBlank() || id in g.tombs) return Effect(g)
                // The author is the proven sender: nobody can put words in someone else's mouth.
                val data = JSONObject((m.optJSONObject("data") ?: JSONObject()).toString())
                for (k in AUTHOR_FIELDS) if (data.has(k)) data.put(k, from)
                val it = JSONObject().put("ch", m.optString("ch")).put("data", data)
                    .put("at", at).put("from", from).put("exp", m.optLong("exp", at + 400L * 86_400_000L)).put("mine", from == me)
                Effect(g.copy(items = g.items + (id to it), at = maxOf(g.at, at)))
            }
            "tomb" -> {
                val id = m.optString("id")
                val item = g.items[id]
                val allowed = item == null || item.optString("from") == from || g.isSteward(from)
                if (!allowed) return Effect(g)
                Effect(g.copy(items = g.items - id, tombs = g.tombs + id))
            }
            "state" -> {
                val sid = m.optString("sid"); if (sid.isBlank()) return Effect(g)
                val prev = g.state[sid]
                if (prev != null && prev.optLong("at") > at) return Effect(g)   // last writer wins
                val s = JSONObject().put("data", m.optJSONObject("data") ?: JSONObject()).put("at", at).put("from", from)
                    .put("exp", m.optLong("exp", at + 400L * 86_400_000L))
                Effect(g.copy(state = g.state + (sid to s)))
            }
            "unstate" -> {
                val sid = m.optString("sid")
                val prev = g.state[sid] ?: return Effect(g)
                if (prev.optString("from") != from && !g.isSteward(from)) return Effect(g)
                Effect(g.copy(state = g.state - sid))
            }
            "leave" -> {
                val rest = g.members - from
                if (rest.isEmpty()) return Effect(g.copy(members = rest))
                Effect(g.copy(members = rest, cards = g.cards - from, owner = if (g.owner == from) rest.first() else g.owner, admins = g.admins - from))
            }
            "remove" -> {
                val who = m.optString("member")
                if (!g.isSteward(from) || who.isBlank()) return Effect(g)
                if ((who == g.owner || who in g.admins) && from != g.owner) return Effect(g)
                if (who == me) return Effect(g.copy(removed = true, members = g.members - who))
                Effect(g.copy(members = g.members - who, cards = g.cards - who, admins = g.admins - who))
            }
            "rekey" -> if (m.optString("to") == me && g.isSteward(from)) Effect(g, rekey = m) else Effect(g)
            "snap" -> Effect(mergeSnapshot(g, m, me))
            else -> Effect(g)
        }
    }

    /** A snapshot fills in what this phone is missing; what it already holds wins unless the snapshot is newer. */
    fun mergeSnapshot(g: LocalGroup, s: JSONObject, me: String): LocalGroup {
        val meta = s.optJSONObject("meta")
        val roster = s.optJSONObject("roster")
        val members = roster?.optJSONArray("members")?.let { a -> (0 until a.length()).map { a.optString(it) } }
        // Cards must hash to their id. Cards of older ids (migrated accounts) can't, so they are kept only to match a later
        // signed `was`, never to wrap a rekey to (RelayGroups.rekey wraps only to verified cards).
        val cards = s.optJSONObject("cards")?.let { c -> c.keys().asSequence().mapNotNull { k -> c.optJSONObject(k)?.let { k to it } }.toMap() }.orEmpty()
            .filter { (k, v) -> RelaySign.verifiedCard(k, v.optString("pub")) || k.length != 20 }
        val state = s.optJSONObject("state")?.let { c -> c.keys().asSequence().mapNotNull { k -> c.optJSONObject(k)?.let { k to it } }.toMap() }.orEmpty()
        val items = s.optJSONObject("items")?.let { c -> c.keys().asSequence().mapNotNull { k -> c.optJSONObject(k)?.let { k to it.put("mine", it.optString("from") == me) } }.toMap() }.orEmpty()
        val takeMeta = g.meta == null && meta != null
        // The roster is taken only by a phone that has no meta yet (trust on first use); members already holding the
        // group learn of newcomers from their own signed cards.
        val newMembers = (if (takeMeta) members.orEmpty() + g.members else g.members).distinct().filter { it.isNotBlank() }
        return g.copy(
            meta = if (takeMeta) meta else g.meta,
            kind = if (takeMeta) meta!!.optString("kind").ifBlank { g.kind } else g.kind,
            owner = if (takeMeta || g.owner.isBlank()) roster?.optString("owner").orEmpty().ifBlank { g.owner } else g.owner,
            admins = if (takeMeta) roster?.optJSONArray("admins")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: g.admins else g.admins,
            members = newMembers.take(g.cap),
            cards = cards + g.cards,
            state = state.filterKeys { it !in g.state || (state[it]!!.optLong("at") > g.state[it]!!.optLong("at")) }.let { g.state + it },
            items = items.filterKeys { it !in g.tombs } + g.items,
        )
    }

    /** The snapshot this phone sends for a newcomer: roster, meta, cards, state and the latest items, kept under 64 KB. */
    fun snapshot(g: LocalGroup, from: String, now: Long): JSONObject {
        var n = MAX_SNAPSHOT_ITEMS
        while (true) {
            val recent = g.items.entries.sortedByDescending { it.value.optLong("at") }.take(n)
            val o = JSONObject().put("t", "snap").put("from", from).put("at", now).put("gid", g.gid).put("meta", g.meta ?: JSONObject.NULL)
                .put("roster", JSONObject().put("owner", g.owner).put("admins", JSONArray(g.admins)).put("members", JSONArray(g.members)))
                .put("cards", JSONObject(g.cards as Map<*, *>))
                .put("state", JSONObject(g.state as Map<*, *>))
                .put("items", JSONObject(recent.associate { (k, v) -> k to JSONObject(v.toString()).apply { remove("mine") } } as Map<*, *>))
            // Measured as it travels: the JSON text inside the signed envelope (quotes escaped) plus the key and signature.
            if (JSONObject().put("m", o.toString()).toString().length + 400 < RelayCrypto.MAX_SNAPSHOT - 1024 || n == 0) return o
            n /= 2
        }
    }
}

/**
 * The relay client for groups: keeps [LocalGroup]s on the phone and moves sealed messages through the server's
 * mailboxes. Nothing is ever sent in the clear; the server keeps ciphertext only until every member has it (7 days at most).
 */
object RelayGroups {
    private const val TAG = "RelayGroups"
    private const val DIR = "relay_groups"
    private val mutex = Mutex()
    private val _groups = MutableStateFlow<Map<String, LocalGroup>>(emptyMap())
    val groups: StateFlow<Map<String, LocalGroup>> = _groups.asStateFlow()
    @Volatile private var loaded = false

    /** False in Teen Mode and while a Kids Profile is open: then nothing is fetched or sent (decision 9, 9a(6)). */
    @Volatile var allowed: () -> Boolean = { true }

    /** A Family or Couple seat mailbox carries only plan grants (no social content), so it works in Teen Mode too. */
    fun allowedFor(ctx: Context, gid: String): Boolean = allowed() || get(ctx, gid)?.kind == "seat"

    private fun dir(ctx: Context) = File(ctx.applicationContext.filesDir, DIR).apply { mkdirs() }
    private fun file(ctx: Context, gid: String) = File(dir(ctx), "${Vault.hex(Vault.sha256(gid.toByteArray())).take(24)}.g")

    fun now(): Long = runCatching { com.holysteps.app.data.PlanClock.now() }.getOrDefault(System.currentTimeMillis())

    fun load(ctx: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val m = HashMap<String, LocalGroup>()
            dir(ctx).listFiles()?.forEach { f ->
                runCatching { LocalGroup.fromJson(JSONObject(LocalCrypto.readText(f))) }.onSuccess { if (!it.removed) m[it.gid] = it }
                    .onFailure { Log.w(TAG, "a group file couldn't be opened now; kept for later") }
            }
            _groups.value = m
            loaded = true
        }
    }

    fun get(ctx: Context, gid: String): LocalGroup? { load(ctx); return _groups.value[gid] }

    /** Saves [g] (sealed) and publishes it. A group marked removed is deleted with its keys. */
    fun save(ctx: Context, g: LocalGroup) {
        load(ctx)
        if (g.removed) { forget(ctx, g.gid); return }
        val f = file(ctx, g.gid)
        LocalCrypto.writeText(f, g.toJson().toString())   // atomic; kept in memory and retried if it can't be sealed now
        _groups.value = _groups.value + (g.gid to g)
    }

    fun forget(ctx: Context, gid: String) {
        load(ctx)
        LocalCrypto.delete(file(ctx, gid))
        SealedKeys.forget(ctx, gid)
        RelayClose.dropCaps(ctx, gid)   // pending closes keep their own copy and still run
        _groups.value = _groups.value - gid
    }

    fun box(ctx: Context, g: LocalGroup): RelayCrypto.Box? =
        SealedKeys.secret(ctx, g.gid, g.epoch)?.let { RelayCrypto.box(it, g.epoch, g.cap) }

    private fun readerTag(ctx: Context, b: RelayCrypto.Box) = b.readerTag(LocalIdentity.readerSeed(ctx))

    // ── Sending ──────────────────────────────────────────────────────────────

    /** Seals and puts one message. Applies it on this phone first, so the person sees it at once; queued if offline. */
    suspend fun send(ctx: Context, gid: String, msg: JSONObject, max: Int = RelayCrypto.MAX_ITEM): Boolean {
        val me = LocalIdentity.id(ctx)
        msg.put("from", me); if (!msg.has("at")) msg.put("at", now())
        mutex.withLock {
            val g = get(ctx, gid) ?: return false
            val eff = RelayModel.apply(g, msg, me, now())
            eff.group?.let { save(ctx, it) }
        }
        Outbox.add(ctx, gid, msg)
        if (!allowedFor(ctx, gid)) return true
        return flush(ctx, gid, max)
    }

    /** Sends whatever is waiting for [gid]. */
    suspend fun flush(ctx: Context, gid: String, max: Int = RelayCrypto.MAX_SNAPSHOT): Boolean {
        if (!allowedFor(ctx, gid)) return false
        val g = get(ctx, gid) ?: return false
        val b = box(ctx, g) ?: return false
        val pending = Outbox.list(ctx, gid)
        if (pending.isEmpty()) return true
        val kp = runCatching { SealedKeys.myKeyPair(ctx) }.getOrNull() ?: return false   // can't sign now: keep them queued
        val sealed = pending.mapNotNull { (id, m) ->
            val env = RelaySign.sign(kp.priv, kp.pub, b.mb, JSONObject(m.toString()).put("_id", id))
            RelayCrypto.seal(b, env, if (m.optString("t") == "snap") RelayCrypto.MAX_SNAPSHOT else max)?.let { it to 7L * 86_400 }
        }
        return try {
            RelayApi.put(b, sealed)
            Outbox.remove(ctx, gid, pending.map { it.first }.toSet())
            true
        } catch (e: RelayApi.RelayError) {
            if (e.code == 404) { runCatching { RelayApi.open(b, g.cap, oc = RelayClose.cap(ctx, gid, g.epoch)) }; false }
            else { if (e.code == 410) markClosed(ctx, gid); false }
        } catch (e: Exception) { false }
    }

    private fun markClosed(ctx: Context, gid: String) { get(ctx, gid)?.let { save(ctx, it.copy(closed = true)) } }

    // ── Creating and joining ─────────────────────────────────────────────────

    /** Makes a group: its mailbox, this phone's card and the first meta. Returns the group. */
    suspend fun create(ctx: Context, kind: String, code: String, meta: JSONObject, card: JSONObject, gate: Int, cap: Int,
                       secretIn: String? = null, gidIn: String? = null, epoch: Int = 0): Pair<LocalGroup, String> {
        val secret = secretIn ?: RelayCrypto.newSecret()
        val b = RelayCrypto.box(secret, epoch, cap)
        val gid = gidIn ?: b.groupId()
        val me = LocalIdentity.id(ctx)
        if (allowed() || kind == "seat") {
            RelayApi.open(b, cap, live = true, oc = RelayClose.capFor(ctx, gid, epoch))
            runCatching { RelayApi.join(b, readerTag(ctx, b)) }
        }
        SealedKeys.put(ctx, gid, epoch, secret)
        val m = JSONObject(meta.toString()).put("kind", kind).put("gid", gid)
        val g = LocalGroup(gid, kind, epoch, me, emptyList(), listOf(me), code, gate, m, now(), cap,
            mapOf(me to JSONObject().put("data", card).put("pub", SealedKeys.myKeyPair(ctx).pub).put("kid", epoch)), emptyMap(), emptyMap())
        mutex.withLock { save(ctx, g) }
        send(ctx, gid, JSONObject().put("t", "meta").put("meta", m).put("owner", me).put("admins", JSONArray()))
        send(ctx, gid, JSONObject().put("t", "card").put("data", card).put("pub", SealedKeys.myKeyPair(ctx).pub))
        return g to secret
    }

    /**
     * Joins with an invite. [gidIn] and [epochIn] come from a link; a typed invite has neither, so the epochs are tried
     * in turn. The group's name arrives with the next snapshot a member sends.
     */
    suspend fun join(ctx: Context, secret: String, code: String, kind: String, card: JSONObject, gidIn: String?, epochIn: Int?, cap: Int): String? {
        if (!allowed() && kind != "seat") return null
        val epochs = epochIn?.let { listOf(it) } ?: (0..12).toList()
        for (e in epochs) {
            val b = RelayCrypto.box(secret, e, cap)
            val ok = try { RelayApi.join(b, readerTag(ctx, b)); true } catch (x: RelayApi.RelayError) {
                if (x.code == 404 || x.code == 410) false else throw x   // no such mailbox, or closed after a rekey
            }
            if (!ok) continue
            val gid = gidIn ?: b.groupId()
            SealedKeys.put(ctx, gid, e, secret)
            val me = LocalIdentity.id(ctx)
            val existing = get(ctx, gid)
            val g = existing?.copy(epoch = e, removed = false, members = (existing.members + me).distinct())
                ?: LocalGroup(gid, kind, e, "", emptyList(), listOf(me), code, 0, null, now(), cap, emptyMap(), emptyMap(), emptyMap())
            mutex.withLock { save(ctx, g) }
            send(ctx, gid, JSONObject().put("t", "card").put("data", card).put("pub", SealedKeys.myKeyPair(ctx).pub))
            // A member may be online: look for the snapshot a couple of times before giving the screen back.
            repeat(2) { if (get(ctx, gid)?.meta == null) { kotlinx.coroutines.delay(1500); sync(ctx, gid) } }
            return gid
        }
        return null
    }

    suspend fun leave(ctx: Context, gid: String) {
        val g = get(ctx, gid) ?: return
        runCatching { send(ctx, gid, JSONObject().put("t", "leave")) }
        box(ctx, g)?.let { b -> runCatching { RelayApi.leave(b, readerTag(ctx, b)) }; if (g.members.size <= 1) runCatching { RelayApi.close(b, RelayClose.cap(ctx, gid, g.epoch)) } }
        Outbox.clear(ctx, gid)
        forget(ctx, gid)
    }

    /**
     * Rekey (contract 6.3): a new secret for the next epoch, wrapped to every remaining member's public key and put in
     * the old mailbox; the new mailbox is opened and the meta and a snapshot go there. Returns the new secret.
     */
    suspend fun rekey(ctx: Context, gid: String, removing: String? = null): String? {
        val me = LocalIdentity.id(ctx)
        val g = get(ctx, gid) ?: return null
        if (!g.isSteward(me)) return null
        if (removing != null) send(ctx, gid, JSONObject().put("t", "remove").put("member", removing))
        val cur = get(ctx, gid) ?: return null
        val kid = cur.epoch + 1
        val secret = RelayCrypto.newSecret()
        val wrappedTo = mutableSetOf<String>()
        for (m in cur.members) {
            if (m == me) continue
            // Only to verified cards (the key the member id is the hash of); others need a new invite.
            val pub = cur.cards[m]?.optString("pub")?.takeIf { RelaySign.verifiedCard(m, it) } ?: continue
            val w = SealedCrypto.wrap(secret, pub, gid, kid, m, "relay/$gid/rekey/$kid") ?: continue
            send(ctx, gid, JSONObject().put("t", "rekey").put("to", m).put("kid", kid).put("epk", w.first).put("box", w.second))
            wrappedTo += m
        }
        // The old mailbox (and so the old invite) closes once everyone the new key went to has moved, or after 7 days.
        val oldBox = box(ctx, cur)
        val oldCap = RelayClose.cap(ctx, gid, cur.epoch)
        if (oldBox != null && oldCap != null) RelayClose.add(ctx, RelayClose.Pending(gid, cur.epoch, oldBox.mb, oldBox.write, oldCap, wrappedTo, now() + RelayClose.GRACE_MS))
        val nb = RelayCrypto.box(secret, kid, cur.cap)
        RelayApi.open(nb, cur.cap, live = true, oc = RelayClose.capFor(ctx, gid, kid))
        runCatching { RelayApi.join(nb, readerTag(ctx, nb)) }
        SealedKeys.put(ctx, gid, kid, secret)
        mutex.withLock { save(ctx, cur.copy(epoch = kid, lastSeq = 0, snapFor = emptySet())) }
        send(ctx, gid, JSONObject().put("t", "meta").put("meta", cur.meta ?: JSONObject()).put("owner", cur.owner).put("admins", JSONArray(cur.admins)))
        send(ctx, gid, RelayModel.snapshot(get(ctx, gid)!!, me, now()), RelayCrypto.MAX_SNAPSHOT)
        runCatching { RelayClose.closeDue(ctx, gid, now()) }
        return secret
    }

    // ── Receiving ────────────────────────────────────────────────────────────

    /** Fetches and applies new messages for one group; returns how many arrived. */
    suspend fun sync(ctx: Context, gid: String): Int {
        if (!allowedFor(ctx, gid)) return 0
        flush(ctx, gid)
        val g0 = get(ctx, gid) ?: return 0
        val b = box(ctx, g0) ?: return 0
        val rt = readerTag(ctx, b)
        val (got, closed) = try { RelayApi.get(b, rt, g0.lastSeq) } catch (e: RelayApi.RelayError) {
            if (e.code == 410) markClosed(ctx, gid)
            if (e.code == 403 || e.code == 404) runCatching { RelayApi.join(b, rt) }
            return 0
        } catch (e: Exception) { return 0 }
        val me = LocalIdentity.id(ctx)
        var n = 0
        var maxSeq = g0.lastSeq
        val snapshotsFor = mutableListOf<String>()
        val rekeys = mutableListOf<JSONObject>()
        val cardsFrom = mutableSetOf<String>()
        var renameTo: String? = null
        mutex.withLock {
            var g = get(ctx, gid) ?: return 0
            for (it in got) {
                maxSeq = maxOf(maxSeq, it.seq)
                val env = RelayCrypto.open(b, it.box) ?: continue
                // Unsigned, badly signed, or `from` not the signer's id: dropped (RELAY-API "Message types v1 / signing").
                val msg = (RelaySign.open(b.mb, env) as? RelaySign.Result.Ok)?.msg ?: continue
                if (msg.optString("from") == me && msg.optString("t") != "snap") continue   // my own, applied when sent
                if (msg.optString("t") == "card") cardsFrom += msg.optString("from")      // signed: the sender is proven
                if (msg.optString("t") == "snap" && g.meta == null) msg.optString("gid").takeIf { it.isNotBlank() && it != gid }?.let { renameTo = it }
                val eff = RelayModel.apply(g, msg, me, now())
                g = eff.group ?: g
                eff.sendSnapshotFor?.let { who -> snapshotsFor += who; g = g.copy(snapFor = g.snapFor + who) }
                eff.rekey?.let { rekeys += it }
                n++
            }
            save(ctx, g.copy(lastSeq = maxSeq, closed = g.closed || closed))
        }
        if (maxSeq > g0.lastSeq) runCatching { RelayApi.ack(b, rt, maxSeq) }
        // A remaining member's card in this (newer) mailbox means they took the rekey: the old mailbox may close.
        RelayClose.onCards(ctx, gid, g0.epoch, cardsFrom)
        runCatching { RelayClose.closeDue(ctx, gid, now()) }
        renameTo?.let { rename(ctx, gid, it); return n }
        if (snapshotsFor.isNotEmpty()) get(ctx, gid)?.let { g -> send(ctx, gid, RelayModel.snapshot(g, me, now()), RelayCrypto.MAX_SNAPSHOT) }
        for (r in rekeys) takeRekey(ctx, gid, r)
        if (get(ctx, gid)?.removed == true) forget(ctx, gid)
        return n
    }

    /** A typed invite gave this phone a stand-in id; the group's real id came with its snapshot. */
    private suspend fun rename(ctx: Context, from: String, to: String) = mutex.withLock {
        val g = get(ctx, from) ?: return@withLock
        for (e in 0..g.epoch) SealedKeys.secret(ctx, from, e)?.let { SealedKeys.put(ctx, to, e, it) }
        Outbox.list(ctx, from).forEach { (_, m) -> Outbox.add(ctx, to, m) }
        Outbox.clear(ctx, from)
        LocalCrypto.delete(file(ctx, from))
        _groups.value = _groups.value - from
        SealedKeys.forget(ctx, from)
        SealedKeys.setStr(ctx, "kind:$to", g.kind)
        save(ctx, g.copy(gid = to))
    }

    private suspend fun takeRekey(ctx: Context, gid: String, r: JSONObject) {
        val me = LocalIdentity.id(ctx)
        val kid = r.optInt("kid")
        val g = get(ctx, gid) ?: return
        if (kid <= g.epoch) return
        val secret = SealedCrypto.unwrap(SealedKeys.myKeyPair(ctx).priv, r.optString("epk"), r.optString("box"), gid, kid, me, "relay/$gid/rekey/$kid") ?: return
        SealedKeys.put(ctx, gid, kid, secret)
        // An admin rekeyed: if this phone opened the old mailbox (the owner), it closes it by the same rule
        // (RELAY-API "Invite revocation"): once every other member with a verified card has a card on the new mailbox
        // (the rekeying steward already has the key), or after 7 days.
        val oldCap = RelayClose.cap(ctx, gid, g.epoch)
        val oldBox = box(ctx, g)
        if (oldCap != null && oldBox != null) {
            val waiting = g.members.filter { it != me && it != r.optString("from") && g.cards[it]?.optString("pub")?.let { p -> RelaySign.verifiedCard(it, p) } == true }.toSet()
            RelayClose.add(ctx, RelayClose.Pending(gid, g.epoch, oldBox.mb, oldBox.write, oldCap, waiting, now() + RelayClose.GRACE_MS))
        }
        val nb = RelayCrypto.box(secret, kid, g.cap)
        runCatching { RelayApi.join(nb, readerTag(ctx, nb)) }
        mutex.withLock { save(ctx, g.copy(epoch = kid, lastSeq = 0)) }
        send(ctx, gid, JSONObject().put("t", "card").put("data", g.cards[me]?.optJSONObject("data") ?: JSONObject()).put("pub", SealedKeys.myKeyPair(ctx).pub))
    }

    /** Fetches every group; used on app open and by [RelayWorker]. Returns the number of new messages from others. */
    suspend fun syncAll(ctx: Context): Int {
        load(ctx)
        runCatching { moveLegacyId(ctx) }
        var n = 0
        for (gid in _groups.value.keys.toList()) n += runCatching { sync(ctx, gid) }.getOrDefault(0)
        // Old mailboxes of groups no longer on this phone (left, or a seat): close them when due, too.
        if (allowed()) runCatching { RelayClose.closeDue(ctx, null, now()) }
        return n
    }

    /**
     * Before member ids were key hashes this phone had a random id. In each group that still lists it, the phone re-sends
     * its card with `was` = that id; the old card carries the same key, so every phone accepts the move.
     */
    suspend fun moveLegacyId(ctx: Context) {
        val old = LocalIdentity.legacyId(ctx) ?: return
        val me = LocalIdentity.id(ctx)
        for (g in _groups.value.values.toList()) {
            if (old !in g.members || me in g.members) continue
            val data = g.cards[old]?.optJSONObject("data") ?: JSONObject()
            runCatching { send(ctx, g.gid, JSONObject().put("t", "card").put("data", data).put("pub", SealedKeys.myPub(ctx)).put("was", old)) }
        }
    }

    /** Pending messages for each group, kept (sealed) until the server has them, so nothing written offline is lost. */
    object Outbox {
        private const val FILE = "hs_relay_outbox"
        private fun p(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)
        @Synchronized fun add(ctx: Context, gid: String, msg: JSONObject) {
            val a = runCatching { JSONArray(p(ctx).getString(gid, "[]")) }.getOrDefault(JSONArray())
            a.put(JSONObject().put("id", RelayCrypto.newItemId()).put("m", msg))
            p(ctx).edit().putString(gid, a.toString()).commit()
        }
        @Synchronized fun list(ctx: Context, gid: String): List<Pair<String, JSONObject>> {
            val a = runCatching { JSONArray(p(ctx).getString(gid, "[]")) }.getOrDefault(JSONArray())
            return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { it.optString("id") to (it.optJSONObject("m") ?: return@mapNotNull null) } }
        }
        @Synchronized fun remove(ctx: Context, gid: String, ids: Set<String>) {
            val a = runCatching { JSONArray(p(ctx).getString(gid, "[]")) }.getOrDefault(JSONArray())
            val keep = JSONArray(); for (i in 0 until a.length()) a.optJSONObject(i)?.let { if (it.optString("id") !in ids) keep.put(it) }
            p(ctx).edit().putString(gid, keep.toString()).commit()
        }
        @Synchronized fun clear(ctx: Context, gid: String) { p(ctx).edit().remove(gid).commit() }
        fun pendingGroups(ctx: Context): Set<String> = p(ctx).all.keys
    }
}
