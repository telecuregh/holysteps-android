package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AgeBand
import com.holysteps.app.data.Motivation
import com.holysteps.app.data.MotivationContent
import com.holysteps.app.data.MotivationTopic
import com.holysteps.app.data.ScriptureWidget
import com.holysteps.app.data.TeenMode
import com.holysteps.app.data.holyDataStore
import com.holysteps.app.i18n.I18n
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** What the setting says when motivation is on: the chosen topics' names, in the app's language. */
internal fun motivationTopicNames(content: MotivationContent?, ids: Set<String>, faith: Boolean, teen: Boolean): String =
    content?.effectiveTopics(ids, faith, teen)?.mapNotNull { content.topic(it) }
        ?.joinToString(", ") { MotivationContent.text(it.label, I18n.language) }.orEmpty()

/**
 * "Daily motivation on your home screen": off unless the person turns it on, then one or more topics (chips). Faith
 * topics only with Faith content on, and only teen topics in Teen Mode. Used at sign-up and in Profile.
 * [onSave] gets (on, topics); on is never true without a topic.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MotivationDialog(
    initialOn: Boolean,
    initialTopics: Set<String>,
    faith: Boolean,
    teen: Boolean,
    onDismiss: () -> Unit,
    onSave: (Boolean, Set<String>) -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val content = remember { Motivation.content(ctx) }
    val offered: List<MotivationTopic> = remember(content, faith, teen) { content?.allowedTopics(faith, teen).orEmpty() }
    var on by remember { mutableStateOf(initialOn) }
    // Keep only what may show now (a faith topic picked before Faith content was turned off is dropped here).
    var picked by remember { mutableStateOf(initialTopics.filter { id -> offered.any { it.id == id } }.toSet()) }
    val lang = I18n.language
    val canSave = !on || picked.isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Daily motivation", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Short, encouraging messages on your home screen widget and at the top of Home, from the topics you pick. They're picked on this phone, and nothing is sent anywhere.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Switch) { on = !on }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show motivational messages", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    Switch(checked = on, onCheckedChange = { on = it })
                }
                if (on) {
                    Spacer(Modifier.height(10.dp))
                    Text("Your topics", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        offered.forEach { t ->
                            val sel = t.id in picked
                            val label = MotivationContent.text(t.label, lang)
                            FilterChip(
                                selected = sel,
                                onClick = { picked = if (sel) picked - t.id else picked + t.id },
                                label = { Text(label, fontSize = 13.sp) },
                                modifier = Modifier.semantics { contentDescription = label + ". " + MotivationContent.text(t.blurb, lang) }
                            )
                        }
                    }
                    if (picked.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Pick at least one topic.", color = GoldText, fontSize = 12.sp)
                    } else {
                        Spacer(Modifier.height(8.dp))
                        // What each picked topic is about, in a line each.
                        offered.filter { it.id in picked }.forEach { t ->
                            Text("${MotivationContent.text(t.label, lang)}: ${MotivationContent.text(t.blurb, lang)}",
                                color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                    if (!faith) {
                        Spacer(Modifier.height(8.dp))
                        Text("Faith topics show when Faith content is on.", color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
            }
        },
        confirmButton = {
            // Topics hidden right now (a faith topic in Wellness mode) stay chosen for when they may show again.
            val kept = initialTopics.filter { id -> offered.none { it.id == id } }.toSet()
            TextButton(enabled = canSave, onClick = { onSave(on && picked.isNotEmpty(), picked + kept) }) {
                Text("Save", color = if (canSave) PurplePrimary.readable() else TextSubtle, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

/** The row that opens [MotivationDialog]: "Daily motivation" with the chosen topics, or "Off". */
@Composable
fun MotivationRow(on: Boolean, topicNames: String, faith: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgSurface)
            .border(1.dp, if (on) HarmonyGoldEdge.copy(alpha = 0.55f) else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("✨", fontSize = 24.sp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Daily motivation", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(if (on && topicNames.isNotBlank()) topicNames else "Off. Tap to pick topics.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            if (on) Text(if (faith) "Shown on the home screen widget with your verse." else "Shown on the home screen widget with your reflection.",
                color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}

/** Profile: the daily motivation setting (same dialog as sign-up). Changes redraw the widget at once. */
@Composable
fun MotivationSetting(faith: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val band by TeenMode.band.collectAsState()
    val teen = band == AgeBand.TEEN
    val state by remember { ctx.holyDataStore.data.map { Motivation.isOn(it) to Motivation.topics(it) } }
        .collectAsState(initial = false to emptySet())
    val content = remember { Motivation.content(ctx) }
    var open by remember { mutableStateOf(false) }
    val names = motivationTopicNames(content, state.second, faith, teen)
    // On, but every chosen topic is hidden now (faith topics in Wellness mode): the widget shows no motivation.
    val showsOn = state.first && names.isNotBlank()
    Column(Modifier.padding(horizontal = 20.dp)) {
        MotivationRow(on = showsOn, topicNames = names, faith = faith, onClick = { open = true })
    }
    if (open) MotivationDialog(
        initialOn = state.first, initialTopics = state.second, faith = faith, teen = teen,
        onDismiss = { open = false },
        onSave = { on, topics ->
            open = false
            scope.launch { Motivation.saveAndOfferWidget(ctx, on, topics) }
        }
    )
}

/**
 * The daily motivation card at the top of Home: today's message from the topics the person picked (the same setting, content
 * and wording as the home-screen widget; Wellness mode shows no faith topics). Nothing to see when motivation is off, and
 * "Hide for today" puts it away until tomorrow. Still: no motion.
 */
@Composable
fun MotivationHomeCard(faith: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val band by TeenMode.band.collectAsState()
    val prefs by remember { ctx.holyDataStore.data.map { Triple(Motivation.isOn(it), Motivation.topics(it), Motivation.cardDismissedDay(it)) } }
        .collectAsState(initial = Triple(false, emptySet(), null))
    val content = remember { Motivation.content(ctx) }
    val day = remember { ScriptureWidget.slotNow(System.currentTimeMillis()).second }
    val m = Motivation.cardMessage(content, prefs.first, prefs.second, faith, band == AgeBand.TEEN, com.holysteps.app.data.KidsMode.active, day, prefs.third) ?: return
    val lang = I18n.language
    GlassCard(Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("Motivation", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(ScriptureWidget.motivationText(m, lang), color = TextPrimary, fontSize = 16.sp, lineHeight = 23.sp)
                val ref = ScriptureWidget.motivationRef(m, content, lang)
                if (ref.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text(ref, color = TextSecondary, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Hide for today", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { scope.launch { Motivation.dismissCard(ctx, day) } }
                .padding(vertical = 10.dp, horizontal = 4.dp))
    }
}
