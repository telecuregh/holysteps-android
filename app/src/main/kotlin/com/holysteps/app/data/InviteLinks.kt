package com.holysteps.app.data

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Invite links: what every invite QR code holds, so a phone's own camera opens HolySteps straight to joining
 * (or, without the app, a page with the code and a way to get it). https://holysteps.org/join?c=<code>,
 * plus &t=<kind> for invites whose code has no prefix (safety circle, shared baby log).
 */
object InviteLinks {
    const val HOST = "holysteps.org"
    private const val BASE = "https://$HOST/join"

    data class Invite(val code: String, val kind: String)

    /** The prefixed codes HolySteps makes, and what each joins. */
    val PREFIXES = setOf("FAITH", "RELAY", "LINK", "CIRCLE", "HABIT", "PAIR", "READ", "CHURCH")
    val KINDS = setOf("safety", "baby")

    private val CODE_RE = Regex("^[A-Za-z0-9-]{6,80}$")

    fun kindOf(code: String): String? = code.substringBefore('-').uppercase().takeIf { '-' in code && it in PREFIXES }

    fun url(code: String, kind: String? = null): String {
        val c = code.trim()
        val k = kind?.takeIf { it in KINDS && kindOf(c) == null }
        return "$BASE?c=" + URLEncoder.encode(c, "UTF-8") + (if (k != null) "&t=$k" else "")
    }

    /** Reads an invite from a scanned or tapped address (ours only: https://holysteps.org/join or holysteps://join). */
    fun parse(text: String): Invite? {
        val t = text.trim()
        val rest = when {
            t.startsWith("$BASE?", ignoreCase = true) || t.startsWith("$BASE/?", ignoreCase = true) -> t.substringAfter('?')
            t.startsWith("holysteps://join?", ignoreCase = true) -> t.substringAfter('?')
            else -> return null
        }
        return fromQuery(rest.substringBefore('#'))
    }

    fun fromQuery(query: String): Invite? {
        val params = query.split('&').mapNotNull { p ->
            val k = p.substringBefore('=', ""); val v = p.substringAfter('=', "")
            if (k.isEmpty()) null else k.lowercase() to runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault("")
        }.toMap()
        return validate(params["c"], params["t"])
    }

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
