package com.holysteps.app.logic

import com.holysteps.app.data.LinkScan
import com.holysteps.app.data.LinkScan.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** Every scanner sends a computer's link code to the Link screen, never to a browser or a join field. */
class LinkScanTest {
    private val sid = "AbCdEfGhIjKlMnOpQrStUv"   // 22 characters
    private val key = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32) { it.toByte() })
    private val frag = "v=1&s=$sid&k=$key"

    @Test fun theWebsiteCodeAndTheAppAddressAreLinkCodes() {
        for (t in listOf("https://holysteps.org/link#$frag", "https://www.holysteps.org/link#$frag", "holysteps://link#$frag",
                         "  HTTPS://HolySteps.org/link/#$frag ")) {
            val k = LinkScan.classify(t)
            assertTrue(t, k is Kind.Code)
            assertEquals(sid, (k as Kind.Code).code.sid)
        }
    }

    @Test fun aNewerOrBrokenCodeStillNeverReachesAJoinField() {
        assertEquals(Kind.TooNew, LinkScan.classify("https://holysteps.org/link#v=2&s=$sid&k=$key"))
        assertEquals(Kind.Damaged, LinkScan.classify("https://holysteps.org/link#v=1&s=$sid"))
        assertEquals(Kind.Damaged, LinkScan.classify("https://holysteps.org/link"))
    }

    @Test fun invitesAndOtherCodesCarryOnAsBefore() {
        for (t in listOf("ABC123", "https://holysteps.org/join?c=ABC123", "https://example.com/link#$frag",
                         "https://holysteps.org/linkx#$frag", "holysteps://join#$frag", "")) {
            assertEquals(t, Kind.NotLink, LinkScan.classify(t))
        }
    }
}
