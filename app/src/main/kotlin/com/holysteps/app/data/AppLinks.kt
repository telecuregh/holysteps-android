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

    /** The smart link every share carries: holysteps.org/get sends each phone to its own store (App Store or Play). */
    const val GET_URL = "https://holysteps.org/get"

    /**
     * The link for one share: GET_URL tagged with the kind of share (verse, duel, year, testimony, invite, ...) and the
     * sharer's ref code, so installs from shares can be counted (POST /api/attribution after install).
     */
    fun shareUrl(content: String): String {
        // Walk shares carry no ref code: one stable code would tie a person's walks together (WalkShareRules).
        val ref = if (WalkShareRules.carriesRef(content)) refCode() else ""
        return "$GET_URL?utm_source=share&utm_content=" + android.net.Uri.encode(content) + if (ref.isNotEmpty()) "&r=$ref" else ""
    }

    /**
     * The sharer's ref code: the first 10 hex characters of SHA-256 over "holysteps-ref:" + the account id. It can't be
     * turned back into the account id; the server, which knows the ids, can match it to credit a referral.
     */
    fun refCode(): String = runCatching {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return ""
        java.security.MessageDigest.getInstance("SHA-256").digest("holysteps-ref:$uid".toByteArray())
            .joinToString("") { "%02x".format(it) }.take(10).uppercase(java.util.Locale.US)
    }.getOrDefault("")

    fun route(scheme: String?, host: String?, path: String?, query: String? = null, fragment: String? = null): String? = when {
        // A youth-group code (https://holysteps.org/join#y=YG-XXXX-XXXX; TEEN-CONTRACT §2.5): content only, the redeem
        // screen asks first. The code is in the fragment, which no server ever sees.
        youthCode(fragment) != null && ((scheme.equals("https", ignoreCase = true) && host.equals(InviteLinks.HOST, ignoreCase = true) && (path == "/join" || path == "/join/")) ||
            (scheme.equals(SCHEME, ignoreCase = true) && host.equals("join", ignoreCase = true))) -> "teen_youth?code=" + youthCode(fragment)
        scheme.equals(SCHEME, ignoreCase = true) && host.equals("open", ignoreCase = true) && path == "/pricing" -> "pricing"
        // Invites: https://holysteps.org/join#c=… (QR codes and shared links; the code after "#" never reaches a server),
        // the older …/join?c=…, or holysteps://join?c=… (the invite page's "Open in HolySteps" button). Only a
        // well-formed code reaches the join screen, which asks first.
        scheme.equals("https", ignoreCase = true) && host.equals(InviteLinks.HOST, ignoreCase = true) && (path == "/join" || path == "/join/") ->
            InviteLinks.fromParts(query, fragment)?.let { InviteLinks.route(it) }
        scheme.equals(SCHEME, ignoreCase = true) && host.equals("join", ignoreCase = true) && (path.isNullOrEmpty() || path == "/") ->
            InviteLinks.fromParts(query, fragment)?.let { InviteLinks.route(it) }
        else -> null
    }

    /** Pure: the youth code in a link's fragment ("y=YG-AB12-CD34"), normalized, or null. */
    fun youthCode(fragment: String?): String? = fragment.orEmpty().split('&').firstOrNull { it.startsWith("y=") }
        ?.removePrefix("y=")?.let { TeenLocal.normalizeYouthCode(runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)) }
}
