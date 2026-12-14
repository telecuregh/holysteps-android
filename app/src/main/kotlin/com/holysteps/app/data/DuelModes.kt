package com.holysteps.app.data

import android.content.Context
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr

// ════════════════════════════════════════════════════════════════════════════
// The kinds of Scripture Duel. All are played live, head to head, with the same matchmaking and the same Firestore
// documents (AppViewModel duel functions, firestore.rules /duels). iPhone: DuelModes.swift, kept the same.
//  - Fill the Gap, the first duel: type the 3 missing words of a verse. 3 rounds; a right word is a point and the
//    faster answer gets one more.
//  - The others are multiple choice, QuizUp style: 5 rounds of 15 seconds. A right answer is 5 points plus up to 5
//    for speed, and the last round counts double. A round's answer travels in blankedWords[0], so the rules check
//    every kind the same way (an answer is right or wrong: 0 or 1).
// People are only matched with someone who picked the same kind.
// ════════════════════════════════════════════════════════════════════════════

enum class DuelMode(val id: String, val title: String, val blurb: String, val rounds: Int) {
    BLANKS("blanks", "Fill the Gap", "Type the 3 missing words of a verse.", 3),
    WHERE("where", "Where Is It Found?", "See a verse and pick where it's found.", 5),
    FINISH("finish", "Finish the Verse", "Pick the words that complete the verse.", 5),
    QUIZ("quiz", "Bible Quiz", "Questions from Genesis to Revelation.", 5),
    BOOKS("books", "Books of the Bible", "Know your way around all 66 books.", 5),
    MIX("mix", "Surprise Mix", "A different kind of question every round.", 5);

    companion object {
        fun of(id: String?): DuelMode = values().firstOrNull { it.id == id } ?: BLANKS
    }
}

/** A well-known verse for the duels: the King James and Reina-Valera 1909 text exactly as in the app's Bibles. */
data class DuelVerse(val id: String, val ref: String, val esRef: String, val en: String, val es: String)

object DuelContent {
    /** Seconds to answer a choice round. */
    const val SECONDS = 15
    /**
     * Written in the queue: apps that know the duel kinds and the bigger verse list. iPhone writes 2 and has the list.
     * Android apps before this one also wrote 2 but had no verse list (duel_verses.json was never bundled), so they
     * couldn't show a verse round: Android now writes 3, and makes verse rounds only for a 3 or more (an iPhone still
     * makes them for this app, which can now show them).
     */
    const val VERSION = 3
    val CHOICE_KINDS = listOf("where", "finish", "quiz", "books")

    val BOOKS = listOf(
        "Genesis", "Exodus", "Leviticus", "Numbers", "Deuteronomy", "Joshua", "Judges", "Ruth", "1 Samuel", "2 Samuel",
        "1 Kings", "2 Kings", "1 Chronicles", "2 Chronicles", "Ezra", "Nehemiah", "Esther", "Job", "Psalms", "Proverbs",
        "Ecclesiastes", "Song of Solomon", "Isaiah", "Jeremiah", "Lamentations", "Ezekiel", "Daniel", "Hosea", "Joel", "Amos",
        "Obadiah", "Jonah", "Micah", "Nahum", "Habakkuk", "Zephaniah", "Haggai", "Zechariah", "Malachi",
        "Matthew", "Mark", "Luke", "John", "Acts", "Romans", "1 Corinthians", "2 Corinthians", "Galatians", "Ephesians",
        "Philippians", "Colossians", "1 Thessalonians", "2 Thessalonians", "1 Timothy", "2 Timothy", "Titus", "Philemon",
        "Hebrews", "James", "1 Peter", "2 Peter", "1 John", "2 John", "3 John", "Jude", "Revelation"
    )
    private const val NT_START = 39   // Matthew

    const val FIRST = "Which of these books comes first in the Bible?"
    const val LAST = "Which of these books comes last in the Bible?"
    const val IN_NT = "Which of these books is in the New Testament?"
    const val IN_OT = "Which of these books is in the Old Testament?"

    @Volatile private var versesCache: List<DuelVerse>? = null
    @Volatile private var quizEsCache: Map<String, List<String>>? = null

    /**
     * The duel verses: the 178 of the bundled duel_pool_v1.json (the same ids and text as iPhone's duel_verses.json,
     * which Android never had; without them every "Where is it found?" and "Finish the verse" round became a quiz
     * question, and a verse round an iPhone made showed an empty card).
     */
    fun verses(ctx: Context): List<DuelVerse> = versesCache
        ?: DuelPoolAsset.get(ctx)?.let { versesFrom(it) }.orEmpty().also { if (it.isNotEmpty()) versesCache = it }

    fun verse(ctx: Context, id: String): DuelVerse? = verses(ctx).firstOrNull { it.id == id }

    /** Pure: the duel verses of a pool. */
    internal fun versesFrom(pool: DcPool): List<DuelVerse> = pool.verses.map { DuelVerse(it.id, it.ref, it.esRef, it.en, it.es) }

    /** Pure: the Spanish of each quiz question of a pool: English question → [question, answer, wrong 1, wrong 2, wrong 3]. */
    internal fun quizSpanishFrom(pool: DcPool): Map<String, List<String>> = pool.quiz.filter { it.es.size == 5 }.associate { it.q to it.es }

    /** The Spanish of each quiz question (from the bundled pool, as iPhone's quiz_es.json). */
    private fun quizSpanish(ctx: Context): Map<String, List<String>> = quizEsCache
        ?: DuelPoolAsset.get(ctx)?.let { quizSpanishFrom(it) }.orEmpty().also { if (it.isNotEmpty()) quizEsCache = it }

    /** A quiz question, or one of its answers, in the player's language (the duel keeps the English). */
    fun quizText(ctx: Context, question: String, english: String): String {
        if (!I18n.spanish) return english
        val es = quizSpanish(ctx)[question] ?: return english
        if (english == question) return es.getOrElse(0) { english }
        val q = BibleQuiz.ALL.firstOrNull { it.question == question } ?: return english
        val i = (listOf(q.answer) + q.wrong).indexOf(english)
        return if (i >= 0) es.getOrElse(i + 1) { english } else english
    }

    fun verseText(v: DuelVerse): String = if (I18n.spanish && v.es.isNotBlank()) v.es else v.en
    fun verseRef(v: DuelVerse): String = if (I18n.spanish && v.esRef.isNotBlank()) v.esRef else v.ref

    /** A verse cut in two at the pause nearest its middle (a comma, semicolon or colon), else between words. */
    fun split(text: String): Pair<String, String> {
        val words = text.split(" ")
        if (words.size < 6) return text to ""
        val mid = text.length / 2
        var best = -1
        var bestGap = Int.MAX_VALUE
        var pos = 0
        for (i in 0 until words.size - 1) {
            pos += words[i].length + 1
            val left = i + 1
            if (left < 3 || words.size - left < 3) continue
            val pause = words[i].endsWith(",") || words[i].endsWith(";") || words[i].endsWith(":")
            val gap = kotlin.math.abs(pos - mid) - if (pause) 1000 else 0
            if (gap < bestGap) { bestGap = gap; best = left }
        }
        if (best < 0) return text to ""
        return words.take(best).joinToString(" ") to words.drop(best).joinToString(" ")
    }

    /** Points for a choice round: 5 for a right answer and up to 5 more for speed; the last round counts double. */
    fun points(correct: Boolean, elapsedMs: Long, last: Boolean): Int {
        if (!correct) return 0
        val bonus = (5 - (elapsedMs.coerceAtLeast(0L) / 3000L).toInt()).coerceIn(0, 5)
        return (5 + bonus) * if (last) 2 else 1
    }

    /** What a choice round asks, in the player's language: a short heading and the question itself. */
    fun question(ctx: Context, r: DuelRoundDoc): Pair<String, String> = when (r.kind) {
        "where" -> tr("Where is this verse found?") to (verse(ctx, r.verseId)?.let { "“${verseText(it)}”" } ?: "")
        "finish" -> tr("Finish the verse") to (verse(ctx, r.verseId)?.let { "“${split(verseText(it)).first} …”" } ?: "")
        "quiz" -> tr("Bible Quiz") to quizText(ctx, r.prompt, r.prompt)
        else -> tr("Books of the Bible") to tr(r.prompt)
    }

    /** One answer of a choice round, as the player sees it. */
    fun option(ctx: Context, r: DuelRoundDoc, option: String): String = when (r.kind) {
        "where" -> verse(ctx, option)?.let { verseRef(it) } ?: option
        "finish" -> verse(ctx, option)?.let { "… " + split(verseText(it)).second } ?: option
        "quiz" -> quizText(ctx, r.prompt, option)
        else -> tr(option)
    }

    /** The rounds of a new duel. [bigPool]: both players' apps know the bigger verse list (otherwise Fill the Gap
     *  keeps to the 21 verses every app has). */
    fun buildRounds(ctx: Context, mode: DuelMode, bigPool: Boolean): List<DuelRoundDoc> = roundsFrom(verses(ctx), mode, bigPool)

    /** Pure: [buildRounds] from the verse list. Verse rounds ("where", "finish") only when both phones have the list
     *  ([bigPool]); otherwise those rounds are quiz questions, which every app can show. */
    internal fun roundsFrom(pool: List<DuelVerse>, mode: DuelMode, bigPool: Boolean): List<DuelRoundDoc> {
        if (mode == DuelMode.BLANKS) {
            val src = if (bigPool && pool.size >= 20) pool.map { it.id to it.en }
                else MEMORY_VERSES.filter { !it.premium }.map { it.id to it.text }
            return src.shuffled().take(mode.rounds).map { (id, text) -> blanksRound(id, text) }
        }
        val kinds = when (mode) {
            DuelMode.MIX -> (CHOICE_KINDS.shuffled() + CHOICE_KINDS.random()).take(mode.rounds)
            else -> List(mode.rounds) { mode.id }
        }
        val usedVerses = mutableSetOf<String>()
        val usedQuiz = mutableSetOf<Int>()
        return kinds.map { k ->
            when {
                (k == "where" || k == "finish") && (!bigPool || pool.size < 8) -> quizRound(usedQuiz)
                k == "where" -> whereRound(pool, usedVerses)
                k == "finish" -> finishRound(pool, usedVerses)
                k == "quiz" -> quizRound(usedQuiz)
                else -> booksRound()
            }
        }
    }

    private const val STRIP = ",.;:'\"?!’‘"

    private fun blanksRound(id: String, text: String): DuelRoundDoc {
        val words = text.split(" ")
        val eligible = words.indices.filter { words[it].trim(*STRIP.toCharArray()).length > 3 }
        val pickFrom = if (eligible.size >= DUEL_BLANKS_PER_VERSE) eligible else words.indices.toList()
        val blankIdx = pickFrom.shuffled().take(DUEL_BLANKS_PER_VERSE).sorted()
        return DuelRoundDoc(verseId = id, blankedWords = blankIdx.map { words[it].trim(*STRIP.toCharArray()) })
    }

    private fun choice(kind: String, verseId: String, prompt: String, options: List<String>, answer: String) =
        DuelRoundDoc(verseId = verseId, blankedWords = listOf(answer), kind = kind, prompt = prompt, options = options)

    private fun whereRound(pool: List<DuelVerse>, used: MutableSet<String>): DuelRoundDoc {
        val v = pool.filter { it.id !in used }.ifEmpty { pool }.random().also { used += it.id }
        val book = v.ref.substringBeforeLast(' ')
        // One wrong answer from the same book when there is one, so the book alone doesn't give it away.
        val sameBook = pool.filter { it.id != v.id && it.ref.substringBeforeLast(' ') == book }.shuffled().take(1)
        val others = (sameBook + pool.filter { it.id != v.id && it !in sameBook }.shuffled()).take(3)
        return choice("where", v.id, "", (others.map { it.id } + v.id).shuffled(), v.id)
    }

    private fun goodSplit(v: DuelVerse) =
        split(v.en).second.isNotBlank() && (v.es.isBlank() || split(v.es).second.isNotBlank())

    private fun finishRound(pool: List<DuelVerse>, used: MutableSet<String>): DuelRoundDoc {
        val ok = pool.filter { goodSplit(it) }.ifEmpty { pool }
        val v = ok.filter { it.id !in used }.ifEmpty { ok }.random().also { used += it.id }
        val others = ok.filter { it.id != v.id }.shuffled().take(3)
        return choice("finish", v.id, "", (others.map { it.id } + v.id).shuffled(), v.id)
    }

    private fun quizRound(used: MutableSet<Int>): DuelRoundDoc {
        val all = BibleQuiz.ALL
        val i = all.indices.filter { it !in used }.ifEmpty { all.indices.toList() }.random().also { used += it }
        val q = all[i]
        return choice("quiz", "", q.question, (q.wrong + q.answer).shuffled(), q.answer)
    }

    private fun booksRound(): DuelRoundDoc = when ((0..3).random()) {
        0 -> BOOKS.indices.shuffled().take(4).let { four -> choice("books", "", FIRST, four.map { BOOKS[it] }, BOOKS[four.min()]) }
        1 -> BOOKS.indices.shuffled().take(4).let { four -> choice("books", "", LAST, four.map { BOOKS[it] }, BOOKS[four.max()]) }
        2 -> {
            val nt = (NT_START until BOOKS.size).random()
            val ot = (0 until NT_START).shuffled().take(3)
            choice("books", "", IN_NT, (ot + nt).shuffled().map { BOOKS[it] }, BOOKS[nt])
        }
        else -> {
            val ot = (0 until NT_START).random()
            val nt = (NT_START until BOOKS.size).shuffled().take(3)
            choice("books", "", IN_OT, (nt + ot).shuffled().map { BOOKS[it] }, BOOKS[ot])
        }
    }
}
