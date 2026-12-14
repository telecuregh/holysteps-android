package com.holysteps.app.qa

import com.holysteps.app.data.YearReview
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private fun src(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()

/** Owner, Dec 10 (from the iPhone port): the Year in Review Home card was built but never placed on Home. */
class YearReviewHomeCardTest {
    @Test fun showsFromDecember15ThroughJanuaryNeverForKids() {
        assertFalse(YearReview.showOnHome("2026-12-14", kids = false))
        assertTrue(YearReview.showOnHome("2026-12-15", kids = false))
        assertTrue(YearReview.showOnHome("2026-12-31", kids = false))
        assertTrue(YearReview.showOnHome("2027-01-31", kids = false))
        assertFalse(YearReview.showOnHome("2027-02-01", kids = false))
        assertFalse(YearReview.showOnHome("2026-07-04", kids = false))
        assertFalse(YearReview.showOnHome("2026-12-20", kids = true))
        assertFalse(YearReview.showOnHome("not a day", kids = false))
    }

    @Test fun placedOnHomeWithALineIconNotASparkle() {
        val home = src("ui/screens/HomeScreen.kt")
        assertTrue(home.contains("YearReviewHomeCard(state) { onNavigate(\"year_review\") }"))
        assertTrue(home.contains("YearReview.showOnHome(todayString(), com.holysteps.app.data.KidsMode.active)"))
        val card = src("ui/screens/YearReviewScreen.kt").substringAfter("fun YearReviewHomeCard")
        assertFalse(card.contains("✨"))
        assertTrue(card.contains("Icons.Outlined.CalendarMonth"))
    }
}

