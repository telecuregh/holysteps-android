package com.holysteps.app.data

import com.holysteps.app.BuildConfig
import com.holysteps.app.firebase.FirebaseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** "Delete my account": files a deletion request that the HolySteps admin console carries out (within 30 days, per the Privacy Policy). */
object AccountDeletion {
    sealed interface Status {
        data object Idle : Status
        data object Sending : Status
        data object Requested : Status
        data class Failed(val message: String) : Status
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repo by lazy { FirebaseRepository() }
    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    /** Shows "request received" instead of the button if one was already filed. */
    fun refresh(uid: String) {
        if (uid.isBlank() || _status.value is Status.Sending) return
        scope.launch { if (repo.hasDeletionRequest(uid)) _status.value = Status.Requested }
    }

    fun request(uid: String) {
        if (uid.isBlank()) { _status.value = Status.Failed("Your account isn't connected yet. Check your internet connection and try again."); return }
        if (_status.value is Status.Sending) return
        _status.value = Status.Sending
        scope.launch {
            val ok = withTimeoutOrNull(15_000) { repo.requestAccountDeletion(uid, BuildConfig.VERSION_NAME) }
            _status.value = if (ok == true) Status.Requested
            else Status.Failed("Couldn't send the request. Check your internet connection and try again, or email ${LegalText.CONTACT_EMAIL}.")
        }
    }

    fun clearError() { if (_status.value is Status.Failed) _status.value = Status.Idle }
}
