package com.holysteps.app.data

import android.app.Activity
import android.content.Context

/**
 * Google Play's in-app review card, asked for only after a good moment (a 7-day walking or prayer streak) and at
 * most once every 90 days. Play decides whether the card actually shows (it has its own quota) and never tells us
 * whether the person rated, so nothing here depends on the answer. Play build only: other builds have no Play listing.
 */
object ReviewPrompt {
    private const val PREFS = "review_prompt"
    private const val KEY_LAST = "last_asked_at"
    const val GAP_MS = 90L * 24 * 60 * 60 * 1000
    const val STREAK_DAYS = 7

    /** Pure rule: a positive moment, and the last ask was 90+ days ago (or never). */
    fun due(walkStreak: Int, prayerStreak: Int, lastAskedAt: Long, now: Long): Boolean =
        (walkStreak >= STREAK_DAYS || prayerStreak >= STREAK_DAYS) && (lastAskedAt <= 0L || now - lastAskedAt >= GAP_MS)

    fun maybeAsk(activity: Activity, walkStreak: Int, prayerStreak: Int) {
        if (!WebPayments.viaPlay) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!due(walkStreak, prayerStreak, prefs.getLong(KEY_LAST, 0L), now)) return
        prefs.edit().putLong(KEY_LAST, now).apply()
        runCatching {
            val manager = com.google.android.play.core.review.ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { task ->
                if (task.isSuccessful && !activity.isFinishing) {
                    runCatching { manager.launchReviewFlow(activity, task.result) }
                }
            }
        }
    }
}
