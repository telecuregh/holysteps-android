package com.holysteps.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

/**
 * Where installs come from, as anonymous counts only (subpoena-free, 1.4.392). Google Play's Install Referrer (the utm
 * tags of the link that led to the install, read once on first launch) and the optional onboarding answer "How did you
 * hear about HolySteps?" go to POST https://holysteps.org/api/attribution with **no sign-in, no account, no install or
 * device id, no website visitor ID and no raw referrer**. The server adds one to that day's count for the channel
 * (Google Play) and campaign. Each count is sent once per install.
 *
 * A friend's referral code in the link ("r=") is not part of the count: it is applied to the account through the
 * referral program ([Referral.redeem]), as if the person had typed it, so the 30-day reward still arrives by itself.
 */
object InstallAttribution {
    private const val URL_ATTRIBUTION = "https://holysteps.org/api/attribution"
    private const val PREFS = "install_attribution"
    private const val K_READ = "referrer_read"
    private const val K_REFERRER = "referrer"
    private const val K_HEARD = "heard_from"
    private const val K_INSTALL_COUNTED = "install_counted"
    private const val K_HEARD_COUNTED = "heard_counted"
    private const val K_REF_DONE = "ref_done"

    /** The onboarding choices, as (label, key the server keeps). */
    val HEARD_FROM: List<Pair<String, String>> = listOf(
        "Friend or family" to "friend", "Church" to "church", "Instagram" to "instagram", "TikTok" to "tiktok",
        "YouTube" to "youtube", "Facebook" to "facebook", "App or Play store search" to "app_store", "Other" to "other",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** On every app start: reads Play's referrer the first time, then sends the counts not yet sent. */
    fun start(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch { runCatching { readReferrerOnce(app); sendIfDue(app) } }
    }

    /** The onboarding answer (a key from [HEARD_FROM]); sent with the attribution. */
    fun setHeardFrom(ctx: Context, key: String) {
        val app = ctx.applicationContext
        prefs(app).edit().putString(K_HEARD, key).apply()
        scope.launch { runCatching { sendIfDue(app) } }
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private suspend fun readReferrerOnce(ctx: Context) {
        val p = prefs(ctx)
        if (p.getBoolean(K_READ, false) || !WebPayments.viaPlay) return
        val raw = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine<String?> { cont ->
                val client = com.android.installreferrer.api.InstallReferrerClient.newBuilder(ctx).build()
                runCatching {
                    client.startConnection(object : com.android.installreferrer.api.InstallReferrerStateListener {
                        override fun onInstallReferrerSetupFinished(code: Int) {
                            val r = if (code == com.android.installreferrer.api.InstallReferrerClient.InstallReferrerResponse.OK)
                                runCatching { client.installReferrer.installReferrer }.getOrNull() else null
                            runCatching { client.endConnection() }
                            // OK or a lasting "not supported": either way there is nothing more to read later.
                            if (code == com.android.installreferrer.api.InstallReferrerClient.InstallReferrerResponse.OK ||
                                code == com.android.installreferrer.api.InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED) {
                                p.edit().putBoolean(K_READ, true).apply()
                            }
                            if (cont.isActive) cont.resume(r)
                        }
                        override fun onInstallReferrerServiceDisconnected() { if (cont.isActive) cont.resume(null) }
                    })
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
        if (!raw.isNullOrBlank()) p.edit().putString(K_REFERRER, ReferrerVisitor.withoutVisitor(raw).take(1000)).apply()
    }

    /**
     * The challenge code a friend's /duel page put in Play's referrer (`dc=`), once: it is removed from the stored string
     * as it is read. Never sent to any server ([countBody] sends only utm_source/medium/campaign and the "heard" answer).
     */
    fun takeDuelCode(ctx: Context): String? {
        val p = prefs(ctx)
        val stored = p.getString(K_REFERRER, null) ?: return null
        val code = DuelChallenge.codeInReferrer(stored) ?: return null
        p.edit().putString(K_REFERRER, DuelChallenge.referrerWithoutCode(stored)).apply()
        return code
    }

    /**
     * The Faith Family token a friend's /family, /join or /duel page put in Play's referrer (`ft=`), once: it is removed
     * from the stored string as it is read. Never sent to any server ([countBody] never carries it; a test checks).
     */
    fun takeFamilyToken(ctx: Context): String? {
        val p = prefs(ctx)
        val stored = p.getString(K_REFERRER, null) ?: return null
        if (!stored.split('&').any { it.startsWith("ft=") }) return null
        p.edit().putString(K_REFERRER, FaithFamily.referrerWithoutToken(stored)).apply()
        return FaithFamily.tokenInReferrer(stored)
    }

    /** True while Play's referrer has not been read yet on this install (the first launch reads it within seconds). */
    fun referrerPending(ctx: Context): Boolean = WebPayments.viaPlay && !prefs(ctx).getBoolean(K_READ, false)

    /** Pure: the tags inside Play's referrer string ("utm_source=share&utm_content=verse&r=AB12..."). */
    fun parse(referrer: String?): Map<String, String> {
        if (referrer.isNullOrBlank()) return emptyMap()
        return referrer.split('&').mapNotNull { kv ->
            val i = kv.indexOf('='); if (i <= 0) null
            else kv.substring(0, i) to runCatching { Uri.decode(kv.substring(i + 1)) }.getOrDefault(kv.substring(i + 1))
        }.toMap()
    }

    /** Pure: the count-only body. Never an account, a device, a visitor ID or the raw referrer (a test checks it). */
    fun countBody(tags: Map<String, String>, heardFrom: String, install: Boolean, channel: String = "google_play"): JSONObject {
        val o = JSONObject().put("countsOnly", true).put("platform", "android").put("channel", channel)
        if (install) {
            o.put("event", "install")
            o.put("source", tags["utm_source"].orEmpty().take(60)).put("medium", tags["utm_medium"].orEmpty().take(60))
                .put("campaign", tags["utm_campaign"].orEmpty().take(60))
        } else o.put("event", "heard")
        if (heardFrom.isNotEmpty()) o.put("heardFrom", heardFrom)
        return o
    }

    private suspend fun sendIfDue(ctx: Context) {
        // No analytics (local-only decision 7): install sources, "how did you hear" and friend codes are never sent.
        // The answers stay on this phone only; the old visitor id is forgotten.
        val p = prefs(ctx)
        if (p.contains("visitor_id") || p.contains("sent_uid")) p.edit().remove("visitor_id").remove("visitor_done").remove("sent_uid").remove("sent_heard").apply()
        return
    }

    @Suppress("unused")
    private suspend fun sendIfDueRetired(ctx: Context) {
        val p = prefs(ctx)
        // Older installs kept a website visitor ID: it is never sent and is forgotten here.
        if (p.contains("visitor_id") || p.contains("sent_uid")) p.edit().remove("visitor_id").remove("visitor_done").remove("sent_uid").remove("sent_heard").apply()
        val heard = p.getString(K_HEARD, "").orEmpty()
        val tags = parse(p.getString(K_REFERRER, "").orEmpty())
        if (!p.getBoolean(K_INSTALL_COUNTED, false) && (p.getBoolean(K_READ, false) || !WebPayments.viaPlay)) {
            if (post(countBody(tags, heard, install = true, channel = channel()))) p.edit().putBoolean(K_INSTALL_COUNTED, true).putBoolean(K_HEARD_COUNTED, heard.isNotEmpty()).apply()
        } else if (p.getBoolean(K_INSTALL_COUNTED, false) && heard.isNotEmpty() && !p.getBoolean(K_HEARD_COUNTED, false)) {
            if (post(countBody(emptyMap(), heard, install = false, channel = channel()))) p.edit().putBoolean(K_HEARD_COUNTED, true).apply()
        }
        // The friend's code from the link: through the referral program, once, when there is an account.
        val ref = Referral.cleanCode((tags["r"] ?: tags["ref"]).orEmpty())
        if (ref.length >= 4 && !p.getBoolean(K_REF_DONE, false) && com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null) {
            val r = Referral.redeem(ref)
            // Applied or refused for good (own code, already used): settled. Offline: tried again next start.
            if (r.ok || !r.message.startsWith("Couldn't")) p.edit().putBoolean(K_REF_DONE, true).apply()
        }
    }

    private fun channel() = if (WebPayments.viaPlay) "google_play" else "website"

    /** Sent with no sign-in: the count is tied to no one. */
    private fun post(body: JSONObject): Boolean = runCatching {
        val c = URL(URL_ATTRIBUTION).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.connectTimeout = 10_000; c.readTimeout = 10_000; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            c.responseCode in 200..299
        } finally { c.disconnect() }
    }.getOrDefault(false)
}
