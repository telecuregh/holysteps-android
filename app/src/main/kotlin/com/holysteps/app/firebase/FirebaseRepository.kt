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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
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

        /** The name this person shows in groups (set by the app as it loads); goes only inside sealed cards. */
        @Volatile var myDisplayName: String = ""
        /** A group this phone can't open yet: another member's phone hands it the key the next time they open the group. */
        const val WAITING_NAME = "Waiting for the group to update"

        /** Pure: the v2 post (no author uid or key; the token's hash and a 90-day expiry). Tested. */
        fun wallPostFields(post: TestimonyPostDoc, ah: String, exp: com.google.firebase.Timestamp): Map<String, Any> = mapOf(
            "v" to 2, "ah" to ah, "authorName" to (if (post.anonymous) "" else post.authorName), "anonymous" to post.anonymous, "type" to post.type,
            "text" to post.text, "createdAt" to post.createdAt, "exp" to exp, "prayingCount" to 0L, "commentCount" to 0L, "lastCommentId" to "",
            "answered" to false, "answeredNote" to "", "flagged" to post.flagged, "ev" to 0L)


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

    private fun myName(): String = myDisplayName.ifBlank { "A member" }.take(60)
    private fun currentUid(): String = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()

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
        // Teen Mode (Phase 1): no profile, no name, nothing discoverable. The teen's users doc holds only what the server
        // writes (age band, plans); publicProfiles is never written (TEEN-CONTRACT §1.1).
        if (com.holysteps.app.data.TeenMode.isTeen) return
        db.collection("users").document(uid).set(
            ProfileFields.privateProfile(doc.displayName, doc.duelRating, doc.lastActiveAt, doc.appVersion, doc.adultConfirmed) +
                // Step totals and the prayer streak are no longer kept on the account (S15; nothing reads them): the
                // values earlier versions sent are deleted once (firestore.rules NO_PROFILE_TOTALS needs them gone).
                (if (clearOldTotals) ProfileFields.OLD_TOTALS.associateWith { FieldValue.delete() } else emptyMap()) +
                ProfileFields.OLD_PERSONAL.associateWith { FieldValue.delete() },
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

    /** Files this account's deletion request (one per account; the server deletes the account at once, AccountDeletion).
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

    /**
     * The v2 invite (CONTRACT.md 2.2): `{v: 2, type, targetId, createdAt, exp}` and no creator uid. firestore.rules let
     * only the target's holder publish it (a partner link's or pair's owner, a church's owner or leader), and only the
     * code the target itself stores as inviteCode, so the target must already carry the code (or be changed in the
     * same batch). exp (TTL) is at most 30 days; [refreshInviteCode] keeps a long-lived code alive.
     */
    fun inviteV2Fields(type: String, targetId: String): Map<String, Any> = mapOf(
        "v" to 2, "type" to type, "targetId" to targetId, "createdAt" to System.currentTimeMillis(), "exp" to sealedGroups.exp(30.0))

    suspend fun createInviteCode(code: String, type: String, targetId: String) {
        db.collection("inviteCodes").document(code).set(inviteV2Fields(type, targetId)).await()
    }

    private val refreshedInvites = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * Once per app run: a v2 code that is past a third of its life gets exp pushed forward, and one the TTL policy has
     * already removed is published again (the target still names it). An old-shape code (no exp) never expires and is
     * left alone. Best effort; a failure just leaves it for next time.
     */
    suspend fun refreshInviteCode(code: String, type: String, targetId: String) {
        if (code.isBlank() || !refreshedInvites.add("$type/$targetId/$code")) return
        val ref = db.collection("inviteCodes").document(code)
        runCatching {
            val snap = ref.get().await()
            when {
                !snap.exists() -> ref.set(inviteV2Fields(type, targetId)).await()
                snap.contains("createdBy") -> Unit
                (snap.getTimestamp("exp")?.toDate()?.time ?: 0L) - System.currentTimeMillis() < 20L * 86_400_000L ->
                    ref.update("exp", sealedGroups.exp(30.0)).await()
            }
        }.onFailure { refreshedInvites.remove("$type/$targetId/$code"); Log.w(TAG, "refreshInviteCode", it) }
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

    // ── Sealed groups (subpoena-free, 1.4.392; CONTRACT.md 2.1-2.4 and 5) ─────
    // Every group below lives in sg/{gid}: names, what people write and even the kind of group are sealed on the
    // phones (SealedGroups). The ids the screens see are sealed-group ids. Old groups (faithLeagues, cycleCircles...)
    // are moved over on first open by the member's phone (moveMyLegacy*), their own plaintext then deleted.

    private val app get() = com.holysteps.app.HolyStepsApp.instance
    private val sealedGroups by lazy { SealedGroups(db, app) }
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

    /** Moves each old group of [col] this account is in, once per app run. [one] does the feature's own part. */
    private suspend fun moveLegacy(col: String, uid: String, one: suspend (DocumentSnapshot) -> Unit) {
        if (!movedThisRun.add("$col|$uid")) return
        val docs = runCatching { db.collection(col).whereArrayContains("memberUids", uid).get().await().documents }.getOrElse { movedThisRun.remove("$col|$uid"); return }
        // The privacy promise mentions older plain-text group posts only while this account still has old groups (a
        // church itself isn't one: it stays where it is).
        if (col != "churches") com.holysteps.app.data.PrivacyPromise.setLegacyFound(app, col, docs.isNotEmpty())
        for (d in docs) runCatching { one(d) }.onFailure { Log.w(TAG, "moveLegacy $col/${d.id}", it) }
    }

    private fun <T> Flow<T>.movingLegacy(block: suspend () -> Unit): Flow<T> = onStart {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runCatching { block() } }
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
        return sealedGroups.join(uid, inv, json("name" to myName()), "faith")
    }

    fun observeFaithLeague(groupId: String): Flow<FaithLeagueDoc?> = sealedGroups.observe(groupId).map { g ->
        g?.meta?.let { m ->
            com.holysteps.app.data.DocJson.fromJson(m, FaithLeagueDoc::class.java,
                mapOf("memberUids" to g.memberUids, "inviteCode" to shareable(g), "createdBy" to g.ownerUid))
        }
    }.onStart { runCatching { openedGroup(groupId, currentUid()) } }

    fun observeMyFaithLeagues(uid: String): Flow<List<FaithLeagueSummary>> =
        summaries(uid, "faith") { it.meta?.optString("type").orEmpty().ifBlank { "SMALL_GROUP" } }.movingLegacy { moveMyLegacyFaith(uid) }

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

    private suspend fun moveMyLegacyFaith(uid: String) = moveLegacy("faithLeagues", uid) { d ->
        val old = d.toObjectSafe(FaithLeagueDoc::class.java) ?: return@moveLegacy
        val gid = sealedGroups.moveLegacy("faithLeagues", d.id, uid, "faith", "FAITH", 1, old.createdBy) {
            com.holysteps.app.data.DocJson.toJson(old, skip = setOf("memberUids", "inviteCode", "createdBy")) to json("name" to myName())
        } ?: return@moveLegacy
        if (!com.holysteps.app.data.SealedKeys.hasAny(app, gid) || sealedGroups.read(gid)?.meta == null) return@moveLegacy
        if (sealedGroups.readMembers(gid)[uid]?.data == null) runCatching { sealedGroups.writeCard(gid, uid, json("name" to myName())) }
        val ref = db.collection("faithLeagues").document(d.id)
        runCatching { ref.collection("weeklyStats").document(uid).get().await().toObjectSafe(FaithLeagueWeeklyStatDoc::class.java) }.getOrNull()?.let {
            upsertFaithLeagueWeeklyStat(gid, uid, it); runCatching { ref.collection("weeklyStats").document(uid).delete().await() }
        }
        runCatching { ref.collection("missionSteps").document(uid).get().await().toObjectSafe(MissionStepDoc::class.java) }.getOrNull()?.let {
            upsertMissionSteps(gid, uid, it); runCatching { ref.collection("missionSteps").document(uid).delete().await() }
        }
    }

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

    // ── Duel challenges (DUEL-CHALLENGE-CONTRACT.md; shareable, played any time) ──────────────────────────────────
    // `dc/{cid}` holds a mode, a size, a count, times and a random hash; `dc/{cid}/results/{pid}` one score per player.
    // No account id, code, question or plaintext name is written: names are sealed with a key made from the code. The
    // live matchmaking duels and their ratings are separate collections that this section never reads or writes.

    /** What reading one challenge gave: the challenge, "no such challenge", or "couldn't reach it" (offline, no cache). */
    sealed class DcRead {
        data class Found(val challenge: com.holysteps.app.data.DcChallenge) : DcRead()
        object NotFound : DcRead()
        object Offline : DcRead()
    }

    /** What happened to a result's batch: posted, accepted for later (offline queue), or refused for good. */
    enum class DcPost { POSTED, QUEUED, REJECTED }

    private fun dcNow() = runCatching { com.holysteps.app.data.PlanClock.now() }.getOrDefault(System.currentTimeMillis())
    private fun dcTs(ms: Long) = com.google.firebase.Timestamp(java.util.Date(ms))

    private fun dcParse(code: String, d: DocumentSnapshot): com.holysteps.app.data.DcChallenge? {
        if (!d.exists()) return null
        val mode = d.getString("mode")?.takeIf { it in com.holysteps.app.data.DuelChallenge.MODES } ?: return null
        val key = com.holysteps.app.data.PairCrypto.key(code, com.holysteps.app.data.DuelChallenge.keyDoc(d.id))
        val cn = com.holysteps.app.data.PairCrypto.open(key, d.getString("box"), com.holysteps.app.data.DuelChallenge.docPath(d.id))?.optString("cn").orEmpty()
        return com.holysteps.app.data.DcChallenge(d.id, mode, (d.getLong("pv") ?: 1L).toInt(), (d.getLong("max") ?: 0L).toInt(),
            (d.getLong("players") ?: 0L).toInt(), d.getTimestamp("exp")?.toDate()?.time ?: 0L, cn)
    }

    /** Makes the challenge document. The name is sealed; returns the `exp` (ms) written. */
    suspend fun createDuelChallenge(code: String, mode: String, max: Int, hostName: String, creatorToken: String): Long {
        val dc = com.holysteps.app.data.DuelChallenge
        val cid = dc.cid(code)
        val key = com.holysteps.app.data.PairCrypto.key(code, dc.keyDoc(cid))
        val box = com.holysteps.app.data.PairCrypto.seal(key, org.json.JSONObject().put("cn", hostName), dc.docPath(cid))
        val now = dcNow()
        val expMs = dc.expFor(now)
        val fields = dc.challengeFields(mode, max, dc.ah(creatorToken), box, now, expMs).toMutableMap<String, Any>()
        fields["exp"] = dcTs(expMs)
        db.collection("dc").document(cid).set(fields).await()
        return expMs
    }

    /** One read of a challenge (the cache answers offline when the phone has seen it). */
    suspend fun getDuelChallenge(code: String): DcRead {
        val cid = com.holysteps.app.data.DuelChallenge.cid(code)
        return try {
            val snap = db.collection("dc").document(cid).get().await()
            dcParse(code, snap)?.let { DcRead.Found(it) } ?: DcRead.NotFound
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { DcRead.Offline }
    }

    /** The challenge document, live (players, size, exp). Null while it can't be read. */
    fun observeDuelChallenge(code: String): Flow<com.holysteps.app.data.DcChallenge?> = callbackFlow {
        val cid = com.holysteps.app.data.DuelChallenge.cid(code)
        val reg = db.collection("dc").document(cid).addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, "observeDuelChallenge: ${err.code}"); return@addSnapshotListener }
            trySend(snap?.let { dcParse(code, it) })
        }
        awaitClose { reg.remove() }
    }

    /** The leaderboard, live: shown rows only (`hid == false`), best score first, then the quicker time; up to 50. */
    fun observeDuelResults(code: String): Flow<List<com.holysteps.app.data.DuelChallenge.Row>> = callbackFlow {
        val dc = com.holysteps.app.data.DuelChallenge
        val cid = dc.cid(code)
        val key = com.holysteps.app.data.PairCrypto.key(code, dc.keyDoc(cid))
        val reg = db.collection("dc").document(cid).collection("results").whereEqualTo("hid", false)
            .orderBy("s", Query.Direction.DESCENDING).orderBy("ms", Query.Direction.ASCENDING).limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeDuelResults: ${err.code}"); return@addSnapshotListener }
                val now = dcNow()
                val rows = snap?.documents.orEmpty().mapNotNull { d ->
                    // TTL can lag a day: a row past its `exp` is ignored.
                    if ((d.getTimestamp("exp")?.toDate()?.time ?: Long.MAX_VALUE) <= now) return@mapNotNull null
                    val name = com.holysteps.app.data.PairCrypto.open(key, d.getString("box"), dc.resultPath(cid, d.id))?.optString("n").orEmpty()
                    com.holysteps.app.data.DuelChallenge.Row(d.id, (d.getLong("s") ?: 0L).toInt(), d.getLong("ms") ?: 0L, (d.getLong("c") ?: 0L).toInt(), d.getBoolean("t") ?: false, name, d.getLong("at") ?: 0L)
                }
                trySend(dc.sortRows(rows))
            }
        awaitClose { reg.remove() }
    }

    /** True/false when the phone can tell whether this player's result is already on the server; null when it can't. */
    suspend fun duelResultExists(cid: String, pid: String): Boolean? = try {
        db.collection("dc").document(cid).collection("results").document(pid).get().await().exists()
    } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }

    /**
     * Posts one result: the result document and the challenge's counter (+1) in ONE batch (the hard cap without a
     * query). Offline, Firestore keeps the batch and sends it later: this returns QUEUED after a short wait, and
     * [onSettled] tells the final outcome when the batch finishes. A refusal (full, closed, already there) is REJECTED.
     */
    suspend fun postDuelResult(
        code: String, expMs: Long, name: String, s: Int, ms: Long, c: Int, playerToken: String, onSettled: (DcPost) -> Unit,
    ): DcPost {
        val dc = com.holysteps.app.data.DuelChallenge
        val cid = dc.cid(code)
        val pid = dc.pid(cid, playerToken)
        val key = com.holysteps.app.data.PairCrypto.key(code, dc.keyDoc(cid))
        val box = com.holysteps.app.data.PairCrypto.seal(key, org.json.JSONObject().put("n", name), dc.resultPath(cid, pid))
        val fields = dc.resultFields(false, s, ms, c, box, dcNow(), expMs).toMutableMap<String, Any>()
        fields["exp"] = dcTs(expMs)
        val dcRef = db.collection("dc").document(cid)
        val task = db.batch()
            .set(dcRef.collection("results").document(pid), fields)
            .update(dcRef, mapOf("players" to FieldValue.increment(1), "last" to pid))
            .commit()
        fun outcome(t: com.google.android.gms.tasks.Task<Void>): DcPost {
            if (t.isSuccessful) return DcPost.POSTED
            val code2 = (t.exception as? com.google.firebase.firestore.FirebaseFirestoreException)?.code
            return when (code2) {
                com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED,
                com.google.firebase.firestore.FirebaseFirestoreException.Code.FAILED_PRECONDITION,
                com.google.firebase.firestore.FirebaseFirestoreException.Code.ALREADY_EXISTS,
                com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND -> DcPost.REJECTED
                else -> DcPost.QUEUED
            }
        }
        task.addOnCompleteListener { onSettled(outcome(it)) }
        return try {
            kotlinx.coroutines.withTimeout(6_000L) { task.await() }
            DcPost.POSTED
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) { DcPost.QUEUED }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { outcome(task) }
    }

    /** Host only: hides one player's row for everyone. The creator token goes in a create-only proof in the same batch. */
    suspend fun hideDuelResult(cid: String, pid: String, creatorToken: String) {
        val dcRef = db.collection("dc").document(cid)
        db.batch()
            .set(dcRef.collection("proofs").document(pid), mapOf("t" to creatorToken))
            .update(dcRef.collection("results").document(pid), "hid", true)
            .commit().await()
    }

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
        return sealedGroups.join(uid, inv, json("name" to displayName), "family")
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
        summaries(uid, "family") { "relay" }.movingLegacy { moveMyLegacyRelays(uid) }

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

    private suspend fun moveMyLegacyRelays(uid: String) = moveLegacy("familyRelays", uid) { d ->
        val old = d.toObjectSafe(FamilyRelayDoc::class.java) ?: return@moveLegacy
        val myName = old.memberNames.getOrNull(old.memberUids.indexOf(uid)).orEmpty().ifBlank { myName() }
        val gid = sealedGroups.moveLegacy("familyRelays", d.id, uid, "family", "RELAY", 2, old.createdBy) {
            json("name" to old.name, "createdAt" to old.createdAt) to json("name" to myName)
        } ?: return@moveLegacy
        if (sealedGroups.read(gid)?.meta == null) return@moveLegacy
        if (sealedGroups.readMembers(gid)[uid]?.data == null) runCatching { sealedGroups.writeCard(gid, uid, json("name" to myName)) }
        val sid = batonId(gid) ?: return@moveLegacy
        if (sealedGroups.readState(gid)[sid] == null) {
            sealedGroups.setState(gid, sid, json("t" to "baton", "order" to org.json.JSONArray(old.memberUids), "currentHolderIndex" to old.currentHolderIndex,
                "streakDays" to old.streakDays, "lastBatonPassAt" to old.lastBatonPassAt, "lastBatonPassDate" to old.lastBatonPassDate), 400.0)
            val log = runCatching { d.reference.collection("batonLog").orderBy("passedAt", Query.Direction.DESCENDING).limit(30).get().await().documents }.getOrDefault(emptyList())
            for (e in log) e.toObjectSafe(BatonLogEntryDoc::class.java)?.let { b ->
                sealedGroups.copyLegacyItem(gid, "baton", e.id, com.holysteps.app.data.DocJson.toJson(b), b.passedAt, 30.0, mine = false)
            }
        }
    }

    // ── Active Partner Coaching ──────────────────────────────────────────────

    suspend fun createPartnerLink(uid: String, ownerName: String): Pair<String, String> {
        val ref = db.collection("partnerLinks").document()
        val code = com.holysteps.app.data.generateInviteCode("LINK")
        ref.set(
            PartnerLinkDoc(
                // Names are sealed in cards/{uid} with the pairing key (1.4.392); the link holds none.
                ownerUid = uid, ownerName = "", partnerUid = "", status = "PENDING",
                inviteCode = code, createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
            )
        ).await()
        createInviteCode(code, "partnerLink", ref.id)
        pendingCardName[ref.id] = ownerName
        return ref.id to code
    }

    /** Names waiting for the pairing key to be stored on this phone (it is, right after create/accept). */
    private val pendingCardName = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** This person's sealed name card on a partner link (PairCrypto key), and the plaintext names blanked. */
    private suspend fun sealPartnerNames(linkId: String, uid: String, doc: PartnerLinkDoc) {
        val key = com.holysteps.app.data.PairKeys.key(app, linkId) ?: return
        val ref = db.collection("partnerLinks").document(linkId)
        val name = pendingCardName[linkId] ?: (if (doc.ownerUid == uid) doc.ownerName else doc.partnerName).ifBlank { myName() }
        val card = ref.collection("cards").document(uid)
        if (runCatching { card.get().await().exists() }.getOrDefault(true).not()) {
            runCatching { card.set(mapOf("v" to 2, "kid" to 0, "box" to com.holysteps.app.data.PairCrypto.seal(key, json("name" to name), "partnerLinks/$linkId/cards/$uid"),
                "at" to System.currentTimeMillis())).await(); pendingCardName.remove(linkId) }
        }
        if (doc.ownerName.isNotEmpty() || doc.partnerName.isNotEmpty())
            runCatching { ref.update(mapOf("ownerName" to "", "partnerName" to "", "updatedAt" to System.currentTimeMillis())).await() }
    }

    private suspend fun partnerCardNames(linkId: String): Map<String, String> {
        val key = com.holysteps.app.data.PairKeys.key(app, linkId) ?: return emptyMap()
        return runCatching { db.collection("partnerLinks").document(linkId).collection("cards").get().await().documents.associate { d ->
            d.id to com.holysteps.app.data.PairCrypto.open(key, d.getString("box"), "partnerLinks/$linkId/cards/${d.id}")?.optString("name").orEmpty() } }.getOrDefault(emptyMap())
    }

    suspend fun acceptPartnerLink(uid: String, partnerName: String, code: String): String? {
        val invite = resolveInviteCode(code) ?: return null
        if (invite.type != "partnerLink") return null
        db.collection("partnerLinks").document(invite.targetId)
            .update(mapOf("partnerUid" to uid, "partnerName" to "", "status" to "ACCEPTED", "updatedAt" to System.currentTimeMillis()))
            .await()
        pendingCardName[invite.targetId] = partnerName
        return invite.targetId
    }

    fun observeMyPartnerLinks(uid: String): Flow<List<Pair<String, PartnerLinkDoc>>> = callbackFlow {
        // Two single-field listeners (she owns a link, or she's the partner on one) instead of one OR query. An OR query
        // paired with the "uid in [ownerUid, partnerUid]" read rule isn't provably safe to Firestore, so it's rejected as
        // a list — and because the old listener swallowed that error, the screen spun forever. Each equality query here is
        // allowed by the rule and needs no composite index; on error we still emit so the UI never hangs on a spinner.
        val byOwner = HashMap<String, PartnerLinkDoc>()
        val byPartner = HashMap<String, PartnerLinkDoc>()
        val names = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
        fun emitMerged() {
            val merged = LinkedHashMap<String, PartnerLinkDoc>()
            merged.putAll(byOwner); merged.putAll(byPartner)
            trySend(merged.map { (id, d) ->
                val n = names[id].orEmpty()
                id to d.copy(ownerName = n[d.ownerUid]?.takeIf { it.isNotBlank() } ?: d.ownerName, partnerName = n[d.partnerUid]?.takeIf { it.isNotBlank() } ?: d.partnerName)
            })
            // Seal my name and read theirs (names live only in the sealed cards).
            for ((id, d) in merged) launch {
                runCatching { sealPartnerNames(id, uid, d) }
                val got = partnerCardNames(id)
                if (got.isNotEmpty() && got != names[id]) { names[id] = got; emitMerged() }
            }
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
            .set(mapOf("box" to com.holysteps.app.data.PairCrypto.seal(key, o, tipContext(linkId, dateKey)), "generatedAt" to tip.generatedAt,
                "exp" to sealedGroups.exp(30.0))).await()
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
    // Sealed: the circle's name in meta; posts as items (90 days). A named post carries the author's uid and name
    // inside the box; an anonymous one only the per-circle pseudonym. Either way the author deletes it with the token
    // kept on their phone, never with an owner record.

    suspend fun createCycleCircle(uid: String, displayName: String, name: String): Pair<String, String> {
        val c = sealedGroups.create(uid, "cycle", "CIRCLE", json("name" to name, "createdAt" to System.currentTimeMillis()), json("name" to displayName), gate = 1)
        return c.gid to c.invite
    }

    suspend fun joinCycleCircleByCode(uid: String, displayName: String, code: String): String? {
        val inv = SealedGroups.parseInvite(code, "CIRCLE") ?: return null
        return sealedGroups.join(uid, inv, json("name" to displayName), "cycle")
    }

    fun observeMyCycleCircles(uid: String): Flow<List<FaithLeagueSummary>> =
        summaries(uid, "cycle") { "circle" }.movingLegacy { moveMyLegacyCircles(uid) }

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

    private suspend fun moveMyLegacyCircles(uid: String) = moveLegacy("cycleCircles", uid) { d ->
        val old = d.toObjectSafe(CycleCircleDoc::class.java) ?: return@moveLegacy
        val myName = old.memberNames.getOrNull(old.memberUids.indexOf(uid)).orEmpty().ifBlank { myName() }
        val gid = sealedGroups.moveLegacy("cycleCircles", d.id, uid, "cycle", "CIRCLE", 1, old.moderatorUid) {
            json("name" to old.name, "createdAt" to old.createdAt) to json("name" to myName)
        } ?: return@moveLegacy
        if (sealedGroups.read(gid)?.meta == null) return@moveLegacy
        if (sealedGroups.readMembers(gid)[uid]?.data == null) runCatching { sealedGroups.writeCard(gid, uid, json("name" to myName)) }
        val mineAnon = runCatching { d.reference.collection("postOwners").whereEqualTo("uid", uid).get().await().documents.map { it.id }.toSet() }.getOrDefault(emptySet())
        val named = runCatching { d.reference.collection("posts").whereEqualTo("authorUid", uid).get().await().documents }.getOrDefault(emptyList())
        val anon = mineAnon.mapNotNull { id -> runCatching { d.reference.collection("posts").document(id).get().await() }.getOrNull()?.takeIf { it.exists() } }
        val posts = named + anon
        for (p in posts) {
            val post = p.toObjectSafe(CycleCirclePostDoc::class.java) ?: continue
            // Each author moves their own posts (keeping the token that lets them delete it); others' wait for them.
            val mine = post.authorUid == uid || p.id in mineAnon
            if (post.hidden || !mine) continue
            val box = if (post.pseudonym.isNotBlank()) json("pseudonym" to post.pseudonym, "text" to post.text, "createdAt" to post.createdAt, "flagged" to post.flagged)
                else json("authorUid" to post.authorUid, "authorName" to post.authorName, "text" to post.text, "createdAt" to post.createdAt, "flagged" to post.flagged)
            sealedGroups.copyLegacyItem(gid, "post", p.id, box, post.createdAt, 90.0, mine)
            // My own plaintext goes once it is sealed in the new circle (the purge removes the rest later).
            if (mine && com.holysteps.app.data.SealedKeys.flag(app, "copied:$gid/${p.id}")) {
                runCatching { p.reference.delete().await() }
                if (p.id in mineAnon) runCatching { d.reference.collection("postOwners").document(p.id).delete().await() }
            }
        }
    }

    // ── Habit Circles ─────────────────────────────────────────────────────────
    // Sealed: the habit, name, emoji and the rest of HabitCircleDoc in meta; each member's card (name, figure);
    // today's percent in state (14 days); check-ins (circle length + 30 days) and cheers (7 days) as items with ids
    // that are opaque tags, so a second check-in the same day is still caught.

    sealed class HabitJoinResult {
        data class Joined(val circleId: String) : HabitJoinResult()
        object NotFound : HabitJoinResult()
        object Full : HabitJoinResult()
        object Failed : HabitJoinResult()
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
            val gid = sealedGroups.join(uid, inv, com.holysteps.app.data.DocJson.toJson(HabitMemberDoc(displayName, System.currentTimeMillis(), figure)).put("name", displayName), "habit")
            if (gid == null) HabitJoinResult.NotFound else HabitJoinResult.Joined(gid)
        } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
            Log.w(TAG, "joinHabitCircleByCode", e)
            if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) HabitJoinResult.Full else HabitJoinResult.Failed
        }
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
        }.movingLegacy { moveMyLegacyHabits(uid) }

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
        val ref = db.collection("sg").document(circleId).collection("items").document(id)
        val exists = try { ref.get().await().exists() } catch (_: Exception) { false }
        if (exists) return false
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
        val ref = db.collection("sg").document(circleId).collection("items").document(id)
        if (runCatching { ref.get().await().exists() }.getOrDefault(false)) return
        sealedGroups.addItem(circleId, "cheer", com.holysteps.app.data.DocJson.toJson(cheer), 7.0, authorToken = false, id = id)
    }

    private suspend fun moveMyLegacyHabits(uid: String) = moveLegacy("habitCircles", uid) { d ->
        val old = d.toObjectSafe(HabitCircleDoc::class.java) ?: return@moveLegacy
        val me = runCatching { d.reference.collection("members").document(uid).get().await().toObjectSafe(HabitMemberDoc::class.java) }.getOrNull()
            ?: HabitMemberDoc(myName(), System.currentTimeMillis(), 0)
        val card = com.holysteps.app.data.DocJson.toJson(me).put("name", me.displayName)
        val gid = sealedGroups.moveLegacy("habitCircles", d.id, uid, "habit", "HABIT", 0, old.ownerUid) {
            com.holysteps.app.data.DocJson.toJson(old, skip = habitSkip) to card
        } ?: return@moveLegacy
        if (sealedGroups.read(gid)?.meta == null) return@moveLegacy
        if (sealedGroups.readMembers(gid)[uid]?.data == null) runCatching { sealedGroups.writeCard(gid, uid, card) }
        val ttl = checkinTtl(gid)
        val since = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(System.currentTimeMillis() - ((ttl - 30) * 86_400_000L).toLong()))
        // My own check-ins (with their notes) move into the sealed circle, then the plaintext goes.
        val mine = runCatching { d.reference.collection("checkins").whereEqualTo("uid", uid).get().await().documents }.getOrDefault(emptyList())
        for (c in mine) {
            val ci = c.toObjectSafe(HabitCheckinDoc::class.java) ?: continue
            if (ci.date >= since) {
                val id = checkinItemId(gid, ci.date, uid) ?: continue
                val ref = db.collection("sg").document(gid).collection("items").document(id)
                if (!runCatching { ref.get().await().exists() }.getOrDefault(false))
                    sealedGroups.addItem(gid, "checkin", com.holysteps.app.data.DocJson.toJson(ci), ttl, authorToken = true, id = id)
            }
            runCatching { c.reference.delete().await() }
        }
        runCatching { d.reference.collection("progress").document(uid).get().await().toObjectSafe(com.holysteps.app.data.HabitProgressDoc::class.java) }.getOrNull()?.let {
            setHabitProgress(gid, uid, it); runCatching { d.reference.collection("progress").document(uid).delete().await() }
        }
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
            createInviteCode(code, "accountabilityPair", ref.id)
        } catch (e: Exception) {
            runCatching { ref.delete().await() }   // a pair nobody can join is no use; don't leave it behind
            throw e
        }
        return ref.id to code
    }

    suspend fun joinPartnerPairByCode(uid: String, code: String): PartnerJoinResult {
        val invite = resolveInviteCode(code) ?: return PartnerJoinResult.NotFound
        if (invite.type != "accountabilityPair") return PartnerJoinResult.NotFound
        // v2 invites name no creator: "your own code" is a pair this person already reads and is alone in.
        if (invite.createdBy == uid) return PartnerJoinResult.Own
        val ref = pairs().document(invite.targetId)
        val members = try {
            ref.get().await().toObjectSafe(com.holysteps.app.data.PairDoc::class.java)?.memberUids
        } catch (_: Exception) { null }       // not a member yet: the rules don't let non-members read it
        if (members != null && members == listOf(uid)) return PartnerJoinResult.Own
        if (members?.contains(uid) == true) return PartnerJoinResult.Joined(invite.targetId)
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
            ref.set(mapOf("fromUid" to msg.fromUid, "box" to box, "createdAt" to msg.createdAt, "exp" to sealedGroups.exp(30.0))).await()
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

    // Subpoena-free (1.4.392, CONTRACT.md 2.4-2.5): the wall stores no author uid and no who-prays-for-what. Which posts
    // and comments are mine, and which I pray for, is known only to this phone (SealedKeys, in the encrypted backup);
    // the post carries only the hash of a random token this phone keeps, which is the proof for edits and deletes.

    private val wallLocal = kotlinx.coroutines.flow.MutableStateFlow(0)
    private fun wallChanged() { wallLocal.value = wallLocal.value + 1 }
    private fun postPath(id: String) = "testimonies/$id"
    private fun commentPath(postId: String, id: String) = "testimonies/$postId/comments/$id"

    fun observeMyTestimonyIds(uid: String): Flow<Set<String>> = wallLocal.map {
        com.holysteps.app.data.SealedKeys.tokenPaths(app, "testimonies/").map { it.removePrefix("testimonies/") }.filter { '/' !in it }.toSet()
    }.onStart { kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runCatching { adoptMyWallPosts(uid) } } }

    fun observeMyPraying(uid: String): Flow<Set<String>> = wallLocal.map { com.holysteps.app.data.SealedKeys.praying(app) }

    fun observeMyCommentIds(uid: String, postId: String): Flow<Set<String>> = wallLocal.map {
        com.holysteps.app.data.SealedKeys.tokenPaths(app, "testimonies/$postId/comments/").map { it.substringAfterLast('/') }.toSet()
    }

    /**
     * Moves this account's old wall trail to the phone (CONTRACT.md 2.5 "Adopting"): each post and comment it wrote gets
     * a token kept here and the post its hash, and the owner record that named the account is deleted in the same batch.
     * The old "praying for" list comes to the phone and is deleted from the server.
     */
    private suspend fun adoptMyWallPosts(uid: String) {
        if (uid.isBlank() || !movedThisRun.add("wall|$uid")) return
        val exp = sealedGroups.exp(90.0)
        for (o in runCatching { db.collection("testimonyOwners").whereEqualTo("uid", uid).limit(500).get().await().documents }.getOrDefault(emptyList())) {
            val path = postPath(o.id)
            val t = com.holysteps.app.data.SealedKeys.token(app, path) ?: com.holysteps.app.data.SealedKeys.newAuthorToken(app, path)
            val ok = runCatching {
                db.batch().update(db.collection("testimonies").document(o.id), mapOf("v" to 2, "ah" to com.holysteps.app.data.SealedCrypto.authorHash(t), "exp" to exp,
                    "authorKey" to FieldValue.delete(), "authorUid" to FieldValue.delete())).delete(o.reference).commit().await()
            }.isSuccess
            // The post itself is gone: only its owner record is left to delete.
            if (!ok) runCatching { o.reference.delete().await(); com.holysteps.app.data.SealedKeys.forgetToken(app, path) }
        }
        for (o in runCatching { db.collection("commentOwners").whereEqualTo("uid", uid).limit(500).get().await().documents }.getOrDefault(emptyList())) {
            val postId = o.getString("postId") ?: continue
            val path = commentPath(postId, o.id)
            val t = com.holysteps.app.data.SealedKeys.token(app, path) ?: com.holysteps.app.data.SealedKeys.newAuthorToken(app, path)
            val ok = runCatching {
                db.batch().update(db.collection("testimonies").document(postId).collection("comments").document(o.id), mapOf("v" to 2,
                    "ah" to com.holysteps.app.data.SealedCrypto.authorHash(t), "exp" to sealedGroups.exp(90.0), "authorKey" to FieldValue.delete(), "authorUid" to FieldValue.delete()))
                    .delete(o.reference).commit().await()
            }.isSuccess
            if (!ok) runCatching { o.reference.delete().await(); com.holysteps.app.data.SealedKeys.forgetToken(app, path) }
        }
        val praying = runCatching { db.collection("testimonyPraying").document(uid).collection("posts").limit(500).get().await().documents }.getOrDefault(emptyList())
        if (praying.isNotEmpty()) {
            com.holysteps.app.data.SealedKeys.setPraying(app, com.holysteps.app.data.SealedKeys.praying(app) + praying.map { it.id })
            for (p in praying) runCatching { p.reference.delete().await() }
        }
        wallChanged()
    }

    /** How long this Firebase account has existed; reports from accounts under three days old don't count
     *  toward hiding a post (firestore.rules accountOlderThanDays). */
    fun accountAgeMs(): Long {
        val created = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.metadata?.creationTimestamp ?: return 0L
        return (System.currentTimeMillis() - created).coerceAtLeast(0L)
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun createTestimony(uid: String, post: TestimonyPostDoc) {
        val postRef = db.collection("testimonies").document()
        val t = com.holysteps.app.data.SealedKeys.newAuthorToken(app, postPath(postRef.id))
        postRef.set(wallPostFields(post, com.holysteps.app.data.SealedCrypto.authorHash(t), sealedGroups.exp(90.0))).await()
        wallChanged()
    }

    suspend fun deleteTestimony(postId: String) {
        val postRef = db.collection("testimonies").document(postId)
        val t = com.holysteps.app.data.SealedKeys.token(app, postPath(postId))
        if (t != null) {
            db.batch().set(db.collection("wallAuth").document(postId).collection("p").document("d"), mapOf("t" to t)).delete(postRef).commit().await()
        } else {
            // An old post this account still owns by its owner record (not adopted yet).
            try { db.runBatch { batch -> batch.delete(postRef); batch.delete(db.collection("testimonyOwners").document(postId)) }.await() }
            catch (e: Exception) { postRef.delete().await() }
        }
        com.holysteps.app.data.SealedKeys.forgetToken(app, postPath(postId)); wallChanged()
    }

    suspend fun setTestimonyAnswered(postId: String, answered: Boolean, note: String) {
        val postRef = db.collection("testimonies").document(postId)
        val t = com.holysteps.app.data.SealedKeys.token(app, postPath(postId))
        if (t == null) { postRef.update(mapOf("answered" to answered, "answeredNote" to note)).await(); return }
        val ev = (postRef.get().await().getLong("ev") ?: 0L) + 1
        db.batch().update(postRef, mapOf("answered" to answered, "answeredNote" to note, "ev" to ev))
            .set(db.collection("wallAuth").document(postId).collection("p").document(ev.toString()), mapOf("t" to t)).commit().await()
    }

    /** "I'm praying": the count moves by one; who prays is kept only on this phone. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun togglePraying(postId: String, uid: String, currentlyPraying: Boolean) {
        val mine = com.holysteps.app.data.SealedKeys.praying(app)
        if (currentlyPraying && postId !in mine) return
        db.collection("testimonies").document(postId).update("prayingCount", FieldValue.increment(if (currentlyPraying) -1 else 1)).await()
        com.holysteps.app.data.SealedKeys.setPraying(app, if (currentlyPraying) mine - postId else mine + postId)
        wallChanged()
    }

    /** A Report button's report, for the HolySteps team's moderation queue (firestore.rules: create-only; only the
     *  server reads contentReports). [fields] come from ContentReports.fields. */
    suspend fun fileReport(fields: Map<String, Any>) {
        db.collection("contentReports").add(fields + ("createdAt" to FieldValue.serverTimestamp())).await()
    }

    /** No per-account report record any more: the report itself (contentReports) reaches the team, who hide posts. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun reportTestimony(postId: String, uid: String, counts: Boolean) = Unit

    fun observeTestimonyComments(postId: String, limit: Long = 200): Flow<List<Pair<String, TestimonyCommentDoc>>> = callbackFlow {
        val reg = db.collection("testimonies").document(postId).collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING).limit(limit)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "observeTestimonyComments", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents?.mapNotNull { d -> d.toObjectSafe(TestimonyCommentDoc::class.java)?.let { d.id to it } } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    /** The comment (v2: the token's hash, an expiry no later than the post's) and the post's counter in one batch. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun addTestimonyComment(uid: String, postId: String, comment: TestimonyCommentDoc) {
        val postRef = db.collection("testimonies").document(postId)
        val commentRef = postRef.collection("comments").document()
        val t = com.holysteps.app.data.SealedKeys.newAuthorToken(app, commentPath(postId, commentRef.id))
        val postExp = runCatching { postRef.get().await().getTimestamp("exp") }.getOrNull()
        val mine = sealedGroups.exp(90.0)
        val exp = if (postExp != null && postExp < mine) postExp else mine
        db.runBatch { batch ->
            batch.set(commentRef, mapOf("v" to 2, "ah" to com.holysteps.app.data.SealedCrypto.authorHash(t), "authorName" to (if (comment.anonymous) "" else comment.authorName),
                "anonymous" to comment.anonymous, "text" to comment.text, "createdAt" to comment.createdAt, "flagged" to comment.flagged, "exp" to exp))
            batch.update(postRef, mapOf("commentCount" to FieldValue.increment(1), "lastCommentId" to commentRef.id))
        }.await()
        wallChanged()
    }

    /** [mine]: the caller wrote it (proved with its token); otherwise the caller owns an old post. */
    suspend fun deleteTestimonyComment(postId: String, commentId: String, mine: Boolean) {
        val postRef = db.collection("testimonies").document(postId)
        val commentRef = postRef.collection("comments").document(commentId)
        val t = com.holysteps.app.data.SealedKeys.token(app, commentPath(postId, commentId))
        db.runBatch { batch ->
            batch.delete(commentRef)
            if (t != null) batch.set(db.collection("wallAuth").document(postId).collection("c").document(commentId), mapOf("t" to t))
            else if (mine) batch.delete(db.collection("commentOwners").document(commentId))
            batch.update(postRef, mapOf("commentCount" to FieldValue.increment(-1), "lastCommentId" to commentId))
        }.await()
        com.holysteps.app.data.SealedKeys.forgetToken(app, commentPath(postId, commentId)); wallChanged()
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
        return sealedGroups.join(uid, inv, json("name" to displayName, "displayName" to displayName, "joinedAt" to System.currentTimeMillis()), "reading")
    }

    private fun readingDoc(g: SealedGroups.Group): com.holysteps.app.data.ReadingGroupDoc? = g.meta?.let { m ->
        com.holysteps.app.data.DocJson.fromJson(m, com.holysteps.app.data.ReadingGroupDoc::class.java,
            mapOf("memberUids" to g.memberUids, "inviteCode" to shareable(g), "ownerUid" to g.ownerUid))
    }

    fun observeReadingGroup(groupId: String): Flow<com.holysteps.app.data.ReadingGroupDoc?> =
        sealedGroups.observe(groupId).map { g -> g?.let { readingDoc(it) } }.onStart { runCatching { openedGroup(groupId, currentUid()) } }

    fun observeMyReadingGroups(uid: String): Flow<List<Pair<String, com.holysteps.app.data.ReadingGroupDoc>>> =
        sealedGroups.observeMine(uid, "reading").map { list -> list.mapNotNull { g -> readingDoc(g)?.let { g.gid to it } } }
            .movingLegacy { moveMyLegacyReading(uid) }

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

    private suspend fun moveMyLegacyReading(uid: String) = moveLegacy("readingGroups", uid) { d ->
        val old = d.toObjectSafe(com.holysteps.app.data.ReadingGroupDoc::class.java) ?: return@moveLegacy
        val me = runCatching { d.reference.collection("members").document(uid).get().await().toObjectSafe(com.holysteps.app.data.ReadingMemberDoc::class.java) }.getOrNull()
        val myName = me?.displayName.orEmpty().ifBlank { myName() }
        val card = json("name" to myName, "displayName" to myName, "joinedAt" to (me?.joinedAt ?: System.currentTimeMillis()))
        val gid = sealedGroups.moveLegacy("readingGroups", d.id, uid, "reading", "READ", 1, old.ownerUid) {
            json("name" to old.name, "planId" to old.planId, "startDate" to old.startDate, "createdAt" to old.createdAt) to card
        } ?: return@moveLegacy
        if (sealedGroups.read(gid)?.meta == null) return@moveLegacy
        if (sealedGroups.readMembers(gid)[uid]?.data == null) runCatching { sealedGroups.writeCard(gid, uid, card) }
        if (me != null) saveReadingProgress(gid, uid, me)
        // My reflections are kept on this phone (LegacyArchive) and move into the sealed group, then their plaintext goes.
        val notes = runCatching { d.reference.collection("notes").whereEqualTo("uid", uid).get().await().documents }.getOrDefault(emptyList())
        for (n in notes) {
            val note = n.toObjectSafe(com.holysteps.app.data.ReadingNoteDoc::class.java) ?: continue
            com.holysteps.app.data.LegacyArchive.save(app, n.reference.path, "readingGroups/${d.id}", "note",
                "${old.name} · day ${note.day}", note.text, note.createdAt)
            val flag = "copied:$gid/${n.id}"
            if (!com.holysteps.app.data.SealedKeys.flag(app, flag)) {
                sealedGroups.addItem(gid, "note", com.holysteps.app.data.DocJson.toJson(note), 90.0)
                com.holysteps.app.data.SealedKeys.setFlag(app, flag)
            }
            runCatching { n.reference.delete().await() }
        }
    }

    // ── Church (a church space with the week's sermon) ──────────────────────────

    suspend fun createChurch(uid: String, displayName: String, name: String): Pair<String, String> {
        val ref = db.collection("churches").document()
        val code = com.holysteps.app.data.generateInviteCode("CHURCH")
        val now = System.currentTimeMillis()
        // The church itself (seats, plan, leaders, sermons) stays readable to its members as before; every name is in
        // the church's sealed side (below), so the member list here holds no names.
        ref.set(mapOf("name" to name, "ownerUid" to uid, "adminUids" to listOf(uid), "memberUids" to listOf(uid), "inviteCode" to code, "createdAt" to now)).await()
        ref.collection("members").document(uid).set(mapOf("displayName" to "", "joinedAt" to now)).await()
        createInviteCode(code, "church", ref.id)
        // Its sealed side (names, care, buddies), reached by members through sgMove/churches/{id}, as on iPhone.
        runCatching { churchSealed(ref.id, uid, displayName, name) }.onFailure { Log.w(TAG, "church sealed side", it) }
        return ref.id to code
    }

    /** Makes or joins the church's sealed group through its sgMove pointer; the key comes by keyring when joining. */
    private suspend fun churchSealed(churchId: String, uid: String, displayName: String, churchName: String): String? {
        val gid = sealedGroups.moveLegacy("churches", churchId, uid, "church", "CHURCH", 0, "") {
            json("name" to churchName, "churchId" to churchId) to json("name" to displayName)
        } ?: return null
        com.holysteps.app.data.SealedKeys.setStr(app, "church:$churchId", gid)
        if (sealedGroups.read(gid)?.meta != null && sealedGroups.readMembers(gid)[uid]?.data == null) runCatching { sealedGroups.writeCard(gid, uid, json("name" to displayName)) }
        return gid
    }

    /** The church's sealed group id on this phone (null until it has been made or joined here). */
    private fun churchGid(churchId: String): String? = com.holysteps.app.data.SealedKeys.str(app, "church:$churchId")

    suspend fun joinChurchByCode(uid: String, displayName: String, code: String): String? {
        val invite = resolveInviteCode(code) ?: return null
        if (invite.type != "church") return null
        val ref = db.collection("churches").document(invite.targetId)
        ref.update(mapOf("memberUids" to FieldValue.arrayUnion(uid), "joinCode" to cleanInviteCode(code))).await()
        ref.collection("members").document(uid)
            .set(mapOf("displayName" to "", "joinedAt" to System.currentTimeMillis()), com.google.firebase.firestore.SetOptions.merge()).await()
        runCatching { churchSealed(invite.targetId, uid, displayName, "") }.onFailure { Log.w(TAG, "church sealed join", it) }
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
                val list = snap?.documents?.mapNotNull { d -> d.toObjectSafe(com.holysteps.app.data.ChurchDoc::class.java)?.let { d.id to it } } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }.movingLegacy { moveMyLegacyChurches(uid) }

    fun observeChurchMembers(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.ChurchMemberDoc>>> {
        val members = collectionFlow(db.collection("churches").document(churchId).collection("members"), com.holysteps.app.data.ChurchMemberDoc::class.java)
        val gid = churchGid(churchId) ?: return members
        // Names come from the sealed cards; an older member doc may still carry one.
        return kotlinx.coroutines.flow.combine(members, sealedGroups.observeMembers(gid), sealedGroups.observeState(gid)) { list, cards, state ->
            val ms = statesOf(state, "member", gid).associateBy { it.optString("uid") }
            list.map { (u, m) ->
                val st = ms[u]
                u to m.copy(displayName = cardName(cards[u]).ifBlank { m.displayName },
                    sermonId = st?.optString("sermonId") ?: m.sermonId, sermonDays = st?.optInt("sermonDays", m.sermonDays) ?: m.sermonDays,
                    path = st?.optInt("path", m.path) ?: m.path)
            }
        }.onStart { runCatching { openedGroup(gid, currentUid()) } }
    }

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

    /** The sermon week a member is following and the days of it they did: sealed in the church's private side. */
    suspend fun setSermonWeek(churchId: String, uid: String, sermonId: String, days: Int) =
        setMemberState(churchId, uid) { it.put("sermonId", sermonId).put("sermonDays", days.coerceIn(0, 31)) }

    /** A new member's first steps (NewcomerPath bits), sealed as above. */
    suspend fun setNewcomerPath(churchId: String, uid: String, path: Int) = setMemberState(churchId, uid) { it.put("path", path.coerceIn(0, 7)) }

    private suspend fun setMemberState(churchId: String, uid: String, change: (org.json.JSONObject) -> Unit) {
        val gid = churchGid(churchId) ?: return
        val sid = sealedGroups.tag(gid, "member", uid) ?: return
        val cur = sealedGroups.readState(gid)[sid] ?: json("from" to uid, "uid" to uid)
        change(cur)
        sealedGroups.setState(gid, sid, cur, 400.0)
        // An older member row still carrying these goes plain-free.
        runCatching { church(churchId).collection("members").document(uid).update(mapOf("sermonId" to FieldValue.delete(), "sermonDays" to FieldValue.delete(), "path" to FieldValue.delete())).await() }
    }

    fun observeMyCare(churchId: String, uid: String): Flow<com.holysteps.app.data.ChurchCareDoc?> {
        val gid = churchGid(churchId) ?: return kotlinx.coroutines.flow.flowOf(null)
        return sealedGroups.observeState(gid).map { m -> careId(gid, uid)?.let { m[it] }?.let { com.holysteps.app.data.DocJson.fromJson(it, com.holysteps.app.data.ChurchCareDoc::class.java) } }
    }

    private fun careId(gid: String, uid: String) = sealedGroups.tag(gid, "care", uid)

    /** Everyone who opted in to being checked on (the screens show it to leaders only). */
    fun observeChurchCare(churchId: String): Flow<List<Pair<String, com.holysteps.app.data.ChurchCareDoc>>> {
        val gid = churchGid(churchId) ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return sealedGroups.observeState(gid).map { m -> statesOf(m, "care", gid).map { it.optString("uid") to com.holysteps.app.data.DocJson.fromJson(it, com.holysteps.app.data.ChurchCareDoc::class.java) } }
    }

    /** A member's own choice and the day they were last here, sealed in the church's private side. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun setMyCare(churchId: String, uid: String, optIn: Boolean, name: String, lastActive: String, exists: Boolean) {
        val gid = churchGid(churchId) ?: return
        val sid = careId(gid, uid) ?: return
        val cur = sealedGroups.readState(gid)[sid] ?: json()
        sealedGroups.setState(gid, sid, cur.put("from", uid).put("uid", uid).put("optIn", optIn).put("name", name.take(160)).put("lastActive", lastActive), 60.0)
    }

    suspend fun markCareChecked(churchId: String, memberUid: String, byUid: String, day: String) {
        val gid = churchGid(churchId) ?: return
        val sid = careId(gid, memberUid) ?: return
        val cur = sealedGroups.readState(gid)[sid] ?: return
        sealedGroups.setState(gid, sid, cur.put("checkedAt", day).put("checkedBy", byUid), 60.0)
    }

    /** The care buddy pairings this account can see: all of them for a leader, otherwise the ones they are in. */
    fun observeBuddies(churchId: String, uid: String, leader: Boolean): Flow<List<Pair<String, com.holysteps.app.data.CareBuddyDoc>>> {
        val gid = churchGid(churchId) ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return sealedGroups.observeState(gid).map { m ->
            m.filterValues { it.optString("t") == "buddy" }.map { (sid, o) -> sid to com.holysteps.app.data.DocJson.fromJson(o, com.holysteps.app.data.CareBuddyDoc::class.java) }
                .filter { leader || it.second.has(uid) }
        }
    }

    suspend fun createBuddies(churchId: String, doc: com.holysteps.app.data.CareBuddyDoc) {
        val gid = churchGid(churchId) ?: return
        val sid = sealedGroups.tag(gid, "buddy", java.util.UUID.randomUUID().toString()) ?: return
        sealedGroups.setState(gid, sid, com.holysteps.app.data.DocJson.toJson(doc.copy(aName = doc.aName.take(160), bName = doc.bName.take(160), callWeeks = 0L, lastCall = "")).put("t", "buddy"), 400.0)
    }

    suspend fun markBuddyCall(churchId: String, pairId: String, callWeeks: Long, day: String) {
        val gid = churchGid(churchId) ?: return
        val cur = sealedGroups.readState(gid)[pairId] ?: return
        sealedGroups.setState(gid, pairId, cur.put("callWeeks", callWeeks).put("lastCall", day), 400.0)
    }

    suspend fun endBuddies(churchId: String, pairId: String) {
        val gid = churchGid(churchId) ?: return
        sealedGroups.deleteState(gid, pairId)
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
        churchGid(churchId)?.let { gid ->
            careId(gid, uid)?.let { runCatching { sealedGroups.deleteState(gid, it) } }
            runCatching { sealedGroups.leave(gid, uid) }
            com.holysteps.app.data.SealedKeys.setStr(app, "church:$churchId", null)
        }
        ref.update("memberUids", FieldValue.arrayRemove(uid)).await()
    }

    /** Only the person who started it can close a church space (its sealed side goes with it). */
    suspend fun deleteChurch(churchId: String) {
        churchGid(churchId)?.let { gid -> runCatching { db.collection("sg").document(gid).delete().await() } }
        db.collection("churches").document(churchId).delete().await()
    }

    /** The owner takes a member out of the church: a new church code, and the sealed side's key rotates with it. */
    private suspend fun removeChurchMember(churchId: String, ownerUid: String, memberUid: String): String {
        val ref = db.collection("churches").document(churchId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            @Suppress("UNCHECKED_CAST") val uids = (snap.get("memberUids") as? List<String>).orEmpty()
            if (memberUid !in uids || memberUid == ownerUid) return@runTransaction null
            tx.update(ref, mapOf("memberUids" to uids.filter { it != memberUid }))
            null
        }.await()
        runCatching { ref.collection("members").document(memberUid).delete().await() }
        val code = com.holysteps.app.data.generateInviteCode("CHURCH")
        // One batch: firestore.rules publish a v2 code only when the church names it as its inviteCode.
        db.batch().update(ref, "inviteCode", code)
            .set(db.collection("inviteCodes").document(code), inviteV2Fields("church", churchId))
            .commit().await()
        val gid = churchGid(churchId) ?: return code
        runCatching { sealedGroups.remove(gid, memberUid, ownerUid) }
        return code
    }

    /**
     * A church made before 1.4.392 gets its sealed side from the first member who opens it with this version; the others
     * join it with the church's code (sgMove pointer) and get the key wrapped to their phone. Then this member's care
     * record (and, for a leader, the buddy pairings) move in, and their plaintext goes.
     */
    private suspend fun moveMyLegacyChurches(uid: String) = moveLegacy("churches", uid) { d ->
        val church = d.toObjectSafe(com.holysteps.app.data.ChurchDoc::class.java) ?: return@moveLegacy
        // My own sermon comments are kept on this phone first, whatever happens next (the server purge deletes the old
        // copies after the forced-update date). Other members' comments are theirs and are not copied.
        val myComments = runCatching { archiveMySermonComments(d, uid) }.getOrDefault(emptyList())
        val myName = runCatching { d.reference.collection("members").document(uid).get().await().getString("displayName") }.getOrNull().orEmpty().ifBlank { myName() }
        val gid = churchSealed(d.id, uid, myName, church.name)
        val g = gid ?: return@moveLegacy
        if (sealedGroups.read(g)?.meta == null) return@moveLegacy
        if (sealedGroups.readMembers(g)[uid]?.data == null) runCatching { sealedGroups.writeCard(g, uid, json("name" to myName)) }
        runCatching { d.reference.collection("care").document(uid).get().await() }.getOrNull()?.takeIf { it.exists() }?.let { c ->
            val care = c.toObjectSafe(com.holysteps.app.data.ChurchCareDoc::class.java) ?: return@let
            careId(g, uid)?.let { sid -> sealedGroups.setState(g, sid, com.holysteps.app.data.DocJson.toJson(care).put("from", uid).put("uid", uid), 60.0) }
            runCatching { c.reference.delete().await() }
        }
        // Then they move into the church's sealed group (channel "sermon:{id}", as on iPhone), and their plaintext and my
        // sermon reactions go.
        for ((ref, sermonId, c) in myComments) {
            sealedGroups.copyLegacyItem(g, "sermon:$sermonId", ref.id, json("from" to uid, "name" to c.name.ifBlank { myName }, "text" to c.text),
                c.at, 90.0, mine = true)
            if (com.holysteps.app.data.SealedKeys.flag(app, "copied:$g/${ref.id}")) runCatching { ref.delete().await() }
        }
        runCatching {
            for (s in d.reference.collection("sermons").get().await().documents)
                runCatching { s.reference.collection("reactions").document(uid).delete().await() }
        }
        if (uid in church.adminUids || uid == church.ownerUid) {
            val buddies = runCatching { d.reference.collection("buddies").get().await().documents }.getOrDefault(emptyList())
            for (b in buddies) {
                val doc = b.toObjectSafe(com.holysteps.app.data.CareBuddyDoc::class.java) ?: continue
                val sid = sealedGroups.tag(g, "buddy", b.id) ?: continue
                sealedGroups.setState(g, sid, com.holysteps.app.data.DocJson.toJson(doc).put("t", "buddy"), 400.0)
                runCatching { b.reference.delete().await() }
            }
        }
    }

    /** Copies this member's own old sermon comments onto the phone; returns them (ref, sermon id, comment) for the move. */
    private suspend fun archiveMySermonComments(d: DocumentSnapshot, uid: String): List<Triple<com.google.firebase.firestore.DocumentReference, String, com.holysteps.app.data.SermonCommentDoc>> {
        val out = mutableListOf<Triple<com.google.firebase.firestore.DocumentReference, String, com.holysteps.app.data.SermonCommentDoc>>()
        for (s in d.reference.collection("sermons").get().await().documents) {
            val title = s.getString("title").orEmpty().ifBlank { "Sermon" }
            val mine = runCatching { s.reference.collection("comments").whereEqualTo("uid", uid).get().await().documents }.getOrDefault(emptyList())
            for (c in mine) {
                val doc = c.toObjectSafe(com.holysteps.app.data.SermonCommentDoc::class.java) ?: continue
                com.holysteps.app.data.LegacyArchive.save(app, c.reference.path, "churches/${d.id}", "sermonComment", title, doc.text, doc.at)
                out += Triple(c.reference, s.id, doc)
            }
        }
        return out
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
    /** Subpoena-free (1.4.392): the account doc holds no name and no "last active" time (CONTRACT.md 2.9). */
    @Suppress("UNUSED_PARAMETER")
    fun privateProfile(displayName: String, duelRating: Int, lastActiveAt: Long, appVersion: String, adultConfirmed: Boolean = false): Map<String, Any> = mapOf(
        "duelRating" to duelRating,
        "appVersion" to appVersion,
        "adultConfirmed" to adultConfirmed
    )

    /** What earlier versions wrote and new ones remove from the account doc. */
    val OLD_PERSONAL = listOf("displayName", "lastActiveAt")
}
