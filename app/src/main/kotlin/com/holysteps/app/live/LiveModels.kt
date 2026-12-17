package com.holysteps.app.live

import org.json.JSONObject

/**
 * Live Rooms: voice rooms inside a group (habit circle, cycle circle, family relay, faith league), run like an audio
 * "space": a host, up to two co-hosts and a stage of speakers; everyone else listens and can raise a hand.
 *
 * Everything here is plain logic with no Android dependencies, so it is unit-tested (LiveModelsTest). The server
 * (HolySteps-admin/src/liveCore.ts) enforces the same rules; the app only uses them to decide what to show.
 */

enum class LiveGroupType(val code: String, val collection: String) {
    HABIT("habit", "habitCircles"),
    CYCLE("cycle", "cycleCircles"),
    FAMILY("family", "familyRelays"),
    FAITH("faith", "faithLeagues");

    companion object {
        fun fromCode(code: String?): LiveGroupType? = entries.firstOrNull { it.code == code }
        /** The sealed-group kind (SealedGroups meta "kind") a type's groups have. */
        fun fromKind(kind: String?): LiveGroupType? = when (kind) { "habit" -> HABIT; "cycle" -> CYCLE; "family" -> FAMILY; "faith" -> FAITH; else -> null }
        /** A route's ct: "cycle" (an old group) or "sg-cycle" (a sealed group). */
        fun parseCt(ct: String?): Pair<LiveGroupType, Boolean>? {
            val sealed = ct?.startsWith("sg-") == true
            return fromCode(if (sealed) ct!!.removePrefix("sg-") else ct)?.let { it to sealed }
        }
    }
}

/**
 * [ownerUid] is whoever leads the group itself (habit circle owner, cycle circle moderator, relay or league creator).
 * [sealed]: [id] is a sealed group (sg/{id}, 1.4.392); its rooms are under sg/{id}/liveRooms, and [legacyId] is the old
 * group it was moved from, if any (rooms old apps start are still under that old group until the forced update).
 */
data class LiveGroup(val type: LiveGroupType, val id: String, val name: String, val ownerUid: String = "",
                     val sealed: Boolean = false, val legacyId: String? = null) {
    val key: String get() = "${type.code}:$id"
    /** The route's ct for this group. */
    val ct: String get() = if (sealed) "sg-${type.code}" else type.code
    /** Where the server keeps this group's rooms (Firestore paths, members read them). */
    val roomCollections: List<String> get() = if (!sealed) listOf("${type.collection}/$id/liveRooms")
        else listOfNotNull("sg/$id/liveRooms", legacyId?.let { "${type.collection}/$it/liveRooms" })

    companion object {
        /** A sealed group's live-room group, with the old group it was moved from (known on this phone after the move). */
        fun sealed(type: LiveGroupType, gid: String, name: String, ownerUid: String = "", movedFrom: String? = null): LiveGroup {
            val legacy = movedFrom?.takeIf { it.substringBefore('/') == type.collection }?.substringAfter('/')?.takeIf { it.isNotBlank() }
            return LiveGroup(type, gid, name, ownerUid, sealed = true, legacyId = legacy)
        }
    }
}

/**
 * A sealed group's room title: the server keeps only "Live room" and, from the host's phone, the title sealed with the
 * group key ({v:2, kid, box}, AAD "sg/{gid}/liveRooms"; the room id isn't known when sealing). Members open it here.
 */
object LiveSealedTitle {
    fun context(gid: String) = "sg/$gid/liveRooms"

    /** (kid, box) with the newest key this phone holds for [gid], or null without one (then only "Live room" is sent). */
    fun seal(ctx: android.content.Context, gid: String, title: String): Pair<Int, String>? {
        val kid = (100 downTo 0).firstOrNull { com.holysteps.app.data.SealedKeys.secret(ctx, gid, it) != null } ?: return null
        val key = com.holysteps.app.data.SealedKeys.key(ctx, gid, kid) ?: return null
        return kid to com.holysteps.app.data.SealedCrypto.seal(key, org.json.JSONObject().put("title", title), context(gid))
    }

    /** The room's real title, when it carries a sealed one this phone can open. */
    fun open(ctx: android.content.Context, gid: String, d: Map<String, Any?>): String? {
        val kid = (d["kid"] as? Number)?.toInt() ?: return null
        val key = com.holysteps.app.data.SealedKeys.key(ctx, gid, kid) ?: return null
        return com.holysteps.app.data.SealedCrypto.open(key, d["box"] as? String, context(gid))?.optString("title")
            ?.let { LiveRules.cleanTitle(it) }?.takeIf { it.isNotBlank() }
    }

    /** [info] with its sealed title opened, for a room of [group]. */
    fun apply(ctx: android.content.Context?, group: LiveGroup, info: LiveRoomInfo, d: Map<String, Any?>): LiveRoomInfo =
        if (ctx == null || !group.sealed) info else open(ctx, group.id, d)?.let { info.copy(title = it) } ?: info
}

enum class LiveKind(val code: String) {
    TALK("talk"), WALK("walk");

    /** The kind's name in the person's own wording. */
    fun label(faith: Boolean): String = when (this) {
        TALK -> "Live room"
        WALK -> if (faith) "Prayer walk" else "Walk together"
    }

    fun emoji(): String = if (this == WALK) "🚶" else "🎙️"

    companion object {
        fun fromCode(code: String?): LiveKind = if (code == "walk") WALK else TALK
    }
}

enum class LiveStatus { SCHEDULED, LIVE, ENDED, CANCELED }

enum class LiveRole(val label: String) {
    HOST("Host"), COHOST("Co-host"), SPEAKER("Speaker"), LISTENER("Listening");

    val onStage: Boolean get() = this != LISTENER
    val runsRoom: Boolean get() = this == HOST || this == COHOST
}

/** A room as members see it in Firestore ({group}/{id}/liveRooms/{rid}). Written only by the server. */
data class LiveRoomInfo(
    val id: String,
    val title: String,
    val kind: LiveKind,
    val status: LiveStatus,
    val hostUid: String,
    val hostName: String,
    val cohostUids: List<String> = emptyList(),
    val speakerUids: List<String> = emptyList(),
    val openMic: Boolean = false,
    val locked: Boolean = false,
    val scheduledAt: Long = 0L,
    val startedAt: Long = 0L,
    val participantCount: Int = 0,
    val hostAwaySince: Long = 0L,
    val endReason: String = ""
) {
    fun roleOf(uid: String): LiveRole = when {
        uid.isBlank() -> LiveRole.LISTENER
        uid == hostUid -> LiveRole.HOST
        uid in cohostUids -> LiveRole.COHOST
        uid in speakerUids -> LiveRole.SPEAKER
        else -> LiveRole.LISTENER
    }

    fun canSpeak(uid: String): Boolean = roleOf(uid).onStage || openMic

    companion object {
        /** Reads a Firestore document's fields; anything malformed falls back to a safe default. */
        fun from(id: String, d: Map<String, Any?>): LiveRoomInfo? {
            val status = when (d["status"]) {
                "scheduled" -> LiveStatus.SCHEDULED
                "live" -> LiveStatus.LIVE
                "ended" -> LiveStatus.ENDED
                "canceled" -> LiveStatus.CANCELED
                else -> return null
            }
            fun str(k: String) = (d[k] as? String).orEmpty()
            fun num(k: String) = (d[k] as? Number)?.toLong() ?: 0L
            fun list(k: String) = (d[k] as? List<*>)?.filterIsInstance<String>().orEmpty()
            return LiveRoomInfo(
                id = id,
                title = LiveRules.cleanTitle(str("title")).ifBlank { "Live room" },
                kind = LiveKind.fromCode(d["kind"] as? String),
                status = status,
                hostUid = str("hostUid"),
                hostName = str("hostName").take(40).ifBlank { "Someone" },
                cohostUids = list("cohostUids"),
                speakerUids = list("speakerUids"),
                openMic = d["openMic"] == true,
                locked = d["locked"] == true,
                scheduledAt = num("scheduledAt"),
                startedAt = num("startedAt"),
                participantCount = num("participantCount").toInt().coerceIn(0, 10_000),
                hostAwaySince = num("hostAwaySince"),
                endReason = str("endReason")
            )
        }
    }
}

object LiveRules {
    const val TITLE_MAX = 80
    const val MAX_SCHEDULE_AHEAD_MS = 30L * 86_400_000L
    /** Plan rank needed to host (Plus and up). Joining is free. Matches the server's HOST_MIN_RANK. */
    const val HOST_MIN_RANK = 2
    const val REACTION_MIN_GAP_MS = 900L
    const val STEPS_EVERY_MS = 30_000L
    val REACTIONS = listOf("🙏", "❤️", "🙌", "👏", "🔥", "😊")
    val REPORT_REASONS = listOf(
        "harassment" to "Harassment or bullying",
        "hate" to "Hateful speech",
        "sexual" to "Sexual content",
        "violence" to "Threats or violence",
        "self_harm" to "Someone may be at risk of harming themselves",
        "spam" to "Spam or scams",
        "other" to "Something else"
    )

    fun cleanTitle(raw: String): String =
        raw.replace(Regex("[\\u0000-\\u001f\\u007f<>]"), " ").replace(Regex("\\s+"), " ").trim().take(TITLE_MAX).trim()

    /** Why a room can't be started with this title and time, or null if it's fine. A [startAt] of 0 means now. */
    fun problem(title: String, startAt: Long, now: Long): String? = when {
        cleanTitle(title).length < 2 -> "Give the room a name."
        startAt != 0L && startAt < now + 2 * 60_000L -> "Pick a time a few minutes from now, or start it now."
        startAt != 0L && startAt > now + MAX_SCHEDULE_AHEAD_MS -> "You can schedule up to 30 days ahead."
        else -> null
    }

    /** Live rooms first, then upcoming ones soonest first. Ended rooms are left out. */
    fun forList(rooms: List<LiveRoomInfo>): List<LiveRoomInfo> =
        rooms.filter { it.status == LiveStatus.LIVE || it.status == LiveStatus.SCHEDULED }
            .sortedWith(compareBy<LiveRoomInfo> { if (it.status == LiveStatus.LIVE) 0 else 1 }.thenBy { it.scheduledAt })
}

/** Someone in the room right now, as the voice connection reports them. */
data class LivePerson(
    val uid: String,
    val name: String,
    val role: LiveRole,
    val isMe: Boolean,
    val speaking: Boolean = false,
    val micOn: Boolean = false,
    /** The host muted them (shown on the host's screen until they unmute). */
    val mutedByHost: Boolean = false,
    /** When they raised their hand (0 if it's down). */
    val handAt: Long = 0L,
    /** Steps taken since they joined a walk room, if they share them. */
    val steps: Long? = null,
    /** Their audio can't be decrypted on this phone (LiveKit E2EE reported a failure); never played unencrypted. */
    val cantDecrypt: Boolean = false
)

object LiveOrder {
    private fun roleRank(r: LiveRole) = when (r) { LiveRole.HOST -> 0; LiveRole.COHOST -> 1; LiveRole.SPEAKER -> 2; LiveRole.LISTENER -> 3 }

    /** The stage: host, co-hosts, then speakers (and, with an open mic, everyone who is talking). */
    fun stage(people: List<LivePerson>, openMic: Boolean): List<LivePerson> =
        people.filter { it.role.onStage || (openMic && it.micOn) }
            .sortedWith(compareBy<LivePerson> { roleRank(it.role) }.thenBy { it.name.lowercase() })

    /** Everyone else; raised hands first (longest waiting first), then by name. */
    fun audience(people: List<LivePerson>, openMic: Boolean): List<LivePerson> {
        val stage = stage(people, openMic).map { it.uid }.toSet()
        return people.filter { it.uid !in stage }
            .sortedWith(compareBy<LivePerson> { if (it.handAt > 0) 0 else 1 }.thenBy { if (it.handAt > 0) it.handAt else 0 }.thenBy { it.name.lowercase() })
    }

    fun hands(people: List<LivePerson>): List<LivePerson> =
        people.filter { it.handAt > 0 && !it.role.onStage }.sortedBy { it.handAt }
}

/** Small messages people send each other over the voice connection: a reaction, or how many steps they've walked. */
sealed class LiveSignal {
    data class Reaction(val emoji: String) : LiveSignal()
    data class Steps(val steps: Long, val walking: Boolean) : LiveSignal()
    /** A hand raised or lowered, sent as well as the room attribute so the host can't miss it. */
    data class Hand(val up: Boolean) : LiveSignal()
    /** The host's "not now" to a raised hand. */
    object Decline : LiveSignal()

    fun encode(): ByteArray = when (this) {
        is Reaction -> JSONObject().put("t", "react").put("e", emoji)
        is Steps -> JSONObject().put("t", "steps").put("n", steps).put("w", walking)
        is Hand -> JSONObject().put("t", "hand").put("u", up)
        is Decline -> JSONObject().put("t", "decline")
    }.toString().toByteArray(Charsets.UTF_8)

    companion object {
        const val TOPIC = "hs"

        /** Anything unexpected (a modified app, a newer version) is ignored. */
        fun decode(bytes: ByteArray): LiveSignal? {
            if (bytes.size > 512) return null
            return try {
                val j = JSONObject(String(bytes, Charsets.UTF_8))
                when (j.optString("t")) {
                    "react" -> j.optString("e").takeIf { it in LiveRules.REACTIONS }?.let { Reaction(it) }
                    "steps" -> j.optLong("n", -1).takeIf { it in 0..200_000 }?.let { Steps(it, j.optBoolean("w", false)) }
                    "hand" -> Hand(j.optBoolean("u", false))
                    "decline" -> Decline
                    else -> null
                }
            } catch (_: Exception) { null }
        }
    }
}

/** Lets an action through at most once per [gapMs]. */
class Throttle(private val gapMs: Long, private val clock: () -> Long = System::currentTimeMillis) {
    private var last = Long.MIN_VALUE / 2
    fun allow(): Boolean {
        val t = clock()
        if (t - last < gapMs) return false
        last = t
        return true
    }
}

/** Steps since joining, from a step-counter sensor that only ever counts up (and resets when the phone restarts). */
class StepTally {
    private var base = -1L
    private var lastRaw = -1L
    private var carried = 0L
    var total = 0L
        private set

    fun onSensor(raw: Long) {
        if (raw < 0) return
        if (base < 0) { base = raw; lastRaw = raw; return }
        if (raw < lastRaw) { carried = total; base = raw }   // the counter restarted from zero
        lastRaw = raw
        total = carried + (raw - base)
    }
}
