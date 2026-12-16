package com.holysteps.app.data

import android.content.Context

/**
 * Consent before HolySteps stores religious-belief data it can read (Connecticut CTDPA, sensitive data; privacy review
 * H4, Dec 15): joining or starting a church space (church member lists aren't encrypted) and posting or commenting on
 * the Prayer Wall (readable by HolySteps). Asked once; until the person agrees, nothing is joined or posted. They can
 * take it back in Profile; that stops new posts and joins and deletes nothing.
 */
object FaithDataConsent {
    private const val PREFS = "faith_data_consent"
    private const val K_AT = "at"

    const val TITLE = "Your faith information"
    const val BODY = "Joining or starting a church space stores your church membership with HolySteps, and Prayer Wall posts and comments can be read by our team. Both say something about your faith. We use them only to run these features, never sell them, and never use them for ads. You can take this back any time in Profile."
    const val AGREE = "I agree"
    const val DECLINE = "Not now"
    const val SETTING = "Faith features consent"
    const val SETTING_ON = "Given. Church spaces and the Prayer Wall can store your faith information. Tap to take it back."
    const val SETTING_OFF = "Not given. You'll be asked before you join a church or post on the Prayer Wall."

    /** Pure: whether a church join or a Prayer Wall post may go ahead now. */
    fun allowed(consentedAt: Long): Boolean = consentedAt > 0L

    fun consentedAt(ctx: Context): Long =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(K_AT, 0L)

    fun given(ctx: Context): Boolean = allowed(consentedAt(ctx))

    fun give(ctx: Context, now: Long = System.currentTimeMillis()) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(K_AT, now).apply()
    }

    /** Taken back: future joins and posts ask again. Nothing already stored is deleted here. */
    fun withdraw(ctx: Context) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(K_AT).apply()
    }
}
