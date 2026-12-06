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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextAlign
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.components.ProgressBar
import com.holysteps.app.ui.theme.*

/** Walk through the Bible: every kilometer opens the next chapter, Genesis 1 to Revelation 22. */
@Composable
fun BibleWalkScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit, onRead: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val p = remember(state.bibleWalkStart, state.bibleWalkBank, state.bibleWalkBankedTo, state.bibleWalkRead, state.todaySteps, state.stepHistory) {
        viewModel.bibleWalkProgress(state)
    }
    LaunchedEffect(p.unlocked, state.bibleWalkStart) { viewModel.noteBibleWalk() }
    val unit = state.user.distanceUnit
    var confirmRestart by remember { mutableStateOf(false) }
    fun read(n: Int) {
        BibleWalk.chapter(n).let { (b, c) -> onRead("bible?book=${android.net.Uri.encode(b.name)}&ch=$c") }
    }

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth()
                    .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)
            ) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(10.dp))
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    glow = HarmonyGoldButton,
                    warm = true
                ) {
                    Text("📖 WALK THROUGH THE BIBLE", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (!p.started) (if (unit == DistanceUnit.MILES) "About 1,300 steps, one chapter" else "One kilometer, one chapter")
                        else if (p.unlocked == 0) "Genesis 1 is ${"%,d".format(p.stepsToNext)} steps away"
                        else "You've walked into ${BibleWalk.label(p.unlocked)}",
                        color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light, modifier = Modifier.semantics { heading() }
                    )
                    HarmonyItalicAccent(
                        text = "step by step through Scripture",
                        fontSize = 18,
                        textAlign = TextAlign.Start
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        (if (unit == DistanceUnit.MILES) "Every 1,300 steps or so (about 0.6 mile)" else "Every kilometer you walk") + " opens the next chapter, from Genesis to Revelation: ${"%,d".format(BibleWalk.TOTAL)} chapters, " +
                            "${unit.compactText(BibleWalk.TOTAL.toDouble())}. About ${"%,d".format(BibleWalk.stepsPerChapter())} steps a chapter, wherever you walk.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }
            }
        }

        if (!p.started) {
            item {
                Button(
                    onClick = { viewModel.startBibleWalk() },
                    colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(20.dp).fillMaxWidth().height(52.dp)
                ) { Text("Start at Genesis 1 today", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
            return@LazyColumn
        }

        item {
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), glow = HarmonyGoldButton) {
                ProgressBar(progress = p.fraction, color = HarmonyGoldButton, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(
                    "${"%,d".format(p.unlocked)} of ${"%,d".format(BibleWalk.TOTAL)} chapters · ${BibleWalk.booksDone(p.unlocked)} of 66 books · ${unit.valueText(p.km)} ${unit.short} walked",
                    color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
                if (!p.finished) Text(
                    "${"%,d".format(p.stepsToNext)} more steps opens ${BibleWalk.label(p.unlocked + 1)}.",
                    color = TextMuted, fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Started ${startedLabel(state.bibleWalkStart)}. It's always on: every step you take counts, whether you record a walk or not.",
                    color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp
                )
                if (!p.finished) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onRead("walk") },
                        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                    ) { Text("Start a walk", color = HarmonyOnGold, fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        item {
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth()) {
                Text("Your reading", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(4.dp))
                if (p.waiting > 0) {
                    val next = p.read + 1
                    Text(
                        "Next to read: ${BibleWalk.label(next)}" + if (p.waiting > 1) " · ${p.waiting} chapters ready" else "",
                        color = TextSecondary, fontSize = 14.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { read(next) }, colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold), shape = RoundedCornerShape(14.dp)) {
                            Text("Read ${BibleWalk.label(next)}", color = HarmonyOnGold, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(onClick = { viewModel.markBibleChapterRead() }, shape = RoundedCornerShape(12.dp)) {
                            Text("✓ I read it", color = GreenPrimary.readable())
                        }
                    }
                } else if (p.unlocked == 0) {
                    Text(if (unit == DistanceUnit.MILES) "Walk your first 0.6 mile to open Genesis 1." else "Walk your first kilometer to open Genesis 1.", color = TextSecondary, fontSize = 14.sp)
                } else {
                    Text(
                        if (p.finished) "You've read every chapter. Well done, good and faithful servant."
                        else "You're all caught up. Keep walking to open ${BibleWalk.label(p.unlocked + 1)}.",
                        color = TextSecondary, fontSize = 14.sp
                    )
                }
                if (p.read > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text("Undo: I didn't read ${BibleWalk.label(p.read)}", color = TextSubtle, fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { viewModel.markBibleChapterRead(false) }.padding(vertical = 4.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text("Each chapter opens in the HolySteps Bible.", color = TextSubtle, fontSize = 11.sp)
            }
        }

        item {
            Text("The books", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp).semantics { heading() })
        }
        var before = 0
        val rows = BibleWalk.BOOKS.map { b -> val r = Triple(b, before, (p.unlocked - before).coerceIn(0, b.chapters)); before += b.chapters; r }
        items(rows, key = { it.first.name }) { (b, startAt, open) ->
            val done = open == b.chapters
            val current = !done && open > 0 || (!done && startAt == p.unlocked && !p.finished)
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 3.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (current) HarmonyGoldButton.copy(alpha = 0.18f) else BgSurface)
                    .border(1.dp, if (current) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    .clickable(enabled = open > 0) { read(startAt + open) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (done) "✅" else if (current) "📖" else "▫️", fontSize = 14.sp)
                Spacer(Modifier.width(10.dp))
                Text(b.name, color = if (open > 0) TextPrimary else TextMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("$open / ${b.chapters}", color = TextSubtle, fontSize = 12.sp)
            }
        }

        item {
            OutlinedButton(onClick = { confirmRestart = true }, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(20.dp).fillMaxWidth()) {
                Text(if (p.finished) "Walk through the Bible again" else "Start over at Genesis 1", color = HarmonyAccent)
            }
        }
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text("Start again at Genesis 1?") },
            text = { Text("Your walk through the Bible starts over from today. Chapters you opened and read so far are cleared.") },
            confirmButton = { TextButton(onClick = { viewModel.startBibleWalk(); confirmRestart = false }) { Text("Start again") } },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text("Not now") } }
        )
    }
}

/** "2026-11-21" → "Nov 21" (or "Nov 21, 2025" for another year). */
private fun startedLabel(iso: String): String = runCatching {
    val d = java.time.LocalDate.parse(iso)
    val pattern = if (d.year == java.time.LocalDate.now().year) "MMM d" else "MMM d, yyyy"
    d.format(java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.US))
}.getOrDefault(iso)

/** Faith tab: the way in, with where you are. */
internal fun bibleWalkSubtitle(p: BibleWalkProgress, unit: DistanceUnit = DistanceUnit.KILOMETERS): String = when {
    !p.started -> if (unit == DistanceUnit.MILES) "About 1,300 steps opens each chapter, Genesis to Revelation"
        else "1 km walked = 1 chapter opened, Genesis to Revelation"
    p.finished -> "You walked through the whole Bible!"
    p.unlocked == 0 -> "Walking toward Genesis 1"
    else -> "In ${BibleWalk.label(p.unlocked)} · ${"%,d".format(p.unlocked)} of ${"%,d".format(BibleWalk.TOTAL)} chapters"
}
