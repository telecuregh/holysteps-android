package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import com.holysteps.app.data.SERMON_REACTIONS
import com.holysteps.app.data.SermonCommentDoc
import com.holysteps.app.ui.theme.*

/**
 * The congregation's response under a sermon post: worship reactions (one per member) and a comment thread. Each
 * member may remove their own comment; a church leader may remove any. Writes go straight to Firestore, where the
 * rules under /churches/{id}/sermons/{sid} enforce who may do what — so this stays self-contained.
 *
 * Draws no surface of its own: it sits inside the sermon's card, below a divider, so one post reads as one card.
 */
@Composable
fun SermonInteractions(churchId: String, sermonId: String, isLeader: Boolean, myUid: String, myName: String) {
    if (churchId.isBlank() || sermonId.isBlank() || myUid.isBlank()) return
    val base = remember(churchId, sermonId) {
        Firebase.firestore.collection("churches").document(churchId).collection("sermons").document(sermonId)
    }

    var reactions by remember(sermonId) { mutableStateOf<Map<String, String>>(emptyMap()) }
    DisposableEffect(churchId, sermonId) {
        val reg = base.collection("reactions").addSnapshotListener { snap, _ ->
            if (snap != null) reactions = snap.documents
                .associate { it.id to (it.getString("emoji") ?: "") }
                .filterValues { it.isNotBlank() }
        }
        onDispose { reg.remove() }
    }

    var comments by remember(sermonId) { mutableStateOf<List<Pair<String, SermonCommentDoc>>>(emptyList()) }
    DisposableEffect(churchId, sermonId) {
        val reg = base.collection("comments").orderBy("at").addSnapshotListener { snap, _ ->
            if (snap != null) comments = snap.documents.mapNotNull { d ->
                d.toObject(SermonCommentDoc::class.java)?.let { d.id to it }
            }
        }
        onDispose { reg.remove() }
    }

    val mine = reactions[myUid]
    val counts = reactions.values.groupingBy { it }.eachCount()
    val total = reactions.size

    Column(Modifier.fillMaxWidth()) {
        // Worship reactions — one soft tile each; the one you picked glows gold. Label when none yet, count once there are.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SERMON_REACTIONS.forEach { (emoji, label) ->
                val isMine = mine == emoji
                val n = counts[emoji] ?: 0
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (isMine) HarmonyGoldButton.copy(alpha = 0.22f) else NeutralOverlay(0.05f))
                        .border(1.dp, if (isMine) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.20f), RoundedCornerShape(14.dp))
                        .clickable {
                            if (isMine) base.collection("reactions").document(myUid).delete()
                            else base.collection("reactions").document(myUid)
                                .set(mapOf("emoji" to emoji, "at" to System.currentTimeMillis()))
                        }
                        .padding(vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        label,
                        color = if (isMine) GoldText else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isMine) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    if (n > 0) {
                        Spacer(Modifier.height(2.dp))
                        Text("$n", color = if (isMine) GoldText else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (total > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                if (total == 1) "1 response" else "$total responses",
                color = TextSubtle, fontSize = 11.sp
            )
        }

        // Comments.
        if (comments.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            comments.forEach { (cid, cm) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(GoldPrimary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            cm.name.trim().firstOrNull()?.uppercase() ?: "•",
                            color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                cm.name.ifBlank { "Member" }, color = TextPrimary, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(relTime(cm.at), color = TextSubtle, fontSize = 11.sp, maxLines = 1)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(cm.text, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    if (isLeader || cm.uid == myUid) {
                        Text(
                            "Remove", color = TextSubtle, fontSize = 11.sp,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .clickable { base.collection("comments").document(cid).delete() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Add a comment.
        Spacer(Modifier.height(12.dp))
        var draft by remember(sermonId) { mutableStateOf("") }
        fun send() {
            val t = draft.trim().take(1000)
            if (t.isEmpty()) return
            base.collection("comments").document().set(
                mapOf("uid" to myUid, "name" to myName.ifBlank { "Member" }, "text" to t, "at" to System.currentTimeMillis())
            )
            draft = ""
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(1000) },
                placeholder = { Text("Write something kind…", color = TextMuted, fontSize = 13.sp) },
                singleLine = true, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { send() }, enabled = draft.isNotBlank(), shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = HarmonyGoldButton,
                    disabledContainerColor = NeutralOverlay(0.08f)
                )
            ) { Text("Post", color = HarmonyOnGold, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Short, friendly "time ago" for a comment stamp. */
private fun relTime(at: Long): String {
    if (at <= 0L) return ""
    val mins = (System.currentTimeMillis() - at) / 60000L
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "${mins}m"
        mins < 1440 -> "${mins / 60}h"
        mins < 10080 -> "${mins / 1440}d"
        else -> "${mins / 10080}w"
    }
}
