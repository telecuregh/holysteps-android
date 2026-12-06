package com.holysteps.app.data

// ═══════════════════════════════════════════════════════════════════════════════
// Daily surprise: finish the day's three habits (prayer, the Bible, the step goal — or, in wellness, a practice,
// a reflection and the step goal) and a gift box opens with one of a few small rewards. Free, never sold. The gift
// is decided by the day and the account, so closing and reopening the app can't reroll it. Pure logic (unit tested).
// ═══════════════════════════════════════════════════════════════════════════════

object DailySurprise {
    enum class Kind { POINTS, VERSE, SERMON, SHIELD }

    /** [ref] is the verse id for VERSE, the sermon id for SERMON; [points] is set for POINTS. */
    data class Gift(val kind: Kind, val points: Int = 0, val ref: String = "") {
        fun encode(): String = "${kind.name}|$points|$ref"
        companion object {
            fun decode(s: String): Gift? = runCatching {
                val p = s.split("|", limit = 3)
                Gift(Kind.valueOf(p[0]), p[1].toInt(), p.getOrElse(2) { "" })
            }.getOrNull()
        }
    }

    data class Progress(val first: Boolean, val second: Boolean, val steps: Boolean) {
        val done: Int get() = listOf(first, second, steps).count { it }
        val ready: Boolean get() = done == 3
    }

    fun progress(state: AppState): Progress {
        val faith = state.user.contentMode.isFaith
        val prayed = state.prayerDone.any { it }
        val second = if (faith) state.bibleReadToday || state.devotionalReadToday
            else state.coachWordDoneToday || state.devotionalReadToday || state.audioSessionCompleted.isNotEmpty()
        // Same target Home shows: on a gentle day that is the lower number, not the full goal.
        val target = runCatching { state.todayStepTarget() }.getOrDefault(state.user.stepGoal)
        // A rest day (target 0) counts as done, so the surprise can still open.
        return Progress(prayed, second, target <= 0 || state.todaySteps >= target)
    }

    /** A number from 0 until 100 that is the same all day for this account. */
    fun roll(seed: String): Int {
        var h = 1125899906842597L
        seed.forEach { h = 31 * h + it.code }
        h = h xor (h ushr 29); h *= -0x40a7b892e31b1a47L; h = h xor (h ushr 32)
        return ((h % 100) + 100).toInt() % 100
    }

    /**
     * Today's gift. Points 45% (15, 25 or a rare 50), a verse to keep 25%, a sermon to hear 22%, a Streak Shield 8%.
     * Wellness mode has no verse or sermon gifts; those rolls become points.
     */
    fun pick(seed: String, faith: Boolean, verseIds: List<String>, sermonIds: List<String>): Gift {
        val r = roll(seed)
        val second = roll(seed + "#2")
        fun points() = Gift(Kind.POINTS, points = when { second < 60 -> 15; second < 90 -> 25; else -> 50 })
        return when {
            r < 45 -> points()
            r < 70 -> if (faith && verseIds.isNotEmpty()) Gift(Kind.VERSE, ref = verseIds[second % verseIds.size]) else points()
            r < 92 -> if (faith && sermonIds.isNotEmpty()) Gift(Kind.SERMON, ref = sermonIds[second % sermonIds.size]) else points()
            else -> Gift(Kind.SHIELD)
        }
    }
}
