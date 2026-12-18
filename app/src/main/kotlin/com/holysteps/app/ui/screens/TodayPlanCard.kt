package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import java.time.LocalDate

/**
 * Where each step of the Today card opens, as plain routes (pure, so TodayCardRoutesTest checks them): only screens the
 * app already has. Nothing here opens a checkout.
 */
internal object TodayCardRoutes {
    /** The Bible reader at [reference] ("John 3:16", "Psalm 23:1"), or the Faith tab when it can't be read as one. */
    fun verse(reference: String): String =
        TeenHome.place(reference)?.let { "bible?book=${encode(it.book)}&ch=${it.ch}" } ?: "faith"

    /** A reading in progress: the first chapter of that day of the year's reading, or the devotional. */
    fun reading(r: TodayPlan.Reading): String {
        if (r.kind == "devotional") return "devotional"
        val plan = ReadingPlans.byId(TodayInputs.YEAR_PLAN_ID) ?: return "faith"
        val day = (r.nextDay.coerceAtLeast(1) - 1) % plan.days + 1
        return ReadingPlans.readings(plan, day).firstOrNull()?.let { "bible?book=${encode(it.book)}&ch=${it.ch}" } ?: "faith"
    }

    /** The existing start-a-walk screen, with today's minutes and pace as its target. */
    fun walk(minutes: Int, pace: String): String = "walk_live?mins=$minutes&pace=$pace"

    /** The screen a matched care tip belongs to; a general tip opens nothing. In Teen Mode the cycle is "My Cycle". */
    fun care(matched: String, teen: Boolean): String? = when (matched) {
        "cycle" -> if (teen) "teen_cycle" else "cycle"
        "sleep" -> "sleep"
        else -> null
    }

    /** The listening screen for the Word step: the same passage in the reader (which reads aloud), or the audio library in Wellness mode. */
    fun audio(faith: Boolean, wordRoute: String?): String = if (faith) (wordRoute ?: "faith") else "audio"

    /** Which paywall reason names the plan of the line after a free week (the existing plans screen does the rest). */
    fun paywallReason(plan: String): PaywallReason = when (plan) {
        TodayPlan.FITNESS -> PaywallReason.ADAPTIVE_COACH
        TodayPlan.FAITH -> PaywallReason.BIBLE_AUDIO
        TodayPlan.CYCLE -> PaywallReason.CYCLE_INSIGHTS
        else -> PaywallReason.GENERIC
    }

    // Book names are letters, digits and spaces only ("1 Corinthians", "Song of Solomon").
    private fun encode(book: String): String = book.trim().replace(" ", "%20")
}

/** Counted once a day per app run, so reopening Home doesn't count the card again and again. In memory only. */
private object TodayCardSeen {
    @Volatile var opened: String = ""
    @Volatile var upsell: String = ""
}

/**
 * The Today card at the top of Home: Word (Thought in Wellness mode), Walk and Care, each with its tick, then "Day
 * complete" and the streak. "Today" is a plain heading. Everything comes from [TodayPlan.buildToday] and what is already
 * on this phone. The walk is a suggestion the person can change; there is no score. Not shown in a Kids Profile. In
 * Teen Mode there is no plans line, and no "in a row" count (Teen Mode never counts days in a row).
 */
@Composable
fun TodayPlanCard(state: AppState, onNavigate: (String) -> Unit, onSeePlans: (PaywallReason) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    // The card follows the local day: after midnight it is a new day with fresh ticks.
    val today by produceState(todayString()) { while (true) { kotlinx.coroutines.delay(60_000); value = todayString() } }
    val teen = TeenMode.isTeen
    val faith = state.user.contentMode.isFaith
    val teenPhase = remember(today, teen) {
        if (!teen || state.user.gender == UserGender.MALE) null
        else runCatching { TodayInputs.teenPhase(TeenLocal.periodStarts(ctx), TeenLocal.notYet(ctx), TeenLocal.hormonal(ctx), LocalDate.parse(today)) }.getOrNull()
    }
    val devotionalDays = activeDevotionalPlan(state.activeDevotionalPlanId, state.user.gender).days.size
    val input = state.todayInput(today = today, teen = teen, teenPhase = teenPhase, devotionalDays = devotionalDays)
    val plan = TodayPlan.buildToday(input) ?: return

    var days by remember(today) { mutableStateOf(TodayStore.days(ctx)) }
    val day = days[today] ?: TodayProgress.Day()
    fun tick(step: TodayProgress.Step) { days = TodayStore.tick(ctx, today, step) }
    fun toggle(step: TodayProgress.Step) { days = if (day.done(step)) TodayStore.untick(ctx, today, step) else TodayStore.tick(ctx, today, step) }

    LaunchedEffect(today) {
        if (TodayCardSeen.opened != today) { TodayCardSeen.opened = today; FeatureUse.count(TodayPlan.EV_OPEN) }
    }
    // The walk ticks itself once today's recorded walking reaches today's minutes (the person's own, if they changed them).
    val minutes = TodayPlan.walkMinutesFor(plan.walk.minutes, day.walkMinutes)
    val walked = state.todayWalkedMinutesOrZero(today)
    LaunchedEffect(today, walked, minutes) {
        if (!day.walkDone && TodayProgress.walkReached(walked, minutes)) tick(TodayProgress.Step.WALK)
    }
    // A reading marked read anywhere in the app counts as opened here.
    val reading = input.readingInProgress
    val readElsewhere = plan.word.kind == "reading" && ((reading?.kind == "plan" && state.bibleReadToday) || (reading?.kind == "devotional" && state.devotionalReadToday))
    LaunchedEffect(today, readElsewhere) { if (readElsewhere && !day.wordDone) tick(TodayProgress.Step.WORD) }

    val wordRoute: String? = when (plan.word.kind) {
        "verse" -> TodayCardRoutes.verse(state.dailyVerse.reference)
        "reading" -> reading?.let { TodayCardRoutes.reading(it) }
        else -> null
    }
    val streak = TodayProgress.streak(days, today)

    GlassCard(modifier = modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(), warm = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(TodayContent.TITLE, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Text(if (day.complete) TodayContent.DAY_COMPLETE else TodayContent.progressLine(day.doneCount),
                color = if (day.complete) GreenPrimary else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        // Teen Mode never shows days "in a row" (TeenHome.streakText): the count is left out there.
        if (streak > 0 && !teen) Text(TodayContent.streakLine(streak), color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))

        // 1. Word, or Thought in Wellness mode (no faith wording there at all).
        TodayStepRow(
            label = TodayContent.wordLabel(faith),
            line = when (plan.word.kind) {
                "thought" -> TodayContent.thought(plan.word.refId)
                "reading" -> reading?.let { TodayContent.readingLine(it.kind, it.nextDay) } ?: TodayContent.VERSE_LINE
                else -> TodayContent.VERSE_LINE
            },
            note = if (plan.word.kind == "verse") state.dailyVerse.reference else null,
            done = day.wordDone,
            onOpen = { tick(TodayProgress.Step.WORD); wordRoute?.let(onNavigate) },
            onTick = { toggle(TodayProgress.Step.WORD) },
        ) {
            val action = when (plan.word.audio) { "full" -> TodayContent.LISTEN; "sample" -> TodayContent.SUNDAY_SAMPLE; else -> null }
            if (action != null) Box(
                Modifier.clip(RoundedCornerShape(50)).border(1.dp, HarmonyGoldEdge.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .clickable(role = Role.Button) { tick(TodayProgress.Step.WORD); onNavigate(TodayCardRoutes.audio(faith, wordRoute)) }
                    .heightIn(min = 40.dp).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text(action, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        }
        TodayDivider()
        // 2. Walk: "Suggested: N min", which the person can change for today (5 to 60). The existing start-a-walk
        //    screen opens with those minutes as its target. No score, and why a day is easy is never shown.
        TodayStepRow(
            label = TodayContent.WALK,
            line = TodayContent.walkLine(plan.walk.minutes, day.walkMinutes),
            note = TodayContent.paceLine(plan.walk.pace),
            done = day.walkDone,
            onOpen = { onNavigate(TodayCardRoutes.walk(minutes, plan.walk.pace)) },
            onTick = { toggle(TodayProgress.Step.WALK) },
        ) {
            TodayRoundButton(Icons.Filled.Remove, TodayContent.FEWER_MINUTES, enabled = minutes > TodayPlan.MIN_CHOSEN_MINUTES) {
                days = TodayStore.setWalkMinutes(ctx, today, TodayPlan.adjustMinutes(minutes, -1))
            }
            Spacer(Modifier.width(4.dp))
            TodayRoundButton(Icons.Filled.Add, TodayContent.MORE_MINUTES, enabled = minutes < TodayPlan.MAX_CHOSEN_MINUTES) {
                days = TodayStore.setWalkMinutes(ctx, today, TodayPlan.adjustMinutes(minutes, +1))
            }
        }
        TodayDivider()
        // 3. Care: a general wellness tip, ticked by hand, always with the plain note under it.
        val careRoute = TodayCardRoutes.care(plan.care.matched, teen)
        TodayStepRow(
            label = TodayContent.CARE,
            line = TodayContent.tip(plan.care.tipId),
            note = null,
            done = day.careDone,
            onOpen = { if (careRoute != null) onNavigate(careRoute) else toggle(TodayProgress.Step.CARE) },
            onTick = { toggle(TodayProgress.Step.CARE) },
        )
        Text(TodayContent.CARE_NOTE, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(start = 54.dp, top = 2.dp))

        // After a free week has ended: one plain line. No price and no link; the tap opens the app's own plans screen.
        val upsell = plan.upsell
        val upsellLine = upsell?.let { TodayContent.upsellLine(it.lineId) }
        if (upsell != null && upsellLine != null) {
            LaunchedEffect(today, upsell.lineId) {
                if (TodayCardSeen.upsell != today) { TodayCardSeen.upsell = today; FeatureUse.count(TodayPlan.EV_UPSELL_SHOWN) }
            }
            TodayDivider()
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    // The count is the fixed id alone: which plan the line names is never counted.
                    .clickable(role = Role.Button) { FeatureUse.count(TodayPlan.EV_UPSELL_TAP); onSeePlans(TodayCardRoutes.paywallReason(upsell.plan)) }
                    .heightIn(min = 48.dp).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(upsellLine, color = TextSecondary, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Text(TodayContent.SEE_PLANS, color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TodayDivider() {
    Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(1.dp).background(NeutralOverlay(0.08f)))
}

@Composable
private fun TodayRoundButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).border(1.dp, NeutralOverlay(if (enabled) 0.28f else 0.10f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = tr(label), tint = if (enabled) TextPrimary else TextSubtle, modifier = Modifier.size(18.dp)) }
}

/** One step: its tick, its name, what today's is, and what goes at the end of the row (listening, or the minutes buttons). */
@Composable
private fun TodayStepRow(
    label: String, line: String, note: String?, done: Boolean,
    onOpen: () -> Unit, onTick: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val markDone = tr(TodayContent.MARK_DONE); val isDone = tr(TodayContent.DONE)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Checkbox, onClickLabel = if (done) isDone else markDone, onClick = onTick),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(26.dp).clip(CircleShape)
                    .background(if (done) GreenPrimary else NeutralOverlay(0.06f))
                    .border(1.5.dp, if (done) GreenPrimary else NeutralOverlay(0.28f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Filled.Check, contentDescription = isDone, tint = HarmonyOnGold, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onOpen).padding(vertical = 6.dp)) {
            Text(label, color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text(line, color = TextPrimary, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
            if (note != null) Text(note, color = TextMuted, fontSize = 11.5.sp, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}
