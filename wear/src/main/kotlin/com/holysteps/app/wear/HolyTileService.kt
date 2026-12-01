package com.holysteps.app.wear

import androidx.concurrent.futures.ResolvableFuture
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture

/** A tile: today's prayers on the watch and the verse of the day. Tap to pray. */
class HolyTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val done = Prayers.done(this).size
        val next = Prayers.current(this)
        fun text(s: String, size: Float, color: Int) = LayoutElementBuilders.Text.Builder().setText(s).setMaxLines(4)
            .setFontStyle(LayoutElementBuilders.FontStyle.Builder().setSize(androidx.wear.protolayout.DimensionBuilders.sp(size)).setColor(argb(color)).build()).build()
        val click = ModifiersBuilders.Clickable.Builder().setId("pray").setOnClick(
            ActionBuilders.LaunchAction.Builder().setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder().setPackageName(packageName).setClassName(PrayActivity::class.java.name).build()
            ).build()
        ).build()
        val column = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(click).setPadding(ModifiersBuilders.Padding.Builder().setAll(dp(12f)).build()).build())
            .addContent(text("🙏 $done of 4 prayers", 16f, 0xFFFBBF24.toInt()))
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(6f)).build())
            .addContent(text(if (next != null) "Next: ${next.name}" else "All done today", 13f, 0xFFFFFFFF.toInt()))
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(6f)).build())
            .addContent(text(Prayers.verseOfDay(), 11f, 0xFFFDE68A.toInt()))
            .build()
        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion("1")
            .setFreshnessIntervalMillis(30 * 60_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(column))
            .build()
        return ResolvableFuture.create<TileBuilders.Tile>().also { it.set(tile) }
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        ResolvableFuture.create<ResourceBuilders.Resources>().also { it.set(ResourceBuilders.Resources.Builder().setVersion("1").build()) }
}
