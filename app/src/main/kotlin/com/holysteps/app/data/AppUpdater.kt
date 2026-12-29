package com.holysteps.app.data

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.holysteps.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(val checkedAtMs: Long) : UpdateStatus
    data class Available(val info: UpdateInfo) : UpdateStatus
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateStatus
    data class Verifying(val info: UpdateInfo) : UpdateStatus
    /** Downloaded and verified; waiting for the user to allow installs from this app. */
    data class NeedsInstallPermission(val info: UpdateInfo, val file: File) : UpdateStatus
    data class ReadyToInstall(val info: UpdateInfo, val file: File) : UpdateStatus
    /** Installed from Google Play: updates must come from Play, not from us. */
    data class ViaPlayStore(val code: Int) : UpdateStatus
    data class Failed(val message: String, val info: UpdateInfo?) : UpdateStatus
}

/**
 * Checks our server for a newer build, downloads it, verifies it, and hands it to Android's
 * installer. Safety rules, in order:
 *  - HTTPS to our own host only, no redirects, size-capped (see [parseUpdateManifest]).
 *  - SHA-256 of the file must match the manifest.
 *  - The APK must be this app (same package, the announced version) and signed by the same key as
 *    the app already installed. Android enforces the signature again at install time; this just
 *    refuses early with a clear message.
 *  - The install itself is always confirmed by the person on Android's own screen.
 */
object AppUpdater {
    private const val PREFS = "hs_update"
    private const val KEY_LAST_CHECK = "lastCheckMs"
    private const val KEY_CACHED = "cachedManifest"
    private const val KEY_DISMISSED = "dismissedCode"
    private const val KEY_NOTIFIED = "notifiedCode"
    private const val CHANNEL_ID = "app_updates"
    private const val NOTIFICATION_ID = 7701
    private const val WORK_NAME = "update_check"
    private const val CHECK_EVERY_MS = 12 * 60 * 60 * 1000L
    private const val EXTRA_SPACE_BYTES = 150L * 1024 * 1024   // room beyond the download for Android to unpack and install

    private lateinit var app: Application
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val _status = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val status: StateFlow<UpdateStatus> = _status.asStateFlow()

    private val _dismissedCode = MutableStateFlow(0)
    /** versionCode whose Home banner the person dismissed (the Profile row still shows it). */
    val dismissedCode: StateFlow<Int> = _dismissedCode.asStateFlow()

    private val prefs get() = app.sealedPrefs(PREFS)
    private val installedCode get() = BuildConfig.VERSION_CODE

    fun init(application: Application) {
        app = application
        _dismissedCode.value = prefs.getInt(KEY_DISMISSED, 0)
        if (!websiteAllowed()) {
            prefs.edit().remove(KEY_CACHED).apply()
            cleanDownloads()
        } else prefs.getString(KEY_CACHED, null)?.let { parseUpdateManifest(it) }?.let { info ->
            if (isUpdateAvailable(info, installedCode)) _status.value = UpdateStatus.Available(info)
            else cleanDownloads()
        }
        // Check in the background too (every few hours, on any network), so a new version shows as a notification
        // even when the app isn't opened.
        runCatching {
            // Every 3 hours (a tiny request), so a new version reaches people the same morning or afternoon it's pushed.
            WorkManager.getInstance(application).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<UpdateCheckWorker>(3, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
        }
    }

    /** Background check: same as [check], and waits for the answer. */
    internal suspend fun checkAndWait() {
        check()
        repeat(60) {
            if (_status.value !is UpdateStatus.Checking) return
            kotlinx.coroutines.delay(500)
        }
    }

    /** One notification per new version: "Update available", tapping it opens the Update screen. */
    private fun notifyUpdate(code: Int, label: String) {
        if (prefs.getInt(KEY_NOTIFIED, 0) >= code) return
        if (!NotificationManagerCompat.from(app).areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) app.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("App updates"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = com.holysteps.app.i18n.tr("When a new version of HolySteps is ready") })
        val open = PendingIntent.getActivity(app, NOTIFICATION_ID,
            Intent(app, com.holysteps.app.MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", "app_update")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Update available"))
            .setContentText(com.holysteps.app.i18n.tr("HolySteps %s is ready. Tap to update.").replace("%s", label))
            .setContentIntent(open).setAutoCancel(true).build()
        try {
            com.holysteps.app.data.TeenNotify.post(app, NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.REMINDER)
            prefs.edit().putInt(KEY_NOTIFIED, code).apply()
        } catch (_: SecurityException) { }
    }

    /** Called on app start: checks at most twice a day, silently. */
    fun checkIfDue() {
        if (System.currentTimeMillis() - prefs.getLong(KEY_LAST_CHECK, 0) >= CHECK_EVERY_MS) check()
    }

    /** The version button / pull-to-check: always asks the server. */
    fun check() {
        val s = _status.value
        if (s is UpdateStatus.Checking || s is UpdateStatus.Downloading || s is UpdateStatus.Verifying) return
        _status.value = UpdateStatus.Checking
        scope.launch {
            try {
                if (!websiteAllowed()) {
                    if (BuildConfig.STORE == "galaxy") {
                        _status.value = UpdateStatus.Idle
                        return@launch
                    }
                    val play = withTimeout(15_000L) { AppUpdateManagerFactory.create(app).appUpdateInfo.await() }
                    val code = play.availableVersionCode()
                    val availability = play.updateAvailability()
                    val now = System.currentTimeMillis()
                    val available = availability == UpdateAvailability.UPDATE_AVAILABLE ||
                        availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                    _status.value = when {
                        eligiblePlayUpdate(installedCode, code, available) -> UpdateStatus.ViaPlayStore(code)
                        availability == UpdateAvailability.UPDATE_NOT_AVAILABLE -> UpdateStatus.UpToDate(now)
                        else -> UpdateStatus.Failed("Google Play couldn't confirm an update. Try again later.", null)
                    }
                    if (_status.value !is UpdateStatus.Failed) prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
                    if (eligiblePlayUpdate(installedCode, code, available)) notifyUpdate(code, "($code)")
                    return@launch
                }
                val body = httpGet(UPDATE_MANIFEST_URL)
                val now = System.currentTimeMillis()
                prefs.edit().putLong(KEY_LAST_CHECK, now).apply()
                val info = parseUpdateManifest(body)
                if (info == null) {
                    _status.value = UpdateStatus.Failed("The update information from the server looked wrong, so nothing was changed.", null)
                } else if (isUpdateAvailable(info, installedCode)) {
                    prefs.edit().putString(KEY_CACHED, body).apply()
                    _status.value = UpdateStatus.Available(info)
                    notifyUpdate(info.versionCode, info.versionName)
                } else {
                    prefs.edit().remove(KEY_CACHED).apply()
                    cleanDownloads()
                    _status.value = UpdateStatus.UpToDate(now)
                }
            } catch (e: Exception) {
                _status.value = UpdateStatus.Failed(if (websiteAllowed()) "Couldn't check for updates. Check your internet connection and try again."
                    else "Google Play couldn't confirm an update. Try again later.", null)
            }
        }
    }

    fun dismissBanner(versionCode: Int) {
        prefs.edit().putInt(KEY_DISMISSED, versionCode).apply()
        _dismissedCode.value = versionCode
    }

    /** Download, verify, then install. Safe to call again after a failure. */
    fun startUpdate() {
        if (!websiteAllowed()) { check(); return }
        val info = when (val s = _status.value) {
            is UpdateStatus.Available -> s.info
            is UpdateStatus.Failed -> s.info
            else -> null
        } ?: return
        if (job?.isActive == true) return
        job = scope.launch {
            try {
                cleanDownloads()
                val dir = File(app.cacheDir, "updates").apply { mkdirs() }
                val target = File(dir, "HolySteps-${info.versionName}.apk")
                // The update is a big file, and Android needs room to unpack and install it too: say so up front instead of
                // failing near the end of a long download with a message about the connection.
                val needed = info.sizeBytes + EXTRA_SPACE_BYTES
                val free = runCatching { android.os.StatFs(dir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
                if (free < needed) {
                    _status.value = UpdateStatus.Failed("There isn't enough free space on your phone for this update (about ${needed / 1_048_576L} MB needed). Free up some space and try again.", info)
                    return@launch
                }
                _status.value = UpdateStatus.Downloading(info, 0f)
                download(info, target)
                _status.value = UpdateStatus.Verifying(info)
                val problem = verifyApk(info, target)
                if (problem != null) {
                    target.delete()
                    _status.value = UpdateStatus.Failed(problem, info)
                    return@launch
                }
                _status.value = UpdateStatus.ReadyToInstall(info, target)
                launchInstall()
            } catch (e: Exception) {
                cleanDownloads()   // a half-finished file is no use and can be hundreds of MB
                _status.value = UpdateStatus.Failed(
                    if (isOutOfSpace(e)) "Your phone ran out of space during the download. Free up some space and try again."
                    else "The download didn't finish. Check your connection and try again.", info)
            }
        }
    }

    /** True when the failure was a full disk (Android reports it as ENOSPC / "No space left on device"). */
    internal fun isOutOfSpace(e: Throwable): Boolean =
        generateSequence<Throwable>(e) { it.cause }.take(5).any { val m = it.message.orEmpty(); m.contains("ENOSPC") || m.contains("No space left", ignoreCase = true) }

    /** Opens Android's installer for the verified file (asking for the install permission first). */
    fun launchInstall() {
        if (!websiteAllowed()) { check(); return }
        val (info, file) = when (val s = _status.value) {
            is UpdateStatus.ReadyToInstall -> s.info to s.file
            is UpdateStatus.NeedsInstallPermission -> s.info to s.file
            else -> return
        }
        if (!file.exists()) { _status.value = UpdateStatus.Failed("The downloaded file is gone. Please try again.", info); return }
        if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
            _status.value = UpdateStatus.NeedsInstallPermission(info, file)
            app.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
            _status.value = UpdateStatus.ReadyToInstall(info, file)
        } catch (e: Exception) {
            _status.value = UpdateStatus.Failed("Android couldn't open the installer. You can download the update from holysteps.org instead.", info)
        }
    }

    /** Back from Android's "allow installs" screen: carry on straight into the installer if it was granted. */
    fun onAppResumed() {
        val s = _status.value
        if (s is UpdateStatus.NeedsInstallPermission &&
            (Build.VERSION.SDK_INT < 26 || app.packageManager.canRequestPackageInstalls())
        ) launchInstall()
    }

    internal fun playUpdateFailed(message: String) {
        if (BuildConfig.STORE == "play") _status.value = UpdateStatus.Failed(message, null)
    }

    internal fun usesWebsiteUpdates() = websiteAllowed()

    fun openPlayStore() {
        val pkg = app.packageName
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
            .setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(market) }.recoverCatching {
            app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            _status.value = UpdateStatus.Failed("Open Google Play and search for HolySteps to try again.", null)
        }
    }

    // ── internals ────────────────────────────────────────────────────────────

    private fun websiteAllowed() = websiteUpdatesAllowed(BuildConfig.STORE, BuildConfig.SELF_UPDATE, installedFromPlayStore())

    private fun installedFromPlayStore(): Boolean = try {
        val installer = if (Build.VERSION.SDK_INT >= 30) app.packageManager.getInstallSourceInfo(app.packageName).installingPackageName
        else @Suppress("DEPRECATION") app.packageManager.getInstallerPackageName(app.packageName)
        installer == "com.android.vending"
    } catch (_: Exception) { false }

    private fun cleanDownloads() { runCatching { File(app.cacheDir, "updates").deleteRecursively() } }

    private fun open(url: String, readMs: Int): HttpURLConnection {
        val u = URL(url)
        require(u.protocol == "https" && u.host == UPDATE_HOST) { "blocked host" }
        return (u.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false   // a redirect could send us to a different host
            connectTimeout = 15_000
            readTimeout = readMs
            requestMethod = "GET"
            setRequestProperty("Accept-Encoding", "identity")
        }
    }

    private fun httpGet(url: String): String {
        val c = open(url, 15_000)
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            val bytes = c.inputStream.use { it.readNBytesCapped(64 * 1024) }
            return String(bytes, Charsets.UTF_8)
        } finally { c.disconnect() }
    }

    private fun java.io.InputStream.readNBytesCapped(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > max) error("response too large")
        }
        return out.toByteArray()
    }

    private fun download(info: UpdateInfo, target: File) {
        val c = open(info.apkUrl, 30_000)
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            val md = MessageDigest.getInstance("SHA-256")
            var done = 0L
            var lastEmit = 0L
            c.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        done += n
                        if (done > info.sizeBytes + 1024) error("larger than announced")
                        val now = System.currentTimeMillis()
                        if (now - lastEmit > 150) {
                            lastEmit = now
                            _status.value = UpdateStatus.Downloading(info, (done.toFloat() / info.sizeBytes).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            val hex = md.digest().joinToString("") { "%02x".format(it) }
            if (done != info.sizeBytes || !hex.equals(info.sha256, ignoreCase = true)) {
                target.delete()
                error("checksum mismatch")
            }
        } finally { c.disconnect() }
    }

    /** Returns a user-facing problem, or null when the file is a genuine update for this app. */
    private fun verifyApk(info: UpdateInfo, file: File): String? {
        val pm = app.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val archive: PackageInfo = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: return "That file isn't a valid app package, so it was not installed."
        if (archive.packageName != app.packageName) return "That file isn't HolySteps, so it was not installed."
        val code = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode.toInt() else @Suppress("DEPRECATION") archive.versionCode
        if (code != info.versionCode) return "The downloaded version doesn't match what the server announced, so it was not installed."
        val theirs = signerDigests(archive)
        val mine = signerDigests(pm.getPackageInfo(app.packageName, flags))
        // If Android cannot read the archive's signer here, it still enforces the signature at install time.
        if (theirs.isNotEmpty() && mine.isNotEmpty() && theirs.intersect(mine).isEmpty())
            return "This update isn't signed by the same key as your installed app, so it was not installed."
        return null
    }

    private fun signerDigests(pi: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val si = pi.signingInfo ?: return emptySet()
            if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        } else @Suppress("DEPRECATION") pi.signatures
        return sigs?.map { sha256Hex(it.toByteArray()) }?.toSet() ?: emptySet()
    }
}

/** Twice a day: asks the server for a newer version; [AppUpdater] posts the notification if there is one. */
class UpdateCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        runCatching { AppUpdater.checkAndWait() }
        return Result.success()
    }
}
