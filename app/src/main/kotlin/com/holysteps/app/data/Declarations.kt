package com.holysteps.app.data

/**
 * Faith Declarations: short morning, afternoon and bedtime audio. Grace reads one bold, future-focused line at a time
 * ("Today is a good day") and leaves a pause for the listener to say it back.
 *
 * The scripts live in the generated [DECLARATIONS_DATA] (DeclarationsData.kt); everything else is here. Each one becomes
 * an ordinary [SanctuaryJourney], so the Sanctuary player ("sanctuary/<id>") plays it with Grace's recordings from the
 * voice pack "j_<id>", a sentence group at a time, like any other session. [DeclarationPlanner] brings them at the
 * times the person chose.
 */
data class Declaration(
    val id: String,
    /** morning | midday | bedtime */
    val slot: String,
    /** FAITH | WELLNESS */
    val mode: String,
    val title: String,
    val premium: Boolean,
    val script: String
)

object Declarations {
    /** Grace recorded every declaration, so she always reads them. */
    const val NARRATOR = "af_heart"
    const val FAITH = "FAITH"
    const val WELLNESS = "WELLNESS"

    /** The scripts, as generated. */
    val ITEMS: List<Declaration> get() = DECLARATIONS_DATA

    private val itemById: Map<String, Declaration> by lazy { DECLARATIONS_DATA.associateBy { it.id } }
    private val journeyById: Map<String, SanctuaryJourney> by lazy { DECLARATIONS_DATA.associate { it.id to journeyOf(it) } }

    /** Every declaration as a playable journey. */
    val ALL: List<SanctuaryJourney> get() = DECLARATIONS_DATA.mapNotNull { journeyById[it.id] }

    fun byId(id: String): SanctuaryJourney? = journeyById[id]
    fun declaration(id: String): Declaration? = itemById[id]
    fun isDeclaration(id: String): Boolean = itemById.containsKey(id)

    /** The part of the day a declaration belongs to (null for any other id). */
    fun slotOf(id: String): DeclarationPlanner.Slot? = itemById[id]?.let { DeclarationPlanner.Slot.of(it.slot) }

    fun isFor(d: Declaration, faith: Boolean): Boolean = d.mode.equals(if (faith) FAITH else WELLNESS, ignoreCase = true)

    /** Whether there is anything to offer in this mode at all (the Listen screen hides the section otherwise). */
    fun anyFor(faith: Boolean): Boolean = DECLARATIONS_DATA.any { isFor(it, faith) }

    /** One declaration as a Sanctuary journey: the slot decides its moment, ambience and scene. */
    fun journeyOf(d: Declaration): SanctuaryJourney {
        val slot = DeclarationPlanner.Slot.of(d.slot) ?: DeclarationPlanner.Slot.MORNING
        return SanctuaryJourney(
            id = d.id, title = d.title, subtitle = slot.label, moment = slot.moment, script = d.script,
            soundscape = slot.soundscape, scene = slot.scene, premium = d.premium, narrator = NARRATOR
        )
    }

    /**
     * The declarations to choose from for [slot] ("morning", "midday" or "bedtime"): this mode's only, and without a
     * plan only the free ones (all of them if none is free), the same rule as ListenPlanner's pool.
     */
    fun pool(slot: String, faith: Boolean, premiumOk: Boolean): List<SanctuaryJourney> =
        poolFrom(DECLARATIONS_DATA, slot, faith, premiumOk).mapNotNull { journeyById[it.id] }

    /** Pure: [pool] over any list of declarations. */
    fun poolFrom(items: List<Declaration>, slot: String, faith: Boolean, premiumOk: Boolean): List<Declaration> {
        val all = items.filter { it.slot.equals(slot, ignoreCase = true) && isFor(it, faith) }
        return if (premiumOk) all else all.filter { !it.premium }.ifEmpty { all }
    }
}
