package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*
import java.util.Locale

/**
 * Plans and pricing, calmly, away from any locked feature: what stays free, what each plan adds and costs,
 * and how paying works (renews until cancelled). Prices come from the same data
 * the store uses (Plan, WebStore), so this page can't drift from what checkout charges.
 */
@Composable
fun PricingScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    // The Play release shows the live Google Play catalog (Play's own prices), not website prices or website-only plans.
    if (WebPayments.viaPlay) {
        WebPlansPaywall(viewModel, state, PaywallReason.GENERIC, onBack)
        return
    }
    val user = state.user
    val faith = user.contentMode.isFaith
    val now = remember(state.planClock) { System.currentTimeMillis() }
    val running = user.runningPlans(now); val freeWeekEnd = com.holysteps.app.data.FreeWeek.runningEnd(user, now); val paidRunning = if (freeWeekEnd > 0L) emptySet() else running; LaunchedEffect(Unit) { com.holysteps.app.data.FeatureUse.use("plan_page") }
    var showRedeem by remember { mutableStateOf(false) }
    if (showRedeem) RedeemCodeDialog(viewModel, state, onDismiss = { showRedeem = false })
    val onSite = true   // the Play build returned above; web and Galaxy builds pay on holysteps.org

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        Column(
            Modifier.fillMaxWidth()
                .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)
        ) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.height(10.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                glow = HarmonyGoldButton,
                warm = true
            ) {
                Text("💳 PLANS AND PRICING", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(4.dp))
                Text("What's free, what's paid", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light,
                    modifier = Modifier.semantics { heading() })
                HarmonyItalicAccent(
                    text = "simple, transparent & unhurried",
                    fontSize = 19,
                    textAlign = TextAlign.Start
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Most of HolySteps is free for good. A plan adds more. It renews each month or year until you cancel, and you can cancel anytime.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }

        // ── Where you are now ──
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            PricingHeading("Your plan")
            state.sharedPlan?.let { sp ->
                Text("${if (sp.seats == 2) "💞" else "👨‍👩‍👧"} ${sp.title} · ${sp.seatsUsed} of ${sp.seats} places used", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp)
                if (sp.placesLeft > 0) Text("Share your code: ${sp.code}", color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            }
            // Free week badge uses freeWeekEnd computed with paidRunning above.
            if (freeWeekEnd > 0L) { FreeWeekBadge(freeWeekEnd); Spacer(Modifier.height(6.dp)) }
            when {
                paidRunning.isNotEmpty() -> paidRunning.filter { !(user.planIsForOthers(it) && paidRunning.size < Plan.entries.size) }.sortedBy { it.ordinal }.forEach { p ->
                    val end = user.planEnds[p]
                    Text("${p.emoji} ${user.nameOf(p)} · until ${longDay(end)}", color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                }
                freeWeekEnd > 0L -> Text("Everything is open during your free week.", color = TextPrimary, fontSize = 14.sp); user.hasAnyPlan(now) -> Text("👑 ${user.planName(now)}", color = TextPrimary, fontSize = 14.sp)
                else -> Text("You're on the free version.", color = TextPrimary, fontSize = 14.sp)
            }
        }

        // ── The crown ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            PricingHeading("🔒 What the lock means")
            Text(
                "Anything that needs a plan shows grayed out with a 🔒 and the plan that opens it, so you know before you tap. Everything else is free.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
            )
        }

        // ── Free ──
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            PricingHeading("Free for good")
            freeFeatures(faith).forEach { (emoji, text) -> PricingLine(emoji, text) }
        }

        // ── The four plans ──
        Spacer(Modifier.height(20.dp))
        Text("The plans", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() })
        Spacer(Modifier.height(8.dp))
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // The plans made for this person, best fit for their setup answers first (see Plans.kt plansToOffer).
            val fits = user.fittingPlans()
            user.plansToOffer().forEach { p ->
                val month = WebStore.planItem(p, WebStore.Term.MONTH)
                val year = WebStore.planItem(p, WebStore.Term.YEAR)
                PlanCard(
                    emoji = p.emoji, title = user.nameOf(p), subtitle = p.taglineFor(faith).let { t -> if (user.nameOf(p) == "For women") t.removePrefix("For women — ").replaceFirstChar { it.uppercase() } else t },
                    price = "${month.priceText} for 30 days · ${year.priceText} for a year",
                    lines = p.featuresFor(faith),
                    running = p in paidRunning,
                    highlight = p in fits && p !in paidRunning
                )
            }
            GlassCard {
                Text("Every plan also gives you", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                (everyPlanPerks(faith) + "${WebPayments.MONTHLY_PLAN_SHIELDS} Streak Shields every month").forEach { PricingLine("✓", it) }
            }
            val ch1 = WebStore.choose2(WebStore.Term.MONTH)
            val ch2 = WebStore.choose2(WebStore.Term.YEAR)
            PlanCard(
                emoji = "✌️", title = "Choose 2", subtitle = "Pick any two plans",
                price = "${ch1.priceText} for 30 days · ${ch2.priceText} for a year",
                lines = listOf("Any two of the four plans, in one subscription"),
                running = false,
                highlight = false
            )
            val c30 = WebStore.complete(WebStore.Term.MONTH)
            val c1 = WebStore.complete(WebStore.Term.YEAR)
            val c2 = WebStore.complete(WebStore.Term.TWO_YEARS)
            PlanCard(
                emoji = "👑", title = "Complete", subtitle = "All four plans, working together",
                price = "${c30.priceText} for 30 days · ${c1.priceText} for a year · ${c2.priceText} for 2 years",
                lines = Plan.entries.map { "${it.emoji} ${user.nameOf(it)}" } + COMPLETE_EXTRAS,
                running = paidRunning.size == Plan.entries.size,
                highlight = true
            )
            val couple = WebStore.COUPLE
            PlanCard(
                // Couple is Faith + Cycle + Wellness for two (WebStore.COUPLE), not Complete.
                emoji = "💞", title = "Couple", subtitle = COUPLE_SUBTITLE,
                price = "${couple.priceText} a year for two",
                lines = COUPLE_LINES,
                running = state.sharedPlan?.planId?.startsWith("couple_") == true
            )
            PlanCard(
                emoji = "⛪", title = if (faith) "Church and groups" else "Groups and teams",
                subtitle = if (faith) "Complete for your whole church" else "Complete for your whole group",
                price = WebStore.CHURCH_PRICE_LINE,
                lines = listOf("Everyone gets Complete: all four plans",
                    if (faith) "Plus church tools: a sermon-of-the-week journey, care buddies, check-ins and pastor care" else "Plus group tools to care for everyone together",
                    "10 people or more, any size: we set it up for you",
                    "Email support@holysteps.org and we'll set up your plan and bill the church directly"),
                running = WebStore.CHURCH.any { it.id == state.sharedPlan?.planId }
            )
        }

        // ── How paying works ──
        Spacer(Modifier.height(20.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            PricingHeading("How paying works")
            val lines = buildList {
                add("💳" to if (onSite) "You pay by card on holysteps.org. Checkout is by Stripe; HolySteps never sees your card."
                            else "You pay by card on our website.")
                add("📅" to "Plans are monthly or yearly and renew until you cancel.")
                add("🔕" to "Cancel anytime at holysteps.org/manage. You keep your plan until the end of the time you've paid for.")
                add("➕" to "Buying a plan that's still running adds the new days to its end, so no time is lost.")
                add("✉️" to "A license key with a QR code comes by email. Keep it: it's your receipt, and you can redeem it in the app if a plan ever doesn't switch on.")
                add("🎁" to "Any plan can be bought as a gift. The code goes to your email to give away.")
                if (state.planAccount.playExpiresAt > now) add("▶️" to "Your Google Play subscription is managed in Google Play, where you can cancel it.")
            }
            lines.forEach { (e, t) -> PricingLine(e, t) }
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { viewModel.showPaywall(PaywallReason.GENERIC) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) { Text("See plans", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        Spacer(Modifier.height(10.dp))
        if (com.holysteps.app.data.RedeemEntry.shown(kids = com.holysteps.app.data.KidsMode.active)) Text(
            "Have a license key or QR code?", color = HarmonyAccent, fontSize = 14.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable { showRedeem = true }.padding(vertical = 8.dp)
        )
    }
}

/**
 * What stays free, in the words for the user's mode. Checked against Feature: none of these is behind a plan. The
 * website's "Free for everyone" list is the same words (FREE_FEATURES and FREE_FEATURES_CALM in the server's
 * planInfo.ts); the one-sentence summary is [com.holysteps.app.data.FreeForever].
 */
internal fun freeFeatures(faith: Boolean): List<Pair<String, String>> = buildList {
    add("👣" to "Steps, walks and goal streaks, with free walking journeys")
    add("📊" to "Walk statistics by week, month and year")
    add("🗺️" to "Map sharing that hides your home")
    add("⌚" to "Steps from your ring or watch")
    if (faith) {
        add("🙌" to "The Faith in Fitness setting")
        add("📖" to "The whole Bible in every translation, with text size, cross-references, commentary, highlights and notes")
        add("🎧" to "Listen to any chapter of the Bible, the best-loved read by our narrators, Grace and Michael")
        add("🙏" to "The daily devotional's Scripture and prayer, guided prayer, your prayer list, the verse of the day and prayer streaks")
        add("🎤" to "A free recorded sermon every week")
        add("🧱" to "Reading the prayer wall")
        add("⚔️" to "Scripture Duels: head-to-head verse recall with anyone")
        add("🎵" to "One hymn, one worship song and one song of your own (every song is in the Faith plan)")
        add("⏰" to "The wake-up alarm, with a prayer, a verse or a word of motivation")
        add("🏠" to "The home screen widget, with a verse for your morning, afternoon and evening")
    } else {
        add("🌅" to "Daily intentions and practice streaks")
        add("⏰" to "The wake-up alarm, with a word of motivation")
        add("🏠" to "The home screen widget, with a reflection for your morning, afternoon and evening")
    }
    add("📓" to "Journal and daily check-ins, showing your last 7 days")
    add("🌸" to "Period tracking (the deeper cycle insights are in the Women's Wellness plan)")
    add("⏰" to "Period product and birth control reminders, with missed-pill help and heavy-bleeding warning signs")
    add("🛡️" to "Men's checkups, vaccines and monthly self-checks for your age")
    add("👶" to "Baby safety guidance")
    add("🧠" to "A private mood check-in, with crisis help one tap away")
    add("💞" to "Support your partner's cycle: share a private, locked code")
    add("🛡️" to "A safety circle with SOS")
    add("🕊️" to "Freedom support")
    add("💪" to "Comeback streaks: win back a long streak you lost")
    add("📤" to "Your data export")
    add("💬" to "3 ${if (faith) "Faith Chat" else "Coach chat"} questions to start, and more for reward points")
}

@Composable
private fun PricingHeading(text: String) {
    Text(text, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun PricingLine(emoji: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(emoji, fontSize = 14.sp, modifier = Modifier.width(26.dp))
        Text(text, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PlanCard(
    emoji: String, title: String, subtitle: String, price: String, lines: List<String>,
    running: Boolean, highlight: Boolean = false
) {
    var open by remember { mutableStateOf(false) }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = if (open) "Hide what's included" else "Show what's included") { open = !open },
        glow = if (highlight || running) HarmonyGoldButton else null,
        warm = highlight
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (running) {
                        Spacer(Modifier.width(8.dp))
                        Text("YOURS", color = HarmonyRingBody, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
                Text(subtitle, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text(if (open) "▲" else "▼", color = TextMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(price, color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
        if (open) {
            Spacer(Modifier.height(8.dp))
            lines.forEach { PricingLine("✓", it) }
        }
    }
}

private fun money(v: Double) = String.format(Locale.US, "$%,.2f", v)
private fun longDay(ms: Long): String = java.text.SimpleDateFormat("MMMM d, yyyy", Locale.US).format(java.util.Date(ms))
