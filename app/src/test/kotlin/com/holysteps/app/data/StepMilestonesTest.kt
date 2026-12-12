package com.holysteps.app.data

import com.holysteps.app.data.StepMilestones.History
import com.holysteps.app.data.StepMilestones.Kind
import com.holysteps.app.data.StepMilestones.Person
import com.holysteps.app.i18n.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** STEP-MILESTONES-CONTRACT (Dec 12 2026) and its ADDENDUM 1: choice, rotation, once-a-day/week, copy and citations. */
class StepMilestonesTest {
    @After fun english() = I18n.useForTest(null, "en")

    private val adult40 = Person(teen = false, age = 40, female = false)
    private val woman70 = Person(teen = false, age = 70, female = true)
    private val man70 = Person(teen = false, age = 70, female = false)
    private val unknown = Person(teen = false, age = null, female = null)
    private val teen = Person(teen = true, age = null, female = null)

    private fun ids(p: Person) = StepMilestones.ladder(p).map { it.id to it.steps }

    // ── Choice per steps, age, sex and Teen Mode ──

    @Test fun ladderFollowsAgeSexAndTeenMode() {
        assertEquals(listOf("m2500" to 2500, "m4000" to 4000, "m5000" to 5000, "m7000" to 7000, "mAge" to 8000, "m9800" to 9800), ids(adult40))
        assertEquals(listOf("m2500" to 2500, "m4000" to 4000, "m4400" to 4400, "m5000" to 5000, "mAge" to 6000, "m7000" to 7000, "m9800" to 9800), ids(woman70))
        assertFalse(ids(man70).any { it.first == "m4400" })
        // Unknown age: no 4,400 row and no age milestone. Unknown sex at 70: no 4,400 row either.
        assertEquals(listOf("m2500", "m4000", "m5000", "m7000", "m9800"), ids(unknown).map { it.first })
        assertFalse(ids(Person(false, 70, null)).any { it.first == "m4400" })
        assertFalse(ids(Person(false, null, true)).any { it.first == "m4400" })
        // A 64-year-old woman: not yet the 4,400 row; 60+ age row at 6,000.
        assertEquals(listOf("m2500", "m4000", "m5000", "mAge", "m7000", "m9800"), ids(Person(false, 64, true)).map { it.first })
        assertEquals(listOf(3000, 6000, 9000, 12000), ids(teen).map { it.second })
        assertEquals(listOf(3000, 6000, 9000, 12000), ids(Person(false, 16, true)).map { it.second })   // known age under 18
    }

    @Test fun theHighestReachedIsChosen() {
        assertNull(StepMilestones.choose(adult40, 2499))
        assertEquals("m2500", StepMilestones.choose(adult40, 2500)?.id)
        assertEquals("m4000", StepMilestones.choose(adult40, 4999)?.id)
        assertEquals("m5000", StepMilestones.choose(adult40, 5000)?.id)
        assertEquals("mAge", StepMilestones.choose(adult40, 8500)?.id)
        assertEquals("m9800", StepMilestones.choose(adult40, 12000)?.id)
        assertEquals("m4400", StepMilestones.choose(woman70, 4500)?.id)
        assertEquals("mAge", StepMilestones.choose(woman70, 6500)?.id)
        assertEquals("m7000", StepMilestones.choose(woman70, 7500)?.id)   // the age row (6,000) is never shown over a higher one
        assertEquals("m7000", StepMilestones.choose(unknown, 9000)?.id)
        assertEquals("t6000", StepMilestones.choose(teen, 8000)?.id)
    }

    // ── One a day; rotation ──

    @Test fun oneMessageADayAtMost() {
        val h = History(lastId = "m2500", lastDay = "2026-12-12")
        assertNull(StepMilestones.pick(adult40, 20000, "2026-12-12", h))
        assertTrue(StepMilestones.pick(adult40, 20000, "2026-12-13", h) != null)
        assertNull(StepMilestones.pick(adult40, 2000, "2026-12-13", History()))
    }

    @Test fun neverTheSameMessageTwoDaysRunning() {
        val first = StepMilestones.pick(adult40, 12000, "2026-12-12", History())!!
        assertEquals("m9800", first.id)
        val h = StepMilestones.record(History(), first, "2026-12-12")
        // m9800 has one message: held back the next day, so the next milestone down speaks instead.
        val next = StepMilestones.pick(adult40, 12000, "2026-12-13", h)!!
        assertNotEquals(first.id, next.id)
        assertEquals("mAge", next.milestone.id)
        // Two days later it may come back.
        assertEquals("m9800", StepMilestones.pick(adult40, 12000, "2026-12-14", StepMilestones.record(h, next, "2026-12-13"))?.id)
    }

    @Test fun atMostOneMortalityMessageEveryThreeDays() {
        val h = History(lastId = "m7000", lastDay = "2026-12-12", lastMortalityDay = "2026-12-12")
        // 7,000 on the next day: the mortality message is held back; a mood or body one is used.
        val d1 = StepMilestones.pick(adult40, 7200, "2026-12-13", h)!!
        assertEquals("m7000", d1.milestone.id); assertNotEquals(Kind.MORTALITY, d1.kind)
        // Only 2,500 reached (mortality only) within 3 days: nothing at all.
        assertNull(StepMilestones.pick(adult40, 3000, "2026-12-14", h))
        assertEquals("m2500", StepMilestones.pick(adult40, 3000, "2026-12-15", h)?.id)
    }

    @Test fun aMonthOfDaysKeepsBothRotationRules() {
        for (p in listOf(adult40, woman70, unknown)) for (steps in listOf(2600, 4100, 4500, 5200, 7100, 8100, 10000)) {
            var h = History()
            val sent = mutableListOf<Pair<LocalDate, StepMilestones.Message>>()
            var d = LocalDate.of(2026, 12, 1)
            repeat(30) {
                StepMilestones.pick(p, steps, d.toString(), h)?.let { m -> sent += d to m; h = StepMilestones.record(h, m, d.toString()) }
                assertNull("one a day", StepMilestones.pick(p, steps, d.toString(), h))
                d = d.plusDays(1)
            }
            for (i in 1 until sent.size) if (sent[i].first == sent[i - 1].first.plusDays(1))
                assertNotEquals("same message two days running for $p at $steps", sent[i].second.id, sent[i - 1].second.id)
            val mort = sent.filter { it.second.kind == Kind.MORTALITY }.map { it.first }
            for (i in 1 until mort.size) assertTrue("mortality too soon for $p at $steps", mort[i].toEpochDay() - mort[i - 1].toEpochDay() >= 3)
            if (steps >= 4000) assertTrue("rotation uses more than one message at $steps", sent.map { it.second.id }.toSet().size > 1)
        }
    }

    @Test fun rotationPrefersTheMessageSentLongestAgo() {
        val h = History(lastId = "m9800", lastDay = "2026-12-10", lastMortalityDay = "2026-12-01",
            sentDays = mapOf("m4000" to "2026-12-05", "m4000.mood" to "2026-12-08"))
        assertEquals("m4000.brain", StepMilestones.pick(adult40, 4500, "2026-12-11", h)?.id)
        assertEquals("m4000", StepMilestones.pick(adult40, 4500, "2026-12-11", h.copy(sentDays = h.sentDays + ("m4000.brain" to "2026-12-09")))?.id)
    }

    // ── Weekly (8,200 average) and creativity: once a week ──

    @Test fun weeklyAverageOnlySundayEveningOnceAWeek() {
        val sunday = LocalDate.of(2026, 12, 13)
        assertEquals(java.time.DayOfWeek.SUNDAY, sunday.dayOfWeek)
        val good = List(7) { 8300 }
        assertTrue(StepMilestones.weeklyDue(adult40, sunday, 18, good, null))
        assertFalse(StepMilestones.weeklyDue(adult40, sunday, 17, good, null))
        assertFalse(StepMilestones.weeklyDue(adult40, sunday.minusDays(1), 19, good, null))
        assertFalse(StepMilestones.weeklyDue(adult40, sunday, 19, List(7) { 8200 }, null))       // "over 8,200"
        assertFalse(StepMilestones.weeklyDue(adult40, sunday, 19, List(6) { 9000 }, null))
        assertFalse(StepMilestones.weeklyDue(adult40, sunday, 19, good, "2026-12-13"))           // sent today
        assertFalse(StepMilestones.weeklyDue(adult40, sunday, 19, good, "2026-12-07"))           // within the week
        assertTrue(StepMilestones.weeklyDue(adult40, sunday, 19, good, "2026-12-06"))            // last Sunday
        assertFalse(StepMilestones.weeklyDue(teen, sunday, 19, good, null))
        assertEquals(listOf(1, 0, 3, 0, 0, 6, 99),
            StepMilestoneNotify.lastSevenDays(mapOf("2026-12-07" to 1, "2026-12-09" to 3, "2026-12-12" to 6, "2026-12-13" to 5), sunday, 99))
    }

    @Test fun creativityOnceAWeekForAWalkOf1000Steps() {
        assertTrue(StepMilestones.creativityDue(1000, "2026-12-12", null))
        assertFalse(StepMilestones.creativityDue(999, "2026-12-12", null))
        assertFalse(StepMilestones.creativityDue(5000, "2026-12-12", "2026-12-06"))
        assertTrue(StepMilestones.creativityDue(5000, "2026-12-12", "2026-12-05"))
    }

    @Test fun mergeWindowWithNudges() {
        assertTrue(StepMilestoneNotify.sameMoment(1_000_000L, 1_000_000L + 29 * 60_000L))
        assertFalse(StepMilestoneNotify.sameMoment(1_000_000L, 1_000_000L + 31 * 60_000L))
        assertFalse(StepMilestoneNotify.sameMoment(null, 1L))
    }

    // ── Teen Mode ──

    private val healthWords = Regex("""(?i)death|dementia|disease|depress|cancer|risk|mortal|lifespan|obesity|anxiety|%""")

    @Test fun teensGetEncouragementAndCreativityButNoHealthFigures() {
        val msgs = StepMilestones.ladder(teen).flatMap { StepMilestones.messages(it) }
        assertEquals(4, msgs.size)
        for (m in msgs) {
            assertEquals(Kind.CHEER, m.kind); assertNull(m.study)
            assertFalse(m.sentence, healthWords.containsMatchIn(m.sentence) || m.sentence.any { it.isDigit() })
            assertTrue(StepMilestones.findings(m.milestone.id, null).isEmpty())   // no study card
        }
        assertEquals("6,000 steps today. Nice walking!", StepMilestones.contractBody(msgs[1]))
        // The creativity line is for everyone, teens included: no health figures in it.
        assertFalse(Regex("""(?i)death|dementia|disease|depress|cancer|risk""").containsMatchIn(StepMilestones.CREATIVITY))
        assertFalse(healthWords.replace(StepMilestones.CREATIVITY, "").contains("risk"))
        assertFalse(StepMilestones.weeklyDue(teen, LocalDate.of(2026, 12, 13), 20, List(7) { 20000 }, null))
    }

    // ── Copy ──

    private val adultMessages: List<StepMilestones.Message> = listOf(adult40, woman70).flatMap { p ->
        StepMilestones.ladder(p).flatMap { StepMilestones.messages(it) } }.distinctBy { it.id + it.milestone.steps }

    @Test fun theOriginalBodiesAreWordForWordAndShort() {
        val contract = listOf(
            "2,500 steps today. A 2023 study of 226,000 people found heart-related deaths start falling from about 2,300 steps a day, and each extra 500 steps was linked to 7% fewer.",
            "4,000 steps today. That's about where studies start to see a lower risk of death from any cause. Each extra 1,000 steps was linked to 15% lower risk.",
            "4,400 steps today. In a study of women averaging 72 years old, about 4,400 steps a day was linked to 41% lower death rates than about 2,700.",
            "7,000 steps today. A 2025 review of 57 studies found people walking about 7,000 a day had a 47% lower risk of early death than people walking 2,000.",
            "8,000 steps today: the range where studies of people your age saw the benefit to lifespan level off.",
            "6,000 steps today: the range where studies of people your age saw the benefit to lifespan level off.",
            "9,800 steps today. In a study of 78,000 adults, about 9,800 steps a day was linked to half the risk of dementia.",
            // Addendum 1
            "4,000 steps today. In studies of nearly 100,000 adults, each extra 1,000 steps a day was linked to 9% lower risk of depression.",
            "4,000 steps today. In a study of 78,000 adults, about 3,800 steps a day was linked to 25% lower dementia risk.",
            "7,000 steps today. Across 33 studies, adults walking 7,000 or more a day had a lower risk of depression over time.",
            "7,000 steps today. A 2025 review of 57 studies linked about 7,000 a day to 38% lower dementia risk and 28% fewer falls, compared with 2,000.",
            "5,000 steps today. Studies of adults found those walking 5,000 or more a day reported fewer symptoms of depression.",
        )
        val bodies = adultMessages.map { StepMilestones.contractBody(it) }.toSet()
        assertEquals(contract.toSet(), bodies)
        for (b in bodies) assertTrue("${b.length}: $b", b.length <= 180)
        assertTrue(StepMilestones.WEEKLY_SENTENCE.length <= 180)
        assertEquals("You averaged over 8,200 steps a day this week. " + StepMilestones.WEEKLY_SENTENCE,
            "You averaged over 8,200 steps a day this week. In a study of 6,000+ adults tracked for about 4 years, walking more than 8,200 a day was linked to lower risk of obesity, sleep apnea, acid reflux and major depression.")
        assertEquals("2,500 steps today", StepMilestones.title(2500))
    }

    @Test fun everyMessageCarriesItsCitation() {
        for (m in adultMessages) {
            val s = m.study!!
            assertTrue(StepMilestones.body(m).endsWith("\n" + s.short))
            assertTrue(s.full.contains("doi:") || s.full.contains("PubMed 40713949"))
            assertTrue(s.url.startsWith("https://doi.org/") || s.url == "https://pubmed.ncbi.nlm.nih.gov/40713949")
            // The card for that milestone cites the message's study.
            assertTrue(m.id, s in StepMilestones.cardStudies(m.milestone.id, 40))
        }
        assertEquals(StepMilestones.DING, StepMilestones.messages(StepMilestones.Milestone("m7000", 7000))[0].study)
        assertTrue(StepMilestones.weeklyBody().endsWith("\nMaster et al., Nat Med, 2022"))
        // Mood cards carry the Xu 2024 line; the m9800 card the brisk-walking line; m7000 never cancer incidence.
        for (id in listOf("m4000", "m5000", "m7000")) assertTrue(StepMilestones.findings(id, 40).any { it.text == StepMilestones.XU_LINE && it.study == StepMilestones.XU })
        assertTrue(StepMilestones.findings("m9800", 40).any { it.text == StepMilestones.M9800_BRISK })
        assertEquals(7, StepMilestones.findings("m7000", 40).count { it.bullet })
        for (id in StepMilestones.ADULT_IDS) {
            assertTrue(id, StepMilestones.findings(id, null).isNotEmpty())
            assertTrue(id, StepMilestones.cardTitle(id, null).isNotBlank())
        }
    }

    private fun allEnglishCopy(): List<String> =
        adultMessages.flatMap { listOf(StepMilestones.contractBody(it), StepMilestones.body(it)) } +
        StepMilestones.ladder(teen).flatMap { StepMilestones.messages(it) }.map { StepMilestones.contractBody(it) } +
        StepMilestones.ADULT_IDS.flatMap { id -> listOf(40, 70, null).flatMap { a -> StepMilestones.findings(id, a).map { it.text } + StepMilestones.cardTitle(id, a) } } +
        listOf(null, 40, 70).map { StepMilestones.ageRowNote(it) } +
        listOf(StepMilestones.FOOTER, StepMilestones.CARD_HEADING, StepMilestones.WEEKLY_TITLE, StepMilestones.WEEKLY_SENTENCE, StepMilestones.WEEKLY_ROW,
            StepMilestones.CREATIVITY, StepMilestones.NATURE_TIP, StepMilestones.MEAL_TIP, StepMilestones.MEAL_TITLE, StepMilestones.LADDER_TITLE,
            StepMilestones.LADDER_NOTE, StepMilestones.LADDER_NOTE_TEEN, StepMilestones.TURN_OFF, StepMilestones.READ_THE_STUDY)

    @Test fun noForbiddenWords() {
        val bad = Regex("""(?i)you reduced|you cut|cancer risk|risk of cancer(?! death)|cancer incidence|you have|suicid|hotline|988|\btrial\b|free trial|sleep better|improves? sleep""")
        for (s in allEnglishCopy()) assertFalse(s, bad.containsMatchIn(s))
        // No 150-brisk-minutes milestone: the app can't measure cadence minute by minute.
        assertFalse(allEnglishCopy().any { it.contains("brisk minutes") })
    }

    /** Every number in the copy (citations aside) is one the contract has. */
    @Test fun everyNumberIsInTheContract() {
        val contract = setOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "12", "14", "15", "18", "22", "25", "28", "30", "33", "37", "38",
            "41", "47", "57", "60", "62", "65", "72", "75", "100", "112", "150", "180", "500", "2014", "2015", "2019", "2022", "2023", "2024", "2025",
            "1,000", "2,000", "2,300", "2,500", "2,700", "3,000", "3,800", "4,000", "4,400", "5,000", "6,000", "7,000", "8,000", "8,200", "9,000",
            "9,800", "10,000", "12,000", "78,000", "100,000", "191,000", "226,000")
        val num = Regex("""\d[\d,]*\d|\d""")
        for (s in allEnglishCopy()) for (m in num.findAll(s.substringBefore("\n"))) assertTrue("${m.value} in: $s", m.value in contract)
        // The contract file, when present, says the same.
        val f = File("/home/claude/audit/steps/STEP-MILESTONES-CONTRACT.md")
        if (f.exists()) { val t = f.readText(); for (n in contract) assertTrue(n, t.contains(n)) }
    }

    // ── Spanish ──

    private fun es(): String = (File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText()

    @Test fun everyLineHasSpanishAndStaysSafe() {
        I18n.useForTest(es(), "es")
        assertEquals("2,500 pasos hoy", I18n.tr(StepMilestones.title(2500)))
        assertEquals("Donde el beneficio se estabilizó para tu edad: 8,000–10,000", I18n.tr(StepMilestones.ageRowNote(40)))
        assertEquals("7,000 pasos", I18n.tr(StepMilestones.cardTitle("m7000", 40)))
        val lines = (adultMessages + StepMilestones.ladder(teen).flatMap { StepMilestones.messages(it) }).map { it.sentence } +
            StepMilestones.ADULT_IDS.flatMap { id -> listOf(40, 70, null).flatMap { a -> StepMilestones.findings(id, a).map { it.text } } } +
            listOf(StepMilestones.FOOTER, StepMilestones.CARD_HEADING, StepMilestones.WEEKLY_TITLE, StepMilestones.WEEKLY_SENTENCE, StepMilestones.WEEKLY_ROW,
                StepMilestones.CREATIVITY, StepMilestones.NATURE_TIP, StepMilestones.MEAL_TIP, StepMilestones.MEAL_TITLE, StepMilestones.LADDER_TITLE,
                StepMilestones.LADDER_NOTE, StepMilestones.LADDER_NOTE_TEEN, StepMilestones.TURN_OFF, StepMilestones.READ_THE_STUDY,
                StepMilestones.ageRowNote(null), StepMilestones.ageRange(null)) + MealWalk.SLOT_NAMES
        val badEs = Regex("""(?i)redujiste|reduciste|riesgo de cáncer|suicid|prueba gratis""")
        for (en in lines.toSet()) {
            val t = I18n.tr(en)
            assertNotEquals("no Spanish for: $en", en, t)
            assertFalse(t, badEs.containsMatchIn(t))
        }
        for (m in adultMessages) {
            val full = I18n.tr(StepMilestones.title(m.milestone.steps)) + ". " + I18n.tr(m.sentence)
            assertTrue("${full.length}: $full", full.length <= 200)
            assertTrue(I18n.tr(m.sentence).length <= 180)
        }
    }

    @Test fun theNotificationRouteIsAllowedForEveryCard() {
        val main = (File("src/main/kotlin/com/holysteps/app/MainActivity.kt").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/MainActivity.kt")).readText()
        val alt = Regex("""step_milestone/\(([^)]*)\)""").find(main)!!.groupValues[1].split("|").toSet()
        assertEquals(StepMilestones.ADULT_IDS.toSet(), alt)
    }
}
