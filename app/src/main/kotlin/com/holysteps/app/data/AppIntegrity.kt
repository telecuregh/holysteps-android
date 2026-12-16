package com.holysteps.app.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import java.io.File
import java.security.MessageDigest

/**
 * Is this the real HolySteps? A copy that was unpacked, changed and re-signed (to unlock plans without paying)
 * carries a different signing certificate; a running hooking tool (Frida, Xposed/LSPosed) shows up in the
 * process's own memory map. Either way the app keeps working, but only its free parts: plans, license
 * redemption and paid content stay locked, and a note says where to get the real app.
 *
 * This is one layer. What really protects paid features is on the server: plans live on the account in
 * Firestore (only the server and valid license redemptions can set them), the AI coach checks the plan on the
 * server, and paid narration is only served to accounts with a plan.
 */
object AppIntegrity {
    /** True once a check found this copy modified (release builds only). */
    @Volatile var tampered: Boolean = false; private set
    @Volatile var reason: String = ""; private set

    fun check(ctx: Context) {
        if (com.holysteps.app.BuildConfig.DEBUG) return
        val why = ownershipProblem() ?: signatureProblem(ctx) ?: installerProblem(ctx) ?: hookProblem() ?: debugProblem(ctx)
        if (why != null) { tampered = true; reason = why }
    }

    /** The certificates this build may be signed with (set at build time); none listed = not checked. */
    private fun allowed(): Set<String> = listOf(com.holysteps.app.BuildConfig.SIGNING_SHA256, com.holysteps.app.BuildConfig.PLAY_SIGNING_SHA256)
        .flatMap { it.split(",") }.map { it.trim().uppercase().replace(":", "") }.filter { it.length == 64 }.toSet()

    /** The proprietor this build belongs to. A repackaged copy that strips or renames this is caught here, even if the
     *  attacker patched out the signature check. */
    private fun ownershipProblem(): String? {
        val owner = com.holysteps.app.BuildConfig.OWNER.trim()
        val tag = com.holysteps.app.BuildConfig.OWNER_TAG.trim()
        // Must be the real proprietor and tag. Kept as a direct comparison (not just a hash) so R8 can't fold it away,
        // and the signed APK means these constants can't be edited without breaking the signature.
        if (owner != "Samuel Amoah Danquah" || tag != "SAD-HS") return "owner"
        return null
    }

    private fun signatureProblem(ctx: Context): String? {
        val allow = allowed()
        // Google Play re-signs apps with its own key; until that key's fingerprint is set, the Play build isn't checked.
        if (allow.isEmpty() || (WebPayments.viaPlay && com.holysteps.app.BuildConfig.PLAY_SIGNING_SHA256.isBlank())) return null
        val certs = try { signingCerts(ctx) } catch (_: Exception) { return null }
        if (certs.isEmpty()) return null
        val md = MessageDigest.getInstance("SHA-256")
        val hashes = certs.map { md.digest(it).joinToString("") { b -> "%02X".format(b) } }
        return if (hashes.any { it in allow }) null else "signature"
    }

    /** SHA-256 of this app's signing certificates, lowercase hex (v2/config blocked_builds "cert"). */
    fun certHashes(ctx: Context): List<String> = runCatching {
        val md = MessageDigest.getInstance("SHA-256")
        signingCerts(ctx).map { md.digest(it).joinToString("") { b -> "%02x".format(b) } }
    }.getOrDefault(emptyList())

    @Suppress("DEPRECATION")
    private fun signingCerts(ctx: Context): List<ByteArray> {
        val pm = ctx.packageManager
        return if (Build.VERSION.SDK_INT >= 28) {
            val info = pm.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo ?: return emptyList()
            (if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory)?.map { it.toByteArray() } ?: emptyList()
        } else {
            pm.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNATURES).signatures?.map { it.toByteArray() } ?: emptyList()
        }
    }

    /**
     * Anti-piracy: the Google Play build must have been installed by Google Play (or updated by it). A copy pulled
     * off a phone and re-hosted on a pirate store is installed by something else, which this catches. The website and
     * Galaxy builds are meant to be side-loaded or come from the Galaxy Store, so they are not checked here.
     */
    private fun installerProblem(ctx: Context): String? {
        if (!WebPayments.viaPlay) return null
        val installer = try {
            if (Build.VERSION.SDK_INT >= 30) ctx.packageManager.getInstallSourceInfo(ctx.packageName).installingPackageName
            else @Suppress("DEPRECATION") ctx.packageManager.getInstallerPackageName(ctx.packageName)
        } catch (_: Exception) { return null }   // can't tell: don't punish
        // A real Play install records com.android.vending (or ...feedback). A null installer can happen in a few
        // legitimate early-install cases, so it is NOT punished — the signature check already catches re-signed pirate
        // copies. Only a different, known installer package (another store having re-hosted the app) is flagged.
        if (installer.isNullOrBlank()) return null
        return if (installer == "com.android.vending" || installer == "com.google.android.feedback") null else "installer"
    }

    private val HOOK_MARKERS = listOf("frida", "gum-js-loop", "gmain", "xposed", "lspd", "lsposed", "substrate", "edxp")

    private fun hookProblem(): String? = try {
        val maps = File("/proc/self/maps").bufferedReader().use { it.readText() }.lowercase()
        if (HOOK_MARKERS.any { it in maps && (it != "gmain" || "frida" in maps) }) "hook" else null
    } catch (_: Exception) { null }

    private fun debugProblem(ctx: Context): String? {
        val debuggable = ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return if (debuggable || Debug.isDebuggerConnected()) "debug" else null
    }

    const val MESSAGE = "This copy of HolySteps has been changed, so paid features are switched off. " +
        "Get the real app from Google Play, the Galaxy Store or holysteps.org."
}
