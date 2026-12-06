package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Loads the admin console's "Free or paid" choices and on/off switches: the saved copy at once, then the server's in the background. */
object PlanOverridesLoader {
    private const val PREFS = "plan_overrides"
    private const val URL_CONFIG = "https://$UPDATE_HOST/api/holysteps/app-config"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val known = Feature.entries.map { it.name }.toSet()

    fun init(ctx: Context) {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        PlanOverrides.free = p.getStringSet("free", emptySet()).orEmpty().filter { it in known }.toSet()
        PlanOverrides.paid = p.getStringSet("paid", emptySet()).orEmpty().filter { it in known }.toSet()
        scope.launch {
            runCatching {
                val c = URL(URL_CONFIG).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                val config = try { JSONObject(c.inputStream.bufferedReader().readText()) } finally { c.disconnect() }
                // The console's on/off switches: usage analytics only reports while its switch is on.
                config.optJSONArray("flags")?.let { f ->
                    FeatureUse.setFlag(ctx, (0 until f.length()).any { f.optString(it) == FeatureUse.FLAG })
                }
                val access = config.optJSONObject("access") ?: return@runCatching
                fun list(name: String): Set<String> = access.optJSONArray(name)?.let { a ->
                    (0 until a.length()).map { a.optString(it) }.filter { it in known }.toSet() }.orEmpty()
                val free = list("free"); val paid = list("paid") - free
                PlanOverrides.free = free; PlanOverrides.paid = paid
                p.edit().putStringSet("free", free).putStringSet("paid", paid).apply()
            }
        }
    }
}
