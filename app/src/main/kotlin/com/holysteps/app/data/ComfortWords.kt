package com.holysteps.app.data

import com.holysteps.app.health.HealthSnapshot

/**
 * A word for the moment: a verse (King James Version, public domain) and one line of comfort chosen for what today is
 * actually like: the week of the cycle, a symptom, a short night on the ring or watch, a low mood, a gentle or strong
 * day on the coach's plan, the Sabbath, a man's week or later life. Wellness mode gets the line without Scripture.
 */
enum class ComfortMoment {
    PERIOD_PAIN, PERIOD, FRESH_START, STRONG, LATE_LUTEAL, LUTEAL,
    SHORT_SLEEP, LOW_MOOD, TIRED, STRONG_DAY, STEADY_DAY, SABBATH,
    MEN_PEAK, MEN_BUILD, MEN_REST, MEN_RESET, LATER_LIFE,
    LOSS, ANXIOUS, PERIMENOPAUSE
}

data class ComfortVerse(val reference: String, val verse: String, val note: String)

data class ComfortWord(val moment: ComfortMoment, val verse: ComfortVerse?, val line: String) {
    /** What to show: the verse's note in Faith mode, the plain line in Wellness mode. */
    fun text(faith: Boolean): String = if (faith && verse != null) verse.note else line
}

object ComfortWords {
    private val VERSES: Map<ComfortMoment, List<ComfortVerse>> = mapOf(
        ComfortMoment.LOSS to listOf(
            ComfortVerse("Psalm 34:18", "The LORD is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit.",
                "He is close to you today. You don't have to be strong."),
            ComfortVerse("Psalm 147:3", "He healeth the broken in heart, and bindeth up their wounds.",
                "Healing takes the time it takes. He is not in a hurry with you."),
            ComfortVerse("Matthew 5:4", "Blessed are they that mourn: for they shall be comforted.",
                "Your grief is seen, and it matters to Him."),
            ComfortVerse("Revelation 21:4", "And God shall wipe away all tears from their eyes; and there shall be no more death, neither sorrow, nor crying, neither shall there be any more pain: for the former things are passed away.",
                "Every tear is counted. A day is coming with no more of them.")
        ),
        ComfortMoment.ANXIOUS to listOf(
            ComfortVerse("John 14:27", "Peace I leave with you, my peace I give unto you: not as the world giveth, give I unto you. Let not your heart be troubled, neither let it be afraid.",
                "Hormones can stir up worry. His peace is still yours today."),
            ComfortVerse("Psalm 94:19", "In the multitude of my thoughts within me thy comforts delight my soul.",
                "When your thoughts crowd in, slow your breathing and let Him comfort you."),
            ComfortVerse("1 Peter 5:7", "Casting all your care upon him; for he careth for you.",
                "Name the worry, hand it over, and take the next small step.")
        ),
        ComfortMoment.PERIMENOPAUSE to listOf(
            ComfortVerse("Isaiah 46:4", "And even to your old age I am he; and even to hoar hairs will I carry you: I have made, and I will bear; even I will carry, and will deliver you.",
                "Your body is changing. The One who carries you is not."),
            ComfortVerse("2 Corinthians 4:16", "For which cause we faint not; but though our outward man perish, yet the inward man is renewed day by day.",
                "This season takes something from you and gives something too. You are being renewed."),
            ComfortVerse("Ecclesiastes 3:1", "To every thing there is a season, and a time to every purpose under the heaven:",
                "This is a season, with a purpose of its own.")
        ),
        ComfortMoment.PERIOD_PAIN to listOf(
            ComfortVerse("Psalm 73:26", "My flesh and my heart faileth: but God is the strength of my heart, and my portion for ever.",
                "Pain is real, and you don't have to push through it alone. Rest and warmth are the right plan today."),
            ComfortVerse("2 Corinthians 12:9", "And he said unto me, My grace is sufficient for thee: for my strength is made perfect in weakness.",
                "On the hard days of your cycle, His strength carries what yours can't."),
            ComfortVerse("Isaiah 41:10", "Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee; yea, I will uphold thee with the right hand of my righteousness.",
                "Be gentle with your body today. He is holding you up.")
        ),
        ComfortMoment.PERIOD to listOf(
            ComfortVerse("Matthew 11:28", "Come unto me, all ye that labour and are heavy laden, and I will give you rest.",
                "Your body is doing hard work this week. Resting is not falling behind."),
            ComfortVerse("Psalm 46:10", "Be still, and know that I am God.",
                "A slower day can be a holy one.")
        ),
        ComfortMoment.FRESH_START to listOf(
            ComfortVerse("Lamentations 3:22-23", "It is of the LORD's mercies that we are not consumed, because his compassions fail not. They are new every morning: great is thy faithfulness.",
                "New energy, new mercies. A good week to start something."),
            ComfortVerse("Isaiah 43:19", "Behold, I will do a new thing; now it shall spring forth; shall ye not know it?",
                "Energy is building. Watch for what He is starting in you.")
        ),
        ComfortMoment.STRONG to listOf(
            ComfortVerse("Psalm 139:14", "I will praise thee; for I am fearfully and wonderfully made: marvellous are thy works; and that my soul knoweth right well.",
                "Some women feel more energetic around now. However you feel, enjoy the body God made."),
            ComfortVerse("Proverbs 31:25", "Strength and honour are her clothing; and she shall rejoice in time to come.",
                "Strong today, and strong for the days ahead.")
        ),
        ComfortMoment.LATE_LUTEAL to listOf(
            ComfortVerse("Philippians 4:6-7", "Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God. And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus.",
                "If feelings run high this week, that's your body, not a failing. Bring it to Him."),
            ComfortVerse("1 Peter 5:7", "Casting all your care upon him; for he careth for you.",
                "Hand Him what feels heavy this week. He cares for you."),
            ComfortVerse("Psalm 34:18", "The LORD is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit.",
                "On heavy days, He comes close.")
        ),
        ComfortMoment.LUTEAL to listOf(
            ComfortVerse("Galatians 6:9", "And let us not be weary in well doing: for in due season we shall reap, if we faint not.",
                "Steady and faithful is enough this week."),
            ComfortVerse("Psalm 23:2-3", "He maketh me to lie down in green pastures: he leadeth me beside the still waters. He restoreth my soul: he leadeth me in the paths of righteousness for his name's sake.",
                "Let Him set the pace this week.")
        ),
        ComfortMoment.SHORT_SLEEP to listOf(
            ComfortVerse("Psalm 3:5", "I laid me down and slept; I awaked; for the LORD sustained me.",
                "A short night. Go gently today, and aim for an earlier evening."),
            ComfortVerse("Psalm 4:8", "I will both lay me down in peace, and sleep: for thou, LORD, only makest me dwell in safety.",
                "Tonight, lay it all down. He keeps watch so you can rest.")
        ),
        ComfortMoment.LOW_MOOD to listOf(
            ComfortVerse("Psalm 42:11", "Why art thou cast down, O my soul? and why art thou disquieted within me? hope thou in God: for I shall yet praise him, who is the health of my countenance, and my God.",
                "Hope is allowed on hard days. This one will pass."),
            ComfortVerse("Psalm 34:18", "The LORD is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit.",
                "You're not alone in this. A short walk outside may help a little.")
        ),
        ComfortMoment.TIRED to listOf(
            ComfortVerse("Isaiah 40:31", "But they that wait upon the LORD shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint.",
                "A gentle walk still counts. Strength is renewed along the way."),
            ComfortVerse("Isaiah 40:29", "He giveth power to the faint; and to them that have no might he increaseth strength.",
                "Tired isn't weak. Go easy, and let Him add the strength.")
        ),
        ComfortMoment.STRONG_DAY to listOf(
            ComfortVerse("Philippians 4:13", "I can do all things through Christ which strengtheneth me.",
                "Good energy today. Go for it, and give Him the glory."),
            ComfortVerse("1 Corinthians 9:24", "Know ye not that they which run in a race run all, but one receiveth the prize? So run, that ye may obtain.",
                "Move with purpose today.")
        ),
        ComfortMoment.STEADY_DAY to listOf(
            ComfortVerse("Psalm 37:23", "The steps of a good man are ordered by the LORD: and he delighteth in his way.",
                "Every step today is seen."),
            ComfortVerse("Proverbs 16:9", "A man's heart deviseth his way: but the LORD directeth his steps.",
                "Plan your walk, and let Him guide it."),
            ComfortVerse("1 Timothy 4:8", "For bodily exercise profiteth little: but godliness is profitable unto all things, having promise of the life that now is, and of that which is to come.",
                "Train your body and your soul together today.")
        ),
        ComfortMoment.SABBATH to listOf(
            ComfortVerse("Mark 6:31", "And he said unto them, Come ye yourselves apart into a desert place, and rest a while: for there were many coming and going, and they had no leisure so much as to eat.",
                "Your Sabbath: your streaks and step goal are resting too. Walk only if it refreshes you."),
            ComfortVerse("Exodus 20:8", "Remember the sabbath day, to keep it holy.",
                "A day set apart. Nothing breaks and nothing is behind.")
        ),
        ComfortMoment.MEN_PEAK to listOf(
            ComfortVerse("Joshua 1:9", "Have not I commanded thee? Be strong and of a good courage; be not afraid, neither be thou dismayed: for the LORD thy God is with thee whithersoever thou goest.",
                "A strong day. Lead well and train hard.")
        ),
        ComfortMoment.MEN_BUILD to listOf(
            ComfortVerse("Proverbs 27:17", "Iron sharpeneth iron; so a man sharpeneth the countenance of his friend.",
                "Build today, and bring a brother along.")
        ),
        ComfortMoment.MEN_REST to listOf(
            ComfortVerse("Psalm 4:8", "I will both lay me down in peace, and sleep: for thou, LORD, only makest me dwell in safety.",
                "Rest is part of strength.")
        ),
        ComfortMoment.MEN_RESET to listOf(
            ComfortVerse("Psalm 51:10", "Create in me a clean heart, O God; and renew a right spirit within me.",
                "A reset day. Clear the slate and start fresh.")
        ),
        ComfortMoment.LATER_LIFE to listOf(
            ComfortVerse("Isaiah 46:4", "And even to your old age I am he; and even to hoar hairs will I carry you: I have made, and I will bear; even I will carry, and will deliver you.",
                "He carries you in every season of life."),
            ComfortVerse("2 Corinthians 4:16", "For which cause we faint not; but though our outward man perish, yet the inward man is renewed day by day.",
                "Renewed day by day. Keep moving, gently and often.")
        )
    )

    /** Wellness mode: the same comfort without Scripture. */
    private val LINES: Map<ComfortMoment, String> = mapOf(
        ComfortMoment.LOSS to "There is no right way to feel today. Rest, and let people help you.",
        ComfortMoment.ANXIOUS to "Worry often rises with hormone shifts. Slow your breathing, then take one small step.",
        ComfortMoment.PERIMENOPAUSE to "Your body is changing, and that takes energy. Be as patient with yourself as you would be with a friend.",
        ComfortMoment.PERIOD_PAIN to "Pain is real. Rest, warmth and gentleness are the right plan today.",
        ComfortMoment.PERIOD to "Your body is doing hard work this week. Slowing down is not falling behind.",
        ComfortMoment.FRESH_START to "Energy is building. A good week to start something new.",
        ComfortMoment.STRONG to "Some people feel more energetic around now. Go by how you feel, and enjoy what your body can do.",
        ComfortMoment.LATE_LUTEAL to "If feelings run high this week, that's your body, not a failing. Be kind to yourself.",
        ComfortMoment.LUTEAL to "Steady is enough this week.",
        ComfortMoment.SHORT_SLEEP to "A short night. Go gently today, and aim for an earlier evening.",
        ComfortMoment.LOW_MOOD to "Hard days pass. A short walk outside may help a little.",
        ComfortMoment.TIRED to "Tired isn't weak. A gentle walk still counts.",
        ComfortMoment.STRONG_DAY to "Good energy today. Go for it.",
        ComfortMoment.STEADY_DAY to "Consistent beats intense. Every step counts.",
        ComfortMoment.SABBATH to "Your rest day: your streaks and step goal are resting too.",
        ComfortMoment.MEN_PEAK to "A strong day. Train hard and lead well.",
        ComfortMoment.MEN_BUILD to "Build today, and bring a friend along.",
        ComfortMoment.MEN_REST to "Rest is part of strength.",
        ComfortMoment.MEN_RESET to "A reset day. Clear the slate and start fresh.",
        ComfortMoment.LATER_LIFE to "Strength and balance at every age. Keep moving, gently and often."
    )

    fun word(moment: ComfortMoment, daySeed: Int): ComfortWord {
        val list = VERSES[moment].orEmpty()
        val verse = if (list.isEmpty()) null else list[Math.floorMod(daySeed, list.size)]
        return ComfortWord(moment, verse, LINES[moment] ?: "")
    }

    private val PAIN = listOf("Cramps", "Headache", "Back pain", "Pelvic pain", "Nausea")

    private fun shortNight(wear: HealthSnapshot?): Boolean = (wear?.sleep?.minutes ?: Int.MAX_VALUE) < 6 * 60

    private fun lowMood(state: AppState): Boolean = (state.checkIns.lastOrNull { it.date == todayString() }?.mood ?: 5) <= 2

    /** For the Cycle tab: the week of the cycle, unless a symptom, a short night or a low mood says more about today. */
    fun forCycle(state: AppState, wear: HealthSnapshot?): ComfortMoment {
        val symptoms = state.symptomsToday + (state.checkIns.lastOrNull { it.date == todayString() }?.symptoms ?: emptySet())
        val phase = if (state.hasCycleData()) state.cyclePhase else null
        // Around a period any of these is part of it; at other times only cramps and pelvic pain are.
        val painWords = if (phase == CyclePhase.MENSTRUAL) PAIN else listOf("Cramps", "Pelvic pain")
        val pain = symptoms.any { s -> painWords.any { s.contains(it, ignoreCase = true) } }
        val daysLeft = state.user.cycleLength - state.currentCycleDay + 1
        val anxious = symptoms.any { it.contains("Anxious", ignoreCase = true) || it.contains("Anxiety", ignoreCase = true) }
        return when {
            // After a loss nothing else is the word for today.
            PregnancyLoss.since.value.isNotEmpty() && PregnancyLoss.pausing -> ComfortMoment.LOSS
            pain -> ComfortMoment.PERIOD_PAIN
            shortNight(wear) -> ComfortMoment.SHORT_SLEEP
            lowMood(state) -> ComfortMoment.LOW_MOOD
            anxious -> ComfortMoment.ANXIOUS
            // Cycles are shifting, so the week of the cycle says less than the season she is in.
            state.isPerimenopause() && phase != CyclePhase.MENSTRUAL -> ComfortMoment.PERIMENOPAUSE
            phase == CyclePhase.MENSTRUAL -> ComfortMoment.PERIOD
            phase == CyclePhase.FOLLICULAR -> ComfortMoment.FRESH_START
            phase == CyclePhase.OVULATION -> ComfortMoment.STRONG
            phase == CyclePhase.LUTEAL && daysLeft <= 5 -> ComfortMoment.LATE_LUTEAL
            phase == CyclePhase.LUTEAL -> ComfortMoment.LUTEAL
            else -> ComfortMoment.STEADY_DAY
        }
    }

    /** For the Fitness tab: the Sabbath, a short night, or the kind of day the coach planned. */
    fun forFitness(zone: EnergyZone, sabbath: Boolean, wear: HealthSnapshot?): ComfortMoment = when {
        sabbath -> ComfortMoment.SABBATH
        shortNight(wear) -> ComfortMoment.SHORT_SLEEP
        zone == EnergyZone.RECOVER || zone == EnergyZone.LOW -> ComfortMoment.TIRED
        zone == EnergyZone.HIGH -> ComfortMoment.STRONG_DAY
        else -> ComfortMoment.STEADY_DAY
    }

    /** For the men's health and Vitality tabs. */
    fun forWellness(state: AppState, wear: HealthSnapshot?): ComfortMoment = when {
        shortNight(wear) -> ComfortMoment.SHORT_SLEEP
        lowMood(state) -> ComfortMoment.LOW_MOOD
        state.user.gender == UserGender.MALE -> when (state.mensPhase) {
            MensPhase.PEAK -> ComfortMoment.MEN_PEAK
            MensPhase.BUILD -> ComfortMoment.MEN_BUILD
            MensPhase.REST -> ComfortMoment.MEN_REST
            MensPhase.RESET -> ComfortMoment.MEN_RESET
        }
        else -> ComfortMoment.LATER_LIFE
    }

    /** Every verse, for tests. */
    internal fun allVerses(): List<ComfortVerse> = VERSES.values.flatten()
    internal fun hasLine(m: ComfortMoment): Boolean = !LINES[m].isNullOrBlank()
}
