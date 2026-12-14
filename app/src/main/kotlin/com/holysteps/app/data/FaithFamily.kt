package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * My Faith Family (TREE-CONTRACT.md §3): an invite tree that lives only on phones. A link between two people forms only
 * when one phone opens an invite the other phone made and the new person taps "Yes, they brought me". HolySteps' server
 * keeps sealed, fixed-size count boxes it can't read or connect to anyone ([FaithFamilySync]), and never a list of who
 * invited whom. Names never leave the phone; labels are local only.
 *
 * Kept in SharedPreferences [FILE] (one key, `state`, holding the contract's JSON), which is in the encrypted backup and
 * left out of the HolySteps Link snapshot. Teens and Kids profiles never use any of it except "My groups" (D6).
 *
 * The pure parts (crypto, links, counting, rules) have no Android in them and are tested in FaithFamilyTest.
 */
object FaithFamily {
    const val FILE = "faith_family"
    private const val K_STATE = "state"

    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val TOKEN_CHARS = 16
    const val BOX_CHARS = 172
    const val PLAIN_BYTES = 96
    const val MAX_INVITES = 300
    const val MAX_SLOTS = 200
    const val LABEL_MAX = 24
    const val NEW_DAYS = 14
    const val MAX_N = 100_000
    const val MAX_K = 10_000
    const val FAMILY_BASE = "https://holysteps.org/family"
    const val FAMILY_SCHEME = "holysteps://family"

    /** Where an invite token can be made: the family link, sealed groups, Walk Safety, partner invites, duel challenges. */
    val VIAS = setOf("family", "group", "safety", "pair", "duel")
    val TALLY_BUCKETS = listOf("1", "2", "3-5", "6-10", "11-25", "26-50", "51-100", "101+")

    private val TOKEN_RE = Regex("^[$ALPHABET]{$TOKEN_CHARS}$")
    private val REF_RE = Regex("^[A-Z0-9]{4,12}$")
    private val HEX64 = Regex("^[0-9a-f]{64}$")
    private val W_RE = Regex("^[A-Za-z0-9_-]{43}$")
    private val WEEK_RE = Regex("^\\d{4}-W\\d{2}$")
    private val DAY_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val MAGIC = byteArrayOf('H'.code.toByte(), 'S'.code.toByte(), 'V'.code.toByte(), 1)
    private val random = SecureRandom()

    // ── Model (§3.3) ─────────────────────────────────────────────────────────

    data class Slot(val s: String, val n: Int, val k: Int, val jw: String, val seen: String, val missing: Int = 0, val label: String = "")
    data class Invite(val t: String, val b: String, val via: String, val made: String, val lastRead: String = "", val slots: List<Slot> = emptyList())
    data class Parent(val t: String, val b: String, val w: String, val jw: String, val lastPut: String = "", val lastN: Int = 0,
                      val lastK: Int = 0, val label: String = "")
    data class State(
        val firstOpenDay: String = "",
        val parent: Parent? = null,
        val invites: List<Invite> = emptyList(),
        val lastTallyWeek: String = "",
        val pendingToken: String? = null,
        val everHadChild: Boolean = false,
    ) {
        val liveSlots: List<Slot> get() = invites.flatMap { it.slots }
        val direct: Int get() = liveSlots.size
        val further: Int get() = liveSlots.sumOf { it.n }
    }

    // ── Hashes, keys and the sealed slot box (§2, §2.1) ──────────────────────

    fun sha256hex(s: String): String = MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    fun boxId(t: String): String = sha256hex("hs-ff-box-v1|$t")
    fun boxKey(t: String, b: String): ByteArray = PairCrypto.key(t, "ff/$b")
    fun slotId(w: String): String = sha256hex(w)
    fun context(b: String): String = "ff/$b"

    fun isToken(t: String?): Boolean = t != null && TOKEN_RE.matches(t)
    fun isBoxId(b: String?): Boolean = b != null && HEX64.matches(b)
    fun isSlotSecret(w: String?): Boolean = w != null && W_RE.matches(w)

    fun newToken(): String = (1..TOKEN_CHARS).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
    fun newSlotSecret(): String = b64url(ByteArray(32).also { random.nextBytes(it) })
    fun b64url(b: ByteArray): String = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    /** The slot box's plaintext: exactly 96 UTF-8 bytes, padded with "0" in `p` (readers ignore it). */
    fun plaintext(n: Int, k: Int, jw: String): String {
        require(n in 0..MAX_N && k in 0..MAX_K && WEEK_RE.matches(jw))
        val base = "{\"v\":1,\"n\":$n,\"k\":$k,\"jw\":\"$jw\",\"p\":\"\"}"
        val pad = PLAIN_BYTES - base.toByteArray(Charsets.UTF_8).size
        return "{\"v\":1,\"n\":$n,\"k\":$k,\"jw\":\"$jw\",\"p\":\"" + "0".repeat(pad) + "\"}"
    }

    /** AES-256-GCM under [key] with AAD "ff/"+b, as `HSV\x01 ‖ nonce ‖ ciphertext ‖ tag`, standard base64: always 172 chars. */
    fun sealSlot(key: ByteArray, b: String, n: Int, k: Int, jw: String, nonce: ByteArray = ByteArray(12).also { random.nextBytes(it) }): String {
        require(nonce.size == 12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        c.updateAAD(context(b).toByteArray(Charsets.UTF_8))
        val out = MAGIC + nonce + c.doFinal(plaintext(n, k, jw).toByteArray(Charsets.UTF_8))
        return java.util.Base64.getEncoder().encodeToString(out)
    }

    data class Opened(val n: Int, val k: Int, val jw: String)

    /** Null for a box of the wrong size, the wrong key or context, or counts out of range (§2.1: such a box is ignored). */
    fun openSlot(key: ByteArray, b: String, box: String?): Opened? = runCatching {
        if (box == null || box.length != BOX_CHARS) return null
        val bytes = java.util.Base64.getDecoder().decode(box)
        if (bytes.size != 4 + 12 + PLAIN_BYTES + 16 || !bytes.copyOfRange(0, 4).contentEquals(MAGIC)) return null
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, bytes.copyOfRange(4, 16)))
        c.updateAAD(context(b).toByteArray(Charsets.UTF_8))
        val plain = c.doFinal(bytes.copyOfRange(16, bytes.size))
        if (plain.size != PLAIN_BYTES) return null
        val o = JSONObject(String(plain, Charsets.UTF_8))
        if (o.optInt("v") != 1 || !o.has("n") || !o.has("k")) return null
        val n = o.getInt("n"); val k = o.getInt("k"); val jw = o.optString("jw")
        if (n !in 0..MAX_N || k !in 0..MAX_K || !WEEK_RE.matches(jw)) return null
        Opened(n, k, jw)
    }.getOrNull()

    // ── Typed form and links (§3.1) ──────────────────────────────────────────

    /** "FF-ABCD-EFGH-JKLM-NPQR". */
    fun typed(t: String): String = "FF-" + t.chunked(4).joinToString("-")

    /** A typed or pasted code, with or without "FF-", dashes or spaces, any case; null when it isn't a valid token. */
    fun parseTyped(input: String?): String? {
        var s = input.orEmpty().uppercase(java.util.Locale.ROOT).filter { !it.isWhitespace() && it != '-' }
        if (s.length == TOKEN_CHARS + 2 && s.startsWith("FF")) s = s.substring(2)
        return s.takeIf { isToken(it) }
    }

    /** The token from a pasted Faith Family link, a typed code, or null. */
    fun tokenFromText(input: String?): String? {
        val s = input.orEmpty().trim()
        if (s.startsWith(FAMILY_BASE, ignoreCase = true) || s.startsWith(FAMILY_SCHEME, ignoreCase = true)) return tokenInFragment(s.substringAfter('#', ""), "t")
        return parseTyped(s)
    }

    /** `https://holysteps.org/family#t=TOKEN[&r=REF]`; `r` only when it is a referral code. */
    fun familyLink(t: String, ref: String = ""): String = "$FAMILY_BASE#t=$t" + if (REF_RE.matches(ref)) "&r=$ref" else ""

    /** The `&ft=TOKEN` tail for other invite links, or "" for no token. */
    fun ftTail(ft: String?): String = if (isToken(ft)) "&ft=$ft" else ""

    /** Which shares may carry a token: only invites. Verse, quote, prayer, testimony, year-recap and walk shares never do. */
    fun carriesFt(kind: String): Boolean = kind in VIAS

    /** The value of [key] ("t" or "ft") in a link fragment, when it is a valid token. */
    fun tokenInFragment(fragment: String?, key: String): String? = fragment.orEmpty().removePrefix("#").split('&')
        .firstOrNull { it.substringBefore('=') == key }?.substringAfter('=', "")
        ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }?.uppercase(java.util.Locale.ROOT)?.takeIf { isToken(it) }

    /** The token a website put in Play's referrer (`...&ft=TOKEN`), or null. */
    fun tokenInReferrer(referrer: String?): String? = tokenInFragment(referrer.orEmpty().replace("?", "&"), "ft")

    /** The referrer string without its `ft` tag, so the token is used once (and never counted anywhere). */
    fun referrerWithoutToken(referrer: String?): String = referrer.orEmpty().split('&').filter { it.isNotEmpty() && !it.startsWith("ft=") }.joinToString("&")

    // ── Days and ISO weeks (UTC, from the server-anchored clock) ──────────────

    private fun civilFromDays(z0: Long): Triple<Int, Int, Int> {
        val z = z0 + 719468
        val era = Math.floorDiv(z, 146097L)
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
        return Triple((if (m <= 2) y + 1 else y).toInt(), m, d)
    }

    private fun daysFromCivil(y0: Int, m: Int, d: Int): Long {
        val y = (if (m <= 2) y0 - 1 else y0).toLong()
        val era = Math.floorDiv(y, 400L)
        val yoe = y - era * 400
        val mp = ((m + 9) % 12).toLong()
        val doy = (153 * mp + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun epochDay(day: String): Long? = if (!DAY_RE.matches(day)) null else runCatching {
        daysFromCivil(day.substring(0, 4).toInt(), day.substring(5, 7).toInt(), day.substring(8, 10).toInt())
    }.getOrNull()

    fun dayOf(epochDay: Long): String = civilFromDays(epochDay).let { (y, m, d) -> "%04d-%02d-%02d".format(y, m, d) }
    fun dayOfMs(ms: Long): String = dayOf(Math.floorDiv(ms, 86_400_000L))

    /** Days from [from] to [to] (both "YYYY-MM-DD"); a large number when either is missing. */
    fun daysBetween(from: String, to: String): Long {
        val a = epochDay(from) ?: return Long.MAX_VALUE / 4
        val b = epochDay(to) ?: return Long.MAX_VALUE / 4
        return b - a
    }

    /** ISO 8601 week ("2026-W50") of a UTC day. */
    fun isoWeek(day: String): String {
        val ed = epochDay(day) ?: return ""
        val dow = Math.floorMod(ed + 3, 7L) + 1          // Monday = 1 (1970-01-01 was a Thursday)
        val thursday = ed - dow + 4
        val (y, _, _) = civilFromDays(thursday)
        val week = (thursday - daysFromCivil(y, 1, 1)) / 7 + 1
        return "%04d-W%02d".format(y, week)
    }

    /** "2026-W50" → the Monday of that week, for "Joined in {month year}". */
    fun weekMonday(week: String): String? {
        if (!WEEK_RE.matches(week)) return null
        val y = week.substring(0, 4).toInt(); val w = week.substring(6).toInt()
        val jan4 = daysFromCivil(y, 1, 4)
        val monday1 = jan4 - (Math.floorMod(jan4 + 3, 7L))
        return dayOf(monday1 + (w - 1) * 7L)
    }

    /** §3.7: the size bucket for the weekly tally. */
    fun bucket(size: Int): String = when {
        size <= 1 -> "1"
        size == 2 -> "2"
        size <= 5 -> "3-5"
        size <= 10 -> "6-10"
        size <= 25 -> "11-25"
        size <= 50 -> "26-50"
        size <= 100 -> "51-100"
        else -> "101+"
    }

    // ── Counting and words (§3.5, §3.9, §3.10) ───────────────────────────────

    /** "You brought {direct} people to HolySteps, and they brought {further} more." (English; the screen translates). */
    fun headlineTemplate(direct: Int, further: Int): String = when {
        direct <= 0 -> "Your tree starts with you. Invite someone to grow it."
        direct == 1 && further > 0 -> "You brought 1 person to HolySteps, and they brought {0} more."
        direct == 1 -> "You brought 1 person to HolySteps."
        further > 0 -> "You brought {0} people to HolySteps, and they brought {1} more."
        else -> "You brought {0} people to HolySteps."
    }

    fun headline(direct: Int, further: Int, tr: (String) -> String = { it }): String = fill(tr(headlineTemplate(direct, further)), direct, further)

    /** The share card's line (counts only). */
    fun cardLineTemplate(direct: Int, further: Int): String = when {
        direct == 1 && further > 0 -> "I brought 1 person to HolySteps, and they brought {0} more."
        direct == 1 -> "I brought 1 person to HolySteps."
        further > 0 -> "I brought {0} people to HolySteps, and they brought {1} more."
        else -> "I brought {0} people to HolySteps."
    }

    fun cardLine(direct: Int, further: Int, tr: (String) -> String = { it }): String = fill(tr(cardLineTemplate(direct, further)), direct, further)

    private fun fill(t: String, direct: Int, further: Int): String =
        if (direct == 1) t.replace("{0}", "$further") else t.replace("{0}", "$direct").replace("{1}", "$further")

    fun peopleLabel(n: Int, tr: (String) -> String = { it }): String = if (n == 1) tr("1 person") else tr("{0} people").replace("{0}", "$n")

    // ── Who may choose "who brought you" (§3.4) ──────────────────────────────

    enum class Eligibility { OK, OFF, TEEN, KIDS, HAS_PARENT, HAS_CHILDREN, TOO_OLD, OWN_TOKEN, BAD_CODE }

    fun eligibility(s: State, token: String?, today: String, teen: Boolean, kids: Boolean, flagOn: Boolean): Eligibility = when {
        !flagOn -> Eligibility.OFF
        teen -> Eligibility.TEEN
        kids -> Eligibility.KIDS
        !isToken(token) -> Eligibility.BAD_CODE
        s.parent != null -> Eligibility.HAS_PARENT
        s.everHadChild || s.invites.any { it.slots.isNotEmpty() } -> Eligibility.HAS_CHILDREN
        daysBetween(s.firstOpenDay, today) > NEW_DAYS -> Eligibility.TOO_OLD
        s.invites.any { it.t == token } -> Eligibility.OWN_TOKEN
        else -> Eligibility.OK
    }

    /** "Have an invite code?" shows only while a parent could still be chosen (any valid token). */
    fun mayEnterCode(s: State, today: String, teen: Boolean, kids: Boolean, flagOn: Boolean): Boolean =
        eligibility(s, "AAAAAAAAAAAAAAAA", today, teen, kids, flagOn).let { it == Eligibility.OK || it == Eligibility.OWN_TOKEN }

    /** The reason shown for a typed or pasted code (English; translated on screen), or null when it can be used. */
    fun refusal(e: Eligibility): String? = when (e) {
        Eligibility.OK -> null
        Eligibility.HAS_CHILDREN -> "You've already brought people to HolySteps, so your tree starts with you."
        Eligibility.TOO_OLD -> "This invite is for people new to HolySteps."
        Eligibility.HAS_PARENT -> "You're already on the tree of the person who brought you."
        else -> "That code isn't valid."
    }

    // ── State changes (pure) ─────────────────────────────────────────────────

    fun cleanLabel(s: String): String = s.trim().take(LABEL_MAX).trim()

    /** §3.3 limits: invites with no slots go 30 days after they were made; at most 300 (oldest without slots first). */
    fun normalize(s: State, today: String): State {
        var inv = s.invites.filter { it.slots.isNotEmpty() || daysBetween(it.made, today) <= 30 }
            .map { if (it.slots.size > MAX_SLOTS) it.copy(slots = it.slots.take(MAX_SLOTS)) else it }
        if (inv.size > MAX_INVITES) {
            val empty = inv.filter { it.slots.isEmpty() }.sortedBy { it.made }
            val drop = empty.take(inv.size - MAX_INVITES).toSet()
            inv = inv.filter { it !in drop }
            if (inv.size > MAX_INVITES) inv = inv.sortedBy { it.made }.takeLast(MAX_INVITES)
        }
        return s.copy(invites = inv, everHadChild = s.everHadChild || inv.any { it.slots.isNotEmpty() })
    }

    fun addInvite(s: State, t: String, via: String, today: String): State =
        normalize(s.copy(invites = s.invites + Invite(t, boxId(t), via, today)), today)

    /** The invites whose boxes are read: under 30 days old, or with people in them. */
    fun toRead(s: State, today: String): List<Invite> = s.invites.filter { it.slots.isNotEmpty() || daysBetween(it.made, today) < 30 }

    /** §3.5: one read of [inv]'s box. Rows that open become live slots; a slot missing twice in a row is removed. */
    fun applyRead(inv: Invite, rows: List<Pair<String, String>>, today: String): Invite {
        val key = boxKey(inv.t, inv.b)
        val found = LinkedHashMap<String, Opened>()
        for ((s, box) in rows) { if (isBoxId(s)) openSlot(key, inv.b, box)?.let { found[s] = it } }
        val out = ArrayList<Slot>()
        for (old in inv.slots) {
            val o = found.remove(old.s)
            if (o != null) out += old.copy(n = o.n, k = o.k, jw = o.jw, seen = today, missing = 0)
            else if (old.missing + 1 < 2) out += old.copy(missing = old.missing + 1)
        }
        for ((s, o) in found) out += Slot(s, o.n, o.k, o.jw, today)
        return inv.copy(lastRead = today, slots = out.take(MAX_SLOTS))
    }

    fun applyReads(s: State, read: Map<String, List<Pair<String, String>>>, asked: Set<String>, today: String): State {
        val inv = s.invites.map { if (it.b in asked) applyRead(it, read[it.b].orEmpty(), today) else it }
        return normalize(s.copy(invites = inv), today)
    }

    /** What this phone puts in its parent's box: (n = everyone below me, k = my direct count). */
    fun myCounts(s: State): Pair<Int, Int> = (s.direct + s.further).coerceAtMost(MAX_N) to s.direct.coerceAtMost(MAX_K)

    /** §3.6 step 2: the parent slot needs a put when the counts changed or the last put is 30 or more days old. */
    fun putDue(s: State, today: String): Boolean {
        val p = s.parent ?: return false
        val (n, k) = myCounts(s)
        return p.lastPut.isEmpty() || n != p.lastN || k != p.lastK || daysBetween(p.lastPut, today) >= 30
    }

    /** §3.7: the bucket to send this ISO week, or null. */
    fun tallyDue(s: State, today: String): String? =
        if (s.direct >= 1 && s.lastTallyWeek != isoWeek(today)) bucket(s.direct + s.further) else null

    fun withSlotLabel(s: State, slot: String, label: String): State =
        s.copy(invites = s.invites.map { i -> i.copy(slots = i.slots.map { if (it.s == slot) it.copy(label = cleanLabel(label)) else it }) })

    /** The read request's ids: the real ones, padded with random decoys to a multiple of 8 (at least 8), shuffled. */
    fun padIds(ids: List<String>, rnd: java.util.Random = random): List<String> {
        val target = maxOf(8, ((ids.size + 7) / 8) * 8)
        val out = ids.toMutableList()
        while (out.size < target) out += (1..32).joinToString("") { "%02x".format(rnd.nextInt(256)) }
        out.shuffle(rnd)
        return out
    }

    // ── JSON (§3.3, the same on iPhone) ──────────────────────────────────────

    fun toJson(s: State): JSONObject = JSONObject().put("v", 1).put("firstOpenDay", s.firstOpenDay)
        .put("parent", s.parent?.let { p ->
            JSONObject().put("t", p.t).put("b", p.b).put("w", p.w).put("jw", p.jw).put("lastPut", p.lastPut)
                .put("lastN", p.lastN).put("lastK", p.lastK).put("label", p.label)
        } ?: JSONObject.NULL)
        .put("invites", JSONArray().also { a ->
            s.invites.forEach { i ->
                a.put(JSONObject().put("t", i.t).put("b", i.b).put("via", i.via).put("made", i.made).put("lastRead", i.lastRead)
                    .put("slots", JSONArray().also { sa ->
                        i.slots.forEach { sl ->
                            sa.put(JSONObject().put("s", sl.s).put("n", sl.n).put("k", sl.k).put("jw", sl.jw).put("seen", sl.seen)
                                .put("missing", sl.missing).put("label", sl.label))
                        }
                    }))
            }
        })
        .put("lastTallyWeek", s.lastTallyWeek).put("pendingToken", s.pendingToken ?: JSONObject.NULL).put("everHadChild", s.everHadChild)

    fun fromJson(json: String?): State = runCatching {
        val o = JSONObject(json ?: return State())
        val p = o.optJSONObject("parent")?.let {
            val t = it.optString("t"); val w = it.optString("w")
            if (!isToken(t) || !isSlotSecret(w)) null
            else Parent(t, boxId(t), w, it.optString("jw"), it.optString("lastPut"), it.optInt("lastN"), it.optInt("lastK"), cleanLabel(it.optString("label")))
        }
        val ia = o.optJSONArray("invites") ?: JSONArray()
        val invites = (0 until ia.length()).mapNotNull { idx ->
            val i = ia.optJSONObject(idx) ?: return@mapNotNull null
            val t = i.optString("t"); if (!isToken(t)) return@mapNotNull null
            val sa = i.optJSONArray("slots") ?: JSONArray()
            val slots = (0 until sa.length()).mapNotNull { j ->
                val sl = sa.optJSONObject(j) ?: return@mapNotNull null
                val sid = sl.optString("s"); if (!isBoxId(sid)) return@mapNotNull null
                Slot(sid, sl.optInt("n").coerceIn(0, MAX_N), sl.optInt("k").coerceIn(0, MAX_K), sl.optString("jw"), sl.optString("seen"),
                    sl.optInt("missing"), cleanLabel(sl.optString("label")))
            }
            Invite(t, boxId(t), i.optString("via").takeIf { it in VIAS } ?: "family", i.optString("made"), i.optString("lastRead"), slots)
        }
        State(
            firstOpenDay = o.optString("firstOpenDay"), parent = p, invites = invites, lastTallyWeek = o.optString("lastTallyWeek"),
            pendingToken = o.optString("pendingToken").takeIf { !o.isNull("pendingToken") && isToken(it) },
            everHadChild = o.optBoolean("everHadChild"),
        )
    }.getOrDefault(State())

    // ── On the phone ─────────────────────────────────────────────────────────

    @Volatile private var appContext: Context? = null
    fun contextOrNull(): Context? = appContext
    private val _state = MutableStateFlow(State())
    /** What the screen shows; updated on every change. */
    val state: StateFlow<State> = _state.asStateFlow()

    /** A token from a link, waiting for the "Did this person bring you?" sheet (shown after the link's own flow). */
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun today(): String = dayOfMs(runCatching { PlanClock.now() }.getOrDefault(System.currentTimeMillis()))

    /** Off for teens, Kids profiles and when the owner's switch is off: no tokens, no sheet, no calls (D6, D11). */
    fun active(): Boolean = allowedFor(teen = TeenMode.isTeen, kids = KidsMode.active, flagOn = FaithFamilyFlag.on)

    /** Pure: tokens, the sheet and every mailbox call need an adult outside a Kids profile, with the switch on (D6, D11). */
    fun allowedFor(teen: Boolean, kids: Boolean, flagOn: Boolean): Boolean = flagOn && !teen && !kids

    /** Pure: the token an invite link gets ("" when [via] never carries one or the person may not make one). */
    fun tokenFor(via: String?, teen: Boolean, kids: Boolean, flagOn: Boolean, make: () -> String = ::newToken): String =
        if (via != null && via in VIAS && allowedFor(teen, kids, flagOn)) make() else ""

    /** At app start: load, and set `firstOpenDay` once (an existing install's first-install day, so it isn't "new"). */
    @Synchronized fun init(ctx: Context) {
        val app = ctx.applicationContext
        appContext = app
        var s = fromJson(prefs(app).getString(K_STATE, null))
        if (s.firstOpenDay.isEmpty()) {
            val installed = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).firstInstallTime }.getOrDefault(0L)
            s = s.copy(firstOpenDay = if (installed > 0L) minOf(dayOfMs(installed), today()) else today())
            prefs(app).edit().putString(K_STATE, toJson(s).toString()).apply()
        }
        _state.value = s
        _pending.value = s.pendingToken
    }

    @Synchronized fun load(ctx: Context): State = fromJson(prefs(ctx).getString(K_STATE, null)).also { _state.value = it }

    @Synchronized fun update(ctx: Context, change: (State) -> State): State {
        val s = change(load(ctx))
        prefs(ctx).edit().putString(K_STATE, toJson(s).toString()).apply()
        _state.value = s
        _pending.value = s.pendingToken
        return s
    }

    /**
     * A fresh token for one share of an invite made here ([via] in [VIAS]), remembered on this phone so its box is read.
     * "" when it must not carry one (teen, Kids profile, switch off, or not set up).
     */
    fun mint(via: String?): String {
        val ctx = appContext ?: return ""
        val t = tokenFor(via, TeenMode.isTeen, KidsMode.active, FaithFamilyFlag.on)
        if (t.isEmpty() || via == null) return ""
        runCatching { update(ctx) { addInvite(it, t, via, today()) } }.onFailure { return "" }
        return t
    }

    /**
     * A token that arrived with a link or the install. Kept for the sheet only when this phone may choose who brought it;
     * otherwise dropped quietly (§3.2 step 4).
     */
    fun offer(ctx: Context, token: String?) {
        val t = token?.uppercase(java.util.Locale.ROOT) ?: return
        val s = load(ctx)
        if (eligibility(s, t, today(), TeenMode.isTeen, KidsMode.active, FaithFamilyFlag.on) != Eligibility.OK) return
        update(ctx) { it.copy(pendingToken = t) }
    }

    /** A typed or pasted code: the refusal line (English), or null after it was kept for the sheet. */
    fun offerTyped(ctx: Context, input: String): String? {
        val t = tokenFromText(input) ?: return refusal(Eligibility.BAD_CODE)
        val e = eligibility(load(ctx), t, today(), TeenMode.isTeen, KidsMode.active, FaithFamilyFlag.on)
        if (e != Eligibility.OK) return refusal(e)
        update(ctx) { it.copy(pendingToken = t) }
        return null
    }

    /** "No, I was already here" (or the sheet can't be shown): forget the token, store nothing. */
    fun decline(ctx: Context) { update(ctx) { it.copy(pendingToken = null) } }

    /** "Yes, they brought me": a new slot secret, the parent kept here, then the slot is put (n = 0, k = 0). */
    fun accept(ctx: Context): Parent? {
        val s = load(ctx)
        val t = s.pendingToken ?: return null
        if (eligibility(s, t, today(), TeenMode.isTeen, KidsMode.active, FaithFamilyFlag.on) != Eligibility.OK) { decline(ctx); return null }
        val p = Parent(t, boxId(t), newSlotSecret(), isoWeek(today()))
        update(ctx) { it.copy(parent = p, pendingToken = null) }
        FaithFamilySync.putNow(ctx)
        return p
    }

    fun setParentLabel(ctx: Context, label: String) { update(ctx) { s -> s.copy(parent = s.parent?.copy(label = cleanLabel(label))) } }
    fun setChildLabel(ctx: Context, slot: String, label: String) { update(ctx) { withSlotLabel(it, slot, label) } }

    /** Deletes this phone's tree (after the parent slot was removed from the server, best effort). */
    fun eraseLocal(ctx: Context) {
        prefs(ctx).edit().clear().apply()
        _state.value = State(); _pending.value = null
    }
}

/**
 * The owner's switch "faith_family" (admin console, app-config `flags`). On by default; off hides the screen, links carry
 * no token, and no mailbox calls are made. Plans and the referral program never depend on it.
 */
object FaithFamilyFlag {
    const val KEY = "faith_family"
    private const val PREFS = "faith_family_flag"
    @Volatile var on: Boolean = true
        private set

    fun load(ctx: Context) { on = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on", true) }

    fun set(ctx: Context, value: Boolean) {
        on = value
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on", value).apply()
    }
}
