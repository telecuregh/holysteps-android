package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import com.holysteps.app.data.trialOffered
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.COMPLETE_EXTRAS
import com.holysteps.app.data.COUPLE_LINES
import com.holysteps.app.data.COUPLE_SUBTITLE
import com.holysteps.app.data.PaywallReason
import com.holysteps.app.data.Choose2Picker
import com.holysteps.app.data.Plan
import com.holysteps.app.data.UserProfile
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.nameOf
import com.holysteps.app.data.plansToOffer
import com.holysteps.app.data.planIsForOthers
import com.holysteps.app.data.WebStore
import com.holysteps.app.data.everyPlanPerks
import com.holysteps.app.data.hasAnyPlan
import com.holysteps.app.data.planName
import com.holysteps.app.data.planRank
import com.holysteps.app.data.runningPlans
import com.holysteps.app.data.suggestedPlan
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*
import java.util.Locale

/** Words under the title for each thing that can open the paywall, naming the plan that opens it. */
internal fun webPaywallMessage(reason: PaywallReason, faith: Boolean, user: UserProfile? = null): String = when (reason) {
    PaywallReason.AI_CHAT_LIMIT -> (if (faith) "Faith Chat" else "Coach Chat") + " comes with every plan."
    PaywallReason.PREMIUM_DEVOTIONAL -> if (faith) "Devotional plans are part of the Faith plan." else "Guided plans are part of the Stillness plan."
    PaywallReason.PREMIUM_AUDIO, PaywallReason.SANCTUARY ->
        if (faith) "The full Sanctuary, every journey and soundscape,\nis part of the Faith plan." else "Every calm session and soundscape\nis part of the Stillness plan."
    PaywallReason.PREMIUM_JOURNEY -> if (faith) "Every Bible journey is part of the Faith plan." else "Every walking journey is part of the Stillness plan."
    PaywallReason.PREMIUM_VERSES -> if (faith) "Every Scripture memory verse\nis part of the Faith plan." else "More of this is part of the Stillness plan."
    PaywallReason.FAMILY_RELAY -> if (faith) "Family Faith Relay is part of the Faith plan." else "The Family Relay is part of the Stillness plan."
    PaywallReason.ADAPTIVE_COACH -> "The Adaptive Coach is part of the Fitness plan:\nit learns your sleep, stress and week."
    PaywallReason.CAMERA_FORM_COACH -> "The Camera Form Coach is part of the Fitness plan."
    PaywallReason.WALK_PLUS -> "Guided walk plans and every walk insight\nare part of the Fitness plan."
    PaywallReason.WALK_AI_CHECK -> "A written check on every walk\nis part of the Fitness plan."
    PaywallReason.REAL_STAKES_CHALLENGE -> "Commitment challenges are part of the Fitness plan."
    PaywallReason.WEARABLE_INSIGHTS -> "Sleep and heart insights from your ring or watch\ncome with the Fitness or Wellness plan. Steps stay free."
    PaywallReason.CYCLE_INSIGHTS, PaywallReason.CYCLE_EXPORT -> "Every cycle phase insight and your doctor report\nare part of the ${user?.nameOf(Plan.CYCLE) ?: "Women's Wellness"} plan."
    PaywallReason.PARTNER_COACHING -> "Partner coaching is part of the Women's Wellness and Wellness plans."
    PaywallReason.TRENDS -> when (user?.gender) {
        UserGender.FEMALE -> "Your full Life and Wellness Trends\ncome with the ${user.nameOf(Plan.CYCLE)} plan."
        UserGender.MALE -> "Your full Life and Wellness Trends\ncome with the Wellness plan."
        else -> "Your full Life and Wellness Trends\ncome with the Cycle or Wellness plan."
    }
    PaywallReason.MENS_HEALTH -> "The men's wellness plan is part of the Wellness plan."
    PaywallReason.MENS_MIND_AUDIO -> "The full Men's Mental Health audio library\nis part of the Wellness plan. Two of each stay free."
    PaywallReason.WOMEN_MIND_AUDIO -> "The full Women's Mental Health audio library\nis part of the Women's Wellness plan. Two of each stay free."
    PaywallReason.PRAYER_WALK_MAP -> if (faith) "The Prayer walk map is part of the Faith plan:\na short prayer for each place you pass." else "The Kindness walk map is part of the Stillness plan:\na kind wish for each place you pass."
    PaywallReason.LIVE_ROOMS -> "Hosting live rooms and group walks\ncomes with every plan. Joining is free."
    PaywallReason.BIBLE_AUDIO -> if (faith) "Listening to the Bible is free, every chapter.\nPlans add the rest of HolySteps." else "Listening is free.\nPlans add the rest of HolySteps."
    PaywallReason.HABIT_CIRCLES -> "Custom habit circles come with Complete."
    PaywallReason.HABIT_CIRCLE_LIMIT -> "Lead up to 3 habit circles with any plan,\nor 10 with Complete."
    PaywallReason.BABY_TRACKER -> "The baby tracker comes with the Cycle or Wellness plan:\nfeeds, sleep, diapers, growth and milestones."
    PaywallReason.BODY_ENERGY -> "The body & energy log comes with the Cycle or Wellness plan:\nyour energy, pain and rest days."
    PaywallReason.HYMNS -> if (faith) "Every hymn and worship song\nis part of the Faith plan." else "This is part of the Stillness plan."
    PaywallReason.BIBLE_NOTES -> if (faith) "Verse images are part of the Faith plan.\nReading, highlights and notes stay free." else "This is part of the Stillness plan."
    PaywallReason.CREATE_GROUP -> if (faith) "Groups, circles and posting on the prayer wall\ncome with any plan." else "Groups, circles and posting on the wall\ncome with any plan."
    PaywallReason.CHURCH -> if (faith) "Your church comes with Complete,\nor a seat on your church's own plan." else "Your community comes with Complete,\nor a seat on its own plan."
    PaywallReason.JOURNAL_LIMIT -> "Your older entries are safe.\nEvery plan opens your whole journal."
    PaywallReason.GENERIC -> "Pick just what you need, or all four in Complete.\nRenews until you cancel. Cancel anytime."
}

private val Sheet = Color(0xFF1F1535)
private val Line = Color(0xFF374151)
private val Muted = Color(0xFF9CA3AF)

private fun money(v: Double) = String.format(Locale.US, "$%,.2f", v)
private fun longDate(ms: Long): String = java.text.SimpleDateFormat("MMMM d, yyyy", Locale.US).format(java.util.Date(ms))

/** The website build's paywall: the four plans, Complete, Family and Church, bought on holysteps.org. */
@Composable
fun WebPlansPaywall(viewModel: AppViewModel, appState: AppState, reason: PaywallReason, onDismiss: () -> Unit) {
    val user = appState.user
    val faith = user.contentMode.isFaith
    val planCtx = androidx.compose.ui.platform.LocalContext.current
    val now = remember(appState.planClock) { com.holysteps.app.data.PlanClock.now() }
    // Prices and discounts come from the website (set in the admin console). Reading this builds the cards again when they change.
    val priceVersion by viewModel.priceVersion.collectAsState()
    val running = user.runningPlans(now).intersect(user.planEnds.ownedForPricing(user.trialUsedAt, now))
    val acct = appState.planAccount
    // "Maxed" = already has all four plans (Complete, or a Family/Church seat that grants them): nothing to upgrade to.
    val maxed = running.containsAll(Plan.ALL)
    val hasOpenEnd = PlanPresentation.hasOpenEnd(acct, running, user.planEnds)
    val completeEnd = PlanPresentation.completeEnd(running, user.planEnds)
    // Owns any paid plan already: a new purchase of a higher plan is an "Upgrade", not a plain "Buy".
    val ownsAny = running.isNotEmpty() || user.planRank() > 0 || appState.sharedPlan != null
    val signup = appState.signupPlans && appState.showPaywall
    val offer = appState.offer.takeIf { appState.showPaywall && it?.reason == reason }
    val suggested = offer?.plan ?: reason.suggestedPlan(user)
    val relevant = suggested?.takeIf { it in user.plansToOffer() && it !in running }
    var term by remember { mutableStateOf(WebStore.Term.MONTH) }
    var gift by remember { mutableStateOf(false) }
    var showRedeem by remember { mutableStateOf(false) }
    if (showRedeem) RedeemCodeDialog(viewModel, appState, onDismiss = { showRedeem = false })

    fun buy(item: WebStore.Item) = viewModel.buyOnWebsite(item, gift)

    // Every subscription sold inside the Play build uses Google Play Billing. A card is purchasable only after Play
    // returns the exact product/base-plan price; website prices are never used as a Play fallback.
    val playBilling = com.holysteps.app.data.WebPayments.viaPlay
    fun playPrice(item: WebStore.Item): String? = if (playBilling) viewModel.playPlanPrice(item) else null
    fun inPlayCatalog(item: WebStore.Item): Boolean = !playBilling || playPrice(item) != null
    fun priceOf(item: WebStore.Item): String = if (playBilling) playPrice(item) ?: "Unavailable" else item.priceText
    fun priceLine(item: WebStore.Item): String = when {
        playBilling && !inPlayCatalog(item) -> "Unavailable in Google Play"
        gift -> PlanPresentation.giftPrice(item)
        else -> priceOf(item) + item.term.per
    }
    // Complete in Google Play replaces at most one Play plan: anything else keeps renewing, so it isn't an "upgrade" then.
    val playReplacesAll = !playBilling || viewModel.playCompleteReplacesAll(running.size, appState.sharedPlan != null)
    fun playAvailabilityNote(item: WebStore.Item): String =
        if (inPlayCatalog(item)) playNote(item) else "This option isn't available from Google Play yet."

    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).clickable { }, contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.94f)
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
                Text(offer?.headline() ?: relevant?.let { user.nameOf(it) } ?: "Choose what you need", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                val showFreeWeek = !gift && !ownsAny && appState.hasCompletedOnboarding && appState.trialOffered(now)
                val detail = when {
                    signup -> "Choose only the areas you want. You can change your plan later in Profile."
                    gift -> PlanPresentation.GIFT_TERMS
                    offer != null -> offer.detail(faith)
                    reason == PaywallReason.GENERIC && (hasOpenEnd || showFreeWeek || com.holysteps.app.data.FreeWeek.runningEnd(user, now) > 0L) -> null
                    else -> webPaywallMessage(reason, faith, user)
                }
                if (detail != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(detail, color = TextMuted, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
                }
                if (signup) TextButton(onClick = onDismiss) { Text("Continue for free") }
                if (offer is com.holysteps.app.data.UpgradeChoice.Listening) {
                    TextButton(onClick=onDismiss) { Text("Back to free stories") }
                }
                if (showFreeWeek) {
                    OutlinedButton(onClick={viewModel.startTrial()},enabled=!appState.trialBusy && !appState.webCheckoutBusy) {
                        Text(if(appState.trialBusy) "Starting…" else "Start my free week")
                    }
                    Text("Try every part of HolySteps free for 7 days. No card, and nothing to cancel: it simply ends.",
                        color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
                }
                appState.trialMessage?.let { Text(it,color=TextMuted,fontSize=13.sp) }
                YourPlansLine(appState, now)
            }


            // Play cards fail closed individually when Google Play does not return an active base plan.
            val playClosed = appState.trialBusy

            Spacer(Modifier.height(18.dp))
            TermToggle(term, onChange = { term = it }, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(14.dp))
            // Two plans first: Complete, and the plan for the part of the app this person came from. "See all plans" opens the rest.
            val fits = remember(user, planCtx, signup) { user.preferredPlans(planCtx) }
            val primary = relevant ?: fits.firstOrNull() ?: user.plansToOffer().firstOrNull()
            var showAll by rememberSaveable(reason) { mutableStateOf(false) }

            val pairOffer = WebStore.choose2(term)
            val restorePair = playBilling && appState.pairNeedsSelection
            val showPair = !playBilling || restorePair || (!playClosed && !ownsAny && inPlayCatalog(pairOffer))
            var bundle by rememberSaveable(signup) { mutableStateOf(1) }
            if (signup) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (bundle == 1) {
                        Text("1 plan", color = PurpleText, modifier = Modifier.align(Alignment.CenterVertically))
                        TextButton(onClick = { bundle = if (showPair) 2 else 3 }) { Text("More options", color = PurpleText) }
                    } else for ((size, label) in listOf(1 to "1 plan", 2 to "Choose 2", 3 to "Complete")) {
                        if (size != 2 || showPair) TextButton(onClick = { bundle = size }) {
                            Text(if (bundle == size) "✓ $label" else label, color = if (bundle == size) PurpleText else TextPrimary)
                        }
                    }
                }
            }
            @Composable fun singles() {
            Spacer(Modifier.height(20.dp))
            Text(if (relevant != null) "Recommended plan" else "Individual plans", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(10.dp))
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Only the plans made for this person (no Cycle plan for a man, no men's plan for a woman), best fit
                // for their setup answers first, and the plan that fits what they tapped above all.
                val order = user.plansToOffer().sortedBy { if (it == primary) -2 else if (it == suggested) -1 else fits.indexOf(it).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }
                order.forEach { p ->
                    val item = WebStore.planItem(p, if (term == WebStore.Term.MONTH) WebStore.Term.MONTH else WebStore.Term.YEAR)
                    var open by remember(reason) { mutableStateOf(!signup && p == primary) }
                    OfferCard(
                        sale = if (playBilling) null else item,
                        emoji = p.emoji, title = user.nameOf(p), subtitle = p.taglineFor(faith),
                        price = priceLine(item), highlight = p == suggested,
                        yearlySave = if (!playBilling && item.term == WebStore.Term.YEAR) savePercent(WebStore.planItem(p, WebStore.Term.MONTH), item) else null,
                        badge = when {
                            p == suggested -> "FITS WHAT YOU TAPPED"
                            p in running -> "YOU HAVE THIS"
                            suggested == null && p in fits -> "FOR YOU"
                            else -> null
                        },
                        lines = if (open) p.featuresFor(faith) + everyPlanPerks(faith) else emptyList(),
                        note = when {
                            !open || playClosed -> null
                            gift -> PlanPresentation.GIFT_CODE
                            p in running -> PlanPresentation.ownedNote(user.planEnds[p])
                            playBilling -> playAvailabilityNote(item)
                            else -> buyLine(acct, user.planEnds, item, now)
                        },
                        button = if (!open || playClosed) null else when { playBilling && (p in running || !inPlayCatalog(item)) -> null; playBilling -> playLabel(priceOf(item), ownsAny); gift -> buyLabel(item, appState, gift); p in running -> null; ownsAny -> upgradeLabel(item, appState); else -> buyLabel(item, appState, gift) },
                        enabled = inPlayCatalog(item) && canBuy(acct, user.planEnds, item, now, appState),
                        onBuy = { buy(item) },
                        onClick = { open = !open }
                    )
                }
            }

            }
            if ((signup && (bundle == 1 || (bundle == 2 && !showPair))) || (!signup && relevant != null)) {
                singles()
                Spacer(Modifier.height(16.dp))
            }
            if (if (signup) bundle == 3 else showAll || maxed) {
            // Keep Complete available without hiding the matching single plan.
            val complete = remember(term, priceVersion, now) { WebStore.complete(term) }
            OfferCard(
                sale = if (playBilling) null else complete,
                emoji = "👑", title = "Complete", subtitle = "All four plans, working together",
                price = priceLine(complete), highlight = suggested == null && !maxed, badge = if (maxed) "YOU HAVE THIS" else "BEST VALUE",
                yearlySave = if (!playBilling && term == WebStore.Term.YEAR) savePercent(WebStore.complete(WebStore.Term.MONTH), complete) else null,
                lines = Plan.entries.map { "${it.emoji} ${user.nameOf(it)}: ${it.taglineFor(faith).lowercase(Locale.US)}" } + COMPLETE_EXTRAS,
                note = when {
                    playClosed -> null
                    gift -> PlanPresentation.GIFT_CODE
                    maxed -> PlanPresentation.ownedNote(completeEnd)
                    playBilling && ownsAny && !playReplacesAll && inPlayCatalog(complete) ->
                        "Billed through Google Play · ${complete.term.label} · Renews until you cancel.\n" + PlanPresentation.playOverlapWarning()
                    playBilling -> playAvailabilityNote(complete)
                    else -> buyLine(acct, user.planEnds, complete, now)
                },
                button = when { playClosed -> null; playBilling && (maxed || !inPlayCatalog(complete)) -> null; playBilling -> playLabel(priceOf(complete), ownsAny && playReplacesAll, toComplete = true); gift -> buyLabel(complete, appState, gift); maxed -> null; ownsAny -> upgradeLabel(complete, appState, toComplete = true); else -> buyLabel(complete, appState, gift) }, enabled = inPlayCatalog(complete) && canBuy(acct, user.planEnds, complete, now, appState),
                onBuy = { buy(complete) },
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                if (term == WebStore.Term.YEAR && !(maxed && !gift) && !playClosed && !playBilling) {
                    val two = WebStore.complete(WebStore.Term.TWO_YEARS)
                    Text("Or 2 years for ${two.priceText} (about ${money(two.priceUsd / 24)} a month)", color = PurpleText, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 8.dp).clickable(enabled = !appState.webCheckoutBusy) { buy(two) })
                }
            }

            }
            // A Play offer is shown only after the current base plan is returned by Google.
            if (showPair && !maxed && (if (signup) bundle == 2 else showAll || restorePair)) {
                Spacer(Modifier.height(16.dp))
                var pickedKeys by rememberSaveable { mutableStateOf(listOf<String>()) }
                val picked = pickedKeys.mapNotNull { Plan.fromKey(it) }
                val ready = Choose2Picker.ready(picked)
                val c2 = remember(term, priceVersion, now) { WebStore.choose2(term) }
                val c2Item = c2.forPlans(picked)
                OfferCard(
                    sale = if (playBilling) null else c2,
                    emoji = "✌️", title = "Choose 2", subtitle = "Pick any two plans",
                    price = if (restorePair) "Already purchased" else priceLine(c2), highlight = false, badge = null,
                    yearlySave = if (!playBilling && term == WebStore.Term.YEAR) savePercent(WebStore.choose2(WebStore.Term.MONTH), c2) else null,
                    lines = emptyList(),
                    note = when {
                        restorePair -> "Choose your two areas. No new charge."
                        gift -> PlanPresentation.GIFT_CODE
                        playBilling -> playNote(c2)
                        ready -> buyLine(acct, user.planEnds, c2Item, now)
                        else -> "Pick two plans to turn them on together in one subscription."
                    },
                    button = when { !ready -> "Pick two plans"; restorePair -> "Restore these two plans"; playBilling -> playLabel(priceOf(c2), false); else -> buyLabel(c2, appState, gift) },
                    enabled = ready && (restorePair || canBuy(acct, user.planEnds, c2Item, now, appState)),
                    onBuy = { if (ready && restorePair) viewModel.restorePlayPair(picked.toSet()) else if (ready) buy(c2Item) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) {
                    Spacer(Modifier.height(10.dp))
                    Text("Picked ${picked.size} of 2", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    user.plansToOffer().forEach { p ->
                        val on = p in picked
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp).defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (on) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
                                .border(1.dp, if (on) HarmonyGoldButton else HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(12.dp))
                                .toggleable(value = on, role = androidx.compose.ui.semantics.Role.Checkbox) { pickedKeys = Choose2Picker.toggle(picked, p).map { it.key } }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.emoji, fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(user.nameOf(p), color = TextPrimary, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                            if (on) Icon(Icons.Default.Check, null, tint = HarmonyAccent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (!signup && relevant == null) singles()
            if (!signup && !showAll) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { showAll = true }, modifier = Modifier.align(Alignment.CenterHorizontally).defaultMinSize(minHeight = 48.dp)) {
                    Text("More options", color = PurpleText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (showAll && (!playBilling || appState.sharedPlan != null)) {
            Spacer(Modifier.height(20.dp))
            Text("Together", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp))
            Spacer(Modifier.height(10.dp))
            // The Couple/Family/Church plan this person is on: marked as theirs, with places used and the code to share.
            val sp = appState.sharedPlan
            fun mine(item: WebStore.Item) = sp != null && (sp.planId == item.id || (item.seats > 1 && sp.planId.substringBefore('_') == item.id.substringBefore('_')) || (sp.planId.isBlank() && sp.name == item.name.substringBefore(" ·")))
            fun mineNote(item: WebStore.Item): String? = if (sp == null || !mine(item)) null else
                "You're on it: ${sp.seatsUsed} of ${sp.seats} places used." + if (sp.placesLeft > 0) " Share your code: ${sp.code}" else ""
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val fam = WebStore.COUPLE   // the two-person plan (yearly only)
                // Couple and Family (shared codes) are sold on the website only, so the Play Billing build shows them
                // only to someone already on one.
                if (!playBilling || mine(fam)) OfferCard(
                    sale = fam,
                    emoji = "💞", title = "Couple", subtitle = COUPLE_SUBTITLE,
                    price = if (gift) PlanPresentation.giftPrice(fam) else fam.priceText + "/yr", highlight = mine(fam), badge = if (mine(fam)) "YOUR PLAN" else "Best for couples",
                    lines = COUPLE_LINES,
                    note = if (gift) PlanPresentation.GIFT_CODE else mineNote(fam) ?: "On for you as soon as you pay, with 1 more place to share. Renews until you cancel.",
                    button = if (playClosed || playBilling || (mine(fam) && !gift)) null else buyLabel(fam, appState, gift), enabled = !appState.webCheckoutBusy, onBuy = { buy(fam) }
                )
                val family = WebStore.FAMILY   // up to 6 people (yearly only)
                if (!playBilling || mine(family)) OfferCard(
                    sale = family,
                    emoji = "🏡", title = "Family", subtitle = "Complete for up to ${family.seats} people",
                    price = if (gift) PlanPresentation.giftPrice(family) else family.priceText + "/yr", highlight = mine(family), badge = if (mine(family)) "YOUR PLAN" else null,
                    lines = listOf("Complete for everyone: all four plans", "One code: each person redeems it on their own phone"),
                    note = if (gift) PlanPresentation.GIFT_CODE else mineNote(family) ?: "On for you as soon as you pay, with ${family.seats - 1} more places to share. Renews until you cancel.",
                    button = if (playClosed || playBilling || (mine(family) && !gift)) null else buyLabel(family, appState, gift), enabled = !appState.webCheckoutBusy, onBuy = { buy(family) }
                )
                // Church & groups aren't sold by self-checkout: a church contacts us and we set the plan up and bill the
                // church directly. An existing church member still sees their own plan marked here, without a buy button.
                WebStore.CHURCH.firstOrNull { mine(it) }?.let { ch ->
                    OfferCard(
                        sale = ch,
                        emoji = "⛪", title = ch.name, subtitle = if (faith) "Complete for your church or small group" else "Complete for your group or team",
                        price = ch.priceText + "/yr", highlight = true, badge = "YOUR PLAN",
                        lines = listOf("One code for up to ${ch.seats} people, a year each"),
                        note = mineNote(ch), button = null, enabled = false, onBuy = {}
                    )
                }
                if (!playBilling) OfferCard(
                    emoji = "⛪", title = if (faith) "Church & groups" else "Groups & teams",
                    subtitle = if (faith) "Complete for your whole church or ministry" else "Complete for your whole organization",
                    price = WebStore.CHURCH_PRICE_LINE, highlight = false, badge = null,
                    lines = listOf(
                        "All four plans for everyone, 10 people or more",
                        if (faith) "Plus church tools: a sermon-of-the-week journey, care buddies, check-ins and private pastor care" else "Plus group tools to care for everyone together",
                        "We set it up for you and bill the church directly",
                    ),
                    note = "Tell us how many people and we'll set it up.",
                    button = "Contact us →", enabled = true,
                    onBuy = {
                        runCatching {
                            planCtx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("mailto:support@holysteps.org?subject=" + android.net.Uri.encode("Church or group plan"))))
                        }
                    }
                )
            }

            Spacer(Modifier.height(20.dp))
            if (!playBilling && (showAll || bundle == 3)) CompareCard(faith, Modifier.padding(horizontal = 20.dp))
            }

            if (!playClosed && !playBilling) {
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp)).background(BgSurface)
                    .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                    .clickable { gift = !gift }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("🎁 Buy as a gift", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("The code comes to your email to give away; nothing switches on here.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
                Switch(checked = gift, onCheckedChange = { gift = it })
            }
            }

            appState.webCheckoutMessage?.let { Notice(it) }
            appState.playCheckout?.let { pc -> WebStore.ALL_ITEMS.firstOrNull { it.id == pc.itemId }?.let { item -> PlayCheckoutDialog(viewModel, appState, item, pc) } }

            // Restore purchases (Google Play build): runs the same check as every start, and says what it found here.
            if (PaywallRestore.shown(com.holysteps.app.data.WebPayments.STORE)) {
                var restoreTapped by rememberSaveable { mutableStateOf(false) }
                DisposableEffect(Unit) { onDispose { viewModel.dismissBillingMessage() } }
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { restoreTapped = true; viewModel.restorePurchases() },
                    enabled = !appState.billingRestoring,
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HarmonyGoldEdge.copy(alpha = 0.5f)),
                    modifier = Modifier.align(Alignment.CenterHorizontally).defaultMinSize(minHeight = 48.dp)
                ) { Text(PaywallRestore.label(appState.billingRestoring), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                Text(PaywallRestore.HINT, color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 16.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp))
                if (restoreTapped) appState.billingMessage?.let { Notice(it) }
            }

            Spacer(Modifier.height(12.dp))
            if (com.holysteps.app.data.RedeemEntry.shown(kids = com.holysteps.app.data.KidsMode.active)) Text(
                text = "Have a license key or QR code?", color = PurpleText, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).clickable { showRedeem = true }.padding(vertical = 4.dp)
            )
            val payCtx = androidx.compose.ui.platform.LocalContext.current
            if (!com.holysteps.app.data.WebPayments.viaPlay) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Paying internationally? If your card is declined, you can load money onto a virtual card and use it here. See other ways to pay →",
                color = PurpleText, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
                    .clickable { payCtx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://holysteps.org/pay-options"))) }
                    .padding(horizontal = 24.dp, vertical = 4.dp)
            )
            }
            Spacer(Modifier.height(6.dp))
            // Keep the billing terms when the sheet still offers purchases, including shared plans.
            val lifetimeOnly = completeEnd != null && PlanPresentation.noEnd(completeEnd) && (playBilling || !showAll)
            Text(
                (if (playClosed) ""
                else if (gift) PlanPresentation.GIFT_CODE + "\n"
                else if (lifetimeOnly) ""
                else if (playBilling) "Billed by Google Play in your currency when you buy. Plans renew automatically every month or year until you cancel in Google Play (Play Store → Payments & subscriptions). "
                else "You're charged when you buy. Plans are paid by card (secure checkout by Stripe) and renew automatically at the same price, every month or year, until you cancel. " +
                    "Cancel anytime at holysteps.org/manage and keep your plan to the end of the time you've paid for. ") +
                    "Groups and circles come with any plan.",
                color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 17.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            )
            if (faith) Text("Faith includes custom verse widgets, prayers, reminders and shareable art.", modifier = Modifier.padding(horizontal = 24.dp))
            // What's free forever: the same words as holysteps.org (FreeForever).
            Spacer(Modifier.height(6.dp))
            Text(
                com.holysteps.app.data.FreeForever.sentence(faith),
                color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 17.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            )
        }
    }
}

/**
 * Google Play build: this build opens no checkout, so Google takes nothing. "Finish on our website" emails the
 * account-tied checkout link (the link is in the email, not in the app), or gives a one-time code to type on the
 * website. Either way the plan switches on here by itself after paying. Nothing in this sheet is a link.
 */
@Composable
private fun PlayCheckoutDialog(viewModel: AppViewModel, appState: AppState, item: WebStore.Item, pc: com.holysteps.app.data.PlayCheckout) {
    val code = appState.webCheckoutCode
    val busy = appState.webCheckoutBusy
    var email by rememberSaveable(pc.itemId) { mutableStateOf(appState.checkoutEmail) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var copied by remember(code?.code) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { viewModel.closePlayCheckout() },
        containerColor = SolidSurface,
        title = { Text(when { code != null -> "Your code for the website"; pc.sentTo.isNotBlank() -> "Check your email"; else -> "Finish on our website" }, color = TextPrimary) },
        text = {
            Column {
                when {
                    code != null -> {
                        val until = remember(code.expiresAt) { java.text.SimpleDateFormat("h:mm a", Locale.US).format(java.util.Date(code.expiresAt)) }
                        Text("1. In your browser, go to holysteps.org\n2. Pick your plan\n3. Enter this code when you pay:",
                            color = TextSecondary, fontSize = 14.sp, lineHeight = 21.sp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            code.code, color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = com.holysteps.app.i18n.tr("Code ") + code.code.filter { it != '-' }.toList().joinToString(" ") }
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("Your plan switches on here by itself after you pay. The code works once, until $until.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    pc.sentTo.isNotBlank() -> Text(
                        "We sent the checkout link to ${pc.sentTo}. Open the email on this phone and tap Open checkout. " +
                            (if (pc.gift) "The gift code comes to that email after you pay." else "After you pay, your plan switches on here by itself.") +
                            " The link works for 24 hours. Not there? Check spam.",
                        color = TextSecondary, fontSize = 14.sp, lineHeight = 21.sp
                    )
                    else -> {
                        Text("${item.name} · ${item.priceText}. We'll email you a link to pay on our website, by card through Stripe. " +
                            (if (pc.gift) "The gift code then comes to your email." else "After you pay, your plan switches on here by itself."),
                            color = TextSecondary, fontSize = 14.sp, lineHeight = 21.sp)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = email, onValueChange = { email = it.take(254) }, singleLine = true, enabled = !busy,
                            label = { Text("Your email") }, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { viewModel.emailCheckoutLink(item, pc.gift, email) }),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                                focusedBorderColor = GoldPrimary, unfocusedBorderColor = NeutralOverlay(0.2f))
                        )
                        if (!pc.gift) TextButton(onClick = { viewModel.playCheckoutCode(item) }, enabled = !busy, contentPadding = PaddingValues(0.dp)) {
                            Text("No email? Use a one-time code instead", color = PurpleText, fontSize = 13.sp)
                        }
                    }
                }
                appState.webCheckoutMessage?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Warning, fontSize = 13.sp, lineHeight = 18.sp) }
            }
        },
        confirmButton = {
            when {
                code != null -> TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(code.code)); copied = true }) {
                    Text(if (copied) "Copied" else "Copy code", color = PurpleText)
                }
                pc.sentTo.isNotBlank() -> TextButton(onClick = { viewModel.closePlayCheckout() }) { Text("Done", color = PurpleText) }
                else -> TextButton(onClick = { viewModel.emailCheckoutLink(item, pc.gift, email) }, enabled = !busy && email.contains('@')) {
                    Text(if (busy) "Sending…" else "Email me the link", color = if (!busy && email.contains('@')) PurpleText else TextMuted)
                }
            }
        },
        dismissButton = {
            if (pc.sentTo.isBlank()) TextButton(onClick = { viewModel.closePlayCheckout() }) { Text(if (code != null) "Done" else "Cancel", color = TextMuted) }
        }
    )
}

@Composable
private fun YourPlansLine(appState: AppState, now: Long) {
    val user = appState.user
    val running = user.runningPlans(now).intersect(user.planEnds.ownedForPricing(user.trialUsedAt, now))
    // The free week: its badge, not "Complete runs until".
    val freeWeekEnd = com.holysteps.app.data.FreeWeek.runningEnd(user, now)
    if (freeWeekEnd > 0L) {
        Spacer(Modifier.height(10.dp))
        FreeWeekBadge(freeWeekEnd)
    }
    val lines = buildList {
        appState.sharedPlan?.let { sp -> add("Your ${sp.title} · ${sp.seatsUsed} of ${sp.seats} places used") }
        if (freeWeekEnd == 0L) {
            val end = PlanPresentation.completeEnd(running, user.planEnds)
            if (end != null) {
                add(PlanPresentation.accessLine("Complete", end))
            } else {
                // The other spouse's plan in a Couple plan (Cycle for him, Wellness for her) isn't theirs to see here.
                Plan.entries.filter { it in running && !user.planIsForOthers(it) }.forEach {
                    add(PlanPresentation.accessLine(user.nameOf(it), user.planEnds[it]))
                }
            }
        }
        if (user.planRank() > 0 && PlanPresentation.lifetimeGrant(appState.planAccount)) {
            if (running.isEmpty()) add("${user.planName(now)} · ${PlanPresentation.NO_END}")
        } else if (user.planRank() > 0 && WebStore.termRunning(appState.planAccount, now)) {
            add("Your ${user.planName(now).takeIf { running.isEmpty() } ?: "earlier"} plan runs until ${longDate(appState.planAccount.premiumExpiresAt)}.")
        }
    }
    if (lines.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    lines.forEach { Text(it, color = Color(0xFFFCD34D), fontSize = 13.sp, textAlign = TextAlign.Center) }
}

/**
 * The plans screen's "Restore purchases", in the Google Play build (a Play purchase lives on the Google account; the
 * website build's plans come back by signing in or redeeming the emailed code). Matches holysteps.org/support.
 */
internal object PaywallRestore {
    const val LABEL = "Restore purchases"
    const val CHECKING = "Checking Google Play…"
    const val HINT = "Bought a plan in Google Play before? Use the same Google account, then tap Restore purchases."
    fun shown(store: String): Boolean = store == "play"
    fun label(restoring: Boolean): String = if (restoring) CHECKING else LABEL
}

/** "Free week · ends Dec 17": a small badge while the free week runs (Profile, the plans screen). */
@Composable
internal fun FreeWeekBadge(endsAt: Long, modifier: Modifier = Modifier) {
    val text = remember(endsAt) { com.holysteps.app.data.FreeWeek.badge(endsAt) }
    Box(
        modifier.clip(RoundedCornerShape(50)).background(GoldPrimary.copy(alpha = 0.14f))
            .border(1.dp, GoldPrimary.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) { Text(text, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun TermToggle(term: WebStore.Term, onChange: (WebStore.Term) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
            .padding(4.dp)
    ) {
        listOf(WebStore.Term.MONTH, WebStore.Term.YEAR).forEach { t ->
            val on = t == term
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) HarmonyGoldButton else Color.Transparent)
                    .clickable { onChange(t) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(if (t == WebStore.Term.YEAR) "Yearly" else "Monthly",
                    color = if (on) HarmonyOnGold else TextMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfferCard(
    emoji: String, title: String, subtitle: String, price: String, highlight: Boolean, badge: String?,
    lines: List<String>, note: String?, button: String?, enabled: Boolean, onBuy: () -> Unit,
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    /** The item this card sells: with a discount running, its usual price and the saving show beside the price. */
    sale: WebStore.Item? = null,
    /** Yearly cards: how much less than 12 months of the monthly price, from the real prices. */
    yearlySave: Int? = null,
    extra: @Composable ColumnScope.() -> Unit = {}
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        glow = if (highlight || badge == "RUNNING") HarmonyGoldButton else null,
        warm = highlight
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(emoji, fontSize = 20.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (badge != null) {
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (badge == "RUNNING") HarmonyRingBody else HarmonyGoldButton).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text(badge, color = HarmonyOnGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(subtitle, color = TextMuted, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
        if (price.isNotBlank()) {
            FlowRow(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (sale != null && sale.onSale) Text("was ${sale.listText}", color = TextMuted, fontSize = 12.sp)
                Text(price, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (sale != null && sale.onSale) Text("Save ${sale.percentOff}%", color = HarmonyRingBody.readable(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                else if (yearlySave != null && yearlySave > 0) Text("Save $yearlySave%", color = HarmonyRingBody.readable(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        var expanded by rememberSaveable(title) { mutableStateOf(false) }
        val preview = lines.size > 5 && !expanded
        (if (preview) lines.take(4) else lines).forEach { line ->
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Default.Check, null, tint = HarmonyAccent, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                Spacer(Modifier.width(8.dp))
                Text(line, color = TextSecondary, fontSize = 14.sp, lineHeight = 19.sp)
            }
        }
        if (lines.size > 5) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Show less" else "Show more", color = HarmonyAccent)
            }
        }
        extra()
        if (onClick != null && lines.isEmpty()) {
            Text("See what's in it ›", color = HarmonyAccent, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, start = 32.dp))
        }
        if (button != null) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onBuy, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
            ) { Text(button, color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center) }
        }
        if (note != null) {
            Spacer(Modifier.height(6.dp))
            Text(note, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun CompareCard(faith: Boolean, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier.fillMaxWidth(), glow = HarmonyRingFaith) {
        Text("Four apps, or one that works together", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        WebStore.SEPARATE_APPS.forEach { (what, price) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(what, color = TextMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(money(price) + "/yr", color = TextMuted, fontSize = 14.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text("Together", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(money(WebStore.SEPARATE_APPS_TOTAL) + "/yr", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text("HolySteps Complete", color = HarmonyAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(WebStore.complete(WebStore.Term.YEAR).priceText + "/yr", color = HarmonyAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (faith) "And separate apps don't talk to each other. Here one walk counts for your prayer life, your body and your goals, and your devotional, walk and rest follow your day."
            else "And separate apps don't talk to each other. Here one walk counts for your calm, your body and your goals, and your sessions, walk and rest follow your day.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
        )
        Spacer(Modifier.height(4.dp))
        Text("Published US yearly prices of the best-known apps, December 2026.", color = TextMuted, fontSize = 12.sp)
    }
}

@Composable
private fun Notice(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(text, color = Color(0xFFFCD34D), fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 17.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp))
}

private fun canBuy(acct: WebStore.Account, ends: com.holysteps.app.data.PlanEnds, item: WebStore.Item, now: Long, appState: AppState): Boolean =
    !appState.webCheckoutBusy && WebStore.itemNote(acct, ends, item, now) !is WebStore.ItemNote.HasLifetime

private fun buyLabel(item: WebStore.Item, appState: AppState, gift: Boolean): String = when {
    // The Play build opens no checkout (no Google fee): the button says where to buy, and tapping it explains how.
    com.holysteps.app.data.WebPayments.playNamesSiteOnly -> "${item.priceText} on our website"
    appState.webCheckoutBusy -> "Opening checkout…"
    gift -> "Buy as a gift · ${item.priceText}"
    else -> "Buy ${item.name.substringBefore(" ·")} · ${item.priceText}"
}

/** The button for a higher/extra plan when the person already has one: an upgrade, not a first purchase. */
private fun upgradeLabel(item: WebStore.Item, appState: AppState, toComplete: Boolean = false): String {
    val head = if (toComplete) "Upgrade to Complete" else "Upgrade"
    return when {
        com.holysteps.app.data.WebPayments.playNamesSiteOnly -> "$head · ${item.priceText} on our website"
        appState.webCheckoutBusy -> "Opening checkout…"
        else -> "$head · ${item.priceText}"
    }
}

internal fun buyLine(acct: WebStore.Account, ends: com.holysteps.app.data.PlanEnds, item: WebStore.Item, now: Long): String {
    // A bundle can overlap a permanent grant. Adding a term to that sentinel gives a
    // fictitious date (or overflows Long), even though the other areas are still for sale.
    if (item.plans.any { PlanPresentation.noEnd(ends[it]) }) {
        val covered = item.plans.all { PlanPresentation.noEnd(ends[it]) }
        val terms = "${item.term.label} · Renews until you cancel."
        // Choose 2 can still have a purchase button even if both selections are already covered.
        return when {
            !covered -> terms
            item.isChoice -> PlanPresentation.NO_END + "\n" + terms
            else -> PlanPresentation.NO_END
        }
    }
    return when (val n = WebStore.itemNote(acct, ends, item, now)) {
        is WebStore.ItemNote.HasLifetime -> PlanPresentation.NO_END
        is WebStore.ItemNote.RunsUntil ->
            if (n.stacked) "Your current time is kept — this runs until ${longDate(n.end)}."
            else if (item.term == WebStore.Term.TWO_YEARS) "Charged ${item.priceText} today. Renews on ${longDate(n.end)} until you cancel. It switches on here as soon as you pay."
            else "Charged ${item.priceText} today. Renews on ${longDate(n.end)}, then every ${if (item.term.days >= 365) "year" else "month"} at ${item.priceText}, until you cancel. It switches on here as soon as you pay."
    }
}

/** Play Billing: the button on a plan card, with Play's price in the buyer's currency. */
internal fun playLabel(price: String, ownsAny: Boolean, toComplete: Boolean = false): String = when {
    toComplete && ownsAny -> "Upgrade to Complete · $price"
    ownsAny -> "Add · $price"
    else -> "Subscribe · $price"
}

/** Play Billing: the line under a plan's button. */
private fun playNote(item: WebStore.Item): String =
    "Billed by Google Play in your currency. Renews every ${if (item.term.days >= 365) "year" else "month"} until you cancel in Google Play. It switches on here as soon as Google confirms it."

/** "Save NN%": a year at the yearly price against 12 months at the monthly price, both the live prices. */
internal fun savePercent(monthly: WebStore.Item, yearly: WebStore.Item): Int? {
    val twelve = monthly.priceUsd * 12
    if (twelve <= 0.0 || yearly.priceUsd <= 0.0 || yearly.priceUsd >= twelve) return null
    return Math.floor((1.0 - yearly.priceUsd / twelve) * 100).toInt()
}
