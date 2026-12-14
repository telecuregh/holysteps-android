package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.FeatureUse
import com.holysteps.app.data.SupportReport
import kotlinx.coroutines.launch

/** "Share with support": the person picks what goes in; it is sealed to the support key, then sent or shown as a QR code. */
@Composable
fun SupportReportDialog(state: AppState, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf(true) }
    var health by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var qr by remember { mutableStateOf<String?>(null) }

    fun build(): org.json.JSONObject = SupportReport.plain(
        FeatureUse.recentProblems(),
        if (settings) mapOf("mode" to state.user.contentMode.name, "aiOn" to state.aiFeaturesOn, "fitnessFaith" to state.user.fitnessFaith.name) else null,
        // Health details only when ticked (they then leave the phone sealed to support, never readable on the way).
        if (health) mapOf("todaySteps" to state.todaySteps, "cycleDay" to state.currentCycleDay, "sleep" to state.sleepQualityToday) else null,
        note,
    )

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(SupportReport.TITLE) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val q = qr
                if (q != null) {
                    Text(SupportReport.QR_NOTE, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { com.holysteps.app.ui.components.QrCodeImage(q, sizeDp = 240.dp) }
                } else {
                    Text(SupportReport.INTRO, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(settings, { settings = it }); Text(SupportReport.INCLUDE_SETTINGS, fontSize = 13.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(health, { health = it }); Text(SupportReport.INCLUDE_HEALTH, fontSize = 13.sp) }
                    OutlinedTextField(note, { note = it.take(2000) }, label = { Text(SupportReport.NOTE_LABEL) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    if (message.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text(message, fontSize = 13.sp) }
                    Spacer(Modifier.height(4.dp))
                    TextButton(enabled = !busy, onClick = {
                        busy = true; message = ""
                        scope.launch {
                            val key = SupportReport.fetchKey()
                            val sealed = key?.let { SupportReport.seal(it, build()) }
                            if (sealed != null) qr = sealed.qrText() else message = if (SupportReport.needsUpdate) SupportReport.UPDATE_APP else SupportReport.NOT_SENT
                            busy = false
                        }
                    }) { Text(SupportReport.SHOW_QR) }
                }
            }
        },
        confirmButton = {
            if (qr == null) TextButton(enabled = !busy, onClick = {
                busy = true; message = ""
                scope.launch {
                    val key = SupportReport.fetchKey()
                    val sealed = key?.let { SupportReport.seal(it, build()) }
                    val ref = sealed?.let { SupportReport.send(it) }
                    message = if (ref != null) com.holysteps.app.i18n.I18n.tr(SupportReport.SENT.replace("{0}", ref))
                        else if (SupportReport.needsUpdate) SupportReport.UPDATE_APP else SupportReport.NOT_SENT
                    busy = false
                }
            }) { Text(if (busy) "Sending…" else SupportReport.SEND) }
            else TextButton(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = { if (qr == null) TextButton(enabled = !busy, onClick = onDismiss) { Text("Close") } },
    )
}
