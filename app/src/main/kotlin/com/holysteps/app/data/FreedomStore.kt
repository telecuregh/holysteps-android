package com.holysteps.app.data

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.util.Calendar
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Where Freedom keeps its data: one file in app-private storage, encrypted with
 * AES-256-GCM under a key that lives in the Android Keystore and never leaves the
 * phone. The file itself is never synced to Firestore and, like all HolySteps data, is excluded
 * from backups (see data_extraction_rules.xml). The only things that go out are the few numbers the person
 * chooses to share with an accountability partner (see PartnerSync). If the phone can't encrypt it,
 * nothing is written at all rather than storing it in the clear.
 */
object FreedomStore {
    private const val DIR = "freedom"
    private const val FILE = "vault.bin"
    private const val KEY_ALIAS = "holysteps_freedom_v1"
    private const val FORMAT_V1: Byte = 1

    private val _state = MutableStateFlow(FreedomState())
    val state: StateFlow<FreedomState> = _state.asStateFlow()

    /** True once the saved state has been read; screens wait for it before editing. */
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** True if the phone couldn't encrypt the data, so changes aren't being saved. */
    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Mutex()
    private val started = AtomicBoolean(false)
    @Volatile private var app: Context? = null

    fun init(context: Context) {
        val ctx = context.applicationContext
        app = ctx
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            val loaded = read(ctx)
            _state.value = loaded
            _ready.value = true
            syncSystem(ctx, null, loaded)
        }
    }

    /** Applies [change] and saves the result, encrypted, in the background. */
    fun update(change: (FreedomState) -> FreedomState) {
        if (!_ready.value) return
        var before: FreedomState? = null
        val after = _state.updateAndGet { s -> before = s; change(s) }
        val ctx = app ?: return
        scope.launch { writeLock.withLock { write(ctx, _state.value) } }
        syncSystem(ctx, before, after)
    }

    /**
     * Like [update], but [change] also returns a result decided against the LATEST saved state, in the same atomic
     * step as the change. Use it to hand out a reward exactly once: a screen's own copy of the state can be stale
     * (a quick double-tap runs the click handler twice before the screen redraws), the stored state cannot.
     * Returns null if the saved state has not loaded yet.
     */
    fun <T> updateReturning(change: (FreedomState) -> Pair<FreedomState, T>): T? {
        if (!_ready.value) return null
        var result: T? = null
        var before: FreedomState? = null
        val after = _state.updateAndGet { s ->
            before = s
            val (next, r) = change(s)
            result = r          // overwritten on every retry, so the value that was actually applied is the one kept
            next
        }
        val ctx = app ?: return result
        scope.launch { writeLock.withLock { write(ctx, _state.value) } }
        syncSystem(ctx, before, after)
        return result
    }

    /** Deletes every trace of Freedom from the phone, including the key. */
    fun erase() {
        val ctx = app ?: return
        val before = _state.value
        com.holysteps.app.blocker.SiteBlocker.stop(ctx)
        _state.value = FreedomState()
        scope.launch {
            writeLock.withLock {
                File(ctx.filesDir, DIR).deleteRecursively()
                runCatching { keyStore().deleteEntry(KEY_ALIAS) }
            }
        }
        syncSystem(ctx, before, FreedomState())
    }

    /** Restoring an encrypted backup: saves [s] now, sealed with this phone's own Keystore key, and makes it current. */
    internal suspend fun restore(context: Context, s: FreedomState) {
        val ctx = context.applicationContext
        app = ctx
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { writeLock.withLock { write(ctx, s) } }
        _state.value = s
        _ready.value = true
        started.set(true)
    }

    /** For background work (the evening reminder) in a process where the UI never loaded it. */
    fun readNow(context: Context): FreedomState = if (_ready.value) _state.value else read(context.applicationContext)

    // ── Encrypted file ────────────────────────────────────────────────────────

    private fun read(ctx: Context): FreedomState {
        val file = File(File(ctx.filesDir, DIR), FILE)
        if (!file.exists()) return FreedomState()
        // The Keystore can take several seconds to wake right after boot. Giving up early would start someone's
        // history over, so wait through that window before treating the file as unreadable.
        for (wait in longArrayOf(0L, 400L, 1_200L, 3_000L)) {
            if (wait > 0) Thread.sleep(wait)
            val parsed = runCatching { parseFreedomState(String(open(file.readBytes()), Charsets.UTF_8)) }.getOrNull()
            if (parsed != null) return parsed
        }
        // Never silently destroy someone's history: set the unreadable copy aside and start fresh.
        runCatching { file.renameTo(File(file.parentFile, "vault.unreadable-${System.currentTimeMillis()}")) }
        return FreedomState()
    }

    private fun write(ctx: Context, s: FreedomState) {
        val sealed = runCatching { seal(s.toJson().toByteArray(Charsets.UTF_8)) }.getOrElse {
            _saveFailed.value = true
            return
        }
        _saveFailed.value = false
        val dir = File(ctx.filesDir, DIR).apply { mkdirs() }
        val target = File(dir, FILE)
        val tmp = File(dir, "$FILE.tmp")
        FileOutputStream(tmp).use { out -> out.write(sealed); out.fd.sync() }
        if (!tmp.renameTo(target)) {
            target.writeBytes(sealed)
            tmp.delete()
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun key(): SecretKey {
        (keyStore().getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    /** [format][iv length][iv][ciphertext + GCM tag]. */
    private fun seal(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        return byteArrayOf(FORMAT_V1, iv.size.toByte()) + iv + cipher.doFinal(plain)
    }

    private fun open(sealed: ByteArray): ByteArray {
        require(sealed.size > 2 && sealed[0] == FORMAT_V1)
        val ivLen = sealed[1].toInt()
        require(ivLen in 12..16 && sealed.size > 2 + ivLen)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 2, ivLen))
        return cipher.doFinal(sealed, 2 + ivLen, sealed.size - 2 - ivLen)
    }

    // ── What lives outside the app: the icon shortcut and the evening reminder ──

    private fun syncSystem(ctx: Context, before: FreedomState?, after: FreedomState) {
        if (before == null || before.isSetUp != after.isSetUp) FreedomShortcut.set(ctx, after.isSetUp)
        if (before == null || before.isSetUp != after.isSetUp || before.reminderHour != after.reminderHour) {
            FreedomReminder.schedule(ctx, if (after.isSetUp) after.reminderHour else -1)
        }
    }
}

/** Long-press the HolySteps icon → "Need help now", once Freedom is set up. */
object FreedomShortcut {
    private const val ID = "freedom_help"

    fun set(ctx: Context, on: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
        val sm = ctx.getSystemService(ShortcutManager::class.java) ?: return
        runCatching {
            if (on) {
                val intent = Intent(ctx, MainActivity::class.java)
                    .setAction(Intent.ACTION_VIEW)
                    .putExtra("open_route", "freedom_urge")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                val shortcut = ShortcutInfo.Builder(ctx, ID)
                    .setShortLabel("Need help now")
                    .setLongLabel("I need help now")
                    .setIcon(Icon.createWithResource(ctx, R.drawable.ic_shortcut_freedom))
                    .setIntent(intent)
                    .build()
                sm.addDynamicShortcuts(listOf(shortcut))
            } else {
                sm.removeDynamicShortcuts(listOf(ID))
            }
        }
    }
}

/** The optional evening check-in reminder. Its words never say what it's about. */
object FreedomReminder {
    private const val WORK_NAME = "holysteps_freedom_checkin"
    const val NOTIFICATION_ID = 1002

    fun schedule(ctx: Context, hour: Int) {
        // Older versions used WorkManager; retire any pending job so the prompt never fires twice.
        runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(WORK_NAME) }
        if (hour !in 0..23) {
            DailyAlarm.cancel(ctx, DailyAlarm.ACTION_FREEDOM)
            return
        }
        DailyAlarm.schedule(ctx, DailyAlarm.ACTION_FREEDOM, hour, 0)
    }

    fun post(ctx: Context) {
        ReminderChannels.createAll(ctx)
        val canPost = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!canPost) return
        val intent = Intent(ctx, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra("open_route", "freedom")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(ctx, 2002, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, ReminderChannels.FREEDOM)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Your evening check-in"))
            .setContentText(com.holysteps.app.i18n.tr("How did today go? It takes ten seconds."))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }
}

/** Kept so a job queued by an older version still runs cleanly after an update; new schedules use the alarm. */
class FreedomReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        runFreedomCheckInReminder(applicationContext)
        return Result.success()
    }
}
