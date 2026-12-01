package com.holysteps.app.data

import androidx.compose.runtime.compositionLocalOf

/**
 * Which flavour of HolySteps a person uses. Chosen on the first onboarding screen and
 * changeable in Profile at any time.
 *
 *  - [FAITH]    the app as it has always been: Bible, prayer, Christian music, Faith Chat.
 *  - [WELLNESS] the same fitness, walking, cycle, leagues and challenges, with no Bible, prayer,
 *               Christian music or church wording anywhere: screens, notifications, the AI coach
 *               and the Freedom programme all use plain-language, non-religious content.
 *
 * Anyone who already had the app before this existed has no stored choice and stays on [FAITH].
 */
enum class ContentMode(val label: String, val emoji: String, val blurb: String) {
    FAITH(
        "Faith", "✝️",
        "Everything in HolySteps, including Bible journeys, prayer, Christian music and faith coaching."
    ),
    WELLNESS(
        "Wellness", "🌿",
        "Fitness, walking, sleep and mind tools. No Bible, prayer or Christian content anywhere."
    );

    val isFaith: Boolean get() = this == FAITH

    companion object {
        fun fromName(name: String?): ContentMode =
            values().firstOrNull { it.name == name } ?: FAITH
    }
}

/** Read by any screen that has to word something differently for Wellness users; provided once at the app root. */
val LocalContentMode = compositionLocalOf { ContentMode.FAITH }

private val FAITH_WORDS = Regex(
    "\\b(god|gods|lord|jesus|christ|christian|christians|holy|pray|prayer|prayers|praying|prayed|psalm|psalms|proverbs|" +
        "scripture|scriptures|bible|biblical|amen|spirit|gospel|church|churches|sermon|worship|bless|blessed|blessing|blessings|" +
        "heaven|heavenly|faith|faithful|savior|saviour|salvation|sin|sins|sinful|repent|repentance|temple|angel|angels|" +
        "devotional|devotion|verse|verses|hallelujah|praise|grace|lord's|father in|emmaus|sabbath|disciples?|apostle|" +
        "paul|peter|david|moses)\\b",
    RegexOption.IGNORE_CASE
)

/** True when [text] contains wording that only makes sense inside a faith setting. Used to keep Wellness content clean. */
fun looksFaith(text: String): Boolean = FAITH_WORDS.containsMatchIn(text)

/** The first faith word found, for test failure messages. */
fun firstFaithWord(text: String): String? = FAITH_WORDS.find(text)?.value

/** Ambience name as shown in [mode]: the old "Sanctuary pad" is a plain "Soft pad" for Wellness users. */
fun Soundscape.labelFor(mode: ContentMode): String =
    if (this == Soundscape.SANCTUARY && !mode.isFaith) "Soft pad" else label
