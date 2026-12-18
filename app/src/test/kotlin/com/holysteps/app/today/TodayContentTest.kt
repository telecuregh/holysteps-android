package com.holysteps.app.today

import com.holysteps.app.data.TodayContent
import com.holysteps.app.data.TodayPlan
import com.holysteps.app.data.firstFaithWord
import com.holysteps.app.data.looksFaith
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Today card's words: every id has its line, the wording rules of the Dec 18 legal check, and every language pack. */
class TodayContentTest {
    private val main: File get() = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun pack(locale: String) = JSONObject(File(main, "assets/i18n/$locale.json").readText())

    private val tips = TodayPlan.TIP_IDS.associateWith { TodayContent.tip(it) }
    private val thoughts = TodayPlan.THOUGHT_IDS.associateWith { TodayContent.thought(it) }
    private val upsells = TodayPlan.UPSELL_LINE_IDS.associateWith { TodayContent.upsellLine(it) }

    @Test fun everyIdHasItsOwnLine() {
        assertEquals(41, tips.values.toSet().size)
        assertEquals(30, thoughts.values.toSet().size)
        assertTrue(upsells.values.all { !it.isNullOrBlank() }); assertNull(TodayContent.upsellLine("made-up"))
        // An id the app doesn't know still gives a general tip, never an empty card.
        assertEquals(TodayContent.tip("general-0"), TodayContent.tip("nonsense"))
        assertEquals(TodayContent.tip("general-3"), TodayContent.tip("cycle-unknown-3"))
        // A teen's cycle tips are their own list.
        for (p in TodayPlan.PHASES) for (n in 0..2) assertTrue(TodayContent.tip("teen-cycle-$p-$n") != TodayContent.tip("cycle-$p-$n"))
    }

    @Test fun namesAreTheSpecs() {
        assertEquals("Today", TodayContent.TITLE)
        assertEquals("Word", TodayContent.wordLabel(true)); assertEquals("Thought", TodayContent.wordLabel(false))
        assertEquals("Walk", TodayContent.WALK); assertEquals("Care", TodayContent.CARE)
        assertEquals("Day complete", TodayContent.DAY_COMPLETE)
        assertEquals("5 days in a row", TodayContent.streakLine(5)); assertEquals("1 day in a row", TodayContent.streakLine(1))
        assertEquals("Suggested: 20 min", TodayContent.walkLine(20)); assertEquals("Suggested: 20 min", TodayContent.walkLine(20, 20))
        assertEquals("Your choice: 35 min", TodayContent.walkLine(20, 35))
        assertEquals("General wellness tips, not medical advice. Check with a doctor about health concerns.", TodayContent.CARE_NOTE)
        assertTrue("the Cycle line says phase-matched care", upsells.getValue("care-matches")!!.contains("phase-matched care"))
    }

    /** Wellness mode: the card has no faith wording at all. Everything a Wellness user can be shown is checked. */
    @Test fun wellnessModeHasNoFaithWording() {
        val wellnessUpsells = listOf("walk-adapts", "care-matches", "all-three").map { upsells.getValue(it)!! }   // "word-audio" is Faith mode only
        val shown = tips.values + thoughts.values + wellnessUpsells + listOf(TodayContent.TITLE, TodayContent.wordLabel(false), TodayContent.WALK,
            TodayContent.CARE, TodayContent.DAY_COMPLETE, TodayContent.LISTEN, TodayContent.SUNDAY_SAMPLE, TodayContent.ADAPTIVE_LINE, TodayContent.SEE_PLANS,
            TodayContent.TODAYS_WALK, TodayContent.MARK_DONE, TodayContent.DONE, TodayContent.EASY_PACE, TodayContent.STEADY_PACE, TodayContent.FEWER_MINUTES,
            TodayContent.MORE_MINUTES, TodayContent.CARE_NOTE, TodayContent.streakLine(1), TodayContent.streakLine(9), TodayContent.progressLine(2),
            TodayContent.walkLine(20), TodayContent.walkLine(20, 30))
        for (s in shown) assertFalse("faith word '${firstFaithWord(s)}' in: $s", looksFaith(s))
        // ... and the function never gives a Wellness user a verse, a reading or the Faith line.
        for (day in 1..366) for (access in listOf(emptySet(), setOf("fitness"), TodayPlan.ALL_PLANS)) for (ended in listOf(true, false)) for (female in listOf(true, false)) {
            val p = TodayPlan.buildToday(TodayPlan.Input(date = "2026-12-16", dayOfYear = day, mode = "wellness", access = access, freeWeekEnded = ended, female = female,
                readingInProgress = TodayPlan.Reading("plan", "bible_365", 4)))!!
            assertEquals("thought", p.word.kind)
            assertTrue(p.upsell?.plan != "faith" && p.upsell?.lineId != "word-audio")
        }
    }

    /** Dec 18 legal check: the words that never appear, in English or in any pack. */
    @Test fun wordingRules() {
        val english = TodayContent.allLines() + TodayContent.TEMPLATES
        val never = Regex("""(?i)\b(recovery|recover|readiness|strain|body battery|cycle[ -]syncing|rings?|score|trial|tracking|tracker|ads|health app|""" +
            """fertil\w*|ovulat\w*|contracepti\w*|birth control|pregnan\w*|conceiv\w*|hormon\w*|diagnos\w*|treat(s|ment)?|cure[sd]?|prevent\w*|symptom\w*|disease|disorder|""" +
            """pms|pmdd|anemia|endometriosis|pcos|insomnia|depress\w*|anxiety|migraine|diabetes|boost\w*|balances?|guarantee\w*|heal(s|ing)?|medicine|medication|dose|""" +
            """heart rate|hrv|temperature|breathing rate)\b""")
        for (s in english) assertNull("not allowed in: $s", never.find(s)?.value)
        // No phone numbers, no times of day (a computed bedtime), no "6 hours" threshold.
        for (s in english) {
            assertFalse(s, Regex("""\d{3}[-. ]\d{3,4}|\b\d{1,2}:\d{2}\b|\b\d{1,2} ?(am|pm|a\.m\.|p\.m\.)\b|\b\d+ ?hours?\b""", RegexOption.IGNORE_CASE).containsMatchIn(s))
        }
        // The same in the translations (Spanish, German, Italian stems).
        val neverTranslated = Regex("""(?i)\b(recuperaci\w+|erholungswert|recupero|puntuaci\w+|punteggio|prueba gratuita|prueba gratis|probezeit|periodo di prova|""" +
            """f[ée]rtil\w*|fruchtbar\w*|fertil\w*|ovula\w*|eisprung|anticoncep\w*|verhütung\w*|contracce\w*|hormon\w*|ormon\w*|diagn\w*|s[íi]ntoma\w*|symptom\w*|sintom\w*)\b""")
        for (locale in listOf("de", "es-419", "es-ES", "it", "es")) {
            val t = pack(locale)
            for (s in english) assertNull("$locale, not allowed in: ${t.optString(s)}", neverTranslated.find(t.optString(s))?.value)
        }
    }

    @Test fun teenTipsPointToATrustedAdult_andNeverSpeakAboutFertility() {
        for (p in TodayPlan.PHASES) {
            val lines = (0..2).map { TodayContent.tip("teen-cycle-$p-$it") }
            assertTrue("teen $p tips point to a trusted adult", lines.any { it.contains("trusted adult") })
            for (l in lines) assertFalse(l, Regex("(?i)ovulat|fertil|pregnan|sex|partner|women").containsMatchIn(l))
        }
    }

    @Test fun everyLineIsInEveryLanguagePack() {
        val required = (File("src/test/resources/i18n-required.txt").takeIf { it.exists() } ?: File("app/src/test/resources/i18n-required.txt")).readLines().toSet()
        val lines = TodayContent.allLines() + TodayContent.TEMPLATES
        assertTrue(lines.size > 100)
        for (locale in listOf("de", "es-419", "es-ES", "it", "es")) {
            val t = pack(locale)
            for (s in lines) {
                assertTrue("$locale is missing: $s", t.has(s) && t.getString(s).isNotBlank())
                if (s.length > 12) assertTrue("$locale left in English: $s", t.getString(s) != s)
                assertEquals("$locale placeholders: $s", Regex("""\{\d\}""").findAll(s).map { it.value }.toList(), Regex("""\{\d\}""").findAll(t.getString(s)).map { it.value }.toList())
            }
        }
        for (s in lines) assertTrue("not in the required list: $s", s in required)
        // The spec's own Spanish names and care note.
        for (locale in listOf("es-419", "es-ES", "es")) {
            val t = pack(locale)
            assertEquals("Hoy", t.getString("Today")); assertEquals("Palabra", t.getString("Word")); assertEquals("Pensamiento", t.getString("Thought"))
            assertEquals("Cuidado", t.getString("Care")); assertEquals("Día completo", t.getString("Day complete"))
            assertEquals("{0} días seguidos", t.getString("{0} days in a row")); assertEquals("Sugerido: {0} min", t.getString("Suggested: {0} min"))
            assertEquals("Consejos generales de bienestar, no consejo médico. Consulta a un médico sobre tus dudas de salud.", t.getString(TodayContent.CARE_NOTE))
            assertNotNull(t.getString("1 day in a row"))
        }
    }

    @Test fun theCardShowsTheCareNote_noScore_noLoopingAnimation_noSparkle() {
        val card = File(main, "kotlin/com/holysteps/app/ui/screens/TodayPlanCard.kt").readLines()
            .filterNot { it.trim().startsWith("*") || it.trim().startsWith("//") || it.trim().startsWith("/**") }.joinToString("\n")
        assertTrue(card.contains("TodayContent.CARE_NOTE"))
        assertTrue("the walk is a suggestion the person can change", card.contains("TodayPlan.adjustMinutes(minutes, -1)") && card.contains("TodayPlan.adjustMinutes(minutes, +1)"))
        for (banned in listOf("infiniteRepeatable", "rememberInfiniteTransition", "AutoAwesome", "Sparkle", "AiTag", "✨", "score", "Score", "sleepHours", "SHORT_NIGHT"))
            assertFalse("the card must not use $banned", card.contains(banned))
        // Teen Mode: no "in a row" count. Kids Profile: the function gives no card.
        assertTrue(card.contains("streak > 0 && !teen"))
        assertTrue(card.contains("TodayPlan.buildToday(input) ?: return"))
    }
}
