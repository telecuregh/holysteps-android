package com.holysteps.app.data

// More sleep stories for adults: three from the Bible (Faith mode) and four calm ones (Wellness mode). Same shape as
// the rest of the sleep library (see SleepStories.kt): read by Grace, with pauses that grow toward the end.
// Scripture is retold, with short quotations from the World English Bible (public domain).

private fun bed3(id: String, title: String, subtitle: String, sound: Soundscape, scene: SceneKind, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = SanctuaryMoment.SLEEP,
        script = storyPauses(script.trimIndent()), soundscape = sound, scene = scene, breath = BreathPattern.SLEEP)

internal val MORE3_BIBLE_SLEEP_STORIES: List<SanctuaryJourney> = listOf(
    bed3("story_shepherd_valley", "The Shepherd's Green Valley", "Psalm 23, walked slowly: green pastures, still waters, and a table set for you",
        Soundscape.STREAM, SceneKind.MEADOW, """
Welcome. This is a story for falling asleep. You don't need to stay awake for the end.

[PAUSE 5 SECONDS]

Let your shoulders drop. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breathing slow down on its own.

[PAUSE 8 SECONDS]

Long ago, a shepherd named David wrote a song. It begins, "The Lord is my shepherd. I shall lack nothing." Tonight, we'll walk through that song, slowly.

[PAUSE 10 SECONDS]

Imagine you are one of the sheep. It has been a long day of walking, and now the shepherd leads you over the last hill.

[PAUSE 12 SECONDS]

Below you is a valley, wide and green. The grass is deep and soft. "He makes me lie down in green pastures."

[PAUSE 15 SECONDS]

You fold your legs and lie down. The grass is cool underneath you. There is nothing you need to do.

[PAUSE 15 SECONDS]

Close by, there is water. Not a rushing river, but a quiet pool, smooth as glass. "He leads me beside still waters."

[PAUSE 15 SECONDS]

You drink. The water is cold and clean. "He restores my soul."

[PAUSE 15 SECONDS]

The shepherd is near. You can hear his footsteps in the grass, and the soft tap of his staff. He is counting. Every one is here.

[PAUSE 15 SECONDS]

The song says, "Even though I walk through the valley of the shadow of death, I will fear no evil, for you are with me."

[PAUSE 15 SECONDS]

Shadows are growing long in the valley now. But the shepherd has not gone anywhere. "Your rod and your staff, they comfort me."

[PAUSE 20 SECONDS]

The song goes on. "You prepare a table before me. My cup runs over." Everything you need has already been set out.

[PAUSE 15 SECONDS]

The first stars come out above the hills. The other sheep are settling, one by one, with small, sleepy sounds.

[PAUSE 15 SECONDS]

The shepherd sits down at the gate of the fold. He will stay there all night. Nothing gets past him.

[PAUSE 20 SECONDS]

"Surely goodness and loving kindness shall follow me all the days of my life."

[PAUSE 15 SECONDS]

Goodness behind you. The shepherd beside you. Rest ahead of you.

[PAUSE 20 SECONDS]

"And I will dwell in the Lord's house forever."

[PAUSE 25 SECONDS]

Goodnight.
"""),
    bed3("story_manna_morning", "Manna in the Morning", "A camp asleep in the wilderness, and bread that came with the dew",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Let this story carry you toward sleep. Drift off whenever you like.

[PAUSE 5 SECONDS]

Let your body grow heavy. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let each breath be a little slower than the last.

[PAUSE 8 SECONDS]

Long ago, God's people were traveling through a wide wilderness. Thousands of families, with their tents and their flocks, far from any town.

[PAUSE 10 SECONDS]

They were worried. There were no fields out here. No markets. They did not know what they would eat tomorrow.

[PAUSE 12 SECONDS]

And God told Moses, "Behold, I will rain bread from the sky for you." Enough for each day, on that day.

[PAUSE 15 SECONDS]

That night, the camp grew quiet. Cooking fires burned down to red coals. Mothers sang to their children. One by one, the lamps in the tents went out.

[PAUSE 15 SECONDS]

Above the camp, the desert sky was crowded with stars. The air turned cool. Far off, a night bird called once, and was still.

[PAUSE 15 SECONDS]

While everyone slept, the dew came down. Softly, silently, settling over the sand and the tent ropes and the sleeping camp.

[PAUSE 20 SECONDS]

Nobody saw it fall. Nobody worked for it. It simply came, the way mercy comes, in the night, while you are resting.

[PAUSE 15 SECONDS]

In the gray light before sunrise, the dew lifted. And there on the ground lay something small and white, like frost. Thin flakes, covering the wilderness.

[PAUSE 15 SECONDS]

The people came out of their tents and looked. They asked each other, "What is it?" And Moses said, "It is the bread which the Lord has given you to eat."

[PAUSE 15 SECONDS]

They gathered it in baskets. Some gathered much, and some gathered little. And when they measured it, everyone had exactly enough.

[PAUSE 15 SECONDS]

It tasted like wafers made with honey.

[PAUSE 15 SECONDS]

And the next night, the dew came again. And the next. For forty years, the bread was there every morning.

[PAUSE 20 SECONDS]

You don't have to gather tomorrow's bread tonight. It isn't here yet. It will come with the morning.

[PAUSE 20 SECONDS]

For now, the camp is quiet. The dew is falling. And the One who feeds you is awake.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    bed3("story_nicodemus_night", "A Visitor in the Night", "Nicodemus, a rooftop in Jerusalem, and the sound of the wind",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is a quiet story for the end of the day. Let it go whenever sleep comes.

[PAUSE 5 SECONDS]

Settle into your pillow. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breath come and go, like a slow breeze.

[PAUSE 8 SECONDS]

It is night in the city of Jerusalem. The markets are closed. The narrow streets are empty, and pale in the moonlight.

[PAUSE 10 SECONDS]

A man named Nicodemus walks alone through those streets. He is a teacher, well known and respected. And he has questions he can't ask in the daytime.

[PAUSE 12 SECONDS]

He climbs a stone stairway on the outside of a house, up to the flat roof. And there, in the cool of the night, Jesus is waiting.

[PAUSE 15 SECONDS]

A small oil lamp burns between them. Above them, the whole sky is full of stars. The city sleeps below.

[PAUSE 15 SECONDS]

Nicodemus speaks quietly. "Rabbi, we know that you are a teacher come from God."

[PAUSE 12 SECONDS]

And Jesus tells him something he doesn't expect. That a person can begin again. That a life can be made new, like being born a second time.

[PAUSE 15 SECONDS]

Nicodemus doesn't understand. He is an old man. How can anyone start over?

[PAUSE 15 SECONDS]

Just then, a breeze crosses the rooftop. The little lamp flickers. And Jesus says, "The wind blows where it wants to, and you hear its sound, but don't know where it comes from and where it is going."

[PAUSE 20 SECONDS]

They sit and listen to it. The wind moving over the roofs. Stirring the leaves of a fig tree down in the courtyard.

[PAUSE 15 SECONDS]

You can't see it. You can't hold it. But you can feel it on your face. God's Spirit is like that, Jesus says. Quiet, and free, and already here.

[PAUSE 20 SECONDS]

Then Jesus says the words that people have carried with them ever since. "For God so loved the world, that he gave his only born Son, that whoever believes in him should not perish, but have eternal life."

[PAUSE 20 SECONDS]

Nicodemus is silent for a long time. The lamp burns low. He doesn't have to understand it all tonight.

[PAUSE 15 SECONDS]

He only has to know this much. God so loved. Loved the world. Loved him.

[PAUSE 20 SECONDS]

The breeze comes again, soft and cool. The stars turn slowly overhead.

[PAUSE 15 SECONDS]

And the same love is over you tonight. You don't have to understand it. You can rest in it.

[PAUSE 25 SECONDS]

Goodnight.
"""),
)

internal val MORE3_CALM_SLEEP_STORIES: List<SanctuaryJourney> = listOf(
    bed3("cstory_bakery_dawn", "The Bakery Before Dawn", "Warm ovens, slow hands and a village still asleep",
        Soundscape.NONE, SceneKind.DAWN, """
Welcome. This is a story for falling asleep. Let go whenever you're ready.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breath settle.

[PAUSE 8 SECONDS]

It is very early, long before sunrise. The village is dark and quiet. Only one window has a light in it.

[PAUSE 10 SECONDS]

It's the bakery, on the corner by the square. You push open the door, and warm air wraps around you.

[PAUSE 12 SECONDS]

The baker nods to you and goes back to work. There's no hurry here. Bread can't be rushed.

[PAUSE 15 SECONDS]

You sit on a wooden stool near the big brick oven. Its warmth soaks into your back and shoulders.

[PAUSE 15 SECONDS]

On the long table, the dough is resting under a cloth. It has been rising slowly all night, doing its work with no help from anyone.

[PAUSE 15 SECONDS]

The baker lifts a piece, soft and heavy, and folds it. Turns it. Folds it again. The same slow motion, over and over.

[PAUSE 15 SECONDS]

Flour drifts in the lamplight like very fine snow, and settles on the table.

[PAUSE 15 SECONDS]

One by one, the loaves are shaped and set on a long wooden board. One by one, they slide into the oven.

[PAUSE 20 SECONDS]

The smell begins to fill the room. Warm crust. A little sweetness. It's the smell of every safe morning you've ever known.

[PAUSE 15 SECONDS]

Outside, the sky is still dark. A cat walks along the wall and curls up on the warm step by the door.

[PAUSE 15 SECONDS]

Inside, the oven ticks quietly as it holds its heat. The baker hums something low, with no words.

[PAUSE 15 SECONDS]

The first loaves come out, golden brown. They crackle softly as they cool, a tiny sound, like rain on dry leaves.

[PAUSE 20 SECONDS]

There's nothing you need to make. Nothing you need to finish. The bread is rising on its own.

[PAUSE 15 SECONDS]

The warmth of the oven. The slow folding. The quiet village, still asleep.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    bed3("cstory_desert_camp", "A Camp Under the Desert Sky", "Cool sand, a small fire and more stars than you can count",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Let this story carry you toward sleep.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breathing find its own slow rhythm.

[PAUSE 8 SECONDS]

You've been walking all day across the desert, and now the sun is going down. The heat is leaving the air.

[PAUSE 10 SECONDS]

The dunes turn gold, then rose, then a soft violet. Their long shadows stretch out across the sand.

[PAUSE 12 SECONDS]

Your camp is in a hollow between two dunes, out of the wind. A small tent. A thick rug laid out on the sand. A little fire.

[PAUSE 15 SECONDS]

You lie back on the rug. The sand underneath still holds the warmth of the day, and it rises gently through the wool.

[PAUSE 15 SECONDS]

The fire is small and steady. Now and then a stick shifts, and a few sparks float up and go out.

[PAUSE 15 SECONDS]

Above you, the sky is turning deep blue. The first star appears. Then three more. Then more than you can follow.

[PAUSE 15 SECONDS]

Out here, there are no other lights. The stars come all the way down to the edge of the earth.

[PAUSE 20 SECONDS]

A wide, pale band stretches from one horizon to the other. You let your eyes rest on it, without trying to count anything.

[PAUSE 15 SECONDS]

It is very quiet. So quiet you can hear the sand, a faint whisper, as a breeze moves a few grains along the top of the dune.

[PAUSE 15 SECONDS]

The air is cool now on your face. You pull a heavy blanket up to your chin. Under it, you are warm.

[PAUSE 15 SECONDS]

A star slides across the sky, and is gone. You didn't need to wish for anything.

[PAUSE 20 SECONDS]

The fire has burned down to a few orange coals. They glow, and dim, and glow.

[PAUSE 15 SECONDS]

Warm sand below. A whole sky above. And nothing at all that you need to do.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    bed3("cstory_orchard", "The Orchard in Autumn", "Late light through apple trees and a blanket in the long grass",
        Soundscape.STREAM, SceneKind.MEADOW, """
Welcome. This is a story for the end of the day. Drift off whenever you like.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your shoulders soften.

[PAUSE 8 SECONDS]

It's a late afternoon in autumn. You walk through a wooden gate into an old apple orchard.

[PAUSE 10 SECONDS]

The trees stand in long, quiet rows. Their branches are low and heavy with fruit, red and gold among the leaves.

[PAUSE 12 SECONDS]

The grass is long between the rows. It brushes softly against your legs as you walk.

[PAUSE 15 SECONDS]

The light comes in low and warm, through the leaves. It lays long golden stripes across the ground.

[PAUSE 15 SECONDS]

You find a place under one of the oldest trees. Someone has left a thick blanket there, and you lie down on it.

[PAUSE 15 SECONDS]

The air smells sweet. Ripe apples. Dry leaves. A little wood smoke, from a farmhouse far away.

[PAUSE 15 SECONDS]

Somewhere down the row, an apple lets go of its branch and lands in the grass with a soft thud. Then it's quiet again.

[PAUSE 20 SECONDS]

A few bees are still at work, slow and drowsy in the last of the warmth. Their hum rises and fades.

[PAUSE 15 SECONDS]

At the bottom of the orchard, a small stream runs along the hedge. You can just hear it, steady and unhurried.

[PAUSE 15 SECONDS]

A leaf comes loose above you. It turns in the air, once, twice, and settles on the blanket by your hand.

[PAUSE 15 SECONDS]

The harvest is nearly in. The work of the year is done. The trees are getting ready to rest.

[PAUSE 20 SECONDS]

The sun slips behind the hill. The gold fades to gray, and then to a soft blue.

[PAUSE 15 SECONDS]

You pull the edge of the blanket over you. The grass is a deep, soft bed.

[PAUSE 15 SECONDS]

The stream keeps running. The trees stand quietly over you. Everything has been gathered in.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    bed3("cstory_island_ferry", "The Last Ferry to the Island", "A slow crossing at dusk, a wool blanket and the harbor lights ahead",
        Soundscape.OCEAN, SceneKind.OCEAN, """
Welcome. Let this story rock you gently toward sleep.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breath rise and fall, like a slow tide.

[PAUSE 8 SECONDS]

It's evening, and you're boarding the last ferry of the day. A small boat, with a wide deck and a warm cabin.

[PAUSE 10 SECONDS]

The ropes are cast off. The engine starts, a low, steady hum, and the dock slides slowly away behind you.

[PAUSE 12 SECONDS]

There are only a few other passengers. Nobody is talking. Everyone is on their way home.

[PAUSE 15 SECONDS]

You find a bench on the deck, out of the wind. Someone hands you a wool blanket, and you wrap it around your shoulders.

[PAUSE 15 SECONDS]

The water is calm tonight. The ferry moves through it at an easy pace, rising and settling, rising and settling.

[PAUSE 15 SECONDS]

Behind you, the mainland is a dark line with a few lights. Ahead, the sky is the color of a peach, fading to gray.

[PAUSE 15 SECONDS]

A gull glides alongside for a while, then tilts away toward the shore.

[PAUSE 15 SECONDS]

The wake spreads out behind the boat in two long, pale lines. They widen, and soften, and disappear.

[PAUSE 20 SECONDS]

The hum of the engine comes up through the bench. It's a comfortable sound. You don't have to steer. Someone else knows the way.

[PAUSE 15 SECONDS]

A bell buoy rings somewhere out on the water. Slow. Far apart. Once. And again.

[PAUSE 15 SECONDS]

Now you can see the island. A low, dark shape, and a lighthouse turning its beam across the water.

[PAUSE 15 SECONDS]

Little lights appear along the harbor. Windows. A lamp at the end of the pier. They get closer, slowly.

[PAUSE 20 SECONDS]

The ferry slows. The water laps softly against its sides. You're almost there.

[PAUSE 15 SECONDS]

A short walk up a quiet lane. A door left unlocked for you. A bed with the covers turned down.

[PAUSE 15 SECONDS]

Rising and settling. Rising and settling. The crossing is over, and you are home.

[PAUSE 25 SECONDS]

Goodnight.
"""),
)

// ── More night prayers (Faith) and wind-downs (Wellness) ─────────────────────

internal val MORE3_NIGHT_PRAYERS: List<SanctuaryJourney> = listOf(
    bed3("night_forgiven", "Forgiven Before I Sleep", "Lay down today's mistakes. As far as the east is from the west",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Before you sleep, let's put down the things from today that you wish had gone differently. Get comfortable.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Most of us carry the day's mistakes to bed. The sharp word. The thing we put off. The thing we did and wish we hadn't.

[PAUSE 8 SECONDS]

You don't have to hide any of it. God already knows, and He hasn't moved away from you.

[PAUSE 8 SECONDS]

Let one thing from today come to mind. Just one. You don't need to explain it or defend it.

[PAUSE 12 SECONDS]

Now tell Him, in your own words. "Lord, I got this wrong."

[PAUSE 12 SECONDS]

Here is His promise. "If we confess our sins, he is faithful and righteous to forgive us the sins, and to cleanse us from all unrighteousness."

[PAUSE 10 SECONDS]

Faithful. That means He does it every time. Tonight too.

[PAUSE 8 SECONDS]

And the psalm says how far it goes. "As far as the east is from the west, so far has he removed our transgressions from us."

[PAUSE 10 SECONDS]

East and west never meet. That is how far today's failure is from you now.

[PAUSE 10 SECONDS]

If there is someone you need to make it right with, decide to do it tomorrow. Then leave it there. Tomorrow is soon enough.

[PAUSE 12 SECONDS]

Breathe out slowly, and feel your shoulders drop.

[PAUSE 8 SECONDS]

Lord, thank You that I don't have to earn tonight's sleep. I am forgiven. Let me rest in that until morning. Amen.

[PAUSE 12 SECONDS]

Sleep now. You are clean, and you are loved.
"""),
    bed3("night_tomorrow", "Tomorrow Is in His Hands", "For the night before a hard day. New mercies are already waiting",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. If tomorrow is sitting heavy on you tonight, this prayer is for you. Get comfortable.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Maybe it's a meeting. A test result. A hard talk. A long list. Your mind keeps running ahead to it.

[PAUSE 8 SECONDS]

Jesus spoke to exactly this. "Therefore don't be anxious for tomorrow, for tomorrow will be anxious for itself."

[PAUSE 10 SECONDS]

He wasn't saying tomorrow doesn't matter. He was saying you can't live it tonight. You can only lose sleep over it.

[PAUSE 10 SECONDS]

So name the thing you're dreading. Say it plainly to God.

[PAUSE 12 SECONDS]

Now hear this, written by a man who had seen terrible days. "His mercies don't fail. They are new every morning. Great is your faithfulness."

[PAUSE 10 SECONDS]

New every morning. The help you need for tomorrow will be there tomorrow. It isn't late. It just hasn't been needed yet.

[PAUSE 10 SECONDS]

Picture tomorrow as a room you haven't walked into. God is already in it.

[PAUSE 12 SECONDS]

Open your hands on the bed, palms up. Let tomorrow sit there, and let Him take it.

[PAUSE 12 SECONDS]

Lord, I give You tomorrow. I give You the part I'm afraid of. Meet me there in the morning with fresh mercy. Tonight, let me sleep. Amen.

[PAUSE 12 SECONDS]

There is nothing left to do tonight. Rest.
"""),
    bed3("night_awake", "Awake in the Night Watches", "For when you wake at 2 a.m. and can't get back to sleep",
        Soundscape.NIGHT, SceneKind.NIGHT, """
You're awake, and it's the middle of the night. That's all right. You're not alone in it.

[PAUSE 5 SECONDS]

Don't look at the clock. Stay where you are, and breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

David knew nights like this one. He wrote about them. "When I remember you on my bed, and think about you in the night watches."

[PAUSE 10 SECONDS]

He didn't fight being awake. He turned it into time with God.

[PAUSE 8 SECONDS]

So you don't need to force sleep. Just lie here with the One who is already awake.

[PAUSE 10 SECONDS]

If thoughts are racing, let them pass like cars on a far-off road. You don't have to chase a single one.

[PAUSE 12 SECONDS]

David went on. "For you have been my help. I will rejoice in the shadow of your wings."

[PAUSE 10 SECONDS]

Think of one time God helped you. Any time at all. Hold that memory for a moment.

[PAUSE 14 SECONDS]

The dark doesn't trouble Him. Another psalm says, "The darkness is like light to you."

[PAUSE 10 SECONDS]

He sees you clearly right now. He sees the room, and everyone you're worried about.

[PAUSE 10 SECONDS]

Let your body grow heavy again. Your legs. Your arms. Your eyes.

[PAUSE 12 SECONDS]

Lord, I'm awake, and You're here. Keep what I can't keep. If sleep comes, thank You. If it's slow, stay close. Amen.

[PAUSE 14 SECONDS]

Under His wings. Nothing to solve. Just rest.
"""),
    bed3("night_thankful", "Faithful Every Night", "End the day by counting what God gave you in it",
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Let's end today by saying thank you. Get comfortable, and let the day slow down.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

An old psalm says it is a good thing to give thanks, "to proclaim your loving kindness in the morning, and your faithfulness every night."

[PAUSE 10 SECONDS]

Morning is for trusting what He will do. Night is for noticing what He did.

[PAUSE 8 SECONDS]

So look back over today. Find one small good thing. A meal. A message from someone. A moment of quiet.

[PAUSE 12 SECONDS]

Tell Him thank You for it.

[PAUSE 8 SECONDS]

Now find a person. Someone who was in your day, or on your mind.

[PAUSE 12 SECONDS]

Thank Him for that person, by name.

[PAUSE 8 SECONDS]

Now something harder. One thing today that didn't go well, where He still held you up.

[PAUSE 14 SECONDS]

Thank Him that you got through it, and that you didn't go through it alone.

[PAUSE 10 SECONDS]

One more. Thank Him for this bed, this roof, and this breath.

[PAUSE 10 SECONDS]

Lord, You were faithful today, even in the parts I missed. Thank You. I trust You with the night. Amen.

[PAUSE 12 SECONDS]

A thankful heart rests easily. Goodnight.
"""),
)

internal val MORE3_CALM_WIND_DOWNS: List<SanctuaryJourney> = listOf(
    bed3("cnight_tomorrow_can_wait", "Tomorrow Can Wait", "For the night before a big day: park it until morning",
        Soundscape.RAIN, SceneKind.NIGHT, """
Welcome. If tomorrow is on your mind tonight, let's set it down for a few hours. Get comfortable.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Your mind is trying to help. It's rehearsing tomorrow so you'll be ready. But rehearsing at night only makes you tired.

[PAUSE 8 SECONDS]

Name the thing you're thinking about. Just its name, in a word or two.

[PAUSE 10 SECONDS]

Now ask one question. Is there anything I can do about it right now, from this bed?

[PAUSE 10 SECONDS]

Almost always, the answer is no. And that's good news. It means you're off duty.

[PAUSE 8 SECONDS]

Picture a notepad by the front door. Write tomorrow's thing on it. It will be right there when you leave in the morning.

[PAUSE 12 SECONDS]

You'll handle it better rested than you ever could tired. Sleeping is the most useful thing you can do for tomorrow.

[PAUSE 10 SECONDS]

If the thought comes back, say quietly, "It's on the notepad," and return to your breath.

[PAUSE 12 SECONDS]

Feel the weight of your body on the bed. Your heels. Your hips. Your shoulders. The back of your head.

[PAUSE 12 SECONDS]

Nothing is being asked of you now. The day is over, and the next one hasn't started.

[PAUSE 14 SECONDS]

Let your breath slow down on its own.

[PAUSE 14 SECONDS]

Tomorrow can wait. Goodnight.
"""),
    bed3("cnight_awake", "Awake at 3 a.m.", "For when you wake in the night and can't drift back",
        Soundscape.RAIN, SceneKind.NIGHT, """
You're awake in the middle of the night. That's all right. It happens to nearly everyone.

[PAUSE 5 SECONDS]

Don't check the time. It won't help. Stay where you are, and breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Here is something worth knowing. Lying still with your eyes closed still gives your body a break. You don't have to be asleep for this to count.

[PAUSE 10 SECONDS]

So take the pressure off. You're not trying to sleep. You're just lying here, comfortable, in the dark.

[PAUSE 10 SECONDS]

Things look bigger at this hour than they are. Your mind is tired, and tired minds exaggerate. Whatever it's telling you can be looked at in daylight.

[PAUSE 10 SECONDS]

Let your thoughts pass like cars on a far-off road. You hear them. You don't have to follow them.

[PAUSE 12 SECONDS]

Now notice five places where your body touches the bed. Count them slowly.

[PAUSE 14 SECONDS]

Notice the sound farthest away from you. Then the sound closest to you.

[PAUSE 14 SECONDS]

Unclench your jaw. Let your tongue drop from the roof of your mouth. Let your forehead go smooth.

[PAUSE 12 SECONDS]

Each time you breathe out, let it be a little longer than the breath in.

[PAUSE 14 SECONDS]

Heavier. Slower. Nothing to solve.

[PAUSE 16 SECONDS]

Stay right here. Sleep knows the way back.
"""),
    bed3("cnight_unclench", "Unclenching", "Let go of the places you hold the day: jaw, shoulders, hands",
        Soundscape.RAIN, SceneKind.NIGHT, """
Welcome. Your body has been holding today in a few tight places. Let's find them and let them go. Get comfortable.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Start with your forehead. Lift your eyebrows high. Hold. And let them drop.

[PAUSE 8 SECONDS]

Your jaw. Press your teeth together gently. Hold. Now let your mouth fall slightly open.

[PAUSE 8 SECONDS]

Your shoulders. Pull them up toward your ears. Hold them there. And let them fall.

[PAUSE 10 SECONDS]

Feel the difference. That is how much you were carrying without knowing it.

[PAUSE 8 SECONDS]

Your hands. Make two fists. Squeeze. And open them, fingers soft, resting where they land.

[PAUSE 10 SECONDS]

Your stomach. Pull it in tight. Hold. And let it go completely, so your breath moves it.

[PAUSE 10 SECONDS]

Your legs. Press your knees together and point your toes. Hold. And let them roll outward.

[PAUSE 10 SECONDS]

Now go back over each place, and check that it's still soft. Forehead. Jaw. Shoulders. Hands. Stomach. Legs.

[PAUSE 14 SECONDS]

If any of them tightened again, that's normal. Just let it go once more.

[PAUSE 12 SECONDS]

Your whole body is loose now, and the bed is holding all of it.

[PAUSE 14 SECONDS]

Nothing left to hold. Goodnight.
"""),
    bed3("cnight_slow_walk_home", "The Slow Walk Home", "Picture an easy evening walk that ends at your own door",
        Soundscape.NIGHT, SceneKind.DUSK, """
Welcome. Tonight we'll take a slow walk home in your mind. Get comfortable and close your eyes.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Picture a quiet street at the end of the day. The sun has just gone down, and the sky is a soft, deep blue.

[PAUSE 8 SECONDS]

You're walking home. There's no hurry. Nobody is waiting on you.

[PAUSE 8 SECONDS]

The air is cool, and it smells like cut grass and someone's dinner cooking.

[PAUSE 10 SECONDS]

Streetlights come on one at a time ahead of you. Each one makes a warm circle on the sidewalk.

[PAUSE 10 SECONDS]

You walk through one circle of light, and into the dim. Then the next circle. Then the dim.

[PAUSE 12 SECONDS]

With each one, your steps get a little slower.

[PAUSE 12 SECONDS]

A dog barks once, far away. A screen door closes. Then it's quiet again.

[PAUSE 12 SECONDS]

You turn onto your own street. You know every house. A lamp is on in your window.

[PAUSE 12 SECONDS]

Up the steps. The door opens easily. Inside, it's warm and still.

[PAUSE 12 SECONDS]

You take off your shoes. You turn off the lamp. Your bed is exactly how you like it.

[PAUSE 14 SECONDS]

You lie down, and the walk is over. You're home.

[PAUSE 16 SECONDS]

Goodnight.
"""),
)
