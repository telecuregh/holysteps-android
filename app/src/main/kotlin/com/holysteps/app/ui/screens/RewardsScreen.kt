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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.Feature
import com.holysteps.app.data.canUse
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.ChallengeStatus
import com.holysteps.app.data.LegacyStreakBadges
import com.holysteps.app.data.levelsFor
import com.holysteps.app.data.levelFor
import com.holysteps.app.data.levelProgress
import com.holysteps.app.data.nextLevelFor
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*

@Composable
fun RewardsScreen(viewModel: AppViewModel, state: AppState, onBack: (() -> Unit)? = null) {
    val scrollState = rememberScrollState()
    var redeemResult by remember { mutableStateOf<String?>(null) }

    // Toast-style result dialog
    redeemResult?.let { msg ->
        AlertDialog(
            onDismissRequest = { redeemResult = null },
            confirmButton = {
                TextButton(onClick = { redeemResult = null }) {
                    Text("OK", color = Color(0xFF7C3AED))
                }
            },
            title = { Text(if (msg.startsWith("✅")) "Redeemed!" else "Not enough points", color = TextPrimary) },
            text  = { Text(msg, color = TextSecondary) },
            containerColor = SolidSurface
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(scrollState)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (onBack != null) 4.dp else 48.dp, start = 20.dp, end = 20.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            onBack?.let { com.holysteps.app.ui.components.ScreenBackButton(it, Modifier.align(Alignment.Start)) }
            Text("🏆 REWARDS", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(4.dp))
            HarmonyItalicAccent(
                text = "every faithful step counts",
                fontSize = 20,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))

            // Points display
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                glow = HarmonyGoldButton,
                warm = true
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("⭐", fontSize = 36.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${state.user.rewardPoints}",
                        color = TextPrimary,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Light
                    )
                    Text("HolySteps Points", color = TextSecondary, fontSize = 14.sp)
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        MiniStat(levelFor(state.user.lifetimePoints, state.user.contentMode).emoji, levelFor(state.user.lifetimePoints, state.user.contentMode).title, "Level")
                        MiniStat("🔥", "${state.prayerStreakDays}", "Streak")
                        MiniStat("🛡️", "${state.streakShieldBalance}", "Shields")
                    }
                }
            }
        }

        // Level card
        val faith = state.user.contentMode.isFaith
        val lvl = levelFor(state.user.lifetimePoints, state.user.contentMode)
        val nxt = nextLevelFor(state.user.lifetimePoints, state.user.contentMode)
        GlassCard(modifier = Modifier.padding(horizontal = 20.dp), glow = HarmonyRingFaith) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lvl.emoji, fontSize = 34.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Level ${lvl.number} · ${lvl.title}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        if (nxt != null) "${nxt.minPoints - state.user.lifetimePoints} pts to ${nxt.emoji} ${nxt.title}" else "You've reached the top level 👑",
                        color = TextMuted, fontSize = 12.sp
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            ProgressBar(progress = levelProgress(state.user.lifetimePoints, state.user.contentMode), color = GoldPrimary, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                levelsFor(state.user.contentMode).forEach { l ->
                    Text(l.emoji, fontSize = 16.sp, color = if (state.user.lifetimePoints >= l.minPoints) HarmonyAccent else NeutralOverlay(0.25f))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Levels use lifetime points — spending points never lowers your level.", color = TextSubtle, fontSize = 11.sp)
        }

        Spacer(Modifier.height(16.dp))

        // How to earn
        SectionHeader("Earn Points 💪")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (faith) {
                EarnRow("🙏", "Each prayer (all 4 in a day: +20 bonus)", "+10", PurplePrimary)
                EarnRow("📖", "Read today's Bible passage", "+15", Color(0xFFF59E0B))
                EarnRow("📚", "Finish today's devotional", "+20", Color(0xFFF59E0B))
            } else {
                EarnRow("🌅", "Each daily practice (all 4 in a day: +20 bonus)", "+10", PurplePrimary)
                EarnRow("🎧", "Finish a calm session", "+15", Color(0xFFF59E0B))
            }
            EarnRow("👣", "Reach your step goal", "+20", GreenPrimary)
            EarnRow("🌟", "Perfect Day — all 4 daily goals", "+50", GoldLight)
            EarnRow("🔥", if (faith) "Prayer streak milestones (3 · 7 · 14 · 30 · 100 days)" else "Practice streak milestones (3 · 7 · 14 · 30 · 100 days)", "up to +500", Color(0xFFF97316))
            EarnRow("🛤️", if (faith) "Reach a Bible Journey stop / finish it" else "Reach a Walking Journey stop / finish it", "+10 / +100", GreenLight)
            if (faith) EarnRow("🧠", "Memorize a verse", "+30", GoldLight)
            EarnRow("🙌", if (faith) "Mark a prayer answered" else "Mark an intention achieved", "+25", GoldLight)
            EarnRow("🚶", if (faith) "Complete a prayer walk" else "Complete a mindful walk", "up to +40", GreenPrimary)
            EarnRow("📓", "Write a journal entry", "+10", Color(0xFF10B981))
        }

        Spacer(Modifier.height(16.dp))

        // Achievements — all tied to real progress
        val answered = state.prayerRequests.count { it.answered }
        // Patent design-around P2: a step-goal pledge kept from now on earns no badge (its goal days earn their points);
        // ones kept before the change still count, and walking-streak badges already earned stay (LegacyStreakBadges).
        val rewardsCtx = androidx.compose.ui.platform.LocalContext.current
        val legacy = remember(state.loaded) { LegacyStreakBadges.load(rewardsCtx) }
        val challengesWon = LegacyStreakBadges.challengesWon(state.challenges, legacy)
        val badges = listOf(
            Triple("🔥", "7-Day Streak", state.prayerStreakDays >= 7),
            Triple("💎", "30-Day Streak", state.prayerStreakDays >= 30),
            Triple("👑", "100-Day Streak", state.prayerStreakDays >= 100),
            Triple("🌟", "First Perfect Day", state.perfectDaysTotal >= 1),
            Triple("✨", "7 Perfect Days", state.perfectDaysTotal >= 7),
            if (faith) Triple("🛤️", "Road to Emmaus", "emmaus" in state.completedJourneys)
            else Triple("🏞️", "Central Park Loop", "central_park" in state.completedJourneys),
            Triple("👣", "100k Steps", state.user.totalSteps >= 100_000),
            Triple("🏃", "1 Million Steps", state.user.totalSteps >= 1_000_000),
            if (faith) Triple("🧠", "5 Verses", state.memorizedVerses.size >= 5)
            else Triple("🌄", "500k Steps", state.user.totalSteps >= 500_000),
            if (faith) Triple("🙌", "Answered Prayer", answered >= 1)
            else Triple("🙌", "Intention Achieved", answered >= 1),
            Triple("📓", "10 Journal Entries", state.journalEntries.size >= 10),
            if (faith) Triple("🕊️", "First Fast", state.fastsCompleted >= 1)
            else Triple("✍️", "25 Journal Entries", state.journalEntries.size >= 25),
            // ── Expanded (Nov 2026) — Fitness and social features had zero badge coverage ──
            // Walks logged, not days in a row at the step goal (patent design-around P2: no walking-streak milestones).
            Triple("🚶", "10 Walks", state.walkRecords.size >= 10),
            Triple("🏅", "50 Walks", state.walkRecords.size >= 50),
            Triple("🏋️", "First Form Coach Set", state.formCoachSets >= 1),
            Triple("💪", "50 Form Coach Sets", state.formCoachSets >= 50),
            if (faith) Triple("⚔️", "Duel Rating 1100", state.duelRating >= 1100)
            else Triple("🏆", "10 Challenges Joined", state.challenges.size >= 10),
            if (faith) Triple("🏆", "Duel Rating 1300", state.duelRating >= 1300)
            else Triple("🥇", "3 Challenges Won", challengesWon >= 3),
            Triple("🎯", "First Challenge Won", challengesWon >= 1),
            Triple("🔥", "5 Challenges Won", challengesWon >= 5)
        ) + listOfNotNull(
            // Earned before the change: kept for good, never earned anew from the walking streak's length.
            if (legacy.walk7) Triple("🚶", "7-Day Walk Streak", true) else null,
            if (legacy.walk30) Triple("🏅", "30-Day Walk Streak", true) else null,
        )
        SectionHeader("Achievements 🏅  ${badges.count { it.third }}/${badges.size}")
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            badges.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (e, t, u) -> BadgeCard(e, t, u, Modifier.weight(1f)) }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Redeem section — real, instantly delivered rewards
        SectionHeader("Spend Points 🎁")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RedeemCard(
                emoji = "🛡️",
                title = "Streak Shield",
                description = "Protects your streak if you miss a day · you have ${state.streakShieldBalance}",
                cost = 250,
                userPoints = state.user.rewardPoints,
                onRedeem = {
                    redeemResult = if (viewModel.redeemForShield(250)) "✅ Streak Shield added to your account."
                    else "You need 250 pts. Keep up your daily habits! 💪"
                }
            )
            // Only where chat can be used: never in Teen Mode (no AI for 13-17) or with smart features turned off.
            if (!state.user.canUse(Feature.AI_UNLIMITED) && state.aiFeaturesOn && !com.holysteps.app.data.TeenMode.isTeen) {
                RedeemCard(
                    emoji = if (faith) "✝️" else "💬",
                    title = if (faith) "3 Faith Chat questions" else "3 Coach Chat questions",
                    description = "Extra questions for ${if (faith) "Faith" else "Coach"} Chat · you have ${state.freeAiQueriesLeft}",
                    cost = 150,
                    userPoints = state.user.rewardPoints,
                    onRedeem = {
                        redeemResult = if (viewModel.redeemForChatQuestions(150, 3)) "✅ 3 ${if (faith) "Faith" else "Coach"} Chat questions added."
                        else "You need 150 pts. You're getting closer! 🌟"
                    }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        InsightBubble(
            text = "Every step, check-in and habit you keep earns points. Keep going! 🌟",
            accentColor = Color(0xFFFBBF24)
        )

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun MiniStat(emoji: String, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 16.sp)
        Text(value, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(label, color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun EarnRow(emoji: String, action: String, points: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            com.holysteps.app.ui.components.EmojiLineIcon(emoji, tint = GoldText, size = 20.dp)
            Text(action, color = TextPrimary, fontSize = 13.sp)
        }
        Spacer(Modifier.width(10.dp))
        // Never squeezed: the label keeps its full width on one line and the action text wraps instead.
        Text(points, color = HarmonyAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun BadgeCard(emoji: String, title: String, unlocked: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (unlocked) HarmonyGoldButton.copy(alpha = 0.20f) else BgSurface)
            .border(1.dp, if (unlocked) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(if (unlocked) emoji else "🔒", fontSize = 24.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            title,
            color = if (unlocked) TextPrimary else TextMuted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            lineHeight = 14.sp
        )
    }
}

@Composable
private fun RedeemCard(
    emoji: String,
    title: String,
    description: String,
    cost: Int,
    userPoints: Int,
    onRedeem: () -> Unit
) {
    val canRedeem = userPoints >= cost
    var showConfirm by remember { mutableStateOf(false) }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Redeem $title?", color = TextPrimary) },
            text  = { Text("This will deduct $cost points from your balance.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { showConfirm = false; onRedeem() }) {
                    Text("Confirm", color = Color(0xFF7C3AED), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("Cancel", color = TextMuted)
                }
            },
            containerColor = SolidSurface
        )
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        glow = if (canRedeem) HarmonyGoldButton else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(emoji, fontSize = 28.sp)
                Column {
                    Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(description, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
                    Text("$cost pts", color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (canRedeem) HarmonyGoldButton else NeutralOverlay(0.08f))
                    .clickable(enabled = true) { if (canRedeem) showConfirm = true else onRedeem() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    if (canRedeem) "Redeem" else "Locked",
                    color = if (canRedeem) HarmonyOnGold else TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

