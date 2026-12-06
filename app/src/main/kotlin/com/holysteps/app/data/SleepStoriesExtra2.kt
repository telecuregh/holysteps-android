package com.holysteps.app.data

// A further round of bedtime listening, in the same format as SleepStoriesExtra.kt.

private fun bed(id: String, title: String, subtitle: String, moment: SanctuaryMoment, sound: Soundscape, scene: SceneKind, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = moment,
        script = storyPauses(script.trimIndent()),
        soundscape = sound, scene = scene, breath = if (moment == SanctuaryMoment.KIDS) BreathPattern.CALM else BreathPattern.SLEEP)

internal val MORE2_BIBLE_KIDS_STORIES: List<SanctuaryJourney> = listOf(
    bed("kids_good_samaritan", "The Kind Traveler", "Jesus tells a story about helping a stranger",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.DUSK, """
Hello, little one. Let's get cozy. Breathe in slowly, and out slowly, two times.

[BREATHE CALM 2]

One day, someone asked Jesus, "Who is my neighbor?" And Jesus told a story.

[PAUSE 4 SECONDS]

A man was walking along a rocky road. Some robbers took his things and hurt him, and left him lying by the road.

[PAUSE 6 SECONDS]

A priest came walking by. He saw the man. But he crossed to the other side, and kept going.

[PAUSE 6 SECONDS]

Another man came by. He looked, and he crossed to the other side too.

[PAUSE 6 SECONDS]

Then a traveler from Samaria came along on his donkey. Clip, clop. Clip, clop. People from Samaria and the hurt man's people didn't usually get along.

[PAUSE 6 SECONDS]

But when the traveler saw the hurt man, his heart was full of kindness. He stopped. He gently cleaned and wrapped his hurts.

[PAUSE 6 SECONDS]

He lifted the man onto his donkey, and took him to an inn, where there was a warm bed. And he paid the innkeeper to take care of him.

[PAUSE 8 SECONDS]

Jesus asked, "Which one was a good neighbor?" The one who was kind. And Jesus said, "Go and do the same."

[PAUSE 10 SECONDS]

Who can you be kind to tomorrow? Think about it as you rest.

[PAUSE 12 SECONDS]

Now let your body be soft and warm, like the man in his cozy bed at the inn.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    bed("kids_baby_jesus_manger", "A Baby in a Manger", "The first Christmas night in Bethlehem",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. Snuggle in. Let's breathe in, and out. In, and out.

[BREATHE CALM 2]

A long time ago, Mary and Joseph traveled to a little town called Bethlehem. Mary was going to have a baby.

[PAUSE 6 SECONDS]

The town was so full of people that there was no room for them anywhere. So they stayed where the animals slept.

[PAUSE 6 SECONDS]

The cows said, moo. The donkey said, hee-haw. The sheep said, baa.

[PAUSE 6 SECONDS]

And that night, baby Jesus was born. Mary wrapped Him snug in soft cloths, and laid Him in a manger, filled with clean, sweet hay.

[PAUSE 8 SECONDS]

Out in the fields, shepherds were watching their sheep. Suddenly an angel appeared, shining bright. "Don't be afraid! I bring you good news of great joy. A Savior is born!"

[PAUSE 8 SECONDS]

Then the whole sky filled with angels, singing, "Glory to God in the highest!"

[PAUSE 8 SECONDS]

The shepherds hurried to Bethlehem, and found the baby, just as the angel said. Sleeping, safe and warm.

[PAUSE 10 SECONDS]

Jesus came as a little baby, because God loves the whole world. And God loves you.

[PAUSE 10 SECONDS]

Now you can sleep, safe and warm, like baby Jesus in the hay.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    bed("kids_lost_coin", "The Lost Coin", "A woman searches her whole house, and God searches for us",
        SanctuaryMoment.KIDS, Soundscape.RAIN, SceneKind.NIGHT, """
Hello, little one. Get comfy. Breathe in slowly, and out slowly.

[BREATHE CALM 2]

Jesus told a story about a woman who had ten silver coins. They were very special to her.

[PAUSE 6 SECONDS]

One day, she counted them. One, two, three, four, five, six, seven, eight, nine. Only nine! One was missing.

[PAUSE 6 SECONDS]

So she lit a lamp. She took her broom. Swish, swish, swish. She swept under the table. She swept in the corners. She looked everywhere.

[PAUSE 8 SECONDS]

And then, shining in the lamplight, there it was! Her lost coin.

[PAUSE 6 SECONDS]

She was so happy that she called all her friends. "Come and celebrate with me! I found my coin!"

[PAUSE 8 SECONDS]

Jesus said that's how happy God is when one person comes home to Him.

[PAUSE 8 SECONDS]

You are precious to God, more precious than any coin. He will always look for you.

[PAUSE 10 SECONDS]

Now the lamp is turned down low, and the house is quiet. Swish, swish, the broom is put away.

[PAUSE 12 SECONDS]

Close your eyes. You are found, and you are loved.

Swish, swish. Everything is tidy. Everything is found. Your blanket is warm, and your pillow is soft.

[PAUSE 12 SECONDS]

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
)

internal val MORE2_CALM_KIDS_STORIES: List<SanctuaryJourney> = listOf(
    bed("ckids_sleepy_train_stars", "The Star Train", "A gentle train ride across the night sky",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. Let's get snug. Breathe in, and out. In, and out.

[BREATHE CALM 2]

Tonight, a very special train is waiting for you. It's made of soft silver light, and it rides across the sky.

[PAUSE 6 SECONDS]

You climb aboard and sit on a fluffy cloud seat. "All aboard!" says the conductor, a friendly old owl.

[PAUSE 6 SECONDS]

Choo, choo. The star train rises slowly, up past the rooftops, up past the trees.

[PAUSE 8 SECONDS]

You pass the moon. "Goodnight, moon," you whisper. The moon smiles.

[PAUSE 8 SECONDS]

You pass a cluster of twinkling stars. They wave their little lights at you.

[PAUSE 8 SECONDS]

The train rocks gently, side to side. Choo, choo. Slower now.

[PAUSE 10 SECONDS]

Your eyes are getting heavy. Your cloud seat is so soft.

[PAUSE 10 SECONDS]

The owl puts a blanket over you and whispers, "Sleep now. I'll bring you home."

The train glides softly over the hills of clouds. The stars hum a sleepy tune. Hmm, hmm.

[PAUSE 12 SECONDS]

Your arms are heavy. Your legs are heavy. The cloud seat holds you like a hug.

[PAUSE 12 SECONDS]

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    bed("ckids_garden_gnome", "The Night Garden Friends", "Little garden animals say goodnight",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.MEADOW, """
Hello, little one. Lie down and get cozy. Breathe in slowly, and out slowly.

[BREATHE CALM 2]

In a little garden, everyone is getting ready for bed.

[PAUSE 5 SECONDS]

The ladybug crawls under a leaf. "Goodnight, ladybug."

[PAUSE 6 SECONDS]

The caterpillar curls up on a soft green stem. "Goodnight, caterpillar."

[PAUSE 6 SECONDS]

The little hedgehog rolls into a round, prickly ball in the leaves. "Goodnight, hedgehog."

[PAUSE 6 SECONDS]

The frog sits on his lily pad and sings one last soft song. Ribbit. Ribbit. "Goodnight, frog."

[PAUSE 6 SECONDS]

The mouse tucks into her hole under the old oak tree. "Goodnight, mouse."

[PAUSE 6 SECONDS]

And the moon shines silver over the whole sleeping garden.

[PAUSE 8 SECONDS]

Now it's your turn. Curl up, like the hedgehog. Get cozy, like the mouse.

[PAUSE 10 SECONDS]

Everyone in the garden is sleeping. And so are you.

A soft breeze rustles the leaves. Shh, shh. The flowers nod their sleepy heads.

[PAUSE 12 SECONDS]

The fireflies blink, slower and slower. Blink. Blink. Then they rest too.

[PAUSE 12 SECONDS]

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    bed("ckids_penguin_snow", "Little Penguin's Snowy Night", "A baby penguin snuggles in for a long, cold night",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. Snuggle under your blanket. Breathe in, and out, nice and slow.

[BREATHE CALM 2]

Far, far away, where everything is white with snow, lived a little penguin named Pip.

[PAUSE 6 SECONDS]

All day, Pip slid on his tummy down the snowy hills. Whee! And splashed in the icy sea.

[PAUSE 6 SECONDS]

Now the sky was getting dark, and soft snowflakes were falling. Flutter, flutter.

[PAUSE 6 SECONDS]

Pip waddled back to his family. Waddle, waddle, waddle.

[PAUSE 6 SECONDS]

All the penguins huddled close together, to stay warm. Pip snuggled right in the middle, where it was warmest.

[PAUSE 8 SECONDS]

His papa tucked Pip on top of his feet, under his soft, fluffy tummy feathers.

[PAUSE 8 SECONDS]

Outside, the wind whooshed. But Pip was warm and safe.

[PAUSE 10 SECONDS]

You're warm and safe too, under your blanket. Snuggle in, like Pip.

The snowflakes fall, soft and slow, like tiny feathers. Flutter, flutter.

[PAUSE 12 SECONDS]

Pip yawns a big penguin yawn. His eyes close. The whole family breathes together, slow and warm.

[PAUSE 12 SECONDS]

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
)

internal val MORE2_BIBLE_SLEEP_STORIES: List<SanctuaryJourney> = listOf(
    bed("story_moses_mountain", "Moses on the Quiet Mountain", "A shepherd's evening in Midian, and a bush that burned but did not burn up",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.MOUNTAIN, """
Welcome. This is a story for falling asleep. Wherever you drift off is the right place.

[PAUSE 5 SECONDS]

Let your body sink into the bed. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breathing find its own slow rhythm.

[PAUSE 8 SECONDS]

Long ago, after leaving Egypt, Moses lived quietly in the land of Midian. He married, and he spent his days keeping the sheep of his father-in-law, Jethro.

[PAUSE 10 SECONDS]

Shepherding is slow work. Moses walked behind the flock across wide, dry hills, from one patch of grass to the next, for years.

[PAUSE 12 SECONDS]

One day he led the sheep far into the wilderness, to the foot of a mountain called Horeb. The air was thin and quiet. The only sounds were the bleating of the flock and the wind in the scrub.

[PAUSE 15 SECONDS]

Then he saw something strange. A bush on the hillside was burning, but it was not burning up.

[PAUSE 12 SECONDS]

Moses turned aside to look. And God called to him from the bush. "Moses, Moses." And Moses answered, "Here I am."

[PAUSE 12 SECONDS]

God told him to take off his sandals, for the ground where he stood was holy. Moses felt the warm earth under his bare feet.

[PAUSE 15 SECONDS]

God told Moses He had seen His people's suffering, and heard their cry, and that He would be with Moses as he went to help them.

[PAUSE 15 SECONDS]

Imagine the evening that followed. The flock gathered close. The sky over the mountain turning purple, then deep blue. A small fire, and Moses sitting beside it, full of wonder.

[PAUSE 15 SECONDS]

God had seen him all those quiet years in the wilderness. Nothing had been wasted.

[PAUSE 15 SECONDS]

God sees you too, in your ordinary days. Even the quiet, slow ones.

[PAUSE 15 SECONDS]

The sheep lie down in the cool grass. The fire burns low. Stars fill the sky above the mountain.

[PAUSE 15 SECONDS]

Moses wraps himself in his cloak and lies down by the flock. The wind settles. The night is still.

[PAUSE 15 SECONDS]

Rest now, on holy ground, under the same stars.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    bed("story_elijah_brook", "Elijah by the Brook", "Rest, bread and quiet water in the wilderness",
        SanctuaryMoment.SLEEP, Soundscape.STREAM, SceneKind.STREAM, """
Welcome. Settle in. This is a story about God giving rest to someone who needed it.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breath slow down by itself.

[PAUSE 8 SECONDS]

The prophet Elijah was tired, and in danger. God told him to go east and hide by a small brook called Cherith.

[PAUSE 10 SECONDS]

So Elijah went. He found the brook running clear and cold between smooth stones, under the shade of the rocks.

[PAUSE 12 SECONDS]

He drank from the brook. And every morning and every evening, ravens flew down and brought him bread and meat.

[PAUSE 12 SECONDS]

Imagine sitting there with him. The water murmuring over the stones. Birds calling. Nobody needing anything from you.

[PAUSE 15 SECONDS]

Elijah didn't have to do anything there but rest, and receive what God sent.

[PAUSE 15 SECONDS]

Evening comes. The ravens fly off into the darkening sky. The brook keeps singing.

[PAUSE 15 SECONDS]

Elijah lies down on his cloak, on the soft ground, and sleeps.

[PAUSE 15 SECONDS]

You can rest too. God sees what you need, and He cares for you.

[PAUSE 20 SECONDS]

The brook flows on, slow and clear, all night long.

A cool breeze moves down the ravine. It smells of wet stone and wild herbs.

[PAUSE 15 SECONDS]

High above, the first stars come out in the narrow strip of sky between the rocks.

[PAUSE 15 SECONDS]

Elijah pulls his cloak around his shoulders. For the first time in a long while, nobody is chasing him. Nothing is required of him but to rest.

[PAUSE 15 SECONDS]

The brook murmurs over the stones. Small fish rest in the shallows. A night bird calls once, then is quiet.

[PAUSE 15 SECONDS]

He breathes slowly, and deeply, and sleeps. Tomorrow, there will be bread again.

[PAUSE 15 SECONDS]

[PAUSE 25 SECONDS]

Goodnight.
"""),
)

internal val MORE2_CALM_SLEEP_STORIES: List<SanctuaryJourney> = listOf(
    bed("cstory_lake_cabin", "The Lake at Dusk", "A dock, still water and the first stars",
        SanctuaryMoment.SLEEP, Soundscape.STREAM, SceneKind.STREAM, """
Welcome. This is a story for falling asleep. Let go whenever you're ready.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breath settle.

[PAUSE 8 SECONDS]

You're staying in a small cabin by a lake. It's evening, and you walk down a short path to the wooden dock.

[PAUSE 10 SECONDS]

The boards are still warm from the afternoon sun. You sit at the very end, and let your feet hang over the water.

[PAUSE 12 SECONDS]

The lake is perfectly still. It holds a copy of the whole sky, orange and pink, fading slowly to blue.

[PAUSE 15 SECONDS]

A loon calls, far away across the water. A fish jumps, and the ripples spread in slow circles.

[PAUSE 15 SECONDS]

The first star appears. Then another. They show up in the water too.

[PAUSE 15 SECONDS]

The air turns cool. You walk back up the path to the cabin, and climb into a bed piled with quilts.

[PAUSE 15 SECONDS]

Through the window, you can still see the lake, silver under the moon.

[PAUSE 20 SECONDS]

A small breeze crosses the lake and the moon's reflection wrinkles, then smooths again.

[PAUSE 15 SECONDS]

Still water. Still night. Still you.

A soft breeze moves through the pines around the cabin. Their branches hush and settle.

[PAUSE 15 SECONDS]

Down at the water, small waves lap gently against the dock posts. A slow, steady sound.

[PAUSE 15 SECONDS]

Somewhere a loon calls again, long and low, and another answers from across the lake.

[PAUSE 15 SECONDS]

The quilts are heavy and warm. Your arms and legs feel loose and heavy too.

[PAUSE 15 SECONDS]

The moonlight on the water shimmers, slowly, softly, and you let your eyes close.

[PAUSE 15 SECONDS]

[PAUSE 25 SECONDS]

Goodnight.
"""),
    bed("cstory_houseboat", "The Houseboat on the River", "A slow river, a warm cabin and water lapping at the hull",
        SanctuaryMoment.SLEEP, Soundscape.STREAM, SceneKind.STREAM, """
Welcome. Let this story carry you toward sleep.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breath slow down on its own.

[PAUSE 8 SECONDS]

You're staying on a small houseboat, tied up for the night on a wide, slow river.

[PAUSE 10 SECONDS]

The cabin is wood-paneled and warm. There's a small lamp, a shelf of books, and a bed tucked under a round window.

[PAUSE 12 SECONDS]

Outside, the sun has just gone down. The river is the color of honey, then pewter, then dark blue.

[PAUSE 15 SECONDS]

You sit on the little deck for a while with a blanket over your knees. Reeds whisper along the bank. A heron stands perfectly still in the shallows.

[PAUSE 15 SECONDS]

Upriver, a light glows in a farmhouse window. Then it goes out.

[PAUSE 15 SECONDS]

The air gets cool, so you go inside and climb into bed. The sheets are soft and smell faintly of the river breeze.

[PAUSE 15 SECONDS]

The boat moves very gently beneath you. A slow rise. A slow fall.

[PAUSE 15 SECONDS]

Water laps against the hull, a small, patient sound. Lap. Lap. Lap.

[PAUSE 15 SECONDS]

Through the round window you can see the moon rising over the trees on the far bank, laying a silver path across the water.

[PAUSE 15 SECONDS]

The river has been flowing like this for a thousand years. It isn't in a hurry, and tonight, neither are you.

[PAUSE 15 SECONDS]

Your arms are heavy. Your legs are heavy. The boat rocks you, slowly, softly.

[PAUSE 20 SECONDS]

A fish rises somewhere in the dark, a soft plop, and the ripples spread and fade.

[PAUSE 15 SECONDS]

An owl calls from the trees on the far bank, twice, and then the night is quiet again.

[PAUSE 15 SECONDS]

Lap, lap, against the hull. The river carries the night along.

[PAUSE 25 SECONDS]

Goodnight.
"""),
)

internal val MORE2_NIGHT_PRAYERS: List<SanctuaryJourney> = listOf(
    bed("night_he_who_keeps_you", "He Who Keeps You", "Psalm 121: the One who never sleeps watches over you",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Let's end the day with a psalm pilgrims sang on the road. Get comfortable.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Psalm one hundred twenty-one begins with a question. "I will lift up my eyes to the hills. Where does my help come from?"

[PAUSE 8 SECONDS]

And the answer: help comes from the Lord, who made heaven and earth.

[PAUSE 8 SECONDS]

Then the psalm says this. "Behold, he who keeps Israel will neither slumber nor sleep."

[PAUSE 10 SECONDS]

Think about that. The One who watches over you never gets tired. He never dozes off. He never looks away.

[PAUSE 10 SECONDS]

So you can sleep. Someone else is keeping watch.

[PAUSE 8 SECONDS]

Is there something you've been trying to guard all by yourself? Your family, your future, your health?

[PAUSE 12 SECONDS]

Hand it to Him. Say, "You keep watch. I'm going to rest."

[PAUSE 12 SECONDS]

The psalm ends with a promise: the Lord will keep your going out and your coming in, from this time forward, and forevermore.

[PAUSE 10 SECONDS]

Lord, You never sleep, so I can. Watch over me and everyone I love tonight. Keep us safe until morning. Amen.

[PAUSE 12 SECONDS]

Now let your body grow heavy. Your work for today is done. He is keeping watch.

[PAUSE 25 SECONDS]

Goodnight.
"""),
)

internal val MORE2_CALM_WIND_DOWNS: List<SanctuaryJourney> = listOf(
    cnight("cnight_counting_breaths", "Counting Down to Sleep", "Count each breath down from twenty"),
)

private fun cnight(id: String, title: String, subtitle: String) = bed(id, title, subtitle,
    SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.NIGHT, """
Welcome. Let's count down toward sleep together. Get comfortable and close your eyes.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We'll count each breath, starting at twenty and going down. If you lose count, that's fine. Just start again wherever you like.

[PAUSE 8 SECONDS]

Twenty. Breathe in, and out.

[PAUSE 8 SECONDS]

Nineteen. Let your shoulders sink.

[PAUSE 8 SECONDS]

Eighteen. Let your hands go soft.

[PAUSE 8 SECONDS]

Seventeen. Let your jaw loosen.

[PAUSE 9 SECONDS]

Sixteen. Heavier.

[PAUSE 9 SECONDS]

Fifteen. Slower.

[PAUSE 10 SECONDS]

Fourteen.

[PAUSE 10 SECONDS]

Thirteen.

[PAUSE 11 SECONDS]

Twelve.

[PAUSE 11 SECONDS]

Eleven.

[PAUSE 12 SECONDS]

Ten. Keep counting on your own now, slowly, all the way down.

[PAUSE 30 SECONDS]

Goodnight.
""")
