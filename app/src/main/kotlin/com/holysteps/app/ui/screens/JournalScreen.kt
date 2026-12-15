package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.JOURNAL_PROMPTS
import com.holysteps.app.data.LocalContentMode
import com.holysteps.app.data.WELLNESS_JOURNAL_PROMPTS
import com.holysteps.app.data.JournalEntry
import com.holysteps.app.data.JOURNAL_FREE_DAYS
import com.holysteps.app.data.canUse
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun JournalScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit = {}) {
    // Saved across rotation, a theme or font change and process death, so a half-written entry is never lost.
    var showNewEntry by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var selectedEntry by remember { mutableStateOf<JournalEntry?>(null) }
    // An entry with crisis words: the local crisis card first; its text goes to the AI only on "Send to AI anyway".
    var crisisText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    crisisText?.let { t ->
        val aiPossible = com.holysteps.app.data.AiHealthContext.journalMayUseAi(state.aiFeaturesOn,
            com.holysteps.app.data.AiDataUse.mayUseHealth(state.aiFeaturesOn, state.aiUseMyData, state.aiHealthContext))
        androidx.compose.ui.window.Dialog(onDismissRequest = { crisisText = null }) {
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(16.dp)) {
                com.holysteps.app.ui.components.CrisisCard(onSafetyPlan = { crisisText = null; showNewEntry = false; onNavigate(com.holysteps.app.data.CrisisWords.SAFETY_PLAN_ROUTE) })
                Spacer(Modifier.height(12.dp))
                Button(onClick = { viewModel.saveJournalEntry(t); crisisText = null; showNewEntry = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save on my phone only")
                }
                if (aiPossible) TextButton(onClick = { viewModel.saveJournalEntry(t, sendAnyway = true); crisisText = null; showNewEntry = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save and send to AI anyway", color = TextMuted)
                }
                TextButton(onClick = { crisisText = null }, modifier = Modifier.fillMaxWidth()) { Text("Keep writing", color = TextMuted) }
            }
        }
    }

    // The phone's Back closes the open entry or the writing page first, instead of leaving the journal (and the draft).
    androidx.activity.compose.BackHandler(enabled = showNewEntry || selectedEntry != null) {
        if (showNewEntry) showNewEntry = false else selectedEntry = null
    }

    when {
        showNewEntry -> NewJournalEntryView(
            isLoading = state.journalLoading,
            onSave = { text ->
                if (com.holysteps.app.data.CrisisWords.matches(text)) crisisText = text
                else { viewModel.saveJournalEntry(text); showNewEntry = false }
            },
            onBack = { showNewEntry = false }
        )
        selectedEntry != null -> JournalEntryDetailView(
            entry = selectedEntry!!,
            onBack = { selectedEntry = null },
            viewModel = viewModel
        )
        else -> {
            // Older entries stay saved on the phone; any plan shows the whole journal.
            val visible = com.holysteps.app.data.visibleJournal(state.journalEntries, state.user.canUse(com.holysteps.app.data.Feature.JOURNAL_HISTORY))
            JournalListView(
                entries = visible,
                olderHidden = state.journalEntries.size - visible.size,
                onUnlock = { viewModel.showPaywall(com.holysteps.app.data.PaywallReason.JOURNAL_LIMIT) },
                onNewEntry = { showNewEntry = true },
                onSelectEntry = { selectedEntry = it }
            )
        }
    }
}

// ─────────────────────────────────────────────
// Journal List
// ─────────────────────────────────────────────

@Composable
private fun JournalListView(
    entries: List<JournalEntry>,
    olderHidden: Int,
    onUnlock: () -> Unit,
    onNewEntry: () -> Unit,
    onSelectEntry: (JournalEntry) -> Unit
) {
    val faith = LocalContentMode.current.isFaith
    Box(modifier = Modifier.fillMaxSize().background(BgDark)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBrush(Brush.verticalGradient(listOf(Deep(0xFF1E0A3C), BgDark))))
                        .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)
                ) {
                    Column {
                        Text(if (faith) "📓 Faith Journal" else "📓 Journal", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Your Reflections", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(if (faith) "${entries.size} ${if (entries.size == 1) "entry" else "entries"} · scripture reflections" else "${entries.size} ${if (entries.size == 1) "entry" else "entries"} · personal reflections", color = TextMuted, fontSize = 12.sp)
                    }
                }
            }

            if (entries.isEmpty() && olderHidden == 0) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("📓", fontSize = 56.sp)
                        Spacer(Modifier.height(16.dp))
                        Text("Your first entry awaits", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text(if (faith) "Write about your day, what you're feeling,\nor what God is showing you. You will\nreceive a personalized scripture reflection."
                            else "Write about your day, what you're feeling,\nor what you're working toward. You will\nreceive a short personal reflection.",
                            color = TextMuted, fontSize = 14.sp, lineHeight = 22.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            } else {
                items(entries, key = { it.id }) { entry ->
                    JournalEntryCard(entry = entry, onClick = { onSelectEntry(entry) })
                }
            }
            if (olderHidden > 0) {
                item {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(PurplePrimary.copy(alpha = 0.16f))
                            .clickable(onClickLabel = "See plans", onClick = onUnlock)
                            .padding(16.dp)
                    ) {
                        Text(if (olderHidden == 1) "👑 1 older entry" else "👑 $olderHidden older entries", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Free shows your last $JOURNAL_FREE_DAYS days. Everything you wrote is safe on this phone, and any plan opens your whole journal.",
                            color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                        // The whole journal is always theirs to take: Download my data has every entry (journal.csv).
                        var showDownload by remember { mutableStateOf(false) }
                        TextButton(onClick = { showDownload = true }, contentPadding = PaddingValues(0.dp)) {
                            Text(JOURNAL_DOWNLOAD_ALL, color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (showDownload) DownloadMyDataDialog(onDismiss = { showDownload = false })
                    }
                }
            }
        }

        // FAB
        FloatingActionButton(
            onClick = onNewEntry,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp),
            containerColor = accentFill(PurplePrimary),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Add, null, tint = Color.White)
                Text("New Entry", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun JournalEntryCard(entry: JournalEntry, onClick: () -> Unit) {
    val dateDisplay = try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val date = sdf.parse(entry.dateKey)
        val display = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        display.format(date ?: Date())
    } catch (_: Exception) { entry.dateKey }

    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NeutralOverlay(0.03f))
            .border(1.dp, NeutralOverlay(0.07f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(dateDisplay, color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            if (entry.aiReflection.isNotBlank()) {
                // Reflections written on the phone (AI off or offline) start from these two fixed texts.
                val fromAi = entry.aiReflection != com.holysteps.app.data.WELLNESS_JOURNAL_FALLBACK && !entry.aiReflection.startsWith("\"He gives strength to the weary.\"")
                Text("Reflection", color = GoldPrimary.readable(), fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            entry.text.take(140) + if (entry.text.length > 140) "..." else "",
            color = TextPrimary.copy(alpha = 0.85f),
            fontSize = 14.sp,
            lineHeight = 22.sp
        )
        if (entry.aiReflection.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = NeutralOverlay(0.06f))
            Spacer(Modifier.height(10.dp))
            Text(
                "\"${entry.aiReflection.take(100)}...\"",
                color = PurpleText.copy(alpha = 0.8f),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                fontStyle = FontStyle.Italic
            )
        }
    }
}

// ─────────────────────────────────────────────
// New Entry
// ─────────────────────────────────────────────

@Composable
private fun NewJournalEntryView(
    isLoading: Boolean,
    onSave: (String) -> Unit,
    onBack: () -> Unit
) {
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val wordCount = text.trim().split("\\s+".toRegex()).count { it.isNotBlank() }
    val faith = LocalContentMode.current.isFaith
    val prompts = if (faith) JOURNAL_PROMPTS else WELLNESS_JOURNAL_PROMPTS
    var currentPrompt by remember { mutableStateOf(prompts.random()) }

    Column(
        modifier = Modifier.fillMaxSize().background(BgDark)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, null, tint = TextMuted)
            }
            Text("New Entry", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f))
            Text("$wordCount words", color = TextMuted, fontSize = 12.sp)
        }

        // Prompt hint
        Box(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(PurplePrimary.copy(alpha = 0.1f))
                .border(1.dp, PurplePrimary.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                .clickable { currentPrompt = (prompts - currentPrompt).random() }
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("💡", fontSize = 14.sp)
                Spacer(Modifier.width(8.dp))
                Text(currentPrompt, color = PurpleText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("refresh", color = PurpleText.copy(alpha = 0.5f), fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Text input
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .weight(1f),
            placeholder = {
                Text(
                    if (faith) "Write freely... this is between you and God." else "Write freely... this is just for you.",
                    color = TextMuted.copy(alpha = 0.5f),
                    fontSize = 15.sp,
                    lineHeight = 24.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PurplePrimary.copy(alpha = 0.5f),
                unfocusedBorderColor = NeutralOverlay(0.08f),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = PurpleLight,
                focusedContainerColor = Color(0xFF0F0A20),
                unfocusedContainerColor = Color(0xFF0F0A20)
            ),
            shape = RoundedCornerShape(16.dp),
            textStyle = LocalTextStyle.current.copy(fontSize = 15.sp, lineHeight = 26.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default)
        )

        Spacer(Modifier.height(16.dp))

        // AI reflection note
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(if (faith) "A personalized scripture reflection will be generated after you save." else "A short personal reflection will be generated after you save.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
        }

        Spacer(Modifier.height(12.dp))

        // Save button
        Button(
            onClick = { if (text.isNotBlank() && !isLoading) onSave(text) },
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)),
            enabled = text.isNotBlank() && !isLoading
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = onAccent(PurplePrimary), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Preparing your reflection...", color = onAccent(PurplePrimary))
            } else {
                Text("Save Entry", color = onAccent(PurplePrimary), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

// ─────────────────────────────────────────────
// Entry Detail
// ─────────────────────────────────────────────

@Composable
private fun JournalEntryDetailView(entry: JournalEntry, onBack: () -> Unit, viewModel: AppViewModel) {
    val dateDisplay = try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val date = sdf.parse(entry.dateKey)
        val display = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        display.format(date ?: Date())
    } catch (_: Exception) { entry.dateKey }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BgDark),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, null, tint = TextMuted)
                }
                Text("Journal Entry", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f))
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(dateDisplay, color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(16.dp))
                Text(entry.text, color = TextPrimary, fontSize = 15.sp, lineHeight = 28.sp)
            }
        }

        if (entry.aiReflection.isNotBlank()) {
            item {
                Spacer(Modifier.height(24.dp))
                Column(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBrush(Brush.linearGradient(listOf(Deep(0xFF2D1B69), BgSurface))))
                        .border(1.dp, PurplePrimary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (LocalContentMode.current.isFaith) "Faith Reflection" else "Reflection", color = PurpleText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        entry.aiReflection,
                        color = TextPrimary.copy(alpha = 0.9f),
                        fontSize = 14.sp,
                        lineHeight = 24.sp,
                        fontStyle = FontStyle.Italic
                    )
                    // Only the reflection is sent with a report, never the journal entry itself.
                    com.holysteps.app.ui.components.AiReportLink(viewModel, entry.aiReflection)
                    // Only the reflection is shared, never the journal entry itself.
                    com.holysteps.app.ui.ShareQuoteLink(entry.aiReflection)
                }
            }
        }
    }
}

/** On the free app's "older entries" card: every entry, old ones included, is in Download my data (journal.csv). */
internal const val JOURNAL_DOWNLOAD_ALL = "Download my whole journal"
