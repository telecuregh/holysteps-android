package com.holysteps.app.cx

import com.holysteps.app.data.FreeWeek
import com.holysteps.app.data.Plan
import com.holysteps.app.data.PlanEnds
import com.holysteps.app.data.PlanReminder
import com.holysteps.app.data.WebStore
import com.holysteps.app.i18n.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

private fun cxSrc(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()
internal fun cxSpanishTable(): String = (File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText()

/** CX quick wins, Dec 10: the free week is named and dated while it runs, and its 3-day reminder really rings, by day. */
class FreeWeekTest {
    private val ny = ZoneId.of("America/New_York")
    private val day = WebStore.DAY_MS
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0, zone: ZoneId = ny) = ZonedDateTime.of(y, mo, d, h, mi, 0, 0, zone).toInstant().toEpochMilli()

    @After fun reset() = I18n.useForTest(null, "en")

    @Test fun badgeSaysFreeWeekAndTheShortDate() {
        val end = at(2026, 12, 17, 15)
        assertEquals("Free week · ends Dec 17", FreeWeek.badge(end, ny, spanish = false))
        assertEquals("Semana gratis · termina el 17 dic.", FreeWeek.badge(end, ny, spanish = true))
        assertEquals("Semana gratis · termina el 9 sept.", FreeWeek.badge(at(2027, 9, 9, 12), ny, spanish = true))
        // The phone's own day: 11 pm on Dec 31 in New York is already Jan 1 in UTC.
        val late = at(2026, 12, 31, 23)
        assertEquals("Free week · ends Dec 31", FreeWeek.badge(late, ny, spanish = false))
        assertEquals("Free week · ends Jan 1", FreeWeek.badge(late, ZoneId.of("UTC"), spanish = false))
        listOf(false, true).forEach { es -> assertFalse(Regex("(?i)trial|prueba|welcome|bienvenida").containsMatchIn(FreeWeek.badge(end, ny, es))) }
    }

    @Test fun longDatesAndTheStartLine() {
        val end = at(2026, 12, 17, 15)   // a Thursday
        assertEquals("Thursday, December 17", FreeWeek.longDate(end, ny, false))
        assertEquals("jueves 17 de diciembre", FreeWeek.longDate(end, ny, true))
        assertEquals("It ends Thursday, December 17. Everything you save stays yours either way. Tap to see what each plan adds.", FreeWeek.endsSoonBody(end, ny, false))
        assertTrue(FreeWeek.endsSoonBody(end, ny, true).startsWith("Termina el jueves 17 de diciembre. Todo lo que guardes sigue siendo tuyo"))
        assertEquals("Your free week is on: everything is open until Thursday, December 17. 🎉", FreeWeek.startedText(end, ny, false))
        assertEquals("Tu semana gratis está activa: todo está abierto hasta el jueves 17 de diciembre. 🎉", FreeWeek.startedText(end, ny, true))
    }

    @Test fun tellsTheFreeWeekFromAPaidPlan() {
        val start = at(2026, 12, 10, 15)
        val end = start + 7 * day
        assertTrue(FreeWeek.isFreeWeekEnd(start, end))
        assertTrue("the server's few minutes of slack", FreeWeek.isFreeWeekEnd(start, end + 60_000L))
        assertFalse(FreeWeek.isFreeWeekEnd(start, end + 30 * day))
        assertFalse(FreeWeek.isFreeWeekEnd(0L, end))
        val all = PlanEnds(end, end, end, end)
        assertEquals(end, FreeWeek.runningEnd(start, all, start + day))
        assertEquals("over", 0L, FreeWeek.runningEnd(start, all, end + 1))
        assertEquals("a plan bought during the week", 0L, FreeWeek.runningEnd(start, all.with(Plan.FITNESS, end + 30 * day), start + day))
        assertEquals("never had one", 0L, FreeWeek.runningEnd(0L, all, start + day))
    }

    @Test fun reminderRingsThreeDaysBeforeAndNeverAtNight() {
        // Started 3 pm Thursday Dec 10, ends 3 pm Thursday Dec 17: the reminder rings 3 pm Monday Dec 14.
        val start = at(2026, 12, 10, 15)
        assertEquals(at(2026, 12, 14, 15), PlanReminder.soonTime(start + 7 * day, start, ny))
        // Started at 11:30 pm: three days before is at night, so it rings at 8 pm that evening (more notice, not less).
        val late = at(2026, 12, 10, 23, 30)
        assertEquals(at(2026, 12, 14, 20), PlanReminder.soonTime(late + 7 * day, late, ny))
        // Started at 6 am: 8 pm the evening before.
        val early = at(2026, 12, 10, 6)
        assertEquals(at(2026, 12, 13, 20), PlanReminder.soonTime(early + 7 * day, early, ny))
        // Whatever hour it started: rings between 8 am and 9 pm, at least 3 days before the end, and after now.
        for (h in 0..23) {
            val s = at(2026, 12, 10, h, 15)
            val e = s + 7 * day
            val t = PlanReminder.soonTime(e, s, ny)!!
            assertFalse("started at $h:15", PlanReminder.quiet(t, ny))
            assertTrue(e - t >= 3 * day)
            assertTrue(t > s)
        }
        // Less than 3 days left: no "3 days" reminder.
        assertNull(PlanReminder.soonTime(start + 2 * day, start, ny))
        // The evening before has already gone by: the next morning, still before the end.
        assertEquals(at(2026, 12, 14, 9), PlanReminder.soonTime(at(2026, 12, 17, 1), at(2026, 12, 13, 21, 30), ny))
    }

    @Test fun endedNoticeWaitsForTheMorning() {
        assertEquals(at(2026, 12, 17, 15, 1), PlanReminder.endedTime(at(2026, 12, 17, 15), ny))
        assertEquals(at(2026, 12, 18, 9), PlanReminder.endedTime(at(2026, 12, 17, 23, 30), ny))
        assertEquals(at(2026, 12, 17, 9), PlanReminder.endedTime(at(2026, 12, 17, 2), ny))
        // Across the spring clock change (2 am Mar 14, 2027 in New York) it is still 9 am on the wall clock.
        assertEquals(at(2027, 3, 14, 9), PlanReminder.endedTime(at(2027, 3, 14, 1, 30), ny))
    }

    @Test fun reminderSaysFreeWeekWithItsDateInBothLanguages() {
        val end = at(2026, 12, 17, 15)
        val (title, body) = PlanReminder.text("soon", PlanReminder.TRIAL, end, ny, spanish = false)
        assertEquals("Your free week ends in 3 days", title)
        assertTrue(body.contains("Thursday, December 17"))
        I18n.useForTest(cxSpanishTable(), "es")
        assertEquals("Tu semana gratis termina en 3 días", I18n.tr(title))
        assertEquals("Tu semana gratis terminó", I18n.tr(FreeWeek.ENDED_TITLE))
        assertTrue(I18n.tr(FreeWeek.ENDED_BODY).startsWith("Ahora usas la app gratis"))
        assertEquals("Semana gratis: los cuatro planes", I18n.tr("Free week: all four plans"))
        val es = PlanReminder.text("soon", PlanReminder.TRIAL, end, ny, spanish = true).second
        assertEquals(es, I18n.tr(es))   // already Spanish: the table leaves it alone
        assertTrue(es.contains("jueves 17 de diciembre"))
    }

    @Test fun theReminderIsWiredToTheFreeWeek() {
        val vm = cxSrc("data/AppViewModel.kt")
        // The free week is recognized with the server's slack (an exact-millisecond match could miss it).
        assertTrue(vm.contains("FreeWeek.isFreeWeekEnd(doc.trialUsedAt, planNext)"))
        assertTrue(vm.contains("PlanReminder.sync(getApplication(), end, name, plans,"))
        assertFalse(vm.contains("welcome week"))
        val pr = cxSrc("data/PlanReminder.kt")
        assertTrue(pr.contains("val soonAt = soonTime(endsAt, now, zone)"))
        assertTrue(pr.contains("JobAlarm.set(app, WORK_ENDED, endedTime(endsAt, zone)"))
        assertTrue(pr.contains("text(kind, prefs.getString(\"plan\", null) ?: \"HolySteps\", endsAt,"))
        // Re-armed after a restart, an update or a clock change.
        assertTrue(cxSrc("data/Reminders.kt").contains("step { PlanReminder.rearm(app) }"))
        // The badge shows in Profile and on the plans screen.
        assertTrue(cxSrc("ui/screens/ProfileScreen.kt").contains("FreeWeekBadge(freeWeekEnd"))
        assertTrue(cxSrc("ui/screens/WebPlansPaywall.kt").contains("FreeWeekBadge(freeWeekEnd)"))
    }
}
