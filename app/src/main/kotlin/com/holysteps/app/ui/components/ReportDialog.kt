package com.holysteps.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.ContentReports
import com.holysteps.app.data.ReportKind
import com.holysteps.app.data.ReportReason
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.GoldPrimary
import com.holysteps.app.ui.theme.NeutralOverlay
import com.holysteps.app.ui.theme.PurpleText
import com.holysteps.app.ui.theme.SolidSurface
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary
import com.holysteps.app.ui.theme.TextSecondary
import com.holysteps.app.ui.theme.TextSubtle
import com.holysteps.app.ui.theme.Warning

/**
 * The one Report sheet used everywhere (AI replies, the wall, comments, reading notes, sermons). Reports go to the
 * HolySteps team, never to the person reported. [hideName] non-null offers "Also hide what <name> posts".
 * [onSend] gets the reason, the optional words, whether to hide the person, and a callback for the result.
 */
@Composable
fun ReportDialog(
    title: String,
    note: String,
    hideName: String?,
    onDismiss: () -> Unit,
    onSend: (reason: ReportReason, details: String, hide: Boolean, done: (String?) -> Unit) -> Unit
) {
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var details by rememberSaveable { mutableStateOf("") }
    var hide by rememberSaveable { mutableStateOf(false) }
    var sending by rememberSaveable { mutableStateOf(false) }
    var sent by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        containerColor = SolidSurface,
        title = { Text(if (sent) "Thanks for telling us" else title, color = TextPrimary) },
        text = {
            if (sent) {
                Text(
                    "The HolySteps team will look at it. The person isn't told who reported them." +
                        (if (hide && hideName != null) " You won't see what $hideName posts anymore; Profile → Hidden people brings them back." else ""),
                    color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp
                )
            } else {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                    Text("What's wrong with it?", color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    ReportReason.entries.forEach { r ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                .selectable(selected = reason == r, enabled = !sending, role = Role.RadioButton) { reason = r },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = reason == r, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(r.label, color = TextPrimary, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = details, onValueChange = { details = it.take(ContentReports.MAX_DETAILS) },
                        label = { Text("Anything else? (optional)") }, enabled = !sending, minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                            focusedBorderColor = GoldPrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                        )
                    )
                    if (hideName != null) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 44.dp)
                                .toggleable(value = hide, enabled = !sending, role = Role.Checkbox) { hide = it },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = hide, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Also hide what $hideName posts", color = TextPrimary, fontSize = 14.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(note, color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
                    error?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Warning, fontSize = 13.sp) }
                }
            }
        },
        confirmButton = {
            if (sent) TextButton(onClick = onDismiss) { Text("Done", color = PurpleText) }
            else TextButton(
                enabled = reason != null && !sending,
                onClick = {
                    val r = reason ?: return@TextButton
                    sending = true; error = null
                    onSend(r, details, hide) { problem -> sending = false; if (problem == null) sent = true else error = problem }
                }
            ) { Text(if (sending) "Sending…" else "Send report", color = if (reason != null && !sending) PurpleText else TextMuted) }
        },
        dismissButton = { if (!sent) TextButton(enabled = !sending, onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

/**
 * "Report" under anything the AI wrote (Google Play's AI-generated content policy: offensive AI output can be reported
 * without leaving the app). Only the reply, and the question when there is one, is sent.
 */
@Composable
fun AiReportLink(viewModel: AppViewModel, reply: String, question: String = "", modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = modifier.heightIn(min = 36.dp)) {
        Text("Report", color = TextSubtle, fontSize = 11.sp)
    }
    if (open) ReportDialog(
        title = "Report what the AI wrote",
        note = "This reply" + (if (question.isNotBlank()) " and the question before it go" else " goes") +
            " to the HolySteps team so we can fix what the AI says. Nothing else from this phone is sent.",
        hideName = null,
        onDismiss = { open = false },
        onSend = { reason, details, _, done ->
            viewModel.fileReport(ReportKind.AI, reason, "", "", ContentReports.aiExcerpt(reply, question), details, done)
        }
    )
}

/** Profile → Hidden people: who this person hid, and a way to see each one again. */
@Composable
fun HiddenPeopleDialog(people: Map<String, String>, onShowAgain: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Hidden people", color = TextPrimary) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (people.isEmpty()) Text("You haven't hidden anyone.", color = TextMuted, fontSize = 14.sp)
                else Text("Their posts, comments and reading notes don't show on this phone. They aren't told.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                people.entries.reversed().forEach { (uid, name) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onShowAgain(uid) }) { Text("Show again", color = PurpleText) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = PurpleText) } }
    )
}
