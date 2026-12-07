package com.holysteps.app.billing

import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * How the Google Play build sells plans in the country it is used in.
 *
 * HolySteps deliberately uses Google Play Billing for every digital subscription sold inside the Play build in every
 * country. This removes policy ambiguity around external-offer programs and keeps the purchase flow consistent.
 *
 * Which country, best source first:
 *  1. Play's own answer: the external content links program is available to this user (it is US-only), or the
 *     Play account's country from BillingClient.getBillingConfigAsync. That is the country Google's rules use.
 *  2. The SIM card's country, then the mobile network's country (a travelling phone reports the visited network).
 *  3. The phone's language region (weakest: a US English phone in Ghana says "US"), only when nothing else is known.
 * Play's answer always wins over the phone's own hints. Website and Galaxy builds are not gated here.
 */
object PurchaseRegion {
    /** Play account country (ISO 3166-1 alpha-2, upper case) once Play has answered; null until then. */
    var playCountry by mutableStateOf<String?>(null)
        internal set

    /** true/false once Play has said whether the US link-out program is open to this user; null until then. */
    var linkOutOpen by mutableStateOf<Boolean?>(null)
        internal set

    @Volatile private var deviceCountry: String? = null

    fun init(ctx: Context) {
        if (deviceCountry == null) deviceCountry = fromDevice(ctx)
    }

    /** The best-known country, upper case, or null when nothing at all is known. */
    val country: String? get() = playCountry ?: deviceCountry

    /** True when the phone is (as far as we can tell) in the US. */
    val inUs: Boolean get() = linkOutOpen == true || country == "US"

    /** Play subscriptions always use Google Play Billing, independent of country detection. */
    val playBilling: Boolean get() = true

    /** The Play build can sell plans wherever Google Play returns an active product and base plan. */
    val playSalesOpen: Boolean get() = true

    internal fun fromDevice(ctx: Context): String? {
        val tm = runCatching { ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager }.getOrNull()
        val sim = runCatching { tm?.simCountryIso }.getOrNull()?.trim()?.uppercase(Locale.US)
        if (!sim.isNullOrBlank() && sim.length == 2) return sim
        val net = runCatching { tm?.networkCountryIso }.getOrNull()?.trim()?.uppercase(Locale.US)
        if (!net.isNullOrBlank() && net.length == 2) return net
        return Locale.getDefault().country.uppercase(Locale.US).takeIf { it.length == 2 }
    }
}
