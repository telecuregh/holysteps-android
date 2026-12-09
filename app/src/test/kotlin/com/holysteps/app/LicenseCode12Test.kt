package com.holysteps.app

import com.holysteps.app.data.looksLikeLicenseCode
import com.holysteps.app.data.normalizeLicenseCode
import org.junit.Assert.*
import org.junit.Test

class LicenseCode12Test {
    @Test fun newAndOldKeys() {
        assertEquals("GIFT-ABCD2345EFGH", normalizeLicenseCode("gift abcd 2345 efgh"))
        assertEquals("GIFT-ABCD2345EFGH", normalizeLicenseCode("ABCD2345EFGH"))
        assertEquals("GIFT-ABCD2345", normalizeLicenseCode("giftabcd2345"))
        assertEquals("GIFT-ABCD2345EFGH", normalizeLicenseCode("Your code: GIFT-ABCD2345EFGH. Enjoy"))
        assertTrue(looksLikeLicenseCode("GIFT-ABCD2345EFGH"))
        assertTrue(looksLikeLicenseCode("GIFT-ABCD2345"))
        assertFalse(looksLikeLicenseCode("GIFT-ABCD2345EF"))
    }
}
