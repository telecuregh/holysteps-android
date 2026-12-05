package com.holysteps.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

// ═══════════════════════════════════════════════════════════════════════════════
// Reading together: Bible reading plans shared with friends, a church space where leaders post the
// week's sermon, and private sermon notes. Pure logic here (unit tested); Firestore in FirebaseRepository,
// rules in firestore.rules (readingGroups, churches).
// ═══════════════════════════════════════════════════════════════════════════════

/** Chapters in each book of [CANON_BOOKS], in the same order (1,189 in all). */
val CANON_CHAPTERS: List<Int> = listOf(
    50, 40, 27, 36, 34, 24, 21, 4, 31, 24, 22, 25, 29, 36, 10, 13, 10, 42, 150, 31,
    12, 8, 66, 52, 5, 48, 12, 14, 3, 9, 1, 4, 7, 3, 3, 3, 2, 14, 4,
    28, 16, 24, 21, 28, 16, 16, 13, 6, 6, 4, 4, 5, 3, 6, 4, 3, 1, 13, 5, 5, 3, 5, 1, 1, 1, 22
)

object ReadingPlans {
    data class Chapter(val book: String, val ch: Int) {
        val label: String get() = "${if (book == "Psalms") "Psalm" else book} $ch"
    }

    data class ReadingPlan(val id: String, val title: String, val emoji: String, val blurb: String, val days: Int, val books: List<String>) {
        /** Every chapter of the plan, in reading order. */
        val chapters: List<Chapter> by lazy {
            books.flatMap { b -> (1..chaptersIn(b)).map { Chapter(b, it) } }
        }
    }

    private val OT = CANON_BOOKS.take(39)
    private val NT = CANON_BOOKS.drop(39)

    val ALL: List<ReadingPlan> = listOf(
        ReadingPlan("john_21", "The Gospel of John", "✝️", "One chapter a day for 21 days", 21, listOf("John")),
        ReadingPlan("mark_16", "The Gospel of Mark", "🦁", "The fastest Gospel, a chapter a day", 16, listOf("Mark")),
        ReadingPlan("proverbs_31", "Proverbs in a month", "🦉", "A chapter of wisdom for each day of the month", 31, listOf("Proverbs")),
        ReadingPlan("psalms_30", "Psalms in 30 days", "🎶", "Five psalms a day", 30, listOf("Psalms")),
        ReadingPlan("romans_16", "Romans", "📜", "The gospel explained, a chapter a day", 16, listOf("Romans")),
        ReadingPlan("acts_28", "Acts", "🔥", "The early church, a chapter a day", 28, listOf("Acts")),
        ReadingPlan("gospels_30", "The four Gospels", "🕊️", "Matthew, Mark, Luke and John in 30 days", 30, listOf("Matthew", "Mark", "Luke", "John")),
        ReadingPlan("nt_90", "The New Testament in 90 days", "📖", "About three chapters a day", 90, NT),
        ReadingPlan("bible_365", "The whole Bible in a year", "🌍", "About three chapters a day, Genesis to Revelation", 365, OT + NT)
    )

    fun byId(id: String?): ReadingPlan? = ALL.firstOrNull { it.id == id }

    fun chaptersIn(book: String): Int = CANON_BOOKS.indexOf(book).let { if (it < 0) 0 else CANON_CHAPTERS[it] }

    /** The chapters for [day] (1-based) of [plan]: the plan's chapters shared out as evenly as possible across its days. */
    fun readings(plan: ReadingPlan, day: Int): List<Chapter> {
        if (day < 1 || day > plan.days) return emptyList()
        val all = plan.chapters
        val from = ((day - 1).toLong() * all.size / plan.days).toInt()
        val to = (day.toLong() * all.size / plan.days).toInt()
        return all.subList(from, to)
    }

    /** "John 3", "Psalms 1–5", "Genesis 50 – Exodus 2". */
    fun label(readings: List<Chapter>): String {
        if (readings.isEmpty()) return ""
        val a = readings.first(); val b = readings.last()
        return when {
            readings.size == 1 -> a.label
            a.book == b.book -> "${if (a.book == "Psalms") "Psalms" else a.book} ${a.ch}–${b.ch}"
            else -> "${a.label} – ${b.label}"
        }
    }

    /** Which day of the plan [today] is, counting [start] as day 1 (0 before it starts, past [ReadingPlan.days] after it ends). */
    fun dayNumber(start: String, today: String): Int {
        val d = daysBetween(start, today)
        return if (d < 0) 0 else d + 1
    }

    /** Clean list of finished days: in range, no repeats, in order. */
    fun cleanDone(plan: ReadingPlan, done: List<Int>): List<Int> = done.filter { it in 1..plan.days }.distinct().sorted()

    /** Days before today that aren't done yet, oldest first. */
    fun missed(plan: ReadingPlan, done: List<Int>, today: Int): List<Int> {
        val set = done.toSet()
        return (1 until today.coerceAtMost(plan.days + 1)).filter { it !in set }
    }

    /** The name for a group with no name given. */
    fun defaultGroupName(plan: ReadingPlan): String = plan.title
}

/** A Bible reading group: friends reading the same plan from the same start day. */
data class ReadingGroupDoc(
    val name: String = "",
    val planId: String = "",
    val startDate: String = "",
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val ownerUid: String = "",
    val createdAt: Long = 0L
)

/** One reader's place in a group: the days they've finished. */
data class ReadingMemberDoc(
    val displayName: String = "",
    val joinedAt: Long = 0L,
    val done: List<Long> = emptyList(),
    val updatedAt: Long = 0L
) {
    /** Not stored: firestore.rules accepts only the four fields above. */
    @get:com.google.firebase.firestore.Exclude
    val doneDays: List<Int> get() = done.map { it.toInt() }
}

/** A short reflection on one day's reading, seen by the group. */
data class ReadingNoteDoc(
    val uid: String = "",
    val name: String = "",
    val day: Long = 0L,
    val text: String = "",
    val createdAt: Long = 0L
)

/** A church space: leaders post the week's sermon; everyone who joined with the code sees it. */
data class ChurchDoc(
    val name: String = "",
    val ownerUid: String = "",
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val createdAt: Long = 0L,
    /** Older churches only: the plan's code on the church doc itself. It now lives in churches/{id}/private/plan,
     *  which only leaders can read; members see [planLinked] and switch on their seat through the server. */
    val planCode: String = "",
    /** A leader linked a church plan (its code is in private/plan). */
    val planLinked: Boolean = false,
    /** The church-wide step challenge a leader started, or null. */
    val challenge: ChurchChallenge? = null,
    /** The centre of the church's prayer-walk map, set by a leader (null until then). */
    val center: ChurchCenter? = null
) {
    fun isLeader(uid: String): Boolean = uid.isNotBlank() && uid in adminUids && uid in memberUids
    /** A church plan is linked (now, or the older way with the code on the church doc). A function, not a property,
     *  so it isn't written to Firestore. */
    fun hasPlan(): Boolean = planLinked || planCode.isNotBlank()
}

/**
 * A member of a church space. The step fields are only filled in when the member turns on "count my steps" for the
 * church: then the app keeps this week's total and the total since the challenge began up to date, and the church
 * shows them as sums only (nobody's own number is shown to anyone). (The stored document can also hold "sig", the
 * app's signature over the totals: see StepTrust.)
 */
@com.google.firebase.firestore.IgnoreExtraProperties
data class ChurchMemberDoc(
    val displayName: String = "",
    val joinedAt: Long = 0L,
    val shareSteps: Boolean = false,
    /** Monday (yyyy-MM-dd) of the week [weekSteps] is for. */
    val weekKey: String = "",
    val weekSteps: Long = 0L,
    /** The challenge's start date [challengeSteps] counts from (so a new challenge starts from zero). */
    val challengeKey: String = "",
    val challengeSteps: Long = 0L,
    val stepsAt: Long = 0L,
    /** The sermon whose week this member is following, and the days of it they did (bit 0 = Monday). See SundayToWeek in ChurchCare.kt. */
    val sermonId: String = "",
    val sermonDays: Int = 0,
    /** A new member's first steps they ticked off (NewcomerPath bits). */
    val path: Int = 0
)

/** A church-wide walking challenge: everyone's steps from [startDate] to [endDate] (yyyy-MM-dd, inclusive) add up. */
data class ChurchChallenge(
    val title: String = "",
    val goalSteps: Long = 0L,
    val startDate: String = "",
    val endDate: String = "",
    val createdBy: String = "",
    /** A forty-day season: the walkers are put in groups of five (ChurchSeason). */
    val groups: Boolean = false,
    /** The leaders entered this challenge in the Church Cup: the church's name and totals show on the cup board. */
    val cup: Boolean = false
)

/** One church on the Church Cup board (cupStandings/current, written by the server). Names and totals only. */
data class CupRow(
    val churchId: String = "",
    val name: String = "",
    val avgSteps: Long = 0L,
    val totalSteps: Long = 0L,
    val walkers: Int = 0,
    val startDate: String = "",
    val endDate: String = ""
)

data class CupStandings(val updatedAt: Long = 0L, val today: String = "", val rows: List<CupRow> = emptyList())

/** What a linked church plan looks like to its leaders and members. */
data class ChurchPlanInfo(
    val code: String,
    val label: String,
    val seats: Int,
    val seatsUsed: Int,
    val revoked: Boolean,
    /** True when this account already used one of the seats. */
    val iHaveSeat: Boolean,
    /** The church name members see on their plan (blank: none set yet). */
    val sponsorName: String = ""
) {
    val seatsLeft: Int get() = (seats - seatsUsed).coerceAtLeast(0)
}

/** The church's numbers, as totals only. Pure, so it is unit-tested. */
object ChurchStats {
    /** The same caps as firestore.rules. */
    const val MAX_WEEK_STEPS = 1_000_000L
    const val MAX_CHALLENGE_STEPS = 20_000_000L
    const val MAX_CHALLENGE_GOAL = 1_000_000_000L
    const val CHALLENGE_TITLE = 80

    data class Summary(
        val members: Int,
        /** Members counting their steps for the church. */
        val sharing: Int,
        /** Of those, how many walked this week. */
        val activeThisWeek: Int,
        val weekSteps: Long,
        /** Steps toward the current challenge, and how many people have added to it. */
        val challengeSteps: Long,
        val challengeWalkers: Int
    )

    fun summarize(members: List<ChurchMemberDoc>, weekKey: String, challenge: ChurchChallenge?): Summary {
        val sharing = members.filter { it.shareSteps }
        val thisWeek = sharing.filter { it.weekKey == weekKey }
        val inChallenge = if (challenge == null) emptyList() else sharing.filter { it.challengeKey == challenge.startDate }
        return Summary(
            members = members.size, sharing = sharing.size,
            activeThisWeek = thisWeek.count { it.weekSteps > 0 },
            weekSteps = thisWeek.sumOf { it.weekSteps.coerceIn(0, MAX_WEEK_STEPS) },
            challengeSteps = inChallenge.sumOf { it.challengeSteps.coerceIn(0, MAX_CHALLENGE_STEPS) },
            challengeWalkers = inChallenge.count { it.challengeSteps > 0 }
        )
    }

    /** Steps on the days from [from] to [to] (inclusive, yyyy-MM-dd) in [history] (which already holds today). */
    fun stepsBetween(history: Map<String, Int>, from: String, to: String): Long =
        history.filter { (d, _) -> d >= from && d <= to }.values.sumOf { it.coerceIn(0, StepRules.DAY_MAX).toLong() }

    fun isRunning(c: ChurchChallenge?, today: String): Boolean = c != null && c.goalSteps > 0 && today >= c.startDate && today <= c.endDate
    fun isOver(c: ChurchChallenge?, today: String): Boolean = c != null && today > c.endDate

    /** A goal that's a stretch but reachable: about 4,000 steps a day from half the church, rounded to a nice number. */
    fun suggestedGoal(members: Int, days: Int): Long {
        val raw = maxOf(1, members / 2).toLong() * days * 4_000L
        val unit = when { raw >= 10_000_000 -> 1_000_000L; raw >= 1_000_000 -> 100_000L; else -> 10_000L }
        return ((raw + unit / 2) / unit * unit).coerceIn(10_000L, MAX_CHALLENGE_GOAL)
    }

    /** Challenge names to start from; the leader can type their own. */
    fun titleIdeas(faith: Boolean): List<String> = if (faith) listOf(
        "Walk to Jerusalem together", "40 days of Lent, walking together", "Steps of faith this season", "Walk and pray for our city", "Advent walk to Bethlehem", "Forty days, walking together"
    ) else listOf("Walk the coast together", "Our group step challenge", "A month of moving together")
}

/** A sermon a church leader posted: what was preached, from which passages, with an outline to follow. */
data class SermonDoc(
    val title: String = "",
    val speaker: String = "",
    val date: String = "",
    val passages: String = "",
    val outline: String = "",
    val createdBy: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

/** A member's worship reaction to a sermon. The document id is the member's uid (one reaction each). */
@com.google.firebase.firestore.IgnoreExtraProperties
data class SermonReactionDoc(
    val emoji: String = "",
    val at: Long = 0L
)

/** A comment a member left on a sermon. Removed by its author or a church leader; flagged via contentReports. */
@com.google.firebase.firestore.IgnoreExtraProperties
data class SermonCommentDoc(
    val uid: String = "",
    val name: String = "",
    val text: String = "",
    val at: Long = 0L
)

/** Reactions offered on a sermon: warm and fitting for worship, not Instagram's like/love. (emoji to label) */
val SERMON_REACTIONS: List<Pair<String, String>> = listOf(
    "🙏" to "Amen", "❤️" to "Love", "🙌" to "Praise", "🕊️" to "Peace"
)

/** Limits shared by the app and firestore.rules (the rules allow a little more, so accents and emoji never fail). */
object TogetherLimits {
    const val GROUP_NAME = 80
    const val READING_MEMBERS = 50
    const val NOTE = 1000
    const val CHURCH_NAME = 80
    const val CHURCH_MEMBERS = 1000
    const val CHURCH_LEADERS = 20
    const val SERMON_TITLE = 140
    const val SPEAKER = 80
    const val PASSAGES = 300
    const val OUTLINE = 4000
}

/** Bible passages written the way people write them ("John 3:16-21; Rom 8"), split into ones the reader can open. */
object PassageLinks {
    private val ALIASES: Map<String, String> by lazy {
        val m = mutableMapOf<String, String>()
        CANON_BOOKS.forEach { b -> m[norm(b)] = b }
        val extra = mapOf(
            "gen" to "Genesis", "ex" to "Exodus", "exod" to "Exodus", "lev" to "Leviticus", "num" to "Numbers", "deut" to "Deuteronomy",
            "josh" to "Joshua", "judg" to "Judges", "1sam" to "1 Samuel", "2sam" to "2 Samuel", "1kgs" to "1 Kings", "2kgs" to "2 Kings",
            "1chr" to "1 Chronicles", "2chr" to "2 Chronicles", "neh" to "Nehemiah", "esth" to "Esther", "ps" to "Psalms", "psa" to "Psalms",
            "psalm" to "Psalms", "prov" to "Proverbs", "eccl" to "Ecclesiastes", "song" to "Song of Solomon", "songofsongs" to "Song of Solomon",
            "isa" to "Isaiah", "jer" to "Jeremiah", "lam" to "Lamentations", "ezek" to "Ezekiel", "dan" to "Daniel", "hos" to "Hosea",
            "obad" to "Obadiah", "mic" to "Micah", "nah" to "Nahum", "hab" to "Habakkuk", "zeph" to "Zephaniah", "hag" to "Haggai",
            "zech" to "Zechariah", "mal" to "Malachi", "matt" to "Matthew", "mt" to "Matthew", "mk" to "Mark", "lk" to "Luke", "jn" to "John",
            "rom" to "Romans", "1cor" to "1 Corinthians", "2cor" to "2 Corinthians", "gal" to "Galatians", "eph" to "Ephesians",
            "phil" to "Philippians", "col" to "Colossians", "1thess" to "1 Thessalonians", "2thess" to "2 Thessalonians",
            "1tim" to "1 Timothy", "2tim" to "2 Timothy", "phlm" to "Philemon", "heb" to "Hebrews", "jas" to "James", "1pet" to "1 Peter",
            "2pet" to "2 Peter", "1jn" to "1 John", "2jn" to "2 John", "3jn" to "3 John", "rev" to "Revelation", "revelations" to "Revelation"
        )
        m.putAll(extra)
        m
    }

    private fun norm(s: String) = s.lowercase().replace("first ", "1").replace("second ", "2").replace("third ", "3")
        .replace(Regex("[^a-z0-9]"), "")

    private val REF = Regex("""^\s*((?:[1-3]\s*)?[A-Za-z][A-Za-z .]*?)\s*(\d{1,3})(?:\s*:\s*(\d{1,3}))?""")

    data class Link(val text: String, val book: String, val ch: Int, val verse: Int)

    fun parse(raw: String): List<Link> = raw.split(';', ',', '\n').mapNotNull { part ->
        val t = part.trim()
        if (t.isEmpty()) return@mapNotNull null
        val m = REF.find(t) ?: return@mapNotNull null
        val book = ALIASES[norm(m.groupValues[1])] ?: return@mapNotNull null
        val ch = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
        if (ch !in 1..ReadingPlans.chaptersIn(book)) return@mapNotNull null
        Link(t, book, ch, m.groupValues[3].toIntOrNull() ?: 0)
    }
}

/** A private sermon note, kept on this phone. */
data class SermonNote(
    val id: String,
    val date: String,
    val title: String = "",
    val speaker: String = "",
    val church: String = "",
    val passages: String = "",
    val notes: String = "",
    val takeaway: String = "",
    val prayer: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isBlank: Boolean get() = listOf(title, passages, notes, takeaway, prayer).all { it.isBlank() }

    /** The note as plain text, for sharing or copying. */
    fun asText(): String = buildString {
        append(title.ifBlank { "Sermon notes" })
        val who = listOf(speaker, church).filter { it.isNotBlank() }.joinToString(" · ")
        append("\n").append(SermonNotes.dayLabel(date)).append(if (who.isNotBlank()) " · $who" else "")
        if (passages.isNotBlank()) append("\n\n📖 ").append(passages)
        if (notes.isNotBlank()) append("\n\n").append(notes)
        if (takeaway.isNotBlank()) append("\n\nWhat I'm taking with me:\n").append(takeaway)
        if (prayer.isNotBlank()) append("\n\nTo pray about:\n").append(prayer)
    }
}

object SermonNotes {
    const val MAX_NOTES = 300
    const val MAX_FIELD = 8000
    const val MAX_SHORT = 160

    private val KEY = stringPreferencesKey("sermon_notes")

    fun serialize(list: List<SermonNote>): String = JSONArray().also { a ->
        list.forEach { n ->
            a.put(JSONObject().apply {
                put("id", n.id); put("d", n.date); put("t", n.title); put("s", n.speaker); put("c", n.church)
                put("p", n.passages); put("n", n.notes); put("k", n.takeaway); put("r", n.prayer)
                put("ca", n.createdAt); put("ua", n.updatedAt)
            })
        }
    }.toString()

    fun parse(raw: String?): List<SermonNote> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").ifBlank { return@mapNotNull null }
                SermonNote(
                    id = id, date = o.optString("d"), title = o.optString("t"), speaker = o.optString("s"), church = o.optString("c"),
                    passages = o.optString("p"), notes = o.optString("n"), takeaway = o.optString("k"), prayer = o.optString("r"),
                    createdAt = o.optLong("ca"), updatedAt = o.optLong("ua")
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    /** Field limits applied before saving. */
    fun clean(n: SermonNote): SermonNote = n.copy(
        title = n.title.trim().take(MAX_SHORT), speaker = n.speaker.trim().take(MAX_SHORT), church = n.church.trim().take(MAX_SHORT),
        passages = n.passages.trim().take(600), notes = n.notes.trimEnd().take(MAX_FIELD),
        takeaway = n.takeaway.trimEnd().take(MAX_FIELD), prayer = n.prayer.trimEnd().take(MAX_FIELD)
    )

    /** [list] with [n] saved: replaced in place if it exists, otherwise added first; blank notes are removed. Newest first. */
    fun upsert(list: List<SermonNote>, n: SermonNote): List<SermonNote> {
        val c = clean(n)
        val rest = list.filterNot { it.id == c.id }
        return (if (c.isBlank) rest else listOf(c) + rest)
            .sortedWith(compareByDescending<SermonNote> { it.date }.thenByDescending { it.createdAt })
            .take(MAX_NOTES)
    }

    fun search(list: List<SermonNote>, q: String): List<SermonNote> {
        val t = q.trim().lowercase()
        if (t.isEmpty()) return list
        return list.filter { n -> listOf(n.title, n.speaker, n.church, n.passages, n.notes, n.takeaway, n.prayer).any { it.lowercase().contains(t) } }
    }

    fun dayLabel(ymd: String): String {
        val p = ymd.split("-")
        val y = p.getOrNull(0)?.toIntOrNull() ?: return ymd
        val m = p.getOrNull(1)?.toIntOrNull() ?: return ymd
        val d = p.getOrNull(2)?.toIntOrNull() ?: return ymd
        val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        return if (m in 1..12) "${months[m - 1]} $d, $y" else ymd
    }

    fun flow(ctx: Context): Flow<List<SermonNote>> = ctx.holyDataStore.data.map { parse(it[KEY]) }

    suspend fun save(ctx: Context, n: SermonNote) {
        ctx.holyDataStore.edit { p -> p[KEY] = serialize(upsert(parse(p[KEY]), n)) }
    }

    suspend fun delete(ctx: Context, id: String) {
        ctx.holyDataStore.edit { p -> p[KEY] = serialize(parse(p[KEY]).filterNot { it.id == id }) }
    }

    /** For tests and the data export: the stored list from raw preferences. */
    fun from(p: Preferences): List<SermonNote> = parse(p[KEY])
}

/** What the reading-together screens show. */
data class ReadingTogetherUiState(
    val loading: Boolean = true,
    val groups: List<Pair<String, ReadingGroupDoc>> = emptyList(),
    val selectedId: String = "",
    val group: ReadingGroupDoc? = null,
    val members: List<Pair<String, ReadingMemberDoc>> = emptyList(),
    /** The day whose reflections are showing, and those reflections. */
    val notesDay: Int = 0,
    val notes: List<Pair<String, ReadingNoteDoc>> = emptyList(),
    val busy: Boolean = false
)

/** What the church screens show. */
data class ChurchUiState(
    val loading: Boolean = true,
    /** Only the person who bought a Church plan can start a church space. */
    val canStart: Boolean = false,
    val churches: List<Pair<String, ChurchDoc>> = emptyList(),
    val selectedId: String = "",
    val church: ChurchDoc? = null,
    val members: List<Pair<String, ChurchMemberDoc>> = emptyList(),
    val sermons: List<Pair<String, SermonDoc>> = emptyList(),
    val busy: Boolean = false,
    /** The linked church plan, once read (null while there is none or it hasn't loaded). */
    val plan: ChurchPlanInfo? = null,
    /** My own "check on me" choice; for leaders, everyone's who opted in. */
    val myCare: ChurchCareDoc? = null,
    val care: List<Pair<String, ChurchCareDoc>> = emptyList(),
    /** Care buddy pairings this account can see: their own, or all of them for a leader. */
    val buddies: List<Pair<String, CareBuddyDoc>> = emptyList(),
    /** The squares of the prayer-walk map that have been walked. */
    val prayerSquares: List<Pair<String, PrayerSquareDoc>> = emptyList()
)
