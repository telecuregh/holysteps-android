package com.holysteps.app.data

import android.content.Context
import com.holysteps.app.data.relay.RelayPrefs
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
    const val ROUNDS = 600_000

    @Volatile var unlockedAt = 0L
    @Volatile var backgroundAt = 0L
    val locked = kotlinx.coroutines.flow.MutableStateFlow(false)

    private fun p(ctx: Context) = RelayPrefs.of(ctx, FILE)

    fun enabled(ctx: Context): Boolean = mode(ctx) != null
    fun mode(ctx: Context): String? = p(ctx).getString("mode", null)
    fun afterMs(ctx: Context): Long = p(ctx).getLong("after", 0L)

    fun setAfter(ctx: Context, ms: Long) { p(ctx).edit().putLong("after", ms.coerceIn(0L, 5 * 60_000L)).apply() }

    fun enableDevice(ctx: Context) { p(ctx).edit().putString("mode", MODE_DEVICE).remove("hash").remove("salt").apply(); unlockedAt = System.currentTimeMillis() }

    /** Pure: the password hash (tested). */
    fun hash(password: CharArray, salt: ByteArray, rounds: Int = ROUNDS): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password, salt, rounds, 256)).encoded

    fun enablePassword(ctx: Context, password: String): Boolean {
        if (password.length < 4) return false
        val salt = Vault.randomBytes(16)
        val h = hash(password.toCharArray(), salt)
        val b = java.util.Base64.getEncoder()
        p(ctx).edit().putString("mode", MODE_PASSWORD).putString("salt", b.encodeToString(salt)).putString("hash", b.encodeToString(h)).apply()
        unlockedAt = System.currentTimeMillis()
        return true
    }

    fun checkPassword(ctx: Context, password: String): Boolean {
        val d = java.util.Base64.getDecoder()
        val salt = p(ctx).getString("salt", null)?.let { d.decode(it) } ?: return false
        val want = p(ctx).getString("hash", null)?.let { d.decode(it) } ?: return false
        return java.security.MessageDigest.isEqual(hash(password.toCharArray(), salt), want)
    }

    fun disable(ctx: Context) { p(ctx).edit().remove("mode").remove("hash").remove("salt").apply(); locked.value = false }

    /** Pure: whether the app must ask now (tested). */
    fun shouldLock(enabled: Boolean, unlockedAt: Long, backgroundAt: Long, afterMs: Long, now: Long): Boolean =
        enabled && (unlockedAt == 0L || (backgroundAt > 0L && now - backgroundAt >= afterMs && backgroundAt >= unlockedAt))

    fun onForeground(ctx: Context) {
        if (shouldLock(enabled(ctx), unlockedAt, backgroundAt, afterMs(ctx), System.currentTimeMillis())) locked.value = true
    }
    fun onBackground() { backgroundAt = System.currentTimeMillis() }
    fun unlocked() { unlockedAt = System.currentTimeMillis(); backgroundAt = 0L; locked.value = false }
}
