package com.holysteps.app.data

// ═══════════════════════════════════════════════════════════════════════════════
// Freedom for Wellness mode: the same private help, with no Bible, prayer or church wording. Faith mode keeps every
// word it has today; these are the replacements a Wellness user sees:
//   - guided urge sessions (original scripts, so they are read by the phone voice, never mixed with a recorded pack)
//   - a thought of the day per struggle, and thoughts for after a slip
//   - helplines without the Christian recovery group
//   - the quick messages sent to a trusted person or accountability partner
// A unit test scans every string here for faith wording.
// ═══════════════════════════════════════════════════════════════════════════════

/** The line in each urge session that is specific to what the person is fighting. */
private val WELLNESS_URGE_SPECIFIC: Map<UrgeFamily, String> = mapOf(
    UrgeFamily.EYES to
        "Turn the phone face down, or move to a room where other people are. You do not have to look. You made a decision earlier about how you want to treat your time and your attention, and you can keep that decision right now.",
    UrgeFamily.MONEY to
        "The win you are picturing is not real. What is real is your family, your bills and your peace of mind. Close the app and step away from your money for tonight. Chasing what you lost only loses more.",
    UrgeFamily.SUBSTANCE to
        "Move away from the bottle, the pack, or whatever is calling you. Change rooms. Pour yourself a cold glass of water and sip it slowly. Your body is asking for relief, and there are better ways to give it.",
    UrgeFamily.SCREEN to
        "Put the controller or the phone down, and stand up. Look out of a window, or step outside for a minute. Your time is yours, and you get to choose what this hour is for.",
    UrgeFamily.GENERAL to
        "Create a little distance from whatever is pulling at you. Get up, change rooms and drink a glass of water. Small movements break the loop."
)

private fun wellnessUrgeScript(specific: String) = """
You reached for help instead of giving in, and that took real strength. I am here with you for the next few minutes.

[PAUSE 2 SECONDS]

Here is a fact about every urge. It behaves like a wave: it builds, it peaks, and then it fades. You do not need to beat it forever. You only need to get through this one.

[PAUSE 2 SECONDS]

Let us settle your body first. Breathe in gently through your nose, then let the air out slowly, a little longer than the breath in.

[BREATHE CALM 4]

Good. Now simply observe the urge without following it. Where do you feel it? In your chest, your stomach, your hands? Watch it the way you would watch a wave from the beach.

[PAUSE 6 SECONDS]

$specific

[PAUSE 4 SECONDS]

Ask yourself what sits underneath this feeling. Are you tired, lonely, stressed, angry or bored? An urge is often a request for something real. You can meet that need in a way that leaves you better off, not worse.

[PAUSE 6 SECONDS]

Remember this. You have already survived every urge you have ever had, including the ones that felt impossible. This one will pass as well.

[PAUSE 4 SECONDS]

Say these words quietly, or in your head. I do not want to do this. I am going to get through the next hour. I am choosing the person I want to be tomorrow.

[PAUSE 4 SECONDS]

Notice how the wave has already changed. It is lower than when we started, and you are still here, still choosing.

Now decide on your next step. Call someone you trust. Go for a short walk. Or stay here and keep breathing for a little longer. Whatever you choose, you are not doing this alone.
""".trimIndent()

val WELLNESS_URGE_JOURNEYS: List<SanctuaryJourney> = UrgeFamily.values().map { f ->
    SanctuaryJourney(
        id = "w" + f.journeyId,
        // Neutral on purpose: this title shows in the playback notification.
        title = "A quiet moment", subtitle = "Ride it out",
        moment = SanctuaryMoment.ANXIOUS, script = wellnessUrgeScript(WELLNESS_URGE_SPECIFIC.getValue(f)),
        soundscape = Soundscape.SANCTUARY, scene = SceneKind.NIGHT, breath = BreathPattern.CALM
    )
}

// ── A thought of the day, per struggle (original text; the reference stays empty) ─────────────────────────────────

private fun t(text: String) = FreedomVerse(text, "")

private val W_ANY = listOf(
    t("Every urge you ride out makes the next one weaker."),
    t("You do not have to win forever. You only have to win this hour."),
    t("A slip is a data point, not a verdict.")
)

fun wellnessFreedomThoughts(kind: FreedomKind): List<FreedomVerse> = when (kind) {
    FreedomKind.PORN -> listOf(
        t("Decide before the moment. The version of you at noon is wiser than the one at midnight."),
        t("Distance beats willpower. Make the wrong choice slow and the right choice easy."),
        t("Behind every image is a real person with a real life."),
        t("Shame is a bad coach. Honesty and a plan are better.")
    )
    FreedomKind.GAMBLING -> listOf(
        t("Money that is gone is gone. Chasing it only makes the hole bigger."),
        t("The big win is the hook. It is also the trap."),
        t("Enough is a place you can arrive at."),
        t("Small and steady beats fast and risky, every time.")
    )
    FreedomKind.ALCOHOL, FreedomKind.DRUGS -> listOf(
        t("A craving is a wave. It rises, peaks and falls."),
        t("Remember the whole story, not just the first hour."),
        t("You only ever have to get through today."),
        t("Rest, food and water make every craving weaker.")
    )
    FreedomKind.SMOKING -> listOf(
        t("Cravings pass within minutes. Breathe slowly and let this one go by."),
        t("Every cigarette you do not smoke is a small win for your lungs and your wallet."),
        t("Change the routine that goes with it, and the habit loses its hook."),
        t("You are not giving something up. You are getting your breath back.")
    )
    FreedomKind.GAMING, FreedomKind.SCROLLING -> listOf(
        t("What you measure, you can change."),
        t("Attention is the most valuable thing you own. Spend it on purpose."),
        t("Friction is the cheapest self-control. Make it harder to reach."),
        t("Time you get back is worth spending on something you will remember.")
    )
    FreedomKind.OTHER, FreedomKind.PRIVATE -> W_ANY
}

/** Thoughts for after a slip (kept in the same positions the Faith verses use). */
val WELLNESS_SLIP_THOUGHTS = listOf(
    t("A slip is information, not a verdict on who you are."),
    t("Telling the truth about it is the first step back."),
    t("People change by getting back up, again and again."),
    t("Every day is a fresh chance to begin again.")
)

const val WELLNESS_SLIP_COMMITMENT =
    "I slipped, and I am not going to pretend I did not. I am not going to give up either. I will tell someone, look at what led to it, change one thing, and begin again today."

/** A secular support group that covers any habit or addiction. */
val HELP_SMART = FreedomHelpline(
    "SMART Recovery", "Free, science-based, non-religious recovery meetings and tools, online and in person, for any habit or addiction.",
    web = "https://www.smartrecovery.org"
)

// ── Messages to a trusted person or accountability partner ───────────────────

val WELLNESS_PARTNER_ENCOURAGEMENTS = listOf(
    "Thinking of you 💛",
    "Proud of you. Keep going.",
    "I'm here if you want to talk.",
    "One day at a time. You've got this 💪"
)
const val WELLNESS_PARTNER_STRUGGLING_TEXT = "I'm struggling right now. Could you call me or check in?"
const val WELLNESS_PARTNER_SLIP_TEXT = "I slipped, and I'm starting again. Please check in on me."
const val WELLNESS_TRUSTED_TEXT = "I'm struggling right now. Can you call me?"

fun partnerEncouragements(faith: Boolean) = if (faith) PARTNER_ENCOURAGEMENTS else WELLNESS_PARTNER_ENCOURAGEMENTS
fun partnerStrugglingText(faith: Boolean) = if (faith) PARTNER_STRUGGLING_TEXT else WELLNESS_PARTNER_STRUGGLING_TEXT
fun partnerSlipText(faith: Boolean) = if (faith) PARTNER_SLIP_TEXT else WELLNESS_PARTNER_SLIP_TEXT
fun trustedText(faith: Boolean) = if (faith) TRUSTED_TEXT else WELLNESS_TRUSTED_TEXT
