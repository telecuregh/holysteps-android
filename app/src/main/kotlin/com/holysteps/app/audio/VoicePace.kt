package com.holysteps.app.audio

import com.holysteps.app.data.sealedPrefs
import android.content.Context
import com.holysteps.app.data.UPDATE_HOST
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * How fast recorded voices speak (Grace's prayers, talks and stories, the sermons, the wake alarm). The Bible reader
 * has its own speed control and is not affected. The person's choice in Profile wins; until they choose, the pace set
 * on the server is used (app-versions.json "voicePace"), so a voice that sounds rushed can be slowed for everyone.
 */
object VoicePace {
    enum class Choice(val label: String, val rate: Float) { SLOWER("Slower", 0.85f), NORMAL("Normal", 1f), FASTER("Faster", 1.15f) }

    private const val PREFS = "voice_pace"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var user: Choice? = null
    @Volatile private var server: Float = 1f

    /** The rate every recorded voice (other than the Bible reader) plays at. */
    val current: Float get() = user?.rate ?: server

    val choice: Choice? get() = user

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

    /** Loads what was saved, then asks the server for its pace in the background. */
    fun init(ctx: Context) {
        val p = prefs(ctx)
        user = p.getString("choice", null)?.let { n -> Choice.entries.firstOrNull { it.name == n } }
        server = p.getFloat("server", 1f).takeIf { it in 0.7f..1.3f } ?: 1f
        scope.launch {
            runCatching {
                val c = URL("https://$UPDATE_HOST/holysteps/api/app-version").openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                val pace = try { JSONObject(c.inputStream.bufferedReader().readText()).optDouble("voicePace", 1.0).toFloat() } finally { c.disconnect() }
                if (pace in 0.7f..1.3f) { server = pace; p.edit().putFloat("server", pace).apply() }
            }
        }
    }

    fun set(ctx: Context, c: Choice) {
        user = c
        prefs(ctx).edit().putString("choice", c.name).apply()
    }
}
