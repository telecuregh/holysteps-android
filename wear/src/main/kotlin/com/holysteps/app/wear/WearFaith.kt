package com.holysteps.app.wear

import android.content.Context
import java.util.Locale

/**
 * What the phone told this watch (data/WearSync.kt on the phone, over the Wear OS Data Layer): the effective Faith in
 * Fitness level and the app's language. Faith content (prayers, verses, prayer nudges) shows only when the phone says
 * FULL. Until the watch hears from the phone, it is neutral: Wellness mode and "Fitness only" must never see faith here.
 */
object WearFaith {
    /** Must match the phone's WearSync. */
    const val PATH = "/holysteps/settings"
    const val KEY_LEVEL = "fitnessFaith"
    const val KEY_LANG = "lang"
    const val KEY_LANG_TAG = "langTag"

    private const val PREFS = "phone_settings"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** "FULL", "LIGHT" or "OFF"; "OFF" until the phone has said otherwise. */
    fun level(ctx: Context): String = prefs(ctx).getString(KEY_LEVEL, null) ?: "OFF"

    /** Prayers and verses on the watch: only at Full. */
    fun faith(ctx: Context): Boolean = isFaith(level(ctx))

    /** Pure: Light is "verse only at the finish" on the phone, so the watch (no finish screen) stays neutral too. */
    fun isFaith(level: String?): Boolean = level == "FULL"

    /** "es" or "en": the phone app's language when known, else the watch's own. */
    fun lang(ctx: Context): String = prefs(ctx).getString(KEY_LANG, null) ?: if (Locale.getDefault().language == "es") "es" else "en"

    /** Full phone locale for future regional packs; rendering always uses [lang]'s complete-pack fallback. */
    fun langTag(ctx: Context): String = prefs(ctx).getString(KEY_LANG_TAG, null) ?: lang(ctx)

    /** Saves what the phone sent. Returns true when something changed. */
    fun save(ctx: Context, level: String?, lang: String?, langTag: String? = null): Boolean {
        val l = level?.takeIf { it in setOf("FULL", "LIGHT", "OFF") } ?: return false
        val g = if (lang?.startsWith("es", true) == true) "es" else "en"
        val tag = langTag?.takeIf { it.matches(Regex("^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$")) } ?: g
        if (l == prefs(ctx).getString(KEY_LEVEL, null) && g == prefs(ctx).getString(KEY_LANG, null) &&
            tag == prefs(ctx).getString(KEY_LANG_TAG, null)) return false
        prefs(ctx).edit().putString(KEY_LEVEL, l).putString(KEY_LANG, g).putString(KEY_LANG_TAG, tag).apply()
        return true
    }

    /** Reads the phone's latest settings from the Data Layer (the watch may have been off when they changed). */
    fun refresh(ctx: Context, onChanged: () -> Unit) {
        val app = ctx.applicationContext
        runCatching {
            com.google.android.gms.wearable.Wearable.getDataClient(app).dataItems.addOnSuccessListener { items ->
                var changed = false
                runCatching {
                    for (item in items) {
                        if (item.uri.path != PATH) continue
                        val map = com.google.android.gms.wearable.DataMapItem.fromDataItem(item).dataMap
                        if (save(app, map.getString(KEY_LEVEL), map.getString(KEY_LANG), map.getString(KEY_LANG_TAG))) changed = true
                    }
                }
                items.release()
                if (changed) onChanged()
            }
        }
    }
}
