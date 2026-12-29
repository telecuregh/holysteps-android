package com.holysteps.app.data

import android.content.Context
import com.holysteps.app.data.net.Net
import com.holysteps.app.firebase.LicenseRedeemResult
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/**
 * Plans, checked on this phone (local-only decision 1; server src/localOnly/subVerify.ts and pass.ts). The server keeps
 * no subscription record of any kind:
 *
 * - **Google Play.** Play Billing on the phone says what this Google account owns. After a purchase and once a day the
 *   purchase token goes to `POST v2/sub/google`, which asks Google live and answers {entitled, plans, expires, seats,
 *   pass, ownerCert?}, keeping nothing. When live checks aren't set up on the server (503 not_configured) or the phone is
 *   offline, a plan Play lists as purchased stays on for [OFFLINE_GRACE_MS] past the last answer: a paying person is
 *   never locked out by a bad connection.
 * - **Family and Couple (decision 5).** The payer's phone holds the owner certificate the server signs (seats, plans,
 *   end, and this phone's public key). It signs a member grant per seat with its own P-256 key, at most 8 days ahead,
 *   and hands it to the member over the member's seat mailbox (end-to-end encrypted relay), renewing it while the plan
 *   runs. The member's phone shows (certificate, grant) to `POST v2/sub/member` and gets an ordinary pass; nothing is
 *   stored.
 *
 * Nothing sent carries an account, a uid or a device id; the Play purchase is not tied to any account id.
 */
object EntStore {
    private const val FILE = "hs_entitlements"
    /** Grace for a plan Play still lists when Google couldn't be asked (offline, server busy, checks not set up). */
    const val OFFLINE_GRACE_MS = 3L * 86_400_000L
    const val GRANT_MS = 8L * 86_400_000L - 3_600_000L

    private fun p(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)

    // ── Google Play ─────────────────────────────────────────────────────────

    /** One Play purchase as Play Billing lists it. [sigOk]: its signature checks out with the app's Play key. */
    data class PlayOwned(val productId: String, val token: String, val autoRenewing: Boolean, val sigOk: Boolean = false, val cachedUntil: Long = 0L)

    /** Google's live answer for one purchase. [onDevice]: the server's live check isn't set up (503 not_configured). */
    data class Answer(val entitled: Boolean, val expires: Long, val seats: Int = 1, val pass: String? = null, val passExp: Long = 0L,
                      val ownerCert: String? = null, val onDevice: Boolean = false, val renewing: Boolean? = null)

    /** What a purchase's end is, and what to remember about it. */
    data class PlayState(val ends: Map<String, Long>, val confirmed: Map<String, Long>, val firstSeen: Map<String, Long>, val tokenEnds: Map<String, Long>)

    /**
     * Pure (tested): each plan's end from Play's list and the server's answers (null = couldn't ask).
     *  - Google answers entitled → its expiry (remembered as confirmed). The online answer always wins.
     *  - Google answers not entitled (expired, refunded, revoked) → 0 now, and the confirmed expiry is forgotten.
     *  - Couldn't ask (offline, server down) → the last confirmed expiry + [OFFLINE_GRACE_MS]; a purchase never yet
     *    confirmed counts only with a good signature, for [OFFLINE_GRACE_MS] from when this phone first saw it.
     *  - Live checks not set up on the server → a good signature counts until the next check + grace; a bad or
     *    missing signature counts for nothing.
     * [now] is PlanClock time, which never runs backwards.
     */
    fun playEnds(owned: List<PlayOwned>, answers: Map<String, Answer?>, confirmed: Map<String, Long>, firstSeen: Map<String, Long>,
                 now: Long, plansOf: (String) -> Set<Plan>): PlayState {
        val out = HashMap<String, Long>()
        val conf = HashMap<String, Long>()
        val seen = HashMap<String, Long>()
        val tokenEnds = HashMap<String, Long>()
        for (o in owned) {
            val a = answers[o.token]?.takeUnless { it.entitled && !it.onDevice && it.expires <= 0L }
            val first = firstSeen[o.token]?.takeIf { it in 1..now } ?: now
            // A signed receipt can outlive a refund. Remember the denial until Google confirms access again.
            val denied = if (a == null || a.onDevice) firstSeen[o.token] == -1L else !a.entitled || a.expires <= now
            seen[o.token] = if (denied) -1L else first
            val end = when {
                denied -> 0L
                a == null -> confirmed[o.token]?.let { it + OFFLINE_GRACE_MS } ?: if (o.sigOk) first + OFFLINE_GRACE_MS else o.cachedUntil
                a.onDevice -> maxOf(confirmed[o.token] ?: 0L, if (o.sigOk) now + OFFLINE_GRACE_MS else o.cachedUntil)
                else -> a.expires.also { conf[o.token] = it }
            }
            if (a == null || a.onDevice) confirmed[o.token]?.let { conf[o.token] = it }
            tokenEnds[o.token] = end
            for (pl in plansOf(o.productId)) out[pl.key] = maxOf(out[pl.key] ?: 0L, end)
        }
        return PlayState(out, conf, seen, tokenEnds)
    }

    // A pair belongs to a specific Play receipt. A different purchase never inherits it.
    fun chosenPair(ctx: Context, token: String): Set<Plan> {
        val pref = p(ctx)
        if (token.isBlank() || pref.getString("pairToken", null) != token) return emptySet()
        val keys = pref.getString("pairKeys", null)?.split(",").orEmpty()
        return Plan.entries.filter { it.key in keys }.toSet().takeIf { it.size == 2 }.orEmpty()
    }
    fun rememberPair(ctx: Context, token: String, picked: Set<Plan>) {
        if (token.isBlank() || picked.size != 2) return
        p(ctx).edit().putString("pairToken", token)
            .putString("pairKeys", Choose2Picker.keys(picked).joinToString(",")).apply()
    }

    /** Pure: the body sent to v2/sub/google. Tested (no identifier). */
    fun googleBody(token: String, ownerPub: String, pair: Set<Plan> = emptySet()): String =
        JSONObject().put("token", token).put("ownerPub", ownerPub).apply {
            if (pair.size == 2) put("pair", JSONArray(Choose2Picker.keys(pair)))
        }.toString()

    // Incomplete responses must go through the same bounded fallback as a failed request.
    fun parsePlay(j: JSONObject): Answer? {
        val entitled = j.opt("entitled") as? Boolean ?: return null
        val expires = j.optLong("expires")
        if (entitled && expires <= 0L) return null
        if (!entitled && j.optString("status") !in setOf("expired", "billing_retry", "revoked", "refunded", "unknown")) return null
        return Answer(entitled, expires, j.optInt("seats", 1), j.optString("pass").ifBlank { null }, j.optLong("passExp"),
            j.optString("ownerCert").ifBlank { null }, renewing = j.opt("autoRenewing") as? Boolean)
    }

    /** Asks Google, through the server's pass-through check, about one purchase. Null when it couldn't be asked. */
    suspend fun verifyPlay(ctx: Context, token: String): Answer? = runCatching {
        val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Net.post("v2/sub/google", googleBody(token, ownerPub(ctx), chosenPair(ctx, token))) }
        if (r.date > 0L) PlanClock.onServerTime(r.date)   // the server's clock anchors plan time (H1)
        if (r.code == 503 && r.body.contains("not_configured")) return Answer(true, 0L, onDevice = true)
        if (r.code !in 200..299) { ErrorLog.record("sub_google_${r.code}"); return null }
        parsePlay(JSONObject(r.body))
    }.getOrNull()

    private fun longs(s: String?): Map<String, Long> = runCatching {
        val o = JSONObject(s ?: "{}"); o.keys().asSequence().associateWith { o.optLong(it) }
    }.getOrDefault(emptyMap())

    /** The Play order id (GPA.…) of the latest purchase that checked out, for the support summary. */
    fun orderId(ctx: Context): String? = p(ctx).getString("orderId", null)
    fun noteOrder(ctx: Context, orderId: String?) { if (!orderId.isNullOrBlank()) p(ctx).edit().putString("orderId", orderId.take(64)).apply() }

    /** When Play was last asked (PlanClock time). */
    fun lastPlayCheck(ctx: Context): Long = p(ctx).getLong("playCheckedAt", 0L)

    /** A buy callback only lists the new product. Recheck the other sealed tokens as well, even on cold start. */
    fun mergePurchase(saved: JSONArray, incoming: List<PlayOwned>): List<PlayOwned> {
        val byProduct = incoming.associateBy { it.productId }.toMutableMap()
        for (i in 0 until saved.length()) {
            val row = saved.optJSONObject(i) ?: continue
            val id = row.optString("productId")
            val token = row.optString("token")
            if (id !in byProduct && token.isNotBlank() && com.holysteps.app.billing.PlayPlans.isPlanProduct(id))
                byProduct[id] = PlayOwned(id, token, row.optBoolean("renewing"), cachedUntil = row.optLong("until"))
        }
        return byProduct.values.toList()
    }

    /** Renewal belongs to a receipt, not an area. Only combine after excluding
     * expired/refunded receipts. A renewing single can overlap a canceled Complete. */
    internal fun activeRenewals(owned: List<PlayOwned>, answers: Map<String, Answer?>,
                                state: PlayState, now: Long, plansOf: (String) -> Set<Plan>): Map<String, Boolean> {
        val result = mutableMapOf<String, Boolean>()
        for (receipt in owned) {
            if ((state.tokenEnds[receipt.token] ?: 0L) <= now) continue
            val renews = answers[receipt.token]?.renewing ?: receipt.autoRenewing
            for (plan in plansOf(receipt.productId)) result[plan.key] = result[plan.key] == true || renews
        }
        return result
    }

    /**
     * Brings the Play plans in line with what Play says this phone's Google account owns ([incoming] = Play's answer; an
     * empty list means "owns nothing", never "couldn't ask"). Returns both receipt and area expiries.
     */
    suspend fun applyPlay(ctx: Context, incoming: List<PlayOwned>, partial: Boolean = false, plansOf: (String) -> Set<Plan>): PlayState {
        val pref = p(ctx)
        val owned = if (!partial) incoming else mergePurchase(
            runCatching { JSONArray(pref.getString("play", "[]")) }.getOrDefault(JSONArray()), incoming)
        val pair = owned.firstOrNull { it.productId == com.holysteps.app.billing.PlayPlans.PAIR }?.let { chosenPair(ctx,it.token) }.orEmpty()
        val mapped: (String) -> Set<Plan> = { if (it == com.holysteps.app.billing.PlayPlans.PAIR) pair else plansOf(it) }
        val answers = owned.associate { it.token to verifyPlay(ctx, it.token) }
        val now = PlanClock.now()
        val st = playEnds(owned, answers, longs(pref.getString("confirmed", null)), longs(pref.getString("firstSeen", null)), now, mapped)
        val renews = activeRenewals(owned, answers, st, now, mapped)
        LocalAccount.update(ctx) { it.copy(play = st.ends, renews = renews) }
        // A cached receipt can retain its end, but only a fresh signature check can start device grace.
        val receipts = JSONArray(owned.map {
            JSONObject().put("productId", it.productId).put("token", it.token)
                .put("renewing", it.autoRenewing).put("until", st.tokenEnds[it.token])
        })
        val e = pref.edit().putString("play", receipts.toString())
            .putString("confirmed", JSONObject(st.confirmed as Map<*, *>).toString())
            .putString("firstSeen", JSONObject(st.firstSeen as Map<*, *>).toString())
            .putLong("playCheckedAt", now)
        val best = answers.values.filterNotNull().filter { it.pass != null && it.entitled }.maxByOrNull { it.passExp }
        if (best != null) ContentPass.put(ctx, best.pass!!, best.passExp)
        else if (owned.isEmpty() || answers.values.any { it != null && !it.onDevice && !it.entitled }) ContentPass.forget(ctx)
        // Plan ended or refused: drop the content key, unless a plan from another source (an account grant, a seat,
        // the free week) still runs. The account's grant is never touched here.
        if (st.ends.values.none { it > now } && LocalAccount.read(ctx).let { s -> Plan.entries.none { s.end(it) > now } }) ContentKeys.clear(ctx)
        answers.values.firstNotNullOfOrNull { it?.ownerCert }?.let { e.putString("ownerCert", it) }
        if (owned.isEmpty()) e.remove("ownerCert")
        e.commit()
        return st
    }

    // ── Family and Couple ───────────────────────────────────────────────────

    private fun b64u(b: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    /** This phone's own P-256 key for member grants (made once, sealed). Public part: base64url of 04||X||Y. */
    @Synchronized fun ownerKey(ctx: Context): Pair<String, PrivateKey> {
        val pref = p(ctx)
        val pubS = pref.getString("opk", null); val privS = pref.getString("osk", null)
        if (pubS != null && privS != null) runCatching {
            return pubS to KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(privS)))
        }
        val kp = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val pub = uncompressed(kp.public as ECPublicKey)
        pref.edit().putString("opk", pub).putString("osk", Base64.getEncoder().encodeToString(kp.private.encoded)).commit()
        return pub to kp.private
    }

    fun ownerPub(ctx: Context): String = ownerKey(ctx).first

    fun uncompressed(k: ECPublicKey): String {
        fun fixed(b: java.math.BigInteger): ByteArray {
            val a = b.toByteArray()
            return when { a.size == 32 -> a; a.size > 32 -> a.copyOfRange(a.size - 32, a.size); else -> ByteArray(32 - a.size) + a }
        }
        return b64u(byteArrayOf(4) + fixed(k.w.affineX) + fixed(k.w.affineY))
    }

    /** ch: base64url of the first 16 bytes of sha256(certificate). */
    fun certHash(cert: String): String = b64u(java.security.MessageDigest.getInstance("SHA-256").digest(cert.toByteArray(Charsets.UTF_8)).copyOf(16))

    /** Reads the (server-signed) owner certificate's body: seats, plans and end. Only the server can check its MAC. */
    fun certBody(cert: String): JSONObject? = runCatching {
        JSONObject(String(Base64.getUrlDecoder().decode(cert.substringBefore('.')), Charsets.UTF_8))
    }.getOrNull()

    /** Pure: a member grant, signed by the payer's phone (DER signature; the server accepts DER or raw). Tested. */
    fun grant(priv: PrivateKey, cert: String, seat: Int, plans: List<String>, exp: Long, member: String, serial: Int): String {
        require(serial >= 0 && Regex("^[A-Za-z0-9_-]{87}$").matches(member))
        val payload = JSONObject().put("v", 2).put("mk", member).put("serial", serial).put("k", "member").put("ch", certHash(cert)).put("seat", seat)
            .put("plans", JSONArray(plans)).put("exp", exp).put("n", b64u(Vault.randomBytes(9)))
        val first = b64u(payload.toString().toByteArray(Charsets.UTF_8))
        val sig = Signature.getInstance("SHA256withECDSA").run { initSign(priv); update(first.toByteArray(Charsets.US_ASCII)); sign() }
        return "$first.${b64u(sig)}"
    }

    fun ownerCert(ctx: Context): String? = p(ctx).getString("ownerCert", null)?.takeIf { (certBody(it)?.optLong("exp") ?: 0L) > System.currentTimeMillis() }

    /** Seats this phone gave (seat → label + seat mailbox), kept only here. */
    fun seats(ctx: Context): Map<Int, JSONObject> =
        runCatching { JSONObject(p(ctx).getString("seats", "{}")).let { o -> o.keys().asSequence().associate { it.toInt() to o.getJSONObject(it) } } }.getOrDefault(emptyMap())

    suspend fun ownsSeats(ctx: Context): Boolean = (ownerCert(ctx)?.let { certBody(it)?.optInt("seats") } ?: 0) > 1

    /**
     * The payer gives a seat: a seat mailbox (2 readers) is made, the first grant goes into it, and the invite to share
     * is returned (SEAT-CODE-SECRET). Null when there is no free seat or no owner certificate.
     */
    suspend fun giveSeat(ctx: Context, label: String): String? {
        val cert = ownerCert(ctx) ?: return null
        val body = certBody(cert) ?: return null
        val used = seats(ctx).keys
        val seat = (1 until body.optInt("seats")).firstOrNull { it !in used } ?: return null
        val groups = com.holysteps.app.firebase.SealedGroups(ctx)
        val c = groups.create(com.holysteps.app.data.relay.LocalIdentity.id(ctx), "seat", "SEAT", JSONObject().put("name", label.take(40)).put("seat", seat),
            JSONObject().put("name", "owner"), gate = 0)
        // A new allocation advances this seat even if its previous mailbox was removed.
        val serialKey = "seatSerial:$seat"
        val serial = Math.addExact(p(ctx).getInt(serialKey, 0), 1)
        val record = JSONObject().put("label", label.take(40)).put("gid", c.gid).put("serial", serial)
        val o = JSONObject(p(ctx).getString("seats", "{}")).put(seat.toString(), record)
        if (!p(ctx).edit().putInt(serialKey, serial).putString("seats", o.toString()).commit()) return null
        renewGrants(ctx)
        return c.invite
    }

    suspend fun freeSeat(ctx: Context, seat: Int) {
        val o = runCatching { JSONObject(p(ctx).getString("seats", "{}")) }.getOrDefault(JSONObject())
        o.optJSONObject(seat.toString())?.optString("gid")?.takeIf { it.isNotBlank() }?.let { gid -> runCatching { com.holysteps.app.data.relay.RelayGroups.leave(ctx, gid) } }
        o.remove(seat.toString())
        p(ctx).edit().putString("seats", o.toString()).apply()
    }

    /** The payer's phone puts a fresh (certificate, grant) into every seat mailbox (daily, from RelayWorker). */
    suspend fun renewGrants(ctx: Context) {
        val cert = ownerCert(ctx) ?: return
        val body = certBody(cert) ?: return
        val (_, priv) = ownerKey(ctx)
        val plans = body.optJSONArray("plans")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val exp = minOf(PlanClock.now() + GRANT_MS, body.optLong("exp"))
        for ((seat, s) in seats(ctx)) {
            val gid = s.optString("gid").ifBlank { null } ?: continue
            runCatching { com.holysteps.app.data.relay.RelayGroups.sync(ctx, gid) }
            val box = com.holysteps.app.data.relay.RelayGroups.get(ctx, gid) ?: continue
            if (box.closed || box.kind != "seat" || box.owner != com.holysteps.app.data.relay.LocalIdentity.id(ctx)) continue
            val request = box.state["memberKey"] ?: continue
            val sender = request.optString("from")
            if (sender == box.owner || sender !in box.members) continue
            val member = request.optJSONObject("data")?.optString("mk") ?: continue
            if (!Regex("^[A-Za-z0-9_-]{87}$").matches(member)) continue
            val g = grant(priv, cert, seat, plans, exp, member, s.optInt("serial", 0))
            runCatching { com.holysteps.app.firebase.SealedGroups(ctx).setState(gid, "grant", JSONObject().put("cert", cert).put("grant", g), 8.0) }
        }
    }

    /** A member joins the payer's seat mailbox with the invite they were given. */
    suspend fun joinSeat(ctx: Context, invite: String): LicenseRedeemResult {
        val inv = com.holysteps.app.firebase.SealedGroups.parseInvite(invite, "SEAT") ?: return LicenseRedeemResult.NotFound
        val gid = com.holysteps.app.firebase.SealedGroups(ctx).join(com.holysteps.app.data.relay.LocalIdentity.id(ctx), inv, JSONObject().put("name", "member"), "seat")
            ?: return LicenseRedeemResult.NotFound
        p(ctx).edit().putString("seatGid", gid).commit()
        refreshMember(ctx)
        val now = PlanClock.now()
        val ends = LocalAccount.read(ctx).toDoc().planEnds()
        val until = ends.latest(Plan.entries)
        return if (until > now) LicenseRedeemResult.PlansOn(ends.active(now), ends, until, stacked = false)
        else LicenseRedeemResult.Error("You're in. Your plan switches on as soon as the person who gave you the seat opens HolySteps.")
    }

    fun memberRequest(priv: PrivateKey, cert: String, grant: String, nonce: String): JSONObject {
        val sig = Signature.getInstance("SHA256withECDSA").run {
            initSign(priv)
            update("hs-member|$nonce".toByteArray(Charsets.UTF_8))
            sign()
        }
        return JSONObject().put("cert", cert).put("grant", grant).put("nonce", nonce).put("sig", b64u(sig))
    }

    /** A member's phone: the newest grant from the seat mailbox becomes a pass (server check, nothing kept). */
    suspend fun refreshMember(ctx: Context) {
        val gid = p(ctx).getString("seatGid", null) ?: return
        runCatching { com.holysteps.app.data.relay.RelayGroups.sync(ctx, gid) }
        val box = com.holysteps.app.data.relay.RelayGroups.get(ctx, gid) ?: return
        if (box.closed || box.kind != "seat") return
        val (pub, priv) = ownerKey(ctx)
        val req = box.state["memberKey"]
        if (req?.optJSONObject("data")?.optString("mk") != pub || (req?.optLong("exp") ?: 0L) < PlanClock.now() + 86_400_000L) {
            runCatching { com.holysteps.app.firebase.SealedGroups(ctx).setState(gid, "memberKey", JSONObject().put("mk", pub), 30.0) }
        }
        val envelope = box.state["grant"] ?: return
        if (envelope.optString("from") != box.owner) return
        val st = envelope.optJSONObject("data") ?: return
        val grant = st.optString("grant")
        val payload = certBody(grant) ?: return
        if (payload.optInt("v") != 2 || payload.optString("mk") != pub) return
        val r = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val challenge = Net.post("v2/integrity/nonce", "{}")
                if (challenge.code != 200) return@withContext null
                val nonce = JSONObject(challenge.body).getString("nonce")
                if (nonce.isBlank()) return@withContext null
                Net.post("v2/sub/member", memberRequest(priv, st.getString("cert"), grant, nonce).toString())
            }
        }.getOrNull() ?: return
        if (p(ctx).getString("seatGid", null) != gid || ownerPub(ctx) != pub) return
        if (r.code != 200) {
            // A failed challenge cannot revoke a valid, time-limited seat.
            val code = runCatching { JSONObject(r.body).optString("code") }.getOrNull()
            if (r.code == 409 && code in setOf("grant_superseded", "seat_taken")) {
                LocalAccount.update(ctx) { it.copy(passes = emptyMap()) }
            }
            return
        }
        val j = JSONObject(r.body)
        val plans = j.optJSONArray("plans")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        val exp = j.optLong("expires")
        LocalAccount.update(ctx) { it.copy(passes = plans.associateWith { exp }) }
        j.optString("pass").ifBlank { null }?.let { ContentPass.put(ctx, it, j.optLong("passExp")) }
    }

    /** Pure: what [Error.message] says when a code is for the account (license/redeem on the server). */
    const val ON_ACCOUNT = "account"

    /**
     * "Redeem a code": a seat invite from a Family or Couple payer joins the seat here. Any other code is a license for
     * the HolySteps account: [LicenseRedeemResult.Error] with [ON_ACCOUNT] sends it to the server (WebCheckout.redeemLicense,
     * then AccountPass.refresh).
     */
    suspend fun redeemPass(ctx: Context, raw: String): LicenseRedeemResult {
        val t = raw.trim()
        if (com.holysteps.app.firebase.SealedGroups.parseInvite(t, "SEAT") != null) return joinSeat(ctx, t)
        return LicenseRedeemResult.Error(ON_ACCOUNT)
    }
}

/**
 * The short-lived pass paid content asks for (sermon audio, narration, trainer media, the content key), in place of
 * the old account sign-in: the {plans, exp} pass the server signs when it checks a purchase or a member grant. It names
 * no person and no phone; it is sent as X-HS-Pass, only where content is paid.
 */
object ContentPass {
    private const val FILE = "hs_content_pass"
    private fun p(ctx: Context) = com.holysteps.app.data.SealedPrefs.of(ctx, FILE)

    fun put(ctx: Context, pass: String, exp: Long) { p(ctx).edit().putString("pass", pass).putLong("exp", exp).apply() }
    fun forget(ctx: Context) { p(ctx).edit().clear().apply() }

    /**
     * The cached pass, if it is still good for at least ten minutes: a purchase's or seat's first, else the account's
     * own ([AccountPass], kept in its own slot so a Play check never drops it). Safe on any thread.
     */
    fun cached(ctx: Context): String? {
        val pr = p(ctx)
        return pr.getString("pass", null)?.takeIf { pr.getLong("exp", 0L) - System.currentTimeMillis() > 600_000L }
            ?: AccountPass.cachedPass(ctx)
    }

    /** A pass for this phone's plans (asked for again when it runs out), or null without a plan or a connection. */
    suspend fun get(ctx: Context): String? {
        cached(ctx)?.let { return it }
        if (KidsMode.active) return null
        val pr = com.holysteps.app.data.SealedPrefs.of(ctx, "hs_entitlements")
        val play = runCatching { JSONArray(pr.getString("play", "[]")) }.getOrDefault(JSONArray())
        for (i in 0 until play.length()) {
            val o = play.optJSONObject(i) ?: continue
            EntStore.verifyPlay(ctx, o.optString("token"))?.let { a -> if (a.pass != null) { put(ctx, a.pass, a.passExp); return a.pass } }
        }
        EntStore.refreshMember(ctx)
        cached(ctx)?.let { return it }
        if (AccountPass.active(ctx)) AccountPass.refresh(ctx)
        return cached(ctx)
    }

    /** For download threads: waits for a pass at most 10 seconds. */
    fun blocking(ctx: Context): String? = cached(ctx) ?: runCatching {
        kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeoutOrNull(10_000) { get(ctx) } }
    }.getOrNull()
}
