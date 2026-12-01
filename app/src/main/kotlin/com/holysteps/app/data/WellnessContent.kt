package com.holysteps.app.data

// ════════════════════════════════════════════════════════════════════════════
// Wellness-mode content: the daily reflection, journal prompts, mindful walk
// prompts, and the labels for the daily practice. All original writing, with no
// Bible, prayer or church wording (a unit test scans every string here).
// ════════════════════════════════════════════════════════════════════════════

/** One daily reflection: a short thought, a few sentences on it, and one small thing to try. */
data class Reflection(
    val id: String,
    val theme: String,
    val thought: String,
    val reflection: String,
    val practice: String
)

private fun r(id: String, theme: String, thought: String, reflection: String, practice: String) =
    Reflection(id, theme, thought, reflection, practice)

private val HIGH_REFLECTIONS = listOf(
    r("hi_start", "Start before you're ready", "You don't need to feel ready. You need to begin.",
        "Waiting for the perfect moment is just a polite way of not starting. Most of the confidence you're looking for arrives after the first few minutes, not before.",
        "Start the thing you've been putting off and give it just ten minutes."),
    r("hi_effort", "Effort is the part you control", "You can't control the result. You can control the effort.",
        "On a high-energy day it's tempting to chase a number. A better target is to give the session your full attention and honest effort, then let the numbers follow.",
        "Pick one workout today and commit to doing the whole thing with full attention."),
    r("hi_small_wins", "Small wins add up", "A day of small wins beats a week of big plans.",
        "People who change their lives rarely do it in one leap. They stack small, repeatable wins until those become who they are.",
        "Name three small wins you want today, and tick them off as you go."),
    r("hi_shows_up", "Be the person who shows up", "Every time you show up, you cast a vote for who you're becoming.",
        "You don't have to be perfect to be someone who trains, walks and looks after yourself. You just have to keep turning up, one day after another.",
        "Do one thing today that the person you want to be would do."),
    r("hi_discipline", "Discipline is kindness", "Discipline is a gift to your future self.",
        "The version of you a year from now will be glad of the habits you build today. They won't remember the effort, only the benefit.",
        "Do something now that tomorrow's you will thank you for."),
    r("hi_momentum", "Ride the momentum", "Energy is easier to keep than to restart.",
        "When you're feeling good, use it. A strong day builds the momentum that carries you through the flatter ones.",
        "Add five extra minutes to today's workout, or one extra block of steps."),
    r("hi_courage", "Do the hard thing first", "Courage is just doing it while you're still nervous.",
        "Dreading something usually costs more than doing it. Clear the hard task first and the rest of the day gets lighter.",
        "Pick the hardest thing on your list and do it before lunch."),
    r("hi_growth", "Discomfort means growth", "If it feels a little hard, you're probably getting stronger.",
        "Muscles, skills and confidence all grow in the zone just beyond what's easy. Hard effort is normal; sharp or worsening pain is not, so stop if something hurts.",
        "Make today's effort feel one notch harder than usual, within safe limits."),
    r("hi_own_pace", "Run your own race", "Compare today's you with yesterday's you. Nobody else.",
        "It's easy to look at someone else's pace and feel behind. They have a different start, a different life and a different body.",
        "Beat your own recent best in some small way today."),
    r("hi_finish", "Finish strong", "How you finish a session sets how you feel about it.",
        "A strong last five minutes can turn an ordinary workout into a proud one. Keep a little in reserve so you can use it at the end.",
        "Make the last five minutes of your next workout the best of the session."),
    r("hi_use_energy", "Spend your energy on purpose", "Good energy is worth spending on what matters.",
        "A high day can vanish into small tasks and scrolling. Decide in advance what deserves your best hours.",
        "Choose the one important thing you'll give your best energy to today."),
    r("hi_yes", "Say yes to something", "One yes can change a week.",
        "A walk with a friend, a class you've been curious about, a challenge you've been eyeing. Opportunities rarely repeat themselves.",
        "Say yes to one invitation or challenge today."),
    r("hi_celebrate", "Celebrate progress", "Look back before you look ahead.",
        "We're quick to notice what's left to do and slow to notice how far we've come. Looking back makes the next step feel possible.",
        "Write down one thing you can do now that you couldn't a month ago."),
    r("hi_lead", "Lead by doing", "The best way to encourage anyone is to be visibly trying.",
        "People around you notice what you do far more than what you say. Your effort quietly gives them permission to start.",
        "Invite someone to join you for a walk or a workout this week.")
)

private val STEADY_REFLECTIONS = listOf(
    r("st_consistency", "Consistency beats intensity", "A modest effort repeated daily outweighs a heroic one done rarely.",
        "It's the ordinary, repeatable days that change your fitness and your life. Don't wait for the big push. Keep the habit alive.",
        "Do something small today that you can easily repeat tomorrow."),
    r("st_anyway", "Show up anyway", "Some days the win is simply turning up.",
        "You won't feel like it every time. The habit lives on the days you go through the motions and do it anyway, even a little.",
        "On a day you don't feel like it, do the five-minute version."),
    r("st_ordinary", "Ordinary days", "Most of life is made of ordinary days. Make them count.",
        "Big changes come from a thousand unremarkable ones. A walk, a glass of water and an earlier bedtime are the building blocks.",
        "Choose one ordinary thing to do well today."),
    r("st_pace", "Pace yourself", "If you can't keep it up for a month, it's too much.",
        "Starting too hard is the most common way to quit. Pick a pace you can sustain when life gets busy.",
        "Look at your plan and trim it to something you can keep doing."),
    r("st_habits", "Habits beat motivation", "Motivation comes and goes. A routine stays.",
        "Tie the new habit to something you already do, like a walk after lunch or stretching after brushing your teeth, and you won't need willpower.",
        "Attach a short walk or stretch to something you do every day."),
    r("st_simple", "Keep it simple", "The best plan is the one you'll actually do.",
        "You don't need the perfect programme or the right gear. Walk, move, eat well, sleep. Everything else is a refinement.",
        "Strip your day back to the basics and do those well."),
    r("st_step", "One step at a time", "You can only take the next step. So take it.",
        "A long route feels overwhelming when you look at all of it. It feels manageable when you look at the next block.",
        "Pick just the next small step and do it now."),
    r("st_not_linear", "Progress isn't a straight line", "A flat week doesn't erase the climb.",
        "Progress comes in steps, dips and plateaus. What matters is the trend over months, not any single day.",
        "Compare this month to three months ago, not to last week."),
    r("st_enough", "Enough for today", "Doing what you can is the same as doing enough.",
        "You don't have to maximise every day. A solid, honest effort is plenty, and tomorrow gets another one.",
        "Decide what 'enough' looks like for today, then stop when you reach it."),
    r("st_next_right", "The next right thing", "When in doubt, do the next sensible thing.",
        "Overthinking drains energy. Often the answer is just a glass of water, a short walk or a task you've been avoiding.",
        "Ask 'what's the next sensible thing?' and do it."),
    r("st_patience", "Patience", "Good things grow slowly, and you're growing.",
        "Fitness, trust and confidence all take longer than we'd like. Impatience is usually a sign you're closer than you think.",
        "Pick one habit and promise yourself to stick with it for two more weeks."),
    r("st_routine", "A routine is support", "Routine isn't boring. It's what frees up your mind.",
        "When the basics run on autopilot, you have energy left for what's new and interesting.",
        "Set a regular time for your walk or workout and treat it as an appointment."),
    r("st_quiet", "Quiet progress", "Not everything that matters is visible.",
        "Better sleep, steadier mood and a stronger heart don't show up in photos, but they change how your days feel.",
        "Notice one invisible improvement, such as your breathing on stairs, and acknowledge it."),
    r("st_balance", "Balance", "Balance isn't a place you arrive. It's something you keep adjusting.",
        "Some weeks lean to work and some to rest. The skill is noticing when you've tipped too far and nudging back.",
        "Ask yourself what's been neglected lately and give it a little time today.")
)

private val LOW_REFLECTIONS = listOf(
    r("lo_gentle", "Gentle still counts", "Moving gently is still moving.",
        "On low-energy days a slow walk or a stretch does your body real good. It keeps the habit alive without asking too much.",
        "Take a slow ten-minute walk, and let it be easy."),
    r("lo_less", "You can do less", "Doing less today doesn't make you less committed.",
        "Commitment is measured over months, not hours. A lighter day is part of a sustainable plan.",
        "Cut today's plan in half and feel good about it."),
    r("lo_listen", "Listen to your body", "Your body gives you information. Use it.",
        "Tiredness, aches and low mood are signals, not failures. Listening to them helps you train smarter and feel better.",
        "Check in with your body for a minute and note what it's asking for."),
    r("lo_rest_productive", "Rest is productive", "Rest is when your body does the building.",
        "Muscles repair and memories settle while you rest. Treating rest as work you do for your health takes the guilt out of it.",
        "Schedule a proper break today and protect it."),
    r("lo_kind", "Be kind to yourself", "Talk to yourself the way you'd talk to a friend.",
        "Harsh self-talk drains the energy you're trying to find. Kindness is a far better fuel.",
        "Catch one harsh thought today and rephrase it kindly."),
    r("lo_slow", "Slow is fine", "There's no prize for going fast today.",
        "A slow pace still takes you forward. You can enjoy the scenery, listen to something you like and just be outdoors.",
        "Walk somewhere you like, at whatever pace feels right."),
    r("lo_perfect", "Let go of the perfect day", "A good-enough day is a good day.",
        "The perfect day doesn't exist, and chasing it makes ordinary days feel like failures. Aim for decent and call it a win.",
        "Drop one thing from today's to-do list that doesn't really matter."),
    r("lo_small", "Small is real", "Five minutes is still a workout.",
        "Tiny efforts keep the pathway open. They remind you who you are even when energy is short.",
        "Do five minutes of any movement you like."),
    r("lo_help", "Ask for help", "Needing a hand isn't weakness. It's how people get through things.",
        "Most people are glad to help and rarely get asked. Sharing a load makes it lighter for everyone.",
        "Ask one person for a small bit of help today."),
    r("lo_soft_start", "A soft start", "Begin the day without a rush.",
        "How you spend the first few minutes sets the tone. A slow start can make a heavy day feel lighter.",
        "Spend the first five minutes of your day without your phone."),
    r("lo_pause", "Permission to pause", "Stopping for a moment isn't giving up.",
        "You're allowed to sit down, breathe and put things off. Often a short pause is exactly what makes the next hour work.",
        "Take a five-minute pause and do nothing on purpose."),
    r("lo_comfort", "Warmth and comfort", "Comfort is a valid kind of self-care.",
        "A warm drink, a soft blanket, a favourite show. Simple comforts calm your nervous system and help you recover.",
        "Do one small thing today purely because it comforts you."),
    r("lo_body_thanks", "Thank your body", "Your body has been quietly working for you all day.",
        "It breathes, repairs, carries and heals without being asked. Gratitude for it often changes how you treat it.",
        "Name three things your body did for you today."),
    r("lo_enough_tonight", "Enough for tonight", "You've done enough for today.",
        "If you spent the day coping, that counts. There's no scoreboard that says you should have done more.",
        "Close the day with a few slow breaths and let the to-do list go.")
)

private val RECOVER_REFLECTIONS = listOf(
    r("re_plan", "Rest is part of the plan", "Recovery is training in another form.",
        "Strength is built in the gaps between efforts. Rest days are what make the work days count.",
        "Treat today as a scheduled rest day, and enjoy it."),
    r("re_sleep", "Sleep is the best tool", "Sleep does more for you than most supplements ever will.",
        "It repairs muscle, settles mood and sharpens focus. A good night is the quickest way to feel better tomorrow.",
        "Aim to be in bed thirty minutes earlier tonight."),
    r("re_prove", "Nothing to prove", "Today you don't have to prove anything to anyone.",
        "Not to a tracker, not to a friend, not to yourself. Taking the pressure off often brings energy back sooner.",
        "Let go of one expectation you've placed on yourself today."),
    r("re_still", "Stillness", "Being still is a skill, and it's worth practising.",
        "In a busy life, a few quiet minutes may feel odd at first. It gets easier, and your mind settles faster.",
        "Sit quietly for five minutes without any screens."),
    r("re_stronger", "You come back stronger", "The rest you take now is the strength you'll have later.",
        "Pushing through exhaustion often costs more than it gains. Resting well lets you return with more to give.",
        "Remind yourself that resting today is an investment in this week."),
    r("re_quiet_day", "Let the day be quiet", "Not every day needs a headline.",
        "A quiet day isn't a wasted one. It's a pause that lets the other days stand out.",
        "Do one calm, slow thing, like tea, a book or a gentle stretch."),
    r("re_guilt", "Release the guilt", "Rest without guilt is the only kind that works.",
        "If you spend the day feeling bad about resting, you don't actually rest. Decide it's okay, then enjoy it.",
        "Tell yourself 'resting is what I'm doing today' and mean it."),
    r("re_care", "Care without conditions", "You deserve care even when you haven't earned it.",
        "Looking after yourself shouldn't be a reward for productivity. It's a baseline, not a prize.",
        "Do one kind thing for yourself, with no strings attached."),
    r("re_replenish", "Replenish", "You can't pour from an empty cup.",
        "Giving to others, to work and to goals draws down your reserves. Refilling them is part of being any use to anyone.",
        "Choose one activity that fills your cup and make time for it."),
    r("re_slow_evening", "A slow evening", "Let tonight be gentle.",
        "A dim light, a warm drink, an unhurried routine. The body takes the hint and starts to wind down.",
        "Dim the lights an hour before bed and put your phone away."),
    r("re_rebuild", "Rebuilding", "Healing isn't a straight line either.",
        "Good days and bad days will mix. The overall direction is what counts, and rest keeps it pointing the right way.",
        "Notice one way you feel better than you did a week ago."),
    r("re_nourish", "Nourish yourself", "Food and water are part of recovery.",
        "Your body is repairing itself and needs the materials. A proper meal and plenty of fluid do more than you'd think.",
        "Eat a proper meal with protein and drink a big glass of water."),
    r("re_no", "A kind no", "Saying no protects your yes.",
        "You can't do everything, and trying wears you down. A polite no to one thing leaves room for what matters.",
        "Decline one thing today that you don't have the energy for."),
    r("re_tomorrow", "Tomorrow is a fresh start", "You get to begin again every morning.",
        "However today went, tomorrow arrives with a blank page. Rest well and let it come.",
        "Write down one thing you're looking forward to tomorrow.")
)

/** Every reflection, grouped by the energy zone it suits best. */
val WELLNESS_REFLECTIONS: Map<EnergyZone, List<Reflection>> = mapOf(
    EnergyZone.HIGH to HIGH_REFLECTIONS,
    EnergyZone.STEADY to STEADY_REFLECTIONS,
    EnergyZone.LOW to LOW_REFLECTIONS,
    EnergyZone.RECOVER to RECOVER_REFLECTIONS
)

val ALL_REFLECTIONS: List<Reflection> = EnergyZone.values().flatMap { WELLNESS_REFLECTIONS.getValue(it) }

/** The reflection for a given energy zone and day (the daily coach uses this). */
fun reflectionFor(zone: EnergyZone, daySeed: Int): Reflection = dailyPick(WELLNESS_REFLECTIONS.getValue(zone), daySeed)

/** The reflection shown on Home and the Mind tab for a given day, independent of how the person feels. */
fun reflectionOfTheDay(daySeed: Int = todayEpochDay()): Reflection = dailyPick(ALL_REFLECTIONS, daySeed)

/** Reflection shaped like a devotional so the coach plan can carry either kind. Reference and prayer stay empty. */
fun Reflection.asFocus() = DevotionalFocus(
    id = id, theme = theme, reference = "", verse = thought, reflection = reflection, prayer = practice
)

// ── Journal ─────────────────────────────────────────────────────────────────

val WELLNESS_JOURNAL_PROMPTS = listOf(
    "What is one thing you're grateful for right now?",
    "What gave you energy today, and what drained it?",
    "What is something you're proud of this week, however small?",
    "What would make tomorrow a good day?",
    "Describe a moment today when you felt calm.",
    "What are you worrying about, and what part of it can you control?",
    "Who made your day better recently, and have you told them?",
    "What is one habit you'd like to build, and what's the smallest first step?",
    "How did your body feel today? What was it asking for?",
    "What's something you've been avoiding, and what's the first small move?",
    "What did you learn about yourself this week?",
    "When did you last feel really rested? What was different?",
    "What would you tell a friend who was in your situation right now?",
    "What do you need to let go of today?",
    "What are you looking forward to?",
    "Where could you be gentler with yourself?",
    "What boundary would make your life easier?",
    "What is a small kindness you could do for someone this week?",
    "What does a good day look like for you right now?",
    "What did you do today that your future self will thank you for?",
    "What's one thing you're hoping for that feels hard to believe in?",
    "How have you changed in the past year?",
    "What's draining you that you could change or stop?",
    "What are three things you can see, hear and feel right now?",
    "What do you want more of in your life? What do you want less of?",
    "When did you feel most like yourself recently?",
    "What was the best part of your day?",
    "What's one thing you could simplify?",
    "Who do you need to forgive, including yourself, and what's holding you back?",
    "What is one thing you want to remember about today?"
)

// ── Mindful walk ───────────────────────────────────────────────────────────

/** Prompts that rotate every few minutes during a mindful walk. */
val MINDFUL_WALK_PROMPTS = listOf(
    "🌤️ Arrive: Slow down for a moment and notice the air on your face.",
    "👂 Listen: Pick out three different sounds around you.",
    "👣 Feet: Feel each foot land, heel then toes. Let your steps find a rhythm.",
    "👀 Look up: Find something you haven't noticed on this route before.",
    "🫁 Breathe: In for three steps, out for four. Let the breath set your pace.",
    "🌿 Colour: Look for one colour and count how many times you see it.",
    "🙂 Soften: Relax your jaw, shoulders and hands as you walk.",
    "💭 Thoughts: Notice any thoughts that pass, and let them drift by like clouds.",
    "💛 Gratitude: Think of one thing today you're glad about.",
    "🧭 Direction: Ask yourself what you want from the rest of today."
)

// ── Daily practice (the four tick-boxes on the Mind tab) ───────────────────

data class PracticeItem(val emoji: String, val title: String, val hint: String)

/** Four small daily habits. They share the four daily slots that Faith mode uses for prayer. */
val DAILY_PRACTICE = listOf(
    PracticeItem("🌅", "Morning intention", "Pick one word for how you want to show up today."),
    PracticeItem("🌼", "Gratitude", "Name three things you're glad of."),
    PracticeItem("💛", "A kind act", "Do one small kind thing for someone, or for yourself."),
    PracticeItem("🌙", "Evening reflection", "Look back on the day and let it go.")
)

// ── Wisdom Season (midlife and beyond), secular ─────────────────────────────

/** Eight reflections for the Vitality screen. [WisdomReflection.reference] stays empty; the thought is original text. */
val WELLNESS_WISDOM = listOf(
    WisdomReflection(
        "", "You are not getting older so much as getting more yourself.",
        "The years have taught you what matters and what doesn't. That clarity is a real strength, and it shows up in how you move, eat, rest and choose.",
        "What do I know now that I wish I had known twenty years ago?", paraphrase = true
    ),
    WisdomReflection(
        "", "A strong body at this age is built on patience, not punishment.",
        "Steady walking, strength work twice a week and good sleep beat any crash plan. Small repeated efforts compound for decades.",
        "Which small habit would my future self thank me for starting today?", paraphrase = true
    ),
    WisdomReflection(
        "", "Your story is useful to someone younger than you.",
        "How you got through hard seasons is something no textbook can offer. Sharing it, even briefly, steadies people who are a few steps behind.",
        "Who could I share a piece of my story with this week?", paraphrase = true
    ),
    WisdomReflection(
        "", "Rest is not the opposite of progress. It is how progress sticks.",
        "Hormones, joints and mood all recover on their own schedule now. Treating rest days as part of the plan keeps you training for years instead of weeks.",
        "Where am I pushing when I could be recovering?", paraphrase = true
    ),
    WisdomReflection(
        "", "You can be grateful for the body you have and still look after it better.",
        "Both are true at once. Appreciation makes the effort feel kind rather than corrective.",
        "What has my body carried me through that I can appreciate today?", paraphrase = true
    ),
    WisdomReflection(
        "", "Calm is a skill, and you have had plenty of practice.",
        "Hot flashes, bad nights and busy days are easier to ride out when you have a few go-to tools: slow breathing, cool water, a short walk, a call with a friend.",
        "What is my fastest way to calm down, and when did I last use it?", paraphrase = true
    ),
    WisdomReflection(
        "", "Connection is as protective as exercise.",
        "People with regular, warm contact live longer and feel better. A walking friend or a weekly call counts as health care.",
        "Who would I love to walk or talk with this week?", paraphrase = true
    ),
    WisdomReflection(
        "", "This season is for what you choose, not what you owe.",
        "Many of the obligations of earlier years have eased. What would you like to learn, build or enjoy now that the space is yours?",
        "What is one thing I would do this month if nobody needed it from me?", paraphrase = true
    )
)
