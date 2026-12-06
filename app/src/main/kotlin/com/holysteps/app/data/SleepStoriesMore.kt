package com.holysteps.app.data

// Kids' bedtime stories, night prayers, and the Wellness-mode sleep library. See SleepStories.kt.

private fun sleepJourney(id: String, title: String, subtitle: String, moment: SanctuaryMoment, sound: Soundscape, scene: SceneKind, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = moment,
        script = storyPauses(script.trimIndent()),
        soundscape = sound, scene = scene, breath = if (moment == SanctuaryMoment.KIDS) BreathPattern.CALM else BreathPattern.SLEEP)

// ── Kids' Bible bedtime stories ───────────────────────────────────────────────

internal val BIBLE_KIDS_STORIES: List<SanctuaryJourney> = listOf(
    sleepJourney("kids_noah_boat", "Noah's Big Boat Goes to Sleep", "All the animals settle down for the night",
        SanctuaryMoment.KIDS, Soundscape.RAIN, SceneKind.RAIN, """
Hello, little one. It's time to snuggle down. Let's take two big, slow breaths together. Breathe in, and breathe out.

[BREATHE CALM 2]

Good job. Now let's go to Noah's big boat.

[PAUSE 4 SECONDS]

Noah built a great big boat, called an ark. It was as long as a whole row of houses, and it had a roof, and windows, and a great big door.

[PAUSE 5 SECONDS]

And then the animals came. Two elephants, stomp, stomp. Two giraffes, with long, long necks. Two lions, two lambs, two little mice, and two sleepy owls. They all walked up the ramp, and into the boat.

[PAUSE 6 SECONDS]

Then the rain began. Pitter, patter, pitter, patter, on the roof of the ark. Can you hear it?

[PAUSE 6 SECONDS]

Inside, the boat was warm and dry. Noah lit little lamps, and the light was soft and golden.

[PAUSE 6 SECONDS]

Noah walked down the long row with his lamp, to say goodnight. "Goodnight, elephants." And the elephants swayed, and closed their big eyes.

[PAUSE 6 SECONDS]

"Goodnight, giraffes." And the giraffes folded their long legs, and laid their heads down on the soft hay.

[PAUSE 6 SECONDS]

"Goodnight, lions." The lions yawned a great big yawn, and curled up like big, sleepy cats.

[PAUSE 6 SECONDS]

"Goodnight, little lambs." The lambs snuggled close together, warm and woolly.

[PAUSE 6 SECONDS]

"Goodnight, little mice." The mice tucked their tiny tails around their tiny noses.

[PAUSE 8 SECONDS]

The boat rocked, gently, gently, side to side, like a cradle. And the rain went pitter, patter, on the roof.

[PAUSE 8 SECONDS]

God was taking care of Noah, and his family, and every single animal. And God is taking care of you, too, all night long.

[PAUSE 10 SECONDS]

Now it's your turn. Goodnight, little one. Close your eyes. Rock, gently, gently, like the big boat on the water.

[PAUSE 12 SECONDS]

Pitter, patter. Pitter, patter. Sleep tight.

[PAUSE 15 SECONDS]

Goodnight.
"""),

    sleepJourney("kids_baby_moses", "Baby Moses in the Little Basket", "A tiny basket, a gentle river and a big sister keeping watch",
        SanctuaryMoment.KIDS, Soundscape.STREAM, SceneKind.STREAM, """
Hello, little one. Let's get cozy. Wiggle your toes, and then let them be still. Now let's breathe in, slowly, and breathe out.

[BREATHE CALM 2]

Lovely. Let's go down to the river.

[PAUSE 4 SECONDS]

Once upon a time, there was a little baby boy. His mommy loved him very, very much, and she wanted to keep him safe.

[PAUSE 6 SECONDS]

So she made him a little basket out of tall river reeds. She wove it carefully, round and round, and she made it snug, so no water could get in.

[PAUSE 6 SECONDS]

She wrapped the baby in a soft blanket, and laid him in the basket. She kissed his little head. And she set the basket in the tall green grass, right at the edge of the river.

[PAUSE 8 SECONDS]

The basket floated, ever so gently. The water went swish, swish, against the sides. The reeds whispered in the breeze.

[PAUSE 8 SECONDS]

And the baby's big sister, Miriam, hid nearby, watching. She didn't take her eyes off him, not even for a minute.

[PAUSE 8 SECONDS]

Dragonflies zipped over the water. A little frog said ribbit, ribbit. The sun was warm, and the baby slept, rocking softly in his basket.

[PAUSE 8 SECONDS]

Then a kind princess came down to the river. She saw the little basket, and she peeked inside. "Oh," she said softly. "What a beautiful baby."

[PAUSE 8 SECONDS]

She picked him up and held him close. And she named him Moses. And Miriam ran to get their mommy, so she could take care of him.

[PAUSE 8 SECONDS]

God was watching over baby Moses the whole time, every single minute. And God is watching over you, too.

[PAUSE 10 SECONDS]

You're snug in your bed, like Moses in his little basket. Warm, and safe, and loved.

[PAUSE 10 SECONDS]

Listen to the river. Swish, swish. Close your eyes, and let it rock you to sleep.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),

    sleepJourney("kids_david_sheep", "David Tucks In His Sheep", "A shepherd boy says goodnight to his flock",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. It's nearly time to sleep. Let's take a big breath in, like smelling a flower, and blow it out slowly, like a candle.

[BREATHE CALM 2]

Good. Let's go to the hills, where a boy named David took care of his sheep.

[PAUSE 4 SECONDS]

David was a shepherd. That means he took care of sheep. Lots and lots of fluffy, woolly sheep.

[PAUSE 6 SECONDS]

All day long, he walked with them to find the yummiest green grass and the coolest water to drink.

[PAUSE 6 SECONDS]

When the sun went down and the sky turned pink and orange, David said, "Come on, sheep. Time for bed."

[PAUSE 6 SECONDS]

He counted them as they walked into the sheep pen. One sheep. Two sheep. Three sheep. Four sheep. Five sheep. Let's count slowly together. Six. Seven. Eight. Nine. Ten.

[PAUSE 8 SECONDS]

Uh oh. One little lamb was missing! David went looking. He looked behind the rocks. He looked under the bushes. And there was the little lamb, stuck in a prickly bush, saying baa.

[PAUSE 8 SECONDS]

David picked up the little lamb, very gently, and carried it home on his shoulders. "There you go," he said. "You're safe now."

[PAUSE 8 SECONDS]

Then David sat by the gate and played soft music on his harp. Plink, plink, plink. The sheep closed their eyes, one by one.

[PAUSE 8 SECONDS]

The stars came out, twinkle, twinkle. David looked up and said, "Thank you, God, for taking care of me, just like I take care of my sheep."

[PAUSE 10 SECONDS]

God takes care of you like that too. He knows your name. And if you ever feel lost, He'll come and find you.

[PAUSE 10 SECONDS]

Now the sheep are sleeping. The stars are twinkling. And it's time for you to sleep, too.

[PAUSE 12 SECONDS]

Snuggle in, little lamb. Goodnight.

[PAUSE 15 SECONDS]

Goodnight.
"""),

    sleepJourney("kids_jesus_children", "Jesus Loves the Little Children", "The day Jesus said, let the children come to me",
        SanctuaryMoment.KIDS, Soundscape.SANCTUARY, SceneKind.MEADOW, """
Hello, little one. Let's get all comfy. Put your head on your pillow, and breathe in, and breathe out.

[BREATHE CALM 2]

Now let me tell you about a very special day.

[PAUSE 4 SECONDS]

One sunny afternoon, Jesus was sitting under a big shady tree, talking with grown-ups about God.

[PAUSE 6 SECONDS]

Some mommies and daddies wanted their children to meet Jesus. So they brought them along. Little boys and little girls, and even tiny babies in their arms.

[PAUSE 6 SECONDS]

But some of Jesus' friends said, "Shh! Not now. Jesus is too busy for children."

[PAUSE 6 SECONDS]

But Jesus said, "No, no! Let the little children come to me. Don't stop them."

[PAUSE 8 SECONDS]

So the children ran to Jesus. He smiled a great big smile. He picked them up, and gave them hugs, and put His hands on their heads and blessed them.

[PAUSE 8 SECONDS]

He laughed with them. He listened to them. He told them how much God loved them.

[PAUSE 8 SECONDS]

Jesus is never too busy for you. Not in the morning, not in the afternoon, and not now, at bedtime.

[PAUSE 8 SECONDS]

You can tell Him anything. Something happy from today. Something that made you sad. He wants to hear it all.

[PAUSE 10 SECONDS]

Let's say a little prayer together. Thank you, Jesus, for loving me. Please watch over me tonight, and everyone I love. Amen.

[PAUSE 10 SECONDS]

Now close your eyes. Imagine Jesus smiling at you, just like He smiled at those children.

[PAUSE 12 SECONDS]

You are loved so, so much. Sleep tight.

[PAUSE 15 SECONDS]

Goodnight.
"""),

    sleepJourney("kids_lost_sheep", "The Little Lost Sheep", "A shepherd who looks and looks until he finds the one",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.MEADOW, """
Hello, little one. Let's wiggle into bed and get cozy. Breathe in slowly, and breathe out slowly.

[BREATHE CALM 2]

Jesus once told a story about a sheep. Let's hear it.

[PAUSE 4 SECONDS]

There was once a shepherd who had one hundred sheep. That's a lot of sheep! Big ones, little ones, fluffy ones, and one very small lamb with a little black spot on its nose.

[PAUSE 6 SECONDS]

Every night, the shepherd counted them. Ninety-seven, ninety-eight, ninety-nine.

[PAUSE 6 SECONDS]

Ninety-nine? Oh no. One was missing. It was the little lamb with the black spot on its nose.

[PAUSE 6 SECONDS]

The shepherd didn't say, "Oh well, I still have lots of sheep." No! He said, "I have to find my little lamb."

[PAUSE 6 SECONDS]

So he took his lantern, and he went out into the dark. Over the hills. Through the long grass. Across the bubbly stream.

[PAUSE 8 SECONDS]

"Little lamb!" he called. "Where are you?"

[PAUSE 6 SECONDS]

And then, very softly, he heard it. Baa. Baa.

[PAUSE 6 SECONDS]

There was the little lamb, all alone and a bit scared, next to a big rock.

[PAUSE 6 SECONDS]

The shepherd scooped it up and held it close. "I found you!" he said. He was so happy. He carried it all the way home on his shoulders.

[PAUSE 8 SECONDS]

Jesus said God is just like that shepherd. He loves every single one of us. If one is missing, He goes looking, until He finds them.

[PAUSE 10 SECONDS]

That means you are precious to God. You are never too small, and never forgotten.

[PAUSE 10 SECONDS]

The little lamb is home now, warm and sleepy with all the others. And you are home too, safe in your bed.

[PAUSE 12 SECONDS]

Close your eyes, little lamb. Goodnight.

[PAUSE 15 SECONDS]

Goodnight.
""")
)

// ── Night prayers ─────────────────────────────────────────────────────────────

internal val NIGHT_PRAYERS: List<SanctuaryJourney> = listOf(
    sleepJourney("night_psalm4", "In Peace I Will Lie Down", "A night prayer with Psalm 4:8",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Let's end the day with God. Lie down comfortably, and let your whole body rest.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There's a short verse that people have prayed at bedtime for three thousand years. It comes from Psalm four. "In peace I will both lay myself down and sleep, for you alone make me live in safety."

[PAUSE 10 SECONDS]

Let's pray it slowly, one part at a time.

[PAUSE 4 SECONDS]

In peace. Not in worry, or in rushing, or in replaying the day. In peace. Breathe that in.

[PAUSE 12 SECONDS]

I will lie down. You're lying down now. You've stopped. You don't need to carry anything else tonight.

[PAUSE 12 SECONDS]

And sleep. Sleep is a gift. It's God's way of saying, I've got this. You can let go now.

[PAUSE 12 SECONDS]

For you alone. Not my locks, not my plans, not my phone. You alone, Lord.

[PAUSE 12 SECONDS]

Make me live in safety. You are watching over this room, this home, and the people I love.

[PAUSE 15 SECONDS]

Lord, I give You the people on my heart tonight. Name them quietly, one by one, and leave each one in His hands.

[PAUSE 20 SECONDS]

I give You what I didn't finish today. It can wait for the morning, and so can I.

[PAUSE 15 SECONDS]

I give You my body, tired as it is. Restore it while I sleep.

[PAUSE 15 SECONDS]

Let's pray the verse once more, slowly. In peace I will both lay myself down and sleep, for you alone make me live in safety.

[PAUSE 20 SECONDS]

In peace. I will lie down. And sleep.

[PAUSE 25 SECONDS]

Amen. Goodnight.
"""),

    sleepJourney("night_let_go_worry", "Letting Go of Worry", "Handing God what keeps you awake",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.RAIN, """
Welcome. If your mind is busy tonight, you're in the right place. Let's hand some of it over.

[PAUSE 5 SECONDS]

Let your body lie heavy. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

The Bible says, "Cast all your worries on Him, because He cares for you." Cast. Like throwing a heavy bag off your shoulders.

[PAUSE 10 SECONDS]

What's on your mind right now? Don't push it away. Just notice it. Maybe it's a person. Maybe money, or work, or your health, or tomorrow.

[PAUSE 12 SECONDS]

Now imagine holding that worry in your hands, like a stone. Feel how heavy it is.

[PAUSE 10 SECONDS]

And now, slowly, open your hands. Give it to God. Say, in your heart, "Lord, this is Yours tonight."

[PAUSE 15 SECONDS]

If another worry comes, that's alright. Do the same thing. Notice it, hold it, and give it to Him. He has big hands.

[PAUSE 20 SECONDS]

Jesus said, "Don't worry about tomorrow, for tomorrow will worry about itself." Tomorrow will come with its own grace, and you'll meet it when it comes. But not tonight.

[PAUSE 15 SECONDS]

Tonight, all you need to do is breathe, and rest.

[PAUSE 12 SECONDS]

Let's breathe out the worry. Breathe in, slowly. And as you breathe out, let your shoulders drop, and let it go.

[PAUSE 12 SECONDS]

Breathe in God's peace. Breathe out the weight.

[PAUSE 15 SECONDS]

Lord, You never sleep. You keep watch all night. So I don't have to. I trust You with everything I've handed You.

[PAUSE 20 SECONDS]

Listen to the rain. Each drop falling, and letting go. Letting go. Letting go.

[PAUSE 25 SECONDS]

Amen. Sleep well.
"""),

    sleepJourney("night_review", "Looking Back on Today", "A gentle review of the day: thanks, sorry and rest",
        SanctuaryMoment.SLEEP, Soundscape.SANCTUARY, SceneKind.DUSK, """
Welcome. Before you sleep, let's walk back through today with God, gently, without judging yourself.

[PAUSE 5 SECONDS]

Settle in. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Lord, You were with me all day, even when I didn't notice. Show me where You were.

[PAUSE 10 SECONDS]

Think back to the morning. How did today begin? Just let a picture come.

[PAUSE 12 SECONDS]

Now, what was one good thing today? It doesn't have to be big. A kind word. A meal. A moment of sunlight. Hold it for a moment, and say thank you.

[PAUSE 15 SECONDS]

Was there a moment when you felt close to God, or felt loved? Thank Him for that too.

[PAUSE 15 SECONDS]

Now, gently, was there a moment you wish had gone differently? Something you said, or didn't say. Something you did, or didn't do.

[PAUSE 12 SECONDS]

You don't need to hide it, or beat yourself up. Just bring it to Him. Lord, I'm sorry for this. Thank You for Your forgiveness.

[PAUSE 15 SECONDS]

The Bible says His mercies are new every morning. Tomorrow is a fresh start. You don't have to carry today's mistakes into tomorrow.

[PAUSE 12 SECONDS]

Is there anyone you need to forgive tonight? You can begin, just by asking God to help you.

[PAUSE 15 SECONDS]

Now, think of tomorrow. Is there one thing you'd like God's help with? Ask Him, simply.

[PAUSE 15 SECONDS]

And now, let the whole day go. The good, the hard, the unfinished. It's in God's hands.

[PAUSE 15 SECONDS]

Thank You, Lord, for this day. Thank You for this night. Watch over me while I sleep.

[PAUSE 25 SECONDS]

Amen. Goodnight.
""")
)

// ── Wellness mode: calm sleep stories ─────────────────────────────────────────

internal val CALM_SLEEP_STORIES: List<SanctuaryJourney> = listOf(
    sleepJourney("cstory_lighthouse", "The Lighthouse Keeper's Night", "A small island, a turning light and the sea at peace",
        SanctuaryMoment.SLEEP, Soundscape.OCEAN, SceneKind.OCEAN, """
Welcome. This is a story for falling asleep. You don't need to follow every word. Wherever you drift off is the right place.

[PAUSE 5 SECONDS]

Let your head sink into the pillow. Let your shoulders soften. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breathing find its own slow rhythm, like waves arriving on a shore.

[PAUSE 8 SECONDS]

On a small island, far from the mainland, there stands an old white lighthouse. And in the cottage at its foot lives the lighthouse keeper, an old woman named Maren.

[PAUSE 8 SECONDS]

Every evening, just before sunset, she climbs the spiral stairs to the top. One hundred and twelve steps. She knows each one by heart, and she climbs them slowly, one hand on the cool iron rail.

[PAUSE 10 SECONDS]

At the top, the glass room is warm with the last of the sun. She polishes the great lens with a soft cloth, round and round, until it gleams.

[PAUSE 10 SECONDS]

Then, as the sun touches the sea, she lights the lamp. The great lens begins to turn, slowly, and a long beam of golden light sweeps out across the water. Around, and around, and around.

[PAUSE 12 SECONDS]

Out on the darkening sea, a fishing boat sees the light and turns for home. A sailor on a far ship sees it and knows exactly where she is. The light doesn't hurry. It simply turns, and keeps turning, all night long.

[PAUSE 12 SECONDS]

Maren sits in her old chair by the window with a cup of warm tea between her hands. Below her, the waves roll in against the rocks, and pull back, and roll in again.

[PAUSE 12 SECONDS]

The sky is turning deep blue. One star appears above the horizon, then another, then a whole scattering of them, faint and silver.

[PAUSE 12 SECONDS]

She writes in her logbook, in small, neat letters. Wind, light, from the west. Sea, calm. Two boats passed. All well.

[PAUSE 15 SECONDS]

All well. She likes writing those words. Some nights the wind howls and the waves crash and she doesn't sleep at all. But tonight, the sea is gentle, and all is well.

[PAUSE 15 SECONDS]

Down the stairs she goes, one hundred and twelve steps, slowly, to her little cottage. A fire glows low in the stove. The kettle is quiet. Her cat is curled on the windowsill, purring.

[PAUSE 15 SECONDS]

She lies down in her narrow bed, under a thick wool blanket. Through the small window she can see the beam of the lighthouse passing over the sea. Around, and around, and around.

[PAUSE 18 SECONDS]

She doesn't need to watch it. The light keeps turning on its own. The night is being kept.

[PAUSE 18 SECONDS]

You can rest like that too. You don't need to keep watch tonight. Whatever needs doing will still be there in the morning, and you'll be rested enough to meet it.

[PAUSE 18 SECONDS]

The waves roll in, and pull back. Roll in, and pull back.

[PAUSE 20 SECONDS]

The light sweeps gently across the dark water, over and over, steady and kind.

[PAUSE 22 SECONDS]

All is well. Sleep now.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    sleepJourney("cstory_cabin_snow", "A Cabin in the Snow", "Snow falling outside, a fire inside and nowhere else to be",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight, let's go somewhere warm and quiet, while the snow falls outside. Let yourself settle in.

[PAUSE 5 SECONDS]

Let your body grow heavy. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breathing be slow and easy.

[PAUSE 8 SECONDS]

Imagine a small wooden cabin in the mountains, at the edge of a pine forest. It's late afternoon in winter, and the snow has been falling softly all day.

[PAUSE 10 SECONDS]

You've just come in from a walk through the woods. Your cheeks are cold and pink. You stamp the snow off your boots at the door, and step inside.

[PAUSE 10 SECONDS]

The cabin smells of pine and wood smoke. A fire is burning in the old stone fireplace, crackling softly, throwing warm, dancing light across the room.

[PAUSE 12 SECONDS]

You hang your coat on a hook. You pull off your boots and set them by the fire to dry. You slip on a pair of thick wool socks, and your feet begin to warm.

[PAUSE 12 SECONDS]

There's a deep armchair by the window, with a soft blanket folded over the arm. You sit down and pull the blanket over your knees.

[PAUSE 12 SECONDS]

Outside, the snow keeps falling. Big, slow flakes, drifting down past the window in the fading light. The pine trees are wearing white coats now. The path you walked is already disappearing under fresh snow.

[PAUSE 15 SECONDS]

There's nowhere you need to go. No one is expecting you. The road down the mountain is covered, and that's alright. Tonight, the whole world has slowed down.

[PAUSE 15 SECONDS]

You hold a warm mug of cocoa in both hands. You feel the heat through the clay. You take a slow sip. Sweet, and warm, and comforting.

[PAUSE 15 SECONDS]

The fire settles with a soft pop and a small shower of sparks. The logs glow orange and red.

[PAUSE 15 SECONDS]

The light outside fades from gray to deep blue. The snow seems to glow softly in the dark. Everything is muffled and hushed. No traffic, no voices. Just the fire, and your breathing.

[PAUSE 18 SECONDS]

Your eyes are getting heavy. You set the mug down on the little table. You pull the blanket up to your chin.

[PAUSE 18 SECONDS]

Outside, the snow keeps falling, covering everything in soft, quiet white.

[PAUSE 20 SECONDS]

The fire glows. The cabin is warm. You are exactly where you need to be.

[PAUSE 22 SECONDS]

Let the snow fall. Let the fire glow. Sleep now.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    sleepJourney("cstory_night_train", "The Night Train", "A sleeper car, rain on the window and mountains passing in the dark",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.RAIN, """
Welcome. Tonight we're taking a journey, the kind where you don't have to do anything at all. Someone else is driving. You can simply rest.

[PAUSE 5 SECONDS]

Let your body settle. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let the breath slow down now, all on its own.

[PAUSE 8 SECONDS]

It's evening at an old railway station. The platform lamps are glowing, and a long blue train is waiting, with warm light in every window.

[PAUSE 10 SECONDS]

You step aboard with a small bag. A kind attendant shows you to your compartment. It's small and cozy, with wood paneling, a little lamp, and a bed made up with crisp white sheets and a thick blanket.

[PAUSE 12 SECONDS]

A whistle blows somewhere down the platform. The train gives a gentle jolt, and then begins to move. Slowly at first. Then a little faster.

[PAUSE 12 SECONDS]

The station lights slide past the window and fall away behind. The town thins out into fields, and the fields into dark hills.

[PAUSE 12 SECONDS]

It begins to rain. Drops gather on the window and run sideways in little streams, catching the light from your lamp.

[PAUSE 12 SECONDS]

The wheels have found their rhythm now. A steady, gentle clatter, over and over, rocking the carriage softly from side to side.

[PAUSE 15 SECONDS]

You change into something comfortable and climb into the bed. The sheets are cool at first, and then warm. You turn off the lamp.

[PAUSE 15 SECONDS]

In the dark, you can see the shapes of mountains passing outside, black against a deep blue sky. Now and then a village goes by, a few lights in windows, and then it's gone.

[PAUSE 15 SECONDS]

You don't need to know exactly where you are. The train knows the way. All you need to do is lie here, and be carried.

[PAUSE 18 SECONDS]

The rain taps on the glass. The wheels hum along the rails. The carriage sways, gently, gently.

[PAUSE 18 SECONDS]

The train goes into a long tunnel, and the sound grows soft and round, and then it comes out again into the rain and the dark hills.

[PAUSE 20 SECONDS]

Somewhere far ahead, morning is waiting, in a new place, with new light. But that's a long way off. For now, there's only the night, and the rain, and the gentle rocking.

[PAUSE 22 SECONDS]

Let yourself be carried. Sleep now.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    sleepJourney("cstory_lavender", "The Lavender Fields at Dusk", "A slow walk through purple fields as the day cools",
        SanctuaryMoment.SLEEP, Soundscape.STREAM, SceneKind.MEADOW, """
Welcome. Let's take a slow walk through a quiet place at the end of the day. There's no destination. Only the walk, and then rest.

[PAUSE 5 SECONDS]

Let your body soften into the bed. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now breathe easily, in your own time.

[PAUSE 8 SECONDS]

Imagine a narrow dirt path running between long rows of lavender, stretching away across gentle hills. It's early evening in summer, and the heat of the day is just beginning to fade.

[PAUSE 10 SECONDS]

The lavender is in full bloom. Row after row of soft purple, humming with the last of the bees. As you walk, you brush the flowers with your hands, and the air fills with their sweet, calming scent.

[PAUSE 12 SECONDS]

Breathe it in. Lavender, warm earth, and the cooling air.

[PAUSE 12 SECONDS]

Your footsteps are slow and unhurried on the dusty path. There's nowhere you need to be. The day's work is finished.

[PAUSE 12 SECONDS]

The sun is low now, resting on the hills. It turns the sky to apricot and rose, and lays a golden light across the tops of the flowers.

[PAUSE 15 SECONDS]

At the bottom of the field, a small stream runs between the willows. You can hear it before you see it, a soft, steady murmur over the stones.

[PAUSE 15 SECONDS]

You sit down on the grassy bank under a willow tree. Its long branches sway gently in the breeze, brushing the water.

[PAUSE 15 SECONDS]

The bees have gone home. The swallows are making their last loops over the field. Somewhere in a farmhouse across the hill, a window glows yellow.

[PAUSE 15 SECONDS]

The colors fade, slowly, slowly. Rose to violet. Violet to deep blue. The lavender turns gray-blue in the dusk, and the first star appears, low over the hills.

[PAUSE 18 SECONDS]

The air is cool now, and soft. Crickets begin to sing in the grass, one, then many, a gentle, endless chorus.

[PAUSE 18 SECONDS]

You lie back on the grass. It's warm from the day. Above you, the willow leaves move against the darkening sky.

[PAUSE 20 SECONDS]

The stream murmurs on. The crickets sing. The scent of lavender drifts over you in the cool night air.

[PAUSE 22 SECONDS]

There's nothing left to do. Let the evening hold you. Sleep now.

[PAUSE 25 SECONDS]

Goodnight.
""")
)

// ── Wellness mode: kids' bedtime stories ──────────────────────────────────────

internal val CALM_KIDS_STORIES: List<SanctuaryJourney> = listOf(
    sleepJourney("ckids_owl", "Little Owl Says Goodnight", "A sleepy owl says goodnight to the whole forest",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.FOREST, """
Hello, little one. It's time to get cozy. Let's take two slow breaths. Breathe in, and breathe out.

[BREATHE CALM 2]

Lovely. Let's go to the forest, where Little Owl lives.

[PAUSE 4 SECONDS]

High up in a big oak tree, in a round little hole, lived Little Owl. She had soft brown feathers and big round eyes.

[PAUSE 6 SECONDS]

Owls usually stay up late. But tonight, Little Owl was sleepy. So she decided to say goodnight to everyone in the forest.

[PAUSE 6 SECONDS]

She flew, very quietly, down to the pond. "Goodnight, frogs," she said. And the frogs said, "Ribbit," and closed their eyes.

[PAUSE 6 SECONDS]

She flew to the meadow. "Goodnight, bunnies." And the bunnies wiggled their noses, and snuggled into their burrow.

[PAUSE 6 SECONDS]

She flew to the big rock. "Goodnight, fox." And the fox curled her bushy tail around her nose, and went to sleep.

[PAUSE 6 SECONDS]

She flew past the bushes. "Goodnight, hedgehog." And the hedgehog rolled into a little round ball.

[PAUSE 8 SECONDS]

Then Little Owl looked up at the sky. "Goodnight, moon," she said softly. "Goodnight, stars." And the moon glowed, and the stars twinkled.

[PAUSE 8 SECONDS]

Little Owl flew home to her oak tree. She fluffed up her feathers. She tucked her head under her wing.

[PAUSE 8 SECONDS]

The forest was quiet now. The wind whispered in the leaves, shh, shh, shh.

[PAUSE 10 SECONDS]

Now it's your turn. Goodnight, little one. Close your big round eyes, just like Little Owl.

[PAUSE 12 SECONDS]

Shh, shh, shh. Sleep tight.

[PAUSE 15 SECONDS]

Goodnight.
"""),

    sleepJourney("ckids_sea_turtle", "The Sleepy Sea Turtle", "A gentle swim home through the moonlit sea",
        SanctuaryMoment.KIDS, Soundscape.OCEAN, SceneKind.OCEAN, """
Hello, little one. Let's snuggle down. Breathe in, nice and slow, and breathe out, like a gentle wave.

[BREATHE CALM 2]

Good. Let's dive into the sea.

[PAUSE 4 SECONDS]

Deep in the warm blue sea lived a little sea turtle named Tilly. She had a smooth green shell and four flippers that went paddle, paddle, paddle.

[PAUSE 6 SECONDS]

All day, Tilly played. She swam through the coral, red and yellow and orange. She raced the little silver fish. She waved to the crabs on the sandy floor.

[PAUSE 6 SECONDS]

But now the sun was going down, and the water was turning dark blue. It was time to go home to sleep.

[PAUSE 6 SECONDS]

Tilly swam slowly, slowly, paddle, paddle, past the swaying seaweed.

[PAUSE 6 SECONDS]

"Goodnight, seahorse," she whispered. And the seahorse curled his tail around the seaweed and closed his eyes.

[PAUSE 6 SECONDS]

"Goodnight, starfish." And the starfish stretched out on the warm sand.

[PAUSE 6 SECONDS]

Up above, the moon came out, and made a silver path on top of the water. The waves rocked gently, up and down, up and down.

[PAUSE 8 SECONDS]

Tilly found her favorite spot, under a big, smooth rock, where the sand was soft. Her mommy was there, waiting for her.

[PAUSE 8 SECONDS]

Tilly snuggled close to her mommy. She tucked in her flippers. She gave a big, sleepy yawn.

[PAUSE 8 SECONDS]

The sea rocked them gently, like a cradle. Swish, swish, swish.

[PAUSE 10 SECONDS]

You're safe in your bed, just like Tilly is safe under her rock. Warm, and snug, and loved.

[PAUSE 12 SECONDS]

Close your eyes, and let the waves rock you to sleep. Swish, swish.

[PAUSE 15 SECONDS]

Goodnight.
"""),

    sleepJourney("ckids_bear_den", "Bear's Cozy Winter Den", "Little Bear gets ready for a long, warm sleep",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. Let's get warm and cozy, like a little bear. Breathe in, slowly, and breathe out, slowly.

[BREATHE CALM 2]

Good. Let's go to the snowy woods.

[PAUSE 4 SECONDS]

At the edge of the woods, under a big hill, Little Bear and his mama had a den. A cozy, round cave, lined with soft leaves and moss.

[PAUSE 6 SECONDS]

Winter was coming. The leaves had fallen. The air was cold. And the first snowflakes were drifting down from the sky.

[PAUSE 6 SECONDS]

"It's time for our long winter sleep," said Mama Bear.

[PAUSE 6 SECONDS]

Little Bear gathered more soft leaves, crunch, crunch, and piled them into a big, fluffy bed.

[PAUSE 6 SECONDS]

He looked outside one more time. He saw the snow falling, so soft and white. "Goodnight, snow," he said. "Goodnight, trees."

[PAUSE 8 SECONDS]

Then he waddled inside, and curled up next to his mama. Her fur was so warm and fuzzy.

[PAUSE 8 SECONDS]

Outside, the snow fell and fell, covering the hill like a big white blanket. Inside, it was dark, and quiet, and warm.

[PAUSE 8 SECONDS]

Little Bear gave a great big yawn. Mama Bear gave a great big yawn. Can you yawn like a bear?

[PAUSE 8 SECONDS]

"Sleep tight, Little Bear," said Mama. "I'll be right here, all winter long."

[PAUSE 10 SECONDS]

And Little Bear closed his eyes, and dreamed of spring, with sunshine and berries and honey.

[PAUSE 12 SECONDS]

Now it's your turn. Snuggle into your cozy den. Close your eyes, little bear.

[PAUSE 15 SECONDS]

Goodnight.
""")
)

// ── Wellness mode: night wind-downs ───────────────────────────────────────────

internal val CALM_WIND_DOWNS: List<SanctuaryJourney> = listOf(
    sleepJourney("cnight_let_go", "Letting the Day Go", "Set down what's keeping you awake",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.RAIN, """
Welcome. If your mind is busy tonight, that's alright. Let's slow it down together.

[PAUSE 5 SECONDS]

Let your body lie heavy. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

What's on your mind right now? Don't push it away. Just notice it. A person, a task, money, tomorrow.

[PAUSE 12 SECONDS]

Imagine writing it on a small piece of paper. Fold it up, and set it on a table by the door. It will be there in the morning. You don't need to hold it tonight.

[PAUSE 15 SECONDS]

If something else comes up, do the same. Notice it. Write it. Set it down by the door.

[PAUSE 20 SECONDS]

Now bring your attention to your body. Start with your feet. Let them be heavy and warm.

[PAUSE 10 SECONDS]

Let that heaviness rise into your legs. Your knees. Your hips. Sinking into the bed.

[PAUSE 12 SECONDS]

Let your belly soften. Let your chest rise and fall on its own.

[PAUSE 12 SECONDS]

Let your shoulders drop away from your ears. Let your arms grow heavy. Your hands open.

[PAUSE 12 SECONDS]

Soften your jaw. Let your tongue rest. Let the little muscles around your eyes relax.

[PAUSE 15 SECONDS]

Tomorrow will come with its own energy, and you'll meet it when it comes. Right now, there's only this breath, and this bed, and this quiet.

[PAUSE 15 SECONDS]

Listen to the rain. Each drop falling, and letting go. Letting go. Letting go.

[PAUSE 25 SECONDS]

Sleep well.
"""),

    sleepJourney("cnight_three_good", "Three Good Things", "A gentle look back on the day before sleep",
        SanctuaryMoment.SLEEP, Soundscape.SANCTUARY, SceneKind.DUSK, """
Welcome. Before you sleep, let's look back on today, gently, and find what was good in it.

[PAUSE 5 SECONDS]

Settle in. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Think back to this morning. How did today begin? Just let a picture come, without judging it.

[PAUSE 12 SECONDS]

Now find one good thing from today. It can be very small. A warm drink. A kind message. A moment of sunlight. Hold it in your mind, and let yourself enjoy it again.

[PAUSE 15 SECONDS]

Now a second good thing. Something you did, or something someone did for you. Notice how it felt.

[PAUSE 15 SECONDS]

And a third. Maybe something you're proud of, even something tiny. You got through the day. That counts.

[PAUSE 15 SECONDS]

Was there a moment that was hard today? You don't have to fix it now. Just notice it, and be kind to yourself about it. Tomorrow is a fresh start.

[PAUSE 15 SECONDS]

Is there one thing you'd like to go well tomorrow? Picture it going well, just for a moment.

[PAUSE 15 SECONDS]

Now let the whole day go. The good, the hard, the unfinished. It's done. You did enough.

[PAUSE 15 SECONDS]

Three good things. Hold them close as you drift off.

[PAUSE 25 SECONDS]

Goodnight.
""")
)
