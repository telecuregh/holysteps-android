package com.holysteps.app.localonly

import com.holysteps.app.data.AiAuthorization
import com.holysteps.app.data.AppLock
import com.holysteps.app.data.ByteSealer
import com.holysteps.app.data.FeatureUse
import com.holysteps.app.data.FirebaseGate
import com.holysteps.app.data.SealedCrypto
import com.holysteps.app.data.SealedFileWriter
import com.holysteps.app.data.SealedSharedPreferences
import com.holysteps.app.data.StorageHealth
import com.holysteps.app.data.TestSealer
import com.holysteps.app.data.relay.BoardCap
import com.holysteps.app.data.relay.BoardRules
import com.holysteps.app.data.relay.LocalGroup
import com.holysteps.app.data.relay.RelayApi
import com.holysteps.app.data.relay.RelayCrypto
import com.holysteps.app.data.relay.RelayModel
import com.holysteps.app.data.relay.RelaySign
import com.holysteps.app.firebase.FirebaseRepository
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigInteger
import java.nio.file.Files
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPrivateKeySpec

/**
 * SECURITY-REVIEW (Dec 15) Android fixes: signed group messages (1), board author caps (4), at-rest fail-closed (14),
 * privacy items (10: area flags, cc, App Check, Firebase only for the move), league keys from the secret code, and the
 * v3 AI authorizations.
 */
class SecurityFixesTest {
    private fun mainDir() = File("src/main/kotlin/com/holysteps/app").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app")
    private fun src(p: String) = File(mainDir(), p).readText()
    private val vec: JSONObject = JSONObject(javaClass.classLoader!!.getResource("relay_signing_v1.json")!!.readText())
    private val mb = vec.getString("mb")
    private fun key(n: String) = vec.getJSONObject("keys").getJSONObject(n)
    private val idA = key("owner").getString("id"); private val pubA = key("owner").getString("pub")
    private val idB = key("member").getString("id"); private val pubB = key("member").getString("pub")
    private val idC = key("attacker").getString("id"); private val pubC = key("attacker").getString("pub")
    private val T = 1765800000000L

    private fun priv(n: String): ByteArray {
        val params = (KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair().public as ECPublicKey).params
        return KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(BigInteger(key(n).getString("d"), 16), params)).encoded
    }
    private fun signed(n: String, msg: JSONObject): JSONObject = RelaySign.sign(priv(n), key(n).getString("pub"), mb, msg)
    private fun opened(env: JSONObject): JSONObject = (RelaySign.open(mb, env) as RelaySign.Result.Ok).msg
    private fun card(pub: String) = JSONObject().put("data", JSONObject().put("name", "x")).put("pub", pub).put("kid", 0)

    /** Owner A, admin B, member C; meta at T. */
    private fun group(admins: List<String> = listOf(idB)) = LocalGroup(
        gid = "70498fbd47a752678d86", kind = "family", epoch = 0, owner = idA, admins = admins, members = listOf(idA, idB, idC),
        inviteCode = "", gate = 0, meta = JSONObject().put("kind", "family").put("name", "X"), at = T, cap = 50,
        cards = mapOf(idA to card(pubA), idB to card(pubB), idC to card(pubC)), items = emptyMap(),
        state = mapOf("baton" to JSONObject().put("data", JSONObject()).put("at", T).put("from", idA)), metaAt = T)

    // ── 1. Signed group messages ─────────────────────────────────────────────

    @Test fun vectorKeysHashToTheirIds() {
        for (n in listOf("owner", "member", "attacker")) assertEquals(key(n).getString("id"), RelaySign.idOf(key(n).getString("pub")))
    }

    @Test fun validVectorsVerifyAndInvalidOnesAreDroppedForTheRightReason() {
        val valid = vec.getJSONArray("valid")
        for (i in 0 until valid.length()) assertTrue(valid.getJSONObject(i).getString("name"), RelaySign.open(mb, valid.getJSONObject(i).getJSONObject("env")) is RelaySign.Result.Ok)
        val bad = vec.getJSONArray("invalid")
        for (i in 0 until bad.length()) {
            val e = bad.getJSONObject(i)
            assertEquals(e.getString("name"), RelaySign.Result.Bad(e.getString("reason")), RelaySign.open(mb, e.getJSONObject("env")))
        }
        val rules = vec.getJSONArray("rules")
        for (i in 0 until rules.length()) assertTrue(RelaySign.open(mb, rules.getJSONObject(i).getJSONObject("env")) is RelaySign.Result.Ok)
    }

    @Test fun signAndOpenRoundTripAndBindTheMailbox() {
        val kp = SealedCrypto.newKeyPair()
        val id = RelaySign.idOf(kp.pub)!!
        val env = RelaySign.sign(kp.priv, kp.pub, mb, JSONObject().put("t", "post").put("from", id).put("at", 1).put("id", "p1"))
        assertTrue(RelaySign.open(mb, env) is RelaySign.Result.Ok)
        assertEquals(RelaySign.Result.Bad("bad_signature"), RelaySign.open(vec.getString("otherMb"), env))
        // The envelope still fits a relay item and survives the seal.
        val b = RelayCrypto.box("ABCDEFGHJKLMNPQRSTUVWXYZ23", 0, 50)
        val sealed = RelayCrypto.seal(b, RelaySign.sign(kp.priv, kp.pub, b.mb, JSONObject().put("t", "post").put("from", id)))!!
        assertTrue(RelaySign.open(b.mb, RelayCrypto.open(b, sealed)!!) is RelaySign.Result.Ok)
        val raw = ByteArray(64) { (it * 7 + 1).toByte() }.also { it[0] = 0x80.toByte(); it[32] = 0 }
        assertTrue(raw.contentEquals(RelaySign.derToRaw(RelaySign.rawToDer(raw))))
    }

    @Test fun anAdminCantMakeThemselvesOwnerButTheOwnerCanHandOver() {
        val g = group()
        val adminTry = RelayModel.apply(g, opened(vec.getJSONArray("rules").getJSONObject(0).getJSONObject("env")), "me", T + 10).group!!
        assertEquals(idA, adminTry.owner)
        val handOver = RelayModel.apply(g, opened(vec.getJSONArray("valid").getJSONObject(4).getJSONObject("env")), "me", T + 10).group!!
        assertEquals(idB, handOver.owner); assertEquals(listOf(idA), handOver.admins)
    }

    @Test fun anOlderOrReplayedMetaIsIgnored() {
        val g = group()
        val replay = RelayModel.apply(g, opened(vec.getJSONArray("valid").getJSONObject(0).getJSONObject("env")), "me", T + 10).group!!
        assertEquals("X", replay.meta!!.optString("name"))
    }

    @Test fun nobodyTakesAnotherMembersPlaceOrKey() {
        val g = group()
        // `was` naming the owner, from another key: a plain new card at most, never the owner's place.
        val was = RelayModel.apply(g, opened(vec.getJSONArray("rules").getJSONObject(1).getJSONObject("env")), "me", T + 10).group!!
        assertEquals(idA, was.owner); assertTrue(idA in was.members); assertEquals(pubA, was.cards[idA]!!.optString("pub"))
        // A card for B's id carrying C's key: refused by the model too (not only by the envelope).
        val swap = RelayModel.apply(g, JSONObject().put("t", "card").put("from", idB).put("pub", pubC).put("data", JSONObject()), "me", T + 10).group!!
        assertEquals(pubB, swap.cards[idB]!!.optString("pub"))
        // Moving from an older id whose card has the same key is accepted, owner role included.
        val legacy = "0123456789abcdef0123"
        val g2 = g.copy(owner = legacy, members = listOf(legacy, idC), admins = emptyList(), cards = mapOf(legacy to card(pubB), idC to card(pubC)))
        val moved = RelayModel.apply(g2, opened(signed("member", JSONObject().put("t", "card").put("from", idB).put("at", T + 11).put("pub", pubB).put("was", legacy).put("data", JSONObject()))), "me", T + 12).group!!
        assertEquals(idB, moved.owner); assertFalse(legacy in moved.members)
    }

    @Test fun unstateAndRemoveNeedTheRightSender() {
        val g = group()
        val un = RelayModel.apply(g, opened(vec.getJSONArray("rules").getJSONObject(2).getJSONObject("env")), "me", T + 10).group!!
        assertTrue("baton" in un.state)
        val rm = RelayModel.apply(g, opened(vec.getJSONArray("rules").getJSONObject(3).getJSONObject("env")), "me", T + 10).group!!
        assertTrue(idA in rm.members)
        val ownerRemoves = RelayModel.apply(g, JSONObject().put("t", "remove").put("from", idA).put("member", idC), "me", T + 10).group!!
        assertFalse(idC in ownerRemoves.members)
    }

    @Test fun aPostsAuthorIsTheProvenSender() {
        val g = group()
        val m = JSONObject().put("t", "post").put("from", idC).put("at", T + 5).put("id", "p1").put("ch", "post")
            .put("data", JSONObject().put("from", idA).put("authorUid", idA).put("name", "Ama"))
        val it = RelayModel.apply(g, m, "me", T + 6).group!!.items["p1"]!!.getJSONObject("data")
        assertEquals(idC, it.getString("from")); assertEquals(idC, it.getString("authorUid"))
    }

    @Test fun aSnapshotCantAddMembersOrForgedCardsToAGroupAlreadyHeld() {
        val g = group()
        val fake = "ffffffffffffffffffff"
        val snap = JSONObject().put("t", "snap").put("gid", g.gid).put("meta", JSONObject().put("name", "Y"))
            .put("roster", JSONObject().put("owner", idC).put("admins", JSONArray()).put("members", JSONArray(listOf(idA, idB, idC, fake))))
            .put("cards", JSONObject().put(fake, card(pubC)).put(idB, card(pubC))).put("state", JSONObject()).put("items", JSONObject())
        val out = RelayModel.mergeSnapshot(g, snap, "me")
        assertFalse(fake in out.members); assertFalse(fake in out.cards); assertEquals(idA, out.owner); assertEquals(pubB, out.cards[idB]!!.optString("pub"))
    }

    @Test fun rekeysWrapOnlyToVerifiedCards() {
        assertTrue(RelaySign.verifiedCard(idB, pubB))
        assertFalse(RelaySign.verifiedCard(idB, pubC))
        assertFalse(RelaySign.verifiedCard("legacyFirebaseUid0123456789", pubB))
        assertTrue(src("data/relay/RelayGroups.kt").contains("takeIf { RelaySign.verifiedCard(m, it) }"))
    }

    @Test fun incomingGroupItemsAreVerifiedAndOutgoingOnesSigned() {
        val s = src("data/relay/RelayGroups.kt")
        assertTrue(s.contains("RelaySign.open(b.mb, env) as? RelaySign.Result.Ok"))
        assertTrue(s.contains("RelaySign.sign(kp.priv, kp.pub, b.mb"))
        // The member id is the key's hash, and the identity key is never silently replaced.
        assertTrue(s.contains("RelaySign.idOf(SealedKeys.myPub(ctx))"))
        assertTrue(src("data/SealedCrypto.kt").contains("if (pub != null) throw IllegalStateException"))
    }

    // ── 4. Board author caps ─────────────────────────────────────────────────

    @Test fun boardChainMatchesTheVector() {
        val c = vec.getJSONObject("boardChain")
        val cap0 = c.getString("cap0")
        for (i in 0..4) assertEquals(c.getJSONObject("chain").getString("H^$i"), BoardCap.hn(cap0, i))
        val v0 = BoardCap.version(cap0, 4, 0); val v1 = BoardCap.version(cap0, 4, 1)
        assertEquals(BoardCap.hn(cap0, 4), v0.ah); assertEquals(BoardCap.hn(cap0, 3), v0.unputAc)
        assertTrue(BoardCap.accepts(v0.ah, v1.ah)); assertFalse(BoardCap.accepts(v0.ah, v0.ah)); assertFalse(BoardCap.accepts(v1.ah, v0.ah))
        assertEquals(v0.ah, BoardCap.h(v0.unputAc))   // the server's check for an early delete
    }

    @Test fun onlyTheAuthorCanEditOrDeleteABoardItem() {
        val cap0 = BoardCap.newCap()
        val tombs = HashSet<String>(); val pending = HashMap<String, String>()
        var items = BoardRules.apply(emptyMap(), tombs, pending, JSONObject().put("t", "post").put("id", "p").put("text", "hi").put("ah", BoardCap.version(cap0, BoardCap.N, 0).ah), 1000, 0)
        val published = items["p"]!!.getString("ah")
        // Anyone can see `ah`: re-sending it doesn't edit or delete.
        items = BoardRules.apply(items, tombs, pending, JSONObject().put("t", "post").put("id", "p").put("text", "forged").put("ah", published), 1000, 0)
        items = BoardRules.apply(items, tombs, pending, JSONObject().put("t", "tomb").put("id", "p").put("ah", published), 1000, 0)
        assertEquals("hi", items["p"]!!.getString("text"))
        // The author's edit, then a reuse of the edit's revealed value: refused.
        val v1 = BoardCap.version(cap0, BoardCap.N, 1).ah
        items = BoardRules.apply(items, tombs, pending, JSONObject().put("t", "post").put("id", "p").put("text", "edited").put("ah", v1), 1000, 0)
        assertEquals("edited", items["p"]!!.getString("text"))
        items = BoardRules.apply(items, tombs, pending, JSONObject().put("t", "post").put("id", "p").put("text", "forged").put("ah", v1), 1000, 0)
        assertEquals("edited", items["p"]!!.getString("text"))
        items = BoardRules.apply(items, tombs, pending, JSONObject().put("t", "tomb").put("id", "p").put("ah", BoardCap.version(cap0, BoardCap.N, 2).ah), 1000, 0)
        assertNull(items["p"])
    }

    @Test fun aTombBeforeItsItemBlocksItOnlyWithTheCap() {
        val cap0 = BoardCap.newCap()
        val tombs = HashSet<String>(); val pending = HashMap<String, String>()
        var items = BoardRules.apply(emptyMap(), tombs, pending, JSONObject().put("t", "tomb").put("id", "q").put("ah", BoardCap.newCap()), 1000, 0)
        items = BoardRules.apply(items, tombs, pending, JSONObject().put("t", "q").put("id", "q").put("ah", BoardCap.version(cap0, 16, 0).ah), 1000, 0)
        assertTrue("q" in items)
        val tombs2 = HashSet<String>(); val pending2 = HashMap<String, String>()
        var i2 = BoardRules.apply(emptyMap(), tombs2, pending2, JSONObject().put("t", "tomb").put("id", "q").put("ah", BoardCap.version(cap0, 16, 1).ah), 1000, 0)
        i2 = BoardRules.apply(i2, tombs2, pending2, JSONObject().put("t", "q").put("id", "q").put("ah", BoardCap.version(cap0, 16, 0).ah), 1000, 0)
        assertFalse("q" in i2)
    }

    @Test fun sharedCupCapsStepByTheHour() {
        val cap = BoardCap.h("hs-cup-cap-v1|church")
        val a = BoardCap.sharedVersion(cap, 1_790_000_000_000L); val b = BoardCap.sharedVersion(cap, 1_790_000_000_000L + 5 * 3_600_000L)
        assertTrue(BoardCap.accepts(a.ah, b.ah)); assertFalse(BoardCap.accepts(b.ah, a.ah))
    }

    @Test fun boardItemsNoLongerPublishIdsAsAuthorTags() {
        val repo = src("firebase/FirebaseRepository.kt")
        assertFalse(repo.contains(".put(\"ah\", uid)")); assertFalse(repo.contains(".put(\"ah\", entry.uid)")); assertFalse(repo.contains("\"ah\" to key"))
        assertFalse(repo.contains("\"t\", \"ans\""))
        assertTrue(repo.contains("tombMine(") && repo.contains("putMine("))
    }

    // ── Leagues: keys from the secret league code ────────────────────────────

    @Test fun leagueKeysComeFromTheSecretCodeOnly() {
        val s1 = RelayApi.leagueSecret("ABCDEFGHJKLMNPQRSTUVWXYZ23", "2026-12-14")
        val s2 = RelayApi.leagueSecret("ZBCDEFGHJKLMNPQRSTUVWXYZ23", "2026-12-14")
        assertNotEquals(RelayCrypto.box(s1, 0, 50).mb, RelayCrypto.box(s2, 0, 50).mb)
        assertFalse(src("firebase/FirebaseRepository.kt").contains("leagueCohortSecret"))
        assertFalse(src("data/relay/RelayApi.kt").contains("holysteps-public-v1:leagues"))
        assertEquals("ABCDEFGHJKLMNPQRSTUVWXYZ23", FirebaseRepository.leagueCodeFrom("LEAGUE-ABCDEFGHJKLMNPQRSTUVWXYZ23"))
        assertEquals("ABCDEFGHJKLMNPQRSTUVWXYZ23", FirebaseRepository.leagueCodeFrom("https://holysteps.org/join#c=LEAGUE&k=ABCDEFGHJKLMNPQRSTUVWXYZ23"))
        assertNull(FirebaseRepository.leagueCodeFrom("LEAGUE-ABC"))
        assertNull(FirebaseRepository.leagueCodeFrom("ABCDEFGHJKLMNPQRSTUVWXYZ10"))   // 1 and 0 aren't in the alphabet
    }

    // ── 14. At rest: never plaintext, fail closed ────────────────────────────

    private class Flaky(val inner: TestSealer = TestSealer()) : ByteSealer {
        var down = true
        override fun seal(plain: ByteArray): ByteArray = if (down) throw IllegalStateException("keystore") else inner.seal(plain)
        override fun open(data: ByteArray) = inner.open(data)
        override fun isSealed(data: ByteArray) = inner.isSealed(data)
    }

    @Test fun aFileThatCantBeSealedStaysInMemoryAndIsWrittenSealedLater() {
        val dir = Files.createTempDirectory("sfw").toFile()
        val f = File(dir, "g.g")
        val sealer = Flaky()
        val scheduled = ArrayList<() -> Unit>()
        val w = SealedFileWriter(sealer) { _, r -> scheduled += r }
        assertFalse(w.write(f, "secret group".toByteArray()))
        assertFalse("nothing on disk", f.exists())
        assertEquals("secret group", String(w.pending(f)!!))
        assertTrue(StorageHealth.unsaved)
        assertEquals(1, scheduled.size)
        sealer.down = false
        scheduled.removeAt(0).invoke()
        assertTrue(sealer.isSealed(f.readBytes())); assertEquals("secret group", String(sealer.open(f.readBytes())))
        assertNull(w.pending(f)); assertFalse(w.hasPending())
        assertFalse(String(f.readBytes(), Charsets.ISO_8859_1).contains("secret group"))
    }

    @Test fun aSealedPrefsStoreNeverWritesPlaintextWhenSealingFails() {
        val root = Files.createTempDirectory("sp").toFile()
        val sealer = TestSealer().apply { broken = true }   // returns the plaintext, as the old fallback did
        val file = File(root, "x.hsp")
        val p = SealedSharedPreferences("x", file, sealer, null, dispatch = { it.run() })
        assertFalse(p.edit().putString("cycle", "day 3").commit())
        assertFalse("no plaintext file", file.exists())
        assertEquals("day 3", p.getString("cycle", null))   // kept in memory
        assertTrue(p.unsaved)
        sealer.broken = false
        assertTrue(p.edit().putString("other", "1").commit())
        assertTrue(sealer.isSealed(file.readBytes())); assertFalse(p.unsaved)
    }

    @Test fun localCryptoNeverFallsBackToPlaintext() {
        val lc = src("data/LocalCrypto.kt")
        assertFalse(lc.contains("getOrElse { plain }"))
        assertTrue(lc.contains("fun seal(plain: ByteArray): ByteArray = CryptoRetry.attempt("))
        assertFalse(File(mainDir(), "../../../../../../../wear/src/main/kotlin/com/holysteps/app/wear/WearPrefs.kt").takeIf { it.exists() }?.readText()?.contains("getOrElse { plain }") ?: false)
    }

    @Test fun anUnreadableLockFailsClosedAndPasswordsAreThrottled() {
        assertEquals(AppLock.MODE_UNREADABLE, AppLock.effectiveMode(null, markerExists = true))
        assertNull(AppLock.effectiveMode(null, markerExists = false))
        assertEquals(AppLock.MODE_PASSWORD, AppLock.effectiveMode(AppLock.MODE_PASSWORD, markerExists = true))
        assertFalse(AppLock.passwordOk("12345")); assertTrue(AppLock.passwordOk("123456"))
        for (n in 0 until AppLock.FREE_TRIES) assertEquals(0L, AppLock.delayFor(n))
        assertEquals(30_000L, AppLock.delayFor(5)); assertEquals(60_000L, AppLock.delayFor(6)); assertEquals(120_000L, AppLock.delayFor(7))
        assertEquals(3_600_000L, AppLock.delayFor(40))
        assertEquals(20_000L, AppLock.waitLeft(5, lastFailAt = 1_000_000L, now = 1_010_000L))
        assertEquals(0L, AppLock.waitLeft(5, lastFailAt = 1_000_000L, now = 1_031_000L))
        assertEquals("clock moved back: the whole wait", 30_000L, AppLock.waitLeft(5, lastFailAt = 1_000_000L, now = 500_000L))
        // "Forgot password?" no longer turns the lock off.
        assertFalse(src("ui/screens/AppLockScreen.kt").contains("AppLock.disable(ctx); onRestoreBackup()"))
    }

    // ── 10. Privacy ──────────────────────────────────────────────────────────

    @Test fun wellnessAreasAreADailyFlagAndNothingInside() {
        val b = FeatureUse.batch("2026-12-14", "1.4.420", "15", "US", false, mapOf("cycle_opened" to 7, "baby_opened" to 1, "bible_read" to 7))
        assertEquals(1, b.getJSONObject("counts").getInt("cycle_opened")); assertEquals(7, b.getJSONObject("counts").getInt("bible_read"))
        for (k in FeatureUse.AREA_FLAGS) assertTrue(k in FeatureUse.ALLOWED)
        assertNull(FeatureUse.counterForUse("cycle_opened")); assertNull(FeatureUse.counterForUse("cycle_logged"))
        assertNull(FeatureUse.counterForUse("freedom_started")); assertNull(FeatureUse.counterForUse("baby_feed_logged"))
        assertEquals("cycle_opened", FeatureUse.counterForRoute("cycle_log"))
        assertEquals("freedom_opened", FeatureUse.counterForRoute("freedom_journal"))
    }

    @Test fun countryComesFromThePlayStoreOrLocaleOnly() {
        assertEquals("GH", FeatureUse.country("gh", "US")); assertEquals("US", FeatureUse.country(null, "us")); assertEquals("ZZ", FeatureUse.country(null, ""))
        val f = src("data/FeatureUse.kt")
        assertFalse(f.contains("simCountryIso")); assertFalse(f.contains("networkCountryIso"))
    }

    @Test fun firebaseAuthFirestoreAndAppCheckOpenOnlyForTheMove() {
        assertTrue(FirebaseGate.mayOpen(migrationDone = false, persistedUser = true, kids = false, teen = false))
        assertFalse(FirebaseGate.mayOpen(migrationDone = false, persistedUser = false, kids = false, teen = false))   // fresh install
        assertFalse(FirebaseGate.mayOpen(migrationDone = true, persistedUser = true, kids = false, teen = false))     // moved already
        assertFalse(FirebaseGate.mayOpen(migrationDone = false, persistedUser = true, kids = true, teen = false))     // Kids Profile
        assertFalse(FirebaseGate.mayOpen(migrationDone = false, persistedUser = true, kids = false, teen = true))
        val dir = Files.createTempDirectory("sp").toFile()
        assertFalse(FirebaseGate.hasPersistedUser(dir))
        File(dir, "com.google.firebase.auth.api.Store.W0RFRkFVTFRd.xml").writeText("<map><string name=\"other\">x</string></map>")
        assertFalse(FirebaseGate.hasPersistedUser(dir))
        File(dir, "com.google.firebase.auth.api.Store.W0RFRkFVTFRd.xml").writeText("<map><string name=\"com.google.firebase.auth.FIREBASE_USER\">{}</string></map>")
        assertTrue(FirebaseGate.hasPersistedUser(dir))
        // Nothing at launch; no other way in.
        val app = src("HolyStepsApp.kt")
        assertFalse(app.contains("AppCheckSetup.install")); assertFalse(app.contains("memoryOnlyFirestore()"))
        val appCheck = src("security/AppCheckSetup.kt")
        assertTrue(appCheck.contains("setTokenAutoRefreshEnabled(false)")); assertFalse(appCheck.contains("setTokenAutoRefreshEnabled(true)"))
        val offenders = mainDir().walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }
            .filter { it.name !in setOf("FirebaseGate.kt", "LocalOnlyMigration.kt") }
            .filter { f -> f.readText().let { it.contains("FirebaseAuth.getInstance()") || it.contains("FirebaseFirestore.getInstance()") || it.contains("Firebase.auth") || it.contains("Firebase.firestore") || it.contains("AppCheckSetup.install(") } }
            .map { it.name }.toList()
        assertEquals(emptyList<String>(), offenders)
        val mig = src("data/LocalOnlyMigration.kt")
        assertTrue(mig.contains("FirebaseGate.hasPersistedUser(") && mig.contains("FirebaseGate.currentUser(app)") && mig.contains("FirebaseGate.firestore(ctx)"))
    }

    // ── AI authorizations v3 ─────────────────────────────────────────────────

    @Test fun aiAuthorizationsNameNoProviderRetentionOrCountry() {
        for (k in listOf(AiAuthorization.CHAT, AiAuthorization.JOURNAL)) for (es in listOf(false, true)) {
            val t = AiAuthorization.text(k, es, "2027-12-15")
            val all = t.title + t.body
            assertFalse(all.contains("{")); assertTrue(all.contains("2027-12-15"))
            assertFalse(Regex("\\d+ (days|días)").containsMatchIn(all)); assertFalse(all.contains("train") || all.contains("entrenar"))
            assertTrue(all.contains(if (es) "nuestro proveedor de servicios de IA" else "our AI service provider"))
        }
        assertEquals("Authorization to send your chat messages to our AI service provider", AiAuthorization.text(AiAuthorization.CHAT, false, "x").title)
        assertEquals("Autorización para enviar entradas del diario a nuestro proveedor de servicios de IA para reflexiones", AiAuthorization.text(AiAuthorization.JOURNAL, true, "x").title)
        assertTrue(AiAuthorization.inForce("2026-12-15", java.time.LocalDate.parse("2027-12-14")))
        assertFalse(AiAuthorization.inForce("2026-12-15", java.time.LocalDate.parse("2027-12-15")))
        assertFalse(AiAuthorization.inForce(null, java.time.LocalDate.parse("2027-01-01")))
        assertTrue(src("ui/screens/AiChatScreen.kt").contains("AiAuthorization.allowed(authCtx, com.holysteps.app.data.AiAuthorization.CHAT)"))
    }

    // ── SUBPOENA-EXPOSURE A4/A5: no Google STUN, maps only through our proxy, generic identity ──

    @Test fun noGoogleStunAndNoDirectOpenStreetMap() {
        val link = src("data/ComputerLink.kt")
        assertFalse(link.contains("stun.l.google.com")); assertFalse(link.contains("stun1.l.google.com"))
        assertTrue(link.contains("\"stun:holysteps.org:3478\""))
        val map = src("ui/screens/WalkMap.kt")
        assertFalse(map.contains("openstreetmap.org")); assertFalse(map.contains("osmUrl")); assertFalse(map.contains("VERSION_NAME"))
        assertFalse(src("data/MapMath.kt").contains("tile.openstreetmap.org"))
        assertFalse(src("data/EnvLog.kt").contains("HolySteps/${'$'}"))
        assertFalse(src("ui/WalkCardMap.kt").contains("versionName"))
    }
}
