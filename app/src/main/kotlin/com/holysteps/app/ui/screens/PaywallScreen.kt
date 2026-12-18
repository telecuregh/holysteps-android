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

/** Words under the title for each thing that can open the paywall: the same current plan names as the plans sheet. */
internal fun paywallMessage(reason: PaywallReason, faith: Boolean = true): String = webPaywallMessage(reason, faith)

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
                        else -> "Continue with ${selected.nameFor(appState.user.contentMode.isFaith)} · ${viewModel.priceFor(selected, period)}${if (period == BillingPeriod.MONTHLY) "/mo" else "/yr"}"
                    },
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HarmonyOnGold
                )
            }

            Spacer(Modifier.height(10.dp))
            // Google Play only allows a link out to the website's checkout under its US external-links program, so the
            // Play build doesn't offer one: Play installs buy through Play, or redeem a code.
            Text(
                text = "Restore purchases", color = PurpleText, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).clickable { viewModel.restorePurchases() }.padding(vertical = 4.dp)
            )
            }
            if (com.holysteps.app.data.RedeemEntry.shown(kids = com.holysteps.app.data.KidsMode.active)) Text(
                text = "Have a license key or QR code?", color = PurpleText, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).clickable { showRedeem = true }.padding(vertical = 4.dp)
            )

            if (webStore) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Paying internationally? If your card is declined, you can load money onto a virtual card and use it here. See other ways to pay →",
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
                    "Prices come from Google Play and renew until cancelled. You can change plan or cancel any time in Google Play. "),
                color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 17.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            )
            // The same free-forever words as the plans sheet and holysteps.org.
            Text(
                com.holysteps.app.data.FreeForever.sentence(appState.user.contentMode.isFaith),
                color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 17.sp,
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
                    if (p == BillingPeriod.YEARLY) "Yearly" else "Monthly",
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
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
