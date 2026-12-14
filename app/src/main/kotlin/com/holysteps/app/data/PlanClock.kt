package com.holysteps.app.data

/**
 * The time plans are measured against. A plan or the free week ends on a date, so a phone whose clock is set back
 * (offline, where the server can't correct it) must not get the time back. This clock only moves forward:
 *
 *  • Online, it is the server's time (from an HTTPS answer), carried forward by the phone's uptime counter, which
 *    setting the clock doesn't touch.
 *  • Offline, it is the latest time this phone has ever seen, carried forward by the uptime counter since it was
 *    saved (within one boot), or the phone's clock if that is later. Setting the clock back changes nothing.
 *  • A phone that hasn't reached the server for [CHECK_IN_DAYS] days keeps its plans closed until it does, so a
 *    refund or an ended plan can't be outrun by staying offline.
 *
 * Its saved state lives in the encrypted settings store, and is dropped with the plan fields if that file is ever
 * swapped for an unencrypted one (see PlanGuard in LocalCrypto.kt).
 *
 * Until [start] is called (unit tests, the first moment of a launch) it is simply the phone's clock.
 */
object PlanClock {
    const val CHECK_IN_DAYS = 30
    private const val DAY_MS = 86_400_000L
    /** Server times before this are nonsense (a broken answer), and are ignored. */
    private const val EARLIEST_SERVER_MS = 1_767_225_600_000L   // 2026-01-01

    /** What is kept between launches. [boot] tells one boot from the next, since the uptime counter restarts with the phone. */
    data class Saved(val ms: Long = 0L, val elapsed: Long = 0L, val boot: Int = -1, val syncMs: Long = 0L)

    @Volatile private var started = false
    @Volatile private var saved = Saved()
    @Volatile private var boot = -1
    @Volatile private var elapsedNow: () -> Long = { 0L }
    @Volatile private var anchorMs = 0L
    @Volatile private var anchorElapsed = 0L

    /** The trusted time for [s] on a phone showing [wall], with the uptime counter at [elapsed] in boot [boot]. */
    fun advance(s: Saved, wall: Long, elapsed: Long, boot: Int): Long {
        val sameBoot = s.ms > 0L && boot >= 0 && boot == s.boot && elapsed >= s.elapsed
        val carried = if (sameBoot) s.ms + (elapsed - s.elapsed) else s.ms
        return maxOf(carried, wall)
    }

    /** True when plans wait for the phone to reach the server again. A phone that never checked in isn't held to it. */
    fun overdue(s: Saved, now: Long): Boolean = s.syncMs > 0L && now - s.syncMs > CHECK_IN_DAYS * DAY_MS

    fun start(fromStore: Saved, bootCount: Int, elapsed: () -> Long) {
        saved = fromStore
        boot = bootCount
        elapsedNow = elapsed
        started = true
    }

    /** The time to measure plans against. */
    fun now(): Long {
        val wall = System.currentTimeMillis()
        if (!started) return wall
        val e = elapsedNow()
        val a = anchorMs
        if (a > 0L && e >= anchorElapsed) return a + (e - anchorElapsed)
        return advance(saved, wall, e, boot)
    }

    /** True once this run has the server's time (not only the phone's clock or a saved value carried forward). */
    val anchored: Boolean get() = anchorMs > 0L

    /** True while plans stay closed until the phone reaches the server. */
    val locked: Boolean get() = started && anchorMs == 0L && overdue(saved, now())

    /** The server's time, just fetched. Returns false for an answer that can't be right. */
    fun onServerTime(serverMs: Long): Boolean {
        if (serverMs < EARLIEST_SERVER_MS) return false
        anchorElapsed = elapsedNow()
        anchorMs = serverMs
        saved = saved.copy(syncMs = serverMs)
        return true
    }

    /** What to save now, so the next launch carries on from here. The first save starts the check-in count. */
    fun snapshot(): Saved {
        val t = now()
        val s = Saved(ms = t, elapsed = elapsedNow(), boot = boot, syncMs = if (saved.syncMs > 0L) saved.syncMs else t)
        // With the server's time in hand a clock that once ran ahead is corrected; otherwise time never goes back.
        saved = s
        return s
    }
}
