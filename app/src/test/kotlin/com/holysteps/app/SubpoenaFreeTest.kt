package com.holysteps.app

import com.holysteps.app.data.AiProxy
import com.holysteps.app.data.ChatMessage
import com.holysteps.app.data.DocJson
import com.holysteps.app.data.HabitCircleDoc
import com.holysteps.app.data.InstallAttribution
import com.holysteps.app.data.InviteLinks
import com.holysteps.app.data.LinkCode
import com.holysteps.app.data.PairCrypto
import com.holysteps.app.data.ReadingNoteDoc
import com.holysteps.app.data.Recovery
import com.holysteps.app.data.SafetyLogic
import com.holysteps.app.data.SealedCrypto
import com.holysteps.app.data.SupportReport
import com.holysteps.app.data.TestimonyPostDoc
import com.holysteps.app.data.TrustDays
import com.holysteps.app.data.Vault
import com.holysteps.app.firebase.FirebaseRepository
import com.holysteps.app.firebase.SealedGroups
import com.holysteps.app.ui.screens.BackupOnboarding
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Base64

/** The subpoena-free guarantees (1.4.392): what the app sends and stores holds no IP trail, no author uid, no plaintext. */
class SubpoenaFreeTest {
    private fun src(path: String): String =
        (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()
    private fun main(path: String): File = File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$path")

    // ── Activity logs ───────────────────────────────────────────────────────

    @Test fun noOpenCloseLogNoHelloNoScreenTimeline() {
        assertFalse("the open/close security log is gone", main("data/SecurityLog.kt").exists())
        assertFalse(src("MainActivity.kt").contains("SecurityLog"))
        val t = src("data/AppTelemetry.kt")
        for (bad in listOf("/app/hello", "/app/screens", "Vault.request", "HttpURLConnection", "installId(")) assertFalse(bad, t.contains(bad))
        // The usage counts never go with a sign-in any more.
        assertTrue(src("data/FeatureUse.kt").contains("val token: String? = null"))
    }

    @Test fun trustReportCarriesOneRoundedNumberNotDays() {
        val r = src("security/TrustReporter.kt")
        assertFalse(r.contains("put(\"days\""))
        val summary = (1..8).associate { "2026-12-0$it" to (10_400 to 1_000) }
        assertEquals(9_000, TrustDays.unverifiedDaily(summary, "2026-12-09"))
        assertNull(TrustDays.unverifiedDaily(summary.entries.take(4).associate { it.key to it.value }, "2026-12-09"))
    }

    @Test fun installAttributionIsCountsOnly() {
        val o = InstallAttribution.countBody(mapOf("utm_source" to "ig", "utm_campaign" to "advent", "r" to "AB12CD", "hsv" to "hsv_x"), "friend", install = true)
        assertTrue(o.getBoolean("countsOnly"))
        for (bad in listOf("visitorId", "installReferrer", "ref", "uid", "installId", "device")) assertFalse(bad, o.has(bad))
        assertEquals("advent", o.getString("campaign"))
        assertFalse(src("data/InstallAttribution.kt").contains("Authorization"))
    }

    // ── AI and recovery ─────────────────────────────────────────────────────

    @Test fun aiChatSendsNoBirthYearHealthOrAccount() {
        val body = JSONObject(AiProxy.body("You are kind.", listOf(ChatMessage(id = "1", role = "user", content = "Hi")), 1990)!!)
        assertTrue(body.getBoolean("ageConfirmed"))
        for (bad in listOf("birthYear", "healthContext", "healthConsent", "uid", "accountId")) assertFalse(bad, body.has(bad))
        assertFalse(com.holysteps.app.data.AiDataUse.mayUseHealth(true, true, true))
    }

    @Test fun recoveryCodeIsNeverEnrolledAndEscrowEndsOnlyAfterShown() {
        assertFalse(Recovery.enrollBody("a@b.co").has("code"))
        assertFalse(Recovery.mayDeleteEscrow(farewellShown = false))
        assertTrue(Recovery.mayDeleteEscrow(farewellShown = true))
        assertTrue(src("data/Recovery.kt").contains("/recovery/escrow/delete"))
    }

    // ── Sealed groups ───────────────────────────────────────────────────────

    @Test fun sealedBoxesOpenOnlyAtTheirPathWithTheGroupKey() {
        val secret = PairCrypto.newSecret()
        val k = SealedCrypto.groupKey(secret, "g".repeat(20), 0)
        val box = SealedCrypto.seal(k, JSONObject().put("text", "pray for my mom"), "sg/ggggggggggggggggggggg/items/a")
        assertFalse("ciphertext only", String(Base64.getDecoder().decode(box)).contains("pray"))
        assertEquals("pray for my mom", SealedCrypto.open(k, box, "sg/ggggggggggggggggggggg/items/a")?.optString("text"))
        assertNull(SealedCrypto.open(k, box, "sg/ggggggggggggggggggggg/items/b"))
        assertNull(SealedCrypto.open(SealedCrypto.groupKey(secret, "g".repeat(20), 1), box, "sg/ggggggggggggggggggggg/items/a"))
        val t = SealedCrypto.tag("SEED", "gid", "ci", "2026-12-09", "uid1")
        assertTrue(Regex("^[0-9a-f]{12}$").matches(t))
        assertEquals(t, SealedCrypto.tag("SEED", "gid", "ci", "2026-12-09", "uid1"))
    }

    @Test fun keyRotationWrapsTheNewSecretToOneMember() {
        val member = SealedCrypto.newKeyPair()
        assertEquals(88, member.pub.length)
        val w = SealedCrypto.wrap("NEWSECRETNEWSECR", member.pub, "gid", 2, "u1", "sg/gid/keyring/2_u1")!!
        assertEquals("NEWSECRETNEWSECR", SealedCrypto.unwrap(member.priv, w.first, w.second, "gid", 2, "u1", "sg/gid/keyring/2_u1"))
        assertNull(SealedCrypto.unwrap(SealedCrypto.newKeyPair().priv, w.first, w.second, "gid", 2, "u1", "sg/gid/keyring/2_u1"))
    }

    @Test fun groupDocsCarryNoPlaintextNamesOrContent() {
        val g = src("firebase/SealedGroups.kt")
        // The group doc's only fields (CONTRACT.md 2.1).
        assertTrue(g.contains("\"v\" to 2, \"memberUids\" to listOf(uid), \"ownerUid\" to uid, \"inviteCode\" to code, \"gate\" to gate, \"keyEpoch\" to 0"))
        val repo = src("firebase/FirebaseRepository.kt")
        for (bad in listOf("\"memberNames\" to FieldValue", "collection(\"postOwners\").document(post.id), mapOf(\"uid\"", "\"createdBy\" to uid")) assertFalse(bad, repo.contains(bad))
        // Invite codes for sealed groups name no creator and expire.
        assertTrue(g.contains("mapOf(\"type\" to \"sg\", \"targetId\" to gid, \"createdAt\" to t, \"exp\" to exp(30.0))"))
    }

    @Test fun docJsonRoundTripsTheScreensModels() {
        val h = HabitCircleDoc(name = "Morning prayer", habit = "Pray 5 minutes", days = 21, startDate = "2026-12-01")
        val back = DocJson.fromJson(DocJson.toJson(h, setOf("memberUids", "inviteCode", "ownerUid")), HabitCircleDoc::class.java, mapOf("memberUids" to listOf("a", "b")))
        assertEquals(h.copy(memberUids = listOf("a", "b")), back)
        val n = DocJson.fromJson(SealedGroups.normalize(JSONObject().put("from", "u9").put("name", "Ana").put("text", "Amen").put("day", 3)), ReadingNoteDoc::class.java)
        assertEquals("u9", n.uid); assertEquals("Ana", n.name); assertEquals(3L, n.day)
    }

    @Test fun invitesCarryTheKeyOnlyAfterTheHash() {
        val url = InviteLinks.url("CIRCLE-ABCDEFGHJK-ABCDEFGHJKLMNPQR")
        assertEquals("https://holysteps.org/join#c=CIRCLE-ABCDEFGHJK&k=ABCDEFGHJKLMNPQR", url)
        assertEquals("CIRCLE-ABCDEFGHJK-ABCDEFGHJKLMNPQR", InviteLinks.parse(url)?.code)
        val inv = SealedGroups.parseInvite("https://holysteps.org/join?c=CIRCLE-ABCDEFGHJK#g=AAAAAAAAAAAAAAAAAAAA&k=ABCDEFGHJKLMNPQR&e=2", "CIRCLE")!!
        assertEquals("CIRCLE-ABCDEFGHJK", inv.code); assertEquals("ABCDEFGHJKLMNPQR", inv.secret); assertEquals(2, inv.epoch)
        assertNotNull(SealedGroups.parseInvite("circle-abcdefghjk-abcdefghjklmnpqr", "CIRCLE"))
        assertNull("a bare code carries no key", SealedGroups.parseInvite("CIRCLE-ABCDEFGHJK", "CIRCLE"))
    }

    // ── Prayer Wall ─────────────────────────────────────────────────────────

    @Test fun wallPostsHoldNoAuthorUidOnlyATokenHash() {
        val token = SealedCrypto.newToken()
        assertEquals(43, token.length)
        val ah = SealedCrypto.authorHash(token)
        assertTrue(Regex("^[0-9a-f]{64}$").matches(ah))
        val f = FirebaseRepository.wallPostFields(TestimonyPostDoc(authorKey = "k", authorName = "Ana", anonymous = true, text = "Pray"), ah,
            com.google.firebase.Timestamp(java.util.Date(0)))
        for (bad in listOf("authorKey", "authorUid", "uid", "reportCount")) assertFalse(bad, f.containsKey(bad))
        assertEquals("", f["authorName"]); assertEquals(2, f["v"]); assertEquals(ah, f["ah"])
        val repo = src("firebase/FirebaseRepository.kt")
        // Owner records and the praying list are only read (to adopt them) and deleted, never written.
        for (bad in listOf("batch.set(db.collection(\"testimonyOwners\")", "batch.set(db.collection(\"commentOwners\")", "batch.set(mine, mapOf(\"createdAt\"")) assertFalse(bad, repo.contains(bad))
    }

    // ── Walk Safety ─────────────────────────────────────────────────────────

    @Test fun liveWalkAndSosAreSealed() {
        val k = SealedCrypto.safetyKey("ABCDEFGHJKLMNPQR", "circle1", 0)
        val plain = SafetyLogic.walkDoc("Ana", "WALK", 40.71234, -74.00567, 8.0, 1.2, 900.0, 1L, 2L, 3_600_000L, 0L, false)
        val doc = SafetyLogic.sealedWalkDoc(plain, k, 0, "safetyCircles/circle1/walks/u1", 1_000L, 3_600_000L)
        assertEquals(setOf("v", "kid", "box", "at", "exp"), doc.keys)
        val opened = SealedCrypto.open(k, doc["box"] as String, "safetyCircles/circle1/walks/u1")!!
        assertEquals(40.71234, opened.getDouble("lat"), 1e-9)
        assertEquals("Ana", SafetyLogic.walkFromSealed("u1", opened)?.name)
        val box = SafetyLogic.sealedAlertBox(k, "safetyCircles/circle1/alerts", "u1", "Ana", 40.7, -74.0)
        assertEquals(40.7, SealedCrypto.open(k, box, "safetyCircles/circle1/alerts")!!.getDouble("lat"), 1e-9)
        assertFalse(src("data/SafetyManager.kt").contains("body.put(\"lat\", op.lat)"))
        assertEquals(Triple("ABCD2345", "ABCDEFGHJKLMNPQR", 0), SafetyLogic.parseSealedInvite("ABCD-2345-ABCDEFGHJKLMNPQR"))
    }

    // ── Link, support, backup ───────────────────────────────────────────────

    @Test fun linkRelayTokenMatchesTheServerAndNeedsNoSignIn() {
        val k = ByteArray(32) { it.toByte() }
        val expect = Base64.getUrlEncoder().withoutPadding().encodeToString(
            javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(k, "HmacSHA256")) }.doFinal("hs-link-phone-v2".toByteArray()))
        assertEquals(expect, LinkCode.phoneToken(k))
        assertTrue(src("data/ComputerLink.kt").contains("\"X-HS-Link-Token\" to LinkCode.phoneToken(code.key)"))
    }

    @Test fun supportReportOpensOnlyWithTheSupportPrivateKey() {
        val support = SealedCrypto.newKeyPair()
        val plain = JSONObject().put("app", "android 1.4.392").put("problems", org.json.JSONArray(listOf("audio_failed")))
        val s = SupportReport.seal(SupportReport.SupportKey("k1", support.pub), plain)!!
        // What the admin inbox does in the browser.
        val shared = javax.crypto.KeyAgreement.getInstance("ECDH").apply {
            init(java.security.KeyFactory.getInstance("EC").generatePrivate(java.security.spec.PKCS8EncodedKeySpec(support.priv)))
            doPhase(SealedCrypto.decodePub(s.epk)!!, true)
        }.generateSecret()
        val key = Vault.hmac(Vault.sha256("holysteps-support-v1|".toByteArray() + shared), "support|k1|${s.epk}")
        val opened = Vault.open(key, Base64.getDecoder().decode(s.box), SupportReport.AAD)!!
        assertEquals("android 1.4.392", JSONObject(String(opened)).getString("app"))
        assertTrue(s.qrText().startsWith("HSSUP1.k1."))
    }

    @Test fun backupReminderComesOnceAWeekLaterWhileBackupIsOff() {
        val week = 7L * 24 * 3_600_000L
        assertFalse(BackupOnboarding.dueRule(1_000L + week, reminded = false, backupOn = false, now = 1_000L))
        assertTrue(BackupOnboarding.dueRule(1_000L + week, reminded = false, backupOn = false, now = 1_000L + week))
        assertFalse(BackupOnboarding.dueRule(1_000L + week, reminded = true, backupOn = false, now = 2 * week))
        assertFalse(BackupOnboarding.dueRule(1_000L + week, reminded = false, backupOn = true, now = 2 * week))
        assertTrue(BackupOnboarding.PROMISE.startsWith("We can't hand over what we don't have."))
    }

    @Test fun reportsNeverNameTheAuthor() {
        val f = com.holysteps.app.data.ContentReports.fields("me", com.holysteps.app.data.ReportKind.SG_ITEM, com.holysteps.app.data.ReportReason.SPAM,
            "sg/AAAAAAAAAAAAAAAAAAAA/items/abc", "someoneElse", "text", "")!!
        assertEquals("", f["authorUid"])
    }
}
