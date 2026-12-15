package com.holysteps.app.security

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.holysteps.app.data.AppIntegrity
import com.holysteps.app.data.MissionBackgroundSync
import com.holysteps.app.data.PrefKeys
import com.holysteps.app.data.StepGuard
import com.holysteps.app.data.StepTrust
import com.holysteps.app.data.TrustDays
import com.holysteps.app.data.holyDataStore
import com.holysteps.app.data.parseWalkRecords
import com.holysteps.app.data.todayString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Keeps HolySteps' server informed about this phone, and brings back what the server decides.
 *
 * It sends what the phone's own checks saw (mock location on a recorded walk, a machine's step rhythm, impossible steps
 * that were dropped, a hooked or re-signed app), one rounded number for the last week (average steps a day not backed by
 * a recorded GPS walk; never dates or daily totals, since 1.4.392), and,
 * once a day, proof that this is the real app on a real phone: a hardware attestation chain ([KeyAttestation]) and, on
 * the Google Play build, a Play Integrity token ([PlayIntegrity]), both bound to a one-time challenge from the server.
 *
 * It gets back the account's daily allowance for leaderboards and missions and, when the proof held, the key the app
 * signs its step totals with ([StepTrust]). The server's rules are in HolySteps-admin (trustCore.ts); firestore.rules
 * enforce the result.
 *
 * Quiet and best-effort: nothing here can slow or stop a walk, and whatever fails is simply tried again later.
 */
object TrustReporter {
    private const val HOST = "holysteps.org"
    private const val BASE = "https://$HOST/holysteps/api/trust"
    private const val PREFS = "trust_report"
    private const val K_SENT = "sent"
    private const val K_PROOF = "proof"            // when proof last earned the signing key
    private const val K_PROOF_TRY = "proof_try"
    private const val K_FLAGS = "flags"            // findings kept until a report has carried them (see [note])
    private const val MIN_GAP_MS = 5 * 60_000L             // never more often than this
    private const val HEARTBEAT_MS = 12 * 3_600_000L       // with nothing to tell, twice a day
    private const val PROOF_MS = 24 * 3_600_000L           // fresh proof once a day
    private const val PROOF_RETRY_MS = 6 * 3_600_000L      // how soon to try again when a try earned no key
    /** Dropped steps worth telling the server about right away; fewer wait for the next regular report. */
    private const val REJECTED_NOTABLE = 2_000L
    private val lock = Mutex()

    /** Keeps a finding (a flag's name) until a report has carried it, so it outlives the walk that saw it. */
    fun note(ctx: Context, flag: String) {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        synchronized(this) { p.edit().putStringSet(K_FLAGS, (p.getStringSet(K_FLAGS, emptySet()) ?: emptySet()) + flag).apply() }
    }

    /** [checker] is the walk service's; the app and the background worker have none. */
    /** [force]: the person asked (e.g. before putting money on a challenge), so skip the usual spacing and prove the phone now. */
    suspend fun report(ctx: Context, checker: LocationIntegrityChecker? = null, force: Boolean = false) {
        // Retired (local-only): no account and no device id leave the phone. Fair play now rides on the Play Integrity
        // pass that each relay put carries (IntegrityPass), checked and forgotten by the server.
        return
        @Suppress("UNREACHABLE_CODE")
        if (com.holysteps.app.BuildConfig.DEBUG) return
        if (!lock.tryLock()) return
        try {
            val app = ctx.applicationContext
            val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val sinceSent = now - p.getLong(K_SENT, 0L)
            if (!force && sinceSent in 0 until MIN_GAP_MS) return

            val kept = p.getStringSet(K_FLAGS, emptySet())?.toSet() ?: emptySet()
            val walkFlags = checker?.seenFlags().orEmpty() + kept
            val stepFlags = StepGuard.pendingFlags(app)
            val rejected = StepGuard.rejected(app)
            val notable = "MOCK_LOCATION" in walkFlags || stepFlags.isNotEmpty() || rejected >= REJECTED_NOTABLE
            // Fresh proof once a day; while the last try earned no key, again every few hours (not at every chance).
            val proofDue = (force && StepTrust.key(app, now) == null) ||
                (now - p.getLong(K_PROOF, 0L) !in 0 until PROOF_MS && now - p.getLong(K_PROOF_TRY, 0L) !in 0 until PROOF_RETRY_MS)
            if (!force && !notable && !proofDue && sinceSent in 0 until HEARTBEAT_MS) return

            val idToken = runCatching { Firebase.auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull() ?: return
            // Only for someone whose steps count somewhere (a league they joined, a shared church total, a mission) or who
            // asked for this check (a money challenge): one rounded weekly number, never a daily step history (S15).
            val unverified = if (force || com.holysteps.app.data.StepSharing.needed(app))
                runCatching { TrustDays.unverifiedDaily(recentDays(app), todayString()) }.getOrNull() else null
            withContext(Dispatchers.IO) {
                val body = JSONObject()
                    .put("flags", JSONArray((walkFlags + stepFlags).toList()))
                    .put("tampered", AppIntegrity.tampered)
                    .put("rejectedSteps", rejected)
                    .put("store", com.holysteps.app.BuildConfig.STORE)
                    .put("appVersion", com.holysteps.app.BuildConfig.VERSION_NAME)
                    .put("device", deviceId(app))
                    .also { o -> if (unverified != null) o.put("unverifiedDaily", unverified) }
                var sentProof = false
                if (proofDue) {
                    p.edit().putLong(K_PROOF_TRY, now).apply()
                    val nonce = runCatching { JSONObject(call("GET", "/nonce", idToken, null).second).optString("nonce") }.getOrDefault("")
                    if (Regex("[A-Za-z0-9_-]{32,128}").matches(nonce)) {
                        val chain = KeyAttestation.chain(nonce.toByteArray(Charsets.UTF_8))
                        val play = PlayIntegrity.token(app, nonce)
                        if (chain != null) body.put("keyAttestation", JSONArray(chain))
                        if (play != null) body.put("integrityToken", play)
                        if (chain != null || play != null) { body.put("nonce", nonce); sentProof = true }
                    }
                }
                val (code, text) = call("POST", "/report", idToken, body.toString())
                if (code != 200) return@withContext
                val j = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext
                val key = j.optString("key").takeIf { it.isNotBlank() }
                if (j.has("cap")) StepTrust.save(app, j.optInt("cap"), j.optString("tier"), key, now)
                val e = p.edit().putLong(K_SENT, now)
                if (sentProof && key != null) e.putLong(K_PROOF, now)
                e.apply()
                StepGuard.clearRejected(app, rejected)
                StepGuard.clearFlags(app, stepFlags)
                checker?.clearSeen(walkFlags)
                if (kept.isNotEmpty()) synchronized(this@TrustReporter) { p.edit().putStringSet(K_FLAGS, (p.getStringSet(K_FLAGS, emptySet()) ?: emptySet()) - kept).apply() }
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e
        } catch (_: Exception) { /* best effort */ } finally { lock.unlock() }
    }

    /**
     * The last eight days: steps that count in groups (typed-in and brought-in steps are left out, as they are from
     * every total), and how many of them were taken on recorded outdoor walks with a GPS route.
     */
    private suspend fun recentDays(app: Context): Map<String, Pair<Int, Int>> {
        val byDay = MissionBackgroundSync.readByDay(app)
        val walks = parseWalkRecords(app.holyDataStore.data.first()[PrefKeys.WALK_RECORDS] ?: "[]")
        return TrustDays.summarize(byDay, TrustDays.verifiedByDay(walks) { TrustDays.localDay(it) }, todayString())
    }

    /**
     * A one-way fingerprint of this phone for this app, so a block for proven cheating stays with the phone when the
     * app is reinstalled. It is a hash of Android's per-app device id: it can't be turned back into the id, names
     * nobody, and other apps on the phone see a different id.
     */
    @SuppressLint("HardwareIds")
    private fun deviceId(app: Context): String = runCatching {
        val id = Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID) ?: return@runCatching ""
        if (id.isBlank()) "" else MessageDigest.getInstance("SHA-256").digest("holysteps-device|$id".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    private fun call(method: String, path: String, idToken: String, body: String?): Pair<Int, String> {
        val u = URL(BASE + path)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = method; c.instanceFollowRedirects = false
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.setRequestProperty("Authorization", "Bearer $idToken")
            if (body != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) } }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(16 * 1024) } ?: ""
            return code to text
        } finally { c.disconnect() }
    }
}
