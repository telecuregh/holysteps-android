package com.holysteps.app.firebase

import android.content.Context
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.holysteps.app.data.PairCrypto
import com.holysteps.app.data.PlanClock
import com.holysteps.app.data.SealedCrypto
import com.holysteps.app.data.SealedKeys
import com.holysteps.app.data.generateInviteCode
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

/**
 * Sealed groups (subpoena-free, CONTRACT.md 2.1-2.4): one Firestore collection `sg` for every group feature. Firestore
 * keeps member uids (for access), the invite code, the key epoch and ciphertext with an expiry (`exp`, a TTL field).
 * Names, what was written, and even what kind of group it is are sealed on the phones with a key that travels only in
 * the invite (the part after "#" in the link, or the typed CODE-SECRET), so neither HolySteps nor Google can read them.
 *
 * Every feature's repository calls go through here; [SealedCrypto] does the cryptography and [SealedKeys] keeps the keys.
 */
class SealedGroups(private val db: FirebaseFirestore, private val ctx: Context) {

    data class Group(
        val gid: String,
        val memberUids: List<String>,
        val ownerUid: String,
        val inviteCode: String,
        val keyEpoch: Int,
        val gate: Int,
        /** Null when this phone has no key for the group's current epoch yet (waiting for a keyring entry). */
        val meta: JSONObject?,
        val at: Long,
        val adminUids: List<String> = emptyList(),
    ) {
        val kind: String get() = meta?.optString("kind").orEmpty()
        val name: String get() = meta?.optString("name").orEmpty()
        /** Who may hand out keys (keyring): the owner, an admin, or anyone once the owner has gone (firestore.rules). */
        fun isSteward(uid: String): Boolean = stewardRule(uid, memberUids, ownerUid, adminUids)
    }

    data class Card(val uid: String, val data: JSONObject?, val pub: String, val kid: Int)
    data class Item(val id: String, val data: JSONObject, val at: Long, val ah: String?)
    data class Created(val gid: String, val code: String, val secret: String) {
        /** What the person shares by hand: CODE-SECRET. The link puts both after "#". */
        val invite: String get() = PairCrypto.invite(code, secret)
    }

    private fun sg(gid: String) = db.collection("sg").document(gid)
    private fun now() = runCatching { PlanClock.now() }.getOrDefault(System.currentTimeMillis())

    /** A TTL time [days] ahead, with an hour of slack for a phone clock that runs a little fast. */
    fun exp(days: Double): Timestamp {
        val ms = now() + (days * 86_400_000L).toLong() - 3_600_000L
        return Timestamp(java.util.Date(ms.coerceAtLeast(now() + 60_000L)))
    }

    private fun key(gid: String, kid: Int) = SealedKeys.key(ctx, gid, kid)
    private fun seed(gid: String) = SealedKeys.seed(ctx, gid)
    fun tag(gid: String, vararg labels: String): String? = seed(gid)?.let { SealedCrypto.tag(it, gid, *labels) }

    // ── Reading ──────────────────────────────────────────────────────────────

    fun parse(d: DocumentSnapshot): Group? {
        if (!d.exists() || (d.getLong("v") ?: 0L) != 2L) return null
        @Suppress("UNCHECKED_CAST") val members = (d.get("memberUids") as? List<String>).orEmpty()
        val epoch = (d.getLong("keyEpoch") ?: 0L).toInt()
        @Suppress("UNCHECKED_CAST") val m = d.get("meta") as? Map<String, Any?>
        val mkid = (m?.get("kid") as? Number)?.toInt() ?: epoch
        val meta = key(d.id, mkid)?.let { SealedCrypto.open(it, m?.get("box") as? String, "sg/${d.id}#meta") }
        meta?.optString("tagSeed")?.takeIf { it.isNotBlank() }?.let { SealedKeys.setSeed(ctx, d.id, it) }
        @Suppress("UNCHECKED_CAST") val admins = (d.get("adminUids") as? List<String>).orEmpty()
        return Group(d.id, members, d.getString("ownerUid").orEmpty(), d.getString("inviteCode").orEmpty(), epoch,
            (d.getLong("gate") ?: 0L).toInt(), meta, d.getLong("at") ?: 0L, admins)
    }

    suspend fun read(gid: String): Group? = runCatching { parse(sg(gid).get().await()) }.getOrNull()

    fun observe(gid: String): Flow<Group?> = callbackFlow {
        val reg = sg(gid).addSnapshotListener { s, e ->
            if (e != null) { trySend(null); return@addSnapshotListener }
            trySend(s?.let { runCatching { parse(it) }.getOrNull() })
        }
        awaitClose { reg.remove() }
    }

    /** Every sealed group this account is in, of the feature [kind] (groups this phone can't open yet are kept, with no meta). */
    fun observeMine(uid: String, kind: String): Flow<List<Group>> = callbackFlow {
        val reg = db.collection("sg").whereArrayContains("memberUids", uid).addSnapshotListener { s, e ->
            if (e != null) { Log.w(TAG, "observeMine", e); trySend(emptyList()); return@addSnapshotListener }
            val list = s?.documents.orEmpty().mapNotNull { d -> runCatching { parse(d) }.getOrNull() }
                .filter { it.kind == kind || (it.meta == null && SealedKeys.str(ctx, "kind:${it.gid}") == kind) }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeMembers(gid: String): Flow<Map<String, Card>> = callbackFlow {
        val reg = sg(gid).collection("members").addSnapshotListener { s, e ->
            if (e != null) { trySend(emptyMap()); return@addSnapshotListener }
            trySend(s?.documents.orEmpty().associate { d -> d.id to card(gid, d) })
        }
        awaitClose { reg.remove() }
    }

    suspend fun readMembers(gid: String): Map<String, Card> =
        runCatching { sg(gid).collection("members").get().await().documents.associate { d -> d.id to card(gid, d) } }.getOrDefault(emptyMap())

    private fun card(gid: String, d: DocumentSnapshot): Card {
        val kid = (d.getLong("kid") ?: -1L).toInt()
        val data = if (kid >= 0) key(gid, kid)?.let { SealedCrypto.open(it, d.getString("box"), "sg/$gid/members/${d.id}") } else null
        return Card(d.id, data, d.getString("pub").orEmpty(), kid)
    }

    private fun openItem(gid: String, d: DocumentSnapshot, coll: String): Item? {
        val exp = d.getTimestamp("exp")
        if (exp != null && exp.toDate().time < now()) return null   // TTL deletion can lag; expired is gone
        val kid = (d.getLong("kid") ?: return null).toInt()
        val data = key(gid, kid)?.let { SealedCrypto.open(it, d.getString("box"), "sg/$gid/$coll/${d.id}") } ?: return null
        return Item(d.id, normalize(data), d.getLong("at") ?: 0L, d.getString("ah"))
    }

    /** Items of one channel, newest first. Items this phone can't open (another epoch it never had) are left out. */
    fun observeItems(gid: String, channel: String, limit: Long = 100): Flow<List<Item>> = callbackFlow {
        val ch = tag(gid, channel)
        if (ch == null) { trySend(emptyList()); awaitClose { }; return@callbackFlow }
        val reg = sg(gid).collection("items").whereEqualTo("ch", ch).orderBy("at", Query.Direction.DESCENDING).limit(limit)
            .addSnapshotListener { s, e ->
                if (e != null) { Log.w(TAG, "observeItems", e); trySend(emptyList()); return@addSnapshotListener }
                trySend(s?.documents.orEmpty().mapNotNull { runCatching { openItem(gid, it, "items") }.getOrNull() }
                    .sortedByDescending { it.data.optLong("ot", it.at) })
            }
        awaitClose { reg.remove() }
    }

    /** All state docs of the group (small: a few per member), by state id. */
    fun observeState(gid: String): Flow<Map<String, JSONObject>> = callbackFlow {
        val reg = sg(gid).collection("state").addSnapshotListener { s, e ->
            if (e != null) { trySend(emptyMap()); return@addSnapshotListener }
            trySend(s?.documents.orEmpty().mapNotNull { d -> runCatching { openItem(gid, d, "state") }.getOrNull()?.let { d.id to it.data } }.toMap())
        }
        awaitClose { reg.remove() }
    }

    suspend fun readState(gid: String): Map<String, JSONObject> = runCatching {
        sg(gid).collection("state").get().await().documents.mapNotNull { d -> openItem(gid, d, "state")?.let { d.id to it.data } }.toMap()
    }.getOrDefault(emptyMap())

    // ── Creating, joining, leaving ───────────────────────────────────────────

    /**
     * A new sealed group made on this phone: [meta] (name, mission, habit...) is sealed with a fresh key. [gate] is the
     * paywall hint (0 free, 1 any plan, 2 Faith plan). [card] is this member's own sealed card (name...).
     */
    suspend fun create(uid: String, kind: String, prefix: String, meta: JSONObject, card: JSONObject, gate: Int,
                       gid: String? = null, secretIn: String? = null, codeIn: String? = null): Created {
        val secret = secretIn ?: PairCrypto.newSecret()
        val ref = if (gid != null) sg(gid) else db.collection("sg").document()
        val id = ref.id
        val tagSeed = PairCrypto.newSecret()
        // A church's sealed side shares the church's own invite code (its inviteCodes entry points at the church).
        val register = codeIn == null
        val code = codeIn ?: generateInviteCode(prefix)
        SealedKeys.put(ctx, id, 0, secret, tagSeed)
        SealedKeys.setStr(ctx, "kind:$id", kind)
        val k = SealedCrypto.groupKey(secret, id, 0)
        val m = JSONObject(meta.toString()).put("kind", kind).put("tagSeed", tagSeed)
        val t = now()
        val me = SealedKeys.myKeyPair(ctx)
        try { db.batch()
            .set(ref, mapOf(
                "v" to 2, "memberUids" to listOf(uid), "ownerUid" to uid, "inviteCode" to code, "gate" to gate, "keyEpoch" to 0,
                "meta" to mapOf("v" to 2, "kid" to 0, "box" to SealedCrypto.seal(k, m, "sg/$id#meta")), "at" to t, "exp" to exp(400.0),
            ))
            .set(ref.collection("members").document(uid), cardFields(id, uid, 0, k, card, me.pub, t))
            .also { b -> if (register) b.set(db.collection("inviteCodes").document(code), inviteFields(id, t)) }
            .commit().await()
        } catch (e: Exception) { SealedKeys.forget(ctx, id); SealedKeys.setStr(ctx, "kind:$id", null); throw e }
        return Created(id, code, secret)
    }

    private fun inviteFields(gid: String, t: Long) = mapOf("type" to "sg", "targetId" to gid, "createdAt" to t, "exp" to exp(30.0))

    private fun cardFields(gid: String, uid: String, kid: Int, k: ByteArray?, card: JSONObject?, pub: String, t: Long): Map<String, Any> {
        val base = mutableMapOf<String, Any>("v" to 2, "pub" to pub, "at" to t, "exp" to exp(400.0))
        if (k != null && card != null) { base["kid"] = kid; base["box"] = SealedCrypto.seal(k, card, "sg/$gid/members/$uid") }
        return base
    }

    /** Writes (or refreshes) this member's own sealed card. */
    suspend fun writeCard(gid: String, uid: String, card: JSONObject) {
        val g = read(gid) ?: return
        val k = key(gid, g.keyEpoch)
        sg(gid).collection("members").document(uid).set(cardFields(gid, uid, g.keyEpoch, k, card, SealedKeys.myKeyPair(ctx).pub, now())).await()
    }

    /** The invite a person typed or scanned: (code, secret, gid or null, epoch or null). */
    data class Invite(val code: String, val secret: String, val gid: String?, val epoch: Int?)

    /**
     * Joins with [invite]. Returns the gid, or null when the code doesn't lead to a sealed group or the secret doesn't open
     * it (then the join is undone, so nobody ends up in a group they can't read).
     */
    suspend fun join(uid: String, invite: Invite, card: JSONObject, kind: String, inviteDoc: Boolean = true): String? {
        val gid = if (inviteDoc) {
            val inv = db.collection("inviteCodes").document(invite.code).get().await()
            if (!inv.exists() || inv.getString("type") != "sg") return null
            inv.getString("targetId")?.takeIf { invite.gid == null || it == invite.gid } ?: return null
        } else invite.gid ?: return null
        val t = now()
        sg(gid).update(mapOf("memberUids" to FieldValue.arrayUnion(uid), "joinCode" to invite.code, "at" to t, "exp" to exp(400.0))).await()
        val snap = sg(gid).get().await()
        val epoch = invite.epoch ?: (snap.getLong("keyEpoch") ?: 0L).toInt()
        SealedKeys.put(ctx, gid, epoch, invite.secret)
        val g = parse(snap)
        if (g?.meta == null || g.kind != kind) {
            // The wrong secret, or not this kind of group: step back out.
            runCatching { sg(gid).update(mapOf("memberUids" to FieldValue.arrayRemove(uid), "at" to now())).await() }
            SealedKeys.forget(ctx, gid)
            return null
        }
        SealedKeys.setStr(ctx, "kind:$gid", kind)
        writeCard(gid, uid, card)
        return gid
    }

    /**
     * Pushes the group's expiry forward (opening it keeps it alive), at most once a day per group. A group moved from an
     * old one also refreshes its sgMove pointer (exp and the current code), so the pointer never runs out while the group
     * is used and a church's sealed side never splits in two (review fix, Dec 9).
     */
    suspend fun touch(gid: String) {
        val k = "touch:$gid"; val today = (now() / 86_400_000L).toString()
        if (SealedKeys.str(ctx, k) == today) return
        runCatching { sg(gid).update(mapOf("at" to now(), "exp" to exp(400.0))).await(); SealedKeys.setStr(ctx, k, today) }
        runCatching { refreshPointer(gid) }
        // An invite code lives 30 days (TTL); while the group is used, its code is put back once it has gone.
        runCatching {
            val code = read(gid)?.inviteCode?.takeIf { it.isNotBlank() } ?: return@runCatching
            val ref = db.collection("inviteCodes").document(code)
            if (SealedKeys.str(ctx, "kind:$gid") != "church" && !ref.get().await().exists()) ref.set(inviteFields(gid, now())).await()
        }
    }

    /** Leaves; an owner hands the group to someone still in it. The last one out deletes it. Then the key is rotated
     *  by whoever remains ([rotateIfNeeded] on their phones). */
    suspend fun leave(gid: String, uid: String) {
        val g = read(gid) ?: return
        runCatching { sg(gid).collection("members").document(uid).delete().await() }
        when {
            g.memberUids == listOf(uid) -> runCatching { sg(gid).delete().await() }
            uid == g.ownerUid -> {
                val next = g.memberUids.firstOrNull { it != uid } ?: return
                sg(gid).update(mapOf("memberUids" to FieldValue.arrayRemove(uid), "ownerUid" to next, "at" to now(), "exp" to exp(400.0))).await()
            }
            else -> sg(gid).update(mapOf("memberUids" to FieldValue.arrayRemove(uid), "at" to now(), "exp" to exp(400.0))).await()
        }
        SealedKeys.forget(ctx, gid)
    }

    /** The owner removes [member]; the key is rotated right away, so they can't read anything new. Returns the new invite. */
    suspend fun remove(gid: String, member: String, me: String, codeIn: String? = null): String? {
        sg(gid).update(mapOf("memberUids" to FieldValue.arrayRemove(member), "at" to now(), "exp" to exp(400.0))).await()
        runCatching { sg(gid).collection("members").document(member).delete().await() }
        return rotate(gid, me, codeIn)
    }

    /**
     * Key rotation (CONTRACT.md 2.3 step 4): a new secret for the next epoch, meta sealed under it, a new invite code, and
     * the new secret wrapped to every remaining member's public key. Returns the new CODE-SECRET invite.
     */
    suspend fun rotate(gid: String, me: String, codeIn: String? = null): String? {
        val g = read(gid) ?: return null
        val meta = g.meta ?: return null
        val kid = g.keyEpoch + 1
        val secret = PairCrypto.newSecret()
        val k = SealedCrypto.groupKey(secret, gid, kid)
        val register = codeIn == null
        val code = codeIn ?: generateInviteCode(g.inviteCode.substringBefore('-').ifBlank { "GROUP" })
        val cards = readMembers(gid)
        val t = now()
        val batch = db.batch()
        batch.update(sg(gid), mapOf("keyEpoch" to kid, "meta" to mapOf("v" to 2, "kid" to kid, "box" to SealedCrypto.seal(k, meta, "sg/$gid#meta")),
            "inviteCode" to code, "at" to t, "exp" to exp(400.0)))
        if (register) batch.set(db.collection("inviteCodes").document(code), inviteFields(gid, t))
        for (m in g.memberUids) {
            if (m == me) continue
            val pub = cards[m]?.pub?.takeIf { it.length == 88 } ?: continue
            val path = "sg/$gid/keyring/${kid}_$m"
            val w = SealedCrypto.wrap(secret, pub, gid, kid, m, path) ?: continue
            batch.set(sg(gid).collection("keyring").document("${kid}_$m"),
                mapOf("v" to 2, "kid" to kid, "to" to m, "epk" to w.first, "box" to w.second, "at" to t, "exp" to exp(30.0)))
        }
        batch.commit().await()
        SealedKeys.put(ctx, gid, kid, secret)
        // A group moved from an old one: its sgMove pointer carries the new code, so late movers can still join (as iPhone).
        meta.optJSONObject("legacy")?.let { l ->
            val col = l.optString("col"); val lid = l.optString("id")
            if (col.isNotBlank() && lid.isNotBlank())
                runCatching { db.collection("sgMove").document(col).collection("groups").document(lid).update(mapOf("code" to code, "at" to now(), "exp" to exp(POINTER_DAYS))).await() }
        }
        // My own card under the new key.
        cards[me]?.data?.let { runCatching { writeCard(gid, me, it) } }
        return PairCrypto.invite(code, secret)
    }

    /** Picks up keys wrapped for this phone (after a rotation, or after moving from an old group), then deletes them. */
    suspend fun pickUpKeys(gid: String, me: String) {
        val my = SealedKeys.myKeyPair(ctx)
        val docs = runCatching { sg(gid).collection("keyring").whereEqualTo("to", me).get().await().documents }.getOrDefault(emptyList())
        for (d in docs) {
            val kid = (d.getLong("kid") ?: continue).toInt()
            val s = SealedCrypto.unwrap(my.priv, d.getString("epk").orEmpty(), d.getString("box").orEmpty(), gid, kid, me, "sg/$gid/keyring/${d.id}")
            if (s != null) {
                SealedKeys.put(ctx, gid, kid, s)
                runCatching { d.reference.delete().await() }
            }
        }
    }

    /**
     * A member who holds the current key lets in members who are waiting for it: their card has a public key but no
     * sealed part (they came over from an old group, or rejoined with an old app's card). Each gets a keyring entry.
     */
    suspend fun serveWaiting(gid: String, me: String) {
        val g = read(gid) ?: return
        // Only the steward hands out keys (firestore.rules keyring); the others wait for them.
        if (!g.isSteward(me)) return
        val secret = SealedKeys.secret(ctx, gid, g.keyEpoch) ?: return
        val cards = readMembers(gid)
        // A moved group lets in only members of the old group (CONTRACT.md 5 step 3): holding the code alone isn't enough.
        val legacy = movedFrom(g)
        val oldMembers: Set<String>? = legacy?.let { (col, id) ->
            runCatching { @Suppress("UNCHECKED_CAST") (db.collection(col).document(id).get().await().get("memberUids") as? List<String>).orEmpty().toSet() }.getOrNull()
        }
        for ((uid, c) in cards) {
            if (uid == me || uid !in g.memberUids || c.pub.length != 88) continue
            if (c.kid >= g.keyEpoch && c.data != null) continue
            if (legacy != null && (oldMembers == null || uid !in oldMembers)) continue
            val id = "${g.keyEpoch}_$uid"
            val path = "sg/$gid/keyring/$id"
            val ref = sg(gid).collection("keyring").document(id)
            if (runCatching { ref.get().await().exists() }.getOrDefault(true)) continue
            val w = SealedCrypto.wrap(secret, c.pub, gid, g.keyEpoch, uid, path) ?: continue
            runCatching { ref.set(mapOf("v" to 2, "kid" to g.keyEpoch, "to" to uid, "epk" to w.first, "box" to w.second, "at" to now(), "exp" to exp(30.0))).await() }
        }
    }

    /** Re-seals meta under the current key with [change] applied (rename, mission, habit...). */
    suspend fun updateMeta(gid: String, change: (JSONObject) -> Unit) {
        val g = read(gid) ?: return
        val meta = g.meta ?: return
        val k = key(gid, g.keyEpoch) ?: return
        change(meta)
        sg(gid).update(mapOf("meta" to mapOf("v" to 2, "kid" to g.keyEpoch, "box" to SealedCrypto.seal(k, meta, "sg/$gid#meta")), "at" to now(), "exp" to exp(400.0))).await()
    }

    // ── Items and state ──────────────────────────────────────────────────────

    /**
     * Appends a sealed item to [channel]. With [authorToken] a random token made here (and kept only here) lets this
     * phone delete it later; the doc stores only its hash. [id] fixes the item id (e.g. one check-in a day).
     */
    suspend fun addItem(gid: String, channel: String, data: JSONObject, ttlDays: Double, authorToken: Boolean = true, id: String? = null): String? {
        val g = read(gid) ?: return null
        val k = key(gid, g.keyEpoch) ?: return null
        val ch = tag(gid, channel) ?: return null
        val ref = if (id != null) sg(gid).collection("items").document(id) else sg(gid).collection("items").document()
        val path = "sg/$gid/items/${ref.id}"
        withFrom(data)
        val fields = mutableMapOf<String, Any>("v" to 2, "kid" to g.keyEpoch, "ch" to ch, "box" to SealedCrypto.seal(k, data, path),
            "at" to now(), "exp" to exp(ttlDays.coerceIn(0.05, 399.0)))
        if (authorToken) fields["ah"] = SealedCrypto.authorHash(SealedKeys.newAuthorToken(ctx, path))
        ref.set(fields).await()
        return ref.id
    }

    /** Whether this phone wrote [item] (it holds the token whose hash is on it). */
    fun isMine(gid: String, item: Item): Boolean =
        item.ah != null && SealedKeys.token(ctx, "sg/$gid/items/${item.id}")?.let { SealedCrypto.authorHash(it) == item.ah } == true

    /** Deletes an item: as its author (token proof, same batch), or as the group's owner. */
    suspend fun deleteItem(gid: String, itemId: String) {
        val path = "sg/$gid/items/$itemId"
        val token = SealedKeys.token(ctx, path)
        val ref = sg(gid).collection("items").document(itemId)
        if (token != null) {
            val ok = runCatching { db.batch().set(sg(gid).collection("proofs").document(itemId), mapOf("t" to token)).delete(ref).commit().await() }.isSuccess
            if (ok) { SealedKeys.forgetToken(ctx, path); return }
        }
        ref.delete().await()   // the owner (rules) or an expired item
        SealedKeys.forgetToken(ctx, path)
    }

    suspend fun setState(gid: String, sid: String, data: JSONObject, ttlDays: Double) {
        val g = read(gid) ?: return
        val k = key(gid, g.keyEpoch) ?: return
        sg(gid).collection("state").document(sid).set(mapOf("v" to 2, "kid" to g.keyEpoch,
            "box" to SealedCrypto.seal(k, data, "sg/$gid/state/$sid"), "at" to now(), "exp" to exp(ttlDays.coerceIn(0.05, 399.0)))).await()
    }

    suspend fun deleteState(gid: String, sid: String) { sg(gid).collection("state").document(sid).delete().await() }

    // ── Moving an old group over (CONTRACT.md 5) ─────────────────────────────

    /**
     * The sealed group that replaces the old group [col]/[id], made or joined from this phone. Returns the gid (with the
     * key on this phone), or the gid while this phone waits for the key (another member must let it in), or null when it
     * can't be moved now (offline). [build] makes the meta and this member's card from the old doc.
     */
    suspend fun moveLegacy(col: String, id: String, uid: String, kind: String, prefix: String, gate: Int, ownerUid: String,
                           build: () -> Pair<JSONObject, JSONObject>): String? {
        val known = SealedKeys.str(ctx, "moved:$col/$id")
        known?.let { gid -> if (SealedKeys.hasAny(ctx, gid)) { SealedKeys.setStr(ctx, "movedFrom:$gid", "$col/$id"); return gid } }
        val ptrRef = db.collection("sgMove").document(col).collection("groups").document(id)
        val ptr = runCatching { ptrRef.get().await() }.getOrElse { return null }
        if (!ptr.exists() && known != null) {
            // The pointer ran out (TTL) but this phone already knows the sealed group: point at it again rather than
            // making a second one (which would split the group).
            val g = read(known)
            if (g != null && uid in g.memberUids) {
                if (runCatching { ptrRef.set(mapOf("to" to known, "code" to g.inviteCode, "at" to now(), "exp" to exp(POINTER_DAYS))).await() }.isSuccess) {
                    pickUpKeys(known, uid)
                    return known
                }
            }
        }
        if (!ptr.exists()) {
            val (meta, card) = build()
            val m = meta.put("legacy", JSONObject().put("col", col).put("id", id))
            // The gate is checked only when a group is made. A mover without the plan still moves the group (it was paid
            // for when it was made), with gate 0.
            val c = runCatching { create(uid, kind, prefix, m, card, gate) }.getOrElse { e ->
                if (gate == 0) throw e
                create(uid, kind, prefix, JSONObject(m.toString()), card, 0)
            }
            runCatching {
                ptrRef.set(mapOf("to" to c.gid, "code" to c.code, "at" to now(), "exp" to exp(POINTER_DAYS))).await()
            }.onFailure {
                // Someone else moved it at the same moment: use theirs, drop ours.
                runCatching { sg(c.gid).delete().await() }; SealedKeys.forget(ctx, c.gid)
                return moveLegacy(col, id, uid, kind, prefix, gate, ownerUid, build)
            }
            SealedKeys.setStr(ctx, "moved:$col/$id", c.gid)
            SealedKeys.setStr(ctx, "movedFrom:${c.gid}", "$col/$id")
            return c.gid
        }
        val gid = ptr.getString("to") ?: return null
        val code = ptr.getString("code").orEmpty()
        SealedKeys.setStr(ctx, "moved:$col/$id", gid)
        SealedKeys.setStr(ctx, "movedFrom:$gid", "$col/$id")
        SealedKeys.setStr(ctx, "kind:$gid", kind)
        val g = read(gid)
        if (g == null || uid !in g.memberUids) {
            // Join with the pointer's code, then wait for a member to wrap the key to this phone's public key.
            runCatching { sg(gid).update(mapOf("memberUids" to FieldValue.arrayUnion(uid), "joinCode" to code, "at" to now(), "exp" to exp(400.0))).await() }
                .onFailure { return null }
            runCatching { sg(gid).collection("members").document(uid).set(cardFields(gid, uid, 0, null, null, SealedKeys.myKeyPair(ctx).pub, now())).await() }
        }
        pickUpKeys(gid, uid)
        return gid
    }

    /** The old group [g] was moved from, as (collection, id), from its meta or from what this phone remembers. */
    private fun movedFrom(g: Group): Pair<String, String>? {
        g.meta?.optJSONObject("legacy")?.let { l ->
            val col = l.optString("col"); val id = l.optString("id")
            if (col in LEGACY_COLS && id.isNotBlank()) return col to id
        }
        if (g.kind == "church") g.meta?.optString("churchId")?.takeIf { it.isNotBlank() }?.let { return "churches" to it }
        return SealedKeys.str(ctx, "movedFrom:${g.gid}")?.split('/', limit = 2)?.takeIf { it.size == 2 && it[0] in LEGACY_COLS && it[1].isNotBlank() }?.let { it[0] to it[1] }
    }

    /**
     * Keeps a moved group's sgMove pointer alive: exp pushed forward and the current code. If the TTL policy removed it,
     * it is made again pointing at this same group. A pointer that leads somewhere else is left alone.
     */
    suspend fun refreshPointer(gid: String) {
        val g = read(gid) ?: return
        val (col, id) = movedFrom(g) ?: return
        val ref = db.collection("sgMove").document(col).collection("groups").document(id)
        val cur = ref.get().await()
        val fields = mapOf("code" to g.inviteCode, "at" to now(), "exp" to exp(POINTER_DAYS))
        when {
            !cur.exists() -> ref.set(fields + ("to" to gid)).await()
            cur.getString("to") == gid -> ref.update(fields).await()
        }
    }

    /** Copies one old item into the sealed group once (its original time goes inside as "ot"). */
    suspend fun copyLegacyItem(gid: String, channel: String, legacyId: String, data: JSONObject, originalAt: Long, ttlDays: Double, mine: Boolean) {
        val flag = "copied:$gid/$legacyId"
        if (SealedKeys.flag(ctx, flag)) return
        val id = "m" + Vault_hex12(legacyId)
        if (runCatching { sg(gid).collection("items").document(id).get().await().exists() }.getOrDefault(false)) { SealedKeys.setFlag(ctx, flag); return }
        runCatching { addItem(gid, channel, data.put("ot", originalAt), ttlDays, authorToken = mine, id = id) }.onSuccess { SealedKeys.setFlag(ctx, flag) }
    }

    private fun Vault_hex12(s: String) = com.holysteps.app.data.Vault.hex(com.holysteps.app.data.Vault.sha256(s.toByteArray())).take(20)

    companion object {
        private const val TAG = "SealedGroups"
        /** sgMove pointers live 120 days at most (rules); each open pushes them forward. */
        const val POINTER_DAYS = 120.0
        val LEGACY_COLS = setOf("faithLeagues", "familyRelays", "cycleCircles", "habitCircles", "readingGroups", "churches")

        /** Pure rule (tested; same as firestore.rules sgStewardOf). */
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

        /** Adds from/name for the iPhone's layout when the box only has the Android names. */
        fun withFrom(o: JSONObject): JSONObject {
            if (o.has("pseudonym")) return o
            if (!o.has("from")) (o.optString("uid").ifBlank { o.optString("authorUid").ifBlank { o.optString("fromUid") } }).takeIf { it.isNotBlank() }?.let { o.put("from", it) }
            if (!o.has("name")) (o.optString("displayName").ifBlank { o.optString("authorName").ifBlank { o.optString("fromName") } }).takeIf { it.isNotBlank() }?.let { o.put("name", it) }
            return o
        }

        /** A church's sealed side: its id comes from the church and the secret, so only someone with the invite finds it. */
        fun churchGid(churchId: String, secret: String): String =
            com.holysteps.app.data.Vault.hex(com.holysteps.app.data.Vault.hmac(com.holysteps.app.data.Vault.sha256(secret.toByteArray()), "church|$churchId")).take(20)

        /** Reads CODE-SECRET or a link (…#c=CODE-SECRET, …?c=CODE#g=GID&k=SECRET&e=KID). Null when there's no secret. */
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
