package com.holysteps.app.data

import java.util.Calendar

// ═══════════════════════════════════════════════════════════════════════════════
// "Your Year with God": a look back at the year from what the phone already keeps (prayer days, steps, answered
// prayers, highlights, the quiz, the Advent calendar), shown from mid-December into January and shareable as a
// picture. Nothing new is collected for it. Pure logic (unit tested).
// ═══════════════════════════════════════════════════════════════════════════════

data class YearStats(
    val year: Int,
    val prayerDays: Int,
    val steps: Long,
    val km: Double,
    val bestStepDay: Pair<String, Int>?,
    val prayersPlanted: Int,
    val prayersAnswered: Int,
    val answeredExample: PrayerRequest?,
    val highlights: Int,
    val verseToKeep: Bible.Highlight?,
    val quizCorrect: Int,
    val quizDays: Int,
    val bibleDays: Int,
    val adventDoors: Int
) {
    /** Enough happened this year to make a review worth showing. */
    val worthShowing: Boolean get() = prayerDays + prayersPlanted + highlights + quizDays > 0 || steps > 10_000
}

object YearReview {
    private const val STRIDE_M = 0.762

    /** Shown from December 15 through January 31 (in January it looks back on the year just ended). */
    fun reviewYear(today: String): Int? {
        val (y, m, d) = today.split("-").map { it.toInt() }
        return when {
            m == 12 && d >= 15 -> y
            m == 1 -> y - 1
            else -> null
        }
    }

    /** Pure: the Home card shows in the same window (Dec 15 to Jan 31, as on iPhone), never in a child's space. */
    fun showOnHome(today: String, kids: Boolean): Boolean = !kids && runCatching { reviewYear(today) }.getOrNull() != null

    private fun yearOfMs(ms: Long): Int = Calendar.getInstance().apply { timeInMillis = ms }.get(Calendar.YEAR)

    fun compute(state: AppState, year: Int): YearStats {
        val inYear = { date: String -> date.startsWith("$year-") }
        val steps = state.stepHistory.filterKeys(inYear)
        val total = steps.values.sumOf { it.toLong() }
        val answered = state.prayerRequests.filter { it.answered && yearOfMs(it.answeredMs) == year }
        val highlights = state.bibleHighlights.filter { yearOfMs(it.atMs) == year }
        val quiz = state.quizLog.filterKeys(inYear)
        return YearStats(
            year = year,
            prayerDays = state.activeDays.count(inYear),
            steps = total,
            km = total * STRIDE_M / 1000.0,
            bestStepDay = steps.maxByOrNull { it.value }?.toPair(),
            prayersPlanted = state.prayerRequests.count { yearOfMs(it.createdMs) == year },
            prayersAnswered = answered.size,
            // The answer with a story to tell, else the latest one.
            answeredExample = answered.filter { it.testimony.isNotBlank() }.maxByOrNull { it.answeredMs } ?: answered.maxByOrNull { it.answeredMs },
            highlights = highlights.count { it.isHighlighted },
            // A verse they kept: one with a note on it, else the latest highlighted.
            verseToKeep = highlights.filter { it.note.isNotBlank() }.maxByOrNull { it.atMs } ?: highlights.maxByOrNull { it.atMs },
            quizCorrect = quiz.values.sum(),
            quizDays = quiz.size,
            bibleDays = (state.bibleReadingDay - 1).coerceAtLeast(0),
            adventDoors = state.seasonDoors.count { it.startsWith("advent_$year:") }
        )
    }
}
