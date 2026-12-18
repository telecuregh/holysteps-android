package com.holysteps.app.firebase

import android.util.Log
import com.holysteps.app.data.BatonLogEntryDoc
import com.holysteps.app.data.CycleCircleDoc
import com.holysteps.app.data.CycleCirclePostDoc
import com.holysteps.app.data.DuelDoc
import com.holysteps.app.data.DuelQueueDoc
import com.holysteps.app.data.DuelRoundDoc
import com.holysteps.app.data.DuelStatus
import com.holysteps.app.data.FaithLeagueDoc
import com.holysteps.app.data.FaithLeagueSummary
import com.holysteps.app.data.FaithLeagueWeeklyStatDoc
import com.holysteps.app.data.MissionStepDoc
import com.holysteps.app.data.FamilyRelayDoc
import com.holysteps.app.data.InviteCodeDoc
import com.holysteps.app.data.HabitCircleDoc
import com.holysteps.app.data.HabitMemberDoc
import com.holysteps.app.data.HabitCheckinDoc
import com.holysteps.app.data.HabitCheerDoc
import com.holysteps.app.data.LeagueDoc
import com.holysteps.app.data.LeagueMemberDoc
import com.holysteps.app.data.LicenseDoc
import com.holysteps.app.data.PartnerLinkDoc
import com.holysteps.app.data.PartnerDailyTipDoc
import com.holysteps.app.data.PublicProfileDoc
import com.holysteps.app.data.PublicUserDoc
import com.holysteps.app.data.TestimonyCommentDoc
import com.holysteps.app.data.TestimonyPostDoc
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import com.holysteps.app.data.DEFAULT_LEAGUE_TIER

/**
 * Every social feature, local-only (LOCAL-ONLY-CONTRACT 6): groups, pairs, churches, duels, leagues and the Prayer
 * Wall keep their history on the phones and travel through the end-to-end encrypted relay (RelayGroups, RelayBoard).
 * There are no accounts and no Firestore: the class keeps its old name so the screens didn't change.
 */

/** Outcome of [FirebaseRepository.redeemLicenseCode], specific enough for the
 *  UI to show the right message without parsing an exception string. */
sealed class LicenseRedeemResult {
    /** A permanent code switched on the older fields: plan [tier] (0 = everything) with no end date. */
    data class Success(val tier: Int, val expiresAt: Long, val extended: Boolean) : LicenseRedeemResult()
    /** A term code switched on [plans]: their end dates are now [ends]; [stacked] = added to time still running. */
    data class PlansOn(val plans: Set<com.holysteps.app.data.Plan>, val ends: com.holysteps.app.data.PlanEnds, val activeUntil: Long, val stacked: Boolean,
        val seats: Int = 1, val seatsUsed: Int = 1, val label: String = "", val planId: String = "") : LicenseRedeemResult()
    /** The account already has access with no end date, so the code wasn't used. */
    data object Lifetime : LicenseRedeemResult()
    data object NotFound : LicenseRedeemResult()
    data object Revoked : LicenseRedeemResult()
    data object Expired : LicenseRedeemResult()
    data object Full : LicenseRedeemResult()
    data object AlreadyRedeemed : LicenseRedeemResult()
    /** The key was issued to a different account (see LicenseDoc.intendedUid). */
    data object WrongAccount : LicenseRedeemResult()
    data class Error(val message: String) : LicenseRedeemResult()
}

/** Short, stable string form of a [LicenseRedeemResult] for the
 *  licenseRedemptionLog event doc — matches the enum firestore.rules
 *  validates against, see /licenseRedemptionLog/{logId} in firestore.rules. */
private val LicenseRedeemResult.logOutcome: String get() = when (this) {
    is LicenseRedeemResult.Success, is LicenseRedeemResult.PlansOn -> "success"
    is LicenseRedeemResult.Lifetime -> "lifetime"
    is LicenseRedeemResult.NotFound -> "notFound"
    is LicenseRedeemResult.Revoked -> "revoked"
    is LicenseRedeemResult.Expired -> "expired"
    is LicenseRedeemResult.Full -> "full"
    is LicenseRedeemResult.AlreadyRedeemed -> "alreadyRedeemed"
    is LicenseRedeemResult.WrongAccount -> "wrongAccount"
    is LicenseRedeemResult.Error -> "error"
}

class FirebaseRepository {

    companion object {
        private const val TAG = "LocalRepository"

        /** The name this person shows in groups (set by the app as it loads); goes only inside sealed cards. */
        @Volatile var myDisplayName: String = ""
        /** A group this phone hasn't received yet from another member (right after joining). */
        const val WAITING_NAME = "Waiting for the group to update"

        /** Pure: the Prayer Wall post as it travels (no author id; the token's hash only). Tested. */
        fun wallPostFields(post: TestimonyPostDoc, ah: String, expMs: Long): Map<String, Any> = mapOf(
            "v" to 3, "ah" to ah, "authorName" to (if (post.anonymous) "" else post.authorName), "anonymous" to post.anonymous, "type" to post.type,
            "text" to post.text.take(600), "createdAt" to post.createdAt, "exp" to expMs, "flagged" to post.flagged)

        /** Pure: the league code in [input] (`LEAGUE-<code>`, a join link with k=, or the bare 26 characters). Tested. */
        fun leagueCodeFrom(input: String): String? {
            val t = input.trim()
            val raw = Regex("[#&?]k=([A-Za-z0-9]+)").find(t)?.groupValues?.get(1) ?: t.uppercase().removePrefix("LEAGUE-").removePrefix("LEAGUE")
            val c = raw.uppercase().filter { !it.isWhitespace() && it != '-' }
            return c.takeIf { it.length == com.holysteps.app.data.relay.RelayCrypto.SECRET_CHARS && it.all { ch -> ch in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" } }
        }

        /** The Prayer Wall: a public board every HolySteps user reads (RELAY-API.md "boards"). */
        const val WALL_SECRET = "HOLYSTEPS-PRAYER-WALL-V1"
        /** Live duels: the lobby where searchers meet (entries live 2 minutes on the server). */
        const val LOBBY_SECRET = "HOLYSTEPS-DUEL-LOBBY-V1"
    }

    private val app get() = com.holysteps.app.HolyStepsApp.instance

    private fun myName(): String = myDisplayName.ifBlank { "A member" }.take(60)
    private fun currentUid(): String = com.holysteps.app.data.relay.LocalIdentity.id(app)
    private fun now(): Long = com.holysteps.app.data.relay.RelayGroups.now()

    // ── Profile: on this phone, and the account's own small profile ────────

    /**
     * The name and duel rating stay on this phone (LocalAccount). Owner decision (Dec 17): accounts are back, so the
     * account's private profile (users/{account uid}: duel rating, app version, the 18+ yes/no; never a name or a "last
     * active" time) is written again, so the admin console can find the account and grant it access. [uid] is the
     * relay member id; the account's own uid comes from Firebase. Only the fields this call owns are written (merge),
     * so plans, bans and grants written by the server or the admin console are never touched. Teen Mode writes nothing.
     */
    suspend fun upsertPublicProfile(uid: String, doc: PublicUserDoc, clearOldTotals: Boolean = false) {
        com.holysteps.app.data.LocalAccount.setProfile(app, doc.displayName, doc.duelRating)
        if (com.holysteps.app.data.TeenMode.isTeen || com.holysteps.app.data.KidsMode.active) return
        val user = com.holysteps.app.data.FirebaseGate.ensureSignedIn(app) ?: return
        val db = com.holysteps.app.data.FirebaseGate.firestore(app) ?: return
        db.collection("users").document(user.uid).set(
            ProfileFields.privateProfile(doc.displayName, doc.duelRating, doc.lastActiveAt, doc.appVersion, doc.adultConfirmed) +
                (if (clearOldTotals) ProfileFields.OLD_TOTALS.associateWith { com.google.firebase.firestore.FieldValue.delete() } else emptyMap()) +
                ProfileFields.OLD_PERSONAL.associateWith { com.google.firebase.firestore.FieldValue.delete() },
            com.google.firebase.firestore.SetOptions.merge()
        ).await()
    }

    /** The plans this phone holds (Google Play, checked on the phone; member passes; the free week). */
    fun observeUser(uid: String): Flow<PublicUserDoc?> = com.holysteps.app.data.LocalAccount.flow(app)

    /** Codes no longer exist: plans come from Google Play or a member pass. */
    suspend fun licenseTierOf(code: String): Int? = null

    /** Another player's name and rating come with the duel itself (lobby entry); there are no public profiles. */
    suspend fun readPublicProfileOnce(uid: String): PublicProfileDoc? =
        lobbyEntries().firstOrNull { it.uid == uid }?.let { PublicProfileDoc(it.displayName, it.rating) }

    // ── Legal consent: a record on this phone ────────────────────────────────

    suspend fun recordLegalConsent(uid: String, version: String, appVersion: String): Boolean {
        com.holysteps.app.data.Consents.recordTerms(app, version)
        return true
    }

    // ── "Delete my data": everything is on this phone ────────────────────────

    suspend fun requestAccountDeletion(uid: String, appVersion: String): Boolean = true
    suspend fun hasDeletionRequest(uid: String): Boolean = false

    // ── Codes: a Family/Couple seat invite on this phone, anything else on the account (license/redeem) ──

    suspend fun redeemLicenseCode(code: String, uid: String, appVersion: String = ""): LicenseRedeemResult =
        com.holysteps.app.data.EntStore.redeemPass(app, code)

    // ── Invite codes: the invite itself carries the key; nothing is looked up ──

    suspend fun createInviteCode(code: String, type: String, targetId: String) = Unit
    suspend fun refreshInviteCode(code: String, type: String, targetId: String) = Unit
    fun cleanInviteCode(code: String): String = com.holysteps.app.data.InviteLinks.codeFrom(code).trim().uppercase()
    /** Codes alone no longer find anything: a full invite (CODE-SECRET or link) is needed. */
    suspend fun resolveInviteCode(code: String): InviteCodeDoc? = null

    // ── Leagues (random weekly cohorts) ─────────────────────────────────────
    // The server's matchmaker hands out a cohort secret for (tier, week) from memory; the cohort is a board where each
    // member posts a nickname and step totals. Rows live 8 days; the matchmaker keeps nothing.

    private fun leagueBoard(leagueId: String) =
        com.holysteps.app.data.relay.RelayBoard.get(app, "league:$leagueId", com.holysteps.app.data.SealedKeys.str(app, "league:$leagueId") ?: leagueId, 8)

    /**
     * This phone's league code (RELAY-API "Leagues v1 / league code"): 26 random characters, shared only by invite. The
     * week's board key is made from it on the phones, so neither our server nor strangers can read the league.
     */
    fun myLeagueCode(): String = com.holysteps.app.data.SealedKeys.str(app, "leagueCode")
        ?: com.holysteps.app.data.relay.RelayCrypto.newSecret().also { com.holysteps.app.data.SealedKeys.setStr(app, "leagueCode", it) }

    /** Joins a friend's league from their code (LEAGUE-<code>, a link, or the bare code); false when it isn't one. */
    fun setLeagueCode(input: String): Boolean {
        val code = leagueCodeFrom(input) ?: return false
        com.holysteps.app.data.SealedKeys.setStr(app, "leagueCode", code)
        return true
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun findOrCreateLeague(uid: String, tier: Int, weekStart: String, capacity: Int): String {
        val code = myLeagueCode()
        val secret = com.holysteps.app.data.relay.RelayApi.leagueSecret(code, weekStart)
        val id = com.holysteps.app.data.relay.RelayCrypto.box(secret, 0, 0).groupId()
        com.holysteps.app.data.SealedKeys.setStr(app, "league:$id", secret)
        if (com.holysteps.app.data.SealedKeys.str(app, "leagueMeta:$id") == null)
            com.holysteps.app.data.SealedKeys.setStr(app, "leagueMeta:$id", org.json.JSONObject().put("tier", tier).put("weekStart", weekStart).put("createdAt", now()).toString())
        return id
    }

    private fun leagueRows(leagueId: String, items: Map<String, org.json.JSONObject>): List<Pair<String, LeagueMemberDoc>> =
        items.values.filter { it.optString("t") == "row" }.mapNotNull { o ->
            val u = o.optString("from").ifBlank { return@mapNotNull null }
            u to LeagueMemberDoc(o.optString("displayName").take(40), o.optLong("steps").coerceIn(0, 2_000_000), o.optInt("workouts").coerceIn(0, 200), o.optLong("joinedAt"))
        }

    fun observeLeague(leagueId: String): Flow<LeagueDoc?> = boardFlow(leagueBoard(leagueId)).map { items ->
        val meta = com.holysteps.app.data.SealedKeys.str(app, "leagueMeta:$leagueId")?.let { runCatching { org.json.JSONObject(it) }.getOrNull() } ?: return@map null
        LeagueDoc(meta.optInt("tier", DEFAULT_LEAGUE_TIER), meta.optString("weekStart"), (leagueRows(leagueId, items).map { it.first } + currentUid()).distinct(), meta.optLong("createdAt"))
    }

    /** [sig]: a Play Integrity check travels with each put instead (RelayApi). */
    suspend fun upsertLeagueMember(leagueId: String, uid: String, member: LeagueMemberDoc, sig: String? = null) {
        leagueBoard(leagueId).putMine(org.json.JSONObject().put("t", "row").put("id", "row:$uid").put("from", uid)
            .put("displayName", member.displayName).put("steps", member.steps).put("workouts", member.workouts).put("joinedAt", member.joinedAt), 8L * 86_400)
    }

    suspend fun removeLeagueMember(leagueId: String, uid: String) {
        leagueBoard(leagueId).tombMine("row:$uid", 8L * 86_400)
    }

    suspend fun leaveLeague(leagueId: String, uid: String) { removeLeagueMember(leagueId, uid) }

    /** The league choice stays on this phone (LeagueConsent). */
    suspend fun setLeagueOptIn(uid: String, optedIn: Boolean) = Unit

    fun observeLeagueMembers(leagueId: String): Flow<List<Pair<String, LeagueMemberDoc>>> =
        boardFlow(leagueBoard(leagueId)).map { leagueRows(leagueId, it) }

    suspend fun readLeagueMembersOnce(leagueId: String): List<Pair<String, LeagueMemberDoc>> {
        val b = leagueBoard(leagueId); runCatching { b.sync() }
        return leagueRows(leagueId, b.items.value)
    }

    /** A board's items, fetched now and every 20 seconds while a screen shows it. */
    private fun boardFlow(b: com.holysteps.app.data.relay.RelayBoard, everyMs: Long = 20_000L): Flow<Map<String, org.json.JSONObject>> =
        kotlinx.coroutines.flow.channelFlow {
            launch { while (true) { runCatching { b.sync() }; kotlinx.coroutines.delay(everyMs) } }
            b.items.collect { send(it) }
        }

    // ── Sealed groups (subpoena-free, 1.4.392; CONTRACT.md 2.1-2.4 and 5) ─────
    // Every group below lives in sg/{gid}: names, what people write and even the kind of group are sealed on the
    // phones (SealedGroups). The ids the screens see are sealed-group ids. Old groups (faithLeagues, cycleCircles...)
    // are moved over on first open by the member's phone (moveMyLegacy*), their own plaintext then deleted.

    private val sealedGroups by lazy { SealedGroups(app) }
    private val movedThisRun = java.util.Collections.synchronizedSet(HashSet<String>())

    /** What the person shares: CODE-SECRET for the current key, or the bare code while this phone has no key yet. */
    private fun shareable(g: SealedGroups.Group): String =
        com.holysteps.app.data.SealedKeys.secret(app, g.gid, g.keyEpoch)?.let { com.holysteps.app.data.PairCrypto.invite(g.inviteCode, it) } ?: g.inviteCode

    private fun cardName(c: SealedGroups.Card?): String = c?.data?.optString("name").orEmpty()

    /** On first open of a group: keys waiting for this phone, members waiting for the key, and a fresher expiry. */
    private suspend fun openedGroup(gid: String, uid: String) {
        runCatching { sealedGroups.pickUpKeys(gid, uid) }
        runCatching { sealedGroups.serveWaiting(gid, uid) }
        runCatching { sealedGroups.touch(gid) }
    }

    private fun summaries(uid: String, kind: String, type: (SealedGroups.Group) -> String): Flow<List<FaithLeagueSummary>> =
        sealedGroups.observeMine(uid, kind).map { list ->
            list.map { g -> FaithLeagueSummary(g.gid, if (g.meta == null) WAITING_NAME else g.name, type(g), g.memberUids.size) }
        }



    private fun json(vararg pairs: Pair<String, Any?>) = org.json.JSONObject().also { o -> pairs.forEach { (k, v) -> if (v != null) o.put(k, v) } }

    // ── Faith Leagues (real small group / family / church) ──────────────────

    suspend fun createFaithLeague(uid: String, name: String, type: String, weekStart: String): Pair<String, String> {
        val meta = com.holysteps.app.data.DocJson.toJson(FaithLeagueDoc(name = name, type = type, weekStart = weekStart, createdAt = System.currentTimeMillis()),
            skip = setOf("memberUids", "inviteCode", "createdBy"))
        val c = sealedGroups.create(uid, "faith", "FAITH", meta, json("name" to myName()), gate = 1)
        return c.gid to c.invite
    }

    /** Returns the groupId joined, or null if the code doesn't resolve. */
    suspend fun joinFaithLeagueByCode(uid: String, code: String): String? {
        val inv = SealedGroups.parseInvite(code, "FAITH") ?: return null
        return sealedGroups.join(uid, inv, json("name" to myName()), "faith", goneAsError = true)
    }

    fun observeFaithLeague(groupId: String): Flow<FaithLeagueDoc?> = sealedGroups.observe(groupId).map { g ->
        g?.meta?.let { m ->
            com.holysteps.app.data.DocJson.fromJson(m, FaithLeagueDoc::class.java,
                mapOf("memberUids" to g.memberUids, "inviteCode" to shareable(g), "createdBy" to g.ownerUid))
        }
    }.onStart { runCatching { openedGroup(groupId, currentUid()) } }

    fun observeMyFaithLeagues(uid: String): Flow<List<FaithLeagueSummary>> =
        summaries(uid, "faith") { it.meta?.optString("type").orEmpty().ifBlank { "SMALL_GROUP" } }

    private fun statsId(gid: String, uid: String) = sealedGroups.tag(gid, "stats", uid)
    private fun missionId(gid: String, uid: String) = sealedGroups.tag(gid, "mission", uid)

    suspend fun upsertFaithLeagueWeeklyStat(groupId: String, uid: String, stat: FaithLeagueWeeklyStatDoc) {
        val sid = statsId(groupId, uid) ?: return
        sealedGroups.setState(groupId, sid, com.holysteps.app.data.DocJson.toJson(stat).put("uid", uid).put("from", uid).put("name", stat.displayName).put("week", com.holysteps.app.data.currentWeekStart()), 14.0)
    }

    /** The per-member state docs of one kind: a doc counts when its id is tag(label, its member) (the iPhone layout). */
    private fun statesOf(m: Map<String, org.json.JSONObject>, t: String, gid: String): List<org.json.JSONObject> = m.mapNotNull { (sid, o) ->
        val u = o.optString("from").ifBlank { o.optString("uid") }
        if (u.isNotBlank() && sid == sealedGroups.tag(gid, t, u)) o.put("uid", u) else null
    }

    fun observeFaithLeagueWeeklyStats(groupId: String): Flow<List<Pair<String, FaithLeagueWeeklyStatDoc>>> =
        sealedGroups.observeState(groupId).map { m -> statesOf(m, "stats", groupId).map { it.optString("uid") to com.holysteps.app.data.DocJson.fromJson(it, FaithLeagueWeeklyStatDoc::class.java) } }

    /** One-shot read, used to compute the outgoing week's MVP right before rollover. */
    suspend fun readFaithLeagueWeeklyStatsOnce(groupId: String): List<Pair<String, FaithLeagueWeeklyStatDoc>> =
        statesOf(sealedGroups.readState(groupId), "stats", groupId).map { it.optString("uid") to com.holysteps.app.data.DocJson.fromJson(it, FaithLeagueWeeklyStatDoc::class.java) }

    /** Any current member may roll the group into a new week (the sealed meta). */
    suspend fun rolloverFaithLeagueWeek(groupId: String, newWeekStart: String, mvpUid: String) {
        sealedGroups.updateMeta(groupId) { it.put("weekStart", newWeekStart).put("mvpUid", mvpUid) }
    }

    /** Sets (or, with a blank name, ends) the group's mission step goal. */
    suspend fun setFaithLeagueMission(groupId: String, name: String, km: Int, why: String, start: String) {
        sealedGroups.updateMeta(groupId) { it.put("missionName", name).put("missionKm", km).put("missionWhy", why).put("missionStart", start) }
    }

    /** [sig] is not used for a sealed group (it can't be checked inside a box): a mission is a group goal only. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun upsertMissionSteps(groupId: String, uid: String, doc: MissionStepDoc, sig: String? = null) {
        val sid = missionId(groupId, uid) ?: return
        sealedGroups.setState(groupId, sid, com.holysteps.app.data.DocJson.toJson(doc).put("uid", uid).put("from", uid).put("name", doc.displayName), 120.0)
    }

    fun observeMissionSteps(groupId: String): Flow<List<Pair<String, MissionStepDoc>>> =
        sealedGroups.observeState(groupId).map { m -> statesOf(m, "mission", groupId).map { it.optString("uid") to com.holysteps.app.data.DocJson.fromJson(it, MissionStepDoc::class.java) } }


    // ── Family Faith Relay ───────────────────────────────────────────────────
    // Sealed: the family's name in meta; baton order, holder and streak in one state doc; the baton log as items (30 days).

    private fun batonId(gid: String) = sealedGroups.tag(gid, "baton")

    suspend fun createFamilyRelay(uid: String, displayName: String, name: String): Pair<String, String> {
        val c = sealedGroups.create(uid, "family", "RELAY", json("name" to name, "createdAt" to System.currentTimeMillis()), json("name" to displayName), gate = 2)
        batonId(c.gid)?.let { sealedGroups.setState(c.gid, it, json("t" to "baton", "order" to org.json.JSONArray(listOf(uid)), "currentHolderIndex" to 0, "streakDays" to 0), 400.0) }
        return c.gid to c.invite
    }

    suspend fun joinFamilyRelayByCode(uid: String, displayName: String, code: String): String? {
        val inv = SealedGroups.parseInvite(code, "RELAY") ?: return null
        return sealedGroups.join(uid, inv, json("name" to displayName), "family", goneAsError = true)
    }

    fun observeFamilyRelay(familyId: String): Flow<FamilyRelayDoc?> =
        kotlinx.coroutines.flow.combine(sealedGroups.observe(familyId), sealedGroups.observeMembers(familyId), sealedGroups.observeState(familyId)) { g, cards, state ->
            val m = g?.meta ?: return@combine null
            val baton = batonId(familyId)?.let { state[it] }
            val order = baton?.optJSONArray("order")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
            // Baton order: as kept in the sealed state, then anyone who joined since, in the order the group lists them.
            val uids = order.filter { it in g.memberUids } + g.memberUids.filter { it !in order }
            com.holysteps.app.data.DocJson.fromJson(baton, FamilyRelayDoc::class.java, mapOf(
                "name" to m.optString("name"), "memberUids" to uids, "memberNames" to uids.map { cardName(cards[it]).ifBlank { "Family member" } },
                "inviteCode" to shareable(g), "createdBy" to g.ownerUid, "createdAt" to m.optLong("createdAt")))
        }.onStart { runCatching { openedGroup(familyId, currentUid()) } }

    fun observeMyFamilyRelays(uid: String): Flow<List<FaithLeagueSummary>> =
        summaries(uid, "family") { "relay" }

    /** The baton fields (currentHolderIndex, streakDays, lastBatonPassAt, lastBatonPassDate) or the name. */
    suspend fun updateFamilyRelay(familyId: String, updates: Map<String, Any>) {
        (updates["name"] as? String)?.let { n -> sealedGroups.updateMeta(familyId) { it.put("name", n) } }
        val sid = batonId(familyId) ?: return
        val g = sealedGroups.read(familyId) ?: return
        val cur = sealedGroups.readState(familyId)[sid] ?: json("t" to "baton")
        val order = cur.optJSONArray("order")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        cur.put("order", org.json.JSONArray(order.filter { it in g.memberUids } + g.memberUids.filter { it !in order }))
        for ((k, v) in updates) if (k != "name") cur.put(k, v)
        sealedGroups.setState(familyId, sid, cur, 400.0)
    }

    suspend fun logBaton(familyId: String, entry: BatonLogEntryDoc) {
        sealedGroups.addItem(familyId, "baton", com.holysteps.app.data.DocJson.toJson(entry), 30.0, authorToken = false)
    }

    fun observeBatonLog(familyId: String, limit: Long = 20): Flow<List<BatonLogEntryDoc>> =
        sealedGroups.observeItems(familyId, "baton", limit).map { items ->
            items.map { com.holysteps.app.data.DocJson.fromJson(it.data, BatonLogEntryDoc::class.java) }.sortedByDescending { it.passedAt }
        }


    // ── Cycle Circles ─────────────────────────────────────────────────────────
    // Sealed: the circle's name in meta; posts as items (90 days). A named post carries the author's uid and name
    // inside the box; an anonymous one only the per-circle pseudonym. Either way the author deletes it with the token
    // kept on their phone, never with an owner record.

    suspend fun createCycleCircle(uid: String, displayName: String, name: String): Pair<String, String> {
        val c = sealedGroups.create(uid, "cycle", "CIRCLE", json("name" to name, "createdAt" to System.currentTimeMillis()), json("name" to displayName), gate = 1)
        return c.gid to c.invite
    }

    suspend fun joinCycleCircleByCode(uid: String, displayName: String, code: String): String? {
        val inv = SealedGroups.parseInvite(code, "CIRCLE") ?: return null
        return sealedGroups.join(uid, inv, json("name" to displayName), "cycle", goneAsError = true)
    }

    fun observeMyCycleCircles(uid: String): Flow<List<FaithLeagueSummary>> =
        summaries(uid, "cycle") { "circle" }

    fun observeCycleCircle(circleId: String): Flow<CycleCircleDoc?> =
        kotlinx.coroutines.flow.combine(sealedGroups.observe(circleId), sealedGroups.observeMembers(circleId)) { g, cards ->
            val m = g?.meta ?: return@combine null
            CycleCircleDoc(name = m.optString("name"), memberUids = g.memberUids, memberNames = g.memberUids.map { cardName(cards[it]).ifBlank { "A member" } },
                inviteCode = shareable(g), moderatorUid = g.ownerUid, createdAt = m.optLong("createdAt"))
        }.onStart { runCatching { openedGroup(circleId, currentUid()) } }

    /** Live posts, newest first. */
    fun observePosts(circleId: String, limit: Long = 100): Flow<List<Pair<String, CycleCirclePostDoc>>> =
        sealedGroups.observeItems(circleId, "post", limit).map { items ->
            items.map { it.id to com.holysteps.app.data.DocJson.fromJson(it.data, CycleCirclePostDoc::class.java,
                mapOf("createdAt" to it.data.optLong("ot", it.data.optLong("createdAt", it.at)))) }
        }

    suspend fun createPost(circleId: String, post: CycleCirclePostDoc) {
        sealedGroups.addItem(circleId, "post", json("from" to post.authorUid, "name" to post.authorName, "authorUid" to post.authorUid, "authorName" to post.authorName, "text" to post.text,
            "createdAt" to post.createdAt, "flagged" to post.flagged), 90.0)
    }

    /** An anonymous post: only the pseudonym inside the box; this phone's token (never an owner record) proves it's theirs. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun createAnonymousPost(circleId: String, uid: String, pseudonym: String, text: String, createdAt: Long, flagged: Boolean) {
        sealedGroups.addItem(circleId, "post", json("pseudonym" to pseudonym, "text" to text, "createdAt" to createdAt, "flagged" to flagged), 90.0)
    }

    /** Nothing to do any more: sealed posts have no owner record. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun deletePostOwner(circleId: String, postId: String) = Unit

    /** A sealed post can't be edited: hiding it removes it (the circle's owner may). A flag alone stays on this phone. */
    suspend fun moderatePost(circleId: String, postId: String, flagged: Boolean, hidden: Boolean) {
        if (hidden) sealedGroups.deleteItem(circleId, postId)
        else if (flagged) com.holysteps.app.data.SealedKeys.setFlag(app, "flagged:$circleId/$postId")
    }

    suspend fun deletePost(circleId: String, postId: String) { sealedGroups.deleteItem(circleId, postId) }


    // ── Habit Circles ─────────────────────────────────────────────────────────
    // Sealed: the habit, name, emoji and the rest of HabitCircleDoc in meta; each member's card (name, figure);
    // today's percent in state (14 days); check-ins (circle length + 30 days) and cheers (7 days) as items with ids
    // that are opaque tags, so a second check-in the same day is still caught.

    sealed class HabitJoinResult {
        data class Joined(val circleId: String) : HabitJoinResult()
        object NotFound : HabitJoinResult()
        object Full : HabitJoinResult()
        object Failed : HabitJoinResult()
        /** The invite's mailbox is closed or gone (the group moved to a new invite). */
        object Gone : HabitJoinResult()
    }

    private val habitSkip = setOf("memberUids", "inviteCode", "ownerUid")

    suspend fun createHabitCircle(uid: String, displayName: String, figure: Int, circle: HabitCircleDoc): Pair<String, String> {
        val meta = com.holysteps.app.data.DocJson.toJson(circle.copy(createdAt = System.currentTimeMillis()), skip = habitSkip)
        val c = sealedGroups.create(uid, "habit", "HABIT", meta, com.holysteps.app.data.DocJson.toJson(HabitMemberDoc(displayName, System.currentTimeMillis(), figure)).put("name", displayName), gate = 0)
        return c.gid to c.invite
    }

    suspend fun joinHabitCircleByCode(uid: String, displayName: String, figure: Int, code: String): HabitJoinResult {
        val inv = SealedGroups.parseInvite(code, "HABIT") ?: return HabitJoinResult.NotFound
        return try {
            val gid = sealedGroups.join(uid, inv, com.holysteps.app.data.DocJson.toJson(HabitMemberDoc(displayName, System.currentTimeMillis(), figure)).put("name", displayName), "habit", goneAsError = true)
            if (gid == null) HabitJoinResult.NotFound else HabitJoinResult.Joined(gid)
        } catch (e: SealedGroups.InviteGone) { HabitJoinResult.Gone
        } catch (e: com.holysteps.app.data.relay.RelayApi.RelayError) {
            Log.w(TAG, "joinHabitCircleByCode", e)
            if (e.code == 409) HabitJoinResult.Full else HabitJoinResult.Failed
        } catch (e: Exception) { Log.w(TAG, "joinHabitCircleByCode", e); HabitJoinResult.Failed }
    }

    /**
     * The group's owner takes [memberUid] out; the key is rotated and a new invite made, so they can't read anything new
     * and the old link can't bring them back. Returns the new invite (CODE-SECRET). The old collection/type arguments
     * are kept for the callers; a church's own space is handled with the church.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun removeMemberAndRenewCode(collection: String, type: String, id: String, ownerUid: String, memberUid: String, prefix: String): String {
        if (collection == "churches") return removeChurchMember(id, ownerUid, memberUid)
        if (collection == "familyRelays") {
            // Keep the baton with someone still in the relay.
            batonId(id)?.let { sid ->
                val cur = sealedGroups.readState(id)[sid]
                if (cur != null) {
                    val order = cur.optJSONArray("order")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
                    val i = order.indexOf(memberUid)
                    if (i >= 0) {
                        val holder = cur.optInt("currentHolderIndex")
                        val left = order.size - 1
                        cur.put("order", org.json.JSONArray(order.filter { it != memberUid }))
                        cur.put("currentHolderIndex", (if (holder > i) holder - 1 else holder).coerceIn(0, (left - 1).coerceAtLeast(0)))
                        sealedGroups.setState(id, sid, cur, 400.0)
                    }
                }
            }
        }
        return sealedGroups.remove(id, memberUid, ownerUid) ?: ""
    }

    /** Leaves a Faith League: my weekly numbers and mission steps go too. */
    suspend fun leaveFaithLeague(uid: String, groupId: String) {
        statsId(groupId, uid)?.let { runCatching { sealedGroups.deleteState(groupId, it) } }
        missionId(groupId, uid)?.let { runCatching { sealedGroups.deleteState(groupId, it) } }
        sealedGroups.leave(groupId, uid)
    }

    /** Leaves a cycle circle or a family relay (a relay keeps the baton with someone still in it). */
    suspend fun leaveNamedGroup(collection: String, id: String, uid: String) {
        if (collection == "familyRelays") batonId(id)?.let { sid ->
            sealedGroups.readState(id)[sid]?.let { cur ->
                val order = cur.optJSONArray("order")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
                val i = order.indexOf(uid)
                if (i >= 0 && order.size > 1) {
                    val newOrder = order.filter { it != uid }
                    val holder = cur.optInt("currentHolderIndex").mod(order.size)
                    cur.put("order", org.json.JSONArray(newOrder)).put("currentHolderIndex", (if (holder > i) holder - 1 else holder).mod(newOrder.size))
                    runCatching { sealedGroups.setState(id, sid, cur, 400.0) }
                }
            }
        }
        sealedGroups.leave(id, uid)
    }

    suspend fun leaveHabitCircle(uid: String, circleId: String) {
        progressId(circleId, uid)?.let { runCatching { sealedGroups.deleteState(circleId, it) } }
        sealedGroups.leave(circleId, uid)
    }

    /** The owner ends a friend streak: the friend is taken off (the key rotates), then the owner leaves. */
    suspend fun endFriendStreakAsOwner(uid: String, circleId: String, friendUid: String) {
        if (friendUid.isNotBlank() && friendUid != uid) runCatching { sealedGroups.remove(circleId, friendUid, uid) }
        leaveHabitCircle(uid, circleId)
    }

    suspend fun renameHabitCircle(circleId: String, name: String) { sealedGroups.updateMeta(circleId) { it.put("name", name) } }

    fun observeMyHabitCircles(uid: String): Flow<List<Pair<String, HabitCircleDoc>>> =
        sealedGroups.observeMine(uid, "habit").map { list ->
            list.mapNotNull { g -> g.meta?.let { m -> g.gid to com.holysteps.app.data.DocJson.fromJson(m, HabitCircleDoc::class.java,
                mapOf("memberUids" to g.memberUids, "inviteCode" to shareable(g), "ownerUid" to g.ownerUid)) } }.sortedBy { it.second.createdAt }
        }

    fun observeHabitMembers(circleId: String): Flow<Map<String, HabitMemberDoc>> =
        sealedGroups.observeMembers(circleId).map { cards ->
            cards.mapNotNull { (u, c) -> c.data?.let { u to com.holysteps.app.data.DocJson.fromJson(it, HabitMemberDoc::class.java, mapOf("displayName" to it.optString("displayName", it.optString("name")))) } }.toMap()
        }.onStart { runCatching { openedGroup(circleId, currentUid()) } }

    fun observeHabitCheckins(circleId: String, sinceDate: String): Flow<List<HabitCheckinDoc>> =
        sealedGroups.observeItems(circleId, "checkin", 500).map { items ->
            items.map { com.holysteps.app.data.DocJson.fromJson(it.data, HabitCheckinDoc::class.java) }.filter { it.date >= sinceDate }
        }

    fun observeHabitCheers(circleId: String, date: String): Flow<List<HabitCheerDoc>> =
        sealedGroups.observeItems(circleId, "cheer", 300).map { items ->
            items.map { com.holysteps.app.data.DocJson.fromJson(it.data, HabitCheerDoc::class.java) }.filter { it.date >= date }
        }

    private fun progressId(gid: String, uid: String) = sealedGroups.tag(gid, "progress", uid)

    fun observeHabitProgress(circleId: String): Flow<Map<String, com.holysteps.app.data.HabitProgressDoc>> =
        sealedGroups.observeState(circleId).map { m -> statesOf(m, "progress", circleId).associate { it.optString("uid") to com.holysteps.app.data.DocJson.fromJson(it, com.holysteps.app.data.HabitProgressDoc::class.java) } }

    /** My progress today in one circle (a percentage only). */
    suspend fun setHabitProgress(circleId: String, uid: String, p: com.holysteps.app.data.HabitProgressDoc) {
        val sid = progressId(circleId, uid) ?: return
        sealedGroups.setState(circleId, sid, com.holysteps.app.data.DocJson.toJson(p).put("uid", uid).put("from", uid), 14.0)
    }

    private suspend fun checkinTtl(circleId: String): Double =
        ((sealedGroups.read(circleId)?.meta?.optInt("days", 30) ?: 30).let { if (it <= 0) 365 else it } + 30).toDouble().coerceAtMost(399.0)

    private fun checkinItemId(circleId: String, date: String, uid: String) = sealedGroups.tag(circleId, "ci", date, uid)

    /** One check-in per member per day (the item id is an opaque tag of date and member). False if it already existed. */
    suspend fun habitCheckIn(circleId: String, checkin: HabitCheckinDoc): Boolean {
        val id = checkinItemId(circleId, checkin.date, checkin.uid) ?: return false
        if (com.holysteps.app.data.relay.RelayGroups.get(app, circleId)?.items?.containsKey(id) == true) return false
        sealedGroups.addItem(circleId, "checkin", com.holysteps.app.data.DocJson.toJson(checkin), checkinTtl(circleId), authorToken = true, id = id)
        return true
    }

    /** Deletes one's own check-in for [date] (with this phone's token). */
    suspend fun deleteHabitCheckIn(circleId: String, date: String, uid: String) {
        val id = checkinItemId(circleId, date, uid) ?: return
        sealedGroups.deleteItem(circleId, id)
    }

    suspend fun sendHabitCheer(circleId: String, cheer: HabitCheerDoc) {
        // One cheer per sender → recipient per day (the item id), so it can't be spammed.
        val id = sealedGroups.tag(circleId, "cheer", cheer.date, cheer.fromUid, cheer.toUid) ?: return
        if (com.holysteps.app.data.relay.RelayGroups.get(app, circleId)?.items?.containsKey(id) == true) return
        sealedGroups.addItem(circleId, "cheer", com.holysteps.app.data.DocJson.toJson(cheer), 7.0, authorToken = false, id = id)
    }


    // ── Reading together (Bible reading plans shared with friends) ──────────────
    // Sealed: name, plan and start in meta; each reader's card (name, joined); the days done in state; reflections
    // as items per day (90 days).

    private fun doneId(gid: String, uid: String) = sealedGroups.tag(gid, "done", uid)

    suspend fun createReadingGroup(uid: String, displayName: String, name: String, planId: String, startDate: String): Pair<String, String> {
        val now = System.currentTimeMillis()
        val c = sealedGroups.create(uid, "reading", "READ", json("name" to name, "planId" to planId, "startDate" to startDate, "createdAt" to now),
            json("name" to displayName, "displayName" to displayName, "joinedAt" to now), gate = 1)
        return c.gid to c.invite
    }

    /** The group joined, or null if the code isn't a reading group's. */
    suspend fun joinReadingGroupByCode(uid: String, displayName: String, code: String): String? {
        val inv = SealedGroups.parseInvite(code, "READ") ?: return null
        return sealedGroups.join(uid, inv, json("name" to displayName, "displayName" to displayName, "joinedAt" to System.currentTimeMillis()), "reading", goneAsError = true)
    }

    private fun readingDoc(g: SealedGroups.Group): com.holysteps.app.data.ReadingGroupDoc? = g.meta?.let { m ->
        com.holysteps.app.data.DocJson.fromJson(m, com.holysteps.app.data.ReadingGroupDoc::class.java,
            mapOf("memberUids" to g.memberUids, "inviteCode" to shareable(g), "ownerUid" to g.ownerUid))
    }

    fun observeReadingGroup(groupId: String): Flow<com.holysteps.app.data.ReadingGroupDoc?> =
        sealedGroups.observe(groupId).map { g -> g?.let { readingDoc(it) } }.onStart { runCatching { openedGroup(groupId, currentUid()) } }

    fun observeMyReadingGroups(uid: String): Flow<List<Pair<String, com.holysteps.app.data.ReadingGroupDoc>>> =
        sealedGroups.observeMine(uid, "reading").map { list -> list.mapNotNull { g -> readingDoc(g)?.let { g.gid to it } } }

    fun observeReadingMembers(groupId: String): Flow<List<Pair<String, com.holysteps.app.data.ReadingMemberDoc>>> =
        kotlinx.coroutines.flow.combine(sealedGroups.observeMembers(groupId), sealedGroups.observeState(groupId)) { cards, state ->
            val done = statesOf(state, "done", groupId).associateBy { it.optString("uid") }
            cards.mapNotNull { (u, c) ->
                val card = c.data ?: return@mapNotNull null
                val d = done[u]
                u to com.holysteps.app.data.ReadingMemberDoc(displayName = card.optString("displayName", card.optString("name")), joinedAt = card.optLong("joinedAt"),
                    done = d?.optJSONArray("done")?.let { a -> (0 until a.length()).map { a.optLong(it) } }.orEmpty(), updatedAt = d?.optLong("updatedAt") ?: 0L)
            }
        }

    suspend fun saveReadingProgress(groupId: String, uid: String, member: com.holysteps.app.data.ReadingMemberDoc) {
        val sid = doneId(groupId, uid) ?: return
        sealedGroups.setState(groupId, sid, json("from" to uid, "uid" to uid, "done" to org.json.JSONArray(member.done), "updatedAt" to member.updatedAt), 400.0)
    }

    /** One day's reflections, newest first. */
    fun observeReadingNotes(groupId: String, day: Int): Flow<List<Pair<String, com.holysteps.app.data.ReadingNoteDoc>>> =
        sealedGroups.observeItems(groupId, "note", 500).map { items ->
            items.filter { it.data.optLong("day", -1L) == day.toLong() }.map { it.id to com.holysteps.app.data.DocJson.fromJson(it.data, com.holysteps.app.data.ReadingNoteDoc::class.java) }.sortedByDescending { it.second.createdAt }
        }

    suspend fun addReadingNote(groupId: String, note: com.holysteps.app.data.ReadingNoteDoc) {
        sealedGroups.addItem(groupId, "note", com.holysteps.app.data.DocJson.toJson(note), 90.0)
    }

    suspend fun deleteReadingNote(groupId: String, noteId: String) { sealedGroups.deleteItem(groupId, noteId) }

    suspend fun renameReadingGroup(groupId: String, name: String) { sealedGroups.updateMeta(groupId) { it.put("name", name) } }

    suspend fun leaveReadingGroup(groupId: String, uid: String) {
        doneId(groupId, uid)?.let { runCatching { sealedGroups.deleteState(groupId, it) } }
        sealedGroups.leave(groupId, uid)
    }


    // ── Scripture Memory Duels (live) ───────────────────────────────────────
    // Searchers meet on the lobby board (entries live 2 minutes on the server). A duel itself is a 2-member relay group
    // whose secret is the duel id that the starter writes into the matched entry; rounds and answers are its state.
    // The duel id travels on the public lobby, so a live duel is private from the server, not from other searchers
    // (answers and scores only).

    private fun lobby() = com.holysteps.app.data.relay.RelayBoard.get(app, "duel-lobby", LOBBY_SECRET, 1)

    private fun lobbyEntries(): List<DuelQueueDoc> = lobby().items.value.values.filter { it.optString("t") == "q" }.map { o ->
        com.holysteps.app.data.DocJson.fromJson(o, DuelQueueDoc::class.java)
    }

    /** One lobby item id per search (a tombed id stays tombed on every phone), under this phone's author cap. */
    private fun lobbyId(uid: String): String = com.holysteps.app.data.SealedKeys.str(app, "lobbyEntry")
        ?: "q:$uid:${com.holysteps.app.data.relay.RelayCrypto.newItemId().take(8)}".also { com.holysteps.app.data.SealedKeys.setStr(app, "lobbyEntry", it) }

    suspend fun enterDuelQueue(entry: DuelQueueDoc) {
        lobby().putMine(com.holysteps.app.data.DocJson.toJson(entry).put("t", "q").put("id", lobbyId(entry.uid)).apply { remove("ah") }, 120)
    }

    suspend fun leaveDuelQueue(uid: String) {
        val id = com.holysteps.app.data.SealedKeys.str(app, "lobbyEntry") ?: return
        com.holysteps.app.data.SealedKeys.setStr(app, "lobbyEntry", null)
        runCatching { lobby().tombMine(id, 120) }
    }

    suspend fun readDuelQueue(excludingUid: String): List<DuelQueueDoc> {
        runCatching { lobby().sync() }
        val now = System.currentTimeMillis()
        return lobbyEntries().filter { it.uid.isNotBlank() && it.uid != excludingUid && now - it.queuedAt < DUEL_QUEUE_FRESH_MS }
    }

    private val sealedDuels by lazy { SealedGroups(app) }
    private fun duelGid(duelId: String) = com.holysteps.app.data.relay.RelayCrypto.box(duelId, 0, 0).groupId()

    /** The duel id is the duel's secret (26 characters); its group is made here and joined by the other player. */
    suspend fun createDuel(doc: DuelDoc, rounds: List<DuelRoundDoc>): String {
        val duelId = com.holysteps.app.data.relay.RelayCrypto.newSecret()
        val c = sealedDuels.create(currentUid(), "duel", "DUEL", json("name" to "duel"), json("name" to myName()), gate = 0, secretIn = duelId)
        sealedDuels.setState(c.gid, "duel", com.holysteps.app.data.DocJson.toJson(doc), 1.0)
        rounds.forEachIndexed { i, r -> sealedDuels.setState(c.gid, "r:$i", com.holysteps.app.data.DocJson.toJson(r), 1.0) }
        com.holysteps.app.data.SealedKeys.setStr(app, "duel:$duelId", c.gid)
        return duelId
    }

    private suspend fun ensureDuelJoined(duelId: String): String? {
        com.holysteps.app.data.SealedKeys.str(app, "duel:$duelId")?.let { if (com.holysteps.app.data.relay.RelayGroups.get(app, it) != null) return it }
        if (duelId.length != com.holysteps.app.data.relay.RelayCrypto.SECRET_CHARS) return null
        val gid = sealedDuels.join(currentUid(), SealedGroups.Invite("DUEL", duelId, duelGid(duelId), 0), json("name" to myName()), "duel") ?: return null
        com.holysteps.app.data.SealedKeys.setStr(app, "duel:$duelId", gid)
        return gid
    }

    /** The duel doc: its first state plus each later field change (fields are written one by one, newest wins). */
    private fun duelOf(state: Map<String, org.json.JSONObject>): DuelDoc? {
        val base = state["duel"] ?: return null
        val o = org.json.JSONObject(base.toString())
        state.filterKeys { it.startsWith("f:") }.forEach { (k, v) -> o.put(k.removePrefix("f:"), v.opt("v")) }
        return com.holysteps.app.data.DocJson.fromJson(o, DuelDoc::class.java)
    }

    private fun localDuels(): List<Pair<String, DuelDoc>> {
        val all = com.holysteps.app.data.relay.RelayGroups.groups.value.values.filter { it.kind == "duel" }
        return all.mapNotNull { g ->
            val id = com.holysteps.app.data.SealedKeys.secret(app, g.gid, 0) ?: return@mapNotNull null
            duelOf(g.state.mapValues { it.value.optJSONObject("data") ?: org.json.JSONObject() })?.let { id to it }
        }
    }

    /** My current non-completed duel, if any, with its id. */
    fun observeMyActiveDuelWithId(uid: String): Flow<Pair<String, DuelDoc>?> {
        com.holysteps.app.data.relay.RelayGroups.load(app)
        return sealedDuels.observeMine(uid, "duel").map {
            localDuels().filter { (_, d) -> d.status == DuelStatus.ACTIVE.name && (d.player1Uid == uid || d.player2Uid == uid) &&
                System.currentTimeMillis() - d.createdAt < DUEL_STALE_MS }.maxByOrNull { it.second.createdAt }
        }
    }

    fun observeDuel(duelId: String): Flow<DuelDoc?> = kotlinx.coroutines.flow.flow {
        val gid = ensureDuelJoined(duelId) ?: run { emit(null); return@flow }
        emitAll(sealedDuels.observeState(gid).map { duelOf(it) })
    }

    /** A duel someone just started with me as player 2: its id is in their lobby entry, matched to me. */
    suspend fun findNewDuelAsPlayer2(uid: String): Pair<String, DuelDoc>? {
        runCatching { lobby().sync() }
        val invite = lobbyEntries().filter { it.matchedUid == uid && it.duelId.length == com.holysteps.app.data.relay.RelayCrypto.SECRET_CHARS }
            .maxByOrNull { it.queuedAt } ?: return null
        val gid = ensureDuelJoined(invite.duelId) ?: return null
        sealedDuels.touch(gid)
        val d = duelOf(sealedDuels.readState(gid)) ?: return null
        return if (d.player2Uid == uid && d.status == DuelStatus.ACTIVE.name) invite.duelId to d else null
    }

    suspend fun readDuelOnce(duelId: String): DuelDoc? {
        val gid = ensureDuelJoined(duelId) ?: return null
        sealedDuels.touch(gid)
        return duelOf(sealedDuels.readState(gid))
    }

    suspend fun abandonDuel(duelId: String, uid: String) {
        updateDuel(duelId, mapOf("status" to DuelStatus.ABANDONED.name, "endedBy" to uid))
    }

    fun observeDuelRounds(duelId: String): Flow<List<DuelRoundDoc>> = kotlinx.coroutines.flow.flow {
        val gid = ensureDuelJoined(duelId) ?: run { emit(emptyList()); return@flow }
        emitAll(sealedDuels.observeState(gid).map { st ->
            st.keys.filter { it.startsWith("r:") && it.count { c -> c == ':' } == 1 }.sortedBy { it.removePrefix("r:").toIntOrNull() ?: 0 }.map { k ->
                val o = org.json.JSONObject(st[k].toString())
                for (side in listOf("player1", "player2")) st["$k:$side"]?.let { a -> o.put("${side}AnswerMs", a.optLong("ms")).put("${side}Correct", a.optInt("c")) }
                com.holysteps.app.data.DocJson.fromJson(o, DuelRoundDoc::class.java)
            }
        })
    }

    /** This player's own answer for a round: its own state entry, so it never overwrites the opponent's. */
    suspend fun writeDuelAnswer(duelId: String, roundIndex: Int, isPlayer1: Boolean, answerMs: Long, correct: Int) {
        val gid = ensureDuelJoined(duelId) ?: return
        val side = if (isPlayer1) "player1" else "player2"
        sealedDuels.setState(gid, "r:$roundIndex:$side", json("ms" to answerMs, "c" to correct), 1.0)
    }

    suspend fun updateDuel(duelId: String, updates: Map<String, Any>) {
        val gid = ensureDuelJoined(duelId) ?: return
        for ((k, v) in updates) sealedDuels.setState(gid, "f:$k", json("v" to v), 1.0)
    }

    // ── Duel challenges (shareable, played any time) ────────────────────────
    // Each challenge is a board whose secret comes from its code: the host's challenge item and one result per player.

    sealed class DcRead {
        data class Found(val challenge: com.holysteps.app.data.DcChallenge) : DcRead()
        object NotFound : DcRead()
        object Offline : DcRead()
    }

    enum class DcPost { POSTED, QUEUED, REJECTED }

    private fun dcBoard(code: String): com.holysteps.app.data.relay.RelayBoard {
        val cid = com.holysteps.app.data.DuelChallenge.cid(code)
        com.holysteps.app.data.SealedKeys.setStr(app, "dccode:$cid", code)
        return com.holysteps.app.data.relay.RelayBoard.get(app, "dc:$cid", "HOLYSTEPS-DC|$code", com.holysteps.app.data.DuelChallenge.OPEN_DAYS + 1)
    }

    private fun dcParse(code: String, items: Map<String, org.json.JSONObject>): com.holysteps.app.data.DcChallenge? {
        val m = items["meta"] ?: return null
        val mode = m.optString("mode").takeIf { it in com.holysteps.app.data.DuelChallenge.MODES } ?: return null
        val players = items.values.count { it.optString("t") == "res" }
        return com.holysteps.app.data.DcChallenge(com.holysteps.app.data.DuelChallenge.cid(code), mode, m.optInt("pv", 1), m.optInt("max"), players, m.optLong("expMs"), m.optString("cn"))
    }

    suspend fun createDuelChallenge(code: String, mode: String, max: Int, hostName: String, creatorToken: String): Long {
        val dc = com.holysteps.app.data.DuelChallenge
        val expMs = dc.expFor(now())
        val ok = dcBoard(code).put(org.json.JSONObject().put("t", "meta").put("id", "meta").put("mode", mode).put("pv", dc.POOL_VERSION).put("max", max)
            .put("cn", hostName).put("expMs", expMs).put("ah", dc.ah(creatorToken)), (expMs - now()) / 1000)
        if (!ok) throw IllegalStateException("Couldn't reach HolySteps. Try again.")
        return expMs
    }

    suspend fun getDuelChallenge(code: String): DcRead {
        val b = dcBoard(code)
        val before = b.items.value
        runCatching { b.sync() }
        val found = dcParse(code, b.items.value)
        return when {
            found != null -> DcRead.Found(found)
            before.isEmpty() && !com.holysteps.app.data.ConnectivityObserver.isOnlineNow(app) -> DcRead.Offline
            else -> DcRead.NotFound
        }
    }

    fun observeDuelChallenge(code: String): Flow<com.holysteps.app.data.DcChallenge?> = boardFlow(dcBoard(code)).map { dcParse(code, it) }

    fun observeDuelResults(code: String): Flow<List<com.holysteps.app.data.DuelChallenge.Row>> = boardFlow(dcBoard(code)).map { items ->
        val hostAh = items["meta"]?.optString("ah").orEmpty()
        val hidden = items.values.filter { it.optString("t") == "hide" && hostAh.isNotBlank() &&
            com.holysteps.app.data.DuelChallenge.ah(it.optString("proof")) == hostAh }.map { it.optString("pid") }.toSet()
        com.holysteps.app.data.DuelChallenge.sortRows(items.values.filter { it.optString("t") == "res" && it.optString("pid") !in hidden }.map { o ->
            com.holysteps.app.data.DuelChallenge.Row(o.optString("pid"), o.optInt("s"), o.optLong("ms"), o.optInt("c"), false, o.optString("n"), o.optLong("at"))
        }).take(50)
    }

    suspend fun duelResultExists(cid: String, pid: String): Boolean? = null

    suspend fun postDuelResult(code: String, expMs: Long, name: String, s: Int, ms: Long, c: Int, playerToken: String, onSettled: (DcPost) -> Unit): DcPost {
        val dc = com.holysteps.app.data.DuelChallenge
        val b = dcBoard(code)
        val cur = dcParse(code, b.items.value)
        if (cur != null && cur.max > 0 && cur.players >= cur.max) { onSettled(DcPost.REJECTED); return DcPost.REJECTED }
        val pid = dc.pid(dc.cid(code), playerToken)
        val ok = b.put(org.json.JSONObject().put("t", "res").put("id", "res:$pid").put("pid", pid).put("s", s).put("ms", ms).put("c", c)
            .put("n", name).put("ah", dc.ah(playerToken)), ((expMs - now()) / 1000).coerceAtLeast(60))
        val r = if (ok) DcPost.POSTED else DcPost.QUEUED
        onSettled(r)
        return r
    }

    suspend fun hideDuelResult(cid: String, pid: String, creatorToken: String) {
        val code = com.holysteps.app.data.SealedKeys.str(app, "dccode:$cid") ?: return
        dcBoard(code).put(org.json.JSONObject().put("t", "hide").put("id", "hide:$pid").put("pid", pid).put("proof", creatorToken))
    }

    // ── Active Partner Coaching (a 2-member relay group keyed by the pairing secret) ──

    private val pairGroups by lazy { SealedGroups(app) }

    /** Makes the pairing with [secret] (made on this phone; it also seals the tips). Returns (link id, code). */
    suspend fun createPartnerLink(uid: String, ownerName: String, secret: String): Pair<String, String> {
        val code = com.holysteps.app.data.generateInviteCode("LINK")
        val c = pairGroups.create(uid, "partner", "LINK", json("name" to "partner", "createdAt" to now(), "status" to "PENDING"), json("name" to ownerName),
            gate = 0, secretIn = secret, codeIn = code)
        return c.gid to code
    }

    suspend fun acceptPartnerLink(uid: String, partnerName: String, code: String, secret: String): String? {
        val gid = pairGroups.join(uid, SealedGroups.Invite(code, secret, null, null), json("name" to partnerName), "partner") ?: return null
        pairGroups.setState(gid, "status", json("status" to "ACCEPTED", "updatedAt" to now()), 400.0)
        return gid
    }

    private fun partnerDoc(g: SealedGroups.Group, cards: Map<String, SealedGroups.Card>, state: Map<String, org.json.JSONObject>): PartnerLinkDoc {
        val partner = g.memberUids.firstOrNull { it != g.ownerUid }.orEmpty()
        val status = state["status"]?.optString("status")?.ifBlank { null } ?: if (partner.isBlank()) "PENDING" else "ACCEPTED"
        return PartnerLinkDoc(g.ownerUid, cardName(cards[g.ownerUid]), partner, cardName(cards[partner]), status, g.inviteCode,
            g.meta?.optLong("createdAt") ?: g.at, state["status"]?.optLong("updatedAt") ?: g.at)
    }

    fun observeMyPartnerLinks(uid: String): Flow<List<Pair<String, PartnerLinkDoc>>> =
        pairGroups.observeMine(uid, "partner").map { list ->
            list.map { g ->
                val gl = com.holysteps.app.data.relay.RelayGroups.get(app, g.gid)
                val cards = gl?.cards.orEmpty().mapValues { (u, c) -> SealedGroups.Card(u, c.optJSONObject("data"), c.optString("pub"), 0) }
                val st = gl?.state.orEmpty().mapValues { it.value.optJSONObject("data") ?: org.json.JSONObject() }
                g.gid to partnerDoc(g, cards, st)
            }
        }

    suspend fun updatePartnerLinkStatus(linkId: String, status: String) {
        pairGroups.setState(linkId, "status", json("status" to status, "updatedAt" to now()), 400.0)
    }

    private fun tipContext(linkId: String, dateKey: String) = "holysteps-tip-v1|$linkId|$dateKey"

    /** The tip is sealed again with the pairing key inside the relay message, as before. */
    suspend fun writeDailyTip(linkId: String, dateKey: String, tip: PartnerDailyTipDoc, key: ByteArray) {
        val o = org.json.JSONObject()
            .put("tipText", tip.tipText).put("cyclePhaseLabel", tip.cyclePhaseLabel).put("sharePredictions", tip.sharePredictions)
            .put("daysToPeriod", tip.daysToPeriod).put("fertileLevel", tip.fertileLevel).put("pregnancyWeek", tip.pregnancyWeek)
        pairGroups.addItem(linkId, "tip", json("box" to com.holysteps.app.data.PairCrypto.seal(key, o, tipContext(linkId, dateKey)), "date" to dateKey,
            "generatedAt" to tip.generatedAt), 30.0, id = "tip-$dateKey")
    }

    private fun openTip(linkId: String, it: SealedGroups.Item, key: ByteArray): PartnerDailyTipDoc? {
        val date = it.data.optString("date")
        val o = com.holysteps.app.data.PairCrypto.open(key, it.data.optString("box"), tipContext(linkId, date)) ?: return null
        return PartnerDailyTipDoc(o.optString("tipText"), o.optString("cyclePhaseLabel"), it.data.optLong("generatedAt"), o.optBoolean("sharePredictions"),
            o.optInt("daysToPeriod", -1), o.optString("fertileLevel"), o.optInt("pregnancyWeek"))
    }

    fun observeDailyTip(linkId: String, dateKey: String, key: ByteArray): Flow<PartnerDailyTipDoc?> =
        pairGroups.observeItems(linkId, "tip", 60).map { items -> items.firstOrNull { it.data.optString("date") == dateKey }?.let { openTip(linkId, it, key) } }

    fun observeTipHistory(linkId: String, key: ByteArray, limit: Long = 14): Flow<List<PartnerDailyTipDoc>> =
        pairGroups.observeItems(linkId, "tip", 60).map { items -> items.mapNotNull { openTip(linkId, it, key) }.sortedByDescending { it.generatedAt }.take(limit.toInt()) }

    // ── Accountability partner (a 2-member relay group) ─────────────────────

    sealed class PartnerJoinResult {
        data class Joined(val pairId: String) : PartnerJoinResult()
        object NotFound : PartnerJoinResult()
        object Own : PartnerJoinResult()
        object Unavailable : PartnerJoinResult()
        object Failed : PartnerJoinResult()
    }

    suspend fun createPartnerPair(uid: String, secret: String): Pair<String, String> {
        val code = com.holysteps.app.data.generateInviteCode("PAIR")
        val c = pairGroups.create(uid, "pair", "PAIR", json("name" to "pair", "createdAt" to now()), json("name" to myName()), gate = 0, secretIn = secret, codeIn = code)
        return c.gid to code
    }

    suspend fun joinPartnerPairByCode(uid: String, code: String, secret: String): PartnerJoinResult {
        val gidGuess = com.holysteps.app.data.relay.RelayCrypto.box(secret, 0, 0).groupId()
        com.holysteps.app.data.relay.RelayGroups.get(app, gidGuess)?.let { g ->
            if (g.members == listOf(uid)) return PartnerJoinResult.Own
            if (uid in g.members) return PartnerJoinResult.Joined(gidGuess)
        }
        return try {
            val gid = pairGroups.join(uid, SealedGroups.Invite(code, secret, null, null), json("name" to myName()), "pair")
            if (gid == null) PartnerJoinResult.NotFound else PartnerJoinResult.Joined(gid)
        } catch (e: com.holysteps.app.data.relay.RelayApi.RelayError) {
            if (e.code == 409) PartnerJoinResult.Unavailable else PartnerJoinResult.Failed
        } catch (e: Exception) { PartnerJoinResult.Failed }
    }

    suspend fun leavePartnerPair(uid: String, pairId: String) {
        runCatching { pairGroups.deleteState(pairId, "share:$uid") }
        pairGroups.leave(pairId, uid)
    }

    fun observePartnerPair(pairId: String): Flow<com.holysteps.app.data.PairDoc?> = pairGroups.observe(pairId).map { g ->
        g?.let { com.holysteps.app.data.PairDoc(it.memberUids, it.ownerUid, it.inviteCode, it.meta?.optLong("createdAt") ?: it.at) }
    }

    private fun shareContext(pairId: String, uid: String) = "holysteps-share-v1|$pairId|$uid"
    private fun messageContext(pairId: String, id: String) = "holysteps-msg-v1|$pairId|$id"

    fun observePartnerShares(pairId: String, key: ByteArray): Flow<Map<String, com.holysteps.app.data.PartnerShareDoc>> =
        pairGroups.observeState(pairId).map { st ->
            st.filterKeys { it.startsWith("share:") }.mapNotNull { (k, v) ->
                val u = k.removePrefix("share:")
                val o = com.holysteps.app.data.PairCrypto.open(key, v.optString("box"), shareContext(pairId, u))
                    ?: com.holysteps.app.data.PairIdAlias.old(app, pairId, u)?.let { old -> com.holysteps.app.data.PairCrypto.open(key, v.optString("box"), shareContext(pairId, old)) }
                    ?: return@mapNotNull null
                u to com.holysteps.app.data.PartnerShareDoc(o.optString("displayName"), v.optLong("updatedAt"),
                    if (o.has("streakStart")) o.getLong("streakStart") else null, o.optString("lastCheckIn").takeIf { it.isNotBlank() })
            }.toMap()
        }

    private fun openMessage(pairId: String, it: SealedGroups.Item, key: ByteArray): com.holysteps.app.data.PartnerMessageDoc? {
        val o = com.holysteps.app.data.PairCrypto.open(key, it.data.optString("box"), messageContext(pairId, it.id)) ?: return null
        return com.holysteps.app.data.PartnerMessageDoc(it.data.optString("fromUid"), o.optString("kind"), o.optString("text"), it.data.optLong("createdAt"))
    }

    fun observePartnerMessages(pairId: String, key: ByteArray): Flow<List<com.holysteps.app.data.PartnerMessageDoc>> =
        pairGroups.observeItems(pairId, "msg", com.holysteps.app.data.PARTNER_FEED_SIZE.toLong()).map { items -> items.mapNotNull { openMessage(pairId, it, key) } }

    suspend fun publishPartnerShare(pairId: String, uid: String, fields: Map<String, Any>, key: ByteArray) {
        val o = org.json.JSONObject(); fields.filterKeys { it != "updatedAt" }.forEach { (k, v) -> o.put(k, v) }
        pairGroups.setState(pairId, "share:$uid", json("box" to com.holysteps.app.data.PairCrypto.seal(key, o, shareContext(pairId, uid)),
            "updatedAt" to (fields["updatedAt"] ?: System.currentTimeMillis())), 400.0)
    }

    suspend fun deletePartnerShare(pairId: String, uid: String) { pairGroups.deleteState(pairId, "share:$uid") }

    /** One message per sender, kind and hour (the item id). False if one of this kind was already sent this hour. */
    suspend fun sendPartnerMessage(pairId: String, msg: com.holysteps.app.data.PartnerMessageDoc, key: ByteArray): Boolean {
        val id = com.holysteps.app.data.partnerMessageId(msg.fromUid, com.holysteps.app.data.PairCrypto.tag(key, msg.kind), msg.createdAt)
        if (com.holysteps.app.data.relay.RelayGroups.get(app, pairId)?.items?.containsKey(id) == true) return false
        val box = com.holysteps.app.data.PairCrypto.seal(key, org.json.JSONObject().put("kind", msg.kind).put("text", msg.text), messageContext(pairId, id))
        pairGroups.addItem(pairId, "msg", json("fromUid" to msg.fromUid, "box" to box, "createdAt" to msg.createdAt), 30.0, id = id)
        return true
    }

    /** Messages newer than [sinceMs], for the background check. */
    suspend fun partnerMessagesSince(pairId: String, sinceMs: Long, key: ByteArray): List<com.holysteps.app.data.PartnerMessageDoc> {
        runCatching { com.holysteps.app.data.relay.RelayGroups.sync(app, pairId) }
        return pairGroups.observeItems(pairId, "msg", 50).first().mapNotNull { openMessage(pairId, it, key) }.filter { it.createdAt > sinceMs }.sortedBy { it.createdAt }
    }

    // ── Prayer Wall (a public board: ciphertext on the server for 7 days, kept on the phones for 7 days too, as the B4 consent says) ──

    private fun wall() = com.holysteps.app.data.relay.RelayBoard.get(app, "prayer-wall", WALL_SECRET, 7)
    private val wallLocal = kotlinx.coroutines.flow.MutableStateFlow(0)
    private fun wallChanged() { wallLocal.value = wallLocal.value + 1 }
    private fun postPath(id: String) = "testimonies/$id"
    private fun commentPath(postId: String, id: String) = "testimonies/$postId/comments/$id"

    private fun wallPosts(items: Map<String, org.json.JSONObject>, limit: Long): List<Pair<String, TestimonyPostDoc>> {
        val praying = items.values.filter { it.optString("t") == "pray" }.groupBy { it.optString("post") }
        val comments = items.values.filter { it.optString("t") == "c" }.groupBy { it.optString("post") }
        return items.values.filter { it.optString("t") == "post" }.map { o ->
            val id = o.optString("id")
            val pr = praying[id].orEmpty().sumOf { it.optInt("d", 1) }.coerceAtLeast(0)
            id to TestimonyPostDoc(authorName = o.optString("authorName"), anonymous = o.optBoolean("anonymous"), type = o.optString("type"),
                text = o.optString("text").take(600), createdAt = o.optLong("createdAt"), prayingCount = pr.toLong(),
                commentCount = comments[id].orEmpty().size.toLong(), flagged = o.optBoolean("flagged"),
                answered = o.optBoolean("answered"), answeredNote = o.optString("answeredNote").take(300))
        }.sortedByDescending { it.second.createdAt }.take(limit.toInt())
    }

    fun observeTestimonies(limit: Long = 100): Flow<List<Pair<String, TestimonyPostDoc>>> = boardFlow(wall(), 30_000L).map { wallPosts(it, limit) }

    fun observeMyTestimonyIds(uid: String): Flow<Set<String>> = wallLocal.map {
        com.holysteps.app.data.SealedKeys.tokenPaths(app, "testimonies/").map { it.removePrefix("testimonies/") }.filter { '/' !in it }.toSet()
    }

    fun observeMyPraying(uid: String): Flow<Set<String>> = wallLocal.map { com.holysteps.app.data.SealedKeys.praying(app) }

    fun observeMyCommentIds(uid: String, postId: String): Flow<Set<String>> = wallLocal.map {
        com.holysteps.app.data.SealedKeys.tokenPaths(app, "testimonies/$postId/comments/").map { it.substringAfterLast('/') }.toSet()
    }

    /** Without accounts there is no account age; reports count the same for everyone. */
    fun accountAgeMs(): Long = Long.MAX_VALUE / 4

    @Suppress("UNUSED_PARAMETER")
    suspend fun createTestimony(uid: String, post: TestimonyPostDoc) {
        val id = com.holysteps.app.data.relay.RelayCrypto.newItemId().take(20)
        com.holysteps.app.data.SealedKeys.newAuthorToken(app, postPath(id))   // marks the post as this phone's
        // The author cap (RelayBoard.putMine) replaces the "ah" placeholder: only its hash is published.
        val o = org.json.JSONObject(wallPostFields(post, "", now() + 7L * 86_400_000L)).put("t", "post").put("id", id).apply { remove("ah") }
        if (!wall().putMine(o)) throw IllegalStateException("Couldn't reach HolySteps. Your post is saved and will be sent when you're online.")
        wallChanged()
    }

    /** Posts made before author caps published ah = H(token): their cap chain is token with N = 1. */
    private fun adoptLegacyCap(id: String, token: String) {
        val held = wall().items.value[id]?.optString("ah").orEmpty()
        if (held == com.holysteps.app.data.SealedCrypto.authorHash(token)) com.holysteps.app.data.relay.BoardCap.adopt(app, "prayer-wall", id, token, 1)
    }

    suspend fun deleteTestimony(postId: String) {
        val t = com.holysteps.app.data.SealedKeys.token(app, postPath(postId))
        if (t != null) { adoptLegacyCap(postId, t); wall().tombMine(postId) }
        com.holysteps.app.data.SealedKeys.forgetToken(app, postPath(postId)); wallChanged()
    }

    suspend fun setTestimonyAnswered(postId: String, answered: Boolean, note: String) {
        val t = com.holysteps.app.data.SealedKeys.token(app, postPath(postId)) ?: return
        // An edit of the post itself, under its author cap (a separate "ans" item could be forged by anyone).
        val cur = wall().items.value[postId] ?: return
        adoptLegacyCap(postId, t)
        val o = org.json.JSONObject(cur.toString()).put("answered", answered).put("answeredNote", note.take(300)).put("at", now())
        o.remove("ah"); o.remove("n")
        wall().putMine(o)
    }

    /** "I'm praying": +1 or -1 on the board; who prays is kept only on this phone. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun togglePraying(postId: String, uid: String, currentlyPraying: Boolean) {
        val mine = com.holysteps.app.data.SealedKeys.praying(app)
        if (currentlyPraying && postId !in mine) return
        wall().put(org.json.JSONObject().put("t", "pray").put("id", "pray:" + com.holysteps.app.data.relay.RelayCrypto.newItemId().take(16)).put("post", postId)
            .put("d", if (currentlyPraying) -1 else 1))
        com.holysteps.app.data.SealedKeys.setPraying(app, if (currentlyPraying) mine - postId else mine + postId)
        wallChanged()
    }

    /** A Report button's report: the item goes to the moderators' queue (v2/report), with no reporter id. */
    suspend fun fileReport(fields: Map<String, Any>) {
        val o = org.json.JSONObject(); fields.forEach { (k, v) -> o.put(k, v.toString()) }
        // The reported item is hidden here at once; the moderators' copy goes sealed to their key (RELAY-API.md "reports").
        fields["refPath"]?.toString()?.substringAfterLast('/')?.let { wall().hideLocally(it) }
        com.holysteps.app.data.relay.ContentReports.send(app, o)
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun reportTestimony(postId: String, uid: String, counts: Boolean) = Unit

    fun observeTestimonyComments(postId: String, limit: Long = 200): Flow<List<Pair<String, TestimonyCommentDoc>>> = boardFlow(wall(), 30_000L).map { items ->
        items.values.filter { it.optString("t") == "c" && it.optString("post") == postId }.map { o ->
            o.optString("id").substringAfterLast(':') to TestimonyCommentDoc(authorName = o.optString("authorName"), anonymous = o.optBoolean("anonymous"),
                text = o.optString("text").take(600), createdAt = o.optLong("createdAt"), flagged = o.optBoolean("flagged"))
        }.sortedBy { it.second.createdAt }.take(limit.toInt())
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun addTestimonyComment(uid: String, postId: String, comment: TestimonyCommentDoc) {
        val id = com.holysteps.app.data.relay.RelayCrypto.newItemId().take(20)
        com.holysteps.app.data.SealedKeys.newAuthorToken(app, commentPath(postId, id))
        wall().putMine(org.json.JSONObject().put("t", "c").put("id", "c:$id").put("post", postId).put("authorName", if (comment.anonymous) "" else comment.authorName)
            .put("anonymous", comment.anonymous).put("text", comment.text.take(600)).put("createdAt", comment.createdAt).put("flagged", comment.flagged))
        wallChanged()
    }

    suspend fun deleteTestimonyComment(postId: String, commentId: String, mine: Boolean) {
        val t = com.holysteps.app.data.SealedKeys.token(app, commentPath(postId, commentId)) ?: return
        adoptLegacyCap("c:$commentId", t)
        wall().tombMine("c:$commentId")
        com.holysteps.app.data.SealedKeys.forgetToken(app, commentPath(postId, commentId)); wallChanged()
    }

    // ── Church (a church space: a relay group of up to 200 members) ─────────
    // Name, leaders, challenge and center in the meta; each member's card; sermons as items; steps, care, buddies and
    // prayer squares as state. The church id is the group id.

    private val churches by lazy { SealedGroups(app) }

    suspend fun createChurch(uid: String, displayName: String, name: String): Pair<String, String> {
        val c = churches.create(uid, "church", "CHURCH", json("name" to name, "createdAt" to now()), json("name" to displayName, "joinedAt" to now()), gate = 0)
        churches.setAdmins(c.gid, listOf(uid))
        com.holysteps.app.data.SealedKeys.setStr(app, "church:${c.gid}", c.gid)
        return c.gid to c.invite
    }

    private fun churchGid(churchId: String): String? = churchId.takeIf { com.holysteps.app.data.relay.RelayGroups.get(app, it) != null }

    suspend fun joinChurchByCode(uid: String, displayName: String, code: String): String? {
        val inv = SealedGroups.parseInvite(code, "CHURCH") ?: return null
        val gid = churches.join(uid, inv, json("name" to displayName, "joinedAt" to now()), "church", goneAsError = true) ?: return null
        com.holysteps.app.data.SealedKeys.setStr(app, "church:$gid", gid)
        return gid
    }

    private fun cupBoard() = com.holysteps.app.data.relay.RelayBoard.get(app, "church-cup", "HOLYSTEPS-CHURCH-CUP-V1", 14)

    /** The Church Cup board: each church's leader posts its average; every phone ranks them. */
    fun observeCupStandings(): Flow<com.holysteps.app.data.CupStandings?> = boardFlow(cupBoard(), 60_000L).map { items ->
        val rows = items.values.filter { it.optString("t") == "cup" }.map { o ->
            com.holysteps.app.data.CupRow(o.optString("id"), o.optString("name").take(60), o.optLong("avg"), o.optLong("total"), o.optInt("walkers"),
                o.optString("start"), o.optString("end"))
        }.sortedByDescending { it.avgSteps }
        if (rows.isEmpty()) null else com.holysteps.app.data.CupStandings(items.values.maxOf { it.optLong("at") }, java.time.LocalDate.now().toString(), rows)
    }

    private fun churchDoc(g: SealedGroups.Group): com.holysteps.app.data.ChurchDoc? = g.meta?.let { m ->
        com.holysteps.app.data.ChurchDoc(name = m.optString("name"), ownerUid = g.ownerUid, adminUids = g.adminUids.ifEmpty { listOf(g.ownerUid) },
            memberUids = g.memberUids, inviteCode = shareable(g), createdAt = m.optLong("createdAt"),
            planLinked = m.optBoolean("planLinked"),
            challenge = m.optJSONObject("challenge")?.let { com.holysteps.app.data.DocJson.fromJson(it, com.holysteps.app.data.ChurchChallenge::class.java) },
            center = m.optJSONObject("center")?.let { com.holysteps.app.data.ChurchCenter(it.optDouble("lat"), it.optDouble("lon")) })
    }

    fun observeChurch(churchId: String): Flow<com.holysteps.app.data.ChurchDoc?> =
        churches.observe(churchId).map { g -> g?.let { churchDoc(it) } }.onStart { runCatching { openedGroup(churchId, currentUid()) } }

    fun observeMyChurches(uid: String): Flow<List<Pair<String, com.holysteps.app.data.ChurchDoc>>> =
        churches.observeMine(uid, "church").map { list -> list.mapNotNull { g -> churchDoc(g)?.let { g.gid to it } } }

    fun observeChurchMembers(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.ChurchMemberDoc>>> =
        kotlinx.coroutines.flow.combine(churches.observeMembers(churchId), churches.observeState(churchId)) { cards, state ->
            val ms = statesOf(state, "member", churchId).associateBy { it.optString("uid") }
            cards.map { (u, c) ->
                val st = ms[u]
                val steps = state["steps:$u"]
                u to com.holysteps.app.data.ChurchMemberDoc(displayName = cardName(c), joinedAt = c.data?.optLong("joinedAt") ?: 0L,
                    shareSteps = steps?.optBoolean("shareSteps") ?: false, weekKey = steps?.optString("weekKey").orEmpty(), weekSteps = steps?.optLong("weekSteps") ?: 0L,
                    challengeKey = steps?.optString("challengeKey").orEmpty(), challengeSteps = steps?.optLong("challengeSteps") ?: 0L, stepsAt = steps?.optLong("stepsAt") ?: 0L,
                    sermonId = st?.optString("sermonId").orEmpty(), sermonDays = st?.optInt("sermonDays") ?: 0, path = st?.optInt("path") ?: 0)
            }
        }

    fun observeSermons(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.SermonDoc>>> =
        churches.observeItems(churchId, "sermons", 200).map { items ->
            items.map { it.id to com.holysteps.app.data.DocJson.fromJson(it.data, com.holysteps.app.data.SermonDoc::class.java) }
                .sortedByDescending { it.second.date }.take(52)
        }

    /** Posts a new sermon ([sermonId] blank) or saves changes to one (same id). Members keep sermons for a year. */
    suspend fun saveSermon(churchId: String, sermonId: String, sermon: com.holysteps.app.data.SermonDoc) {
        churches.addItem(churchId, "sermons", com.holysteps.app.data.DocJson.toJson(sermon), 380.0, id = sermonId.ifBlank { null })
    }

    suspend fun deleteSermon(churchId: String, sermonId: String) { churches.deleteItem(churchId, sermonId) }

    suspend fun setChurchLeaders(churchId: String, adminUids: List<String>) { churches.setAdmins(churchId, adminUids) }

    /** Church plans are member passes from the buyer's phone now (EntStore); a church only shows that it has one. */
    suspend fun setChurchPlanCode(churchId: String, code: String) {
        churches.updateMeta(churchId) { it.put("planLinked", code.isNotBlank()) }
    }

    suspend fun setChurchChallenge(churchId: String, challenge: com.holysteps.app.data.ChurchChallenge?) {
        churches.updateMeta(churchId) { m ->
            if (challenge == null) m.remove("challenge") else m.put("challenge", com.holysteps.app.data.DocJson.toJson(challenge))
        }
    }

    suspend fun updateChurchMemberSteps(churchId: String, uid: String, share: Boolean, weekKey: String, weekSteps: Long, challengeKey: String, challengeSteps: Long, sig: String? = null) {
        churches.setState(churchId, "steps:$uid", json("shareSteps" to share, "weekKey" to weekKey, "weekSteps" to weekSteps.coerceIn(0, com.holysteps.app.data.ChurchStats.MAX_WEEK_STEPS),
            "challengeKey" to challengeKey, "challengeSteps" to challengeSteps.coerceIn(0, com.holysteps.app.data.ChurchStats.MAX_CHALLENGE_STEPS), "stepsAt" to now()), 60.0)
        postCupRow(churchId)
    }

    /** A leader's phone posts the church's Cup row (name, average, total, walkers) while a cup challenge runs. */
    private suspend fun postCupRow(churchId: String) = runCatching {
        val g = churches.read(churchId) ?: return@runCatching
        val me = currentUid()
        val doc = churchDoc(g) ?: return@runCatching
        val ch = doc.challenge ?: return@runCatching
        if (!ch.cup || !doc.isLeader(me)) return@runCatching
        val st = churches.readState(churchId)
        val walkers = g.memberUids.mapNotNull { st["steps:$it"] }.filter { it.optBoolean("shareSteps") && it.optString("challengeKey").isNotBlank() }
        val total = walkers.sumOf { it.optLong("challengeSteps") }
        val key = com.holysteps.app.data.Vault.hex(com.holysteps.app.data.Vault.sha256("cup|$churchId".toByteArray())).take(20)
        // Any of the church's leaders may post its row: a cap only members can make (from the church id, which is never
        // published), stepped by the hour (RelayBoard.putMine shared).
        val cap = com.holysteps.app.data.relay.BoardCap.h("hs-cup-cap-v1|$churchId")
        cupBoard().putMine(json("t" to "cup", "id" to key, "name" to doc.name, "avg" to if (walkers.isEmpty()) 0L else total / walkers.size, "total" to total,
            "walkers" to walkers.size, "start" to ch.startDate, "end" to ch.endDate), 7L * 86_400, shared = cap)
    }

    private suspend fun setMemberState(churchId: String, uid: String, change: (org.json.JSONObject) -> Unit) {
        val sid = churches.tag(churchId, "member", uid) ?: return
        val cur = churches.readState(churchId)[sid] ?: json("from" to uid, "uid" to uid)
        change(cur)
        churches.setState(churchId, sid, cur, 400.0)
    }

    suspend fun setSermonWeek(churchId: String, uid: String, sermonId: String, days: Int) =
        setMemberState(churchId, uid) { it.put("sermonId", sermonId).put("sermonDays", days.coerceIn(0, 31)) }

    suspend fun setNewcomerPath(churchId: String, uid: String, path: Int) = setMemberState(churchId, uid) { it.put("path", path.coerceIn(0, 7)) }

    private fun careId(gid: String, uid: String) = churches.tag(gid, "care", uid)

    fun observeMyCare(churchId: String, uid: String): Flow<com.holysteps.app.data.ChurchCareDoc?> =
        churches.observeState(churchId).map { m -> careId(churchId, uid)?.let { m[it] }?.let { com.holysteps.app.data.DocJson.fromJson(it, com.holysteps.app.data.ChurchCareDoc::class.java) } }

    fun observeChurchCare(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.ChurchCareDoc>>> =
        churches.observeState(churchId).map { m -> statesOf(m, "care", churchId).map { it.optString("uid") to com.holysteps.app.data.DocJson.fromJson(it, com.holysteps.app.data.ChurchCareDoc::class.java) } }

    @Suppress("UNUSED_PARAMETER")
    suspend fun setMyCare(churchId: String, uid: String, optIn: Boolean, name: String, lastActive: String, exists: Boolean) {
        val sid = careId(churchId, uid) ?: return
        val cur = churches.readState(churchId)[sid] ?: json()
        churches.setState(churchId, sid, cur.put("from", uid).put("uid", uid).put("optIn", optIn).put("name", name.take(160)).put("lastActive", lastActive), 60.0)
    }

    suspend fun markCareChecked(churchId: String, memberUid: String, byUid: String, day: String) {
        val sid = careId(churchId, memberUid) ?: return
        val cur = churches.readState(churchId)[sid] ?: return
        churches.setState(churchId, sid, cur.put("checkedAt", day).put("checkedBy", byUid), 60.0)
    }

    fun observeBuddies(churchId: String, uid: String, leader: Boolean): Flow<List<Pair<String, com.holysteps.app.data.CareBuddyDoc>>> =
        churches.observeState(churchId).map { m ->
            m.filterValues { it.optString("t") == "buddy" }.map { (sid, o) -> sid to com.holysteps.app.data.DocJson.fromJson(o, com.holysteps.app.data.CareBuddyDoc::class.java) }
                .filter { leader || it.second.has(uid) }
        }

    suspend fun createBuddies(churchId: String, doc: com.holysteps.app.data.CareBuddyDoc) {
        val sid = churches.tag(churchId, "buddy", java.util.UUID.randomUUID().toString()) ?: return
        churches.setState(churchId, sid, com.holysteps.app.data.DocJson.toJson(doc.copy(aName = doc.aName.take(160), bName = doc.bName.take(160), callWeeks = 0L, lastCall = "")).put("t", "buddy"), 400.0)
    }

    suspend fun markBuddyCall(churchId: String, pairId: String, callWeeks: Long, day: String) {
        val cur = churches.readState(churchId)[pairId] ?: return
        churches.setState(churchId, pairId, cur.put("callWeeks", callWeeks).put("lastCall", day), 400.0)
    }

    suspend fun endBuddies(churchId: String, pairId: String) { churches.deleteState(churchId, pairId) }

    suspend fun setChurchCenter(churchId: String, center: com.holysteps.app.data.ChurchCenter) {
        churches.updateMeta(churchId) { it.put("center", json("lat" to center.lat, "lon" to center.lon)) }
    }

    /** Each member's walks per square are their own state entry; the map adds them up. */
    fun observePrayerSquares(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.PrayerSquareDoc>>> =
        churches.observeState(churchId).map { m ->
            m.filterKeys { it.startsWith("sq:") }.entries.groupBy { it.key.removePrefix("sq:").substringBefore('|') }.map { (sq, list) ->
                sq to com.holysteps.app.data.PrayerSquareDoc(list.sumOf { it.value.optLong("walks") }, list.maxOf { it.value.optString("lastDay") })
            }
        }

    suspend fun addPrayerWalk(churchId: String, squares: Collection<String>, day: String): Int {
        val me = currentUid()
        val st = churches.readState(churchId)
        var added = 0
        for (sq in squares) {
            val sid = "sq:$sq|$me"
            val walks = (st[sid]?.optLong("walks") ?: 0L) + 1
            runCatching { churches.setState(churchId, sid, json("walks" to walks, "lastDay" to day), 400.0); added++ }
        }
        return added
    }

    /** A church plan's buyer holds it on their phone (EntStore); members get passes from that phone. */
    suspend fun isChurchPlanBuyer(uid: String): Boolean = com.holysteps.app.data.EntStore.ownsSeats(app)
    suspend fun churchPlanCode(churchId: String): String = ""
    suspend fun readLicense(code: String): LicenseDoc? = null

    suspend fun renameChurch(churchId: String, name: String) { churches.updateMeta(churchId) { it.put("name", name) } }

    suspend fun leaveChurch(churchId: String, uid: String) {
        careId(churchId, uid)?.let { runCatching { churches.deleteState(churchId, it) } }
        runCatching { churches.deleteState(churchId, "steps:$uid") }
        churches.leave(churchId, uid)
        com.holysteps.app.data.SealedKeys.setStr(app, "church:$churchId", null)
    }

    /** Closing a church space: the mailbox closes and every phone drops it at its next fetch. */
    suspend fun deleteChurch(churchId: String) {
        val epoch = com.holysteps.app.data.relay.RelayGroups.get(app, churchId)?.epoch ?: 0
        churches.relayBox(churchId)?.let { runCatching { com.holysteps.app.data.relay.RelayApi.close(it, com.holysteps.app.data.relay.RelayClose.cap(app, churchId, epoch)) } }
        com.holysteps.app.data.relay.RelayGroups.forget(app, churchId)
    }

    private suspend fun removeChurchMember(churchId: String, ownerUid: String, memberUid: String): String =
        churches.remove(churchId, memberUid, ownerUid) ?: ""
}

/** How recently a searcher must have refreshed its place in the duel lobby to be matched. */
private const val DUEL_QUEUE_FRESH_MS = 20_000L
/** How many cohorts a league tier is split into each week (LEAGUE_CAPACITY each, about). */
/** A duel older than this that never finished is treated as over. */
private const val DUEL_STALE_MS = 15 * 60_000L

/** The account's private profile fields (users/{uid}); see FirebaseRepository.upsertPublicProfile. */
object ProfileFields {
    const val LEAGUE_OPT_IN = "leagueOptIn"
    val OLD_TOTALS = listOf("weeklySteps", "prayerStreak")
    @Suppress("UNUSED_PARAMETER")
    fun privateProfile(displayName: String, duelRating: Int, lastActiveAt: Long, appVersion: String, adultConfirmed: Boolean = false): Map<String, Any> = mapOf(
        "duelRating" to duelRating, "appVersion" to appVersion, "adultConfirmed" to adultConfirmed)
    val OLD_PERSONAL = listOf("displayName", "lastActiveAt")
}
