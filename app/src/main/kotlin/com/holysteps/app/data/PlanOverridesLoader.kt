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
        DuelChallengeFlag.load(ctx)
        FaithFamilyFlag.load(ctx)
        scope.launch {
            runCatching {
                val c = URL(URL_CONFIG).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                val config = try { JSONObject(c.inputStream.bufferedReader().readText()) } finally { c.disconnect() }
                // The console's on/off switches: usage analytics only reports while its switch is on.
                config.optJSONArray("flags")?.let { f ->
                    FeatureUse.setFlag(ctx, (0 until f.length()).any { f.optString(it) == FeatureUse.FLAG })
                    // The owner's switch for shareable Scripture Duel challenges (default on; live duels never depend on it).
                    DuelChallengeFlag.set(ctx, (0 until f.length()).any { f.optString(it) == DuelChallengeFlag.KEY })
                    // The owner's switch for My Faith Family (default on; plans and referral rewards never depend on it).
                    FaithFamilyFlag.set(ctx, (0 until f.length()).any { f.optString(it) == FaithFamilyFlag.KEY })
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

/**
 * The owner's switch "duel_challenges" (admin console, app-config `flags`). On by default; off hides the challenge
 * buttons and a challenge link shows "Challenges are paused". Existing live duels and every plan are unaffected.
 */
object DuelChallengeFlag {
    const val KEY = "duel_challenges"
    private const val PREFS = "duel_challenge_flag"
    @Volatile var on: Boolean = true
        private set

    fun load(ctx: Context) { on = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on", true) }

    fun set(ctx: Context, value: Boolean) {
        on = value
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on", value).apply()
    }
}
