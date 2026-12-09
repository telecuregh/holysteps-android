package com.holysteps.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

/**
 * Where installs come from: Google Play's Install Referrer (the utm tags and ref code of the link that led to the
 * install, read once on first launch) and the optional onboarding answer "How did you hear about HolySteps?".
 * Sent once per account to POST https://holysteps.org/api/attribution (signed in), fields platform, source, medium,
 * campaign, content, ref, heardFrom and the raw installReferrer. No health data, no device ids, nothing else.
 *
 * Website visitor (Play build only): when the install came through holysteps.org/get, Play's referrer carries the
 * site's visitor ID ("hsv_<id>", see [ReferrerVisitor]). It is checked strictly, stored once on first launch, and sent
 * as "visitorId" with the first attribution post after the account is created or signed in, then never again (not
 * for a second account either). If the person turned "Share app activity with HolySteps" off, it is never sent, and
 * it is removed from the raw installReferrer too (the server would otherwise find it there). Disclosed in the privacy
 * policy as account attribution.
 */
object InstallAttribution {
    private const val URL_ATTRIBUTION = "https://holysteps.org/api/attribution"
    private const val PREFS = "install_attribution"
    private const val K_READ = "referrer_read"
    private const val K_REFERRER = "referrer"
    private const val K_HEARD = "heard_from"
    private const val K_SENT_UID = "sent_uid"
    private const val K_SENT_HEARD = "sent_heard"
    private const val K_VISITOR = "visitor_id"
    private const val K_VISITOR_DONE = "visitor_done"

    /** The onboarding choices, as (label, key the server keeps). */
    val HEARD_FROM: List<Pair<String, String>> = listOf(
        "Friend or family" to "friend", "Church" to "church", "Instagram" to "instagram", "TikTok" to "tiktok",
        "YouTube" to "youtube", "Facebook" to "facebook", "App or Play store search" to "app_store", "Other" to "other",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** On every app start: reads Play's referrer the first time, then sends when signed in and not yet sent. */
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
        if (!raw.isNullOrBlank()) p.edit().putString(K_REFERRER, raw.take(1000)).apply()
        storeVisitorOnce(ctx)
    }

    /** Keeps the website visitor ID from the stored referrer, once (also for an install that read it before 1.4.390). */
    private fun storeVisitorOnce(ctx: Context) {
        val p = prefs(ctx)
        if (p.contains(K_VISITOR) || !WebPayments.viaPlay) return
        val referrer = p.getString(K_REFERRER, null) ?: return
        p.edit().putString(K_VISITOR, ReferrerVisitor.fromReferrer(referrer)).apply()
    }

    /** Pure: the tags inside Play's referrer string ("utm_source=share&utm_content=verse&r=AB12..."). */
    fun parse(referrer: String?): Map<String, String> {
        if (referrer.isNullOrBlank()) return emptyMap()
        return referrer.split('&').mapNotNull { kv ->
            val i = kv.indexOf('='); if (i <= 0) null
            else kv.substring(0, i) to runCatching { Uri.decode(kv.substring(i + 1)) }.getOrDefault(kv.substring(i + 1))
        }.toMap()
    }

    private suspend fun sendIfDue(ctx: Context) {
        val p = prefs(ctx)
        val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser ?: return
        val heard = p.getString(K_HEARD, "").orEmpty()
        val sentFor = p.getString(K_SENT_UID, "").orEmpty()
        if (sentFor == user.uid && (heard.isEmpty() || p.getBoolean(K_SENT_HEARD, false))) return
        storeVisitorOnce(ctx)
        val visitor = p.getString(K_VISITOR, "").orEmpty()
        val visitorDone = p.getBoolean(K_VISITOR_DONE, false)
        val sharingOff = AppTelemetry.shareExplicitlyOff(ctx)
        val attach = ReferrerVisitor.mayAttach(WebPayments.viaPlay, visitor, visitorDone, sharingOff)
        val rawReferrer = p.getString(K_REFERRER, "").orEmpty()
        // The visitor ID goes only in "visitorId" and only when allowed; never through the raw referrer.
        val referrer = ReferrerVisitor.withoutVisitor(rawReferrer)
        val tags = parse(referrer)
        val token = runCatching { user.getIdToken(false).await().token }.getOrNull() ?: return
        val body = JSONObject()
            .put("platform", "android")
            .put("source", tags["utm_source"].orEmpty()).put("medium", tags["utm_medium"].orEmpty())
            .put("campaign", tags["utm_campaign"].orEmpty()).put("content", tags["utm_content"].orEmpty())
            .put("ref", (tags["r"] ?: tags["ref"]).orEmpty())
            .put("heardFrom", heard)
            .put("installReferrer", referrer)
        if (attach) body.put("visitorId", visitor)
        val ok = runCatching {
            val c = URL(URL_ATTRIBUTION).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"; c.connectTimeout = 10_000; c.readTimeout = 10_000; c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setRequestProperty("Authorization", "Bearer $token")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                c.responseCode in 200..299
            } finally { c.disconnect() }
        }.getOrDefault(false)
        if (ok) p.edit().putString(K_SENT_UID, user.uid).putBoolean(K_SENT_HEARD, heard.isNotEmpty())
            // Sent, or held back because sharing is off: either way it is settled and never sent later.
            .putBoolean(K_VISITOR_DONE, visitorDone || visitor.isNotEmpty()).apply()
    }
}
