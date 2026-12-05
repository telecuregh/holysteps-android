package com.holysteps.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Opens the plans sheet from anywhere, even a component that has no view model (a grayed-out paid tile or row: see
 * ToolGrid's ToolTile and Modifier.lockedLook). AppViewModel listens and calls showPaywall with the reason, so the sheet
 * names the plan that opens that feature.
 */
object PlansSheet {
    private val _requests = MutableSharedFlow<PaywallReason>(extraBufferCapacity = 4)
    val requests: SharedFlow<PaywallReason> = _requests.asSharedFlow()

    fun open(reason: PaywallReason = PaywallReason.GENERIC) { _requests.tryEmit(reason) }
}

/** The plans sheet's reason for a paid feature, so its message and suggested plan fit what was tapped. */
fun Feature.paywallReason(): PaywallReason = when (this) {
    Feature.BIBLE_JOURNEYS -> PaywallReason.PREMIUM_JOURNEY
    Feature.VERSES_PREMIUM -> PaywallReason.PREMIUM_VERSES
    Feature.SANCTUARY_FULL -> PaywallReason.SANCTUARY
    Feature.BIBLE_AUDIO -> PaywallReason.BIBLE_AUDIO
    Feature.DEVOTIONAL_PLANS -> PaywallReason.PREMIUM_DEVOTIONAL
    Feature.FAMILY_RELAY -> PaywallReason.FAMILY_RELAY
    Feature.PRAYER_WALK_MAP -> PaywallReason.PRAYER_WALK_MAP
    Feature.ADAPTIVE_COACH -> PaywallReason.ADAPTIVE_COACH
    Feature.FORM_COACH -> PaywallReason.CAMERA_FORM_COACH
    Feature.WALK_PLUS -> PaywallReason.WALK_PLUS
    Feature.WALK_AI_CHECK -> PaywallReason.WALK_AI_CHECK
    Feature.REAL_STAKES -> PaywallReason.REAL_STAKES_CHALLENGE
    Feature.WEARABLE_INSIGHTS -> PaywallReason.WEARABLE_INSIGHTS
    Feature.CYCLE_INSIGHTS -> PaywallReason.CYCLE_INSIGHTS
    Feature.PARTNER_COACHING -> PaywallReason.PARTNER_COACHING
    Feature.TRENDS -> PaywallReason.TRENDS
    Feature.MENS_HEALTH -> PaywallReason.MENS_HEALTH
    Feature.MENS_MIND_AUDIO -> PaywallReason.MENS_MIND_AUDIO
    Feature.WOMEN_MIND_AUDIO -> PaywallReason.WOMEN_MIND_AUDIO
    Feature.AI_UNLIMITED -> PaywallReason.AI_CHAT_LIMIT
    Feature.LIVE_ROOMS -> PaywallReason.LIVE_ROOMS
    Feature.HABIT_TEMPLATES -> PaywallReason.HABIT_CIRCLES
    Feature.BABY_TRACKER -> PaywallReason.BABY_TRACKER
    Feature.BODY_ENERGY -> PaywallReason.BODY_ENERGY
    Feature.HYMNS -> PaywallReason.HYMNS
    Feature.BIBLE_NOTES -> PaywallReason.BIBLE_NOTES
    Feature.JOURNAL_HISTORY -> PaywallReason.JOURNAL_LIMIT
    Feature.CREATE_GROUP -> PaywallReason.CREATE_GROUP
    Feature.CHURCH -> PaywallReason.CHURCH
    else -> PaywallReason.GENERIC
}
