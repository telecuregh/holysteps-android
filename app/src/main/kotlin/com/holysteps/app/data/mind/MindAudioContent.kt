package com.holysteps.app.data.mind

/**
 * Grace (Kokoro af_heart) narrated mental-health audio content.
 * Each topic ships two versions: faith (Bible-based story) and wellness (secular calm).
 * Scripts live in assets/mind_audio/scripts_en.json and are TTS-generated server-side.
 */

data class MindAudioScript(
    val id: String,
    val topic: String,
    val type: MindAudioType,          // FAITH or WELLNESS
    val gender: MindAudioGender,      // ALL, MALE, FEMALE
    val title: String,
    val subtitle: String,
    val durationMinutes: Int,
    val assetFileName: String,        // e.g. "mind_anxiety_faith.mp3"
    val scriptText: String
)

enum class MindAudioType(val displayLabel: String) {
    FAITH("Bible Story"),
    WELLNESS("Wellness Audio")
}

enum class MindAudioGender { ALL, MALE, FEMALE }

object MindAudioContent {

    /** All available audio scripts. Filter by gender before showing in UI. */
    val all: List<MindAudioScript> = listOf(

        // ── ANXIETY ──────────────────────────────────────────────────────────
        MindAudioScript(
            id = "anxiety_faith",
            topic = "anxiety",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When worry won't stop",
            subtitle = "A story of rest in the storm",
            durationMinutes = 4,
            assetFileName = "mind_anxiety_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "anxiety_wellness",
            topic = "anxiety",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Finding your ground",
            subtitle = "A moment of calm for anxious days",
            durationMinutes = 4,
            assetFileName = "mind_anxiety_wellness.mp3",
            scriptText = ""
        ),

        // ── DEPRESSION ───────────────────────────────────────────────────────
        MindAudioScript(
            id = "depression_faith",
            topic = "depression",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When you can't feel anything",
            subtitle = "A story of God finding you in the dark",
            durationMinutes = 4,
            assetFileName = "mind_depression_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "depression_wellness",
            topic = "depression",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Small steps on hard days",
            subtitle = "Gentle movement for low days",
            durationMinutes = 4,
            assetFileName = "mind_depression_wellness.mp3",
            scriptText = ""
        ),

        // ── GRIEF ────────────────────────────────────────────────────────────
        MindAudioScript(
            id = "grief_faith",
            topic = "grief",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When someone is gone",
            subtitle = "God in the place of loss",
            durationMinutes = 4,
            assetFileName = "mind_grief_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "grief_wellness",
            topic = "grief",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Moving through loss",
            subtitle = "What grief actually looks like",
            durationMinutes = 4,
            assetFileName = "mind_grief_wellness.mp3",
            scriptText = ""
        ),

        // ── LONELINESS ───────────────────────────────────────────────────────
        MindAudioScript(
            id = "loneliness_faith",
            topic = "loneliness",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "Alone in a crowd",
            subtitle = "What to do when no one really sees you",
            durationMinutes = 4,
            assetFileName = "mind_loneliness_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "loneliness_wellness",
            topic = "loneliness",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Building real connection",
            subtitle = "Steps toward not being alone",
            durationMinutes = 3,
            assetFileName = "mind_loneliness_wellness.mp3",
            scriptText = ""
        ),

        // ── ANGER ────────────────────────────────────────────────────────────
        MindAudioScript(
            id = "anger_faith",
            topic = "anger",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "What to do with the rage",
            subtitle = "God and anger",
            durationMinutes = 4,
            assetFileName = "mind_anger_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "anger_wellness",
            topic = "anger",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "When you're furious",
            subtitle = "What anger is telling you",
            durationMinutes = 3,
            assetFileName = "mind_anger_wellness.mp3",
            scriptText = ""
        ),

        // ── BURNOUT ──────────────────────────────────────────────────────────
        MindAudioScript(
            id = "burnout_faith",
            topic = "burnout",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "Running on empty",
            subtitle = "What God says when you're exhausted",
            durationMinutes = 4,
            assetFileName = "mind_burnout_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "burnout_wellness",
            topic = "burnout",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Recovery from burnout",
            subtitle = "What actually helps when you're exhausted",
            durationMinutes = 3,
            assetFileName = "mind_burnout_wellness.mp3",
            scriptText = ""
        ),

        // ── FEAR ─────────────────────────────────────────────────────────────
        MindAudioScript(
            id = "fear_faith",
            topic = "fear",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When you're afraid",
            subtitle = "God's response to fear",
            durationMinutes = 4,
            assetFileName = "mind_fear_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "fear_wellness",
            topic = "fear",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Facing what scares you",
            subtitle = "Working with fear, not against it",
            durationMinutes = 3,
            assetFileName = "mind_fear_wellness.mp3",
            scriptText = ""
        ),

        // ── SHAME ────────────────────────────────────────────────────────────
        MindAudioScript(
            id = "shame_faith",
            topic = "shame",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "What you can't tell anyone",
            subtitle = "God and the things you're most ashamed of",
            durationMinutes = 4,
            assetFileName = "mind_shame_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "shame_wellness",
            topic = "shame",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Getting free from shame",
            subtitle = "How shame works and how to loosen its grip",
            durationMinutes = 3,
            assetFileName = "mind_shame_wellness.mp3",
            scriptText = ""
        ),

        // ── IDENTITY ─────────────────────────────────────────────────────────
        MindAudioScript(
            id = "identity_faith",
            topic = "identity",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When you've lost who you are",
            subtitle = "Who God says you are",
            durationMinutes = 4,
            assetFileName = "mind_identity_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "identity_wellness",
            topic = "identity",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Finding yourself again",
            subtitle = "Rebuilding a sense of who you are",
            durationMinutes = 3,
            assetFileName = "mind_identity_wellness.mp3",
            scriptText = ""
        ),

        // ── HOPELESSNESS ─────────────────────────────────────────────────────
        MindAudioScript(
            id = "hopelessness_faith",
            topic = "hopelessness",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When you've stopped believing it gets better",
            subtitle = "Light at the end of the dark",
            durationMinutes = 4,
            assetFileName = "mind_hopelessness_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "hopelessness_wellness",
            topic = "hopelessness",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "When hope is hard to find",
            subtitle = "What science says about getting through",
            durationMinutes = 3,
            assetFileName = "mind_hopelessness_wellness.mp3",
            scriptText = ""
        ),

        // ── RELATIONSHIP PAIN ────────────────────────────────────────────────
        MindAudioScript(
            id = "relationship_pain_faith",
            topic = "relationship_pain",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When someone you loved hurt you",
            subtitle = "Betrayal and what comes after",
            durationMinutes = 4,
            assetFileName = "mind_relationship_pain_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "relationship_pain_wellness",
            topic = "relationship_pain",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Healing from a relationship wound",
            subtitle = "What actually helps after heartbreak or betrayal",
            durationMinutes = 3,
            assetFileName = "mind_relationship_pain_wellness.mp3",
            scriptText = ""
        ),

        // ── JOB LOSS ─────────────────────────────────────────────────────────
        MindAudioScript(
            id = "job_loss_faith",
            topic = "job_loss",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When you lose your job",
            subtitle = "God in the in-between seasons",
            durationMinutes = 4,
            assetFileName = "mind_job_loss_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "job_loss_wellness",
            topic = "job_loss",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Getting through job loss",
            subtitle = "What helps when work disappears",
            durationMinutes = 3,
            assetFileName = "mind_job_loss_wellness.mp3",
            scriptText = ""
        ),

        // ── MONEY STRESS ─────────────────────────────────────────────────────
        MindAudioScript(
            id = "money_stress_faith",
            topic = "money_stress",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When money is the constant worry",
            subtitle = "What the Bible says about enough",
            durationMinutes = 4,
            assetFileName = "mind_money_stress_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "money_stress_wellness",
            topic = "money_stress",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "When financial stress takes over",
            subtitle = "Practical and mental health steps",
            durationMinutes = 3,
            assetFileName = "mind_money_stress_wellness.mp3",
            scriptText = ""
        ),

        // ── TRAUMA ───────────────────────────────────────────────────────────
        MindAudioScript(
            id = "trauma_faith",
            topic = "trauma",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "What trauma leaves behind",
            subtitle = "God and the wounds that don't heal fast",
            durationMinutes = 4,
            assetFileName = "mind_trauma_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "trauma_wellness",
            topic = "trauma",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "Understanding trauma and healing",
            subtitle = "What trauma is and what actually helps",
            durationMinutes = 4,
            assetFileName = "mind_trauma_wellness.mp3",
            scriptText = ""
        ),

        // ── LOSS OF FAITH ────────────────────────────────────────────────────
        MindAudioScript(
            id = "loss_of_faith_faith",
            topic = "loss_of_faith",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.ALL,
            title = "When you're not sure you believe anymore",
            subtitle = "Doubt and the God who stays",
            durationMinutes = 4,
            assetFileName = "mind_loss_of_faith_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "loss_of_faith_wellness",
            topic = "loss_of_faith",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.ALL,
            title = "When your worldview shifts",
            subtitle = "The psychology of belief change",
            durationMinutes = 3,
            assetFileName = "mind_loss_of_faith_wellness.mp3",
            scriptText = ""
        ),

        // ── POSTPARTUM (women) ───────────────────────────────────────────────
        MindAudioScript(
            id = "postpartum_faith",
            topic = "postpartum",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.FEMALE,
            title = "After the baby comes",
            subtitle = "For the new mom who's struggling",
            durationMinutes = 4,
            assetFileName = "mind_postpartum_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "postpartum_wellness",
            topic = "postpartum",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.FEMALE,
            title = "Postpartum: what's normal and what needs help",
            subtitle = "Caring for yourself after birth",
            durationMinutes = 4,
            assetFileName = "mind_postpartum_wellness.mp3",
            scriptText = ""
        ),

        // ── PREGNANCY LOSS (women) ───────────────────────────────────────────
        MindAudioScript(
            id = "pregnancy_loss_faith",
            topic = "pregnancy_loss",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.FEMALE,
            title = "After losing a pregnancy",
            subtitle = "God in the place of that grief",
            durationMinutes = 4,
            assetFileName = "mind_pregnancy_loss_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "pregnancy_loss_wellness",
            topic = "pregnancy_loss",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.FEMALE,
            title = "Grief after pregnancy loss",
            subtitle = "What to know and how to cope",
            durationMinutes = 3,
            assetFileName = "mind_pregnancy_loss_wellness.mp3",
            scriptText = ""
        ),

        // ── CYCLE MOOD (women) ───────────────────────────────────────────────
        MindAudioScript(
            id = "cycle_mood_faith",
            topic = "cycle_mood",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.FEMALE,
            title = "When your body takes the wheel",
            subtitle = "God, your cycle, and hard days",
            durationMinutes = 3,
            assetFileName = "mind_cycle_mood_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "cycle_mood_wellness",
            topic = "cycle_mood",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.FEMALE,
            title = "Understanding your mood through your cycle",
            subtitle = "What's happening and how to work with it",
            durationMinutes = 3,
            assetFileName = "mind_cycle_mood_wellness.mp3",
            scriptText = ""
        ),

        // ── PROVIDER PRESSURE (men) ──────────────────────────────────────────
        MindAudioScript(
            id = "provider_pressure_faith",
            topic = "provider_pressure",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.MALE,
            title = "The weight of being the one who provides",
            subtitle = "God and the pressure men carry",
            durationMinutes = 4,
            assetFileName = "mind_provider_pressure_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "provider_pressure_wellness",
            topic = "provider_pressure",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.MALE,
            title = "When the financial pressure won't stop",
            subtitle = "Stress, money, and how to cope",
            durationMinutes = 3,
            assetFileName = "mind_provider_pressure_wellness.mp3",
            scriptText = ""
        ),

        // ── OPENING UP (men) ─────────────────────────────────────────────────
        MindAudioScript(
            id = "opening_up_faith",
            topic = "opening_up",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.MALE,
            title = "What it costs to never talk about it",
            subtitle = "God, honesty, and men",
            durationMinutes = 4,
            assetFileName = "mind_opening_up_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "opening_up_wellness",
            topic = "opening_up",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.MALE,
            title = "Why men don't talk — and what to do about it",
            subtitle = "The science of men and emotional expression",
            durationMinutes = 3,
            assetFileName = "mind_opening_up_wellness.mp3",
            scriptText = ""
        ),

        // ── FATHERHOOD (men) ─────────────────────────────────────────────────
        MindAudioScript(
            id = "fatherhood_faith",
            topic = "fatherhood",
            type = MindAudioType.FAITH,
            gender = MindAudioGender.MALE,
            title = "Being a dad when you don't know what you're doing",
            subtitle = "God and fatherhood",
            durationMinutes = 4,
            assetFileName = "mind_fatherhood_faith.mp3",
            scriptText = ""
        ),
        MindAudioScript(
            id = "fatherhood_wellness",
            topic = "fatherhood",
            type = MindAudioType.WELLNESS,
            gender = MindAudioGender.MALE,
            title = "What good dads actually do",
            subtitle = "Research on what matters in fatherhood",
            durationMinutes = 3,
            assetFileName = "mind_fatherhood_wellness.mp3",
            scriptText = ""
        )
    )

    /** Topics available for all genders. */
    val universal: List<MindAudioScript>
        get() = all.filter { it.gender == MindAudioGender.ALL }

    /** Topics for women's mind screen (universal + female). */
    val forWomen: List<MindAudioScript>
        get() = all.filter { it.gender == MindAudioGender.ALL || it.gender == MindAudioGender.FEMALE }

    /** Topics for men's mind screen (universal + male). */
    val forMen: List<MindAudioScript>
        get() = all.filter { it.gender == MindAudioGender.ALL || it.gender == MindAudioGender.MALE }

    /** Distinct topics (deduplicated by topic key) for a given gender filter. */
    fun topicsFor(gender: MindAudioGender): List<String> =
        (if (gender == MindAudioGender.FEMALE) forWomen
        else if (gender == MindAudioGender.MALE) forMen
        else universal)
            .map { it.topic }
            .distinct()

    /** Get both audio types for a specific topic. */
    fun pairFor(topic: String): Pair<MindAudioScript?, MindAudioScript?> {
        val faith = all.find { it.topic == topic && it.type == MindAudioType.FAITH }
        val wellness = all.find { it.topic == topic && it.type == MindAudioType.WELLNESS }
        return Pair(faith, wellness)
    }

    /** Topic display names (shown as tab chips in the UI). */
    val topicDisplayNames: Map<String, String> = mapOf(
        "anxiety" to "Anxiety",
        "depression" to "Depression",
        "grief" to "Grief",
        "loneliness" to "Loneliness",
        "anger" to "Anger",
        "burnout" to "Burnout",
        "fear" to "Fear",
        "shame" to "Shame",
        "identity" to "Identity",
        "hopelessness" to "Hopelessness",
        "relationship_pain" to "Relationship Pain",
        "job_loss" to "Job Loss",
        "money_stress" to "Money Stress",
        "trauma" to "Trauma",
        "loss_of_faith" to "Loss of Faith",
        "postpartum" to "Postpartum",
        "pregnancy_loss" to "Pregnancy Loss",
        "cycle_mood" to "Cycle & Mood",
        "provider_pressure" to "Provider Pressure",
        "opening_up" to "Opening Up",
        "fatherhood" to "Fatherhood"
    )
}
