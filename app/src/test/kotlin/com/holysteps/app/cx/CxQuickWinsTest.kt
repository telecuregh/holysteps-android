package com.holysteps.app.cx

import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.FaithStage
import com.holysteps.app.data.FaithTradition
import com.holysteps.app.data.Feature
import com.holysteps.app.data.FreeForever
import com.holysteps.app.data.Kids
import com.holysteps.app.data.LegalText
import com.holysteps.app.data.PrivacyPromise
import com.holysteps.app.data.SupportLinks
import com.holysteps.app.data.SupportReport
import com.holysteps.app.data.UserGender
import com.holysteps.app.i18n.I18n
import com.holysteps.app.ui.screens.PaywallRestore
import com.holysteps.app.ui.screens.TEEN_STAYS_ON_PHONE
import com.holysteps.app.ui.screens.readyRows
import com.holysteps.app.ui.screens.readyShowsPlansCard
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private fun src(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()

/** CX quick wins, Dec 10: help, restore, kids PIN, teen setup, free-forever and the first privacy words. */
class CxQuickWinsTest {
    @After fun reset() = I18n.useForTest(null, "en")

    // ── Help ────────────────────────────────────────────────────────────────

    @Test fun helpEmailsTheAddressTheWebsiteUsesAndNeverSaysCall() {
        assertEquals("support@holysteps.org", SupportLinks.ADDRESS)
        assertEquals(LegalText.CONTACT_EMAIL, SupportLinks.ADDRESS)
        assertEquals("https://holysteps.org/support", SupportLinks.HELP_CENTER_URL)
        assertEquals("HolySteps 1.4.400 · Android 15 · Pixel 8", SupportLinks.deviceLine("1.4.400", "15", "Pixel 8"))
        val profile = src("ui/screens/ProfileScreen.kt")
        assertTrue(profile.contains("SectionHeader(\"Help & support\")"))
        assertTrue(profile.contains("SupportLinks.HELP_CENTER, SupportLinks.HELP_CENTER_SUB"))
        assertTrue(profile.contains("SupportLinks.EMAIL, com.holysteps.app.data.SupportDiagnostics.EMAIL_SUB"))
        assertTrue(profile.contains("SupportDiagnostics.emailIntent(text)"))
        for (gone in listOf("Calling HolySteps support?", "On a call with HolySteps", "Read this to the person", "read out"))
            assertFalse(gone, profile.contains(gone))
        // Without a name or contact, a report can't be answered: both places say how to get an answer.
        assertTrue(SupportLinks.REPORT_SUB.contains("Want an answer? Email support@holysteps.org"))
        assertTrue(SupportReport.SENT.contains("To get an answer, email support@holysteps.org and include {0}."))
        assertFalse(src("data/SupportLinks.kt").contains("tel:"))
    }

    // ── Restore purchases ───────────────────────────────────────────────────

    @Test fun restoreButtonIsOnThePlayPaywallAndShowsWhatItFound() {
        assertTrue(PaywallRestore.shown("play"))
        assertFalse(PaywallRestore.shown("web"))
        assertFalse(PaywallRestore.shown("galaxy"))
        assertEquals("Restore purchases", PaywallRestore.label(restoring = false))
        assertEquals("Checking Google Play…", PaywallRestore.label(restoring = true))
        val pay = src("ui/screens/WebPlansPaywall.kt")
        assertTrue(pay.contains("if (PaywallRestore.shown(com.holysteps.app.data.WebPayments.STORE))"))
        assertTrue(pay.contains("onClick = { restoreTapped = true; viewModel.restorePurchases() }"))
        assertTrue(pay.contains("if (restoreTapped) appState.billingMessage?.let { Notice(it) }"))
        // The Play build's "Plans and pricing" is this same sheet, so the help page's path leads to the button.
        assertTrue(src("ui/screens/PricingScreen.kt").contains("WebPlansPaywall(viewModel, state, PaywallReason.GENERIC, onBack)"))
        // A restore keeps the sheet open and says what it found.
        val vm = src("data/AppViewModel.kt")
        val restore = vm.substringAfter("if (purchasedSku == null) {").substringBefore("return@launch")
        assertTrue(restore.contains("checked.ends.values.none"))
        assertTrue(restore.contains("billingRestoring = false, billingMessage = RESTORE_FOUND"))
        assertFalse(restore.contains("showPaywall = false"))
        assertTrue(vm.contains("billingMessage = RESTORE_NOTHING_FOUND"))
        assertEquals("No active Google Play plan found on this Google account.", AppViewModel.RESTORE_NOTHING_FOUND)
    }

    @Test fun playCheckoutCarriesItsProductAndWaitsForConfirmation() {
        val billing = src("billing/BillingManager.kt")
        assertTrue(billing.contains("fresh = true, purchasedSku = planSku"))
        assertTrue(billing.contains("fresh = explicit && plans.isNotEmpty(), purchasedSku = null"))
        val vm = src("data/AppViewModel.kt")
        val checkout = vm.substringAfter("private fun onPlayPlansOwned(").substringBefore("// ── Buying")
        assertTrue(checkout.contains("checked.tokenEnds[token]"))
        assertTrue(checkout.contains("EntStore.chosenPair(getApplication(), token)"))
        assertTrue(checkout.contains("showPaywall = it.showPaywall && !active"))
        val pending = vm.substringAfter("BillingManager.PurchaseEvent.Cancelled ->")
            .substringBefore("BillingManager.PurchaseEvent.Lapsed ->")
        assertTrue(pending.contains("purchase pending"))
        assertFalse(pending.contains("showPaywall = false"))
        assertFalse(pending.contains("onPlayPlansOwned("))
    }

    // ── Kids mode ───────────────────────────────────────────────────────────

    @Test fun forgotPinIsOfferedOnlyWithASecureScreenLock() {
        assertTrue(Kids.offerForgotPin(pinSet = true, deviceSecure = true))
        assertFalse(Kids.offerForgotPin(pinSet = true, deviceSecure = false))
        assertFalse(Kids.offerForgotPin(pinSet = false, deviceSecure = true))
    }

    @Test fun aNewPinWithoutTheOldOneOnlyRightAfterTheScreenLock() {
        val now = 10_000_000L
        assertEquals(Kids.PinChange.NEEDS_SCREEN_LOCK, Kids.pinReset(0L, now, "1234"))
        assertEquals(Kids.PinChange.OK, Kids.pinReset(now - 5_000L, now, "1234"))
        assertEquals(Kids.PinChange.WRONG_LENGTH, Kids.pinReset(now - 5_000L, now, "12"))
        assertEquals(Kids.PinChange.NEEDS_SCREEN_LOCK, Kids.pinReset(now - Kids.SCREEN_LOCK_WINDOW_MS - 1, now, "1234"))
        assertEquals(Kids.PinChange.NEEDS_SCREEN_LOCK, Kids.pinReset(now + 5_000L, now, "1234"))
        assertEquals("Unlock with this phone's screen lock first.", Kids.pinChangeMessage(Kids.PinChange.NEEDS_SCREEN_LOCK))
    }

    @Test fun forgotPinUsesThePhonesOwnLock() {
        val prompt = src("ui/screens/ScreenLockPrompt.kt")
        assertTrue(prompt.contains("BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL"))
        // No secure lock: it never succeeds (unlike the Cycle lock, which opens when there is nothing to ask for).
        assertTrue(prompt.contains("if (!CycleLock.deviceSecure(context)) {\n                fail(\"\")"))
        val kids = src("ui/screens/KidsScreens.kt")
        assertTrue(kids.contains("onForgot = if (canForgot) unlock else null"))
        assertTrue(kids.contains("viewModel.resetKidsPinAfterScreenLock(new)"))
        assertTrue(src("data/AppViewModel.kt").contains("Kids.pinReset(kidsScreenLockAt, android.os.SystemClock.elapsedRealtime(), newPin)"))
    }

    // ── Teen setup ──────────────────────────────────────────────────────────

    private fun rows(faith: Boolean, teen: Boolean) = readyRows(faith, teen, UserGender.FEMALE, 7000, FaithStage.GROWING,
        FaithTradition.NON_DENOMINATIONAL, "8:00 am", "11 km", "10 km")

    @Test fun teenSetupHasNoAiRowsAndNoPrices() {
        for (faith in listOf(true, false)) {
            val teen = rows(faith, teen = true).map { it.title + " " + it.desc }
            assertFalse(teen.toString(), teen.any { Regex("(?i)faith chat|coach chat|\\$").containsMatchIn(it) })
            assertTrue(rows(faith, teen = false).any { it.title == if (faith) "Faith Chat tuned for you" else "Coach chat" })
            assertEquals(rows(faith, false).size - 1, rows(faith, true).size)
        }
        assertFalse(readyShowsPlansCard(teen = true))
        assertTrue(readyShowsPlansCard(teen = false))
        assertTrue(TEEN_STAYS_ON_PHONE.contains("stays on this phone only and isn't backed up"))
        assertTrue(src("ui/screens/OnboardingScreen.kt").contains("teen = isTeen,"))
    }

    // ── Free forever ────────────────────────────────────────────────────────

    @Test fun freeForeverNamesNothingBehindAPlan() {
        val paid = Feature.entries.map { it.label.lowercase() }.filter { it.length > 12 }
        for (faith in listOf(true, false)) {
            FreeForever.items(faith).forEach { i -> assertFalse(i, paid.any { i.lowercase().contains(it) }) }
            // Only one worship song and one hymn are free, so the summary names neither; no AI, groups or church either.
            assertFalse(FreeForever.sentence(faith), Regex("(?i)worship|hymn|chat|groups|church|reps").containsMatchIn(FreeForever.sentence(faith)))
        }
        assertTrue(FreeForever.items(false).none { Regex("(?i)bible|sermon|prayer|scripture|faith").containsMatchIn(it) })
        // holysteps.org shows exactly these (server planInfo.ts FREE_FOREVER, checked there against the pages).
        assertEquals(listOf("Steps and walks with stats by week, month and year", "Map sharing that hides your home", "The Faith in Fitness setting",
            "The whole Bible to read and listen to with highlights and notes", "A recorded sermon every week",
            "The daily verse and the daily devotional's Scripture and prayer", "Reading the prayer wall", "Scripture Duels", "Period tracking",
            "Baby safety guidance", "Freedom support", "The safety circle with SOS", "Your data export"), FreeForever.listItems(true))
        assertTrue(FreeForever.sentence(true).startsWith("Free forever: steps and walks with stats by week, month and year; map sharing"))
        assertTrue(FreeForever.sentence(true).endsWith("; and your data export."))
        assertTrue(src("ui/screens/WebPlansPaywall.kt").contains("com.holysteps.app.data.FreeForever.sentence(faith)"))
    }

    // ── The first privacy words ─────────────────────────────────────────────

    @Test fun firstPrivacyWordsAreShortWithTheFullTextOneTapAway() {
        val sentences = PrivacyPromise.SHORT.split(Regex("(?<=\\.) ")).filter { it.isNotBlank() }
        assertTrue(sentences.size in 2..3)
        assertTrue(PrivacyPromise.SHORT.split(" ").size < PrivacyPromise.BASE.split(" ").size)
        // Truthful: what stays on the phone, the backup's own code, and that some things aren't encrypted.
        assertTrue(PrivacyPromise.SHORT.contains("stay on this phone"))
        assertTrue(PrivacyPromise.SHORT.contains("aren't encrypted"))
        val ui = src("ui/screens/RecoveryUi.kt")
        assertTrue(ui.contains("Text(com.holysteps.app.data.PrivacyPromise.SHORT"))
        assertTrue(ui.contains("RLink(com.holysteps.app.data.PrivacyPromise.READ_MORE, RGreen) { readMore = true }"))
        assertTrue(ui.contains("Text(com.holysteps.app.data.PrivacyPromise.text(context)"))
    }

    // ── Spanish for every new line ──────────────────────────────────────────

    @Test fun everyNewLineHasItsSpanish() {
        I18n.useForTest(cxSpanishTable(), "es")
        val lines = listOf(
            SupportLinks.HELP_CENTER, SupportLinks.HELP_CENTER_SUB, SupportLinks.EMAIL, SupportLinks.EMAIL_SUB, SupportLinks.EMAIL_SUBJECT,
            SupportLinks.REPORT_SUB, SupportLinks.NO_MAIL_APP, "Get help", "Talking with HolySteps support?", "Help", "Plan & account",
            "Give this code to the person helping you:", "Get a one-time code to give HolySteps support, so we know it's really you.",
            PaywallRestore.LABEL, PaywallRestore.CHECKING, PaywallRestore.HINT, AppViewModel.RESTORE_NOTHING_FOUND, AppViewModel.RESTORE_FOUND,
            Kids.FORGOT_PIN, Kids.FORGOT_PROMPT_TITLE, Kids.FORGOT_PROMPT_SUBTITLE, Kids.NEW_PIN_TITLE, Kids.NEW_PIN_BODY, Kids.PIN_NEEDS_SCREEN_LOCK,
            TEEN_STAYS_ON_PHONE, "How you heard about us, and bringing data from another app",
            PrivacyPromise.SHORT, PrivacyPromise.READ_MORE, FreeForever.sentence(true), FreeForever.sentence(false),
            "Free week: all four plans",
        ) + com.holysteps.app.ui.screens.freeFeatures(true).map { it.second } + com.holysteps.app.ui.screens.freeFeatures(false).map { it.second }
        lines.forEach { assertNotEquals("no Spanish for: $it", it, I18n.tr(it)) }
        val sent = I18n.tr(SupportReport.SENT.replace("{0}", "K7Q2-M9"))
        assertTrue(sent, sent.startsWith("Enviado. Tu referencia es K7Q2-M9.") && sent.endsWith("e incluye K7Q2-M9."))
        // The plans sheet's paying line, both builds, translates whole.
        for (s in listOf(
            "Billed by Google Play in your currency when you buy. Plans renew automatically every month or year until you cancel in Google Play (Play Store → Payments & subscriptions). Groups and circles come with any plan; your church with Complete.",
            "You're charged when you buy. Plans are paid by card (secure checkout by Stripe) and renew automatically at the same price, every month or year, until you cancel. Cancel anytime at holysteps.org/manage and keep your plan to the end of the time you've paid for. Groups and circles come with any plan; your church with Complete.",
        )) assertFalse(I18n.tr(s), I18n.tr(s).contains("Groups and circles"))
    }
}
