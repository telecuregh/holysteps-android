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

    // ── Owner decision (Dec 15): chat for paid plans only; off in Teen Mode and Kids profiles; no pause, no region gate ─

    @Test fun chatRunsOnlyForAPaidPlanAndNeverForTeensOrKids() {
        assertEquals(Block.TEEN, AiAvailability.block(teen = true, kids = false, paid = true))
        assertEquals(Block.KIDS, AiAvailability.block(teen = false, kids = true, paid = true))
        assertEquals(Block.PLAN, AiAvailability.block(teen = false, kids = false, paid = false))
        assertNull(AiAvailability.block(teen = false, kids = false, paid = true))
        assertNull(AppState().aiBlock)
        // No pause and no country gate: the app doesn't ask the server or the store where the person is.
        val all = File(main(), "kotlin").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        for (gone in listOf("StoreRegion", "EEA_UK_CH", "/ai/health", "Chat is paused")) assertFalse(gone, all.contains(gone))
    }

    @Test fun theFreeAppGetsTheUsualUpgradePrompt() {
        val vm = src("data/AppViewModel.kt")
        val send = vm.substring(vm.indexOf("fun sendChatMessage("), vm.indexOf("val userMsg = ChatMessage", vm.indexOf("fun sendChatMessage(")))
        assertTrue(send.contains("!AiAvailability.paidChat(current.user.canUse(Feature.AI_UNLIMITED))"))
        assertTrue(send.contains("paywallReason = PaywallReason.AI_CHAT_LIMIT"))
        // A crisis message from the free app still gets the crisis line, never the paywall.
        assertTrue(vm.contains("if (crisis && (current.isOffline || !current.user.canUse(Feature.AI_UNLIMITED)))"))
        val call = vm.substring(vm.indexOf("private suspend fun callAI("), vm.indexOf("fun refreshAiAvailability("))
        assertTrue(call.indexOf("refreshAiAvailability()") < call.indexOf("AiProxy.chat("))
        assertTrue(src("ui/screens/AiChatScreen.kt").contains("viewModel.showPaywall(com.holysteps.app.data.PaywallReason.AI_CHAT_LIMIT)"))
        for (f in listOf("ui/screens/FaithScreen.kt", "ui/screens/MindScreen.kt")) assertTrue(f, src(f).contains("lockedFor = Feature.AI_UNLIMITED"))
        assertFalse(src("ui/screens/RewardsScreen.kt").contains("redeemForChatQuestions"))
    }

    // ── H2: the disclosure is accurate (the provider used today); the dead health-context consent is gone ─────────

    @Test fun theDisclosureNamesTheProviderUsedTodayAndWhatItMayDo() {
        val lines = AiDisclosure.lines().joinToString(" ")
        assertTrue(lines.contains("Gemini's free tier"))
        assertTrue(lines.contains("people at Google may read it"))
        assertTrue(lines.contains("written on your phone and are never sent"))
        assertTrue(src("ui/screens/ProfileScreen.kt").contains("AiDisclosure.lines().forEach"))
        val legal = (LegalText.privacy.first { it.heading == "AI" }).body
        assertTrue(legal.contains(AiDisclosure.PROVIDER_NOW))
        assertTrue(legal.contains("AI chat comes with a paid plan, and is off in Teen Mode and in Kids profiles."))
    }

    @Test fun theAiTrainingStatementIsInTheApp() {
        assertTrue(AiDisclosure.TRAINING.contains("doesn't use your personal data to train AI or large language models"))
        assertTrue(LegalText.privacy.flatMap { it.body }.contains(AiDisclosure.TRAINING))
        assertTrue(AiDisclosure.lines().contains(AiDisclosure.TRAINING))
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
