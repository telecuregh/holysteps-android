package com.holysteps.app.data

// ════════════════════════════════════════════════════════════════════════════
// Calm Sessions for Wellness mode: original guided audio with no Bible, prayer or
// church wording. They use the same script markup, soundscapes and breathing pacer
// as the Audio Sanctuary (see Sanctuary.kt), and are narrated by the same voice.
// Ids start with "w_" so they can never clash with a Faith session.
// ════════════════════════════════════════════════════════════════════════════

val WELLNESS_SESSIONS: List<SanctuaryJourney> by lazy { BASE_WELLNESS_SESSIONS + MORE_WELLNESS_SESSIONS + MORE2_WELLNESS_SESSIONS + MORE3_WELLNESS_SESSIONS }

private val BASE_WELLNESS_SESSIONS: List<SanctuaryJourney> = listOf(
    SanctuaryJourney(
        id = "w_morning_intention", title = "Set Your Intention",
        subtitle = "Four minutes to start the day on purpose",
        moment = SanctuaryMoment.MORNING, soundscape = Soundscape.STREAM, scene = SceneKind.DAWN,
        breath = BreathPattern.CALM,
        script = """
Good morning. Before the day starts asking things of you, take a few minutes for yourself.

[PAUSE 3 SECONDS]

Sit or stand comfortably. Let your shoulders drop and let your hands rest. There is nothing to do right now except arrive.

[PAUSE 5 SECONDS]

We'll begin with five slow breaths. In through the nose for four, and out for six.

[BREATHE CALM 5]

Good. Now notice how you feel this morning. Not how you think you should feel, just how you actually feel. Tired, hopeful, rushed, flat, curious. Whatever it is, it's allowed.

[PAUSE 8 SECONDS]

Now think about the day ahead. You probably have a list. For a moment, set the list aside and ask a different question: how do I want to show up today?

[PAUSE 6 SECONDS]

Maybe you want to be patient. Maybe focused, or kind, or brave about one hard thing. Pick one word. Just one.

[PAUSE 10 SECONDS]

Say it quietly to yourself. This is your intention for today. It isn't a task you can fail. It's a direction to lean in.

[PAUSE 6 SECONDS]

Picture one moment later today where this word will matter. A conversation, a decision, a walk. See yourself handling it the way you want to.

[PAUSE 10 SECONDS]

Take one more slow breath, in and out.

[BREATHE CALM 2]

You can come back to your word any time today. When you feel pulled in too many directions, one breath and one word is enough to reset.

[PAUSE 4 SECONDS]

Go well. Your steps today count.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_bright_start", title = "Bright Start",
        subtitle = "Wake your body up gently and steadily",
        moment = SanctuaryMoment.MORNING, soundscape = Soundscape.STREAM, scene = SceneKind.DAY,
        breath = BreathPattern.PACED, premium = true,
        script = """
Let's wake your body up, gently and on purpose. This takes about four minutes.

[PAUSE 3 SECONDS]

Stand up if you can. Feet about hip width apart, knees soft. Let your arms hang.

[PAUSE 4 SECONDS]

Start by rolling your shoulders back, slowly. Five circles. Feel the stiffness from the night loosen.

[PAUSE 10 SECONDS]

Now reach both arms overhead, interlace your fingers and stretch tall. Lean gently to the right and breathe. Then back to the centre, and gently to the left.

[PAUSE 12 SECONDS]

Let your arms drop. Roll your neck slowly from one side to the other. No force, just a gentle sweep.

[PAUSE 8 SECONDS]

Now we breathe to bring energy up. In for five, out for five. Smooth and even.

[BREATHE PACED 6]

Shake out your hands and wrists. Shake your legs one at a time. A little silly is fine. It tells your body that it's time to move.

[PAUSE 8 SECONDS]

Last thing. Rise up onto your toes as you breathe in, and lower your heels as you breathe out. Three times, slowly.

[PAUSE 15 SECONDS]

Notice how your body feels now compared with when we started. Warmer, looser, a bit more awake.

[PAUSE 5 SECONDS]

That's your start. Have a bright day.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_midday_reset", title = "Midday Breath Reset",
        subtitle = "Three minutes, four box breaths, a reset for the afternoon",
        moment = SanctuaryMoment.MIDDAY, soundscape = Soundscape.STREAM, scene = SceneKind.DAY,
        breath = BreathPattern.BOX,
        script = """
Welcome to your midday reset: three minutes, wherever you happen to be.

[PAUSE 3 SECONDS]

Set down whatever is in your hands. Let your shoulders sink, and soften the muscles around your eyes and mouth.

[PAUSE 5 SECONDS]

We'll breathe in a square. Breathe in while you count to four, pause for four, breathe out for four, and pause for four more.

[BREATHE BOX 4]

Nicely done. Take a second to compare how your body feels now with how it felt when we started.

[PAUSE 5 SECONDS]

The morning is finished, however it went. The afternoon is still blank. Right now there is only this one quiet moment.

[PAUSE 6 SECONDS]

Choose the single most useful thing you could do in the next hour. Only one.

[PAUSE 8 SECONDS]

If you've been sharp with someone, or you can feel yourself about to be, a single slow breath is enough to start over.

[PAUSE 5 SECONDS]

One last slow breath in, and a long breath out.

[BREATHE BOX 1]

Head back into your day feeling a little steadier than when you arrived.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_desk_stretch", title = "Desk Stretch & Breathe",
        subtitle = "A guided seated stretch for neck, shoulders and back",
        moment = SanctuaryMoment.MIDDAY, soundscape = Soundscape.STREAM, scene = SceneKind.DAY,
        breath = BreathPattern.CALM, premium = true,
        script = """
You've been sitting for a while. Let's give your body a break. Stay in your chair. This takes about five minutes.

[PAUSE 3 SECONDS]

Sit toward the front of your seat with your feet flat on the floor. Lengthen your spine as if a string were lifting the top of your head.

[PAUSE 5 SECONDS]

Start with your neck. Drop your right ear toward your right shoulder and breathe. Let the weight of your head do the work. Hold it for three slow breaths.

[PAUSE 15 SECONDS]

Come back up, and repeat on the left side.

[PAUSE 15 SECONDS]

Now lower your chin to your chest and feel the stretch along the back of your neck.

[PAUSE 10 SECONDS]

Roll your shoulders up, back and down. Five times, slowly, as if you were drawing big circles.

[PAUSE 12 SECONDS]

Now clasp your hands in front of you, round your upper back and push your palms away. Breathe into the space between your shoulder blades.

[PAUSE 10 SECONDS]

Release, then open your arms wide like a hug in reverse. Squeeze your shoulder blades together and lift your chest slightly.

[PAUSE 10 SECONDS]

Place your right hand on the outside of your left knee and gently twist to the left. Keep your hips facing forward. Breathe. Then switch sides.

[PAUSE 20 SECONDS]

Finish with a few slow breaths. In for four, out for six.

[BREATHE CALM 4]

Notice any tension that has let go. Set a reminder to do this again in an hour or two, or better still, stand up and walk for a minute.

[PAUSE 4 SECONDS]

Well done.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_focus_reset", title = "Five-Minute Refocus",
        subtitle = "Clear the clutter and pick one thing to do next",
        moment = SanctuaryMoment.MIDDAY, soundscape = Soundscape.NONE, scene = SceneKind.DAY,
        breath = BreathPattern.BOX,
        script = """
If your mind feels scattered, with too many tabs open, this is for you. Five minutes to clear it.

[PAUSE 3 SECONDS]

Sit comfortably and close your eyes if you like. Let's slow your breathing first.

[BREATHE BOX 4]

Now, imagine you're emptying your head onto a sheet of paper. Everything that's circling. The email you haven't answered. The thing you're worried about. The thing you forgot.

[PAUSE 12 SECONDS]

Don't solve anything. Just let it all land on the page.

[PAUSE 10 SECONDS]

Now look at that page and ask: what's actually urgent? Often it's much less than it feels like.

[PAUSE 8 SECONDS]

Of everything that's left, which one thing would make the rest of today easier if you did it next? Choose one.

[PAUSE 10 SECONDS]

Now picture the first small step of that one thing. The very first action, not the whole task. Open the document. Make the call. Write the first line.

[PAUSE 8 SECONDS]

That's all you need to do. One step, then the next.

[PAUSE 5 SECONDS]

Take a last slow breath in, and as you breathe out, open your eyes and begin.

[BREATHE BOX 1]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_cooldown", title = "Post-Workout Cool-Down",
        subtitle = "Slow your heart rate and notice what you just did",
        moment = SanctuaryMoment.POST_WORKOUT, soundscape = Soundscape.STREAM, scene = SceneKind.MEADOW,
        breath = BreathPattern.CALM,
        script = """
You moved your body today. That deserves a proper finish. Let's bring everything back down gently.

[PAUSE 3 SECONDS]

Stay on your feet for now, or sit if you need to. Place a hand on your chest and feel your heartbeat. It's working hard and it's working for you.

[PAUSE 6 SECONDS]

Let's slow it down together. In through the nose for four, and out through the mouth for six.

[BREATHE CALM 6]

Good. Let your arms hang loose and give your shoulders and hands a little shake.

[PAUSE 5 SECONDS]

If your legs feel tight, stretch the front of one thigh by holding your ankle behind you. Hold for a few breaths, then switch.

[PAUSE 25 SECONDS]

Now take a moment to notice what you just did. You showed up when it would have been easier not to. That counts for more than any number on a screen.

[PAUSE 8 SECONDS]

Think of one thing about that session that went well. A steady pace, one more rep, the fact you started at all.

[PAUSE 8 SECONDS]

Drink some water when you're done. Eat something with protein when you can. Your body is already starting to rebuild.

[PAUSE 4 SECONDS]

Well done. Rest well.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_evening_unwind", title = "Evening Unwind",
        subtitle = "Let the day go before you head to bed",
        moment = SanctuaryMoment.EVENING, soundscape = Soundscape.RAIN, scene = SceneKind.DUSK,
        breath = BreathPattern.CALM,
        script = """
The day is done, or close enough. Let's put it down together.

[PAUSE 4 SECONDS]

Find somewhere comfortable. Let your body get heavy. Let the chair, the sofa or the bed take your weight.

[PAUSE 6 SECONDS]

Begin with a few slow breaths. In for four, and a long, slow breath out.

[BREATHE CALM 6]

Now let your mind run back through the day, quickly, like a film on fast forward. Don't judge any of it. Just watch it go by.

[PAUSE 12 SECONDS]

Some parts were good. Some were not. Some you'd do differently. That's normal. Today is finished, and there is nothing more you can do with it tonight.

[PAUSE 8 SECONDS]

Is there anything you're carrying that can wait until tomorrow? A worry, a task, a conversation. Picture setting it on a table by the door. It will still be there in the morning, and you'll be better placed to handle it.

[PAUSE 12 SECONDS]

Now soften your body from the top down. Your forehead. Your eyes. Your jaw. Your shoulders. Your hands. Let each part go in turn.

[PAUSE 15 SECONDS]

Notice one thing from today you're glad of. It can be small: a cup of tea, a message from someone, a moment of quiet.

[PAUSE 10 SECONDS]

Hold on to that, and let the rest go.

[BREATHE CALM 4]

Sleep well. Tomorrow can start without you tonight.

[PAUSE 10 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_three_good_things", title = "Three Good Things",
        subtitle = "A short practice that trains your mind to notice what's working",
        moment = SanctuaryMoment.EVENING, soundscape = Soundscape.NONE, scene = SceneKind.DUSK,
        script = """
This is a simple practice with a lot of research behind it. Each evening, you notice three things that went well, and why.

[PAUSE 4 SECONDS]

Settle yourself and take a slow breath. You don't need to feel cheerful for this. Even on hard days there is usually something.

[PAUSE 6 SECONDS]

Think of the first good thing from today. It can be tiny. A warm shower, a friendly face, a task that went smoothly.

[PAUSE 10 SECONDS]

Now ask yourself why it happened. Did you do something to make it happen? Did someone do something for you? Spend a moment on that.

[PAUSE 10 SECONDS]

Now the second thing. Something else that went well, or that you were glad of.

[PAUSE 10 SECONDS]

And why it happened.

[PAUSE 8 SECONDS]

Now the third. If you're struggling, think of something your body did for you today. It carried you, it kept you breathing, it healed a little.

[PAUSE 10 SECONDS]

And why it happened.

[PAUSE 8 SECONDS]

Three good things. Your mind has a built-in lean toward what went wrong. Practising this a little each night rebalances it.

[PAUSE 6 SECONDS]

If you like, write them in your journal now. Goodnight.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_sleep_bodyscan", title = "Sleep Body Scan",
        subtitle = "Relax from your toes to your head",
        moment = SanctuaryMoment.SLEEP, soundscape = Soundscape.NIGHT, scene = SceneKind.NIGHT,
        script = """
It's time to let your body go to sleep. You don't have to try. We'll do it slowly, one part at a time.

[PAUSE 5 SECONDS]

Lie on your back, or however you're most comfortable. Let your arms rest at your sides and let your eyes close.

[PAUSE 6 SECONDS]

Take a slow breath in through the nose, and let it go with a sigh.

[PAUSE 8 SECONDS]

Bring your attention to your feet. Notice your toes, the soles, the heels. Let them grow heavy and warm.

[PAUSE 10 SECONDS]

Move up to your calves and your knees. Let your legs sink into the bed.

[PAUSE 10 SECONDS]

Your thighs. Your hips. Let go of any holding there.

[PAUSE 10 SECONDS]

Now your belly. Let it be soft. Let it rise and fall by itself.

[PAUSE 10 SECONDS]

Your chest and your back. Feel the mattress holding you.

[PAUSE 10 SECONDS]

Your hands. Your wrists. Your arms. Your shoulders. Let the shoulders slide away from your ears.

[PAUSE 12 SECONDS]

Your neck. Your jaw, so let your teeth part slightly. Your tongue, resting low in your mouth.

[PAUSE 10 SECONDS]

Your eyes, soft in their sockets. Your forehead, smooth. The whole of your face, relaxed.

[PAUSE 12 SECONDS]

If your mind wanders, that's fine. Just bring it gently back to the sound of my voice or the feeling of your breath.

[PAUSE 15 SECONDS]

Your whole body is heavy now, and warm, and still. There's nowhere to be and nothing to do.

[PAUSE 20 SECONDS]

Let yourself drift. Goodnight.

[PAUSE 30 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_sleep_478", title = "Wind-Down Breathing for Sleep",
        subtitle = "The 4-7-8 pattern to help your body settle",
        moment = SanctuaryMoment.SLEEP, soundscape = Soundscape.RAIN, scene = SceneKind.NIGHT,
        breath = BreathPattern.SLEEP,
        script = """
This is a breathing exercise to help your body shift toward sleep. It's called 4-7-8: in for four, hold for seven, and out for eight.

[PAUSE 4 SECONDS]

Lie down and get comfortable. Rest the tip of your tongue behind your upper front teeth. Let your lips part slightly.

[PAUSE 5 SECONDS]

If the hold feels long, that's okay. Shorten it to whatever's comfortable. The slow, long out-breath is the part that matters most.

[PAUSE 5 SECONDS]

We'll start with four rounds.

[BREATHE SLEEP 4]

Let your breathing go back to normal. Notice how your body feels. Maybe a little heavier. Maybe a little warmer.

[PAUSE 10 SECONDS]

Four more rounds. No rush at all.

[BREATHE SLEEP 4]

Good. Now let go of the counting and simply breathe. Each breath out, let your body sink a little further into the bed.

[PAUSE 20 SECONDS]

If thoughts show up, you can say to yourself, not now, and come back to your breath.

[PAUSE 20 SECONDS]

You've done everything you need to do for today. Goodnight.

[PAUSE 30 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_sleep_story", title = "The Lantern Path",
        subtitle = "A slow sleep story through a quiet wood",
        moment = SanctuaryMoment.SLEEP, soundscape = Soundscape.NIGHT, scene = SceneKind.FOREST,
        premium = true,
        script = """
Settle into your bed and let your eyes close. Take one slow breath in, and let it out with a long sigh. I'm going to tell you a story, and you can fall asleep at any point.

[PAUSE 8 SECONDS]

It's early evening, and you're standing at the edge of a wood. In your hand is a small lantern, and it gives off a warm, steady glow. A narrow path of soft earth leads in between the trees.

[PAUSE 8 SECONDS]

You step onto the path. The ground is springy and quiet underfoot. The air smells of pine and damp leaves, and it's cool but not cold. There's no wind. Every step you take is slow and easy.

[PAUSE 10 SECONDS]

The trees on either side are tall and old. High above, the last of the daylight is fading to a deep blue. Somewhere far off, an owl calls once, and then the wood is quiet again.

[PAUSE 10 SECONDS]

The path bends gently to the left and you follow it. By your lantern light you see small things. A fern curled like a sleeping cat. Moss on a fallen log, as soft as velvet. A spider's web threaded with drops of dew.

[PAUSE 12 SECONDS]

You come to a little wooden bridge over a stream. You stop in the middle and listen. The water moves slowly over the stones, murmuring to itself. You rest your hand on the rail, which is smooth and warm from the day.

[PAUSE 12 SECONDS]

On the other side, the path climbs gently. You aren't in a hurry. With each step your legs feel a little heavier and your breathing a little slower.

[PAUSE 12 SECONDS]

At the top of the rise there's a clearing, and in the middle of it a flat, mossy stone, just the right size to sit on. Above the clearing the sky has opened up, and the first stars are coming out, one at a time.

[PAUSE 12 SECONDS]

You set the lantern down beside you and sit. The stone holds the warmth of the day. You lean back, and the whole sky is there for you, slowly filling with light.

[PAUSE 15 SECONDS]

You are safe here. Nothing is needed from you. The wood is quiet around you and the stars are keeping watch.

[PAUSE 15 SECONDS]

Your eyes are heavy. Your body is heavy. The lantern burns low and steady beside you.

[PAUSE 20 SECONDS]

Sleep now. The wood will be here whenever you want to come back.

[PAUSE 40 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_grounding", title = "5-4-3-2-1 Grounding",
        subtitle = "Use your senses to come back to the present moment",
        moment = SanctuaryMoment.ANXIOUS, soundscape = Soundscape.NONE, scene = SceneKind.MEADOW,
        breath = BreathPattern.CALM,
        script = """
If your thoughts are racing or you feel overwhelmed, this will help. It brings you back to the present by using your five senses. You can do it anywhere.

[PAUSE 4 SECONDS]

First, one slow breath. In for four, and out for six.

[BREATHE CALM 2]

Now look around you. Name five things you can see. Say them out loud or in your head. A lamp. A mug. A crack in the wall. Take your time.

[PAUSE 15 SECONDS]

Next, four things you can touch or feel. The fabric of your clothes. The floor under your feet. The temperature of the air on your skin. Your hands in your lap.

[PAUSE 15 SECONDS]

Now three things you can hear. Maybe traffic, maybe a fridge humming, maybe your own breathing. Listen for the quietest sound you can find.

[PAUSE 12 SECONDS]

Two things you can smell. If nothing comes to mind, imagine something you like. Coffee, fresh bread, the rain on warm pavement.

[PAUSE 10 SECONDS]

And one thing you can taste. Even if it's just the inside of your mouth.

[PAUSE 8 SECONDS]

Good. Notice how you feel compared with a few minutes ago. The worries haven't gone anywhere, but you are more settled, because you're here, not out in the future.

[PAUSE 6 SECONDS]

Take another slow breath, and when you're ready, carry on with your day.

[BREATHE CALM 2]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_anxiety_release", title = "Anxiety Release",
        subtitle = "Slow breathing and a calm view of a busy mind",
        moment = SanctuaryMoment.ANXIOUS, soundscape = Soundscape.OCEAN, scene = SceneKind.OCEAN,
        breath = BreathPattern.CALM,
        script = """
You're feeling anxious. That's a hard feeling, and it makes sense to want it to ease. Let's slow things down together.

[PAUSE 4 SECONDS]

First, know this: anxiety is your body's alarm. It's trying to protect you, but the alarm is louder than the danger right now. We can turn it down.

[PAUSE 6 SECONDS]

Put one hand on your chest and one on your belly. Breathe in slowly through your nose for four.

[BREATHE CALM 6]

Out for six. A longer breath out tells your body there's no emergency.

[PAUSE 6 SECONDS]

Now, name what you're feeling. Say, I'm feeling anxious, and notice where it sits in your body. Chest, stomach, throat, shoulders. Just notice it.

[PAUSE 10 SECONDS]

Feelings rise and fall like waves. They don't last forever. Imagine this one as a wave in the sea. It builds, it crests, and it rolls away.

[PAUSE 10 SECONDS]

You don't have to push it away or fight it. You only have to let it move through.

[PAUSE 12 SECONDS]

Now ask: what is true right now, in this exact moment? Right now, you are breathing. Right now, you are safe enough. Right now, you only have to get through the next minute.

[PAUSE 10 SECONDS]

Breathe in again, slow and deep.

[BREATHE CALM 4]

Whatever worry is on your mind, you don't have to solve it tonight. Pick one small thing you can do next, and let the rest wait.

[PAUSE 8 SECONDS]

You've handled hard moments before and you are handling this one. If the anxiety keeps coming back or begins to take over your life, talking to a doctor or counsellor is a real and sensible step.

[PAUSE 5 SECONDS]

Take one more slow breath. Well done.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_self_compassion", title = "A Kind Word to Yourself",
        subtitle = "Treat yourself the way you'd treat a good friend",
        moment = SanctuaryMoment.ANXIOUS, soundscape = Soundscape.RAIN, scene = SceneKind.RAIN,
        script = """
Many of us talk to ourselves in a way we'd never talk to a friend. This is a few minutes to change that.

[PAUSE 4 SECONDS]

Get comfortable and take a slow breath. Place a hand over your heart if that feels natural. The warmth of your hand can be calming on its own.

[PAUSE 8 SECONDS]

Think of something that's been weighing on you. A mistake, a worry, a day that didn't go well. Don't pick the heaviest thing, just something real.

[PAUSE 10 SECONDS]

Now imagine a close friend came to you with exactly this problem. What would you say to them? Probably something warm. You'd tell them it's understandable, that anyone would struggle, that they're doing their best.

[PAUSE 12 SECONDS]

Say some of those words to yourself now. This is hard. Other people feel this way too. I'm doing the best I can with what I have today.

[PAUSE 12 SECONDS]

Notice that being kind to yourself doesn't mean giving up on standards. People who treat themselves kindly tend to recover faster and try again more readily.

[PAUSE 8 SECONDS]

Now ask: what do I need right now? Rest, a walk, a conversation, a glass of water, a small win? Name it, and promise yourself you'll do one small thing about it today.

[PAUSE 12 SECONDS]

Take a slow breath in, and let it go.

[PAUSE 8 SECONDS]

You deserve the same patience you give everyone else. Be gentle with yourself today.

[PAUSE 6 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_running_empty", title = "When You're Running on Empty",
        subtitle = "A pause for when you've given all you've got",
        moment = SanctuaryMoment.ANXIOUS, soundscape = Soundscape.RAIN, scene = SceneKind.RAIN,
        breath = BreathPattern.CALM,
        script = """
You've been giving and giving, and now there's very little left. That's real, and it's okay to stop for a few minutes.

[PAUSE 5 SECONDS]

Sit down, or lie down if you can. Let the furniture hold your weight. You don't have to hold yourself up right now.

[PAUSE 6 SECONDS]

Let's start with your breathing. Slowly, in for four and out for six.

[BREATHE CALM 5]

Notice how tired you are. Don't try to push through it. Tiredness is information. It's your body saying that it needs something.

[PAUSE 10 SECONDS]

Ask what's draining you most. Work, people, worry, a lack of sleep, too many demands. Name the biggest one.

[PAUSE 10 SECONDS]

Now ask whether any part of it can be put down, shared or postponed. Often there's one thing. A task someone else can take. A yes you can turn into a not yet.

[PAUSE 12 SECONDS]

You can't pour from an empty cup. Rest isn't a reward for finishing everything. It's what lets you keep going at all.

[PAUSE 10 SECONDS]

For the next minute, do nothing. Just breathe, and let the tension slide out of your shoulders on each breath out.

[BREATHE CALM 6]

When you're ready, choose one small thing that will refill you tonight. A hot drink, an early night, a short walk, five minutes of quiet. Then do just that.

[PAUSE 6 SECONDS]

You're doing more than you realise. Rest well.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_cycle_comfort", title = "Comfort for Hard Cycle Days",
        subtitle = "Gentle breathing and relaxation for cramps and low days",
        moment = SanctuaryMoment.CYCLE, soundscape = Soundscape.RAIN, scene = SceneKind.RAIN,
        breath = BreathPattern.CALM,
        script = """
Some days of your cycle are just hard. Cramps, tiredness, low mood, all of it. Let's give your body some comfort.

[PAUSE 4 SECONDS]

Find a position that feels good. Curled on your side with a pillow between your knees, or propped up with something warm on your belly. A heating pad or a hot water bottle can help.

[PAUSE 8 SECONDS]

Start with slow breathing. In through the nose for four and out for six. Let your belly be soft.

[BREATHE CALM 6]

Now notice where you're holding tension. Many of us clench against pain without realising. Your jaw, your shoulders, your hands, your lower back.

[PAUSE 10 SECONDS]

Let those places soften one at a time. Unclench your jaw. Lower your shoulders. Open your hands.

[PAUSE 12 SECONDS]

Now send your breath toward where it hurts. Imagine each in-breath carrying warmth there, and each out-breath loosening it just a little.

[PAUSE 15 SECONDS]

Pain tends to feel sharper when we brace against it. Softening around it, even slightly, can make it easier to bear.

[PAUSE 10 SECONDS]

Remind yourself that this is temporary. Your body is doing something natural and demanding, and it's fine to rest and take it slowly today.

[PAUSE 10 SECONDS]

A few more breaths, nice and slow.

[BREATHE CALM 4]

If your pain is severe, unusual for you or getting worse, please check with a doctor. For now, let yourself rest. Be gentle with yourself.

[PAUSE 8 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_fresh_start", title = "Fresh Start Morning",
        subtitle = "Ride the energy of the first half of your cycle",
        moment = SanctuaryMoment.CYCLE, soundscape = Soundscape.STREAM, scene = SceneKind.DAWN,
        breath = BreathPattern.PACED, premium = true,
        script = """
Many people feel their energy and mood rising after their period ends. If you're feeling that, let's use it well.

[PAUSE 4 SECONDS]

Sit tall and take a few steady breaths. In for five and out for five.

[BREATHE PACED 5]

Notice your energy this morning. It may feel lighter, clearer, more willing to take things on. That's worth paying attention to.

[PAUSE 8 SECONDS]

Think of something you've been putting off that needs fresh energy. A new workout, a difficult conversation, a project you've been avoiding.

[PAUSE 10 SECONDS]

Choose one. Imagine yourself starting it today. What's the very first step?

[PAUSE 10 SECONDS]

This is also a good time to try something new, whether that's a different route for your walk, a new class or a slightly harder workout. Your body tends to recover well in this phase.

[PAUSE 10 SECONDS]

Everyone's cycle is different, so go by how you actually feel, not by a rule. If today feels flat, that's fine too.

[PAUSE 6 SECONDS]

Take a last deep breath, and begin.

[BREATHE PACED 2]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_hot_flash_calm", title = "Hot Flash Calm",
        subtitle = "Cooling, slow breathing for when a flash hits",
        moment = SanctuaryMoment.MENOPAUSE, soundscape = Soundscape.OCEAN, scene = SceneKind.OCEAN,
        breath = BreathPattern.PACED,
        script = """
A hot flash can feel overwhelming, but it passes. Let's help it pass more comfortably.

[PAUSE 3 SECONDS]

If you can, loosen your clothing, move somewhere cooler, or sip some cold water. Then close your eyes.

[PAUSE 6 SECONDS]

We'll breathe slowly and evenly. In for five, and out for five. Slow, paced breathing can ease the intensity of a flash and the stress that goes with it.

[BREATHE PACED 8]

Now imagine a cool, steady breeze across your face and neck. Imagine it spreading slowly down your shoulders and arms. Feel the heat being carried away on each breath out.

[PAUSE 12 SECONDS]

Picture yourself standing in shallow water at the edge of a calm sea. The water laps at your ankles, cool and clear. A gentle wind comes off the water.

[PAUSE 12 SECONDS]

Your body is doing something it knows how to do. It will settle. The heat rises and then it fades. You don't have to fight it.

[PAUSE 10 SECONDS]

A few more slow breaths.

[BREATHE PACED 6]

Notice that the worst of it has eased a little. Keep breathing slowly until you feel more comfortable.

[PAUSE 10 SECONDS]

Well done. You can come back to this any time you need it.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_night_sweats", title = "Night Sweats Sleep Reset",
        subtitle = "Cool down and settle back to sleep",
        moment = SanctuaryMoment.MENOPAUSE, soundscape = Soundscape.RAIN, scene = SceneKind.NIGHT,
        breath = BreathPattern.PACED, premium = true,
        script = """
Waking up hot and damp in the middle of the night is miserable. Let's get you cool and back to sleep.

[PAUSE 4 SECONDS]

First, make yourself comfortable. Throw back the covers, turn the pillow to its cool side, and have a sip of water if there's some nearby. Keep the lights low.

[PAUSE 8 SECONDS]

Now lie back. Let your body be heavy. We'll slow your breathing with five in and five out.

[BREATHE PACED 8]

Imagine a cool, soft breeze moving over your skin. You're lying under a wide night sky, and the air is clean and fresh.

[PAUSE 12 SECONDS]

With each breath out, feel the heat leaving through your skin and the tension leaving your muscles.

[PAUSE 12 SECONDS]

Don't check the clock. The hours don't matter right now. All that matters is that your body is cooling and resting.

[PAUSE 10 SECONDS]

If thoughts come, let them float by, and return to the sound of the rain and the rhythm of your breath.

[BREATHE PACED 6]

You're cooler now. Your breathing is slow and steady. Your body knows how to go back to sleep. Let it.

[PAUSE 20 SECONDS]

Goodnight.

[PAUSE 30 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_loving_kindness", title = "Kind Wishes for People You Love",
        subtitle = "A loving-kindness practice for you and the people around you",
        moment = SanctuaryMoment.RELATIONSHIPS, soundscape = Soundscape.NONE, scene = SceneKind.MEADOW,
        breath = BreathPattern.CALM,
        script = """
This is a practice of sending good wishes, first to yourself and then to others. It's simple, and it tends to leave people feeling warmer and more connected.

[PAUSE 4 SECONDS]

Sit comfortably and take a few slow breaths.

[BREATHE CALM 3]

Begin with yourself. Silently say: May I be well. May I be safe. May I be calm. May I be kind to myself.

[PAUSE 15 SECONDS]

Now bring to mind someone you love easily. A partner, a child, a friend, a pet. Picture their face. Send them the same wishes. May you be well. May you be safe. May you be happy.

[PAUSE 15 SECONDS]

Now think of someone you see often but don't know well. A neighbour, a coworker, someone at the shop. May you be well. May you be safe. May you be happy.

[PAUSE 15 SECONDS]

If you feel ready, think of someone you find difficult. You don't have to like them or excuse anything. Just recognise that they, too, want to be happy and safe. May you be well. May you be at ease.

[PAUSE 15 SECONDS]

Finally, widen it out. All the people in your street, your city, the world. May all of us be well. May all of us be safe.

[PAUSE 15 SECONDS]

Come back to your breath and notice how you feel. If it was hard, that's okay. It gets easier with practice.

[BREATHE CALM 2]

Is there someone you could reach out to today with a message or a call? Even a short one can mean a lot.

[PAUSE 6 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "w_recovery", title = "Rest & Recovery",
        subtitle = "Help your body rebuild after hard training",
        moment = SanctuaryMoment.STRENGTH, soundscape = Soundscape.STREAM, scene = SceneKind.MOUNTAIN,
        breath = BreathPattern.CALM,
        script = """
Strength is built during rest, not during the workout itself. This session helps your body recover, and helps you give yourself permission to rest.

[PAUSE 4 SECONDS]

Lie down or sit back. Let your muscles go loose. Start with some slow breaths.

[BREATHE CALM 5]

Bring to mind the parts of your body that worked hardest recently. Your legs, your back, your arms. Thank them silently for what they did.

[PAUSE 10 SECONDS]

Now imagine each breath in carrying fresh oxygen to those muscles. And each breath out carrying away tiredness and tension.

[PAUSE 15 SECONDS]

Picture the tiny repairs happening in your muscles. Every tired fibre is rebuilding a little stronger than before. You don't have to do anything for this to happen. It only needs time, food, water and sleep.

[PAUSE 12 SECONDS]

If you feel the urge to do more, remind yourself that rest days are part of the plan, not a break from it.

[PAUSE 8 SECONDS]

Think about what your body needs from you today. Water, a proper meal, some gentle stretching, an early night. Choose one thing and commit to it.

[PAUSE 10 SECONDS]

Take a last slow breath, and as you breathe out, let your whole body sink into the surface beneath it.

[BREATHE CALM 3]

You've earned this. Rest well and come back strong.

[PAUSE 6 SECONDS]
""".trimIndent()
    )
)

/** Calm sessions offered in [mode]. Faith mode keeps the Sanctuary library untouched. */
private val WELLNESS_LIBRARY: List<SanctuaryJourney> by lazy { WELLNESS_SESSIONS + SleepLibrary.CALM_ALL }

fun sessionsFor(mode: ContentMode): List<SanctuaryJourney> =
    if (mode.isFaith) SANCTUARY_JOURNEYS else WELLNESS_LIBRARY

/** The Wellness counterpart of a Faith session id, so every feature that names a session keeps working in either mode. */
fun sessionIdFor(faithId: String, mode: ContentMode): String =
    if (mode.isFaith) faithId else SleepLibrary.calmFor(faithId) ?: when (faithId) {
        "post_workout_gratitude" -> "w_cooldown"
        "hot_flash_calm" -> "w_hot_flash_calm"
        "night_sweats_reset" -> "w_night_sweats"
        "cycle_comfort" -> "w_cycle_comfort"
        "follicular_fresh_start" -> "w_fresh_start"
        "anxious_morning_reset" -> "w_anxiety_release"
        "anxiety_anchor" -> "w_grounding"
        "midday_breath_reset", "midday_reset" -> "w_midday_reset"
        "desk_stretch_breathe" -> "w_desk_stretch"
        "bold_morning", "morning_awakening", "new_day_new_mercy" -> "w_morning_intention"
        "evening_surrender", "gratitude_practice", "prayer_of_examen" -> "w_evening_unwind"
        "sleep_peace", "psalm23_sleep", "worry_awake", "bedtime_stretch_psalm4", "cycle_sleep_story" -> "w_sleep_bodyscan"
        "wisdom_season_evening" -> "w_three_good_things"
        "running_on_empty" -> "w_running_empty"
        "forgiveness_healing" -> "w_self_compassion"
        "prayer_for_healing" -> "w_recovery"
        "morning_daily_bread" -> "w_morning_enough_for_today"
        "midday_one_thing" -> "w_midday_single_task"
        "evening_abide" -> "w_evening_rooted"
        "anxious_peace_guard" -> "w_anxious_name_it"
        "strength_wait_renew" -> "w_strength_rest_is_training"
        "relationships_carry_burdens" -> "w_relationships_reach_out"
        "prayer_for_marriage", "prayer_for_children" -> "w_loving_kindness"
        else -> faithId.takeIf { it.startsWith("w_") || it.startsWith("cstory_") || it.startsWith("ckids_") || it.startsWith("cnight_") } ?: "w_midday_reset"
    }
