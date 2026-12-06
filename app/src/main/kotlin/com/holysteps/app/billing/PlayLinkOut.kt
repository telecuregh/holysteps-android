package com.holysteps.app.billing

import android.app.Activity
import android.content.Context
import android.net.Uri
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingProgramReportingDetailsParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.LaunchExternalLinkParams
import com.android.billingclient.api.PendingPurchasesParams
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

/**
 * Google Play's US external content links program: how the Play build sends buyers to the website checkout.
 * Play shows its own short notice, then opens the link; the token Play gives us is sent with the checkout so the
 * server can report the sale to Google. Outside the US the program isn't available, and the Play build doesn't
 * link out at all (people there can still redeem a license key).
 */
object PlayLinkOut {
    @Volatile private var client: BillingClient? = null
    /** null = not known yet; true = this account and country may be linked out (US). */
    @Volatile var available: Boolean? = null
        private set(v) { field = v; PurchaseRegion.linkOutOpen = v }
    private var activity: WeakReference<Activity>? = null

    fun attach(a: Activity) { activity = WeakReference(a) }

    /** The activity on screen (attached by MainActivity in the Play build), for Play Billing's purchase sheet too. */
    fun currentActivity(): Activity? = activity?.get()?.takeIf { !it.isFinishing }

    fun init(ctx: Context) {
        if (client != null) return
        val c = BillingClient.newBuilder(ctx.applicationContext)
            .setListener { _, _ -> }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableBillingProgram(BillingClient.BillingProgram.EXTERNAL_CONTENT_LINK)
            .build()
        client = c
        runCatching {
            c.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(r: BillingResult) {
                    if (r.responseCode != BillingClient.BillingResponseCode.OK) { available = false; return }
                    // The Play account's country: what Google's payment rules go by (see PurchaseRegion).
                    runCatching {
                        c.getBillingConfigAsync(com.android.billingclient.api.GetBillingConfigParams.newBuilder().build()) { cr, cfg ->
                            if (cr.responseCode == BillingClient.BillingResponseCode.OK) {
                                cfg?.countryCode?.trim()?.uppercase(java.util.Locale.US)?.takeIf { it.length == 2 }?.let { PurchaseRegion.playCountry = it }
                            }
                        }
                    }
                    c.isBillingProgramAvailableAsync(BillingClient.BillingProgram.EXTERNAL_CONTENT_LINK) { res, _ ->
                        available = res.responseCode == BillingClient.BillingResponseCode.OK
                    }
                }
                override fun onBillingServiceDisconnected() { }
            })
        }.onFailure { available = false }
    }

    /** A fresh external transaction token for one link-out, or null. */
    suspend fun token(): String? {
        val c = client ?: return null
        return withTimeoutOrNull(8_000) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    c.createBillingProgramReportingDetailsAsync(
                        BillingProgramReportingDetailsParams.newBuilder().setBillingProgram(BillingClient.BillingProgram.EXTERNAL_CONTENT_LINK).build()
                    ) { r, d -> if (cont.isActive) cont.resume(if (r.responseCode == BillingClient.BillingResponseCode.OK) d?.externalTransactionToken else null) }
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
    }

    /**
     * Shows Play's own notice, then opens [url] inside the app in a Custom Tab (the browser's checkout sheet, with
     * Stripe on holysteps.org), so the buyer comes straight back to HolySteps. Returns false if Play couldn't.
     */
    suspend fun launch(url: String): Boolean {
        val c = client ?: return false
        val a = activity?.get()?.takeIf { !it.isFinishing } ?: return false
        return withTimeoutOrNull(60_000) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    c.launchExternalLink(a, LaunchExternalLinkParams.newBuilder()
                        .setBillingProgram(BillingClient.BillingProgram.EXTERNAL_CONTENT_LINK)
                        .setLinkType(LaunchExternalLinkParams.LinkType.LINK_TO_DIGITAL_CONTENT_OFFER)
                        .setLaunchMode(LaunchExternalLinkParams.LaunchMode.CALLER_WILL_LAUNCH_LINK)
                        .setLinkUri(Uri.parse(url))
                        .build()) { r ->
                            val ok = r.responseCode == BillingClient.BillingResponseCode.OK && openInApp(a, url)
                            if (cont.isActive) cont.resume(ok)
                        }
                }.onFailure { if (cont.isActive) cont.resume(false) }
            }
        } ?: false
    }

    /** Custom Tab first (stays in the app); the plain browser if no Custom Tabs browser is installed. */
    private fun openInApp(a: Activity, url: String): Boolean {
        val uri = Uri.parse(url)
        val tab = runCatching {
            androidx.browser.customtabs.CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(a, uri)
        }.isSuccess
        return tab || runCatching { a.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }.isSuccess
    }
}
