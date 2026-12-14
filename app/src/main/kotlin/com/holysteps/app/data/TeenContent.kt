package com.holysteps.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Teen Mode's bundled content (assets/teen/<pack>_<lang>.json, built by audit/teen/tools/teen_build.py): Grace for
 * Teens, the Ready puberty and first-period guide, Phone Fast, Walk & Pray, the school and sports seasons, Exam Week
 * Calm, Teen Sleep, Made on Purpose (body image) and the teen sermon topics. Everything is on the phone; nothing is
 * fetched. Spanish falls back to English for a pack not translated yet.
 *
 * Formats: `narrated_script_v2` (studies with a script), `cards_v1` (guide cards in sections), `daily_prompts_v1`
 * (one day each, prompts), `sermon_topics_v1`. Health items carry `review: "awaiting_medical_review"` until the owner
 * records a clinician's sign-off. The app never shows that label: the health guides ([HEALTH_GUIDE_PACKS]) are left out
 * of Teen Mode until the sign-off is recorded ([shows]), and the other items simply show no label (TEEN-CONTRACT §2.3).
 */
object TeenContent {
    const val AWAITING_REVIEW = "awaiting_medical_review"

    /**
     * The teen health guides the console's clinician sign-off covers (teenCore.ts TEEN_HEALTH_ITEMS: the Ready puberty
     * and first-period guide, body image, teen sleep). Hidden in Teen Mode until [TeenMode.healthGuidesSignedOff].
     */
    val HEALTH_GUIDE_PACKS: Set<String> get() = setOf(Packs.READY, Packs.BODY_IMAGE, Packs.SLEEP)

    /** Whether Teen Mode may show [packId] now: every pack except the health guides, and those once signed off. */
    fun shows(packId: String): Boolean = packId !in HEALTH_GUIDE_PACKS || TeenMode.healthGuidesSignedOff

    /**
     * Pure: the teen content profile (GET /teen/content) records the clinician sign-off, that is, it names a reviewer
     * and marks every listed teen health item "reviewed". Anything else (no reviewer, an item left, no items, not JSON)
     * is false, so the guides stay hidden.
     */
    fun signedOff(profileJson: String?): Boolean = runCatching {
        val h = JSONObject(profileJson ?: return false).optJSONObject("health") ?: return false
        val name = h.optJSONObject("reviewer")?.optString("name").orEmpty()
        val items = h.optJSONArray("items") ?: return false
        name.isNotBlank() && items.length() > 0 && (0 until items.length()).all { items.optJSONObject(it)?.optString("status") == "reviewed" }
    }.getOrDefault(false)

    /** The packs, in the order the Teen hub lists them. */
    object Packs {
        const val GRACE = "grace_for_teens"
        const val READY = "ready_puberty_guide"
        const val PHONE_FAST = "phone_fast"
        const val WALK_PRAY = "walk_and_pray"
        const val SERMONS = "teen_sermon_topics"
        const val BODY_IMAGE = "body_image"
        const val EXAM = "exam_week_calm"
        const val SLEEP = "teen_sleep"
        val SEASONS = listOf("season_school_week", "season_finals_week", "season_game_day", "season_tryouts", "season_team_losses")
        /** Sports seasons are faith content inside Fitness: hidden when Faith in Fitness is off. */
        val SPORTS = setOf("season_game_day", "season_tryouts", "season_team_losses")
        val ALL = listOf(GRACE, READY, PHONE_FAST, WALK_PRAY, SERMONS, BODY_IMAGE, EXAM, SLEEP) + SEASONS
    }

    data class Entry(
        val id: String,
        val title: String,
        val subtitle: String = "",
        val day: Int = 0,
        val free: Boolean = true,
        /** The plan that opens it when not free ("faith", "fitness", "wellness"). */
        val plan: String? = null,
        val minutes: Int = 0,
        val verses: List<String> = emptyList(),
        /** The text to read: a narrated script, a guide card, or a day's prompts joined by blank lines. */
        val body: String = "",
        val section: String = "",
        /** "all", "girls" or "boys" (guide cards). */
        val forWho: String = "all",
        val sources: List<String> = emptyList(),
        val awaitingReview: Boolean = false,
        /** Walk & Pray: the day's walk ("15 minutes"); Phone Fast: the day's challenge. */
        val extra: String = "",
        val takeaways: List<String> = emptyList(),
        /** Daily prompts (Walk & Pray, Phone Fast): kind is "start", "verse", "middle", "end", "text" or "prayer". */
        val prompts: List<Prompt> = emptyList(),
        /** A narrated script Grace reads (narrated_script_v2): it plays from her pack "j_<id>" (TeenNarration). */
        val narrated: Boolean = false,
        /** The language of this item's text ("en", or "es" where the Spanish file has it). */
        val lang: String = "en",
    )

    /** One prompt of a day: [label] is set on the "Instead prayer". */
    data class Prompt(val kind: String, val text: String, val label: String = "")

    data class Pack(
        val id: String,
        val title: String,
        val about: String,
        val format: String,
        val planWhenLocked: String?,
        val awaitingReview: Boolean,
        val sections: List<String>,
        val entries: List<Entry>,
    )

    private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotBlank() }

    /** Pure: one pack file. Unknown formats give an empty pack, never a crash. */
    fun parse(text: String): Pack? = runCatching {
        val o = JSONObject(text)
        val format = o.optString("format")
        val review = o.optString("review") == AWAITING_REVIEW
        fun rev(e: JSONObject) = review || e.optString("review") == AWAITING_REVIEW
        val entries: List<Entry> = when (format) {
            "narrated_script_v2" -> o.optJSONArray("studies").objects().map { e ->
                Entry(e.optString("id"), e.optString("title"), e.optString("subtitle"), e.optInt("day", 0), e.optBoolean("free", true),
                    e.optString("plan").takeIf { it.isNotBlank() && it != "null" }, e.optInt("minutes", 0), e.optJSONArray("verses").strings(),
                    e.optString("script"), e.optString("group"), awaitingReview = rev(e), narrated = e.optString("script").isNotBlank())
            }
            "cards_v1" -> o.optJSONArray("cards").objects().map { e ->
                Entry(e.optString("id"), e.optString("title"), free = true, body = e.optString("body"), section = e.optString("section"),
                    forWho = e.optString("for", "all"), sources = e.optJSONArray("sources").strings(), awaitingReview = rev(e))
            }
            "daily_prompts_v1" -> o.optJSONArray("days").objects().map { e ->
                val prompts = prompts(e.optJSONArray("prompts"))
                Entry(e.optString("id"), e.optString("title"), e.optString("theme"), e.optInt("day", 0), e.optBoolean("free", true),
                    e.optString("plan").takeIf { it.isNotBlank() && it != "null" }, verses = listOfNotNull(e.optString("verse").takeIf { it.isNotBlank() }),
                    body = prompts.joinToString("\n\n") { it.text }, awaitingReview = rev(e),
                    extra = e.optString("walk").ifBlank { e.optString("challenge") }, prompts = prompts)
            }
            "sermon_topics_v1" -> o.optJSONArray("topics").objects().map { e ->
                Entry(e.optString("id"), e.optString("title"), free = true, verses = e.optJSONArray("key_verses").strings(),
                    body = (e.optJSONArray("summary").strings() + e.optJSONArray("bible_stories").strings().map { "• $it" } +
                        e.optJSONArray("real_life").strings()).joinToString("\n\n"),
                    takeaways = e.optJSONArray("takeaways").strings(), awaitingReview = rev(e))
            }
            else -> emptyList()
        }.filter { it.id.isNotBlank() && it.title.isNotBlank() }.map { it.copy(lang = o.optString("lang", "en").ifBlank { "en" }) }
        Pack(o.optString("pack"), o.optString("title"), o.optString("about"), format,
            o.optString("plan_when_locked").takeIf { it.isNotBlank() && it != "null" }, review, o.optJSONArray("sections").strings(), entries)
    }.getOrNull()

    /** A day's prompts: objects `{kind, text, label?}` (the bundled files), or plain strings (kind "text"). */
    private fun prompts(a: JSONArray?): List<Prompt> = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i ->
        val o = a.optJSONObject(i)
        if (o != null) Prompt(o.optString("kind", "text"), o.optString("text"), o.optString("label")).takeIf { it.text.isNotBlank() }
        else a.optString(i).takeIf { it.isNotBlank() }?.let { Prompt("text", it) }
    }

    /**
     * Pure: a day's prompts with Faith in Fitness Off: the walk only, with no verse and no prayer (content README §3).
     */
    fun walkOnly(prompts: List<Prompt>): List<Prompt> = prompts.filter { it.kind != "verse" && it.kind != "prayer" }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private val cache = HashMap<String, Pack?>()

    /** The pack [id] in the app's language (Spanish falls back to English); null when it isn't bundled yet. */
    fun pack(ctx: Context, id: String): Pack? {
        val lang = if (com.holysteps.app.i18n.I18n.spanish) "es" else "en"
        val key = "${id}_$lang"
        synchronized(cache) { if (cache.containsKey(key)) return cache[key] }
        fun read(l: String) = runCatching { ctx.assets.open("teen/${id}_$l.json").bufferedReader().use { it.readText() } }.getOrNull()?.let { parse(it) }
        val en = read("en")
        val p = if (lang == "en") en else merge(en, read(lang))
        synchronized(cache) { cache[key] = p }
        return p
    }

    /**
     * Pure: a translation laid over the English pack. Items the translation has replace the English ones by id; the
     * rest stay in English until they're translated, so a half-translated pack still has every day.
     */
    fun merge(en: Pack?, tr: Pack?): Pack? {
        if (en == null) return tr
        if (tr == null) return en
        val byId = tr.entries.associateBy { it.id }
        return en.copy(title = tr.title.ifBlank { en.title }, about = tr.about.ifBlank { en.about },
            sections = if (tr.sections.size == en.sections.size) tr.sections else en.sections,
            entries = en.entries.map { e -> byId[e.id]?.let { t -> if (tr.sections.size == en.sections.size) t else t.copy(section = e.section) } ?: e })
    }

    /** Is [e] of a pack whose locked plan is [plan] open for this person (free, or the plan held)? */
    fun open(e: Entry, held: Set<Plan>): Boolean = e.free || e.plan == null || Plan.fromKey(e.plan)?.let { it in held } ?: false
}
