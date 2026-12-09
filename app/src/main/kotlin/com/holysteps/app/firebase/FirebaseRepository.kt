package com.holysteps.app.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.Filter
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await

/**
 * Thin, coroutine-friendly wrapper around Cloud Firestore for every
 * Firebase-backed social feature. There is no Cloud Functions backend — every
 * write here is issued directly by the signed-in client and shaped entirely
 * by app/firestore.rules. Each function's doc comment notes which rule it
 * relies on when that isn't obvious from the code.
 *
 * Snapshot listeners are exposed as [Flow] via callbackFlow (one Firestore
 * listener per Flow collector, removed in awaitClose). One-shot reads/writes
 * are plain suspend functions using the Play Services Task.await() bridge.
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

    private val db get() = Firebase.firestore

    /** Deserializes defensively: one malformed or unexpected-shape document
     *  (a field type that doesn't match the POJO, a half-written doc, etc.)
     *  is skipped instead of thrown. This matters more than a normal try/catch
     *  would suggest — snapshot-listener callbacks run on Firestore's own
     *  internal thread, outside Kotlin's structured concurrency, so an
     *  uncaught exception here doesn't land in a coroutine's exception
     *  handler at all; it can crash the whole app on an uncaught-exception
     *  thread instead of just failing one listener. */
    private fun <T> DocumentSnapshot.toObjectSafe(clazz: Class<T>): T? =
        try { toObject(clazz) } catch (e: Exception) { Log.w(TAG, "toObjectSafe(${clazz.simpleName}) on ${id}", e); null }

    companion object {
        private const val TAG = "FirebaseRepository"

        // The Firestore Android SDK caches reads/writes locally by default, but we
        // make that explicit (and give it an unlimited on-device cache, same as the
        // SDK default) so offline behavior is an intentional product decision, not
        // an accident of defaults that could silently change in a future SDK bump.
        // Settings can only be applied once, before any other Firestore call in this
        // process — guarded so a second FirebaseRepository() instance is a no-op.
        @Volatile private var persistenceConfigured = false

        private fun ensureOfflinePersistence() {
            if (persistenceConfigured) return
            synchronized(this) {
                if (persistenceConfigured) return
                try {
                    Firebase.firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(
                            PersistentCacheSettings.newBuilder()
                                .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                                .build()
                        )
                        .build()
                } catch (e: Exception) {
                    // Settings must be applied before the first Firestore call in this
                    // process; if something already touched it, the SDK's own default
                    // (persistence already on) still applies, so this is safe to ignore.
                    Log.w(TAG, "Firestore offline-cache settings already applied elsewhere", e)
                }
                persistenceConfigured = true
            }
        }
    }

    init {
        ensureOfflinePersistence()
    }

    // ── Users (public gamification profile) ─────────────────────────────────

    /** Called from several places (identity bootstrap, duel-rating settlement)
     *  with a freshly-constructed [PublicUserDoc] that only fills in the
     *  gamification fields it knows about — isPremium/subscriptionPlan/
     *  premiumSince/banned/adminGrantedPremium on that object are always their
     *  Kotlin defaults here, never real values. Passing the *whole data class*
     *  to `.set(doc, merge())` would still serialize those default values and
     *  merge-overwrite them onto the document — Firestore's merge only skips
     *  fields that are genuinely absent from what you hand it, and every
     *  property of a data class is always present. So this writes an explicit
     *  field map containing only the five fields this call site actually owns;
     *  premium fields (written only by the server or a valid license redemption)
     *  and banned/adminGrantedPremium (owned by the admin console) are left
     *  completely untouched no matter what [doc] contains. */
    suspend fun upsertPublicProfile(uid: String, doc: PublicUserDoc, clearOldTotals: Boolean = false) {
        db.collection("users").document(uid).set(
            ProfileFields.privateProfile(doc.displayName, doc.duelRating, doc.lastActiveAt, doc.appVersion, doc.adultConfirmed) +
                // Step totals and the prayer streak are no longer kept on the account (S15; nothing reads them): the
                // values earlier versions sent are deleted once (firestore.rules NO_PROFILE_TOTALS needs them gone).
                (if (clearOldTotals) ProfileFields.OLD_TOTALS.associateWith { FieldValue.delete() } else emptyMap()),
            com.google.firebase.firestore.SetOptions.merge()
        ).await()
        // The only part of the account other people can read: name + duel rating. Written separately so a problem
        // here can never stop the private profile above from syncing.
        try {
            db.collection("publicProfiles").document(uid).set(
                mapOf(
                    "displayName" to doc.displayName.take(100),
                    "duelRating" to doc.duelRating.coerceIn(100, 3000)
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
        } catch (e: Exception) { Log.w(TAG, "publicProfiles sync failed (non-fatal)", e) }
    }

    fun observeUser(uid: String): Flow<PublicUserDoc?> = docFlow("users", uid, PublicUserDoc::class.java)

    /** The plan (0-7) a license switches on, read from the license itself; null when it can't be read. */
    suspend fun licenseTierOf(code: String): Int? = try {
        db.collection("licenses").document(code).get().await().toObjectSafe(LicenseDoc::class.java)?.tier
    } catch (e: Exception) { Log.w(TAG, "licenseTierOf failed", e); null }

    /** Another player's public profile (name + duel rating). Null when they have none yet or it can't be read. */
    suspend fun readPublicProfileOnce(uid: String): PublicProfileDoc? = try {
        db.collection("publicProfiles").document(uid).get().await().toObjectSafe(PublicProfileDoc::class.java)
    } catch (e: Exception) { Log.w(TAG, "readPublicProfileOnce failed", e); null }

    // ── Legal consent ──────────────────────────────────────────────────────

    /** Saves which version of the Terms + Privacy Policy this account accepted. Returns true when it is stored. */
    suspend fun recordLegalConsent(uid: String, version: String, appVersion: String): Boolean = try {
        db.collection("consents").document(uid).set(
            mapOf("uid" to uid, "version" to version, "acceptedAt" to System.currentTimeMillis(), "appVersion" to appVersion)
        ).await()
        true
    } catch (e: Exception) { Log.w(TAG, "recordLegalConsent failed (will retry next launch)", e); false }

    // ── Account deletion ────────────────────────────────────────────────────

    /** Files this account's deletion request (one per account; the admin console erases the data).
     *  firestore.rules makes it create-only, so a second attempt is denied, which just means one already exists. */
    suspend fun requestAccountDeletion(uid: String, appVersion: String): Boolean {
        val ref = db.collection("deletionRequests").document(uid)
        return try {
            ref.set(mapOf("uid" to uid, "requestedAt" to System.currentTimeMillis(), "appVersion" to appVersion)).await()
            true
        } catch (e: Exception) {
            Log.w(TAG, "requestAccountDeletion: checking for an existing request", e)
            hasDeletionRequest(uid)
        }
    }

    suspend fun hasDeletionRequest(uid: String): Boolean =
        try { db.collection("deletionRequests").document(uid).get().await().exists() } catch (e: Exception) { false }

    // ── Licenses (admin-issued comp/gift access codes) ──────────────────────

    /** Attempts to redeem [code] for [uid]: a single atomic transaction that
     *  both consumes one redemption on /licenses/{code} and grants comp
     *  access on /users/{uid}. There's no Cloud Functions backend, so
     *  firestore.rules — not this function — is what actually enforces "not
     *  revoked / not expired / under capacity / not already redeemed by this
     *  account"; this does the same checks locally first purely to return a
     *  specific, friendly [LicenseRedeemResult] instead of a raw permission
     *  error, and Firestore will reject the write regardless if the rule's
     *  own check (re-evaluated against whatever the document actually holds
     *  at commit time) disagrees — e.g. if two devices race to redeem the
     *  last slot of a capacity-limited code. */
    suspend fun redeemLicenseCode(code: String, uid: String, appVersion: String = ""): LicenseRedeemResult {
        val trimmed = code.trim().uppercase()
        if (trimmed.isBlank()) return LicenseRedeemResult.NotFound
        val result = try {
            db.runTransaction { tx ->
                val licRef = db.collection("licenses").document(trimmed)
                val lic = tx.get(licRef).toObjectSafe(LicenseDoc::class.java)
                    ?: return@runTransaction LicenseRedeemResult.NotFound
                if (lic.revoked) return@runTransaction LicenseRedeemResult.Revoked
                if (lic.expiresAt != 0L && lic.expiresAt <= System.currentTimeMillis())
                    return@runTransaction LicenseRedeemResult.Expired
                if (uid in lic.redeemedByUids) return@runTransaction LicenseRedeemResult.AlreadyRedeemed
                if (lic.intendedUid.isNotBlank() && lic.intendedUid != uid) return@runTransaction LicenseRedeemResult.WrongAccount
                if (lic.redemptionCount >= lic.maxRedemptions) return@runTransaction LicenseRedeemResult.Full

                val userRef = db.collection("users").document(uid)
                val user = tx.get(userRef).toObjectSafe(PublicUserDoc::class.java) ?: PublicUserDoc()
                val now = System.currentTimeMillis()
                val account = com.holysteps.app.data.WebStore.Account(
                    isPremium = user.isPremium, adminGrantedPremium = user.adminGrantedPremium,
                    redeemedLicenseCode = user.redeemedLicenseCode, subscriptionTier = user.subscriptionTier,
                    premiumExpiresAt = user.premiumExpiresAt, playExpiresAt = user.playExpiresAt,
                    trialUsedAt = user.trialUsedAt
                )
                val days = lic.premiumDurationDays.coerceIn(0L, 36_500L).toInt()

                // A term code goes to the four plans' end dates: each plan it gives (its own list, or what an older
                // tier covered) runs its days from now, or from that plan's end (or an older license's) if later.
                // firestore.rules' isValidPlanRedemptionTerms re-derives these exact dates, so a patched client can't
                // claim more days or a plan that wasn't paid for.
                if (days > 0) {
                    val plans = com.holysteps.app.data.WebStore.licensePlans(lic.plans, lic.tier)
                    val outcome = com.holysteps.app.data.WebStore.planEndsAfterLicense(account, user.planEnds(), plans, days, now)
                    val ok = when (outcome) {
                        is com.holysteps.app.data.WebStore.PlanOutcome.Lifetime -> return@runTransaction LicenseRedeemResult.Lifetime
                        is com.holysteps.app.data.WebStore.PlanOutcome.NoPlans -> return@runTransaction LicenseRedeemResult.NotFound
                        is com.holysteps.app.data.WebStore.PlanOutcome.Ok -> outcome
                    }
                    tx.update(licRef, mapOf("redemptionCount" to lic.redemptionCount + 1, "redeemedByUids" to FieldValue.arrayUnion(uid)))
                    tx.set(
                        userRef,
                        ok.plans.associate { com.holysteps.app.data.WebStore.endField(it) to ok.ends[it] } + ("planLicenseCode" to trimmed),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                    return@runTransaction LicenseRedeemResult.PlansOn(ok.plans, ok.ends, ok.activeUntil, ok.stacked,
                        seats = lic.maxRedemptions.coerceAtLeast(1), seatsUsed = lic.redemptionCount + 1, label = lic.planLabel, planId = lic.planId)
                }

                // A permanent comp code (no days) keeps granting permanent access on the older fields, by the older
                // rule (isValidLicenseRedemptionTerms), which older app versions read too.
                if (lic.plans != null) return@runTransaction LicenseRedeemResult.NotFound
                val ok = when (val outcome = com.holysteps.app.data.WebStore.planAfterLicense(account, com.holysteps.app.data.WebStore.License(lic.tier, 0), now)) {
                    is com.holysteps.app.data.WebStore.Outcome.Ok -> outcome
                    else -> return@runTransaction LicenseRedeemResult.Lifetime
                }
                val premiumExpiresAt = ok.expiresAt

                tx.update(
                    licRef,
                    mapOf(
                        "redemptionCount" to lic.redemptionCount + 1,
                        "redeemedByUids" to FieldValue.arrayUnion(uid)
                    )
                )
                tx.set(
                    userRef,
                    mapOf(
                        "isPremium" to true,
                        "subscriptionPlan" to "license",
                        "subscriptionTier" to ok.tier,
                        "premiumSince" to (if (ok.extended && user.premiumSince > 0) user.premiumSince else now),
                        "adminGrantedPremium" to true,
                        "redeemedLicenseCode" to trimmed,
                        "premiumExpiresAt" to premiumExpiresAt
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                )
                LicenseRedeemResult.Success(ok.tier, premiumExpiresAt, ok.extended)
            }.await()
        } catch (e: Exception) {
            Log.w(TAG, "redeemLicenseCode failed", e)
            LicenseRedeemResult.Error(e.message ?: "Something went wrong.")
        }
        logLicenseRedemptionAttempt(uid, trimmed, result.logOutcome, appVersion)
        return result
    }

    /** Append-only event a client writes on every redeemLicenseCode() attempt,
     *  success or failure — this is what gives the admin console's
     *  Devices/Abuse views real signal (e.g. the same code hitting "full" or
     *  "alreadyRedeemed" repeatedly from different uids is exactly what
     *  sharing a single-device code looks like). Never read back by the app
     *  itself and never gates anything, so it fails open: a dropped log
     *  write never blocks or alters the real redemption outcome above. */
    private suspend fun logLicenseRedemptionAttempt(uid: String, code: String, outcome: String, appVersion: String) {
        try {
            db.collection("licenseRedemptionLog").add(
                mapOf(
                    "uid" to uid,
                    "code" to code,
                    "outcome" to outcome,
                    "appVersion" to appVersion,
                    "at" to System.currentTimeMillis()
                )
            ).await()
        } catch (e: Exception) {
            Log.w(TAG, "logLicenseRedemptionAttempt failed (non-fatal)", e)
        }
    }

    // ── Invite codes ─────────────────────────────────────────────────────────

    suspend fun createInviteCode(code: String, type: String, targetId: String, createdBy: String) {
        db.collection("inviteCodes").document(code)
            .set(InviteCodeDoc(type = type, targetId = targetId, createdBy = createdBy, createdAt = System.currentTimeMillis()))
            .await()
    }

    /** The invite behind a code, or null if there is no such code. Throws when it can't be checked (offline, say), so
     *  "no connection" is never reported to the person as "that code doesn't exist". */
    /** The code as stored: a whole invite link (a scanned QR, a pasted message) works as well as the bare code. Joining
     *  a group writes it as joinCode, which firestore.rules checks against the group's current invite code. */
    fun cleanInviteCode(code: String): String = com.holysteps.app.data.InviteLinks.codeFrom(code).trim().uppercase()

    suspend fun resolveInviteCode(code: String): InviteCodeDoc? {
        val clean = cleanInviteCode(code)
        if (clean.isBlank() || clean.contains('/') || clean.length > 40) return null
        return db.collection("inviteCodes").document(clean).get().await().toObjectSafe(InviteCodeDoc::class.java)
    }

    // ── Leagues (random-cohort step/workout leagues) ────────────────────────

    /** Finds an open league at [tier] for [weekStart] with room, or creates a new one. */
    suspend fun findOrCreateLeague(uid: String, tier: Int, weekStart: String, capacity: Int): String {
        val candidates = db.collection("leagues")
            .whereEqualTo("tier", tier)
            .whereEqualTo("weekStart", weekStart)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(15)
            .get().await()
        for (doc in candidates.documents) {
            val league = doc.toObjectSafe(LeagueDoc::class.java) ?: continue
            if (uid in league.memberUids) return doc.id
            if (league.memberUids.size < capacity) {
                db.collection("leagues").document(doc.id)
                    .update("memberUids", FieldValue.arrayUnion(uid)).await()
                return doc.id
            }
        }
        val newDoc = db.collection("leagues").document()
        newDoc.set(LeagueDoc(tier = tier, weekStart = weekStart, memberUids = listOf(uid), createdAt = System.currentTimeMillis())).await()
        return newDoc.id
    }

    fun observeLeague(leagueId: String): Flow<LeagueDoc?> = docFlow("leagues", leagueId, LeagueDoc::class.java)

    /** [sig]: this app's signature over the row when the phone holds a signing key (see StepTrust), else null. */
    suspend fun upsertLeagueMember(leagueId: String, uid: String, member: LeagueMemberDoc, sig: String? = null) {
        val row = mapOf("displayName" to member.displayName, "steps" to member.steps, "workouts" to member.workouts, "joinedAt" to member.joinedAt)
        db.collection("leagues").document(leagueId).collection("members").document(uid).set(if (sig == null) row else row + ("sig" to sig)).await()
    }

    /** Takes this account's row out of a league (the rules let a member delete only their own row). */
    suspend fun removeLeagueMember(leagueId: String, uid: String) {
        db.collection("leagues").document(leagueId).collection("members").document(uid).delete().await()
    }

    /**
     * Leaves a league (opt-out, LeagueConsent): this account's row (name and steps) is deleted, then its uid is taken off
     * the league's member list (firestore.rules allows exactly that: removing only yourself). The row goes first and
     * must succeed; the member list is best-effort (already off it, or a league from an older week).
     */
    suspend fun leaveLeague(leagueId: String, uid: String) {
        removeLeagueMember(leagueId, uid)
        try {
            db.collection("leagues").document(leagueId).update("memberUids", FieldValue.arrayRemove(uid)).await()
        } catch (e: Exception) { Log.w(TAG, "leaveLeague: memberUids (non-fatal)", e) }
    }

    /** The person's league choice on their own account (users/{uid}.leagueOptIn), which firestore.rules checks. */
    suspend fun setLeagueOptIn(uid: String, optedIn: Boolean) {
        db.collection("users").document(uid).set(mapOf(ProfileFields.LEAGUE_OPT_IN to optedIn), com.google.firebase.firestore.SetOptions.merge()).await()
    }

    fun observeLeagueMembers(leagueId: String): Flow<List<Pair<String, LeagueMemberDoc>>> =
        collectionFlow(db.collection("leagues").document(leagueId).collection("members"), LeagueMemberDoc::class.java)

    /** One-shot read, used to compute promotion/relegation when a week rolls over. */
    suspend fun readLeagueMembersOnce(leagueId: String): List<Pair<String, LeagueMemberDoc>> =
        db.collection("leagues").document(leagueId).collection("members").get().await()
            .documents.mapNotNull { d -> d.toObjectSafe(LeagueMemberDoc::class.java)?.let { d.id to it } }

    // ── Faith Leagues (real small group / family / church) ──────────────────

    suspend fun createFaithLeague(uid: String, name: String, type: String, weekStart: String): Pair<String, String> {
        val ref = db.collection("faithLeagues").document()
        val code = com.holysteps.app.data.generateInviteCode("FAITH")
        ref.set(
            FaithLeagueDoc(
                name = name, type = type, memberUids = listOf(uid), inviteCode = code,
                createdBy = uid, weekStart = weekStart, createdAt = System.currentTimeMillis()
            )
        ).await()
        createInviteCode(code, "faithLeague", ref.id, uid)
        return ref.id to code
    }

    /** Returns the groupId joined, or null if the code doesn't resolve. */
    suspend fun joinFaithLeagueByCode(uid: String, code: String): String? {
        val invite = resolveInviteCode(code) ?: return null
        if (invite.type != "faithLeague") return null
        db.collection("faithLeagues").document(invite.targetId)
            .update(mapOf("memberUids" to FieldValue.arrayUnion(uid), "joinCode" to cleanInviteCode(code))).await()
        return invite.targetId
    }

    fun observeFaithLeague(groupId: String): Flow<FaithLeagueDoc?> = docFlow("faithLeagues", groupId, FaithLeagueDoc::class.java)

    fun observeMyFaithLeagues(uid: String): Flow<List<FaithLeagueSummary>> = callbackFlow {
        val reg = db.collection("faithLeagues").whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeMyFaithLeagues", err); trySend(emptyList()); return@addSnapshotListener }
                val list = snap?.documents?.mapNotNull { d ->
                    d.toObjectSafe(FaithLeagueDoc::class.java)?.let { FaithLeagueSummary(d.id, it.name, it.type, it.memberUids.size) }
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun upsertFaithLeagueWeeklyStat(groupId: String, uid: String, stat: FaithLeagueWeeklyStatDoc) {
        db.collection("faithLeagues").document(groupId).collection("weeklyStats").document(uid).set(stat).await()
    }

    fun observeFaithLeagueWeeklyStats(groupId: String): Flow<List<Pair<String, FaithLeagueWeeklyStatDoc>>> =
        collectionFlow(db.collection("faithLeagues").document(groupId).collection("weeklyStats"), FaithLeagueWeeklyStatDoc::class.java)

    /** One-shot read, used to compute the outgoing week's MVP right before rollover. */
    suspend fun readFaithLeagueWeeklyStatsOnce(groupId: String): List<Pair<String, FaithLeagueWeeklyStatDoc>> =
        db.collection("faithLeagues").document(groupId).collection("weeklyStats").get().await()
            .documents.mapNotNull { d -> d.toObjectSafe(FaithLeagueWeeklyStatDoc::class.java)?.let { d.id to it } }

    /** Any current member may roll the group into a new week — see firestore.rules:
     *  faithLeagues update allows any member to change weekStart/mvpUid alone. */
    suspend fun rolloverFaithLeagueWeek(groupId: String, newWeekStart: String, mvpUid: String) {
        db.collection("faithLeagues").document(groupId)
            .update(mapOf("weekStart" to newWeekStart, "mvpUid" to mvpUid)).await()
    }

    /** Sets (or, with a blank name, ends) the group's mission step goal. Only the group's creator may (see firestore.rules). */
    suspend fun setFaithLeagueMission(groupId: String, name: String, km: Int, why: String, start: String) {
        db.collection("faithLeagues").document(groupId)
            .update(mapOf("missionName" to name, "missionKm" to km, "missionWhy" to why, "missionStart" to start)).await()
    }

    /** [sig]: this app's signature over the total when the phone holds a signing key (see StepTrust), else null. */
    suspend fun upsertMissionSteps(groupId: String, uid: String, doc: MissionStepDoc, sig: String? = null) {
        val row = mapOf("displayName" to doc.displayName, "steps" to doc.steps, "start" to doc.start, "shared" to doc.shared)
        db.collection("faithLeagues").document(groupId).collection("missionSteps").document(uid).set(if (sig == null) row else row + ("sig" to sig)).await()
    }

    fun observeMissionSteps(groupId: String): Flow<List<Pair<String, MissionStepDoc>>> =
        collectionFlow(db.collection("faithLeagues").document(groupId).collection("missionSteps"), MissionStepDoc::class.java)

    // ── Scripture Memory Duels ───────────────────────────────────────────────

    suspend fun enterDuelQueue(entry: DuelQueueDoc) {
        db.collection("duelQueue").document(entry.uid).set(entry).await()
    }

    suspend fun leaveDuelQueue(uid: String) {
        try { db.collection("duelQueue").document(uid).delete().await() } catch (_: Exception) {}
    }

    suspend fun readDuelQueue(excludingUid: String): List<DuelQueueDoc> =
        // Asked by time, so old entries left behind can't fill the list and hide the people searching now.
        db.collection("duelQueue").whereGreaterThan("queuedAt", System.currentTimeMillis() - DUEL_QUEUE_FRESH_MS).limit(50).get().await()
            .documents.mapNotNull { it.toObjectSafe(DuelQueueDoc::class.java) }
            // Only people searching right now: a searcher refreshes queuedAt every few seconds, so an entry left behind
            // by a closed app or a lost connection drops out instead of matching someone with a player who never answers.
            .filter { it.uid.isNotBlank() && it.uid != excludingUid && System.currentTimeMillis() - it.queuedAt < DUEL_QUEUE_FRESH_MS }

    suspend fun createDuel(doc: DuelDoc, rounds: List<DuelRoundDoc>): String {
        val ref = db.collection("duels").document()
        ref.set(doc).await()
        rounds.forEachIndexed { i, r ->
            ref.collection("rounds").document(i.toString()).set(r).await()
        }
        return ref.id
    }

    /** My current non-completed duel, if any (I'm either player1 or player2), with its id. */
    fun observeMyActiveDuelWithId(uid: String): Flow<Pair<String, DuelDoc>?> = callbackFlow {
        // Two listeners (I'm player1, or I'm player2) instead of one OR query — the OR shape is rejected the same way the
        // partner-links one was. Each is player{N}Uid + status, served by the composite indexes in firestore.indexes.json.
        // Only an ACTIVE duel from the last 15 minutes counts: an old one the other player abandoned used to pull the
        // person back into a game no one would ever answer.
        val byP1 = HashMap<String, DuelDoc>()
        val byP2 = HashMap<String, DuelDoc>()
        fun emitBest() {
            val fresh = (byP1 + byP2).entries.filter { System.currentTimeMillis() - it.value.createdAt < DUEL_STALE_MS }
            trySend(fresh.maxByOrNull { it.value.createdAt }?.let { it.key to it.value })
        }
        val col = db.collection("duels")
        val active = DuelStatus.ACTIVE.name
        val regP1 = col.whereEqualTo("player1Uid", uid).whereEqualTo("status", active).limit(5).addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, "observeMyActiveDuelWithId(p1)", err); emitBest(); return@addSnapshotListener }
            byP1.clear(); snap?.documents?.forEach { d -> d.toObjectSafe(DuelDoc::class.java)?.let { byP1[d.id] = it } }
            emitBest()
        }
        val regP2 = col.whereEqualTo("player2Uid", uid).whereEqualTo("status", active).limit(5).addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, "observeMyActiveDuelWithId(p2)", err); emitBest(); return@addSnapshotListener }
            byP2.clear(); snap?.documents?.forEach { d -> d.toObjectSafe(DuelDoc::class.java)?.let { byP2[d.id] = it } }
            emitBest()
        }
        awaitClose { regP1.remove(); regP2.remove() }
    }

    fun observeDuel(duelId: String): Flow<DuelDoc?> = docFlow("duels", duelId, DuelDoc::class.java)

    /** A duel someone just started with me as player 2. Two equality filters only, so it needs no composite index
     *  (the combined "player1 or player2" listener can fail for lack of one, leaving the second phone searching). */
    suspend fun findNewDuelAsPlayer2(uid: String): Pair<String, DuelDoc>? =
        db.collection("duels").whereEqualTo("player2Uid", uid).whereEqualTo("status", DuelStatus.ACTIVE.name).limit(20).get().await()
            .documents.mapNotNull { d -> d.toObjectSafe(DuelDoc::class.java)?.let { d.id to it } }
            .filter { System.currentTimeMillis() - it.second.createdAt < DUEL_STALE_MS }
            .maxByOrNull { it.second.createdAt }

    /** One duel read by its id (allowed for its two players). */
    suspend fun readDuelOnce(duelId: String): DuelDoc? =
        db.collection("duels").document(duelId).get().await().toObjectSafe(DuelDoc::class.java)

    /** Ends a duel for both players; the server only lets a player of an active duel do this, and only name themselves. */
    suspend fun abandonDuel(duelId: String, uid: String) {
        db.collection("duels").document(duelId).update(mapOf("status" to DuelStatus.ABANDONED.name, "endedBy" to uid)).await()
    }

    fun observeDuelRounds(duelId: String): Flow<List<DuelRoundDoc>> = callbackFlow {
        val reg = db.collection("duels").document(duelId).collection("rounds").orderBy("__name__")
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeDuelRounds", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { it.toObjectSafe(DuelRoundDoc::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    /** Records this player's own answer for a round. Only their side's two fields are written, so it can never
     *  overwrite the opponent's answer (and the rules would refuse it if it tried). */
    suspend fun writeDuelAnswer(duelId: String, roundIndex: Int, isPlayer1: Boolean, answerMs: Long, correct: Int) {
        val side = if (isPlayer1) "player1" else "player2"
        db.collection("duels").document(duelId).collection("rounds").document(roundIndex.toString())
            .update(mapOf("${side}AnswerMs" to answerMs, "${side}Correct" to correct)).await()
    }

    suspend fun updateDuel(duelId: String, updates: Map<String, Any>) {
        db.collection("duels").document(duelId).update(updates).await()
    }

    // ── Family Faith Relay ───────────────────────────────────────────────────

    suspend fun createFamilyRelay(uid: String, displayName: String, name: String): Pair<String, String> {
        val ref = db.collection("familyRelays").document()
        val code = com.holysteps.app.data.generateInviteCode("RELAY")
        ref.set(
            FamilyRelayDoc(
                name = name, memberUids = listOf(uid), memberNames = listOf(displayName), inviteCode = code,
                createdBy = uid, currentHolderIndex = 0, streakDays = 0, createdAt = System.currentTimeMillis()
            )
        ).await()
        createInviteCode(code, "familyRelay", ref.id, uid)
        return ref.id to code
    }

    suspend fun joinFamilyRelayByCode(uid: String, displayName: String, code: String): String? {
        val invite = resolveInviteCode(code) ?: return null
        if (invite.type != "familyRelay") return null
        val ref = db.collection("familyRelays").document(invite.targetId)
        ref.update(
            mapOf(
                "memberUids" to FieldValue.arrayUnion(uid),
                "memberNames" to FieldValue.arrayUnion(displayName),
                "joinCode" to cleanInviteCode(code)
            )
        ).await()
        return invite.targetId
    }

    fun observeFamilyRelay(familyId: String): Flow<FamilyRelayDoc?> = docFlow("familyRelays", familyId, FamilyRelayDoc::class.java)

    fun observeMyFamilyRelays(uid: String): Flow<List<FaithLeagueSummary>> = callbackFlow {
        val reg = db.collection("familyRelays").whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeMyFamilyRelays", err); trySend(emptyList()); return@addSnapshotListener }
                val list = snap?.documents?.mapNotNull { d ->
                    d.toObjectSafe(FamilyRelayDoc::class.java)?.let { FaithLeagueSummary(d.id, it.name, "relay", it.memberUids.size) }
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun updateFamilyRelay(familyId: String, updates: Map<String, Any>) {
        db.collection("familyRelays").document(familyId).update(updates).await()
    }

    suspend fun logBaton(familyId: String, entry: BatonLogEntryDoc) {
        db.collection("familyRelays").document(familyId).collection("batonLog").document().set(entry).await()
    }

    fun observeBatonLog(familyId: String, limit: Long = 20): Flow<List<BatonLogEntryDoc>> = callbackFlow {
        val reg = db.collection("familyRelays").document(familyId).collection("batonLog")
            .orderBy("passedAt", Query.Direction.DESCENDING).limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeBatonLog", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { it.toObjectSafe(BatonLogEntryDoc::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    // ── Active Partner Coaching ──────────────────────────────────────────────

    suspend fun createPartnerLink(uid: String, ownerName: String): Pair<String, String> {
        val ref = db.collection("partnerLinks").document()
        val code = com.holysteps.app.data.generateInviteCode("LINK")
        ref.set(
            PartnerLinkDoc(
                ownerUid = uid, ownerName = ownerName, partnerUid = "", status = "PENDING",
                inviteCode = code, createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
            )
        ).await()
        createInviteCode(code, "partnerLink", ref.id, uid)
        return ref.id to code
    }

    suspend fun acceptPartnerLink(uid: String, partnerName: String, code: String): String? {
        val invite = resolveInviteCode(code) ?: return null
        if (invite.type != "partnerLink") return null
        db.collection("partnerLinks").document(invite.targetId)
            .update(mapOf("partnerUid" to uid, "partnerName" to partnerName, "status" to "ACCEPTED", "updatedAt" to System.currentTimeMillis()))
            .await()
        return invite.targetId
    }

    fun observeMyPartnerLinks(uid: String): Flow<List<Pair<String, PartnerLinkDoc>>> = callbackFlow {
        // Two single-field listeners (she owns a link, or she's the partner on one) instead of one OR query. An OR query
        // paired with the "uid in [ownerUid, partnerUid]" read rule isn't provably safe to Firestore, so it's rejected as
        // a list — and because the old listener swallowed that error, the screen spun forever. Each equality query here is
        // allowed by the rule and needs no composite index; on error we still emit so the UI never hangs on a spinner.
        val byOwner = HashMap<String, PartnerLinkDoc>()
        val byPartner = HashMap<String, PartnerLinkDoc>()
        fun emitMerged() {
            val merged = LinkedHashMap<String, PartnerLinkDoc>()
            merged.putAll(byOwner); merged.putAll(byPartner)
            trySend(merged.map { it.key to it.value })
        }
        val col = db.collection("partnerLinks")
        val regOwner = col.whereEqualTo("ownerUid", uid).addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, "observeMyPartnerLinks(owner)", err); emitMerged(); return@addSnapshotListener }
            byOwner.clear(); snap?.documents?.forEach { d -> d.toObjectSafe(PartnerLinkDoc::class.java)?.let { byOwner[d.id] = it } }
            emitMerged()
        }
        val regPartner = col.whereEqualTo("partnerUid", uid).addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, "observeMyPartnerLinks(partner)", err); emitMerged(); return@addSnapshotListener }
            byPartner.clear(); snap?.documents?.forEach { d -> d.toObjectSafe(PartnerLinkDoc::class.java)?.let { byPartner[d.id] = it } }
            emitMerged()
        }
        awaitClose { regOwner.remove(); regPartner.remove() }
    }

    suspend fun updatePartnerLinkStatus(linkId: String, status: String) {
        db.collection("partnerLinks").document(linkId)
            .update(mapOf("status" to status, "updatedAt" to System.currentTimeMillis())).await()
    }

    // The tip and any numbers she chose to share are sealed with the pairing key (see PairCrypto): Firestore only
    // ever holds the sealed box and when it was written.
    private fun tipContext(linkId: String, dateKey: String) = "holysteps-tip-v1|$linkId|$dateKey"

    suspend fun writeDailyTip(linkId: String, dateKey: String, tip: PartnerDailyTipDoc, key: ByteArray) {
        val o = org.json.JSONObject()
            .put("tipText", tip.tipText).put("cyclePhaseLabel", tip.cyclePhaseLabel).put("sharePredictions", tip.sharePredictions)
            .put("daysToPeriod", tip.daysToPeriod).put("fertileLevel", tip.fertileLevel).put("pregnancyWeek", tip.pregnancyWeek)
        db.collection("partnerLinks").document(linkId).collection("dailyTips").document(dateKey)
            .set(mapOf("box" to com.holysteps.app.data.PairCrypto.seal(key, o, tipContext(linkId, dateKey)), "generatedAt" to tip.generatedAt)).await()
    }

    private fun openTip(linkId: String, d: com.google.firebase.firestore.DocumentSnapshot, key: ByteArray): PartnerDailyTipDoc? {
        val o = com.holysteps.app.data.PairCrypto.open(key, d.getString("box"), tipContext(linkId, d.id)) ?: return null
        return PartnerDailyTipDoc(
            tipText = o.optString("tipText"), cyclePhaseLabel = o.optString("cyclePhaseLabel"),
            generatedAt = d.getLong("generatedAt") ?: 0L, sharePredictions = o.optBoolean("sharePredictions"),
            daysToPeriod = o.optInt("daysToPeriod", -1), fertileLevel = o.optString("fertileLevel"), pregnancyWeek = o.optInt("pregnancyWeek"))
    }

    fun observeDailyTip(linkId: String, dateKey: String, key: ByteArray): Flow<PartnerDailyTipDoc?> = callbackFlow {
        val reg = db.collection("partnerLinks").document(linkId).collection("dailyTips").document(dateKey)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeDailyTip", err); trySend(null); return@addSnapshotListener }
                trySend(snap?.takeIf { it.exists() }?.let { openTip(linkId, it, key) })
            }
        awaitClose { reg.remove() }
    }

    fun observeTipHistory(linkId: String, key: ByteArray, limit: Long = 14): Flow<List<PartnerDailyTipDoc>> = callbackFlow {
        val reg = db.collection("partnerLinks").document(linkId).collection("dailyTips")
            .orderBy("generatedAt", Query.Direction.DESCENDING).limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeTipHistory", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { openTip(linkId, it, key) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    // ── Cycle Circles ─────────────────────────────────────────────────────────

    suspend fun createCycleCircle(uid: String, displayName: String, name: String): Pair<String, String> {
        val ref = db.collection("cycleCircles").document()
        val code = com.holysteps.app.data.generateInviteCode("CIRCLE")
        ref.set(
            CycleCircleDoc(
                name = name, memberUids = listOf(uid), memberNames = listOf(displayName),
                inviteCode = code, moderatorUid = uid, createdAt = System.currentTimeMillis()
            )
        ).await()
        createInviteCode(code, "cycleCircle", ref.id, uid)
        return ref.id to code
    }

    suspend fun joinCycleCircleByCode(uid: String, displayName: String, code: String): String? {
        val invite = resolveInviteCode(code) ?: return null
        if (invite.type != "cycleCircle") return null
        db.collection("cycleCircles").document(invite.targetId)
            .update(mapOf("memberUids" to FieldValue.arrayUnion(uid), "memberNames" to FieldValue.arrayUnion(displayName), "joinCode" to cleanInviteCode(code)))
            .await()
        return invite.targetId
    }

    fun observeMyCycleCircles(uid: String): Flow<List<FaithLeagueSummary>> = callbackFlow {
        val reg = db.collection("cycleCircles").whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeMyCycleCircles", err); trySend(emptyList()); return@addSnapshotListener }
                val list = snap?.documents?.mapNotNull { d ->
                    d.toObjectSafe(CycleCircleDoc::class.java)?.let { FaithLeagueSummary(d.id, it.name, "circle", it.memberUids.size) }
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeCycleCircle(circleId: String): Flow<CycleCircleDoc?> = docFlow("cycleCircles", circleId, CycleCircleDoc::class.java)

    /** Live posts. A listener refused at first (it can start a moment before a just-created or just-joined circle
     *  lists you as a member) is retried a few times instead of leaving the feed empty for good. */
    fun observePosts(circleId: String, limit: Long = 100): Flow<List<Pair<String, CycleCirclePostDoc>>> =
        observePostsOnce(circleId, limit).retryWhen { _, attempt -> if (attempt < 5) { kotlinx.coroutines.delay(1500L * (attempt + 1)); true } else false }

    private fun observePostsOnce(circleId: String, limit: Long): Flow<List<Pair<String, CycleCirclePostDoc>>> = callbackFlow {
        val reg = db.collection("cycleCircles").document(circleId).collection("posts")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observePosts", err); close(err); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(CycleCirclePostDoc::class.java)?.let { d.id to it } } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    /** A named post: exactly the six named-post keys the rules allow (never the anonymous post's pseudonym). */
    suspend fun createPost(circleId: String, post: CycleCirclePostDoc) {
        db.collection("cycleCircles").document(circleId).collection("posts").document().set(mapOf(
            "authorUid" to post.authorUid, "authorName" to post.authorName, "text" to post.text,
            "createdAt" to post.createdAt, "flagged" to post.flagged, "hidden" to post.hidden,
        )).await()
    }

    /**
     * An anonymous post: the post holds only {pseudonym, text, createdAt, flagged, hidden} (no account id, no name), and
     * who wrote it goes in cycleCircles/{c}/postOwners/{postId} = {uid}, written in the same batch, which only that
     * person (and the server, for abuse reports) can read.
     */
    suspend fun createAnonymousPost(circleId: String, uid: String, pseudonym: String, text: String, createdAt: Long, flagged: Boolean) {
        val circle = db.collection("cycleCircles").document(circleId)
        val post = circle.collection("posts").document()
        db.batch()
            .set(post, mapOf("pseudonym" to pseudonym, "text" to text, "createdAt" to createdAt, "flagged" to flagged, "hidden" to false))
            .set(circle.collection("postOwners").document(post.id), mapOf("uid" to uid))
            .commit().await()
    }

    /** Removes the owner record of an anonymous post after the post itself is deleted (best effort). */
    suspend fun deletePostOwner(circleId: String, postId: String) {
        runCatching { db.collection("cycleCircles").document(circleId).collection("postOwners").document(postId).delete().await() }
    }

    suspend fun moderatePost(circleId: String, postId: String, flagged: Boolean, hidden: Boolean) {
        db.collection("cycleCircles").document(circleId).collection("posts").document(postId)
            .update(mapOf("flagged" to flagged, "hidden" to hidden)).await()
    }

    suspend fun deletePost(circleId: String, postId: String) {
        db.collection("cycleCircles").document(circleId).collection("posts").document(postId).delete().await()
    }

    // ── Habit Circles ─────────────────────────────────────────────────────────

    sealed class HabitJoinResult {
        data class Joined(val circleId: String) : HabitJoinResult()
        object NotFound : HabitJoinResult()
        object Full : HabitJoinResult()
        object Failed : HabitJoinResult()
    }

    suspend fun createHabitCircle(uid: String, displayName: String, figure: Int, circle: HabitCircleDoc): Pair<String, String> {
        val ref = db.collection("habitCircles").document()
        val code = com.holysteps.app.data.generateInviteCode("HABIT")
        val now = System.currentTimeMillis()
        ref.set(circle.copy(memberUids = listOf(uid), inviteCode = code, ownerUid = uid, createdAt = now)).await()
        ref.collection("members").document(uid).set(HabitMemberDoc(displayName, now, figure)).await()
        createInviteCode(code, "habitCircle", ref.id, uid)
        return ref.id to code
    }

    suspend fun joinHabitCircleByCode(uid: String, displayName: String, figure: Int, code: String): HabitJoinResult {
        val invite = resolveInviteCode(code) ?: return HabitJoinResult.NotFound
        if (invite.type != "habitCircle") return HabitJoinResult.NotFound
        val ref = db.collection("habitCircles").document(invite.targetId)
        // Already a member? Members can read the circle; everyone else gets PERMISSION_DENIED.
        val alreadyMember = try {
            ref.get().await().toObjectSafe(HabitCircleDoc::class.java)?.memberUids?.contains(uid) == true
        } catch (_: Exception) { false }
        if (!alreadyMember) {
            try {
                ref.update(mapOf("memberUids" to FieldValue.arrayUnion(uid), "joinCode" to cleanInviteCode(code))).await()
            } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
                Log.w(TAG, "joinHabitCircleByCode", e)
                return if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
                    HabitJoinResult.Full else HabitJoinResult.Failed
            }
        }
        return try {
            ref.collection("members").document(uid).set(HabitMemberDoc(displayName, System.currentTimeMillis(), figure)).await()
            HabitJoinResult.Joined(invite.targetId)
        } catch (e: Exception) {
            Log.w(TAG, "joinHabitCircle member doc", e); HabitJoinResult.Joined(invite.targetId)
        }
    }

    /**
     * The group's owner takes [memberUid] out, then makes a new invite code so the old link can't bring them back
     * (firestore.rules ownerRemovedOne / ownerNewCode). [collection] is faithLeagues, familyRelays, cycleCircles,
     * habitCircles, readingGroups or churches; [type] is its inviteCodes type. Returns the new code.
     */
    suspend fun removeMemberAndRenewCode(collection: String, type: String, id: String, ownerUid: String, memberUid: String, prefix: String): String {
        val ref = db.collection(collection).document(id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            @Suppress("UNCHECKED_CAST") val uids = (snap.get("memberUids") as? List<String>).orEmpty()
            @Suppress("UNCHECKED_CAST") val names = (snap.get("memberNames") as? List<String>)
            val i = uids.indexOf(memberUid)
            if (i < 0 || memberUid == ownerUid) return@runTransaction null
            val update = mutableMapOf<String, Any>("memberUids" to uids.filterIndexed { j, _ -> j != i })
            if (names != null && names.size == uids.size) update["memberNames"] = names.filterIndexed { j, _ -> j != i }
            if (collection == "familyRelays") {
                val holder = (snap.getLong("currentHolderIndex") ?: 0L).toInt()
                val left = uids.size - 1
                update["currentHolderIndex"] = (if (holder > i) holder - 1 else holder).coerceIn(0, (left - 1).coerceAtLeast(0))
            }
            tx.update(ref, update)
            null
        }.await()
        if (collection in setOf("habitCircles", "readingGroups", "churches")) {
            runCatching { ref.collection("members").document(memberUid).delete().await() }
        }
        val code = com.holysteps.app.data.generateInviteCode(prefix)
        createInviteCode(code, type, id, ownerUid)
        ref.update("inviteCode", code).await()
        return code
    }

    /** Leaves a Faith League (not allowed for the one who started it; see firestore.rules). */
    suspend fun leaveFaithLeague(uid: String, groupId: String) {
        val ref = db.collection("faithLeagues").document(groupId)
        runCatching { ref.collection("weeklyStats").document(uid).delete().await() }
        runCatching { ref.collection("missionSteps").document(uid).delete().await() }
        ref.update("memberUids", FieldValue.arrayRemove(uid)).await()
    }

    /** Leaves a cycle circle or a family relay: takes this person and their one name off the lists (same position),
     *  and for a relay keeps the baton with someone who is still in it. */
    suspend fun leaveNamedGroup(collection: String, id: String, uid: String) {
        val ref = db.collection(collection).document(id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            @Suppress("UNCHECKED_CAST") val uids = (snap.get("memberUids") as? List<String>).orEmpty()
            @Suppress("UNCHECKED_CAST") val names = (snap.get("memberNames") as? List<String>).orEmpty()
            val i = uids.indexOf(uid)
            if (i < 0) return@runTransaction null
            val newUids = uids.filterIndexed { k, _ -> k != i }
            val newNames = if (i < names.size) names.filterIndexed { k, _ -> k != i } else names
            val update = mutableMapOf<String, Any>("memberUids" to newUids, "memberNames" to newNames)
            if (collection == "familyRelays" && newUids.isNotEmpty()) {
                val holder = (snap.getLong("currentHolderIndex") ?: 0L).toInt().mod(uids.size)
                update["currentHolderIndex"] = (if (holder > i) holder - 1 else holder).mod(newUids.size)
            }
            tx.update(ref, update)
            null
        }.await()
    }

    suspend fun leaveHabitCircle(uid: String, circleId: String) {
        val ref = db.collection("habitCircles").document(circleId)
        runCatching { ref.collection("members").document(uid).delete().await() }
        ref.update("memberUids", FieldValue.arrayRemove(uid)).await()
    }

    /**
     * The owner ends a friend streak, sent or already joined: the invite code is replaced with one that was never
     * registered (so the old link can't join any more), the friend is taken off, then the owner leaves. Nothing is left
     * that either of them can see (firestore.rules ownerNewCode, ownerRemovedOne, removedSelfOnly).
     */
    suspend fun endFriendStreakAsOwner(uid: String, circleId: String, friendUid: String) {
        val ref = db.collection("habitCircles").document(circleId)
        ref.update("inviteCode", com.holysteps.app.data.generateInviteCode("HABIT")).await()
        if (friendUid.isNotBlank() && friendUid != uid) {
            runCatching { ref.collection("members").document(friendUid).delete().await() }
            ref.update("memberUids", FieldValue.arrayRemove(friendUid)).await()
        }
        leaveHabitCircle(uid, circleId)
    }

    suspend fun renameHabitCircle(circleId: String, name: String) {
        db.collection("habitCircles").document(circleId).update("name", name).await()
    }

    fun observeMyHabitCircles(uid: String): Flow<List<Pair<String, HabitCircleDoc>>> = callbackFlow {
        val reg = db.collection("habitCircles").whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeMyHabitCircles", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(
                    snap?.documents?.mapNotNull { d -> d.toObjectSafe(HabitCircleDoc::class.java)?.let { d.id to it } }
                        ?.sortedBy { it.second.createdAt } ?: emptyList()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeHabitMembers(circleId: String): Flow<Map<String, HabitMemberDoc>> = callbackFlow {
        val reg = db.collection("habitCircles").document(circleId).collection("members")
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeHabitMembers", err); trySend(emptyMap()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(HabitMemberDoc::class.java)?.let { d.id to it } }?.toMap() ?: emptyMap())
            }
        awaitClose { reg.remove() }
    }

    fun observeHabitCheckins(circleId: String, sinceDate: String): Flow<List<HabitCheckinDoc>> = callbackFlow {
        val reg = db.collection("habitCircles").document(circleId).collection("checkins")
            .whereGreaterThanOrEqualTo("date", sinceDate)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeHabitCheckins", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { it.toObjectSafe(HabitCheckinDoc::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun observeHabitCheers(circleId: String, date: String): Flow<List<HabitCheerDoc>> = callbackFlow {
        val reg = db.collection("habitCircles").document(circleId).collection("cheers")
            // From [date] on (the last 7 days), so the circle can show who was cheered most this week.
            .whereGreaterThanOrEqualTo("date", date)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeHabitCheers", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { it.toObjectSafe(HabitCheerDoc::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun observeHabitProgress(circleId: String): Flow<Map<String, com.holysteps.app.data.HabitProgressDoc>> = callbackFlow {
        val reg = db.collection("habitCircles").document(circleId).collection("progress")
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeHabitProgress", err); trySend(emptyMap()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(com.holysteps.app.data.HabitProgressDoc::class.java)?.let { d.id to it } }?.toMap() ?: emptyMap())
            }
        awaitClose { reg.remove() }
    }

    /** My progress today in one circle (a percentage only). */
    suspend fun setHabitProgress(circleId: String, uid: String, p: com.holysteps.app.data.HabitProgressDoc) {
        db.collection("habitCircles").document(circleId).collection("progress").document(uid).set(p).await()
    }

    /** One check-in per member per day: the document id is "{date}_{uid}", so a
     *  second attempt is a no-op instead of a duplicate. Returns false if it already existed. */
    suspend fun habitCheckIn(circleId: String, checkin: HabitCheckinDoc): Boolean {
        val ref = db.collection("habitCircles").document(circleId).collection("checkins").document("${checkin.date}_${checkin.uid}")
        val exists = try { ref.get().await().exists() } catch (_: Exception) { false }
        if (exists) return false
        ref.set(checkin).await()
        return true
    }

    /** Deletes one's own check-in for [date] (a check-in made by mistake); the rules let only its owner delete it. */
    suspend fun deleteHabitCheckIn(circleId: String, date: String, uid: String) {
        db.collection("habitCircles").document(circleId).collection("checkins").document("${date}_$uid").delete().await()
    }

    suspend fun sendHabitCheer(circleId: String, cheer: HabitCheerDoc) {
        // One cheer per sender → recipient per day (document id), so it can't be spammed.
        db.collection("habitCircles").document(circleId).collection("cheers")
            .document("${cheer.date}_${cheer.fromUid}_${cheer.toUid}").set(cheer).await()
    }

    // ── Accountability partner ────────────────────────────────────────────────
    // Two people, one pairing document, one small "shares" document each (only the items that person chose to
    // show), and a short message feed. See AccountabilityPartner.kt and the accountabilityPairs rules.

    sealed class PartnerJoinResult {
        data class Joined(val pairId: String) : PartnerJoinResult()
        object NotFound : PartnerJoinResult()
        object Own : PartnerJoinResult()
        /** Already paired, or the invitation was ended — the rules answer both the same way. */
        object Unavailable : PartnerJoinResult()
        object Failed : PartnerJoinResult()
    }

    private fun pairs() = db.collection("accountabilityPairs")

    suspend fun createPartnerPair(uid: String): Pair<String, String> {
        val ref = pairs().document()
        val code = com.holysteps.app.data.generateInviteCode("PAIR")
        ref.set(mapOf("memberUids" to listOf(uid), "ownerUid" to uid, "inviteCode" to code, "createdAt" to System.currentTimeMillis())).await()
        try {
            createInviteCode(code, "accountabilityPair", ref.id, uid)
        } catch (e: Exception) {
            runCatching { ref.delete().await() }   // a pair nobody can join is no use; don't leave it behind
            throw e
        }
        return ref.id to code
    }

    suspend fun joinPartnerPairByCode(uid: String, code: String): PartnerJoinResult {
        val invite = resolveInviteCode(code) ?: return PartnerJoinResult.NotFound
        if (invite.type != "accountabilityPair") return PartnerJoinResult.NotFound
        if (invite.createdBy == uid) return PartnerJoinResult.Own
        val ref = pairs().document(invite.targetId)
        val alreadyIn = try {
            ref.get().await().toObjectSafe(com.holysteps.app.data.PairDoc::class.java)?.memberUids?.contains(uid) == true
        } catch (_: Exception) { false }       // not a member yet: the rules don't let non-members read it
        if (alreadyIn) return PartnerJoinResult.Joined(invite.targetId)
        return try {
            ref.update("memberUids", FieldValue.arrayUnion(uid)).await()
            PartnerJoinResult.Joined(invite.targetId)
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            Log.w(TAG, "joinPartnerPairByCode", e)
            if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) PartnerJoinResult.Unavailable
            else PartnerJoinResult.Failed
        }
    }

    /** Removes this person's shared data, then leaves. The last person out also clears the messages and the pairing. */
    suspend fun leavePartnerPair(uid: String, pairId: String) {
        val ref = pairs().document(pairId)
        runCatching { ref.collection("shares").document(uid).delete().await() }
        val doc = try { ref.get().await().toObjectSafe(com.holysteps.app.data.PairDoc::class.java) }
        catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) return   // already gone / not a member
            throw e
        }
        if (doc == null) return
        if (doc.memberUids.all { it == uid }) {
            runCatching { ref.collection("messages").get().await().documents.forEach { it.reference.delete().await() } }
            ref.delete().await()
        } else {
            ref.update("memberUids", FieldValue.arrayRemove(uid)).await()
        }
    }

    fun observePartnerPair(pairId: String): Flow<com.holysteps.app.data.PairDoc?> = callbackFlow {
        val reg = pairs().document(pairId).addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "observePartnerPair", err)
                // Losing access means the pairing was ended (or this person was removed from it).
                if ((err as? com.google.firebase.firestore.FirebaseFirestoreException)?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) trySend(null)
                return@addSnapshotListener
            }
            trySend(snap?.takeIf { it.exists() }?.toObjectSafe(com.holysteps.app.data.PairDoc::class.java))
        }
        awaitClose { reg.remove() }
    }

    // What partners share and say is sealed with the pairing key from the invite (see PairCrypto). Firestore keeps
    // the sealed box, who wrote it and when; never the name, the numbers, the kind of message or its words.
    private fun shareContext(pairId: String, uid: String) = "holysteps-share-v1|$pairId|$uid"
    private fun messageContext(pairId: String, id: String) = "holysteps-msg-v1|$pairId|$id"

    fun observePartnerShares(pairId: String, key: ByteArray): Flow<Map<String, com.holysteps.app.data.PartnerShareDoc>> = callbackFlow {
        val reg = pairs().document(pairId).collection("shares").addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, "observePartnerShares", err); trySend(emptyMap()); return@addSnapshotListener }
            trySend(snap?.documents?.mapNotNull { d ->
                val o = com.holysteps.app.data.PairCrypto.open(key, d.getString("box"), shareContext(pairId, d.id)) ?: return@mapNotNull null
                d.id to com.holysteps.app.data.PartnerShareDoc(
                    displayName = o.optString("displayName"), updatedAt = d.getLong("updatedAt") ?: 0L,
                    streakStart = if (o.has("streakStart")) o.getLong("streakStart") else null,
                    lastCheckIn = o.optString("lastCheckIn").takeIf { it.isNotBlank() })
            }?.toMap() ?: emptyMap())
        }
        awaitClose { reg.remove() }
    }

    private fun openMessage(pairId: String, d: com.google.firebase.firestore.DocumentSnapshot, key: ByteArray): com.holysteps.app.data.PartnerMessageDoc? {
        val o = com.holysteps.app.data.PairCrypto.open(key, d.getString("box"), messageContext(pairId, d.id)) ?: return null
        return com.holysteps.app.data.PartnerMessageDoc(fromUid = d.getString("fromUid").orEmpty(), kind = o.optString("kind"),
            text = o.optString("text"), createdAt = d.getLong("createdAt") ?: 0L)
    }

    fun observePartnerMessages(pairId: String, key: ByteArray): Flow<List<com.holysteps.app.data.PartnerMessageDoc>> = callbackFlow {
        val reg = pairs().document(pairId).collection("messages")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(com.holysteps.app.data.PARTNER_FEED_SIZE.toLong())
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observePartnerMessages", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { openMessage(pairId, it, key) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    /** Replaces this person's shared document, so anything they switched off disappears from it. */
    suspend fun publishPartnerShare(pairId: String, uid: String, fields: Map<String, Any>, key: ByteArray) {
        val o = org.json.JSONObject(); fields.filterKeys { it != "updatedAt" }.forEach { (k, v) -> o.put(k, v) }
        pairs().document(pairId).collection("shares").document(uid)
            .set(mapOf("box" to com.holysteps.app.data.PairCrypto.seal(key, o, shareContext(pairId, uid)), "updatedAt" to (fields["updatedAt"] ?: System.currentTimeMillis()))).await()
    }

    suspend fun deletePartnerShare(pairId: String, uid: String) {
        pairs().document(pairId).collection("shares").document(uid).delete().await()
    }

    /** One message per sender, kind and hour (the document id), so a partner can't be flooded. Returns false if one
     *  of this kind was already sent this hour. */
    suspend fun sendPartnerMessage(pairId: String, msg: com.holysteps.app.data.PartnerMessageDoc, key: ByteArray): Boolean {
        val id = com.holysteps.app.data.partnerMessageId(msg.fromUid, com.holysteps.app.data.PairCrypto.tag(key, msg.kind), msg.createdAt)
        val ref = pairs().document(pairId).collection("messages").document(id)
        val box = com.holysteps.app.data.PairCrypto.seal(key, org.json.JSONObject().put("kind", msg.kind).put("text", msg.text), messageContext(pairId, id))
        return try {
            ref.set(mapOf("fromUid" to msg.fromUid, "box" to box, "createdAt" to msg.createdAt)).await()
            true
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) false else throw e
        }
    }

    /** Messages newer than [sinceMs], for the background check. */
    suspend fun partnerMessagesSince(pairId: String, sinceMs: Long, key: ByteArray): List<com.holysteps.app.data.PartnerMessageDoc> =
        pairs().document(pairId).collection("messages")
            .whereGreaterThan("createdAt", sinceMs).orderBy("createdAt").limit(20).get().await()
            .documents.mapNotNull { openMessage(pairId, it, key) }

    // ── Testimony & Prayer Wall (public feed) ───────────────────────────────────

    fun observeTestimonies(limit: Long = 100): Flow<List<Pair<String, TestimonyPostDoc>>> = callbackFlow {
        val reg = db.collection("testimonies")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeTestimonies", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(TestimonyPostDoc::class.java)?.let { d.id to it } } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    /** IDs from a private owner/praying collection the caller is allowed to read (firestore.rules). */
    private fun idSet(query: Query, what: String): Flow<Set<String>> = callbackFlow {
        val reg = query.addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, what, err); trySend(emptySet()); return@addSnapshotListener }
            trySend(snap?.documents?.map { it.id }?.toSet() ?: emptySet())
        }
        awaitClose { reg.remove() }
    }

    fun observeMyTestimonyIds(uid: String): Flow<Set<String>> =
        idSet(db.collection("testimonyOwners").whereEqualTo("uid", uid).limit(500), "observeMyTestimonyIds")

    fun observeMyPraying(uid: String): Flow<Set<String>> =
        idSet(db.collection("testimonyPraying").document(uid).collection("posts").limit(500), "observeMyPraying")

    fun observeMyCommentIds(uid: String, postId: String): Flow<Set<String>> =
        idSet(db.collection("commentOwners").whereEqualTo("uid", uid).whereEqualTo("postId", postId).limit(200), "observeMyCommentIds")

    /** How long this Firebase account has existed; reports from accounts under three days old don't count
     *  toward hiding a post (firestore.rules accountOlderThanDays). */
    fun accountAgeMs(): Long {
        val created = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.metadata?.creationTimestamp ?: return 0L
        return (System.currentTimeMillis() - created).coerceAtLeast(0L)
    }

    /** The post and its private owner record go in one batch: the rules only let an owner record be claimed
     *  together with the post it names. */
    suspend fun createTestimony(uid: String, post: TestimonyPostDoc) {
        val postRef = db.collection("testimonies").document()
        db.runBatch { batch ->
            batch.set(postRef, post)
            batch.set(db.collection("testimonyOwners").document(postRef.id), mapOf("uid" to uid, "createdAt" to post.createdAt))
        }.await()
    }

    suspend fun deleteTestimony(postId: String) {
        val postRef = db.collection("testimonies").document(postId)
        try {
            db.runBatch { batch ->
                batch.delete(postRef)
                batch.delete(db.collection("testimonyOwners").document(postId))
            }.await()
        } catch (e: Exception) {
            // A post from before owner records existed has none to delete.
            postRef.delete().await()
        }
    }

    suspend fun setTestimonyAnswered(postId: String, answered: Boolean, note: String) {
        db.collection("testimonies").document(postId)
            .update(mapOf("answered" to answered, "answeredNote" to note)).await()
    }

    /** The private "I'm praying" record and the public count move together, so nobody can see who is praying
     *  and nobody can push the count without their own record. */
    suspend fun togglePraying(postId: String, uid: String, currentlyPraying: Boolean) {
        val postRef = db.collection("testimonies").document(postId)
        val mine = db.collection("testimonyPraying").document(uid).collection("posts").document(postId)
        db.runBatch { batch ->
            if (currentlyPraying) {
                batch.delete(mine)
                batch.update(postRef, "prayingCount", FieldValue.increment(-1))
            } else {
                batch.set(mine, mapOf("createdAt" to System.currentTimeMillis()))
                batch.update(postRef, "prayingCount", FieldValue.increment(1))
            }
        }.await()
    }

    /** A Report button's report, for the HolySteps team's moderation queue (firestore.rules: create-only; only the
     *  server reads contentReports). [fields] come from ContentReports.fields. */
    suspend fun fileReport(fields: Map<String, Any>) {
        db.collection("contentReports").add(fields + ("createdAt" to FieldValue.serverTimestamp())).await()
    }

    /** One private report record per account. [counts] (the account is old enough) also bumps the public count
     *  that hides a post; a newer account's report still reaches the team through contentReports. */
    suspend fun reportTestimony(postId: String, uid: String, counts: Boolean) {
        val postRef = db.collection("testimonies").document(postId)
        val mine = postRef.collection("reports").document(uid)
        db.runBatch { batch ->
            batch.set(mine, mapOf("createdAt" to System.currentTimeMillis()))
            if (counts) batch.update(postRef, "reportCount", FieldValue.increment(1))
        }.await()
    }

    fun observeTestimonyComments(postId: String, limit: Long = 200): Flow<List<Pair<String, TestimonyCommentDoc>>> = callbackFlow {
        val reg = db.collection("testimonies").document(postId).collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING).limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeTestimonyComments", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(TestimonyCommentDoc::class.java)?.let { d.id to it } } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    /** The comment, its private owner record and the post's counter in one batch; the rules tie the counter to
     *  the comment named in lastCommentId, so the count can't be pushed on its own. */
    suspend fun addTestimonyComment(uid: String, postId: String, comment: TestimonyCommentDoc) {
        val postRef = db.collection("testimonies").document(postId)
        val commentRef = postRef.collection("comments").document()
        db.runBatch { batch ->
            batch.set(commentRef, comment)
            batch.set(db.collection("commentOwners").document(commentRef.id), mapOf("uid" to uid, "postId" to postId))
            batch.update(postRef, mapOf("commentCount" to FieldValue.increment(1), "lastCommentId" to commentRef.id))
        }.await()
    }

    /** [mine]: the caller wrote it (so its owner record goes too); otherwise the caller owns the post. */
    suspend fun deleteTestimonyComment(postId: String, commentId: String, mine: Boolean) {
        val postRef = db.collection("testimonies").document(postId)
        val commentRef = postRef.collection("comments").document(commentId)
        db.runBatch { batch ->
            batch.delete(commentRef)
            if (mine) batch.delete(db.collection("commentOwners").document(commentId))
            batch.update(postRef, mapOf("commentCount" to FieldValue.increment(-1), "lastCommentId" to commentId))
        }.await()
    }

    // ── Reading together (Bible reading plans shared with friends) ──────────────

    suspend fun createReadingGroup(uid: String, displayName: String, name: String, planId: String, startDate: String): Pair<String, String> {
        val ref = db.collection("readingGroups").document()
        val code = com.holysteps.app.data.generateInviteCode("READ")
        val now = System.currentTimeMillis()
        ref.set(
            com.holysteps.app.data.ReadingGroupDoc(
                name = name, planId = planId, startDate = startDate, memberUids = listOf(uid), inviteCode = code, ownerUid = uid, createdAt = now
            )
        ).await()
        ref.collection("members").document(uid).set(com.holysteps.app.data.ReadingMemberDoc(displayName = displayName, joinedAt = now, updatedAt = now)).await()
        createInviteCode(code, "readingGroup", ref.id, uid)
        return ref.id to code
    }

    /** The group joined, or null if the code isn't a reading group's. */
    suspend fun joinReadingGroupByCode(uid: String, displayName: String, code: String): String? {
        val invite = resolveInviteCode(code) ?: return null
        if (invite.type != "readingGroup") return null
        val ref = db.collection("readingGroups").document(invite.targetId)
        ref.update(mapOf("memberUids" to FieldValue.arrayUnion(uid), "joinCode" to cleanInviteCode(code))).await()
        val member = ref.collection("members").document(uid)
        // Joining again keeps the days already read.
        val existing = try { member.get().await().toObjectSafe(com.holysteps.app.data.ReadingMemberDoc::class.java) } catch (_: Exception) { null }
        val now = System.currentTimeMillis()
        member.set(
            com.holysteps.app.data.ReadingMemberDoc(
                displayName = displayName, joinedAt = existing?.joinedAt?.takeIf { it > 0 } ?: now, done = existing?.done ?: emptyList(), updatedAt = now
            )
        ).await()
        return invite.targetId
    }

    fun observeReadingGroup(groupId: String): Flow<com.holysteps.app.data.ReadingGroupDoc?> =
        docFlow("readingGroups", groupId, com.holysteps.app.data.ReadingGroupDoc::class.java)

    fun observeMyReadingGroups(uid: String): Flow<List<Pair<String, com.holysteps.app.data.ReadingGroupDoc>>> = callbackFlow {
        val reg = db.collection("readingGroups").whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeMyReadingGroups", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(com.holysteps.app.data.ReadingGroupDoc::class.java)?.let { d.id to it } } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun observeReadingMembers(groupId: String): Flow<List<Pair<String, com.holysteps.app.data.ReadingMemberDoc>>> =
        collectionFlow(db.collection("readingGroups").document(groupId).collection("members"), com.holysteps.app.data.ReadingMemberDoc::class.java)

    suspend fun saveReadingProgress(groupId: String, uid: String, member: com.holysteps.app.data.ReadingMemberDoc) {
        db.collection("readingGroups").document(groupId).collection("members").document(uid).set(member).await()
    }

    /** One day's reflections, newest first (sorted here, so no composite index is needed). */
    fun observeReadingNotes(groupId: String, day: Int): Flow<List<Pair<String, com.holysteps.app.data.ReadingNoteDoc>>> = callbackFlow {
        val reg = db.collection("readingGroups").document(groupId).collection("notes")
            .whereEqualTo("day", day.toLong()).limit(200)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeReadingNotes", err); trySend(emptyList()); return@addSnapshotListener }
                val list = snap?.documents?.mapNotNull { d -> d.toObjectSafe(com.holysteps.app.data.ReadingNoteDoc::class.java)?.let { d.id to it } } ?: emptyList()
                trySend(list.sortedByDescending { it.second.createdAt })
            }
        awaitClose { reg.remove() }
    }

    suspend fun addReadingNote(groupId: String, note: com.holysteps.app.data.ReadingNoteDoc) {
        db.collection("readingGroups").document(groupId).collection("notes").add(note).await()
    }

    suspend fun deleteReadingNote(groupId: String, noteId: String) {
        db.collection("readingGroups").document(groupId).collection("notes").document(noteId).delete().await()
    }

    suspend fun renameReadingGroup(groupId: String, name: String) {
        db.collection("readingGroups").document(groupId).update("name", name).await()
    }

    suspend fun leaveReadingGroup(groupId: String, uid: String) {
        val ref = db.collection("readingGroups").document(groupId)
        try { ref.collection("members").document(uid).delete().await() } catch (e: Exception) { Log.w(TAG, "leaveReadingGroup member", e) }
        ref.update("memberUids", FieldValue.arrayRemove(uid)).await()
    }

    // ── Church (a church space with the week's sermon) ──────────────────────────

    suspend fun createChurch(uid: String, displayName: String, name: String): Pair<String, String> {
        val ref = db.collection("churches").document()
        val code = com.holysteps.app.data.generateInviteCode("CHURCH")
        val now = System.currentTimeMillis()
        // Written as plain maps with only the fields firestore.rules lets a new church have (the data class has more,
        // for the church plan and the challenge, which only leaders set later).
        ref.set(mapOf("name" to name, "ownerUid" to uid, "adminUids" to listOf(uid), "memberUids" to listOf(uid), "inviteCode" to code, "createdAt" to now)).await()
        ref.collection("members").document(uid).set(mapOf("displayName" to displayName, "joinedAt" to now)).await()
        createInviteCode(code, "church", ref.id, uid)
        return ref.id to code
    }

    suspend fun joinChurchByCode(uid: String, displayName: String, code: String): String? {
        val invite = resolveInviteCode(code) ?: return null
        if (invite.type != "church") return null
        val ref = db.collection("churches").document(invite.targetId)
        ref.update(mapOf("memberUids" to FieldValue.arrayUnion(uid), "joinCode" to cleanInviteCode(code))).await()
        ref.collection("members").document(uid)
            .set(mapOf("displayName" to displayName, "joinedAt" to System.currentTimeMillis()), com.google.firebase.firestore.SetOptions.merge()).await()
        return invite.targetId
    }

    /** The Church Cup board: churches ranked by their members' average challenge steps (written by the server). */
    fun observeCupStandings(): Flow<com.holysteps.app.data.CupStandings?> =
        docFlow("cupStandings", "current", com.holysteps.app.data.CupStandings::class.java)

    fun observeChurch(churchId: String): Flow<com.holysteps.app.data.ChurchDoc?> =
        docFlow("churches", churchId, com.holysteps.app.data.ChurchDoc::class.java)

    fun observeMyChurches(uid: String): Flow<List<Pair<String, com.holysteps.app.data.ChurchDoc>>> = callbackFlow {
        val reg = db.collection("churches").whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeMyChurches", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(com.holysteps.app.data.ChurchDoc::class.java)?.let { d.id to it } } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun observeChurchMembers(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.ChurchMemberDoc>>> =
        collectionFlow(db.collection("churches").document(churchId).collection("members"), com.holysteps.app.data.ChurchMemberDoc::class.java)

    /** The church's sermons, newest first (the latest 52, about a year of Sundays). */
    fun observeSermons(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.SermonDoc>>> = callbackFlow {
        val reg = db.collection("churches").document(churchId).collection("sermons")
            .orderBy("date", Query.Direction.DESCENDING).limit(52)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeSermons", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(com.holysteps.app.data.SermonDoc::class.java)?.let { d.id to it } } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    /** Posts a new sermon ([sermonId] blank) or saves changes to one. */
    suspend fun saveSermon(churchId: String, sermonId: String, sermon: com.holysteps.app.data.SermonDoc) {
        val col = db.collection("churches").document(churchId).collection("sermons")
        if (sermonId.isBlank()) col.add(sermon).await() else col.document(sermonId).set(sermon).await()
    }

    suspend fun deleteSermon(churchId: String, sermonId: String) {
        db.collection("churches").document(churchId).collection("sermons").document(sermonId).delete().await()
    }

    suspend fun setChurchLeaders(churchId: String, adminUids: List<String>) {
        db.collection("churches").document(churchId).update("adminUids", adminUids).await()
    }

    /** A leader links (or, with "", unlinks) the church plan's code. The code goes in private/plan (leaders only,
     *  firestore.rules); the church doc keeps only planLinked, and loses any older planCode, in the same batch. */
    suspend fun setChurchPlanCode(churchId: String, code: String) {
        val church = db.collection("churches").document(churchId)
        db.runBatch { batch ->
            batch.set(church.collection("private").document("plan"), mapOf("planCode" to code))
            batch.update(church, mapOf("planLinked" to code.isNotBlank(), "planCode" to FieldValue.delete()))
        }.await()
    }

    /** A leader starts a church challenge, or ends it ([challenge] null). */
    suspend fun setChurchChallenge(churchId: String, challenge: com.holysteps.app.data.ChurchChallenge?) {
        val ref = db.collection("churches").document(churchId)
        if (challenge == null) ref.update("challenge", FieldValue.delete()).await()
        else ref.update("challenge", mapOf("title" to challenge.title, "goalSteps" to challenge.goalSteps,
            "startDate" to challenge.startDate, "endDate" to challenge.endDate, "createdBy" to challenge.createdBy,
            "groups" to challenge.groups, "cup" to challenge.cup)).await()
    }

    /**
     * This member's step totals for the church (only while they count their steps for it). [sig]: this app's signature
     * over the totals when the phone holds a signing key (see StepTrust); without one, an earlier signature is removed.
     */
    suspend fun updateChurchMemberSteps(churchId: String, uid: String, share: Boolean, weekKey: String, weekSteps: Long, challengeKey: String, challengeSteps: Long, sig: String? = null) {
        db.collection("churches").document(churchId).collection("members").document(uid).update(mapOf(
            "shareSteps" to share, "weekKey" to weekKey, "weekSteps" to weekSteps,
            "challengeKey" to challengeKey, "challengeSteps" to challengeSteps, "stepsAt" to System.currentTimeMillis(),
            "sig" to (sig ?: FieldValue.delete())
        )).await()
    }

    // ── Church care (see data/ChurchCare.kt) ────────────────────────────────

    private fun church(churchId: String) = db.collection("churches").document(churchId)

    /** The sermon week a member is following and the days of it they did. */
    suspend fun setSermonWeek(churchId: String, uid: String, sermonId: String, days: Int) {
        church(churchId).collection("members").document(uid).update(mapOf("sermonId" to sermonId, "sermonDays" to days.coerceIn(0, 31))).await()
    }

    /** A new member's first steps (NewcomerPath bits). */
    suspend fun setNewcomerPath(churchId: String, uid: String, path: Int) {
        church(churchId).collection("members").document(uid).update("path", path.coerceIn(0, 7)).await()
    }

    fun observeMyCare(churchId: String, uid: String): Flow<com.holysteps.app.data.ChurchCareDoc?> = callbackFlow {
        val reg = church(churchId).collection("care").document(uid).addSnapshotListener { snap, err ->
            if (err != null) { trySend(null); return@addSnapshotListener }
            trySend(snap?.takeIf { it.exists() }?.toObjectSafe(com.holysteps.app.data.ChurchCareDoc::class.java))
        }
        awaitClose { reg.remove() }
    }

    /** Leaders only: everyone who opted in to being checked on. */
    fun observeChurchCare(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.ChurchCareDoc>>> =
        collectionFlow(church(churchId).collection("care"), com.holysteps.app.data.ChurchCareDoc::class.java)

    /** A member's own choice and the day they were last here. [exists]: whether their care document is there yet. */
    suspend fun setMyCare(churchId: String, uid: String, optIn: Boolean, name: String, lastActive: String, exists: Boolean) {
        val ref = church(churchId).collection("care").document(uid)
        val data = mapOf("optIn" to optIn, "name" to name.take(160), "lastActive" to lastActive)
        if (exists) ref.update(data).await() else ref.set(data).await()
    }

    suspend fun markCareChecked(churchId: String, memberUid: String, byUid: String, day: String) {
        church(churchId).collection("care").document(memberUid).update(mapOf("checkedAt" to day, "checkedBy" to byUid)).await()
    }

    /** The care buddy pairings this account can see: all of them for a leader, otherwise the ones they are in. */
    fun observeBuddies(churchId: String, uid: String, leader: Boolean): Flow<List<Pair<String, com.holysteps.app.data.CareBuddyDoc>>> {
        val col = church(churchId).collection("buddies")
        if (leader) return collectionFlow(col, com.holysteps.app.data.CareBuddyDoc::class.java)
        return callbackFlow {
            var a: List<Pair<String, com.holysteps.app.data.CareBuddyDoc>> = emptyList()
            var b: List<Pair<String, com.holysteps.app.data.CareBuddyDoc>> = emptyList()
            fun read(snap: com.google.firebase.firestore.QuerySnapshot?) =
                snap?.documents?.mapNotNull { d -> d.toObjectSafe(com.holysteps.app.data.CareBuddyDoc::class.java)?.let { d.id to it } } ?: emptyList()
            val ra = col.whereEqualTo("aUid", uid).addSnapshotListener { snap, err -> if (err == null) { a = read(snap); trySend(a + b) } }
            val rb = col.whereEqualTo("bUid", uid).addSnapshotListener { snap, err -> if (err == null) { b = read(snap); trySend(a + b) } }
            awaitClose { ra.remove(); rb.remove() }
        }
    }

    suspend fun createBuddies(churchId: String, doc: com.holysteps.app.data.CareBuddyDoc) {
        church(churchId).collection("buddies").add(mapOf(
            "aUid" to doc.aUid, "aName" to doc.aName.take(160), "bUid" to doc.bUid, "bName" to doc.bName.take(160),
            "startDate" to doc.startDate, "createdBy" to doc.createdBy, "callWeeks" to 0L, "lastCall" to ""
        )).await()
    }

    suspend fun markBuddyCall(churchId: String, pairId: String, callWeeks: Long, day: String) {
        church(churchId).collection("buddies").document(pairId).update(mapOf("callWeeks" to callWeeks, "lastCall" to day)).await()
    }

    suspend fun endBuddies(churchId: String, pairId: String) {
        church(churchId).collection("buddies").document(pairId).delete().await()
    }

    suspend fun setChurchCenter(churchId: String, center: com.holysteps.app.data.ChurchCenter) {
        church(churchId).update("center", mapOf("lat" to center.lat, "lon" to center.lon)).await()
    }

    fun observePrayerSquares(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.PrayerSquareDoc>>> =
        collectionFlow(church(churchId).collection("prayerSquares"), com.holysteps.app.data.PrayerSquareDoc::class.java)

    /** Adds one prayer walk to each square it crossed. Each square is its own small transaction, so one busy square
     *  never holds up the rest. Returns how many squares were added to. */
    suspend fun addPrayerWalk(churchId: String, squares: Collection<String>, day: String): Int {
        var added = 0
        for (sq in squares) {
            val ref = church(churchId).collection("prayerSquares").document(sq)
            try {
                db.runTransaction { tx ->
                    val cur = tx.get(ref)
                    val walks = if (cur.exists()) (cur.getLong("walks") ?: 0L) + 1 else 1L
                    tx.set(ref, mapOf("walks" to walks, "lastDay" to day))
                }.await()
                added++
            } catch (e: Exception) { Log.w(TAG, "addPrayerWalk $sq", e) }
        }
        return added
    }

    /** A license, read to show a church plan's seats (any signed-in account may read one by its code). */
    /** True when [uid] bought a Church plan: their plan code is a church code whose first seat is theirs. */
    suspend fun isChurchPlanBuyer(uid: String): Boolean = try {
        val code = db.collection("users").document(uid).get().await().getString("planLicenseCode").orEmpty()
        if (code.isBlank()) false else {
            val lic = readLicense(code)
            lic != null && !lic.revoked && lic.planId.startsWith("church") && lic.redeemedByUids.firstOrNull() == uid
        }
    } catch (e: Exception) { Log.w(TAG, "isChurchPlanBuyer", e); false }

    /** The church plan code a church's leaders linked ("" when none, or when this account can't read it). */
    suspend fun churchPlanCode(churchId: String): String = try {
        // Leaders read it from private/plan; an older church still has it on the church doc.
        val priv = runCatching { db.collection("churches").document(churchId).collection("private").document("plan").get().await() }.getOrNull()
        if (priv != null && priv.exists()) priv.getString("planCode").orEmpty()
        else db.collection("churches").document(churchId).get().await().getString("planCode").orEmpty()
    } catch (e: Exception) { Log.w(TAG, "churchPlanCode", e); "" }

    suspend fun readLicense(code: String): LicenseDoc? = try {
        db.collection("licenses").document(code).get().await().toObjectSafe(LicenseDoc::class.java)
    } catch (e: Exception) { Log.w(TAG, "readLicense failed", e); null }

    suspend fun renameChurch(churchId: String, name: String) {
        db.collection("churches").document(churchId).update("name", name).await()
    }

    suspend fun leaveChurch(churchId: String, uid: String) {
        val ref = db.collection("churches").document(churchId)
        try { ref.collection("members").document(uid).delete().await() } catch (e: Exception) { Log.w(TAG, "leaveChurch member", e) }
        ref.update("memberUids", FieldValue.arrayRemove(uid)).await()
    }

    /** Only the person who started it can close a church space. */
    suspend fun deleteChurch(churchId: String) {
        db.collection("churches").document(churchId).delete().await()
    }

    // ── Generic helpers ───────────────────────────────────────────────────────

    private fun <T> docFlow(collection: String, id: String, clazz: Class<T>, subPath: String? = null): Flow<T?> = callbackFlow {
        val ref = if (subPath != null) db.collection(subPath).document(id) else db.collection(collection).document(id)
        val reg = ref.addSnapshotListener { snap, err ->
            // Emit null on error (not a silent return) so a screen waiting on this never hangs on a spinner.
            if (err != null) { Log.w(TAG, "docFlow($collection/$id)", err); trySend(null); return@addSnapshotListener }
            trySend(if (snap != null && snap.exists()) snap.toObjectSafe(clazz) else null)
        }
        awaitClose { reg.remove() }
    }

    private fun <T> collectionFlow(ref: com.google.firebase.firestore.CollectionReference, clazz: Class<T>): Flow<List<Pair<String, T>>> = callbackFlow {
        val reg = ref.addSnapshotListener { snap, err ->
            // Emit empty on error (not a silent return) so a list screen waiting on this never hangs on a spinner.
            if (err != null) { Log.w(TAG, "collectionFlow", err); trySend(emptyList()); return@addSnapshotListener }
            trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(clazz)?.let { d.id to it } } ?: emptyList())
        }
        awaitClose { reg.remove() }
    }
}

/** How recently a searcher must have refreshed its place in the duel queue to be matched. */
private const val DUEL_QUEUE_FRESH_MS = 20_000L

/** A duel older than this that never finished is treated as over. */
private const val DUEL_STALE_MS = 15 * 60_000L

/**
 * The fields the app writes on users/{uid} (owner-only). Pure, so the S15 rule is tested on a computer
 * (PrivacyGuardsTest): no step totals or prayer streak, ever.
 */
object ProfileFields {
    const val LEAGUE_OPT_IN = "leagueOptIn"
    /** Sent by versions before Dec 2026; now deleted once and never sent again. */
    val OLD_TOTALS = listOf("weeklySteps", "prayerStreak")

    /**
     * [adultConfirmed]: the person's own 18+ statement from the birth year on this phone (the year itself stays here).
     * It gates public community posting and live voice, as on iPhone (AdultCommunityAccess). Every caller passes it, so a
     * write for another reason (a duel rating) never resets it.
     */
    fun privateProfile(displayName: String, duelRating: Int, lastActiveAt: Long, appVersion: String, adultConfirmed: Boolean = false): Map<String, Any> = mapOf(
        "displayName" to displayName,
        "duelRating" to duelRating,
        "lastActiveAt" to lastActiveAt,
        "appVersion" to appVersion,
        "adultConfirmed" to adultConfirmed
    )
}
