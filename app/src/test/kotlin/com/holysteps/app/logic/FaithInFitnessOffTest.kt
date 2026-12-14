package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Faith in Fitness = Off ("Fitness only") and Wellness mode: no faith words, verses, crosses, praying hands, worship or
 * prayer prompts in any Fitness surface. This checks every neutral twin the Fitness tab, walk summary and share card,
 * insights, challenges, habit circles, explainers, the AI coach note and the watch sync use, and it scans the
 * Fitness-only screens for faith wording that isn't behind a Faith in Fitness check. It fails if a leak comes back.
 */
class FaithInFitnessOffTest {
    /** Faith emojis and symbols that must not appear on a neutral Fitness surface. */
    private val faithSymbols = Regex("🙏|✝|⛪|📖|🕊|✞|☦|📿|⛪")

    private fun assertNeutral(where: String, text: String) {
        assertFalse("faith word in $where: '${firstFaithWord(text)}' in: $text", looksFaith(text))
        assertFalse("faith symbol in $where: $text", faithSymbols.containsMatchIn(text))
    }

    private fun state(mode: ContentMode, level: FitnessFaith) = AppState(user = UserProfile(contentMode = mode, fitnessFaith = level))

    /** Every (mode, setting) pair whose effective level is below Full. */
    private val belowFull = listOf(
        ContentMode.FAITH to FitnessFaith.LIGHT, ContentMode.FAITH to FitnessFaith.OFF,
        ContentMode.WELLNESS to FitnessFaith.FULL, ContentMode.WELLNESS to FitnessFaith.LIGHT, ContentMode.WELLNESS to FitnessFaith.OFF,
    )

    @Test fun shareCardAndSummaryWordsAreNeutralBelowFull() {
        for ((mode, setting) in belowFull) {
            val level = state(mode, setting).fitnessFaith()
            // A kindness walk logs places just like a prayer walk; below Full it is always shared as a plain walk.
            for (answered in listOf(true, false)) for (places in listOf(true, false)) {
                val prayer = WalkShareWords.isPrayerWalk(level, answered, places)
                assertFalse("prayer walk at $mode/$setting", prayer)
                assertNeutral("share kicker $mode/$setting", WalkShareWords.kicker(prayer))
                assertNeutral("share emoji $mode/$setting", WalkShareWords.emoji(prayer))
                assertNeutral("share message $mode/$setting", WalkShareWords.message(prayer, "2.1 mi"))
            }
        }
        // Full keeps the prayer walk as it always was.
        assertTrue(WalkShareWords.isPrayerWalk(FitnessFaith.FULL, false, true))
        assertEquals("Prayer walk", WalkShareWords.kicker(true))
        assertNeutral("share line Off", FitnessWords.shareLine(FitnessFaith.OFF))
        assertEquals("Walk done", WalkShareWords.kicker(false))
    }

    @Test fun finishLinesAndLiveCuesAreNeutralWhenOff() {
        for (seed in 0..50) assertNeutral("finish line", FitnessWords.finish(FitnessFaith.OFF, seed).text)
        assertEquals("neutral", FitnessWords.live(FitnessFaith.OFF, "Thank God for this walk", "neutral"))
    }

    @Test fun aiCoachIsToldToLeaveFaithOutBelowFull() {
        assertEquals("", FitnessWords.coachRule(FitnessFaith.FULL))
        for (level in listOf(FitnessFaith.LIGHT, FitnessFaith.OFF)) {
            val rule = FitnessWords.coachRule(level)
            assertTrue(rule.contains("Do not mention God"))
            assertTrue(rule.contains("Scripture"))
        }
        // The accuracy rules without the Scripture part (what the coach note gets below Full).
        assertFalse(Experts.accuracy(false).contains("Scripture"))
    }

    @Test fun challengesHabitsAndPlacesHaveNeutralTwins() {
        for (m in ChallengeMetric.entries) {
            assertNeutral("challenge ${m.name}", m.labelFor(false))
            assertNeutral("challenge ${m.name}", m.emojiFor(false))
            assertNeutral("challenge ${m.name}", m.descriptionFor(false))
        }
        for (p in HabitProof.entries) assertNeutral("habit proof ${p.name}", p.needsFor(false))
        for (t in habitTemplatesFor(ContentMode.WELLNESS)) {
            assertNeutral("habit template ${t.id}", t.title)
            assertNeutral("habit template ${t.id}", t.habit)
            assertNeutral("habit template ${t.id}", t.blurb)
        }
        assertNeutral("kindness walk", PrayerWords.featureName(false))
    }

    @Test fun prayerDaysInsightHasANeutralTwin() {
        val today = "2026-12-08"
        val history = (1..14).associate { SeasonDates.plusDays(today, -it) to if (it % 2 == 0) 9_000 else 3_000 }
        val prayed = history.keys.filterIndexed { i, _ -> i % 2 == 1 }.toSet()
        val faithLine = Insights.prayerStepsLine(today, history, prayed, faith = true)
        val neutral = Insights.prayerStepsLine(today, history, prayed, faith = false)
        assertTrue("the data should produce a line", faithLine != null && neutral != null)
        assertTrue(looksFaith(faithLine!!))
        assertNeutral("insight", neutral!!)
    }

    @Test fun fitnessExplainersFollowFaithInFitness() {
        for (route in listOf("coach", "challenges", "habit_circles")) {
            for (level in listOf(FitnessFaith.LIGHT, FitnessFaith.OFF)) {
                val e = Explainers.forRoute(route, ContentMode.FAITH, level)
                assertTrue("no explainer for $route", e != null)
                (listOf(e!!.title, e.what, e.why, e.privacy) + e.how).forEach { assertNeutral("explainer $route at $level", it) }
            }
        }
        // Full keeps the faith wording, and other Faith-tab explainers are unchanged.
        assertTrue(looksFaith(Explainers.forRoute("coach", ContentMode.FAITH, FitnessFaith.FULL)!!.what))
        assertEquals("Prayer List", Explainers.forRoute("prayer_list", ContentMode.FAITH, FitnessFaith.OFF)!!.title)
    }

    @Test fun pledgeMoneyLineIsTrueForEachBuild() {
        // The Google Play build has no money challenges; the website and Galaxy builds can charge a card if a pledge is missed.
        assertFalse(PledgeWords.note(play = false).contains("No real money", ignoreCase = true))
        assertTrue(PledgeWords.note(play = false).contains("charges the card only if you miss"))
        assertTrue(PledgeWords.note(play = true).contains("never charges"))
        for (play in listOf(true, false)) assertNeutral("pledge note", PledgeWords.note(play))
        Explainers.allFor(ContentMode.FAITH).plus(Explainers.allFor(ContentMode.WELLNESS)).flatMap { it.how }
            .forEach { assertFalse("old money line: $it", it.contains("No real money ever moves")) }
    }

    @Test fun watchHearsOffInWellnessModeAndFitnessOnly() {
        fun sent(mode: ContentMode, setting: FitnessFaith) = WearSync.payload(effectiveFitnessFaith(mode, setting), "en")[WearSync.KEY_LEVEL]
        for (setting in FitnessFaith.entries) assertEquals("OFF", sent(ContentMode.WELLNESS, setting))
        assertEquals("OFF", sent(ContentMode.FAITH, FitnessFaith.OFF))
        assertEquals("LIGHT", sent(ContentMode.FAITH, FitnessFaith.LIGHT))
        assertEquals("FULL", sent(ContentMode.FAITH, FitnessFaith.FULL))
        assertEquals("es", WearSync.payload(FitnessFaith.OFF, "es-419")[WearSync.KEY_LANG])
        assertEquals("es-419", WearSync.payload(FitnessFaith.OFF, "es-419")[WearSync.KEY_LANG_TAG])
        assertEquals("en", WearSync.payload(FitnessFaith.OFF, "fr")[WearSync.KEY_LANG])
    }

    // ── Source checks ─────────────────────────────────────────────────────────────────────────────────────────────

    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun screen(name: String) = File(main(), "kotlin/com/holysteps/app/ui/screens/$name")

    /** Screens that are only ever part of Fitness (the Fitness tab, a walk, its summary and share sheet, challenges). */
    private val fitnessScreens = listOf(
        "WalkScreen.kt", "WalkLiveScreens.kt", "WalkSummaryScreens.kt", "WalkShareScreens.kt", "WalkHub.kt",
        "WalkAnalyticsViews.kt", "ChallengesScreen.kt", "FormCoachScreen.kt", "BodyEnergyScreen.kt", "PacingViews.kt",
    )

    /** Words that only belong behind a Faith in Fitness check: within 8 lines above, one of these gates must appear. */
    private val gate = Regex("""fitFaith|fullFaith|fitnessFaithFull|fitnessFaithOn|FitnessFaith\.(FULL|LIGHT|OFF)|\bfaith\b|\bfaithMode\b|\bprayerWalk\b|isPrayerWalk|FitnessWords|PrayerWords""")

    /** Faith wording that is allowed in Fitness screens, with the reason. */
    private val allowed = listOf(
        "Scripture cues",   // the Faith in Fitness switch itself on the walk setup screen (Faith mode only), to turn it back on
    )

    @Test fun fitnessScreensGateEveryFaithLine() {
        val found = mutableListOf<String>()
        for (name in fitnessScreens) {
            val f = screen(name)
            assertTrue("missing $f", f.isFile)
            val src = f.readText()
            val lines = src.split('\n')
            for ((line, text) in KotlinStrings.literals(src)) {
                if (!looksFaith(text) && !faithSymbols.containsMatchIn(text)) continue
                if (text.startsWith("bible?") || allowed.any { text.contains(it) }) continue
                // The line itself and the 8 above it (the enclosing `if` of a short block).
                val context = lines.subList((line - 9).coerceAtLeast(0), line.coerceAtMost(lines.size)).joinToString("\n")
                if (!gate.containsMatchIn(context)) found += "$name:$line: $text"
            }
        }
        assertTrue("${found.size} faith lines in Fitness screens with no Faith in Fitness check:\n" + found.joinToString("\n"), found.isEmpty())
    }

    /** Fitness screens decide faith wording by Faith in Fitness, not by the whole-app mode (which ignores "Fitness only"). */
    @Test fun fitnessScreensDoNotUseTheWholeAppModeForFaithWording() {
        val ok = listOf("planLabel", "lockLabel", "ScriptureCuesToggle", "val faithMode = LocalContentMode.current.isFaith", "if (state.user.contentMode.isFaith) {")
        val found = mutableListOf<String>()
        for (name in fitnessScreens) {
            screen(name).readLines().forEachIndexed { i, l ->
                if ((l.contains("contentMode.isFaith") || l.contains("LocalContentMode.current.isFaith")) && ok.none { l.contains(it) }) found += "$name:${i + 1}: ${l.trim()}"
            }
        }
        assertTrue("whole-app mode used for faith wording in Fitness:\n" + found.joinToString("\n"), found.isEmpty())
    }

    @Test fun notificationIconIsNotACross() {
        val icon = File(main(), "res/drawable/ic_notification.xml").readText()
        val path = Regex("""pathData="([^"]*)"""").findAll(icon).joinToString(" ") { it.groupValues[1] }
        assertTrue("no path in the notification icon", path.isNotBlank())
        assertFalse("the old cross glyph is back", path.contains("M10.5,2h3v6h6v3h-6v11h-3V11h-6V8h6z"))
        // A cross is drawn with straight h/v strokes only; the footsteps are arcs.
        assertTrue("the notification icon should be the footsteps glyph", path.contains("a2.6,4.2"))
    }

    @Test fun worshipMusicOnFitnessTodayOnlyAtFull() {
        val src = screen("WalkScreen.kt").readText()
        val i = src.indexOf("MusicPhase.WALKING")
        assertTrue(i > 0)
        assertTrue("worship music on Fitness › Today must sit behind fitFaith", src.substring((i - 400).coerceAtLeast(0), i).contains("if (fitFaith)"))
    }
}

/** A small Kotlin string-literal reader for source checks: "…", raw """…""", templates, escapes; comments skipped. */
internal object KotlinStrings {
    /** (1-based line, text) for every string literal in [src]. */
    fun literals(src: String): List<Pair<Int, String>> {
        val out = mutableListOf<Pair<Int, String>>()
        var i = 0; var line = 1; val n = src.length
        while (i < n) {
            val c = src[i]
            when {
                c == '\n' -> { line++; i++ }
                src.startsWith("//", i) -> { val j = src.indexOf('\n', i); i = if (j < 0) n else j }
                src.startsWith("/*", i) -> { val j = src.indexOf("*/", i + 2); val end = if (j < 0) n else j + 2; line += src.substring(i, end).count { it == '\n' }; i = end }
                src.startsWith("\"\"\"", i) -> {
                    val j = src.indexOf("\"\"\"", i + 3); val end = if (j < 0) n else j
                    val s = src.substring(i + 3, end); out += line to s; line += s.count { it == '\n' }; i = if (j < 0) n else j + 3
                }
                c == '\'' -> { // a char literal such as '"' must not open a string
                    val j = if (i + 1 < n && src[i + 1] == '\\') i + 3 else i + 2
                    i = if (j < n && src[j] == '\'') j + 1 else i + 1
                }
                c == '"' -> {
                    val sb = StringBuilder(); var j = i + 1
                    while (j < n) {
                        val d = src[j]
                        if (d == '\\') { sb.append(src, j, minOf(j + 2, n)); j += 2; continue }
                        if (d == '$' && j + 1 < n && src[j + 1] == '{') {
                            var k = j + 2; var depth = 1
                            while (k < n && depth > 0) { if (src[k] == '{') depth++ else if (src[k] == '}') depth--; k++ }
                            sb.append(src, j, k); j = k; continue
                        }
                        if (d == '"' || d == '\n') break
                        sb.append(d); j++
                    }
                    out += line to sb.toString(); i = j + 1
                }
                else -> i++
            }
        }
        return out
    }
}
