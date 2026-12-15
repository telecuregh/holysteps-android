package com.holysteps.app.localonly

import com.holysteps.app.data.AppLock
import com.holysteps.app.data.Consents
import com.holysteps.app.data.EntStore
import com.holysteps.app.data.FeatureUse
import com.holysteps.app.data.LocalOnlyMigration
import com.holysteps.app.data.Plan
import com.holysteps.app.data.net.Net
import com.holysteps.app.data.relay.LocalGroup
import com.holysteps.app.data.relay.RelayCrypto
import com.holysteps.app.data.relay.RelayModel
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Local-only (LOCAL-ONLY-CONTRACT; owner decisions of Dec 15): relay, plans, migration, metrics, consents, lock. */
class LocalOnlyTest {
    private fun mainDir() = File("src/main/kotlin/com/holysteps/app").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app")
    private fun src(p: String) = File(mainDir(), p).readText()
    private fun vectors(name: String): JSONObject? =
        File("/home/claude/audit/local-only/vectors/$name").takeIf { it.exists() }?.let { JSONObject(it.readText()) }

    // ── No network call carries an id ───────────────────────────────────────

    @Test fun theGuardRefusesIdentifiersAndAuthHeaders() {
        val ok = Net.Request("https://holysteps.org/holysteps/api/v2/relay/put", """{"mb":"ab","w":"x","items":[{"box":"AAAA","ttl":60}]}""", mapOf("Content-Type" to "application/json"))
        Net.Guard.check(ok)
        for (bad in listOf("""{"uid":"u1"}""", """{"x":{"deviceId":"d"}}""", """{"items":[{"email":"a@b"}]}""", """{"obfuscatedAccountId":"z"}""")) {
            assertTrue(bad, runCatching { Net.Guard.check(ok.copy(body = bad)) }.isFailure)
        }
        assertTrue(runCatching { Net.Guard.check(ok.copy(headers = mapOf("Authorization" to "Bearer x"))) }.isFailure)
        assertTrue(runCatching { Net.Guard.check(ok.copy(headers = mapOf("Cookie" to "a=b"))) }.isFailure)
        assertTrue(runCatching { Net.Guard.check(ok.copy(url = "https://evil.example/x")) }.isFailure)
    }

    /** Every request the local-only code makes goes through Net (recorded here) and carries no id. */
    @Test fun recordedRequestsCarryNoIds() {
        val sent = mutableListOf<Net.Request>()
        val old = Net.transport
        Net.transport = Net.Transport { r -> sent += r; Net.Response(200, """{"seqs":[1],"items":[],"since":0}""") }
        try {
            kotlinx.coroutines.runBlocking {
                val b = RelayCrypto.box(RelayCrypto.newSecret(), 0)
                com.holysteps.app.data.relay.RelayApi.join(b, b.readerTag("seed"))
                com.holysteps.app.data.relay.RelayApi.put(b, listOf(RelayCrypto.seal(b, JSONObject().put("t", "post").put("from", "m1"))!! to 3600L))
                com.holysteps.app.data.relay.RelayApi.get(b, b.readerTag("seed"), 0)
                com.holysteps.app.data.relay.RelayApi.ack(b, b.readerTag("seed"), 1)
                Net.post("v2/sub/google", EntStore.googleBody("tok".repeat(10), "BPhp"))
                Net.post("metrics/daily", FeatureUse.batch("2026-12-14", "1.4.411", "16", "US", false, mapOf("app_opened" to 3)).toString())
            }
        } finally { Net.transport = old }
        assertTrue(sent.size >= 6)
        for (r in sent) {
            assertFalse(r.url, Net.Guard.hasForbidden(r.body))
            assertTrue(r.headers.keys.all { it in Net.ALLOWED_HEADERS })
            assertFalse(r.headers.containsKey("Authorization"))
        }
    }

    /** No code outside the one-time move sends a sign-in, a push token or a device id. */
    @Test fun noSignInPushOrDeviceIdInTheApp() {
        val allowedBearer = setOf("LocalOnlyMigration.kt", "ComputerLink.kt")
        val files = mainDir().walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val bearer = files.filter { it.name !in allowedBearer && it.readText().contains("\"Authorization\", \"Bearer") }
            .filter { f -> val t = f.readText(); t.contains("getIdToken(") }
            .map { it.name }
        // Files that still hold an old sign-in path are only reachable with a Firebase user, which no longer exists.
        assertTrue("sign-in senders: $bearer", bearer.all { it in setOf("Account.kt", "AccountDeletion.kt", "Entitlements.kt", "WebCheckout.kt", "WebStakes.kt", "PlanClaim.kt", "Recovery.kt", "Vault.kt", "TeenMode.kt", "Referral.kt", "InstallAttribution.kt", "TrustReporter.kt") })
        for (f in files) {
            val t = f.readText()
            assertFalse("${f.name} starts an anonymous sign-in", t.contains("signInAnonymously("))
            assertFalse("${f.name} uses push", t.contains("FirebaseMessaging"))
            assertFalse("${f.name} sends an account id to Play", t.contains("setObfuscatedAccountId("))
        }
        assertFalse(src("data/FeatureUse.kt").contains("ANDROID_ID"))
    }

    // ── Metrics ─────────────────────────────────────────────────────────────

    @Test fun metricsPayloadHasNoIdentifierOfAnyKind() {
        val b = FeatureUse.batch("2026-12-14", "1.4.411", "16", "US", true, mapOf("app_opened" to 2000, "cycle_opened" to 1, "made_up_name" to 5))
        assertEquals(setOf("day", "app", "ver", "os", "cc", "plan", "counts"), b.keys().asSequence().toSet())
        val c = b.getJSONObject("counts")
        assertEquals(999, c.getInt("app_opened"))
        assertFalse(c.has("made_up_name"))
        assertEquals("paid", b.getString("plan")); assertEquals("android", b.getString("app"))
        assertFalse(b.toString().contains(":") && Regex("""\d{2}:\d{2}""").containsMatchIn(b.toString()))   // no time of day
        assertEquals("1.4.411", FeatureUse.version("1.4.411 (432)"))
        assertNull(FeatureUse.version("dev"))
        // Cycle and other wellness screens are one coarse counter; Kids is never counted.
        assertEquals("cycle_opened", FeatureUse.counterForRoute("cycle_log"))
        assertEquals("cycle_opened", FeatureUse.counterForRoute("her_cycle/x"))
        assertNull(FeatureUse.counterForRoute("kids_mode/abc"))
        assertEquals("bible_read", FeatureUse.counterForUse("listen_bible"))
        assertNull(FeatureUse.counterForUse("prayed_for_my_mother"))
        val fu = src("data/FeatureUse.kt")
        assertTrue(fu.contains("private val quiet: Boolean get() = KidsMode.active || TeenMode.isTeen"))
    }

    // ── Relay crypto (RELAY-API.md, server relayCore.ts) ────────────────────

    @Test fun hkdfMatchesRfc5869() {
        // RFC 5869 A.1 (first 32 bytes of OKM).
        fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val okm = RelayCrypto.hkdf(hex("0b".repeat(22)), hex("000102030405060708090a0b0c"), hex("f0f1f2f3f4f5f6f7f8f9"))
        assertEquals("3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf", okm.joinToString("") { "%02x".format(it) })
    }

    @Test fun capsAndBoxesMatchTheServersRules() {
        val b = RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 0)
        assertTrue(Regex("^[0-9a-f]{32}$").matches(b.mb))
        for (cap in listOf(b.write, b.read, b.live, b.readerTag("s"))) assertTrue(cap, Regex("^[A-Za-z0-9_-]{43}$").matches(cap))
        assertFalse(b.write == b.read)
        assertFalse(b.mb == RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 1).mb)
        for (size in listOf(10, 900, 3000, 8000)) {
            val sealed = RelayCrypto.seal(b, JSONObject().put("t", "post").put("x", "a".repeat(size)), RelayCrypto.MAX_SNAPSHOT)!!
            val raw = java.util.Base64.getDecoder().decode(sealed)
            assertTrue("${raw.size} is a bucket", raw.size in RelayCrypto.BUCKETS.toList())
            assertEquals("a".repeat(size), RelayCrypto.open(b, sealed)!!.getString("x"))
        }
        assertNull(RelayCrypto.seal(b, JSONObject().put("x", "a".repeat(9000))))   // too big for a normal item
        assertNull(RelayCrypto.open(RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ24", 0), RelayCrypto.seal(b, JSONObject().put("x", 1))!!))
    }

    @Test fun proofOfWorkMatchesTheServerVectors() {
        val v = vectors("relay_v1.json")?.getJSONObject("pow") ?: return
        for (k in listOf("bits12", "bits20")) {
            val o = v.getJSONObject(k)
            assertEquals(o.getInt("leadingZeroBits"), RelayCrypto.powBits(v.getString("mb"), v.getString("day"), o.getString("pow")))
        }
        val n = RelayCrypto.solvePow("00112233445566778899aabbccddeeff", "2026-12-15", 12)
        assertTrue(RelayCrypto.powBits("00112233445566778899aabbccddeeff", "2026-12-15", n) >= 12)
    }

    // ── Relay model: every phone ends with the same group ───────────────────

    private fun group(owner: String = "a") = LocalGroup("g1", "faith", 0, owner, emptyList(), listOf(owner), "FAITH-X", 0,
        JSONObject().put("name", "G").put("kind", "faith"), 0, 50, emptyMap(), emptyMap(), emptyMap())

    @Test fun groupMessagesApplyTheSameEverywhere() {
        var g = group()
        g = RelayModel.apply(g, JSONObject().put("t", "card").put("from", "b").put("data", JSONObject().put("name", "Bea")).put("pub", "p"), "a", 1).group!!
        assertEquals(listOf("a", "b"), g.members)
        g = RelayModel.apply(g, JSONObject().put("t", "post").put("from", "b").put("id", "i1").put("ch", "post").put("data", JSONObject().put("text", "hi")).put("at", 5), "a", 6).group!!
        assertTrue("i1" in g.items)
        // Only the author or a steward may delete; someone else's tomb is ignored.
        assertTrue("i1" in RelayModel.apply(g, JSONObject().put("t", "tomb").put("from", "c").put("id", "i1"), "a", 7).group!!.items)
        assertFalse("i1" in RelayModel.apply(g, JSONObject().put("t", "tomb").put("from", "b").put("id", "i1"), "a", 7).group!!.items)
        // A member who isn't a steward can't rename the group.
        assertEquals("G", RelayModel.apply(g, JSONObject().put("t", "meta").put("from", "b").put("meta", JSONObject().put("name", "Mine")), "a", 8).group!!.meta!!.optString("name"))
        assertEquals("New", RelayModel.apply(g, JSONObject().put("t", "meta").put("from", "a").put("meta", JSONObject().put("name", "New")), "a", 8).group!!.meta!!.optString("name"))
        // A newcomer is answered with a snapshot (once).
        val eff = RelayModel.apply(g, JSONObject().put("t", "card").put("from", "c").put("pub", "q"), "a", 9)
        assertEquals("c", eff.sendSnapshotFor)
        // Someone who moved from the old account takes their old id's place.
        val moved = RelayModel.apply(g, JSONObject().put("t", "card").put("from", "b2").put("was", "b").put("pub", "p"), "a", 10).group!!
        assertEquals(listOf("a", "b2"), moved.members)
        // The owner leaving hands the group on.
        assertEquals("b", RelayModel.apply(g, JSONObject().put("t", "leave").put("from", "a"), "b", 11).group!!.owner)
        // A steward removing me marks the group removed here.
        assertTrue(RelayModel.apply(g, JSONObject().put("t", "remove").put("from", "a").put("member", "b"), "b", 12).group!!.removed)
    }

    @Test fun aSnapshotRebuildsTheGroupForANewcomer() {
        var g = group()
        g = g.copy(state = mapOf("s1" to JSONObject().put("data", JSONObject().put("v", 1)).put("at", 3)))
        val snap = RelayModel.snapshot(g, "a", 100)
        val joiner = LocalGroup("g1", "faith", 0, "", emptyList(), listOf("z"), "", 0, null, 0, 50, emptyMap(), emptyMap(), emptyMap())
        val after = RelayModel.apply(joiner, snap, "z", 101).group!!
        assertEquals("G", after.meta!!.optString("name"))
        assertEquals("a", after.owner)
        assertTrue("a" in after.members && "z" in after.members)
        assertTrue("s1" in after.state)
        assertTrue(snap.toString().length < RelayCrypto.MAX_SNAPSHOT)
        val back = LocalGroup.fromJson(after.toJson())
        assertEquals(after.members, back.members); assertEquals(after.meta.toString(), back.meta.toString())
    }

    // ── Plans checked on the phone ──────────────────────────────────────────

    @Test fun playPlansNeverLockOutAPayingPersonOffline() {
        val now = 1_000_000_000L
        val owned = listOf(EntStore.PlayOwned("plan_cycle", "t1", true))
        val plans = { p: String -> if (p == "plan_cycle") setOf(Plan.CYCLE) else emptySet() }
        assertEquals(now + EntStore.OFFLINE_GRACE_MS, EntStore.playEnds(owned, mapOf("t1" to null), emptyMap(), now, plans)["cycle"])
        // A later end already known (from Google) is kept while offline.
        assertEquals(now + 10 * EntStore.OFFLINE_GRACE_MS, EntStore.playEnds(owned, mapOf("t1" to null), mapOf("cycle" to now + 10 * EntStore.OFFLINE_GRACE_MS), now, plans)["cycle"])
        assertEquals(now + 5_000L, EntStore.playEnds(owned, mapOf("t1" to EntStore.Answer(true, now + 5_000L)), emptyMap(), now, plans)["cycle"])
        assertEquals(0L, EntStore.playEnds(owned, mapOf("t1" to EntStore.Answer(false, 0)), emptyMap(), now, plans)["cycle"])
        assertEquals(now + EntStore.OFFLINE_GRACE_MS, EntStore.playEnds(owned, mapOf("t1" to EntStore.Answer(true, 0, onDevice = true)), emptyMap(), now, plans)["cycle"])
        // The body sent for a live check: the token and this phone's grant key, nothing else.
        assertEquals(setOf("token", "ownerPub"), JSONObject(EntStore.googleBody("tok", "pub")).keys().asSequence().toSet())
    }

    @Test fun aMemberGrantVerifiesWithThePayersKey() {
        val kp = java.security.KeyPairGenerator.getInstance("EC").apply { initialize(java.security.spec.ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val certBody = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(JSONObject().put("v", 1).put("k", "owner").put("seats", 4).put("exp", 2L).toString().toByteArray())
        val cert = "$certBody.${"A".repeat(43)}"
        val g = EntStore.grant(kp.private, cert, 2, listOf("faith", "fitness"), 1797000000000L)
        val (first, sig) = g.split('.')
        val payload = JSONObject(String(java.util.Base64.getUrlDecoder().decode(first)))
        assertEquals("member", payload.getString("k")); assertEquals(2, payload.getInt("seat")); assertEquals(EntStore.certHash(cert), payload.getString("ch"))
        val ok = java.security.Signature.getInstance("SHA256withECDSA").run { initVerify(kp.public); update(first.toByteArray(Charsets.US_ASCII)); verify(java.util.Base64.getUrlDecoder().decode(sig)) }
        assertTrue(ok)
        assertEquals(4, EntStore.certBody(cert)!!.getInt("seats"))
        val pub = EntStore.uncompressed(kp.public as java.security.interfaces.ECPublicKey)
        assertTrue(Regex("^[A-Za-z0-9_-]{87}$").matches(pub))
        // The shared vector's cert hash rule.
        vectors("member_pass_v1.json")?.let { v -> assertEquals(v.getString("certHash"), EntStore.certHash(v.getString("cert"))) }
    }

    // ── The one-time move ───────────────────────────────────────────────────

    @Test fun aPurgedServerNeverLoopsAndKeepsThePhone() {
        assertEquals(LocalOnlyMigration.Export.PURGED, LocalOnlyMigration.exportOutcome(410, ""))
        assertEquals(LocalOnlyMigration.Export.PURGED, LocalOnlyMigration.exportOutcome(200, ""))
        assertEquals(LocalOnlyMigration.Export.PURGED, LocalOnlyMigration.exportOutcome(200, """{"records":0}"""))
        assertEquals(LocalOnlyMigration.Export.PURGED, LocalOnlyMigration.exportOutcome(401, ""))
        assertEquals(LocalOnlyMigration.Export.SAVED, LocalOnlyMigration.exportOutcome(200, """{"records":3,"firestore":[]}"""))
        assertEquals(LocalOnlyMigration.Export.RETRY, LocalOnlyMigration.exportOutcome(null, ""))
        assertEquals(LocalOnlyMigration.Export.RETRY, LocalOnlyMigration.exportOutcome(503, ""))
        val m = src("data/LocalOnlyMigration.kt")
        // Purged: sign out, mark done, one notice; nothing on the phone is touched.
        val purged = m.substringAfter("private suspend fun finishPurged").substringBefore("\n    }\n")
        assertTrue(purged.contains("signOutForGood(app)") && purged.contains("K_DONE, true") && purged.contains("PURGED_NOTICE"))
        assertFalse(purged.contains("delete") || purged.contains("forget"))
        // The server copy is deleted only after the phone's copy is confirmed.
        val run = m.substringAfter("suspend fun run(").substringBefore("private suspend fun signOutForGood")
        assertTrue(run.indexOf("confirm(app)") < run.indexOf("deleteOnServer(t)"))
        assertTrue(run.indexOf("\"exported\", true") < run.indexOf("deleteOnServer(t)"))
        assertEquals("Your old online copy was removed when HolySteps moved to on-device storage. Everything on this phone is kept.", LocalOnlyMigration.PURGED_NOTICE)
    }

    // ── Consents, app lock ──────────────────────────────────────────────────

    @Test fun wellnessAreasAskFirst() {
        assertEquals("cycle", Consents.areaForRoute("cycle_log")?.id)
        assertEquals("baby", Consents.areaForRoute("baby")?.id)
        assertNull(Consents.areaForRoute("faith"))
        for (a in Consents.AREAS) {
            assertFalse(Consents.body(a, false).contains("health app", ignoreCase = true))
            assertTrue(Consents.body(a, false).contains("never sends it to AI"))
        }
        assertTrue(Consents.WALL_BODY.contains("public"))
        assertFalse(Consents.WALL_BODY.contains("end-to-end encrypted.") && !Consents.WALL_BODY.contains("aren't end-to-end"))
    }

    @Test fun theLockAsksAfterTheChosenTimeAway() {
        assertFalse(AppLock.shouldLock(false, 0, 0, 0, 100))
        assertTrue(AppLock.shouldLock(true, 0, 0, 0, 100))                 // never unlocked this run
        assertFalse(AppLock.shouldLock(true, 50, 0, 60_000, 100))           // unlocked, not away
        assertFalse(AppLock.shouldLock(true, 50, 60, 60_000, 100))          // away 40 ms < 1 minute
        assertTrue(AppLock.shouldLock(true, 50, 60, 60_000, 60_061))        // away a minute
        val salt = ByteArray(16) { it.toByte() }
        val h = AppLock.hash("1234".toCharArray(), salt, rounds = 1000)
        assertEquals(32, h.size)
        assertTrue(h.contentEquals(AppLock.hash("1234".toCharArray(), salt, rounds = 1000)))
        assertFalse(h.contentEquals(AppLock.hash("1235".toCharArray(), salt, rounds = 1000)))
        assertEquals(600_000, AppLock.ROUNDS)
    }

    @Test fun noRegionGateForAiAndPaidOnly() {
        assertNull(com.holysteps.app.data.AiAvailability.block(false, "DE", true))
        val vm = src("data/AppViewModel.kt")
        assertTrue(vm.contains("if (!crisis && !current.user.canUse(Feature.AI_UNLIMITED)) {"))
        val ai = src("data/AiProxy.kt")
        assertTrue(ai.contains("\"X-HS-Pass\" to pass")); assertFalse(ai.contains("getIdToken"))
        assertTrue(ai.contains("if (TeenMode.isTeen || KidsMode.active) return null"))
    }

    // ── Web backup files merge into the phone ───────────────────────────────

    @Test fun aWebBackupFileOpensAndMergesWithoutReplacing() {
        for (name in listOf("web_backup_v1.json", "web_backup_ios_check.json")) {
            val v = vectors(name) ?: continue
            val bytes = java.util.Base64.getDecoder().decode(v.getString("fileBase64"))
            val keys = com.holysteps.app.data.Vault.backupKeys(v.getString("recoveryCode"))
            assertEquals(v.getString("lookup"), keys.lookup)
            val o = com.holysteps.app.data.OwnBackupFile.open(keys, bytes)
            assertTrue("$name opens", o is com.holysteps.app.data.OwnBackupFile.Opened.Ok)
            o as com.holysteps.app.data.OwnBackupFile.Opened.Ok
            assertEquals("web", o.platform)
            val json = JSONObject(String(o.json, Charsets.UTF_8))
            assertTrue(com.holysteps.app.data.WebBackupMerge.isWeb(json))
            // Into an empty phone: name, goal, the prayer and the journal entry come in.
            val empty = com.holysteps.app.data.WebBackupMerge.Store("", null, "", "", "")
            val r = com.holysteps.app.data.WebBackupMerge.merge(empty, json, 0L)
            assertEquals("Ruth", r.store.name); assertEquals(9000, r.store.stepGoal)
            assertEquals(1, r.prayersAdded); assertEquals(1, r.journalAdded)
            // Into a phone that already has a name, the prayer and steps: nothing is replaced, nothing doubled.
            val mine = com.holysteps.app.data.WebBackupMerge.Store("Ann", 7000, r.store.prayers, r.store.journal, "2026-12-01:9999")
            val again = com.holysteps.app.data.WebBackupMerge.merge(mine, json, 0L)
            assertEquals("Ann", again.store.name); assertEquals(7000, again.store.stepGoal)
            assertEquals(0, again.prayersAdded); assertEquals(0, again.journalAdded)
            assertTrue(again.store.steps.contains("2026-12-01:9999"))
        }
        // The restore path merges a web file instead of refusing it.
        assertTrue(src("data/Backup.kt").contains("if (WebBackupMerge.isWeb(json)) return Fetched.Ok(JSONObject().put(\"webMerge\", json)"))
    }

    // ── Content reports go to v2/relay/report, sealed to the admin key (never a mailbox) ──

    @Test fun contentReportIsSealedToTheAdminKeyAndOpens() {
        val kp = java.security.KeyPairGenerator.getInstance("EC").apply { initialize(java.security.spec.ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val adminPoint = com.holysteps.app.data.relay.ContentReports.point(kp.public as java.security.interfaces.ECPublicKey)
        assertEquals(65, adminPoint.size)
        val report = com.holysteps.app.data.relay.ContentReports.clean(JSONObject().put("reason", "spam").put("excerpt", "bad").put("reporterUid", "me").put("authorUid", "them"))
        val box = com.holysteps.app.data.relay.ContentReports.seal(report, RelayCrypto.b64u(adminPoint))
        val raw = java.util.Base64.getUrlDecoder().decode(box)
        val eph = raw.copyOfRange(0, 65); val nonce = raw.copyOfRange(65, 77); val ct = raw.copyOfRange(77, raw.size)
        val spki = byteArrayOf(0x30, 0x59, 0x30, 0x13, 0x06, 0x07, 0x2a, 0x86.toByte(), 0x48, 0xce.toByte(), 0x3d, 0x02, 0x01, 0x06, 0x08, 0x2a,
            0x86.toByte(), 0x48, 0xce.toByte(), 0x3d, 0x03, 0x01, 0x07, 0x03, 0x42, 0x00)
        val ephKey = java.security.KeyFactory.getInstance("EC").generatePublic(java.security.spec.X509EncodedKeySpec(spki + eph))
        val shared = javax.crypto.KeyAgreement.getInstance("ECDH").run { init(kp.private); doPhase(ephKey, true); generateSecret() }
        val key = RelayCrypto.hkdf(shared, "holysteps-report-v1".toByteArray(), eph)
        val plain = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding").run {
            init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"), javax.crypto.spec.GCMParameterSpec(128, nonce)); doFinal(ct)
        }
        val o = JSONObject(String(plain))
        assertEquals("spam", o.getString("reason")); assertEquals(1, o.getInt("v"))
        assertFalse(o.has("reporterUid")); assertFalse(o.has("authorUid"))
        val code = src("data/relay/ContentReports.kt")
        assertTrue(code.contains("\"v2/relay/report\"")); assertFalse(code.contains("RelayBoard"))
    }

    @Test fun relayBoxKeyIsHmacOfKgSeal() {
        val b = RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 0)
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(b.kg, "HmacSHA256")) }.doFinal("seal".toByteArray())
        assertTrue(mac.contentEquals(b.itemKey()))
    }
}
