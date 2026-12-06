package com.holysteps.app.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Motion policy. HolySteps never blinks, pulses or loops anything. On top of that, when the phone's
 * "Remove animations" setting is on (Developer options / Accessibility: animator duration scale 0),
 * screens also skip their one-shot slides and turns and switch instantly.
 */
object Motion {
    fun reduced(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
}

/** True when the system asks for no animations. Read once per composition entry (cheap settings read). */
@Composable
fun reduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember(ctx) { Motion.reduced(ctx) }
}
