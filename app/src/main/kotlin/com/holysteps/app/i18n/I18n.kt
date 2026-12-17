package com.holysteps.app.i18n

import com.holysteps.app.data.sealedPrefs
import android.content.Context
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Date

/**
 * The app's languages. English stays in the code; each certified language pack maps every English line to its
 * translation. Text built from parts ("Hi {0}, {1} steps today") is stored as a template and matched at run time,
 * and each part is translated too, so dynamically composed text is translated with its placeholders intact.
 *
 * Every Text() on screen goes through [tr] (see ui/premium/Text.kt), as do notifications, toasts, share text and spoken prompts.
 */
object I18n {
    /**
     * Keep the list in product order. [assetTag] is deliberately nullable: a locale can be offered as a
     * persisted preference before its certified text pack ships. Certification requires the versioned AI-specialist
     * review evidence and automated integrity checks in tools/i18n_pipeline.py; incomplete packs fall back to English.
     */
    enum class Choice(
        val key: String,
        val label: String,
        val languageTag: String?,
        val assetTag: String? = null,
        val contentReady: Boolean = false
    ) {
        SYSTEM("system", "Automatic", null),
        EN("en", "English", "en", contentReady = true),
        DE("de", "Deutsch", "de", assetTag = "de", contentReady = true),
        ES_419("es-419", "Español (Latinoamérica)", "es-419", assetTag = "es-419", contentReady = true),
        // Spain and Latin America remain separate reviewed packs; neither is relabelled as the other region's copy.
        ES_ES("es-ES", "Español (España)", "es-ES", assetTag = "es-ES", contentReady = true),
        PT_BR("pt-BR", "Português do Brasil", "pt-BR"),
        FR("fr", "Français", "fr"),
        FIL("fil", "Filipino", "fil"),
        IT("it", "Italiano", "it", assetTag = "it", contentReady = true),
    }

    private const val PREFS = "hs_lang"
    private const val K_CHOICE = "lang"

    @Volatile private var lang: String = "en"
    @Volatile private var activeChoice: Choice = Choice.SYSTEM
    @Volatile private var table: Table? = null
    private var appContext: Context? = null

    /** "en" or "es": the language the app shows. */
    val language: String get() = lang
    val spanish: Boolean get() = lang.startsWith("es", ignoreCase = true)
    val locale: Locale get() = Locale.forLanguageTag(lang)
    val selectableChoices: List<Choice> get() = Choice.entries.filter { it == Choice.SYSTEM || it.contentReady }

    /** Called once from HolyStepsApp.onCreate (and lazily from receivers that run before it). */
    fun init(ctx: Context) {
        val app = ctx.applicationContext ?: ctx
        appContext = app
        activeChoice = choice(app)
        // configuration.locales also honors Android 13's per-app language setting; Locale.getDefault alone may not.
        val configuredTag = app.resources.configuration.locales.get(0)?.toLanguageTag()
            ?: Locale.getDefault().toLanguageTag()
        lang = resolve(activeChoice, configuredTag)
        ensureTable(app)
    }

    fun choice(ctx: Context): Choice {
        val k = ctx.sealedPrefs(PREFS).getString(K_CHOICE, null)
        return Choice.entries.firstOrNull { it.key == k } ?: Choice.SYSTEM
    }

    /** False only before the first-run language question has been answered. */
    fun hasExplicitChoice(ctx: Context): Boolean =
        ctx.sealedPrefs(PREFS).contains(K_CHOICE)

    /** Existing installs: saves what the person already has (their current choice, Automatic included) as the explicit answer. The language shown does not change. */
    fun keepCurrentAsChoice(ctx: Context) {
        ctx.sealedPrefs(PREFS).edit().putString(K_CHOICE, choice(ctx).key).commit()
    }

    /** Best supported choice for the phone, shown as the first-run recommendation. */
    fun suggestedChoice(phoneTag: String = Locale.getDefault().toLanguageTag()): Choice =
        choiceForTag(phoneTag).takeIf { it.contentReady } ?: Choice.EN

    /** Saves the choice. The caller restarts the activity so every screen redraws in the new language. */
    fun setChoice(ctx: Context, c: Choice) {
        ctx.sealedPrefs(PREFS).edit().putString(K_CHOICE, c.key).commit()
        init(ctx)
    }

    /** The voice the phone should read prompts in. */
    fun speechLocale(): Locale = Locale.forLanguageTag(lang)

    /** The phone's language code to choose a Bible by: Spanish when the app is in Spanish. */
    fun bibleLang(): String = if (spanish) "es" else Locale.forLanguageTag(lang).language

    /** Added to every AI system prompt so the coach, chat and devotional answer in the app's language. */
    fun aiInstruction(): String = aiInstructionFor(lang)

    internal fun aiInstructionFor(tag: String): String = when {
        tag.startsWith("de", true) -> "\n\nIMPORTANT: Reply in natural, warm German as used in Germany (du form). " +
            "Preserve all medical and safety cautions."
        tag.equals("es-ES", true) -> "\n\nIMPORTANT: Reply in natural Spanish as used in Spain (tú form). " +
            "Do not use Latin-American regionalisms. Preserve all medical and safety cautions."
        tag.startsWith("es", true) -> "\n\nIMPORTANT: Reply in natural, warm Latin American Spanish (tú form). " +
            "Preserve all medical and safety cautions. Quote Scripture from the Reina-Valera 1909 wording when you quote it."
        tag.equals("pt-BR", true) -> "\n\nIMPORTANT: Reply in natural, warm Brazilian Portuguese (você form). " +
            "Preserve all medical and safety cautions."
        tag.startsWith("fr", true) -> "\n\nIMPORTANT: Reply in natural, warm French as used in France (vous form unless the user clearly prefers tu). " +
            "Preserve all medical and safety cautions."
        tag.startsWith("fil", true) || tag.startsWith("tl", true) ->
            "\n\nIMPORTANT: Reply in natural, warm Filipino. Preserve all medical and safety cautions."
        tag.startsWith("it", true) -> "\n\nIMPORTANT: Reply in natural, warm Italian as used in Italy (tu form). " +
            "Preserve all medical and safety cautions."
        else -> ""
    }

    /** User-facing formatting only. Storage/protocol dates continue to use stable ISO/US parsing locales. */
    fun number(value: Long): String = NumberFormat.getIntegerInstance(locale).format(value)
    fun decimal(value: Double, digits: Int = 1): String = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = digits; maximumFractionDigits = digits
    }.format(value)
    fun date(value: Date, style: Int = DateFormat.MEDIUM): String = DateFormat.getDateInstance(style, locale).format(value)
    fun time(value: Date, style: Int = DateFormat.SHORT): String = DateFormat.getTimeInstance(style, locale).format(value)
    fun money(value: Double, currencyCode: String): String = NumberFormat.getCurrencyInstance(locale).apply {
        currency = Currency.getInstance(currencyCode)
    }.format(value)

    internal fun resolveForTest(c: Choice, phoneLang: String) = resolve(c, phoneLang)

    internal fun resolve(c: Choice, phoneLang: String): String {
        val wanted = if (c == Choice.SYSTEM) choiceForTag(phoneLang) else c
        return wanted.takeIf { it.contentReady }?.languageTag ?: "en"
    }

    internal fun choiceForTag(phoneTag: String): Choice {
        val tag = phoneTag.replace('_', '-').lowercase()
        return when {
            tag.startsWith("de") -> Choice.DE
            tag.startsWith("es-es") -> Choice.ES_ES
            tag.startsWith("es") -> Choice.ES_419
            tag.startsWith("pt-br") || tag == "pt" -> Choice.PT_BR
            tag.startsWith("fr") -> Choice.FR
            tag.startsWith("fil") || tag.startsWith("tl") -> Choice.FIL
            tag.startsWith("it") -> Choice.IT
            else -> Choice.EN
        }
    }

    private fun ensureTable(ctx: Context) {
        val asset = (if (activeChoice == Choice.SYSTEM) choiceForTag(lang) else activeChoice).assetTag
        if (asset == null) { table = null; cache.clear(); return }
        synchronized(this) {
            table = runCatching {
                ctx.assets.open("i18n/$asset.json").bufferedReader(Charsets.UTF_8).use { Table.parse(it.readText()) }
            }.getOrElse { Table(emptyMap(), emptyList()) }
            cache.clear()
        }
    }

    /** For tests: use this table and language without a Context. */
    internal fun useForTest(json: String?, language: String) {
        table = json?.let { Table.parse(it) }; lang = language; cache.clear()
    }

    private val cache = ConcurrentHashMap<String, String>()

    /** The text in the app's language. English, unknown text (names, posts, numbers) and blanks come back unchanged. */
    fun tr(s: String): String {
        if (lang == "en" || s.isBlank()) return s
        val t = table ?: appContext?.let { ensureTable(it); table } ?: return s
        cache[s]?.let { return it }
        val out = t.translate(s, 0)
        if (cache.size < 20_000) cache[s] = out
        return out
    }

    /**
     * An English word with two meanings ("Open" the button vs. "Open" the status) has a key of its own for one of them
     * ("status.open"): the packs translate the key; English and a pack without the key show [en].
     */
    fun trKey(key: String, en: String): String {
        if (lang == "en") return en
        val t = table ?: appContext?.let { ensureTable(it); table } ?: return en
        return t.exactOrNull(key) ?: en
    }

    /** Templates are compiled once into a pattern; parts are filled back in the translation's own order. */
    internal class Table(private val exact: Map<String, String>, private val templates: List<Tpl>) {
        fun exactOrNull(k: String): String? = exact[k]
        class Tpl(val en: String, val es: String, val regex: Regex, val literal: Int)

        // Templates indexed by their first two letters (or by "" when they start with a placeholder).
        private val byPrefix: Map<String, List<Tpl>> = templates.groupBy { key(it.en) }

        fun translate(s: String, depth: Int): String {
            exact[s]?.let { return it }
            // Keep surrounding spaces and line structure: "  Done  " and multi-line text built from known lines.
            val trimmed = s.trim()
            if (trimmed.length != s.length && trimmed.isNotEmpty()) {
                val inner = translate(trimmed, depth)
                if (inner !== trimmed) return s.substring(0, s.indexOf(trimmed[0])) + inner + s.substring(s.lastIndexOf(trimmed.last()) + 1)
                return s
            }
            // A quoted line, like a verse shown as "“...”" or "\"...\"": translate inside the quotes.
            if (s.length > 2) {
                val open = s.first(); val close = s.last()
                if ((open == '"' && close == '"') || (open == '\u201C' && close == '\u201D')) {
                    val inner = s.substring(1, s.length - 1)
                    val done = translate(inner, depth)
                    if (done !== inner) return open + done + close
                }
            }
            if (depth > 3) return s
            for (list in listOfNotNull(byPrefix[key(s)], byPrefix[""])) {
                for (t in list) {
                    val m = t.regex.matchEntire(s) ?: continue
                    // A short pattern like "{0} and {1}" must not swallow whole sentences or "A · B" parts; those are
                    // joined from known pieces below instead.
                    if (m.groupValues.drop(1).any { g -> BOUNDARIES.any { it in g } }) continue
                    val parts = m.groupValues.drop(1).map { translate(it, depth + 1) }
                    return PH.replace(t.es) { r -> parts.getOrElse(r.groupValues[1].toInt()) { r.value } }
                }
            }
            // Text joined from known pieces: lines, "A · B", "A — B", "A: B", "A, B" and "3 steps".
            if (depth < 3) {
                for (sep in SEPARATORS) {
                    if (sep !in s) continue
                    val parts = s.split(sep)
                    val done = parts.map { if (it.isBlank()) it else translate(it, depth + 1) }
                    if (done != parts) return done.joinToString(sep)
                }
                // Scripture references: "1 Corinthians 10:13" → "1 Corintios 10:13" (book names are in the table).
                REFERENCE.matchEntire(s)?.let { m ->
                    exact[m.groupValues[1]]?.let { book -> return book + " " + m.groupValues[2] + translate(m.groupValues[3], depth + 1) }
                }
                LEADING_NUMBER.matchEntire(s)?.let { m ->
                    val rest = translate(m.groupValues[2], depth + 1)
                    if (rest != m.groupValues[2]) return m.groupValues[1] + rest
                }
            }
            // SHOUTED labels ("TODAY") made with uppercase() after the lookup key was written.
            if (s.length > 1 && s == s.uppercase() && s != s.lowercase()) upper[s]?.let { return it }
            return s
        }

        private val upper: Map<String, String> by lazy {
            HashMap<String, String>(exact.size * 2).also { m -> for ((en, es) in exact) m.putIfAbsent(en.uppercase(), es.uppercase()) }
        }

        companion object {
            val PH = Regex("""\{(\d+)\}""")
            private val BOUNDARIES = listOf(" · ", " — ", " – ", " • ", ". ")
            private val SEPARATORS = listOf("\n", " · ", " — ", " – ", " • ", " | ", ": ", ". ", ", ")
            private val REFERENCE = Regex("""^((?:[1-3] )?[A-Z][a-z]+(?: of [A-Z][a-z]+| [A-Z][a-z]+)?) (\d+(?::\d+)?(?:[–-]\d+(?::\d+)?)?(?:, ?\d+(?:[–-]\d+)?)*)(.*)$""")
            private val LEADING_NUMBER = Regex("""^([\d.,:/+%×x-]+\s*)(\D.*)$""", RegexOption.DOT_MATCHES_ALL)
            private fun key(en: String): String = if (en.startsWith("{")) "" else en.take(2)

            fun parse(json: String): Table {
                val o = JSONObject(json)
                val exact = HashMap<String, String>(o.length() * 2)
                val tpls = ArrayList<Tpl>()
                for (en in o.keys()) {
                    val es = o.getString(en)
                    if (!PH.containsMatchIn(en)) { exact[en] = es; continue }
                    val literal = PH.replace(en, "").count { it.isLetter() }
                    if (literal < 2) continue   // "{0} {1}" would match anything
                    val pattern = buildString {
                        append('^'); var last = 0
                        for (m in PH.findAll(en)) {
                            append(Regex.escape(en.substring(last, m.range.first))); append("(.+?)"); last = m.range.last + 1
                        }
                        append(Regex.escape(en.substring(last))); append('$')
                    }
                    tpls += Tpl(en, es, Regex(pattern, RegexOption.DOT_MATCHES_ALL), literal)
                }
                // Most specific first, so "Walked {0} km today" wins over "Walked {0}".
                tpls.sortByDescending { it.literal }
                return Table(exact, tpls)
            }
        }
    }
}

/** Short form used across the app (Text() on screen already calls it; see ui/premium/Text.kt). */
fun tr(s: String): String = I18n.tr(s)
fun trKey(key: String, en: String): String = I18n.trKey(key, en)
