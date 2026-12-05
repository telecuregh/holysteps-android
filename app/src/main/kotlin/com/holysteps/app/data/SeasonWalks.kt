package com.holysteps.app.data

/**
 * Season walks: a road walked together through a church season, with a verse, a reflection, a prayer and a way to
 * pray on the walk for each day: Advent's Walk to Bethlehem, Lent's Walk to Jerusalem and Easter's Road to Emmaus.
 * Free for everyone, Faith mode only.
 *
 * Progress is the steps counted from the first day to the last (the same steps that fill streaks, leagues and Bible
 * journeys, so one walk counts for everything), at the app's usual stride. Dates are plain yyyy-MM-dd strings in the
 * phone's own time zone, as stepHistory keeps them (no java.time: minSdk 24).
 */
data class SeasonDay(val title: String, val reference: String, val verse: String, val reflection: String, val prayer: String, val walk: String)

data class SeasonStop(val atKm: Double, val name: String)

data class SeasonWalk(
    val id: String,
    val title: String,
    val emoji: String,
    val season: String,
    /** The first day, yyyy-MM-dd. */
    val start: String,
    val routeKm: Double,
    val stops: List<SeasonStop>,
    val days: List<SeasonDay>,
    /** Shown on Home this many days before the first day, so people can invite friends. */
    val announceDays: Int = 21,
    /** And this many days after the last, to celebrate. */
    val afterDays: Int = 13,
    /** Where the road ends ("Bethlehem"), and the words around it on screen and in the invite. */
    val destination: String = "",
    /** "From Nazareth to Bethlehem" */
    val fromTo: String = "",
    /** "Walk the road Mary and Joseph took, from Nazareth to Bethlehem" */
    val pitch: String = "",
    /** "Christmas Eve": the last day, in words. */
    val arriveBy: String = "",
    /** Said on arrival: "Merry Christmas!" */
    val celebrate: String = "",
    /** The website section the invite links to. */
    val siteAnchor: String = "seasons",
    /** Days that are free for everyone; later days need a Faith plan. 0 = every day free. The walk itself (steps) is always free. */
    val freeDays: Int = 0
) {
    val dayCount: Int get() = days.size
    val end: String get() = SeasonDates.plusDays(start, dayCount - 1)
    val dailyKm: Double get() = routeKm / dayCount

    /** 1 on the first day; below 1 before it, above [dayCount] after the last. */
    fun dayNumber(today: String): Int = SeasonDates.daysBetween(start, today) + 1

    fun visible(today: String): Boolean {
        val n = dayNumber(today)
        return n >= 1 - announceDays && n <= dayCount + afterDays
    }

    /** The date a given day opens. */
    fun dateOf(day: Int): String = SeasonDates.plusDays(start, day - 1)
}

data class SeasonProgress(
    val walk: SeasonWalk,
    val dayNumber: Int,
    val km: Double,
    val todayKm: Double,
    /** Where the walk would be at the planned pace by the end of today. */
    val plannedKm: Double,
    val near: SeasonStop,
    val next: SeasonStop?
) {
    val started: Boolean get() = dayNumber >= 1
    val ended: Boolean get() = dayNumber > walk.dayCount
    val arrived: Boolean get() = km >= walk.routeKm
    val fraction: Float get() = (km / walk.routeKm).coerceIn(0.0, 1.0).toFloat()
    val today: SeasonDay? get() = walk.days.getOrNull(dayNumber - 1)
    /** Positive = ahead of the planned pace, in km. */
    val aheadKm: Double get() = km - plannedKm
}

object SeasonWalks {
    /** Advent's Walk to Bethlehem for [year]: the first Sunday of Advent to Christmas Eve (22 to 28 days). */
    fun advent(year: Int): SeasonWalk = SeasonWalk(
        id = "advent_$year",
        title = "Walk to Bethlehem",
        emoji = "⭐",
        season = "Advent",
        start = Liturgical.adventSunday(year),
        routeKm = 145.0,
        stops = listOf(
            SeasonStop(0.0, "Nazareth"),
            SeasonStop(20.0, "the Jezreel Valley"),
            SeasonStop(40.0, "Beth-shean"),
            SeasonStop(75.0, "the Jordan River"),
            SeasonStop(112.0, "Jericho"),
            SeasonStop(136.0, "Jerusalem"),
            SeasonStop(145.0, "Bethlehem")
        ),
        days = adventDays(SeasonDates.daysBetween(Liturgical.adventSunday(year), "$year-12-24") + 1),
        destination = "Bethlehem",
        fromTo = "From Nazareth to Bethlehem",
        pitch = "Walk the road Mary and Joseph took, from Nazareth to Bethlehem",
        arriveBy = "Christmas Eve",
        celebrate = "Merry Christmas!",
        siteAnchor = "advent"
    )

    /**
     * Lent's Walk to Jerusalem for the Lent before Easter of [year]: Ash Wednesday to Holy Saturday (46 days), Jesus' last
     * journey from Galilee to Jerusalem (Luke 9:51). With [orthodox], it follows the Julian Pascha and starts on Clean
     * Monday (48 days), with two extra days first and no ashes.
     */
    fun lent(year: Int, orthodox: Boolean = false): SeasonWalk = SeasonWalk(
        id = if (orthodox) "lent_orthodox_$year" else "lent_$year",
        title = "Walk to Jerusalem",
        emoji = "✝️",
        season = "Lent",
        start = Liturgical.lentStart(year, orthodox),
        routeKm = 190.0,
        stops = listOf(
            SeasonStop(0.0, "Capernaum"),
            SeasonStop(12.0, "Magdala"),
            SeasonStop(60.0, "Beth-shean"),
            SeasonStop(110.0, "the Jordan crossing"),
            SeasonStop(160.0, "Jericho"),
            SeasonStop(182.0, "Bethany"),
            SeasonStop(190.0, "Jerusalem")
        ),
        days = if (orthodox) ORTHODOX_LENT_DAYS else LENT_DAYS,
        afterDays = 0,                     // Easter's Road to Emmaus starts the next morning
        destination = "Jerusalem",
        fromTo = "From Capernaum to Jerusalem",
        pitch = "Walk with Jesus on His last journey, from Galilee to Jerusalem",
        arriveBy = "Holy Saturday",
        celebrate = "He is risen tomorrow!",
        siteAnchor = "seasons",
        // A Lent prayer challenge: the first week's readings are free, the rest come with the Faith plan. Steps stay free.
        freeDays = 7
    )

    /** Easter week of [year]: the road to Emmaus and back the same night (Luke 24:13-35), about 11 km each way. */
    fun easter(year: Int, orthodox: Boolean = false): SeasonWalk = SeasonWalk(
        id = if (orthodox) "easter_orthodox_$year" else "easter_$year",
        title = "Road to Emmaus",
        emoji = "🌅",
        season = "Easter",
        start = if (orthodox) Liturgical.orthodoxEaster(year) else Liturgical.westernEaster(year),
        routeKm = 22.0,
        stops = listOf(
            SeasonStop(0.0, "Jerusalem"),
            SeasonStop(5.0, "the road west"),
            SeasonStop(11.0, "Emmaus"),
            SeasonStop(17.0, "the road home"),
            SeasonStop(22.0, "Jerusalem")
        ),
        days = EASTER_DAYS,
        announceDays = 0,
        destination = "Emmaus and back",
        fromTo = "From Jerusalem to Emmaus and back",
        pitch = "Walk the road to Emmaus, where the risen Jesus walked beside two friends",
        arriveBy = "next Saturday",
        celebrate = "He is risen indeed!",
        siteAnchor = "seasons"
    )

    /** January 1 to 21 of [year]: "21 Days of Prayer and Movement", from the wilderness to the Promised Land. */
    fun newYear(year: Int): SeasonWalk = SeasonWalk(
        id = "newyear_$year",
        title = "21 Days of Prayer and Movement",
        emoji = "🌅",
        season = "New Year",
        start = "$year-01-01",
        routeKm = 150.0,
        stops = listOf(
            SeasonStop(0.0, "Kadesh-barnea"),
            SeasonStop(45.0, "Mount Hor"),
            SeasonStop(85.0, "the plains of Moab"),
            SeasonStop(115.0, "Mount Nebo"),
            SeasonStop(135.0, "the Jordan River"),
            SeasonStop(150.0, "the Promised Land")
        ),
        days = NEW_YEAR_DAYS,
        afterDays = 0,                     // Lent's Walk to Jerusalem is announced the same week
        destination = "the Promised Land",
        fromTo = "From the wilderness to the Promised Land",
        pitch = "Start the year with 21 days of prayer and walking, from the wilderness to the Promised Land",
        arriveBy = "January 21",
        celebrate = "You finished the 21 days!",
        siteAnchor = "seasons",
        freeDays = 7
    )

    /** January 25 to 31 of [year]: a week of stopping to breathe and pray, with a Calm check before and after. */
    fun stressWeek(year: Int): SeasonWalk = SeasonWalk(
        id = "stress_week_$year",
        title = "Stress to Peace Week",
        emoji = "🕊️",
        season = "Peace",
        start = "$year-01-25",
        routeKm = 21.0,
        stops = listOf(
            SeasonStop(0.0, "the storm"),
            SeasonStop(5.0, "the shore"),
            SeasonStop(10.0, "green pastures"),
            SeasonStop(16.0, "still waters"),
            SeasonStop(21.0, "perfect peace")
        ),
        days = STRESS_WEEK_DAYS,
        afterDays = 0,                     // Lent's Walk to Jerusalem is next
        destination = "perfect peace",
        fromTo = "From the storm to still waters",
        pitch = "Spend a week turning stress into peace: a short prayer, a breath, and a Calm check every day",
        arriveBy = "January 31",
        celebrate = "You made it to still waters!",
        siteAnchor = "seasons",
        freeDays = 3
    )

    val ADVENT_2026 = advent(2026)
    val NEW_YEAR_2027 = newYear(2027)
    val STRESS_WEEK_2027 = stressWeek(2027)
    val LENT_2027 = lent(2027)
    val EASTER_2027 = easter(2027)

    /** The first season the app shipped with (kept for its tests); every later year is worked out by [around]. */
    val ALL: List<SeasonWalk> = listOf(ADVENT_2026, NEW_YEAR_2027, STRESS_WEEK_2027, LENT_2027, EASTER_2027)

    /** Every season walk of the year before, of and after [today], in the Western or the Orthodox reckoning of Easter. */
    fun around(today: String, orthodox: Boolean = false): List<SeasonWalk> {
        val y = today.take(4).toIntOrNull() ?: return ALL
        return (y - 1..y + 1).flatMap { listOf(newYear(it), stressWeek(it), lent(it, orthodox), easter(it, orthodox), advent(it)) }
    }

    private val ID = Regex("""^(advent|newyear|stress_week|lent|lent_orthodox|easter|easter_orthodox)_(\d{4})$""")

    fun byId(id: String?): SeasonWalk? {
        val m = ID.matchEntire(id ?: return null) ?: return null
        val y = m.groupValues[2].toInt().takeIf { it in 2000..2099 } ?: return null
        return when (m.groupValues[1]) {
            "advent" -> advent(y); "newyear" -> newYear(y); "stress_week" -> stressWeek(y)
            "lent" -> lent(y); "lent_orthodox" -> lent(y, true)
            "easter" -> easter(y); else -> easter(y, true)
        }
    }

    /** The keepsake behind each calendar door. The last door of every season has its own. */
    private val DOOR_GIFTS = listOf("⭐", "🕯️", "🕊️", "🐑", "🌿", "🔔", "🎁", "👑", "🫒", "🌟", "🪔", "📜", "🌾", "🐫", "🎶", "💛", "🌙", "🍞", "🪵", "🎄", "✨", "🙏", "🌸", "🏔️", "💧")

    fun doorGift(walk: SeasonWalk, day: Int): String = when {
        day == walk.dayCount -> when (walk.season) { "Advent" -> "👶"; "Lent" -> "✝️"; else -> "🌅" }
        else -> DOOR_GIFTS[(day - 1).mod(DOOR_GIFTS.size)]
    }

    /** The season walk to show around [today] (yyyy-MM-dd), if any: one under way first, then the next one coming, then the last one ended. */
    fun current(today: String, orthodox: Boolean = false): SeasonWalk? {
        val shown = around(today, orthodox).filter { it.visible(today) }
        return shown.firstOrNull { it.dayNumber(today) in 1..it.dayCount }
            ?: shown.filter { it.dayNumber(today) < 1 }.maxByOrNull { it.dayNumber(today) }
            ?: shown.maxByOrNull { it.dayNumber(today).let { n -> -n } }
    }

    fun progress(walk: SeasonWalk, stepHistory: Map<String, Int>, todaySteps: Int, today: String, strideKm: Double = STEP_LENGTH_KM): SeasonProgress {
        val n = walk.dayNumber(today)
        var steps = 0L
        if (n >= 1) {
            for (i in 0 until minOf(n, walk.dayCount)) {
                val date = walk.dateOf(i + 1)
                val counted = stepHistory[date] ?: 0
                steps += (if (date == today) maxOf(counted, todaySteps) else counted).coerceAtLeast(0)
            }
        }
        val km = steps * strideKm
        val todayKm = if (n in 1..walk.dayCount) maxOf(stepHistory[today] ?: 0, todaySteps).coerceAtLeast(0) * strideKm else 0.0
        val planned = walk.dailyKm * n.coerceIn(0, walk.dayCount)
        val along = km.coerceAtMost(walk.routeKm)
        val near = walk.stops.last { it.atKm <= along }
        val next = walk.stops.firstOrNull { it.atKm > along }
        return SeasonProgress(walk, n, km, todayKm, planned, near, next)
    }

    /** "1,234 steps", roughly, for a distance at the usual stride. */
    fun stepsFor(km: Double, strideKm: Double = STEP_LENGTH_KM): Int = (km / strideKm).toInt()
}

/**
 * Church-year dates worked out for any year (1900 to 2099), so the season walks run every year: Western Easter by the
 * Gregorian computus (the anonymous "Meeus/Jones/Butcher" algorithm), Orthodox Pascha by the Julian computus moved to
 * the Gregorian calendar (+13 days in 1900-2099), and Ash Wednesday, Clean Monday, Pentecost and Advent from them.
 */
object Liturgical {
    fun westernEaster(year: Int): String {
        val a = year % 19; val b = year / 100; val c = year % 100
        val d = b / 4; val e = b % 4; val f = (b + 8) / 25; val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4; val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun orthodoxEaster(year: Int): String {
        val a = year % 4; val b = year % 7; val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = (d + e + 114) % 31 + 1
        val julian = String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day)
        return SeasonDates.plusDays(julian, 13)
    }

    fun easter(year: Int, orthodox: Boolean = false): String = if (orthodox) orthodoxEaster(year) else westernEaster(year)

    /** Ash Wednesday (46 days before Easter), or Clean Monday (48 days before Pascha) for [orthodox]. */
    fun lentStart(year: Int, orthodox: Boolean = false): String = SeasonDates.plusDays(easter(year, orthodox), if (orthodox) -48 else -46)

    fun pentecost(year: Int, orthodox: Boolean = false): String = SeasonDates.plusDays(easter(year, orthodox), 49)

    /** The first Sunday of Advent: four Sundays before Christmas (November 27 to December 3). */
    fun adventSunday(year: Int): String {
        val christmasEve = "$year-12-24"
        // 1970-01-01 was a Thursday: (epochDay + 4) mod 7 is 0 on a Sunday.
        val back = Math.floorMod(SeasonDates.epochDay(christmasEve) + 4, 7L).toInt()
        return SeasonDates.plusDays(christmasEve, -back - 21)
    }
}

/** yyyy-MM-dd date arithmetic without java.time (minSdk 24): days since 1970-01-01 in the proleptic Gregorian calendar. */
object SeasonDates {
    fun epochDay(ymd: String): Long {
        val p = ymd.split('-')
        require(p.size == 3) { "bad date $ymd" }
        val y = p[0].toInt(); val m = p[1].toInt(); val d = p[2].toInt()
        val yy = if (m <= 2) y - 1 else y
        val era = (if (yy >= 0) yy else yy - 399) / 400
        val yoe = yy - era * 400
        val mp = (m + 9) % 12
        val doy = (153 * mp + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    fun ofEpochDay(day: Long): String {
        val z = day + 719468L
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val y = yoe + era * 400 + (if (m <= 2) 1 else 0)
        return String.format(java.util.Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    fun plusDays(ymd: String, n: Int): String = ofEpochDay(epochDay(ymd) + n)

    fun daysBetween(from: String, to: String): Int = (epochDay(to) - epochDay(from)).toInt()

    private val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val WEEKDAYS = listOf("Thursday", "Friday", "Saturday", "Sunday", "Monday", "Tuesday", "Wednesday")   // 1970-01-01 was a Thursday

    /** "Sunday, November 29". */
    fun longDay(ymd: String): String {
        val p = ymd.split('-')
        val weekday = WEEKDAYS[Math.floorMod(epochDay(ymd), 7L).toInt()]
        return "$weekday, ${MONTHS[p[1].toInt() - 1]} ${p[2].toInt()}"
    }

    /** "Dec 6". */
    fun shortDay(ymd: String): String {
        val p = ymd.split('-')
        return "${MONTHS[p[1].toInt() - 1].take(3)} ${p[2].toInt()}"
    }
}

/**
 * Advent's days for a season of [count] days (22 to 28): the three full weeks, then as much of the fourth week as the
 * calendar leaves, always ending with Christmas Eve.
 */
internal fun adventDays(count: Int): List<SeasonDay> {
    val week4 = ADVENT_EXTRA + ADVENT_DAYS.drop(21)
    return ADVENT_DAYS.take(21) + week4.takeLast((count - 21).coerceIn(1, week4.size))
}

/** Two more days for the longest Advents (27 or 28 days), read before the rest of the fourth week. */
private val ADVENT_EXTRA = listOf(
    SeasonDay("The Dayspring", "Luke 1:78-79",
        "Through the tender mercy of our God; whereby the dayspring from on high hath visited us, To give light to them that sit in darkness and in the shadow of death, to guide our feet into the way of peace.",
        "Zacharias sang this when his son John was born: morning was coming from on high. A dayspring is the first light of dawn. God's mercy doesn't wait for you to find the road; it comes to guide your feet onto it.",
        "Lord, shine Your morning light on the dark places in me, and guide my feet into the way of peace. Amen.",
        "Walk toward the light today, wherever it comes from, and pray for someone sitting in darkness."),
    SeasonDay("Arise, Shine", "Isaiah 60:1",
        "Arise, shine; for thy light is come, and the glory of the Lord is risen upon thee.",
        "Before Christmas comes, God tells His people to get up. The light isn't something you make; it has come, and it rises on you. Your part is to rise and let it be seen.",
        "Jesus, Light of the world, let Your light rise on me today and shine through me to others. Amen.",
        "Stand a little taller as you walk today. Smile at the people you pass."),
)

/** Advent 2026: Sunday, November 29 to Christmas Eve. Key verses are from the King James Version (public domain). */
private val ADVENT_DAYS = listOf(
    // Week 1: hope
    SeasonDay("A Light in the Dark", "Isaiah 9:2",
        "The people that walked in darkness have seen a great light: they that dwell in the land of the shadow of death, upon them hath the light shined.",
        "Advent begins in the dark, on purpose. Before the manger there was a long night of waiting, and God promised it would end in light. Whatever feels dark for you this year, the promise is the same.",
        "Lord, I start this road in the dark places of my life. Be the light I walk toward. Amen.",
        "As you walk today, look for light: a window, a streetlamp, the sky. Each one is a small promise."),
    SeasonDay("God With Us", "Isaiah 7:14",
        "Therefore the Lord himself shall give you a sign; Behold, a virgin shall conceive, and bear a son, and shall call his name Immanuel.",
        "Immanuel means God with us. Not God watching from far away, but God close enough to walk beside you. Mary and Joseph didn't take a single step of their journey alone, and neither do you.",
        "Immanuel, thank You for being with me on every road. Help me notice You today. Amen.",
        "Walk today as if Someone is walking next to you, and talk to Him like a friend."),
    SeasonDay("Little Bethlehem", "Micah 5:2",
        "But thou, Bethlehem Ephratah, though thou be little among the thousands of Judah, yet out of thee shall he come forth unto me that is to be ruler in Israel; whose goings forth have been from of old, from everlasting.",
        "God chose a small town for the biggest moment in history. Bethlehem was easy to overlook, and God picked it anyway. If you feel small or unnoticed, you are exactly the kind of place God loves to work.",
        "Father, use the small, ordinary parts of my life for Your glory. Amen.",
        "Notice something small on your walk today that you would usually pass by."),
    SeasonDay("Walk and Not Faint", "Isaiah 40:31",
        "But they that wait upon the LORD shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint.",
        "This verse ends with walking. Not running, not flying: walking, steady and ordinary, one step after another. Long journeys aren't finished on bursts of strength, but by God renewing you along the way.",
        "Lord, renew my strength for today's steps, in my body and in my faith. Amen.",
        "When you feel tired today, say it under your breath: they shall walk, and not faint."),
    SeasonDay("An Expected End", "Jeremiah 29:11",
        "For I know the thoughts that I think toward you, saith the LORD, thoughts of peace, and not of evil, to give you an expected end.",
        "God spoke these words to people far from home, in a season they didn't choose. His thoughts toward them were peace, and He had an end in mind. Your road has a destination too, even when you can't see it yet.",
        "God, I trust that You know where my road leads. Give me peace for the miles I can't see. Amen.",
        "Pick a point ahead of you on your walk, and pray for your future as you walk toward it."),
    SeasonDay("A Branch from the Stump", "Isaiah 11:1",
        "And there shall come forth a rod out of the stem of Jesse, and a Branch shall grow out of his roots.",
        "Jesse's family tree looked cut down to a stump, with nothing left to hope for. But God grew something new from what looked dead. Nothing in your life is too far gone for Him to bring back to life.",
        "Lord, breathe new life into whatever in me feels cut down. Amen.",
        "Look for something green or growing today, and thank God for new beginnings."),
    SeasonDay("Waiting Well", "Psalm 130:5",
        "I wait for the LORD, my soul doth wait, and in his word do I hope.",
        "Waiting is most of the Christmas story. Israel waited for centuries, Mary waited nine months, and Simeon waited a lifetime. Waiting isn't wasted time when your hope is in God's word.",
        "Lord, teach me to wait with hope instead of worry. Amen.",
        "Walk a little slower today, and use the pace to be still with God."),
    // Week 2: peace
    SeasonDay("Prince of Peace", "Isaiah 9:6",
        "For unto us a child is born, unto us a son is given: and the government shall be upon his shoulder: and his name shall be called Wonderful, Counsellor, The mighty God, The everlasting Father, The Prince of Peace.",
        "Every name in this verse answers a need: wisdom when you're lost, strength when you're weak, a Father when you feel alone, peace when you're anxious. Which name do you need most this week?",
        "Prince of Peace, rule over the anxious places in my heart. Amen.",
        "Take one name of Jesus from this verse on your walk, and pray it with every few steps."),
    SeasonDay("Prepare the Way", "Isaiah 40:3",
        "The voice of him that crieth in the wilderness, Prepare ye the way of the LORD, make straight in the desert a highway for our God.",
        "Before Jesus came, God sent a voice to prepare the way. Roads were made straight so the King could come. Advent asks what needs clearing in our own hearts so He can come in.",
        "Lord, show me what stands between You and me, and help me clear it. Amen.",
        "As you walk, ask God to show you one thing to set right this week."),
    SeasonDay("Your Prayer Is Heard", "Luke 1:13",
        "But the angel said unto him, Fear not, Zacharias: for thy prayer is heard; and thy wife Elisabeth shall bear thee a son, and thou shalt call his name John.",
        "Zacharias and Elisabeth had prayed for a child for years, and the answer came when they were old. God heard every one of those prayers, even the ones that seemed to go nowhere. Your long prayers are heard too.",
        "Father, I bring You the prayer I've prayed the longest. Thank You that You hear it. Amen.",
        "Use today's walk for one long prayer you haven't given up on."),
    SeasonDay("Nothing Impossible", "Luke 1:37",
        "For with God nothing shall be impossible.",
        "The angel said this to a young woman facing the impossible. Mary didn't need to understand how; she needed to know who was promising. What feels impossible in your life is not too hard for God.",
        "Lord, I give You what feels impossible. I trust You with it. Amen.",
        "If you can, add a few minutes to today's walk, and thank God for every one of them."),
    SeasonDay("Be It unto Me", "Luke 1:38",
        "And Mary said, Behold the handmaid of the Lord; be it unto me according to thy word. And the angel departed from her.",
        "Mary's yes cost her a lot: her reputation, her plans, her comfort. She said it anyway, because she trusted the One who asked. Saying yes to God rarely makes life easier, but it always makes it fuller.",
        "Lord, here I am. Let it be to me according to Your word. Amen.",
        "Ask God on your walk where He is asking for your yes."),
    SeasonDay("Perfect Peace", "Isaiah 26:3",
        "Thou wilt keep him in perfect peace, whose mind is stayed on thee: because he trusteth in thee.",
        "The peace in this verse doesn't come from a calm life. It comes from a mind stayed on God. The roads to Bethlehem were busy and loud, and peace was still possible on them.",
        "Lord, keep my mind on You today, and keep me in Your peace. Amen.",
        "Each time your mind wanders on today's walk, gently bring it back to God."),
    SeasonDay("Not as the World Gives", "John 14:27",
        "Peace I leave with you, my peace I give unto you: not as the world giveth, give I unto you. Let not your heart be troubled, neither let it be afraid.",
        "The world's peace depends on everything going right. Jesus offers a peace that holds when things go wrong. December can be crowded and stressful, and His peace is still on offer in the middle of it.",
        "Jesus, I receive Your peace for the busy days ahead. Let my heart not be troubled. Amen.",
        "Leave your phone in your pocket for part of today's walk, and rest in His peace."),
    // Week 3: joy
    SeasonDay("My Soul Magnifies", "Luke 1:46-47",
        "And Mary said, My soul doth magnify the Lord, And my spirit hath rejoiced in God my Saviour.",
        "Mary's song comes before the birth, before anything is easy. Her joy wasn't in her circumstances but in God her Saviour. Joy can start before the answer arrives.",
        "My soul magnifies You, Lord, and my spirit rejoices in You, my Saviour. Amen.",
        "Sing or hum a song of praise as you walk today, even quietly."),
    SeasonDay("Leaping for Joy", "Luke 1:41",
        "And it came to pass, that, when Elisabeth heard the salutation of Mary, the babe leaped in her womb; and Elisabeth was filled with the Holy Ghost.",
        "When Mary walked into Elisabeth's house, the baby in Elisabeth's womb leaped for joy. Two women, both carrying promises, encouraged each other. Faith grows when we share it.",
        "Lord, lead me to someone I can encourage today, and someone who can encourage me. Amen.",
        "Invite someone to walk with you this week, in person or by sharing this Advent walk."),
    SeasonDay("He Rejoices over You", "Zephaniah 3:17",
        "The LORD thy God in the midst of thee is mighty; he will save, he will rejoice over thee with joy; he will rest in his love, he will joy over thee with singing.",
        "We talk a lot about our joy in God. This verse turns it around: God rejoices over you, with singing. You are not a burden to Him. You are a delight.",
        "Father, help me believe that You delight in me. Amen.",
        "As you walk today, picture God singing over you, and let that set your pace."),
    SeasonDay("Rejoice Always", "Philippians 4:4",
        "Rejoice in the Lord alway: and again I say, Rejoice.",
        "Paul wrote this from prison. Rejoicing in the Lord isn't pretending everything is fine; it's remembering who is with you when it isn't. That kind of joy can walk through anything.",
        "Lord, give me joy that doesn't depend on my circumstances. Amen.",
        "Name something you're thankful for every few minutes of today's walk."),
    SeasonDay("The Path of Life", "Psalm 16:11",
        "Thou wilt shew me the path of life: in thy presence is fulness of joy; at thy right hand there are pleasures for evermore.",
        "God doesn't only give a destination; He shows us the path. Fulness of joy is found in His presence, which means it can be found on the way, not only at the end.",
        "Show me the path of life, Lord, and let me enjoy Your presence on it. Amen.",
        "Take a route today you don't usually take, and pay attention to God along it."),
    SeasonDay("Joseph, Fear Not", "Matthew 1:20",
        "But while he thought on these things, behold, the angel of the Lord appeared unto him in a dream, saying, Joseph, thou son of David, fear not to take unto thee Mary thy wife: for that which is conceived in her is of the Holy Ghost.",
        "Joseph had a quiet plan to step away. God interrupted it with a dream and two words: fear not. Joseph's obedience was quiet too; he simply got up and did what God said.",
        "Lord, when I'm afraid of where You're leading, give me Joseph's quiet courage. Amen.",
        "Pray for the fathers and father figures in your life as you walk today."),
    SeasonDay("His Name Is Jesus", "Matthew 1:21",
        "And she shall bring forth a son, and thou shalt call his name JESUS: for he shall save his people from their sins.",
        "Jesus means the Lord saves. Before He was born, His name told everyone why He came. He didn't come to make good people a little better; He came to save.",
        "Jesus, thank You for saving me. Let Your name be on my lips today. Amen.",
        "Pray the name of Jesus slowly as you walk, for yourself and for someone who needs Him."),
    // Week 4: love
    SeasonDay("So Loved", "John 3:16",
        "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life.",
        "Christmas is how much God loves the world, in the shape of a baby. He didn't send only a message or a messenger. He gave His Son.",
        "Father, thank You for loving me enough to give Your Son. Help me love like that. Amen.",
        "Pray for your neighbours, house by house or street by street, as you walk today."),
    SeasonDay("A Decree Went Out", "Luke 2:1",
        "And it came to pass in those days, that there went out a decree from Caesar Augustus, that all the world should be taxed.",
        "An emperor ordered a census and thought he was in charge. God used it to bring Mary and Joseph to Bethlehem, right where the prophet said He would be born. God works through events that seem out of anyone's control.",
        "Lord, You rule over the things I can't control. I rest in that. Amen.",
        "As you walk, hand God one thing that feels out of your control."),
    SeasonDay("Great with Child", "Luke 2:5",
        "To be taxed with Mary his espoused wife, being great with child.",
        "Picture the road: days of walking, with Mary close to giving birth. It was hard, slow and uncomfortable. Many of God's best gifts arrive at the end of a hard road.",
        "Lord, strengthen everyone walking a hard road this Christmas, and make me kind to them. Amen.",
        "Pray for expectant mothers, and for everyone traveling to be home for Christmas."),
    SeasonDay("Your Going Out and Coming In", "Psalm 121:8",
        "The LORD shall preserve thy going out and thy coming in from this time forth, and even for evermore.",
        "The last miles of a journey are often the hardest. God kept Mary and Joseph on every one of them, and He keeps your going out and your coming in too, this Christmas and always.",
        "Lord, keep me and those I love on every road this season. Amen.",
        "Pray for everyone traveling this week as you walk your last miles to Bethlehem."),
    SeasonDay("Born This Day", "Luke 2:11",
        "For unto you is born this day in the city of David a Saviour, which is Christ the Lord.",
        "You made it to Bethlehem. After every mile, the news is simple: unto you is born a Saviour. There was no room at the inn, but there is room for Him in you.",
        "Jesus, welcome. Be born in me this Christmas. Amen.",
        "Take a slow walk tonight and look up. Thank God for the gift of His Son.")
)
