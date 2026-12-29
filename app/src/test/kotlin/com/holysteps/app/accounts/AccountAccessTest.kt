package com.holysteps.app.accounts

import com.holysteps.app.data.AccountPass
import com.holysteps.app.data.AccountPass.Outcome
import com.holysteps.app.data.EntStore
import com.holysteps.app.data.FirebaseGate
import com.holysteps.app.data.LocalAccount
import com.holysteps.app.data.Plan
import com.holysteps.app.data.RedeemEntry
import com.holysteps.app.data.WebCheckout
import com.holysteps.app.ui.screens.PlanPresentation
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Owner decision (Dec 17): server accounts are back. Every install has a HolySteps account, the admin console grants
 * access to it, license codes redeem onto it, and the account's plans come down from v2/sub/account as their own pass,
 * kept apart from Google Play purchases and Family/Couple seats.
 */
class AccountAccessTest {
    private fun mainDir() = File("src/main/kotlin/com/holysteps/app").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app")
    private fun src(p: String) = File(mainDir(), p).readText()
    private val day = 86_400_000L
    private val now = 1_800_000_000_000L

    // ── v2/sub/account: request ─────────────────────────────────────────────

    @Test fun requestIsAnEmptyJsonBodyWithTheBearerTokenOnly() {
        assertEquals("{}", AccountPass.body())
        assertEquals("/holysteps/api/v2/sub/account", AccountPass.PATH)
        val seen = ArrayList<Triple<String, String, String>>()
        val old = AccountPass.transport
        try {
            AccountPass.transport = AccountPass.Transport { url, body, token -> seen += Triple(url, body, token); 200 to """{"plans":[]}""" }
            assertEquals(Outcome.None, AccountPass.ask("tok123"))
        } finally { AccountPass.transport = old }
        assertEquals(1, seen.size)
        assertEquals("https://holysteps.org/holysteps/api/v2/sub/account", seen[0].first)
        assertEquals("{}", seen[0].second)
        assertEquals("tok123", seen[0].third)
        // The token goes as "Authorization: Bearer …", over https to holysteps.org only.
        val wc = src("data/WebCheckout.kt")
        assertTrue(wc.contains("c.setRequestProperty(\"Authorization\", \"Bearer \$idToken\")"))
        assertTrue(wc.contains("require(u.protocol == \"https\" && u.host == HOST)"))
    }

    @Test fun aNetworkFailureIsUnreachable() {
        val old = AccountPass.transport
        try {
            AccountPass.transport = AccountPass.Transport { _, _, _ -> throw java.io.IOException("offline") }
            assertEquals(Outcome.Unreachable, AccountPass.ask("t"))
        } finally { AccountPass.transport = old }
    }

    // ── v2/sub/account: response parsing and error mapping ──────────────────

    @Test fun mixedGrantsKeepSeparateEndDates() {
        val o = AccountPass.parse(200, """{"plans":["faith","cycle"],"pass":"P","exp":100,"until":0,"ends":{"faith":100,"cycle":9007199254740991}}""")
        assertEquals(mapOf("faith" to 100L, "cycle" to 9007199254740991L), AccountPass.nextEnds(emptyMap(), 0, o, 10))
        assertEquals(Outcome.Unreachable, AccountPass.parse(200, """{"plans":["faith"],"pass":"P","exp":100}"""))
    }

    @Test fun aGrantParsesPlansUntilAndThePass() {
        val body = JSONObject().put("pass", "P.sig").put("passes", JSONArray(listOf("a", "b"))).put("exp", now + day)
            .put("plans", JSONArray(listOf("faith", "cycle"))).put("until", now + 30 * day).toString()
        val o = AccountPass.parse(200, body) as Outcome.Granted
        assertEquals(setOf(Plan.FAITH, Plan.CYCLE), o.plans)
        assertEquals(now + 30 * day, o.until)
        assertEquals("P.sig", o.pass); assertEquals(now + day, o.passExp)
        assertEquals(listOf("a", "b"), o.passes)
    }

    @Test fun completeOrAllMeansFourPlansAndUnknownKeysAreIgnored() {
        assertEquals(Plan.entries.toSet(), AccountPass.plansFrom(JSONArray(listOf("complete"))))
        assertEquals(Plan.entries.toSet(), AccountPass.plansFrom(JSONArray(listOf("ALL"))))
        assertEquals(setOf(Plan.FITNESS), AccountPass.plansFrom(JSONArray(listOf("fitness", "premium", ""))))
        assertEquals(emptySet<Plan>(), AccountPass.plansFrom(null))
    }

    @Test fun errorsMapToOutcomes() {
        assertEquals(Outcome.None, AccountPass.parse(200, """{"plans":[]}"""))
        val lifetime = AccountPass.parse(200, """{"plans":["faith"],"until":0,"pass":"P","exp":4102444800000}""")
        assertTrue(lifetime is Outcome.Granted && lifetime.plans == setOf(Plan.FAITH) && lifetime.until == Long.MAX_VALUE)
        assertEquals(Outcome.SignedOut, AccountPass.parse(401, """{"code":"auth"}"""))
        assertEquals(Outcome.Banned, AccountPass.parse(403, """{"code":"banned"}"""))
        assertEquals(Outcome.SignedOut, AccountPass.parse(403, """{"code":"app_check"}"""))
        assertEquals(Outcome.Unreachable, AccountPass.parse(500, ""))
        assertEquals(Outcome.Unreachable, AccountPass.parse(503, """{"code":"busy"}"""))
        assertEquals(Outcome.Unreachable, AccountPass.parse(200, "<html>"))
        assertEquals(Outcome.Unreachable, AccountPass.parse(null, ""))
    }

    // ── Separation from purchases ───────────────────────────────────────────

    @Test fun anEmptyAnswerOrABanLapsesOnlyTheAccountPlans() {
        val current = mapOf("faith" to now + 10 * day)
        assertEquals(emptyMap<String, Long>(), AccountPass.nextEnds(current, now - day, Outcome.None, now))
        assertEquals(emptyMap<String, Long>(), AccountPass.nextEnds(current, now - day, Outcome.Banned, now))
        // The snapshot keeps every other source exactly as it was.
        val s = LocalAccount.Snapshot(play = mapOf("fitness" to now + 20 * day), passes = mapOf("cycle" to now + 5 * day),
            account = current)
        val lapsed = s.copy(account = AccountPass.nextEnds(s.account, now - day, Outcome.None, now)!!)
        assertEquals(s.play, lapsed.play); assertEquals(s.passes, lapsed.passes)
        assertEquals(0L, lapsed.end(Plan.FAITH))
        assertEquals(now + 20 * day, lapsed.end(Plan.FITNESS))
        assertEquals(now + 5 * day, lapsed.end(Plan.CYCLE))
    }

    @Test fun offlineDoesNotEraseAccountPlansAfterPlayGrace() {
        val current = mapOf("faith" to now + 10 * day)
        assertNull(AccountPass.nextEnds(current, now - day, Outcome.Unreachable, now))
        assertNull(AccountPass.nextEnds(current, now - day, Outcome.SignedOut, now))
        // A connectivity failure cannot revoke the grant. Its own expiry still applies.
        assertNull(AccountPass.nextEnds(current, now - EntStore.OFFLINE_GRACE_MS - 1, Outcome.Unreachable, now))
        assertNull(AccountPass.nextEnds(emptyMap(), 0L, Outcome.Unreachable, now))
    }

    @Test fun aGrantReplacesOnlyTheAccountMap() {
        val g = Outcome.Granted(setOf(Plan.WELLNESS), now + 3 * day, null, 0L, emptyList())
        assertEquals(mapOf("wellness" to now + 3 * day), AccountPass.nextEnds(mapOf("faith" to now + day), 0L, g, now))
        val s = LocalAccount.Snapshot(play = mapOf("wellness" to now + 30 * day), account = mapOf("wellness" to now + 3 * day))
        assertEquals(now + 30 * day, s.end(Plan.WELLNESS))   // the purchase's longer end wins
    }

    @Test fun theAccountMapRoundTripsAndOlderSnapshotsReadEmpty() {
        val s = LocalAccount.Snapshot(displayName = "Ann", play = mapOf("faith" to 5L), account = mapOf("cycle" to 9L))
        val back = LocalAccount.Snapshot.fromJson(s.toJson())
        assertEquals(s, back)
        val old = LocalAccount.Snapshot.fromJson(JSONObject().put("name", "Ann").put("play", JSONObject().put("faith", 5L)))
        assertEquals(emptyMap<String, Long>(), old.account)
        assertEquals(9L, back.toDoc().cycleEndsAt)
    }

    @Test fun playChecksNeverTouchTheAccountGrant() {
        val e = src("data/EntStore.kt")
        val applyPlay = e.substringAfter("suspend fun applyPlay(").substringBefore("// ── Family and Couple")
        assertTrue(applyPlay.contains("it.copy(play = st.ends, renews = renews)"))
        assertFalse(applyPlay.contains("account ="))
        // The content key goes only when no plan of any source runs.
        assertTrue(applyPlay.contains("Plan.entries.none { s.end(it) > now } }) ContentKeys.clear(ctx)"))
        // And the account side never removes a purchase or a seat.
        val a = src("data/AccountPass.kt")
        assertFalse(a.contains("copy(play") || a.contains("copy(passes") || a.contains("ContentPass.forget"))
        assertTrue(a.contains("it.copy(account = next, trialUsedAt ="))
        // Content pass: the account's own slot is the fallback, so a Play "owns nothing" never drops it.
        assertTrue(e.contains("?: AccountPass.cachedPass(ctx)"))
    }

    @Test fun grantedPlansShowGiftNeverPaid() {
        val s = LocalAccount.Snapshot(play = mapOf("fitness" to now + 40 * day), account = mapOf("faith" to now + 10 * day, "fitness" to now + 10 * day))
        assertTrue(AccountPass.isGift(s, Plan.FAITH))
        assertFalse(AccountPass.isGift(s, Plan.FITNESS))   // a purchase runs longer: not a gift
        assertFalse(AccountPass.isGift(s, Plan.CYCLE))
        val p = src("ui/screens/ProfileScreen.kt")
        assertTrue(p.contains("PlanPresentation.profileDetail(ends[p], now, gift(p))"))
        assertTrue(p.contains("!trial && all.all { gift(it) }"))
        assertTrue(PlanPresentation.profileDetail(Long.MAX_VALUE, now, gift = true).startsWith("Gift · "))
        assertFalse(PlanPresentation.profileDetail(Long.MAX_VALUE, now, gift = false).startsWith("Gift · "))
        assertFalse(Regex("\"Paid[ ·\"]").containsMatchIn(p))
    }

    // ── license/redeem ──────────────────────────────────────────────────────

    @Test fun licenseRedeemParsing() {
        assertEquals("""{"code":"GIFT-ABC"}""", WebCheckout.redeemBody("GIFT-ABC"))
        assertEquals(WebCheckout.ServerRedeem.Applied(now + day, false, "Grace Church"),
            WebCheckout.redeemAnswer(200, """{"applied":true,"already":false,"activeUntil":${now + day},"sponsorName":"Grace Church"}"""))
        assertEquals(WebCheckout.ServerRedeem.Applied(0L, true, ""), WebCheckout.redeemAnswer(200, """{"applied":true,"already":true}"""))
        assertEquals(WebCheckout.ServerRedeem.Refused("expired"), WebCheckout.redeemAnswer(400, """{"reason":"expired"}"""))
        assertEquals(WebCheckout.ServerRedeem.Refused("not_found"), WebCheckout.redeemAnswer(404, "{}"))
        assertEquals(WebCheckout.ServerRedeem.Refused("banned"), WebCheckout.redeemAnswer(403, """{"code":"banned"}"""))
        assertTrue(WebCheckout.redeemAnswer(401, """{"code":"auth"}""") is WebCheckout.ServerRedeem.Failed)
        assertTrue(WebCheckout.redeemAnswer(500, "") is WebCheckout.ServerRedeem.Failed)
    }

    @Test fun aCodeGoesToTheAccountThenTheAccountPassIsFetched() {
        assertEquals("account", EntStore.ON_ACCOUNT)
        val vm = src("data/AppViewModel.kt")
        val branch = vm.substringAfter("is LicenseRedeemResult.Error -> {").substringBefore("fun clearLicenseRedeemMessage")
        assertTrue(branch.indexOf("WebCheckout.redeemLicense(code)") < branch.indexOf("AccountPass.refresh("))
        // The account pass is also asked at app start and on the purchase re-check schedule.
        assertTrue(src("HolyStepsApp.kt").contains("AccountPass.refresh(app)"))
        assertTrue(src("data/relay/RelayWorker.kt").contains("AccountPass.refresh(app)"))
        assertTrue(vm.contains("EntitlementGate.recheckDue(AccountPass.checkedAt(app)"))
    }

    // ── The account itself ──────────────────────────────────────────────────

    @Test fun everyInstallHasAnAccountExceptKidsProfiles() {
        assertTrue(FirebaseGate.mayOpen(kids = false))
        assertFalse(FirebaseGate.mayOpen(kids = true))
        val g = src("data/FirebaseGate.kt")
        assertTrue(g.contains("a.signInAnonymously()"))
        // A brand-new account never runs the old move; the move no longer deletes or signs out the account.
        assertTrue(g.indexOf("LocalOnlyMigration.noOldAccount(ctx)") < g.indexOf("a.signInAnonymously()"))
        val m = src("data/LocalOnlyMigration.kt")
        assertFalse(m.contains("v2/migrate/delete")); assertFalse(m.contains("signOutForGood"))
        // The start makes the account after the move.
        val app = src("HolyStepsApp.kt")
        assertTrue(app.indexOf("LocalOnlyMigration.run(app)") < app.indexOf("FirebaseGate.ensureSignedIn(app)"))
        // Teen Mode gets a fresh account; the adult account's grant stays with it.
        val teen = src("data/TeenMode.kt").substringAfter("suspend fun signOutForTeenMode").substringBefore("_needsSignOut.value = false")
        assertTrue(teen.contains("AccountPass.forget(ctx)") && teen.contains("FirebaseGate.ensureSignedIn(ctx)"))
    }

    @Test fun profileWritesGoToTheAccountWithOnlyItsOwnFields() {
        val repo = src("firebase/FirebaseRepository.kt")
        val up = repo.substringAfter("suspend fun upsertPublicProfile(").substringBefore("\n    }\n")
        assertTrue(up.contains("db.collection(\"users\").document(user.uid)"))
        assertTrue(up.contains("SetOptions.merge()"))
        assertTrue(up.contains("if (com.holysteps.app.data.TeenMode.isTeen || com.holysteps.app.data.KidsMode.active) return"))
        val f = com.holysteps.app.firebase.ProfileFields.privateProfile("Ann", 1200, 1L, "1.4.412", true)
        assertEquals(setOf("duelRating", "appVersion", "adultConfirmed"), f.keys)
        // Never a plan, a ban or a grant from the phone.
        for (k in listOf("isPremium", "banned", "adminGrantedPremium", "planEnds", "displayName")) assertFalse(k, f.containsKey(k))
    }

    @Test fun codeEntryShowsInTeenModeAndHidesInKidsProfiles() {
        assertTrue(RedeemEntry.shown(kids = false, viaPlay = false))
        assertFalse(RedeemEntry.shown(kids = false, viaPlay = true))
        assertFalse(RedeemEntry.shown(kids = true, viaPlay = true))
        assertFalse(RedeemEntry.shown(kids = true))
        val gate = "com.holysteps.app.data.RedeemEntry.shown(kids = com.holysteps.app.data.KidsMode.active)"
        for (f in listOf("ui/screens/PricingScreen.kt", "ui/screens/PaywallScreen.kt", "ui/screens/WebPlansPaywall.kt", "ui/screens/ProfileScreen.kt", "ui/screens/ScanInviteDialog.kt")) {
            val t = src(f)
            assertTrue(f, t.contains(gate))
            assertFalse(f, t.contains("RedeemEntry.shown(kids = com.holysteps.app.data.TeenMode"))
        }
        // The Account ID an admin needs is the account's own id.
        assertTrue(src("ui/screens/ProfileScreen.kt").contains("newPlainText(\"HolySteps account ID\", state.accountUid)"))
    }
}
