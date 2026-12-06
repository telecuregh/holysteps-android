package com.holysteps.app.blocker

import org.json.JSONArray
import org.json.JSONObject
import java.net.IDN

// ═══════════════════════════════════════════════════════════════════════════════
// The person's site-blocking settings, and the rules for changing them.
//
// The filter is a safety net the person builds for the version of themselves who is having a hard night. So making
// it STRONGER (turning something on, adding a name, a longer wait) always takes effect at once, but making it WEAKER
// (turning something off, removing a name, allowing a name, a shorter wait, a less strict resolver) has to wait:
// the person asks, waits [delayMin] minutes, and then has [CONFIRM_WINDOW_MIN] minutes to confirm. One weakening
// change can be waiting at a time. While the filter is off, nothing is protected, so every change applies at once.
// This lives in the Freedom vault (encrypted, on this phone only).
// ═══════════════════════════════════════════════════════════════════════════════

val DELAY_OPTIONS_MIN = listOf(5, 10, 30, 60, 240)
const val DEFAULT_DELAY_MIN = 10
const val CONFIRM_WINDOW_MIN = 30
const val MAX_CUSTOM = 500
const val MAX_ALLOWED = 200
const val MAX_LOG = 20
private const val MIN_MS = 60_000L

enum class BlockFlag(val label: String) {
    ADULT("Adult sites"), GAMBLING("Gambling sites"), SAFE_SEARCH("Safe search"), YOUTUBE("Restricted YouTube"), LOOPHOLES("Close loopholes")
}

sealed interface BlockEdit {
    data class Master(val on: Boolean) : BlockEdit
    data class Flag(val flag: BlockFlag, val on: Boolean) : BlockEdit
    data class AddCustom(val name: String) : BlockEdit
    data class RemoveCustom(val name: String) : BlockEdit
    data class AddAllowed(val name: String) : BlockEdit
    data class RemoveAllowed(val name: String) : BlockEdit
    data class Delay(val minutes: Int) : BlockEdit
    data class Resolver(val choice: ResolverChoice) : BlockEdit
}

/** A weakening change that is waiting out its delay. */
data class PendingChange(val edit: BlockEdit, val requestedMs: Long, val readyMs: Long, val expiresMs: Long) {
    fun isReady(now: Long) = now in readyMs..expiresMs
    fun isExpired(now: Long) = now > expiresMs
}

data class BlockedHit(val name: String, val reason: BlockReason, val atMs: Long)

sealed interface EditResult {
    val settings: BlockSettings
    /** The change took effect now. */
    data class Applied(override val settings: BlockSettings) : EditResult
    /** The change weakens the filter, so it is waiting out the delay. */
    data class Waiting(override val settings: BlockSettings, val change: PendingChange) : EditResult
    /** Nothing changed, and [why] says so in words the screen can show. */
    data class Refused(override val settings: BlockSettings, val why: String) : EditResult
}

data class BlockSettings(
    /** The person turned the filter on. Whether it is running right now is [FilterStatus]'s business. */
    val enabled: Boolean = false,
    val adult: Boolean = true,
    val gambling: Boolean = false,
    val safeSearch: Boolean = true,
    val youtubeRestricted: Boolean = false,
    val closeLoopholes: Boolean = true,
    val custom: Set<String> = emptySet(),
    val allowed: Set<String> = emptySet(),
    val resolver: ResolverChoice = ResolverChoice.FAMILY,
    val delayMin: Int = DEFAULT_DELAY_MIN,
    val pending: PendingChange? = null,
    val log: List<BlockedHit> = emptyList(),
    val blockedTotal: Long = 0,
    /** Android took the VPN permission away (or another VPN replaced ours) while the filter was meant to be on. */
    val revoked: Boolean = false,
    /** When the system last stopped the filter without being asked, so the screen can say so. */
    val revokedMs: Long = 0
) {
    private fun flag(f: BlockFlag) = when (f) {
        BlockFlag.ADULT -> adult
        BlockFlag.GAMBLING -> gambling
        BlockFlag.SAFE_SEARCH -> safeSearch
        BlockFlag.YOUTUBE -> youtubeRestricted
        BlockFlag.LOOPHOLES -> closeLoopholes
    }

    private fun withFlag(f: BlockFlag, on: Boolean) = when (f) {
        BlockFlag.ADULT -> copy(adult = on)
        BlockFlag.GAMBLING -> copy(gambling = on)
        BlockFlag.SAFE_SEARCH -> copy(safeSearch = on)
        BlockFlag.YOUTUBE -> copy(youtubeRestricted = on)
        BlockFlag.LOOPHOLES -> copy(closeLoopholes = on)
    }

    /** True if [edit] would make the filter weaker than it is now (and so has to wait). */
    fun weakens(edit: BlockEdit): Boolean = when (edit) {
        is BlockEdit.Master -> !edit.on && enabled
        is BlockEdit.Flag -> !edit.on && flag(edit.flag)
        is BlockEdit.AddCustom -> false
        is BlockEdit.RemoveCustom -> edit.name in custom
        is BlockEdit.AddAllowed -> edit.name !in allowed
        is BlockEdit.RemoveAllowed -> false
        is BlockEdit.Delay -> edit.minutes < delayMin
        is BlockEdit.Resolver -> strictness(edit.choice) < strictness(resolver)
    }

    private fun apply(edit: BlockEdit): BlockSettings = when (edit) {
        is BlockEdit.Master -> copy(enabled = edit.on, revoked = false, revokedMs = 0)
        is BlockEdit.Flag -> withFlag(edit.flag, edit.on)
        is BlockEdit.AddCustom -> copy(custom = custom + edit.name, allowed = allowed - edit.name)
        is BlockEdit.RemoveCustom -> copy(custom = custom - edit.name)
        is BlockEdit.AddAllowed -> copy(allowed = allowed + edit.name, custom = custom - edit.name)
        is BlockEdit.RemoveAllowed -> copy(allowed = allowed - edit.name)
        is BlockEdit.Delay -> copy(delayMin = edit.minutes)
        is BlockEdit.Resolver -> copy(resolver = edit.choice)
    }

    /** Checks [edit] for sense: a refusal message, or null if it is fine. */
    private fun problem(edit: BlockEdit): String? = when (edit) {
        is BlockEdit.AddCustom ->
            if (listed(ALWAYS_ALLOWED, edit.name)) "HolySteps and your phone's own services can't be blocked, or the app would stop working."
            else if (edit.name in custom) "That site is already on your list."
            else if (custom.size >= MAX_CUSTOM) "Your list is full ($MAX_CUSTOM sites)."
            else null
        is BlockEdit.AddAllowed ->
            if (edit.name in allowed) "That site is already allowed."
            else if (allowed.size >= MAX_ALLOWED) "Your allowed list is full ($MAX_ALLOWED sites)."
            else null
        is BlockEdit.RemoveCustom -> if (edit.name !in custom) "That site isn't on your list." else null
        is BlockEdit.RemoveAllowed -> if (edit.name !in allowed) "That site isn't on your allowed list." else null
        is BlockEdit.Delay -> if (edit.minutes !in DELAY_OPTIONS_MIN) "Choose one of the waiting times shown." else null
        else -> null
    }

    /** Asks for [edit]. Strengthening changes apply now; weakening ones start the wait (one at a time). */
    fun request(edit: BlockEdit, now: Long): EditResult {
        val s = expire(now)
        s.problem(edit)?.let { return EditResult.Refused(s, it) }
        if (edit is BlockEdit.Delay && edit.minutes == s.delayMin) return EditResult.Refused(s, "That is already your waiting time.")
        if (!s.weakens(edit) || !s.enabled) return EditResult.Applied(s.apply(edit))
        if (s.pending != null) return EditResult.Refused(s, "A change is already waiting. Finish or cancel it first.")
        val ready = now + s.delayMin * MIN_MS
        val change = PendingChange(edit, now, ready, ready + CONFIRM_WINDOW_MIN * MIN_MS)
        return EditResult.Waiting(s.copy(pending = change), change)
    }

    /** Applies the waiting change if its delay is over and the confirm window is still open. */
    fun confirmPending(now: Long): EditResult {
        val s = expire(now)
        val p = s.pending ?: return EditResult.Refused(s, "There is no change waiting.")
        if (now < p.readyMs) return EditResult.Refused(s, "Not yet. This change can be confirmed in ${minutesLeft(p.readyMs - now)}.")
        return EditResult.Applied(s.apply(p.edit).copy(pending = null))
    }

    fun cancelPending(): BlockSettings = copy(pending = null)

    /** Drops a waiting change whose confirm window has closed. */
    fun expire(now: Long): BlockSettings = if (pending?.isExpired(now) == true) copy(pending = null) else this

    /** Records the filter being stopped from outside the app. The wait cannot be enforced against Android itself. */
    fun markRevoked(now: Long): BlockSettings = if (enabled) copy(revoked = true, revokedMs = now) else this

    fun clearRevoked(): BlockSettings = copy(revoked = false, revokedMs = 0)

    fun addHits(hits: List<BlockedHit>): BlockSettings {
        if (hits.isEmpty()) return this
        val merged = (hits.asReversed() + log).distinctBy { it.name to it.atMs / MIN_MS }.take(MAX_LOG)
        return copy(log = merged, blockedTotal = blockedTotal + hits.size)
    }

    fun clearLog(): BlockSettings = copy(log = emptyList())
}

fun strictness(r: ResolverChoice): Int = when (r) { ResolverChoice.FAMILY -> 2; ResolverChoice.CLOUDFLARE -> 1; ResolverChoice.NETWORK -> 0 }

fun minutesLeft(ms: Long): String {
    val m = (ms + MIN_MS - 1) / MIN_MS
    return if (m <= 1) "a minute" else if (m < 60) "$m minutes" else "${m / 60} h ${m % 60} min"
}

// ── Typing a site name ───────────────────────────────────────────────────────

/**
 * Turns what the person typed or pasted ("https://www.Example.com/page?x=1", "example.com:8080") into the bare name to
 * block, or null if it isn't a usable site name. Addresses that are plain numbers are refused: the filter works on
 * names, and blocking an address would be a false promise.
 */
fun normalizeDomain(input: String): String? {
    var s = input.trim().lowercase()
    if (s.isEmpty() || s.length > 400) return null
    s = s.substringAfter("://", s)
    s = s.substringBefore('/').substringBefore('?').substringBefore('#')
    s = s.substringAfterLast('@')
    if (s.startsWith("[")) return null
    s = s.substringBefore(':').trim('.')
    if (s.startsWith("www.")) s = s.removePrefix("www.")
    if (s.any { it.code > 127 }) s = runCatching { IDN.toASCII(s) }.getOrNull()?.lowercase() ?: return null
    if (s.length !in 3..253 || '.' !in s) return null
    val labels = s.split('.')
    if (labels.any { it.isEmpty() || it.length > 63 || it.startsWith("-") || it.endsWith("-") }) return null
    if (!s.all { it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '.' }) return null
    val tld = labels.last()
    if (tld.length < 2 || tld.all { it in '0'..'9' }) return null
    return s
}

// ── Saving ───────────────────────────────────────────────────────────────────

private fun BlockEdit.toJson(): JSONObject = JSONObject().apply {
    when (this@toJson) {
        is BlockEdit.Master -> put("k", "master").put("on", on)
        is BlockEdit.Flag -> put("k", "flag").put("f", flag.name).put("on", on)
        is BlockEdit.AddCustom -> put("k", "addCustom").put("n", name)
        is BlockEdit.RemoveCustom -> put("k", "rmCustom").put("n", name)
        is BlockEdit.AddAllowed -> put("k", "addAllowed").put("n", name)
        is BlockEdit.RemoveAllowed -> put("k", "rmAllowed").put("n", name)
        is BlockEdit.Delay -> put("k", "delay").put("m", minutes)
        is BlockEdit.Resolver -> put("k", "resolver").put("r", choice.name)
    }
}

private fun parseEdit(o: JSONObject?): BlockEdit? {
    o ?: return null
    return when (o.optString("k")) {
        "master" -> BlockEdit.Master(o.optBoolean("on"))
        "flag" -> runCatching { BlockEdit.Flag(BlockFlag.valueOf(o.optString("f")), o.optBoolean("on")) }.getOrNull()
        "addCustom" -> o.optString("n").takeIf { it.isNotEmpty() }?.let { BlockEdit.AddCustom(it) }
        "rmCustom" -> o.optString("n").takeIf { it.isNotEmpty() }?.let { BlockEdit.RemoveCustom(it) }
        "addAllowed" -> o.optString("n").takeIf { it.isNotEmpty() }?.let { BlockEdit.AddAllowed(it) }
        "rmAllowed" -> o.optString("n").takeIf { it.isNotEmpty() }?.let { BlockEdit.RemoveAllowed(it) }
        "delay" -> BlockEdit.Delay(o.optInt("m", DEFAULT_DELAY_MIN))
        "resolver" -> runCatching { BlockEdit.Resolver(ResolverChoice.valueOf(o.optString("r"))) }.getOrNull()
        else -> null
    }
}

fun BlockSettings.toJson(): JSONObject = JSONObject().apply {
    put("on", enabled); put("adult", adult); put("gambling", gambling); put("safe", safeSearch)
    put("yt", youtubeRestricted); put("loop", closeLoopholes); put("resolver", resolver.name); put("delay", delayMin)
    put("custom", JSONArray(custom.toList())); put("allowed", JSONArray(allowed.toList()))
    put("total", blockedTotal); put("revoked", revoked); put("revokedMs", revokedMs)
    pending?.let { p ->
        put("pending", JSONObject().put("edit", p.edit.toJson()).put("req", p.requestedMs).put("ready", p.readyMs).put("exp", p.expiresMs))
    }
    put("log", JSONArray().apply {
        log.forEach { put(JSONObject().put("n", it.name).put("r", it.reason.name).put("t", it.atMs)) }
    })
}

private fun JSONArray?.names(limit: Int): Set<String> {
    this ?: return emptySet()
    val out = LinkedHashSet<String>()
    for (i in 0 until length()) {
        val n = optString(i).takeIf { it.isNotEmpty() }?.let { normalizeDomain(it) } ?: continue
        out.add(n)
        if (out.size >= limit) break
    }
    return out
}

fun parseBlockSettings(o: JSONObject?): BlockSettings {
    o ?: return BlockSettings()
    val d = BlockSettings()
    val pendingObj = o.optJSONObject("pending")
    val pendingEdit = parseEdit(pendingObj?.optJSONObject("edit"))
    val pending = if (pendingObj != null && pendingEdit != null) {
        PendingChange(pendingEdit, pendingObj.optLong("req"), pendingObj.optLong("ready"), pendingObj.optLong("exp"))
    } else null
    val hits = ArrayList<BlockedHit>()
    o.optJSONArray("log")?.let { arr ->
        for (i in 0 until minOf(arr.length(), MAX_LOG)) {
            val h = arr.optJSONObject(i) ?: continue
            val reason = runCatching { BlockReason.valueOf(h.optString("r")) }.getOrNull() ?: continue
            hits.add(BlockedHit(h.optString("n"), reason, h.optLong("t")))
        }
    }
    return BlockSettings(
        enabled = o.optBoolean("on", d.enabled),
        adult = o.optBoolean("adult", d.adult),
        gambling = o.optBoolean("gambling", d.gambling),
        safeSearch = o.optBoolean("safe", d.safeSearch),
        youtubeRestricted = o.optBoolean("yt", d.youtubeRestricted),
        closeLoopholes = o.optBoolean("loop", d.closeLoopholes),
        custom = o.optJSONArray("custom").names(MAX_CUSTOM).filterNot { listed(ALWAYS_ALLOWED, it) }.toSet(),
        allowed = o.optJSONArray("allowed").names(MAX_ALLOWED),
        resolver = runCatching { ResolverChoice.valueOf(o.optString("resolver")) }.getOrDefault(d.resolver),
        delayMin = o.optInt("delay", d.delayMin).let { if (it in DELAY_OPTIONS_MIN) it else DEFAULT_DELAY_MIN },
        pending = pending,
        log = hits,
        blockedTotal = o.optLong("total", 0).coerceAtLeast(0),
        revoked = o.optBoolean("revoked", false),
        revokedMs = o.optLong("revokedMs", 0)
    )
}
