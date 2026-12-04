package com.holysteps.app.data

/**
 * Any HolySteps scanner can be pointed at the computer's "link your phone" code (holysteps.org/app shows it).
 * Every scanner checks with [classify] first, so a link code always opens the Link screen. It is never opened in a
 * browser, shown as text (it holds the key) or typed into a join field.
 */
object LinkScan {
    sealed interface Kind {
        /** Not a link code: the scanner carries on as before (an invite, a join code...). */
        data object NotLink : Kind
        data class Code(val code: LinkCode) : Kind
        /** A link code from a newer version of HolySteps than this app. */
        data object TooNew : Kind
        /** holysteps.org/link or holysteps://link, but the code after "#" didn't come through whole. */
        data object Damaged : Kind
    }

    const val MSG_TOO_NEW = "This code is from a newer version of HolySteps. Update the app and try again."
    const val MSG_DAMAGED = "That code didn't scan completely. Hold your phone steady over the code on your computer and try again."
    const val MSG_BUSY = "Wait for the current transfer to finish."

    private val ADDRESS = Regex("^([A-Za-z][A-Za-z0-9+.-]*)://([^/?#]*)([^?#]*)(\\?[^#]*)?$")

    fun classify(text: String): Kind {
        val t = text.trim()
        if (t.length > 512) return Kind.NotLink
        val base = t.substringBefore('#')
        val m = ADDRESS.matchEntire(base) ?: return Kind.NotLink
        val host = m.groupValues[2].removePrefix("www.").removePrefix("WWW.")
        if (!LinkCode.isLinkAddress(m.groupValues[1], host, m.groupValues[3])) return Kind.NotLink
        if (!t.contains('#')) return Kind.Damaged
        return when (val r = LinkCode.parseFragment(t.substringAfter('#'))) {
            is LinkCode.Parsed.Ok -> Kind.Code(r.code)
            LinkCode.Parsed.TooNew -> Kind.TooNew
            LinkCode.Parsed.Invalid -> Kind.Damaged
        }
    }

    /** Hands a scanned link code to the Link screen. Returns a message to show, or null when the code was taken. */
    fun take(kind: Kind): String? = when (kind) {
        is Kind.Code -> if (ComputerLink.offer(kind.code)) null else MSG_BUSY
        Kind.TooNew -> MSG_TOO_NEW
        Kind.Damaged -> MSG_DAMAGED
        Kind.NotLink -> null
    }
}
