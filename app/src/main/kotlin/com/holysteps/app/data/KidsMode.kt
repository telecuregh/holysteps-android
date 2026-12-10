package com.holysteps.app.data

/**
 * While a child's space (Kids profile) is open, HolySteps sends nothing about it and streams nothing (COPPA; teen legal
 * package §4.1): no feature counts, live-view pings or problem reports ([FeatureUse]), and no audio is fetched from the
 * server. Bedtime stories play only from recordings already saved on the phone (the parent gets them ready from the
 * grown-up side, Kids profiles → "Get bedtime stories ready"). A console recording that would stream is skipped.
 *
 * On from the moment the child's space opens until the parent's PIN closes it, including the story player the child
 * opens from there. Teens can't make Kids profiles ([TeenProfile]). Same switch as the iPhone's KidsMode.
 */
object KidsMode {
    @Volatile var active: Boolean = false

    /** Pure: may audio from [url] play while a child's space is open? Only a file already on the phone. */
    fun mayPlay(url: String?, kids: Boolean = active): Boolean =
        !kids || url.isNullOrBlank() || url.startsWith("file:") || url.startsWith("/") || url.startsWith("content:")
}
