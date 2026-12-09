package com.holysteps.app.data

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Invite links: what every invite QR code holds, so a phone's own camera opens HolySteps straight to joining
 * (or, without the app, a page with the code and a way to get it). https://holysteps.org/join#c=<code>,
 * plus &t=<kind> for invites whose code has no prefix (safety circle, shared baby log).
 *
 * The code is a secret (anyone with it can join; a shared baby log's and partner coaching's code also holds the
 * encryption key), so it goes after "#": browsers never send that part to a server, so it can't land in server or CDN
 * logs or in a chat app's link preview. Links made before (…/join?c=<code>) are still read.
 */
object InviteLinks {
    const val HOST = "holysteps.org"
    private const val BASE = "https://$HOST/join"
    private const val SCHEME_BASE = "holysteps://join"

    data class Invite(val code: String, val kind: String)

    /** The prefixed codes HolySteps makes, and what each joins. */
    val PREFIXES = setOf("FAITH", "RELAY", "LINK", "CIRCLE", "HABIT", "PAIR", "READ", "CHURCH")
    val KINDS = setOf("safety", "baby")

    private val CODE_RE = Regex("^[A-Za-z0-9-]{6,80}$")

    fun kindOf(code: String): String? = code.substringBefore('-').uppercase().takeIf { '-' in code && it in PREFIXES }

    /** The invite link HolySteps makes: everything after "#" (never in the path or the query). */
    fun url(code: String, kind: String? = null): String {
        val c = code.trim()
        val k = kind?.takeIf { it in KINDS && kindOf(c) == null }
        return "$BASE#c=" + URLEncoder.encode(c, "UTF-8") + (if (k != null) "&t=$k" else "")
    }

    /**
     * Reads an invite from a scanned or tapped address (ours only: https://holysteps.org/join or holysteps://join), in
     * the new form (…/join#c=…) or the old one (…/join?c=…).
     */
    fun parse(text: String): Invite? {
        val t = text.trim()
        val rest = when {
            t.startsWith(BASE, ignoreCase = true) -> t.substring(BASE.length)
            t.startsWith(SCHEME_BASE, ignoreCase = true) -> t.substring(SCHEME_BASE.length)
            else -> return null
        }.removePrefix("/")
        if (rest.isNotEmpty() && rest[0] != '?' && rest[0] != '#') return null   // …/joinx, …/join/other
        val query = if (rest.startsWith("?")) rest.substring(1).substringBefore('#') else ""
        val fragment = rest.substringAfter('#', "")
        return fromParts(query, fragment)
    }

    /** An invite from an address's query and fragment (the fragment's fields win; either may be empty or null). */
    fun fromParts(query: String?, fragment: String?): Invite? {
        val params = params(query.orEmpty()) + params(fragment.orEmpty())
        return validate(params["c"], params["t"])
    }

    fun fromQuery(query: String): Invite? = fromParts(query, null)

    private fun params(s: String): Map<String, String> = s.split('&').mapNotNull { p ->
        val k = p.substringBefore('=', ""); val v = p.substringAfter('=', "")
        if (k.isEmpty()) null else k.lowercase() to runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault("")
    }.toMap()

    fun validate(rawCode: String?, rawKind: String?): Invite? {
        val code = rawCode?.trim().orEmpty()
        if (!CODE_RE.matches(code)) return null
        val kind = kindOf(code) ?: rawKind?.trim()?.lowercase()?.takeIf { it in KINDS } ?: return null
        return Invite(code, kind)
    }

    /** What a scanner should put in a code field: the code inside one of our links, or the scanned text as it was. */
    fun codeFrom(scanned: String): String = parse(scanned)?.code ?: scanned.trim()

    /** The app route that opens the join screen for an invite. */
    fun route(i: Invite): String = "join?c=${URLEncoder.encode(i.code, "UTF-8")}&t=${i.kind}"
}

/** An invite opened from a link for a screen that needs more than one tap (accountability partner, safety circle,
 *  shared baby): the join screen leaves the code here and that screen fills it in once. Kept in memory only. */
object InvitePrefill {
    @Volatile private var pending: InviteLinks.Invite? = null
    fun put(i: InviteLinks.Invite) { pending = i }
    fun peek(kind: String): String? = pending?.takeIf { it.kind == kind }?.code
    fun take(kind: String): String? = peek(kind)?.also { pending = null }
}
