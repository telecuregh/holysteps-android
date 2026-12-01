package com.holysteps.app.data

/**
 * New parents: mood after a baby arrives, for mothers, for fathers and partners, and for the family and friends
 * caring for them.
 *
 * The private self-check uses the PHQ-9 (depression) and GAD-2 (anxiety) questionnaires, which are free to use
 * and are what many US clinics use after a birth. It never diagnoses: it says how the answers compare with the
 * usual cut-offs and when to talk to a doctor, and any answer above "not at all" on the self-harm question
 * shows crisis help straight away. Nothing leaves the phone.
 */
object Postpartum {

    enum class Role(val label: String, val emoji: String, val tab: String) {
        MOM("I just had a baby", "🤱", "For mom"),
        PARTNER("My partner just had a baby", "👨‍🍼", "For dad & partners"),
        SUPPORTER("I'm helping a new family", "🤝", "For family & friends"),
    }

    // ── The self-check (PHQ-9 + GAD-2, "over the last 2 weeks") ───────────────────────────────────────────────
    val ANSWERS = listOf("Not at all", "Several days", "More than half the days", "Nearly every day")

    val PHQ9 = listOf(
        "Little interest or pleasure in doing things",
        "Feeling down, depressed, or hopeless",
        "Trouble falling or staying asleep, or sleeping too much",
        "Feeling tired or having little energy",
        "Poor appetite or overeating",
        "Feeling bad about yourself, or that you are a failure or have let yourself or your family down",
        "Trouble concentrating on things, such as reading or watching television",
        "Moving or speaking so slowly that other people could have noticed, or the opposite: being so fidgety or restless that you have been moving around a lot more than usual",
        "Thoughts that you would be better off dead, or of hurting yourself in some way",
    )
    val GAD2 = listOf(
        "Feeling nervous, anxious, or on edge",
        "Not being able to stop or control worrying",
    )

    /** Shown with the sleep and energy questions: newborn nights wake everyone, so the question is about the rest. */
    const val SLEEP_NOTE = "With a newborn, count trouble sleeping even when the baby is asleep, or feeling drained in a way rest doesn't fix."

    data class Check(val date: String, val role: Role, val phq: List<Int>, val gad: List<Int>) {
        val depression: Int get() = phq.sum()
        val anxiety: Int get() = gad.sum()
        val selfHarm: Boolean get() = (phq.getOrNull(8) ?: 0) > 0
    }

    enum class Level(val label: String) {
        MINIMAL("Few signs of depression"),
        MILD("Mild signs"),
        MODERATE("Moderate signs"),
        MOD_SEVERE("Moderately severe signs"),
        SEVERE("Severe signs"),
    }

    /** Standard PHQ-9 bands: 0–4, 5–9, 10–14, 15–19, 20–27. */
    fun level(score: Int): Level = when {
        score >= 20 -> Level.SEVERE
        score >= 15 -> Level.MOD_SEVERE
        score >= 10 -> Level.MODERATE
        score >= 5 -> Level.MILD
        else -> Level.MINIMAL
    }

    enum class Urgency { CRISIS, TODAY, THIS_WEEK, WATCH, OK }

    data class Result(val urgency: Urgency, val level: Level, val anxious: Boolean, val headline: String, val advice: List<String>)

    fun valid(phq: List<Int>, gad: List<Int>): Boolean =
        phq.size == PHQ9.size && gad.size == GAD2.size && (phq + gad).all { it in 0..3 }

    fun result(c: Check): Result {
        val lvl = level(c.depression)
        val anxious = c.anxiety >= 3
        val who = if (c.role == Role.PARTNER) "Fathers and partners get postpartum depression too, about 1 in 10. " else ""
        return when {
            c.selfHarm -> Result(
                Urgency.CRISIS, lvl, anxious,
                "Please reach out right now",
                listOf(
                    "You said you've had thoughts of being better off dead or of hurting yourself. You deserve help today, and it works.",
                    "Call or text 988, or call or text 1-833-TLC-MAMA (1-833-852-6262). Both are free and open 24/7.",
                    "If you might act on these thoughts, or you're worried about the baby's safety, call 911 or go to the nearest emergency room.",
                    "Tell someone near you now, and ask them to stay with you.",
                )
            )
            c.depression >= 20 -> Result(
                Urgency.TODAY, lvl, anxious,
                "Talk to a doctor today",
                listOf(
                    "${who}Your answers are in the range where treatment usually makes a big difference, and you shouldn't have to carry this alone.",
                    "Call your doctor, midwife or OB today, or your baby's pediatrician if that's easier. Say: \"I think I have postpartum depression.\"",
                    "You can call or text 1-833-TLC-MAMA (1-833-852-6262) any time to talk it through first.",
                )
            )
            c.depression >= 10 -> Result(
                Urgency.THIS_WEEK, lvl, anxious,
                "Worth talking to a doctor this week",
                listOf(
                    "${who}Scores of 10 or more are where doctors usually look closer. It's common after a birth, it isn't a failure, and it's very treatable.",
                    "Book a visit with your doctor, midwife or OB this week and show them this check.",
                    "Postpartum Support International (1-800-944-4773) can connect you with free support groups and specialists near you.",
                )
            )
            anxious -> Result(
                Urgency.THIS_WEEK, lvl, true,
                "Anxiety is showing up",
                listOf(
                    "Constant worry, racing thoughts or feeling on edge after a baby is common, and it's treatable just like depression.",
                    "Mention it at your next checkup, or sooner if it's getting in the way of sleep, eating or enjoying your baby.",
                    "Postpartum Support International (1-800-944-4773) has free online groups for anxious new parents.",
                )
            )
            c.depression >= 5 -> Result(
                Urgency.WATCH, lvl, false,
                "Some signs to keep an eye on",
                listOf(
                    "Mild low mood is common in the first weeks (the \"baby blues\"). If it lasts past two weeks or gets heavier, talk to your doctor.",
                    "Protect one longer stretch of sleep, eat something with protein, get outside for a short walk, and tell one person how you're really doing.",
                    "Check in again in a week or two.",
                )
            )
            else -> Result(
                Urgency.OK, lvl, false,
                "You're doing okay right now",
                listOf(
                    "Few signs of depression or anxiety in the last two weeks. Keep looking after yourself, and check in again in two weeks; postpartum depression can start any time in the first year.",
                )
            )
        }
    }

    /** Suggests a new check two weeks after the last one. */
    fun dueForCheck(checks: List<Check>, role: Role, today: String): Boolean {
        val last = checks.filter { it.role == role }.maxByOrNull { it.date } ?: return true
        return SeasonDates.daysBetween(last.date, today) >= 14
    }

    // ── Storage: "date~ROLE~012301230~01" joined by "|" (kept on the phone only) ─────────────────────────────
    fun serialize(checks: List<Check>): String =
        checks.sortedWith(compareBy({ it.date }, { it.role.ordinal })).distinctBy { it.date to it.role }.takeLast(200)
            .joinToString("|") { "${it.date}~${it.role.name}~${it.phq.joinToString("")}~${it.gad.joinToString("")}" }

    fun parse(raw: String?): List<Check> = (raw ?: "").split("|").mapNotNull { item ->
        val p = item.split("~")
        if (p.size != 4 || p[0].length != 10) return@mapNotNull null
        val role = runCatching { Role.valueOf(p[1]) }.getOrNull() ?: return@mapNotNull null
        val phq = p[2].map { it.digitToIntOrNull() ?: return@mapNotNull null }
        val gad = p[3].map { it.digitToIntOrNull() ?: return@mapNotNull null }
        if (!valid(phq, gad)) null else Check(p[0], role, phq, gad)
    }.sortedBy { it.date }

    // ── What's normal and what isn't ─────────────────────────────────────────────────────────────────────────
    data class Condition(val title: String, val emoji: String, val body: String)

    val CONDITIONS = listOf(
        Condition("Baby blues", "🌧️",
            "Up to 4 in 5 new mothers have tearful, moody, overwhelmed days in the first two weeks. It passes on its own with rest and support. If it lasts longer than two weeks, or gets heavier, it may be postpartum depression."),
        Condition("Postpartum depression", "🌫️",
            "About 1 in 7 mothers, any time in the first year. Sadness or emptiness most days, losing interest, feeling like a bad parent, pulling away, trouble bonding, or feeling numb. It's a medical condition, not weakness or a lack of faith, and therapy, support and sometimes medicine treat it well."),
        Condition("Postpartum anxiety and OCD", "🌀",
            "Racing thoughts, constant worry, dread, panic, or unwanted scary thoughts about the baby being hurt, with checking and avoiding. Having these thoughts doesn't mean you want them to happen. It's common and very treatable."),
        Condition("Depression in fathers and partners", "🧱",
            "About 1 in 10 new fathers, often 3 to 6 months after the birth, and more likely when the mother is depressed. It often looks like anger or irritability, working longer, withdrawing, drinking more, or numbness rather than sadness."),
        Condition("Postpartum psychosis: an emergency", "🚨",
            "Rare (1 or 2 in 1,000 births), usually in the first weeks. Confusion, seeing or hearing things that aren't there, paranoid or strange beliefs, not sleeping for days without feeling tired, or very fast mood swings. Call 911 or go to the emergency room. Don't leave her alone with the baby. It's treatable, and recovery is the rule."),
    )

    // ── Tips for each person ─────────────────────────────────────────────────────────────────────────────────
    val MOM_TIPS = listOf(
        "Sleep is treatment. Hand off one night feed (pumped milk or formula is fine) so you get one 4 to 5 hour stretch.",
        "Eat every few hours: keep easy food where you feed the baby, like nuts, cheese, yogurt, fruit and a water bottle.",
        "Get daylight. A 10-minute walk with the stroller counts, and it's on your step plan.",
        "Say yes to help, and be specific: \"Can you bring dinner Tuesday?\" or \"Can you hold her while I shower?\"",
        "Lower the bar. A fed baby and a rested mom matter more than a clean house or thank-you notes.",
        "Tell one person the truth about how you feel. Saying it out loud takes away some of its power.",
        "Bring it up at your checkups. Your OB, midwife and your baby's pediatrician all screen new mothers and want to hear it.",
        "Limit the scroll. Other people's highlight reels aren't real life with a newborn.",
    )
    val PARTNER_TIPS = listOf(
        "Know her warning signs: crying most days after two weeks, not sleeping when she could, saying she's a bad mother, pulling away from the baby or from you.",
        "Take a night shift. Protecting one long stretch of her sleep is the most useful thing you can do.",
        "Do the work without being asked: dishes, laundry, diapers, bottles, meals.",
        "Be the gatekeeper. Keep visitors short, and send home anyone who stays too long or brings advice instead of help.",
        "Go with her to appointments, and if she's struggling, help her make the call.",
        "Look after yourself too. Fathers get postpartum depression; irritability, anger, working late, drinking more or numbness are signs.",
        "Bond with the baby your way: skin to skin, bath time, walks and the late-night feed.",
        "Talk to another dad, a friend or your pastor. You don't have to be the strong one alone.",
    )
    val SUPPORTER_TIPS = listOf(
        "Bring food, not just visits. Set up a meal train with your church, small group or friends.",
        "Offer something specific: \"I'll come Thursday 2 to 5 so you can nap\" beats \"Let me know if you need anything.\"",
        "Hold the baby so she can shower, sleep or eat, and then leave when you said you would.",
        "Do one chore every time you visit: dishes, a load of laundry, taking out the trash.",
        "Listen more than you advise. \"That sounds really hard\" helps more than \"In my day…\"",
        "Ask the dad or partner how he's doing too, and offer him a break.",
        "Keep checking in after the first month, when the meals stop and the visits slow down. Postpartum depression often shows up later.",
        "If you see warning signs, say it gently: \"You don't seem like yourself. Can I help you call your doctor?\"",
    )
    val HOW_TO_ASK = listOf(
        "\"How are you really doing, not the baby, you?\"",
        "\"What's been the hardest part this week?\"",
        "\"Have you been able to sleep when you get the chance?\"",
        "\"Have you had any scary or dark thoughts?\" Asking doesn't put the idea in someone's head; it lets them answer honestly.",
    )
    /**
     * CDC's urgent maternal warning signs after birth (Hear Her), for up to a year: most pregnancy-related deaths in the
     * US happen in the weeks and months after delivery, and these are the signs that come first.
     */
    val BODY_WARNING_SIGNS = listOf(
        "Heavy bleeding that soaks through one or more pads in an hour, clots bigger than an egg, or foul-smelling discharge",
        "A headache that won't go away or gets worse, dizziness or fainting, or vision changes",
        "A fever of 100.4°F or higher",
        "Trouble breathing, chest pain, or a fast or irregular heartbeat: call 911",
        "Swelling, redness, pain or warmth in one leg or arm",
        "Extreme swelling of your hands or face",
        "Severe belly pain that doesn't go away, or severe nausea and vomiting",
        "Overwhelming tiredness, or thoughts of harming yourself or your baby",
        "These can happen up to a year after birth. Get care right away and say \"I had a baby in the last year.\"",
    )

    val WARNING_SIGNS = listOf(
        "Sad, empty or crying most days for more than two weeks",
        "Can't sleep even when the baby sleeps, or sleeps all the time",
        "Says she's a bad mother, or that the family would be better off without her",
        "Pulls away from the baby, family or friends",
        "Constant worry, panic, or scary thoughts she can't shake",
        "Talks about hurting herself or the baby: get help now, call 988 or 911",
    )

    // ── Faith (shown in faith mode) ──────────────────────────────────────────────────────────────────────────
    data class Verse(val text: String, val ref: String)

    val VERSES = mapOf(
        Role.MOM to Verse("He will feed his flock like a shepherd. He will gather the lambs in his arm, and carry them in his bosom. He will gently lead those who have their young.", "Isaiah 40:11"),
        Role.PARTNER to Verse("Come to me, all you who labor and are heavily burdened, and I will give you rest.", "Matthew 11:28"),
        Role.SUPPORTER to Verse("Bear one another’s burdens, and so fulfill the law of Christ.", "Galatians 6:2"),
    )
    val COMFORT = Verse("The LORD is near to those who have a broken heart, and saves those who have a crushed spirit.", "Psalm 34:18")

    val PRAYERS = mapOf(
        Role.MOM to "Lord, I'm tired in ways I didn't know were possible. Hold me the way I hold this baby. When I feel like I'm failing, remind me that you are gentle with those who have their young. Give me rest, give me people who help, and give me the courage to ask for it. Amen.",
        Role.PARTNER to "Lord, help me carry this season well. Give me patience in the night, eyes to see when my partner is struggling, and the humility to ask for help when I am too. Make our home a place of rest. Amen.",
        Role.SUPPORTER to "Lord, show me how to love this new family in practical ways. Let me bring help, not advice, and notice what they need before they have to ask. Watch over them in the long nights. Amen.",
    )
    const val FAITH_NOTE = "Struggling after a baby isn't a lack of faith. Prayer and good medical care work together: seeing a doctor or counselor is one way God answers."

    // ── US help (checked against the official sites) ─────────────────────────────────────────────────────────
    val HELP = listOf(
        FreedomHelpline("National Maternal Mental Health Hotline",
            "1-833-TLC-MAMA (1-833-852-6262). Free, confidential, 24/7 for pregnant and new moms and their families. English, Spanish and 60 more languages.",
            call = "18338526262", text = "18338526262", web = "https://mchb.hrsa.gov/national-maternal-mental-health-hotline"),
        FreedomHelpline("Postpartum Support International",
            "1-800-944-4773. Information, support and local specialists for moms, dads and partners, plus free online support groups. Not a crisis line.",
            call = "18009444773", text = "18009444773", web = "https://www.postpartum.net"),
        HELP_CRISIS,
        HELP_DOMESTIC_VIOLENCE,
    )
    const val EMERGENCY = "If you or your baby are in danger, or someone shows signs of postpartum psychosis, call 911 or go to the nearest emergency room."
}
