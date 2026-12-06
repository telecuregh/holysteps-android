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
 * Google Play's Payments policy requires Play Billing for digital subscriptions everywhere except the US, where apps
 * may link out to their own website checkout (external content links program, since Oct 29, 2025). So the Play build
 * sells through the website (Stripe) in the US, and through Google Play Billing everywhere else ([playBilling]):
 * the four plans and Complete, monthly or yearly (PlayPlans), in the buyer's own currency. Couple, Family and
 * Church stay on the website. A license key bought elsewhere, or a gift, can still be redeemed anywhere.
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

    /**
     * Play build: true means plans are bought through Google Play Billing here (outside the US); false means the
     * website checkout (the US). Until Play answers, the phone's own hints decide; Play's answer then wins.
     */
    val playBilling: Boolean get() = !inUs

    /** The Play build can sell plans on this phone: the website checkout in the US, Play Billing everywhere else. */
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
