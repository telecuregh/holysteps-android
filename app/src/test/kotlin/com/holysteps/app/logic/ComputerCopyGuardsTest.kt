package com.holysteps.app.logic

import com.holysteps.app.billing.PlayPlans
import com.holysteps.app.data.Plan
import com.holysteps.app.data.WebPayments
import com.holysteps.app.data.WebStore
import com.holysteps.app.firebase.ProfileFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The owner's computer copy (Dec 7-8, 2026) carried changes that break owner rules. They were left out when that copy
 * was reconciled with the fixed GitHub code; each check here fails if one of them comes back.
 */
class ComputerCopyGuardsTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun src(path: String): String = File(main(), "kotlin/com/holysteps/app/$path").readText()
    private fun kotlinSources(): List<File> = File(main(), "kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    @Test fun noEmergencyNumberRegistryAndNoTelDialing() {
        assertFalse("EmergencyResources.kt (911/988 registry) must not return", File(main(), "kotlin/com/holysteps/app/data/EmergencyResources.kt").exists())
        // tel: is allowed only for a number the person saved themselves (an accountability partner, a safety contact),
        // never a number written into the app.
        val savedNumberScreens = setOf("FreedomScreens.kt", "SafetyScreens.kt")
        val hits = kotlinSources().filter { f -> f.name !in savedNumberScreens && f.readText().contains("\"tel:") }.map { it.name }
        assertTrue("tel: dialing found in $hits", hits.isEmpty())
        val literal = Regex("\"tel:\\+?\\d")
        assertTrue("a phone number written into a tel: link", kotlinSources().none { literal.containsMatchIn(it.readText()) })
        // The crisis button opens the phone's dialer empty.
        assertTrue(src("data/Safety.kt").contains("fun dialer(): android.content.Intent"))
    }

    @Test fun theAiNeverGetsTheCountryAndKeepsTheServerSafetyPrompt() {
        val proxy = src("data/AiProxy.kt")
        assertFalse("countryCode must not be sent to the AI", proxy.contains("countryCode"))
        assertFalse("the app's system prompt must not be replaced by a fixed label", proxy.contains("User-initiated HolySteps AI Chat"))
        // No AI keys or direct provider calls in the app.
        assertFalse(src("data/AppViewModel.kt").contains("BuildConfig.GEMINI_API_KEY"))
        assertFalse(src("data/AppViewModel.kt").contains("api.groq.com"))
    }

    @Test fun chooseTwoIsSoldOnTheWebsiteOnly() {
        assertEquals(listOf("choose2_monthly", "choose2_yearly"), WebStore.ALL_ITEMS.filter { it.isChoice }.map { it.id })
        // Google Play sells the single plans and Complete only.
        assertFalse(PlayPlans.PRODUCTS.containsKey("plan_choose_two"))
        assertTrue(WebStore.ALL_ITEMS.filter { it.isChoice }.none { PlayPlans.sells(it) })
        assertTrue(src("ui/screens/WebPlansPaywall.kt").contains("Choose 2"))
        assertTrue(src("data/LegalText.kt").contains("Choose 2"))
    }

    @Test fun ownerPricesAndCoupleContents() {
        val prices = mapOf(Plan.FAITH to (3.00 to 20.99), Plan.FITNESS to (3.00 to 22.99), Plan.CYCLE to (3.00 to 20.99), Plan.WELLNESS to (3.00 to 20.99))
        prices.forEach { (p, mo) ->
            assertEquals("$p monthly", mo.first, WebStore.planItem(p, WebStore.Term.MONTH).priceUsd, 0.001)
            assertEquals("$p yearly", mo.second, WebStore.planItem(p, WebStore.Term.YEAR).priceUsd, 0.001)
        }
        assertEquals(setOf(Plan.FAITH, Plan.CYCLE, Plan.WELLNESS), WebStore.COUPLE.plans)
        assertEquals(99.99, WebStore.COUPLE.priceUsd, 0.001)
        assertEquals(119.99, WebStore.FAMILY.priceUsd, 0.001)
    }

    @Test fun theWelcomeWeekIsNeverAnnouncedOrCalledAPreview() {
        listOf("ui/screens/FirstWeekCard.kt", "ui/screens/WeekRecapCard.kt", "data/PlanReminder.kt", "ui/screens/ProfileScreen.kt", "data/AppViewModel.kt").forEach { f ->
            val shown = Regex("\"([^\"\\\\]|\\\\.)*\"").findAll(src(f)).joinToString("\n") { it.value }
            assertFalse("$f calls the free week a Complete Preview", shown.contains("Complete Preview"))
            assertFalse("$f says no card, no charge", shown.contains("No card, no charge") || shown.contains("no card, no charge"))
        }
    }

    @Test fun buyingASecondPlanInPlayNeverReplacesTheFirst() {
        // Only the same product (monthly <-> yearly) or a move up to Complete replaces an owned subscription.
        assertFalse(src("billing/BillingManager.kt").contains("owned[pd.productId] ?: owned.entries.firstOrNull()?.value"))
        assertFalse("the Play build sells only through Play Billing", WebPayments.PLAY_LINK_OUT)
    }

    @Test fun adultConfirmationTravelsWithEveryProfileWrite() {
        assertEquals(true, ProfileFields.privateProfile("Walker 1234", 1000, 1L, "1.4.389", adultConfirmed = true)["adultConfirmed"])
        val vm = src("data/AppViewModel.kt")
        assertEquals("every upsertPublicProfile call passes adultConfirmed", Regex("repo\\.upsertPublicProfile\\(").findAll(vm).count(),
            Regex("adultConfirmed = WebStakes\\.adult\\(").findAll(vm).count())
    }

    @Test fun tradeMarkedPlanNamesStayRenamed() {
        // Owner decision (Dec 15): the Cycle plan is shown as "Women's Wellness" everywhere (product ids unchanged).
        assertEquals("Women's Wellness", Plan.CYCLE.displayName)
        assertEquals("Women's Wellness", Plan.CYCLE.calmName)
        assertEquals("plan_cycle", com.holysteps.app.billing.PlayPlans.forItem(WebStore.ALL_ITEMS.first { it.plans == setOf(Plan.CYCLE) && it.seats == 1 && it.term == WebStore.Term.MONTH })?.first)
        assertFalse(src("navigation/Navigation.kt").contains("\"Women's Health\"") || src("navigation/Navigation.kt").contains("Screen(\"cycle\", \"Women\")"))
    }
}
