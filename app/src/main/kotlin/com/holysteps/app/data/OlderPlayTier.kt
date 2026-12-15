package com.holysteps.app.data

/**
 * Rules for the older Google Play tiers (the single subscriptions from before the four plans), kept apart from the
 * view model so they can be tested. Play on the phone is the authority; the account doc only tells the phone when
 * to ask Play again, and keeps a subscription bought on another Google account open while Google's date is ahead.
 */
object OlderPlayTier {
    /** The server has Google's verified end date for an older Play subscription on this account, and it's still ahead. */
    fun serverVouches(acct: WebStore.Account, now: Long): Boolean =
        acct.isPremium && !acct.adminGrantedPremium && acct.playExpiresAt > now

    /**
     * True when this phone still treats an older Play tier as open ([localPremium], not from a license or an admin
     * grant) but the account doc says it has ended: the server cleared it or Google's end date has passed.
     */
    fun needsPlayRecheck(localPremium: Boolean, grantOrLicense: Boolean, acct: WebStore.Account, now: Long): Boolean =
        localPremium && !grantOrLicense && !serverVouches(acct, now)
}
