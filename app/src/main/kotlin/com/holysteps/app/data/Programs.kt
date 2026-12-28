package com.holysteps.app.data

// ════════════════════════════════════════════════════════════════════════════
// Faith + fitness programs: a few weeks of short workouts, each day with a
// passage to read and one line to carry, and a prayer for the week.
// Scripture is given as references only (the Bible screen opens the text).
// Wellness users get the same workouts with a plain daily thought instead.
// The first FREE_DAYS days of every program are free; the rest need a plan.
// ════════════════════════════════════════════════════════════════════════════

data class ProgramDay(val ref: String, val line: String)

data class ProgramWeek(
    val theme: String,
    val wellnessTheme: String,
    val prayer: String,
    val days: List<ProgramDay>,   // 7 per week; day 7 is the rest walk
)

enum class ProgramKind { GENERAL, STRENGTH, POSTPARTUM, MIDLIFE }

data class Program(
    val id: String,
    val emoji: String,
    val title: String,
    val wellnessTitle: String,
    val blurb: String,
    val wellnessBlurb: String,
    val kind: ProgramKind,
    val minutes: String,
    val note: String? = null,
    val weeks: List<ProgramWeek>,
) {
    val dayCount get() = weeks.sumOf { it.days.size }
    fun titleFor(faith: Boolean) = if (faith) title else wellnessTitle
    /** Praying hands only with faith on (Faith in Fitness = Full in Fitness); the neutral twin shows steps. */
    fun emojiFor(faith: Boolean) = if (faith || emoji != "🙏") emoji else "👣"
    fun blurbFor(faith: Boolean) = if (faith) blurb else wellnessBlurb
    fun week(day: Int) = weeks[((day - 1) / 7).coerceIn(0, weeks.size - 1)]
    fun dayInfo(day: Int): ProgramDay = week(day).days[((day - 1) % 7).coerceIn(0, 6)]
    fun isRest(day: Int) = day % 7 == 0
}

/** One step of a workout: a move for [seconds], or a rest. */
data class ProgramStep(val move: String, val seconds: Int, val rest: Boolean = false, val round: Int = 0, val rounds: Int = 0)

object Programs {
    const val FREE_DAYS = 3
    private const val PHOTO_BASE = "https://holysteps.org/holysteps/trainers"

    // Remaining woman_3d assets duplicate the men's files. Never fetch those URLs, even from cache.
    private val amara = setOf("BOX_JUMP", "BROAD_JUMP", "CURTSY_LUNGE", "DEADLIFT", "GALLOP", "HOP_LEFT", "HOP_RIGHT", "JOG", "JUMP", "JUMP_JACK", "LATERAL_JUMP", "LUNGE_LEFT", "LUNGE_RIGHT", "MARCH", "ROMANIAN_DEADLIFT", "RUN", "SIDE_LUNGE_LEFT", "SIDE_LUNGE_RIGHT", "SKIP", "SPRINT", "SQUAT", "SQUAT_JUMP", "STAR_JUMP", "STEP_UP", "SUMO_SQUAT", "TUCK_JUMP", "WALK")
    private val stills = setOf("BEAR_CRAWL", "BICYCLE_CRUNCH", "BIRD_DOG", "BURPEE_DOWN", "BURPEE_UP", "BUTT_KICK", "CALF_RAISE", "CHIN_UP", "CRUNCH", "DEAD_BUG", "DIAMOND_PUSH_UP", "DIPS", "FLUTTER_KICK", "GLUTE_BRIDGE", "HIGH_KNEES", "HIP_THRUST", "HOLLOW_BODY", "INCHWORM", "LATERAL_SHUFFLE", "LEG_RAISE", "MOUNTAIN_CLIMBER", "PIKE_PUSH_UP", "PLANK", "PULL_UP", "PUSH_UP", "PUSH_UP_DOWN", "RUSSIAN_TWIST", "SIDE_PLANK_LEFT", "SIDE_PLANK_RIGHT", "SIT_UP", "SKATER", "STAND", "STRETCH", "SUPERMAN", "WALL_SIT", "WIDE_PUSH_UP")
    // With no preference use both coaches across the workout, always matching the exercise.
    private val otherRecorded = setOf("ARM_CIRCLES", "BELLY_BREATH", "CHILDS_POSE", "FARMER_CARRY", "FORWARD_FOLD", "HIP_CIRCLES", "HUNDRED", "INCLINE_PUSH_UP", "LOW_LUNGE", "NECK_ROLLS", "ROW", "SHOULDER_TAPS", "SIDE_LYING_LEG_LIFT", "SINGLE_LEG_STRETCH", "SIT_TO_STAND", "SUPPORTED_SQUAT", "SWIMMING", "TORSO_TWIST", "WORLDS_GREATEST")
    private val malePosters = setOf("BURPEE_UP", "CHIN_UP", "CRUNCH", "FLUTTER_KICK", "HOLLOW_BODY", "LEG_RAISE", "PULL_UP", "SIT_UP")
    fun photo(move: String, gender: UserGender): String? {
        val folder = when (gender) {
            UserGender.MALE -> if (move in malePosters) "man_b" else "man_3d"
            UserGender.FEMALE -> when (move) {
                in amara -> "woman_3d"
                in stills -> "woman_a"
                else -> return null
            }
            UserGender.UNSET -> when {
                move in amara -> "woman_3d"
                move in malePosters -> "woman_a"
                move in otherRecorded || move in stills -> "man_3d"
                else -> return null
            }
        }
        return "$PHOTO_BASE/$folder/$move.jpg"
    }

    fun loop(photo: String?): String? = photo?.takeIf { "/woman_3d/" in it || "/man_3d/" in it }
        ?.takeUnless { it.endsWith("/PUSH_UP_DOWN.jpg") }?.substringBeforeLast('.')?.plus(".mp4")

    fun moveName(move: String): String = MOVE_NAMES[move] ?: move.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

    private val MOVE_NAMES = mapOf(
        "MARCH" to "March in place", "WALK" to "Walk", "SQUAT" to "Squat", "SUMO_SQUAT" to "Sumo squat",
        "LUNGE_LEFT" to "Lunge, left leg", "LUNGE_RIGHT" to "Lunge, right leg", "SIDE_LUNGE_LEFT" to "Side lunge, left",
        "SIDE_LUNGE_RIGHT" to "Side lunge, right", "CURTSY_LUNGE" to "Curtsy lunge", "DEADLIFT" to "Deadlift",
        "ROMANIAN_DEADLIFT" to "Romanian deadlift", "GLUTE_BRIDGE" to "Glute bridge", "HIP_THRUST" to "Hip thrust",
        "CALF_RAISE" to "Calf raise", "STEP_UP" to "Step-up", "WALL_SIT" to "Wall sit", "PUSH_UP" to "Push-up",
        "WIDE_PUSH_UP" to "Wide push-up", "DIAMOND_PUSH_UP" to "Diamond push-up", "PIKE_PUSH_UP" to "Pike push-up",
        "DIPS" to "Dips", "PLANK" to "Plank", "SIDE_PLANK_LEFT" to "Side plank, left", "SIDE_PLANK_RIGHT" to "Side plank, right",
        "MOUNTAIN_CLIMBER" to "Mountain climber", "BURPEE_DOWN" to "Burpee", "BIRD_DOG" to "Bird dog", "DEAD_BUG" to "Dead bug",
        "SUPERMAN" to "Superman", "JUMP_JACK" to "Jumping jacks", "HIGH_KNEES" to "High knees", "BUTT_KICK" to "Butt kicks",
        "SKATER" to "Skater", "INCHWORM" to "Inchworm", "BEAR_CRAWL" to "Bear crawl", "STRETCH" to "Stretch", "SQUAT_JUMP" to "Squat jump",
        "RUSSIAN_TWIST" to "Russian twist", "BICYCLE_CRUNCH" to "Bicycle crunch", "LATERAL_SHUFFLE" to "Side shuffle",
    )

    // Moves per program kind and week (index 0 = week 1). Postpartum leaves out crunch-type and jumping moves.
    private val CIRCUITS: Map<ProgramKind, List<List<String>>> = mapOf(
        ProgramKind.GENERAL to listOf(
            listOf("SQUAT", "MARCH", "GLUTE_BRIDGE", "BIRD_DOG", "CALF_RAISE"),
            listOf("SQUAT", "JUMP_JACK", "LUNGE_LEFT", "LUNGE_RIGHT", "PLANK"),
            listOf("SUMO_SQUAT", "HIGH_KNEES", "PUSH_UP", "GLUTE_BRIDGE", "MOUNTAIN_CLIMBER", "DEAD_BUG"),
        ),
        ProgramKind.STRENGTH to listOf(
            listOf("SQUAT", "PUSH_UP", "GLUTE_BRIDGE", "BIRD_DOG", "PLANK"),
            listOf("LUNGE_LEFT", "LUNGE_RIGHT", "WIDE_PUSH_UP", "ROMANIAN_DEADLIFT", "SIDE_PLANK_LEFT", "SIDE_PLANK_RIGHT"),
            listOf("SQUAT_JUMP", "PUSH_UP", "HIP_THRUST", "DIPS", "MOUNTAIN_CLIMBER", "SUPERMAN"),
            listOf("BURPEE_DOWN", "DIAMOND_PUSH_UP", "CURTSY_LUNGE", "PIKE_PUSH_UP", "BEAR_CRAWL", "PLANK"),
        ),
        ProgramKind.POSTPARTUM to listOf(
            listOf("MARCH", "GLUTE_BRIDGE", "BIRD_DOG", "CALF_RAISE", "STRETCH"),
            listOf("MARCH", "SQUAT", "GLUTE_BRIDGE", "DEAD_BUG", "BIRD_DOG"),
        ),
        ProgramKind.MIDLIFE to listOf(
            listOf("SQUAT", "CALF_RAISE", "GLUTE_BRIDGE", "WALL_SIT", "BIRD_DOG"),
            listOf("STEP_UP", "DEADLIFT", "PUSH_UP", "SIDE_LUNGE_LEFT", "SIDE_LUNGE_RIGHT", "PLANK"),
            listOf("SUMO_SQUAT", "ROMANIAN_DEADLIFT", "WIDE_PUSH_UP", "CURTSY_LUNGE", "HIP_THRUST", "SUPERMAN"),
        ),
    )

    /** The workout for one day: warm-up, the week's circuit (more rounds and longer work as the weeks go), cool-down. */
    /** How today's workout is tuned to the person's body today. */
    enum class Tune { NORMAL, LIGHTER, STRONGER }

    /** Jumping and very hard moves are swapped for gentler ones on a lighter day. */
    private val GENTLER = mapOf(
        "JUMP_JACK" to "MARCH", "HIGH_KNEES" to "MARCH", "SQUAT_JUMP" to "SQUAT", "BURPEE_DOWN" to "SQUAT",
        "MOUNTAIN_CLIMBER" to "BIRD_DOG", "BEAR_CRAWL" to "BIRD_DOG", "DIAMOND_PUSH_UP" to "PUSH_UP", "PIKE_PUSH_UP" to "PUSH_UP",
        "SKATER" to "SIDE_LUNGE_LEFT",
    )

    /**
     * Today's tune: lighter during a period, in the days before one, or when the app suggests taking it easy.
     * Never harder because of the cycle phase (no reliable evidence for it). Postpartum programs never go stronger.
     */
    fun tuneFor(kind: ProgramKind, tracksCycle: Boolean, phase: CyclePhase, premenstrual: Boolean, takeEasy: Boolean): Pair<Tune, String?> = when {
        takeEasy -> Tune.LIGHTER to "Lighter today: your last few days look rough, so go easy."
        tracksCycle && phase == CyclePhase.MENSTRUAL -> Tune.LIGHTER to "Lighter today for your period. Move gently and stop if it hurts."
        tracksCycle && premenstrual -> Tune.LIGHTER to "Lighter today, since your period is due soon and energy can dip. Go by how you feel."
        // No harder workout by cycle phase: studies find at most a trivial difference across the cycle, so
        // individual feel wins over a general rule (McNulty et al., Sports Med 2020).
        tracksCycle && kind != ProgramKind.POSTPARTUM && (phase == CyclePhase.FOLLICULAR || phase == CyclePhase.OVULATION) ->
            Tune.NORMAL to "Some women feel stronger at this point in their cycle and others don't. Go by how you feel today."
        else -> Tune.NORMAL to null
    }

    /** Jumping moves (high impact). */
    private val JUMPS = setOf("JUMP_JACK", "HIGH_KNEES", "SQUAT_JUMP", "BURPEE_DOWN", "SKATER")

    /** Whether [day]'s circuit has a jumping move. */
    fun hasJumps(p: Program, day: Int): Boolean {
        if (p.isRest(day)) return false
        val circuits = CIRCUITS.getValue(p.kind)
        return circuits[((day - 1) / 7).coerceIn(0, circuits.size - 1)].any { it in JUMPS }
    }

    /**
     * Safety on top of [tuneFor], by age and pregnancy (CDC/WHO 2020 for older adults; ACOG for pregnancy): pregnancy
     * and 65+ always get the lighter version, which swaps every jump and very hard move for a low-impact one; from 50 a
     * day with jumping moves does too. (The lighter version is the one the coach's recorded cues already cover.)
     */
    fun safeTune(base: Pair<Tune, String?>, p: Program, day: Int, age: Int?, pregnancyWeek: Int?): Pair<Tune, String?> = when {
        pregnancyWeek != null -> Tune.LIGHTER to
            if (pregnancyWeek > PREGNANCY_SUPINE_AFTER_WEEK) "Pregnant: the lighter, no-jump version. Do floor moves on your side or on hands and knees, not flat on your back, and stop if anything feels wrong."
            else "Pregnant: the lighter, no-jump version. Keep to a pace where you can still talk, and stop if anything feels wrong."
        (age ?: 0) >= 65 -> Tune.LIGHTER to "The low-impact version for 65 and over: no jumping. Hold a counter or chair for balance if you need to."
        (age ?: 0) >= 50 && base.first != Tune.LIGHTER && hasJumps(p, day) -> Tune.LIGHTER to "Over 50: jumping moves are swapped for low-impact ones today."
        else -> base
    }

    fun workout(p: Program, day: Int, tune: Tune = Tune.NORMAL): List<ProgramStep> {
        if (p.isRest(day)) return listOf(ProgramStep("WALK", if (tune == Tune.LIGHTER) 15 * 60 else 20 * 60), ProgramStep("STRETCH", 120))
        val weekIdx = (day - 1) / 7
        val circuits = CIRCUITS.getValue(p.kind)
        val base = circuits[weekIdx.coerceAtMost(circuits.size - 1)]
        val moves = if (tune == Tune.LIGHTER) base.map { GENTLER[it] ?: it }.distinct() else base
        val gentle = p.kind == ProgramKind.POSTPARTUM
        val baseWork = if (gentle) 30 + weekIdx * 5 else 30 + weekIdx * 5 + ((day - 1) % 7) / 3 * 5
        val work = when (tune) { Tune.LIGHTER -> (baseWork - 10).coerceAtLeast(20); Tune.STRONGER -> baseWork + 5; Tune.NORMAL -> baseWork }
        val baseRest = if (gentle) 30 else (20 - weekIdx * 2).coerceAtLeast(12)
        val rest = if (tune == Tune.LIGHTER) baseRest + 10 else baseRest
        val baseRounds = if (gentle) 2 else (2 + weekIdx / 2).coerceAtMost(3)
        val rounds = if (tune == Tune.LIGHTER) (baseRounds - 1).coerceAtLeast(1) else baseRounds
        val out = mutableListOf(ProgramStep("MARCH", 60), ProgramStep("STRETCH", 45))
        for (r in 1..rounds) {
            moves.forEachIndexed { i, m ->
                out += ProgramStep(m, if (m == "STRETCH") 45 else work, round = r, rounds = rounds)
                if (!(r == rounds && i == moves.lastIndex)) out += ProgramStep(moves.getOrElse(i + 1) { moves[0] }, rest, rest = true, round = r, rounds = rounds)
            }
        }
        out += ProgramStep("WALK", 120)
        out += ProgramStep("STRETCH", 60)
        return out
    }

    fun minutesOf(steps: List<ProgramStep>) = ((steps.sumOf { it.seconds } + 30) / 60).coerceAtLeast(1)

    // Progress is stored as "id:day" keys.
    fun doneDays(p: Program, done: Set<String>): Int = (1..p.dayCount).count { "${p.id}:$it" in done }
    fun nextDay(p: Program, done: Set<String>): Int = (1..p.dayCount).firstOrNull { "${p.id}:$it" !in done } ?: (p.dayCount + 1)
    fun finished(p: Program, done: Set<String>) = nextDay(p, done) > p.dayCount

    fun byId(id: String) = ALL.firstOrNull { it.id == id }

    private fun w(theme: String, wellness: String, prayer: String, vararg d: Pair<String, String>) =
        ProgramWeek(theme, wellness, prayer, d.map { ProgramDay(it.first, it.second) })

    /** The programs to offer: men don't see the postpartum or menopause programs, which are written for women. */
    fun forGender(g: UserGender): List<Program> =
        if (g == UserGender.MALE) ALL.filter { it.kind != ProgramKind.POSTPARTUM && it.kind != ProgramKind.MIDLIFE } else ALL

    val ALL: List<Program> = listOf(
        Program(
            id = "walk_pray_21", emoji = "🙏", kind = ProgramKind.GENERAL, minutes = "15–25 min",
            title = "21 Days of Walk & Pray", wellnessTitle = "21 Days of Move & Breathe",
            blurb = "Short workouts for any level, a passage each day and a prayer for each week. A gentle way to build a habit with God.",
            wellnessBlurb = "Short workouts for any level and one thought a day. A gentle way to build a habit that lasts.",
            weeks = listOf(
                w("Begin", "Begin", "Lord, I give You this body and these three weeks. Meet me in every step.",
                    "Psalm 139:13-14" to "You were made with care. Move today with thanks.",
                    "Isaiah 40:31" to "Strength comes to those who wait on the Lord.",
                    "Matthew 11:28-30" to "Bring Him what is heavy. His yoke is light.",
                    "Lamentations 3:22-23" to "New mercies this morning. Start again, gently.",
                    "Philippians 4:13" to "Not by your own strength alone.",
                    "Psalm 23:1-3" to "He leads you beside still waters. Slow down and breathe.",
                    "Psalm 46:10" to "Rest walk: be still and know that He is God."),
                w("Keep going", "Keep going", "Father, when I want to stop, remind me why I started. Keep me faithful in small things.",
                    "Galatians 6:9" to "Do not grow weary. The harvest comes in time.",
                    "Hebrews 12:1-2" to "Run with endurance, eyes on Jesus.",
                    "1 Corinthians 9:24-27" to "Train with purpose, not just effort.",
                    "Joshua 1:9" to "Be strong and courageous. He is with you.",
                    "Romans 5:3-5" to "Endurance grows character, and character grows hope.",
                    "Proverbs 3:5-6" to "Trust Him with the path you can't see yet.",
                    "Psalm 121" to "Rest walk: your help comes from the Lord."),
                w("Finish strong", "Finish strong", "Jesus, thank You for every day of this. Let what I built here last long after it ends.",
                    "2 Timothy 4:7" to "Finish the race you started.",
                    "1 Corinthians 6:19-20" to "Your body is a temple. Honor Him with it.",
                    "Colossians 3:23" to "Work at it with all your heart, as for the Lord.",
                    "3 John 1:2" to "He cares that you are well, body and soul.",
                    "Psalm 18:32-33" to "He makes your feet steady on high places.",
                    "Philippians 1:6" to "He who began a good work will finish it.",
                    "Psalm 100" to "Rest walk: walk in with thanksgiving."),
            )
        ),
        Program(
            id = "strong_in_lord_28", emoji = "💪", kind = ProgramKind.STRENGTH, minutes = "20–30 min",
            title = "Strong in the Lord", wellnessTitle = "Strong from Within",
            blurb = "Four weeks of bodyweight strength that grows harder each week, with Scripture about real strength.",
            wellnessBlurb = "Four weeks of bodyweight strength that grows harder each week, with one thought a day on staying steady.",
            weeks = listOf(
                w("Foundations", "Foundations", "Lord, build me on the rock. Teach me patience with my body and with myself.",
                    "Ephesians 6:10" to "Be strong in the Lord and in His mighty power.",
                    "Matthew 7:24-25" to "Build on the rock. Good form first.",
                    "Psalm 28:7" to "The Lord is my strength and my shield.",
                    "Nehemiah 8:10" to "The joy of the Lord is your strength.",
                    "Zechariah 4:10" to "Don't despise small beginnings.",
                    "2 Corinthians 12:9" to "His power shows up in weakness.",
                    "Psalm 62:1-2" to "Rest walk: He alone is my rock."),
                w("Discipline", "Discipline", "Father, train my habits as well as my muscles. Make me faithful when no one is watching.",
                    "1 Timothy 4:8" to "Training has value. Godliness has more.",
                    "Hebrews 12:11" to "Discipline is hard now and fruitful later.",
                    "Proverbs 24:16" to "Fall seven times, rise again.",
                    "Galatians 5:22-23" to "Self-control is fruit of the Spirit.",
                    "Proverbs 16:3" to "Commit your work to the Lord.",
                    "James 1:2-4" to "Let perseverance finish its work.",
                    "Isaiah 30:15" to "Rest walk: in quietness and trust is your strength."),
                w("Courage", "Courage", "God, make me brave in the hard set and in the hard conversation. You go before me.",
                    "Deuteronomy 31:6" to "He will never leave you nor forsake you.",
                    "Psalm 27:1" to "Whom shall I fear?",
                    "Isaiah 41:10" to "He will strengthen you and help you.",
                    "1 Corinthians 16:13" to "Stand firm. Be strong.",
                    "2 Timothy 1:7" to "Not a spirit of fear, but of power.",
                    "Psalm 31:24" to "Be strong and take heart.",
                    "Psalm 16:8" to "Rest walk: with Him at your right hand you won't be shaken."),
                w("Endurance", "Endurance", "Jesus, keep me going to the end, and keep me humble when I get there.",
                    "Isaiah 40:29" to "He gives power to the faint.",
                    "Romans 12:1" to "Offer your body as a living sacrifice.",
                    "Philippians 3:13-14" to "Forget what is behind. Press on.",
                    "Habakkuk 3:19" to "He makes your feet like a deer's.",
                    "1 Peter 5:10" to "He will restore you and make you strong.",
                    "Micah 6:8" to "Walk humbly with your God.",
                    "Psalm 103:1-5" to "Rest walk: remember all His benefits."),
            )
        ),
        Program(
            id = "gentle_return_14", emoji = "🤱", kind = ProgramKind.POSTPARTUM, minutes = "10–15 min",
            title = "Gentle Return", wellnessTitle = "Gentle Return",
            blurb = "Two weeks of very gentle movement after having a baby: breathing, the core from the inside out, short walks. Grace over pace.",
            wellnessBlurb = "Two weeks of very gentle movement after having a baby: breathing, the core from the inside out, short walks. Kindness over pace.",
            note = "Start only after your doctor or midwife says you're cleared to exercise (often around 6 weeks after birth). Stop if you feel pain, heaviness or bleeding gets heavier.",
            weeks = listOf(
                w("Rest and receive", "Rest and receive", "Lord, I'm tired and I'm grateful. Hold me while I hold this little one.",
                    "Psalm 127:3" to "Children are a gift. So is rest.",
                    "Isaiah 40:11" to "He gently leads those who have young.",
                    "Matthew 11:28" to "Come to Him, all who are weary.",
                    "Psalm 116:7" to "Return to your rest, my soul.",
                    "Zephaniah 3:17" to "He rejoices over you with singing.",
                    "Psalm 4:8" to "Lie down in peace. He keeps you safe.",
                    "Psalm 131" to "Rest walk: a quieted soul, like a child with its mother."),
                w("Strength returns", "Strength returns", "Father, rebuild me slowly and well. Let me not compare, only receive.",
                    "Isaiah 66:13" to "As a mother comforts her child, so He comforts you.",
                    "2 Corinthians 4:16" to "Inwardly being renewed day by day.",
                    "Psalm 73:26" to "God is the strength of my heart.",
                    "Proverbs 31:25" to "Clothed with strength and dignity.",
                    "Ecclesiastes 3:1" to "A season for everything. This one too.",
                    "1 Peter 5:7" to "Cast every worry on Him.",
                    "Numbers 6:24-26" to "Rest walk: the Lord bless you and keep you."),
            )
        ),
        Program(
            id = "peace_in_change_21", emoji = "🌸", kind = ProgramKind.MIDLIFE, minutes = "15–25 min",
            title = "Peace in the Change", wellnessTitle = "Steady Through the Change",
            blurb = "Three weeks of strength and walking for women in perimenopause and menopause: bones, balance, sleep and peace.",
            wellnessBlurb = "Three weeks of strength and walking for women in perimenopause and menopause: bones, balance, sleep and calm.",
            note = "Strength work and walking help bones and sleep. If you have a health condition, check with your doctor first.",
            weeks = listOf(
                w("Rooted", "Rooted", "Lord, my body is changing and You do not change. Root me in You.",
                    "Malachi 3:6" to "He does not change.",
                    "Psalm 92:12-14" to "Still bearing fruit in old age, fresh and green.",
                    "Jeremiah 17:7-8" to "Like a tree planted by water.",
                    "Isaiah 46:4" to "Even to your gray hairs He will carry you.",
                    "Psalm 90:12" to "Teach us to number our days.",
                    "Hebrews 13:8" to "Jesus is the same yesterday, today and forever.",
                    "Psalm 1:1-3" to "Rest walk: planted, steady, in season."),
                w("Strong bones, steady heart", "Strong bones, steady heart", "Father, strengthen my bones and quiet my heart. Give me sleep that restores.",
                    "Isaiah 58:11" to "He will strengthen your frame.",
                    "Proverbs 3:7-8" to "Health to your body, nourishment to your bones.",
                    "Psalm 127:2" to "He gives sleep to those He loves.",
                    "Philippians 4:6-7" to "Peace that guards your heart and mind.",
                    "Psalm 34:4" to "He delivered me from all my fears.",
                    "John 14:27" to "Peace I leave with you.",
                    "Psalm 23" to "Rest walk: He restores my soul."),
                w("New season", "New season", "God, thank You for this season. Show me the good work You still have for me.",
                    "Isaiah 43:18-19" to "See, He is doing a new thing.",
                    "Titus 2:3-5" to "Your wisdom is needed by younger women.",
                    "2 Corinthians 5:17" to "The new has come.",
                    "Ruth 1:16" to "Faithful in every season.",
                    "Proverbs 31:30" to "A woman who fears the Lord is to be praised.",
                    "Psalm 71:17-18" to "Declare His power to the next generation.",
                    "Psalm 145:1-5" to "Rest walk: praise from one generation to the next."),
            )
        ),
    )

    /** Plain daily thoughts for Wellness users, by program kind (cycled across days). */
    private val WELLNESS_LINES = listOf(
        "Show up for the next ten minutes. That's enough.",
        "Breathe out longer than you breathe in.",
        "Good form first. Speed later.",
        "Notice one thing your body did well today.",
        "Small and steady beats big and rare.",
        "Drink some water before and after.",
        "Rest is part of training, not a break from it.",
    )
    fun wellnessLine(day: Int) = WELLNESS_LINES[(day - 1) % WELLNESS_LINES.size]
}
