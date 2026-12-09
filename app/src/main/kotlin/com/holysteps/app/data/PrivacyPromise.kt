package com.holysteps.app.data

import android.content.Context

/**
 * The privacy promise shown in onboarding, Settings (Our promises) and the in-app Privacy Policy. It says only what is
 * true for this person right now (owner decision, Dec 9; wording from the independent review, section 1.1): what is
 * encrypted, and plainly what is not and could be handed over. Extra lines appear only while they apply to this phone:
 * older group posts still on the server in plain text (until the purge removes them), and the encrypted backup.
 */
object PrivacyPromise {
    const val BASE = "We keep as little as we can. Your health logs, journal and prayers stay on your phone. Posts and names in your private groups and circles, and your Walk Safety location, are encrypted so only your group can read them. Some things are not encrypted and we could be required to hand them over: your sign-in email if you use one, your purchases, church member lists, league step totals and public Prayer Wall posts."
    const val OLDER_GROUP_POSTS = "Posts and names you shared in groups before this update are still on our server unencrypted. We delete them once everyone has had time to update."
    const val BACKUP_ON = "Your backup is on: an encrypted copy of your data is kept on our server, and only your recovery code opens it."

    private const val PREFS = "privacy_state"

    /** Pure rule (tested): the lines to show, given what is true on this phone. */
    fun linesFor(olderGroupPosts: Boolean, backupOn: Boolean): List<String> =
        listOfNotNull(BASE, OLDER_GROUP_POSTS.takeIf { olderGroupPosts }, BACKUP_ON.takeIf { backupOn })

    fun lines(ctx: Context): List<String> =
        linesFor(olderGroupPosts(ctx), runCatching { Backup.cloudOn(ctx) }.getOrDefault(false))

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
