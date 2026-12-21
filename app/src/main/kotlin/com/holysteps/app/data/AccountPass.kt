package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

/**
 * Plans granted to this phone's HolySteps account (owner decision, Dec 17: server accounts are back). The admin console
 * grants access to an account, and a license code redeems onto the account; the server answers
 * `POST /holysteps/api/v2/sub/account` (Bearer Firebase ID token, empty JSON body) with
 * {pass, passes, exp, plans, until}: the same kind of content pass `v2/sub/google` gives, the plans, and when the grant
 * ends. No grant: 200 {plans: []}. 401 {code: "auth"}: the sign-in wasn't accepted. 403 {code: "banned"}.
 *
 * Kept apart from purchases on purpose ([LocalAccount.Snapshot.account] and its own content-pass slot):
 *  - an empty answer or a ban lets only the account plans lapse (the plans lock, every piece of data stays);
 *  - nothing here ever removes a Google Play purchase or a Family/Couple member pass;
 *  - offline, a server error or a refused sign-in keep the current account plans until their saved expiry.
 *
 * Asked at app start, right after a code is redeemed, and on the same schedule Play purchases are re-checked
 * (RelayWorker, coming back online). Never in a Kids Profile.
 */
object AccountPass {
    const val PATH = "/holysteps/api/v2/sub/account"
    /** The server sends until=0 for a lifetime grant. Keep it above any clock value in the local plan map. */
    private const val NO_END = Long.MAX_VALUE
    private const val FILE = "hs_account_pass"

    /** What the server's answer means. */
    sealed interface Outcome {
        /** The account holds a grant: these plans until [until]; [pass]/[passExp] is the content pass for them. */
        data class Granted(val plans: Set<Plan>, val until: Long, val pass: String?, val passExp: Long, val passes: List<String>, val ends: Map<String, Long> = emptyMap(), val trialUsedAt: Long = 0L) : Outcome
        /** 200 with no plans: the account holds no grant (or it ended). */
        data object None : Outcome
        /** 403 banned. */
        data object Banned : Outcome
        /** 401: the ID token wasn't accepted (try once more with a fresh one). */
        data object SignedOut : Outcome
        /** Offline, a timeout, a 5xx, or anything unreadable. */
        data object Unreachable : Outcome
    }

    /** Pure: the request body. Nothing in it: the account comes from the Bearer token alone. Tested. */
    fun body(): String = "{}"

    /** Pure: plan keys from the server ("complete" or "all" means all four). Unknown keys are ignored. Tested. */
    fun plansFrom(a: JSONArray?): Set<Plan> {
        if (a == null) return emptySet()
        val out = LinkedHashSet<Plan>()
        for (i in 0 until a.length()) {
            val k = a.optString(i).trim().lowercase(java.util.Locale.ROOT)
            if (k == "complete" || k == "all") out += Plan.entries else Plan.fromKey(k)?.let { out += it }
        }
        return out
    }

    /** Pure: maps one HTTP answer to an [Outcome]. [code] null = the request never got an answer. Tested. */
    fun parse(code: Int?, text: String): Outcome {
        if (code == null) return Outcome.Unreachable
        val j = runCatching { JSONObject(text) }.getOrNull()
        return when {
            code == 401 -> Outcome.SignedOut
            code == 403 && j?.optString("code") == "banned" -> Outcome.Banned
            code == 403 -> Outcome.SignedOut
            code in 200..299 && j != null -> {
                val plans = plansFrom(j.optJSONArray("plans"))
                val rawUntil = j.optLong("until", -1L)
                val list = j.optJSONArray("plans") ?: return Outcome.Unreachable
                if (j.has("entitled") && j.opt("entitled") !is Boolean) return Outcome.Unreachable
                if (!j.optBoolean("entitled", true) && list.length() != 0) return Outcome.Unreachable
                if (plans.isEmpty() && (list.length() > 0 || j.optBoolean("entitled", false))) return Outcome.Unreachable
                if (plans.isNotEmpty() && (rawUntil < 0 || j.optString("pass").isBlank() || j.optLong("exp") <= 0)) return Outcome.Unreachable
                if (plans.isEmpty()) Outcome.None
                else {
                    // until=0 is the API's explicit "no end date", not an empty entitlement.
                    val until = if (rawUntil <= 0L) NO_END else rawUntil
                    val passes = j.optJSONArray("passes")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).ifBlank { null } } }.orEmpty()
                    val ends = j.optJSONObject("ends")?.let { map ->
                        plans.associate { it.key to map.optLong(it.key, 0L) }
                    }.orEmpty()
                    Outcome.Granted(plans, until, j.optString("pass").ifBlank { null }, j.optLong("exp"), passes, ends, j.optLong("trialUsedAt").coerceAtLeast(0L))
                }
            }
            else -> Outcome.Unreachable
        }
    }

    /**
     * Pure: the account plans after an answer. [current]: plan key → end now stored; [checkedAt]: when the server last
     * confirmed them (0 = never). Returns the new map (null = leave it as it is). Tested.
     */
    fun nextEnds(current: Map<String, Long>, checkedAt: Long, outcome: Outcome, now: Long): Map<String, Long>? = when (outcome) {
        is Outcome.Granted -> outcome.plans.associate {
            val end = outcome.ends[it.key]
            it.key to (end?.takeIf { value -> value > 0L } ?: if (end != null) current[it.key] ?: outcome.until else outcome.until)
        }
        Outcome.None, Outcome.Banned -> emptyMap()
        Outcome.SignedOut, Outcome.Unreachable -> null
    }

    /** Pure: whether [plan]'s running end comes from the account grant (shown as "Gift", never as paid). Tested. */
    fun isGift(s: LocalAccount.Snapshot, plan: Plan): Boolean {
        val a = s.account[plan.key] ?: 0L
        return a > 0L && a >= maxOf(s.play[plan.key] ?: 0L, s.passes[plan.key] ?: 0L, s.local[plan.key] ?: 0L)
    }

    // ── Sending ─────────────────────────────────────────────────────────────

    /** The call itself (tests swap it). Throws on a network failure. */
    fun interface Transport { fun post(url: String, body: String, idToken: String): Pair<Int, String> }
    @Volatile var transport: Transport = Transport { url, b, t -> WebCheckout.postWithToken(url, b, t) }

    /** Asks the server with [token] (one call). */
    fun ask(token: String): Outcome = try {
        val (code, text) = transport.post("${WebStore.SITE}$PATH", body(), token)
        parse(code, text)
    } catch (e: CancellationException) { throw e } catch (_: Exception) { Outcome.Unreachable }

    private fun p(ctx: Context) = SealedPrefs.of(ctx, FILE)
    fun checkedAt(ctx: Context): Long = p(ctx).getLong("checkedAt", 0L)

    /** The account's content pass while it is good for ten more minutes (ContentPass falls back to it). */
    fun cachedPass(ctx: Context): String? {
        val pr = p(ctx)
        return pr.getString("pass", null)?.takeIf { pr.getLong("exp", 0L) - System.currentTimeMillis() > 600_000L }
    }

    /** Whether any account plan is running now. */
    fun active(ctx: Context, now: Long = PlanClock.now()): Boolean = LocalAccount.read(ctx).account.values.any { it > now }

    /**
     * Asks the server what this account holds and stores it beside (never over) the purchases. Returns the outcome.
     * Nothing happens in a Kids Profile, or before the account exists.
     */
    private val lock = Mutex()
    private var revision = ""
    private var owner: String? = null
    suspend fun refresh(ctx: Context, watch: Boolean = false): Outcome = lock.withLock { withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        if (KidsMode.active) return@withContext Outcome.Unreachable
        val user = FirebaseGate.ensureSignedIn(app)
        if (user != null && owner != user.uid) {
            if (p(app).getString("owner", null) != user.uid) forget(app)
            owner = user.uid
            revision = ""
        }
        val since = if (watch && PlanClock.now() - checkedAt(app) in 0L..599999L) revision else ""
        var nextRevision = ""
        var outcome: Outcome = Outcome.Unreachable
        if (user != null) for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            if (token == null) { outcome = Outcome.Unreachable; break }
            outcome = try {
                val (status, text) = transport.post("${WebStore.SITE}$PATH", JSONObject().put("watch", since).toString(), token)
                if (status == 204) return@withContext Outcome.Unreachable // unchanged, leave cached access alone
                if (status == 200) nextRevision = JSONObject(text).optString("revision")
                parse(status, text)
            } catch (e: CancellationException) { throw e } catch (_: Exception) { Outcome.Unreachable }
            if (outcome != Outcome.SignedOut) break
        }
        if (KidsMode.active || user?.uid != FirebaseGate.currentUser(app)?.uid) return@withContext Outcome.Unreachable
        if (outcome is Outcome.Granted || outcome == Outcome.None) {
            revision = nextRevision
            p(app).edit().putString("owner", user?.uid).commit()
        }
        apply(app, outcome)
        outcome
    } }

    /** Stores an outcome: the account plans, and the account's own content pass. */
    fun apply(ctx: Context, outcome: Outcome) {
        val now = PlanClock.now()
        val current = LocalAccount.read(ctx).account
        val next = nextEnds(current, checkedAt(ctx), outcome, now)
        val pr = p(ctx).edit()
        when (outcome) {
            is Outcome.Granted -> {
                pr.putLong("checkedAt", now)
                if (outcome.pass != null) pr.putString("pass", outcome.pass).putLong("exp", outcome.passExp)
            }
            Outcome.None, Outcome.Banned -> pr.putLong("checkedAt", now).remove("pass").remove("exp")
            else -> if (next != null) pr.remove("pass").remove("exp")
        }
        pr.commit()
        val trialStart = (outcome as? Outcome.Granted)?.trialUsedAt ?: 0L
        if (next != null && (next != current || trialStart > 0L)) LocalAccount.update(ctx) {
            it.copy(account = next, trialUsedAt = trialStart.takeIf { start -> start > 0L } ?: it.trialUsedAt)
        }
        // The content key goes only when no plan of any kind runs any more (a purchase keeps it).
        if (next != null && LocalAccount.read(ctx).let { s -> Plan.entries.none { s.end(it) > now } }) runCatching { ContentKeys.clear(ctx) }
    }

    /** "Delete my account" / Teen Mode switch: the account grant stays with the account it belongs to. */
    fun forget(ctx: Context) {
        p(ctx).edit().clear().commit()
        LocalAccount.update(ctx) { it.copy(account = emptyMap()) }
    }
}

/**
 * Where "Have a license key or QR code?" / "Redeem a code" shows: Profile, the plans screen, both paywalls and the
 * "Gift code" choice when scanning an invite. Shown in Teen Mode (a code redeems onto the teen's own account); hidden in
 * a Kids Profile. Pure, tested.
 */
object RedeemEntry {
    fun shown(kids: Boolean, viaPlay: Boolean = WebPayments.viaPlay): Boolean = !kids && !viaPlay
}
