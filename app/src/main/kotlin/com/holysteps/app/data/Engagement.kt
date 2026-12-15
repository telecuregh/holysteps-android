package com.holysteps.app.data

import android.content.Context

/** Why the user came (asked once in onboarding, "What brings you here?"). Decides which tab opens first, the same
 *  rule as iOS EngagementStore. Stored on this phone only. */
enum class Persona(val emoji: String, val label: String, val blurb: String) {
    CYCLE("🌸", "Cycle & women's wellness", "Periods, fertility, pregnancy, and how you feel through every phase."),
    MENS_HEALTH("💚", "Men's wellness", "Screenings, fitness, and mental health built for men."),
    FAITH("🕊️", "Faith & prayer", "Daily devotionals, scripture, sermons, and prayer."),
    FITNESS("👣", "Fitness & steps", "Walking goals, workouts, and faith on the move."),
    UNSET("", "", "");

    /** The bottom tab to open after onboarding, or null for Home. The health tab follows gender, like iOS. */
    fun openingRoute(isMale: Boolean): String? = when (this) {
        CYCLE, MENS_HEALTH -> if (isMale) "mens_health" else "cycle"
        FITNESS -> "walk"
        FAITH -> "faith"
        UNSET -> null
    }
}

object Engagement {
    private const val PREFS = "engagement"
    fun persona(ctx: Context): Persona =
        runCatching { Persona.valueOf(ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("persona", "UNSET")!!) }
            .getOrDefault(Persona.UNSET)
    fun setPersona(ctx: Context, p: Persona) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("persona", p.name).apply()
    }

    /** Everything picked in "What brings you here?", in the order chosen (several are allowed, like iOS). */
    fun personas(ctx: Context): List<Persona> {
        val saved = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("personas", "").orEmpty()
            .split(',').mapNotNull { n -> runCatching { Persona.valueOf(n) }.getOrNull() }.filter { it != Persona.UNSET }
        return saved.ifEmpty { persona(ctx).takeIf { it != Persona.UNSET }?.let { listOf(it) } ?: emptyList() }
    }

    /** Saves every pick; the first one is the persona that decides the opening tab. */
    fun setPersonas(ctx: Context, list: List<Persona>) {
        val clean = list.filter { it != Persona.UNSET }
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("personas", clean.joinToString(",") { it.name })
            .putString("persona", (clean.firstOrNull() ?: Persona.UNSET).name).apply()
    }
}
