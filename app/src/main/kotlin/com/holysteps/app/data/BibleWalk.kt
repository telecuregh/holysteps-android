package com.holysteps.app.data

/**
 * Walk through the Bible: every kilometer you walk opens the next chapter, Genesis 1 to Revelation 22 (1,189
 * chapters, so 1,189 km). Free, Faith mode only. Your walking opens chapters; reading them is up to you, and the app
 * keeps both counts so you can see whether your reading is keeping pace with your feet.
 *
 * Progress is the steps counted since the day you started (the same steps as everything else), at the app's usual
 * stride. Step history keeps about 400 days, and this walk can take years, so days older than [BANK_AFTER_DAYS] are
 * moved into a running total ("banked") before they would fall out of the history. Pure: tested in BibleWalkTest.
 */
data class BibleBook(val name: String, val chapters: Int, val testament: String)

data class BibleWalkProgress(
    val started: Boolean,
    val km: Double,
    /** Chapters opened by walking (1 km each), 0..TOTAL. */
    val unlocked: Int,
    /** Chapters marked as read (never more than unlocked). */
    val read: Int,
    /** Steps still to walk to open the next chapter (0 when the whole Bible is open). */
    val stepsToNext: Int
) {
    val finished: Boolean get() = unlocked >= BibleWalk.TOTAL
    /** Chapters opened but not yet read. */
    val waiting: Int get() = (unlocked - read).coerceAtLeast(0)
    val fraction: Float get() = unlocked.toFloat() / BibleWalk.TOTAL
}

object BibleWalk {
    const val BANK_AFTER_DAYS = 300

    val BOOKS: List<BibleBook> = listOf(
        "Genesis" to 50, "Exodus" to 40, "Leviticus" to 27, "Numbers" to 36, "Deuteronomy" to 34, "Joshua" to 24,
        "Judges" to 21, "Ruth" to 4, "1 Samuel" to 31, "2 Samuel" to 24, "1 Kings" to 22, "2 Kings" to 25,
        "1 Chronicles" to 29, "2 Chronicles" to 36, "Ezra" to 10, "Nehemiah" to 13, "Esther" to 10, "Job" to 42,
        "Psalms" to 150, "Proverbs" to 31, "Ecclesiastes" to 12, "Song of Solomon" to 8, "Isaiah" to 66, "Jeremiah" to 52,
        "Lamentations" to 5, "Ezekiel" to 48, "Daniel" to 12, "Hosea" to 14, "Joel" to 3, "Amos" to 9, "Obadiah" to 1,
        "Jonah" to 4, "Micah" to 7, "Nahum" to 3, "Habakkuk" to 3, "Zephaniah" to 3, "Haggai" to 2, "Zechariah" to 14,
        "Malachi" to 4
    ).map { (n, c) -> BibleBook(n, c, "Old Testament") } + listOf(
        "Matthew" to 28, "Mark" to 16, "Luke" to 24, "John" to 21, "Acts" to 28, "Romans" to 16, "1 Corinthians" to 16,
        "2 Corinthians" to 13, "Galatians" to 6, "Ephesians" to 6, "Philippians" to 4, "Colossians" to 4,
        "1 Thessalonians" to 5, "2 Thessalonians" to 3, "1 Timothy" to 6, "2 Timothy" to 4, "Titus" to 3, "Philemon" to 1,
        "Hebrews" to 13, "James" to 5, "1 Peter" to 5, "2 Peter" to 3, "1 John" to 5, "2 John" to 1, "3 John" to 1,
        "Jude" to 1, "Revelation" to 22
    ).map { (n, c) -> BibleBook(n, c, "New Testament") }

    val TOTAL: Int = BOOKS.sumOf { it.chapters }

    /** Chapter [n] of the whole Bible (1 = Genesis 1, [TOTAL] = Revelation 22): the book and its chapter. */
    fun chapter(n: Int): Pair<BibleBook, Int> {
        var left = n.coerceIn(1, TOTAL)
        for (b in BOOKS) {
            if (left <= b.chapters) return b to left
            left -= b.chapters
        }
        return BOOKS.last() to BOOKS.last().chapters
    }

    /** "Genesis 12" (Psalms are psalms: "Psalm 23"). */
    fun label(n: Int): String {
        val (b, c) = chapter(n)
        return if (b.name == "Psalms") "Psalm $c" else "${b.name} $c"
    }

    /** Books finished by the first [chapters] chapters. */
    fun booksDone(chapters: Int): Int {
        var left = chapters
        var done = 0
        for (b in BOOKS) {
            if (left < b.chapters) break
            left -= b.chapters
            done++
        }
        return done
    }

    /** Opening a chapter that finishes a book or a section: a moment worth celebrating, or null. */
    fun milestone(chapters: Int): String? {
        if (chapters <= 0) return null
        if (chapters >= TOTAL) return "You walked through the whole Bible, Genesis to Revelation!"
        val (b, c) = chapter(chapters)
        if (c != b.chapters) return null
        return when (b.name) {
            "Deuteronomy" -> "You walked through the Law, Genesis to Deuteronomy!"
            "Malachi" -> "You walked through the whole Old Testament!"
            "John" -> "You walked through all four Gospels!"
            "Psalms" -> "You walked through all 150 Psalms!"
            else -> "You finished ${b.name}!"
        }
    }

    /** A link to read a chapter (the King James Version, on Bible Gateway). */
    fun readUrl(n: Int): String {
        val (b, c) = chapter(n)
        return "https://www.biblegateway.com/passage/?search=${b.name.replace(" ", "+")}+$c&version=KJV"
    }

    /**
     * Where the walk stands. [bank] is the steps already moved out of the history, counted up to (not including)
     * [bankedTo]; days from max(start, bankedTo) to today come from [stepHistory] (today from [todaySteps] if higher).
     */
    fun progress(
        start: String, bankedTo: String, bank: Long, read: Int,
        stepHistory: Map<String, Int>, todaySteps: Int, today: String, strideKm: Double = STEP_LENGTH_KM
    ): BibleWalkProgress {
        if (start.isBlank() || SeasonDates.daysBetween(start, today) < 0) return BibleWalkProgress(false, 0.0, 0, 0, stepsPerChapter(strideKm))
        val from = if (bankedTo.isNotBlank() && bankedTo > start) bankedTo else start
        var steps = bank.coerceAtLeast(0)
        for ((date, n) in stepHistory) if (date >= from && date < today) steps += n.coerceAtLeast(0)
        if (today >= from) steps += maxOf(stepHistory[today] ?: 0, todaySteps).coerceAtLeast(0)
        val km = steps * strideKm
        val unlocked = km.toInt().coerceIn(0, TOTAL)
        val toNext = if (unlocked >= TOTAL) 0 else ((unlocked + 1 - km) / strideKm).toInt().coerceAtLeast(1)
        return BibleWalkProgress(true, km, unlocked, read.coerceIn(0, unlocked), toNext)
    }

    fun stepsPerChapter(strideKm: Double = STEP_LENGTH_KM): Int = (1.0 / strideKm).toInt()

    /**
     * Moves days older than [BANK_AFTER_DAYS] into the bank, so they still count after the history forgets them.
     * Returns the new (bankedTo, bank), or null when there is nothing to move.
     */
    fun rebank(start: String, bankedTo: String, bank: Long, stepHistory: Map<String, Int>, today: String): Pair<String, Long>? {
        if (start.isBlank()) return null
        val cutoff = SeasonDates.plusDays(today, -BANK_AFTER_DAYS)
        val from = if (bankedTo.isNotBlank() && bankedTo > start) bankedTo else start
        if (cutoff <= from) return null
        var add = 0L
        for ((date, n) in stepHistory) if (date >= from && date < cutoff) add += n.coerceAtLeast(0)
        return cutoff to bank.coerceAtLeast(0) + add
    }
}
