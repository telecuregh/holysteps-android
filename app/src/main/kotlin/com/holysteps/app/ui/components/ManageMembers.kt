package com.holysteps.app.ui.components

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary

/**
 * For a group's owner: take someone out. Removing a person also makes a new invite code (FirebaseRepository
 * .removeMemberAndRenewCode), so the link they had can't bring them back; everyone else keeps their place.
 * [members] are (uid, name) pairs; the owner's own row has no Remove.
 */
@Composable
fun ManageMembersButton(members: List<Pair<String, String>>, myUid: String, onRemove: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    TextButton(onClick = { open = true }, modifier = modifier) { Text("Manage members", color = TextMuted, fontSize = 12.sp) }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Members", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                members.forEachIndexed { i, (uid, name) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name.ifBlank { "Member ${i + 1}" } + if (uid == myUid) " (you)" else "", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (uid != myUid) TextButton(onClick = { confirm = uid to name.ifBlank { "this member" } }) { Text("Remove", fontSize = 13.sp) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Removing someone also makes a new invite code, so old links stop working.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Done") } }
    )
    confirm?.let { (uid, name) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Remove $name?") },
            text = { Text("They won't see this group anymore. They aren't told who removed them. Share the new code with anyone still to join.") },
            confirmButton = { TextButton(onClick = { onRemove(uid); confirm = null; open = false }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }
}
