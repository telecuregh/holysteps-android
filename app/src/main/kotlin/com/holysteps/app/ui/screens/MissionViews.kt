package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.StepTrackingNotice
import com.holysteps.app.ui.components.ProgressBar
import com.holysteps.app.ui.theme.*

// A mission step goal for a church (or any Faith League group): the group walks a distance together for a cause,
// set by the group's creator. Everyone's steps since the start add up. See Missions in SocialModels.kt.

internal val MissionGreen = Color(0xFF059669)

/** A whole number of km for [value] in the person's unit (miles are converted). */
private fun toKm(value: Int, unit: DistanceUnit): Int =
    if (unit == DistanceUnit.MILES) Math.round(value / KM_TO_MILES).toInt() else value

@Composable
internal fun MissionCard(doc: FaithLeagueDoc, steps: List<Pair<String, MissionStepDoc>>, state: AppState, onSet: () -> Unit, onEnd: () -> Unit, onNavigate: (String) -> Unit = {}) {
    val unit = state.user.distanceUnit
    val isCreator = doc.createdBy == state.firebaseUid && state.firebaseUid.isNotBlank()
    if (doc.missionName.isBlank()) {
        if (!isCreator) {
            // Members otherwise see nothing about walking, and steps only add up once there's a mission.
            GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), color = MissionGreen.copy(alpha = 0.06f)) {
                Text("🚶 Walk together", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(4.dp))
                Text("Your steps start counting for the group once the person who started it sets a walking goal.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            }
            return
        }
        GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), color = MissionGreen.copy(alpha = 0.08f)) {
            Text("🚶 Walk together", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            Text("Set a step goal your group walks together. Everyone's steps from today on add up.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(10.dp))
            Button(onClick = onSet, colors = ButtonDefaults.buttonColors(containerColor = MissionGreen), shape = RoundedCornerShape(12.dp)) {
                Text("Set a walking goal", fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }
    val standings = Missions.standings(doc, steps, state.firebaseUid)
    // Your own part comes straight from this phone's step count, so it moves as you walk, before the group's copy
    // catches up; everyone else's comes from the group.
    val mine = Missions.stepsSince(doc.missionStart, state.groupStepHistory, 0, todayString()) * STEP_LENGTH_KM
    val total = standings.filter { !it.isSelf }.sumOf { it.km } + mine
    val goal = doc.missionKm.toDouble().coerceAtLeast(1.0)
    GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), color = MissionGreen.copy(alpha = 0.10f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🚶", fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("WALKING GOAL", color = MissionGreen.readable(), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Text(doc.missionName, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() })
            }
            if (isCreator) Text("Edit", color = PurpleText, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onSet).padding(6.dp))
        }
        if (doc.missionWhy.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(doc.missionWhy, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(10.dp))
        StepTrackingNotice(state, onNavigate, Modifier.padding(bottom = 10.dp), forGroup = true)
        OutlinedButton(onClick = { onNavigate("walk_session") }, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).defaultMinSize(minHeight = 48.dp)) {
            Text("🚶 Start a walk (phone can stay in your pocket)", fontWeight = FontWeight.SemiBold, color = TextPrimary)
        }
        ProgressBar(progress = (total / goal).toFloat().coerceIn(0f, 1f), color = MissionGreen, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Text(
            if (total >= goal) "🎉 You made it: ${unit.valueText(total)} of ${unit.compactText(goal)} walked together!"
            else "${unit.valueText(total)} of ${unit.compactText(goal)} · ${(standings.count { !it.isSelf } + if (mine > 0) 1 else 0)} walking · since ${SeasonDates.shortDay(doc.missionStart)}",
            color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
        )
        Text("Your part: ${unit.valueText(mine)} ${unit.short}", color = TextMuted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Text("Start a walk and your steps reach the group about every 45 seconds, even with the screen off. Otherwise they update every 15 minutes. See who's walking under Members.", color = TextSubtle, fontSize = 11.sp)
        if (isCreator) {
            Text("End this goal", color = TextSubtle, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onEnd).padding(vertical = 6.dp))
        }
    }
}

@Composable
internal fun SetMissionDialog(doc: FaithLeagueDoc, unit: DistanceUnit, onSave: (String, Int, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(doc.missionName) }
    var why by remember { mutableStateOf(doc.missionWhy) }
    val presets = if (unit == DistanceUnit.MILES) listOf(50, 100, 250, 500, 1000, 3000) else Missions.PRESETS_KM
    val startValue = if (doc.missionKm > 0) Math.round(unit.fromKm(doc.missionKm.toDouble())).toInt() else presets[2]
    var amount by remember { mutableStateOf(startValue.toString()) }
    val value = amount.toIntOrNull() ?: 0
    val km = toKm(value, unit)
    val ok = name.isNotBlank() && km in 1..Missions.MAX_KM
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (doc.missionName.isBlank()) "Set a walking goal" else "Edit the walking goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(Missions.NAME_MAX) }, label = { Text("Goal name") },
                    placeholder = { Text("Walk 100 miles together") }, singleLine = true)
                Text("How far, together (${unit.short})", color = TextMuted, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    presets.take(5).forEach { p ->
                        val on = value == p
                        Box(
                            Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) MissionGreen.copy(alpha = 0.25f) else Color.Transparent)
                                .border(1.dp, if (on) MissionGreen else NeutralOverlay(0.15f), RoundedCornerShape(10.dp))
                                .clickable { amount = p.toString() }.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) { Text("%,d".format(p), fontSize = 12.sp, color = TextPrimary) }
                    }
                }
                OutlinedTextField(amount, { v -> amount = v.filter { it.isDigit() }.take(6) }, label = { Text("Or type a distance") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(why, { why = it.take(Missions.WHY_MAX) }, label = { Text("Why we're walking (optional)") },
                    placeholder = { Text("Praying for the Okafor family in Nairobi") })
                Text(if (doc.missionName.isBlank()) "It counts everyone's steps from today." else "Everyone's steps still count from ${SeasonDates.shortDay(doc.missionStart)}.",
                    color = TextSubtle, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { onSave(name, km, why) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
