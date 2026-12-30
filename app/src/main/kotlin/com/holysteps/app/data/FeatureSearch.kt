package com.holysteps.app.data

/**
 * Search everything in the app by name: features, settings pages and every guided session or sleep story, so
 * nobody has to dig through tabs to find something. Matching is forgiving (any word, any order, start of a word).
 */
object FeatureSearch {
    enum class ProfileTarget { WIDGET, LANGUAGE }
    enum class Kind(val label: String) { FEATURE("Feature"), SESSION("Listen"), SETTING("Settings") }

    data class Item(
        val title: String,
        val subtitle: String,
        val route: String,
        val emoji: String,
        val kind: Kind = Kind.FEATURE,
        val keywords: String = "",
        /** Only shown with faith content on / off; null = always. */
        val faith: Boolean? = null,
        /** Only shown to women / men; null = everyone. */
        val female: Boolean? = null,
        val profileTarget: ProfileTarget? = null,
    )

    private val FEATURES = listOf(
        Item("Walk", "Start a walk with a live map and pace coaching", "walk_session", "👣", keywords = "steps fitness run track map"),
        Item("Fitness", "Steps, goals and your week", "walk", "👣", keywords = "steps activity goal"),
        Item("Treadmill", "Connect by Bluetooth, Wi-Fi or an app", "treadmill", "👣", keywords = "treadmill bluetooth wifi indoor walk run machine"),
        Item("Activity statistics", "Steps by week, month and year", "walk_stats", "📊", keywords = "stats history chart"),
        Item("Prayer Walk", "Pray as you walk", "prayer_walk", "🙏", keywords = "walk pray", faith = true),
        Item("Mindful Walk", "Calm prompts as you walk", "mindful_walk", "👣", keywords = "walk calm", faith = false),
        Item("Daily Coach", "Today's workout, chosen for how you feel", "coach", "💪", keywords = "workout exercise training plan"),
        Item("Form Coach", "Squats, push-ups, lunges, curls and sit-ups checked with the camera", "form_coach", "💪", keywords = "camera squat pushup lunge curl situp exercise"),
        Item("Workout programs", "Multi-week programs that adjust to how you feel", "programs", "🏋️", keywords = "program plan weeks strength trainer workout faith fitness"),
        Item("Food & water", "Count glasses of water, protein and meals today", "food_water", "💧", keywords = "water drink glass hydrate hydration food meal protein eat"),
        Item("My reminders", "Drink water, stand up and move, bedtime and medicine reminders", "my_reminders", "⏰", keywords = "reminder notification alarm water drink hydrate move stand bed bedtime sleep medicine"),
        Item("Prayer garden", "Your prayers growing from seeds to blooms", "prayer_garden", "🌸", keywords = "garden prayer flower bloom answered grow", faith = true),
        Item("Daily Bible quiz", "Three questions a day", "bible_quiz", "🧠", keywords = "quiz trivia question test bible game", faith = true),
        Item("Wellness helper", "Medicines, water, sitting breaks and patterns in your days", "health_helper", "💊", keywords = "medicine pill reminder water sitting headache pattern doctor report health wellness"),
        Item("Vitality", "Care after menopause: symptoms, bones and heart", "vitality", "🌿", keywords = "menopause postmenopause hot flashes bones heart", female = true),
        Item("Challenges", "Commitment challenges: pledge a goal and keep it", "challenges", "🏆", keywords = "commitment pledge goal compete friends"),
        Item("Leagues", "Weekly step leagues", "leagues", "🏆", keywords = "compete ranking"),
        Item("Faith", "Prayer, Bible and devotions", "faith", "📖", faith = true),
        Item("Mind", "Calm, reflection and practice", "faith", "🧘", faith = false),
        Item("Read the Bible", "${Bible.KNOWN.size} translations, works offline", "bible", "📖", keywords = "scripture reader verse chapter", faith = true),
        Item("Bible highlights", "Verses you saved, with your notes", "bible_highlights", "📖", keywords = "saved verses notes note", faith = true),
        Item("Listen to the Bible", "Any chapter read aloud, with a sleep timer", "bible", "🎧", keywords = "audio bible listen read aloud narrator", faith = true),
        Item("Read together", "A Bible reading plan with friends", "reading_together", "📖", keywords = "group friends reading plan share small group", faith = true),
        Item("My church", "Follow the sermon: passages and outline", "church", "⛪", keywords = "church sermon pastor sunday service", faith = true),
        Item("Sermon notes", "Private notes on the sermon", "sermon_notes", "📝", keywords = "sermon notes church sunday preaching", faith = true),
        Item("Walk through the Bible", "1 km walked opens a chapter", "bible_walk", "📖", faith = true),
        Item("Devotional", "Today's reading and prayer", "devotional", "📖", keywords = "daily reading plan", faith = true),
        Item("Journeys", "Start with an outcome and discover the right tools", "journeys", "🧭", keywords = "better sleep walk god break habit cycle men strength new parent recover bible emmaus exodus route"),
        Item("Verse Memory", "Learn verses by heart", "verses", "📖", keywords = "memorize scripture", faith = true),
        Item("Pray about…", "Words and verses to pray about a need, for you or someone", "pray_about", "🙏", keywords = "pray prayer sick healing job work grief loss anxiety money marriage children exams travel addiction guidance lonely forgive protection thanks", faith = true),
        Item("Prayer List", "The people and needs you pray for", "prayer_list", "🙏", keywords = "requests answered", faith = true),
        Item("Prayer Wall", "Testimonies and requests", "testimony_wall", "🙏", keywords = "testimony community", faith = true),
        Item("Faith Chat", "Ask anything about faith", "chat", "💬", keywords = "ai question bible", faith = true),
        Item("Coach Chat", "Ask anything", "chat", "💬", keywords = "ai question", faith = false),
        Item("Journal", "Write about your day", "journal", "📓", keywords = "diary reflection write"),
        Item("Audio Sanctuary", "Guided prayer, calm and sleep sessions", "audio", "🎧", keywords = "meditation calm audio guided breathing"),
        Item("Sleep", "Bedtime stories, sounds and your night", "sleep", "🌙", keywords = "bedtime stories snoring cough night rain ocean waves white noise sleep sounds"),
        Item("This week's sermon", "A new sermon every week, free, on the day you pick", "faith", "🎙️", faith = true, keywords = "sermon sermons preaching joel weekly week bible message"),
        Item("Your rhythms", "Your routines, what you use most, and what seems to help you", "rhythms", "📈", keywords = "rhythms routine routines habits habit learned patterns schedule what you do automatic insights"),
        Item("Bible studies", "61 studies read by Grace: baptism, tithing, prayer, grace, worry, marriage and more", "bible_studies", "📖", faith = true, keywords = "bible study studies lesson tithe tithing giving melchizedek baptism salvation prayer grace faith repentance communion church heaven forgiveness worry fear grief marriage"),
        Item("Bible stories for hard days", "Scripture stories read by Grace about anxiety, grief, burnout, divorce and more", "bible_hard_days", "📖", faith = true, keywords = "bible stories hard days anxiety grief burnout divorce postpartum women men hannah elijah"),
        Item("Blood pressure", "Log readings, see your averages, reminders and when to call the doctor", "blood_pressure", "❤️", keywords = "blood pressure bp hypertension systolic diastolic pulse heart pressure reading cuff"),
        Item("Blood-pressure cuff", "Connect a Bluetooth cuff and save its readings", "bp_cuff", "❤️", keywords = "blood pressure cuff bluetooth omron connect pair monitor bp"),
        Item("Temperature & fever", "Log a temperature and see when to call the doctor", "temperature", "🌡️", keywords = "temperature fever thermometer hot sick feverish chills baby fever celsius fahrenheit"),
        Item("Headaches & migraines", "Log one and find what sets yours off", "headaches", "🧠", keywords = "headache migraine head pain aura triggers weather pressure"),
        Item("Christian music", "Worship music", "music", "🎶", keywords = "songs worship hymns", faith = true),
        Item("Breathing Pace", "Count your breaths, then slow them", "breath_pace", "🧘", keywords = "breath calm"),
        Item("Calm Check", "See your heart settle on the camera", "calm_check", "💗", keywords = "heart rate pulse bpm"),
        Item("Morning light", "Daylight to set your body clock", "morning_light", "🌅", keywords = "sun sleep"),
        Item("Home screen widget", "A verse or reflection for morning, afternoon and evening", "profile", "📱", keywords = "widget home screen verse scripture reflection", profileTarget = ProfileTarget.WIDGET),
        Item("Wake-up alarm", "Wake to a spoken prayer, verse or motivation", "wake_alarm", "⏰", keywords = "alarm clock morning wake up snooze prayer motivation narrator"),
        Item("Plans and pricing", "What's free, what each plan adds, how paying works", "pricing", "💳", keywords = "price cost subscription plan premium free paid license"),
        Item("Weekly report", "Your week in one view", "weekly_report", "📊", keywords = "summary insights"),
        Item("Life & Wellness Trends", "How your check-ins move over time", "trends", "📈", keywords = "mood energy check-in trends health wellness"),
        Item("Rewards", "Points, levels and achievements", "rewards", "🎁", keywords = "points badges shields"),
        Item("Habit Circles", "Keep a habit with friends", "habit_circles", "🤝", keywords = "group friends"),
        Item("Family Faith Relay", "Pass the baton of prayer daily", "family_relay", "🤝", keywords = "family", faith = true),
        Item("Scripture Duels", "Head-to-head verse recall", "duels", "📖", keywords = "game quiz", faith = true),
        Item("Faith Leagues", "Grow in faith and walk together with your group", "faith_leagues", "🏆", faith = true),
        Item("Kids profiles", "Bedtime stories and prayers for your children", "kids", "🧸", keywords = "children child family"),
        Item("Cycle", "Period, phase and predictions", "cycle", "🌸", keywords = "period menstrual ovulation fertility", female = true),
        Item("Mood and tests", "A daily mood scale and a pregnancy-test log", "cycle_log", "🌸", keywords = "mood scale pregnancy test positive negative faint line", female = true),
        Item("Pregnancy tools", "Kick counter, contraction timer and appointments", "preg_tools", "🤰", keywords = "kick count contractions labor 5-1-1 prenatal appointment ultrasound", female = true),
        Item("Symptom severity", "Rate pain and mood daily for PCOS, endometriosis or PMDD", "symptom_severity", "📈", keywords = "pcos endometriosis pmdd pms pain severity rating", female = true),
        Item("Cycle privacy lock", "Lock the Cycle tab and use a discreet home-screen icon", "cycle", "🔒", keywords = "lock pin fingerprint hide discreet icon privacy export csv spreadsheet", female = true),
        Item("Cycle Circles", "A small support group for women", "cycle_circles", "💗", female = true),
        Item("Partner Coaching", "Daily tips for your partner", "partner_coaching", "💞", keywords = "husband wife spouse"),
        Item("Skin journal", "A private photo a day", "skin_journal", "📓", keywords = "skin acne photo", female = true),
        Item("Checkups & self-checks", "Screenings, vaccines and monthly self-checks for your age", "women_care", "🩺", keywords = "checkup screening vaccine mammogram pap cervical breast bone skin blood pressure doctor", female = true),
        Item("Men's wellness", "Daily energy mode and focus", "mens_health", "💪", keywords = "men", female = false),
        Item("Checkups & self-checks", "Screenings, vaccines and monthly self-checks for your age", "men_care", "🩺", keywords = "checkup screening vaccine prostate psa colon testicular skin blood pressure doctor", female = false),
        Item("Mood check-in", "A private check-in, with crisis help one tap away", "men_mood", "🧠", keywords = "mood depression stress anger crisis mental health anxiety worry alcohol drinking gad-7 audit-c", female = false),
        Item("Support your partner's cycle", "Your partner's cycle phase and how to help, from her shared code", "her_cycle", "💞", keywords = "partner wife period phase cycle husband support", female = false),
        Item("New parents", "Postpartum check-in, tips and help", "new_parents", "💛", keywords = "baby postpartum depression mom dad pregnancy"),
        Item("Baby tracker", "Feeds, sleep, diapers, growth and milestones", "baby", "🍼", keywords = "baby infant newborn feed feeding breastfeed breastfeeding nursing bottle formula pump pumping sleep nap diaper nappy growth weight percentile milestone white noise"),
        Item("Bring your data", "Coming from another app? Bring your history with you", "bring_data", "📦", keywords = "import transfer switch move migrate clue flo huckleberry day one export file period history journal baby streak youversion hallow calm headspace fitbit"),
        Item("Backup & restore", "Encrypted backup for a new phone", "backup", "🔒", keywords = "backup restore new phone transfer move switch phone recovery code lost phone sync data save"),
        Item("Body & energy", "Daily log for menopause, arthritis, thyroid or chronic pain", "body", "🔋", keywords = "menopause perimenopause hot flash flashes night sweats arthritis rheumatoid lupus autoimmune joint thyroid hypothyroid hyperthyroid levothyroxine chronic pain fibromyalgia me cfs fatigue flare energy symptoms"),
        Item("Freedom", "Private help to break a habit", "freedom", "🛡", keywords = "addiction habit recovery"),
        Item("Safety circle", "Family can follow your walk and get your SOS", "safety", "🛡", keywords = "sos emergency family location"),
        Item("Rings & watches", "Oura, Galaxy Watch, Garmin and more", "health_connect", "⌚", keywords = "oura garmin fitbit health connect wearable sleep heart"),
        Item("Profile & settings", "Goals, reminders and preferences", "profile", "⚙", Kind.SETTING, "settings preferences account"),
        Item("Language", "Automatic (the phone's language)", "profile", "🌐", Kind.SETTING, "language spanish english espanol idioma lengua traduccion translate deutsch german italiano italian", profileTarget = ProfileTarget.LANGUAGE),
        Item("How HolySteps works", "Every feature explained", "how_it_works", "💡", Kind.SETTING, "help guide"),
        Item("App updates", "Version and updates", "app_update", "ℹ", Kind.SETTING, "version update"),
        Item("Privacy Policy", "How your data is handled", "legal/privacy", "🔒", Kind.SETTING, "privacy data"),
        Item("Terms of Service", "The terms", "legal/terms", "📋", Kind.SETTING),
    )

    // Keep shared tools discoverable without advertising content disabled by the user.
    private fun wellnessItem(item: Item): Item = when (item.route) {
        "audio" -> item.copy(subtitle = "Rest, calm and sleep")
        "wake_alarm" -> item.copy(subtitle = "Motivation", keywords = "alarm clock morning wake up snooze motivation narrator")
        "kids" -> item.copy(subtitle = "Bedtime stories")
        "journeys" -> item.copy(keywords = "better sleep walk break habit cycle men strength new parent recover route")
        "programs" -> item.copy(keywords = "program plan weeks strength trainer workout fitness")
        "profile" -> if (item.profileTarget == ProfileTarget.WIDGET) item.copy(
            subtitle = "A reflection for your morning, afternoon and evening.", keywords = "widget home screen reflection"
        ) else item
        else -> item
    }

    /** Everything searchable for this person (their content mode and gender). */
    fun catalog(faith: Boolean, gender: UserGender, teen: Boolean = TeenMode.isTeen): List<Item> =
        catalog(faith, when (gender) {
            UserGender.FEMALE -> true
            UserGender.MALE -> false
            UserGender.UNSET -> if (teen) true else null
        }, teen)

    fun catalog(faith: Boolean, female: Boolean?, teen: Boolean = TeenMode.isTeen): List<Item> {
        val sessions = ((if (faith) SANCTUARY_JOURNEYS else WELLNESS_SESSIONS) + SleepLibrary.CALM_ALL).distinctBy { it.id }.filter {
            female == true || (it.moment != SanctuaryMoment.CYCLE && it.moment != SanctuaryMoment.MENOPAUSE)
        }.map {
            Item(it.title, it.subtitle, "sanctuary/${it.id}", "🎧", Kind.SESSION, it.moment.label)
        }
        // Until the teen health guides' clinician sign-off is recorded, Teen Body & Mind holds no guide: say so.
        val teenItems = if (TeenMode.healthGuidesSignedOff) TEEN_FEATURES else TEEN_FEATURES.map {
            if (it.route == "teen_body") it.copy(subtitle = "Exam calm & who to talk to", keywords = "body mind stress exam calm help") else it
        }
        val features = (FEATURES + (if (teen) teenItems else emptyList()))
            .filter { (it.faith == null || it.faith == faith) && (it.female == null || it.female == female) }
        val shared = (if (faith) features else features.map(::wellnessItem)).map { item ->
            if (item.route != "journeys" || female == true) item
            else item.copy(keywords = item.keywords.split(" ").filterNot { it == "cycle" || (female == null && it == "men") }.joinToString(" "))
        }
        val wellness = if (!teen && female == null) listOf(
            Item("Wellness", "Choose your profile", "wellness_profile", "♡", keywords = "wellbeing profile")
        ) else emptyList()
        val all = shared + wellness + sessions
        // Teen Mode: nothing that leads to a hidden screen or an adult session is found by search (TeenProfile).
        return if (teen) all.filter { TeenProfile.searchable(it.route, it.title) } else all
    }

    /** Teen Mode's own screens, found by search only in Teen Mode. */
    private val TEEN_FEATURES = listOf(
        Item("My Cycle", "Your period and how you feel, on this phone only", "teen_cycle", "🌸", keywords = "period cycle first period cramps pms", female = true),
        Item("Teen Body & Mind", "Puberty, your first period, body image, stress and sleep", "teen_body", "💛", keywords = "puberty body image stress sleep friends"),
        Item("Grace for Teens", "A short devotional for each day", "teen_pack/grace_for_teens", "🕊", keywords = "devotional daily grace teen", faith = true),
        Item("Walk & Pray", "7 days of walking and praying", "teen_walk_pray", "👣", keywords = "walk pray challenge"),
        Item("Phone Fast", "A break from scrolling", "teen_phone_fast", "📵", keywords = "phone fast scrolling social media screen time"),
        Item("Seasons", "School and sports seasons", "teen_seasons", "📅", keywords = "school finals exams game tryouts sports"),
        Item("Youth group code", "Join your group's plan", "teen_youth", "🔑", keywords = "youth group code leader"),
        Item("Teen Mode", "What's in Teen Mode and how it stays private", "teen_mode", "🛡", Kind.SETTING, "teen privacy"),
        Item("Plans", "Through Google Play, with a parent's OK", "teen_plans", "💳", Kind.SETTING, "plan price subscription family seat"),
    )

    /**
     * Ranks items for [query]: every word of the query must appear (title, subtitle or keywords); titles that
     * start with the query come first, then whole-word title matches, then everything else; features before sessions.
     */
    /** Lowercase without accents, so "oracion" finds "Oración". */
    private fun fold(s: String): String =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    fun search(items: List<Item>, query: String, limit: Int = 40): List<Item> {
        val words = fold(query).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val spanish = com.holysteps.app.i18n.I18n.spanish
        return items.mapNotNull { item ->
            // In Spanish the shown (translated) title leads, and the English words still match, so "oración" and "prayer" both work.
            val shown = if (spanish) fold(com.holysteps.app.i18n.tr(item.title)) else fold(item.title)
            val title = shown
            val extra = if (spanish) " ${fold(item.title)} ${fold(com.holysteps.app.i18n.tr(item.subtitle))}" else ""
            val hay = "$title ${fold(item.subtitle)} ${item.keywords.lowercase()}$extra"
            // Match the start of a word, so "rain" finds rain sounds but not "migraine".
            val hayWords = hay.split(Regex("[^\\p{L}0-9']+"))
            if (words.any { w -> hayWords.none { it.startsWith(w) } }) return@mapNotNull null
            val q = words.joinToString(" ")
            val score = when {
                title.startsWith(q) -> 0
                words.all { w -> title.split(Regex("[^\\p{L}0-9']+")).any { it.startsWith(w) } } -> 1
                words.all { it in title } -> 2
                else -> 3
            } * 2 + if (item.kind == Kind.SESSION) 1 else 0
            item to score
        }.sortedWith(compareBy({ it.second }, { it.first.title.length })).take(limit).map { it.first }
    }
}
