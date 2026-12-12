package com.holysteps.app.data

import java.time.LocalDate
import java.util.Locale

/**
 * Step milestones with the research behind them (STEP-MILESTONES-CONTRACT and its ADDENDUM 1, owner approved Dec 12
 * 2026: "not only about death").
 *
 * Every number and every study here comes from the contract, and nowhere else. The wording always describes studies of
 * groups ("people who walked…"), never a promise to the reader, and never implies the person has a condition. Each
 * milestone has one or more messages (mortality, mood, brain, body) that rotate: never the same message two days
 * running, and at most one mortality message every 3 days. Teen Mode gets its own encouraging milestones with no
 * death, dementia, disease or depression figures and no study card; teens do get the creativity line (not medical).
 *
 * Not built: the weekly "150 brisk minutes" milestone (mBrisk150). The contract allows it only when the app can measure
 * cadence minute by minute all week; this app knows steps per day and pace only inside a recorded walk, so it is skipped.
 *
 * Pure Kotlin (no Android), unit tested in StepMilestonesTest. Wiring (notifications, once-a-day and rotation state) is
 * in [StepMilestoneNotify]; the Fitness-tab ladder and the study card are in ui/screens/StepMilestoneScreens.kt.
 */
object StepMilestones {

    /** Who is walking, from what is on this phone. [age] and [female] are null when not known. */
    data class Person(val teen: Boolean, val age: Int?, val female: Boolean?) {
        /** A known age under 18 gets the teen milestones too, even outside Teen Mode. */
        val asTeen: Boolean get() = teen || (age != null && age < 18)
    }

    /** One study, with its full citation and the "Read the study" address (empty when there is no link to give). */
    data class Study(val short: String, val full: String, val url: String)

    val BANACH = Study(
        "Banach et al., Eur J Prev Cardiol, 2023",
        "Banach M, et al. Eur J Prev Cardiol. 2023;30(18):1975-1985. doi:10.1093/eurjpc/zwad229",
        "https://doi.org/10.1093/eurjpc/zwad229",
    )
    val LEE = Study(
        "Lee et al., JAMA Intern Med, 2019",
        "Lee I-M, et al. JAMA Intern Med. 2019;179(8):1105-1112. doi:10.1001/jamainternmed.2019.0899",
        "https://doi.org/10.1001/jamainternmed.2019.0899",
    )
    val DING = Study(
        "Ding et al., Lancet Public Health, 2025",
        "Ding D, et al. Lancet Public Health. 2025. PubMed 40713949",
        "https://pubmed.ncbi.nlm.nih.gov/40713949",
    )
    val PALUCH = Study(
        "Paluch et al., Lancet Public Health, 2022",
        "Paluch AE, et al. Lancet Public Health. 2022;7(3):e219-e228. doi:10.1016/S2468-2667(21)00302-9",
        "https://doi.org/10.1016/S2468-2667(21)00302-9",
    )
    val DEL_POZO_CRUZ = Study(
        "del Pozo Cruz et al., JAMA Neurol, 2022",
        "del Pozo Cruz B, et al. JAMA Neurol. 2022;79(10):1059-1063. doi:10.1001/jamaneurol.2022.2672",
        "https://doi.org/10.1001/jamaneurol.2022.2672",
    )
    val BIZZOZERO_PERONI = Study(
        "Bizzozero-Peroni et al., JAMA Netw Open, 2024",
        "Bizzozero-Peroni B, et al. JAMA Netw Open. 2024;7(12):e2451208. doi:10.1001/jamanetworkopen.2024.51208",
        "https://doi.org/10.1001/jamanetworkopen.2024.51208",
    )
    val MASTER = Study(
        "Master et al., Nat Med, 2022",
        "Master H, et al. Association of step counts over time with the risk of chronic disease in the All of Us Research Program. Nat Med. 2022;28(11):2301-2308. doi:10.1038/s41591-022-02012-w",
        "https://doi.org/10.1038/s41591-022-02012-w",
    )
    val XU = Study(
        "Xu et al., JMIR Public Health Surveill, 2024",
        "Xu Z, et al. The Effect of Walking on Depressive and Anxiety Symptoms. JMIR Public Health Surveill. 2024;10:e48355. doi:10.2196/48355",
        "https://doi.org/10.2196/48355",
    )
    val OPPEZZO = Study(
        "Oppezzo & Schwartz, J Exp Psychol Learn Mem Cogn, 2014",
        "Oppezzo M, Schwartz DL. Give your ideas some legs. J Exp Psychol Learn Mem Cogn. 2014;40(4):1142-1152. doi:10.1037/a0036577",
        "https://doi.org/10.1037/a0036577",
    )
    val BRATMAN = Study(
        "Bratman et al., Landscape and Urban Planning, 2015",
        "Bratman GN, et al. Landscape and Urban Planning. 2015;138:41-50. doi:10.1016/j.landurbplan.2015.02.005",
        "https://doi.org/10.1016/j.landurbplan.2015.02.005",
    )
    val BUFFEY = Study(
        "Buffey et al., Sports Med, 2022",
        "Buffey AJ, et al. Sports Med. 2022;52(8):1765-1787.",
        "",
    )

    const val M2500 = "m2500"
    const val M4000 = "m4000"
    const val M4400 = "m4400"
    const val M5000 = "m5000"
    const val M7000 = "m7000"
    const val M_AGE = "mAge"
    const val M9800 = "m9800"
    const val M8200_AVG = "m8200avg"
    /** Every adult milestone with a study card (the route step_milestone/<id> accepts exactly these). */
    val ADULT_IDS = listOf(M2500, M4000, M4400, M5000, M7000, M_AGE, M9800, M8200_AVG)

    /** The age the leveling-off range changes at (Paluch 2022): 60. The 4,400 row is for women 65 and older (Lee 2019). */
    const val AGE_RANGE_SPLIT = 60
    const val AGE_WOMEN_4400 = 65

    /** A daily milestone row: [id], the step count, and whether it is a teen row (no study card). */
    data class Milestone(val id: String, val steps: Int, val teen: Boolean = false)

    val TEEN_STEPS = listOf(3000, 6000, 9000, 12000)

    /** The step count of the age milestone: 8,000 under 60, 6,000 at 60 and older. Null when the age is not known. */
    fun ageSteps(age: Int?): Int? = when {
        age == null -> null
        age < AGE_RANGE_SPLIT -> 8000
        else -> 6000
    }

    /** The daily milestones this person qualifies for, lowest first. */
    fun ladder(p: Person): List<Milestone> {
        if (p.asTeen) return TEEN_STEPS.map { Milestone("t$it", it, teen = true) }
        val out = mutableListOf(Milestone(M2500, 2500), Milestone(M4000, 4000))
        if (p.female == true && p.age != null && p.age >= AGE_WOMEN_4400) out += Milestone(M4400, 4400)
        out += Milestone(M5000, 5000)
        out += Milestone(M7000, 7000)
        ageSteps(p.age)?.let { out += Milestone(M_AGE, it) }
        out += Milestone(M9800, 9800)
        return out.sortedBy { it.steps }
    }

    /** The highest daily milestone reached at [steps] that this person qualifies for, or null. */
    fun choose(p: Person, steps: Int): Milestone? = ladder(p).lastOrNull { steps >= it.steps }

    fun fmt(n: Int): String = String.format(Locale.US, "%,d", n)

    // ── Messages ────────────────────────────────────────────────────────────────────────────────────────────────

    enum class Kind { MORTALITY, MOOD, BRAIN, BODY, CHEER }

    /** One notification message: [id] is unique ("m4000.mood"), [sentence] follows the title "<n> steps today". */
    data class Message(val id: String, val milestone: Milestone, val kind: Kind, val sentence: String, val study: Study?)

    /** The messages for a milestone, in rotation order (the first is the one from the original contract). */
    fun messages(m: Milestone): List<Message> {
        fun msg(suffix: String, kind: Kind, sentence: String, study: Study?) =
            Message(if (suffix.isEmpty()) m.id else "${m.id}.$suffix", m, kind, sentence, study)
        return when (m.id) {
            M2500 -> listOf(msg("", Kind.MORTALITY, "A 2023 study of 226,000 people found heart-related deaths start falling from about 2,300 steps a day, and each extra 500 steps was linked to 7% fewer.", BANACH))
            M4000 -> listOf(
                msg("", Kind.MORTALITY, "That's about where studies start to see a lower risk of death from any cause. Each extra 1,000 steps was linked to 15% lower risk.", BANACH),
                msg("mood", Kind.MOOD, M4000_MOOD, BIZZOZERO_PERONI),
                msg("brain", Kind.BRAIN, M4000_BRAIN, DEL_POZO_CRUZ),
            )
            M4400 -> listOf(msg("", Kind.MORTALITY, "In a study of women averaging 72 years old, about 4,400 steps a day was linked to 41% lower death rates than about 2,700.", LEE))
            M5000 -> listOf(msg("", Kind.MOOD, M5000_MOOD, BIZZOZERO_PERONI))
            M7000 -> listOf(
                msg("", Kind.MORTALITY, "A 2025 review of 57 studies found people walking about 7,000 a day had a 47% lower risk of early death than people walking 2,000.", DING),
                msg("mood", Kind.MOOD, M7000_MOOD, BIZZOZERO_PERONI),
                msg("body", Kind.BODY, "A 2025 review of 57 studies linked about 7,000 a day to 38% lower dementia risk and 28% fewer falls, compared with 2,000.", DING),
            )
            M_AGE -> listOf(msg("", Kind.MORTALITY, "The range where studies of people your age saw the benefit to lifespan level off.", PALUCH))
            M9800 -> listOf(msg("", Kind.BRAIN, "In a study of 78,000 adults, about 9,800 steps a day was linked to half the risk of dementia.", DEL_POZO_CRUZ))
            else -> listOf(msg("", Kind.CHEER, teenLine(m.steps), null))
        }
    }

    const val M4000_MOOD = "In studies of nearly 100,000 adults, each extra 1,000 steps a day was linked to 9% lower risk of depression."
    const val M4000_BRAIN = "In a study of 78,000 adults, about 3,800 steps a day was linked to 25% lower dementia risk."
    const val M5000_MOOD = "Studies of adults found those walking 5,000 or more a day reported fewer symptoms of depression."
    const val M7000_MOOD = "Across 33 studies, adults walking 7,000 or more a day had a lower risk of depression over time."

    /** What was sent before, for the rotation rules. Days are "yyyy-MM-dd". */
    data class History(
        val lastId: String? = null,
        val lastDay: String? = null,
        val lastMortalityDay: String? = null,
        /** Message id to the last day it was sent. */
        val sentDays: Map<String, String> = emptyMap(),
    )

    /** At most one mortality message in this many days. */
    const val MORTALITY_EVERY_DAYS = 3

    private fun daysBetween(from: String, to: String): Long =
        runCatching { LocalDate.parse(to).toEpochDay() - LocalDate.parse(from).toEpochDay() }.getOrDefault(Long.MAX_VALUE)

    /** May [msg] be sent on [today], after [h]? Never the same message two days running; mortality at most every 3 days. */
    fun allowed(msg: Message, today: String, h: History): Boolean {
        if (h.lastId == msg.id && h.lastDay != null && daysBetween(h.lastDay, today) <= 1) return false
        if (msg.kind == Kind.MORTALITY && h.lastMortalityDay != null && daysBetween(h.lastMortalityDay, today) < MORTALITY_EVERY_DAYS) return false
        return true
    }

    /**
     * Today's one message, or null: nothing if one was already sent today ([History.lastDay]). Otherwise the highest
     * milestone reached that has a message the rotation allows (falling back to a lower milestone reached when every
     * message of the highest is held back), choosing the message sent longest ago (never-sent first).
     */
    fun pick(p: Person, steps: Int, today: String, h: History): Message? {
        if (h.lastDay == today) return null
        for (m in ladder(p).filter { steps >= it.steps }.asReversed()) {
            val ok = messages(m).filter { allowed(it, today, h) }
            if (ok.isEmpty()) continue
            return ok.minByOrNull { h.sentDays[it.id] ?: "" }   // "" (never sent) sorts first; then the oldest day
        }
        return null
    }

    /** [h] after sending [msg] on [today]. */
    fun record(h: History, msg: Message, today: String): History = History(
        lastId = msg.id, lastDay = today,
        lastMortalityDay = if (msg.kind == Kind.MORTALITY) today else h.lastMortalityDay,
        sentDays = h.sentDays + (msg.id to today),
    )

    // ── Copy (US English; Spanish is in assets/i18n/es.json, matched through tr()) ─────────────────────────────────

    /** "<n> steps today" (es "<n> pasos hoy"): the notification's title. */
    fun title(steps: Int): String = "${fmt(steps)} steps today"

    /** The whole notification text exactly as the contract writes it (≤ 180 characters). */
    fun contractBody(msg: Message): String =
        if (msg.milestone.id == M_AGE) "${fmt(msg.milestone.steps)} steps today: the range where studies of people your age saw the benefit to lifespan level off."
        else "${title(msg.milestone.steps)}. ${msg.sentence}"

    /** The notification body: the sentence, then the short reference as the last line. Teens: the encouraging line. */
    fun body(msg: Message): String = msg.study?.let { "${msg.sentence}\n${it.short}" } ?: msg.sentence

    /** Teen Mode: encouraging, with no health figures. The title already says "<n> steps today". */
    fun teenLine(steps: Int): String = when (steps) {
        3000 -> "Great start!"
        6000 -> "Nice walking!"
        9000 -> "Strong day!"
        else -> "What a walk!"
    }

    // ── The weekly average (m8200avg): Sunday evening, once a week at most, adults ───────────────────────────────

    const val WEEKLY_AVG_STEPS = 8200
    const val WEEKLY_TITLE = "You averaged over 8,200 steps a day this week"
    const val WEEKLY_SENTENCE = "In a study of 6,000+ adults tracked for about 4 years, walking more than 8,200 a day was linked to lower risk of obesity, sleep apnea, acid reflux and major depression."
    /** From 6 pm on Sunday (quiet hours start at 10 pm). */
    const val WEEKLY_FROM_HOUR = 18

    /** True when the last 7 days ([week], today included) averaged over 8,200 steps a day. */
    fun weeklyAverageReached(week: List<Int>): Boolean = week.size == 7 && week.sum() > WEEKLY_AVG_STEPS * 7

    /** Send the weekly message now? Adults, Sunday from 6 pm, average reached, and not sent in the last 6 days. */
    fun weeklyDue(p: Person, today: LocalDate, hour: Int, week: List<Int>, lastWeeklyDay: String?): Boolean =
        !p.asTeen && today.dayOfWeek == java.time.DayOfWeek.SUNDAY && hour >= WEEKLY_FROM_HOUR && weeklyAverageReached(week) &&
            (lastWeeklyDay == null || daysBetween(lastWeeklyDay, today.toString()) >= 7)

    fun weeklyBody(): String = "$WEEKLY_SENTENCE\n${MASTER.short}"

    // ── Everyone, Teen Mode included: creativity and nature (non-medical) ───────────────────────────────────────

    const val CREATIVITY = "Good walk. In Stanford experiments, people came up with more creative ideas while walking than sitting, on average about 60% more."
    const val CREATIVITY_MIN_STEPS = 1000

    /** A walk of [walkSteps] in one go earns the creativity line, at most once a week (7 days after the last one). */
    fun creativityDue(walkSteps: Int, today: String, lastDay: String?): Boolean =
        walkSteps >= CREATIVITY_MIN_STEPS && (lastDay == null || daysBetween(lastDay, today) >= 7)

    const val NATURE_TIP = "Walking in nature was found to lower anxiety and rumination (going over the same worries) compared with walking in the city."

    // ── The study card ───────────────────────────────────────────────────────────────────────────────────────────

    const val CARD_HEADING = "What the research found"
    const val READ_THE_STUDY = "Read the study"
    const val FOOTER = "These come from studies of large groups. They show a link, not a promise for you. Talk to your doctor about your own health."
    const val M7000_VERSUS = "Compared with people walking about 2,000 steps a day, people walking about 7,000 had:"
    const val XU_LINE = "Trials also show walking itself can ease symptoms of depression and anxiety."

    /** The m7000 list: only these figures (never cancer incidence, which was not significant). */
    val M7000_FINDINGS = listOf(
        "47% lower risk of early death",
        "38% lower risk of dementia",
        "28% fewer falls",
        "25% lower risk of heart disease",
        "22% fewer depression symptoms",
        "47% lower risk of heart-related death",
        "37% lower risk of cancer death",
    )
    const val M9800_BRISK = "People who spent 30 minutes a day walking briskly (about 112 steps a minute) had 62% lower dementia risk than people who strolled (about 30 steps a minute)."

    /** The leveling-off range (Paluch 2022) for a known age, and the line for an unknown age. */
    fun ageRange(age: Int?): String = when {
        age == null -> "6,000–8,000 if 60 or older, 8,000–10,000 if younger"
        age < AGE_RANGE_SPLIT -> "8,000–10,000"
        else -> "6,000–8,000"
    }

    /** One finding on a card, with the study it comes from; [bullet] for the m7000 list items. */
    data class Finding(val text: String, val study: Study, val bullet: Boolean = false)

    /** What the card lists under "What the research found", in order. Empty for teen milestones (no card). */
    fun findings(id: String, age: Int?): List<Finding> = when (id) {
        M2500 -> listOf(Finding(messages(Milestone(M2500, 2500))[0].sentence, BANACH))
        M4000 -> listOf(
            Finding(messages(Milestone(M4000, 4000))[0].sentence, BANACH),
            Finding(M4000_MOOD, BIZZOZERO_PERONI),
            Finding(M4000_BRAIN, DEL_POZO_CRUZ),
            Finding(XU_LINE, XU),
        )
        M4400 -> listOf(Finding(messages(Milestone(M4400, 4400))[0].sentence, LEE))
        M5000 -> listOf(Finding(M5000_MOOD, BIZZOZERO_PERONI), Finding(XU_LINE, XU))
        M7000 -> listOf(Finding(M7000_VERSUS, DING)) + M7000_FINDINGS.map { Finding(it, DING, bullet = true) } +
            listOf(Finding(M7000_MOOD, BIZZOZERO_PERONI), Finding(XU_LINE, XU))
        M_AGE -> listOf(Finding(ageFinding(age), PALUCH))
        M9800 -> listOf(Finding(messages(Milestone(M9800, 9800))[0].sentence, DEL_POZO_CRUZ), Finding(M9800_BRISK, DEL_POZO_CRUZ))
        M8200_AVG -> listOf(Finding(WEEKLY_SENTENCE, MASTER))
        else -> emptyList()
    }

    fun ageFinding(age: Int?): String = when {
        age == null -> "In studies of adults, the benefit to lifespan leveled off at about 6,000–8,000 steps a day for people 60 or older, and 8,000–10,000 for younger people."
        age < AGE_RANGE_SPLIT -> "In studies of people your age, the benefit to lifespan leveled off at about 8,000–10,000 steps a day."
        else -> "In studies of people your age, the benefit to lifespan leveled off at about 6,000–8,000 steps a day."
    }

    /** The studies cited on a card, each once, in order. */
    fun cardStudies(id: String, age: Int?): List<Study> = findings(id, age).map { it.study }.distinct()

    /** The card title: "<n> steps" ("Over 8,200 steps a day" for the weekly average). */
    fun cardTitle(id: String, age: Int?): String = when (id) {
        M8200_AVG -> "Over 8,200 steps a day"
        M_AGE -> if (age == null) ageRange(null) else "${fmt(ageSteps(age)!!)} steps"
        else -> stepsOf(id)?.let { "${fmt(it)} steps" } ?: ""
    }

    private fun stepsOf(id: String): Int? = when (id) {
        M2500 -> 2500; M4000 -> 4000; M4400 -> 4400; M5000 -> 5000; M7000 -> 7000; M9800 -> 9800; else -> null
    }

    // ── The ladder (Fitness tab) ────────────────────────────────────────────────────────────────────────────────

    const val LADDER_TITLE = "Step milestones"
    const val LADDER_NOTE = "From studies of large groups. Tap a row to see the research."
    const val LADDER_NOTE_TEEN = "Milestones for today. Every step counts."
    const val TURN_OFF = "Turn off milestones"
    const val WEEKLY_ROW = "Over 8,200 a day this week"

    fun rowLabel(m: Milestone): String = "${fmt(m.steps)} steps"

    fun ageRowNote(age: Int?): String = if (age == null) "Where the benefit leveled off: ${ageRange(null)}"
        else "Where the benefit leveled off for your age: ${ageRange(age)}"

    // ── Walk after meals (optional tip, off by default) ──────────────────────────────────────────────────────────

    const val MEAL_TIP = "A short walk after eating, even 2 to 5 minutes, was shown to lower blood sugar and insulin compared with sitting."
    const val MEAL_TITLE = "Walk after meals"
}
