package com.holysteps.app

import com.holysteps.app.data.PrivacyPromise
import com.holysteps.app.data.SafetyAlert
import com.holysteps.app.data.SafetyBridge
import com.holysteps.app.data.SafetyLogic
import com.holysteps.app.data.SupportReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Base64

/** The second independent review's app fixes (REVIEW-2 M1-M4 and the Android support key), Dec 9 2026. */
class SubpoenaReview2Test {
    private fun src(path: String): String =
        (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()
    private fun es(): org.json.JSONObject =
        org.json.JSONObject((File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText())

    // ── M1: the promise follows the server's flag ─────────────────────────────

    @Test fun promiseShowsTheCaveatUntilTheServerSaysFull() {
        val base = PrivacyPromise.BASE
        val caveat = listOf(base, PrivacyPromise.CAVEAT, SafetyBridge.POLICY)
        assertEquals(caveat, PrivacyPromise.linesFor(olderGroupPosts = false, backupOn = false))
        assertEquals(caveat, PrivacyPromise.linesFor(olderGroupPosts = false, backupOn = false, full = false))
        // The server's switch-over sentence, word for word, in both languages.
        assertTrue(SafetyBridge.POLICY.startsWith("During the switch-over, an SOS or live walk shared with someone on an older version"))
        assertTrue(es().getString(SafetyBridge.POLICY).startsWith("Durante el cambio, un SOS o una caminata en vivo"))
        assertEquals(listOf(base), PrivacyPromise.linesFor(olderGroupPosts = false, backupOn = false, full = true))
        // The website's own words (privacy.html "Our promise").
        assertTrue(PrivacyPromise.CAVEAT.startsWith("Until every phone has updated to the current app version (we will then require the update), older app versions still send group posts"))
        assertTrue(es().getString(PrivacyPromise.CAVEAT).startsWith("Hasta que todos los teléfonos se actualicen"))
        assertEquals("https://holysteps.org/holysteps/api/privacy/promise", PrivacyPromise.PROMISE_URL)
    }

    @Test fun promiseFlagFailsClosed() {
        assertTrue(PrivacyPromise.fullFrom("""{"full":true,"since":1}"""))
        for (b in listOf("""{"full":false}""", """{"full":"true"}""", """{"full":1}""", "{}", "", "<html>", null)) assertFalse("$b", PrivacyPromise.fullFrom(b))
        val day = PrivacyPromise.CACHE_MS
        assertTrue(PrivacyPromise.cachedFull(true, 1_000L, 1_000L + day - 1))
        assertFalse(PrivacyPromise.cachedFull(true, 1_000L, 1_000L + day))       // a day old: caveat until a fresh answer
        assertFalse(PrivacyPromise.cachedFull(true, 0L, 5L))                     // never fetched
        assertFalse(PrivacyPromise.cachedFull(true, 10_000L, 5_000L))            // clock set back
        assertFalse(PrivacyPromise.cachedFull(false, 1_000L, 2_000L))
        // Every screen that shows the promise goes through lines()/text(), which fetch and apply the flag.
        assertTrue(src("data/PrivacyPromise.kt").contains("fun lines(ctx: Context): List<String> {\n        refreshIfStale(ctx)"))
        assertTrue(src("HolyStepsApp.kt").contains("PrivacyPromise.refreshIfStale(this)"))
        assertTrue(src("data/LegalText.kt").contains("PrivacyPromise.CAVEAT"))
    }

    // ── Support key built in ──────────────────────────────────────────────────

    @Test fun productionSupportKeyIsBuiltIn() {
        assertEquals(SupportReport.PRODUCTION_KID, BuildConfig.SUPPORT_KEY_KID)
        val raw = Base64.getUrlDecoder().decode(SupportReport.PRODUCTION_PUB)
        assertEquals(SupportReport.PRODUCTION_KID, SupportReport.kidOf(raw))
        assertTrue(SupportReport.fingerprintOk(SupportReport.PRODUCTION_KID, raw))
        assertFalse(SupportReport.fingerprintOk(SupportReport.PRODUCTION_KID, raw.copyOf().also { it[0] = (it[0] + 1).toByte() }))
        assertTrue(SupportReport.pinned(SupportReport.PRODUCTION_KID))
        val gradle = (File("build.gradle.kts").takeIf { it.exists() } ?: File("app/build.gradle.kts")).readText()
        assertTrue(gradle.contains("\"81850204404eec87\""))
    }

    // ── M3: an SOS and a walk always reach everyone ───────────────────────────

    @Test fun readableCopyIsSentOnlyWhenSomeoneNeedsIt() {
        val card = { kid: Int -> SafetyBridge.Card(kid, true) }
        val members = listOf("me", "a", "b")
        assertFalse(SafetyBridge.needed("me", 2, members, mapOf("a" to card(2), "b" to card(3))))
        assertTrue(SafetyBridge.needed("me", null, members, mapOf("a" to card(2), "b" to card(2))))          // no key here
        assertTrue(SafetyBridge.needed("me", 2, members, mapOf("a" to card(2))))                              // b: older app, no card
        assertTrue(SafetyBridge.needed("me", 2, members, mapOf("a" to card(2), "b" to SafetyBridge.Card(null, false))))   // waiting for the key
        assertTrue(SafetyBridge.needed("me", 2, members, mapOf("a" to card(1), "b" to card(2))))              // a on an older key
        assertFalse(SafetyBridge.needed("me", null, listOf("me"), emptyMap()))                                // nobody to reach
    }

    @Test fun switchOverAlertIsOneRequestWithLegacyFields() {
        val o = SafetyBridge.addLegacy(org.json.JSONObject().put("action", "alert").put("kind", "SOS").put("rid", "R".repeat(24)).put("kid", 3).put("box", "x"),
            " " + "A".repeat(60) + " ", 5.6000049, -0.1900051)
        assertTrue(o.getBoolean("legacy")); assertEquals("A".repeat(40), o.getString("name"))
        assertEquals(5.6, o.getDouble("lat"), 1e-9); assertEquals(-0.19001, o.getDouble("lng"), 1e-9)
        assertEquals(3, o.getInt("kid")); assertEquals("x", o.getString("box"))                 // beside the sealed box, one request
        assertFalse(SafetyBridge.addLegacy(org.json.JSONObject(), "Ama", null, null).has("lat"))
        assertFalse(SafetyBridge.addLegacy(org.json.JSONObject(), "Ama", 0.0, 0.0).has("lat"))
        assertEquals(72 * 3_600_000L, SafetyBridge.LEGACY_TTL_MS)
        val m = src("data/SafetyManager.kt")
        assertTrue(m.contains("if (bridge) SafetyBridge.addLegacy(body, _local.value.myName, op.lat, op.lng)"))
        // A switch-over alert this phone can't open still shows who and where from its readable fields.
        assertTrue(m.contains("if (isSealed && opened == null && d.getString(\"fromUid\").isNullOrBlank())"))
    }

    @Test fun bridgedWalkHasTheReadableFieldsAndAlwaysAnExpiry() {
        val now = 1_000_000_000_000L
        val plain = SafetyLogic.walkDoc("Ama", "WALK", 5.6, -0.19, 8.0, 1.2, 900.0, now, now, now + 2 * 3_600_000L, 0L, false)
        val noKey = SafetyBridge.bridgedWalkDoc(plain, null, now, now + 2 * 3_600_000L)
        assertEquals(plain.keys + setOf("exp", "legacy"), noKey.keys)
        assertEquals(true, noKey["legacy"])
        assertEquals(now + 2 * 3_600_000L, (noKey["exp"] as com.google.firebase.Timestamp).toDate().time)
        val key = com.holysteps.app.data.SealedCrypto.safetyKey("ABCDEFGHJKLMNPQR", "c1", 3)
        val sealed = SafetyLogic.sealedWalkDoc(plain, key, 3, "safetyCircles/c1/walks/me", now, now + 2 * 3_600_000L)
        val both = SafetyBridge.bridgedWalkDoc(plain, sealed, now, now + 2 * 3_600_000L)
        assertEquals(plain.keys + setOf("v", "kid", "box", "at", "exp", "legacy"), both.keys)
        // A long share is cut to 24 hours, inside the rules' 25.
        val far = SafetyBridge.bridgedWalkDoc(plain, null, now, now + 48 * 3_600_000L)
        assertEquals(now + 24 * 3_600_000L, (far["exp"] as com.google.firebase.Timestamp).toDate().time)
    }

    @Test fun oneLineTellsThePersonInBothLanguages() {
        assertEquals("Some of your circle use an older version, so this alert is also sent in a form HolySteps could read, deleted within 72 hours.", SafetyBridge.NOTICE)
        val es = es()
        for (k in listOf(SafetyBridge.NOTICE, SafetyBridge.POLICY, SafetyBridge.UNOPENED_TITLE, SafetyBridge.UNOPENED_HELP, SafetyBridge.UNOPENED_NAME))
            assertTrue(k, es.has(k) && es.getString(k).isNotBlank())
        val ui = src("ui/screens/SafetyScreens.kt")
        assertTrue(ui.contains("SafetyBridge.NOTICE") && ui.contains("BridgeNotice()"))
        assertTrue(src("data/LegalText.kt").contains("SafetyBridge.POLICY"))
    }

    // ── M4: a new key number, and no SOS is ever dropped ──────────────────────

    @Test fun lostKeyMakesANewKeyNumberNeverAnOldOne() {
        assertEquals(0, SafetyLogic.freshKid(emptyList()))
        assertEquals(1, SafetyLogic.freshKid(listOf(0, 0)))
        assertEquals(6, SafetyLogic.freshKid(listOf(2, 5, 0)))
        assertEquals(0, SafetyLogic.freshKid(listOf(-1)))
        val m = src("data/SafetyManager.kt")
        assertFalse(m.contains("SealedKeys.put(app, keyId(cid), 0, PairCrypto.newSecret())"))
        assertTrue(m.contains("SafetyLogic.freshKid(seen)"))
    }

    @Test fun twinsShowOnceAndAnUnopenableSosIsNeverDropped() {
        // Readable twin of an alert opened here: skipped (the sealed one has the name).
        assertTrue(SafetyBridge.skip(sealed = false, opened = false, alertId = "uidA_RID1", openedRids = setOf("RID1"), plainRids = setOf("RID1")))
        // Sealed alert this phone can't open, with a readable twin: the twin (with the place) shows instead.
        assertTrue(SafetyBridge.skip(sealed = true, opened = false, alertId = "abc_RID1", openedRids = emptySet(), plainRids = setOf("RID1")))
        // Sealed alert this phone can't open and no twin: shown.
        assertFalse(SafetyBridge.skip(sealed = true, opened = false, alertId = "abc_RID2", openedRids = emptySet(), plainRids = setOf("RID1")))
        assertFalse(SafetyBridge.skip(sealed = true, opened = true, alertId = "abc_RID1", openedRids = setOf("RID1"), plainRids = setOf("RID1")))
        assertFalse(SafetyBridge.skip(sealed = false, opened = false, alertId = "noUnderscore", openedRids = setOf("noUnderscore"), plainRids = emptySet()))
        // The feed shows it as "someone in your circle", it stays active, and no one else's SAFE clears it.
        val now = 10_000_000L
        val feed = listOf(
            SafetyAlert("abc_RID2", "", SafetyBridge.UNOPENED_NAME, "SOS", now - 60_000, null, null, unopened = true),
            SafetyAlert("def_RID3", "", SafetyBridge.UNOPENED_NAME, "SAFE", now - 30_000, null, null, unopened = true),
        )
        val active = SafetyLogic.activeAlerts(feed, now)
        assertEquals(1, active.size); assertEquals("SOS", active.values.single().kind)
        val m = src("data/SafetyManager.kt")
        assertTrue(m.contains("return@mapNotNull SafetyAlert(d.id, \"\", SafetyBridge.UNOPENED_NAME, kind, at, null, null, unopened = true)"))
        assertTrue(SafetyBridge.UNOPENED_HELP.contains("latest version of HolySteps") && SafetyBridge.UNOPENED_HELP.contains("call you"))
    }
}
