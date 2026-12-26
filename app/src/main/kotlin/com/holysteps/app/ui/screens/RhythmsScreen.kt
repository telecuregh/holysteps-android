package com.holysteps.app.ui.screens

import com.holysteps.app.data.sealedPrefs
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Rhythm = Color(0xFF8B5CF6)

@Composable
internal fun rememberAnalysis(state: AppState, withFindings: Boolean): Rhythms.Analysis? {
    val ctx = LocalContext.current
    val version by Rhythms.version.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(5 * 60_000L); tick++ } }
    val a by produceState<Rhythms.Analysis?>(null, version, tick, state.activityLog.size, state.walkRecords.size) {
        value = withContext(Dispatchers.Default) { runCatching { Rhythms.analyze(ctx, state, withFindings) }.getOrNull() }
    }
    return a
}

private fun timeLine(r: RhythmsLogic.Routine): String =
    "Usually around ${RhythmsLogic.clock(r.minute)}, ${r.pattern.label}"

/**
 * Home, daytime: what this person usually does about now, as shortcuts in their own row (copies: nothing on Home
 * moves), plus one offer at most a day to turn a steady routine into a reminder. Shows nothing until something is
 * learned, so a new user sees Home exactly as before.
 */
@Composable
fun RhythmsNowRow(state: AppState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val a = rememberAnalysis(state, withFindings = false) ?: return
    val offer = Rhythms.offer(a)
    if (a.now.isEmpty() && offer == null) return
    Column(modifier) {
        if (a.now.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("For you now", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Your rhythms ›", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onNavigate("rhythms") }.padding(6.dp))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                a.now.forEach { r ->
                    val l = Rhythms.label(r.key) ?: return@forEach
                    Column(Modifier.widthIn(min = 132.dp, max = 180.dp).clip(RoundedCornerShape(14.dp)).background(Rhythm.copy(alpha = 0.14f))
                        .border(1.dp, Rhythm.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).clickable { onNavigate(l.route) }.padding(12.dp)) {
                        Text("${l.emoji} ${com.holysteps.app.i18n.tr(l.title)}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Usually ${RhythmsLogic.clock(r.minute)}", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }
        com.holysteps.app.ui.components.ReminderPermissionBanner(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), channelId = com.holysteps.app.data.ReminderChannels.RHYTHMS, needExact = true)
        if (offer != null) {
            val l = Rhythms.label(offer.key)
            if (l != null) Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
                .border(1.dp, Rhythm.copy(alpha = 0.3f), RoundedCornerShape(14.dp)).padding(14.dp)) {
                Text("🔔 ${l.emoji} ${com.holysteps.app.i18n.tr(l.title)}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("You've done this around ${RhythmsLogic.clock(offer.minute)} on ${offer.days} of the last 28 days. Want a gentle reminder then?",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { Rhythms.remind(ctx, offer) }, shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Rhythm, contentColor = Color.White)) { Text("Yes, remind me", color = Color.White) }
                    TextButton(onClick = { Rhythms.decline(ctx, offer.id) }) { Text("No thanks", color = TextMuted) }
                }
            }
        }
    }
}

/** Everything HolySteps has learned about this person's days, on this phone, with every control to change it. */
@Composable
fun RhythmsScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val a = rememberAnalysis(state, withFindings = true)
    var confirmErase by remember { mutableStateOf(false) }
    var testTaps by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(BgDark)) {
        CareHeader("YOUR RHYTHMS", "What HolySteps has learned", Rhythm, onBack)
        if (a == null) return@Column
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 40.dp)) {
            CareCard(tint = Rhythm, modifier = Modifier.clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { testTaps++ }) {
                Text("Learned on this phone, from how you use HolySteps and what your phone already notices: walks, sleep and screen time. It never leaves your phone and only you see it.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Learn my rhythms", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Switch(checked = a.on, onCheckedChange = { Rhythms.setOn(ctx, it) })
                }
                // Debug builds only: seven taps on this card reveal sample data (three weeks of routines). Release builds
                // never show it, so nobody's real history can be mixed with made-up days.
                if (com.holysteps.app.BuildConfig.DEBUG && testTaps >= 7) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { Rhythms.seedSample(ctx); testTaps = 0 }, shape = RoundedCornerShape(12.dp)) { Text("Fill 3 weeks of sample data") }
                }
            }
            Spacer(Modifier.height(16.dp))

            if (a.routines.isEmpty()) {
                CareCard {
                    CareTitle("Still learning")
                    val d = a.daysLearned.coerceAtMost(RhythmsLogic.MIN_DAYS)
                    Text("Use HolySteps the way you normally would. A routine shows up here once you've done something around the same time on ${RhythmsLogic.MIN_DAYS} of the last 4 weeks. ($d of ${RhythmsLogic.MIN_DAYS} days so far.)",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                }
            } else {
                Text("Your day", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
                a.routines.forEach { r -> RoutineCard(r, a.settings.reminders[r.id], onOpen = { Rhythms.label(r.key)?.let { onNavigate(it.route) } }); Spacer(Modifier.height(8.dp)) }
                Text("Habits took about 66 days on average to feel automatic in research at University College London, anywhere from 18 to 254. Missing a day now and then makes little difference.",
                    color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            }

            a.sleep?.let { s ->
                Spacer(Modifier.height(16.dp))
                CareCard {
                    CareTitle("🌙 Sleep")
                    Text("Usually asleep around ${RhythmsLogic.clock(s.bedMinute)} and up around ${RhythmsLogic.clock(s.wakeMinute)} (${s.nights} nights).",
                        color = TextPrimary, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    Text(if (s.bedSpreadMin <= 45) "Your bedtime is steady. Keeping it that way helps your body clock."
                        else "Your bedtime moves by about ${s.bedSpreadMin} minutes from night to night. A steadier bedtime, even on weekends, helps your body clock.",
                        color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            a.screenAvgMin?.let { m ->
                Spacer(Modifier.height(12.dp))
                CareCard {
                    CareTitle("📱 Screen time")
                    Text("About ${m / 60}h ${m % 60}m a day on your phone over the last 4 weeks${if (a.lateNights > 0) ", with late-night use on ${a.lateNights} nights" else ""}.",
                        color = TextPrimary, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            if (a.findings.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("What seems to help you", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
                a.findings.forEach { f ->
                    CareCard {
                        Text("${f.emoji} ${f.title}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(f.detail, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
                        Text(f.evidence, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            if (a.favorites.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("What you use most", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    a.favorites.mapNotNull { Rhythms.label(it) }.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { l ->
                                Text("${l.emoji} ${com.holysteps.app.i18n.tr(l.title)}", color = TextPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(BgSurface).clickable { onNavigate(l.route) }.padding(12.dp))
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            TextButton(onClick = { confirmErase = true }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Erase what HolySteps has learned", color = Color(0xFFF87171)) }
        }
    }
    if (confirmErase) AlertDialog(
        onDismissRequest = { confirmErase = false }, containerColor = SolidSurface,
        title = { Text("Erase what HolySteps has learned?", color = TextPrimary) },
        text = { Text("Your learned routines and rhythm reminders are removed from this phone. Your walks, journal, check-ins and everything else stay.", color = TextSecondary) },
        confirmButton = { TextButton(onClick = { Rhythms.eraseAll(ctx); confirmErase = false }) { Text("Erase", color = Color(0xFFF87171)) } },
        dismissButton = { TextButton(onClick = { confirmErase = false }) { Text("Cancel") } })
}

@Composable
private fun RoutineCard(r: RhythmsLogic.Routine, reminder: Rhythms.Reminder?, onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val l = Rhythms.label(r.key) ?: return
    var menu by remember { mutableStateOf(false) }
    CareCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
                Text("${l.emoji} ${com.holysteps.app.i18n.tr(l.title)}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(timeLine(r), color = TextSecondary, fontSize = 12.sp)
                Text("${r.days} of the last 28 days · varies by about ${r.spreadMin} min", color = TextMuted, fontSize = 11.sp)
            }
            Box {
                Text("⋯", color = TextMuted, fontSize = 20.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { menu = true }.padding(horizontal = 10.dp, vertical = 4.dp))
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Forget this") }, onClick = { menu = false; Rhythms.hide(ctx, r.id) })
                }
            }
        }
        // Progress toward a habit that feels automatic (about 66 days on average).
        val p = (r.habitDays / RhythmsLogic.HABIT_DAYS.toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = Rhythm, trackColor = NeutralOverlay(0.08f))
        Text(if (r.habitDays >= RhythmsLogic.HABIT_DAYS) "A settled habit" else "Day ${r.habitDays} of about ${RhythmsLogic.HABIT_DAYS} to feel automatic",
            color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                reminder == null -> TextButton(onClick = { Rhythms.remind(ctx, r) }) { Text("🔔 Remind me around ${RhythmsLogic.clock((r.minute - 10 + 1440) % 1440)}", color = PurpleText) }
                reminder.paused -> {
                    Text("Reminder paused: the last few went unused.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { Rhythms.resume(ctx, r.id) }) { Text("Turn back on", color = PurpleText) }
                }
                else -> {
                    Text("🔔 Reminder on", color = Rhythm, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { Rhythms.stopReminder(ctx, r.id) }) { Text("Turn off", color = TextMuted) }
                }
            }
        }
    }
}

/**
 * Home's "For you": what HolySteps has learned about this person, on this phone, kept to one small block so Home
 * stays calm. The things they usually do about now (one tap each), a reminder offer when a routine is steady, and
 * the strongest thing their own days show (WholeYou), with what they could try. Until there's enough to go on it
 * says how far along the learning is and offers the quickest way to teach it: a 10-second check-in.
 */
@Composable
fun HomeForYou(state: AppState, onNavigate: (String) -> Unit, onCheckIn: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val a = rememberAnalysis(state, withFindings = true) ?: return
    if (!a.on) return
    val offer = Rhythms.offer(a)
    val finding = a.findings.firstOrNull { it.lever } ?: a.findings.firstOrNull()
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (a.now.isNotEmpty()) "For you now" else "For you", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            Text("About you ›", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onNavigate("about_you") }.padding(6.dp))
        }
        if (a.now.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                a.now.take(3).forEach { r ->
                    val l = Rhythms.label(r.key) ?: return@forEach
                    Column(Modifier.widthIn(min = 132.dp, max = 180.dp).clip(RoundedCornerShape(14.dp)).background(Rhythm.copy(alpha = 0.14f))
                        .border(1.dp, Rhythm.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).clickable { onNavigate(l.route) }.padding(12.dp)) {
                        Text("${l.emoji} ${com.holysteps.app.i18n.tr(l.title)}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Usually ${RhythmsLogic.clock(r.minute)}", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }
        val card = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .border(1.dp, Rhythm.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
        when {
            finding != null -> Column(card.clickable { onNavigate("about_you") }.padding(14.dp)) {
                Text("WHAT YOUR DAYS SHOW · ${finding.confidence.label.uppercase()}", color = PurpleText, fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Text("${finding.emoji} ${finding.title}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp))
                Text(finding.detail, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp))
                finding.suggestion?.let {
                    Text("Try: $it", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Text("Learned on this phone only · see everything ›", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
            offer == null && a.now.isEmpty() -> Column(card.padding(14.dp)) {
                Text("Getting to know you", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(if (a.daysLearned <= 1) "Use HolySteps as you normally do and check in once a day. In about a week, what helps you, your routines and your best times show up right here."
                     else "Day ${a.daysLearned} of learning. Keep checking in: the more days it sees, the more it can tell you about what helps you.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onCheckIn, shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Rhythm, contentColor = Color.White)) { Text("Check in (10 sec)", color = Color.White) }
                    TextButton(onClick = { onNavigate("about_you") }) { Text("About you", color = PurpleText) }
                }
            }
            else -> {}
        }
        com.holysteps.app.ui.components.ReminderPermissionBanner(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), channelId = com.holysteps.app.data.ReminderChannels.RHYTHMS, needExact = true)
        if (offer != null) {
            val l = Rhythms.label(offer.key)
            if (l != null) Column(card.padding(14.dp)) {
                Text("🔔 ${l.emoji} ${com.holysteps.app.i18n.tr(l.title)}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("You've done this around ${RhythmsLogic.clock(offer.minute)} on ${offer.days} of the last 28 days. Want a gentle reminder then?",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { Rhythms.remind(ctx, offer) }, shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Rhythm, contentColor = Color.White)) { Text("Yes, remind me", color = Color.White) }
                    TextButton(onClick = { Rhythms.decline(ctx, offer.id) }) { Text("No thanks", color = TextMuted) }
                }
            }
        }
    }
}

/**
 * Home's "Your shortcuts": the six things this person actually uses most (Rhythms favorites: the last four weeks,
 * recent use counting more), and until there's history, what they picked in "What brings you here?". The list is
 * worked out once a day and kept, so nothing on Home moves around while they use it.
 */
@Composable
fun HomeShortcuts(state: AppState, onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val a = rememberAnalysis(state, withFindings = false)
    val pinned = visionPinned()
    if (a?.on != true && !pinned) return
    val available = remember(state.user.contentMode, state.user.gender, state.aiFeaturesOn, TeenMode.isTeen) {
        FeatureSearch.catalog(state.user.contentMode.isFaith, state.user.gender != UserGender.MALE)
            .filter { state.aiFeaturesOn || it.route != "chat" }.map { it.route }.toSet()
    }
    val keys = if (a?.on == true) remember(a.favorites) { shortcutKeys(ctx, state, a) } else emptyList()
    // Settings pages (such as "Home screen widget") are not somewhere to jump to from Home, so they are left out.
    val items = keys.mapNotNull { k -> Rhythms.label(k)?.let { k to it } }.filter { it.second.route in available && it.second.route != "profile" && it.second.route != "home" }.take(if (pinned) 4 else 5)
    if (items.isEmpty() && !pinned) return
    // Small icons for what this person really does often, learned on this phone. Nothing is shown until there is.
    val rich = RichLook
    val light = IsLightTheme
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("Your usual", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { (_, l) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable {
                    Rhythms.recordOpen(ctx, l.route); onNavigate(l.route)
                }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    // Rich: a navy (or warm sand) circle with a faint gold rim.
                    Box(Modifier.size(40.dp).then(if (rich) Modifier.richCircle(light) else Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.08f))),
                        contentAlignment = Alignment.Center) { com.holysteps.app.ui.components.EmojiLineIcon(l.emoji, route = l.route, tint = GoldText, size = 19.dp) }
                    Spacer(Modifier.height(4.dp))
                    Text(com.holysteps.app.i18n.tr(l.title), color = TextSecondary, fontSize = 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
            if (pinned) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    VisionBoardLauncher(state) { show ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = show)
                            .padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(40.dp).then(if (rich) Modifier.richCircle(light) else Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.08f))),
                                contentAlignment = Alignment.Center) { EmojiLineIcon("🎯", tint = GoldText, size = 19.dp) }
                            Spacer(Modifier.height(4.dp))
                            Text("Vision Board", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
                        }
                    }
                }
            }
            repeat((5 - items.size - (if (pinned) 1 else 0)).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun shortcutKeys(ctx: android.content.Context, state: AppState, a: Rhythms.Analysis?): List<String> {
    val p = ctx.applicationContext.sealedPrefs("home_shortcuts")
    val today = java.time.LocalDate.now().toString()
    val kept = p.getString("list", null)?.split(',')?.filter { it.isNotBlank() }.orEmpty()
    if (p.getString("day", "") == today && kept.isNotEmpty()) return kept
    if (a == null) return kept
    // Only what the person really uses; the app never fills the row with its own picks.
    val out = a.favorites.distinct().filter { it != "open:sermon_topics" && it != "open:bible_sermons" }
        .filter { Rhythms.label(it) != null }.distinctBy { Rhythms.label(it)?.route }.take(5)
    p.edit().putString("day", today).putString("list", out.joinToString(",")).apply()
    return out
}
