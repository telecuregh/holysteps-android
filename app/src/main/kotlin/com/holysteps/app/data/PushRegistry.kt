package com.holysteps.app.data

import android.content.Context

/**
 * Push is gone (local-only decision 6): no push token is made, stored or sent anywhere. Walk Safety alerts go from the
 * walker's own phone by text message; group news and reminders are local notifications (RelayWorker). The calls stay
 * so the features that once asked for push still compile; they do nothing.
 */
object PushRegistry {
    const val SAFETY = "safety"
    const val LIVE = "live"
    fun reasons(ctx: Context): Set<String> = emptySet()
    fun want(ctx: Context, reason: String, on: Boolean) = Unit
    fun onNewToken(ctx: Context) = Unit
    suspend fun sync(ctx: Context, force: Boolean) = Unit
}
