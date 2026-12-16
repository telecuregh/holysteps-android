package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*

@Composable
fun MindScreen(
    viewModel: AppViewModel,
    state: AppState,
    onNavigateToChat: () -> Unit = {},
    onNavigateToAudio: () -> Unit = {},
    onNavigateToJournal: () -> Unit = {},
    onNavigate: (String) -> Unit = {}
) {
    val reflection = remember { reflectionOfTheDay() }
    val done = state.prayerDone

    Column(
        modifier = Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())
    ) {
        com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.screen_calm)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 44.dp, start = 20.dp, end = 20.dp, bottom = 14.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(140.dp)
            ) {
                val r = size.minDimension * 0.45f
                drawCircle(
                    brush = Brush.radialGradient(listOf(HarmonyHalo, Color.Transparent), center = center, radius = r * 1.2f),
                    radius = r * 1.2f,
                    center = center
                )
                drawCircle(
                    color = HarmonyGoldEdge.copy(alpha = 0.20f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HarmonyIconBadge(icon = Icons.Outlined.SelfImprovement, tint = HarmonyRingMind, size = 30.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Mind", color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.6.sp)
                    }
                    // Same search button as Home: opens the app-wide feature search.
                    com.holysteps.app.ui.components.HeaderSearchButton(onClick = { onNavigate("search") })
                }
                Spacer(Modifier.height(10.dp))
                Text("Daily Reflection", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal)
                HarmonyItalicAccent(
                    text = "Small habits for a calmer, steadier you",
                    fontSize = 17,
                    textAlign = TextAlign.Start
                )
                Spacer(Modifier.height(16.dp))
                HourglassWeek(state)
            }
        }

        Spacer(Modifier.height(10.dp))

        SectionHeader("Today's Reflection")
        GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(reflection.theme.uppercase(), color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(8.dp))
            Text("\"${reflection.thought}\"", color = TextPrimary, fontSize = 17.sp, lineHeight = 26.sp, fontStyle = FontStyle.Italic)
            Spacer(Modifier.height(10.dp))
            Text(reflection.reflection, color = TextSecondary, fontSize = 13.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(10.dp))
            Text("Try this: ${reflection.practice}", color = GreenText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onNavigateToJournal) { Text("Write about it →", color = GoldText, fontSize = 13.sp) }
            }
        }

        Spacer(Modifier.height(16.dp))

        SectionHeader("Daily Practice")
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DAILY_PRACTICE.withIndex().chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (i, item) ->
                        val isDone = done.getOrElse(i) { false }
                        GlassCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(onClickLabel = if (isDone) "Undo" else "Mark as done") { viewModel.completePrayerItem(i) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HarmonyIconBadge(
                                    icon = if (isDone) Icons.Outlined.CheckCircle else Icons.Outlined.Spa,
                                    tint = if (isDone) HarmonyRingBody else HarmonyRingMind,
                                    size = 32.dp
                                )
                                if (isDone) {
                                    Text("Done", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(item.title, color = if (isDone) GoldText else TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(item.hint, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        val unlimited = state.user.canUse(Feature.AI_UNLIMITED)
        val achieved = state.prayerRequests.count { it.answered }
        // Same grouping as the Faith tab: something to listen to, help for the mind, reflecting, and people.
        ToolSection("Listen", listOf(
            ToolItem(Icons.Default.Headphones, HarmonyRingMind, "Stillness sessions", "Breathing, sleep and focus", null, onNavigateToAudio),
            ToolItem(Icons.Default.Bedtime, HarmonyRingMind, "Bedtime stories", "Stories and wind-downs for sleep") { onNavigate("sleep") }
        ))
        Spacer(Modifier.height(14.dp))
        SectionHeader("Mind and mood")
        CrisisBox()
        ToolSection("Check in", listOf(
            ToolItem(Icons.Default.Psychology, HarmonyRingMind, "Mood check-in", "A private 1-minute check, kept on this phone") { onNavigate("men_mood") },
            ToolItem(Icons.Default.Favorite, HarmonyRingCycle, "Calm Check", "See your heart settle on the camera") { onNavigate("calm_check") },
            ToolItem(Icons.Default.Air, HarmonyRingMind, "Breathing Pace", "Count your breaths, then slow them") { onNavigate("breath_pace") }
        ))
        Spacer(Modifier.height(10.dp))
        ToolSection("Support", listOf(
            ToolItem(Icons.Default.SelfImprovement, HarmonyPeachItalic, "Mind tracks", "Short daily tracks for what you're carrying") { onNavigate("mind_tracks") },
            ToolItem(Icons.Default.Shield, HarmonyRingBody, "Freedom", "Private help to break a habit", "Private") { onNavigate("freedom") }
        ))
        Spacer(Modifier.height(14.dp))
        ToolSection("Reflect and grow", listOfNotNull(
            if (state.aiFeaturesOn) ToolItem(Icons.Default.Forum, HarmonyPeachItalic, "Coach Chat",
                "Unlimited questions", null,
                // Chat comes with a plan: locked, with the usual upgrade prompt, on the free app.
                locked = if (unlimited) null else Feature.AI_UNLIMITED.lockLabel(false), lockedFor = Feature.AI_UNLIMITED,
                onClick = onNavigateToChat) else null,
            ToolItem(Icons.Default.Book, HarmonyRingBody, "Journal", if (state.journalEntries.isEmpty()) "Write your first entry today" else "${state.journalEntries.size} ${if (state.journalEntries.size == 1) "entry" else "entries"} · daily prompt", null, onNavigateToJournal),
            ToolItem(Icons.Default.Checklist, HarmonyRingFaith, "Intentions", "${state.prayerRequests.size - achieved} in progress · $achieved achieved") { onNavigate("prayer_list") },
            ToolItem(Icons.Default.DirectionsWalk, HarmonyRingBody, "Mindful Walk", "Prompts for calm and focus", null) { onNavigate("mindful_walk") }
        ))
        Spacer(Modifier.height(14.dp))
        ToolSection("Together", listOf(
            ToolItem(Icons.Default.Groups, HarmonyRingCycle, "Habit Circles", "Build a habit with people you choose") { onNavigate("habit_circles") }
        ))

        Spacer(Modifier.height(20.dp))

        GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Faith content is off", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                "Turn it on any time for Bible journeys, prayer, devotionals and Christian music. Nothing you've done here is lost.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { viewModel.setContentMode(ContentMode.FAITH) },
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, HarmonyGoldEdge.copy(alpha = 0.4f))
            ) {
                Text("Turn on faith content", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(100.dp))
    }
}

/** This week as an hourglass: each day with today's practice done falls to the bottom; Sunday it turns over. */
@Composable
private fun HourglassWeek(state: AppState) {
    val today = java.time.LocalDate.now()
    val sunday = today.minusDays((today.dayOfWeek.value % 7).toLong())
    val daysThisWeek = remember(state.activeDays, today) {
        (0..6).map { sunday.plusDays(it.toLong()).toString() }.count { it in state.activeDays && it <= today.toString() }
    }
    val fill = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(daysThisWeek) {
        fill.animateTo(daysThisWeek / 7f, androidx.compose.animation.core.tween(1200, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val gold = HarmonyGoldButton
    val edge = HarmonyGoldEdge
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 44.dp, height = 66.dp)) {
            val w = size.width; val h = size.height; val mid = h / 2
            val l = w * 0.18f; val r = w * 0.82f; val top = h * 0.06f; val bot = h * 0.94f
            fun bulb(fromY: Float, toY: Float) = androidx.compose.ui.graphics.Path().apply {
                moveTo(l, fromY)
                cubicTo(l, fromY + (toY - fromY) * 0.55f, w / 2 - w * 0.05f, toY - (toY - fromY) * 0.2f, w / 2, toY)
                cubicTo(w / 2 + w * 0.05f, toY - (toY - fromY) * 0.2f, r, fromY + (toY - fromY) * 0.55f, r, fromY)
                close()
            }
            val upper = bulb(top, mid); val lower = bulb(bot, mid)
            val f = fill.value
            // Sand still waiting at the top (what's left of the week), and the days kept at the bottom.
            val topSand = 1f - f
            if (topSand > 0.01f) clipPath(upper) {
                val y = mid - (mid - top) * 0.85f * topSand
                drawRect(gold.copy(alpha = 0.45f), topLeft = androidx.compose.ui.geometry.Offset(0f, y), size = androidx.compose.ui.geometry.Size(w, mid - y))
            }
            if (f > 0.01f) clipPath(lower) {
                val y = bot - (bot - mid) * 0.85f * f
                drawRect(gold, topLeft = androidx.compose.ui.geometry.Offset(0f, y), size = androidx.compose.ui.geometry.Size(w, bot - y))
            }
            if (f in 0.01f..0.99f) drawLine(gold.copy(alpha = 0.7f), androidx.compose.ui.geometry.Offset(w / 2, mid), androidx.compose.ui.geometry.Offset(w / 2, bot - (bot - mid) * 0.85f * f),
                strokeWidth = 0.8.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())))
            drawPath(upper, edge.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
            drawPath(lower, edge.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
            drawLine(gold, androidx.compose.ui.geometry.Offset(w * 0.08f, top - 1.dp.toPx()), androidx.compose.ui.geometry.Offset(w * 0.92f, top - 1.dp.toPx()), 2.dp.toPx())
            drawLine(gold, androidx.compose.ui.geometry.Offset(w * 0.08f, bot + 1.dp.toPx()), androidx.compose.ui.geometry.Offset(w * 0.92f, bot + 1.dp.toPx()), 2.dp.toPx())
        }
        Spacer(Modifier.width(14.dp))
        Column {
            // No zeros and no points here: a welcome until the week has begun.
            if (daysThisWeek > 0) Row(verticalAlignment = Alignment.Bottom) {
                Text("$daysThisWeek", color = TextPrimary, fontSize = 17.sp)
                Text(" of 7 days this week", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 2.dp))
            } else Text("Your week starts with one quiet minute", color = TextPrimary, fontSize = 14.sp)
            if (state.journalEntries.isNotEmpty()) Row(verticalAlignment = Alignment.Bottom) {
                Text("${state.journalEntries.size}", color = TextPrimary, fontSize = 13.sp)
                Text(if (state.journalEntries.size == 1) " journal entry" else " journal entries", color = TextMuted, fontSize = 12.sp)
            }
            Text(
                if (state.prayerStreakDays > 1) "${state.prayerStreakDays}-day streak · turns over Sunday" else "Each day you show up falls to the bottom",
                color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
