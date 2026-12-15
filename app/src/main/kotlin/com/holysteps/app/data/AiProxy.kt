package com.holysteps.app.data

import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Chat goes through HolySteps' own server, so the AI providers' secret keys never have to live inside the app
 * (anything inside an APK can be extracted). No sign-in: the plan pass (X-HS-Pass) proves a paid plan; the body carries no account id, no birth year (just "18 or older: yes"), no
 * profile and no health details: only what the person typed in a chat and the replies (subpoena-free, 1.4.392;
 * privacy C2). The server writes the instructions itself and keeps no prompts or answers.
 */
object AiProxy {
    private const val CHAT_URL = "https://holysteps.org/holysteps/api/ai/chat"
    private const val HOST = "holysteps.org"

    /** The server says this account is going too fast; the message is safe to show. */
    class RateLimited(message: String) : Exception(message)

    /** The server is up but the AI service didn't answer (busy, or every model failed); the message is safe to show. */
    class Unavailable(message: String) : Exception(message)

    private fun serverError(text: String): String = try { JSONObject(text).optString("error").trim() } catch (_: Exception) { "" }

    /**
     * What a request is for. Only [CHAT], a message the person typed in a chat, is ever sent. The others name the
     * automatic notes (the daily reflection, the coach note, the walk check), which are written on the phone; they
     * exist so a caller can't send one by mistake: [body] answers null for them and nothing goes out (privacy C2).
     */
    enum class Kind(val wire: String) { CHAT("chat"), DAILY("daily"), COACH("coach"), WALK("walk") }

    /**
     * Pure: the request body, or null when nothing may be sent. Only a typed chat ([Kind.CHAT]) is marked
     * userInitiatedChat; there is no body for anything else. No instructions (the server writes its own), no profile,
     * no health field, no account id; [birthYear] is checked here and never sent (tested).
     */
    fun body(kind: Kind, history: List<ChatMessage>, birthYear: Int): String? {
        if (kind != Kind.CHAT) return null
        val msgs = history.takeLast(10).filter { it.content.isNotBlank() }
        if (msgs.isEmpty()) return null
        return JSONObject().apply {
            put("kind", kind.wire)
            if (AiAge.adult(birthYear)) put("ageConfirmed", true)
            put("userInitiatedChat", true)
            put("privacyMode", "typed_text_only_v1")
            put("messages", JSONArray().also { arr ->
                msgs.forEach { arr.put(JSONObject().put("role", if (it.role == "assistant") "assistant" else "user").put("content", it.content.take(6000))) }
            })
        }.toString()
    }

    /** A 400 means the server refused this app's request format: say so instead of "trouble connecting". */
    const val OUTDATED = "Chat couldn't send this from this version of the app. Please update HolySteps."

    /** No paid plan: AI Chat is part of the paid plans (the screen shows the plans). */
    class NeedsPlan(message: String) : Exception(message)
    const val PLAN_REQUIRED = "AI Chat is part of HolySteps paid plans."

    /**
     * Returns the reply, or null when the server can't help right now (offline, busy) so the caller can fall back.
     * Local-only (decision 8; server aiGate.ts): the plan is proven with the entitlement pass (X-HS-Pass) the phone got
     * from its own purchase check, and the request carries the integrity pass; never a sign-in. No region gate.
     */
    suspend fun chat(kind: Kind, history: List<ChatMessage>, birthYear: Int = 0): String? {
        val body = body(kind, history, birthYear) ?: return null
        val app = com.holysteps.app.HolyStepsApp.instance
        if (TeenMode.isTeen || KidsMode.active) return null
        for (attempt in 0..1) {
            if (attempt == 1) ContentPass.forget(app)
            val pass = ContentPass.get(app) ?: throw NeedsPlan(PLAN_REQUIRED)
            val headers = mutableListOf("X-HS-Pass" to pass)
            com.holysteps.app.data.relay.IntegrityPass.get(app)?.let { headers += "X-HS-Integrity" to it }
            val (code, text) = try { post(body, headers) } catch (_: Exception) { return null }
            when (code) {
                200 -> return try { JSONObject(text).optString("reply").trim().ifBlank { null } } catch (_: Exception) { null }
                401 -> continue                       // the pass ran out: get a fresh one once
                402 -> throw NeedsPlan(PLAN_REQUIRED)
                400 -> throw Unavailable(OUTDATED)
                403 -> throw Unavailable(serverError(text).ifBlank { AiAge.UNDER_18 })
                429 -> throw RateLimited(serverError(text).ifBlank { "You're going a little fast. Try again in a minute." })
                502, 503 -> throw Unavailable(serverError(text).ifBlank { "The service didn't answer. Try again in a moment." })
                else -> return null
            }
        }
        return null
    }

    private fun post(body: String, headers: List<Pair<String, String>>): Pair<Int, String> {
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
            for ((k, v) in headers) c.setRequestProperty(k, v)
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(64 * 1024) } ?: ""
            return code to text
        } finally { c.disconnect() }
    }
}
