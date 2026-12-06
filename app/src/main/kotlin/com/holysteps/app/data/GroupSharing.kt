package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether this person shows their own numbers (days prayed, acts of service, mission distance) to the members of
 * their groups. Off unless they turn it on, like Hallow's sharing settings and Strava's "Only you": the group always
 * sees what everyone did together, and a person's own numbers only when they choose.
 */
object GroupSharing {
    const val PREFS = "group_sharing"          // included in the encrypted backup
    private const val K_ON = "share_numbers"
    private val _on = MutableStateFlow<Boolean?>(null)
    val on: StateFlow<Boolean?> = _on.asStateFlow()

    fun isOn(ctx: Context): Boolean = _on.value ?: ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getBoolean(K_ON, false).also { _on.value = it }

    fun set(ctx: Context, value: Boolean) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(K_ON, value).apply()
        _on.value = value
    }
}
