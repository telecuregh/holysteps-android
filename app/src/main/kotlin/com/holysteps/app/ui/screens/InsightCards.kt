package com.holysteps.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.Insights
import com.holysteps.app.data.PhoneSleep
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.hasCycleData
import com.holysteps.app.data.todayString
import com.holysteps.app.data.wearForInsights
import com.holysteps.app.data.pausesPredictions
import com.holysteps.app.ui.components.ChartGold
import com.holysteps.app.ui.components.CycleRingChart
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.SleepBarsChart
import com.holysteps.app.ui.components.StepsLineChart
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary
import com.holysteps.app.ui.theme.TextSecondary

// Insight cards built only from this person's own data on this phone (rules: data/Insights.kt). Each card shows only
// when there's enough data, so a first open shows none of them. Nothing here is sent to the server.

/** Home: the last 7 days of steps, the cycle (women tracking it), and what their own days show. */
@Composable
fun HomeInsights(state: AppState, onNavigate: (String) -> Unit) {
    val today = todayString()
    val faith = state.user.contentMode.isFaith
    val week = remember(state.stepHistory, state.todaySteps, state.user.stepGoal, today) {
        Insights.stepWeek(today, state.stepHistory, state.todaySteps, state.user.stepGoal)
    }
    val ring = remember(state.currentCycleDay, state.user.cycleLength, state.user.periodLength, state.cyclePhase, state.cyclePrediction, state.user.lastPeriodStart) {
        if (state.user.gender == UserGender.MALE || !state.hasCycleData() || state.user.cycleGoal.pausesPredictions || state.predictionsPaused) null
        else {
            val p = state.cyclePrediction?.takeIf { com.holysteps.app.data.CycleModel.showsOvulation(state.birthControl) }
            Insights.cycleRing(state.currentCycleDay, state.user.cycleLength, state.user.periodLength, state.cyclePhase,
                state.user.lastPeriodStart, p?.fertileWindowStart, p?.fertileWindowEnd)
        }
    }
    val patterns = rememberPatterns(state)
    if (week == null && ring == null && patterns.isEmpty()) return
    Spacer(Modifier.height(4.dp))
    week?.let { StepWeekCard(it) { onNavigate("weekly_report") } }
    ring?.let { r ->
        // As on iPhone: the ring with the day in it, and beside it the day of the cycle, one line for the phase and,
        // in the last days before a period, about how many are left.
        InsightCard("YOUR CYCLE", Modifier.clickable(role = Role.Button) { onNavigate("cycle") }) {
            CycleRingChart(r, Modifier.fillMaxWidth()) {
                Text(com.holysteps.app.i18n.I18n.tr("Day {0} of about {1}").replace("{0}", "${r.day}").replace("{1}", "${r.length}"),
                    color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                MeaningLine(Insights.cyclePhaseLine(r.phase, r.day, faith))
                val left = state.user.cycleLength - r.day + 1
                if (left in 2..10 && r.phase != com.holysteps.app.data.CyclePhase.MENSTRUAL)
                    Text(com.holysteps.app.i18n.I18n.tr("Next period in about {0} days").replace("{0}", "$left"), color = TextMuted, fontSize = 11.sp)
            }
        }
    }
    if (patterns.isNotEmpty()) PatternsCard(patterns.take(2))
}

/** Fitness › Today: the last 7 days of steps, last night's sleep against the usual, and the walking patterns. */
@Composable
fun FitnessInsights(state: AppState, onNavigate: (String) -> Unit) {
    val today = todayString()
    val week = remember(state.stepHistory, state.todaySteps, state.user.stepGoal, today) {
        Insights.stepWeek(today, state.stepHistory, state.todaySteps, state.user.stepGoal)
    }
    val nights = rememberSleepByWakeDay(state)
    val sleep = remember(nights, today) { Insights.sleepWeek(today, nights) }
    // Fitness tab: the prayer-days line only at Faith in Fitness = Full. Wellness mode keeps its neutral "practice" line;
    // a Faith-mode person at Light or Fitness only gets no prayer-days line here (it stays on Home).
    val prayerLine = when {
        com.holysteps.app.data.fitnessFaithFull(state) -> PrayerLine.FAITH
        !state.user.contentMode.isFaith -> PrayerLine.NEUTRAL
        else -> PrayerLine.NONE
    }
    val patterns = rememberPatterns(state, nights, prayerLine)
    if (week == null && sleep == null && patterns.isEmpty()) return
    week?.let { StepWeekCard(it) { onNavigate("walk_stats") } }
    sleep?.let { s ->
        InsightCard("LAST NIGHT", Modifier.clickable(role = Role.Button) { onNavigate("sleep") }) {
            SleepBarsChart(s.days, s.minutes, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            MeaningLine(Insights.sleepLine(s))
        }
    }
    if (patterns.isNotEmpty()) PatternsCard(patterns.take(2))
}

@Composable
private fun StepWeekCard(w: Insights.StepWeek, onOpen: () -> Unit) {
    InsightCard("YOUR LAST 7 DAYS", Modifier.clickable(role = Role.Button, onClick = onOpen)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("%,d".format(java.util.Locale.US, w.average), color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.width(6.dp))
            Text("steps a day on average", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
        }
        Spacer(Modifier.height(6.dp))
        StepsLineChart(w.days, w.steps, w.goal, w.bestIndex, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        MeaningLine(Insights.stepWeekLine(w))
    }
}

@Composable
private fun PatternsCard(lines: List<String>) {
    InsightCard("WHAT YOUR DAYS SHOW") {
        lines.forEachIndexed { i, line ->
            if (i > 0) Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = ChartGold, modifier = Modifier.padding(top = 1.dp).size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(line, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("From your own days, worked out on this phone.", color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun InsightCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().then(modifier)) {
        Text(title, color = ChartGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun MeaningLine(text: String) {
    Text(text, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
}

/** Minutes asleep by the day you woke up: the ring or watch first (Health Connect), the phone's own sleep for the rest. */
@Composable
private fun rememberSleepByWakeDay(state: AppState): Map<String, Int> {
    val phone by PhoneSleep.nights.collectAsState()
    val wear = state.wearForInsights()?.sleepByDay.orEmpty()
    return remember(phone, wear) {
        val zone = java.time.ZoneId.systemDefault()
        val fromPhone = phone.groupBy { java.time.Instant.ofEpochMilli(it.endMs).atZone(zone).toLocalDate().toString() }
            .mapValues { (_, n) -> n.maxOf { it.minutes } }
        fromPhone + wear.filterValues { it > 0 }
    }
}

/** The pattern one-liners that have enough data behind them, the strongest kinds first. */
/** Which "steps on days you pray / do your practice" line a card may show (Fitness follows Faith in Fitness). */
internal enum class PrayerLine { FAITH, NEUTRAL, NONE }

@Composable
private fun rememberPatterns(
    state: AppState,
    sleepByWakeDay: Map<String, Int> = emptyMap(),
    prayerLine: PrayerLine = if (state.user.contentMode.isFaith) PrayerLine.FAITH else PrayerLine.NEUTRAL
): List<String> {
    val today = todayString()
    return remember(state.stepHistory, state.activeDays, state.checkIns, state.user.stepGoal, sleepByWakeDay, today, prayerLine) {
        val moods = state.checkIns.groupBy { it.date }.mapValues { (_, l) -> l.last().mood }
        listOfNotNull(
            if (prayerLine == PrayerLine.NONE) null
            else Insights.prayerStepsLine(today, state.stepHistory, state.activeDays, prayerLine == PrayerLine.FAITH),
            Insights.moodStepsLine(today, state.stepHistory, state.user.stepGoal, moods),
            Insights.sleepStepsLine(today, state.stepHistory, state.user.stepGoal, sleepByWakeDay),
        )
    }
}
