package com.holysteps.app.logic

import com.holysteps.app.data.*
import com.holysteps.app.data.AiAvailability.Block
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Privacy review (Dec 15): C2 (only typed chat calls AI), H2 (accurate disclosure), AI off in Teen Mode and the EEA/UK/CH. */
class AiPrivacyFixesTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun src(path: String): String = File(main(), "kotlin/com/holysteps/app/$path").readText()
    private val adult = java.time.LocalDate.now().year - 30
    private val typed = listOf(ChatMessage(id = "1", role = "user", content = "How do I pray?"))

    // ── C2 ────────────────────────────────────────────────────────────────────────────────────────────────────────

    @Test fun onlyATypedChatHasARequestBody() {
        val j = JSONObject(AiProxy.body(AiProxy.Kind.CHAT, typed, adult)!!)
        assertTrue(j.getBoolean("userInitiatedChat"))
        assertEquals("chat", j.getString("kind"))
        assertFalse("the app sends no instructions or profile", j.has("system"))
        for (k in listOf(AiProxy.Kind.DAILY, AiProxy.Kind.COACH, AiProxy.Kind.WALK)) assertNull(k.name, AiProxy.body(k, typed, adult))
    }

    @Test fun automaticNotesAreWrittenOnThePhone() {
        val vm = src("data/AppViewModel.kt")
        fun fn(name: String): String { val i = vm.indexOf("fun $name("); return vm.substring(i, vm.indexOf("\n    }\n", i)) }
        for (f in listOf("refreshLivingFaithMessage", "refreshAdaptiveCoachNote", "requestWalkAiCheck", "saveJournalEntry"))
            assertFalse("$f calls AI", fn(f).contains("callAI(") || fn(f).contains("AiProxy"))
        assertTrue(fn("requestWalkAiCheck").contains("walkCoachNote("))
        // The one AI call is typed chat.
        assertEquals(1, Regex("AiProxy\\.chat\\(").findAll(vm).count())
        assertTrue(vm.contains("AiProxy.chat(AiProxy.Kind.CHAT, history, birthYear)"))
        assertEquals(1, Regex("[^n] callAI\\(|= callAI\\(").findAll(vm).count())
        // No profile, steps or health context goes with chat any more.
        for (gone in listOf("coachContext(", "lastChatHealth", "buildAiSystemPrompt(")) assertFalse(gone, vm.contains(gone))
        assertFalse(AiDataUse.mayUseActivity(aiOn = true, useMyData = true))
    }

    // ── AI off in Teen Mode and the EEA, the UK and Switzerland; paused until a paid no-training provider ───────────

    @Test fun chatIsBlockedInTeenModeTheEeaUkSwitzerlandAndWhilePaused() {
        assertEquals(Block.TEEN, AiAvailability.block(teen = true, country = "US", providerOk = true))
        // Owner decision 8 (Dec 15): no region gate anywhere; AI is for paid adults in every country.
        for (c in listOf("DE", "it", "FR", "GB", "UK", "CH", "NO", "IS", "LI", "IE", "ES")) assertNull(c, AiAvailability.block(false, c, true))
        assertEquals(Block.PAUSED, AiAvailability.block(false, "US", null))
        assertEquals(Block.PAUSED, AiAvailability.block(false, "US", false))
        assertNull(AiAvailability.block(false, "US", true))
        assertNull(AiAvailability.block(false, null, true))
        assertEquals(27 + 3 + 2, AiAvailability.EEA_UK_CH.count { it.length == 2 && it !in setOf("UK", "GF", "GP", "MQ", "RE", "YT", "MF", "AX", "GI") })
    }

    @Test fun theServerMustConfirmPaidProvidersWithNoFreeFallback() {
        assertEquals(true, AiStatus.paidOnly("""{"configured":true,"paidOnly":true,"freeFallback":false}"""))
        assertEquals(false, AiStatus.paidOnly("""{"configured":true,"paidOnly":false,"freeFallback":false}"""))
        assertEquals(false, AiStatus.paidOnly("""{"configured":true,"paidOnly":true,"freeFallback":true}"""))
        assertEquals(false, AiStatus.paidOnly("""{"configured":true,"paidOnly":true}"""))
        assertNull(AiStatus.paidOnly(null))
        assertNull(AiStatus.paidOnly("not json"))
    }

    @Test fun theStoreCountryComesFirst() {
        assertEquals("DE", StoreRegion.pick("de", "us", "us"))
        assertEquals("GB", StoreRegion.pick(null, "gb", "us"))
        assertEquals("FR", StoreRegion.pick("", "", "fr"))
        assertNull(StoreRegion.pick(null, null, ""))
        assertTrue(src("billing/BillingManager.kt").contains("StoreRegion.save(appContext, config?.countryCode)"))
    }

    @Test fun chatChecksAvailabilityBeforeSendingAndShowsWhy() {
        val vm = src("data/AppViewModel.kt")
        val call = vm.substring(vm.indexOf("private suspend fun callAI("), vm.indexOf("suspend fun refreshAiAvailability("))
        assertTrue(call.indexOf("refreshAiAvailability()") < call.indexOf("AiProxy.chat("))
        assertTrue(src("ui/screens/AiChatScreen.kt").contains("state.aiBlock?.let { AiBlocked(it); return }"))
        assertEquals(Block.PAUSED, AppState().aiBlock)   // until the server says otherwise
    }

    // ── H2: the disclosure is accurate; the dead health-context consent is gone ──────────────────────────────────

    @Test fun theDisclosureSaysChatIsPausedUntilAPaidNoTrainingProvider() {
        val paused = AiDisclosure.lines(paused = true).joinToString(" ")
        assertTrue(paused.contains("paused until that provider is a paid service"))
        assertTrue(paused.contains("may not use your words to train its models"))
        assertTrue(paused.contains("written on your phone and are never sent"))
        assertTrue(AiDisclosure.lines(paused = false).joinToString(" ").contains("paid agreement"))
        assertTrue(src("ui/screens/ProfileScreen.kt").contains("AiDisclosure.lines(paused = state.aiBlock == com.holysteps.app.data.AiAvailability.Block.PAUSED)"))
        val legal = (LegalText.privacy.first { it.heading == "AI" }).body.joinToString(" ")
        assertTrue(legal.contains(AiDisclosure.LEGAL_PAID))
        assertTrue(legal.contains("isn't offered yet in the European Economic Area, the UK or Switzerland"))
    }

    @Test fun theAiTrainingStatementIsInTheApp() {
        assertTrue(AiDisclosure.TRAINING.contains("doesn't use your personal data to train AI or large language models"))
        assertTrue(LegalText.privacy.flatMap { it.body }.contains(AiDisclosure.TRAINING))
        assertTrue(AiDisclosure.lines(true).contains(AiDisclosure.TRAINING))
    }

    @Test fun deadHealthContextClaimsAreGone() {
        val ctx = src("data/AiHealthContext.kt")
        for (gone in listOf("doesn't sell it or use it for ads", "Ring and watch numbers", "CONSENT_INTRO", "SENT_ITEMS")) assertFalse(gone, ctx.contains(gone))
        val ui = src("ui/components/AiSafetyUi.kt")
        assertFalse(ui.contains("fun AiHealthContextSwitch") || ui.contains("fun AiHealthConsentDialog"))
        assertFalse(File(main(), "kotlin/com/holysteps/app/ui/components/PrivacySwitches.kt").exists())
        assertFalse(src("ui/screens/ProfileScreen.kt").contains("AiUseMyDataSwitch"))
    }
}
