package com.holysteps.app.data

import com.google.firebase.auth.FirebaseAuth
import com.holysteps.app.BuildConfig
import com.holysteps.app.firebase.FirebaseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * "Delete my account" (owner decision, Dec 10 2026): the account is deleted right away and can't be undone. There is no
 * waiting period and nothing to cancel.
 *
 *  1. The request is filed as before (deletionRequests/{uid}, the three fields the Firestore rules allow), so it is on
 *     record first. A server without step 3 still carries it out from there.
 *  2. My Faith Family forgets this phone, as before.
 *  3. POST /holysteps/api/account/delete with the sign-in token and {"immediate": true}: the server deletes the account
 *     now and answers {"status": "deleted" | "finishing" | "recorded"} (userDeletion.ts deleteAccountNow).
 *  4. Once the request is on record, the Profile dialog signs this phone out and erases its HolySteps data
 *     (Account.signOutAndErase, the same as "Clear storage").
 *
 * A Google Play subscription isn't canceled by any of this: Google bills it until the person cancels it in Google Play,
 * so the confirmation says so and links to Play's subscriptions page first.
 */
object AccountDeletion {
    const val URL_DELETE = "${WebStore.SITE}/holysteps/api/account/delete"
    const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions"

    enum class Outcome {
        /** Everything is gone from the server, sign-in included. */
        DELETED,
        /** The sign-in is gone; a few records are still being erased and the server retries them by itself. */
        FINISHING,
        /** On record and carried out by the server without anything more from this phone (an older server, a network
         *  error after the request was filed, or a deletion the law requires us to wait on). */
        RECORDED,
        /** Nothing was filed: the person can try again. */
        FAILED,
    }

    sealed interface Status {
        data object Idle : Status
        data object Sending : Status
        data class Done(val outcome: Outcome) : Status
        data class Failed(val message: String) : Status
    }

    /** What the server's answer means. [filed]: deletionRequests/{uid} is on record; [code] is null with no answer. */
    fun outcome(code: Int?, status: String?, filed: Boolean): Outcome =
        if (code != null && code in 200..299) when (status) {
            "deleted" -> Outcome.DELETED
            "recorded" -> Outcome.RECORDED
            else -> Outcome.FINISHING
        } else if (filed) Outcome.RECORDED else Outcome.FAILED

    /** The phone is signed out and its data erased only once the request is on record. */
    fun signsOut(o: Outcome): Boolean = o != Outcome.FAILED

    /** The line shown afterwards (English; Text translates it). */
    fun message(o: Outcome): String = when (o) {
        Outcome.DELETED -> "Your account was deleted. This phone is signed out and its HolySteps data is erased."
        Outcome.FINISHING -> "Your account was deleted and this phone is signed out. A few remaining records are being erased automatically."
        Outcome.RECORDED -> "Your request was received and this phone is signed out. Your account will be erased from our servers automatically."
        Outcome.FAILED -> "Couldn't delete your account. Check your connection and try again, or email ${LegalText.CONTACT_EMAIL}."
    }

    /** The body sent to the server. */
    fun requestBody(): String = JSONObject().put("immediate", true).put("appVersion", BuildConfig.VERSION_NAME.take(32)).toString()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repo by lazy { FirebaseRepository() }
    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    /** A request already on record (a legal hold, or a step being retried): shown as received. */
    fun refresh(uid: String) {
        if (uid.isBlank() || _status.value !is Status.Idle) return
        scope.launch { if (repo.hasDeletionRequest(uid)) _status.value = Status.Done(Outcome.RECORDED) }
    }

    fun request(uid: String) {
        if (uid.isBlank()) { _status.value = Status.Failed("Your account isn't connected yet. Check your internet connection and try again."); return }
        if (_status.value is Status.Sending) return
        _status.value = Status.Sending
        scope.launch {
            // The token is taken before the account can go.
            val token = try { FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            val filed = withTimeoutOrNull(15_000) { repo.requestAccountDeletion(uid, BuildConfig.VERSION_NAME) } == true
            if (!filed) { _status.value = Status.Failed(message(Outcome.FAILED)); return@launch }
            // My Faith Family (TREE-CONTRACT §3.11): the parent slot first (best effort, 5 s), then the tree on this phone.
            FaithFamily.contextOrNull()?.let { runCatching { FaithFamilySync.forgetAll(it) } }
            var code: Int? = null
            var answer: String? = null
            if (token != null) {
                try { post(token).let { (c, text) -> code = c; answer = runCatching { JSONObject(text).optString("status") }.getOrNull() } }
                catch (e: CancellationException) { throw e } catch (_: Exception) { /* no answer: the filed request is carried out */ }
            }
            _status.value = Status.Done(outcome(code, answer, filed))
        }
    }

    fun clearError() { if (_status.value is Status.Failed) _status.value = Status.Idle }

    private fun post(idToken: String): Pair<Int, String> {
        val c = URL(URL_DELETE).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.instanceFollowRedirects = false
            c.connectTimeout = 12_000
            c.readTimeout = 60_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Authorization", "Bearer $idToken")
            c.outputStream.use { it.write(requestBody().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader()?.use { it.readText().take(4096) } ?: ""
            return code to text
        } finally { c.disconnect() }
    }
}
