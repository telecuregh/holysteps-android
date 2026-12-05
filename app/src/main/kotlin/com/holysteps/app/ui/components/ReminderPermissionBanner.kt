package com.holysteps.app.ui.components

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

/** Whether HolySteps can show notifications at all (the permission, the app switch, and [channelId]'s switch if given). */
fun notificationsAllowed(ctx: Context, channelId: String? = null): Boolean {
    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
    val nm = NotificationManagerCompat.from(ctx)
    if (!nm.areNotificationsEnabled()) return false
    if (channelId != null && Build.VERSION.SDK_INT >= 26) {
        val ch = nm.getNotificationChannel(channelId)
        if (ch != null && ch.importance == android.app.NotificationManager.IMPORTANCE_NONE) return false
    }
    return true
}

fun exactAlarmsAllowed(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < 31 || (ctx.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: true)

/** Opens the phone's notification settings for HolySteps (or one of its channels). */
fun openNotificationSettings(ctx: Context, channelId: String? = null) {
    val i = if (channelId != null && Build.VERSION.SDK_INT >= 26 && NotificationManagerCompat.from(ctx).areNotificationsEnabled())
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
    else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
    runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/**
 * Shown on every screen that sets a reminder, only when something would keep it from arriving: notifications off for
 * HolySteps (permission, app switch or [channelId]'s switch), and, when [needExact], exact alarms not allowed (then
 * Android can deliver a reminder an hour late). Each line has a button that fixes it. Looks again on coming back.
 */
@Composable
fun ReminderPermissionBanner(modifier: Modifier = Modifier.padding(horizontal = 20.dp), channelId: String? = null, needExact: Boolean = false) {
    val ctx = LocalContext.current
    var notifOk by remember { mutableStateOf(notificationsAllowed(ctx, channelId)) }
    var exactOk by remember { mutableStateOf(exactAlarmsAllowed(ctx)) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) { notifOk = notificationsAllowed(ctx, channelId); exactOk = exactAlarmsAllowed(ctx) }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    // Asked once; if Android won't ask again (said no before), the settings page is the only way.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifOk = notificationsAllowed(ctx, channelId)
        if (!granted || !notifOk) openNotificationSettings(ctx, channelId)
    }
    if (notifOk && (exactOk || !needExact)) return
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GoldText.copy(alpha = 0.12f)).padding(12.dp)) {
        if (!notifOk) {
            Text("Notifications are off for HolySteps", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Your reminders can't show until they're on.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            TextButton(onClick = {
                val needsAsk = Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                if (needsAsk) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotificationSettings(ctx, channelId)
            }, contentPadding = PaddingValues(0.dp)) { Text("Turn on notifications", color = GoldText, fontWeight = FontWeight.Bold) }
        }
        if (needExact && !exactOk) {
            Text("Allow exact alarms", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Without this, Android can deliver a reminder up to an hour late.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            TextButton(onClick = {
                if (Build.VERSION.SDK_INT >= 31) runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }, contentPadding = PaddingValues(0.dp)) { Text("Allow", color = GoldText, fontWeight = FontWeight.Bold) }
        }
    }
}
