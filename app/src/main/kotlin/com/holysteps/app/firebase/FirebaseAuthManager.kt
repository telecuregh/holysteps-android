package com.holysteps.app.firebase

import android.content.Context
import com.holysteps.app.data.relay.LocalIdentity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * HolySteps has no accounts and no sign-in (local-only decision 2). The "uid" the app passes around is this phone's
 * own random member id ([LocalIdentity]): made here, kept here (sealed), never tied to a person, an email or a device.
 * The class keeps its old name and shape so nothing that reads [uid] had to change.
 *
 * A phone that was signed in to the old Firebase account moves its data here once (LocalOnlyMigration) and is then
 * signed out of Firebase for good.
 */
class FirebaseAuthManager(context: Context) {
    private val appContext = context.applicationContext

    private val _uid = MutableStateFlow<String?>(LocalIdentity.id(appContext))
    val uid: StateFlow<String?> = _uid.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun retry() = Unit

    fun currentUidOrNull(): String? = _uid.value

    fun shutdown() = Unit
}
