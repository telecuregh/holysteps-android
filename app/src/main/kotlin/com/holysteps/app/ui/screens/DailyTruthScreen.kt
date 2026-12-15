package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.DailyTruth
import com.holysteps.app.data.todayString
import com.holysteps.app.health.HealthLogic
import com.holysteps.app.health.HealthSync
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.SectionHeader
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class TruthPicture(
    val truth: DailyTruth.Result,
    val stepTitle: String,
    val stepDetail: String,
)

private fun truthPicture(state: AppState): TruthPicture {
    val health = state.health
    val useWearable = HealthSync.ui.value.useSteps
    val receipt = if (health != null) {
        HealthLogic.stepReceipt(health.phoneStepsToday, health.stepsToday, health.stepSources, useWearable)
    } else if (state.todaySteps > 0) {
        com.holysteps.app.health.StepReceipt(
            state.todaySteps.toLong(),
            "Phone count used",
            "Your phone measured ${"%,d".format(state.todaySteps)} steps. No wearable count was added."
        )
    } else {
        com.holysteps.app.health.StepReceipt(null, "No measured steps yet", "HolySteps has not received a trusted step count today.")
    }
    val check = state.todayCheckIn
    val today = todayString()
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val calm = state.calmChecks.lastOrNull { fmt.format(Date(it.atMs)) == today }
    val rhrOff = health?.let { it.restingHr != null && it.restingHrBaseline != null && it.restingHr - it.restingHrBaseline >= 5 } == true
    val hrvOff = health?.let { it.hrvMs != null && it.hrvBaseline != null && it.hrvBaseline > 0 && (it.hrvBaseline - it.hrvMs).toDouble() / it.hrvBaseline >= 0.15 } == true
    val rhrBetter = health?.let { it.restingHr != null && it.restingHrBaseline != null && it.restingHr <= it.restingHrBaseline - 5 } == true
    val hrvBetter = health?.let { it.hrvMs != null && it.hrvBaseline != null && it.hrvBaseline > 0 && (it.hrvMs - it.hrvBaseline).toDouble() / it.hrvBaseline >= 0.15 } == true
    val heartAvailable = health?.let { it.restingHr != null || it.hrvMs != null } == true
    val result = DailyTruth.build(
        DailyTruth.Input(
            steps = receipt.total?.toInt() ?: state.todaySteps,
            stepGoal = state.user.stepGoal,
            hasTrustedSteps = receipt.total != null || state.todaySteps > 0,
            sleepMinutes = health?.sleep?.minutes,
            sleepRating = check?.sleep?.ifBlank { state.sleepQualityToday } ?: state.sleepQualityToday,
            mood = check?.mood,
            energy = check?.energy ?: state.checkInEnergyToday.takeIf { it in 1..5 },
            peace = check?.peace,
            faith = state.user.contentMode.isFaith,
            practiceDone = state.prayerDone.any { it } || state.bibleReadToday || state.devotionalReadToday,
            workedOut = state.coachLog.any { it.date == today } || today in state.programDates,
            morningLight = today in state.morningLightDays,
            calmRmssd = calm?.rmssdMs,
            heartAvailable = heartAvailable,
            heartOffUsual = rhrOff || hrvOff,
            heartBetterUsual = !rhrOff && !hrvOff && (rhrBetter || hrvBetter),
        )
    )
    return TruthPicture(result, receipt.title, receipt.detail)
}

/** Home's concise promise: no score, one honest sentence and one useful next step. */
@Composable
fun DailyTruthHomeCard(state: AppState, onOpen: () -> Unit, onAction: (DailyTruth.Action) -> Unit) {
    val picture = truthPicture(state)
    val truth = picture.truth
    GlassCard(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open Your Daily Truth", onClick = onOpen)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("YOUR DAILY TRUTH", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                Spacer(Modifier.height(5.dp))
                Text(truth.headline, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
            }
            Text("›", color = GoldText, fontSize = 24.sp)
        }
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.fillMaxWidth().background(HarmonyGoldButton.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.25f), RoundedCornerShape(14.dp)).padding(12.dp)
        ) {
            Text("ONE USEFUL NEXT STEP", color = GoldText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(truth.actionTitle, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
            Text(truth.actionDetail, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
            Button(
                onClick = { onAction(truth.action) },
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) { Text(actionButton(truth.action), color = HarmonyOnGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }
        Text("${truth.confidence} · built from ${truth.evidenceCount} of 4 available signal areas · see why",
            color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 9.dp))
    }
}

@Composable
fun DailyTruthScreen(state: AppState, onBack: () -> Unit, onAction: (DailyTruth.Action) -> Unit) {
    val picture = truthPicture(state)
    val truth = picture.truth
    DetailScreen(
        "TODAY",
        "Your Daily Truth",
        "No mystery score. What your day is really saying, why HolySteps says it, and one useful thing to do next.",
        HarmonyPeachItalic,
        onBack,
    ) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text(truth.confidence.uppercase(), color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text(truth.headline, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp, modifier = Modifier.padding(top = 5.dp))
            Text("Built from ${truth.evidenceCount} of 4 available signal areas. Missing information is left unknown, never guessed.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader("What your day is saying")
        TruthArea("BODY", truth.body)
        TruthArea("MIND", truth.mind)
        TruthArea(if (state.user.contentMode.isFaith) "FAITH" else "PEACE", truth.spirit)

        Spacer(Modifier.height(20.dp))
        SectionHeader("One useful next step")
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text(truth.actionTitle, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(truth.actionDetail, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 5.dp))
            Button(
                onClick = { onAction(truth.action) },
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.padding(top = 12.dp).heightIn(min = 44.dp)
            ) { Text(actionButton(truth.action), color = HarmonyOnGold, fontWeight = FontWeight.SemiBold) }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader("How today's steps were chosen")
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("MEASURED", color = GoldText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text(picture.stepTitle, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
            Text(picture.stepDetail, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader("What the labels mean")
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            LabelMeaning("MEASURED", "Read from your phone, ring or watch.")
            LabelMeaning("REPORTED BY YOU", "A check-in, prayer, practice, symptom or log you chose to save.")
            LabelMeaning("INTERPRETATION", "A cautious suggestion from today's available signals, never a medical measurement or diagnosis.")
        }

        Spacer(Modifier.height(20.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("PRIVATE BY DESIGN", color = GoldText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text("Daily Truth is worked out on this phone. The Calm Check is optional; it uses fingertip color to estimate a pulse, keeps no photo, and is context—not a diagnosis.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 5.dp))
            Text(com.holysteps.app.data.CalmSignal.ACCURACY_NOTE, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun TruthArea(label: String, text: String) {
    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth()) {
        Text(label, color = GoldText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        Text(text, color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
private fun LabelMeaning(label: String, detail: String) {
    Text(label, color = GoldText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Text(detail, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
}

private fun actionButton(action: DailyTruth.Action): String = when (action) {
    DailyTruth.Action.CHECK_IN -> "Check in now"
    DailyTruth.Action.CALM -> "Open Calm Check"
    DailyTruth.Action.WALK -> "Open walking"
    DailyTruth.Action.PRAY -> "Open prayer"
    DailyTruth.Action.MORNING_LIGHT -> "Open Morning Light"
    DailyTruth.Action.JOURNAL -> "Open journal"
}
