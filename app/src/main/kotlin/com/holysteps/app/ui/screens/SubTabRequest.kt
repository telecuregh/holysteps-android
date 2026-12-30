package com.holysteps.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A one-time ask to open a main tab on a given sub-tab. Without it the tab comes back on whichever
 *  sub-tab was showing last, so "Do it now" from a circle landed back on Together. */
object SubTabRequest {
    var fitness by mutableStateOf<Int?>(null)
    var faith by mutableStateOf<Int?>(null)
    /** Profile's sub-tab (0 Plan & account, 1 You, 2 App, 3 Help): "Turn off milestones" opens App. */
    var profileTarget by mutableStateOf<com.holysteps.app.data.FeatureSearch.ProfileTarget?>(null)
    var profile by mutableStateOf<Int?>(null)
    /** Set by Fitness › Together just before it opens Habit Circles, so the screen follows Faith in Fitness there. */
    var circlesFromFitness by mutableStateOf(false)
}
