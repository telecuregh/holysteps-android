package com.holysteps.app.data

/**
 * Listening to the Bible. Every chapter in every translation can be read aloud by the phone's own voice (in the
 * translation's language). The most-read chapters of the King James Version are also recorded by the HolySteps
 * narrators (Grace and Michael, Kokoro voices), one small voice pack per chapter, downloaded the first time it's
 * played and kept for offline listening.
 */
object BibleAudio {

    /** The translation the narrators recorded. */
    const val RECORDED_TRANSLATION = "KJV"

    /** Chapters recorded by the narrators, in the order people most often open them. */
    val RECORDED: List<Pair<String, Int>> = listOf(
        "Psalms" to 23, "John" to 3, "Psalms" to 91, "Jeremiah" to 29, "Philippians" to 4, "Romans" to 8, "Psalms" to 1,
        "Psalms" to 121, "1 Corinthians" to 13, "Isaiah" to 40, "Proverbs" to 3, "Psalms" to 46, "Matthew" to 6,
        "John" to 14, "Psalms" to 139, "Isaiah" to 53, "Psalms" to 27, "John" to 15, "Romans" to 12, "Psalms" to 51,
        "Psalms" to 103, "Hebrews" to 11, "Luke" to 15,
    )

    private val recordedSet = RECORDED.toSet()

    /** Every chapter of the King James Bible is recorded by Grace (generate_bible_packs.py); the phone's voice is not used for it. */
    @Suppress("UNUSED_PARAMETER")
    fun isRecorded(translation: String, book: String, ch: Int): Boolean = translation in ENGLISH_BIBLES || translation == "RVES" || translation == AncientWritings.ID

    /** Every English Bible in the app is read by Grace. */
    val ENGLISH_BIBLES = setOf("KJV", "ASV", "BBE", "DRC", "WBT", "YLT")

    /** "Psalms", 23 → "bkjv_psalms_23"; "1 Corinthians", 13 → "bkjv_1_corinthians_13". Matches the server's pack names. */
    fun packId(book: String, ch: Int, translation: String = RECORDED_TRANSLATION): String =
        "b" + translation.lowercase() + "_" + book.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') + "_" + ch

    /** The pack for this chapter when the narrators recorded it, else null (the phone's voice reads it). */
    fun packFor(translation: String, book: String, ch: Int): String? =
        if (isRecorded(translation, book, ch)) packId(book, ch, translation) else null

    /**
     * A verse as it should be spoken: brackets some translations use for added words are dropped, dashes inside
     * names ("Ben–oni") become hyphens, and the usual caption rules apply (LORD → Lord, fractions, ellipses).
     */
    fun spoken(verse: String): String =
        spokenText(verse.replace("[", "").replace("]", "").replace(Regex("(?<=\\p{L})[\u2013\u2010](?=\\p{L})"), "-"))

    // ─── Sleep timer ─────────────────────────────────────────────────────────────────────────────

    /** Sleep timer choices: minutes, or -1 for "at the end of this chapter". */
    val SLEEP_CHOICES = listOf(0, 15, 30, 45, 60, -1)

    fun sleepLabel(minutes: Int): String = when (minutes) {
        0 -> "Off"
        -1 -> "End of chapter"
        else -> "$minutes min"
    }

    /** Playback speeds offered (1.0 is the narrator's natural pace). */
    val SPEEDS = listOf(0.75f, 0.9f, 1.0f, 1.15f, 1.3f, 1.5f)

    fun speedLabel(s: Float): String = if (s == 1.0f) "1×" else "${"%.2f".format(java.util.Locale.US, s).trimEnd('0').trimEnd('.')}×"
}
