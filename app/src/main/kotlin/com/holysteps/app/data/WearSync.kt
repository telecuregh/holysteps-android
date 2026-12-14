package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Tells the HolySteps watch app (wear/) how much faith to show, through the Wear OS Data Layer: the effective Faith in
 * Fitness level ([fitnessFaith], so Wellness mode is always OFF) and the app's language. The watch shows prayers, verses
 * and prayer nudges only when this says FULL; until it hears from the phone it stays neutral (steps and moves only).
 * Nothing leaves the person's own devices: the Data Layer syncs between the phone and the watch paired to it. On a
 * phone without Google Play services (or with no watch) the call simply fails and nothing happens.
 */
object WearSync {
    /** Must match wear/…/WearFaith.kt. */
    const val PATH = "/holysteps/settings"
    const val KEY_LEVEL = "fitnessFaith"
    const val KEY_LANG = "lang"
    const val KEY_LANG_TAG = "langTag"

    /** The values sent for a level and language (pure, for tests). */
    fun payload(level: FitnessFaith, lang: String): Map<String, String> =
        mapOf(
            KEY_LEVEL to level.name,
            // Wear currently has complete English and Spanish strings. Keep the full tag as architecture for future
            // regional packs, while KEY_LANG is the safe content fallback understood by existing watches.
            KEY_LANG to (if (lang.startsWith("es", true)) "es" else "en"),
            KEY_LANG_TAG to lang
        )

    /** Called once at app start: sends the level now and again whenever the setting, the mode or the language changes. */
    fun start(ctx: Context, scope: CoroutineScope) {
        val app = ctx.applicationContext
        scope.launch {
            runCatching {
                app.holyDataStore.data
                    .map { prefs -> prefs.fitnessFaith() to com.holysteps.app.i18n.I18n.language }
                    .distinctUntilChanged()
                    .collect { (level, lang) -> push(app, level, lang) }
            }
        }
    }

    private fun push(ctx: Context, level: FitnessFaith, lang: String) {
        runCatching {
            val req = com.google.android.gms.wearable.PutDataMapRequest.create(PATH)
            payload(level, lang).forEach { (k, v) -> req.dataMap.putString(k, v) }
            com.google.android.gms.wearable.Wearable.getDataClient(ctx).putDataItem(req.asPutDataRequest().setUrgent())
        }
    }
}
