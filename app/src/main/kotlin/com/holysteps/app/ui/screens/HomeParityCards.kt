package com.holysteps.app.ui.screens

import com.holysteps.app.data.sealedPrefs
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.holysteps.app.BuildConfig
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.StatRing
import com.holysteps.app.ui.components.ToolItem
import com.holysteps.app.ui.components.ToolSection
import com.holysteps.app.ui.theme.*

// The parts of the iPhone's Home (HomeView.swift) that Android's Today tab didn't have, so both apps open on the
// same things: today's rings, the four big tiles, Quick Access, the week strip and the help footer.

/** Today's facts: steps, whether they prayed/practised, and cycle or sleep context. */
@Composable
fun HomeHarmonyRings(state: AppState, isMale: Boolean, onNavigate: (String) -> Unit) {
    val goal = state.user.stepGoal.coerceAtLeast(1)
    val prayers = state.prayerDone.count { it }
    val sleepMin = state.wearForInsights()?.sleep?.minutes?.takeIf { it > 0 }
    val pregnant = !isMale && state.user.cycleGoal == CycleGoal.PREGNANT
    val postpartum = !isMale && state.user.cycleGoal == CycleGoal.POSTPARTUM
    // A blank or malformed due date must not crash Home: weekFromDue parses the date strictly.
    val pregnancyWeek = if (pregnant && state.pregnancyDue.length == 10) runCatching { CycleSigns.weekFromDue(state.pregnancyDue, todayString()) }.getOrNull() else null
    val hasCycle = !isMale && state.user.lastPeriodStart.isNotBlank() && !state.user.cycleGoal.pausesPredictions
    val postMenopause = state.isPostMenopause()
    // Real values only, same rule as elsewhere on Home: the 4th ring is vitality (after menopause),
    // the daily check-in (men), the cycle, pregnancy/postpartum, or sleep — never left empty.
    val vitalityProgress = remember(state.coachLog, postMenopause) {
        if (!postMenopause) 0f else {
            val today = todayString()
            val dayOfWeek = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
            val fromMonday = (dayOfWeek - java.util.Calendar.MONDAY + 7) % 7
            val week = vitalityWeek(state.coachLog, (fromMonday downTo 0).map { shiftDate(today, -it) })
            listOf(
                week.strengthDays / VITALITY_STRENGTH_TARGET.toFloat(),
                week.balanceSessions / VITALITY_BALANCE_TARGET.toFloat(),
                week.activeMinutes / VITALITY_ACTIVE_MINUTES_TARGET.toFloat()
            ).map { it.coerceIn(0f, 1f) }.average().toFloat()
        }
    }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), warm = true) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("TODAY, IN PLAIN WORDS", color = HarmonyPeachItalic, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                // One accent: every ring is gold. A ring with nothing yet shows what to do, never a zero.
                val faithMode = state.user.contentMode.isFaith
                HomeRing("Steps", if (state.todaySteps > 0) "%,d".format(state.todaySteps) else "Walk", GoldPrimary, state.todaySteps.toFloat() / goal) { onNavigate("walk") }
                HomeRing(if (faithMode) "Prayer" else "Practice", if (prayers > 0) (if (faithMode) "Prayed" else "Done") else "Not yet", GoldPrimary, if (prayers > 0) 1f else 0f) { onNavigate("faith") }
                when {
                    isMale -> HomeRing("Men", if (state.checkInDoneToday) "Checked in" else "Check in", GoldPrimary,
                        if (state.checkInDoneToday) 1f else 0f) { onNavigate("mens_health") }
                    postMenopause -> HomeRing("Vitality", "This week", GoldPrimary, vitalityProgress) { onNavigate("vitality") }
                    pregnant -> HomeRing("Pregnancy", pregnancyWeek?.let { "Week $it" } ?: "Set up", GoldPrimary,
                        (pregnancyWeek ?: 0) / 40f) { onNavigate("cycle") }
                    postpartum -> HomeRing("Postpartum", if (state.checkInDoneToday) "Checked in" else "Check in", GoldPrimary,
                        if (state.checkInDoneToday) 1f else 0f) { onNavigate("cycle") }
                    hasCycle -> HomeRing(state.cyclePhase.label, "Day ${state.currentCycleDay}", GoldPrimary,
                        state.currentCycleDay.toFloat() / state.user.cycleLength.coerceAtLeast(1)) { onNavigate("cycle") }
                    sleepMin != null -> HomeRing("Sleep", "${sleepMin / 60}h ${"%02d".format(sleepMin % 60)}m", GoldPrimary, sleepMin / 480f) { onNavigate("sleep") }
                }
            }
        }
    }
}

@Composable
private fun HomeRing(label: String, value: String, color: Color, progress: Float, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(role = Role.Button, onClick = onClick).padding(4.dp)) {
        StatRing(progress = progress.coerceIn(0f, 1f), size = 74.dp, color = color, value = value, label = "", strokeWidth = 8f)
        Spacer(Modifier.height(6.dp))
        Text(label, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

/** The four big doors, as on iPhone: Faith, Fitness, personal health, Sleep. */
@Composable
fun HomeTiles(isMale: Boolean, onNavigate: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTile(Icons.Outlined.VolunteerActivism, "Faith", "Pray, read and listen", Modifier.weight(1f)) { onNavigate("faith") }
            HomeTile(Icons.Outlined.DirectionsWalk, "Fitness", "Steps and walks", Modifier.weight(1f)) { onNavigate("walk") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isMale) HomeTile(Icons.Outlined.FitnessCenter, "Men's Wellness", "Strength and energy", Modifier.weight(1f)) { onNavigate("mens_health") }
            else HomeTile(Icons.Outlined.LocalFlorist, "Cycle", "Your rhythm, day by day", Modifier.weight(1f)) { onNavigate("cycle") }
            HomeTile(Icons.Outlined.Bedtime, "Sleep", "Stories and night prayers", Modifier.weight(1f)) { onNavigate("sleep") }
        }
    }
}

@Composable
private fun HomeTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = GoldText, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(sub, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

/** Quick Access: the same six shortcuts as the iPhone's Home (also under Explore). */
@Composable
fun HomeQuickAccess(state: AppState, faith: Boolean, onNavigate: (String) -> Unit) {
    ToolSection("Quick Access", listOfNotNull(
        if (state.aiFeaturesOn) ToolItem(Icons.Default.Forum, HarmonyRingFaith, if (faith) "Faith Chat" else "Coach Chat", "Ask anything") { onNavigate("chat") } else null,
        ToolItem(Icons.Default.Headphones, HarmonyRingMind, if (faith) "Sanctuary" else "Stillness", "Guided sessions") { onNavigate("audio") },
        ToolItem(Icons.Default.DirectionsWalk, HarmonyRingBody, if (faith) "Prayer Walk" else "Mindful Walk", "Walk with purpose") { onNavigate(if (faith) "prayer_walk" else "mindful_walk") },
        ToolItem(Icons.Default.Checklist, HarmonyPeachItalic, if (faith) "Prayer List" else "Intentions", "What you're holding") { onNavigate("prayer_list") },
        ToolItem(Icons.Default.Book, HarmonyRingBody, "Journal", "Write it down") { onNavigate("journal") },
        ToolItem(Icons.Default.Groups, HarmonyRingCycle, "Circles", "Grow with friends") { onNavigate("habit_circles") }
    ), visible = 6)
}

/** "This week": opens the weekly recap, as on iPhone. [summary] is the live line for the last 7 days (LivingHome.weekLine). */
@Composable
fun HomeWeekStrip(faith: Boolean, onNavigate: (String) -> Unit, summary: String? = null) {
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable(role = Role.Button) { onNavigate("weekly_report") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = GoldText, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("This week", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(summary ?: if (faith) "Your week with God and your body" else "Your week: body, sleep and mind", color = TextMuted, fontSize = 12.sp)
            }
            Text("›", color = TextMuted, fontSize = 20.sp)
        }
    }
}

/**
 * Home's hero chart, in place of the old "working together as one" line: the last seven days at a glance. Each bar is
 * that day's steps against the step goal (today's in gold); a gold dot above a day means they prayed or listened
 * (Faith) or listened (Wellness) that day. Tapping it opens the weekly report. Still, no animation. Same on the iPhone.
 */
@Composable
fun HomeWeekChart(state: AppState, faith: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val light = IsLightTheme
    val gold = if (light) Color(0xFF8A6A2E) else Color(0xFFE8C77A)
    // Light: strong enough to read on the ivory page (0.28 was about 1.7:1). Same on the iPhone.
    val bar = if (light) Color(0xFF3A3135).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.5f)
    val label = if (light) Color(0xFF3A3135).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.75f)
    val goal = state.user.stepGoal.coerceAtLeast(1)
    val days = (6 downTo 0).map { daysAgoString(it) }
    val steps = days.mapIndexed { i, d -> if (i == 6) state.todaySteps else state.stepHistory[d] ?: 0 }
    val showedUp = days.map { d -> d in state.sleepListenDays || (faith && d in state.activeDays) }
    // Fixed letters, Monday first: with desugared java.time a "narrow" name is just the first letter of the full name,
    // so Spanish came out lowercase with Tuesday and Wednesday both "m" (Spanish uses X for miércoles).
    val names = if (com.holysteps.app.i18n.I18n.spanish) listOf("L", "M", "X", "J", "V", "S", "D") else listOf("M", "T", "W", "T", "F", "S", "S")
    val letters = days.map { d -> names[java.time.LocalDate.parse(d).dayOfWeek.value - 1] }
    val atGoal = steps.count { it >= goal }
    val summary = com.holysteps.app.i18n.tr("This week: {0} of 7 days at your step goal").replace("{0}", "$atGoal")
    Column(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = com.holysteps.app.i18n.tr("Open your week")) { onOpen() }
            .semantics(mergeDescendants = true) { contentDescription = summary }
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.widthIn(max = 350.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            steps.forEachIndexed { i, n ->
                Column(Modifier.weight(1f),horizontalAlignment = Alignment.CenterHorizontally) {
                    val today = i == 6
                    val frac = (n.toFloat()/goal).coerceIn(0f,1f)
                    Box(Modifier.widthIn(max=34.dp).fillMaxWidth(.9f).aspectRatio(1f),contentAlignment=Alignment.Center) {
                        androidx.compose.foundation.Canvas(Modifier.matchParentSize().padding(1.5.dp)) {
                            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round)
                            if(today) drawCircle(gold.copy(alpha=.18f))
                            drawCircle(bar.copy(alpha=.18f),style=stroke)
                            if(frac>0f) drawArc(if(today||frac==1f) gold else bar,-90f,360f*frac,false,style=stroke)
                        }
                        Text(letters[i],color=if(today) gold else label,fontSize=12.sp,fontWeight=if(today) FontWeight.Bold else FontWeight.Medium)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(4.dp).clip(CircleShape).background(if(showedUp[i]) gold else Color.Transparent))
                }
            }
        }
    }
}

/** The help footer every Home ends with: emergency services one tap away (the dialer opens empty), and the safety circle. */
@Composable
fun HomeHelpFooter(onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Having a hard time? You don't have to carry it alone.", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(CrisisLine.CALL, color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.clickable(role = Role.Button) { CrisisLine.openDialer(ctx) }.padding(6.dp))
            Text("Safety help", color = TextMuted, fontSize = 13.sp,
                modifier = Modifier.clickable(role = Role.Button) { onNavigate("safety") }.padding(6.dp))
        }
    }
}

/**
 * "How are you feeling?" on Home: one tap names a feeling and the right session starts, picked by ListenPlanner
 * (never one heard lately, free ones for accounts without a plan). Hidden once today's check-in is in and the
 * person has already listened today, so Home stays calm.
 *
 * Look: the glass card, an optional gold line for what the app noticed today (with a small satin-gold play dot), then
 * one slim row of feeling pills that scrolls sideways, each with a line icon in its own color.
 */
@Composable
fun FeelingCard(state: AppState, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val premiumOk = state.user.canUse(Feature.SANCTUARY_FULL)
    val moments = remember(state.user) { visibleMoments(state) }
    val feelings = buildList {
        add(Triple("Anxious", "🫂", SanctuaryMoment.ANXIOUS))
        add(Triple("Overwhelmed", "🌬️", null))   // a breath, not a session
        add(Triple("Need strength", "🛡️", SanctuaryMoment.STRENGTH))
        add(Triple("Hurting in a relationship", "💞", SanctuaryMoment.RELATIONSHIPS))
        add(Triple("Just worked out", "💪", SanctuaryMoment.POST_WORKOUT))
        add(Triple("Period days", "🌸", SanctuaryMoment.CYCLE))
        add(Triple("Menopause symptoms", "🌿", SanctuaryMoment.MENOPAUSE))
    }.filter { it.third == null || it.third in moments }
    // Living Home: the order fits today (a heavy check-in, a workout, period days, menopause, late night) and what this
    // person taps at this time of day. Decided once when Home opens, so nothing jumps while they look at it.
    val today = todayString()
    val order = remember(feelings.map { it.first }) {
        val checkIn = state.todayCheckIn
        val cycleDay = if (state.hasCycleData() && state.user.gender != UserGender.MALE) state.currentCycleDay else 0
        val until = state.user.cycleLength - cycleDay + 1
        LivingHome.feelingOrder(
            feelings.map { it.first },
            LivingHome.FeelingContext(
                heavy = checkIn != null && (checkIn.mood in 1..2 || (faith && checkIn.peace in 1..2)),
                workedOut = state.coachLog.any { it.date == today } || today in state.programDates,
                periodNear = cycleDay > 0 && (cycleDay <= state.user.periodLength || until in 1..3),
                menopause = SanctuaryMoment.MENOPAUSE in moments,
                hour = java.time.LocalTime.now().hour,
            ),
            LivingHomeStore.feelingTaps(context),
            System.currentTimeMillis()
        )
    }
    val ordered = order.mapNotNull { l -> feelings.firstOrNull { it.first == l } }
    val rich = RichLook
    val light = IsLightTheme
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(),
        // A faint cool (Light: warm) light from the top right.
        glow = if (!rich) null else if (light) Color(0xFFFFE2AA).copy(alpha = 0.56f) else Color(0xFF788CDC).copy(alpha = 0.36f),
        glowAtEnd = true
    ) {
        Text("How are you feeling?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Tap one and the right audio starts.", color = TextMuted, fontSize = 12.sp)
        // Something the app already noticed today (a low check-in, a workout, period days) comes first: one gold line.
        ListenPlanner.suggestion(state, moments)?.let { (m, why) ->
            val j = remember(m) { ListenPlanner.forFeeling(context, m, faith, premiumOk) }
            if (j != null) Row(
                Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { onNavigate("sanctuary/${j.id}") },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(20.dp).satinGold(CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = HarmonyOnGold, modifier = Modifier.size(13.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text("${com.holysteps.app.i18n.tr(why)} · ${j.title} ›", color = if (light) Color(0xFF7F5C2B) else HarmonyPeachItalic,
                    fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        // One row of slim pills that scrolls sideways, running to the card's edges so it visibly continues.
        Row(
            Modifier
                .layout { measurable, constraints ->
                    val bleed = 16.dp.roundToPx()
                    if (!constraints.hasBoundedWidth) {
                        val p = measurable.measure(constraints)
                        layout(p.width, p.height) { p.place(0, 0) }
                    } else {
                        val p = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + 2 * bleed, maxWidth = constraints.maxWidth + 2 * bleed))
                        layout(constraints.maxWidth, p.height) { p.place(-bleed, 0) }
                    }
                }
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ordered.forEach { (label, _, moment) ->
                val (icon, tone) = feelingLook(label, light)
                val pillShape = RoundedCornerShape(18.dp)
                Row(
                    Modifier
                        .defaultMinSize(minHeight = 30.dp)
                        .clip(pillShape)
                        .background(if (!rich) NeutralOverlay(0.05f) else if (light) Color(0xFFF1EADF) else Color(0xFF1F2740))
                        .border(1.dp, if (!rich) NeutralOverlay(0.1f) else if (light) Color(0xFFDDD0BA) else Color.White.copy(alpha = 0.08f), pillShape)
                        .clickable(role = Role.Button) {
                            LivingHomeStore.recordFeeling(context, label)
                            val id = if (moment == null) {
                                val a = BreathAdvisor.advise(java.time.LocalTime.now().hour, true, false, false, null, 5)
                                "${if (faith) "breath" else "wbreath"}_${a.pattern.name.lowercase()}_${a.minutes}"
                            } else ListenPlanner.forFeeling(context, moment, faith, premiumOk)?.id
                            if (id != null) onNavigate("sanctuary/$id") else onNavigate("audio")
                        }
                        .padding(start = 9.dp, end = 11.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = if (!rich) TextPrimary else if (light) Color(0xFF2A2217) else Color(0xFFE9ECF3),
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** The days the Bible reader, the devotional and the prayer screens were opened (from Rhythms, on this phone), for the
 *  learn row. Worked out off the main thread; empty until it is ready. */
@Composable
internal fun rememberOpenDays(): Map<String, Set<String>> {
    val ctx = LocalContext.current
    val version by Rhythms.version.collectAsState()
    val days by androidx.compose.runtime.produceState(emptyMap<String, Set<String>>(), version) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { LivingHome.openDays(Rhythms.events(ctx), setOf("open:bible", "open:devotional", "open:faith", "open:prayer_list")) }
                .getOrDefault(emptyMap())
        }
    }
    return days
}

/** Each feeling's line icon and its own color (a little deeper on the light page). */
private fun feelingLook(label: String, light: Boolean): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> {
    // One accent: gold line icons; rose only for period days, where the color carries meaning.
    val gold = if (light) Color(0xFF8A6A2E) else Color(0xFFE2BE76)
    return when (label) {
        "Anxious" -> Icons.Outlined.FavoriteBorder to gold
        "Overwhelmed" -> Icons.Outlined.Air to gold
        "Need strength" -> Icons.Outlined.Shield to gold
        "Hurting in a relationship" -> Icons.Outlined.HeartBroken to gold
        "Just worked out" -> Icons.Outlined.FitnessCenter to gold
        "Period days" -> Icons.Outlined.WaterDrop to (if (light) Color(0xFFA45E85) else Color(0xFFE57A9E))
        else -> Icons.Outlined.Eco to gold
    }
}

/**
 * The morning, midday or evening session, on Home at its time: only when the person turned that rhythm on (or it is
 * already their habit) and hasn't listened yet today. The rest of the time Home doesn't mention it. When no session is
 * due, today's declaration takes the same card the same way (DeclarationPlanner): one due card at a time, the session first.
 */
@Composable
fun RhythmSessionCard(state: AppState, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val uses by Habits.uses.collectAsState()
    val plans by ListenPlanner.plans.collectAsState()
    val declarationPlans by DeclarationPlanner.plans.collectAsState()
    val premiumOk = state.user.canUse(Feature.SANCTUARY_FULL)
    val faith = state.user.contentMode.isFaith
    remember(premiumOk) { ListenPlanner.remember(context, state.user.contentMode.isFaith, premiumOk, state.user.accessUntil(Feature.SANCTUARY_FULL)); 0 }
    // (journey, emoji, label) of what is due now.
    val due = remember(uses, plans, declarationPlans, faith, premiumOk) {
        ListenPlanner.dueOnHome(context, uses)?.let { j ->
            val slot = ListenPlanner.slotFor(java.time.LocalDateTime.now().hour)
            Triple(j, slot.moment.emoji, slot.labelFor(faith))
        } ?: DeclarationPlanner.dueOnHome(context, uses, faith, premiumOk)?.let { j ->
            Declarations.slotOf(j.id)?.let { slot -> Triple(j, slot.emoji, slot.label) }
        }
    } ?: return
    val (j, emoji, label) = due
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clickable { onNavigate("sanctuary/${j.id}") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.holysteps.app.ui.components.EmojiLineIcon(emoji, tint = GoldText, size = 24.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(com.holysteps.app.i18n.tr(label), color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(j.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(j.minutesLabel, color = TextMuted, fontSize = 12.sp)
            }
            Icon(Icons.Default.PlayArrow, "Play", tint = HarmonyAccent, modifier = Modifier.size(30.dp))
        }
    }
}

private fun SanctuaryMoment.color() = Color(android.graphics.Color.parseColor(colorHex)).copy(alpha = 1f)

/**
 * After someone listens to this week's sermon more than once, Home invites them to reflect on it: three short
 * questions saved to their Faith Journal. The step they choose comes back next week as "how did it go?".
 */
@Composable
fun SermonReflectionCard(state: AppState, onSaveJournal: (String) -> Unit, onNavigate: (String) -> Unit) {
    if (!state.user.contentMode.isFaith) return
    val context = LocalContext.current
    val uses by Habits.uses.collectAsState()
    val sermon = remember { SermonWeek.current(context) }
    var hidden by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    val follow = remember(hidden) { SermonReflection.followUp(context, sermon.id) }
    if (hidden) return

    if (follow != null) {
        GlassCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth()) {
            Text("From last week's sermon", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(follow.first, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("You said you'd: ${follow.second}", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf("I did it 🙌", "Still working on it", "Not yet").forEach { label ->
                    Text(label, color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                        onSaveJournal("Last week's step from \"${follow.first}\": ${follow.second}\n$label")
                        SermonReflection.followedUp(context); hidden = true
                    })
                }
            }
        }
        return
    }

    if (!remember(uses) { SermonReflection.shouldInvite(context, uses, sermon.id) }) return
    val (n, _) = remember(uses) { SermonReflection.listens(uses, sermon.id) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(), warm = true) {
        Text("Let it sink in", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(sermon.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(if (n >= 2) "You've listened $n times this week. Three short questions help it stay with you." else "You keep coming back to this one. Three short questions help it stay with you.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Reflect", color = PurpleText, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { writing = true })
            Text("Hear it again", color = TextMuted, fontSize = 14.sp, modifier = Modifier.clickable { onNavigate("sanctuary/${sermon.id}") })
            Text("Later", color = TextMuted, fontSize = 14.sp, modifier = Modifier.clickable { SermonReflection.later(context, sermon.id); hidden = true })
        }
    }
    if (writing) {
        val answers = remember { androidx.compose.runtime.mutableStateListOf("", "", "") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { writing = false },
            title = { Text("Reflect on ${sermon.title}", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    SermonReflection.PROMPTS.forEachIndexed { i, q ->
                        Text(q, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = if (i == 0) 0.dp else 12.dp))
                        androidx.compose.material3.OutlinedTextField(value = answers[i], onValueChange = { answers[i] = it.take(600) },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp), minLines = 2)
                    }
                    Text("Saved to your Faith Journal, on this phone.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(enabled = answers.any { it.isNotBlank() }, onClick = {
                    onSaveJournal(SermonReflection.save(context, sermon.id, sermon.title, answers.toList()))
                    writing = false; hidden = true
                }) { Text("Save") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { writing = false }) { Text("Cancel") } }
        )
    }
}

/**
 * Home shows at most [MAX] of its smart cards at once, the most useful first, so it never piles up. Order:
 * a sermon reflection waiting, the session due now, the first-week step, the season walk, then "right now" and the
 * learned "for you" card. "How are you feeling?" is a quick question, not a card in the queue, so it always shows.
 */
object HomeRanking {
    const val MAX = 3
    /** [SESSION] is the listening session due now, or today's declaration when no session is (RhythmSessionCard). */
    /** [WEEK_RECAP] is the day-6 "Your week" card (WeekRecapOffer): what they used and the plans that keep it. */
    enum class Card { REFLECTION, SESSION, WEEK_RECAP, FIRST_WEEK, SEASON, RIGHT_NOW, FOR_YOU }

    fun pick(ctx: android.content.Context, state: AppState, uses: List<Habits.Use>): Set<Card> {
        val faith = state.user.contentMode.isFaith
        val sermonId = if (faith) runCatching { SermonWeek.current(ctx).id }.getOrNull() else null
        val eligible = buildList {
            if (sermonId != null && (SermonReflection.followUp(ctx, sermonId) != null || SermonReflection.shouldInvite(ctx, uses, sermonId))) add(Card.REFLECTION)
            // The session due now, or else today's declaration (they share the one card).
            if (ListenPlanner.dueOnHome(ctx, uses) != null ||
                DeclarationPlanner.dueOnHome(ctx, uses, faith, state.user.canUse(Feature.SANCTUARY_FULL)) != null) add(Card.SESSION)
            if (!ctx.sealedPrefs("week_recap").getBoolean("closed", false) &&
                WeekRecapOffer.due(state.user, PlanClock.now(), state.sharedPlan != null) &&
                WeekRecapOffer.build(state.user, uses, PlanClock.now()) != null) add(Card.WEEK_RECAP)
            if (!ctx.sealedPrefs("first_week").getBoolean("closed", false) &&
                FirstWeek.dayOf(state.user.trialUsedAt, PlanClock.now()) != 0) add(Card.FIRST_WEEK)
            if (faith && SeasonWalks.current(todayString(), state.user.faithTradition == FaithTradition.ORTHODOX) != null) add(Card.SEASON)
            add(Card.RIGHT_NOW)
            add(Card.FOR_YOU)
        }
        return eligible.take(MAX).toSet()
    }
}
