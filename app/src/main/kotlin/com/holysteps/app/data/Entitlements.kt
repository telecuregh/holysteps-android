package com.holysteps.app.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Premium bought through Google Play is confirmed by HolySteps' own server, which asks Google whether the purchase is real
 * and then records it on the account. The app can no longer write its own premium flag (the Firestore rules forbid it), so
 * this is the only route from "Play says purchased" to a premium profile on the server.
 */
object Entitlements {
    private const val URL_SYNC = "https://holysteps.org/holysteps/api/billing/sync"
    /** Play Billing plans (the four plans and Complete, outside the US): see playPlans.ts on the server. */
    private const val URL_PLAY_PLANS = "https://holysteps.org/holysteps/api/billing/play-plans"
    private const val HOST = "holysteps.org"

    sealed interface Result {
        /** The server confirmed this account has an active Play subscription. */
        data object Premium : Result
        /** The server asked Google and the account isn't entitled (or the token belongs to another account). */
        data object NotPremium : Result
        /** Couldn't get a definite answer (offline, server or Google busy, checks not set up yet). Change nothing. */
        data object Unavailable : Result
    }

    /** [purchases] = (productId, purchaseToken) for everything Play says this account owns; empty = owns nothing. */
    suspend fun sync(purchases: List<Pair<String, String>>): Result {
        val body = JSONObject().put("purchases", JSONArray().also { arr ->
            purchases.take(5).forEach { (id, tok) -> arr.put(JSONObject().put("productId", id).put("purchaseToken", tok)) }
        }).toString()
        for (attempt in 0..1) {
            val token = try { Firebase.auth.currentUser?.getIdToken(attempt == 1)?.await()?.token } catch (_: Exception) { null }
                ?: return Result.Unavailable
            val (code, text) = try { post(body, token) } catch (_: Exception) { return Result.Unavailable }
            when (code) {
                200 -> return interpret(text, purchases.isEmpty())
                401 -> continue
                else -> return Result.Unavailable
            }
        }
        return Result.Unavailable
    }

    /** What the server said about Play Billing plans: on ([Result.Premium]), not ([Result.NotPremium], with its reason), or unknown. */
    data class PlayPlansAnswer(val result: Result, val message: String? = null)

    /**
     * Sends Play Billing plan purchases ((productId, purchaseToken)) to the server, which checks each with Google and runs
     * its plans on this account (the account doc then updates by itself). Never empty: nothing is taken away from here.
     */
    suspend fun verifyPlayPlans(purchases: List<Pair<String, String>>): PlayPlansAnswer {
        if (purchases.isEmpty()) return PlayPlansAnswer(Result.Unavailable)
        val body = JSONObject().put("purchases", JSONArray().also { arr ->
            purchases.take(5).forEach { (id, tok) -> arr.put(JSONObject().put("productId", id).put("purchaseToken", tok)) }
        }).toString()
        for (attempt in 0..1) {
            val token = try { Firebase.auth.currentUser?.getIdToken(attempt == 1)?.await()?.token } catch (_: Exception) { null }
                ?: return PlayPlansAnswer(Result.Unavailable)
            val (code, text) = try { post(body, token, URL_PLAY_PLANS) } catch (_: Exception) { return PlayPlansAnswer(Result.Unavailable) }
            when (code) {
                200 -> return PlayPlansAnswer(interpret(text, false))
                401 -> continue
                409 -> return PlayPlansAnswer(Result.NotPremium, runCatching { JSONObject(text).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() })
                else -> return PlayPlansAnswer(Result.Unavailable)
            }
        }
        return PlayPlansAnswer(Result.Unavailable)
    }

    internal fun interpret(json: String, askedForNothing: Boolean): Result = try {
        val j = JSONObject(json)
        when {
            // With purchases to check, the server says outright whether it verified one.
            j.has("verified") -> if (j.optBoolean("verified", false)) Result.Premium else Result.NotPremium
            // An empty list just means Play says this account owns nothing.
            askedForNothing -> Result.NotPremium
            else -> Result.Unavailable
        }
    } catch (_: Exception) { Result.Unavailable }

    private fun post(body: String, idToken: String, url: String = URL_SYNC): Pair<Int, String> {
        val u = URL(url)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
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
