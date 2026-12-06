package com.holysteps.app.ui

import com.holysteps.app.data.InviteLinks
import com.holysteps.app.data.Vault
import com.holysteps.app.ui.screens.ScanInvite
import com.holysteps.app.ui.screens.ScannedCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanInviteTest {
    @Test fun knowsWhereEachCodeGoes() {
        assertEquals(ScannedCode.Invite("join?c=READ-WV97Z6TDA2&t=READ"), ScanInvite.read("read-wv97z6tda2"))
        assertEquals(ScannedCode.Invite("join?c=CHURCH-8YNM3XHR3V&t=CHURCH"), ScanInvite.read(InviteLinks.url("CHURCH-8YNM3XHR3V")))
        assertEquals(ScannedCode.Invite("join?c=ABCD2345&t=safety"), ScanInvite.read(InviteLinks.url("ABCD2345", "safety")))
        assertEquals(ScannedCode.Gift("GIFT-ABCD2345EFGH"), ScanInvite.read("gift-abcd2345efgh"))
        assertTrue(ScanInvite.read("ABCD-2345") is ScannedCode.Unprefixed)
        assertEquals(ScannedCode.Unknown, ScanInvite.read("hello there"))
        val baby = Vault.newFamily().invite
        assertEquals(ScannedCode.Invite("join?c=$baby&t=baby"), ScanInvite.read(Vault.grouped(baby)).let { if (it is ScannedCode.Invite) ScannedCode.Invite(it.route.replace(Vault.grouped(baby).filter { c -> c.isLetterOrDigit() || c == '-' }, baby)) else it })
    }
}
