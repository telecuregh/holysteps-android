package com.holysteps.app.data

import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.holysteps.app.BuildConfig
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Updates for the Google Play build, through Play's own in-app update screens (the website build updates itself with
 * [AppUpdater] instead). A new version is offered quietly once it has been out a couple of days and downloads while the
 * person keeps using the app; it becomes required when it has been out for weeks, when Play marks it urgent, or when
 * the server says this version is too old to keep working (holysteps.org/holysteps/api/app-version).
 */
object PlayUpdates {
    private const val OFFER_AFTER_DAYS = 2
    private const val REQUIRE_AFTER_DAYS = 21
    private const val VERSION_URL = "https://$UPDATE_HOST/holysteps/api/app-version"
    private const val PREFS = "play_updates"

    /** Call from onCreate (the result launcher has to be registered before the screen starts). */
    fun attach(activity: ComponentActivity) {
        if (BuildConfig.STORE != "play") return
        val manager = runCatching { AppUpdateManagerFactory.create(activity) }.getOrNull() ?: return
        val launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }
        val prefs = activity.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        var offered = false
        var restartAsked = false

        fun askRestart() {
            if (restartAsked || activity.isFinishing) return
            restartAsked = true
            android.app.AlertDialog.Builder(activity)
                .setTitle(tr("Update ready"))
                .setMessage(tr("The new version of HolySteps has downloaded. Restart to finish."))
                .setPositiveButton(tr("Restart")) { _, _ -> manager.completeUpdate() }
                .setNegativeButton(tr("Later"), null)
                .show()
        }

        fun start(info: AppUpdateInfo, type: Int) {
            runCatching {
                manager.startUpdateFlowForResult(info, { sender, _, fillIn, mask, values, _, _ ->
                    launcher.launch(IntentSenderRequest.Builder(sender).setFillInIntent(fillIn).setFlags(values, mask).build())
                }, AppUpdateOptions.newBuilder(type).build(), 0)
            }
        }

        fun check() {
            manager.appUpdateInfo.addOnSuccessListener { info ->
                val minCode = prefs.getInt("minCode", 0)
                when {
                    info.installStatus() == InstallStatus.DOWNLOADED -> askRestart()
                    // A required update that was left half way: carry on with it.
                    info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> start(info, AppUpdateType.IMMEDIATE)
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE -> {
                        val stale = info.clientVersionStalenessDays() ?: 0
                        val required = info.updatePriority() >= 4 || stale >= REQUIRE_AFTER_DAYS || BuildConfig.VERSION_CODE < minCode
                        if (required && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) start(info, AppUpdateType.IMMEDIATE)
                        else if (!offered && (stale >= OFFER_AFTER_DAYS || info.updatePriority() >= 2) && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                            offered = true   // once per time the app is opened, so "not now" is respected
                            start(info, AppUpdateType.FLEXIBLE)
                        }
                    }
                }
            }
        }

        val listener = InstallStateUpdatedListener { s -> if (s.installStatus() == InstallStatus.DOWNLOADED) askRestart() }
        manager.registerListener(listener)
        activity.lifecycle.addObserver(LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) check()
            if (e == Lifecycle.Event.ON_DESTROY) manager.unregisterListener(listener)
        })
        // The oldest version the server still accepts; kept for the next check if this one has already run.
        activity.lifecycleScope.launch {
            val min = withContext(Dispatchers.IO) {
                runCatching {
                    val c = URL(VERSION_URL).openConnection() as HttpURLConnection
                    c.connectTimeout = 8000; c.readTimeout = 8000
                    try { JSONObject(c.inputStream.bufferedReader().readText()).optJSONObject("android")?.optInt("minCode", 0) ?: 0 }
                    finally { c.disconnect() }
                }.getOrNull()
            } ?: return@launch
            if (min != prefs.getInt("minCode", 0)) { prefs.edit().putInt("minCode", min.coerceIn(0, 1_000_000)).apply(); check() }
        }
    }
}
