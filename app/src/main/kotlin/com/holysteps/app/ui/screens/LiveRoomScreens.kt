package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import com.holysteps.app.data.canUse
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.holysteps.app.data.AppState
import com.holysteps.app.data.PushRegistry
import com.holysteps.app.data.planRank
import com.holysteps.app.live.LiveGroup
import com.holysteps.app.live.LiveGroupType
import com.holysteps.app.live.LiveKind
import com.holysteps.app.live.LiveNotifier
import com.holysteps.app.live.LiveOrder
import com.holysteps.app.live.LivePerson
import com.holysteps.app.live.LivePrefs
import com.holysteps.app.live.LiveRole
import com.holysteps.app.live.LiveRoomInfo
import com.holysteps.app.live.LiveRoomManager
import com.holysteps.app.live.LiveRules
import com.holysteps.app.live.LiveStatus
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val LiveRed = Color(0xFFEF4444)
private val AvatarColors = listOf(
    Color(0xFF8B5CF6), Color(0xFF0EA5E9), Color(0xFF10B981), Color(0xFFF59E0B),
    Color(0xFFEC4899), Color(0xFF6366F1), Color(0xFF14B8A6), Color(0xFFF97316)
)

private fun avatarColor(uid: String) = AvatarColors[abs(uid.hashCode()) % AvatarColors.size]
private fun initials(name: String) = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }
private fun whenText(ms: Long): String = SimpleDateFormat("EEE, MMM d · h:mm a", Locale.US).format(Date(ms))

/** Follows a group's live and upcoming rooms (members only; see firestore.rules). */
@Composable
private fun rememberGroupRooms(group: LiveGroup): State<List<LiveRoomInfo>> {
    val rooms = remember(group.key) { mutableStateOf(emptyList<LiveRoomInfo>()) }
    val ctxRooms = LocalContext.current
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return rooms   // previews: no Firestore
    DisposableEffect(group.key) {
        // runCatching: a screenshot test (or Firebase failing to start) must never take the group screen down.
        // A sealed group's rooms are under sg/{gid}/liveRooms; rooms an old app started stay under the old group.
        val byPath = java.util.concurrent.ConcurrentHashMap<String, List<LiveRoomInfo>>()
        val regs = group.roomCollections.mapNotNull { path ->
            runCatching {
                FirebaseFirestore.getInstance().collection(path).whereIn("status", listOf("scheduled", "live"))
                    .addSnapshotListener { snap, err ->
                        if (err != null || snap == null) return@addSnapshotListener
                        byPath[path] = snap.documents.mapNotNull { d -> d.data?.let { m -> LiveRoomInfo.from(d.id, m)?.let { com.holysteps.app.live.LiveSealedTitle.apply(ctxRooms, group, it, m) } } }
                        rooms.value = LiveRules.forList(byPath.values.flatten().distinctBy { it.id })
                    }
            }.getOrNull()
        }
        onDispose { regs.forEach { it.remove() } }
    }
    return rooms
}

// ═════════════════════════════════════════════════════════════════════════════
// The card on a group's screen
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun LiveRoomsCard(group: LiveGroup, state: AppState, onOpenRoom: () -> Unit, onUpgrade: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val rooms by rememberGroupRooms(group)
    val live by LiveRoomManager.ui.collectAsState()
    val me = state.firebaseUid
    val faith = state.user.contentMode.isFaith
    if (!com.holysteps.app.data.WebStakes.adult(state.user.birthYear)) {
        Column(
            modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(16.dp)).padding(14.dp)
        ) {
            Text("🎙️  Live rooms", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Live voice rooms are for adults 18 and older. Add your birth year in Profile to join or host; the rest of this group still works.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp
            )
        }
        return
    }
    var showStart by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val preview = androidx.compose.ui.platform.LocalInspectionMode.current
    var alerts by remember(group.key) { mutableStateOf(preview || LivePrefs.alertsOn(ctx, group.type, group.id)) }
    LaunchedEffect(Unit) { if (!preview) PushRegistry.want(ctx, PushRegistry.LIVE, true) }

    val liveRoom = rooms.firstOrNull { it.status == LiveStatus.LIVE }
    val upcoming = rooms.filter { it.status == LiveStatus.SCHEDULED }

    fun join(rid: String) {
        if (live.inRoom && live.rid == rid) { onOpenRoom(); return }
        busy = rid
        scope.launch {
            val err = LiveRoomManager.join(ctx, group, rid)
            busy = null
            if (err == null) onOpenRoom() else message = err
        }
    }

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, if (liveRoom != null) LiveRed.copy(alpha = 0.45f) else NeutralOverlay(0.08f), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎙️", fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
            Text("Live rooms", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                alerts = !alerts
                LivePrefs.setAlerts(ctx, group.type, group.id, alerts)
                message = if (alerts) "You'll be told when a room goes live here." else "No alerts from this group's rooms."
            }, modifier = Modifier.size(32.dp)) {
                Icon(if (alerts) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                    contentDescription = if (alerts) "Turn off live room alerts for this group" else "Turn on live room alerts for this group",
                    tint = if (alerts) PurpleLight else TextSubtle, modifier = Modifier.size(18.dp))
            }
        }

        if (liveRoom != null) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LiveRed.copy(alpha = 0.10f))
                    .clickable(enabled = busy == null) { join(liveRoom.id) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiveDot()
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(liveRoom.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val count = liveRoom.participantCount
                    Text(
                        "${liveRoom.kind.emoji()} ${liveRoom.kind.label(faith)} · hosted by ${if (liveRoom.hostUid == me) "you" else liveRoom.hostName}" +
                            if (count > 0) " · $count here" else "",
                        color = TextMuted, fontSize = 12.sp
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { join(liveRoom.id) }, enabled = busy == null,
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRed), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    if (busy == liveRoom.id) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(if (live.inRoom && live.rid == liveRoom.id) "Open" else "Join", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        } else if (upcoming.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                if (faith) "Pray, study or walk together, live. Start a voice room and everyone here can listen in."
                else "Talk or walk together, live. Start a voice room and everyone here can listen in.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
            )
        }

        upcoming.take(5).forEach { r ->
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.05f)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Event, null, tint = PurpleLight, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${whenText(r.scheduledAt)} · ${if (r.hostUid == me) "you're hosting" else "with ${r.hostName}"}", color = TextMuted, fontSize = 11.sp)
                }
                if (r.hostUid == me) {
                    TextButton(onClick = {
                        busy = r.id
                        scope.launch {
                            val err = LiveRoomManager.startScheduled(ctx, group, r.id)
                            busy = null
                            if (err == null) onOpenRoom() else message = err
                        }
                    }, enabled = busy == null) { Text("Start", color = PurpleLight, fontWeight = FontWeight.Bold) }
                }
                if (r.hostUid == me || group.ownerUid == me) {
                    IconButton(onClick = {
                        busy = r.id
                        scope.launch { message = LiveRoomManager.cancelScheduled(group, r.id) ?: "Cancelled."; busy = null }
                    }, enabled = busy == null, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = com.holysteps.app.i18n.tr("Cancel this room"), tint = TextSubtle, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = PurpleText, fontSize = 12.sp, lineHeight = 16.sp)
            LaunchedEffect(it) { kotlinx.coroutines.delay(6_000); if (message == it) message = null }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { if (state.user.canUse(com.holysteps.app.data.Feature.LIVE_ROOMS)) showStart = true else onUpgrade() },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, PurplePrimary.copy(alpha = 0.6f))
        ) {
            Icon(Icons.Default.Mic, null, tint = PurpleLight, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (liveRoom != null) "Schedule a room" else "Start or schedule a room", color = PurpleLight, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showStart) {
        StartRoomSheet(
            group = group, faith = faith, liveNow = liveRoom != null,
            onDismiss = { showStart = false },
            onLive = { showStart = false; onOpenRoom() },
            onScheduled = { showStart = false; message = "Scheduled. Everyone here can see it." },
            onNeedsPlan = { showStart = false; onUpgrade() }
        )
    }
}

@Composable
private fun LiveDot(size: Int = 10) {
    // A steady red dot (no blinking: owner rule and WCAG 2.2.2); the LIVE label sits beside it.
    Box(Modifier.size(size.dp).clip(CircleShape).background(LiveRed).semantics { contentDescription = com.holysteps.app.i18n.tr("Live") })
}

// ═════════════════════════════════════════════════════════════════════════════
// Starting or scheduling a room
// ═════════════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartRoomSheet(
    group: LiveGroup, faith: Boolean, liveNow: Boolean,
    onDismiss: () -> Unit, onLive: () -> Unit, onScheduled: () -> Unit, onNeedsPlan: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(LiveKind.TALK) }
    var openMic by remember { mutableStateOf(false) }
    var schedule by remember { mutableStateOf(liveNow) }
    val start = remember { Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) } }
    var startAt by remember { mutableLongStateOf(start.timeInMillis) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = SolidSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(if (schedule) "Schedule a live room" else "Start a live room", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("In ${group.name}. Only people in this group can listen.", color = TextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = title, onValueChange = { if (it.length <= LiveRules.TITLE_MAX) title = it },
                label = { Text("Name") },
                placeholder = { Text(if (faith) "Evening prayer walk" else "Evening walk and talk") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done)
            )
            Spacer(Modifier.height(14.dp))
            Text("Kind of room", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiveKind.entries.forEach { k ->
                    val sel = kind == k
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (sel) PurplePrimary.copy(alpha = 0.18f) else NeutralOverlay(0.05f))
                            .border(1.dp, if (sel) PurplePrimary else Color.Transparent, RoundedCornerShape(12.dp))
                            .selectable(selected = sel, onClick = { kind = k }).padding(12.dp)
                    ) {
                        Text("${k.emoji()} ${k.label(faith)}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(
                            if (k == LiveKind.WALK) "Everyone walks where they are; you see each other's steps."
                            else "Talk, pray or study together.",
                            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Everyone can speak", color = TextPrimary, fontSize = 14.sp)
                    Text("Off: you choose who speaks, and others raise a hand.", color = TextMuted, fontSize = 11.sp)
                }
                Switch(checked = openMic, onCheckedChange = { openMic = it })
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Schedule for later", color = TextPrimary, fontSize = 14.sp)
                    Text(if (liveNow) "A room is live here now, so new ones are scheduled." else "Everyone here sees it in advance.", color = TextMuted, fontSize = 11.sp)
                }
                Switch(checked = schedule, onCheckedChange = { if (!liveNow) schedule = it })
            }
            if (schedule) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                        Text(SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(startAt)))
                    }
                    OutlinedButton(onClick = { pickTime = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Schedule, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                        Text(SimpleDateFormat("h:mm a", Locale.US).format(Date(startAt)))
                    }
                }
            }
            error?.let { Spacer(Modifier.height(10.dp)); Text(it, color = LiveRed.readable(), fontSize = 12.sp) }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val at = if (schedule) startAt else 0L
                    LiveRules.problem(title, at, System.currentTimeMillis())?.let { error = it; return@Button }
                    busy = true; error = null
                    scope.launch {
                        when (val r = LiveRoomManager.create(ctx, group, title, kind, at, openMic)) {
                            LiveRoomManager.CreateOutcome.Live -> onLive()
                            LiveRoomManager.CreateOutcome.Scheduled -> onScheduled()
                            LiveRoomManager.CreateOutcome.NeedsPlan -> onNeedsPlan()
                            is LiveRoomManager.CreateOutcome.AlreadyLive -> { error = "A room is already live here. Join it from the card, or schedule this one."; schedule = true }
                            is LiveRoomManager.CreateOutcome.Failed -> error = r.message
                        }
                        busy = false
                    }
                },
                enabled = !busy, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (schedule) PurplePrimary else LiveRed)
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                else Text(if (schedule) "Schedule" else "Go live", fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(Modifier.height(8.dp))
            Text("Rooms aren't recorded. Be kind: anyone can report a room, and hosts can remove people.", color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }

    if (pickDate) {
        // The date picker works in UTC days: show the local day of [startAt], and allow today through 30 days ahead.
        val today = utcMidnightOfLocalDay(System.currentTimeMillis())
        val last = utcMidnightOfLocalDay(System.currentTimeMillis() + LiveRules.MAX_SCHEDULE_AHEAD_MS)
        val dp = rememberDatePickerState(
            initialSelectedDateMillis = utcMidnightOfLocalDay(startAt),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in today..last
            }
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    dp.selectedDateMillis?.let { utc ->
                        // The picker gives midnight UTC of the chosen day; keep the chosen time of day in local time.
                        val day = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
                        val c = Calendar.getInstance().apply { timeInMillis = startAt; set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH)) }
                        startAt = c.timeInMillis
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = dp) }
    }
    if (pickTime) {
        val c = Calendar.getInstance().apply { timeInMillis = startAt }
        val tp = rememberTimePickerState(initialHour = c.get(Calendar.HOUR_OF_DAY), initialMinute = c.get(Calendar.MINUTE), is24Hour = false)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    startAt = Calendar.getInstance().apply { timeInMillis = startAt; set(Calendar.HOUR_OF_DAY, tp.hour); set(Calendar.MINUTE, tp.minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                    pickTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
            text = { TimePicker(state = tp) }
        )
    }
}

/** Midnight UTC of the calendar day [ms] falls on here, which is how the date picker names days. */
private fun utcMidnightOfLocalDay(ms: Long): Long {
    val local = Calendar.getInstance().apply { timeInMillis = ms }
    return Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
        clear(); set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

// ═════════════════════════════════════════════════════════════════════════════
// The room
// ═════════════════════════════════════════════════════════════════════════════

/**
 * The live room screen. With [ct]/[cid]/[rid] (from a notification) and not in that room yet, it first shows the
 * room and a Join button; otherwise it shows the room this phone is in.
 */
@Composable
fun LiveRoomScreen(state: AppState, ct: String, cid: String, rid: String, onBack: () -> Unit, onUpgrade: () -> Unit) {
    if (!com.holysteps.app.data.WebStakes.adult(state.user.birthYear)) {
        Column(Modifier.fillMaxSize().background(BgDark).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("🛡️", fontSize = 44.sp)
            Spacer(Modifier.height(10.dp))
            Text("Live voice is for adults", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Text("Add your birth year in Profile. Everything else in HolySteps, and crisis help, stays available.", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onBack) { Text("Back") }
        }
        return
    }
    val ui by LiveRoomManager.ui.collectAsState()
    val ctx = LocalContext.current
    LaunchedEffect(rid) { if (rid.isNotBlank()) LiveNotifier.clear(ctx, rid) }
    val parsed = LiveGroupType.parseCt(ct)
    val lobby = parsed != null && cid.isNotBlank() && rid.isNotBlank() && !(ui.inRoom && ui.rid == rid) && !(ui.phase == LiveRoomManager.Phase.ENDED && ui.rid == rid)
    when {
        lobby -> LiveLobby(state, parsed!!.first, cid, rid, parsed.second, onBack)
        ui.phase == LiveRoomManager.Phase.IDLE -> LiveNothing(onBack)
        else -> LiveRoomBody(state, ui, onBack, onUpgrade)
    }
}

@Composable
private fun LiveNothing(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(BgDark).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("🎙️", fontSize = 44.sp)
        Spacer(Modifier.height(10.dp))
        Text("You're not in a live room", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text("Rooms are in your groups: habit circles, cycle circles, family relays and faith leagues.", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onBack) { Text("Back") }
    }
}

@Composable
private fun LiveLobby(state: AppState, type: LiveGroupType, gid: String, rid: String, sealed: Boolean, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<LiveRoomInfo?>(null) }
    var groupName by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val ctx0 = LocalContext.current
    val movedFrom = remember(gid) { if (sealed) com.holysteps.app.data.SealedKeys.str(ctx0, "movedFrom:$gid") else null }
    DisposableEffect(rid) {
        val db = FirebaseFirestore.getInstance()
        if (sealed) {
            // The name is sealed: read it on the phone.
            db.collection("sg").document(gid).get().addOnSuccessListener { g ->
                owner = g.getString("ownerUid").orEmpty()
                groupName = runCatching { com.holysteps.app.firebase.SealedGroups(db, ctx0).parse(g)?.name }.getOrNull().orEmpty().take(60)
            }
        } else db.collection(type.collection).document(gid).get().addOnSuccessListener { g ->
            groupName = (g.getString("name") ?: "").take(60)
            owner = g.getString(when (type) { LiveGroupType.HABIT -> "ownerUid"; LiveGroupType.CYCLE -> "moderatorUid"; else -> "createdBy" }).orEmpty()
        }
        val paths = (if (sealed) LiveGroup.sealed(type, gid, "", "", movedFrom) else LiveGroup(type, gid, "")).roomCollections
        val seen = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
        val regs = paths.map { path ->
            db.collection(path).document(rid).addSnapshotListener { s, e ->
                seen[path] = true
                if (e == null && s != null && s.exists()) {
                    info = s.data?.let { m -> LiveRoomInfo.from(s.id, m)?.let { if (sealed) com.holysteps.app.live.LiveSealedTitle.apply(ctx0, LiveGroup.sealed(type, gid, ""), it, m) else it } }
                    loaded = true; error = null; return@addSnapshotListener
                }
                if (seen.size == paths.size && info == null) {
                    loaded = true
                    if (e != null) error = "You can only open rooms in groups you're in."
                }
            }
        }
        onDispose { regs.forEach { it.remove() } }
    }
    val group = if (sealed) LiveGroup.sealed(type, gid, groupName.ifBlank { "your group" }, owner, movedFrom)
        else LiveGroup(type, gid, groupName.ifBlank { "your group" }, owner)
    val faith = state.user.contentMode.isFaith
    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = com.holysteps.app.i18n.tr("Back"), tint = TextMuted) }
            Text("Live room", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            val i = info
            when {
                !loaded -> CircularProgressIndicator(color = PurpleLight)
                error != null -> Text(error!!, color = TextMuted, textAlign = TextAlign.Center)
                i == null -> Text("This room isn't here anymore.", color = TextMuted)
                i.status == LiveStatus.ENDED || i.status == LiveStatus.CANCELED -> {
                    Text("👋", fontSize = 40.sp); Spacer(Modifier.height(8.dp))   // neutral: rooms include walk rooms and Wellness mode
                    Text(if (i.status == LiveStatus.ENDED) "This room has ended." else "This room was cancelled.", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(16.dp)); Button(onClick = onBack) { Text("Back") }
                }
                else -> {
                    if (i.status == LiveStatus.LIVE) { Row(verticalAlignment = Alignment.CenterVertically) { LiveDot(); Spacer(Modifier.width(8.dp)); Text("LIVE", color = LiveRed.readable(), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) } }
                    Spacer(Modifier.height(10.dp))
                    Text(i.title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text("${i.kind.emoji()} ${i.kind.label(faith)} in ${group.name} · hosted by ${i.hostName}", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    if (i.status == LiveStatus.LIVE && i.participantCount > 0) Text("${i.participantCount} here now", color = TextSubtle, fontSize = 12.sp)
                    if (i.status == LiveStatus.SCHEDULED) Text("Starts ${whenText(i.scheduledAt)}", color = TextSubtle, fontSize = 12.sp)
                    error?.let { Spacer(Modifier.height(10.dp)); Text(it, color = LiveRed.readable(), fontSize = 12.sp, textAlign = TextAlign.Center) }
                    Spacer(Modifier.height(22.dp))
                    val canStart = i.status == LiveStatus.SCHEDULED && i.hostUid == state.firebaseUid
                    if (i.status == LiveStatus.LIVE || canStart) {
                        Button(
                            onClick = {
                                busy = true; error = null
                                scope.launch {
                                    error = if (canStart) LiveRoomManager.startScheduled(ctx, group, rid) else LiveRoomManager.join(ctx, group, rid)
                                    busy = false
                                }
                            },
                            enabled = !busy, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LiveRed)
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            else Text(if (canStart) "Go live now" else "Join and listen", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("You'll join as a listener. Raise your hand to speak.", color = TextSubtle, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveRoomBody(state: AppState, ui: LiveRoomManager.Ui, onBack: () -> Unit, onUpgrade: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val faith = state.user.contentMode.isFaith
    val me = ui.me
    val info = ui.info
    val openMic = info?.openMic ?: false
    val runs = ui.myRole.runsRoom
    val leader = ui.group?.ownerUid == me && me.isNotBlank()
    val snack = remember { SnackbarHostState() }
    var personSheet by remember { mutableStateOf<LivePerson?>(null) }
    var hostSheet by remember { mutableStateOf(false) }
    var outputSheet by remember { mutableStateOf(false) }
    var studySheet by remember { mutableStateOf(false) }
    val studyState by com.holysteps.app.live.LiveStudy.state.collectAsState()
    var reportFor by remember { mutableStateOf<String?>(null) }
    var confirmEnd by remember { mutableStateOf(false) }
    var leaveChoice by remember { mutableStateOf(false) }
    if (leaveChoice) {
        AlertDialog(
            onDismissRequest = { leaveChoice = false },
            title = { Text("Close this room?") },
            text = {
                Column {
                    Text("End the room to close it for everyone. Or just leave, and it stays open for the others.", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { leaveChoice = false; LiveRoomManager.endForAll() }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LiveRed, contentColor = Color.White)
                    ) { Text("End room for everyone", fontWeight = FontWeight.Bold, color = Color.White) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { leaveChoice = false; LiveRoomManager.leave(); onBack() }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)
                    ) { Text("Just leave", color = TextPrimary, fontWeight = FontWeight.SemiBold) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { leaveChoice = false }) { Text("Stay", color = TextPrimary) } }
        )
    }

    LaunchedEffect(ui.noticeId) { ui.notice?.let { snack.showSnackbar(com.holysteps.app.i18n.tr(it)); LiveRoomManager.clearNotice() } }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) LiveRoomManager.setMic(true)
        else scope.launch { snack.showSnackbar(com.holysteps.app.i18n.tr("HolySteps needs the microphone for you to speak. You can allow it in Settings.")) }
    }
    val btPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    // Bluetooth earbuds: Android 12+ only lets the room use them after this permission. Ask only if some are connected.
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 31 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED && bluetoothAudioConnected(ctx)) {
            btPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }
    fun micTap() {
        if (ui.micOn) { LiveRoomManager.setMic(false); return }
        if (LiveRoomManager.hasMicPermission(ctx)) LiveRoomManager.setMic(true) else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    Scaffold(containerColor = SolidSurface, snackbarHost = { SnackbarHost(snack) }) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            Column(Modifier.fillMaxSize()) {
                // ── Top bar ──
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = com.holysteps.app.i18n.tr("Minimize; the room keeps playing"), tint = TextMuted) }
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            when (ui.phase) {
                                LiveRoomManager.Phase.LIVE -> { LiveDot(8); Spacer(Modifier.width(6.dp)); Text("LIVE", color = LiveRed.readable(), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp) }
                                LiveRoomManager.Phase.CONNECTING -> Text("Connecting…", color = TextMuted, fontSize = 11.sp)
                                LiveRoomManager.Phase.RECONNECTING -> Text("Reconnecting…", color = GoldText, fontSize = 11.sp)
                                else -> Text("Ended", color = TextMuted, fontSize = 11.sp)
                            }
                            if (info?.locked == true) { Spacer(Modifier.width(8.dp)); Icon(Icons.Default.Lock, contentDescription = com.holysteps.app.i18n.tr("Locked"), tint = TextSubtle, modifier = Modifier.size(12.dp)) }
                            Spacer(Modifier.width(8.dp))
                            Text("${ui.people.size} here", color = TextSubtle, fontSize = 11.sp)
                        }
                        Text(ui.title.ifBlank { "Live room" }, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        ui.group?.let { Text("${ui.kind.emoji()} ${ui.kind.label(faith)} · ${it.name}", color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    if (ui.phase == LiveRoomManager.Phase.LIVE) IconButton(onClick = { studySheet = true }) {
                        BadgedBox(badge = {
                            val n = studyState.unreadChat + studyState.newQuestions + studyState.newPrayers
                            if (n > 0) Badge { Text(if (n > 9) "9+" else "$n") }
                        }) { Icon(Icons.Default.MenuBook, contentDescription = com.holysteps.app.i18n.tr("Study and chat"), tint = PurpleLight) }
                    }
                    if (ui.audioOutputs.size > 1) IconButton(onClick = { outputSheet = true }) { Icon(outputIcon(ui.audioOutputs.firstOrNull { it.selected }?.kind), contentDescription = com.holysteps.app.i18n.tr("Where the sound plays"), tint = TextMuted) }
                    if (runs || leader) IconButton(onClick = { hostSheet = true }) { Icon(Icons.Default.Tune, contentDescription = com.holysteps.app.i18n.tr("Room settings"), tint = PurpleLight) }
                }

                if (ui.phase == LiveRoomManager.Phase.ENDED) {
                    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("👋", fontSize = 44.sp); Spacer(Modifier.height(10.dp))
                        Text(ui.endMessage ?: "This room has ended.", color = TextPrimary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        ui.endSummary?.let { Spacer(Modifier.height(6.dp)); Text(it, color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center) }
                        Spacer(Modifier.height(18.dp))
                        if (ui.canRejoin) {
                            Button(onClick = { scope.launch { LiveRoomManager.rejoin(ctx)?.let { snack.showSnackbar(com.holysteps.app.i18n.tr(it)) } } }, colors = ButtonDefaults.buttonColors(containerColor = LiveRed)) { Text("Rejoin", color = Color.White) }
                            Spacer(Modifier.height(8.dp))
                        }
                        OutlinedButton(onClick = { LiveRoomManager.dismissEnded(); onBack() }) { Text("Close") }
                    }
                    return@Column
                }

                if (ui.kind == LiveKind.WALK) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(Brush.horizontalGradient(listOf(GreenPrimary.copy(alpha = 0.25f), PurplePrimary.copy(alpha = 0.18f)))).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("👣", fontSize = 20.sp); Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("%,d steps together".format(Locale.US, ui.stepsTogether), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(if (ui.shareSteps) "Counted from when each person joined." else "You're not sharing your steps.", color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }

                val stage = LiveOrder.stage(ui.people, openMic)
                val audience = LiveOrder.audience(ui.people, openMic)
                val hands = LiveOrder.hands(ui.people)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 88.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (runs && hands.isNotEmpty() && !openMic) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(GoldPrimary.copy(alpha = 0.12f)).padding(10.dp)) {
                                Text("✋ Raised hands", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                hands.take(5).forEach { h ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                        Text(h.name, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        TextButton(onClick = { LiveRoomManager.decline(h.uid) }) { Text("Not now", color = TextMuted, fontSize = 12.sp) }
                                        TextButton(onClick = { LiveRoomManager.invite(h.uid) }, enabled = !ui.busy) { Text("Invite to speak", color = PurpleLight, fontSize = 12.sp) }
                                    }
                                }
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) { GroupLabel(if (openMic) "Everyone can speak" else "On stage") }
                    items(stage, key = { "s_" + it.uid }) { p -> PersonTile(p, big = true, reactions = ui.reactions, onClick = { personSheet = p }) }
                    if (audience.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { GroupLabel("Listening · ${audience.size}") }
                        items(audience, key = { "a_" + it.uid }) { p -> PersonTile(p, big = false, reactions = ui.reactions, onClick = { personSheet = p }) }
                    }
                    if (ui.people.isEmpty() && ui.phase == LiveRoomManager.Phase.CONNECTING) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = PurpleLight) }
                        }
                    }
                }

                // ── Reactions: all six, as real emojis, in their own row so they are easy to see and tap ──
                Row(
                    Modifier.fillMaxWidth().background(BgSurface).padding(horizontal = 10.dp).padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
                ) {
                    LiveRules.REACTIONS.forEach { e ->
                        Box(
                            Modifier.size(46.dp).clip(CircleShape).background(NeutralOverlay(0.10f)).border(1.dp, NeutralOverlay(0.18f), CircleShape)
                                .clickable(enabled = ui.phase == LiveRoomManager.Phase.LIVE) { LiveRoomManager.react(e) }
                                .semantics { contentDescription = com.holysteps.app.i18n.tr("Send $e") },
                            contentAlignment = Alignment.Center
                        ) { androidx.compose.material3.Text(e, fontSize = 24.sp) }
                    }
                }

                // ── Bottom controls ──
                if (ui.mutedByHost) {
                    Text(
                        "The host muted your mic. Tap the mic to speak again.", color = LiveRed.readable(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().background(BgSurface).padding(top = 8.dp, start = 14.dp, end = 14.dp)
                    )
                }
                Row(
                    Modifier.fillMaxWidth().background(BgSurface).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // The person running the room chooses: close it for everyone, or step out and leave it open.
                    if (runs || leader) {
                        Button(
                            onClick = { leaveChoice = true }, shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LiveRed, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) { Text("End or leave", fontWeight = FontWeight.Bold, color = Color.White) }
                    } else {
                        OutlinedButton(
                            onClick = { LiveRoomManager.leave(); onBack() }, shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, LiveRed.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) { Text("Leave", color = LiveRed.readable(), fontWeight = FontWeight.Bold) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (ui.canSpeak) {
                        val micScale by animateFloatAsState(if (ui.micOn) 1.05f else 1f, label = "mic")
                        FilledIconButton(
                            onClick = { micTap() }, enabled = ui.phase == LiveRoomManager.Phase.LIVE,
                            modifier = Modifier.size(54.dp).scale(micScale),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (ui.micOn) PurplePrimary else NeutralOverlay(0.12f))
                        ) { Icon(if (ui.micOn) Icons.Default.Mic else Icons.Default.MicOff, contentDescription = if (ui.micOn) "Mute your mic" else "Unmute your mic", tint = if (ui.micOn) Color.White else TextPrimary) }
                    } else {
                        Button(
                            onClick = { LiveRoomManager.raiseHand(!ui.handUp) }, enabled = ui.phase == LiveRoomManager.Phase.LIVE && !ui.busy,
                            shape = RoundedCornerShape(27.dp), modifier = Modifier.height(54.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (ui.handUp) GoldPrimary else PurplePrimary, contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.PanTool, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text(if (ui.handUp) "Lower hand" else "Raise hand to speak", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Reactions as they arrive: a big emoji with the sender's name, rising above the reaction row.
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ui.reactions.takeLast(5).forEach { r ->
                    key(r.id) {
                        val p = ui.people.firstOrNull { it.uid == r.uid }
                        FloatingReaction(r.emoji, if (r.uid == ui.me || p?.isMe == true) "You" else p?.name?.substringBefore(' ').orEmpty())
                    }
                }
            }
        }
    }

    personSheet?.let { p ->
        val live = ui.people.firstOrNull { it.uid == p.uid } ?: p
        PersonSheet(live, ui, runs = runs, leader = leader, onDismiss = { personSheet = null }, onReport = { reportFor = live.uid; personSheet = null })
    }
    if (studySheet) LiveStudySheet(ui, onDismiss = { studySheet = false })
    if (hostSheet) {
        HostSheet(ui, runs = runs, onDismiss = { hostSheet = false }, onEnd = { hostSheet = false; confirmEnd = true }, onReportRoom = { hostSheet = false; reportFor = "" })
    }
    if (outputSheet) {
        ModalBottomSheet(onDismissRequest = { outputSheet = false }, containerColor = SolidSurface) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text("Play the room on", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                ui.audioOutputs.forEach { o ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { LiveRoomManager.selectOutput(o.name); outputSheet = false }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(outputIcon(o.kind), null, tint = if (o.selected) PurpleLight else TextMuted)
                        Spacer(Modifier.width(12.dp))
                        Text(o.name, color = TextPrimary, modifier = Modifier.weight(1f))
                        if (o.selected) Icon(Icons.Default.Check, contentDescription = com.holysteps.app.i18n.tr("Selected"), tint = PurpleLight)
                    }
                }
            }
        }
    }
    reportFor?.let { target ->
        ReportDialog(isRoom = target.isBlank(), onDismiss = { reportFor = null }, onSend = { reason, note ->
            scope.launch { if (LiveRoomManager.report(target, reason, note)) reportFor = null }
        })
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End the room for everyone?") },
            text = { Text("Everyone will be disconnected. You can start a new room any time.") },
            confirmButton = { TextButton(onClick = { confirmEnd = false; LiveRoomManager.endForAll() }) { Text("End room", color = LiveRed.readable()) } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep going") } }
        )
    }
}

private fun bluetoothAudioConnected(ctx: Context): Boolean = try {
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) }
} catch (_: Exception) { false }

private fun outputIcon(kind: String?) = when (kind) {
    "bluetooth" -> Icons.Default.Bluetooth
    "wired" -> Icons.Default.Headset
    "earpiece" -> Icons.Default.PhoneInTalk
    else -> Icons.Default.VolumeUp
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 4.dp))
}

@Composable
private fun PersonTile(p: LivePerson, big: Boolean, reactions: List<LiveRoomManager.Reaction>, onClick: () -> Unit) {
    val size = if (big) 64.dp else 52.dp
    val ring by animateFloatAsState(if (p.speaking && p.micOn) 1f else 0f, tween(180), label = "speaking")
    val recent = reactions.lastOrNull { it.uid == p.uid }
    Column(Modifier.padding(6.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(size + 8.dp).clip(CircleShape)
                    .border(3.dp, PurpleLight.copy(alpha = ring), CircleShape)
            )
            Box(Modifier.size(size).clip(CircleShape).background(avatarColor(p.uid)), contentAlignment = Alignment.Center) {
                Text(initials(p.name), color = Color.White, fontWeight = FontWeight.Bold, fontSize = if (big) 20.sp else 16.sp)
            }
            if (p.handAt > 0 && !p.role.onStage) Text("✋", fontSize = 16.sp, modifier = Modifier.align(Alignment.TopEnd))
            if ((p.role.onStage && !p.micOn) || p.mutedByHost) {
                Box(Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(BgSurface), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MicOff, contentDescription = com.holysteps.app.i18n.tr(if (p.mutedByHost) "Muted by the host" else "Muted"), tint = if (p.mutedByHost) LiveRed.readable() else TextMuted, modifier = Modifier.size(13.dp))
                }
            }
            if (recent != null) {
                Box(Modifier.align(Alignment.TopStart).size(30.dp).clip(CircleShape).background(BgSurface), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Text(recent.emoji, fontSize = 18.sp)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(if (p.isMe) "${p.name} (you)" else p.name, color = TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (p.role == LiveRole.HOST || p.role == LiveRole.COHOST) Text(p.role.label, color = PurpleLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        p.steps?.let { Text("%,d steps".format(Locale.US, it), color = GreenText, fontSize = 11.sp) }
    }
}

@Composable
private fun FloatingReaction(emoji: String, from: String) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true; kotlinx.coroutines.delay(2_600); shown = false }
    AnimatedVisibility(visible = shown, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
        Row(
            Modifier.padding(3.dp).clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.55f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.Text(emoji, fontSize = 34.sp)
            if (from.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(from, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonSheet(p: LivePerson, ui: LiveRoomManager.Ui, runs: Boolean, leader: Boolean, onDismiss: () -> Unit, onReport: () -> Unit) {
    val isHost = ui.myRole == LiveRole.HOST
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SolidSurface) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(avatarColor(p.uid)), contentAlignment = Alignment.Center) {
                    Text(initials(p.name), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(if (p.isMe) "${p.name} (you)" else p.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(p.role.label + (p.steps?.let { " · %,d steps".format(Locale.US, it) } ?: ""), color = TextMuted, fontSize = 12.sp)
                    if (p.mutedByHost) Text("Muted by the host", color = LiveRed.readable(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(10.dp))
            @Composable fun action(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, danger: Boolean = false, onClick: () -> Unit) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onClick(); onDismiss() }.padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = if (danger) LiveRed.readable() else TextMuted)
                    Spacer(Modifier.width(14.dp))
                    Text(text, color = if (danger) LiveRed.readable() else TextPrimary, fontSize = 15.sp)
                }
            }
            if (p.isMe) {
                if (p.role == LiveRole.SPEAKER) action(Icons.Default.Hearing, "Move back to listening") { LiveRoomManager.leaveStage() }
                if (ui.kind == LiveKind.WALK) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DirectionsWalk, null, tint = TextMuted); Spacer(Modifier.width(14.dp))
                        Text("Share my steps in this room", color = TextPrimary, modifier = Modifier.weight(1f))
                        Switch(checked = ui.shareSteps, onCheckedChange = { LiveRoomManager.setShareSteps(it) })
                    }
                }
            } else {
                if (runs && !ui.info.isOpen() && p.role == LiveRole.LISTENER) action(Icons.Default.RecordVoiceOver, "Invite to speak") { LiveRoomManager.invite(p.uid) }
                if (runs && p.role == LiveRole.SPEAKER) action(Icons.Default.Hearing, "Move to listeners") { LiveRoomManager.moveToAudience(p.uid) }
                if (isHost && p.role != LiveRole.COHOST && p.role != LiveRole.HOST) action(Icons.Default.Star, "Make co-host") { LiveRoomManager.setCohost(p.uid, true) }
                if (isHost && p.role == LiveRole.COHOST) action(Icons.Default.StarBorder, "Remove as co-host") { LiveRoomManager.setCohost(p.uid, false) }
                if ((runs || leader) && p.micOn && p.role != LiveRole.HOST) action(Icons.Default.MicOff, "Mute") { LiveRoomManager.muteOther(p.uid) }
                val canRemove = p.role != LiveRole.HOST && (isHost || leader || (runs && p.role != LiveRole.COHOST))
                if (canRemove) action(Icons.Default.PersonRemove, "Remove from room", danger = true) { LiveRoomManager.remove(p.uid) }
                action(Icons.Default.Flag, "Report", danger = true) { onReport() }
            }
        }
    }
}

private fun LiveRoomInfo?.isOpen() = this?.openMic == true

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HostSheet(ui: LiveRoomManager.Ui, runs: Boolean, onDismiss: () -> Unit, onEnd: () -> Unit, onReportRoom: () -> Unit) {
    val info = ui.info
    val canEnd = ui.myRole == LiveRole.HOST || ui.group?.ownerUid == ui.me || (ui.myRole == LiveRole.COHOST && (info?.hostAwaySince ?: 0L) > 0)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SolidSurface) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("Room settings", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            if (runs) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Everyone can speak", color = TextPrimary)
                        Text("Off: only the people you bring on stage can talk.", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(checked = info?.openMic == true, onCheckedChange = { LiveRoomManager.setOpenMic(it) }, enabled = !ui.busy)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Lock the room", color = TextPrimary)
                        Text("Nobody new can join. Everyone here stays.", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(checked = info?.locked == true, onCheckedChange = { LiveRoomManager.setLocked(it) }, enabled = !ui.busy)
                }
            }
            if (canEnd) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = onEnd, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = LiveRed)) {
                    Text("End the room for everyone", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            TextButton(onClick = onReportRoom, modifier = Modifier.fillMaxWidth()) { Text("Report this room", color = TextMuted) }
        }
    }
}

@Composable
private fun ReportDialog(isRoom: Boolean, onDismiss: () -> Unit, onSend: (String, String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isRoom) "Report this room" else "Report this person") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LiveRules.REPORT_REASONS.forEach { (code, label) ->
                    Row(Modifier.fillMaxWidth().selectable(selected = reason == code, onClick = { reason = code }).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == code, onClick = { reason = code })
                        Text(label, fontSize = 14.sp)
                    }
                }
                if (reason == "self_harm") {
                    Text(
                        "If someone is in danger right now, call your local emergency number. You can also reach out to a crisis line where you live, any time, for yourself or someone else.",
                        fontSize = 12.sp, color = GoldText, modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                OutlinedTextField(value = note, onValueChange = { if (it.length <= 500) note = it }, label = { Text("What happened (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Text("Reports go to the HolySteps team, not to the person.", fontSize = 11.sp, color = TextSubtle, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSend(reason, note) }, enabled = reason.isNotBlank()) { Text("Send report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ═════════════════════════════════════════════════════════════════════════════
// The docked bar while you're in a room and looking at something else
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun LiveMiniBar(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val ui by LiveRoomManager.ui.collectAsState()
    val ctx = LocalContext.current
    if (!ui.inRoom) return
    val speakers = ui.people.filter { it.speaking && it.micOn }.map { it.name }.take(2)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(cardBrush(Brush.horizontalGradient(listOf(Color(0xFF3B1D6E), Color(0xFF1E1B4B)))))
            .border(1.dp, LiveRed.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides true) {
        LiveDot(8)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(ui.title.ifBlank { "Live room" }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when (ui.phase) {
                    LiveRoomManager.Phase.CONNECTING -> "Connecting…"
                    LiveRoomManager.Phase.RECONNECTING -> "Reconnecting…"
                    else -> if (speakers.isNotEmpty()) "${speakers.joinToString(", ")} speaking" else "${ui.people.size} here"
                },
                color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (ui.canSpeak) {
            IconButton(onClick = {
                if (ui.micOn) LiveRoomManager.setMic(false)
                else if (LiveRoomManager.hasMicPermission(ctx)) LiveRoomManager.setMic(true) else onOpen()
            }) { Icon(if (ui.micOn) Icons.Default.Mic else Icons.Default.MicOff, contentDescription = if (ui.micOn) "Mute" else "Unmute", tint = Color.White) }
        }
        IconButton(onClick = { LiveRoomManager.leave() }) { Icon(Icons.Default.Close, contentDescription = com.holysteps.app.i18n.tr("Leave the room"), tint = Color.White.copy(alpha = 0.8f)) }
    }}
}
