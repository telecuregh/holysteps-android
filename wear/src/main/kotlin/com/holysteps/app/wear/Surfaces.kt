package com.holysteps.app.wear

import android.content.ComponentName
import android.content.Context
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester

/** Redraws the complication and tile, and arms or cancels the prayer nudges, after a change. */
object Surfaces {
    fun refresh(ctx: Context) {
        val app = ctx.applicationContext
        NudgeReceiver.sync(app)
        runCatching { ComplicationDataSourceUpdateRequester.create(app, ComponentName(app, PrayerComplicationService::class.java)).requestUpdateAll() }
        runCatching { TileService.getUpdater(app).requestUpdate(HolyTileService::class.java) }
    }
}
