package com.holysteps.app.data

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

// The church features that keep a congregation together between Sundays. Everything here is plain data and pure rules
// (no Firebase, no Android), so it is unit-tested in ChurchCareTest. The screens are in ChurchCareScreens.kt.
//
//  1. Sermon to week     Sunday's sermon as five short moments, Monday to Friday. Leaders see totals only.
//  2. Forty-day season   A church challenge whose walkers are put in groups of five, each with its own total.
//  3. Check on me        A member opts in; if they go quiet for two weeks a leader is nudged to reach out.
//  4. Care buddies       Two members paired for twelve weeks of a weekly call.
//  5. First six months   A new member's three steps: join a group, find a walking partner, start serving.
//  6. Prayer walk map    Prayer walks colour in the squares of the church's neighbourhood. Squares, never people.
//  7. Pastor care        A private weekly check-in for leaders, on the phone only, and a circle with other pastors.

// ── 1. Sermon to week ─────────────────────────────────────────────────────────────────────────────────────────────

/** One of the five moments of a sermon's week. [day] 0 is Monday. */
data class SermonMoment(val day: Int, val kind: Kind, val title: String, val body: String, val passage: String = "") {
    enum class Kind { VERSE, QUESTION, PRAYER, WALK, LIVE }
}

object SundayToWeek {
    const val DAYS = 5
    private val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday")
    fun dayName(day: Int): String = DAY_NAMES.getOrElse(day) { "" }

    /** The sermon's main points: the outline's lines, without bullets, numbers and empty lines. */
    fun points(outline: String): List<String> = outline.lines()
        .map { it.trim().trimStart('-', '•', '*', '·', '–', '—').trim().replace(Regex("""^\(?\d{1,2}[.):]\s*"""), "").trim() }
        .filter { it.length >= 3 }
        .take(12)

    /** The passages written for the sermon, split ("John 3:16-21; Romans 8" is two). */
    fun passages(passages: String): List<String> =
        passages.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }.take(6)

    /**
     * The five moments, made from what the leader already posted: no extra work for them.
     * Monday the main passage, Tuesday a question on the first point, Wednesday a prayer on the second, Thursday a
     * walk with the third point to think over, Friday the sermon's big idea to live out over the weekend.
     */
    fun moments(title: String, passages: String, outline: String): List<SermonMoment> {
        val ps = passages(passages)
        val pts = points(outline)
        val main = ps.firstOrNull().orEmpty()
        fun point(i: Int) = pts.getOrNull(i) ?: pts.lastOrNull() ?: title
        return listOf(
            SermonMoment(0, SermonMoment.Kind.VERSE, "Read it again",
                if (main.isNotEmpty()) "Sunday's sermon came from $main. Read it slowly, then read it once more."
                else "Think back to Sunday: \"$title\". What is one line you still remember?", main),
            SermonMoment(1, SermonMoment.Kind.QUESTION, "One question",
                "\"${point(0)}\"\nWhere does this meet your life this week?", ps.getOrNull(1) ?: main),
            SermonMoment(2, SermonMoment.Kind.PRAYER, "Pray it",
                "Lord, about \"${point(1)}\": show me where I need You in this, and give me what I need to follow You. Amen.", ""),
            SermonMoment(3, SermonMoment.Kind.WALK, "Walk with it",
                "Take a ten-minute walk and turn this over as you go:\n\"${point(2)}\"", ""),
            SermonMoment(4, SermonMoment.Kind.LIVE, "Live it this weekend",
                "\"$title\". Name one thing you will do differently before Sunday, and tell someone.", ps.lastOrNull() ?: main),
        )
    }

    /** Which day of the sermon's week [today] is (0 = Monday … 4 = Friday), or -1 before Monday or after Friday. */
    fun dayIndex(sermonDate: String, today: String): Int {
        if (sermonDate.length != 10 || today.length != 10) return -1
        val monday = SeasonDates.plusDays(sermonDate, 1)
        val d = SeasonDates.daysBetween(monday, today)
        return if (d in 0 until DAYS) d else -1
    }

    /** The days done, as a bit set (bit 0 = Monday). */
    fun isDone(bits: Int, day: Int) = day in 0 until DAYS && ((bits shr day) and 1) == 1
    fun withDone(bits: Int, day: Int) = if (day in 0 until DAYS) bits or (1 shl day) else bits
    fun doneCount(bits: Int) = (0 until DAYS).count { isDone(bits, it) }

    /** For leaders: how many members did each day of [sermonId], as totals (never who). */
    fun totals(members: List<ChurchMemberDoc>, sermonId: String): IntArray {
        val out = IntArray(DAYS)
        for (m in members) if (m.sermonId == sermonId) for (d in 0 until DAYS) if (isDone(m.sermonDays, d)) out[d]++
        return out
    }
}

// ── 2. Forty-day season, in groups of five ────────────────────────────────────────────────────────────────────────

object ChurchSeason {
    const val DAYS = 40
    const val GROUP_SIZE = 5

    /**
     * The walkers in groups of about five, the same on every phone: ordered by a hash of their id with the season's
     * start date, so a new season mixes people up. A last group of one or two joins the group before it.
     */
    fun groups(walkerUids: List<String>, seasonStart: String, size: Int = GROUP_SIZE): List<List<String>> {
        if (walkerUids.isEmpty()) return emptyList()
        val ordered = walkerUids.distinct().sortedWith(compareBy({ stableHash("$seasonStart:$it") }, { it }))
        val out = ordered.chunked(size).map { it.toMutableList() }.toMutableList()
        if (out.size > 1 && out.last().size < 3) { val tail = out.removeAt(out.size - 1); out.last().addAll(tail) }
        return out
    }

    fun groupOf(uid: String, groups: List<List<String>>): Int = groups.indexOfFirst { uid in it }

    /** Each group's steps toward the season, from the members' challenge totals (totals only). */
    fun groupTotals(groups: List<List<String>>, members: Map<String, ChurchMemberDoc>, seasonStart: String): List<Long> =
        groups.map { g -> g.sumOf { u -> members[u]?.takeIf { it.challengeKey == seasonStart }?.challengeSteps?.coerceIn(0, ChurchStats.MAX_CHALLENGE_STEPS) ?: 0L } }

    /** The group names: walking companions from Scripture for a church, plain ones in Wellness mode. */
    fun groupName(index: Int, faith: Boolean): String {
        val f = listOf("Emmaus", "Bethany", "Galilee", "Jericho", "Bethel", "Hebron", "Shiloh", "Nazareth", "Capernaum", "Antioch", "Berea", "Philippi")
        val w = listOf("Oak", "Cedar", "Willow", "Maple", "Birch", "Pine", "Aspen", "Elm", "Ash", "Juniper", "Laurel", "Hazel")
        val names = if (faith) f else w
        val base = names[index % names.size]
        return if (index < names.size) base else "$base ${index / names.size + 1}"
    }

    private fun stableHash(s: String): Long {
        var h = 1125899906842597L
        for (ch in s) h = 31 * h + ch.code
        return h
    }
}

// ── 3. Check on me if I go quiet ──────────────────────────────────────────────────────────────────────────────────

/**
 * churches/{id}/care/{uid}: a member's own choice to be checked on. Only they and the church's leaders can read it.
 * [lastActive] is the last day they opened HolySteps (nothing about what they did). [checkedAt] is set by a leader who
 * reached out, so the same person isn't flagged again until they have been quiet again.
 */
@com.google.firebase.firestore.IgnoreExtraProperties
data class ChurchCareDoc(
    val optIn: Boolean = false,
    val name: String = "",
    val lastActive: String = "",
    val checkedAt: String = "",
    val checkedBy: String = ""
)

object ChurchQuiet {
    const val QUIET_DAYS = 14

    fun daysQuiet(c: ChurchCareDoc, today: String): Int =
        if (c.lastActive.length == 10) SeasonDates.daysBetween(c.lastActive, today).coerceAtLeast(0) else 0

    /** Someone a leader might call: opted in, quiet for two weeks, and nobody has reached out since they went quiet. */
    fun mightCall(c: ChurchCareDoc, today: String): Boolean =
        c.optIn && c.lastActive.length == 10 && daysQuiet(c, today) >= QUIET_DAYS && (c.checkedAt.isEmpty() || c.checkedAt < c.lastActive)

    fun list(care: List<Pair<String, ChurchCareDoc>>, today: String): List<Pair<String, ChurchCareDoc>> =
        care.filter { mightCall(it.second, today) }.sortedByDescending { daysQuiet(it.second, today) }
}

// ── 4. Care buddies ───────────────────────────────────────────────────────────────────────────────────────────────

/** churches/{id}/buddies/{pairId}: two members a leader paired for a weekly call. Read by the two and the leaders. */
@com.google.firebase.firestore.IgnoreExtraProperties
data class CareBuddyDoc(
    val aUid: String = "",
    val aName: String = "",
    val bUid: String = "",
    val bName: String = "",
    val startDate: String = "",
    val createdBy: String = "",
    /** Weeks (0-based, from [startDate]) in which either of them said they talked, as a bit set. */
    val callWeeks: Long = 0L,
    val lastCall: String = ""
) {
    fun has(uid: String) = uid.isNotEmpty() && (uid == aUid || uid == bUid)
    fun otherName(uid: String) = if (uid == aUid) bName else aName
}

object CareBuddies {
    const val WEEKS = 12

    fun week(b: CareBuddyDoc, today: String): Int =
        if (b.startDate.length == 10) SeasonDates.daysBetween(b.startDate, today).coerceAtLeast(0) / 7 else 0

    fun isOver(b: CareBuddyDoc, today: String) = week(b, today) >= WEEKS
    fun talkedThisWeek(b: CareBuddyDoc, today: String): Boolean { val w = week(b, today); return w < 63 && ((b.callWeeks shr w) and 1L) == 1L }
    fun markTalked(b: CareBuddyDoc, today: String): Long { val w = week(b, today).coerceIn(0, 62); return b.callWeeks or (1L shl w) }
    fun weeksTalked(b: CareBuddyDoc): Int = java.lang.Long.bitCount(b.callWeeks)

    /** Members not paired yet (in a pairing that is still running), for the leader's "pair two people" picker. */
    fun unpaired(members: List<Pair<String, ChurchMemberDoc>>, buddies: List<Pair<String, CareBuddyDoc>>, today: String): List<Pair<String, ChurchMemberDoc>> {
        val taken = buddies.filter { !isOver(it.second, today) }.flatMap { listOf(it.second.aUid, it.second.bUid) }.toSet()
        return members.filter { it.first !in taken }
    }
}

// ── 5. A new member's first six months ────────────────────────────────────────────────────────────────────────────

object NewcomerPath {
    const val WINDOW_DAYS = 183
    const val GROUP = 1      // joined a group (a circle, reading group or the season)
    const val PARTNER = 2    // has a walking partner or a care buddy
    const val SERVING = 4    // has started serving

    data class Step(val bit: Int, val title: String, val hint: String, val byDay: Int)
    val STEPS = listOf(
        Step(GROUP, "Join a group", "A circle, a reading group, or a walking group in the season.", 14),
        Step(PARTNER, "Find a walking partner", "Someone to walk with, or a care buddy your church pairs you with.", 30),
        Step(SERVING, "Start serving", "Greeting, kids, music, food: ask a leader where to begin.", 60),
    )

    fun isNew(m: ChurchMemberDoc, now: Long): Boolean = m.joinedAt > 0 && now - m.joinedAt < WINDOW_DAYS * 86_400_000L
    fun daysIn(m: ChurchMemberDoc, now: Long): Int = ((now - m.joinedAt) / 86_400_000L).toInt().coerceAtLeast(0)

    /** On track: every step that should be done by now is done. */
    fun onTrack(m: ChurchMemberDoc, now: Long): Boolean {
        val d = daysIn(m, now)
        return STEPS.all { s -> d < s.byDay || (m.path and s.bit) != 0 }
    }

    /** For leaders: (new members, how many are on track). */
    fun summary(members: List<ChurchMemberDoc>, now: Long): Pair<Int, Int> {
        val n = members.filter { isNew(it, now) }
        return n.size to n.count { onTrack(it, now) }
    }
}

// ── 6. Prayer walk the neighbourhood ──────────────────────────────────────────────────────────────────────────────

/** churches/{id}/prayerSquares/{square}: how many prayer walks passed through one square of the neighbourhood. */
@com.google.firebase.firestore.IgnoreExtraProperties
data class PrayerSquareDoc(val walks: Long = 0L, val lastDay: String = "")

/** The church's centre for the prayer map, set by a leader, rounded to about 100 m. */
data class ChurchCenter(val lat: Double = 0.0, val lon: Double = 0.0) {
    fun valid() = lat != 0.0 || lon != 0.0
}

object PrayerMap {
    /** About 150 m: big enough that a square never points at one house, small enough to look like streets. */
    const val SQUARE_M = 150.0
    /** The map covers this far around the church. */
    const val RADIUS_M = 3_000.0
    /** The first and last part of every walk is left out, so a walk never shows where someone lives. */
    const val TRIM_M = 250.0
    val GRID = (RADIUS_M * 2 / SQUARE_M).roundToInt()   // 40 x 40

    fun round(v: Double) = (v * 1000).roundToInt() / 1000.0

    /** The square (column, row) a point falls in, or null outside the map. Column 0 / row 0 is the north-west corner. */
    fun square(center: ChurchCenter, lat: Double, lon: Double): Pair<Int, Int>? {
        val mPerLat = 111_320.0
        val mPerLon = 111_320.0 * cos(Math.toRadians(center.lat))
        val x = (lon - center.lon) * mPerLon + RADIUS_M
        val y = (center.lat - lat) * mPerLat + RADIUS_M
        if (x < 0 || y < 0 || x >= RADIUS_M * 2 || y >= RADIUS_M * 2) return null
        return floor(x / SQUARE_M).toInt() to floor(y / SQUARE_M).toInt()
    }

    fun id(sq: Pair<Int, Int>) = "${sq.first}_${sq.second}"
    fun parse(id: String): Pair<Int, Int>? = id.split('_').takeIf { it.size == 2 }?.let { (a, b) ->
        val x = a.toIntOrNull(); val y = b.toIntOrNull()
        if (x != null && y != null && x in 0 until GRID && y in 0 until GRID) x to y else null
    }

    /** The squares a prayer walk crossed, its first and last [TRIM_M] left out. At most 120 per walk. */
    fun squaresOf(center: ChurchCenter, route: List<RoutePoint>): Set<String> {
        if (!center.valid() || route.size < 2) return emptySet()
        val dist = DoubleArray(route.size)
        for (i in 1 until route.size) dist[i] = dist[i - 1] + metres(route[i - 1], route[i])
        val total = dist.last()
        if (total < TRIM_M * 2 + 50) return emptySet()
        val out = LinkedHashSet<String>()
        for (i in route.indices) {
            if (dist[i] < TRIM_M || dist[i] > total - TRIM_M) continue
            square(center, route[i].lat, route[i].lon)?.let { out += id(it) }
            if (out.size >= 120) break
        }
        return out
    }

    private fun metres(a: RoutePoint, b: RoutePoint): Double {
        val dLat = (b.lat - a.lat) * 111_320.0
        val dLon = (b.lon - a.lon) * 111_320.0 * cos(Math.toRadians((a.lat + b.lat) / 2))
        return kotlin.math.sqrt(dLat * dLat + dLon * dLon)
    }

    /** How much of the map has been prayed over, as a percentage of its squares. */
    fun coverage(squares: Int): Int = (squares * 100.0 / (GRID * GRID)).roundToInt().coerceIn(0, 100)

    fun sameSpot(a: ChurchCenter, b: ChurchCenter) = abs(a.lat - b.lat) < 0.0005 && abs(a.lon - b.lon) < 0.0005
}

// ── 7. Pastor care ────────────────────────────────────────────────────────────────────────────────────────────────

/** A leader's private weekly check-in. Kept on the phone only; nothing about it is ever sent. */
object PastorCare {
    val QUESTIONS = listOf(
        "How is your soul, not your ministry?",
        "Did you take a real day off this week?",
        "Who has been looking after you?",
    )
    val ANSWERS = listOf("Doing well", "Getting by", "Running on empty")

    /** "yyyy-MM-dd|answer" lines, newest last, at most a year of weeks. */
    fun parse(raw: String?): List<Pair<String, Int>> = (raw ?: "").split('\n').mapNotNull { line ->
        val p = line.split('|'); if (p.size == 2 && p[0].length == 10) p[1].toIntOrNull()?.takeIf { it in ANSWERS.indices }?.let { p[0] to it } else null
    }
    fun add(raw: String?, day: String, answer: Int): String =
        (parse(raw).filter { it.first != day } + (day to answer)).takeLast(52).joinToString("\n") { "${it.first}|${it.second}" }

    fun answeredThisWeek(entries: List<Pair<String, Int>>, weekStart: String) = entries.any { it.first >= weekStart }

    /** Three "running on empty" answers in the last four is worth saying something about. */
    fun runningLow(entries: List<Pair<String, Int>>) = entries.takeLast(4).count { it.second == 2 } >= 3
}

// ── Church plan sizes ─────────────────────────────────────────────────────────────────────────────────────────────

/** A church moves up from its church page to 100, 200 … 1,000 people. From 100 people a church plan is $10.00 a person a
 *  year ($1,000.00 for 100); smaller sizes cost more a person (see WebStore.churchYearCents, which matches the server's
 *  storeCore.ts). */
object ChurchUpgrade {
    /** A person a year at every size a church can move up to here (all 100 or more). */
    const val SEAT_CENTS = WebStore.CHURCH_SEAT_CENTS_OVER_100
    val SIZES = listOf(100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)
    fun options(seats: Int): List<Int> = SIZES.filter { it > seats }
    fun yearCents(seats: Int): Long = WebStore.churchYearCents(seats)
    fun money(cents: Long): String = "$" + String.format(java.util.Locale.US, "%,.2f", cents / 100.0)
}
