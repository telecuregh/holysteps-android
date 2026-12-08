package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom

/**
 * Where map privacy lives: one small file, encrypted with the phone's key (LocalCrypto), outside the walks folder so
 * "Delete all walks" doesn't take the private zones with it. It holds the settings, the zones (their moved centers only)
 * and each walk's random extras. Nothing here is sent anywhere; the encrypted backup carries it like the routes.
 */
object MapPrivacyStore {
    private const val FILE = "map_privacy.hs"
    private val rng = SecureRandom()
    private val lock = Mutex()
    private val _state = MutableStateFlow(MapPrivacyState())
    val state: StateFlow<MapPrivacyState> = _state
    @Volatile private var loaded = false

    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, "privacy/$FILE")

    suspend fun load(ctx: Context): MapPrivacyState = withContext(Dispatchers.IO) {
        lock.withLock {
            if (!loaded) {
                val f = file(ctx)
                _state.value = if (f.exists()) WalkPrivacy.parse(runCatching { LocalCrypto.readText(f) }.getOrNull()) else MapPrivacyState()
                loaded = true
            }
            _state.value
        }
    }

    private suspend fun write(ctx: Context, s: MapPrivacyState) {
        _state.value = s
        runCatching {
            val f = file(ctx); f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, "$FILE.tmp")
            LocalCrypto.writeText(tmp, WalkPrivacy.serialize(s))
            if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) tmp.delete() }
        }
    }

    suspend fun update(ctx: Context, change: (MapPrivacySettings) -> MapPrivacySettings) = withContext(Dispatchers.IO) {
        load(ctx)
        lock.withLock { val s = _state.value; write(ctx, s.copy(settings = change(s.settings))) }
    }

    /** This walk's stored secret; drawn (once, with a secure random source) and saved the first time it is needed. */
    suspend fun secretFor(ctx: Context, walkId: String): WalkShareSecret = withContext(Dispatchers.IO) {
        load(ctx)
        lock.withLock {
            val (next, secret) = WalkPrivacy.secretFor(_state.value, walkId, rng)
            if (next !== _state.value) write(ctx, next)
            secret
        }
    }

    /** Saves this walk's own start/end trims (null: back to the default). Its random extras never change. */
    suspend fun setWalkTrims(ctx: Context, walkId: String, startM: Int?, endM: Int?) = withContext(Dispatchers.IO) {
        secretFor(ctx, walkId)
        lock.withLock {
            val s = _state.value
            val cur = s.walks[walkId] ?: return@withLock
            write(ctx, s.copy(walks = s.walks + (walkId to cur.copy(startTrimM = startM, endTrimM = endM))))
        }
    }

    /** Adds a zone around the picked place; its center is moved at random once, here, and the picked place isn't kept. */
    suspend fun addZone(ctx: Context, kind: ZoneKind, lat: Double, lon: Double, radiusM: Int) = update(ctx) { st ->
        if (st.zones.size >= WalkPrivacy.MAX_ZONES) st
        else st.copy(zones = st.zones + WalkPrivacy.newZone("z" + System.currentTimeMillis().toString(36) + rng.nextInt(1000), kind, lat, lon, radiusM, rng))
    }

    suspend fun removeZone(ctx: Context, id: String) = update(ctx) { st -> st.copy(zones = st.zones.filter { it.id != id }) }

    /** For the encrypted backup: the file's plain text (or null), and putting it back on restore. */
    fun backupText(ctx: Context): String? = runCatching { file(ctx).takeIf { it.exists() }?.let { LocalCrypto.readText(it) } }.getOrNull()

    fun restoreText(ctx: Context, text: String) {
        val parsed = WalkPrivacy.parse(text)
        runCatching {
            val f = file(ctx); f.parentFile?.mkdirs()
            LocalCrypto.writeText(f, WalkPrivacy.serialize(parsed))
        }
        _state.value = parsed; loaded = true
    }
}
