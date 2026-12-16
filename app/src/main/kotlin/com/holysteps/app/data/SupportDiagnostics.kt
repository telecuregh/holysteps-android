package com.holysteps.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Help & support's diagnostic summary (owner, Dec 15). HolySteps never sends it: "Email support" opens the person's
 * own email app with it filled in, fully visible and editable, and "Copy diagnostic summary" puts it on the clipboard
 * for a chat app. It holds only technical facts: versions, device model, language, plan type and dates, whether the
 * store purchase checked out, the Play order id (GPA.…), Teen/Kids on or off, backup on or off and its date, the
 * encryption and tamper checks, the last error codes (codes only), and whether the server answers.
 * Never journal, cycle, prayers, names, places or anything the person typed.
 */
object SupportDiagnostics {
    data class Facts(
        val appVersion: String, val build: Int, val android: String, val model: String, val language: String,
        val plans: List<Pair<String, Long>>,          // plan key → end (ms)
        val storeVerified: Boolean, val orderId: String?,
        val teen: Boolean, val kids: Boolean,
        val backupOn: Boolean, val lastBackup: Long,
        val encryptionOk: Boolean, val integrity: String,
        val errors: List<Pair<String, Long>>,
        val serverReachable: Boolean?,
    )

    private val ORDER = Regex("^GPA\\.[0-9-]{4,40}(\\.\\.[0-9]{1,4})?$")

    private fun day(ms: Long): String = if (ms <= 0L) "never" else
        java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
    private fun time(ms: Long): String =
        java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDateTime().withNano(0).toString() + "Z"

    /** Pure (tested): the summary text. */
    fun summary(f: Facts): String = buildString {
        appendLine("HolySteps diagnostic summary (no personal content)")
        appendLine("App: ${f.appVersion} (build ${f.build})")
        appendLine("Android: ${f.android} · Device: ${f.model.take(40)} · Language: ${f.language.take(12)}")
        val running = f.plans.filter { it.second > 0L }
        appendLine("Plan: " + if (running.isEmpty()) "free" else running.joinToString(", ") { "${it.first} until ${day(it.second)}" })
        appendLine("Store verified: ${if (f.storeVerified) "yes" else "no"}" + (f.orderId?.takeIf { ORDER.matches(it) }?.let { " · Play order: $it" } ?: ""))
        appendLine("Teen Mode: ${if (f.teen) "on" else "off"} · Kids profile: ${if (f.kids) "on" else "off"}")
        appendLine("Backup: ${if (f.backupOn) "on" else "off"} · Last backup: ${day(f.lastBackup)}")
        appendLine("Encryption: ${if (f.encryptionOk) "OK" else "failed"} · Integrity check: ${f.integrity}")
        appendLine("Server: ${when (f.serverReachable) { true -> "reachable"; false -> "not reachable"; null -> "not checked" }}")
        appendLine("Recent error codes:" + if (f.errors.isEmpty()) " none" else "")
        f.errors.takeLast(ErrorLog.MAX).forEach { (c, t) -> ErrorLog.clean(c)?.let { appendLine("  ${time(t)} $it") } }
    }.trimEnd()

    /** The facts from this phone (reachability is checked with a GET of v2/config, which sends nothing about anyone). */
    suspend fun collect(ctx: Context): Facts {
        val app = ctx.applicationContext
        val acct = LocalAccount.read(app)
        val now = PlanClock.now()
        val plans = Plan.entries.map { it.key to acct.end(it) }.filter { it.second > now }
        val ent = app.sealedPrefs("hs_entitlements")
        val confirmed = runCatching { org.json.JSONObject(ent.getString("confirmed", "{}") ?: "{}").length() > 0 }.getOrDefault(false)
        val encryptionOk = runCatching { String(LocalCrypto.open(LocalCrypto.seal("ok".toByteArray()))) == "ok" }.getOrDefault(false)
        val reach = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.withTimeoutOrNull(8_000L) { runCatching { com.holysteps.app.data.net.Net.get("v2/config").code in 200..499 }.getOrDefault(false) }
        }
        val backup = OwnBackup.privateFile(app)
        val version = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: com.holysteps.app.BuildConfig.VERSION_NAME
        return Facts(
            appVersion = version, build = com.holysteps.app.BuildConfig.VERSION_CODE, android = Build.VERSION.RELEASE ?: "?",
            model = Build.MODEL ?: "?", language = java.util.Locale.getDefault().toLanguageTag(),
            plans = plans, storeVerified = confirmed, orderId = EntStore.orderId(app),
            teen = TeenMode.isTeen, kids = KidsMode.active,
            backupOn = backup.exists(), lastBackup = if (backup.exists()) backup.lastModified() else 0L,
            encryptionOk = encryptionOk,
            integrity = when { AppIntegrity.tampered -> "failed"; AppConfig.blocked -> "update required"; else -> "OK" },
            errors = ErrorLog.read(app), serverReachable = reach,
        )
    }

    fun emailIntent(summary: String): Intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(SupportLinks.ADDRESS))
        .putExtra(Intent.EXTRA_SUBJECT, com.holysteps.app.i18n.tr(SupportLinks.EMAIL_SUBJECT))
        .putExtra(Intent.EXTRA_TEXT, "\n\n—\n$summary")

    const val COPY = "Copy diagnostic summary"
    const val COPY_SUB = "For a chat app. Only technical details, nothing you wrote. You can read it before you paste it."
    const val COPIED = "Copied. Paste it in your message to support."
    const val EMAIL_SUB = "Opens your email app with a technical summary you can read and change. HolySteps sends nothing itself."
}
