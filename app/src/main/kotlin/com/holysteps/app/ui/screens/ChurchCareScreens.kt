package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.navigation.Screen
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch

// The church features that keep a congregation together between Sundays (rules and data in data/ChurchCare.kt).
// Each section is called from ChurchDetailScreen.

/** The church's warm gold, the same as ChurchTint in TogetherScreens.kt (private there). */
private val ChurchTint = Color(0xFFF59E0B)

@Composable
private fun CareLabel(text: String) {
    Text(text.uppercase(), color = TextSubtle, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp,
        modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() })
}

@Composable
private fun CareButton(text: String, modifier: Modifier = Modifier, filled: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(if (filled) HarmonyGoldButton.copy(alpha = if (enabled) 1f else 0.38f) else Color.Transparent)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = if (enabled) 0.75f else 0.25f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (filled) HarmonyOnGold else HarmonyAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center) }
}

@Composable
private fun CareCardBox(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        glow = HarmonyGoldButton,
        content = content
    )
}

@Composable
private fun CareSwitchRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = on, onCheckedChange = onChange)
    }
}

// ── 1. Sermon to week ─────────────────────────────────────────────────────────────────────────────────────────────

/** Today's moment from the latest sermon, Monday to Friday. Leaders also see how many did each day (totals only). */
@Composable
fun SermonWeekSection(viewModel: AppViewModel, ch: ChurchUiState, me: String, leader: Boolean) {
    val (sid, s) = ch.sermons.firstOrNull() ?: return
    val today = todayString()
    val day = SundayToWeek.dayIndex(s.date, today)
    val sinceSunday = if (s.date.length == 10) SeasonDates.daysBetween(s.date, today) else 99
    if (sinceSunday !in 0..6) return
    val moments = remember(sid, s.passages, s.outline, s.title) { SundayToWeek.moments(s.title, s.passages, s.outline) }
    val mine = ch.members.firstOrNull { it.first == me }?.second
    val bits = if (mine?.sermonId == sid) mine.sermonDays else 0
    var open by rememberSaveable(sid) { mutableIntStateOf(if (day >= 0) day else 0) }

    Spacer(Modifier.height(18.dp))
    CareLabel("Sunday, all week")
    Spacer(Modifier.height(8.dp))
    CareCardBox {
        Text(if (day < 0) "Starts Monday" else "${SundayToWeek.dayName(day)} · ${SundayToWeek.doneCount(bits)} of ${SundayToWeek.DAYS} done",
            color = ChurchTint.readable(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(4.dp))
        Text(s.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(10.dp))
        // The five days as small dots: done, today, or still to come. Past days can be opened and done late.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            moments.forEach { m ->
                val done = SundayToWeek.isDone(bits, m.day)
                val reachable = day < 0 || m.day <= day
                Box(
                    Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(10.dp))
                        .background(when { done -> GreenPrimary.copy(alpha = 0.8f); open == m.day -> ChurchTint.copy(alpha = 0.35f); else -> NeutralOverlay(0.08f) })
                        .clickable(enabled = reachable) { open = m.day }
                        .semantics { contentDescription = com.holysteps.app.i18n.tr(SundayToWeek.dayName(m.day) + if (done) ", done" else "") },
                    contentAlignment = Alignment.Center
                ) { Text(if (done) "✓" else SundayToWeek.dayName(m.day).take(3), color = if (done) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        val m = moments[open.coerceIn(0, moments.lastIndex)]
        Spacer(Modifier.height(12.dp))
        Text(m.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (m.passage.isNotBlank()) Text(m.passage, color = ChurchTint.readable(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(m.body, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(10.dp))
        val done = SundayToWeek.isDone(bits, m.day)
        val canDo = day >= 0 && m.day <= day
        if (canDo) CareButton(if (done) "Done ✓  (tap to undo)" else "I did this", Modifier.fillMaxWidth(), filled = !done) {
            viewModel.markSermonDay(sid, m.day, !done)
        } else Text("Opens on ${SundayToWeek.dayName(m.day)}.", color = TextMuted, fontSize = 12.sp)

        if (leader) {
            val totals = SundayToWeek.totals(ch.members.map { it.second }, sid)
            val n = ch.members.size.coerceAtLeast(1)
            Spacer(Modifier.height(12.dp))
            Text("Your church this week (totals only)", color = TextSubtle, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                (0 until SundayToWeek.DAYS).forEach { d ->
                    val pct = (totals[d] * 100 / n).coerceIn(0, 100)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$pct%", color = TextMuted, fontSize = 11.sp)
                        Box(Modifier.fillMaxWidth().height((4 + pct * 32 / 100).dp).clip(RoundedCornerShape(4.dp)).background(ChurchTint.copy(alpha = 0.75f)))
                        Text(SundayToWeek.dayName(d).take(3), color = TextSubtle, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

// ── 2. Forty-day season: my group of five ─────────────────────────────────────────────────────────────────────────

@Composable
fun SeasonGroupSection(ch: ChurchUiState, c: ChurchDoc, me: String, faith: Boolean, leader: Boolean) {
    val season = c.challenge?.takeIf { it.groups } ?: return
    val walkers = ch.members.filter { it.second.shareSteps && it.second.challengeKey == season.startDate }.map { it.first }
    val groups = remember(walkers, season.startDate) { ChurchSeason.groups(walkers, season.startDate) }
    val byUid = ch.members.toMap()
    val totals = ChurchSeason.groupTotals(groups, byUid, season.startDate)
    val mine = ChurchSeason.groupOf(me, groups)
    Spacer(Modifier.height(14.dp))
    CareCardBox {
        if (mine < 0) {
            Text("Groups of five", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("Count your steps for the church above and you join a walking group of about five. People in a group do about twice as well as on their own.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        } else {
            Text("YOUR GROUP", color = ChurchTint.readable(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(ChurchSeason.groupName(mine, faith), color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(groups[mine].joinToString(", ") { u -> if (u == me) "you" else byUid[u]?.displayName.orEmpty().ifBlank { "Member" } },
                color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(6.dp))
            Text("${"%,d".format(totals[mine])} steps together so far", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        // Every group's total, for the leader to celebrate from the front each week (groups by name, never people's own numbers).
        if (leader && groups.size > 1) {
            Spacer(Modifier.height(10.dp))
            Text("All groups", color = TextSubtle, fontSize = 11.sp)
            groups.indices.sortedByDescending { totals[it] }.take(12).forEach { i ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(ChurchSeason.groupName(i, faith), color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("%,d".format(totals[i]), color = TextMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

// ── 3–5. Looking after each other ────────────────────────────────────────────────────────────────────────────────

@Composable
fun ChurchCareSection(viewModel: AppViewModel, state: AppState, ch: ChurchUiState, c: ChurchDoc, me: String, leader: Boolean) {
    val scope = rememberCoroutineScope()
    val today = todayString()
    val now = System.currentTimeMillis()
    val mine = ch.members.firstOrNull { it.first == me }?.second
    var pairing by rememberSaveable { mutableStateOf(false) }
    var ending by remember { mutableStateOf<String?>(null) }

    Spacer(Modifier.height(22.dp))
    CareLabel("Looking after each other")
    Spacer(Modifier.height(10.dp))

    // Check on me
    CareCardBox {
        CareSwitchRow(
            "Check on me if I go quiet",
            "If you haven't opened HolySteps for two weeks, a leader gets a gentle nudge to reach out. They see only that you've been quiet, nothing else.",
            ch.myCare?.optIn == true
        ) { viewModel.setCheckOnMe(it) }
    }

    // My care buddy
    ch.buddies.filter { it.second.has(me) && !CareBuddies.isOver(it.second, today) }.forEach { (pid, b) ->
        Spacer(Modifier.height(10.dp))
        CareCardBox {
            val week = CareBuddies.week(b, today) + 1
            val talked = CareBuddies.talkedThisWeek(b, today)
            Text("YOUR CARE BUDDY · WEEK $week OF ${CareBuddies.WEEKS}", color = ChurchTint.readable(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(b.otherName(me).ifBlank { "Member" }, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(if (talked) "You've talked this week. Thank you." else "Give them a call or a visit this week, even ten minutes.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(8.dp))
            // Saved on the church's server and can't be taken back, so it asks first.
            var confirmTalk by remember { mutableStateOf(false) }
            if (!talked) CareButton("We talked this week", Modifier.fillMaxWidth()) { confirmTalk = true }
            if (confirmTalk) AlertDialog(
                onDismissRequest = { confirmTalk = false },
                title = { Text("Did you talk this week?") },
                text = { Text("This marks the week as done for both of you, and it can't be undone.") },
                confirmButton = { TextButton(onClick = { confirmTalk = false; viewModel.markBuddyTalked(pid) }) { Text("Yes, we talked") } },
                dismissButton = { TextButton(onClick = { confirmTalk = false }) { Text("Cancel") } })
            Text("${CareBuddies.weeksTalked(b)} of ${CareBuddies.WEEKS} weeks so far", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }

    // A new member's first six months
    if (mine != null && NewcomerPath.isNew(mine, now)) {
        Spacer(Modifier.height(10.dp))
        CareCardBox {
            Text("YOUR FIRST SIX MONTHS", color = ChurchTint.readable(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("People who find their place early tend to stay. Three steps:", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(6.dp))
            NewcomerPath.STEPS.forEach { st ->
                val done = (mine.path and st.bit) != 0
                Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { viewModel.setNewcomerStep(st.bit, !done) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = { viewModel.setNewcomerStep(st.bit, it) })
                    Column(Modifier.weight(1f)) {
                        Text(st.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(st.hint, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
    }

    if (!leader) return

    // ── Leaders only ──
    Spacer(Modifier.height(10.dp))
    CareCardBox {
        Text("For leaders", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)

        // Gone quiet
        val quiet = ChurchQuiet.list(ch.care, today)
        Spacer(Modifier.height(8.dp))
        Text("Might appreciate a call", color = TextSubtle, fontSize = 11.sp)
        if (quiet.isEmpty()) Text("Nobody who asked to be checked on has gone quiet.", color = TextMuted, fontSize = 13.sp)
        quiet.forEach { (uid, care) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(care.name.ifBlank { "Member" }, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Quiet for ${ChurchQuiet.daysQuiet(care, today)} days", color = TextMuted, fontSize = 12.sp)
                }
                var confirmReach by remember { mutableStateOf(false) }
                CareButton("I reached out", filled = false) { confirmReach = true }
                if (confirmReach) AlertDialog(
                    onDismissRequest = { confirmReach = false },
                    title = { Text("Did you reach out to ${care.name.ifBlank { "them" }}?") },
                    text = { Text("They'll leave this list for the other leaders too, and it can't be undone.") },
                    confirmButton = { TextButton(onClick = { confirmReach = false; viewModel.markCareChecked(uid) }) { Text("Yes, I did") } },
                    dismissButton = { TextButton(onClick = { confirmReach = false }) { Text("Cancel") } })
            }
        }

        // New members
        val (newOnes, onTrack) = NewcomerPath.summary(ch.members.map { it.second }, now)
        Spacer(Modifier.height(10.dp))
        Text("New members", color = TextSubtle, fontSize = 11.sp)
        Text(if (newOnes == 0) "Nobody joined in the last six months." else "$onTrack of $newOnes new members are on track",
            color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (newOnes > 0) Text("On track: in a group by two weeks, a walking partner by a month, serving by two months.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)

        // Care buddies
        val running = ch.buddies.filter { !CareBuddies.isOver(it.second, today) }
        Spacer(Modifier.height(10.dp))
        Text("Care buddies (${running.size})", color = TextSubtle, fontSize = 11.sp)
        running.forEach { (pid, b) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${b.aName} & ${b.bName}", color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Week ${CareBuddies.week(b, today) + 1} · talked ${CareBuddies.weeksTalked(b)} ${if (CareBuddies.weeksTalked(b) == 1) "week" else "weeks"}", color = TextMuted, fontSize = 11.sp)
                }
                TextButton(onClick = { ending = pid }) { Text("End", color = TextMuted, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(6.dp))
        CareButton("Pair two people", Modifier.fillMaxWidth(), filled = false) { pairing = true }
    }

    if (pairing) PairBuddiesDialog(CareBuddies.unpaired(ch.members, ch.buddies, today), onDismiss = { pairing = false }) { a, b ->
        scope.launch { if (viewModel.pairCareBuddies(a, b)) pairing = false }
    }
    ending?.let { pid ->
        AlertDialog(
            onDismissRequest = { ending = null }, containerColor = SolidSurface,
            title = { Text("End this pairing?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("They stop seeing each other as care buddies in the app.", color = TextMuted, fontSize = 14.sp) },
            confirmButton = { TextButton(onClick = { viewModel.endCareBuddies(pid); ending = null }) { Text("End it", color = Color(0xFFF87171), fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { ending = null }) { Text("Cancel", color = TextMuted) } }
        )
    }
}

@Composable
private fun PairBuddiesDialog(people: List<Pair<String, ChurchMemberDoc>>, onDismiss: () -> Unit, onPair: (String, String) -> Unit) {
    var first by rememberSaveable { mutableStateOf<String?>(null) }
    var second by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Pair two people", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text("For twelve weeks they call or visit each other once a week. Choose two people who aren't paired yet.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(8.dp))
                when (people.size) {
                    0 -> Text("Everyone is already paired.", color = TextMuted, fontSize = 13.sp)
                    1 -> Text("Only one person isn't paired yet. Pair them once someone else joins.", color = TextMuted, fontSize = 13.sp)
                }
                people.sortedBy { it.second.displayName.lowercase() }.forEach { (uid, m) ->
                    val picked = uid == first || uid == second
                    Row(Modifier.fillMaxWidth().clickable {
                        when {
                            uid == first -> { first = null }
                            uid == second -> { second = null }
                            first == null -> { first = uid }
                            second == null -> { second = uid }
                            else -> {}
                        }
                    }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = picked, onCheckedChange = null)
                        Text(m.displayName.ifBlank { "Member" }, color = TextPrimary, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = {
            val a = first; val b = second
            TextButton(enabled = a != null && b != null, onClick = { if (a != null && b != null) onPair(a, b) }) {
                Text("Pair them", color = PurpleText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

// ── 6. Prayer walk the neighbourhood ──────────────────────────────────────────────────────────────────────────────

@Composable
fun PrayerMapSection(viewModel: AppViewModel, ch: ChurchUiState, c: ChurchDoc, leader: Boolean, faith: Boolean, onNavigate: (String) -> Unit) {
    if (!faith) return
    Spacer(Modifier.height(22.dp))
    CareLabel("Prayer walk our neighborhood")
    Spacer(Modifier.height(10.dp))
    CareCardBox {
        val center = c.center?.takeIf { it.valid() }
        if (center == null) {
            Text("Walk your streets in prayer, together", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                if (leader) "Stand at the church and set the map here. Then each person's prayer walks color in the streets they prayed over, on their own phone. Nothing about anyone's walks is shared."
                else "When a leader sets the map, your prayer walks color in the streets around the church, on your phone only.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp
            )
            if (leader) { Spacer(Modifier.height(8.dp)); CareButton("I'm at the church: set the map here", Modifier.fillMaxWidth()) { viewModel.setChurchCenterHere() } }
            return@CareCardBox
        }
        // This phone's own prayer walks only (PrayerMapLocal); nothing is uploaded or read from others.
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val local = remember(ch.selectedId, center) { PrayerMapLocal.squares(ctx, ch.selectedId, center) }
        val squares = local.mapNotNull { (id, d) -> PrayerMap.parse(id)?.let { it to d.walks } }
        val maxWalks = squares.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
        Text("${squares.size} street ${if (squares.size == 1) "square" else "squares"} prayed over · ${PrayerMap.coverage(squares.size)}% of the area",
            color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Your own prayer walks, about 3 km around the church. Kept on your phone only.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(10.dp))
        val tint = ChurchTint
        val grid = NeutralOverlay(0.06f)
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.04f))
            .semantics { contentDescription = com.holysteps.app.i18n.tr("Prayer map: ${squares.size} squares prayed over") }) {
            val cell = size.width / PrayerMap.GRID
            for (i in 0..PrayerMap.GRID step 5) {
                drawLine(grid, Offset(i * cell, 0f), Offset(i * cell, size.height))
                drawLine(grid, Offset(0f, i * cell), Offset(size.width, i * cell))
            }
            squares.forEach { (sq, walks) ->
                val a = 0.35f + 0.65f * (walks.toFloat() / maxWalks)
                drawRect(tint.copy(alpha = a), Offset(sq.first * cell, sq.second * cell), Size(cell, cell))
            }
            // The church, in the middle.
            drawCircle(Color.White, radius = cell * 0.9f, center = Offset(size.width / 2, size.height / 2))
            drawCircle(tint, radius = cell * 0.6f, center = Offset(size.width / 2, size.height / 2))
        }
        Spacer(Modifier.height(10.dp))
        CareButton("Start a prayer walk", Modifier.fillMaxWidth()) { onNavigate("walk_live?venue=outdoor&prayer=1") }
        if (leader) TextButton(onClick = { viewModel.setChurchCenterHere() }, contentPadding = PaddingValues(0.dp)) {
            Text("Move the map to where I am", color = TextMuted, fontSize = 12.sp)
        }
    }
}

// ── 7. Pastor care (leaders only) ─────────────────────────────────────────────────────────────────────────────────

@Composable
fun PastorCareSection(viewModel: AppViewModel, leader: Boolean, onNavigate: (String) -> Unit) {
    if (!leader) return
    val entries by viewModel.pastorCheckIns.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadPastorCheckIns() }
    val weekStart = currentWeekStart()
    val answered = PastorCare.answeredThisWeek(entries, weekStart)
    val q = PastorCare.QUESTIONS[(SeasonDates.epochDay(weekStart) / 7 % PastorCare.QUESTIONS.size).toInt()]

    Spacer(Modifier.height(22.dp))
    CareLabel("For you, leader")
    Spacer(Modifier.height(10.dp))
    CareCardBox {
        Text("Only on your phone. Nobody else sees this.", color = TextSubtle, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        if (!answered) {
            Text(q, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PastorCare.ANSWERS.forEachIndexed { i, a -> CareButton(a, Modifier.fillMaxWidth(), filled = false) { viewModel.savePastorCheckIn(i) } }
            }
        } else {
            Text("Thank you for checking in this week.", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (PastorCare.runningLow(entries)) {
                Spacer(Modifier.height(6.dp))
                Text("You've said \"running on empty\" most weeks lately. Shepherds need shepherding too: who could you call today? If it ever feels like too much, please reach out to someone you trust or a counselor.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Pastors' circle", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("A small circle with pastors from other churches: check in, pray for one another. Start one and share its code.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(6.dp))
        CareButton("Start a pastors' circle", Modifier.fillMaxWidth(), filled = false) {
            viewModel.startPastorsCircle(); onNavigate(Screen.HabitCircles.route)
        }
    }
}
