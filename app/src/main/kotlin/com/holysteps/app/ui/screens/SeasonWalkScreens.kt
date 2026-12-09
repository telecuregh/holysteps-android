package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import androidx.compose.ui.text.style.TextAlign
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.components.ProgressBar
import com.holysteps.app.ui.theme.*

private val Gold = Color(0xFFFBBF24)
private val Night = Color(0xFF1E1B4B)

/** The text and link people share to invite someone onto the walk. */
internal fun seasonInviteText(walk: SeasonWalk): String =
    "I'm walking to ${walk.destination} this ${walk.season} with HolySteps: ${walk.dayCount} days from ${SeasonDates.longDay(walk.start)}, " +
        "a verse and a prayer each day, and every step counts. " +
        (if (walk.freeDays > 0) "The first ${walk.freeDays} days are free. " else "It's free. ") +
        "Walk with me: ${seasonLink(walk)}"

/** Lent's walk links to the app's download page, tagged so the website can count Lent invites; the others to the season's section. */
internal fun seasonLink(walk: SeasonWalk): String =
    if (walk.season == "Lent") "https://holysteps.org/get?utm_source=app&utm_medium=share&utm_campaign=season&utm_content=lent"
    else "https://holysteps.org/#${walk.siteAnchor}"

/** The day's progress to share during a season walk: which day, how far along the road, and the link. */
internal fun seasonProgressText(walk: SeasonWalk, day: Int, km: String): String =
    "Day $day of ${walk.dayCount} on the ${walk.title} this ${walk.season}: $km walked and prayed so far with HolySteps. Walk with me: ${seasonLink(walk)}"

internal fun shareSeasonProgress(ctx: android.content.Context, walk: SeasonWalk, day: Int, km: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, seasonProgressText(walk, day, km))
    try { ctx.startActivity(Intent.createChooser(send, com.holysteps.app.i18n.tr("Share your progress")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
}

internal fun shareSeasonWalk(ctx: android.content.Context, walk: SeasonWalk) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr(seasonInviteText(walk)))
    try { ctx.startActivity(Intent.createChooser(send, com.holysteps.app.i18n.tr("Invite someone to walk with you")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
}

/** The season walk's neutral twin for Faith in Fitness "Fitness only": the same goal and progress, plain wording. */
@Composable
private fun SeasonNeutralCard(emoji: String, dayCount: Int, dayNumber: Int, km: Double, routeKm: Double, fraction: Float, unit: DistanceUnit, onOpen: () -> Unit) {
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable { onOpen() }, glow = HarmonyGoldButton, warm = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Seasonal step journey", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Day $dayNumber of $dayCount", color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("${unit.valueText(km)} / ${unit.compactText(routeKm)}", color = TextMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        ProgressBar(progress = fraction, color = HarmonyGoldButton, modifier = Modifier.fillMaxWidth())
    }
}

/** On Home, in Faith mode, from three weeks before the season walk until two weeks after it. */
@Composable
fun SeasonHomeCard(state: AppState, onOpen: (String) -> Unit, todayOverride: String? = null) {
    if (!state.user.contentMode.isFaith) return
    val today = todayOverride ?: remember(state.todaySteps / 500, state.planClock) { todayString() }
    val walk = SeasonWalks.current(today, state.user.faithTradition == FaithTradition.ORTHODOX) ?: return
    val p = SeasonWalks.progress(walk, state.stepHistory, state.todaySteps, today)
    // Faith in Fitness: the season walk is promoted only at Full. Once it has started it keeps its goal; with Fitness
    // only it shows just the distance, without the day's reading or prayer.
    val fitLevel = state.fitnessFaith()
    if (!p.started && fitLevel != FitnessFaith.FULL) return
    if (fitLevel == FitnessFaith.OFF) {
        // Fitness only: the neutral card while it runs, and nothing once the season is over (never the faith card).
        if (!p.ended) SeasonNeutralCard(SEASON_NEUTRAL_EMOJI, walk.dayCount, p.dayNumber, p.km.coerceAtMost(walk.routeKm), walk.routeKm, p.fraction, state.user.distanceUnit) { onOpen("season/${walk.id}") }
        return
    }
    val unit = state.user.distanceUnit
    val ctx = LocalContext.current
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clickable { onOpen("season/${walk.id}") },
        glow = HarmonyRingFaith,
        warm = true
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(walk.emoji, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(walk.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    when {
                        !p.started -> "${walk.season} · starts ${SeasonDates.longDay(walk.start)}"
                        p.ended -> if (p.arrived) "You reached ${walk.destination}! 🎉" else "${walk.season} is over · thank you for walking"
                        else -> "${walk.season} · day ${p.dayNumber} of ${walk.dayCount}"
                    },
                    color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                )
            }
            if (p.started) Text("${unit.valueText(p.km.coerceAtMost(walk.routeKm))} / ${unit.compactText(walk.routeKm)}", color = TextMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (!p.started) {
            Text(
                "${walk.pitch}: ${walk.dayCount} days, a verse and a prayer each day, " +
                    "about ${unit.compactText(walk.dailyKm)} a day. " +
                    (if (walk.freeDays > 0) "The first ${walk.freeDays} days are free, and every step counts. " else "Free for everyone. ") + "Invite someone to walk with you.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { shareSeasonWalk(ctx, walk) }, shape = RoundedCornerShape(12.dp)) {
                Text("Invite someone", color = HarmonyAccent, fontWeight = FontWeight.SemiBold)
            }
        } else {
            ProgressBar(progress = p.fraction, color = HarmonyGoldButton, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            val day = p.today
            if (day != null) {
                if ("${walk.id}:${p.dayNumber}" !in state.seasonDoors)
                    Text("🎁 Door ${p.dayNumber} of your ${walk.season} calendar is waiting", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                else
                    Text("Today: ${day.title} · ${day.reference}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "📍 Near ${p.near.name} · ${unit.valueText(p.todayKm)} of ${unit.compactText(walk.dailyKm)} today" +
                        (if ("${walk.id}:${p.dayNumber}" in state.seasonRead) " · 🙏 prayed" else ""),
                    color = TextMuted, fontSize = 12.sp
                )
            } else {
                Text(
                    if (p.arrived) "You walked all ${unit.compactText(walk.routeKm)}. ${walk.celebrate}"
                    else "You walked ${unit.compactText(p.km)} toward ${walk.destination}. Every step counted.",
                    color = TextMuted, fontSize = 12.sp
                )
            }
        }
    }
}

/** The neutral card's mark: season emojis (a star, a cross) are faith symbols, so Fitness only shows plain steps. */
private const val SEASON_NEUTRAL_EMOJI = "👣"

/**
 * The season walk's neutral screen for Faith in Fitness "Fitness only" (the Home card opens it): the same goal, distance
 * and pace, with no season name, verse, prayer, calendar doors or invite text.
 */
@Composable
private fun SeasonNeutralScreen(walk: SeasonWalk, p: SeasonProgress, unit: DistanceUnit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(BgDark).padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 100.dp)) {
        Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
        Spacer(Modifier.height(10.dp))
        GlassCard(modifier = Modifier.fillMaxWidth(), glow = HarmonyGoldButton, warm = true) {
            Text("$SEASON_NEUTRAL_EMOJI Seasonal step journey", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(6.dp))
            Text(
                "About ${unit.compactText(walk.routeKm)} in ${walk.dayCount} days, ${SeasonDates.shortDay(walk.start)} to ${SeasonDates.shortDay(walk.end)}. Every step you take counts, wherever you walk.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
            )
            Spacer(Modifier.height(12.dp))
            if (!p.started) {
                Text("Starts ${SeasonDates.longDay(walk.start)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(unit.valueText(p.km.coerceAtMost(walk.routeKm)), color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
                    Spacer(Modifier.width(6.dp))
                    Text("of ${unit.compactText(walk.routeKm)}", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
                Spacer(Modifier.height(8.dp))
                ProgressBar(progress = p.fraction, color = HarmonyGoldButton, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                if (!p.ended) Text("Day ${p.dayNumber} of ${walk.dayCount} · ${unit.valueText(p.todayKm)} of ${unit.compactText(walk.dailyKm)} today",
                    color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        p.arrived -> "You walked the whole distance. Well done!"
                        p.ended -> "You walked ${unit.compactText(p.km)}. Every step counted."
                        p.aheadKm >= 1.0 -> "${unit.compactText(p.aheadKm)} ahead of the pace to finish on time."
                        p.aheadKm > -1.0 -> "Right on pace to finish on time."
                        else -> "About ${unit.compactText(-p.aheadKm)} behind the pace. Walk what you can: every step still counts."
                    },
                    color = TextMuted, fontSize = 12.sp
                )
            }
        }
    }
}

/** The whole season walk: progress along the road, today's reading and prayer, and every day so far. */
@Composable
fun SeasonWalkScreen(viewModel: AppViewModel, state: AppState, walkId: String, onBack: () -> Unit, todayOverride: String? = null) {
    val walk = SeasonWalks.byId(walkId) ?: run { LaunchedEffect(Unit) { onBack() }; return }
    val today = todayOverride ?: remember(state.todaySteps / 500, state.planClock) { todayString() }
    val p = SeasonWalks.progress(walk, state.stepHistory, state.todaySteps, today)
    val unit = state.user.distanceUnit
    // Faith in Fitness "Fitness only" (and Wellness mode): distance and pace only, no season, verse or prayer.
    if (state.fitnessFaith() == FitnessFaith.OFF) { SeasonNeutralScreen(walk, p, unit, onBack); return }
    val ctx = LocalContext.current
    var open by remember(walkId) { mutableStateOf(p.dayNumber.coerceIn(1, walk.dayCount)) }

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth()
                    .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)
            ) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(10.dp))
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    glow = HarmonyRingFaith,
                    warm = true
                ) {
                    Text("${walk.emoji} ${walk.season.uppercase()}", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(walk.title, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light)
                    HarmonyItalicAccent(
                        text = "every step on the journey counts",
                        fontSize = 18,
                        textAlign = TextAlign.Start
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${walk.fromTo}, about ${unit.compactText(walk.routeKm)} in ${walk.dayCount} days, " +
                            "${SeasonDates.shortDay(walk.start)} to ${SeasonDates.shortDay(walk.end)}. Every step you take counts, wherever you walk.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }
            }
        }

        item {
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                if (!p.started) {
                    Text("Starts ${SeasonDates.longDay(walk.start)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Your steps start counting that morning. Each day opens with a verse, a short reflection, a prayer and a way to pray on your walk.",
                        color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(unit.valueText(p.km.coerceAtMost(walk.routeKm)), color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
                        Spacer(Modifier.width(6.dp))
                        Text("of ${unit.compactText(walk.routeKm)}", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(progress = p.fraction, color = Gold, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            p.arrived -> "You reached ${walk.destination}! 🎉"
                            p.next != null -> "📍 Near ${p.near.name} · ${unit.remainingText(p.next.atKm - p.km)} to ${p.next.name}"
                            else -> "📍 Near ${p.near.name}"
                        },
                        color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                    if (!p.ended && !p.arrived) {
                        Text(
                            when {
                                p.aheadKm >= 1.0 -> "${unit.compactText(p.aheadKm)} ahead of the pace to arrive by ${walk.arriveBy}."
                                p.aheadKm > -1.0 -> "Right on pace to arrive by ${walk.arriveBy}."
                                else -> "About ${unit.compactText(-p.aheadKm)} behind the pace. Walk what you can: every step still counts."
                            },
                            color = TextMuted, fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                StopsLine(walk, p, unit)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { shareSeasonWalk(ctx, walk) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Invite someone to walk with you", color = Gold, fontWeight = FontWeight.SemiBold)
                }
                if (p.started && !p.ended) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { shareSeasonProgress(ctx, walk, p.dayNumber, unit.compactText(p.km.coerceAtMost(walk.routeKm))) },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text("Share today's progress", color = Gold, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (p.started) {
            val shown = open.coerceIn(1, minOf(walk.dayCount, p.dayNumber.coerceAtLeast(1)))
            val d = walk.days[shown - 1]
            val read = "${walk.id}:$shown" in state.seasonRead
            val doorOpen = "${walk.id}:$shown" in state.seasonDoors
            if (!doorOpen) item {
                Spacer(Modifier.height(16.dp))
                GlassCard(Modifier.padding(horizontal = 20.dp).clickable { viewModel.openSeasonDoor(walk.id, shown) }) {
                    Text("🎁 Door $shown is waiting", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Tap here or the glowing door below to see today's keepsake, verse and prayer.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            // Challenge walks keep their first days free; the later days' readings come with the Faith plan. Steps and the road stay free.
            val locked = walk.freeDays in 1 until shown && !state.user.canUse(Feature.DEVOTIONAL_PLANS)
            if (doorOpen && locked) item {
                Spacer(Modifier.height(16.dp))
                GlassCard(Modifier.padding(horizontal = 20.dp)) {
                    Text("Day $shown · ${SeasonDates.longDay(walk.dateOf(shown))}", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Keep walking: your steps still count", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    Text("The first ${walk.freeDays} days are free. The verse, reflection and prayer for days ${walk.freeDays + 1} to ${walk.dayCount} come with the Faith plan. Your walk along the road is free, and every step still counts.", color = TextMuted, fontSize = 14.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { viewModel.showPaywall(PaywallReason.PREMIUM_DEVOTIONAL) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                    ) { Text("See the Faith plan", color = HarmonyOnGold, fontWeight = FontWeight.Bold) }
                }
            }
            if (doorOpen && !locked) item {
                Spacer(Modifier.height(16.dp))
                GlassCard(Modifier.padding(horizontal = 20.dp)) {
                    Text("Day $shown · ${SeasonDates.longDay(walk.dateOf(shown))}", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(d.title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(10.dp))
                    Text("“${d.verse}”", color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                    Text("${d.reference} (KJV)", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Text(d.reflection, color = TextMuted, fontSize = 14.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Pray", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(d.prayer, color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("👣 On your walk", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(d.walk, color = TextMuted, fontSize = 14.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(14.dp))
                    // Tapped by mistake: a prayed day can be taken back.
                    Button(
                        onClick = { if (read) viewModel.uncompleteSeasonDay(walk.id, shown) else viewModel.completeSeasonDay(walk.id, shown) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                    ) { Text(if (read) "🙏 Prayed · tap to undo" else "I prayed this", color = HarmonyOnGold, fontWeight = FontWeight.Bold) }
                    if (shown == p.dayNumber && !read) {
                        Text("Counts as today's prayer for your streak.", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(16.dp))
            Text("${walk.season} calendar", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 20.dp))
            val opened = (1..walk.dayCount).count { "${walk.id}:$it" in state.seasonDoors }
            Text(
                if (!p.started) "A door opens each morning from ${SeasonDates.shortDay(walk.start)}. Behind each one: a keepsake, a verse and the day's prayer."
                else "$opened of ${walk.dayCount} keepsakes collected. Open every door by ${walk.arriveBy} for a bonus.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(10.dp))
        }
        items((1..walk.dayCount).chunked(4)) { row ->
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { n ->
                    CalendarDoor(
                        walk = walk, day = n, todayNumber = p.dayNumber,
                        isOpen = "${walk.id}:$n" in state.seasonDoors,
                        prayed = "${walk.id}:$n" in state.seasonRead,
                        selected = p.started && n == open,
                        modifier = Modifier.weight(1f)
                    ) {
                        if ("${walk.id}:$n" !in state.seasonDoors) viewModel.openSeasonDoor(walk.id, n)
                        open = n
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** One door of the season calendar. Today's glows; opening it flips it round to show its keepsake. */
@Composable
private fun CalendarDoor(
    walk: SeasonWalk, day: Int, todayNumber: Int, isOpen: Boolean, prayed: Boolean, selected: Boolean,
    modifier: Modifier, onOpen: () -> Unit
) {
    val canOpen = day <= todayNumber
    val isToday = day == todayNumber
    val turn by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isOpen) 180f else 0f,
        animationSpec = androidx.compose.animation.core.tween(650), label = "door"
    )
    // A steady glow (no pulsing).
    val glow = 0.7f
    val shape = RoundedCornerShape(12.dp)
    var note by remember { mutableStateOf(false) }
    Box(
        modifier.aspectRatio(0.78f)
            .graphicsLayer { rotationY = turn; cameraDistance = 12f * density }
            .clip(shape)
            .background(
                when {
                    turn > 90f -> if (selected) Night else BgSurface
                    isToday -> Gold.copy(alpha = 0.9f)
                    canOpen -> Color(0xFF6B4A2E)
                    else -> Color(0xFF3A2A33)
                }
            )
            .border(if (selected || (isToday && !isOpen)) 2.dp else 1.dp,
                when { selected -> Gold; isToday && !isOpen -> Gold.copy(alpha = glow); else -> Gold.copy(alpha = 0.25f) }, shape)
            .clickable { if (canOpen) onOpen() else note = !note },
        contentAlignment = Alignment.Center
    ) {
        if (turn > 90f) {
            // The back of the door, drawn mirrored so it reads the right way round.
            Column(Modifier.graphicsLayer { rotationY = 180f }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(SeasonWalks.doorGift(walk, day), fontSize = 26.sp)
                Text("$day", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                if (prayed) Text("🙏", fontSize = 11.sp)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$day", color = if (isToday) Night else Color(0xFFF4E3C1), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    when { isToday -> "Open"; canOpen -> SeasonDates.shortDay(walk.dateOf(day)); note -> SeasonDates.shortDay(walk.dateOf(day)); else -> "🔒" },
                    color = if (isToday) Night else Color(0xFFF4E3C1).copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** The road's stops, ticked as they're passed. */
@Composable
private fun StopsLine(walk: SeasonWalk, p: SeasonProgress, unit: DistanceUnit) {
    Column {
        walk.stops.forEach { s ->
            val passed = p.started && p.km >= s.atKm
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (passed) Gold else NeutralOverlay(0.18f)))
                Spacer(Modifier.width(10.dp))
                Text(s.name.replaceFirstChar { it.uppercase() }, color = if (passed) TextPrimary else TextMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(unit.compactText(s.atKm), color = TextSubtle, fontSize = 11.sp)
            }
        }
    }
}
