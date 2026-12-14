package com.holysteps.app.wear

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.*
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService

/** A watch-face complication: the next of today's four moments (prayers with faith on, moves otherwise); tap to open. */
class PrayerComplicationService : SuspendingComplicationDataSourceService() {
    private fun tap() = PendingIntent.getActivity(this, 0, Intent(this, PrayActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun build(type: ComplicationType, label: String, longLabel: String, count: Int, faith: Boolean, lang: String): ComplicationData? {
        val desc = PlainComplicationText.Builder(Prayers.Words.complicationDesc(faith, label, lang)).build()
        val mark = Prayers.Words.mark(faith)
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(PlainComplicationText.Builder(label).build(), desc)
                .setTitle(PlainComplicationText.Builder(mark).build()).setTapAction(tap()).build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(PlainComplicationText.Builder(if (count >= 4) Prayers.Words.allDoneLong(faith, lang) else Prayers.Words.timeFor(longLabel, lang)).build(), desc)
                .setTitle(PlainComplicationText.Builder("HolySteps $mark $count/4").build()).setTapAction(tap()).build()
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(count.toFloat(), 0f, 4f, desc)
                .setText(PlainComplicationText.Builder("$count/4").build()).setTapAction(tap()).build()
            else -> null
        }
    }

    // The preview is always the neutral one: the watch-face picker is seen before the phone has said anything.
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        build(type, Prayers.short(Prayers.SLOTS[0], WearFaith.lang(this)), Prayers.name(Prayers.SLOTS[0], false, WearFaith.lang(this)), 1, false, WearFaith.lang(this))

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val count = Prayers.done(this).size
        val faith = WearFaith.faith(this)
        val lang = WearFaith.lang(this)
        val slot = Prayers.current(this)
        val label = slot?.let { Prayers.short(it, lang) } ?: "4/4"
        val longLabel = slot?.let { Prayers.name(it, faith, lang) } ?: "4/4"
        return build(request.complicationType, label, longLabel, count, faith, lang)
    }
}
