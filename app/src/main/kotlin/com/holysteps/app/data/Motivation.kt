package com.holysteps.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject

/** A motivation topic the person can pick for the home-screen widget. Labels and blurbs come in every app language. */
data class MotivationTopic(
    val id: String,
    /** Faith content: hidden, and never shown on the widget, while Faith content is off (Wellness mode). */
    val faith: Boolean,
    /** Offered in Teen Mode. */
    val teen: Boolean,
    val label: Map<String, String>,
    val blurb: Map<String, String>,
)

/** One short message. [ref] is set only for a Bible verse ("Psalm 46:1 (KJV)"). */
data class MotivationMessage(val id: String, val topic: String, val text: Map<String, String>, val ref: String? = null)

/**
 * The bundled motivation content (assets/motivation/motivation_v1.json, shared with iOS): original short messages
 * written for HolySteps, plus KJV promises whose German, Italian and Spanish wording is the app's public-domain Bible
 * text (Luther 1912, Riveduta 1927, Reina-Valera 1909). Nothing is downloaded.
 */
class MotivationContent(val version: Int, val topics: List<MotivationTopic>, val messages: List<MotivationMessage>) {
    private val byTopic: Map<String, List<MotivationMessage>> = messages.groupBy { it.topic }

    fun topic(id: String): MotivationTopic? = topics.firstOrNull { it.id == id }
    fun messagesFor(topicId: String): List<MotivationMessage> = byTopic[topicId].orEmpty()

    /** Topics this person may see: no faith topics with Faith content off, only teen topics in Teen Mode. */
    fun allowedTopics(faith: Boolean, teen: Boolean): List<MotivationTopic> =
        topics.filter { (faith || !it.faith) && (!teen || it.teen) }

    /** The chosen topics that may show now, in the file's order (a stale choice like a faith topic in Wellness drops out). */
    fun effectiveTopics(chosen: Set<String>, faith: Boolean, teen: Boolean): List<String> =
        allowedTopics(faith, teen).map { it.id }.filter { it in chosen }

    /**
     * The message for the [counter]-th motivation slot. Topics take turns (counter mod topics), and within a topic the
     * messages are walked with a stride that is coprime with its size, so no message repeats until every message of
     * that topic has been shown; each new round starts at a different place. Pure and deterministic: the same day and
     * part of the day give the same message on every phone (iOS uses the same steps).
     */
    fun pick(topicIds: List<String>, counter: Long): MotivationMessage? {
        val ids = topicIds.filter { messagesFor(it).isNotEmpty() }
        if (ids.isEmpty()) return null
        val c = Math.floorMod(counter, Long.MAX_VALUE)
        val topicId = ids[(c % ids.size).toInt()]
        val k = c / ids.size
        val list = messagesFor(topicId)
        val n = list.size
        val round = k / n
        val i = k % n
        val stride = strideFor(n)
        val offset = Math.floorMod(round * 13 + topics.indexOfFirst { it.id == topicId } * 7, n.toLong())
        return list[((offset + i * stride) % n).toInt()]
    }

    companion object {
        val LANGS = listOf("en", "es-419", "es-ES", "de", "it")

        /** The smallest number above n/2 that shares no factor with n (1 for a one-message topic). */
        internal fun strideFor(n: Int): Long {
            if (n <= 2) return 1L
            var s = n / 2 + 1
            while (gcd(s, n) != 1) s++
            return s.toLong()
        }

        private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

        private fun strings(o: JSONObject?): Map<String, String> =
            o?.keys()?.asSequence()?.associateWith { o.getString(it) }.orEmpty()

        fun parse(json: String): MotivationContent {
            val root = JSONObject(json)
            val topics = root.getJSONArray("topics").let { a ->
                (0 until a.length()).map { i ->
                    val t = a.getJSONObject(i)
                    MotivationTopic(t.getString("id"), t.optBoolean("faith"), t.optBoolean("teen"),
                        strings(t.optJSONObject("label")), strings(t.optJSONObject("blurb")))
                }
            }
            val messages = root.getJSONArray("messages").let { a ->
                (0 until a.length()).map { i ->
                    val m = a.getJSONObject(i)
                    MotivationMessage(m.getString("id"), m.getString("topic"), strings(m.optJSONObject("text")),
                        m.optString("ref").takeIf { it.isNotBlank() })
                }
            }
            return MotivationContent(root.optInt("version", 1), topics, messages)
        }

        /** The pack language for the app's language ("es" alone reads as Latin-American Spanish). */
        fun langKey(appLanguage: String): String = when {
            appLanguage.equals("es-ES", true) -> "es-ES"
            appLanguage.startsWith("es", true) -> "es-419"
            appLanguage.startsWith("de", true) -> "de"
            appLanguage.startsWith("it", true) -> "it"
            else -> "en"
        }

        fun text(map: Map<String, String>, appLanguage: String): String = map[langKey(appLanguage)] ?: map["en"].orEmpty()

        /** The reference to show: "Psalm 46:1" (the wording on screen is KJV only in English, so "(KJV)" is left off). */
        fun shownRef(ref: String): String = ref.replace(Regex("""\s*\(KJV\)\s*$"""), "").trim()
    }
}

/**
 * Daily motivation on the home-screen widget: off unless the person turns it on (at sign-up or in Profile) and picks
 * at least one topic. Stored in the app's encrypted settings on this phone (so it travels in the person's own encrypted
 * backup), never sent anywhere.
 */
object Motivation {
    const val ASSET = "motivation/motivation_v1.json"
    private val ON = booleanPreferencesKey("motivation_widget_on")
    private val TOPICS = stringSetPreferencesKey("motivation_widget_topics")

    fun isOn(p: Preferences): Boolean = (p[ON] ?: false) && !p[TOPICS].isNullOrEmpty()
    fun topics(p: Preferences): Set<String> = p[TOPICS].orEmpty()

    @Volatile private var cached: MotivationContent? = null

    /** The bundled content (read once). An unreadable file means no motivation, never a crash. */
    fun content(ctx: Context): MotivationContent? = cached ?: runCatching {
        ctx.applicationContext.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { MotivationContent.parse(it.readText()) }
    }.getOrNull()?.also { cached = it }

    /** Saves the choice and redraws the widget at once. Turning it on needs at least one topic. */
    suspend fun save(ctx: Context, on: Boolean, topics: Set<String>) {
        val app = ctx.applicationContext
        app.holyDataStore.edit {
            it[ON] = on && topics.isNotEmpty()
            if (topics.isEmpty()) it.remove(TOPICS) else it[TOPICS] = topics
        }
        runCatching { ScriptureWidget.updateAll(app) }
    }

    /**
     * Saves, then makes sure there is a widget to show it: turning motivation on also turns the home-screen widget
     * back on if it was off, and offers to place it when it isn't on the home screen yet (where the launcher can).
     */
    suspend fun saveAndOfferWidget(ctx: Context, on: Boolean, topics: Set<String>) {
        save(ctx, on, topics)
        if (!on) return
        val app = ctx.applicationContext
        val widgetOn = runCatching { ScriptureWidget.isEnabled(app.holyDataStore.data.first()) }.getOrDefault(true)
        if (!widgetOn) ScriptureWidget.setEnabled(app, true)
        else if (ScriptureWidget.placedCount(app) == 0) ScriptureWidget.requestPin(app)
    }

    private val work = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    /** From sign-up, where the screen goes away right after: the save runs outside it. */
    fun saveFromSignup(ctx: Context, on: Boolean, topics: Set<String>) {
        val app = ctx.applicationContext
        work.launch { runCatching { if (on) saveAndOfferWidget(app, true, topics) else save(app, false, topics) } }
    }

    // ── The in-app card on Home: the same content, topics and settings as the widget; one message a day ──

    private val CARD_DISMISSED_DAY = intPreferencesKey("motivation_card_dismissed_day")
    fun cardDismissedDay(p: Preferences): Int? = p[CARD_DISMISSED_DAY]

    /**
     * The message for the Home card on local day [day] (the same epoch-day number the widget uses), or null when there is
     * nothing to show: motivation off, no chosen topic allowed now (faith topics are dropped in Wellness mode), Teen Mode or
     * a child's space (those keep their own Home), or the card was hidden for this [day]. Pure. The engine is the
     * widget's: [MotivationContent.pick] with the day number, so every phone shows the same message that day.
     */
    fun cardMessage(content: MotivationContent?, on: Boolean, chosen: Set<String>, faith: Boolean, teen: Boolean, kids: Boolean,
                    day: Int, dismissedDay: Int?): MotivationMessage? {
        if (content == null || !on || chosen.isEmpty() || teen || kids || dismissedDay == day) return null
        val topics = content.effectiveTopics(chosen, faith, teen)
        return content.pick(topics, day.toLong())
    }

    /** Hides the card for [day]; it comes back tomorrow. Nothing leaves the phone. */
    suspend fun dismissCard(ctx: Context, day: Int) { ctx.applicationContext.holyDataStore.edit { it[CARD_DISMISSED_DAY] = day } }

    /** What the setting row says: the chosen topics' names in the app's language, or "" when off. */
    fun summary(content: MotivationContent?, p: Preferences, faith: Boolean, teen: Boolean, appLanguage: String): String {
        if (content == null || !isOn(p)) return ""
        return content.effectiveTopics(topics(p), faith, teen)
            .mapNotNull { content.topic(it) }.joinToString(", ") { MotivationContent.text(it.label, appLanguage) }
    }
}
