package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.theme.*

// Men's and Women's Mental Health hubs (matches the iOS MensMindView / WomenMindView): everyday sessions and talks
// with no faith content, and Bible stories (Faith mode only), all read by Grace in the Sanctuary player.

private val MindFreeGreen = Color(0xFFE2BE76)   // one accent: gold (was green)
private fun hubTint(hub: String) = if (hub == "men") Color(0xFF8B5CF6) else Color(0xFFF472B6)
private fun hubFeature(hub: String) = if (hub == "men") Feature.MENS_MIND_AUDIO else Feature.WOMEN_MIND_AUDIO
private fun hubReason(hub: String) = if (hub == "men") PaywallReason.MENS_MIND_AUDIO else PaywallReason.WOMEN_MIND_AUDIO
private fun hubPlan(hub: String) = if (hub == "men") "Wellness plan" else "Cycle plan"

/** Grace's real pace on these recordings is about 200 words a minute, plus the written pauses. */
private fun mindMinutes(j: SanctuaryJourney): String {
    val secs = j.segments.sumOf { s ->
        when (s) {
            is ScriptSegment.Speech -> s.text.split(Regex("\\s+")).size * 60.0 / 200
            is ScriptSegment.Pause -> s.seconds.toDouble()
            is ScriptSegment.Breathe -> (s.pattern.cycleSeconds * s.cycles).toDouble()
        }
    }
    return "${((secs + 30) / 60).toInt().coerceAtLeast(1)} min"
}

/** The card on the Men's screen and the Cycle screen that opens the hub. */
@Composable
fun MindEntryCard(hub: String, onOpen: () -> Unit) {
    val tint = hubTint(hub)
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = 0.10f)).border(1.dp, tint.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (hub == "men") "🧠" else "💜", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(if (hub == "men") "Men's Mental Health" else "Women's Mental Health", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                if (hub == "men") "Talks and audio on depression, anger, grief, anxiety, burnout and more. Read by Grace."
                else "Talks and audio on anxiety, PMDD, postpartum, grief, burnout and more. Read by Grace.",
                color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp
            )
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}

/**
 * The "Mental Health" sub-tab on the Cycle (women) and Men's screens, and the full hub. Sessions and talks cover the
 * same topics, so they're one list filtered by topic; Bible stories are their own tab (Faith mode). A plain Column in
 * the tab (those screens already scroll).
 */
@Composable
fun MindHubTab(viewModel: AppViewModel, state: AppState, hub: String, onNavigate: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        MindHubHeader(hub, big = false)
        if (hub == "men") MoodCheckRow(onNavigate)
        MindMerged(viewModel, state, hub, onNavigate)
        Text("Not medical advice. In a crisis, call your local emergency number or a crisis line where you live.", color = TextSubtle, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

@Composable
fun MindHubScreen(viewModel: AppViewModel, state: AppState, hub: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        Column(Modifier.padding(top = 48.dp, start = 20.dp, end = 20.dp)) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.height(8.dp))
        }
        MindHubHeader(hub, big = true)
        if (hub == "men") MoodCheckRow(onNavigate)
        MindMerged(viewModel, state, hub, onNavigate)
        Text("Not medical advice. In a crisis, call your local emergency number or a crisis line where you live.", color = TextSubtle, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun MindHubHeader(hub: String, big: Boolean) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text(if (hub == "men") "🧠 Men's Mental Health" else "💜 Women's Mental Health", color = TextPrimary,
            fontSize = if (big) 26.sp else 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(4.dp))
        Text(
            if (hub == "men") "Spoken guidance for depression, anger, grief, anxiety, burnout and recovery. Read by Grace. Private, on your phone."
            else "Spoken guidance for anxiety, PMS/PMDD, postpartum, grief, burnout and self-worth. Read by Grace. Private, on your phone.",
            color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp
        )
    }
}

@Composable
private fun MoodCheckRow(onNavigate: (String) -> Unit) {
    // The private mood check sits here with the audio (as on the iPhone), not in More.
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(NeutralOverlay(0.05f)).border(1.dp, Color(0xFFA78BFA).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button) { onNavigate("men_mood") }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🧠", fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Mood check-in", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("A private 1-minute check, with crisis help one tap away", color = TextMuted, fontSize = 12.sp)
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}

/** Sessions and talks as one list by topic; Bible stories in their own tab. Talks keep their "Sources" link. */
@Composable
private fun MindMerged(viewModel: AppViewModel, state: AppState, hub: String, onNavigate: (String) -> Unit) {
    val faith = state.user.contentMode.isFaith
    val tint = hubTint(hub)
    val stories = remember(hub) { MindLibrary.list(hub, MindKind.STORY) }
    val merged = remember(hub) { MindLibrary.list(hub, MindKind.SESSION) + MindLibrary.list(hub, MindKind.TALK) }
    val topics = remember(hub) { listOf("All") + merged.map { it.category }.distinct() }
    var tab by rememberSaveable(hub) { mutableIntStateOf(0) }
    var topic by rememberSaveable(hub) { mutableStateOf("All") }
    var sourcesFor by remember { mutableStateOf<MindItem?>(null) }
    // Women: mental health only, in two tabs (Listen, Check-ins). Their Bible stories live in Faith > Bible.
    // Men keep their Bible stories tab.
    val women = hub == "women"
    if (women) {
        Spacer(Modifier.height(4.dp))
        com.holysteps.app.ui.components.SubTabs(listOf("Listen", "Check-ins"), tab, { tab = it })
    } else if (faith && stories.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        com.holysteps.app.ui.components.SubTabs(listOf("Mental health", "Bible stories"), tab, { tab = it })
    }
    if (women && tab == 1) {
        MindSectionHeader("Check-ins", "Private, on your phone. Nothing is shared.")
        MoodCheckRow(onNavigate)
        CheckInRow("🤱", "Postpartum check-in", "The Edinburgh (EPDS) and PHQ-9 check-ins, tips, and help for you and your partner") {
            onNavigate(com.holysteps.app.navigation.Screen.NewParents.route)
        }
    } else if (!women && tab == 1 && faith) {
        MindSectionHeader("Bible stories, read by Grace", "Stories from Scripture about what you might be going through.")
        stories.forEach { m -> MindRow(m, state, tint, onOpen = { open(viewModel, state, m, onNavigate) }) }
    } else {
        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            topics.forEach { c ->
                val on = c == topic
                Text(c, color = if (on) Color.White else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) tint else NeutralOverlay(0.06f))
                        .clickable { topic = c }.padding(horizontal = 14.dp, vertical = 7.dp))
            }
        }
        if (topic == "All") MindForYou(viewModel, state, hub, merged, tint, onNavigate)
        Text("Sessions and talks, read by Grace. Practical, with no faith content; talks list their sources.",
            color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp))
        merged.filter { topic == "All" || it.category == topic }.forEach { m ->
            MindRow(m, state, tint, onOpen = { open(viewModel, state, m, onNavigate) },
                onSources = if (m.kind == MindKind.TALK && m.sources.isNotEmpty()) ({ sourcesFor = m }) else null)
        }
    }
    sourcesFor?.let { m ->
        val uri = LocalUriHandler.current
        AlertDialog(
            onDismissRequest = { sourcesFor = null },
            confirmButton = { TextButton(onClick = { sourcesFor = null }) { Text("Close") } },
            title = { Text("Sources") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(m.journey.title, fontWeight = FontWeight.SemiBold)
                    m.sources.forEach { s -> Text("↗ ${s.title}", color = PurpleText, fontSize = 13.sp, modifier = Modifier.clickable { runCatching { uri.openUri(s.url) } }) }
                    Text("These talks share general information, not medical advice. Talk to your doctor about your own care.", color = TextSubtle, fontSize = 11.sp)
                }
            }
        )
    }
}

@Composable
fun MindTalksScreen(viewModel: AppViewModel, state: AppState, hub: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val tint = hubTint(hub)
    var selected by rememberSaveable { mutableStateOf("All") }
    var sourcesFor by remember { mutableStateOf<MindItem?>(null) }
    val cats = remember(hub) { listOf("All") + MindLibrary.categories(hub, MindKind.TALK) }
    val talks = MindLibrary.list(hub, MindKind.TALK).filter { selected == "All" || it.category == selected }
    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Column(Modifier.padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 10.dp)) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(8.dp))
                Text("Mental health talks", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(4.dp))
                Text(
                    (if (hub == "men") "Straight talk on what men go through" else "Honest talk on what women go through") +
                        ", read by Grace. The talks list their sources; the shorter sessions are general guidance.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp
                )
                Text("Not medical advice. In a crisis, call your local emergency number or a crisis line where you live.", color = TextSubtle, fontSize = 11.sp)
            }
        }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp)) {
                items(cats) { c ->
                    val on = c == selected
                    Text(c, color = if (on) Color.White else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) tint else NeutralOverlay(0.06f))
                            .clickable { selected = c }.padding(horizontal = 14.dp, vertical = 7.dp))
                }
            }
        }
        items(talks, key = { it.journey.id }) { m ->
            MindRow(m, state, tint, onOpen = { open(viewModel, state, m, onNavigate) }, onSources = { sourcesFor = m })
        }
    }
    sourcesFor?.let { m ->
        val uri = LocalUriHandler.current
        AlertDialog(
            onDismissRequest = { sourcesFor = null },
            confirmButton = { TextButton(onClick = { sourcesFor = null }) { Text("Close") } },
            title = { Text("Sources") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(m.journey.title, fontWeight = FontWeight.SemiBold)
                    m.sources.forEach { s ->
                        Text("↗ ${s.title}", color = PurpleText, fontSize = 13.sp,
                            modifier = Modifier.clickable { runCatching { uri.openUri(s.url) } })
                    }
                    Text("These talks share general information, not medical advice. Talk to your doctor about your own care.",
                        color = TextSubtle, fontSize = 11.sp)
                }
            }
        )
    }
}

private fun open(viewModel: AppViewModel, state: AppState, m: MindItem, onNavigate: (String) -> Unit) {
    if (m.journey.premium && !state.user.canUse(hubFeature(m.hub))) return   // locked rows can't be tapped
    onNavigate("sanctuary/${m.journey.id}")
}

@Composable
private fun MindSectionHeader(title: String, sub: String) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp)) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.semantics { heading() })
        Text(sub, color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun MindRow(m: MindItem, state: AppState, tint: Color, onOpen: () -> Unit, onSources: (() -> Unit)? = null) {
    val locked = m.journey.premium && !state.user.canUse(hubFeature(m.hub))
    val played = m.journey.id in state.audioSessionCompleted
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(NeutralOverlay(0.04f)).then(if (locked) Modifier.lockedLook() else Modifier.clickable(onClick = onOpen)).padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.journey.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(m.journey.subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(mindMinutes(m.journey), color = TextSubtle, fontSize = 11.sp)
                    Text(m.category, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    when {
                        locked -> Text(hubPlan(m.hub), color = TextMuted, fontSize = 11.sp)
                        !m.journey.premium && !played -> Text("Free", color = MindFreeGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(when { locked -> "🔒"; played -> "✓"; else -> "▶" }, color = if (locked) TextMuted else tint, fontSize = 18.sp)
        }
        if (onSources != null && m.sources.isNotEmpty()) {
            Text("Sources", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 6.dp).clickable(onClick = onSources))
        }
    }
}

@Composable
private fun CheckInRow(emoji: String, title: String, sub: String, onOpen: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(NeutralOverlay(0.05f)).border(1.dp, Color(0xFFF472B6).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(sub, color = TextMuted, fontSize = 12.sp)
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}

/** Faith > Bible: the Bible stories Grace reads for hard days, for women and for men, in two tabs. */
@Composable
fun BibleHardDaysScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(if (state.user.gender == com.holysteps.app.data.UserGender.MALE) 1 else 0) }
    val hub = if (tab == 0) "women" else "men"
    val stories = remember(hub) { MindLibrary.list(hub, MindKind.STORY) }
    val cats = remember(hub) { listOf("All") + stories.map { it.category }.distinct() }
    var topic by rememberSaveable(hub) { mutableStateOf("All") }
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        Column(Modifier.padding(top = 48.dp, start = 20.dp, end = 20.dp)) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.height(8.dp))
            Text("📖 Bible stories for hard days", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            Text("Stories from Scripture about what you might be going through, read by Grace.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(12.dp))
        com.holysteps.app.ui.components.SubTabs(listOf("For women", "For men"), tab, { tab = it })
        Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cats.forEach { c ->
                val on = c == topic
                Text(c, color = if (on) Color.White else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) hubTint(hub) else NeutralOverlay(0.06f))
                        .clickable { topic = c }.padding(horizontal = 14.dp, vertical = 7.dp))
            }
        }
        stories.filter { topic == "All" || it.category == topic }.forEach { m ->
            MindRow(m, state, hubTint(hub), onOpen = { open(viewModel, state, m, onNavigate) })
        }
        Spacer(Modifier.height(80.dp))
    }
}

/**
 * One pick for right now, learned from her: the topic she keeps coming back to, the week before her period
 * (PMS/PMDD), or the new-parent season (postpartum). Skips what she heard recently.
 */
internal fun mindPickFor(ctx: android.content.Context, state: AppState, hub: String, items: List<MindItem>): Pair<MindItem, String>? {
    val items = items.filter { !it.journey.premium || state.user.canUse(hubFeature(hub)) }
    if (items.isEmpty()) return null
    val recent = com.holysteps.app.data.ListenPlanner.recent(ctx)
    val byId = items.associateBy { it.journey.id }
    val heardCats = recent.mapNotNull { byId[it]?.category }
    val usual = heardCats.groupingBy { it }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 2 }?.key
    val (cat, why) = when {
        hub == "women" && state.postpartumChecks.isNotEmpty() -> "Postpartum" to "For the new-parent season"
        hub == "women" && state.cyclePhase == com.holysteps.app.data.CyclePhase.LUTEAL -> "PMS/PMDD" to "For the days before your period"
        usual != null -> usual to "Because you often listen to $usual"
        else -> null to "A good place to start"
    }
    val fresh = items.filter { it.journey.id !in recent.takeLast(5) }
    val m = fresh.firstOrNull { it.category == cat } ?: items.firstOrNull { it.category == cat } ?: fresh.firstOrNull() ?: items.first()
    return m to (if (m.category == cat) why else "A good place to start")
}

@Composable
private fun MindForYou(viewModel: AppViewModel, state: AppState, hub: String, items: List<MindItem>, tint: Color, onNavigate: (String) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val pick = remember(hub, state.cyclePhase, state.postpartumChecks.size, state.audioSessionCompleted) { mindPickFor(ctx, state, hub, items) } ?: return
    val (m, why) = pick
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(tint.copy(alpha = 0.16f)).border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button) { open(viewModel, state, m, onNavigate) }.padding(16.dp)
    ) {
        Text("FOR YOU NOW", color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(m.journey.title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(why + " · " + mindMinutes(m.journey), color = TextMuted, fontSize = 12.sp)
    }
}
