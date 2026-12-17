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
data class LiveJoin(val rid: String, val url: String, val token: String, val role: LiveRole, val title: String, val kind: LiveKind, val hostUid: String, val openMic: Boolean,
                    /** The LiveKit room name (LiveApi.roomName of the room's link): the E2EE key's info. */
                    val room: String = "") {
    companion object {
        /** The voice connection may only go to our own server. */
        fun from(j: JSONObject): LiveJoin? {
            val url = j.optString("url")
            val token = j.optString("token")
            val rid = j.optString("rid")
            if (rid.isBlank() || token.length < 20 || !LiveApi.allowedVoiceUrl(url)) return null
            val role = when (j.optString("role")) { "host" -> LiveRole.HOST; "cohost" -> LiveRole.COHOST; "speaker" -> LiveRole.SPEAKER; else -> LiveRole.LISTENER }
            return LiveJoin(rid, url, token, role, LiveRules.cleanTitle(j.optString("title")).ifBlank { "Live room" },
                LiveKind.fromCode(j.optString("kind")), j.optString("hostUid"), j.optBoolean("openMic", false), j.optString("room"))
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

    // ── Link-based rooms (server rooms.ts; RELAY-API "Live Rooms") ─────────────────────────────────────────────
    // The room's link (rc + hp) lives in the group's sealed state "room:<rid>", so only members can join. The host's
    // P-256 private key stays sealed on the host's phone. Speaker grants travel in the group's sealed state too.

    /** This phone's LiveKit identity in each room it joined (an "invite to speak" grant is keyed by it). */
    private val lastIdentity = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun b64u(b: ByteArray) = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    /** Pure (tested): the LiveKit room name the server derives from the link. */
    fun roomName(rc: String, hp: String): String =
        "hs_" + java.security.MessageDigest.getInstance("SHA-256").digest("hs-room-v1|$rc|$hp".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(40)

    private fun sign(priv: java.security.PrivateKey, text: String): String =
        b64u(java.security.Signature.getInstance("SHA256withECDSA").run { initSign(priv); update(text.toByteArray(Charsets.US_ASCII)); sign() })

    /** Pure (tested): the host's proof for today (UTC). */
    fun proof(priv: java.security.PrivateKey, room: String, day: String): String = sign(priv, "hs-room-host|$room|$day")

    /** Pure (tested): a speaker grant, valid for [ms] (at most 6 hours). */
    fun grant(priv: java.security.PrivateKey, room: String, exp: Long): String {
        val first = b64u(JSONObject().put("v", 1).put("k", "speak").put("room", room).put("exp", exp).toString().toByteArray(Charsets.UTF_8))
        return first + "." + sign(priv, first)
    }

    private fun hostPrefs(ctx: android.content.Context) = ctx.applicationContext.sealedPrefsCompat("hs_live_host")
    private fun android.content.Context.sealedPrefsCompat(n: String) = com.holysteps.app.data.SealedPrefs.of(this, n)

    private fun hostKey(ctx: android.content.Context, rid: String): java.security.PrivateKey? = runCatching {
        val s = hostPrefs(ctx).getString(rid, null) ?: return null
        java.security.KeyFactory.getInstance("EC").generatePrivate(java.security.spec.PKCS8EncodedKeySpec(java.util.Base64.getDecoder().decode(s)))
    }.getOrNull()

    private fun today() = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()

    private suspend fun post(route: String, body: JSONObject, pass: String? = null): Pair<Int, JSONObject>? {
        val app = com.holysteps.app.HolyStepsApp.instance
        val headers = HashMap(com.holysteps.app.data.net.Net.APP_VERSION)
        com.holysteps.app.data.relay.IntegrityPass.get(app)?.let { headers["X-HS-Integrity"] = it }
        if (pass != null) headers["X-HS-Pass"] = pass
        val r = try { com.holysteps.app.data.net.Net.post("v2/rooms/$route", body.toString(), headers) } catch (e: CancellationException) { throw e } catch (_: Exception) { return null }
        return r.code to (try { JSONObject(r.body) } catch (_: Exception) { JSONObject() })
    }

    private fun rejected(code: Int, j: JSONObject): LiveResult = when {
        code == 503 -> LiveResult.Rejected(code, j.optString("code", "not_configured"), "Live rooms aren't available right now.", j)
        code == 402 -> LiveResult.Rejected(code, "plan", "Live rooms come with a paid plan.", j)
        code >= 500 -> LiveResult.Offline
        else -> LiveResult.Rejected(code, j.optString("code"), "Something went wrong. Try again.", j)
    }

    /**
     * The room actions the app uses (create, start, cancel, join, hand, invite, mute, remove, end), mapped onto
     * `v2/rooms/token`, `v2/rooms/admin` and `v2/rooms/end`. No sign-in, no member list on the server.
     */
    suspend fun call(body: JSONObject): LiveResult = withContext(Dispatchers.IO) {
        val app = com.holysteps.app.HolyStepsApp.instance
        val gid = body.optString("gid")
        val groups = com.holysteps.app.firebase.SealedGroups(app)
        if (com.holysteps.app.data.relay.RelayGroups.get(app, gid) == null)
            return@withContext LiveResult.Rejected(404, "no_group", "This group isn't on this phone yet. Open it once and try again.", JSONObject())
        val me = com.holysteps.app.data.relay.LocalIdentity.id(app)
        val action = body.optString("action")
        val state = runCatching { groups.readState(gid) }.getOrDefault(emptyMap())
        val rid = body.optString("rid").ifBlank { if (action == "create") java.util.UUID.randomUUID().toString().replace("-", "").take(16) else "" }
        val room = state["room:$rid"]

        suspend fun saveRoom(o: JSONObject) = runCatching { groups.setState(gid, "room:$rid", o, if (o.optString("status") == "scheduled") 31.0 else 1.0) }

        suspend fun tokenFor(o: JSONObject, host: java.security.PrivateKey?): LiveResult {
            val rc = o.optString("rc"); val hp = o.optString("hp")
            val name = roomName(rc, hp)
            val req = JSONObject().put("rc", rc).put("hp", hp)
            val pass: String?
            if (host != null) { req.put("role", "host").put("proof", proof(host, name, today())); pass = com.holysteps.app.data.ContentPass.get(app) }
            else {
                pass = null
                val mine = listOfNotNull(me, lastIdentity[rid])
                val g = o.optString("grant").ifBlank { mine.firstNotNullOfOrNull { state["grant:$rid:$it"]?.optString("grant")?.takeIf { x -> x.isNotBlank() } }.orEmpty() }
                if (g.isNotBlank()) req.put("role", "speaker").put("grant", g) else req.put("role", "listener")
            }
            val (code, j) = post("token", req, pass) ?: return LiveResult.Offline
            if (code !in 200..299) return if (code == 403 && host == null && req.optString("role") == "speaker") {
                req.remove("grant"); req.put("role", "listener")
                val again = post("token", req) ?: return LiveResult.Offline
                if (again.first in 200..299) LiveResult.Ok(joinJson(rid, o, again.second)) else rejected(again.first, again.second)
            } else rejected(code, j)
            j.optString("identity").takeIf { it.isNotBlank() }?.let { lastIdentity[rid] = it }
            return LiveResult.Ok(joinJson(rid, o, j))
        }

        when (action) {
            "create" -> {
                val kp = java.security.KeyPairGenerator.getInstance("EC").apply { initialize(java.security.spec.ECGenParameterSpec("secp256r1")) }.generateKeyPair()
                hostPrefs(app).edit().putString(rid, java.util.Base64.getEncoder().encodeToString(kp.private.encoded)).apply()
                val hp = com.holysteps.app.data.EntStore.uncompressed(kp.public as java.security.interfaces.ECPublicKey)
                val rc = b64u(com.holysteps.app.data.Vault.randomBytes(32))
                val startAt = body.optLong("startAt")
                val o = JSONObject().put("rc", rc).put("hp", hp).put("title", body.optString("title")).put("kind", body.optString("kind"))
                    .put("hostUid", me).put("openMic", body.optBoolean("openMic")).put("status", if (startAt > 0) "scheduled" else "live")
                    .put("scheduledAt", startAt).put("startedAt", if (startAt > 0) 0L else System.currentTimeMillis())
                if (body.optBoolean("openMic")) o.put("grant", grant(kp.private, roomName(rc, hp), System.currentTimeMillis() + 6 * 3_600_000L - 60_000L))
                if (startAt > 0) { saveRoom(o); return@withContext LiveResult.Ok(JSONObject().put("status", "scheduled").put("rid", rid)) }
                val r = tokenFor(o, kp.private)
                if (r is LiveResult.Ok) saveRoom(o)
                r
            }
            "start", "join" -> {
                val o = room ?: return@withContext LiveResult.Rejected(404, "gone", "This room has ended.", JSONObject())
                val host = hostKey(app, rid)
                val r = tokenFor(o, host)
                if (r is LiveResult.Ok && host != null && o.optString("status") != "live") saveRoom(o.put("status", "live").put("startedAt", System.currentTimeMillis()))
                r
            }
            "cancel" -> { runCatching { groups.deleteState(gid, "room:$rid") }; hostPrefs(app).edit().remove(rid).apply(); LiveResult.Ok(JSONObject()) }
            "end" -> {
                val o = room; val host = hostKey(app, rid)
                if (o != null && host != null) post("end", JSONObject().put("rc", o.optString("rc")).put("hp", o.optString("hp"))
                    .put("proof", proof(host, roomName(o.optString("rc"), o.optString("hp")), today())))
                if (o != null && host != null) saveRoom(o.put("status", "ended"))
                hostPrefs(app).edit().remove(rid).apply()
                LiveResult.Ok(JSONObject())
            }
            "mute", "remove" -> {
                val o = room ?: return@withContext LiveResult.Offline
                val host = hostKey(app, rid) ?: return@withContext LiveResult.Rejected(403, "not_host", "Only the host can do that.", JSONObject())
                val (code, j) = post("admin", JSONObject().put("rc", o.optString("rc")).put("hp", o.optString("hp"))
                    .put("proof", proof(host, roomName(o.optString("rc"), o.optString("hp")), today())).put("action", action)
                    .put("identity", body.optString("uid"))) ?: return@withContext LiveResult.Offline
                if (code in 200..299) LiveResult.Ok(j) else rejected(code, j)
            }
            "invite" -> {
                // A speaker grant for the invited person, sealed in the group (they rejoin as a speaker).
                val o = room ?: return@withContext LiveResult.Offline
                val host = hostKey(app, rid) ?: return@withContext LiveResult.Rejected(403, "not_host", "Only the host can do that.", JSONObject())
                val g = grant(host, roomName(o.optString("rc"), o.optString("hp")), System.currentTimeMillis() + 6 * 3_600_000L - 60_000L)
                runCatching { groups.setState(gid, "grant:$rid:${body.optString("uid")}", JSONObject().put("grant", g), 0.25) }
                LiveResult.Ok(JSONObject())
            }
            else -> LiveResult.Ok(JSONObject())   // hand: raised hands travel as LiveKit data messages between the phones
        }
    }

    /** The answer LiveJoin reads, built from the server's token and the room's sealed details. */
    private fun joinJson(rid: String, o: JSONObject, t: JSONObject): JSONObject = JSONObject()
        .put("rid", rid).put("url", t.optString("url")).put("token", t.optString("token")).put("role", t.optString("role", "listener"))
        .put("title", o.optString("title")).put("kind", o.optString("kind")).put("hostUid", o.optString("hostUid")).put("openMic", o.optBoolean("openMic"))
        // The room name every member computes from the link (never the server's word for it): the E2EE key's info.
        .put("identity", t.optString("identity")).put("room", roomName(o.optString("rc"), o.optString("hp")))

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
