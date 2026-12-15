package com.holysteps.app.logic

import com.holysteps.app.audio.WORSHIP_TRACKS
import com.holysteps.app.audio.playableMoment
import com.holysteps.app.audio.worshipTrackFree
import com.holysteps.app.billing.olderTierLapsed
import com.holysteps.app.billing.planRenewals
import com.holysteps.app.data.*
import com.holysteps.app.data.PlanRenewal.Source
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The plan-lapse audit (Dec 15): H3, M1, M3, M4, M5. */
class PlanLapseFixesTest {
    private val d = WebStore.DAY_MS
    private val now = 1_794_430_000_000L
    private fun src(path: String) = (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()

    // ── H3: an older Play tier closes when Play no longer has it ──────────────────────────────────────────────────

    @Test fun anOlderTierLapsesWhenOnlyAPlanPurchaseIsActive() {
        val older = listOf("holysteps_faith_monthly", "holysteps_maximum_yearly")
        assertTrue(olderTierLapsed(listOf(listOf("plan_faith")), older))
        assertTrue(olderTierLapsed(listOf(listOf("plan_faith"), listOf("holysteps_shield_pack_3")), older))
        assertTrue(olderTierLapsed(emptyList(), older))
        assertFalse(olderTierLapsed(listOf(listOf("plan_faith"), listOf("holysteps_maximum_yearly")), older))
    }

    @Test fun theServerVouchesOnlyForAPlaySubscriptionWhoseGoogleDateIsAhead() {
        val play = WebStore.Account(isPremium = true, playExpiresAt = now + d)
        assertTrue(OlderPlayTier.serverVouches(play, now))
        assertFalse(OlderPlayTier.serverVouches(play.copy(playExpiresAt = now - 1), now))
        assertFalse(OlderPlayTier.serverVouches(play.copy(isPremium = false), now))
        assertFalse(OlderPlayTier.serverVouches(play.copy(adminGrantedPremium = true), now))
    }

    @Test fun anEndedServerRecordMakesThePhoneAskPlayAgainButNeverForAGrant() {
        val ended = WebStore.Account(isPremium = false)
        assertTrue(OlderPlayTier.needsPlayRecheck(localPremium = true, grantOrLicense = false, acct = ended, now = now))
        assertFalse(OlderPlayTier.needsPlayRecheck(localPremium = true, grantOrLicense = true, acct = ended, now = now))
        assertFalse(OlderPlayTier.needsPlayRecheck(localPremium = false, grantOrLicense = false, acct = ended, now = now))
        assertFalse(OlderPlayTier.needsPlayRecheck(true, false, WebStore.Account(isPremium = true, playExpiresAt = now + d), now))
    }

    @Test fun restoreSendsLapsedForTheOlderTierAndRevokeKeepsWhatTheServerVouchesFor() {
        val billing = src("billing/BillingManager.kt")
        assertTrue(billing.contains("if (olderTierLapsed(active.map { it.products }, subscriptionSkus)) _events.emit(PurchaseEvent.Lapsed)"))
        val vm = src("data/AppViewModel.kt")
        val revoke = vm.substringAfter("private suspend fun revokeLapsedSubscription()").substringBefore("fun refreshDay()")
        assertTrue(revoke.contains("OlderPlayTier.serverVouches(_state.value.planAccount, PlanClock.now())"))
        assertTrue(revoke.contains("ADMIN_GRANTED_PREMIUM"))   // licenses and admin grants are never revoked here
    }

    // ── M1: music paths play only free songs without the Faith plan ──────────────────────────────────────────────

    @Test fun onlyTheFirstWorshipSongIsFreeInMusicForTheMoment() {
        val first = WORSHIP_TRACKS.first()
        val other = WORSHIP_TRACKS[1]
        assertTrue(worshipTrackFree(first))
        assertFalse(worshipTrackFree(other))
        assertEquals(emptyList<Any>(), playableMoment(listOf(other, first), 0, full = false))
        assertEquals(listOf(first), playableMoment(listOf(other, first), 1, full = false))
        assertEquals(listOf(other, first), playableMoment(listOf(other, first), 0, full = true))
        assertEquals(emptyList<Any>(), playableMoment(listOf(first), 5, full = true))
    }

    @Test fun libraryShuffleSkipsPlanSongsLikePlayAll() {
        val music = src("ui/screens/MusicScreen.kt")
        assertTrue(music.contains("val ok = shuffleableLibrary(libMusic, full)"))
        assertTrue(music.contains("items.filter { full || !it.premium }"))
        assertFalse(music.contains("MusicPlayer.play(context, libMusic.map { m -> m.toMusicItem(context) }, 0, true)"))
        // Every place that shows music for the moment passes the person's Faith plan.
        listOf("ui/screens/FreedomScreens.kt", "ui/screens/WalkScreen.kt").forEach { f ->
            Regex("MusicForMoment\\(([^\\n]*)").findAll(src(f)).forEach { assertTrue("$f: ${it.value}", it.value.contains("full = ")) }
        }
    }

    // ── M3: no "ends" reminders for plans that renew; the right place to manage it ───────────────────────────────

    @Test fun aRenewingStorePlanGetsNoReminder() {
        val end = now + 20 * d
        val ends = PlanEnds(faith = end)
        val play = mapOf("faith" to end)
        // A Play plan with no word on renewal: no reminder (the store moves the date at each renewal).
        assertEquals(PlanRenewal.Target.NONE, PlanRenewal.target(ends, now, play, emptyMap(), emptyMap(), emptyMap()))
        // Marked as renewing by the server or by Play on this phone: none either.
        assertEquals(PlanRenewal.Target.NONE, PlanRenewal.target(ends, now, play, emptyMap(), mapOf("faith" to true), emptyMap()))
        assertEquals(PlanRenewal.Target.NONE, PlanRenewal.target(ends, now, emptyMap(), emptyMap(), emptyMap(), mapOf(Plan.FAITH to true)))
        // Cancelled in Play: reminded, with Play's own wording.
        val t = PlanRenewal.target(ends, now, play, emptyMap(), emptyMap(), mapOf(Plan.FAITH to false))
        assertEquals(PlanRenewal.Target(end, setOf(Plan.FAITH), Source.PLAY), t)
        // A website plan or a code with no renewal flag: reminded as before.
        assertEquals(Source.OTHER, PlanRenewal.target(ends, now, emptyMap(), emptyMap(), emptyMap(), emptyMap()).source)
        // The server's word comes first.
        assertEquals(false, PlanRenewal.renews(Plan.FAITH, mapOf("faith" to false), mapOf(Plan.FAITH to true)))
    }

    @Test fun theNextReminderSkipsARenewingPlanForTheOneThatReallyEnds() {
        val ends = PlanEnds(faith = now + 5 * d, fitness = now + 9 * d)
        val t = PlanRenewal.target(ends, now, mapOf("faith" to now + 5 * d), emptyMap(), mapOf("faith" to true), emptyMap())
        assertEquals(now + 9 * d, t.endsAt)
        assertEquals(setOf(Plan.FITNESS), t.plans)
    }

    @Test fun theEndedNoticeChecksTheAccountAgain() {
        val end = now
        val plans = setOf(Plan.FAITH)
        assertFalse(PlanRenewal.stillEnded(plans, end, Source.PLAY, PlanEnds(faith = end + 30 * d), emptyMap()))
        assertFalse(PlanRenewal.stillEnded(plans, end, Source.OTHER, PlanEnds(faith = end), mapOf("faith" to true)))
        assertTrue(PlanRenewal.stillEnded(plans, end, Source.PLAY, PlanEnds(faith = end), emptyMap()))
        // Offline: a store plan stays quiet, a website plan or code still gets it.
        assertFalse(PlanRenewal.stillEnded(plans, end, Source.PLAY, null, emptyMap()))
        assertTrue(PlanRenewal.stillEnded(plans, end, Source.OTHER, null, emptyMap()))
    }

    @Test fun storeRecordsAreReadSafely() {
        assertEquals(mapOf("faith" to 5L, "cycle" to 7L), PlanRenewal.longMap(mapOf("faith" to 5L, "cycle" to 7.0, "x" to "bad")))
        assertEquals(mapOf("faith" to true), PlanRenewal.boolMap(mapOf("faith" to true, "fitness" to "yes")))
        assertEquals(emptyMap<String, Long>(), PlanRenewal.longMap(null))
        assertEquals(Source.PLAY, PlanRenewal.sourceOf(Plan.FAITH, 9L, mapOf("faith" to 9L), mapOf("faith" to 9L)))
        assertEquals(Source.APP_STORE, PlanRenewal.sourceOf(Plan.FAITH, 9L, emptyMap(), mapOf("faith" to 9L)))
        assertEquals(Source.OTHER, PlanRenewal.sourceOf(Plan.FAITH, 9L, mapOf("faith" to 8L), emptyMap()))
    }

    @Test fun playRenewalIsReadPerPlan() {
        val r = planRenewals(listOf(listOf("plan_faith") to true, listOf("plan_complete") to false, listOf("holysteps_shield_pack_1") to false))
        assertEquals(true, r[Plan.FAITH])
        assertEquals(false, r[Plan.CYCLE])
        assertEquals(4, r.size)
    }

    @Test fun storeSubscribersAreSentToTheirStoreNotTheWebsite() {
        val play = PlanReminder.text("soon", "Faith", source = Source.PLAY).second
        assertTrue(play.contains("Google Play"))
        assertFalse(play.contains("holysteps.org/manage"))
        assertTrue(PlanReminder.text("soon", "Faith", source = Source.APP_STORE).second.contains("App Store"))
        assertTrue(PlanReminder.text("soon", "Faith").second.contains("holysteps.org/manage"))
    }

    // ── M4: every "ended" message says the data is kept; the one-time card ───────────────────────────────────────

    @Test fun endedMessagesSayTheDataIsKept() {
        Source.entries.forEach { s ->
            val (title, body) = PlanReminder.text("ended", "Faith", source = s)
            assertEquals("Your Faith plan has ended", title)
            assertTrue(body.contains("Everything you saved is still here"))
            assertTrue(body.contains("comes back the moment you pick a plan again"))
            assertFalse(body.contains("trial", ignoreCase = true))
        }
        assertTrue(PlanReminder.text("ended", "Faith", source = Source.PLAY).second.contains("payment didn't go through"))
    }

    @Test fun theLapseCardShowsEachEndOnceAndOnlyRecentEnds() {
        val ends = PlanEnds(faith = now - d, fitness = now + d, cycle = now - 40 * d)
        val due = PlanLapseNotice.due(ends, now, emptyMap(), storePlan = { false }, running = emptySet())
        assertEquals(setOf(Plan.FAITH), due)
        assertEquals(emptySet<Plan>(), PlanLapseNotice.due(ends, now, mapOf(Plan.FAITH to now - d), { false }, emptySet()))
        // Still open some other way (a seat, a license): no card.
        assertEquals(emptySet<Plan>(), PlanLapseNotice.due(ends, now, emptyMap(), { false }, setOf(Plan.FAITH)))
        // A store plan is given a few hours for the renewal to land.
        val justNow = PlanEnds(faith = now - 60_000L)
        assertEquals(emptySet<Plan>(), PlanLapseNotice.due(justNow, now, emptyMap(), { true }, emptySet()))
        assertEquals(setOf(Plan.FAITH), PlanLapseNotice.due(justNow, now, emptyMap(), { false }, emptySet()))
        // Ends again after a renewal: shown again.
        assertEquals(setOf(Plan.FAITH), PlanLapseNotice.due(ends, now, mapOf(Plan.FAITH to now - 31 * d), { false }, emptySet()))
    }

    @Test fun theLapseCardListsWhatIsLockedAndTheWayBack() {
        val lines = PlanLapseNotice.lockedLines(setOf(Plan.FAITH), faith = true)
        assertEquals(Plan.FAITH.features.take(3), lines)
        assertEquals(Plan.FAITH.calmFeatures.take(3), PlanLapseNotice.lockedLines(setOf(Plan.FAITH), faith = false))
        assertTrue(PlanLapseNotice.BODY.contains("Everything you saved is still here"))
        val nav = src("navigation/Navigation.kt")
        assertTrue(nav.contains("PlanLapseNotice.SEE_PLANS"))
        assertTrue(nav.contains("DownloadMyDataDialog"))
    }

    // ── M5: Google Play's own payment messages ───────────────────────────────────────────────────────────────────

    @Test fun playPaymentMessagesAreShownOnStart() {
        val billing = src("billing/BillingManager.kt")
        assertTrue(billing.contains("addInAppMessageCategoryToShow(InAppMessageParams.InAppMessageCategoryId.TRANSACTIONAL)"))
        assertTrue(billing.contains("billingClient.showInAppMessages(activity, params)"))
        assertTrue(src("MainActivity.kt").contains("vm.showPaymentMessages(this)"))
    }
}
