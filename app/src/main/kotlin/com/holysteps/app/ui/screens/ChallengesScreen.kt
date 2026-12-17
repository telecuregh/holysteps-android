package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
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
import com.holysteps.app.data.Challenge
import com.holysteps.app.data.ChallengeMetric
import com.holysteps.app.data.ChallengeStatus
import com.holysteps.app.data.PaywallReason
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.SectionHeader
import com.holysteps.app.ui.theme.*

/**
 * Challenges with a pledge. A pledge is a number the person sets for their own accountability: HolySteps never
 * charges, holds or pays it. Separately, "Put real money on it" (WebStakes) saves a card with Stripe that is charged
 * only if the challenge is missed. Nothing is ever paid out and there is no prize, so this is a commitment device, not
 * a contest (Google Play's real-money games and contests policy). The copy never promises money back.
 */
@Composable
fun ChallengesScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    var showNewChallenge by remember { mutableStateOf(false) }
    // Back from Stripe's card page (or opening the screen): see where each stake stands.
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) viewModel.refreshStakes() }
        lifecycle.addObserver(obs); onDispose { lifecycle.removeObserver(obs) }
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = TextMuted) }
            Column {
                Text("🎯 COMMITMENT CHALLENGES", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Make a pledge, or back it with your card", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!state.user.canUse(Feature.REAL_STAKES)) {
            ChallengesLockedBody(onUnlock = { viewModel.showPaywall(PaywallReason.REAL_STAKES_CHALLENGE) })
            return
        }

        val active = state.challenges.filter { it.status == ChallengeStatus.ACTIVE }
        val past = state.challenges.filterNot { it.status == ChallengeStatus.ACTIVE }.sortedByDescending { it.endedDate }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 100.dp)) {
            item {
                PledgeDisclosureBanner()
                Spacer(Modifier.height(14.dp))
                GlassCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()
                        .clickable { showNewChallenge = true },
                    glow = HarmonyGoldButton,
                    warm = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🎯 Start a Challenge", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                            modifier = Modifier.weight(1f))
                        Text("+", color = HarmonyAccent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            if (active.isNotEmpty()) {
                item { SectionHeader("Active (${active.size})") }
                items(active, key = { it.id }) { c ->
                    ActiveChallengeCard(c, onCancel = { viewModel.cancelChallenge(c.id) }, onBack = { cents, to -> viewModel.backChallengeWithMoney(c.id, cents, to) })
                }
                item { Spacer(Modifier.height(10.dp)) }
            }

            if (past.isNotEmpty()) {
                item { SectionHeader("History") }
                items(past, key = { it.id }) { c ->
                    PastChallengeCard(c, onDelete = { viewModel.deleteChallenge(c.id) })
                }
            }

            if (active.isEmpty() && past.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🎯", fontSize = 48.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("No challenges yet", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text("Pledge an amount, pick a goal, and hold yourself to it.",
                            color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }

    if (showNewChallenge) {
        NewChallengeDialog(
            onStart = { metric, days, stakeCents, bonus ->
                viewModel.startChallenge(metric, days, stakeCents, bonus)
                showNewChallenge = false
            },
            onDismiss = { showNewChallenge = false }
        )
    }
}

@Composable
private fun ChallengesLockedBody(onUnlock: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("🎯", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text("Put skin in the game", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Pledge an amount against a goal, track it day by day, and see whether you kept your word.",
            color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onUnlock,
            colors = ButtonDefaults.buttonColors(containerColor = accentFill(GoldPrimary)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Get the Fitness plan", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PledgeDisclosureBanner() {
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgSurface)
            .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text("ℹ️", fontSize = 16.sp)
        Spacer(Modifier.width(10.dp))
        Text(
            com.holysteps.app.data.PledgeWords.note(),
            color = TextMuted, fontSize = 11.5.sp, lineHeight = 16.sp
        )
    }
}

@Composable
private fun ActiveChallengeCard(c: Challenge, onCancel: () -> Unit, onBack: (Long, com.holysteps.app.data.WebStakes.ForfeitTo) -> Unit) {
    var confirmCancel by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    // Faith in Fitness: a challenge's faith name ("Daily prayer 🙏") only at Full; the neutral twin counts the same days.
    val faith = com.holysteps.app.data.LocalFitnessFaith.current == com.holysteps.app.data.FitnessFaith.FULL
    val progress = (c.daysHit.toFloat() / c.durationDays.toFloat()).coerceIn(0f, 1f)
    val dollars = c.stakeCents / 100.0

    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(),
        glow = HarmonyGoldButton,
        warm = true
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.holysteps.app.ui.components.EmojiLineIcon(c.metric.emojiFor(faith), tint = GoldText, size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(c.metric.labelFor(faith), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("$%.2f".format(dollars), color = GoldText, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = progress,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).height(7.dp),
            color = GoldPrimary,
            trackColor = NeutralOverlay(0.1f)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Day ${c.daysHit} of ${c.durationDays} · your pledge to yourself: $%.2f".format(dollars),
            color = TextMuted, fontSize = 12.sp
        )
        if (c.stakeId.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(com.holysteps.app.data.WebStakes.label(c.stakeStatus, c.realStakeCents), color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        } else if (c.durationDays - c.daysHit >= com.holysteps.app.data.WebStakes.MIN_DAYS && !com.holysteps.app.data.WebPayments.viaPlay) {
            // Not in the Google Play build: saving a card on Stripe from inside a Play app is a payment outside Play's
            // billing, and money riding on an outcome draws Play's real-money review. The pledge itself stays.
            Spacer(Modifier.height(8.dp))
            MoneyOption(onPick = { picking = true })
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { confirmCancel = true }) { Text(if (c.stakeId.isNotBlank()) "Call it off (free in the first 24 hours)" else "Withdraw pledge", color = Warning, fontSize = 12.sp) }
    }
    // One tap used to end a challenge for good: ask first.
    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false }, containerColor = SolidSurface,
            title = { Text("End this challenge?", color = TextPrimary) },
            text = { Text("Your progress on it stops here. You can start a new one any time.", color = TextSecondary, fontSize = 14.sp) },
            confirmButton = { TextButton(onClick = { confirmCancel = false; onCancel() }) { Text("End it", color = Warning) } },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Keep going", color = TextPrimary) } }
        )
    }
    if (picking) {
        var amt by remember { mutableLongStateOf(1000L) }
        val stakeCtx = androidx.compose.ui.platform.LocalContext.current
        var yearText by remember { mutableStateOf(com.holysteps.app.data.WebStakes.ageYear(stakeCtx).takeIf { it > 0 }?.toString().orEmpty()) }
        var forfeit by remember { mutableStateOf(com.holysteps.app.data.WebStakes.ForfeitTo.CHARITY) }
        val yearOk = yearText.toIntOrNull()?.let { com.holysteps.app.data.WebStakes.adult(it) } == true
        AlertDialog(
            onDismissRequest = { picking = false }, containerColor = SolidSurface,
            title = { Text("Back your pledge with your card", color = TextPrimary) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.holysteps.app.data.WebStakes.AMOUNTS_CENTS.forEach { a ->
                            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (a == amt) accentFill(GoldPrimary) else NeutralOverlay(0.06f)).clickable { amt = a }.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text("$" + (a / 100), color = if (a == amt) Color.Black else TextPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("If you miss it, give it to:", color = TextPrimary, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.holysteps.app.data.WebStakes.ForfeitTo.values().forEach { f ->
                            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (f == forfeit) accentFill(GoldPrimary) else NeutralOverlay(0.06f)).clickable { forfeit = f }.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(f.label, color = if (f == forfeit) Color.Black else TextPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(yearText, { yearText = it.filter { ch -> ch.isDigit() }.take(4) }, singleLine = true,
                        label = { Text("Your birth year (18+ only)") },
                        isError = yearText.length == 4 && !yearOk,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    if (yearText.length == 4 && !yearOk) Text("Money challenges are for adults 18 and older.", color = Warning, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(com.holysteps.app.data.WebStakes.TERMS, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
            },
            confirmButton = { TextButton(enabled = yearOk, onClick = {
                com.holysteps.app.data.WebStakes.setAgeYear(stakeCtx, yearText.toInt()); onBack(amt, forfeit); picking = false
            }) { Text("Save card on Stripe") } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Not now") } }
        )
    }
}

/**
 * "Back it with your card" only where it can work: the server takes money challenges only from a phone it has
 * vouched for (StepTrust.moneyReadiness). Otherwise this says why, and lets the person check the phone again.
 */
@Composable
private fun MoneyOption(onPick: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var ready by remember { mutableStateOf(com.holysteps.app.data.StepTrust.moneyReadiness(ctx)) }
    var checking by remember { mutableStateOf(false) }
    fun check() {
        if (checking) return
        checking = true
        scope.launch {
            runCatching { com.holysteps.app.security.TrustReporter.report(ctx, force = true) }
            ready = com.holysteps.app.data.StepTrust.moneyReadiness(ctx)
            checking = false
        }
    }
    LaunchedEffect(Unit) { if (ready == com.holysteps.app.data.StepTrust.MoneyReadiness.UNKNOWN) check() }
    when {
        ready == com.holysteps.app.data.StepTrust.MoneyReadiness.READY ->
            Text("💳 Back it with your card", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onPick() }.padding(vertical = 4.dp))
        checking -> Text("Checking this phone for money challenges…", color = TextMuted, fontSize = 12.sp)
        ready == com.holysteps.app.data.StepTrust.MoneyReadiness.BLOCKED ->
            Text("Money challenges aren't available on this account.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        else -> Column {
            Text(
                if (ready == com.holysteps.app.data.StepTrust.MoneyReadiness.NOT_VOUCHED)
                    "💳 Money challenges need a phone HolySteps can verify, and this one didn't pass the check. Your pledge still works without a card."
                else "💳 Money challenges need a quick check of this phone, and it couldn't finish. Connect to the internet and try again.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp
            )
            Text("Check again", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { check() }.padding(vertical = 4.dp))
        }
    }
}

@Composable
private fun PastChallengeCard(c: Challenge, onDelete: () -> Unit) {
    val faith = com.holysteps.app.data.LocalFitnessFaith.current == com.holysteps.app.data.FitnessFaith.FULL
    val (emoji, label, color) = when (c.status) {
        ChallengeStatus.SUCCEEDED -> Triple("🏆", "Pledge kept", GreenLight)
        ChallengeStatus.FAILED -> Triple("💔", "Missed a day", Warning)
        else -> Triple("↩️", "Withdrawn", TextMuted)
    }
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgSurface)
            .border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.holysteps.app.ui.components.EmojiLineIcon(emoji, tint = GoldText, size = 20.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("${c.metric.labelFor(faith)} · ${c.durationDays}d", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (c.stakeId.isNotBlank()) Text(com.holysteps.app.data.WebStakes.label(c.stakeStatus, c.realStakeCents), color = TextMuted, fontSize = 11.sp)
            Text("$label · reached day ${c.daysHit}", color = color.readable(), fontSize = 11.sp)
        }
        TextButton(onClick = onDelete) { Text("✕", color = TextSubtle, modifier = Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr("Delete") }) }
    }
}

@Composable
private fun NewChallengeDialog(
    onStart: (ChallengeMetric, Int, Long, Int) -> Unit,
    onDismiss: () -> Unit
) {
    // Faith in Fitness: new challenges are offered with faith names only at Full (the neutral twin counts the same slots).
    val faith = com.holysteps.app.data.LocalFitnessFaith.current == com.holysteps.app.data.FitnessFaith.FULL
    var metric by remember { mutableStateOf(ChallengeMetric.STEP_GOAL) }
    var days by remember { mutableStateOf(14) }
    var dollars by remember { mutableStateOf(10) }
    val bonusPercent = 20

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("New challenge", color = TextPrimary) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text("Goal", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChallengeMetric.entries.forEach { m ->
                        val selected = metric == m
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (selected) GoldPrimary.copy(alpha = 0.25f) else NeutralOverlay(0.05f))
                                .border(1.dp, if (selected) GoldPrimary else NeutralOverlay(0.08f), RoundedCornerShape(10.dp))
                                .clickable { metric = m }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${m.emojiFor(faith)} ${m.labelFor(faith)}", color = if (selected) GoldText else TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("Duration: $days days", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = days.toFloat(), onValueChange = { days = it.toInt() },
                    valueRange = 3f..30f, steps = 26,
                    colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                )

                Spacer(Modifier.height(8.dp))
                Text("Pledge: \$$dollars", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = dollars.toFloat(), onValueChange = { dollars = it.toInt() },
                    valueRange = 1f..100f,
                    colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    // True for this build: the Play build has no money challenges; elsewhere a card can back the pledge later.
                    if (com.holysteps.app.data.WebPayments.viaPlay) "Hit every day for $days days to keep your \$$dollars pledge. It's a promise to yourself: no money moves."
                    else "Hit every day for $days days to keep your \$$dollars pledge. It's a promise to yourself: nothing is charged unless you back it with your card.",
                    color = GoldText, fontSize = 12.sp, lineHeight = 17.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "For your own motivation only: no real charge happens.", color = TextSubtle, fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(metric, days, (dollars * 100).toLong(), bonusPercent) }) {
                Text("Start pledge", color = GoldText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}
