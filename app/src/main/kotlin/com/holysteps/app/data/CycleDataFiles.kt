package com.holysteps.app.data

import android.content.Context

/**
 * The cycle records kept outside DataStore, for "Download my cycle data" and "Delete my data":
 * birth control (method, start, reminder time) and period products (products, change log, reminder settings) in
 * "women_care", "I'm avoiding pregnancy" in "fertility_prefs", and a partner's shared cycle code in "her_cycle".
 */
object CycleDataFiles {
    val FILES = listOf("women_care", "fertility_prefs", "her_cycle")

    /**
     * The files' values as readable text for the export: sealed values (LocalCrypto) opened with [open], string sets
     * joined with ", ". Pure, so it can be tested.
     */
    fun readable(files: Map<String, Map<String, *>>, open: (String) -> String?): Map<String, Map<String, String>> =
        files.filterKeys { it in FILES }.mapValues { (_, values) ->
            values.toSortedMap().mapValues { (_, v) ->
                when (v) {
                    is String -> open(v) ?: v
                    is Set<*> -> v.map { it.toString() }.sorted().joinToString(", ")
                    null -> ""
                    else -> v.toString()
                }
            }.filterValues { it.isNotEmpty() }
        }.filterValues { it.isNotEmpty() }

    fun export(ctx: Context): Map<String, Map<String, String>> = readable(
        FILES.associateWith { ctx.applicationContext.getSharedPreferences(it, Context.MODE_PRIVATE).all },
        open = { LocalCrypto.openString(it) },
    )

    /** Cancels every birth-control and period-product reminder, then clears the files. */
    fun deleteAll(ctx: Context) {
        runCatching { PeriodCare.cancelAll(ctx) }
        runCatching { BirthControl.set(ctx, m = BcMethod.NONE) }      // NONE cancels both birth-control alarms
        runCatching { BirthControl.doneTask(ctx) }
        FILES.forEach { ctx.applicationContext.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        runCatching { Fertility.setAvoiding(ctx, false); ctx.applicationContext.getSharedPreferences("fertility_prefs", Context.MODE_PRIVATE).edit().clear().commit() }
    }
}
