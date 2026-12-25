package com.holysteps.app.localonly

import com.holysteps.app.data.AppLock
import com.holysteps.app.data.hasPaid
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
                val b = RelayCrypto.box(RelayCrypto.newSecret(), 0, 50)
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

    /** Sign-ins go only to the account's own calls; no push token or device id anywhere. */
    @Test fun noSignInPushOrDeviceIdInTheApp() {
        val allowedBearer = setOf("LocalOnlyMigration.kt", "ComputerLink.kt")
        val files = mainDir().walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val bearer = files.filter { it.name !in allowedBearer && it.readText().contains("\"Authorization\", \"Bearer") }
            .filter { f -> val t = f.readText(); t.contains("getIdToken(") }
            .map { it.name }
        // Private workout demos may authenticate only on the exact first-party routes
        // checked by TrainerRequestTest. Never forward the token on redirects.
        val trainer = files.single { it.name == "TrainerMedia.kt" }.readText()
        val sender = trainer.substringAfter("fun addHolyStepsSignIn(").substringBefore("const val TRAINER_CATALOG_URL")
        val guard = sender.indexOf("if (!isTrainerRequest(c.url)) return")
        val redirects = sender.indexOf("c.instanceFollowRedirects = false")
        val token = sender.indexOf("getIdToken(false)")
        assertTrue(guard >= 0 && redirects > guard && token > redirects)
        assertTrue(sender.contains("FirebaseGate.currentUser()"))
        assertEquals(1, trainer.split("Bearer ").size - 1)
        assertTrue("sign-in senders: $bearer", bearer.all { it in setOf("TrainerMedia.kt", "Account.kt", "AccountDeletion.kt", "Entitlements.kt", "WebCheckout.kt", "WebStakes.kt", "PlanClaim.kt", "Recovery.kt", "Vault.kt", "TeenMode.kt", "Referral.kt", "InstallAttribution.kt", "TrustReporter.kt") })
        for (f in files) {
            val t = f.readText()
            // Owner decision (Dec 17): every install has an account, made in one place only.
            if (f.name != "FirebaseGate.kt") assertFalse("${f.name} starts an anonymous sign-in", t.contains("signInAnonymously("))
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
        val b = RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 0, 50)
        assertTrue(Regex("^[0-9a-f]{32}$").matches(b.mb))
        for (cap in listOf(b.write, b.read, b.live, b.readerTag("s"))) assertTrue(cap, Regex("^[A-Za-z0-9_-]{43}$").matches(cap))
        assertFalse(b.write == b.read)
        assertFalse(b.mb == RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 1, 50).mb)
        for (size in listOf(10, 900, 3000, 8000)) {
            val sealed = RelayCrypto.seal(b, JSONObject().put("t", "post").put("x", "a".repeat(size)), RelayCrypto.MAX_SNAPSHOT)!!
            val raw = java.util.Base64.getDecoder().decode(sealed)
            assertTrue("${raw.size} is a bucket", raw.size in RelayCrypto.BUCKETS.toList())
            assertEquals("a".repeat(size), RelayCrypto.open(b, sealed)!!.getString("x"))
        }
        assertNull(RelayCrypto.seal(b, JSONObject().put("x", "a".repeat(9000))))   // too big for a normal item
        assertNull(RelayCrypto.open(RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ24", 0, 50), RelayCrypto.seal(b, JSONObject().put("x", 1))!!))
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
        // Member ids are the hash of each phone's key (RelaySign); `from` here is what a verified envelope carried.
        val ka = com.holysteps.app.data.SealedCrypto.newKeyPair(); val kb = com.holysteps.app.data.SealedCrypto.newKeyPair()
        val kc = com.holysteps.app.data.SealedCrypto.newKeyPair()
        val a = com.holysteps.app.data.relay.RelaySign.idOf(ka.pub)!!; val b = com.holysteps.app.data.relay.RelaySign.idOf(kb.pub)!!
        val c = com.holysteps.app.data.relay.RelaySign.idOf(kc.pub)!!
        var g = group(a).copy(cards = mapOf(a to JSONObject().put("pub", ka.pub)))
        g = RelayModel.apply(g, JSONObject().put("t", "card").put("from", b).put("data", JSONObject().put("name", "Bea")).put("pub", kb.pub), a, 1).group!!
        assertEquals(listOf(a, b), g.members)
        g = RelayModel.apply(g, JSONObject().put("t", "post").put("from", b).put("id", "i1").put("ch", "post").put("data", JSONObject().put("text", "hi")).put("at", 5), a, 6).group!!
        assertTrue("i1" in g.items)
        // Only the author or a steward may delete; someone else's tomb is ignored.
        assertTrue("i1" in RelayModel.apply(g, JSONObject().put("t", "tomb").put("from", c).put("id", "i1"), a, 7).group!!.items)
        assertFalse("i1" in RelayModel.apply(g, JSONObject().put("t", "tomb").put("from", b).put("id", "i1"), a, 7).group!!.items)
        // A member who isn't a steward can't rename the group.
        assertEquals("G", RelayModel.apply(g, JSONObject().put("t", "meta").put("from", b).put("at", 8).put("meta", JSONObject().put("name", "Mine")), a, 8).group!!.meta!!.optString("name"))
        assertEquals("New", RelayModel.apply(g, JSONObject().put("t", "meta").put("from", a).put("at", 8).put("meta", JSONObject().put("name", "New")), a, 8).group!!.meta!!.optString("name"))
        // A newcomer is answered with a snapshot (once).
        val eff = RelayModel.apply(g, JSONObject().put("t", "card").put("from", c).put("pub", kc.pub), a, 9)
        assertEquals(c, eff.sendSnapshotFor)
        // Someone who moved from an older id with the same key takes its place.
        val legacy = "0123456789abcdef0123"
        val g2 = g.copy(members = listOf(a, legacy), cards = g.cards - b + (legacy to JSONObject().put("pub", kb.pub)))
        val moved = RelayModel.apply(g2, JSONObject().put("t", "card").put("from", b).put("was", legacy).put("pub", kb.pub), a, 10).group!!
        assertEquals(listOf(a, b), moved.members)
        // The owner leaving hands the group on.
        assertEquals(b, RelayModel.apply(g, JSONObject().put("t", "leave").put("from", a), b, 11).group!!.owner)
        // A steward removing me marks the group removed here.
        assertTrue(RelayModel.apply(g, JSONObject().put("t", "remove").put("from", a).put("member", b), b, 12).group!!.removed)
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

    private val cyclePlans = { p: String -> if (p == "plan_cycle") setOf(Plan.CYCLE) else emptySet() }
    private val D = 86_400_000L

    @Test fun anOnlineAnswerAlwaysWinsAndAConfirmedPlanLastsTillItsExpiry() {
        val now = 1_800_000_000_000L
        val owned = listOf(EntStore.PlayOwned("plan_cycle", "t1", true, sigOk = true))
        val st = EntStore.playEnds(owned, mapOf("t1" to EntStore.Answer(true, now + 20 * D)), emptyMap(), emptyMap(), now, cyclePlans)
        assertEquals(now + 20 * D, st.ends["cycle"]); assertEquals(now + 20 * D, st.confirmed["t1"])
        // The body sent for a live check: the token and this phone's grant key, nothing else.
        assertEquals(setOf("token", "ownerPub"), JSONObject(EntStore.googleBody("tok", "pub")).keys().asSequence().toSet())
        assertEquals(2, JSONObject(EntStore.googleBody("tok","pub",setOf(com.holysteps.app.data.Plan.FAITH,com.holysteps.app.data.Plan.FITNESS))).getJSONArray("pair").length())
    }

    @Test fun secondPurchaseKeepsOtherProductsWithoutRestartingGrace() {
        val saved = JSONArray("""[{"productId":"plan_cycle","token":"old","until":200},{"productId":"plan_faith","token":"previous"}]""")
        val incoming = EntStore.PlayOwned("plan_faith", "new", true)
        val merged = EntStore.mergePurchase(saved, listOf(incoming))
        assertEquals(listOf("new", "old"), merged.map { it.token })
        val state = EntStore.playEnds(merged, emptyMap(), emptyMap(), emptyMap(), 100L, cyclePlans)
        assertEquals(200L, state.ends["cycle"])
    }

    @Test fun partialPlayChecksKeepConfirmedDatesWithoutGrantingUnsignedPurchases() {
        val now = 1_800_000_000_000L
        val end = now + 20 * D
        val owned = listOf(EntStore.PlayOwned("plan_cycle", "t1", true))
        for (body in listOf("{}", """{"entitled":true,"expires":0}""", """{"entitled":false}"""))
            assertNull(EntStore.parsePlay(JSONObject(body)))
        val unavailable = EntStore.Answer(true, 0, onDevice = true)
        val kept = EntStore.playEnds(owned, mapOf("t1" to unavailable), mapOf("t1" to end), emptyMap(), now, cyclePlans)
        assertEquals(end, kept.confirmed["t1"])
        assertEquals(end, kept.ends["cycle"])
        val expired = EntStore.parsePlay(JSONObject("""{"entitled":false,"status":"expired"}"""))
        assertEquals(0L, EntStore.playEnds(owned, mapOf("t1" to expired), kept.confirmed, kept.firstSeen, now, cyclePlans).ends["cycle"])
    }

    @Test fun expiredOrRefundedLocksAtOnceEvenWithACachedExpiry() {
        val now = 1_800_000_000_000L
        val owned = listOf(EntStore.PlayOwned("plan_cycle", "t1", true, sigOk = true))
        // Refunded/revoked/expired: Google says not entitled. The cached expiry (20 days ahead) doesn't matter.
        val st = EntStore.playEnds(owned, mapOf("t1" to EntStore.Answer(false, 0)), mapOf("t1" to now + 20 * D), emptyMap(), now, cyclePlans)
        assertEquals(0L, st.ends["cycle"]); assertFalse(st.confirmed.containsKey("t1"))
        // A signed copy of the same refunded receipt cannot restart offline grace.
        val offline = EntStore.playEnds(owned, emptyMap(), st.confirmed, st.firstSeen, now + D, cyclePlans)
        assertEquals(0L, offline.ends["cycle"])
        // Expired: Google's expiry is in the past, so the plan isn't running.
        val exp = EntStore.playEnds(owned, mapOf("t1" to EntStore.Answer(true, now - 1)), emptyMap(), emptyMap(), now, cyclePlans)
        assertFalse(com.holysteps.app.data.PlanEnds(cycle = exp.ends["cycle"] ?: 0L).active(now).contains(Plan.CYCLE))
        // Play no longer lists it at all: no plan.
        assertTrue(EntStore.playEnds(emptyList(), emptyMap(), mapOf("t1" to now + 20 * D), emptyMap(), now, cyclePlans).ends.isEmpty())
    }

    @Test fun offlineHonoursTheCachedExpiryPlusThreeDaysThenLocks() {
        val now = 1_800_000_000_000L
        val owned = listOf(EntStore.PlayOwned("plan_cycle", "t1", true, sigOk = true))
        val confirmed = mapOf("t1" to now + 2 * D)
        // Offline: cached expiry + 3 days, never "now + 3 days" again and again.
        assertEquals(now + 2 * D + EntStore.OFFLINE_GRACE_MS, EntStore.playEnds(owned, mapOf("t1" to null), confirmed, emptyMap(), now, cyclePlans).ends["cycle"])
        val later = now + 30 * D
        val end = EntStore.playEnds(owned, mapOf("t1" to null), confirmed, emptyMap(), later, cyclePlans).ends["cycle"]!!
        assertTrue("locked after the grace", end < later)
        // Never confirmed online: a good signature counts for 3 days from when this phone first saw it, then locks.
        val first = mapOf("t1" to now)
        assertEquals(now + EntStore.OFFLINE_GRACE_MS, EntStore.playEnds(owned, mapOf("t1" to null), emptyMap(), first, now + D, cyclePlans).ends["cycle"])
        assertTrue(EntStore.playEnds(owned, mapOf("t1" to null), emptyMap(), first, now + 10 * D, cyclePlans).ends["cycle"]!! < now + 10 * D)
    }

    @Test fun aBadOrMissingSignatureOpensNothingOnThePhoneAlone() {
        val now = 1_800_000_000_000L
        val forged = listOf(EntStore.PlayOwned("plan_cycle", "t1", true, sigOk = false))
        assertEquals(0L, EntStore.playEnds(forged, mapOf("t1" to null), emptyMap(), emptyMap(), now, cyclePlans).ends["cycle"])
        assertEquals(0L, EntStore.playEnds(forged, mapOf("t1" to EntStore.Answer(true, 0, onDevice = true)), emptyMap(), emptyMap(), now, cyclePlans).ends["cycle"])
        // A real RSA signature check (Play's SHA1withRSA over the purchase JSON).
        val kp = java.security.KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val data = "{\"orderId\":\"GPA.1\",\"purchaseToken\":\"t1\"}"
        val sig = java.util.Base64.getEncoder().encodeToString(java.security.Signature.getInstance("SHA1withRSA").run { initSign(kp.private); update(data.toByteArray()); sign() })
        val key = java.util.Base64.getEncoder().encodeToString(kp.public.encoded)
        assertTrue(com.holysteps.app.billing.PlaySignature.verify(data, sig, key))
        assertFalse(com.holysteps.app.billing.PlaySignature.verify(data.replace("t1", "t2"), sig, key))
        assertFalse(com.holysteps.app.billing.PlaySignature.verify(data, sig, ""))   // no key in the build: nothing trusted
    }

    @Test fun aClockRolledBackDoesNotReopenAnEndedPlan() {
        val real = 1_800_000_000_000L
        // The trusted time never runs backwards: a saved later time wins over a phone clock set back a month.
        val saved = com.holysteps.app.data.PlanClock.Saved(ms = real, elapsed = 0L, boot = 1, syncMs = real)
        val rolledBack = real - 30 * D
        assertEquals(real, com.holysteps.app.data.PlanClock.advance(saved, rolledBack, elapsed = 0L, boot = 2))
        val owned = listOf(EntStore.PlayOwned("plan_cycle", "t1", true, sigOk = true))
        val st = EntStore.playEnds(owned, mapOf("t1" to null), mapOf("t1" to real - 5 * D), emptyMap(), real, cyclePlans)
        assertFalse(com.holysteps.app.data.PlanEnds(cycle = st.ends["cycle"]!!).active(real).contains(Plan.CYCLE))
        // A first-seen time "in the future" (clock moved back after) is not trusted: it restarts from now, not later.
        val st2 = EntStore.playEnds(owned, mapOf("t1" to null), emptyMap(), mapOf("t1" to real + 100 * D), real, cyclePlans)
        assertEquals(real + EntStore.OFFLINE_GRACE_MS, st2.ends["cycle"])
        assertTrue(com.holysteps.app.data.EntitlementGate.recheckDue(lastCheck = real, now = real - D, cameOnline = false))
    }

    @Test fun oneGateClosesEveryPaidFeature() {
        val g = com.holysteps.app.data.EntitlementGate
        assertFalse(g.closedBy(false, false, false))
        assertTrue(g.closedBy(tampered = true, clockLocked = false, configBlocked = false))   // signature self-check failed
        assertTrue(g.closedBy(false, true, false)); assertTrue(g.closedBy(false, false, true))
        assertTrue(g.recheckDue(0L, 1L, false)); assertTrue(g.recheckDue(0L + 1, 1 + g.RECHECK_MS, false))
        assertFalse(g.recheckDue(1_000L, 2_000L, false)); assertTrue(g.recheckDue(1_000L, 1_000L + g.ONLINE_RECHECK_MIN_MS, true))
        val plans = src("data/Plans.kt")
        assertTrue(plans.contains("private val plansClosed: Boolean get() = EntitlementGate.closed"))
        assertTrue(plans.contains("if (plansClosed || !EntitlementGate.legacyTiers) 0"))
        // An old "premium" flag opens nothing.
        assertFalse(com.holysteps.app.data.UserProfile(isPremium = true, subscriptionTier = com.holysteps.app.data.PlanTier.MAXIMUM).hasPaid(com.holysteps.app.data.Feature.AI_UNLIMITED))
    }

    @Test fun remoteConfigBlocksOldOrListedBuilds() {
        val c = com.holysteps.app.data.AppConfig
        val cfg = JSONObject("""{"v":1,"min_version":{"android":"1.4.400","ios":"1.4.0"},"blocked_builds":[{"platform":"android","version_code":431},{"platform":"android","cert":"AB:CD"},{"platform":"ios","version":"1.4.2"}],"integrity_mode":"enforce"}""")
        assertTrue(c.isBlocked(cfg, 400, "1.4.399"))
        assertFalse(c.isBlocked(cfg, 500, "1.4.400"))
        assertTrue(c.isBlocked(cfg, 431, "1.4.431"))
        assertTrue(c.isBlocked(cfg, 500, "1.4.500", listOf("abcd")))
        assertFalse(c.isBlocked(JSONObject("""{"blocked_builds":[{"platform":"ios","version":"1.4.2"}]}"""), 500, "1.4.2"))   // the iOS entry isn't ours
        assertEquals(1, c.compareNames("1.10.0", "1.9.9"))
    }

    @Test fun paidContentOpensOnlyWithItsKeyPlanAndPath() {
        val key = ByteArray(32) { it.toByte() }
        val blob = com.holysteps.app.data.PaidContent.seal("sermon".toByteArray(), key, "c202701", "faith", "s/1.json", ByteArray(12))
        assertEquals("c202701", com.holysteps.app.data.PaidContent.kidOf(blob))
        assertEquals("sermon", String(com.holysteps.app.data.PaidContent.open(blob, key, "faith", "s/1.json")!!))
        assertNull(com.holysteps.app.data.PaidContent.open(blob, key, "cycle", "s/1.json"))
        assertNull(com.holysteps.app.data.PaidContent.open(blob, ByteArray(32), "faith", "s/1.json"))
        val keys = com.holysteps.app.data.ContentKeys.parse("""{"v":1,"keys":[{"kid":"c202701","plan":"faith","key":"${RelayCrypto.b64u(key)}"},{"kid":"bad","plan":"x","key":"AA"}],"current":"c202701","rotatesAt":5}""")!!
        assertEquals(1, keys.keys.size); assertEquals("c202701", keys.current)
        val ck = src("data/ContentKeys.kt")
        assertTrue(ck.contains("401, 402, 403 -> clear(app)")); assertTrue(ck.contains("\"v2/content/keys\""))
        assertTrue(src("data/EntStore.kt").contains("ContentKeys.clear(ctx)"))
    }

    @Test fun liveRoomsUseTheLinkAndTheHostsKey() {
        val kp = java.security.KeyPairGenerator.getInstance("EC").apply { initialize(java.security.spec.ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val room = com.holysteps.app.live.LiveApi.roomName("rc", "hp")
        assertTrue(room.startsWith("hs_") && room.length == 43)
        val p = com.holysteps.app.live.LiveApi.proof(kp.private, room, "2026-12-15")
        val ok = java.security.Signature.getInstance("SHA256withECDSA").run { initVerify(kp.public); update("hs-room-host|$room|2026-12-15".toByteArray()); verify(java.util.Base64.getUrlDecoder().decode(p)) }
        assertTrue(ok)
        val g = com.holysteps.app.live.LiveApi.grant(kp.private, room, 123L)
        val body = JSONObject(String(java.util.Base64.getUrlDecoder().decode(g.substringBefore('.'))))
        assertEquals("speak", body.getString("k")); assertEquals(room, body.getString("room"))
        assertTrue(src("live/LiveApi.kt").contains("\"v2/rooms/\$route\""))
    }

    @Test fun aMemberGrantVerifiesWithThePayersKey() {
        val kp = java.security.KeyPairGenerator.getInstance("EC").apply { initialize(java.security.spec.ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val certBody = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(JSONObject().put("v", 1).put("k", "owner").put("seats", 4).put("exp", 2L).toString().toByteArray())
        val cert = "$certBody.${"A".repeat(43)}"
        val member = java.security.KeyPairGenerator.getInstance("EC").apply { initialize(java.security.spec.ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val mk = EntStore.uncompressed(member.public as java.security.interfaces.ECPublicKey)
        val g = EntStore.grant(kp.private, cert, 2, listOf("faith", "fitness"), 1797000000000L, mk, 5)
        val req = EntStore.memberRequest(member.private, cert, g, "sampleNonce")
        val proof = java.util.Base64.getUrlDecoder().decode(req.getString("sig"))
        assertTrue(java.security.Signature.getInstance("SHA256withECDSA").run {
            initVerify(member.public); update("hs-member|sampleNonce".toByteArray()); verify(proof)
        })
        assertEquals(2, EntStore.certBody(g)!!.getInt("v"))
        assertEquals(mk, EntStore.certBody(g)!!.getString("mk"))
        assertEquals(5, EntStore.certBody(g)!!.getInt("serial"))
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
        // Purged: mark done, one notice; nothing on the phone is touched, and the account stays signed in (Dec 17).
        val purged = m.substringAfter("private suspend fun finishPurged").substringBefore("\n    }\n")
        assertTrue(purged.contains("K_DONE, true") && purged.contains("PURGED_NOTICE"))
        assertFalse(purged.contains("delete") || purged.contains("forget") || purged.contains("signOut"))
        // Owner decision (Dec 17): accounts are back, so the move never deletes the account or signs it out.
        val run = m.substringAfter("suspend fun run(").substringBefore("fun memoryOnlyFirestore")
        assertTrue(run.indexOf("\"exported\", true") < run.indexOf("confirm(app)"))
        assertFalse(run.contains("deleteOnServer") || run.contains("v2/migrate/delete") || run.contains("signOut"))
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
        assertNull(com.holysteps.app.data.AiAvailability.block(teen = false, kids = false, paid = true))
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
        val b = RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 0, 50)
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(b.kg, "HmacSHA256")) }.doFinal("seal".toByteArray())
        assertTrue(mac.contentEquals(b.itemKey()))
    }

    // ── Help & support: a diagnostic summary the person sends themselves ──

    @Test fun theSupportSummaryHasOnlyTechnicalFacts() {
        val d = com.holysteps.app.data.SupportDiagnostics
        val el = com.holysteps.app.data.ErrorLog
        assertNull(el.clean("My period is late, pray for Anna in Boston"))   // free text never kept
        assertEquals("relay_get_403", el.clean("relay_get_403"))
        var ring = emptyList<Pair<String, Long>>()
        repeat(30) { ring = el.push(ring, "e$it", it.toLong()) }
        assertEquals(el.MAX, ring.size); assertEquals("e29", ring.last().first)
        val f = com.holysteps.app.data.SupportDiagnostics.Facts("1.4.500", 500, "15", "Pixel 9", "en-US",
            listOf("cycle" to 1_800_000_000_000L), storeVerified = true, orderId = "GPA.1234-5678-9012-34567", teen = false, kids = false,
            backupOn = true, lastBackup = 1_790_000_000_000L, encryptionOk = true, integrity = "OK",
            errors = listOf("relay_get_403" to 1_790_000_000_000L, "Anna's journal text" to 1L), serverReachable = true)
        val t = d.summary(f)
        assertTrue(t.contains("App: 1.4.500 (build 500)")); assertTrue(t.contains("Play order: GPA.1234-5678-9012-34567"))
        assertTrue(t.contains("cycle until 2027-01-15")); assertTrue(t.contains("Store verified: yes")); assertTrue(t.contains("relay_get_403"))
        assertFalse(t.contains("Anna")); assertFalse(t.contains("journal"))
        assertFalse(d.summary(f.copy(orderId = "not an order")).contains("not an order"))
        // HolySteps never sends it: only the person's own email app or clipboard.
        val code = src("data/SupportDiagnostics.kt")
        assertFalse(code.contains("Net.post")); assertTrue(code.contains("Intent.ACTION_SENDTO"))
    }
}
