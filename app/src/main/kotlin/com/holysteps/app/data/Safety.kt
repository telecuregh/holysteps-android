package com.holysteps.app.data

import java.util.Locale
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// ═══════════════════════════════════════════════════════════════════════════════
// Walk Safety: the pure rules and wording. A "safety circle" is a few people (family or friends) who can see each
// other's live walks, get each other's SOS, and are told when a safe-walk timer runs out unanswered.
// The server side is in HolySteps-admin (safety.ts / safetyCore.ts); who is in a circle is only ever changed there.
// ═══════════════════════════════════════════════════════════════════════════════

const val SAFETY_FREE_CIRCLE_MAX = 4
const val SAFETY_FAMILY_CIRCLE_MAX = 10
const val SAFETY_SOS_COUNTDOWN_SEC = 5
const val SAFETY_SOS_HOLD_MS = 1500L
/** No number is assumed: the person enters their own local emergency number, and until then Call opens the dialer empty. */
const val SAFETY_DEFAULT_EMERGENCY_NUMBER = ""
/** How long past a safe-walk timer the server waits before telling the circle (matches OVERDUE_GRACE_MS in safetyCore.ts). */
const val SAFETY_OVERDUE_GRACE_MS = 3 * 60_000L

data class SafetyCircleInfo(val id: String, val ownerUid: String, val memberUids: List<String>)

data class SafetyMember(val uid: String, val name: String, val joinedAt: Long)

/** One person's live walk, as the circle sees it. */
data class SafetyWalk(
    val uid: String,
    val name: String,
    val activity: String,
    val lat: Double,
    val lng: Double,
    val accuracyM: Double,
    val speedMps: Double,
    val distanceM: Double,
    val startedAt: Long,
    val updatedAt: Long,
    /** Sharing switches itself off at this time. */
    val shareUntil: Long,
    /** The safe-walk timer (0 = none). */
    val dueAt: Long,
    val sos: Boolean
)

/** SOS, SAFE (the SOS was cancelled) and OVERDUE (a safe-walk timer ran out) are kept in the circle's feed. */
data class SafetyAlert(val id: String, val fromUid: String, val name: String, val kind: String, val at: Long, val lat: Double?, val lng: Double?,
                       /** The sender's clock looked far off (or the box had no time): shown with "Time may be off". */
                       val timeOff: Boolean = false,
                       /** A sealed alert this phone has no key for: shown as "someone in your circle", never dropped. */
                       val unopened: Boolean = false)

enum class ShareFreshness { LIVE, STALE, ENDED }

/** This phone's own Walk Safety settings and state (kept on the phone). */
data class SafetyLocal(
    val circleId: String = "",
    val ownerUid: String = "",
    val myName: String = "",
    val sharing: Boolean = false,
    val shareStartedAt: Long = 0,
    val shareUntil: Long = 0,
    val dueAt: Long = 0,
    /** The timer ran out and the person has not answered yet. */
    val checkInPrompt: Boolean = false,
    /** Why the person is being asked: "TIMER" (the safe-walk timer ran out) or "STOPPED" (the app stopped while they were sharing). */
    val promptKind: String = "TIMER",
    val sosActive: Boolean = false,
    val sosAt: Long = 0,
    /** Start sharing automatically when the next walk starts. */
    val shareNext: Boolean = false,
    val nextHours: Int = 2,
    val nextDueMin: Int = 0,
    val tellOnStart: Boolean = true,
    val emergencyNumber: String = SAFETY_DEFAULT_EMERGENCY_NUMBER
) {
    val inCircle: Boolean get() = circleId.isNotBlank()
}

/** What the last attempt to reach the server produced. */
sealed class SafetyResult {
    data class Ok(val fields: Map<String, Any?> = emptyMap()) : SafetyResult()
    data class Rejected(val status: Int, val code: String, val message: String) : SafetyResult()
    /** No connection, or the server could not be reached. */
    object Offline : SafetyResult()
}

object SafetyLogic {
    /** A live walk updates at least every 30 seconds; this long with nothing new and it is "last seen". */
    const val LIVE_MS = 90_000L
    const val ALERT_FEED_MS = 3 * 86_400_000L
    /** What a person can pick for how long sharing lasts, and for the safe-walk timer. */
    val SHARE_HOURS = listOf(1, 2, 4, 8)
    val DUE_MINUTES = listOf(0, 30, 45, 60, 90, 120)
    const val EXTEND_MINUTES = 15
    const val MAX_SHARE_HOURS = 8
    /** Publishing rhythm: no more than one write per [MIN_PUBLISH_MS]; one when you've moved this far, or at least every [HEARTBEAT_MS]. */
    const val MIN_PUBLISH_MS = 8_000L
    const val HEARTBEAT_MS = 30_000L
    const val MIN_MOVE_M = 6.0

    fun circleLimit(tierRank: Int): Int = if (tierRank >= 6) SAFETY_FAMILY_CIRCLE_MAX else SAFETY_FREE_CIRCLE_MAX

    // ── Clocks (QA2 Dec 10) ──────────────────────────────────────────────────
    // The server judges a safe-walk timer against its own clock, and the rules check a walk's times against theirs, but
    // the phone kept them on its own clock. A phone running slow then had its circle told it was overdue before its own
    // "Are you okay?" came up, and one running more than 5 minutes fast had its readable walk refused by the rules.

    /** What the circle screen measures against: the server-anchored time (alerts and invites carry the server's time). */
    fun screenNow(): Long = runCatching { PlanClock.now() }.getOrDefault(System.currentTimeMillis())

    /** How far the phone's clock is behind the server's (negative: ahead). 0 until this run has heard the server's time. */
    fun serverSkewMs(anchored: Boolean, serverNow: Long, phoneNow: Long): Long = if (anchored) serverNow - phoneNow else 0L

    fun serverSkewMs(): Long = runCatching { serverSkewMs(PlanClock.anchored, PlanClock.now(), System.currentTimeMillis()) }.getOrDefault(0L)

    /** A phone-clock time on the server's clock. 0 ("none", e.g. no timer) stays 0. */
    fun toServerTime(phoneMs: Long, skewMs: Long): Long = if (phoneMs <= 0L) phoneMs else phoneMs + skewMs

    fun clampShareHours(h: Int): Int = h.coerceIn(1, MAX_SHARE_HOURS)

    fun freshness(w: SafetyWalk, now: Long): ShareFreshness = when {
        w.shareUntil in 1..now -> ShareFreshness.ENDED
        now - w.updatedAt <= LIVE_MS -> ShareFreshness.LIVE
        else -> ShareFreshness.STALE
    }

    fun agoText(ageMs: Long): String {
        val s = (ageMs / 1000).coerceAtLeast(0)
        return when {
            s < 10 -> "just now"
            s < 60 -> "$s sec ago"
            s < 3600 -> "${s / 60} min ago"
            s < 86_400 -> "${s / 3600} h ago"
            else -> "${s / 86_400} d ago"
        }
    }

    /** How long until a deadline, for a countdown label: "12 min", "1 h 05 min". */
    fun untilText(ms: Long): String {
        val m = ((ms + 59_999) / 60_000).coerceAtLeast(0)
        return if (m < 60) "$m min" else String.format(Locale.US, "%d h %02d min", m / 60, m % 60)
    }

    fun distanceM(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = (lat2 - lat1) * PI / 180
        val dLng = (lng2 - lng1) * PI / 180
        val a = sin(dLat / 2).pow(2) + cos(lat1 * PI / 180) * cos(lat2 * PI / 180) * sin(dLng / 2).pow(2)
        return 2 * r * asin(min(1.0, sqrt(a)))
    }

    data class PublishedFix(val lat: Double, val lng: Double, val atMs: Long)

    /** Whether a new position is worth sending: the first one, one after you've moved, or a heartbeat so the circle knows you're still there. */
    fun shouldPublish(last: PublishedFix?, lat: Double, lng: Double, nowMs: Long): Boolean {
        if (last == null) return true
        val since = nowMs - last.atMs
        if (since < MIN_PUBLISH_MS) return false
        if (since >= HEARTBEAT_MS) return true
        return distanceM(last.lat, last.lng, lat, lng) >= MIN_MOVE_M
    }

    fun validCoords(lat: Double, lng: Double): Boolean =
        lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)

    private fun round5(v: Double) = Math.round(v * 1e5) / 1e5

    /** The live-walk document. The keys here are exactly the ones firestore.rules (safetyWalkClean) accepts; a test checks that. */
    fun walkDoc(
        name: String, activity: String, lat: Double, lng: Double, accuracyM: Double, speedMps: Double, distanceM: Double,
        startedAt: Long, updatedAt: Long, shareUntil: Long, dueAt: Long, sos: Boolean
    ): Map<String, Any> = mapOf(
        "displayName" to name.trim().take(80).ifBlank { "A friend" },
        "activity" to activity.take(16),
        "lat" to round5(lat),
        "lng" to round5(lng),
        "accuracy" to accuracyM.coerceIn(0.0, 100_000.0),
        "speedMps" to speedMps.coerceIn(0.0, 120.0),
        "distanceM" to distanceM.coerceIn(0.0, 1_000_000.0),
        "startedAt" to startedAt,
        "updatedAt" to updatedAt,
        "shareUntil" to shareUntil,
        "dueAt" to dueAt,
        "sos" to sos
    )

    /**
     * The sealed live-walk document (CONTRACT.md 2.6): everything from [walkDoc] inside a box sealed with the circle key,
     * and only {v, kid, box, at, exp} outside. exp is the share-until time (at most 25 hours ahead), so the TTL policy
     * removes a walk a crashed phone left behind.
     */
    fun sealedWalkDoc(plain: Map<String, Any>, key: ByteArray, kid: Int, path: String, now: Long, shareUntil: Long): Map<String, Any> {
        val box = org.json.JSONObject().also { o -> plain.forEach { (k, v) -> o.put(if (k == "displayName") "name" else k, v) } }
        val until = shareUntil.coerceIn(now + 60_000L, now + 24 * 3_600_000L)
        return mapOf("v" to 2, "kid" to kid, "box" to SealedCrypto.seal(key, box, path), "at" to now,
            "exp" to com.google.firebase.Timestamp(java.util.Date(until)))
    }

    /**
     * The key number for a brand-new circle key: one above every number seen on the members' cards (and this phone), so
     * it never reuses a number members already hold a different secret for (REVIEW-2 M4). 0 for a circle with none.
     */
    fun freshKid(seen: List<Int>): Int = (seen.filter { it >= 0 }.maxOrNull() ?: -1) + 1

    /** A walk from an opened box (null when the place isn't valid). */
    fun walkFromSealed(uid: String, o: org.json.JSONObject): SafetyWalk? {
        val lat = o.optDouble("lat", Double.NaN); val lng = o.optDouble("lng", Double.NaN)
        if (!validCoords(lat, lng)) return null
        return SafetyWalk(uid, o.optString("name").ifBlank { "A friend" }, o.optString("activity", "WALK"), lat, lng,
            o.optDouble("accuracy", 0.0), o.optDouble("speedMps", 0.0), o.optDouble("distanceM", 0.0),
            o.optLong("startedAt"), o.optLong("updatedAt"), o.optLong("shareUntil"), o.optLong("dueAt"), o.optBoolean("sos"))
    }

    /** An alert's sealed part: who sent it and, for an SOS, where. The server sees only the kind. */
    /**
     * The sealed part of an alert. [kind], [at] (server-time ms when sealed) and [rid] (the request id the server keys the
     * alert by) are inside the box, so the server, or anyone replaying it, can't re-post an old SOS as new or turn a
     * SAFE into an SOS: receivers check them with [alertBoxValid] (review fix S2, Dec 9).
     */
    fun sealedAlertBox(key: ByteArray, context: String, fromUid: String, name: String, lat: Double?, lng: Double?,
                       kind: String, at: Long, rid: String): String {
        val o = org.json.JSONObject().put("from", fromUid).put("name", name.trim().take(80).ifBlank { "A friend" })
            .put("kind", kind).put("at", at).put("rid", rid)
        if (lat != null && lng != null && validCoords(lat, lng)) o.put("lat", round5(lat)).put("lng", round5(lng))
        return SealedCrypto.seal(key, o, context)
    }

    /**
     * How far the box's own time may be from the server's alert time and still count as fully in step. The box's time
     * comes from the sender's phone, whose clock can be hours off (a wrong time zone, a clock set by hand), so this is
     * wide. A bigger gap still never hides an alert: it shows, marked "Time may be off" ([AlertCheck.TIME_OFF]).
     */
    const val ALERT_SKEW_MS = 12 * 3_600_000L
    /** Alerts live 72 hours (server exp); a box sealed more than that before the server's alert time is a replay. */
    const val ALERT_TTL_MS = 72 * 3_600_000L

    /** What a receiver does with an opened alert box (see [checkAlertBox]). */
    enum class AlertCheck { OK, TIME_OFF, UNVERIFIED, REJECT }

    /**
     * Whether an opened alert box belongs to the alert it came in. Only the server's alert time ([alertAt]) is used to
     * judge the box's sealed time, never this phone's clock, and a clock gap on its own never hides an alert (an SOS must
     * not vanish because two phones disagree about the time). Rejected only when it is clearly not this alert:
     * - another kind than the alert's (a SAFE relabeled as an SOS), or no request id / a request id other than the
     *   alert id's `_rid` suffix;
     * - a replay: the request id was already seen on another alert ([seenRids]: rid → the alert id it first came in), or
     *   the box was sealed more than [ALERT_TTL_MS] before the server's alert time.
     * A gap over [ALERT_SKEW_MS] either way (or no sealed time) shows the alert as [AlertCheck.TIME_OFF]. A box from an
     * app version that didn't bind these (no kind/at/rid) is [AlertCheck.UNVERIFIED] while the alert itself is within
     * its lifetime ([now] is the server-corrected clock, used only for that).
     */
    fun checkAlertBox(box: org.json.JSONObject, alertKind: String, alertAt: Long, alertId: String, now: Long,
                      seenRids: Map<String, String> = emptyMap()): AlertCheck {
        if (!box.has("kind") && !box.has("at") && !box.has("rid")) return if (now - alertAt > ALERT_TTL_MS) AlertCheck.REJECT else AlertCheck.UNVERIFIED
        if (box.optString("kind") != alertKind) return AlertCheck.REJECT
        val rid = box.optString("rid")
        if (rid.isEmpty()) return AlertCheck.REJECT
        if (alertId.contains('_') && !alertId.endsWith("_$rid")) return AlertCheck.REJECT
        seenRids[rid]?.let { if (it != alertId) return AlertCheck.REJECT }
        val at = box.optLong("at", -1L)
        if (at <= 0L) return AlertCheck.TIME_OFF
        if (alertAt - at > ALERT_TTL_MS) return AlertCheck.REJECT
        return if (kotlin.math.abs(at - alertAt) > ALERT_SKEW_MS) AlertCheck.TIME_OFF else AlertCheck.OK
    }

    /** [checkAlertBox] as a yes/no: whether the alert is shown at all. */
    fun alertBoxValid(box: org.json.JSONObject, alertKind: String, alertAt: Long, alertId: String, now: Long,
                      seenRids: Map<String, String> = emptyMap()): Boolean =
        checkAlertBox(box, alertKind, alertAt, alertId, now, seenRids) != AlertCheck.REJECT

    /**
     * A sealed invite: the 8-character code, the circle key after it (16 characters), and its epoch when not 0 ("-3").
     * From typed text or a link (…#c=CODE-SECRET&t=safety, or …#c=CODE&k=SECRET&e=1). Null when there is no key.
     */
    fun parseSealedInvite(text: String): Triple<String, String, Int>? {
        val t = text.trim()
        val link = InviteLinks.parseSealed(t)
        if (link != null && link.secret.length == PairCrypto.SECRET_CHARS) parseInvite(link.code)?.let { return Triple(it, link.secret, link.epoch ?: 0) }
        val m = Regex("""([$CODE_CHARS]{4})-?([$CODE_CHARS]{4})[-\s]+([A-Z2-9]{16})(?:-(\d{1,4}))?""", RegexOption.IGNORE_CASE).find(link?.code ?: t) ?: return null
        return Triple(m.groupValues[1].uppercase() + m.groupValues[2].uppercase(), m.groupValues[3].uppercase(), m.groupValues[4].toIntOrNull() ?: 0)
    }

    /** The people whose latest word in the feed is an SOS or a missed check-in (a later SAFE clears it). Newest alert per person. */
    fun activeAlerts(alerts: List<SafetyAlert>, now: Long): Map<String, SafetyAlert> {
        val latest = HashMap<String, SafetyAlert>()
        // An alert this phone couldn't open names nobody, so it stands on its own (no one else's SAFE can clear it).
        for (a in alerts.sortedBy { it.at }) if (now - a.at <= 24 * 3_600_000L) latest[if (a.unopened || a.fromUid.isBlank()) "?${a.id}" else a.fromUid] = a
        return latest.filterValues { it.kind == "SOS" || it.kind == "OVERDUE" }
    }

    fun inviteDisplay(code: String): String = code.uppercase().let {
        when {
            it.length == 8 -> it.take(4) + "-" + it.drop(4)
            // CODE-SECRET (1.4.392): the code as before, then the circle key.
            it.length > 8 && it[8] == '-' -> it.take(4) + "-" + it.drop(4)
            else -> it
        }
    }

    private const val CODE_CHARS = "A-HJ-NP-Z2-9"
    private val WHOLE_RE = Regex("""^([$CODE_CHARS]{4})[-\s]?([$CODE_CHARS]{4})$""", RegexOption.IGNORE_CASE)
    private val DASHED_RE = Regex("""\b([$CODE_CHARS]{4})-([$CODE_CHARS]{4})\b""", RegexOption.IGNORE_CASE)
    private val SOLID_RE = Regex("""\b[$CODE_CHARS]{8}\b""", RegexOption.IGNORE_CASE)

    /**
     * Finds an invite code in whatever was typed or pasted. If the whole entry is a code, that's it. Otherwise it looks
     * inside a pasted message for the dashed form ("ABCD-2345"), preferring one that contains a digit, because two
     * ordinary words ("need help") can also look like a code.
     */
    fun parseInvite(text: String): String? {
        val t = text.trim()
        WHOLE_RE.find(t)?.let { return it.groupValues[1].uppercase() + it.groupValues[2].uppercase() }
        val dashed = DASHED_RE.findAll(t).map { it.groupValues[1].uppercase() + it.groupValues[2].uppercase() }.toList()
        dashed.firstOrNull { c -> c.any { it.isDigit() } }?.let { return it }
        SOLID_RE.findAll(t).map { it.value.uppercase() }.firstOrNull { c -> c.any { it.isDigit() } }?.let { return it }
        return dashed.firstOrNull()
    }

    /**
     * Which notification a circle push replaces (QA2 Dec 10). One per person for the alarm and what resolves it, so a
     * person's "I'm safe" or "checked in" replaces their own SOS or missed check-in. A sealed alert's push names nobody
     * (no `fromUid`, CONTRACT 2.6), so it gets one of its own, by its alert id (or its time): before, every sealed SOS
     * and every sealed "I'm safe" shared one slot, and someone else's "I'm safe" took a real SOS off the screen.
     */
    fun alertNotificationKey(kind: String, urgent: Boolean, fromUid: String, alertId: String, at: String): String {
        val who = when {
            fromUid.isNotBlank() -> fromUid
            alertId.isNotBlank() -> "a:$alertId"
            at.isNotBlank() -> "t:$kind:$at"
            else -> ""
        }
        return if (urgent) "alarm|$who" else "$kind|$who"
    }

    /** The notification id for [key]: 4000..4899, clear of the check-in (4990) and sync (4991) ids. */
    fun alertNotificationId(key: String): Int = 4000 + kotlin.math.abs(key.hashCode() % 900)

    fun mapsUrl(lat: Double, lng: Double): String = String.format(Locale.US, "https://maps.google.com/?q=%.5f,%.5f", lat, lng)

    /**
     * The text message "Text my location to someone" opens, in the app's language (QA2: it always went out in English,
     * even from a phone set to Spanish). Built from fixed lines so the name and the map link are never translated.
     */
    fun smsBody(name: String, lat: Double?, lng: Double?): String {
        val tr = com.holysteps.app.i18n.I18n::tr
        val who = name.trim().ifBlank { "I" }
        val head = if (who == "I") tr("SOS. I need help.") else tr("SOS from {0}. They need help.").replace("{0}", who)
        return if (lat != null && lng != null && validCoords(lat, lng)) "$head ${tr("Location:")} ${mapsUrl(lat, lng)}" else "$head ${tr("I couldn't get a location.")}"
    }

    /** A local emergency number the person typed: digits (and a leading +), 3 to 15 characters. */
    fun cleanEmergencyNumber(raw: String): String? {
        val s = raw.trim().replace(" ", "").replace("-", "")
        return s.takeIf { Regex("""^\+?[0-9]{3,15}$""").matches(it) }
    }

    fun inviteShareText(code: String): String =
        "Join my HolySteps safety circle so we can see each other's walks and send SOS if we need help. " +
            "In HolySteps open Profile, then Safety circle, tap Join and enter this code: ${inviteDisplay(code)}. " +
            "It works once and expires in 24 hours."
}

/** Wording shared by the screens, the notifications and the tests. Nothing here depends on Faith or Wellness mode. */
object SafetyText {
    const val TITLE = "Safety circle"
    const val TAGLINE = "Family and friends can follow your walk and get your SOS"
    const val HONEST_LIMITS =
        "Walk Safety needs a phone signal to reach your circle and isn't a replacement for emergency services. " +
            "In an emergency, call your local emergency number first."
    const val WHAT_THEY_SEE =
        "While you share a walk, your circle sees your name, where you are, your pace and distance, and when it last updated. " +
            "Sharing stops by itself when the walk ends or the time you chose runs out. They never see your location otherwise."
    const val TIMER_HELP =
        "A safe-walk timer is a promise to be back by a time you pick. If it runs out and you haven't answered, " +
            "HolySteps tells your circle where you were last seen, even if your phone has died."
    const val SOS_HELP = "Press and hold SOS for a moment. You'll have 5 seconds to cancel before your circle is alerted."
    const val NO_NOTIFICATIONS =
        "Notifications are off, so you won't hear when someone in your circle needs help. Turn them on in your phone's settings."
    const val INVITE_NOTE = "A code works once and expires in 24 hours. Only share it with someone you trust."
    fun limitNote(limit: Int) =
        if (limit >= SAFETY_FAMILY_CIRCLE_MAX) "Your circle holds up to $limit people."
        else "Your circle holds up to $limit people. The ${if (WebPayments.ENABLED) "Fitness" else "Family"} plan raises that to $SAFETY_FAMILY_CIRCLE_MAX."
    fun reachNote(members: Int, reachable: Int) = when {
        members <= 0 -> "You're the only one in your circle so far."
        reachable >= members -> "Everyone in your circle was alerted."
        reachable == 0 -> "Nobody's phone could be alerted yet. Phone them. They may not have opened HolySteps since joining."
        else -> "$reachable of $members people could be alerted. Phone the others."
    }
}

/**
 * Safety before privacy (owner decision, Dec 9; REVIEW-2 M3/M4). An SOS and a live walk must always reach everyone in
 * the circle with a name and a place they can see:
 * - When this phone has no circle key yet, or someone in the circle can't open the sealed copy (an older app with no
 *   card, or a card not yet on the current key), the alert request also carries `legacy: true` with the name and place,
 *   and the walk doc the readable fields with `legacy: true`, each with an expiry ([LEGACY_TTL_MS] for alerts; the
 *   share-until time for a walk), so the server and the TTL delete them.
 *   The person is told in one line ([NOTICE]).
 * - A sealed alert this phone can't open is never dropped: it shows as [UNOPENED_NAME] with its time and [UNOPENED_HELP],
 *   and still alerts loudly. A switch-over alert with readable fields shows those instead.
 */
object SafetyBridge {
    const val NOTICE = "Some of your circle use an older version, so this alert is also sent in a form HolySteps could read, deleted within 72 hours."
    /** The server's policy sentence (privacy.html, store answers), word for word. */
    const val POLICY = "During the switch-over, an SOS or live walk shared with someone on an older version of the app is also sent in a form HolySteps could read; it is deleted within 72 hours (walks: when sharing ends)."
    const val UNOPENED_NAME = "Someone in your circle"
    const val UNOPENED_TITLE = "SOS from someone in your circle"
    const val UNOPENED_HELP = "This phone couldn't open who or where. Open the latest version of HolySteps, or ask them to call you."
    /** The readable copy of an alert lives no longer than a sealed one (server exp = 72 h). */
    const val LEGACY_TTL_MS = 72 * 3_600_000L

    /** One member's sealed card as this phone sees it: the key epoch its box is on (null: no box, an older app's or none). */
    data class Card(val kid: Int?, val hasBox: Boolean)

    /**
     * Whether the readable copy is needed: this phone has no circle key ([myKid] null), or another member has no card
     * (an older app), a card without a box (waiting for the key), or a box on an older key than the current one.
     */
    fun needed(me: String, myKid: Int?, members: List<String>, cards: Map<String, Card>): Boolean {
        val others = members.filter { it != me && it.isNotBlank() }
        if (others.isEmpty()) return false
        if (myKid == null) return true
        return others.any { u -> val c = cards[u]; c == null || !c.hasBox || c.kid == null || c.kid < myKid }
    }

    /**
     * The switch-over fields on an alert request (server safety.ts, CONTRACT "Server agent answers, REVIEW-2"):
     * `legacy: true`, the place (rounded to about a meter) and the name (at most 40 characters). With a box the server
     * stores them beside it on the same doc; without one (no key yet) it is the older readable alert. Either way exp 72 h.
     */
    fun addLegacy(body: org.json.JSONObject, name: String, lat: Double?, lng: Double?): org.json.JSONObject {
        body.put("legacy", true).put("name", name.trim().take(40).ifBlank { "A friend" })
        if (lat != null && lng != null && SafetyLogic.validCoords(lat, lng)) body.put("lat", Math.round(lat * 1e5) / 1e5).put("lng", Math.round(lng * 1e5) / 1e5)
        return body
    }

    /**
     * The walk document with the readable fields an older app shows ([plain], the [SafetyLogic.walkDoc] keys) next to the
     * sealed ones ([sealed], or null with no key), always with `exp` = the share-until time (at most 24 h ahead), so the
     * TTL policy deletes it even if the phone dies. firestore.rules `safetyWalkBridge` accepts exactly this.
     */
    fun bridgedWalkDoc(plain: Map<String, Any>, sealed: Map<String, Any>?, now: Long, shareUntil: Long): Map<String, Any> {
        val until = shareUntil.coerceIn(now + 60_000L, now + 24 * 3_600_000L)
        return plain + (sealed ?: emptyMap()) + ("legacy" to true) + ("exp" to (sealed?.get("exp") ?: com.google.firebase.Timestamp(java.util.Date(until))))
    }

    /** The request id at the end of an alert id (`…_rid`), or null. */
    fun ridOf(alertId: String): String? = alertId.substringAfterLast('_', "").takeIf { it.isNotEmpty() && alertId.contains('_') }

    /**
     * Which of two twins to skip (pure, tested). A readable alert whose request id also came sealed and opened here is
     * skipped (the sealed one shows the name); a sealed alert this phone can't open is skipped only when its readable
     * twin is there (which has the place). Nothing else is skipped.
     */
    fun skip(sealed: Boolean, opened: Boolean, alertId: String, openedRids: Set<String>, plainRids: Set<String>): Boolean {
        val rid = ridOf(alertId) ?: return false
        return if (!sealed) rid in openedRids else !opened && rid in plainRids
    }
}

/**
 * One call the safety circle must get, waiting in the phone's outbox. Alerts carry their own [id], which the server uses
 * to answer a retry from memory instead of alerting twice. "due" (the safe-walk timer) and "rename" carry no value: they
 * send whatever the phone holds when they go out, so the newest always wins and an old, late request can never set a
 * stale timer.
 */
data class SafetyOp(
    val id: String, val action: String, val kind: String, val lat: Double?, val lng: Double?,
    /** The person answered a check-in themselves (not the app on its own), so the circle may be told they're okay. */
    val checkin: Boolean, val createdAt: Long, val tries: Int = 0
) {
    /** SOS and "I'm safe" go before everything else, in the order they were made. */
    val urgent: Boolean get() = action == "alert" && (kind == "SOS" || kind == "SAFE")
}

/** The outbox rules, kept free of Android so they can be tested. SafetyManager stores the list and sends it. */
object SafetyOutbox {
    /** How many failed tries (with an answer from the server) before a non-urgent call is given up. */
    const val MAX_TRIES = 30

    fun add(list: List<SafetyOp>, op: SafetyOp, max: Int): List<SafetyOp> {
        val out = list.toMutableList()
        var o = op
        if (op.action == "due" || op.action == "rename") {
            // Only the newest matters; a check-in mark on an older one is never lost.
            if (out.any { it.action == op.action && it.checkin }) o = o.copy(checkin = true)
            out.removeAll { it.action == op.action }
        }
        out += o
        // Never let it grow without limit; urgent calls are the last to go.
        while (out.size > max) out.remove(out.firstOrNull { !it.urgent } ?: out.first())
        return out
    }

    /** What to send next: the oldest urgent call, otherwise the oldest of the rest. */
    fun next(list: List<SafetyOp>): SafetyOp? = list.firstOrNull { it.urgent } ?: list.firstOrNull()

    /** After a try: gone if it got through (or was refused for good); otherwise kept, counting the try. */
    fun afterSend(list: List<SafetyOp>, id: String, delivered: Boolean): List<SafetyOp> {
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return list                                                  // replaced by a newer one meanwhile
        val out = list.toMutableList()
        val op = out[i]
        when {
            delivered -> out.removeAt(i)
            !op.urgent && op.tries + 1 >= MAX_TRIES -> out.removeAt(i)          // the server keeps failing on this one
            else -> out[i] = op.copy(tries = op.tries + 1)
        }
        return out
    }

    /** Past this age a call is no use to anyone: an SOS from six hours ago, a "started a walk" from two. */
    fun expired(op: SafetyOp, now: Long): Boolean {
        val maxAge = when {
            op.urgent -> 6 * 3_600_000L
            op.action == "due" -> 12 * 3_600_000L
            op.action == "rename" -> 7 * 86_400_000L
            else -> 2 * 3_600_000L
        }
        return now - op.createdAt > maxAge
    }

    fun encode(ops: List<SafetyOp>): String {
        val a = org.json.JSONArray()
        for (o in ops) a.put(org.json.JSONObject().put("id", o.id).put("action", o.action).put("kind", o.kind).put("checkin", o.checkin)
            .put("createdAt", o.createdAt).put("tries", o.tries).also { if (o.lat != null && o.lng != null) it.put("lat", o.lat).put("lng", o.lng) })
        return a.toString()
    }

    fun decode(text: String): List<SafetyOp> = try {
        val a = org.json.JSONArray(text)
        (0 until a.length()).mapNotNull { i ->
            val j = a.optJSONObject(i) ?: return@mapNotNull null
            try {
                SafetyOp(j.getString("id"), j.getString("action"), j.optString("kind"),
                    if (j.has("lat")) j.getDouble("lat") else null, if (j.has("lng")) j.getDouble("lng") else null,
                    j.optBoolean("checkin"), j.getLong("createdAt"), j.optInt("tries"))
            } catch (_: Exception) { null }
        }
    } catch (_: Exception) { emptyList() }
}

/**
 * Where the phone is: the network it's on first, since what works locally depends on where you are, not where the SIM
 * came from. Then the SIM's country, then the phone's region setting ("" if none is known).
 */
fun phoneCountryIso(ctx: android.content.Context): String {
    val tm = ctx.getSystemService(android.content.Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
    return listOfNotNull(runCatching { tm?.networkCountryIso }.getOrNull(), runCatching { tm?.simCountryIso }.getOrNull(), java.util.Locale.getDefault().country)
        .firstOrNull { it.length == 2 } ?: ""
}

/**
 * Crisis help, the same in every country. HolySteps is used worldwide, so it never names a hotline or gives a phone
 * number: people are told to call their local emergency number, or reach out to a crisis line where they live. The
 * call button opens the phone's dialer empty, so the person dials their own local number, and Find a helpline opens
 * a directory of crisis lines by country.
 */
object CrisisLine {
    const val DIRECTORY = "https://findahelpline.com"
    /** The crisis sentence the screens show. */
    const val MESSAGE = "If you're thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live."
    /** The label of the button that opens the dialer empty. */
    const val CALL = "Call emergency services"

    /** The phone's dialer with no number in it. */
    fun dialer(): android.content.Intent =
        android.content.Intent(android.content.Intent.ACTION_DIAL).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openDialer(ctx: android.content.Context) { runCatching { ctx.startActivity(dialer()) } }
}
