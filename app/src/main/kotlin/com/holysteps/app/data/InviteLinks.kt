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

    /**
     * The invite link HolySteps makes: everything after "#" (never in the path or the query). A sealed group's invite
     * (CODE-SECRET, 1.4.392) becomes #c=CODE&k=SECRET, the shape iPhone reads too (CONTRACT.md 2.3).
     */
    fun url(code: String, kind: String? = null, ft: String = ""): String = baseUrl(code, kind) + FaithFamily.ftTail(ft)

    /**
     * Which Faith Family invite this is (TREE-CONTRACT §3.1), or null when its link never carries `ft`: a sealed group
     * ("group"), partner coaching or an accountability partner ("pair"), or a Walk Safety circle ("safety").
     */
    fun viaFor(code: String, kind: String? = null): String? {
        val c = code.trim()
        return when {
            kind == "safety" && safetyParts(c) != null -> "safety"
            sealedParts(c) != null && kindOf(c) == "PAIR" -> "pair"
            sealedParts(c) != null -> "group"
            else -> null
        }
    }

    private fun baseUrl(code: String, kind: String?): String {
        val c = code.trim()
        val k = kind?.takeIf { it in KINDS && kindOf(c) == null }
        val sealed = sealedParts(c)
        if (sealed != null) return "$BASE#c=" + URLEncoder.encode(sealed.first, "UTF-8") + "&k=" + sealed.second
        // A safety circle's invite with its key (CODE-SECRET[-KID]): c=CODE&t=safety&k=SECRET[&e=KID], as iPhone makes it.
        if (k == "safety") safetyParts(c)?.let { (code, secret, kid) ->
            return "$BASE#c=$code&t=safety&k=$secret" + (if (kid > 0) "&e=$kid" else "")
        }
        return "$BASE#c=" + URLEncoder.encode(c, "UTF-8") + (if (k != null) "&t=$k" else "")
    }

    /** CODE-SECRET (a prefixed code with a 16-character secret after it) split in two, or null. */
    fun sealedParts(c: String): Pair<String, String>? {
        val m = Regex("^([A-Z]+-[A-Z2-9]{10})-([A-Z2-9]{${PairCrypto.SECRET_CHARS}}|[A-Z2-9]{26})$").find(c.trim().uppercase()) ?: return null
        return m.groupValues[1] to m.groupValues[2]
    }

    /** A safety invite typed as CODE-SECRET[-KID] (8-character server code, 16-character circle key, epoch), or null. */
    fun safetyParts(c: String): Triple<String, String, Int>? {
        val m = Regex("^([A-HJ-NP-Z2-9]{4})-?([A-HJ-NP-Z2-9]{4})-([A-Z2-9]{${PairCrypto.SECRET_CHARS}})(?:-(\\d{1,4}))?$").find(c.trim().uppercase()) ?: return null
        return Triple(m.groupValues[1] + m.groupValues[2], m.groupValues[3], m.groupValues[4].toIntOrNull() ?: 0)
    }

    /** A sealed group's invite from a link: the code, the secret (k), the group id (g) and key epoch (e), when present. */
    data class Sealed(val code: String, val secret: String, val gid: String?, val epoch: Int?)

    fun parseSealed(text: String): Sealed? {
        val t = text.trim()
        val rest = when {
            t.startsWith(BASE, ignoreCase = true) -> t.substring(BASE.length)
            t.startsWith(SCHEME_BASE, ignoreCase = true) -> t.substring(SCHEME_BASE.length)
            else -> return null
        }.removePrefix("/")
        val query = if (rest.startsWith("?")) rest.substring(1).substringBefore('#') else ""
        val p = params(query) + params(rest.substringAfter('#', ""))
        val code = p["c"]?.trim()?.uppercase()?.takeIf { CODE_RE.matches(it) } ?: return null
        val secret = p["k"]?.trim()?.uppercase().orEmpty()
        return Sealed(code, secret, p["g"]?.takeIf { Regex("^[A-Za-z0-9]{20}$").matches(it) }, p["e"]?.toIntOrNull())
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

    /** An invite from an address's query and fragment (the fragment's fields win; either may be empty or null). A
     *  sealed group's key (k) is put back after the code, as CODE-SECRET, which every join screen takes. */
    fun fromParts(query: String?, fragment: String?): Invite? {
        val params = params(query.orEmpty()) + params(fragment.orEmpty())
        val k = params["k"]?.trim()?.uppercase()?.takeIf { Regex("^[A-Z2-9]{${PairCrypto.SECRET_CHARS}}$").matches(it) }
        // A safety key's epoch (e=, after a rotation) stays with it as "-KID", which the safety join screen reads.
        val e = params["e"]?.toIntOrNull()?.takeIf { it in 1..9999 && params["t"]?.lowercase() == "safety" }
        val c = params["c"]?.let { if (k != null && sealedParts(it) == null) "${it.trim()}-$k" + (if (e != null) "-$e" else "") else it }
        return validate(c, params["t"])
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
