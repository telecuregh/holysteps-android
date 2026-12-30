package com.holysteps.app.ui.screens

import com.holysteps.app.data.lockLabel
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.Feature
import com.holysteps.app.data.canUse
import com.holysteps.app.data.PaywallReason
import com.holysteps.app.data.MEMORY_VERSES
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.FaithTradition
import com.holysteps.app.data.CATHOLIC_SAINTS
import com.holysteps.app.data.ORTHODOX_SAINTS
import com.holysteps.app.data.saintOfTheDay
import com.holysteps.app.data.rosaryMysteryForToday
import com.holysteps.app.data.HAIL_MARY
import com.holysteps.app.data.JESUS_PRAYER
import com.holysteps.app.data.TRISAGION
import com.holysteps.app.data.ACTS_PRAYER_STEPS
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*

@Composable
fun FaithScreen(
    viewModel: AppViewModel,
    state: AppState,
    onNavigateToChat: () -> Unit = {},
    onNavigateToDevotional: () -> Unit = {},
    onNavigateToAudio: () -> Unit = {},
    onNavigateToJournal: () -> Unit = {},
    onNavigate: (String) -> Unit = {}
) {
    val scrollState = rememberScrollState()
    var imageCard by remember { mutableStateOf<com.holysteps.app.ui.VerseCard?>(null) }
    imageCard?.let { c -> com.holysteps.app.ui.VerseImageDialog(c, onDismiss = { imageCard = null }) }
    val prayerDone = state.prayerDone
    val bibleRead  = state.bibleReadToday
    // Teen Mode (teen-13plus.md §4A): adult entries aren't listed at all (not shown and then redirected); the teen
    // items take their place. [ok] is false for a route Teen Mode hides.
    val teen = com.holysteps.app.data.TeenMode.isTeen
    fun ok(route: String) = !teen || !com.holysteps.app.data.TeenProfile.blocks(route)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(scrollState)
    ) {
        var tab by rememberSaveable { mutableIntStateOf(1) }
        if (state.signatureLook && state.user.contentMode.isFaith) {
            SignatureHeader(com.holysteps.app.R.drawable.prem_bible, "Faith",
                state.dailyVerse.text, onNavigate, "Pray & Listen", caption=state.dailyVerse.reference) { tab = 2 }
            Box(Modifier.padding(horizontal = 20.dp)) {
                FaithStatsPill(state.prayerStreakDays, (state.bibleReadingDay - 1).coerceAtLeast(0))
            }
        } else {
            com.holysteps.app.ui.components.ScreenPhoto(if (state.user.contentMode.isFaith) com.holysteps.app.R.drawable.screen_faith else com.holysteps.app.R.drawable.screen_calm)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 44.dp, start = 20.dp, end = 20.dp, bottom = 14.dp)
            ) {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HarmonyIconBadge(icon = Icons.Outlined.VolunteerActivism, tint = HarmonyRingFaith, size = 30.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("FAITH WORKSPACE", color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.6.sp)
                        }
                        // Same search button as Home: opens the app-wide feature search.
                        com.holysteps.app.ui.components.HeaderSearchButton(onClick = { onNavigate("search") })
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Scripture & Study", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal)
                    HarmonyItalicAccent(
                        text = "Read, pray, listen and grow in one place",
                        fontSize = 17,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start
                    )

                    Spacer(Modifier.height(12.dp))

                    FaithStatsPill(state.prayerStreakDays, (state.bibleReadingDay - 1).coerceAtLeast(0))
                }
            }

            Spacer(Modifier.height(4.dp))
        }
        // Four tabs, each with at most four sections; the rest sits behind "See all" and "More for today".
        SubTabs(listOf("Today", "Bible", "Pray & Listen", if (teen) "For teens" else "Together"), tab.coerceIn(0, 3), { tab = it })
        LaunchedEffect(tab) { scrollState.scrollTo(0) }
        Spacer(Modifier.height(16.dp))

        val answered = state.prayerRequests.count { it.answered }
        val canMap = state.user.canUse(Feature.PRAYER_WALK_MAP)
        when (tab.coerceIn(0, 3)) {
        0 -> {
            // 1. Today's step. The faith tools this person really uses (3+ days), as small icons; nothing until something is learned.
            FaithYourTools(state, onNavigate)
            TodayStepCard(viewModel, state, onPray = { onNavigate(com.holysteps.app.data.TODAY_GRACE_ROUTE) }, onShareStreak = { days ->
                imageCard = com.holysteps.app.ui.VerseCard(
                    if (state.user.contentMode.isFaith) "$days days in a row with God. One holy step at a time." else "$days days in a row. One step at a time.",
                    "HolySteps", "")
            })
            Spacer(Modifier.height(16.dp))
            // 2. Today's Scripture
            SectionHeader("Today's Scripture")
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    "\"${state.dailyVerse.text}\"",
                    color = TextPrimary,
                    fontSize = 16.sp,
                    lineHeight = 26.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("— ${state.dailyVerse.reference}", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (state.aiFeaturesOn && !teen) TextButton(onClick = onNavigateToChat, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                        Text("Ask Faith Chat →", color = GoldText, fontSize = 13.sp)
                    } else TextButton(
                        onClick = { imageCard = com.holysteps.app.ui.VerseCard(state.dailyVerse.text, state.dailyVerse.reference, "") },
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Text("Share as image", color = GoldText, fontSize = 13.sp)
                    }
                }
                if (state.aiFeaturesOn && !teen) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = { imageCard = com.holysteps.app.ui.VerseCard(state.dailyVerse.text, state.dailyVerse.reference, "") },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    ) {
                        Text("Share as image", color = TextMuted, fontSize = 12.sp)
                    }
                }
            }

            // 3. This week's sermon
            Spacer(Modifier.height(16.dp))
            WeeklySermonCard(onNavigate, paid = state.user.canUse(com.holysteps.app.data.Feature.SANCTUARY_FULL), more = false, teen = teen)
            Spacer(Modifier.height(16.dp))

            // 4. Your daily rhythm: the year's reading, then the prayer log, streak, friends and quiz behind one entry.
            SectionHeader("Your daily rhythm")
            // BIBLE_DAY is the next day to read, so once today's is done the card keeps showing today's day.
            val yearPlan = com.holysteps.app.data.ReadingPlans.byId("bible_365")!!
            val shownDay = ((if (bibleRead) state.bibleReadingDay - 1 else state.bibleReadingDay).coerceAtLeast(1) - 1) % yearPlan.days + 1
            val todaysReading = com.holysteps.app.data.ReadingPlans.readings(yearPlan, shownDay)
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).clickable {
                        todaysReading.firstOrNull()?.let { c -> onNavigate("bible?book=${android.net.Uri.encode(c.book)}&ch=${c.ch}") }
                    }) {
                        Text(if (bibleRead) "Day $shownDay · done today" else "Day $shownDay", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(com.holysteps.app.data.ReadingPlans.label(todaysReading), color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Whole Bible in a year • ${todaysReading.size} ${if (todaysReading.size == 1) "chapter" else "chapters"} · tap to read", color = TextMuted, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (bibleRead) HarmonyGoldButton else BgSurface)
                            .border(1.dp, if (bibleRead) Color.Transparent else HarmonyGoldEdge.copy(alpha = 0.35f), CircleShape)
                            .clickable(onClickLabel = if (bibleRead) "Undo" else "Mark read") { viewModel.toggleBibleReading() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (bibleRead) {
                            Icon(Icons.Default.Check, contentDescription = "Completed", tint = HarmonyOnGold, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Outlined.MenuBook, contentDescription = "Mark read", tint = HarmonyPeachItalic, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                ProgressBar(
                    progress = (shownDay.toFloat() / 365f),
                    color = HarmonyAccent,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text("$shownDay of 365 days", color = TextMuted, fontSize = 11.sp)
            }

            Spacer(Modifier.height(12.dp))
            var moreToday by rememberSaveable { mutableStateOf(false) }
            MoreEntry(
                title = if (moreToday) "Show less" else "More for today",
                sub = "Prayer log, prayer streak, friends and the Bible quiz",
                open = moreToday,
            ) { moreToday = !moreToday }
            if (moreToday) {
                Spacer(Modifier.height(12.dp))
                val prayers = listOf(
                    "Morning Prayer" to "Start the day with God",
                    "Gratitude" to "Thank God for 3 things",
                    "Intercession" to "Pray for others",
                    "Evening Prayer" to "Close the day with reflection"
                )
                Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    prayers.withIndex().chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { (i, p) ->
                                val done = prayerDone[i]
                                GlassCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable(onClickLabel = if (done) "Undo" else "Mark as prayed") { viewModel.completePrayerItem(i) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        HarmonyIconBadge(
                                            icon = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.VolunteerActivism,
                                            tint = if (done) HarmonyRingBody else HarmonyRingFaith,
                                            size = 32.dp
                                        )
                                        if (done) {
                                            Text("Done", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(p.first, color = if (done) GoldText else TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Spacer(Modifier.height(2.dp))
                                    Text(p.second, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val dayLabel = java.text.SimpleDateFormat("EEEEE", java.util.Locale.getDefault())
                        (6 downTo 0).forEach { ago ->
                            val key = com.holysteps.app.data.daysAgoString(ago)
                            val filled = key in state.activeDays
                            val cal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -ago) }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (filled) HarmonyGoldButton.copy(alpha = 0.25f) else NeutralOverlay(0.05f))
                                        .border(
                                            1.dp,
                                            if (ago == 0) HarmonyPeachItalic else if (filled) HarmonyGoldEdge.copy(alpha = 0.45f) else NeutralOverlay(0.10f),
                                            RoundedCornerShape(10.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (filled) Icon(Icons.Default.Check, contentDescription = null, tint = GoldText, modifier = Modifier.size(16.dp))
                                    else Text("○", fontSize = 14.sp, color = TextMuted)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(if (ago == 0) "Today" else dayLabel.format(cal.time), color = TextMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    // No paid streak repair for teens: missed days are covered by grace days.
                    if (!teen) Spacer(Modifier.height(12.dp))
                    if (!teen) Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NeutralOverlay(0.04f))
                            .clickable { viewModel.showStreakShieldStore() }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = GoldText, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${state.streakShieldBalance} Streak Shield${if (state.streakShieldBalance == 1) "" else "s"} · protects your streak if you miss a day",
                            color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f)
                        )
                        Text("Get more", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Friend streaks are a contact feature: not in Teen Mode.
                if (!teen) {
                    Spacer(Modifier.height(12.dp))
                    FriendStreakCard(viewModel, state)
                }
                if (state.user.contentMode.isFaith) {
                    Spacer(Modifier.height(12.dp))
                    BibleQuizCard(state) { onNavigate("bible_quiz") }
                }
            }
        }
        1 -> {
            ToolSection("Read", listOfNotNull(
                ToolItem(Icons.Default.MenuBook, HarmonyPeachItalic, "Read the Bible", "${com.holysteps.app.data.Bible.KNOWN.size} translations in ${com.holysteps.app.data.Bible.languages(com.holysteps.app.data.Bible.KNOWN).size} languages · works offline", null) { onNavigate("bible") },
                ToolItem(Icons.Default.MenuBook, HarmonyRingFaith, "Devotional Plans",
                    if (state.activeDevotionalPlanId != null) if (state.devotionalReadToday) "Day ${(state.devotionalDay - 1).coerceAtLeast(1)} · done today"
                        else if (devotionalPlanFinished(state.devotionalDay, activeDevotionalPlan(state.activeDevotionalPlanId, state.user.gender).days.size)) "🎉 Plan complete!"
                        else "Day ${state.devotionalDay} · continue" else "21 and 30-day plans",
                    if (state.devotionalReadToday) "✓" else null, locked = if (state.activeDevotionalPlanId == null && !state.user.canUse(Feature.DEVOTIONAL_PLANS)) Feature.DEVOTIONAL_PLANS.lockLabel() else null, lockedFor = Feature.DEVOTIONAL_PLANS, onClick = onNavigateToDevotional),
                ToolItem(Icons.Default.MenuBook, HarmonyRingBody, "Walk through the Bible", bibleWalkSubtitle(viewModel.bibleWalkProgress(state), state.user.distanceUnit), "Free") { onNavigate("bible_walk") },
                ToolItem(Icons.Default.Psychology, HarmonyPeachItalic, "Verse Memory", if (state.memorizedVerses.isEmpty()) "Hide one verse in your heart this week" else "${state.memorizedVerses.size} of ${MEMORY_VERSES.size} mastered", null) { onNavigate("verses") },
                // Same list as the iPhone's Bible section.
                ToolItem(Icons.Default.EditNote, HarmonyRingBody, "Highlights and notes", "Every verse you marked, in one place") { onNavigate("bible_highlights") },
                ToolItem(Icons.Default.School, HarmonyPeachItalic, "Bible studies", "61 studies read by Grace, with questions and a prayer", null) { onNavigate("bible_studies") },
                // Teen Mode: Grace for Teens and the teen sermon topics instead of the adult hard-days stories.
                if (teen) ToolItem(Icons.Default.AutoStories, HarmonyRingFaith, "Grace for Teens", "30 short devotionals read by Grace", null) { onNavigate("teen_pack/${com.holysteps.app.data.TeenContent.Packs.GRACE}") } else null,
                if (teen) ToolItem(Icons.Default.School, HarmonyPeachItalic, "Teen sermon topics", "Identity, friends, school, anxiety and more", null) { onNavigate("teen_pack/${com.holysteps.app.data.TeenContent.Packs.SERMONS}") } else null,
                if (ok("bible_hard_days")) ToolItem(Icons.Default.AutoStories, HarmonyPeachItalic, "Bible stories for hard days", "Grace reads Scripture stories about anxiety, grief, burnout and more") { onNavigate("bible_hard_days") } else null,
                // Kept apart from the 66 books: 1 Enoch and the Apocrypha, each with a note on who reads it as scripture.
                ToolItem(Icons.Default.AutoStories, HarmonyRingFaith, "Other ancient writings", "1 Enoch and the Deuterocanonical books, kept apart from the Bible", null) { onNavigate("ancient") },
            ))
            Spacer(Modifier.height(12.dp))
            ProgramsEntryCard(state, onNavigate)
            Spacer(Modifier.height(16.dp))
            ToolSection("Reflect", listOfNotNull(
                ToolItem(Icons.Default.Book, HarmonyRingBody, "Faith Journal", if (state.journalEntries.isEmpty()) "Write your first entry today" else "${state.journalEntries.size} ${if (state.journalEntries.size == 1) "entry" else "entries"}", null, onNavigateToJournal),
                ToolItem(Icons.Default.EditNote, HarmonyRingFaith, "Sermon notes", "Private notes, kept on this phone", null) { onNavigate("sermon_notes") },
                if (state.aiFeaturesOn && !teen) ToolItem(Icons.Default.Forum, HarmonyPeachItalic, "Faith Chat",
                    "Ask anything about faith", null,
                    // Chat comes with a plan: locked, with the usual upgrade prompt, on the free app.
                    locked = if (state.user.canUse(Feature.AI_UNLIMITED)) null else Feature.AI_UNLIMITED.lockLabel(), lockedFor = Feature.AI_UNLIMITED,
                    onClick = onNavigateToChat) else null
            ))
            Spacer(Modifier.height(16.dp))
        }
        2 -> {
            // Pray, listen and the mind tools in one tab: four sections.
            Spacer(Modifier.height(4.dp))
            PrayerGardenCard(state) { onNavigate("prayer_garden") }
            Spacer(Modifier.height(12.dp))
            // Same as the iPhone's Pray tab: how you feel after you pray, and how prayer days compare.
            SpiritStressCard(viewModel, state)
            Spacer(Modifier.height(16.dp))
            ToolSection("Ways to pray", listOfNotNull(
                if (state.user.faithTradition != FaithTradition.NON_DENOMINATIONAL)
                    ToolItem(Icons.Default.Church, HarmonyPeachItalic, "Your practice: ${state.user.faithTradition.label}",
                        "Today's prayers for the way you pray", null) { onNavigate("tradition_practice") } else null,
                ToolItem(Icons.Default.VolunteerActivism, HarmonyRingFaith, "Pray about…", "Sickness, a job, grief: words and verses to pray, for you or someone", null) { onNavigate("pray_about") },
                ToolItem(Icons.Default.Checklist, HarmonyPeachItalic, "Prayer List", "${state.prayerRequests.size - answered} praying · $answered answered") { onNavigate("prayer_list") },
                ToolItem(Icons.Default.DirectionsWalk, HarmonyRingBody, "Prayer Walk", if (state.prayerWalksCompleted > 0) "Pray as you walk · ${state.prayerWalksCompleted} done" else "Pray as you walk", null) { onNavigate("prayer_walk") },
                ToolItem(Icons.Default.Map, HarmonyRingFaith, "Prayer Walk Map", "A prayer for each place you pass", null, locked = if (canMap) null else Feature.PRAYER_WALK_MAP.lockLabel(), lockedFor = Feature.PRAYER_WALK_MAP) {
                    onNavigate("walk_live?venue=outdoor&prayer=1")
                },
                if (ok("fasting")) ToolItem(Icons.Default.Restaurant, HarmonyRingMind, "Fasting", "Set a fast and pray through it") { onNavigate("fasting") }
                // Teen Mode: faith fasts for teens (a phone or media fast with prayer), never a food fast.
                else ToolItem(Icons.Default.Restaurant, HarmonyRingMind, "Faith fasts for teens", "A phone fast with a short prayer each day. Don't skip meals.") { onNavigate("teen_phone_fast") },
                ToolItem(Icons.Default.Alarm, HarmonyPeachItalic, "Wake-up alarm", "Wake to scripture and prayer") { onNavigate("wake_alarm") },
            ), visible = 6)
            Spacer(Modifier.height(10.dp))
            WeeklySermonCard(onNavigate, paid = state.user.canUse(com.holysteps.app.data.Feature.SANCTUARY_FULL), more = true, teen = teen)
            Spacer(Modifier.height(16.dp))
            ToolSection("Listen", listOfNotNull(
                ToolItem(Icons.Default.Headphones, HarmonyRingMind, "Audio Sanctuary", "Guided prayer and soundscapes", null, onNavigateToAudio),
                if (teen && com.holysteps.app.data.TeenContent.shows(com.holysteps.app.data.TeenContent.Packs.SLEEP)) ToolItem(Icons.Default.Bedtime, HarmonyRingMind, "Teen Sleep", "Wind-downs and bedtime stories read by Grace") { onNavigate("teen_pack/${com.holysteps.app.data.TeenContent.Packs.SLEEP}") } else null,
                ToolItem(Icons.Default.Bedtime, HarmonyRingMind, "Bible bedtime stories", "Stories and night prayers for sleep") { onNavigate("sleep") },
                ToolItem(Icons.Default.MusicNote, HarmonyPeachItalic, "Hymns", "Classic hymns like Amazing Grace, instrumental") { onNavigate("music_hymns") },
                ToolItem(Icons.Default.MusicNote, HarmonyPeachItalic, "Gospel songs", "Songs on Bible passages, and your own music") { onNavigate("music") }
            ))
            Spacer(Modifier.height(16.dp))
            // The mental health tools. Help is always first in this section.
            CrisisBox()
            ToolSection("Mind and calm", listOfNotNull(
                // Teen Mode: no scored adult scales or adult talks; Exam Week Calm and Made on Purpose instead.
                if (ok("men_mood")) ToolItem(Icons.Default.Psychology, HarmonyRingMind, "Mood check-in", "A private 1-minute check, kept on this phone") { onNavigate("men_mood") } else null,
                if (ok("mind_tracks")) ToolItem(Icons.Default.SelfImprovement, HarmonyPeachItalic, "Mind tracks", "Short daily tracks for what you're carrying") { onNavigate("mind_tracks") } else null,
                if (teen) ToolItem(Icons.Default.SelfImprovement, HarmonyPeachItalic, "Exam Week Calm", "Breathing, sleep, study breaks and prayer") { onNavigate("teen_pack/${com.holysteps.app.data.TeenContent.Packs.EXAM}") } else null,
                if (teen && com.holysteps.app.data.TeenContent.shows(com.holysteps.app.data.TeenContent.Packs.BODY_IMAGE)) ToolItem(Icons.Default.Favorite, HarmonyRingCycle, "Made on Purpose", "Body image, comparison and Psalm 139:14") { onNavigate("teen_pack/${com.holysteps.app.data.TeenContent.Packs.BODY_IMAGE}") } else null,
                if (teen) ToolItem(Icons.Default.Shield, HarmonyRingBody, "Freedom", "Private help with scrolling, gaming, vaping and more") { onNavigate("teen_freedom") } else null,
                if (!teen) ToolItem(Icons.Default.Shield, HarmonyRingBody, "Freedom", "Private help to break free") { onNavigate("freedom") } else null,
                ToolItem(Icons.Default.TouchApp, HarmonyRingMind, "Breath prayer", "Your phone breathes with you, eyes closed", null) { onNavigate("breath_prayer") },
                if (ok("calm_check")) ToolItem(Icons.Default.Favorite, HarmonyRingCycle, "Calm Check", "See your heart settle as you pray") { onNavigate("calm_check") } else null,
                ToolItem(Icons.Default.Air, HarmonyRingMind, "Breathing Pace", "Count your breaths, then slow them") { onNavigate("breath_pace") },
                ToolItem(Icons.Default.AutoStories, HarmonyPeachItalic, "True stories", "Real stories of coming through — and how it worked out") { onNavigate("true_stories") },
                ToolItem(Icons.Default.Headphones, HarmonyRingMind, "Anxious moments", "Guided audio to settle your heart", null, onNavigateToAudio),
                ToolItem(Icons.Default.Headphones, HarmonyRingFaith, "Spatial Sanctuary", "Rain, creek and chapel bell all around you", null) { onNavigate("spatial_sanctuary") }
            ), subtitle = "Check in, settle, and find help")
            Spacer(Modifier.height(16.dp))
        }
        else -> if (teen) {
            // Teen Mode, Phase 1 is solo: no community, friends, family relay or kids profiles. Teen items instead.
            ToolSection("For teens", listOf(
                ToolItem(Icons.Default.AutoStories, HarmonyRingFaith, "Grace for Teens", "30 short devotionals read by Grace") { onNavigate("teen_pack/${com.holysteps.app.data.TeenContent.Packs.GRACE}") },
                ToolItem(Icons.Default.DirectionsWalk, HarmonyRingBody, "Walk & Pray", "14 days: walk and pray for one thing each day") { onNavigate("teen_walk_pray") },
                ToolItem(Icons.Default.School, HarmonyPeachItalic, "School and sports seasons", "First week, finals, game day, tryouts") { onNavigate("teen_seasons") },
                ToolItem(Icons.Default.Groups, HarmonyRingMind, "Youth group code", "Your group's plan. Your leader never sees your name.") { onNavigate("teen_youth") },
            ), visible = 4)
        } else {
            // A church comes with Complete (or a seat on a church's plan). Without it the tile isn't shown, except for
            // someone who has had a church: theirs is kept, so the tile stays, locked, until a plan opens it again.
            val churchCtx = androidx.compose.ui.platform.LocalContext.current
            val canChurch = state.user.canUse(Feature.CHURCH)
            LaunchedEffect(canChurch) { if (canChurch) com.holysteps.app.data.ChurchMemory.markHad(churchCtx) }
            val churchTile = com.holysteps.app.data.ChurchMemory.tile(canChurch, remember(canChurch) { com.holysteps.app.data.ChurchMemory.had(churchCtx) })
            ToolSection("Community", listOfNotNull(
                when (churchTile) {
                    com.holysteps.app.data.ChurchMemory.Tile.OPEN -> ToolItem(Icons.Default.Church, HarmonyPeachItalic, "My church", "Follow the sermon: passages and outline") { onNavigate("church") }
                    com.holysteps.app.data.ChurchMemory.Tile.LOCKED -> ToolItem(Icons.Default.Church, HarmonyPeachItalic, "My church", com.holysteps.app.data.ChurchMemory.LOCKED_SUB,
                        null, locked = Feature.CHURCH.lockLabel(), lockedFor = Feature.CHURCH) { onNavigate("church") }
                    com.holysteps.app.data.ChurchMemory.Tile.HIDDEN -> null
                },
                ToolItem(Icons.Default.Favorite, HarmonyRingCycle, "Prayer Wall", "Testimonies, requests and today's question") { onNavigate("testimony_wall") },
                ToolItem(Icons.Default.Groups, HarmonyRingFaith, "Faith Leagues", "Weekly board with your group") { onNavigate("faith_leagues") },
                ToolItem(Icons.Default.FlashOn, HarmonyPeachItalic, "Scripture Duels", "Head-to-head verse recall") { onNavigate("duels") }
            ))
            Spacer(Modifier.height(10.dp))
            ToolSection("Family and friends", listOf(
                ToolItem(Icons.Default.Groups, HarmonyRingMind, "Read together", "A Bible plan with friends: see who has read today", "Free") { onNavigate("reading_together") },
                ToolItem(Icons.Default.LocalFireDepartment, HarmonyRingCycle, "Family Faith Relay", "Pass the baton daily",
                    null, locked = if (!state.user.canUse(Feature.FAMILY_RELAY)) Feature.FAMILY_RELAY.lockLabel() else null, lockedFor = Feature.FAMILY_RELAY) { onNavigate("family_relay") },
                ToolItem(Icons.Default.Groups, HarmonyRingBody, "Kids Profiles", "A safe space for each child", null) { onNavigate("kids") }
            ))
        }
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
internal fun TraditionPracticeCard(state: AppState) {
    when (state.user.faithTradition) {
        FaithTradition.CATHOLIC -> {
            val mystery = remember { rosaryMysteryForToday() }
            val saint = remember { saintOfTheDay(CATHOLIC_SAINTS) }
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text("Today's Rosary — ${mystery.name}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                mystery.meditations.forEachIndexed { i, m ->
                    Text("${i + 1}. $m", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 2.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text("\"$HAIL_MARY\"", color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp, fontStyle = FontStyle.Italic)
                Spacer(Modifier.height(12.dp))
                SaintSpotlight(saint.name, saint.title, saint.fact)
            }
        }
        FaithTradition.ORTHODOX -> {
            var taps by remember { mutableStateOf(0) }
            val saint = remember { saintOfTheDay(ORTHODOX_SAINTS) }
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text("The Jesus Prayer", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Text("\"$JESUS_PRAYER\"", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, fontStyle = FontStyle.Italic)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Repetitions today", color = TextMuted, fontSize = 11.sp)
                        Text("$taps", color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // A tap too many comes off (never below 0).
                        OutlinedButton(onClick = { if (taps > 0) taps-- }, enabled = taps > 0, modifier = Modifier.padding(end = 8.dp)) {
                            Text("−", fontSize = 16.sp, color = TextPrimary)
                        }
                        Button(onClick = { taps++ }, colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))) {
                            Text("Pray it again", fontSize = 13.sp, color = PremiumText)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("\"$TRISAGION\"", color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, fontStyle = FontStyle.Italic)
                Spacer(Modifier.height(12.dp))
                SaintSpotlight(saint.name, saint.title, saint.fact)
            }
        }
        FaithTradition.PROTESTANT -> {
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text("Today's ACTS Prayer", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text("Adoration · Confession · Thanksgiving · Supplication", color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                ACTS_PRAYER_STEPS.forEach { step ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(HarmonyGoldButton.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(step.letter, color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(step.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(step.prompt, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }
        }
        FaithTradition.NON_DENOMINATIONAL -> { }
    }
}

@Composable
private fun SaintSpotlight(name: String, title: String, fact: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(HarmonyGoldButton.copy(alpha = 0.12f))
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Column {
            Text("Saint Spotlight", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("$name · $title", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(fact, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
internal fun FeatureNavCard(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    onClick: () -> Unit
) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val r = if (harmony) 20.dp else 14.dp
    val edge = if (harmony) HarmonyGoldEdge.copy(alpha = 0.26f) else iconColor.copy(alpha = 0.2f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(r))
            .background(BgSurface)
            .border(1.dp, edge, RoundedCornerShape(r))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (harmony) {
            HarmonyIconBadge(icon = icon, tint = iconColor, size = 40.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(iconColor.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }

        Box(
            modifier = Modifier
                .background(if (harmony) Color.White.copy(alpha = 0.08f) else badgeColor.copy(alpha = 0.15f), CircleShape)
                .border(1.dp, if (harmony) HarmonyGoldEdge.copy(alpha = 0.30f) else badgeColor.copy(alpha = 0.4f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(badge, color = if (harmony) HarmonyPeachItalic else badgeColor.readable(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun StreakBadge(emoji: String, label: String, count: Int, color: Color) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val r = if (harmony) 16.dp else 10.dp
    val edge = if (harmony) HarmonyGoldEdge.copy(alpha = 0.28f) else color.copy(alpha = 0.3f)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(r))
            .background(if (harmony) BgSurface else color.copy(alpha = 0.1f))
            .border(1.dp, edge, RoundedCornerShape(r))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 18.sp)
        Text("$count", color = if (harmony) HarmonyPeachItalic else color.readable(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Text(label, color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
internal fun PrayerItem(title: String, subtitle: String, done: Boolean, onClick: () -> Unit) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (done) HarmonyRingBody.copy(alpha = 0.12f) else BgSurface)
            .border(1.dp, if (done) HarmonyRingBody.copy(alpha = 0.45f) else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, color = if (done) GreenText else TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = TextMuted, fontSize = 12.sp)
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(if (done) (if (harmony) HarmonyGoldButton else accentFill(PurplePrimary)) else NeutralOverlay(0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(if (done) "✓" else "○", color = if (done) (if (harmony) HarmonyOnGold else Color.White) else TextMuted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun FastingCard(viewModel: AppViewModel, state: AppState) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.fastStartMs) {
        while (state.fastStartMs > 0L) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(30_000)
        }
    }
    LaunchedEffect(state.fastStartMs, now) { viewModel.closeForgottenFast() }
    val fasting = state.fastStartMs > 0L && !com.holysteps.app.data.FastLogic.invalid(state.fastStartMs, now)
    val elapsedH = if (fasting) ((now - state.fastStartMs) / 3_600_000.0).coerceAtLeast(0.0) else 0.0
    val goal = state.fastGoalHours.coerceAtLeast(1)

    // The "fast complete" alarm needs notifications (and exact alarms to be on time).
    if (fasting) { com.holysteps.app.ui.components.ReminderPermissionBanner(needExact = true); Spacer(Modifier.height(8.dp)) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
        if (!fasting) {
            Text("Fast and pray", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text("\"When you fast… your Father, who sees what is done in secret, will reward you.\" — Matthew 6:17-18",
                color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            if (com.holysteps.app.data.WebStakes.adult(state.user.birthYear)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(12 to "12h", 16 to "16h", 24 to "24h").forEach { (h, label) ->
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(HarmonyGoldButton.copy(alpha = 0.16f))
                            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .clickable { viewModel.startFast(h) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text("fast", color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }
            } else {
                Text("Food-fast timers are for adults 18 and older. Choose a non-food fast instead—pause social media, entertainment, or another habit and use the time for prayer. Add your birth year in Profile if you're an adult.",
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
            if (state.fastsCompleted > 0) {
                Spacer(Modifier.height(8.dp))
                Text("${state.fastsCompleted} fasts completed", color = GoldText, fontSize = 12.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text("Do not start a food fast if you are under 18, pregnant, nursing, have diabetes, take medicine that needs food, or have a history of disordered eating. Choose a non-food fast or talk with a qualified clinician first.",
                color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatRing(progress = (elapsedH / goal).toFloat(), size = 76.dp, color = HarmonyPeachItalic,
                    value = "%.1fh".format(elapsedH), label = "of ${goal}h", strokeWidth = 8f)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (elapsedH >= goal) "Goal reached!" else "Fasting in progress", color = TextPrimary,
                        fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(
                        if (elapsedH >= goal) "Break your fast gently and give thanks."
                        else if (state.user.contentMode.isFaith) "When hunger comes, turn it into prayer. %.1f hours to go.".format(goal - elapsedH)
                        else "%.1f hours to go. Drink water, and stop if you feel unwell.".format(goal - elapsedH),
                        color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            var confirmEnd by remember { mutableStateOf(false) }
            if (confirmEnd) AlertDialog(
                onDismissRequest = { confirmEnd = false },
                containerColor = SolidSurface,
                title = { Text("End your fast early?", color = TextPrimary) },
                text = { Text("You're %.1f hours in. Ending now won't count as a completed fast.".format(elapsedH), color = TextMuted) },
                confirmButton = { TextButton(onClick = { confirmEnd = false; viewModel.endFast() }) { Text("End fast", color = GoldText) } },
                dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep going", color = TextMuted) } }
            )
            Button(
                onClick = { if (elapsedH >= goal) viewModel.endFast() else confirmEnd = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (elapsedH >= goal) HarmonyGoldButton else NeutralOverlay(0.25f))
            ) {
                Text(
                    if (elapsedH >= goal) "Complete fast" else "End fast early",
                    color = if (elapsedH >= goal) HarmonyOnGold else TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun WeeklySermonCard(onNavigate: (String) -> Unit, paid: Boolean, more: Boolean = true, teen: Boolean = false) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Teen Mode: a week whose sermon Teen Mode hides shows the teen sermon topics instead of a card that redirects.
    if (teen) {
        val week = remember(paid) { com.holysteps.app.data.SermonWeek.current(ctx, com.holysteps.app.data.todayEpochDay(), paid) }
        if (com.holysteps.app.data.TeenProfile.blocks("sanctuary/${week.id}")) {
            SectionHeader("For you this week")
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp).clickable { onNavigate("teen_pack/${com.holysteps.app.data.TeenContent.Packs.SERMONS}") }) {
                Text("Teen sermon topics", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Identity, friends, school, anxiety and more, with Scripture and takeaways.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            }
            return
        }
    }
    val saved by com.holysteps.app.data.SermonWeek.settings.collectAsState()
    val settings = saved ?: remember { com.holysteps.app.data.SermonWeek.load(ctx) }
    val today = com.holysteps.app.data.todayEpochDay()
    val sermon = remember(settings.day, today, paid) { com.holysteps.app.data.SermonWeek.current(ctx, today, paid) }
    val logic = com.holysteps.app.data.SermonWeekLogic
    val isDay = logic.isSermonDay(today, settings.day)
    val es = com.holysteps.app.i18n.I18n.spanish
    val esDays = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")
    val dayName = if (es) esDays[settings.day - 1] else logic.dayName(settings.day)
    var picking by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { com.holysteps.app.data.SermonWeek.schedule(ctx) }

    SectionHeader(if (isDay) "New sermon today" else "This week's sermon")
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onNavigate("sanctuary/${sermon.id}") },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(sermon.title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(sermon.subtitle, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(6.dp))
                Text("Listen · ${sermon.minutesLabel}", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(12.dp))
            GoldPlayBadge(icon = Icons.Default.PlayArrow, size = 38.dp)
        }
        Spacer(Modifier.height(8.dp))
        val next = logic.daysUntil(today, settings.day)
        Text(
            if (es) (if (isDay) "Un sermón nuevo cada $dayName" else "Un sermón nuevo cada $dayName · el próximo en $next ${if (next == 1) "día" else "días"}")
            else (if (isDay) "A new sermon every $dayName" else "A new sermon every $dayName · next in $next ${if (next == 1) "day" else "days"}"),
            color = TextSubtle, fontSize = 12.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { picking = !picking }, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                Text(if (picking) "Done" else "Change sermon day", color = GoldText, fontSize = 13.sp)
            }
            Spacer(Modifier.weight(1f))
            // Share this week's sermon (it's free for everyone) as a picture with the short link.
            com.holysteps.app.ui.ShareMomentButton(share = {
                com.holysteps.app.ui.MomentShare(
                    kind = "sermon", emoji = "📖", kicker = "This week's sermon",
                    headline = sermon.title, detail = sermon.subtitle, line = "Free to listen on HolySteps",
                    message = "This week's sermon on HolySteps: ${sermon.title}. It's free to listen."
                )
            }, label = "Share")
        }
        if (picking) {
            Text("Which day do you want your sermon?", color = TextMuted, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            val shortNames = if (es) listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom") else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (d in 1..7) {
                    val on = d == settings.day
                    Box(
                        Modifier.weight(1f).defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) HarmonyGoldButton else Color.White.copy(alpha = 0.08f))
                            .clickable { com.holysteps.app.data.SermonWeek.save(ctx, settings.copy(day = d)) }
                            .semantics { contentDescription = if (es) esDays[d - 1] else logic.dayName(d) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            shortNames[d - 1],
                            color = if (on) HarmonyOnGold else TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp)) {
                Text(if (es) "Recordármelo el $dayName por la mañana" else "Remind me on $dayName morning", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(checked = settings.remind, onCheckedChange = { com.holysteps.app.data.SermonWeek.save(ctx, settings.copy(remind = it)) })
            }
        }
    }
    // Sermons are weekly only: this week's sermon is the only one shown, and no other sermon can be picked.
}


/** Prayer and Bible in one thin pill, each with a small gold ring (no points on faith screens). Before either has
 *  started, a welcoming next step in place of zeros. */
@Composable
private fun FaithStatsPill(prayerDays: Int, bibleDay: Int) {
    val light = IsLightTheme
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    val gold = if (light) Color(0xFF8A6A2E) else Color(0xFFE2BE76)
    if (prayerDays == 0 && bibleDay == 0) {
        Row(
            Modifier.fillMaxWidth().height(32.dp).clip(shape)
                .background(if (light) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f))
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.45f), shape),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.WbTwilight, contentDescription = null, tint = gold, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Begin today with one short prayer", color = TextSecondary, fontSize = 12.sp)
        }
        return
    }
    val items = listOf(
        Triple(if (prayerDays > 0) "$prayerDays" else "", if (prayerDays > 0) (if (prayerDays == 1) "day of prayer" else "days of prayer") else "Pray today", gold) to (prayerDays.coerceAtMost(7) / 7f),
        Triple(if (bibleDay > 0) "$bibleDay" else "", if (bibleDay > 0) (if (bibleDay == 1) "Bible day" else "Bible days") else "Read today", gold) to (bibleDay.coerceAtMost(365) / 365f),
    )
    Row(
        Modifier
            .fillMaxWidth()
            .height(32.dp)
            .clip(shape)
            .background(if (light) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.45f), shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { i, (info, progress) ->
            val (num, label, ring) = info
            if (i > 0) Box(Modifier.width(1.dp).height(14.dp).background(HarmonyGoldEdge.copy(alpha = 0.35f)))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(13.dp)) {
                    val sw = 2.dp.toPx()
                    drawCircle(ring.copy(alpha = 0.3f), radius = size.minDimension / 2 - sw / 2, style = Stroke(sw))
                    if (progress > 0f) drawArc(ring, -90f, 360f * progress, false, style = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    drawCircle(ring, radius = 2.dp.toPx())
                }
                Spacer(Modifier.width(6.dp))
                if (num.isNotEmpty()) Text(num, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(3.dp))
                Text(label, color = TextMuted, fontSize = 11.sp)
            }
        }
    }
}

/** Routes the Faith tab's tools open, so "Your tools" only shows faith tools learned from use. */
internal val FAITH_TOOL_ROUTES = setOf("bible", "bible_highlights", "bible_quiz", "bible_walk", "breath_pace", "breath_prayer", "calm_check",
    "church", "duels", "faith_leagues", "family_relay", "fasting", "freedom", "kids", "mind_tracks", "music", "music_hymns", "pray_about",
    "prayer_garden", "prayer_list", "prayer_walk", "reading_together", "sermon_notes", "sleep", "spatial_sanctuary", "testimony_wall",
    "tradition_practice", "true_stories", "verses", "wake_alarm", "journal", "audio", "devotional", "faith_chat", "checkin")

@Composable
private fun FaithYourTools(state: AppState, onNavigate: (String) -> Unit) {
    val learned = rememberAnalysis(state, withFindings = false)?.favorites.orEmpty()
        .mapNotNull { k -> com.holysteps.app.data.Rhythms.label(k)?.takeIf { it.route in FAITH_TOOL_ROUTES && !(com.holysteps.app.data.TeenMode.isTeen && com.holysteps.app.data.TeenProfile.blocks(it.route)) } }.distinctBy { it.route }.take(5)
    if (learned.isEmpty()) return
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth()) {
        Text("Your usual", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            learned.forEach { l ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onNavigate(l.route) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(NeutralOverlay(0.08f)), contentAlignment = Alignment.Center) {
                        com.holysteps.app.ui.components.EmojiLineIcon(l.emoji, route = l.route, tint = GoldText, size = 19.dp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(com.holysteps.app.i18n.tr(l.title), color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                }
            }
            repeat(5 - learned.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
