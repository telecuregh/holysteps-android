package com.holysteps.app

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class WholeYouTest {
    private fun days(n: Int) = (n - 1 downTo 0).map { shiftDate("2026-11-14", -it) }

    @Test fun findsARealLinkAndIgnoresNoise() {
        val rnd = java.util.Random(7)
        val rows = days(60).mapIndexed { i, d ->
            val walked = i % 2 == 0
            // Sleep is better after a morning walk (the night ending next day), mood is random.
            WholeYou.Row(date = d, steps = 4000 + rnd.nextInt(6000), morningWalk = walked,
                mood = 1 + rnd.nextInt(5), energy = 1 + rnd.nextInt(5),
                sleepMin = if (i > 0 && (i - 1) % 2 == 0) 450 + rnd.nextInt(30) else 380 + rnd.nextInt(30))
        }
        val f = WholeYou.findings(rows, faith = true)
        assertTrue(f.map { it.id }.toString(), f.any { it.id == "morning_sleep" && it.lever })
        assertFalse(f.map { it.id }.toString(), f.any { it.id == "workout_mood" || it.id == "prayed_mood" })
    }

    @Test fun needsEnoughDays() {
        val rows = days(10).map { WholeYou.Row(date = it, morningWalk = true, sleepMin = 480) }
        assertTrue(WholeYou.findings(rows, true).isEmpty())
    }

    @Test fun oneOddStretchIsNotAPattern() {
        // A link only in the first half of the history, reversed in the second: rejected.
        val rows = days(60).mapIndexed { i, d ->
            val walked = i % 2 == 0
            val good = if (i < 30) walked else !walked
            WholeYou.Row(date = d, steps = 5000, morningWalk = walked, mood = if (good) 5 else 2)
        }
        assertFalse(WholeYou.findings(rows, true).any { it.id.startsWith("morning") })
    }
}
