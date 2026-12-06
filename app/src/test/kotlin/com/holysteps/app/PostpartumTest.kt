package com.holysteps.app

import com.holysteps.app.data.HELP_CRISIS
import com.holysteps.app.data.Postpartum
import com.holysteps.app.data.Postpartum.Role
import com.holysteps.app.data.Postpartum.Urgency
import org.junit.Assert.*
import org.junit.Test

class PostpartumTest {
    private fun check(phq: List<Int>, gad: List<Int> = listOf(0, 0), role: Role = Role.MOM, date: String = "2026-11-12") =
        Postpartum.Check(date, role, phq, gad)

    @Test fun bandsFollowPhq9() {
        assertEquals(Postpartum.Level.MINIMAL, Postpartum.level(4))
        assertEquals(Postpartum.Level.MILD, Postpartum.level(5))
        assertEquals(Postpartum.Level.MODERATE, Postpartum.level(10))
        assertEquals(Postpartum.Level.MOD_SEVERE, Postpartum.level(15))
        assertEquals(Postpartum.Level.SEVERE, Postpartum.level(20))
        assertEquals(Postpartum.Level.SEVERE, Postpartum.level(27))
    }

    @Test fun anySelfHarmAnswerIsACrisisWhateverTheScore() {
        val r = Postpartum.result(check(listOf(0, 0, 0, 0, 0, 0, 0, 0, 1)))
        assertEquals(Urgency.CRISIS, r.urgency)
        // The advice points at the reader's own emergency number and a crisis line where they live. This replaced
        // two assertions requiring the US numbers "988" and "911", which NoHotlineNumbersTest now forbids in every
        // script and string — HolySteps is used worldwide. The crisis classification itself is unchanged.
        assertTrue("tells them to call their local emergency number", r.advice.any { "local emergency number" in it })
        assertTrue("points to a crisis line where they live", r.advice.any { "crisis line where you live" in it })
        assertTrue("tells them not to be alone", r.advice.any { "stay with you" in it })
    }

    @Test fun urgencyByScore() {
        assertEquals(Urgency.OK, Postpartum.result(check(List(9) { 0 })).urgency)
        assertEquals(Urgency.WATCH, Postpartum.result(check(listOf(1, 1, 1, 1, 1, 0, 0, 0, 0))).urgency)
        assertEquals(Urgency.THIS_WEEK, Postpartum.result(check(listOf(2, 2, 2, 2, 2, 0, 0, 0, 0))).urgency)
        assertEquals(Urgency.TODAY, Postpartum.result(check(listOf(3, 3, 3, 3, 3, 3, 2, 0, 0))).urgency)
        assertEquals("anxiety alone still points to a doctor", Urgency.THIS_WEEK, Postpartum.result(check(List(9) { 0 }, listOf(2, 1))).urgency)
    }

    @Test fun fathersGetTheirOwnNote() {
        val r = Postpartum.result(check(listOf(2, 2, 2, 2, 2, 0, 0, 0, 0), role = Role.PARTNER))
        assertTrue(r.advice.first().contains("Fathers"))
    }

    @Test fun storageRoundTripsAndRejectsBadRows() {
        val a = check(listOf(0, 1, 2, 3, 0, 1, 2, 3, 0), listOf(1, 2))
        val b = check(List(9) { 1 }, listOf(0, 0), Role.PARTNER, "2026-11-13")
        val raw = Postpartum.serialize(listOf(b, a))
        assertEquals(listOf(a, b), Postpartum.parse(raw))
        assertEquals(listOf(a, b), Postpartum.parse(raw + "|2026-11-14~MOM~0000~00|junk|2026-11-15~NOBODY~000000000~00|2026-11-16~MOM~000000004~00"))
        assertTrue(Postpartum.parse(null).isEmpty())
    }

    @Test fun suggestsANewCheckEveryTwoWeeks() {
        val list = listOf(check(List(9) { 0 }, date = "2026-11-01"))
        assertFalse(Postpartum.dueForCheck(list, Role.MOM, "2026-11-10"))
        assertTrue(Postpartum.dueForCheck(list, Role.MOM, "2026-11-15"))
        assertTrue("each person has their own schedule", Postpartum.dueForCheck(list, Role.PARTNER, "2026-11-10"))
    }

    @Test fun everyRoleHasContent() {
        Role.values().forEach { assertNotNull(Postpartum.VERSES[it]); assertNotNull(Postpartum.PRAYERS[it]) }
        assertEquals(9, Postpartum.PHQ9.size)
        assertEquals(2, Postpartum.GAD2.size)
        // Postpartum help is the worldwide crisis directory, not a US number. This replaced an assertion requiring
        // 1-833-TLC-MAMA, which NoHotlineNumbersTest now forbids by name in every script and string.
        assertTrue(Postpartum.HELP.contains(HELP_CRISIS))
        assertTrue("emergency wording stays country-neutral", Postpartum.EMERGENCY.contains("local emergency number"))
    }
}
