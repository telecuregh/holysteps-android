package com.holysteps.app.data

/**
 * Teen Mode's content profile (ages 13–17; `teen-13plus.md` §4A, TEEN-CONTRACT §3.2): which screens a teen never
 * reaches, what opens instead, which search results and listening sessions are left out, and the notification rules.
 * One switch drives it: the phone's age band is [AgeBand.TEEN]. No Android in here, so TeenProfileTest walks every
 * route on a computer.
 *
 * The same rules are applied at three levels: the app's navigation (every tap and every `navigate`), deep links and
 * notifications (they go through the same navigation), and search ([searchable]). The server refuses the social, AI and
 * money features on its side too (403 `teen_restricted`), so hiding here is never the only lock.
 */
object TeenProfile {

    /** Why a screen is hidden: the §4A area keys (the server's `hiddenAreas` / `refused`). */
    enum class Area { MENOPAUSE, FERTILITY, PREGNANCY, BABY, SEX_ACTIVITY, COUPLE, DATING, ADULT_SERMONS, ADULT_HEALTH_HUBS,
        ADULT_SCALES, KCAL_WEIGHT, LONG_FASTS, STAKES, ALCOHOL, AI, WEB_PRICES, KIDS_PROFILES, COMMUNITY, LOCATION_SHARING,
        ACCOUNT, CLOUD_BACKUP, HABITS_ADULT }

    /**
     * Every hidden route, by its first part ("live_room?ct=…" is "live_room"), with the reason. A route that isn't here
     * is open to teens. TeenProfileTest checks every route in the app is either here or in [OPEN].
     */
    val HIDDEN: Map<String, Area> = linkedMapOf(
        // AI: Faith Chat / Coach Chat, the Daily Coach's AI notes, the adaptive coach.
        "chat" to Area.AI, "coach" to Area.AI, "adaptive_coach" to Area.AI,
        // Community, contact and live (Phase 1 is solo).
        "challenges" to Area.COMMUNITY, "leagues" to Area.COMMUNITY, "faith_leagues" to Area.COMMUNITY, "duels" to Area.COMMUNITY,
        "family_relay" to Area.COMMUNITY, "cycle_circles" to Area.COMMUNITY, "testimony_wall" to Area.COMMUNITY,
        "habit_circles" to Area.COMMUNITY, "live_room" to Area.COMMUNITY, "reading_together" to Area.COMMUNITY,
        "church" to Area.COMMUNITY, "join" to Area.COMMUNITY,
        // Shareable Scripture Duel challenges: not in this version for 13-17 (owner decision; the link shows the Teen Mode page).
        "duel_challenge" to Area.COMMUNITY,
        // Location leaving the phone: Walk Safety live share and SOS-to-contacts.
        "safety" to Area.LOCATION_SHARING,
        // Partner and couple links.
        "partner_coaching" to Area.COUPLE, "her_cycle" to Area.COUPLE, "freedom_partner" to Area.COUPLE,
        // Menopause / midlife.
        "vitality" to Area.MENOPAUSE, "body" to Area.MENOPAUSE,
        // Pregnancy, postpartum, new parents, baby.
        "new_parents" to Area.PREGNANCY, "preg_tools" to Area.PREGNANCY, "np_helpers" to Area.PREGNANCY, "np_nights" to Area.PREGNANCY,
        "np_sessions" to Area.PREGNANCY, "np_session" to Area.PREGNANCY, "np_safety" to Area.PREGNANCY, "baby" to Area.BABY,
        // Fertility, ovulation, BBT and the pregnancy-test log; the adult Cycle tab (a teen gets My Cycle instead).
        "cycle" to Area.FERTILITY, "cycle_log" to Area.FERTILITY, "temperature" to Area.FERTILITY, "symptom_severity" to Area.FERTILITY,
        // Adult health hubs (Men's, Women's checkups, adult mental-health hubs, adult BP).
        "wellness_profile" to Area.ADULT_HEALTH_HUBS, "mens_health" to Area.ADULT_HEALTH_HUBS, "men_care" to Area.ADULT_HEALTH_HUBS, "women_care" to Area.ADULT_HEALTH_HUBS,
        "mind" to Area.ADULT_HEALTH_HUBS, "mind_talks" to Area.ADULT_HEALTH_HUBS, "mind_tracks" to Area.ADULT_HEALTH_HUBS,
        "mind_track" to Area.ADULT_HEALTH_HUBS, "blood_pressure" to Area.ADULT_HEALTH_HUBS, "bp_cuff" to Area.ADULT_HEALTH_HUBS, "health_helper" to Area.ADULT_HEALTH_HUBS,
        "bible_hard_days" to Area.ADULT_HEALTH_HUBS,
        // Scored adult scales (PHQ-9, GAD-7, AUDIT-C, EPDS, Calm Check scoring).
        "men_mood" to Area.ADULT_SCALES, "calm_check" to Area.ADULT_SCALES,
        // Weight, waist and body numbers.
        "numbers" to Area.KCAL_WEIGHT, "about_you" to Area.KCAL_WEIGHT, "daily_truth" to Area.ADULT_HEALTH_HUBS,
        // 12/16/24-hour food fasts (a teen gets Phone Fast and faith fasts for teens).
        "fasting" to Area.LONG_FASTS,
        // Freedom's adult journeys (alcohol, gambling, drugs), partner sharing and the site blocker (it reports to a
        // partner). A teen opens the gentle teen Freedom instead ("teen_freedom", §4A).
        "freedom" to Area.HABITS_ADULT, "freedom_urge" to Area.HABITS_ADULT, "freedom_setup" to Area.HABITS_ADULT,
        "freedom_slip" to Area.HABITS_ADULT, "freedom_settings" to Area.HABITS_ADULT, "freedom_plan" to Area.HABITS_ADULT,
        "freedom_insights" to Area.HABITS_ADULT, "freedom_block" to Area.HABITS_ADULT,
        // Website prices and checkout (a teen buys only in Google Play, with a parent's OK).
        "pricing" to Area.WEB_PRICES,
        // Kids profiles (making a child's space).
        "kids" to Area.KIDS_PROFILES, "kids_mode" to Area.KIDS_PROFILES,
        // No registered account in Phase 1, and nothing of a teen's is backed up to HolySteps.
        "account" to Area.ACCOUNT, "backup" to Area.CLOUD_BACKUP,
        // Step-milestone study cards (death, dementia, disease and depression figures): teens get their own milestones.
        "step_milestone" to Area.ADULT_HEALTH_HUBS,
    )

    /** Every route a teen may open (checked against the app's routes by TeenProfileTest). */
    val OPEN: Set<String> = setOf(
        "local_privacy", "app_lock", "imprint",
        "home", "walk", "faith", "profile", "onboarding", "devotional", "audio", "journal", "rewards", "prayer_list", "verses",
        "prayer_walk", "mindful_walk", "walk_session", "walk_live", "treadmill", "walk_summary", "walk_stats", "journeys", "form_coach",
        "coach_routine", "trends", "sanctuary", "music", "music_mine", "music_hymns", "app_update", "legal", "how_it_works",
        "health_connect", "link_computer", "bring_data", "map_privacy", "outcome_journey", "search", "sleep", "bible",
        "bible_highlights", "weekly_report", "skin_journal", "wake_alarm", "pray_about", "sermon_notes", "morning_light",
        "food_water", "habits", "strength_log", "trust", "cycle_headaches", "breath_prayer", "spatial_sanctuary",
        "tradition_practice", "walk_tracking", "breath_pace", "bible_sermons", "sermon_topics", "true_stories", "rhythms",
        "headaches", "my_reminders", "year_review", "bible_quiz", "prayer_garden", "bible_walk", "programs", "program",
        "season", "bible_studies", "ancient",
        // My Faith Family shows teens only "My groups" (no tree, no invites; TREE-CONTRACT D6).
        "faith_family",
        // Teen Mode's own screens.
        "teen_mode", "teen_cycle", "teen_body", "teen_pack", "teen_item", "teen_youth", "teen_walk_pray", "teen_phone_fast",
        "teen_seasons", "teen_plans", "teen_family", "teen_hub", "teen_freedom",
    )

    /** The first part of a route: "sanctuary/{id}" and "walk_live?go={go}" give "sanctuary" and "walk_live". */
    fun base(route: String?): String = route.orEmpty().substringBefore('?').substringBefore('/').substringBefore('#').trim().lowercase()

    /**
     * True when a teen may not open [route]. [arg] gives a route argument (the session of "sanctuary/{id}", the program of
     * "program/{id}"); with the route already filled in ("sanctuary/abc") the part after "/" is used. A route Teen Mode
     * doesn't know is hidden (fail closed): a new adult screen never slips through before it's reviewed.
     */
    fun blocks(route: String?, arg: (String) -> String? = { null }): Boolean {
        val b = base(route)
        if (b.isEmpty()) return false
        if (b in HIDDEN) return true
        if (b !in OPEN) return true
        val tail = route.orEmpty().substringBefore('?').substringAfter('/', "").takeIf { it.isNotBlank() && !it.startsWith("{") }
        return when (b) {
            "sanctuary" -> !allowsSession(arg("id") ?: tail)
            "program" -> !allowsProgram(arg("id") ?: tail)
            "outcome_journey" -> (arg("id") ?: tail).orEmpty().let { id -> ADULT_WORDS.any { id.contains(it) } }
            else -> false
        }
    }

    /**
     * What opens instead of a hidden [route]: the teen version where there is one (My Cycle for the Cycle tab and the
     * adult women's hub; Teen Body & Mind for the Men's tab and the adult health hubs; the plans sheet for teens for
     * website prices), else the "What's in Teen Mode?" page.
     */
    fun replacement(route: String?, female: Boolean = true): String = when (base(route)) {
        "cycle", "vitality", "cycle_log", "symptom_severity", "temperature" -> if (female) "teen_cycle" else "teen_body"
        "wellness_profile", "mens_health", "men_care", "women_care", "mind", "mind_talks", "mind_tracks", "mind_track", "men_mood", "calm_check",
        "blood_pressure", "bp_cuff", "numbers", "about_you", "daily_truth", "body", "health_helper" -> "teen_body"
        "fasting" -> "teen_phone_fast"
        "freedom", "freedom_urge", "freedom_setup", "freedom_slip", "freedom_settings", "freedom_plan", "freedom_insights",
        "freedom_block" -> "teen_freedom"
        "pricing" -> "teen_plans"
        "join" -> "teen_youth"
        "coach", "adaptive_coach", "step_milestone" -> "walk"
        else -> "teen_mode"
    }

    /** Words that mark an adult session, sermon or program (marriage, pregnancy, menopause, alcohol, dating…). */
    val ADULT_WORDS = listOf(
        "marriage", "married", "divorce", "spouse", "single", "dating", "romance", "infidel", "affair",
        "lust", "sex", "porn", "pregnan", "postpartum", "miscarriage", "infertil", "fertil", "conceive", "menopause",
        "perimenopause", "midlife", "baby", "newborn", "alcohol", "drink", "gambl", "widow", "new_parent", "new parent",
    )

    /** A listening session a teen may play: no menopause, relationships, new-parent, Freedom or adult mental-health talks. */
    fun allowsSession(id: String?): Boolean {
        val j = id?.trim().orEmpty()
        if (j.isEmpty()) return true
        if (TeenNarration.isTeenId(j)) return true
        if (j.startsWith("np_") || isFreedomJourney(j)) return false
        if (runCatching { MindLibrary.byId(j) != null }.getOrDefault(false)) return false
        val journey = runCatching { sanctuaryJourneyById(j) }.getOrNull()
        if (journey != null) {
            if (journey.moment == SanctuaryMoment.MENOPAUSE || journey.moment == SanctuaryMoment.RELATIONSHIPS) return false
            if (adultText("${journey.title} ${journey.subtitle}")) return false
        }
        return !adultText(j.replace('_', ' '))
    }

    /** A workout program a teen may open: not the postpartum or midlife programs. */
    fun allowsProgram(id: String?): Boolean {
        val j = id.orEmpty()
        val p = runCatching { Programs.byId(j) }.getOrNull()
        return p == null || (p.kind != ProgramKind.POSTPARTUM && p.kind != ProgramKind.MIDLIFE)
    }

    /** True when [text] reads as adult content (a whole-word-start match on [ADULT_WORDS]). */
    fun adultText(text: String): Boolean {
        val t = " " + text.lowercase().replace(Regex("[^a-z0-9 ]"), " ") + " "
        return ADULT_WORDS.any { w -> t.contains(" " + w.replace('_', ' ')) }
    }

    /** Search results a teen sees: nothing that leads to a hidden screen or an adult session. */
    fun searchable(route: String, title: String = ""): Boolean = !blocks(route) && !adultText(title)

    // ── Notifications ────────────────────────────────────────────────────────

    /** Quiet hours for teens: no notification from 10 pm until 6 am (local time on the phone). */
    const val QUIET_FROM_HOUR = 22
    const val QUIET_TO_HOUR = 6

    /** True during teen quiet hours ([hour] 0–23, local). */
    fun quietHour(hour: Int): Boolean = hour >= QUIET_FROM_HOUR || hour < QUIET_TO_HOUR

    /** What a notification is, for the teen rules. */
    enum class NoteKind {
        /** The app's own nudge to come back (streaks, "your sermon is ready", suggested walks, learned routines). Never for teens. */
        ENGAGEMENT,
        /** A reminder the teen set (prayer time, water, medicine, bedtime): allowed outside quiet hours. */
        REMINDER,
        /** The notification of something running now that the teen started (a walk, audio playing, an alarm they set). */
        ONGOING,
    }

    /** May a notification of [kind] be shown to a teen at [hour] (local)? Adults: always. */
    fun mayNotify(teen: Boolean, kind: NoteKind, hour: Int): Boolean = when {
        !teen -> true
        kind == NoteKind.ONGOING -> true
        kind == NoteKind.ENGAGEMENT -> false
        else -> !quietHour(hour)
    }

    /** A reminder time a teen may pick (minutes after midnight): never in quiet hours. Moved to 9:30 pm or 6:00 am. */
    fun reminderMinute(minute: Int): Int {
        val h = (minute / 60).mod(24)
        if (!quietHour(h)) return minute.mod(24 * 60)
        return if (h >= QUIET_FROM_HOUR) QUIET_FROM_HOUR * 60 - 30 else QUIET_TO_HOUR * 60
    }
}
