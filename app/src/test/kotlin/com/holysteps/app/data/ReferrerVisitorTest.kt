package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferrerVisitorTest {
    private val id = "hsv_AbCdEfGhIjKlMnOpQr_-12"          // 22 URL-safe characters after "hsv_"
    private val other = "hsv_ZZZZZZZZZZZZZZZZZZZZZZ"

    @Test fun validIdOnly() {
        assertEquals(22, id.removePrefix("hsv_").length)
        assertTrue(ReferrerVisitor.isValid(id))
        assertFalse(ReferrerVisitor.isValid(null))
        assertFalse(ReferrerVisitor.isValid(""))
        assertFalse(ReferrerVisitor.isValid("hsv_short"))
        assertFalse(ReferrerVisitor.isValid(id + "X"))                       // 23 characters
        assertFalse(ReferrerVisitor.isValid(id.dropLast(1)))                 // 21 characters
        assertFalse(ReferrerVisitor.isValid("HSV_" + id.removePrefix("hsv_")))
        assertFalse(ReferrerVisitor.isValid("hsv_AbCdEfGhIjKlMnOpQr+/12"))    // not URL-safe
        assertFalse(ReferrerVisitor.isValid("hsv_AbCdEfGhIjKlMnOpQr.=12"))
        assertFalse(ReferrerVisitor.isValid(" $id"))
        assertFalse(ReferrerVisitor.isValid("$id\n"))
    }

    @Test fun wholeReferrerIsTheId() {
        assertEquals(id, ReferrerVisitor.fromReferrer(id))
    }

    @Test fun idAfterCampaignTags() {
        assertEquals(id, ReferrerVisitor.fromReferrer("utm_source=site&utm_medium=get&hsv=$id"))
        assertEquals(id, ReferrerVisitor.fromReferrer("utm_source=site&$id"))
    }

    @Test fun urlEncodedReferrer() {
        assertEquals(id, ReferrerVisitor.fromReferrer("utm_source%3Dsite%26hsv%3D$id"))
    }

    @Test fun ignoresAnythingElse() {
        assertEquals("", ReferrerVisitor.fromReferrer(null))
        assertEquals("", ReferrerVisitor.fromReferrer(""))
        assertEquals("", ReferrerVisitor.fromReferrer("utm_source=google-play&utm_medium=organic"))
        assertEquals("", ReferrerVisitor.fromReferrer("hsv=hsv_bad"))
        assertEquals("", ReferrerVisitor.fromReferrer("utm_content=$id"))                 // wrong key
        assertEquals("", ReferrerVisitor.fromReferrer("hsv=${id}X"))                      // too long
        assertEquals("", ReferrerVisitor.fromReferrer("x$id"))                            // embedded, not a piece
        assertEquals("", ReferrerVisitor.fromReferrer("hsv=$id<script>"))
        assertEquals("", ReferrerVisitor.fromReferrer("hsv=$id&" + "a".repeat(2100)))     // oversize
        assertEquals("", ReferrerVisitor.fromReferrer("%E0%A4%A"))                        // undecodable
    }

    @Test fun twoDifferentIdsTrustNeither() {
        assertEquals("", ReferrerVisitor.fromReferrer("$id&hsv=$other"))
        assertEquals(id, ReferrerVisitor.fromReferrer("$id&hsv=$id"))                     // same one twice is fine
    }

    @Test fun withoutVisitorStripsEveryForm() {
        assertEquals("utm_source=site&utm_medium=get", ReferrerVisitor.withoutVisitor("utm_source=site&utm_medium=get&hsv=$id"))
        assertEquals("", ReferrerVisitor.withoutVisitor(id))
        assertEquals("utm_source=site", ReferrerVisitor.withoutVisitor("utm_source%3Dsite%26hsv%3D$id"))
        assertEquals("utm_source=site", ReferrerVisitor.withoutVisitor("utm_source=site&hsv=garbage"))
        assertFalse(ReferrerVisitor.withoutVisitor("r=AB12&hsv=$id&utm_source=share").contains("hsv"))
        // Nothing to strip: unchanged.
        assertEquals("utm_source=share&r=AB12", ReferrerVisitor.withoutVisitor("utm_source=share&r=AB12"))
        assertEquals("", ReferrerVisitor.withoutVisitor(null))
    }

    @Test fun attachOnlyOnceOnPlayAndNeverWhenSharingOff() {
        assertTrue(ReferrerVisitor.mayAttach(viaPlay = true, visitorId = id, alreadyHandled = false, sharingExplicitlyOff = false))
        assertFalse(ReferrerVisitor.mayAttach(viaPlay = false, visitorId = id, alreadyHandled = false, sharingExplicitlyOff = false))
        assertFalse(ReferrerVisitor.mayAttach(viaPlay = true, visitorId = id, alreadyHandled = true, sharingExplicitlyOff = false))
        assertFalse(ReferrerVisitor.mayAttach(viaPlay = true, visitorId = id, alreadyHandled = false, sharingExplicitlyOff = true))
        assertFalse(ReferrerVisitor.mayAttach(viaPlay = true, visitorId = "", alreadyHandled = false, sharingExplicitlyOff = false))
        assertFalse(ReferrerVisitor.mayAttach(viaPlay = true, visitorId = "hsv_bad", alreadyHandled = false, sharingExplicitlyOff = false))
    }

    /** Matches the server's VISITOR_RE (funnelCore.ts) on IDs it makes: "hsv_" + base64url of 16 random bytes. */
    @Test fun acceptsServerGeneratedIds() {
        val rnd = java.util.Random(7)
        repeat(200) {
            val b = ByteArray(16).also(rnd::nextBytes)
            val v = "hsv_" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)
            assertTrue(v, ReferrerVisitor.isValid(v))
            assertEquals(v, ReferrerVisitor.fromReferrer("utm_source=site&hsv=$v"))
        }
    }
}
