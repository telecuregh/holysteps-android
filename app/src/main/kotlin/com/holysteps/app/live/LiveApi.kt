package com.holysteps.app.live

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** What the server said about a Live Rooms request. */
sealed class LiveResult {
    data class Ok(val body: JSONObject) : LiveResult()
    /** The server understood and said no; [message] is written for the person. */
    data class Rejected(val status: Int, val code: String, val message: String, val body: JSONObject) : LiveResult()
    /** No connection, the server didn't answer, or it failed. */
    object Offline : LiveResult()
    object NotSignedIn : LiveResult()
}

/** The voice pass the server hands out for joining a room. */
data class LiveJoin(val rid: String, val url: String, val token: String, val role: LiveRole, val title: String, val kind: LiveKind, val hostUid: String, val openMic: Boolean) {
    companion object {
        /** The voice connection may only go to our own server. */
        fun from(j: JSONObject): LiveJoin? {
            val url = j.optString("url")
            val token = j.optString("token")
            val rid = j.optString("rid")
            if (rid.isBlank() || token.length < 20 || !LiveApi.allowedVoiceUrl(url)) return null
            val role = when (j.optString("role")) { "host" -> LiveRole.HOST; "cohost" -> LiveRole.COHOST; "speaker" -> LiveRole.SPEAKER; else -> LiveRole.LISTENER }
            return LiveJoin(rid, url, token, role, LiveRules.cleanTitle(j.optString("title")).ifBlank { "Live room" },
                LiveKind.fromCode(j.optString("kind")), j.optString("hostUid"), j.optBoolean("openMic", false))
        }
    }
}

/** POST /holysteps/api/rooms, signed in with the person's Firebase account. */
object LiveApi {
    private const val API = "https://holysteps.org/holysteps/api/rooms"
    private const val HOST = "holysteps.org"

    fun allowedVoiceUrl(url: String): Boolean = try {
        val u = java.net.URI(url)
        u.scheme == "wss" && u.host == HOST && (u.path ?: "").startsWith("/holysteps/live")
    } catch (_: Exception) { false }

    /**
     * The request's group. A sealed group (1.4.392) is sent as gt "sg" with its sg id, plus the old group it was moved
     * from (lgt/lgid) when there is one, so the server also finds rooms old apps started there (CONTRACT.md "Review
     * fixes": live rooms). An old group keeps the old shape.
     */
    fun body(action: String, group: LiveGroup, rid: String? = null): JSONObject {
        val j = JSONObject().put("action", action)
        if (group.sealed) {
            j.put("gt", "sg").put("gid", group.id)
            group.legacyId?.let { j.put("lgt", group.type.code).put("lgid", it) }
        } else j.put("gt", group.type.code).put("gid", group.id)
        if (rid != null) j.put("rid", rid)
        return j
    }

    suspend fun call(body: JSONObject): LiveResult = withContext(Dispatchers.IO) {
        for (attempt in 0..1) {
            val user = FirebaseAuth.getInstance().currentUser ?: return@withContext LiveResult.NotSignedIn
            val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                ?: return@withContext LiveResult.Offline
            val (code, text) = try { post(body.toString(), token) } catch (e: CancellationException) { throw e } catch (_: Exception) { return@withContext LiveResult.Offline }
            val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
            when {
                code in 200..299 -> return@withContext LiveResult.Ok(json)
                code == 401 && attempt == 0 -> continue                   // stale sign-in token: refresh once
                code == 503 && json.optString("code").isNotBlank() ->       // the server's own "voice unavailable" answer
                    return@withContext LiveResult.Rejected(code, json.optString("code"), json.optString("error", "Live rooms aren't available right now."), json)
                code >= 500 -> return@withContext LiveResult.Offline
                else -> return@withContext LiveResult.Rejected(code, json.optString("code"), json.optString("error", "Something went wrong. Try again."), json)
            }
        }
        LiveResult.NotSignedIn
    }

    private fun post(body: String, idToken: String): Pair<Int, String> {
        val u = URL(API)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.instanceFollowRedirects = false
            c.connectTimeout = 12_000
            c.readTimeout = 20_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Authorization", "Bearer $idToken")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to (stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(32 * 1024) } ?: "")
        } finally { c.disconnect() }
    }

    /** A message for the person when a call didn't go through. */
    fun messageFor(r: LiveResult): String = when (r) {
        is LiveResult.Rejected -> r.message
        LiveResult.Offline -> "Couldn't reach HolySteps. Check your connection and try again."
        LiveResult.NotSignedIn -> "Your account isn't ready yet. Give it a moment and try again."
        is LiveResult.Ok -> ""
    }
}
