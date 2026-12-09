package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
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
                val read = if (f.exists()) WalkPrivacy.parse(runCatching { LocalCrypto.readText(f) }.getOrNull()) else MapPrivacyState()
                // The person's secret trim and seed are drawn once, here, and kept (home-safe sharing).
                val withSecrets = WalkPrivacy.withUserSecrets(read, rng)
                if (withSecrets !== read) write(ctx, withSecrets) else _state.value = read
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

    /** A home zone of the home-safe size (WalkPrivacy.HOME_ZONE_M) around the picked or suggested place. */
    suspend fun addHomeZone(ctx: Context, lat: Double, lon: Double) = addZone(ctx, ZoneKind.HOME, lat, lon, WalkPrivacy.HOME_ZONE_M)

    /** The person moved the "Hide the start and end" slider: their own trim replaces the secret one. */
    suspend fun setCustomTrim(ctx: Context, trimM: Int) = update(ctx) { it.copy(trimM = trimM.coerceIn(WalkPrivacy.MIN_TRIM_M, WalkPrivacy.MAX_TRIM_M), customTrim = true) }

    /** Back to the secret trim this phone drew (400–1,000 m). */
    suspend fun useSecretTrim(ctx: Context) = update(ctx) { it.copy(customTrim = false) }

    /** How many recent walks the home suggestion looks at. */
    private const val SUGGEST_WALKS = 80

    /**
     * Where this person's walks usually start or end (WalkPrivacy.suggestHome), from the routes on this phone. Worked out
     * here only; nothing is sent. Null when there is no clear place, or a zone already covers it.
     */
    suspend fun suggestHome(ctx: Context): WalkPrivacy.HomeSuggestion? = withContext(Dispatchers.IO) {
        runCatching {
            val zones = load(ctx).settings.zones
            val records = parseWalkRecords(ctx.holyDataStore.data.first()[PrefKeys.WALK_RECORDS] ?: "[]")
                .filter { it.hasRoute }.sortedByDescending { it.startMs }.take(SUGGEST_WALKS)
            val ends = records.mapNotNull { r ->
                val route = WalkFiles.readRoute(ctx, r.id)
                if (route.size < 2) null else WalkPrivacy.WalkEnds(r.id, route.first().lat, route.first().lon, route.last().lat, route.last().lon)
            }
            WalkPrivacy.suggestHome(ends, zones)
        }.getOrNull()
    }

    /** For the encrypted backup: the file's plain text (or null), and putting it back on restore. */
    fun backupText(ctx: Context): String? = runCatching { file(ctx).takeIf { it.exists() }?.let { LocalCrypto.readText(it) } }.getOrNull()

    fun restoreText(ctx: Context, text: String) {
        val parsed = WalkPrivacy.withUserSecrets(WalkPrivacy.parse(text), rng)
        runCatching {
            val f = file(ctx); f.parentFile?.mkdirs()
            LocalCrypto.writeText(f, WalkPrivacy.serialize(parsed))
        }
        _state.value = parsed; loaded = true
    }
}
