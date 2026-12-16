package com.holysteps.app.data

/**
 * Wellness wording for the mood, worry and new-parent check-ins (privacy/regulatory review M1, Dec 15): they are
 * wellness self-reflections, not screenings or diagnoses, so the app shows no instrument names (PHQ-9, GAD-2, EPDS)
 * and no clinical labels ("moderate depression"). The questions and the safety help (any answer above the lowest on
 * the self-harm question shows the crisis card, with no hotline numbers) are unchanged.
 */
object WellnessCheckIn {
    const val NOTE = "A wellness check-in, not a screening or diagnosis. You can share it with your doctor if you'd like."

    /** The mood check-in's result in everyday words (0-27). */
    fun moodLabel(score: Int): String = when {
        score <= 4 -> "Mostly okay"; score <= 9 -> "Some harder days"; score <= 14 -> "Many harder days"
        score <= 19 -> "A heavy stretch"; else -> "A very heavy stretch"
    }

    /** The worry check-in's result in everyday words (0-21). */
    fun worryLabel(score: Int): String = when {
        score <= 4 -> "Mostly calm"; score <= 9 -> "Some worry"; score <= 14 -> "A lot of worry"; else -> "Worry most days"
    }
}
