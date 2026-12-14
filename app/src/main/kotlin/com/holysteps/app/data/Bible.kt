package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * The in-app Bible: public-domain and openly licensed translations in English and 29 other languages, each downloaded
 * once from holysteps.org/bible and then read offline. The King James Version and the Reina-Valera 1909 ([BUNDLED])
 * also come inside the app, so the Bible opens with no connection from the very first launch. Every file uses the
 * English book names as its keys (so plans, highlights and links work in any language) and carries each book's name
 * in its own language for display. Highlights and the place you stopped are kept on this phone.
 */
object Bible {
    const val BASE_URL = "https://holysteps.org/bible"

    /** A translation shipped inside the app: assets/bible/[file], the server's file of the same name and hash. */
    data class Bundled(val id: String, val file: String, val sha256: String) {
        val asset: String get() = "bible/$file"
    }

    /**
     * The default English and Spanish Bibles, bundled so a fresh install (or cleared data) with no internet, or with
     * holysteps.org down, still has a Bible. Both are public domain: the King James Version (1769 text) and the
     * Reina-Valera 1909. Taken from holysteps.org/bible/index.json with the hashes it lists; when the server later lists
     * a newer edition it is downloaded in the background and used from then on, and an edition with the bundled hash is
     * never downloaded.
     */
    val BUNDLED = listOf(
        Bundled("KJV", "kjv.ea43a5c80208.json.gz", "ea43a5c802085e0d5f6327121bb7e431c863057c03dbd86abb8cc68a174b9a01"),
        Bundled("RVES", "rves.cf2ecd6273d6.json.gz", "cf2ecd6273d6fd9fc708c8359790dac2d8373c1751293986dc5e3bb2922fa226"),
    )

    fun bundled(id: String): Bundled? = BUNDLED.firstOrNull { it.id == id }

    data class Translation(
        val id: String, val name: String, val file: String = "", val bytes: Long = 0, val sha256: String = "",
        /** ISO 639-1 code ("en", "es", …) and the language's name in itself ("Español"). */
        val lang: String = "en", val language: String = "English",
        /** Required credit for openly licensed (not public-domain) texts; blank when none is needed. */
        val attribution: String = "",
        val catholic: Boolean = false,
    )

    /** Shown before the index loads (and used to pick a default by the phone's language); the server's index adds file names and hashes. */
    val KNOWN = listOf(
        Translation("KJV", "King James Version"), Translation("ASV", "American Standard Version"),
        Translation("BBE", "Bible in Basic English"), Translation("YLT", "Young's Literal Translation"),
        Translation("DRC", "Douay-Rheims (73 books)", catholic = true), Translation("WBT", "Webster's Bible"),
        Translation("RVES", "Reina-Valera 1909", lang = "es", language = "Español"),
        Translation("JNDFR", "Bible J.N. Darby (1885)", lang = "fr", language = "Français"),
        Translation("CRAMP", "Bible Crampon 1923 (73 livres)", lang = "fr", language = "Français", catholic = true),
        Translation("BLIVRE", "Bíblia Livre", lang = "pt", language = "Português", attribution = "Bíblia Livre, CC BY 3.0 (bibliaportugues.com)"),
        Translation("ELBDE", "Elberfelder Bibel 1905", lang = "de", language = "Deutsch"),
        Translation("LUTDE", "Luther-Bibel 1545 (heutige Schreibung)", lang = "de", language = "Deutsch"),
        Translation("CUVZH", "和合本 (1919)", lang = "zh", language = "中文"),
        Translation("KORRV", "개역한글", lang = "ko", language = "한국어"),
        Translation("KOUGO", "口語訳 (1955)", lang = "ja", language = "日本語"),
        Translation("SYNRU", "Синодальный перевод", lang = "ru", language = "Русский"),
        Translation("ABTL", "Ang Biblia (1905)", lang = "tl", language = "Tagalog"),
        Translation("VIET", "Kinh Thánh (1934)", lang = "vi", language = "Tiếng Việt"),
        Translation("SVNL", "Statenvertaling", lang = "nl", language = "Nederlands"),
        Translation("GDAPL", "Biblia Gdańska (1881)", lang = "pl", language = "Polski"),
        Translation("KARHU", "Károli Biblia (1908)", lang = "hu", language = "Magyar"),
        Translation("BKRCS", "Bible kralická", lang = "cs", language = "Čeština"),
        Translation("SVSE", "Bibeln 1917", lang = "sv", language = "Svenska"),
        Translation("VAMEL", "Βάμβας (1850)", lang = "el", language = "Ελληνικά"),
        Translation("CORRO", "Cornilescu (1924)", lang = "ro", language = "Română"),
        Translation("IRVHI", "इंडियन रिवाइज्ड वर्जन", lang = "hi", language = "हिन्दी", attribution = IRV),
        Translation("IRVBN", "ইন্ডিয়ান রিভাইজড ভার্সন", lang = "bn", language = "বাংলা", attribution = IRV),
        Translation("IRVTA", "இந்தியன் ரிவைஸ்டு வெர்ஷன்", lang = "ta", language = "தமிழ்", attribution = IRV),
        Translation("IRVTE", "ఇండియన్ రివైజ్డ్ వెర్షన్", lang = "te", language = "తెలుగు", attribution = IRV),
        Translation("IRVMR", "इंडियन रिवाइज्ड वर्जन", lang = "mr", language = "मराठी", attribution = IRV),
        Translation("IRVGU", "ઇન્ડિયન રિવાઇઝ્ડ વર્ઝન", lang = "gu", language = "ગુજરાતી", attribution = IRV),
        Translation("IRVKN", "ಇಂಡಿಯನ್ ರಿವೈಸ್ಡ್ ವರ್ಷನ್", lang = "kn", language = "ಕನ್ನಡ", attribution = IRV),
        Translation("IRVML", "ഇന്ത്യൻ റിവൈസ്ഡ് വേർഷൻ", lang = "ml", language = "മലയാളം", attribution = IRV),
        Translation("IRVPA", "ਇੰਡੀਅਨ ਰੀਵਾਈਜ਼ਡ ਵਰਜ਼ਨ", lang = "pa", language = "ਪੰਜਾਬੀ", attribution = IRV),
        Translation("TWIAK", "Twi Kronkron Asɛm (Akuapem)", lang = "ak", language = "Twi (Akuapem)", attribution = "Biblica® Open Akuapem Twi Contemporary Bible, CC BY-SA 4.0 (Biblica, Inc.)"),
        Translation("EWEGH", "Ŋɔŋlɔ Kɔkɔe (Ewe)", lang = "ee", language = "Eʋegbe", attribution = "Biblica® Open Ewe Contemporary Scriptures, CC BY-SA 4.0 (Biblica, Inc.)"),
        Translation("VNPUK", "Біблія Відкрита (НЗ і Псалми)", lang = "uk", language = "Українська", attribution = "Biblica® Open New Ukrainian Translation, CC BY-SA 4.0 (Biblica, Inc.)"),
    )
    private const val IRV = "Indian Revised Version, CC BY-SA 4.0 (Bridge Connectivity Solutions)"

    /** The translation to open first: the phone's language when HolySteps has a Bible in it, otherwise English. */
    fun defaultId(phoneLang: String, catholic: Boolean, list: List<Translation> = KNOWN): String {
        val lang = phoneLang.lowercase().let { when (it) { "fil" -> "tl"; "tw" -> "ak"; else -> it } }
        val inLang = list.filter { it.lang == lang }
        val pick = (if (catholic) inLang.firstOrNull { it.catholic } else null) ?: inLang.firstOrNull { !it.catholic } ?: inLang.firstOrNull()
        return pick?.id ?: if (catholic) "DRC" else "KJV"
    }

    /** Languages with at least one translation, English first, then by number of speakers' familiarity (the list order). */
    fun languages(list: List<Translation>): List<Pair<String, String>> =
        list.map { it.lang to it.language }.distinctBy { it.first }

    /** One loaded translation: books in order, each a list of chapters, each a list of verses. */
    class Text(val id: String, val name: String, val books: List<Pair<String, List<List<String>>>>, private val local: Map<String, String> = emptyMap()) {
        fun book(name: String) = books.firstOrNull { it.first == name }
        fun chapter(book: String, ch: Int): List<String> = book(book)?.second?.getOrNull(ch - 1) ?: emptyList()
        fun chapters(book: String): Int = book(book)?.second?.size ?: 0
        /** The book's name in this translation's language ("Psalm" for a single English Psalm reference). */
        fun display(book: String, single: Boolean = true): String =
            local[book]?.takeIf { it.isNotBlank() && it != book } ?: if (single && book == "Psalms") "Psalm" else book
    }

    // ── Search (as in YouVersion: type a reference to jump there, or words to find every verse with them) ──

    data class Ref(val book: String, val ch: Int, val v: Int?)
    data class Hit(val book: String, val ch: Int, val v: Int, val text: String)

    /** Lowercase, accents and punctuation removed, so "Génesis" and "genesis" or "1 Cor." and "1cor" compare equal. */
    internal fun fold(s: String): String =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(MARKS, "")
            .lowercase(java.util.Locale.ROOT).replace(NON_WORD, "")

    // Built once: search runs these over every verse in the Bible.
    private val MARKS = Regex("\\p{M}+")
    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

    /** Common short forms that aren't simply the start of the book's name. */
    private val ABBREV = mapOf(
        "gn" to "Genesis", "dt" to "Deuteronomy", "jdg" to "Judges", "jgs" to "Judges", "ps" to "Psalms", "psa" to "Psalms",
        "pss" to "Psalms", "prv" to "Proverbs", "eccl" to "Ecclesiastes", "qoh" to "Ecclesiastes", "sg" to "Song of Solomon",
        "sos" to "Song of Solomon", "mt" to "Matthew", "mk" to "Mark", "mrk" to "Mark", "lk" to "Luke", "jn" to "John",
        "jhn" to "John", "rm" to "Romans", "rom" to "Romans", "1jn" to "1 John", "2jn" to "2 John", "3jn" to "3 John",
        "phm" to "Philemon", "jas" to "James", "jm" to "James", "rv" to "Revelation", "rev" to "Revelation"
    )

    /**
     * "John 3:16", "jn 3 16", "1 cor 13", "Ps 23", "Salmos 23:1" → that place, if the book and chapter exist in [t].
     * A short start of a name ("gen", "phil") picks the first matching book in Bible order. Null when it isn't a reference.
     */
    fun parseRef(query: String, t: Text): Ref? {
        val m = Regex("""^\s*([1-3]?\s*[\p{L}][\p{L} .]*?)\.?\s*(\d{1,3})(?:\s*[:.,\s]\s*(\d{1,3}))?\s*$""").find(query) ?: return null
        val name = fold(m.groupValues[1]).takeIf { it.length >= 2 } ?: return null
        val books = t.books.map { it.first }
        val names = books.map { b -> b to listOf(fold(b), fold(t.display(b, single = false)), fold(t.display(b))) }
        val book = names.firstOrNull { (_, ns) -> name in ns }?.first
            ?: ABBREV[name]?.takeIf { it in books }
            ?: names.firstOrNull { (_, ns) -> ns.any { it.startsWith(name) } }?.first
            ?: return null
        val ch = m.groupValues[2].toInt()
        if (ch !in 1..t.chapters(book)) return null
        val v = m.groupValues[3].toIntOrNull()?.takeIf { it in 1..t.chapter(book, ch).size }
        return Ref(book, ch, v)
    }

    /** Like [fold] but keeps word breaks: " for god so loved the world ". */
    private fun foldWords(s: String): String =
        " " + java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(MARKS, "")
            .lowercase(java.util.Locale.ROOT).replace(NON_WORD, " ").trim() + " "

    /**
     * Every verse containing all the words of [query] (any order, accents ignored), in Bible order, up to [limit].
     * A word matches the start of a word, so "love" finds "loved" and "loving" but "art" doesn't match "heart".
     */
    fun search(t: Text, query: String, limit: Int = 200): List<Hit> {
        val words = foldWords(query).trim().split(' ').filter { it.length >= 2 }.distinct().map { " $it" }
        if (words.isEmpty()) return emptyList()
        val out = ArrayList<Hit>()
        for ((book, chapters) in t.books) for ((ci, verses) in chapters.withIndex()) for ((vi, verse) in verses.withIndex()) {
            val f = foldWords(verse)
            if (words.all { it in f }) {
                out += Hit(book, ci + 1, vi + 1, verse)
                if (out.size >= limit) return out
            }
        }
        return out
    }

    fun parse(json: String): Text {
        val o = JSONObject(json)
        val books = o.getJSONArray("books")
        val local = mutableMapOf<String, String>()
        return Text(o.getString("id"), o.optString("name"), (0 until books.length()).map { i ->
            val b = books.getJSONObject(i)
            val cs = b.getJSONArray("c")
            b.optString("d").takeIf { it.isNotBlank() }?.let { local[b.getString("n")] = it }
            b.getString("n") to (0 until cs.length()).map { c -> cs.getJSONArray(c).let { vs -> (0 until vs.length()).map { vs.getString(it) } } }
        }, local)
    }

    /** Translations that number the Psalms like the Greek Septuagint (most are one lower than in the app's plans). */
    fun psalmNote(id: String, book: String) = when {
        book != "Psalms" -> null
        id == "DRC" -> "The Douay-Rheims numbers most Psalms one lower (Psalm 23 here is Psalm 22)."
        id == "SYNRU" -> "В Синодальном переводе большинство псалмов имеют номер на один меньше (Псалом 23 здесь — Псалом 22)."
        else -> null
    }

    // ── Highlights ──────────────────────────────────────────────────────────

    enum class Color(val hex: Long, val label: String) { GOLD(0xFFFBBF24, "Gold"), ROSE(0xFFF472B6, "Rose"), SKY(0xFF60A5FA, "Sky"), MINT(0xFF34D399, "Mint") }

    /**
     * A saved verse: highlighted in [color], or (when [noteOnly]) just carrying a note, with no color shown in the
     * reader. Both live in one list so a verse has one place for its color and its note.
     */
    data class Highlight(
        val book: String, val ch: Int, val v: Int, val color: Color, val text: String, val translation: String, val atMs: Long,
        val note: String = "", val noteOnly: Boolean = false,
    ) {
        val ref: String get() = "${if (book == "Psalms") "Psalm" else book} $ch:$v"
        val key: String get() = "$book|$ch|$v"
        val isHighlighted: Boolean get() = !noteOnly
    }

    const val MAX_HIGHLIGHTS = 1000

    fun serialize(list: List<Highlight>): String = JSONArray().also { a ->
        list.takeLast(MAX_HIGHLIGHTS).forEach { h ->
            a.put(JSONObject().put("b", h.book).put("c", h.ch).put("v", h.v).put("k", h.color.name).put("t", h.text.take(600))
                .put("tr", h.translation).put("at", h.atMs).put("n", h.note.take(MAX_NOTE)).also { if (h.noteOnly) it.put("o", 1) })
        }
    }.toString()

    fun parseHighlights(raw: String?): List<Highlight> = try {
        val a = JSONArray(raw ?: "[]")
        (0 until minOf(a.length(), MAX_HIGHLIGHTS)).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val color = Color.values().firstOrNull { it.name == o.optString("k") } ?: Color.GOLD
            val b = o.optString("b"); val c = o.optInt("c"); val v = o.optInt("v")
            if (b.isBlank() || c <= 0 || v <= 0) null
            else Highlight(b, c, v, color, o.optString("t"), o.optString("tr", "KJV"), o.optLong("at"), o.optString("n"), o.optInt("o") == 1)
                .takeIf { !it.noteOnly || it.note.isNotBlank() }
        }.keepNewestPerVerse()
    } catch (_: Exception) { emptyList() }

    /**
     * A verse has one entry. If a damaged or merged copy repeats one, the newest wins (the list is oldest-first),
     * because the saved-verses screen keys its rows by verse and a repeat would crash it every time it opened.
     */
    internal fun List<Highlight>.keepNewestPerVerse(): List<Highlight> =
        if (size < 2) this else asReversed().distinctBy { it.key }.asReversed()

    const val MAX_NOTE = 2000

    /**
     * Adds or recolors the verse's highlight; the same color again removes it. Removing the color of a verse that has
     * a note keeps the note (the verse becomes note-only), so a note is never lost by un-highlighting.
     */
    fun toggle(list: List<Highlight>, h: Highlight): List<Highlight> {
        val old = list.firstOrNull { it.key == h.key }
        val rest = list.filter { it.key != h.key }
        return when {
            old == null -> rest + h.copy(noteOnly = false)
            old.isHighlighted && old.color == h.color ->
                if (old.note.isNotBlank()) rest + old.copy(noteOnly = true) else rest
            else -> rest + h.copy(note = old.note, noteOnly = false)
        }
    }

    /**
     * Sets the note on a verse. A verse with no highlight gets a note-only entry; clearing the note of a note-only
     * verse removes it; a highlighted verse keeps its color either way.
     */
    fun withNote(list: List<Highlight>, book: String, ch: Int, v: Int, verseText: String, translation: String, note: String, nowMs: Long): List<Highlight> {
        val clean = note.trim().take(MAX_NOTE)
        val key = "$book|$ch|$v"
        val old = list.firstOrNull { it.key == key }
        val rest = list.filter { it.key != key }
        return when {
            old == null && clean.isBlank() -> list
            old == null -> rest + Highlight(book, ch, v, Color.GOLD, verseText, translation, nowMs, clean, noteOnly = true)
            old.noteOnly && clean.isBlank() -> rest
            else -> list.map { if (it.key == key) it.copy(note = clean) else it }
        }
    }

    // ── Downloading and caching ─────────────────────────────────────────────

    private val lock = Mutex()
    @Volatile private var cached: Text? = null
    @Volatile private var index: List<Translation>? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetching: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun dir(ctx: Context) = File(ctx.filesDir, "bible").apply { mkdirs() }

    private val FILE = Regex("""[a-z]{2,8}\.[0-9a-f]{12}\.json\.gz""")

    /** Pure: among the files in the Bible folder, another saved edition of translation [id] than [current], or null. */
    internal fun olderCopy(names: List<String>, id: String, current: String): String? =
        names.filter { it != current && it.startsWith("${id.lowercase()}.") && FILE.matches(it) }.maxOrNull()

    private fun get(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 60_000
        try {
            if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }

    suspend fun translations(ctx: Context): List<Translation> = withContext(Dispatchers.IO) {
        index ?: runCatching {
            val o = JSONObject(String(get("$BASE_URL/index.json")))
            val a = o.getJSONArray("translations")
            (0 until a.length()).map { a.getJSONObject(it) }.map { t ->
                val known = KNOWN.firstOrNull { it.id == t.getString("id") }
                Translation(t.getString("id"), known?.name ?: t.getString("name"), t.getString("file"), t.optLong("bytes"), t.optString("sha256"),
                    t.optString("lang", known?.lang ?: "en").ifBlank { "en" }, t.optString("language", known?.language ?: "English").ifBlank { "English" },
                    t.optString("attribution", known?.attribution ?: ""), known?.catholic ?: t.optBoolean("catholic"))
            }.filter { FILE.matches(it.file) }
        }.getOrNull()?.also { index = it; File(dir(ctx), "index.json").writeText(it.joinToString("\n") { t ->
            listOf(t.id, t.name, t.file, t.sha256, t.lang, t.language, t.attribution, if (t.catholic) "1" else "0").joinToString("\t") { f -> f.replace('\t', ' ').replace('\n', ' ') } }) }
        ?: saved(ctx) ?: KNOWN
    }

    /** The server's list as last saved on this phone, read without the network. Null when it was never fetched. */
    private fun saved(ctx: Context): List<Translation>? = runCatching {
        File(dir(ctx), "index.json").readLines().filter { it.isNotBlank() }.map { l -> l.split("\t").let {
            val known = KNOWN.firstOrNull { k -> k.id == it[0] }
            Translation(it[0], known?.name ?: it[1], it[2], 0, it[3], it.getOrNull(4) ?: known?.lang ?: "en", it.getOrNull(5) ?: known?.language ?: "English",
                it.getOrNull(6) ?: known?.attribution ?: "", it.getOrNull(7)?.let { c -> c == "1" } ?: known?.catholic ?: false)
        } }
    }.getOrNull()?.takeIf { it.isNotEmpty() }

    /** On this phone, so it opens with no connection: bundled with the app, or downloaded (any edition). */
    fun isDownloaded(ctx: Context, t: Translation) =
        bundled(t.id) != null || (t.file.isNotBlank() && File(dir(ctx), t.file).exists()) || copies(dir(ctx), t.id).isNotEmpty()

    /** Where a translation is read from: a file in the Bible folder, or the copy bundled with the app. */
    internal sealed class Source {
        data class Downloaded(val file: String) : Source()
        data class Bundle(val bundled: Bundled) : Source()
    }

    /** What [load] does: read [open] now (null: nothing on the phone), and download [fetch] (null: nothing newer to get). */
    internal data class Plan(val open: Source?, val fetch: String?)

    /** The downloaded copies of [id] in [dir], newest first. */
    internal fun copies(dir: File, id: String): List<String> {
        val prefix = "${id.lowercase()}."
        return (dir.listFiles() ?: emptyArray()).filter { it.name.startsWith(prefix) && FILE.matches(it.name) }
            .sortedByDescending { it.lastModified() }.map { it.name }
    }

    /**
     * The copy of [id] to open and the file to download. [listed] is the server index's entry when known, [files] the
     * downloaded copies (newest first). The edition the index lists opens when it's here: bundled (never downloaded
     * again, and an earlier download of it is cleared) or downloaded. Otherwise what's on the phone opens now, a download before the
     * bundled copy, and the listed edition is fetched in the background; with nothing on the phone it's fetched first.
     */
    internal fun plan(id: String, listed: Translation?, files: List<String>, bundled: Bundled? = bundled(id)): Plan {
        val want = listed?.file?.takeIf { it.isNotBlank() }
        val sha = listed?.sha256.orEmpty()
        if (want != null && bundled != null && (want == bundled.file || (sha.isNotBlank() && sha == bundled.sha256)))
            return Plan(Source.Bundle(bundled), null)
        if (want != null && want in files) return Plan(Source.Downloaded(want), null)
        val local = files.firstOrNull()?.let { Source.Downloaded(it) } ?: bundled?.let { Source.Bundle(it) }
        return Plan(local, want)
    }

    private fun parseGz(input: InputStream): Text = GZIPInputStream(input).bufferedReader().use { parse(it.readText()) }

    /**
     * The best copy of [id] on this phone ([plan]), read with no network, and the plan it came from. A damaged
     * download is deleted and the bundled copy read instead. Null when there is no copy here. [asset] opens a bundled
     * file (the app's assets).
     */
    internal fun readLocal(dir: File, id: String, listed: Translation?, asset: (String) -> InputStream): Pair<Text, Plan>? {
        val p = plan(id, listed, copies(dir, id))
        val text = when (val src = p.open) {
            null -> null
            is Source.Downloaded -> runCatching { parseGz(File(dir, src.file).inputStream()) }.getOrNull()
                ?: run {
                    File(dir, src.file).delete()
                    return readLocal(dir, id, listed, asset)
                }
            is Source.Bundle -> runCatching { parseGz(asset(src.bundled.asset)) }.getOrNull()
        } ?: return null
        // The bundled copy is the edition the server lists: earlier downloads of it are no longer needed.
        if (p.open is Source.Bundle && p.fetch == null && !listed?.file.isNullOrBlank()) copies(dir, id).forEach { File(dir, it).delete() }
        return text to p
    }

    /** Keeps a downloaded edition of [t] once its hash checks out; the translation's other downloads are removed. */
    internal fun save(dir: File, t: Translation, bytes: ByteArray) {
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        if (t.sha256.isNotBlank() && sha != t.sha256) throw IllegalStateException("The download was damaged. Please try again.")
        val f = File(dir, t.file)
        val part = File(dir, t.file + ".part")
        part.writeBytes(bytes)
        if (!part.renameTo(f)) { part.delete(); throw IllegalStateException("The download was damaged. Please try again.") }
        dir.listFiles()?.filter { it.name.startsWith("${t.id.lowercase()}.") && it.name != t.file }?.forEach { it.delete() }
    }

    /** Fetches the edition the server lists for [id] in the background, when it's newer than what's here. */
    private fun refreshLater(ctx: Context, id: String) {
        val app = ctx.applicationContext
        if (!fetching.add(id)) return
        scope.launch {
            try {
                val listed = translations(app).firstOrNull { it.id == id } ?: return@launch
                val d = dir(app)
                val want = plan(id, listed, copies(d, id)).fetch ?: return@launch
                save(d, listed, get("$BASE_URL/$want"))
                // The new edition opens next time.
                lock.withLock { if (cached?.id == id) cached = null }
            } catch (_: Exception) {
                // Offline or the server is down: what's on the phone keeps opening, and this is tried again next time.
            } finally { fetching.remove(id) }
        }
    }

    /**
     * Loads a translation. What's on the phone opens straight away, with no connection: a downloaded copy, or the one
     * bundled with the app ([BUNDLED]); a newer edition the server lists then comes in the background. A translation
     * not on the phone at all is downloaded first (about 1.2 MB). Throws with a readable message on failure.
     */
    suspend fun load(ctx: Context, id: String): Text = lock.withLock {
        cached?.takeIf { it.id == id }?.let { return it }
        withContext(Dispatchers.IO) {
            val d = dir(ctx)
            val known = index
            readLocal(d, id, (known ?: saved(ctx))?.firstOrNull { it.id == id }) { ctx.assets.open(it) }?.let { (text, p) ->
                // Until the server's list is fetched this run, a newer edition can't be known: check in the background.
                if (p.fetch != null || known == null) refreshLater(ctx, id)
                return@withContext text.also { cached = it }
            }
            val t = translations(ctx).firstOrNull { it.id == id } ?: throw IllegalStateException("That translation isn't available.")
            if (t.file.isBlank()) throw IllegalStateException("Connect to the internet once to download the ${t.name}.")
            val f = File(d, t.file)
            if (!f.exists()) {
                val bytes = try { get("$BASE_URL/${t.file}") } catch (e: Exception) { throw IllegalStateException("Couldn't download the ${t.name}. Check your connection and try again.") }
                save(d, t, bytes)
            }
            parseGz(f.inputStream()).also { cached = it }
        }
    }

    /** The copy of [id] on this phone (downloaded or bundled), read without the network, or null when there's none. */
    fun onPhone(ctx: Context, id: String): Text? =
        runCatching { readLocal(dir(ctx), id, (index ?: saved(ctx))?.firstOrNull { it.id == id }) { ctx.assets.open(it) }?.first }.getOrNull()
}
