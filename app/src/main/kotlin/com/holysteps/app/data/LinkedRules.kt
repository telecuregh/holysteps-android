package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Linked usage details: the closed rules, pure (no Android) so they are unit-tested. Same rules as the server
 * (src/localOnly/linkedCore.ts) and the web app (webapp/src/linked.ts): which events may be sent, what a property may hold,
 * which areas are never named, how a batch looks, and what each server answer means. Spec: linked-analytics.md.
 *
 * Nothing a person typed or logged can pass through here: property values are fixed buckets or lowercase slugs with no two
 * digits in a row, and wellness areas are coarsened to "health_area".
 */
object LinkedRules {
    val ID_RE = Regex("^[0-9a-f]{32}$")
    private val SLUG_RE = Regex("^[a-z][a-z0-9_]{0,39}$")
    private val TWO_DIGITS = Regex("\\d{2}")
    const val MAX_QUEUE = 500
    const val BATCH = 200
    const val FLUSH_AT = 40
    const val SESSION_GAP_MS = 30 * 60_000L
    const val BACK_MS = 7 * 86_400_000L
    const val AHEAD_MS = 10 * 60_000L

    fun isSlug(v: String?): Boolean = v != null && SLUG_RE.matches(v) && !TWO_DIGITS.containsMatchIn(v)

    /** A random 32-character install ID from 16 bytes of cryptographic randomness (never from any device or account value). */
    fun newId(random: ByteArray): String { require(random.size == 16); return random.joinToString("") { "%02x".format(it.toInt() and 0xFF) } }

    /** The Support ID in groups of four, or null. */
    fun supportId(id: String?): String? = id?.takeIf { ID_RE.matches(it) }?.chunked(4)?.joinToString(" ")

    // Event names the server accepts: the anonymous counters, the aggregate analytics' kinds, and five linked ones.
    val COUNTERS: Set<String> = setOf(
        "app_opened", "onboarding_done", "settings_opened", "widget_added", "reminder_set", "devotional_opened", "bible_read", "prayer_logged",
        "sermon_played", "audio_sanctuary_played", "verse_memorized", "reading_plan_day", "walk_started", "treadmill_session", "workout_started",
        "form_coach_used", "program_day", "cycle_opened", "wellness_opened", "trends_opened", "journal_opened", "freedom_opened", "baby_opened",
        "community_opened", "group_opened", "group_posted", "group_joined", "prayer_wall_opened", "prayer_wall_posted", "duel_played", "league_opened",
        "walk_safety_opened", "live_room_joined", "faith_family_opened", "ai_request", "ai_on_device", "backup_made", "backup_restored", "web_linked",
        "paywall_viewed", "purchase_made", "purchase_restored",
        "today_open", "today_word_done", "today_walk_done", "today_care_done", "today_complete", "today_upsell_shown", "today_upsell_tap")
    val EV_KINDS: Set<String> = setOf("open", "use", "first", "lock", "plans", "checkout", "buy", "err", "slow", "fail", "step", "ckplan", "buyplan")
    val LINKED_EVENTS: Set<String> = setOf("screen", "session_start", "error_shown", "paywall_hit", "upgrade", "health_area_opened")
    fun knownEvent(n: String) = n in COUNTERS || n in EV_KINDS || n in LINKED_EVENTS

    private val DURATIONS = setOf("instant", "short", "medium", "long", "very_long")
    private val PLAN_KEYS = setOf("faith", "fitness", "cycle", "wellness", "all", "complete", "family", "church", "other", "health_area")
    private val SLUG_PROPS = setOf("s", "from", "feature", "code", "src", "tab")

    private val HEALTH_SLUGS = setOf("cycle", "cyclecircles", "bp", "headache", "helper", "men", "mind", "mindlib", "sleep", "light", "skin", "wtools",
        "family", "freedom", "baby", "pregnancy", "postpartum", "wellness", "wellness_tab", "checkin", "trends", "mood", "body", "temperature", "calm")
    private val HEALTH_PREFIXES = listOf("cycle", "men", "mind", "baby", "freedom", "skin", "headache", "bp", "sleep", "pregnancy", "postpartum", "wtools", "checkin", "mood")
    private val HEALTH_PREFIXES_MORE = listOf("family", "mindlib", "wearables", "profile_wellness", "teen", "w")
    private val HEALTH_TOKENS = setOf("cycle", "period", "fertility", "ovulation", "pregnancy", "preg", "postpartum", "baby", "breast", "menopause", "contraception",
        "cramp", "cramps", "symptom", "symptoms", "medication", "blood", "pressure", "bp", "heart", "pulse", "glucose", "weight", "migraine", "headache", "sleep",
        "mood", "anxiety", "wellness", "health", "body", "temperature", "wearable", "wearables", "mens", "her", "energy", "food", "numbers", "freedom")
    private val HEALTH_EVENTS = setOf("cycle_opened", "baby_opened", "freedom_opened", "wellness_opened", "trends_opened")

    const val HEALTH_AREA = "health_area"

    /** A health-adjacent area is never named: its slug becomes "health_area". */
    fun coarsen(v: String): String =
        if (v in HEALTH_SLUGS || HEALTH_PREFIXES.any { v.startsWith(it + "_") } || HEALTH_PREFIXES_MORE.any { v == it || v.startsWith(it + "_") } ||
            v.split("_").any { it in HEALTH_TOKENS }) "health_area" else v

    data class Event(val n: String, val t: Long, val p: Map<String, String> = emptyMap())

    fun durationBucket(ms: Long): String = when { ms < 5_000 -> "instant"; ms < 30_000 -> "short"; ms < 120_000 -> "medium"; ms < 600_000 -> "long"; else -> "very_long" }

    /** An event as it may be sent, or null. Properties that break the rules are dropped, never sent; at most 4 are kept. */
    fun sanitize(n: String, t: Long, p: Map<String, String> = emptyMap()): Event? {
        if (!SLUG_RE.matches(n) || !knownEvent(n)) return null
        val out = LinkedHashMap<String, String>()
        for ((k, v) in p) {
            when {
                k in SLUG_PROPS -> if (isSlug(v)) out[k] = coarsen(v)
                k == "d" -> if (v in DURATIONS) out[k] = v
                k == "plan" -> if (v in PLAN_KEYS) out[k] = if (v == "cycle" || v == "wellness") "health_area" else v
            }
        }
        val name = if (n in HEALTH_EVENTS) "health_area_opened" else n
        return Event(name, t, out.entries.take(4).associate { it.key to it.value })
    }

    /** The route pattern as a screen slug: only the part before any "/" or "?", never an argument; null when it is not a slug. */
    fun slugForRoute(route: String?): String? {
        val base = route?.substringBefore('?')?.substringBefore('/')?.lowercase()?.replace(Regex("[^a-z0-9_]"), "_") ?: return null
        return base.takeIf { isSlug(it) }
    }

    /** Days since setup as the server's bucket. */
    fun tenure(daysSinceSetup: Double): String = when { daysSinceSetup < 1 -> "day0"; daysSinceSetup < 7 -> "week1"; daysSinceSetup < 30 -> "month1"; daysSinceSetup < 90 -> "month3"; else -> "older" }

    /** Who may be counted: an adult whose age band is known, usage counts on and noticed, the OK given, not Teen Mode or a Kids Profile. */
    fun allowed(serverOn: Boolean, adult: Boolean, kids: Boolean, countsOn: Boolean, countsNoticeSeen: Boolean, linkedOff: Boolean, okGiven: Boolean): Boolean =
        serverOn && adult && !kids && countsOn && countsNoticeSeen && !linkedOff && okGiven

    /** The one-time notice is due: everything above except the OK, and not declined. */
    fun noticeDue(serverOn: Boolean, adult: Boolean, kids: Boolean, countsOn: Boolean, countsNoticeSeen: Boolean, linkedOff: Boolean, okGiven: Boolean): Boolean =
        serverOn && adult && !kids && countsOn && countsNoticeSeen && !linkedOff && !okGiven

    /** The batch for POST v2/la/events: exactly id, app, ver, seg, events. Events older than 7 days (less a minute) are left out. */
    fun payload(id: String, ver: String, plan: String, lang: String, tenure: String, events: List<Event>, now: Long): JSONObject {
        val arr = JSONArray()
        for (e in events.take(BATCH)) {
            if (e.t < now - BACK_MS + 60_000 || e.t > now + AHEAD_MS) continue
            val s = sanitize(e.n, e.t, e.p) ?: continue
            val o = JSONObject().put("n", s.n).put("t", s.t)
            if (s.p.isNotEmpty()) o.put("p", JSONObject().also { po -> s.p.forEach { (k, v) -> po.put(k, v) } })
            arr.put(o)
        }
        return JSONObject().put("id", id).put("app", "android").put("ver", ver)
            .put("seg", JSONObject().put("plan", plan).put("lang", lang).put("age", "adult").put("tenure", tenure)).put("events", arr)
    }

    enum class Verdict { DROP_SENT, DROP_OFF, KEEP, DROP_WAIT }

    /** What a server answer means: 204 or another 4xx drop what was sent; 404 `off` drops everything and stops; 429 drops and waits; 5xx keeps. */
    fun verdict(code: Int): Verdict = when {
        code == 404 -> Verdict.DROP_OFF
        code == 429 -> Verdict.DROP_WAIT
        code >= 500 -> Verdict.KEEP
        else -> Verdict.DROP_SENT
    }

    /** Whether the config answer says the feature is on. A missing or unreadable answer is off. */
    fun serverOn(cfg: JSONObject?): Boolean = cfg?.optBoolean("linked_analytics", false) == true
    fun keepDays(cfg: JSONObject?): Int = cfg?.optInt("linked_analytics_days", 90)?.takeIf { it in 14..90 } ?: 90

    // ── The optional name for support (people-contract.md): typed by the person, never read from the phone ──

    sealed interface NameCheck {
        data class Ok(val name: String) : NameCheck
        data object Empty : NameCheck     // clears the name
        data object Invalid : NameCheck
    }

    /** Same rules as the web and the server: NFC, trimmed, spaces collapsed, 2-24 characters, letters of any language, digits and space . _ - ' only; no @, "://", "www.", 6+ digit run, or all digits. */
    fun checkName(raw: String?): NameCheck {
        val n = java.text.Normalizer.normalize(raw.orEmpty(), java.text.Normalizer.Form.NFC).trim().replace(Regex("\\s+"), " ")
        if (n.isEmpty()) return NameCheck.Empty
        val cps = n.codePoints().toArray()
        if (cps.size < 2 || cps.size > 24) return NameCheck.Invalid
        val lower = n.lowercase()
        if ("@" in n || "://" in n || "www." in lower) return NameCheck.Invalid
        if (!cps.all { Character.isLetter(it) || Character.isDigit(it) || Character.getType(it).let { t -> t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() } || it == ' '.code || it == '.'.code || it == '_'.code || it == '-'.code || it == '\''.code }) return NameCheck.Invalid
        if (cps.all { Character.isDigit(it) || it == ' '.code }) return NameCheck.Invalid
        var run = 0
        for (c in cps) { if (Character.isDigit(c)) { run++; if (run >= 6) return NameCheck.Invalid } else run = 0 }
        return NameCheck.Ok(n)
    }

    /** The body for POST v2/la/name: exactly id, app, name ("" clears). */
    fun namePayload(id: String, name: String): JSONObject = JSONObject().put("id", id).put("app", "android").put("name", name)
}
