package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.focusOnOpen
import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

// ═══════════════════════════════════════════════════════════════════════════════
// Reading together, Church and Sermon notes.
// ═══════════════════════════════════════════════════════════════════════════════

private val ReadTint = Color(0xFF38BDF8)
private val ChurchTint = Color(0xFFF59E0B)
private val NotesTint = Color(0xFFA78BFA)
/** The church's own warm "ember" tone — used to give its cards a background apart from the rest of the app. Warm,
 * so it keeps its character under the Gold, Navy and Bronze themes (which pass the screen through a warm filter). */
private val EmberTint = Color(0xFFD97742)

/** A hairline that separates the light sections of the church page (invite, plan, members), so each sits apart. */
@Composable
private fun ChurchDivider() {
    HorizontalDivider(color = NeutralOverlay(0.08f), modifier = Modifier.padding(horizontal = 20.dp))
}

/** The small uppercase label that heads a light section on the church page. Keeps these sections out of heavy cards. */
@Composable
private fun ChurchSectionLabel(text: String) {
    Text(
        text.uppercase(Locale.getDefault()), color = TextSubtle, fontSize = 11.sp, fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp, modifier = Modifier.padding(horizontal = 20.dp)
    )
}

private fun Context.shareText(text: String, title: String) {
    try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr(text)), com.holysteps.app.i18n.tr(title))) } catch (_: Exception) {}
}

private fun bibleRoute(book: String, ch: Int) = "bible?book=${Uri.encode(book)}&ch=$ch"

/** "Mon, Nov 16" for a yyyy-MM-dd day. */
private fun shortDay(ymd: String): String = try {
    val f = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    java.text.SimpleDateFormat("EEE, MMM d", Locale.US).format(f.parse(ymd)!!)
} catch (_: Exception) { ymd }

/** The next Monday after today (a week from today when today is Monday). */
private fun nextMonday(today: String): String {
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    val ahead = ((Calendar.MONDAY - dow + 7) % 7).let { if (it == 0) 7 else it }
    return SeasonDates.plusDays(today, ahead)
}

private fun timeAgo(ms: Long, now: Long = System.currentTimeMillis()): String {
    val m = ((now - ms) / 60_000).coerceAtLeast(0)
    return when {
        m < 1 -> "just now"
        m < 60 -> "$m min ago"
        m < 60 * 24 -> "${m / 60} h ago"
        else -> java.text.SimpleDateFormat("MMM d", Locale.US).format(java.util.Date(ms))
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
    focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.2f),
    focusedLabelColor = PurpleText, unfocusedLabelColor = TextMuted, cursorColor = PurplePrimary
)

@Composable
private fun TogetherHeader(label: String, title: String, sub: String, tint: Color, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth()
            .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.weight(1f))
            action?.invoke()
        }
        Spacer(Modifier.height(10.dp))
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            glow = tint,
            warm = true
        ) {
            Text(label, color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(4.dp))
            Text(title, color = TextPrimary, fontSize = 25.sp, fontWeight = FontWeight.Light, lineHeight = 30.sp,
                modifier = Modifier.semantics { heading() })
            HarmonyItalicAccent(
                text = "walking together in faith",
                fontSize = 18,
                textAlign = TextAlign.Start
            )
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(sub, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

@Composable
private fun PillButton(text: String, tint: Color, modifier: Modifier = Modifier, filled: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(if (filled) HarmonyGoldButton.copy(alpha = if (enabled) 1f else 0.38f) else BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = if (enabled) 0.75f else 0.25f), RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (filled) HarmonyOnGold else HarmonyAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() })
}

@Composable
private fun CodeDialog(title: String, hint: String, busy: Boolean, onDismiss: () -> Unit, label: String = "Invite code", action: String = "Join", acting: String = "Joining…", onJoin: (String) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(hint, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(modifier = Modifier.focusOnOpen(), 
                    value = code, onValueChange = { code = it.uppercase(Locale.US).filter { c -> c.isLetterOrDigit() || c == '-' }.take(40) },
                    label = { Text(label) }, singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                )
                com.holysteps.app.ui.components.ScanQrButton({ scanned ->
                    code = scanned.uppercase(Locale.US).filter { c -> c.isLetterOrDigit() || c == '-' }.take(40)
                    if (code.length >= 6 && !busy) onJoin(code)
                })
            }
        },
        confirmButton = {
            TextButton(enabled = code.length >= 6 && !busy, onClick = { onJoin(code) }) {
                Text(if (busy) acting else action, color = PurpleText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun NameDialog(title: String, label: String, initial: String, max: Int, confirm: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(modifier = Modifier.focusOnOpen(), value = name, onValueChange = { name = it.take(max) }, label = { Text(label) }, singleLine = true, colors = fieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }) { Text(confirm, color = PurpleText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = Color(0xFFF87171), fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun Connecting(text: String = "Connecting…") {
    Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = PurplePrimary)
        Spacer(Modifier.width(10.dp))
        Text(text, color = TextMuted, fontSize = 13.sp)
    }
}

@Composable
private fun InviteCard(code: String, shareText: String, shareTitle: String) {
    val context = LocalContext.current
    GlassCard(Modifier.padding(horizontal = 20.dp)) {
        Text("Invite code", color = TextMuted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(code, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton(onClick = { com.holysteps.app.ui.components.InviteShare.send(context, shareTitle, com.holysteps.app.i18n.tr(shareText), code) }) { Text("Share", color = PurpleText, fontWeight = FontWeight.Bold) }
        }
        com.holysteps.app.ui.components.ShowQrButton(code, "Show QR code to scan")
    }
}

/** The church's invite code as a light section (no card): the code, a Share button, a short line, and the QR. */
@Composable
private fun ChurchInviteSection(code: String, shareText: String) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(code, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton(onClick = { com.holysteps.app.ui.components.InviteShare.send(context, "Invite to your church", com.holysteps.app.i18n.tr(shareText), code) }) {
                Text("Share", color = PurpleText, fontWeight = FontWeight.Bold)
            }
        }
        Text("Share this code so others can join.", color = TextSubtle, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        com.holysteps.app.ui.components.ShowQrButton(code, "Show QR code to scan")
    }
}

// ─── Reading together: your groups ─────────────────────────────────────────────────────────────────

@Composable
fun ReadingTogetherScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val rt by viewModel.readingTogether.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.firebaseUid) { viewModel.loadReadingGroups() }
    var creating by rememberSaveable { mutableStateOf(false) }
    var joining by rememberSaveable { mutableStateOf(false) }
    val today = todayString()

    if (creating) StartReadingDialog(busy = rt.busy, today = today, onDismiss = { creating = false }) { name, planId, start ->
        scope.launch { viewModel.createReadingGroup(name, planId, start)?.let { creating = false; onNavigate("reading_together/$it") } }
    }
    if (joining) CodeDialog("Join a reading group", "Type the code a friend shared with you.", rt.busy, onDismiss = { joining = false }) { code ->
        scope.launch { viewModel.joinReadingGroupByCode(code)?.let { joining = false; onNavigate("reading_together/$it") } }
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        TogetherHeader("📖 READ TOGETHER", "Read the Bible with friends",
            "Pick a plan, share the code, and see each day who has read. Leave a thought on the day's reading for the others.", ReadTint, onBack)

        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Start a group", ReadTint, Modifier.weight(1f)) { creating = true }
            PillButton("Join with a code", ReadTint, Modifier.weight(1f), filled = false) { joining = true }
        }
        Spacer(Modifier.height(16.dp))

        when {
            state.firebaseUid.isBlank() -> Connecting()
            rt.loading -> Connecting("Loading your groups…")
            rt.groups.isEmpty() -> GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text("No groups yet", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("Start one and send the code to a friend, your small group or your family. Reading together comes with any plan.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
            else -> {
                SectionTitle("Your groups")
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rt.groups.forEach { (id, g) -> ReadingGroupRow(g, today) { onNavigate("reading_together/$id") } }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionTitle("Plans you can read")
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ReadingPlans.ALL.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.emoji, fontSize = 18.sp, modifier = Modifier.width(30.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("${p.blurb} · ${p.days} days", color = TextMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingGroupRow(g: ReadingGroupDoc, today: String, onClick: () -> Unit) {
    val plan = ReadingPlans.byId(g.planId)
    val day = ReadingPlans.dayNumber(g.startDate, today)
    val status = when {
        plan == null -> "Update HolySteps to read this plan"
        day == 0 -> "Starts ${shortDay(g.startDate)}"
        day > plan.days -> "Finished · ${plan.days} days"
        else -> "Day $day of ${plan.days} · ${ReadingPlans.label(ReadingPlans.readings(plan, day))}"
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(plan?.emoji ?: "📖", fontSize = 26.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(g.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            Text("${g.memberUids.size} ${if (g.memberUids.size == 1) "reader" else "readers"}", color = TextSubtle, fontSize = 11.sp)
        }
        Text("›", color = TextMuted, fontSize = 22.sp)
    }
}

@Composable
private fun StartReadingDialog(busy: Boolean, today: String, onDismiss: () -> Unit, onStart: (String, String, String) -> Unit) {
    var planId by rememberSaveable { mutableStateOf(ReadingPlans.ALL.first().id) }
    var name by rememberSaveable { mutableStateOf("") }
    var startNextWeek by rememberSaveable { mutableStateOf(false) }
    val monday = remember(today) { nextMonday(today) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Start a reading group", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                ReadingPlans.ALL.forEach { p ->
                    val sel = p.id == planId
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (sel) ReadTint.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable(role = Role.RadioButton) { planId = p.id }
                            .semantics { stateDescription = if (sel) "Selected" else "Not selected" }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = sel, onClick = null)
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${p.emoji} ${p.title}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("${p.days} days · ${p.blurb.lowercase(Locale.US)}", color = TextMuted, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(modifier = Modifier.focusOnOpen(), value = name, onValueChange = { name = it.take(TogetherLimits.GROUP_NAME) },
                    label = { Text("Group name (optional)") }, singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                Spacer(Modifier.height(10.dp))
                Text("Start", color = TextMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !startNextWeek, onClick = { startNextWeek = false }, label = { Text("Today") })
                    FilterChip(selected = startNextWeek, onClick = { startNextWeek = true }, label = { Text("Monday, ${shortDay(monday).substringAfter(", ")}") })
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { onStart(name, planId, if (startNextWeek) monday else today) }) {
                Text(if (busy) "Starting…" else "Start", color = PurpleText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

// ─── Reading together: one group ───────────────────────────────────────────────────────────────────

@Composable
fun ReadingGroupScreen(viewModel: AppViewModel, state: AppState, groupId: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val rt by viewModel.readingTogether.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(groupId, state.firebaseUid) { if (state.firebaseUid.isNotBlank()) viewModel.selectReadingGroup(groupId) }
    val g = rt.group.takeIf { rt.selectedId == groupId }
    val plan = ReadingPlans.byId(g?.planId)
    val me = state.firebaseUid
    val today = todayString()
    val todayNo = if (g == null) 0 else ReadingPlans.dayNumber(g.startDate, today)
    var day by rememberSaveable(groupId) { mutableStateOf(0) }
    LaunchedEffect(plan?.id, todayNo) { if (plan != null && day == 0) day = todayNo.coerceIn(1, plan.days) }
    LaunchedEffect(day, rt.selectedId) { if (day > 0 && rt.selectedId == groupId) viewModel.showReadingNotes(day) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var menu by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable(groupId, day) { mutableStateOf("") }
    val hidden = state.hiddenPeople
    var reportingNote by remember { mutableStateOf<Pair<String, ReadingNoteDoc>?>(null) }

    if (renaming && g != null) NameDialog("Rename the group", "Group name", g.name, TogetherLimits.GROUP_NAME, "Save", onDismiss = { renaming = false }) {
        viewModel.renameReadingGroup(it); renaming = false
    }
    if (leaving) ConfirmDialog("Leave this group?", "Your days read leave with you. You can join again with the code.", "Leave", onDismiss = { leaving = false }) {
        leaving = false
        scope.launch { if (viewModel.leaveReadingGroup()) onBack() }
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        TogetherHeader(
            "${plan?.emoji ?: "📖"} READ TOGETHER", g?.name ?: "Reading group",
            when {
                g == null || plan == null -> ""
                todayNo == 0 -> "${plan.title} · starts ${shortDay(g.startDate)}"
                todayNo > plan.days -> "${plan.title} · finished"
                else -> "${plan.title} · day $todayNo of ${plan.days}"
            },
            ReadTint, onBack,
            action = if (g == null) null else ({
                Box {
                    TextButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr("Group options") }) { Text("•••", color = TextMuted) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (g.ownerUid == me) DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(text = { Text("Leave group") }, onClick = { menu = false; leaving = true })
                    }
                }
            })
        )

        if (state.firebaseUid.isBlank() || g == null) { Connecting(); return@Column }
        if (plan == null) {
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text("This group reads a plan this version of HolySteps doesn't have yet. Update the app to join in.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
            return@Column
        }

        val readings = ReadingPlans.readings(plan, day)
        val mine = rt.members.firstOrNull { it.first == me }?.second
        val myDone = mine?.doneDays?.toSet() ?: emptySet()
        val readThisDay = day in myDone

        // ── The day's reading ──
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = day > 1, onClick = { day -= 1 }, modifier = Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr("Previous day") }) { Text("◀", color = if (day > 1) TextPrimary else TextSubtle) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (day == todayNo) "Today · day $day" else "Day $day", color = ReadTint.readable(), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(ReadingPlans.label(readings), color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, textAlign = TextAlign.Center)
                    Text(shortDay(SeasonDates.plusDays(g.startDate, day - 1)), color = TextSubtle, fontSize = 11.sp)
                }
                TextButton(enabled = day < plan.days, onClick = { day += 1 }, modifier = Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr("Next day") }) { Text("▶", color = if (day < plan.days) TextPrimary else TextSubtle) }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                readings.forEach { c ->
                    AssistChip(onClick = { onNavigate(bibleRoute(c.book, c.ch)) }, label = { Text("Read ${c.label}") })
                }
            }
            Spacer(Modifier.height(8.dp))
            val future = todayNo in 1 until day || todayNo == 0
            PillButton(
                if (readThisDay) "✓ Read" else if (future) "Opens ${shortDay(SeasonDates.plusDays(g.startDate, day - 1))}" else "I've read it",
                if (readThisDay) GreenPrimary else ReadTint, Modifier.fillMaxWidth(), filled = !readThisDay, enabled = !future || readThisDay
            ) { viewModel.setReadingDay(day, !readThisDay) }
            val missed = ReadingPlans.missed(plan, myDone.toList(), todayNo)
            if (missed.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("To catch up: day ${missed.take(5).joinToString(", ")}${if (missed.size > 5) " and ${missed.size - 5} more" else ""}",
                    color = TextMuted, fontSize = 12.sp, modifier = Modifier.clickable { day = missed.first() })
            }
        }

        // ── Who has read ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("Readers", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
            if (g?.ownerUid == me && rt.members.size > 1) com.holysteps.app.ui.components.ManageMembersButton(
                members = rt.members.map { (u, m) -> u to m.displayName }, myUid = me,
                onRemove = { viewModel.removeGroupMember("readingGroup", groupId, it) }
            )
            Spacer(Modifier.height(6.dp))
            val rows = rt.members.sortedWith(compareByDescending<Pair<String, ReadingMemberDoc>> { day in it.second.doneDays }.thenBy { it.second.displayName.lowercase() })
            if (rows.isEmpty()) Text("Loading…", color = TextMuted, fontSize = 13.sp)
            rows.forEach { (uid, m) ->
                val readIt = day in m.doneDays
                val count = ReadingPlans.cleanDone(plan, m.doneDays).size
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(if (readIt) GreenPrimary.copy(alpha = 0.25f) else NeutralOverlay(0.08f)), contentAlignment = Alignment.Center) {
                        Text(if (readIt) "✓" else m.displayName.take(1).uppercase(Locale.US), color = if (readIt) GreenText else TextMuted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.displayName.ifBlank { "Reader" } + if (uid == me) " (you)" else if (uid == g.ownerUid) " · started it" else "",
                            color = TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        // Your own progress is yours; others only see that someone read today.
                        if (uid == me) Text("$count of ${plan.days} days read · only you see this", color = TextSubtle, fontSize = 11.sp)
                    }
                    if (readIt) Text("Read", color = GreenText, fontSize = 12.sp)
                    else if (uid == me) Text("Not yet", color = TextSubtle, fontSize = 12.sp)
                }
            }
        }

        // ── Reflections on the day ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("Thoughts on day $day", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
            Text("What stood out to you? The group sees what you write here.", color = TextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(TogetherLimits.NOTE) }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("A verse, a question, a prayer…", color = TextSubtle) }, minLines = 2, maxLines = 6, colors = fieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                supportingText = { if (draft.length > TogetherLimits.NOTE - 100) Text("${draft.length} / ${TogetherLimits.NOTE}", color = TextSubtle) }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(enabled = draft.isNotBlank(), onClick = { viewModel.postReadingNote(day, draft); draft = "" }) {
                    Text("Post", color = if (draft.isNotBlank()) PurpleText else TextSubtle, fontWeight = FontWeight.Bold)
                }
            }
            val notes = rt.notes.takeIf { rt.notesDay == day }.orEmpty().filterNot { it.second.uid in hidden }
            if (notes.isEmpty()) Text("No thoughts on this day yet.", color = TextSubtle, fontSize = 12.sp)
            notes.forEach { (id, n) ->
                var noteMenu by remember(id) { mutableStateOf(false) }
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(n.name.ifBlank { "Reader" }, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(timeAgo(n.createdAt), color = TextSubtle, fontSize = 11.sp)
                        Box {
                            TextButton(onClick = { noteMenu = true }, contentPadding = PaddingValues(horizontal = 6.dp), modifier = Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr("Options for this thought") }) {
                                Text("⋯", color = TextMuted)
                            }
                            DropdownMenu(expanded = noteMenu, onDismissRequest = { noteMenu = false }) {
                                if (n.uid == me || g.ownerUid == me) DropdownMenuItem(text = { Text("Remove") }, onClick = { noteMenu = false; viewModel.deleteReadingNote(id) })
                                if (n.uid != me) DropdownMenuItem(text = { Text("Hide ${n.name.ifBlank { "this reader" }}'s thoughts") }, onClick = { noteMenu = false; viewModel.hidePerson(n.uid, n.name.ifBlank { "A reader" }) })
                                if (n.uid != me) DropdownMenuItem(text = { Text("Report") }, onClick = { noteMenu = false; reportingNote = id to n })
                                DropdownMenuItem(text = { Text("Share") }, onClick = { noteMenu = false; context.shareText("${n.text}\n\n${n.name}, on ${ReadingPlans.label(readings)}", "Share") })
                            }
                        }
                    }
                    Text(n.text, color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
            val hiddenHere = rt.notes.takeIf { rt.notesDay == day }.orEmpty().map { it.second.uid }.filter { it in hidden }.toSet()
            if (hiddenHere.isNotEmpty()) {
                Text("Show hidden thoughts (${hiddenHere.size})", color = PurpleText, fontSize = 12.sp,
                    modifier = Modifier.clickable { hiddenHere.forEach { viewModel.showPersonAgain(it) } }.padding(top = 6.dp))
            }
        }
        reportingNote?.let { (noteId, n) ->
            val who = n.name.ifBlank { "this reader" }
            com.holysteps.app.ui.components.ReportDialog(
                title = "Report this thought",
                note = "It goes to the HolySteps team, not to the group. $who isn't told who reported it.",
                hideName = who,
                onDismiss = { reportingNote = null },
                onSend = { reason, details, hide, done ->
                    viewModel.fileReport(ReportKind.SG_ITEM, reason, "sg/$groupId/items/$noteId", n.uid, n.text, details) { problem ->
                        if (problem == null && hide) viewModel.hidePerson(n.uid, who)
                        done(problem)
                    }
                }
            )
        }

        com.holysteps.app.data.SealedKeys.str(context, "movedFrom:$groupId")?.let { SavedEarlierCard(it) }
        Spacer(Modifier.height(12.dp))
        InviteCard(
            g.inviteCode,
            "Read ${plan.title} with me on HolySteps: ${ReadingPlans.label(ReadingPlans.readings(plan, 1))} on day 1. Join with the code ${g.inviteCode} in Read together.",
            "Invite to read together"
        )
    }
}

// ─── Church: your churches ──────────────────────────────────────────────────────────────────────────

@Composable
fun ChurchScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ch by viewModel.church.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.firebaseUid) { viewModel.loadChurches() }
    var creating by rememberSaveable { mutableStateOf(false) }
    var joining by rememberSaveable { mutableStateOf(false) }

    if (creating) NameDialog("Start your church's space", "Church name", "", TogetherLimits.CHURCH_NAME, "Create", onDismiss = { creating = false }) { name ->
        scope.launch { viewModel.createChurch(name)?.let { creating = false; onNavigate("church/$it") } }
    }
    if (joining) CodeDialog("Join your church", "Type the code your church shared.", ch.busy, onDismiss = { joining = false }) { code ->
        scope.launch { viewModel.joinChurchByCode(code)?.let { joining = false; onNavigate("church/$it") } }
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.screen_church, overlap = 20.dp)
        TogetherHeader("⛪ MY CHURCH", "Follow along on Sunday",
            "Your pastor or a leader posts the sermon: its title, passages and outline. Open the passages as they're read and take your own notes.", ChurchTint, onBack)

        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Join your church", ChurchTint, Modifier.weight(1f)) { joining = true }
            // Only the person who bought the Church plan starts the church's space.
            if (ch.canStart) PillButton("Start one", ChurchTint, Modifier.weight(1f), filled = false) { creating = true }
        }
        Spacer(Modifier.height(8.dp))
        Text(if (ch.canStart) "You bought the Church plan: start your church's space, then share its code."
            else "Pastors: the Church plan on holysteps.org lets you start your church's space here.",
            color = TextSubtle, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(12.dp))

        when {
            state.firebaseUid.isBlank() -> Connecting()
            ch.loading -> Connecting("Loading…")
            ch.churches.isEmpty() -> GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text("No church yet", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("Ask your church for its HolySteps code. It's free for everyone.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
            else -> {
                SectionTitle("Your churches")
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ch.churches.forEach { (id, c) ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                                .clickable(role = Role.Button) { onNavigate("church/$id") }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("⛪", fontSize = 26.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${c.memberUids.size} ${if (c.memberUids.size == 1) "member" else "members"}${if (c.isLeader(state.firebaseUid)) " · you're a leader" else ""}",
                                    color = TextMuted, fontSize = 12.sp)
                            }
                            Text("›", color = TextMuted, fontSize = 22.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)
                .clickable { onNavigate("sermon_notes") }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📝", fontSize = 22.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("My sermon notes", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Private, on this phone. With or without a church space.", color = TextMuted, fontSize = 12.sp)
            }
            Text("›", color = TextMuted, fontSize = 22.sp)
        }
    }
}

// ─── Church: one church ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ChurchDetailScreen(viewModel: AppViewModel, state: AppState, churchId: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ch by viewModel.church.collectAsState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(churchId, state.firebaseUid) { if (state.firebaseUid.isNotBlank()) viewModel.selectChurch(churchId) }
    val c = ch.church.takeIf { ch.selectedId == churchId }
    val me = state.firebaseUid
    val leader = c?.isLeader(me) == true
    val owner = c != null && c.ownerUid == me
    /** The sermon being edited: "" for a new one, null when the editor is closed. Kept across rotation. */
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var reportingSermon by remember { mutableStateOf<Pair<String, SermonDoc>?>(null) }
    var menu by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var showMembers by rememberSaveable { mutableStateOf(false) }

    editingId?.let { id ->
        val s = if (id.isBlank()) SermonDoc(date = upcomingSunday(todayString())) else ch.sermons.firstOrNull { it.first == id }?.second
        if (s != null) SermonEditorDialog(id, s, ch.busy, onDismiss = { editingId = null }) { title, speaker, date, passages, outline ->
            scope.launch { if (viewModel.saveSermon(id, title, speaker, date, passages, outline)) editingId = null }
        }
    }
    if (renaming && c != null) NameDialog("Rename", "Church name", c.name, TogetherLimits.CHURCH_NAME, "Save", onDismiss = { renaming = false }) {
        viewModel.renameChurch(it); renaming = false
    }
    if (leaving && c != null) ConfirmDialog(
        if (owner) "Close this church space?" else "Leave this church?",
        if (owner) "Everyone loses the sermons posted here. Their own sermon notes stay on their phones." else "You can join again with the code.",
        if (owner) "Close it" else "Leave", onDismiss = { leaving = false }
    ) {
        leaving = false
        scope.launch { if (viewModel.leaveOrCloseChurch()) onBack() }
    }
    removing?.let { sid ->
        ConfirmDialog("Remove this sermon?", "It disappears for everyone in the church.", "Remove", onDismiss = { removing = null }) {
            viewModel.deleteSermon(sid); removing = null
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        TogetherHeader(
            "⛪ MY CHURCH", c?.name ?: "Church",
            if (c == null) "" else "${c.memberUids.size} ${if (c.memberUids.size == 1) "member" else "members"}${if (leader) " · you're a leader" else ""}",
            ChurchTint, onBack,
            action = if (c == null) null else ({
                Box {
                    TextButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr("Church options") }) { Text("•••", color = TextMuted) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (owner) DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(text = { Text(if (owner) "Close this church space" else "Leave this church") }, onClick = { menu = false; leaving = true })
                    }
                }
            })
        )
        if (state.firebaseUid.isBlank() || c == null) { Connecting(); return@Column }

        if (leader) {
            PillButton("Post this week's sermon", ChurchTint, Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                editingId = ""
            }
            Spacer(Modifier.height(12.dp))
        }

        // Walking together / the church challenge — a light section near the top (an action, not content).
        ChurchChallengeSection(viewModel, state, ch, c, leader)
        SeasonGroupSection(ch, c, me, state.user.contentMode.isFaith, leader)

        // ── This week's posts — the content, each its own standout Ember card ──
        Spacer(Modifier.height(20.dp))
        ChurchSectionLabel("This week")
        Spacer(Modifier.height(10.dp))
        if (ch.sermons.isEmpty()) {
            Text(
                if (leader) "Post the sermon before the service, and everyone can follow along." else "When a leader posts a sermon, it shows up here.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ch.sermons.forEachIndexed { i, (sid, s) ->
                // One post = one card holding the sermon on its own (no reactions, no comments). A warm amber wash
                // over the surface gives the church its own card look, apart from the rest of the app.
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(BgSurface)
                        .background(EmberTint.copy(alpha = 0.10f))
                        .border(1.dp, EmberTint.copy(alpha = 0.34f), RoundedCornerShape(20.dp)).padding(16.dp)
                ) {
                    SermonCardBody(
                        s, expandedAtStart = i == 0, leader = leader,
                        onOpen = { onNavigate(it) },
                        onNotes = {
                            viewModel.startSermonNote(SermonNote(
                                id = UUID.randomUUID().toString(), date = s.date, title = s.title, speaker = s.speaker, church = c.name,
                                passages = s.passages, notes = s.outline, createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
                            ))
                            onNavigate("sermon_notes")
                        },
                        onEdit = { editingId = sid },
                        onRemove = { removing = sid },
                        onReport = if (s.createdBy.isNotBlank() && s.createdBy != me) ({ reportingSermon = sid to s }) else null
                    )
                }
            }
        }

        // Sunday's sermon as five short moments through the week.
        SermonWeekSection(viewModel, ch, me, leader)

        // Looking after each other: check on me, care buddies, a new member's first months, and leaders' tools.
        ChurchCareSection(viewModel, state, ch, c, me, leader)

        // Prayer walk the neighbourhood, and care for the leaders themselves.
        PrayerMapSection(viewModel, ch, c, leader, state.user.contentMode.isFaith, onNavigate)
        PastorCareSection(viewModel, leader, onNavigate)

        reportingSermon?.let { (sid, s) ->
            com.holysteps.app.ui.components.ReportDialog(
                title = "Report this sermon post",
                note = "It goes to the HolySteps team, not to the church's leaders.",
                hideName = null,
                onDismiss = { reportingSermon = null },
                onSend = { reason, details, _, done ->
                    viewModel.fileReport(ReportKind.SERMON, reason, "churches/$churchId/sermons/$sid", s.createdBy,
                        listOf(s.title, s.passages, s.outline).filter { it.isNotBlank() }.joinToString("\n\n"), details, done)
                }
            )
        }

        SavedEarlierCard("churches/$churchId")

        // ── Invite ──
        Spacer(Modifier.height(22.dp))
        ChurchDivider()
        Spacer(Modifier.height(18.dp))
        ChurchSectionLabel("Invite")
        Spacer(Modifier.height(10.dp))
        ChurchInviteSection(c.inviteCode, "Join ${c.name} on HolySteps to follow the sermon each week. Open My church and use the code ${c.inviteCode}.")

        // ── Church plan ──
        Spacer(Modifier.height(22.dp))
        ChurchDivider()
        Spacer(Modifier.height(18.dp))
        ChurchSectionLabel("Church plan")
        Spacer(Modifier.height(10.dp))
        ChurchPlanSection(viewModel, state, ch, c, leader, onNavigate)

        // ── Members ──
        Spacer(Modifier.height(22.dp))
        ChurchDivider()
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).clickable { showMembers = !showMembers }, verticalAlignment = Alignment.CenterVertically) {
            Text("MEMBERS · ${ch.members.size}", color = TextSubtle, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp, modifier = Modifier.weight(1f).semantics { heading() })
            Text(if (showMembers) "▲" else "▼", color = TextMuted, fontSize = 12.sp)
        }
        if (showMembers) {
            Spacer(Modifier.height(10.dp))
            Column(Modifier.padding(horizontal = 20.dp)) {
                if (owner) Text("Tap someone to make them a leader. Leaders can post sermons.", color = TextSubtle, fontSize = 12.sp)
                // Leaders are taken off the leaders first (Make leader / remove), then they can be removed.
                if (owner && ch.members.size > 1) com.holysteps.app.ui.components.ManageMembersButton(
                    members = ch.members.filter { it.first !in c.adminUids || it.first == me }.map { (u, m) -> u to m.displayName }, myUid = me,
                    onRemove = { viewModel.removeGroupMember("church", churchId, it) }
                )
                ch.members.sortedWith(compareByDescending<Pair<String, ChurchMemberDoc>> { it.first in c.adminUids }.thenBy { it.second.displayName.lowercase() }).forEach { (uid, m) ->
                    val isLeader = uid in c.adminUids
                    val canToggle = owner && uid != c.ownerUid
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = canToggle) { viewModel.setChurchLeader(uid, !isLeader) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(m.displayName.ifBlank { "Member" } + if (uid == me) " (you)" else "", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when { uid == c.ownerUid -> "Started it"; isLeader -> if (canToggle) "Leader · remove" else "Leader"; canToggle -> "Make leader"; else -> "" },
                            color = if (isLeader || uid == c.ownerUid) ChurchTint.readable() else PurpleText, fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Your own comments and notes from before the subpoena-free update, kept on this phone (LegacyArchive), with the note
 * that other members' older ones may not move over. Shows nothing when there are none.
 */
@Composable
private fun SavedEarlierCard(group: String) {
    val ctx = LocalContext.current
    val saved = remember(group) { com.holysteps.app.data.LegacyArchive.forGroup(ctx, group) }
    if (saved.isEmpty()) return
    var open by rememberSaveable(group) { mutableStateOf(false) }
    Spacer(Modifier.height(12.dp))
    GlassCard(Modifier.padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Text(com.holysteps.app.data.LegacyArchive.TITLE + " · ${saved.size}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (open) "▲" else "▼", color = TextMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(com.holysteps.app.data.LegacyArchive.NOTE, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        if (open) saved.forEach { e ->
            Spacer(Modifier.height(8.dp))
            Text(e.title, color = TextSubtle, fontSize = 11.sp)
            Text(e.text, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

/** Today when it's Sunday, otherwise the coming Sunday. */
private fun upcomingSunday(today: String): String {
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    return SeasonDates.plusDays(today, (Calendar.SUNDAY - dow + 7) % 7)
}

/** The sermon itself — the top half of a post card. Draws no surface of its own; its parent card provides it. */
@Composable
private fun SermonCardBody(s: SermonDoc, expandedAtStart: Boolean, leader: Boolean, onOpen: (String) -> Unit, onNotes: () -> Unit, onEdit: () -> Unit, onRemove: () -> Unit, onReport: (() -> Unit)? = null) {
    var open by rememberSaveable(s.createdAt) { mutableStateOf(expandedAtStart) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(SermonNotes.dayLabel(s.date).uppercase(Locale.getDefault()), color = EmberTint.readable(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                Spacer(Modifier.height(3.dp))
                Text(s.title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 23.sp)
                if (s.speaker.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(s.speaker, color = TextMuted, fontSize = 13.sp)
                }
            }
            Text(if (open) "▲" else "▼", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
        }
        val links = remember(s.passages) { PassageLinks.parse(s.passages) }
        if (links.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                links.forEach { l -> AssistChip(onClick = { onOpen(bibleRoute(l.book, l.ch)) }, label = { Text(l.text) }) }
            }
        } else if (s.passages.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(s.passages, color = TextMuted, fontSize = 13.sp)
        }
        if (open && s.outline.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(s.outline, color = TextSecondary, fontSize = 14.sp, lineHeight = 21.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            QuietAction("My notes", onNotes)
            Spacer(Modifier.weight(1f))
            if (leader) {
                QuietAction("Edit", onEdit)
                QuietAction("Remove", onRemove, Color(0xFFF87171))
            }
            if (onReport != null) QuietAction("Report", onReport, TextSubtle)
        }
    }
}

/** A quiet text action — used in place of a loud pill for the sermon's optional and leader-only controls. */
@Composable
private fun QuietAction(label: String, onClick: () -> Unit, color: Color = PurpleText) {
    Text(
        label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onClick() }.padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SermonEditorDialog(id: String, s: SermonDoc, busy: Boolean, onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) {
    var title by rememberSaveable(id) { mutableStateOf(s.title) }
    var speaker by rememberSaveable(id) { mutableStateOf(s.speaker) }
    var date by rememberSaveable(id) { mutableStateOf(s.date.ifBlank { todayString() }) }
    var passages by rememberSaveable(id) { mutableStateOf(s.passages) }
    var outline by rememberSaveable(id) { mutableStateOf(s.outline) }
    var picking by rememberSaveable { mutableStateOf(false) }
    if (picking) DayPicker(date, onDismiss = { picking = false }) { date = it; picking = false }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(if (id.isBlank()) "Post a sermon" else "Edit the sermon", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it.take(TogetherLimits.SERMON_TITLE) }, label = { Text("Title") }, singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                OutlinedTextField(speaker, { speaker = it.take(TogetherLimits.SPEAKER) }, label = { Text("Preacher (optional)") }, singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) { Text("📅 ${SermonNotes.dayLabel(date)}", color = TextPrimary) }
                OutlinedTextField(passages, { passages = it.take(TogetherLimits.PASSAGES) }, label = { Text("Passages, like John 10:1-18; Psalm 23") }, colors = fieldColors())
                val parsed = remember(passages) { PassageLinks.parse(passages) }
                if (passages.isNotBlank()) Text(
                    if (parsed.isEmpty()) "No passage recognized yet." else "Opens: " + parsed.joinToString(", ") { "${it.book} ${it.ch}" },
                    color = TextSubtle, fontSize = 11.sp
                )
                OutlinedTextField(outline, { outline = it.take(TogetherLimits.OUTLINE) }, label = { Text("Outline or key points (optional)") }, minLines = 4, maxLines = 12, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && !busy, onClick = { onSave(title, speaker, date, passages, outline) }) {
                Text(if (busy) "Saving…" else if (id.isBlank()) "Post" else "Save", color = PurpleText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

/** A calendar picker for a yyyy-MM-dd day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(ymd: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val utc = TimeZone.getTimeZone("UTC")
    val fmt = remember { java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc; isLenient = false } }
    val initial = remember(ymd) { try { fmt.parse(ymd)?.time } catch (_: Exception) { null } }
    val ps = rememberDatePickerState(initialSelectedDateMillis = initial)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { ps.selectedDateMillis?.let { onPick(fmt.format(java.util.Date(it))) } ?: onDismiss() }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) { DatePicker(state = ps) }
}

// ─── Sermon notes ────────────────────────────────────────────────────────────────────────────────────

/** Keeps the note being edited across rotation and process death (as the same JSON the notes are stored in). */
private val SermonNoteSaver = androidx.compose.runtime.saveable.Saver<SermonNote?, String>(
    save = { n -> n?.let { SermonNotes.serialize(listOf(it)) } },
    restore = { SermonNotes.parse(it).firstOrNull() }
)

@Composable
fun SermonNotesScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notes by remember { SermonNotes.flow(context) }.collectAsState(initial = null)
    var editing by rememberSaveable(stateSaver = SermonNoteSaver) { mutableStateOf<SermonNote?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    // A note started from a church's sermon opens straight in the editor.
    LaunchedEffect(Unit) { viewModel.takeSermonDraft()?.let { editing = it } }

    editing?.let { n ->
        SermonNoteEditor(
            n, onNavigate = onNavigate,
            onSave = { next -> scope.launch { SermonNotes.save(context, next.copy(updatedAt = System.currentTimeMillis())) } },
            onDelete = { scope.launch { SermonNotes.delete(context, n.id) }; editing = null },
            onClose = { editing = null }
        )
        return
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        TogetherHeader("📝 SERMON NOTES", "Your sermon notes", "Private to you and kept on this phone only. Share one whenever you like.", NotesTint, onBack,
            action = if (notes.isNullOrEmpty()) null else ({
                TextButton(onClick = {
                    context.shareText(notes.orEmpty().joinToString("\n\n────────\n\n") { it.asText() }, "Export sermon notes")
                }) { Text("Export all", color = PurpleText, fontWeight = FontWeight.Bold) }
            }))
        PillButton("New note", NotesTint, Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            val now = System.currentTimeMillis()
            editing = SermonNote(id = UUID.randomUUID().toString(), date = todayString(), createdAt = now, updatedAt = now)
        }
        Spacer(Modifier.height(12.dp))
        val all = notes
        when {
            all == null -> Connecting("Loading…")
            all.isEmpty() -> GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text("No notes yet", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("Write down the passages, what stood out and what you'll carry into your week. If your church posts its sermons in My church, a note can start from the outline.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(6.dp))
                Text("Open My church →", color = PurpleText, fontSize = 13.sp, modifier = Modifier.clickable { onNavigate("church") })
            }
            else -> {
                OutlinedTextField(
                    value = query, onValueChange = { query = it.take(80) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    placeholder = { Text("Search your notes", color = TextSubtle) }, singleLine = true, colors = fieldColors()
                )
                Spacer(Modifier.height(10.dp))
                val shown = SermonNotes.search(all, query)
                if (shown.isEmpty()) Text("Nothing matches “$query”.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    shown.forEach { n ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface).clickable(role = Role.Button) { editing = n }.padding(14.dp)) {
                            Text(SermonNotes.dayLabel(n.date), color = NotesTint.readable(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(n.title.ifBlank { "Untitled sermon" }, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val who = listOf(n.speaker, n.church).filter { it.isNotBlank() }.joinToString(" · ")
                            if (who.isNotBlank()) Text(who, color = TextMuted, fontSize = 12.sp)
                            val preview = listOf(n.takeaway, n.notes, n.passages).firstOrNull { it.isNotBlank() }.orEmpty()
                            if (preview.isNotBlank()) Text(preview, color = TextSubtle, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SermonNoteEditor(start: SermonNote, onNavigate: (String) -> Unit, onSave: (SermonNote) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var title by rememberSaveable(start.id) { mutableStateOf(start.title) }
    var speaker by rememberSaveable(start.id) { mutableStateOf(start.speaker) }
    var church by rememberSaveable(start.id) { mutableStateOf(start.church) }
    var date by rememberSaveable(start.id) { mutableStateOf(start.date) }
    var passages by rememberSaveable(start.id) { mutableStateOf(start.passages) }
    var notes by rememberSaveable(start.id) { mutableStateOf(start.notes) }
    var takeaway by rememberSaveable(start.id) { mutableStateOf(start.takeaway) }
    var prayer by rememberSaveable(start.id) { mutableStateOf(start.prayer) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    fun current() = start.copy(title = title, speaker = speaker, church = church, date = date, passages = passages, notes = notes, takeaway = takeaway, prayer = prayer)
    // Nothing is lost: leaving the editor saves it (a note left empty is simply not kept).
    fun saveAndClose() { onSave(current()); onClose() }
    BackHandler { saveAndClose() }
    if (picking) DayPicker(date, onDismiss = { picking = false }) { date = it; picking = false }
    if (confirmDelete) ConfirmDialog("Delete this note?", "It can't be brought back.", "Delete", onDismiss = { confirmDelete = false }) { confirmDelete = false; onDelete() }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        TogetherHeader("📝 SERMON NOTES", title.ifBlank { "New note" }, "", NotesTint, onBack = { saveAndClose() }) {
            TextButton(onClick = { saveAndClose() }) { Text("Done", color = PurpleText, fontWeight = FontWeight.Bold) }
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(title, { title = it.take(SermonNotes.MAX_SHORT) }, label = { Text("Sermon title") }, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(speaker, { speaker = it.take(SermonNotes.MAX_SHORT) }, label = { Text("Preacher") }, singleLine = true, colors = fieldColors(), modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                OutlinedTextField(church, { church = it.take(SermonNotes.MAX_SHORT) }, label = { Text("Church") }, singleLine = true, colors = fieldColors(), modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            }
            OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) { Text("📅 ${SermonNotes.dayLabel(date)}", color = TextPrimary) }
            OutlinedTextField(passages, { passages = it.take(600) }, label = { Text("Passages, like Romans 8:28-39") }, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
            val links = remember(passages) { PassageLinks.parse(passages) }
            if (links.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                links.forEach { l -> AssistChip(onClick = { onSave(current()); onNavigate(bibleRoute(l.book, l.ch)) }, label = { Text("📖 ${l.text}") }) }
            }
            OutlinedTextField(notes, { notes = it.take(SermonNotes.MAX_FIELD) }, label = { Text("Notes") }, minLines = 6, colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            OutlinedTextField(takeaway, { takeaway = it.take(SermonNotes.MAX_FIELD) }, label = { Text("What I'm taking with me") }, minLines = 2, colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            OutlinedTextField(prayer, { prayer = it.take(SermonNotes.MAX_FIELD) }, label = { Text("To pray about") }, minLines = 2, colors = fieldColors(), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Share", NotesTint, Modifier.weight(1f), filled = false, enabled = !current().isBlank) {
                    onSave(current()); context.shareText(SermonNotes.clean(current()).asText(), "Share sermon notes")
                }
                PillButton("Delete", Color(0xFFF87171), Modifier.weight(1f), filled = false) { confirmDelete = true }
            }
            Text("Saved on this phone when you leave. Notes stay on this phone only, so uninstalling HolySteps removes them: share or export them to keep a copy.",
                color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

// ─── Church plan and church challenge ──────────────────────────────────────────────────────────────

/**
 * The church plan (seats from the website's Church plan, linked by a leader so members switch theirs on in one tap)
 * and the church-wide step challenge. Everyone's steps show as totals only: nobody's own number is shown to anyone.
 */
@Composable
private fun ChurchChallengeSection(viewModel: AppViewModel, state: AppState, ch: ChurchUiState, c: ChurchDoc, leader: Boolean) {
    val scope = rememberCoroutineScope()
    val today = todayString()
    val me = state.firebaseUid
    val myEntry = ch.members.firstOrNull { it.first == me }?.second
    val sharing = myEntry?.shareSteps == true
    val sum = ChurchStats.summarize(ch.members.map { it.second }, currentWeekStart(), c.challenge)
    val faith = state.user.contentMode.isFaith
    var starting by rememberSaveable { mutableStateOf(false) }
    var ending by rememberSaveable { mutableStateOf(false) }

    if (ending) ConfirmDialog("End the challenge?", "Everyone's progress toward it is cleared from the church page.", "End it",
        onDismiss = { ending = false }) { ending = false; viewModel.endChurchChallenge() }
    if (starting) ChallengeDialog(faith, c.memberUids.size, ch.busy, onDismiss = { starting = false }) { title, goal, weeks ->
        // weeks == 0: the forty-day season, in groups of five.
        scope.launch { if (viewModel.startChurchChallenge(title, goal, weeks, season = weeks == 0)) starting = false }
    }

    val challenge = c.challenge
    if (challenge != null) {
        val running = ChurchStats.isRunning(challenge, today)
        val pct = if (challenge.goalSteps > 0) (sum.challengeSteps.toDouble() / challenge.goalSteps).coerceIn(0.0, 1.0) else 0.0
        val daysLeft = if (running) SeasonDates.daysBetween(today, challenge.endDate) + 1 else 0
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(if (running) "CHURCH CHALLENGE" else "CHALLENGE FINISHED", color = ChurchTint.readable(), fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(challenge.title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
            Text(
                if (running) "Until ${SeasonDates.longDay(challenge.endDate)} · $daysLeft ${if (daysLeft == 1) "day" else "days"} left"
                else "Ended ${SeasonDates.longDay(challenge.endDate)}",
                color = TextMuted, fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(NeutralOverlay(0.1f))
                .semantics { stateDescription = "${(pct * 100).toInt()}%" }) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(pct.toFloat()).clip(RoundedCornerShape(6.dp))
                    .background(Brush.horizontalGradient(listOf(ChurchTint, GreenPrimary))))
            }
            Spacer(Modifier.height(6.dp))
            Text("${"%,d".format(sum.challengeSteps)} of ${"%,d".format(challenge.goalSteps)} steps together · ${(pct * 100).toInt()}%",
                color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (sum.challengeWalkers == 0) "Be the first to add your steps." else "${sum.challengeWalkers} ${if (sum.challengeWalkers == 1) "person is" else "people are"} walking",
                color = TextMuted, fontSize = 12.sp
            )
            if (!running && pct >= 1.0) {
                Spacer(Modifier.height(6.dp))
                Text(if (faith) "You did it together. Well done, good and faithful walkers!" else "You did it together!", color = GreenPrimary.readable(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            StepShareRow(c.name, sharing) { viewModel.setChurchStepSharing(it) }
            if (leader) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("🏆 Enter the Church Cup", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Show ${c.name} on the Church Cup board, ranked by the average steps of the people walking. Only the church name and totals are shown to other churches, never a person. It appears once 3 people are counting their steps.",
                            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Switch(checked = challenge.cup, onCheckedChange = { viewModel.setChurchCup(it) })
                }
            }
            ChurchCupBoard(viewModel, ch.selectedId, challenge.cup)
            if (leader) TextButton(onClick = { ending = true }, contentPadding = PaddingValues(0.dp)) {
                Text(if (running) "End this challenge" else "Clear it and start a new one", color = TextMuted, fontSize = 12.sp)
            }
        }
    } else {
        // No challenge running: a church space is about worship, so steps aren't counted or shown here. Steps only
        // come in during a church fitness challenge, and even then only as totals.
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text("Walking together", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            Text(
                if (leader) "Start a church challenge and everyone can count their steps toward a shared goal. Only totals are shown — never anyone's own number."
                else "When a leader starts a church challenge, you can count your steps toward a shared goal. Only totals are shown — never your own number.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
            )
            if (leader) {
                Spacer(Modifier.height(8.dp))
                PillButton("Start a church challenge", ChurchTint, Modifier.fillMaxWidth()) { starting = true }
            }
        }
    }
}

/** The Church Cup: churches that entered, ranked by the average steps of their walkers. Names and totals only. */
@Composable
private fun ChurchCupBoard(viewModel: AppViewModel, myChurchId: String, entered: Boolean) {
    val flow = remember { viewModel.cupStandings() }
    val cup by flow.collectAsState(initial = null)
    val rows = cup?.rows.orEmpty()
    if (rows.isEmpty() && !entered) return
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text("🏆 CHURCH CUP", color = ChurchTint.readable(), fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(4.dp))
        if (rows.isEmpty()) {
            Text("Waiting for churches to start walking. A church shows up once 3 of its people are counting their steps.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        } else {
            rows.take(10).forEachIndexed { i, r ->
                val mine = r.churchId == myChurchId
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (mine) ChurchTint.copy(alpha = 0.18f) else NeutralOverlay(0.06f)).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(when (i) { 0 -> "🥇"; 1 -> "🥈"; 2 -> "🥉"; else -> "${i + 1}" }, color = TextPrimary, fontSize = 15.sp, modifier = Modifier.width(30.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.name + if (mine) " (you)" else "", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("${r.walkers} walking", color = TextMuted, fontSize = 11.sp)
                    }
                    Text("${"%,d".format(r.avgSteps)} avg", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            val myRank = rows.indexOfFirst { it.churchId == myChurchId }
            if (myRank >= 10) Text("Your church is #${myRank + 1} of ${rows.size}.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            else if (entered && myRank < 0) Text("Your church will show here once 3 people are counting their steps.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Text("Ranked by average steps per walker, so every church has a fair chance. Updated every few minutes.", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ChurchPlanSection(viewModel: AppViewModel, state: AppState, ch: ChurchUiState, c: ChurchDoc, leader: Boolean, onNavigate: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var linking by rememberSaveable { mutableStateOf(false) }
    var unlinking by rememberSaveable { mutableStateOf(false) }
    var upgrading by rememberSaveable { mutableStateOf(false) }

    if (upgrading) ch.plan?.let { p ->
        UpgradeChurchDialog(p.seats, ch.busy, onDismiss = { upgrading = false }) { seats ->
            scope.launch { if (viewModel.requestChurchUpgrade(seats)) upgrading = false }
        }
    }
    if (linking) CodeDialog("Link your church plan", "Type the code from the Church plan email. Members can then switch on their seat here with one tap.", ch.busy, label = "Church plan code", action = "Link", acting = "Linking…",
        onDismiss = { linking = false }) { code -> scope.launch { if (viewModel.linkChurchPlan(code)) linking = false } }
    if (unlinking) ConfirmDialog("Unlink the church plan?", "People who already switched on their seat keep it. New members won't see the one-tap button.", "Unlink",
        onDismiss = { unlinking = false }) { unlinking = false; viewModel.unlinkChurchPlan() }

    val plan = ch.plan
    val hasPlan = state.user.hasAnyPlan()
    when {
        leader && !c.hasPlan() -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text("Give everyone in your church every HolySteps plan for a year. Buy the Church plan on the website, then link its code here, and members switch on their seat with one tap.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(10.dp))
            // If the leader already bought a Church/Family plan on this account, link it with one tap — no code to find.
            val myGroupPlan = state.sharedPlan?.takeIf { it.seats > 1 }
            if (myGroupPlan != null) {
                PillButton("Link the plan you bought", ChurchTint, Modifier.fillMaxWidth()) { viewModel.linkMyChurchPlan() }
                Text("${myGroupPlan.title} · code ${myGroupPlan.code}", color = TextSubtle, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(if (myGroupPlan != null) "Link another code" else "Link our code", ChurchTint, Modifier.weight(1f), filled = myGroupPlan == null) { linking = true }
                PillButton("See the plan", ChurchTint, Modifier.weight(1f), filled = false) { onNavigate("pricing") }
            }
        }
        plan == null && c.hasPlan() -> Connecting("Loading the church plan…")
        plan != null && leader -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(plan.label, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            val used = if (plan.seats > 0) plan.seatsUsed.toFloat() / plan.seats else 0f
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(NeutralOverlay(0.1f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(used.coerceIn(0f, 1f)).clip(RoundedCornerShape(5.dp)).background(ChurchTint))
            }
            Spacer(Modifier.height(6.dp))
            Text("${plan.seatsUsed} of ${plan.seats} seats in use · ${plan.seatsLeft} left", color = TextPrimary, fontSize = 13.sp)
            if (plan.revoked) Text("This code has been switched off. Contact HolySteps support.", color = Color(0xFFF87171), fontSize = 12.sp)
            else Text("Members see a one-tap button here to switch on their seat.", color = TextSubtle, fontSize = 12.sp)
            if (!plan.revoked) {
                Spacer(Modifier.height(6.dp))
                if (plan.sponsorName.isNotBlank()) {
                    Text("Members see: “Your plan is a gift from ${plan.sponsorName}”", color = TextPrimary, fontSize = 13.sp)
                    if (plan.sponsorName != c.name.trim() && c.name.isNotBlank())
                        TextButton(onClick = { viewModel.nameChurchPlan() }, contentPadding = PaddingValues(0.dp)) { Text("Use “${c.name}” instead", color = ChurchTint.readable(), fontSize = 12.sp) }
                    TextButton(onClick = { viewModel.nameChurchPlan(clear = true) }, contentPadding = PaddingValues(0.dp)) { Text("Don't show a name", color = TextMuted, fontSize = 12.sp) }
                } else if (plan.iHaveSeat) {
                    PillButton("Show “${c.name}” to members", ChurchTint, Modifier.fillMaxWidth(), filled = false) { viewModel.nameChurchPlan() }
                } else Text(
                    if (hasPlan) "You have your own plan already. To put the church's name on this plan, take one of its seats: it adds a year to your plans."
                    else "Switch on your own seat to put the church's name on the plan.",
                    color = TextSubtle, fontSize = 12.sp
                )
            }
            // A leader always gets the button (the server only lets a seat holder name the plan); for a leader who already
            // has a plan it says what it does, so a seat isn't spent by accident.
            if (!plan.iHaveSeat && !plan.revoked && plan.seatsLeft > 0) {
                Spacer(Modifier.height(8.dp))
                PillButton(if (state.licenseRedeeming) "Switching on…" else if (hasPlan) "Take a seat for the church name" else "Switch on my own seat", ChurchTint, Modifier.fillMaxWidth(), enabled = !state.licenseRedeeming) { viewModel.activateChurchSeat() }
            }
            // Make the plan bigger: 100, 200 … 1,000 people. The buyer confirms and pays from an email.
            if (!plan.revoked && ChurchUpgrade.options(plan.seats).isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                PillButton("Upgrade: add more people", ChurchTint, Modifier.fillMaxWidth(), filled = false) { upgrading = true }
            } else if (!plan.revoked) Text("More than 1,000 people? Email support@holysteps.org.", color = TextSubtle, fontSize = 12.sp)
            TextButton(onClick = { unlinking = true }, contentPadding = PaddingValues(0.dp)) { Text("Unlink this code", color = TextMuted, fontSize = 12.sp) }
        }
        plan != null && !plan.revoked && (plan.iHaveSeat || hasPlan) -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(if (plan.iHaveSeat) "You're on ${plan.sponsorName.ifBlank { c.name }}'s plan" else "You already have a plan", color = GreenPrimary.readable(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (!plan.iHaveSeat) Text("Your church's seat stays free for someone else.", color = TextSubtle, fontSize = 12.sp)
        }
        plan != null && !plan.revoked -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text("Your church covers HolySteps for you", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            if (plan.seatsLeft > 0) {
                Text("${plan.sponsorName.ifBlank { c.name }} has a plan with every part of HolySteps. Switch on your seat to use it.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                PillButton(if (state.licenseRedeeming) "Switching on…" else "Switch on my seat", ChurchTint, Modifier.fillMaxWidth(), enabled = !state.licenseRedeeming) { viewModel.activateChurchSeat() }
            } else Text("Every seat is in use right now. Ask a leader about adding more.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            state.licenseRedeemMessage?.let { Spacer(Modifier.height(6.dp)); Text(it, color = TextMuted, fontSize = 12.sp) }
        }
        !leader && !c.hasPlan() -> Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text("Want everyone in your church to have every plan? See the Church plan.", color = PurpleText, fontSize = 13.sp, lineHeight = 19.sp,
                modifier = Modifier.clickable { onNavigate("pricing") })
        }
        else -> {}
    }
}

/** A leader picks a bigger size for the church plan. The buyer gets an email to confirm and pay. */
@Composable
private fun UpgradeChurchDialog(seats: Int, busy: Boolean, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val options = ChurchUpgrade.options(seats)
    var pick by rememberSaveable { mutableIntStateOf(options.firstOrNull() ?: 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Add more people", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text("Your plan is for $seats people now. Everyone gets all four plans, at ${WebStore.CHURCH_PRICE_LINE} at every size.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                options.forEach { n ->
                    val on = n == pick
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (on) ChurchTint.copy(alpha = 0.16f) else Color.Transparent)
                            .border(1.dp, if (on) ChurchTint else NeutralOverlay(0.12f), RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { pick = n }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("%,d people".format(Locale.US, n), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${ChurchUpgrade.money(ChurchUpgrade.yearCents(n))} / year", color = if (on) ChurchTint.readable() else TextMuted, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text("We'll email the person who bought the plan. They see exactly what it costs (only the difference for the rest of this year) and confirm. Nothing is charged until they do. More than 1,000 people? Email support@holysteps.org.",
                    color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = pick > seats && !busy, onClick = { onPick(pick) }) {
                Text(if (busy) "Sending…" else "Ask to upgrade", color = PurpleText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun StepShareRow(churchName: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text("Count my steps for $churchName", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Only totals are shown. Nobody sees your own number.", color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(checked = on, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ChurchTint))
    }
}

@Composable
private fun ChallengeDialog(faith: Boolean, members: Int, busy: Boolean, onDismiss: () -> Unit, onStart: (String, Long, Int) -> Unit) {
    val ideas = remember(faith) { ChurchStats.titleIdeas(faith) }
    var title by rememberSaveable { mutableStateOf(ideas.first()) }
    var weeks by rememberSaveable { mutableIntStateOf(4) }
    // 0 weeks means the forty-day season, in groups of five.
    val base = ChurchStats.suggestedGoal(members, if (weeks == 0) ChurchSeason.DAYS else weeks * 7)
    val goals = listOf(base / 2, base, base * 2).map { it.coerceAtLeast(10_000L) }.distinct()
    var goalIdx by rememberSaveable { mutableIntStateOf(1) }
    val goal = goals[goalIdx.coerceIn(0, goals.lastIndex)]
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Start a church challenge", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it.take(ChurchStats.CHALLENGE_TITLE) }, label = { Text("Name") },
                    singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ideas.forEach { idea -> ChoiceChip(idea, title == idea) { title = idea } }
                }
                Spacer(Modifier.height(12.dp))
                Text("How long", color = TextMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 4, 6).forEach { w -> ChoiceChip("$w weeks", weeks == w) { weeks = w } }
                }
                Spacer(Modifier.height(6.dp))
                ChoiceChip("40 days, in groups of five", weeks == 0) { weeks = 0 }
                if (weeks == 0) Text("Everyone who counts their steps is put in a walking group of about five, each with its own total. People in a group do about twice as well as on their own.",
                    color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(12.dp))
                Text("Goal together", color = TextMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    goals.forEachIndexed { i, g -> ChoiceChip(stepsShort(g), goalIdx == i) { goalIdx = i } }
                }
                Spacer(Modifier.height(8.dp))
                Text("Suggested for a church of $members: about 4,000 steps a day from half of you. Steps count from today.",
                    color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && !busy, onClick = { onStart(title.trim(), goal, weeks) }) {
                Text(if (busy) "Starting…" else "Start", color = PurpleText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun ChoiceChip(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (on) ChurchTint.copy(alpha = 0.85f) else NeutralOverlay(0.08f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = if (on) "Selected" else "" }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(text, color = if (on) Color.White else TextPrimary, fontSize = 13.sp, maxLines = 1) }
}

/** 1,200,000 → "1.2M steps", 40,000 → "40K steps". */
private fun stepsShort(n: Long): String = when {
    n >= 1_000_000 -> "${"%.1f".format(n / 1_000_000.0).removeSuffix(".0")}M steps"
    n >= 1_000 -> "${n / 1_000}K steps"
    else -> "$n steps"
}
