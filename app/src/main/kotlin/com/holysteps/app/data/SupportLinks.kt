package com.holysteps.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Getting help, in Profile → Help: the help center on holysteps.org and an email to the support address the website
 * and the legal text use ([LegalText.CONTACT_EMAIL]). There is no phone line and no hotline: nothing here says "call".
 */
object SupportLinks {
    const val ADDRESS = LegalText.CONTACT_EMAIL
    const val HELP_CENTER_URL = "https://holysteps.org/support"

    const val HELP_CENTER = "Help center"
    const val HELP_CENTER_SUB = "Answers to common questions, on holysteps.org"
    const val EMAIL = "Email support"
    const val EMAIL_SUB = "Opens your email app, addressed to support@holysteps.org"
    const val EMAIL_SUBJECT = "HolySteps help"
    /** Under "Share with support": a report can't be answered, so this says how to get an answer. */
    const val REPORT_SUB = "Reports have no name or contact on them. Want an answer? Email support@holysteps.org with the report's reference."
    const val NO_MAIL_APP = "No email app on this phone. Write to support@holysteps.org from any device."

    /** The line put under the message, so support knows the version: app version, Android version and phone model only. */
    fun deviceLine(appVersion: String, androidRelease: String, model: String): String =
        "HolySteps $appVersion · Android $androidRelease · $model"

    /** Opens the mail app with the support address and subject filled in (ACTION_SENDTO: only email apps answer it). */
    fun emailIntent(ctx: Context): Intent {
        val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
        return Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(ADDRESS))
            .putExtra(Intent.EXTRA_SUBJECT, com.holysteps.app.i18n.tr(EMAIL_SUBJECT))
            .putExtra(Intent.EXTRA_TEXT, "\n\n—\n" + deviceLine(version, Build.VERSION.RELEASE ?: "?", Build.MODEL ?: "?"))
    }
}
