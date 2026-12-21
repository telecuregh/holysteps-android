package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/**
 * What used to be the account document, now kept only on this phone, sealed (local-only decisions 1 and 2): the display
 * name, the duel rating, the free week and each plan's end. The plans come from Google Play (checked on this phone,
 * [EntStore]), from member passes, and from a grant on the HolySteps account ([AccountPass]: the admin console or a
 * license code), each kept in its own map so one source never overwrites another.
 *
 * The app's plan logic reads it as before, as a [PublicUserDoc] (AppViewModel follows [flow]).
 */
object LocalAccount {
    private const val FILE = "hs_local_account"
    private const val K = "doc"
    private val state = MutableStateFlow<PublicUserDoc?>(null)

    data class Snapshot(
        val displayName: String = "",
        val duelRating: Int = 1000,
        val trialUsedAt: Long = 0L,
        /** Plan key → end (ms) from each source. The plan's end is the latest of them. */
        val play: Map<String, Long> = emptyMap(),
        val passes: Map<String, Long> = emptyMap(),
        val local: Map<String, Long> = emptyMap(),
        val renews: Map<String, Boolean> = emptyMap(),
        /** Plans granted to the HolySteps account (admin console or a license code; AccountPass). Never a purchase. */
        val account: Map<String, Long> = emptyMap(),
        val cleared: Set<String> = emptySet(),
    ) {
        fun toJson(): JSONObject = JSONObject().put("name", displayName).put("rating", duelRating).put("trial", trialUsedAt)
            .put("play", JSONObject(play as Map<*, *>)).put("passes", JSONObject(passes as Map<*, *>)).put("local", JSONObject(local as Map<*, *>))
            .put("renews", JSONObject(renews as Map<*, *>)).put("account", JSONObject(account as Map<*, *>))
            .put("cleared", org.json.JSONArray(cleared.toList()))

        // Persist explicit losses separately. A missing field on a fresh read is not a revocation.
        fun after(previous: Snapshot): Snapshot = copy(cleared = Plan.entries.filter {
            end(it) == 0L && (previous.end(it) > 0L || it.key in previous.cleared)
        }.map { it.key }.toSet())

        private fun reportedEnd(plan: Plan) = if (plan.key in cleared && end(plan) == 0L) 1L else end(plan)

        fun end(p: Plan): Long = maxOf(maxOf(play[p.key] ?: 0L, passes[p.key] ?: 0L), maxOf(local[p.key] ?: 0L, account[p.key] ?: 0L))

        fun toDoc(): PublicUserDoc = PublicUserDoc(
            displayName = displayName, duelRating = duelRating, trialUsedAt = trialUsedAt,
            faithEndsAt = reportedEnd(Plan.FAITH), fitnessEndsAt = reportedEnd(Plan.FITNESS), cycleEndsAt = reportedEnd(Plan.CYCLE), wellnessEndsAt = reportedEnd(Plan.WELLNESS),
            playEnds = play.mapValues { it.value }, renewsPlans = renews.filterValues { it }.mapValues { true },
        )

        companion object {
            private fun longs(o: JSONObject?) = o?.keys()?.asSequence()?.associateWith { o.optLong(it) }.orEmpty()
            fun fromJson(j: JSONObject) = Snapshot(j.optString("name"), j.optInt("rating", 1000), j.optLong("trial"),
                longs(j.optJSONObject("play")), longs(j.optJSONObject("passes")), longs(j.optJSONObject("local")),
                j.optJSONObject("renews")?.let { o -> o.keys().asSequence().associateWith { o.optBoolean(it) } }.orEmpty(),
                longs(j.optJSONObject("account")), j.optJSONArray("cleared")?.let { a ->
                    (0 until a.length()).map { a.optString(it) }.toSet()
                }.orEmpty())
        }
    }

    private fun prefs(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)

    @Synchronized fun read(ctx: Context): Snapshot =
        runCatching { Snapshot.fromJson(JSONObject(prefs(ctx).getString(K, null) ?: "{}")) }.getOrDefault(Snapshot())

    @Synchronized fun update(ctx: Context, change: (Snapshot) -> Snapshot): Snapshot {
        val before = read(ctx)
        val next = change(before).after(before)
        prefs(ctx).edit().putString(K, next.toJson().toString()).commit()
        state.value = next.toDoc()
        return next
    }

    fun flow(ctx: Context): StateFlow<PublicUserDoc?> {
        if (state.value == null) state.value = read(ctx).toDoc()
        return state
    }

    fun setProfile(ctx: Context, name: String, rating: Int) {
        val s = read(ctx)
        if (s.displayName == name && s.duelRating == rating) return
        update(ctx) { it.copy(displayName = name, duelRating = rating) }
    }

    /** The free week, once per phone, kept on the phone (no server keeps who had one). */
    fun startFreeWeek(ctx: Context, now: Long): Boolean {
        if (read(ctx).trialUsedAt > 0L) return false
        val end = now + 7L * 86_400_000L
        update(ctx) { s -> s.copy(trialUsedAt = now, local = Plan.entries.associate { it.key to maxOf(s.local[it.key] ?: 0L, end) }) }
        return true
    }
}
