package com.holysteps.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// ═══════════════════════════════════════════════════════════════════════════════
// Accountability partner — two people who look out for each other.
//
// It is strictly opt-in and strictly limited. Freedom itself never leaves the phone; what a person
// shares with a partner is a short list they switch on one by one, and each item is only ever a number or
// a date (the day their streak began, the date of their last check-in). What they are working on is not
// sent, named, or stored on the server, and a partner can be a supporter who shares nothing at all.
// Messages are one-tap kind words or up to 200 characters the sender writes.
// ═══════════════════════════════════════════════════════════════════════════════

const val PARTNER_MESSAGE_MAX = 200
const val PARTNER_NAME_MAX = 40
const val PARTNER_FEED_SIZE = 30
private const val HOUR_MS = 3_600_000L

enum class PartnerKind(val label: String) {
    ENCOURAGE("Encouragement"),
    STRUGGLING("Asking for support"),
    NUDGE("Checking in"),
    SLIP("A slip"),
    PROTECTION_OFF("Protection turned off")
}

val PARTNER_ENCOURAGEMENTS = listOf(
    "Praying for you 🙏",
    "Proud of you. Keep going.",
    "I'm here if you want to talk.",
    "One day at a time. You've got this 💪"
)
const val PARTNER_STRUGGLING_TEXT = "I'm struggling right now. Could you pray for me, or call?"
const val PARTNER_NUDGE_TEXT = "Just checking in on you. How are you doing?"
const val PARTNER_SLIP_TEXT = "I slipped, and I'm starting again. Please pray for me."
const val PARTNER_PROTECTION_TEXT = "The protection on my phone was switched off."

/** This phone's side of a partnership. Lives inside Freedom's encrypted file, never in ordinary app storage. */
data class PartnerLink(
    val pairId: String,
    /** Kept so the person who invited can show the code again while they wait. */
    val inviteCode: String = "",
    /** The pairing secret from the invite: it makes the key that seals everything the two of you share (PairCrypto). */
    val secret: String = "",
    /** What the partner sees as this person's name — their choice, a first name or a nickname. */
    val myName: String = "",
    /** Which struggle the shared numbers come from. Blank means this person only supports their partner. */
    val struggleId: String = "",
    val shareStreak: Boolean = false,
    val shareCheckIns: Boolean = false,
    /** Send a message to the partner as soon as a slip is recorded. */
    val alertSlips: Boolean = false,
    /** Send a message if the protection on this phone is switched off or tampered with. */
    val alertProtection: Boolean = false,
    /** Newest message the person has read, so the unread dot clears. */
    val seenMs: Long = 0L,
    /** Newest message already announced by a notification, so none is announced twice. */
    val notifiedMs: Long = 0L,
    /** Automatic alerts that couldn't be sent yet (no connection); retried until they go. */
    val pending: Set<PartnerKind> = emptySet()
) {
    val sharesAnything: Boolean get() = struggleId.isNotBlank() && (shareStreak || shareCheckIns || alertSlips || alertProtection)
}

// ── Firestore documents ──────────────────────────────────────────────────────

data class PairDoc(
    val memberUids: List<String> = emptyList(),
    val ownerUid: String = "",
    val inviteCode: String = "",
    val createdAt: Long = 0L
)

/** What one person has chosen to show their partner. Every field after the name is optional. */
data class PartnerShareDoc(
    val displayName: String = "",
    val updatedAt: Long = 0L,
    val streakStart: Long? = null,
    val lastCheckIn: String? = null
)

data class PartnerMessageDoc(
    val fromUid: String = "",
    val kind: String = PartnerKind.ENCOURAGE.name,
    val text: String = "",
    val createdAt: Long = 0L
) {
    @get:com.google.firebase.firestore.Exclude
    val kindType: PartnerKind get() = PartnerKind.values().firstOrNull { it.name == kind } ?: PartnerKind.ENCOURAGE
}

/** What the partner screen shows, assembled from the three live documents. */
data class PartnerLive(
    val loaded: Boolean = false,
    /** Null once loaded means the partnership no longer exists. */
    val pair: PairDoc? = null,
    val shares: Map<String, PartnerShareDoc> = emptyMap(),
    /** Newest first, both directions. */
    val messages: List<PartnerMessageDoc> = emptyList()
) {
    val ended: Boolean get() = loaded && pair == null
}

// ── Pure helpers (unit-tested) ───────────────────────────────────────────────

/** The fields published for this person: their chosen name, and only the items they switched on. */
fun partnerShareFields(fs: FreedomState, link: PartnerLink, nowMs: Long): Map<String, Any> {
    val out = linkedMapOf<String, Any>(
        "displayName" to link.myName.trim().ifBlank { "Your partner" }.take(PARTNER_NAME_MAX),
        "updatedAt" to nowMs
    )
    val s = fs.struggles.firstOrNull { it.id == link.struggleId } ?: return out
    if (link.shareStreak) out["streakStart"] = s.streakStartMs
    if (link.shareCheckIns) {
        fs.checkIns.filter { it.struggleId == s.id }.maxOfOrNull { it.date }?.let { out["lastCheckIn"] = it }
    }
    return out
}

/** The same fields without the timestamp: a write is only needed when this changes. */
fun partnerShareContent(fs: FreedomState, link: PartnerLink): Map<String, Any> =
    partnerShareFields(fs, link, 0L) - "updatedAt"

/** True when a slip was recorded for [struggleId] between [before] and [after]. */
fun slipRecorded(before: FreedomState?, after: FreedomState, struggleId: String): Boolean {
    if (before == null || struggleId.isBlank()) return false
    val was = before.struggles.firstOrNull { it.id == struggleId }?.pastRuns?.size ?: return false
    val now = after.struggles.firstOrNull { it.id == struggleId }?.pastRuns?.size ?: return false
    return now > was
}

/**
 * The document id of a message. It carries the sender, the kind and the hour, so a sender can't flood their
 * partner: a second message of the same kind in the same hour lands on the same id and is refused.
 * (firestore.rules checks the same shape and that [atMs] is close to the server's clock.)
 */
/** One per sender, kind and hour. [slot] is an opaque tag for the kind (PairCrypto.tag), so the id doesn't say what it is. */
fun partnerMessageId(uid: String, slot: String, atMs: Long): String = "${uid}_${slot}_${atMs / HOUR_MS}"

fun partnerStreakDays(streakStartMs: Long, nowMs: Long): Int = ((nowMs - streakStartMs).coerceAtLeast(0L) / DAY_MS).toInt()

/** "today", "yesterday", "3 days ago", or null if [date] isn't a date. */
fun daysAgoLabel(date: String, today: String, zone: TimeZone = TimeZone.getDefault()): String? {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = zone; isLenient = false }
    val d = runCatching { fmt.parse(date) }.getOrNull() ?: return null
    val t = runCatching { fmt.parse(today) }.getOrNull() ?: return null
    val gap = Calendar.getInstance(zone).run {
        time = t; val a = timeInMillis
        time = d; val b = timeInMillis
        Math.round((a - b) / DAY_MS.toDouble()).toInt()
    }
    return when {
        gap <= 0 -> "today"
        gap == 1 -> "yesterday"
        else -> "$gap days ago"
    }
}

/** "just now", "5 min ago", "3 h ago", "2 days ago". */
fun agoLabel(thenMs: Long, nowMs: Long): String {
    val m = ((nowMs - thenMs).coerceAtLeast(0L)) / 60_000L
    return when {
        m < 1 -> "just now"
        m < 60 -> "$m min ago"
        m < 24 * 60 -> "${m / 60} h ago"
        else -> "${m / (24 * 60)} ${if (m / (24 * 60) == 1L) "day" else "days"} ago"
    }
}

/** Messages from the partner that arrived after [sinceMs]. */
fun unreadFromPartner(messages: List<PartnerMessageDoc>, myUid: String, sinceMs: Long): List<PartnerMessageDoc> =
    messages.filter { it.fromUid != myUid && it.createdAt > sinceMs }

fun partnerInviteText(code: String): String =
    "I'd like you to be my accountability partner in HolySteps. Open HolySteps, tap Profile, then Accountability partner, and enter this code: $code"

// ── Storage (inside Freedom's encrypted file) ────────────────────────────────

internal fun PartnerLink.toJson(): org.json.JSONObject = org.json.JSONObject().apply {
    put("pair", pairId); put("code", inviteCode); put("sec", secret); put("name", myName); put("sid", struggleId)
    put("streak", shareStreak); put("checkins", shareCheckIns); put("slips", alertSlips); put("prot", alertProtection)
    put("seen", seenMs); put("notified", notifiedMs)
    put("pending", org.json.JSONArray().apply { pending.forEach { put(it.name) } })
}

internal fun parsePartnerLink(o: org.json.JSONObject?): PartnerLink? {
    if (o == null) return null
    val id = o.optString("pair").takeIf { it.isNotBlank() } ?: return null
    val pending = mutableSetOf<PartnerKind>()
    o.optJSONArray("pending")?.let { a ->
        for (i in 0 until a.length()) PartnerKind.values().firstOrNull { it.name == a.optString(i) }?.let { pending += it }
    }
    return PartnerLink(
        pairId = id, inviteCode = o.optString("code"), secret = o.optString("sec"), myName = o.optString("name"), struggleId = o.optString("sid"),
        shareStreak = o.optBoolean("streak"), shareCheckIns = o.optBoolean("checkins"),
        alertSlips = o.optBoolean("slips"), alertProtection = o.optBoolean("prot"),
        seenMs = o.optLong("seen"), notifiedMs = o.optLong("notified"), pending = pending
    )
}
