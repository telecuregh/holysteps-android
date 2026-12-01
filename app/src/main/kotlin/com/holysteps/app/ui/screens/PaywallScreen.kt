package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.WebStore
import com.holysteps.app.data.planName
import com.holysteps.app.data.BillingPeriod
import com.holysteps.app.data.PaywallReason
import com.holysteps.app.data.PlanTier
import com.holysteps.app.data.planRank
import com.holysteps.app.data.suggestedTier
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*

/** Words under the title for each thing that can open the paywall. */
internal fun paywallMessage(reason: PaywallReason, faith: Boolean = true): String = when {
    !faith && reason == PaywallReason.AI_CHAT_LIMIT -> "You've used your free questions.\nUnlimited coaching starts with Plus."
    !faith && (reason == PaywallReason.PREMIUM_AUDIO || reason == PaywallReason.SANCTUARY) -> "Unlock all calm sessions:\nevery session and soundscape."
    !faith && reason == PaywallReason.PREMIUM_JOURNEY -> "This walking journey is part of a plan.\nWalk through more of the world."
    !faith && reason == PaywallReason.CREATE_GROUP -> "Groups, circles and posting on the wall\ncome with any plan."
    !faith && reason == PaywallReason.CHURCH -> "Your community comes with Complete,\nor a seat on its own plan."
    !faith && reason == PaywallReason.JOURNAL_LIMIT -> "Your older entries are safe.\nAny plan opens your whole journal."
    !faith && reason == PaywallReason.PREMIUM_DEVOTIONAL -> "This plan needs a plan.\nPick the one that fits you."
    !faith && reason == PaywallReason.PREMIUM_VERSES -> "More of this is waiting in a plan.\nPick the one that fits you."
    !faith && reason == PaywallReason.FAMILY_RELAY -> "Family features come with the Family plan."
    !faith && reason == PaywallReason.LIVE_ROOMS -> "Hosting live rooms and group walks\ncomes with Plus and up. Joining is free."
    !faith && reason == PaywallReason.PRAYER_WALK_MAP -> "The Kindness walk map comes with any plan:\na kind wish for each place you pass."
    !faith && reason == PaywallReason.BIBLE_AUDIO -> "Listening to every chapter read aloud\ncomes with a plan."
    !faith && (reason == PaywallReason.HYMNS || reason == PaywallReason.BIBLE_NOTES) -> "This comes with a plan.\nPick the one that fits you."
    else -> paywallMessageFaith(reason)
}

private fun paywallMessageFaith(reason: PaywallReason): String = when (reason) {
    PaywallReason.AI_CHAT_LIMIT      -> "You've used your free questions.\nUnlimited faith guidance starts with Plus."
    PaywallReason.PREMIUM_DEVOTIONAL -> "This devotional plan needs a plan.\nPick the one that fits you."
    PaywallReason.PREMIUM_AUDIO,
    PaywallReason.SANCTUARY          -> "Unlock the full Sanctuary:\nevery journey and soundscape."
    PaywallReason.PREMIUM_JOURNEY    -> "This Bible journey is part of a plan.\nWalk through more of Scripture."
    PaywallReason.PREMIUM_VERSES     -> "More Scripture memory verses\nare waiting in a plan."
    PaywallReason.JOURNAL_LIMIT      -> "Your older entries are safe.\nAny plan opens your whole journal."
    PaywallReason.CYCLE_EXPORT,
    PaywallReason.CYCLE_INSIGHTS     -> "See every cycle phase insight\nwith the Wellness plan."
    PaywallReason.TRENDS             -> "See your full Life and Health Trends:\n90-day charts and every insight."
    PaywallReason.HABIT_CIRCLES      -> "Custom habit circles are part of\nthe Family plan."
    PaywallReason.HABIT_CIRCLE_LIMIT -> "Lead more habit circles\nwith everyone you love."
    PaywallReason.ADAPTIVE_COACH     -> "Deep personalization comes with Fit:\nyour stressors, sleep and journal tone."
    PaywallReason.CAMERA_FORM_COACH  -> "The Camera Form Coach comes with Fit."
    PaywallReason.WALK_PLUS          -> "Guided walk plans, month and year statistics\nand every insight come with Fit."
    PaywallReason.WALK_AI_CHECK      -> "A written check on every walk\ncomes with the Maximum plan."
    PaywallReason.REAL_STAKES_CHALLENGE -> "Commitment challenges come with the Family plan."
    PaywallReason.FAMILY_RELAY       -> "Family Faith Relay comes with the Family plan."
    PaywallReason.PARTNER_COACHING   -> "Partner coaching comes with the Family plan."
    PaywallReason.LIVE_ROOMS         -> "Hosting live rooms and prayer walks\ncomes with Plus and up. Joining is free."
    PaywallReason.WEARABLE_INSIGHTS  -> "Sleep and heart insights from your ring or watch\ncome with any plan. Steps stay free."
    PaywallReason.MENS_HEALTH        -> "The men's health plan comes with any plan."
    PaywallReason.MENS_MIND_AUDIO    -> "The full Men's Mental Health audio library\ncomes with a plan. Two of each stay free."
    PaywallReason.WOMEN_MIND_AUDIO   -> "The full Women's Mental Health audio library\ncomes with a plan. Two of each stay free."
    PaywallReason.PRAYER_WALK_MAP    -> "The Prayer walk map comes with any plan:\na short prayer for each place you pass."
    PaywallReason.BIBLE_AUDIO        -> "Listen to the whole Bible, any chapter,\nwith the Faith plan."
    PaywallReason.BABY_TRACKER       -> "The baby tracker comes with any plan:\nfeeds, sleep, diapers, growth and milestones."
    PaywallReason.BODY_ENERGY        -> "The body & energy log comes with any plan:\nyour energy, pain and rest days."
    PaywallReason.HYMNS              -> "Every hymn and worship song\ncomes with any plan."
    PaywallReason.BIBLE_NOTES        -> "Verse images come with the Faith plan.\nReading, highlights and notes stay free."
    PaywallReason.CREATE_GROUP       -> "Groups, circles and posting on the prayer wall\ncome with any plan."
    PaywallReason.CHURCH             -> "Your church comes with Complete,\nor a seat on your church's own plan."
    PaywallReason.GENERIC            -> "Seven plans, so you only pay for\nwhat you use. Each one includes the plans below it."
}

@Composable
fun PaywallScreen(
    viewModel: AppViewModel,
    reason: PaywallReason,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val appState by viewModel.state.collectAsState()
    // The website build sells the four plans on holysteps.org (no Google Play); the Play build keeps the
    // seven tiers on Play Billing below.
    // Every build sells plans on holysteps.org: the license key and QR code come by email.
    if (com.holysteps.app.data.WebPayments.ENABLED) {
        WebPlansPaywall(viewModel, appState, reason, onDismiss)
        return
    }
    val myRank = appState.user.planRank()
    val webStore = false
    val now = remember { System.currentTimeMillis() }
    val acct = appState.planAccount
    val termRunning = false
    val faith = appState.user.contentMode.isFaith
    // Lower plans are included; the plan you're on is "included" unless it's a term you can add time to.
    fun owns(tier: PlanTier) = tier.rank < myRank || (tier.rank == myRank && !(termRunning && myRank > 0))
    fun priceOf(tier: PlanTier, p: BillingPeriod) = if (webStore) tier.priceText(p) else viewModel.priceFor(tier, p)
    // Start on the plan that unlocks what the person just tapped, or the next one up from where they are.
    val start = remember(reason) {
        reason.suggestedTier(myRank) ?: PlanTier.entries.firstOrNull { it.rank > myRank } ?: PlanTier.MAXIMUM
    }
    var selected by remember(reason) { mutableStateOf(start) }
    var period by remember { mutableStateOf(BillingPeriod.YEARLY) }
    var showRedeem by remember { mutableStateOf(false) }
    if (showRedeem) RedeemCodeDialog(viewModel, appState, onDismiss = { showRedeem = false })

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            .clickable { /* consume background clicks */ },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(SolidSurface)
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .verticalScroll(rememberScrollState())
                .padding(bottom = 36.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close", tint = TextMuted) }
            }

            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("✨", fontSize = 36.sp)
                Spacer(Modifier.height(6.dp))
                Text("Choose your plan", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light)
                HarmonyItalicAccent(
                    text = "grow at your own pace",
                    fontSize = 19,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(paywallMessage(reason, appState.user.contentMode.isFaith), color = TextMuted, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
                if (termRunning) {
                    Spacer(Modifier.height(10.dp))
                    val left = WebStore.daysLeft(acct.premiumExpiresAt, now) ?: 0
                    Text(
                        "Your ${appState.user.planName()} plan runs until ${longDate(acct.premiumExpiresAt)} ($left day${if (left == 1) "" else "s"} left).",
                        color = HarmonyAccent, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            PeriodToggle(period, onChange = { period = it }, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(14.dp))

            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PlanTier.entries.forEach { tier ->
                    TierCard(
                        tier = tier,
                        period = period,
                        price = priceOf(tier, period),
                        selected = selected == tier,
                        owned = owns(tier),
                        suggested = tier == reason.suggestedTier(myRank),
                        onClick = { selected = tier }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            val ownedSelected = owns(selected)
            run {
            val trial = !ownedSelected && viewModel.hasFreeTrial(selected, period)
            Button(
                onClick = {
                    context.findActivity()?.let { viewModel.purchaseSubscription(it, selected, period) }
                    onDismiss()
                },
                enabled = !ownedSelected,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
            ) {
                Text(
                    text = when {
                        ownedSelected -> "Included in your plan"
                        trial -> "Start free trial · ${selected.nameFor(appState.user.contentMode.isFaith)}"
                        else -> "Continue with ${selected.nameFor(appState.user.contentMode.isFaith)} · ${viewModel.priceFor(selected, period)}${if (period == BillingPeriod.MONTHLY) "/mo" else "/yr"}"
                    },
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HarmonyOnGold
                )
            }

            Spacer(Modifier.height(10.dp))
            // Google Play only allows a link out to the website's checkout under its US external-links program, so the
            // Play build doesn't offer one: Play installs buy through Play, or redeem a code.
            Text(
                text = "Restore Purchase", color = PurpleText, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).clickable { viewModel.restorePurchases() }.padding(vertical = 4.dp)
            )
            }
            Text(
                text = "Have a license key or QR code?", color = PurpleText, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).clickable { showRedeem = true }.padding(vertical = 4.dp)
            )

            if (webStore) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Paying from Ghana or elsewhere in Africa? You can load a virtual dollar card with Mobile Money (MoMo) and use it here. See other ways to pay →",
                    color = PurpleText, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .clickable { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://holysteps.org/pay-options"))) }
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = (if (webStore)
                    "Plans are billed by card on holysteps.org (secure checkout by Stripe) and renew automatically until you cancel. Cancel anytime at holysteps.org/manage — your plan stays active to the end of the period you've paid for. "
                else
                    "Prices come from Google Play and renew until cancelled. You can change plan or cancel any time in Google Play. ") +
                    "Free forever: Freedom support, steps, the guided coach${if (appState.user.contentMode.isFaith) ", hymns and worship songs" else ""}.",
                color = Color(0xFF6B7280), fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 16.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            )
        }
    }
}

@Composable
private fun PeriodToggle(period: BillingPeriod, onChange: (BillingPeriod) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
            .padding(4.dp)
    ) {
        BillingPeriod.entries.forEach { p ->
            val on = p == period
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (on) HarmonyGoldButton else Color.Transparent)
                    .clickable { onChange(p) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (p == BillingPeriod.YEARLY) "Yearly · about 2 months free" else "Monthly",
                    color = if (on) HarmonyOnGold else TextMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun TierCard(tier: PlanTier, period: BillingPeriod, price: String, selected: Boolean, owned: Boolean, suggested: Boolean, onClick: () -> Unit) {
    val faith = com.holysteps.app.data.LocalContentMode.current.isFaith
    val prev = PlanTier.fromRank(tier.rank - 1)
    GlassCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        glow = if (selected || suggested) HarmonyGoldButton else null,
        warm = selected
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tier.emoji, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tier.nameFor(faith), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (owned) PlanBadge("INCLUDED", HarmonyRingBody, HarmonyOnGold)
                    else if (suggested) PlanBadge("FITS WHAT YOU TAPPED", HarmonyGoldButton, HarmonyOnGold)
                }
                Text(tier.taglineFor(faith), color = TextMuted, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(price, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(if (period == BillingPeriod.MONTHLY) "per month" else "per year", color = HarmonyAccent, fontSize = 11.sp)
            }
        }
        if (selected) {
            Spacer(Modifier.height(10.dp))
            if (prev != null) Text("Everything in ${prev.nameFor(faith)}, plus:", color = TextMuted, fontSize = 12.sp)
            tier.addsFor(faith).forEach { line ->
                Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Check, null, tint = HarmonyAccent, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(line, color = TextSecondary, fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
            if (period == BillingPeriod.YEARLY) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "About ${String.format(java.util.Locale.US, "$%.2f", tier.yearlyMonthlyEquivalent)} a month, billed yearly.",
                    color = TextMuted, fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun PlanBadge(text: String, bg: Color, fg: Color) {
    Spacer(Modifier.width(8.dp))
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

// ── Streak Shield Store Sheet ─────────────────────────────────────────────────

@Composable
fun StreakShieldStoreSheet(
    currentBalance: Int,
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC000000)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(SolidSurface)
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(24.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("🛡️ Streak Shields", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, "Close", tint = TextMuted)
                }
            }

            Text(
                "Protect your streak when life gets busy.\nShields are used for you on a day you miss (one each, up to 2 days in a row), so your streak stays intact.",
                color = TextMuted,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "You have $currentBalance shield${if (currentBalance == 1) "" else "s"}",
                color = GoldPrimary.readable(),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )

            Spacer(Modifier.height(20.dp))

            // No store purchases: shields come with your plan each month, or are earned.
            val points = viewModel.state.collectAsState().value.user.rewardPoints
            ShieldWay("🙏 An act of service", "Do something kind for someone today and log it on Home. Once a day.") { onDismiss() }
            Spacer(Modifier.height(10.dp))
            ShieldWay("⭐ Trade 250 points", if (points >= 250) "You have $points points. Tap to trade." else "You have $points points. Earn them by praying, walking and checking in.") {
                if (points >= 250) viewModel.redeemForShield(250)
            }
            Spacer(Modifier.height(10.dp))
            ShieldWay("👑 With any plan", "Every plan adds 2 shields at the start of each month.") { viewModel.showPaywall(PaywallReason.GENERIC); onDismiss() }
            Spacer(Modifier.height(10.dp))
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Unwraps ContextWrapper layers (Compose can hand out a themed wrapper) to the hosting Activity Play Billing needs. */
private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}


private fun planNameOf(rank: Int, faith: Boolean): String = (PlanTier.fromRank(rank) ?: PlanTier.MAXIMUM).nameFor(faith)

private fun longDate(ms: Long): String = java.text.SimpleDateFormat("MMMM d, yyyy", java.util.Locale.US).format(java.util.Date(ms))


@Composable
private fun ShieldWay(title: String, sub: String, onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        glow = HarmonyGoldButton
    ) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Spacer(Modifier.height(2.dp))
        Text(sub, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
