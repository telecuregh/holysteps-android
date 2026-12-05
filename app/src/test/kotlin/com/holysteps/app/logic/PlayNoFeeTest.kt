package com.holysteps.app.logic

import com.holysteps.app.data.WebPayments
import org.junit.Assert.*
import org.junit.Test

/**
 * The Google Play build links out to the website checkout only through Play's US external content links program
 * (Play's notice first, fee reported with the token). Outside the US it sells through Google Play Billing (PlayPlans).
 */
class PlayNoFeeTest {
    @Test fun playBuildLinksOutThroughPlaysProgram() {
        assertTrue("US Play checkout goes through PlayLinkOut", WebPayments.PLAY_LINK_OUT)
    }

    @Test fun playBuildSaysWhereToBuyAndHowToRedeem() {
        val t = WebPayments.PLAY_HOW_TO_BUY
        assertTrue(t.contains("holysteps.org"))
        assertTrue(t.contains("license key"))
        assertTrue(t.contains("Have a license key or QR code?"))
        assertFalse("Plain words only, never a link", t.contains("http"))
    }
}
