package com.holysteps.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Opens the website checkout for this account: asks HolySteps-admin for a two-hour checkout address tied to the
 * signed-in account (POST /holysteps/api/checkout/link), so the plan switches on here by itself once the payment
 * goes through. Without a connection it still opens the checkout; the code then comes by email instead.
 */
object WebCheckout {
    private const val HOST = "holysteps.org"

    sealed class Result {
        /** Tied to this account: the plan switches on in the app after paying. */
        data class Linked(val url: String) : Result()
        /** Couldn't tie it to the account (offline, not signed in yet): the buyer enters the emailed code. */
        data class Unlinked(val url: String, val why: String) : Result()
        data class Refused(val message: String) : Result()
    }

    /** The checkout address without an account link, for when the server can't be reached. */
    fun plainUrl(planId: String, faith: Boolean, gift: Boolean = false, plans: List<String> = emptyList()): String =
        "${WebStore.SITE}/?plan=$planId&mode=${if (faith) "faith" else "wellness"}${if (gift) "&gift=1" else ""}${if (plans.isNotEmpty()) "&plans=${plans.joinToString(",")}" else ""}#pricing"

    /** The request body for a checkout link. [plans] is only for Choose 2: exactly the two plan keys picked. */
    fun linkBody(planId: String, faith: Boolean, gift: Boolean, plans: List<String> = emptyList(), playToken: String? = null): String =
        JSONObject().put("planId", planId).put("mode", if (faith) "faith" else "wellness").put("gift", gift)
            .apply {
                if (plans.isNotEmpty()) put("plans", org.json.JSONArray(plans))
                if (!playToken.isNullOrBlank()) put("playToken", playToken)
            }.toString()

    /** Only ever open the store's own pages. */
    fun allowedUrl(url: String): Boolean = try {
        val u = java.net.URI(url)
        u.scheme == "https" && u.host == HOST && u.port == -1 && u.userInfo == null
    } catch (_: Exception) { false }

    /** [gift]: bought for someone else, so it isn't switched on here; the code comes by email to give away. */
    suspend fun start(planId: String, faith: Boolean, gift: Boolean = false, playToken: String? = null, plans: List<String> = emptyList()): Result = withContext(Dispatchers.IO) {
        val plain = plainUrl(planId, faith, gift, plans)
        val body = linkBody(planId, faith, gift, plans, playToken)
        for (attempt in 0..1) {
            val user = com.holysteps.app.data.FirebaseGate.currentUser()
                ?: return@withContext Result.Unlinked(plain, "Your account isn't ready yet, so your code will come by email.")
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext Result.Unlinked(plain, "You're offline, so your code will come by email.")
            val (code, text) = try { post(WebStore.CHECKOUT_LINK_URL, body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext Result.Unlinked(plain, "Couldn't reach HolySteps, so your code will come by email.")
            }
            val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            when {
                code in 200..299 -> {
                    val url = json.optString("url")
                    return@withContext if (allowedUrl(url)) Result.Linked(url) else Result.Unlinked(plain, "Your code will come by email.")
                }
                code == 401 && attempt == 0 -> continue
                code == 403 || code == 400 -> return@withContext Result.Refused(json.optString("error", "That purchase isn't available."))
                else -> return@withContext Result.Unlinked(plain, "Couldn't reach HolySteps, so your code will come by email.")
            }
        }
        Result.Unlinked(plain, "Your code will come by email.")
    }

    /** A one-time code from the server, shown as XXXX-XXXX, good until [expiresAt]. */
    data class Code(val code: String, val expiresAt: Long)
    sealed class CodeResult {
        data class Ok(val code: Code) : CodeResult()
        data class Failed(val message: String) : CodeResult()
    }
    sealed class EmailResult {
        /** [sentTo] is masked by the server ("g•••@gmail.com"). */
        data class Sent(val sentTo: String, val expiresAt: Long) : EmailResult()
        data class Failed(val message: String) : EmailResult()
    }
    private val CODE_SHAPE = Regex("^[0-9A-HJKMNP-TV-Z]{4}-[0-9A-HJKMNP-TV-Z]{4}$")

    /**
     * The Google Play build opens no checkout (a link from it would mean Google's fee). Two ways round that, both tying
     * the purchase to this account so the plan still switches on here by itself:
     *  - [email]: the server emails the checkout link (POST /holysteps/api/checkout/email). Google Play lets apps email
     *    their users about buying elsewhere; the link is in the email, not in the app. It works for a day.
     *  - [code]: a one-time code to type on the website (POST /holysteps/api/checkout/code). It works once, for two hours.
     */
    suspend fun email(planId: String, faith: Boolean, gift: Boolean, email: String): EmailResult = withContext(Dispatchers.IO) {
        val body = JSONObject().put("planId", planId).put("mode", if (faith) "faith" else "wellness").put("gift", gift).put("email", email.trim()).toString()
        when (val c = authedPost(WebStore.CHECKOUT_EMAIL_URL, body)) {
            is Call.Failed -> EmailResult.Failed(c.message)
            is Call.Done -> when {
                c.status in 200..299 && c.json.optBoolean("ok") -> EmailResult.Sent(c.json.optString("sentTo").take(80), c.json.optLong("expiresAt"))
                c.status in 400..499 -> EmailResult.Failed(c.json.optString("error", "That didn't work. Check the email and try again.").take(240))
                else -> EmailResult.Failed(c.json.optString("error", "Couldn't send the email right now. Try again in a moment.").take(240))
            }
        }
    }

    suspend fun code(planId: String, faith: Boolean): CodeResult = withContext(Dispatchers.IO) {
        val body = JSONObject().put("planId", planId).put("mode", if (faith) "faith" else "wellness").put("gift", false).toString()
        when (val c = authedPost(WebStore.CHECKOUT_CODE_URL, body)) {
            is Call.Failed -> CodeResult.Failed(c.message)
            is Call.Done -> {
                val code = c.json.optString("code")
                val ends = c.json.optLong("expiresAt")
                when {
                    c.status in 200..299 && CODE_SHAPE.matches(code) && ends > 0 -> CodeResult.Ok(Code(code, ends))
                    c.status in 400..499 -> CodeResult.Failed(c.json.optString("error", "That purchase isn't available.").take(240))
                    else -> CodeResult.Failed("Couldn't get a code. Try again in a moment.")
                }
            }
        }
    }

    private sealed class Call {
        data class Done(val status: Int, val json: JSONObject) : Call()
        data class Failed(val message: String) : Call()
    }

    /** POSTs [body] signed in as this account, refreshing the sign-in once if the server says it's stale. */
    private suspend fun authedPost(url: String, body: String): Call {
        for (attempt in 0..1) {
            val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return Call.Failed("Your account isn't ready yet. Try again in a moment.")
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return Call.Failed("You're offline. Connect and try again.")
            val (status, text) = try { post(url, body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return Call.Failed("Couldn't reach HolySteps. Try again in a moment.")
            }
            if (status == 401 && attempt == 0) continue
            return Call.Done(status, try { JSONObject(text) } catch (_: Exception) { JSONObject() })
        }
        return Call.Failed("Sign in again and try once more.")
    }

    sealed class TrialResult {
        data class Started(val endsAt: Long) : TrialResult()
        data class Refused(val message: String) : TrialResult()
        data class Failed(val message: String) : TrialResult()
    }

    sealed interface TrialStatus {
        data object Available : TrialStatus
        data class Blocked(val reason: String) : TrialStatus
    }

    /** Whether the free week can start for this account on this phone (POST /holysteps/api/trial/status; nothing is
     *  started). Null when there's no answer (offline, server busy): the app then offers nothing and asks again later. */
    suspend fun trialStatus(deviceHash: String): TrialStatus? = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext null
        val token = try { user.getIdToken(false).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            ?: return@withContext null
        val (code, text) = try { post(WebStore.TRIAL_URL.replace("/trial/start", "/trial/status"), JSONObject().put("device", deviceHash).toString(), token) }
            catch (e: CancellationException) { throw e } catch (_: Exception) { return@withContext null }
        if (code !in 200..299) return@withContext null
        val j = try { JSONObject(text) } catch (_: Exception) { return@withContext null }
        if (!j.has("available")) return@withContext null
        if (j.optBoolean("available")) TrialStatus.Available
        else TrialStatus.Blocked(j.optString("error").ifBlank { "Your free week isn't available." })
    }

    /** Starts the free week of Complete on this account (POST /holysteps/api/trial/start). The plans arrive on the
     *  account by themselves; [TrialResult.Started] just says when the week ends. */
    suspend fun startTrial(deviceHash: String): TrialResult = withContext(Dispatchers.IO) {
        val body = JSONObject().put("device", deviceHash).toString()
        for (attempt in 0..1) {
            val user = com.holysteps.app.data.FirebaseGate.currentUser()
                ?: return@withContext TrialResult.Failed("Your account isn't ready yet. Try again in a moment.")
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext TrialResult.Failed("You're offline. Connect and try again.")
            val (code, text) = try { post(WebStore.TRIAL_URL, body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext TrialResult.Failed("Couldn't reach HolySteps. Try again in a moment.")
            }
            val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            when {
                code in 200..299 -> {
                    val end = json.optLong("endsAt")
                    if (end <= WebStore.TRIAL_DAYS * WebStore.DAY_MS) return@withContext TrialResult.Failed("Couldn't confirm your free week. Try again in a moment.")
                    return@withContext TrialResult.Started(end)
                }
                code == 401 && attempt == 0 -> continue
                code in 400..499 -> return@withContext TrialResult.Refused(json.optString("error", "Your free week isn't available."))
                else -> return@withContext TrialResult.Failed(json.optString("error", "Couldn't start your free week. Try again in a moment."))
            }
        }
        TrialResult.Failed("Sign in again and try once more.")
    }

    sealed interface ServerRedeem {
        data class Applied(val activeUntil: Long, val already: Boolean, val sponsorName: String = "") : ServerRedeem
        data class Refused(val reason: String) : ServerRedeem
        data object Offline : ServerRedeem
        data class Failed(val message: String) : ServerRedeem
    }

    /** Redeems a license key on the HolySteps server for this account (POST /holysteps/api/license/redeem). */
    suspend fun redeemLicense(code: String): ServerRedeem = withContext(Dispatchers.IO) {
        // Every install has an account (FirebaseGate.ensureSignedIn): made here if the first start couldn't make it.
        val user = com.holysteps.app.data.FirebaseGate.ensureSignedIn(com.holysteps.app.HolyStepsApp.instance)
            ?: return@withContext ServerRedeem.Failed("Your account is still being set up. Make sure you're online, wait a moment, and try again.")
        val body = redeemBody(code)
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext ServerRedeem.Offline
            val (status, text) = try { post("${WebStore.SITE}/holysteps/api/license/redeem", body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext ServerRedeem.Offline
            }
            if (status == 401 && attempt == 0) continue
            return@withContext redeemAnswer(status, text)
        }
        ServerRedeem.Failed("Sign in again and try once more.")
    }

    /** Pure: the license/redeem body (the code only; the account comes from the Bearer token). Tested. */
    fun redeemBody(code: String): String = JSONObject().put("code", code).toString()

    /** Pure: what a license/redeem answer means: {applied, already, activeUntil, sponsorName} or {reason}. Tested. */
    fun redeemAnswer(status: Int, text: String): ServerRedeem {
        val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
        return when {
            status in 200..299 && json.optBoolean("applied") ->
                ServerRedeem.Applied(json.optLong("activeUntil"), json.optBoolean("already"), json.optString("sponsorName").trim().take(80))
            status == 401 -> ServerRedeem.Failed("Sign in again and try once more.")
            status == 403 && json.optString("code") == "banned" -> ServerRedeem.Refused("banned")
            status in 400..499 -> ServerRedeem.Refused(json.optString("reason").ifBlank { "not_found" })
            else -> ServerRedeem.Failed(json.optString("error").ifBlank { "Couldn't redeem right now. Try again in a moment." })
        }
    }

    /**
     * A member switches on their seat of the church's plan (POST /holysteps/api/church/seat). The server reads the
     * plan's code, which only the church's leaders can see, and checks this account belongs to the church.
     */
    suspend fun takeChurchSeat(churchId: String): ServerRedeem = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext ServerRedeem.Failed("Your account is still being set up. Wait a moment and try again.")
        val body = JSONObject().put("churchId", churchId).toString()
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext ServerRedeem.Offline
            val (status, text) = try { post("${WebStore.SITE}/holysteps/api/church/seat", body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext ServerRedeem.Offline
            }
            val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            when {
                status in 200..299 && json.optBoolean("applied") -> return@withContext ServerRedeem.Applied(json.optLong("activeUntil"), json.optBoolean("already"))
                status == 401 && attempt == 0 -> continue
                status in 400..499 -> return@withContext ServerRedeem.Refused(json.optString("reason", "not_found"))
                else -> return@withContext ServerRedeem.Failed(json.optString("error", "Couldn't switch it on right now. Try again in a moment."))
            }
        }
        ServerRedeem.Failed("Sign in again and try once more.")
    }

    /**
     * The church's plan as this member may see it (POST /holysteps/api/church/plan): seats, whether they hold one, and
     * the code only for the church's leaders. Success(null): no plan linked. Failure: the server couldn't be reached.
     */
    suspend fun churchPlanStatus(churchId: String): kotlin.Result<ChurchPlanInfo?> = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext kotlin.Result.failure(Exception("Not signed in."))
        val body = JSONObject().put("churchId", churchId).toString()
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext kotlin.Result.failure(Exception("offline"))
            val (status, text) = try { post("${WebStore.SITE}/holysteps/api/church/plan", body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext kotlin.Result.failure(Exception("unreachable"))
            }
            if (status == 401 && attempt == 0) continue
            if (status !in 200..299) return@withContext kotlin.Result.failure(Exception("status $status"))
            val j = try { JSONObject(text) } catch (_: Exception) { return@withContext kotlin.Result.failure(Exception("bad answer")) }
            return@withContext kotlin.Result.success(churchPlanFrom(j))
        }
        kotlin.Result.failure(Exception("failed"))
    }

    /** The server's church plan answer as the app shows it; null when no plan is linked. */
    internal fun churchPlanFrom(j: JSONObject): ChurchPlanInfo? {
        if (!j.optBoolean("linked")) return null
        return ChurchPlanInfo(
            code = j.optString("code", ""), label = j.optString("label").ifBlank { "Church plan" },
            seats = j.optInt("seats", 1).coerceAtLeast(1), seatsUsed = j.optInt("seatsUsed", 0).coerceAtLeast(0),
            revoked = j.optBoolean("revoked"), iHaveSeat = j.optBoolean("iHaveSeat"), sponsorName = j.optString("sponsorName", "")
        )
    }

    /** A church leader puts the church's name on its linked plan ([clear]: takes it off). Returns the name, or the error. */
    suspend fun nameChurchPlan(churchId: String, clear: Boolean): kotlin.Result<String> = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext kotlin.Result.failure(Exception("Your account is still being set up."))
        val body = JSONObject().put("churchId", churchId).put("clear", clear).toString()
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext kotlin.Result.failure(Exception("You're offline. Connect and try again."))
            val (status, text) = try { post("${WebStore.SITE}/holysteps/api/church/plan-name", body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext kotlin.Result.failure(Exception("Couldn't reach HolySteps. Try again in a moment."))
            }
            val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            if (status == 401 && attempt == 0) continue
            return@withContext if (status in 200..299) kotlin.Result.success(json.optString("sponsorName"))
                else kotlin.Result.failure(Exception(json.optString("error", "Couldn't save it. Try again.")))
        }
        kotlin.Result.failure(Exception("Sign in again and try once more."))
    }

    /** Frees the caller's seat on a church plan when they leave, so the church can reuse it (server, sponsor.ts).
     *  Best-effort: leaving the church still succeeds even if this can't reach the server (a retry/webhook isn't
     *  needed — the seat just stays used until next time). */
    suspend fun leaveChurchSeat(churchId: String): kotlin.Result<Unit> = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext kotlin.Result.failure(Exception("Not signed in."))
        val body = JSONObject().put("churchId", churchId).toString()
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext kotlin.Result.failure(Exception("offline"))
            val (status, text) = try { post("${WebStore.SITE}/holysteps/api/church/leave", body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext kotlin.Result.failure(Exception("unreachable"))
            }
            if (status == 401 && attempt == 0) continue
            return@withContext if (status in 200..299) kotlin.Result.success(Unit)
                else kotlin.Result.failure(Exception(try { JSONObject(text).optString("error") } catch (_: Exception) { "failed" }))
        }
        kotlin.Result.failure(Exception("failed"))
    }

    /** What a church upgrade request came back with: who was emailed (masked) and the prices it quoted. */
    data class UpgradeSent(val sentTo: String, val nowCents: Long, val yearCents: Long)

    /** A church leader asks to make the church plan bigger. The buyer is emailed a link to confirm and pay. */
    suspend fun requestChurchUpgrade(churchId: String, seats: Int): kotlin.Result<UpgradeSent> = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext kotlin.Result.failure(Exception("Your account is still being set up."))
        val body = JSONObject().put("churchId", churchId).put("seats", seats).toString()
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext kotlin.Result.failure(Exception("You're offline. Connect and try again."))
            val (status, text) = try { post("${WebStore.SITE}/holysteps/api/church/upgrade", body, token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext kotlin.Result.failure(Exception("Couldn't reach HolySteps. Try again in a moment."))
            }
            val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            if (status == 401 && attempt == 0) continue
            return@withContext if (status in 200..299) kotlin.Result.success(UpgradeSent(json.optString("sentTo"), json.optLong("nowCents"), json.optLong("yearCents")))
                else kotlin.Result.failure(Exception(json.optString("error", "Couldn't do that right now. Try again.")))
        }
        kotlin.Result.failure(Exception("Sign in again and try once more."))
    }

    /** Someone on a Couple plan asks to move up to Family. The buyer is emailed a link to confirm and pay. */
    suspend fun requestCoupleUpgrade(): kotlin.Result<UpgradeSent> = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext kotlin.Result.failure(Exception("Your account is still being set up."))
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext kotlin.Result.failure(Exception("You're offline. Connect and try again."))
            val (status, text) = try { post("${WebStore.SITE}/holysteps/api/couple/upgrade", "{}", token) } catch (e: CancellationException) { throw e } catch (_: Exception) {
                return@withContext kotlin.Result.failure(Exception("Couldn't reach HolySteps. Try again in a moment."))
            }
            val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            if (status == 401 && attempt == 0) continue
            return@withContext if (status in 200..299) kotlin.Result.success(UpgradeSent(json.optString("sentTo"), json.optLong("nowCents"), json.optLong("yearCents")))
                else kotlin.Result.failure(Exception(json.optString("error", "Couldn't do that right now. Try again.")))
        }
        kotlin.Result.failure(Exception("Sign in again and try once more."))
    }

    /**
     * This account's believer number (Faith): given once by the server in the order people join, never changed after.
     * Cached on the phone per account, so it is fetched once; null when it can't be reached right now.
     */
    data class SupportCode(val code: String, val expiresAt: Long, val number: Int)

    /** A one-time code to read to HolySteps support (POST /holysteps/api/support-code). Null when it can't be fetched. */
    suspend fun supportCode(): SupportCode? = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext null
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null } ?: return@withContext null
            val (status, text) = try { post("${WebStore.SITE}/holysteps/api/support-code", "{}", token) } catch (e: CancellationException) { throw e } catch (_: Exception) { return@withContext null }
            if (status == 401 && attempt == 0) continue
            if (status !in 200..299) return@withContext null
            val json = try { JSONObject(text) } catch (_: Exception) { return@withContext null }
            val code = json.optString("code")
            if (code.length != 6) return@withContext null
            return@withContext SupportCode(code, json.optLong("expiresAt"), json.optInt("number"))
        }
        null
    }

    /** [name] is the name on the account record, exactly as the admin console shows it. */
    data class Believer(val number: Int, val total: Int, val name: String)

    suspend fun believerNumber(ctx: android.content.Context): Believer? = withContext(Dispatchers.IO) {
        val user = com.holysteps.app.data.FirebaseGate.currentUser() ?: return@withContext null
        val p = ctx.applicationContext.sealedPrefs("believer")
        val cached = p.getInt("n_${user.uid}", 0)
        for (attempt in 0..1) {
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: break
            val (code, text) = try { post("${WebStore.SITE}/holysteps/api/believer-number", "{}", token) } catch (e: CancellationException) { throw e } catch (_: Exception) { break }
            if (code == 401 && attempt == 0) continue
            if (code !in 200..299) break
            val json = try { JSONObject(text) } catch (_: Exception) { break }
            val n = json.optInt("number", 0); val total = json.optInt("total", n); val name = json.optString("name").trim()
            if (n <= 0) break
            p.edit().putInt("n_${user.uid}", n).putInt("total", total).putString("name_${user.uid}", name).apply()
            return@withContext Believer(n, total, name)
        }
        if (cached > 0) Believer(cached, p.getInt("total", cached), p.getString("name_${user.uid}", "").orEmpty()) else null
    }

    /** For [AccountPass]: the same Bearer POST to holysteps.org. */
    internal fun postWithToken(url: String, body: String, idToken: String): Pair<Int, String> = post(url, body, idToken)

    private fun post(url: String, body: String, idToken: String): Pair<Int, String> {
        val u = URL(url)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.instanceFollowRedirects = false
            c.connectTimeout = 12_000
            c.readTimeout = 20_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Authorization", "Bearer $idToken")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to (stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(16 * 1024) } ?: "")
        } finally { c.disconnect() }
    }
}
