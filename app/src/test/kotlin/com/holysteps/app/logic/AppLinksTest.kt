package com.holysteps.app.logic

import com.holysteps.app.data.AppLinks
import com.holysteps.app.data.InviteLinks
import org.junit.Assert.*
import org.junit.Test

class AppLinksTest {
    @Test fun theWebsitesReturnLinkOpensPlans() {
        assertEquals("pricing", AppLinks.route("holysteps", "open", "/pricing"))
        assertEquals("pricing", AppLinks.route("HOLYSTEPS", "Open", "/pricing"))
    }

    @Test fun nothingElseOpensAnything() {
        assertNull(AppLinks.route("holysteps", "open", "/freedom"))
        assertNull(AppLinks.route("holysteps", "open", "/pricing/../live_room"))
        assertNull(AppLinks.route("holysteps", "evil", "/pricing"))
        assertNull(AppLinks.route("https", "open", "/pricing"))
        assertNull(AppLinks.route(null, null, null))
    }

    @Test fun theWebsiteUsesTheSameAddress() {
        assertEquals("holysteps://open/pricing", AppLinks.AFTER_PAYMENT)
        // The site's "Open HolySteps" button (shown after a plan switches on) moved out of the page into its script,
        // public-site/js/holysteps.js; check whichever of the two are present next to this project.
        val site = java.io.File("../../HolySteps-admin/public-site")
        val files = listOf(java.io.File(site, "holysteps.html"), java.io.File(site, "js/holysteps.js")).filter { it.exists() }
        if (files.isNotEmpty()) assertTrue("the website's return link should be ${AppLinks.AFTER_PAYMENT}",
            files.any { it.readText().contains(AppLinks.AFTER_PAYMENT) })
    }

    @Test fun invitesOpenFromHolyStepsOrgOnly() {
        assertEquals("holysteps.org", InviteLinks.HOST)                       // the site moved to holysteps.org
        assertEquals("join?c=FAITH-ABC123&t=FAITH", AppLinks.route("https", "holysteps.org", "/join", "c=FAITH-ABC123"))
        assertEquals("join?c=FAITH-ABC123&t=FAITH", AppLinks.route("holysteps", "join", "", "c=FAITH-ABC123"))
        assertNull(AppLinks.route("https", "evil.example", "/join", "c=FAITH-ABC123"))
        assertNull(AppLinks.route("https", "holysteps.org", "/join", "c=bad"))
    }
}
