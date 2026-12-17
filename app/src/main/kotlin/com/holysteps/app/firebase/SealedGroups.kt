package com.holysteps.app.firebase

import android.content.Context
import com.holysteps.app.data.PairCrypto
import com.holysteps.app.data.SealedKeys
import com.holysteps.app.data.relay.LocalGroup
import com.holysteps.app.data.relay.LocalIdentity
import com.holysteps.app.data.relay.RelayCrypto
import com.holysteps.app.data.relay.RelayGroups
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Groups, local-only (LOCAL-ONLY-CONTRACT 6). Every group feature (faith groups, family relays, Cycle Circles, Habit
 * Circles, reading groups, churches, pairs, Walk Safety circles) keeps its whole history on the phones. The server is
 * only an end-to-end encrypted relay: it holds sealed messages until every member has them, 7 days at most, and can't
 * tell what kind of group a mailbox belongs to or who is in it.
 *
 * The API is the one the screens already used, so no feature changed: [RelayGroups] does the work.
 * "uid" is this phone's random member id ([LocalIdentity]); there are no accounts.
 */
class SealedGroups(private val ctx: Context) {

    data class Group(
        val gid: String,
        val memberUids: List<String>,
        val ownerUid: String,
        val inviteCode: String,
        val keyEpoch: Int,
        val gate: Int,
        /** Null until a member's snapshot reaches this phone (right after joining). */
        val meta: JSONObject?,
        val at: Long,
        val adminUids: List<String> = emptyList(),
    ) {
        val kind: String get() = meta?.optString("kind").orEmpty()
        val name: String get() = meta?.optString("name").orEmpty()
        fun isSteward(uid: String): Boolean = stewardRule(uid, memberUids, ownerUid, adminUids)
    }

    data class Card(val uid: String, val data: JSONObject?, val pub: String, val kid: Int)
    data class Item(val id: String, val data: JSONObject, val at: Long, val ah: String?)
    data class Created(val gid: String, val code: String, val secret: String) {
        /** What the person shares by hand: CODE-SECRET. The link puts both after "#". */
        val invite: String get() = PairCrypto.invite(code, secret)
    }

    private fun now() = RelayGroups.now()

    private fun toGroup(g: LocalGroup) = Group(g.gid, g.members, g.owner, g.inviteCode, g.epoch, g.gate, g.meta, g.at, g.admins)

    /** Keeps a group fresh while a screen shows it: fetch now, then every 20 seconds. */
    private fun <T> polled(gid: String?, local: Flow<T>): Flow<T> = channelFlow {
        launch { while (true) { runCatching { if (gid != null) RelayGroups.sync(ctx, gid) else RelayGroups.syncAll(ctx) }; delay(20_000) } }
        local.distinctUntilChanged().collect { send(it) }
        awaitClose { }
    }

    private fun local(gid: String): Flow<LocalGroup?> { RelayGroups.load(ctx); return RelayGroups.groups.map { it[gid]?.live(now()) } }

    // ── Reading ──────────────────────────────────────────────────────────────

    suspend fun read(gid: String): Group? = RelayGroups.get(ctx, gid)?.let(::toGroup)

    fun observe(gid: String): Flow<Group?> = polled(gid, local(gid).map { it?.let(::toGroup) })

    /** Every group of the feature [kind] this phone is in (groups still waiting for their snapshot are kept, with no meta). */
    fun observeMine(uid: String, kind: String): Flow<List<Group>> {
        RelayGroups.load(ctx)
        return polled(null, RelayGroups.groups.map { m -> m.values.filter { it.kind == kind && !it.removed }.sortedByDescending { it.at }.map(::toGroup) })
    }

    private fun cards(g: LocalGroup?): Map<String, Card> = g?.cards.orEmpty().filterKeys { it in g!!.members }.mapValues { (uid, c) ->
        Card(uid, c.optJSONObject("data"), c.optString("pub"), c.optInt("kid", 0))
    }

    fun observeMembers(gid: String): Flow<Map<String, Card>> = polled(gid, local(gid).map { cards(it) })
    suspend fun readMembers(gid: String): Map<String, Card> = cards(RelayGroups.get(ctx, gid))

    private fun items(g: LocalGroup?, channel: String, limit: Long): List<Item> =
        g?.live(now())?.items.orEmpty().filterValues { it.optString("ch") == channel }
            .map { (id, v) -> Item(id, normalize(v.optJSONObject("data") ?: JSONObject()), v.optLong("at"), if (v.optBoolean("mine")) "me" else v.optString("from")) }
            .sortedByDescending { it.data.optLong("ot", it.at) }.take(limit.toInt())

    /** Items of one channel, newest first. The phone keeps them; the server only passed them along. */
    fun observeItems(gid: String, channel: String, limit: Long = 100): Flow<List<Item>> = polled(gid, local(gid).map { items(it, channel, limit) })

    private fun stateOf(g: LocalGroup?): Map<String, JSONObject> = g?.live(now())?.state.orEmpty().mapValues { it.value.optJSONObject("data") ?: JSONObject() }

    fun observeState(gid: String): Flow<Map<String, JSONObject>> = polled(gid, local(gid).map { stateOf(it) })
    suspend fun readState(gid: String): Map<String, JSONObject> = stateOf(RelayGroups.get(ctx, gid))

    fun tag(gid: String, vararg labels: String): String? = com.holysteps.app.data.SealedCrypto.tag(SealedKeys.seed(ctx, gid) ?: gid, gid, *labels)

    // ── Creating, joining, leaving ───────────────────────────────────────────

    /** A new group made on this phone. [gate] is the paywall hint (0 free, 1 any plan, 2 Faith plan). */
    suspend fun create(uid: String, kind: String, prefix: String, meta: JSONObject, card: JSONObject, gate: Int,
                       gid: String? = null, secretIn: String? = null, codeIn: String? = null): Created {
        val code = codeIn ?: generateInviteCode(prefix)
        val (g, secret) = RelayGroups.create(ctx, kind, code, meta, card, gate, capFor(kind), secretIn, gid)
        SealedKeys.setStr(ctx, "kind:${g.gid}", kind)
        return Created(g.gid, code, secret)
    }

    /** Writes (or refreshes) this member's own card. */
    suspend fun writeCard(gid: String, uid: String, card: JSONObject) {
        RelayGroups.send(ctx, gid, JSONObject().put("t", "card").put("data", card).put("pub", SealedKeys.myKeyPair(ctx).pub))
    }

    /** The invite a person typed or scanned: (code, secret, gid or null, epoch or null). */
    data class Invite(val code: String, val secret: String, val gid: String?, val epoch: Int?)

    /**
     * No mailbox answers to a well-formed invite: it was closed after someone was removed (the group moved to a new
     * invite) or never existed. Shown as "That invite no longer works. Ask the group for a new one."
     */
    class InviteGone : Exception("invite_gone") {
        companion object { const val MESSAGE = "That invite no longer works. Ask the group for a new one." }
    }

    /**
     * Joins with [invite]. Returns the gid, or null when no group answers to that invite (with [goneAsError], throws
     * [InviteGone] instead, so the screen can say the invite no longer works).
     */
    suspend fun join(uid: String, invite: Invite, card: JSONObject, kind: String, inviteDoc: Boolean = true, goneAsError: Boolean = false): String? {
        val gid = RelayGroups.join(ctx, invite.secret, invite.code, kind, card, invite.gid, invite.epoch, capFor(kind))
            ?: if (goneAsError && RelayGroups.allowed()) throw InviteGone() else return null
        SealedKeys.setStr(ctx, "kind:$gid", kind)
        val g = RelayGroups.get(ctx, gid)
        // A snapshot that says this is another kind of group: step back out.
        if (g?.meta != null && g.kind != kind) { RelayGroups.leave(ctx, gid); return null }
        return gid
    }

    /** Opening a group fetches what's new. */
    suspend fun touch(gid: String) { runCatching { RelayGroups.sync(ctx, gid) } }

    suspend fun leave(gid: String, uid: String) = RelayGroups.leave(ctx, gid)

    /** The steward removes [member]; the key changes right away, so they can't read anything new. Returns the new invite. */
    suspend fun remove(gid: String, member: String, me: String, codeIn: String? = null): String? {
        val secret = RelayGroups.rekey(ctx, gid, removing = member) ?: return null
        return newInvite(gid, secret, codeIn)
    }

    /** A new key for the group (and so a new invite). */
    suspend fun rotate(gid: String, me: String, codeIn: String? = null): String? {
        val secret = RelayGroups.rekey(ctx, gid) ?: return null
        return newInvite(gid, secret, codeIn)
    }

    private fun newInvite(gid: String, secret: String, codeIn: String?): String {
        val g = RelayGroups.get(ctx, gid)
        val code = codeIn ?: generateInviteCode(g?.inviteCode?.substringBefore('-')?.ifBlank { "GROUP" } ?: "GROUP")
        g?.let { RelayGroups.save(ctx, it.copy(inviteCode = code)) }
        return PairCrypto.invite(code, secret)
    }

    /** Keys now arrive inside the mailbox (rekey messages); kept for callers. */
    suspend fun pickUpKeys(gid: String, me: String) { touch(gid) }
    suspend fun serveWaiting(gid: String, me: String) { touch(gid) }

    /** Changes the meta (rename, mission, habit...): a steward's change reaches everyone. */
    suspend fun updateMeta(gid: String, change: (JSONObject) -> Unit) {
        val g = RelayGroups.get(ctx, gid) ?: return
        val meta = JSONObject((g.meta ?: return).toString())
        change(meta)
        RelayGroups.send(ctx, gid, JSONObject().put("t", "meta").put("meta", meta).put("owner", g.owner)
            .put("admins", org.json.JSONArray(g.admins)))
    }

    /** Sets who leads the group (owner only). */
    suspend fun setAdmins(gid: String, admins: List<String>) {
        val g = RelayGroups.get(ctx, gid) ?: return
        RelayGroups.send(ctx, gid, JSONObject().put("t", "meta").put("meta", g.meta ?: JSONObject()).put("owner", g.owner)
            .put("admins", org.json.JSONArray(admins)))
    }

    // ── Items and state ──────────────────────────────────────────────────────

    /** Appends an item to [channel]. [id] fixes the item id (e.g. one check-in a day). */
    suspend fun addItem(gid: String, channel: String, data: JSONObject, ttlDays: Double, authorToken: Boolean = true, id: String? = null): String? {
        RelayGroups.get(ctx, gid) ?: return null
        val itemId = id ?: RelayCrypto.newItemId().take(20)
        withFrom(data)
        val exp = now() + (ttlDays.coerceIn(0.05, 399.0) * 86_400_000L).toLong()
        RelayGroups.send(ctx, gid, JSONObject().put("t", "post").put("id", itemId).put("ch", channel).put("data", data).put("exp", exp))
        return itemId
    }

    /** Whether this phone wrote [item]. */
    fun isMine(gid: String, item: Item): Boolean = item.ah == "me"

    /** Deletes an item: as its author, or as the group's steward. */
    suspend fun deleteItem(gid: String, itemId: String) {
        RelayGroups.send(ctx, gid, JSONObject().put("t", "tomb").put("id", itemId))
    }

    suspend fun setState(gid: String, sid: String, data: JSONObject, ttlDays: Double) {
        val exp = now() + (ttlDays.coerceIn(0.05, 399.0) * 86_400_000L).toLong()
        RelayGroups.send(ctx, gid, JSONObject().put("t", "state").put("sid", sid).put("data", data).put("exp", exp))
    }

    suspend fun deleteState(gid: String, sid: String) { RelayGroups.send(ctx, gid, JSONObject().put("t", "unstate").put("sid", sid)) }

    /** Old Firestore groups were brought onto this phone by the one-time move (LocalOnlyMigration); nothing to do here. */
    suspend fun moveLegacy(col: String, id: String, uid: String, kind: String, prefix: String, gate: Int, ownerUid: String,
                           build: () -> Pair<JSONObject, JSONObject>): String? = SealedKeys.str(ctx, "moved:$col/$id")

    suspend fun refreshPointer(gid: String) = Unit

    suspend fun copyLegacyItem(gid: String, channel: String, legacyId: String, data: JSONObject, originalAt: Long, ttlDays: Double, mine: Boolean) {
        val flag = "copied:$gid/$legacyId"
        if (SealedKeys.flag(ctx, flag)) return
        runCatching { addItem(gid, channel, data.put("ot", originalAt), ttlDays, authorToken = mine, id = "m" + legacyId.take(19)) }.onSuccess { SealedKeys.setFlag(ctx, flag) }
    }

    /** The relay box for a group (live rooms, reports). */
    fun relayBox(gid: String): RelayCrypto.Box? = RelayGroups.get(ctx, gid)?.let { RelayGroups.box(ctx, it) }

    fun me(): String = LocalIdentity.id(ctx)

    companion object {
        const val POINTER_DAYS = 120.0
        val LEGACY_COLS = setOf("faithLeagues", "familyRelays", "cycleCircles", "habitCircles", "readingGroups", "churches")

        /** Group sizes (contract 6.3): groups 50, churches 200, pairs 2. */
        fun capFor(kind: String): Int = when (kind) { "church" -> 200; "partner", "pair", "duel" -> 2; else -> 50 }

        private const val ALPHA = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        /** A display code (PREFIX-XXXXXXXXXX). It finds nothing by itself: the secret after it is the invite. */
        fun generateInviteCode(prefix: String): String {
            val r = java.security.SecureRandom()
            return prefix + "-" + (1..10).map { ALPHA[r.nextInt(ALPHA.length)] }.joinToString("")
        }

        /** Pure rule (tested). */
        fun stewardRule(uid: String, members: List<String>, owner: String, admins: List<String>): Boolean =
            uid in members && (uid == owner || uid in admins || owner !in members)

        private val NAME_KEYS = listOf("name", "displayName", "authorName", "fromName")
        private val UID_KEYS = listOf("from", "uid", "authorUid", "fromUid")

        /** Both apps' spellings of who wrote it (iPhone: from/name), so either app reads the other's boxes. */
        fun normalize(o: JSONObject): JSONObject {
            val uid = UID_KEYS.firstNotNullOfOrNull { k -> o.optString(k).takeIf { it.isNotBlank() } }
            val name = NAME_KEYS.firstNotNullOfOrNull { k -> o.optString(k).takeIf { it.isNotBlank() } }
            if (uid != null && !o.has("pseudonym")) UID_KEYS.forEach { if (!o.has(it)) o.put(it, uid) }
            if (name != null) NAME_KEYS.forEach { if (!o.has(it)) o.put(it, name) }
            return o
        }

        fun withFrom(o: JSONObject): JSONObject {
            if (o.has("pseudonym")) return o
            if (!o.has("from")) (o.optString("uid").ifBlank { o.optString("authorUid").ifBlank { o.optString("fromUid") } }).takeIf { it.isNotBlank() }?.let { o.put("from", it) }
            if (!o.has("name")) (o.optString("displayName").ifBlank { o.optString("authorName").ifBlank { o.optString("fromName") } }).takeIf { it.isNotBlank() }?.let { o.put("name", it) }
            return o
        }

        /** A church's group id: from the church and the secret, so only someone with the invite finds it. */
        fun churchGid(churchId: String, secret: String): String =
            com.holysteps.app.data.Vault.hex(com.holysteps.app.data.Vault.hmac(com.holysteps.app.data.Vault.sha256(secret.toByteArray()), "church|$churchId")).take(20)

        /** Reads CODE-SECRET or a link (…#c=CODE&k=SECRET&g=GID&e=EPOCH). Null when there's no secret. */
        fun parseInvite(input: String, prefix: String): Invite? {
            val t = input.trim()
            val link = com.holysteps.app.data.InviteLinks.parseSealed(t)
            if (link != null && link.secret.isNotEmpty()) {
                val pair = PairCrypto.split(link.code + "-" + link.secret, prefix) ?: return null
                return Invite(pair.first, pair.second, link.gid, link.epoch)
            }
            val code = link?.code ?: t
            val pair = PairCrypto.split(code, prefix) ?: return null
            return Invite(pair.first, pair.second, null, null)
        }
    }
}
