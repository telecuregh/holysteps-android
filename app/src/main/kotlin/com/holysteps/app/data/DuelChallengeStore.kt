package com.holysteps.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * One challenge this phone knows about (contract 4.6). Kept only on the phone, in the encrypted backup (it holds the
 * author tokens). Never in logs, never sent to the server. No account id, email or IP is ever part of it.
 */
data class DcEntry(
    val cid: String, val code: String, val mode: String, val pv: Int = DuelChallenge.POOL_VERSION, val max: Int = 0, val exp: Long = 0L,
    val host: Boolean = false, val creatorToken: String = "", val playerToken: String = "", val myPid: String = "",
    val name: String = "", val status: String = DuelChallengeStore.OPEN,
    val myS: Int? = null, val myMs: Long? = null, val myC: Int? = null,
    val roundsDone: Int = 0, val answers: List<DcAnswer> = emptyList(), val addedAt: Long = 0L,
) {
    val played: Boolean get() = status == DuelChallengeStore.PLAYED || status == DuelChallengeStore.QUEUED
}

object DuelChallengeStore {
    /** Opened (or made) and not played yet. */
    const val OPEN = "open"
    /** The link was opened with no network: only the code is known; the screen retries (6.4). */
    const val PENDING = "pending"
    /** Play was tapped; some rounds are done. */
    const val PLAYING = "playing"
    /** All rounds done, the result is on its way (offline queue). */
    const val QUEUED = "queued"
    /** The result is posted. */
    const val PLAYED = "played"
    /** The result was saved here but the challenge closed before it could post. */
    const val NOT_POSTED = "notPosted"

    const val FILE = "hs_duel_challenges"
    private const val K_LIST = "list"
    private const val K_NAME = "lastName"
    private const val K_CREATED = "created"
    private const val DAY = 86_400_000L

    // ── Pure rules (tested without Android) ──────────────────────────────────

    /** Entries are removed 3 days after `exp`; a pending one (no `exp` yet) after 7 days. At most 30, newest first. */
    fun normalize(list: List<DcEntry>, now: Long): List<DcEntry> =
        list.filter { e -> if (e.exp > 0L) now <= e.exp + 3 * DAY else now - e.addedAt <= 7 * DAY }
            .sortedByDescending { it.addedAt }.distinctBy { it.cid }.take(DuelChallenge.STORE_MAX)

    fun upsert(list: List<DcEntry>, e: DcEntry, now: Long): List<DcEntry> = normalize(list.filter { it.cid != e.cid } + e, now)

    fun forget(list: List<DcEntry>, cid: String): List<DcEntry> = list.filter { it.cid != cid }

    /** The 6.1 caps: 5 made in the last 24 hours, and 10 open at once. */
    fun createdCount(times: List<Long>, now: Long): Int = times.count { now - it < DAY }

    fun openHosted(list: List<DcEntry>, now: Long): Int = list.count { it.host && it.exp > now }

    /** Null when a new challenge may be made, else the number to show in the message ("You have {n} open challenges"). */
    fun createBlockedBy(list: List<DcEntry>, times: List<Long>, now: Long): Int? {
        val open = openHosted(list, now)
        return if (open >= DuelChallenge.MAX_OPEN || createdCount(times, now) >= DuelChallenge.MAX_CREATED_PER_DAY) open.coerceAtLeast(1) else null
    }

    fun toJson(e: DcEntry): JSONObject = JSONObject().put("cid", e.cid).put("code", e.code).put("mode", e.mode).put("pv", e.pv).put("max", e.max)
        .put("exp", e.exp).put("host", e.host).put("creatorToken", e.creatorToken).put("playerToken", e.playerToken).put("myPid", e.myPid)
        .put("name", e.name).put("status", e.status).put("roundsDone", e.roundsDone).put("addedAt", e.addedAt).apply {
            e.myS?.let { put("myS", it) }; e.myMs?.let { put("myMs", it) }; e.myC?.let { put("myC", it) }
            put("answers", JSONArray().also { a -> e.answers.forEach { a.put(JSONObject().put("c", it.c).put("ms", it.ms).put("p", it.p)) } })
        }

    fun fromJson(o: JSONObject): DcEntry? {
        val code = o.optString("code")
        if (!DuelChallenge.isValidCode(code)) return null
        val a = o.optJSONArray("answers")
        return DcEntry(
            cid = o.optString("cid").ifEmpty { DuelChallenge.cid(code) }, code = code, mode = o.optString("mode", "mix"), pv = o.optInt("pv", 1),
            max = o.optInt("max"), exp = o.optLong("exp"), host = o.optBoolean("host"), creatorToken = o.optString("creatorToken"),
            playerToken = o.optString("playerToken"), myPid = o.optString("myPid"), name = o.optString("name"), status = o.optString("status", OPEN),
            myS = if (o.has("myS")) o.optInt("myS") else null, myMs = if (o.has("myMs")) o.optLong("myMs") else null,
            myC = if (o.has("myC")) o.optInt("myC") else null, roundsDone = o.optInt("roundsDone"),
            answers = if (a == null) emptyList() else List(a.length()) { i -> a.getJSONObject(i).let { DcAnswer(it.optInt("c"), it.optLong("ms"), it.optInt("p")) } },
            addedAt = o.optLong("addedAt"),
        )
    }

    fun parse(json: String?): List<DcEntry> = runCatching {
        val a = JSONArray(json ?: "[]")
        (0 until a.length()).mapNotNull { fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun serialize(list: List<DcEntry>): String = JSONArray().also { a -> list.forEach { a.put(toJson(it)) } }.toString()

    // ── On the phone ─────────────────────────────────────────────────────────

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun now() = runCatching { PlanClock.now() }.getOrDefault(System.currentTimeMillis())

    @Synchronized fun list(ctx: Context): List<DcEntry> = normalize(parse(prefs(ctx).getString(K_LIST, null)), now())

    @Synchronized fun get(ctx: Context, cid: String): DcEntry? = list(ctx).firstOrNull { it.cid == cid }

    @Synchronized fun put(ctx: Context, e: DcEntry) {
        prefs(ctx).edit().putString(K_LIST, serialize(upsert(parse(prefs(ctx).getString(K_LIST, null)), e, now()))).apply()
    }

    @Synchronized fun forget(ctx: Context, cid: String) {
        prefs(ctx).edit().putString(K_LIST, serialize(forget(parse(prefs(ctx).getString(K_LIST, null)), cid))).apply()
    }

    fun lastName(ctx: Context): String = prefs(ctx).getString(K_NAME, "").orEmpty()
    fun setLastName(ctx: Context, name: String) { prefs(ctx).edit().putString(K_NAME, DuelChallenge.clipName(name)).apply() }

    /** Times (ms) this phone made a challenge in the last 24 hours. */
    fun createdTimes(ctx: Context): List<Long> = runCatching {
        val a = JSONArray(prefs(ctx).getString(K_CREATED, "[]")); (0 until a.length()).map { a.getLong(it) }
    }.getOrDefault(emptyList()).filter { now() - it < DAY }

    fun noteCreated(ctx: Context) {
        val t = createdTimes(ctx) + now()
        prefs(ctx).edit().putString(K_CREATED, JSONArray(t).toString()).apply()
    }

    fun clear(ctx: Context) { prefs(ctx).edit().clear().apply() }
}

/** The frozen pool, read once from assets/duel_pool_v1.json (bundled byte for byte; DuelChallengeTest checks its hash). */
object DuelPoolAsset {
    @Volatile private var cache: DcPool? = null
    fun get(ctx: Context): DcPool? = cache ?: runCatching {
        DuelChallenge.parsePool(ctx.applicationContext.assets.open(DuelChallenge.POOL_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() })
    }.getOrNull()?.also { cache = it }
}
