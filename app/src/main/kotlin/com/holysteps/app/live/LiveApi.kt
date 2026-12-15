package com.holysteps.app.live

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.map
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

/** Live Rooms' calls, local-only: the group's relay capability, never a sign-in. */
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

    /**
     * Local-only (contract 6.7): `POST v2/rooms` with the group's relay mailbox and live capability instead of a
     * sign-in. The server checks the capability, gives a LiveKit token with a random identity and keeps the room only
     * while it runs. When the answer carries the room's state, it goes to the group (sealed) so members see it listed.
     */
    suspend fun call(body: JSONObject): LiveResult = withContext(Dispatchers.IO) {
        val app = com.holysteps.app.HolyStepsApp.instance
        val gid = body.optString("gid")
        val box = com.holysteps.app.data.relay.RelayGroups.get(app, gid)?.let { com.holysteps.app.data.relay.RelayGroups.box(app, it) }
            ?: return@withContext LiveResult.Rejected(404, "no_group", "This group isn't on this phone yet. Open it once and try again.", JSONObject())
        val out = JSONObject(body.toString()).apply { remove("gid"); remove("gt"); remove("lgt"); remove("lgid") }
            .put("mb", box.mb).put("l", box.live).put("me", com.holysteps.app.data.relay.LocalIdentity.id(app))
        val headers = HashMap<String, String>()
        com.holysteps.app.data.relay.IntegrityPass.get(app)?.let { headers["X-HS-Integrity"] = it }
        val r = try { com.holysteps.app.data.net.Net.post("v2/rooms", out.toString(), headers) } catch (e: CancellationException) { throw e } catch (_: Exception) { return@withContext LiveResult.Offline }
        val json = try { JSONObject(r.body) } catch (_: Exception) { JSONObject() }
        when {
            r.code in 200..299 -> {
                json.optJSONObject("room")?.let { room ->
                    val rid = json.optString("rid").ifBlank { body.optString("rid") }
                    if (rid.isNotBlank()) runCatching { com.holysteps.app.firebase.SealedGroups(app).setState(gid, "room:$rid", room, 1.0) }
                }
                LiveResult.Ok(json)
            }
            r.code == 503 && json.optString("code").isNotBlank() ->
                LiveResult.Rejected(r.code, json.optString("code"), json.optString("error", "Live rooms aren't available right now."), json)
            r.code >= 500 || r.code == 404 && json.optString("code").isBlank() -> LiveResult.Offline
            else -> LiveResult.Rejected(r.code, json.optString("code"), json.optString("error", "Something went wrong. Try again."), json)
        }
    }

    /** A group's rooms, from its sealed state (the host's phone keeps them there). */
    fun rooms(ctx: android.content.Context, gid: String): kotlinx.coroutines.flow.Flow<List<LiveRoomInfo>> =
        com.holysteps.app.firebase.SealedGroups(ctx).observeState(gid).map { st ->
            st.filterKeys { it.startsWith("room:") }.mapNotNull { (k, o) -> LiveRoomInfo.from(k.removePrefix("room:"), toMap(o)) }
        }

    fun toMap(o: JSONObject): Map<String, Any?> = o.keys().asSequence().associateWith { k ->
        when (val v = o.opt(k)) {
            is JSONObject -> toMap(v)
            is org.json.JSONArray -> (0 until v.length()).map { v.opt(it).let { x -> if (x is JSONObject) toMap(x) else x } }
            JSONObject.NULL -> null
            else -> v
        }
    }

    /** A message for the person when a call didn't go through. */
    fun messageFor(r: LiveResult): String = when (r) {
        is LiveResult.Rejected -> r.message
        LiveResult.Offline -> "Couldn't reach HolySteps. Check your connection and try again."
        LiveResult.NotSignedIn -> "Your account isn't ready yet. Give it a moment and try again."
        is LiveResult.Ok -> ""
    }
}
