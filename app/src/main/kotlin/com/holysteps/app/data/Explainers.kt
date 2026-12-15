package com.holysteps.app.data

import android.content.Context

/** Plain-English "what is this for?" cards for features people may not recognize from the name alone. */
data class Explainer(
    val id: String,          // also the base route it explains
    val emoji: String,
    val title: String,
    val what: String,
    val why: String,
    val how: List<String>,
    val privacy: String,
)

object Explainers {
    val all: List<Explainer> = listOf(
        Explainer("cycle", "🌸", "Cycle tracker",
            "Tracks where you are in your menstrual cycle and predicts your next period.",
            "Your energy, mood, sleep and appetite shift through the month. Knowing the phase lets HolySteps suggest workouts, rest and devotions that fit how you probably feel.",
            listOf("Enter the first day of your last period, your cycle length and period length.", "The Home ring shows your cycle day and phase; Cycle shows what to expect next.", "Log a period start when it comes and predictions adjust."),
            "Stays on your phone. Only shared if you invite a partner (daily tips, never raw dates) or post in a circle yourself. Predictions are estimates, not contraception or medical advice."),
        Explainer("mens_health", "💪", "Men's wellness",
            "A weekly rhythm of strength, rest and purpose for men.",
            "Consistency beats intensity. Each day has a focus so you always know the next right thing.",
            listOf("Check in daily to log how you feel.", "Follow the day's focus: train, recover, serve or reflect.", "Your streak and points grow as you show up."),
            "Your check-ins stay on your phone."),
        Explainer("vitality", "🌿", "Vitality",
            "Strength, balance and bone-health habits designed for women after menopause.",
            "This season of life calls for different goals than cycle tracking: staying strong, steady and rested.",
            listOf("Weekly targets for strength days, balance sessions and active minutes.", "The Home ring shows this week's progress.", "Pick a guided routine from the Coach."),
            "Stays on your phone."),
        Explainer("cycle_circles", "💗", "Cycle Circles",
            "A small, moderated support group (up to 12 people) for women to encourage each other.",
            "Some things are easier to share with a few trusted women than with the whole world.",
            listOf("Start a circle and share its invite code, or join with a code.", "Post encouragement or prayer requests; only circle members can read them.", "Report anything inappropriate; reported posts are reviewed and removed."),
            "Only the posts you write are shared with the circle, under your display name, or with no name if you choose. Your cycle dates are never shown."),
        Explainer("partner_coaching", "💞", "Partner Coaching",
            "Lets your partner get a short daily tip on how to support you, without seeing your data.",
            "Many partners want to help but don't know how. This gives them the 'what to do today' without exposing anything private.",
            listOf("Tap Invite my partner and send them the code; they enter it on their phone.", "They see a daily tip (for example 'cook dinner tonight, she may need rest'), never raw symptoms, mood or dates.", "You can pause or stop sharing at any time."),
            "Only the tip is shared, never your logs. You stay in control and can revoke access instantly."),
        Explainer("habit_circles", "⭕", "Habit Circles",
            "A small group that does one daily habit together, like walking, praying or reading.",
            "People keep habits longer when others are counting on them.",
            listOf("Create a circle (or join with a code), then choose the daily habit.", "Check in each day; some habits check in automatically when you finish them.", "The calendar shows how many of you showed up. You can cheer each other on."),
            "Members see your display name and when you check in. Your streak and the days you missed are shown only to you."),
        Explainer("family_relay", "🔥", "Family Faith Relay",
            "A household takes turns carrying one daily 'baton' of prayer or encouragement.",
            "It makes faith a shared family rhythm, not something each person does alone.",
            listOf("Start a relay for your household or join with an invite code.", "Each day the baton passes to the next family member.", "Pass it on after you've completed the day's moment."),
            "Only your display name and baton activity are visible to your household."),
        Explainer("leagues", "🏆", "Leagues",
            "A friendly weekly steps competition against about 20 people at a similar level.",
            "A little healthy competition makes it easier to keep walking.",
            listOf("You're placed in a league automatically. Steps and active days count.", "At the end of the week the top finishers move up a tier and the bottom move down.", "Standings reset every Monday."),
            "Others see your display name, weekly steps and active days."),
        Explainer("faith_leagues", "👥", "Groups",
            "Make a group with any name and walk together with the people you invite.",
            "Walking is easier, and more fun, together.",
            listOf("Create a group, then share the link, show the QR code or send the code.", "People who join see the group's name and open it.", "Set a walking goal: everyone's steps add up."),
            "Members see your name and the group's total. Your own steps are shown only to you."),
        Explainer("duels", "⚔️", "Scripture Duels",
            "A quick head-to-head game: fill in the missing words of Bible verses before your opponent.",
            "It's a fun way to memorize Scripture and sharpen your recall.",
            listOf("Tap to be matched with someone near your rating.", "3 rounds, 3 blanks each. The fastest correct answer wins the round.", "Win to raise your rating."),
            "Your opponent sees your display name and rating."),
        Explainer("safety", "🛡️", "Safety circle",
            "A small circle of family or friends who can follow your walks live and get your SOS.",
            "Walking, running or riding alone is easier when someone knows where you are. A safe-walk timer tells your circle if you don't check in, even if your phone has died.",
            listOf("Create a circle and send each person a one-time invite code. It expires in 24 hours.", "Before or during a walk, switch on sharing. Add a safe-walk timer if you like.", "Hold the SOS button for a moment. You have 5 seconds to cancel before your circle is alerted."),
            "Your circle sees your location only while you share a walk, and sharing stops by itself. It needs a phone signal and is not a replacement for emergency services."),
        Explainer("challenges", "🎯", "Challenges",
            "Set a personal goal and a pledge to hold yourself to it.",
            "Putting a goal in writing with something at stake makes you more likely to finish.",
            listOf("Pick a goal (like steps or prayer days) and a pledge amount.", "Track your progress inside the app.", PledgeWords.note()),
            "Private to you."),
        Explainer("testimony_wall", "🕊️", "Testimony & Prayer Wall",
            "A public wall where people share what God has done and ask others to pray.",
            "Testimonies encourage faith, and no one should carry a burden alone.",
            listOf("Share a testimony or a prayer request.", "Tap 'praying' to let someone know you're lifting them up.", "Report anything that doesn't belong; reports are reviewed."),
            "Posts are visible to other HolySteps users. Don't include private details you wouldn't tell a stranger."),
        Explainer("freedom", "🕊", "Freedom",
            "A private space for anyone working to break free from a habit or struggle.",
            "Breaking a pattern needs a plan, honest tracking and help in the moment, without shame.",
            listOf("Set your 'why' and a personal plan.", "Use the urge button when it gets hard: it walks you through getting past the moment.", "If you slip, log it honestly and restart. Progress isn't erased by one day."),
            "Everything here stays on your phone. It is never uploaded, never shown to other users, and never sent to the AI. You can lock it with your fingerprint, face or screen lock."),
        Explainer("form_coach", "📷", "Form Coach",
            "Uses your camera to check your exercise form in real time.",
            "Good form prevents injury and gets more from each rep.",
            listOf("Allow the camera when asked, then prop your phone so your whole body is visible.", "Pick an exercise and start; you'll get live feedback.", "Stop any time."),
            "Analyzed on your phone only. Nothing is recorded or uploaded."),
        Explainer("sanctuary", "🎧", "Audio Sanctuary",
            "Guided audio for prayer, rest and focus, with calming background sound.",
            "Quiet your mind and rest in God's presence, especially for sleep or stress.",
            listOf("Pick a session and tap play.", "It keeps playing with the screen off.", "Voice packs download once and then work offline."),
            "Plays on your device. We don't record what you listen to."),
        Explainer("coach", "🧭", "Daily Coach",
            "One short, personal plan for today that blends movement, faith and rest.",
            "Instead of choosing from dozens of options, you get the next best step for your day.",
            listOf("Open it each morning for today's plan.", "Start a guided routine in one tap.", "The plan adapts as you complete things."),
            "Built from your data on your phone. Some context may be sent to our AI provider to write the text (see Privacy Policy)."),
        Explainer("trends", "📈", "Life & Wellness Trends",
            "Charts of your steps, prayer, mood and rest over time.",
            "Patterns you can't feel day to day become clear over weeks, so you can see what helps.",
            listOf("Switch between week and month.", "Tap a metric to see how it changed.", "Use it to adjust your routine."),
            "Calculated on your phone."),
        Explainer("rewards", "🎁", "Rewards & streaks",
            "Points, levels and streaks for the good habits you keep.",
            "Small wins add up. Seeing progress keeps you motivated.",
            listOf("Earn points for steps, prayer, devotionals, workouts and more.", "Level up as your points grow.", "Streak Shields protect your streak if you miss a day: one shield for each day, up to 2 days in a row."),
            "Your points stay with your account. Others only see what leagues and groups show."),
        Explainer("journeys", "🗺️", "Bible Journeys",
            "Walk real biblical routes with your own steps, like the Road to Emmaus.",
            "Every walk moves you closer to the next story, so moving and Scripture go together.",
            listOf("Pick a route.", "Walk as usual. Your steps carry you along the route.", "Reach a stop to unlock its story, then read it or tap Listen."),
            "Your progress stays on your phone."),
        Explainer("verses", "📖", "Verse Memory",
            "Spaced practice for memorizing Scripture.",
            "God's word is easier to recall in hard moments when it's been hidden in your heart.",
            listOf("Add or pick a verse.", "Practice with blanks and recall.", "Verses you know well appear less often."),
            "Stays on your phone."),
        Explainer("prayer_list", "🙏", "Prayer List",
            "A private list of what you're praying for and answered prayers.",
            "Remembering and recording answers builds faith.",
            listOf("Add a request.", "Mark it answered and add a note.", "Pray through your list each day."),
            "Stays on your phone. Today's open requests may be sent to our AI provider if you use the personalized devotional (see Privacy Policy)."),
        Explainer("chat", "💬", "Faith Chat",
            "An AI chat for questions about the Bible, prayer and Christian living.",
            "Get a thoughtful answer at any hour, in your tradition.",
            listOf("Ask a question in your own words.", "Answers are scripture-based and short.", "Free accounts have a daily allowance."),
            "Your messages and a little profile context are sent to our AI providers to produce a reply. AI can be wrong and isn't medical or pastoral advice. Don't type anything you wouldn't want sent."),
    )

    fun byId(id: String): Explainer? = all.firstOrNull { it.id == id }

    /** Features that exist only in Faith mode; Wellness users never see their explainers. */
    private val FAITH_ONLY = setOf("family_relay", "faith_leagues", "duels", "testimony_wall", "verses")

    /** The same cards with the wording Wellness users should see. Everything not listed here has no faith wording. */
    private val WELLNESS_OVERRIDES: Map<String, Explainer> = listOf(
        Explainer("cycle", "🌸", "Cycle tracker",
            "Tracks where you are in your menstrual cycle and predicts your next period.",
            "Your energy, mood, sleep and appetite shift through the month. Knowing the phase lets HolySteps suggest workouts, rest and calm sessions that fit how you probably feel.",
            listOf("Enter the first day of your last period, your cycle length and period length.", "The Home ring shows your cycle day and phase; Cycle shows what to expect next.", "Log a period start when it comes and the predictions sharpen."),
            "Stays on your phone. Only shared if you invite a partner (daily tips, never raw dates) or post in a circle yourself. Predictions are estimates, not contraception or medical advice."),
        Explainer("cycle_circles", "💗", "Cycle Circles",
            "A small, moderated support group (up to 12 people) for women to encourage each other.",
            "Some things are easier to share with a few trusted women than with the whole world.",
            listOf("Start a circle and share its invite code, or join with a code.", "Post encouragement or questions; only circle members can read them.", "Report anything inappropriate; reported posts are reviewed and removed."),
            "Only the posts you write are shared with the circle, under your display name, or with no name if you choose. Your cycle dates are never shown."),
        Explainer("habit_circles", "⭕", "Habit Circles",
            "A small group that does one daily habit together, like walking, stretching or reading.",
            "People keep habits longer when others are counting on them.",
            listOf("Create a circle (or join with a code), then choose the daily habit.", "Check in each day; some habits check in automatically when you finish them.", "The calendar shows how many of you showed up."),
            "Members see your display name and when you check in. Your streak and the days you missed are shown only to you."),
        Explainer("sanctuary", "🎧", "Stillness sessions",
            "Guided audio for rest, focus and stress relief, with calming background sound.",
            "Quiet your mind and reset, especially for sleep or stress.",
            listOf("Pick a session and tap play.", "It keeps playing with the screen off.", "Voice packs download once and then work offline."),
            "Plays on your device. We don't record what you listen to."),
        Explainer("coach", "🧭", "Daily Coach",
            "One short, personal plan for today that blends movement, mindfulness and rest.",
            "Instead of choosing from dozens of options, you get the next best step for your day.",
            listOf("Open it each morning for today's plan.", "Start a guided routine in one tap.", "The plan adapts as you complete things."),
            "Built from your data on your phone. Some context may be sent to our AI provider to write the text (see Privacy Policy)."),
        Explainer("trends", "📈", "Life & Wellness Trends",
            "Charts of your steps, daily practice, mood and rest over time.",
            "Patterns you can't feel day to day become clear over weeks, so you can see what helps.",
            listOf("Switch between week and month.", "Tap a metric to see how it changed.", "Use it to adjust your routine."),
            "Calculated on your phone."),
        Explainer("rewards", "🎁", "Rewards & streaks",
            "Points, levels and streaks for the good habits you keep.",
            "Small wins add up. Seeing progress keeps you motivated.",
            listOf("Earn points for steps, daily practices, calm sessions, workouts and more.", "Level up as your points grow.", "Streak Shields protect your streak if you miss a day: one shield for each day, up to 2 days in a row."),
            "Your points stay with your account. Others only see what leagues and groups show."),
        Explainer("journeys", "🗺️", "Walking Journeys",
            "Your lifetime steps carry you along famous walking routes around the world.",
            "A long route turns everyday steps into a story you can follow.",
            listOf("Choose a journey.", "Every step you walk moves you along the route.", "Reach each stop to read about the place; your progress is saved."),
            "Your progress stays on your phone."),
        Explainer("challenges", "🎯", "Challenges",
            "Set a personal goal and a pledge to hold yourself to it.",
            "Putting a goal in writing with something at stake makes you more likely to finish.",
            listOf("Pick a goal (like steps or daily practice) and a pledge amount.", "Track your progress inside the app.", PledgeWords.note()),
            "Private to you."),
        Explainer("prayer_list", "📝", "Intentions",
            "A private list of what you're working toward and the ones you've achieved.",
            "Writing intentions down and marking them done builds momentum.",
            listOf("Add an intention.", "Mark it achieved and add a note.", "Look through your list each day."),
            "Stays on your phone. Today's open intentions may be sent to our AI provider if you use the personalized daily insight (see Privacy Policy)."),
        Explainer("chat", "💬", "Coach Chat",
            "An AI chat for questions about fitness, sleep, stress and building healthy habits.",
            "Get a thoughtful answer at any hour.",
            listOf("Ask a question in your own words.", "Answers are practical and short.", "Free accounts have a daily allowance."),
            "Your messages and a little profile context are sent to our AI providers to produce a reply. AI can be wrong and isn't medical advice. Don't type anything you wouldn't want sent."),
    ).associateBy { it.id }

    /** The explainers for [mode], in the same order as [all]. */
    fun allFor(mode: ContentMode): List<Explainer> =
        if (mode.isFaith) all else all.filter { it.id !in FAITH_ONLY }.map { WELLNESS_OVERRIDES[it.id] ?: it }

    /** Fitness features whose first-open card follows Faith in Fitness: below Full they get the neutral wording. */
    private val FITNESS_IDS = setOf("coach", "challenges", "habit_circles")

    /** [route] may be a nav pattern such as "sanctuary/{id}". [fitness] is the person's Faith in Fitness level. */
    fun forRoute(route: String?, mode: ContentMode = ContentMode.FAITH, fitness: FitnessFaith = FitnessFaith.FULL): Explainer? =
        route?.substringBefore('/')?.let { id ->
            val m = if (mode.isFaith && fitness != FitnessFaith.FULL && id in FITNESS_IDS) ContentMode.WELLNESS else mode
            allFor(m).firstOrNull { it.id == id }
        }
}

/**
 * The money line for pledges, true for this build. The Google Play build has no money challenges at all; the website
 * and Galaxy builds let a person back a pledge with a card (WebStakes), so "no real money ever moves" would be false there.
 */
object PledgeWords {
    const val PLAY = "A pledge is a promise to yourself: HolySteps never charges or pays it, and there are no prizes."
    const val CARD = "A pledge alone is never charged. If you choose to back it with your card, Stripe charges the card only if you miss, " +
        "and that money goes to the cause you picked, never to HolySteps. Nothing is ever paid out."

    fun note(play: Boolean = WebPayments.viaPlay): String = if (play) PLAY else CARD
}

/** Remembers which explainers were already shown so each pops up once only. */
object ExplainerSeen {
    private const val PREFS = "hs_explainers"
    fun has(ctx: Context, id: String): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(id, false)
    fun mark(ctx: Context, id: String) { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(id, true).apply() }
}
