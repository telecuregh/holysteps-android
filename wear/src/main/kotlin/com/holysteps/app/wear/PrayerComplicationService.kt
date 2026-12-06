package com.holysteps.app.wear

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.*
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService

/** A watch-face complication: the next prayer (or "4/4 🙏" once all are done); tap to pray. */
class PrayerComplicationService : SuspendingComplicationDataSourceService() {
    private fun tap() = PendingIntent.getActivity(this, 0, Intent(this, PrayActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun build(type: ComplicationType, label: String, count: Int): ComplicationData? {
        val desc = PlainComplicationText.Builder("HolySteps prayer: $label").build()
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(PlainComplicationText.Builder(label).build(), desc)
                .setTitle(PlainComplicationText.Builder("🙏").build()).setTapAction(tap()).build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(PlainComplicationText.Builder(if (count >= 4) "All prayers done today" else "Time for $label prayer").build(), desc)
                .setTitle(PlainComplicationText.Builder("HolySteps 🙏 $count/4").build()).setTapAction(tap()).build()
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(count.toFloat(), 0f, 4f, desc)
                .setText(PlainComplicationText.Builder("$count/4").build()).setTapAction(tap()).build()
            else -> null
        }
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? = build(type, "Morning", 1)

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val count = Prayers.done(this).size
        val label = Prayers.current(this)?.name ?: "4/4"
        return build(request.complicationType, label, count)
    }
}
