package com.holysteps.app.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Chat goes through HolySteps' own server, so the AI providers' secret keys never have to live inside the app
 * (anything inside an APK can be extracted). The server checks the caller's anonymous Firebase sign-in and
 * applies per-account limits.
 */
object AiProxy {
    private const val CHAT_URL = "https://holysteps.org/holysteps/api/ai/chat"
    private const val HOST = "holysteps.org"

    /** The server says this account is going too fast; the message is safe to show. */
    class RateLimited(message: String) : Exception(message)

    /** The server is up but the AI service didn't answer (busy, or every model failed); the message is safe to show. */
    class Unavailable(message: String) : Exception(message)

    private fun serverError(text: String): String = try { JSONObject(text).optString("error").trim() } catch (_: Exception) { "" }

    /** Returns the reply, or null when the server can't help right now (not set up, busy, offline) so the caller can fall back. */
    /**
     * [birthYear] is checked on the phone. The year itself is never sent; the server receives only an adult confirmation.
     * Legacy [healthContext] is deliberately ignored. Only an explicit, user-initiated AI Chat may call this endpoint.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun chat(
        system: String,
        history: List<ChatMessage>,
        healthContext: String? = null,
        birthYear: Int = 0,
        userInitiatedChat: Boolean = false,
    ): String? {
        if (!userInitiatedChat || !AiAge.adult(birthYear)) return null
        val msgs = history.takeLast(10).filter { it.content.isNotBlank() }
        if (msgs.isEmpty()) return null
        val body = JSONObject().apply {
            put("system", "User-initiated HolySteps AI Chat")
            put("privacyMode", "typed_text_only_v1")
            put("userInitiatedChat", true)
            // Used only to select the reviewed emergency/crisis resource. The server never infers a number from AI.
            java.util.Locale.getDefault().country.takeIf { it.matches(Regex("[A-Za-z]{2}")) }?.let { put("countryCode", it.uppercase(java.util.Locale.ROOT)) }
            put("ageConfirmed", true)
            put("messages", JSONArray().also { arr ->
                msgs.forEach { arr.put(JSONObject().put("role", if (it.role == "assistant") "assistant" else "user").put("content", it.content.take(6000))) }
            })
        }.toString()

        for (attempt in 0..1) {
            val token = try { Firebase.auth.currentUser?.getIdToken(attempt == 1)?.await()?.token } catch (_: Exception) { null } ?: return null
            val (code, text) = try { post(body, token) } catch (_: Exception) { return null }
            when (code) {
                200 -> return try { JSONObject(text).optString("reply").trim().ifBlank { null } } catch (_: Exception) { null }
                401 -> continue   // stale sign-in token: refresh once and retry
                403 -> throw Unavailable(serverError(text).ifBlank { AiAge.UNDER_18 })
                429 -> throw RateLimited(serverError(text).ifBlank { "You're going a little fast. Try again in a minute." })
                502, 503 -> throw Unavailable(serverError(text).ifBlank { "The service didn't answer. Try again in a moment." })
                else -> return null
            }
        }
        return null
    }

    private fun post(body: String, idToken: String): Pair<Int, String> {
        val u = URL(CHAT_URL)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000
            c.readTimeout = 60_000          // the server tries several models before giving up
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Authorization", "Bearer $idToken")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(64 * 1024) } ?: ""
            return code to text
        } finally { c.disconnect() }
    }
}
