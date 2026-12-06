package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * Other ancient writings: 1 Enoch (R.H. Charles, 1913) and the 14 books of the Apocrypha (King James Version, 1769
 * text), both public domain. Kept apart from the 66 books on purpose: they're never mixed into the Bible reader,
 * plans, verse of the day, sermons or quizzes, and each book says which churches read it as scripture.
 * Downloaded once from holysteps.org/bible (index.json "extras"), then read offline. The text is shown as published.
 */
object AncientWritings {
    /** The id BibleListening plays these books under; Grace's packs are "bancient_<book>_<chapter>". */
    const val ID = "ANCIENT"

    data class Book(val name: String, val chapters: List<List<String>>, val firstChapter: Int)
    data class Note(val group: String, val about: String, val accepted: String)

    const val INTRO = "These books aren't among the 66 books found in many Bibles. Some churches read them as scripture, " +
        "and many Christians value them as ancient writings. Each one says which Bibles include it."

    val NOTES = mapOf(
        "1 Enoch" to Note("Longer canon", "Visions given to Enoch, Noah's great-grandfather: the Watchers, the flood and the coming judgment. Jude 1:14–15 quotes it.",
            "Scripture in the 81-book Bible of the church in Ethiopia. Other churches see it as a respected ancient writing, not scripture."),
        "1 Esdras" to Note("Deuterocanonical", "The return from exile retold, with the story of the three guards and the strength of truth.", "Scripture in some Bibles of 76 books or more."),
        "2 Esdras" to Note("Deuterocanonical", "Ezra's visions and his honest questions to God about suffering and justice.", "Scripture in some Bibles of 76 books or more; printed as an appendix in some 73-book Bibles."),
        "Tobit" to Note("Deuterocanonical", "A faithful family in exile, a journey with the angel Raphael, healing and a wedding.", "Scripture in Bibles of 73 books or more."),
        "Judith" to Note("Deuterocanonical", "A widow's courage and faith save her people from an invading army.", "Scripture in Bibles of 73 books or more."),
        "Additions to Esther" to Note("Deuterocanonical", "Prayers of Mordecai and Esther and letters added to the Greek book of Esther.", "Scripture in Bibles of 73 books or more (as part of Esther)."),
        "Wisdom of Solomon" to Note("Deuterocanonical", "On wisdom, righteousness and the hope of the righteous after death.", "Scripture in Bibles of 73 books or more."),
        "Sirach" to Note("Deuterocanonical", "Practical wisdom for daily life, like Proverbs: friendship, speech, work and honoring God.", "Scripture in Bibles of 73 books or more. Also called Ecclesiasticus."),
        "Baruch" to Note("Deuterocanonical", "A prayer of confession from exile, a poem on wisdom, and the Letter of Jeremiah (chapter 6).", "Scripture in Bibles of 73 books or more."),
        "Prayer of Azariah" to Note("Deuterocanonical", "The prayer and song of the three young men in the fiery furnace.", "Scripture in Bibles of 73 books or more (in Daniel 3)."),
        "Susanna" to Note("Deuterocanonical", "A faithful woman falsely accused, and young Daniel who proves her innocent.", "Scripture in Bibles of 73 books or more (Daniel 13)."),
        "Bel and the Dragon" to Note("Deuterocanonical", "Daniel exposes the false gods of Babylon.", "Scripture in Bibles of 73 books or more (Daniel 14)."),
        "Prayer of Manasseh" to Note("Deuterocanonical", "A wicked king's humble prayer of repentance (see 2 Chronicles 33).", "Scripture in some Bibles of 76 books or more."),
        "1 Maccabees" to Note("Deuterocanonical", "The Jewish revolt against Antiochus and the rededication of the temple remembered at Hanukkah.", "Scripture in Bibles of 73 books or more."),
        "2 Maccabees" to Note("Deuterocanonical", "The same years told with a focus on faithfulness, martyrdom and prayer for the dead.", "Scripture in Bibles of 73 books or more."),
    )

    @Volatile private var cached: List<Book>? = null
    private fun dir(ctx: Context) = File(ctx.filesDir, "bible").apply { mkdirs() }

    private fun get(url: String): ByteArray {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 30_000 }
        try { if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}"); return c.inputStream.readBytes() } finally { c.disconnect() }
    }

    /** The books, downloading them once (about 300 KB). Throws with a readable message when offline the first time. */
    suspend fun load(ctx: Context): List<Book> {
        cached?.let { return it }
        return withContext(Dispatchers.IO) {
            val local = dir(ctx).listFiles()?.filter { it.name.startsWith("ancient.") && it.name.endsWith(".json.gz") }?.maxByOrNull { it.lastModified() }
            val file = runCatching {
                val extra = JSONObject(String(get("${Bible.BASE_URL}/index.json"))).optJSONArray("extras")
                    ?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.optString("id") == "ANCIENT" } }
                    ?: return@runCatching null
                val name = extra.getString("file")
                val f = File(dir(ctx), name)
                if (!f.exists()) {
                    val bytes = get("${Bible.BASE_URL}/$name")
                    val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                    if (sha != extra.optString("sha256")) throw IllegalStateException("The download was damaged. Please try again.")
                    File(dir(ctx), "$name.part").also { it.writeBytes(bytes); it.renameTo(f) }
                    dir(ctx).listFiles()?.filter { it.name.startsWith("ancient.") && it.name != name }?.forEach { it.delete() }
                }
                f
            }.getOrNull() ?: local ?: throw IllegalStateException("Connect to the internet once to download these books.")
            parse(GZIPInputStream(file.inputStream()).bufferedReader().use { it.readText() }).also { cached = it }
        }
    }

    /** The books as a Bible text, so the Bible player can read them (chapters numbered from 1; see [firstChapter]). */
    suspend fun asText(ctx: Context): Bible.Text =
        Bible.Text(ID, "Other ancient writings", load(ctx).map { it.name to it.chapters })

    /** The printed number of a book's first chapter (the Additions to Esther start at 10), 1 when not loaded yet. */
    fun firstChapter(book: String): Int = cached?.firstOrNull { it.name == book }?.firstChapter ?: 1

    internal fun parse(json: String): List<Book> {
        val books = JSONObject(json).getJSONArray("books")
        return (0 until books.length()).map { i ->
            val b = books.getJSONObject(i); val cs = b.getJSONArray("c")
            Book(b.getString("n"), (0 until cs.length()).map { c -> cs.getJSONArray(c).let { vs -> (0 until vs.length()).map { vs.getString(it) } } }, b.optInt("first", 1))
        }
    }
}
