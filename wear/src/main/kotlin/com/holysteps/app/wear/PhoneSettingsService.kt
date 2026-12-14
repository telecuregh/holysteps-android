package com.holysteps.app.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService

/** Hears the phone's Faith in Fitness level and language, then updates the tile, the complication and the nudges. */
class PhoneSettingsService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        var changed = false
        runCatching {
            for (e in events) {
                if (e.type != DataEvent.TYPE_CHANGED || e.dataItem.uri.path != WearFaith.PATH) continue
                val map = DataMapItem.fromDataItem(e.dataItem).dataMap
                if (WearFaith.save(this, map.getString(WearFaith.KEY_LEVEL), map.getString(WearFaith.KEY_LANG), map.getString(WearFaith.KEY_LANG_TAG))) changed = true
            }
        }
        if (changed) Surfaces.refresh(this)
    }
}
