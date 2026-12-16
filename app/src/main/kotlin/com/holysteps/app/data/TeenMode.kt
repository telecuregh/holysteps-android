package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Teen Mode on this phone (TEEN-CONTRACT §1–2). Keeps only the age band (`"13-17"` / `"18+"`) and the day the gate was
 * passed; never a birth date. Phase 1 teens have **no registered account**: they stay on the anonymous sign-in, with no
 * email, username, profile or discoverability, and are never asked to make an account.
 *
 * The band goes to the server once (POST /holysteps/api/teen/age-band, idempotent, retried on each launch until it
 * gets a 200). The server enforces Teen Mode on its side (403 `teen_restricted`), the app hides everything in
 * [TeenProfile].
 */
object TeenMode {
    private const val PREFS = "teen_mode"
    private const val K_BAND = "ageBand"
    private const val K_DAY = "ageGateDay"
    private const val K_SENT = "bandSent"
    private const val K_UNDER13 = "under13At"
    private const val K_SRC = "bandSrc"
    private const val K_GUIDES = "healthGuidesSignedOff"

    /**
     * THE switch for the teen health guides ([TeenContent.HEALTH_GUIDE_PACKS]): true once the console records the
     * clinician sign-off ([refreshHealthReview] reads it from the server), so they come back with no new build. False
     * until then, and with nothing read yet (first launch, offline): they stay hidden.
     */
    @Volatile var healthGuidesSignedOff: Boolean = false
        private set

    private val _band = MutableStateFlow<AgeBand?>(null)
    /** The band on this phone; null until the gate is passed (an existing user is asked once). */
    val band: StateFlow<AgeBand?> = _band.asStateFlow()

    @Volatile private var loaded = false

    /** True in Teen Mode. Safe from any thread (notifications, services) once [init] has run. */
    val isTeen: Boolean get() = _band.value == AgeBand.TEEN

    /** From the store's signal this run, kept in memory only (never stored): Play says this person is a minor. */
    @Volatile var signalSaysMinor: Boolean = false
    /** Play says a parent declined the latest significant change (Teen Mode): the app stays locked for this teen. */
    @Volatile var parentDeclined: Boolean = false
    /** The server said the band needs an anonymous sign-in (this phone was signed in to an account). */
    private val _needsSignOut = MutableStateFlow(false)
    val needsSignOut: StateFlow<Boolean> = _needsSignOut.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

    fun init(ctx: Context) {
        if (loaded) return
        _band.value = AgeBand.fromPhone(prefs(ctx).getString(K_BAND, null))
        healthGuidesSignedOff = prefs(ctx).getBoolean(K_GUIDES, false)
        loaded = true
    }

    fun gateDay(ctx: Context): String? = prefs(ctx).getString(K_DAY, null)

    /** Under-13 answer: nothing is kept but the time, so the gate stays closed for 24 hours on this phone. */
    fun blockUnder13(ctx: Context) {
        prefs(ctx).edit().putLong(K_UNDER13, System.currentTimeMillis()).remove(K_BAND).apply()
        _band.value = null
    }

    fun under13Blocked(ctx: Context): Boolean = AgeGate.stillBlocked(prefs(ctx).getLong(K_UNDER13, 0L), System.currentTimeMillis())

    /** Keeps [b] (from the gate or the store's signal [src] = "gate" | "store"), if the band may change that way. */
    fun setBand(ctx: Context, b: AgeBand, src: String): Boolean {
        val current = _band.value
        if (!AgeGate.mayChange(current, b, signalSaysMinor)) return false
        val p = prefs(ctx).edit().putString(K_BAND, b.phone).putString(K_SRC, src).putString(K_DAY, todayString()).remove(K_UNDER13)
        if (current != b) p.putBoolean(K_SENT, false)
        p.apply()
        _band.value = b
        return true
    }

    /** Test and support hook: forget the band so the gate shows again. */
    fun reset(ctx: Context) {
        prefs(ctx).edit().clear().apply()
        _band.value = null
    }

    // ── Server (TEEN-CONTRACT §2) ────────────────────────────────────────────

    private const val BASE = WebStore.SITE + "/holysteps/api"

    /**
     * Sends the band once (§2.1). Idempotent; until a 200 it is tried again on each launch. A teen band on a phone
     * signed in to an account gets 409 `teen_needs_anonymous`: [needsSignOut] turns on, and the app offers to sign out.
     */
    suspend fun syncBand(ctx: Context) = withContext(Dispatchers.IO) {
        // Local-only (contract 9a(4)): the age band stays only on this phone. Nothing is sent.
        val p = prefs(ctx)
        p.edit().putBoolean(K_SENT, true).apply()
        return@withContext
        @Suppress("UNREACHABLE_CODE")
        val b = _band.value ?: return@withContext
        if (p.getBoolean(K_SENT, false)) return@withContext
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext
        if (b == AgeBand.TEEN && !user.isAnonymous) { _needsSignOut.value = true; return@withContext }
        val body = JSONObject().put("band", b.server).put("src", p.getString(K_SRC, "gate"))
        val (code, text) = call("$BASE/teen/age-band", body, bearer = true) ?: return@withContext
        val j = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
        when {
            code in 200..299 -> p.edit().putBoolean(K_SENT, true).apply()
            code == 409 && j.optString("code") == "teen_needs_anonymous" -> _needsSignOut.value = true
            // The server already holds a different band: a teen band there always wins on this phone (never lowered
            // by the app, never raised without the 18 check). An adult band there with a teen answer here stays teen
            // on the phone; HolySteps support marks the account (§2.1).
            code == 409 && j.optString("code") == "band_locked" -> {
                if (AgeBand.fromServer(j.optString("ageBand")) == AgeBand.TEEN && b == AgeBand.ADULT) {
                    p.edit().putString(K_BAND, AgeBand.TEEN.phone).putBoolean(K_SENT, true).apply()
                    _band.value = AgeBand.TEEN
                } else p.edit().putBoolean(K_SENT, true).apply()
            }
        }
    }

    /**
     * Reads the teen content profile (§2.3, GET /holysteps/api/teen/content, no sign-in) and keeps whether the clinician
     * sign-off for the teen health guides is recorded ([TeenContent.signedOff]). Unreachable: the last answer stays.
     */
    suspend fun refreshHealthReview(ctx: Context) = withContext(Dispatchers.IO) {
        val text: String? = try {
            val c = URL("$BASE/teen/content").openConnection() as HttpURLConnection
            c.connectTimeout = 15_000; c.readTimeout = 15_000
            try { if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null } finally { c.disconnect() }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        if (text == null) return@withContext
        val on = TeenContent.signedOff(text)
        healthGuidesSignedOff = on
        prefs(ctx).edit().putBoolean(K_GUIDES, on).apply()
    }

    /**
     * Teen Mode has no account: leaves the account on this phone and starts a fresh anonymous sign-in. Nothing on the
     * phone is erased. The old account stays as it was on the server (a parent can ask support to delete it).
     */
    suspend fun signOutForTeenMode(ctx: Context) = withContext(Dispatchers.IO) {
        runCatching { com.holysteps.app.data.FirebaseGate.auth(com.holysteps.app.HolyStepsApp.instance)?.signOut() }
        Account.forgetForTeenMode(ctx)
        // No new sign-in: HolySteps has no accounts.
        _needsSignOut.value = false
        prefs(ctx).edit().putBoolean(K_SENT, false).apply()
        syncBand(ctx)
    }

    /** The 18 re-check (§2.2): the month and year are sent for this one calculation and never kept. */
    sealed interface Raise {
        data object Adult : Raise
        data object NotYet : Raise
        data object Inconsistent : Raise
        data object Offline : Raise
        data object SignalSaysMinor : Raise
    }

    suspend fun raiseToAdult(ctx: Context, birthYear: Int, birthMonth: Int): Raise = withContext(Dispatchers.IO) {
        if (signalSaysMinor) return@withContext Raise.SignalSaysMinor
        val body = JSONObject().put("birthYear", birthYear).put("birthMonth", birthMonth).put("src", "gate")
        val (code, _) = call("$BASE/teen/age-band/raise", body, bearer = true) ?: return@withContext Raise.Offline
        when (code) {
            in 200..299 -> {
                prefs(ctx).edit().putString(K_BAND, AgeBand.ADULT.phone).putString(K_DAY, todayString()).putBoolean(K_SENT, true).apply()
                _band.value = AgeBand.ADULT
                Raise.Adult
            }
            403 -> Raise.NotYet
            422 -> Raise.Inconsistent
            else -> Raise.Offline
        }
    }

    // ── Youth-group codes (§2.5) and Family plan seats (§2.6) ────────────────

    sealed interface Youth {
        data class Ok(val code: TeenLocal.YouthCode) : Youth
        data object NotFound : Youth
        data object Offline : Youth
    }

    /** Redeems a youth code: content only. The teen's Bearer goes with it so the anonymous count can go up once. */
    suspend fun redeemYouthCode(ctx: Context, raw: String): Youth = withContext(Dispatchers.IO) {
        val code = TeenLocal.normalizeYouthCode(raw) ?: return@withContext Youth.NotFound
        val first = !TeenLocal.youthCodes(ctx).any { it.code == code } && TeenLocal.firstRedeem(ctx, code)
        val signedIn = false   // no accounts: the code is checked with nothing that identifies the teen
        val (status, text) = call("$BASE/youth-codes/redeem", JSONObject().put("code", code).put("first", first && signedIn), bearer = signedIn)
            ?: return@withContext Youth.Offline
        if (status == 404) return@withContext Youth.NotFound
        if (status !in 200..299) return@withContext Youth.Offline
        val j = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext Youth.Offline
        val y = TeenLocal.YouthCode(code, j.optString("planId"), j.optString("title"), j.optString("startDay"), j.optString("endDay"),
            j.optString("label").take(40), j.optString("welcome").take(80))
        TeenLocal.saveYouthCode(ctx, y)
        Youth.Ok(y)
    }

    sealed interface Seat {
        data class Applied(val activeUntil: Long) : Seat
        data class Refused(val reason: String) : Seat
        data object Offline : Seat
    }

    /** A Family plan seat by code, on the anonymous teen (§2.6). Couple codes are refused (`not_for_teens`). */
    suspend fun familySeat(code: String): Seat = withContext(Dispatchers.IO) {
        val c = code.trim().uppercase().take(64)
        if (c.isBlank()) return@withContext Seat.Refused("not_found")
        // Local-only: a seat is the payer's invite to their seat mailbox (EntStore); the plan is checked with no account.
        when (val r = EntStore.joinSeat(com.holysteps.app.HolyStepsApp.instance, code.trim())) {
            is com.holysteps.app.firebase.LicenseRedeemResult.PlansOn -> return@withContext Seat.Applied(r.activeUntil)
            is com.holysteps.app.firebase.LicenseRedeemResult.Error -> return@withContext Seat.Applied(0L)
            else -> return@withContext Seat.Refused("not_found")
        }
        @Suppress("UNREACHABLE_CODE")
        val (status, text) = call("$BASE/teen/family-seat", JSONObject().put("code", c), bearer = true) ?: return@withContext Seat.Offline
        val j = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
        when {
            status in 200..299 && j.optBoolean("applied", true) -> Seat.Applied(j.optLong("activeUntil"))
            status in 400..499 -> Seat.Refused(j.optString("reason", j.optString("code", "not_found")))
            else -> Seat.Offline
        }
    }

    /** POSTs [body] as JSON; returns (status, text) or null when the server can't be reached. */
    internal fun call(url: String, body: JSONObject, bearer: Boolean): Pair<Int, String>? {
        val token = if (!bearer) null else runCatching {
            com.google.android.gms.tasks.Tasks.await(com.holysteps.app.data.FirebaseGate.currentUser()!!.getIdToken(false))?.token
        }.getOrNull()
        if (bearer && token == null) return null
        return try {
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"; c.connectTimeout = 10_000; c.readTimeout = 15_000; c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
                c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = c.responseCode
                val text = runCatching { (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } }.getOrNull().orEmpty()
                code to text
            } finally { c.disconnect() }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
    }
}
