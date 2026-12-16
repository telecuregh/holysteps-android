package com.holysteps.app.blocker

import com.holysteps.app.data.sealedPrefs
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.holysteps.app.BuildConfig
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.data.FreedomStore
import com.holysteps.app.data.PartnerSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** What the site filter is doing right now, for the screen. */
enum class FilterStatus {
    /** Not available in this build (the Google Play build leaves it out). */
    UNAVAILABLE,
    /** The person hasn't turned it on. */
    OFF,
    /** On and filtering. */
    RUNNING,
    /** The person turned it on but Android stopped it (permission taken away, another VPN, or the app was killed). */
    STOPPED
}

/** Starting, stopping and watching over the site filter ([DnsVpnService]). */
object SiteBlocker {
    private const val TAG = "SiteBlock"
    private const val CHANNEL = "site_blocking"
    private const val NOTIFICATION_ID = 2102
    private const val WORK = "site_block_watchdog"
    private const val PREFS = "site_block_watch"
    private const val DAY_MS = 86_400_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val available: Boolean get() = BuildConfig.SITE_BLOCKING

    /** The system's one-time "allow this VPN" screen, or null if it was already allowed. Run it before turning the filter on. */
    fun consentIntent(ctx: Context): Intent? = if (!available) null else runCatching { VpnService.prepare(ctx) }.getOrNull()

    fun start(ctx: Context): Boolean {
        if (!available) return false
        return try {
            ctx.applicationContext.startService(Intent(ctx.applicationContext, DnsVpnService::class.java)); true
        } catch (e: Exception) {   // a background start refused by Android
            Log.w(TAG, "could not start", e); false
        }
    }

    fun stop(ctx: Context) {
        if (!available) return
        runCatching {
            ctx.applicationContext.startService(Intent(ctx.applicationContext, DnsVpnService::class.java).setAction(DnsVpnService.ACTION_STOP))
        }
        cancelWatchdog(ctx)
    }

    fun status(s: BlockSettings, running: Boolean): FilterStatus = when {
        !available -> FilterStatus.UNAVAILABLE
        !s.enabled -> FilterStatus.OFF
        running && !s.revoked -> FilterStatus.RUNNING
        else -> FilterStatus.STOPPED
    }

    /** True if the phone's Private DNS is set to one named provider, which can route around the filter. */
    fun privateDnsStrict(ctx: Context): Boolean = runCatching {
        Settings.Global.getString(ctx.contentResolver, "private_dns_mode") == "hostname"
    }.getOrDefault(false)

    // ── Turning it on and off ────────────────────────────────────────────────

    /** Call after the person has allowed the VPN (or it was already allowed): turns the filter on and starts it. */
    fun turnOn(ctx: Context) {
        FreedomStore.update { s -> s.copy(block = s.block.copy(enabled = true, revoked = false, revokedMs = 0)) }
        start(ctx)
        scheduleWatchdog(ctx)
    }

    /** The settings now say the filter is off (a confirmed change, or erasing Freedom): stop it and its watchdog. */
    fun turnedOff(ctx: Context) = stop(ctx)

    // ── When protection stops without the person asking ─────────────────────

    /** The system stopped the filter while it was meant to be on: remember it, tell the person, and tell the partner. */
    fun protectionLost(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch {
            FreedomStore.init(app)
            if (withTimeoutOrNull(10_000) { FreedomStore.ready.first { it } } != true) return@launch
            val s = FreedomStore.state.value.block
            if (!s.enabled || s.revoked) return@launch
            FreedomStore.update { it.copy(block = it.block.markRevoked(System.currentTimeMillis())) }
            notify(app, "Site blocking was switched off", "Tap to turn it back on.")
            PartnerSync.protectionSwitchedOff()
        }
    }

    // ── The watchdog ─────────────────────────────────────────────────────────

    fun scheduleWatchdog(ctx: Context) {
        if (!available) return
        WorkManager.getInstance(ctx.applicationContext).enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<BlockWatchdogWorker>(15, TimeUnit.MINUTES).build()
        )
    }

    fun cancelWatchdog(ctx: Context) {
        runCatching { WorkManager.getInstance(ctx.applicationContext).cancelUniqueWork(WORK) }
    }

    /** After a reboot or an app update: bring the filter back if it was on. */
    suspend fun onBoot(ctx: Context) {
        if (!available) return
        val s = FreedomStore.readNow(ctx).block
        if (!s.enabled) { cancelWatchdog(ctx); return }
        scheduleWatchdog(ctx)
        if (!s.revoked && consentIntent(ctx) == null) start(ctx)
    }

    /** One check: restart the filter if it died, and say so if it can't be restarted or Private DNS may bypass it. */
    internal suspend fun check(ctx: Context) {
        if (!available) return
        FreedomStore.init(ctx)
        if (withTimeoutOrNull(10_000) { FreedomStore.ready.first { it } } != true) return
        val s = FreedomStore.state.value.block
        val prefs = ctx.sealedPrefs(PREFS)
        if (!s.enabled) { cancelWatchdog(ctx); prefs.edit().clear().apply(); return }
        val now = System.currentTimeMillis()
        if (!DnsVpnService.running.value && !s.revoked) {
            if (consentIntent(ctx) == null) start(ctx)
            // Give the service a moment, then see whether it came up.
            kotlinx.coroutines.delay(3_000)
        }
        if (DnsVpnService.running.value) {
            prefs.edit().putInt("misses", 0).apply()
            if (privateDnsStrict(ctx) && now - prefs.getLong("dnsNoticeMs", 0) > DAY_MS) {
                prefs.edit().putLong("dnsNoticeMs", now).apply()
                notify(ctx, "Private DNS can skip site blocking", "Set Private DNS to Off or Automatic in your phone's network settings. Tap for details.")
            }
            return
        }
        // Not running and couldn't be brought back.
        val misses = prefs.getInt("misses", 0) + 1
        prefs.edit().putInt("misses", misses).apply()
        if (!s.revoked && now - prefs.getLong("downNoticeMs", 0) > DAY_MS) {
            prefs.edit().putLong("downNoticeMs", now).apply()
            notify(ctx, "Site blocking stopped", "Tap to turn it back on.")
        }
        // Down for three checks in a row (about half an hour) and not already reported as revoked: tell the partner once.
        if (misses == 3 && !s.revoked) {
            FreedomStore.update { it.copy(block = it.block.markRevoked(now)) }
            PartnerSync.protectionSwitchedOff()
        }
    }

    private fun notify(ctx: Context, title: String, text: String) {
        val canPost = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!canPost) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, com.holysteps.app.i18n.tr("Site blocking"), NotificationManager.IMPORTANCE_DEFAULT)
                        .apply { description = "Tells you if site blocking stops working"; lockscreenVisibility = android.app.Notification.VISIBILITY_SECRET }
                )
            }
        }
        val intent = Intent(ctx, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra("open_route", "freedom_block")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(ctx, 2103, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title))
            .setContentText(com.holysteps.app.i18n.tr(text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(text)))
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }
}

/** Every 15 minutes while the filter is on: restart it if it died, and say so if it can't be restarted. */
class BlockWatchdogWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        SiteBlocker.check(applicationContext)
        Result.success()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("SiteBlock", "watchdog failed", e)
        Result.retry()
    }
}
