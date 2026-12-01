package com.holysteps.app.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

/**
 * Optional privacy for the Cycle tab: it asks for the phone's own fingerprint, face or screen lock before it opens,
 * hides itself from screenshots and the recent-apps picture, and the home-screen icon can be swapped for a plain
 * "Notes" icon. Free for everyone. HolySteps never stores a PIN of its own: the phone's lock does the work.
 */
object CycleLock {
    private const val PREFS = "cycle_lock"
    /** How long the Cycle screens stay open after the person leaves them (another tab, or HolySteps in the background). */
    private const val RELOCK_MS = 2 * 60_000L
    @Volatile private var unlockedAt = 0L

    fun enabled(ctx: Context): Boolean = runCatching { ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on", false) }.getOrDefault(false)
    fun setEnabled(ctx: Context, on: Boolean) {
        runCatching { ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on", on).apply() }
        if (!on) unlockedAt = 0L
    }
    fun isUnlocked(): Boolean = unlockedAt != 0L && SystemClock.elapsedRealtime() - unlockedAt < RELOCK_MS
    fun markUnlocked() { unlockedAt = SystemClock.elapsedRealtime() }
    /** Called when a locked screen is left: the grace period starts now, not when the lock was opened. */
    fun markLeft() { if (unlockedAt != 0L) unlockedAt = SystemClock.elapsedRealtime() }

    fun deviceSecure(ctx: Context): Boolean = runCatching { ctx.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true }.getOrDefault(false)

    private const val DEFAULT_ALIAS = "com.holysteps.app.DefaultLauncher"
    private const val DISCREET_ALIAS = "com.holysteps.app.DiscreetLauncher"

    fun discreetIcon(ctx: Context): Boolean = runCatching {
        ctx.packageManager.getComponentEnabledSetting(ComponentName(ctx.packageName, DISCREET_ALIAS)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)

    /** Swaps the home-screen icon. The launcher can take a few seconds to show it. */
    fun setDiscreetIcon(ctx: Context, on: Boolean) {
        val pm = ctx.packageManager
        fun set(name: String, enabled: Boolean) = pm.setComponentEnabledSetting(
            ComponentName(ctx.packageName, name),
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        // The long-press "Need help now" shortcut belongs to the launcher entry being switched off, so Android drops it:
        // note whether it was there and publish it again against the new entry.
        val hadHelp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1 && runCatching {
            ctx.getSystemService(android.content.pm.ShortcutManager::class.java)?.dynamicShortcuts?.any { it.id == "freedom_help" } == true
        }.getOrDefault(false)
        runCatching {
            // Turn the new one on before the old one off, so the app is never without a launcher icon.
            if (on) { set(DISCREET_ALIAS, true); set(DEFAULT_ALIAS, false) } else { set(DEFAULT_ALIAS, true); set(DISCREET_ALIAS, false) }
        }
        if (hadHelp) runCatching { com.holysteps.app.data.FreedomShortcut.set(ctx, true) }
    }
}

private tailrec fun Context.activityOf(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activityOf()
    else -> null
}

/** Shows the phone's lock prompt. Returns the function that shows it. */
@Composable
private fun rememberCycleAuth(onSuccess: () -> Unit, onFail: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val success by rememberUpdatedState(onSuccess)
    val fail by rememberUpdatedState(onFail)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) success() else fail("")
    }
    return remember(context) {
        {
            if (!CycleLock.deviceSecure(context)) {
                success()   // no screen lock on the phone, so there is nothing to ask for
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val builder = BiometricPrompt.Builder(context).setTitle("Unlock your cycle").setSubtitle("Use your phone's screen lock")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                } else {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                runCatching {
                    builder.build().authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { success() }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { fail(errString.toString()) }
                    })
                }.onFailure { fail("") }
            } else {
                val km = context.getSystemService(KeyguardManager::class.java)
                @Suppress("DEPRECATION")
                val intent = km?.createConfirmDeviceCredentialIntent("Unlock your cycle", "Use your phone's screen lock")
                if (intent != null) runCatching { launcher.launch(intent) }.onFailure { fail("") } else success()
            }
        }
    }
}

/** Wraps the Cycle tab: when the lock is on it shows a lock screen until the person unlocks, and hides the screen from screenshots. */
@Composable
fun CycleLockGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val locked = remember { CycleLock.enabled(context) }
    var open by remember { mutableStateOf(!locked || CycleLock.isUnlocked()) }
    if (locked) {
        val activity = context.activityOf()
        DisposableEffect(activity) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        }
    }
    // Leaving HolySteps starts the grace period; coming back after it shows the lock again.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, locked) {
        val obs = LifecycleEventObserver { _, e ->
            if (!locked) return@LifecycleEventObserver
            if (e == Lifecycle.Event.ON_STOP && open) CycleLock.markLeft()
            if (e == Lifecycle.Event.ON_START && open && !CycleLock.isUnlocked()) open = false
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); if (locked && open) CycleLock.markLeft() }
    }
    if (open) { content(); return }
    var error by remember { mutableStateOf("") }
    val auth = rememberCycleAuth(onSuccess = { CycleLock.markUnlocked(); open = true }, onFail = { error = it })
    LaunchedEffect(Unit) { auth() }
    Column(
        Modifier.fillMaxSize().background(BgDark).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("🔒", fontSize = 44.sp)
        Spacer(Modifier.height(12.dp))
        Text("Your cycle is locked", color = TextPrimary, fontSize = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text("Use your fingerprint, face or screen lock to open it.", color = TextMuted, fontSize = 14.sp)
        if (error.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(error, color = TextMuted, fontSize = 12.sp) }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = { auth() }) { Text("Unlock", fontSize = 14.sp) }
    }
}
