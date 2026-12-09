package com.holysteps.app.logic

import com.holysteps.app.data.WebPayments
import org.junit.Assert.*
import org.junit.Test

/** The Play release must keep every in-app digital subscription inside Google Play Billing. */
class PlayNoFeeTest {
    @Test fun playBuildDoesNotLinkToExternalCheckout() {
        assertFalse("Play subscriptions must not open an external checkout", WebPayments.PLAY_LINK_OUT)
    }

    @Test fun playBuildExplainsGooglePlayBilling() {
        val t = WebPayments.PLAY_HOW_TO_BUY
        assertTrue(t.contains("Google Play"))
        assertFalse(t.contains("holysteps.org"))
        assertFalse(t.contains("http"))
    }
}
