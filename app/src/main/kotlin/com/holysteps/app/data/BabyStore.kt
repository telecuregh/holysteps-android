package com.holysteps.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The baby tracker keeps its own small store (a separate file from the rest of the app's settings), so a busy log
 * never slows down step counting, and deleting it removes everything at once. On the phone only: excluded from
 * Android backup and device transfer like the rest of the app's data.
 */
private val Context.babyDataStore: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>
    get() = SealedStores.get(this, "baby_log")   // encrypted on the phone (see LocalCrypto)

data class BabyData(
    val babies: List<BabyLog.Baby> = emptyList(),
    val entries: List<BabyLog.Entry> = emptyList(),
    val timers: List<BabyLog.Timer> = emptyList(),
    val milestones: Set<String> = emptySet(),
    val selected: String = "",
    /** null = follow the phone's region (ounces and pounds in the US). */
    val imperial: Boolean? = null,
    /** Babies shared with a partner or caregiver (see BabyShare). */
    val shares: List<BabyShare.Share> = emptyList(),
    /** Changes to shared babies waiting to be sent. */
    val outbox: List<BabyShare.Pending> = emptyList(),
    /** First moments: a smile, a tooth, first steps (text here; photos stay in this phone's files). */
    val moments: List<BabyLog.Moment> = emptyList(),
    /** Minutes after a feed starts to remind about the next one (0 = off). */
    val feedReminderMin: Int = 0,
    val loaded: Boolean = false,
) {
    fun shareOf(babyId: String): BabyShare.Share? = shares.firstOrNull { it.babyId == babyId }
    val baby: BabyLog.Baby? get() = babies.firstOrNull { it.id == selected } ?: babies.firstOrNull()
    fun timer(kind: BabyLog.Kind): BabyLog.Timer? = baby?.let { b -> timers.firstOrNull { it.babyId == b.id && it.kind == kind } }
}

object BabyStore {
    private val BABIES = stringPreferencesKey("babies")
    private val ENTRIES = stringPreferencesKey("entries")
    private val TIMERS = stringPreferencesKey("timers")
    private val MILESTONES = stringPreferencesKey("milestones")
    private val SELECTED = stringPreferencesKey("selected")
    private val IMPERIAL = booleanPreferencesKey("imperial")
    private val SHARES = stringPreferencesKey("shares")
    private val OUTBOX = stringPreferencesKey("outbox")
    private val MOMENTS = stringPreferencesKey("moments")
    private val FEED_REMIND = androidx.datastore.preferences.core.intPreferencesKey("feed_remind_min")

    fun flow(ctx: Context): Flow<BabyData> = ctx.applicationContext.babyDataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it.toData() }
        .distinctUntilChanged()

    private fun Preferences.toData() = BabyData(
        babies = BabyLog.parseBabies(this[BABIES]),
        entries = BabyLog.parse(this[ENTRIES]),
        timers = BabyLog.parseTimers(this[TIMERS]),
        milestones = (this[MILESTONES] ?: "").split(",").filter { Regex("""[A-Za-z0-9]{1,24}:\d{1,2}:\d{1,2}:\d{1,2}""").matches(it) }.toSet(),
        selected = this[SELECTED] ?: "",
        imperial = this[IMPERIAL],
        shares = BabyShare.parseShares(this[SHARES]),
        outbox = BabyShare.parseOutbox(this[OUTBOX]),
        moments = BabyLog.parseMoments(this[MOMENTS]),
        feedReminderMin = this[FEED_REMIND] ?: 0,
        loaded = true,
    )

    internal suspend fun current(ctx: Context): BabyData = ctx.applicationContext.babyDataStore.data.first().toData()

    /**
     * Changes the tracker. A local change to a shared baby also queues what changed for the other phones ([remote] is
     * false); changes that arrived from them are applied with [remote] true, so they aren't sent back.
     */
    internal suspend fun update(ctx: Context, remote: Boolean = false, block: (BabyData) -> BabyData) {
        var queued = false
        var reminderChanged = false
        ctx.applicationContext.babyDataStore.edit { p ->
            val before = p.toData()
            var after = block(before)
            if (!remote) {
                val ops = BabyShare.diff(before, after)
                if (ops.isNotEmpty()) { after = after.copy(outbox = after.outbox + ops); queued = true }
            }
            if (after.shares != before.shares) p[SHARES] = BabyShare.serializeShares(after.shares)
            if (after.outbox != before.outbox) p[OUTBOX] = BabyShare.serializeOutbox(after.outbox)
            if (after.moments != before.moments) p[MOMENTS] = BabyLog.serializeMoments(after.moments)
            if (after.feedReminderMin != before.feedReminderMin) p[FEED_REMIND] = after.feedReminderMin
            if (after.entries != before.entries || after.feedReminderMin != before.feedReminderMin || after.selected != before.selected) reminderChanged = true
            if (after.babies != before.babies) p[BABIES] = BabyLog.serializeBabies(after.babies)
            if (after.entries != before.entries) p[ENTRIES] = BabyLog.serialize(after.entries)
            if (after.timers != before.timers) p[TIMERS] = BabyLog.serializeTimers(after.timers)
            if (after.milestones != before.milestones) p[MILESTONES] = after.milestones.sorted().joinToString(",")
            if (after.selected != before.selected) p[SELECTED] = after.selected
            if (after.imperial != before.imperial) { val v = after.imperial; if (v == null) p.remove(IMPERIAL) else p[IMPERIAL] = v }
        }
        if (queued) BabyShare.syncSoon(ctx)
        if (reminderChanged) BabyFeedReminder.reschedule(ctx, current(ctx))
    }

    // ── Babies ──────────────────────────────────────────────────────────────

    /** Adds a baby, or updates one with the same id. Returns the id. */
    suspend fun saveBaby(ctx: Context, baby: BabyLog.Baby): String {
        val id = baby.id.ifBlank { BabyLog.newId(System.currentTimeMillis()) }
        val clean = baby.copy(id = id, name = BabyLog.cleanText(baby.name, 40))
        update(ctx) { d ->
            if (d.babies.none { it.id == id } && d.babies.size >= BabyLog.MAX_BABIES) d
            else d.copy(babies = if (d.babies.any { it.id == id }) d.babies.map { if (it.id == id) clean else it } else d.babies + clean, selected = id)
        }
        return id
    }

    suspend fun select(ctx: Context, id: String) = update(ctx) { it.copy(selected = id) }

    /** Removes a baby and everything logged for them. */
    suspend fun deleteBaby(ctx: Context, id: String) = update(ctx) { d ->
        d.moments.filter { it.babyId == id }.forEach { BabyLog.momentPhoto(ctx, it.id).delete() }
        d.copy(
            babies = d.babies.filterNot { it.id == id },
            entries = d.entries.filterNot { it.babyId == id },
            timers = d.timers.filterNot { it.babyId == id },
            milestones = d.milestones.filterNot { it.startsWith("$id:") }.toSet(),
            selected = if (d.selected == id) "" else d.selected,
            // Removing a shared baby from this phone leaves the share; it never deletes anything on the other phones.
            moments = d.moments.filterNot { it.babyId == id },
            shares = d.shares.filterNot { it.babyId == id },
            outbox = d.outbox.filterNot { p -> d.shares.any { it.babyId == id && it.fid == p.fid } },
        )
    }

    suspend fun setImperial(ctx: Context, imperial: Boolean) = update(ctx) { it.copy(imperial = imperial) }

    suspend fun setFeedReminder(ctx: Context, minutes: Int) = update(ctx) { it.copy(feedReminderMin = minutes.coerceIn(0, 12 * 60)) }

    // ── First moments ───────────────────────────────────────────────────────

    suspend fun saveMoment(ctx: Context, m: BabyLog.Moment) = update(ctx) { d ->
        val clean = m.copy(title = BabyLog.cleanText(m.title, 60), note = BabyLog.cleanText(m.note, BabyLog.MAX_NOTE))
        d.copy(moments = (d.moments.filterNot { it.id == m.id } + clean).sortedByDescending { it.date })
    }

    suspend fun deleteMoment(ctx: Context, id: String) {
        update(ctx) { d -> d.copy(moments = d.moments.filterNot { it.id == id }) }
        BabyLog.momentPhoto(ctx, id).delete()
    }

    /** The tracker's raw settings, for the encrypted backup. */
    internal suspend fun raw(ctx: Context): Preferences = ctx.applicationContext.babyDataStore.data.first()

    /** Replaces the tracker's settings with a restored backup's (see Backup). */
    internal suspend fun restoreRaw(ctx: Context, fill: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        ctx.applicationContext.babyDataStore.edit { p -> p.clear(); fill(p) }
    }

    /** Deletes the whole baby tracker. */
    suspend fun deleteAll(ctx: Context) { ctx.applicationContext.babyDataStore.edit { it.clear() } }

    // ── Entries ─────────────────────────────────────────────────────────────

    suspend fun add(ctx: Context, e: BabyLog.Entry) = update(ctx) { d ->
        if (e.babyId.isNotBlank() && d.babies.none { it.id == e.babyId }) d
        else d.copy(entries = d.entries.filterNot { it.id == e.id } + e.copy(note = BabyLog.cleanText(e.note, BabyLog.MAX_NOTE)))
    }

    suspend fun delete(ctx: Context, id: String) = update(ctx) { d -> d.copy(entries = d.entries.filterNot { it.id == id }) }

    // ── Timers ──────────────────────────────────────────────────────────────

    suspend fun startFeed(ctx: Context, babyId: String, side: BabyLog.Side) = update(ctx) { d ->
        val now = System.currentTimeMillis()
        val cur = d.timers.firstOrNull { it.babyId == babyId && it.kind == BabyLog.Kind.BREAST }
        val t = if (cur == null) BabyLog.startFeed(babyId, side, now) else BabyLog.switchSide(cur, side, now)
        d.copy(timers = d.timers.filterNot { it.babyId == babyId && it.kind == BabyLog.Kind.BREAST } + t)
    }

    suspend fun pauseFeed(ctx: Context, babyId: String) = update(ctx) { d ->
        val now = System.currentTimeMillis()
        d.copy(timers = d.timers.map { if (it.babyId == babyId && it.kind == BabyLog.Kind.BREAST) BabyLog.pause(it, now) else it })
    }

    suspend fun startSleep(ctx: Context, babyId: String) = update(ctx) { d ->
        if (d.timers.any { it.babyId == babyId && it.kind == BabyLog.Kind.SLEEP }) d
        else d.copy(timers = d.timers + BabyLog.startSleep(babyId, System.currentTimeMillis()))
    }

    /** Stops a timer and saves it to the log (a timer stopped within 5 seconds is just discarded). */
    suspend fun stopTimer(ctx: Context, babyId: String, kind: BabyLog.Kind, save: Boolean = true) = update(ctx) { d ->
        val t = d.timers.firstOrNull { it.babyId == babyId && it.kind == kind } ?: return@update d
        val now = System.currentTimeMillis()
        val e = if (save) BabyLog.finish(t, now, BabyLog.newId(now)) else null
        d.copy(timers = d.timers - t, entries = if (e != null) d.entries + e else d.entries)
    }

    // ── Milestones ──────────────────────────────────────────────────────────

    suspend fun toggleMilestone(ctx: Context, key: String) = update(ctx) { d ->
        d.copy(milestones = if (key in d.milestones) d.milestones - key else d.milestones + key)
    }
}
