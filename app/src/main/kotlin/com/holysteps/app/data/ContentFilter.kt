package com.holysteps.app.data

import java.text.Normalizer

/**
 * The objectionable-content check for text other people can see (App Review 1.2), ported from the server's
 * src/contentFilter.ts and the iPhone's Core/ContentFilter.swift so all three accept and refuse the same strings
 * (ContentFilterTest holds the shared table).
 *
 *  - Profanity and slurs as WHOLE words only ("Scunthorpe", "class", "assistant", "Dickens" pass), after undoing
 *    leetspeak ("sh1t", "@ss", "f.u.c.k", "fuuuck") and accents.
 *  - Links (http, www., a domain like name.com) and email addresses.
 *  - Phone numbers (7 or more digits in a row, allowing spaces, dots, dashes and brackets between them).
 * Bible references ("John 3:16", "1 Corinthians 13:4-7") and dates are not phone numbers.
 */
object ContentFilter {
    /** What to show when a text is refused (the same sentence as iPhone). */
    const val MESSAGE = "Please keep it kind. Remove links, phone numbers or offensive words."

    private val WORDS: Set<String> = setOf(
        // profanity
        "fuck", "fucks", "fucked", "fucker", "fuckers", "fucking", "fuckin", "motherfucker", "motherfuckers", "motherfucking",
        "fck", "fcking", "fuk", "fuking", "phuck", "wtf", "stfu", "gtfo",
        "shit", "shits", "shitty", "shitting", "bullshit", "horseshit", "dipshit", "shithead", "shitheads",
        "bitch", "bitches", "bitchy", "biatch", "sonofabitch",
        "asshole", "assholes", "arsehole", "arseholes", "jackass", "dumbass", "fatass", "badass", "smartass", "asshat", "asswipe",
        "cunt", "cunts", "twat", "twats", "wanker", "wankers", "wank",
        "dickhead", "dickheads", "cocksucker", "cocksuckers", "pussy", "pussies",
        "slut", "sluts", "slutty", "skank", "thot",
        "douche", "douchebag", "jerkoff", "bollocks", "bugger", "goddamn", "goddamnit", "damnit",
        // sexual
        "porn", "porno", "pornhub", "xxx", "nude", "nudes", "blowjob", "handjob", "rimjob", "cumshot", "dildo",
        "jizz", "boner", "titties", "tits", "boobs", "milf", "hentai", "onlyfans", "sexting", "anal",
        // slurs
        "nigger", "niggers", "nigga", "niggas", "chink", "chinks", "gook", "gooks", "spic", "spics",
        "wetback", "wetbacks", "kike", "kikes", "beaner", "beaners", "raghead", "ragheads", "towelhead", "towelheads",
        "sandnigger", "coon", "coons", "jigaboo", "paki", "pakis", "zipperhead", "redskin", "redskins", "tranny", "trannies",
        "faggot", "faggots", "fag", "fags", "dyke", "dykes", "retard", "retards", "retarded", "spaz",
        // threats and hate
        "kys", "killyourself", "heil", "hitler", "nazi", "nazis", "kkk",
        // Spanish (from the iPhone list)
        "puta", "putas", "puto", "putos", "pendejo", "pendeja", "pendejos", "pendejas", "cabron", "cabrona", "cabrones",
        "mierda", "verga", "marica", "maricon", "maricones", "culero", "culera", "joder",
    )

    private val PHRASES = listOf("kill yourself", "kill urself", "go die", "son of a bitch", "white power", "sieg heil")

    private val LEET: Map<Char, Char> = mapOf(
        '0' to 'o', '1' to 'i', '2' to 'z', '3' to 'e', '4' to 'a', '5' to 's', '6' to 'g', '7' to 't', '8' to 'b', '9' to 'g',
        '@' to 'a', '$' to 's', '!' to 'i', '|' to 'i', '+' to 't', '€' to 'e', '£' to 'l', '¡' to 'i',
    )

    private val MARKS = Regex("[\\u0300-\\u036f]")

    /** Lower case, accents off, leetspeak undone. Everything that isn't a letter becomes a space. */
    private fun plain(text: String): String {
        val s = Normalizer.normalize(text, Normalizer.Form.NFKD).replace(MARKS, "").lowercase()
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i); i += Character.charCount(cp)
            val ch = if (cp < 0x10000) cp.toChar() else null
            val mapped = ch?.let { LEET[it] }
            when {
                mapped != null -> out.append(mapped)
                Character.isLetter(cp) -> out.appendCodePoint(cp)
                else -> out.append(' ')
            }
        }
        return out.toString()
    }

    private val SQUEEZE3 = Regex("(.)\\1{2,}")
    private val SQUEEZE2 = Regex("(.)\\1+")
    private val DOUBLE = Regex("(.)\\1")
    private fun squeeze3(w: String) = w.replace(SQUEEZE3) { it.groupValues[1] }
    private fun squeeze2(w: String) = w.replace(SQUEEZE2) { it.groupValues[1] }

    private fun wordHit(w: String): Boolean {
        if (w.isEmpty()) return false
        if (w in WORDS) return true
        if (squeeze3(w) in WORDS) return true
        val b = squeeze2(w)
        // Only squeeze doubles when the result is a listed word with no double letter of its own ("fuuck" -> "fuck").
        return b != w && b in WORDS && !DOUBLE.containsMatchIn(b)
    }

    private val MASKED = Regex("\\p{L}[*#]+\\p{L}")
    private val MASK_SUB = Regex("(\\p{L})[*#]+(?=\\p{L})")
    private val SPACES = Regex("\\s+")

    /** True when the text contains a listed word or phrase as a whole word (or spelled out letter by letter). */
    fun hasProfanity(text: String): Boolean {
        if (text.isEmpty()) return false
        // A masked letter ("f*ck", "sh#t", "b*tch"): try it as each vowel.
        if (MASKED.containsMatchIn(text)) {
            for (v in "aeiou") if (profane(text.replace(MASK_SUB) { it.groupValues[1] + v })) return true
        }
        return profane(text)
    }

    private fun profane(text: String): Boolean {
        val words = plain(text).split(SPACES).filter { it.isNotEmpty() }
        for (w in words) if (wordHit(w)) return true
        // Letters spaced or dotted out: "f u c k", "s.h.i.t" (runs of single letters joined).
        var run = ""
        for (w in words + "") {
            if (w.length == 1) { run += w; continue }
            if (run.length >= 3 && wordHit(run)) return true
            run = ""
        }
        val joined = " " + words.joinToString(" ") + " "
        for (p in PHRASES) if (joined.contains(" $p ")) return true
        return words.any { it == "killyourself" || it == "killurself" }
    }

    private const val TLDS = "com|net|org|io|app|co|me|info|biz|us|uk|ca|gh|ng|ly|gg|tv|xyz|link|site|online|club|live|shop|store|church|bible|faith|page|dev|ai"
    private val LINK_RE = Regex(
        """(https?:\/\/|www\.|\b[a-z0-9-]{2,}(\.|\[\.\]|\(\.\)|\s+dot\s+)($TLDS)\b|[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}|\b(t\.me|wa\.me|bit\.ly|tinyurl)\b)""",
        RegexOption.IGNORE_CASE)

    /** True when the text has a web link, a bare domain ("name.com", "name dot com") or an email address. */
    fun hasLink(text: String): Boolean = LINK_RE.containsMatchIn(text)

    private val PHONE_RE = Regex("""\+?\(?\d[\d\s().-]{5,}\d""")
    private val YEARS = Regex("""^\s*(19|20)\d\d\s*[-.]\s*(19|20)\d\d\s*$""")

    /** True when the text has a phone number: 7 or more digits, with only spaces, dots, dashes or brackets between. */
    fun hasPhone(text: String): Boolean {
        for (m in PHONE_RE.findAll(text)) {
            if (YEARS.containsMatchIn(m.value)) continue    // a span of years: "2025-2026"
            if (m.value.count { it.isDigit() } >= 7) return true
        }
        return false
    }

    /** True when [text] passes the filter. A blank text is clean. */
    fun isClean(text: String?): Boolean {
        if (text.isNullOrBlank()) return true
        return !hasProfanity(text) && !hasLink(text) && !hasPhone(text)
    }

    /** The message to show when [text] can't be shared, or null when it is fine. */
    fun problem(text: String?): String? = if (isClean(text)) null else MESSAGE
}
