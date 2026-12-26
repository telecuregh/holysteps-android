package com.holysteps.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.data.relay.LocalIdentity
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
internal fun WellnessFocus(state: AppState, stage: String, low: Boolean = (state.todayCheckIn?.energy ?: 6) in 1..3) {
    if (TeenMode.isTeen) return
    val ctx = LocalContext.current.applicationContext
    val owner = runCatching { LocalIdentity.id(ctx) }.getOrNull() ?: return
    val prefs = remember(owner) { ctx.sealedPrefs("body_basics") }
    val key = "personalWellness.$owner.$stage"
    val options = listOf("My day","Energy","Sleep","Stress","Food","Connection","Checkups","Hide")
    val today by produceState(LocalDate.now()) {
        while (true) { delay(60000L); value = LocalDate.now() }
    }
    var expanded by remember(key) { mutableStateOf(false) }
    var topic by remember(key) {
        mutableStateOf(prefs.getString("$key.topic", null)?.takeIf { it in options } ?: "My day")
    }
    val week = remember(today) { (0L..6L).map { today.minusDays(it).toString() }.toSet() }
    var dates by remember(key,today) {
        mutableStateOf(prefs.getString("$key.days", "").orEmpty().split(",").intersect(week))
    }
    val done = today.toString() in dates
    val name = state.user.name.trim().substringBefore(" ")
    val ideas = focusIdeas[if (topic == "My day") stage else topic] ?: focusIdeas.getValue("Energy")
    GlassCard(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (name.isBlank()) "Your focus" else "$name · Today", Modifier.weight(1f), color = TextPrimary, maxLines = 1)
            Box {
                TextButton(onClick = { expanded = true }) {
                    Text(if (topic == "Hide") "Show focus" else "$topic ▾", color = HarmonyAccent)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    options.forEach { choice ->
                        DropdownMenuItem(text = { Text(choice) }, onClick = {
                            expanded = false
                            if (owner == LocalIdentity.id(ctx)) {
                                topic = choice
                                prefs.edit().putString("$key.topic", choice).apply()
                            }
                        })
                    }
                }
            }
        }
        if (topic != "Hide") {
            val line = when {
                done -> "You made time for yourself today."
                low && topic == "My day" -> "You logged low energy. Choose one thing to take off your plate today."
                else -> ideas[Math.floorMod(today.toEpochDay() + 719163L, ideas.size.toLong()).toInt()]
            }
            Text(line, color = TextSecondary, fontSize = 15.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${dates.size} of 7 days · past week", Modifier.weight(1f), color = TextMuted, fontSize = 13.sp)
                TextButton(onClick = {
                    if (owner == LocalIdentity.id(ctx) && today == LocalDate.now()) {
                        dates = if (done) dates - today.toString() else dates + today.toString()
                        prefs.edit().putString("$key.days", dates.joinToString(",")).apply()
                    }
                }) { Text(if (done) "Undo" else "Mark done", color = HarmonyAccent) }
            }
        }
    }
}
