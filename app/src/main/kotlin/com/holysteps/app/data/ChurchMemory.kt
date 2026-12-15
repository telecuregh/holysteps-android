package com.holysteps.app.data

import android.content.Context

/**
 * Remembers on this phone that the person has had a church (Complete or a church seat), so after a plan ends the
 * "My church" tile stays in place, locked, saying the church is kept, instead of disappearing.
 */
object ChurchMemory {
    private const val PREFS = "church_memory"
    const val LOCKED_SUB = "Your church is kept. Complete opens it again."

    fun had(ctx: Context): Boolean =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("had", false)

    fun markHad(ctx: Context) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("had", true).apply()
    }

    /** How the tile shows: open with access, locked if they've had a church before, otherwise not shown. */
    enum class Tile { OPEN, LOCKED, HIDDEN }

    fun tile(canUse: Boolean, hadBefore: Boolean): Tile = when {
        canUse -> Tile.OPEN
        hadBefore -> Tile.LOCKED
        else -> Tile.HIDDEN
    }
}
