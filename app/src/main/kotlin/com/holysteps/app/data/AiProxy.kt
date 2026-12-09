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

    /** What the server's privacy gate requires on every chat (server ai.ts typedTextOnlyRequest, live since the Dec 8
     *  baseline): without these two fields it answers 400 "AI accepts only user-initiated typed chat". */
    const val PRIVACY_MODE = "typed_text_only_v1"

    /** Pure: the request body (tested in AiProxyBodyTest). */
    fun body(system: String, history: List<ChatMessage>, healthContext: String? = null, birthYear: Int = 0, aiInstruction: String = ""): String? {
        val msgs = history.takeLast(10).filter { it.content.isNotBlank() }
        if (msgs.isEmpty()) return null
        return JSONObject().apply {
            put("system", (system.take(8000 - 300) + aiInstruction))
            if (!healthContext.isNullOrBlank()) { put("healthContext", healthContext.take(1500)); put("healthConsent", true) }
            if (AiAge.adult(birthYear)) { put("ageConfirmed", true); put("birthYear", birthYear) }
            put("userInitiatedChat", true)
            put("privacyMode", PRIVACY_MODE)
            put("messages", JSONArray().also { arr ->
                msgs.forEach { arr.put(JSONObject().put("role", if (it.role == "assistant") "assistant" else "user").put("content", it.content.take(6000))) }
            })
        }.toString()
    }

    /** A 400 means the server refused this app's request format: say so instead of "trouble connecting". */
    const val OUTDATED = "Chat couldn't send this from this version of the app. Please update HolySteps."

    /** Returns the reply, or null when the server can't help right now (not set up, busy, offline) so the caller can fall back. */
    /**
     * [healthContext]: health details the person chose to share ("Use my health info in coaching"). They go only in
     * their own field with healthConsent: true; the server adds them to the prompt only then, and drops them otherwise.
     */
    /**
     * [birthYear]: the person's self-attested birth year (asked once before the first chat; the stakes birth year is
     * reused). Sent with ageConfirmed: true only when it makes them 18 or older; the server refuses chat otherwise.
     */
    suspend fun chat(system: String, history: List<ChatMessage>, healthContext: String? = null, birthYear: Int = 0): String? {
        val body = body(system, history, healthContext, birthYear, com.holysteps.app.i18n.I18n.aiInstruction()) ?: return null

        for (attempt in 0..1) {
            val token = try { Firebase.auth.currentUser?.getIdToken(attempt == 1)?.await()?.token } catch (_: Exception) { null } ?: return null
            val (code, text) = try { post(body, token) } catch (_: Exception) { return null }
            when (code) {
                200 -> return try { JSONObject(text).optString("reply").trim().ifBlank { null } } catch (_: Exception) { null }
                401 -> continue   // stale sign-in token: refresh once and retry
                400 -> throw Unavailable(OUTDATED)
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
