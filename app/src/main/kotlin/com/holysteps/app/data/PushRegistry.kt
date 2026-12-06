package com.holysteps.app.data

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.holysteps.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * The phone's push address (FCM), shared by every feature that needs push: Walk Safety (the person is in a safety
 * circle) and Live Rooms (the person is in a group that can hold live rooms). Push is switched on while at least one of
 * them wants it and switched off, with the address deleted, when none does. The address is stored at
 * safetyDevices/{uid}, which only its owner can read or write (the server reads it with the Admin SDK).
 */
object PushRegistry {
    const val SAFETY = "safety"
    const val LIVE = "live"
    private const val TAG = "PushRegistry"
    private const val FILE = "push_registry"
    private const val REFRESH_MS = 7L * 86_400_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun reasons(ctx: Context): Set<String> = prefs(ctx).getStringSet("reasons", emptySet()).orEmpty().toSet()

    /** Records whether [reason] wants push, then brings the push address in line. */
    fun want(ctx: Context, reason: String, on: Boolean) {
        val app = ctx.applicationContext
        val now = reasons(app).toMutableSet().apply { if (on) add(reason) else remove(reason) }
        if (now == reasons(app) && on && fresh(app)) return
        prefs(app).edit().putStringSet("reasons", now).apply()
        scope.launch { sync(app, force = false) }
    }

    /** FCM handed the phone a new address. */
    fun onNewToken(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch { sync(app, force = true) }
    }

    private fun fresh(ctx: Context): Boolean {
        val p = prefs(ctx)
        return p.getString("uid", "") == FirebaseAuth.getInstance().currentUser?.uid &&
            System.currentTimeMillis() - p.getLong("at", 0L) < REFRESH_MS && p.getString("token", "").orEmpty().isNotBlank()
    }

    suspend fun sync(ctx: Context, force: Boolean) = lock.withLock {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@withLock
        val p = prefs(ctx)
        val db = FirebaseFirestore.getInstance()
        try {
            if (reasons(ctx).isNotEmpty()) {
                FirebaseMessaging.getInstance().isAutoInitEnabled = true
                val token = FirebaseMessaging.getInstance().token.await()
                if (!force && token == p.getString("token", "") && p.getString("uid", "") == uid && System.currentTimeMillis() - p.getLong("at", 0L) < REFRESH_MS) return@withLock
                db.collection("safetyDevices").document(uid)
                    .set(mapOf("token" to token, "updatedAt" to System.currentTimeMillis(), "appVersion" to BuildConfig.VERSION_NAME)).await()
                p.edit().putString("token", token).putString("uid", uid).putLong("at", System.currentTimeMillis()).apply()
            } else if (force || p.getString("token", "").orEmpty().isNotBlank()) {
                db.collection("safetyDevices").document(uid).delete().await()
                FirebaseMessaging.getInstance().deleteToken().await()
                FirebaseMessaging.getInstance().isAutoInitEnabled = false
                p.edit().remove("token").remove("uid").remove("at").apply()
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "sync", e) }
    }
}
