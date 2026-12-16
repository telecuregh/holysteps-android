package com.holysteps.app.data

import android.content.Context
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The optional app lock, like drip (LOCAL-ONLY-CONTRACT 2.2; IN-APP-STRINGS 4): off by default. When on, HolySteps
 * asks for the phone's fingerprint, face or passcode, or a HolySteps password, when it opens and when it comes back
 * after the chosen time away. The password is never stored: only a PBKDF2-SHA256 (600,000 rounds) hash with a random
 * salt, sealed on this phone. Forgetting it means restoring from the backup file (L5); HolySteps can't reset it.
 * The Cycle, Freedom and Kids locks stay as extra locks inside the app.
 */
object AppLock {
    private const val FILE = "hs_app_lock"
    const val MODE_DEVICE = "device"
    const val MODE_PASSWORD = "password"
    /** The lock was on, but its settings can't be read now: fail closed (the phone's own lock, or restore). */
    const val MODE_UNREADABLE = "unreadable"
    const val ROUNDS = 600_000
    const val MIN_PASSWORD = 6
    /** Wrong passwords allowed before the waits start. */
    const val FREE_TRIES = 5

    @Volatile var unlockedAt = 0L
    @Volatile var backgroundAt = 0L
    val locked = kotlinx.coroutines.flow.MutableStateFlow(false)

    private fun p(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)

    /**
     * A plain marker next to the sealed store, holding nothing: "the lock is on". If the sealed settings can't be read
     * (or were started over empty after a Keystore failure) while it exists, the app stays locked instead of opening.
     */
    private fun marker(ctx: Context) = java.io.File(SealedPrefs.dir(ctx), "$FILE.on")
    private fun setMarker(ctx: Context, on: Boolean) {
        runCatching { val m = marker(ctx); if (on) { m.parentFile?.mkdirs(); if (!m.exists()) m.writeBytes(ByteArray(0)) } else m.delete() }
    }

    /** Pure: the mode to use from what was read and whether the marker exists (tested). */
    fun effectiveMode(stored: String?, markerExists: Boolean): String? = stored ?: if (markerExists) MODE_UNREADABLE else null

    fun enabled(ctx: Context): Boolean = mode(ctx) != null
    fun mode(ctx: Context): String? {
        val stored = runCatching { p(ctx).getString("mode", null) }.getOrElse { return if (marker(ctx).exists()) MODE_UNREADABLE else null }
        if (stored != null && !marker(ctx).exists()) setMarker(ctx, true)   // locks set before the marker existed
        return effectiveMode(stored, marker(ctx).exists())
    }
    fun afterMs(ctx: Context): Long = p(ctx).getLong("after", 0L)

    fun setAfter(ctx: Context, ms: Long) { p(ctx).edit().putLong("after", ms.coerceIn(0L, 5 * 60_000L)).apply() }

    fun enableDevice(ctx: Context) {
        setMarker(ctx, true)
        p(ctx).edit().putString("mode", MODE_DEVICE).remove("hash").remove("salt").apply(); unlockedAt = System.currentTimeMillis()
    }

    /** Pure: the password hash (tested). */
    fun hash(password: CharArray, salt: ByteArray, rounds: Int = ROUNDS): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password, salt, rounds, 256)).encoded

    fun enablePassword(ctx: Context, password: String): Boolean {
        if (!passwordOk(password)) return false
        val salt = Vault.randomBytes(16)
        val h = hash(password.toCharArray(), salt)
        val b = java.util.Base64.getEncoder()
        setMarker(ctx, true)
        p(ctx).edit().putInt("fails", 0).putLong("failAt", 0L).putString("mode", MODE_PASSWORD).putString("salt", b.encodeToString(salt)).putString("hash", b.encodeToString(h)).apply()
        unlockedAt = System.currentTimeMillis()
        return true
    }

    /** Pure: a password long enough for the lock (at least [MIN_PASSWORD] characters). */
    fun passwordOk(password: String): Boolean = password.length >= MIN_PASSWORD

    /** Pure: how long to wait before the next try after [fails] wrong passwords: none for the first 5, then 30 s doubling to 1 hour. */
    fun delayFor(fails: Int): Long = if (fails < FREE_TRIES) 0L else (30_000L shl (fails - FREE_TRIES).coerceAtMost(7)).coerceAtMost(3_600_000L)

    /**
     * Pure: milliseconds left before another try. A clock moved back (now before the last failure) counts as the whole
     * wait again, so changing the time doesn't skip it.
     */
    fun waitLeft(fails: Int, lastFailAt: Long, now: Long): Long {
        val d = delayFor(fails); if (d == 0L) return 0L
        if (now < lastFailAt) return d
        return (lastFailAt + d - now).coerceAtLeast(0L)
    }

    sealed class Attempt { object Ok : Attempt(); object Wrong : Attempt(); data class Wait(val ms: Long) : Attempt() }

    /** Milliseconds before a password may be tried again (0 = now). */
    fun waitMs(ctx: Context): Long = waitLeft(p(ctx).getInt("fails", 0), p(ctx).getLong("failAt", 0L), System.currentTimeMillis())

    /** Checks the password, with growing waits after [FREE_TRIES] wrong ones (kept across restarts). */
    fun tryPassword(ctx: Context, password: String): Attempt {
        waitMs(ctx).let { if (it > 0) return Attempt.Wait(it) }
        if (checkPassword(ctx, password)) { p(ctx).edit().putInt("fails", 0).putLong("failAt", 0L).commit(); return Attempt.Ok }
        val fails = p(ctx).getInt("fails", 0) + 1
        p(ctx).edit().putInt("fails", fails).putLong("failAt", System.currentTimeMillis()).commit()
        return delayFor(fails).let { if (it > 0) Attempt.Wait(it) else Attempt.Wrong }
    }

    private fun checkPassword(ctx: Context, password: String): Boolean {
        val d = java.util.Base64.getDecoder()
        val salt = p(ctx).getString("salt", null)?.let { d.decode(it) } ?: return false
        val want = p(ctx).getString("hash", null)?.let { d.decode(it) } ?: return false
        return java.security.MessageDigest.isEqual(hash(password.toCharArray(), salt), want)
    }

    fun disable(ctx: Context) {
        p(ctx).edit().remove("mode").remove("hash").remove("salt").remove("fails").remove("failAt").commit()
        setMarker(ctx, false); locked.value = false
    }

    /** Pure: whether the app must ask now (tested). */
    fun shouldLock(enabled: Boolean, unlockedAt: Long, backgroundAt: Long, afterMs: Long, now: Long): Boolean =
        enabled && (unlockedAt == 0L || (backgroundAt > 0L && now - backgroundAt >= afterMs && backgroundAt >= unlockedAt))

    fun onForeground(ctx: Context) {
        if (shouldLock(enabled(ctx), unlockedAt, backgroundAt, afterMs(ctx), System.currentTimeMillis())) locked.value = true
    }
    fun onBackground() { backgroundAt = System.currentTimeMillis(); if (restoreOnly) relock() }

    /**
     * "Forgot password?": the lock steps aside only for the restore screen. It is not turned off; leaving that screen
     * (or the app) locks again, so the button can't be used to get past the lock.
     */
    @Volatile var restoreOnly = false
        private set
    fun startRestoreOnly() { restoreOnly = true; locked.value = false }
    /** Called on every screen change: anywhere but the restore screen ends restore-only mode and locks again. */
    fun onRoute(route: String?) { if (restoreOnly && route != null && route != "backup") relock() }
    private fun relock() { restoreOnly = false; unlockedAt = 0L; locked.value = true }
    fun unlocked() { restoreOnly = false; unlockedAt = System.currentTimeMillis(); backgroundAt = 0L; locked.value = false }
}
