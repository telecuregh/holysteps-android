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
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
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
    private suspend fun policy() = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(VERSION_URL).openConnection() as HttpURLConnection
            c.connectTimeout = 6000
            c.readTimeout = 6000
            c.useCaches = false
            try {
                c.inputStream.bufferedReader().use { JSONObject(it.readText()).getJSONObject("android") }
            } finally { c.disconnect() }
        }.getOrNull()
    }

    /** Call from onCreate (the result launcher has to be registered before the screen starts). */
    fun attach(activity: ComponentActivity) {
        if (BuildConfig.STORE != "play") return
        val manager = runCatching { AppUpdateManagerFactory.create(activity) }.getOrNull() ?: return
        val feedback = PlayUpdateFeedback()
        val restart = PlayRestartPrompt()
        fun reportFailure() {
            if (activity.isDestroyed || activity.isFinishing || !feedback.failure()) return
            restart.failed()
            val message = "Google Play couldn't finish the update. Keep HolySteps installed and try again in Google Play."
            AppUpdater.playUpdateFailed(message)
            if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                android.widget.Toast.makeText(activity, tr(message), android.widget.Toast.LENGTH_LONG).show()
            }
        }
        val launcher = activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            when (it.resultCode) {
                com.google.android.play.core.install.model.ActivityResult.RESULT_IN_APP_UPDATE_FAILED -> reportFailure()
                android.app.Activity.RESULT_CANCELED -> feedback.cancel()
                else -> Unit
            }
        }
        var gate: android.app.AlertDialog? = null
        var checking: Job? = null
        var generation = 0
        fun releaseGate() {
            gate?.dismiss()
            gate = null
        }
        fun requireUpdate() {
            if (gate != null || activity.isFinishing) return
            val dialog = android.app.AlertDialog.Builder(activity, android.R.style.Theme_Material_NoActionBar)
                .setTitle(tr("Please update HolySteps"))
                .setMessage(tr("Update HolySteps in Google Play to continue. Your saved data stays on this phone."))
                .setCancelable(false)
                .setPositiveButton(tr("Update now"), null)
                .create()
            dialog.show()
            gate = dialog
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val uri = android.net.Uri.parse("https://play.google.com/store/apps/details?id=" + activity.packageName)
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
                runCatching { activity.startActivity(intent.setPackage("com.android.vending")) }
                    .recoverCatching { activity.startActivity(intent.setPackage(null)) }
                    .onFailure { releaseGate() }
            }
        }
        var offered = false
        var restartDialog: android.app.AlertDialog? = null

        fun askRestart() {
            if (activity.isFinishing || activity.isDestroyed ||
                !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || !restart.show()) return
            restartDialog = android.app.AlertDialog.Builder(activity)
                .setTitle(tr("Update ready"))
                .setMessage(tr("The new version of HolySteps has downloaded. Restart to finish."))
                .setPositiveButton(tr("Restart")) { _, _ ->
                    restart.installing()
                    feedback.begin()
                    runCatching { manager.completeUpdate().addOnFailureListener { reportFailure() } }
                        .onFailure { reportFailure() }
                }
                .setNegativeButton(tr("Later"), null)
                .setOnDismissListener { restart.dismiss(); restartDialog = null }
                .show()
        }

        fun start(info: AppUpdateInfo, type: Int) {
            feedback.begin()
            val launched = runCatching {
                manager.startUpdateFlowForResult(info, { sender, _, fillIn, mask, values, _, _ ->
                    launcher.launch(IntentSenderRequest.Builder(sender).setFillInIntent(fillIn).setFlags(values, mask).build())
                }, AppUpdateOptions.newBuilder(type).build(), 0)
            }.getOrDefault(false)
            if (!launched) reportFailure()
        }

        fun check() {
            val id = ++generation
            checking?.cancel()
            checking = activity.lifecycleScope.launch {
                val config = policy()
                if (id != generation) return@launch
                if (config == null || config.optString("mode") == "off") releaseGate()
                manager.appUpdateInfo.addOnSuccessListener { info ->
                    if (id != generation || activity.isFinishing) return@addOnSuccessListener
                    val available = info.updateAvailability()
                    // A download already accepted through Play can finish even if the
                    // policy endpoint is temporarily unavailable. Never start a new offer here.
                    if (info.installStatus() == InstallStatus.DOWNLOADED) {
                        releaseGate()
                        askRestart()
                        return@addOnSuccessListener
                    }
                    if (available == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                        releaseGate()
                        start(info, AppUpdateType.IMMEDIATE)
                        return@addOnSuccessListener
                    }
                    if (config == null || config.optString("mode") == "off") return@addOnSuccessListener
                    val target = config.optInt("code")
                    val min = config.optInt("minCode")
                    val blocked = PlayUpdateRule.block(BuildConfig.VERSION_CODE, min, info.availableVersionCode(),
                        available == UpdateAvailability.UPDATE_AVAILABLE)
                    if (!blocked) releaseGate()
                    when {
                        blocked -> requireUpdate()
                        available == UpdateAvailability.UPDATE_AVAILABLE && target == 0 -> {
                            val stale = info.clientVersionStalenessDays() ?: 0
                            if ((info.updatePriority() >= 4 || stale >= REQUIRE_AFTER_DAYS) && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) start(info, AppUpdateType.IMMEDIATE)
                            else if (!offered && (stale >= OFFER_AFTER_DAYS || info.updatePriority() >= 2) && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                                offered = true
                                start(info, AppUpdateType.FLEXIBLE)
                            }
                        }
                        !offered && PlayUpdateRule.block(BuildConfig.VERSION_CODE, target, info.availableVersionCode(),
                            available == UpdateAvailability.UPDATE_AVAILABLE) && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                            offered = true
                            start(info, AppUpdateType.FLEXIBLE)
                        }
                    }
                }.addOnFailureListener { if (id == generation) releaseGate() }
                delay(60_000)
                if (gate != null && id == generation) check()
            }
        }

        val listener = InstallStateUpdatedListener { s ->
            when (s.installStatus()) {
                InstallStatus.DOWNLOADED -> askRestart()
                InstallStatus.FAILED -> reportFailure()
                InstallStatus.CANCELED, InstallStatus.INSTALLED -> {
                    feedback.cancel()
                    restart.failed()
                    restartDialog?.dismiss()
                }
                else -> Unit
            }
        }
        manager.registerListener(listener)
        activity.lifecycle.addObserver(LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) { restart.resume(); check() }
            if (e == Lifecycle.Event.ON_PAUSE) { generation++; checking?.cancel() }
            if (e == Lifecycle.Event.ON_DESTROY) {
                releaseGate()
                restartDialog?.dismiss()
                manager.unregisterListener(listener)
            }
        })
    }
}

/** Only report a failure for a flow started here. Play can send both a result and a status. */
internal class PlayUpdateFeedback {
    private var pending = false
    fun begin() { pending = true }
    fun cancel() { pending = false }
    fun failure(): Boolean {
        if (!pending) return false
        pending = false
        return true
    }
}

internal object PlayUpdateRule {
    fun block(current: Int, minimum: Int, available: Int, eligible: Boolean) =
        eligible && current < minimum && available >= minimum
}

/** One restart prompt per foreground visit. A dismissal must not strand a
 * downloaded update until the user force-closes the app. */
internal class PlayRestartPrompt {
    private var visible = false
    private var deferred = false
    private var completing = false
    fun show(): Boolean {
        if (visible || deferred || completing) return false
        visible = true
        return true
    }
    fun installing() { completing = true }
    fun dismiss() { visible = false; deferred = true }
    fun resume() { deferred = false }
    fun failed() { completing = false; deferred = true }
}
