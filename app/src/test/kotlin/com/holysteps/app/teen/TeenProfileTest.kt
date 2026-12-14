package com.holysteps.app.teen

import com.holysteps.app.data.AppLinks
import com.holysteps.app.data.FeatureSearch
import com.holysteps.app.data.TeenProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Teen Mode's content profile (teen-13plus.md §4A): every screen in the app is either open to teens or hidden, and
 * every hidden one is unreachable for a teen by navigation, deep link, notification route or search.
 */
class TeenProfileTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun src(path: String) = File(main(), "kotlin/com/holysteps/app/$path").readText()

    /** Every route the NavHost knows: its composable("…") routes and the Screen objects' routes. */
    private fun allRoutes(): Set<String> {
        val nav = src("navigation/Navigation.kt")
        val composables = Regex("""composable\(\s*"([^"]+)"""").findAll(nav).map { it.groupValues[1] }
        val screens = Regex("""Screen\("([^"]+)",""").findAll(nav).map { it.groupValues[1] }
        return (composables + screens).toSet()
    }

    @Test fun everyRouteIsEitherOpenOrHiddenOnPurpose() {
        val routes = allRoutes()
        assertTrue("found the routes", routes.size > 100)
        val unknown = routes.map { TeenProfile.base(it) }.filter { it !in TeenProfile.OPEN && it !in TeenProfile.HIDDEN }
        assertTrue("routes Teen Mode hasn't decided on: $unknown", unknown.isEmpty())
        val both = TeenProfile.OPEN.intersect(TeenProfile.HIDDEN.keys)
        assertTrue("open and hidden at once: $both", both.isEmpty())
    }

    @Test fun everyHiddenScreenIsUnreachable() {
        for (r in allRoutes()) {
            val b = TeenProfile.base(r)
            if (b in TeenProfile.HIDDEN) {
                assertTrue("$r must be blocked", TeenProfile.blocks(r))
                // Filled-in forms of the route too (as a link or notification carries them).
                assertTrue("$r filled in", TeenProfile.blocks(r.replace(Regex("""\{[^}]+\}"""), "x1")))
                val to = TeenProfile.replacement(r)
                assertFalse("$r opens $to, which must be open to teens", TeenProfile.blocks(to))
                assertFalse("$r opens $to for boys", TeenProfile.blocks(TeenProfile.replacement(r, female = false)))
            }
        }
    }

    @Test fun theSection4AScreensAreAllHidden() {
        val mustHide = listOf(
            "vitality", "cycle", "cycle_log", "temperature", "preg_tools", "new_parents", "baby", "np_sessions", "partner_coaching",
            "her_cycle", "freedom_partner", "mens_health", "men_care", "women_care", "mind/men", "men_mood", "calm_check",
            "numbers", "fasting", "pricing", "chat", "coach", "challenges", "leagues", "faith_leagues", "duels", "family_relay",
            "cycle_circles", "habit_circles", "testimony_wall", "live_room?ct=x&cid=y&rid=z", "reading_together/abc123",
            "church/abc123", "safety", "kids", "kids_mode/k1", "account", "backup", "join?c=ABC&t=family",
        )
        mustHide.forEach { assertTrue("$it is hidden in Teen Mode", TeenProfile.blocks(it)) }
    }

    @Test fun teenScreensAndSafeOnesStayOpen() {
        listOf("home", "faith", "walk", "profile", "bible?book=John&ch=3", "prayer_list", "sleep", "walk_live?go=1",
            "walk_summary/w123", "teen_mode", "teen_cycle", "teen_body", "teen_pack/grace_for_teens", "teen_item/phone_fast/d1",
            "teen_youth?code=YG-AB12-CD34", "teen_plans", "teen_family", "teen_walk_pray", "teen_phone_fast", "teen_seasons",
            "program/walk_pray_21", "legal/privacy").forEach { assertFalse("$it stays open", TeenProfile.blocks(it)) }
    }

    @Test fun teen_profile_route_duel_challenge_is_hidden_and_duels_stays_hidden() {
        // Owner decision: shareable Scripture Duel challenges are not for 13-17 in this version (contract section 12 fallback).
        assertTrue(TeenProfile.blocks("duel_challenge")); assertTrue(TeenProfile.blocks("duel_challenge?code=K7M2QX9HTW4P"))
        assertTrue(TeenProfile.blocks("duels"))
        assertTrue("duel_challenge" in TeenProfile.HIDDEN && "duel_challenge" !in TeenProfile.OPEN)
        assertEquals("teen_mode", TeenProfile.replacement("duel_challenge?code=K7M2QX9HTW4P"))
    }

    @Test fun anUnknownRouteIsHiddenUntilReviewed() {
        assertTrue(TeenProfile.blocks("some_new_adult_screen"))
    }

    @Test fun adultProgramsAndSessionsAreHidden() {
        assertTrue(TeenProfile.blocks("program/gentle_return_14"))
        assertTrue(TeenProfile.blocks("program/peace_in_change_21"))
        assertTrue(TeenProfile.blocks("sanctuary/np_first_week"))
        assertTrue(TeenProfile.blocks("sanctuary/freedom_day1"))
        assertTrue(TeenProfile.adultText("When Your Marriage Is Hard"))
        assertTrue(TeenProfile.adultText("When You're Single and Waiting"))
        assertFalse(TeenProfile.adultText("Anxious for Nothing"))
    }

    @Test fun searchFindsNothingHidden() {
        for (female in listOf(true, false)) for (faith in listOf(true, false)) {
            val c = FeatureSearch.catalog(faith, female, teen = true)
            assertTrue(c.isNotEmpty())
            val leaks = c.filter { TeenProfile.blocks(it.route) || TeenProfile.adultText(it.title) }
            assertTrue("search leaks for teens: ${leaks.map { it.route }}", leaks.isEmpty())
            assertTrue("teen screens are searchable", c.any { it.route == "teen_mode" })
        }
        // Adults still find everything they did.
        assertTrue(FeatureSearch.catalog(true, true, teen = false).any { it.route == "chat" })
        assertFalse(FeatureSearch.catalog(true, true, teen = false).any { it.route == "teen_mode" })
    }

    @Test fun deepLinksCantReachHiddenScreens() {
        val pricing = AppLinks.route("holysteps", "open", "/pricing")
        assertEquals("pricing", pricing)
        assertTrue("the pricing link is hidden for teens", TeenProfile.blocks(pricing))
        assertEquals("teen_plans", TeenProfile.replacement(pricing))
        // A youth code link opens the teen redeem screen.
        val y = AppLinks.route("https", "holysteps.org", "/join", null, "y=yg-ab12-cd34")
        assertEquals("teen_youth?code=YG-AB12-CD34", y)
        assertFalse(TeenProfile.blocks(y))
    }

    /** The notification routes MainActivity accepts: every one a teen can't open has a teen replacement. */
    @Test fun notificationRoutesAreGuarded() {
        val main = src("MainActivity.kt")
        val alts = Regex("""\^\((.+)\)\$""").find(main)!!.groupValues[1]
        val plain = alts.split('|').filter { Regex("^[a-z_]+$").matches(it) }
        assertTrue(plain.size > 40)
        for (r in plain) if (TeenProfile.blocks(r)) assertFalse(r, TeenProfile.blocks(TeenProfile.replacement(r)))
    }

    /** The navigation applies it everywhere: go(), the destination listener and the paywall. */
    @Test fun navigationUsesTheProfile() {
        val nav = src("navigation/Navigation.kt")
        assertTrue(nav.contains("if (isTeen && com.holysteps.app.data.TeenProfile.blocks(route0))"))
        assertTrue(nav.contains("com.holysteps.app.data.TeenMode.isTeen && com.holysteps.app.data.TeenProfile.blocks(dest.route)"))
        assertTrue(nav.contains("if (state.showPaywall && isTeen)"))
        assertTrue(nav.contains("!isTeen && com.holysteps.app.data.FirstRunGate.showWelcome"))
    }

    /** No kcal anywhere a teen walks. */
    @Test fun noCaloriesForTeens() {
        for (f in listOf("ui/screens/WalkScreen.kt", "ui/screens/WalkSummaryScreens.kt", "ui/screens/WalkLiveScreens.kt")) {
            src(f).lines().filter { it.contains("\"kcal\"") }.forEach { assertTrue("$f: $it", it.contains("TeenMode.isTeen")) }
        }
    }
}
