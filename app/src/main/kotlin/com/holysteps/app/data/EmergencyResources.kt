package com.holysteps.app.data

/**
 * The only client file allowed to contain emergency/crisis numbers. Entries are limited to the reviewed offline
 * registry; an unknown country never receives a guessed number and opens an empty dialer.
 */

/** Network country first (important while travelling), then SIM country, then the phone's region. */
fun phoneCountryIso(ctx: android.content.Context): String {
    val tm = ctx.getSystemService(android.content.Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
    return listOfNotNull(runCatching { tm?.networkCountryIso }.getOrNull(), runCatching { tm?.simCountryIso }.getOrNull(), java.util.Locale.getDefault().country)
        .firstOrNull { it.length == 2 } ?: ""
}

object CrisisLine {
    const val DIRECTORY = "https://findahelpline.com"
    const val MESSAGE = "If you're thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live."
    const val CALL = "Call emergency services"

    data class Contact(val country: String, val emergencyNumber: String, val emergencyLabel: String, val crisisName: String = "", val crisisNumber: String = "")
    private val reviewed = mapOf(
        "US" to Contact("United States", "911", "Emergency services", "988 Suicide & Crisis Lifeline", "988"),
        "CA" to Contact("Canada", "911", "Emergency services", "9-8-8: Suicide Crisis Helpline", "988"),
        "GH" to Contact("Ghana", "112", "National emergency / ambulance"),
        "GB" to Contact("United Kingdom", "999", "Emergency services", "Samaritans", "116123"),
        "AU" to Contact("Australia", "000", "Emergency services", "Lifeline Australia", "131114"),
    )

    fun contact(ctx: android.content.Context): Contact? = reviewed[phoneCountryIso(ctx).uppercase(java.util.Locale.ROOT).let { if (it == "UK") "GB" else it }]
    fun callLabel(ctx: android.content.Context): String = contact(ctx)?.let { "Call ${it.emergencyNumber} — ${it.emergencyLabel}" } ?: CALL
    fun supportText(ctx: android.content.Context): String = contact(ctx)?.let {
        if (it.crisisNumber.isNotEmpty()) "${it.crisisName}: call ${it.crisisNumber}." else "In ${it.country}, call ${it.emergencyNumber} if you may not be safe."
    } ?: "Use the country directory below to find a verified crisis service where you live."
    fun message(ctx: android.content.Context): String = contact(ctx)?.let {
        "If you might act on thoughts of suicide or harm, call ${it.emergencyNumber} (${it.emergencyLabel}) now, or go to the nearest emergency department. ${supportText(ctx)} Reach someone you trust and ask them to stay with you."
    } ?: MESSAGE

    fun dialer(ctx: android.content.Context): android.content.Intent = android.content.Intent(
        android.content.Intent.ACTION_DIAL,
        contact(ctx)?.emergencyNumber?.let { android.net.Uri.parse("tel:$it") }
    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openDialer(ctx: android.content.Context) { runCatching { ctx.startActivity(dialer(ctx)) } }
}
