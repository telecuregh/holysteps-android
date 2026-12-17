package com.holysteps.app.live

import com.holysteps.app.data.sealedPrefs
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.holysteps.app.data.PushRegistry
import com.twilio.audioswitch.AudioDevice
import io.livekit.android.AudioOptions
import io.livekit.android.ConnectOptions
import io.livekit.android.LiveKit
import io.livekit.android.LiveKitOverrides
import io.livekit.android.RoomOptions
import io.livekit.android.e2ee.BaseKeyProvider
import io.livekit.android.e2ee.E2EEOptions
import io.livekit.android.e2ee.E2EEState
import io.livekit.android.events.DisconnectReason
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.participant.AudioTrackPublishDefaults
import io.livekit.android.room.participant.AudioPresets
import io.livekit.android.room.participant.LocalParticipant
import io.livekit.android.room.participant.Participant
import io.livekit.android.room.track.DataPublishReliability
import io.livekit.android.room.track.LocalAudioTrackOptions
import io.livekit.android.room.track.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/**
 * The live room this phone is in (there is only ever one). Owns the voice connection (LiveKit), follows the room
 * document for roles and settings, sends and receives reactions and walk steps, and keeps the foreground service
 * running so the room carries on with the screen off. Everything the host decides goes through the server (LiveApi),
 * which tells the voice server; this class only reflects what the voice server says.
 */
// Holds only the application context (and the voice room, which holds the same), never an Activity.
@android.annotation.SuppressLint("StaticFieldLeak")
object LiveRoomManager {
    private const val TAG = "LiveRoom"

    enum class Phase { IDLE, CONNECTING, LIVE, RECONNECTING, ENDED }

    data class Reaction(val id: Long, val uid: String, val emoji: String, val at: Long)
    data class AudioOutput(val name: String, val kind: String, val selected: Boolean)

    data class Ui(
        val phase: Phase = Phase.IDLE,
        val group: LiveGroup? = null,
        val rid: String = "",
        val title: String = "",
        val kind: LiveKind = LiveKind.TALK,
        val me: String = "",
        /** The room document: roles, open mic, lock. */
        val info: LiveRoomInfo? = null,
        /** What the voice server lets this phone do right now. */
        val canSpeak: Boolean = false,
        val micOn: Boolean = false,
        /** The host (or a co-host) muted this phone's mic; cleared when the person unmutes. */
        val mutedByHost: Boolean = false,
        val handUp: Boolean = false,
        val people: List<LivePerson> = emptyList(),
        val reactions: List<Reaction> = emptyList(),
        /** Why the room closed for this phone (ended, removed, connection lost). */
        val endMessage: String? = null,
        /** "You were here 12 min · up to 5 people" after a room closes. */
        val endSummary: String? = null,
        /** True when "Rejoin" makes sense (the connection dropped; nobody ended or removed anything). */
        val canRejoin: Boolean = false,
        /** A one-off message to show (an error, "you can speak now"). */
        val notice: String? = null,
        val noticeId: Long = 0,
        val busy: Boolean = false,
        val shareSteps: Boolean = true,
        val myRole: LiveRole = LiveRole.LISTENER,
        val audioOutputs: List<AudioOutput> = emptyList(),
        /** Audio in this room is end-to-end encrypted (LiveKit E2EE with the group's derived key); shown as a lock. */
        val encrypted: Boolean = false
    ) {
        val inRoom: Boolean get() = phase == Phase.CONNECTING || phase == Phase.LIVE || phase == Phase.RECONNECTING
        val stepsTogether: Long get() = people.sumOf { it.steps ?: 0L }
    }

    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var app: Context
    private var room: Room? = null
    private var eventsJob: Job? = null
    private var stepsJob: Job? = null
    private var docListener: kotlinx.coroutines.Job? = null
    private var speaking: Set<String> = emptySet()
    private val steps = mutableMapOf<String, Long>()
    private val reactionThrottle = Throttle(LiveRules.REACTION_MIN_GAP_MS)
    private val reactionIds = AtomicLong(1)
    private val noticeIds = AtomicLong(1)
    private var myTally = StepTally()
    private var stepListener: SensorEventListener? = null
    private var leaving = false
    private var lastSelfMic = 0L
    private var echoWarned = false
    private val handSignals = mutableMapOf<String, Long>()
    private val declinedAt = mutableMapOf<String, Long>()
    private val handNoticed = mutableSetOf<String>()
    private var switchedToEarpiece = false
    private var userPickedOutput = false
    private val speakStart = mutableMapOf<String, Long>()
    private val speakLast = mutableMapOf<String, Long>()
    private var collisionJob: Job? = null
    private var liveSince = 0L
    private var peakPeople = 0
    private val hostMuted = mutableSetOf<String>()
    /** Voice identities whose audio this phone can't decrypt right now (LiveKit E2EE state events). */
    private val cantDecrypt = mutableSetOf<String>()
    private var keyProvider: BaseKeyProvider? = null
    private var keyJob: Job? = null
    private val deviceListener: (List<AudioDevice>, AudioDevice?) -> Unit = { _, _ -> scope.launch { refreshOutputs() } }

    fun init(ctx: Context) {
        if (!::app.isInitialized) app = ctx.applicationContext
        LiveStudy.env = {
            val u = _ui.value
            LiveStudy.Env(
                u.me, u.info,
                nameOf = { uid -> u.people.firstOrNull { it.uid == uid }?.name?.takeIf { it.isNotBlank() } ?: "Someone" },
                isHost = { id -> voiceRole(id) == LiveRole.HOST },
                isLeader = { id -> voiceRole(id).runsRoom },
            )
        }
        LiveStudy.publisher = { data, to ->
            room?.let { r ->
                scope.launch { runCatching { r.localParticipant.publishData(data, DataPublishReliability.RELIABLE, StudySignal.TOPIC, to?.map { Participant.Identity(it) }) } }
            }
        }
    }

    private fun notice(text: String) = _ui.update { it.copy(notice = text, noticeId = noticeIds.incrementAndGet()) }
    fun clearNotice() = _ui.update { it.copy(notice = null) }

    private fun myUid(): String = if (::app.isInitialized) com.holysteps.app.data.relay.LocalIdentity.id(app) else ""

    /**
     * A participant's role by voice identity (or this phone's member id for itself). The host is the participant whose
     * token carries hs_role=host: only the server can set that attribute, and the identity is random per token, so
     * group member ids never match it. Co-hosts are the identities the room's sealed state lists (a web host adds
     * its own). This phone's own role is the one it joined with.
     */
    private fun voiceRole(id: String): LiveRole {
        if (id.isBlank()) return LiveRole.LISTENER
        val u = _ui.value
        val r = room
        if (id == u.me || id == r?.localParticipant?.identity?.value) {
            return if (LiveE2ee.isHostAttr(r?.localParticipant?.attributes)) LiveRole.HOST else u.myRole
        }
        val p = r?.remoteParticipants?.get(Participant.Identity(id))
        if (p != null && LiveE2ee.isHostAttr(p.attributes)) return LiveRole.HOST
        val role = u.info?.roleOf(id) ?: LiveRole.LISTENER
        // A member id that happens to equal the stored hostUid is not a voice identity; only the token marks the host.
        return if (role == LiveRole.HOST) LiveRole.LISTENER else role
    }

    // ── Starting, joining, leaving ───────────────────────────────────────────

    sealed class CreateOutcome {
        object Live : CreateOutcome()
        object Scheduled : CreateOutcome()
        data class AlreadyLive(val rid: String) : CreateOutcome()
        object NeedsPlan : CreateOutcome()
        data class Failed(val message: String) : CreateOutcome()
    }

    /** Starts a room now ([startAt] 0) or schedules it. A live room is joined straight away. */
    suspend fun create(ctx: Context, group: LiveGroup, title: String, kind: LiveKind, startAt: Long, openMic: Boolean): CreateOutcome {
        init(ctx)
        LiveRules.problem(title, startAt, System.currentTimeMillis())?.let { return CreateOutcome.Failed(it) }
        val body = LiveApi.body("create", group).put("kind", kind.code).put("openMic", openMic)
        // The title stays in the group's end-to-end encrypted state; the server never sees it.
        body.put("title", LiveRules.cleanTitle(title))
        if (startAt > 0) body.put("startAt", startAt)
        if (startAt == 0L && _ui.value.inRoom) leave()
        return when (val r = LiveApi.call(body)) {
            is LiveResult.Ok -> {
                if (r.body.optString("status") == "scheduled") CreateOutcome.Scheduled
                else {
                    val j = LiveJoin.from(r.body) ?: return CreateOutcome.Failed("The room started, but its voice link looked wrong. Try joining it.")
                    connect(group, j)
                    CreateOutcome.Live
                }
            }
            is LiveResult.Rejected -> when (r.code) {
                "already_live" -> CreateOutcome.AlreadyLive(r.body.optString("rid"))
                "plan" -> CreateOutcome.NeedsPlan
                else -> CreateOutcome.Failed(r.message)
            }
            else -> CreateOutcome.Failed(LiveApi.messageFor(r))
        }
    }

    /** Starts a room that was scheduled (host only) and joins it. Returns an error message, or null. */
    suspend fun startScheduled(ctx: Context, group: LiveGroup, rid: String): String? {
        init(ctx)
        if (_ui.value.inRoom) leave()
        return when (val r = LiveApi.call(LiveApi.body("start", group, rid))) {
            is LiveResult.Ok -> { val j = LiveJoin.from(r.body) ?: return "Couldn't open the room's voice link."; connect(group, j); null }
            else -> LiveApi.messageFor(r)
        }
    }

    suspend fun cancelScheduled(group: LiveGroup, rid: String): String? =
        when (val r = LiveApi.call(LiveApi.body("cancel", group, rid))) { is LiveResult.Ok -> null; else -> LiveApi.messageFor(r) }

    /** Joins a live room. Returns an error message for the person, or null when the connection is on its way. */
    suspend fun join(ctx: Context, group: LiveGroup, rid: String): String? {
        init(ctx)
        val cur = _ui.value
        if (cur.inRoom && cur.rid == rid) return null
        if (cur.inRoom) leave()
        _ui.value = Ui(phase = Phase.CONNECTING, group = group, rid = rid, me = myUid(), shareSteps = LivePrefs.shareSteps(app))
        return when (val r = LiveApi.call(LiveApi.body("join", group, rid))) {
            is LiveResult.Ok -> {
                val j = LiveJoin.from(r.body)
                if (j == null) { _ui.value = Ui(); "Couldn't open the room's voice link." } else { connect(group, j); null }
            }
            else -> { _ui.value = Ui(); LiveApi.messageFor(r) }
        }
    }

    private suspend fun connect(group: LiveGroup, j: LiveJoin) {
        cleanup(release = true)
        leaving = false
        val me = myUid()
        // End-to-end encryption is not optional: without the group key there is no room, never a plaintext fallback.
        val kg = LiveE2ee.groupKey(app, group.id)
        val key = if (kg != null && j.room.isNotBlank()) runCatching { LiveE2ee.roomKey(kg, j.room) }.getOrNull() else null
        if (key == null) {
            _ui.value = Ui(phase = Phase.ENDED, group = group, rid = j.rid, title = j.title, kind = j.kind, me = me,
                endMessage = "This room couldn't be end-to-end encrypted on this phone, so it didn't open. Open the group once, then try again.", canRejoin = true)
            return
        }
        val kp = BaseKeyProvider(enableSharedKey = true)   // LiveKit's default ratchet settings, unchanged (shared spec)
        kp.setSharedKey(key)
        keyProvider = kp
        _ui.value = Ui(
            phase = Phase.CONNECTING, group = group, rid = j.rid, title = j.title, kind = j.kind, me = me,
            canSpeak = j.role.onStage || j.openMic, myRole = j.role, shareSteps = LivePrefs.shareSteps(app), encrypted = true
        )
        PushRegistry.want(app, PushRegistry.LIVE, true)
        val r = LiveKit.create(
            app,
            RoomOptions(
                adaptiveStream = false, dynacast = false,
                e2eeOptions = E2EEOptions(keyProvider = kp),
                audioTrackCaptureDefaults = LocalAudioTrackOptions(noiseSuppression = true, echoCancellation = true, autoGainControl = true, highPassFilter = true, typingNoiseDetection = true),
                audioTrackPublishDefaults = AudioTrackPublishDefaults(audioBitrate = AudioPresets.SPEECH.maxBitrate, dtx = true, red = true)
            ),
            LiveKitOverrides(audioOptions = AudioOptions(disableCommunicationModeWorkaround = false))
        )
        room = r
        r.audioSwitchHandler?.let { h ->
            // A room is for listening with the phone on a table: use the loud speaker unless headphones or Bluetooth are connected.
            h.preferredDeviceList = listOf(AudioDevice.BluetoothHeadset::class.java, AudioDevice.WiredHeadset::class.java, AudioDevice.Speakerphone::class.java, AudioDevice.Earpiece::class.java)
            // A phone call (or anything else taking the audio) mutes the mic so nobody hears the other conversation.
            h.onAudioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) scope.launch { if (_ui.value.micOn) setMic(false) }
            }
            h.registerAudioDeviceChangeListener(deviceListener)
        }
        eventsJob = scope.launch { r.events.collect { e -> onEvent(r, e) } }
        followGroupKey(group.id, j.room, kp)
        LiveRoomService.start(app, j.title, mic = false)
        listenToDoc(group, j.rid)
        try {
            r.connect(j.url, j.token, ConnectOptions(autoSubscribe = true))
            if (room !== r) { runCatching { r.disconnect() }; return }   // the person left while it was connecting
            _ui.update { it.copy(phase = Phase.LIVE) }
            liveSince = SystemClock.elapsedRealtime(); peakPeople = 0
            refresh()
            refreshOutputs()
            if (j.kind == LiveKind.WALK) startSteps()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (room !== r || leaving) return
            Log.w(TAG, "connect failed", e)
            cleanup(release = true)
            _ui.update { it.copy(phase = Phase.ENDED, endMessage = "Couldn't connect to the room. Check your connection and try again.", canRejoin = true) }
        }
    }

    /** Leaves the room (the room carries on for everyone else). */
    fun leave() {
        leaving = true
        val r = room
        cleanup(release = true)
        r?.let { runCatching { it.disconnect() } }
        _ui.value = Ui()
    }

    /** Closes the "room ended" view. */
    fun dismissEnded() { if (_ui.value.phase == Phase.ENDED) { cleanup(release = true); _ui.value = Ui() } }

    suspend fun rejoin(ctx: Context): String? {
        val u = _ui.value
        val g = u.group ?: return "Open the room again from your group."
        return join(ctx, g, u.rid)
    }

    /**
     * A rekey during the room (someone removed from the group) changes Kg: members who received the new key switch the
     * room's shared key to the new derived one. The removed person never gets it, so they stop hearing.
     */
    private fun followGroupKey(gid: String, roomName: String, kp: BaseKeyProvider) {
        keyJob?.cancel()
        var epoch = com.holysteps.app.data.relay.RelayGroups.get(app, gid)?.epoch
        keyJob = scope.launch {
            com.holysteps.app.data.relay.RelayGroups.groups.collect { all ->
                val e = all[gid]?.epoch ?: return@collect
                if (e == epoch) return@collect
                epoch = e
                val kg = LiveE2ee.groupKey(app, gid) ?: return@collect
                runCatching { kp.setSharedKey(LiveE2ee.roomKey(kg, roomName)) }.onFailure { Log.w(TAG, "room key update failed") }
            }
        }
    }

    private fun cleanup(release: Boolean) {
        keyJob?.cancel(); keyJob = null
        cantDecrypt.clear()
        eventsJob?.cancel(); eventsJob = null
        stopSteps()
        docListener?.cancel(); docListener = null; roomJob?.cancel(); roomJob = null
        speaking = emptySet()
        hostMuted.clear()
        LiveStudy.reset()
        handSignals.clear(); declinedAt.clear(); handNoticed.clear()
        switchedToEarpiece = false; userPickedOutput = false
        speakStart.clear()
        speakLast.clear()
        collisionJob?.cancel()
        echoWarned = false
        steps.clear()
        room?.let { r ->
            r.audioSwitchHandler?.unregisterAudioDeviceChangeListener(deviceListener)
            if (release) runCatching { r.release() }
        }
        if (release) { room = null; keyProvider = null }
        if (::app.isInitialized) LiveRoomService.stop(app)
    }

    private fun ended(message: String, canRejoin: Boolean) {
        val mins = if (liveSince > 0) ((SystemClock.elapsedRealtime() - liveSince) / 60000).toInt() else 0
        val summary = if (liveSince > 0 && !canRejoin) "You were here ${if (mins < 1) "under a minute" else "$mins min"} · up to $peakPeople ${if (peakPeople == 1) "person" else "people"}" else null
        liveSince = 0L
        val r = room
        cleanup(release = true)
        r?.let { runCatching { it.disconnect() } }
        _ui.update { it.copy(phase = Phase.ENDED, endMessage = message, endSummary = summary, canRejoin = canRejoin, micOn = false, people = emptyList(), busy = false) }
    }

    // ── Following the room ───────────────────────────────────────────────────

    private var roomJob: kotlinx.coroutines.Job? = null

    private fun listenToDoc(group: LiveGroup, rid: String) {
        roomJob?.cancel()
        if (!::app.isInitialized) return
        roomJob = scope.launch {
            LiveApi.rooms(app, group.id).collect { list ->
                val info = list.firstOrNull { it.id == rid } ?: return@collect
                val me = _ui.value.me
                _ui.update { it.copy(info = info, title = info.title, myRole = info.roleOf(me)) }
                if (info.status == LiveStatus.ENDED && _ui.value.inRoom) ended("This room has ended.", canRejoin = false)
                else refresh()
            }
        }
    }

    private fun onEvent(r: Room, e: RoomEvent) {
        if (r !== room) return
        when (e) {
            is RoomEvent.Reconnecting -> _ui.update { it.copy(phase = Phase.RECONNECTING) }
            is RoomEvent.Reconnected -> { _ui.update { it.copy(phase = Phase.LIVE) }; refresh() }
            is RoomEvent.Disconnected -> if (!leaving) onDisconnected(e.reason)
            is RoomEvent.ParticipantConnected -> {
                refresh()
                // Newcomers see everyone's walk straight away instead of waiting for the next update.
                e.participant.identity?.let { id -> sendSteps(listOf(id)) }
                e.participant.identity?.value?.let { LiveStudy.sendSnapshotTo(it) }
            }
            is RoomEvent.ParticipantDisconnected -> { e.participant.identity?.value?.let { steps.remove(it); cantDecrypt.remove(it) }; refresh() }
            is RoomEvent.TrackE2EEStateEvent -> {
                // A frame that can't be decrypted is dropped by LiveKit (never played in the clear); say whose it is.
                val id = e.participant.identity?.value
                if (id != null && e.participant !is LocalParticipant) {
                    when (e.state) {
                        E2EEState.DECRYPTION_FAILED, E2EEState.MISSING_KEY, E2EEState.INTERNAL_ERROR -> cantDecrypt.add(id)
                        E2EEState.OK, E2EEState.KEY_RATCHETED -> cantDecrypt.remove(id)
                        else -> {}
                    }
                    refresh()
                }
            }
            is RoomEvent.ActiveSpeakersChanged -> {
                speaking = e.speakers.mapNotNull { it.identity?.value }.toSet()
                val now = SystemClock.elapsedRealtime()
                // A pause between sentences must not make a long talker look like a newcomer: keep a start time until they've been quiet for 4 s.
                speaking.forEach { speakStart.putIfAbsent(it, now); speakLast[it] = now }
                speakLast.entries.removeAll { now - it.value > 4000 }
                speakStart.keys.retainAll(speakLast.keys)
                checkCollision()
                refresh()
            }
            is RoomEvent.ParticipantPermissionsChanged -> {
                if (e.participant is LocalParticipant) onMyPermission(e.newPermissions?.canPublish == true)
                refresh()
            }
            is RoomEvent.DataReceived -> {
                val from = e.participant?.identity?.value ?: return
                if (e.topic == StudySignal.TOPIC) { LiveStudy.onData(from, e.data); return }
                if (e.topic != LiveSignal.TOPIC) return
                when (val s = LiveSignal.decode(e.data)) {
                    is LiveSignal.Reaction -> addReaction(from, s.emoji)
                    is LiveSignal.Steps -> { steps[from] = s.steps; refresh() }
                    is LiveSignal.Hand -> { if (s.up) handSignals[from] = System.currentTimeMillis() else handSignals.remove(from); refresh() }
                    is LiveSignal.Decline -> {
                        // Only the room's hosts can send this (the token's hs_role=host, or a listed co-host); ignore anyone else.
                        if (voiceRole(from).runsRoom) {
                            if (_ui.value.handUp) raiseHand(false)
                            notice("The host can't bring you on stage right now. You can raise your hand again later.")
                        }
                    }
                    null -> {}
                }
            }
            is RoomEvent.TrackMuted -> {
                // The server muted my mic (not me, not a phone call): say so, and show the mic as off.
                if (e.participant is LocalParticipant && e.publication.source == Track.Source.MICROPHONE &&
                    SystemClock.elapsedRealtime() - lastSelfMic > 3000) {
                    _ui.update { it.copy(mutedByHost = true, micOn = false) }
                    notice("The host muted your mic. Tap the mic to speak again.")
                    LiveRoomService.update(app, _ui.value.title, mic = false)
                }
                refresh()
            }
            is RoomEvent.ParticipantAttributesChanged, is RoomEvent.ParticipantNameChanged,
            is RoomEvent.TrackUnmuted, is RoomEvent.TrackPublished, is RoomEvent.TrackUnpublished,
            is RoomEvent.LocalTrackSubscribed, is RoomEvent.TrackSubscribed, is RoomEvent.TrackUnsubscribed -> refresh()
            else -> {}
        }
    }

    private fun onDisconnected(reason: DisconnectReason) {
        val (msg, rejoin) = when (reason) {
            DisconnectReason.PARTICIPANT_REMOVED -> "The host removed you from this room." to false
            DisconnectReason.ROOM_DELETED, DisconnectReason.ROOM_CLOSED -> "This room has ended." to false
            DisconnectReason.DUPLICATE_IDENTITY -> "You joined this room on another device, so it closed here." to false
            DisconnectReason.CLIENT_INITIATED -> return
            else -> "The connection to the room was lost." to true
        }
        ended(msg, rejoin)
    }

    /** True when someone with a better claim to the floor is talking while my mic is open: the host or a co-host, or whoever started first. */
    private fun mustYield(): Boolean {
        val u = _ui.value
        // Speaking is reported by voice identity, so compare with this phone's own identity, not its member id.
        val me = room?.localParticipant?.identity?.value ?: u.me
        if (!u.micOn || me !in speaking || voiceRole(me).runsRoom) return false
        val mine = speakStart[me] ?: return false
        return (speaking - me).any { other ->
            if (voiceRole(other).runsRoom) true
            else {
                val theirs = speakStart[other] ?: return@any false
                // A clear head start wins; a dead heat goes to the lower id so both phones agree.
                theirs + 400 < mine || (kotlin.math.abs(theirs - mine) <= 400 && other < me)
            }
        }
    }

    /** Two mics talking at once (or two phones in one room feeding back): the later one is muted after a moment of overlap. */
    private fun checkCollision() {
        if (collisionJob?.isActive == true || !mustYield()) return
        collisionJob = scope.launch {
            delay(1500)
            if (mustYield()) {
                lastSelfMic = SystemClock.elapsedRealtime()
                setMic(false)
                notice("Someone else was already talking, so your mic was muted. Tap the mic when they finish.")
            }
        }
    }

    private fun onMyPermission(canPublish: Boolean) {
        val before = _ui.value.canSpeak
        _ui.update { it.copy(canSpeak = canPublish, handUp = if (canPublish) false else it.handUp, micOn = if (canPublish) it.micOn else false, mutedByHost = if (canPublish) it.mutedByHost else false) }
        if (canPublish && !before) notice("You can speak now. Tap the mic when you're ready.")
        if (!canPublish && before) {
            notice("You're listening now.")
            LiveRoomService.update(app, _ui.value.title, mic = false)
        }
    }

    /** Rebuilds the list of people from the voice connection and the room document. */
    private fun refresh() {
        val r = room ?: return
        fun person(p: Participant, isMe: Boolean): LivePerson? {
            val uid = p.identity?.value ?: return null
            return LivePerson(
                uid = uid,
                name = (p.name ?: "").trim().take(40).ifBlank { "Member" },
                role = voiceRole(uid),
                isMe = isMe,
                speaking = uid in speaking || p.isSpeaking,
                micOn = p.isMicrophoneEnabled,
                mutedByHost = !isMe && uid in hostMuted && !p.isMicrophoneEnabled,
                handAt = (p.attributes["hand"]?.toLongOrNull() ?: handSignals[uid] ?: 0L).let { at -> if (at > 0 && declinedAt[uid] == at) 0L else at },
                steps = if (isMe) (if (_ui.value.kind == LiveKind.WALK && _ui.value.shareSteps) myTally.total else null) else steps[uid],
                cantDecrypt = !isMe && uid in cantDecrypt
            )
        }
        r.remoteParticipants.values.forEach { p -> if (p.isMicrophoneEnabled) p.identity?.value?.let { hostMuted.remove(it) } }
        val people = buildList {
            person(r.localParticipant, true)?.let { add(it) }
            r.remoteParticipants.values.forEach { p -> person(p, false)?.let { add(it) } }
        }.distinctBy { it.uid } // the room screen keys tiles by person; a doubled connection (a rejoin) must not crash it
        val mine = people.firstOrNull { it.isMe }
        peakPeople = maxOf(peakPeople, people.size)
        handSignals.keys.retainAll(people.map { it.uid }.toSet())
        if (_ui.value.myRole == LiveRole.HOST || _ui.value.myRole == LiveRole.COHOST) {
            val raised = people.filter { it.handAt > 0 && !it.role.onStage && !it.isMe }
            handNoticed.retainAll(raised.map { it.uid }.toSet())
            raised.filter { handNoticed.add(it.uid) }.firstOrNull()?.let { notice("${it.name} wants to speak. Approve them under Raised hands.") }
        }
        _ui.update { it.copy(people = people, micOn = mine?.micOn ?: false, handUp = (mine?.handAt ?: 0L) > 0 || (it.handUp && it.busy)) }
    }

    // ── What the person does ─────────────────────────────────────────────────

    fun hasMicPermission(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Turns the mic on or off. The caller asks for the microphone permission first. */
    fun setMic(on: Boolean) {
        val r = room ?: return
        lastSelfMic = SystemClock.elapsedRealtime()
        if (on) _ui.update { it.copy(mutedByHost = false) }
        if (on && !_ui.value.canSpeak) { notice("Raise your hand to ask to speak."); return }
        if (on && !hasMicPermission(app)) { notice("Allow the microphone to speak."); return }
        scope.launch {
            try {
                if (on) LiveRoomService.update(app, _ui.value.title, mic = true)   // the foreground service must allow the mic first
                r.localParticipant.setMicrophoneEnabled(on)
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                Log.w(TAG, "mic", e)
                notice("Couldn't turn the mic on. Try again.")
            }
            val now = r.localParticipant.isMicrophoneEnabled
            _ui.update { it.copy(micOn = now) }
            if (now) autoEarpiece() else restoreSpeaker()
            // Two phones in one room with the speaker on squeal; say so once, and how to stop it.
            if (now && !echoWarned && r.audioSwitchHandler?.selectedAudioDevice is AudioDevice.Speakerphone) {
                echoWarned = true
                notice("Loud squealing? Phones in the same room feed back on speaker. Use headphones or the earpiece (top right), or keep other phones' mics muted.")
            }
            if (!now) LiveRoomService.update(app, _ui.value.title, mic = false)
            refresh()
        }
    }

    private suspend fun act(body: JSONObject, ok: String? = null): Boolean {
        _ui.update { it.copy(busy = true) }
        val r = LiveApi.call(body)
        _ui.update { it.copy(busy = false) }
        return if (r is LiveResult.Ok) { ok?.let { notice(it) }; true } else { notice(LiveApi.messageFor(r)); false }
    }

    private fun roomBody(action: String): JSONObject? {
        val u = _ui.value
        val g = u.group ?: return null
        if (u.rid.isBlank()) return null
        return LiveApi.body(action, g, u.rid)
    }

    fun raiseHand(up: Boolean) {
        val b = roomBody("hand")?.put("up", up) ?: return
        _ui.update { it.copy(handUp = up) }
        scope.launch {
            if (!act(b, if (up) "Your hand is up. The host will see it." else null)) _ui.update { it.copy(handUp = !up) }
            else room?.let { r -> runCatching { r.localParticipant.publishData(LiveSignal.Hand(up).encode(), DataPublishReliability.RELIABLE, LiveSignal.TOPIC) } }
        }
    }

    /** "Not now" to a raised hand: the person's phone lowers its own hand and says so. */
    fun decline(uid: String) {
        val at = _ui.value.people.firstOrNull { it.uid == uid }?.handAt ?: return
        declinedAt[uid] = at
        handSignals.remove(uid)
        room?.let { r -> scope.launch { runCatching { r.localParticipant.publishData(LiveSignal.Decline.encode(), DataPublishReliability.RELIABLE, LiveSignal.TOPIC, listOf(Participant.Identity(uid))) } } }
        refresh()
    }

    fun invite(uid: String) { roomBody("invite")?.put("uid", uid)?.let { scope.launch { act(it) } } }
    fun moveToAudience(uid: String) { roomBody("demote")?.put("uid", uid)?.let { scope.launch { act(it) } } }
    fun leaveStage() = moveToAudience(_ui.value.me)
    fun setCohost(uid: String, on: Boolean) { roomBody("cohost")?.put("uid", uid)?.put("on", on)?.let { scope.launch { act(it) } } }
    fun muteOther(uid: String) {
        roomBody("mute")?.put("uid", uid)?.let { b ->
            scope.launch {
                val name = _ui.value.people.firstOrNull { it.uid == uid }?.name ?: "They"
                if (act(b, "$name is muted.")) { hostMuted.add(uid); refresh() }
            }
        }
    }
    fun remove(uid: String) { roomBody("remove")?.put("uid", uid)?.let { scope.launch { act(it, "Removed from the room.") } } }
    fun setLocked(on: Boolean) { roomBody("lock")?.put("on", on)?.let { scope.launch { act(it, if (on) "Room locked: nobody new can join." else "Room unlocked.") } } }
    fun setOpenMic(on: Boolean) { roomBody("openMic")?.put("on", on)?.let { scope.launch { act(it, if (on) "Everyone can speak now." else "Only the stage can speak now.") } } }

    fun endForAll() {
        val b = roomBody("end") ?: return
        scope.launch { if (act(b)) ended("You ended the room.", canRejoin = false) }
    }

    suspend fun report(uid: String, reason: String, note: String): Boolean {
        val b = roomBody("report")?.put("uid", uid)?.put("reason", reason)?.put("note", note.take(500)) ?: return false
        return act(b, "Thank you. Our team will look at this.")
    }

    fun react(emoji: String) {
        val r = room ?: return
        if (emoji !in LiveRules.REACTIONS || !reactionThrottle.allow()) return
        addReaction(_ui.value.me, emoji)
        scope.launch { runCatching { r.localParticipant.publishData(LiveSignal.Reaction(emoji).encode(), DataPublishReliability.RELIABLE, LiveSignal.TOPIC) } }
    }

    private fun addReaction(uid: String, emoji: String) {
        val now = System.currentTimeMillis()
        val id = reactionIds.incrementAndGet()
        _ui.update { u -> u.copy(reactions = (u.reactions.filter { now - it.at < 4_000 } + Reaction(id, uid, emoji, now)).takeLast(30)) }
        scope.launch { delay(4_200); _ui.update { u -> u.copy(reactions = u.reactions.filter { it.id != id }) } }
    }

    fun setShareSteps(on: Boolean) {
        LivePrefs.setShareSteps(app, on)
        _ui.update { it.copy(shareSteps = on) }
        if (on) sendSteps(null)
        refresh()
    }

    // ── Audio output ─────────────────────────────────────────────────────────

    private fun refreshOutputs() {
        val h = room?.audioSwitchHandler ?: return
        val sel = h.selectedAudioDevice
        val list = h.availableAudioDevices.map { d ->
            val kind = when (d) {
                is AudioDevice.BluetoothHeadset -> "bluetooth"
                is AudioDevice.WiredHeadset -> "wired"
                is AudioDevice.Earpiece -> "earpiece"
                is AudioDevice.Speakerphone -> "speaker"
                else -> "other"
            }
            AudioOutput(name = d.name, kind = kind, selected = sel?.name == d.name)
        }
        _ui.update { it.copy(audioOutputs = list) }
    }

    /** Talking on the loud speaker is what makes phones squeal, so speakers move to the earpiece (listeners keep the speaker). */
    private fun autoEarpiece() {
        val h = room?.audioSwitchHandler ?: return
        if (userPickedOutput || h.selectedAudioDevice !is AudioDevice.Speakerphone) return
        val ear = h.availableAudioDevices.firstOrNull { it is AudioDevice.Earpiece } ?: return
        h.selectDevice(ear)
        switchedToEarpiece = true
        notice("Sound moved to the earpiece while your mic is on, so phones don't squeal. Tap the speaker icon to change it.")
        scope.launch { delay(300); refreshOutputs() }
    }

    private fun restoreSpeaker() {
        val h = room?.audioSwitchHandler ?: return
        if (!switchedToEarpiece) return
        switchedToEarpiece = false
        h.availableAudioDevices.firstOrNull { it is AudioDevice.Speakerphone }?.let { h.selectDevice(it) }
        scope.launch { delay(300); refreshOutputs() }
    }

    fun selectOutput(name: String) {
        userPickedOutput = true; switchedToEarpiece = false
        val h = room?.audioSwitchHandler ?: return
        h.availableAudioDevices.firstOrNull { it.name == name }?.let { h.selectDevice(it) }
        scope.launch { delay(300); refreshOutputs() }
    }

    // ── Walk steps ───────────────────────────────────────────────────────────

    private fun startSteps() {
        stopSteps()
        myTally = StepTally()
        val sm = app.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val allowed = android.os.Build.VERSION.SDK_INT < 29 ||
            ContextCompat.checkSelfPermission(app, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        if (sm != null && sensor != null && allowed) {
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    if (event?.sensor?.type == Sensor.TYPE_STEP_COUNTER) myTally.onSensor(event.values[0].toLong())
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            stepListener = l
            sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL, 10_000_000)
        }
        stepsJob = scope.launch {
            while (isActive) {
                delay(LiveRules.STEPS_EVERY_MS)
                sendSteps(null)
                refresh()
            }
        }
    }

    private fun stopSteps() {
        stepsJob?.cancel(); stepsJob = null
        stepListener?.let { l -> (app.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.unregisterListener(l) }
        stepListener = null
    }

    /** Sends this phone's walk steps to everyone (or just to [to]), if the person shares them. */
    private fun sendSteps(to: List<Participant.Identity>?) {
        val r = room ?: return
        val u = _ui.value
        if (u.kind != LiveKind.WALK || !u.shareSteps || u.phase != Phase.LIVE) return
        val data = LiveSignal.Steps(myTally.total, walking = true).encode()
        scope.launch { runCatching { withTimeoutOrNull(5_000) { r.localParticipant.publishData(data, DataPublishReliability.RELIABLE, LiveSignal.TOPIC, to) } } }
    }
}

/** Small per-phone choices for live rooms. */
object LivePrefs {
    private const val FILE = "live_rooms"
    private fun p(ctx: Context) = ctx.sealedPrefs(FILE)
    fun shareSteps(ctx: Context) = p(ctx).getBoolean("share_steps", true)
    fun setShareSteps(ctx: Context, on: Boolean) = p(ctx).edit().putBoolean("share_steps", on).apply()
    /** Whether "live now" alerts for this group are on (they are unless the person turned them off). */
    fun alertsOn(ctx: Context, group: LiveGroupType, id: String) = !p(ctx).getBoolean("mute_${group.code}_$id", false)
    fun setAlerts(ctx: Context, group: LiveGroupType, id: String, on: Boolean) = p(ctx).edit().putBoolean("mute_${group.code}_$id", !on).apply()
}
