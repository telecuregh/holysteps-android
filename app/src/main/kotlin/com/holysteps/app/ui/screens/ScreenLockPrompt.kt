package com.holysteps.app.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Asks for the phone's own screen lock (fingerprint, face, PIN, pattern or password) and calls [onSuccess] only when it
 * is confirmed. Unlike the Cycle lock, a phone with no secure screen lock never succeeds: callers offer this only when
 * [CycleLock.deviceSecure] is true. Android 11+: BiometricPrompt with BIOMETRIC_WEAK | DEVICE_CREDENTIAL; Android 10:
 * BiometricPrompt with the device credential allowed; older: the system's confirm-credential screen.
 * [onFail] gets the system's own message (already in the phone's language), or "" when there is none.
 */
@Composable
internal fun rememberScreenLockPrompt(title: String, subtitle: String, onSuccess: () -> Unit, onFail: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val success by rememberUpdatedState(onSuccess)
    val fail by rememberUpdatedState(onFail)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) success() else fail("")
    }
    val t = com.holysteps.app.i18n.tr(title)
    val sub = com.holysteps.app.i18n.tr(subtitle)
    return remember(context, t, sub) {
        {
            if (!CycleLock.deviceSecure(context)) {
                fail("")   // no screen lock to prove anything with
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val builder = BiometricPrompt.Builder(context).setTitle(t).setSubtitle(sub)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                } else {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                runCatching {
                    builder.build().authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { success() }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            // Closing the prompt isn't an error worth a message.
                            fail(if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED || errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED) "" else errString.toString())
                        }
                    })
                }.onFailure { fail("") }
            } else {
                val km = context.getSystemService(KeyguardManager::class.java)
                @Suppress("DEPRECATION")
                val intent = km?.createConfirmDeviceCredentialIntent(t, sub)
                if (intent != null) runCatching { launcher.launch(intent) }.onFailure { fail("") } else fail("")
            }
        }
    }
}
