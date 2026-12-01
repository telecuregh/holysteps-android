package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps every member's part of a group mission current even when HolySteps is closed. The app notes each mission
 * this person walks for (group, start day, name, sharing); the background step worker, which already wakes about
 * every 15 minutes, then adds up this phone's steps since each mission started (steps the app has counted, plus any
 * the worker counted since) and sends the total, only when it changed. So nobody's walking is missed because they
 * didn't open the app.
 */
object MissionBackgroundSync {
    private const val PREFS = "mission_sync"
    private const val K_LIST = "missions"
    private const val K_SENT = "sent_"

    data class Mission(val groupId: String, val start: String, val name: String, val shared: Boolean)

    /** Called by the app whenever it syncs a mission, so the worker knows what to keep current. */
    fun remember(ctx: Context, m: Mission) {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val list = load(ctx).filter { it.groupId != m.groupId } + m
        val arr = JSONArray()
        list.takeLast(20).forEach { arr.put(JSONObject().put("g", it.groupId).put("s", it.start).put("n", it.name).put("sh", it.shared)) }
        p.edit().putString(K_LIST, arr.toString()).apply()
    }

    fun forget(ctx: Context, groupId: String) {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val arr = JSONArray()
        load(ctx).filter { it.groupId != groupId }.forEach { arr.put(JSONObject().put("g", it.groupId).put("s", it.start).put("n", it.name).put("sh", it.shared)) }
        p.edit().putString(K_LIST, arr.toString()).remove(K_SENT + groupId).apply()
    }

    fun load(ctx: Context): List<Mission> = runCatching {
        val raw = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(K_LIST, "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i -> arr.getJSONObject(i).let { Mission(it.getString("g"), it.getString("s"), it.optString("n"), it.optBoolean("sh")) } }
    }.getOrDefault(emptyList())

    /** Steps per day on this phone: what the app has counted, plus what the background worker counted since. */
    internal fun stepsByDay(history: Map<String, Int>, lastStepDate: String, todaySteps: Int, ledger: Map<String, Int>, today: String): Map<String, Int> {
        val days = history.toMutableMap()
        if (lastStepDate == today) days[today] = maxOf(days[today] ?: 0, todaySteps)
        for ((d, n) in ledger) days[d] = (days[d] ?: 0) + n
        return days
    }

    internal fun stepsSince(start: String, byDay: Map<String, Int>, today: String): Long =
        if (start.isBlank() || start > today) 0L
        else byDay.filter { (d, _) -> d >= start && d <= today }.values.sumOf { it.coerceIn(0, StepRules.DAY_MAX).toLong() }

    /** Steps per day that count in groups (GroupSteps): what the app and the background worker measured for this account. */
    internal suspend fun readByDay(ctx: Context): Map<String, Int> {
        val prefs = ctx.holyDataStore.data.first()
        val days = stepsByDay(
            history = parseStepHistory(prefs[PrefKeys.STEP_HISTORY] ?: ""),
            lastStepDate = prefs[PrefKeys.LAST_STEP_DATE] ?: "",
            todaySteps = prefs[PrefKeys.TODAY_STEPS] ?: 0,
            ledger = parseStepLedger(prefs[PrefKeys.BG_STEP_LEDGER] ?: ""),
            today = todayString()
        )
        return GroupSteps.counted(days, parseStepHistory(prefs[PrefKeys.UNCOUNTED_STEPS] ?: ""))
    }

    /** Run by the background step worker, and every minute or so by a walk in progress. Quiet on any failure: the
     *  next run tries again. */
    /** [todayFloor]: today's steps from a ring or watch (read by the background worker); today counts at least that. */
    suspend fun run(ctx: Context, todayFloor: Int = 0) {
        // A modified app doesn't get to post group scores.
        if (AppIntegrity.tampered) return
        val missions = load(ctx)
        if (missions.isEmpty()) return
        val uid = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull() ?: return
        val today = todayString()
        val byDay = readByDay(ctx).toMutableMap()
        if (todayFloor > (byDay[today] ?: 0)) byDay[today] = todayFloor
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
        for (m in missions) {
            val counted = stepsSince(m.start, byDay, today)
            // Never more than the rules take for the days since the mission began, and signed when this phone holds a
            // key (StepTrust). Sent again only when what would be sent has changed.
            if (p.getLong(K_SENT + m.groupId, -1L) == StepTrust.clip(ctx, counted, m.start, StepTrust.MISSION_DAYS, StepTrust.key(ctx) != null)) continue
            try {
                val sent = StepTrust.send(ctx) { signed ->
                    val steps = StepTrust.clip(ctx, counted, m.start, StepTrust.MISSION_DAYS, signed)
                    val row = mapOf("displayName" to m.name.take(100), "steps" to steps, "start" to m.start, "shared" to true)
                    val sig = if (signed) StepTrust.sign(ctx, StepTrust.missionPayload(m.groupId, m.start, steps)) else null
                    db.collection("faithLeagues").document(m.groupId).collection("missionSteps").document(uid)
                        .set(if (sig == null) row else row + ("sig" to sig)).await()
                    steps
                }
                p.edit().putLong(K_SENT + m.groupId, sent).apply()
            } catch (e: Exception) {
                val denied = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code ==
                    com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                // Left the group, or the mission changed: stop sending for it until the app notes it again.
                if (denied) forget(ctx, m.groupId)
            }
        }
    }
}
