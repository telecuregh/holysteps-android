package com.holysteps.app.data

/**
 * Words that mean someone may be thinking about suicide or self-harm (English and Spanish), matched in lowercase.
 * Used by the AI chat and the journal: a match shows the local crisis card on the phone before anything else, and a
 * journal entry with a match goes to the AI only if the person taps "Send to AI anyway".
 */
object CrisisWords {
    val WORDS = listOf(
        "kill myself", "killing myself", "suicide", "suicidal", "self harm", "self-harm", "hurt myself", "hurting myself",
        "cut myself", "cutting myself", "want to die", "wanna die", "wish i was dead", "wish i were dead", "end it all",
        "end my life", "ending my life", "take my life", "taking my life", "don't want to live", "dont want to live",
        "do not want to live", "don't want to be alive", "dont want to be alive", "no reason to live", "better off dead",
        "better off without me", "overdose", "suicid",
        "matarme", "quitarme la vida", "me quiero morir", "quiero morirme", "quiero morir", "hacerme daño", "lastimarme",
        "autolesi", "acabar con todo", "no quiero vivir",
    )

    fun matches(text: String): Boolean {
        val t = text.lowercase(java.util.Locale.ROOT).replace('’', '\'')
        return WORDS.any { t.contains(it) }
    }

    // The crisis card's words: the same in every country, no hotline names or numbers, the dialer opens empty.
    const val TITLE = "You don't have to carry this alone"
    const val ACT_NOW = "If you might act on these thoughts, call your local emergency number now."
    const val TRUSTED = "Reach someone you trust and tell them how you're feeling. Ask them to stay with you."
    const val CALL = "Call your local emergency number"
    const val SAFETY_PLAN = "Open my safety plan"
    /** The safety plan screen (on the phone only). */
    const val SAFETY_PLAN_ROUTE = "np_safety"

    /** The id of the local note the chat shows as a crisis card, before any AI reply. */
    const val CHAT_NOTE_ID_PREFIX = "local-crisis-"

    /** The reflection saved with a journal entry that matched and was not sent to the AI. */
    fun journalReflection(faith: Boolean): String =
        "Thank you for writing this down. $ACT_NOW $TRUSTED" +
            if (faith) "\n\n\"The LORD is near to those who have a broken heart, and saves those who have a crushed spirit.\" — Psalm 34:18" else ""
}
