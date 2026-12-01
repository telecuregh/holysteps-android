package com.holysteps.app.data

// ═══════════════════════════════════════════════════════════════════════════════
// Prayer garden: every prayer on the list is a plant. It grows with the days it is prayed for and only
// blooms when the prayer is marked answered. Nothing wilts. Pure logic here (unit tested); the screen is
// ui/screens/PrayerGardenScreen.kt.
// ═══════════════════════════════════════════════════════════════════════════════

object PrayerGarden {
    /** Plants that fit in one bed before the app suggests starting a new one. */
    const val BED_SIZE = 20

    /** Prayers a bed needs before its picture can show it fully grown. */
    const val FULL_BED = 6

    /** Days of prayer that grow a sprout into a stem, and a stem into a bud. */
    const val STEM_DAYS = 3
    const val BUD_DAYS = 7

    enum class Stage(val label: String) { SPROUT("Sprout"), STEM("Growing"), BUD("Bud"), BLOOM("In bloom") }

    fun stage(r: PrayerRequest): Stage = when {
        r.answered -> Stage.BLOOM
        r.daysPrayed >= BUD_DAYS -> Stage.BUD
        r.daysPrayed >= STEM_DAYS -> Stage.STEM
        else -> Stage.SPROUT
    }

    /** Days of prayer still needed to reach the next stage, or null when only an answer can change it. */
    fun daysToNext(r: PrayerRequest): Int? = when (stage(r)) {
        Stage.SPROUT -> (STEM_DAYS - r.daysPrayed).coerceAtLeast(1)
        Stage.STEM -> (BUD_DAYS - r.daysPrayed).coerceAtLeast(1)
        else -> null
    }

    /** True when the prayer is for someone else (pink); otherwise it is the user's own (purple). */
    fun forOthers(r: PrayerRequest): Boolean = r.forWhom.isNotBlank() &&
        r.forWhom.trim().lowercase() !in setOf("me", "myself", "self", "i", "yo", "mí", "mi")

    /** The plants in [bed], oldest first so each keeps its place in the soil. */
    fun plants(all: List<PrayerRequest>, bed: Int): List<PrayerRequest> =
        all.filter { it.bed == bed }.sortedBy { it.createdMs }

    /** Earlier beds (keepsakes), newest first, each with its plants. */
    fun pastBeds(all: List<PrayerRequest>, current: Int): List<Pair<Int, List<PrayerRequest>>> =
        all.filter { it.bed < current }.groupBy { it.bed }.toSortedMap(compareByDescending { it })
            .map { (b, list) -> b to list.sortedBy { it.createdMs } }

    /** The pictures of the one garden, in growth order. Each name is a drawable in res/drawable-nodpi. */
    enum class Scene(val drawable: String) {
        EMPTY("garden_empty"), SEEDS("garden_seeds"), SPROUTS("garden_sprouts"), SEEDLINGS("garden_seedlings"),
        STEMS("garden_stems"), BUDS("garden_buds"), BLOOM("garden_bloom")
    }

    /**
     * Which picture of the garden fits these plants: the bed's average growth (sprout 0, stem 1, bud 2, bloom 3),
     * so the whole garden fills in as the prayers in it grow. Each plant's own stage shows on its marker.
     */
    fun scene(plants: List<PrayerRequest>): Scene {
        if (plants.isEmpty()) return Scene.EMPTY
        // Freshly planted: every prayer prayed on one day only, none answered yet.
        if (plants.all { !it.answered && it.daysPrayed <= 1 }) return Scene.SEEDS
        // A bed looks full only once it holds a few prayers: one answered prayer is a single flower, not a meadow.
        val avg = plants.sumOf { stage(it).ordinal }.toDouble() / maxOf(plants.size, FULL_BED)
        return when {
            avg < 0.5 -> Scene.SPROUTS
            avg < 1.0 -> Scene.SEEDLINGS
            avg < 1.75 -> Scene.STEMS
            avg < 2.5 -> Scene.BUDS
            else -> Scene.BLOOM
        }
    }

    /** Pictures to try in order if [scene]'s own picture is missing (always ends at one that ships). */
    fun fallbacks(scene: Scene): List<Scene> =
        Scene.values().toList().subList(0, scene.ordinal + 1).reversed().filter { it != Scene.EMPTY || scene == Scene.EMPTY }
            .let { if (scene == Scene.SEEDS) it + Scene.SPROUTS else it }

    /**
     * Where plant [index] sits on the picture, as fractions of its width and height. The soil bed is the
     * lower part of the picture and narrows toward the back, so rows further back are narrower and smaller.
     * Returns x, y and a size scale.
     */
    fun spot(index: Int): Triple<Float, Float, Float> {
        val i = index % BED_SIZE
        val row = i / 5                // fill the front row first (row 0 = front)
        val col = i % 5
        val depth = row / 3f           // 0 = front, 1 = back
        val y = 0.92f - depth * 0.26f
        val left = 0.07f + depth * 0.07f
        val right = 0.93f - depth * 0.07f
        val stagger = if (row % 2 == 1) 0.5f / 5f else 0f
        val jitter = (((i * 37) % 11) - 5) / 400f
        val x = left + (right - left) * ((col + 0.5f) / 5f + stagger - 0.05f).coerceIn(0.05f, 0.95f) + jitter
        return Triple(x, y, 1f - depth * 0.35f)
    }

    /** The bed's tally for the header and the share card. */
    data class Tally(val plants: Int, val answered: Int, val praying: Int, val daysOfPrayer: Int)

    fun tally(plants: List<PrayerRequest>): Tally = Tally(
        plants = plants.size,
        answered = plants.count { it.answered },
        praying = plants.count { !it.answered },
        daysOfPrayer = plants.sumOf { it.daysPrayed }
    )
}
