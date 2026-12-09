package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/** The day-6 "Your week" card on Home. */
class WeekRecapOfferTest {
    private val d = 86_400_000L
    private val start = 1_794_430_000_000L
    private val weekEnds = PlanEnds(start + 7 * d, start + 7 * d, start + 7 * d, start + 7 * d)
    private fun user(gender: UserGender = UserGender.FEMALE, ends: PlanEnds = weekEnds, mode: ContentMode = ContentMode.FAITH) =
        UserProfile(gender = gender, trialUsedAt = start, planEnds = ends, contentMode = mode)
    private fun use(day: Int, key: String) = Habits.Use(start + day * d + 3_600_000L, key)

    @Test fun onlyOnTheSixthDayAndOnlyWithoutAPlanOfTheirOwn() {
        assertFalse(WeekRecapOffer.due(user(), start + 4 * d, false))
        assertTrue(WeekRecapOffer.due(user(), start + 5 * d + 1, false))
        assertTrue(WeekRecapOffer.due(user(), start + 6 * d - 1, false))
        assertFalse(WeekRecapOffer.due(user(), start + 6 * d, false))       // day 7
        assertFalse(WeekRecapOffer.due(user(), start + 9 * d, false))       // after the week: nothing
        assertFalse(WeekRecapOffer.due(user(), start + 5 * d + 1, true))    // a seat on a shared plan
        assertFalse(WeekRecapOffer.due(user(ends = weekEnds.with(Plan.FAITH, start + 40 * d)), start + 5 * d + 1, false))  // already bought
        assertFalse(WeekRecapOffer.due(UserProfile(), start + 5 * d + 1, false))  // never had the week
    }

    @Test fun recapsWhatWasUsedAndThePlansThatKeepIt() {
        val uses = listOf(use(0, "route:sleep"), use(1, "route:sleep"), use(2, "route:sleep"), use(1, "play:abc"),
            use(3, "route:coach"), use(4, "route:walk_session"), use(4, "route:trends"), use(-1, "route:music"))
        val o = WeekRecapOffer.build(user(), uses, start + 5 * d + 10)!!
        assertEquals(listOf("sleep", "audio", "coach"), o.used.map { it.key })
        assertEquals(3, o.used.first().days)
        assertEquals("Bible bedtime stories", o.used.first().title)
        assertEquals(listOf(Plan.FAITH, Plan.FITNESS), o.plans)
        assertTrue(o.complete)
        // Free things (walks) and anything before the week aren't counted.
        assertFalse(o.used.any { it.key == "walk_session" || it.key == "music" })
    }

    @Test fun neverOffersAPlanMadeForTheOtherSexAndSaysNothingWhenNothingPaidWasUsed() {
        val m = WeekRecapOffer.build(user(UserGender.MALE), listOf(use(1, "route:skin_journal"), use(2, "route:trends")), start + 5 * d)!!
        assertEquals(listOf(Plan.WELLNESS), m.plans)
        assertFalse(m.complete)
        assertNull(WeekRecapOffer.build(user(), listOf(use(1, "route:walk_session"), use(2, "route:bible_highlights")), start + 5 * d))
        val calm = WeekRecapOffer.build(user(mode = ContentMode.WELLNESS), listOf(use(1, "route:sleep")), start + 5 * d)!!
        assertEquals("Bedtime stories", calm.used.single().title)
        assertEquals("On 2 days", WeekRecapOffer.often(2))
        assertEquals("Once", WeekRecapOffer.often(1))
    }
}
