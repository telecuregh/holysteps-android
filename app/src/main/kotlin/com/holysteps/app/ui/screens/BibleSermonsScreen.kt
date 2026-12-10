package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.BibleSermons
import com.holysteps.app.data.SanctuaryJourney
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*

/** Through the Bible: Joel's sermon on each of the 66 books, Genesis to Revelation. Paid plans only. */
@Composable
fun BibleSermonsScreen(paid: Boolean, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val sermonDay = (com.holysteps.app.data.SermonWeek.settings.collectAsState().value ?: remember { com.holysteps.app.data.SermonWeek.load(ctx) }).day
    val today = com.holysteps.app.data.todayEpochDay()
    // Only the books released so far are shown, newest first: one new book each week, never the ones still to come.
    val released = com.holysteps.app.data.SermonWeekLogic.booksReleased(today, sermonDay, BibleSermons.BOOKS.size)
    val books = remember(released) { BibleSermons.BOOKS.take(released).reversed()
        .filter { !com.holysteps.app.data.TeenMode.isTeen || com.holysteps.app.data.TeenProfile.allowsSession(it.id) } }
    val daysToNext = com.holysteps.app.data.SermonWeekLogic.daysUntil(today, sermonDay).let { if (it == 0) 7 else it }
    var locked by remember { mutableStateOf<SanctuaryJourney?>(null) }

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(10.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), glow = HarmonyGoldButton, warm = true) {
                    Text("THROUGH THE BIBLE", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("A new book every week", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light,
                        modifier = Modifier.semantics { heading() })
                    HarmonyItalicAccent(text = "Genesis to Revelation", fontSize = 18)
                    Spacer(Modifier.height(8.dp))
                    Text((if (paid) "A sermon on each book of the Bible, with the stories, the verses and what they mean for your life today. "
                          else "A sermon on each book of the Bible, with the Faith plan. ") +
                         "$released of 66 so far" + (if (released < BibleSermons.BOOKS.size) "; the next one comes in $daysToNext ${if (daysToNext == 1) "day" else "days"}." else "."),
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
        }
        items(books, key = { it.id }) { s ->
            val n = s.id.removePrefix("sermon_faith_").toIntOrNull() ?: 0
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(BgSurface)
                    .clickable { if (paid) onNavigate("sanctuary/${s.id}") else locked = s }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (n == released) "New" else "$n", color = GoldText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(42.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(s.subtitle.substringBefore(" · "), color = TextMuted, fontSize = 13.sp)
                }
                Text(if (paid) "›" else "🔒", color = GoldText, fontSize = if (paid) 22.sp else 15.sp)
            }
        }
    }

    locked?.let { s ->
        AlertDialog(
            onDismissRequest = { locked = null },
            containerColor = SolidSurface,
            title = { Text(s.title) },
            text = { Text("Sermons through the Bible come with the Faith plan. Your free sermon each week is on the Faith tab.", color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp) },
            confirmButton = { TextButton(onClick = { locked = null; onNavigate("pricing") }) { Text("See plans", color = GoldText, fontWeight = FontWeight.SemiBold) } },
            dismissButton = { TextButton(onClick = { locked = null }) { Text("Not now", color = TextMuted) } }
        )
    }
}
