package com.holysteps.app.data

internal fun coachNextStep(sleep: String, worries: Int, base: String): String {
    val steps = mutableListOf<String>()
    when (sleep) {
        "poor" -> steps.add("After a rough night, give yourself a slower start. Rest or try a few minutes of gentle movement.")
        "okay" -> steps.add("Start with a short warm-up. Check your energy before deciding how much to do.")
        "great" -> steps.add("You slept well. Start with an easy warm-up and see how you feel.")
    }
    if (worries == 1) steps.add("Before you start, take a quiet minute and choose one small step you can manage today.")
    if (worries > 1) steps.add("You have several things on your mind. Pick one priority and leave the rest for later.")
    if (sleep != "poor" && worries == 0) steps.add(base)
    return steps.joinToString(" ")
}
