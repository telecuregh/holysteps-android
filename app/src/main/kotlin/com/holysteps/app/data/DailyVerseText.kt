package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.zip.GZIPInputStream

/**
 * The verse of the day in the Bible translation the user reads (Profile, Bible). [DAILY_VERSES] holds the King James
 * text; when the user has picked another translation and it is already on the phone, today's verse is read from that
 * file instead. Nothing is downloaded for this: until the Bible is on the phone (or if the verse can't be found safely)
 * the KJV line is shown, and the Spanish app shows it from es.json (all 365 verses have Reina-Valera 1909 lines there).
 *
 * Bibles number some chapters differently (the Psalms in the Douay-Rheims and Synodal, Malachi 4 in many European
 * Bibles), so a verse is taken only when its chapter has as many verses as in the KJV: the same number, the same verse.
 * Psalm titles are kept out: a Psalm's first verse that carries a title in the KJV is only taken from the Reina-Valera,
 * whose titles end where the verse's capitalized first word starts.
 *
 * The answer is worked out once a day per translation, off the main thread, and kept in a small preferences file.
 */
object DailyVerseText {
    private const val PREFS = "hs_daily_verse"

    /** Today's verse as already worked out for [translationId], or null when it hasn't been yet. KJV is always [kjv]. */
    fun cached(ctx: Context, translationId: String, kjv: DailyVerse): DailyVerse? {
        if (translationId.isBlank() || translationId == "KJV") return kjv
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (p.getString("key", null) != key(translationId, kjv)) return null
        val text = p.getString("text", null).orEmpty()
        val ref = p.getString("ref", null).orEmpty()
        return if (text.isBlank() || ref.isBlank()) kjv else DailyVerse(text, ref)
    }

    /** Today's verse in [translationId]: from the downloaded Bible when there is one, otherwise [kjv]. Never downloads. */
    suspend fun resolve(ctx: Context, translationId: String, kjv: DailyVerse): DailyVerse {
        cached(ctx, translationId, kjv)?.let { return it }
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(ctx.filesDir, "bible")
                val file = dir.listFiles()?.filter { it.name.startsWith("${translationId.lowercase()}.") && it.name.endsWith(".json.gz") }
                    ?.maxByOrNull { it.lastModified() } ?: return@runCatching null
                val text = Bible.parse(GZIPInputStream(file.inputStream()).bufferedReader().use { it.readText() })
                val known = Bible.KNOWN.firstOrNull { it.id == translationId }
                pick(text, known?.name ?: text.name, known?.lang ?: "en", kjv)
            }.getOrNull()
        }
        // Remember only a real answer, or that the Bible is on the phone but has no safe match; a missing file is asked again.
        val onPhone = withContext(Dispatchers.IO) {
            File(ctx.filesDir, "bible").listFiles()?.any { it.name.startsWith("${translationId.lowercase()}.") && it.name.endsWith(".json.gz") } == true
        }
        if (found != null || onPhone) ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("key", key(translationId, kjv)).putString("text", found?.text ?: "").putString("ref", found?.reference ?: "").apply()
        return found ?: kjv
    }

    private fun key(id: String, v: DailyVerse): String =
        "$id|${Calendar.getInstance().get(Calendar.YEAR)}|${v.reference}"

    private val REF = Regex("""^(.+) (\d+):(\d+)$""")

    /** The KJV list's [verse] in [t], with the translation's own book name and [name] after the reference. Null when unsafe. */
    internal fun pick(t: Bible.Text, name: String, lang: String, verse: DailyVerse): DailyVerse? {
        val m = REF.find(verse.reference) ?: return null
        val book = m.groupValues[1].let { if (it == "Psalm") "Psalms" else it }
        val ch = m.groupValues[2].toInt(); val v = m.groupValues[3].toInt()
        val chapter = t.chapter(book, ch)
        val kjvCount = KJV_CHAPTER_VERSES["$book $ch"] ?: return null
        if (chapter.size != kjvCount || v !in 1..chapter.size) return null
        val titled = book == "Psalms" && v == 1 && verse.reference in TITLED_PSALMS
        if (titled && (t.id != "RVES" || CAPS_WORD.find(chapter[v - 1]) == null)) return null
        val raw = chapter[v - 1].trim().takeIf { it.isNotBlank() } ?: return null
        val text = tidy(raw, dropTitle = titled, spanish1909 = t.id == "RVES" || lang == "es")
        return DailyVerse(text, "${t.display(book)} $ch:$v · $name")
    }

    /**
     * Chapter openings printed in capitals ("EN el principio") get normal case; [dropTitle] drops a Psalm title in front
     * of that capitalized word; [spanish1909] writes the Reina-Valera 1909's old accents as today ("á Jehová" → "a Jehová").
     */
    internal fun tidy(raw: String, dropTitle: Boolean, spanish1909: Boolean): String {
        var s = raw
        if (dropTitle) CAPS_WORD.find(s)?.takeIf { it.range.first > 0 }?.let { s = s.substring(it.range.first).trimStart() }
        LEADING_CAPS.find(s)?.let { m ->
            val w = m.groupValues[2]
            s = m.groupValues[1] + w.first() + w.substring(1).lowercase() + s.substring(m.range.last + 1)
        }
        if (spanish1909) {
            s = LONE_ACCENT.replace(s) { when (it.value) { "á" -> "a"; "é" -> "e"; "ó" -> "o"; "ú" -> "u"; "Á" -> "A"; else -> it.value } }
            OLD_MONOSYLLABLES.forEach { (old, now) -> s = Regex("(?<![\\p{L}])$old(?![\\p{L}])").replace(s, now) }
        }
        return s.replace(Regex("\\s+"), " ").trim()
    }

    private val CAPS_WORD = Regex("""(?:^|(?<=\s))¡?\p{Lu}{2,}(?!\p{L})""")
    private val LEADING_CAPS = Regex("""^(¡?)(\p{Lu}{2,})(?!\p{L})""")
    private val LONE_ACCENT = Regex("""(?<!\p{L})[áéóúÁ](?!\p{L})""")
    private val OLD_MONOSYLLABLES = listOf("fué" to "fue", "Fué" to "Fue", "fuí" to "fui", "dió" to "dio", "Dió" to "Dio",
        "vió" to "vio", "Vió" to "Vio", "dí" to "di", "ví" to "vi", "há" to "ha")

    /** Psalm first verses in [DAILY_VERSES] that carry the Psalm's title in many Bibles. */
    internal val TITLED_PSALMS = setOf("Psalm 67:1", "Psalm 34:1", "Psalm 46:1", "Psalm 127:1", "Psalm 40:1", "Psalm 121:1",
        "Psalm 19:1", "Psalm 62:1", "Psalm 133:1", "Psalm 23:1", "Psalm 27:1")

    /** How many verses the KJV has in each chapter that [DAILY_VERSES] quotes (from the app's own KJV file). */
    internal val KJV_CHAPTER_VERSES: Map<String, Int> by lazy {
        (
        "Psalms 46=11;Philippians 4=23;Psalms 23=6;Proverbs 3=35;Jeremiah 29=32;1 Peter 5=14;Zephaniah 3=20;" +
        "Proverbs 31=31;Matthew 11=30;Nehemiah 8=18;Psalms 139=24;Matthew 5=48;Isaiah 40=31;Joshua 1=18;Psalms 27=14;" +
        "Psalms 37=40;Colossians 3=25;Ecclesiastes 4=16;Ephesians 4=32;Psalms 119=176;Matthew 6=34;John 15=27;" +
        "Philippians 3=21;2 Corinthians 5=21;Galatians 6=18;Hebrews 11=40;Philippians 1=30;Romans 12=21;" +
        "2 Corinthians 3=18;Ephesians 2=22;Psalms 91=16;John 6=71;Proverbs 17=28;Psalms 107=43;Psalms 67=7;1 John 4=21;" +
        "Romans 5=21;John 14=31;Mark 11=33;Proverbs 14=35;Psalms 95=11;Psalms 34=22;Psalms 4=8;Isaiah 54=17;" +
        "Colossians 2=23;Psalms 1=6;Proverbs 29=27;Proverbs 27=27;John 12=50;Psalms 51=19;Proverbs 19=29;" +
        "1 Corinthians 13=13;Luke 12=59;Psalms 118=29;Matthew 22=46;John 3=36;Hebrews 4=16;Joel 2=32;Genesis 1=31;" +
        "John 1=51;Genesis 28=22;Philippians 2=30;Luke 9=62;1 Corinthians 15=58;Psalms 33=22;Romans 15=33;Psalms 30=12;" +
        "John 10=42;Numbers 6=27;Psalms 40=17;Hebrews 13=25;Acts 2=47;Proverbs 28=28;Psalms 127=5;Psalms 90=17;" +
        "Luke 6=49;Proverbs 18=24;Psalms 19=14;John 4=54;Psalms 18=50;2 Corinthians 4=18;Isaiah 9=21;Matthew 10=42;" +
        "1 John 1=10;Isaiah 64=12;Revelation 22=21;1 Samuel 16=23;1 Peter 4=19;Psalms 103=22;Psalms 8=9;James 4=17;" +
        "John 8=59;Psalms 145=21;Psalms 55=23;Isaiah 60=22;Psalms 56=13;Psalms 73=28;1 Corinthians 10=33;Proverbs 16=33;" +
        "Revelation 21=27;Jeremiah 31=40;2 Chronicles 7=22;Isaiah 6=13;Romans 13=14;Micah 7=20;Leviticus 19=37;" +
        "Isaiah 46=13;James 1=27;Mark 1=45;2 Corinthians 12=21;1 Timothy 6=21;Luke 2=52;1 Thessalonians 5=28;" +
        "Ezekiel 36=38;Hebrews 10=39;Exodus 15=27;Psalms 86=17;Proverbs 1=33;Song of Solomon 8=14;Psalms 25=22;" +
        "Acts 17=34;Mark 16=20;Isaiah 30=33;Psalms 126=6;Galatians 5=26;Isaiah 49=26;Luke 11=54;Psalms 71=24;" +
        "1 Corinthians 6=20;Romans 10=21;Isaiah 26=21;Isaiah 25=12;Romans 8=39;Psalms 31=24;Luke 15=32;James 3=18;" +
        "Matthew 4=25;Psalms 20=9;Psalms 116=19;1 Corinthians 16=24;James 5=20;Isaiah 55=13;Psalms 28=9;Proverbs 15=33;" +
        "John 17=26;Genesis 50=26;Micah 6=16;Luke 1=80;2 Corinthians 13=14;2 Corinthians 1=24;Habakkuk 3=19;Mark 10=52;" +
        "Hosea 6=11;Psalms 130=8;John 20=31;Isaiah 43=28;Psalms 112=10;Proverbs 10=32;Proverbs 9=18;Psalms 100=5;" +
        "Jeremiah 15=21;Nahum 1=15;Lamentations 3=66;2 Samuel 22=51;Psalms 143=12;1 Chronicles 16=43;2 Peter 3=18;" +
        "Luke 10=42;Proverbs 4=27;1 Corinthians 2=16;Isaiah 41=29;Mark 9=50;Matthew 28=20;Psalms 57=11;1 Kings 8=66;" +
        "Psalms 61=8;Colossians 1=29;Job 42=17;Romans 6=23;Luke 19=48;Psalms 121=8;Psalms 84=12;1 John 3=24;" +
        "Psalms 16=11;Psalms 62=12;Ecclesiastes 12=14;John 16=33;1 Timothy 4=16;Isaiah 58=14;Matthew 19=30;Daniel 2=49;" +
        "Deuteronomy 31=30;Psalms 68=35;Isaiah 1=31;Psalms 96=13;Proverbs 11=31;Ephesians 6=24;Revelation 3=22;" +
        "Romans 14=23;Psalms 29=11;Psalms 9=20;Acts 4=37;Acts 1=26;Galatians 2=21;Proverbs 22=29;1 John 5=21;John 13=38;" +
        "Psalms 85=13;Ecclesiastes 3=22;Psalms 32=11;2 Corinthians 9=15;Exodus 14=31;1 Samuel 12=25;Matthew 7=29;" +
        "2 Thessalonians 3=18;Zechariah 4=14;Revelation 1=20;Ephesians 5=33;Psalms 133=3;2 Timothy 2=26;Acts 16=40;" +
        "Psalms 5=12;Psalms 136=26;Acts 20=38;Exodus 33=23;Isaiah 35=10;Proverbs 12=28;Jeremiah 33=26;Matthew 18=35;" +
        "Isaiah 53=12;Psalms 141=10;Psalms 138=8;Jeremiah 17=27;Hebrews 12=29;Romans 1=32;Mark 12=44;John 7=53;" +
        "Deuteronomy 6=25;Psalms 42=11;Psalms 65=13;Isaiah 12=6;"
        ).split(';').filter { it.isNotBlank() }.associate { it.substringBefore('=') to it.substringAfter('=').toInt() }
    }
}
