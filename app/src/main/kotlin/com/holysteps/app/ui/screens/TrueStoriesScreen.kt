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
import com.holysteps.app.data.HopeStories
import com.holysteps.app.data.SafetyLogic
import com.holysteps.app.data.phoneCountryIso
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*

/**
 * True stories, on their own — not tucked inside the "what you're going through" sermon topics. Each is a gentle,
 * true-to-life story of someone who came through a hard season, read in the listener's chosen voice, ending in real
 * hope. Comfort, not crisis care, so the helpline stays at the top.
 */
@Composable
fun TrueStoriesScreen(paid: Boolean, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val country = remember { phoneCountryIso(ctx) }
    val us = CrisisLine.has988(country)
    val dial = if (us) "988" else SafetyLogic.defaultEmergencyNumber(country)
    val stories = remember { HopeStories.ALL }
    fun open(url: String) = try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.height(10.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), glow = HarmonyGoldButton, warm = true) {
                    Text("TRUE STORIES", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Someone came through this", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light,
                        modifier = Modifier.semantics { heading() })
                    HarmonyItalicAccent(text = "and so will you", fontSize = 18)
                    Spacer(Modifier.height(8.dp))
                    Text("Real, true-to-life stories of people who went through the hard thing you're carrying, and how, in time, it worked out. Settle in and listen.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(12.dp))
                // Always in reach: a story is comfort, not crisis care.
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
                Spacer(Modifier.height(14.dp))
            }
        }
        items(stories, key = { it.id }) { s ->
            GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .clickable { onNavigate(if (paid) "sanctuary/${s.id}" else "pricing") },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.subtitle, color = HarmonyAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
                        Spacer(Modifier.height(3.dp))
                        Text(s.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Text("A true story · ${s.minutesLabel}", color = TextMuted, fontSize = 12.sp)
                    }
                    Text(if (paid) "›" else "🔒", color = GoldText, fontSize = if (paid) 22.sp else 15.sp)
                }
            }
        }
    }
}
