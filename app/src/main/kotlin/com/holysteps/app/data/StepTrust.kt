package com.holysteps.app.data

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestoreException
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * This account's daily allowance for leaderboards, missions and church totals, as HolySteps' server last gave it
 * (TrustReporter asks; firestore.rules enforce it). Two things happen with it here:
 *
 *  - [clip]: a total is never sent above what the rules would accept (the allowance times the days since the start,
 *    today included, plus a day for time zones), so an unusually big day lowers what is sent instead of the whole
 *    update being refused.
 *  - [sign]: once the server has checked this phone's hardware attestation it hands the app a key. Each total is signed
 *    with it and the rules check the signature, so a changed copy of the app signed in to the same account can't post
 *    as this one. Without a key the total goes out unsigned and gets the open allowance ([send] does both).
 */
object StepTrust {
    private const val PREFS = "step_trust"
    private const val K_CAP = "cap"
    private const val K_TIER = "tier"
    private const val K_KEY = "key"
    private const val K_AT = "at"

    const val FULL = 35_000
    const val LIMITED = 15_000
    /** 15 December 2026, 00:00 UTC. Until then an account the server hasn't vouched for keeps the full allowance. */
    const val GRACE_END_MS = 1_797_292_800_000L
    /** The server's answer counts for a week, as its record does in the rules. */
    private const val FRESH_MS = 7 * 86_400_000L

    /** What the rules allow an account they know nothing about. */
    fun openAllowance(nowMs: Long): Int = if (nowMs < GRACE_END_MS) FULL else LIMITED

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Keeps the server's answer. [key] null: this answer carried none, so an earlier one stays (it is still the server's). */
    fun save(ctx: Context, cap: Int, tier: String, key: String?, nowMs: Long = System.currentTimeMillis()) {
        val e = prefs(ctx).edit().putInt(K_CAP, cap.coerceIn(0, FULL)).putString(K_TIER, tier.take(12)).putLong(K_AT, nowMs)
        if (key != null && Regex("[A-Za-z0-9_-]{32,64}").matches(key)) e.putString(K_KEY, key)
        if (tier == "blocked") e.remove(K_KEY)
        e.apply()
    }

    private fun fresh(ctx: Context, nowMs: Long): Boolean { val at = prefs(ctx).getLong(K_AT, 0L); return at > 0 && nowMs - at in 0..FRESH_MS }

    /** Whether money challenges can work on this phone. The server (stakes.ts) only takes them from a phone it has
     *  vouched for: a current key from a passed hardware or Play check, and not blocked. */
    enum class MoneyReadiness { READY, UNKNOWN, NOT_VOUCHED, BLOCKED }

    fun moneyReadiness(ctx: Context, nowMs: Long = System.currentTimeMillis()): MoneyReadiness = when {
        prefs(ctx).getString(K_TIER, "") == "blocked" -> MoneyReadiness.BLOCKED
        key(ctx, nowMs) != null -> MoneyReadiness.READY
        !fresh(ctx, nowMs) -> MoneyReadiness.UNKNOWN          // never asked, or the answer is over a week old
        else -> MoneyReadiness.NOT_VOUCHED                     // the server answered, but the phone's check didn't pass
    }

    fun key(ctx: Context, nowMs: Long = System.currentTimeMillis()): String? =
        if (fresh(ctx, nowMs)) prefs(ctx).getString(K_KEY, null)?.takeIf { it.length >= 32 } else null

    /**
     * The allowance a write gets, as the rules will work it out: above the open allowance only when [signed] with a
     * key from a fresh answer, and never above a limit the server has set, however old that answer is.
     */
    fun cap(ctx: Context, signed: Boolean, nowMs: Long = System.currentTimeMillis()): Int =
        allowance(prefs(ctx).getInt(K_CAP, -1), fresh(ctx, nowMs), signed, nowMs)

    /** [stored]: the allowance the server last gave (-1: none yet). The same choice as the rules' stepAllowance. */
    internal fun allowance(stored: Int, fresh: Boolean, signed: Boolean, nowMs: Long): Int {
        val open = openAllowance(nowMs)
        if (stored < 0) return open
        return if (signed && fresh) stored else minOf(stored, open)
    }

    /** The most steps a total counted since [startYmd] (yyyy-MM-dd) can hold at [nowMs]. The same sum as the rules' stepsFit. */
    internal fun room(cap: Int, startYmd: String, maxDays: Int, nowMs: Long): Long {
        val startMs = try { LocalDate.parse(startYmd).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() } catch (_: Exception) { return 0L }
        val since = nowMs - startMs
        if (since <= -54_000_000L) return 0L                       // a start more than 15 hours ahead of UTC is no time zone
        val days = if (since < 0) -1L else since / 86_400_000L
        return cap.toLong() * minOf(days + 2, maxDays.toLong())
    }

    /** A week's total may hold at most this many days' worth (the week, and a day for time zones). The rules' number. */
    const val WEEK_DAYS = 8
    /** No such limit for a mission or a church challenge, in effect. The rules' number. */
    const val MISSION_DAYS = 100_000

    /** [steps] counted since [startYmd], lowered to what the rules accept from a write that is [signed] or not. */
    fun clip(ctx: Context, steps: Long, startYmd: String, maxDays: Int, signed: Boolean, nowMs: Long = System.currentTimeMillis()): Long =
        steps.coerceIn(0L, room(cap(ctx, signed, nowMs), startYmd, maxDays, nowMs))

    /**
     * Sends step totals the way the rules will take them. With a key: signed, at the allowance the server gave this
     * phone. Without one, or if the signed totals are refused (the key was replaced since, or the rules on the server
     * are older than this app): unsigned, at the open allowance, the way earlier versions of the app sent them.
     * [attempt] works out and writes the totals for one try; it is told whether to sign them.
     */
    internal suspend fun <T> send(ctx: Context, attempt: suspend (signed: Boolean) -> T): T {
        if (key(ctx) != null) {
            try { return attempt(true) }
            catch (e: FirebaseFirestoreException) { if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e }
        }
        return attempt(false)
    }

    internal fun signature(key: String, payload: String): String =
        MessageDigest.getInstance("SHA-256").digest("$key:$payload".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /** The signature for [payload] (the ids and numbers of one write, exactly as the rules join them), or null without a key. */
    fun sign(ctx: Context, payload: String): String? = key(ctx)?.let { signature(it, payload) }

    fun missionPayload(groupId: String, start: String, steps: Long) = "$groupId:$start:$steps"
    fun leaguePayload(leagueId: String, steps: Long, workouts: Int) = "$leagueId:$steps:$workouts"
    fun churchPayload(churchId: String, weekKey: String, weekSteps: Long, challengeKey: String, challengeSteps: Long) =
        "$churchId:$weekKey:$weekSteps:$challengeKey:$challengeSteps"
}

/**
 * Which of a day's steps count in leagues, group missions and church totals: the ones this app measured for this
 * account. A day's own count can also hold steps that nothing measured here, and those are kept apart ("uncounted",
 * yyyy-MM-dd to steps) so they still show in the person's own day but never reach a group:
 *
 *  - steps typed in ("Log a walk");
 *  - everything that was on the phone when another account signed in on it (the same steps would count twice);
 *  - everything that came from a backup, until the backup proves to be this account's own: the app signs the step
 *    history it backs up with the account's key ([StepTrust.sign]), and a restored history counts again only when
 *    that signature fits. A backup file put together by hand has no way to carry one.
 *
 * A ring or watch that counted a day vouches for it: what it counted is measured, whatever was typed in before.
 * Pure, so it is tested (StepTrustTest).
 */
internal object GroupSteps {
    /** Steps per day that count in groups: the day's count less what wasn't measured here, and never more than a day can hold. */
    fun counted(history: Map<String, Int>, uncounted: Map<String, Int>): Map<String, Int> =
        if (uncounted.isEmpty()) history.mapValues { it.value.coerceIn(0, StepRules.DAY_MAX) }
        else history.mapValues { (d, n) -> (n - (uncounted[d] ?: 0)).coerceIn(0, StepRules.DAY_MAX) }

    /**
     * What is still unmeasured on a day that had [existing] steps, [uncounted] of them unmeasured, after a ring or
     * watch counted [wearable] that day (the day's count becomes the larger of the two, never their sum).
     */
    fun afterWearable(existing: Int, uncounted: Int, wearable: Long): Int {
        val total = maxOf(existing.toLong(), wearable)
        val measured = maxOf((existing - uncounted).coerceAtLeast(0).toLong(), wearable)
        return (total - measured).coerceAtLeast(0L).toInt()
    }

    /** Every step counted so far, held back: for another account's steps, or a backup's. [more]: steps not yet in the history (the background ledger, today's running count). */
    fun disown(history: Map<String, Int>, more: Map<String, Int> = emptyMap()): Map<String, Int> =
        (history.keys + more.keys).associateWith { d -> maxOf(history[d] ?: 0, 0) + maxOf(more[d] ?: 0, 0) }.filterValues { it > 0 }

    /**
     * A restored backup proved to be this account's own. Its days count again, except what it had held back itself
     * ([restoredUncounted]) and what has been held back since the restore ([uncountedNow] above the restored history).
     */
    fun reown(uncountedNow: Map<String, Int>, restoredHistory: Map<String, Int>, restoredUncounted: Map<String, Int>): Map<String, Int> =
        (uncountedNow.keys + restoredUncounted.keys).associateWith { d ->
            (restoredUncounted[d] ?: 0).coerceAtLeast(0) + ((uncountedNow[d] ?: 0) - (restoredHistory[d] ?: 0).coerceAtLeast(0)).coerceAtLeast(0)
        }.filterValues { it > 0 }

    /** What the backup's signature is made over: the step history and the held-back steps exactly as they are stored. */
    fun backupPayload(history: String, uncounted: String): String = "backup:$history|$uncounted"
}

/** What the trust report says about recent days: steps counted, and how many were on recorded GPS walks. Pure, so it is tested. */
internal object TrustDays {
    /** Shorter than this per step and the steps weren't taken along the route (a real stride is 0.5 m and up). */
    private const val MIN_STRIDE_M = 0.3

    fun localDay(ms: Long): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(ms))

    /**
     * Steps per day that a recorded outdoor walk backs up: the walk kept its GPS route and covered real ground. A
     * walk's steps count only as far as its distance carries them, so steps counted on the spot add nothing.
     * (Fixes from a mock-location app never reach a route: see LocationIntegrityChecker.)
     */
    fun verifiedByDay(walks: List<WalkRecord>, dayOf: (Long) -> String): Map<String, Int> {
        val out = HashMap<String, Int>()
        for (w in walks) {
            if (w.venue != WalkVenue.OUTDOOR || !w.hasRoute || w.distanceM <= 0 || w.steps <= 0) continue
            val backed = minOf(w.steps.toLong(), (w.distanceM / MIN_STRIDE_M).toLong()).toInt()
            val day = dayOf(w.startMs)
            out[day] = (out[day] ?: 0) + backed
        }
        return out
    }

    /** The newest [days] days up to [today] that have steps: day to (counted, of which on recorded walks). */
    fun summarize(byDay: Map<String, Int>, verified: Map<String, Int>, today: String, days: Int = 8): Map<String, Pair<Int, Int>> =
        byDay.filter { (d, n) -> d <= today && n > 0 && Regex("\\d{4}-\\d{2}-\\d{2}").matches(d) }
            .entries.sortedByDescending { it.key }.take(days)
            .associate { (d, n) -> d to (n to minOf(n, verified[d] ?: 0)) }

    /**
     * Subpoena-free (1.4.392): the trust report no longer carries a day-by-day step history. The phone works out the
     * one number the server's rule needs (trustCore.ts unverifiedDaily): over the last seven finished days, the average
     * steps a day that no recorded GPS walk backs up, rounded to the nearest 1,000. Null with under five finished days,
     * as on the server. No dates and no daily totals leave the phone.
     */
    fun unverifiedDaily(summary: Map<String, Pair<Int, Int>>, today: String): Int? {
        val done = summary.filterKeys { it < today }.entries.sortedByDescending { it.key }.take(7)
        if (done.size < 5) return null
        val avg = done.sumOf { (_, v) -> (v.first - v.second).coerceAtLeast(0).toLong() } / done.size
        return (((avg + 500) / 1000) * 1000).toInt()
    }
}
