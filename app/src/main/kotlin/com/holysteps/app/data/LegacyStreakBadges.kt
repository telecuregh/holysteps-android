package com.holysteps.app.data

import android.content.Context

/**
 * What people earned before patent design-around P2 (Dec 2026) stays earned. Owner rule: no change may take anything
 * away from a current user, so points, streak counts and badges already earned are never taken back, and the flat
 * points per goal day ([StreakRewards]) apply from now on only.
 *
 * Once, the first time this version opens with the person's data loaded, the phone notes the walking-streak badges
 * they already had ("7-Day Walk Streak", "30-Day Walk Streak") and the step-goal pledges they had already kept. Those
 * keep showing and keep counting toward "Challenges Won". From then on the walking streak's length earns no new badge,
 * and a newly kept step-goal pledge doesn't count toward a badge. Kept on this phone and in the encrypted backup.
 */
object LegacyStreakBadges {
    data class Snapshot(val walk7: Boolean = false, val walk30: Boolean = false, val stepPledgesKept: Set<String> = emptySet())

    /** Pure: what to keep, from the person's state at the moment this version first opened. */
    fun take(walkStreakDays: Int, challenges: List<Challenge>): Snapshot = Snapshot(
        walk7 = walkStreakDays >= 7,
        walk30 = walkStreakDays >= 30,
        stepPledgesKept = challenges.filter { it.metric == ChallengeMetric.STEP_GOAL && it.status == ChallengeStatus.SUCCEEDED }.map { it.id }.toSet(),
    )

    /** "Challenges Won": every kept prayer (practice) pledge, plus step-goal pledges kept before the change. */
    fun challengesWon(challenges: List<Challenge>, snap: Snapshot): Int = challenges.count {
        it.status == ChallengeStatus.SUCCEEDED && (StreakRewards.celebratesCompletion(it.metric) || it.id in snap.stepPledgesKept)
    }

    fun serialize(s: Snapshot): String =
        listOf(if (s.walk7) "1" else "0", if (s.walk30) "1" else "0", s.stepPledgesKept.sorted().joinToString(",")).joinToString("|")

    fun parse(raw: String?): Snapshot {
        val p = (raw ?: "").split("|")
        return Snapshot(p.getOrNull(0) == "1", p.getOrNull(1) == "1",
            p.getOrNull(2).orEmpty().split(",").filter { it.isNotBlank() }.toSet())
    }

    /** In the encrypted backup (Backup.SHARED_FILES), so a restored phone keeps what was earned. */
    const val PREFS = "patent_designarounds"
    private const val KEY = "p2_legacy_badges"

    /** Notes what was already earned, the first time only (later calls change nothing). */
    fun snapshotOnce(ctx: Context, state: AppState) {
        if (!state.loaded) return
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (p.contains(KEY)) return
        p.edit().putString(KEY, serialize(take(state.walkStreakDays, state.challenges))).apply()
    }

    /**
     * After a restore from a backup made before this version (it has no snapshot): the note taken on this phone was of
     * a fresh, empty install, so it is dropped and taken again from the restored data at the next start.
     */
    fun forgetAfterOlderRestore(ctx: Context) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).commit()
    }

    /** What was kept, or an empty snapshot before [snapshotOnce] ran. */
    fun load(ctx: Context): Snapshot =
        parse(ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))
}
