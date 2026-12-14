package com.holysteps.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.OutcomeJourney
import com.holysteps.app.data.OutcomeJourneys
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

private const val OUTCOME_PREFS = "outcome_journeys"
private const val OUTCOME_DONE = "done_steps"
private const val OUTCOME_STARTED = "started"

internal fun completedOutcomeSteps(context: Context): Set<String> =
    context.getSharedPreferences(OUTCOME_PREFS, Context.MODE_PRIVATE).getStringSet(OUTCOME_DONE, emptySet()).orEmpty()

internal fun startedOutcomeJourneys(context: Context): Set<String> =
    context.getSharedPreferences(OUTCOME_PREFS, Context.MODE_PRIVATE).getStringSet(OUTCOME_STARTED, emptySet()).orEmpty()

/** The most useful unfinished outcome path to bring back to Home. A started path with real progress wins; ties keep
 * the catalog order stable so Home never jumps around between recompositions. */
internal fun activeOutcomeJourney(context: Context, faith: Boolean): Pair<OutcomeJourney, Int>? {
    val started = startedOutcomeJourneys(context)
    val done = completedOutcomeSteps(context)
    return OutcomeJourneys.forMode(faith)
        .filter { it.id in started && it.steps.any { step -> "${it.id}:${step.id}" !in done } }
        .map { journey -> journey to journey.steps.count { "${journey.id}:${it.id}" in done } }
        .maxByOrNull { (_, count) -> count }
}

/** A single continuation card for Home: the outcome, progress and the next unfinished action, not another feature grid. */
@Composable
fun OutcomeJourneyHomeCard(faith: Boolean, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) revision++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val active = remember(revision, faith) { activeOutcomeJourney(context, faith) } ?: return
    val (journey, doneCount) = active
    val completed = remember(revision, journey.id) { completedOutcomeSteps(context) }
    val next = journey.steps.first { "${journey.id}:${it.id}" !in completed }

    GlassCard(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth()
            .clickable { onNavigate("outcome_journey/${journey.id}") }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(journey.emoji, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("CONTINUE YOUR JOURNEY", color = GoldText, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(journey.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(com.holysteps.app.i18n.tr("Next: {0}").replace("{0}", com.holysteps.app.i18n.tr(next.title)),
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Text("$doneCount/${journey.steps.size}", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { doneCount.toFloat() / journey.steps.size.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(5.dp).clip(CircleShape),
            color = GoldText, trackColor = NeutralOverlay(0.10f)
        )
    }
}

@Composable
fun OutcomeJourneyScreen(id: String, faith: Boolean, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    // A prayer journey opened from an old link in Wellness mode is "not available", like any unknown id.
    val journey = OutcomeJourneys.byId(id)?.takeIf { faith || !it.faith }
    if (journey == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("This journey is not available.", color = TextPrimary, fontSize = 18.sp)
            TextButton(onClick = onBack) { Text("Back") }
        }
        return
    }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(OUTCOME_PREFS, Context.MODE_PRIVATE) }
    var done by remember { mutableStateOf(prefs.getStringSet(OUTCOME_DONE, emptySet()).orEmpty().toSet()) }
    var started by remember { mutableStateOf(prefs.getStringSet(OUTCOME_STARTED, emptySet()).orEmpty().toSet()) }
    val doneCount = journey.steps.count { "${journey.id}:${it.id}" in done }

    fun begin() {
        if (journey.id !in started) {
            started = started + journey.id
            prefs.edit().putStringSet(OUTCOME_STARTED, started).apply()
        }
    }
    LaunchedEffect(journey.id) { begin() }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(top = 42.dp, start = 8.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary) }
            Text("Journey", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(journey.emoji, fontSize = 36.sp)
            Text(journey.title, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(journey.outcome, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(10.dp))
            Text(com.holysteps.app.i18n.tr("{0} of {1} steps · {2}-day path")
                .replace("{0}", doneCount.toString()).replace("{1}", journey.steps.size.toString()).replace("{2}", journey.days.toString()),
                color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            LinearProgressIndicator(
                progress = { doneCount.toFloat() / journey.steps.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(7.dp).clip(CircleShape),
                color = GoldText, trackColor = NeutralOverlay(0.10f)
            )
            Spacer(Modifier.height(18.dp))
            journey.steps.forEachIndexed { index, step ->
                val key = "${journey.id}:${step.id}"
                val complete = key in done
                GlassCard(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(30.dp).clip(CircleShape)
                                .background(if (complete) accentFill(GreenPrimary) else NeutralOverlay(0.08f)),
                            contentAlignment = Alignment.Center
                        ) { Text(if (complete) "✓" else "${index + 1}", color = if (complete) onAccent(GreenPrimary) else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(step.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(step.detail, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { begin(); onNavigate(step.route) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(if (complete) "Open again" else "Open feature", fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = {
                                begin()
                                done = if (complete) done - key else done + key
                                prefs.edit().putStringSet(OUTCOME_DONE, done).apply()
                            },
                            modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)
                        ) { Text(if (complete) "Undo" else "Mark done", color = TextPrimary, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
            if (doneCount == journey.steps.size) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp))
                        .background(GreenPrimary.copy(alpha = 0.14f)).border(1.dp, GreenPrimary, RoundedCornerShape(16.dp)).padding(16.dp)
                ) {
                    Text("Journey complete. Keep using the tools that helped most.", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("Journey progress is saved on this phone. Each tool keeps its own records and plan access.", color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(vertical = 20.dp))
            Spacer(Modifier.height(80.dp))
        }
    }
}
