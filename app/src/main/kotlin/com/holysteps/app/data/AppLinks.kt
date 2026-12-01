package com.holysteps.app.data

/**
 * Addresses that open HolySteps from outside (AndroidManifest.xml's holysteps:// filter). Today there is one: the
 * website's "Open HolySteps" button after a plan switched on, holysteps://open/pricing, and invite links (/join).
 * Anything else opens nothing.
 */
object AppLinks {
    const val SCHEME = "holysteps"
    /** Where people get HolySteps; every shared verse, reflection and invite points here. */
    const val STORE_URL = "https://play.google.com/store/apps/details?id=com.holysteps.app"
    const val AFTER_PAYMENT = "holysteps://open/pricing"

    fun route(scheme: String?, host: String?, path: String?, query: String? = null): String? = when {
        scheme.equals(SCHEME, ignoreCase = true) && host.equals("open", ignoreCase = true) && path == "/pricing" -> "pricing"
        // Invites: https://holysteps.org/join?c=… (QR codes and shared links) or holysteps://join?c=… (the
        // invite page's "Open in HolySteps" button). Only a well-formed code reaches the join screen, which asks first.
        scheme.equals("https", ignoreCase = true) && host.equals(InviteLinks.HOST, ignoreCase = true) && (path == "/join" || path == "/join/") ->
            query?.let { InviteLinks.fromQuery(it) }?.let { InviteLinks.route(it) }
        scheme.equals(SCHEME, ignoreCase = true) && host.equals("join", ignoreCase = true) && (path.isNullOrEmpty() || path == "/") ->
            query?.let { InviteLinks.fromQuery(it) }?.let { InviteLinks.route(it) }
        else -> null
    }
}
