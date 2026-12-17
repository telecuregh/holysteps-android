package com.holysteps.app.data.relay

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Closing a group's old mailbox after a rekey, so the old invite stops working (shared spec "Invite revocation on
 * removal", owner decision Dec 17 2026).
 *
 * - The phone that opens a group mailbox (create, rekey) makes a random owner close cap `oc` for it, sends it with
 *   `open` (the server keeps only its hash) and keeps it here, sealed. Members never get it, so only that phone can close.
 * - After a rekey, the old mailbox is closed once every remaining member the new key was wrapped to has posted their
 *   card in the NEW mailbox (each member re-sends its card right after taking the rekey, so a signed card there proves
 *   the rekey reached them), or once [GRACE_MS] (the relay's 7-day item lifetime: the rekey messages are gone by then
 *   anyway) has passed, whichever comes first. Members who were offline keep getting the move until then.
 * - If closing fails (offline), the record stays and the next sync tries again. A mailbox that is already gone counts
 *   as closed.
 * Joining with the old code afterwards finds no mailbox, and the app says "That invite no longer works."
 */
object RelayClose {
    const val GRACE_MS = 7L * 86_400_000L
    private const val FILE = "hs_relay_close"

    /** One old mailbox waiting to be closed: its id and write cap (kept so it closes even after the group is gone). */
    data class Pending(val gid: String, val epoch: Int, val mb: String, val w: String, val oc: String, val waiting: Set<String>, val until: Long) {
        fun toJson(): JSONObject = JSONObject().put("gid", gid).put("epoch", epoch).put("mb", mb).put("w", w).put("oc", oc)
            .put("waiting", JSONArray(waiting.toList())).put("until", until)

        companion object {
            fun fromJson(j: JSONObject): Pending? {
                val a = j.optJSONArray("waiting") ?: JSONArray()
                val p = Pending(j.optString("gid"), j.optInt("epoch"), j.optString("mb"), j.optString("w"), j.optString("oc"),
                    (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet(), j.optLong("until"))
                return p.takeIf { it.gid.isNotBlank() && it.mb.isNotBlank() && it.w.isNotBlank() && it.oc.isNotBlank() }
            }
        }
    }

    // ── Pure rules (unit-tested) ──

    /** A remaining member's signed card arrived in a newer mailbox of the group: they have the new key. */
    fun afterCards(p: Pending, cardsFrom: Set<String>): Pending = p.copy(waiting = p.waiting - cardsFrom)

    /** Close now: everyone the key was wrapped to has moved, or the grace period is over. */
    fun due(p: Pending, now: Long): Boolean = p.waiting.isEmpty() || now >= p.until

    fun newCap(): String = RelayCrypto.b64u(com.holysteps.app.data.Vault.randomBytes(32))

    // ── Sealed store ──

    private fun p(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)

    /** The owner close cap of the mailbox of [gid] at [epoch], if this phone opened it. */
    fun cap(ctx: Context, gid: String, epoch: Int): String? = p(ctx).getString("c:$gid:$epoch", null)

    /** The close cap for a mailbox this phone is about to open (made once, kept). */
    @Synchronized fun capFor(ctx: Context, gid: String, epoch: Int): String =
        cap(ctx, gid, epoch) ?: newCap().also { p(ctx).edit().putString("c:$gid:$epoch", it).commit() }

    @Synchronized fun dropCaps(ctx: Context, gid: String) {
        val e = p(ctx).edit()
        p(ctx).all.keys.filter { it.startsWith("c:$gid:") }.forEach { e.remove(it) }
        e.commit()
    }

    @Synchronized fun add(ctx: Context, pending: Pending) {
        p(ctx).edit().putString("p:${pending.gid}:${pending.epoch}", pending.toJson().toString()).commit()
    }

    @Synchronized fun all(ctx: Context): List<Pending> = p(ctx).all.entries.filter { it.key.startsWith("p:") }
        .mapNotNull { (_, v) -> runCatching { Pending.fromJson(JSONObject(v as String)) }.getOrNull() }

    @Synchronized fun save(ctx: Context, pending: Pending) = add(ctx, pending)

    @Synchronized fun done(ctx: Context, pending: Pending) {
        p(ctx).edit().remove("p:${pending.gid}:${pending.epoch}").remove("c:${pending.gid}:${pending.epoch}").commit()
    }

    /** Records the cards that arrived for [gid] (from its current mailbox at [epoch]) against older pending closes. */
    fun onCards(ctx: Context, gid: String, epoch: Int, cardsFrom: Set<String>) {
        if (cardsFrom.isEmpty()) return
        for (x in all(ctx)) if (x.gid == gid && x.epoch < epoch) {
            val y = afterCards(x, cardsFrom)
            if (y != x) save(ctx, y)
        }
    }

    /** Closes every due old mailbox (of [gid], or of all groups). Failures stay queued for the next sync. */
    suspend fun closeDue(ctx: Context, gid: String? = null, now: Long = System.currentTimeMillis()) {
        for (x in all(ctx)) {
            if (gid != null && x.gid != gid) continue
            if (!due(x, now)) continue
            try {
                RelayApi.close(x.mb, x.oc)
                done(ctx, x)
            } catch (e: RelayApi.RelayError) {
                if (e.code == 404 || e.code == 410) done(ctx, x)   // already closed or gone
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { /* offline: next sync */ }
        }
    }
}
