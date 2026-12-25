package com.holysteps.app.data

/** Display-only context. Never persist or send the selected title to analytics. */
sealed class UpgradeChoice(val reason: PaywallReason, val plan: Plan) {
    data class Listening(val title: String, val length: String) : UpgradeChoice(PaywallReason.SANCTUARY, Plan.FAITH)
    object Treadmill : UpgradeChoice(PaywallReason.GENERIC, Plan.FITNESS)
    object Widget : UpgradeChoice(PaywallReason.PREMIUM_VERSES, Plan.FAITH)
    fun headline() = when (this) {
        is Listening -> title
        Treadmill -> "Connect your treadmill"
        Widget -> "Make this widget yours"
    }
    fun detail(faith: Boolean) = when (this) {
        is Listening -> "$length · " + (if (faith) "Faith" else "Stillness") + " unlocks this recording and the full sleep library. Free stories stay available."
        Treadmill -> "Any plan unlocks live treadmill connections and workout imports. You can always enter a walk by hand."
        Widget -> "Faith includes photo backgrounds, themed prayers, daily reminders and artwork to share. The basic verse widget stays free."
    }
}
