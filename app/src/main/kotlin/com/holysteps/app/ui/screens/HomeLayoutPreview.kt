package com.holysteps.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.ShareQuoteLink
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import java.time.LocalTime

// Layout review only. The existing Home remains the default, including in debug builds.
internal const val PREVIEW_DEC21_HOME = false

internal data class HomeAction(val label: String, val route: String)

internal fun homeAction(hour: Int, faith: Boolean, sleepRoute: String): HomeAction {
    val night = hour < 5 || hour >= 18
    return when {
        night -> HomeAction(if (faith) "Bible sleep story" else "Calm session", sleepRoute)
        !faith -> HomeAction("Mindful walk", "mindful_walk")
        hour < 12 -> HomeAction("Start prayer walk · 10 min", "walk_live?prayer=1&mins=10")
        else -> HomeAction("Walk and pray", "prayer_walk")
    }
}

internal data class HomeOffer(val pill: String, val card: String? = null, val showPlans: Boolean = false)

internal fun homeOffer(state: AppState, now: Long, teen: Boolean): HomeOffer {
    val user = state.user
    val streak = HomeOffer("${state.walkStreakDays}-day streak")
    if (teen || user.adminGrantedPremium) return streak
    val end = FreeWeek.runningEnd(user, now)
    if (end > now) {
        val days = WebStore.daysLeft(end, now) ?: return streak
        return HomeOffer("Free week · $days " + if (days == 1) "day left" else "days left", showPlans = true)
    }
    if (user.isPremium || user.planEnds.active(now).isNotEmpty() || user.hasAnyPlan(now) ||
        !state.trialChecked || state.trialBusy) return streak
    return if (state.trialOffered(now)) HomeOffer("Start free week", "Free week and plans", showPlans = true)
    else HomeOffer(streak.pill, "See plans")
}

@Composable
internal fun HomeLayoutPreviewHost(state: AppState, navigate: (String) -> Unit) {
    val now by produceState(PlanClock.now()) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            value = PlanClock.now()
        }
    }
    ReviewHome(state, LocalSkyHour.current?.toInt() ?: LocalTime.now().hour, now, todayString(), false, navigate)
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = TextPrimary.copy(alpha = .055f),
        border = BorderStroke(1.dp, TextPrimary.copy(alpha = .12f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun Heading(label: String, modifier: Modifier = Modifier) {
    Text(label, modifier = modifier, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 19.sp)
}

@Composable
private fun LinkRow(label: String, action: String, done: Boolean = false, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = click),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            if (done) "Done" else null, tint = if (done) GreenText else TextMuted, modifier = Modifier.size(18.dp))
        Text(label, modifier = Modifier.weight(1f), color = TextPrimary)
        Text(action, color = GoldText, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun ReviewHome(
    state: AppState, hour: Int, now: Long, today: String, teen: Boolean, navigate: (String) -> Unit
) {
    val user = state.user
    val faith = user.contentMode.isFaith
    val offer = homeOffer(state, now, teen)
    var trialPreview by remember { mutableStateOf(false) }
    if (trialPreview && offer.card != null && offer.showPlans) {
        AlertDialog(
            onDismissRequest = { trialPreview = false },
            title = { Text("Start free week") },
            text = { Text("Layout preview only. No free week will start and your plan will stay the same.") },
            confirmButton = {
                TextButton({ trialPreview = false; navigate("pricing") }) { Text("See plans") }
            },
            dismissButton = { TextButton({ trialPreview = false }) { Text("Close") } }
        )
    }
    val sleep = remember(faith) {
        SleepLibrary.list(SleepKind.STORY, faith).firstOrNull { !it.premium }?.let { "sanctuary/${it.id}" } ?: "sleep"
    }
    val action = homeAction(hour, faith, sleep)
    val goal = state.todayStepTarget(today)
    val steps = homeStepLabel(state, goal)
    val reflection = remember(today) { reflectionOfTheDay(java.time.LocalDate.parse(today).toEpochDay().toInt()) }
    val verse = state.dailyVerse
    val listen = TodayCardRoutes.audio(faith, TodayCardRoutes.verse(verse.reference))
    val wellness = when {
        teen -> if (user.gender == UserGender.MALE) "teen_body" else "teen_cycle"
        user.gender == UserGender.MALE -> "mens_health"
        state.isPostMenopause() -> "vitality"
        else -> "cycle"
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(start = 16.dp, end = 16.dp, top = 36.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HolyStepsMark(Modifier.size(28.dp))
            Heading("HolySteps", Modifier.weight(1f).padding(start = 8.dp))
            IconButton({ navigate("search") }) { Icon(Icons.Outlined.Search, "Search", tint = TextPrimary) }
            IconButton({ navigate("my_reminders") }) { Icon(Icons.Outlined.Notifications, "Reminders", tint = TextPrimary) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading("Hi, " + user.name.trim().ifBlank { "friend" }, Modifier.weight(1f))
            Surface(onClick = {
                when {
                    !offer.showPlans -> navigate("walk_stats")
                    offer.card != null -> trialPreview = true
                    else -> navigate("pricing")
                }
            },
                shape = RoundedCornerShape(24.dp), color = GoldText.copy(alpha = .14f),
                modifier = Modifier.widthIn(max = 165.dp)) {
                Text(offer.pill, color = GoldText, fontSize = 13.sp, modifier = Modifier.padding(12.dp, 9.dp))
            }
        }
        Panel {
            Heading("Today")
            Button({ navigate(action.route) }, Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF0C574))) {
                Text(action.label, color = Color(0xFF241807), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            LinkRow(if (faith) "Daily verse" else "Reflection", "Listen", faith && state.bibleReadToday) { navigate(listen) }
            LinkRow(steps, "Fitness", state.stepsFromSensor && goal > 0 && state.todaySteps >= goal) { navigate("walk") }
            LinkRow(if (faith) "Tonight’s story" else "Tonight’s calm", "Play",
                SleepLibrary.wakeDayFor(today, hour) in state.sleepListenDays) { navigate(sleep) }
        }
        ProgressStrip(state, steps, today, navigate)
        Panel {
            Heading(if (faith) "Today’s verse" else "Reflection")
            Text(if (faith) verse.text else reflection.thought, color = TextPrimary, fontSize = 17.sp, lineHeight = 25.sp)
            Text(if (faith) verse.reference else reflection.theme, color = GoldText)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (faith) {
                    TextButton({ navigate(listen) }) { Text("Listen", color = GoldText) }
                    if (!teen) ShareQuoteLink(verse.text, verse.reference, asCard = true)
                } else TextButton({ navigate("breath_pace") }) { Text("Breathe", color = GoldText) }
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf((if (faith) "Faith" else "Mind") to "faith", "Fitness" to "walk", "Wellness" to wellness)
                .forEach { (label, route) ->
                    Surface(onClick = { navigate(route) }, modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(16.dp), color = TextPrimary.copy(alpha = .09f)) {
                        Text(label, color = TextPrimary, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 20.dp))
                    }
                }
        }
        Panel {
            Heading("How are you feeling?")
            var mood by rememberSaveable(today) { mutableStateOf("") }
            listOf("Grateful", "Calm", "Need sleep", "Ready to move").chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { label ->
                        FilterChip(mood == label, { mood = if (mood == label) "" else label },
                            { Text(label, color = TextPrimary) }, modifier = Modifier.weight(1f))
                    }
                }
            }
            val next = when (mood) {
                "Grateful" -> HomeAction("Write in journal", "journal")
                "Calm" -> HomeAction("Breathe", "breath_pace")
                "Need sleep" -> HomeAction("Wind down", sleep)
                "Ready to move" -> HomeAction("Go for a walk", "walk")
                else -> null
            }
            next?.let { TextButton({ navigate(it.route) }) { Text(it.label, color = GoldText) } }
        }
        val reading = if (faith) TodayInputs.reading(state.bibleReadingDay, state.bibleReadToday,
            state.activeDevotionalPlanId, state.devotionalDay, state.devotionalReadToday, Int.MAX_VALUE) else null
        if (reading != null) {
            Panel {
                Heading("Continue")
                TextButton({ navigate(TodayCardRoutes.reading(reading)) }) {
                    Text(if (reading.kind == "plan") "Bible reading" else "Devotional", color = GoldText)
                }
            }
        }
        Panel {
            Heading("Together")
            TextButton({ navigate(if (teen) "teen_walk_pray" else "habit_circles") }) {
                Text(if (teen) "Walk together" else "Habit circles", color = GoldText)
            }
        }
        offer.card?.let { label ->
            Panel {
                TextButton({ if (offer.showPlans) trialPreview = true else navigate("pricing") }) {
                    Text(label, color = GoldText)
                }
            }
        }
    }
}

@Composable
private fun ProgressStrip(state: AppState, steps: String, today: String, navigate: (String) -> Unit) {
    val season = if (state.user.contentMode.isFaith)
        SeasonWalks.current(today, state.user.faithTradition == FaithTradition.ORTHODOX) else null
    val progress = season?.let { SeasonWalks.progress(it, state.stepHistory, state.todaySteps, today) }
    val milestone = when {
        progress == null || progress.ended -> HomeAction("Walk stats", "walk_stats")
        !progress.started -> HomeAction("Upcoming walk", "season/${progress.walk.id}")
        else -> HomeAction("Walk day ${progress.dayNumber} of ${progress.walk.dayCount}", "season/${progress.walk.id}")
    }
    val count = if (state.stepsFromSensor) "%,d steps today".format(state.todaySteps) else steps
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        listOf(HomeAction(count, "walk"), HomeAction("${state.walkStreakDays}-day streak", "walk_stats"), milestone)
            .forEach { item ->
                Text(item.label, color = TextPrimary, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clickable { navigate(item.route) }.padding(4.dp, 10.dp))
            }
    }
}

internal fun homeStepLabel(state: AppState, goal: Int): String = when {
    !state.hasStepSensor -> "Log a walk"
    !state.stepPermissionGranted -> "Turn on step counting"
    goal <= 0 -> "Rest day"
    else -> "%,d / %,d steps".format(state.todaySteps, goal)
}
