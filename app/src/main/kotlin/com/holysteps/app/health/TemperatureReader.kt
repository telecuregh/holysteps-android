package com.holysteps.app.health

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyTemperatureMeasurementLocation
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.holysteps.app.data.TempLog
import java.time.Instant
import java.time.ZoneId

/**
 * Temperatures other apps wrote to Health Connect: body temperatures (Pixel Thermometer, smart thermometers, Samsung
 * Health) and nightly skin temperature changes (Galaxy Watch, Oura, Pixel Watch, Fitbit). Read-only, asked for only from
 * the Temperature screen. Skin temperature exists only where this phone's Health Connect supports it.
 */
@RequiresApi(Build.VERSION_CODES.P)
internal object TemperatureReader {
    private fun client(ctx: Context) = HealthConnectClient.getOrCreate(ctx)

    fun available(ctx: Context): Boolean = runCatching { HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE }.getOrDefault(false)

    private val BODY = HealthPermission.getReadPermission(BodyTemperatureRecord::class)
    private val SKIN = HealthPermission.getReadPermission(SkinTemperatureRecord::class)

    private fun skinSupported(ctx: Context): Boolean = runCatching {
        client(ctx).features.getFeatureStatus(HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
    }.getOrDefault(false)

    /** What to ask for: body temperature always, skin temperature where this phone's Health Connect knows it. */
    fun permissions(ctx: Context): Set<String> = if (skinSupported(ctx)) setOf(BODY, SKIN) else setOf(BODY)

    suspend fun granted(ctx: Context): Set<String> = runCatching { client(ctx).permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    private fun site(loc: Int): TempLog.Site = when (loc) {
        BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_RECTUM -> TempLog.Site.RECTAL
        BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_MOUTH -> TempLog.Site.ORAL
        BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_ARMPIT -> TempLog.Site.ARMPIT
        BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_EAR -> TempLog.Site.EAR
        BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_FOREHEAD, BodyTemperatureMeasurementLocation.MEASUREMENT_LOCATION_TEMPORAL_ARTERY -> TempLog.Site.FOREHEAD
        else -> TempLog.Site.OTHER
    }

    /** Body temperatures from the last [days] days, as the person's own readings. */
    suspend fun bodyTemps(ctx: Context, days: Int = 30): List<TempLog.Entry> {
        if (BODY !in granted(ctx)) return emptyList()
        val now = Instant.now()
        val r = client(ctx).readRecords(ReadRecordsRequest(BodyTemperatureRecord::class, TimeRangeFilter.between(now.minusSeconds(days * 86_400L), now)))
        return r.records.map { rec ->
            TempLog.Entry(rec.time.toEpochMilli(), TempLog.cToF(rec.temperature.inCelsius), site(rec.measurementLocation), TempLog.Age.ADULT, TempLog.ME,
                rec.metadata.dataOrigin.packageName)
        }.filter { TempLog.plausible(it.f) }
    }

    /** Each night's average skin temperature change (°C), by the date the night ended. */
    suspend fun skinNights(ctx: Context, days: Int = 45): List<Pair<String, Double>> {
        if (SKIN !in granted(ctx)) return emptyList()
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val r = client(ctx).readRecords(ReadRecordsRequest(SkinTemperatureRecord::class, TimeRangeFilter.between(now.minusSeconds(days * 86_400L), now)))
        return r.records.filter { it.deltas.isNotEmpty() }
            .groupBy { it.endTime.atZone(zone).toLocalDate().toString() }
            .map { (d, recs) -> d to recs.flatMap { rec -> rec.deltas.map { it.delta.inCelsius } }.average() }
            .sortedBy { it.first }
    }
}
