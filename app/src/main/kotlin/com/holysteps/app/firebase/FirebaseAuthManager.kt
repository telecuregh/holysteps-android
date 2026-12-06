package com.holysteps.app.firebase

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Thin wrapper around Firebase Anonymous Auth — exactly one stable per-install
 * UID, used as the identity for every social feature (leagues, duels, family
 * relay, partner coaching, cycle circles). There is no email/password or
 * social sign-in: anonymous auth is the whole identity model, which keeps
 * sign-up frictionless and avoids collecting any PII HolySteps would then
 * have to secure and let the user delete.
 *
 * Mirrors [com.holysteps.app.billing.BillingManager]'s shape: owns its own
 * connection, exposes state as a Flow, never touches DataStore itself —
 * AppViewModel collects [uid] and persists a local copy for fast cold-start
 * reads.
 */
class FirebaseAuthManager(context: Context) {

    companion object {
        private const val TAG = "FirebaseAuthManager"
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uid = MutableStateFlow<String?>(Firebase.auth.currentUser?.uid)
    val uid: StateFlow<String?> = _uid.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        Firebase.auth.addAuthStateListener { auth ->
            _uid.value = auth.currentUser?.uid
        }
        if (Firebase.auth.currentUser == null) signInAnonymously()
    }

    private fun signInAnonymously() {
        scope.launch {
            try {
                val result = Firebase.auth.signInAnonymously().await()
                _uid.value = result.user?.uid
                Log.i(TAG, "Signed in anonymously: ${result.user?.uid}")
            } catch (e: Exception) {
                Log.e(TAG, "Anonymous sign-in failed", e)
                _error.value = e.message ?: "Couldn't connect — check your internet connection."
            }
        }
    }

    /** Retry hook for a UI "try again" affordance after a failed sign-in. */
    fun retry() {
        if (Firebase.auth.currentUser == null) signInAnonymously()
    }

    fun currentUidOrNull(): String? = Firebase.auth.currentUser?.uid

    /** Cancels this manager's internal scope. Called from AppViewModel.onCleared(). */
    fun shutdown() {
        scope.cancel()
    }
}
