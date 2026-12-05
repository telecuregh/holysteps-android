@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.components.lockedDim
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*

/**
 * Sleep: Bible sleep stories, kids' bedtime stories and night prayers (in Wellness mode, calm sleep stories, kids'
 * stories and wind-downs). Each opens in the Sanctuary player, which has the sleep timer and plays with the screen off.
 */
@Composable
fun SleepScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val faith = state.user.contentMode.isFaith
    val full = state.user.canUse(Feature.SANCTUARY_FULL)
    val wear = state.wearForInsights()
    val insight = remember(wear, state.sleepListenDays) {
        wear?.let { SleepLibrary.insight(it.sleepByDay, state.sleepListenDays, todayString()) }
    }
    fun open(j: SanctuaryJourney) {
        if (!(j.premium && !full)) onNavigate("sanctuary/${j.id}")   // locked stories are grayed out and can't be tapped
    }

    // Kids' stories added in the console, played natively in the Sanctuary player (recorded audio path).
    val context = LocalContext.current
    var libKids by remember { mutableStateOf<List<ContentLibrary.Item>>(emptyList()) }
    LaunchedEffect(Unit) { libKids = ContentLibrary.catalog(context, "kids_story") }
    val kinds = listOf(
        SleepKind.STORY to (if (faith) "Bible stories" else "Stories"),
        SleepKind.NIGHT to (if (faith) "Night prayers" else "Wind-downs"),
        SleepKind.KIDS to "Kids",
    )
    var sleepTab by rememberSaveable { mutableIntStateOf(0) }
    var kindName by rememberSaveable { mutableStateOf(SleepKind.STORY.name) }
    val kind = SleepKind.valueOf(kindName)

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item { com.holysteps.app.ui.components.ScreenPhoto(if (faith) com.holysteps.app.R.drawable.screen_sleep else com.holysteps.app.R.drawable.screen_calm) }
        item {
            Column(
                Modifier.fillMaxWidth()
                    .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)
            ) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(10.dp))
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    glow = HarmonyRingMind,
                    warm = true
                ) {
                    Text("🌙 SLEEP", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Sleep", color = TextPrimary, fontSize = 26.sp,
                        fontWeight = FontWeight.Light, modifier = Modifier.semantics { heading() })
                    HarmonyItalicAccent(
                        text = "rest in quiet peace",
                        fontSize = 19,
                        textAlign = TextAlign.Start
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        (if (faith) "Calm retellings of the Bible's quietest nights, prayers for the end of the day, and bedtime stories for kids. "
                        else "Slow stories, gentle wind-downs and bedtime stories for kids. ") +
                            "Read by Grace, with soft sound behind her. They keep playing with the screen off, and the sleep timer in the player fades everything out.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }
            }
        }

        // Three tabs keep the screen short: the stories, the sounds, and waking and tracking.
        item(key = "tabs") {
            Box(Modifier.padding(top = 4.dp)) { com.holysteps.app.ui.components.SubTabs(listOf("Stories", "Sounds", "Wake & track"), sleepTab, { sleepTab = it }) }
        }
        if (sleepTab == 0) {
        // Tonight: one story chosen for the person (a new one each night, never one heard lately).
        item(key = "tonight") {
            val pool = remember(faith, full) { SleepLibrary.list(SleepKind.STORY, faith).let { all -> if (full) all else all.filter { !it.premium }.ifEmpty { all } } }
            val tonight = remember(pool) { ListenPlanner.pickForToday(context, pool) }
            if (tonight != null) {
                GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clickable { open(tonight) }, glow = HarmonyRingMind, warm = true) {
                    Text("TONIGHT", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tonight.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(tonight.subtitle, color = TextSecondary, fontSize = 13.sp, maxLines = 2, lineHeight = 17.sp)
                            Text("${tonight.minutesLabel} · read by Grace", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        Text("▶", color = HarmonyAccent, fontSize = 26.sp, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }

        // One kind at a time, so the list stays short and clear.
        item(key = "kinds") {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                kinds.forEach { (k, label) ->
                    val on = k == kind
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (on) HarmonyRingMind.copy(alpha = 0.28f) else BgSurface)
                        .border(1.dp, if (on) HarmonyRingMind else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                        .clickable { kindName = k.name }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
        items(SleepLibrary.list(kind, faith).sortedBy { if (!it.premium || full) 0 else 1 }, key = { it.id }) { j ->
            SleepRow(j, locked = j.premium && !full, played = j.id in state.audioSessionCompleted) { open(j) }
        }
        if (kind == SleepKind.KIDS) {
            items(libKids, key = { "libkids_${it.id}" }) { item ->
                val j = remember(item.id) { SanctuaryExternal.journeyFor(context, item) }
                SleepRow(j, locked = j.premium && !full, played = j.id in state.audioSessionCompleted) { open(j) }
            }
            item {
                Text("🧸 Kids profiles: a safe space for each child ›", color = HarmonyAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp).clip(RoundedCornerShape(8.dp)).clickable { onNavigate("kids") }.padding(vertical = 6.dp))
            }
        }

        }
        if (sleepTab == 1) {
            item { FallAsleepSoundsCard() }
            item { SleepSoundsCard(insightsUnlocked = state.user.canUse(Feature.WEARABLE_INSIGHTS), onUnlock = { viewModel.showPaywall(PaywallReason.WEARABLE_INSIGHTS) }) }
        }
        if (sleepTab == 2) {
        item { WakeAlarmCard(faith = faith, onOpen = { onNavigate("wake_alarm") }, modifier = Modifier.padding(vertical = 8.dp)) }
        item {
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), glow = HarmonyRingMind) {
                Text("⌚ Does it help you sleep?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        insight != null && insight.diffMin >= 10 ->
                            "On nights with a story you slept ${hoursMinutes(insight.withMin)}, about ${insight.diffMin} minutes more than other nights (${hoursMinutes(insight.withoutMin)}). " +
                                "Based on ${insight.withNights + insight.withoutNights} nights from your ring or watch."
                        insight != null && insight.diffMin <= -10 ->
                            "On nights with a story you slept ${hoursMinutes(insight.withMin)}, compared with ${hoursMinutes(insight.withoutMin)} on other nights. " +
                                "Try starting a little earlier, or turn on the sleep timer."
                        insight != null ->
                            "Your sleep is about the same with or without a story (${hoursMinutes(insight.withMin)} vs ${hoursMinutes(insight.withoutMin)}). Keep going and see how it changes."
                        wear != null ->
                            "Listen on a few nights, and your ring or watch will show whether you sleep longer after a story. On a short night, tomorrow's plan is gentler."
                        else ->
                            "Connect a ring or watch and HolySteps will show whether you sleep longer on nights with a story."
                    },
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
                )
                if (wear == null) {
                    Spacer(Modifier.height(6.dp))
                    Text("Connect a ring or watch ›", color = HarmonyAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onNavigate("health_connect") }.padding(vertical = 4.dp))
                }
            }
        }
        }

        if (sleepTab == 0) item {
            Text(
                if (full) "Every story is yours with your plan." else "A few are free. The whole library comes with the ${Feature.SANCTUARY_FULL.planLabel(faith)} plan.",
                color = TextSubtle, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )
        }
    }
}

@Composable
private fun SleepRow(j: SanctuaryJourney, locked: Boolean, played: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .then(if (locked) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.SANCTUARY, dimAll = false) else Modifier.clickable(onClick = onClick)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Locked: the picture and words are grayed out; the lock label on the right stays fully readable.
        val dim = if (locked) Modifier.lockedDim() else Modifier
        Box(
            dim.size(44.dp).clip(RoundedCornerShape(12.dp))
                .background(HarmonyRingMind.copy(alpha = 0.16f))
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(if (j.moment == SanctuaryMoment.KIDS) "🧸" else j.soundscape.emoji, fontSize = 20.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).then(dim)) {
            Text(j.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(j.subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(j.minutesLabel, color = TextSubtle, fontSize = 11.sp)
            Text(
                when { locked -> Feature.SANCTUARY_FULL.lockLabel(); played -> "✓"; !j.premium -> "Free"; else -> "" },
                color = if (!j.premium && !locked && !played) HarmonyRingBody.readable() else HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/** Sounds to fall asleep to: rain, ocean, a stream, white noise… made live on the phone, with a timer that fades out. */
@Composable
private fun FallAsleepSoundsCard() {
    val context = LocalContext.current
    val noise by com.holysteps.app.audio.BabyNoise.state.collectAsState()
    val mine = noise.playing && !noise.forBaby
    var sound by rememberSaveable { mutableStateOf(Soundscape.RAIN.name) }
    val picked = Soundscape.valueOf(sound)
    var minutes by rememberSaveable { mutableIntStateOf(60) }
    var volume by rememberSaveable { mutableFloatStateOf(0.5f) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(mine) { while (mine) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(15_000) } }
    val timers = listOf(15, 30, 60, com.holysteps.app.audio.BabyNoise.ALL_NIGHT_MINUTES)

    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), glow = HarmonyRingMind) {
        Text("🎧 Sounds to fall asleep to", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        Text("Rain, waves or a soft hum. They keep playing with the screen off and fade out when the timer ends.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            com.holysteps.app.audio.BabyNoise.ADULT_SOUNDS.forEach { s ->
                SoundPill("${s.emoji} ${s.labelFor(LocalContentMode.current)}", selected = picked == s) {
                    sound = s.name
                    if (mine) com.holysteps.app.audio.BabyNoise.setAdultSound(s)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Play for", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            timers.forEach { m ->
                SoundPill(if (m == com.holysteps.app.audio.BabyNoise.ALL_NIGHT_MINUTES) "All night" else if (m < 60) "$m min" else "${m / 60} h",
                    selected = minutes == m, modifier = Modifier.weight(if (m == com.holysteps.app.audio.BabyNoise.ALL_NIGHT_MINUTES) 1.35f else 1f), tight = true) { minutes = m }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Volume", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        androidx.compose.material3.Slider(
            value = volume,
            onValueChange = { volume = it; if (mine) com.holysteps.app.audio.BabyNoise.setVolume(it) },
            valueRange = 0.05f..com.holysteps.app.audio.BabyNoise.ADULT_MAX_VOLUME
        )
        if (mine) {
            val left = noise.endsAtMs - now
            Text(
                if (left <= 0) "Fading out…"
                else if (minutes == com.holysteps.app.audio.BabyNoise.ALL_NIGHT_MINUTES) "Playing · stops by morning"
                else (left / 60_000L).toInt().coerceAtLeast(1).let { m -> if (m < 60) "Playing · fades out in $m min" else "Playing · fades out in ${m / 60} h ${m % 60} min" },
                color = TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            SoundPill("Stop", selected = false, modifier = Modifier.fillMaxWidth()) { com.holysteps.app.audio.BabyNoise.stop(context) }
        } else {
            SoundPill("▶ Play", selected = true, modifier = Modifier.fillMaxWidth()) {
                com.holysteps.app.audio.BabyNoise.start(context, picked, volume, minutes, forBaby = false)
            }
        }
        Text("Tip: start a sound, then a sleep story. The story plays over it.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun SoundPill(label: String, selected: Boolean, modifier: Modifier = Modifier, tight: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) HarmonyRingMind.copy(alpha = 0.28f) else BgSurface)
            .border(1.dp, if (selected) HarmonyRingMind else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = if (tight) 4.dp else 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = TextPrimary, fontSize = if (tight) 12.sp else 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
}
