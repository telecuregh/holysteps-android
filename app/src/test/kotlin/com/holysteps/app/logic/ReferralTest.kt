package com.holysteps.app.logic

import com.holysteps.app.data.Referral
import com.holysteps.app.data.WebStore
import com.holysteps.app.ui.ShareStamp
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The referral card's server answer, codes, share links, and the words the conversion cards may never use. */
class ReferralTest {
    @Test fun readsTheServersReferralAnswer() {
        val json = """{"enabled":true,"code":"AB12CD34","link":"https://holysteps.org/get?r=AB12CD34&utm_source=referral&utm_medium=share",
            "days":30,"cap":5,"rewardsThisMonth":1,"friendsJoined":2,"rewardsPending":1,
            "shareText":"Join me on HolySteps. Use my link and we both get 30 days of Complete: https://holysteps.org/get?r=AB12CD34&utm_source=referral&utm_medium=share"}"""
        val i = Referral.parseInfo(json)!!
        assertTrue(i.enabled); assertEquals("AB12CD34", i.code); assertEquals(30, i.days); assertEquals(2, i.friendsJoined)
        assertTrue(i.shareText.contains(i.link))
        // Never a link to anywhere else, and nothing without a code.
        assertNull(Referral.parseInfo("""{"enabled":true,"code":"AB12CD34","link":"https://evil.example/get"}"""))
        assertNull(Referral.parseInfo("""{"enabled":true,"code":"","link":"https://holysteps.org/get"}"""))
        assertNull(Referral.parseInfo("not json"))
    }

    @Test fun codesAreCleanedLikeTheServer() {
        assertEquals("AB12CD34", Referral.cleanCode(" ab12 cd-34 "))
        assertEquals(16, Referral.cleanCode("A".repeat(40)).length)
    }

    @Test fun sharePicturesCarryTheShortLink() {
        assertEquals("holysteps.org/get?r=AB12CD34EF", ShareStamp.shortLinkFor("AB12CD34EF"))
        assertEquals("holysteps.org/get", ShareStamp.shortLinkFor(""))
    }

    @Test fun churchPriceIsWrittenTheSameEverywhere() {
        assertEquals("\$4.99 a person a month, billed yearly (\$59.88 a person a year)", WebStore.CHURCH_PRICE_LINE)
    }

    private fun src(path: String): String =
        (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()

    @Test fun theFirstWeekIsNeverAnnounced() {
        listOf("ui/screens/FirstWeekCard.kt", "ui/screens/WeekRecapCard.kt", "data/WeekRecapOffer.kt").forEach { f ->
            val shown = Regex("\"([^\"\\\\]|\\\\.)*\"").findAll(src(f)).joinToString("\n") { it.value }.lowercase()
            assertFalse("$f says trial", shown.contains("trial"))
            assertFalse("$f says free week", shown.contains("free week"))
            assertFalse("$f counts down", shown.contains("ends soon") || shown.contains("days left"))
        }
        // The duel picture works for iPhone too.
        assertFalse(src("ui/DuelWinCard.kt").contains("Free on Google Play"))
    }
}
