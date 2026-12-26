package com.holysteps.app.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.RemoteViews
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

/** Part of the day the widget is showing. Morning 5–11, afternoon 12–4, evening 5 PM until 5 AM. */
enum class DaySlot(val label: String, val emoji: String, val startHour: Int) {
    MORNING("Morning", "🌅", 5), AFTERNOON("Afternoon", "☀️", 12), EVENING("Evening", "🌙", 17);

    companion object {
        fun at(hour: Int): DaySlot = when (hour) { in 5..11 -> MORNING; in 12..16 -> AFTERNOON; else -> EVENING }
    }
}

data class WidgetWord(val text: String, val reference: String)

/**
 * The home-screen widget's words: a verse (KJV) for each part of the day in Faith mode, a short reflection in
 * Wellness mode. It follows the person's content mode automatically: switching Faith content off in the app
 * changes the widget within a second, with no Bible or prayer text left on the home screen.
 */
object ScriptureWidget {

    val MORNING_VERSES = listOf(
        WidgetWord("It is of the LORD's mercies that we are not consumed, because his compassions fail not. They are new every morning: great is thy faithfulness.", "Lamentations 3:22–23"),
        WidgetWord("My voice shalt thou hear in the morning, O LORD; in the morning will I direct my prayer unto thee, and will look up.", "Psalm 5:3"),
        WidgetWord("This is the day which the LORD hath made; we will rejoice and be glad in it.", "Psalm 118:24"),
        WidgetWord("Cause me to hear thy lovingkindness in the morning; for in thee do I trust: cause me to know the way wherein I should walk.", "Psalm 143:8"),
        WidgetWord("They that wait upon the LORD shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary.", "Isaiah 40:31"),
        WidgetWord("O satisfy us early with thy mercy; that we may rejoice and be glad all our days.", "Psalm 90:14"),
        WidgetWord("Trust in the LORD with all thine heart; and lean not unto thine own understanding. In all thy ways acknowledge him, and he shall direct thy paths.", "Proverbs 3:5–6"),
        WidgetWord("Be strong and of a good courage; be not afraid, neither be thou dismayed: for the LORD thy God is with thee whithersoever thou goest.", "Joshua 1:9"),
        WidgetWord("I will sing aloud of thy mercy in the morning: for thou hast been my defence and refuge in the day of my trouble.", "Psalm 59:16"),
        WidgetWord("Thou wilt keep him in perfect peace, whose mind is stayed on thee: because he trusteth in thee.", "Isaiah 26:3"),
        WidgetWord("Weeping may endure for a night, but joy cometh in the morning.", "Psalm 30:5"),
        WidgetWord("And in the morning, rising up a great while before day, he went out, and departed into a solitary place, and there prayed.", "Mark 1:35"),
    )

    val AFTERNOON_VERSES = listOf(
        WidgetWord("And let us not be weary in well doing: for in due season we shall reap, if we faint not.", "Galatians 6:9"),
        WidgetWord("And whatsoever ye do, do it heartily, as to the Lord, and not unto men.", "Colossians 3:23"),
        WidgetWord("Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God.", "Philippians 4:6"),
        WidgetWord("I will lift up mine eyes unto the hills, from whence cometh my help. My help cometh from the LORD, which made heaven and earth.", "Psalm 121:1–2"),
        WidgetWord("Come unto me, all ye that labour and are heavy laden, and I will give you rest.", "Matthew 11:28"),
        WidgetWord("Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee.", "Isaiah 41:10"),
        WidgetWord("My grace is sufficient for thee: for my strength is made perfect in weakness.", "2 Corinthians 12:9"),
        WidgetWord("God is our refuge and strength, a very present help in trouble.", "Psalm 46:1"),
        WidgetWord("I can do all things through Christ which strengtheneth me.", "Philippians 4:13"),
        WidgetWord("Peace I leave with you, my peace I give unto you. Let not your heart be troubled, neither let it be afraid.", "John 14:27"),
        WidgetWord("Cast thy burden upon the LORD, and he shall sustain thee.", "Psalm 55:22"),
        WidgetWord("He giveth power to the faint; and to them that have no might he increaseth strength.", "Isaiah 40:29"),
    )

    val EVENING_VERSES = listOf(
        WidgetWord("I will both lay me down in peace, and sleep: for thou, LORD, only makest me dwell in safety.", "Psalm 4:8"),
        WidgetWord("He that dwelleth in the secret place of the most High shall abide under the shadow of the Almighty.", "Psalm 91:1"),
        WidgetWord("Take therefore no thought for the morrow: for the morrow shall take thought for the things of itself.", "Matthew 6:34"),
        WidgetWord("When I remember thee upon my bed, and meditate on thee in the night watches.", "Psalm 63:6"),
        WidgetWord("Casting all your care upon him; for he careth for you.", "1 Peter 5:7"),
        WidgetWord("I have set the LORD always before me: because he is at my right hand, I shall not be moved.", "Psalm 16:8"),
        WidgetWord("In the world ye shall have tribulation: but be of good cheer; I have overcome the world.", "John 16:33"),
        WidgetWord("Be still, and know that I am God.", "Psalm 46:10"),
        WidgetWord("The LORD bless thee, and keep thee: the LORD make his face shine upon thee, and be gracious unto thee: the LORD give thee peace.", "Numbers 6:24–26"),
        WidgetWord("The LORD is my shepherd; I shall not want. He maketh me to lie down in green pastures: he leadeth me beside the still waters.", "Psalm 23:1–2"),
        WidgetWord("Let my prayer be set forth before thee as incense; and the lifting up of my hands as the evening sacrifice.", "Psalm 141:2"),
        WidgetWord("And we know that all things work together for good to them that love God.", "Romans 8:28"),
    )

    val MORNING_REFLECTIONS = listOf(
        WidgetWord("Start with one small thing done well. Momentum follows.", "Morning intention"),
        WidgetWord("You don't have to feel ready to begin. Beginning is what makes you ready.", "Morning intention"),
        WidgetWord("Drink a glass of water and step into the daylight. Your body clock is listening.", "Morning habit"),
        WidgetWord("Choose the one thing that would make today a good day, and do it first.", "Morning intention"),
        WidgetWord("Breathe in for four, out for six. Start the day calm, not rushed.", "Morning breath"),
        WidgetWord("Yesterday is finished. Today is a clean page.", "Morning reflection"),
        WidgetWord("Move for five minutes before you scroll. You'll feel the difference.", "Morning habit"),
        WidgetWord("Be kind to the first person you meet today, including yourself.", "Morning reflection"),
        WidgetWord("Progress, not perfection.", "Morning intention"),
        WidgetWord("Name one thing you're grateful for before you get up.", "Morning reflection"),
        WidgetWord("Your energy is a resource. Spend it on what matters most.", "Morning intention"),
        WidgetWord("A steady day beats a perfect day.", "Morning reflection"),
    )

    val AFTERNOON_REFLECTIONS = listOf(
        WidgetWord("Stand up, stretch, and take ten slow breaths. Then carry on.", "Afternoon reset"),
        WidgetWord("Halfway through the day: what's one thing you can still finish?", "Afternoon check-in"),
        WidgetWord("Drink some water. Tired is often thirsty.", "Afternoon habit"),
        WidgetWord("Step outside for five minutes. Daylight lifts an afternoon slump.", "Afternoon reset"),
        WidgetWord("Done is better than perfect. Ship the small thing.", "Afternoon check-in"),
        WidgetWord("Unclench your jaw, drop your shoulders, and breathe.", "Afternoon reset"),
        WidgetWord("If it can't be fixed today, set it down until tomorrow.", "Afternoon reflection"),
        WidgetWord("A short walk is the best afternoon coffee.", "Afternoon habit"),
        WidgetWord("Notice one thing that's going well right now.", "Afternoon reflection"),
        WidgetWord("You've already done more today than you think.", "Afternoon reflection"),
        WidgetWord("Pause before you react. The space between is where calm lives.", "Afternoon reflection"),
        WidgetWord("Keep going. Steady steps add up.", "Afternoon check-in"),
    )

    val EVENING_REFLECTIONS = listOf(
        WidgetWord("Name three good things from today, however small.", "Evening reflection"),
        WidgetWord("Dim the lights an hour before bed. Your sleep starts now.", "Evening habit"),
        WidgetWord("Whatever didn't get done can wait for morning.", "Evening reflection"),
        WidgetWord("Put the phone down, take a slow breath, and let the day go.", "Evening wind-down"),
        WidgetWord("Forgive yourself for today's mistakes. Tomorrow is new.", "Evening reflection"),
        WidgetWord("Breathe in for four, hold for seven, out for eight.", "Evening breath"),
        WidgetWord("Rest is not a reward. It's part of the work.", "Evening reflection"),
        WidgetWord("Write down tomorrow's first task, then close the notebook.", "Evening habit"),
        WidgetWord("Thank someone who made today better.", "Evening reflection"),
        WidgetWord("Let your shoulders fall and your breathing slow.", "Evening wind-down"),
        WidgetWord("You did enough today.", "Evening reflection"),
        WidgetWord("Sleep is when your body repairs. Give it the hours it needs.", "Evening habit"),
    )

    /**
     * Teen Mode's verse pool (KJV): identity, courage, anxiety and friendship (TEEN features F5). The widget shows only
     * the verse: nothing personal and no cycle data.
     */
    val TEEN_VERSES = listOf(
        WidgetWord("I will praise thee; for I am fearfully and wonderfully made: marvellous are thy works.", "Psalm 139:14"),
        WidgetWord("Let no man despise thy youth; but be thou an example of the believers, in word, in conversation, in charity, in spirit, in faith, in purity.", "1 Timothy 4:12"),
        WidgetWord("Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God.", "Philippians 4:6"),
        WidgetWord("And be not conformed to this world: but be ye transformed by the renewing of your mind.", "Romans 12:2"),
        WidgetWord("Be strong and of a good courage; be not afraid, neither be thou dismayed: for the LORD thy God is with thee whithersoever thou goest.", "Joshua 1:9"),
        WidgetWord("Casting all your care upon him; for he careth for you.", "1 Peter 5:7"),
        WidgetWord("For I know the thoughts that I think toward you, saith the LORD, thoughts of peace, and not of evil, to give you an expected end.", "Jeremiah 29:11"),
        WidgetWord("A friend loveth at all times.", "Proverbs 17:17"),
        WidgetWord("Remember now thy Creator in the days of thy youth.", "Ecclesiastes 12:1"),
        WidgetWord("I can do all things through Christ which strengtheneth me.", "Philippians 4:13"),
        WidgetWord("Fear thou not; for I am with thee: be not dismayed; for I am thy God.", "Isaiah 41:10"),
        WidgetWord("Thy word is a lamp unto my feet, and a light unto my path.", "Psalm 119:105"),
        WidgetWord("Wherewithal shall a young man cleanse his way? by taking heed thereto according to thy word.", "Psalm 119:9"),
        WidgetWord("Children, obey your parents in the Lord: for this is right.", "Ephesians 6:1"),
    )

    private fun list(slot: DaySlot, faith: Boolean) = if (faith && TeenMode.isTeen) TEEN_VERSES else when (slot) {
        DaySlot.MORNING -> if (faith) MORNING_VERSES else MORNING_REFLECTIONS
        DaySlot.AFTERNOON -> if (faith) AFTERNOON_VERSES else AFTERNOON_REFLECTIONS
        DaySlot.EVENING -> if (faith) EVENING_VERSES else EVENING_REFLECTIONS
    }

    /**
     * The words for [slot] on the day the slot started ([slotDay], local epoch day). An evening that runs past
     * midnight keeps the evening's verse until 5 AM. Each slot moves one step a day, and the three slots are
     * offset so the same day never repeats a word.
     */
    fun wordFor(slot: DaySlot, faith: Boolean, slotDay: Int): WidgetWord {
        val l = list(slot, faith)
        return l[Math.floorMod(slotDay + slot.ordinal * 5, l.size)]
    }

    /** The slot and the local day it began, for [nowMs]. */
    internal fun slotNow(nowMs: Long, zone: TimeZone = TimeZone.getDefault()): Pair<DaySlot, Int> {
        val c = Calendar.getInstance(zone).apply { timeInMillis = nowMs }
        val hour = c.get(Calendar.HOUR_OF_DAY)
        val day = ((nowMs + zone.getOffset(nowMs)) / 86_400_000L).toInt()
        return DaySlot.at(hour) to (if (hour < 5) day - 1 else day)
    }

    /** The next 5 AM, noon or 5 PM after [nowMs]. */
    internal fun nextSlotChange(nowMs: Long, zone: TimeZone = TimeZone.getDefault()): Long =
        DaySlot.values().minOf { nextTriggerMillis(nowMs, it.startHour, 0, zone) }

    // ─── On / off ──────────────────────────────────────────────────────────────────────────────

    private val ENABLED = booleanPreferencesKey("scripture_widget_on")
    fun isEnabled(p: Preferences) = p[ENABLED] ?: true

    private fun component(ctx: Context) = ComponentName(ctx, ScriptureWidgetProvider::class.java)

    fun placedCount(ctx: Context): Int =
        runCatching { AppWidgetManager.getInstance(ctx).getAppWidgetIds(component(ctx)).size }.getOrDefault(0)

    /**
     * Turning the widget off removes it from the home screen and the widget list; turning it on brings it back
     * and, where the launcher supports it, offers to place it straight away. Returns true if that offer was shown.
     */
    suspend fun setEnabled(ctx: Context, on: Boolean): Boolean {
        ctx.holyDataStore.edit { it[ENABLED] = on }
        ctx.packageManager.setComponentEnabledSetting(
            component(ctx),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        if (!on) { cancelTick(ctx); return false }
        updateAll(ctx)
        return requestPin(ctx)
    }

    /** Asks the launcher to place the widget (Android 8+, most launchers). */
    fun requestPin(ctx: Context): Boolean {
        val awm = AppWidgetManager.getInstance(ctx)
        if (Build.VERSION.SDK_INT < 26 || !awm.isRequestPinAppWidgetSupported || placedCount(ctx) > 0) return false
        return runCatching { awm.requestPinAppWidget(component(ctx), null, null) }.getOrDefault(false)
    }

    // ─── Keeping it current ────────────────────────────────────────────────────────────────────

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Watches the content mode (and the on/off switch) while the app runs, so the widget follows a change at once. */
    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appScope.launch {
            runCatching {
                // Daily motivation (on/off and topics) redraws it too, including after a restore from a backup.
                app.holyDataStore.data.map { listOf(it.contentMode().isFaith, isEnabled(it), Motivation.isOn(it), Motivation.topics(it)) }
                    .distinctUntilChanged()
                    .collect { if (placedCount(app) > 0) updateAll(app) }
            }
        }
        appScope.launch {
            LocalAccount.flow(app).collect {
                if (placedCount(app) > 0) runCatching { updateAll(app) }
            }
        }
        // Teen Mode turning on or off changes which motivation topics may show.
        appScope.launch {
            runCatching {
                TeenMode.band.map { it == AgeBand.TEEN }.distinctUntilChanged().collect { if (placedCount(app) > 0) updateAll(app) }
            }
        }
    }

    // ─── Daily motivation ──────────────────────────────────────────────────────────────────────

    /** Counts parts of the day: three a day, so every slot of every day has its own number. */
    internal fun slotIndex(slot: DaySlot, slotDay: Int): Long = slotDay.toLong() * 3 + slot.ordinal

    /**
     * On the regular widget the motivational message takes turns with the verse (or reflection): every other part of
     * the day, so each part of the day gets both on alternate days. [motivationCounter] numbers those turns 0, 1, 2…
     */
    internal fun motivationTurn(slot: DaySlot, slotDay: Int): Boolean = Math.floorMod(slotIndex(slot, slotDay), 2L) == 1L
    internal fun motivationCounter(slot: DaySlot, slotDay: Int): Long = Math.floorDiv(slotIndex(slot, slotDay), 2L)

    /** What a widget shows for one part of the day. [motivation] null = exactly today's widget (verse or reflection). */
    data class Plan(val word: WidgetWord, val motivation: MotivationMessage?, val showsWordToo: Boolean)

    /**
     * The regular (compact) widget: the verse or reflection, or on a motivation turn the motivational message alone.
     * The large widget ([large] = true): both, with a new message every part of the day. [topics] are the effective
     * topics (already filtered for Wellness mode and Teen Mode); empty = motivation off, the widget as before.
     */
    internal fun plan(slot: DaySlot, faith: Boolean, slotDay: Int, content: MotivationContent?, topics: List<String>, large: Boolean): Plan {
        val word = wordFor(slot, faith, slotDay)
        if (content == null || topics.isEmpty()) return Plan(word, null, true)
        if (!large && !motivationTurn(slot, slotDay)) return Plan(word, null, true)
        val message = content.pick(topics, if (large) slotIndex(slot, slotDay) else motivationCounter(slot, slotDay))
        if (message == null || (!faith && !message.ref.isNullOrBlank())) return Plan(word, null, true)
        return Plan(word, message, large)
    }

    /** Redraws every placed widget and arms the next 5 AM / noon / 5 PM refresh. */
    // The launcher can retain the last RemoteViews even after the process ends.
    fun clearPersonalArt(ctx: Context) {
        runCatching {
            val manager = AppWidgetManager.getInstance(ctx)
            val (slot,day) = slotNow(System.currentTimeMillis())
            manager.updateAppWidget(component(ctx),compactViews(ctx,slot,false,
                plan(slot,false,day,null,emptyList(),false),null,com.holysteps.app.i18n.I18n.language))
        }
    }

    suspend fun updateAll(ctx: Context) {
        val awm = AppWidgetManager.getInstance(ctx)
        val ids = runCatching { awm.getAppWidgetIds(component(ctx)) }.getOrDefault(IntArray(0))
        if (ids.isEmpty()) { cancelTick(ctx); return }
        val prefs = ctx.holyDataStore.data.first()
        val faithEnd = LocalAccount.read(ctx).end(com.holysteps.app.data.Plan.FAITH)
        val faith = prefs.contentMode().isFaith && !EntitlementGate.closed && faithEnd > PlanClock.now()
        TeenMode.init(ctx)
        val (slot, day) = slotNow(System.currentTimeMillis())
        if (faith && FaithArt.allowed(ctx)) {
            val art = FaithArt.read(ctx)
            if (art.active) {
                val styled = art.views(ctx, art.current(slot,day)).apply { setOnClickPendingIntent(com.holysteps.app.R.id.widget_root,openApp(ctx)) }
                if (runCatching { awm.updateAppWidget(ids,styled) }.isSuccess) {
                    scheduleTick(ctx, LocalAccount.read(ctx).end(com.holysteps.app.data.Plan.FAITH))
                    return
                }
            }
        }
        // Daily motivation: only when turned on with topics, and only topics allowed now (Wellness mode, Teen Mode).
        val content = if (Motivation.isOn(prefs)) Motivation.content(ctx) else null
        val topics = content?.effectiveTopics(Motivation.topics(prefs), faith, TeenMode.isTeen).orEmpty()
        val lang = com.holysteps.app.i18n.I18n.language
        val compact = compactViews(ctx, slot, faith, plan(slot, faith, day, content, topics, large = false), content, lang)
        val views = if (Build.VERSION.SDK_INT >= 31 && topics.isNotEmpty()) {
            // Android 12+: the launcher picks the layout for the widget's size. Small: one text that takes turns.
            // Large (about 4 x 3 cells and up, 250 x 300 dp): the verse or reflection and the message together.
            val large = largeViews(ctx, slot, faith, plan(slot, faith, day, content, topics, large = true), content, lang)
            RemoteViews(mapOf(android.util.SizeF(110f, 70f) to compact, android.util.SizeF(250f, 300f) to large))
        } else compact
        runCatching { awm.updateAppWidget(ids, views) }
        scheduleTick(ctx, if (faith) faithEnd else Long.MAX_VALUE)
    }

    private fun quoted(faith: Boolean, w: WidgetWord) =
        if (faith) "“${com.holysteps.app.i18n.tr(w.text)}”" else com.holysteps.app.i18n.tr(w.text)

    /** The message in the app's language, in quotes when it is a Bible verse. */
    internal fun motivationText(m: MotivationMessage, lang: String): String {
        val t = MotivationContent.text(m.text, lang)
        return if (m.ref != null) "“$t”" else t
    }

    /** Under the message: the verse's reference ("Psalm 46:1", in the app's language) or the topic's name. */
    internal fun motivationRef(m: MotivationMessage, content: MotivationContent?, lang: String): String =
        m.ref?.let { com.holysteps.app.i18n.tr(MotivationContent.shownRef(it)) }
            ?: content?.topic(m.topic)?.let { MotivationContent.text(it.label, lang) }.orEmpty()

    private fun compactViews(ctx: Context, slot: DaySlot, faith: Boolean, p: Plan, content: MotivationContent?, lang: String): RemoteViews =
        RemoteViews(ctx.packageName, com.holysteps.app.R.layout.widget_scripture).apply {
            val w = p.word
            val m = p.motivation
            setTextViewText(com.holysteps.app.R.id.widget_slot, com.holysteps.app.i18n.tr(slot.label).uppercase())
            if (m == null) {
                setTextViewText(com.holysteps.app.R.id.widget_kind, com.holysteps.app.i18n.tr(if (faith) "Scripture" else "Reflection").uppercase())
                setTextViewText(com.holysteps.app.R.id.widget_text, quoted(faith, w))
                // QA2: the reference ("Psalm 5:3") and TalkBack's reading stayed in English on a Spanish phone.
                setTextViewText(com.holysteps.app.R.id.widget_ref, com.holysteps.app.i18n.tr(w.reference))
                setContentDescription(com.holysteps.app.R.id.widget_root, widgetDescription(slot, faith, w))
            } else {
                setTextViewText(com.holysteps.app.R.id.widget_kind, com.holysteps.app.i18n.tr("Motivation").uppercase())
                setTextViewText(com.holysteps.app.R.id.widget_text, motivationText(m, lang))
                setTextViewText(com.holysteps.app.R.id.widget_ref, motivationRef(m, content, lang))
                setContentDescription(com.holysteps.app.R.id.widget_root, motivationDescription(slot, m, content, lang))
            }
            setOnClickPendingIntent(com.holysteps.app.R.id.widget_root, openApp(ctx))
        }

    private fun largeViews(ctx: Context, slot: DaySlot, faith: Boolean, p: Plan, content: MotivationContent?, lang: String): RemoteViews =
        RemoteViews(ctx.packageName, com.holysteps.app.R.layout.widget_scripture_both).apply {
            val w = p.word
            setTextViewText(com.holysteps.app.R.id.widget_slot, com.holysteps.app.i18n.tr(slot.label).uppercase())
            setTextViewText(com.holysteps.app.R.id.widget_kind, com.holysteps.app.i18n.tr(if (faith) "Scripture" else "Reflection").uppercase())
            setTextViewText(com.holysteps.app.R.id.widget_text, quoted(faith, w))
            setTextViewText(com.holysteps.app.R.id.widget_ref, com.holysteps.app.i18n.tr(w.reference))
            setTextViewText(com.holysteps.app.R.id.widget_motivation_kind, com.holysteps.app.i18n.tr("Motivation").uppercase())
            val m = p.motivation
            setTextViewText(com.holysteps.app.R.id.widget_motivation_text, m?.let { motivationText(it, lang) }.orEmpty())
            setTextViewText(com.holysteps.app.R.id.widget_motivation_ref, m?.let { motivationRef(it, content, lang) }.orEmpty())
            setContentDescription(com.holysteps.app.R.id.widget_root, bothDescription(slot, faith, w, m, content, lang))
            setOnClickPendingIntent(com.holysteps.app.R.id.widget_root, openApp(ctx))
        }

    /** TalkBack for the large widget: "Morning · Scripture: … Psalm 5:3. Motivation: … Gratitude. Opens HolySteps." */
    internal fun bothDescription(slot: DaySlot, faith: Boolean, w: WidgetWord, m: MotivationMessage?, content: MotivationContent?, lang: String): String {
        val tr = com.holysteps.app.i18n.I18n::tr
        val motivation = m?.let { "${tr("Motivation")}: ${MotivationContent.text(it.text, lang)} ${motivationRef(it, content, lang)}. " }.orEmpty()
        return "${tr(slot.label)} · ${tr(if (faith) "Scripture" else "Reflection")}: ${tr(w.text)} ${tr(w.reference)}. $motivation${tr("Opens HolySteps.")}"
    }

    /** TalkBack for a motivation turn: "Afternoon · Motivation: … Gratitude. Opens HolySteps." */
    internal fun motivationDescription(slot: DaySlot, m: MotivationMessage, content: MotivationContent?, lang: String): String {
        val tr = com.holysteps.app.i18n.I18n::tr
        return "${tr(slot.label)} · ${tr("Motivation")}: ${MotivationContent.text(m.text, lang)} ${motivationRef(m, content, lang)}. ${tr("Opens HolySteps.")}"
    }

    /** What TalkBack reads for the widget, in the app's language: "Morning · Scripture: … Psalm 5:3. Opens HolySteps." */
    internal fun widgetDescription(slot: DaySlot, faith: Boolean, w: WidgetWord): String {
        val tr = com.holysteps.app.i18n.I18n::tr
        return "${tr(slot.label)} · ${tr(if (faith) "Scripture" else "Reflection")}: ${tr(w.text)} ${tr(w.reference)}. ${tr("Opens HolySteps.")}"
    }

    private fun openApp(ctx: Context): PendingIntent {
        val launch = (ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            ?: Intent().setClassName(ctx, "com.holysteps.app.MainActivity"))
            .putExtra("open_route", "faith")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(ctx, 3301, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    internal const val ACTION_TICK = "com.holysteps.app.widget.TICK"

    private fun tick(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 3302, Intent(ctx, ScriptureWidgetProvider::class.java).setAction(ACTION_TICK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Non-waking: if the screen is off at noon, the widget refreshes the moment the phone is next used. */
    private fun scheduleTick(ctx: Context, expires:Long = Long.MAX_VALUE) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        runCatching { am.set(AlarmManager.RTC, minOf(nextSlotChange(System.currentTimeMillis()), expires) + 1_000L, tick(ctx)) }
    }

    private fun cancelTick(ctx: Context) {
        runCatching { ctx.getSystemService(AlarmManager::class.java)?.cancel(tick(ctx)) }
    }

    /** From ReminderReceiver after a reboot or app update. */
    suspend fun rearm(ctx: Context) { if (placedCount(ctx) > 0) updateAll(ctx) }
}

class ScriptureWidgetProvider : AppWidgetProvider() {
    private fun refresh(ctx: Context) {
        val app = ctx.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try { ScriptureWidget.updateAll(app) } catch (_: Exception) { } finally { pending.finish() }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ScriptureWidget.ACTION_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) = refresh(context)
    override fun onEnabled(context: Context) = refresh(context)
    override fun onDisabled(context: Context) {
        runCatching {
            context.getSystemService(AlarmManager::class.java)?.cancel(
                PendingIntent.getBroadcast(context, 3302, Intent(context, ScriptureWidgetProvider::class.java).setAction(ScriptureWidget.ACTION_TICK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            )
        }
    }
}
