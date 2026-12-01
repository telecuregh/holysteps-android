package com.holysteps.app.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Real money on a challenge (HolySteps-admin's /holysteps/api/stakes): the card is saved by Stripe and charged only
 * if the challenge is missed. The rules are the server's (stakesCore.ts); this only asks and reports.
 */
object WebStakes {
    private const val BASE = "${WebStore.SITE}/holysteps/api/stakes"
    val AMOUNTS_CENTS = listOf(500L, 1000L, 2500L, 5000L, 10000L)
    const val MIN_DAYS = 3

    const val TERMS = "Your card is saved by Stripe and not charged now. Meet your challenge and nothing is ever charged. " +
        "Miss it and your stake is charged once. If the app doesn't report a result, the challenge counts as missed 7 days after it ends. " +
        "You can call it off free within 24 hours. Money challenges work only in the official HolySteps app on your own phone."

    data class Stake(val id: String, val status: String, val url: String = "")
    sealed class Out { data class Ok(val stake: Stake) : Out(); data class Err(val message: String) : Out() }

    /** Only Stripe's own checkout page may be opened for the card step. */
    fun allowedCardUrl(url: String): Boolean = try {
        val u = java.net.URI(url); u.scheme == "https" && u.host == "checkout.stripe.com" && u.userInfo == null
    } catch (_: Exception) { false }

    private suspend fun call(method: String, url: String, body: JSONObject?): Out = withContext(Dispatchers.IO) {
        for (attempt in 0..1) {
            val user = FirebaseAuth.getInstance().currentUser ?: return@withContext Out.Err("Your account isn't ready yet. Try again in a moment.")
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext Out.Err("You're offline. Connect and try again.")
            val (code, text) = try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.requestMethod = method; c.connectTimeout = 15_000; c.readTimeout = 30_000
                c.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(body.toString().toByteArray()) } }
                val code = c.responseCode
                val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                c.disconnect(); code to text
            } catch (e: CancellationException) { throw e } catch (_: Exception) { return@withContext Out.Err("Couldn't reach HolySteps. Try again in a moment.") }
            val j = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            if (code == 401 && attempt == 0) continue
            return@withContext if (code in 200..299) Out.Ok(Stake(j.optString("stakeId"), j.optString("status"), j.optString("url")))
            else Out.Err(j.optString("error", "Something went wrong. Try again."))
        }
        Out.Err("Sign in again and try once more.")
    }

    suspend fun start(challengeId: String, amountCents: Long, days: Int, title: String) =
        call("POST", "$BASE/start", JSONObject().put("challengeId", challengeId).put("amountCents", amountCents).put("days", days).put("title", title.take(80)))

    suspend fun status(id: String) = call("GET", "$BASE/${android.net.Uri.encode(id)}", null)
    /** A "met" result has to carry [sig]: StepTrust's signature over [resultPayload], which only the real app on a
     *  phone the server vouched for can make (stakes.ts). */
    suspend fun result(id: String, met: Boolean, sig: String?) =
        call("POST", "$BASE/${android.net.Uri.encode(id)}/result", JSONObject().put("met", met).apply { if (sig != null) put("sig", sig) })

    fun resultPayload(id: String, met: Boolean) = "stake:$id:$met"
    suspend fun cancel(id: String) = call("POST", "$BASE/${android.net.Uri.encode(id)}/cancel", JSONObject())

    fun settled(status: String) = status in setOf("KEPT", "CHARGED", "CANCELLED", "CHARGE_FAILED")

    fun label(status: String, cents: Long): String {
        val amt = "$" + (cents / 100)
        return when (status) {
            "PENDING_CARD" -> "💳 Finish saving your card to put $amt on it"
            "ACTIVE" -> "💵 $amt on the line (card saved, not charged)"
            "KEPT" -> "✅ You kept your $amt. Nothing was charged."
            "CHARGED" -> "💸 $amt was charged for the missed challenge"
            "CHARGE_FAILED" -> "⚠️ The $amt charge didn't go through"
            "CANCELLED" -> "Called off. Nothing was charged."
            else -> ""
        }
    }
}
