package com.holysteps.app.data

// The original 15 guided prayer scripts, moved out of the screen file so the
// Sanctuary engine (data + audio layers) can play them. Text is unchanged.

/** The original guided prayer scripts (unchanged text). Played through Sanctuary. */
internal val LEGACY_AUDIO_SESSIONS = listOf(
    AudioSession(
        id = "morning_awakening",
        title = "Morning Awakening",
        durationSeconds = 420,
        category = "Morning",
        scriptText = """
Good morning. Before the day begins — before notifications, before demands, before the rush — take a breath.

[PAUSE 4 SECONDS]

Breathe in slowly. Hold it. Release.

[PAUSE 4 SECONDS]

You have been given another day. That alone is grace.

Let's begin with gratitude. In your mind, name three things — just three — that you are thankful for right now. They can be small. A roof. A heartbeat. Someone who loves you.

[PAUSE 10 SECONDS]

Now, bring God into this moment. The Lord your God is with you wherever you go. He did not start paying attention to you when you woke up — He watched over you through the night. He is already here.

Pray with me:

Lord, thank You for this morning. I do not know what this day holds, but You do. I surrender it to You before I begin. Guide my steps, guard my heart, and use whatever happens today for Your purposes.

Where I will be strong today, make me humble. Where I will be weak, be my strength. Where I will face decisions, give me wisdom. Where I will face people, give me love.

I am Yours today. Use me.

[PAUSE 8 SECONDS]

Take one more deep breath.

[PAUSE 4 SECONDS]

You are not alone today. Go.
        """.trimIndent()
    ),
    AudioSession(
        id = "evening_surrender",
        title = "Evening Surrender",
        durationSeconds = 540,
        category = "Evening",
        scriptText = """
The day is ending. Find a quiet place. If you cannot find quiet, find stillness in your mind.

[PAUSE 4 SECONDS]

Breathe. Let the tension of the day begin to release from your shoulders. Your jaw. Your hands.

[PAUSE 6 SECONDS]

Before you sleep, before you scroll, give yourself this space.

Today had things in it you did not plan. Some were gifts — moments of laughter, unexpected kindness, a problem that worked itself out. Some were hard — a word said in frustration, an anxiety you carried all day, something that did not go as you hoped.

Bring it all to God. He is not surprised by any of it.

Pray with me:

Father, I lay this day before You.

The good in it — I offer back with gratitude. It came from You.

The hard in it — I release. I am not carrying it into tomorrow.

[PAUSE 6 SECONDS]

If I hurt someone today, I ask for the courage to make it right. If someone hurt me today, I ask for the grace to forgive.

[PAUSE 6 SECONDS]

I am tired. You know that. The God who watches over Israel does not slumber — which means I am allowed to sleep. You are on watch tonight.

As I close my eyes, guard my mind from anxiety. Let peace be my rest. Let tomorrow begin with fresh mercy.

[PAUSE 8 SECONDS]

I am Yours.

Rest well.
        """.trimIndent()
    ),
    AudioSession(
        id = "sleep_peace",
        title = "Deep Sleep Peace",
        durationSeconds = 720,
        category = "Sleep",
        scriptText = """
Lie down. Let your body sink into wherever you are resting tonight.

[PAUSE 6 SECONDS]

Take a slow, deep breath in through your nose.

[PAUSE 3 SECONDS]

And release it slowly through your mouth.

[PAUSE 4 SECONDS]

Again. Deeper this time.

[PAUSE 4 SECONDS]

The Lord gives sleep to those He loves. This is a gift — not earned, not deserved, simply given. Receive it.

Let go of tomorrow. It has not arrived yet, and when it does, God will be there already.

Let go of today. It is finished. Whatever was done or undone, it is in God's hands now.

[PAUSE 8 SECONDS]

Feel your body relax, one part at a time. Your feet. Your legs. Your hips. Your belly. Your chest.

[PAUSE 10 SECONDS]

Your shoulders. Your arms. Your hands.

[PAUSE 6 SECONDS]

Your neck. Your face. Your mind.

[PAUSE 10 SECONDS]

The Lord is my shepherd. I shall not want. He makes me lie down in green pastures. He leads me beside still waters. He restores my soul.

[PAUSE 10 SECONDS]

Even though I walk through dark valleys — in this life, in this season — I will fear no evil. For You are with me.

[PAUSE 10 SECONDS]

Surely goodness and love will follow me all the days of my life.

[PAUSE 12 SECONDS]

Rest now.

You are held.

You are loved.

Sleep in peace.
        """.trimIndent()
    ),
    AudioSession(
        id = "anxiety_anchor",
        title = "Anxiety Anchor",
        durationSeconds = 480,
        category = "Crisis",
        scriptText = """
If you are using this session, something is weighing on you. That is okay. You came to the right place.

Take one breath. Just one.

[PAUSE 5 SECONDS]

Good.

Anxiety tells you that everything is falling apart — that you must solve everything right now. But right now, your only job is to breathe.

Breathe in for four counts. One. Two. Three. Four.

[PAUSE 4 SECONDS]

Hold for four. One. Two. Three. Four.

[PAUSE 4 SECONDS]

Out for four. One. Two. Three. Four.

[PAUSE 4 SECONDS]

Do that one more time. In. Two. Three. Four.

[PAUSE 4 SECONDS]

Hold. Two. Three. Four.

[PAUSE 4 SECONDS]

Out. Two. Three. Four.

[PAUSE 4 SECONDS]

Now. What is the one specific thing that is causing anxiety right now? Name it in your mind.

[PAUSE 6 SECONDS]

Now give it to God. Not because that makes it disappear — but because carrying it alone was never the design.

Pray with me:

Lord, I am anxious. I do not want to pretend otherwise. This thing I am carrying — You know it. You have always known it. I bring it to You now.

[PAUSE 6 SECONDS]

The peace that passes understanding — the kind that makes no logical sense — I am asking for it right now. Guard my heart. Guard my mind.

[PAUSE 8 SECONDS]

You have never failed me. Even when I could not see it in the moment, You were working. I trust that You are working right now.

[PAUSE 8 SECONDS]

Take one more slow breath.

[PAUSE 4 SECONDS]

You are not alone in this. You are not abandoned in this. And this will not last forever.

You are going to be okay.
        """.trimIndent()
    ),
    AudioSession(
        id = "midday_reset",
        title = "Midday Reset",
        durationSeconds = 300,
        category = "Midday",
        scriptText = """
Pause. Right here, right now — in the middle of whatever day you are having.

[PAUSE 4 SECONDS]

Unclench your jaw. Roll your shoulders back. Take a breath.

[PAUSE 5 SECONDS]

You have been going since morning. Things have happened — some planned, some not. You have made decisions, had conversations, faced moments.

Take sixty seconds to let it all settle.

[PAUSE 10 SECONDS]

For the rest of this day, you do not need to carry what already happened. It is behind you now.

What is ahead: you do not need to carry that either. It has not arrived.

Right now — just right now — you have everything you need.

Pray with me:

Lord, I pause to acknowledge You in the middle of my day. You are still here. I may have rushed past You this morning — or felt distant — but You are still here.

[PAUSE 6 SECONDS]

For the rest of this afternoon: guide my decisions. Guard my words. Keep me present where I am needed. And remind me that You are with me in the ordinary moments, not just the big ones.

[PAUSE 6 SECONDS]

Renew my energy. Renew my focus. And renew my joy — even in the mundane.

Amen.

[PAUSE 4 SECONDS]

Take one more breath. And go back — restored.
        """.trimIndent()
    ),
    AudioSession(
        id = "gratitude_practice",
        title = "Gratitude Practice",
        durationSeconds = 360,
        category = "Evening",
        scriptText = """
Gratitude is not a feeling — it is a practice. It does not wait until life is good; it finds good in the midst of real life.

Settle in. Take a breath.

[PAUSE 4 SECONDS]

We are going to spend this time naming gifts — large and small. The act of naming them rewires us. It moves our focus from what is lacking to what is present.

Ready? Begin to name in your heart:

Something beautiful you saw today.

[PAUSE 6 SECONDS]

A person in your life who loves you.

[PAUSE 6 SECONDS]

A moment in the last week that made you smile.

[PAUSE 6 SECONDS]

A difficulty in your past that turned out to be growth.

[PAUSE 8 SECONDS]

Something about your body you are grateful for — that it carries you, that it heals, that it feels.

[PAUSE 6 SECONDS]

Something God has done that you have not thanked Him for recently.

[PAUSE 10 SECONDS]

Pray with me:

Lord, You have been generous. Even in hard seasons — You have been generous. Even when I did not notice — You were giving.

Thank You for the gifts I listed. Thank You for the ones I forgot. Thank You for the ones I did not even recognize as gifts in the moment.

I am grateful. Train my heart to be more grateful tomorrow than I am today.

Amen.
        """.trimIndent()
    ),
    AudioSession(
        id = "forgiveness_healing",
        title = "Forgiveness & Healing",
        durationSeconds = 600,
        category = "Crisis",
        scriptText = """
Unforgiveness is a weight. If you are carrying one — whether it is toward someone who hurt you, or toward yourself — this session is for you.

Breathe. Let your body find stillness.

[PAUSE 6 SECONDS]

Forgiveness is one of the most misunderstood things in human experience. It does not mean what happened was okay. It does not require the other person to apologize. It does not mean the relationship must continue.

Forgiveness is simply this: releasing your right to hold the debt. Giving the case to God, who is a perfect Judge.

You were not designed to carry this. The weight of unforgiveness touches everything — your peace, your sleep, your relationships, your body.

[PAUSE 6 SECONDS]

In your mind, name the person or situation you need to forgive.

[PAUSE 8 SECONDS]

What they did was wrong. You do not minimize that. But you are choosing not to let their wrong determine your peace.

Pray with me:

Lord, I bring this person — and this wound — to You.

What they did hurt me. It was wrong. I am not pretending otherwise.

But I choose today to release them from the debt I have been carrying. I hand this case to You. You are a perfect Judge. I do not need to hold this anymore.

[PAUSE 10 SECONDS]

Heal the place in me that was injured. Where there is bitterness, replace it with peace. Where there is anger, bring release. Where there is grief, bring comfort.

[PAUSE 8 SECONDS]

And if I need to forgive myself — for decisions I regret, for failures I replay — I receive Your forgiveness now. If You have forgiven me, I can forgive me.

[PAUSE 10 SECONDS]

I am released. I release.

[PAUSE 8 SECONDS]

Rest in that freedom.
        """.trimIndent()
    ),
    // ── Expanded library (Nov 2026) ──────────────────────────────────────────
    AudioSession(
        id = "new_day_new_mercy",
        title = "New Day, New Mercy",
        durationSeconds = 360,
        category = "Morning",
        scriptText = """
This is a new day. Not a continuation of yesterday's mistakes, not a preview of tomorrow's worries — today, on its own, fresh from God's hand.

[PAUSE 4 SECONDS]

His mercies are new every morning. Not recycled. Not leftover. New — made specifically for this day, for you.

Whatever happened yesterday — the thing you said you shouldn't have, the thing you didn't get done, the way you felt like you failed — it does not define today.

[PAUSE 6 SECONDS]

Pray with me:

Father, thank You for the mercy of a new morning. I don't have to carry yesterday into today. You have already made today's grace — it's waiting for me, whatever I'm about to face.

Help me walk into this day lightly. Not ignoring what's real, but not dragging weight that isn't mine to carry anymore.

[PAUSE 6 SECONDS]

Where I need wisdom today, give it generously. Where I need patience, give it before I run out. Where I need courage, remind me that You go before me.

I don't know everything this day holds. But I know You're already in it.

[PAUSE 8 SECONDS]

New mercy. New day. Go in it.
        """.trimIndent()
    ),
    AudioSession(
        id = "prayer_of_examen",
        title = "The Prayer of Examen",
        durationSeconds = 480,
        category = "Evening",
        scriptText = """
This is an old prayer practice, used by believers for centuries, simply called the Examen — a gentle look back over your day with God, not to judge yourself, but to notice Him in it.

[PAUSE 4 SECONDS]

Settle in. Breathe. Let your body know this is a safe moment.

[PAUSE 4 SECONDS]

First: gratitude. Walk back through your day, hour by hour if you can. Where did you feel most alive? Most loved? Most at peace? Thank God for that moment now.

[PAUSE 10 SECONDS]

Second: notice. Where did you feel distant from God today? A moment of frustration, a decision made in a hurry, a conversation that didn't go well. You don't need to fix it right now — just notice it, honestly, without shame.

[PAUSE 10 SECONDS]

Third: respond. Is there something from today you want to bring to God directly? An apology. A thank-you. A question you're still carrying.

[PAUSE 8 SECONDS]

Pray with me:

Lord, thank You for walking through this day with me, even the parts I didn't notice You in. Thank You for the good I got to see. Forgive me for the moments I handled in my own strength instead of Yours.

[PAUSE 6 SECONDS]

Tomorrow is not here yet. Tonight, I rest in what today already was — fully known by You, fully loved by You.

[PAUSE 6 SECONDS]

Sleep in that peace.
        """.trimIndent()
    ),
    AudioSession(
        id = "psalm23_sleep",
        title = "Psalm 23 for Sleep",
        durationSeconds = 480,
        category = "Sleep",
        scriptText = """
Let your body sink into stillness. There is nothing left to do tonight.

[PAUSE 6 SECONDS]

We're going to move slowly through one of the oldest, most trusted prayers in Scripture — Psalm 23. Let each line settle before moving to the next.

The Lord is my shepherd — I lack nothing.

[PAUSE 8 SECONDS]

He makes me lie down in green pastures. He leads me beside quiet waters.

[PAUSE 8 SECONDS]

He restores my soul. He guides me along the right paths for His name's sake.

[PAUSE 8 SECONDS]

Even though I walk through the darkest valley, I will fear no evil, for He is with me.

[PAUSE 8 SECONDS]

His presence comforts me.

[PAUSE 6 SECONDS]

He prepares a table before me, even in the presence of those who trouble me. He anoints my head with oil; my cup overflows.

[PAUSE 8 SECONDS]

Surely goodness and mercy will follow me all the days of my life, and I will dwell in the house of the Lord forever.

[PAUSE 10 SECONDS]

You are being watched over tonight, exactly as you are. Let sleep come.
        """.trimIndent()
    ),
    AudioSession(
        id = "worry_awake",
        title = "When Worry Keeps You Awake",
        durationSeconds = 420,
        category = "Sleep",
        scriptText = """
If your mind is racing right now, that's okay. This is for exactly that.

[PAUSE 4 SECONDS]

Worry has a way of feeling productive at night — like if you just think about it enough, you'll solve it. But lying here reviewing it again will not change it tonight. It will only cost you sleep you need.

[PAUSE 6 SECONDS]

So let's do something different. Name the worry, just once, honestly — to God, not to yourself on a loop.

[PAUSE 8 SECONDS]

Pray with me:

Lord, here it is — the thing my mind keeps circling back to. I'm not pretending it isn't real. But I am choosing, tonight, to put it in Your hands instead of mine.

[PAUSE 6 SECONDS]

You do not sleep. You do not need me awake to keep working on my behalf. So I can actually rest.

[PAUSE 6 SECONDS]

Cast your cares on Him, because He cares for you. Not tomorrow's version of you who has it figured out — you, right now, mid-worry, still loved.

[PAUSE 8 SECONDS]

Let your shoulders drop. Let your jaw unclench. The thing will still be there in the morning if it needs you — but it does not need you right now.

[PAUSE 6 SECONDS]

Rest.
        """.trimIndent()
    ),
    AudioSession(
        id = "running_on_empty",
        title = "When You're Running on Empty",
        durationSeconds = 420,
        category = "Crisis",
        scriptText = """
If you're here, something in you is tired in a deeper way than sleep can fix. That's alright. You don't have to perform strength right now.

[PAUSE 6 SECONDS]

Even some of the strongest people in Scripture hit this point. Elijah, after a great victory, sat down under a tree and told God he'd had enough — he was that spent, that discouraged. And God's first response wasn't a lecture. It was food, rest, and a quiet presence.

[PAUSE 6 SECONDS]

So before anything else: when did you last really rest? Really eat? Really let someone help?

[PAUSE 8 SECONDS]

Pray with me:

God, I'm running on empty in a way I don't know how to fix myself. I don't need a pep talk right now — I need You to carry some of this weight, because I can't anymore.

[PAUSE 6 SECONDS]

I don't have to see the whole way forward tonight. I just have to take the next small step. That's enough for today.

[PAUSE 6 SECONDS]

He gives strength to the weary and increases the power of the weak. Not to those who have it together — to the weary. That's who this promise is for.

[PAUSE 8 SECONDS]

If this heaviness has been sitting on you for a while, please don't carry it alone — talk to someone today: a friend, a pastor, a counselor. Asking for help is not weakness; it's wisdom.

[PAUSE 6 SECONDS]

You are still here, still showing up. That counts for more than it feels like right now.
        """.trimIndent()
    ),
    AudioSession(
        id = "prayer_for_healing",
        title = "Prayer for Healing",
        durationSeconds = 360,
        category = "Strength",
        scriptText = """
Whether this sickness is in your body, or you're praying for someone else's, bring it honestly to God tonight. He is not distant from pain — He entered into it Himself.

[PAUSE 6 SECONDS]

You don't have to pretend to feel strong right now. You don't have to have the right words. God already knows exactly where it hurts.

[PAUSE 6 SECONDS]

Pray with me:

Lord, You are the God who heals. I bring this body — this struggle, this diagnosis, this pain — before You. I'm not asking You to pretend it isn't hard. I'm asking You to be near in it.

[PAUSE 8 SECONDS]

Give wisdom to the doctors and caregivers involved. Give patience for the waiting, for the treatments, for the parts that are slow. Give peace that doesn't depend on the outcome being exactly what I'm hoping for.

[PAUSE 6 SECONDS]

Whatever happens in this body, let my spirit know that I am held, that I am not forgotten, and that this pain is not the end of my story.

[PAUSE 8 SECONDS]

He heals the brokenhearted and binds up their wounds — whatever kind of wound this is.

[PAUSE 6 SECONDS]

Rest in that tonight. You are being held.
        """.trimIndent()
    ),
    AudioSession(
        id = "prayer_for_marriage",
        title = "Prayer for Your Marriage",
        durationSeconds = 360,
        category = "Relationships",
        scriptText = """
Marriage is one of the hardest, most sanctifying things God gives us — and tonight, whatever season yours is in, bring it to Him honestly.

[PAUSE 6 SECONDS]

Maybe things are good right now, and you want to say thank you. Maybe things are strained, and you're not sure how to fix it. Maybe you're just tired, and connection feels like one more task. All of that is welcome here.

[PAUSE 6 SECONDS]

Pray with me:

Lord, thank You for the person You've given me to walk through life with. Thank You for what's good between us, even the small, ordinary things.

[PAUSE 6 SECONDS]

Where there's distance right now, help me move toward my spouse instead of away. Where I've been impatient, soften me. Where I've been unseen, help me speak that honestly instead of letting it grow quiet and bitter.

[PAUSE 8 SECONDS]

Help us choose each other again today — not because every feeling lines up, but because we made a covenant, and covenants are kept on purpose.

[PAUSE 6 SECONDS]

Let love be patient. Let it be kind. Let it keep no record of wrongs. Teach us both to love like that, one ordinary day at a time.

[PAUSE 6 SECONDS]

Amen.
        """.trimIndent()
    ),
    AudioSession(
        id = "prayer_for_children",
        title = "Prayer for Your Children",
        durationSeconds = 360,
        category = "Relationships",
        scriptText = """
Whatever today looked like with your kids — the sweet moments, the meltdowns, the moments you weren't proud of — bring it all to God now.

[PAUSE 6 SECONDS]

Parenting is one of the clearest places we feel our own limits. You cannot control their hearts, their choices, or their futures. But you know who can.

[PAUSE 6 SECONDS]

Pray with me:

Lord, thank You for my children — for the gift and the weight of raising them. Thank You for trusting me with hearts that are really Yours.

[PAUSE 6 SECONDS]

Where I lost my patience today, forgive me, and help me make it right with them. Where I'm worried about who they're becoming, remind me that You are working even when I can't see it.

[PAUSE 8 SECONDS]

Give me wisdom for the moments I don't know how to handle. Give me energy I don't have on my own. Give me eyes to see them the way You see them — not as a problem to manage, but as a person to love.

[PAUSE 6 SECONDS]

Watch over them tonight. Go ahead of them tomorrow. Let them grow up knowing, without question, that they are deeply loved — by me, and by You.

[PAUSE 6 SECONDS]

Amen.
        """.trimIndent()
    )
)
