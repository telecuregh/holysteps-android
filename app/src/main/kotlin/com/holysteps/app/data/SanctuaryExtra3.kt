package com.holysteps.app.data

// A third set of sessions: six for the Sanctuary (Faith mode) and six for Calm (Wellness mode), one for each of the
// morning, midday, evening, anxious, strength and relationships moments. Scripture is quoted from the World English
// Bible (public domain). The Wellness scripts share no paragraph with the Faith ones (voice packs are keyed by text).

private fun m(id: String, title: String, subtitle: String, moment: SanctuaryMoment, sound: Soundscape, scene: SceneKind, breath: BreathPattern, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = moment, script = script.trimIndent(),
        soundscape = sound, scene = scene, breath = breath)

internal val MORE3_SANCTUARY_JOURNEYS: List<SanctuaryJourney> = listOf(
    m("morning_daily_bread", "Daily Bread", "Ask for what today needs, and only today, with Matthew 6",
        SanctuaryMoment.MORNING, Soundscape.SANCTUARY, SceneKind.DAWN, BreathPattern.CALM, """
Good morning. Before the day fills up, let's ask for what it needs.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 4]

When Jesus taught His friends to pray, He gave them this line. "Give us today our daily bread."

[PAUSE 8 SECONDS]

Not a month of bread. Not a plan for the year. Bread for today.

[PAUSE 8 SECONDS]

So what does today need? Think of one thing. Strength for a hard task. Patience with someone. Money for a bill. Wisdom for a choice.

[PAUSE 12 SECONDS]

Hold your hands open in your lap, as if you were about to be handed something.

[PAUSE 8 SECONDS]

Father, give me today what today needs. I don't have tomorrow's bread yet, and I don't need it yet. I trust You for this one day. Amen.

[PAUSE 6 SECONDS]

Now go and eat what He gives you, one piece at a time.
"""),

    m("midday_one_thing", "One Thing Is Needed", "Set down the rush for three minutes, with Luke 10",
        SanctuaryMoment.MIDDAY, Soundscape.STREAM, SceneKind.DAY, BreathPattern.CALM, """
Let's stop for a few minutes in the middle of everything you're doing.

[PAUSE 3 SECONDS]

Put down what's in your hands. Breathe in for four, and out for six.

[BREATHE CALM 4]

Jesus was once a guest in the home of two sisters. Martha was rushing around the kitchen. Mary sat down at His feet and listened.

[PAUSE 8 SECONDS]

Martha got upset, and Jesus answered her gently. "Martha, Martha, you are anxious and troubled about many things, but one thing is needed."

[PAUSE 10 SECONDS]

He wasn't scolding her for working. He was inviting her to sit down for a minute, with Him.

[PAUSE 8 SECONDS]

So sit. Picture yourself in that room. The noise from the kitchen fades. He's glad you're here.

[PAUSE 15 SECONDS]

Lord, I've been anxious about many things today. For these few minutes, You're the one thing. Quiet me, and then send me back to my work with a lighter heart. Amen.

[PAUSE 6 SECONDS]

The work will still be there. Carry this quiet back into it.
"""),

    m("evening_abide", "Abide in the Vine", "End the day resting in Him instead of reviewing yourself, with John 15",
        SanctuaryMoment.EVENING, Soundscape.NIGHT, SceneKind.DUSK, BreathPattern.SLEEP, """
The day is nearly over. Let's end it by resting, not by grading ourselves.

[PAUSE 3 SECONDS]

Let your body settle. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Jesus said, "I am the vine. You are the branches. He who remains in me and I in him bears much fruit, for apart from me you can do nothing."

[PAUSE 10 SECONDS]

A branch doesn't strain to make fruit. It stays joined to the vine, and life flows into it.

[PAUSE 8 SECONDS]

Think back over today. Where did you feel close to Him? Thank Him for that.

[PAUSE 12 SECONDS]

Where did you run on your own strength, and wear yourself out? Don't argue with it. Just hand it over.

[PAUSE 12 SECONDS]

Lord, I'm a branch, and You're the vine. Whatever fruit came from today was Yours. Whatever I got wrong, forgive. Keep me joined to You while I sleep. Amen.

[PAUSE 8 SECONDS]

Stay close to Him tonight. That's all a branch has to do.
"""),

    m("anxious_peace_guard", "Peace Standing Guard", "Turn each worry into a request, with Philippians 4",
        SanctuaryMoment.ANXIOUS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.BOX, """
You're anxious right now. That's all right. Let's bring it to God together.

[PAUSE 3 SECONDS]

Breathe in for four, hold for four, out for four, hold for four.

[BREATHE BOX 4]

Paul wrote from a prison cell, "In nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God."

[PAUSE 8 SECONDS]

In everything. So nothing is too small, and nothing is too big.

[PAUSE 6 SECONDS]

Name the first worry, and turn it into a request. Lord, this is what I'm afraid of. Please help.

[PAUSE 12 SECONDS]

Now the next one. Say it plainly, and hand it over.

[PAUSE 12 SECONDS]

Now one thing you can thank Him for. Even a small one.

[PAUSE 10 SECONDS]

And here is the promise. "The peace of God, which surpasses all understanding, will guard your hearts and your thoughts in Christ Jesus."

[PAUSE 8 SECONDS]

Guard. Like a soldier at a door. His peace is standing watch over your mind right now.

[PAUSE 10 SECONDS]

Lord, You've heard every one. I leave them with You. Let Your peace stand guard over me. Amen.
"""),

    m("strength_wait_renew", "Those Who Wait", "New strength for a tired body and heart, with Isaiah 40",
        SanctuaryMoment.STRENGTH, Soundscape.STREAM, SceneKind.MOUNTAIN, BreathPattern.CALM, """
If you're worn out today, this is for you.

[PAUSE 3 SECONDS]

Let your shoulders drop. Breathe in for four, and out for six.

[BREATHE CALM 4]

Isaiah wrote, "Even the youths faint and get weary, and the young men utterly fall. But those who wait for the Lord will renew their strength."

[PAUSE 10 SECONDS]

Even the young and strong run out. Being tired doesn't mean you've failed. It means you're human.

[PAUSE 8 SECONDS]

The promise is for those who wait. Not those who push harder. Those who stop, and look to Him.

[PAUSE 8 SECONDS]

So wait, right now. Nothing to do. Just be still before Him for a few breaths.

[PAUSE 15 SECONDS]

"They will mount up with wings like eagles. They will run, and not be weary. They will walk, and not faint."

[PAUSE 8 SECONDS]

An eagle doesn't flap its way up. It spreads its wings, and the wind lifts it.

[PAUSE 10 SECONDS]

Lord, I've got nothing left. I'm waiting on You. Lift me the way the wind lifts an eagle, and give me strength for the next step. Amen.

[PAUSE 6 SECONDS]

Today, it may be enough to walk and not faint. That counts.
"""),

    m("relationships_carry_burdens", "Carry Each Other", "Pray for someone who's struggling, with Galatians 6",
        SanctuaryMoment.RELATIONSHIPS, Soundscape.SANCTUARY, SceneKind.DUSK, BreathPattern.CALM, """
Let's spend a few minutes on someone else today.

[PAUSE 3 SECONDS]

Breathe in for four, and out for six.

[BREATHE CALM 3]

Paul wrote, "Bear one another's burdens, and so fulfill the law of Christ."

[PAUSE 8 SECONDS]

Think of one person you know who is carrying something heavy right now. Let their face come to mind.

[PAUSE 12 SECONDS]

What are they carrying? Illness. Grief. A child they worry about. Money. Loneliness. Name it before God.

[PAUSE 12 SECONDS]

Now picture yourself walking beside them, and taking one corner of the load.

[PAUSE 10 SECONDS]

Lord, You see my friend, and You know the weight better than I do. Give them strength today. Let them know they aren't alone. And show me one way to help carry it. Amen.

[PAUSE 8 SECONDS]

Before today ends, do one small thing. A message. A call. A meal. Carrying a burden usually starts with showing up.
"""),
)

internal val MORE3_WELLNESS_SESSIONS: List<SanctuaryJourney> = listOf(
    m("w_morning_enough_for_today", "Enough for Today", "Plan for this one day, and leave the rest for later",
        SanctuaryMoment.MORNING, Soundscape.STREAM, SceneKind.DAWN, BreathPattern.CALM, """
Good morning. You don't have to solve your whole life before breakfast.

[PAUSE 3 SECONDS]

Take a slow breath in for four, and let it out for six.

[BREATHE CALM 4]

Your mind may already be running ahead to next week, or next month. Gently bring it back to this one day.

[PAUSE 8 SECONDS]

Ask yourself a simple question. What does today actually need from me?

[PAUSE 10 SECONDS]

Pick the one thing that matters most. Picture yourself doing it, calmly, from start to finish.

[PAUSE 12 SECONDS]

Now think of one thing that can wait until tomorrow. Let yourself set it down.

[PAUSE 10 SECONDS]

Say quietly to yourself, I only have to do today.

[PAUSE 6 SECONDS]

One day is a size you can carry. Go and begin it.
"""),

    m("w_midday_single_task", "Just This One Thing", "Three minutes to stop juggling and do one thing well",
        SanctuaryMoment.MIDDAY, Soundscape.STREAM, SceneKind.DAY, BreathPattern.CALM, """
Pause where you are. You've probably been doing several things at once.

[PAUSE 3 SECONDS]

Set down whatever you're holding. Breathe in for four, and out for six.

[BREATHE CALM 4]

When you switch between tasks all day, your attention gets worn thin. A short stop helps it recover.

[PAUSE 8 SECONDS]

For the next minute, do only one thing. Feel your breath going in and out. That's the whole task.

[PAUSE 15 SECONDS]

If your mind wanders off to your list, that's normal. Notice it, and come back to the breath.

[PAUSE 12 SECONDS]

Now choose the next single thing you'll do when this ends. Only one.

[PAUSE 8 SECONDS]

Close the other tabs in your head. They'll keep.

[PAUSE 6 SECONDS]

Go and do that one thing, all the way through.
"""),

    m("w_evening_rooted", "Rooted for the Night", "Let the day drain away and settle like a tree at dusk",
        SanctuaryMoment.EVENING, Soundscape.NIGHT, SceneKind.FOREST, BreathPattern.SLEEP, """
The day is winding down. You can stop holding it together now.

[PAUSE 3 SECONDS]

Find a comfortable position. Breathe in to a count of four, hold for seven, and let it out for eight.

[BREATHE SLEEP 3]

Picture a tall tree at the edge of a field, as the light fades. All day the wind has moved its branches.

[PAUSE 10 SECONDS]

Now the wind is dropping. The leaves go still, one branch at a time.

[PAUSE 10 SECONDS]

Feel the weight of your body, like the trunk of that tree. Heavy, steady, held up by the ground.

[PAUSE 12 SECONDS]

Think of one thing that went well today. It can be small. Let it sink down like water into roots.

[PAUSE 12 SECONDS]

Think of one thing that was hard. You don't need to fix it tonight. Let it fall like a leaf.

[PAUSE 12 SECONDS]

The tree doesn't do anything at night. It simply stands, and rests, and is ready by morning.

[PAUSE 8 SECONDS]

You can do the same. Goodnight.
"""),

    m("w_anxious_name_it", "Name It, Then Breathe", "Put each worry into a few words and loosen its hold",
        SanctuaryMoment.ANXIOUS, Soundscape.RAIN, SceneKind.RAIN, BreathPattern.BOX, """
Something has you on edge. Let's slow it down together.

[PAUSE 3 SECONDS]

Breathe in for four, hold for four, breathe out for four, and hold again.

[BREATHE BOX 4]

Worry is loudest when it stays vague. Putting it into words makes it smaller.

[PAUSE 6 SECONDS]

Finish this sentence in your mind. Right now, I'm worried that.

[PAUSE 12 SECONDS]

Good. Now ask, is there one small step I can take about that today? If there is, note it. If there isn't, let it rest for now.

[PAUSE 12 SECONDS]

Is there a second worry? Give it a few plain words as well.

[PAUSE 12 SECONDS]

Now notice three things that are fine in this moment. The chair holding you. The air you're breathing. One person who cares about you.

[PAUSE 12 SECONDS]

Your worries have names now, and you're still here, breathing steadily.

[PAUSE 6 SECONDS]

Take one more slow breath, and carry on gently.
"""),

    m("w_strength_rest_is_training", "Rest Is Part of Getting Stronger", "For a tired day: stop pushing and let yourself recover",
        SanctuaryMoment.STRENGTH, Soundscape.STREAM, SceneKind.MOUNTAIN, BreathPattern.CALM, """
If you're running low today, this one is for you.

[PAUSE 3 SECONDS]

Let your jaw and your hands relax. Breathe in for four, and out for six.

[BREATHE CALM 4]

Everybody runs out of energy sometimes, even people who look like they never do. Being tired is not a flaw.

[PAUSE 8 SECONDS]

Muscles don't grow during the workout. They grow afterward, during the rest. The same is true of the rest of you.

[PAUSE 10 SECONDS]

So for the next little while, stop pushing. There's nothing to achieve in this minute.

[PAUSE 15 SECONDS]

Picture a large bird riding the warm air above a hillside. It isn't flapping. It has opened its wings and is letting the air do the lifting.

[PAUSE 12 SECONDS]

Ask yourself, where am I flapping when I could be gliding? What could I do more slowly, or leave for another day?

[PAUSE 12 SECONDS]

Choose one small way to recover today. A walk. An early night. A real lunch.

[PAUSE 6 SECONDS]

Getting through today at a gentle pace still counts as progress.
"""),

    m("w_relationships_reach_out", "Reach Out to One Person", "Think of someone having a hard time, and plan one kind act",
        SanctuaryMoment.RELATIONSHIPS, Soundscape.STREAM, SceneKind.DUSK, BreathPattern.CALM, """
Let's turn your attention toward someone else for a few minutes.

[PAUSE 3 SECONDS]

Take a breath in for four, and a longer one out for six.

[BREATHE CALM 3]

Bring to mind one person in your life who's going through something difficult right now.

[PAUSE 12 SECONDS]

What do you think their days feel like at the moment? Try to imagine it from the inside.

[PAUSE 12 SECONDS]

Silently wish them well. May you have what you need today. May you know you're not on your own.

[PAUSE 10 SECONDS]

Now think of one small, practical thing you could do. Send a short message. Drop off some food. Ask a real question, and listen to the answer.

[PAUSE 12 SECONDS]

It doesn't have to be the perfect thing. Showing up imperfectly is better than waiting.

[PAUSE 6 SECONDS]

Decide when you'll do it. Then go and do it today.
"""),
)
