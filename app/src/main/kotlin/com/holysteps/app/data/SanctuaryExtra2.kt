package com.holysteps.app.data

// A further round of guided audio: ten Audio Sanctuary journeys and ten Calm Sessions (Wellness mode, "w_" ids, no
// faith wording). Scripture from the World English Bible (public domain); where the WEB uses the divine name, the
// passage is described rather than quoted.

private fun k(id: String, title: String, subtitle: String, moment: SanctuaryMoment, sound: Soundscape, scene: SceneKind, breath: BreathPattern, script: String, premium: Boolean = false) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = moment, script = script.trimIndent(),
        soundscape = sound, scene = scene, breath = breath, premium = premium)

internal val MORE2_SANCTUARY_JOURNEYS: List<SanctuaryJourney> = listOf(
    k("morning_clothed", "Clothed for the Day", "Choose compassion, kindness and patience as you dress, with Colossians 3",
        SanctuaryMoment.MORNING, Soundscape.STREAM, SceneKind.DAWN, BreathPattern.CALM, """
Good morning. You'll get dressed soon. Let's also get dressed on the inside.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 4]

Paul wrote, "Put on therefore, as God's chosen ones, holy and beloved, a heart of compassion, kindness, lowliness, humility, and perseverance."

[PAUSE 8 SECONDS]

Notice how he starts. Chosen, holy and beloved. That's who you are before you do anything today.

[PAUSE 8 SECONDS]

Now, like choosing clothes, pick one of these to put on first. Compassion. Kindness. Humility. Patience.

[PAUSE 10 SECONDS]

Picture a moment today where you'll need it. A hard conversation, a long line, a tired evening with family.

[PAUSE 10 SECONDS]

Lord, thank You that I'm chosen and loved. Clothe me today with compassion, kindness and patience, especially where I'll find it hardest. Amen.

[PAUSE 5 SECONDS]

Get up, and wear it well.
"""),

    k("midday_shepherd", "The Lord Is My Shepherd", "Psalm 23 for the middle of a busy day",
        SanctuaryMoment.MIDDAY, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Let's take a few minutes in the middle of your day with the best-loved psalm of all.

[PAUSE 3 SECONDS]

Let your shoulders drop. Breathe in for four, and out for six.

[BREATHE CALM 4]

David, who had been a shepherd boy, wrote that the Lord is his shepherd, and so he lacks nothing.

[PAUSE 8 SECONDS]

Picture it. You are one of His sheep, and He knows exactly what you need today.

[PAUSE 8 SECONDS]

He makes me lie down in green pastures. He leads me beside still waters. He restores my soul.

[PAUSE 10 SECONDS]

Imagine a quiet field, and slow, clear water. Let your mind rest there for a moment.

[PAUSE 15 SECONDS]

Even though I walk through the valley of the shadow of death, I will fear no evil, for you are with me.

[PAUSE 8 SECONDS]

Whatever valley you're in today, big or small, He's in it with you.

[PAUSE 8 SECONDS]

Lord, be my shepherd this afternoon. Lead me, restore me, and help me trust You with the rest of this day. Amen.

[PAUSE 3 SECONDS]

One more slow breath, and back to your day.
"""),

    k("post_workout_race", "Run the Race", "A cool-down on perseverance, with Hebrews 12",
        SanctuaryMoment.POST_WORKOUT, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Good work. Let your breathing slow down, and let's cool down together.

[PAUSE 3 SECONDS]

Breathe in through your nose for four, and out through your mouth for six.

[BREATHE CALM 5]

The writer of Hebrews says, "Let us run with perseverance the race that is set before us, looking to Jesus."

[PAUSE 8 SECONDS]

Perseverance isn't about being the fastest. It's about not quitting. You showed up today, and that's what perseverance looks like.

[PAUSE 8 SECONDS]

Stretch your legs now. Step one foot back, press the heel down, and hold.

[PAUSE 12 SECONDS]

Switch legs.

[PAUSE 12 SECONDS]

Think of the bigger race you're running. Your family, your work, your faith. Where do you need perseverance right now?

[PAUSE 10 SECONDS]

Lord, thank You for strength today. Help me keep going in every race You've set before me, with my eyes on You. Amen.

[PAUSE 3 SECONDS]

Drink some water. Well done.
"""),

    k("evening_under_his_wings", "Under His Wings", "Shelter for the night, with Psalm 91",
        SanctuaryMoment.EVENING, Soundscape.NIGHT, SceneKind.NIGHT, BreathPattern.SLEEP, """
Good evening. Let's end the day under shelter.

[PAUSE 3 SECONDS]

Get comfortable. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Psalm ninety-one paints a picture of God's care. "He will cover you with his feathers. Under his wings you will take refuge."

[PAUSE 8 SECONDS]

Picture a mother bird spreading her wings over her chicks at night. Warm. Close. Covered.

[PAUSE 10 SECONDS]

The psalm goes on, "You shall not be afraid of the terror by night."

[PAUSE 8 SECONDS]

Is there a fear that tends to visit you at night? Name it to Him.

[PAUSE 12 SECONDS]

Now picture yourself under those wings, with the fear outside.

[PAUSE 12 SECONDS]

Lord, cover me tonight. Shelter me and the people I love. Keep the fears outside, and give me rest. Amen.

[PAUSE 8 SECONDS]

Stay under the wings. You're covered. You can rest.

[BREATHE SLEEP 2]
"""),

    k("anxious_today_only", "Just Today", "Matthew 6 for a mind running into tomorrow",
        SanctuaryMoment.ANXIOUS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.BOX, """
If your mind keeps running ahead to everything that could go wrong, let's bring it back to today.

[PAUSE 3 SECONDS]

Breathe in a box. In for four, hold for four, out for four, hold for four.

[BREATHE BOX 4]

Jesus said, "Don't be anxious for tomorrow, for tomorrow will be anxious for itself. Each day's own evil is sufficient."

[PAUSE 8 SECONDS]

He's not saying tomorrow doesn't matter. He's saying you only have to carry today.

[PAUSE 8 SECONDS]

Just before that, He pointed to the birds and the flowers. God feeds the birds and clothes the lilies, and you are worth far more than they are.

[PAUSE 10 SECONDS]

What's the worry about tomorrow that you keep picking up?

[PAUSE 10 SECONDS]

Set it down. It's not today's job.

[PAUSE 8 SECONDS]

What's one thing you need to do today? Just one.

[PAUSE 10 SECONDS]

Lord, I keep living in tomorrow. Bring me back to today, where You are. Give me what I need for this day, and help me trust You with the next. Amen.

[PAUSE 5 SECONDS]

Breathe in a box once more.

[BREATHE BOX 2]
"""),

    k("anxious_when_afraid", "When I Am Afraid", "A short prayer for fear, with Psalm 56",
        SanctuaryMoment.ANXIOUS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.CALM, """
If you're afraid right now, you're not alone. Let's breathe and pray together.

[PAUSE 3 SECONDS]

Put one hand on your chest. Breathe in for four, and out slowly for six.

[BREATHE CALM 5]

David wrote this when he was running for his life. "When I am afraid, I will put my trust in you."

[PAUSE 8 SECONDS]

Notice, he doesn't say "I'm never afraid." He says "when I am afraid." Fear came. And when it did, he chose where to put his trust.

[PAUSE 10 SECONDS]

Name what you're afraid of. Say it plainly to God.

[PAUSE 12 SECONDS]

Now say with David, "When I am afraid, I will trust in You."

[PAUSE 8 SECONDS]

Say it again, slowly.

[PAUSE 8 SECONDS]

Lord, I'm scared. I don't have to pretend I'm not. I put my trust in You. Hold me steady, and show me the next step. Amen.

[PAUSE 5 SECONDS]

Keep breathing slowly. If you're in danger or thinking of hurting yourself, call your local emergency number right now, or reach out to a crisis line where you live.
"""),

    k("cycle_knit_together", "Knit Together", "Body kindness for any day of your cycle, with Psalm 139",
        SanctuaryMoment.CYCLE, Soundscape.STREAM, SceneKind.FOREST, BreathPattern.CALM, """
Let's take a few minutes to be kind to the body God made.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 4]

The psalmist wrote, "For you formed my inmost being. You knit me together in my mother's womb."

[PAUSE 8 SECONDS]

Every part of you was formed with care, including the rhythms you live with each month.

[PAUSE 8 SECONDS]

Check in with your body today. Are you full of energy, or low? Calm, or on edge? Sore anywhere?

[PAUSE 12 SECONDS]

Whatever you notice, it's allowed. You don't have to be the same every day of the month.

[PAUSE 8 SECONDS]

Ask yourself: what does my body need today? More rest, more movement, more water, more kindness?

[PAUSE 10 SECONDS]

Lord, thank You for knitting me together. Help me listen to my body, care for it well, and speak to it kindly today. Amen.

[PAUSE 5 SECONDS]

Do one kind thing for your body today.
"""),

    k("menopause_still_bearing_fruit", "Still Bearing Fruit", "Purpose and hope for midlife, with Psalm 92",
        SanctuaryMoment.MENOPAUSE, Soundscape.STREAM, SceneKind.DUSK, BreathPattern.PACED, """
This season can make you feel like your best years are behind you. God says otherwise.

[PAUSE 3 SECONDS]

Breathe slowly and evenly, in for five, and out for five.

[BREATHE PACED 5]

Psalm ninety-two says the righteous will still produce fruit in old age. They will be full of sap and green.

[PAUSE 8 SECONDS]

Full of sap and green. Still alive, still growing, still giving.

[PAUSE 8 SECONDS]

Think of the fruit your life is bearing right now. Wisdom you share. People you encourage. Faith you've kept through hard seasons.

[PAUSE 12 SECONDS]

And think of something new you'd like to grow in this season.

[PAUSE 12 SECONDS]

Lord, my body is changing, but You aren't done with me. Keep me growing and fruitful. Use this season for Your good purposes. Amen.

[PAUSE 5 SECONDS]

Breathe slowly again, in for five, and out for five.

[BREATHE PACED 3]
""", premium = true),

    k("strength_be_courageous", "Be Strong and Courageous", "Courage from Joshua 1 for a new step",
        SanctuaryMoment.STRENGTH, Soundscape.SANCTUARY, SceneKind.MOUNTAIN, BreathPattern.BOX, """
Maybe you're facing something new and big. Let's listen to what God told Joshua.

[PAUSE 3 SECONDS]

Plant your feet. Breathe in a box, in for four, hold, out for four, hold.

[BREATHE BOX 4]

Moses had died, and Joshua had to lead a whole nation into a new land. God said to him, "Haven't I commanded you? Be strong and courageous. Don't be afraid. Don't be dismayed."

[PAUSE 8 SECONDS]

And the reason God gave was simple: He would be with Joshua wherever he went.

[PAUSE 8 SECONDS]

Courage isn't the absence of fear. It's moving forward because someone stronger is with you.

[PAUSE 8 SECONDS]

What's your new land? The step you're nervous to take?

[PAUSE 10 SECONDS]

Picture yourself taking it, with God beside you.

[PAUSE 10 SECONDS]

Lord, I'm stepping into something new. Make me strong and courageous. Go with me wherever I go. Amen.

[PAUSE 5 SECONDS]

One more strong breath. Go.
""", premium = true),

    k("relationships_two_are_better", "Two Are Better Than One", "Gratitude and prayer for the people who hold you up",
        SanctuaryMoment.RELATIONSHIPS, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Let's give thanks for the people God has put in your life.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 4]

Ecclesiastes says, "Two are better than one, because they have a good reward for their labor. For if they fall, the one will lift up his fellow."

[PAUSE 8 SECONDS]

Think of someone who has lifted you up when you fell. A friend, a spouse, a parent, a mentor.

[PAUSE 12 SECONDS]

Thank God for them by name.

[PAUSE 10 SECONDS]

Now think of someone who might need lifting up right now. Someone who's struggling, or lonely.

[PAUSE 12 SECONDS]

Lord, thank You for the people who have carried me. Bless them today. And show me who needs me to be that friend for them. Amen.

[PAUSE 5 SECONDS]

Send that person a message today. It might mean more than you know.
"""),
)

internal val MORE2_WELLNESS_SESSIONS: List<SanctuaryJourney> = listOf(
    k("w_morning_fresh_start", "A Fresh Start", "Leave yesterday behind and begin again",
        SanctuaryMoment.MORNING, Soundscape.STREAM, SceneKind.DAWN, BreathPattern.CALM, """
Good morning. Whatever yesterday held, this is a new day.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 4]

Are you still holding something from yesterday? A mistake, a hurt, a worry?

[PAUSE 10 SECONDS]

Picture leaving it outside the door of today. It can wait there.

[PAUSE 8 SECONDS]

Now think of one thing you're grateful for this morning. Your breath. Your bed. Someone who cares about you.

[PAUSE 10 SECONDS]

And one thing you're looking forward to, however small. A coffee. A walk. A conversation.

[PAUSE 10 SECONDS]

Say to yourself, "Today is new, and so am I."

[PAUSE 6 SECONDS]

When you're ready, get up slowly and step into today.
"""),

    k("w_midday_still_water", "Still Water", "A visualization rest for the middle of the day",
        SanctuaryMoment.MIDDAY, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Let's take a few minutes in the middle of your day to rest your mind.

[PAUSE 3 SECONDS]

Let your shoulders fall. Breathe in to four, and out to six.

[BREATHE CALM 4]

Picture a quiet field of soft green grass. Nobody needs anything from you here.

[PAUSE 10 SECONDS]

At the edge of the field there's a pond, perfectly still, reflecting the sky.

[PAUSE 10 SECONDS]

Sit beside it in your mind. Watch a single leaf drift slowly across the water.

[PAUSE 15 SECONDS]

Let your thoughts drift like that leaf. You don't need to chase them.

[PAUSE 12 SECONDS]

Notice how your body feels right now. A little slower. A little softer.

[PAUSE 8 SECONDS]

Take that stillness back with you. One more slow breath.

[BREATHE CALM 2]
"""),

    k("w_post_workout_keep_going", "Keep Going", "A cool-down on persistence and progress",
        SanctuaryMoment.POST_WORKOUT, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Good work. Let your breathing slow down.

[PAUSE 3 SECONDS]

In through your nose to a count of four, and out through your mouth to a count of six.

[BREATHE CALM 5]

Progress isn't about being the fastest or the strongest. It's about not quitting. You showed up today.

[PAUSE 8 SECONDS]

Stretch your legs. Step one foot back, press the heel down, and hold.

[PAUSE 12 SECONDS]

Switch legs.

[PAUSE 12 SECONDS]

Think of one way you're stronger than you were a month ago. Even a small one.

[PAUSE 10 SECONDS]

Now think of the bigger goals you're working toward. Where do you need to keep going?

[PAUSE 10 SECONDS]

Drink some water. Well done.
"""),

    k("w_evening_safe_to_rest", "Safe to Rest", "Let the day go and settle toward sleep",
        SanctuaryMoment.EVENING, Soundscape.NIGHT, SceneKind.NIGHT, BreathPattern.SLEEP, """
Good evening. Let's help your body and mind feel safe enough to rest.

[PAUSE 3 SECONDS]

Settle in. We'll breathe in for four, hold for seven, and breathe out for eight.

[BREATHE SLEEP 3]

Look around the room, or picture it. The door is closed. The bed is soft. You're safe here.

[PAUSE 10 SECONDS]

What would you need to let go of to sleep peacefully tonight?

[PAUSE 12 SECONDS]

Picture writing it on a piece of paper, folding it, and setting it on the table for morning.

[PAUSE 10 SECONDS]

Your work for today is done. Nothing more is needed from you tonight.

[PAUSE 8 SECONDS]

One slow breath in, and a long, easy breath out.

[BREATHE SLEEP 2]

You're safe. You can rest.
"""),

    k("w_anxious_just_today", "Just Today", "For a mind that keeps running into tomorrow",
        SanctuaryMoment.ANXIOUS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.BOX, """
If your thoughts keep racing ahead to what might go wrong, let's gently bring them back to now.

[PAUSE 3 SECONDS]

Let's box-breathe together. Four counts in, four held, four counts out, four held.

[BREATHE BOX 4]

Tomorrow isn't here yet. Most of what we fear never happens, and what does happen, we usually handle better than we expected.

[PAUSE 8 SECONDS]

Which worry about tomorrow do you keep reaching for?

[PAUSE 10 SECONDS]

Set it down. It's not today's job.

[PAUSE 8 SECONDS]

What's the single thing that truly needs doing today?

[PAUSE 10 SECONDS]

That's all you have to carry right now.

[PAUSE 6 SECONDS]

Breathe in a box once more.

[BREATHE BOX 2]
"""),

    k("w_anxious_scared", "When You're Scared", "Ground yourself when fear rises",
        SanctuaryMoment.ANXIOUS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.CALM, """
If you're scared right now, you're not alone. Let's breathe through it together.

[PAUSE 3 SECONDS]

Put one hand on your chest. Breathe in to a count of four, then let it go slowly to a count of six.

[BREATHE CALM 5]

Press your feet into the floor. Feel how solid it is.

[PAUSE 8 SECONDS]

Name what you're afraid of, plainly, in your mind.

[PAUSE 10 SECONDS]

Now name one thing that's true and steady right now. You're breathing. You're here. This moment is passing.

[PAUSE 10 SECONDS]

Fear is a wave. It rises, peaks and falls. Breathe slowly while it falls.

[BREATHE CALM 3]

Say to yourself, "I'm scared, and I'm still okay right now."

[PAUSE 8 SECONDS]

If you're in danger or thinking of hurting yourself, call your local emergency number right now, or reach out to a crisis line where you live.
"""),

    k("w_cycle_listen", "Listen to Your Body", "A body check-in for any day of your cycle",
        SanctuaryMoment.CYCLE, Soundscape.STREAM, SceneKind.FOREST, BreathPattern.CALM, """
Let's take a few minutes to check in with your body.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 4]

Your energy, mood and appetite change across the month. That's normal, not a flaw.

[PAUSE 8 SECONDS]

Check in now. Are you full of energy, or low? Calm, or on edge? Sore anywhere?

[PAUSE 12 SECONDS]

Whatever you notice, it's allowed.

[PAUSE 6 SECONDS]

What would help your body most today? Rest, a walk, water, or simply some kindness?

[PAUSE 10 SECONDS]

Pick one thing, and plan to give it to yourself today.

[PAUSE 8 SECONDS]

One more slow breath.

[BREATHE CALM 2]
"""),

    k("w_menopause_growing", "Still Growing", "Purpose and hope for midlife",
        SanctuaryMoment.MENOPAUSE, Soundscape.STREAM, SceneKind.DUSK, BreathPattern.PACED, """
This season can make you feel like your best years are behind you. They don't have to be.

[PAUSE 3 SECONDS]

Let your breath be slow and even. Five counts in, five counts out.

[BREATHE PACED 5]

Think of what your life is giving right now. Wisdom you share. People you encourage. Strength you've earned through hard seasons.

[PAUSE 12 SECONDS]

And think of something new you'd like to grow in this season. A skill, a habit, a friendship.

[PAUSE 12 SECONDS]

Many people find midlife is when they finally become who they meant to be.

[PAUSE 8 SECONDS]

Once more, slow and even. Five counts in, five counts out.

[BREATHE PACED 3]

You're still growing.
""", premium = true),

    k("w_strength_new_step", "A New Step", "Courage for something new and big",
        SanctuaryMoment.STRENGTH, Soundscape.SANCTUARY, SceneKind.MOUNTAIN, BreathPattern.BOX, """
Maybe you're facing something new and big. Let's find your courage.

[PAUSE 3 SECONDS]

Stand firm on both feet. Box-breathe: in for four, hold, out for four, hold.

[BREATHE BOX 4]

Courage isn't the absence of fear. It's moving forward while you feel it.

[PAUSE 8 SECONDS]

What's the step you're nervous to take?

[PAUSE 10 SECONDS]

Who's in your corner? Picture them cheering you on.

[PAUSE 10 SECONDS]

Now picture yourself taking the step, and the relief afterward.

[PAUSE 10 SECONDS]

Say quietly, "I can be afraid and brave at the same time."

[PAUSE 6 SECONDS]

One more strong breath. Go.
""", premium = true),

    k("w_relationships_grateful", "The People Who Hold You Up", "Gratitude for the people in your life",
        SanctuaryMoment.RELATIONSHIPS, Soundscape.STREAM, SceneKind.MEADOW, BreathPattern.CALM, """
Let's take a few minutes to be grateful for the people in your life.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 4]

Think of someone who has lifted you up when you fell. A friend, a partner, a parent, a mentor.

[PAUSE 12 SECONDS]

Remember what they did, and how it felt.

[PAUSE 10 SECONDS]

Now think of someone who could use some support right now. Someone going through a hard time, or feeling alone.

[PAUSE 12 SECONDS]

What could you do for them today? A message, a call, a small kindness.

[PAUSE 10 SECONDS]

Send that message today. It might mean more than you know.
"""),
)
