package com.holysteps.app.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.theme.*
import java.util.Locale

// ── Data ──────────────────────────────────────────────────────────────────────

data class CompanionStory(
    val id: String,
    val iconEmoji: String,       // shown on the topic card
    val topicLabel: String,
    val topicColor: Color,
    val tagline: String,         // Grace's opening hook shown on the topic card
    val bubbles: List<String>,   // Grace speaking directly to the user
    val copingSkills: List<String>
)

// ── Men's story (Grace speaks directly to a man going through depression) ─────

val menStories = listOf(
    CompanionStory(
        id = "men_depression",
        iconEmoji = "🌧️",
        topicLabel = "Depression & Low Mood",
        topicColor = Color(0xFF6366F1),
        tagline = "That flat, grey fog where you feel nothing — I see you.",
        bubbles = listOf(
            "Hey. I know you might not have many words right now. That fog where even getting out of bed feels impossible — I need you to know that feeling has a name. And it's not weakness.",
            "A lot of men I've talked with describe it the same way: it doesn't feel dramatic. No screaming, no big breakdown. Just quiet. A flat grey nothing where your personality used to be. You might have stopped returning calls, stopped caring about things you used to love. That's what this looks like.",
            "Sometimes it comes after a loss — a job, a relationship, a version of your life you expected to have. And the shame of struggling in silence can get heavier than the thing that started it. Men are trained to push through alone. But pushing through alone is what made it worse for most of the men who've sat with this.",
            "One thing that cracked it open for many of them: telling one person the real thing. Not 'I'm fine.' The actual thing. Something about being heard — not fixed, not lectured, just heard — changed something. If there's one person you trust even a little, that's the first step.",
            "There are small things that help more than they sound. Getting outside every morning, even just ten minutes in sunlight. It matters more than most people know. Writing three pages of whatever's in your head — unfiltered, ugly, doesn't matter. It gets the weight out of your system.",
            "And prayer — not the polished kind, not performance. Just honest conversation: 'God, I don't know what I'm doing. I'm angry. I'm scared. Help.' That's enough. A lot of men found that was more than enough.",
            "You're not broken. You're under pressure and you're exhausted. The men who made it through said the same thing: asking for help was the strongest thing they ever did. That strength is already in you."
        ),
        copingSkills = listOf(
            "☀️ 10 minutes of sunlight every morning",
            "📓 Write 3 pages — unfiltered, every day",
            "🗣️ Tell one person the actual truth",
            "🙏 Honest prayer — no performance needed",
            "🏥 Talk to your doctor — tell them the truth too"
        )
    )
    // More topics coming after approval
)

// ── Women's story (Grace speaks directly to a woman going through anxiety) ────

val womenStories = listOf(
    CompanionStory(
        id = "women_anxiety",
        iconEmoji = "🌀",
        topicLabel = "Anxiety & Overthinking",
        topicColor = Color(0xFFF472B6),
        tagline = "When your brain won't let you live in the moment — you're not alone.",
        bubbles = listOf(
            "I want to start by saying something important: what you're feeling is real. Anxiety isn't a character flaw. It's not weakness. It's your brain working overtime to keep you safe — just misfiring in the wrong direction.",
            "A lot of women I've talked with describe it the same way: lying awake at 1am replaying conversations from years ago. Being in the room but your brain is somewhere else — spinning on something a coworker said last week, rehearsing arguments that never happened. Living in every moment except the one you're actually in. That exhaustion is real.",
            "It can start small. Checking things twice, then four times. Googling symptoms at 2am and convincing yourself something's wrong. The worry about the worry. It builds in ways you don't always notice — until one day it's running your whole life.",
            "Here's something that helped so many women I've walked with: a 'worry window.' Give yourself fifteen minutes each afternoon where you're allowed to worry on purpose — write it all down, every spiral, then close the notebook. Outside that window, when anxiety hits, tell yourself 'that's for the window.' It sounds too simple. I promise it works.",
            "When it hits your body, try this: cold water on your wrists. Three slow exhales — longer out than in. Then name five things you can see. It brings you back to the room, back to right now. That's the goal — not to stop the thoughts, just to come back to the present moment.",
            "Tell one person the real thing. Not 'I'm fine,' not 'I'm just tired.' Something true. That alone can lift so much weight off your chest. You don't have to carry this in silence.",
            "You don't have to be calm all the time. You just have to know how to come back. And you can. I've seen it happen, over and over again, for women carrying exactly what you're carrying right now."
        ),
        copingSkills = listOf(
            "🗒️ Worry window — 15 min to worry on purpose, then close it",
            "🧊 Cold water on your wrists when panic hits",
            "👁️ 5-4-3-2-1 — name 5 things you can see",
            "🌬️ 3 slow exhales — longer out than in",
            "💬 Tell one person the real thing — not 'I'm fine'"
        )
    )
    // More topics coming after approval
)

// ── Screen ────────────────────────────────────────────────────────────────────

@Composable
fun MindCompanionScreen(
    gender: String = "men",   // "men" or "women"
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val stories = if (gender == "women") womenStories else menStories
    var selectedStory by remember { mutableStateOf<CompanionStory?>(null) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        tts = TextToSpeech(context) { }
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    fun playStory(story: CompanionStory) {
        val fullText = story.bubbles.joinToString(" ") +
            " Coping skills that can help you: " +
            story.copingSkills.joinToString(", ") { it.replace(Regex("^[^ ]+ "), "") }
        tts?.language = Locale.US
        // The phone's own voice is never used; these talks are read by Grace in the Mind hub.
        isPlaying = true
    }

    fun stopPlaying() {
        tts?.stop()
        isPlaying = false
    }

    val accentColor = if (gender == "women") Color(0xFFF472B6) else Color(0xFF8B5CF6)
    val gradientTop = if (gender == "women") Color(0xFF1A0D14) else Color(0xFF0D1120)

    Column(modifier = Modifier.fillMaxSize().background(BgDark)) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(gradientTop, BgDark)))
                .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
        ) {
            Column {
                IconButton(
                    onClick = { stopPlaying(); onBack() },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextMuted)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (gender == "women") "💬 Grace — Women's Companion" else "💬 Grace — Men's Companion",
                    color = accentColor, fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Someone who understands.",
                    color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    "Grace has been with people through what you're facing. She's here for you now.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // ── Topic selection ───────────────────────────────────────────────
            if (selectedStory == null) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "WHAT ARE YOU GOING THROUGH?",
                        color = TextMuted, fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                }

                items(stories) { story ->
                    TopicCard(story = story, accentColor = accentColor) {
                        selectedStory = story
                        isPlaying = false
                        tts?.stop()
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "More topics coming soon...",
                        color = TextMuted.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            // ── Story / Grace speaking directly ───────────────────────────────
            if (selectedStory != null) {
                val story = selectedStory!!

                item {
                    TextButton(
                        onClick = { stopPlaying(); selectedStory = null },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text("← All topics", color = accentColor, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                }

                item {
                    // Grace speaker header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Grace avatar
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(accentColor.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🕊️", fontSize = 26.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Grace",
                                color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp
                            )
                            Surface(
                                color = story.topicColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text(
                                    story.topicLabel,
                                    color = story.topicColor, fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        // Play / Stop (Grace reads aloud)
                        IconButton(
                            onClick = {
                                if (isPlaying) stopPlaying()
                                else playStory(story)
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .background(accentColor.copy(alpha = 0.15f), CircleShape)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Stop Grace" else "Hear Grace speak",
                                tint = accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        "\"${story.tagline}\"",
                        color = TextMuted, fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )

                    Spacer(Modifier.height(16.dp))
                }

                // Grace's words — she speaks directly to you
                items(story.bubbles) { bubble ->
                    ChatBubble(text = bubble, accentColor = accentColor)
                    Spacer(Modifier.height(8.dp))
                }

                // Coping skills
                item {
                    Spacer(Modifier.height(20.dp))

                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(accentColor.copy(alpha = 0.08f))
                            .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            "WHAT CAN HELP YOU",
                            color = accentColor, fontSize = 11.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        story.copingSkills.forEach { skill ->
                            Text(
                                skill,
                                color = TextPrimary, fontSize = 14.sp,
                                lineHeight = 20.sp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    Text(
                        "You are not alone in this.",
                        color = accentColor, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "\"God is close to the brokenhearted and saves those who are crushed in spirit.\" — Psalm 34:18",
                        color = TextMuted, fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }
}

// ── Composables ───────────────────────────────────────────────────────────────

@Composable
private fun TopicCard(
    story: CompanionStory,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(story.topicColor.copy(alpha = 0.07f))
            .border(1.dp, story.topicColor.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(story.topicColor.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(story.iconEmoji, fontSize = 24.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                story.topicLabel,
                color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                story.tagline,
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Grace will talk with you",
                color = story.topicColor, fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Text("›", color = story.topicColor, fontSize = 22.sp)
    }
}

@Composable
private fun ChatBubble(text: String, accentColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(accentColor.copy(alpha = 0.4f), CircleShape)
                .align(Alignment.Top)
                .offset(y = 10.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(
                    RoundedCornerShape(
                        topStart = 4.dp, topEnd = 18.dp,
                        bottomEnd = 18.dp, bottomStart = 18.dp
                    )
                )
                .background(Color(0xFF1E1A2E))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text,
                color = TextPrimary, fontSize = 15.sp, lineHeight = 24.sp
            )
        }
    }
}
