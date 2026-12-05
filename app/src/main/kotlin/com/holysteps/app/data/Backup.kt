package com.holysteps.app.data

import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Encrypted backup: everything HolySteps keeps on the phone, sealed on the phone with a key made from the person's
 * recovery code, saved on our server as unreadable bytes, and brought back on a new phone with the same code.
 * Without the code nobody, including us, can open it. Freedom is included only if the person turns that on.
 *
 * Not included: things tied to this phone or this account (step counter baselines, plans and purchases, leagues),
 * skin journal photos and your own music files. Plans come back separately after a restore: see PlanClaim.
 */
object Backup {
    const val FORMAT = 1
    private const val PREFS = "hs_vault"            // never backed up itself
    private const val K_CODE = "code"
    private const val K_CLOUD = "cloud_on"          // daily cloud backup is running (separate from merely having a code)
    private const val K_LAST = "last_at"
    private const val K_ERROR = "last_error"
    private const val K_FREEDOM = "include_freedom"
    private const val K_HASH = "last_hash"          // what the last successful backup held (no upload when nothing changed)
    /** How often HolySteps backs up by itself while backup is on. */
    const val EVERY_MINUTES = 60L
    private const val LOCK_WAIT_MS = 150_000L     // a second backup waits this long for one already running
    private const val UPLOAD_WAIT_MS = 120_000L   // never "Backing up…" forever: a stuck upload gives up after this
    private const val WORK = "holysteps_backup"
    private const val MAX_WALK_BYTES = 6 * 1024 * 1024

    /** Main settings that belong to this phone or this account, so they're neither saved nor restored. */
    val DEVICE_KEYS = setOf(
        "last_sensor_steps", "bg_step_ledger", "today_steps", "last_step_date",
        "is_premium", "subscription_plan", "subscription_tier", "admin_granted_premium",
        "plan_ends_faith", "plan_ends_fitness", "plan_ends_cycle", "plan_ends_wellness", "trial_used_at",
        "league_id", "league_id_week", "league_tier", "duel_rating", "legal_synced_version",
        "auto_suggest_last_ms", "auto_cooldown_until_ms",
        // Whose the counted steps on this phone are, and a restore still waiting to be checked (GroupSteps).
        "steps_owner", "other_account_days", "restored_steps",
        // New-parent mood self-checks: the New parents screen promises they never leave this phone, backups included.
        "postpartum_checks",
    )

    /** Small settings files that are worth bringing to a new phone. */
    val SHARED_FILES = listOf(
        "holysteps_habits", "sleep_sounds", "verse_review", "sunday_reflection", "morning_stretch", "bedtime_dnd",
        "night_session", "phone_sleep", "care_signals", "hs_explainers", "plan_reminder", "day_nudges", "baby_art",
        // Medicines and their reminders, the "whole you" history, where Bible listening stopped, and the app language.
        "health_helper", "cycle_log", "symptom_scores", "preg_tools", "whole_you", "bible_listening", "hs_lang", "sermon_prefs", "group_sharing", "appearance_prefs",
        // Food & water, habits, the strength log, health numbers and mind-track progress (BodyBasics).
        "body_basics",
        // Partner coaching pairing secrets (PairKeys), so a restored phone can still read and write the shared tips.
        PairKeys.FILE,
        // The person's own logs and the choices they made, so a restore brings everything back. Values sealed with this
        // phone's key ("hse1:") go in opened (see snapshot) and are sealed again on their next save.
        "blood_pressure", "headache_tracker", "temp_log", "men_care", "women_care", "fertility_prefs", "loss_prefs", "her_cycle",
        "rhythms", "sermon_reflection", "spirit_stress", "engagement", "listen_planner", "declaration_planner", "breath_advisor", "breath_haptics", AppTelemetry.SHARE_PREFS,
        "cycle_lock", "training_voice", "voice_pace", "form_coach", "home_shortcuts", "right_now", "first_week",
        "habit_circle_help", "live_rooms", "sermon_takes",
        // Left out on purpose: what belongs to this phone or this install (step_guard, step_trust, trust_report, route_seal,
        // push_registry, hs_update, play_updates, update_check, hs_home, health_connect, site_block_watch, content_keys,
        // plan_overrides, feature_use, env_log, my_music, sermon_audio, duel_alerts' topic sign-up), to the account on the
        // server (holysteps_safety, mission_sync, believer), what is promised never to leave the phone (new_parent_care),
        // and HolySteps' own keys (hs_vault, hs_recovery, hs_plan_claim; hs_pairkeys is above as PairKeys.FILE).
    )

    data class Status(val on: Boolean = false, val lastAt: Long = 0L, val error: String = "", val running: Boolean = false, val includeFreedom: Boolean = false)

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()
    private val lock = Mutex()
    /** Backups run here, not in a screen's scope: leaving the screen never stops one halfway. */
    private val work = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun refresh(ctx: Context) {
        val p = prefs(ctx)
        _status.value = _status.value.copy(on = p.getBoolean(K_CLOUD, p.contains(K_CODE)), lastAt = p.getLong(K_LAST, 0L), error = p.getString(K_ERROR, "") ?: "",
            includeFreedom = p.getBoolean(K_FREEDOM, false))
    }

    /** The recovery code kept (encrypted) on this phone, so it can be shown again. */
    fun recoveryCode(ctx: Context): String? = Vault.unwrap(prefs(ctx).getString(K_CODE, null))

    fun setIncludeFreedom(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean(K_FREEDOM, on).apply(); refresh(ctx) }

    // ── Turning on and off ──────────────────────────────────────────────────

    /** Saves [code] (encrypted with this phone's Keystore), backs up now, and every hour after. */
    suspend fun turnOn(ctx: Context, code: String): Result<Unit> = withContext(Dispatchers.IO) {
        val wrapped = Vault.wrap(code) ?: return@withContext Result.failure(IllegalStateException("This phone couldn't store the code securely."))
        val old = recoveryCode(ctx)
        prefs(ctx).edit().putString(K_CODE, wrapped).putBoolean(K_CLOUD, true).remove(K_ERROR).remove(K_HASH).apply()
        schedule(ctx)
        if (old != null && old != code) runCatching { Recovery.rotate(ctx, old, code) }
        // The default safe place for the code: Block Store on the phone (moves to a new Android phone), not our server.
        runCatching { BlockStoreBackup.save(ctx, Vault.normalizeRecoveryCode(code) ?: code) }
        backUpNow(ctx)
    }

    /**
     * After signing in to an account with no backup yet: this phone's data becomes the account's backup, by itself
     * (nobody has to tap anything), then every hour. Runs in Backup's own scope, so leaving the screen doesn't stop it,
     * and the caller gets an answer within a few minutes at most, never an endless "Backing up…".
     */
    suspend fun adopt(ctx: Context, code: String): Result<Unit> {
        val app = ctx.applicationContext
        val job = work.async { turnOn(app, code) }
        return kotlinx.coroutines.withTimeoutOrNull(LOCK_WAIT_MS + UPLOAD_WAIT_MS + 30_000L) { job.await() }
            ?: Result.failure(IllegalStateException("The backup is taking longer than usual. HolySteps keeps trying by itself every hour."))
    }

    /** Stores a recovery code on this phone without turning on daily cloud backup. Used when someone saves a one-off
     *  backup file before turning on backup, so the file and a later cloud backup share the same single code. */
    fun setCode(ctx: Context, code: String) {
        // Mark cloud backup as off explicitly: without the flag, having a code read as "backup is on" (the setting
        // from before the flag existed), so the screen said "Backup is on" while nothing was ever uploaded.
        Vault.wrap(code)?.let { w ->
            val e = prefs(ctx).edit().putString(K_CODE, w)
            if (!prefs(ctx).contains(K_CLOUD)) e.putBoolean(K_CLOUD, false)
            e.apply()
        }
        refresh(ctx)
    }

    /** Whether the daily cloud backup is running (not merely a code kept for backup files). */
    fun cloudOn(ctx: Context): Boolean = prefs(ctx).let { it.getBoolean(K_CLOUD, it.contains(K_CODE)) }

    /** Stops backing up and deletes the backup from the server. */
    suspend fun turnOff(ctx: Context): Result<Unit> = withContext(Dispatchers.IO) {
        val code = recoveryCode(ctx)
        if (code != null) {
            val k = Vault.backupKeys(code)
            val r = Vault.request("DELETE", "/backup/${k.lookup}", mapOf("X-Backup-Auth" to k.secret))
            if (!r.ok && r.code != 404) return@withContext Result.failure(IllegalStateException(r.error()))
            // With the backup gone, a recovery email's sealed copy of the code has nothing left to restore.
            Recovery.forget(ctx, code)
        }
        prefs(ctx).edit().remove(K_CODE).remove(K_CLOUD).remove(K_LAST).remove(K_ERROR).apply()
        BlockStoreBackup.delete(ctx)
        runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(WORK) }
        refresh(ctx)
        Result.success(Unit)
    }

    /** Every hour while backup is on (UPDATE: a phone that had the old daily schedule moves to hourly). */
    fun schedule(ctx: Context) {
        runCatching {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<BackupWorker>(EVERY_MINUTES, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build())
                    .build())
        }
    }

    // ── Backing up ──────────────────────────────────────────────────────────

    /**
     * Backs up now. [force] false (the hourly run): nothing is uploaded when nothing changed since the last backup,
     * which still counts as backed up. Two backups never run at once: a second one waits for the first (up to
     * [LOCK_WAIT_MS]); an upload that hangs gives up after [UPLOAD_WAIT_MS], so it always ends with an answer.
     */
    suspend fun backUpNow(ctx: Context, force: Boolean = true): Result<Unit> {
        kotlinx.coroutines.withTimeoutOrNull(LOCK_WAIT_MS) { lock.lock() }
            ?: return Result.failure(IllegalStateException("A backup is already running. It finishes by itself."))
        try {
            return withContext(Dispatchers.IO) {
                val code = recoveryCode(ctx) ?: return@withContext Result.failure(IllegalStateException("Backup is off."))
                _status.value = _status.value.copy(running = true)
                val now = System.currentTimeMillis()
                val result = runCatching {
                    val snap = snapshot(ctx)
                    val hash = contentHash(snap)
                    val p0 = prefs(ctx)
                    if (!force && hash == p0.getString(K_HASH, null) && now - p0.getLong(K_LAST, 0L) < 24 * 3_600_000L) return@runCatching hash
                    val k = Vault.backupKeys(code)
                    val plain = snap.toString().toByteArray(Charsets.UTF_8)
                    val sealed = Vault.seal(k.key, Vault.gzip(plain), "holysteps-backup-v1:${k.lookup}")
                    val upload = work.async { Vault.request("PUT", "/backup/${k.lookup}", mapOf("X-Backup-Auth" to k.secret), sealed) }
                    val r = kotlinx.coroutines.withTimeoutOrNull(UPLOAD_WAIT_MS) { upload.await() }
                        ?: run { upload.cancel(); error("Couldn't reach HolySteps. Check your connection and try again.") }
                    if (!r.ok) error(r.error())
                    hash
                }
                val p = prefs(ctx).edit()
                if (result.isSuccess) p.putLong(K_LAST, now).putString(K_HASH, result.getOrNull()).remove(K_ERROR)
                else p.putString(K_ERROR, result.exceptionOrNull()?.message ?: "Backup failed.")
                p.apply()
                _status.value = _status.value.copy(running = false)
                refresh(ctx)
                result.map { }
            }
        } finally {
            _status.value = _status.value.copy(running = false)
            lock.unlock()
        }
    }

    /** What a backup holds, without the moment it was made: equal when nothing changed. */
    internal fun contentHash(snapshot: JSONObject): String {
        val copy = JSONObject(snapshot.toString()).apply { remove("createdAt") }
        return java.security.MessageDigest.getInstance("SHA-256").digest(copy.toString().toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    /** Everything to back up, as JSON. */
    suspend fun snapshot(ctx: Context): JSONObject {
        val app = ctx.applicationContext
        val root = JSONObject().put("v", FORMAT).put("createdAt", System.currentTimeMillis()).put("app", com.holysteps.app.BuildConfig.VERSION_NAME)
        val main = app.holyDataStore.data.first()
        root.put("main", encode(main, DEVICE_KEYS))
        // Signed with the account's key when this phone holds one, so the steps count in groups again after a restore
        // (GroupSteps). Without it they come back for the person's own history only.
        StepTrust.sign(app, GroupSteps.backupPayload(main[PrefKeys.STEP_HISTORY] ?: "", main[PrefKeys.UNCOUNTED_STEPS] ?: ""))?.let { root.put("stepsSig", it) }
        root.put("baby", encode(BabyStore.raw(app), emptySet()))
        val shared = JSONObject()
        for (name in SHARED_FILES) {
            // Values sealed with this phone's Keystore key ("hse1:") can't be opened on another phone, so they go into
            // the backup (itself locked with the recovery code) opened, and are sealed again on their next save.
            val all = app.getSharedPreferences(name, Context.MODE_PRIVATE).all.mapValues { (_, v) -> if (v is String && v.startsWith("hse1:")) LocalCrypto.openString(v) ?: "" else v }
            if (all.isNotEmpty()) shared.put(name, encodeMap(all))
        }
        root.put("shared", shared)
        if (prefs(ctx).getBoolean(K_FREEDOM, false)) {
            FreedomStore.init(app)
            root.put("freedom", FreedomStore.readNow(app).toJson())
        }
        val walks = JSONObject(); var total = 0
        File(app.filesDir, "walks").listFiles()?.filter { it.isFile && (it.name.endsWith(".rt") || it.name.endsWith(".pr")) }
            ?.sortedByDescending { it.lastModified() }?.forEach { f ->
                if (total + f.length() <= MAX_WALK_BYTES) runCatching { LocalCrypto.open(f.readBytes()) }.getOrNull()?.let { plain -> total += f.length().toInt(); walks.put(f.name, android.util.Base64.encodeToString(plain, android.util.Base64.NO_WRAP)) }
            }
        root.put("walks", walks)
        return root
    }

    // ── Backup files ────────────────────────────────────────────────────────
    // The same backup, saved as a file the person keeps wherever they like (Drive, email, a computer) and restores
    // from without our server. Sealed with the same recovery code: the file alone opens nothing.

    private val FILE_MAGIC = "HOLYSTEPS-BACKUP-1\n".toByteArray(Charsets.US_ASCII)
    private const val FILE_MAX_BYTES = 64 * 1024 * 1024

    /** Suggested name for a backup file, e.g. HolySteps-backup-2026-11-14.hsbackup. */
    fun fileName(): String = "HolySteps-backup-" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) + ".hsbackup"

    /** Writes an encrypted backup file to [uri] (from the system's "save file" picker), locked with [code]. */
    suspend fun exportFile(ctx: Context, uri: android.net.Uri, code: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val k = Vault.backupKeys(code)
            val plain = snapshot(ctx).toString().toByteArray(Charsets.UTF_8)
            val sealed = Vault.seal(k.key, Vault.gzip(plain), "holysteps-backup-file-v1")
            val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Couldn't open that file to write.")
            out.use { it.write(FILE_MAGIC); it.write(sealed) }
            Unit
        }
    }

    /** Opens a backup file chosen with the system's file picker (doesn't change anything on the phone yet). */
    suspend fun readFile(ctx: Context, uri: android.net.Uri, code: String): Fetched = withContext(Dispatchers.IO) {
        val bytes = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { inp ->
                val buf = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                while (true) {
                    val n = inp.read(chunk); if (n < 0) break
                    buf.write(chunk, 0, n)
                    if (buf.size() > FILE_MAX_BYTES) error("too big")
                }
                buf.toByteArray()
            }
        }.getOrNull() ?: return@withContext Fetched.Failed("That file couldn't be read.")
        if (bytes.size <= FILE_MAGIC.size || !bytes.copyOfRange(0, FILE_MAGIC.size).contentEquals(FILE_MAGIC))
            return@withContext Fetched.Failed("That isn't a HolySteps backup file.")
        val k = Vault.backupKeys(code)
        val plain = Vault.open(k.key, bytes.copyOfRange(FILE_MAGIC.size, bytes.size), "holysteps-backup-file-v1")?.let { Vault.gunzip(it) }
            ?: return@withContext Fetched.Failed("That backup file couldn't be opened with this code.")
        val json = runCatching { JSONObject(String(plain, Charsets.UTF_8)) }.getOrNull()
            ?: return@withContext Fetched.Failed("That backup file is damaged.")
        if (json.optInt("v") > FORMAT) return@withContext Fetched.Failed("That backup was made by a newer HolySteps. Update the app and try again.")
        Fetched.Ok(json, json.optLong("createdAt"))
    }

    // ── Restoring ───────────────────────────────────────────────────────────

    sealed interface Fetched {
        data class Ok(val snapshot: JSONObject, val createdAt: Long) : Fetched
        data class Failed(val message: String) : Fetched
    }

    /** Downloads and opens the backup for [code] (doesn't change anything on the phone yet). */
    suspend fun fetch(code: String): Fetched = withContext(Dispatchers.IO) {
        val k = Vault.backupKeys(code)
        val r = Vault.request("GET", "/backup/${k.lookup}", mapOf("X-Backup-Auth" to k.secret))
        if (r.code == 404) return@withContext Fetched.Failed("No backup found for that recovery code. Check it and try again.")
        if (!r.ok) return@withContext Fetched.Failed(r.error())
        val plain = Vault.open(k.key, r.body, "holysteps-backup-v1:${k.lookup}")?.let { Vault.gunzip(it) }
            ?: return@withContext Fetched.Failed("That backup couldn't be opened with this code.")
        val json = runCatching { JSONObject(String(plain, Charsets.UTF_8)) }.getOrNull()
            ?: return@withContext Fetched.Failed("That backup is damaged.")
        if (json.optInt("v") > FORMAT) return@withContext Fetched.Failed("That backup was made by a newer HolySteps. Update the app and try again.")
        Fetched.Ok(json, json.optLong("createdAt"))
    }

    /**
     * Puts a fetched backup on this phone, replacing what's here (except what belongs to this phone), keeps backing up
     * with the same code, asks Android to re-arm reminders and alarms, and brings the plan over to this phone's account
     * (PlanClaim). The app should restart afterwards.
     */
    suspend fun restore(ctx: Context, snapshot: JSONObject, code: String, keepBackingUp: Boolean = true) = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        app.holyDataStore.edit { p ->
            val keep = p.asMap().filterKeys { it.name in DEVICE_KEYS }
            p.clear()
            decodeInto(p, snapshot.optJSONObject("main"), DEVICE_KEYS)
            keep.forEach { (k, v) -> @Suppress("UNCHECKED_CAST") p[k as Preferences.Key<Any>] = v }
            // The steps that came with the backup are held back from groups until its signature has been checked
            // against this account's key (AppViewModel.settleRestoredSteps): a backup put together by hand has none.
            val history = p[PrefKeys.STEP_HISTORY] ?: ""
            val today = todayString()
            val running = if ((p[PrefKeys.LAST_STEP_DATE] ?: "") == today) p[PrefKeys.TODAY_STEPS] ?: 0 else 0
            // They are this account's to prove: whoever is signed in now (a sign-in just before the restore included).
            runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()?.let { p[PrefKeys.STEPS_OWNER] = it }
            p[PrefKeys.RESTORED_STEPS] = JSONObject().put("h", history).put("u", p[PrefKeys.UNCOUNTED_STEPS] ?: "").put("sig", snapshot.optString("stepsSig")).toString()
            p[PrefKeys.UNCOUNTED_STEPS] = serializeStepHistory(GroupSteps.disown(parseStepHistory(history).let { h -> h + (today to maxOf(h[today] ?: 0, running)) },
                parseStepLedger(p[PrefKeys.BG_STEP_LEDGER] ?: "")))
        }
        BabyStore.restoreRaw(app) { p -> decodeInto(p, snapshot.optJSONObject("baby"), emptySet()) }
        snapshot.optJSONObject("shared")?.let { shared ->
            for (name in SHARED_FILES) {
                val obj = shared.optJSONObject(name) ?: continue
                val e = app.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
                for (key in obj.keys()) {
                    val a = obj.optJSONArray(key) ?: continue
                    when (a.optString(0)) {
                        "b" -> e.putBoolean(key, a.optBoolean(1)); "i" -> e.putInt(key, a.optInt(1)); "l" -> e.putLong(key, a.optLong(1))
                        "f" -> e.putFloat(key, a.optDouble(1).toFloat()); "s" -> e.putString(key, a.optString(1))
                        "ss" -> e.putStringSet(key, a.optJSONArray(1)?.let { s -> (0 until s.length()).map { s.optString(it) }.toSet() } ?: emptySet())
                    }
                }
                e.commit()
            }
        }
        snapshot.optString("freedom").takeIf { it.isNotBlank() }?.let { json ->
            runCatching { FreedomStore.restore(app, parseFreedomState(json)) }
        }
        snapshot.optJSONObject("walks")?.let { walks ->
            val dir = File(app.filesDir, "walks").apply { mkdirs() }
            for (name in walks.keys()) {
                if (!Regex("""^[A-Za-z0-9_\-]{1,60}\.(rt|pr)$""").matches(name)) continue
                runCatching { File(dir, name).writeBytes(LocalCrypto.seal(LocalCrypto.open(android.util.Base64.decode(walks.optString(name), android.util.Base64.NO_WRAP)))) }
            }
        }
        // Keep backing up to the same place, now from this phone.
        if (keepBackingUp) {
            val old = recoveryCode(app)
            if (old != null && old != code) Recovery.rotate(app, old, code)
            Vault.wrap(code)?.let { prefs(app).edit().putString(K_CODE, it).putBoolean(K_CLOUD, true).putLong(K_LAST, snapshot.optLong("createdAt")).remove(K_ERROR).apply() }
            runCatching { BlockStoreBackup.save(app, code) }
            schedule(app)
        }
        refresh(app)
        // Reminders, the wake-up alarm and the widget are armed again from what was restored, and finished before this
        // returns: the app restarts right after, which would cut a broadcast's work short. (The next start arms them again.)
        runCatching { ReminderRearm.all(app) }
        AppTelemetry.restored(app)   // monitoring: a sign-in by restore (unless an account sign-in just sent one)
        // The plan: on a new phone this is a new identity, so the plan is moved over from the account that saved the
        // backup (PlanClaim). Never fails the restore: a claim that doesn't go through is retried at the next launch.
        runCatching { PlanClaim.afterRestore(app, code) }
    }

    // ── Encoding settings ───────────────────────────────────────────────────

    internal fun encode(p: Preferences, skip: Set<String>): JSONObject {
        val out = JSONObject()
        for ((k, v) in p.asMap()) if (k.name !in skip) typed(v)?.let { out.put(k.name, it) }
        return out
    }

    internal fun encodeMap(all: Map<String, *>): JSONObject {
        val out = JSONObject()
        for ((k, v) in all) typed(v)?.let { out.put(k, it) }
        return out
    }

    private fun typed(v: Any?): JSONArray? = when (v) {
        is Boolean -> JSONArray().put("b").put(v)
        is Int -> JSONArray().put("i").put(v)
        is Long -> JSONArray().put("l").put(v)
        is Float -> JSONArray().put("f").put(v.toDouble())
        is Double -> JSONArray().put("d").put(v)
        // A value sealed with this phone's key (LocalCrypto) goes in opened; the backup itself is encrypted with the code.
        is String -> JSONArray().put("s").put(LocalCrypto.openString(v) ?: v)
        is Set<*> -> JSONArray().put("ss").put(JSONArray(v.map { it.toString() }))
        else -> null
    }

    internal fun decodeInto(p: MutablePreferences, obj: JSONObject?, skip: Set<String>) {
        obj ?: return
        for (name in obj.keys()) {
            if (name in skip) continue
            val a = obj.optJSONArray(name) ?: continue
            when (a.optString(0)) {
                "b" -> p[booleanPreferencesKey(name)] = a.optBoolean(1)
                "i" -> p[intPreferencesKey(name)] = a.optInt(1)
                "l" -> p[longPreferencesKey(name)] = a.optLong(1)
                "f" -> p[floatPreferencesKey(name)] = a.optDouble(1).toFloat()
                "d" -> p[doublePreferencesKey(name)] = a.optDouble(1)
                "s" -> p[stringPreferencesKey(name)] = a.optString(1)
                "ss" -> p[stringSetPreferencesKey(name)] = a.optJSONArray(1)?.let { s -> (0 until s.length()).map { s.optString(it) }.toSet() } ?: emptySet()
            }
        }
    }
}

/** The hourly backup, while backup is on (nothing is uploaded when nothing changed). */
class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (Backup.recoveryCode(applicationContext) == null || !Backup.cloudOn(applicationContext)) return Result.success()
        return if (Backup.backUpNow(applicationContext, force = false).isSuccess) Result.success() else Result.retry()
    }
}
