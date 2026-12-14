package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject

/**
 * Bible studies read by Grace: 61 short studies, each a few KJV passages read word for word,
 * a question after each, takeaways and a prayer. Studies on subjects where Christians differ (baptism, the Lord's Supper,
 * gifts, church order and so on) come in three parts instead: "What Scripture says", "How Christians understand it"
 * (each main view stated fairly, no church named) and "Questions for you". The words live in assets/bible_studies.json (the same file the iPhone
 * bundles); in Spanish assets/bible_studies_es.json (Reina-Valera 1909, read by Grace in Spanish, "es_heart"). Each study plays in the Sanctuary player from Grace's pack "j_<id>". No denomination label is shown. The two
 * free studies are general ones every Christian tradition shares (Who Is Jesus? and Prayer); the rest come with the Faith plan.
 */
object BibleStudies {
    /** [group] is the English group (the chips filter by it); [groupLabel] is what the chip shows in the app's language. */
    data class Study(val journey: SanctuaryJourney, val group: String, val minutes: Int, val groupLabel: String = group)

    const val SERIES = "Bible studies"
    val FREE = setOf("study_who_is_jesus", "study_prayer")
    val GROUPS = listOf("Knowing God", "Salvation and new life", "Growing as a believer", "Heart and character",
        "Hard seasons", "Relationships", "Life and purpose", "The church and the future", "Great Bible people")

    @Volatile private var all: List<Study> = emptyList()
    /** The Spanish studies (assets/bible_studies_es.json: same ids, Reina-Valera 1909, read by Grace in Spanish). */
    @Volatile private var spanishAll: List<Study> = emptyList()

    /** The studies in the app's language: in Spanish each study's Spanish text, or the English one if it has none. */
    val ALL: List<Study> get() = localize(all, spanishAll, com.holysteps.app.i18n.I18n.spanish)

    /** True when the list shown is the Spanish one (its Scripture is the Reina-Valera 1909, not the KJV). */
    val inSpanish: Boolean get() = com.holysteps.app.i18n.I18n.spanish && spanishAll.isNotEmpty()

    fun init(ctx: Context) {
        if (all.isEmpty()) all = runCatching { parse(ctx.assets.open("bible_studies.json").bufferedReader().use { it.readText() }) }.getOrDefault(emptyList())
        if (spanishAll.isEmpty()) spanishAll = runCatching {
            parse(ctx.assets.open("bible_studies_es.json").bufferedReader().use { it.readText() }, spanish = true)
        }.getOrDefault(emptyList())
    }

    /**
     * Parses a studies file. Internal so the voice manifest test can read it without a phone. A [spanish] file's
     * studies are Grace's Spanish recordings (narrator es_heart, the same pack "j_<id>" in the es_heart folder, keyed by
     * the Spanish words).
     */
    internal fun parse(json: String, spanish: Boolean = false): List<Study> {
        val arr = JSONObject(json).getJSONArray("studies")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val id = o.getString("id")
            Study(SanctuaryJourney(
                id = id, title = o.getString("title"), subtitle = o.optString("subtitle"),
                moment = SanctuaryMoment.STRENGTH, script = o.getString("script"),
                soundscape = Soundscape.NONE, scene = SceneKind.DAWN, premium = id !in FREE,
                narrator = if (spanish) com.holysteps.app.audio.VoicePacks.SPANISH_NARRATOR else "af_heart",
            ), o.optString("group"), o.optInt("minutes", 6))
        }
    }

    /**
     * Pure: the list to show. In English the English studies. In Spanish each study's Spanish version (title, subtitle,
     * script, narrator), keeping the English group as the filter key and showing the Spanish group; a study with no
     * Spanish version stays English.
     */
    internal fun localize(english: List<Study>, spanish: List<Study>, inSpanish: Boolean): List<Study> {
        if (!inSpanish || spanish.isEmpty()) return english
        val es = spanish.associateBy { it.journey.id }
        return english.map { en ->
            es[en.journey.id]?.let { s -> s.copy(group = en.group, groupLabel = s.group.ifBlank { en.group }) } ?: en
        }
    }

    fun byId(id: String): SanctuaryJourney? = ALL.firstOrNull { it.journey.id == id }?.journey
    fun use(list: List<Study>) { all = list }
    internal fun useSpanish(list: List<Study>) { spanishAll = list }
}
