package com.holysteps.app.live

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import kotlin.math.abs

/** "Live now" and "time to start" alerts for live rooms, written on the phone from the push's fields. */
object LiveNotifier {
    const val CHANNEL_ID = "live_rooms"
    private val ID_RE = Regex("^[A-Za-z0-9_-]{6,64}$")

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Live rooms"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When someone in your group starts a live room, and when it's time to start one you scheduled"
                }
            )
        }
    }

    /** The screen to open for a room (MainActivity only accepts routes in this exact shape). */
    fun route(type: LiveGroupType, gid: String, rid: String, sealed: Boolean = false) =
        "live_room?ct=${if (sealed) "sg-" else ""}${type.code}&cid=$gid&rid=$rid"

    private fun clip(s: String?, max: Int) = (s ?: "").replace(Regex("[\\u0000-\\u001f\\u007f]"), " ").trim().take(max)

    fun show(ctx: Context, d: Map<String, String>) {
        val kind = d["kind"]
        if (kind != "LIVE" && kind != "REMIND") return
        // A sealed group's room (gt "sg"): its kind is known only on the phones (the server may add lgt for a moved group).
        val sealed = d["gt"] == "sg"
        val gid = d["gid"].orEmpty()
        val type = (if (sealed) LiveGroupType.fromCode(d["lgt"])
            ?: LiveGroupType.fromKind(com.holysteps.app.data.SealedKeys.str(ctx, "kind:$gid")) else LiveGroupType.fromCode(d["gt"])) ?: return
        val rid = d["rid"].orEmpty()
        if (!ID_RE.matches(gid) || !ID_RE.matches(rid)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (kind == "LIVE" && !LivePrefs.alertsOn(ctx, type, gid)) return
        val cur = LiveRoomManager.ui.value
        if (cur.inRoom && cur.rid == rid) return
        createChannel(ctx)
        val roomTitle = clip(d["roomTitle"], 80).ifBlank { "Live room" }
        val group = clip(d["groupName"], 60).ifBlank { "your group" }
        val host = clip(d["hostName"], 40).ifBlank { "Someone" }
        val walk = d["roomKind"] == "walk"
        val title = if (kind == "LIVE") "🔴 Live now in $group" else "⏰ Time to start “$roomTitle”"
        val body = if (kind == "LIVE") {
            if (walk) "$host started a walk together: “$roomTitle”. Tap to join." else "$host started “$roomTitle”. Tap to join."
        } else "Your live room in $group is scheduled for now. Tap to go live."
        val id = 6000 + abs(rid.hashCode() % 900)
        val open = PendingIntent.getActivity(
            ctx, id,
            com.holysteps.app.data.RouteSeal.put(ctx, Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW), route(type, gid, rid, sealed))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title))
            .setContentText(com.holysteps.app.i18n.tr(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            // Rooms can be about private things (a recovery group, say): on the lock screen, only "a live room started".
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(ctx, CHANNEL_ID).setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(com.holysteps.app.i18n.tr(if (kind == "LIVE") "A live room started" else "Time to start your live room")).build()
            )
            .setTimeoutAfter(if (kind == "LIVE") 3 * 3600_000L else 2 * 3600_000L)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, id, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }

    /** Clears a room's alert once the person has opened it. */
    fun clear(ctx: Context, rid: String) {
        runCatching { NotificationManagerCompat.from(ctx).cancel(6000 + abs(rid.hashCode() % 900)) }
    }
}
