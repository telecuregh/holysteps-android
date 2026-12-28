package com.holysteps.app.data

import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest

/**
 * Pure rules for in-app updates (no Android classes, so they are unit-tested on the JVM).
 * The manifest comes from our own server over HTTPS, but it is still treated as untrusted
 * input: only our host, only an immutable /holysteps/apk/ path, only a well-formed hash.
 */
const val UPDATE_HOST = "holysteps.org"
const val UPDATE_MANIFEST_URL = "https://$UPDATE_HOST/holysteps/update.json"
private const val APK_PATH_PREFIX = "/holysteps/apk/"
private const val MIN_APK_BYTES = 1_000_000L
private const val MAX_APK_BYTES = 500_000_000L

data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val releaseNotes: String,
    val releasedAt: String,
)

private val VERSION_NAME_RE = Regex("^[0-9A-Za-z.\\-]{1,32}$")
private val SHA256_RE = Regex("^[0-9a-fA-F]{64}$")

/** Returns null for anything malformed or unsafe — callers treat that as "no usable update". */
fun parseUpdateManifest(json: String): UpdateInfo? = try {
    val o = JSONObject(json)
    val versionName = o.optString("versionName")
    val versionCode = o.optInt("versionCode", 0)
    val apkUrl = o.optString("apkUrl")
    val sha = o.optString("sha256")
    val size = o.optLong("sizeBytes", 0)
    val uri = URI(apkUrl)
    val okUrl = uri.scheme == "https" && uri.host == UPDATE_HOST && uri.port == -1 && uri.userInfo == null &&
        uri.rawQuery == null && uri.rawFragment == null &&
        uri.path.startsWith(APK_PATH_PREFIX) && uri.path.endsWith("-release.apk") &&
        !uri.path.substring(APK_PATH_PREFIX.length).contains('/') && !uri.path.contains("..")
    if (versionCode <= 0 || !VERSION_NAME_RE.matches(versionName) || !SHA256_RE.matches(sha) ||
        size !in MIN_APK_BYTES..MAX_APK_BYTES || !okUrl
    ) null
    else UpdateInfo(
        versionName, versionCode, apkUrl, sha.lowercase(), size,
        o.optString("releaseNotes").trim().take(600), o.optString("releasedAt").take(40)
    )
} catch (_: Exception) {
    null
}

fun isUpdateAvailable(info: UpdateInfo, installedVersionCode: Int): Boolean = info.versionCode > installedVersionCode

fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

/** Friendly "x minutes ago" style text for the last-checked line. */
fun lastCheckedText(checkedAtMs: Long, nowMs: Long): String {
    if (checkedAtMs <= 0) return "Not checked yet"
    val mins = ((nowMs - checkedAtMs) / 60_000).coerceAtLeast(0)
    return when {
        mins < 1 -> "Checked just now"
        mins < 60 -> "Checked $mins min ago"
        mins < 24 * 60 -> "Checked ${mins / 60} h ago"
        else -> "Checked ${mins / (24 * 60)} d ago"
    }
}

/** Store installations must never reuse a downloaded website package, including after a restart. */
fun websiteUpdatesAllowed(store: String, selfUpdate: Boolean, playInstaller: Boolean) =
    store == "web" && selfUpdate && !playInstaller

fun eligiblePlayUpdate(installed: Int, offered: Int, available: Boolean): Boolean =
    available && offered > installed
