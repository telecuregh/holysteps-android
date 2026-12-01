package com.holysteps.app.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File

// ═════════════════════════════════════════════════════════════════════════════
// The bridge between the walk screens and the recording service: what is happening now, what just finished, and
// where finished walks are kept on the phone.
// ═════════════════════════════════════════════════════════════════════════════

object WalkLive {
    data class Finished(val record: WalkRecord, val route: List<RoutePoint>)

    interface Controller {
        fun pause()
        fun resume()
        fun finish()
        fun discard()
        fun hint(m: Movement)
    }

    private val _live = MutableStateFlow(LiveWalk())
    /** The walk being recorded right now; [LiveWalk.started] is false when nothing is. */
    val live: StateFlow<LiveWalk> = _live.asStateFlow()

    private val _finished = MutableStateFlow<Finished?>(null)
    /** The walk that just ended, until the screen has shown it. */
    val finished: StateFlow<Finished?> = _finished.asStateFlow()

    @Volatile internal var controller: Controller? = null

    internal fun publish(l: LiveWalk) { _live.value = l }
    internal fun publishFinished(f: Finished?) { _finished.value = f }
    fun consumeFinished() { _finished.value = null }

    val isRecording: Boolean get() = _live.value.started

    /** A hint from activity recognition. Ignored unless a walk is being recorded. */
    fun hint(m: Movement) { controller?.hint(m) }
    fun pause() { controller?.pause() }
    fun resume() { controller?.resume() }
    fun finish() { controller?.finish() }
    fun discard() { controller?.discard() }
}

object WalkRecorder {
    fun hasFineLocation(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Location while the app is closed. Before Android 10 there was no separate permission. */
    fun hasBackgroundLocation(ctx: Context): Boolean =
        hasFineLocation(ctx) && (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED)

    fun hasActivityPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    /**
     * Starts recording. Never throws: false means the system refused (no activity permission, or Android would not
     * allow the service to start from here), and the caller says so.
     */
    fun start(ctx: Context, venue: WalkVenue, planId: String, warmCool: Boolean, auto: Boolean = false, prayer: Boolean = false): Boolean {
        if (WalkLive.isRecording) return true
        if (!hasActivityPermission(ctx)) return false
        return runCatching {
            val i = Intent(ctx, WalkForegroundService::class.java)
                .setAction(WalkForegroundService.ACTION_RECORD)
                .putExtra(WalkForegroundService.EXTRA_VENUE, venue.name)
                .putExtra(WalkForegroundService.EXTRA_PLAN, planId)
                .putExtra(WalkForegroundService.EXTRA_WARM_COOL, warmCool)
                .putExtra(WalkForegroundService.EXTRA_AUTO, auto)
                .putExtra(WalkForegroundService.EXTRA_PRAYER, prayer && !auto && venue == WalkVenue.OUTDOOR)
            ContextCompat.startForegroundService(ctx, i)
        }.isSuccess
    }
}

/**
 * Finished walks live in the app's DataStore (the list) and in small route files next to it, with the places prayed
 * for on a prayer walk in a third file, all encrypted (LocalCrypto). Nothing leaves the phone.
 */
object WalkFiles {
    private fun dir(ctx: Context): File = File(ctx.filesDir, "walks").also { it.mkdirs() }

    fun readRoute(ctx: Context, id: String): List<RoutePoint> {
        if (!isSafeWalkId(id)) return emptyList()
        return runCatching {
            val f = File(dir(ctx), "$id.rt")
            if (f.exists()) parseRoute(LocalCrypto.readText(f)) else emptyList()
        }.getOrDefault(emptyList())
    }

    /** The places prayed for on this walk (empty if it wasn't a prayer walk). */
    fun readPrayers(ctx: Context, id: String): List<PrayedPlace> {
        if (!isSafeWalkId(id)) return emptyList()
        return runCatching {
            val f = File(dir(ctx), "$id.pr")
            if (f.exists() && f.length() < 768_000) PrayerLog.parse(LocalCrypto.readText(f)) else emptyList()
        }.getOrDefault(emptyList())
    }

    /** Saves the walk, its route and the places prayed for. Returns false if it could not be written. */
    suspend fun save(ctx: Context, record: WalkRecord, route: List<RoutePoint>, prayed: List<PrayedPlace> = emptyList()): Boolean = withContext(Dispatchers.IO) {
        if (!isSafeWalkId(record.id)) return@withContext false
        runCatching {
            if (prayed.isNotEmpty()) {
                val tmp = File(dir(ctx), "${record.id}.prtmp")
                LocalCrypto.writeText(tmp, PrayerLog.serialize(prayed))
                if (!tmp.renameTo(File(dir(ctx), "${record.id}.pr"))) tmp.delete()
            }
            val withRoute = record.hasRoute && route.size >= 2
            if (withRoute) {
                val tmp = File(dir(ctx), "${record.id}.tmp")
                LocalCrypto.writeText(tmp, serializeRoute(route))
                if (!tmp.renameTo(File(dir(ctx), "${record.id}.rt"))) { tmp.delete(); error("rename failed") }
            }
            val toWrite = if (withRoute) record else record.copy(hasRoute = false)
            val dropped = ArrayList<String>()
            ctx.holyDataStore.edit { prefs ->
                val (list, gone) = addWalkRecord(parseWalkRecords(prefs[PrefKeys.WALK_RECORDS] ?: "[]"), toWrite)
                dropped += gone
                prefs[PrefKeys.WALK_RECORDS] = serializeWalkRecords(list)
            }
            dropped.forEach { runCatching { File(dir(ctx), "$it.rt").delete(); File(dir(ctx), "$it.pr").delete() } }
        }.isSuccess
    }

    suspend fun delete(ctx: Context, id: String) = withContext(Dispatchers.IO) {
        ctx.holyDataStore.edit { prefs ->
            prefs[PrefKeys.WALK_RECORDS] = serializeWalkRecords(parseWalkRecords(prefs[PrefKeys.WALK_RECORDS] ?: "[]").filter { it.id != id })
        }
        if (isSafeWalkId(id)) runCatching { File(dir(ctx), "$id.rt").delete(); File(dir(ctx), "$id.pr").delete() }
        Unit
    }

    suspend fun setAiCheck(ctx: Context, id: String, text: String) = withContext(Dispatchers.IO) {
        ctx.holyDataStore.edit { prefs ->
            prefs[PrefKeys.WALK_RECORDS] = serializeWalkRecords(
                parseWalkRecords(prefs[PrefKeys.WALK_RECORDS] ?: "[]").map { if (it.id == id) it.copy(aiCheck = text.take(1200)) else it }
            )
        }
        Unit
    }

    /** Everything this feature keeps: used when the person deletes their data. */
    suspend fun deleteAll(ctx: Context) = withContext(Dispatchers.IO) {
        ctx.holyDataStore.edit { prefs ->
            prefs.remove(PrefKeys.WALK_RECORDS); prefs.remove(PrefKeys.ACTIVITY_LOG)
        }
        runCatching { dir(ctx).deleteRecursively() }
        PlaceStore.clearAll(ctx)          // the squares fetched for prayer walks show roughly where you walked
        Unit
    }
}
