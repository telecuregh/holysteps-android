package com.holysteps.app.data

import android.content.Context

/**
 * Grace reads Teen Mode's narrated packs (TEEN-CONTRACT "Narration"): Grace for Teens, Made on Purpose (body image),
 * the five school and sports seasons, Exam Week Calm and Teen Sleep. They play exactly like the Bible studies: each
 * item is a Sanctuary journey whose id is the item id ("teen_dev_01"), recorded as Grace's pack "j_<item id>" under
 * af_heart (English) and es_heart (Spanish), each line keyed by narrationKey() of the words the app cuts
 * (narrationItems, sentence groups of 40+ characters). A pack the server doesn't have yet plays nothing and the player
 * says "Audio not available yet".
 *
 * Walk & Pray and Phone Fast are daily prompts with no script, so they aren't narrated (they're read on screen).
 */
object TeenNarration {
    /** The packs with narrated scripts, in the order the recorder takes them. */
    val PACKS: List<String> = listOf(TeenContent.Packs.GRACE, TeenContent.Packs.BODY_IMAGE) + TeenContent.Packs.SEASONS +
        listOf(TeenContent.Packs.EXAM, TeenContent.Packs.SLEEP)

    /** Every narrated item id has this shape ("teen_dev_01" … "teen_sleep_05"). */
    private val ID = Regex("^teen_(dev|body|school|finals|game|tryout|loss|exam|sleep)_\\d{2}$")

    fun isTeenId(id: String?): Boolean = id != null && ID.matches(id)

    /** Grace's voice pack for an item: "j_<item id>", the same rule as every journey (VoicePacks.journeyPackId). */
    fun packId(itemId: String): String = "j_$itemId"

    @Volatile private var app: Context? = null
    fun init(ctx: Context) { app = ctx.applicationContext }

    /** Grace's packs of the paid items: the recorder lists them in the server's premium.json, so they download only with a plan. */
    fun paidPackIds(): Set<String> {
        val ctx = app ?: return emptySet()
        return paidPackIds(PACKS.mapNotNull { runCatching { TeenContent.pack(ctx, it) }.getOrNull() })
    }

    /** Pure: the packs of the narrated items that aren't free. */
    internal fun paidPackIds(packs: List<TeenContent.Pack>): Set<String> =
        packs.flatMap { it.entries }.filter { it.narrated && !it.free }.map { packId(it.id) }.toSet()

    /**
     * Pure: the journey Grace reads for [e]. Spanish items ([TeenContent.Entry.lang] "es") are Grace's Spanish voice
     * (es_heart); the rest af_heart. Access is checked before it opens (TeenContent.open), so the journey itself isn't
     * marked premium: the player's own paywall is for the adult Sanctuary.
     */
    fun journey(e: TeenContent.Entry): SanctuaryJourney {
        val night = e.id.startsWith("teen_sleep_")
        return SanctuaryJourney(
            id = e.id, title = e.title, subtitle = e.subtitle.ifBlank { e.section },
            moment = if (night) SanctuaryMoment.SLEEP else SanctuaryMoment.STRENGTH, script = e.body,
            soundscape = if (night) Soundscape.RAIN else Soundscape.NONE, scene = if (night) SceneKind.NIGHT else SceneKind.DAWN,
            premium = false,
            narrator = if (e.lang == "es") com.holysteps.app.audio.VoicePacks.SPANISH_NARRATOR else "af_heart",
        )
    }

    /** The journey for a teen item id, in the app's language (for "sanctuary/<id>" opened by a link or after a restart). */
    fun byId(id: String): SanctuaryJourney? {
        if (!isTeenId(id)) return null
        val ctx = app ?: return null
        for (p in PACKS) {
            val e = TeenContent.pack(ctx, p)?.entries?.firstOrNull { it.id == id && it.narrated } ?: continue
            return journey(e)
        }
        return null
    }
}
