package com.holysteps.app.data

import java.net.URLDecoder

/**
 * The website visitor ID that holysteps.org/get puts in Google Play's install referrer (server: funnelCore.ts
 * withVisitorReferrer), in one of two forms: the whole referrer is "hsv_<id>", or "...&hsv=hsv_<id>" after the
 * campaign tags. <id> is exactly 22 URL-safe characters (16 random bytes, base64url). Anything else is ignored.
 *
 * Pure (no Android) so it is unit-tested. Used by [InstallAttribution]: read once, stored once, sent once with the
 * account's attribution, and never sent if the person turned "Share app activity with HolySteps" off.
 */
object ReferrerVisitor {
    private val ID = Regex("^hsv_[A-Za-z0-9_-]{22}$")
    private const val MAX_REFERRER = 2000

    /** True only for a well-formed visitor ID ("hsv_" + 22 URL-safe characters, nothing around it). */
    fun isValid(v: String?): Boolean = v != null && ID.matches(v)

    /** Play's referrer, URL-decoded once when it came back encoded; null when too long or not decodable. */
    private fun decoded(raw: String?): String? {
        if (raw.isNullOrBlank() || raw.length > MAX_REFERRER) return null
        if (!Regex("%[0-9A-Fa-f]{2}").containsMatchIn(raw)) return raw
        return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrNull()
    }

    /** True for one "&" piece of the referrer that carries a visitor ID (or tries to: any "hsv" key or hsv_ token). */
    private fun isVisitorPiece(piece: String): Boolean {
        val p = piece.trim()
        return p.startsWith("hsv_") || p.substringBefore('=').trim().equals("hsv", ignoreCase = true)
    }

    /** The visitor ID in Play's referrer, or "" when there is none or it is malformed. */
    fun fromReferrer(raw: String?): String {
        val s = decoded(raw) ?: return ""
        val found = s.split('&').mapNotNull { piece ->
            val p = piece.trim()
            when {
                p.contains('=') -> if (p.substringBefore('=') == "hsv") p.substringAfter('=') else null
                else -> p
            }?.takeIf(::isValid)
        }.distinct()
        // Exactly one ID; two different ones means the referrer was tampered with, so neither is trusted.
        return found.singleOrNull().orEmpty()
    }

    /** Play's referrer with every visitor piece removed (sent when the visitor ID must not reach the server). */
    fun withoutVisitor(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        val s = decoded(raw) ?: return ""
        if (!s.contains("hsv", ignoreCase = true)) return raw
        return s.split('&').filterNot(::isVisitorPiece).joinToString("&")
    }

    /**
     * Whether the stored visitor ID goes with this attribution post: Play build only, only once ever (not again for a
     * second account on the same phone), and never after the person explicitly turned app-activity sharing off.
     */
    fun mayAttach(viaPlay: Boolean, visitorId: String?, alreadyHandled: Boolean, sharingExplicitlyOff: Boolean): Boolean =
        viaPlay && isValid(visitorId) && !alreadyHandled && !sharingExplicitlyOff
}
