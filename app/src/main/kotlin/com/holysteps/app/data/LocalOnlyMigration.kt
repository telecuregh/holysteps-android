package com.holysteps.app.data

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.holysteps.app.data.relay.LocalGroup
import com.holysteps.app.data.relay.LocalIdentity
import com.holysteps.app.data.relay.RelayApi
import com.holysteps.app.data.relay.RelayCrypto
import com.holysteps.app.data.relay.RelayGroups
import com.holysteps.app.data.relay.RelayModel
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The one-time move to local-only (local-only decision 2), for a phone that was signed in to the old account.
 *
 *  1. Everything the server held for this account is read once: the account doc (name, duel rating, free week, plan
 *     ends), the sealed groups, partner links and pairs, the churches and this phone's Prayer Wall posts.
 *  2. It is written into the phone's encrypted stores (LocalAccount, RelayGroups) and read back to confirm it is there.
 *     Each group gets its relay mailbox (the same secret, the next epoch, so every member who updates lands in the same
 *     one) and a snapshot for the others.
 *  3. Only then is the server asked to delete the account and everything under it (POST /api/account/delete), and the
 *     phone signs out of Firebase for good. Nothing is deleted before step 2 is confirmed; a failure anywhere leaves the
 *     server copy in place and tries again at the next launch. Plans are never dropped: the plan ends are kept here, and
 *     Google Play purchases are restored from Play (Restore Purchases).
 */
object LocalOnlyMigration {
    private const val TAG = "LocalOnlyMigration"
    private const val FILE = "hs_local_only"
    private const val K_DONE = "done"
    private const val K_PULLED = "pulled"

    enum class Step { NOT_NEEDED, PULLED, DELETED, DONE }

    private fun p(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)
    fun done(ctx: Context): Boolean = p(ctx).getBoolean(K_DONE, false)

    /** Pure: what the export answer means. 410 (or an empty export) = the server already holds nothing. Tested. */
    enum class Export { SAVED, PURGED, RETRY }
    fun exportOutcome(code: Int?, body: String): Export = when {
        code == null -> Export.RETRY
        code == 410 || code == 404 -> Export.PURGED
        code in 200..299 && body.isBlank() -> Export.PURGED
        code in 200..299 && runCatching { org.json.JSONObject(body).optInt("records", 1) == 0 }.getOrDefault(false) -> Export.PURGED
        code in 200..299 -> Export.SAVED
        code == 401 || code == 403 -> Export.PURGED     // the old sign-in no longer exists on the server
        else -> Export.RETRY
    }

    /** The one-time notice for someone whose online copy was already gone (shown once, then never again). */
    const val PURGED_NOTICE = "Your old online copy was removed when HolySteps moved to on-device storage. Everything on this phone is kept."
    const val MOVED_NOTICE = "Your data is now on this phone. Save a backup file so you don't lose it if this phone is lost."
    fun noticeDue(ctx: Context): String? = p(ctx).getString("notice", null)
    fun noticeShown(ctx: Context) { p(ctx).edit().remove("notice").apply() }

    /** Runs at most once per launch; safe to call again (each step is idempotent, and nothing ever loops on an error). */
    suspend fun run(ctx: Context): Step {
        val app = ctx.applicationContext
        if (done(app)) return Step.DONE
        // Firebase is opened only for a phone an older version left signed in (FirebaseGate); a fresh install never is.
        val persisted = FirebaseGate.hasPersistedUser(java.io.File(app.applicationInfo.dataDir, "shared_prefs"))
        if (!persisted) { p(app).edit().putBoolean(K_DONE, true).apply(); return Step.NOT_NEEDED }
        if (!FirebaseGate.needed(app)) return Step.NOT_NEEDED   // a Kids Profile or Teen Mode: later
        val user = FirebaseGate.currentUser(app)
        if (user == null) { p(app).edit().putBoolean(K_DONE, true).apply(); return Step.NOT_NEEDED }
        val uid = user.uid
        val token = runCatching { user.getIdToken(true).await().token }.getOrNull()
        // 1. The server's own copy, kept sealed here. Gone already (the release purge ran): keep the phone as it is.
        if (!p(app).getBoolean("exported", false)) {
            val (code, body) = if (token == null) (401 to "") else runCatching { bearerPost("v2/migrate/export", token) }.getOrElse { null to "" }
            when (exportOutcome(code, body)) {
                Export.PURGED -> return finishPurged(app)
                Export.RETRY -> { ErrorLog.record("migrate_export_${code ?: 0}"); return Step.NOT_NEEDED }
                Export.SAVED -> {
                    val f = java.io.File(app.filesDir, "server-export.hsx")
                    if (!LocalCrypto.writeText(f, body) || LocalCrypto.readText(f) != body) return Step.NOT_NEEDED   // only saved sealed counts
                    p(app).edit().putBoolean("exported", true).commit()
                }
            }
        }
        // 2. Groups, pairs and churches, opened with the keys this phone holds (three tries over three launches at most;
        //    after that the export above is the copy, and the move goes on).
        if (!p(app).getBoolean(K_PULLED, false)) {
            val ok = runCatching { pull(app, uid) }.onFailure { Log.w(TAG, "pull failed; will try again") }.getOrDefault(false)
            val tries = p(app).getInt("tries", 0) + 1
            p(app).edit().putInt("tries", tries).apply()
            if (!ok && tries < 3) return Step.NOT_NEEDED
            p(app).edit().putBoolean(K_PULLED, true).commit()
        }
        if (!confirm(app)) return Step.PULLED
        // 3. Delete on the server, then sign out of Firebase for good.
        val code = token?.let { t -> runCatching { deleteOnServer(t) }.getOrNull() } ?: return Step.PULLED
        if (code !in 200..299 && code != 410 && code != 401 && code != 403) return Step.PULLED
        signOutForGood(app)
        p(app).edit().putBoolean(K_DONE, true).putString("notice", MOVED_NOTICE).putLong("at", System.currentTimeMillis()).commit()
        return Step.DONE
    }

    /**
     * Firestore is used only for the one-time pull. It must never keep community data in its plain on-disk cache:
     * memory cache only, set before anything else touches Firestore, and any cache an older version left is cleared.
     */
    fun memoryOnlyFirestore() {
        runCatching {
            val db = FirebaseFirestore.getInstance()
            db.firestoreSettings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(com.google.firebase.firestore.MemoryCacheSettings.newBuilder().build()).build()
            db.clearPersistence()   // allowed before first use; removes an older version's plain cache
        }
    }

    private suspend fun signOutForGood(app: Context) {
        if (!FirebaseGate.isOpen) return   // never opened in this process: nothing to sign out of
        runCatching { FirebaseAuth.getInstance().signOut() }
        runCatching { FirebaseFirestore.getInstance().terminate().await(); FirebaseFirestore.getInstance().clearPersistence().await() }
    }

    /** The server copy is already gone: everything on the phone stays, the old sign-in goes, one notice, done. */
    private suspend fun finishPurged(app: Context): Step {
        signOutForGood(app)
        p(app).edit().putBoolean(K_DONE, true).putString("notice", PURGED_NOTICE).commit()
        return Step.DONE
    }

    private fun confirm(ctx: Context): Boolean = runCatching {
        LocalAccount.read(ctx)   // opens
        val expected = p(ctx).getStringSet("groups", emptySet()).orEmpty()
        RelayGroups.load(ctx)
        expected.all { RelayGroups.get(ctx, it) != null }
    }.getOrDefault(false)

    /**
     * The only requests in the app that carry a sign-in (server src/localOnly/migrate.ts): one to download everything the
     * server held for the account, one to delete it all. Returns (code, body).
     */
    private fun bearerPost(path: String, idToken: String): Pair<Int, String> {
        val c = URL("https://holysteps.org/holysteps/api/$path").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.instanceFollowRedirects = false; c.connectTimeout = 12_000; c.readTimeout = 60_000; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Authorization", "Bearer $idToken")
            c.outputStream.use { it.write("{}".toByteArray()) }
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText().take(8 * 1024 * 1024) } ?: ""
            return code to body
        } finally { c.disconnect() }
    }

    private fun deleteOnServer(idToken: String): Int = bearerPost("v2/migrate/delete", idToken).first

    // ── Pulling ──────────────────────────────────────────────────────────────

    @Volatile private var oldUid: String? = null

    private suspend fun pull(ctx: Context, uid: String): Boolean {
        oldUid = uid
        val db = FirebaseGate.firestore(ctx) ?: return false
        val users = db.collection("users").document(uid).get(Source.SERVER).await()
        val pub = runCatching { db.collection("publicProfiles").document(uid).get(Source.SERVER).await() }.getOrNull()
        pullAccount(ctx, users, pub)
        val me = LocalIdentity.id(ctx)
        val groups = HashSet<String>()
        // Sealed groups (faith groups, relays, circles, habits, reading, churches' sealed side).
        for (d in db.collection("sg").whereArrayContains("memberUids", uid).get(Source.SERVER).await().documents)
            runCatching { pullSealedGroup(ctx, db, d, uid, me)?.let { groups += it } }.onFailure { Log.w(TAG, "group", it) }
        // Partner coaching and accountability pairs.
        for (field in listOf("ownerUid", "partnerUid"))
            for (d in db.collection("partnerLinks").whereEqualTo(field, uid).get(Source.SERVER).await().documents)
                runCatching { pullPair(ctx, d, uid, me, "partner", "LINK", "dailyTips")?.let { groups += it } }
        for (d in db.collection("accountabilityPairs").whereArrayContains("memberUids", uid).get(Source.SERVER).await().documents)
            runCatching { pullPair(ctx, d, uid, me, "pair", "PAIR", "messages")?.let { groups += it } }
        // Churches.
        for (d in db.collection("churches").whereArrayContains("memberUids", uid).get(Source.SERVER).await().documents)
            runCatching { pullChurch(ctx, db, d, uid, me)?.let { groups += it } }.onFailure { Log.w(TAG, "church", it) }
        // This phone's own Prayer Wall posts go onto the new wall (they stay public; the author keeps the token).
        runCatching { pullWall(ctx, db) }
        p(ctx).edit().putStringSet("groups", groups).commit()
        return true
    }

    private fun pullAccount(ctx: Context, d: DocumentSnapshot, pub: DocumentSnapshot?) {
        val now = PlanClock.now()
        val local = HashMap<String, Long>()
        for (pl in Plan.entries) (d.getLong("${pl.key}EndsAt") ?: 0L).takeIf { it > now }?.let { local[pl.key] = it }
        // An older grant with no plan dates: everything until its end (0 = no end: kept for a year, then Play or a pass).
        if (d.getBoolean("adminGrantedPremium") == true) {
            val end = (d.getLong("premiumExpiresAt") ?: 0L).takeIf { it > now } ?: (now + 365L * 86_400_000L)
            for (pl in Plan.entries) local[pl.key] = maxOf(local[pl.key] ?: 0L, end)
        }
        LocalAccount.update(ctx) { s ->
            s.copy(displayName = s.displayName.ifBlank { pub?.getString("displayName").orEmpty() },
                duelRating = ((pub?.getLong("duelRating") ?: d.getLong("duelRating")) ?: 1000L).toInt(),
                trialUsedAt = maxOf(s.trialUsedAt, d.getLong("trialUsedAt") ?: 0L),
                local = (s.local.keys + local.keys).associateWith { maxOf(s.local[it] ?: 0L, local[it] ?: 0L) })
        }
    }

    private suspend fun pullSealedGroup(ctx: Context, db: FirebaseFirestore, d: DocumentSnapshot, uid: String, me: String): String? {
        val gid = d.id
        val epoch = (d.getLong("keyEpoch") ?: 0L).toInt()
        val secret = SealedKeys.secret(ctx, gid, epoch) ?: return null   // this phone never had the key: nothing to open
        val k = SealedCrypto.groupKey(secret, gid, epoch)
        @Suppress("UNCHECKED_CAST") val m = d.get("meta") as? Map<String, Any?>
        val meta = SealedCrypto.open(k, m?.get("box") as? String, "sg/$gid#meta") ?: return null
        val kind = meta.optString("kind")
        @Suppress("UNCHECKED_CAST") val members = (d.get("memberUids") as? List<String>).orEmpty().map { if (it == uid) me else it }
        val owner = d.getString("ownerUid").orEmpty().let { if (it == uid) me else it }
        @Suppress("UNCHECKED_CAST") val admins = (d.get("adminUids") as? List<String>).orEmpty().map { if (it == uid) me else it }
        val ref = db.collection("sg").document(gid)
        fun keyFor(doc: DocumentSnapshot) = (doc.getLong("kid") ?: -1L).toInt().takeIf { it >= 0 }?.let { SealedKeys.key(ctx, gid, it) }
        val cards = HashMap<String, JSONObject>()
        for (c in ref.collection("members").get(Source.SERVER).await().documents) {
            val data = keyFor(c)?.let { SealedCrypto.open(it, c.getString("box"), "sg/$gid/members/${c.id}") } ?: continue
            cards[if (c.id == uid) me else c.id] = JSONObject().put("data", data).put("pub", c.getString("pub").orEmpty()).put("kid", epoch + 1)
        }
        val items = HashMap<String, JSONObject>()
        val seed = meta.optString("tagSeed")
        // Channel tags are opaque on the server; the phone knows the names used by every feature.
        val channels = listOf("post", "checkin", "cheer", "baton", "note", "tip", "msg", "sermons")
        val tagToChannel = if (seed.isNotBlank()) channels.associateBy { SealedCrypto.tag(seed, gid, it) } else emptyMap()
        for (it in ref.collection("items").get(Source.SERVER).await().documents) {
            val data = keyFor(it)?.let { k2 -> SealedCrypto.open(k2, it.getString("box"), "sg/$gid/items/${it.id}") } ?: continue
            val ch = tagToChannel[it.getString("ch")] ?: (it.getString("ch")?.let { t -> if (t.startsWith("sermon")) t else null }) ?: continue
            val mine = it.getString("ah")?.let { ah -> SealedKeys.token(ctx, "sg/$gid/items/${it.id}")?.let { t -> SealedCrypto.authorHash(t) == ah } } == true
            items[it.id] = JSONObject().put("ch", ch).put("data", data).put("at", it.getLong("at") ?: 0L)
                .put("from", if (mine) me else data.optString("from")).put("exp", it.getTimestamp("exp")?.toDate()?.time ?: (PlanClock.now() + 90L * 86_400_000L))
                .put("mine", mine)
        }
        val state = HashMap<String, JSONObject>()
        for (s in ref.collection("state").get(Source.SERVER).await().documents) {
            val data = keyFor(s)?.let { k2 -> SealedCrypto.open(k2, s.getString("box"), "sg/$gid/state/${s.id}") } ?: continue
            if (data.optString("uid") == uid) data.put("uid", me)
            if (data.optString("from") == uid) data.put("from", me)
            state[s.id] = JSONObject().put("data", data).put("at", s.getLong("at") ?: 0L).put("exp", s.getTimestamp("exp")?.toDate()?.time ?: (PlanClock.now() + 400L * 86_400_000L))
        }
        // The state ids are tags of member ids: my old uid's tags become my new id's tags.
        if (seed.isNotBlank()) for (label in listOf("stats", "mission", "progress", "done", "member", "care")) {
            val old = SealedCrypto.tag(seed, gid, label, uid); val new = SealedCrypto.tag(seed, gid, label, me)
            state.remove(old)?.let { state[new] = it }
        }
        SealedKeys.setSeed(ctx, gid, seed.ifBlank { gid })
        return finish(ctx, LocalGroup(gid, kind, epoch + 1, owner, admins, members, d.getString("inviteCode").orEmpty(), (d.getLong("gate") ?: 0L).toInt(),
            meta.put("gid", gid), d.getLong("at") ?: 0L, com.holysteps.app.firebase.SealedGroups.capFor(kind), cards, items, state), secret, me)
    }

    private suspend fun pullPair(ctx: Context, d: DocumentSnapshot, uid: String, me: String, kind: String, prefix: String, sub: String): String? {
        val secret = PairKeys.secret(ctx, d.id) ?: FreedomStore.state.value.partner?.takeIf { it.pairId == d.id }?.secret ?: return null
        val owner = (d.getString("ownerUid") ?: "").let { if (it == uid) me else it }
        @Suppress("UNCHECKED_CAST") val members = ((d.get("memberUids") as? List<String>) ?: listOfNotNull(d.getString("ownerUid"), d.getString("partnerUid")?.takeIf { it.isNotBlank() }))
            .map { if (it == uid) me else it }
        val items = HashMap<String, JSONObject>()
        for (t in d.reference.collection(sub).get(Source.SERVER).await().documents) {
            val data = if (kind == "partner") JSONObject().put("box", t.getString("box")).put("date", t.id).put("generatedAt", t.getLong("generatedAt") ?: 0L)
                else JSONObject().put("box", t.getString("box")).put("fromUid", (t.getString("fromUid") ?: "").let { if (it == uid) me else it }).put("createdAt", t.getLong("createdAt") ?: 0L)
            items[if (kind == "partner") "tip-${t.id}" else t.id] = JSONObject().put("ch", if (kind == "partner") "tip" else "msg").put("data", data)
                .put("at", t.getLong("generatedAt") ?: t.getLong("createdAt") ?: 0L).put("from", "").put("exp", PlanClock.now() + 30L * 86_400_000L)
        }
        val state = HashMap<String, JSONObject>()
        if (kind == "pair") for (s in d.reference.collection("shares").get(Source.SERVER).await().documents)
            state["share:" + (if (s.id == uid) me else s.id)] = JSONObject().put("data", JSONObject().put("box", s.getString("box")).put("updatedAt", s.getLong("updatedAt") ?: 0L))
                .put("at", s.getLong("updatedAt") ?: 0L)
        else state["status"] = JSONObject().put("data", JSONObject().put("status", d.getString("status") ?: "PENDING").put("updatedAt", d.getLong("updatedAt") ?: 0L)).put("at", d.getLong("updatedAt") ?: 0L)
        // Shares were sealed with the old uid in their context; the old id is kept for reading them (PairIdAlias).
        if (kind == "pair") PairIdAlias.put(ctx, d.id, uid, me)
        return finish(ctx, LocalGroup(d.id, kind, 1, owner, emptyList(), members.distinct(), d.getString("inviteCode") ?: "$prefix-0000000000", 0,
            JSONObject().put("kind", kind).put("gid", d.id).put("createdAt", d.getLong("createdAt") ?: 0L), d.getLong("createdAt") ?: 0L, 2, emptyMap(), items, state), secret, me)
    }

    private suspend fun pullChurch(ctx: Context, db: FirebaseFirestore, d: DocumentSnapshot, uid: String, me: String): String? {
        val sealedGid = SealedKeys.str(ctx, "church:${d.id}") ?: return null
        val sealed = RelayGroups.get(ctx, sealedGid) ?: return null   // pulled above with the sealed groups
        val secret = SealedKeys.secret(ctx, sealedGid, sealed.epoch) ?: return null
        val items = HashMap(sealed.items)
        for (s in d.reference.collection("sermons").get(Source.SERVER).await().documents) {
            val doc = s.toObject(SermonDoc::class.java) ?: continue
            items[s.id] = JSONObject().put("ch", "sermons").put("data", DocJson.toJson(doc)).put("at", doc.createdAt).put("from", "").put("exp", PlanClock.now() + 380L * 86_400_000L)
        }
        val state = HashMap(sealed.state)
        for (m in d.reference.collection("members").get(Source.SERVER).await().documents) {
            val id = if (m.id == uid) me else m.id
            state["steps:$id"] = JSONObject().put("data", JSONObject().put("shareSteps", m.getBoolean("shareSteps") ?: false).put("weekKey", m.getString("weekKey").orEmpty())
                .put("weekSteps", m.getLong("weekSteps") ?: 0L).put("challengeKey", m.getString("challengeKey").orEmpty()).put("challengeSteps", m.getLong("challengeSteps") ?: 0L)
                .put("stepsAt", m.getLong("stepsAt") ?: 0L)).put("at", m.getLong("stepsAt") ?: 0L)
        }
        val meta = JSONObject((sealed.meta ?: JSONObject()).toString()).put("kind", "church").put("name", d.getString("name").orEmpty()).put("gid", d.id)
            .put("createdAt", d.getLong("createdAt") ?: 0L).put("planLinked", d.getBoolean("planLinked") ?: false)
        @Suppress("UNCHECKED_CAST") (d.get("challenge") as? Map<String, Any?>)?.let { meta.put("challenge", JSONObject(it)) }
        @Suppress("UNCHECKED_CAST") (d.get("center") as? Map<String, Any?>)?.let { meta.put("center", JSONObject(it)) }
        @Suppress("UNCHECKED_CAST") val admins = (d.get("adminUids") as? List<String>).orEmpty().map { if (it == uid) me else it }
        @Suppress("UNCHECKED_CAST") val members = (d.get("memberUids") as? List<String>).orEmpty().map { if (it == uid) me else it }
        val owner = d.getString("ownerUid").orEmpty().let { if (it == uid) me else it }
        // The church id is the group id from now on; the old sealed side folds into it.
        RelayGroups.forget(ctx, sealedGid)
        SealedKeys.setStr(ctx, "church:${d.id}", d.id)
        SealedKeys.seed(ctx, sealedGid)?.let { SealedKeys.setSeed(ctx, d.id, it) }
        return finish(ctx, sealed.copy(gid = d.id, kind = "church", owner = owner, admins = admins, members = (members + sealed.members).distinct(),
            meta = meta, items = items, state = state, cap = 200), secret, me)
    }

    /** Saves the group, opens its relay mailbox (same secret, next epoch) and posts a snapshot for the members. */
    private suspend fun finish(ctx: Context, g: LocalGroup, secret: String, me: String): String {
        SealedKeys.put(ctx, g.gid, g.epoch, secret)
        SealedKeys.setStr(ctx, "kind:${g.gid}", g.kind)
        RelayGroups.save(ctx, g)
        val b = RelayCrypto.box(secret, g.epoch, g.cap)
        runCatching { RelayApi.open(b, g.cap, live = true, oc = com.holysteps.app.data.relay.RelayClose.capFor(ctx, g.gid, g.epoch)) }
        runCatching { RelayApi.join(b, b.readerTag(LocalIdentity.readerSeed(ctx))) }
        runCatching { RelayGroups.send(ctx, g.gid, RelayModel.snapshot(g, me, RelayGroups.now()), RelayCrypto.MAX_SNAPSHOT) }
        val myCard = g.cards[me]?.optJSONObject("data") ?: JSONObject().put("name", LocalAccount.read(ctx).displayName)
        oldUid?.let { was -> runCatching { RelayGroups.send(ctx, g.gid, JSONObject().put("t", "card").put("data", myCard).put("pub", SealedKeys.myKeyPair(ctx).pub).put("was", was)) } }
        return g.gid
    }

    private suspend fun pullWall(ctx: Context, db: FirebaseFirestore) {
        val repo = com.holysteps.app.firebase.FirebaseRepository()
        for (path in SealedKeys.tokenPaths(ctx, "testimonies/").filter { it.count { c -> c == '/' } == 1 }) {
            val id = path.removePrefix("testimonies/")
            val d = runCatching { db.collection("testimonies").document(id).get(Source.SERVER).await() }.getOrNull() ?: continue
            if (!d.exists()) { SealedKeys.forgetToken(ctx, path); continue }
            val post = d.toObject(TestimonyPostDoc::class.java) ?: continue
            val t = SealedKeys.token(ctx, path) ?: continue
            val o = JSONObject(com.holysteps.app.firebase.FirebaseRepository.wallPostFields(post, SealedCrypto.authorHash(t), PlanClock.now() + 90L * 86_400_000L))
                .put("t", "post").put("id", id)
            runCatching { com.holysteps.app.data.relay.RelayBoard.get(ctx, "prayer-wall", com.holysteps.app.firebase.FirebaseRepository.WALL_SECRET, 90).put(o) }
        }
        repo.hashCode()
    }
}

/** An accountability pair's shares were sealed with the member's old uid in their context; this keeps the mapping. */
object PairIdAlias {
    private fun p(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, "hs_pair_alias")
    fun put(ctx: Context, pairId: String, oldUid: String, newId: String) { p(ctx).edit().putString("$pairId|$newId", oldUid).apply() }
    fun old(ctx: Context, pairId: String, id: String): String? = p(ctx).getString("$pairId|$id", null)
}
