package com.holysteps.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first

/**
 * Weekly leagues are opt-in (D4). Nobody is placed in a league until they choose "Join this week's league", and accounts
 * that were placed in one automatically before are taken out until they join themselves. Other members see a nickname
 * ("Walker 4821", made once on this phone) unless the person chooses to show their name. Steps shown to strangers are
 * consumer health data (WA MHMDA), so joining is a separate, plain-language consent.
 *
 * Kept on the phone (and in the encrypted backup): whether they joined, whether their name shows, and the nickname.
 */
object LeagueConsent {
    const val PREFS = "hs_league"
    private const val K_IN = "opted_in"
    private const val K_SHOW_NAME = "show_name"
    private const val K_NICK = "nick"
    private const val K_OLD_ROW_GONE = "auto_row_removed"

    const val TITLE = "Join this week's league?"
    const val BODY = "HolySteps will receive your daily step totals and show your weekly steps and active days to about 20 other members of your league. This is health data. It is used only to run the league and keep it fair. You can leave anytime, which removes you from the league."
    const val NAME_CHOICE = "Show my name instead of my nickname"
    const val NICK_NOTE = "Others see you as {0}."
    const val JOIN = "Join the league"
    const val NOT_NOW = "Not now"
    const val LEAVE = "Leave the league"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun optedIn(ctx: Context): Boolean = prefs(ctx).getBoolean(K_IN, false)
    fun showName(ctx: Context): Boolean = prefs(ctx).getBoolean(K_SHOW_NAME, false)

    fun setShowName(ctx: Context, showName: Boolean) { prefs(ctx).edit().putBoolean(K_SHOW_NAME, showName).apply() }

    /** Joining or leaving also answers "Keep competing in leagues?" for an earlier player. */
    fun set(ctx: Context, optedIn: Boolean, showName: Boolean) {
        prefs(ctx).edit().putBoolean(K_IN, optedIn).putBoolean(K_SHOW_NAME, showName).putBoolean(K_KEEP_ASK, false).apply()
    }

    /** "Walker 4821": made once with a secure random number, then kept (not taken from the account id). */
    @Synchronized fun nickname(ctx: Context): String {
        val p = prefs(ctx)
        p.getString(K_NICK, null)?.takeIf { isNickname(it) }?.let { return it }
        val n = nicknameFor(1000 + java.security.SecureRandom().nextInt(9000))
        p.edit().putString(K_NICK, n).apply()
        return n
    }

    // ── Pure (LeagueConsentTest) ──────────────────────────────────────────────

    fun nicknameFor(number: Int): String = "Walker ${number.coerceIn(1000, 9999)}"
    fun isNickname(s: String): Boolean = Regex("^Walker [1-9][0-9]{3}$").matches(s)

    /** The name league members see: the nickname, unless the person chose to show their (non-blank) name. */
    fun displayName(showName: Boolean, realName: String, nickname: String): String =
        if (showName && realName.isNotBlank()) realName.trim().take(100) else nickname

    // ── People who already played in leagues before leagues were opt-in ──────
    //
    // Owner rule (Dec 8, 23:25): nobody loses league standing because of these fixes. Someone who was already playing
    // is asked once, "Keep competing in leagues?". Until they answer they stay in their league with their place and
    // level, shown only as their nickname. Only people an earlier version placed in a league automatically and who
    // never played are taken out (removeAutoRow).

    private const val K_KEEP_ASK = "keep_ask_pending"
    private const val K_SORTED = "legacy_sorted_"

    const val KEEP_TITLE = "Keep competing in leagues?"
    const val KEEP_BODY = "Leagues now ask first. Your place and level are kept, and until you choose, others see you only as {0}. If you keep competing, your weekly steps and active days keep showing to the members of your league. If you leave, your name and steps are removed."
    const val KEEP_YES = "Keep competing"
    const val KEEP_NO = "Leave leagues"

    /** An earlier player who hasn't answered "Keep competing in leagues?" yet (shown as their nickname meanwhile). */
    fun askingToKeep(ctx: Context): Boolean = prefs(ctx).getBoolean(K_KEEP_ASK, false)

    private const val K_KEEP_PROMPTED = "keep_prompted"
    /** The one-time "Keep competing in leagues?" dialog hasn't been shown yet (the Leagues screen keeps asking after). */
    private val keepPromptShown = java.util.concurrent.atomic.AtomicBoolean(false)
    fun keepPromptDue(ctx: Context): Boolean = !keepPromptShown.get() && !prefs(ctx).getBoolean(K_KEEP_PROMPTED, false)
    fun markKeepPrompted(ctx: Context) { keepPromptShown.set(true); prefs(ctx).edit().putBoolean(K_KEEP_PROMPTED, true).apply() }

    /** In a league right now: joined, or an earlier player who hasn't answered yet. */
    fun inLeague(ctx: Context): Boolean = optedIn(ctx) || askingToKeep(ctx)

    /**
     * Pure: did this account really play before leagues were opt-in? It must still be in a league ([hadLeague]) and
     * have opened Leagues ([sawLeagues], the first-open explainer) or have moved up or down a level ([tier] other than
     * the starting one), which only happens by competing.
     */
    fun playedBefore(hadLeague: Boolean, sawLeagues: Boolean, tier: Int?): Boolean =
        hadLeague && (sawLeagues || (tier != null && tier != DEFAULT_LEAGUE_TIER))

    /**
     * Once per account on this phone, for someone who hasn't joined: an earlier player is kept in their league and asked
     * (returns true without touching the league); anyone else is taken out with [removeAutoRow]. Returns true when the
     * person is now waiting to answer.
     */
    suspend fun sortEarlierMembers(ctx: Context, uid: String, optOut: suspend (leagueId: String?) -> Unit): Boolean {
        val p = prefs(ctx)
        if (optedIn(ctx) || uid.isBlank()) return false
        if (askingToKeep(ctx)) return true
        if (!p.getBoolean(K_SORTED + uid, false)) {
            val prefsNow = ctx.holyDataStore.data.first()
            val played = playedBefore(
                hadLeague = prefsNow[PrefKeys.LEAGUE_ID].orEmpty().isNotBlank(),
                sawLeagues = ExplainerSeen.has(ctx, "leagues"),
                tier = prefsNow[PrefKeys.LEAGUE_TIER])
            if (played && !p.getBoolean(K_OLD_ROW_GONE + uid, false)) {
                p.edit().putBoolean(K_KEEP_ASK, true).putBoolean(K_SORTED + uid, true).apply()
                return true
            }
            p.edit().putBoolean(K_SORTED + uid, true).apply()
        }
        removeAutoRow(ctx, uid, optOut)
        return false
    }

    // ── Accounts placed in a league automatically that never played ──────────

    /**
     * Once per phone, for someone who never joined: opts the account out (users/{uid}.leagueOptIn = false) and takes it
     * out of the league an earlier version put it in automatically (its row is deleted and its uid taken off the member
     * list, so its name and steps stop showing to strangers). [optOut] gets that league's id, or null when there is
     * none. Returns true when done (tried again at the next start otherwise).
     */
    suspend fun removeAutoRow(ctx: Context, uid: String, optOut: suspend (leagueId: String?) -> Unit): Boolean {
        val p = prefs(ctx)
        if (optedIn(ctx) || askingToKeep(ctx) || p.getBoolean(K_OLD_ROW_GONE + uid, false) || uid.isBlank()) return true
        val leagueId = ctx.holyDataStore.data.first()[PrefKeys.LEAGUE_ID].orEmpty()
        try { optOut(leagueId.ifBlank { null }) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { return false }
        ctx.holyDataStore.edit { it.remove(PrefKeys.LEAGUE_ID); it.remove(PrefKeys.LEAGUE_ID_WEEK) }
        p.edit().putBoolean(K_OLD_ROW_GONE + uid, true).apply()
        return true
    }

    // ── S15: the step totals earlier versions kept on the account ─────────────

    private const val K_TOTALS_GONE = "profile_totals_deleted_"

    /** Whether this account's old weeklySteps/prayerStreak were deleted from users/{uid} (done once, ProfileFields). */
    fun oldTotalsDeleted(ctx: Context, uid: String): Boolean = prefs(ctx).getBoolean(K_TOTALS_GONE + uid, false)
    fun markOldTotalsDeleted(ctx: Context, uid: String) { prefs(ctx).edit().putBoolean(K_TOTALS_GONE + uid, true).apply() }
}

/**
 * Step totals leave the phone only while the person is in something that needs them (S15): a league they joined, a
 * church step total they share, a group mission, or a money challenge they are settling. Otherwise the step-trust
 * report leaves its daily totals out. (The account's own profile never carries step totals or the prayer streak now:
 * see firebase/ProfileFields.)
 */
object StepSharing {
    /** Pure: in anything that uses step totals? */
    fun needed(league: Boolean, churchShares: Boolean, missions: Boolean): Boolean = league || churchShares || missions

    suspend fun needed(ctx: Context): Boolean = runCatching {
        val churchIds = ctx.holyDataStore.data.first()[PrefKeys.CHURCH_SHARE_IDS].orEmpty().split(',').any { it.isNotBlank() }
        needed(LeagueConsent.inLeague(ctx), churchIds, MissionBackgroundSync.load(ctx).isNotEmpty())
    }.getOrDefault(false)
}
