package com.holysteps.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

/** The 66 books in Protestant canon order, by the English names every Bible file in the app uses as keys. */
val CANON_BOOKS: List<String> = listOf(
    "Genesis", "Exodus", "Leviticus", "Numbers", "Deuteronomy", "Joshua", "Judges", "Ruth", "1 Samuel", "2 Samuel",
    "1 Kings", "2 Kings", "1 Chronicles", "2 Chronicles", "Ezra", "Nehemiah", "Esther", "Job", "Psalms", "Proverbs",
    "Ecclesiastes", "Song of Solomon", "Isaiah", "Jeremiah", "Lamentations", "Ezekiel", "Daniel", "Hosea", "Joel", "Amos",
    "Obadiah", "Jonah", "Micah", "Nahum", "Habakkuk", "Zephaniah", "Haggai", "Zechariah", "Malachi", "Matthew", "Mark",
    "Luke", "John", "Acts", "Romans", "1 Corinthians", "2 Corinthians", "Galatians", "Ephesians", "Philippians",
    "Colossians", "1 Thessalonians", "2 Thessalonians", "1 Timothy", "2 Timothy", "Titus", "Philemon", "Hebrews", "James",
    "1 Peter", "2 Peter", "1 John", "2 John", "3 John", "Jude", "Revelation",
)

// ─── Reader text settings ────────────────────────────────────────────────────────────────────────

enum class ReaderFont(val label: String) { SANS("Sans"), SERIF("Serif") }

/** How the Bible reader sets its text. Kept on this phone. */
data class ReaderPrefs(
    val textSize: Int = DEFAULT_SIZE,
    val lineSpacing: Float = DEFAULT_LINE,
    val font: ReaderFont = ReaderFont.SANS,
    /** Plain white text on a near-black page, with no glass behind it. */
    val highContrast: Boolean = false,
    val verseNumbers: Boolean = true,
) {
    /** Line height in sp for the current size and spacing. */
    val lineHeightSp: Float get() = textSize * lineSpacing

    companion object {
        const val DEFAULT_SIZE = 17
        const val DEFAULT_LINE = 1.6f
        val SIZES = 13..32
        val LINES = listOf(1.3f, 1.45f, 1.6f, 1.8f, 2.0f)
    }
}

object ReaderPrefsStore {
    private val SIZE = intPreferencesKey("reader_text_size")
    private val LINE = floatPreferencesKey("reader_line_spacing")
    private val FONT = stringPreferencesKey("reader_font")
    private val CONTRAST = booleanPreferencesKey("reader_high_contrast")
    private val NUMBERS = booleanPreferencesKey("reader_verse_numbers")

    fun from(p: Preferences) = ReaderPrefs(
        textSize = (p[SIZE] ?: ReaderPrefs.DEFAULT_SIZE).coerceIn(ReaderPrefs.SIZES.first, ReaderPrefs.SIZES.last),
        lineSpacing = (p[LINE] ?: ReaderPrefs.DEFAULT_LINE).coerceIn(1.2f, 2.2f),
        font = ReaderFont.values().firstOrNull { it.name == p[FONT] } ?: ReaderFont.SANS,
        highContrast = p[CONTRAST] ?: false,
        verseNumbers = p[NUMBERS] ?: true,
    )

    fun flow(ctx: Context): Flow<ReaderPrefs> = ctx.holyDataStore.data.map { from(it) }

    suspend fun save(ctx: Context, r: ReaderPrefs) {
        ctx.holyDataStore.edit { p ->
            p[SIZE] = r.textSize.coerceIn(ReaderPrefs.SIZES.first, ReaderPrefs.SIZES.last)
            p[LINE] = r.lineSpacing.coerceIn(1.2f, 2.2f)
            p[FONT] = r.font.name
            p[CONTRAST] = r.highContrast
            p[NUMBERS] = r.verseNumbers
        }
    }
}

// ─── Cross-references ────────────────────────────────────────────────────────────────────────────

/**
 * Cross-references from OpenBible.info (CC BY), the most-voted (up to 8) for each verse, bundled with the app in
 * assets/bible/xref.txt.gz so they work offline from the first launch. Lines are "b.c.v<TAB>ref;ref…" with b the
 * index in [CANON_BOOKS]; a ref is "b.c.v", "b.c.v-c.v" (a range in one book) or "b.c.v-b.c.v".
 */
object CrossRefs {
    const val ATTRIBUTION = "Cross-references: OpenBible.info, CC BY"

    data class Ref(val book: String, val ch: Int, val v: Int, val endCh: Int = ch, val endV: Int = v, val endBook: String = book) {
        val isRange: Boolean get() = endBook != book || endCh != ch || endV != v
        fun label(display: (String) -> String = { if (it == "Psalms") "Psalm" else it }): String {
            val start = "${display(book)} $ch:$v"
            return when {
                !isRange -> start
                endBook != book -> "$start – ${display(endBook)} $endCh:$endV"
                endCh != ch -> "$start–$endCh:$endV"
                else -> "$start–$endV"
            }
        }
    }

    @Volatile private var table: Map<Int, String>? = null
    private val lock = Mutex()

    private fun key(b: Int, c: Int, v: Int) = b * 1_000_000 + c * 1_000 + v

    /** Parses the bundled file (public so it can be unit-tested without Android). */
    fun parseTable(lines: Sequence<String>): Map<Int, String> {
        val out = HashMap<Int, String>(32_768)
        lines.forEach { line ->
            if (line.isEmpty() || line[0] == '#') return@forEach
            val tab = line.indexOf('\t'); if (tab <= 0) return@forEach
            val p = line.substring(0, tab).split('.')
            if (p.size != 3) return@forEach
            val b = p[0].toIntOrNull() ?: return@forEach; val c = p[1].toIntOrNull() ?: return@forEach; val v = p[2].toIntOrNull() ?: return@forEach
            out[key(b, c, v)] = line.substring(tab + 1)
        }
        return out
    }

    fun parseRefs(raw: String): List<Ref> = raw.split(';').mapNotNull { part ->
        val (start, end) = part.split('-', limit = 2).let { it[0] to it.getOrNull(1) }
        val s = start.split('.').mapNotNull { it.toIntOrNull() }
        if (s.size != 3) return@mapNotNull null
        val book = CANON_BOOKS.getOrNull(s[0]) ?: return@mapNotNull null
        val e = end?.split('.')?.mapNotNull { it.toIntOrNull() }
        when (e?.size) {
            null -> Ref(book, s[1], s[2])
            2 -> Ref(book, s[1], s[2], e[0], e[1])
            3 -> Ref(book, s[1], s[2], e[1], e[2], CANON_BOOKS.getOrNull(e[0]) ?: book)
            else -> Ref(book, s[1], s[2])
        }
    }

    private suspend fun load(ctx: Context): Map<Int, String> = table ?: lock.withLock {
        table ?: withContext(Dispatchers.IO) {
            runCatching {
                ctx.assets.open("bible/xref.txt.gz").use { GZIPInputStream(it).bufferedReader().useLines { l -> parseTable(l) } }
            }.getOrDefault(emptyMap())
        }.also { table = it }
    }

    /** The cross-references for a verse, best first (empty for a book outside the 66, like Tobit). */
    suspend fun forVerse(ctx: Context, book: String, ch: Int, v: Int): List<Ref> {
        val b = CANON_BOOKS.indexOf(book); if (b < 0) return emptyList()
        return load(ctx)[key(b, ch, v)]?.let { parseRefs(it) } ?: emptyList()
    }

    /** Verses that have cross-references in a chapter, to mark them in the reader. */
    suspend fun versesWithRefs(ctx: Context, book: String, ch: Int, count: Int): Set<Int> {
        val b = CANON_BOOKS.indexOf(book); if (b < 0) return emptySet()
        val t = load(ctx)
        return (1..count).filter { t.containsKey(key(b, ch, it)) }.toSet()
    }
}

// ─── Commentary ──────────────────────────────────────────────────────────────────────────────────

/**
 * Matthew Henry's Commentary on the Whole Bible (1706–1721, public domain), one file per book on
 * holysteps.org/bible, listed under "commentary" in the same index.json as the translations. A book
 * downloads the first time its commentary is opened (a few hundred KB) and then reads offline.
 */
object Commentary {
    const val NAME = "Matthew Henry's Commentary"
    const val ATTRIBUTION = "Matthew Henry, Commentary on the Whole Bible (1706–1721), public domain"

    data class Section(val fromVerse: Int, val toVerse: Int, val text: String)
    data class Chapter(val intro: String, val sections: List<Section>) {
        /** The sections that cover verse [v] (usually one). */
        fun forVerse(v: Int): List<Section> = sections.filter { v in it.fromVerse..it.toVerse }
    }
    data class BookFile(val book: String, val file: String, val bytes: Long, val sha256: String)

    private val FILE_RE = Regex("""^[a-z]{2,8}\.[0-9a-f]{12}\.json\.gz$""")
    private val lock = Mutex()
    @Volatile private var index: Map<String, BookFile>? = null
    private val books = ConcurrentHashMap<String, List<Chapter>>()

    private fun dir(ctx: Context) = File(ctx.filesDir, "bible/commentary").apply { mkdirs() }

    private fun get(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 60_000
        try {
            if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }

    /** Parses index.json's "commentary" block (public for tests). */
    fun parseIndex(json: String): Map<String, BookFile> {
        val o = JSONObject(json).optJSONObject("commentary") ?: return emptyMap()
        val a = o.optJSONArray("books") ?: return emptyMap()
        return (0 until a.length()).mapNotNull { i ->
            val b = a.optJSONObject(i) ?: return@mapNotNull null
            val f = b.optString("file")
            if (!FILE_RE.matches(f)) null else BookFile(b.optString("b"), f, b.optLong("bytes"), b.optString("sha256"))
        }.associateBy { it.book }
    }

    /** Parses one book file: {"b": book, "c": [{"i": intro, "s": [[from, to, text], …]}, …]} (public for tests). */
    fun parseBook(json: String): List<Chapter> {
        val o = JSONObject(json)
        val cs = o.getJSONArray("c")
        return (0 until cs.length()).map { i ->
            val c = cs.getJSONObject(i)
            val s = c.optJSONArray("s")
            Chapter(c.optString("i"), if (s == null) emptyList() else (0 until s.length()).mapNotNull { j ->
                val e = s.optJSONArray(j) ?: return@mapNotNull null
                Section(e.optInt(0), e.optInt(1), e.optString(2))
            })
        }
    }

    private suspend fun loadIndex(ctx: Context): Map<String, BookFile> = withContext(Dispatchers.IO) {
        index ?: run {
            val cache = File(dir(ctx), "index.json")
            val fresh = runCatching { String(get("${Bible.BASE_URL}/index.json")) }.getOrNull()
                ?.also { runCatching { cache.writeText(it) } }
            val parsed = (fresh ?: runCatching { cache.readText() }.getOrNull())?.let { runCatching { parseIndex(it) }.getOrNull() } ?: emptyMap()
            parsed.also { if (it.isNotEmpty()) index = it }
        }
    }

    /** True when this book's commentary is already on the phone. */
    fun isDownloaded(ctx: Context, book: String): Boolean =
        books.containsKey(book) || index?.get(book)?.let { File(dir(ctx), it.file).exists() } == true

    /**
     * The commentary on [book] [ch], downloading the book first when needed. Throws with a readable message when it
     * can't be had (offline on first use, or a book Matthew Henry didn't write on).
     */
    suspend fun chapter(ctx: Context, book: String, ch: Int): Chapter? = lock.withLock {
        books[book]?.let { return it.getOrNull(ch - 1) }
        withContext(Dispatchers.IO) {
            val entry = loadIndex(ctx)[book]
                ?: throw IllegalStateException(if (index == null) "Connect to the internet once to download the commentary." else "There's no commentary on $book.")
            val f = File(dir(ctx), entry.file)
            if (!f.exists()) {
                val bytes = try { get("${Bible.BASE_URL}/${entry.file}") } catch (e: Exception) {
                    throw IllegalStateException("Couldn't download the commentary. Check your connection and try again.")
                }
                val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                if (entry.sha256.isNotBlank() && sha != entry.sha256) throw IllegalStateException("The download was damaged. Please try again.")
                dir(ctx).listFiles()?.filter { it.name.startsWith(entry.file.substringBefore('.') + ".") && it.name != entry.file }?.forEach { it.delete() }
                File(dir(ctx), entry.file + ".part").also { it.writeBytes(bytes); it.renameTo(f) }
            }
            val parsed = GZIPInputStream(f.inputStream()).bufferedReader().use { parseBook(it.readText()) }
            books[book] = parsed
            parsed.getOrNull(ch - 1)
        }
    }
}
