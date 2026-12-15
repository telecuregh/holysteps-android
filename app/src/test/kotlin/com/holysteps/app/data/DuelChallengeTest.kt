package com.holysteps.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** Shareable Scripture Duel challenges (DUEL-CHALLENGE-CONTRACT.md). Teens are refused in this version (owner decision). */
class DuelChallengeTest {
    private fun file(vararg candidates: String): File = candidates.map { File(it) }.first { it.exists() }
    private val poolFile get() = file("src/main/assets/duel_pool_v1.json", "app/src/main/assets/duel_pool_v1.json")
    private val vectorFile get() = file("src/test/resources/duel_vectors_v1.json", "app/src/test/resources/duel_vectors_v1.json")
    private fun main(path: String) = File(file("src/main", "app/src/main"), "kotlin/com/holysteps/app/$path").readText()
    private val pool: DcPool by lazy { DuelChallenge.parsePool(poolFile.readText(Charsets.UTF_8)) }
    private val vectors: JSONObject by lazy { JSONObject(vectorFile.readText(Charsets.UTF_8)) }
    private fun sha(s: String) = MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    private val someCodes = List(150) { DuelChallenge.newCode() }

    @Test fun splitmix64_matches_known_answers() {
        val r = DuelChallenge.SplitMix64(0L)
        assertEquals(0xE220A8397B1DCDAFuL.toLong(), r.next())
        assertEquals(0x6E789E6AA1B965F4uL.toLong(), r.next())
        assertEquals(0x06C45D188009454FuL.toLong(), r.next())
        // A list of size 0 or 1 makes no draw.
        val a = DuelChallenge.SplitMix64(7L); val b = DuelChallenge.SplitMix64(7L)
        a.shuffle(emptyList<Int>()); a.shuffle(listOf(1))
        assertEquals(b.next(), a.next())
    }

    @Test fun code_alphabet_and_length_are_enforced() {
        assertEquals(32, DuelChallenge.ALPHABET.length)
        assertTrue(DuelChallenge.isValidCode("K7M2QX9HTW4P"))
        for (c in someCodes) assertTrue(DuelChallenge.isValidCode(c))
        assertEquals(someCodes.size, someCodes.toSet().size)
        for (bad in listOf("K7M2QX9HTW4O", "K7M2QX9HTW40", "K7M2QX9HTW41", "K7M2QX9HTW4I", "K7M2QX9HTW4", "K7M2QX9HTW4PP", "", "k7m2qx9htw4p"))
            assertFalse("invalid: $bad", DuelChallenge.isValidCode(bad))
        assertEquals("K7M2-QX9H-TW4P", DuelChallenge.display("K7M2QX9HTW4P"))
        val t = DuelChallenge.newToken()
        assertEquals(43, t.length); assertTrue(t.matches(Regex("[A-Za-z0-9_-]{43}")))
    }

    @Test fun typed_code_with_dashes_and_spaces_normalizes() {
        assertEquals("K7M2QX9HTW4P", DuelChallenge.normalize(" k7m2-qx9h tw4p "))
        assertEquals("K7M2QX9HTW4P", DuelChallenge.normalize("K7M2_QX9H_TW4P"))
        assertTrue(DuelChallenge.isValidCode(DuelChallenge.normalize("k7m2-qx9h-tw4p")))
        // A letter is never "fixed": O stays an invalid O.
        assertFalse(DuelChallenge.isValidCode(DuelChallenge.normalize("K7M2-QX9H-TW4O")))
    }

    @Test fun cid_pid_and_seed_match_shared_vectors() {
        val list = vectors.getJSONArray("vectors")
        for (i in 0 until list.length()) {
            val e = list.getJSONObject(i); val code = e.getString("code")
            assertEquals(e.getString("cid"), DuelChallenge.cid(code))
            val modes = e.getJSONObject("modes")
            for (m in modes.keys()) assertEquals("$code $m", modes.getJSONObject(m).getString("seed"), DuelChallenge.seedHex(1, m, code))
        }
        assertEquals("0929087823e7c76ca608", DuelChallenge.cid("K7M2QX9HTW4P"))
        assertEquals("8dc39215f7d57874", DuelChallenge.seedHex(1, "blanks", "K7M2QX9HTW4P"))
        assertEquals(0x8dc39215f7d57874uL.toLong(), DuelChallenge.seed(1, "blanks", "K7M2QX9HTW4P"))
        val cid = DuelChallenge.cid("K7M2QX9HTW4P"); val tok = "A".repeat(43)
        assertEquals(sha("hs-duel-player-v1|$cid|$tok").take(24), DuelChallenge.pid(cid, tok))
        assertEquals(sha(tok), DuelChallenge.ah(tok)); assertEquals(64, DuelChallenge.ah(tok).length)
        assertEquals("dc/$cid/results/p1", DuelChallenge.resultPath(cid, "p1"))
    }

    @Test fun pool_file_hash_matches_contract() {
        val bytes = poolFile.readBytes()
        assertEquals(143_274, bytes.size)
        assertEquals(DuelChallenge.POOL_SHA256, DuelChallenge.sha256Hex(bytes))
        assertEquals(vectors.getString("poolSha256"), DuelChallenge.POOL_SHA256)
        assertEquals(178, pool.verses.size); assertEquals(147, pool.quiz.size); assertEquals(66, pool.books.size)
    }

    @Test fun rounds_match_shared_vectors_for_every_mode() {
        val list = vectors.getJSONArray("vectors")
        var checked = 0
        for (i in 0 until list.length()) {
            val e = list.getJSONObject(i); val code = e.getString("code")
            val modes = e.getJSONObject("modes")
            for (m in modes.keys()) {
                val want = modes.getJSONObject(m).getJSONArray("rounds")
                val got = DuelChallenge.rounds(pool, m, code)
                assertEquals("$code $m rounds", want.length(), got.size)
                for (k in 0 until want.length()) {
                    val w = want.getJSONObject(k); val g = got[k]; val at = "$code $m #$k"
                    assertEquals(at, w.getInt("i"), g.i); assertEquals(at, w.getString("kind"), g.kind)
                    if (w.has("verseId")) assertEquals(at, w.getString("verseId"), g.verseId)
                    if (w.has("blank")) assertEquals(at, List(w.getJSONArray("blank").length()) { w.getJSONArray("blank").getInt(it) }, g.blank)
                    if (w.has("quizIndex")) assertEquals(at, w.getInt("quizIndex"), g.quizIndex)
                    if (w.has("prompt")) assertEquals(at, w.getString("prompt"), g.prompt)
                    if (w.has("options")) assertEquals(at, List(w.getJSONArray("options").length()) { w.getJSONArray("options").getString(it) }, g.options)
                    if (w.has("answer")) assertEquals(at, w.getString("answer"), g.answer)
                    checked++
                }
            }
        }
        assertEquals(4 * (3 + 5 * 5), checked)
    }

    @Test fun blanks_pick_three_distinct_verses_and_three_distinct_words_each() {
        for (code in someCodes) {
            val r = DuelChallenge.rounds(pool, "blanks", code)
            assertEquals(3, r.size)
            assertEquals(3, r.map { it.verseId }.toSet().size)
            for (round in r) {
                val v = pool.verse(round.verseId)!!
                assertEquals(3, round.blank.size); assertEquals(3, round.blank.toSet().size)
                assertEquals(round.blank.sorted(), round.blank)
                assertTrue(round.blank.all { it in v.elig })
                assertEquals(3, DuelChallenge.blankedText(v.en, round.blank).split(" ").count { it == "_____" })
            }
        }
        // A word is right when lowercased and trimmed of punctuation it equals the original.
        assertTrue(DuelChallenge.wordRight(" Beloved, ", "beloved"))
        assertTrue(DuelChallenge.wordRight("LORD", "Lord;"))
        assertFalse(DuelChallenge.wordRight("", "")); assertFalse(DuelChallenge.wordRight("lord", "word"))
    }

    @Test fun where_and_finish_options_are_four_distinct_with_one_answer() {
        for (code in someCodes) for (mode in listOf("where", "finish")) {
            val r = DuelChallenge.rounds(pool, mode, code)
            assertEquals(5, r.size)
            for (round in r) {
                assertEquals(4, round.options.size); assertEquals(4, round.options.toSet().size)
                assertEquals(1, round.options.count { it == round.answer })
                assertEquals(round.verseId, round.answer)
                assertTrue(round.options.all { pool.verse(it) != null })
                if (mode == "finish") assertTrue(pool.verse(round.answer)!!.ok)
            }
            assertEquals("no verse twice", 5, r.map { it.verseId }.toSet().size)
        }
        for (code in someCodes) for (round in DuelChallenge.rounds(pool, "quiz", code) + DuelChallenge.rounds(pool, "books", code)) {
            assertEquals(4, round.options.toSet().size); assertEquals(1, round.options.count { it == round.answer })
        }
    }

    @Test fun mix_uses_each_kind_once_plus_one() {
        for (code in someCodes) {
            val kinds = DuelChallenge.rounds(pool, "mix", code).map { it.kind }
            assertEquals(5, kinds.size)
            assertEquals(setOf("where", "finish", "quiz", "books"), kinds.take(4).toSet())
            assertTrue(kinds[4] in setOf("where", "finish", "quiz", "books"))
        }
        assertEquals(listOf(3, 5, 5, 5, 5, 5), DuelChallenge.MODES.map { DuelChallenge.roundCount(it) })
    }

    @Test fun scoring_choice_round_matches_duel_content_points() {
        for (ms in listOf(0L, 1L, 2999L, 3000L, 6500L, 12_000L, 14_999L, 15_000L, 99_999L)) for (last in listOf(false, true)) {
            assertEquals("ms $ms", DuelContent.points(true, ms, last), DuelChallenge.choicePoints(true, ms, last))
            assertEquals(0, DuelChallenge.choicePoints(false, ms, last))
        }
        assertEquals(60, 4 * 10 + 20)
        assertEquals(60, DuelChallenge.maxScore("mix")); assertEquals(36, DuelChallenge.maxScore("blanks"))
    }

    @Test fun scoring_blanks_round_caps_at_12() {
        assertEquals(12, DuelChallenge.blanksPoints(3, 0)); assertEquals(12, DuelChallenge.blanksPoints(3, 9_999))
        assertEquals(11, DuelChallenge.blanksPoints(3, 10_000)); assertEquals(10, DuelChallenge.blanksPoints(3, 20_000))
        assertEquals(9, DuelChallenge.blanksPoints(3, 30_000)); assertEquals(9, DuelChallenge.blanksPoints(3, 60_000))
        assertEquals(6, DuelChallenge.blanksPoints(2, 0)); assertEquals(3, DuelChallenge.blanksPoints(1, 0)); assertEquals(0, DuelChallenge.blanksPoints(0, 0))
        assertEquals(36, DuelChallenge.total("blanks", List(3) { DcAnswer(3, 1_000, 12) }).s)
    }

    @Test fun plausible_result_bounds_match_rules() {
        // Perfect and empty plays are inside the bounds the rules enforce.
        assertTrue(DuelChallenge.plausible("mix", 60, 5, 5_000)); assertTrue(DuelChallenge.plausible("mix", 0, 0, 75_000))
        assertFalse(DuelChallenge.plausible("mix", 61, 5, 20_000)); assertFalse(DuelChallenge.plausible("mix", 9999, 5, 20_000))
        assertFalse(DuelChallenge.plausible("mix", 10, 6, 20_000)); assertFalse(DuelChallenge.plausible("mix", 20, 5, 20_000))
        assertFalse(DuelChallenge.plausible("mix", 14, 3, 20_000)); assertTrue(DuelChallenge.plausible("mix", 20, 2, 20_000))
        assertFalse(DuelChallenge.plausible("mix", 30, 5, 4_999)); assertFalse(DuelChallenge.plausible("mix", 30, 5, 75_001))
        assertTrue(DuelChallenge.plausible("blanks", 36, 9, 8_000)); assertFalse(DuelChallenge.plausible("blanks", 37, 9, 20_000))
        assertFalse(DuelChallenge.plausible("blanks", 10, 9, 20_000)); assertFalse(DuelChallenge.plausible("blanks", 30, 6, 20_000))
        assertFalse(DuelChallenge.plausible("blanks", 18, 9, 7_999)); assertFalse(DuelChallenge.plausible("blanks", 18, 9, 180_001))
        assertFalse(DuelChallenge.plausible("blanks", 18, 10, 20_000))
        // Every score a real play can reach is inside the bounds (all right/wrong mixes, every speed).
        for (right in 0..5) for (ms in listOf(1L, 4_000L, 9_000L, 15_000L)) {
            val answers = List(5) { i -> if (i < right) DcAnswer(1, ms, DuelChallenge.choicePoints(true, ms, i == 4)) else DcAnswer(0, 15_000, 0) }
            val t = DuelChallenge.total("quiz", answers)
            assertTrue("right $right ms $ms", DuelChallenge.plausible("quiz", t.s, t.c, DuelChallenge.postedMs("quiz", t.ms)))
        }
        for (words in 0..3) for (ms in listOf(100L, 25_000L, 60_000L)) {
            val answers = List(3) { DcAnswer(words, ms, DuelChallenge.blanksPoints(words, ms)) }
            val t = DuelChallenge.total("blanks", answers)
            assertTrue("words $words ms $ms", DuelChallenge.plausible("blanks", t.s, t.c, DuelChallenge.postedMs("blanks", t.ms)))
        }
    }

    @Test fun link_parser_reads_fragment_only_and_rejects_bad_codes() {
        assertEquals(DcLink("K7M2QX9HTW4P", ""), DuelChallenge.parseLink("https://holysteps.org/duel#d=K7M2QX9HTW4P"))
        assertEquals(DcLink("K7M2QX9HTW4P", "3F9A0C12BD"), DuelChallenge.parseLink("https://holysteps.org/duel#d=K7M2QX9HTW4P&r=3F9A0C12BD"))
        assertEquals(DcLink("K7M2QX9HTW4P", "3F9A0C12BD"), DuelChallenge.parseLink("https://holysteps.org/duel#r=3F9A0C12BD&d=K7M2QX9HTW4P"))
        assertNull("the query is never read", DuelChallenge.parseLink("https://holysteps.org/duel?d=K7M2QX9HTW4P"))
        assertNull(DuelChallenge.parseLink("https://holysteps.org/duel?d=K7M2QX9HTW4P#x=1"))
        assertNull(DuelChallenge.parseLink("https://holysteps.org/duel#d=K7M2QX9HTW4O"))
        assertNull(DuelChallenge.parseLink("https://holysteps.org/duel#d=SHORT"))
        assertNull(DuelChallenge.parseLink("https://holysteps.org/duel#d=K7M2QX9HTW4PX"))
        assertNull(DuelChallenge.parseLink("https://evil.example/duel#d=K7M2QX9HTW4P"))
        assertNull(DuelChallenge.parseLink("https://holysteps.org/join#d=K7M2QX9HTW4P"))
        assertNull(DuelChallenge.parseLink("")); assertNull(DuelChallenge.parseLink(null)); assertNull(DuelChallenge.parseLink("hello there"))
        assertNull(DuelChallenge.fromFragment("r=3F9A0C12BD")); assertNull(DuelChallenge.fromFragment(null))
        assertEquals("a bad ref is dropped, the code kept", DcLink("K7M2QX9HTW4P", ""), DuelChallenge.fromFragment("d=K7M2QX9HTW4P&r=ab"))
    }

    @Test fun link_parser_accepts_full_link_scheme_link_and_bare_code() {
        val want = DcLink("K7M2QX9HTW4P", "")
        assertEquals(want, DuelChallenge.parseLink("holysteps://duel#d=K7M2QX9HTW4P"))
        assertEquals(want, DuelChallenge.parseLink("  https://holysteps.org/duel/#d=k7m2qx9htw4p  "))
        assertEquals(want, DuelChallenge.parseLink("K7M2QX9HTW4P"))
        assertEquals(want, DuelChallenge.parseLink("K7M2-QX9H-TW4P"))
        assertEquals(want, DuelChallenge.parseLink("k7m2 qx9h tw4p"))
        // The whole shared sentence pasted: the link inside it is found.
        assertEquals(DcLink("K7M2QX9HTW4P", "3F9A0C12BD"), DuelChallenge.parseLink(DuelChallenge.shareText("K7M2QX9HTW4P", "3F9A0C12BD", false)))
        assertEquals(DcLink("K7M2QX9HTW4P", "3F9A0C12BD"), DuelChallenge.parseLink(DuelChallenge.shareText("K7M2QX9HTW4P", "3F9A0C12BD", true)))
    }

    @Test fun app_links_route_maps_duel_https_and_scheme_to_duel_challenge() {
        val want = "duel_challenge?code=K7M2QX9HTW4P"
        assertEquals(want, AppLinks.route("https", "holysteps.org", "/duel", null, "d=K7M2QX9HTW4P"))
        assertEquals(want, AppLinks.route("https", "holysteps.org", "/duel/", null, "d=K7M2QX9HTW4P&r=3F9A0C12BD"))
        assertEquals(want, AppLinks.route("holysteps", "duel", "", null, "d=K7M2QX9HTW4P"))
        assertEquals(want, AppLinks.route("HOLYSTEPS", "duel", null, null, "d=K7M2QX9HTW4P"))
        assertNull(AppLinks.route("https", "holysteps.org", "/duel", "d=K7M2QX9HTW4P", null))
        assertNull(AppLinks.route("https", "holysteps.org", "/duel", null, "d=BADCODE"))
        assertNull(AppLinks.route("https", "evil.example", "/duel", null, "d=K7M2QX9HTW4P"))
        assertNull(AppLinks.route("http", "holysteps.org", "/other", null, "d=K7M2QX9HTW4P"))
        // The manifest has both filters.
        val manifest = file("src/main/AndroidManifest.xml", "app/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android:host="holysteps.org" android:path="/duel""""))
        assertTrue(manifest.contains("""android:scheme="holysteps" android:host="duel""""))
    }

    @Test fun route_whitelist_accepts_duel_challenge() {
        val src = main("MainActivity.kt")
        val raw = Regex("Regex\\(\"\"\"(\\^\\(bring_data.*?\\$)\"\"\"\\)").find(src)!!.groupValues[1]
        val re = Regex(raw)
        assertTrue(re.matches("duel_challenge")); assertTrue(re.matches("duel_challenge?code=K7M2QX9HTW4P"))
        assertTrue(re.matches("duels"))
        assertFalse(re.matches("duel_challenge?code=K7M2QX9HTW4O")); assertFalse(re.matches("duel_challenge?code=SHORT"))
        assertFalse(re.matches("duel_challenge?code=K7M2QX9HTW4P&x=1"))
        // The screen is a route of the NavHost, and the entry of a deep link goes through the Teen Mode check there.
        assertTrue(main("navigation/Navigation.kt").contains("composable(\"duel_challenge?code={code}\""))
    }

    @Test fun play_referrer_dc_is_read_once_and_never_sent_to_server() {
        val ref = "utm_source=share&utm_medium=link&utm_content=duel&dc=K7M2QX9HTW4P&r=3F9A0C12BD"
        assertEquals("K7M2QX9HTW4P", DuelChallenge.codeInReferrer(ref))
        assertEquals("K7M2QX9HTW4P", DuelChallenge.codeInReferrer("dc=k7m2-qx9h-tw4p"))
        val rest = DuelChallenge.referrerWithoutCode(ref)
        assertEquals("utm_source=share&utm_medium=link&utm_content=duel&r=3F9A0C12BD", rest)
        assertNull("used once", DuelChallenge.codeInReferrer(rest))
        assertNull(DuelChallenge.codeInReferrer("utm_source=share&dc=BADCODE")); assertNull(DuelChallenge.codeInReferrer(null))
        // The count that goes to the server holds the campaign tags only, never the code.
        val body = InstallAttribution.countBody(mapOf("utm_source" to "share", "utm_medium" to "link", "utm_campaign" to "", "utm_content" to "duel", "dc" to "K7M2QX9HTW4P"), "", install = true).toString()
        assertFalse(body.contains("K7M2QX9HTW4P")); assertFalse(body.contains("\"dc\""))
        val src = main("data/InstallAttribution.kt")
        val send = src.substringAfter("private suspend fun sendIfDue").substringBefore("private fun channel()")
        assertFalse("dc is not sent", send.contains("\"dc\"") || send.contains("takeDuelCode"))
        assertTrue(src.contains("fun takeDuelCode"))
        // The page puts the code in the referrer only for Play; the first launch reads it after onboarding (Navigation).
        assertTrue(main("navigation/Navigation.kt").contains("takeDuelCode"))
    }

    @Test fun challenge_result_never_changes_rating() {
        val repo = main("firebase/FirebaseRepository.kt").substringAfter("// ── Duel challenges").substringBefore("// ── Family Faith Relay")
        val screen = main("ui/screens/DuelChallengeScreen.kt")
        val store = main("data/DuelChallenge.kt") + main("data/DuelChallengeStore.kt")
        for (bad in listOf("publicProfiles", "settled", "lastDuelId", "duelQueue", "\"duels\"", "myRating", "lastRatingDelta", "ratingDelta", "enterDuelQueue", "createDuel("))
            for ((name, text) in listOf("repository" to repo, "screen" to screen, "core" to store)) assertFalse("$name touches $bad", text.contains(bad))
        // The challenge screen has no rating line, and says so.
        assertTrue(screen.contains("Challenges don't change your rating."))
        assertFalse(screen.contains("Rating "))
        // Live matchmaking is left alone: the duel path in the view model is not part of this change.
        assertFalse(main("data/AppViewModel.kt").contains("DuelChallenge"))
    }

    @Test fun share_text_carries_the_link_in_en_and_es() {
        val link = "https://holysteps.org/duel#d=K7M2QX9HTW4P&r=3F9A0C12BD"
        assertEquals(link, DuelChallenge.linkFor("K7M2QX9HTW4P", "3F9A0C12BD"))
        assertEquals("https://holysteps.org/duel#d=K7M2QX9HTW4P", DuelChallenge.linkFor("K7M2QX9HTW4P", ""))
        assertEquals("I challenge you to a Scripture Duel on HolySteps. Same questions for everyone, play whenever you like (open for 7 days): $link",
            DuelChallenge.shareText("K7M2QX9HTW4P", "3F9A0C12BD", false))
        assertEquals("Te reto a un Duelo de las Escrituras en HolySteps. Las mismas preguntas para todos, juega cuando quieras (abierto 7 días): $link",
            DuelChallenge.shareText("K7M2QX9HTW4P", "3F9A0C12BD", true))
        // No code in a query.
        assertFalse(DuelChallenge.shareText("K7M2QX9HTW4P", "", true).contains("?d="))
    }

    @Test fun teen_cannot_create_or_share() {
        // Owner decision: teens (13-17) get no challenges in this version: no create, no play, no share, no list.
        assertFalse(DuelChallenge.mayCreate(isTeen = true, flagOn = true)); assertFalse(DuelChallenge.mayPlay(true, true))
        assertFalse(DuelChallenge.mayShare(true)); assertFalse(DuelChallenge.maySee(true, true))
        assertTrue(DuelChallenge.mayCreate(false, true)); assertTrue(DuelChallenge.mayPlay(false, true)); assertTrue(DuelChallenge.mayShare(false))
        assertFalse("the owner switch hides the buttons", DuelChallenge.mayCreate(false, false))
        // A teen who opens a link or a notification lands on the Teen Mode page, like every hidden screen.
        assertTrue(TeenProfile.blocks("duel_challenge?code=K7M2QX9HTW4P")); assertTrue(TeenProfile.blocks("duel_challenge"))
        assertEquals("teen_mode", TeenProfile.replacement("duel_challenge?code=K7M2QX9HTW4P"))
        assertFalse(TeenProfile.blocks("teen_mode"))
        // No nickname list, no quiet-hours branch and no teen result flag exist in this version.
        val core = main("data/DuelChallenge.kt") + main("ui/screens/DuelChallengeScreen.kt")
        assertFalse(core.contains("Barnabas")); assertFalse(core.contains("quietHour"))
        assertTrue(main("ui/screens/DuelChallengeScreen.kt").contains("TeenMode"))
    }

    @Test fun sealed_names_open_only_with_the_code_and_the_right_path() {
        val code = "K7M2QX9HTW4P"; val cid = DuelChallenge.cid(code); val pid = DuelChallenge.pid(cid, DuelChallenge.newToken())
        val key = PairCrypto.key(code, DuelChallenge.keyDoc(cid))
        val box = PairCrypto.seal(key, JSONObject().put("n", "Maya"), DuelChallenge.resultPath(cid, pid))
        assertFalse(String(java.util.Base64.getDecoder().decode(box), Charsets.ISO_8859_1).contains("Maya"))
        assertEquals("Maya", PairCrypto.open(key, box, DuelChallenge.resultPath(cid, pid))?.getString("n"))
        assertNull(PairCrypto.open(PairCrypto.key("ABCDEFGHJKLM", DuelChallenge.keyDoc(cid)), box, DuelChallenge.resultPath(cid, pid)))
        assertNull(PairCrypto.open(key, box, DuelChallenge.resultPath(cid, "x".repeat(24))))
        assertTrue("fits the rules' limit", box.length <= 300)
    }

    @Test fun my_challenges_store_keeps_30_and_drops_expired() {
        val now = 1_800_000_000_000L; val day = 86_400_000L
        fun entry(i: Int, exp: Long, added: Long = now - i * 1000L) = DcEntry(cid = "c$i", code = DuelChallenge.newCode(), mode = "mix", max = 20, exp = exp, addedAt = added)
        val many = (1..40).map { entry(it, now + 5 * day) }
        val kept = DuelChallengeStore.normalize(many, now)
        assertEquals(30, kept.size); assertEquals("c1", kept.first().cid)
        assertEquals("newest first", kept.sortedByDescending { it.addedAt }, kept)
        // Removed 3 days after exp; kept until then.
        assertEquals(1, DuelChallengeStore.normalize(listOf(entry(1, now - 2 * day)), now).size)
        assertEquals(0, DuelChallengeStore.normalize(listOf(entry(1, now - 4 * day)), now).size)
        // A challenge opened offline (no exp yet) is kept 7 days.
        assertEquals(1, DuelChallengeStore.normalize(listOf(entry(1, 0L, now - 6 * day)), now).size)
        assertEquals(0, DuelChallengeStore.normalize(listOf(entry(1, 0L, now - 8 * day)), now).size)
        // Upsert replaces by id, forget removes.
        val a = entry(1, now + day); val b = a.copy(status = DuelChallengeStore.PLAYED, myS = 46)
        assertEquals(listOf(b), DuelChallengeStore.upsert(listOf(a), b, now))
        assertTrue(DuelChallengeStore.forget(listOf(a), "c1").isEmpty())
        // Round trip through JSON, tokens and answers included.
        val full = b.copy(host = true, creatorToken = "t".repeat(43), playerToken = "p".repeat(43), myPid = "a".repeat(24), name = "Maya",
            roundsDone = 2, answers = listOf(DcAnswer(1, 4_200, 9), DcAnswer(0, 15_000, 0)), myMs = 41_300, myC = 3)
        assertEquals(listOf(full), DuelChallengeStore.parse(DuelChallengeStore.serialize(listOf(full))))
        assertTrue(DuelChallengeStore.parse("not json").isEmpty())
        // The 6.1 caps: 5 made in 24 hours, 10 open at once.
        assertNull(DuelChallengeStore.createBlockedBy(emptyList(), List(4) { now - 1000 }, now))
        assertEquals(1, DuelChallengeStore.createBlockedBy(listOf(a.copy(host = true)), List(5) { now - 1000 }, now))
        assertNull("a day later the cap is lifted", DuelChallengeStore.createBlockedBy(emptyList(), List(5) { now - day - 1 }, now))
        assertEquals(10, DuelChallengeStore.createBlockedBy(List(10) { entry(it, now + day).copy(host = true) }, emptyList(), now))
    }

    @Test fun no_challenge_field_holds_a_uid() {
        val code = "K7M2QX9HTW4P"; val cid = DuelChallenge.cid(code)
        val c = DuelChallenge.challengeFields("mix", 20, DuelChallenge.ah("t".repeat(43)), "BOX", 1L, 2L)
        assertEquals(DuelChallenge.CHALLENGE_KEYS, c.keys)
        val r = DuelChallenge.resultFields(false, 46, 41_300, 4, "BOX", 1L, 2L)
        assertEquals(DuelChallenge.RESULT_KEYS, r.keys)
        val identity = Regex("(?i)uid|email|mail|ip|device|avatar|platform|version|country|location|phone|account|user|code|question")
        for (k in c.keys + r.keys) assertFalse("field $k", identity.containsMatchIn(k))
        assertEquals(0, c["players"]); assertEquals(false, r["hid"]); assertEquals(false, r["t"])
        assertFalse(c.values.any { it.toString().contains(code) }); assertFalse(c.values.any { it.toString().contains(cid) })
        // The phone's own list holds tokens and results, never an account id.
        val e = DcEntry(cid = cid, code = code, mode = "mix", creatorToken = "t".repeat(43), playerToken = "p".repeat(43), myPid = "a".repeat(24))
        val keys = DuelChallengeStore.toJson(e).keys().asSequence().toSet()
        assertFalse(keys.any { Regex("(?i)uid|email|ip$|account|device").containsMatchIn(it) })
        // The repository writes exactly these builders (no extra field is added next to them).
        // Local-only: a challenge is a board sealed with a key from its code; its items carry no account or device id.
        val repo = main("firebase/FirebaseRepository.kt").substringAfter("// ── Duel challenges").substringBefore("// ── Active Partner Coaching")
        assertFalse(repo.contains("Uid") || repo.contains("email") || repo.contains("deviceId"))
        assertTrue(repo.contains("\"HOLYSTEPS-DC|${'$'}code\""))
        assertNotEquals(DuelChallenge.pid(cid, "a".repeat(43)), DuelChallenge.pid(cid, "b".repeat(43)))
        assertNotNull(DuelChallenge.gate(1, 0, 20, 10, 5))
    }

    @Test fun result_batch_bumps_players_and_names_the_result_amendment_1() {
        // DUEL-CHALLENGE-CONTRACT Amendment 1: the counter moves only with a real result, named by `last` = its pid.
        // Local-only: a result is one board item named by its pid; the player count is the number of result items,
        // and a full challenge refuses another result.
        val repo = main("firebase/FirebaseRepository.kt")
        val post = repo.substringAfter("suspend fun postDuelResult").substringBefore("suspend fun hideDuelResult")
        assertTrue(post.contains("put(\"id\", \"res:${'$'}pid\")"))
        assertTrue(post.contains("cur.players >= cur.max"))
        assertTrue(repo.contains("val players = items.values.count { it.optString(\"t\") == \"res\" }"))
    }

    @Test fun gate_orders_the_terminal_states() {
        val now = 1_000_000L
        assertEquals(DuelChallenge.Gate.OPEN, DuelChallenge.gate(1, 3, 20, now + 1, now))
        assertEquals(DuelChallenge.Gate.EXPIRED, DuelChallenge.gate(1, 3, 20, now - 1, now))
        assertEquals(DuelChallenge.Gate.FULL, DuelChallenge.gate(1, 20, 20, now + 1, now))
        assertEquals(DuelChallenge.Gate.NEEDS_UPDATE, DuelChallenge.gate(2, 3, 20, now + 1, now))
        assertEquals(3, DuelChallenge.daysLeft(now + 2 * 86_400_000L + 5, now)); assertEquals(0, DuelChallenge.daysLeft(now - 1, now))
        // The 7-day life sits inside the rules' window (6 to 7 days).
        val exp = DuelChallenge.expFor(now)
        assertTrue(exp - now in 6 * 86_400_000L..7 * 86_400_000L)
    }

    @Test fun ranks_share_a_position_only_when_score_and_time_are_equal() {
        fun row(p: String, s: Int, ms: Long, at: Long = 0) = DuelChallenge.Row(p, s, ms, 0, false, p, at)
        val sorted = DuelChallenge.sortRows(listOf(row("a", 40, 30_000), row("b", 46, 41_000), row("c", 40, 30_000, 5), row("d", 40, 29_000)))
        assertEquals(listOf("b", "d", "a", "c"), sorted.map { it.pid })
        assertEquals(listOf(1, 2, 3, 3), DuelChallenge.ranks(sorted))
    }
}
