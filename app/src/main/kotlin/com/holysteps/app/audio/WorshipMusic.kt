package com.holysteps.app.audio

import com.holysteps.app.data.FreedomKind

/**
 * The worship songs that come with the app, and the logic that picks which ones fit a moment: a hard urge, the morning
 * after a slip, a lonely night, a walk. Matching is on this phone only. Nothing here records which struggle a song was
 * picked for, and the song titles on their own say nothing about it.
 */

/** What a person might be going through. The label is shown on a filter chip, so it is worded to be fine to see over a shoulder. */
enum class MusicNeed(val label: String, val emoji: String) {
    URGE("When temptation hits", "🛡️"),
    AFTER_SLIP("After a slip", "🌅"),
    NIGHT("Late at night", "🌙"),
    ANXIOUS("Anxious", "🕊️"),
    LONELY("Lonely", "🤝"),
    GRIEF("Grieving", "💧"),
    SHAME("Shame", "🙏"),
    ACCOUNTABILITY("Need support", "🫶"),
    MONEY_WORK("Money and work", "🍞"),
    MARRIAGE("Marriage", "💍"),
    HOPE("Hope", "⭐"),
    MORNING("Morning", "☀️")
}

/** How a song feels, so a walk gets something with some lift in it. Set from how loud and quick each song measures, not from the words. */
enum class MusicFeel { GENTLE, STEADY, LIFT }

class WorshipTrack(
    val id: String,
    val title: String,
    /** Why it's here, in a few words, shown under the title. */
    val about: String,
    /** The Bible passage the song is built on. */
    val scripture: String,
    val feel: MusicFeel,
    /** Most fitting first. */
    val needs: List<MusicNeed>,
    val seconds: Int
) {
    val assetPath: String get() = "music/$id.m4a"
}

val WORSHIP_TRACKS: List<WorshipTrack> = listOf(
    WorshipTrack("the_battle_is_not_mine", "The Battle Is Not Mine", "A song for the fight you're in tonight", "2 Chronicles 20:15",
        MusicFeel.LIFT, listOf(MusicNeed.URGE, MusicNeed.ANXIOUS, MusicNeed.HOPE), 227),
    WorshipTrack("midnight_praise", "Midnight Praise", "For the long hours when sleep won't come", "Acts 16:25",
        MusicFeel.LIFT, listOf(MusicNeed.NIGHT, MusicNeed.URGE, MusicNeed.GRIEF), 234),
    WorshipTrack("hold_up_my_arms", "Hold Up My Arms", "You were never meant to fight this alone", "Exodus 17:12",
        MusicFeel.STEADY, listOf(MusicNeed.ACCOUNTABILITY, MusicNeed.URGE, MusicNeed.LONELY), 238),
    WorshipTrack("remember_me", "Remember Me", "Mercy for the one who has fallen", "Luke 23:42",
        MusicFeel.STEADY, listOf(MusicNeed.AFTER_SLIP, MusicNeed.SHAME, MusicNeed.HOPE), 268),
    WorshipTrack("a_second_time", "A Second Time", "Failure is not your name", "Jonah 3:1",
        MusicFeel.LIFT, listOf(MusicNeed.AFTER_SLIP, MusicNeed.SHAME, MusicNeed.HOPE), 224),
    WorshipTrack("he_called_my_name", "He Called My Name", "You are known, not just your mistakes", "Isaiah 43:1",
        MusicFeel.STEADY, listOf(MusicNeed.SHAME, MusicNeed.LONELY, MusicNeed.HOPE), 232),
    WorshipTrack("he_sat_down_beside_me", "He Sat Down Beside Me", "For lonely and heavy days", "Psalm 34:18",
        MusicFeel.STEADY, listOf(MusicNeed.LONELY, MusicNeed.GRIEF, MusicNeed.ANXIOUS), 229),
    WorshipTrack("count_the_stars", "Count the Stars", "A promise to hold on to while you wait", "Genesis 15:5",
        MusicFeel.STEADY, listOf(MusicNeed.HOPE, MusicNeed.ANXIOUS, MusicNeed.NIGHT), 243),
    WorshipTrack("manna_in_the_morning", "Manna in the Morning", "Enough for today, when money is tight", "Exodus 16:4",
        MusicFeel.LIFT, listOf(MusicNeed.MONEY_WORK, MusicNeed.MORNING, MusicNeed.ANXIOUS), 247),
    WorshipTrack("water_into_wine", "Water Into Wine", "For a marriage running dry", "John 2:1-11",
        MusicFeel.STEADY, listOf(MusicNeed.MARRIAGE, MusicNeed.HOPE), 224)
)

fun worshipTrackById(id: String): WorshipTrack? = WORSHIP_TRACKS.firstOrNull { it.id == id }

/** Sung hymns on Bible stories that come with the app (shown first on the Hymns tab). Each has its original and a remix. */
val SUNG_HYMNS: List<WorshipTrack> = listOf(
    WorshipTrack("you_cannot_run", "You Cannot Run", "Jonah, and the God who comes after you", "Jonah 1–2", MusicFeel.STEADY, listOf(MusicNeed.AFTER_SLIP, MusicNeed.HOPE), 165),
    WorshipTrack("you_cannot_run_2", "You Cannot Run (Remix)", "Jonah, and the God who comes after you", "Jonah 1–2", MusicFeel.STEADY, listOf(MusicNeed.AFTER_SLIP, MusicNeed.HOPE), 152),
    WorshipTrack("i_will_arise", "I Will Arise", "The prodigal son comes home", "Luke 15:18", MusicFeel.STEADY, listOf(MusicNeed.SHAME, MusicNeed.AFTER_SLIP), 149),
    WorshipTrack("i_will_arise_2", "I Will Arise (Remix)", "The prodigal son comes home", "Luke 15:18", MusicFeel.STEADY, listOf(MusicNeed.SHAME, MusicNeed.AFTER_SLIP), 153),
    WorshipTrack("stand_still_and_see", "Stand Still and See", "God makes a way through the Red Sea", "Exodus 14:13", MusicFeel.LIFT, listOf(MusicNeed.ANXIOUS, MusicNeed.HOPE), 149),
    WorshipTrack("stand_still_and_see_2", "Stand Still and See (Remix)", "God makes a way through the Red Sea", "Exodus 14:13", MusicFeel.LIFT, listOf(MusicNeed.ANXIOUS, MusicNeed.HOPE), 153),

    WorshipTrack("by_grace_alone", "By Grace Alone", "Saved by grace, not by trying harder", "Ephesians 2:8", MusicFeel.STEADY, listOf(MusicNeed.SHAME, MusicNeed.HOPE), 95),
    WorshipTrack("by_grace_alone_2", "By Grace Alone (Remix)", "Saved by grace, not by trying harder", "Ephesians 2:8", MusicFeel.STEADY, listOf(MusicNeed.SHAME, MusicNeed.HOPE), 94),
    WorshipTrack("o_boundless_grace", "O Boundless Grace", "Grace that is enough when you are weak", "2 Corinthians 12:9", MusicFeel.GENTLE, listOf(MusicNeed.HOPE, MusicNeed.AFTER_SLIP), 120),
    WorshipTrack("o_boundless_grace_2", "O Boundless Grace (Remix)", "Grace that is enough when you are weak", "2 Corinthians 12:9", MusicFeel.GENTLE, listOf(MusicNeed.HOPE, MusicNeed.AFTER_SLIP), 113),
    WorshipTrack("come_home_today", "Come Home Today", "The Father runs to meet you", "Luke 15:20", MusicFeel.STEADY, listOf(MusicNeed.AFTER_SLIP, MusicNeed.SHAME), 147),
    WorshipTrack("come_home_today_2", "Come Home Today (Remix)", "The Father runs to meet you", "Luke 15:20", MusicFeel.STEADY, listOf(MusicNeed.AFTER_SLIP, MusicNeed.SHAME), 188),
    WorshipTrack("i_lift_my_eyes", "I Lift My Eyes Unto the Hills", "Where your help comes from", "Psalm 121:1-2", MusicFeel.GENTLE, listOf(MusicNeed.ANXIOUS, MusicNeed.MORNING), 138),
    WorshipTrack("i_lift_my_eyes_2", "I Lift My Eyes Unto the Hills (Remix)", "Where your help comes from", "Psalm 121:1-2", MusicFeel.GENTLE, listOf(MusicNeed.ANXIOUS, MusicNeed.MORNING), 140),
    WorshipTrack("around_the_table", "Around the Table", "Family, bread and thanks together", "Acts 2:46", MusicFeel.STEADY, listOf(MusicNeed.MARRIAGE, MusicNeed.LONELY), 147),
    WorshipTrack("around_the_table_2", "Around the Table (Remix)", "Family, bread and thanks together", "Acts 2:46", MusicFeel.STEADY, listOf(MusicNeed.MARRIAGE, MusicNeed.LONELY), 115),
    WorshipTrack("the_lions_roared", "The Lions Roared", "Daniel in the den, and the God who shut their mouths", "Daniel 6:22", MusicFeel.LIFT, listOf(MusicNeed.ANXIOUS, MusicNeed.URGE), 189),
    WorshipTrack("the_lions_roared_2", "The Lions Roared (Remix)", "Daniel in the den, and the God who shut their mouths", "Daniel 6:22", MusicFeel.LIFT, listOf(MusicNeed.ANXIOUS, MusicNeed.URGE), 167),
    WorshipTrack("the_ark_of_mercy", "The Ark of Mercy", "Noah, and the God who shuts you in safe", "Genesis 7–8", MusicFeel.GENTLE, listOf(MusicNeed.HOPE, MusicNeed.ANXIOUS), 148),
    WorshipTrack("the_ark_of_mercy_2", "The Ark of Mercy (Remix)", "Noah, and the God who shuts you in safe", "Genesis 7–8", MusicFeel.GENTLE, listOf(MusicNeed.HOPE, MusicNeed.ANXIOUS), 130),
    WorshipTrack("through_the_sea", "Through the Sea", "God walks you through the water, not around it", "Exodus 14:21–22", MusicFeel.LIFT, listOf(MusicNeed.ANXIOUS, MusicNeed.HOPE), 155),
    WorshipTrack("through_the_sea_2", "Through the Sea (Remix)", "God walks you through the water, not around it", "Exodus 14:21–22", MusicFeel.LIFT, listOf(MusicNeed.ANXIOUS, MusicNeed.HOPE), 128),
    WorshipTrack("the_battle_is_the_lords", "The Battle Is the Lord's", "David, and the fight that was never yours alone", "1 Samuel 17:47", MusicFeel.LIFT, listOf(MusicNeed.URGE, MusicNeed.ANXIOUS), 112),
    WorshipTrack("the_battle_is_the_lords_2", "The Battle Is the Lord's (Remix)", "David, and the fight that was never yours alone", "1 Samuel 17:47", MusicFeel.LIFT, listOf(MusicNeed.URGE, MusicNeed.ANXIOUS), 104),
    WorshipTrack("in_the_lions_den", "In the Lion's Den", "Daniel, and the peace of the one God keeps", "Daniel 6:16–22", MusicFeel.STEADY, listOf(MusicNeed.ANXIOUS, MusicNeed.URGE), 150),
    WorshipTrack("in_the_lions_den_2", "In the Lion's Den (Remix)", "Daniel, and the peace of the one God keeps", "Daniel 6:16–22", MusicFeel.STEADY, listOf(MusicNeed.ANXIOUS, MusicNeed.URGE), 166),
    WorshipTrack("the_father_ran", "The Father Ran", "The prodigal son, and the father who ran", "Luke 15:20", MusicFeel.STEADY, listOf(MusicNeed.AFTER_SLIP, MusicNeed.SHAME), 145),
    WorshipTrack("the_father_ran_2", "The Father Ran (Remix)", "The prodigal son, and the father who ran", "Luke 15:20", MusicFeel.STEADY, listOf(MusicNeed.AFTER_SLIP, MusicNeed.SHAME), 148),
    WorshipTrack("out_of_the_deep", "Out of the Deep (Jonah)", "Crying out from the deep, and being heard", "Jonah 2:2", MusicFeel.STEADY, listOf(MusicNeed.SHAME, MusicNeed.HOPE), 159),
    WorshipTrack("out_of_the_deep_2", "Out of the Deep (Jonah) (Remix)", "Crying out from the deep, and being heard", "Jonah 2:2", MusicFeel.STEADY, listOf(MusicNeed.SHAME, MusicNeed.HOPE), 153),
    WorshipTrack("whither_thou_goest", "Whither Thou Goest (Ruth)", "Loyal love that stays when everything else leaves", "Ruth 1:16", MusicFeel.GENTLE, listOf(MusicNeed.LONELY, MusicNeed.MARRIAGE), 150),
    WorshipTrack("whither_thou_goest_2", "Whither Thou Goest (Ruth) (Remix)", "Loyal love that stays when everything else leaves", "Ruth 1:16", MusicFeel.GENTLE, listOf(MusicNeed.LONELY, MusicNeed.MARRIAGE), 155),
)

/** Country gospel songs that come with the app (their own section on the Hymns tab). */
val COUNTRY_GOSPEL: List<WorshipTrack> = listOf(
    WorshipTrack("every_breath_is_praise", "Every Breath Is Praise", "Let everything that has breath praise the Lord", "Psalm 150:6", MusicFeel.LIFT, listOf(MusicNeed.MORNING, MusicNeed.HOPE), 215),
    WorshipTrack("every_breath_is_praise_2", "Every Breath Is Praise (Remix)", "Let everything that has breath praise the Lord", "Psalm 150:6", MusicFeel.LIFT, listOf(MusicNeed.MORNING, MusicNeed.HOPE), 218),
    WorshipTrack("kings_highway", "Moving On Up the King's Highway", "Walking the road home with God", "Isaiah 35:8", MusicFeel.LIFT, listOf(MusicNeed.HOPE, MusicNeed.MORNING), 132),
    WorshipTrack("kings_highway_2", "Moving On Up the King's Highway (Remix)", "Walking the road home with God", "Isaiah 35:8", MusicFeel.LIFT, listOf(MusicNeed.HOPE, MusicNeed.MORNING), 136),
    WorshipTrack("that_bright_morning", "That Bright Morning", "No more tears on that day", "Revelation 21:4", MusicFeel.STEADY, listOf(MusicNeed.GRIEF, MusicNeed.HOPE), 135),
    WorshipTrack("that_bright_morning_3", "That Bright Morning (Remix)", "No more tears on that day", "Revelation 21:4", MusicFeel.STEADY, listOf(MusicNeed.GRIEF, MusicNeed.HOPE), 149),
    WorshipTrack("ebenezer_thus_far", "Ebenezer, Thus Far", "Hitherto hath the Lord helped us", "1 Samuel 7:12", MusicFeel.STEADY, listOf(MusicNeed.HOPE, MusicNeed.MONEY_WORK), 168),
    WorshipTrack("ebenezer_thus_far_2", "Ebenezer, Thus Far (Remix)", "Hitherto hath the Lord helped us", "1 Samuel 7:12", MusicFeel.STEADY, listOf(MusicNeed.HOPE, MusicNeed.MONEY_WORK), 176),
)

fun sungHymnItem(t: WorshipTrack) = MusicItem("sung:${t.id}", t.title, t.about, MusicSource.Asset(t.assetPath))

/** What a struggle on the Freedom side tends to need, most useful first. Only used inside Freedom. */
fun FreedomKind.musicNeeds(): List<MusicNeed> = when (this) {
    FreedomKind.PORN -> listOf(MusicNeed.URGE, MusicNeed.SHAME, MusicNeed.ACCOUNTABILITY)
    FreedomKind.GAMBLING -> listOf(MusicNeed.MONEY_WORK, MusicNeed.URGE, MusicNeed.ANXIOUS)
    FreedomKind.ALCOHOL -> listOf(MusicNeed.URGE, MusicNeed.ACCOUNTABILITY, MusicNeed.NIGHT)
    FreedomKind.DRUGS -> listOf(MusicNeed.URGE, MusicNeed.ACCOUNTABILITY, MusicNeed.HOPE)
    FreedomKind.SMOKING -> listOf(MusicNeed.URGE, MusicNeed.ANXIOUS)
    FreedomKind.GAMING -> listOf(MusicNeed.URGE, MusicNeed.LONELY, MusicNeed.NIGHT)
    FreedomKind.SCROLLING -> listOf(MusicNeed.URGE, MusicNeed.LONELY, MusicNeed.ANXIOUS)
    FreedomKind.OTHER, FreedomKind.PRIVATE -> listOf(MusicNeed.URGE, MusicNeed.HOPE)
}

enum class MusicPhase { ANY, URGE, AFTER_SLIP, WALKING }

/**
 * Everything the picker looks at. [kindNeeds] comes from the person's struggle when they are inside Freedom, and is
 * empty everywhere else. [asked] is a need the person chose themselves. [hour] is 0-23 local; [dayKey] changes daily so
 * ties are not always settled the same way.
 */
data class MusicContext(
    val phase: MusicPhase = MusicPhase.ANY,
    val kindNeeds: List<MusicNeed> = emptyList(),
    val asked: MusicNeed? = null,
    val hour: Int = 12,
    val dayKey: Int = 0
)

internal fun scoreTrack(t: WorshipTrack, c: MusicContext): Double {
    var s = 0.0
    fun need(n: MusicNeed, weight: Double) {
        val rank = t.needs.indexOf(n)
        if (rank >= 0) s += weight * (if (rank == 0) 1.0 else if (rank == 1) 0.7 else 0.4)
    }
    c.asked?.let { need(it, 20.0) }
    when (c.phase) {
        MusicPhase.URGE -> { need(MusicNeed.URGE, 6.0); need(MusicNeed.ACCOUNTABILITY, 2.0); need(MusicNeed.ANXIOUS, 1.0) }
        MusicPhase.AFTER_SLIP -> { need(MusicNeed.AFTER_SLIP, 6.0); need(MusicNeed.SHAME, 3.0); need(MusicNeed.HOPE, 1.0) }
        MusicPhase.WALKING -> {
            s += when (t.feel) { MusicFeel.LIFT -> 4.0; MusicFeel.STEADY -> 2.0; MusicFeel.GENTLE -> 0.0 }
            need(MusicNeed.HOPE, 1.0); need(MusicNeed.MORNING, 1.0)
        }
        MusicPhase.ANY -> Unit
    }
    c.kindNeeds.forEachIndexed { i, n -> need(n, if (i == 0) 3.0 else 2.0) }
    if (c.asked == null) {
        val h = ((c.hour % 24) + 24) % 24
        if (h >= 22 || h < 5) need(MusicNeed.NIGHT, 3.0) else if (h in 5..9) need(MusicNeed.MORNING, 3.0)
    }
    return s
}

/** The [limit] best songs for [c], best first. Never empty: when nothing matches, a daily-rotating pick is returned. */
fun recommendTracks(c: MusicContext, limit: Int = 3): List<WorshipTrack> {
    if (limit <= 0) return emptyList()
    return WORSHIP_TRACKS
        .map { t -> t to (scoreTrack(t, c) + ((t.id.hashCode().and(0x7fffffff) + c.dayKey).mod(7)) * 0.01) }
        .sortedWith(compareByDescending<Pair<WorshipTrack, Double>> { it.second }.thenBy { it.first.id })
        .take(limit).map { it.first }
}

/** Every song that fits [need], the best fit first. */
fun tracksForNeed(need: MusicNeed): List<WorshipTrack> =
    WORSHIP_TRACKS.filter { need in it.needs }.sortedBy { it.needs.indexOf(need) }

fun worshipItem(t: WorshipTrack) = MusicItem("worship:${t.id}", t.title, t.about, MusicSource.Asset(t.assetPath))

/** Without the Faith plan (HYMNS), only the first worship song is free; every other song is part of the plan. */
fun worshipTrackFree(t: WorshipTrack): Boolean = t.id == WORSHIP_TRACKS.firstOrNull()?.id

/**
 * What a tap on [picks]'s song at [index] may play: the whole list from there with the plan ([full]); without it,
 * only the tapped song when it's the free one. An empty list means the song is locked (show the plans).
 */
fun playableMoment(picks: List<WorshipTrack>, index: Int, full: Boolean): List<WorshipTrack> {
    val t = picks.getOrNull(index) ?: return emptyList()
    return if (full) picks else if (worshipTrackFree(t)) listOf(t) else emptyList()
}
