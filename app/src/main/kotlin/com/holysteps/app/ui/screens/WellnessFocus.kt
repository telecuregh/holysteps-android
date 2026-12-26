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
    val options = listOf("My day","Energy","Sleep","Stress","Food","Connection","Checkups","Pelvic health","Hide")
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
            if (topic == "Pelvic health") {
                val guide = focusIdeas.getValue("Pelvic guide")
                var showDiary by remember(key) { mutableStateOf(false) }
                TextButton(onClick = { showDiary = !showDiary }) { Text(if (showDiary) "Close diary" else guide[0]) }
                if (showDiary) {
                    val diaryKey = "$key.bladder"
                    var entries by remember(diaryKey) { mutableStateOf(prefs.getString(diaryKey, "").orEmpty().lines().filter { it.isNotBlank() }) }
                    fun saveDiary(next: List<String>) {
                        if (owner != LocalIdentity.id(ctx)) return
                        entries = next.take(150)
                        prefs.edit().putString(diaryKey, entries.joinToString("\n")).apply()
                    }
                    Text(guide[1], fontSize = 14.sp)
                    guide.slice(2..6).chunked(2).forEach { pair ->
                        Row { pair.forEach { item ->
                            TextButton(onClick = {
                                val stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                                saveDiary(listOf("$stamp · $item") + entries)
                            }) { Text("+ $item") }
                        } }
                    }
                    var limit by remember(key) { mutableStateOf(5) }
                    entries.take(limit).forEach { Text(it, fontSize = 14.sp) }
                    if (entries.size > limit) TextButton(onClick = { limit += 10 }) { Text("Show more") }
                    var confirm by remember(key) { mutableStateOf(false) }
                    if (entries.isNotEmpty()) Row {
                        TextButton(onClick = { if (confirm) confirm = false else saveDiary(entries.drop(1)) }) { Text(if (confirm) "Cancel" else "Undo last") }
                        TextButton(onClick = { if (confirm) { saveDiary(emptyList()); confirm = false } else confirm = true }) { Text(if (confirm) "Confirm clear" else "Clear diary") }
                    }
                    Text(guide[7]); Text(guide[8]); Text(guide[9], fontSize = 12.sp)
                }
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
