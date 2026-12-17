package com.holysteps.app.data.net

import java.net.HttpURLConnection
import java.net.URL

/**
 * The one way the local-only parts of HolySteps talk to holysteps.org: JSON in, JSON out, with no account, no cookie,
 * no Authorization header and no device or install id (local-only decisions 1, 4 and 7). Only fixed header names are
 * allowed; [Guard] refuses anything else before a byte leaves the phone, and tests swap [transport] to record every call.
 */
object Net {
    const val HOST = "holysteps.org"
    const val API = "https://$HOST/holysteps/api"

    data class Request(val url: String, val body: String, val headers: Map<String, String>, val method: String = "POST")
    data class Response(val code: Int, val body: String, val date: Long = 0L)   // date: the server's Date header (ms), 0 if none

    fun interface Transport { fun send(r: Request): Response }

    /** Header names a request may carry. Nothing here can identify a person or a phone. */
    val ALLOWED_HEADERS = setOf("Content-Type", "X-HS-Pass", "X-HS-Integrity", "X-HS-App", "X-HS-App-Version", "X-HS-Pow")
    /** The marketing version (e.g. 1.4.411), sent on integrity and content-key calls: no id, only for blocked builds. */
    val APP_VERSION: Map<String, String> get() = mapOf("X-HS-App-Version" to com.holysteps.app.BuildConfig.VERSION_NAME)

    /** Body field names that must never appear in anything sent (checked recursively in tests and before sending). */
    val FORBIDDEN_FIELDS = setOf("uid", "userId", "accountId", "obfuscatedAccountId", "deviceId", "device", "installId",
        "androidId", "adId", "advertisingId", "email", "token_uid", "fid", "idToken", "pushToken", "fcm")

    object Guard {
        fun check(r: Request) {
            require(URL(r.url).let { it.protocol == "https" && it.host == HOST }) { "blocked host" }
            for (h in r.headers.keys) require(h in ALLOWED_HEADERS) { "header not allowed: $h" }
            require(!hasForbidden(r.body)) { "identifier in body" }
        }

        fun hasForbidden(body: String): Boolean {
            if (body.isBlank()) return false
            val t = body.trim()
            return runCatching {
                when {
                    t.startsWith("{") -> walk(org.json.JSONObject(t))
                    t.startsWith("[") -> walk(org.json.JSONArray(t))
                    else -> false
                }
            }.getOrDefault(true)
        }

        private fun walk(v: Any?): Boolean = when (v) {
            is org.json.JSONObject -> v.keys().asSequence().any { k -> k in FORBIDDEN_FIELDS || walk(v.opt(k)) }
            is org.json.JSONArray -> (0 until v.length()).any { walk(v.opt(it)) }
            else -> false
        }
    }

    @Volatile var transport: Transport = Transport { r -> http(r) }

    /** Called with the URL of a request that failed (a network error or a 5xx): only the usage counts listen (by route, no address kept). */
    @Volatile var onFailure: ((String) -> Unit)? = null

    private fun sendWatched(r: Request): Response {
        val resp = try { transport.send(r) } catch (e: Exception) { runCatching { onFailure?.invoke(r.url) }; throw e }
        if (resp.code >= 500) runCatching { onFailure?.invoke(r.url) }
        return resp
    }

    /** POSTs [body] to [path] under the API. Throws on a network failure; the caller decides what that means. */
    fun post(path: String, body: String, headers: Map<String, String> = emptyMap()): Response {
        val r = Request(if (path.startsWith("https://")) path else "$API/$path", body,
            mapOf("Content-Type" to "application/json") + headers)
        Guard.check(r)
        return sendWatched(r)
    }

    /** GETs [path] under the API (no body; same header rules). */
    fun get(path: String, headers: Map<String, String> = emptyMap()): Response {
        val r = Request(if (path.startsWith("https://")) path else "$API/$path", "", headers, "GET")
        Guard.check(r)
        return sendWatched(r)
    }

    private fun http(r: Request): Response {
        val c = URL(r.url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = r.method
            c.instanceFollowRedirects = false
            c.useCaches = false
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.doOutput = r.method == "POST"
            // HttpURLConnection adds a User-Agent with the OS version only; no cookies are kept (no CookieHandler is set).
            for ((k, v) in r.headers) c.setRequestProperty(k, v)
            if (r.method == "POST") c.outputStream.use { it.write(r.body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val s = if (code in 200..299) c.inputStream else c.errorStream
            return Response(code, s?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(256 * 1024) } ?: "", c.date)
        } finally { c.disconnect() }
    }
}
