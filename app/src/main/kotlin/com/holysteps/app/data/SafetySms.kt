package com.holysteps.app.data

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.holysteps.app.R
import com.holysteps.app.data.relay.RelayPrefs
import org.json.JSONArray
import org.json.JSONObject

/**
 * Walk Safety texts (local-only decision 6): an SOS or a missed safe-walk timer is texted from the person's own phone
 * number to the contacts they chose, through their own messaging app. HolySteps never sees or delivers those texts.
 * The contacts (name and number) are kept only on this phone, sealed.
 */
object SafetySms {
    private const val FILE = "holysteps_safety_sms"
    private const val NOTIFY_ID = 4992

    const val EXPLAIN = "Walk Safety sends text messages from your phone number to the people you choose. HolySteps doesn't see or deliver them. Standard messaging rates apply. Texts can be delayed or fail, so Walk Safety is not an emergency service."
    const val CIRCLE_NOTE = "{0} may text you during walks. Alerts may arrive late."

    data class Contact(val name: String, val number: String)

    private fun p(ctx: Context) = RelayPrefs.of(ctx, FILE)

    fun contacts(ctx: Context): List<Contact> = runCatching {
        val a = JSONArray(p(ctx).getString("contacts", "[]"))
        (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let { o -> Contact(o.optString("name"), o.optString("number")) } }
    }.getOrDefault(emptyList())

    /** Saves up to 5 contacts; numbers are cleaned (digits and a leading +). Returns false for a number that isn't one. */
    fun setContacts(ctx: Context, list: List<Contact>): Boolean {
        val clean = list.map { it.copy(number = SafetyLogic.cleanEmergencyNumber(it.number) ?: return false, name = it.name.trim().take(40)) }.take(5)
        p(ctx).edit().putString("contacts", JSONArray(clean.map { JSONObject().put("name", it.name).put("number", it.number) }).toString()).apply()
        return true
    }

    /** Pure: the messaging-app intent to [numbers] with [body] (tested). */
    fun smsUri(numbers: List<String>): Uri = Uri.parse("smsto:" + numbers.joinToString(";") { Uri.encode(it) })

    fun intent(ctx: Context, body: String): Intent =
        Intent(Intent.ACTION_SENDTO, smsUri(contacts(ctx).map { it.number })).putExtra("sms_body", body).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Opens the messaging app with the text ready for the person's contacts (they tap Send). */
    fun open(ctx: Context, body: String): Boolean = runCatching { ctx.startActivity(intent(ctx, body)) }.isSuccess

    /** The walker's phone, when the safe-walk timer ran out and nobody answered: a tap opens the text to the contacts. */
    fun notifyOverdue(ctx: Context, body: String) {
        if (TeenMode.isTeen) return
        runCatching {
            SafetyNotifier.createChannels(ctx)
            val pi = PendingIntent.getActivity(ctx, NOTIFY_ID, intent(ctx, body), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(ctx, SafetyNotifier.CH_URGENT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(com.holysteps.app.i18n.tr("Your safe-walk timer ran out"))
                .setContentText(com.holysteps.app.i18n.tr("Tap to text your contacts where you are, or open HolySteps to say you're OK."))
                .setPriority(NotificationCompat.PRIORITY_HIGH).setContentIntent(pi).setAutoCancel(true).build()
            TeenNotify.post(ctx, NOTIFY_ID, n, TeenProfile.NoteKind.REMINDER)
        }
    }
}
