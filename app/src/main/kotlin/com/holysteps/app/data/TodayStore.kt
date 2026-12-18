package com.holysteps.app.data

import android.content.Context

/**
 * Usage counts from here carry only the fixed event id: never the tip id, how the tip was matched, a cycle phase, a
 * sleep value or a plan.
 *
 * Where the Today card's ticks live: the app's sealed local store on this phone, one small file ("today_card") that is
 * also part of the person's own backup (Backup.SHARED_FILES). Only the three done flags and the time a day was
 * completed are kept per day; which verse, tip or thought it was is never written. Never sent anywhere.
 */
object TodayStore {
    const val FILE = "today_card"
    private const val K_DAYS = "days"

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(FILE)

    fun days(ctx: Context): Map<String, TodayProgress.Day> = TodayProgress.parse(prefs(ctx).getString(K_DAYS, null))

    private fun save(ctx: Context, days: Map<String, TodayProgress.Day>) {
        prefs(ctx).edit().putString(K_DAYS, TodayProgress.serialize(days)).apply()
    }

    /**
     * Ticks [step] for [date] and counts it (fixed ids only; nothing is counted in Teen Mode or a Kids Profile, see
     * [FeatureUse]). Returns the days as they are now.
     */
    fun tick(ctx: Context, date: String, step: TodayProgress.Step, now: Long = System.currentTimeMillis()): Map<String, TodayProgress.Day> {
        val change = TodayProgress.tick(days(ctx), date, step, now)
        if (!change.stepDone) return change.days
        save(ctx, change.days)
        FeatureUse.count(when (step) {
            TodayProgress.Step.WORD -> TodayPlan.EV_WORD_DONE
            TodayProgress.Step.WALK -> TodayPlan.EV_WALK_DONE
            TodayProgress.Step.CARE -> TodayPlan.EV_CARE_DONE
        })
        if (change.dayCompleted) FeatureUse.count(TodayPlan.EV_COMPLETE)
        return change.days
    }

    /** The person's own minutes for [date]'s walk. Kept on this phone only; never counted or sent. */
    fun setWalkMinutes(ctx: Context, date: String, minutes: Int): Map<String, TodayProgress.Day> {
        val next = TodayProgress.setWalkMinutes(days(ctx), date, minutes)
        save(ctx, next)
        return next
    }

    /** Takes back a tick made by hand. */
    fun untick(ctx: Context, date: String, step: TodayProgress.Step): Map<String, TodayProgress.Day> {
        val next = TodayProgress.untick(days(ctx), date, step)
        save(ctx, next)
        return next
    }
}
