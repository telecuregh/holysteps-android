package com.holysteps.app.data

import java.util.Locale

// A license key looks like GIFT-ABCD2345EFGH: "GIFT-" plus 12 characters (8 for keys made before November 2026;
// the alphabet has no 0/O/1/I).
private val LICENSE_IN_TEXT = Regex("GIFT[-_\\s]?([A-Z0-9]{12}|[A-Z0-9]{8})(?![A-Z0-9])")
private val LICENSE_SHAPE = Regex("^GIFT-(?:[A-Z0-9]{8}|[A-Z0-9]{12})$")

/**
 * Turns whatever the person typed or the camera scanned into a key: upper-case, spaces and dashes forgiven
 * ("gift abcd2345", "GIFTABCD2345"), the key pulled out of a link or a sentence that contains it, and a bare
 * 8-character key given its "GIFT-" prefix. Anything else is returned upper-cased and trimmed so the server check
 * reports "doesn't look right" instead of this guessing.
 */
fun normalizeLicenseCode(raw: String): String {
    val up = raw.trim().uppercase(Locale.US)
    LICENSE_IN_TEXT.find(up)?.let { return "GIFT-${it.groupValues[1]}" }
    val compact = up.filter { it.isLetterOrDigit() }
    return when {
        compact.length == 8 || compact.length == 12 -> "GIFT-$compact"
        compact.startsWith("GIFT") && (compact.length == 12 || compact.length == 16) -> "GIFT-${compact.drop(4)}"
        else -> up
    }
}

/** True when [code] (already normalized) has the exact shape of a license key. */
fun looksLikeLicenseCode(code: String): Boolean = LICENSE_SHAPE.matches(code)
