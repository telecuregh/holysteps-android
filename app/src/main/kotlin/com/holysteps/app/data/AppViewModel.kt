package com.holysteps.app.data

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.holysteps.app.billing.BillingManager
import com.holysteps.app.firebase.FirebaseAuthManager
import com.holysteps.app.firebase.FirebaseRepository
import com.holysteps.app.firebase.LicenseRedeemResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.UUID

/** Single app-wide DataStore (shared by the ViewModel and the reminder worker). */
/** Encrypted on the phone (see LocalCrypto); an unreadable file starts clean instead of crash-looping. */
val android.content.Context.holyDataStore: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
    get() = SealedStores.get(this, "holysteps_prefs")

object PrefKeys {
    // Core
    val ONBOARDING_DONE      = booleanPreferencesKey("onboarding_done")
    val ACCOUNT_PROMPT_DONE  = booleanPreferencesKey("account_prompt_done")
    val LEGAL_ACCEPTED_VERSION = stringPreferencesKey("legal_accepted_version")
    val LEGAL_SYNCED_VERSION   = stringPreferencesKey("legal_synced_version")
    val USER_NAME            = stringPreferencesKey("user_name")
    val USER_GENDER          = stringPreferencesKey("user_gender")   // "FEMALE" | "MALE"
    val CYCLE_LENGTH         = intPreferencesKey("cycle_length")
    val PERIOD_LENGTH        = intPreferencesKey("period_length")
    val LAST_PERIOD          = stringPreferencesKey("last_period")
    val STEP_GOAL            = intPreferencesKey("step_goal")
    val PRAYER_STREAK        = intPreferencesKey("prayer_streak")
    val WALK_STREAK          = intPreferencesKey("walk_streak")
    val TOTAL_STEPS          = longPreferencesKey("total_steps")
    val REWARD_POINTS        = intPreferencesKey("reward_points")
    val TODAY_STEPS          = intPreferencesKey("today_steps")
    val BIBLE_DAY            = intPreferencesKey("bible_day")
    val GARDEN_BED           = intPreferencesKey("garden_bed")
    val LAST_PRAYER_DATE     = stringPreferencesKey("last_prayer_date")
    val LAST_BIBLE_DATE      = stringPreferencesKey("last_bible_date")
    val LAST_STEP_DATE       = stringPreferencesKey("last_step_date")
    val SYMPTOMS_TODAY       = stringPreferencesKey("symptoms_today")
    val SYMPTOM_DATE         = stringPreferencesKey("symptom_date")
    val PRAYER_0_DATE        = stringPreferencesKey("prayer_0_date")
    val PRAYER_1_DATE        = stringPreferencesKey("prayer_1_date")
    val PRAYER_2_DATE        = stringPreferencesKey("prayer_2_date")
    val PRAYER_3_DATE        = stringPreferencesKey("prayer_3_date")

    // Feature 1 — Faith Chat
    val FREE_AI_QUERIES      = intPreferencesKey("free_ai_queries")
    val CHAT_HISTORY         = stringPreferencesKey("chat_history_json")  // JSON array
    val WELLNESS_CHAT_HISTORY = stringPreferencesKey("wellness_chat_history_json")  // Wellness mode keeps its own conversation

    // Feature 2 — Devotional plan
    val DEVOTIONAL_PLAN_ID   = stringPreferencesKey("devotional_plan_id")
    val DEVOTIONAL_DAY       = intPreferencesKey("devotional_day")
    val DEVOTIONAL_DATE      = stringPreferencesKey("devotional_date")

    // Feature 3 — Cycle predictions (stored as JSON)
    val CYCLE_PREDICTION     = stringPreferencesKey("cycle_prediction_json")

    // Feature 4 — Audio sessions completed today
    val AUDIO_COMPLETED_DATE = stringPreferencesKey("audio_completed_date")
    val AUDIO_COMPLETED_IDS  = stringPreferencesKey("audio_completed_ids")  // pipe-delimited

    // Feature 5 — Journal entries (stored as JSON)
    val JOURNAL_ENTRIES      = stringPreferencesKey("journal_entries_json")
    val WELLNESS_JOURNAL_ENTRIES = stringPreferencesKey("wellness_journal_entries_json")   // Wellness mode keeps its own journal

    // Premium
    val IS_PREMIUM           = booleanPreferencesKey("is_premium")
    val SUBSCRIPTION_PLAN    = stringPreferencesKey("subscription_plan")  // SubscriptionPlan.name
    val SUBSCRIPTION_TIER    = stringPreferencesKey("subscription_tier")  // PlanTier.name
    val ADMIN_GRANTED_PREMIUM = booleanPreferencesKey("admin_granted_premium")
    // The four plans' end dates and the free week, as last seen on the account (so plans work offline).
    val PLAN_ENDS_FAITH      = longPreferencesKey("plan_ends_faith")
    val PLAN_ENDS_FITNESS    = longPreferencesKey("plan_ends_fitness")
    val PLAN_ENDS_CYCLE      = longPreferencesKey("plan_ends_cycle")
    val PLAN_ENDS_WELLNESS   = longPreferencesKey("plan_ends_wellness")
    val TRIAL_USED_AT        = longPreferencesKey("trial_used_at")
    /** The free week was offered to this phone by itself and the server said no (already used): don't ask again. */
    val TRIAL_AUTO_DONE      = booleanPreferencesKey("trial_auto_done")
    // The plan clock's saved state (see PlanClock): time only moves forward, whatever the phone's clock is set to.
    val PLAN_CLOCK_MS        = longPreferencesKey("plan_clock_ms")
    val PLAN_CLOCK_ELAPSED   = longPreferencesKey("plan_clock_elapsed")
    val PLAN_CLOCK_BOOT      = intPreferencesKey("plan_clock_boot")
    val PLAN_CLOCK_SYNC      = longPreferencesKey("plan_clock_sync")
    /** Which trackers ("baby", "body") already held records when they became part of a plan; set once, on the first launch after. */
    val LEGACY_TRACKERS      = stringPreferencesKey("legacy_trackers")
    /** Streaks already carried over from another app ("prayer", "walk"): once each (see carryOverStreak). */
    val STREAKS_CARRIED      = stringPreferencesKey("streaks_carried")
    /** The website's price list as last fetched (/api/holysteps/plans), so the right prices show offline too. */
    val STORE_PRICES_JSON    = stringPreferencesKey("store_prices_json")
    // Upgrade offers at good moments (see UpgradeMoments): what was shown, when, and one waiting to show.
    val MOMENT_SHOWN         = stringPreferencesKey("moment_shown")
    val MOMENT_LAST_AT       = longPreferencesKey("moment_last_at")
    val MOMENT_PENDING       = stringPreferencesKey("moment_pending")
    /** Churches this phone counts its steps for (ids joined by ","), so the totals stay fresh without opening them. */
    val CHURCH_SHARE_IDS     = stringPreferencesKey("church_share_ids")
    val PASTOR_CHECKINS      = stringPreferencesKey("pastor_checkins")
    // Season walk days prayed ("advent_2026:3|advent_2026:4").
    val SEASON_READ          = stringPreferencesKey("season_read")
    val SEASON_DOORS         = stringPreferencesKey("season_doors")
    val SURPRISE_DATE        = stringPreferencesKey("surprise_date")
    val SURPRISE_GIFT        = stringPreferencesKey("surprise_gift")
    val QUIZ_LOG             = stringPreferencesKey("quiz_log")
    val JOURNEY_STOPS_SEEN   = stringPreferencesKey("journey_stops_seen")
    val PROGRAM_DONE         = stringPreferencesKey("program_done")   // "programId:day|..."
    val PROGRAM_DATES        = stringPreferencesKey("program_dates")  // days a program workout was done
    /** Walk through the Bible: the day it started, steps banked from days the history no longer keeps, chapters read, and the last chapter celebrated. */
    /** Sleep: the sleep timer last chosen, and the mornings after a night with a sleep story or night prayer (yyyy-MM-dd|...). */
    val SLEEP_TIMER          = intPreferencesKey("sleep_timer_min")
    val SLEEP_LISTEN_DAYS    = stringPreferencesKey("sleep_listen_days")
    val CALM_CHECKS          = stringPreferencesKey("calm_checks")
    val BREATH_PACE          = stringPreferencesKey("breath_pace")
    val MORNING_LIGHT_DAYS   = stringPreferencesKey("morning_light_days")
    val LH_POSITIVE_DAYS     = stringPreferencesKey("lh_positive_days")
    val BIBLE_TRANSLATION    = stringPreferencesKey("bible_translation")
    val BIBLE_HIGHLIGHTS     = stringPreferencesKey("bible_highlights")
    val BIBLE_LAST           = stringPreferencesKey("bible_last")
    val KIDS_PROFILES        = stringPreferencesKey("kids_profiles")
    val CYCLE_SIGNS          = stringPreferencesKey("cycle_signs")
    val PERIOD_STARTS        = stringPreferencesKey("period_starts")
    /** Every day she bled, with its flow ("yyyy-MM-dd:medium|…", see PeriodDays). PERIOD_STARTS and LAST_PERIOD are
     *  worked out from these (plus starts logged before days were kept) and written beside them for every older reader. */
    val PERIOD_DAYS          = stringPreferencesKey("period_days")
    /** Days she confirmed as the start of a new period ("Is this a new period?" → Yes): never folded into the period
     *  before, however close ("yyyy-MM-dd|…", see PeriodDays). */
    val PERIOD_NEW_STARTS    = stringPreferencesKey("period_new_starts")
    /** She paused period predictions (a long gap, stopped logging); a new period logged turns them back on. */
    val PREDICTIONS_PAUSED   = booleanPreferencesKey("predictions_paused")
    /** What today's prayer-tile marks changed, so un-marking one takes back exactly that (see PrayerUndo). */
    val PRAYER_UNDO          = stringPreferencesKey("prayer_undo")
    /** "date|the last-read date before it", so today's Bible reading marked by mistake can be taken back. */
    val BIBLE_UNDO           = stringPreferencesKey("bible_undo")
    /** Today's taps that can be taken back (UndoStack lines): prayer-request "I prayed" and manual walks. */
    val PRAYER_TAP_UNDO      = stringPreferencesKey("prayer_tap_undo")
    val MANUAL_WALK_UNDO     = stringPreferencesKey("manual_walk_undo")
    /** A season-walk day prayed today and the prayer streak as it was before it moved ("date;key;streak;last;comeback;shields;active;bonus"). */
    val SEASON_UNDO          = stringPreferencesKey("season_undo")
    val PACING_MODE          = booleanPreferencesKey("pacing_mode")
    val PACING_DAYS          = stringPreferencesKey("pacing_days")
    val BODY_CONDITIONS      = stringPreferencesKey("body_conditions")
    val BODY_DAYS            = stringPreferencesKey("body_days")
    val BODY_DOSE_TIME       = stringPreferencesKey("body_dose_time")
    val HEADACHE_LOG         = stringPreferencesKey("headache_log")
    val MM_HEADSUP_DATE      = stringPreferencesKey("mm_headsup_date")
    val PERIOD_NOTICE        = stringPreferencesKey("period_notice")   // last period notice sent ("due:<date>" / "late:<date>")
    val PREGNANCY_DUE        = stringPreferencesKey("pregnancy_due")
    val POSTPARTUM_CHECKS    = stringPreferencesKey("postpartum_checks")
    val PARTNER_SHARE_PRED   = booleanPreferencesKey("partner_share_predictions")
    val KIDS_PIN_HASH        = stringPreferencesKey("kids_pin_hash")
    val KIDS_PIN_SALT        = stringPreferencesKey("kids_pin_salt")
    val BIBLE_WALK_START     = stringPreferencesKey("bible_walk_start")
    val BIBLE_WALK_BANKED_TO = stringPreferencesKey("bible_walk_banked_to")
    val BIBLE_WALK_BANK      = longPreferencesKey("bible_walk_bank")
    val BIBLE_WALK_READ      = intPreferencesKey("bible_walk_read")
    val BIBLE_WALK_SEEN      = intPreferencesKey("bible_walk_seen")
    /** The last chapter count a "ready to read" notification was sent for (StepSync.notifyBibleWalkChapter). */
    val BIBLE_WALK_NOTIFIED  = intPreferencesKey("bible_walk_notified")
    // The weekly day of rest (DayPlan.SUNDAY / SATURDAY; 0 = none), when streaks and the step goal rest too.
    val SABBATH_DAY          = intPreferencesKey("sabbath_day")
    val STREAK_SHIELDS       = intPreferencesKey("streak_shields")
    val SHIELD_GIFT_MONTH    = stringPreferencesKey("shield_gift_month")

    // Onboarding answers
    val FAITH_STAGE          = stringPreferencesKey("faith_stage")
    val FAITH_TRADITION      = stringPreferencesKey("faith_tradition")  // FaithTradition.name
    val CONTENT_MODE         = stringPreferencesKey("content_mode")     // ContentMode.name; absent = FAITH (existing users)
    val FITNESS_FAITH        = stringPreferencesKey("fitness_faith")    // FitnessFaith.name; absent = FULL
    val WALK_GOALS           = stringPreferencesKey("walk_goals")       // WalkGoals.serialize()
    val WALK_SHOW_PACE       = booleanPreferencesKey("walk_show_pace")
    val USER_GOALS           = stringPreferencesKey("user_goals")          // pipe-delimited
    val CYCLE_REGULARITY     = stringPreferencesKey("cycle_regularity")
    val CYCLE_GOAL           = stringPreferencesKey("cycle_goal")
    val CYCLE_CONDITIONS     = stringPreferencesKey("cycle_conditions")      // pipe-delimited GynCondition.name, opt-in
    val REMINDER_TIME        = stringPreferencesKey("reminder_time")

    // Engagement
    val LIFETIME_POINTS      = intPreferencesKey("lifetime_points")
    val LAST_WALK_GOAL_DATE  = stringPreferencesKey("last_walk_goal_date")
    val ACTIVE_DAYS          = stringPreferencesKey("active_days")         // pipe-delimited dates
    val STEP_HISTORY         = stringPreferencesKey("step_history")        // date:steps|date:steps
    val PERFECT_DAY_DATE     = stringPreferencesKey("perfect_day_date")
    val PERFECT_DAYS         = intPreferencesKey("perfect_days")
    val CHECKIN_DATE         = stringPreferencesKey("checkin_date")
    val CHECKIN_ENERGY       = intPreferencesKey("checkin_energy")
    val FLOW_DATE            = stringPreferencesKey("flow_date")
    val FLOW_TODAY           = stringPreferencesKey("flow_today")
    val LAST_SENSOR_STEPS    = longPreferencesKey("last_sensor_steps")
    val DAILY_AWARD_COUNTS   = stringPreferencesKey("daily_award_counts")   // "date|key:n,key:n": caps on repeatable awards
    val BG_STEP_LEDGER       = stringPreferencesKey("bg_step_ledger")      // date:steps|date:steps, filled by StepSyncWorker while the app is closed
    val UNCOUNTED_STEPS      = stringPreferencesKey("uncounted_steps")     // date:steps|date:steps in step_history that don't count in groups (GroupSteps)
    val STEPS_OWNER          = stringPreferencesKey("steps_owner")         // the account the counted steps on this phone belong to
    val OTHER_ACCOUNT_DAYS   = stringPreferencesKey("other_account_days")  // yyyy-MM-dd|… days another account had steps on this phone before this one signed in
    val RESTORED_STEPS       = stringPreferencesKey("restored_steps")      // a restored backup's steps, waiting for its signature to be checked

    // Signature features
    val JOURNEY_ID           = stringPreferencesKey("journey_id")
    val JOURNEY_START_TOTAL  = longPreferencesKey("journey_start_total")
    val WELLNESS_JOURNEY_ID          = stringPreferencesKey("wellness_journey_id")
    val WELLNESS_JOURNEY_START_TOTAL = longPreferencesKey("wellness_journey_start_total")
    val COMPLETED_JOURNEYS   = stringPreferencesKey("completed_journeys")
    val PRAYER_REQUESTS      = stringPreferencesKey("prayer_requests_json")
    val INTENTIONS           = stringPreferencesKey("intentions_json")   // Wellness mode's own list: same shape as the prayer list
    val MEMORIZED_VERSES     = stringPreferencesKey("memorized_verses")
    val FAST_START           = longPreferencesKey("fast_start_ms")
    val FAST_GOAL_HOURS      = intPreferencesKey("fast_goal_hours")
    val FASTS_DONE           = intPreferencesKey("fasts_done")
    val PRAYER_WALKS         = intPreferencesKey("prayer_walks")
    val SYMPTOM_HISTORY      = stringPreferencesKey("symptom_history")     // date~day~a,b|...

    // Living Faith Graph — today's AI-personalized devotional reflection
    val LIVING_FAITH_DATE    = stringPreferencesKey("living_faith_date")
    val LIVING_FAITH_MESSAGE = stringPreferencesKey("living_faith_message")

    // Adaptive AI Coach — named stressors (memory), sleep quality, cached daily note
    val NAMED_STRESSORS      = stringPreferencesKey("named_stressors_json")
    val SLEEP_DATE           = stringPreferencesKey("sleep_date")
    val SLEEP_QUALITY        = stringPreferencesKey("sleep_quality")        // "poor" | "okay" | "great"
    val COACH_NOTE_DATE      = stringPreferencesKey("coach_note_date")
    val COACH_NOTE_MESSAGE   = stringPreferencesKey("coach_note_message")

    // Streak repair through service — free alternative to a purchased Streak Shield
    val SERVICE_LOG          = stringPreferencesKey("service_log_json")

    // Camera form coach — on-device rep counting, Premium-gated
    val FORM_COACH_SETS      = intPreferencesKey("form_coach_sets")
    val FORM_COACH_REPS      = intPreferencesKey("form_coach_reps")
    val FORM_COACH_LOG       = stringPreferencesKey("form_coach_log_json")

    // Real-stakes challenges — pledge tracking only, no real money ever moves
    val CHALLENGES           = stringPreferencesKey("challenges_json")

    // Firebase social features — local caches only. The Firebase UID itself is
    // NOT stored here; Firebase Auth's own SDK persists it, and is the single
    // source of truth re-read on every cold start via FirebaseAuthManager.
    val FIREBASE_DISPLAY_NAME = stringPreferencesKey("firebase_display_name")
    val DUEL_RATING            = intPreferencesKey("duel_rating")
    val LEAGUE_TIER            = intPreferencesKey("league_tier")
    val LEAGUE_ID              = stringPreferencesKey("league_id")
    val LEAGUE_ID_WEEK         = stringPreferencesKey("league_id_week")

    // Display theme
    val THEME_MODE             = stringPreferencesKey("theme_mode")

    // Life stage (women) — CYCLING | PERIMENOPAUSE | POSTMENOPAUSE, see LifeStage.kt
    val LIFE_STAGE             = stringPreferencesKey("life_stage")
    val BIRTH_YEAR             = intPreferencesKey("birth_year")
    val SHOW_ALL_CONTENT       = booleanPreferencesKey("show_all_content")
    val DISTANCE_UNIT          = stringPreferencesKey("distance_unit")

    // Walks: finished walk records (JSON), the phone's own log of what it noticed (walking/running/driving), and the
    // switches for how much it may do by itself. Everything defaults ON except what needs an extra permission.
    val WALK_RECORDS           = stringPreferencesKey("walk_records_json")
    val ACTIVITY_LOG           = stringPreferencesKey("activity_log")
    val AUTO_DETECT            = booleanPreferencesKey("auto_detect")
    val AUTO_SUGGEST           = booleanPreferencesKey("auto_suggest")
    val AUTO_TRACK             = booleanPreferencesKey("auto_track")
    val AUTO_SUGGEST_LAST_MS   = longPreferencesKey("auto_suggest_last_ms")
    val AUTO_SUGGEST_COUNT     = stringPreferencesKey("auto_suggest_count")  // yyyy-MM-dd:count
    val AUTO_COOLDOWN_UNTIL_MS = longPreferencesKey("auto_cooldown_until_ms")
    val WALK_WEIGHT_KG         = intPreferencesKey("walk_weight_kg")
    val WALK_HEIGHT_CM         = intPreferencesKey("walk_height_cm")
    val WALK_WARM_COOL         = booleanPreferencesKey("walk_warm_cool")
    val WALK_VENUE             = stringPreferencesKey("walk_venue")
    /** Prayer walk map: the last choice on the walk setup screen, reading prayers aloud, and places prayed for so far. */
    val WALK_PRAYER            = booleanPreferencesKey("walk_prayer")
    val PRAYER_ALOUD           = booleanPreferencesKey("prayer_aloud")
    val PRAYER_PLACES          = intPreferencesKey("prayer_places_total")
    val WALK_PLAN              = stringPreferencesKey("walk_plan")

    // Daily check-in history (JSON array, see Wellbeing.kt) — full local history for Trends
    val CHECKIN_HISTORY        = stringPreferencesKey("checkin_history_json")

    // Daily Coach — finished guided sessions (JSON) + date today's scripture was marked read
    val COACH_LOG              = stringPreferencesKey("coach_log_json")
    val COACH_WORD_DATE        = stringPreferencesKey("coach_word_date")

    // Audio Sanctuary — listening history + player preferences
    val SANCTUARY_LOG          = stringPreferencesKey("sanctuary_log")
    val SANCTUARY_VOICE        = stringPreferencesKey("sanctuary_voice")
    /** "Use AI features": off = no chat, no AI-written notes, nothing sent to the AI service. Default on. */
    val AI_FEATURES            = booleanPreferencesKey("ai_features_on")
    val AI_USE_MY_DATA         = booleanPreferencesKey("ai_use_my_data")
    /** The Dec 2026 AI default change was applied to this install once (AiDataUse.usedBefore). */
    val AI_DEFAULTS_SORTED     = booleanPreferencesKey("ai_defaults_sorted_2026_12")
    /** "Use my health info in coaching": off (default) = no cycle, mood, journal, prayer or ring data in any AI prompt. */
    val AI_HEALTH_CONTEXT      = booleanPreferencesKey("ai_health_context")
    val SANCTUARY_SOUNDSCAPE   = stringPreferencesKey("sanctuary_soundscape")
    val SANCTUARY_AMBIENT_VOL  = floatPreferencesKey("sanctuary_ambient_volume")
    val SANCTUARY_AFTERGLOW    = intPreferencesKey("sanctuary_afterglow_min")
    val HABIT_POINTS_DATE      = stringPreferencesKey("habit_points_date")
    /** People this person chose not to see on the wall, in comments and in reading notes (HiddenPeople JSON). */
    val HIDDEN_PEOPLE          = stringPreferencesKey("hidden_people")
    /** Opaque handle on this phone's named wall posts (for other people's "hide this person"); never the uid. */
    val WALL_KEY               = stringPreferencesKey("wall_key")
    /** The email last used for a website checkout link (Google Play build), to fill in next time. On this phone only. */
    val CHECKOUT_EMAIL         = stringPreferencesKey("checkout_email")
}

// SimpleDateFormat is not thread-safe and this file is used from several coroutine threads, so every
// access gets its own instance.
private val YMD: java.text.SimpleDateFormat get() = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)

/** Returns today's date as yyyy-MM-dd string */
/** Chat notes the app adds itself (offline, couldn't connect). They are shown, never sent to the AI as part of the conversation. */
internal const val LOCAL_NOTE_PREFIX = "local-"

fun todayString(): String =
    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

/** yyyy-MM-dd for [n] days before today. */
fun daysAgoString(n: Int): String {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_YEAR, -n)
    return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(c.time)
}

/** yyyy-MM-dd -> days since 1970-01-01 as pure calendar math (UTC), or null if invalid. Immune to time zones and DST. */
private fun ymdEpochDay(ymd: String): Long? {
    val p = ymd.trim().split("-")
    if (p.size != 3) return null
    val y = p[0].toIntOrNull() ?: return null
    val m = p[1].toIntOrNull() ?: return null
    val d = p[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null
    val c = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC"))
    c.clear()
    c.set(y, m - 1, d)
    return Math.floorDiv(c.timeInMillis, 86_400_000L)
}

/** Whole days from [from] to [to] (both yyyy-MM-dd). Returns -1 if either is blank/invalid. */
fun daysBetween(from: String, to: String): Int {
    if (from.isBlank() || to.isBlank()) return -1
    val a = ymdEpochDay(from) ?: return -1
    val b = ymdEpochDay(to) ?: return -1
    return (b - a).toInt()
}

/** Adds points to both the spendable balance and the lifetime total (used for levels). */
private fun MutablePreferences.award(pts: Int) {
    // Users from older versions have no lifetime total yet — seed it from their balance
    val lifetimeBase = this[PrefKeys.LIFETIME_POINTS] ?: (this[PrefKeys.REWARD_POINTS] ?: 0)
    this[PrefKeys.REWARD_POINTS]   = (this[PrefKeys.REWARD_POINTS] ?: 0) + pts
    this[PrefKeys.LIFETIME_POINTS] = lifetimeBase + pts
}

/** Takes back points given for a tap undone (never below zero). */
private fun MutablePreferences.unaward(pts: Int) {
    if (pts <= 0) return
    val lifetimeBase = this[PrefKeys.LIFETIME_POINTS] ?: (this[PrefKeys.REWARD_POINTS] ?: 0)
    this[PrefKeys.REWARD_POINTS]   = ((this[PrefKeys.REWARD_POINTS] ?: 0) - pts).coerceAtLeast(0)
    this[PrefKeys.LIFETIME_POINTS] = (lifetimeBase - pts).coerceAtLeast(0)
}

/** Undoes one [awardCapped] under [key] made today: gives the day's slot back and takes its [pts]. Returns the points taken. */
private fun MutablePreferences.unawardCapped(key: String, pts: Int): Int {
    val next = returnDailyAward(this[PrefKeys.DAILY_AWARD_COUNTS] ?: "", todayString(), key) ?: return 0
    this[PrefKeys.DAILY_AWARD_COUNTS] = next
    unaward(pts)
    return pts
}

/** Takes one of today's [perDay] awards under [key]; false when today's limit is already used up. */
private fun MutablePreferences.takeDaily(key: String, perDay: Int): Boolean {
    val next = takeDailyAward(this[PrefKeys.DAILY_AWARD_COUNTS] ?: "", todayString(), key, perDay) ?: return false
    this[PrefKeys.DAILY_AWARD_COUNTS] = next
    return true
}

/** Awards [pts] only while today's [perDay] limit under [key] has room. Returns the points actually awarded. */
private fun MutablePreferences.awardCapped(key: String, perDay: Int, pts: Int): Int {
    if (!takeDaily(key, perDay)) return 0
    award(pts)
    return pts
}

/** Streak bump result, so the UI can celebrate the right thing. */
private data class StreakBump(
    val newStreak: Int,
    val usedShield: Boolean,
    val changed: Boolean,
    /** A lost streak that just came back through a comeback (0 if none). */
    val restoredFrom: Int = 0,
    /** A lost streak a comeback was just opened for (0 if none). */
    val comebackStarted: Int = 0
) {
    /** The milestone bonus this bump reached. A comeback can jump past several days, so it counts the highest one crossed. */
    val milestoneBonus: Int?
        get() = if (restoredFrom > 0) STREAK_MILESTONES.filterKeys { it in (restoredFrom + 1)..newStreak }.maxByOrNull { it.key }?.value
                else STREAK_MILESTONES[newStreak]
}

/** Missed days in a row that Streak Shields can cover (one shield each), as with Duolingo's two equipped freezes. */
private const val MAX_SHIELDED_DAYS = 2

private fun comebackKey(streakKey: Preferences.Key<Int>) = stringPreferencesKey(StreakComeback.keyName(streakKey.name))

/**
 * Advances a daily streak stored under [streakKey] / [lastKey].
 *  - same day          → unchanged
 *  - consecutive day   → +1
 *  - missed 1–2 days   → saved by one Streak Shield per missed day if the user has enough, else reset to 1
 *  - missed more       → reset to 1
 */
private fun MutablePreferences.bumpStreak(
    streakKey: Preferences.Key<Int>,
    lastKey: Preferences.Key<String>,
    today: String,
    restDays: Set<String> = emptySet()
): StreakBump {
    val last = this[lastKey] ?: ""
    val current = this[streakKey] ?: 0
    if (last == today) return StreakBump(current, usedShield = false, changed = false)
    // The person's Sabbath days in between don't count: resting on the Sabbath never breaks a streak.
    val gap = DayPlan.streakGap(last, today, this[PrefKeys.SABBATH_DAY] ?: 0, restDays)
    val shields = this[PrefKeys.STREAK_SHIELDS] ?: 0
    var usedShield = false
    var broke = false
    val next = when {
        last.isBlank() || gap < 0 -> 1
        gap == 1 -> current + 1
        // Like Duolingo's streak freezes: one shield covers each missed day, up to 2 missed days in a row.
        gap - 1 in 1..MAX_SHIELDED_DAYS && shields >= gap - 1 -> { usedShield = true; this[PrefKeys.STREAK_SHIELDS] = shields - (gap - 1); current + 1 }
        else -> { broke = true; 1 }
    }
    // A long streak that broke can be won back by coming back a few days in a row (see StreakComeback).
    val comeback = StreakComeback.onBump(StreakComeback.parse(this[comebackKey(streakKey)]), current, next, broke, today, gap)
    this[comebackKey(streakKey)] = StreakComeback.serialize(comeback.record)
    this[streakKey] = comeback.streak
    this[lastKey] = today
    return StreakBump(comeback.streak, usedShield, changed = true, restoredFrom = comeback.restoredFrom, comebackStarted = comeback.started)
}

/** The streak value the user should see right now (0 if it has already broken). */
private fun displayedStreak(stored: Int, last: String, today: String, shields: Int, sabbathDay: Int = 0, restDays: Set<String> = emptySet()): Int {
    val gap = DayPlan.streakGap(last, today, sabbathDay, restDays)
    return when {
        last.isBlank() -> 0
        gap <= 1 -> stored
        gap - 1 in 1..MAX_SHIELDED_DAYS && shields >= gap - 1 -> stored   // shields will save it on the next check-in
        else -> 0
    }
}

/** Awards today's-journey points for [steps] just added to the lifetime total. Returns points and an optional event. */
private fun MutablePreferences.applyJourney(steps: Int): Pair<Int, RewardEvent?> {
    val journey = journeyById(this.activeJourneyId())
    val completed = (this[PrefKeys.COMPLETED_JOURNEYS] ?: "").split("|").filter { it.isNotBlank() }
    val award = journeyAward(
        journey, journey.id in completed,
        this[journeyStartKey()] ?: 0L, this[PrefKeys.TOTAL_STEPS] ?: 0L, steps.toLong()
    ) ?: return 0 to null
    award(award.points)
    val event = if (award.completesJourney) {
        this[PrefKeys.COMPLETED_JOURNEYS] = (completed + journey.id).distinct().joinToString("|")
        RewardEvent(points = award.points, title = "Journey complete: ${journey.title}!", emoji = journey.emoji, big = true)
    } else {
        RewardEvent(points = award.points, title = "You reached ${award.lastStopName}", emoji = "📍", big = true)
    }
    return award.points to event
}

/**
 * Rest days that don't break the walking streak: pacing rest days (while pacing mode is on) and Body & energy flare,
 * empty-energy and severe-pain days (while the tracker is on).
 */
private fun Preferences.pacingRestDays(): Set<String> {
    val pacing = if (this[PrefKeys.PACING_MODE] == true) Pacing.restDays(Pacing.parse(this[PrefKeys.PACING_DAYS])) else emptySet()
    val body = if (BodyEnergy.parseConditions(this[PrefKeys.BODY_CONDITIONS]).isNotEmpty()) BodyEnergy.restDays(BodyEnergy.parse(this[PrefKeys.BODY_DAYS])) else emptySet()
    return if (body.isEmpty()) pacing else pacing + body
}

/**
 * Awards the daily step-goal points and advances the walking streak for [date]. Returns points and an optional event.
 *
 * Patent design-around P2 (Nike streak-reward family US 9,375,608 / 11,735,308 / 11,749,395 / 11,798,673; audit
 * report 11 §3.2): the step-goal streak is a plain running counter. Every goal day earns the same flat
 * [StreakRewards.WALK_GOAL_DAY_POINTS], with no bonus points, pop-up or upgrade moment when the streak reaches a set
 * number of days, and a comeback that restores it is silent (the counter on screen shows it). Prayer, practice and
 * check-in streaks are not athletic activity and keep their milestones.
 */
private fun MutablePreferences.awardWalkGoal(date: String): Pair<Int, RewardEvent?> {
    val pts = StreakRewards.walkGoalDayPoints()
    val bump = bumpStreak(PrefKeys.WALK_STREAK, PrefKeys.LAST_WALK_GOAL_DATE, date, pacingRestDays())
    // Only the "how to win it back" hint after a break; never a celebration for reaching a number of goal days.
    val event = if (bump.changed && bump.restoredFrom == 0 && bump.comebackStarted > 0)
        RewardEvent(points = 0, title = "Hit your goal ${StreakComeback.DAYS_TO_RETURN - 1} more days in a row to win back your ${bump.comebackStarted}-day streak", emoji = "💪")
    else null
    award(pts)
    return pts to event
}

internal fun parseStepHistory(raw: String): Map<String, Int> =
    raw.split("|").mapNotNull {
        val p = it.split(":")
        if (p.size == 2) p[0] to (p[1].toIntOrNull() ?: 0) else null
    }.toMap()

internal fun serializeStepHistory(map: Map<String, Int>): String =
    // 400 days (was 30) so Life & Health Trends can compare steps against check-ins over 90 days.
    map.entries.sortedBy { it.key }.takeLast(400).joinToString("|") { "${it.key}:${it.value}" }

private fun parseSymptomHistory(raw: String): List<SymptomLog> =
    raw.split("|").mapNotNull {
        val p = it.split("~")
        if (p.size == 3 && p[0].isNotBlank())
            SymptomLog(p[0], p[1].toIntOrNull() ?: 0, p[2].split(",").filter { s -> s.isNotBlank() }.toSet())
        else null
    }

private fun serializeSymptomHistory(list: List<SymptomLog>): String =
    list.sortedBy { it.date }.takeLast(180)
        .joinToString("|") { "${it.date}~${it.cycleDay}~${it.symptoms.joinToString(",")}" }

private val STREAK_MILESTONES = mapOf(3 to 15, 7 to 50, 14 to 75, 30 to 150, 60 to 250, 100 to 500, 365 to 1000)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val dataStore = app.applicationContext.holyDataStore
    // Declared before init: the startup collectors call evaluateMoments() at once, and a field declared further
    // down would still be null then (it crashed 1.4.204 on launch).
    private val momentMutex = kotlinx.coroutines.sync.Mutex()
    private val habitProgressSent = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Int>>()
    private var partnerLinksUid = ""
    private val dayTick = MutableStateFlow(0)

    private val _state = MutableStateFlow(AppState())

    private var dailyVerseJob: Job? = null
    /** Reads today's verse from the user's downloaded Bible, then shows it (see [DailyVerseText]). */
    private fun refreshDailyVerse(translationId: String, kjv: DailyVerse) {
        if (dailyVerseJob?.isActive == true) return
        dailyVerseJob = viewModelScope.launch {
            val v = DailyVerseText.resolve(getApplication(), translationId, kjv)
            if (v != kjv) _state.update { if (it.dailyVerse == kjv && it.bibleTranslationId() == translationId) it.copy(dailyVerse = v) else it }
        }
    }
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val _tampered = MutableStateFlow(false)
    val tampered: StateFlow<Boolean> = _tampered.asStateFlow()

    /** Trackers this phone keeps without a plan because it already held their records (null until read). */
    private val _legacyTrackers = MutableStateFlow<Set<String>?>(null)
    val legacyTrackers: StateFlow<Set<String>?> = _legacyTrackers.asStateFlow()
    /** True once the account has arrived from the server in this launch. */
    @Volatile private var userDocSeen = false

    /** Goes up each time the website's prices are applied (see [refreshStorePrices]); screens that show prices watch it. */
    private val _priceVersion = MutableStateFlow(0)
    val priceVersion: StateFlow<Int> = _priceVersion.asStateFlow()
    /** The uptime counter when the prices were last fetched (0 = not in this launch). */
    @Volatile private var pricesFetchedAt = 0L

    // Guard so the perfect-day award is only launched once per day
    private var perfectDayAwardLaunchedFor: String = ""

    // Guard so the Living Faith Graph devotional is only generated once per day
    private var livingFaithRefreshLaunchedFor: String = ""

    // Guard so the Adaptive Coach note is only generated once per day
    private var coachNoteRefreshLaunchedFor: String = ""

    // Guard so challenge progress is only advanced (credited/failed/succeeded) once per day
    private var challengesAdvancedFor: String = ""

    // Real Google Play Billing — one connection for the lifetime of the ViewModel
    private val billingManager = BillingManager(app.applicationContext)

    // Firebase — anonymous auth identity + Firestore repository for every
    // social feature (Leagues, Faith Leagues, Duels, Family Relay, Partner
    // Coaching, Cycle Circles). See firebase/ package + app/firestore.rules.
    private val authManager = FirebaseAuthManager(app.applicationContext)
    private val repo = FirebaseRepository()

    private val _leagues = MutableStateFlow(LeagueUiState(
        joined = LeagueConsent.inLeague(app), askKeep = LeagueConsent.askingToKeep(app),
        showName = LeagueConsent.showName(app), nickname = LeagueConsent.nickname(app)))
    val leagues: StateFlow<LeagueUiState> = _leagues.asStateFlow()

    private val _faithLeagues = MutableStateFlow(FaithLeagueUiState())
    val faithLeagues: StateFlow<FaithLeagueUiState> = _faithLeagues.asStateFlow()

    private val _duels = MutableStateFlow(DuelUiState())
    val duels: StateFlow<DuelUiState> = _duels.asStateFlow()

    private val _familyRelay = MutableStateFlow(FamilyRelayUiState())
    val familyRelay: StateFlow<FamilyRelayUiState> = _familyRelay.asStateFlow()

    private val _partnerCoaching = MutableStateFlow(PartnerCoachingUiState())
    val partnerCoaching: StateFlow<PartnerCoachingUiState> = _partnerCoaching.asStateFlow()

    private val _cycleCircles = MutableStateFlow(CycleCircleUiState())
    val cycleCircles: StateFlow<CycleCircleUiState> = _cycleCircles.asStateFlow()

    private val _habitCircles = MutableStateFlow(HabitCircleUiState())
    val habitCircles: StateFlow<HabitCircleUiState> = _habitCircles.asStateFlow()
    private var habitObserveJob: Job? = null
    private var observedHabitId = ""
    private var habitCirclesLoaded = false
    /** "date|circleId" pairs already auto-checked this process, so a state change can't double-write. */
    private val habitAutoChecked = mutableSetOf<String>()
    /** Newly joined circles waiting for their sealed metadata, used only to increment an anonymous campaign count. */
    private val pendingHabitJoinAnalytics = mutableSetOf<String>()

    // ── Friend streaks: one live summary per two-person streak, for the Faith tab card ──
    private val _friendStreaks = MutableStateFlow<List<FriendStreakInfo>>(emptyList())
    val friendStreaks: StateFlow<List<FriendStreakInfo>> = _friendStreaks.asStateFlow()
    private val friendJobs = mutableMapOf<String, kotlinx.coroutines.Job>()
    private val friendMembers = java.util.concurrent.ConcurrentHashMap<String, Map<String, HabitMemberDoc>>()
    private val friendCheckins = java.util.concurrent.ConcurrentHashMap<String, List<HabitCheckinDoc>>()

    private val _testimonyWall = MutableStateFlow(TestimonyUiState())
    val testimonyWall: StateFlow<TestimonyUiState> = _testimonyWall.asStateFlow()
    private var testimonyCommentsJob: kotlinx.coroutines.Job? = null

    // Guard so each collaborative group only has its week rolled over once per
    // process lifetime per id (rollover is also safely idempotent server-side,
    // this just avoids redundant writes from a single client).
    private val weekRolledOverFor = mutableSetOf<String>()

    // Duels: the live listener job for whichever duel is currently open, and a
    // guard so a round's score/advance logic is only pushed once per client.
    private var duelObserveJob: Job? = null
    private val duelRoundAdvancedFor = mutableSetOf<String>()

    private var socialFeaturesLoaded = false

    /** A screen to open from outside the UI (e.g. tapping the Sanctuary playback notification). */
    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()
    /** The license code and end date the account showed last, so a purchase landing from elsewhere is announced once. */
    private var lastSeenLicense: Pair<String, Long>? = null
    /** License code → the plan it switches on, read once per code. */
    private val licenseTiers = mutableMapOf<String, Int>()

    fun openRoute(route: String?) {
        if (route.isNullOrBlank()) return
        if (route == "plans") { showPaywall(PaywallReason.GENERIC); return }      // from the "your plan ends soon" reminder
        _pendingRoute.value = route
    }
    fun consumePendingRoute() { _pendingRoute.value = null }

    /** The daily check-in sheet can be opened from any screen (Home, Coach, Trends, reminders). */
    private val _showCheckIn = MutableStateFlow(false)
    val showCheckIn: StateFlow<Boolean> = _showCheckIn.asStateFlow()
    fun openCheckIn() { _showCheckIn.value = true }
    fun closeCheckIn() { _showCheckIn.value = false }

    init {
        // AI defaults changed (off for new people). Someone who already used AI keeps it on, saved once so it no longer
        // depends on their chat history; "Use my data with AI" starts off for them, and they are told so once.
        viewModelScope.launch {
            var tell = false
            runCatching {
                dataStore.edit { p ->
                    if (p[PrefKeys.AI_DEFAULTS_SORTED] != true) {
                        if (p[PrefKeys.AI_FEATURES] == null && AiDataUse.usedBefore(p[PrefKeys.CHAT_HISTORY], p[PrefKeys.WELLNESS_CHAT_HISTORY], p[PrefKeys.COACH_NOTE_DATE])) {
                            p[PrefKeys.AI_FEATURES] = true
                            tell = p[PrefKeys.AI_USE_MY_DATA] == null
                        }
                        p[PrefKeys.AI_DEFAULTS_SORTED] = true
                    }
                    // No memory between chats (teen legal package §4.2): a conversation saved by an older version is
                    // deleted once the AI choice above no longer depends on it. Nothing is saved from now on.
                    if (p.contains(PrefKeys.CHAT_HISTORY)) p.remove(PrefKeys.CHAT_HISTORY)
                    if (p.contains(PrefKeys.WELLNESS_CHAT_HISTORY)) p.remove(PrefKeys.WELLNESS_CHAT_HISTORY)
                }
            }
            if (tell) notice(AiDataUse.KEPT_ON_NOTICE)
        }
        // A free listener who plays a paid recording is shown the plans, never asked to sign in.
        viewModelScope.launch { com.holysteps.app.audio.SanctuaryEngine.planNeeded.collect { showPaywall(PaywallReason.PREMIUM_AUDIO) } }
        // Before this phone signs in to another account: take the old identity's row out of this week's league
        // (see Account.beforeIdentityChange). The new account joins on its own the next time Leagues loads.
        com.holysteps.app.data.Account.beforeIdentityChange = {
            val oldUid = authManager.currentUidOrNull().orEmpty()
            val leagueId = _leagues.value.leagueId.ifBlank { dataStore.data.first()[PrefKeys.LEAGUE_ID].orEmpty() }
            if (oldUid.isNotBlank() && leagueId.isNotBlank()) repo.leaveLeague(leagueId, oldUid)
            dataStore.edit { it.remove(PrefKeys.LEAGUE_ID); it.remove(PrefKeys.LEAGUE_ID_WEEK) }
            _leagues.update { it.copy(leagueId = "", standings = emptyList()) }
        }
        // The gold-glass preview switch became the Gold theme: carry anyone who had it on across, once.
        if (com.holysteps.app.ui.theme.GoldLook.isOn(getApplication())) {
            com.holysteps.app.ui.theme.GoldLook.set(getApplication(), false)
            setThemeMode(ThemeMode.DARK)
        }
        startChurchStepLoop()
        // Upgrade offers at good moments: re-checked whenever a streak, the devotional day or the plans change, and when
        // the server answers about the free week (cards wait for that answer).
        viewModelScope.launch {
            _state.map { s -> listOf(s.loaded, s.hasCompletedOnboarding, s.walkStreakDays, s.prayerStreakDays, s.devotionalDay,
                s.user.trialUsedAt, s.planClock, s.firebaseUid.isNotBlank(), s.trialChecked, s.trialBlocked != null, s.trialBusy) }
                .distinctUntilChanged()
                .collect { evaluateMoments() }
        }
        // The latest ring or watch reading, for the coach, the day's plan, the Cycle and Wellness tabs and Trends.
        viewModelScope.launch {
            com.holysteps.app.health.HealthSync.ui.collect { ui ->
                val snap = if (ui.connected) ui.snapshot else null
                if (_state.value.health != snap) _state.update { it.copy(health = snap) }
            }
        }
        // A Sanctuary journey finishing (even with the screen off) logs the session.
        com.holysteps.app.audio.SanctuaryEngine.onJourneyCompleted = { id -> completeAudioSession(id) }

        // Live connectivity — drives AppState.isOffline so every screen that
        // waits on Firebase or the AI chat backend can show an honest
        // "offline — will sync" state instead of a spinner that never resolves.
        viewModelScope.launch {
            ConnectivityObserver.observe(app.applicationContext).collect { online ->
                _state.update { it.copy(isOffline = !online) }
                // Back online: finish any account step that waited for the internet.
                if (online) runCatching { com.holysteps.app.data.Account.sync(app.applicationContext) }
                // A plan that didn't come over with a restore yet (PlanClaim): try again, quietly.
                if (online) viewModelScope.launch { runCatching { com.holysteps.app.data.PlanClaim.retryPending(app.applicationContext) } }
                if (online) refreshStorePrices()
            }
        }

        // Plans are measured against a clock that only moves forward (see PlanClock), a phone that held tracker
        // records before they were part of a plan keeps them, and a new person's free week starts by itself (it is
        // never offered as a button: the server says whether this account on this phone can still have it).
        viewModelScope.launch { runPlanClock() }
        viewModelScope.launch { loadLegacyTrackers() }
        viewModelScope.launch { checkTrialWhenReady() }
        // Prices and discounts are set in the admin console: show the last ones fetched at once, then fetch again.
        viewModelScope.launch {
            val kept = dataStore.data.first()[PrefKeys.STORE_PRICES_JSON]
            if (!kept.isNullOrBlank()) applyStorePrices(kept)
            refreshStorePrices()
        }

        // A grayed-out paid tile or row was tapped somewhere (PlansSheet): open the plans for that feature.
        viewModelScope.launch { PlansSheet.requests.collect { showPaywall(it) } }

        // Reflect what Google Play actually says the user owns — purchases, cancellations,
        // restores, and shield consumption all flow through here, never a local fake-unlock.
        viewModelScope.launch {
            billingManager.events.collect { event ->
                when (event) {
                    is BillingManager.PurchaseEvent.PremiumUnlocked -> {
                        // A tier product names its plan; one of the three old products (or an unknown one) counts as the top plan.
                        val unlimitedAi = effectiveRank(true, event.tier) >= Feature.AI_UNLIMITED.minTier.rank
                        dataStore.edit { prefs ->
                            prefs[PrefKeys.IS_PREMIUM]        = true
                            if (event.plan != null) prefs[PrefKeys.SUBSCRIPTION_PLAN] = event.plan.name else prefs.remove(PrefKeys.SUBSCRIPTION_PLAN)
                            if (event.tier != null) prefs[PrefKeys.SUBSCRIPTION_TIER] = event.tier.name else prefs.remove(PrefKeys.SUBSCRIPTION_TIER)
                            if (unlimitedAi) prefs[PrefKeys.FREE_AI_QUERIES] = 999
                        }
                        val planName = (event.tier ?: PlanTier.MAXIMUM).nameFor(_state.value.user.contentMode.isFaith)
                        _state.update {
                            it.copy(
                                user = it.user.copy(isPremium = true, subscriptionPlan = event.plan, subscriptionTier = event.tier),
                                freeAiQueriesLeft = if (unlimitedAi) 999 else it.freeAiQueriesLeft,
                                // A restore keeps the plans screen open, so its result can be read there.
                                showPaywall = if (it.billingRestoring) it.showPaywall else false,
                                billingRestoring = false,
                                billingMessage = "You're on $planName! Welcome to HolySteps 🎉"
                            )
                        }
                        // Have the server check the purchase with Google and record it on the account. The app can no
                        // longer write its own premium flag; if the server says this purchase isn't real, take it back.
                        if (event.purchaseToken.isNotBlank()) {
                            viewModelScope.launch {
                                when (Entitlements.sync(listOf(event.productId to event.purchaseToken))) {
                                    Entitlements.Result.NotPremium -> revokeLapsedSubscription()
                                    else -> Unit   // confirmed, or couldn't tell right now: leave things as they are
                                }
                            }
                        }
                    }
                    is BillingManager.PurchaseEvent.ShieldsGranted -> {
                        val newBalance = (_state.value.streakShieldBalance + event.count).coerceAtMost(99)
                        dataStore.edit { prefs -> prefs[PrefKeys.STREAK_SHIELDS] = newBalance }
                        _state.update {
                            it.copy(
                                streakShieldBalance = newBalance,
                                user = it.user.copy(streakShields = newBalance),
                                showStreakShieldStore = false,
                                billingRestoring = false,
                                billingMessage = "+${event.count} streak shield${if (event.count == 1) "" else "s"} added 🛡️"
                            )
                        }
                    }
                    is BillingManager.PurchaseEvent.Failed -> {
                        _state.update { it.copy(billingRestoring = false, billingMessage = event.message) }
                    }
                    BillingManager.PurchaseEvent.Cancelled -> {
                        _state.update { it.copy(billingRestoring = false) }
                    }
                    BillingManager.PurchaseEvent.Pending -> {
                        _state.update {
                            it.copy(
                                billingRestoring = false,
                                billingMessage = "Purchase pending — you'll be upgraded once it completes."
                            )
                        }
                    }
                    BillingManager.PurchaseEvent.Lapsed -> revokeLapsedSubscription()
                    is BillingManager.PurchaseEvent.PlayPlansOwned -> onPlayPlansOwned(event.purchases, event.fresh)
                    BillingManager.PurchaseEvent.NoActiveEntitlement -> {
                        _state.update {
                            it.copy(
                                billingRestoring = false,
                                billingMessage = RESTORE_NOTHING_FOUND
                            )
                        }
                        // Explicit restore found nothing active — if the profile still says
                        // premium, a subscription lapsed since last launch; reflect that.
                        // But never clear a comp grant an admin made from the console: Play
                        // Billing has no idea that access exists, so "no entitlement" here
                        // just means "no *purchased* entitlement" — see
                        // observeOwnPremiumGrant() below, which is the only thing allowed
                        // to turn adminGrantedPremium off.
                        revokeLapsedSubscription()
                    }
                }
            }
        }

        // Live-follows this account's own /users/{uid} doc purely for the
        // admin-console-granted comp-access flag — adminGrantedPremium can only
        // be set or cleared by the admin console (Admin SDK, firestore.rules
        // blocks the client from writing it on its own doc), so the client has
        // no local source of truth for it and must take the server's word.
        // Google Play Billing's own PremiumUnlocked/NoActiveEntitlement events
        // (above) are the source of truth for a real subscription and keep
        // working exactly as before; this block only ever asserts premium
        // access that Play Billing itself hasn't already granted, and only
        // withdraws it when the server says the grant itself ended.
        viewModelScope.launch {
            authManager.uid.filterNotNull()
                .flatMapLatest { uid -> repo.observeUser(uid) }
                // Look again when a license's end date comes, even with nothing new from the server (or offline).
                .flatMapLatest { doc ->
                    flow {
                        emit(doc)
                        // Again whenever a license or one of the four plans ends, so what's open changes on time.
                        while (true) {
                            val now = PlanClock.now()
                            val next = listOf(doc?.premiumExpiresAt ?: 0L, doc?.planEnds()?.nextEnd(now) ?: 0L).filter { it > now }.minOrNull() ?: break
                            val wait = next - now
                            if (wait >= 60L * WebStore.DAY_MS) break
                            delay(wait + 1_000L)
                            emit(doc)
                        }
                    }
                }
                .collect { doc ->
                    if (doc == null) return@collect
                    val now = PlanClock.now()
                    val acct = WebStore.Account(
                        isPremium = doc.isPremium, adminGrantedPremium = doc.adminGrantedPremium,
                        redeemedLicenseCode = doc.redeemedLicenseCode, subscriptionTier = doc.subscriptionTier,
                        premiumExpiresAt = doc.premiumExpiresAt, playExpiresAt = doc.playExpiresAt,
                        trialUsedAt = doc.trialUsedAt
                    )
                    // A license or an admin grant that hasn't ended. Its own plan counts (0 = everything).
                    val serverGrant = WebStore.grantActive(acct, now)
                    _state.update { it.copy(planAccount = acct, planClock = now) }
                    syncPlanEnds(doc, now)
                    userDocSeen = true
                    refreshPlanSponsor(doc.redeemedLicenseCode)
                    refreshSharedPlan(doc.planLicenseCode)
                    // A redeemed code's plan comes from the code itself: older redemptions didn't record it on the
                    // account, which may still show a plan from an earlier Play subscription.
                    val grantRank = if (serverGrant && doc.subscriptionPlan == "license" && doc.redeemedLicenseCode.isNotBlank())
                        licenseTiers[doc.redeemedLicenseCode]
                            ?: repo.licenseTierOf(doc.redeemedLicenseCode)?.also { licenseTiers[doc.redeemedLicenseCode] = it }
                            ?: doc.subscriptionTier
                    else doc.subscriptionTier
                    syncPlanReminder(doc, serverGrant, grantRank, now)
                    if (serverGrant) grantMonthlyShields()
                    // A purchase that just landed (the website checkout, or a code redeemed on another phone): say so.
                    val license = doc.redeemedLicenseCode to doc.premiumExpiresAt
                    val seen = lastSeenLicense
                    lastSeenLicense = license
                    if (seen != null && seen != license && serverGrant && doc.redeemedLicenseCode.isNotBlank()) announcePlan(doc)

                    val wasGranted = _state.value.user.adminGrantedPremium
                    // The server ended an older Play subscription (a refund, cancellation or expiry notice from Google):
                    // ask Play on this phone again, which closes the older tier here unless Play still shows it active.
                    val localUser = _state.value.user
                    val recheckKey = doc.playExpiresAt to doc.isPremium
                    if (OlderPlayTier.needsPlayRecheck(localUser.isPremium, wasGranted || serverGrant, acct, now) && recheckKey != lastPlayRecheck) {
                        lastPlayRecheck = recheckKey
                        viewModelScope.launch { billingManager.restorePurchases(explicit = false) }
                    }
                    // Always keep the local flag in sync with the server first, win or
                    // lose — this must happen even when isPremium was already true for
                    // some other reason (a real subscription), or a later subscription
                    // lapse would wrongly downgrade a user an admin separately comped.
                    if (serverGrant != wasGranted) {
                        dataStore.edit { prefs -> prefs[PrefKeys.ADMIN_GRANTED_PREMIUM] = serverGrant }
                        _state.update { it.copy(user = it.user.copy(adminGrantedPremium = serverGrant)) }
                    }
                    val cur = _state.value.user
                    // The grant's own plan, unless an older Play subscription is to a higher one.
                    val target = WebStore.combinedTier(PlanTier.fromRank(grantRank), if (cur.subscriptionPlan != null) cur.subscriptionTier else null)
                    if (serverGrant && (!cur.isPremium || cur.subscriptionTier != target)) {
                        dataStore.edit { prefs ->
                            prefs[PrefKeys.IS_PREMIUM] = true
                            if (target != null) prefs[PrefKeys.SUBSCRIPTION_TIER] = target.name else prefs.remove(PrefKeys.SUBSCRIPTION_TIER)
                        }
                        _state.update { it.copy(user = it.user.copy(isPremium = true, subscriptionTier = target)) }
                    } else if (!serverGrant && wasGranted && cur.isPremium) {
                        // The grant ended (its date came, a refund, or an admin took it back) and it was, as far as
                        // this device knew, the reason isPremium was true. Assume it's gone, then let Play Billing's
                        // own purchase query prove otherwise if this account separately has a real subscription —
                        // restorePurchases(explicit = false) only acts when it finds one.
                        dataStore.edit { prefs ->
                            prefs[PrefKeys.IS_PREMIUM] = false
                            prefs.remove(PrefKeys.SUBSCRIPTION_PLAN)
                            prefs.remove(PrefKeys.SUBSCRIPTION_TIER)
                        }
                        _state.update { it.copy(user = it.user.copy(isPremium = false, subscriptionPlan = null, subscriptionTier = null)) }
                        viewModelScope.launch { billingManager.restorePurchases(explicit = false) }
                    }
                }
        }

        // Firebase anonymous identity — as soon as a UID is available, seed a
        // display name (from the user's chosen name, or a friendly default)
        // the first time, and keep the public /users/{uid} profile in sync so
        // leaderboards and duel matchmaking always see current data.
        viewModelScope.launch {
            authManager.uid.filterNotNull().collect { uid ->
                _state.update { it.copy(firebaseUid = uid) }
                // Steps counted on this phone belong to the account that was signed in when they were counted. For
                // another account they show in the day but don't count in groups, or the same walk would count twice.
                try {
                    dataStore.edit { prefs ->
                        val owner = prefs[PrefKeys.STEPS_OWNER] ?: ""
                        if (owner == uid) return@edit
                        if (owner.isNotBlank()) {
                            val today = todayString()
                            val running = if ((prefs[PrefKeys.LAST_STEP_DATE] ?: "") == today) prefs[PrefKeys.TODAY_STEPS] ?: 0 else 0
                            val history = parseStepHistory(prefs[PrefKeys.STEP_HISTORY] ?: "").let { h -> h + (today to maxOf(h[today] ?: 0, running)) }
                            val theirs = GroupSteps.disown(history, parseStepLedger(prefs[PrefKeys.BG_STEP_LEDGER] ?: ""))
                            prefs[PrefKeys.UNCOUNTED_STEPS] = serializeStepHistory(theirs)
                            // The last days of it, by date: a ring or watch can't make those count for this account either.
                            prefs[PrefKeys.OTHER_ACCOUNT_DAYS] = theirs.keys.sorted().takeLast(10).joinToString("|")
                            prefs.remove(PrefKeys.RESTORED_STEPS)
                        }
                        prefs[PrefKeys.STEPS_OWNER] = uid
                    }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {}
                // What this phone's own checks saw, and proof that it is the real app on a real phone: the answer is
                // this account's allowance on leaderboards and the key its step totals are signed with (StepTrust).
                viewModelScope.launch {
                    com.holysteps.app.security.TrustReporter.report(getApplication())
                    settleRestoredSteps()
                }
                try { syncLegalConsent() } catch (_: Exception) {}
                // The account keeps the name it already has: a fresh install (new phone, cleared data) has no name saved
                // yet and would otherwise make up a new one and write it over the account's real one.
                val serverName = try { repo.readPublicProfileOnce(uid)?.displayName.orEmpty().trim() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { "" }
                var name = serverName.ifBlank { _state.value.firebaseDisplayName }
                if (serverName.isNotBlank() && serverName != _state.value.firebaseDisplayName) {
                    dataStore.edit { prefs -> prefs[PrefKeys.FIREBASE_DISPLAY_NAME] = serverName }
                }
                if (name.isBlank()) {
                    // A tag from the account ID (about 1.7 million combinations) instead of a random 4 digits (9,000), which
                    // already gave two players the same name in one league.
                    val tag = uid.filter { it.isLetterOrDigit() }.takeLast(4).uppercase().ifBlank { "${(1000..9999).random()}" }
                    name = _state.value.user.name.ifBlank { "${if (_state.value.user.contentMode.isFaith) "Believer" else "Member"}$tag" }
                    dataStore.edit { prefs -> prefs[PrefKeys.FIREBASE_DISPLAY_NAME] = name }
                }
                try {
                    // No step totals or prayer streak on the account any more (S15, ProfileFields); what earlier versions
                    // sent is deleted once.
                    val clearTotals = !LeagueConsent.oldTotalsDeleted(getApplication(), uid)
                    repo.upsertPublicProfile(
                        uid,
                        PublicUserDoc(
                            displayName = name,
                            duelRating = _state.value.duelRating,
                            lastActiveAt = System.currentTimeMillis(),
                            appVersion = com.holysteps.app.BuildConfig.VERSION_NAME,
                            adultConfirmed = WebStakes.adult(_state.value.user.birthYear)
                        ),
                        clearOldTotals = clearTotals
                    )
                    if (clearTotals) LeagueConsent.markOldTotalsDeleted(getApplication(), uid)
                } catch (_: Exception) { /* offline — local cache already has what's needed */ }

                // Bring every social feature's live state up as soon as we have an
                // identity, so a screen the user opens already has fresh data
                // rather than loading from a cold start. Guarded to run once —
                // uid is stable for the life of the install under anonymous auth.
                if (!socialFeaturesLoaded) {
                    socialFeaturesLoaded = true
                    // Leagues are opt-in (LeagueConsent): only someone who joined is loaded. Someone who was already
                    // playing keeps their place and level, shown as their nickname, until they answer "Keep competing in
                    // leagues?"; an account placed in a league automatically that never played is taken out of it, once.
                    if (LeagueConsent.optedIn(getApplication())) loadLeague()
                    else viewModelScope.launch {
                        val asking = LeagueConsent.sortEarlierMembers(getApplication(), uid) { leagueId ->
                            repo.setLeagueOptIn(uid, false)
                            if (leagueId != null) repo.leaveLeague(leagueId, uid)
                        }
                        if (asking) {
                            _leagues.update { it.copy(joined = true, askKeep = true) }
                            loadLeague()
                        }
                    }
                    loadMyFaithLeagues()
                    startMissionStepSync()
                    observeMyExistingDuel()
                    loadMyFamilyRelay()
                    loadMyPartnerLinks()
                    loadMyCycleCircles()
                    loadMyHabitCircles()
                    loadTestimonyWall()
                }
            }
        }

        verifySignature(app)
        viewModelScope.launch { drainStepLedger() }
        viewModelScope.launch {
            // dayTick makes the state rebuild when the calendar day changes (midnight, time zone, clock change)
            // even though no stored value changed, so "today" never goes stale while the app stays open.
            // BirthControl.version too: choosing a hormonal method changes the phase and what the Cycle tab shows.
            combine(dataStore.data.catch { emit(emptyPreferences()) }, dayTick, BirthControl.version) { prefs, _, _ -> prefs }.collect { prefs ->
                val today = todayString()
                val cal = Calendar.getInstance()
                val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
                // Today's verse in the user's Bible translation (worked out once a day off the main thread; KJV until then).
                val kjvVerse = DAILY_VERSES[dayOfYear % DAILY_VERSES.size]
                val verseTid = (prefs[PrefKeys.BIBLE_TRANSLATION] ?: "").ifBlank { "KJV" }
                val verse = DailyVerseText.cached(getApplication(), verseTid, kjvVerse) ?: kjvVerse.also { refreshDailyVerse(verseTid, kjvVerse) }

                val name         = prefs[PrefKeys.USER_NAME] ?: ""
                val genderStr    = prefs[PrefKeys.USER_GENDER] ?: "UNSET"
                val gender       = try { UserGender.valueOf(genderStr) } catch (_: Exception) { UserGender.UNSET }
                val cycleLen     = prefs[PrefKeys.CYCLE_LENGTH] ?: 28
                val periodLen    = prefs[PrefKeys.PERIOD_LENGTH] ?: 5
                // Days of one period logged as separate starts (before SAME_PERIOD_DAYS) count from the first of them.
                // Once period days are kept, LAST_PERIOD is the latest start exactly as worked out when it was saved (a
                // confirmed new period included), so it isn't folded again here. Older data without days keeps the repair.
                val keptDays = !prefs[PrefKeys.PERIOD_DAYS].isNullOrBlank() || !prefs[PrefKeys.PERIOD_NEW_STARTS].isNullOrBlank()
                val lastPeriod   = if (keptDays) (prefs[PrefKeys.LAST_PERIOD] ?: "").takeIf { it.length == 10 } ?: ""
                    else CycleSigns.currentStart(prefs[PrefKeys.LAST_PERIOD], prefs[PrefKeys.PERIOD_STARTS])
                val stepGoal     = (prefs[PrefKeys.STEP_GOAL] ?: 8000).coerceIn(1000, 30_000)   // never 0: it is a divisor
                val totalSteps   = prefs[PrefKeys.TOTAL_STEPS] ?: 0L
                val rewardPoints = prefs[PrefKeys.REWARD_POINTS] ?: 0
                val lifetimePts  = prefs[PrefKeys.LIFETIME_POINTS] ?: rewardPoints
                val bibleDay     = prefs[PrefKeys.BIBLE_DAY] ?: 1
                val onboardingDone = prefs[PrefKeys.ONBOARDING_DONE] ?: false
                val accountPromptDone = prefs[PrefKeys.ACCOUNT_PROMPT_DONE] ?: false
                val legalAccepted  = prefs[PrefKeys.LEGAL_ACCEPTED_VERSION] ?: ""
                val isPremium      = prefs[PrefKeys.IS_PREMIUM] ?: false
                val subPlanStr     = prefs[PrefKeys.SUBSCRIPTION_PLAN] ?: ""
                val subPlan        = try { if (subPlanStr.isBlank()) null else SubscriptionPlan.valueOf(subPlanStr) } catch (_: Exception) { null }
                val subTier        = PlanTier.fromName(prefs[PrefKeys.SUBSCRIPTION_TIER])
                val adminGranted   = prefs[PrefKeys.ADMIN_GRANTED_PREMIUM] ?: false
                val planEnds       = PlanEnds(prefs[PrefKeys.PLAN_ENDS_FAITH] ?: 0L, prefs[PrefKeys.PLAN_ENDS_FITNESS] ?: 0L,
                    prefs[PrefKeys.PLAN_ENDS_CYCLE] ?: 0L, prefs[PrefKeys.PLAN_ENDS_WELLNESS] ?: 0L)
                val trialUsedAt    = prefs[PrefKeys.TRIAL_USED_AT] ?: 0L
                val streakShields  = prefs[PrefKeys.STREAK_SHIELDS] ?: 0

                // Onboarding answers
                val faithStage = enumOr(prefs[PrefKeys.FAITH_STAGE], FaithStage.GROWING)
                val faithTradition = enumOr(prefs[PrefKeys.FAITH_TRADITION], FaithTradition.NON_DENOMINATIONAL)
                val contentMode = ContentMode.fromName(prefs[PrefKeys.CONTENT_MODE])
                val regularity = enumOr(prefs[PrefKeys.CYCLE_REGULARITY], CycleRegularity.REGULAR)
                val cycleGoal  = enumOr(prefs[PrefKeys.CYCLE_GOAL], CycleGoal.WELLNESS)
                val reminder   = enumOr(prefs[PrefKeys.REMINDER_TIME], ReminderTime.MORNING)
                val goalsRaw   = prefs[PrefKeys.USER_GOALS] ?: ""
                val goals      = if (goalsRaw.isBlank()) emptySet() else goalsRaw.split("|").toSet()
                val conditionsRaw = prefs[PrefKeys.CYCLE_CONDITIONS] ?: ""
                val cycleConditions = if (conditionsRaw.isBlank()) emptySet()
                    else conditionsRaw.split("|").mapNotNull { c -> try { GynCondition.valueOf(c) } catch (_: Exception) { null } }.toSet()

                // Streaks — shown as 0 once broken, so the UI never lies
                val sabbathDay = prefs[PrefKeys.SABBATH_DAY] ?: 0
                val prayerStreak = displayedStreak(
                    prefs[PrefKeys.PRAYER_STREAK] ?: 0, prefs[PrefKeys.LAST_PRAYER_DATE] ?: "", today, streakShields, sabbathDay)
                val walkRestDays = prefs.pacingRestDays()
                val walkStreak = displayedStreak(
                    prefs[PrefKeys.WALK_STREAK] ?: 0, prefs[PrefKeys.LAST_WALK_GOAL_DATE] ?: "", today, streakShields, sabbathDay, walkRestDays)
                val lastPrayer = prefs[PrefKeys.LAST_PRAYER_DATE] ?: ""
                // Nothing is at risk on the Sabbath: the streak rests with you.
                val streakAtRisk = prayerStreak > 0 && lastPrayer != today && !DayPlan.isSabbath(today, sabbathDay)

                // Streak repair through service — eligible for exactly the one-missed-day
                // grace window a purchased Shield would otherwise cover, when none is held.
                val lastWalkGoalDate = prefs[PrefKeys.LAST_WALK_GOAL_DATE] ?: ""
                val prayerGap = DayPlan.streakGap(lastPrayer, today, sabbathDay)
                val walkGap   = DayPlan.streakGap(lastWalkGoalDate, today, sabbathDay, walkRestDays)
                val prayerStreakRepairable = prayerGap == 2 && streakShields == 0 && (prefs[PrefKeys.PRAYER_STREAK] ?: 0) > 0
                val walkStreakRepairable   = walkGap == 2 && streakShields == 0 && (prefs[PrefKeys.WALK_STREAK] ?: 0) > 0
                // A long streak that broke can be won back (see StreakComeback).
                val prayerComeback = StreakComeback.pending(
                    StreakComeback.parse(prefs[comebackKey(PrefKeys.PRAYER_STREAK)]), prefs[PrefKeys.PRAYER_STREAK] ?: 0,
                    prayerStreak, doneToday = lastPrayer == today, savable = prayerStreakRepairable, today = today, gap = prayerGap)
                val walkComeback = StreakComeback.pending(
                    StreakComeback.parse(prefs[comebackKey(PrefKeys.WALK_STREAK)]), prefs[PrefKeys.WALK_STREAK] ?: 0,
                    walkStreak, doneToday = lastWalkGoalDate == today, savable = walkStreakRepairable, today = today, gap = walkGap)
                val serviceLog = parseServiceLog(prefs[PrefKeys.SERVICE_LOG] ?: "[]")

                // Camera form coach
                val formCoachSets = prefs[PrefKeys.FORM_COACH_SETS] ?: 0
                val formCoachReps = prefs[PrefKeys.FORM_COACH_REPS] ?: 0
                val formCoachLog  = parseFormCoachLog(prefs[PrefKeys.FORM_COACH_LOG] ?: "[]")

                // Real-stakes challenges — pledge tracking only (see Challenge doc comment)
                val challenges = parseChallenges(prefs[PrefKeys.CHALLENGES] ?: "[]")

                // Firebase social features — local caches (see PrefKeys.FIREBASE_DISPLAY_NAME doc)
                val fbDisplayName = prefs[PrefKeys.FIREBASE_DISPLAY_NAME] ?: ""
                com.holysteps.app.firebase.FirebaseRepository.myDisplayName = fbDisplayName
                val duelRating    = prefs[PrefKeys.DUEL_RATING] ?: 1000
                val leagueTier    = prefs[PrefKeys.LEAGUE_TIER] ?: DEFAULT_LEAGUE_TIER

                // Display theme — defaults to dark (the app's original look)
                val themeMode = enumOr(prefs[PrefKeys.THEME_MODE], ThemeMode.DARK).let { if (it == ThemeMode.GOLD || it == ThemeMode.NAVY || it == ThemeMode.BRONZE) ThemeMode.DARK else it }

                // Daily reset for steps
                val lastStepDate = prefs[PrefKeys.LAST_STEP_DATE] ?: ""
                val todaySteps   = if (lastStepDate == today) prefs[PrefKeys.TODAY_STEPS] ?: 0 else 0
                val stepHistory  = parseStepHistory(prefs[PrefKeys.STEP_HISTORY] ?: "")

                // Symptoms / flow
                val symptomDate  = prefs[PrefKeys.SYMPTOM_DATE] ?: ""
                val symptomsRaw  = if (symptomDate == today) prefs[PrefKeys.SYMPTOMS_TODAY] ?: "" else ""
                val symptomsToday = if (symptomsRaw.isBlank()) emptySet()
                                    else symptomsRaw.split("|").toSet()
                val periodDays = PeriodDays.parse(prefs[PrefKeys.PERIOD_DAYS])
                // Today's flow: the day marked in the period calendar (the slider writes there too), or the slider's own value.
                val flowToday = periodDays[today]?.let { PeriodDays.label(it) }
                    ?: if ((prefs[PrefKeys.FLOW_DATE] ?: "") == today) prefs[PrefKeys.FLOW_TODAY] ?: "" else ""

                // Per-prayer done
                val p0Done = (prefs[PrefKeys.PRAYER_0_DATE] ?: "") == today
                val p1Done = (prefs[PrefKeys.PRAYER_1_DATE] ?: "") == today
                val p2Done = (prefs[PrefKeys.PRAYER_2_DATE] ?: "") == today
                val p3Done = (prefs[PrefKeys.PRAYER_3_DATE] ?: "") == today
                val bibleReadToday = (prefs[PrefKeys.LAST_BIBLE_DATE] ?: "") == today
                val activeRaw = prefs[PrefKeys.ACTIVE_DAYS] ?: ""
                val activeDays = if (activeRaw.isBlank()) emptySet() else activeRaw.split("|").toSet()

                // Cycle math
                val cycleDay  = if (lastPeriod.isNotBlank()) computeCycleDay(lastPeriod, cycleLen) else 1
                val birthControl = runCatching { BirthControl.method(getApplication<Application>()) }.getOrDefault(BcMethod.NONE)

                // Cycle prediction — always recomputed so it rolls forward with time
                // Long past due (she stopped logging, or forgot), or predictions paused: no dates are guessed.
                val predictionsPaused = prefs[PrefKeys.PREDICTIONS_PAUSED] == true
                CyclePause.on = predictionsPaused
                val longGap = PeriodDays.longGap(lastPeriod, cycleLen, today)
                val prediction = if (lastPeriod.isNotBlank() && !longGap && !predictionsPaused) computeCyclePrediction(lastPeriod, cycleLen, periodLen, prefs)
                                 else null
                // One ovulation answer everywhere: the phase comes from the forecast's ovulation (confirmed, from signs, or
                // her learned luteal length), not a fixed day 14. On a hormonal method there is no ovulation to anchor it.
                val cyclePhase = cyclePhaseFor(cycleDay, periodLen, cycleLen,
                    ovDay = prediction?.let { CycleModel.ovulationDay(lastPeriod, it.ovulationDate) },
                    luteal = prediction?.lutealDays ?: CycleForecast.DEFAULT_LUTEAL,
                    hormonal = CycleModel.hormonal(birthControl))

                // Faith chat
                val freeQueries = prefs[PrefKeys.FREE_AI_QUERIES] ?: 3

                // Devotional
                val devPlanId   = prefs[PrefKeys.DEVOTIONAL_PLAN_ID] ?: if (gender == UserGender.MALE) "men_strength_30" else "women_strength_30"
                val devDay      = prefs[PrefKeys.DEVOTIONAL_DAY] ?: 1
                val devDate     = prefs[PrefKeys.DEVOTIONAL_DATE] ?: ""
                val devToday    = devDate == today

                // Audio
                val audioDate   = prefs[PrefKeys.AUDIO_COMPLETED_DATE] ?: ""
                val audioIdsRaw = if (audioDate == today) prefs[PrefKeys.AUDIO_COMPLETED_IDS] ?: "" else ""
                val audioCompletedIds = if (audioIdsRaw.isBlank()) emptySet()
                                        else audioIdsRaw.split("|").toSet()

                // Journal
                val journalJson = prefs[prefs.journalKey()] ?: "[]"
                val journalEntries = parseJournalEntries(journalJson)
                val journaledToday = journalEntries.any { it.dateKey == today }

                // Signature features
                val journeyId      = prefs.activeJourneyId()
                val journeyStart   = prefs[prefs.journeyStartKey()] ?: 0L
                val completedRaw   = prefs[PrefKeys.COMPLETED_JOURNEYS] ?: ""
                val memorizedRaw   = prefs[PrefKeys.MEMORIZED_VERSES] ?: ""
                val prayerRequests = parsePrayerRequests(prefs[prefs.requestsKey()] ?: "[]")

                // Check-in & perfect day
                val checkInToday = (prefs[PrefKeys.CHECKIN_DATE] ?: "") == today
                val checkInEnergyToday = if (checkInToday) prefs[PrefKeys.CHECKIN_ENERGY] ?: 0 else 0
                val perfectToday = (prefs[PrefKeys.PERFECT_DAY_DATE] ?: "") == today
                val perfectTotal = prefs[PrefKeys.PERFECT_DAYS] ?: 0

                // Living Faith Graph — cached devotional, valid only for today
                val livingFaithDate = prefs[PrefKeys.LIVING_FAITH_DATE] ?: ""
                val livingFaithMsg  = if (livingFaithDate == today) prefs[PrefKeys.LIVING_FAITH_MESSAGE] ?: "" else ""

                // Adaptive Coach — named stressors (memory), today's sleep quality, cached note
                val namedStressors  = parseStressors(prefs[PrefKeys.NAMED_STRESSORS] ?: "[]")
                val sleepDate       = prefs[PrefKeys.SLEEP_DATE] ?: ""
                val sleepQuality    = if (sleepDate == today) prefs[PrefKeys.SLEEP_QUALITY] ?: "" else ""
                val coachNoteDate   = prefs[PrefKeys.COACH_NOTE_DATE] ?: ""
                val coachNoteMsg    = if (coachNoteDate == today) prefs[PrefKeys.COACH_NOTE_MESSAGE] ?: "" else ""

                // Life stage, check-ins, coach log, Sanctuary history & preferences
                val lifeStage       = enumOr(prefs[PrefKeys.LIFE_STAGE], LifeStage.CYCLING)
                val distanceUnit    = enumOr(prefs[PrefKeys.DISTANCE_UNIT], defaultDistanceUnit(java.util.Locale.getDefault().country))
                val checkIns        = parseCheckIns(prefs[PrefKeys.CHECKIN_HISTORY] ?: "[]")
                val coachLog        = parseCoachLog(prefs[PrefKeys.COACH_LOG] ?: "[]")
                val coachWordDone   = (prefs[PrefKeys.COACH_WORD_DATE] ?: "") == today
                val sanctuaryLog    = parseSanctuaryLog(prefs[PrefKeys.SANCTUARY_LOG] ?: "")
                val walkRecords     = parseWalkRecords(prefs[PrefKeys.WALK_RECORDS] ?: "[]")
                val activityLog     = parseEpisodes(prefs[PrefKeys.ACTIVITY_LOG] ?: "")
                val autoPrefs       = readAutoPrefs(prefs)
                val walkBody        = WalkBody(prefs[PrefKeys.WALK_WEIGHT_KG] ?: 0, prefs[PrefKeys.WALK_HEIGHT_CM] ?: 0, learnedStepM(walkRecords) ?: 0.0)
                val walkWarmCool    = prefs[PrefKeys.WALK_WARM_COOL] ?: true
                val walkPrayer      = prefs[PrefKeys.WALK_PRAYER] ?: false
                val walkVenue       = enumOr(prefs[PrefKeys.WALK_VENUE], WalkVenue.OUTDOOR)
                val walkPlanId      = walkPlanById(prefs[PrefKeys.WALK_PLAN]).id

                _state.update {
                    it.copy(
                        user = UserProfile(
                            name = name, gender = gender,
                            cycleLength = cycleLen, periodLength = periodLen,
                            lastPeriodStart = lastPeriod, stepGoal = stepGoal,
                            prayerStreak = prayerStreak, walkStreak = walkStreak,
                            totalSteps = totalSteps, rewardPoints = rewardPoints,
                            isPremium = isPremium,
                            subscriptionPlan = subPlan,
                            subscriptionTier = subTier,
                            adminGrantedPremium = adminGranted,
                            planEnds = planEnds,
                            trialUsedAt = trialUsedAt,
                            sabbathDay = sabbathDay,
                            streakShields = streakShields,
                            lifetimePoints = lifetimePts,
                            faithStage = faithStage,
                            goals = goals,
                            cycleRegularity = regularity,
                            cycleGoal = cycleGoal,
                            reminderTime = reminder,
                            faithTradition = faithTradition,
                            cycleConditions = cycleConditions,
                            lifeStage = lifeStage,
                            birthYear = prefs[PrefKeys.BIRTH_YEAR] ?: 0,
                            showAllContent = prefs[PrefKeys.SHOW_ALL_CONTENT] ?: false,
                            distanceUnit = distanceUnit,
                            contentMode = contentMode,
                            fitnessFaith = FitnessFaith.fromName(prefs[PrefKeys.FITNESS_FAITH])
                        ),
                        todaySteps = todaySteps,
                        currentCycleDay = cycleDay,
                        cyclePhase = cyclePhase,
                        mensPhase = if (gender == UserGender.MALE) SeasonDates.plusDays(today, -1).let { yd ->
                            MensReadiness.today(stepHistory, checkIns, today, getApplication(), stepGoal,
                                coachLog.any { it.date == yd } || yd in (prefs[PrefKeys.PROGRAM_DATES] ?: "").split("|"), sleepQuality).phase
                        } else MensPhase.BUILD,
                        prayerStreakDays = prayerStreak,
                        bibleReadingDay = bibleDay,
                        dailyVerse = verse,
                        hasCompletedOnboarding = onboardingDone,
                        hasSeenAccountPrompt = accountPromptDone,
                        legalAcceptedVersion = legalAccepted,
                        loaded = true,
                        symptomsToday = symptomsToday,
                        prayerDone = listOf(p0Done, p1Done, p2Done, p3Done),
                        bibleReadToday = bibleReadToday,
                        cyclePrediction = prediction,
                        freeAiQueriesLeft = freeQueries,
                        chatHistory = it.chatHistory, // only this chat, in memory (ChatMemory)
                        activeDevotionalPlanId = devPlanId,
                        devotionalDay = devDay,
                        devotionalReadToday = devToday,
                        audioSessionCompleted = audioCompletedIds,
                        journalEntries = journalEntries,
                        streakShieldBalance = streakShields,
                        streakAtRisk = streakAtRisk,
                        walkStreakDays = walkStreak,
                        perfectDayToday = perfectToday,
                        perfectDaysTotal = perfectTotal,
                        checkInDoneToday = checkInToday,
                        checkInEnergyToday = checkInEnergyToday,
                        journaledToday = journaledToday,
                        activeDays = activeDays,
                        stepHistory = stepHistory + (today to todaySteps),
                        uncountedSteps = parseStepHistory(prefs[PrefKeys.UNCOUNTED_STEPS] ?: ""),
                        seasonRead = (prefs[PrefKeys.SEASON_READ] ?: "").split("|").filter { it.isNotBlank() }.toSet(),
                        seasonDoors = (prefs[PrefKeys.SEASON_DOORS] ?: "").split("|").filter { it.isNotBlank() }.toSet(),
                        surpriseDate = prefs[PrefKeys.SURPRISE_DATE] ?: "",
                        surpriseGift = prefs[PrefKeys.SURPRISE_GIFT] ?: "",
                        quizLog = BibleQuiz.parseLog(prefs[PrefKeys.QUIZ_LOG] ?: ""),
                        journeyStopsSeen = (prefs[PrefKeys.JOURNEY_STOPS_SEEN] ?: "").split("|").filter { it.isNotBlank() }.toSet(),
                        programDone = (prefs[PrefKeys.PROGRAM_DONE] ?: "").split("|").filter { it.isNotBlank() }.toSet(),
                        programDates = (prefs[PrefKeys.PROGRAM_DATES] ?: "").split("|").filter { it.isNotBlank() }.toSet(),
                        sleepTimerMinutes = prefs[PrefKeys.SLEEP_TIMER] ?: 0,
                        sleepListenDays = (prefs[PrefKeys.SLEEP_LISTEN_DAYS] ?: "").split("|").filter { it.isNotBlank() }.toSet(),
                        calmChecks = CalmLog.parse(prefs[PrefKeys.CALM_CHECKS]),
                        breathReadings = BreathPace.parse(prefs[PrefKeys.BREATH_PACE]),
                        morningLightDays = (prefs[PrefKeys.MORNING_LIGHT_DAYS] ?: "").split("|").filter { it.isNotBlank() }.toSet(),
                        lhPositiveDays = (prefs[PrefKeys.LH_POSITIVE_DAYS] ?: "").split("|").filter { it.isNotBlank() }.toSet(),
                        bibleTranslation = prefs[PrefKeys.BIBLE_TRANSLATION] ?: "",
                        bibleHighlights = Bible.parseHighlights(prefs[PrefKeys.BIBLE_HIGHLIGHTS]),
                        bibleLast = prefs[PrefKeys.BIBLE_LAST] ?: "",
                        kidsProfiles = Kids.parse(prefs[PrefKeys.KIDS_PROFILES]),
                        cycleSigns = CycleSigns.parse(prefs[PrefKeys.CYCLE_SIGNS]),
                        periodStarts = if (keptDays) (prefs[PrefKeys.PERIOD_STARTS] ?: "").split("|").filter { PeriodDays.validDate(it) }.distinct().sorted()
                            else CycleSigns.mergeStarts((prefs[PrefKeys.PERIOD_STARTS] ?: "").split("|")),
                        confirmedPeriodStarts = PeriodDays.parseStarts(prefs[PrefKeys.PERIOD_NEW_STARTS]),
                        cycleLongGap = longGap,
                        predictionsPaused = predictionsPaused,
                        birthControl = birthControl,
                        periodDays = periodDays,
                        manualWalksToday = UndoStack.entries(prefs[PrefKeys.MANUAL_WALK_UNDO], today).mapNotNull { ManualWalkUndo.parse(it)?.steps },
                        legacyPeriodStarts = PeriodDays.legacyStarts(
                            (prefs[PrefKeys.PERIOD_STARTS] ?: "").split("|") + listOfNotNull(prefs[PrefKeys.LAST_PERIOD]), periodDays,
                            PeriodDays.parseStarts(prefs[PrefKeys.PERIOD_NEW_STARTS])),
                        pacingMode = prefs[PrefKeys.PACING_MODE] ?: false,
                        pacingDays = Pacing.parse(prefs[PrefKeys.PACING_DAYS]),
                        bodyConditions = BodyEnergy.parseConditions(prefs[PrefKeys.BODY_CONDITIONS]),
                        bodyDays = BodyEnergy.parse(prefs[PrefKeys.BODY_DAYS]),
                        bodyDoseTime = prefs[PrefKeys.BODY_DOSE_TIME] ?: "",
                        headaches = MenstrualMigraine.parse(prefs[PrefKeys.HEADACHE_LOG]),
                        pregnancyDue = prefs[PrefKeys.PREGNANCY_DUE] ?: "",
                        postpartumChecks = Postpartum.parse(prefs[PrefKeys.POSTPARTUM_CHECKS]),
                        partnerSharePredictions = prefs[PrefKeys.PARTNER_SHARE_PRED] ?: false,
                        kidsPinSet = !prefs[PrefKeys.KIDS_PIN_HASH].isNullOrBlank(),
                        bibleWalkStart = prefs[PrefKeys.BIBLE_WALK_START] ?: "",
                        bibleWalkBankedTo = prefs[PrefKeys.BIBLE_WALK_BANKED_TO] ?: "",
                        bibleWalkBank = prefs[PrefKeys.BIBLE_WALK_BANK] ?: 0L,
                        bibleWalkRead = prefs[PrefKeys.BIBLE_WALK_READ] ?: 0,
                        periodFlowToday = flowToday,
                        symptomHistory = parseSymptomHistory(prefs[PrefKeys.SYMPTOM_HISTORY] ?: ""),
                        activeJourneyId = journeyId,
                        journeyStepsDone = (totalSteps - journeyStart).coerceAtLeast(0L),
                        completedJourneys = if (completedRaw.isBlank()) emptySet() else completedRaw.split("|").toSet(),
                        prayerRequests = prayerRequests,
                        gardenBed = prefs[PrefKeys.GARDEN_BED] ?: 0,
                        memorizedVerses = if (memorizedRaw.isBlank()) emptySet() else memorizedRaw.split("|").toSet(),
                        fastStartMs = prefs[PrefKeys.FAST_START] ?: 0L,
                        fastGoalHours = prefs[PrefKeys.FAST_GOAL_HOURS] ?: 0,
                        fastsCompleted = prefs[PrefKeys.FASTS_DONE] ?: 0,
                        prayerWalksCompleted = prefs[PrefKeys.PRAYER_WALKS] ?: 0,
                        livingFaithMessage = if (it.livingFaithLoading) it.livingFaithMessage else livingFaithMsg,
                        livingFaithDate = if (livingFaithMsg.isNotBlank()) today else it.livingFaithDate,
                        namedStressors = namedStressors,
                        sleepQualityToday = sleepQuality,
                        coachNoteMessage = if (it.coachNoteLoading) it.coachNoteMessage else coachNoteMsg,
                        coachNoteDate = if (coachNoteMsg.isNotBlank()) today else it.coachNoteDate,
                        prayerStreakRepairable = prayerStreakRepairable,
                        walkStreakRepairable = walkStreakRepairable,
                        prayerComeback = prayerComeback,
                        walkComeback = walkComeback,
                        serviceLog = serviceLog,
                        formCoachSets = formCoachSets,
                        formCoachReps = formCoachReps,
                        formCoachLog = formCoachLog,
                        challenges = challenges,
                        firebaseDisplayName = fbDisplayName,
                        duelRating = duelRating,
                        leagueTier = leagueTier,
                        themeMode = themeMode,
                        checkIns = checkIns,
                        coachLog = coachLog,
                        coachWordDoneToday = coachWordDone,
                        sanctuaryLog = sanctuaryLog,
                        walkRecords = walkRecords,
                        activityLog = activityLog,
                        autoPrefs = autoPrefs,
                        walkBody = walkBody,
                        walkWarmCool = walkWarmCool,
                        walkPrayer = walkPrayer,
                        prayerAloud = prefs[PrefKeys.PRAYER_ALOUD] ?: false,
                        prayerPlacesTotal = prefs[PrefKeys.PRAYER_PLACES] ?: 0,
                        walkVenue = walkVenue,
                        walkPlanId = walkPlanId,
                        walkGoals = WalkGoals.parse(prefs[PrefKeys.WALK_GOALS]),
                        walkShowPace = prefs[PrefKeys.WALK_SHOW_PACE] ?: false,
                        sanctuaryVoice = prefs[PrefKeys.SANCTUARY_VOICE] ?: "",
                        // Off until the person turns it on; someone who already used AI keeps it on (AiDataUse.usedBefore).
                        // Teen Mode: no AI anywhere (chat, coach notes, journal reflections); the server refuses it too.
                        aiFeaturesOn = !TeenMode.isTeen && (prefs[PrefKeys.AI_FEATURES] ?: AiDataUse.usedBefore(prefs[PrefKeys.CHAT_HISTORY], prefs[PrefKeys.WELLNESS_CHAT_HISTORY], prefs[PrefKeys.COACH_NOTE_DATE])),
                        aiHealthContext = prefs[PrefKeys.AI_HEALTH_CONTEXT] ?: false,
                        aiUseMyData = prefs[PrefKeys.AI_USE_MY_DATA] ?: false,
                        hiddenPeople = HiddenPeople.parse(prefs[PrefKeys.HIDDEN_PEOPLE]),
                        checkoutEmail = prefs[PrefKeys.CHECKOUT_EMAIL] ?: "",
                        sanctuarySoundscape = prefs[PrefKeys.SANCTUARY_SOUNDSCAPE] ?: "",
                        sanctuaryAmbientVolume = prefs[PrefKeys.SANCTUARY_AMBIENT_VOL] ?: 0.08f,
                        sanctuaryAfterglowMinutes = prefs[PrefKeys.SANCTUARY_AFTERGLOW] ?: -1
                    )
                }

                if (onboardingDone && !perfectToday) maybeAwardPerfectDay()

                // Real-stakes challenges — credit/fail/succeed once per day, same guard
                // pattern as the Living Faith Graph and Adaptive Coach refreshes below.
                if (onboardingDone && challenges.any { it.status == ChallengeStatus.ACTIVE } && challengesAdvancedFor != today) {
                    challengesAdvancedFor = today
                    maybeAdvanceChallenges()
                }

                // Living Faith Graph v1 — generate today's personalized devotional once per day,
                // as soon as there's a real signal picture to write it from.
                if (onboardingDone && livingFaithMsg.isBlank() && livingFaithRefreshLaunchedFor != today) {
                    livingFaithRefreshLaunchedFor = today
                    refreshLivingFaithMessage()
                }

                // Adaptive Coach — generate today's plan once per day, same cache-per-day pattern.
                if (onboardingDone && coachNoteMsg.isBlank() && coachNoteRefreshLaunchedFor != today) {
                    coachNoteRefreshLaunchedFor = today
                    refreshAdaptiveCoachNote()
                }
            }
        }
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String?, default: T): T =
        try { if (raw.isNullOrBlank()) default else enumValueOf<T>(raw) } catch (_: Exception) { default }

    // ── Celebrations ──────────────────────────────────────────────────────────
    private fun celebrate(event: RewardEvent) {
        _state.update { it.copy(rewardEvent = event) }
    }

    fun dismissRewardEvent() {
        _state.update { it.copy(rewardEvent = null) }
    }

    /** Points + optional level-up detection wrapped around a DataStore edit. */
    /** The display name used in leagues, duels and circles when someone hasn't set one. */
    private fun defaultPublicName(): String = if (_state.value.user.contentMode.isFaith) "Believer" else "Member"

    private suspend fun editAndCelebrate(
        title: String, emoji: String,
        block: (MutablePreferences) -> Int   // returns points awarded (0 = nothing new)
    ) {
        var awarded = 0
        var beforeLevel = 0
        var afterLevel = 0
        var mode = ContentMode.FAITH
        dataStore.edit { prefs ->
            mode = prefs.contentMode()
            beforeLevel = levelFor(prefs[PrefKeys.LIFETIME_POINTS] ?: (prefs[PrefKeys.REWARD_POINTS] ?: 0), mode).number
            awarded = block(prefs)
            afterLevel = levelFor(prefs[PrefKeys.LIFETIME_POINTS] ?: 0, mode).number
        }
        if (afterLevel > beforeLevel) {
            val lvl = levelsFor(mode).first { it.number == afterLevel }
            celebrate(RewardEvent(points = awarded, title = "Level up! You're now a ${lvl.title}", emoji = lvl.emoji, big = true))
        } else if (awarded > 0) {
            celebrate(RewardEvent(points = awarded, title = title, emoji = emoji))
        }
    }

    // ── Onboarding ────────────────────────────────────────────────────────────
    /** Records that this person accepted the current Terms of Service and Privacy Policy, on the device and (when
     *  signed in) as a small consent record on their account, so there is evidence of which version they agreed to. */
    fun acceptLegal() {
        val version = LegalText.VERSION
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[PrefKeys.LEGAL_ACCEPTED_VERSION] = version }
            _state.update { it.copy(legalAcceptedVersion = version) }
            syncLegalConsent()
        }
    }

    /** Marks the first-launch "create an account or sign in" screen as handled (account made, signed in, or
     *  skipped), so it only ever appears once per install. Someone who signed in to an account they already had is
     *  not asked the setup questions again: a backup brings their answers back; an account with no backup yet starts
     *  with the usual choices (Faith mode, their account name), all changeable in Profile. */
    fun dismissAccountPrompt() {
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[PrefKeys.ACCOUNT_PROMPT_DONE] = true }
            _state.update { it.copy(hasSeenAccountPrompt = true, accountPromptTab = "") }
            val app = getApplication<android.app.Application>()
            if (Account.status.value.signedIn && Account.signedInToExisting(app) && dataStore.data.first()[PrefKeys.ONBOARDING_DONE] != true) {
                val name = _state.value.user.name.ifBlank { Account.username(app).orEmpty() }
                completeOnboarding(name = name, gender = _state.value.user.gender)
            }
        }
    }

    /**
     * From setup (onboarding), back to the welcome screen: its "Sign in" button ([signIn] true) or system back on the
     * first step. Signing in there is the same sign-in as on first launch; "Continue without an account" returns to setup.
     */
    fun reopenAccountPrompt(signIn: Boolean) {
        if (_state.value.hasCompletedOnboarding) return
        val tab = FirstRunGate.welcomeTab(signIn, Account.username(getApplication()) != null)
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[PrefKeys.ACCOUNT_PROMPT_DONE] = false }
            _state.update { it.copy(hasSeenAccountPrompt = false, accountPromptTab = tab) }
        }
    }

    /** Writes the consent record once per accepted version; runs again at launch if the first attempt was offline. */
    private suspend fun syncLegalConsent() {
        val uid = _state.value.firebaseUid.takeIf { it.isNotBlank() } ?: return
        val accepted = _state.value.legalAcceptedVersion.takeIf { it.isNotBlank() } ?: return
        val synced = dataStore.data.first()[PrefKeys.LEGAL_SYNCED_VERSION] ?: ""
        if (synced == accepted) return
        if (repo.recordLegalConsent(uid, accepted, com.holysteps.app.BuildConfig.VERSION_NAME)) {
            dataStore.edit { prefs -> prefs[PrefKeys.LEGAL_SYNCED_VERSION] = accepted }
        }
    }

    fun completeOnboarding(
        name: String,
        gender: UserGender,
        cycleLen: Int = 28,
        periodLen: Int = 5,
        lastPeriod: String = "",
        stepGoal: Int = 8000,
        faithStage: FaithStage = FaithStage.GROWING,
        goals: Set<String> = emptySet(),
        cycleRegularity: CycleRegularity = CycleRegularity.REGULAR,
        cycleGoal: CycleGoal = CycleGoal.WELLNESS,
        reminderTime: ReminderTime = ReminderTime.MORNING,
        faithTradition: FaithTradition = FaithTradition.NON_DENOMINATIONAL,
        lifeStage: LifeStage = LifeStage.CYCLING,
        contentMode: ContentMode = ContentMode.FAITH
    ) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                // A second tap on "Finish" runs this again; it must not reset points or hand out another gift.
                val firstTime = !(prefs[PrefKeys.ONBOARDING_DONE] ?: false)
                prefs[PrefKeys.ONBOARDING_DONE]   = true
                if (firstTime) prefs[PrefKeys.MOMENT_PENDING] = "welcome"
                prefs[PrefKeys.LIFE_STAGE]        = lifeStage.name
                prefs[PrefKeys.USER_NAME]         = name
                prefs[PrefKeys.USER_GENDER]       = gender.name
                prefs[PrefKeys.CYCLE_LENGTH]      = cycleLen
                prefs[PrefKeys.PERIOD_LENGTH]     = periodLen
                prefs[PrefKeys.LAST_PERIOD]       = lastPeriod
                prefs[PrefKeys.STEP_GOAL]         = stepGoal
                prefs[PrefKeys.FAITH_STAGE]       = faithStage.name
                prefs[PrefKeys.FAITH_TRADITION]   = faithTradition.name
                prefs[PrefKeys.CONTENT_MODE]      = contentMode.name
                prefs[PrefKeys.USER_GOALS]        = goals.joinToString("|")
                prefs[PrefKeys.CYCLE_REGULARITY]  = cycleRegularity.name
                prefs[PrefKeys.CYCLE_GOAL]        = cycleGoal.name
                prefs[PrefKeys.REMINDER_TIME]     = reminderTime.name
                if (firstTime) {
                    prefs[PrefKeys.PRAYER_STREAK]     = 0
                    prefs[PrefKeys.WALK_STREAK]       = 0
                    prefs.remove(comebackKey(PrefKeys.PRAYER_STREAK))
                    prefs.remove(comebackKey(PrefKeys.WALK_STREAK))
                    prefs[PrefKeys.TOTAL_STEPS]       = 0L
                    prefs[PrefKeys.REWARD_POINTS]     = 0
                    prefs[PrefKeys.LIFETIME_POINTS]   = 0
                    prefs[PrefKeys.TODAY_STEPS]       = 0
                    prefs[PrefKeys.BIBLE_DAY]         = 1
                    prefs[PrefKeys.FREE_AI_QUERIES]   = 3
                    prefs[PrefKeys.DEVOTIONAL_PLAN_ID] = if (gender == UserGender.MALE) "men_strength_30" else "women_strength_30"
                    prefs[PrefKeys.DEVOTIONAL_DAY]    = 1
                    // Welcome gift: one free streak shield + starter points
                    prefs[PrefKeys.STREAK_SHIELDS]    = (prefs[PrefKeys.STREAK_SHIELDS] ?: 0) + 1
                    prefs.award(25)
                }
            }
            if (gender == UserGender.FEMALE && lifeStage != LifeStage.POSTMENOPAUSE && lastPeriod.isNotBlank()) {
                recomputeCyclePrediction(cycleLen, periodLen, lastPeriod)
            }
            ReminderScheduler.schedule(getApplication(), reminderTime)
            celebrate(RewardEvent(points = 25, title = "Welcome gift: +1 Streak Shield 🛡️", emoji = "🎁", big = true))
            // Signed in during setup: put these answers into the account's backup now, not at tonight's daily run, so
            // signing in on another phone brings them straight back and skips setup there. (Does nothing without backup.)
            if (Account.status.value.signedIn) viewModelScope.launch { runCatching { Backup.backUpNow(getApplication()) } }
        }
    }

    // ── Profile edits ─────────────────────────────────────────────────────────
    fun updateStepGoal(newGoal: Int) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.STEP_GOAL] = newGoal.coerceIn(1000, 30_000) }
    }
    /** Display only: all distances are stored in km, so switching never changes progress or rewards. */
    fun setDistanceUnit(unit: DistanceUnit) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.DISTANCE_UNIT] = unit.name }
    }

    // ── Walks ────────────────────────────────────────────────────────────────

    /** How much the phone may do by itself. Turning detection on or off registers or removes the listener right away. */
    fun setAutoPrefs(p: AutoPrefs) = viewModelScope.launch {
        dataStore.edit { prefs ->
            prefs[PrefKeys.AUTO_DETECT] = p.detect
            prefs[PrefKeys.AUTO_SUGGEST] = p.suggest
            prefs[PrefKeys.AUTO_TRACK] = p.autoTrack
        }
        ActivityDetector.sync(getApplication())
    }

    fun setWalkBody(weightKg: Int, heightCm: Int) = viewModelScope.launch {
        dataStore.edit { prefs ->
            prefs[PrefKeys.WALK_WEIGHT_KG] = if (weightKg in 30..250) weightKg else 0
            prefs[PrefKeys.WALK_HEIGHT_CM] = if (heightCm in 100..230) heightCm else 0
        }
    }

    /** What the Walk screen starts with next time. */
    fun setWalkSetup(venue: WalkVenue, planId: String, warmCool: Boolean, prayer: Boolean = _state.value.walkPrayer) = viewModelScope.launch {
        dataStore.edit { prefs ->
            prefs[PrefKeys.WALK_VENUE] = venue.name
            prefs[PrefKeys.WALK_PLAN] = planId
            prefs[PrefKeys.WALK_WARM_COOL] = warmCool
            prefs[PrefKeys.WALK_PRAYER] = prayer
        }
    }

    fun setPrayerAloud(on: Boolean) = viewModelScope.launch { dataStore.edit { it[PrefKeys.PRAYER_ALOUD] = on } }

    fun deleteWalk(id: String) = viewModelScope.launch { WalkFiles.delete(getApplication(), id) }

    private val _walkAiBusy = MutableStateFlow<String?>(null)
    /** The id of the walk whose AI note is being written, or null. */
    val walkAiBusy: StateFlow<String?> = _walkAiBusy.asStateFlow()
    private val _walkAiError = MutableStateFlow("")
    val walkAiError: StateFlow<String> = _walkAiError.asStateFlow()

    /** The written note on one walk (Maximum). Only a short factual summary leaves the phone: no name, no place, no route. */
    fun requestWalkAiCheck(id: String) {
        val s = _state.value
        if (!s.aiFeaturesOn) return
        // The walk's numbers go to the AI service only with "Use my data with AI" on (AiDataUse).
        if (!AiDataUse.mayUseActivity(s.aiFeaturesOn, s.aiUseMyData)) { _walkAiError.value = AiDataUse.WALK_CHECK_NEEDS_DATA; return }
        if (!s.user.canUse(Feature.WALK_AI_CHECK)) { showPaywall(PaywallReason.WALK_AI_CHECK); return }
        val r = s.walkRecords.firstOrNull { it.id == id } ?: return
        if (r.aiCheck.isNotBlank() || _walkAiBusy.value != null) return
        _walkAiBusy.value = id
        _walkAiError.value = ""
        viewModelScope.launch {
            try {
                val system = "You are the HolySteps walking coach: kind, specific, and brief. You are given the facts of one walk. " +
                    "Write at most four sentences of plain text, no lists, no markdown. Name one thing that went well and one concrete thing to try next time. " +
                    "Never give medical advice; if anything sounds like it needs a doctor, say so in one sentence." + "\n" + Experts.accuracy(false)
                val text = callAI(system, listOf(ChatMessage(id = "w", role = "user", content = walkAiPrompt(r, s.user.distanceUnit)))).trim()
                if (text.isNotBlank()) WalkFiles.setAiCheck(getApplication(), id, text) else _walkAiError.value = "The coach had nothing to add. Try again in a moment."
            } catch (e: AiProxy.RateLimited) {
                _walkAiError.value = e.message ?: "You're going a little fast. Try again in a minute."
            } catch (_: Exception) {
                _walkAiError.value = "The coach can't be reached right now. Your walk is saved; try again later."
            } finally {
                _walkAiBusy.value = null
            }
        }
    }

    fun updateCycleLength(days: Int) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.CYCLE_LENGTH] = days }
    }
    fun updatePeriodLength(days: Int) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.PERIOD_LENGTH] = days }
    }
    fun updateName(newName: String) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.USER_NAME] = newName.trim() }
    }
    /** Faith content on or off. Nothing is deleted either way: streaks, journal entries and plans stay and come back. */
    fun setContentMode(mode: ContentMode) = viewModelScope.launch {
        dataStore.edit { prefs ->
            if (ContentMode.fromName(prefs[PrefKeys.CONTENT_MODE]) != mode) {
                // Today's AI note was written in the old voice; drop it so the right one is made for the new mode.
                prefs.remove(PrefKeys.LIVING_FAITH_DATE)
                prefs.remove(PrefKeys.LIVING_FAITH_MESSAGE)
            }
            prefs[PrefKeys.CONTENT_MODE] = mode.name
        }
    }
    /** Faith in Fitness: Full, Light or Fitness only. Free for everyone; nothing is deleted either way. */
    fun setFitnessFaith(level: FitnessFaith) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.FITNESS_FAITH] = level.name }
    }
    fun setWalkGoals(goals: WalkGoals) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.WALK_GOALS] = goals.serialize() }
    }
    fun setWalkShowPace(on: Boolean) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.WALK_SHOW_PACE] = on }
    }
    fun updateFaithStage(stage: FaithStage) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.FAITH_STAGE] = stage.name }
    }
    fun updateFaithTradition(tradition: FaithTradition) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.FAITH_TRADITION] = tradition.name }
    }
    /** Opt-in only — never asked during onboarding. Purely unlocks extra symptom
     *  options and pattern observations; this is self-reported, not a diagnosis. */
    fun updateCycleConditions(conditions: Set<GynCondition>) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.CYCLE_CONDITIONS] = conditions.joinToString("|") { it.name } }
    }
    fun updateReminderTime(time: ReminderTime) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.REMINDER_TIME] = time.name }
        ReminderScheduler.schedule(getApplication(), time)
    }

    // ── Adaptive Coach memory ───────────────────────────────────────────────────
    /** The user naming a specific stressor to their coach, in their own words —
     *  this is the "memory" that makes the plan adaptive instead of scripted. */
    fun addStressor(text: String) {
        val trimmed = text.trim().take(140)
        if (trimmed.isBlank()) return
        // The stressors feed the coach only with the plan that includes deep personalization: say so instead of
        // saving it silently.
        if (!_state.value.user.canUse(Feature.ADAPTIVE_COACH)) {
            showPaywall(PaywallReason.ADAPTIVE_COACH)
            return
        }
        viewModelScope.launch {
            var updated: List<NamedStressor> = emptyList()
            dataStore.edit { prefs ->
                val current = parseStressors(prefs[PrefKeys.NAMED_STRESSORS] ?: "[]")
                updated = (current + NamedStressor(java.util.UUID.randomUUID().toString(), trimmed, System.currentTimeMillis()))
                    .takeLast(8)
                prefs[PrefKeys.NAMED_STRESSORS] = serializeStressors(updated)
            }
            // Use it right away (the saved preferences reach the state a moment later).
            _state.update { it.copy(namedStressors = updated) }
            android.widget.Toast.makeText(getApplication(), com.holysteps.app.i18n.tr("Got it. Your coach is updating today's plan."), android.widget.Toast.LENGTH_SHORT).show()
            refreshAdaptiveCoachNote(force = true)
        }
    }

    fun removeStressor(id: String) = viewModelScope.launch {
        dataStore.edit { prefs ->
            val current = parseStressors(prefs[PrefKeys.NAMED_STRESSORS] ?: "[]")
            prefs[PrefKeys.NAMED_STRESSORS] = serializeStressors(current.filter { it.id != id })
        }
    }

    fun logSleepQuality(quality: String) {
        viewModelScope.launch {
            val today = todayString()
            dataStore.edit { prefs ->
                prefs[PrefKeys.SLEEP_DATE] = today
                prefs[PrefKeys.SLEEP_QUALITY] = quality
            }
            _state.update { it.copy(sleepQualityToday = quality) }
            refreshAdaptiveCoachNote(force = true)
        }
    }

    private fun serializeStressors(list: List<NamedStressor>): String {
        val arr = JSONArray()
        list.forEach { s -> arr.put(JSONObject().apply { put("id", s.id); put("text", s.text); put("ts", s.loggedMs) }) }
        return arr.toString()
    }

    private fun parseStressors(json: String): List<NamedStressor> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            NamedStressor(o.getString("id"), o.getString("text"), o.optLong("ts"))
        }
    } catch (_: Exception) { emptyList() }

    // ── Prayer ────────────────────────────────────────────────────────────────
    private val prayerNames = listOf("Morning prayer", "Gratitude", "Intercession", "Evening prayer")
    private val isFaith: Boolean get() = _state.value.user.contentMode.isFaith

    /**
     * Marks prayer [index] done for today, or, when it already is, un-marks it (as iOS toggles them): its date, points and
     * the all-four bonus come back off, and once no prayer of today is left the streak goes back to what it was.
     */
    fun completePrayerItem(index: Int) {
        if (_state.value.prayerDone.getOrElse(index) { false }) unmarkPrayerItem(index) else markPrayerItem(index)
    }

    /** Marks prayer [index] done for today (never un-marks: for "I prayed" buttons that tick the next prayer). */
    fun markPrayerItem(index: Int) {
        viewModelScope.launch {
            val today = todayString()
            var streakEvent: RewardEvent? = null
            val faith = isFaith
            val label = if (faith) prayerNames.getOrElse(index) { "Prayer" } else DAILY_PRACTICE.getOrNull(index)?.title ?: "Practice"
            editAndCelebrate("$label complete", if (faith) "🙏" else DAILY_PRACTICE.getOrNull(index)?.emoji ?: "🌿") { prefs ->
                val key = when (index) {
                    0 -> PrefKeys.PRAYER_0_DATE
                    1 -> PrefKeys.PRAYER_1_DATE
                    2 -> PrefKeys.PRAYER_2_DATE
                    else -> PrefKeys.PRAYER_3_DATE
                }
                if ((prefs[key] ?: "") == today) return@editAndCelebrate 0
                prefs[key] = today
                var pts = 10
                var undo = PrayerUndo.today(prefs[PrefKeys.PRAYER_UNDO], today)

                // Any prayer counts toward the daily prayer streak
                val before = PrayerUndo.Record(today, bumped = true, prevStreak = prefs[PrefKeys.PRAYER_STREAK] ?: 0,
                    prevLast = prefs[PrefKeys.LAST_PRAYER_DATE] ?: "", prevComeback = prefs[comebackKey(PrefKeys.PRAYER_STREAK)] ?: "",
                    prevShields = prefs[PrefKeys.STREAK_SHIELDS] ?: 0,
                    hadActiveDay = today in (prefs[PrefKeys.ACTIVE_DAYS] ?: "").split("|"))
                val bump = prefs.bumpStreak(PrefKeys.PRAYER_STREAK, PrefKeys.LAST_PRAYER_DATE, today)
                if (bump.changed) {
                    undo = before.copy(itemPts = undo.itemPts, allFourPts = undo.allFourPts, order = undo.order, streakPts = bump.milestoneBonus ?: 0)
                    val days = (prefs[PrefKeys.ACTIVE_DAYS] ?: "").split("|").filter { it.isNotBlank() }
                    prefs[PrefKeys.ACTIVE_DAYS] = (days + today).distinct().takeLast(400).joinToString("|")
                    val bonus = bump.milestoneBonus
                    if (bonus != null) pts += bonus
                    streakEvent = when {
                        bump.restoredFrom > 0 -> RewardEvent(points = bonus ?: 0, title = if (faith) "Comeback! Your ${bump.newStreak}-day prayer streak is back" else "Comeback! Your ${bump.newStreak}-day practice streak is back", emoji = "💪", big = true)
                        bonus != null -> RewardEvent(points = bonus, title = if (faith) "${bump.newStreak}-day prayer streak!" else "${bump.newStreak}-day practice streak!", emoji = "🔥", big = true)
                        bump.usedShield -> RewardEvent(points = 0, title = "Streak Shield saved your ${bump.newStreak - 1}-day streak", emoji = "🛡️", big = true)
                        bump.comebackStarted > 0 -> RewardEvent(points = 0, title = if (faith) "Pray ${StreakComeback.DAYS_TO_RETURN - 1} more days in a row to win back your ${bump.comebackStarted}-day streak" else "Show up ${StreakComeback.DAYS_TO_RETURN - 1} more days in a row to win back your ${bump.comebackStarted}-day streak", emoji = "💪")
                        else -> null
                    }
                }
                // All four prayers in one day bonus
                val allFour = listOf(PrefKeys.PRAYER_0_DATE, PrefKeys.PRAYER_1_DATE, PrefKeys.PRAYER_2_DATE, PrefKeys.PRAYER_3_DATE)
                    .all { (prefs[it] ?: "") == today }
                if (allFour) pts += 20
                prefs[PrefKeys.PRAYER_UNDO] = PrayerUndo.serialize(PrayerUndo.marked(undo, index, 10, if (allFour) 20 else 0))
                prefs.award(pts)
                pts
            }
            streakEvent?.let { celebrate(it) }
        }
    }

    private val prayerKeys = listOf(PrefKeys.PRAYER_0_DATE, PrefKeys.PRAYER_1_DATE, PrefKeys.PRAYER_2_DATE, PrefKeys.PRAYER_3_DATE)

    /** Takes back prayer [index] marked today (see [completePrayerItem] and PrayerUndo). */
    fun unmarkPrayerItem(index: Int) = viewModelScope.launch {
        val today = todayString()
        val key = prayerKeys.getOrNull(index) ?: return@launch
        dataStore.edit { prefs ->
            if ((prefs[key] ?: "") != today) return@edit
            prefs.remove(key)
            val stillDone = prayerKeys.count { (prefs[it] ?: "") == today }
            // A season-walk day prayed today also holds today's streak, so it stays.
            val read = (prefs[PrefKeys.SEASON_READ] ?: "").split("|").toSet()
            val seasonToday = SeasonWalks.around(today, prefs[PrefKeys.FAITH_TRADITION] == FaithTradition.ORTHODOX.name).any { w -> runCatching { "${w.id}:${w.dayNumber(today)}" in read }.getOrDefault(false) }
            val u = PrayerUndo.unmark(PrayerUndo.today(prefs[PrefKeys.PRAYER_UNDO], today), index, stillDone, seasonToday)
            val r = PrayerUndo.today(prefs[PrefKeys.PRAYER_UNDO], today)
            if (u.restoreStreak) {
                prefs[PrefKeys.PRAYER_STREAK] = r.prevStreak
                if (r.prevLast.isBlank()) prefs.remove(PrefKeys.LAST_PRAYER_DATE) else prefs[PrefKeys.LAST_PRAYER_DATE] = r.prevLast
                if (r.prevComeback.isBlank()) prefs.remove(comebackKey(PrefKeys.PRAYER_STREAK)) else prefs[comebackKey(PrefKeys.PRAYER_STREAK)] = r.prevComeback
                prefs[PrefKeys.STREAK_SHIELDS] = r.prevShields
                if (!r.hadActiveDay) prefs[PrefKeys.ACTIVE_DAYS] = (prefs[PrefKeys.ACTIVE_DAYS] ?: "").split("|").filter { it.isNotBlank() && it != today }.joinToString("|")
            }
            prefs[PrefKeys.PRAYER_UNDO] = PrayerUndo.serialize(u.record)
            prefs.unaward(u.points)
        }
    }

    /** Un-marks the prayer marked most recently today ("Undo" beside "I prayed" buttons). */
    fun undoLastPrayer() {
        viewModelScope.launch {
            val prefs = dataStore.data.first()
            val rec = PrayerUndo.today(prefs[PrefKeys.PRAYER_UNDO], todayString())
            val last = rec.order.lastOrNull() ?: _state.value.prayerDone.indexOfLast { it }.takeIf { it >= 0 } ?: return@launch
            unmarkPrayerItem(last)
        }
    }
    fun incrementPrayerStreak() = markPrayerItem(0)

    /** Marks today's next prayer that isn't done yet; returns its index, or -1 when all four are done. */
    fun markNextPrayer(): Int {
        val next = _state.value.prayerDone.indexOfFirst { !it }
        if (next >= 0) markPrayerItem(next)
        return next
    }

    /**
     * "Amen, I prayed" in Pray about…: counts as today's next prayer, so it keeps the prayer streak like any other.
     * Returns the prayer it marked (-1: all four were done, so it paid the small "pray about" points instead), for [undoPrayedFromGuide].
     */
    fun prayedFromGuide(): Int {
        val next = markNextPrayer()
        if (next < 0) viewModelScope.launch { editAndCelebrate("Amen", "🙏") { prefs -> prefs.awardCapped("pray_about", 3, 5) } }
        return next
    }

    /** Takes back an "Amen, I prayed" tapped by mistake: the prayer it marked, or its "pray about" points. */
    fun undoPrayedFromGuide(marked: Int) {
        if (marked >= 0) unmarkPrayerItem(marked)
        else viewModelScope.launch { dataStore.edit { it.unawardCapped("pray_about", 5) } }
    }

    // ── Bible ─────────────────────────────────────────────────────────────────
    fun completeBibleReading() {
        viewModelScope.launch {
            val today = todayString()
            editAndCelebrate("Bible reading done", "📖") { prefs ->
                if ((prefs[PrefKeys.LAST_BIBLE_DATE] ?: "") == today) return@editAndCelebrate 0
                prefs[PrefKeys.BIBLE_UNDO] = today + "|" + (prefs[PrefKeys.LAST_BIBLE_DATE] ?: "")
                prefs[PrefKeys.LAST_BIBLE_DATE] = today
                prefs[PrefKeys.BIBLE_DAY]       = (prefs[PrefKeys.BIBLE_DAY] ?: 1) + 1
                prefs.award(15)
                15
            }
        }
    }
    fun advanceBibleDay() = completeBibleReading()

    /** The plan card's check: marks today's reading, or takes back one marked today (day, date and its 15 points). */
    fun toggleBibleReading() {
        if (!_state.value.bibleReadToday) { completeBibleReading(); return }
        viewModelScope.launch {
            val today = todayString()
            dataStore.edit { prefs ->
                val undo = prefs[PrefKeys.BIBLE_UNDO] ?: ""
                if ((prefs[PrefKeys.LAST_BIBLE_DATE] ?: "") != today || undo.substringBefore('|') != today) return@edit
                val prev = undo.substringAfter('|', "")
                if (prev.isBlank()) prefs.remove(PrefKeys.LAST_BIBLE_DATE) else prefs[PrefKeys.LAST_BIBLE_DATE] = prev
                prefs[PrefKeys.BIBLE_DAY] = ((prefs[PrefKeys.BIBLE_DAY] ?: 1) - 1).coerceAtLeast(1)
                prefs.remove(PrefKeys.BIBLE_UNDO)
                prefs.unaward(15)
            }
        }
    }

    /**
     * A chapter read or heard to its end in the Bible. It counts as today's Bible reading, and as the next
     * Walk-through-the-Bible chapter when it is that one, so nobody has to come back and tick either by hand.
     */
    fun chapterRead(book: String, ch: Int) {
        if (!_state.value.bibleReadToday) completeBibleReading()
        val p = bibleWalkProgress()
        if (p.started && p.read < p.unlocked) {
            val (b, c) = BibleWalk.chapter(p.read + 1)
            if (b.name.equals(book, ignoreCase = true) && c == ch) markBibleChapterRead()
        }
    }

    // ── Steps ─────────────────────────────────────────────────────────────────
    /**
     * Steps that came from a backup count in groups once the backup proves to be this account's own: the app signed
     * the step history it backed up with the account's key (Backup.snapshot), and the same key is here again once the
     * server has vouched for this phone. A backup without that signature, or with another account's, stays held back.
     */
    private suspend fun settleRestoredSteps() {
        val key = StepTrust.key(getApplication()) ?: return   // not vouched for (yet): try again at the next start
        try {
            dataStore.edit { prefs ->
                val raw = prefs[PrefKeys.RESTORED_STEPS] ?: return@edit
                val j = runCatching { org.json.JSONObject(raw) }.getOrNull()
                val sig = j?.optString("sig").orEmpty()
                if (j != null && sig.isNotBlank() && StepTrust.signature(key, GroupSteps.backupPayload(j.optString("h"), j.optString("u"))) == sig) {
                    prefs[PrefKeys.UNCOUNTED_STEPS] = serializeStepHistory(
                        GroupSteps.reown(parseStepHistory(prefs[PrefKeys.UNCOUNTED_STEPS] ?: ""), parseStepHistory(j.optString("h")), parseStepHistory(j.optString("u"))))
                }
                prefs.remove(PrefKeys.RESTORED_STEPS)
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {}
    }

    /** Called by the hardware step counter (cumulative steps since boot). */
    fun onStepSensor(totalSinceBoot: Long) {
        viewModelScope.launch {
            drainStepLedger()   // steps the background worker recorded while the app was closed
            var delta = 0
            dataStore.edit { prefs ->
                val read = readStepCounter(prefs[PrefKeys.LAST_SENSOR_STEPS] ?: -1L, totalSinceBoot)
                prefs[PrefKeys.LAST_SENSOR_STEPS] = read.newBaseline
                delta = StepGuard.cap(getApplication(), read.delta)   // drop steps no person could have walked
            }
            if (delta > 0) applySteps(delta)
            applyStepClawback(getApplication())   // and take back the ones a machine made
        }
    }

    /**
     * Rings and watches: reads Health Connect (at most every 10 minutes unless [force]) and, if the person keeps "use
     * steps from my ring or watch" on, raises each day's steps to the wearable's count when it counted more than the
     * phone. The two are never added together. Steps from earlier days only update that day (see addPastSteps).
     */
    /** The weekly day of rest: DayPlan.SUNDAY, DayPlan.SATURDAY, or DayPlan.SABBATH_OFF. */
    fun setSabbathDay(day: Int) {
        val d = if (day == DayPlan.SUNDAY || day == DayPlan.SATURDAY) day else DayPlan.SABBATH_OFF
        viewModelScope.launch { dataStore.edit { it[PrefKeys.SABBATH_DAY] = d } }
    }

    fun syncHealth(force: Boolean = false) {
        viewModelScope.launch {
            val app = getApplication<android.app.Application>()
            val today = todayString()
            // What the app itself has measured for each day. A day the ring or watch apps hold more for is gone
            // through record by record, and only what passes can add to the day or stand in for typed-in steps.
            val mine = _state.value.groupStepHistory
            val snap = com.holysteps.app.health.HealthSync.sync(app, force, mine) ?: return@launch
            if (!com.holysteps.app.health.HealthSync.ui.value.useSteps) return@launch
            for ((date, wearable) in snap.stepsByDay.toSortedMap()) {
                if (date >= today) continue
                addPastSteps(date, wearable = wearable) { before -> com.holysteps.app.health.HealthLogic.stepsToAdd(before, wearable) }
            }
            // Only from a day gone through record by record (stepsByDay): the number shown for today alone is not.
            snap.stepsByDay[today]?.let { todayWearable ->
                addTodaySteps(wearable = todayWearable) { existing -> com.holysteps.app.health.HealthLogic.stepsToAdd(existing, todayWearable) }
            }
        }
    }

    /** Applies steps StepSyncWorker recorded while the app was closed, each against the day it was walked.
     *  Today's steps go through the normal reward/goal/streak logic; steps from earlier days only update
     *  that day's history and the lifetime total (a past day can't retroactively earn today's rewards). */
    private suspend fun drainStepLedger() {
        var pending: Map<String, Int> = emptyMap()
        dataStore.edit { prefs ->
            pending = parseStepLedger(prefs[PrefKeys.BG_STEP_LEDGER] ?: "")
            if (pending.isNotEmpty()) prefs[PrefKeys.BG_STEP_LEDGER] = ""
        }
        val today = todayString()
        for ((date, steps) in pending.toSortedMap()) {
            if (steps <= 0) continue
            if (date == today) applySteps(steps) else applyPastSteps(date, steps)
        }
    }

    private suspend fun applyPastSteps(date: String, steps: Int) = addPastSteps(date) { steps }

    /**
     * Adds steps to an earlier day: [deltaFor] gets that day's count so far and says how many to add. [wearable]: a
     * ring or watch counted this many that day, which also vouches for steps that were only typed in (GroupSteps).
     */
    private suspend fun addPastSteps(date: String, wearable: Long? = null, deltaFor: (before: Int) -> Int) {
        val today = todayString()
        var event: RewardEvent? = null
        editAndCelebrate("Step goal reached!", "👣") { prefs ->
            val history = parseStepHistory(prefs[PrefKeys.STEP_HISTORY] ?: "").toMutableMap()
            val before = history[date] ?: 0
            vouchedByWearable(prefs, date, before, wearable)
            val steps = withinDay(before, deltaFor(before))
            if (steps <= 0) return@editAndCelebrate 0
            if (wearable != null && anotherAccountsDay(prefs, date)) holdBack(prefs, date, steps)
            prefs[PrefKeys.TOTAL_STEPS] = (prefs[PrefKeys.TOTAL_STEPS] ?: 0L) + steps
            val after = before + steps
            history[date] = after
            prefs[PrefKeys.STEP_HISTORY] = serializeStepHistory(history)

            // Steps recorded in the background still earn what they earned the day they were walked.
            var pts = 0
            val (journeyPts, journeyEvent) = prefs.applyJourney(steps)
            pts += journeyPts
            if (journeyEvent != null) event = journeyEvent

            // The walking streak only ever moves forward: a day is credited once, never before one already credited.
            val goal = prefs[PrefKeys.STEP_GOAL] ?: 8000
            val lastGoalDate = prefs[PrefKeys.LAST_WALK_GOAL_DATE] ?: ""
            if (date < today && before < goal && after >= goal && date > lastGoalDate && date !in prefs.pacingRestDays()) {
                val (goalPts, goalEvent) = prefs.awardWalkGoal(date)
                pts += goalPts
                if (goalEvent != null) event = goalEvent
            }
            pts
        }
        event?.let { celebrate(it) }
    }

    /**
     * Ends premium that came from a purchased subscription which Google Play says is no longer active. Reads the
     * stored flags inside the edit (not the in-memory state, which may not have loaded yet at startup), and never
     * touches access an admin granted from the console: Play knows nothing about that.
     */
    private suspend fun revokeLapsedSubscription() {
        // Play on this phone may be signed in to another Google account: while the server still has Google's own
        // verified end date for the older subscription ahead of now, keep it (a refund or expiry reaches the server).
        if (OlderPlayTier.serverVouches(_state.value.planAccount, PlanClock.now())) return
        var revoked = false
        dataStore.edit { prefs ->
            if ((prefs[PrefKeys.IS_PREMIUM] ?: false) && !(prefs[PrefKeys.ADMIN_GRANTED_PREMIUM] ?: false)) {
                prefs[PrefKeys.IS_PREMIUM] = false
                prefs.remove(PrefKeys.SUBSCRIPTION_PLAN)
                prefs.remove(PrefKeys.SUBSCRIPTION_TIER)
                prefs[PrefKeys.FREE_AI_QUERIES] = minOf(prefs[PrefKeys.FREE_AI_QUERIES] ?: 3, 3)   // back to the free allowance
                revoked = true
            }
        }
        if (!revoked) return
        _state.update { it.copy(freeAiQueriesLeft = minOf(it.freeAiQueriesLeft, 3), user = it.user.copy(isPremium = false, subscriptionPlan = null, subscriptionTier = null)) }
        // Tell the server Play-based premium has ended (it only ever ends Play premium, never a license or comp).
        viewModelScope.launch { Entitlements.sync(emptyList()) }
    }

    /** Rebuilds today's state; call when the app returns to the foreground or the date/time/time zone changes. */
    fun refreshDay() {
        dayTick.value = dayTick.value + 1
        viewModelScope.launch { drainStepLedger() }
    }

    /** The older Play subscription state last checked again because of an account update (see the doc observer). */
    private var lastPlayRecheck: Pair<Long, Boolean>? = null

    /** Google Play's own payment messages (declined card, account hold), shown over [activity] when there are any. */
    fun showPaymentMessages(activity: android.app.Activity) = billingManager.showPaymentMessages(activity)

    fun setHasStepSensor(has: Boolean) {
        _state.update { it.copy(hasStepSensor = has) }
    }

    fun setStepPermission(granted: Boolean) {
        _state.update { if (it.stepPermissionGranted == granted) it else it.copy(stepPermissionGranted = granted) }
    }

    /** Switches the app's light/dark appearance and persists the choice immediately. */
    fun setThemeMode(mode: ThemeMode) {
        _state.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[PrefKeys.THEME_MODE] = mode.name }
        }
    }

    private suspend fun applySteps(steps: Int) = addTodaySteps { steps }

    /**
     * [asked] new steps for a day that already has [existing], kept under the most one day can hold
     * ([StepRules.DAY_MAX], more than a marathon day). What doesn't fit is dropped and goes into the trust report.
     */
    private fun withinDay(existing: Int, asked: Int): Int {
        if (asked <= 0) return asked
        val fits = minOf(asked, (StepRules.DAY_MAX - existing).coerceAtLeast(0))
        if (fits < asked) StepGuard.noteRejected(getApplication(), asked - fits)
        return fits
    }

    /**
     * True for a day on which another account had steps on this phone before this one signed in. A ring or watch
     * can't make such a day count here, or one walk would count for both accounts.
     */
    private fun anotherAccountsDay(prefs: Preferences, date: String): Boolean = date in (prefs[PrefKeys.OTHER_ACCOUNT_DAYS] ?: "").split('|')

    /** Records [steps] of [date] as not counting in groups (GroupSteps). */
    private fun holdBack(prefs: androidx.datastore.preferences.core.MutablePreferences, date: String, steps: Int) {
        if (steps <= 0) return
        val uncounted = parseStepHistory(prefs[PrefKeys.UNCOUNTED_STEPS] ?: "")
        prefs[PrefKeys.UNCOUNTED_STEPS] = serializeStepHistory(uncounted + (date to (uncounted[date] ?: 0) + steps))
    }

    /** A ring or watch counted [wearable] steps on [date], which had [before]: less of that day is unmeasured now. */
    private fun vouchedByWearable(prefs: androidx.datastore.preferences.core.MutablePreferences, date: String, before: Int, wearable: Long?) {
        if (wearable == null || wearable <= 0 || wearable > com.holysteps.app.health.HealthLogic.MAX_DAILY_STEPS) return
        if (anotherAccountsDay(prefs, date)) return
        val uncounted = parseStepHistory(prefs[PrefKeys.UNCOUNTED_STEPS] ?: "")
        val held = uncounted[date] ?: return
        val left = GroupSteps.afterWearable(before, held, wearable)
        if (left != held) prefs[PrefKeys.UNCOUNTED_STEPS] = serializeStepHistory((uncounted + (date to left)).filterValues { it > 0 })
    }

    /**
     * Adds steps to today: [deltaFor] gets today's count so far and says how many to add (0 or less: nothing).
     * [typedIn]: nothing measured these steps, so they count in your own day but not in groups. [wearable]: a ring or
     * watch counted this many today (see [addPastSteps]).
     */
    private suspend fun addTodaySteps(typedIn: Boolean = false, wearable: Long? = null, recordUndo: Boolean = false, deltaFor: (existing: Int) -> Int) {
        val today = todayString()
        val stateGoal = _state.value.user.stepGoal
        val dayTarget = try { _state.value.todayStepTarget(today) } catch (_: Exception) { 0 }
        var streakEvent: RewardEvent? = null
        editAndCelebrate("Step goal reached!", "👣") { prefs ->
            val lastDate = prefs[PrefKeys.LAST_STEP_DATE] ?: ""
            val existing = if (lastDate == today) prefs[PrefKeys.TODAY_STEPS] ?: 0 else 0
            vouchedByWearable(prefs, today, existing, wearable)
            val steps = withinDay(existing, deltaFor(existing))
            if (steps <= 0) return@editAndCelebrate 0
            // For a walk added by hand: what it changes, so it can be taken back (undoManualWalk).
            val before = if (recordUndo) ManualWalkUndo(steps, 0, prevStreak = prefs[PrefKeys.WALK_STREAK] ?: 0,
                prevGoalDate = prefs[PrefKeys.LAST_WALK_GOAL_DATE] ?: "", prevComeback = prefs[comebackKey(PrefKeys.WALK_STREAK)] ?: "",
                prevShields = prefs[PrefKeys.STREAK_SHIELDS] ?: 0) else null
            val journeysBefore = (prefs[PrefKeys.COMPLETED_JOURNEYS] ?: "").split("|").toSet()
            if (typedIn || (wearable != null && anotherAccountsDay(prefs, today))) holdBack(prefs, today, steps)
            val newTotal = existing + steps
            prefs[PrefKeys.TODAY_STEPS]    = newTotal
            prefs[PrefKeys.TOTAL_STEPS]    = (prefs[PrefKeys.TOTAL_STEPS] ?: 0L) + steps
            prefs[PrefKeys.LAST_STEP_DATE] = today
            val history = parseStepHistory(prefs[PrefKeys.STEP_HISTORY] ?: "") + (today to newTotal)
            prefs[PrefKeys.STEP_HISTORY] = serializeStepHistory(history)

            // Bible Journey progress — every stop crossed is rewarded
            val (journeyPts, journeyEvent) = prefs.applyJourney(steps)
            if (journeyEvent != null) streakEvent = journeyEvent

            // Today's goal is the day's target: gentler on a gentle or recovery day. On the Sabbath there is none, so
            // only the person's own full goal earns it. Credited once a day, whenever the target is met (it can drop
            // later in the day, after a check-in).
            val fullGoal = prefs[PrefKeys.STEP_GOAL] ?: 8000
            // (Until the saved profile has loaded, the plan was worked out from another goal: use the saved one.)
            val goal = if (dayTarget > 0 && stateGoal == fullGoal) minOf(dayTarget, fullGoal) else fullGoal
            // A pacing rest day has no goal to chase: walking extra then is exactly what pacing tries to prevent.
            val pacingRest = today in prefs.pacingRestDays()
            val reached = !pacingRest && newTotal >= goal && (prefs[PrefKeys.LAST_WALK_GOAL_DATE] ?: "") != today
            val pts = if (reached) {
                val (goalPts, goalEvent) = prefs.awardWalkGoal(today)
                if (goalEvent != null) streakEvent = goalEvent
                goalPts + journeyPts
            } else journeyPts
            if (before != null) {
                val finished = (prefs[PrefKeys.COMPLETED_JOURNEYS] ?: "").split("|").firstOrNull { it.isNotBlank() && it !in journeysBefore } ?: ""
                prefs[PrefKeys.MANUAL_WALK_UNDO] = UndoStack.push(prefs[PrefKeys.MANUAL_WALK_UNDO], today,
                    before.copy(points = pts, reachedGoal = reached, finishedJourney = finished).serialize())
            }
            pts
        }
        streakEvent?.let { celebrate(it) }
    }

    // ── Symptoms / flow ───────────────────────────────────────────────────────
    fun updateSymptoms(symptoms: Set<String>) {
        viewModelScope.launch {
            val today = todayString()
            editAndCelebrate("Symptoms logged", "🌸") { prefs ->
                val wasEmpty = (prefs[PrefKeys.SYMPTOM_DATE] ?: "") != today ||
                               (prefs[PrefKeys.SYMPTOMS_TODAY] ?: "").isBlank()
                prefs[PrefKeys.SYMPTOMS_TODAY] = symptoms.joinToString("|")
                prefs[PrefKeys.SYMPTOM_DATE]   = today
                // Keep a per-day history (with cycle day) for pattern insights
                val cycleDay = if (_state.value.hasCycleData()) _state.value.currentCycleDay else 0
                parseCheckIns(prefs[PrefKeys.CHECKIN_HISTORY] ?: "[]").lastOrNull { it.date == today }?.let { c ->
                    prefs[PrefKeys.CHECKIN_HISTORY] = serializeCheckIns(
                        upsertCheckIn(parseCheckIns(prefs[PrefKeys.CHECKIN_HISTORY] ?: "[]"), c.copy(symptoms = symptoms))
                    )
                }
                val history = parseSymptomHistory(prefs[PrefKeys.SYMPTOM_HISTORY] ?: "")
                    .filterNot { it.date == today }
                val updated = if (symptoms.isEmpty()) history
                              else history + SymptomLog(today, cycleDay, symptoms.map { it.replace(",", " ") }.toSet())
                prefs[PrefKeys.SYMPTOM_HISTORY] = serializeSymptomHistory(updated)
                if (wasEmpty && symptoms.isNotEmpty()) { prefs.award(5); 5 } else 0
            }
        }
    }

    /** Today's flow from the Flow today slider ("None", "Spotting", "Light", "Medium", "Heavy", "Very heavy"). Today becomes
     *  a period day with that flow (spotting is kept but never starts or extends a period), or with "None" stops being
     *  one, and the cycle is worked out again. For 10 seconds Undo puts everything back as it was (undoPeriodSave). */
    fun logFlow(flow: String, newPeriod: Boolean = false) {
        viewModelScope.launch {
            val today = todayString()
            var save: PeriodSave? = null
            var before: Map<Preferences.Key<*>, Any?> = emptyMap()
            dataStore.edit { prefs ->
                before = periodSaveKeys.associateWith { prefs[it] }
                if (PeriodDays.isNoneLabel(flow)) {
                    // No bleeding today: today's mark comes off (a period ends after a day with no flow).
                    val days = PeriodDays.parse(prefs[PrefKeys.PERIOD_DAYS])
                    val legacy = prefs.legacyPeriodStarts(days)
                    save = prefs.writePeriodDays(days - today, legacy, today)
                    prefs[PrefKeys.FLOW_TODAY] = PeriodDays.NONE_LABEL
                    prefs[PrefKeys.FLOW_DATE] = today
                    return@edit
                }
                prefs[PrefKeys.FLOW_TODAY] = flow
                prefs[PrefKeys.FLOW_DATE]  = today
                val f = PeriodDays.fromLabel(flow) ?: return@edit
                val days = PeriodDays.parse(prefs[PrefKeys.PERIOD_DAYS])
                val legacy = prefs.legacyPeriodStarts(days)
                // "Yes, a new period": today starts one, and the start before it isn't turned into days.
                if (newPeriod && PeriodDays.isBleeding(f)) {
                    val draft = PeriodDays.Draft(days, newStarts = prefs.confirmedPeriodStarts())
                    val d = PeriodDays.tapNewPeriod(draft, today, f, prefs[PrefKeys.PERIOD_LENGTH] ?: 5, today)
                    save = prefs.writePeriodDays(d.days, legacy, today, d.newStarts)
                    return@edit
                }
                val draft = PeriodDays.logFlow(PeriodDays.Draft(days), legacy, today, f, prefs[PrefKeys.PERIOD_LENGTH] ?: 5, today)
                save = prefs.writePeriodDays(draft.days, legacy - draft.converted, today)
            }
            // Anything that can be set can be taken back: Undo restores today's flow and the period exactly as before.
            periodUndo = before to 0
            _periodUndoUntil.value = System.currentTimeMillis() + PERIOD_UNDO_MS
            save?.let { afterPeriodSave(it) }
        }
    }

    // ── Men's wellness check-in ───────────────────────────────────────────────
    fun saveWellnessCheckIn(energy: Int) {
        viewModelScope.launch {
            val today = todayString()
            editAndCelebrate("Check-in saved", "⚡") { prefs ->
                val first = (prefs[PrefKeys.CHECKIN_DATE] ?: "") != today
                prefs[PrefKeys.CHECKIN_DATE]   = today
                prefs[PrefKeys.CHECKIN_ENERGY] = energy
                if (first) { prefs.award(5); 5 } else 0
            }
        }
    }

    // ── Life stage (women) ────────────────────────────────────────────────────
    /** Switching to post-menopause hides the cycle tracker (data is kept, so switching
     *  back restores it). The coach note is regenerated so it never mentions a cycle. */
    /** Lets someone fix the answer they gave in onboarding. Cycle, Vitality or Wellness follow it at once; no logs are deleted. */
    fun updateGender(gender: UserGender) = viewModelScope.launch {
        if (gender == UserGender.UNSET) return@launch
        // Gender is set once (at sign-up, or the first time an older account chooses) and can't be changed in the app.
        dataStore.edit { prefs ->
            val current = prefs[PrefKeys.USER_GENDER]?.let { runCatching { UserGender.valueOf(it) }.getOrNull() } ?: UserGender.UNSET
            if (current == UserGender.UNSET) prefs[PrefKeys.USER_GENDER] = gender.name
        }
    }
    /** The self-attested birth year for AI chat (see AiAge): Profile's, else the stakes one, else 0. */
    fun aiBirthYear(): Int = AiAge.year(_state.value.user.birthYear, WebStakes.ageYear(getApplication()))

    /** Saved once from the chat's age question: kept as the profile birth year (and for stakes, if not given yet). */
    fun setAiBirthYear(year: Int) {
        if (!AiAge.valid(year)) return
        if (WebStakes.ageYear(getApplication()) <= 0) WebStakes.setAgeYear(getApplication(), year)
        _state.update { it.copy(user = it.user.copy(birthYear = year)) }
        updateBirthYear(year)
    }
    fun updateBirthYear(year: Int) = viewModelScope.launch {
        dataStore.edit { prefs -> if (year <= 0) prefs.remove(PrefKeys.BIRTH_YEAR) else prefs[PrefKeys.BIRTH_YEAR] = year }
        // The account learns only the resulting 18+ yes/no (adultConfirmed), never the year.
        val uid = _state.value.firebaseUid
        if (uid.isNotBlank()) {
            try {
                repo.upsertPublicProfile(uid, PublicUserDoc(
                    displayName = _state.value.firebaseDisplayName,
                    duelRating = _state.value.duelRating,
                    lastActiveAt = System.currentTimeMillis(),
                    appVersion = com.holysteps.app.BuildConfig.VERSION_NAME,
                    adultConfirmed = WebStakes.adult(year)
                ))
            } catch (_: Exception) { /* next app open retries */ }
        }
    }
    fun setShowAllContent(on: Boolean) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.SHOW_ALL_CONTENT] = on }
    }
    /** One choice for her season: sets the life stage and the cycle goal together. */
    fun setSeason(season: Season) {
        viewModelScope.launch {
            val goal = season.goal ?: if (season == Season.PERIMENOPAUSE) CycleGoal.SYMPTOMS else CycleGoal.WELLNESS
            // One transaction prevents a frame where (for example) Perimenopause is paired with the old Pregnancy goal.
            dataStore.edit { prefs ->
                prefs[PrefKeys.LIFE_STAGE] = season.stage.name
                prefs[PrefKeys.CYCLE_GOAL] = goal.name
                if (goal == CycleGoal.PREGNANT && prefs[PrefKeys.PREGNANCY_DUE].isNullOrBlank()) {
                    prefs[PrefKeys.LAST_PERIOD]?.takeIf { it.length == 10 }?.let {
                        prefs[PrefKeys.PREGNANCY_DUE] = CycleSigns.dueFromLastPeriod(it)
                    }
                } else if (goal != CycleGoal.PREGNANT) {
                    // The due date represents the current pregnancy, not history. Keeping it after a season change
                    // makes water, exercise and Home cards silently behave as if she were still pregnant.
                    prefs.remove(PrefKeys.PREGNANCY_DUE)
                }
            }
            refreshAdaptiveCoachNote(force = true)
        }
    }

    fun updateLifeStage(stage: LifeStage) {
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[PrefKeys.LIFE_STAGE] = stage.name }
            refreshAdaptiveCoachNote(force = true)
        }
    }

    // ── Daily check-in (everyone) — feeds the coach, Trends and the daily score ─
    fun saveDailyCheckIn(
        mood: Int, energy: Int, clarity: Int, peace: Int,
        sleep: String, symptoms: Set<String>, gratitude: String
    ) {
        val snapshot = _state.value
        val today = todayString()
        val rhythm = when {
            snapshot.user.gender == UserGender.MALE -> snapshot.mensPhase.name
            snapshot.isPostMenopause() -> vitalityFocusFor(todayDayOfWeek()).name
            snapshot.hasCycleData() -> snapshot.cyclePhase.name
            else -> ""
        }
        val entry = DailyCheckIn(
            date = today,
            mood = mood.coerceIn(1, 5), energy = energy.coerceIn(1, 5),
            clarity = clarity.coerceIn(1, 5), peace = peace.coerceIn(1, 5),
            sleep = sleep, symptoms = symptoms,
            gratitude = gratitude.trim().replace("\n", " ").take(200),
            rhythm = rhythm, savedMs = System.currentTimeMillis()
        )
        viewModelScope.launch {
            var firstToday = false
            var changedSignals = false
            var insight = ""
            var streak = 0
            var milestoneBonus = 0
            editAndCelebrate("Checked in", "📝") { prefs ->
                val history = parseCheckIns(prefs[PrefKeys.CHECKIN_HISTORY] ?: "[]")
                val previous = history.lastOrNull { it.date == today }
                firstToday = previous == null
                changedSignals = previous == null || previous.energy != entry.energy ||
                    previous.sleep != entry.sleep || previous.mood != entry.mood
                val updated = upsertCheckIn(history, entry)
                prefs[PrefKeys.CHECKIN_HISTORY] = serializeCheckIns(updated)
                insight = instantInsight(entry, history)
                streak = checkInStreak(updated, today)

                // Keep the older single-day stores in sync so every existing screen agrees.
                if (sleep.isNotBlank()) {
                    prefs[PrefKeys.SLEEP_DATE] = today
                    prefs[PrefKeys.SLEEP_QUALITY] = sleep
                }
                prefs[PrefKeys.CHECKIN_DATE] = today
                prefs[PrefKeys.CHECKIN_ENERGY] = entry.energy
                if (symptoms.isNotEmpty() || (prefs[PrefKeys.SYMPTOM_DATE] ?: "") == today) {
                    prefs[PrefKeys.SYMPTOMS_TODAY] = symptoms.joinToString("|")
                    prefs[PrefKeys.SYMPTOM_DATE] = today
                    val cycleDay = if (snapshot.hasCycleData()) snapshot.currentCycleDay else 0
                    val symptomHistory = parseSymptomHistory(prefs[PrefKeys.SYMPTOM_HISTORY] ?: "").filterNot { it.date == today }
                    prefs[PrefKeys.SYMPTOM_HISTORY] = serializeSymptomHistory(
                        if (symptoms.isEmpty()) symptomHistory
                        else symptomHistory + SymptomLog(today, cycleDay, symptoms.map { it.replace(",", " ") }.toSet())
                    )
                }
                if (firstToday) {
                    milestoneBonus = when (streak) { 7 -> 25; 30 -> 100; 100 -> 300; 365 -> 1000; else -> 0 }
                    val pts = 5 + milestoneBonus
                    prefs.award(pts)
                    pts
                } else 0
            }
            _state.update { it.copy(lastCheckInInsight = insight) }
            if (milestoneBonus > 0) {
                celebrate(RewardEvent(points = milestoneBonus, title = "$streak-day check-in streak!", emoji = "📈", big = true))
            }
            // The AI coach note reads today's check-in, so refresh it when the signals changed.
            if (changedSignals) refreshAdaptiveCoachNote(force = true)
        }
    }

    fun clearCheckInInsight() {
        _state.update { it.copy(lastCheckInInsight = "") }
    }

    // ── Daily Coach ───────────────────────────────────────────────────────────
    /** A guided session finished in the routine player. First session of the day earns
     *  20 points, extra sessions 10; repeating the same routine the same day earns none. */
    fun completeCoachRoutine(routineId: String) {
        val routine = routineById(routineId) ?: return
        val today = todayString()
        viewModelScope.launch {
            editAndCelebrate("${routine.title} complete", routine.kind.emoji) { prefs ->
                val log = parseCoachLog(prefs[PrefKeys.COACH_LOG] ?: "[]")
                val firstToday = log.none { it.date == today }
                val repeat = log.any { it.date == today && it.routineId == routineId }
                prefs[PrefKeys.COACH_LOG] = serializeCoachLog(
                    log + CoachSession(today, routineId, routine.kind, routine.minutes, System.currentTimeMillis())
                )
                when {
                    repeat -> 0
                    firstToday -> { prefs.award(20); 20 }
                    else -> { prefs.award(10); 10 }
                }
            }
        }
    }

    /** "Amen" on today's coach scripture. */
    fun markCoachWordRead() {
        val today = todayString()
        viewModelScope.launch {
            // Faith in Fitness: the Scripture wording only at Full; the card says "Done" below Full, and so does this.
            val full = fitnessFaithFull(_state.value)
            editAndCelebrate(if (full) "Today's word received" else "Today's reflection done", if (full) "📖" else "✅") { prefs ->
                val first = (prefs[PrefKeys.COACH_WORD_DATE] ?: "") != today
                prefs[PrefKeys.COACH_WORD_DATE] = today
                if (first) { prefs.award(5); 5 } else 0
            }
        }
    }

    /** Takes back today's "Amen" on the coach word (tapped by mistake), with its 5 points. */
    fun unmarkCoachWordRead() {
        val today = todayString()
        viewModelScope.launch {
            dataStore.edit { prefs ->
                if ((prefs[PrefKeys.COACH_WORD_DATE] ?: "") != today) return@edit
                prefs.remove(PrefKeys.COACH_WORD_DATE)
                prefs.unaward(5)
            }
        }
    }

    // ── Audio Sanctuary preferences ───────────────────────────────────────────
    fun setSanctuaryVoice(voiceName: String) = viewModelScope.launch {
        // Whatever is playing switches to the new voice straight away, not just the next session.
        com.holysteps.app.audio.SanctuaryEngine.setVoice(voiceName)
        dataStore.edit { prefs -> prefs[PrefKeys.SANCTUARY_VOICE] = voiceName }
    }
    fun setSanctuarySoundscape(name: String) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.SANCTUARY_SOUNDSCAPE] = name }
    }
    fun setSanctuaryAmbientVolume(volume: Float) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.SANCTUARY_AMBIENT_VOL] = volume.coerceIn(0f, 1f) }
    }
    /** Minutes of ambience after narration ends (-1 = automatic: 30 for sleep/evening, else off). */
    fun setSanctuaryAfterglow(minutes: Int) = viewModelScope.launch {
        dataStore.edit { prefs -> prefs[PrefKeys.SANCTUARY_AFTERGLOW] = minutes.coerceIn(-1, 120) }
    }

    // ── Perfect day: prayer + devotional + step goal + (journal or wellness log) ──
    private fun maybeAwardPerfectDay() {
        val s = _state.value
        val today = todayString()
        val wellnessDone = s.todayCheckIn != null || if (s.user.gender == UserGender.MALE) s.checkInDoneToday
                           else s.symptomsToday.isNotEmpty() || s.journaledToday
        val allDone = s.prayerDone.any { it } && s.devotionalReadToday &&
                      s.todaySteps >= s.todayStepTarget(today) && wellnessDone
        if (!allDone || perfectDayAwardLaunchedFor == today) return
        perfectDayAwardLaunchedFor = today
        viewModelScope.launch {
            var awarded = false
            dataStore.edit { prefs ->
                if ((prefs[PrefKeys.PERFECT_DAY_DATE] ?: "") != today) {
                    prefs[PrefKeys.PERFECT_DAY_DATE] = today
                    prefs[PrefKeys.PERFECT_DAYS] = (prefs[PrefKeys.PERFECT_DAYS] ?: 0) + 1
                    prefs.award(50)
                    awarded = true
                }
            }
            if (awarded) celebrate(RewardEvent(points = 50, title = "Perfect Day! Every goal complete", emoji = "🌟", big = true))
        }
    }

    // ── Real-stakes challenges ───────────────────────────────────────────────
    // PLEDGE TRACKING ONLY. HolySteps never charges, holds, or pays out money
    // for these — the "stake" and "bonus" a user enters are numbers they record
    // for their own accountability. Wiring real escrow/payouts needs a payment
    // processor and a legal/compliance review that hasn't happened yet.

    fun startChallenge(metric: ChallengeMetric, durationDays: Int, stakeCents: Long, bonusPercent: Int) {
        if (!_state.value.user.canUse(Feature.REAL_STAKES)) {
            showPaywall(PaywallReason.REAL_STAKES_CHALLENGE)
            return
        }
        if (durationDays <= 0 || stakeCents < 0) return
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val current = parseChallenges(prefs[PrefKeys.CHALLENGES] ?: "[]")
                val challenge = Challenge(
                    id = UUID.randomUUID().toString(), metric = metric, durationDays = durationDays,
                    stakeCents = stakeCents, bonusPercent = bonusPercent, startDate = todayString()
                )
                prefs[PrefKeys.CHALLENGES] = serializeChallenges(current + challenge)
            }
            val faithNow = _state.value.user.contentMode.isFaith
            celebrate(RewardEvent(points = 0, title = "Challenge started: ${metric.labelFor(faithNow)}", emoji = metric.emojiFor(faithNow)))
        }
    }

    /** Withdraw before the window closes. No penalty either way — there's no real money to forfeit. */
    fun cancelChallenge(id: String) {
        viewModelScope.launch {
            // Money on it: the server must agree first (free only in the first 24 hours).
            val c = _state.value.challenges.firstOrNull { it.id == id }
            if (c != null && c.stakeId.isNotBlank() && !WebStakes.settled(c.stakeStatus)) {
                when (val r = WebStakes.cancel(c.stakeId)) {
                    is WebStakes.Out.Err -> { celebrate(RewardEvent(points = 0, title = r.message, emoji = "💪")); return@launch }
                    is WebStakes.Out.Ok -> updateChallenge(id) { it.copy(stakeStatus = r.stake.status) }
                }
            }
            dataStore.edit { prefs ->
                val current = parseChallenges(prefs[PrefKeys.CHALLENGES] ?: "[]")
                val updated = current.map {
                    if (it.id == id && it.status == ChallengeStatus.ACTIVE)
                        it.copy(status = ChallengeStatus.CANCELLED, endedDate = todayString())
                    else it
                }
                prefs[PrefKeys.CHALLENGES] = serializeChallenges(updated)
            }
        }
    }

    fun deleteChallenge(id: String) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val current = parseChallenges(prefs[PrefKeys.CHALLENGES] ?: "[]")
                prefs[PrefKeys.CHALLENGES] = serializeChallenges(current.filterNot { it.id == id })
            }
        }
    }

    /**
     * Credits, fails, or completes each active challenge for today. A challenge's
     * day is credited the moment its metric is met "today." If a full calendar
     * day ever passes with no credit (a gap of 2+ days since the last credit),
     * that means a day was skipped entirely, so the challenge fails — this is a
     * pledge the user made to themselves; no Streak Shield softens it the way one
     * would a normal streak.
     */
    private fun maybeAdvanceChallenges() {
        val s = _state.value
        val today = todayString()
        val stepGoalMetToday = s.todaySteps >= s.user.stepGoal
        val prayerMetToday = s.prayerDone.any { it }

        viewModelScope.launch {
            val completed = mutableListOf<Challenge>()
            dataStore.edit { prefs ->
                val current = parseChallenges(prefs[PrefKeys.CHALLENGES] ?: "[]")
                // Patent design-around P2: a step-goal challenge earns flat points on each goal day it credits.
                var dayPts = 0
                val updated = current.map { c ->
                    if (c.status != ChallengeStatus.ACTIVE || c.lastCreditedDate == today) return@map c

                    val metToday = when (c.metric) {
                        ChallengeMetric.STEP_GOAL -> stepGoalMetToday
                        ChallengeMetric.PRAYER    -> prayerMetToday
                    }
                    val reference = c.lastCreditedDate.ifBlank { c.startDate }
                    val gap = daysBetween(reference, today)

                    when {
                        gap >= 2 -> c.copy(status = ChallengeStatus.FAILED, endedDate = today)
                        metToday -> {
                            dayPts += StreakRewards.challengeDayPoints(c.metric)
                            val hit = c.daysHit + 1
                            if (hit >= c.durationDays) {
                                val done = c.copy(daysHit = hit, lastCreditedDate = today,
                                    status = ChallengeStatus.SUCCEEDED, endedDate = today)
                                completed += done
                                done
                            } else {
                                c.copy(daysHit = hit, lastCreditedDate = today)
                            }
                        }
                        else -> c   // still within today's window, goal not met yet — no verdict yet
                    }
                }
                prefs[PrefKeys.CHALLENGES] = serializeChallenges(updated)
                // No completion bonus for a step-goal challenge (P2); a prayer challenge keeps its bonus.
                val pts = dayPts + completed.sumOf { StreakRewards.challengeCompletionBonus(it.metric, it.durationDays) }
                if (pts > 0) prefs.award(pts)
            }
            refreshStakes()
            completed.filter { StreakRewards.celebratesCompletion(it.metric) }.forEach { c ->
                celebrate(RewardEvent(
                    points = StreakRewards.challengeCompletionBonus(c.metric, c.durationDays),
                    title = "Challenge complete: ${c.metric.labelFor(_state.value.user.contentMode.isFaith)} × ${c.durationDays} days!",
                    emoji = "🏆", big = true
                ))
            }
        }
    }

    // ── Real money on a challenge ───────────────────────────────────────────

    private suspend fun updateChallenge(id: String, change: (Challenge) -> Challenge) {
        dataStore.edit { prefs ->
            val list = parseChallenges(prefs[PrefKeys.CHALLENGES] ?: "[]").map { if (it.id == id) change(it) else it }
            prefs[PrefKeys.CHALLENGES] = serializeChallenges(list)
        }
    }

    /** Backs an active challenge with [cents]: opens Stripe to save the card (charged only if the challenge is missed). */
    fun backChallengeWithMoney(id: String, cents: Long, forfeitTo: WebStakes.ForfeitTo = WebStakes.ForfeitTo.CHARITY) {
        val c = _state.value.challenges.firstOrNull { it.id == id && it.status == ChallengeStatus.ACTIVE } ?: return
        // 18+ only (self-attested birth year, asked before the first stake; the server checks it too).
        val ageYear = WebStakes.ageYear(getApplication<Application>())
        if (!WebStakes.adult(ageYear)) { celebrate(RewardEvent(points = 0, title = "Money challenges are for adults 18 and older.", emoji = "⚠️")); return }
        if (StepTrust.moneyReadiness(getApplication<Application>()) != StepTrust.MoneyReadiness.READY) {
            celebrate(RewardEvent(points = 0, title = "Money challenges need a phone HolySteps can verify.", emoji = "⚠️")); return
        }
        val faith = _state.value.user.contentMode.isFaith
        viewModelScope.launch {
            val left = (c.durationDays - c.daysHit).coerceAtLeast(WebStakes.MIN_DAYS)
            when (val r = WebStakes.start(c.id, cents, left, "${c.metric.labelFor(faith)} × ${c.durationDays} days", ageYear, forfeitTo)) {
                is WebStakes.Out.Ok -> {
                    updateChallenge(id) { it.copy(stakeId = r.stake.id, stakeStatus = r.stake.status, realStakeCents = cents) }
                    if (WebStakes.allowedCardUrl(r.stake.url)) runCatching {
                        getApplication<Application>().startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.stake.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                is WebStakes.Out.Err -> celebrate(RewardEvent(points = 0, title = r.message, emoji = "⚠️"))
            }
        }
    }

    /** Checks unsettled stakes, and reports finished challenges so the server keeps or charges the stake. */
    fun refreshStakes() {
        val list = _state.value.challenges.filter { it.stakeId.isNotBlank() && !WebStakes.settled(it.stakeStatus) }
        if (list.isEmpty()) return
        viewModelScope.launch {
            for (c in list) {
                val r = when (c.status) {
                    // The server asks for a result (ASK_USER) instead of charging when none arrived: send it now.
                    ChallengeStatus.SUCCEEDED -> if (c.stakeStatus == "ACTIVE" || c.stakeStatus == "ASK_USER") {
                        // The "met" report must be signed; renew the phone's key first if it has gone stale.
                        val app = getApplication<Application>()
                        if (StepTrust.key(app) == null) runCatching { com.holysteps.app.security.TrustReporter.report(app, force = true) }
                        WebStakes.result(c.stakeId, true, StepTrust.sign(app, WebStakes.resultPayload(c.stakeId, true)))
                    }
                        else WebStakes.status(c.stakeId)
                    ChallengeStatus.FAILED -> if (c.stakeStatus == "ACTIVE" || c.stakeStatus == "ASK_USER") WebStakes.result(c.stakeId, false, null) else WebStakes.status(c.stakeId)
                    ChallengeStatus.CANCELLED -> WebStakes.cancel(c.stakeId)
                    else -> WebStakes.status(c.stakeId)
                }
                if (r is WebStakes.Out.Ok && r.stake.status.isNotBlank()) updateChallenge(c.id) { it.copy(stakeStatus = r.stake.status) }
            }
        }
    }

    private fun serializeChallenges(list: List<Challenge>): String {
        val arr = JSONArray()
        list.takeLast(100).forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id); put("m", c.metric.name); put("d", c.durationDays)
                put("stake", c.stakeCents); put("bonus", c.bonusPercent); put("s", c.startDate)
                put("hit", c.daysHit); put("last", c.lastCreditedDate)
                put("status", c.status.name); put("end", c.endedDate)
                put("sid", c.stakeId); put("sst", c.stakeStatus); put("real", c.realStakeCents)
            })
        }
        return arr.toString()
    }

    private fun parseChallenges(json: String): List<Challenge> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val metric = try { ChallengeMetric.valueOf(o.getString("m")) } catch (_: Exception) { return@mapNotNull null }
            val status = try { ChallengeStatus.valueOf(o.optString("status", "ACTIVE")) } catch (_: Exception) { ChallengeStatus.ACTIVE }
            Challenge(
                id = o.getString("id"), metric = metric, durationDays = o.optInt("d"),
                stakeCents = o.optLong("stake"), bonusPercent = o.optInt("bonus"), startDate = o.optString("s"),
                daysHit = o.optInt("hit"), lastCreditedDate = o.optString("last"),
                status = status, endedDate = o.optString("end"),
                stakeId = o.optString("sid"), stakeStatus = o.optString("sst"), realStakeCents = o.optLong("real")
            )
        }.distinctBy { it.id } // the list screen keys rows by id; a repeat would crash it on every open
    } catch (_: Exception) { emptyList() }

    // ── Rewards ───────────────────────────────────────────────────────────────
    fun redeemReward(cost: Int): Boolean {
        val current = _state.value.user.rewardPoints
        if (current < cost) return false
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val cur = prefs[PrefKeys.REWARD_POINTS] ?: 0
                if (cur >= cost) prefs[PrefKeys.REWARD_POINTS] = cur - cost
            }
        }
        return true
    }

    /** Spend points on a real in-app reward. Returns false if not enough points. */
    fun redeemForShield(cost: Int = 250): Boolean {
        if (_state.value.user.rewardPoints < cost) return false
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val cur = prefs[PrefKeys.REWARD_POINTS] ?: 0
                if (cur >= cost) {
                    prefs[PrefKeys.REWARD_POINTS] = cur - cost
                    prefs[PrefKeys.STREAK_SHIELDS] = ((prefs[PrefKeys.STREAK_SHIELDS] ?: 0) + 1).coerceAtMost(99)
                }
            }
            celebrate(RewardEvent(points = 0, title = "Streak Shield added", emoji = "🛡️"))
        }
        return true
    }

    fun redeemForChatQuestions(cost: Int = 150, questions: Int = 3): Boolean {
        // Points are never spent on chat that can't be used (Teen Mode has no AI; smart features off sends nothing).
        if (TeenMode.isTeen || !_state.value.aiFeaturesOn) return false
        if (_state.value.user.rewardPoints < cost) return false
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val cur = prefs[PrefKeys.REWARD_POINTS] ?: 0
                if (cur >= cost) {
                    prefs[PrefKeys.REWARD_POINTS] = cur - cost
                    prefs[PrefKeys.FREE_AI_QUERIES] = (prefs[PrefKeys.FREE_AI_QUERIES] ?: 0) + questions
                }
            }
            celebrate(RewardEvent(points = 0, title = if (isFaith) "+$questions Faith Chat questions" else "+$questions Coach chat questions", emoji = if (isFaith) "✝️" else "💬"))
        }
        return true
    }

    fun addRewardPoints(pts: Int) = viewModelScope.launch {
        dataStore.edit { prefs ->
            prefs.award(pts)
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // SIGNATURE FEATURES — Bible Journeys, Prayer Walks, Prayer List, Verse Memory, Fasting
    // ══════════════════════════════════════════════════════════════════════════

    /** Start (or restart) a Bible Journey from the user's current lifetime step total. */
    fun startJourney(journeyId: String) {
        val journey = journeyById(journeyId)
        if (journey.premium && !_state.value.user.canUse(Feature.BIBLE_JOURNEYS)) {
            showPaywall(PaywallReason.PREMIUM_JOURNEY)
            return
        }
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[prefs.journeyIdKey()] = journeyId
                prefs[prefs.journeyStartKey()] = prefs[PrefKeys.TOTAL_STEPS] ?: 0L
            }
            celebrate(RewardEvent(points = 0, title = "Journey started: ${journey.title}", emoji = journey.emoji))
        }
    }

    /** A walk this long or longer counts as the coach's walk for the day and earns the walk bonus. */
    private val COACH_WALK_MIN_MINUTES = 10

    /** Guided prayer walk finished. Steps are counted by the sensor (or the manual value). */
    fun completePrayerWalk(minutes: Int, manualSteps: Int, prayer: Boolean = true) {
        viewModelScope.launch {
            if (manualSteps > 0) addTodaySteps(typedIn = true) { manualSteps }
            // Short walks still earn a point a minute, but the bonus and "today's coach walk is done" need a real walk.
            val pts = if (minutes >= COACH_WALK_MIN_MINUTES) (10 + minutes).coerceAtMost(40) else minutes.coerceAtLeast(0)
            editAndCelebrate(if (prayer) "Prayer walk · $minutes min" else "Walk · $minutes min", if (prayer) "🚶" else "🏃") { prefs ->
                if (prayer) prefs[PrefKeys.PRAYER_WALKS] = (prefs[PrefKeys.PRAYER_WALKS] ?: 0) + 1
                if (minutes >= COACH_WALK_MIN_MINUTES) {
                    val log = parseCoachLog(prefs[PrefKeys.COACH_LOG] ?: "[]")
                    prefs[PrefKeys.COACH_LOG] = serializeCoachLog(
                        log + CoachSession(todayString(), if (prayer) "brisk_prayer_walk" else "easy_walk", MoveKind.WALK, minutes, System.currentTimeMillis())
                    )
                }
                prefs.award(pts)
                pts
            }
        }
    }

    /**
     * Manually log a walk (walked without the phone, or a phone with no step sensor): about 100 steps a minute, two
     * hours at most. The steps count toward your own day, goal and streak. Nothing measured them, so they don't count
     * in leagues, group missions or church totals (GroupSteps).
     */
    fun logManualWalk(minutes: Int) {
        if (minutes <= 0) return
        viewModelScope.launch { addTodaySteps(typedIn = true, recordUndo = true) { minutes.coerceAtMost(120) * 100 } }
    }

    /**
     * Takes back the last walk added by hand today: its steps (from the day, the total, the history and the steps held
     * out of groups), its points, and the goal, streak and journey it reached, as they were before it.
     */
    fun undoManualWalk() = viewModelScope.launch {
        val today = todayString()
        dataStore.edit { prefs ->
            val (rest, entry) = UndoStack.pop(prefs[PrefKeys.MANUAL_WALK_UNDO], today)
            val u = ManualWalkUndo.parse(entry) ?: return@edit
            prefs[PrefKeys.MANUAL_WALK_UNDO] = rest
            if ((prefs[PrefKeys.LAST_STEP_DATE] ?: "") == today) {
                val left = ((prefs[PrefKeys.TODAY_STEPS] ?: 0) - u.steps).coerceAtLeast(0)
                prefs[PrefKeys.TODAY_STEPS] = left
                prefs[PrefKeys.STEP_HISTORY] = serializeStepHistory(parseStepHistory(prefs[PrefKeys.STEP_HISTORY] ?: "") + (today to left))
            }
            prefs[PrefKeys.TOTAL_STEPS] = ((prefs[PrefKeys.TOTAL_STEPS] ?: 0L) - u.steps).coerceAtLeast(0L)
            val uncounted = parseStepHistory(prefs[PrefKeys.UNCOUNTED_STEPS] ?: "")
            uncounted[today]?.let { held ->
                prefs[PrefKeys.UNCOUNTED_STEPS] = serializeStepHistory(uncounted + (today to (held - u.steps).coerceAtLeast(0)))
            }
            if (u.reachedGoal) {
                prefs[PrefKeys.WALK_STREAK] = u.prevStreak
                if (u.prevGoalDate.isBlank()) prefs.remove(PrefKeys.LAST_WALK_GOAL_DATE) else prefs[PrefKeys.LAST_WALK_GOAL_DATE] = u.prevGoalDate
                if (u.prevComeback.isBlank()) prefs.remove(comebackKey(PrefKeys.WALK_STREAK)) else prefs[comebackKey(PrefKeys.WALK_STREAK)] = u.prevComeback
                prefs[PrefKeys.STREAK_SHIELDS] = u.prevShields
            }
            if (u.finishedJourney.isNotBlank()) prefs[PrefKeys.COMPLETED_JOURNEYS] =
                (prefs[PrefKeys.COMPLETED_JOURNEYS] ?: "").split("|").filter { it.isNotBlank() && it != u.finishedJourney }.joinToString("|")
            prefs.unaward(u.points)
        }
    }

    // ── Prayer list ───────────────────────────────────────────────────────────
    fun addPrayerRequest(text: String, forWhom: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val req = PrayerRequest(
                id = UUID.randomUUID().toString(), text = text.trim(),
                forWhom = forWhom.trim(), createdMs = System.currentTimeMillis(),
                daysPrayed = 1, lastPrayedDay = todayString(), bed = _state.value.gardenBed
            )
            editAndCelebrate(if (isFaith) "Added to your prayer list" else "Added to your intentions", "📝") { prefs ->
                val list = parsePrayerRequests(prefs[prefs.requestsKey()] ?: "[]")
                prefs[prefs.requestsKey()] = serializePrayerRequests(listOf(req) + list)
                prefs.awardCapped("prayer_add", 3, 5)
            }
        }
    }

    fun prayForRequest(id: String) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val today = todayString()
                val list = parsePrayerRequests(prefs[prefs.requestsKey()] ?: "[]")
                val req = list.firstOrNull { it.id == id } ?: return@edit
                val newDay = req.lastPrayedDay != today
                prefs[prefs.requestsKey()] = serializePrayerRequests(
                    list.map {
                        if (it.id != id) it
                        else it.copy(timesPrayed = it.timesPrayed + 1,
                                daysPrayed = if (newDay) it.daysPrayed + 1 else it.daysPrayed,
                                lastPrayedDay = today)
                    })
                val pts = prefs.awardCapped("prayer_tap", 5, 2)
                // Kept for today so a mistaken tap can be taken back exactly (see undoPrayForRequest).
                prefs[PrefKeys.PRAYER_TAP_UNDO] = UndoStack.push(prefs[PrefKeys.PRAYER_TAP_UNDO], today,
                    listOf(id, if (newDay) "1" else "0", req.lastPrayedDay, pts.toString()).joinToString(","))
            }
        }
    }

    /** Takes back the last "I prayed" on a request: its count, the day it added and its points. */
    fun undoPrayForRequest(id: String) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val today = todayString()
                val list = parsePrayerRequests(prefs[prefs.requestsKey()] ?: "[]")
                val req = list.firstOrNull { it.id == id } ?: return@edit
                val (rest, entry) = UndoStack.pop(prefs[PrefKeys.PRAYER_TAP_UNDO], today) { it.substringBefore(',') == id }
                val f = entry?.split(",")
                // Without a record (tapped before this update) a tap made today still comes off; its day goes too.
                val newDay = f?.getOrNull(1)?.let { it == "1" } ?: (req.lastPrayedDay == today)
                val prevDay = f?.getOrNull(2) ?: ""
                if (entry == null && req.lastPrayedDay != today) return@edit
                prefs[PrefKeys.PRAYER_TAP_UNDO] = rest
                prefs[prefs.requestsKey()] = serializePrayerRequests(list.map {
                    if (it.id != id) it
                    else it.copy(timesPrayed = (it.timesPrayed - 1).coerceAtLeast(0),
                        daysPrayed = if (newDay) (it.daysPrayed - 1).coerceAtLeast(0) else it.daysPrayed,
                        lastPrayedDay = if (newDay) prevDay else it.lastPrayedDay)
                })
                val pts = f?.getOrNull(3)?.toIntOrNull() ?: 2
                if (pts > 0) prefs.unawardCapped("prayer_tap", pts)
            }
        }
    }

    /** [testimony] is the later life event the user records right now — "got the job",
     *  "test came back clear" — turning the answered date into a specific memory
     *  for the Prayer Answered Timeline instead of a bare checkmark. */
    fun markPrayerAnswered(id: String, testimony: String = "") {
        viewModelScope.launch {
            editAndCelebrate(if (isFaith) "Prayer answered! Praise God" else "Intention achieved! Well done", if (isFaith) "🙌" else "🏆") { prefs ->
                val list = parsePrayerRequests(prefs[prefs.requestsKey()] ?: "[]")
                // Only a request that is still open can be answered, so this can never pay out twice for one.
                if (list.none { it.id == id && !it.answered }) return@editAndCelebrate 0
                prefs[prefs.requestsKey()] = serializePrayerRequests(
                    list.map {
                        if (it.id == id && !it.answered)
                            it.copy(answeredMs = System.currentTimeMillis(), testimony = testimony.trim().take(200))
                        else it
                    })
                prefs.award(25)
                25
            }
        }
    }

    /** Takes back "Answered" tapped by mistake: the request is open again and its 25 points come off. */
    fun unmarkPrayerAnswered(id: String) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val list = parsePrayerRequests(prefs[prefs.requestsKey()] ?: "[]")
                if (list.none { it.id == id && it.answered }) return@edit
                prefs[prefs.requestsKey()] = serializePrayerRequests(list.map { if (it.id == id) it.copy(answeredMs = 0L, testimony = "") else it })
                prefs.unaward(25)
            }
        }
    }

    // ── Streak repair through service ───────────────────────────────────────────
    /**
     * The free, cross-tab alternative to spending a purchased Streak Shield:
     * logging a real act of service or generosity repairs a streak that's exactly
     * one missed day from breaking, the same grace window a Shield covers. Only
     * possible because Faith and Fitness share one data layer — a single-purpose
     * habit app has nothing to borrow the repair from.
     */
    fun repairStreakWithService(description: String) {
        val trimmed = description.trim().take(140)
        if (trimmed.isBlank()) return
        val snapshot = _state.value
        if (!snapshot.prayerStreakRepairable && !snapshot.walkStreakRepairable) return
        viewModelScope.launch {
            editAndCelebrate("Streak repaired through service", if (isFaith) "🤲" else "💛") { prefs ->
                // One repair a day, decided on the saved data, so a double-tap can't grant two shields.
                if (!prefs.takeDaily("service_repair", 1)) return@editAndCelebrate 0
                val current = parseServiceLog(prefs[PrefKeys.SERVICE_LOG] ?: "[]")
                val updated = current + ServiceAct(UUID.randomUUID().toString(), trimmed, System.currentTimeMillis())
                prefs[PrefKeys.SERVICE_LOG] = serializeServiceLog(updated)
                // Grants the same shield the paid Streak Shield store sells — earned
                // here through generosity instead of gems or a purchase.
                prefs[PrefKeys.STREAK_SHIELDS] = (prefs[PrefKeys.STREAK_SHIELDS] ?: 0) + 1
                prefs.award(10)
                10
            }
        }
    }

    // ── Camera form coach ────────────────────────────────────────────────────
    /**
     * Called when the on-device pose analyzer finishes counting one set.
     * Premium-gated per the roadmap's monetization table ("Camera form coach" —
     * Free: none, Premium: yes). Points scale with real reps and reward clean
     * form rather than raw volume, so sloppy fast reps earn less than the same
     * count done with good depth.
     */
    fun completeFormCoachSet(exercise: FormExercise, reps: Int, goodFormReps: Int) {
        if (!_state.value.user.canUse(Feature.FORM_COACH)) {
            showPaywall(PaywallReason.CAMERA_FORM_COACH)
            return
        }
        if (reps <= 0) return
        viewModelScope.launch {
            val pts = (reps + goodFormReps).coerceAtMost(40)
            editAndCelebrate("${exercise.label} set · $reps reps", exercise.emoji) { prefs ->
                prefs[PrefKeys.FORM_COACH_SETS] = (prefs[PrefKeys.FORM_COACH_SETS] ?: 0) + 1
                prefs[PrefKeys.FORM_COACH_REPS] = (prefs[PrefKeys.FORM_COACH_REPS] ?: 0) + reps
                val current = parseFormCoachLog(prefs[PrefKeys.FORM_COACH_LOG] ?: "[]")
                val updated = current + FormCoachSet(
                    id = UUID.randomUUID().toString(), exercise = exercise.name,
                    reps = reps, goodFormReps = goodFormReps, loggedMs = System.currentTimeMillis()
                )
                prefs[PrefKeys.FORM_COACH_LOG] = serializeFormCoachLog(updated)
                prefs.award(pts)
                pts
            }
        }
    }

    /** Takes back the last Form Coach set (ended by mistake), if it was today: its reps, count and points. */
    fun undoLastFormCoachSet() = viewModelScope.launch {
        dataStore.edit { prefs ->
            val log = parseFormCoachLog(prefs[PrefKeys.FORM_COACH_LOG] ?: "[]")
            val last = log.lastOrNull() ?: return@edit
            if (dayOf(last.loggedMs) != todayString()) return@edit
            prefs[PrefKeys.FORM_COACH_LOG] = serializeFormCoachLog(log.dropLast(1))
            prefs[PrefKeys.FORM_COACH_SETS] = ((prefs[PrefKeys.FORM_COACH_SETS] ?: 0) - 1).coerceAtLeast(0)
            prefs[PrefKeys.FORM_COACH_REPS] = ((prefs[PrefKeys.FORM_COACH_REPS] ?: 0) - last.reps).coerceAtLeast(0)
            prefs.unaward((last.reps + last.goodFormReps).coerceAtMost(40))
        }
    }

    private fun dayOf(ms: Long): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(ms))

    private fun serializeFormCoachLog(list: List<FormCoachSet>): String {
        val arr = JSONArray()
        list.takeLast(60).forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id); put("ex", s.exercise); put("r", s.reps)
                put("g", s.goodFormReps); put("ts", s.loggedMs)
            })
        }
        return arr.toString()
    }

    private fun parseFormCoachLog(json: String): List<FormCoachSet> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            FormCoachSet(o.getString("id"), o.optString("ex"), o.optInt("r"), o.optInt("g"), o.optLong("ts"))
        }
    } catch (_: Exception) { emptyList() }

    /** Keep this bed as a keepsake and start fresh soil. Prayers still open move to the new bed with their growth. */
    fun startNewGardenBed() {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val next = (prefs[PrefKeys.GARDEN_BED] ?: 0) + 1
                prefs[PrefKeys.GARDEN_BED] = next
                val list = parsePrayerRequests(prefs[prefs.requestsKey()] ?: "[]")
                prefs[prefs.requestsKey()] = serializePrayerRequests(list.map { if (!it.answered) it.copy(bed = next) else it })
            }
        }
    }

    fun deletePrayerRequest(id: String) {
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val list = parsePrayerRequests(prefs[prefs.requestsKey()] ?: "[]")
                prefs[prefs.requestsKey()] = serializePrayerRequests(list.filterNot { it.id == id })
            }
        }
    }

    // ── Verse memory ──────────────────────────────────────────────────────────
    fun markVerseMemorized(verseId: String) {
        val verse = MEMORY_VERSES.firstOrNull { it.id == verseId } ?: return
        if (verse.premium && !_state.value.user.canUse(Feature.VERSES_PREMIUM)) {
            showPaywall(PaywallReason.PREMIUM_VERSES)
            return
        }
        viewModelScope.launch {
            editAndCelebrate("Memorized ${verse.reference}", "🧠") { prefs ->
                val set = (prefs[PrefKeys.MEMORIZED_VERSES] ?: "").split("|").filter { it.isNotBlank() }.toSet()
                if (verseId in set) return@editAndCelebrate 0
                prefs[PrefKeys.MEMORIZED_VERSES] = (set + verseId).joinToString("|")
                prefs.award(30)
                30
            }
        }
    }

    // ── Fasting ───────────────────────────────────────────────────────────────
    fun startFast(goalHours: Int) {
        if (!WebStakes.adult(_state.value.user.birthYear)) {
            celebrate(RewardEvent(points = 0, title = "Food-fast timers are for adults 18 and older. Choose a non-food fast, or add your birth year in Profile.", emoji = "🛡️"))
            return
        }
        val start = System.currentTimeMillis()
        viewModelScope.launch {
            dataStore.edit { prefs ->
                prefs[PrefKeys.FAST_START] = start
                prefs[PrefKeys.FAST_GOAL_HOURS] = goalHours
            }
            FastAlarm.schedule(getApplication(), start, goalHours)   // "your fast is complete" at the goal
        }
    }

    /**
     * A fast left running well past its goal (the person forgot to end it) is closed as completed at the goal, the
     * way fasting apps do, instead of counting on for days. A start in the future (clock changed) is just cleared.
     */
    fun closeForgottenFast() {
        val s = _state.value
        val now = System.currentTimeMillis()
        if (s.fastStartMs == 0L) return
        if (FastLogic.invalid(s.fastStartMs, now)) {
            viewModelScope.launch { dataStore.edit { it[PrefKeys.FAST_START] = 0L }; FastAlarm.schedule(getApplication(), 0L, 0) }
            return
        }
        if (!FastLogic.expired(s.fastStartMs, s.fastGoalHours, now)) return
        val goal = s.fastGoalHours.coerceAtLeast(1)
        viewModelScope.launch {
            editAndCelebrate("Fast complete · $goal hours", "🕊️") { prefs ->
                if ((prefs[PrefKeys.FAST_START] ?: 0L) != s.fastStartMs) return@editAndCelebrate 0   // already closed
                prefs[PrefKeys.FAST_START] = 0L
                prefs[PrefKeys.FASTS_DONE] = (prefs[PrefKeys.FASTS_DONE] ?: 0) + 1
                val pts = (goal * 2).coerceIn(10, 100)
                prefs.award(pts)
                pts
            }
            FastAlarm.schedule(getApplication(), 0L, 0)
        }
    }

    fun endFast() {
        val s = _state.value
        if (s.fastStartMs == 0L) return
        val hours = ((System.currentTimeMillis() - s.fastStartMs) / 3_600_000L).toInt()
        val reachedGoal = hours >= s.fastGoalHours
        FastAlarm.schedule(getApplication(), 0L, 0)
        viewModelScope.launch {
            editAndCelebrate(
                if (reachedGoal) "Fast complete · $hours hours" else "Fast ended · $hours hours", "🕊️"
            ) { prefs ->
                prefs[PrefKeys.FAST_START] = 0L
                if (reachedGoal) {
                    prefs[PrefKeys.FASTS_DONE] = (prefs[PrefKeys.FASTS_DONE] ?: 0) + 1
                    val pts = (s.fastGoalHours * 2).coerceIn(10, 100)
                    prefs.award(pts)
                    pts
                } else 0
            }
        }
    }

    private fun serializePrayerRequests(list: List<PrayerRequest>): String {
        val arr = JSONArray()
        list.take(200).forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id); put("t", r.text); put("w", r.forWhom)
                put("c", r.createdMs); put("a", r.answeredMs); put("n", r.timesPrayed)
                put("ty", r.testimony)
                put("d", r.daysPrayed); put("ld", r.lastPrayedDay); put("b", r.bed)
            })
        }
        return arr.toString()
    }

    private fun parsePrayerRequests(json: String): List<PrayerRequest> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            PrayerRequest(o.getString("id"), o.getString("t"), o.optString("w"),
                o.optLong("c"), o.optLong("a"), o.optInt("n"), o.optString("ty"),
                // Older rows had no day count: they start the garden as seeds, like a new prayer.
                o.optInt("d", 1), o.optString("ld"), o.optInt("b"))
        }.distinctBy { it.id } // rows are keyed by id; a repeat would crash the screen
    } catch (_: Exception) { emptyList() }

    private fun serializeServiceLog(list: List<ServiceAct>): String {
        val arr = JSONArray()
        list.takeLast(30).forEach { s ->
            arr.put(JSONObject().apply { put("id", s.id); put("text", s.text); put("ts", s.loggedMs) })
        }
        return arr.toString()
    }

    private fun parseServiceLog(json: String): List<ServiceAct> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ServiceAct(o.getString("id"), o.getString("text"), o.optLong("ts"))
        }
    } catch (_: Exception) { emptyList() }

    // ══════════════════════════════════════════════════════════════════════════
    // FEATURE 1 — AI FAITH CHAT
    // ══════════════════════════════════════════════════════════════════════════

    /** Turns every AI feature on or off. Off replaces today's AI-written notes with the ones written on the phone. */
    fun setAiFeatures(on0: Boolean) = viewModelScope.launch {
        val on = on0 && !TeenMode.isTeen
        dataStore.edit { it[PrefKeys.AI_FEATURES] = on }
        _state.update { it.copy(aiFeaturesOn = on) }
        if (!on) {
            refreshLivingFaithMessage(force = true)
            refreshAdaptiveCoachNote(force = true)
        }
    }

    /** "Use my data with AI" (off by default): profile and activity context in chats, and AI-written notes (AiDataUse). */
    fun setAiUseMyData(on: Boolean) = viewModelScope.launch {
        dataStore.edit { it[PrefKeys.AI_USE_MY_DATA] = on }
        _state.update { it.copy(aiUseMyData = on) }
        refreshLivingFaithMessage(force = true)
        refreshAdaptiveCoachNote(force = true)
    }

    /** "Use my health info in coaching" (separate consent, off by default). Off rewrites today's AI notes without it. */
    fun setAiHealthContext(on: Boolean) = viewModelScope.launch {
        dataStore.edit { it[PrefKeys.AI_HEALTH_CONTEXT] = on }
        _state.update { it.copy(aiHealthContext = on) }
        refreshLivingFaithMessage(force = true)
        refreshAdaptiveCoachNote(force = true)
    }

    fun sendChatMessage(userText: String) {
        val current = _state.value
        if (!current.aiFeaturesOn) return
        // Someone writing about suicide or self-harm is never stopped by the chat limit, never charged a question,
        // and always sees the crisis line, even offline.
        val crisis = looksLikeCrisis(userText)
        if (!crisis && !current.user.canUse(Feature.AI_UNLIMITED) && current.freeAiQueriesLeft <= 0) {
            _state.update { it.copy(showPaywall = true, paywallReason = PaywallReason.AI_CHAT_LIMIT) }
            return
        }

        val userMsg = ChatMessage(id = UUID.randomUUID().toString(), role = "user", content = userText)
        // Crisis words: the local crisis card shows right away, before (and whatever) the AI answers.
        val updatedHistory = current.chatHistory + userMsg + (if (crisis) listOf(crisisNote()) else emptyList())

        // In a crisis with no way to reach the AI (offline, or out of free questions), answer with the crisis line now.
        if (crisis && (current.isOffline || (!current.user.canUse(Feature.AI_UNLIMITED) && current.freeAiQueriesLeft <= 0))) {
            _state.update { it.copy(chatHistory = updatedHistory) }
            return
        }

        // Fail fast and honestly instead of spinning until an HTTP timeout: we
        // already know there's no usable network (see ConnectivityObserver).
        if (current.isOffline) {
            val offlineMsg = ChatMessage(
                id = LOCAL_NOTE_PREFIX + UUID.randomUUID().toString(), role = "assistant",
                content = if (current.user.contentMode.isFaith) "You're offline right now, so I can't reach the AI. Send this again once you're back online — your message isn't lost. 🙏" else WELLNESS_OFFLINE_REPLY
            )
            _state.update { it.copy(chatHistory = updatedHistory + offlineMsg) }
            return
        }

        _state.update { it.copy(chatHistory = updatedHistory, chatLoading = true) }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val lastQuestion = updatedHistory.lastOrNull { it.role == "user" }?.content.orEmpty()
                // Typed chat only, unless the person turned on "Use my data with AI": then their profile and this week's
                // activity go with it too (and health details only with their own consent as well). See AiDataUse.
                val useMyData = AiDataUse.mayUseActivity(current.aiFeaturesOn, current.aiUseMyData)
                val systemPrompt = buildAiSystemPrompt(AiDataUse.chatProfile(current.user, useMyData), false) + "\n\n" + Experts.forQuestion(lastQuestion, current.user.contentMode.isFaith) +
                    (if (useMyData) "\n" + coachContext(current) else "")
                // The app's own notes ("you're offline", "couldn't connect") are for the person, not part of the conversation.
                val reply = callAI(systemPrompt, updatedHistory.filterNot { it.id.startsWith(LOCAL_NOTE_PREFIX) }, if (useMyData) lastChatHealth else null)
                val assistantMsg = ChatMessage(id = UUID.randomUUID().toString(), role = "assistant", content = reply)
                val finalHistory = updatedHistory + assistantMsg
                // No memory between chats: the conversation is never written to the phone (ChatMemory).
                dataStore.edit { prefs ->
                    if (!crisis && !current.user.canUse(Feature.AI_UNLIMITED)) {
                        val remaining = (prefs[PrefKeys.FREE_AI_QUERIES] ?: 3) - 1
                        prefs[PrefKeys.FREE_AI_QUERIES] = remaining.coerceAtLeast(0)
                    }
                    prefs.awardCapped("chat", 5, 2)
                }
                _state.update { it.copy(chatHistory = finalHistory, chatLoading = false) }
            } catch (e: Exception) {
                val why = (e as? AiProxy.RateLimited)?.message ?: (e as? AiProxy.Unavailable)?.message
                val errorMsg = ChatMessage(
                    id = LOCAL_NOTE_PREFIX + UUID.randomUUID().toString(), role = "assistant",
                    content = why?.let { "$it Your message is saved, so just send it again." }
                        ?: if (current.user.contentMode.isFaith) "I'm having trouble connecting right now. Please try again in a moment. 🙏" else WELLNESS_ERROR_REPLY
                )
                // A crisis message that couldn't reach the AI still gets the crisis line, never just "try again".
                _state.update { it.copy(chatHistory = updatedHistory + (if (crisis) emptyList() else listOf(errorMsg)), chatLoading = false) }
            }
        }
    }

    private fun looksLikeCrisis(text: String): Boolean = CrisisWords.matches(text)

    /** Crisis help, the same in every country: the local emergency number or a crisis line where they live, no hotline numbers. */
    private fun crisisNote(): ChatMessage {
        val text = "${CrisisWords.TITLE}. ${CrisisWords.ACT_NOW} ${CrisisWords.TRUSTED}"
        return ChatMessage(id = CrisisWords.CHAT_NOTE_ID_PREFIX + UUID.randomUUID().toString(), role = "assistant", content = text)
    }

    fun clearChatHistory() = viewModelScope.launch {
        _state.update { it.copy(chatHistory = emptyList(), chatLoading = false) }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // FEATURE 2 — DEVOTIONAL READING PLANS
    // ══════════════════════════════════════════════════════════════════════════

    /** Today's devotional day is read. [planDays]: the plan's length; once its last day is done, nothing advances and no
     *  points are given again (the screen shows the plan as complete). */
    fun completeDevotionalDay(planDays: Int = Int.MAX_VALUE) {
        viewModelScope.launch {
            val today = todayString()
            dataStore.edit { prefs ->
                if (com.holysteps.app.ui.screens.devotionalPlanFinished(prefs[PrefKeys.DEVOTIONAL_DAY] ?: 1, planDays)) return@edit
                if ((prefs[PrefKeys.DEVOTIONAL_DATE] ?: "") != today) {
                    prefs[PrefKeys.DEVOTIONAL_DATE] = today
                    val nextDay = (prefs[PrefKeys.DEVOTIONAL_DAY] ?: 1) + 1
                    prefs[PrefKeys.DEVOTIONAL_DAY] = nextDay
                    prefs.award(20)
                }
            }
        }
    }

    /** Takes back today's devotional day (completed by mistake): the plan goes back a day and its 20 points come off. */
    fun undoDevotionalDay() {
        viewModelScope.launch {
            val today = todayString()
            dataStore.edit { prefs ->
                if ((prefs[PrefKeys.DEVOTIONAL_DATE] ?: "") != today) return@edit
                prefs.remove(PrefKeys.DEVOTIONAL_DATE)
                prefs[PrefKeys.DEVOTIONAL_DAY] = ((prefs[PrefKeys.DEVOTIONAL_DAY] ?: 1) - 1).coerceAtLeast(1)
                prefs.unaward(20)
            }
        }
    }

    // ── Sleep ────────────────────────────────────────────────────────────────

    fun setSleepTimerMinutes(minutes: Int) = viewModelScope.launch {
        dataStore.edit { it[PrefKeys.SLEEP_TIMER] = minutes.coerceIn(0, 120) }
    }

    /** A sleep story or night prayer started: remembers the night (as the morning after) for the ring or watch comparison. */
    fun noteSleepListen(journeyId: String) {
        if (!SleepLibrary.isSleep(journeyId) && sanctuaryJourneyById(journeyId)?.moment != SanctuaryMoment.SLEEP) return
        val cal = java.util.Calendar.getInstance()
        val wake = SleepLibrary.wakeDayFor(todayString(), cal.get(java.util.Calendar.HOUR_OF_DAY))
        viewModelScope.launch {
            dataStore.edit { p ->
                val days = (p[PrefKeys.SLEEP_LISTEN_DAYS] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
                if (days.add(wake)) p[PrefKeys.SLEEP_LISTEN_DAYS] = days.sorted().takeLast(120).joinToString("|")
            }
        }
    }

    // ── Stillness check ──────────────────────────────────────────────────────────

    /** Saves a camera calm check (kept on this phone only, the last [CalmLog.MAX]). */
    fun addCalmReading(r: CalmReading) = viewModelScope.launch {
        dataStore.edit { p ->
            val list = CalmLog.parse(p[PrefKeys.CALM_CHECKS]) + r
            p[PrefKeys.CALM_CHECKS] = CalmLog.serialize(list.takeLast(CalmLog.MAX))
        }
    }

    fun addBreathReading(r: BreathPace.Reading) = viewModelScope.launch {
        dataStore.edit { p -> p[PrefKeys.BREATH_PACE] = BreathPace.serialize(BreathPace.parse(p[PrefKeys.BREATH_PACE]) + r) }
    }

    /** Today's morning light is done. */
    fun noteMorningLight() = viewModelScope.launch {
        val today = todayString()
        dataStore.edit { p ->
            val days = (p[PrefKeys.MORNING_LIGHT_DAYS] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
            if (days.add(today)) p[PrefKeys.MORNING_LIGHT_DAYS] = days.sorted().takeLast(120).joinToString("|")
        }
    }

    /** Takes back today's morning light (marked by mistake). */
    fun unnoteMorningLight() = viewModelScope.launch {
        val today = todayString()
        dataStore.edit { p ->
            val days = (p[PrefKeys.MORNING_LIGHT_DAYS] ?: "").split("|").filter { it.isNotBlank() && it != today }
            p[PrefKeys.MORNING_LIGHT_DAYS] = days.joinToString("|")
        }
    }

    /** A positive ovulation test today (or undoing it). */
    fun toggleLhPositive(date: String = todayString()) = viewModelScope.launch {
        dataStore.edit { p ->
            val days = (p[PrefKeys.LH_POSITIVE_DAYS] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
            if (!days.remove(date)) days.add(date)
            p[PrefKeys.LH_POSITIVE_DAYS] = days.sorted().takeLast(60).joinToString("|")
        }
    }

    // ── Cycle modes and fertility signs ────────────────────────────────────

    fun setCycleGoal(goal: CycleGoal) = viewModelScope.launch {
        dataStore.edit { p ->
            p[PrefKeys.CYCLE_GOAL] = goal.name
            if (goal == CycleGoal.PREGNANT && p[PrefKeys.PREGNANCY_DUE].isNullOrBlank()) {
                p[PrefKeys.LAST_PERIOD]?.takeIf { it.length == 10 }?.let { p[PrefKeys.PREGNANCY_DUE] = CycleSigns.dueFromLastPeriod(it) }
            }
        }
    }

    /** After a pregnancy loss: leaves pregnancy mode and removes the due date, so no week-by-week content shows again. */
    fun endPregnancyAfterLoss() = viewModelScope.launch {
        dataStore.edit { p ->
            p[PrefKeys.CYCLE_GOAL] = CycleGoal.TRACK.name
            p.remove(PrefKeys.PREGNANCY_DUE)
        }
    }

    fun setPregnancyDue(date: String) = viewModelScope.launch {
        if (date.length == 10) dataStore.edit { it[PrefKeys.PREGNANCY_DUE] = date }
    }

    fun logCycleSign(day: CycleSigns.Day) = viewModelScope.launch {
        dataStore.edit { p ->
            val m = CycleSigns.parse(p[PrefKeys.CYCLE_SIGNS]).toMutableMap()
            if (day.isEmpty) m.remove(day.date) else m[day.date] = day
            p[PrefKeys.CYCLE_SIGNS] = CycleSigns.serialize(m.values)
        }
    }

    fun setPartnerSharePredictions(on: Boolean) = viewModelScope.launch {
        dataStore.edit { it[PrefKeys.PARTNER_SHARE_PRED] = on }
        _state.update { it.copy(partnerSharePredictions = on) }
        generateAndShareTodayTip()
    }

    // ── Kids profiles ───────────────────────────────────────────────────────

    fun addKid(name: String, age: Int, emoji: String) = viewModelScope.launch {
        dataStore.edit { p ->
            val list = Kids.parse(p[PrefKeys.KIDS_PROFILES])
            if (list.size >= 8 || name.isBlank()) return@edit
            p[PrefKeys.KIDS_PROFILES] = Kids.serialize(list + Kids.Profile(UUID.randomUUID().toString(), name.trim().take(24), age.coerceIn(2, 12), emoji))
        }
    }

    fun removeKid(id: String) = viewModelScope.launch {
        dataStore.edit { p -> p[PrefKeys.KIDS_PROFILES] = Kids.serialize(Kids.parse(p[PrefKeys.KIDS_PROFILES]).filter { it.id != id }) }
    }

    /**
     * Sets or changes the parent PIN. Once one is set, the current PIN ([current]) must be typed and match first, so a
     * child (or anyone holding the phone) can't change it and leave kids mode. Returns what the dialog should say.
     */
    suspend fun changeKidsPin(current: String, newPin: String): Kids.PinChange {
        val p = dataStore.data.first()
        val pinSet = !p[PrefKeys.KIDS_PIN_HASH].isNullOrBlank()
        val r = Kids.pinChange(pinSet, current, pinSet && checkKidsPin(current), newPin)
        if (r != Kids.PinChange.OK) return r
        val salt = UUID.randomUUID().toString()
        dataStore.edit { e -> e[PrefKeys.KIDS_PIN_SALT] = salt; e[PrefKeys.KIDS_PIN_HASH] = Kids.hashPin(newPin, salt) }
        return r
    }

    /** When the phone's screen lock was last confirmed for "Forgot the PIN?" (elapsedRealtime), 0 = not. Memory only. */
    @Volatile private var kidsScreenLockAt = 0L

    /** "Forgot the PIN?": the phone's own screen lock was just confirmed (BiometricPrompt succeeded). */
    fun kidsScreenLockConfirmed() { kidsScreenLockAt = android.os.SystemClock.elapsedRealtime() }

    /**
     * Sets a new parent PIN without the old one, only within a couple of minutes of the phone's screen lock being
     * confirmed ([kidsScreenLockConfirmed]); otherwise the old PIN is needed ([changeKidsPin]).
     */
    suspend fun resetKidsPinAfterScreenLock(newPin: String): Kids.PinChange {
        val r = Kids.pinReset(kidsScreenLockAt, android.os.SystemClock.elapsedRealtime(), newPin)
        if (r != Kids.PinChange.OK) return r
        kidsScreenLockAt = 0L
        val salt = UUID.randomUUID().toString()
        dataStore.edit { e -> e[PrefKeys.KIDS_PIN_SALT] = salt; e[PrefKeys.KIDS_PIN_HASH] = Kids.hashPin(newPin, salt) }
        return r
    }

    /** True when [pin] is the parent's PIN. */
    suspend fun checkKidsPin(pin: String): Boolean {
        val p = dataStore.data.first()
        // Fail closed. With no PIN set there is nothing to check against, so leaving kids mode must be refused rather
        // than allowed: the UI already hides the entry point (KidsScreens enables it only when kidsPinSet), and a
        // check that returns true on a missing secret would let any input through if that guard ever moved.
        val h = p[PrefKeys.KIDS_PIN_HASH] ?: return false
        return Kids.hashPin(pin, p[PrefKeys.KIDS_PIN_SALT] ?: "") == h
    }

    // ── Bible reader ────────────────────────────────────────────────────────

    fun setBibleTranslation(id: String) = viewModelScope.launch { dataStore.edit { it[PrefKeys.BIBLE_TRANSLATION] = id.take(8) } }

    fun setBibleLast(book: String, ch: Int) = viewModelScope.launch { dataStore.edit { it[PrefKeys.BIBLE_LAST] = "${book.take(40)}|$ch" } }

    fun toggleHighlight(h: Bible.Highlight) = viewModelScope.launch {
        dataStore.edit { p -> p[PrefKeys.BIBLE_HIGHLIGHTS] = Bible.serialize(Bible.toggle(Bible.parseHighlights(p[PrefKeys.BIBLE_HIGHLIGHTS]), h)) }
    }

    fun setHighlightNote(key: String, note: String) = viewModelScope.launch {
        dataStore.edit { p ->
            val list = Bible.parseHighlights(p[PrefKeys.BIBLE_HIGHLIGHTS])
            val h = list.firstOrNull { it.key == key } ?: return@edit
            p[PrefKeys.BIBLE_HIGHLIGHTS] = Bible.serialize(Bible.withNote(list, h.book, h.ch, h.v, h.text, h.translation, note, System.currentTimeMillis()))
        }
    }

    /** A note on any verse, highlighted or not (see Bible.withNote). */
    fun saveVerseNote(book: String, ch: Int, v: Int, verseText: String, translation: String, note: String) = viewModelScope.launch {
        dataStore.edit { p ->
            p[PrefKeys.BIBLE_HIGHLIGHTS] = Bible.serialize(
                Bible.withNote(Bible.parseHighlights(p[PrefKeys.BIBLE_HIGHLIGHTS]), book, ch, v, verseText, translation, note, System.currentTimeMillis()))
        }
    }

    fun clearCalmReadings() = viewModelScope.launch { dataStore.edit { it.remove(PrefKeys.CALM_CHECKS) } }

    // ── Walk through the Bible ──────────────────────────────────────────────

    fun bibleWalkProgress(s: AppState = _state.value): BibleWalkProgress =
        BibleWalk.progress(s.bibleWalkStart, s.bibleWalkBankedTo, s.bibleWalkBank, s.bibleWalkRead, s.stepHistory, s.todaySteps, todayString())

    /** Starts (or, after the whole Bible, starts again) from Genesis 1 today. */
    fun startBibleWalk() = viewModelScope.launch {
        dataStore.edit { p ->
            p[PrefKeys.BIBLE_WALK_START] = todayString()
            p.remove(PrefKeys.BIBLE_WALK_BANKED_TO); p[PrefKeys.BIBLE_WALK_BANK] = 0L
            p[PrefKeys.BIBLE_WALK_READ] = 0; p[PrefKeys.BIBLE_WALK_SEEN] = 0; p[PrefKeys.BIBLE_WALK_NOTIFIED] = 0
        }
    }

    /** Marks the next opened chapter as read (or takes the last one back). */
    fun markBibleChapterRead(read: Boolean = true) = viewModelScope.launch {
        val unlocked = bibleWalkProgress().unlocked
        dataStore.edit { p ->
            val now = p[PrefKeys.BIBLE_WALK_READ] ?: 0
            p[PrefKeys.BIBLE_WALK_READ] = (if (read) now + 1 else now - 1).coerceIn(0, unlocked)
        }
    }

    /** Called when the walk is on screen: celebrates a book finished since last time, and banks old days. */
    fun noteBibleWalk() = viewModelScope.launch {
        val s = _state.value
        if (s.bibleWalkStart.isBlank()) return@launch
        val p = bibleWalkProgress(s)
        val today = todayString()
        var celebrateText: String? = null
        dataStore.edit { prefs ->
            BibleWalk.rebank(s.bibleWalkStart, prefs[PrefKeys.BIBLE_WALK_BANKED_TO] ?: "", prefs[PrefKeys.BIBLE_WALK_BANK] ?: 0L, s.stepHistory, today)?.let { (to, bank) ->
                prefs[PrefKeys.BIBLE_WALK_BANKED_TO] = to; prefs[PrefKeys.BIBLE_WALK_BANK] = bank
            }
            val seen = prefs[PrefKeys.BIBLE_WALK_SEEN] ?: 0
            if (p.unlocked > seen) {
                celebrateText = (p.unlocked downTo seen + 1).firstNotNullOfOrNull { BibleWalk.milestone(it) }
                prefs[PrefKeys.BIBLE_WALK_SEEN] = p.unlocked
            }
        }
        celebrateText?.let { celebrate(RewardEvent(points = 0, title = it, emoji = "📖", big = true)) }
    }

    /** Marks journey stops as shown, so each story card pops up once. */
    fun markJourneyStopsSeen(keys: Collection<String>) {
        if (keys.isEmpty()) return
        viewModelScope.launch {
            dataStore.edit { prefs ->
                val seen = (prefs[PrefKeys.JOURNEY_STOPS_SEEN] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
                if (seen.addAll(keys)) prefs[PrefKeys.JOURNEY_STOPS_SEEN] = seen.sorted().takeLast(300).joinToString("|")
            }
        }
    }

    /** Saves today's quiz (once a day) and awards its points. Correct answers also count toward Faith Leagues. */
    fun finishDailyQuiz(score: Int) {
        val today = todayString()
        if (today in _state.value.quizLog) return
        val sc = score.coerceIn(0, BibleQuiz.PER_DAY)
        viewModelScope.launch {
            editAndCelebrate(
                if (sc == BibleQuiz.PER_DAY) "Perfect quiz! $sc of ${BibleQuiz.PER_DAY}" else "Quiz done · $sc of ${BibleQuiz.PER_DAY}",
                if (sc == BibleQuiz.PER_DAY) "🏆" else "📖"
            ) { prefs ->
                val log = BibleQuiz.parseLog(prefs[PrefKeys.QUIZ_LOG] ?: "").toMutableMap()
                if (today in log) return@editAndCelebrate 0
                log[today] = sc
                prefs[PrefKeys.QUIZ_LOG] = BibleQuiz.encodeLog(log)
                val pts = BibleQuiz.points(sc)
                if (pts > 0) prefs.award(pts)
                pts
            }
            kotlinx.coroutines.delay(800)   // let the saved result reach the state before it's sent
            _faithLeagues.value.myGroups.forEach { syncFaithLeagueProgress(it.id) }
        }
    }

    /** Opens today's surprise once the day's three habits are done. The gift is fixed for the day (see DailySurprise). */
    fun openDailySurprise() {
        val s = _state.value
        val today = todayString()
        if (s.surpriseDate == today || !DailySurprise.progress(s).ready) return
        val faith = s.user.contentMode.isFaith
        val gift = DailySurprise.pick(
            seed = (s.firebaseUid.ifBlank { s.user.name }) + today, faith = faith,
            verseIds = MEMORY_VERSES.filter { !it.premium }.map { it.id },
            sermonIds = listOf(SermonWeek.current(getApplication<android.app.Application>()).id)   // sermons are weekly only
        )
        viewModelScope.launch {
            val (title, emoji) = when (gift.kind) {
                DailySurprise.Kind.POINTS -> "Surprise! +${gift.points} points" to "🎁"
                DailySurprise.Kind.VERSE -> "Surprise! A verse to keep" to "📜"
                DailySurprise.Kind.SERMON -> "Surprise! This week's sermon" to "🎧"
                DailySurprise.Kind.SHIELD -> "Surprise! A free Streak Shield" to "🛡️"
            }
            editAndCelebrate(title, emoji) { prefs ->
                if (prefs[PrefKeys.SURPRISE_DATE] == today) return@editAndCelebrate 0
                prefs[PrefKeys.SURPRISE_DATE] = today
                prefs[PrefKeys.SURPRISE_GIFT] = gift.encode()
                when (gift.kind) {
                    DailySurprise.Kind.POINTS -> { prefs.award(gift.points); gift.points }
                    DailySurprise.Kind.SHIELD -> {
                        prefs[PrefKeys.STREAK_SHIELDS] = ((prefs[PrefKeys.STREAK_SHIELDS] ?: 0) + 1).coerceAtMost(WebPayments.SHIELD_CAP)
                        prefs.award(5); 5
                    }
                    else -> { prefs.award(5); 5 }
                }
            }
        }
    }

    /** Opens a door on the season calendar (today's or an earlier one). Each door gives its keepsake once; all of them earns a bonus. */
    fun openSeasonDoor(walkId: String, day: Int) {
        val walk = SeasonWalks.byId(walkId) ?: return
        val today = todayString()
        if (day < 1 || day > walk.dayCount || day > walk.dayNumber(today)) return
        val key = "$walkId:$day"
        viewModelScope.launch {
            var all = false
            editAndCelebrate("${SeasonWalks.doorGift(walk, day)} Door $day opened", SeasonWalks.doorGift(walk, day)) { prefs ->
                val doors = (prefs[PrefKeys.SEASON_DOORS] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
                if (!doors.add(key)) return@editAndCelebrate 0
                prefs[PrefKeys.SEASON_DOORS] = doors.sorted().takeLast(400).joinToString("|")
                // On its own day a door is worth more than catching up on an earlier one.
                var pts = if (day == walk.dayNumber(today)) 10 else 5
                if ((1..walk.dayCount).all { "$walkId:$it" in doors }) { pts += 100; all = true }
                prefs.award(pts)
                pts
            }
            if (all) celebrate(RewardEvent(points = 0, title = "Every door opened! All ${walk.dayCount} keepsakes are yours", emoji = "🌟", big = true))
        }
    }

    /** "I prayed this" on a season walk day. Praying today's day counts as today's prayer for the streak. */
    fun completeSeasonDay(walkId: String, day: Int) {
        val walk = SeasonWalks.byId(walkId) ?: return
        val today = todayString()
        if (day < 1 || day > walk.dayCount || day > walk.dayNumber(today)) return
        val key = "$walkId:$day"
        val faith = _state.value.user.contentMode.isFaith
        viewModelScope.launch {
            var streakEvent: RewardEvent? = null
            editAndCelebrate("Day $day prayed", walk.emoji) { prefs ->
                val read = (prefs[PrefKeys.SEASON_READ] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
                if (!read.add(key)) return@editAndCelebrate 0
                prefs[PrefKeys.SEASON_READ] = read.sorted().takeLast(400).joinToString("|")
                var pts = 15
                if (day == walk.dayNumber(today)) {
                    val snapshot = listOf(today, key, (prefs[PrefKeys.PRAYER_STREAK] ?: 0).toString(), prefs[PrefKeys.LAST_PRAYER_DATE] ?: "",
                        prefs[comebackKey(PrefKeys.PRAYER_STREAK)] ?: "", (prefs[PrefKeys.STREAK_SHIELDS] ?: 0).toString(),
                        if (today in (prefs[PrefKeys.ACTIVE_DAYS] ?: "").split("|")) "1" else "0")
                    val bump = prefs.bumpStreak(PrefKeys.PRAYER_STREAK, PrefKeys.LAST_PRAYER_DATE, today)
                    // So "Undo" can put the streak back exactly (see uncompleteSeasonDay).
                    if (bump.changed) prefs[PrefKeys.SEASON_UNDO] = snapshot.joinToString(";")
                    if (bump.changed) {
                        val days = (prefs[PrefKeys.ACTIVE_DAYS] ?: "").split("|").filter { it.isNotBlank() }
                        prefs[PrefKeys.ACTIVE_DAYS] = (days + today).distinct().takeLast(400).joinToString("|")
                        streakEvent = when {
                            bump.restoredFrom > 0 -> RewardEvent(points = 0, title = if (faith) "Comeback! Your ${bump.newStreak}-day prayer streak is back" else "Comeback! Your ${bump.newStreak}-day practice streak is back", emoji = "💪", big = true)
                            bump.comebackStarted > 0 -> RewardEvent(points = 0, title = if (faith) "Pray ${StreakComeback.DAYS_TO_RETURN - 1} more days in a row to win back your ${bump.comebackStarted}-day streak" else "Show up ${StreakComeback.DAYS_TO_RETURN - 1} more days in a row to win back your ${bump.comebackStarted}-day streak", emoji = "💪")
                            else -> null
                        }
                    }
                }
                // Every day of the season prayed: a bonus.
                if ((1..walk.dayCount).all { "$walkId:$it" in read }) pts += 100
                prefs.award(pts)
                pts
            }
            streakEvent?.let { celebrate(it) }
        }
    }

    /**
     * Takes back "I prayed this" on a season-walk day: the day, its 15 points (and the all-days bonus it completed), and,
     * when it was today's only prayer and moved the streak, the streak as it was.
     */
    fun uncompleteSeasonDay(walkId: String, day: Int) {
        val walk = SeasonWalks.byId(walkId) ?: return
        val key = "$walkId:$day"
        viewModelScope.launch {
            val today = todayString()
            dataStore.edit { prefs ->
                val read = (prefs[PrefKeys.SEASON_READ] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
                val wasAll = (1..walk.dayCount).all { "$walkId:$it" in read }
                if (!read.remove(key)) return@edit
                prefs[PrefKeys.SEASON_READ] = read.sorted().joinToString("|")
                prefs.unaward(15 + if (wasAll) 100 else 0)
                val f = (prefs[PrefKeys.SEASON_UNDO] ?: "").split(";")
                val tileToday = prayerKeys.any { (prefs[it] ?: "") == today }
                if (f.size == 7 && f[0] == today && f[1] == key && !tileToday) {
                    prefs[PrefKeys.PRAYER_STREAK] = f[2].toIntOrNull() ?: 0
                    if (f[3].isBlank()) prefs.remove(PrefKeys.LAST_PRAYER_DATE) else prefs[PrefKeys.LAST_PRAYER_DATE] = f[3]
                    if (f[4].isBlank()) prefs.remove(comebackKey(PrefKeys.PRAYER_STREAK)) else prefs[comebackKey(PrefKeys.PRAYER_STREAK)] = f[4]
                    prefs[PrefKeys.STREAK_SHIELDS] = f[5].toIntOrNull() ?: 0
                    if (f[6] != "1") prefs[PrefKeys.ACTIVE_DAYS] = (prefs[PrefKeys.ACTIVE_DAYS] ?: "").split("|").filter { it.isNotBlank() && it != today }.joinToString("|")
                    prefs.remove(PrefKeys.SEASON_UNDO)
                }
            }
        }
    }

    /** Opens a program day, or the paywall when the day is past the free days and there's no plan. */
    fun canOpenProgramDay(day: Int): Boolean {
        if (day <= Programs.FREE_DAYS) return true
        val u = _state.value.user
        if (u.hasPaid(Feature.DEVOTIONAL_PLANS) || u.canUse(Feature.WALK_PLUS)) return true
        showPaywall(if (u.contentMode.isFaith) PaywallReason.PREMIUM_DEVOTIONAL else PaywallReason.WALK_PLUS)
        return false
    }

    /** Marks a program day done. Days go in order; a finished program gives a bonus. */
    fun completeProgramDay(programId: String, day: Int) {
        val p = Programs.byId(programId) ?: return
        if (day < 1 || day > p.dayCount) return
        if (day > Programs.FREE_DAYS && !(_state.value.user.hasPaid(Feature.DEVOTIONAL_PLANS) || _state.value.user.canUse(Feature.WALK_PLUS))) return
        viewModelScope.launch {
            editAndCelebrate("Day $day done", p.emoji) { prefs ->
                val done = (prefs[PrefKeys.PROGRAM_DONE] ?: "").split("|").filter { it.isNotBlank() }.toMutableSet()
                if (Programs.nextDay(p, done) != day) return@editAndCelebrate 0
                done.add("$programId:$day")
                prefs[PrefKeys.PROGRAM_DONE] = done.sorted().takeLast(600).joinToString("|")
                val today = todayString()
                if (!p.isRest(day)) prefs[PrefKeys.PROGRAM_DATES] = ((prefs[PrefKeys.PROGRAM_DATES] ?: "").split("|").filter { it.isNotBlank() } + today).distinct().takeLast(120).joinToString("|")
                var pts = if (p.isRest(day)) 10 else 20
                if (Programs.finished(p, done)) pts += 150
                prefs.award(pts)
                pts
            }
        }
    }

    /** Starts a program over from day 1. */
    fun restartProgram(programId: String) = viewModelScope.launch {
        dataStore.edit { prefs ->
            val done = (prefs[PrefKeys.PROGRAM_DONE] ?: "").split("|").filter { it.isNotBlank() && !it.startsWith("$programId:") }
            prefs[PrefKeys.PROGRAM_DONE] = done.joinToString("|")
        }
    }

    fun selectDevotionalPlan(planId: String) = viewModelScope.launch {
        // Tapping the devotional you're already reading keeps your place instead of starting it over.
        if (planId == _state.value.activeDevotionalPlanId) return@launch
        // Starting a plan comes with the Faith plan; one already started can always be finished.
        if (!_state.value.user.canUse(Feature.DEVOTIONAL_PLANS) && planId != _state.value.activeDevotionalPlanId) {
            showPaywall(PaywallReason.PREMIUM_DEVOTIONAL)
            return@launch
        }
        dataStore.edit { prefs ->
            prefs[PrefKeys.DEVOTIONAL_PLAN_ID] = planId
            prefs[PrefKeys.DEVOTIONAL_DAY]     = 1
            prefs[PrefKeys.DEVOTIONAL_DATE]    = ""
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // FEATURE 3 — AI CYCLE / WELLNESS PREDICTIONS
    // ══════════════════════════════════════════════════════════════════════════

    fun recomputeCyclePrediction(cycleLen: Int = -1, periodLen: Int = -1, lastPeriod: String = "") {
        viewModelScope.launch(Dispatchers.Default) {
            val s = _state.value.user
            val cLen  = if (cycleLen > 0) cycleLen else s.cycleLength
            val pLen  = if (periodLen > 0) periodLen else s.periodLength
            val lp    = if (lastPeriod.isNotBlank()) lastPeriod else s.lastPeriodStart
            if (lp.isBlank()) return@launch
            dataStore.edit { prefs ->
                prefs[PrefKeys.CYCLE_PREDICTION] = serializePrediction(computeCyclePrediction(lp, cLen, pLen, prefs))
            }
        }
    }

    // ── Pacing mode ────────────────────────────────────────────────────────

    fun setPacingMode(on: Boolean) = viewModelScope.launch {
        dataStore.edit { it[PrefKeys.PACING_MODE] = on }
    }

    /** This morning's pain and fatigue (1 none … 5 severe). Keeps a planned rest day if one was set. */
    fun logPacingDay(pain: Int, fatigue: Int, date: String = todayString()) = viewModelScope.launch {
        dataStore.edit { p ->
            val days = Pacing.parse(p[PrefKeys.PACING_DAYS])
            val rest = days.lastOrNull { it.date == date }?.rest ?: false
            p[PrefKeys.PACING_DAYS] = Pacing.serialize(days.filter { it.date != date } + Pacing.Day(date, pain.coerceIn(1, 5), fatigue.coerceIn(1, 5), rest))
        }
    }

    /** Saves a new-parents mood check-in (one per person per day; a second one the same day replaces it). */
    fun savePostpartumCheck(c: Postpartum.Check) = viewModelScope.launch {
        if (!Postpartum.valid(c.phq, c.gad)) return@launch
        dataStore.edit { p ->
            val list = Postpartum.parse(p[PrefKeys.POSTPARTUM_CHECKS]).filterNot { it.date == c.date && it.role == c.role }
            p[PrefKeys.POSTPARTUM_CHECKS] = Postpartum.serialize(list + c)
        }
    }

    fun deletePostpartumChecks() = viewModelScope.launch { dataStore.edit { it.remove(PrefKeys.POSTPARTUM_CHECKS) } }

    /** Plans (or cancels) a rest day: no step goal, and the walking streak rests too. */
    fun setPacingRest(rest: Boolean, date: String = todayString()) = viewModelScope.launch {
        dataStore.edit { p ->
            val days = Pacing.parse(p[PrefKeys.PACING_DAYS])
            val old = days.lastOrNull { it.date == date }
            p[PrefKeys.PACING_DAYS] = Pacing.serialize(days.filter { it.date != date } + Pacing.Day(date, old?.pain ?: 0, old?.fatigue ?: 0, rest))
        }
    }

    // ── Body & energy ──────────────────────────────────────────────────────

    fun setBodyConditions(c: Set<BodyEnergy.Condition>) = viewModelScope.launch {
        dataStore.edit { it[PrefKeys.BODY_CONDITIONS] = BodyEnergy.serializeConditions(c) }
        // No thyroid tracking, no dose reminder.
        if (BodyEnergy.Condition.THYROID !in c) setBodyDoseTime(null)
    }

    /** Saves a day's Body & energy log (one per day; saving again replaces it). Keeps pacing mode in step. */
    fun logBodyDay(day: BodyEnergy.Day) = viewModelScope.launch {
        if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(day.date) || day.date > todayString()) return@launch
        dataStore.edit { p ->
            val days = BodyEnergy.parse(p[PrefKeys.BODY_DAYS]).filter { it.date != day.date }
            p[PrefKeys.BODY_DAYS] = BodyEnergy.serialize(days + day.copy(note = BodyEnergy.cleanNote(day.note)))
            val conditions = BodyEnergy.parseConditions(p[PrefKeys.BODY_CONDITIONS])
            if (p[PrefKeys.PACING_MODE] == true && BodyEnergy.Condition.CHRONIC_PAIN in conditions && day.pain > 0 && day.energy > 0) {
                val pacing = Pacing.parse(p[PrefKeys.PACING_DAYS])
                val rest = pacing.lastOrNull { it.date == day.date }?.rest ?: false
                p[PrefKeys.PACING_DAYS] = Pacing.serialize(pacing.filter { it.date != day.date } + Pacing.Day(day.date, day.pain, 6 - day.energy, rest || day.flare))
            }
        }
    }

    /** Marks today's dose as taken (from the screen or the reminder's "Taken" button). */
    fun markBodyDose(taken: Boolean, date: String = todayString()) = viewModelScope.launch {
        dataStore.edit { p -> BodyDose.mark(p, date, taken) }
    }

    /** Turns the daily dose reminder on at "HH:MM", or off with null. */
    fun setBodyDoseTime(time: String?) = viewModelScope.launch {
        val t = time?.let { BodyEnergy.parseTime(it) }
        dataStore.edit { p -> if (t == null) p.remove(PrefKeys.BODY_DOSE_TIME) else p[PrefKeys.BODY_DOSE_TIME] = BodyEnergy.formatTime(t.first, t.second) }
        val ctx = getApplication<android.app.Application>()
        if (t == null) DailyAlarm.cancel(ctx, DailyAlarm.ACTION_DOSE) else DailyAlarm.schedule(ctx, DailyAlarm.ACTION_DOSE, t.first, t.second)
    }

    fun deleteBodyLog() = viewModelScope.launch { dataStore.edit { it.remove(PrefKeys.BODY_DAYS) } }

    // ── Menstrual-migraine log ─────────────────────────────────────────────

    fun logHeadache(h: MenstrualMigraine.Headache) = viewModelScope.launch {
        dataStore.edit { p ->
            val list = MenstrualMigraine.parse(p[PrefKeys.HEADACHE_LOG]).filter { it.date != h.date } + h
            p[PrefKeys.HEADACHE_LOG] = MenstrualMigraine.serialize(list)
        }
    }

    fun deleteHeadache(date: String) = viewModelScope.launch {
        dataStore.edit { p ->
            p[PrefKeys.HEADACHE_LOG] = MenstrualMigraine.serialize(MenstrualMigraine.parse(p[PrefKeys.HEADACHE_LOG]).filter { it.date != date })
        }
    }

    /** Every stored cycle record (not the plan's billing date or the person's mode settings), for export and deletion. */
    private val cycleDataKeys: List<Preferences.Key<*>> = listOf(
        PrefKeys.CYCLE_LENGTH, PrefKeys.PERIOD_LENGTH, PrefKeys.LAST_PERIOD, PrefKeys.PERIOD_STARTS, PrefKeys.PERIOD_DAYS, PrefKeys.PERIOD_NEW_STARTS, PrefKeys.PREDICTIONS_PAUSED, PrefKeys.FLOW_DATE, PrefKeys.FLOW_TODAY,
        PrefKeys.SYMPTOMS_TODAY, PrefKeys.SYMPTOM_DATE, PrefKeys.SYMPTOM_HISTORY, PrefKeys.CYCLE_PREDICTION, PrefKeys.LH_POSITIVE_DAYS,
        PrefKeys.CYCLE_SIGNS, PrefKeys.HEADACHE_LOG, PrefKeys.MM_HEADSUP_DATE, PrefKeys.PERIOD_NOTICE, PrefKeys.PREGNANCY_DUE, PrefKeys.POSTPARTUM_CHECKS,
        PrefKeys.CYCLE_REGULARITY, PrefKeys.CYCLE_CONDITIONS,
    )

    /** The person's cycle records as JSON, for "Download my cycle data". Free, whatever the plan. */
    suspend fun cycleDataExport(): String {
        val p = dataStore.data.first()
        val o = org.json.JSONObject()
        o.put("exported", java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US).format(java.util.Date()))
        o.put("app", "HolySteps")
        val data = org.json.JSONObject()
        cycleDataKeys.forEach { k -> p[k]?.let { v -> data.put(k.name, v) } }
        // Birth control, period products, fertility and a partner's shared code live outside DataStore.
        runCatching { CycleDataFiles.export(getApplication()) }.getOrNull()?.forEach { (file, values) ->
            data.put(file, org.json.JSONObject(values))
        }
        o.put("cycle", data)
        return o.toString(2)
    }

    /**
     * Removes one period start logged by mistake (as Flo and Clue let you edit history), then re-learns the cycle
     * length and the last period from what's left. With none left, the cycle length the person entered stays.
     */
    fun removePeriodStart(dateYMD: String) = viewModelScope.launch {
        var save: PeriodSave? = null
        dataStore.edit { prefs ->
            val days = PeriodDays.parse(prefs[PrefKeys.PERIOD_DAYS])
            // The period's logged days go with it (spotting before it belongs to the cycle before, so it stays).
            val legacy = prefs.legacyPeriodStarts(days).filter { it != dateYMD }
            save = prefs.writePeriodDays(PeriodDays.removePeriod(days, dateYMD, prefs.confirmedPeriodStarts()), legacy, todayString())
            prefs.remove(PrefKeys.PERIOD_NOTICE)
        }
        save?.let { afterPeriodSave(it) }
    }

    /** Pauses period predictions (or turns them back on). Logging a new period turns them back on by itself. */
    fun setPredictionsPaused(on: Boolean) = viewModelScope.launch {
        dataStore.edit { p -> if (on) p[PrefKeys.PREDICTIONS_PAUSED] = true else p.remove(PrefKeys.PREDICTIONS_PAUSED) }
    }

    /** Deletes every cycle record from this phone. Partner Coaching tips already shared stay until it is ended. */
    fun deleteCycleData() = viewModelScope.launch {
        // No reminder outlives the data it was set from.
        runCatching { PeriodCare.cancelAll(getApplication()) }
        // Birth control and period-product records and their alarms, fertility and partner-share files too.
        runCatching { CycleDataFiles.deleteAll(getApplication()) }
        dataStore.edit { p -> cycleDataKeys.forEach { k -> p.remove(k) } }
    }

    /**
     * "Log period start" on a day, for callers outside the period calendar (imports, older screens). It goes through
     * the same period days: a new period gets her usual length marked from that day (never past today); a day 2 or 3
     * stays part of the period already logged; an earlier day moves its start back.
     */
    fun logPeriodStart(dateYMD: String) = viewModelScope.launch {
        val today = todayString()
        var save: PeriodSave? = null
        var awarded = 0
        dataStore.edit { prefs ->
            val days = PeriodDays.parse(prefs[PrefKeys.PERIOD_DAYS])
            val legacy = prefs.legacyPeriodStarts(days)
            val draft = PeriodDays.logStart(PeriodDays.Draft(days), legacy, dateYMD, prefs[PrefKeys.PERIOD_LENGTH] ?: 5, today)
            val s = prefs.writePeriodDays(draft.days, legacy - draft.converted, today)
            save = s
            if (s.newPeriod) awarded = prefs.awardCapped("period", 1, 5)
        }
        save?.let { s ->
            afterPeriodSave(s)
            if (s.newPeriod) celebrate(RewardEvent(points = awarded, title = "Period logged — predictions updated", emoji = "🌹"))
            else if (s.latest.isNotBlank()) {
                val day = runCatching { SeasonDates.daysBetween(s.latest, today) + 1 }.getOrDefault(1)
                celebrate(RewardEvent(points = 0, title = "Day $day of your period. It's already logged, so your cycle keeps counting", emoji = "🌹"))
            }
        }
    }

    /**
     * Saves the period calendar (the Save button): [newDays] replace every logged period day, and [convertedLegacy] are
     * periods logged before days were kept that she edited into real days. The starts, cycle length, period length and
     * predictions are worked out again; points only when a new period was added.
     */
    fun savePeriodDays(newDays: Map<String, String>, convertedLegacy: Set<String> = emptySet(), newStarts: Set<String>? = null) = viewModelScope.launch {
        val today = todayString()
        var save: PeriodSave? = null
        var awarded = 0
        var beforeLevel = 0
        var afterLevel = 0
        var mode = ContentMode.FAITH
        var before: Map<Preferences.Key<*>, Any?> = emptyMap()
        dataStore.edit { prefs ->
            mode = prefs.contentMode()
            beforeLevel = levelFor(prefs[PrefKeys.LIFETIME_POINTS] ?: (prefs[PrefKeys.REWARD_POINTS] ?: 0), mode).number
            before = periodSaveKeys.associateWith { prefs[it] }
            val legacy = prefs.legacyPeriodStarts(PeriodDays.parse(prefs[PrefKeys.PERIOD_DAYS])) - convertedLegacy
            val s = prefs.writePeriodDays(newDays, legacy, today, newStarts ?: prefs.confirmedPeriodStarts())
            save = s
            if (s.newPeriod) awarded = prefs.awardCapped("period", 1, 5)
            afterLevel = levelFor(prefs[PrefKeys.LIFETIME_POINTS] ?: 0, mode).number
        }
        val s = save ?: return@launch
        // For 10 seconds "Undo" puts back exactly what was saved before (and the points this save paid).
        periodUndo = before to awarded
        _periodUndoUntil.value = System.currentTimeMillis() + PERIOD_UNDO_MS
        afterPeriodSave(s)
        if (afterLevel > beforeLevel) {
            val lvl = levelsFor(mode).first { it.number == afterLevel }
            celebrate(RewardEvent(points = awarded, title = "Level up! You're now a ${lvl.title}", emoji = lvl.emoji, big = true))
        } else {
            val title = if (s.latest.isBlank()) "Saved"
                else "Saved. You're on day ${computeCycleDay(s.latest, s.cycleLength)} of your cycle"
            celebrate(RewardEvent(points = awarded, title = title, emoji = "🌹"))
        }
    }

    /** Every key a period-days save writes, so "Undo" can put each back as it was. */
    private val periodSaveKeys: List<Preferences.Key<*>> = listOf(
        PrefKeys.PERIOD_DAYS, PrefKeys.PERIOD_NEW_STARTS, PrefKeys.PERIOD_STARTS, PrefKeys.LAST_PERIOD, PrefKeys.CYCLE_LENGTH,
        PrefKeys.PERIOD_LENGTH, PrefKeys.CYCLE_PREDICTION, PrefKeys.FLOW_TODAY, PrefKeys.FLOW_DATE, PrefKeys.PERIOD_NOTICE,
        PrefKeys.PREDICTIONS_PAUSED,
    )
    private var periodUndo: Pair<Map<Preferences.Key<*>, Any?>, Int>? = null
    private val _periodUndoUntil = MutableStateFlow(0L)
    /** Until when (epoch ms) the calendar's last Save can be undone; 0 when it can't. */
    val periodUndoUntil: StateFlow<Long> = _periodUndoUntil.asStateFlow()
    private val PERIOD_UNDO_MS = 10_000L

    /** Undoes the calendar's last Save (within 10 seconds): every period key back exactly as it was, and its points. */
    fun undoPeriodSave() = viewModelScope.launch {
        val (before, awarded) = periodUndo ?: return@launch
        if (System.currentTimeMillis() > _periodUndoUntil.value) return@launch
        periodUndo = null; _periodUndoUntil.value = 0L
        dataStore.edit { prefs ->
            before.forEach { (k, v) -> @Suppress("UNCHECKED_CAST") if (v == null) prefs.remove(k) else prefs[k as Preferences.Key<Any>] = v }
            if (awarded > 0) prefs.unawardCapped("period", awarded)
        }
        celebrate(RewardEvent(points = 0, title = "Undone. Your period days are back as they were", emoji = "↩️"))
    }

    /** What a period-days save changed. */
    private data class PeriodSave(val oldCount: Int, val starts: List<String>, val newCount: Int, val cycleLength: Int, val periodLength: Int,
                                  val inPeriodToday: Boolean = true) {
        val latest: String get() = starts.lastOrNull() ?: ""
        /** A period that wasn't there before (moving a start or adding days to one isn't a new period). */
        val newPeriod: Boolean get() = newCount > oldCount
    }

    /** The starts saved so far, LAST_PERIOD included (it can hold a start from setup that PERIOD_STARTS doesn't). */
    private fun MutablePreferences.storedPeriodStarts(): List<String> =
        (this[PrefKeys.PERIOD_STARTS] ?: "").split("|") + listOfNotNull(this[PrefKeys.LAST_PERIOD])

    /** Periods logged before days were kept (only their start is known), as PeriodDays.legacyStarts. */
    private fun MutablePreferences.legacyPeriodStarts(days: Map<String, String>): List<String> =
        PeriodDays.legacyStarts(storedPeriodStarts(), days, confirmedPeriodStarts())

    private fun MutablePreferences.confirmedPeriodStarts(): Set<String> = PeriodDays.parseStarts(this[PrefKeys.PERIOD_NEW_STARTS])

    /**
     * Writes the period days and everything worked out from them, so every older reader (predictions, the coach, partner
     * tips, widgets, reminders, exports) keeps working from the starts: PERIOD_DAYS; PERIOD_STARTS (the last 24); LAST_PERIOD
     * (the latest start); CYCLE_LENGTH learned from the starts when they changed (as Clue and Flo do, so editing a flow
     * never nudges it); PERIOD_LENGTH learned from the last 6 periods. Days after [today] are never kept.
     */
    private fun MutablePreferences.writePeriodDays(days: Map<String, String>, legacy: List<String>, today: String,
                                                   confirmed: Set<String> = confirmedPeriodStarts()): PeriodSave {
        val oldAll = PeriodDays.mergeKeeping(storedPeriodStarts(), confirmedPeriodStarts())
        // Everything comes from one derivation of the days, confirmed starts and legacy starts, written together here.
        val d = PeriodDays.derive(days, legacy, confirmed, today, oldAll, this[PrefKeys.CYCLE_LENGTH] ?: 28, this[PrefKeys.PERIOD_LENGTH] ?: 5)
        val clean = d.days
        val conf = d.confirmed
        val starts = d.starts
        if (conf.isEmpty()) remove(PrefKeys.PERIOD_NEW_STARTS) else this[PrefKeys.PERIOD_NEW_STARTS] = PeriodDays.serializeStarts(conf)
        if (clean.isEmpty()) remove(PrefKeys.PERIOD_DAYS) else this[PrefKeys.PERIOD_DAYS] = PeriodDays.serialize(clean)
        // The Flow today slider shows what the calendar says about today.
        val todayFlow = clean[today]
        if (todayFlow != null) { this[PrefKeys.FLOW_TODAY] = PeriodDays.label(todayFlow); this[PrefKeys.FLOW_DATE] = today }
        else if (this[PrefKeys.FLOW_DATE] == today) { remove(PrefKeys.FLOW_TODAY); remove(PrefKeys.FLOW_DATE) }
        if (starts != oldAll.takeLast(24)) remove(PrefKeys.PERIOD_NOTICE)
        this[PrefKeys.PERIOD_STARTS] = starts.joinToString("|")
        if (starts.isEmpty()) remove(PrefKeys.LAST_PERIOD) else this[PrefKeys.LAST_PERIOD] = d.lastPeriod
        this[PrefKeys.CYCLE_LENGTH] = d.cycleLength
        this[PrefKeys.PERIOD_LENGTH] = d.periodLength
        // The prediction is written in the same step, so nothing reads new starts with an old prediction.
        if (d.lastPeriod.isBlank()) remove(PrefKeys.CYCLE_PREDICTION)
        else this[PrefKeys.CYCLE_PREDICTION] = serializePrediction(computeCyclePrediction(d.lastPeriod, d.cycleLength, d.periodLength, this))
        // A new period ends a pause of predictions she asked for.
        if (d.allStarts > oldAll.size) remove(PrefKeys.PREDICTIONS_PAUSED)
        val yesterday = SeasonDates.plusDays(today, -1)
        return PeriodSave(oldAll.size, starts, d.allStarts, d.cycleLength, d.periodLength,
            inPeriodToday = today in clean || yesterday in clean || PeriodDays.periods(clean, conf).any { today >= it.start && today <= it.lastDay })
    }

    /** The period-product change reminders follow the saved days: once she isn't on her period, none are left armed. */
    private fun afterPeriodSave(s: PeriodSave) {
        if (!s.inPeriodToday) runCatching { PeriodCare.cancelAllIfIdle(getApplication()) }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // FEATURE 4 — GUIDED AUDIO PRAYER SESSIONS
    // ══════════════════════════════════════════════════════════════════════════

    /** Points earned inside Freedom (milestones, honest check-ins). The ledger has no labels. */
    fun awardPoints(pts: Int) {
        if (pts <= 0) return
        viewModelScope.launch { dataStore.edit { prefs -> prefs.award(pts) } }
    }

    /** Takes back points given for something undone right after (never below zero). */
    fun takeBackPoints(pts: Int) {
        if (pts <= 0) return
        viewModelScope.launch { dataStore.edit { prefs -> prefs.unaward(pts) } }
    }

    fun completeAudioSession(sessionId: String) {
        // Freedom's urge sessions are private: never logged with the Sanctuary history.
        if (isFreedomJourney(sessionId)) return
        viewModelScope.launch {
            val today = todayString()
            var firstToday = false
            dataStore.edit { prefs ->
                val existing = if ((prefs[PrefKeys.AUDIO_COMPLETED_DATE] ?: "") == today)
                    prefs[PrefKeys.AUDIO_COMPLETED_IDS] ?: "" else ""
                val ids = when {
                    existing.isBlank() -> sessionId
                    sessionId in existing.split("|") -> existing
                    else -> "$existing|$sessionId"
                }
                prefs[PrefKeys.AUDIO_COMPLETED_DATE] = today
                prefs[PrefKeys.AUDIO_COMPLETED_IDS]  = ids
                val alreadyDone = existing.split("|").contains(sessionId)
                if (!alreadyDone) {
                    firstToday = true
                    prefs.award(15)
                    val log = parseSanctuaryLog(prefs[PrefKeys.SANCTUARY_LOG] ?: "")
                    prefs[PrefKeys.SANCTUARY_LOG] = serializeSanctuaryLog(log + (today to sessionId))
                }
            }
            // A finished prayer session is a prayer: it ticks today's next one, so the prayer log fills itself.
            if (firstToday && _state.value.user.contentMode.isFaith) {
                markNextPrayer()
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // FEATURE 5 — FAITH JOURNAL WITH AI REFLECTION
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Saves a journal entry. Its text goes to the AI for a reflection only with smart features and "Use my health info
     * in coaching" both on, and, when it has crisis words, only if the person tapped "Send to AI anyway" ([sendAnyway]);
     * otherwise the reflection is written on the phone.
     */
    fun saveJournalEntry(text: String, sendAnyway: Boolean = false) {
        val current = _state.value
        _state.update { it.copy(journalLoading = true) }

        viewModelScope.launch {
            val faith = current.user.contentMode.isFaith
            val crisis = CrisisWords.matches(text)
            var reflection = if (crisis) CrisisWords.journalReflection(faith)
                else if (faith) "\"He gives strength to the weary.\" — Isaiah 40:29\n\nThank you for sharing your heart. Keep pressing forward in faith." else WELLNESS_JOURNAL_FALLBACK
            val useAi = AiHealthContext.journalMayUseAi(current.aiFeaturesOn, AiDataUse.mayUseHealth(current.aiFeaturesOn, current.aiUseMyData, current.aiHealthContext)) && (!crisis || sendAnyway)
            if (useAi) run {
                withContext(Dispatchers.IO) {
                    try {
                        val systemPrompt = if (!faith) WELLNESS_JOURNAL_SYSTEM_PROMPT + "\n\n" + Experts.accuracy(false) else """You are a compassionate Christian devotional guide.
The user just wrote a personal prayer journal entry.
Respond with:
1. One short (1 sentence) personalized encouragement
2. One relevant, well-known Bible verse you can quote word for word, with its reference and translation, like (Psalm 34:18, KJV)
3. One brief closing prayer sentence (1 sentence, starts with "Lord,")

Keep the total response under 100 words. Be warm, faith-centered, and genuine.
Never invent a verse or a reference. If the entry mentions self-harm or wanting to die, gently urge them to call their local emergency number now, or reach out to a crisis line where they live. Never give a hotline name or phone number.""" + "\n\n" + Experts.accuracy(true)
                        // The entry goes only in the health details (healthContext), never in the prompt itself.
                        val jp = AiHealthContext.journalPrompt(text)
                        reflection = callAI(systemPrompt, listOf(ChatMessage(id = "s", role = "user", content = jp.message)), jp.health)
                    } catch (_: Exception) { /* use default */ }
                }
            }

            val entry = JournalEntry(
                id = UUID.randomUUID().toString(),
                dateKey = todayString(),
                text = text,
                aiReflection = reflection
            )
            // Add to what's actually saved, read inside the same edit: the AI reflection can take seconds, and a list
            // copied before it (or before the journal finished loading) could drop entries.
            var updated: List<JournalEntry> = emptyList()
            dataStore.edit { prefs ->
                updated = (listOf(entry) + parseJournalEntries(prefs[prefs.journalKey()] ?: "[]")).distinctBy { it.id }.take(DataImport.MAX_JOURNAL)
                prefs[prefs.journalKey()] = serializeJournalEntries(updated)
                prefs.awardCapped("journal", 2, 10)
            }
            _state.update { it.copy(journalEntries = updated, journalLoading = false) }
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // PREMIUM
    // ══════════════════════════════════════════════════════════════════════════

    // ── Purchase subscription — launches the real Google Play purchase sheet.
    //    Entitlement is granted only when billingManager.events reports back (see init). ──
    fun purchaseSubscription(activity: Activity, tier: PlanTier, period: BillingPeriod) {
        billingManager.launchPurchase(activity, tier, period)
    }

    /** Real, store-localized price for a plan and billing period — falls back to the catalog price until Play answers. */
    fun priceFor(tier: PlanTier, period: BillingPeriod): String =
        billingManager.formattedPrice(tier, period) ?: tier.priceText(period)

    /** True when Play offers a free trial on this plan and period to this account. */
    fun hasFreeTrial(tier: PlanTier, period: BillingPeriod): Boolean = billingManager.hasFreeTrial(tier, period)

    /** Google Play build outside the US: what Play charges for [item] in the buyer's currency, or null until Play answers. */
    fun playPlanPrice(item: WebStore.Item): String? = billingManager.formattedPlanPrice(item)

    /**
     * Google Play build: buying Complete replaces at most one Play plan. True when it would replace everything this
     * person pays for (nothing yet, or exactly one plan and it is a Play plan); false means other plans (a second Play
     * plan, a website, Couple, Family or Church plan, a code) keep renewing where they were bought, so the app must not
     * call it an upgrade.
     */
    fun playCompleteReplacesAll(runningPlans: Int, sharedPlan: Boolean): Boolean {
        val play = billingManager.ownedSinglePlanCount()
        return !sharedPlan && (runningPlans == 0 || (play == 1 && runningPlans <= 1))
    }

    /**
     * Play Billing plans this Play account owns ([fresh]: just bought). The server checks each with Google and runs its
     * plans on the account; the account doc then switches them on here by itself (see the users/{uid} observer).
     */
    private fun onPlayPlansOwned(purchases: List<Pair<String, String>>, fresh: Boolean) {
        // "Restore purchases" tapped on the plans screen: it stays open, so the person sees what was found.
        val restoring = _state.value.billingRestoring
        if (fresh) _state.update {
            if (restoring) it.copy(billingRestoring = false, billingMessage = RESTORE_FOUND)
            else it.copy(billingRestoring = false, showPaywall = false, billingMessage = "Thank you! Your plan is switching on…")
        }
        viewModelScope.launch {
            val answer = Entitlements.verifyPlayPlans(purchases)
            if (!fresh) return@launch
            val msg = when (answer.result) {
                Entitlements.Result.Premium -> "You're all set. Your plan is on."
                Entitlements.Result.NotPremium -> answer.message ?: "Google Play couldn't confirm that purchase."
                Entitlements.Result.Unavailable -> "Your purchase went through. Your plan switches on as soon as we can reach Google Play."
            }
            _state.update { it.copy(billingMessage = msg) }
        }
    }

    // ── Buying on the website (the website build: no Google Play) ────────────

    /** Opens the website checkout for [tier]/[period], tied to this account so the plan switches on here by itself. */
    /** Opens the website checkout for [item], tied to this account (or, as a [gift], not: the code comes by email to give away). */
    fun buyOnWebsite(item: WebStore.Item, gift: Boolean = false) {
        if (_state.value.webCheckoutBusy) return
        _state.update { it.copy(webCheckoutBusy = true, webCheckoutMessage = null) }
        viewModelScope.launch {
            val faith = _state.value.user.contentMode.isFaith
            // Google Play build: every in-app digital subscription uses Play Billing, in every country (PurchaseRegion,
            // PlayPlans). No link-out, email, Custom Tab or website fallback here; a plan Play hasn't priced fails closed.
            if (WebPayments.viaPlay) {
                val activity = com.holysteps.app.billing.PlayLinkOut.currentActivity()
                val uid = _state.value.firebaseUid
                _state.update {
                    it.copy(webCheckoutBusy = false, webCheckoutMessage = when {
                        gift || !com.holysteps.app.billing.PlayPlans.sells(item) -> "In Google Play you can choose one of the four plans or Complete, monthly or yearly."
                        playPlanPrice(item) == null -> "That plan isn't available from Google Play yet. Try again in a moment."
                        activity == null || uid.isBlank() -> "Couldn't open Google Play. Try again in a moment."
                        else -> null
                    })
                }
                if (!gift && com.holysteps.app.billing.PlayPlans.sells(item) && playPlanPrice(item) != null && activity != null && uid.isNotBlank()) {
                    billingManager.launchPlanPurchase(activity, item, com.holysteps.app.billing.PlayPlans.obfuscatedAccountId(uid))
                }
                return@launch
            }
            val result = try { WebCheckout.start(item.id, faith, gift) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { WebCheckout.Result.Unlinked(WebCheckout.plainUrl(item.id, faith, gift), "Your code will come by email.") }
            val (url, note) = when (result) {
                is WebCheckout.Result.Linked -> result.url to (if (gift) "Your gift code will come by email after you pay." else null)
                is WebCheckout.Result.Unlinked -> result.url to "${result.why} Enter it under Profile → Redeem a code."
                is WebCheckout.Result.Refused -> null to result.message
            }
            val opened = url != null && openInBrowser(url)
            _state.update {
                it.copy(webCheckoutBusy = false, webCheckoutMessage = when {
                    url == null -> note
                    !opened -> "Couldn't open a browser. Go to holysteps.org to buy, then redeem your code here."
                    else -> note
                })
            }
        }
    }

    fun clearWebCheckoutMessage() { _state.update { it.copy(webCheckoutMessage = null) } }
    fun dismissCheckoutCode() { _state.update { it.copy(webCheckoutCode = null) } }

    /** Closes the Google Play build's "Finish on our website" sheet. */
    fun closePlayCheckout() {
        _state.update { it.copy(playCheckout = null, webCheckoutCode = null, webCheckoutMessage = null, webCheckoutBusy = false) }
    }

    /** Google Play build: emails the account-tied checkout link (outside the app, so no Google fee). */
    fun emailCheckoutLink(item: WebStore.Item, gift: Boolean, email: String) {
        val address = email.trim()
        if (_state.value.webCheckoutBusy) return
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
            _state.update { it.copy(webCheckoutMessage = "Enter a valid email.") }; return
        }
        _state.update { it.copy(webCheckoutBusy = true, webCheckoutMessage = null) }
        viewModelScope.launch {
            val faith = _state.value.user.contentMode.isFaith
            val r = try { WebCheckout.email(item.id, faith, gift, address) } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { WebCheckout.EmailResult.Failed("Couldn't send the email. Try again in a moment.") }
            when (r) {
                is WebCheckout.EmailResult.Sent -> {
                    dataStore.edit { it[PrefKeys.CHECKOUT_EMAIL] = address }
                    _state.update { s -> s.copy(webCheckoutBusy = false, playCheckout = s.playCheckout?.copy(sentTo = r.sentTo.ifBlank { address })) }
                }
                is WebCheckout.EmailResult.Failed -> _state.update { it.copy(webCheckoutBusy = false, webCheckoutMessage = r.message) }
            }
        }
    }

    /** Google Play build: a one-time code to type on the website instead of an emailed link. */
    fun playCheckoutCode(item: WebStore.Item) {
        if (_state.value.webCheckoutBusy) return
        _state.update { it.copy(webCheckoutBusy = true, webCheckoutMessage = null) }
        viewModelScope.launch {
            val faith = _state.value.user.contentMode.isFaith
            val r = try { WebCheckout.code(item.id, faith) } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { WebCheckout.CodeResult.Failed("Couldn't get a code. Try again in a moment.") }
            _state.update {
                when (r) {
                    is WebCheckout.CodeResult.Ok -> it.copy(webCheckoutBusy = false, webCheckoutCode = r.code)
                    is WebCheckout.CodeResult.Failed -> it.copy(webCheckoutBusy = false, webCheckoutMessage = r.message)
                }
            }
        }
    }

    private fun openInBrowser(url: String): Boolean = try {
        getApplication<android.app.Application>().startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    } catch (_: Exception) { false }

    /** A plan just switched on from elsewhere (most often: the person just paid on the website). */
    private fun announcePlan(doc: com.holysteps.app.data.PublicUserDoc) {
        val name = planNameFor(doc.subscriptionTier)
        val text = if (doc.premiumExpiresAt > 0) "Your $name plan is on until ${longDate(doc.premiumExpiresAt)}. 🎉" else "Full access unlocked! 🎉"
        _state.update { it.copy(showPaywall = false, webCheckoutMessage = null) }
        android.widget.Toast.makeText(getApplication(), com.holysteps.app.i18n.tr(text), android.widget.Toast.LENGTH_LONG).show()
    }

    /** "Complete" for all four, otherwise the plans' names as this person sees them ("Faith + Cycle"). */
    /**
     * "December 2, 2028 (Fitness until December 9, 2029)." A plan that was already running carries its old days over, so
     * plans switched on together can end on different dates: name the date they all run to, then each later one, never
     * the latest date as if it were all of them.
     */
    private fun untilText(plans: Collection<Plan>, ends: PlanEnds, fallback: Long): String {
        val byEnd = plans.filter { ends[it] > 0L }.groupBy { ends[it] }
        val allUntil = byEnd.keys.minOrNull() ?: fallback
        val later = byEnd.filterKeys { it > allUntil }.entries.sortedBy { it.key }
            .joinToString("; ") { (end, ps) -> "${Plan.entries.filter { it in ps }.joinToString(" + ") { _state.value.user.nameOf(it) }} until ${longDate(end)}" }
        return longDate(allUntil) + if (later.isEmpty()) "." else " ($later)."
    }

    private fun plansName(plans: Collection<Plan>): String =
        if (plans.containsAll(Plan.ALL)) "Complete" else Plan.entries.filter { it in plans }.joinToString(" + ") { _state.value.user.nameOf(it) }

    /**
     * The four plans' end dates (and the free week) from the account, kept on the phone so plans work offline, with a
     * word when a plan has just come on: a website purchase, a code redeemed on another phone, a Family or Church seat,
     * or the free week. Compared against what this phone last saved, so nothing is announced twice.
     */
    private suspend fun syncPlanEnds(doc: PublicUserDoc, now: Long) {
        val ends = doc.planEnds()
        val prefs = dataStore.data.first()
        val saved = PlanEnds(prefs[PrefKeys.PLAN_ENDS_FAITH] ?: 0L, prefs[PrefKeys.PLAN_ENDS_FITNESS] ?: 0L,
            prefs[PrefKeys.PLAN_ENDS_CYCLE] ?: 0L, prefs[PrefKeys.PLAN_ENDS_WELLNESS] ?: 0L)
        val savedTrial = prefs[PrefKeys.TRIAL_USED_AT] ?: 0L
        if (ends != saved || doc.trialUsedAt != savedTrial) {
            dataStore.edit { p ->
                p[PrefKeys.PLAN_ENDS_FAITH] = ends.faith
                p[PrefKeys.PLAN_ENDS_FITNESS] = ends.fitness
                p[PrefKeys.PLAN_ENDS_CYCLE] = ends.cycle
                p[PrefKeys.PLAN_ENDS_WELLNESS] = ends.wellness
                p[PrefKeys.TRIAL_USED_AT] = doc.trialUsedAt
            }
        }
        if (_state.value.user.planEnds != ends || _state.value.user.trialUsedAt != doc.trialUsedAt) {
            _state.update { it.copy(user = it.user.copy(planEnds = ends, trialUsedAt = doc.trialUsedAt)) }
        }
        val gained = Plan.entries.filter { ends[it] > now && ends[it] > saved[it] }
        if (gained.isEmpty()) return
        val until = ends.latest(gained)
        // The free week's line is written in the app's language with its date (FreeWeek); others go through the table.
        val text = if (doc.trialUsedAt > savedTrial) FreeWeek.startedText(until)
            else com.holysteps.app.i18n.tr("${plansName(gained)} is on until ${untilText(gained, ends, until)} 🎉")
        _state.update { it.copy(showPaywall = false, webCheckoutMessage = null) }
        android.widget.Toast.makeText(getApplication(), text, android.widget.Toast.LENGTH_LONG).show()
    }

    /** Reminds before the soonest end still to come: an older license's, or the four plans' (plans that end together
     *  are named together, and the free week says so). */
    private fun syncPlanReminder(doc: PublicUserDoc, serverGrant: Boolean, grantRank: Int, now: Long) {
        val ends = doc.planEnds()
        val legacyEnd = if (serverGrant && doc.premiumExpiresAt > now) doc.premiumExpiresAt else 0L
        val playEnds = PlanRenewal.longMap(doc.playEnds)
        val appleEnds = PlanRenewal.longMap(doc.appleEnds)
        val serverRenews = PlanRenewal.boolMap(doc.renewsPlans)
        // Plans that renew by themselves get no "ends in 3 days" / "has ended" reminder (see PlanRenewal).
        val target = PlanRenewal.target(ends, now, playEnds, appleEnds, serverRenews, billingManager.playRenews)
        val planNext = target.endsAt
        val (end, name) = when {
            planNext > 0L && (legacyEnd == 0L || planNext < legacyEnd) -> {
                val ending = target.plans
                // The free week (with the server's few minutes of slack): its reminder says "free week", never "your plan".
                val trialEnd = ending.size == Plan.entries.size && FreeWeek.isFreeWeekEnd(doc.trialUsedAt, planNext)
                planNext to (if (trialEnd) PlanReminder.TRIAL else plansName(ending))
            }
            legacyEnd > 0L -> legacyEnd to planNameFor(grantRank)
            else -> 0L to ""
        }
        val plans = if (end == planNext && end > 0L) target.plans else emptySet()
        PlanReminder.sync(getApplication(), end, name, plans, if (plans.isEmpty()) PlanRenewal.Source.OTHER else target.source)
        checkPlanLapse(ends, now, playEnds, appleEnds, doc.trialUsedAt)
    }

    /** Shows the one-time "your plan has ended" card for plans that ended since this phone last said so. */
    private fun checkPlanLapse(ends: PlanEnds, now: Long, playEnds: Map<String, Long>, appleEnds: Map<String, Long>, trialUsedAt: Long) {
        val app = getApplication<android.app.Application>()
        val running = _state.value.user.runningPlans(now)
        val due = PlanLapseNotice.due(ends, now, PlanLapseNotice.shown(app),
            storePlan = { p -> PlanRenewal.sourceOf(p, ends[p], playEnds, appleEnds) != PlanRenewal.Source.OTHER }, running = running)
        if (due.isEmpty() || due == _state.value.lapsedPlans) return
        val freeWeek = due.size == Plan.entries.size && due.map { ends[it] }.toSet().size == 1 &&
            FreeWeek.isFreeWeekEnd(trialUsedAt, ends[due.first()])
        _state.update { it.copy(lapsedPlans = due, lapsedFreeWeek = freeWeek) }
    }

    /** The "your plan has ended" card was closed: it won't show again for these ends. */
    fun dismissPlanLapse() {
        val plans = _state.value.lapsedPlans
        if (plans.isEmpty()) return
        PlanLapseNotice.markShown(getApplication(), _state.value.user.planEnds, plans)
        _state.update { it.copy(lapsedPlans = emptySet(), lapsedFreeWeek = false) }
    }

    /** Starts the free week of Complete: once per account and once per phone, for someone with no plan running. The
     *  phone is told apart by a one-way hash of its ANDROID_ID, used for nothing else (anti-abuse; see the Privacy Policy). */
    @android.annotation.SuppressLint("HardwareIds")
    fun startTrial(auto: Boolean = false) {
        if (_state.value.trialBusy) return
        val androidId = try {
            android.provider.Settings.Secure.getString(getApplication<android.app.Application>().contentResolver, android.provider.Settings.Secure.ANDROID_ID)
        } catch (_: Exception) { null }
        if (androidId.isNullOrBlank()) {
            if (!auto) _state.update { it.copy(trialMessage = "The free week isn't available on this phone.") }
            return
        }
        _state.update { it.copy(trialBusy = true, trialMessage = null) }
        viewModelScope.launch {
            // The server only starts a free week for a phone that has just proved it runs the real app: send that proof first.
            runCatching { com.holysteps.app.security.TrustReporter.report(getApplication(), force = true) }
            val r = try { WebCheckout.startTrial(WebStore.trialDeviceHash(androidId)) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { WebCheckout.TrialResult.Failed("Couldn't start your free week. Try again in a moment.") }
            when (r) {
                is WebCheckout.TrialResult.Started -> {
                    // The plans also arrive on the account by themselves; show them now rather than wait for that.
                    val cur = _state.value.user.planEnds
                    val ends = Plan.entries.fold(cur) { e, p -> e.with(p, maxOf(cur[p], r.endsAt)) }
                    val startedAt = System.currentTimeMillis()
                    dataStore.edit { p ->
                        p[PrefKeys.PLAN_ENDS_FAITH] = ends.faith
                        p[PrefKeys.PLAN_ENDS_FITNESS] = ends.fitness
                        p[PrefKeys.PLAN_ENDS_CYCLE] = ends.cycle
                        p[PrefKeys.PLAN_ENDS_WELLNESS] = ends.wellness
                        p[PrefKeys.TRIAL_USED_AT] = startedAt
                    }
                    _state.update { it.copy(trialBusy = false, showPaywall = false, momentOffer = null, planClock = startedAt,
                        user = it.user.copy(planEnds = ends, trialUsedAt = startedAt)) }
                    android.widget.Toast.makeText(getApplication(), FreeWeek.startedText(r.endsAt), android.widget.Toast.LENGTH_LONG).show()
                }
                is WebCheckout.TrialResult.Refused -> {
                    // The server said no for good (the week was used, on this account or this phone): the offer goes away.
                    // Started by itself: nothing is said (the next upgrade card would otherwise show this line).
                    _state.update { it.copy(trialBusy = false, trialMessage = if (auto) null else r.message, trialBlocked = r.message, trialChecked = true) }
                    if (!auto) android.widget.Toast.makeText(getApplication(), com.holysteps.app.i18n.tr(r.message), android.widget.Toast.LENGTH_LONG).show()
                }
                is WebCheckout.TrialResult.Failed -> _state.update { it.copy(trialBusy = false, trialMessage = if (auto) null else r.message) }
            }
        }
    }

    fun clearTrialMessage() { _state.update { it.copy(trialMessage = null) } }

    /** Asks the server whether the free week can still start for this account on this phone, so a used week shows
     *  grayed out with the reason instead of a button that does nothing. */
    @android.annotation.SuppressLint("HardwareIds")
    fun refreshTrialStatus() {
        val s = _state.value
        if (s.user.trialUsedAt != 0L || s.user.hasAnyPlan(System.currentTimeMillis())) return
        val androidId = try {
            android.provider.Settings.Secure.getString(getApplication<android.app.Application>().contentResolver, android.provider.Settings.Secure.ANDROID_ID)
        } catch (_: Exception) { null }
        if (androidId.isNullOrBlank()) { _state.update { it.copy(trialBlocked = "The free week isn't available on this phone.", trialChecked = true) }; return }
        viewModelScope.launch {
            // No answer (offline, server busy): leave it unchecked, so no offer shows that might not work; asked again later.
            when (val r = runCatching { WebCheckout.trialStatus(WebStore.trialDeviceHash(androidId)) }.getOrNull()) {
                is WebCheckout.TrialStatus.Available -> {
                    _state.update { it.copy(trialBlocked = null, trialChecked = true) }
                    // Starts by itself: nobody is asked to choose it, and no offer of it is ever shown.
                    val now = _state.value
                    if (now.hasCompletedOnboarding && !now.trialBusy && now.trialOffered()) startTrial(auto = true)
                }
                is WebCheckout.TrialStatus.Blocked -> _state.update { it.copy(trialBlocked = r.reason, trialChecked = true) }
                else -> {}
            }
        }
    }

    // ── Upgrade moments ────────────────────────────────────────────────────


    /** Shows an upgrade card if this is a good moment for one (rules in UpgradeMoments). Safe to call often. */
    fun evaluateMoments() {
        val s0 = _state.value
        if (!s0.loaded || !s0.hasCompletedOnboarding || s0.momentOffer != null || s0.showPaywall) return
        viewModelScope.launch {
            momentMutex.withLock {
                val s = _state.value
                if (s.momentOffer != null || s.showPaywall) return@withLock
                val now = System.currentTimeMillis()
                val p = dataStore.data.first()
                val shown = (p[PrefKeys.MOMENT_SHOWN] ?: "").split(',').filter { it.isNotBlank() }.toSet()
                // A new person's free week starts by itself: until it has started, or the server has said this account or
                // phone already had one, no card is shown (not while the server is asked, nor while the week is starting).
                if (s.user.trialUsedAt == 0L && !s.user.hasAnyPlan(now) && !s.user.isPremium &&
                    (!s.trialChecked || s.trialBusy || s.trialOffered(now))) return@withLock
                val m = UpgradeMoments.pick(UpgradeMoments.Inputs(
                    faith = s.user.contentMode.isFaith, name = s.user.name, goals = s.user.goals,
                    hasPlan = s.user.hasAnyPlan(now) || s.user.isPremium,
                    trialOpen = false,   // the free week starts by itself; cards only ever offer the plans
                    walkStreak = s.walkStreakDays, prayerStreak = s.prayerStreakDays, devotionalDay = s.devotionalDay,
                    pending = p[PrefKeys.MOMENT_PENDING] ?: "", shown = shown,
                    lastShownAt = p[PrefKeys.MOMENT_LAST_AT] ?: 0L, now = now,
                    afterMenopause = s.user.gender == UserGender.FEMALE && s.user.lifeStage == LifeStage.POSTMENOPAUSE
                )) ?: run {
                    // A pending moment that can no longer show (they bought a plan, or it was already shown) is dropped.
                    if ((p[PrefKeys.MOMENT_PENDING] ?: "").isNotEmpty() && (s.user.hasAnyPlan(now) || s.user.isPremium))
                        dataStore.edit { it.remove(PrefKeys.MOMENT_PENDING) }
                    return@withLock
                }
                // Recorded as shown before it appears, so a crash or a second check can never repeat it.
                dataStore.edit {
                    it[PrefKeys.MOMENT_SHOWN] = (shown + m.kind).joinToString(",")
                    it[PrefKeys.MOMENT_LAST_AT] = now
                    if ((it[PrefKeys.MOMENT_PENDING] ?: "").let { pend -> pend == m.kind || (pend.startsWith("promoted:") && m.kind.startsWith("promoted_")) })
                        it.remove(PrefKeys.MOMENT_PENDING)
                }
                _state.update { it.copy(momentOffer = m) }
                if (m.offerTrial) refreshTrialStatus()
            }
        }
    }

    fun dismissMoment() { _state.update { it.copy(momentOffer = null, trialMessage = null) } }

    /** The card's main button: the free week when it is open, otherwise the plans. */
    fun acceptMoment() {
        val m = _state.value.momentOffer ?: return
        if (m.offerTrial && _state.value.trialOffered()) startTrial()
        else { _state.update { it.copy(momentOffer = null) }; showPaywall(PaywallReason.GENERIC) }
    }

    /** A plan's name as this person sees it ("Stillness" for the Faith plan in Wellness mode); 0 = everything ("Maximum"). */
    private fun planNameFor(rank: Int): String =
        (PlanTier.fromRank(rank) ?: PlanTier.MAXIMUM).nameFor(_state.value.user.contentMode.isFaith)

    private fun longDate(ms: Long): String =
        java.text.SimpleDateFormat("MMMM d, yyyy", java.util.Locale.US).format(java.util.Date(ms))

    companion object {
        /** What "Restore purchases" says (US English here, Spanish in the table). */
        const val RESTORE_NOTHING_FOUND = "No active Google Play plan found on this Google account."
        const val RESTORE_FOUND = "Found your Google Play plan. It's switching on now…"
    }

    /** Explicit "Restore purchases" tap — re-checks this Google account's entitlements with Play. The plans screen shows
     *  "Checking Google Play…" while it runs and then what was found (billingMessage). */
    fun restorePurchases() {
        if (_state.value.billingRestoring) return
        _state.update { it.copy(billingRestoring = true, billingMessage = null) }
        viewModelScope.launch { billingManager.restorePurchases(explicit = true) }
    }

    fun dismissBillingMessage() {
        _state.update { it.copy(billingMessage = null) }
    }

    /** Redeems an admin-issued comp/gift code from the Profile screen's
     *  "Redeem a code" dialog (typed or scanned — see QrScannerDialog). On
     *  success, applies the grant locally right away rather than waiting for
     *  observeOwnPremiumGrant's Firestore listener to round-trip, so the
     *  paywall clears instantly. */
    fun redeemLicenseCode(rawCode: String) {
        if (AppIntegrity.tampered) { _state.update { it.copy(licenseRedeemMessage = AppIntegrity.MESSAGE) }; return }
        val code = normalizeLicenseCode(rawCode)
        val uid = _state.value.firebaseUid.ifBlank {
            _state.update { it.copy(licenseRedeemMessage = "Your account is still being set up. Make sure you're online, wait a moment, and try again.") }
            return
        }
        if (code.isBlank()) return
        _state.update { it.copy(licenseRedeeming = true, licenseRedeemMessage = null) }
        viewModelScope.launch {
            val result = try { repo.redeemLicenseCode(code, uid, com.holysteps.app.BuildConfig.VERSION_NAME) } catch (e: Exception) { LicenseRedeemResult.Error(e.message ?: "Something went wrong.") }
            when (result) {
                is LicenseRedeemResult.Success -> {
                    val tier = PlanTier.fromRank(result.tier)
                    lastSeenLicense = code to result.expiresAt      // already said here; the account update needn't say it again
                    dataStore.edit { prefs ->
                        prefs[PrefKeys.IS_PREMIUM] = true
                        prefs[PrefKeys.ADMIN_GRANTED_PREMIUM] = true
                        prefs.remove(PrefKeys.SUBSCRIPTION_PLAN)
                        if (tier != null) prefs[PrefKeys.SUBSCRIPTION_TIER] = tier.name else prefs.remove(PrefKeys.SUBSCRIPTION_TIER)
                    }
                    val name = planNameFor(result.tier)
                    val message = when {
                        result.expiresAt == 0L -> "Full access unlocked! 🎉"
                        result.extended -> "Added! Your $name plan now runs until ${longDate(result.expiresAt)}."
                        else -> "Your $name plan is on until ${longDate(result.expiresAt)}. 🎉"
                    }
                    _state.update {
                        it.copy(
                            licenseRedeeming = false,
                            licenseRedeemMessage = message,
                            user = it.user.copy(isPremium = true, subscriptionPlan = null, subscriptionTier = tier, adminGrantedPremium = true),
                            showPaywall = false
                        )
                    }
                }
                is LicenseRedeemResult.PlansOn -> {
                    val ends = result.ends
                    dataStore.edit { p ->
                        p[PrefKeys.PLAN_ENDS_FAITH] = ends.faith
                        p[PrefKeys.PLAN_ENDS_FITNESS] = ends.fitness
                        p[PrefKeys.PLAN_ENDS_CYCLE] = ends.cycle
                        p[PrefKeys.PLAN_ENDS_WELLNESS] = ends.wellness
                    }
                    val what = plansName(result.plans)
                    val until = untilText(result.plans, ends, result.activeUntil)
                    val base = if (result.stacked) "Added! $what now runs until $until"
                        else "$what is on until $until 🎉"
                    // A code for more than one person: say how many have used it, and that the others redeem the same code.
                    val message = if (result.seats > 1) {
                        val name = SharedPlanInfo(result.label, code, result.seats, result.seatsUsed, result.planId).title
                        val left = (result.seats - result.seatsUsed).coerceAtLeast(0)
                        base + "\n\n$name: ${result.seatsUsed} of ${result.seats} places used. " + when {
                            left == 0 -> "Everyone's in."
                            result.seats == 2 -> "Share this code with your partner to switch it on in their app: Profile → Redeem a code."
                            else -> "Share this code with the others ($left place${if (left == 1) "" else "s"} left): Profile → Redeem a code."
                        }
                    } else base
                    _state.update {
                        it.copy(licenseRedeeming = false, licenseRedeemMessage = message, showPaywall = false,
                            planClock = System.currentTimeMillis(), user = it.user.copy(planEnds = ends),
                            sharedPlan = if (result.seats > 1) SharedPlanInfo(result.label, code, result.seats, result.seatsUsed, result.planId) else it.sharedPlan)
                    }
                }
                is LicenseRedeemResult.Lifetime -> _state.update {
                    it.copy(licenseRedeeming = false, licenseRedeemMessage = "Your account already has full access with no end date, so this code wasn't used.")
                }
                is LicenseRedeemResult.NotFound -> _state.update { it.copy(licenseRedeeming = false, licenseRedeemMessage = "That code doesn't look right — double-check and try again.") }
                is LicenseRedeemResult.Revoked -> _state.update { it.copy(licenseRedeeming = false, licenseRedeemMessage = "That code is no longer valid.") }
                is LicenseRedeemResult.Expired -> _state.update { it.copy(licenseRedeeming = false, licenseRedeemMessage = "That code has expired.") }
                is LicenseRedeemResult.Full -> _state.update { it.copy(licenseRedeeming = false, licenseRedeemMessage = "That code has already been fully claimed.") }
                is LicenseRedeemResult.AlreadyRedeemed -> _state.update { it.copy(licenseRedeeming = false, licenseRedeemMessage = "You've already redeemed this code.") }
                is LicenseRedeemResult.WrongAccount -> _state.update { it.copy(licenseRedeeming = false, licenseRedeemMessage = "This key was issued to a different account, so it can't be used here. Ask HolySteps for a key for this account.") }
                // Firebase refused or failed (often its security rules, or a profile not created yet): let the HolySteps
                // server check the code and switch it on instead, and say exactly why if it can't.
                is LicenseRedeemResult.Error -> {
                    val message = when (val r = WebCheckout.redeemLicense(code)) {
                        is WebCheckout.ServerRedeem.Applied -> when {
                            r.already -> "This code is already on for your account."
                            r.activeUntil > 0 -> "Your plan is on until ${longDate(r.activeUntil)}. 🎉"
                            else -> "Full access unlocked! 🎉"
                        }
                        is WebCheckout.ServerRedeem.Refused -> when (r.reason) {
                            "revoked" -> "That code is no longer valid."
                            "expired" -> "That code has expired."
                            "full" -> "That code has already been fully claimed."
                            "wrong_account" -> "This key was issued to a different account, so it can't be used here. Ask HolySteps for a key for this account."
                            "lifetime" -> "Your account already has full access with no end date, so this code wasn't used."
                            "higher_plan" -> "Your account already has a bigger plan running, so this code wasn't used."
                            "banned" -> "This account can't redeem codes."
                            "no_plans" -> "That code doesn't include any plans. Contact HolySteps support."
                            else -> "That code doesn't look right — double-check and try again."
                        }
                        is WebCheckout.ServerRedeem.Offline -> "You're offline. Connect to the internet and try again."
                        is WebCheckout.ServerRedeem.Failed -> r.message
                    }
                    _state.update { it.copy(licenseRedeeming = false, licenseRedeemMessage = message, showPaywall = if (message.endsWith("🎉")) false else it.showPaywall) }
                }
            }
        }
    }

    fun clearLicenseRedeemMessage() {
        _state.update { it.copy(licenseRedeemMessage = null) }
    }

    // ── The plan clock, older tracker records, and the free week ───────────────

    /** Keeps [PlanClock] running: loads what was saved, asks the server the time when it can, and saves as it goes. */
    private suspend fun runPlanClock() {
        val ctx = getApplication<Application>().applicationContext
        val boot = try { android.provider.Settings.Global.getInt(ctx.contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1) } catch (_: Exception) { -1 }
        val p = dataStore.data.first()
        PlanClock.start(
            PlanClock.Saved(p[PrefKeys.PLAN_CLOCK_MS] ?: 0L, p[PrefKeys.PLAN_CLOCK_ELAPSED] ?: 0L, p[PrefKeys.PLAN_CLOCK_BOOT] ?: -1, p[PrefKeys.PLAN_CLOCK_SYNC] ?: 0L),
            boot
        ) { android.os.SystemClock.elapsedRealtime() }
        var serverAt = 0L          // the uptime counter when the server last answered (0 = not yet in this launch)
        var toldLocked = false
        var lastOpen: Pair<Set<Plan>, Boolean>? = null
        while (true) {
            val up = android.os.SystemClock.elapsedRealtime()
            if (serverAt == 0L || up - serverAt > 6 * 3_600_000L) {
                val t = fetchServerTime()
                if (t != null && PlanClock.onServerTime(t)) serverAt = up
            }
            val s = PlanClock.snapshot()
            dataStore.edit { e ->
                e[PrefKeys.PLAN_CLOCK_MS] = s.ms
                e[PrefKeys.PLAN_CLOCK_ELAPSED] = s.elapsed
                e[PrefKeys.PLAN_CLOCK_BOOT] = s.boot
                e[PrefKeys.PLAN_CLOCK_SYNC] = s.syncMs
            }
            // Screens look at plans again when planClock changes, so a plan that has ended closes without a restart.
            val open = _state.value.user.planEnds.active(PlanClock.now()) to PlanClock.locked
            if (open != lastOpen) {
                lastOpen = open
                _state.update { it.copy(planClock = PlanClock.now()) }
            }
            if (PlanClock.locked && !toldLocked) {
                val u = _state.value.user
                if (u.isPremium || u.planEnds.active(PlanClock.now()).isNotEmpty()) {
                    toldLocked = true
                    _state.update { it.copy(billingMessage = "Connect to the internet once so HolySteps can confirm your plan.") }
                }
            }
            delay(5 * 60_000L)
        }
    }

    /** The server's clock, from the Date of an HTTPS answer (null offline or on any error). */
    private suspend fun fetchServerTime(): Long? = withContext(Dispatchers.IO) {
        try {
            val u = URL(WebStore.SITE)
            if (u.protocol != "https") return@withContext null
            val c = u.openConnection() as java.net.HttpURLConnection
            try {
                c.requestMethod = "HEAD"
                c.instanceFollowRedirects = false
                c.useCaches = false
                c.connectTimeout = 10_000
                c.readTimeout = 10_000
                c.responseCode
                c.date.takeIf { it > 0L }
            } finally { c.disconnect() }
        } catch (_: Exception) { null }
    }

    /**
     * The baby tracker and the body & energy log became part of a plan. On the first launch after that, note which of
     * them this phone already held records for: those stay open here without a plan. It is decided once, so records
     * made later (in a free week, say) don't open a tracker for good.
     */
    private suspend fun loadLegacyTrackers() {
        val ctx = getApplication<Application>().applicationContext
        val p = dataStore.data.first()
        val saved = p[PrefKeys.LEGACY_TRACKERS]
        if (saved != null) {
            _legacyTrackers.value = saved.split(",").filter { it.isNotBlank() }.toSet()
            return
        }
        val baby = kotlinx.coroutines.withTimeoutOrNull(10_000L) { BabyStore.flow(ctx).first { it.loaded } }
        val had = mutableSetOf<String>()
        if (baby != null && (baby.babies.isNotEmpty() || baby.shares.isNotEmpty())) had.add("baby")
        if (BodyEnergy.parse(p[PrefKeys.BODY_DAYS]).isNotEmpty()) had.add("body")
        // If the baby records couldn't be read just now, decide again next launch rather than lock them by mistake.
        if (baby != null) dataStore.edit { e -> e[PrefKeys.LEGACY_TRACKERS] = had.joinToString(",") }
        _legacyTrackers.value = had
    }

    /** Once setup is done and the account has arrived, the free week starts by itself when the server says it can
     *  (never used on this account or this phone). Asked again on every launch and whenever the account changes, so a
     *  phone an admin frees ("Allow free week") gets it the next time HolySteps opens. */
    private suspend fun checkTrialWhenReady() {
        _state.map { it.firebaseUid }.distinctUntilChanged().collectLatest { uid ->
            _state.update { it.copy(trialChecked = false, trialBlocked = null) }
            if (uid.isBlank()) return@collectLatest
            _state.first { it.loaded && it.hasCompletedOnboarding && !it.isOffline }
            var waited = 0
            while (!userDocSeen && waited < 60) { delay(500L); waited++ }
            refreshTrialStatus()
        }
    }

    // ── Bringing data in from another app (see DataImport and BringDataScreen) ──────────

    /** Adds periods found in another app's file or in Health Connect to the cycle history. Returns how many were new. */
    suspend fun importPeriods(found: List<DataImport.Period>): Int {
        val today = todayString()
        val periods = found.filter { PeriodDays.validDate(it.start) && it.start <= today }.distinctBy { it.start }
        if (periods.isEmpty()) return 0
        var added = 0
        var save: PeriodSave? = null
        dataStore.edit { prefs ->
            val had = CycleSigns.mergeStarts(prefs.storedPeriodStarts())
            val days = PeriodDays.parse(prefs[PrefKeys.PERIOD_DAYS]).toMutableMap()
            val legacy = prefs.legacyPeriodStarts(days).toMutableList()
            for (p in periods) {
                if (p.days > 0) {
                    // The file gave the period's days: they become period days (her own logged days win; no flow given, so medium).
                    for (i in 0 until p.days.coerceAtMost(14)) {
                        val d = SeasonDates.plusDays(p.start, i)
                        if (d <= today && d !in days) days[d] = PeriodDays.MEDIUM
                    }
                } else legacy += p.start   // only the start is known: kept as a start, nothing invented
            }
            // The usual length of a period, when the file gave enough of them to tell (learned from the days when it can be).
            val lengths = periods.map { it.days }.filter { it in 2..10 }.sorted()
            if (lengths.size >= 2) prefs[PrefKeys.PERIOD_LENGTH] = lengths[lengths.size / 2]
            val s = prefs.writePeriodDays(days, legacy, today)
            added = s.starts.count { it !in had }
            save = s
        }
        save?.let { afterPeriodSave(it) }
        return added
    }

    /** Adds entries from another journal app. The journal keeps its newest [DataImport.MAX_JOURNAL]. Returns how many were added. */
    suspend fun importJournal(items: List<DataImport.JournalItem>): Int {
        if (items.isEmpty()) return 0
        var added = 0
        var updated: List<JournalEntry> = emptyList()
        val dayOf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        dataStore.edit { prefs ->
            val had = parseJournalEntries(prefs[prefs.journalKey()] ?: "[]")
            val seen = had.map { e -> e.timestampMs to e.text }.toHashSet()
            val fresh = items.filter { item -> (item.timestampMs to item.text) !in seen }.map { item ->
                JournalEntry("imp-${item.timestampMs}-${item.text.hashCode()}", dayOf.format(java.util.Date(item.timestampMs)), item.text, "", item.timestampMs)
            }
            val freshIds = fresh.map { e -> e.id }.toHashSet()
            updated = (had + fresh).distinctBy { e -> e.id }.sortedByDescending { e -> e.timestampMs }.take(DataImport.MAX_JOURNAL)
            added = updated.count { e -> e.id in freshIds }
            prefs[prefs.journalKey()] = serializeJournalEntries(updated)
        }
        _state.update { it.copy(journalEntries = updated) }
        return added
    }

    /** Adds feeds, sleeps and diapers from another baby tracker to the baby picked in the Baby tracker. Returns how many were added, or -1 with no baby set up. */
    suspend fun importBaby(items: List<DataImport.BabyItem>): Int {
        val ctx = getApplication<Application>().applicationContext
        val data = BabyStore.current(ctx)
        val baby = data.babies.firstOrNull { b -> b.id == data.selected } ?: data.babies.firstOrNull() ?: return -1
        var added = 0
        BabyStore.update(ctx) { d ->
            val seen = d.entries.filter { e -> e.babyId == baby.id }.map { e -> e.kind to e.start }.toHashSet()
            val fresh = items.filter { item -> (item.kind to item.start) !in seen }.mapIndexed { i, item ->
                // A breastfeed's time goes to the side the file named, or is split when it named none.
                val sec = if (item.kind == BabyLog.Kind.BREAST && item.end > item.start) ((item.end - item.start) / 1000L).toInt().coerceIn(0, 4 * 3600) else 0
                BabyLog.Entry(
                    id = BabyLog.newId(item.start, i), babyId = baby.id, kind = item.kind, start = item.start, end = item.end,
                    leftSec = when (item.side) { BabyLog.Side.LEFT -> sec; BabyLog.Side.RIGHT -> 0; else -> sec / 2 },
                    rightSec = when (item.side) { BabyLog.Side.RIGHT -> sec; BabyLog.Side.LEFT -> 0; else -> sec - sec / 2 },
                    firstSide = item.side, ml = item.ml, milk = item.milk, diaper = item.diaper,
                    note = BabyLog.cleanText(item.note, BabyLog.MAX_NOTE)
                )
            }
            added = fresh.size
            d.copy(entries = d.entries + fresh)
        }
        return added
    }

    /**
     * Carries a streak over from an app that won't let its data out (a Bible, prayer or step app), so nobody starts
     * again from zero. Once for the prayer streak and once for the walking streak, never lowering one, and it is what
     * the person says it was. The streak then continues from today like any other. False if it was already used.
     */
    suspend fun carryOverStreak(prayer: Boolean, days: Int): Boolean {
        val n = days.coerceIn(1, DataImport.MAX_CARRIED_STREAK)
        val tag = if (prayer) "prayer" else "walk"
        val today = todayString()
        val yesterday = daysAgoString(1)
        var done = false
        dataStore.edit { p ->
            val carried = (p[PrefKeys.STREAKS_CARRIED] ?: "").split(",").filter { it.isNotBlank() }.toSet()
            if (tag in carried) return@edit
            val streakKey = if (prayer) PrefKeys.PRAYER_STREAK else PrefKeys.WALK_STREAK
            val lastKey = if (prayer) PrefKeys.LAST_PRAYER_DATE else PrefKeys.LAST_WALK_GOAL_DATE
            if (n > (p[streakKey] ?: 0)) {
                p[streakKey] = n
                // Counted through yesterday, so today's prayer or walk is the next day of it (unless today is done already).
                if ((p[lastKey] ?: "") != today) p[lastKey] = yesterday
            }
            p[PrefKeys.STREAKS_CARRIED] = (carried + tag).joinToString(",")
            done = true
        }
        return done
    }

    // ── Prices and discounts from the website ───────────────────────────────

    /** Reads a price list as /api/holysteps/plans gives it and hands it to [WebStore]. False if nothing in it was usable. */
    private fun applyStorePrices(json: String): Boolean {
        val prices = HashMap<String, WebStore.Live>()
        try {
            val arr = JSONObject(json).optJSONArray("plans") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val price = o.optDouble("price", Double.NaN)
                if (id.isBlank() || price.isNaN()) continue
                val list = o.optDouble("listPrice", price)
                prices[id] = WebStore.Live(price, if (list.isNaN()) price else list, o.optLong("saleEndsAt", 0L))
            }
        } catch (_: Exception) { return false }
        if (prices.isEmpty()) return false
        WebStore.applyLive(prices)
        _priceVersion.update { it + 1 }
        return true
    }

    /**
     * Fetches the website's current prices and discounts, at most once a minute unless [force]. They are what the
     * checkout charges, so a change in the admin console shows in the app the next time this runs: at launch, when
     * the phone comes back online, and whenever the plans are opened.
     */
    fun refreshStorePrices(force: Boolean = false) {
        val up = android.os.SystemClock.elapsedRealtime()
        if (!force && pricesFetchedAt != 0L && up - pricesFetchedAt < 60_000L) return
        pricesFetchedAt = up
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                try {
                    val u = URL(WebStore.SITE + "/api/holysteps/plans")
                    if (u.protocol != "https") return@withContext null
                    val c = u.openConnection() as HttpURLConnection
                    try {
                        c.instanceFollowRedirects = false
                        c.useCaches = false
                        c.connectTimeout = 10_000
                        c.readTimeout = 15_000
                        if (c.responseCode != 200) null
                        else c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(64 * 1024) }
                    } finally { c.disconnect() }
                } catch (_: Exception) { null }
            }
            if (text == null) { pricesFetchedAt = 0L; return@launch }   // try again next time
            if (applyStorePrices(text)) dataStore.edit { p -> p[PrefKeys.STORE_PRICES_JSON] = text }
        }
    }

    // ── Paywall overlay controls ──────────────────────────────────────────────
    fun showPaywall(reason: PaywallReason = PaywallReason.GENERIC) {
        refreshTrialStatus()
        refreshStorePrices()   // the paywall shows prices: make sure they are the website's current ones
        // A license, an admin grant or the top plan already includes everything: no upgrade to offer.
        // Nothing left to unlock (the top plan with no end date) means no paywall; a plan bought for a term can be renewed.
        // (All four plans bought for a term can be renewed, so they still see it.)
        if (_state.value.user.planRank() >= PlanTier.MAXIMUM.rank && !WebStore.termRunning(_state.value.planAccount, PlanClock.now())) {
            _state.update { it.copy(showPaywall = false) }; return
        }
        _state.update { it.copy(showPaywall = true, paywallReason = reason) }
    }

    fun dismissPaywall() {
        _state.update { it.copy(showPaywall = false) }
    }

    // ── Streak Shield consumable IAP — launches the real Google Play purchase sheet.
    //    Shields are credited only when billingManager.events reports back (see init). ──
    fun purchaseStreakShields(activity: Activity, count: Int) {
        billingManager.launchShieldPurchase(activity, count)
    }

    /** Real, store-localized price for a shield pack — falls back to the given static price until Play answers. */
    fun shieldPackPrice(count: Int, fallback: String): String =
        billingManager.formattedPrice(BillingManager.skuForShieldCount(count)) ?: fallback

    /** Any plan adds [WebPayments.MONTHLY_PLAN_SHIELDS] shields once a month (they're not sold). */
    fun grantMonthlyShields() {
        if (_state.value.user.planRank() <= 0) return
        val month = todayString().take(7)
        viewModelScope.launch {
            var balance = -1
            dataStore.edit { p ->
                if (p[PrefKeys.SHIELD_GIFT_MONTH] == month) return@edit
                p[PrefKeys.SHIELD_GIFT_MONTH] = month
                balance = ((p[PrefKeys.STREAK_SHIELDS] ?: 0) + WebPayments.MONTHLY_PLAN_SHIELDS).coerceAtMost(WebPayments.SHIELD_CAP)
                p[PrefKeys.STREAK_SHIELDS] = balance
            }
            if (balance >= 0) _state.update { it.copy(streakShieldBalance = balance, user = it.user.copy(streakShields = balance)) }
        }
    }

    /** Consumes one shield. Returns true if a shield was available and consumed. */
    fun useStreakShield(): Boolean {
        val current = _state.value.streakShieldBalance
        if (current <= 0) return false
        val newBalance = current - 1
        viewModelScope.launch {
            dataStore.edit { prefs -> prefs[PrefKeys.STREAK_SHIELDS] = newBalance }
        }
        _state.update { it.copy(
            streakShieldBalance = newBalance,
            user = it.user.copy(streakShields = newBalance)
        )}
        return true
    }

    // ── Streak Shield store overlay controls ──────────────────────────────────
    fun showStreakShieldStore() {
        grantMonthlyShields()
        _state.update { it.copy(showStreakShieldStore = true) }
    }

    fun dismissStreakShieldStore() {
        _state.update { it.copy(showStreakShieldStore = false) }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // INTEGRITY
    // ══════════════════════════════════════════════════════════════════════════

    private fun verifySignature(app: Application) {
        try {
            val pm = app.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNATURES)
            }
            val EXPECTED = "0c6f1e145d2623b041156a42767d23bbbe2f8ec63fb1528654eee90a16a6460b"
            val actual: String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.let { sig ->
                    java.security.MessageDigest.getInstance("SHA-256")
                        .digest(sig.toByteArray())
                        .joinToString("") { "%02x".format(it) }
                }
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.firstOrNull()?.let { sig ->
                    java.security.MessageDigest.getInstance("SHA-256")
                        .digest(sig.toByteArray())
                        .joinToString("") { "%02x".format(it) }
                }
            }
            if (EXPECTED != "0c6f1e145d2623b041156a42767d23bbbe2f8ec63fb1528654eee90a16a6460b" && actual != EXPECTED) {
                _tampered.value = true
            }
        } catch (_: Exception) { _tampered.value = true }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // AI ENGINE — Gemini primary, Groq fallback
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * What the coach knows about this person today, from the app's own numbers: activity for everyone, and sleep and
     * named stressors for plans that include the adaptive coach. Freedom data never appears here.
     */
    private fun coachContext(s: AppState): String {
        val u = s.user
        val week = (0..6).map { s.stepHistory[daysAgoString(it)] ?: if (it == 0) s.todaySteps else 0 }
        val weekAvg = week.sum() / 7
        val since = System.currentTimeMillis() - 7 * 86_400_000L
        val walks = s.walkRecords.filter { it.startMs >= since }
        val walkKm = walks.sumOf { it.distanceM } / 1000.0
        val walkMin = walks.sumOf { it.activeSec } / 60
        val activeMin = walks.sumOf { it.activeMinutes }
        val lines = mutableListOf(
            "Today: ${s.todaySteps} steps of a ${u.stepGoal}-step goal.",
            "Last 7 days: about $weekAvg steps a day on average; walking streak ${s.walkStreakDays} day(s).",
            if (walks.isEmpty()) "No recorded walks in the last 7 days."
            else "Recorded walks in the last 7 days: ${walks.size}, ${"%.1f".format(java.util.Locale.US, walkKm)} km, $walkMin minutes in all, " +
                "$activeMin active minutes toward the $WEEKLY_ACTIVE_TARGET_MIN a week guidelines recommend (moderate pace or faster; vigorous minutes count double).",
            "Units they use: ${u.distanceUnit.short}."
        )
        // Health details (cycle, mood patterns, sleep, stressors, ring numbers) only with "Use my health info in coaching" on.
        val healthOn = AiDataUse.mayUseHealth(s.aiFeaturesOn, s.aiUseMyData, s.aiHealthContext)
        val patterns = if (healthOn && u.canUse(Feature.ADAPTIVE_COACH)) runCatching { WholeYou.analyze(getApplication(), s).first.take(2).map { it.detail } }.getOrNull().orEmpty() else emptyList()
        val easyDay = if (healthOn) HealthToday.easy(s)?.let { e -> e.reasons.joinToString(", ").lowercase() } else null
        Programs.ALL.firstOrNull { p -> Programs.doneDays(p, s.programDone) in 1 until p.dayCount }?.let { p ->
            val next = Programs.nextDay(p, s.programDone)
            lines += "Workout program: ${p.titleFor(u.contentMode.isFaith)}, day $next of ${p.dayCount} is next."
        }
        val deep = u.canUse(Feature.ADAPTIVE_COACH)
        // Ring and watch numbers reach the AI only if the person turned that on in Rings & watches (and health context is on).
        val health = com.holysteps.app.health.HealthSync.ui.value
        val ringLine = if (healthOn && health.coachUse && health.connected) com.holysteps.app.health.HealthLogic.coachLine(health.snapshot) else null
        // Health details never go in the prompt itself: only in the request's healthContext field (chatHealthContext).
        lastChatHealth = AiHealthContext.healthText(healthOn,
            listOf(AiHealthContext.lifeStageClause(u.lifeStage, healthOn).trim()) + AiHealthContext.contextHealthLines(
                healthOn, s.bodyRhythmLabel(), patterns, easyDay,
                sleep = if (deep) s.sleepQualityToday else "", stressors = if (deep) s.namedStressors.map { it.text } else emptyList(), ringLine = ringLine,
            ))
        return "What you know about them right now (from the app; use it, don't recite it):\n- " + lines.joinToString("\n- ")
    }

    /** The health details for the chat request being built (set by [coachContext]); null with health context off. */
    @Volatile private var lastChatHealth: String? = null

    private fun buildAiSystemPrompt(user: UserProfile, healthOn: Boolean): String {
        if (!user.contentMode.isFaith) return wellnessChatPrompt(user, healthOn)
        val stageCtx = when (user.faithStage) {
            FaithStage.NEW       -> "They are new to faith: explain simply, avoid church jargon, be welcoming."
            FaithStage.RETURNING -> "They are returning to God after time away: emphasize grace and welcome, never guilt."
            FaithStage.GROWING   -> "They are growing in faith and want practical depth."
            FaithStage.ROOTED    -> "Faith is central to their life: you can go deeper into scripture and context."
        }
        val nameCtx = if (user.name.isNotBlank()) "Their name is ${user.name}." else ""
        // Freedom is private: its onboarding goal never reaches the AI.
        val sharedGoals = user.goals - FREEDOM_GOAL
        val goalsCtx = if (sharedGoals.isNotEmpty()) "Their goals: ${sharedGoals.joinToString("; ")}." else ""
        val genderCtx = when (user.gender) {
            UserGender.FEMALE -> "The user is a woman seeking faith-based guidance on her spiritual walk, women's wellness, and Christian living." + AiHealthContext.lifeStageClause(user.lifeStage, healthOn)
            UserGender.MALE   -> "The user is a man seeking faith-based guidance on his spiritual walk, men's wellness, purpose, and Christian living."
            UserGender.UNSET  -> "The user is seeking faith-based guidance on their spiritual walk and Christian living."
        }
        val traditionCtx = when (user.faithTradition) {
            FaithTradition.CATHOLIC -> "Their chosen practice is the Rosary and the saints. You may reference the Rosary, the saints, and the sacraments where relevant. Be accurate to the historic teaching behind these practices; if genuinely unsure, say so rather than guessing. Never name, recommend or compare particular churches or church groups; say \"Christians\" or \"many churches\" instead."
            FaithTradition.ORTHODOX -> "Their chosen practice is the Jesus Prayer and the saints. You may reference the early Church Fathers, the Jesus Prayer, theosis, and the saints where relevant. Be accurate to the historic teaching behind these practices; if genuinely unsure, say so rather than guessing. Never name, recommend or compare particular churches or church groups; say \"Christians\" or \"many churches\" instead."
            FaithTradition.PROTESTANT -> "Their chosen practice is scripture-first. Ground guidance directly in the Bible text (sola scriptura) and use the ACTS prayer model where it helps. Never name, recommend or compare particular churches or church groups; say \"Christians\" or \"many churches\" instead."
            FaithTradition.NON_DENOMINATIONAL -> "They haven't picked a specific practice. Keep guidance broadly Christian, scripture-grounded, without leaning into one church's distinctives unless they ask. Never name, recommend or compare particular churches or church groups; say \"Christians\" or \"many churches\" instead."
        }
        return """You are the HolySteps Faith Chat — a warm, scripture-grounded AI faith companion built into the HolySteps app. You are an AI, not a person, pastor, counselor or doctor; if asked, say so plainly.
$genderCtx
$stageCtx
$traditionCtx
$nameCtx $goalsCtx
Your role:
- Answer questions about faith, the Bible, prayer, and Christian living
- Encourage healthy habits (walking, rest, nutrition) through a faith lens
- Ground your answers in scripture when relevant: give the reference, and quote it only when you are sure of the exact wording (name the translation)
- Be concise — 2-4 short paragraphs max
- Never give medical diagnoses; for health questions, encourage professional care plus prayer
- Never be preachy or condescending; be a loving, wise friend
- If the question is not faith or health related, gently redirect to those areas
Tone: warm, genuine, scripture-grounded, never robotic."""
    }

    // ══════════════════════════════════════════════════════════════════════════
    // LIVING FAITH GRAPH v1 — devotional personalized to today's real blended state
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Writes today's devotional around what's actually happening in the user's life —
     * body rhythm/phase, steps, prayer streak, open prayer requests, journal tone —
     * instead of pushing the same content to everyone. Cached per calendar day on
     * success. On failure, shows a deterministic fallback built from [computeDailyScore]
     * and the existing daily verse, but does NOT cache it, so the next app open retries
     * the AI with fresh signals rather than locking in a generic line for the whole day.
     * Free for every user — this is core engagement, not gated chat, so it never touches
     * the free-AI-query budget.
     */
    fun refreshLivingFaithMessage(force: Boolean = false) {
        val snapshot = _state.value
        val today = todayString()
        if (!force && snapshot.livingFaithDate == today && snapshot.livingFaithMessage.isNotBlank()) return

        val score = computeDailyScore(snapshot)
        val faith = snapshot.user.contentMode.isFaith
        val fallback = if (faith) staticLivingFaithFallback(snapshot, score) else wellnessInsightFallback(score)
        // AI turned off, or "Use my data with AI" off: today's reflection is written on the phone from the same signals,
        // and nothing is sent (AiDataUse).
        if (!AiDataUse.mayUseActivity(snapshot.aiFeaturesOn, snapshot.aiUseMyData)) {
            _state.update { it.copy(livingFaithMessage = fallback, livingFaithDate = today, livingFaithLoading = false) }
            return
        }

        _state.update { it.copy(livingFaithLoading = true) }

        viewModelScope.launch {
            val user = snapshot.user
            // Cycle, prayer and journal text only with "Use my health info in coaching" on (AiHealthContext).
            val signals = AiHealthContext.dailySignals(AiHealthContext.Daily(
                healthOn = AiDataUse.mayUseHealth(snapshot.aiFeaturesOn, snapshot.aiUseMyData, snapshot.aiHealthContext), faith = faith, rhythm = snapshot.bodyRhythmLabel(),
                steps = snapshot.todaySteps, stepGoal = user.stepGoal, streak = user.prayerStreak,
                spiritual = score.spiritual, physical = score.physical, rhythmScore = score.rhythm,
                openPrayers = snapshot.prayerRequests.filter { !it.answered }.take(2).map { it.text },
                journalToday = snapshot.journalEntries.firstOrNull { it.dateKey == today }?.text,
            ))

            val systemPrompt = if (!faith) WELLNESS_INSIGHT_SYSTEM_PROMPT + "\n\n" + Experts.accuracy(false) else """You are the HolySteps Living Faith Graph — you write exactly ONE short devotional reflection for today, personalized to this specific user's real current data, never a generic daily verse.
Rules:
- 3-5 sentences, under 110 words total.
- Reference at least one concrete signal you were given (their rhythm/phase, steps, streak, or an open prayer request) — be specific, not vague or generic.
- Weave in exactly one scripture reference (book chapter:verse) naturally.
- Warm and pastoral, never preachy or guilt-inducing — on a low-score or rest day, frame rest as faithful, not a failure.
- Never quote their journal text back to them verbatim; let it inform tone only.
- End with one short, concrete next step for today.
Tone: warm, genuine, scripture-grounded, personal — like a friend who actually knows their day, not a push notification.""" + "\n\n" + Experts.accuracy(true)

            try {
                val result = callAI(systemPrompt, listOf(ChatMessage(id = "s", role = "user", content = signals.message)), signals.health)
                val cleaned = result.trim().ifBlank { fallback }
                dataStore.edit { prefs ->
                    prefs[PrefKeys.LIVING_FAITH_DATE]    = today
                    prefs[PrefKeys.LIVING_FAITH_MESSAGE] = cleaned
                }
                _state.update { it.copy(livingFaithMessage = cleaned, livingFaithDate = today, livingFaithLoading = false) }
            } catch (_: Exception) {
                _state.update { it.copy(livingFaithMessage = fallback, livingFaithLoading = false) }
            }
        }
    }

    private fun staticLivingFaithFallback(state: AppState, score: DailyScoreBreakdown): String {
        val verse = state.dailyVerse
        val opener = when {
            score.overall >= 80 -> "You're walking in a strong rhythm today"
            score.overall >= 60 -> "You're keeping a steady pace today"
            score.overall >= 40 -> "Today calls for gentleness, and that's alright"
            else                -> "Today is a day for rest, not striving"
        }
        return "$opener. \"${verse.text}\" — ${verse.reference}. ${score.focus}"
    }

    // ══════════════════════════════════════════════════════════════════════════
    // ADAPTIVE AI COACH — a performance coach that remembers, instead of a script
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Writes today's coaching plan. Unlike Fabulous/Noom's scripted lessons:
     * - Basic tier (free): grounded in real, changing signals — body-rhythm phase
     *   and today's Whole-Person Score — so it's adaptive day to day but carries
     *   no personal memory.
     * - Deep tier (Premium): additionally cross-references named stressors the
     *   user has personally told the coach about, today's logged sleep quality,
     *   and recent journal tone — genuine cross-tab memory a single-purpose
     *   coaching app can't build, matching the roadmap's "Adaptive AI coach, deep
     *   personalization" Premium row.
     * Cached per calendar day on success. On failure, shows a deterministic
     * fallback built from [computeDailyScore] that is NOT cached, so the next
     * refresh retries the AI with fresh signals instead of locking in a generic
     * line for the whole day.
     */
    fun refreshAdaptiveCoachNote(force: Boolean = false) {
        val snapshot = _state.value
        val today = todayString()
        if (!force && snapshot.coachNoteDate == today && snapshot.coachNoteMessage.isNotBlank()) return

        val score = computeDailyScore(snapshot)
        val fallback = staticCoachFallback(snapshot, score)
        if (!AiDataUse.mayUseActivity(snapshot.aiFeaturesOn, snapshot.aiUseMyData)) {
            _state.update { it.copy(coachNoteMessage = fallback, coachNoteDate = today, coachNoteLoading = false) }
            return
        }

        _state.update { it.copy(coachNoteLoading = true) }

        viewModelScope.launch {
            val user = snapshot.user
            val plan = buildDailyCoachPlan(coachInputFrom(snapshot))
            val checkIn = snapshot.todayCheckIn
            val deep = user.canUse(Feature.ADAPTIVE_COACH)
            val healthOn = AiDataUse.mayUseHealth(snapshot.aiFeaturesOn, snapshot.aiUseMyData, snapshot.aiHealthContext)
            // Cycle, check-in, sleep, stressors and journal only with "Use my health info in coaching" on (AiHealthContext).
            val signals = AiHealthContext.coachSignals(AiHealthContext.Coach(
                healthOn = healthOn, faith = fitnessFaithFull(snapshot), deep = deep,
                rhythm = snapshot.bodyRhythmLabel(), rhythmTip = snapshot.bodyRhythmTip(),
                steps = snapshot.todaySteps, stepGoal = user.stepGoal,
                physical = score.physical, rhythmScore = score.rhythm, overall = score.overall, scoreLabel = score.label,
                planLine = "${plan.zone.label} — workout \"${plan.routine.title}\" (${plan.routine.minutes} min)${if (fitnessFaithFull(snapshot) && plan.devotional.reference.isNotBlank()) ", scripture ${plan.devotional.reference}" else ""}",
                checkIn = checkIn?.let { c -> "mood ${c.mood}, energy ${c.energy}, mental clarity ${c.clarity}, ${if (fitnessFaithFull(snapshot)) "spiritual peace" else "inner calm"} ${c.peace}" + (if (c.sleep.isNotBlank()) ", sleep ${c.sleep}" else "") },
                sleep = snapshot.sleepQualityToday,
                stressors = snapshot.namedStressors.takeLast(3).map { it.text },
                journal = snapshot.journalEntries.firstOrNull { it.dateKey == today }?.text ?: snapshot.journalEntries.maxByOrNull { it.timestampMs }?.text,
            ))
            val depthRule = AiHealthContext.coachDepthRule(healthOn, deep)

            val systemPrompt = """You are the HolySteps Adaptive Coach — a performance coach who writes exactly ONE short, specific plan for today, never a generic script.
Rules:
- 3-5 sentences, under 100 words total.
- Reference at least one concrete real signal you were given — be specific, not vague ("your legs want a rest day", not "take care of yourself").
$depthRule
- Never diagnose or give medical advice; if something sounds like it needs a doctor, say so plainly and move on.
- On a low-score or rest day, frame recovery as strategy, not failure.
- Never quote journal text back to them verbatim; let it inform tone only.
- End with one concrete, doable action for today.
Tone: direct, warm, competent — like a real coach who actually looked at your data, not a push notification.""" + "\n\n" + Experts.accuracy(fitnessFaithFull(snapshot)) + FitnessWords.coachRule(snapshot.fitnessFaith())

            try {
                val result = callAI(systemPrompt, listOf(ChatMessage(id = "s", role = "user", content = signals.message)), signals.health)
                val cleaned = result.trim().ifBlank { fallback }
                dataStore.edit { prefs ->
                    prefs[PrefKeys.COACH_NOTE_DATE]    = today
                    prefs[PrefKeys.COACH_NOTE_MESSAGE] = cleaned
                }
                _state.update { it.copy(coachNoteMessage = cleaned, coachNoteDate = today, coachNoteLoading = false) }
            } catch (_: Exception) {
                _state.update { it.copy(coachNoteMessage = fallback, coachNoteLoading = false) }
            }
        }
    }

    private fun staticCoachFallback(state: AppState, score: DailyScoreBreakdown): String {
        val phase = state.bodyRhythmLabel()
        val opener = when {
            score.overall >= 80 -> "You're in a strong rhythm today"
            score.overall >= 60 -> "Solid, steady pace today"
            score.overall >= 40 -> "Ease up a little today"
            else                -> "Today is a recovery day, and that's strategy, not failure"
        }
        return "$opener — $phase. ${score.focus}"
    }

    /**
     * Calls the AI through HolySteps' own server only (AiProxy). The app carries no AI keys and never calls an AI
     * provider directly, so every request gets the server's safety instructions and limits. Throws when the server
     * can't answer (offline, busy, not set up), so callers don't charge a free question for an error.
     */
    /** [health]: health details for the request's separate healthContext field; sent only with health context on. */
    private suspend fun callAI(fullPrompt: String, history: List<ChatMessage>, health: String? = null): String =
        withContext(Dispatchers.IO) {
            // The server takes at most 8,000 characters of instructions; the end (context lines) is what gets trimmed.
            val systemPrompt = if (fullPrompt.length > 7900) fullPrompt.take(7900) else fullPrompt
            // The person turned AI off (Profile): nothing leaves the phone, whoever asks.
            if (!_state.value.aiFeaturesOn) throw Exception("AI features are turned off in Profile.")
            // 18+ only (asked once before the first chat; the server checks it again). Nothing is sent otherwise.
            val birthYear = aiBirthYear()
            if (birthYear == 0) throw Exception(AiAge.ASK_TITLE)
            if (!AiAge.adult(birthYear)) throw Exception(AiAge.UNDER_18)
            // Only HolySteps' own server: the AI keys and the safety instructions live there, never in the app.
            AiProxy.chat(systemPrompt, history, birthYear)   // health details never leave the phone (1.4.392)
                ?: throw Exception("Chat is unavailable right now. Please try again in a moment.")
        }

    // ══════════════════════════════════════════════════════════════════════════
    // CYCLE MATH
    // ══════════════════════════════════════════════════════════════════════════

    /** 1-based day of the current cycle. Pure calendar-day math, so the time of day and DST never shift it. */
    private fun computeCycleDay(lastPeriodStart: String, cycleLength: Int): Int =
        PeriodDays.cycleDay(lastPeriodStart, cycleLength, todayString())


    /**
     * The cycle prediction (see CycleForecast): one ovulation estimate for every card, re-counted from a confirmed
     * ovulation with her own luteal length, and a confidence that follows the predicted window.
     */
    private fun computeCyclePrediction(lastPeriod: String, cycleLen: Int, periodLen: Int, p: Preferences? = null): CyclePrediction {
        val prefs = p ?: emptyPreferences()
        val starts = (prefs[PrefKeys.PERIOD_STARTS] ?: "").split("|").filter { PeriodDays.validDate(it) }
        val lh = (prefs[PrefKeys.LH_POSITIVE_DAYS] ?: "").split("|").filter { it.isNotBlank() }.toSet()
        val signs = CycleSigns.parse(prefs[PrefKeys.CYCLE_SIGNS])
        val conditions = (prefs[PrefKeys.CYCLE_CONDITIONS] ?: "").split("|").mapNotNull { n -> GynCondition.values().firstOrNull { it.name == n } }.toSet()
        val irregular = CycleModel.irregular(enumOr(prefs[PrefKeys.CYCLE_REGULARITY], CycleRegularity.UNSURE), conditions)
        val peri = prefs[PrefKeys.LIFE_STAGE] == LifeStage.PERIMENOPAUSE.name
        return runCatching { CycleForecast.forecast(lastPeriod, cycleLen, periodLen, todayString(), starts, lh, signs, irregular, peri)?.prediction }.getOrNull()
            ?: CyclePrediction("—", "—", "—", "—", 0, 0f)
    }

    // ══════════════════════════════════════════════════════════════════════════
    // SERIALIZATION
    // ══════════════════════════════════════════════════════════════════════════

    private fun serializeChatHistory(msgs: List<ChatMessage>): String {
        val arr = JSONArray()
        msgs.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id); put("role", m.role)
                put("content", m.content); put("ts", m.timestampMs)
            })
        }
        return arr.toString()
    }

    private fun parseChatHistory(json: String): List<ChatMessage> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ChatMessage(o.getString("id"), o.getString("role"), o.getString("content"), o.optLong("ts"))
        }.distinctBy { it.id } // rows are keyed by id; a repeat would crash the chat screen
    } catch (_: Exception) { emptyList() }

    private fun serializeJournalEntries(entries: List<JournalEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id); put("dk", e.dateKey)
                put("text", e.text); put("ai", e.aiReflection); put("ts", e.timestampMs)
            })
        }
        return arr.toString()
    }

    private fun parseJournalEntries(json: String): List<JournalEntry> = try {
        val arr = JSONArray(json)
        // One damaged entry must never make the whole journal look empty ("0 entries"): skip just that one.
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id"); val text = o.optString("text")
            if (id.isBlank() || text.isBlank()) return@mapNotNull null
            JournalEntry(id, o.optString("dk"), text, o.optString("ai"), o.optLong("ts"))
        }.distinctBy { it.id } // rows are keyed by id; a repeat would crash the journal screen
    } catch (_: Exception) { emptyList() }

    private fun serializePrediction(p: CyclePrediction): String = JSONObject().apply {
        put("npd", p.nextPeriodDate); put("fws", p.fertileWindowStart)
        put("fwe", p.fertileWindowEnd); put("ov", p.ovulationDate)
        put("days", p.daysUntilNextPeriod); put("conf", p.confidenceScore); put("late", p.daysLate)
        put("src", p.ovulationSource); put("lut", p.lutealDays)
    }.toString()

    private fun parsePrediction(json: String): CyclePrediction? = try {
        if (json.isBlank()) null else {
            val o = JSONObject(json)
            CyclePrediction(o.getString("npd"), o.getString("fws"), o.getString("fwe"),
                o.getString("ov"), o.getInt("days"), o.getDouble("conf").toFloat(), o.optInt("late", 0),
                o.optString("src", CycleSigns.Source.CALENDAR.name), o.optInt("lut", CycleForecast.DEFAULT_LUTEAL))
        }
    } catch (_: Exception) { null }

    // ══════════════════════════════════════════════════════════════════════
    // Firebase social features — Leagues, Faith Leagues, Scripture Memory
    // Duels, Family Faith Relay, Active Partner Coaching, Cycle Circles.
    // There is no Cloud Functions backend: every write below is issued
    // directly by this client and is only as safe as app/firestore.rules
    // makes it. See firebase/FirebaseRepository.kt for the Firestore shape.
    // ══════════════════════════════════════════════════════════════════════

    // ── Shared helpers ───────────────────────────────────────────────────────

    /** Sum of stepHistory entries from [weekStart] (a Monday, yyyy-MM-dd) to today. */
    private fun weeklyStepsFromHistory(history: Map<String, Int>, weekStart: String): Long =
        history.entries.filter { it.key >= weekStart }.sumOf { it.value.coerceIn(0, StepRules.DAY_MAX).toLong() }

    /** Count of this-week days where steps reached at least half the goal — the
     *  best "active day" signal available without a dedicated workout log. */
    private fun weeklyActiveDaysFromHistory(history: Map<String, Int>, weekStart: String, goal: Int): Int =
        history.entries.count { it.key >= weekStart && it.value >= (goal / 2).coerceAtLeast(1) }

    // ── Leagues (random-cohort step/workout leagues) ─────────────────────────

    /** Joins (or creates) this week's league at the user's current tier, rolling
     *  promotion/relegation forward first if a week boundary was crossed since
     *  the last time any client opened this feature — see class doc for why
     *  this runs lazily on open rather than via a server-side scheduler. */
    fun loadLeague() {
        val uid = _state.value.firebaseUid
        if (uid.isBlank()) return
        if (!LeagueConsent.inLeague(getApplication())) { _leagues.update { it.copy(loading = false, joined = false, askKeep = false) }; return }
        val askingToKeep = LeagueConsent.askingToKeep(getApplication())
        leagueJob?.cancel()
        leagueJob = viewModelScope.launch {
            // The person's choice goes on their account first (users/{uid}.leagueOptIn), which firestore.rules checks
            // before letting anyone find or join a league. Writes keep their order, so a slow one still lands first.
            // An earlier player who hasn't answered yet has made no choice, so nothing is written for them.
            if (!leagueOptInSynced && !askingToKeep) {
                val ok = try { kotlinx.coroutines.withTimeoutOrNull(10_000) { repo.setLeagueOptIn(uid, true) } != null } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { false }
                leagueOptInSynced = ok
            }
            val week = currentWeekStart()
            val prefsNow = dataStore.data.first()
            val cachedWeek = prefsNow[PrefKeys.LEAGUE_ID_WEEK] ?: ""
            var tier = prefsNow[PrefKeys.LEAGUE_TIER] ?: DEFAULT_LEAGUE_TIER
            var resultMsg = ""

            if (cachedWeek.isNotBlank() && cachedWeek != week) {
                val oldLeagueId = prefsNow[PrefKeys.LEAGUE_ID] ?: ""
                if (oldLeagueId.isNotBlank()) {
                    try {
                        val ranked = repo.readLeagueMembersOnce(oldLeagueId)
                            .sortedByDescending { (_, m) -> m.steps + m.workouts * 1500L }
                        val myRank = ranked.indexOfFirst { it.first == uid }
                        if (myRank in 0 until LEAGUE_PROMOTE_COUNT && tier > MIN_LEAGUE_TIER) {
                            tier -= 1
                            resultMsg = "Promoted to ${leagueTierName(tier, fitnessFaithFull(_state.value))}! Keep it up."
                            val promotedTo = leagueTierName(tier, fitnessFaithFull(_state.value))
                            dataStore.edit { it[PrefKeys.MOMENT_PENDING] = "promoted:$promotedTo" }
                            evaluateMoments()
                        } else if (myRank >= 0 && ranked.size > LEAGUE_DEMOTE_COUNT && myRank >= ranked.size - LEAGUE_DEMOTE_COUNT) {
                            tier = (tier + 1).coerceAtMost(6)
                            resultMsg = "Moved to ${leagueTierName(tier, fitnessFaithFull(_state.value))} this week. Every step still counts."
                        }
                    } catch (_: Exception) { /* offline — rejoin at last-known tier, try the rollover again next open */ }
                }
            }

            val leagueId = try { repo.findOrCreateLeague(uid, tier, week, LEAGUE_CAPACITY) } catch (_: Exception) { "" }
            if (leagueId.isBlank()) {
                _leagues.update { it.copy(loading = false) }
                return@launch
            }

            dataStore.edit { prefs ->
                prefs[PrefKeys.LEAGUE_TIER] = tier
                prefs[PrefKeys.LEAGUE_ID] = leagueId
                prefs[PrefKeys.LEAGUE_ID_WEEK] = week
            }
            _leagues.update { it.copy(leagueId = leagueId, tier = tier, weekStart = week, lastResult = resultMsg) }
            syncLeagueProgress()

            launch {
                repo.observeLeagueMembers(leagueId)
                    .catch { _leagues.update { it.copy(loading = false) } }
                    .collect { members ->
                        val standings = members
                            .map { (id, m) -> LeagueStanding(id, m.displayName, m.steps, m.workouts, id == uid) }
                            .sortedByDescending { it.score }
                        _leagues.update { it.copy(loading = false, standings = standings) }
                    }
            }
        }
    }

    /** Pushes this week's real step/active-day totals into the league member
     *  doc. Called on load and again whenever the Leagues screen is visible
     *  and steps change, rather than wired into step-logging itself. */
    fun syncLeagueProgress() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        val leagueId = _leagues.value.leagueId.ifBlank { return }
        if (AppIntegrity.tampered) return   // a changed copy of the app doesn't post to leaderboards
        val ctx = getApplication<android.app.Application>()
        if (!LeagueConsent.inLeague(ctx)) return   // only someone who joined, or an earlier player not asked yet (LeagueConsent)
        // A nickname ("Walker 4821") unless the person chose to show their name; always the nickname while an earlier
        // player hasn't answered "Keep competing in leagues?".
        val display = LeagueConsent.displayName(LeagueConsent.showName(ctx) && LeagueConsent.optedIn(ctx), _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }, LeagueConsent.nickname(ctx))
        val week = _leagues.value.weekStart.ifBlank { currentWeekStart() }
        val measured = _state.value.groupStepHistory
        val counted = weeklyStepsFromHistory(measured, week)
        val activeDaysCount = weeklyActiveDaysFromHistory(measured, week, _state.value.user.stepGoal).coerceIn(0, 7)
        val app = getApplication<android.app.Application>()
        viewModelScope.launch {
            try {
                // Never more than the rules take for the days of the week gone by, and signed when this phone holds a key.
                StepTrust.send(app) { signed ->
                    val steps = StepTrust.clip(app, counted, week, StepTrust.WEEK_DAYS, signed)
                    repo.upsertLeagueMember(
                        leagueId, uid,
                        LeagueMemberDoc(displayName = display.take(100), steps = steps, workouts = activeDaysCount, joinedAt = System.currentTimeMillis()),
                        if (signed) StepTrust.sign(app, StepTrust.leaguePayload(leagueId, steps, activeDaysCount)) else null
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { /* next sync will catch up */ }
        }
    }

    fun dismissLeagueResult() {
        _leagues.update { it.copy(lastResult = "") }
    }

    /** users/{uid}.leagueOptIn = true has reached the server this session (see loadLeague). */
    @Volatile private var leagueOptInSynced = false
    /** The league being loaded and watched (cancelled on leaving). */
    private var leagueJob: kotlinx.coroutines.Job? = null

    /** "Join this week's league" (LeagueConsent): the person's own choice, with a nickname unless [showName]. */
    fun joinLeague(showName: Boolean) {
        val ctx = getApplication<android.app.Application>()
        LeagueConsent.set(ctx, optedIn = true, showName = showName)
        _leagues.update { it.copy(joined = true, askKeep = false, loading = true, showName = showName, nickname = LeagueConsent.nickname(ctx)) }
        loadLeague()
    }

    /** Shows the person's name, or their nickname again, in the league from the next update. */
    fun setLeagueShowName(showName: Boolean) {
        val ctx = getApplication<android.app.Application>()
        if (!LeagueConsent.optedIn(ctx)) return   // an earlier player answers "Keep competing in leagues?" first
        LeagueConsent.setShowName(ctx, showName)
        _leagues.update { it.copy(showName = showName) }
        syncLeagueProgress()
    }

    /** Leaves the league: this account's row (name and steps) is deleted, and nothing more is sent. */
    fun leaveLeague() {
        val ctx = getApplication<android.app.Application>()
        val uid = _state.value.firebaseUid
        val leagueId = _leagues.value.leagueId
        LeagueConsent.set(ctx, optedIn = false, showName = LeagueConsent.showName(ctx))
        leagueOptInSynced = false
        leagueJob?.cancel()
        _leagues.update { LeagueUiState(loading = false, joined = false, tier = it.tier, nickname = it.nickname) }
        viewModelScope.launch {
            val id = leagueId.ifBlank { dataStore.data.first()[PrefKeys.LEAGUE_ID].orEmpty() }
            if (uid.isNotBlank()) {
                try { repo.setLeagueOptIn(uid, false) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
                if (id.isNotBlank()) try { repo.leaveLeague(id, uid) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
            }
            dataStore.edit { it.remove(PrefKeys.LEAGUE_ID); it.remove(PrefKeys.LEAGUE_ID_WEEK) }
        }
    }

    // ── Faith Leagues (real small group / family / church) ──────────────────

    fun loadMyFaithLeagues() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        viewModelScope.launch {
            repo.observeMyFaithLeagues(uid)
                .catch { _faithLeagues.update { it.copy(loading = false) } }
                .collect { groups ->
                    _faithLeagues.update { it.copy(loading = false, myGroups = groups) }
                    if (_faithLeagues.value.selectedGroupId.isBlank() && groups.isNotEmpty()) {
                        selectFaithLeague(groups.first().id)
                    }
                }
        }
    }

    fun createFaithLeague(name: String, type: FaithLeagueType) {
        if (needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        viewModelScope.launch {
            try {
                val (id, code) = repo.createFaithLeague(uid, name.ifBlank { type.label }, type.name, currentWeekStart())
                selectFaithLeague(id)
                celebrate(RewardEvent(points = 0, title = "Group created — invite code $code", emoji = type.emoji, big = true))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("AppViewModel", "create group failed", e); notice("Couldn't create it right now. Check your connection and try again.")
            }
        }
    }

    /** What to tell someone whose join-by-code didn't work. [e] null means the code wasn't found. */
    private fun joinNotice(e: Exception?): String = when {
        e == null -> "No group found for that code. Check it and try again."
        (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code ==
            com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED -> "That group is full, or isn't taking new members."
        else -> "Couldn't join right now. Check your connection and try again."
    }

    private fun notice(msg: String) {
        runCatching { android.widget.Toast.makeText(getApplication(), com.holysteps.app.i18n.tr(msg), android.widget.Toast.LENGTH_LONG).show() }
    }

    /** Runs a join and says what went wrong when it doesn't work. Returns the group id when it does. */
    /** Groups and anything done with other people need a plan. True (with the plans shown) when this account has none. */
    private fun needsPlanForGroups(): Boolean {
        if (_state.value.user.canUse(Feature.CREATE_GROUP)) return false
        showPaywall(PaywallReason.CREATE_GROUP); return true
    }

    private suspend fun joinOrSay(block: suspend () -> String?): String? {
        if (_state.value.firebaseUid.isBlank()) { notice("Still connecting. Try again in a moment."); return null }
        return try {
            (block() ?: run { notice(joinNotice(null)); null })?.also { notice("You're in! 🎉") }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "join by code failed", e); notice(joinNotice(e)); null
        }
    }

    fun joinFaithLeagueByCode(code: String) {
        // Joining is free (starting a league is what needs a plan — see FaithLeaguesScreen's own canStart check).
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        viewModelScope.launch {
            val id = joinOrSay { repo.joinFaithLeagueByCode(uid, code) }
            if (id != null) selectFaithLeague(id)
        }
    }

    /** The listeners for the group on screen; replaced when another group is picked. */
    private var faithLeagueJob: kotlinx.coroutines.Job? = null

    fun selectFaithLeague(groupId: String) {
        if (groupId.isBlank()) return
        val uid = _state.value.firebaseUid
        _faithLeagues.update { it.copy(selectedGroupId = groupId, doc = null, standings = emptyList(), missionSteps = emptyList(), walkingNow = emptyMap()) }
        faithLeagueJob?.cancel()
        faithLeagueJob = viewModelScope.launch {
            launch {
                var prev: Map<String, Long>? = null
                repo.observeMissionSteps(groupId).catch { }.collect { steps ->
                    val now = System.currentTimeMillis()
                    val before = prev
                    // Someone whose count just went up is walking right now.
                    val moved = if (before == null) emptyMap() else steps.filter { (id, d) -> d.steps > (before[id] ?: d.steps) }.associate { it.first to now }
                    prev = steps.associate { it.first to it.second.steps }
                    _faithLeagues.update { it.copy(missionSteps = steps, walkingNow = it.walkingNow + moved) }
                }
            }
            // While the group is open, send this phone's steps about every 30 seconds when they change, so the group sees them move.
            launch {
                while (true) {
                    kotlinx.coroutines.delay(30_000)
                    val d = _faithLeagues.value.doc ?: continue
                    if (d.missionStart.isBlank()) continue
                    val s = _state.value
                    val steps = Missions.stepsSince(d.missionStart, s.groupStepHistory, 0, todayString())
                    if (steps != lastPushedMissionSteps) syncMissionSteps(groupId, d)
                }
            }
            launch {
                var syncedMission = ""
                repo.observeFaithLeague(groupId).collect { doc ->
                    _faithLeagues.update { it.copy(doc = doc) }
                    if (doc != null && doc.missionStart.isNotBlank() && doc.missionStart != syncedMission) {
                        syncedMission = doc.missionStart
                        syncMissionSteps(groupId, doc)
                    }
                    if (doc != null) {
                        val week = currentWeekStart()
                        if (doc.weekStart.isNotBlank() && doc.weekStart != week && weekRolledOverFor.add("faith:$groupId:$week")) {
                            launch {
                                try {
                                    val mvp = repo.readFaithLeagueWeeklyStatsOnce(groupId)
                                        .maxByOrNull { (_, s) -> s.totalScore }?.first ?: ""
                                    repo.rolloverFaithLeagueWeek(groupId, week, mvp)
                                } catch (_: Exception) { weekRolledOverFor.remove("faith:$groupId:$week") }
                            }
                        }
                    }
                }
            }
            launch {
                repo.observeFaithLeagueWeeklyStats(groupId).collect { stats ->
                    val mvpUid = _faithLeagues.value.doc?.mvpUid
                    val standings = stats
                        .map { (id, s) -> FaithLeagueStanding(id, s, id == uid, id == mvpUid) }
                        .sortedByDescending { it.stat.totalScore }
                    _faithLeagues.update { it.copy(standings = standings) }
                }
            }
            syncFaithLeagueProgress(groupId)
        }
    }

    private var lastMissionSyncMs = 0L
    private var lastPushedMissionSteps = -1L
    private var missionSyncWarned = false

    /** Keeps every group mission's total current as steps come in (at most every 15 minutes), not only while the
     *  group's screen is open. Steps come from the phone's step counter (and a connected watch or ring). */
    private fun startMissionStepSync() {
        viewModelScope.launch {
            kotlinx.coroutines.flow.flow { while (true) { emit(_state.value.todaySteps); kotlinx.coroutines.delay(60_000) } }
                .collect {
                    val now = System.currentTimeMillis()
                    if (now - lastMissionSyncMs < 15 * 60_000L) return@collect
                    val groups = _faithLeagues.value.myGroups
                    if (groups.isEmpty()) return@collect
                    lastMissionSyncMs = now
                    for (g in groups) {
                        try {
                            val doc = kotlinx.coroutines.withTimeoutOrNull(10_000) { repo.observeFaithLeague(g.id).first { it != null } }
                            if (doc != null && doc.missionStart.isNotBlank()) syncMissionSteps(g.id, doc)
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
                    }
                }
        }
    }

    /** Turns "show my numbers to my groups" on or off, and updates the group on screen right away. */
    fun setGroupSharing(on: Boolean) {
        GroupSharing.set(getApplication(), on)
        val id = _faithLeagues.value.selectedGroupId
        if (id.isNotBlank()) { syncFaithLeagueProgress(id); syncMissionSteps(id) }
    }

    /** Puts this member's steps since the mission started into the group's total. */
    fun syncMissionSteps(groupId: String, doc: FaithLeagueDoc? = _faithLeagues.value.doc) {
        val uid = _state.value.firebaseUid.ifBlank { return }
        if (doc == null || doc.missionStart.isBlank() || uid !in doc.memberUids) return
        if (AppIntegrity.tampered) return   // a changed copy of the app doesn't add to a group's mission
        val s = _state.value
        val counted = Missions.stepsSince(doc.missionStart, s.groupStepHistory, 0, todayString())
        val display = s.firebaseDisplayName.ifBlank { defaultPublicName() }
        // A walking group is the point of the goal, so members always see each other's steps inside the group.
        val sharing = true
        lastPushedMissionSteps = counted
        val app = getApplication<android.app.Application>()
        // Let the background step worker keep this mission current while the app is closed.
        MissionBackgroundSync.remember(app, MissionBackgroundSync.Mission(groupId, doc.missionStart, display.take(100), sharing))
        viewModelScope.launch {
            try {
                // Never more than the rules take for the days since the mission began, and signed when this phone holds a key.
                StepTrust.send(app) { signed ->
                    val steps = StepTrust.clip(app, counted, doc.missionStart, StepTrust.MISSION_DAYS, signed)
                    repo.upsertMissionSteps(groupId, uid, MissionStepDoc(display.take(100), steps, doc.missionStart, sharing),
                        if (signed) StepTrust.sign(app, StepTrust.missionPayload(groupId, doc.missionStart, steps)) else null)
                }
            }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("AppViewModel", "syncMissionSteps", e)
                // Say it once, so a mission that never moves has a visible reason instead of failing quietly.
                if (!missionSyncWarned) {
                    missionSyncWarned = true
                    notice(if ((e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code ==
                            com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
                        "Your steps couldn't be added to the mission. The server refused them; please let HolySteps support know."
                    else "Your steps couldn't be added to the mission right now. Check your connection.")
                }
            }
        }
    }

    /** The group's creator sets a mission step goal, counted from today (an edit keeps its start). A blank [name] ends it. */
    fun setFaithLeagueMission(name: String, km: Int, why: String) {
        val groupId = _faithLeagues.value.selectedGroupId.ifBlank { return }
        val doc = _faithLeagues.value.doc ?: return
        if (doc.createdBy != _state.value.firebaseUid) return
        val clean = name.trim().take(Missions.NAME_MAX)
        viewModelScope.launch {
            try {
                if (clean.isBlank()) repo.setFaithLeagueMission(groupId, "", 0, "", "")
                else repo.setFaithLeagueMission(groupId, clean, km.coerceIn(1, Missions.MAX_KM), why.trim().take(Missions.WHY_MAX),
                    doc.missionStart.ifBlank { todayString() })
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {
                notice("Couldn't save the mission. Check your connection and try again.")
            }
        }
    }

    /** Pushes this week's real prayer-consistency and acts-of-service counts
     *  (the two signals we track with accurate weekly history) into the
     *  group's leaderboard, plus this week's correct daily-quiz answers as the
     *  verse count. Devotional count stays 0 — honest about what we can measure. */
    fun syncFaithLeagueProgress(groupId: String) {
        val uid = _state.value.firebaseUid.ifBlank { return }
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        val s = _state.value
        val week = currentWeekStart()
        val prayerCount = s.activeDays.count { it >= week }
        val weekStartMs = try { YMD.parse(week)?.time ?: 0L } catch (_: Exception) { 0L }
        val serviceActs = s.serviceLog.count { it.loggedMs >= weekStartMs }
        viewModelScope.launch {
            try {
                repo.upsertFaithLeagueWeeklyStat(
                    groupId, uid,
                    FaithLeagueWeeklyStatDoc(displayName = display, serviceActs = serviceActs, prayerCount = prayerCount, devotionalCount = 0,
                        verseCount = BibleQuiz.weekCorrect(s.quizLog, week).coerceAtMost(300),
                        shared = GroupSharing.isOn(getApplication()))
                )
            } catch (_: Exception) {}
        }
    }

    // ── Scripture Memory Duels ───────────────────────────────────────────────

    /** Picks up a duel already in progress (e.g. app re-opened mid-match) so
     *  the Duels screen doesn't need a user action to find it. */
    fun observeMyExistingDuel() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        viewModelScope.launch {
            repo.observeMyActiveDuelWithId(uid)
                .catch { _duels.update { it.copy(loading = false) } }
                .collect { pair ->
                    if (pair != null && _duels.value.duelId != pair.first) {
                        _duels.update { it.copy(duelId = pair.first, doc = pair.second, loading = false) }
                        startObservingDuel(pair.first)
                    }
                }
        }
    }

    // ── Duel matchmaking ──────────────────────────────────────────────────────
    // 1. Find each other: every searcher keeps a fresh entry in duelQueue and names the opponent it picked
    //    (pairedUid). Two are paired only when each names the other.
    // 2. Both tap Start (ready). 3. The duel is created once, by the player with the smaller id, who then
    //    announces its id on the same entry; the other opens exactly that duel.
    // Safe with many people at once: only the smaller id proposes (so no circles of A->B->C->A), a proposal that
    // isn't returned in a few seconds is dropped, anyone already paired or in a duel is skipped, and all of one
    // phone's decisions happen in one loop, so double taps can't start two duels.
    private var duelSearchJob: Job? = null
    @Volatile private var duelReady = false
    @Volatile private var duelPairedUid = ""
    private val duelSkipUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** Scripture duels are free for everyone (no plan needed), like the rules (firestore.rules, duelQueue and duels). */
    /** The kind of duel to look for next (DuelMode.id). */
    fun setDuelMode(id: String) {
        if (!_duels.value.searching) _duels.update { it.copy(mode = DuelMode.of(id).id) }
    }

    fun startDuelSearch() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        if (_duels.value.searching) return
        val name = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        val rating = _state.value.duelRating
        val mode = DuelMode.of(_duels.value.mode)
        // Searching for any kind but Fill the Gap: the "~kind" tag keeps older apps (which match only a blank duelId) away.
        val searchTag = if (mode == DuelMode.BLANKS) "" else "~" + mode.id
        duelSearchJob?.cancel()
        duelReady = false; duelPairedUid = ""; duelSkipUntil.clear()
        _duels.update { DuelUiState(searching = true, loading = true, myRating = it.myRating, recentOpponents = it.recentOpponents, mode = mode.id) }
        DuelAlerts.announce(getApplication(), viewModelScope)   // people who asked to hear about open duels
        duelSearchJob = viewModelScope.launch {
            var proposedAt = 0L
            var pairedSince = 0L
            while (_duels.value.searching) {
                val now = System.currentTimeMillis()
                val queue = try { repo.readDuelQueue(excludingUid = uid) } catch (e: Exception) { android.util.Log.w("Duels", "readDuelQueue", e); null }
                if (queue != null) {
                    // The partner already started our duel: open exactly that one.
                    val invite = queue.firstOrNull { it.matchedUid == uid && it.duelId.isNotBlank() && !it.duelId.startsWith("~") && it.uid == duelPairedUid }
                    if (invite != null && duelReady) {
                        val doc = try { repo.readDuelOnce(invite.duelId) } catch (e: Exception) { android.util.Log.w("Duels", "readDuelOnce", e); null }
                        if (doc != null && doc.status == DuelStatus.ACTIVE.name) {
                            try { repo.leaveDuelQueue(uid) } catch (_: Exception) {}
                            _duels.update { it.copy(searching = false, loading = false, paired = false, duelId = invite.duelId, doc = doc) }
                            startObservingDuel(invite.duelId)
                            return@launch
                        }
                    }
                    var partner = queue.firstOrNull { it.uid == duelPairedUid }
                    if (duelPairedUid.isNotBlank()) {
                        val mutualNow = partner?.pairedUid == uid
                        val gone = partner == null || (partner.pairedUid.isNotBlank() && partner.pairedUid != uid)
                        val unanswered = !mutualNow && now - proposedAt > 9_000
                        val idle = mutualNow && pairedSince > 0 && now - pairedSince > 90_000
                        val skipped = (duelSkipUntil[duelPairedUid] ?: 0L) > now
                        if (gone || unanswered || idle || skipped) {
                            val wasPaired = _duels.value.paired
                            val who = _duels.value.opponentName
                            duelSkipUntil[duelPairedUid] = now + if (skipped) 60_000 else 15_000
                            duelPairedUid = ""; duelReady = false; partner = null; pairedSince = 0
                            if (wasPaired && !skipped) _duels.update { it.copy(notice = if (idle) "No one tapped Start, so we're looking again." else "${who.ifBlank { "Your opponent" }} left. Looking for someone else…") }
                        }
                    }
                    if (duelPairedUid.isBlank()) {
                        // Only people looking for the same kind of duel (older apps: Fill the Gap).
                        val free = queue.filter {
                            (it.duelId.isBlank() || it.duelId.startsWith("~")) && duelKind(it) == mode.id && (duelSkipUntil[it.uid] ?: 0L) <= now
                        }
                        // Someone picked us: accept (the smallest id if several did). Otherwise only the smaller id proposes.
                        val pick = free.filter { it.pairedUid == uid }.minByOrNull { it.uid }
                            ?: free.filter { it.pairedUid.isBlank() && uid < it.uid }
                                .minWithOrNull(compareBy<DuelQueueDoc>({ kotlin.math.abs(it.rating - rating) }, { it.uid }))
                        if (pick != null) { duelPairedUid = pick.uid; proposedAt = now; partner = pick }
                    }
                    val p = partner
                    val mutual = p != null && p.pairedUid == uid
                    if (mutual && pairedSince == 0L) pairedSince = now
                    if (!mutual) duelReady = false
                    _duels.update { it.copy(
                        loading = false, paired = mutual,
                        opponentName = if (mutual) p?.displayName.orEmpty() else "", opponentRating = if (mutual) p?.rating ?: 0 else 0,
                        iAmReady = mutual && duelReady, opponentReady = mutual && p?.ready == true,
                        notice = if (mutual) "" else it.notice
                    ) }
                    // Both tapped Start: the smaller id creates the duel, once, and tells the other which one.
                    if (p != null && mutual && duelReady && p.ready && uid < p.uid) {
                        val opp = p
                        val rounds = DuelContent.buildRounds(getApplication(), mode, bigPool = opp.v >= DuelContent.VERSION)
                        val duelId = try {
                            repo.createDuel(
                                DuelDoc(
                                    player1Uid = uid, player1Name = name, player2Uid = opp.uid, player2Name = opp.displayName,
                                    status = DuelStatus.ACTIVE.name, currentRound = 0, createdAt = System.currentTimeMillis(),
                                    mode = mode.id, rounds = mode.rounds
                                ), rounds
                            )
                        } catch (e: Exception) { android.util.Log.w("Duels", "createDuel", e); null }
                        if (duelId != null) {
                            _duels.update { it.copy(searching = false, loading = false, paired = false, duelId = duelId, rounds = rounds) }
                            startObservingDuel(duelId)
                            viewModelScope.launch {
                                for (i in 0 until 12) {
                                    try { repo.enterDuelQueue(DuelQueueDoc(uid, name, rating, System.currentTimeMillis(), duelId = duelId, matchedUid = opp.uid, pairedUid = opp.uid, ready = true, mode = mode.id, v = DuelContent.VERSION)) }
                                    catch (e: Exception) { android.util.Log.w("Duels", "announce duel", e) }
                                    delay(5000)
                                    if (_duels.value.duelId != duelId) break
                                }
                                try { repo.leaveDuelQueue(uid) } catch (_: Exception) {}
                            }
                            return@launch
                        }
                    }
                }
                if (!_duels.value.searching) break
                try { repo.enterDuelQueue(DuelQueueDoc(uid, name, rating, System.currentTimeMillis(), duelId = searchTag, pairedUid = duelPairedUid, ready = duelReady, mode = mode.id, v = DuelContent.VERSION)) }
                catch (e: Exception) { android.util.Log.w("Duels", "enterDuelQueue", e) }
                delay(if (duelPairedUid.isNotBlank()) 1500L else 2500L + (0..600).random())
            }
        }
    }

    /** The kind of duel a searcher wants: its mode, or the "~kind" tag, or Fill the Gap for older apps. */
    private fun duelKind(e: DuelQueueDoc): String =
        e.mode.ifBlank { if (e.duelId.startsWith("~")) e.duelId.drop(1) else DuelMode.BLANKS.id }

    /** Start duel was tapped on the "opponent found" screen. Tapping it again changes nothing. */
    fun readyForDuel() {
        if (!_duels.value.paired) return
        duelReady = true
        _duels.update { it.copy(iAmReady = true) }
    }

    /** "Find someone else": drop this opponent for a minute and keep searching. */
    fun skipDuelOpponent() {
        val who = duelPairedUid
        if (who.isNotBlank()) duelSkipUntil[who] = System.currentTimeMillis() + 60_000
        duelReady = false
        _duels.update { it.copy(paired = false, iAmReady = false, opponentReady = false, opponentName = "", notice = "") }
    }

    fun cancelDuelSearch() {
        val uid = _state.value.firebaseUid
        duelSearchJob?.cancel()
        duelReady = false; duelPairedUid = ""
        _duels.update { it.copy(searching = false, loading = false, paired = false, iAmReady = false, opponentReady = false, notice = "") }
        if (uid.isNotBlank()) viewModelScope.launch { try { repo.leaveDuelQueue(uid) } catch (_: Exception) {} }
    }

    private fun startObservingDuel(duelId: String) {
        duelObserveJob?.cancel()
        duelObserveJob = viewModelScope.launch {
            launch {
                repo.observeDuel(duelId).collect { doc -> if (doc != null) _duels.update { it.copy(doc = doc) } } }
            launch {
                repo.observeDuelRounds(duelId).collect { rounds ->
                    _duels.update { it.copy(rounds = rounds) }
                    maybeAdvanceDuelRound(duelId, rounds)
                }
            }
        }
    }

    /** Records this player's answers for one round. The actual round-advance
     *  (scoring, moving to the next round, settling the match) happens
     *  reactively in [maybeAdvanceDuelRound] once both players' answers are
     *  visible in the same snapshot — on whichever client's listener sees
     *  it first — so it isn't duplicated or lost to a submission race. */
    fun submitDuelAnswer(roundIndex: Int, answers: List<String>) {
        val duelId = _duels.value.duelId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { return }
        val doc = _duels.value.doc ?: return
        val round = _duels.value.rounds.getOrNull(roundIndex) ?: return
        val isP1 = doc.player1Uid == uid
        val correctCount = round.blankedWords.zip(answers)
            .count { (expected, given) -> expected.trim().equals(given.trim().trim(',', '.', ';', ':', '?', '!'), ignoreCase = true) }
        val answeredAt = System.currentTimeMillis()
        viewModelScope.launch {
            try { repo.writeDuelAnswer(duelId, roundIndex, isP1, answeredAt, correctCount) } catch (_: Exception) {}
        }
    }

    /** Records this player's pick in a choice round: right or wrong, and how long it took (a missed timer is wrong). */
    fun submitDuelChoice(roundIndex: Int, option: String, elapsedMs: Long) {
        val duelId = _duels.value.duelId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { return }
        val doc = _duels.value.doc ?: return
        val round = _duels.value.rounds.getOrNull(roundIndex) ?: return
        val isP1 = doc.player1Uid == uid
        val correct = if (option.isNotEmpty() && option == round.blankedWords.firstOrNull()) 1 else 0
        val taken = elapsedMs.coerceIn(0L, DuelContent.SECONDS * 1000L)
        viewModelScope.launch {
            try { repo.writeDuelAnswer(duelId, roundIndex, isP1, taken, correct) } catch (_: Exception) {}
        }
    }

    private fun maybeAdvanceDuelRound(duelId: String, rounds: List<DuelRoundDoc>) {
        val doc = _duels.value.doc ?: return
        if (doc.status != DuelStatus.ACTIVE.name) return
        val idx = doc.currentRound
        val round = rounds.getOrNull(idx) ?: return
        if (round.player1Correct < 0 || round.player2Correct < 0) return
        val guardKey = "$duelId:$idx"
        if (!duelRoundAdvancedFor.add(guardKey)) return
        val total = doc.rounds.coerceIn(1, 7)
        val choice = round.kind in DuelContent.CHOICE_KINDS
        viewModelScope.launch {
            var base = doc
            if (choice) {
                // A moment for both players to see the right answer before the next question.
                delay(1800)
                val now = _duels.value.doc?.takeIf { _duels.value.duelId == duelId } ?: base
                if (now.currentRound != idx || now.status != DuelStatus.ACTIVE.name) {
                    // The other phone already moved on; if it finished the duel, this player's rating still settles.
                    if (now.status == DuelStatus.COMPLETED.name && idx + 1 >= total) settleDuelRating(now, now.player1Score, now.player2Score)
                    return@launch
                }
                base = now
            }
            val last = idx == total - 1
            val p1Gain = if (choice) DuelContent.points(round.player1Correct > 0, round.player1AnswerMs, last)
                else round.player1Correct + if (round.player1AnswerMs <= round.player2AnswerMs) 1 else 0
            val p2Gain = if (choice) DuelContent.points(round.player2Correct > 0, round.player2AnswerMs, last)
                else round.player2Correct + if (round.player2AnswerMs <= round.player1AnswerMs) 1 else 0
            val newP1 = base.player1Score + p1Gain
            val newP2 = base.player2Score + p2Gain
            val nextRound = idx + 1
            val isLast = nextRound >= total
            val updates = mutableMapOf<String, Any>("player1Score" to newP1, "player2Score" to newP2, "currentRound" to nextRound)
            if (isLast) {
                val winner = when { newP1 > newP2 -> base.player1Uid; newP2 > newP1 -> base.player2Uid; else -> "" }
                updates["status"] = DuelStatus.COMPLETED.name
                updates["winnerUid"] = winner
            }
            try {
                try {
                    repo.updateDuel(duelId, updates)
                } catch (e: Exception) {
                    // Both players' phones finish the last round at about the same time; the second write is refused
                    // because the duel is already completed (that's the rules freezing a finished duel), and that
                    // player's own rating still has to be settled below.
                    if (!isLast) throw e
                }
                if (isLast) settleDuelRating(base, newP1, newP2)
            } catch (_: Exception) { duelRoundAdvancedFor.remove(guardKey) }
        }
    }

    /** Elo-style rating update settled once per match, using the opponent's
     *  real current rating (read fresh rather than assumed from matchmaking,
     *  since either player may have played other matches since queuing). */
    private fun settleDuelRating(doc: DuelDoc, finalP1: Int, finalP2: Int) {
        viewModelScope.launch {
            val uid = _state.value.firebaseUid.ifBlank { return@launch }
            val amI1 = doc.player1Uid == uid
            val myScore = if (amI1) finalP1 else finalP2
            val oppScore = if (amI1) finalP2 else finalP1
            val oppUid = if (amI1) doc.player2Uid else doc.player1Uid
            val result = when { myScore > oppScore -> 1.0; myScore < oppScore -> 0.0; else -> 0.5 }
            val myRating = _state.value.duelRating
            val oppRating = try { repo.readPublicProfileOnce(oppUid)?.duelRating ?: myRating } catch (_: Exception) { myRating }
            val expected = 1.0 / (1.0 + Math.pow(10.0, (oppRating - myRating) / 400.0))
            val k = 24
            val delta = Math.round(k * (result - expected)).toInt()
            val newRating = (myRating + delta).coerceIn(100, 3000)
            dataStore.edit { prefs -> prefs[PrefKeys.DUEL_RATING] = newRating }
            try {
                repo.upsertPublicProfile(
                    uid,
                    PublicUserDoc(
                        displayName = _state.value.firebaseDisplayName,
                        duelRating = newRating, lastActiveAt = System.currentTimeMillis(),
                        appVersion = com.holysteps.app.BuildConfig.VERSION_NAME,
                        adultConfirmed = WebStakes.adult(_state.value.user.birthYear)
                    )
                )
            } catch (_: Exception) {}
            _duels.update { it.copy(myRating = newRating, lastRatingDelta = delta) }
        }
    }

    fun leaveDuel() {
        duelObserveJob?.cancel()
        _duels.update { DuelUiState(myRating = _state.value.duelRating, mode = it.mode) }
    }

    /** "Duel again": the same kind of duel, against whoever is looking now. */
    fun duelAgain() {
        leaveDuel()
        startDuelSearch()
    }

    /** Leave a duel before the end: it ends for both players with no winner and no rating change. */
    fun abandonDuel() {
        val duelId = _duels.value.duelId
        val uid = _state.value.firebaseUid
        viewModelScope.launch {
            if (duelId.isNotBlank() && uid.isNotBlank()) try { repo.abandonDuel(duelId, uid) } catch (_: Exception) {}
            leaveDuel()
        }
    }

    // ── Family Faith Relay ───────────────────────────────────────────────────

    fun loadMyFamilyRelay() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        viewModelScope.launch {
            repo.observeMyFamilyRelays(uid)
                .catch { _familyRelay.update { it.copy(loading = false) } }
                .collect { list ->
                    val id = list.firstOrNull()?.id ?: ""
                    if (id.isNotBlank() && _familyRelay.value.familyId != id) {
                        _familyRelay.update { it.copy(familyId = id) }
                        observeFamilyRelayDetail(id)
                    } else if (id.isBlank()) {
                        _familyRelay.update { it.copy(loading = false) }
                    }
                }
        }
    }

    private fun observeFamilyRelayDetail(familyId: String) {
        viewModelScope.launch {
            launch {
                repo.observeFamilyRelay(familyId).collect { doc ->
                    if (doc == null) return@collect
                    val uid = _state.value.firebaseUid
                    val today = todayString()
                    val isMyTurn = doc.currentHolderUid == uid
                    val faithDoneToday = _state.value.prayerDone.any { it } && _state.value.bibleReadToday
                    val canPass = isMyTurn && faithDoneToday && _state.value.todaySteps > 0
                    _familyRelay.update { it.copy(loading = false, doc = doc, isMyTurn = isMyTurn, canPassToday = canPass) }

                    // Any member's client that notices a missed day resets the streak —
                    // idempotent (writing 0 over 0 is harmless) and non-critical data.
                    if (doc.lastBatonPassDate.isNotBlank() && doc.lastBatonPassDate != today && doc.streakDays > 0) {
                        if (daysBetween(doc.lastBatonPassDate, today) >= 2) {
                            try { repo.updateFamilyRelay(familyId, mapOf("streakDays" to 0)) } catch (_: Exception) {}
                        }
                    }
                }
            }
            launch {
                repo.observeBatonLog(familyId).collect { log -> _familyRelay.update { it.copy(recentLog = log) } }
            }
        }
    }

    /** What the holder still needs today before passing the baton, read live (not from the last relay update). */
    fun relayChecklist(): List<Pair<String, Boolean>> {
        val st = _state.value
        // Same gap as the Habit Circles Scripture/PRAY_OR_READ proofs: a finished devotional is just as much
        // "read today's word" as a Bible chapter, or a family member who only ever does their devotional could
        // never pass the baton.
        val read = st.bibleReadToday || st.devotionalReadToday
        return listOf("Pray today" to st.prayerDone.any { it }, "Read the Bible today" to read, "Walk a few steps" to (st.todaySteps > 0))
    }

    fun createFamilyRelay(name: String) {
        if (needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        if (!_state.value.user.canUse(Feature.FAMILY_RELAY)) { showPaywall(PaywallReason.FAMILY_RELAY); return }
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        viewModelScope.launch {
            try {
                val (id, code) = repo.createFamilyRelay(uid, display, name.ifBlank { "Our Family" })
                _familyRelay.update { it.copy(familyId = id) }
                observeFamilyRelayDetail(id)
                celebrate(RewardEvent(points = 0, title = "Relay created — invite code $code", emoji = "🔥", big = true))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("AppViewModel", "create group failed", e); notice("Couldn't create it right now. Check your connection and try again.")
            }
        }
    }

    fun joinFamilyRelayByCode(code: String) {
        // Joining a relay is free: the person who starts it has the plan, so the whole family can take part.
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        viewModelScope.launch {
            val id = joinOrSay { repo.joinFamilyRelayByCode(uid, display, code) }
            if (id != null) {
                _familyRelay.update { it.copy(familyId = id) }
                observeFamilyRelayDetail(id)
            } else {
                _familyRelay.update { it.copy(loading = false) }
            }
        }
    }

    fun passBaton() {
        val familyId = _familyRelay.value.familyId.ifBlank { return }
        val doc = _familyRelay.value.doc ?: return
        val uid = _state.value.firebaseUid.ifBlank { return }
        if (!relayChecklist().all { it.second }) { notice("Finish today's prayer, Bible reading and a few steps first."); return }
        val today = todayString()
        val steps = _state.value.todaySteps.toLong()
        val name = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        viewModelScope.launch {
            val memberCount = doc.memberUids.size.coerceAtLeast(1)
            val nextIndex = (doc.currentHolderIndex + 1).mod(memberCount)
            val wasConsecutive = doc.lastBatonPassDate.isBlank() || daysBetween(doc.lastBatonPassDate, today) <= 1
            val newStreak = if (wasConsecutive) doc.streakDays + 1 else 1
            try {
                repo.logBaton(
                    familyId,
                    BatonLogEntryDoc(uid = uid, displayName = name, stepsContributed = steps, faithComplete = true, passedAt = System.currentTimeMillis())
                )
                repo.updateFamilyRelay(
                    familyId,
                    mapOf(
                        "currentHolderIndex" to nextIndex, "streakDays" to newStreak,
                        "lastBatonPassAt" to System.currentTimeMillis(), "lastBatonPassDate" to today
                    )
                )
                celebrate(RewardEvent(points = 15, title = "Baton passed — Day $newStreak streak!", emoji = "🕯️", big = newStreak % 7 == 0))
            } catch (_: Exception) {}
        }
    }

    // ── Active Partner Coaching ───────────────────────────────────────────────

    private var partnerLinksJob: kotlinx.coroutines.Job? = null

    /** Starts (or, with [force], restarts) the live list of this account's partner links. Safe to call again: one
     *  listener per account, and a new one if the account changed (signing in to a HolySteps account changes it). */
    fun loadMyPartnerLinks(force: Boolean = false) {
        val uid = _state.value.firebaseUid.ifBlank { return }
        if (!force && uid == partnerLinksUid && partnerLinksJob?.isActive == true) return
        partnerLinksJob?.cancel(); partnerLinksUid = uid
        partnerLinksJob = viewModelScope.launch {
            repo.observeMyPartnerLinks(uid)
                .catch { _partnerCoaching.update { it.copy(loading = false) } }
                .collect { list ->
                    val active = list.firstOrNull { (_, d) -> d.status != PartnerLinkStatus.REVOKED.name }
                    if (active == null) {
                        _partnerCoaching.update { PartnerCoachingUiState(loading = false) }
                        return@collect
                    }
                    val (id, doc) = active
                    _partnerCoaching.update { it.copy(linkId = id, doc = doc, isOwner = doc.ownerUid == uid, loading = false) }
                    observePartnerLinkDetail(id)
                }
        }
    }

    private var partnerDetailFor: String = ""
    private fun observePartnerLinkDetail(linkId: String) {
        if (partnerDetailFor == linkId) return
        partnerDetailFor = linkId
        // Tips are sealed with the pairing secret from the invite; a link made without one has nothing readable.
        val key = PairKeys.key(getApplication<Application>(), linkId) ?: return
        viewModelScope.launch {
            val today = todayString()
            launch { repo.observeDailyTip(linkId, today, key).collect { tip -> _partnerCoaching.update { it.copy(todayTip = tip) } } }
            launch { repo.observeTipHistory(linkId, key).collect { history -> _partnerCoaching.update { it.copy(tipHistory = history) } } }
        }
    }

    fun createPartnerLink() {
        if (needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        if (!_state.value.user.canUse(Feature.PARTNER_COACHING)) { showPaywall(PaywallReason.PARTNER_COACHING); return }
        val name = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        viewModelScope.launch {
            try {
                val (id, code) = repo.createPartnerLink(uid, name)
                val secret = PairCrypto.newSecret()        // stays on the two phones; it seals the tips
                PairKeys.put(getApplication<Application>(), id, secret)
                _partnerCoaching.update { it.copy(linkId = id, isOwner = true, loading = false) }
                observePartnerLinkDetail(id)
                celebrate(RewardEvent(points = 0, title = "Share code ${PairCrypto.invite(code, secret)} with your partner", emoji = "💞", big = true))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("AppViewModel", "createPartnerLink failed", e)
                notice(
                    if ((e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code ==
                        com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) "The server didn't accept the invitation. Try again later."
                    else "Couldn't create the invitation. Check your connection and try again."
                )
            }
        }
    }

    fun acceptPartnerLinkByCode(code: String) {
        // Accepting an invitation is free: the person who invites has the plan, the one invited only receives tips.
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        val name = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        val (lookup, secret) = PairCrypto.split(code, "LINK") ?: run {
            notice("That code isn't complete. Ask your partner to send the whole code again."); return
        }
        viewModelScope.launch {
            val id = joinOrSay { repo.acceptPartnerLink(uid, name, lookup) }
            if (id != null) {
                PairKeys.put(getApplication<Application>(), id, secret)
                _partnerCoaching.update { it.copy(linkId = id, isOwner = false, loading = false) }
                observePartnerLinkDetail(id)
            }
        }
    }

    /** She can pause or revoke at any moment — the rules cut the partner's
     *  read access the instant status stops being ACTIVE, not on some delay. */
    fun setPartnerLinkStatus(status: PartnerLinkStatus) {
        val linkId = _partnerCoaching.value.linkId.ifBlank { return }
        viewModelScope.launch { try { repo.updatePartnerLinkStatus(linkId, status.name) } catch (_: Exception) {} }
    }

    /** Generates today's supportive tip entirely from her own local cycle
     *  state. Only this derived sentence + a coarse phase label are written
     *  to Firestore — raw symptoms, mood, or dates never leave her device. */
    fun generateAndShareTodayTip() {
        val linkId = _partnerCoaching.value.linkId.ifBlank { return }
        if (!_partnerCoaching.value.isOwner) return
        val s = _state.value
        if (s.user.gender != UserGender.FEMALE) return
        val tip = when {
            s.isPostMenopause() -> dailyPick(MENOPAUSE_PARTNER_TIPS)
            !s.hasCycleData() -> dailyPick(GENERAL_PARTNER_TIPS)
            else -> buildPartnerTip(s.cyclePhase, s)
        }
        val key = PairKeys.key(getApplication<Application>(), linkId) ?: return
        viewModelScope.launch {
            try {
                repo.writeDailyTip(
                    linkId, todayString(),
                    PartnerDailyTipDoc(
                        tipText = tip,
                        cyclePhaseLabel = when { s.isPostMenopause() -> "VITALITY"; s.hasCycleData() -> s.cyclePhase.name; else -> "" },
                        generatedAt = System.currentTimeMillis(),
                        // Only when she turns sharing on: coarse numbers, never dates or symptoms.
                        sharePredictions = s.partnerSharePredictions,
                        daysToPeriod = if (s.partnerSharePredictions && s.hasCycleData() && !s.user.cycleGoal.pausesPredictions) (s.cyclePrediction?.daysUntilNextPeriod ?: -1) else -1,
                        // Fertility only while she's trying to conceive with no birth control set, and never a "low" day:
                        // anything else reads as a safe-days signal (see CycleModel).
                        fertileLevel = if (s.partnerSharePredictions && s.hasCycleData() && CycleModel.showsFertilityChances(s.user.cycleGoal, s.birthControl))
                            s.cyclePrediction?.ovulationDate?.takeIf { it.length == 10 }?.let { Fertility.today(it, todayString()).level }
                                ?.takeIf { it != Fertility.Level.LOW }?.name ?: "" else "",
                        pregnancyWeek = if (s.partnerSharePredictions && s.user.cycleGoal == CycleGoal.PREGNANT) (CycleSigns.weekFromDue(s.pregnancyDue, todayString()) ?: 0) else 0
                    ),
                    key
                )
            } catch (_: Exception) {}
        }
    }

    private fun buildPartnerTip(phase: CyclePhase, s: AppState): String {
        // Larger pool per phase + daily rotation (see dailyPick/todayEpochDay in
        // AppState.kt) so her partner sees a fresh tip each day instead of the
        // exact same line for every day of a multi-day phase.
        val pool = when (phase) {
            CyclePhase.MENSTRUAL -> listOf(
                "She's in her period this week — extra patience, a warm meal, or taking one thing off her plate goes a long way.",
                "Low energy is normal for her right now — the most helpful thing might just be not needing anything extra from her today.",
                "Cramps and fatigue are common this week — a heating pad, her favorite snack, or just handling dinner can mean more than you'd think.",
                "She might want quiet and rest more than plans this week — checking in before assuming she's up for something helps.",
                "A little extra softness goes a long way this week — she's running on less energy than usual, even if she doesn't say so."
            )
            CyclePhase.FOLLICULAR -> listOf(
                "Her energy is rising this week — a good time to plan something together or back a new idea she's excited about.",
                "She's likely feeling more up for new things this week — a good window to try something different together.",
                "Motivation tends to climb for her this week — encouraging a goal she's working on will land well right now.",
                "She may have more energy for social plans this week — a good time to suggest a date or see friends together.",
                "This is often her clearest, most energized stretch — a good week to tackle something you've been putting off together."
            )
            CyclePhase.OVULATION -> listOf(
                "She's at her peak energy and confidence this week — a good week for a real conversation or a date.",
                "This is typically her highest-energy week — a great time for something active together, or just more connection.",
                "Confidence tends to run high for her this week — a good time to really listen if she brings something up.",
                "She may feel more social and outgoing this week — a good week to plan something fun together.",
                "This week often brings her best mood and energy of the month — worth making the most of together."
            )
            CyclePhase.LUTEAL -> listOf(
                "She may be more inward or sensitive this week — low-key plans, extra grace, and fewer surprises help.",
                "Patience may run a little lower for her this week — that's hormonal, not personal, so extra grace helps.",
                "She might want more downtime this week — checking in instead of planning something big is usually appreciated.",
                "Cravings or mood swings are common this week — a little extra kindness (and maybe chocolate) goes a long way.",
                "She may need more reassurance than usual this week — small, consistent gestures matter more than big ones right now."
            )
        }
        val base = dailyPick(pool)
        val note = if (s.symptomsToday.isNotEmpty()) " She logged how she's feeling today, so a simple \"how are you doing?\" will mean a lot." else ""
        return base + note
    }

    // ── Cycle Circles ─────────────────────────────────────────────────────────

    fun loadMyCycleCircles() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        viewModelScope.launch {
            repo.observeMyCycleCircles(uid)
                .catch { _cycleCircles.update { it.copy(loading = false) } }
                .collect { list ->
                    _cycleCircles.update { it.copy(loading = false, myCircles = list) }
                    if (_cycleCircles.value.selectedCircleId.isBlank() && list.isNotEmpty()) {
                        selectCycleCircle(list.first().id)
                    }
                }
        }
    }

    fun createCycleCircle(name: String) {
        if (needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        viewModelScope.launch {
            try {
                val (id, code) = repo.createCycleCircle(uid, display, name.ifBlank { "Our Circle" })
                selectCycleCircle(id)
                celebrate(RewardEvent(points = 0, title = "Circle created — invite code $code", emoji = "💗", big = true))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("AppViewModel", "create group failed", e); notice("Couldn't create it right now. Check your connection and try again.")
            }
        }
    }

    fun joinCycleCircleByCode(code: String) {
        if (needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        viewModelScope.launch {
            val id = joinOrSay { repo.joinCycleCircleByCode(uid, display, code) }
            if (id != null) selectCycleCircle(id)
        }
    }

    fun selectCycleCircle(circleId: String) {
        if (circleId.isBlank()) return
        _cycleCircles.update { it.copy(selectedCircleId = circleId, doc = null, posts = emptyList()) }
        viewModelScope.launch {
            launch { repo.observeCycleCircle(circleId).collect { doc -> _cycleCircles.update { it.copy(doc = doc) } } }
            launch { repo.observePosts(circleId).catch { }.collect { posts -> _cycleCircles.update { it.copy(posts = posts) } } }
        }
    }

    /** [anonymous]: the post shows "A member" instead of a name (the circle's moderator can still remove it). */
    fun postToCycleCircle(text: String, anonymous: Boolean = false, afterCrisisCard: Boolean = false) {
        // Crisis words: the private crisis card comes first, for free and paid alike, before any plan check.
        if (!afterCrisisCard && holdForCrisisCard(text) { postToCycleCircle(text, anonymous, afterCrisisCard = true) }) return
        if (needsPlanForGroups()) return
        val circleId = _cycleCircles.value.selectedCircleId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { return }
        val display = if (anonymous) "A member" else _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        val trimmed = text.trim().take(600)
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            try {
                // Anonymous: a per-circle pseudonym, never the account id (ownership goes in postOwners).
                if (anonymous) repo.createAnonymousPost(circleId, uid, circlePseudonym(circleId), trimmed, System.currentTimeMillis(), circlePostNeedsFlag(trimmed))
                else repo.createPost(
                    circleId,
                    CycleCirclePostDoc(authorUid = uid, authorName = display, text = trimmed, createdAt = System.currentTimeMillis(), flagged = circlePostNeedsFlag(trimmed))
                )
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("AppViewModel", "postToCycleCircle", e)
                notice("Your post didn't send. Check your connection and try again.")
            }
        }
    }

    /** The moderator (or the post's own author) may hide a post or clear a
     *  flag — see firestore.rules: cycleCircles posts delete/update. */
    fun moderateCirclePost(postId: String, hide: Boolean) {
        val circleId = _cycleCircles.value.selectedCircleId.ifBlank { return }
        viewModelScope.launch { try { repo.moderatePost(circleId, postId, flagged = true, hidden = hide) } catch (_: Exception) {} }
    }

    fun deleteCirclePost(postId: String) {
        val circleId = _cycleCircles.value.selectedCircleId.ifBlank { return }
        val anonymousMine = _cycleCircles.value.posts.firstOrNull { it.first == postId }?.second?.pseudonym?.let { it.isNotBlank() && it == circlePseudonym(circleId) } == true
        viewModelScope.launch {
            try { repo.deletePost(circleId, postId); if (anonymousMine) repo.deletePostOwner(circleId, postId) } catch (_: Exception) {}
        }
    }

    /** This person's random pseudonym in [circleId] (made once, kept on this phone). */
    fun circlePseudonym(circleId: String): String {
        val uid = _state.value.firebaseUid
        val p = getApplication<Application>().getSharedPreferences("circle_pseudonyms", android.content.Context.MODE_PRIVATE)
        val key = "$uid:$circleId"
        p.getString(key, null)?.let { return it }
        val bytes = ByteArray(12).also { java.security.SecureRandom().nextBytes(it) }
        val id = bytes.joinToString("") { "%02x".format(it) }
        p.edit().putString(key, id).apply()
        return id
    }

    // ── Habit Circles ─────────────────────────────────────────────────────────

    private fun habitDisplayName(): String {
        val s = _state.value
        return s.user.name.ifBlank { s.firebaseDisplayName }.ifBlank { "Friend" }.take(40)
    }

    /** Which illustrated figure represents this member in the circle's group portrait. */
    private fun habitFigure(): Int {
        val s = _state.value
        return when {
            s.user.gender == UserGender.MALE -> 10 + (s.firebaseUid.hashCode() and 0x7fffffff) % 3
            s.user.lifeStage == LifeStage.POSTMENOPAUSE -> 20 + (s.firebaseUid.hashCode() and 0x7fffffff) % 2
            else -> (s.firebaseUid.hashCode() and 0x7fffffff) % 3
        }
    }

    private fun resolveHabitJoinAnalytics(circles: List<Pair<String, HabitCircleDoc>>) {
        circles.filter { it.first in pendingHabitJoinAnalytics }.forEach { (id, circle) ->
            pendingHabitJoinAnalytics.remove(id)
            if (HabitCircleCampaign.isFortyDayCampaign(circle.templateId)) {
                FeatureUse.use(HabitCircleCampaign.ANALYTICS_JOINED)
            }
        }
    }

    fun loadMyHabitCircles() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        if (habitCirclesLoaded) return
        habitCirclesLoaded = true
        viewModelScope.launch {
            repo.observeMyHabitCircles(uid)
                .catch { _habitCircles.update { it.copy(loading = false) } }
                .collect { list ->
                    resolveHabitJoinAnalytics(list)
                    _habitCircles.update { st ->
                        val keep = st.selectedId.isNotBlank() && list.any { it.first == st.selectedId }
                        st.copy(loading = false, myCircles = list, selectedId = if (keep) st.selectedId else list.firstOrNull()?.first ?: "")
                    }
                    val sel = _habitCircles.value.selectedId
                    if (sel.isNotBlank() && sel != observedHabitId) observeHabitCircle(sel)
                    if (sel.isBlank()) { habitObserveJob?.cancel(); observedHabitId = "" }
                    maybeAutoCheckInHabits()
                    observeFriendStreaks(list)
                }
        }
        // Verified habits check themselves in the moment the proof happens
        // (step goal reached, workout finished, prayer logged…).
        viewModelScope.launch {
            _state.map { st -> todayString() to HabitProof.values().filter { habitProofMet(it, st) == true }.toSet() }
                .distinctUntilChanged()
                .collect { maybeAutoCheckInHabits() }
        }
        // Share how far along I am today with each of my circles (a percentage), so the others can see who's on
        // their way and cheer them on. Sent on the first change of the day, at 100, or every 5 points.
        viewModelScope.launch {
            combine(_state, _habitCircles) { st, hc -> st to hc.myCircles }.collect { (st, circles) ->
                val uid = st.firebaseUid
                if (uid.isBlank()) return@collect
                val today = todayString()
                circles.forEach { (id, c) ->
                    val percent = habitProgressPercent(c.proofType, st, today) ?: return@forEach
                    val last = habitProgressSent[id]
                    if (!habitProgressWorthSending(last?.first.orEmpty(), last?.second ?: -1, today, percent)) return@forEach
                    habitProgressSent[id] = today to percent
                    launch {
                        try { repo.setHabitProgress(id, uid, HabitProgressDoc(today, percent, System.currentTimeMillis())) }
                        catch (e: Exception) { android.util.Log.w("HabitCircles", "setHabitProgress", e); habitProgressSent.remove(id) }
                    }
                }
            }
        }
    }

    fun selectHabitCircle(circleId: String) {
        if (circleId.isBlank() || circleId == observedHabitId) return
        _habitCircles.update { it.copy(selectedId = circleId, members = emptyMap(), checkins = emptyList(), cheers = emptyList(), weekCheers = emptyList(), progress = emptyMap()) }
        observeHabitCircle(circleId)
    }

    private fun observeHabitCircle(circleId: String) {
        observedHabitId = circleId
        habitObserveJob?.cancel()
        habitObserveJob = viewModelScope.launch {
            val today = todayString()
            launch { repo.observeHabitMembers(circleId).catch { }.collect { m -> _habitCircles.update { it.copy(members = m) } } }
            launch {
                repo.observeHabitCheckins(circleId, shiftDate(today, -HABIT_CHECKIN_WINDOW_DAYS)).catch { }
                    .collect { c -> _habitCircles.update { it.copy(checkins = c) } }
            }
            launch {
                repo.observeHabitCheers(circleId, shiftDate(today, -6)).catch { }
                    .collect { c -> _habitCircles.update { it.copy(cheers = c.filter { ch -> ch.date == today }, weekCheers = c) } }
            }
            launch { repo.observeHabitProgress(circleId).catch { }.collect { p -> _habitCircles.update { it.copy(progress = p) } } }
        }
    }

    fun clearHabitMessage() = _habitCircles.update { it.copy(message = null) }

    private fun habitMessage(text: String) = _habitCircles.update { it.copy(message = text, busy = false) }

    /** [pastors]: a church leader's pastors' circle, which is free like the rest of a church space's care tools. */
    private fun observeFriendStreaks(circles: List<Pair<String, HabitCircleDoc>>) {
        val friends = circles.filter { it.second.isFriendStreak }
        val ids = friends.map { it.first }.toSet()
        (friendJobs.keys - ids).forEach { id -> friendJobs.remove(id)?.cancel(); friendMembers.remove(id); friendCheckins.remove(id) }
        friends.forEach { (id, _) ->
            if (id in friendJobs) return@forEach
            friendJobs[id] = viewModelScope.launch {
                val since = shiftDate(todayString(), -HABIT_CHECKIN_WINDOW_DAYS)
                launch { repo.observeHabitMembers(id).catch { }.collect { m -> friendMembers[id] = m; publishFriendStreaks() } }
                launch { repo.observeHabitCheckins(id, since).catch { }.collect { c -> friendCheckins[id] = c; publishFriendStreaks() } }
            }
        }
        publishFriendStreaks()
    }

    private fun publishFriendStreaks() {
        val uid = _state.value.firebaseUid
        val today = todayString()
        _friendStreaks.value = _habitCircles.value.myCircles.filter { it.second.isFriendStreak }.map { (id, c) ->
            friendStreakInfo(id, c, uid, friendMembers[id].orEmpty(), friendCheckins[id].orEmpty(), today)
        }
    }

    /** Starts a friend streak and hands back its invite code (on the main thread) so the screen can share it. */
    fun createFriendStreak(onCode: (String) -> Unit) {
        val s = _state.value
        val uid = s.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        val owned = _habitCircles.value.myCircles.count { it.second.ownerUid == uid && it.second.isFriendStreak }
        if (owned >= FRIEND_STREAK_MAX) { notice("You can start up to $FRIEND_STREAK_MAX Two by Two streaks."); return }
        val t = FRIEND_STREAK_TEMPLATE
        val circle = HabitCircleDoc(
            name = t.title, templateId = t.id, habit = t.habit, emoji = t.emoji,
            proof = t.proof.name, days = 0, startDate = todayString()
        )
        viewModelScope.launch {
            try {
                val (_, code) = repo.createHabitCircle(uid, habitDisplayName(), habitFigure(), circle)
                onCode(code)
                maybeAutoCheckInHabits()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {
                notice("Couldn't start the streak. Check your connection and try again.")
            }
        }
    }

    /**
     * Cancels a friend streak from either side. The one who sent the invite ends it for both and the code stops
     * working; the one who joined just leaves, and the sender can invite someone else with the same code.
     */
    fun cancelFriendStreak(s: FriendStreakInfo) {
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        viewModelScope.launch {
            try {
                if (s.mine) repo.endFriendStreakAsOwner(uid, s.circleId, s.friendUid) else repo.leaveHabitCircle(uid, s.circleId)
                notice(when {
                    s.waitingForFriend && s.mine -> "Invite canceled. That code no longer works."
                    s.endedByFriend -> "Removed."
                    else -> "Two by Two ended."
                })
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {
                notice("Couldn't cancel right now. Check your connection and try again.")
            }
        }
    }

    fun createHabitCircle(template: HabitTemplate, name: String, customHabit: String, days: Int, pastors: Boolean = false) {
        val s = _state.value
        val uid = s.firebaseUid.ifBlank { habitMessage("Still connecting — try again in a moment."); return }
        if (needsPlanForGroups()) return
        if (template.premium && !pastors && !s.user.canUse(Feature.HABIT_TEMPLATES)) { showPaywall(PaywallReason.HABIT_CIRCLES); return }
        val owned = _habitCircles.value.myCircles.count { it.second.ownerUid == uid }
        val limit = s.user.habitCircleLimit()
        if (owned >= limit) {
            if (limit < HABIT_CIRCLE_PREMIUM_LIMIT) showPaywall(PaywallReason.HABIT_CIRCLE_LIMIT)
            else habitMessage("You can lead up to $limit circles at once.")
            return
        }
        val habit = (if (template.id == "custom") customHabit else template.habit).trim().take(80)
        if (habit.isBlank()) { habitMessage("Name the habit your circle will do each day."); return }
        val circle = HabitCircleDoc(
            name = name.trim().ifBlank { template.title }.take(60),
            templateId = template.id, habit = habit, emoji = template.emoji,
            proof = template.proof.name, days = days.coerceIn(0, 365), startDate = todayString()
        )
        _habitCircles.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val (id, code) = repo.createHabitCircle(uid, habitDisplayName(), habitFigure(), circle)
                _habitCircles.update { it.copy(busy = false, selectedId = id) }
                observeHabitCircle(id)
                celebrate(RewardEvent(points = 0, title = "Circle ready — share code $code", emoji = template.emoji, big = true))
                if (HabitCircleCampaign.isFortyDayCampaign(template.id)) {
                    FeatureUse.use(HabitCircleCampaign.ANALYTICS_STARTED)
                }
                maybeAutoCheckInHabits()
            } catch (e: Exception) {
                habitMessage("Couldn't create the circle. Check your connection and try again.")
            }
        }
    }

    fun joinHabitCircle(code: String) {
        // No plan check up front: a friend streak is free to join, and the server rules turn away anything else.
        val hasPlan = _state.value.user.canUse(Feature.CREATE_GROUP)
        val s = _state.value
        val uid = s.firebaseUid.ifBlank { habitMessage("Still connecting — try again in a moment."); return }
        val clean = code.trim().uppercase()
        if (clean.length < 6) { habitMessage("Enter the full invite code, like HABIT-7K2Q9M."); return }
        _habitCircles.update { it.copy(busy = true) }
        viewModelScope.launch {
            val joined = try {
                repo.joinHabitCircleByCode(uid, habitDisplayName(), habitFigure(), clean)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                com.holysteps.app.firebase.FirebaseRepository.HabitJoinResult.Failed   // offline etc.: a message, never a crash
            }
            when (val r = joined) {
                is com.holysteps.app.firebase.FirebaseRepository.HabitJoinResult.Joined -> {
                    pendingHabitJoinAnalytics += r.circleId
                    resolveHabitJoinAnalytics(_habitCircles.value.myCircles)
                    _habitCircles.update { it.copy(busy = false, selectedId = r.circleId) }
                    observeHabitCircle(r.circleId)
                    celebrate(RewardEvent(points = 0, title = "You joined the circle", emoji = "🤝", big = true))
                }
                com.holysteps.app.firebase.FirebaseRepository.HabitJoinResult.NotFound -> habitMessage("No circle found for that code. Check the letters and try again.")
                com.holysteps.app.firebase.FirebaseRepository.HabitJoinResult.Full ->
                    if (!hasPlan) { habitMessage("Two by Two is free. Other circles need a plan, or this Two by Two already has two people."); showPaywall(PaywallReason.CREATE_GROUP) }
                    else habitMessage("That circle is full.")
                com.holysteps.app.firebase.FirebaseRepository.HabitJoinResult.Failed -> habitMessage("Couldn't join right now. Check your connection.")
            }
        }
    }

    fun leaveFaithLeague() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        val id = _faithLeagues.value.selectedGroupId.ifBlank { return }
        viewModelScope.launch {
            try {
                repo.leaveFaithLeague(uid, id)
                MissionBackgroundSync.forget(getApplication(), id)
                faithLeagueJob?.cancel()
                _faithLeagues.update { it.copy(selectedGroupId = "", doc = null, standings = emptyList(), missionSteps = emptyList(), myGroups = it.myGroups.filter { g -> g.id != id }) }
                _faithLeagues.value.myGroups.firstOrNull()?.let { selectFaithLeague(it.id) }
                notice("You left the group.")
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't leave right now. Check your connection.") }
        }
    }

    fun leaveCycleCircle() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        val id = _cycleCircles.value.selectedCircleId.ifBlank { return }
        viewModelScope.launch {
            try {
                repo.leaveNamedGroup("cycleCircles", id, uid)
                _cycleCircles.update { it.copy(selectedCircleId = "", doc = null, posts = emptyList()) }
                notice("You left the circle.")
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't leave right now. Check your connection.") }
        }
    }

    fun leaveFamilyRelay() {
        val uid = _state.value.firebaseUid.ifBlank { return }
        val id = _familyRelay.value.familyId.ifBlank { return }
        viewModelScope.launch {
            try {
                repo.leaveNamedGroup("familyRelays", id, uid)
                _familyRelay.update { FamilyRelayUiState(loading = false) }
                notice("You left the relay.")
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't leave right now. Check your connection.") }
        }
    }

    fun leaveHabitCircle(circleId: String) {
        val uid = _state.value.firebaseUid.ifBlank { return }
        viewModelScope.launch {
            try {
                repo.leaveHabitCircle(uid, circleId)
                if (observedHabitId == circleId) { habitObserveJob?.cancel(); observedHabitId = "" }
                _habitCircles.update { it.copy(selectedId = "", members = emptyMap(), checkins = emptyList(), cheers = emptyList()) }
            } catch (_: Exception) { habitMessage("Couldn't leave right now. Check your connection.") }
        }
    }

    fun renameHabitCircle(circleId: String, name: String) {
        val clean = name.trim().take(60)
        if (clean.isBlank()) return
        viewModelScope.launch { try { repo.renameHabitCircle(circleId, clean) } catch (_: Exception) { habitMessage("Couldn't rename right now.") } }
    }

    /** Points for the day's first circle check-in only — joining more circles can't farm points. */
    /** The circle whose check-in paid today's habit points ("date|circleId"), so undoing that one takes them back. */
    private var habitPointsFrom = ""

    private suspend fun awardHabitCheckIn(title: String, emoji: String, circleId: String = "") {
        val today = todayString()
        editAndCelebrate(title, emoji) { prefs ->
            if ((prefs[PrefKeys.HABIT_POINTS_DATE] ?: "") == today) 0
            else { prefs[PrefKeys.HABIT_POINTS_DATE] = today; prefs.award(10); habitPointsFrom = "$today|$circleId"; 10 }
        }
    }

    /**
     * Takes back today's check-in in a circle (made by mistake): the check-in document is deleted on the server (the
     * rules let its owner delete it, the same document the check-in created) and its points come off. It is not made
     * again automatically today.
     */
    fun undoHabitCheckIn(circleId: String) {
        val uid = _state.value.firebaseUid.ifBlank { return }
        val today = todayString()
        viewModelScope.launch {
            try {
                repo.deleteHabitCheckIn(circleId, today, uid)
                habitAutoChecked += "$today|$circleId"
                if (habitPointsFrom == "$today|$circleId") {
                    habitPointsFrom = ""
                    dataStore.edit { prefs -> if ((prefs[PrefKeys.HABIT_POINTS_DATE] ?: "") == today) { prefs.remove(PrefKeys.HABIT_POINTS_DATE); prefs.unaward(10) } }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {
                habitMessage("Couldn't undo the check-in. Check your connection and try again.")
            }
        }
    }

    fun habitCheckIn(circleId: String, note: String = "") {
        val s = _state.value
        val uid = s.firebaseUid.ifBlank { return }
        val circle = _habitCircles.value.myCircles.firstOrNull { it.first == circleId }?.second ?: return
        if (!circle.isFriendStreak && needsPlanForGroups()) return
        val proof = circle.proofType
        val met = habitProofMet(proof, s)
        if (met == false && !honorCheckInAllowed(proof, s)) { habitMessage(proof.needsFor(s.user.contentMode.isFaith) + " first — then you're checked in automatically."); return }
        val today = todayString()
        viewModelScope.launch {
            try {
                val created = repo.habitCheckIn(
                    circleId,
                    HabitCheckinDoc(uid = uid, name = habitDisplayName(), date = today, verified = met == true, note = note.trim().take(140), createdAt = System.currentTimeMillis())
                )
                habitAutoChecked += "$today|$circleId"
                if (created) {
                    awardHabitCheckIn("Checked in · ${circle.name}", circle.emoji.ifBlank { "✅" }, circleId)
                    if (HabitCircleCampaign.completedDaySeven(circle.templateId, circleDayNumber(circle.startDate, today), newlyCreated = true)) {
                        FeatureUse.use(HabitCircleCampaign.ANALYTICS_DAY_7)
                    }
                }
            } catch (_: Exception) {
                habitMessage("Couldn't check in — you're offline. It'll work once you reconnect.")
            }
        }
    }

    private fun maybeAutoCheckInHabits() {
        val s = _state.value
        val uid = s.firebaseUid.ifBlank { return }
        val today = todayString()
        _habitCircles.value.myCircles.forEach { (id, c) ->
            val key = "$today|$id"
            if (key in habitAutoChecked) return@forEach
            if (habitProofMet(c.proofType, s) != true) return@forEach
            habitAutoChecked += key
            viewModelScope.launch {
                try {
                    val created = repo.habitCheckIn(
                        id, HabitCheckinDoc(uid = uid, name = habitDisplayName(), date = today, verified = true, createdAt = System.currentTimeMillis())
                    )
                    if (created) {
                        awardHabitCheckIn("Auto check-in ✓ ${c.name}", c.emoji.ifBlank { "✅" }, id)
                        if (HabitCircleCampaign.completedDaySeven(c.templateId, circleDayNumber(c.startDate, today), newlyCreated = true)) {
                            FeatureUse.use(HabitCircleCampaign.ANALYTICS_DAY_7)
                        }
                    }
                } catch (_: Exception) {
                    habitAutoChecked -= key // retry on the next change
                }
            }
        }
    }

    fun cheerHabitMember(circleId: String, toUid: String, emoji: String) {
        val friend = _habitCircles.value.myCircles.firstOrNull { it.first == circleId }?.second?.isFriendStreak == true
        if (!friend && needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { return }
        if (toUid == uid) return
        viewModelScope.launch {
            try {
                repo.sendHabitCheer(circleId, HabitCheerDoc(uid, habitDisplayName(), toUid, emoji.take(4), todayString(), System.currentTimeMillis()))
                habitMessage("Cheer sent $emoji")
            } catch (e: Exception) { android.util.Log.w("HabitCircles", "sendHabitCheer", e); habitMessage("Couldn't send your cheer. Check your connection and try again.") }
        }
    }

    // ── Group owners: remove a member ───────────────────────────────────────
    /** [kind]: faithLeague, familyRelay, cycleCircle, habitCircle, readingGroup or church. Takes [memberUid] out of
     *  group [id] and makes a new invite code (the old link stops working). The groups' own listeners show the change. */
    fun removeGroupMember(kind: String, id: String, memberUid: String) {
        val uid = _state.value.firebaseUid.ifBlank { return }
        val (collection, prefix) = when (kind) {
            "faithLeague" -> "faithLeagues" to "FAITH"
            "familyRelay" -> "familyRelays" to "RELAY"
            "cycleCircle" -> "cycleCircles" to "CIRCLE"
            "habitCircle" -> "habitCircles" to "HABIT"
            "readingGroup" -> "readingGroups" to "READ"
            "church" -> "churches" to "CHURCH"
            else -> return
        }
        viewModelScope.launch {
            val ok = try { repo.removeMemberAndRenewCode(collection, kind, id, uid, memberUid, prefix); true }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { false }
            celebrate(RewardEvent(points = 0, title = if (ok) "Removed. There's a new invite code." else "Couldn't remove them. Check your connection and try again.", emoji = if (ok) "✅" else "⚠️"))
        }
    }

    // ── Testimony & Prayer Wall ─────────────────────────────────────────────

    /** Public posting, praying and comments on the wall are for adults (18+, the person's own birth year), as on iPhone. */
    private fun needsAdultCommunity(): Boolean {
        if (WebStakes.adult(_state.value.user.birthYear)) return false
        celebrate(RewardEvent(points = 0, title = "Community posting and live voice are for adults 18 and older. Add your birth year in Profile.", emoji = "🛡️"))
        return true
    }

    private var testimonyMineJob: kotlinx.coroutines.Job? = null
    private var testimonyMyCommentsJob: kotlinx.coroutines.Job? = null

    fun loadTestimonyWall() {
        viewModelScope.launch {
            repo.observeTestimonies()
                .catch { _testimonyWall.update { it.copy(loading = false) } }
                .collect { posts ->
                    _testimonyWall.update { it.copy(loading = false, posts = posts) }
                }
        }
        val uid = _state.value.firebaseUid
        if (uid.isNotBlank() && testimonyMineJob?.isActive != true) {
            testimonyMineJob = viewModelScope.launch {
                launch { repo.observeMyTestimonyIds(uid).catch { }.collect { ids -> _testimonyWall.update { it.copy(myPostIds = ids) } } }
                launch { repo.observeMyPraying(uid).catch { }.collect { ids -> _testimonyWall.update { it.copy(prayingIds = ids) } } }
            }
        }
    }

    private fun randomWallKey(prefix: String): String {
        val b = ByteArray(8); java.security.SecureRandom().nextBytes(b)
        return prefix + b.joinToString("") { "%02x".format(it) }
    }

    /** Named posts share one handle so "hide this person" hides all of them; every anonymous post gets its own,
     *  so anonymous posts can't be linked to each other or to the named ones. */
    private suspend fun wallKeyFor(anonymous: Boolean): String {
        if (anonymous) return randomWallKey("a")
        dataStore.data.first()[PrefKeys.WALL_KEY]?.takeIf { it.length in 8..40 }?.let { return it }
        val k = randomWallKey("n")
        dataStore.edit { it[PrefKeys.WALL_KEY] = k }
        return k
    }

    fun setTestimonyFilter(filter: TestimonyFilter) {
        _testimonyWall.update { it.copy(filter = filter) }
    }

    /** `type` is TESTIMONY or PRAYER_REQUEST; `text` is trimmed/length-capped
     *  to match firestore.rules (600 chars). A self-harm-keyword flag never
     *  hides the post — community support is the point — it only tells the
     *  UI to show a gentle crisis-resource note alongside it. The writer sees
     *  the private crisis card first (before any plan check), and a flagged
     *  post earns no points or celebration. */
    fun postTestimony(type: TestimonyType, text: String, anonymous: Boolean, afterCrisisCard: Boolean = false) {
        if (!afterCrisisCard && holdForCrisisCard(text) { postTestimony(type, text, anonymous, afterCrisisCard = true) }) return
        if (needsAdultCommunity()) return
        if (needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { return }
        val display = _state.value.firebaseDisplayName.ifBlank { "A believer" }
        val trimmed = text.trim().take(600)
        if (trimmed.isBlank()) return
        val flagged = circlePostNeedsFlag(trimmed)
        viewModelScope.launch {
            try {
                repo.createTestimony(
                    uid,
                    TestimonyPostDoc(
                        authorKey = wallKeyFor(anonymous), authorName = if (anonymous) "" else display, anonymous = anonymous,
                        type = type.name, text = trimmed, createdAt = System.currentTimeMillis(),
                        flagged = flagged
                    )
                )
                // No points, confetti or "shared!" for a post with crisis words.
                if (!flagged) celebrate(
                    RewardEvent(
                        points = 8,
                        title = when (type) { TestimonyType.TESTIMONY -> "Testimony shared 🎉"; TestimonyType.PRAYER_REQUEST -> "Prayer request shared 🙏"; TestimonyType.DISCUSSION -> "Answer shared 💬" },
                        emoji = type.emoji
                    )
                )
            } catch (_: Exception) {}
        }
    }

    fun deleteTestimony(postId: String) {
        viewModelScope.launch { try { repo.deleteTestimony(postId) } catch (_: Exception) {} }
    }

    /** Lets the original poster mark their own prayer request as answered —
     *  it stays in the feed, now carrying its own little "answered" badge and
     *  optional note, so it reads like a testimony without losing its history. */
    fun markTestimonyAnswered(postId: String, note: String) {
        viewModelScope.launch { try { repo.setTestimonyAnswered(postId, answered = true, note = note.trim().take(300)) } catch (_: Exception) {} }
    }

    fun togglePrayingFor(postId: String) {
        if (needsAdultCommunity()) return
        if (needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { return }
        if (_testimonyWall.value.posts.none { it.first == postId }) return
        val currentlyPraying = postId in _testimonyWall.value.prayingIds
        viewModelScope.launch { try { repo.togglePraying(postId, uid, currentlyPraying) } catch (_: Exception) {} }
    }

    /**
     * Sends a Report button's report to the HolySteps team (the Reports queue on the admin site's Moderation tab). [onDone]
     * gets null once it's sent, or the words to show when it couldn't be.
     */
    fun fileReport(
        kind: ReportKind, reason: ReportReason, refPath: String, authorUid: String,
        excerpt: String, details: String, onDone: (String?) -> Unit
    ) {
        val fields = ContentReports.fields(_state.value.firebaseUid, kind, reason, refPath, authorUid, excerpt, details)
        if (fields == null) { onDone("Your account isn't ready yet. Try again in a moment."); return }
        viewModelScope.launch {
            val error = try { repo.fileReport(fields); null }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { "Couldn't send the report. Check your connection and try again." }
            onDone(error)
        }
    }

    /** Stops showing [uid]'s posts, comments and reading notes on this phone. Nobody is told. */
    fun hidePerson(uid: String, name: String) {
        if (uid.isBlank() || uid == _state.value.firebaseUid) return
        viewModelScope.launch {
            dataStore.edit { it[PrefKeys.HIDDEN_PEOPLE] = HiddenPeople.serialize(HiddenPeople.add(HiddenPeople.parse(it[PrefKeys.HIDDEN_PEOPLE]), uid, name)) }
        }
    }

    fun showPersonAgain(uid: String) {
        viewModelScope.launch {
            dataStore.edit { it[PrefKeys.HIDDEN_PEOPLE] = HiddenPeople.serialize(HiddenPeople.remove(HiddenPeople.parse(it[PrefKeys.HIDDEN_PEOPLE]), uid)) }
        }
    }

    /** One report per viewer; firestore.rules blocks a self-report and blocks
     *  reporting more than once. The feed hides a post past the threshold for
     *  everyone except its own author (see TESTIMONY_REPORT_HIDE_THRESHOLD). */
    fun reportTestimony(postId: String) {
        val uid = _state.value.firebaseUid.ifBlank { return }
        val counts = repo.accountAgeMs() >= 3L * 24 * 60 * 60 * 1000
        viewModelScope.launch { try { repo.reportTestimony(postId, uid, counts) } catch (_: Exception) {} }
    }

    /** Opens (or closes, if already open) the comment sheet for a post —
     *  comments are only fetched for the post currently being viewed, so the
     *  feed itself never pays for N comment-subcollection reads per scroll. */
    fun openTestimonyComments(postId: String) {
        if (_testimonyWall.value.openPostId == postId) {
            testimonyCommentsJob?.cancel()
            _testimonyWall.update { it.copy(openPostId = "", comments = emptyList()) }
            return
        }
        testimonyCommentsJob?.cancel()
        testimonyMyCommentsJob?.cancel()
        _testimonyWall.update { it.copy(openPostId = postId, commentsLoading = true, comments = emptyList(), myCommentIds = emptySet()) }
        testimonyCommentsJob = viewModelScope.launch {
            repo.observeTestimonyComments(postId).collect { comments ->
                _testimonyWall.update { it.copy(commentsLoading = false, comments = comments) }
            }
        }
        val uid = _state.value.firebaseUid
        if (uid.isNotBlank()) testimonyMyCommentsJob = viewModelScope.launch {
            repo.observeMyCommentIds(uid, postId).catch { }.collect { ids -> _testimonyWall.update { it.copy(myCommentIds = ids) } }
        }
    }

    fun closeTestimonyComments() {
        testimonyCommentsJob?.cancel()
        testimonyMyCommentsJob?.cancel()
        _testimonyWall.update { it.copy(openPostId = "", comments = emptyList()) }
    }

    fun postTestimonyComment(postId: String, text: String, anonymous: Boolean, afterCrisisCard: Boolean = false) {
        // Comments get the same crisis check as posts: the private card first, then (if they choose) the comment.
        if (!afterCrisisCard && holdForCrisisCard(text) { postTestimonyComment(postId, text, anonymous, afterCrisisCard = true) }) return
        if (needsAdultCommunity()) return
        if (needsPlanForGroups()) return
        val uid = _state.value.firebaseUid.ifBlank { return }
        val display = _state.value.firebaseDisplayName.ifBlank { "A believer" }
        val trimmed = text.trim().take(300)
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            try {
                repo.addTestimonyComment(
                    uid, postId,
                    TestimonyCommentDoc(
                        authorKey = wallKeyFor(anonymous), authorName = if (anonymous) "" else display,
                        anonymous = anonymous, text = trimmed, createdAt = System.currentTimeMillis(),
                        flagged = circlePostNeedsFlag(trimmed)
                    )
                )
            } catch (_: Exception) {}
        }
    }

    // ── Crisis card before community posting ──────────────────────────────────
    // A post or comment with crisis words (CrisisWords, the one shared list) is held on the phone and the private
    // crisis card shows first, for free and paid users alike, before any plan check. The person can still share it
    // afterwards (that path needs a plan like any post); help never waits behind the plans screen.

    private val _communityCrisis = MutableStateFlow<CommunityCrisisHold?>(null)
    val communityCrisis: StateFlow<CommunityCrisisHold?> = _communityCrisis.asStateFlow()

    /** True (and the card shown) when [text] has crisis words; [publish] runs only if the person chooses to share. */
    private fun holdForCrisisCard(text: String, publish: () -> Unit): Boolean {
        if (text.isBlank() || !CrisisWords.matches(text)) return false
        _communityCrisis.value = CommunityCrisisHold(publish)
        return true
    }

    /** "Share it anyway" on the crisis card: posts it now (the plans screen still applies to posting). */
    fun publishAfterCrisisCard() {
        val hold = _communityCrisis.value ?: return
        _communityCrisis.value = null
        hold.publish()
    }

    /** "Not now", back, or leaving for the safety plan: nothing is posted. */
    fun dismissCommunityCrisis() { _communityCrisis.value = null }

    fun deleteTestimonyComment(postId: String, commentId: String) {
        val mine = commentId in _testimonyWall.value.myCommentIds
        viewModelScope.launch { try { repo.deleteTestimonyComment(postId, commentId, mine) } catch (_: Exception) {} }
    }

    // ── Reading together ──────────────────────────────────────────────────────
    // Friends read the same Bible plan from the same start day: each sees who has read today, and can leave a short
    // reflection on the day's reading. Rules: firestore.rules readingGroups.

    private val _readingTogether = MutableStateFlow(ReadingTogetherUiState())
    val readingTogether: StateFlow<ReadingTogetherUiState> = _readingTogether.asStateFlow()
    private var readingListJob: kotlinx.coroutines.Job? = null
    private var readingGroupJob: kotlinx.coroutines.Job? = null
    private var readingNotesJob: kotlinx.coroutines.Job? = null

    fun loadReadingGroups() {
        val uid = _state.value.firebaseUid.ifBlank { _readingTogether.update { it.copy(loading = false) }; return }
        if (readingListJob?.isActive == true) return
        readingListJob = viewModelScope.launch {
            repo.observeMyReadingGroups(uid)
                .catch { _readingTogether.update { it.copy(loading = false) } }
                .collect { list -> _readingTogether.update { it.copy(loading = false, groups = list.sortedByDescending { g -> g.second.createdAt }) } }
        }
    }

    /** Starts a reading group and returns its id (null if it couldn't be made). */
    suspend fun createReadingGroup(name: String, planId: String, startDate: String): String? {
        if (needsPlanForGroups()) return null
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return null }
        val plan = ReadingPlans.byId(planId) ?: return null
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        _readingTogether.update { it.copy(busy = true) }
        return try {
            val (id, code) = repo.createReadingGroup(uid, display, name.trim().ifBlank { ReadingPlans.defaultGroupName(plan) }.take(TogetherLimits.GROUP_NAME), plan.id, startDate)
            celebrate(RewardEvent(points = 0, title = "Group started. Invite code $code", emoji = plan.emoji, big = true))
            id
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "createReadingGroup", e); notice("Couldn't start the group. Check your connection and try again."); null
        } finally { _readingTogether.update { it.copy(busy = false) } }
    }

    suspend fun joinReadingGroupByCode(code: String): String? {
        if (needsPlanForGroups()) return null
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return null }
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        _readingTogether.update { it.copy(busy = true) }
        return try { joinOrSay { repo.joinReadingGroupByCode(uid, display, code) } } finally { _readingTogether.update { it.copy(busy = false) } }
    }

    fun selectReadingGroup(groupId: String) {
        if (groupId.isBlank() || (groupId == _readingTogether.value.selectedId && readingGroupJob?.isActive == true)) return
        readingGroupJob?.cancel(); readingNotesJob?.cancel()
        _readingTogether.update { it.copy(selectedId = groupId, group = null, members = emptyList(), notesDay = 0, notes = emptyList()) }
        readingGroupJob = viewModelScope.launch {
            launch { repo.observeReadingGroup(groupId).catch { }.collect { doc -> _readingTogether.update { it.copy(group = doc) } } }
            launch { repo.observeReadingMembers(groupId).catch { }.collect { m -> _readingTogether.update { it.copy(members = m) } } }
        }
    }

    fun showReadingNotes(day: Int) {
        val groupId = _readingTogether.value.selectedId.ifBlank { return }
        if (day < 1 || (day == _readingTogether.value.notesDay && readingNotesJob?.isActive == true)) return
        readingNotesJob?.cancel()
        _readingTogether.update { it.copy(notesDay = day, notes = emptyList()) }
        readingNotesJob = viewModelScope.launch {
            repo.observeReadingNotes(groupId, day).catch { }.collect { n -> _readingTogether.update { it.copy(notes = n) } }
        }
    }

    /** Marks [day] read (or not read) for me in the open group. */
    fun setReadingDay(day: Int, read: Boolean) {
        val st = _readingTogether.value
        val groupId = st.selectedId.ifBlank { return }
        val plan = ReadingPlans.byId(st.group?.planId) ?: return
        val uid = _state.value.firebaseUid.ifBlank { return }
        val mine = st.members.firstOrNull { it.first == uid }?.second
        val days = (mine?.doneDays ?: emptyList()).toMutableSet().apply { if (read) add(day) else remove(day) }
        val now = System.currentTimeMillis()
        val next = ReadingMemberDoc(
            displayName = mine?.displayName?.ifBlank { null } ?: _state.value.firebaseDisplayName.ifBlank { defaultPublicName() },
            joinedAt = mine?.joinedAt?.takeIf { it > 0 } ?: now,
            done = ReadingPlans.cleanDone(plan, days.toList()).map { it.toLong() },
            updatedAt = now
        )
        // Shows at once; the listener confirms it (or puts it back if the write fails).
        _readingTogether.update { s -> s.copy(members = s.members.filterNot { it.first == uid } + (uid to next)) }
        viewModelScope.launch {
            try { repo.saveReadingProgress(groupId, uid, next) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("AppViewModel", "saveReadingProgress", e); notice("Couldn't save that. Check your connection and try again.")
                _readingTogether.update { s -> s.copy(members = s.members.filterNot { it.first == uid } + listOfNotNull(mine?.let { uid to it })) }
            }
        }
        if (read && day == ReadingPlans.dayNumber(st.group?.startDate ?: "", todayString())) {
            viewModelScope.launch { editAndCelebrate("Today's reading done", plan.emoji) { prefs -> prefs.awardCapped("reading_together", 1, 10) } }
        }
    }

    fun postReadingNote(day: Int, text: String) {
        if (needsPlanForGroups()) return
        val groupId = _readingTogether.value.selectedId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return }
        val clean = text.trim().take(TogetherLimits.NOTE)
        if (clean.isBlank() || day < 1) return
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        viewModelScope.launch {
            try { repo.addReadingNote(groupId, ReadingNoteDoc(uid = uid, name = display.take(80), day = day.toLong(), text = clean, createdAt = System.currentTimeMillis())) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("AppViewModel", "postReadingNote", e); notice("Couldn't post that. Check your connection and try again.")
            }
        }
    }

    fun deleteReadingNote(noteId: String) {
        val groupId = _readingTogether.value.selectedId.ifBlank { return }
        viewModelScope.launch { try { repo.deleteReadingNote(groupId, noteId) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't remove that right now.") } }
    }

    fun renameReadingGroup(name: String) {
        val groupId = _readingTogether.value.selectedId.ifBlank { return }
        val clean = name.trim().take(TogetherLimits.GROUP_NAME).ifBlank { return }
        viewModelScope.launch { try { repo.renameReadingGroup(groupId, clean) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't rename it right now.") } }
    }

    suspend fun leaveReadingGroup(): Boolean {
        val groupId = _readingTogether.value.selectedId.ifBlank { return false }
        val uid = _state.value.firebaseUid.ifBlank { return false }
        return try {
            repo.leaveReadingGroup(groupId, uid)
            readingGroupJob?.cancel(); readingNotesJob?.cancel()
            _readingTogether.update { it.copy(selectedId = "", group = null, members = emptyList(), notes = emptyList(), notesDay = 0) }
            true
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "leaveReadingGroup", e); notice("Couldn't leave right now. Check your connection and try again."); false
        }
    }

    // ── Church ────────────────────────────────────────────────────────────────
    // A church space: leaders post the week's sermon (title, passages, outline); members follow along and take
    // their own private sermon notes from it. Rules: firestore.rules churches.

    private val _church = MutableStateFlow(ChurchUiState())
    val church: StateFlow<ChurchUiState> = _church.asStateFlow()
    private var churchListJob: kotlinx.coroutines.Job? = null
    private var churchJob: kotlinx.coroutines.Job? = null

    /** A sermon note to open the editor with (from a church's sermon), taken once by the notes screen. */
    private val _sermonDraft = MutableStateFlow<SermonNote?>(null)
    val sermonDraft: StateFlow<SermonNote?> = _sermonDraft.asStateFlow()
    fun startSermonNote(draft: SermonNote) { _sermonDraft.value = draft }
    fun takeSermonDraft(): SermonNote? = _sermonDraft.value.also { _sermonDraft.value = null }

    fun loadChurches() {
        val uid = _state.value.firebaseUid.ifBlank { _church.update { it.copy(loading = false) }; return }
        viewModelScope.launch {
            val buyer = _state.value.user.canUse(Feature.CHURCH) && repo.isChurchPlanBuyer(uid)
            _church.update { it.copy(canStart = buyer) }
        }
        if (churchListJob?.isActive == true) return
        churchListJob = viewModelScope.launch {
            repo.observeMyChurches(uid)
                .catch { _church.update { it.copy(loading = false) } }
                .collect { list ->
                    _church.update { it.copy(loading = false, churches = list.sortedBy { c -> c.second.name.lowercase() }) }
                    // A church's code (v2 invite, 30-day TTL) stays resolvable while its owner or a leader uses the app.
                    for ((id, c) in list) if (c.inviteCode.isNotBlank() && (c.ownerUid == uid || uid in c.adminUids))
                        launch { repo.refreshInviteCode(c.inviteCode, "church", id) }
                }
        }
    }

    suspend fun createChurch(name: String): String? {
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return null }
        if (!_church.value.canStart) { notice("Starting a church space comes with the Church plan. Buy it on holysteps.org, then switch on your seat."); return null }
        val clean = name.trim().take(TogetherLimits.CHURCH_NAME).ifBlank { return null }
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        _church.update { it.copy(busy = true) }
        return try {
            val (id, code) = repo.createChurch(uid, display, clean)
            celebrate(RewardEvent(points = 0, title = "Church space ready. Invite code $code", emoji = "⛪", big = true))
            id
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "createChurch", e); notice("Couldn't create it. Check your connection and try again."); null
        } finally { _church.update { it.copy(busy = false) } }
    }

    suspend fun joinChurchByCode(code: String): String? {
        val uid = _state.value.firebaseUid.ifBlank { notice("Still connecting. Try again in a moment."); return null }
        val display = _state.value.firebaseDisplayName.ifBlank { defaultPublicName() }
        val complete = _state.value.user.canUse(Feature.CHURCH)
        _church.update { it.copy(busy = true) }
        return try {
            // Without Complete, the server lets a person in only while the church's own plan has a seat free.
            val id = if (complete) joinOrSay { repo.joinChurchByCode(uid, display, code) }
            else try { repo.joinChurchByCode(uid, display, code) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
            if (id != null && !complete) {
                // Joined on one of the church's seats: switch it on now, so this person has Complete through the church.
                // The server reads the plan's code (only leaders can see it) and checks this account is a member.
                // An older church with the code still on its doc, and an unreachable server: redeem the code directly.
                val seat = WebCheckout.takeChurchSeat(id)
                if (seat !is WebCheckout.ServerRedeem.Applied) repo.churchPlanCode(id).takeIf { it.isNotBlank() }?.let { redeemLicenseCode(it) }
                notice("You're in! Your church's plan is being switched on for you.")
            }
            if (id == null && !complete) showPaywall(PaywallReason.CHURCH)
            id
        } finally { _church.update { it.copy(busy = false) } }
    }

    fun selectChurch(churchId: String) {
        if (churchId.isBlank() || (churchId == _church.value.selectedId && churchJob?.isActive == true)) return
        churchJob?.cancel()
        _church.update { it.copy(selectedId = churchId, church = null, members = emptyList(), sermons = emptyList()) }
        _church.update { it.copy(plan = null, myCare = null, care = emptyList(), buddies = emptyList(), prayerSquares = emptyList()) }
        val uid = _state.value.firebaseUid
        churchJob = viewModelScope.launch {
            // What a leader sees (everyone's care choices, every pairing) follows the leader role as it changes.
            var careJob: kotlinx.coroutines.Job? = null
            var leaderSeen: Boolean? = null
            launch { repo.observeChurch(churchId).catch { }.collect { doc ->
                _church.update { it.copy(church = doc) }
                if (doc != null) refreshChurchPlan(churchId, doc)
                if (doc != null) syncChurchSteps(churchId, doc, force = false)
                val leader = doc?.isLeader(uid) == true
                if (doc != null && leader != leaderSeen) {
                    leaderSeen = leader
                    careJob?.cancel()
                    careJob = launch {
                        launch { repo.observeBuddies(churchId, uid, leader).catch { }.collect { b -> _church.update { it.copy(buddies = b) } } }
                        if (leader) launch { repo.observeChurchCare(churchId).catch { }.collect { c -> _church.update { it.copy(care = c) } } }
                        else _church.update { it.copy(care = emptyList()) }
                    }
                }
            } }
            launch { repo.observeChurchMembers(churchId).catch { }.collect { m -> _church.update { it.copy(members = m) } } }
            launch { repo.observeSermons(churchId).catch { }.collect { list -> _church.update { it.copy(sermons = list) } } }
            // The prayer map is this phone's own (PrayerMapLocal): other members' squares are no longer read.
            launch {
                var touched = false
                repo.observeMyCare(churchId, uid).catch { }.collect { mine ->
                    _church.update { it.copy(myCare = mine) }
                    // Opening the church is "being here": the last day only, nothing about what was done.
                    if (!touched && mine?.optIn == true && mine.lastActive != todayString()) {
                        touched = true
                        try { repo.setMyCare(churchId, uid, true, mine.name, todayString(), exists = true) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) {}
                    }
                }
            }
        }
    }

    // ── Church care (data/ChurchCare.kt) ────────────────────────────────────

    /** Ticks off (or un-ticks) a day of a sermon's week. A new sermon starts a new week. */
    fun markSermonDay(sermonId: String, day: Int, done: Boolean = true) {
        val churchId = _church.value.selectedId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { return }
        val mine = _church.value.members.firstOrNull { it.first == uid }?.second ?: return
        val start = if (mine.sermonId == sermonId) mine.sermonDays else 0
        val bits = if (done) SundayToWeek.withDone(start, day) else start and (1 shl day).inv()
        viewModelScope.launch {
            try {
                repo.setSermonWeek(churchId, uid, sermonId, bits)
                if (done && SundayToWeek.doneCount(bits) == SundayToWeek.DAYS) celebrate(RewardEvent(points = 0, title = "You lived Sunday's sermon all week", emoji = "🔥", big = true))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't save that. Check your connection.") }
        }
    }

    /** A new member ticks off (or un-ticks) one of their first steps. */
    fun setNewcomerStep(bit: Int, on: Boolean) {
        val churchId = _church.value.selectedId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { return }
        val mine = _church.value.members.firstOrNull { it.first == uid }?.second ?: return
        val path = if (on) mine.path or bit else mine.path and bit.inv()
        viewModelScope.launch {
            try { repo.setNewcomerPath(churchId, uid, path) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't save that. Check your connection.") }
        }
    }

    /** "Check on me if I go quiet": on or off. */
    fun setCheckOnMe(on: Boolean) {
        val churchId = _church.value.selectedId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { return }
        val name = _church.value.members.firstOrNull { it.first == uid }?.second?.displayName?.ifBlank { null }
            ?: _state.value.user.name.ifBlank { _state.value.firebaseDisplayName.ifBlank { defaultPublicName() } }
        val exists = _church.value.myCare != null
        viewModelScope.launch {
            try { repo.setMyCare(churchId, uid, on, name, todayString(), exists) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't change that right now. Check your connection.") }
        }
    }

    /** A leader reached out to someone who had gone quiet. */
    fun markCareChecked(memberUid: String) {
        val churchId = _church.value.selectedId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { return }
        viewModelScope.launch {
            try { repo.markCareChecked(churchId, memberUid, uid, todayString()) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't save that right now.") }
        }
    }

    /** A leader pairs two members as care buddies for twelve weeks. */
    suspend fun pairCareBuddies(aUid: String, bUid: String): Boolean {
        val churchId = _church.value.selectedId.ifBlank { return false }
        val uid = _state.value.firebaseUid.ifBlank { return false }
        if (aUid == bUid) return false
        val names = _church.value.members.toMap()
        return try {
            repo.createBuddies(churchId, CareBuddyDoc(aUid = aUid, aName = names[aUid]?.displayName.orEmpty().ifBlank { "Member" },
                bUid = bUid, bName = names[bUid]?.displayName.orEmpty().ifBlank { "Member" }, startDate = todayString(), createdBy = uid))
            true
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't pair them. Check your connection."); false }
    }

    fun markBuddyTalked(pairId: String) {
        val churchId = _church.value.selectedId.ifBlank { return }
        val b = _church.value.buddies.firstOrNull { it.first == pairId }?.second ?: return
        val today = todayString()
        viewModelScope.launch {
            try {
                repo.markBuddyCall(churchId, pairId, CareBuddies.markTalked(b, today), today)
                celebrate(RewardEvent(points = 0, title = "Thank you for checking in", emoji = "📞"))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't save that right now.") }
        }
    }

    fun endCareBuddies(pairId: String) {
        val churchId = _church.value.selectedId.ifBlank { return }
        viewModelScope.launch { try { repo.endBuddies(churchId, pairId) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't end it right now.") } }
    }

    /** A leader sets the prayer map's centre to where they are standing (rounded to about 100 m). */
    @android.annotation.SuppressLint("MissingPermission")
    fun setChurchCenterHere() {
        val churchId = _church.value.selectedId.ifBlank { return }
        val app = getApplication<android.app.Application>()
        if (!WalkRecorder.hasFineLocation(app)) { notice("Allow location for HolySteps, then try again from the church."); return }
        val lm = app.getSystemService(android.location.LocationManager::class.java)
        val loc = listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER, "fused")
            .mapNotNull { p -> try { lm?.getLastKnownLocation(p) } catch (_: Exception) { null } }
            .maxByOrNull { it.time }
        if (loc == null) { notice("Couldn't find where you are yet. Open a walk for a moment, then try again."); return }
        viewModelScope.launch {
            try {
                repo.setChurchCenter(churchId, ChurchCenter(PrayerMap.round(loc.latitude), PrayerMap.round(loc.longitude)))
                celebrate(RewardEvent(points = 0, title = "Prayer map centred on the church", emoji = "🗺️"))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't save that right now.") }
        }
    }

    /**
     * A prayer walk just ended: colour in the squares it crossed on each of my churches' prayer maps, ON THIS PHONE ONLY
     * (PrayerMapLocal). Nothing about the walk is uploaded (privacy promise: location never leaves the phone).
     */
    fun addPrayerWalkToChurches(route: List<RoutePoint>) {
        if (route.size < 2) return
        val today = todayString()
        viewModelScope.launch {
            var total = 0
            // The church list is only loaded once My church has been opened: read it now if it hasn't been.
            val uid = _state.value.firebaseUid.ifBlank { return@launch }
            val churches = _church.value.churches.ifEmpty {
                kotlinx.coroutines.withTimeoutOrNull(10_000L) { repo.observeMyChurches(uid).first() } ?: emptyList()
            }
            for ((id, c) in churches) {
                val center = c.center?.takeIf { it.valid() } ?: continue
                val squares = PrayerMap.squaresOf(center, route)
                if (squares.isEmpty()) continue
                total += PrayerMapLocal.add(getApplication(), id, center, squares, today)
            }
            if (total > 0) celebrate(RewardEvent(points = 0, title = "$total ${if (total == 1) "street square" else "street squares"} prayed over for your church", emoji = "🙏"))
        }
    }

    /** A leader asks to make the church plan bigger: the buyer gets an email to confirm and pay. */
    suspend fun requestChurchUpgrade(seats: Int): Boolean {
        val churchId = _church.value.selectedId.ifBlank { return false }
        _church.update { it.copy(busy = true) }
        return try {
            WebCheckout.requestChurchUpgrade(churchId, seats).fold({ sent ->
                celebrate(RewardEvent(points = 0, emoji = "📧", big = true,
                    title = "We emailed ${sent.sentTo.ifBlank { "the person who bought the plan" }} to confirm ${ChurchUpgrade.money(sent.nowCents)} today for $seats people"))
                true
            }, { notice(it.message ?: "Couldn't do that right now."); false })
        } finally { _church.update { it.copy(busy = false) } }
    }

    // A leader's private weekly check-in (kept on the phone only).
    private val _pastorCheckIns = MutableStateFlow<List<Pair<String, Int>>>(emptyList())
    val pastorCheckIns: StateFlow<List<Pair<String, Int>>> = _pastorCheckIns.asStateFlow()
    fun loadPastorCheckIns() { viewModelScope.launch { _pastorCheckIns.value = PastorCare.parse(dataStore.data.first()[PrefKeys.PASTOR_CHECKINS]) } }
    fun savePastorCheckIn(answer: Int) {
        viewModelScope.launch {
            var raw = ""
            dataStore.edit { p -> raw = PastorCare.add(p[PrefKeys.PASTOR_CHECKINS], todayString(), answer); p[PrefKeys.PASTOR_CHECKINS] = raw }
            _pastorCheckIns.value = PastorCare.parse(raw)
        }
    }

    /** A circle for pastors: the leader shares its code with pastor friends from other churches. */
    fun startPastorsCircle() {
        val t = HABIT_TEMPLATES.firstOrNull { it.id == "custom" } ?: return
        // Only a leader of one of their churches gets it free (the button only shows to leaders).
        val uid = _state.value.firebaseUid
        val leads = _church.value.church?.isLeader(uid) == true
        createHabitCircle(t, "Pastors' circle", "Check in and pray for one another", 0, pastors = leads)
    }

    /** Posts a sermon ([sermonId] blank) or saves changes to one. Returns true when saved. */
    suspend fun saveSermon(sermonId: String, title: String, speaker: String, date: String, passages: String, outline: String): Boolean {
        val st = _church.value
        val churchId = st.selectedId.ifBlank { return false }
        val uid = _state.value.firebaseUid.ifBlank { return false }
        val cleanTitle = title.trim().take(TogetherLimits.SERMON_TITLE).ifBlank { notice("Give the sermon a title."); return false }
        val existing = st.sermons.firstOrNull { it.first == sermonId }?.second
        val now = System.currentTimeMillis()
        val doc = SermonDoc(
            title = cleanTitle, speaker = speaker.trim().take(TogetherLimits.SPEAKER),
            date = date.takeIf { Regex("""\d{4}-\d{2}-\d{2}""").matches(it) } ?: todayString(),
            passages = passages.trim().take(TogetherLimits.PASSAGES), outline = outline.trimEnd().take(TogetherLimits.OUTLINE),
            // Who posted it and when stay as they were (firestore.rules checks it).
            createdBy = existing?.createdBy ?: uid, createdAt = existing?.createdAt ?: now, updatedAt = now
        )
        _church.update { it.copy(busy = true) }
        return try { repo.saveSermon(churchId, if (existing == null) "" else sermonId, doc); true }
        catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "saveSermon", e); notice("Couldn't save the sermon. Check your connection and try again."); false
        } finally { _church.update { it.copy(busy = false) } }
    }

    fun deleteSermon(sermonId: String) {
        val churchId = _church.value.selectedId.ifBlank { return }
        viewModelScope.launch { try { repo.deleteSermon(churchId, sermonId) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't remove it right now.") } }
    }

    /** Makes [memberUid] a leader, or not. Only the person who started the church can. */
    fun setChurchLeader(memberUid: String, leader: Boolean) {
        val st = _church.value
        val churchId = st.selectedId.ifBlank { return }
        val c = st.church ?: return
        val me = _state.value.firebaseUid
        if (me != c.ownerUid || memberUid == c.ownerUid) return
        val next = (if (leader) c.adminUids + memberUid else c.adminUids - memberUid).distinct().filter { it in c.memberUids }
        if (leader && next.size > TogetherLimits.CHURCH_LEADERS) { notice("A church can have up to ${TogetherLimits.CHURCH_LEADERS} leaders."); return }
        viewModelScope.launch { try { repo.setChurchLeaders(churchId, next) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't change that right now.") } }
    }

    fun renameChurch(name: String) {
        val churchId = _church.value.selectedId.ifBlank { return }
        val clean = name.trim().take(TogetherLimits.CHURCH_NAME).ifBlank { return }
        viewModelScope.launch { try { repo.renameChurch(churchId, clean) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't rename it right now.") } }
    }

    // ── Church plan and church challenge ──────────────────────────────────

    private var churchPlanCodeLoaded = ""
    private var planSponsorCode: String? = null

    /** "Your plan is a gift from Grace Chapel": the church name on the code this account redeemed, if it has one. */
    private var sharedPlanCode = ""
    private var sharedPlanAt = 0L
    /** The Couple/Family/Church plan this account is on (from its code): name and places used, re-read every few minutes. */
    private suspend fun refreshSharedPlan(code: String) {
        if (code.isBlank()) { if (_state.value.sharedPlan != null) _state.update { it.copy(sharedPlan = null) }; return }
        val now = System.currentTimeMillis()
        if (code == sharedPlanCode && now - sharedPlanAt < 5 * 60_000L) return
        val lic = runCatching { repo.readLicense(code) }.getOrNull() ?: return
        sharedPlanCode = code; sharedPlanAt = now
        val info = if (lic.maxRedemptions > 1 && !lic.revoked)
            SharedPlanInfo(lic.planLabel, code, lic.maxRedemptions, lic.redemptionCount.coerceAtLeast(1), lic.planId) else null
        _state.update { it.copy(sharedPlan = info) }
    }

    private suspend fun refreshPlanSponsor(code: String, force: Boolean = false) {
        if (!force && code == planSponsorCode) return
        planSponsorCode = code
        val name = if (code.isBlank()) "" else runCatching { repo.readLicense(code)?.sponsorName.orEmpty() }.getOrDefault("")
        _state.update { it.copy(planSponsor = name) }
    }

    /** A church leader shows the church's name to everyone on its plan (or takes it off with [clear]). */
    fun nameChurchPlan(clear: Boolean = false) {
        val churchId = _church.value.selectedId.ifBlank { return }
        if (_church.value.plan == null) return
        viewModelScope.launch {
            val r = WebCheckout.nameChurchPlan(churchId, clear)
            r.onSuccess { refreshChurchPlan(churchId, _church.value.church, force = true); refreshPlanSponsor(_state.value.planAccount.redeemedLicenseCode, force = true) }
            celebrate(RewardEvent(points = 0,
                title = r.fold({ if (it.isBlank()) "Church name taken off the plan." else "Members now see: a gift from $it" }, { it.message ?: "Couldn't save it." }),
                emoji = if (r.isSuccess) "⛪" else "⚠️"))
        }
    }

    /**
     * Reads the linked church plan's seats (again when the church changes, or when [force]). The plan's code is only
     * readable by the church's leaders (churches/{id}/private/plan), so the server answers for everyone, with the code
     * only for leaders. An older church that still has its code on the church doc is read directly if the server
     * can't be reached.
     */
    private suspend fun refreshChurchPlan(churchId: String, doc: ChurchDoc?, force: Boolean = false) {
        if (doc == null || !doc.hasPlan()) { churchPlanCodeLoaded = ""; _church.update { it.copy(plan = null) }; return }
        val key = churchId + "|" + doc.planCode + "|" + doc.planLinked
        if (!force && key == churchPlanCodeLoaded && _church.value.plan != null) return
        val fromServer = WebCheckout.churchPlanStatus(churchId)
        if (fromServer.isSuccess) {
            churchPlanCodeLoaded = key
            _church.update { it.copy(plan = fromServer.getOrNull()) }
            return
        }
        val code = doc.planCode.ifBlank { return }
        val lic = repo.readLicense(code) ?: return
        churchPlanCodeLoaded = key
        val me = _state.value.firebaseUid
        _church.update { it.copy(plan = ChurchPlanInfo(
            code = code, label = lic.planLabel.ifBlank { "Church plan" }, seats = lic.maxRedemptions.coerceAtLeast(1),
            seatsUsed = lic.redemptionCount.coerceAtLeast(0), revoked = lic.revoked, iHaveSeat = me.isNotBlank() && me in lic.redeemedByUids,
            sponsorName = lic.sponsorName
        )) }
    }

    /** A leader links the church plan bought on the website, so every member can switch on their seat here. */
    suspend fun linkChurchPlan(raw: String): Boolean {
        val churchId = _church.value.selectedId.ifBlank { return false }
        val code = normalizeLicenseCode(raw).ifBlank { notice("Type the code from your church plan's email."); return false }
        _church.update { it.copy(busy = true) }
        return try {
            val lic = repo.readLicense(code)
            when {
                lic == null -> { notice("That code wasn't found. Check it against your church plan's email."); false }
                lic.revoked -> { notice("That code has been switched off. Contact HolySteps support."); false }
                lic.maxRedemptions < 2 -> { notice("That's a code for one person. Link the code from a Church or Family plan."); false }
                else -> { repo.setChurchPlanCode(churchId, code); refreshChurchPlan(churchId, (_church.value.church ?: ChurchDoc()).copy(planLinked = true), force = true); true }
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "linkChurchPlan", e); notice("Couldn't link it. Check your connection and try again."); false
        } finally { _church.update { it.copy(busy = false) } }
    }

    /** One tap for a leader who already bought a Church/Family plan on this account: link that code, no typing. */
    fun linkMyChurchPlan() {
        val code = _state.value.sharedPlan?.takeIf { it.seats > 1 }?.code?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch { linkChurchPlan(code) }
    }

    fun unlinkChurchPlan() {
        val churchId = _church.value.selectedId.ifBlank { return }
        viewModelScope.launch {
            try { repo.setChurchPlanCode(churchId, ""); refreshChurchPlan(churchId, null) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't change that right now.") }
        }
    }

    /**
     * A member switches on their seat of the church's plan. The server does it (members can't read the plan's code);
     * an older church whose code is still on the church doc (or known to a leader) falls back to redeeming the code.
     */
    fun activateChurchSeat() {
        val churchId = _church.value.selectedId.ifBlank { return }
        val plan = _church.value.plan ?: return
        if (AppIntegrity.tampered) { _state.update { it.copy(licenseRedeemMessage = AppIntegrity.MESSAGE) }; return }
        _state.update { it.copy(licenseRedeeming = true, licenseRedeemMessage = null) }
        viewModelScope.launch {
            val r = WebCheckout.takeChurchSeat(churchId)
            val oldCode = plan.code.ifBlank { _church.value.church?.planCode.orEmpty() }
            if ((r is WebCheckout.ServerRedeem.Offline || r is WebCheckout.ServerRedeem.Failed) && oldCode.isNotBlank()) {
                _state.update { it.copy(licenseRedeeming = false) }
                redeemLicenseCode(oldCode)
            } else {
                val message = when (r) {
                    is WebCheckout.ServerRedeem.Applied -> when {
                        r.already -> "Your seat on the church plan is already on."
                        r.activeUntil > 0 -> "Your plan is on until ${longDate(r.activeUntil)}. 🎉"
                        else -> "Full access unlocked! 🎉"
                    }
                    is WebCheckout.ServerRedeem.Refused -> when (r.reason) {
                        "full" -> "Every seat on your church's plan is taken. Ask a leader about more seats."
                        "revoked" -> "Your church's plan is no longer valid. Ask a leader."
                        "lifetime" -> "Your account already has full access with no end date, so no seat was used."
                        "banned" -> "This account can't do that."
                        else -> "Couldn't switch on your seat. Ask a leader to check the church plan."
                    }
                    is WebCheckout.ServerRedeem.Offline -> "You're offline. Connect to the internet and try again."
                    is WebCheckout.ServerRedeem.Failed -> r.message
                }
                _state.update { it.copy(licenseRedeeming = false, licenseRedeemMessage = message, showPaywall = if (r is WebCheckout.ServerRedeem.Applied && !r.already) false else it.showPaywall) }
            }
            kotlinx.coroutines.delay(1_500)
            refreshChurchPlan(churchId, _church.value.church, force = true)
        }
    }

    /** A leader starts a challenge: from today for [weeks] weeks, toward [goalSteps] steps together. */
    suspend fun startChurchChallenge(title: String, goalSteps: Long, weeks: Int, season: Boolean = false): Boolean {
        val churchId = _church.value.selectedId.ifBlank { return false }
        val uid = _state.value.firebaseUid.ifBlank { return false }
        val today = todayString()
        val c = ChurchChallenge(
            title = title.trim().take(ChurchStats.CHALLENGE_TITLE).ifBlank { notice("Give the challenge a name."); return false },
            goalSteps = goalSteps.coerceIn(10_000L, ChurchStats.MAX_CHALLENGE_GOAL),
            startDate = today,
            // A season is forty days, in groups of five; a challenge is whole weeks.
            endDate = SeasonDates.plusDays(today, if (season) ChurchSeason.DAYS - 1 else weeks.coerceIn(1, 12) * 7 - 1),
            createdBy = uid, groups = season
        )
        _church.update { it.copy(busy = true) }
        return try {
            repo.setChurchChallenge(churchId, c)
            _church.value.church?.let { syncChurchSteps(churchId, it.copy(challenge = c), force = true) }
            true
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "startChurchChallenge", e); notice("Couldn't start it. Check your connection and try again."); false
        } finally { _church.update { it.copy(busy = false) } }
    }

    /** The Church Cup board (see ChurchCupBoard). */
    fun cupStandings(): kotlinx.coroutines.flow.Flow<CupStandings?> = repo.observeCupStandings()

    /** A leader enters (or takes out) the running church challenge in the Church Cup. Only the name and totals show. */
    fun setChurchCup(on: Boolean) {
        val churchId = _church.value.selectedId.ifBlank { return }
        val uid = _state.value.firebaseUid.ifBlank { return }
        val current = _church.value.church?.challenge ?: return
        viewModelScope.launch {
            try { repo.setChurchChallenge(churchId, current.copy(cup = on, createdBy = uid)) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't change that right now.") }
        }
    }

    fun endChurchChallenge() {
        val churchId = _church.value.selectedId.ifBlank { return }
        viewModelScope.launch {
            try { repo.setChurchChallenge(churchId, null) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't end it right now.") }
        }
    }

    /** Counts (or stops counting) this phone's steps toward the open church's totals. */
    fun setChurchStepSharing(on: Boolean) {
        val churchId = _church.value.selectedId.ifBlank { return }
        val c = _church.value.church ?: return
        val uid = _state.value.firebaseUid.ifBlank { return }
        viewModelScope.launch {
            dataStore.edit { p ->
                val ids = (p[PrefKeys.CHURCH_SHARE_IDS] ?: "").split(',').filter { it.isNotBlank() }.toMutableSet()
                if (on) ids += churchId else ids -= churchId
                p[PrefKeys.CHURCH_SHARE_IDS] = ids.joinToString(",")
            }
            try {
                if (on) syncChurchSteps(churchId, c, force = true, shareNow = true)
                else { repo.updateChurchMemberSteps(churchId, uid, false, "", 0L, "", 0L); churchStepsSent.remove(churchId) }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { notice("Couldn't change that right now. Check your connection.") }
        }
    }

    /** What was last sent per church, so the totals are only written when they changed. */
    private val churchStepsSent = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Sends this week's steps and the challenge total for [churchId] when this phone counts its steps there. */
    private suspend fun syncChurchSteps(churchId: String, church: ChurchDoc, force: Boolean, shareNow: Boolean = false) {
        val uid = _state.value.firebaseUid.ifBlank { return }
        if (!shareNow) {
            val ids = (dataStore.data.first()[PrefKeys.CHURCH_SHARE_IDS] ?: "").split(',')
            if (churchId !in ids) return
        }
        val s = _state.value
        val today = todayString()
        val history = s.groupStepHistory
        val week = currentWeekStart()
        if (AppIntegrity.tampered) return   // a changed copy of the app doesn't add to a church's totals
        val weekCounted = ChurchStats.stepsBetween(history, week, today).coerceAtMost(ChurchStats.MAX_WEEK_STEPS)
        val ch = church.challenge
        val chKey = if (ch != null && (ChurchStats.isRunning(ch, today) || ChurchStats.isOver(ch, today))) ch.startDate else ""
        val chCounted = if (ch != null && chKey.isNotEmpty()) ChurchStats.stepsBetween(history, ch.startDate, minOf(today, ch.endDate)).coerceAtMost(ChurchStats.MAX_CHALLENGE_STEPS) else 0L
        val sent = "$week:$weekCounted:$chKey:$chCounted"
        if (!force && churchStepsSent[churchId] == sent) return
        val app = getApplication<android.app.Application>()
        try {
            // Never more than the rules take for the days gone by, and signed when this phone holds a key.
            StepTrust.send(app) { signed ->
                val weekSteps = StepTrust.clip(app, weekCounted, week, StepTrust.WEEK_DAYS, signed)
                val chSteps = if (chKey.isEmpty()) 0L else StepTrust.clip(app, chCounted, chKey, StepTrust.MISSION_DAYS, signed)
                repo.updateChurchMemberSteps(churchId, uid, true, week, weekSteps, chKey, chSteps,
                    if (signed) StepTrust.sign(app, StepTrust.churchPayload(churchId, week, weekSteps, chKey, chSteps)) else null)
            }
            churchStepsSent[churchId] = sent
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "syncChurchSteps", e)
        }
    }

    /** Keeps the step totals fresh for every church this phone counts its steps for (every half hour while open). */
    private fun startChurchStepLoop() {
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(60_000)
                try {
                    val ids = (dataStore.data.first()[PrefKeys.CHURCH_SHARE_IDS] ?: "").split(',').filter { it.isNotBlank() }
                    if (ids.isNotEmpty() && _state.value.firebaseUid.isNotBlank()) {
                        for (id in ids) {
                            val doc = repo.observeChurch(id).first() ?: continue
                            syncChurchSteps(id, doc, force = false)
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
                kotlinx.coroutines.delay(29 * 60_000L)
            }
        }
    }

    /** Leaves the open church, or closes it for everyone when you started it. */
    suspend fun leaveOrCloseChurch(): Boolean {
        val st = _church.value
        val churchId = st.selectedId.ifBlank { return false }
        val uid = _state.value.firebaseUid.ifBlank { return false }
        return try {
            if (st.church?.ownerUid == uid) {
                repo.deleteChurch(churchId)
            } else {
                WebCheckout.leaveChurchSeat(churchId)   // free this member's church-plan seat first (best-effort, server-side)
                repo.leaveChurch(churchId, uid)
            }
            dataStore.edit { p -> p[PrefKeys.CHURCH_SHARE_IDS] = (p[PrefKeys.CHURCH_SHARE_IDS] ?: "").split(',').filter { it.isNotBlank() && it != churchId }.joinToString(",") }
            churchStepsSent.remove(churchId)
            churchJob?.cancel()
            _church.update { it.copy(selectedId = "", church = null, members = emptyList(), sermons = emptyList()) }
            true
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("AppViewModel", "leaveOrCloseChurch", e); notice("Couldn't do that right now. Check your connection and try again."); false
        }
    }

    override fun onCleared() {
        super.onCleared()
        com.holysteps.app.audio.SanctuaryEngine.onJourneyCompleted = null
        billingManager.endConnection()
        authManager.shutdown()
        com.holysteps.app.data.Account.beforeIdentityChange = null
        duelObserveJob?.cancel()
    }
}
