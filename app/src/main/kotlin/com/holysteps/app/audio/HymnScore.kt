package com.holysteps.app.audio

// ═══════════════════════════════════════════════════════════════════════════════
// Hymn melodies as data, and a plain-Kotlin arranger that picks a chord for each bar. No Android here, so all of it
// is unit-tested. The melodies are old public-domain tunes (see HymnData); the arrangement is ours.
//
// Notation, one note after another, separated by spaces:
//   [accidental] letter [octave marks] length      e.g.  G24  ^F12  d6  B,12  z12
//   accidental: ^ sharp, _ flat, = natural   (anything else in the key comes from the key signature)
//   letter:     C D E F G A B = the octave from middle C up; c d e ... = the octave above; , lowers an octave, ' raises
//   length:     in "ticks", 12 to a quarter note (so an eighth is 6, a half note is 24, a dotted quarter is 18)
//   z = a rest, a trailing - ties the note to the next one of the same pitch, | marks a bar line.
// A short first bar (a pickup) is allowed.
// ═══════════════════════════════════════════════════════════════════════════════

const val TICKS_PER_QUARTER = 12

class ScoreNote(val midi: Int, val startTick: Int, val lengthTicks: Int)

class Bar(val startTick: Int, val endTick: Int, val notes: List<ScoreNote>)

class Score(val notes: List<ScoreNote>, val bars: List<Bar>, val totalTicks: Int)

/** Sharps/flats of a major key as semitone offsets for each letter (C=0 .. B=6 by letter index C D E F G A B). */
private val KEY_SIGNATURES: Map<String, IntArray> = run {
    fun sig(vararg adj: Pair<Char, Int>): IntArray {
        val a = IntArray(7)
        for ((letter, d) in adj) a["CDEFGAB".indexOf(letter)] = d
        return a
    }
    mapOf(
        "C" to sig(),
        "G" to sig('F' to 1),
        "D" to sig('F' to 1, 'C' to 1),
        "A" to sig('F' to 1, 'C' to 1, 'G' to 1),
        "F" to sig('B' to -1),
        "Bb" to sig('B' to -1, 'E' to -1),
        "Eb" to sig('B' to -1, 'E' to -1, 'A' to -1),
        "Ab" to sig('B' to -1, 'E' to -1, 'A' to -1, 'D' to -1)
    )
}

private val NATURAL_PC = intArrayOf(0, 2, 4, 5, 7, 9, 11)    // C D E F G A B

/** The pitch class (0..11) of a major key's tonic. */
fun tonicPitchClass(key: String): Int = when (key) {
    "C" -> 0; "G" -> 7; "D" -> 2; "A" -> 9; "F" -> 5; "Bb" -> 10; "Eb" -> 3; "Ab" -> 8
    else -> throw IllegalArgumentException("Unsupported key $key")
}

/** Parses [notation] in [key] into notes and bars; throws IllegalArgumentException on anything it doesn't understand. */
fun parseScore(notation: String, key: String): Score {
    val sig = KEY_SIGNATURES[key] ?: throw IllegalArgumentException("Unsupported key $key")
    val raw = ArrayList<Triple<Int, Int, Boolean>>()          // midi (or -1 for a rest), length, tied to the next
    val barCuts = ArrayList<Int>()                              // the tick at which each bar line falls
    var rawTick = 0
    for (token in notation.trim().split(Regex("\\s+"))) {
        if (token.isEmpty()) continue
        if (token == "|") { barCuts.add(rawTick); continue }
        var t = token
        val tied = t.endsWith("-")
        if (tied) t = t.dropLast(1)
        if (t.startsWith("z")) {
            val len = t.drop(1).toIntOrNull()?.takeIf { it > 0 } ?: throw IllegalArgumentException("Bad rest '$token'")
            raw.add(Triple(-1, len, false))
            rawTick += len
            continue
        }
        var i = 0
        var accidental: Int? = null
        when (t.getOrNull(0)) { '^' -> { accidental = 1; i++ }; '_' -> { accidental = -1; i++ }; '=' -> { accidental = 0; i++ } }
        val letter = t.getOrNull(i) ?: throw IllegalArgumentException("Bad note '$token'")
        i++
        val upper = letter.uppercaseChar()
        val idx = "CDEFGAB".indexOf(upper)
        if (idx < 0) throw IllegalArgumentException("Bad note '$token'")
        var octave = if (letter.isLowerCase()) 5 else 4
        while (i < t.length && (t[i] == ',' || t[i] == '\'')) { octave += if (t[i] == '\'') 1 else -1; i++ }
        val len = t.substring(i).toIntOrNull()?.takeIf { it > 0 } ?: throw IllegalArgumentException("Bad length in '$token'")
        val midi = 12 * (octave + 1) + NATURAL_PC[idx] + (accidental ?: sig[idx])
        raw.add(Triple(midi, len, tied))
        rawTick += len
    }
    // Join tied notes of the same pitch.
    val joined = ArrayList<Triple<Int, Int, Boolean>>()
    for (n in raw) {
        val prev = joined.lastOrNull()
        if (prev != null && prev.third && prev.first == n.first && n.first >= 0) {
            joined[joined.size - 1] = Triple(prev.first, prev.second + n.second, n.third)
        } else joined.add(n)
    }
    val notes = ArrayList<ScoreNote>()
    var tick = 0
    for (n in joined) {
        if (n.first >= 0) notes.add(ScoreNote(n.first, tick, n.second))
        tick += n.second
    }
    // Bars: split at the bar lines as written (a tied note belongs to the bar where it starts).
    val cuts = (listOf(0) + barCuts.filter { it in 1 until tick } + listOf(tick)).distinct().sorted()
    val bars = cuts.zipWithNext().filter { it.second > it.first }.map { (a, b) ->
        Bar(a, b, notes.filter { it.startTick >= a && it.startTick < b })
    }
    return Score(notes, bars, tick)
}

// ── Arranging ────────────────────────────────────────────────────────────────

class ChordChoice(val startTick: Int, val endTick: Int, val rootPc: Int, val minor: Boolean) {
    val pitchClasses: IntArray get() = intArrayOf(rootPc, (rootPc + if (minor) 3 else 4) % 12, (rootPc + 7) % 12)
}

/** Diatonic triads of a major key: semitones above the tonic, whether minor, and a small bias for the common ones. */
private val DEGREES = listOf(
    Triple(0, false, 0.08),   // I
    Triple(7, false, 0.07),   // V
    Triple(5, false, 0.06),   // IV
    Triple(9, true, 0.04),    // vi
    Triple(2, true, 0.03),    // ii
    Triple(4, true, 0.00)     // iii
)

/**
 * One chord for each bar: the diatonic triad that holds the most of the bar's melody (notes that start the bar count
 * more, and notes outside the chord count against it). A short pickup bar shares the chord of the bar after it, and
 * the last bar always rests on the tonic chord.
 */
fun arrange(score: Score, key: String): List<ChordChoice> {
    val tonic = tonicPitchClass(key)
    if (score.bars.isEmpty()) return emptyList()
    val barLen = score.bars.maxOf { it.endTick - it.startTick }
    // Merge a short pickup into the bar that follows it.
    val windows = ArrayList<Triple<Int, Int, List<ScoreNote>>>()
    score.bars.forEachIndexed { i, b ->
        if (i == 0 && score.bars.size > 1 && (b.endTick - b.startTick) < barLen / 2) {
            val next = score.bars[1]
            windows.add(Triple(b.startTick, next.endTick, b.notes + next.notes))
        } else if (!(i == 1 && score.bars[0].let { (it.endTick - it.startTick) < barLen / 2 })) {
            windows.add(Triple(b.startTick, b.endTick, b.notes))
        }
    }
    val out = ArrayList<ChordChoice>()
    windows.forEachIndexed { wi, (start, end, notes) ->
        val last = wi == windows.size - 1
        if (last) { out.add(ChordChoice(start, end, tonic, false)); return@forEachIndexed }
        val total = notes.sumOf { it.lengthTicks }.coerceAtLeast(1).toDouble()
        var best: ChordChoice? = null
        var bestScore = Double.NEGATIVE_INFINITY
        for ((semis, minor, bias) in DEGREES) {
            val root = (tonic + semis) % 12
            val chord = ChordChoice(start, end, root, minor)
            val pcs = chord.pitchClasses
            var inside = 0.0
            var outside = 0.0
            for (n in notes) {
                val w = n.lengthTicks * (if (n.startTick == start) 1.5 else 1.0)
                if (n.midi % 12 in pcs) inside += w else outside += w
            }
            val s = inside - 0.6 * outside + bias * total
            if (s > bestScore + 1e-9) { bestScore = s; best = chord }
        }
        out.add(best!!)
    }
    return out
}
