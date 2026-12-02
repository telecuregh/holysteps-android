package com.holysteps.app.health

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BodyTemperatureMeasurementLocation
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.holysteps.app.data.TempLog
import java.time.Instant

/**
 * Body temperatures other apps wrote to Health Connect (Pixel Thermometer, smart thermometers, Samsung Health).
 * Read-only, asked for only from the Temperature screen. Skin temperature is no longer read (minimum scope, Play review
 * Dec 2026): a wrist or ring skin-temperature change isn't a fever reading, so it wasn't core to this screen.
 */
@RequiresApi(Build.VERSION_CODES.P)
internal object TemperatureReader {
    private fun client(ctx: Context) = HealthConnectClient.getOrCreate(ctx)

    fun available(ctx: Context): Boolean = runCatching { HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE }.getOrDefault(false)

    private val BODY = HealthPermission.getReadPermission(BodyTemperatureRecord::class)

    /** What to ask for: body temperature only. */
    @Suppress("UNUSED_PARAMETER")
    fun permissions(ctx: Context): Set<String> = setOf(BODY)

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

    /** Skin temperature is no longer read; always empty, so the Temperature screen hides its night card. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun skinNights(ctx: Context, days: Int = 45): List<Pair<String, Double>> = emptyList()
}
