package com.holysteps.app.qa2

import com.holysteps.app.data.BibleQuiz
import com.holysteps.app.data.DcPool
import com.holysteps.app.data.DuelChallenge
import com.holysteps.app.data.DuelContent
import com.holysteps.app.data.DuelMode
import com.holysteps.app.data.MEMORY_VERSES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA round 2: live Scripture Duels. Android never bundled duel_verses.json or quiz_es.json, so every "Where is it
 * found?" and "Finish the verse" round became a quiz question, a verse round made by an iPhone showed an empty card with
 * raw ids as answers, and Spanish players saw the quiz in English. The verses and the Spanish now come from the bundled
 * duel_pool_v1.json (the same 178 verses and 147 questions as iPhone's files).
 */
class LiveDuelVersesTest {
    private fun file(vararg candidates: String): File = candidates.map { File(it) }.first { it.exists() }
    private val main get() = file("src/main", "app/src/main")
    private val pool: DcPool by lazy { DuelChallenge.parsePool(File(main, "assets/${DuelChallenge.POOL_ASSET}").readText(Charsets.UTF_8)) }
    private val verses by lazy { DuelContent.versesFrom(pool) }
    private fun src(path: String) = File(main, "kotlin/com/holysteps/app/$path").readText()

    @Test fun every_asset_the_duels_read_is_bundled() {
        val code = src("data/DuelModes.kt")
        Regex("""assets\.open\("([^"]+)"\)""").findAll(code).forEach { m ->
            assertTrue("missing asset ${m.groupValues[1]}", File(main, "assets/${m.groupValues[1]}").exists())
        }
        assertFalse("duel_verses.json was never bundled on Android", code.contains("\"duel_verses.json\""))
        assertFalse("quiz_es.json was never bundled on Android", code.contains("\"quiz_es.json\""))
        assertTrue(File(main, "assets/${DuelChallenge.POOL_ASSET}").exists())
    }

    @Test fun the_verse_list_has_all_178_verses_with_both_languages() {
        assertEquals(178, verses.size)
        assertEquals(verses.size, verses.map { it.id }.toSet().size)
        verses.forEach { v ->
            assertTrue(v.id, v.en.isNotBlank() && v.ref.isNotBlank())
            assertTrue(v.id, v.es.isNotBlank() && v.esRef.isNotBlank())
        }
    }

    @Test fun every_quiz_question_has_its_spanish_in_the_same_answer_order() {
        val es = DuelContent.quizSpanishFrom(pool)
        BibleQuiz.ALL.forEach { q ->
            val s = es[q.question]
            assertNotNull("no Spanish for: ${q.question}", s)
            assertEquals(5, s!!.size)
            // quizText maps an option by its index in [answer] + wrong, so the pool must list them the same way.
            val p = pool.quiz.first { it.q == q.question }
            assertEquals(q.question, q.answer, p.a)
            assertEquals(q.question, q.wrong, p.w)
        }
    }

    @Test fun where_rounds_are_real_verse_rounds_when_both_phones_have_the_list() {
        repeat(30) {
            val rounds = DuelContent.roundsFrom(verses, DuelMode.WHERE, bigPool = true)
            assertEquals(5, rounds.size)
            val ids = verses.map { it.id }.toSet()
            rounds.forEach { r ->
                assertEquals("where", r.kind)
                assertTrue(r.verseId in ids)
                assertEquals(4, r.options.toSet().size)
                assertTrue(r.options.all { it in ids })
                assertEquals(r.verseId, r.blankedWords.single())
                assertTrue(r.verseId in r.options)
            }
            assertEquals("no verse twice in one duel", 5, rounds.map { it.verseId }.toSet().size)
        }
    }

    @Test fun finish_rounds_have_a_second_half_to_pick() {
        repeat(30) {
            DuelContent.roundsFrom(verses, DuelMode.FINISH, bigPool = true).forEach { r ->
                assertEquals("finish", r.kind)
                val v = verses.first { it.id == r.verseId }
                assertTrue(v.id, DuelContent.split(v.en).second.isNotBlank())
                assertEquals(4, r.options.toSet().size)
                assertTrue(r.verseId in r.options)
            }
        }
    }

    @Test fun mix_uses_verse_rounds_too() {
        val kinds = (1..40).flatMap { DuelContent.roundsFrom(verses, DuelMode.MIX, bigPool = true).map { it.kind } }.toSet()
        assertTrue(kinds.containsAll(listOf("where", "finish", "quiz", "books")))
    }

    @Test fun an_opponent_without_the_list_gets_quiz_rounds_it_can_show() {
        // Older Android apps wrote v = 2 without having the verses: a verse round would be an empty card for them.
        repeat(20) {
            assertTrue(DuelContent.roundsFrom(verses, DuelMode.WHERE, bigPool = false).all { it.kind == "quiz" })
            assertTrue(DuelContent.roundsFrom(verses, DuelMode.FINISH, bigPool = false).all { it.kind == "quiz" })
            assertTrue(DuelContent.roundsFrom(verses, DuelMode.MIX, bigPool = false).none { it.kind == "where" || it.kind == "finish" })
            val memory = MEMORY_VERSES.filter { !it.premium }.map { it.id }.toSet()
            assertTrue(DuelContent.roundsFrom(verses, DuelMode.BLANKS, bigPool = false).all { it.verseId in memory })
        }
    }

    @Test fun fill_the_gap_uses_the_big_list_and_its_words_are_in_the_verse() {
        repeat(20) {
            DuelContent.roundsFrom(verses, DuelMode.BLANKS, bigPool = true).forEach { r ->
                val v = verses.firstOrNull { it.id == r.verseId }
                assertNotNull(r.verseId, v)
                val words = v!!.en.split(" ").map { it.trim(*",.;:'\"?!’‘".toCharArray()) }
                assertEquals(3, r.blankedWords.size)
                r.blankedWords.forEach { assertTrue(it, it in words) }
            }
        }
    }

    @Test fun android_announces_a_version_that_says_it_has_the_list() {
        assertTrue(DuelContent.VERSION >= 3)
        val vm = src("data/AppViewModel.kt")
        assertTrue(vm.contains("bigPool = opp.v >= DuelContent.VERSION"))
        assertTrue(vm.contains("v = DuelContent.VERSION"))
    }
}
