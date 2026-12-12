package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicLong

/**
 * The privacy promise shown in onboarding, Settings (Our promises) and the in-app Privacy Policy. It says only what is
 * true for this person right now (owner decision, Dec 9; wording from the independent review, section 1.1): what is
 * encrypted, and plainly what is not and could be handed over. Extra lines appear only while they apply to this phone:
 * older group posts still on the server in plain text (until the purge removes them), and the encrypted backup.
 *
 * The short promise stands alone only when the server says every phone has updated and the old copies are gone
 * (`GET /holysteps/api/privacy/promise` → `{full: true}`, REVIEW-2 M1). Until then, or when the answer is older than a
 * day or couldn't be fetched (fail closed), [CAVEAT] follows it: the same words as the website's privacy page.
 */
object PrivacyPromise {
    const val BASE = "We keep as little as we can. Your health logs, journal and prayers stay on your phone. Posts and names in your private groups and circles, and your Walk Safety location, are encrypted so only your group can read them. Some things are not encrypted and we could be required to hand them over: your sign-in email if you use one, your purchases, church member lists, league step totals and public Prayer Wall posts."
    const val OLDER_GROUP_POSTS = "Posts and names you shared in groups before this update are still on our server unencrypted. We delete them once everyone has had time to update."
    /** The website's qualifier (privacy.html "Our promise"), shown until the server's flag says `full`. */
    const val CAVEAT = "Until every phone has updated to the current app version (we will then require the update), older app versions still send group posts, names and Walk Safety locations without this encryption; we delete those older copies after the update."
    const val BACKUP_ON = "Your backup is on: an encrypted copy of your data is saved on this phone and in your own cloud, never on our server, and only your recovery code opens it."

    /**
     * The first privacy words a new person reads (the backup step in setup): a short, warm summary, with [READ_MORE]
     * opening the full promise ([text]) right under it. Every claim here is in [BASE] or the Privacy Policy: health,
     * journal and prayers stay on the phone; a backup is encrypted with a recovery code shown only to the person; and
     * some things are not encrypted (the full text names them all, and what could be handed over).
     */
    const val SHORT = "We keep as little as we can. Your health logs, journal and prayers stay on this phone, and if you turn on backup, it's encrypted with a recovery code shown only to you. A few things, like purchases and public Prayer Wall posts, aren't encrypted."
    const val READ_MORE = "Read more: exactly what we can and can't see"

    private const val PREFS = "privacy_state"

    const val PROMISE_URL = "https://holysteps.org/holysteps/api/privacy/promise"
    /** How long the server's answer is trusted; after that the caveat shows again until a fresh answer comes. */
    const val CACHE_MS = 24 * 3_600_000L

    /** Pure rule (tested): the lines to show, given what is true on this phone. [full]: the server's flag (fresh). */
    fun linesFor(olderGroupPosts: Boolean, backupOn: Boolean, full: Boolean = false): List<String> =
        listOfNotNull(BASE, CAVEAT.takeIf { !full }, SafetyBridge.POLICY.takeIf { !full }, OLDER_GROUP_POSTS.takeIf { olderGroupPosts }, BACKUP_ON.takeIf { backupOn })

    /** Pure (tested): only a JSON answer whose `full` is exactly `true` counts; anything else is the caveat. */
    fun fullFrom(body: String?): Boolean =
        runCatching { org.json.JSONObject(body ?: "").opt("full") == true }.getOrDefault(false)

    /** Pure (tested): a cached `full` holds for [CACHE_MS] after it was fetched; a clock set back doesn't extend it. */
    fun cachedFull(full: Boolean, checkedAt: Long, now: Long): Boolean =
        full && checkedAt > 0 && now >= checkedAt && now - checkedAt < CACHE_MS

    fun lines(ctx: Context): List<String> {
        refreshIfStale(ctx)
        return linesFor(olderGroupPosts(ctx), runCatching { Backup.cloudOn(ctx) }.getOrDefault(false), isFull(ctx))
    }

    /** The server's flag as last fetched, if still fresh; false otherwise (fail closed). */
    fun isFull(ctx: Context): Boolean {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return cachedFull(p.getBoolean("promiseFull", false), p.getLong("promiseCheckedAt", 0L), System.currentTimeMillis())
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastTry = AtomicLong(0L)

    /** Fetches the flag once a day (at most one try every 10 minutes). No sign-in, nothing about the person is sent. */
    fun refreshIfStale(ctx: Context) {
        val app = ctx.applicationContext
        val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val checked = p.getLong("promiseCheckedAt", 0L)
        if (checked in 1..now && now - checked < CACHE_MS) return
        val prev = lastTry.get()
        if (now - prev < 10 * 60_000L || !lastTry.compareAndSet(prev, now)) return
        scope.launch {
            val body = runCatching {
                val c = URL(PROMISE_URL).openConnection() as HttpURLConnection
                try {
                    c.connectTimeout = 10_000; c.readTimeout = 10_000; c.instanceFollowRedirects = false
                    if (c.responseCode != 200) null else c.inputStream.bufferedReader().use { it.readText().take(2048) }
                } finally { c.disconnect() }
            }.getOrNull() ?: return@launch     // offline or an error: keep the caveat (the old answer ages out after a day)
            p.edit().putBoolean("promiseFull", fullFrom(body)).putLong("promiseCheckedAt", System.currentTimeMillis()).apply()
        }
    }

    fun text(ctx: Context): String = lines(ctx).joinToString("\n\n")

    /**
     * Whether this account still has groups of the old (plain text) kind on the server. Set each time the app looks for
     * them (FirebaseRepository moves them over); once the purge has removed them, the lookup finds none and the line goes.
     */
    fun olderGroupPosts(ctx: Context): Boolean =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.any { (k, v) -> k.startsWith("legacy:") && v == true }

    fun setLegacyFound(ctx: Context, collection: String, found: Boolean) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("legacy:$collection", found).apply()
    }
}
