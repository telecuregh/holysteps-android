package com.holysteps.app.teen

import com.holysteps.app.data.TeenProfile
import com.holysteps.app.data.TeenProfile.NoteKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Teen notifications: no engagement pushes, nothing from 10 pm to 6 am (teen-13plus.md §5.2). */
class QuietHoursTest {
    @Test fun quietFromTenToSix() {
        (22..23).forEach { assertTrue("$it", TeenProfile.quietHour(it)) }
        (0..5).forEach { assertTrue("$it", TeenProfile.quietHour(it)) }
        (6..21).forEach { assertFalse("$it", TeenProfile.quietHour(it)) }
    }

    @Test fun teenRules() {
        for (h in 0..23) {
            assertFalse("no engagement push at $h", TeenProfile.mayNotify(true, NoteKind.ENGAGEMENT, h))
            assertEquals("reminder at $h", !TeenProfile.quietHour(h), TeenProfile.mayNotify(true, NoteKind.REMINDER, h))
            assertTrue("an ongoing walk or audio at $h", TeenProfile.mayNotify(true, NoteKind.ONGOING, h))
        }
    }

    @Test fun adultsUnchanged() {
        for (h in 0..23) for (k in NoteKind.entries) assertTrue(TeenProfile.mayNotify(false, k, h))
    }

    @Test fun aReminderTimeMovesOutOfQuietHours() {
        assertEquals(21 * 60 + 30, TeenProfile.reminderMinute(23 * 60))
        assertEquals(21 * 60 + 30, TeenProfile.reminderMinute(22 * 60))
        assertEquals(6 * 60, TeenProfile.reminderMinute(2 * 60))
        assertEquals(7 * 60 + 15, TeenProfile.reminderMinute(7 * 60 + 15))
        assertEquals(21 * 60 + 59, TeenProfile.reminderMinute(21 * 60 + 59))
    }

    /** Every notification the app posts goes through TeenNotify (except the ongoing ones of a walk, audio or an alarm). */
    @Test fun everyNotificationGoesThroughTheRules() {
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val ongoing = setOf("WakeAlarmService.kt", "BibleListening.kt", "MusicPlaybackService.kt", "SanctuaryPlaybackService.kt",
            "WakeAlarm.kt", "WalkForegroundService.kt", "TeenNotify.kt")
        val direct = Regex("""NotificationManagerCompat\.from\([^)]*\)\.notify\(""")
        val bad = File(main, "kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" && it.name !in ongoing }
            .filter { direct.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertTrue("posts without the teen rules: $bad", bad.isEmpty())
        val walk = File(main, "kotlin/com/holysteps/app/data/WalkForegroundService.kt").readText()
        assertEquals("only the walk's own ongoing notification is posted directly", 0, direct.findAll(walk).count())
    }

    /** The daily reminder never says "keep your streak alive" to a teen. */
    @Test fun noStreakLossCopyForTeens() {
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val r = File(main, "kotlin/com/holysteps/app/data/Reminders.kt").readText()
        Regex("""streak >= 2 && daysBetween\(lastPrayer, today\) == 1( && !TeenMode.isTeen)? ->""").findAll(r).forEach {
            assertTrue(it.value, it.value.contains("!TeenMode.isTeen"))
        }
    }
}
