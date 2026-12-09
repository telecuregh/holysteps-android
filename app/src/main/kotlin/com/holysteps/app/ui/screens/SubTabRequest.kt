package com.holysteps.app.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A one-time ask to open a main tab on a given sub-tab. Without it the tab comes back on whichever
 *  sub-tab was showing last, so "Do it now" from a circle landed back on Together. */
object SubTabRequest {
    var fitness by mutableStateOf<Int?>(null)
    var faith by mutableStateOf<Int?>(null)
    /** Set by Fitness › Together just before it opens Habit Circles, so the screen follows Faith in Fitness there. */
    var circlesFromFitness by mutableStateOf(false)
}
