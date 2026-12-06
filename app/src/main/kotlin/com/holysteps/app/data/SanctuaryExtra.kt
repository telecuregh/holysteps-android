package com.holysteps.app.data

// More guided audio: ten Audio Sanctuary journeys (Faith mode) and ten Calm Sessions (Wellness mode, no faith
// wording, ids start with "w_"). Same script markup as Sanctuary.kt. Scripture is quoted from the World English Bible
// (public domain); where the WEB uses the divine name, the passage is described rather than quoted.

private fun j(id: String, title: String, subtitle: String, moment: SanctuaryMoment, sound: Soundscape, scene: SceneKind, breath: BreathPattern, script: String, premium: Boolean = false) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = moment, script = script.trimIndent(),
        soundscape = sound, scene = scene, breath = breath, premium = premium)

internal val MORE_SANCTUARY_JOURNEYS: List<SanctuaryJourney> = listOf(
    j("morning_be_still", "Be Still This Morning", "Five quiet minutes with Psalm 46 before the day begins",
        SanctuaryMoment.MORNING, Soundscape.STREAM, SceneKind.DAWN, BreathPattern.CALM, """
Good morning. Before you check anything or answer anyone, let's give the first few minutes of this day to God.

[PAUSE 3 SECONDS]

Sit comfortably. Let your hands rest open on your lap. We'll breathe slowly, in for four, and out for six.

[BREATHE CALM 4]

There's a short line in Psalm forty-six that has steadied people for three thousand years. "Be still, and know that I am God."

[PAUSE 6 SECONDS]

Be still. Not busy, not planning. Just still. Let your body be quiet for a moment.

[PAUSE 10 SECONDS]

And know. Not guess, not hope. Know that He is God, and that today is in His hands before it's in yours.

[PAUSE 10 SECONDS]

Now bring the day ahead to mind. The things you have to do. The people you'll see. The thing you're dreading, if there is one.

[PAUSE 12 SECONDS]

Hold it all up to Him, one piece at a time, and say, "This is Yours."

[PAUSE 15 SECONDS]

Let's pray. Lord, before the noise starts, I want to hear You. Go ahead of me into this day. Give me a quiet heart in the busy hours, patience with the people I meet, and the strength to do the next right thing. I belong to You today. Amen.

[PAUSE 5 SECONDS]

Take one more slow breath. Then rise, and carry that stillness with you.
""", premium = true),

    j("midday_come_to_me", "Come to Me at Midday", "A short rest for the middle of a heavy day, with Matthew 11",
        SanctuaryMoment.MIDDAY, Soundscape.RAIN, SceneKind.DAY, BreathPattern.CALM, """
You're in the middle of the day, and maybe it's already been a lot. Let's stop for three minutes.

[PAUSE 3 SECONDS]

Drop your shoulders. Unclench your jaw. Let your eyes rest on something still, or close them.

[PAUSE 5 SECONDS]

Breathe in for four, and let it out slowly for six.

[BREATHE CALM 4]

Jesus said, "Come to me, all you who labor and are heavily burdened, and I will give you rest."

[PAUSE 6 SECONDS]

Notice who He invites. Not the people who have it all together. The tired ones. The ones carrying too much. That might be you right now.

[PAUSE 8 SECONDS]

So come. Name what's weighing on you this afternoon. A deadline, a conversation, a worry, simple tiredness.

[PAUSE 12 SECONDS]

Now picture setting it down at His feet, just for these few minutes.

[PAUSE 10 SECONDS]

He goes on, "Take my yoke upon you, and learn from me, for I am gentle and humble in heart; and you will find rest for your souls."

[PAUSE 8 SECONDS]

Gentle and humble. That's how He'll walk the rest of this day with you.

[PAUSE 5 SECONDS]

Lord, I'm tired, and the day isn't over. Thank You for inviting me to rest. Carry what I can't, and help me finish this day with a gentle heart. Amen.

[PAUSE 3 SECONDS]

One more slow breath, and back you go, a little lighter.
"""),

    j("post_workout_temple", "Your Body, His Temple", "A cool-down with thanks for the body you just moved",
        SanctuaryMoment.POST_WORKOUT, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Well done. You moved your body today, and that matters. Let's cool down together and give thanks.

[PAUSE 3 SECONDS]

Stand or sit comfortably. Let your heart rate come down. Breathe in through your nose for four, and out through your mouth for six.

[BREATHE CALM 5]

Roll your shoulders back slowly. Let your arms hang loose. Gently tip your head to one side, then the other.

[PAUSE 10 SECONDS]

Paul wrote, "Don't you know that your body is a temple of the Holy Spirit which is in you, which you have from God?"

[PAUSE 6 SECONDS]

Your body is a gift. Not a project to be ashamed of, and not an idol to be worshipped. A gift to be cared for.

[PAUSE 8 SECONDS]

Thank God for one part of your body that worked hard today. Your legs. Your lungs. Your heart, still beating strong.

[PAUSE 10 SECONDS]

Now reach both arms up high, and slowly fold forward, letting your head hang heavy.

[PAUSE 12 SECONDS]

Slowly roll back up, one vertebra at a time.

[PAUSE 8 SECONDS]

Lord, thank You for this body and for the strength You gave me today. Help me care for it with wisdom, rest it when it needs rest, and use it to love the people around me. Amen.

[PAUSE 5 SECONDS]

Drink some water. You've earned it.
"""),

    j("evening_peace_i_leave", "Peace I Leave With You", "Close the day by handing God what's left of it",
        SanctuaryMoment.EVENING, Soundscape.NIGHT, SceneKind.DUSK, BreathPattern.SLEEP, """
Good evening. The day is ending, whether it went well or not. Let's close it with God.

[PAUSE 3 SECONDS]

Get comfortable. Let your body settle. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Jesus said to His friends on their last night together, "Peace I leave with you. My peace I give to you; not as the world gives, I give to you. Don't let your heart be troubled, neither let it be fearful."

[PAUSE 8 SECONDS]

His peace isn't the world's kind, the kind that only comes when everything goes right. It's the kind that holds even when things don't.

[PAUSE 8 SECONDS]

Think back over today. Where did you see something good? A kindness, a laugh, a small win.

[PAUSE 12 SECONDS]

Thank Him for it.

[PAUSE 8 SECONDS]

Now, where did today go wrong? Something you said, or didn't say. Something that still stings.

[PAUSE 12 SECONDS]

Give that to Him too. Ask forgiveness where you need it, and let the rest go.

[PAUSE 12 SECONDS]

Lord, thank You for walking with me through this day. Forgive what I got wrong. Heal what hurt me. Give me Your peace tonight, the peace the world can't give. Amen.

[PAUSE 8 SECONDS]

Let your heart be untroubled. The day is done.
"""),

    j("anxious_cast_care", "Cast Your Cares", "A slow handing over of worries, one at a time",
        SanctuaryMoment.ANXIOUS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.BOX, """
If your mind is racing right now, that's okay. We're going to slow it down together, one breath and one worry at a time.

[PAUSE 3 SECONDS]

Put your feet flat on the floor. Feel the ground holding you up.

[PAUSE 5 SECONDS]

Let's breathe in a box. In for four, hold for four, out for four, hold for four.

[BREATHE BOX 4]

Peter wrote, "Cast all your worries on him, because he cares for you."

[PAUSE 6 SECONDS]

Not some of your worries. All of them. And the reason is simple: because He cares for you.

[PAUSE 8 SECONDS]

Let's do it slowly. Name the first worry on your mind. Just one.

[PAUSE 10 SECONDS]

Now picture placing it in His hands. Say, "Lord, this is Yours."

[PAUSE 8 SECONDS]

Is there another one? Name it.

[PAUSE 10 SECONDS]

Place it in His hands. "Lord, this is Yours too."

[PAUSE 8 SECONDS]

And another, if there is one.

[PAUSE 10 SECONDS]

"This one too."

[PAUSE 8 SECONDS]

Let's breathe again. In for four, hold, out for four, hold.

[BREATHE BOX 3]

Lord, You know everything that's crowding my mind. I can't carry it all, and You never asked me to. I give it to You. Hold it while I rest, and give me what I need for the next small step. Amen.

[PAUSE 5 SECONDS]

If the worries come back, that's alright. Just hand them over again. He never gets tired of catching them.
"""),

    j("cycle_gentle_day", "A Gentle Day for Your Body", "Comfort for cramps, low energy and hard cycle days",
        SanctuaryMoment.CYCLE, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.CALM, """
If your body is hurting today, or you just feel heavy and low, this is a place to be gentle with yourself.

[PAUSE 3 SECONDS]

Get as comfortable as you can. A warm pillow or a hand on your lower belly can help.

[PAUSE 5 SECONDS]

Breathe in slowly for four, and let it out for six. Let each out-breath soften the places that ache.

[BREATHE CALM 5]

The psalmist wrote, "I will give thanks to you, for I am fearfully and wonderfully made."

[PAUSE 6 SECONDS]

Even on days like this, your body is wonderfully made. The rhythm you're in right now is part of how God designed you.

[PAUSE 8 SECONDS]

You don't have to push through today like nothing is happening. Rest is allowed. Saying no is allowed. Going slower is allowed.

[PAUSE 8 SECONDS]

Bring your attention to where it hurts. Breathe toward that place, slowly. In, and a long, soft breath out.

[PAUSE 15 SECONDS]

Let your belly be soft. Let your hips be heavy. Let your jaw go loose.

[PAUSE 10 SECONDS]

Lord, my body is tired and sore today. Thank You that You made me with care, and that You don't love me less on my hard days. Ease the pain, give me rest, and help me be kind to myself. Amen.

[PAUSE 5 SECONDS]

If your pain is severe, or much worse than usual, please talk to your doctor. For now, rest. You're doing enough.
"""),

    j("menopause_carry_you", "Even to Gray Hairs", "Comfort for the changes of midlife, with Isaiah 46",
        SanctuaryMoment.MENOPAUSE, Soundscape.STREAM, SceneKind.DUSK, BreathPattern.PACED, """
This season of life brings real changes. Hot flashes, broken sleep, a body that doesn't feel like yours some days. Let's take a few minutes to breathe and remember who holds you.

[PAUSE 3 SECONDS]

We'll breathe slowly and evenly, in for five and out for five. Slow, paced breathing like this can ease a hot flash.

[BREATHE PACED 6]

God spoke through Isaiah to people growing older. "Even to old age I am he, and even to gray hairs I will carry you. I have made, and I will bear. Yes, I will carry, and will deliver."

[PAUSE 8 SECONDS]

He made you. He has carried you through every season so far. And He promises to keep carrying you through this one.

[PAUSE 8 SECONDS]

Think of something this season has given you. Wisdom you didn't have at twenty. People who know you well. A clearer sense of what matters.

[PAUSE 12 SECONDS]

Thank Him for it.

[PAUSE 8 SECONDS]

And name what's hard right now. The tiredness, the mood swings, the grief for what's changing.

[PAUSE 12 SECONDS]

Lord, my body is changing and some days I don't recognize it. Thank You that You don't change. Carry me through this season. Give me rest at night, patience with myself, and joy in who I'm becoming. Amen.

[PAUSE 5 SECONDS]

Breathe slowly again, in for five, and out for five.

[BREATHE PACED 3]
""", premium = true),

    j("strength_grace_enough", "My Grace Is Enough", "Strength for when you feel weak, with 2 Corinthians 12",
        SanctuaryMoment.STRENGTH, Soundscape.SANCTUARY, SceneKind.MOUNTAIN, BreathPattern.CALM, """
Maybe you feel weak right now. Worn out, not enough, out of strength. This is for you.

[PAUSE 3 SECONDS]

Sit tall, but relaxed. Breathe in for four, and out for six.

[BREATHE CALM 4]

Paul begged God three times to take away something that was hurting him. And God answered, "My grace is sufficient for you, for my power is made perfect in weakness."

[PAUSE 8 SECONDS]

God didn't say "you're strong enough." He said "My grace is enough." The strength doesn't have to come from you.

[PAUSE 8 SECONDS]

Paul's answer was, "Most gladly therefore I will rather glory in my weaknesses, that the power of Christ may rest on me."

[PAUSE 8 SECONDS]

Where do you feel weakest right now? Your health, your work, a relationship, your faith itself?

[PAUSE 12 SECONDS]

Tell Him honestly. You don't have to pretend to be strong in front of God.

[PAUSE 10 SECONDS]

Now picture His strength resting on you, like a warm hand on your shoulder.

[PAUSE 10 SECONDS]

Lord, I'm not strong enough for this on my own. I don't have to be. Let Your grace be enough for me today. Let Your power show up right where I'm weakest. Amen.

[PAUSE 5 SECONDS]

Take a deep breath, and stand up a little taller. Not because you're strong, but because He is.
"""),

    j("strength_all_things", "Through Christ Who Strengthens Me", "Courage before something hard",
        SanctuaryMoment.STRENGTH, Soundscape.SANCTUARY, SceneKind.MOUNTAIN, BreathPattern.BOX, """
Something hard is in front of you. A test, a conversation, a long day, a step of faith. Let's get ready together.

[PAUSE 3 SECONDS]

Plant your feet. Square your shoulders. Breathe in a box, in for four, hold, out for four, hold.

[BREATHE BOX 4]

Paul wrote, "I can do all things through Christ, who strengthens me."

[PAUSE 6 SECONDS]

He wrote it from prison, after learning to be content with plenty and with very little. It isn't a promise that everything will go your way. It's a promise that Christ will give you the strength for whatever comes.

[PAUSE 10 SECONDS]

Picture the hard thing ahead of you. See yourself walking into it.

[PAUSE 10 SECONDS]

Now picture Christ walking in beside you.

[PAUSE 10 SECONDS]

Say it with me, quietly. I can do all things through Christ, who strengthens me.

[PAUSE 8 SECONDS]

Again. I can do all things through Christ, who strengthens me.

[PAUSE 8 SECONDS]

Lord, I'm nervous. Give me courage, clear thinking and the right words. Whatever happens, help me act with honesty and love. I'm not going in alone. Amen.

[PAUSE 5 SECONDS]

One more strong breath in, and out. Go. He's with you.
""", premium = true),

    j("relationships_love_is_patient", "Love Is Patient", "Praying for a relationship that feels strained",
        SanctuaryMoment.RELATIONSHIPS, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Relationships can be the most beautiful and the hardest part of life. Let's bring someone you love before God.

[PAUSE 3 SECONDS]

Breathe in for four, and out slowly for six.

[BREATHE CALM 4]

Paul described love this way. "Love is patient and is kind; love doesn't envy. Love doesn't brag, is not proud, doesn't behave itself inappropriately, doesn't seek its own way, is not provoked, takes no account of evil."

[PAUSE 10 SECONDS]

That's a high bar. None of us love like that all the time. But it's the kind of love God shows us, and the kind He can grow in us.

[PAUSE 8 SECONDS]

Bring to mind someone you're struggling with right now. A spouse, a parent, a child, a friend.

[PAUSE 10 SECONDS]

Picture their face. Remember something good about them.

[PAUSE 10 SECONDS]

Now be honest about where you've fallen short with them. Impatience, harsh words, keeping score.

[PAUSE 12 SECONDS]

Lord, I love this person, and right now it's hard. Forgive me for where I've been unkind or impatient. Soften my heart and theirs. Help me listen more, keep less score, and love them the way You love me. Amen.

[PAUSE 5 SECONDS]

Is there one small, kind thing you could do for them today? Hold onto it.

[PAUSE 8 SECONDS]

Go gently.
""", premium = true),

    j("relationships_forgive", "Forgiving One Another", "Letting go of a hurt, with Ephesians 4",
        SanctuaryMoment.RELATIONSHIPS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.CALM, """
Someone hurt you. Maybe recently, maybe a long time ago. Let's bring that hurt to God, honestly.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six. Let your shoulders drop.

[BREATHE CALM 4]

Paul wrote, "Be kind to one another, tender hearted, forgiving each other, just as God also in Christ forgave you."

[PAUSE 8 SECONDS]

Forgiving doesn't mean what they did was okay. It doesn't mean you must trust them again or pretend it didn't happen. It means you stop carrying the debt, and hand it to God.

[PAUSE 10 SECONDS]

Bring to mind the person, and what they did. Notice how it still feels.

[PAUSE 12 SECONDS]

Tell God the truth about it. He can handle your anger and your sadness.

[PAUSE 12 SECONDS]

Now, if you're ready, and only if you are, say, "Lord, I choose to forgive. I'm handing this debt to You."

[PAUSE 12 SECONDS]

If you're not ready yet, that's alright. Say, "Lord, make me willing to forgive."

[PAUSE 10 SECONDS]

Lord, You forgave me far more than I could ever repay. Help me forgive the way You forgave me. Heal the wound this left, and guard my heart from bitterness. Amen.

[PAUSE 5 SECONDS]

Forgiveness is often a journey, not a single moment. Come back to this as many times as you need.
"""),
)

internal val MORE_WELLNESS_SESSIONS: List<SanctuaryJourney> = listOf(
    j("w_morning_arrive", "Arrive in Your Morning", "Five slow minutes before the day starts asking things of you",
        SanctuaryMoment.MORNING, Soundscape.STREAM, SceneKind.DAWN, BreathPattern.CALM, """
Good morning. Before you check anything or answer anyone, let's give the first few minutes of today to you.

[PAUSE 3 SECONDS]

Sit comfortably. Let your hands rest open. Breathe in for four, and out for six.

[BREATHE CALM 4]

Notice your body as it is this morning. Stiff, rested, tired, restless. No judgment, just noticing.

[PAUSE 10 SECONDS]

Now bring the day ahead to mind. The things you need to do. The people you'll see. The one thing you're not looking forward to.

[PAUSE 12 SECONDS]

Pick one word for how you want to move through today. Steady. Kind. Focused. Patient. Whatever fits.

[PAUSE 12 SECONDS]

Say that word quietly to yourself as you breathe out.

[PAUSE 10 SECONDS]

And pick one small thing you'll do today just because it's good for you. A walk. A glass of water. A call to a friend.

[PAUSE 10 SECONDS]

One more slow breath, in, and out.

[BREATHE CALM 2]

Carry your word with you. Today has room for you in it.
""", premium = true),

    j("w_midday_pause", "The Midday Pause", "Three minutes to reset in the middle of a heavy day",
        SanctuaryMoment.MIDDAY, Soundscape.RAIN, SceneKind.DAY, BreathPattern.CALM, """
You're halfway through the day. Let's stop for three minutes.

[PAUSE 3 SECONDS]

Let your shoulders fall. Loosen your jaw. Rest your eyes on something still, or let them close.

[PAUSE 5 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 4]

Scan your body quickly. Where are you holding tension? Your neck, your hands, your stomach?

[PAUSE 10 SECONDS]

Breathe into that place, and let it loosen a little on the out-breath.

[PAUSE 10 SECONDS]

Now name what's weighing on you this afternoon. Just name it, without solving it.

[PAUSE 10 SECONDS]

Ask yourself: what's the one thing that actually needs to happen next? Just one.

[PAUSE 10 SECONDS]

That's all you have to do. The next thing.

[PAUSE 5 SECONDS]

Roll your shoulders back, and take one more deep breath.

[BREATHE CALM 2]

Back you go, a little lighter.
"""),

    j("w_post_workout_thanks", "Thank Your Body", "A cool-down that ends with gratitude",
        SanctuaryMoment.POST_WORKOUT, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Well done. You moved your body today. Let's cool down together.

[PAUSE 3 SECONDS]

Let your heart rate come down. In through your nose to a count of four, and out through your mouth to a count of six.

[BREATHE CALM 5]

Slowly roll your shoulders backward. Let your arms dangle. Ease your head toward one shoulder, then the other.

[PAUSE 10 SECONDS]

Reach both arms up high, and slowly fold forward, letting your head hang heavy.

[PAUSE 12 SECONDS]

Now come back up slowly, stacking your spine one piece at a time.

[PAUSE 8 SECONDS]

Now thank one part of your body that worked hard today. Your legs. Your lungs. Your heart, still beating strong.

[PAUSE 10 SECONDS]

Your body isn't a project to fix. It's the one place you live, and today you took care of it.

[PAUSE 8 SECONDS]

Drink some water, and notice how good it feels to have done this.
"""),

    j("w_evening_close", "Close the Day", "Let today be finished, the good and the hard",
        SanctuaryMoment.EVENING, Soundscape.NIGHT, SceneKind.DUSK, BreathPattern.SLEEP, """
Good evening. Whatever today was, it's ending. Let's close it gently.

[PAUSE 3 SECONDS]

Settle in. We'll breathe in for four, hold for seven, and breathe out for eight.

[BREATHE SLEEP 3]

Think back over today. Where was there something good? A kindness, a laugh, a small win.

[PAUSE 12 SECONDS]

Let yourself feel grateful for it.

[PAUSE 8 SECONDS]

Now, where did today go wrong? Something you said, or didn't do, or that someone did to you.

[PAUSE 12 SECONDS]

Notice it, and then decide: is there anything you need to do about this tomorrow? If so, make a note in your mind.

[PAUSE 10 SECONDS]

And if there's nothing to do, let it go. Today is finished.

[PAUSE 10 SECONDS]

Say to yourself, "I did what I could today. That's enough."

[PAUSE 8 SECONDS]

One slow breath in, and a long, easy breath out.

[BREATHE SLEEP 2]

The day is done. You can rest.
"""),

    j("w_anxious_one_at_a_time", "One Worry at a Time", "Name each worry, set it down, and breathe",
        SanctuaryMoment.ANXIOUS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.BOX, """
If your mind is racing right now, that's okay. We'll slow it down, one breath and one worry at a time.

[PAUSE 3 SECONDS]

Press both feet into the floor. Notice how firmly it holds you.

[PAUSE 5 SECONDS]

Let's box-breathe together. Four counts in, four held, four counts out, four held.

[BREATHE BOX 4]

Name the first worry on your mind. Just one.

[PAUSE 10 SECONDS]

Ask: is this happening right now, or is it something that might happen?

[PAUSE 8 SECONDS]

Picture setting it down on a table beside you. It's still there. You just don't have to hold it this minute.

[PAUSE 8 SECONDS]

Is there another one? Name it.

[PAUSE 10 SECONDS]

Set it down beside the first.

[PAUSE 8 SECONDS]

And another, if there is one. Name it, and set it down.

[PAUSE 10 SECONDS]

Breathe in a box again.

[BREATHE BOX 3]

Your worries are on the table, not in your hands. You can come back to them later, with a calmer mind.

[PAUSE 5 SECONDS]

If anxiety is heavy most days, please talk to your doctor or someone you trust. For now, keep breathing slowly.
"""),

    j("w_cycle_gentle", "A Gentle Day", "Comfort for cramps, low energy and hard cycle days",
        SanctuaryMoment.CYCLE, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.CALM, """
If your body aches today, or you feel heavy and low, let this be a few minutes of gentleness.

[PAUSE 3 SECONDS]

Find the most comfortable position you can. Warmth on your lower belly often helps.

[PAUSE 5 SECONDS]

Breathe in for four, and out for six. Let each out-breath soften the places that ache.

[BREATHE CALM 5]

The rhythm your body is in right now is normal, and it's okay to feel it. You don't have to push through today like nothing is happening.

[PAUSE 8 SECONDS]

Rest is allowed. Saying no is allowed. Going slower is allowed.

[PAUSE 8 SECONDS]

Bring your attention to where it hurts. Breathe toward that place, slowly.

[PAUSE 15 SECONDS]

Soften your belly. Let your hips sink. Let your jaw hang loose.

[PAUSE 10 SECONDS]

Say to yourself, "I'm allowed to take care of myself today."

[PAUSE 8 SECONDS]

If the pain is severe or much worse than normal, please see your doctor. For now, rest. You're doing enough.
"""),

    j("w_menopause_cool", "Cool and Steady", "Paced breathing and comfort for hot flashes and midlife changes",
        SanctuaryMoment.MENOPAUSE, Soundscape.STREAM, SceneKind.DUSK, BreathPattern.PACED, """
This season brings real changes. Hot flashes, broken sleep, a body that doesn't always feel like yours. Let's take a few minutes to steady things.

[PAUSE 3 SECONDS]

We'll breathe slowly and evenly, in for five, and out for five. Paced breathing like this can ease a hot flash.

[BREATHE PACED 6]

Imagine cool air on your skin. A breeze off a lake. Cool water on your wrists.

[PAUSE 10 SECONDS]

Let your shoulders drop and your hands soften.

[PAUSE 8 SECONDS]

Think of what this stage of life has given you. Hard-won wisdom. People who really know you. A sharper sense of what matters.

[PAUSE 12 SECONDS]

And name what's hard right now, honestly. The tiredness, the mood swings, the grief for what's changing.

[PAUSE 12 SECONDS]

Both are true. This season is hard, and it's also yours.

[PAUSE 8 SECONDS]

Once more, slow and even. Five counts in, five counts out.

[BREATHE PACED 3]

Be patient with yourself. You're becoming someone new, and that takes time.
""", premium = true),

    j("w_strength_enough", "You Are Enough for Today", "Steadiness for when you feel worn out",
        SanctuaryMoment.STRENGTH, Soundscape.SANCTUARY, SceneKind.MOUNTAIN, BreathPattern.CALM, """
Maybe you feel drained right now. Tired, stretched thin, running on empty. This is for you.

[PAUSE 3 SECONDS]

Sit tall but relaxed. Breathe in for four, and out for six.

[BREATHE CALM 4]

Think of a hard thing you've already made it through. Something you didn't think you could survive, but you did.

[PAUSE 12 SECONDS]

Remember how you got through it. Who helped. What you held onto.

[PAUSE 12 SECONDS]

That strength is still in you. It didn't go anywhere.

[PAUSE 8 SECONDS]

You don't have to be strong for the whole week. Just for today. Just for the next hour.

[PAUSE 8 SECONDS]

Who could you lean on right now? A friend, a family member, someone who'd want to know.

[PAUSE 10 SECONDS]

Say to yourself, "I don't have to do this alone, and I don't have to do it all at once."

[PAUSE 8 SECONDS]

Take a deep breath, and sit up a little taller.
"""),

    j("w_strength_courage", "Courage Before Something Hard", "Get ready for a test, a talk or a big step",
        SanctuaryMoment.STRENGTH, Soundscape.SANCTUARY, SceneKind.MOUNTAIN, BreathPattern.BOX, """
Something hard is in front of you. A test, a conversation, a long day, a big step. Let's get ready together.

[PAUSE 3 SECONDS]

Stand firm. Pull your shoulders back. Box-breathe: in for four, hold, out for four, hold.

[BREATHE BOX 4]

Nerves aren't a sign you're not ready. They're your body getting ready to do something that matters.

[PAUSE 8 SECONDS]

Picture the hard thing ahead of you. See yourself walking into it calmly.

[PAUSE 10 SECONDS]

See it going well. Your voice steady. Your mind clear.

[PAUSE 10 SECONDS]

Decide on your first sentence, or your first step. Just that.

[PAUSE 10 SECONDS]

Say quietly, "I've prepared. I can do this."

[PAUSE 6 SECONDS]

Again. "I've prepared. I can do this."

[PAUSE 6 SECONDS]

One more strong breath in, and out. Go.
""", premium = true),

    j("w_relationships_repair", "Repairing a Connection", "Patience and perspective for a strained relationship",
        SanctuaryMoment.RELATIONSHIPS, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Relationships can be the most beautiful and the hardest part of life. Let's take a few minutes for one that feels strained.

[PAUSE 3 SECONDS]

Breathe in to a count of four, then let it go slowly to a count of six.

[BREATHE CALM 4]

Bring to mind the person. A partner, a parent, a child, a friend. Picture their face.

[PAUSE 10 SECONDS]

Remember something good about them. Something they did for you, or a moment you shared.

[PAUSE 12 SECONDS]

Now try to see the situation from where they're standing. What might they be afraid of, or hurt by?

[PAUSE 12 SECONDS]

And be honest about your part. Impatience, harsh words, keeping score.

[PAUSE 12 SECONDS]

You can't control what they do. But you can choose your next step.

[PAUSE 8 SECONDS]

Is there one small, kind thing you could do for them today? A message, a question, an apology.

[PAUSE 10 SECONDS]

Hold onto it. Go gently.
"""),
)
