package com.holysteps.app.data

/**
 * The rules behind AppTelemetry (user monitoring, see the admin's monitoring contract), with no Android in them so they
 * are tested on a computer (AppTelemetryTest).
 */

/** Which screen key a NavHost route is sent as. Health-revealing screens are only ever sent as [HEALTH]. */
object ScreenKeys {
    const val HEALTH = "health"
    const val OTHER = "other"

    /** The server's allowlist. Anything else is stored as "other" there, and sent as [OTHER] from here. */
    val ALLOWLIST: Set<String> = setOf(
        "home", "faith", "bible", "bible_reader", "bible_studies", "journeys", "devotionals", "sermon", "prayer", "prayer_list", "prayer_garden",
        "verse_memory", "duels", "duel_challenge", "quiz", "hymns", "music", "sanctuary", "listen", "declarations", "sleep", "true_stories",
        "fitness", "walk", "workout", "form_coach", "programs", "challenges", "leagues", "rewards", "community", "circles",
        "testimonies", "church", "live_rooms", "profile", "settings", "plans", "paywall", "account", "backup", "link_computer",
        "search", "notifications", "onboarding", "signin", "wellness", "calm", "breathe", "mens", "womens", HEALTH, OTHER,
    )

    /**
     * Routes (their first part, before "/" or "?") that reveal health: Cycle and everything under it, pregnancy, postpartum
     * (New parents), the baby tracker, menopause (Vitality), the Women's and Men's mental health hubs, their talks and
     * tracks, Freedom, health readings, medicines, mood, Whole You / About you. [HEALTH_PREFIXES] catches new ones.
     */
    private val HEALTH_ROUTES = setOf(
        "cycle", "cycle_log", "cycle_headaches", "cycle_circles", "symptom_severity", "skin_journal", "her_cycle", "partner_coaching",
        "women_care", "preg_tools", "new_parents", "np_helpers", "np_nights", "np_sessions", "np_session", "np_safety", "baby",
        "vitality", "mind", "mind_talks", "mind_tracks", "mind_track", "men_mood", "men_care",
        "blood_pressure", "bp_cuff", "numbers", "temperature", "headaches", "body", "trends", "health_connect", "calm_check", "food_water",
        "weekly_report", "health_helper", "about_you", "whole_you", "check_in", "daily_truth", "doctor_summary", "outcome_journey",
        // The men's health hub (age-aware checkups, energy and practical health guidance). It was the one health area
        // that still reached the screen timeline, as "mens" — the privacy policy says EVERY health area is never
        // recorded, so it belongs here with the rest. keyFor checks isHealthBase before the KEYS map, so the
        // "mens_health" to "mens" entry below is now unreachable and kept only so the route stays documented.
        "mens_health",
        // Teen Mode's My Cycle, Teen Body & Mind and its content packs (puberty, body image, sleep).
        "teen_cycle", "teen_body", "teen_pack", "teen_item",
        // Freedom for teens (habits and addiction), masked like the adult Freedom.
        "teen_freedom",
    )
    private val HEALTH_PREFIXES = listOf(
        "cycle", "freedom", "preg", "np_", "baby", "menopause", "postpartum", "mind_", "mood", "symptom", "medic",
        "doctor", "whole_you", "health", "blood", "glucose", "weight", "heart", "migraine", "headache", "period",
    )

    /** Everything else, by route. A route not here is [OTHER]. */
    private val KEYS: Map<String, String> = mapOf(
        "home" to "home", "onboarding" to "onboarding", "walk" to "fitness", "mens_health" to "mens",
        "account" to "account", "backup" to "backup", "bring_data" to "backup", "link_computer" to "link_computer",
        "devotional" to "devotionals", "rewards" to "rewards", "profile" to "profile", "wellness_profile" to "profile", "search" to "search",
        "app_update" to "settings", "legal" to "settings", "trust" to "settings", "local_privacy" to "settings", "app_lock" to "settings", "imprint" to "settings", "rhythms" to "settings",
        "my_reminders" to "notifications", "pricing" to "plans", "join" to "community",
        "prayer_list" to "prayer_list", "verses" to "verse_memory", "pray_about" to "prayer", "breath_prayer" to "prayer",
        "prayer_garden" to "prayer_garden", "fasting" to "faith", "tradition_practice" to "faith",
        "bible" to "bible_reader", "bible_highlights" to "bible", "reading_together" to "bible", "ancient" to "bible",
        "bible_studies" to "bible_studies", "bible_hard_days" to "bible_studies", "bible_quiz" to "quiz",
        "sermon_notes" to "sermon", "bible_sermons" to "sermon", "sermon_topics" to "sermon", "true_stories" to "true_stories",
        "church" to "church", "duels" to "duels", "duel_challenge" to "duel_challenge", "testimony_wall" to "testimonies", "live_room" to "live_rooms",
        "music" to "music", "music_mine" to "music", "music_hymns" to "hymns",
        "sleep" to "sleep", "breath_pace" to "breathe",
        // Kids profiles are never named (COPPA, teen legal package §4.1): "kids" and "kids_mode" are OTHER.
        "spatial_sanctuary" to "sanctuary",
        "walk_session" to "walk", "walk_live" to "walk", "treadmill" to "walk", "walk_summary" to "walk", "walk_stats" to "walk", "step_milestone" to "walk", "walk_tracking" to "walk", "map_privacy" to "walk",
        "prayer_walk" to "walk", "mindful_walk" to "walk", "journeys" to "journeys", "bible_walk" to "walk", "season" to "walk",
        "safety" to "walk", "adaptive_coach" to "fitness", "coach" to "workout", "coach_routine" to "workout",
        "strength_log" to "workout", "form_coach" to "form_coach", "programs" to "programs", "program" to "programs",
        "challenges" to "challenges", "family_relay" to "challenges", "leagues" to "leagues", "faith_leagues" to "leagues",
        "habit_circles" to "circles", "faith_family" to "community",
        "teen_mode" to "settings", "teen_plans" to "plans", "teen_family" to "plans", "teen_youth" to "faith",
        "teen_walk_pray" to "walk", "teen_phone_fast" to "faith", "teen_seasons" to "faith",
    )

    /** The first part of a route: "sanctuary/{id}" and "walk_live?go={go}" give "sanctuary" and "walk_live". */
    fun base(route: String?): String = route.orEmpty().substringBefore('?').substringBefore('/').trim().lowercase()

    fun isHealthBase(base: String): Boolean = base in HEALTH_ROUTES || HEALTH_PREFIXES.any { base.startsWith(it) }

    /**
     * Pure: the key a NavHost [route] is sent as. [faith]: the Faith tab and the chat are "wellness" in Wellness mode, and
     * the Listen screen "calm". [arg] gives a route argument by name (the session id of "sanctuary/{id}").
     */
    fun keyFor(route: String?, faith: Boolean = true, arg: (String) -> String? = { null }): String {
        val b = base(route)
        if (b.isEmpty()) return OTHER
        if (isHealthBase(b)) return HEALTH
        return when (b) {
            "sanctuary" -> sessionKey(arg("id"))
            "faith", "chat" -> if (faith) "faith" else "wellness"
            "audio" -> if (faith) "listen" else "calm"
            else -> KEYS[b] ?: OTHER
        }
    }

    /**
     * A Sanctuary session ("sanctuary/{id}"): never its name. Mental health audio, Freedom, new parents' sessions and the
     * cycle and menopause sessions are [HEALTH]; declarations, sermons, true stories, sleep, kids' stories and breathing
     * have their own keys; the rest is "sanctuary".
     */
    fun sessionKey(id: String?): String {
        val j = id?.trim().orEmpty()
        if (j.isEmpty()) return "sanctuary"
        if (isFreedomJourney(j) || j.startsWith("np_") || MindLibrary.byId(j) != null) return HEALTH
        if (Declarations.isDeclaration(j)) return "declarations"
        if (j.startsWith("breath_") || j.startsWith("wbreath_")) return "breathe"
        if (j.startsWith("sermon_hope_") || HopeStories.byId(j) != null) return "true_stories"
        if (j.startsWith("sermon_") || j.startsWith("lib_sermon_")) return "sermon"
        if (j.startsWith("lib_kids_story_")) return OTHER
        val journey = sanctuaryJourneyById(j)
        return when (journey?.moment) {
            SanctuaryMoment.CYCLE, SanctuaryMoment.MENOPAUSE -> HEALTH
            SanctuaryMoment.KIDS -> OTHER
            else -> if (SleepLibrary.isSleep(j)) "sleep" else "sanctuary"
        }
    }

    /** Any key that isn't on the allowlist goes as [OTHER]. */
    fun allowed(key: String): String = if (key in ALLOWLIST) key else OTHER
}

/** Screen events waiting to be sent: oldest first, at most [cap] (the oldest go first when full). Thread-safe. */
class ScreenBatch(private val cap: Int = 500) {
    private val events = ArrayDeque<Pair<String, Long>>()

    val size: Int @Synchronized get() = events.size

    /** The same screen again within two seconds (a re-tap, a redraw) is one event. */
    @Synchronized fun add(key: String, t: Long) {
        val last = events.lastOrNull()
        if (last != null && last.first == key && t - last.second in 0L until 2_000L) return
        events.addLast(key to t)
        while (events.size > cap) events.removeFirst()
    }

    /** Takes up to [max] of the oldest events to send. */
    @Synchronized fun take(max: Int): List<Pair<String, Long>> {
        val n = minOf(max, events.size)
        return List(n) { events.removeFirst() }
    }

    /** A post that failed: its events go back in front, in order, to be tried again. */
    @Synchronized fun putBack(batch: List<Pair<String, Long>>) {
        batch.asReversed().forEach { events.addFirst(it) }
        while (events.size > cap) events.removeFirst()
    }

    @Synchronized fun clear() = events.clear()
}

/** When to say hello, and what the phone is, as pure functions. */
object TelemetryRules {
    const val RESUME_AFTER_MS = 30 * 60_000L

    /**
     * The hello's "Share app activity with HolySteps" fields: `activity` (the switch) on every hello, and `activitySetAt`
     * (when the person last flipped it, in ms) only once they have. The server keeps no screens while it is false and
     * deletes the ones it kept; a missing time leaves an older "no" (the old "Share how I use HolySteps") in place.
     */
    fun putActivity(o: org.json.JSONObject, on: Boolean, setAt: Long?): org.json.JSONObject {
        o.put("activity", on)
        if (setAt != null && setAt > 0) o.put("activitySetAt", setAt)
        return o
    }

    /**
     * Pure: the hello for coming to the foreground, or null. The first time in this process (a cold start) it is "launch",
     * or "update" on the first launch of a new version ([savedBuild] is the build the server last heard from, null on the
     * very first launch); after 30+ minutes away it is "resume".
     */
    fun foregroundEvent(coldStart: Boolean, savedBuild: Int?, build: Int, awayMs: Long?): String? = when {
        coldStart -> if (isUpdate(savedBuild, build)) "update" else "launch"
        awayMs != null && awayMs >= RESUME_AFTER_MS -> "resume"
        else -> null
    }

    /** Pure: a different version than the last one the server heard from (never on the very first launch). */
    fun isUpdate(savedBuild: Int?, build: Int): Boolean = savedBuild != null && savedBuild != build

    /** Pure: how long to wait before try [failures] + 1: 30 s, 2 min, 8 min. */
    fun backoffMs(failures: Int): Long = 30_000L shl (2 * (failures - 1).coerceIn(0, 4))

    /** Pure: Firebase Test Lab and Google Play's pre-launch report set Settings.System "firebase.test.lab" to "true". */
    fun isTestLab(settingValue: String?): Boolean = settingValue?.trim().equals("true", ignoreCase = true)

    /** Pure: the usual signs of an emulator in android.os.Build (generic builds, sdk_gphone, goldfish/ranchu, Genymotion). */
    fun looksLikeEmulator(fingerprint: String?, model: String?, manufacturer: String?, brand: String?, device: String?, product: String?, hardware: String?): Boolean {
        val fp = fingerprint.orEmpty().lowercase(); val mo = model.orEmpty().lowercase(); val ma = manufacturer.orEmpty().lowercase()
        val br = brand.orEmpty().lowercase(); val de = device.orEmpty().lowercase(); val pr = product.orEmpty().lowercase(); val hw = hardware.orEmpty().lowercase()
        return fp.startsWith("generic") || fp.startsWith("unknown") || "emulator" in fp || "/sdk_gphone" in fp ||
            "google_sdk" in mo || "emulator" in mo || "android sdk built for" in mo || mo.startsWith("sdk_gphone") ||
            "genymotion" in ma || (br.startsWith("generic") && de.startsWith("generic")) ||
            pr == "google_sdk" || pr.startsWith("sdk_") || pr == "sdk" || "emulator" in pr || "simulator" in pr || pr.startsWith("vbox") ||
            hw == "goldfish" || hw == "ranchu" || "vbox" in hw
    }

    /** Pure: where the app came from: Google Play, Galaxy Store, or anything else (a file, a browser, adb). */
    fun installerKey(installerPackage: String?): String = when (installerPackage) {
        "com.android.vending" -> "play"
        "com.sec.android.app.samsungapps" -> "galaxy"
        else -> "sideload"
    }

    /**
     * Pure: is the screen timeline on? [saved] is this switch's own answer (null: never touched), [oldChoice] the old
     * "Share how I use HolySteps" answer. Off unless the person said yes (privacy promise: off by default).
     */
    fun timelineOn(saved: Boolean?, oldChoice: Boolean?): Boolean = saved ?: (oldChoice == true)

    /** Pure: the model's friendly name for the hello, from the model code alone (never the phone's own name). */
    fun modelName(manufacturer: String?, model: String?): String? = friendlyName(manufacturer, model, null)

    /** Pure: a tablet is 600 dp or wider at its narrowest. */
    fun deviceClass(smallestScreenWidthDp: Int): String = if (smallestScreenWidthDp >= 600) "tablet" else "phone"

    /** Galaxy phones' model codes (the region letter dropped), for a name people know. */
    private val GALAXY = listOf(
        "SM-S938" to "Galaxy S25 Ultra", "SM-S937" to "Galaxy S25 Edge", "SM-S936" to "Galaxy S25+", "SM-S931" to "Galaxy S25",
        "SM-S928" to "Galaxy S24 Ultra", "SM-S926" to "Galaxy S24+", "SM-S921" to "Galaxy S24", "SM-S721" to "Galaxy S24 FE",
        "SM-S918" to "Galaxy S23 Ultra", "SM-S916" to "Galaxy S23+", "SM-S911" to "Galaxy S23", "SM-S711" to "Galaxy S23 FE",
        "SM-S908" to "Galaxy S22 Ultra", "SM-S906" to "Galaxy S22+", "SM-S901" to "Galaxy S22",
        "SM-F966" to "Galaxy Z Fold7", "SM-F956" to "Galaxy Z Fold6", "SM-F946" to "Galaxy Z Fold5",
        "SM-F766" to "Galaxy Z Flip7", "SM-F741" to "Galaxy Z Flip6", "SM-F731" to "Galaxy Z Flip5",
    )
    private val BRANDS = listOf("galaxy", "pixel", "oneplus", "moto", "xperia", "redmi", "poco", "xiaomi", "oppo", "vivo",
        "nokia", "nothing", "honor", "huawei", "tcl", "zte", "realme", "nord", "lg", "asus", "rog")

    /**
     * Pure: a friendly name for the phone ("Galaxy S25 Ultra"), or null. Known Galaxy codes first, then Pixels (whose
     * model already is the name), then the phone's own "device name" setting, but only when it reads like a model name:
     * people often rename their phone after themselves ("Sam's S25"), and a person's name is never sent.
     */
    fun friendlyName(manufacturer: String?, model: String?, settingsName: String?): String? {
        val m = model.orEmpty().trim()
        GALAXY.firstOrNull { (code, _) -> m.startsWith(code, ignoreCase = true) }?.let { return it.second }
        if (m.startsWith("Pixel", ignoreCase = true)) return m
        val s = settingsName?.trim().orEmpty()
        if (s.length !in 2..40 || Regex("['’]s\\b|@|\\bmy\\b", RegexOption.IGNORE_CASE).containsMatchIn(s)) return null
        val lower = s.lowercase()
        val brandFirst = BRANDS.any { lower.startsWith(it) } || (manufacturer.orEmpty().isNotBlank() && lower.startsWith(manufacturer!!.lowercase()))
        return if (brandFirst || (m.isNotEmpty() && lower.contains(m.lowercase()))) s else null
    }
}
