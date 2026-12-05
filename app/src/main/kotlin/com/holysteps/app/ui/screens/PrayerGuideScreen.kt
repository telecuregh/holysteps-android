package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.holysteps.app.audio.GraceExtras
import com.holysteps.app.audio.GraceReader
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import androidx.compose.ui.text.style.TextOverflow
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*
import java.util.Locale

// ═══════════════════════════════════════════════════════════════════════════════
// "Pray about…": pick a need (sickness, a job, grief…), pray for yourself or for someone by name, with verses,
// prompts and a written prayer Grace can read aloud. Free, like the rest of prayer.
// ═══════════════════════════════════════════════════════════════════════════════

private val PrayTint = Color(0xFFC084FC)

@Composable
private fun prayFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
    focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.2f),
    focusedLabelColor = PurpleText, unfocusedLabelColor = TextMuted, cursorColor = PurplePrimary
)

@Composable
private fun PrayHeader(label: String, title: String, sub: String, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)
    ) {
        Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
        Spacer(Modifier.height(10.dp))
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            glow = HarmonyRingFaith,
            warm = true
        ) {
            Text(label, color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(4.dp))
            Text(title, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light, lineHeight = 30.sp, modifier = Modifier.semantics { heading() })
            HarmonyItalicAccent(
                text = "bring every burden to God",
                fontSize = 18,
                textAlign = TextAlign.Start
            )
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(sub, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

// ─── The topics ─────────────────────────────────────────────────────────────────────────────────────

@Composable
fun PrayerGuideScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val topics = remember(query) { PrayerGuide.search(query) }
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        PrayHeader("🙏 PRAY ABOUT…", "What would you like to pray about?",
            "Pick a need, for yourself or for someone you love. Each one has verses to pray and words to begin with.", onBack)
        OutlinedTextField(
            value = query, onValueChange = { query = it.take(60) }, singleLine = true, colors = prayFieldColors(),
            placeholder = { Text("Search: sick, job, grief, exams…", color = TextSubtle) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(12.dp))
        if (topics.isEmpty()) {
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text("No topic matches “$query”.", color = TextPrimary, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text("You can always pray in your own words, or add it to your Prayer List.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(6.dp))
                Text("Open my Prayer List →", color = PurpleText, fontSize = 13.sp, modifier = Modifier.clickable { onNavigate("prayer_list") })
            }
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            topics.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { t ->
                        Row(
                            Modifier.weight(1f).heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).background(BgSurface)
                                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button) { onNavigate("pray_about/${t.id}") }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(t.emoji, fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(t.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

// ─── One topic ──────────────────────────────────────────────────────────────────────────────────────

private fun Context.shareMessage(text: String) {
    try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr(text)), com.holysteps.app.i18n.tr("Send a message"))) } catch (_: Exception) {}
}

@Composable
fun PrayerTopicScreen(viewModel: AppViewModel, state: AppState, topicId: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val topic = PrayerGuide.byId(topicId)
    if (topic == null) {
        Column(Modifier.fillMaxSize().background(BgDark)) {
            PrayHeader("🙏 PRAY ABOUT…", "Topic not found", "", onBack)
        }
        return
    }
    var forSomeone by rememberSaveable(topicId) { mutableStateOf(false) }
    var name by rememberSaveable(topicId) { mutableStateOf("") }
    var prayed by rememberSaveable(topicId) { mutableStateOf(false) }
    var guideMarked by rememberSaveable(topicId) { mutableIntStateOf(-1) }
    var added by rememberSaveable(topicId) { mutableStateOf(false) }
    val who = PrayerGuide.cleanName(name).takeIf { forSomeone && it.isNotEmpty() }
    val prayer = topic.prayer(who)

    // Grace reads the verses and the prayer (her recordings; the phone's voice is never used).
    var speaking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var readJob by remember { mutableStateOf<Job?>(null) }
    fun stopReading() { readJob?.cancel(); speaking = false }
    fun readAloud() {
        // A typed name can't be recorded in advance: Grace prays "for the one I'm praying for"; the written prayer shows the name.
        val lines = PrayerGuide.spokenLines(topic, who != null, { com.holysteps.app.i18n.tr(it) }, com.holysteps.app.i18n.I18n.spanish)
        speaking = true
        readJob = scope.launch {
            try {
                if (!GraceReader.read(context.applicationContext, GraceExtras.PRAYERS, lines)) {
                    Toast.makeText(context, "Grace's recording couldn't be loaded. Check your connection and try again.", Toast.LENGTH_SHORT).show()
                }
            } finally { speaking = false }
        }
    }
    DisposableEffect(Unit) { onDispose { readJob?.cancel() } }
    // A new name or mode means a new prayer: stop reading the old one.
    LaunchedEffect(prayer) { if (speaking) stopReading() }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        PrayHeader("${topic.emoji} PRAY ABOUT…", topic.title, if (who != null) "Praying for $who" else "", onBack)

        // ── For me / for someone ──
        Row(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(false to "For me", true to "For someone").forEach { (value, label) ->
                val sel = forSomeone == value
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (sel) HarmonyGoldButton else Color.Transparent)
                        .clickable(role = Role.Tab) { forSomeone = value; prayed = false; added = false }
                        .semantics { selected = sel }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { Text(label, color = if (sel) HarmonyOnGold else TextMuted, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp) }
            }
        }
        if (forSomeone) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(PrayerGuide.MAX_NAME); prayed = false; added = false },
                label = { Text("Their name") }, singleLine = true, colors = prayFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
            )
            // People already on the Prayer List, one tap away.
            val known = remember(state.prayerRequests) {
                state.prayerRequests.filter { !it.answered }.map { it.forWhom.trim() }.filter { it.isNotEmpty() && it.length <= PrayerGuide.MAX_NAME }.distinct().take(8)
            }
            if (known.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    known.forEach { k -> AssistChip(onClick = { name = k; prayed = false; added = false }, label = { Text(k) }) }
                }
            }
        }

        // ── Safety and support, where the topic calls for it ──
        if (topic.id == "depression") {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text("If you might hurt yourself, call your local emergency number now, or reach out to a crisis line where you live. You don't have to carry this alone.",
                    color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                // The same in every country: the dialer opens empty, and Find a helpline lists crisis lines by country.
                Text(com.holysteps.app.data.CrisisLine.CALL, color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp).clickable { com.holysteps.app.data.CrisisLine.openDialer(context) })
                Text("Find a helpline", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp).clickable {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(com.holysteps.app.data.CrisisLine.DIRECTORY))) } catch (_: Exception) {}
                    })
            }
        }
        if (topic.id == "addiction") {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
                    .clickable { onNavigate("freedom") }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🕊️", fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Text("Freedom walks with you day by day, free. Open Freedom →", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }

        // ── Verses ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("Pray these verses", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
            topic.verses.forEach { v ->
                Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Open ${v.ref} in the Bible") {
                    onNavigate("bible?book=${Uri.encode(v.book)}&ch=${v.ch}")
                }.padding(vertical = 8.dp)) {
                    Text("“${v.text}”", color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                    Text("${v.ref} · KJV", color = PrayTint.readable(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // ── Prompts ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("As you pray", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            topic.prompts.forEach { p ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("•", color = PrayTint.readable(), fontSize = 14.sp, modifier = Modifier.width(16.dp))
                    Text(p, color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }

        // ── The prayer ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text(if (who != null) "A prayer for $who" else if (forSomeone) "A prayer for them" else "A prayer to begin with",
                color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
            if (forSomeone && who == null) {
                Text("Type their name above and the prayer is worded for them.", color = TextSubtle, fontSize = 12.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text(prayer, color = TextPrimary, fontSize = 16.sp, lineHeight = 25.sp)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { if (speaking) stopReading() else readAloud() },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (speaking) "⏹ Stop reading" else "🔊 Read it to me", color = TextPrimary) }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val clip = androidx.compose.ui.platform.LocalClipboardManager.current
                OutlinedButton(onClick = {
                    clip.setText(androidx.compose.ui.text.AnnotatedString(prayer))
                    android.widget.Toast.makeText(ctx, com.holysteps.app.i18n.tr("Prayer copied"), android.widget.Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) { Text("📋 Copy prayer", color = TextPrimary) }
                OutlinedButton(onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, prayer + "\n\n" + com.holysteps.app.i18n.tr("Shared from HolySteps. Get the app:") + " " + com.holysteps.app.data.AppLinks.shareUrl("prayer"))
                    runCatching { ctx.startActivity(android.content.Intent.createChooser(send, com.holysteps.app.i18n.tr("Share prayer"))) }
                }, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) { Text("↗ Share prayer", color = TextPrimary) }
            }
        }

        // ── After praying ──
        Spacer(Modifier.height(14.dp))
        if (!prayed) {
            Button(
                onClick = {
                    stopReading()
                    prayed = true
                    guideMarked = viewModel.prayedFromGuide()
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
            ) { Text("🙏 Amen, I prayed", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        } else {
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Amen.", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    // Tapped by mistake: takes back the prayer it marked.
                    TextButton(onClick = { viewModel.undoPrayedFromGuide(guideMarked); prayed = false }) { Text("Undo", color = TextMuted, fontSize = 13.sp) }
                }
                Text(if (who != null) "Keep praying for $who. You can come back to this anytime." else "You can come back to this anytime.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                if (!added) {
                    OutlinedButton(onClick = {
                        viewModel.addPrayerRequest(topic.title, who ?: "")
                        added = true
                    }, modifier = Modifier.fillMaxWidth()) { Text("📝 Add to my Prayer List", color = TextPrimary) }
                } else {
                    Text("✓ On your Prayer List", color = GreenText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onNavigate("prayer_list") }.padding(vertical = 6.dp))
                }
                if (who != null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { context.shareMessage(PrayerGuide.messageFor(topic, who)) }, modifier = Modifier.fillMaxWidth()) {
                        Text("💬 Tell $who you prayed", color = TextPrimary, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
