package com.holysteps.app.data

import android.annotation.SuppressLint
import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.holysteps.app.data.TeenProfile.NoteKind

/**
 * Every notification the app posts goes through here, so Teen Mode's rules hold everywhere (teen-13plus.md §5.2):
 * for a teen, no engagement pushes at all (streaks, "your sermon is ready", suggested walks, learned routines) and
 * nothing from 10 pm to 6 am, except the notification of something the teen is running now (a walk, audio, an alarm
 * they set). Adults: unchanged.
 */
object TeenNotify {
    fun allowed(kind: NoteKind, hour: Int = java.time.LocalTime.now().hour): Boolean = TeenProfile.mayNotify(TeenMode.isTeen, kind, hour)

    /** Posts [n] as [id] when the rules allow it. Throws SecurityException like NotificationManagerCompat (callers catch it). */
    @SuppressLint("MissingPermission")
    fun post(ctx: Context, id: Int, n: Notification, kind: NoteKind) {
        if (!allowed(kind)) return
        NotificationManagerCompat.from(ctx).notify(id, n)
    }
}
