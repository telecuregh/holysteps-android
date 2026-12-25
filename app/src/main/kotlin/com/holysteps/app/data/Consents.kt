package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject

/**
 * Consents at first use (CONSENT-TEXTS.md B1, B2, B4, B6; IN-APP-STRINGS.md 8), kept only on this phone, sealed:
 * each record is {on, day, version}. Nothing about them is sent anywhere. Turning one off acts right away on this phone.
 * Teen Mode uses the teen variant of B1 (cycle, mood and sleep only).
 */
object Consents {
    private const val FILE = "hs_consents"

    /** A wellness area (B1): its key, names and what it keeps (EN; the i18n packs carry ES). */
    data class Area(val id: String, val name: String, val data: String, val use: String, val routes: Set<String>)

    val AREAS: List<Area> = listOf(
        Area("cycle", "Cycle", "period dates, flow, symptoms, mood, birth control reminders, fertility signs and temperatures",
            "predict your next period and fertile days, and remind you", setOf("cycle", "cycle_log", "cycle_headaches", "her_cycle", "symptom_severity", "women_care", "teen_cycle")),
        Area("pregnancy", "Pregnancy & postpartum", "pregnancy week, test results, symptoms, kick counts, contractions, appointments, postpartum mood check-ins, pregnancy-loss records",
            "show your week, track what you log, and remind you", setOf("preg_tools", "new_parents", "np_helpers", "np_nights", "np_sessions", "np_session", "np_safety")),
        Area("mind", "Mood check-ins", "mood ratings and check-in answers", "show your patterns over time (a wellness reflection, not a diagnosis)",
            setOf("mind", "mind_talks", "mind_tracks", "mind_track", "men_mood", "check_in")),
        Area("body", "Body & energy", "the conditions you choose, daily energy, pain, sleep and mood ratings, symptoms, doses, notes",
            "adjust your step goal and show your trends", setOf("body", "body_energy", "whole_you", "about_you")),
        Area("bp", "Blood pressure", "readings you type in from your cuff", "keep a log to share with your doctor if you want", setOf("blood_pressure", "numbers")),
        Area("temp", "Temperature", "temperatures you type in or bring from a thermometer, ring or watch", "keep a temperature log", setOf("temperature")),
        Area("headache", "Headache diary", "headache days, intensity, triggers and notes (and, if you allow location, the weather near you, from Open-Meteo, using a location rounded to about 11 km)",
            "show what your headache days have in common", setOf("headaches")),
        Area("sleepsounds", "Sleep sounds", "cough and snore counts made from the microphone overnight (the sound never leaves the phone)", "show your nightly counts", setOf("sleep_sounds")),
        Area("calm", "Calm Check", "heart rate and heart-rate variability measured with your camera and fingertip", "give a wellness estimate (not for medical use)", setOf("calm_check")),
        Area("baby", "Baby tracker", "your baby's name, birth date, sex, feeds, pumping, sleep, diapers, measurements, milestones, notes", "track and remind you", setOf("baby")),
        Area("wearables", "Rings & watches", "the Health Connect types you allow (steps, workouts, sleep, heart rate, HRV, blood oxygen, temperature)",
            "show today's summary and, if \"Steps\" is on, raise your step count to match your ring or watch", setOf("health_connect", "wearables")),
    )

    const val FAITH = "consent.faith.v2"
    const val WALL = "consent.prayerwall.v2"
    fun areaKey(id: String) = "consent.collect.$id.v1"

    /** Pure: the area a screen route belongs to (null = no consent needed). Tested. */
    fun areaForRoute(route: String?): Area? {
        val base = route?.substringBefore('?')?.substringBefore('/')?.lowercase() ?: return null
        return AREAS.firstOrNull { base in it.routes }
    }

    // ── Texts (EN; ES in the i18n packs) ────────────────────────────────────

    const val TITLE_T = "Keep your {0} logs on this phone?"
    const val TITLE_TEEN_T = "Keep your {0} notes on this phone?"
    const val BODY_T = "What: {0}.\n\nWhy: to run {1} for you: {2}.\n\nWhere it goes: it stays on this phone, encrypted. It leaves only if you turn on encrypted backup (locked with your recovery code) or choose to share it, and we'll ask you first. HolySteps never sells it and never sends it to AI.\n\nStop any time: Profile → Privacy → Consents. You can also delete these logs there."
    const val BODY_TEEN = "They stay only on this phone. HolySteps never gets them, and nobody else sees them, not even your parents, unless you show them. Never sold.\n\nYou can turn this off and delete everything in Teen settings → My data."
    const val YES_T = "Yes, use {0}"

    fun title(a: Area, teen: Boolean) = (if (teen) TITLE_TEEN_T else TITLE_T).replace("{0}", a.name)
    fun body(a: Area, teen: Boolean): String = if (teen) BODY_TEEN else BODY_T.replace("{0}", a.data).replace("{1}", a.name).replace("{2}", a.use)
    fun yes(a: Area, teen: Boolean) = if (teen) "Yes" else YES_T.replace("{0}", a.name)
    const val NOT_NOW = "Not now"

    const val FAITH_TITLE = "Use your faith choices in HolySteps?"
    const val FAITH_BODY = "Faith mode remembers what you tell us about your faith (your tradition and faith walk) and your prayer, Bible-reading and devotional history, to personalize devotionals, plans and reminders. This is information about your religious beliefs.\n\nIt stays on this phone. It leaves only inside your encrypted backup, or if you share in a group or post on the Prayer Wall, and we'll ask you separately for those. Never sold.\n\nYou can withdraw at any time in Profile → Privacy → Consents. HolySteps then switches to Wellness mode, which has no faith content."
    const val FAITH_YES = "Use Faith mode"
    const val FAITH_NO = "Use Wellness mode instead"

    const val WALL_TITLE = "Post on the public Prayer Wall?"
    const val WALL_BODY = "Prayer Wall posts are public: anyone using HolySteps can read them, and so can our moderators. They aren't end-to-end encrypted.\n\nWhat you write shows your faith and may include health or other personal details you choose to add. Use a display name that doesn't identify you if you prefer, and leave out anything you want to keep private.\n\nKept: 7 days at most, then deleted. You can delete a post sooner.\n\nStop any time: delete your posts, or withdraw in Profile → Privacy → Consents."
    const val WALL_YES = "I understand, post"

    const val SCREEN_TITLE = "Your consents"
    const val SCREEN_INTRO = "Everything you've allowed HolySteps to use, and everything you've signed. Turning a switch off is always as easy as turning it on, and it takes effect right away on this phone."
    const val DELETE_ASK = "Delete these logs from this phone too?"
    const val DELETE = "Delete"
    const val KEEP = "Keep them, turn off"

    /** The first Prayer Wall post waiting on B4 (the dialog runs it on "I understand, post"). */
    val wallAsk = kotlinx.coroutines.flow.MutableStateFlow<(() -> Unit)?>(null)

    // ── Records ─────────────────────────────────────────────────────────────

    private fun p(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)

    data class Record(val on: Boolean, val day: String)

    fun get(ctx: Context, key: String): Record? = runCatching {
        p(ctx).getString(key, null)?.let { JSONObject(it) }?.let { Record(it.optBoolean("on"), it.optString("day")) }
    }.getOrNull()

    /** True once the person said yes (and hasn't withdrawn). */
    fun allowed(ctx: Context, key: String): Boolean = get(ctx, key)?.on == true

    fun set(ctx: Context, key: String, on: Boolean) {
        p(ctx).edit().putString(key, JSONObject().put("on", on).put("day", java.time.LocalDate.now().toString()).toString()).apply()
    }

    fun restoreLocalFaith(ctx: Context, saved: JSONObject) {
        if (get(ctx, FAITH) != null || saved.opt("on") !is Boolean || saved.optString("day").isBlank()) return
        p(ctx).edit().putString(FAITH, saved.toString()).apply()
    }

    fun recordTerms(ctx: Context, version: String) { set(ctx, "terms.$version", true) }

    fun all(ctx: Context): Map<String, Record> = p(ctx).all.keys.filter { it.startsWith("consent.") }.mapNotNull { k -> get(ctx, k)?.let { k to it } }.toMap()

    /** Deletes an area's logs on this phone, where the app has a way to (Cycle today); false when it doesn't. */
    fun deleteAreaData(ctx: Context, id: String): Boolean = when (id) {
        "cycle" -> { runCatching { CycleDataFiles.deleteAll(ctx) }; true }
        else -> false
    }
}
