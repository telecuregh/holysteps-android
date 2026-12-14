package com.holysteps.app

import com.holysteps.app.data.AppLinks
import com.holysteps.app.data.DuelChallenge
import com.holysteps.app.data.FaithFamily
import com.holysteps.app.data.FaithFamilySync
import com.holysteps.app.data.InstallAttribution
import com.holysteps.app.data.InviteLinks
import com.holysteps.app.data.LinkPayload
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** My Faith Family, Android (TREE-CONTRACT.md §7 vectors and §9.1). */
class FaithFamilyTest {
    private val T = "ABCDEFGHJKLMNPQR"
    private val B = "74103268825825204c986fd04a6985970a9df38ade1c6f5cd7a0f9f3f9c13e84"
    private val K = "50854fb3f6780e852713dbcbc7db5c1035da3591bf49993a1dae9ed9850d1283"
    private val W = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"
    private val S = "ea866a757e4c38babfa8127cbe9a409d3e1f93a00ff1488ff735fcf917afffd0"
    private val BOX = "SFNWAQcHBwcHBwcHBwcHBw4Uug8jNPHOZJR+e0KBPur2i7cOQGfjYWp8u3SF5CgQZ4UFE4IF/ci6Vg8V79Lo/5lM3LOa/47y2QULdOFvDZe7NV4t8bZ5SigN39ZfnPLDhJbPT6vipz6aaFq45b26CL+12pfIprpUWL8QdSeaCn8="
    private val NONCE = ByteArray(12) { 7 }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun root(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun src(path: String) = File(root(), "kotlin/com/holysteps/app/$path").readText()
    private val newFiles = listOf("data/FaithFamily.kt", "data/FaithFamilySync.kt", "ui/screens/FaithFamilyScreen.kt", "ui/FaithFamilyCard.kt")

    private fun rawSeal(key: ByteArray, b: String, plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, NONCE))
        c.updateAAD("ff/$b".toByteArray())
        return java.util.Base64.getEncoder().encodeToString(byteArrayOf('H'.code.toByte(), 'S'.code.toByte(), 'V'.code.toByte(), 1) + NONCE + c.doFinal(plain.toByteArray()))
    }

    private fun padded(json: (String) -> String): String { val base = json(""); return json("0".repeat(96 - base.length)) }

    private fun state(vararg ns: Int, first: String = "2026-12-01") = FaithFamily.State(
        firstOpenDay = first,
        invites = listOf(FaithFamily.Invite(T, B, "family", "2026-12-01", slots = ns.mapIndexed { i, n ->
            FaithFamily.Slot("%064x".format(i + 1), n, 0, "2026-W50", "2026-12-10")
        })),
    )

    @Test fun vector_boxId_key_slotId() {
        assertEquals(B, FaithFamily.boxId(T))
        assertEquals(K, hex(FaithFamily.boxKey(T, B)))
        assertEquals(W, FaithFamily.b64url(ByteArray(32) { it.toByte() }))
        assertEquals(S, FaithFamily.slotId(W))
        assertTrue(FaithFamily.isSlotSecret(W))
    }

    @Test fun vector_opensSharedBox() {
        val o = FaithFamily.openSlot(FaithFamily.boxKey(T, B), B, BOX)
        assertNotNull(o)
        assertEquals(5, o!!.n); assertEquals(3, o.k); assertEquals("2026-W50", o.jw)
        // Our own seal with the same nonce is byte for byte the shared vector.
        assertEquals(BOX, FaithFamily.sealSlot(FaithFamily.boxKey(T, B), B, 5, 3, "2026-W50", NONCE))
        assertEquals("{\"v\":1,\"n\":5,\"k\":3,\"jw\":\"2026-W50\",\"p\":\"000000000000000000000000000000000000000000000000000000\"}", FaithFamily.plaintext(5, 3, "2026-W50"))
    }

    @Test fun seal_isAlways172Chars_andRoundTrips() {
        val key = FaithFamily.boxKey(T, B)
        for (n in listOf(0, 1, 99999)) for (k in listOf(0, 10000)) {
            assertEquals(96, FaithFamily.plaintext(n, k, "2026-W50").toByteArray().size)
            val box = FaithFamily.sealSlot(key, B, n, k, "2026-W50")
            assertEquals(172, box.length)
            // 128 bytes in standard base64: one "=" of padding (the shared vector ends "...Cn8=").
            assertTrue(box.startsWith("SFNWA") && box[5] in "QRSTUVWXYZabcdef" && box.endsWith("=") && !box.endsWith("=="))
            assertEquals(FaithFamily.Opened(n, k, "2026-W50"), FaithFamily.openSlot(key, B, box))
        }
        assertEquals(172, FaithFamily.sealSlot(key, B, 100000, 10000, "2026-W53").length)
    }

    @Test fun openSlot_rejectsWrongSize_outOfRange_wrongAad() {
        val key = FaithFamily.boxKey(T, B)
        assertNull(FaithFamily.openSlot(key, B, BOX.dropLast(4)))
        assertNull(FaithFamily.openSlot(key, B, null))
        // A box whose plaintext isn't 96 bytes.
        assertNull(FaithFamily.openSlot(key, B, rawSeal(key, B, "{\"v\":1,\"n\":5,\"k\":3,\"jw\":\"2026-W50\",\"p\":\"\"}")))
        // n or k out of range.
        assertNull(FaithFamily.openSlot(key, B, rawSeal(key, B, padded { "{\"v\":1,\"n\":100001,\"k\":3,\"jw\":\"2026-W50\",\"p\":\"$it\"}" })))
        assertNull(FaithFamily.openSlot(key, B, rawSeal(key, B, padded { "{\"v\":1,\"n\":5,\"k\":10001,\"jw\":\"2026-W50\",\"p\":\"$it\"}" })))
        assertNull(FaithFamily.openSlot(key, B, rawSeal(key, B, padded { "{\"v\":1,\"n\":-1,\"k\":0,\"jw\":\"2026-W50\",\"p\":\"$it\"}" })))
        // The right shape still opens through the same path.
        assertNotNull(FaithFamily.openSlot(key, B, rawSeal(key, B, padded { "{\"v\":1,\"n\":7,\"k\":2,\"jw\":\"2026-W50\",\"p\":\"$it\"}" })))
        // Wrong AAD (another box) and wrong key.
        val other = FaithFamily.boxId("ABCDEFGHJKLMNPQS")
        assertNull(FaithFamily.openSlot(key, other, BOX))
        assertNull(FaithFamily.openSlot(FaithFamily.boxKey("ABCDEFGHJKLMNPQS", B), B, BOX))
    }

    @Test fun typedForm_parsesAndRejects() {
        assertEquals("FF-ABCD-EFGH-JKLM-NPQR", FaithFamily.typed(T))
        assertEquals(T, FaithFamily.parseTyped("ff-abcd efgh-jklm npqr"))
        assertEquals(T, FaithFamily.parseTyped("ABCDEFGHJKLMNPQR"))
        assertEquals(T, FaithFamily.parseTyped("FF-ABCD-EFGH-JKLM-NPQR"))
        assertNull(FaithFamily.parseTyped("FF-ABCD-EFGH-JKLM-NPQ0"))
        assertNull(FaithFamily.parseTyped("ABCD"))
        assertNull(FaithFamily.parseTyped(""))
        assertEquals(T, FaithFamily.tokenFromText("https://holysteps.org/family#t=$T&r=AB12CD"))
    }

    @Test fun isoWeek_vectors() {
        assertEquals("2026-W50", FaithFamily.isoWeek("2026-12-10"))
        assertEquals("2026-W53", FaithFamily.isoWeek("2027-01-01"))
        assertEquals("2027-W01", FaithFamily.isoWeek("2027-01-04"))
        assertEquals("2026-W01", FaithFamily.isoWeek("2025-12-29"))
        assertEquals("2026-12-07", FaithFamily.weekMonday("2026-W50"))
    }

    @Test fun bucket_vectors() {
        val v = mapOf(1 to "1", 2 to "2", 3 to "3-5", 5 to "3-5", 6 to "6-10", 10 to "6-10", 11 to "11-25", 26 to "26-50", 51 to "51-100", 101 to "101+")
        v.forEach { (n, b) -> assertEquals("size $n", b, FaithFamily.bucket(n)) }
        assertEquals(FaithFamily.TALLY_BUCKETS.toSet(), (1..200).map { FaithFamily.bucket(it) }.toSet())
    }

    @Test fun counting_directAndFurther() {
        val s = state(0, 2, 3)
        assertEquals(3, s.direct)
        assertEquals(5, s.further)
        assertEquals("You brought 3 people to HolySteps, and they brought 5 more.", FaithFamily.headline(s.direct, s.further))
        assertEquals(8 to 3, FaithFamily.myCounts(s))
        // A slot missing from one read stays; missing twice in a row, it's gone. A new row is added.
        val key = FaithFamily.boxKey(T, B)
        val inv = s.invites[0]
        val rows = listOf(inv.slots[0].s to FaithFamily.sealSlot(key, B, 1, 1, "2026-W50"), S to FaithFamily.sealSlot(key, B, 0, 0, "2026-W51"))
        val once = FaithFamily.applyRead(inv, rows, "2026-12-11")
        assertEquals(4, once.slots.size)
        assertEquals(1, once.slots.first { it.s == inv.slots[1].s }.missing)
        val twice = FaithFamily.applyRead(once, rows, "2026-12-12")
        assertEquals(listOf(inv.slots[0].s, S).toSet(), twice.slots.map { it.s }.toSet())
        assertEquals(1, twice.slots.first { it.s == inv.slots[0].s }.n)
    }

    @Test fun headline_singularAndZero() {
        assertEquals("Your tree starts with you. Invite someone to grow it.", FaithFamily.headline(0, 0))
        assertEquals("You brought 1 person to HolySteps.", FaithFamily.headline(1, 0))
        assertEquals("You brought 1 person to HolySteps, and they brought 4 more.", FaithFamily.headline(1, 4))
        assertEquals("You brought 2 people to HolySteps.", FaithFamily.headline(2, 0))
        assertEquals("You brought 2 people to HolySteps, and they brought 4 more.", FaithFamily.headline(2, 4))
        assertEquals("I brought 1 person to HolySteps.", FaithFamily.cardLine(1, 0))
        assertEquals("I brought 1 person to HolySteps, and they brought 9 more.", FaithFamily.cardLine(1, 9))
        assertEquals("I brought 3 people to HolySteps.", FaithFamily.cardLine(3, 0))
        assertEquals("I brought 3 people to HolySteps, and they brought 9 more.", FaithFamily.cardLine(3, 9))
        assertEquals("1 person", FaithFamily.peopleLabel(1)); assertEquals("4 people", FaithFamily.peopleLabel(4))
    }

    @Test fun eligibility_rules() {
        val today = "2026-12-10"
        val fresh = FaithFamily.State(firstOpenDay = "2026-12-01")
        val other = "ZZZZZZZZZZZZZZZZ"
        val ok = FaithFamily.Eligibility.OK
        assertEquals(ok, FaithFamily.eligibility(fresh, other, today, teen = false, kids = false, flagOn = true))
        assertEquals(FaithFamily.Eligibility.TEEN, FaithFamily.eligibility(fresh, other, today, teen = true, kids = false, flagOn = true))
        assertEquals(FaithFamily.Eligibility.KIDS, FaithFamily.eligibility(fresh, other, today, teen = false, kids = true, flagOn = true))
        assertEquals(FaithFamily.Eligibility.OFF, FaithFamily.eligibility(fresh, other, today, teen = false, kids = false, flagOn = false))
        val withParent = fresh.copy(parent = FaithFamily.Parent(T, B, W, "2026-W50"))
        assertEquals(FaithFamily.Eligibility.HAS_PARENT, FaithFamily.eligibility(withParent, other, today, false, false, true))
        assertEquals(FaithFamily.Eligibility.HAS_CHILDREN, FaithFamily.eligibility(state(0), other, today, false, false, true))
        // Day 14 is still new; day 15 is not.
        assertEquals(ok, FaithFamily.eligibility(FaithFamily.State(firstOpenDay = "2026-11-26"), other, today, false, false, true))
        assertEquals(FaithFamily.Eligibility.TOO_OLD, FaithFamily.eligibility(FaithFamily.State(firstOpenDay = "2026-11-25"), other, today, false, false, true))
        val own = fresh.copy(invites = listOf(FaithFamily.Invite(T, B, "family", today)))
        assertEquals(FaithFamily.Eligibility.OWN_TOKEN, FaithFamily.eligibility(own, T, today, false, false, true))
        assertEquals(FaithFamily.Eligibility.BAD_CODE, FaithFamily.eligibility(fresh, "nope", today, false, false, true))
        assertNull(FaithFamily.refusal(ok))
        assertEquals("That code isn't valid.", FaithFamily.refusal(FaithFamily.Eligibility.BAD_CODE))
        assertEquals("This invite is for people new to HolySteps.", FaithFamily.refusal(FaithFamily.Eligibility.TOO_OLD))
        // The sheet's state round-trips through the contract's JSON.
        val back = FaithFamily.fromJson(FaithFamily.toJson(withParent.copy(pendingToken = other)).toString())
        assertEquals(withParent.copy(pendingToken = other), back)
    }

    @Test fun noCycle_whenPhoneHasChildren() {
        // A phone that brought anyone (now, or ever) can never pick a parent, so the tree can't loop back on itself.
        val today = "2026-12-03"
        val hadChild = FaithFamily.State(firstOpenDay = "2026-12-01", everHadChild = true)
        assertEquals(FaithFamily.Eligibility.HAS_CHILDREN, FaithFamily.eligibility(hadChild, "ZZZZZZZZZZZZZZZZ", today, false, false, true))
        val normalized = FaithFamily.normalize(state(0, first = "2026-12-01"), today)
        assertTrue(normalized.everHadChild)
        assertFalse(FaithFamily.mayEnterCode(normalized, today, false, false, true))
        assertTrue(FaithFamily.mayEnterCode(FaithFamily.State(firstOpenDay = "2026-12-01"), today, false, false, true))
    }

    @Test fun requests_haveNoAuthorizationOrIds() {
        val reqs = listOf(
            FaithFamilySync.slotReq(B, W, BOX) to setOf("v", "b", "w", "box"),
            FaithFamilySync.deleteReq(B, W) to setOf("v", "b", "w"),
            FaithFamilySync.readReq(FaithFamily.padIds(listOf(B))) to setOf("v", "ids"),
            FaithFamilySync.tallyReq("2026-W50", "3-5") to setOf("v", "week", "bucket"),
        )
        for ((r, keys) in reqs) {
            assertTrue(r.url.startsWith("https://holysteps.org/holysteps/api/family/"))
            assertEquals(keys, r.body.keys().asSequence().toSet())
            assertEquals(1, r.body.getInt("v"))
            assertEquals(setOf("Content-Type"), r.headers.keys)
            val c = FaithFamilySync.connection(r)
            assertNull(c.getRequestProperty("Authorization"))
            assertNull(c.getRequestProperty("Cookie"))
            assertFalse(c.requestProperties.keys.filterNotNull().any { it.startsWith("X-", ignoreCase = true) || it.equals("Authorization", true) || it.equals("Cookie", true) })
            assertEquals("POST", c.requestMethod)
            assertFalse(c.useCaches)
        }
        val sync = src("data/FaithFamilySync.kt")
        assertFalse(sync.contains("idToken") || sync.contains("setRequestProperty(\"Authorization") || sync.contains("FirebaseAuth"))
    }

    @Test fun read_isPaddedToMultipleOf8_withDecoys() {
        for (n in listOf(0, 1, 7, 8, 9, 63, 64)) {
            val ids = (0 until n).map { "%064x".format(it + 1) }
            val padded = FaithFamily.padIds(ids)
            assertEquals(0, padded.size % 8)
            assertTrue(padded.size >= 8 && padded.size <= 64)
            assertTrue(padded.containsAll(ids))
            assertTrue(padded.all { FaithFamily.isBoxId(it) })
            assertEquals(padded.size, padded.toSet().size)
        }
        // The real ids are not always first: the order is shuffled.
        val ids = (0 until 3).map { "%064x".format(it + 1) }
        assertTrue((0 until 30).any { FaithFamily.padIds(ids).take(3) != ids })
    }

    @Test fun teen_makesNoCallsAndNoFt() {
        assertFalse(FaithFamily.allowedFor(teen = true, kids = false, flagOn = true))
        assertFalse(FaithFamily.allowedFor(teen = false, kids = true, flagOn = true))
        assertFalse(FaithFamily.allowedFor(teen = false, kids = false, flagOn = false))
        assertTrue(FaithFamily.allowedFor(teen = false, kids = false, flagOn = true))
        for (via in FaithFamily.VIAS) {
            assertEquals("", FaithFamily.tokenFor(via, teen = true, kids = false, flagOn = true))
            assertEquals("", FaithFamily.tokenFor(via, teen = false, kids = true, flagOn = true))
            assertTrue(FaithFamily.isToken(FaithFamily.tokenFor(via, teen = false, kids = false, flagOn = true)))
        }
        // An empty token adds nothing to any link.
        val invite = "FAITH-ABCDEFGHJK-$T"
        assertFalse(InviteLinks.url(invite, null, "").contains("ft="))
        assertFalse(DuelChallenge.linkFor("K7M2QX9HTW4P", "", "").contains("ft="))
        // Every mailbox call goes through allowed(), which is off for teens and Kids profiles.
        val sync = src("data/FaithFamilySync.kt")
        assertTrue(sync.contains("fun allowed(): Boolean = FaithFamily.active()"))
        assertTrue(Regex("fun onForeground[\\s\\S]{0,200}if \\(!allowed\\(\\)\\) return").containsMatchIn(sync))
        assertTrue(src("data/FaithFamily.kt").contains("allowedFor(teen = TeenMode.isTeen, kids = KidsMode.active, flagOn = FaithFamilyFlag.on)"))
    }

    @Test fun attribution_neverSendsFt() {
        val tags = InstallAttribution.parse("utm_source=share&utm_medium=link&utm_content=family&ft=$T&r=AB12CD34")
        assertEquals(T, tags["ft"])
        val body = InstallAttribution.countBody(tags, "", install = true).toString()
        assertFalse(body.contains("ft")); assertFalse(body.contains(T))
        assertFalse(InstallAttribution.countBody(tags, "friend", install = false).toString().contains(T))
    }

    @Test fun takeFamilyToken_readsOnceAndStrips() {
        val stored = "utm_source=share&utm_medium=link&utm_content=family&ft=$T&r=AB12CD34"
        assertEquals(T, FaithFamily.tokenInReferrer(stored))
        val after = FaithFamily.referrerWithoutToken(stored)
        assertEquals("utm_source=share&utm_medium=link&utm_content=family&r=AB12CD34", after)
        assertNull(FaithFamily.tokenInReferrer(after))
        assertNull(FaithFamily.tokenInReferrer("utm_source=share&ft=NOTATOKEN0"))
        val ia = src("data/InstallAttribution.kt")
        assertTrue(ia.contains("fun takeFamilyToken(ctx: Context)"))
        assertTrue(ia.contains("putString(K_REFERRER, FaithFamily.referrerWithoutToken(stored))"))
    }

    @Test fun links_carryFtOnlyWhereAllowed() {
        // Family, group, safety, pair, duel: yes.
        assertEquals("https://holysteps.org/family#t=$T&r=AB12CD34EF", FaithFamily.familyLink(T, "AB12CD34EF"))
        assertEquals("https://holysteps.org/family#t=$T", FaithFamily.familyLink(T, "bad ref!"))
        val group = "FAITH-ABCDEFGHJK-ZZZZZZZZZZZZZZZZ"
        assertEquals("group", InviteLinks.viaFor(group))
        assertTrue(InviteLinks.url(group, null, T).endsWith("&ft=$T"))
        assertEquals("FAITH-ABCDEFGHJK-ZZZZZZZZZZZZZZZZ", InviteLinks.parse(InviteLinks.url(group, null, T))?.code)
        val safety = "ABCD-EFGH-ZZZZZZZZZZZZZZZZ-2"
        assertEquals("safety", InviteLinks.viaFor(safety, "safety"))
        assertEquals("https://holysteps.org/join#c=ABCDEFGH&t=safety&k=ZZZZZZZZZZZZZZZZ&e=2&ft=$T", InviteLinks.url(safety, "safety", T))
        assertEquals("pair", InviteLinks.viaFor("PAIR-ABCDEFGHJK-ZZZZZZZZZZZZZZZZ"))
        assertEquals("https://holysteps.org/duel#d=K7M2QX9HTW4P&r=AB12CD&ft=$T", DuelChallenge.linkFor("K7M2QX9HTW4P", "AB12CD", T))
        assertEquals("K7M2QX9HTW4P", DuelChallenge.fromFragment("d=K7M2QX9HTW4P&r=AB12CD&ft=$T")?.code)
        for (via in listOf("family", "group", "safety", "pair", "duel")) assertTrue(FaithFamily.carriesFt(via))
        // Verse, walk (and the other content shares), a shared baby log and a plain code: no.
        for (kind in listOf("verse", "walk", "quote", "prayer", "testimony", "year")) assertFalse(FaithFamily.carriesFt(kind))
        assertNull(InviteLinks.viaFor("ABC123", "baby"))
        assertFalse(src("data/AppLinks.kt").substringAfter("fun shareUrl").substringBefore("fun refCode").contains("ft"))
        // The app reads the token back from each link.
        assertEquals(T, AppLinks.familyToken("https", "holysteps.org", "/family", "t=$T&r=AB12CD"))
        assertEquals(T, AppLinks.familyToken("https", "holysteps.org", "/join", "c=FAITH-ABCDEFGHJK&k=ZZZZZZZZZZZZZZZZ&ft=$T"))
        assertEquals(T, AppLinks.familyToken("holysteps", "duel", "", "d=K7M2QX9HTW4P&ft=$T"))
        assertNull(AppLinks.familyToken("https", "holysteps.org", "/join", "c=FAITH-ABCDEFGHJK&t=$T"))
        assertNull(AppLinks.familyToken("https", "example.com", "/family", "t=$T"))
        assertEquals("faith_family", AppLinks.route("https", "holysteps.org", "/family", null, "t=$T"))
    }

    @Test fun backup_includesFaithFamily_linkExcludesIt() {
        assertEquals("faith_family", FaithFamily.FILE)
        val backup = src("data/Backup.kt")
        val shared = backup.substringAfter("val SHARED_FILES = listOf(").substringBefore("\n    )")
        assertTrue(shared.contains("FaithFamily.FILE,"))
        assertTrue(src("data/ComputerLink.kt").contains("LinkPayload.forComputer(Backup.snapshot(app), PairKeys.FILE, FaithFamily.FILE)"))
        val snap = JSONObject().put("main", JSONObject().put("x", 1))
            .put("shared", JSONObject().put(FaithFamily.FILE, JSONObject().put("state", "{}")).put("hs_pairkeys", JSONObject()).put("sleep_sounds", JSONObject()))
        val out = LinkPayload.forComputer(snap, "hs_pairkeys", FaithFamily.FILE)
        assertFalse(out.getJSONObject("shared").has(FaithFamily.FILE))
        assertFalse(out.getJSONObject("shared").has("hs_pairkeys"))
        assertTrue(out.getJSONObject("shared").has("sleep_sounds"))
        assertTrue(snap.getJSONObject("shared").has(FaithFamily.FILE))   // the backup itself keeps it
    }

    @Test fun strings_haveSpanish() {
        val es = JSONObject(File(root(), "assets/i18n/es.json").readText())
        val required = listOf(
            "Did this person bring you to HolySteps?",
            "If you say yes, you'll appear on their faith family tree as someone they brought. They won't see your name, only that one more person joined, and how many people you bring later. HolySteps never learns who invited whom.",
            "Yes, they brought me", "No, I was already here",
            "You've already brought people to HolySteps, so your tree starts with you.", "This invite is for people new to HolySteps.",
            "You're already on the tree of the person who brought you.", "That code isn't valid.",
            "Remove who brought me", "You'll leave their tree. They'll see one less person.",
            "Your faith family lives on this phone. HolySteps keeps only sealed counts it can't read or connect to anyone, and never a list of who invited whom.",
            "Counts from further down the tree can take a few days to arrive.",
            "My faith family", "I brought {0} people to HolySteps, and they brought {1} more.", "I brought 1 person to HolySteps, and they brought {0} more.",
            "I brought {0} people to HolySteps.", "I brought 1 person to HolySteps.", "Walking in faith together", "Join my faith family on HolySteps: {0}",
            "My Faith Family", "My groups", "You", "Who brought you", "Your tree starts with you. Invite someone to grow it.",
            "You brought {0} people to HolySteps, and they brought {1} more.", "You brought 1 person to HolySteps, and they brought {0} more.",
            "You brought {0} people to HolySteps.", "You brought 1 person to HolySteps.", "{0} more through them", "+{0} more", "Joined in {0}",
            "Name this branch", "Only you see this name. It stays on this phone.", "Groups", "Circles", "Family relay", "Faith community",
            "Challenges", "{0} challenges played · {1} rivals", "Partners", "Step league · Tier {0}", "Walk Safety", "Youth group you lead",
            "Cycle circle", "{0} people", "1 person", "Invite someone", "Show my code", "Have an invite code?", "Enter the code", "Paste", "Connect",
            "Share my faith family", "Show as list", "Show as tree", "See your faith family",
            "Couldn't update counts right now. Showing what this phone already knows.", "Walk partner", "Youth group",
        )
        val missing = required.filter { !es.has(it) || es.getString(it).isBlank() }
        assertTrue("no Spanish for $missing", missing.isEmpty())
        assertEquals("Tu árbol empieza contigo. Invita a alguien para que crezca.", es.getString("Your tree starts with you. Invite someone to grow it."))
        assertEquals("Sí, esa persona me trajo", es.getString("Yes, they brought me"))
    }

    @Test fun noBannedWords() {
        val hotline = Regex("""(?<![\w.,])(988|911|741741|838255)(?![\w])|\b1-8\d\d-\d""")
        val sparkle = listOf("✨", "✦", "✧")
        val church = Regex("""\b(Catholic|Baptist|Methodist|Pentecostal|Lutheran|Presbyterian|Anglican|Adventist|Orthodox)\b""")
        for (f in newFiles) {
            val s = src(f)
            assertFalse("$f says trial", Regex("""\btrial\b""", RegexOption.IGNORE_CASE).containsMatchIn(s))
            assertFalse("$f has a hotline number", hotline.containsMatchIn(s))
            sparkle.forEach { assertFalse("$f has $it", s.contains(it)) }
            assertFalse("$f names a church", church.containsMatchIn(s))
        }
    }

    @Test fun noLoopingAnimation() {
        for (f in listOf("ui/screens/FaithFamilyScreen.kt", "ui/FaithFamilyCard.kt")) {
            val s = src(f)
            for (bad in listOf("rememberInfiniteTransition", "infiniteRepeatable", "repeatable(", "animate", "Animatable")) {
                assertFalse("$f uses $bad", s.contains(bad))
            }
        }
    }
}
