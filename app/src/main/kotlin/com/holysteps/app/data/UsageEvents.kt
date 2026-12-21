package com.holysteps.app.data

import java.security.MessageDigest
import org.json.JSONObject

/**
 * The pure rules of the v2 anonymous usage counts (analytics-events.md; server src/localOnly/metricsCore.ts, web client
 * webapp/src/metrics.ts). No Android in here, so every rule is tested on a computer. The lists below must stay equal to
 * the server's (UsageEventsTest keeps a copy of the server validator and checks them).
 *
 * Nothing here is an id, and nothing is anything a person typed: only fixed names from these lists.
 */
object UsageEvents {
    val FEATURES: List<String> = (
        "home faith_tab fitness_tab wellness_tab profile settings search plans backup privacy trust how kids web_limits " +
        "bible listen journal prayer_list fasting devotion verses verse_memory reading_plan prayer_guide comfort declare quiz " +
        "chat duels church prayerwall readtogether familyrelay garden spirit tradition sermon stories studies " +
        "bible_walk bible_map ancient journeys audio_sanctuary music hymns faith_family report " +
        "walks fitness pedometer wearables leagues habitcircles prayer_walk safety form_coach workouts programs treadmill challenges " +
        "freedom mind mindlib sleep light cycle cyclecircles skin men wtools bp headache helper family " +
        "teen reminders rewards community groups live widgets explain").split(" ")
    val FEATURE_SET: Set<String> = FEATURES.toSet()

    /** Wellness areas: "open" is a 0/1 flag a day; never "use", never an hour of day. */
    val HEALTH: Set<String> = "freedom mind mindlib sleep light cycle cyclecircles skin men wtools bp headache helper family wellness_tab".split(" ").toSet()

    /** The app's own frame: not "a feature" for the first-feature steps. */
    val FRAME: Set<String> = "home faith_tab fitness_tab wellness_tab profile settings search plans backup privacy trust how kids web_limits explain".split(" ").toSet()

    val ROUTES: Set<String> = "relay rooms ai web_plan sub content config push launch integrity other".split(" ").toSet()
    val STEPS: Set<String> = "first_open notice_ok first_feature three_features first_backup first_reminder first_plans_view first_checkout first_paid linked_phone".split(" ").toSet()
    val PLAN_GROUPS: Set<String> = "faith fitness cycle wellness complete family church other".split(" ").toSet()
    val KINDS: Set<String> = "open use first lock plans checkout buy err slow fail step ckplan buyplan".split(" ").toSet()

    const val MAX_VALUE = 999
    const val MAX_EV = 300
    const val MAX_HR = 300
    const val SLOW_MS = 1500L
    const val ATTRIBUTION_MS = 2 * 86_400_000L
    const val METRICS_PATH = "/holysteps/api/metrics/daily"

    /** The list an event kind's id must be on (null = a feature id). */
    fun idOk(kind: String, id: String): Boolean = when (kind) {
        "fail" -> id in ROUTES
        "step" -> id in STEPS
        "ckplan", "buyplan" -> id in PLAN_GROUPS
        in KINDS -> id in FEATURE_SET
        else -> false
    }

    /** Whether an event is stored as a 0/1 flag for the day. */
    fun isFlag(kind: String, id: String): Boolean = (kind == "open" && id in HEALTH) || kind == "first" || kind == "step"

    /** Wellness areas never get a "use" event. */
    fun allowedEvent(kind: String, id: String): Boolean = idOk(kind, id) && !(kind == "use" && id in HEALTH)

    // ── Route to feature (ONE id per screen; null = not sent) ─────────────────────────────────────────────────

    private val CYCLE_BASES = setOf("cycle", "cycle_log", "cycle_headaches", "symptom_severity", "her_cycle", "partner_coaching", "teen_cycle", "women_care")

    /** Pure: the feature id of a navigation route (null for a Kids Profile screen and for screens with no fitting id). */
    fun featureForRoute(route: String?): String? {
        val b = (route ?: return null).substringBefore('?').substringBefore('/').lowercase()
        if (b.isBlank() || b.startsWith("kids")) return null
        return when {
            b == "home" -> "home"
            b == "faith" -> "faith_tab"
            b == "walk" -> "fitness_tab"
            b == "settings" -> "settings"
            b == "profile" || b == "account" -> "profile"
            b == "search" -> "search"
            b == "plans" || b == "paywall" || b == "pricing" || b == "teen_plans" -> "plans"
            b == "backup" || b == "bring_data" || b == "link_computer" -> "backup"
            b == "local_privacy" || b == "map_privacy" || b == "app_lock" -> "privacy"
            b == "trust" -> "trust"
            b == "how_it_works" -> "how"
            b == "legal" || b == "imprint" || b == "app_update" || b == "rhythms" -> "settings"
            b == "rewards" -> "rewards"
            b == "my_reminders" || b == "reminders" || b == "wake_alarm" -> "reminders"
            b.startsWith("live") -> "live"
            b.startsWith("widget") -> "widgets"
            // Wellness areas (before the general rules, as in the server's "HEALTH" idea)
            b == "breath_pace" -> "mind"
            b == "temperature" || b == "habits" || b == "numbers" || b == "food_water" || b == "about_you" -> "wtools"
            b == "cycle_circles" -> "cyclecircles"
            b in CYCLE_BASES || b == "cycle" -> "cycle"
            b.startsWith("baby") || b.startsWith("np_") || b == "new_parents" || b.startsWith("preg") -> "family"
            b.startsWith("freedom") || b == "teen_freedom" -> "freedom"
            b.startsWith("sleep") -> "sleep"
            b == "morning_light" -> "light"
            b == "mindful_walk" -> "walks"
            b == "mood" || b.startsWith("mind") -> "mind"
            b.startsWith("headache") || b == "cycle_headaches" -> "headache"
            b.startsWith("bp") || b == "blood_pressure" -> "bp"
            b.startsWith("skin") -> "skin"
            b.startsWith("men_") || b == "mens_health" -> "men"
            b == "health_helper" -> "helper"
            b == "health_connect" -> "wearables"
            ScreenKeys.isHealthBase(b) -> "wellness_tab"
            // Faith
            b == "bible_walk" -> "bible_walk"
            b == "bible_map" -> "bible_map"
            b == "bible_studies" || b == "bible_hard_days" -> "studies"
            b == "bible_sermons" -> "sermon"
            b == "bible_quiz" || b == "quiz" -> "quiz"
            b.startsWith("bible") -> "bible"
            b.startsWith("listen") || b == "audio" -> "listen"
            b.startsWith("sermon") -> "sermon"
            b == "devotionals" || b == "devotional" -> "devotion"
            b == "journeys" || b == "season" -> "journeys"
            b == "verses" || b == "verse_memory" -> "verse_memory"
            b.startsWith("reading_plan") -> "reading_plan"
            b == "reading_together" -> "readtogether"
            b == "prayer_walk" -> "prayer_walk"
            b == "prayer_garden" -> "garden"
            b == "prayer_wall" -> "prayerwall"
            b.startsWith("prayer") || b == "pray_about" || b == "breath_prayer" -> "prayer_list"
            b == "testimonies" || b == "testimony_wall" -> "prayerwall"
            b == "duels" || b == "duel_challenge" -> "duels"
            b == "music_hymns" || b == "hymns" -> "hymns"
            b == "music" || b == "music_mine" -> "music"
            b == "sanctuary" || b == "spatial_sanctuary" -> "audio_sanctuary"
            b == "declarations" -> "declare"
            b == "true_stories" -> "stories"
            b == "fasting" -> "fasting"
            b == "tradition_practice" -> "tradition"
            b == "ancient" -> "ancient"
            b == "faith_family" -> "faith_family"
            b == "chat" -> "chat"
            b == "journal" -> "journal"
            b == "church" -> "church"
            // Fitness
            b == "year_review" -> "report"
            b == "step_milestone" -> "walks"
            b == "adaptive_coach" -> "workouts"
            b == "walk_safety" || b.startsWith("safety") -> "safety"
            b.startsWith("walk") || b == "mindful_walk" -> "walks"
            b.startsWith("workout") || b == "coach" || b == "coach_routine" || b == "strength_log" -> "workouts"
            b == "programs" || b == "program" -> "programs"
            b == "treadmill" -> "treadmill"
            b == "challenges" -> "challenges"
            b == "leagues" || b == "faith_leagues" -> "leagues"
            b == "form_coach" -> "form_coach"
            // Community
            b == "community" -> "community"
            b == "family_relay" -> "familyrelay"
            b == "habit_circles" -> "habitcircles"
            b == "circles" || b == "join" || b.endsWith("_group") -> "groups"
            b.startsWith("teen") -> "teen"
            else -> null
        }
    }

    /** Pure: the feature a counter's "use" belongs to (counters that mean something was saved or done). */
    fun useFeatureForCounter(counter: String): String? = when (counter) {
        "bible_read" -> "bible"
        "sermon_played" -> "sermon"
        "audio_sanctuary_played" -> "audio_sanctuary"
        "prayer_logged" -> "prayer_list"
        "verse_memorized" -> "verse_memory"
        "reading_plan_day" -> "reading_plan"
        "walk_started" -> "walks"
        "treadmill_session" -> "treadmill"
        "workout_started" -> "workouts"
        "form_coach_used" -> "form_coach"
        "program_day" -> "programs"
        "duel_played" -> "duels"
        "group_posted", "group_joined" -> "groups"
        "prayer_wall_posted" -> "prayerwall"
        "live_room_joined" -> "live"
        "ai_request" -> "chat"
        "backup_made", "backup_restored" -> "backup"
        "widget_added" -> "widgets"
        "reminder_set" -> "reminders"
        else -> null
    }

    // ── Plans ─────────────────────────────────────────────────────────────────────────────────────────────────

    /** Pure: the plan group of a store product or plan id ("plan_faith", "complete_year", "couple_*", "church*"...). */
    fun planGroupOf(productId: String): String {
        var p = productId.lowercase().removePrefix("holysteps_")
        if (p == "fit" || p.startsWith("fit_")) return "fitness"
        if (p == "maximum" || p.startsWith("maximum_")) return "complete"
        if (p.startsWith("plan_")) p = p.removePrefix("plan_")
        if (p.startsWith("couple") || p.startsWith("family")) return "family"
        if (p.startsWith("church")) return "church"
        return listOf("faith", "fitness", "cycle", "wellness", "complete").firstOrNull { p == it || p.startsWith("${it}_") } ?: "other"
    }

    /** Pure: the segment's plan group from the plans active now (keys "faith" "fitness" "cycle" "wellness"). */
    fun pidOf(active: Set<String>): String = when {
        active.isEmpty() -> "none"
        active.size >= 4 -> "complete"
        active.size == 1 && active.first() in PLAN_GROUPS -> active.first()
        else -> "other"
    }

    fun langOf(language: String?): String = when ((language ?: "").lowercase().take(2)) { "en" -> "en"; "es" -> "es"; else -> "other" }

    /** Pure: days between the first local day and the batch day, as the server's bucket. */
    fun ageBucket(day: String, firstDay: String): String {
        val n = runCatching { java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(firstDay), java.time.LocalDate.parse(day)) }.getOrDefault(0L)
        return if (n <= 0) "d0" else if (n <= 7) "d1_7" else if (n <= 30) "d8_30" else "d31p"
    }

    /** Pure: the request route of a failed call to holysteps.org (null: not counted, e.g. the usage counts themselves). */
    fun routeOf(urlOrPath: String): String? {
        val path = runCatching { if (urlOrPath.startsWith("http")) java.net.URL(urlOrPath).path else urlOrPath }.getOrNull()?.substringBefore('?') ?: return null
        val pre = "/holysteps/api/"
        if (!path.startsWith(pre) || path == METRICS_PATH || path.startsWith("/holysteps/api/v2/la/")) return null
        val r = path.removePrefix(pre)
        return when {
            Regex("^v2/relay/").containsMatchIn(r) || r.startsWith("relay") -> "relay"
            r.startsWith("v2/rooms") -> "rooms"
            r.startsWith("ai/") -> "ai"
            r.startsWith("v2/web/push") -> "push"
            r.startsWith("v2/web/launch") -> "launch"
            r.startsWith("v2/web/") -> "web_plan"
            r.startsWith("v2/sub") -> "sub"
            r.startsWith("v2/content") || r.startsWith("content") || r.startsWith("sermons") || r.startsWith("library") -> "content"
            r.startsWith("v2/config") -> "config"
            r.startsWith("v2/integrity") -> "integrity"
            else -> "other"
        }
    }

    // ── The batch ─────────────────────────────────────────────────────────────────────────────────────────────

    class Seg(val pid: String, val mode: String, val lang: String, val age: String)

    /**
     * Pure: the stored day (keys "e:kind.id", "h:id.hh", "x:crash") as the v2 fields. Entries that would refuse the
     * whole batch (malformed key, value over 999, over the entry limits) are dropped here instead.
     */
    fun addV2(batch: JSONObject, stored: Map<String, Int>, seg: Seg?): JSONObject {
        val ev = JSONObject(); val hr = JSONObject()
        for ((k, v0) in stored.entries.sortedBy { it.key }) {
            val v = v0.coerceIn(0, MAX_VALUE)
            if (v < 1) continue
            when {
                k.startsWith("e:") -> {
                    val key = k.substring(2); val kind = key.substringBefore('.'); val id = key.substringAfter('.', "")
                    if (ev.length() < MAX_EV && allowedEvent(kind, id) && Regex("^[a-z]{2,10}\\.[a-z][a-z0-9_]{0,31}$").matches(key))
                        ev.put(key, if (isFlag(kind, id)) 1 else v)
                }
                k.startsWith("h:") -> {
                    val key = k.substring(2); val id = key.substringBeforeLast('.'); val hh = key.substringAfterLast('.', "").toIntOrNull() ?: continue
                    if (hr.length() < MAX_HR && hh in 0..23 && (id == "app" || (id in FEATURE_SET && id !in HEALTH))) hr.put("$id.${"%02d".format(hh)}", v)
                }
            }
        }
        if (seg != null) batch.put("seg", JSONObject().put("pid", seg.pid).put("mode", seg.mode).put("lang", seg.lang).put("age", seg.age))
        if (ev.length() > 0) batch.put("ev", ev)
        if (hr.length() > 0) batch.put("hr", hr)
        if ((stored["x:crash"] ?: 0) >= 1) batch.put("crash", 1)
        return batch
    }

    // ── Sending rules (analytics-events.md section 0) ─────────────────────────────────────────────────────────

    sealed class Verdict {
        /** 204 (or 200) accepted, 400 refused for good: the day is deleted. */
        object Delete : Verdict()
        /** 403 pow_required: solve with [bits] for [slot] and try again (at most 2 more times). */
        class Pow(val bits: Int, val slot: Long) : Verdict()
        /** Anything else (403 integrity_required / update_required, 429, 5xx, other): keep the day, try on a later open. */
        object Keep : Verdict()
        /** 403 integrity_required / update_required: keep, and every other day will get the same answer. */
        object KeepStop : Verdict()
    }

    fun verdict(code: Int, body: String): Verdict = when {
        code == 204 || code == 200 || code == 400 -> Verdict.Delete
        code == 403 -> {
            val j = runCatching { JSONObject(body) }.getOrNull()
            when (j?.optString("code")) {
                "pow_required" -> if (j.has("slot")) Verdict.Pow(j.optInt("bits", 16).coerceIn(0, 28), j.optLong("slot")) else Verdict.Keep
                "integrity_required", "update_required" -> Verdict.KeepStop
                else -> Verdict.Keep
            }
        }
        else -> Verdict.Keep
    }

    /**
     * Pure: sends one body and follows the status table. [post] sends with the given extra headers. [pass] is the
     * integrity pass (X-HS-Integrity) or null; without one a proof-of-work stamp (X-HS-Pow, class "metrics") goes
     * instead, and a 403 pow_required is answered with a stronger stamp, at most twice. Returns null on a network error.
     */
    fun deliver(pass: String?, now: Long = System.currentTimeMillis(), post: (Map<String, String>) -> com.holysteps.app.data.net.Net.Response): Verdict? {
        val first = pass?.let { mapOf("X-HS-Integrity" to it) } ?: mapOf("X-HS-Pow" to solveStamp("metrics", 16, slotNow(now), randomPrefix()))
        var r = runCatching { post(first) }.getOrNull() ?: return null
        var tries = 0
        while (true) {
            val v = verdict(r.code, r.body)
            if (v is Verdict.Pow && pass == null && tries < 2) {
                tries++
                r = runCatching { post(mapOf("X-HS-Pow" to solveStamp("metrics", v.bits, v.slot, randomPrefix()))) }.getOrNull() ?: return null
                continue
            }
            return if (v is Verdict.Pow) Verdict.Keep else v
        }
    }

    // ── Proof of work (server pow.ts: sha256("hs-pow-v1|" + class + "|" + slot + "|" + salt), leading zero bits) ───

    const val POW_PREFIX = "hs-pow-v1"
    const val SLOT_MS = 600_000L
    fun slotNow(now: Long = System.currentTimeMillis()): Long = now / SLOT_MS

    fun leadingZeroBits(h: ByteArray): Int {
        var bits = 0
        for (b in h) { val v = b.toInt() and 0xff; if (v == 0) { bits += 8; continue }; bits += Integer.numberOfLeadingZeros(v) - 24; break }
        return bits
    }

    fun stampHash(cls: String, slot: Long, salt: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest("$POW_PREFIX|$cls|$slot|$salt".toByteArray(Charsets.UTF_8))

    /** Finds a stamp "<slot>.<salt>" (salt 8-32 of [A-Za-z0-9_-], chosen here). [prefix] is random per call. */
    fun solveStamp(cls: String, bits: Int, slot: Long, prefix: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        var i = 0L
        while (true) {
            val salt = prefix + java.lang.Long.toString(i, 36)
            val h = md.digest("$POW_PREFIX|$cls|$slot|$salt".toByteArray(Charsets.UTF_8))
            if (leadingZeroBits(h) >= bits) return "$slot.$salt"
            i++
        }
    }

    fun randomPrefix(): String {
        val abc = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val r = java.security.SecureRandom()
        return (1..10).map { abc[r.nextInt(abc.length)] }.joinToString("")
    }
}
