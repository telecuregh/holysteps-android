package com.holysteps.app.data

import android.content.Context
import com.holysteps.app.data.net.Net
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

/**
 * `GET v2/config` at launch (owner, Dec 15): when this build is below `min_version` or listed in `blocked_builds`, paid
 * features lock (EntitlementGate) and the app asks once per launch to update from Google Play. Data always stays.
 * The last answer is kept sealed, so an offline launch of a blocked build stays locked. Nothing about the person or
 * the phone is sent: the request has no body and no id.
 *
 * Answer (RELAY-API "Remote config"): {v, min_version:{android, ios}, blocked_builds:[{platform, version_code|cert|version}], integrity_mode}.
 */
object AppConfig {
    private const val PREFS = "hs_app_config"
    const val UPDATE_TITLE = "Please update HolySteps from Google Play"
    const val UPDATE_BODY = "This version of HolySteps can't use paid features anymore. Your data stays on this phone. Update from Google Play to keep going."

    @Volatile var blocked: Boolean = false; private set
    /** True when the update notice should show (cleared when the person dismisses it for this launch). */
    val askUpdate = MutableStateFlow(false)

    /** Pure (tested): "1.4.411" compared part by part. */
    fun compareNames(a: String, b: String): Int {
        val x = a.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) { val c = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 }); if (c != 0) return c }
        return 0
    }

    /**
     * Pure (tested): whether [cfg] blocks this Android build. RELAY-API "Remote config":
     * {min_version:{android:"1.4.400"}, blocked_builds:[{platform:"android", version_code:431}, {platform:"android", cert:"<sha256>"}]}.
     */
    fun isBlocked(cfg: JSONObject, code: Int, name: String, certs: List<String> = emptyList()): Boolean {
        val min = when (val m = cfg.opt("min_version")) {
            is JSONObject -> m.optString("android")
            is String -> m
            else -> ""
        }
        val below = min.isNotBlank() && compareNames(name, min) < 0
        val list = cfg.optJSONArray("blocked_builds")
        val listed = list != null && (0 until list.length()).mapNotNull { list.optJSONObject(it) }.any { b ->
            b.optString("platform", "android") == "android" &&
                ((b.has("version_code") && b.optInt("version_code", -1) == code) ||
                    (b.optString("cert").isNotBlank() && certs.any { it.equals(b.optString("cert").replace(":", ""), ignoreCase = true) }) ||
                    (b.optString("version").isNotBlank() && compareNames(b.optString("version"), name) == 0))
        }
        return below || listed
    }

    /** The server refused this build (`update_required` from the tamper check or content keys). */
    fun serverSaysUpdate() { blocked = true; askUpdate.value = true }

    @Volatile private var certs: List<String> = emptyList()

    private fun apply(cfg: JSONObject) {
        blocked = isBlocked(cfg, com.holysteps.app.BuildConfig.VERSION_CODE, com.holysteps.app.BuildConfig.VERSION_NAME, certs)
        askUpdate.value = blocked
    }

    /** At launch: the saved answer first (offline), then the server's. */
    suspend fun refresh(ctx: Context) {
        val p = ctx.applicationContext.sealedPrefs(PREFS)
        if (certs.isEmpty()) certs = AppIntegrity.certHashes(ctx)
        p.getString("cfg", null)?.let { s -> runCatching { apply(JSONObject(s)) } }
        val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { Net.get("v2/config") }.getOrNull() } ?: return
        if (r.code != 200) { ErrorLog.record("config_${r.code}"); return }
        val cfg = runCatching { JSONObject(r.body) }.getOrNull() ?: return
        p.edit().putString("cfg", cfg.toString()).apply()
        LinkedUsage.onConfig(cfg)   // linked usage details: on only when the server says so
        apply(cfg)
    }
}
