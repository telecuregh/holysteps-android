package com.holysteps.app.logic

import com.holysteps.app.data.WebPayments
import org.junit.Assert.*
import org.junit.Test

/** The Google Play build sells nothing through Google and links to no checkout, so Google takes no fee. */
class PlayNoFeeTest {
    @Test fun playBuildOpensNoCheckout() {
        assertFalse("Linking out from the Play build means Google's fee; enroll in its program before turning this on", WebPayments.PLAY_LINK_OUT)
    }

    @Test fun playBuildSaysWhereToBuyAndHowToRedeem() {
        val t = WebPayments.PLAY_HOW_TO_BUY
        assertTrue(t.contains("holysteps.org"))
        assertTrue(t.contains("license key"))
        assertTrue(t.contains("Have a license key or QR code?"))
        assertFalse("Plain words only, never a link", t.contains("http"))
    }
}
