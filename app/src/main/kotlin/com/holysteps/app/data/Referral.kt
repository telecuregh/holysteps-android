package com.holysteps.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * "Give 30 days, get 30 days": the referral program the server already runs (HolySteps-admin growth.ts), shown in the
 * app (ReferralCard). Signed in with the Firebase ID token, like every other account call.
 *  - GET  /holysteps/api/growth/referral         → { enabled, code, link, days, cap, rewardsThisMonth, friendsJoined,
 *                                                     rewardsPending, shareText }
 *  - POST /holysteps/api/growth/referral/redeem  { code, platform } → { ok, days, until } or { error, reason }
 * A friend who installs through the shared link gets their days without typing anything (InstallAttribution sends the
 * link's ref); the code box is for a friend who heard the code instead.
 */
object Referral {
    private const val HOST = "holysteps.org"
    private const val URL_INFO = "https://holysteps.org/holysteps/api/growth/referral"
    private const val URL_REDEEM = "https://holysteps.org/holysteps/api/growth/referral/redeem"

    data class Info(
        val enabled: Boolean,
        val code: String,
        val link: String,
        val days: Int,
        val cap: Int,
        val rewardsThisMonth: Int,
        val friendsJoined: Int,
        val rewardsPending: Int,
        val shareText: String,
    )

    /** What a code redemption came to: [ok] with the [days] added, or the server's own words in [message]. */
    data class Redeemed(val ok: Boolean, val days: Int = 0, val message: String = "")

    /** Pure: the server's answer, or null when it isn't one we can use (unit-tested in ReferralTest). */
    fun parseInfo(json: String): Info? = runCatching {
        val j = JSONObject(json)
        val code = j.optString("code").trim()
        val link = j.optString("link").trim()
        // Only our own address is ever shared.
        if (code.isEmpty() || !link.startsWith("https://$HOST/")) return null
        Info(
            enabled = j.optBoolean("enabled", false), code = code, link = link,
            days = j.optInt("days", 30).coerceIn(1, 90), cap = j.optInt("cap", 0).coerceAtLeast(0),
            rewardsThisMonth = j.optInt("rewardsThisMonth", 0).coerceAtLeast(0),
            friendsJoined = j.optInt("friendsJoined", 0).coerceAtLeast(0),
            rewardsPending = j.optInt("rewardsPending", 0).coerceAtLeast(0),
            shareText = j.optString("shareText").takeIf { it.contains(link) } ?: "Join me on HolySteps: $link",
        )
    }.getOrNull()

    /** Pure: the `r` the referral link already carries (else the code), so the reward path is unchanged. */
    fun refOf(i: Info): String = (Regex("[?&#]r=([A-Za-z0-9]{4,12})").find(i.link)?.groupValues?.get(1) ?: i.code).uppercase(java.util.Locale.US)

    /**
     * Pure: the link to share. With a Faith Family token [t] it is `https://holysteps.org/family#t=TOKEN&r=REF` (the same
     * referral ref, so "Give 30 days, get 30 days" works exactly as before); without one, the program's own link.
     */
    fun familyLink(i: Info, t: String): String = if (FaithFamily.isToken(t)) FaithFamily.familyLink(t, refOf(i)) else i.link

    /** Pure: the program's share text with its link swapped for [familyLink] when there is a token. */
    fun familyShareText(i: Info, t: String): String = familyLink(i, t).let { l -> if (l == i.link) i.shareText else i.shareText.replace(i.link, l) }

    /** Pure: a code as typed ("ab12 cd34" → "AB12CD34"); letters and digits only, at most 16 (CODE_RE in growthCore.ts). */
    fun cleanCode(typed: String): String = typed.uppercase(java.util.Locale.US).filter { it in 'A'..'Z' || it in '0'..'9' }.take(16)

    /** This account's code and link, or null (signed out, offline, or the server said no). */
    suspend fun info(): Info? = withContext(Dispatchers.IO) {
        val token = idToken() ?: return@withContext null
        val (code, text) = call(URL_INFO, "GET", null, token) ?: return@withContext null
        if (code != 200) null else parseInfo(text)
    }

    /** Applies a friend's code to this (new) account. */
    suspend fun redeem(typed: String): Redeemed = withContext(Dispatchers.IO) {
        // No referral rewards in Teen Mode (teen-13plus.md §4A; the server refuses them too).
        if (TeenMode.isTeen) return@withContext Redeemed(false, message = "Friend codes aren't part of Teen Mode.")
        val clean = cleanCode(typed)
        if (clean.length < 4) return@withContext Redeemed(false, message = "That code isn't valid.")
        val token = idToken() ?: return@withContext Redeemed(false, message = "Friend rewards are paused for now. Your friend's link still brings you to HolySteps.")
        val body = JSONObject().put("code", clean).put("platform", "android").toString()
        val (code, text) = call(URL_REDEEM, "POST", body, token)
            ?: return@withContext Redeemed(false, message = "Couldn't reach HolySteps. Try again in a moment.")
        val j = runCatching { JSONObject(text) }.getOrNull()
        if (code == 200 && j?.optBoolean("ok") == true) Redeemed(true, j.optInt("days", 0))
        else Redeemed(false, message = j?.optString("error")?.takeIf { it.isNotBlank() } ?: "Couldn't apply the code right now. Try again in a moment.")
    }

    /** No accounts (local-only): friend rewards need one, so they are paused; the share link itself still works. */
    private suspend fun idToken(): String? = null

    private fun call(url: String, method: String, body: String?, token: String): Pair<Int, String>? = runCatching {
        val u = URL(url)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = method; c.connectTimeout = 10_000; c.readTimeout = 15_000
            c.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to text.take(20_000)
        } finally { c.disconnect() }
    }.getOrNull()
}
