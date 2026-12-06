package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.BibleQuiz
import com.holysteps.app.data.InviteLinks
import com.holysteps.app.data.todayString
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.ProgressBar
import com.holysteps.app.ui.theme.*

private val Right = Color(0xFF4CAF7A)
private val Wrong = Color(0xFFE0605E)

@Composable
fun BibleQuizScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val today = remember { todayString() }
    val questions = remember(today) { BibleQuiz.today(today) }
    val played = state.quizLog[today]
    var index by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<String?>(null) }
    var correct by remember { mutableIntStateOf(0) }
    val startMs = remember { System.currentTimeMillis() }
    var seconds by remember { mutableIntStateOf(0) }
    val finished = played != null || index >= questions.size
    val streak = BibleQuiz.streak(state.quizLog.keys, today)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 120.dp)) {
        Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
        Spacer(Modifier.height(10.dp))
        Text("Daily Bible quiz", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Text("Three questions, about 30 seconds. Everyone gets the same three today.", color = TextMuted, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))

        if (!finished) {
            val qn = questions[index]
            val options = remember(index) { BibleQuiz.options(qn, today) }
            ProgressBar(progress = index / questions.size.toFloat(), color = HarmonyGoldButton, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Text("Question ${index + 1} of ${questions.size}", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(qn.question, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 27.sp)
            Spacer(Modifier.height(16.dp))
            options.forEach { opt ->
                val chosen = picked == opt
                val show = picked != null
                val border = when {
                    show && opt == qn.answer -> Right
                    show && chosen -> Wrong
                    else -> HarmonyGoldEdge.copy(alpha = 0.3f)
                }
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (show && opt == qn.answer) Right.copy(alpha = 0.15f) else if (show && chosen) Wrong.copy(alpha = 0.15f) else BgSurface)
                        .border(if (show && (chosen || opt == qn.answer)) 2.dp else 1.dp, border, RoundedCornerShape(14.dp))
                        .clickable(enabled = !show) {
                            picked = opt
                            if (opt == qn.answer) correct++
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) { Text(opt, color = TextPrimary, fontSize = 15.sp) }
            }
            picked?.let { p ->
                Spacer(Modifier.height(10.dp))
                Text(if (p == qn.answer) "Correct! · ${qn.reference}" else "The answer is ${qn.answer} · ${qn.reference}",
                    color = if (p == qn.answer) Right else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HarmonyGoldButton)
                        .clickable {
                            picked = null
                            index++
                            if (index >= questions.size) {
                                seconds = ((System.currentTimeMillis() - startMs) / 1000).toInt()
                                viewModel.finishDailyQuiz(correct)
                            }
                        }.padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) { Text(if (index + 1 >= questions.size) "See my score" else "Next question", color = HarmonyOnGold, fontWeight = FontWeight.Bold) }
            }
        } else {
            val score = played ?: correct
            val perfect = score == BibleQuiz.PER_DAY
            GlassCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (perfect) Icons.Outlined.EmojiEvents else if (score > 0) Icons.Outlined.MenuBook else Icons.Outlined.Eco,
                        contentDescription = null, tint = GoldText, modifier = Modifier.size(44.dp))
                    Text("$score of ${BibleQuiz.PER_DAY}", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        when {
                            perfect -> "Perfect! Well done."
                            score > 0 -> "Well done."
                            else -> "Every question is a chance to learn. Try again tomorrow."
                        } + if (seconds in 1..600) " · ${seconds}s" else "",
                        color = GoldText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
                    )
                    if (streak > 1) Text("$streak days in a row", color = TextMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Your correct answers count toward your Faith League this week.", color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HarmonyGoldButton)
                            .clickable { shareQuiz(ctx, score, perfect) }.padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(if (perfect) "Share my perfect score" else "Challenge a friend", color = HarmonyOnGold, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(8.dp))
                    Text("A new quiz opens tomorrow.", color = TextSubtle, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Today's answers", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            questions.forEach { qn ->
                Spacer(Modifier.height(8.dp))
                Text(qn.question, color = TextMuted, fontSize = 13.sp)
                Text("${qn.answer} · ${qn.reference}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun shareQuiz(ctx: Context, score: Int, perfect: Boolean) {
    val text = (if (perfect) "I got 3 out of 3 on today's HolySteps Bible quiz! 🏆 Can you?"
        else "I got $score out of 3 on today's HolySteps Bible quiz. Can you beat me?") +
        " Same three questions for everyone today: https://${InviteLinks.HOST}"
    runCatching {
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** The quiz on Faith → Today. */
@Composable
fun BibleQuizCard(state: AppState, onOpen: () -> Unit) {
    val today = todayString()
    val played = state.quizLog[today]
    val streak = BibleQuiz.streak(state.quizLog.keys, today)
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).clickable(onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Psychology, contentDescription = null, tint = GoldText, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Daily Bible quiz", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (played != null) "Today: $played of ${BibleQuiz.PER_DAY}" + (if (streak > 1) " · $streak days" else "") + " · new one tomorrow"
                    else "3 questions · 30 seconds",
                    color = TextMuted, fontSize = 12.sp
                )
            }
            if (played != null) Icon(Icons.Default.Check, contentDescription = null, tint = GoldText, modifier = Modifier.size(18.dp))
            else Text("Play →", color = HarmonyPeachItalic, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
