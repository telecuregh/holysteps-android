package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

// ════════════════════════════════════════════════════════════════════════════
// Shareable Scripture Duel challenges (DUEL-CHALLENGE-CONTRACT.md v1.0). Pure: no Android, so DuelChallengeTest runs
// every shared vector on a computer. iPhone: Screens/DuelChallenge.swift, kept the same.
//
// A challenge is a 12-character code. The rounds are NOT stored anywhere: every phone derives the same rounds from the
// code, the mode and the frozen pool file (assets/duel_pool_v1.json) with SplitMix64. The server (Firestore `dc/{cid}`)
// holds a mode, a size, a count, times and a random hash; names are sealed with a key made from the code. Teens
// (13-17) do not take part in this version: the screens refuse them (owner decision, contract section 12 fallback).
// ════════════════════════════════════════════════════════════════════════════

/** One verse of the frozen pool (the King James and Reina-Valera 1909 text exactly as the app's Bibles have it). */
data class DcVerse(
    val id: String, val ref: String, val esRef: String, val book: String, val en: String, val es: String,
    val enA: String, val enB: String, val esA: String, val esB: String, val ok: Boolean, val elig: List<Int>,
)

/** One quiz question: the English and its Spanish (`es` = question, answer, 3 wrong; empty when there is none). */
data class DcQuiz(val q: String, val a: String, val w: List<String>, val r: String, val es: List<String>)

/** The frozen pool, parsed from duel_pool_v1.json. The array order is the pool order used everywhere. */
class DcPool(val pv: Int, val verses: List<DcVerse>, val quiz: List<DcQuiz>, val books: List<String>) {
    private val byId: Map<String, DcVerse> = verses.associateBy { it.id }
    fun verse(id: String?): DcVerse? = id?.let { byId[it] }
}

/** One derived round. Never stored and never sent. [blank]: the word positions of `en.split(" ")` that are hidden. */
data class DcRound(
    val i: Int, val kind: String, val verseId: String? = null, val blank: List<Int> = emptyList(),
    val quizIndex: Int? = null, val prompt: String? = null, val options: List<String> = emptyList(), val answer: String = "",
)

/** One round's outcome on this phone, as kept in the local store: right answers (words for blanks), time, points. */
data class DcAnswer(val c: Int, val ms: Long, val p: Int)

/** A challenge read from `dc/{cid}`: [expMs] is its `exp`; [hostName] is the sealed creator name (may be empty). */
data class DcChallenge(val cid: String, val mode: String, val pv: Int, val max: Int, val players: Int, val expMs: Long, val hostName: String)

/** A link or typed code, parsed: the normalized [code] and the sharer's ref code ([ref], may be empty). */
data class DcLink(val code: String, val ref: String)

/** What the phone writes for one challenge, as plain fields (the repository adds the Firestore Timestamp `exp`). */
object DuelChallenge {
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val CODE_LEN = 12
    const val POOL_VERSION = 1
    const val POOL_ASSET = "duel_pool_v1.json"
    const val POOL_SHA256 = "ddd996317b4b6b7327b84c42b215a2fb0bb12076bc641dcdf527e6a6ec346f4d"
    const val HOST = "holysteps.org"
    const val LINK_BASE = "https://holysteps.org/duel#d="
    const val OPEN_DAYS = 7
    const val CHOICE_SECONDS = 15
    const val BLANKS_SECONDS = 60
    const val MAX_NAME = 20
    val SIZES = listOf(5, 10, 20, 50)
    const val DEFAULT_SIZE = 20
    /** Client caps (6.1): created per 24 hours, and open at once. */
    const val MAX_CREATED_PER_DAY = 5
    const val MAX_OPEN = 10
    const val STORE_MAX = 30

    val MODES = listOf("blanks", "where", "finish", "quiz", "books", "mix")
    private val KINDS = listOf("where", "finish", "quiz", "books")
    private val random = SecureRandom()

    // ── Code ─────────────────────────────────────────────────────────────────

    fun newCode(): String = (1..CODE_LEN).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    /** Uppercase, with "-", spaces and "_" removed. Never "fixes" a letter. */
    fun normalize(input: String?): String =
        input.orEmpty().uppercase(Locale.ROOT).filter { it != '-' && it != ' ' && it != '_' && !it.isWhitespace() }

    fun isValidCode(code: String): Boolean = code.length == CODE_LEN && code.all { it in ALPHABET }

    /** K7M2-QX9H-TW4P */
    fun display(code: String): String = code.chunked(4).joinToString("-")

    // ── Derived values (2.3) ─────────────────────────────────────────────────

    private fun sha(s: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
    private fun hex(b: ByteArray): String = b.joinToString("") { "%02x".format(it) }

    fun cid(code: String): String = hex(sha("hs-duel-id-v1|$code")).take(20)
    fun pid(cid: String, playerToken: String): String = hex(sha("hs-duel-player-v1|$cid|$playerToken")).take(24)
    fun ah(creatorToken: String): String = hex(sha(creatorToken))
    /** The Firestore path every sealed box of this challenge is bound to (AAD). */
    fun docPath(cid: String) = "dc/$cid"
    fun resultPath(cid: String, pid: String) = "dc/$cid/results/$pid"
    /** The sealing key's document id: PairCrypto.key(code, keyDoc(cid)). */
    fun keyDoc(cid: String) = "dc/$cid"

    /** First 8 bytes of SHA-256("hs-duel-seed-v1|pv|mode|code"), big-endian, as the unsigned 64-bit value in a Long. */
    fun seed(pv: Int, mode: String, code: String): Long {
        val h = sha("hs-duel-seed-v1|$pv|$mode|$code")
        var v = 0L
        for (i in 0 until 8) v = (v shl 8) or (h[i].toLong() and 0xFF)
        return v
    }

    fun seedHex(pv: Int, mode: String, code: String): String = hex(sha("hs-duel-seed-v1|$pv|$mode|$code")).take(16)

    /** base64url of 32 random bytes, no padding: 43 characters. Stays on the phone. */
    fun newToken(): String {
        val b = ByteArray(32); random.nextBytes(b)
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    }

    // ── SplitMix64 (3.2) ─────────────────────────────────────────────────────

    class SplitMix64(seed: Long) {
        private var state = seed
        fun next(): Long {
            state += -0x61c8864680b583ebL            // 0x9E3779B97F4A7C15
            var z = state
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L   // 0xBF58476D1CE4E5B9
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L   // 0x94D049BB133111EB
            return z xor (z ushr 31)
        }
        /** 31 random bits, then modulo. n >= 1. */
        fun below(n: Int): Int = ((next() ushr 33) % n).toInt()
        /** Fisher-Yates over a copy. A list of size 0 or 1 makes no call. */
        fun <T> shuffle(list: List<T>): List<T> {
            val a = list.toMutableList()
            for (i in a.size - 1 downTo 1) {
                val j = below(i + 1)
                val t = a[i]; a[i] = a[j]; a[j] = t
            }
            return a
        }
        fun <T> pick(list: List<T>): T = list[below(list.size)]
    }

    // ── Pool (3.1) ───────────────────────────────────────────────────────────

    fun parsePool(json: String): DcPool {
        val o = JSONObject(json)
        val vs = o.getJSONArray("verses")
        val verses = List(vs.length()) { k ->
            val v = vs.getJSONObject(k)
            val elig = v.getJSONArray("elig")
            DcVerse(v.getString("id"), v.getString("ref"), v.optString("esRef"), v.getString("book"), v.getString("en"), v.optString("es"),
                v.getString("enA"), v.getString("enB"), v.optString("esA"), v.optString("esB"), v.getBoolean("ok"), List(elig.length()) { elig.getInt(it) })
        }
        val qs = o.getJSONArray("quiz")
        val quiz = List(qs.length()) { k ->
            val q = qs.getJSONObject(k)
            DcQuiz(q.getString("q"), q.getString("a"), strings(q.getJSONArray("w")), q.optString("r"), strings(q.optJSONArray("es")))
        }
        return DcPool(o.getInt("pv"), verses, quiz, strings(o.getJSONArray("books")))
    }

    private fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else List(a.length()) { a.getString(it) }

    fun sha256Hex(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))

    // ── Rounds (3.3, 3.4) ────────────────────────────────────────────────────

    fun roundCount(mode: String): Int = if (mode == "blanks") 3 else 5

    fun rounds(pool: DcPool, mode: String, code: String): List<DcRound> {
        val rng = SplitMix64(seed(pool.pv, mode, code))
        val v = pool.verses; val q = pool.quiz; val b = pool.books
        val usedV = HashSet<Int>(); val usedQ = HashSet<Int>()
        val out = ArrayList<DcRound>()

        fun where(i: Int): DcRound {
            val c = v.indices.filter { it !in usedV }.ifEmpty { v.indices.toList() }
            val vi = rng.pick(c); usedV += vi
            val same = v.indices.filter { it != vi && v[it].book == v[vi].book }
            val a = rng.shuffle(same).take(1)
            val rest = v.indices.filter { it != vi && it !in a }
            val bb = rng.shuffle(rest).take(3 - a.size)
            val opts = rng.shuffle(a + bb + listOf(vi))
            return DcRound(i, "where", verseId = v[vi].id, options = opts.map { v[it].id }, answer = v[vi].id)
        }
        fun finish(i: Int): DcRound {
            val ok = v.indices.filter { v[it].ok }.ifEmpty { v.indices.toList() }
            val c = ok.filter { it !in usedV }.ifEmpty { ok }
            val vi = rng.pick(c); usedV += vi
            val others = rng.shuffle(ok.filter { it != vi }).take(3)
            val opts = rng.shuffle(others + listOf(vi))
            return DcRound(i, "finish", verseId = v[vi].id, options = opts.map { v[it].id }, answer = v[vi].id)
        }
        fun quiz(i: Int): DcRound {
            val c = q.indices.filter { it !in usedQ }.ifEmpty { q.indices.toList() }
            val qi = rng.pick(c); usedQ += qi
            val item = q[qi]
            return DcRound(i, "quiz", quizIndex = qi, prompt = item.q, options = rng.shuffle(item.w + listOf(item.a)), answer = item.a)
        }
        fun books(i: Int): DcRound {
            when (rng.below(4)) {
                0 -> { val f = rng.shuffle((0 until 66).toList()).take(4)
                    return DcRound(i, "books", prompt = FIRST, options = f.map { b[it] }, answer = b[f.min()]) }
                1 -> { val f = rng.shuffle((0 until 66).toList()).take(4)
                    return DcRound(i, "books", prompt = LAST, options = f.map { b[it] }, answer = b[f.max()]) }
                2 -> { val nt = 39 + rng.below(27); val ot = rng.shuffle((0 until 39).toList()).take(3)
                    val o = rng.shuffle(ot + listOf(nt))
                    return DcRound(i, "books", prompt = IN_NT, options = o.map { b[it] }, answer = b[nt]) }
                else -> { val ot = rng.below(39); val nt = rng.shuffle((39 until 66).toList()).take(3)
                    val o = rng.shuffle(nt + listOf(ot))
                    return DcRound(i, "books", prompt = IN_OT, options = o.map { b[it] }, answer = b[ot]) }
            }
        }

        if (mode == "blanks") {
            val order = rng.shuffle(v.indices.toList()).take(3)
            order.forEachIndexed { i, vi ->
                val e = rng.shuffle(v[vi].elig).take(3)
                out += DcRound(i, "blanks", verseId = v[vi].id, blank = e.sorted())
            }
        } else {
            val kinds = if (mode == "mix") rng.shuffle(KINDS).let { it + listOf(KINDS[rng.below(4)]) } else List(5) { mode }
            kinds.forEachIndexed { i, k ->
                out += when (k) { "where" -> where(i); "finish" -> finish(i); "quiz" -> quiz(i); else -> books(i) }
            }
        }
        return out
    }

    const val FIRST = "Which of these books comes first in the Bible?"
    const val LAST = "Which of these books comes last in the Bible?"
    const val IN_NT = "Which of these books is in the New Testament?"
    const val IN_OT = "Which of these books is in the Old Testament?"

    // ── Blanks helpers ───────────────────────────────────────────────────────

    private const val STRIP = ",.;:'\"?!’‘"

    /** The verse words with the hidden positions replaced by "_____" (English, always). */
    fun blankedText(en: String, blank: List<Int>): String =
        en.split(" ").mapIndexed { i, w -> if (i in blank) "_____" else w }.joinToString(" ")

    fun originalWord(en: String, index: Int): String = en.split(" ").getOrElse(index) { "" }

    /** A typed word is right when, lowercased and trimmed of punctuation, it equals the original. */
    fun wordRight(typed: String, original: String): Boolean {
        val a = typed.trim().lowercase(Locale.ROOT).trim { it in STRIP }
        val b = original.lowercase(Locale.ROOT).trim { it in STRIP }
        return a.isNotEmpty() && a == b
    }

    // ── Scoring (3.5) ────────────────────────────────────────────────────────

    /** Same numbers as DuelContent.points: 0 if wrong, else (5 + speed bonus 0..5) and the last round counts double. */
    fun choicePoints(correct: Boolean, elapsedMs: Long, last: Boolean): Int {
        if (!correct) return 0
        val bonus = (5 - (elapsedMs.coerceAtLeast(0L) / 3000L).toInt()).coerceIn(0, 5)
        return (5 + bonus) * if (last) 2 else 1
    }

    /** A blanks round: 3 per right word, and a speed bonus of up to 3 when all three are right. Max 12. */
    fun blanksPoints(wordsRight: Int, elapsedMs: Long): Int {
        val w = wordsRight.coerceIn(0, 3)
        return 3 * w + if (w == 3) (3 - (elapsedMs.coerceAtLeast(0L) / 10_000L).toInt()).coerceIn(0, 3) else 0
    }

    fun limitMs(mode: String): Long = (if (mode == "blanks") BLANKS_SECONDS else CHOICE_SECONDS) * 1000L
    fun maxScore(mode: String): Int = if (mode == "blanks") 36 else 60
    fun maxRight(mode: String): Int = if (mode == "blanks") 9 else 5

    /** The same bounds firestore.rules enforces on a result (9.1), so a real result is never refused for being odd. */
    fun plausible(mode: String, s: Int, c: Int, ms: Long): Boolean {
        if (c < 0 || c > maxRight(mode) || s < 0 || s > maxScore(mode)) return false
        return if (mode == "blanks") s >= 3 * c && s <= 4 * c && ms in 8_000L..180_000L
        else s >= 5 * c && s <= 10 * c + 10 && ms in 5_000L..75_000L
    }

    /** The total time as posted: inside the rules' window (a very fast real player is lifted to the floor). */
    fun postedMs(mode: String, ms: Long): Long = if (mode == "blanks") ms.coerceIn(8_000L, 180_000L) else ms.coerceIn(5_000L, 75_000L)

    data class Total(val s: Int, val c: Int, val ms: Long)

    fun total(mode: String, answers: List<DcAnswer>): Total =
        Total(answers.sumOf { it.p }, answers.sumOf { it.c }, answers.sumOf { it.ms.coerceIn(0L, limitMs(mode)) })

    /** Leaderboard order (3.6): score high to low, then time low to high, then posted time. */
    data class Row(val pid: String, val s: Int, val ms: Long, val c: Int, val t: Boolean, val name: String, val at: Long)

    fun sortRows(rows: List<Row>): List<Row> = rows.sortedWith(compareByDescending<Row> { it.s }.thenBy { it.ms }.thenBy { it.at })

    /** The standing of each row: ties share a position only when score and time are equal. */
    fun ranks(sorted: List<Row>): List<Int> {
        val out = ArrayList<Int>()
        sorted.forEachIndexed { i, r -> out += if (i > 0 && sorted[i - 1].s == r.s && sorted[i - 1].ms == r.ms) out[i - 1] else i + 1 }
        return out
    }

    // ── Documents (4.1, 4.2): plaintext fields only; `exp` is added as a Firestore Timestamp by the repository ──────

    val CHALLENGE_KEYS = setOf("v", "mode", "pv", "max", "players", "ah", "box", "at", "exp")
    val RESULT_KEYS = setOf("v", "t", "s", "ms", "c", "box", "hid", "at", "exp")

    fun challengeFields(mode: String, max: Int, ah: String, box: String, atMs: Long, expMs: Long): Map<String, Any> = mapOf(
        "v" to 1, "mode" to mode, "pv" to POOL_VERSION, "max" to max, "players" to 0, "ah" to ah, "box" to box, "at" to atMs, "exp" to expMs,
    )

    fun resultFields(isTeenBand: Boolean, s: Int, ms: Long, c: Int, box: String, atMs: Long, expMs: Long): Map<String, Any> = mapOf(
        "v" to 1, "t" to isTeenBand, "s" to s, "ms" to ms, "c" to c, "box" to box, "hid" to false, "at" to atMs, "exp" to expMs,
    )

    /** A challenge lasts a little under 7 days (the rules ceiling is 7 days; the phone writes an hour short). */
    fun expFor(nowMs: Long): Long = nowMs + OPEN_DAYS * 86_400_000L - 3_600_000L

    // ── Links (2.2) and the Play referrer (7.4) ──────────────────────────────

    private val REF = Regex("^[A-Z0-9]{4,12}$")

    private fun fragmentParams(fragment: String): Map<String, String> = fragment.split('&').mapNotNull { kv ->
        val i = kv.indexOf('='); if (i <= 0) null else kv.substring(0, i) to kv.substring(i + 1)
    }.toMap()

    /** The code (and ref) in a link's fragment, or null. The query is never read. */
    fun fromFragment(fragment: String?): DcLink? {
        val p = fragmentParams(fragment.orEmpty().removePrefix("#"))
        val code = normalize(p["d"])
        if (!isValidCode(code)) return null
        val ref = p["r"].orEmpty().uppercase(Locale.ROOT)
        return DcLink(code, if (REF.matches(ref)) ref else "")
    }

    /**
     * What a person pasted or typed: the full link (also inside a longer message), holysteps://duel#d=..., or the bare
     * code with or without dashes. Anything else is null. A code in a query (`/duel?d=`) is not accepted.
     */
    fun parseLink(text: String?): DcLink? {
        val t = text.orEmpty().trim()
        if (t.isEmpty()) return null
        for (token in t.split(Regex("\\s+"))) {
            val hash = token.indexOf('#')
            if (hash < 0) continue
            val head = token.substring(0, hash).trimEnd('/').lowercase(Locale.ROOT)
            if (head != "https://$HOST/duel" && head != "https://www.$HOST/duel" && head != "holysteps://duel" && head != "http://$HOST/duel") continue
            fromFragment(token.substring(hash + 1))?.let { return it }
        }
        val bare = normalize(t)
        return if (isValidCode(bare) && t.none { it == '#' || it == '/' || it == ':' || it == '=' || it == '?' }) DcLink(bare, "") else null
    }

    fun linkFor(code: String, ref: String = "", ft: String = ""): String =
        LINK_BASE + code + (if (REF.matches(ref)) "&r=$ref" else "") + FaithFamily.ftTail(ft)

    /** The sentence shared with the link (6.2); the link is the same in both languages. */
    fun shareText(code: String, ref: String, spanish: Boolean, ft: String = ""): String =
        (if (spanish) "Te reto a un Duelo de las Escrituras en HolySteps. Las mismas preguntas para todos, juega cuando quieras (abierto 7 días): "
        else "I challenge you to a Scripture Duel on HolySteps. Same questions for everyone, play whenever you like (open for 7 days): ") + linkFor(code, ref, ft)

    private fun decode(s: String) = runCatching { java.net.URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)

    /** The 12-character code in Play's referrer string (`...&dc=CODE&...`), or null. */
    fun codeInReferrer(referrer: String?): String? =
        referrer.orEmpty().split('&').firstOrNull { it.startsWith("dc=") }?.let { normalize(decode(it.removePrefix("dc="))) }?.takeIf { isValidCode(it) }

    /** The referrer string without its `dc` tag, so the code is used once. */
    fun referrerWithoutCode(referrer: String?): String = referrer.orEmpty().split('&').filter { !it.startsWith("dc=") && it.isNotEmpty() }.joinToString("&")

    // ── Names (6.7, 10.3) ────────────────────────────────────────────────────

    sealed class NameCheck {
        data class Ok(val name: String) : NameCheck()
        data class Bad(val message: String) : NameCheck()
    }

    private val IMPERSONATES = Regex(
        "(?iu).*h[o0оοө][l1|iІ][yуү][\\s._*-]*[sѕ$5][tт][eе3][pр][sѕ$5].*|" +
            "(?iu).*\\b(admin|administrator|moderator|mods|staff|official|support|helpdesk|verified)\\b.*", RegexOption.DOT_MATCHES_ALL)

    /** The brand or a staff word (the rules' own `impersonates()`), also with look-alike letters. */
    fun impersonates(name: String): Boolean = IMPERSONATES.matches(name)

    /** An adult's name: trimmed, 1..20 Unicode characters or empty ("Player"), clean, and not passing for the team. */
    fun checkName(raw: String): NameCheck {
        val t = raw.trim()
        if (t.isEmpty()) return NameCheck.Ok("")
        if (t.codePointCount(0, t.length) > MAX_NAME) return NameCheck.Bad("Use up to 20 characters.")
        if (!ContentFilter.isClean(t) || impersonates(t)) return NameCheck.Bad(ContentFilter.MESSAGE)
        return NameCheck.Ok(t)
    }

    fun clipName(raw: String): String {
        val t = raw.trim()
        return if (t.codePointCount(0, t.length) <= MAX_NAME) t else t.substring(0, t.offsetByCodePoints(0, MAX_NAME))
    }

    // ── Who may do what (10.1, owner decision): teens are refused; nothing here for a 13-17 account ───────────────

    fun mayCreate(isTeen: Boolean, flagOn: Boolean) = !isTeen && flagOn
    fun maySee(isTeen: Boolean, flagOn: Boolean) = !isTeen && flagOn
    fun mayPlay(isTeen: Boolean, flagOn: Boolean) = !isTeen && flagOn
    fun mayShare(isTeen: Boolean) = !isTeen

    // ── What the screen is allowed to say about a challenge ──────────────────

    enum class Gate { OPEN, EXPIRED, FULL, NEEDS_UPDATE }

    /** Which state a read challenge is in for a new player. [nowMs] against `exp`; pools newer than ours need an update. */
    fun gate(pv: Int, players: Int, max: Int, expMs: Long, nowMs: Long): Gate = when {
        pv > POOL_VERSION -> Gate.NEEDS_UPDATE
        expMs in 1..nowMs -> Gate.EXPIRED
        players >= max -> Gate.FULL
        else -> Gate.OPEN
    }

    /** "Closes in 3 days" style: whole days left, rounded up, never below 0. */
    fun daysLeft(expMs: Long, nowMs: Long): Int = if (expMs <= nowMs) 0 else (((expMs - nowMs) + 86_399_999L) / 86_400_000L).toInt()
}
