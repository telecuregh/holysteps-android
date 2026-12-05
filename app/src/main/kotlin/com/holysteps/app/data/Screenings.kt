package com.holysteps.app.data

/**
 * GAD-7 (anxiety) and AUDIT-C (alcohol): the two screenings USPSTF recommends next to the PHQ-9 that were missing.
 * USPSTF 2023 (B): screen adults 64 and younger for anxiety, pregnant and postpartum people included. USPSTF 2018 (B):
 * screen adults 18+ for unhealthy alcohol use; AUDIT-C is one of the recommended tools. Scores are kept on this phone
 * only (MenCare.saveScale), each scale in its own history. A screening, never a diagnosis.
 */
object GAD7 {
    /** Spitzer et al. 2006, exact wording. "Over the last 2 weeks, how often have you been bothered by the following?" */
    val ITEMS = listOf(
        "Feeling nervous, anxious, or on edge",
        "Not being able to stop or control worrying",
        "Worrying too much about different things",
        "Trouble relaxing",
        "Being so restless that it is hard to sit still",
        "Becoming easily annoyed or irritable",
        "Feeling afraid, as if something awful might happen",
    )
    val ANSWERS = PHQ.ANSWERS
    const val MAX = 21
    const val HISTORY_KEY = "gad7"

    fun score(answers: List<Int>): Int = answers.take(ITEMS.size).sumOf { it.coerceIn(0, 3) }

    /** 0–4 minimal, 5–9 mild, 10–14 moderate, 15–21 severe. */
    fun band(score: Int) = when {
        score <= 4 -> "Minimal"; score <= 9 -> "Mild"; score <= 14 -> "Moderate"; else -> "Severe"
    }

    /** 10 or more is the usual point to talk with a doctor or counselor. */
    fun worthFollowUp(score: Int) = score >= 10

    fun advice(score: Int): String = when {
        score >= 15 -> "That's a lot of anxiety to carry. Please see a doctor or counselor soon. Anxiety at this level responds well to treatment."
        score >= 10 -> "This suggests anxiety that's worth talking over with a doctor or counselor. Treatment and talking therapies help most people."
        score >= 5 -> "Some mild anxiety. Slow breathing, movement, sleep and time with people help. If it lasts or grows, talk to your doctor."
        else -> "Few signs of anxiety right now. Keep doing what's working."
    }
}

object AuditC {
    /** AUDIT-C (Bush et al. 1998), about the past year. One drink = 12 oz beer, 5 oz wine or 1.5 oz liquor. */
    data class Question(val text: String, val answers: List<String>)

    val QUESTIONS = listOf(
        Question("How often did you have a drink containing alcohol in the past year?",
            listOf("Never", "Monthly or less", "2 to 4 times a month", "2 to 3 times a week", "4 or more times a week")),
        Question("How many drinks containing alcohol did you have on a typical day when you were drinking?",
            listOf("1 or 2", "3 or 4", "5 or 6", "7 to 9", "10 or more")),
        Question("How often did you have six or more drinks on one occasion in the past year?",
            listOf("Never", "Less than monthly", "Monthly", "Weekly", "Daily or almost daily")),
    )
    const val MAX = 12
    const val HISTORY_KEY = "auditc"
    const val DRINK_SIZE = "One drink is 12 oz of beer, 5 oz of wine, or 1.5 oz of liquor."

    /** "Never" on the first question ends it: the score is 0 and the other two aren't asked. */
    fun onlyFirstQuestion(answers: List<Int?>): Boolean = answers.firstOrNull() == 0

    fun score(answers: List<Int>): Int =
        if (answers.firstOrNull() == 0) 0 else answers.take(3).sumOf { it.coerceIn(0, 4) }

    /** Positive screen: 4 or more for men, 3 or more for women (and when sex isn't known, the lower cut-off). */
    fun cutoff(gender: UserGender): Int = if (gender == UserGender.MALE) 4 else 3

    fun positive(score: Int, gender: UserGender): Boolean = score >= cutoff(gender)

    fun advice(score: Int, gender: UserGender, pregnant: Boolean = false): String = when {
        pregnant && score > 0 -> "No amount of alcohol is known to be safe in pregnancy. If it's hard to stop, your doctor or midwife can help, without judgment."
        score >= 8 -> "Your drinking may be harming your health. Please talk with a doctor. If you drink heavily every day, don't stop all at once on your own: stopping suddenly can be dangerous, and a doctor can help you do it safely."
        positive(score, gender) -> "This is above the low-risk range. Cutting back usually helps sleep, mood, weight and blood pressure within weeks. A doctor can help you make a plan."
        score > 0 -> "Within the low-risk range. Less is still better for your health."
        else -> "No alcohol in the past year."
    }

    fun band(score: Int, gender: UserGender): String = when {
        score >= 8 -> "High"
        positive(score, gender) -> "Above low-risk"
        else -> "Low-risk"
    }
}
