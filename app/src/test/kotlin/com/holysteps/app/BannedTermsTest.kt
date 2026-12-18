package com.holysteps.app

import com.holysteps.app.data.LegalText
import com.holysteps.app.data.Plan
import com.holysteps.app.data.PlanTier
import com.holysteps.app.logic.KotlinStrings
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Words the app must not show (owner rules and the trademark renames of Dec 8, 2026): another company's marks used as
 * our names (Calm as a plan or library name, Sleep Stories, Fitness & Freshness, Best Efforts), Friend streak, Faith Companion, Celebrate
 * Recovery, the free week called a "trial", husband or wife outside Bible and sermon content, and phone numbers. It
 * reads every string literal in the Kotlin sources and the Spanish table, so a banned word fails the build wherever it
 * comes back. (Hotline numbers have their own check, [NoHotlineNumbersTest].)
 */
class BannedTermsTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")

    private fun sources(): List<File> = File(main(), "kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    /** Narrated Bible stories, sermons and Scripture: quoted as written (their recordings must match the text). */
    private val scriptureContent = setOf(
        "Sermons.kt", "BibleSermons.kt", "FacingSermons.kt", "BibleQuiz.kt", "SeasonWalks.kt", "DevotionalScreen.kt",
        "MindAudio.kt", "HopeStories.kt", "DeclarationsData.kt",
    ) + (1..12).map { "SleepStoriesExtra$it.kt" } + setOf("SleepStories.kt", "SleepStoriesExtra.kt", "SleepStoriesMore.kt")

    private data class Rule(val name: String, val regex: Regex, val skipFiles: Set<String> = emptySet(), val skipLine: (String) -> Boolean = { false })

    private val rules = listOf(
        // "Calm Check" (the heart-rate reading) is kept, as on iPhone: it is not on the rename list.
        Rule("Calm as a name (use Stillness)", Regex("""\bCalm (plan|Sessions?|library)\b|called Calm|Faith & Calm""")),
        Rule("Sleep Stories (use bedtime stories)", Regex("""(?i)\bsleep stories\b""")),
        Rule("Fitness & Freshness (use Build & Recover)", Regex("""Fitness (&|and) Freshness""")),
        Rule("Best efforts (use Personal bests)", Regex("""\bBest [Ee]fforts?\b""")),
        Rule("Friend streak (use Two by Two)", Regex("""(?i)\bfriend streaks?\b""")),
        Rule("Faith Companion (use Faith Chat)", Regex("""Faith Companion""")),
        Rule("Women's/Men's Health as a plan name", Regex("""\b(Women|Men)'s Health (plan|Monthly|Yearly)\b|"(Women|Men)'s Health"""")),
        // A ministry's name; sermons keep their recorded words until they are re-recorded (see the fixes report).
        Rule("Celebrate Recovery (use 'Find a Christ-centered recovery group near you')", Regex("""Celebrate Recovery"""), skipFiles = setOf("Sermons.kt")),
        // The free week is the "free week" everywhere (owner, Dec 10): never a trial, and no longer a "welcome week".
        Rule("welcome week (call it the free week)", Regex("""(?i)\bwelcome week""")),
        Rule("trial (the free week is the free week, never a trial)", Regex("""(?i)\bfree[ -]trials?\b|\btrials? (period|offer|ends|ended|started|starts|week|days)\b|\bstart (a|the|your) trial\b""")),
        Rule("husband/wife outside Bible content (use partner)", Regex("""(?i)\b(husband|husbands|wife|wives)\b"""), skipFiles = scriptureContent,
            // Search keywords are never shown, and a saint's biography is history, not advice to the reader.
            skipLine = { it.contains("keywords") || it.contains("Saint(\"") || it.contains("\"marriage\", \"💍\"") }),
        Rule("a phone number", Regex("""\(?\b\d{3}\)?[-. ]\d{3}[-. ]\d{4}\b|\btel:\+?\d|\+1[ -]?\(?\d{3}\b|\b1-8\d\d\b""")),
    )

    private val url = Regex("""https?://\S+""")

    @Test fun noBannedTermsInAnyString() {
        val found = mutableListOf<String>()
        val files = sources()
        assertTrue("no sources found", files.size > 100)
        for (f in files) {
            val src = f.readText()
            val lines = src.split('\n')
            for ((line, raw) in KotlinStrings.literals(src)) {
                val text = url.replace(raw, " ")
                val codeLine = lines.getOrElse(line - 1) { "" }
                for (r in rules) {
                    if (f.name in r.skipFiles || r.skipLine(codeLine)) continue
                    r.regex.find(text)?.let { found += "${f.name}:$line [${r.name}] …${text.substring((it.range.first - 30).coerceAtLeast(0), (it.range.last + 30).coerceAtMost(text.length))}…" }
                }
            }
        }
        assertTrue("${found.size} banned terms, e.g.\n" + found.take(25).joinToString("\n"), found.isEmpty())
    }

    /** The Spanish table: the English keys follow the same rules, and the Spanish never calls the free week a trial. */
    @Test fun spanishTableHasNoBannedTerms() {
        val es = JSONObject(File(main(), "assets/i18n/es.json").readText())
        val spanishTrial = Regex("""(?i)prueba gratuita|prueba gratis|semana de bienvenida""")
        val keyRules = rules.filter { it.skipFiles.isEmpty() && it.name.startsWith("husband").not() }
        val found = mutableListOf<String>()
        for (k in es.keys()) {
            val v = es.getString(k)
            if (spanishTrial.containsMatchIn(v)) found += "es: $k => $v"
            for (r in keyRules) if (r.regex.containsMatchIn(url.replace(k, " "))) found += "[${r.name}] key: ${k.take(100)}"
        }
        assertTrue("${found.size} banned terms in es.json, e.g.\n" + found.take(20).joinToString("\n"), found.isEmpty())
    }

    @Test fun planNamesAfterTheRenames() {
        assertEquals("Stillness", Plan.FAITH.nameFor(false))
        assertEquals("Faith", Plan.FAITH.nameFor(true))
        assertEquals("Stillness", PlanTier.FAITH.nameFor(false))
        assertFalse(Plan.entries.any { it.displayName.contains("Health") || it.calmName.contains("Health") })
    }

    @Test fun legalSummaryIsAdultsOnlyWithWelcomeWeekAndThirtyDayRefunds() {
        val all = (LegalText.terms + LegalText.privacy).flatMap { listOf(it.heading) + it.body } + LegalText.TERMS_INTRO + LegalText.PRIVACY_INTRO
        val text = all.joinToString("\n")
        assertEquals(18, LegalText.MIN_AGE)
        assertTrue(text.contains("18 or older"))
        assertFalse(Regex("""\b13\b""").containsMatchIn(text))
        assertTrue(text.contains("Free week"))
        assertFalse(Regex("""(?i)\btrial""").containsMatchIn(text))
        assertTrue(text.contains("within 30 days"))
        assertFalse(text.contains("same day", ignoreCase = true))
        assertTrue(text.contains("Couple is Faith, Cycle and Wellness"))
        assertTrue(text.contains("Choose 2, which is any two of them in one subscription"))
        assertTrue(text.contains("holysteps.org/terms") && text.contains("holysteps.org/privacy"))
        assertEquals("https://holysteps.org/terms", LegalText.TERMS_URL)
        assertEquals("https://holysteps.org/privacy", LegalText.PRIVACY_URL)
        assertTrue(text.contains("findahelpline.com"))
    }
}
