package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.CrisisLine
import com.holysteps.app.data.SafetyLogic
import com.holysteps.app.data.SanctuaryJourney
import com.holysteps.app.data.phoneCountryIso
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*

/** One thing someone may be going through, and the sermon that speaks to it. [group] sorts it onto the screen. */
private data class SermonTopic(val name: String, val feels: String, val sermonId: String, val group: String, val crisisNote: Boolean = false)

/** The headings the struggles are grouped under, in the order they appear. Grouped the way NAMI and NIMH cluster them,
 *  so someone can find what they're carrying without reading all twenty. */
private val GROUPS = listOf(
    "Anxiety and fear",
    "Low and heavy days",
    "Stress, anger and rest",
    "Grief, loss and loneliness",
    "The past and healing",
    "Body, self and new seasons",
)

private val TOPICS = listOf(
    SermonTopic("Anxiety and worry", "Your mind won't stop racing", "facing_01", "Anxiety and fear"),
    SermonTopic("Panic attacks", "Your heart races and you can't catch your breath", "facing_19", "Anxiety and fear"),
    SermonTopic("Fear", "The future scares you", "facing_10", "Anxiety and fear"),
    SermonTopic("Overthinking", "You can't stop replaying it", "facing_11", "Anxiety and fear"),
    SermonTopic("Anxiety in two minutes", "A quick talk with a breathing challenge", "anxiety_maya_jordan", "Anxiety and fear"),
    SermonTopic("When the storm is real", "Life hit hard and you need peace", "joel_peace_be_still", "Anxiety and fear"),

    SermonTopic("Depression", "Heavy days that don't lift", "facing_02", "Low and heavy days", crisisNote = true),
    SermonTopic("Hopelessness", "It's hard to see a way forward", "facing_03", "Low and heavy days", crisisNote = true),
    SermonTopic("Low self-worth", "You don't feel like enough", "facing_07", "Low and heavy days"),
    SermonTopic("Burnout", "You're running on empty", "facing_08", "Low and heavy days"),
    SermonTopic("A cast-down soul", "You're tired in your soul, not just your body", "joel_cast_down", "Low and heavy days"),

    SermonTopic("Stress and overwhelm", "Everything is too much right now", "facing_09", "Stress, anger and rest"),
    SermonTopic("Anger", "Your temper is taking over", "facing_12", "Stress, anger and rest"),
    SermonTopic("Trouble sleeping", "Your mind won't let you rest", "facing_13", "Stress, anger and rest"),

    SermonTopic("Grief", "You lost someone you love", "facing_04", "Grief, loss and loneliness"),
    SermonTopic("Heartbreak", "Someone you loved hurt you or left", "facing_16", "Grief, loss and loneliness"),
    SermonTopic("Loneliness", "You feel alone, even around people", "facing_05", "Grief, loss and loneliness"),

    SermonTopic("Trauma and painful memories", "The past keeps coming back", "facing_14", "The past and healing"),
    SermonTopic("Shame and guilt", "You want to hide from everyone", "joel_genesis_hiding", "The past and healing"),
    SermonTopic("Addiction", "Something has a hold on you", "facing_15", "The past and healing"),

    SermonTopic("Living with pain or illness", "Your body hurts and it won't stop", "facing_18", "Body, self and new seasons"),
    SermonTopic("Comparison", "Everyone else seems further ahead", "facing_17", "Body, self and new seasons"),
    SermonTopic("After having a baby", "You're exhausted and don't feel like yourself", "facing_20", "Body, self and new seasons", crisisNote = true),
)

@Composable
fun SermonTopicsScreen(paid: Boolean, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val country = remember { phoneCountryIso(ctx) }
    val us = CrisisLine.has988(country)
    val dial = if (us) "988" else SafetyLogic.defaultEmergencyNumber(country)
    val topics = remember {
        TOPICS.mapNotNull { t -> com.holysteps.app.data.sanctuaryJourneyById("sermon_${t.sermonId}")?.let { t to it } }
    }
    var chosen by remember { mutableStateOf<Pair<SermonTopic, SanctuaryJourney>?>(null) }
    fun open(url: String) = try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.height(10.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), glow = HarmonyGoldButton, warm = true) {
                    Text("SERMONS FOR WHAT YOU'RE FACING", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("What are you going through?", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light,
                        modifier = Modifier.semantics { heading() })
                    HarmonyItalicAccent(text = "you're not the only one", fontSize = 18)
                    Spacer(Modifier.height(8.dp))
                    Text("Pick what's on your heart and listen to a sermon about it, with what the Bible says and how real people got through it.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(12.dp))
                // Always in reach, above every topic: a sermon is comfort, not crisis care.
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Thinking about ending your life?", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(if (us) "Call or text 988 now. It's free, open all day and night, and you can talk to someone right away."
                         else "Call $dial now, or find a free crisis line in your country.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { try { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dial"))) } catch (_: Exception) {} },
                            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold), shape = RoundedCornerShape(12.dp)) {
                            Text("Call $dial", color = HarmonyOnGold, fontWeight = FontWeight.SemiBold)
                        }
                        if (us) OutlinedButton(onClick = { try { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:988"))) } catch (_: Exception) {} },
                            shape = RoundedCornerShape(12.dp)) { Text("Text 988", color = TextPrimary) }
                        else OutlinedButton(onClick = { open(CrisisLine.DIRECTORY) }, shape = RoundedCornerShape(12.dp)) { Text("Find a helpline", color = TextPrimary) }
                    }
                }
            }
        }
        GROUPS.forEach { group ->
        val rows = topics.filter { it.first.group == group }
        if (rows.isNotEmpty()) {
        item(key = "hdr_$group") {
            Text(group.uppercase(), color = HarmonyAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 6.dp).semantics { heading() })
        }
        items(rows, key = { it.first.sermonId }) { (t, s) ->
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(BgSurface).clickable { chosen = t to s }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t.name, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(t.feels, color = TextMuted, fontSize = 13.sp)
                }
                Text("›", color = GoldText, fontSize = 22.sp)
            }
        }
        } }
        // More sermons for hard seasons (new parents, betrayal, overwhelm, doubt...), one Bible story each.
        item {
            Text("More for hard seasons", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 4.dp))
        }
        items(com.holysteps.app.data.BibleSermons.SEASONS, key = { it.id }) { s ->
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(BgSurface).clickable { onNavigate(if (paid) "sanctuary/${s.id}" else "pricing") }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(s.subtitle, color = TextMuted, fontSize = 13.sp)
                }
                Text(if (paid) "›" else "🔒", color = GoldText, fontSize = if (paid) 22.sp else 15.sp)
            }
        }
        item {
            Text("Sermons can bring comfort and hope, but they don't replace care from a doctor or counselor. If what you're feeling lasts more than two weeks or gets in the way of daily life, please talk to one.",
                color = TextSubtle, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp))
        }
    }

    chosen?.let { (t, s) ->
        AlertDialog(
            onDismissRequest = { chosen = null },
            containerColor = SolidSurface,
            title = { Text(s.title) },
            text = {
                Column {
                    Text("For ${t.name.lowercase()}", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(s.subtitle, color = TextMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("About ${s.minutesLabel}", color = TextMuted, fontSize = 13.sp)
                    if (!paid) {
                        Spacer(Modifier.height(10.dp))
                        Text("Sermons for what you're facing come with the Faith plan. Your free sermon each week is on the Faith tab.",
                            color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    if (t.crisisNote) {
                        Spacer(Modifier.height(10.dp))
                        Text(if (us) "If you're thinking about ending your life, please call or text 988 first." else "If you're thinking about ending your life, please call $dial first.",
                            color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            },
            confirmButton = {
                if (!paid) TextButton(onClick = { chosen = null; onNavigate("pricing") }) {
                    Text("See plans", color = GoldText, fontWeight = FontWeight.SemiBold)
                } else TextButton(onClick = { chosen = null; onNavigate("sanctuary/${s.id}") }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = GoldText)
                    Spacer(Modifier.width(4.dp))
                    Text("Listen now", color = GoldText, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { chosen = null }) { Text("Choose another", color = TextMuted) } }
        )
    }
}
