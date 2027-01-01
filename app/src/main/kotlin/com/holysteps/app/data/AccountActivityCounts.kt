package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import org.json.JSONArray
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.sync.withLock
import java.net.HttpURLConnection
import java.net.URL

/** Send only allowlisted usage counters after an adult opts in. No free text or wellness entries. */
object AccountActivityCounts {
    private val worker=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private fun prefs(c:Context)=c.sealedPrefs("aggregate_choice_v2")
    private fun random()=ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    // The only value outside the account store is an installation nonce. Never copied to another phone.
    @Synchronized private fun installation(c:Context):String {
        val file=java.io.File(c.noBackupFilesDir,"coverage-install.v2")
        return runCatching {
            if(file.isFile)SealedFiles.read(file).decodeToString().takeIf { it.matches(Regex("[0-9a-f]{32}")) }?.let{return it}
            random().also { SealedFiles.write(file,it.encodeToByteArray()) }
        }.getOrElse { random() }
    }
    private fun eligible() = TeenMode.band.value == AgeBand.ADULT && !KidsMode.active
    private fun uid(c: Context) = FirebaseGate.currentUser(c)?.takeUnless { it.isAnonymous }?.uid
    fun available(c: Context) = eligible() && FeatureUse.isOn(c) && uid(c) != null
    fun answered(c: Context) = prefs(c).contains("yes")
    fun expanded(c: Context) = prefs(c).getBoolean("expanded", false)
    fun active(c: Context): Boolean {
        if (!eligible() || !prefs(c).getBoolean("yes", false) || !FeatureUse.isOn(c)) return false
        val user = uid(c) ?: return false
        val owner = prefs(c).getString("owner", null)
        if (owner != null) return user == owner
        if (expanded(c)) return false
        prefs(c).edit().putString("owner", user).apply()
        return true
    }
    const val notice = "Share daily account counts? These include app opens, sessions, whole minutes on screen, features such as Bible and fitness, and devotional, workout and walk completions. A random code links daily totals to your account for up to 30 days. Reports show groups only. No IP address, location, private content or health measurements in these counts. Turn off to remove this device’s counts."
    const val spanish = "¿Compartir recuentos diarios de tu cuenta? Incluyen aperturas, sesiones, minutos en pantalla, funciones como Biblia y ejercicio, y devocionales, entrenamientos y caminatas completados. Un código aleatorio vincula los totales a tu cuenta hasta 30 días. Solo se muestran grupos. Sin dirección IP, ubicación, contenido privado ni datos de salud en estos recuentos. Desactiva la opción para borrar los de este dispositivo."
    private val mutex = kotlinx.coroutines.sync.Mutex()
    @Volatile private var generation = 0L
    private var timer: Job? = null
    private var visible = false
    private var lastLeft: Long? = null

    @Synchronized fun end() {
        background()
        lastLeft = null
        generation++
    }
    @Synchronized fun choose(c: Context, on: Boolean) {
        val app = c.applicationContext
        if (on && !available(app)) return
        val p = prefs(app)
        generation++
        timer?.cancel()
        LinkedUsage.forget(app)
        p.edit().putBoolean("yes",on).putBoolean("expanded",on)
            .putString("device",p.getString("device",null) ?: installation(app))
            .putString("owner",if (on) uid(app) else null)
            .remove("sent").remove("pending").apply()
        if (on && visible) startTimer(app)
        flush(app)
    }
    private fun startTimer(app: Context) {
        timer?.cancel()
        val revision = generation
        timer = worker.launch {
            while (isActive) {
                delay(60_000)
                if (revision != generation || !active(app)) break
                report(app,"foreground_minute")
            }
        }
    }
    @Synchronized fun opened(c: Context) {
        if (visible) return
        visible = true
        if (!answered(c)) return
        if (!active(c) || !expanded(c)) { foreground(c); return }
        report(c,"app_open")
        if (AccountCountRules.newVisit(lastLeft,android.os.SystemClock.elapsedRealtime())) report(c,"session_start")
        startTimer(c.applicationContext)
    }
    @Synchronized fun background() {
        if (visible) lastLeft = android.os.SystemClock.elapsedRealtime()
        visible = false
        timer?.cancel()
        timer = null
    }
    fun foreground(c: Context) {
        if (!answered(c)) return
        if (active(c)) submit(c,"") else if (!prefs(c).getBoolean("yes",false)) flush(c.applicationContext)
    }
    fun report(c: Context, f: String) {
        if (active(c) && AccountCountRules.accepts(f,expanded(c))) submit(c,f)
    }
    private fun queue(c: Context): JSONArray =
        runCatching { JSONArray(prefs(c).getString("pending","[]") ?: "[]") }.getOrElse { JSONArray() }

    @Synchronized private fun submit(c: Context, f: String) {
        val app = c.applicationContext
        if (!active(app)) return
        val items = queue(app)
        while (items.length() >= 60) items.remove(0)
        items.put(JSONObject().put("feature",f).put("receipt",random()).put("day",AccountCountRules.day().toString()))
        prefs(app).edit().putString("pending",items.toString()).apply()
        flush(app)
    }
    @Synchronized private fun remove(c: Context, receipt: String, revision: Long) {
        if (revision != generation) return
        val items = queue(c)
        if (items.optJSONObject(0)?.optString("receipt") != receipt) return
        items.remove(0)
        prefs(c).edit().putString("pending",items.toString()).apply()
    }
    private suspend fun send(c: Context,b: JSONObject,userId: String?, revision: Long): Int {
        val token = if (userId != null) {
            val user = FirebaseGate.currentUser(c) ?: return 0
            if (user.uid != userId || user.isAnonymous) return 0
            user.getIdToken(false).await()?.token ?: return 0
        } else null
        if (revision != generation || (b.optString("action") != "no" && !active(c)) ||
            (userId != null && userId != uid(c))) return 0
        val conn=URL("https://holysteps.org/holysteps/api/account/coverage").openConnection() as HttpURLConnection
        try {
            conn.instanceFollowRedirects=false;conn.connectTimeout=8000;conn.readTimeout=8000
            conn.requestMethod="POST";conn.doOutput=true
            if(token!=null)conn.setRequestProperty("Authorization","Bearer $token")
            conn.setRequestProperty("Content-Type","application/json")
            conn.outputStream.use{it.write(b.toString().toByteArray())}
            return conn.responseCode
        }finally{conn.disconnect()}
    }
    private fun flush(c: Context) {
        val revision = generation
        worker.launch {
            mutex.withLock {
                if (generation == revision) runCatching { drain(c,revision) }
            }
        }
    }
    private suspend fun drain(c: Context,revision: Long) {
        val p = prefs(c)
        val id = p.getString("device",null) ?: return
        val yes = p.getBoolean("yes",false)
        if (yes && !active(c)) return
        val body = JSONObject().put("device",id).put("adult",true)
            .put("notice",if (expanded(c)) "aggregate-v3" else "aggregate-v2")
        val today = AccountCountRules.day()
        val sent = p.getString("sent",null)
        if (if (yes) sent != today.toString() else sent == null) {
            if (send(c,body.put("action",if (yes) "yes" else "no"),null,revision) != 200) return
            synchronized(this) {
                if (generation != revision) return
                p.edit().putString("sent",today.toString()).apply()
            }
        }
        if (!yes) return
        val userId = uid(c) ?: return
        val days = setOf(today.toString(),today.minusDays(1).toString())
        while (revision == generation && active(c)) {
            val item = queue(c).optJSONObject(0) ?: return
            val receipt = item.getString("receipt")
            if (item.getString("day") in days) {
                body.put("action","count").put("feature",item.getString("feature")).put("receipt",receipt).put("day",item.getString("day"))
                if (send(c,body,userId,revision) !in setOf(200,400,403)) return
            }
            remove(c,receipt,revision)
        }
    }
}

object AccountCountRules {
    private val standard = "home profile settings search plans faith_tab bible listen devotion verses verse_memory reading_plan quiz music hymns sermon stories studies bible_map journeys audio_sanctuary community groups live widgets today_open walk_finish duels church garden readtogether tradition explain rewards".split(" ").toSet()
    private val extended = "fitness_tab walks fitness workouts form_coach programs treadmill app_open session_start foreground_minute devotion_done workout_done".split(" ").toSet()
    fun accepts(feature: String, expanded: Boolean) = feature in standard || (expanded && feature in extended)
    fun day(now: Instant = Instant.now()) = now.atZone(ZoneId.of("America/New_York")).toLocalDate()
    fun newVisit(left: Long?, now: Long) = left == null || now-left >= 1_800_000L
}
