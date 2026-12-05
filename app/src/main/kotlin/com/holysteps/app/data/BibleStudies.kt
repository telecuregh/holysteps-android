package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject

/**
 * Bible studies read by Grace: 61 short studies, each a few KJV passages read word for word,
 * a question after each, takeaways and a prayer. Studies on subjects where Christians differ (baptism, the Lord's Supper,
 * gifts, church order and so on) come in three parts instead: "What Scripture says", "How Christians understand it"
 * (each main view stated fairly, no church named) and "Questions for you". The words live in assets/bible_studies.json (the same file the iPhone
 * bundles); each study plays in the Sanctuary player from Grace's pack "j_<id>". No denomination label is shown. The two
 * free studies are general ones every Christian tradition shares (Who Is Jesus? and Prayer); the rest come with the Faith plan.
 */
object BibleStudies {
    data class Study(val journey: SanctuaryJourney, val group: String, val minutes: Int)

    const val SERIES = "Bible studies"
    val FREE = setOf("study_who_is_jesus", "study_prayer")
    val GROUPS = listOf("Knowing God", "Salvation and new life", "Growing as a believer", "Heart and character",
        "Hard seasons", "Relationships", "Life and purpose", "The church and the future", "Great Bible people")

    @Volatile private var all: List<Study> = emptyList()
    val ALL: List<Study> get() = all

    fun init(ctx: Context) {
        if (all.isNotEmpty()) return
        all = runCatching { parse(ctx.assets.open("bible_studies.json").bufferedReader().use { it.readText() }) }.getOrDefault(emptyList())
    }

    /** Parses the studies file. Internal so the voice manifest test can read it without a phone. */
    internal fun parse(json: String): List<Study> {
        val arr = JSONObject(json).getJSONArray("studies")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val id = o.getString("id")
            Study(SanctuaryJourney(
                id = id, title = o.getString("title"), subtitle = o.optString("subtitle"),
                moment = SanctuaryMoment.STRENGTH, script = o.getString("script"),
                soundscape = Soundscape.NONE, scene = SceneKind.DAWN, premium = id !in FREE, narrator = "af_heart",
            ), o.optString("group"), o.optInt("minutes", 6))
        }
    }

    fun byId(id: String): SanctuaryJourney? = all.firstOrNull { it.journey.id == id }?.journey
    fun use(list: List<Study>) { all = list }
}
