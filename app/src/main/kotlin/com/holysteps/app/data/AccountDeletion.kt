package com.holysteps.app.data

import com.holysteps.app.BuildConfig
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
 * "Delete my account" (owner decisions: Dec 10 2026, deletion is instant; Dec 17 2026, accounts are back on the server).
 * Google Play's account deletion requirement. The account is deleted right away and can't be undone: no waiting period,
 * nothing to cancel.
 *
 *  1. POST /holysteps/api/account/delete with this install's Firebase ID token (FirebaseGate) and {"immediate": true}:
 *     the server records the request and deletes the account now, sign-in included, and answers
 *     {"status": "deleted" | "finishing" | "recorded"} (server userDeletion.ts accountDeleteHandler).
 *  2. Only once the server has taken it: this phone signs out of the account, forgets the account pass (a gift or a
 *     redeemed code, AccountPass.forget) and My Faith Family forgets this phone.
 *  3. The Profile dialog then erases HolySteps' data on this phone (Account.signOutAndErase, the same as "Clear
 *     storage").
 * Without the server's answer nothing changes on the phone and the person can try again.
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
        /** On record and carried out by the server by itself (a deletion the law requires us to wait on). */
        RECORDED,
        /** The server didn't take it: nothing changed, and the person can try again. */
        FAILED,
    }

    sealed interface Status {
        data object Idle : Status
        data object Sending : Status
        data class Done(val outcome: Outcome) : Status
        data class Failed(val message: String) : Status
    }

    /** What the server's answer means; [code] is null with no answer. The server files the request itself, so without
     *  a 2xx nothing changed. */
    fun outcome(code: Int?, status: String?): Outcome =
        if (code != null && code in 200..299) when (status) {
            "deleted" -> Outcome.DELETED
            "recorded" -> Outcome.RECORDED
            else -> Outcome.FINISHING
        } else Outcome.FAILED

    /** The phone is signed out and its data erased only once the server has taken the request. */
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
    private val _status = MutableStateFlow<Status>(Status.Idle)
    val status: StateFlow<Status> = _status.asStateFlow()

    fun request(uid: String) {
        if (uid.isBlank()) { _status.value = Status.Failed("Your account isn't connected yet. Check your internet connection and try again."); return }
        if (_status.value is Status.Sending) return
        _status.value = Status.Sending
        scope.launch {
            // The token is taken before the account can go.
            val token = try { FirebaseGate.currentUser()?.getIdToken(false)?.await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            if (token == null) { _status.value = Status.Failed(message(Outcome.FAILED)); return@launch }
            var code: Int? = null
            var answer: String? = null
            try {
                withTimeoutOrNull(75_000) { post(token) }?.let { (c, text) -> code = c; answer = runCatching { JSONObject(text).optString("status") }.getOrNull() }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { /* no answer: nothing changed */ }
            val o = outcome(code, answer)
            if (!signsOut(o)) { _status.value = Status.Failed(message(Outcome.FAILED)); return@launch }
            forgetAccount()
            _status.value = Status.Done(o)
        }
    }

    /** After the server took it: this phone signs out of the account and forgets its account pass, before the erase
     *  (so they are gone even if the erase can't run). My Faith Family forgets this phone too. */
    private suspend fun forgetAccount() {
        val ctx = com.holysteps.app.HolyStepsApp.instance
        runCatching { FirebaseGate.auth(ctx)?.signOut() }
        runCatching { AccountPass.forget(ctx) }
        // My Faith Family (TREE-CONTRACT §3.11): the parent slot first (best effort, 5 s), then the tree on this phone.
        FaithFamily.contextOrNull()?.let { runCatching { FaithFamilySync.forgetAll(it) } }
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
