package com.holysteps.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Sharing a baby between parents and caregivers. Each shared baby has a family: an id and a key made from the invite
 * code, which only the people who were given it have. Every change (a feed, a diaper, a growth measurement, a ticked
 * milestone, the baby's name) is encrypted on the phone and added to the family's log on our server; the other phones
 * read the log and apply the changes. The server only ever sees unreadable bytes.
 *
 * Running timers stay on each phone (the finished feed or sleep is shared). Pumping isn't shared: it's the parent's own.
 */
object BabyShare {
    data class Share(val babyId: String, val fid: String, val wrappedInvite: String, val lastSeq: Long, val since: Long)

    /** One change waiting to be sent: [oid] lets the outbox drop exactly what was sent. */
    data class Pending(val fid: String, val oid: String, val op: String)

    private const val EVENT_PLAIN_MAX = 3_500   // ops per event, before compression; the server takes events up to 6 KB
    private const val WORK = "holysteps_baby_share"

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()
    private val _message = MutableStateFlow("")
    /** The last sync problem in plain words ("" when fine). */
    val message: StateFlow<String> = _message.asStateFlow()
    private val lock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var soon: Job? = null

    // ── Storage ─────────────────────────────────────────────────────────────

    private val SAFE = Regex("""^[A-Za-z0-9+/=]+$""")

    fun parseShares(raw: String?): List<Share> = (raw ?: "").split("|").mapNotNull {
        val p = it.split("~")
        if (p.size < 5 || !Regex("[A-Za-z0-9]{1,24}").matches(p[0]) || !Regex("[0-9a-f]{20}").matches(p[1]) || !SAFE.matches(p[2])) null
        else Share(p[0], p[1], p[2], p[3].toLongOrNull() ?: 0L, p[4].toLongOrNull() ?: 0L)
    }.distinctBy { it.babyId }

    fun serializeShares(s: List<Share>): String = s.distinctBy { it.babyId }.joinToString("|") { "${it.babyId}~${it.fid}~${it.wrappedInvite}~${it.lastSeq}~${it.since}" }

    fun parseOutbox(raw: String?): List<Pending> = runCatching {
        val a = JSONArray(raw ?: return emptyList())
        (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { Pending(it.optString("f"), it.optString("i"), it.optString("o")) } }
            .filter { it.fid.isNotBlank() && it.op.isNotBlank() }
    }.getOrDefault(emptyList())

    fun serializeOutbox(o: List<Pending>): String = JSONArray().apply { o.takeLast(20_000).forEach { put(JSONObject().put("f", it.fid).put("i", it.oid).put("o", it.op)) } }.toString()

    // ── Turning local changes into shared changes ───────────────────────────

    private fun oid() = BabyLog.newId(System.currentTimeMillis())
    private fun pending(fid: String, op: JSONObject) = Pending(fid, oid(), op.toString())

    fun opBaby(b: BabyLog.Baby) = JSONObject().put("t", "baby").put("id", b.id).put("name", b.name).put("birth", b.birth).put("sex", b.sex.name)
    fun opPut(e: BabyLog.Entry) = JSONObject().put("t", "put").put("e", BabyLog.serialize(listOf(e)))
    fun opDel(id: String) = JSONObject().put("t", "del").put("id", id)
    fun opMilestone(key: String, on: Boolean) = JSONObject().put("t", "ms").put("k", key).put("on", on)

    /** What changed for babies that were already shared before and after the change. */
    fun diff(before: BabyData, after: BabyData): List<Pending> {
        val out = mutableListOf<Pending>()
        for (s in after.shares) {
            if (before.shares.none { it.fid == s.fid && it.babyId == s.babyId }) continue
            val id = s.babyId
            val b0 = before.babies.firstOrNull { it.id == id }; val b1 = after.babies.firstOrNull { it.id == id }
            if (b1 != null && b1 != b0) out += pending(s.fid, opBaby(b1))
            val e0 = before.entries.filter { it.babyId == id }.associateBy { it.id }
            val e1 = after.entries.filter { it.babyId == id }.associateBy { it.id }
            for ((eid, e) in e1) if (e0[eid] != e) out += pending(s.fid, opPut(e))
            for (eid in e0.keys) if (eid !in e1) out += pending(s.fid, opDel(eid))
            val m0 = before.milestones.filter { it.startsWith("$id:") }.toSet(); val m1 = after.milestones.filter { it.startsWith("$id:") }.toSet()
            for (k in m1 - m0) out += pending(s.fid, opMilestone(k, true))
            for (k in m0 - m1) out += pending(s.fid, opMilestone(k, false))
        }
        return out
    }

    /** Applies changes from the other phones to [d] (for the shared baby [babyId] only). */
    fun apply(d: BabyData, babyId: String, ops: List<JSONObject>): BabyData {
        var babies = d.babies; val entries = d.entries.associateBy { it.id }.toMutableMap(); var milestones = d.milestones
        for (op in ops) when (op.optString("t")) {
            "baby" -> if (op.optString("id") == babyId) {
                val b = BabyLog.Baby(babyId, BabyLog.cleanText(op.optString("name"), 40), op.optString("birth").takeIf { Regex("""\d{4}-\d{2}-\d{2}""").matches(it) } ?: continue,
                    BabyLog.Sex.values().firstOrNull { it.name == op.optString("sex") } ?: BabyLog.Sex.UNSET)
                babies = if (babies.any { it.id == babyId }) babies.map { if (it.id == babyId) b else it } else (babies + b).take(BabyLog.MAX_BABIES)
            }
            "put" -> BabyLog.parse(op.optString("e")).firstOrNull()?.takeIf { it.babyId == babyId }?.let { entries[it.id] = it }
            "del" -> entries[op.optString("id")]?.takeIf { it.babyId == babyId }?.let { entries.remove(it.id) }
            "ms" -> op.optString("k").takeIf { it.startsWith("$babyId:") }?.let { k -> milestones = if (op.optBoolean("on")) milestones + k else milestones - k }
        }
        return d.copy(babies = babies, entries = entries.values.sortedBy { it.start }, milestones = milestones)
    }

    /** Packs ops into events of a few kilobytes each, in order. */
    fun pack(ops: List<Pending>): List<List<Pending>> {
        val out = mutableListOf<List<Pending>>(); var cur = mutableListOf<Pending>(); var size = 0
        for (p in ops) {
            if (cur.isNotEmpty() && size + p.op.length > EVENT_PLAIN_MAX) { out += cur; cur = mutableListOf(); size = 0 }
            cur += p; size += p.op.length + 1
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    fun sealEvent(keys: Vault.FamilyKeys, ops: List<String>): ByteArray {
        val json = JSONObject().put("v", 1).put("ops", JSONArray(ops.map { JSONObject(it) })).toString()
        return Vault.seal(keys.key, Vault.gzip(json.toByteArray(Charsets.UTF_8)), "holysteps-family-v1:${keys.fid}")
    }

    fun openEvent(keys: Vault.FamilyKeys, blob: ByteArray): List<JSONObject>? {
        val plain = Vault.open(keys.key, blob, "holysteps-family-v1:${keys.fid}")?.let { Vault.gunzip(it, 1_000_000) } ?: return null
        val a = runCatching { JSONObject(String(plain, Charsets.UTF_8)).optJSONArray("ops") }.getOrNull() ?: return null
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    private fun keysOf(s: Share): Vault.FamilyKeys? = Vault.unwrap(s.wrappedInvite)?.let { Vault.familyFromInvite(it) }

    /** The invite code for a shared baby (to add another phone). */
    fun invite(d: BabyData, babyId: String): String? = d.shareOf(babyId)?.let { s -> Vault.unwrap(s.wrappedInvite) }

    // ── Starting, joining and leaving ───────────────────────────────────────

    /** Shares [babyId]: makes a new family and sends the baby and everything logged so far. Returns the invite code. */
    suspend fun start(ctx: Context, babyId: String): Result<String> {
        val keys = Vault.newFamily()
        val wrapped = Vault.wrap(keys.invite) ?: return Result.failure(IllegalStateException("This phone couldn't store the share key securely."))
        BabyStore.update(ctx, remote = true) { d ->
            val baby = d.babies.firstOrNull { it.id == babyId } ?: return@update d
            val ops = buildList {
                add(pending(keys.fid, opBaby(baby)))
                d.entries.filter { it.babyId == babyId }.forEach { add(pending(keys.fid, opPut(it))) }
                d.milestones.filter { it.startsWith("$babyId:") }.forEach { add(pending(keys.fid, opMilestone(it, true))) }
            }
            d.copy(shares = d.shares.filterNot { it.babyId == babyId } + Share(babyId, keys.fid, wrapped, 0L, System.currentTimeMillis()), outbox = d.outbox + ops)
        }
        schedule(ctx)
        val r = sync(ctx)
        return if (r.isSuccess) Result.success(keys.invite) else Result.failure(r.exceptionOrNull() ?: IllegalStateException("Couldn't share yet."))
    }

    /** Joins a baby shared by someone else with their invite code. */
    suspend fun join(ctx: Context, inviteInput: String): Result<String> = withContext(Dispatchers.IO) {
        val keys = Vault.familyFromInvite(inviteInput) ?: return@withContext Result.failure(IllegalArgumentException("That isn't a complete invite code."))
        val current = BabyStore.current(ctx)
        if (current.shares.any { it.fid == keys.fid }) return@withContext Result.failure(IllegalStateException("This baby is already shared on this phone."))
        val wrapped = Vault.wrap(keys.invite) ?: return@withContext Result.failure(IllegalStateException("This phone couldn't store the share key securely."))
        val ops = mutableListOf<JSONObject>(); var since = 0L
        while (true) {
            val r = Vault.request("GET", "/family/${keys.fid}/events?since=$since", mapOf("X-Family-Auth" to keys.secret))
            if (r.code == 404) return@withContext Result.failure(IllegalStateException("Nothing is shared with that code. Check it, or ask for a new one."))
            if (!r.ok) return@withContext Result.failure(IllegalStateException(r.error()))
            val page = JSONObject(r.text())
            val events = page.optJSONArray("events") ?: JSONArray()
            for (i in 0 until events.length()) {
                val e = events.getJSONObject(i)
                since = maxOf(since, e.optLong("seq"))
                openEvent(keys, android.util.Base64.decode(e.optString("data"), android.util.Base64.NO_WRAP))?.let { ops += it }
            }
            if (!page.optBoolean("more")) break
        }
        val babyId = ops.lastOrNull { it.optString("t") == "baby" }?.optString("id")?.takeIf { Regex("[A-Za-z0-9]{1,24}").matches(it) }
            ?: return@withContext Result.failure(IllegalStateException("That code couldn't be opened. Ask for the invite again."))
        if (current.babies.size >= BabyLog.MAX_BABIES && current.babies.none { it.id == babyId })
            return@withContext Result.failure(IllegalStateException("This phone already has ${BabyLog.MAX_BABIES} babies. Remove one first."))
        BabyStore.update(ctx, remote = true) { d ->
            apply(d, babyId, ops).let { it.copy(shares = it.shares.filterNot { s -> s.babyId == babyId } + Share(babyId, keys.fid, wrapped, since, System.currentTimeMillis()), selected = babyId) }
        }
        schedule(ctx)
        Result.success(babyId)
    }

    /** Stops sharing on this phone (the baby and its log stay here), or for everyone (the shared log is deleted). */
    suspend fun leave(ctx: Context, babyId: String, forEveryone: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val s = BabyStore.current(ctx).shareOf(babyId) ?: return@withContext Result.success(Unit)
        if (forEveryone) {
            val keys = keysOf(s)
            if (keys != null) {
                val r = Vault.request("DELETE", "/family/${keys.fid}", mapOf("X-Family-Auth" to keys.secret))
                if (!r.ok && r.code != 404) return@withContext Result.failure(IllegalStateException(r.error()))
            }
        }
        BabyStore.update(ctx, remote = true) { d -> d.copy(shares = d.shares.filterNot { it.babyId == babyId }, outbox = d.outbox.filterNot { it.fid == s.fid }) }
        Result.success(Unit)
    }

    // ── Sync ────────────────────────────────────────────────────────────────

    /** Sends what's waiting and reads what's new, for every shared baby. */
    suspend fun sync(ctx: Context): Result<Unit> = lock.withLock {
        withContext(Dispatchers.IO) {
            val start = BabyStore.current(ctx)
            if (start.shares.isEmpty()) return@withContext Result.success(Unit)
            _syncing.value = true
            var problem: String? = null
            for (s in start.shares) {
                val keys = keysOf(s) ?: continue
                // 1. Send.
                val waiting = BabyStore.current(ctx).outbox.filter { it.fid == s.fid }
                for (batch in pack(waiting)) {
                    val r = Vault.request("POST", "/family/${keys.fid}/events", mapOf("X-Family-Auth" to keys.secret), sealEvent(keys, batch.map { it.op }))
                    if (r.code == 404 && s.lastSeq > 0) { problem = ended(ctx, s); break }
                    if (!r.ok) { problem = r.error(); break }
                    val sent = batch.map { it.oid }.toSet()
                    BabyStore.update(ctx, remote = true) { d -> d.copy(outbox = d.outbox.filterNot { it.fid == s.fid && it.oid in sent }) }
                }
                if (problem != null) continue
                // 2. Read.
                var since = BabyStore.current(ctx).shareOf(s.babyId)?.lastSeq ?: continue
                while (true) {
                    val r = Vault.request("GET", "/family/${keys.fid}/events?since=$since", mapOf("X-Family-Auth" to keys.secret))
                    if (r.code == 404) { problem = ended(ctx, s); break }
                    if (!r.ok) { problem = r.error(); break }
                    val page = runCatching { JSONObject(r.text()) }.getOrNull() ?: break
                    val events = page.optJSONArray("events") ?: JSONArray()
                    val ops = mutableListOf<JSONObject>(); var max = since
                    for (i in 0 until events.length()) {
                        val e = events.getJSONObject(i)
                        max = maxOf(max, e.optLong("seq"))
                        openEvent(keys, android.util.Base64.decode(e.optString("data"), android.util.Base64.NO_WRAP))?.let { ops += it }
                    }
                    if (max > since) {
                        val upTo = max
                        BabyStore.update(ctx, remote = true) { d ->
                            apply(d, s.babyId, ops).let { it.copy(shares = it.shares.map { x -> if (x.fid == s.fid) x.copy(lastSeq = upTo) else x }) }
                        }
                        since = max
                    }
                    if (!page.optBoolean("more")) break
                }
            }
            _syncing.value = false
            _message.value = problem ?: ""
            if (problem == null) Result.success(Unit) else Result.failure(IllegalStateException(problem))
        }
    }

    private suspend fun ended(ctx: Context, s: Share): String {
        BabyStore.update(ctx, remote = true) { d -> d.copy(shares = d.shares.filterNot { it.fid == s.fid }, outbox = d.outbox.filterNot { it.fid == s.fid }) }
        return "Sharing was turned off from another phone. Everything logged so far stays on this phone."
    }

    /** Sync a moment after a local change (several quick taps become one sync). */
    fun syncSoon(ctx: Context) {
        val app = ctx.applicationContext
        soon?.cancel()
        soon = scope.launch { delay(2_000); runCatching { sync(app) } }
    }

    /** Every 15 minutes in the background while any baby is shared. */
    fun schedule(ctx: Context) {
        runCatching {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<BabyShareWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
        }
    }
}

class BabyShareWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (BabyStore.current(applicationContext).shares.isEmpty()) {
            runCatching { WorkManager.getInstance(applicationContext).cancelUniqueWork("holysteps_baby_share") }
            return Result.success()
        }
        return if (BabyShare.sync(applicationContext).isSuccess) Result.success() else Result.retry()
    }
}
