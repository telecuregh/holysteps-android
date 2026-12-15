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
import com.holysteps.app.data.X25519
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
        val body = JSONObject(AiProxy.body(AiProxy.Kind.CHAT, listOf(ChatMessage(id = "1", role = "user", content = "Hi")), 1990)!!)
        assertTrue(body.getBoolean("ageConfirmed"))
        for (bad in listOf("birthYear", "healthContext", "healthConsent", "uid", "accountId")) assertFalse(bad, body.has(bad))
        assertFalse(com.holysteps.app.data.AiDataUse.mayUseHealth(true, true, true))
    }

    @Test fun recoveryCodeIsNeverEnrolledAndEscrowEndsOnlyAfterShown() {
        // The server answers enroll/verify with 410 (recovery email retired): no source file may call them (as iPhone),
        // and sign-up asks for no email.
        val all = main("").walkTopDown().filter { it.isFile && it.extension == "kt" }.joinToString("\n") { it.readText() }
        for (gone in listOf("/recovery/enroll", "/recovery/verify", "RecoveryEmailSteps", "Recovery.saveEmail")) assertFalse(gone, all.contains(gone))
        assertFalse(src("ui/screens/AccountScreen.kt").contains("RecoveryEmailField("))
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
        val box = SafetyLogic.sealedAlertBox(k, "safetyCircles/circle1/alerts", "u1", "Ana", 40.7, -74.0, "SOS", 5_000L, "r1")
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

    @Test fun safetyInviteLinkCarriesKeyAndEpochLikeIphone() {
        // iPhone and Android make and read the same link: c=CODE&t=safety&k=SECRET[&e=KID], all after "#".
        assertEquals("https://holysteps.org/join#c=ABCD2345&t=safety&k=ABCDEFGHJKLMNPQR", InviteLinks.url("ABCD2345-ABCDEFGHJKLMNPQR", "safety"))
        val link = InviteLinks.url("ABCD2345-ABCDEFGHJKLMNPQR-3", "safety")
        assertEquals("https://holysteps.org/join#c=ABCD2345&t=safety&k=ABCDEFGHJKLMNPQR&e=3", link)
        assertEquals(Triple("ABCD2345", "ABCDEFGHJKLMNPQR", 3), SafetyLogic.parseSealedInvite(link))
        // Opened from the link, the join screen gets CODE-SECRET-KID (the epoch isn't lost on the way).
        val opened = InviteLinks.parse(link)!!
        assertEquals("safety", opened.kind)
        assertEquals(Triple("ABCD2345", "ABCDEFGHJKLMNPQR", 3), SafetyLogic.parseSealedInvite(opened.code))
        assertEquals(Triple("ABCD2345", "ABCDEFGHJKLMNPQR", 0), SafetyLogic.parseSealedInvite(InviteLinks.parse("https://holysteps.org/join#c=ABCD2345&t=safety&k=ABCDEFGHJKLMNPQR")!!.code))
    }

    @Test fun pairAndChurchInvitesUseTheV2ShapeWithNoCreator() {
        // CONTRACT.md 2.2 (integration, Dec 9): {v:2, type, targetId, createdAt, exp} and no createdBy, so new pairings and
        // churches keep working once SUBPOENA:LEGACY_WRITES is off. A church's new code goes in one batch with the church.
        val repo = src("firebase/FirebaseRepository.kt")
        assertTrue(repo.contains("\"v\" to 2, \"type\" to type, \"targetId\" to targetId, \"createdAt\" to System.currentTimeMillis(), \"exp\" to sealedGroups.exp(30.0)"))
        assertFalse(repo.contains("createdBy = createdBy"))
        assertFalse(Regex("""createInviteCode\([^)]*, uid\)""").containsMatchIn(repo))
        assertTrue(repo.contains(".set(db.collection(\"inviteCodes\").document(code), inviteV2Fields(\"church\", churchId))"))
    }

    // Shared vectors (integration, Dec 9): the same numbers are in server-fix test/subpoenaFree.test.ts and iOS
    // SubpoenaFreeTests.swift, so the three can't drift apart again.
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

    @Test fun linkTokenSharedVector() {
        val k = ByteArray(32) { it.toByte() }                      // 00 01 .. 1f
        assertEquals("2iTR2k-SmWyYufRaZg61I4fZybXJl6Dcuf6TxLPMoeQ", LinkCode.phoneToken(k))
        // The browser's side and the hashes it registers (POST /sync/session {v:2, webHash, phoneHash}).
        val web = Base64.getUrlEncoder().withoutPadding().encodeToString(
            javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(k, "HmacSHA256")) }.doFinal("hs-link-web-v2".toByteArray()))
        assertEquals("A2ml3VXBjKkpwZEwHjYHyjlJTYbJk2zOUwYGa2bKfWA", web)
        fun sha(t: String) = Vault.sha256(t.toByteArray(Charsets.US_ASCII)).joinToString("") { "%02x".format(it) }
        assertEquals("bb9c0f9e7b873490b62482348d59dcce3c92edba0d95ddd23332f62aac8026a9", sha(LinkCode.phoneToken(k)))
        assertEquals("7fe0e660e8f87502a374555095b918e12e4c58e1f6c7048132d657a71dd3b608", sha(web))
    }

    @Test fun x25519MatchesRfc7748() {
        val a = hex("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a")
        val b = hex("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb")
        assertEquals("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a", X25519.publicKey(a).joinToString("") { "%02x".format(it) })
        assertEquals("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f", X25519.publicKey(b).joinToString("") { "%02x".format(it) })
        assertEquals("4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742",
            X25519.shared(a, X25519.publicKey(b))!!.joinToString("") { "%02x".format(it) })
        assertNull(X25519.shared(a, ByteArray(32)))                 // a small-order key gives no secret
    }

    @Test fun supportReportMatchesTheServerFormat() {
        // Fixed keys and iv: the server's supportReports.ts gives exactly this envelope (and the console opens it).
        val key = SupportReport.SupportKey("aaa8fff703b50b22", "B6N8vBQgk8i3VdwbEOhstCY3StFqqFPtC9_AsrhtHHw")
        assertEquals(key.kid, SupportReport.kidOf(Base64.getUrlDecoder().decode(key.pub)))
        val s = SupportReport.sealBytes(key, """{"v":1,"note":"test vector"}""".toByteArray(),
            hex("404142434445464748494a4b4c4d4e4f505152535455565758595a5b5c5d5e5f"), ByteArray(12) { 7 })!!
        assertEquals("eaYx7t4b-cmPEgMs3q3Q56B5OY_HhriMyEbsia-FpRo", s.epk)
        assertEquals("BwcHBwcHBwcHBwcH", s.iv)
        assertEquals("o8hjRNYpOh9kManrAUEAW5hxu7Ut4ltmO_g4qg3DRlGzErDwP0fkr7x266Y", s.ct)
        assertEquals(setOf("v", "kid", "epk", "iv", "ct"), JSONObject(s.qrText()).keys().asSequence().toSet())
        // A random seal opens with the support private key (as the console does), and a wrong kid is refused.
        val supD = hex("0102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f20")
        val r = SupportReport.seal(key, JSONObject().put("app", "android 1.4.392"))!!
        val epk = Base64.getUrlDecoder().decode(r.epk)
        val k = SupportReport.hkdf(X25519.shared(supD, epk)!!, epk + Base64.getUrlDecoder().decode(key.pub), SupportReport.INFO.toByteArray())
        val plain = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding").run {
            init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(k, "AES"), javax.crypto.spec.GCMParameterSpec(128, Base64.getUrlDecoder().decode(r.iv)))
            updateAAD("${SupportReport.INFO}|${key.kid}".toByteArray()); doFinal(Base64.getUrlDecoder().decode(r.ct))
        }
        assertEquals("android 1.4.392", JSONObject(String(plain)).getString("app"))
        assertNull(SupportReport.seal(key.copy(kid = "0000000000000000"), JSONObject()))
        val src = src("data/SupportReport.kt")
        assertTrue(src.contains("/holysteps/api/support-report/key") && src.contains("\"https://holysteps.org/holysteps/api/support-report\""))
    }

    @Test fun backupReminderComesOnceAWeekLaterWhileBackupIsOff() {
        val week = 7L * 24 * 3_600_000L
        assertFalse(BackupOnboarding.dueRule(1_000L + week, reminded = false, backupOn = false, now = 1_000L))
        assertTrue(BackupOnboarding.dueRule(1_000L + week, reminded = false, backupOn = false, now = 1_000L + week))
        assertFalse(BackupOnboarding.dueRule(1_000L + week, reminded = true, backupOn = false, now = 2 * week))
        assertFalse(BackupOnboarding.dueRule(1_000L + week, reminded = false, backupOn = true, now = 2 * week))
        assertTrue(BackupOnboarding.PROMISE.startsWith("We keep as little as we can."))
    }

    @Test fun reportsNeverNameTheAuthor() {
        val f = com.holysteps.app.data.ContentReports.fields("me", com.holysteps.app.data.ReportKind.SG_ITEM, com.holysteps.app.data.ReportReason.SPAM,
            "sg/AAAAAAAAAAAAAAAAAAAA/items/abc", "someoneElse", "text", "")!!
        assertEquals("", f["authorUid"])
    }

    // ── Review fixes (Dec 9, REVIEW.md) ────────────────────────────────────

    @Test fun sosBoxIsBoundToItsAlert() {
        val k = SealedCrypto.safetyKey("ABCDEFGHJKLMNPQR", "circle1", 0)
        val at = 1_000_000_000L
        val box = SealedCrypto.open(k, SafetyLogic.sealedAlertBox(k, "safetyCircles/circle1/alerts", "u1", "Ana", null, null, "SOS", at, "r1"),
            "safetyCircles/circle1/alerts")!!
        assertEquals("SOS", box.getString("kind")); assertEquals(at, box.getLong("at")); assertEquals("r1", box.getString("rid"))
        assertTrue(SafetyLogic.alertBoxValid(box, "SOS", at + 2_000L, "u1_r1", at + 60_000L))
        // Relabeled SAFE <-> SOS, or under another request id: refused.
        assertFalse(SafetyLogic.alertBoxValid(box, "SAFE", at + 2_000L, "u1_r1", at + 60_000L))
        assertFalse(SafetyLogic.alertBoxValid(box, "SOS", at + 3_600_000L, "u1_r9", at + 3_600_000L))
        assertFalse(SafetyLogic.alertBoxValid(box, "SOS", at + 1_000L, "u1_r2", at + 60_000L))
        // An older app's box (no kind/at inside) only while the alert itself is within its 72 hours.
        val legacy = JSONObject().put("from", "u1").put("name", "Ana")
        assertEquals(SafetyLogic.AlertCheck.UNVERIFIED, SafetyLogic.checkAlertBox(legacy, "SOS", at, "auto", at + 60_000L))
        assertFalse(SafetyLogic.alertBoxValid(legacy, "SOS", at, "auto", at + 73 * 3_600_000L))
        assertTrue(src("data/SafetyManager.kt").contains("SafetyLogic.checkAlertBox(it, kind, at, d.id, nowMs(), seenAlertRids)"))
        assertTrue(src("data/SafetyManager.kt").contains("val since = nowMs() - SafetyLogic.ALERT_FEED_MS"))
    }

    /**
     * The sender's phone clock can be hours off; the box's sealed time is judged only against the server's alert time,
     * and a clock gap alone never hides an SOS (CONTRACT 2.6 requests, "SOS clock gap").
     */
    @Test fun sosIsNeverHiddenByAClockGap() {
        val k = SealedCrypto.safetyKey("ABCDEFGHJKLMNPQR", "circle1", 0)
        val server = 1_800_000_000_000L
        val hour = 3_600_000L
        fun sealed(at: Long, kind: String = "SOS", rid: String = "r1") = SealedCrypto.open(k,
            SafetyLogic.sealedAlertBox(k, "safetyCircles/circle1/alerts", "u1", "Ana", 40.7, -74.0, kind, at, rid), "safetyCircles/circle1/alerts")!!
        // The receiver's own clock plays no part in the time check: try it far ahead and far behind too.
        for (now in listOf(server + 60_000L, server + 50 * hour, server - 30 * hour)) {
            // Sender's clock 2 hours behind, 2 hours ahead, 11 hours off: shown, in step.
            assertEquals(SafetyLogic.AlertCheck.OK, SafetyLogic.checkAlertBox(sealed(server - 2 * hour), "SOS", server, "p_r1", now))
            assertEquals(SafetyLogic.AlertCheck.OK, SafetyLogic.checkAlertBox(sealed(server + 2 * hour), "SOS", server, "p_r1", now))
            assertEquals(SafetyLogic.AlertCheck.OK, SafetyLogic.checkAlertBox(sealed(server - 11 * hour), "SOS", server, "p_r1", now))
            assertEquals(SafetyLogic.AlertCheck.OK, SafetyLogic.checkAlertBox(sealed(server + 11 * hour), "SOS", server, "p_r1", now))
            // A bigger gap still shows, marked "Time may be off".
            assertEquals(SafetyLogic.AlertCheck.TIME_OFF, SafetyLogic.checkAlertBox(sealed(server - 30 * hour), "SOS", server, "p_r1", now))
            assertEquals(SafetyLogic.AlertCheck.TIME_OFF, SafetyLogic.checkAlertBox(sealed(server + 5 * 24 * hour), "SOS", server, "p_r1", now))
        }
        // Replays: sealed more than 72 h before the server's time, or a request id already shown under another alert.
        assertEquals(SafetyLogic.AlertCheck.REJECT, SafetyLogic.checkAlertBox(sealed(server - 73 * hour), "SOS", server, "p_r1", server))
        val seen = mapOf("r1" to "q_r1")
        assertEquals(SafetyLogic.AlertCheck.REJECT, SafetyLogic.checkAlertBox(sealed(server - 2 * hour), "SOS", server, "p_r1", server, seen))
        assertEquals("the same alert seen again is still shown", SafetyLogic.AlertCheck.OK,
            SafetyLogic.checkAlertBox(sealed(server - 2 * hour), "SOS", server, "q_r1", server, seen))
        // Kind mismatch (a SAFE relabeled as an SOS, and back), and a request id that isn't the alert id's: refused.
        assertEquals(SafetyLogic.AlertCheck.REJECT, SafetyLogic.checkAlertBox(sealed(server, kind = "SAFE"), "SOS", server, "p_r1", server))
        assertEquals(SafetyLogic.AlertCheck.REJECT, SafetyLogic.checkAlertBox(sealed(server), "SAFE", server, "p_r1", server))
        assertEquals(SafetyLogic.AlertCheck.REJECT, SafetyLogic.checkAlertBox(sealed(server), "SOS", server, "p_r2", server))
        assertTrue(src("ui/screens/SafetyScreens.kt").contains("if (a.timeOff)"))
    }

    @Test fun supportKeyIsPinnedAndFailsClosed() {
        assertTrue(SupportReport.pinned("aaa8fff703b50b22", "aaa8fff703b50b22"))
        assertFalse(SupportReport.pinned("aaa8fff703b50b22", "bbb8fff703b50b22"))   // the server swapped the key
        assertFalse(SupportReport.pinned("aaa8fff703b50b22", ""))                   // nothing pinned: send nothing
        assertFalse(SupportReport.pinned("", ""))
        val s = src("data/SupportReport.kt")
        assertTrue(s.contains("if (!pinned(kid) || !fingerprintOk(kid, raw))") && s.contains("c.responseCode == 409"))
    }

    @Test fun onlyTheStewardHandsOutKeys() {
        assertTrue(SealedGroups.stewardRule("ama", listOf("ama", "efua"), "ama", emptyList()))
        assertFalse(SealedGroups.stewardRule("efua", listOf("ama", "efua"), "ama", emptyList()))
        assertTrue(SealedGroups.stewardRule("efua", listOf("ama", "efua"), "ama", listOf("efua")))
        assertTrue(SealedGroups.stewardRule("efua", listOf("efua", "kofi"), "ama", emptyList()))     // the owner has gone
        assertFalse(SealedGroups.stewardRule("mallory", listOf("ama"), "ama", listOf("mallory")))   // not a member
        val g = src("firebase/SealedGroups.kt")
        assertTrue(g.contains("if (!g.isSteward(me)) return"))
        assertTrue(src("data/SafetyManager.kt").contains("SealedGroups.stewardRule(me, members, ownerUid, emptyList())"))
    }

    @Test fun movedGroupsKeepTheirPointerAndJoiningIsFree() {
        val g = src("firebase/SealedGroups.kt")
        // Each open refreshes exp and code; a lost pointer is re-made to the same group, not a second one.
        assertTrue(g.contains("runCatching { refreshPointer(gid) }"))
        assertTrue(g.contains("cur.getString(\"to\") == gid -> ref.update(fields).await()"))
        assertTrue(g.contains("if (!ptr.exists() && known != null)"))
        // A mover without the plan still moves the group (gate 0).
        assertTrue(g.contains("create(uid, kind, prefix, JSONObject(m.toString()), card, 0)"))
    }

    @Test fun liveRoomsInSealedGroupsSendTheSealedIdAndTheOldOne() {
        val moved = com.holysteps.app.live.LiveGroup.sealed(com.holysteps.app.live.LiveGroupType.CYCLE, "Gq7Lm2Xc9Vb4Nk8Pz3Rw", "Circle", "ama", "cycleCircles/old123")
        val b = com.holysteps.app.live.LiveApi.body("join", moved, "room01")
        assertEquals("sg", b.getString("gt")); assertEquals("Gq7Lm2Xc9Vb4Nk8Pz3Rw", b.getString("gid"))
        assertEquals("cycle", b.getString("lgt")); assertEquals("old123", b.getString("lgid")); assertEquals("room01", b.getString("rid"))
        assertEquals(listOf("sg/Gq7Lm2Xc9Vb4Nk8Pz3Rw/liveRooms", "cycleCircles/old123/liveRooms"), moved.roomCollections)
        val fresh = com.holysteps.app.live.LiveGroup.sealed(com.holysteps.app.live.LiveGroupType.HABIT, "Gq7Lm2Xc9Vb4Nk8Pz3Rw", "H")
        val f = com.holysteps.app.live.LiveApi.body("create", fresh)
        assertEquals("sg", f.getString("gt")); assertFalse(f.has("lgid"))
        // An old-group pointer of another kind is never sent as this group's old id.
        assertNull(com.holysteps.app.live.LiveGroup.sealed(com.holysteps.app.live.LiveGroupType.HABIT, "Gq7Lm2Xc9Vb4Nk8Pz3Rw", "H", movedFrom = "cycleCircles/x").legacyId)
        assertEquals(com.holysteps.app.live.LiveGroupType.CYCLE to true, com.holysteps.app.live.LiveGroupType.parseCt("sg-cycle"))
        assertEquals(com.holysteps.app.live.LiveGroupType.FAITH to false, com.holysteps.app.live.LiveGroupType.parseCt("faith"))
        assertTrue(src("MainActivity.kt").contains("live_room(\\?ct=(sg-)?(habit|cycle|family|faith)"))
    }

    @Test fun privacyPromiseSaysOnlyWhatIsTrueNow() {
        val base = com.holysteps.app.data.PrivacyPromise.BASE
        assertTrue(base.startsWith("We keep as little as we can."))
        assertTrue(base.contains("church member lists") && base.contains("public Prayer Wall posts") && base.contains("your sign-in email if you use one"))
        assertFalse(base.contains("can't hand over"))
        assertEquals(listOf(base), com.holysteps.app.data.PrivacyPromise.linesFor(olderGroupPosts = false, backupOn = false, full = true))
        assertEquals(3, com.holysteps.app.data.PrivacyPromise.linesFor(olderGroupPosts = true, backupOn = true, full = true).size)
        // The old absolute promise is gone from every screen.
        for (f in listOf("data/LegalText.kt", "ui/screens/TrustScreen.kt", "ui/screens/RecoveryUi.kt", "ui/screens/ProfileScreen.kt"))
            assertFalse(f, src(f).contains("We can't hand over what we don't have"))
        val legal = src("data/LegalText.kt")
        assertFalse(legal.contains("deleted on a timer"))
        assertTrue(legal.contains("New app versions don't record who wrote an anonymous post"))
    }

    @Test fun aiProvidersMatchTheWebsite() {
        // The website's privacy page: "OpenAI, Google (Gemini), xAI (Grok), and Groq".
        val list = "OpenAI, Google (Gemini), xAI (Grok), and Groq"
        assertTrue(src("data/LegalText.kt").contains(list))
        assertTrue(src("data/AiAvailability.kt").contains(list))
        assertFalse(src("data/LegalText.kt").contains("(Google Gemini and Groq)"))
        assertFalse(src("data/AiHealthContext.kt").contains("(Google Gemini or Groq"))
    }

    @Test fun ownOldCommentsAndNotesAreKeptOnThePhone() {
        val e = com.holysteps.app.data.LegacyArchive.Entry("churches/c1/sermons/s1/comments/x", "churches/c1", "sermonComment", "Sunday", "Amen to that", 42L)
        assertEquals(e, com.holysteps.app.data.LegacyArchive.decode(e.path, com.holysteps.app.data.LegacyArchive.encode(e)))
        val repo = src("firebase/FirebaseRepository.kt")
        assertTrue(repo.contains("LegacyArchive.save(app, c.reference.path, \"churches/${'$'}{d.id}\", \"sermonComment\""))
        assertTrue(repo.contains("LegacyArchive.save(app, n.reference.path, \"readingGroups/${'$'}{d.id}\", \"note\""))
        assertTrue(src("data/Backup.kt").contains("LegacyArchive.PREFS"))
        assertTrue(com.holysteps.app.data.LegacyArchive.NOTE.contains("other members may not move over"))
        // No screen writes plaintext sermon comments any more.
        assertFalse(main("ui/screens/SermonFeed.kt").exists())
    }
}
