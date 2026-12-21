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
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Encrypted backup: everything HolySteps keeps on the phone, sealed on the phone with a key made from the person's
 * recovery code, and brought back on a new phone with the same code. Without the code nobody, including us, can open
 * it. Freedom is included only if the person turns that on.
 *
 * Own backup (OWN-BACKUP-CONTRACT, Dec 11 2026): the sealed backup is written to the person's own places only, this
 * phone's backup file (which Android's backup carries to their Google account) and a folder they choose (OwnBackup,
 * OwnBackupFile). This version never uploads a backup to HolySteps' server; it only reads an older one there to
 * restore it, and deletes it once the person's own backup is in place.
 *
 * Not included: things tied to this phone or this account (step counter baselines, plans and purchases, leagues),
 * skin journal photos and your own music files. Plans come back separately after a restore: see PlanClaim.
 *
 * Cycle, pregnancy and pregnancy-loss records ([CYCLE_MAIN_KEYS], [CYCLE_FILES]) go in the main backup only while it
 * opens with her recovery code alone. Once she lets HolySteps keep a sealed copy of that code (Recovery escrow), our
 * server could open the main backup, so from then on those records are taken out of it ([cycleLeftOut]) and go in a
 * separate section ("cycleSealed") locked with a key made on her phone and kept only there and in Google's Block Store
 * ([CycleBackupKey]), never sent to HolySteps. A restore opens that section when the key is on the phone; otherwise it
 * keeps the cycle records already on the phone instead of wiping them.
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
        "legal_accepted_version", // consent belongs to this install, not to the restored snapshot
        "last_sensor_steps", "bg_step_ledger", "today_steps", "last_step_date",
        "is_premium", "subscription_plan", "subscription_tier", "admin_granted_premium",
        "plan_ends_faith", "plan_ends_fitness", "plan_ends_cycle", "plan_ends_wellness", "trial_used_at",
        "league_id", "league_id_week", "league_tier", "duel_rating", "legal_synced_version",
        "auto_suggest_last_ms", "auto_cooldown_until_ms",
        // Whose the counted steps on this phone are, and a restore still waiting to be checked (GroupSteps).
        "steps_owner", "other_account_days", "restored_steps",
        // New-parent mood self-checks: the New parents screen promises they never leave this phone, backups included.
        "postpartum_checks",
        // Kids Profiles: a child's first name and age, plus the parent PIN. Kids.kt tells the parent "Everything stays
        // on this phone", and the privacy policy says Kids Profiles collect nothing about the child beyond what the
        // adult enters on their own phone. Both are only true if these never go into a backup the server holds.
        "kids_profiles", "kids_pin_hash", "kids_pin_salt",
    )

    /**
     * Cycle, pregnancy and loss records in the main settings: period days and starts, flow, symptoms, signs and ovulation
     * tests, the prediction, headaches tied to the cycle, the due date, her goal (trying to conceive, pregnant) and
     * conditions. Left out whenever the server could open the backup (see [cycleLeftOut]).
     */
    val CYCLE_MAIN_KEYS = setOf(
        "cycle_length", "period_length", "last_period", "period_starts", "period_days", "period_new_starts", "predictions_paused",
        "flow_date", "flow_today", "symptoms_today", "symptom_date", "symptom_history", "cycle_prediction_json", "lh_positive_days",
        "cycle_signs", "headache_log", "mm_headsup_date", "period_notice", "pregnancy_due", "cycle_regularity", "cycle_conditions",
        "cycle_goal",
    )

    /** Cycle, pregnancy and loss files: mood and pregnancy tests, pregnancy tools, birth control and period products,
     *  fertility choices, a pregnancy loss, and a partner's shared cycle code. */
    // symptom_scores is the daily severity log people keep for PCOS, endometriosis and PMDD, and headache_tracker
    // records headaches against real period starts — both are cycle records in everything but name, and the privacy
    // policy already lists "daily symptom-severity ratings" as cycle data. They belong behind the second key with the
    // rest, not in the part an escrowed recovery code can open. (headache_log was already in CYCLE_MAIN_KEYS; the
    // richer headache_tracker file had been left out.)
    val CYCLE_FILES = setOf("cycle_log", "preg_tools", "women_care", "fertility_prefs", "loss_prefs", "her_cycle",
        "symptom_scores", "headache_tracker")

    /**
     * True when cycle, pregnancy and loss records must stay out of the backup: she let HolySteps keep a sealed copy of her
     * recovery code (Recovery escrow), so the backup is no longer opened by her alone.
     */
    fun cycleLeftOut(ctx: Context): Boolean = runCatching { Recovery.escrowOn(ctx) }.getOrDefault(false)

    /**
     * The Cycle tab's "where your data lives" line, matching exactly what [snapshot] does: [cloudOn] the HolySteps backup
     * is running, [escrow] HolySteps keeps a sealed copy of the recovery code. Title to body.
     */
    fun cyclePrivacyLine(cloudOn: Boolean, escrow: Boolean): Pair<String, String> {
        val what = "Your period dates, flow, symptoms, signs, headaches and pregnancy details are kept on this phone."
        // Own backup: Android's backup and phone transfer carry only the backup file, which is sealed with the code.
        val android = "Android's backup carries them only inside your locked backup file."
        return when {
            escrow && cloudOn -> "On this phone and in a separately locked backup" to "$what Because HolySteps keeps a sealed copy of your recovery code, your backup puts them in a separate part locked with a second key. That key is made on this phone and kept only here and in your Google account's Block Store. HolySteps never gets it, so HolySteps can't open them, even with your recovery code. On a new phone they come back only if that key comes over with your Google account. $android"
            escrow -> "On this phone only" to "$what HolySteps doesn't upload them. Because HolySteps keeps a sealed copy of your recovery code, a backup file you save puts them in a separate part locked with a second key that stays on this phone and in your Google account's Block Store. HolySteps never gets that key."
            cloudOn -> "On this phone and in your encrypted backup" to "$what Your backup file includes them, locked on this phone with your recovery code, so HolySteps can't read them. HolySteps doesn't upload them. $android"
            else -> "On this phone only" to "$what HolySteps doesn't upload them. A backup file you save yourself includes them, locked with your recovery code."
        }
    }

    private const val CYCLE_TAG = "cycleTag"

    /** The cycle records for the separately sealed section: [CYCLE_MAIN_KEYS] from the main settings and [shared] files. */
    internal fun cycleSection(main: Preferences, shared: JSONObject): JSONObject {
        val m = JSONObject()
        for ((k, v) in main.asMap()) if (k.name in CYCLE_MAIN_KEYS) typed(v)?.let { m.put(k.name, it) }
        return JSONObject().put("main", m).put("shared", shared)
    }

    /** What leaves the phone: the snapshot without the local-only fingerprint of the cycle section. */
    internal fun forUpload(snapshot: JSONObject): JSONObject = JSONObject(snapshot.toString()).apply { remove(CYCLE_TAG) }

    /**
     * [snapshot] with its separately sealed cycle section opened back into "main" and "shared" when [key] opens it, so
     * restore() treats it like any backup that has the cycle records. Unchanged when there's no section or no key.
     */
    internal fun withCycleSection(snapshot: JSONObject, key: ByteArray?): JSONObject {
        val sealed = snapshot.optString("cycleSealed").takeIf { it.isNotBlank() } ?: return snapshot
        val section = key?.let { CycleBackupKey.open(it, sealed) } ?: return snapshot
        val out = JSONObject(snapshot.toString())
        val main = out.optJSONObject("main") ?: JSONObject().also { out.put("main", it) }
        section.optJSONObject("main")?.let { m -> for (k in m.keys()) if (k in CYCLE_MAIN_KEYS) main.put(k, m.get(k)) }
        val shared = out.optJSONObject("shared") ?: JSONObject().also { out.put("shared", it) }
        section.optJSONObject("shared")?.let { s -> for (k in s.keys()) if (k in CYCLE_FILES) shared.put(k, s.get(k)) }
        out.remove("cycleSealed"); out.remove("cycleLeftOut")
        return out
    }

    /** The main settings not to back up: this phone's own, plus the cycle records when [leaveCycleOut]. */
    internal fun skipKeys(leaveCycleOut: Boolean): Set<String> = if (leaveCycleOut) DEVICE_KEYS + CYCLE_MAIN_KEYS else DEVICE_KEYS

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
        // Scripture Duel challenges this phone made or played (author and player tokens), so a restore keeps them.
        DuelChallengeStore.FILE,
        // My Faith Family: the tree, its invite tokens and the slot secret (TREE-CONTRACT §3.12). Left out of HolySteps Link.
        FaithFamily.FILE,
        // Sealed-group and safety-circle keys, this phone's key pair, author tokens and the Prayer Wall praying list
        // (subpoena-free, 1.4.392): only ever in the encrypted backup.
        SealedKeys.FILE,
        // The person's own logs and the choices they made, so a restore brings everything back. Values sealed with this
        // phone's key ("hse1:") go in opened (see snapshot) and are sealed again on their next save.
        "blood_pressure", "headache_tracker", "temp_log", "men_care", "women_care", "fertility_prefs", "loss_prefs", "her_cycle",
        "rhythms", "sermon_reflection", "spirit_stress", "engagement", "listen_planner", "declaration_planner", "breath_advisor", "breath_haptics", AppTelemetry.SHARE_PREFS,
        "cycle_lock", "training_voice", "voice_pace", "form_coach", "home_shortcuts", "right_now", "first_week",
        "habit_circle_help", "live_rooms", "sermon_takes", LeagueConsent.PREFS,
        // Your own sermon comments and reading notes from before 1.4.392, kept on the phone (LegacyArchive).
        LegacyArchive.PREFS,
        // Walking-streak badges and step pledges earned before patent design-around P2 (kept for good).
        LegacyStreakBadges.PREFS,
        // The Today card's ticks and streak (done flags per day; never which verse, tip or thought).
        TodayStore.FILE,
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

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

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
        PlanRecord.ensure(ctx, force = true)   // the plan-recovery record for this code (never blocks)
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
            PlanRecord.ensure(ctx, force = true)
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

    /**
     * The switch "Back up automatically to this phone and my cloud" (OWN-BACKUP-CONTRACT §3). On: makes a recovery
     * code if there's none yet (kept on this phone and in Block Store), then backs up now and every hour. Off: stops
     * backing up by itself; the code, the backup file and "Back up now" stay.
     */
    suspend fun setAutomatic(ctx: Context, on: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        if (on && TeenMode.isTeen) return@withContext Result.failure(IllegalStateException("Backup isn't part of Teen Mode."))
        if (!on) {
            prefs(app).edit().putBoolean(K_CLOUD, false).apply()
            runCatching { WorkManager.getInstance(app).cancelUniqueWork(WORK) }
            refresh(app)
            return@withContext Result.success(Unit)
        }
        val code = recoveryCode(app) ?: Vault.newRecoveryCode().let { Vault.normalizeRecoveryCode(it) ?: it }
        val wrapped = Vault.wrap(code) ?: return@withContext Result.failure(IllegalStateException("This phone couldn't store the code securely."))
        prefs(app).edit().putString(K_CODE, wrapped).putBoolean(K_CLOUD, true).remove(K_ERROR).remove(K_HASH).apply()
        runCatching { BlockStoreBackup.save(app, code) }
        PlanRecord.ensure(app, force = true)
        schedule(app)
        refresh(app)
        work.launch { runCatching { backUpNow(app) } }
        Result.success(Unit)
    }

    /**
     * Every hour while backup is on (UPDATE: a phone that had an older schedule moves to this one). No network needed:
     * the backup is written on this phone and to the person's own folder.
     */
    fun schedule(ctx: Context) {
        runCatching {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<BackupWorker>(EVERY_MINUTES, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                    .build())
        }
    }

    // ── Backing up ──────────────────────────────────────────────────────────

    /**
     * Backs up now, to this phone's backup file and the person's chosen folder (OwnBackup), never to HolySteps' server.
     * [force] false (the hourly and background runs): nothing is written when nothing changed since the last backup,
     * which still counts as backed up. Two backups never run at once: a second one waits for the first (up to
     * [LOCK_WAIT_MS]).
     */
    private fun privateKey(owner: String, code: String) = "private_v1_" + owner + "_" + AccountRules.codeFingerprint(code)
    fun privateOn(ctx: Context, owner: String): Boolean {
        val code = recoveryCode(ctx) ?: return false
        return cloudOn(ctx) && Account.ownsCode(ctx, code) && prefs(ctx).getBoolean(privateKey(owner, code), false)
    }
    fun setPrivate(ctx: Context, owner: String, enabled: Boolean): Boolean {
        val code = recoveryCode(ctx) ?: return false
        if (Account.status.value.username != owner || !Account.ownsCode(ctx, code)) return false
        prefs(ctx).edit().putBoolean(privateKey(owner, code), enabled).remove(K_HASH).apply()
        return true
    }

    suspend fun backUpNow(ctx: Context, force: Boolean = true, firstOwner: String? = null): Result<Unit> {
        // Teen Mode: no backup at all, not even the person's own (TEEN-CONTRACT §3.2; owner decision Dec 11 2026).
        if (TeenMode.isTeen) return Result.failure(IllegalStateException("Backup isn't part of Teen Mode."))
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
                    if (!force && hash == p0.getString(K_HASH, null) && now - p0.getLong(K_LAST, 0L) < 24 * 3_600_000L &&
                        OwnBackup.privateFile(ctx).isFile) return@runCatching hash
                    val k = Vault.backupKeys(code)
                    val plain = forUpload(snap).toString().toByteArray(Charsets.UTF_8)
                    val file = OwnBackupFile.make(k, plain, now / 1000)
                    OwnBackup.save(ctx, k, file)
                    // The account-scoped copy is ciphertext only. This is what lets a password login on a new
                    // browser/phone restore from day one; QR remains an optional bridge, not a required setup step.
                    val account = Account.status.value
                    if (account.signedIn && account.username != null) {
                        check((firstOwner == null || (account.username == firstOwner && cloudOn(ctx))) &&
                            Account.ownsCode(ctx, code) && if (privateOn(ctx, account.username)) {
                                Vault.uploadAccountPhoneVault(file, account.username, firstOwner != null)
                            } else {
                                val p = ctx.applicationContext.holyDataStore.data.first()
                                Vault.syncBasics(k, account.username, p[PrefKeys.USER_NAME].orEmpty(),
                                    p[PrefKeys.STEP_GOAL], p[PrefKeys.BIBLE_DAY], p[PrefKeys.BIBLE_TRANSLATION],
                                    p[PrefKeys.CONTENT_MODE])
                            }) {
                            "Saved on this phone. Account sync is pending. Check your connection and sign-in."
                        }
                    }
                    hash
                }
                val p = prefs(ctx).edit()
                if (result.isSuccess) { p.putLong(K_LAST, now).putString(K_HASH, result.getOrNull()).remove(K_ERROR); PlanRecord.ensure(ctx) }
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

    /** The person's own records that stay out of backups but belong in "Download my data" (never the Kids PIN). */
    private val EXPORT_EXTRA_KEYS = setOf("postpartum_checks", "kids_profiles")

    /**
     * Everything to back up, as JSON. [forExport]: for "Download my data" (MyDataExport), built on the phone and never
     * sent anywhere by HolySteps: the cycle records stay in, Freedom is included, and so are the person's own records
     * that a backup leaves out.
     */
    suspend fun snapshot(ctx: Context, forExport: Boolean = false): JSONObject {
        val app = ctx.applicationContext
        val root = JSONObject().put("v", FORMAT).put("createdAt", System.currentTimeMillis()).put("app", com.holysteps.app.BuildConfig.VERSION_NAME)
        val main = app.holyDataStore.data.first()
        // Cycle, pregnancy and loss records leave the main backup whenever our server holds a copy of the code that opens
        // it; they go in a section sealed with a key HolySteps never gets (CycleBackupKey), or nowhere if there's no key.
        val leaveCycleOut = !forExport && cycleLeftOut(app)
        if (leaveCycleOut) root.put("cycleLeftOut", true)
        root.put("main", encode(main, if (forExport) skipKeys(false) - EXPORT_EXTRA_KEYS else skipKeys(leaveCycleOut)))
        val cycleShared = JSONObject()
        // Signed with the account's key when this phone holds one, so the steps count in groups again after a restore
        // (GroupSteps). Without it they come back for the person's own history only.
        StepTrust.sign(app, GroupSteps.backupPayload(main[PrefKeys.STEP_HISTORY] ?: "", main[PrefKeys.UNCOUNTED_STEPS] ?: ""))?.let { root.put("stepsSig", it) }
        root.put("baby", encode(BabyStore.raw(app), emptySet()))
        val shared = JSONObject()
        for (name in SHARED_FILES) {
            // Values sealed with this phone's Keystore key ("hse1:") can't be opened on another phone, so they go into
            // the backup (itself locked with the recovery code) opened, and are sealed again on their next save.
            val all = app.sealedPrefs(name).all.mapValues { (_, v) -> if (v is String && v.startsWith("hse1:")) LocalCrypto.openString(v) ?: "" else v }
            if (all.isNotEmpty()) (if (leaveCycleOut && name in CYCLE_FILES) cycleShared else shared).put(name, encodeMap(all))
        }
        root.put("shared", shared)
        if (leaveCycleOut) {
            val section = cycleSection(main, cycleShared)
            CycleBackupKey.forSealing(app)?.let { key ->
                root.put("cycleSealed", CycleBackupKey.seal(key, section))
                root.put(CYCLE_TAG, CycleBackupKey.tag(key, section))   // for "nothing changed" only; never uploaded (forUpload)
            }
        }
        if (forExport || prefs(ctx).getBoolean(K_FREEDOM, false)) {
            FreedomStore.init(app)
            root.put("freedom", FreedomStore.readNow(app).toJson())
        }
        val walks = JSONObject(); var total = 0
        File(app.filesDir, "walks").listFiles()?.filter { it.isFile && (it.name.endsWith(".rt") || it.name.endsWith(".pr")) }
            ?.sortedByDescending { it.lastModified() }?.forEach { f ->
                if (total + f.length() <= MAX_WALK_BYTES) runCatching { LocalCrypto.open(f.readBytes()) }.getOrNull()?.let { plain -> total += f.length().toInt(); walks.put(f.name, android.util.Base64.encodeToString(plain, android.util.Base64.NO_WRAP)) }
            }
        root.put("walks", walks)
        // Map privacy: the private zones and each walk's stored random trim, so a restored phone shares walks the same way.
        MapPrivacyStore.backupText(app)?.let { root.put("mapPrivacy", it) }
        return root
    }

    // ── Backup files ────────────────────────────────────────────────────────
    // The same backup as one file the person keeps wherever they like (Drive, email, a computer) and restores from
    // without our server: HolySteps-backup.hsb (OwnBackupFile), sealed with the same recovery code.

    private val OLD_FILE_MAGIC = "HOLYSTEPS-BACKUP-1\n".toByteArray(Charsets.US_ASCII)   // files saved before own backup
    private const val FILE_MAX_BYTES = 64 * 1024 * 1024

    /** The backup file's name, the same on Android and iPhone. */
    fun fileName(): String = OwnBackupFile.NAME

    /** Writes a backup file to [uri] (from the system's "save file" picker), locked with [code]. */
    suspend fun exportFile(ctx: Context, uri: android.net.Uri, code: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val k = Vault.backupKeys(code)
            val plain = forUpload(snapshot(ctx)).toString().toByteArray(Charsets.UTF_8)
            val bytes = OwnBackupFile.make(k, plain, System.currentTimeMillis() / 1000)
            val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Couldn't open that file to write.")
            out.use { it.write(bytes) }
            Unit
        }
    }

    /** Opens a backup file chosen with the system's file picker (doesn't change anything on the phone yet). */
    suspend fun readFile(ctx: Context, uri: android.net.Uri, code: String): Fetched = withContext(Dispatchers.IO) {
        val bytes = runCatching { ctx.contentResolver.openInputStream(uri)?.use { readCapped(it) } }.getOrNull()
            ?: return@withContext Fetched.Failed("That file couldn't be read.")
        openFileBytes(bytes, code)
    }

    /** Opens a backup file on this phone (the one Android's restore brought over). */
    suspend fun readFile(file: File, code: String): Fetched = withContext(Dispatchers.IO) {
        val bytes = runCatching { file.inputStream().use { readCapped(it) } }.getOrNull() ?: return@withContext Fetched.Failed("That file couldn't be read.")
        openFileBytes(bytes, code)
    }

    private fun readCapped(inp: java.io.InputStream): ByteArray {
        val buf = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        while (true) {
            val n = inp.read(chunk); if (n < 0) break
            buf.write(chunk, 0, n)
            if (buf.size() > FILE_MAX_BYTES) error("too big")
        }
        return buf.toByteArray()
    }

    /** A `.hsb` file from either phone, or a backup file saved by an older version. Pure apart from the key work. */
    internal fun openFileBytes(bytes: ByteArray, code: String): Fetched {
        val k = Vault.backupKeys(code)
        val plain: ByteArray = if (OwnBackupFile.parse(bytes) != null) {
            when (val o = OwnBackupFile.open(k, bytes)) {
                is OwnBackupFile.Opened.Ok -> o.json
                else -> return Fetched.Failed("That backup file couldn't be opened with this code.")
            }
        } else if (bytes.size > OLD_FILE_MAGIC.size && bytes.copyOfRange(0, OLD_FILE_MAGIC.size).contentEquals(OLD_FILE_MAGIC)) {
            Vault.open(k.key, bytes.copyOfRange(OLD_FILE_MAGIC.size, bytes.size), "holysteps-backup-file-v1")?.let { Vault.gunzip(it) }
                ?: return Fetched.Failed("That backup file couldn't be opened with this code.")
        } else return Fetched.Failed("That isn't a HolySteps backup file.")
        return parsePlain(plain)
    }

    /** The opened JSON, checked: an Android backup this version can read. */
    internal fun parsePlain(plain: ByteArray): Fetched {
        val json = runCatching { JSONObject(String(plain, Charsets.UTF_8)) }.getOrNull() ?: return Fetched.Failed("That backup file is damaged.")
        if (json.optInt("v") > FORMAT) return Fetched.Failed("That backup was made by a newer HolySteps. Update the app and try again.")
        if (!json.has("main") && json.has("defaults")) return Fetched.Failed(FROM_IPHONE)
        // The web app's file is merged into this phone (nothing replaced): restore() sees "webMerge".
        if (WebBackupMerge.isWeb(json)) return Fetched.Ok(JSONObject().put("webMerge", json), json.optLong("createdAt"))
        return Fetched.Ok(json, json.optLong("createdAt"))
    }

    /** An iPhone backup opens here (same file, same code: the code is checked), but its contents are laid out for iPhone. */
    const val FROM_IPHONE = "This backup is from an iPhone. Restore it on an iPhone."

    // ── Restoring ───────────────────────────────────────────────────────────

    sealed interface Fetched {
        data class Ok(val snapshot: JSONObject, val createdAt: Long) : Fetched
        data class Failed(val message: String) : Fetched
    }

    /** Downloads and opens the backup for [code] (doesn't change anything on the phone yet). */
    suspend fun fetch(code: String, accountOwner: String? = null): Fetched = withContext(Dispatchers.IO) {
        if (accountOwner != null) {
            val phone = Vault.request("GET", "/account/phone-vault", emptyMap(), maxBytes = 64 * 1024 * 1024, owner = accountOwner)
            if (phone.ok) return@withContext openFileBytes(phone.body, code)
            if (phone.code != 404) return@withContext Fetched.Failed(phone.error())
        }
        val k = Vault.backupKeys(code)
        val r = Vault.request("GET", "/backup/${k.lookup}", mapOf("X-Backup-Auth" to k.secret))
        if (r.code == 404 || (accountOwner != null && r.code == 410)) return@withContext Fetched.Failed("No backup found for that recovery code. Check it and try again.")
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
    suspend fun restore(ctx: Context, fetched: JSONObject, code: String, keepBackingUp: Boolean = true) = withContext(Dispatchers.IO) {
        val app = ctx.applicationContext
        fetched.optJSONObject("webMerge")?.takeUnless { fetched.has("main") }?.let { web ->
            app.holyDataStore.edit { p ->
                val cur = WebBackupMerge.Store(p[PrefKeys.USER_NAME] ?: "", p[PrefKeys.STEP_GOAL], p[PrefKeys.PRAYER_REQUESTS] ?: "", p[PrefKeys.JOURNAL_ENTRIES] ?: "",
                    p[PrefKeys.STEP_HISTORY] ?: "")
                val r = WebBackupMerge.merge(cur, web, System.currentTimeMillis()).store
                if (r.name.isNotBlank()) p[PrefKeys.USER_NAME] = r.name
                r.stepGoal?.let { p[PrefKeys.STEP_GOAL] = it }
                p[PrefKeys.PRAYER_REQUESTS] = r.prayers
                p[PrefKeys.JOURNAL_ENTRIES] = r.journal
                p[PrefKeys.STEP_HISTORY] = r.steps
            }
            return@withContext
        }
        // The separately sealed cycle section opens with the key from this phone or Block Store (CycleBackupKey).
        val snapshot = if (fetched.has("cycleSealed")) withCycleSection(fetched, CycleBackupKey.find(app)) else fetched
        // A backup without the cycle records (or whose cycle section can't be opened here) doesn't wipe the ones on this phone.
        val keepNames = skipKeys(snapshot.optBoolean("cycleLeftOut", false))
        app.holyDataStore.edit { p ->
            val keep = p.asMap().filterKeys { it.name in keepNames }
            p.clear()
            decodeInto(p, snapshot.optJSONObject("main"), keepNames)
            keep.forEach { (k, v) -> @Suppress("UNCHECKED_CAST") p[k as Preferences.Key<Any>] = v }
            // The steps that came with the backup are held back from groups until its signature has been checked
            // against this account's key (AppViewModel.settleRestoredSteps): a backup put together by hand has none.
            val history = p[PrefKeys.STEP_HISTORY] ?: ""
            val today = todayString()
            val running = if ((p[PrefKeys.LAST_STEP_DATE] ?: "") == today) p[PrefKeys.TODAY_STEPS] ?: 0 else 0
            // They are this account's to prove: whoever is signed in now (a sign-in just before the restore included).
            runCatching { com.holysteps.app.data.relay.LocalIdentity.id(app) }.getOrNull()?.let { p[PrefKeys.STEPS_OWNER] = it }
            p[PrefKeys.RESTORED_STEPS] = JSONObject().put("h", history).put("u", p[PrefKeys.UNCOUNTED_STEPS] ?: "").put("sig", snapshot.optString("stepsSig")).toString()
            p[PrefKeys.UNCOUNTED_STEPS] = serializeStepHistory(GroupSteps.disown(parseStepHistory(history).let { h -> h + (today to maxOf(h[today] ?: 0, running)) },
                parseStepLedger(p[PrefKeys.BG_STEP_LEDGER] ?: "")))
        }
        fetched.optJSONObject("webMerge")?.let { Account.mergeWebVault(app, it) }
        BabyStore.restoreRaw(app) { p -> decodeInto(p, snapshot.optJSONObject("baby"), emptySet()) }
        // A backup from before patent design-around P2 has no badge note: take it again from the restored data.
        if (snapshot.optJSONObject("shared")?.has(LegacyStreakBadges.PREFS) != true) runCatching { LegacyStreakBadges.forgetAfterOlderRestore(app) }
        snapshot.optJSONObject("shared")?.let { shared ->
            for (name in SHARED_FILES) {
                val obj = shared.optJSONObject(name) ?: continue
                val e = app.sealedPrefs(name).edit().clear()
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
                runCatching { LocalCrypto.writeBytes(File(dir, name), LocalCrypto.open(android.util.Base64.decode(walks.optString(name), android.util.Base64.NO_WRAP))) }
            }
        }
        snapshot.optString("mapPrivacy").takeIf { it.isNotBlank() }?.let { runCatching { MapPrivacyStore.restoreText(app, it) } }
        // Keep backing up to the same place, now from this phone.
        if (keepBackingUp) {
            val old = recoveryCode(app)
            if (old != null && old != code) Recovery.rotate(app, old, code)
            Vault.wrap(code)?.let { prefs(app).edit().putString(K_CODE, it).putBoolean(K_CLOUD, true).putLong(K_LAST, snapshot.optLong("createdAt")).remove(K_ERROR).apply() }
            runCatching { BlockStoreBackup.save(app, code) }
            schedule(app)
        }
        refresh(app)
        OwnBackup.restoreOfferSeen(app)   // a backup file Android brought over is now restored: not offered again
        PlanRecord.ensure(app, force = true)   // this code's plan-recovery record, from this phone's account now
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
