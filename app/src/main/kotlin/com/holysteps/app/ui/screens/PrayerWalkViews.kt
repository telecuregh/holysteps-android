package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.Feature
import com.holysteps.app.data.PrayedPlace
import com.holysteps.app.data.PrayerLive
import com.holysteps.app.data.PrayerLog
import com.holysteps.app.data.PrayerStatus
import com.holysteps.app.data.PrayerWalkLive
import com.holysteps.app.data.PrayerWords
import com.holysteps.app.data.canUse
import com.holysteps.app.data.planLabel
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

// The Prayer walk map's three places on screen: the switch when you set up a walk, the prayer while you walk, and the
// list on the walk's summary. In Wellness mode the same feature is the Kindness walk map, with kind wishes.

private val PrayerAccent = Color(0xFF8B5CF6)

/** The way in, on the Walk tab: opens the walk setup with the Prayer walk map on (or the plans, when it isn't included). */
@Composable
internal fun PrayerWalkMapCard(state: AppState, modifier: Modifier = Modifier, onLocked: () -> Unit, onOpen: () -> Unit) {
    val faith = com.holysteps.app.data.fitnessFaithFull(state)   // Faith in Fitness: prayers only at Full
    val locked = !state.user.canUse(Feature.PRAYER_WALK_MAP)
    val n = state.prayerPlacesTotal
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .then(if (locked) Modifier.lockedLook() else Modifier.clickable { onOpen() }),
        glow = HarmonyRingFaith,
        warm = true
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (faith) "🙏" else "💛", fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(PrayerWords.featureName(faith), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    when {
                        n > 0 && faith -> "%,d places prayed for so far. Walk and pray for your neighborhood.".format(n)
                        n > 0 -> "%,d kind wishes so far. Walk and wish your neighborhood well.".format(n)
                        faith -> "Walk and pray for what you pass: schools, hospitals, churches and your neighbors' streets."
                        else -> "Walk and send a kind wish to what you pass: schools, hospitals, parks and your neighbors' streets."
                    },
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp
                )
                if (locked) Text("🔒 ${Feature.PRAYER_WALK_MAP.planLabel(faith)} plan", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("▶", color = HarmonyAccent, fontSize = 20.sp)
        }
    }
}

/** Prayer walk map on or off for this walk, and reading prayers aloud. Outdoor walks only (it needs GPS). */
@Composable
internal fun PrayerWalkToggle(state: AppState, on: Boolean, onChange: (Boolean) -> Unit, onAloud: (Boolean) -> Unit, onLocked: () -> Unit) {
    val faith = com.holysteps.app.data.fitnessFaithFull(state)   // Faith in Fitness: prayers only at Full
    val locked = !state.user.canUse(Feature.PRAYER_WALK_MAP)
    GlassCard(Modifier.fillMaxWidth().then(if (locked) Modifier.lockedLook() else Modifier), color = PrayerAccent.copy(alpha = if (on && !locked) 0.14f else 0.06f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (faith) "🙏" else "💛", fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(PrayerWords.featureName(faith), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    if (faith) "A short prayer for each place you pass: schools, hospitals, churches and your neighbors' streets."
                    else "A kind wish for each place you pass: schools, hospitals, parks and your neighbors' streets.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
                )
                if (locked) Text("🔒 ${Feature.PRAYER_WALK_MAP.planLabel(faith)} plan", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Switch(checked = on && !locked, enabled = !locked, onCheckedChange = { want -> onChange(want) })
        }
        if (on && !locked) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (faith) "Read prayers aloud" else "Read them aloud", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Even with the screen off. Music just dips while one is read.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
                }
                Switch(checked = state.prayerAloud, onCheckedChange = onAloud)
            }
            Spacer(Modifier.height(6.dp))
            Text("Only the map square around you (about 2 km) is looked up to find the places. Your route stays on your phone.",
                color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

private fun waitingLine(status: PrayerStatus, faith: Boolean): String = when (status) {
    PrayerStatus.WAITING_GPS -> "Finding where you are…"
    PrayerStatus.LOADING -> "Looking up the places around you…"
    PrayerStatus.READY -> if (faith) "Walk on. A prayer will come up as you pass a school, a hospital, a church or a neighbor's street."
        else "Walk on. A kind wish will come up as you pass a school, a hospital, a park or a neighbor's street."
    PrayerStatus.OFFLINE -> if (faith) "Places can't be looked up right now, so you'll get a prayer for the homes around you every few minutes."
        else "Places can't be looked up right now, so you'll get a kind wish for the homes around you every few minutes."
}

/** The prayer for what you are passing now (or what happens next), with read-aloud and read-again. */
@Composable
internal fun PrayerNowCard(p: PrayerLive) {
    val faith = p.faith
    GlassCard(Modifier.fillMaxWidth(), color = PrayerAccent.copy(alpha = 0.12f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${if (faith) "🙏" else "💛"} ${PrayerWords.featureName(faith)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.weight(1f).semantics { heading() })
            if (p.prayed.isNotEmpty()) Text(if (faith) "${p.prayed.size} prayed for" else "${p.prayed.size} so far", color = TextMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        val m = p.latest
        if (m == null) {
            Text(waitingLine(p.status, faith), color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        } else {
            Row(verticalAlignment = Alignment.Top) {
                Text(m.kind.emoji, fontSize = 26.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.title, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(m.text, color = TextSecondary, fontSize = 14.sp, lineHeight = 21.sp)
                }
            }
            if (p.status == PrayerStatus.OFFLINE) {
                Spacer(Modifier.height(6.dp))
                Text("Places can't be looked up right now. The homes around you are still prayed for.".let {
                    if (faith) it else "Places can't be looked up right now. The homes around you still get a kind wish."
                }, color = TextSubtle, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(if (p.aloud) "🔊 Reading aloud" else "🔈 Read aloud", if (p.aloud) GreenPrimary else Color(0xFF94A3B8),
                onClick = { PrayerWalkLive.setAloud(!p.aloud) })
            if (m != null) Chip("↻ Read it again", PrayerAccent, onClick = { PrayerWalkLive.repeat() })
        }
    }
}

/** On a finished walk: every place prayed for, with its prayer a tap away. */
@Composable
internal fun PrayerWalkSummaryCard(list: List<PrayedPlace>, faith: Boolean) {
    val ctx = LocalContext.current
    val timeFmt = remember { android.text.format.DateFormat.getTimeFormat(ctx) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    GlassCard(Modifier.fillMaxWidth(), color = PrayerAccent.copy(alpha = 0.08f)) {
        Text(if (faith) "🙏 Your prayer walk" else "💛 Your kindness walk", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(4.dp))
        Text(PrayerLog.sentence(list, faith), color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(8.dp))
        val shown = if (showAll || list.size <= 12) list else list.take(10)
        shown.forEachIndexed { i, p ->
            var open by remember(i, p.atMs) { mutableStateOf(false) }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = p.text.isNotBlank()) { open = !open }
                    .padding(vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.kind.emoji, fontSize = 18.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(p.title, color = TextPrimary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(timeFmt.format(java.util.Date(p.atMs)), color = TextMuted, fontSize = 12.sp)
                }
                if (open) Text(p.text, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(start = 26.dp, top = 4.dp))
            }
        }
        if (shown.size < list.size) {
            Text("Show all ${list.size}", color = PrayerAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showAll = true }.padding(vertical = 6.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(if (faith) "Tap a place to read its prayer again." else "Tap a place to read its wish again.", color = TextSubtle, fontSize = 11.sp)
    }
}
