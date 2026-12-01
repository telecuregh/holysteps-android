package com.holysteps.app.data

// More bedtime listening: Bible and calm kids' stories, Bible and calm sleep stories, night prayers and wind-downs.
// Same format as SleepStories.kt / SleepStoriesMore.kt; the lists are added to the library there.
// Bible stories keep to what the passage says; anything added is scenery (the night, the breeze), never new events.

private fun extra(id: String, title: String, subtitle: String, moment: SanctuaryMoment, sound: Soundscape, scene: SceneKind, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = moment,
        script = storyPauses(script.trimIndent()),
        soundscape = sound, scene = scene, breath = if (moment == SanctuaryMoment.KIDS) BreathPattern.CALM else BreathPattern.SLEEP)

// ── Kids' Bible bedtime stories ───────────────────────────────────────────────

internal val MORE_BIBLE_KIDS_STORIES: List<SanctuaryJourney> = listOf(
    extra("kids_samuel_night", "Samuel Hears God at Night", "A little boy, a quiet temple and a voice calling his name",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. It's time to rest. Let's breathe in slowly, and breathe out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about a boy named Samuel, who heard God in the night.

[PAUSE 4 SECONDS]

Samuel lived in God's house, a big, quiet temple, with an old, kind priest named Eli. Samuel helped Eli every day. He swept the floors, and he opened the big doors in the morning.

[PAUSE 6 SECONDS]

One night, the lamp in the temple was still glowing, soft and low. Samuel was lying down, all snuggled up, almost asleep.

[PAUSE 6 SECONDS]

Then he heard a voice. "Samuel." Samuel sat up. He ran to Eli. "Here I am. You called me."

[PAUSE 5 SECONDS]

But Eli said, "I didn't call you, my boy. Go back and lie down." So Samuel went back, and lay down again.

[PAUSE 6 SECONDS]

"Samuel." There it was again. Samuel ran to Eli. "Here I am." "I didn't call," said Eli. "Lie down again."

[PAUSE 6 SECONDS]

And it happened a third time. Then old Eli understood. It was God who was calling Samuel.

[PAUSE 6 SECONDS]

Eli said, "Go and lie down. And if He calls again, say, Speak, Lord, I'm listening."

[PAUSE 6 SECONDS]

So Samuel lay down, very quietly, and listened. And God called, "Samuel, Samuel." And Samuel said, "Speak, Lord. Your servant is listening."

[PAUSE 8 SECONDS]

God knew Samuel's name. And God knows your name, too. You can talk to Him any time, even right now, as you're falling asleep.

[PAUSE 10 SECONDS]

Let's be quiet like Samuel. Lie still. Breathe slowly. God is near, and you are safe.

[PAUSE 12 SECONDS]

Goodnight, little one. Speak, Lord. I'm listening.

[PAUSE 15 SECONDS]

Goodnight.
"""),
    extra("kids_jesus_boat_nap", "Jesus Sleeps in the Boat", "A windy night, a sleepy Jesus and a sea that goes calm",
        SanctuaryMoment.KIDS, Soundscape.OCEAN, SceneKind.OCEAN, """
Hello, little one. Get cozy and warm. Let's take two big, slow breaths. In, and out.

[BREATHE CALM 2]

Tonight we're going out on a boat, with Jesus and His friends.

[PAUSE 4 SECONDS]

It was evening, and Jesus had been helping people all day long. He said, "Let's go across the lake." So they all climbed into a little wooden boat.

[PAUSE 6 SECONDS]

Jesus was very tired. He went to the back of the boat, put His head on a soft cushion, and fell fast asleep.

[PAUSE 6 SECONDS]

Then the wind began to blow. Whoosh. Whoosh. The waves went up, and down, up, and down. Water splashed into the boat.

[PAUSE 6 SECONDS]

His friends were scared. They woke Jesus up. "Teacher! Don't you care? We're in trouble!"

[PAUSE 6 SECONDS]

Jesus stood up. He looked at the wind, and He looked at the waves, and He said, "Peace. Be still."

[PAUSE 6 SECONDS]

And the wind stopped. The waves lay down flat, flat, flat. The whole lake was calm and quiet, like a mirror.

[PAUSE 8 SECONDS]

Jesus said to His friends, "Why were you so afraid?" He was right there with them, the whole time.

[PAUSE 8 SECONDS]

The little boat floated gently, gently, on the still water. The stars came out, one by one.

[PAUSE 8 SECONDS]

If you ever feel scared at night, you can say what Jesus said. Peace. Be still. And remember that He is with you, too.

[PAUSE 10 SECONDS]

Let's say it softly together. Peace. Be still.

[PAUSE 10 SECONDS]

Now you can rest, like Jesus in the boat, with your head on your soft pillow. Rock, gently, gently, on the calm water.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    extra("kids_daniel_lions", "Daniel and the Quiet Lions", "A brave man, a dark den and an angel who kept him safe",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. Snuggle down under your blanket. Let's breathe in slowly, and out slowly. Two times.

[BREATHE CALM 2]

This is the story of Daniel, who loved God and talked to Him every day.

[PAUSE 4 SECONDS]

Three times every day, Daniel opened his window, knelt down, and prayed to God. Morning, noon, and evening.

[PAUSE 6 SECONDS]

But some unkind men made a rule. "Nobody may pray to anyone except the king." They knew Daniel would keep praying to God. And he did.

[PAUSE 6 SECONDS]

So the king's men put Daniel into a den full of lions, and rolled a big stone over the door.

[PAUSE 6 SECONDS]

The king was sad. He liked Daniel. He couldn't eat, and he couldn't sleep all night long.

[PAUSE 6 SECONDS]

But down in the den, God sent an angel. And the angel shut the lions' mouths. The big lions didn't roar. They didn't growl. They just lay down, quiet and still.

[PAUSE 8 SECONDS]

Maybe one lion yawned a great big yawn. Maybe another rested its big, fuzzy head on its paws. And Daniel was safe, all night long.

[PAUSE 8 SECONDS]

Early in the morning, the king ran to the den. "Daniel! Did your God keep you safe?"

[PAUSE 5 SECONDS]

And Daniel called out, "Yes, my king! God sent His angel, and the lions didn't hurt me."

[PAUSE 6 SECONDS]

The king was so happy. He pulled Daniel out, and told everyone in the land how great Daniel's God is.

[PAUSE 8 SECONDS]

God took care of Daniel in the dark. And God takes care of you in the dark, too.

[PAUSE 10 SECONDS]

Close your eyes now. Be still, like the quiet lions. Breathe slowly, in, and out.

[PAUSE 15 SECONDS]

Goodnight, little one. God is watching over you.
"""),
    extra("kids_five_loaves", "The Boy with Five Loaves", "A little lunch that fed a whole hillside",
        SanctuaryMoment.KIDS, Soundscape.STREAM, SceneKind.MEADOW, """
Hello, little one. Time to get comfy. Let's breathe together. In, and out. In, and out.

[BREATHE CALM 2]

Tonight's story is about a boy and his lunch.

[PAUSE 4 SECONDS]

One day, a great big crowd came to see Jesus on a green, grassy hill. There were so many people. More than you could ever count.

[PAUSE 6 SECONDS]

They listened to Jesus all day, until the sun was low, and everyone's tummy was rumbling.

[PAUSE 5 SECONDS]

"Where can we get food for all these people?" asked Jesus' friends. Nobody knew.

[PAUSE 6 SECONDS]

Then a boy came up. In his basket, he had a little lunch. Five small loaves of bread, and two little fish. And he gave it to Jesus.

[PAUSE 6 SECONDS]

Jesus smiled. He said, "Ask everyone to sit down on the grass." So they all sat down, in the soft green grass.

[PAUSE 6 SECONDS]

Jesus held up the bread, and He thanked God for it. Then He broke it, and gave it out. And He gave out the fish.

[PAUSE 6 SECONDS]

And the bread kept going, and going. And the fish kept going, and going. Everybody ate until they were full.

[PAUSE 8 SECONDS]

And afterwards, there were twelve baskets of leftovers. All from one boy's little lunch.

[PAUSE 8 SECONDS]

Jesus can do big things with small gifts. A small lunch, a small kindness, a small prayer.

[PAUSE 10 SECONDS]

Now the people walked home under the evening sky, full and happy and sleepy. The boy went home too, and climbed into bed.

[PAUSE 10 SECONDS]

And now it's your turn. Your tummy is full, your bed is warm. Let your eyes close.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    extra("kids_zacchaeus", "Zacchaeus Up in the Tree", "A small man, a tall tree and Jesus who knew his name",
        SanctuaryMoment.KIDS, Soundscape.STREAM, SceneKind.FOREST, """
Hello, little one. Let's settle in. Breathe in, slowly, and breathe out, slowly.

[BREATHE CALM 2]

This is the story of a man named Zacchaeus.

[PAUSE 4 SECONDS]

Zacchaeus was a short man. And he wasn't very kind. He took too much money from people, so nobody liked him very much.

[PAUSE 6 SECONDS]

One day, Jesus was coming to town. Everybody crowded along the road to see. But Zacchaeus was too short. All he could see were backs, and shoulders, and elbows.

[PAUSE 6 SECONDS]

So Zacchaeus ran ahead, and he climbed up a big sycamore tree. Up, up, up, onto a branch, where he could see.

[PAUSE 6 SECONDS]

Jesus came walking down the road. And right under the tree, He stopped. He looked up, and He said, "Zacchaeus, come down. I'm going to your house today."

[PAUSE 6 SECONDS]

Jesus knew his name! Zacchaeus climbed down as fast as he could, and he was so happy.

[PAUSE 6 SECONDS]

At his house, Zacchaeus said, "I'm going to give half of what I have to people who need it. And anyone I cheated, I'll pay back four times as much."

[PAUSE 6 SECONDS]

Jesus was glad. He said He came to find people who were lost, and bring them home.

[PAUSE 8 SECONDS]

Jesus knows your name, too. Even when you've done something wrong, He still wants to be your friend.

[PAUSE 10 SECONDS]

Now imagine you're sitting on a soft, wide branch, high in a leafy tree. The leaves rustle, shh, shh. The evening breeze is warm.

[PAUSE 10 SECONDS]

Let your arms and legs get heavy, like the branches. Shh. Shh.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    extra("kids_star_bethlehem", "The Star Over Bethlehem", "Wise travelers follow a bright star to baby Jesus",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. Let's get snug. Breathe in, and out. In, and out.

[BREATHE CALM 2]

Tonight, let's look up at the night sky, and find a very special star.

[PAUSE 4 SECONDS]

Far away in the east, some wise men liked to study the stars. Every night, they looked up at the sky.

[PAUSE 6 SECONDS]

One night, they saw a new star, bright and shining. They said, "This star means a new king has been born. Let's go and find Him."

[PAUSE 6 SECONDS]

So they packed up gifts, and rode on their camels for a long, long way. Clip, clop, swish, swish, across the sand.

[PAUSE 6 SECONDS]

Night after night, they followed the star. It went ahead of them, all the way to a little town called Bethlehem.

[PAUSE 6 SECONDS]

The star stopped right over a house. The wise men were filled with joy.

[PAUSE 6 SECONDS]

They went inside, and there was the baby Jesus, with His mother, Mary. The wise men knelt down, and worshipped Him.

[PAUSE 6 SECONDS]

They gave Him their gifts. Gold, and sweet-smelling frankincense, and myrrh.

[PAUSE 8 SECONDS]

The baby Jesus was God's gift to the whole world. To the wise men, and to the shepherds, and to you.

[PAUSE 10 SECONDS]

Now imagine you're riding slowly on a gentle camel, under a sky full of stars. Sway, sway, side to side.

[PAUSE 10 SECONDS]

Let your eyes close. The star is still shining, high above, while you rest.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    extra("kids_creation", "God Made the Whole World", "Light and sky, sea and stars, animals and you",
        SanctuaryMoment.KIDS, Soundscape.STREAM, SceneKind.MEADOW, """
Hello, little one. Lie down and get comfy. Let's take two slow breaths. In, and out.

[BREATHE CALM 2]

A long, long time ago, before anything else, there was God.

[PAUSE 5 SECONDS]

On the first day, God said, "Let there be light." And there was light. Soft and warm and bright.

[PAUSE 6 SECONDS]

On the second day, God made the big blue sky, high, high above.

[PAUSE 6 SECONDS]

On the third day, God made dry land, and the seas. And He made grass, and flowers, and tall trees with fruit.

[PAUSE 6 SECONDS]

On the fourth day, God made the sun for the daytime, and the moon and the stars for the night. Like the stars that are shining outside right now.

[PAUSE 6 SECONDS]

On the fifth day, God made the fish that swim, swish, swish, and the birds that fly, flap, flap.

[PAUSE 6 SECONDS]

On the sixth day, God made the animals. Puppies, and kittens, and elephants, and tiny ladybugs. And then God made people. He made them like Himself, to love Him and care for His world.

[PAUSE 6 SECONDS]

God looked at everything He had made, and He said, "It is very good."

[PAUSE 8 SECONDS]

And on the seventh day, God rested.

[PAUSE 8 SECONDS]

God made rest, too. Rest is good. Your body rests at night, so it can grow, and play again tomorrow.

[PAUSE 10 SECONDS]

The fish are resting in the sea. The birds are resting in their nests. The puppies are curled up in their beds.

[PAUSE 10 SECONDS]

And now it's time for you to rest, too. God made you, and you are very good.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    extra("kids_jonah", "Jonah and the Big Fish", "A runaway prophet, a big fish and a God who gives second chances",
        SanctuaryMoment.KIDS, Soundscape.OCEAN, SceneKind.OCEAN, """
Hello, little one. Snuggle in. Let's breathe in slowly, and breathe out slowly.

[BREATHE CALM 2]

This is the story of Jonah, and a very big fish.

[PAUSE 4 SECONDS]

God asked Jonah to go to a city called Nineveh, and tell the people to stop doing wrong things. But Jonah didn't want to go.

[PAUSE 6 SECONDS]

So Jonah ran the other way. He got on a ship, sailing far, far away.

[PAUSE 6 SECONDS]

But a big storm came. The wind blew, and the waves crashed. The sailors were very afraid.

[PAUSE 6 SECONDS]

Jonah said, "This is because of me. I ran away from God. Throw me into the sea, and it will be calm." So they did. Splash! And the sea went calm.

[PAUSE 6 SECONDS]

Then God sent a great big fish. And the fish swallowed Jonah, gulp, all in one go.

[PAUSE 6 SECONDS]

Inside the fish, it was dark, and quiet, and safe. For three days and three nights, Jonah stayed there. And Jonah prayed. He said sorry to God, and thanked Him for saving him.

[PAUSE 8 SECONDS]

Then God spoke to the fish, and the fish put Jonah out, onto the dry sand.

[PAUSE 6 SECONDS]

This time, Jonah went to Nineveh. And the people listened, and they changed their ways, and God forgave them.

[PAUSE 8 SECONDS]

God gave Jonah a second chance. And God gives you second chances, too. Every new day is a fresh start.

[PAUSE 10 SECONDS]

Now imagine you're floating on a calm sea, safe and warm. The water rocks you, gently, gently.

[PAUSE 10 SECONDS]

Let your body be heavy and soft. The waves go swish, and swoosh.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
)

// ── Wellness kids' stories ────────────────────────────────────────────────────

internal val MORE_CALM_KIDS_STORIES: List<SanctuaryJourney> = listOf(
    extra("ckids_little_cloud", "The Little Cloud Who Wanted to Rest", "A busy little cloud finds a quiet place to sleep",
        SanctuaryMoment.KIDS, Soundscape.RAIN, SceneKind.DUSK, """
Hello, little one. Let's get cozy. Breathe in, slowly, and breathe out, slowly. Two times.

[BREATHE CALM 2]

High up in the sky, there lived a little white cloud named Puff.

[PAUSE 4 SECONDS]

All day long, Puff floated around. He made shapes for the children down below. A bunny. A boat. A big, round balloon.

[PAUSE 6 SECONDS]

He gave a little rain to the thirsty flowers. Pitter, patter. And he made a cool shadow for a tired dog.

[PAUSE 6 SECONDS]

But now the sun was going down, and Puff was very, very tired. "Where can a little cloud rest?" he wondered.

[PAUSE 6 SECONDS]

He floated past a tall mountain. "You can rest on my shoulder," said the mountain. But it was too pointy.

[PAUSE 6 SECONDS]

He floated over the sea. "You can rest on my waves," said the sea. But it was too wiggly.

[PAUSE 6 SECONDS]

Then he saw a quiet valley, with soft green hills, and a little stream, and the sky turning pink and gold.

[PAUSE 6 SECONDS]

Puff floated down, low, and lower, until he settled right over the soft hills, like a fluffy blanket.

[PAUSE 8 SECONDS]

The stream sang a quiet song. The first star came out. And Puff got softer, and softer, and stiller, and stiller.

[PAUSE 10 SECONDS]

Just like you. Your arms are soft, like a cloud. Your legs are soft, like a cloud. Your whole body is floating, light and easy.

[PAUSE 12 SECONDS]

Goodnight, Puff. Goodnight, valley. Goodnight, little one.

[PAUSE 15 SECONDS]

Sleep tight.
"""),
    extra("ckids_fox_lanterns", "Fox and the Firefly Lanterns", "A little fox walks home through a glowing forest",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.FOREST, """
Hello, little one. Time to snuggle down. Let's breathe together. In, and out. In, and out.

[BREATHE CALM 2]

Deep in a quiet forest, a little red fox named Fern was walking home.

[PAUSE 4 SECONDS]

She had played all day. She chased leaves, and splashed in the stream, and rolled down a grassy hill. Now her paws were tired.

[PAUSE 6 SECONDS]

But the forest was getting dark. "How will I find my way home?" Fern wondered.

[PAUSE 6 SECONDS]

Then, blink. A tiny light. Blink, blink. Another one. The fireflies had come out.

[PAUSE 6 SECONDS]

"We'll light the way," said the fireflies. And they floated ahead of her, like little golden lanterns.

[PAUSE 6 SECONDS]

Fern walked along the soft, mossy path. Past the old oak tree. Over the little wooden bridge. Through the tall, whispering ferns.

[PAUSE 8 SECONDS]

An owl hooted softly from a branch. "Goodnight, Fern." "Goodnight, Owl."

[PAUSE 6 SECONDS]

A rabbit peeked out of its burrow. "Goodnight, Fern." "Goodnight, Rabbit."

[PAUSE 6 SECONDS]

And there was her den, under the roots of a big tree, lined with soft leaves. Her mama was waiting, warm and cozy.

[PAUSE 8 SECONDS]

Fern curled up, and tucked her fluffy tail around her nose. The fireflies blinked, slower, and slower, outside the door.

[PAUSE 10 SECONDS]

Now you can curl up too, like Fern. Warm and safe. The little lights are blinking, slowly, slowly.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
    extra("ckids_moon_garden", "The Moon's Quiet Garden", "Flowers that close up for the night, one by one",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. Let's lie down and get comfortable. Breathe in, and out, nice and slow.

[BREATHE CALM 2]

Behind a little white house, there was a garden full of flowers.

[PAUSE 4 SECONDS]

In the daytime, the flowers opened up wide to the sun. Red flowers, yellow flowers, purple flowers, all stretching up, up, up.

[PAUSE 6 SECONDS]

But when the sun went down, and the moon came up, something gentle happened.

[PAUSE 6 SECONDS]

The yellow tulips closed their petals, slowly, like little hands folding together. Goodnight, tulips.

[PAUSE 6 SECONDS]

The daisies folded their white petals over their sunny middles. Goodnight, daisies.

[PAUSE 6 SECONDS]

The morning glories rolled themselves up, tight and snug. Goodnight, morning glories.

[PAUSE 6 SECONDS]

The bees went back to their hive. The butterflies rested under the leaves. A little snail tucked into its shell.

[PAUSE 8 SECONDS]

The moon looked down on the garden, round and silver, and said, "Rest now, little garden. I'll watch over you."

[PAUSE 8 SECONDS]

The breeze rocked the stems, back and forth, back and forth, very softly.

[PAUSE 10 SECONDS]

Now let's close up like the flowers. Let your hands go soft. Let your eyes close, slowly, slowly.

[PAUSE 12 SECONDS]

Goodnight, garden. Goodnight, moon. Goodnight, little one.

[PAUSE 15 SECONDS]

Sleep tight.
"""),
    extra("ckids_bunny_stars", "Bunny Counts the Stars", "A little rabbit counts the stars until her eyes get heavy",
        SanctuaryMoment.KIDS, Soundscape.NIGHT, SceneKind.MEADOW, """
Hello, little one. Get snug in your bed. Let's take two slow breaths. In, and out.

[BREATHE CALM 2]

In a meadow full of soft grass, a little bunny named Clover couldn't fall asleep.

[PAUSE 4 SECONDS]

"Mama, I'm not sleepy," said Clover. Her mama smiled. "Let's count the stars together."

[PAUSE 6 SECONDS]

So they hopped to the top of a little hill, and lay down in the cool grass, and looked up at the sky.

[PAUSE 6 SECONDS]

"One," said Clover, pointing at a bright star.

[PAUSE 4 SECONDS]

"Two," said Clover. Her ears flopped down a little.

[PAUSE 4 SECONDS]

"Three." A cricket sang a soft song. Cree, cree.

[PAUSE 5 SECONDS]

"Four." The wind blew gently through the grass. Shh, shh.

[PAUSE 5 SECONDS]

"Five." Clover yawned a big bunny yawn.

[PAUSE 6 SECONDS]

"Six." Her eyes blinked, slowly.

[PAUSE 6 SECONDS]

"Seven." Clover snuggled into her mama's warm, soft fur.

[PAUSE 7 SECONDS]

"Eight." Her voice was very small now.

[PAUSE 8 SECONDS]

"Nine." Almost a whisper.

[PAUSE 10 SECONDS]

And before she said ten, Clover was fast asleep. Her mama smiled, and kept watch, under all the twinkling stars.

[PAUSE 12 SECONDS]

Now you count slowly, in your head. One star. Two stars. Three stars. Let your eyes get heavy.

[PAUSE 20 SECONDS]

Goodnight, little one.
"""),
    extra("ckids_whale_song", "The Whale's Lullaby", "A mother whale sings her baby to sleep in the deep blue sea",
        SanctuaryMoment.KIDS, Soundscape.OCEAN, SceneKind.OCEAN, """
Hello, little one. Lie down and get cozy. Let's breathe in, slowly, and out, slowly.

[BREATHE CALM 2]

Far out in the big blue ocean, a baby whale named Bubbles was swimming with his mother.

[PAUSE 4 SECONDS]

All day long, Bubbles played. He splashed his tail. He blew water up into the air. Whoosh! He raced the dolphins.

[PAUSE 6 SECONDS]

Now the sky was turning orange, then purple, then deep, dark blue. And the sea was getting quiet.

[PAUSE 6 SECONDS]

Bubbles' mother swam up beside him. "Time to rest, little one," she said.

[PAUSE 6 SECONDS]

And she began to sing. Whale songs are long and low, like a hum you feel all the way down to your toes. Hmmmmm.

[PAUSE 8 SECONDS]

Bubbles floated close to his mother, near the top of the water, where he could breathe.

[PAUSE 6 SECONDS]

The waves rocked them, up, and down. Up, and down. Gently, gently.

[PAUSE 8 SECONDS]

The fish swam slowly below. A sea turtle drifted by. The moon made a silver path across the water.

[PAUSE 8 SECONDS]

His mother's song went on, low and warm. Hmmmmm. Bubbles' eyes closed, slowly.

[PAUSE 10 SECONDS]

Let's float like Bubbles. Your body is light. The waves are rocking you, up, and down.

[PAUSE 12 SECONDS]

Hmmmmm. Goodnight, Bubbles. Goodnight, little one.

[PAUSE 15 SECONDS]

Sleep tight.
"""),
    extra("ckids_snail_train", "Snail's Slow Train", "The slowest, sleepiest train ride through the countryside",
        SanctuaryMoment.KIDS, Soundscape.RAIN, SceneKind.DUSK, """
Hello, little one. Let's get comfy. Breathe in, and out. Slow and easy.

[BREATHE CALM 2]

In a garden, there was a very special train. It was driven by a snail named Sam. And it was the slowest train in the whole world.

[PAUSE 5 SECONDS]

"All aboard!" said Sam, very slowly. And everyone climbed on. A ladybug. A sleepy caterpillar. Two little ants, holding hands.

[PAUSE 6 SECONDS]

Choo. Choo. The train started to move, slowly, slowly, along a leaf.

[PAUSE 6 SECONDS]

They passed a big red tomato. "Hello, tomato," everyone whispered.

[PAUSE 6 SECONDS]

They passed a tall sunflower, nodding its big, sleepy head. "Goodnight, sunflower."

[PAUSE 6 SECONDS]

A little rain began to fall. Pitter, patter, on the leaves. The train kept going, slow, and steady.

[PAUSE 8 SECONDS]

The ladybug yawned. The caterpillar curled up. The two little ants leaned on each other, and closed their eyes.

[PAUSE 8 SECONDS]

Choo. Choo. Slower, and slower.

[PAUSE 8 SECONDS]

At last, the train stopped under a big, dry leaf, where the rain couldn't reach. "Last stop," said Sam. "Bedtime."

[PAUSE 8 SECONDS]

But everyone was already asleep. So Sam tucked himself into his shell, and fell asleep too.

[PAUSE 10 SECONDS]

Now you're on the slow train. Rocking, gently. The rain is soft. Choo. Choo.

[PAUSE 15 SECONDS]

Goodnight, little one.
"""),
)

// ── Bible sleep stories ───────────────────────────────────────────────────────

internal val MORE_BIBLE_SLEEP_STORIES: List<SanctuaryJourney> = listOf(
    extra("story_abraham_stars", "Abraham Counts the Stars", "A desert night, a tent and a promise as wide as the sky",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is a story for falling asleep. You don't have to stay awake for the end of it. Wherever you drift off is the right place.

[PAUSE 5 SECONDS]

Let your head sink into the pillow. Let your shoulders drop. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breathing find its own slow rhythm.

[PAUSE 8 SECONDS]

Long ago, a man named Abram lived in tents, moving with his flocks from one pasture to the next. God had called him to leave his home and go to a land He would show him.

[PAUSE 8 SECONDS]

Abram had gone. But years had passed, and he and his wife Sarai had no children. He was getting older, and he wondered about the promise.

[PAUSE 8 SECONDS]

One evening, the camp grew quiet. The sheep settled in their pens. The fires burned low. The desert air turned cool, and smelled of dust and warm stone.

[PAUSE 10 SECONDS]

Then God spoke to Abram in a vision. "Don't be afraid, Abram. I am your shield."

[PAUSE 10 SECONDS]

And God brought him outside, into the open night.

[PAUSE 8 SECONDS]

Imagine stepping out of the tent with him. The sand is cool under your feet. Above you, the whole sky is open, with no city lights, no clouds, nothing between you and the stars.

[PAUSE 12 SECONDS]

There are so many. The bright ones, and the faint ones behind them, and the soft river of light that runs right across the sky.

[PAUSE 12 SECONDS]

God said, "Look up at the sky, and count the stars, if you can." And then He said, "So shall your offspring be."

[PAUSE 12 SECONDS]

Abram looked up. He couldn't count them. Nobody could.

[PAUSE 10 SECONDS]

And Abram believed God. The story says that God counted his trust as righteousness.

[PAUSE 12 SECONDS]

He didn't have the answer in his hands yet. He only had a promise, and a sky full of stars. But that night, it was enough.

[PAUSE 12 SECONDS]

Maybe you're waiting for something too. Something that hasn't come yet. You don't have to solve it tonight.

[PAUSE 12 SECONDS]

Just look up, in your mind, at that wide night sky. The same God who named every star knows your name, and holds what you're waiting for.

[PAUSE 15 SECONDS]

Abram went back into the tent, and lay down on his mat. The fire glowed red. The sheep breathed slowly in the dark.

[PAUSE 15 SECONDS]

Let yourself lie down too. Heavy. Warm. The stars are still there, turning slowly above the tent.

[PAUSE 20 SECONDS]

One star. Then another. Then another. You don't have to count them. Just rest under them.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("story_emmaus_road", "The Road to Emmaus", "Two tired travelers, a stranger and bread broken at evening",
        SanctuaryMoment.SLEEP, Soundscape.STREAM, SceneKind.DUSK, """
Welcome. Settle in. This story is here to carry you toward sleep, and you can let go of it whenever you like.

[PAUSE 5 SECONDS]

Let your body rest heavy on the bed. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let the breath go back to its own pace now.

[PAUSE 8 SECONDS]

It was the afternoon of the third day after Jesus died. Two of His friends were walking home from Jerusalem, to a village called Emmaus, about seven miles away.

[PAUSE 8 SECONDS]

Their hearts were heavy. They had hoped Jesus was the one who would set everything right. And now, it seemed, it was all over.

[PAUSE 10 SECONDS]

The road was dusty and quiet. Olive trees stood along the hillsides. The sun was getting lower, and their shadows grew long in front of them.

[PAUSE 10 SECONDS]

As they walked and talked, a stranger came up and walked beside them. He asked, "What are you talking about?"

[PAUSE 8 SECONDS]

They stopped, sad faced. "Are you the only one who doesn't know what's happened?" And they told him everything. About Jesus, and the cross, and the women who said the tomb was empty.

[PAUSE 10 SECONDS]

The stranger listened. And then, as they walked on, he began to explain the Scriptures to them. From Moses, and all the prophets, the things written about the Messiah.

[PAUSE 12 SECONDS]

The miles went by without them noticing. The road rose and fell. A breeze moved through the grass. Something in their hearts began to feel warm.

[PAUSE 12 SECONDS]

When they reached Emmaus, the sun was nearly down. The stranger acted as if he was going on. But they said, "Stay with us. It's almost evening, and the day is nearly over."

[PAUSE 12 SECONDS]

So he went in with them. The little house was dim and cool. Someone lit a lamp. They sat down to eat.

[PAUSE 12 SECONDS]

The stranger took the bread. He gave thanks, and broke it, and gave it to them.

[PAUSE 12 SECONDS]

And their eyes were opened. It was Jesus. And then, He was gone from their sight.

[PAUSE 12 SECONDS]

They looked at each other. "Weren't our hearts burning within us, while He talked with us on the road?"

[PAUSE 15 SECONDS]

He had been with them the whole way. Even when they didn't know it. Even when they were sad.

[PAUSE 15 SECONDS]

Maybe today felt like a long, heavy road. He has been walking beside you, too.

[PAUSE 15 SECONDS]

The lamp glows softly. The bread is broken on the table. Outside, the evening is quiet and blue.

[PAUSE 20 SECONDS]

Stay with us, Lord. It's evening, and the day is nearly over.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("story_lydia_river", "By the River with Lydia", "A quiet riverbank, a circle of women and an open heart",
        SanctuaryMoment.SLEEP, Soundscape.STREAM, SceneKind.STREAM, """
Welcome. Let's slow down together. This story is gentle, and you can drift off at any point.

[PAUSE 5 SECONDS]

Let your hands rest. Let your jaw soften. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now just let the breath come and go.

[PAUSE 8 SECONDS]

In the city of Philippi, there was a river that ran just outside the city gate. Its water was clear and slow, and willow trees bent over its banks.

[PAUSE 10 SECONDS]

On the Sabbath day, some women used to gather there to pray. They sat on the grass, by the water, away from the noise of the market.

[PAUSE 10 SECONDS]

One of them was Lydia. She was a businesswoman, a seller of purple cloth, the finest and most costly dye there was. She worked hard all week. But on the Sabbath, she came to the river to worship God.

[PAUSE 12 SECONDS]

Imagine sitting there with her. The grass is soft and a little damp. The river murmurs over the stones. A bird calls from the trees on the other side.

[PAUSE 12 SECONDS]

That day, some travelers came out through the gate. Paul, and his friends. They had come a long way. They sat down with the women, and began to talk.

[PAUSE 12 SECONDS]

Paul spoke about Jesus. And as Lydia listened, the Bible says, the Lord opened her heart.

[PAUSE 12 SECONDS]

There was no thunder. No great crowd. Just a quiet riverbank, and a heart opening, the way a flower opens in the morning.

[PAUSE 15 SECONDS]

Lydia was baptized there, in that clear, slow river, with her whole household.

[PAUSE 12 SECONDS]

And then she said to Paul and his friends, "If you think I'm faithful to the Lord, come and stay at my house." And she wouldn't take no for an answer.

[PAUSE 12 SECONDS]

So they walked back through the gate, to her home. There was water to wash their dusty feet. Bread, and oil, and a quiet room to rest in.

[PAUSE 15 SECONDS]

God doesn't always come in loud ways. Sometimes He comes like a river. Steady, and quiet, and always moving.

[PAUSE 15 SECONDS]

Let your heart be open tonight, like Lydia's. You don't have to do anything. Just rest, and let Him be near.

[PAUSE 15 SECONDS]

The river keeps flowing in the dark. Over the stones. Under the willows. Slow, and steady, and quiet.

The willows sway a little in the night breeze. Their long branches trail in the water.

[PAUSE 15 SECONDS]

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("story_little_room", "A Little Room on the Roof", "A kind woman makes a resting place for a tired prophet",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Get comfortable, and let the day begin to drift away. This is a story about a room made for rest.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breathing settle into its own gentle pace.

[PAUSE 8 SECONDS]

In the town of Shunem, there lived a woman and her husband. Their house stood by the road, and travelers often passed by.

[PAUSE 8 SECONDS]

One of those travelers was the prophet Elisha. He walked from town to town, and whenever he came through Shunem, the woman invited him in for a meal.

[PAUSE 10 SECONDS]

After a while, she said to her husband, "This man who passes by is a holy man of God. Let's make a little room for him, on the roof."

[PAUSE 10 SECONDS]

So they built it. A small room, with walls of plastered stone, up where the evening breeze could reach.

[PAUSE 10 SECONDS]

They put in a bed. A table. A chair. And a lamp.

[PAUSE 10 SECONDS]

Nothing grand. Just everything a tired person needs. A place to lie down, a place to sit, and a little light.

[PAUSE 12 SECONDS]

The next time Elisha came, he climbed the stairs, and found the room waiting. Imagine his surprise. A door that closes. A bed, made up, just for him.

[PAUSE 12 SECONDS]

He set down his staff. He took off his sandals, dusty from the road. He sat on the edge of the bed, and felt the weight of the day leave his shoulders.

[PAUSE 15 SECONDS]

Outside, the town was settling for the night. A dog barked once, far away. A neighbor's door closed. The sky above the roof turned deep blue, and then black, and the stars came out.

[PAUSE 15 SECONDS]

Elisha lit the lamp, and its small flame threw warm light on the walls.

[PAUSE 12 SECONDS]

Then he lay down. The bed was soft. The room was cool. And he slept.

[PAUSE 15 SECONDS]

God cared for His prophet through a kind woman who noticed he was tired. He still cares for His people that way. Through a meal, a kind word, a place to rest.

[PAUSE 15 SECONDS]

Tonight, your room is that room. A bed. A quiet place. Everything you need for now.

[PAUSE 15 SECONDS]

Set down whatever you carried today, the way Elisha set down his staff. You don't need it until morning.

[PAUSE 15 SECONDS]

The lamp is low. The breeze is cool. The stars are out over the roof.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("story_wise_men_journey", "The Wise Men's Long Journey", "Camels, quiet deserts and a star that led the way",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Settle into your bed. Tonight's story is a long, slow journey, and you're welcome to fall asleep anywhere along the way.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breath slow down on its own now, like a traveler at the end of a long day.

[PAUSE 8 SECONDS]

Far in the east, there were wise men who studied the stars. Night after night, they watched the sky, the way a farmer watches the weather.

[PAUSE 10 SECONDS]

And one night, they saw a star they had never seen before. They believed it meant a king had been born, a king of the Jews. And they decided to go and find Him.

[PAUSE 10 SECONDS]

So they packed for a long journey. Water skins. Bread and dates. Warm blankets for the cold desert nights. And gifts, carefully wrapped. Gold. Frankincense. Myrrh.

[PAUSE 12 SECONDS]

They set out on camels. The camels walked slowly, with their long, rolling steps. Sway, and sway. Sway, and sway.

[PAUSE 12 SECONDS]

The days were long and bright. The desert stretched out, gold and quiet, with low hills far away.

[PAUSE 12 SECONDS]

And the nights. The nights were cold and clear. They made camp, and lit a small fire, and wrapped themselves in blankets. The camels knelt down in the sand and closed their eyes.

[PAUSE 15 SECONDS]

Above them, the stars came out by the thousands. And they looked for their star, and there it was.

[PAUSE 15 SECONDS]

Days became weeks. They crossed rivers. They passed through towns where people stared at their fine clothes and tall camels. And on they went.

[PAUSE 15 SECONDS]

At last, they came to Jerusalem, and asked, "Where is the one who has been born king of the Jews?" They were told to go to Bethlehem.

[PAUSE 12 SECONDS]

So they set out again, in the evening. And the star went ahead of them, and stopped over the place where the child was.

[PAUSE 12 SECONDS]

When they saw it, the Bible says, they rejoiced with exceedingly great joy.

[PAUSE 12 SECONDS]

They went into the house, and saw the child with Mary, His mother. And they knelt, and worshipped Him, and opened their treasures.

[PAUSE 15 SECONDS]

All that long way, all those cold nights, had led them here. To a child, in a small house, in a small town.

[PAUSE 15 SECONDS]

That night, they slept in Bethlehem. And God warned them in a dream to go home by another road. So in the morning, they did.

[PAUSE 15 SECONDS]

Let yourself rest now, like the travelers at the end of their road. The camels are kneeling. The fire is low. The star is shining, still and bright.

[PAUSE 20 SECONDS]

Sway, and sway. The long journey is over for tonight.

[PAUSE 25 SECONDS]

Goodnight.
"""),
)

// ── Wellness sleep stories ────────────────────────────────────────────────────

internal val MORE_CALM_SLEEP_STORIES: List<SanctuaryJourney> = listOf(
    extra("cstory_harbor_rain", "Rain on the Harbor", "A small boat, a covered deck and rain on the water",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.RAIN, """
Welcome. This is a story for falling asleep. There's nothing to remember and nothing to do. Just listen, and let go whenever you're ready.

[PAUSE 5 SECONDS]

Let your body settle. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let the breath find its own pace.

[PAUSE 8 SECONDS]

You're in a small fishing harbor, at the end of the day. The boats are tied up for the night, rocking gently at their moorings.

[PAUSE 10 SECONDS]

One of them is yours. A little wooden boat, with a covered cabin at the back, just big enough for one person to lie down.

[PAUSE 10 SECONDS]

The sky has turned grey and soft. And now the rain begins. Lightly at first. A few drops on the wooden roof above you.

[PAUSE 12 SECONDS]

Then a little more. A gentle, steady pattering, all over the cabin roof, and all over the water outside.

[PAUSE 12 SECONDS]

You're warm and dry inside. There's a thick blanket, and a small lamp, and a round window beside you, misted with rain.

[PAUSE 12 SECONDS]

Through the window, you can see the harbor lights, blurred and golden. The other boats, rocking. The stone wall of the harbor, dark and wet and shining.

[PAUSE 15 SECONDS]

The boat moves slowly under you. Up, and down. A slow rise, and a slow fall. Like breathing.

[PAUSE 15 SECONDS]

The ropes creak softly. Somewhere, a wind chime turns. The water laps against the hull, a small, patient sound.

[PAUSE 15 SECONDS]

There's nowhere to go tonight. The sea is calm inside the harbor wall. The boat is safely tied. Nothing needs you until morning.

[PAUSE 15 SECONDS]

Notice how heavy your body is, resting on the blanket. Let it be heavier still, like the boat settling low in the water.

[PAUSE 15 SECONDS]

The rain keeps falling. Steady. Soft. On the roof, on the deck, on the dark water.

[PAUSE 20 SECONDS]

The lamp flickers, and you turn it down. Now there's only the grey light at the window, and the sound of the rain.

[PAUSE 20 SECONDS]

Up, and down. The boat rocks. The rain falls. And you rest.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("cstory_greenhouse", "The Greenhouse at Night", "Warm glass, green leaves and rain you can hear but not feel",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.FOREST, """
Welcome. Let's slow everything down. This story is quiet, and you can drift off at any point.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breathing settle.

[PAUSE 8 SECONDS]

At the bottom of an old garden, there's a greenhouse. Its glass panes are old and slightly wavy, and its white frame is a little worn.

[PAUSE 10 SECONDS]

It's evening, and you walk down the garden path toward it. The air outside is cool. The first drops of rain are falling.

[PAUSE 10 SECONDS]

You open the door, and step inside, and close it behind you. Immediately, it's warmer. The air is soft and still, and smells of damp soil and green leaves.

[PAUSE 12 SECONDS]

There's a wooden bench along one wall, with a folded blanket on it. You sit down, and then you lie down, and pull the blanket over you.

[PAUSE 12 SECONDS]

Above you, through the glass roof, the sky is dark grey. The rain begins in earnest now. You can hear every drop, tapping on the glass. But you're perfectly dry.

[PAUSE 15 SECONDS]

All around you are plants. Tall tomato vines, tied to their stakes. Pots of herbs. Basil, and mint, and rosemary. A big fern, its long fronds curling.

[PAUSE 15 SECONDS]

A small lantern hangs from a hook, glowing amber. Its light catches the raindrops on the glass, so they shine like tiny beads.

[PAUSE 15 SECONDS]

The plants are resting too. They've spent all day turning toward the light. Now they're still. Growing slowly, quietly, in the dark.

[PAUSE 15 SECONDS]

Rest is when growing happens. For plants, and for people.

[PAUSE 15 SECONDS]

The rain changes, a little louder, then softer again. It runs down the glass in thin, wandering lines.

[PAUSE 15 SECONDS]

Let your body get heavy on the bench. Warm under the blanket. Your breath slow, like the green, sleeping leaves.

[PAUSE 20 SECONDS]

Tap, tap, on the glass. The lantern glows. The garden sleeps.

Somewhere outside, a gutter trickles, a slow and steady sound. The tomato leaves give off their warm, green smell.

[PAUSE 15 SECONDS]

Your breathing has slowed to match the rain. In, and out. Easy and unhurried.

[PAUSE 15 SECONDS]

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("cstory_mountain_lodge", "The Mountain Lodge", "A wooden lodge, a crackling fire and snow on the peaks",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.MOUNTAIN, """
Welcome. Get comfortable, and let this story take you somewhere quiet and high. You don't have to stay awake for the end.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath slow down by itself.

[PAUSE 8 SECONDS]

You've spent the day walking in the mountains. Your legs are pleasantly tired, the good kind of tired that comes from fresh air and long trails.

[PAUSE 10 SECONDS]

As the sun goes down, you reach a wooden lodge, built of thick, dark logs, with smoke curling from its stone chimney.

[PAUSE 10 SECONDS]

Inside, it's warm. A fire is burning in a wide stone fireplace. There are deep chairs, and woolen rugs, and a window looking out at the peaks.

[PAUSE 12 SECONDS]

You take off your boots, and put on thick socks, and sink into a chair by the fire. Someone has left a mug of something warm on the little table beside you.

[PAUSE 12 SECONDS]

Outside, the mountains are turning pink in the last light. The snow on the highest peaks glows, then fades to blue, then silver, as the moon rises.

[PAUSE 15 SECONDS]

The fire crackles. A log shifts and settles, sending up a little shower of sparks.

[PAUSE 15 SECONDS]

After a while, you climb the wooden stairs to a small room under the eaves. The bed has a heavy quilt, and a pillow that smells of cedar.

[PAUSE 12 SECONDS]

You climb in. The sheets are cool at first, then warm. The quilt is heavy, pressing you gently down.

[PAUSE 15 SECONDS]

Through the little window, you can see the stars. Up here, there are so many of them. And the dark shape of the mountains, solid and still.

[PAUSE 15 SECONDS]

The mountains have stood there for thousands of years. Through every storm and every season. They're not going anywhere tonight.

[PAUSE 15 SECONDS]

You can be still like them. Solid. Heavy. Unhurried.

[PAUSE 15 SECONDS]

Downstairs, the fire burns low, a soft orange glow. The lodge creaks gently, settling in the cold night air.

[PAUSE 20 SECONDS]

Your tired legs rest. Your breathing slows. The mountains keep watch.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("cstory_bookshop", "The Bookshop After Closing", "Lamplight, old books and a quiet street outside",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.DUSK, """
Welcome. This is a quiet story for a quiet night. Let it carry you toward sleep, and let go whenever you like.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breath settle on its own.

[PAUSE 8 SECONDS]

On a narrow street in an old town, there's a small bookshop. It's just after closing time. The sign on the door has been turned to Closed, and the street outside is wet with evening rain.

[PAUSE 10 SECONDS]

You're the one who looks after this shop. And tonight, you've decided to stay a while after closing, in the quiet.

[PAUSE 10 SECONDS]

You turn off the bright overhead lights, and leave on just one lamp. It has a green glass shade, and it makes a warm circle of light on the old wooden counter.

[PAUSE 12 SECONDS]

All around you are shelves of books, floor to ceiling. Their spines are faded red, and blue, and gold. The whole room smells of paper, and dust, and a little bit of rain.

[PAUSE 12 SECONDS]

In the back corner, there's a deep, worn armchair. You sit down in it, and pull a soft blanket over your knees.

[PAUSE 12 SECONDS]

Outside the window, the streetlamps glow. Now and then, someone walks past under an umbrella, footsteps tapping on the wet stones, and then fading away.

[PAUSE 15 SECONDS]

You pick up a book, but you don't really read it. You just hold it, and turn the pages slowly, and listen to the rain.

[PAUSE 15 SECONDS]

An old clock on the wall ticks. Slow and steady. Tick. Tock.

[PAUSE 15 SECONDS]

The rain runs down the window glass. The lamp hums faintly. The shop is full of stories, all resting quietly on their shelves.

[PAUSE 15 SECONDS]

Your eyelids are getting heavy. The book rests on your lap. Your head leans back into the soft chair.

[PAUSE 15 SECONDS]

There's nothing to finish tonight. Every story here will still be waiting tomorrow.

[PAUSE 20 SECONDS]

Tick. Tock. The rain falls. The lamp glows. And you rest.

A car passes slowly outside, its headlights sweeping across the ceiling, then gone.

[PAUSE 15 SECONDS]

The radiator ticks as it cools. The smell of old paper is warm and familiar.

[PAUSE 15 SECONDS]

[PAUSE 25 SECONDS]

Goodnight.
"""),
)

// ── Night prayers ─────────────────────────────────────────────────────────────

internal val MORE_NIGHT_PRAYERS: List<SanctuaryJourney> = listOf(
    extra("night_into_your_hands", "Into Your Hands", "Handing God your spirit for the night, with Psalm 31:5",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Let's close the day with God. Lie down comfortably, and let your whole body be still.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

There's a short prayer in Psalm thirty-one that people have prayed at night for thousands of years. "Into your hand I commit my spirit. You redeem me, O Lord, God of truth."

[PAUSE 10 SECONDS]

Jesus prayed those words on the cross. And many Christians still pray them, last thing at night, as they fall asleep.

[PAUSE 10 SECONDS]

Sleep is a kind of letting go. We can't keep watch over ourselves while we're sleeping. We have to trust someone else with the night.

[PAUSE 10 SECONDS]

So let's give it to Him. Start with your body. Open your hands, palms up, if you like. Lord, into your hands, I give my body. My tired muscles. My aching places. Hold them tonight.

[PAUSE 15 SECONDS]

Into your hands, I give my mind. The thoughts that keep going around. The things I didn't finish. The worries about tomorrow.

[PAUSE 15 SECONDS]

Into your hands, I give the people I love. You know each one. You know what they need tonight better than I do.

[PAUSE 15 SECONDS]

Into your hands, I give this day. What went well, and what didn't. What I'm thankful for, and what I'm sorry for.

[PAUSE 15 SECONDS]

And into your hands, I give my spirit. All of me. Keep me through the night.

[PAUSE 12 SECONDS]

You redeem me, O Lord, God of truth. Nothing I did today changes that. Nothing I didn't do changes that.

[PAUSE 15 SECONDS]

Let's breathe the prayer slowly. Breathe in. Into your hands. Breathe out. I commit my spirit.

[PAUSE 12 SECONDS]

Into your hands.

[PAUSE 10 SECONDS]

I commit my spirit.

[PAUSE 15 SECONDS]

Rest now. You've given it all to Him. Your hands are empty, and His are full.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("night_family_blessing", "A Blessing for My Family", "Praying over the people you love before you sleep",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Before you sleep, let's pray for the people you love. Get comfortable, and let your body rest.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Long ago, God gave Aaron a blessing to speak over His people. It's in the book of Numbers. "The Lord bless you and keep you. The Lord make His face shine on you and be gracious to you. The Lord turn His face toward you and give you peace."

[PAUSE 10 SECONDS]

Tonight, let's speak that blessing over your family, one person at a time.

[PAUSE 8 SECONDS]

Bring to mind the first person. Maybe someone in the house with you right now. Maybe someone far away. See their face.

[PAUSE 10 SECONDS]

Lord, bless them, and keep them. Make your face shine on them. Give them peace tonight.

[PAUSE 15 SECONDS]

Now bring to mind someone else. Maybe a child, or a parent, or a brother or sister. See them sleeping, or getting ready for bed.

[PAUSE 10 SECONDS]

Lord, bless them, and keep them. Be gracious to them. Give them peace.

[PAUSE 15 SECONDS]

Is there someone you're worried about? Someone who's struggling, or sick, or far from you, or far from God?

[PAUSE 10 SECONDS]

Lord, you love them even more than I do. Turn your face toward them. Keep them safe tonight. Give them peace.

[PAUSE 15 SECONDS]

Is there someone in your family you find hard to love right now? Someone you're upset with?

[PAUSE 10 SECONDS]

Lord, bless them too. And help me to forgive, and to love them the way you love me.

[PAUSE 15 SECONDS]

And Lord, bless me. Keep me. Make your face shine on me. Give me peace as I sleep.

[PAUSE 12 SECONDS]

Rest now, knowing that every person you named is held by God tonight. You don't have to keep watch over them. He does.

[PAUSE 15 SECONDS]

The Lord bless you, and keep you, and give you peace.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("night_anxious_heart", "When My Heart Is Anxious", "A night prayer for a racing heart, with Philippians 4",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.RAIN, """
Welcome. If your heart is racing tonight, or your mind won't settle, you're in the right place. Let's slow down together.

[PAUSE 5 SECONDS]

Put one hand on your chest, if you like, and feel it rise and fall. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 4]

The apostle Paul wrote from a prison cell, "Don't be anxious about anything, but in everything, by prayer and petition, with thanksgiving, let your requests be made known to God. And the peace of God, which transcends all understanding, will guard your hearts and your minds in Christ Jesus."

[PAUSE 12 SECONDS]

Anxiety isn't a sign that your faith has failed. Even Paul knew what it was to be troubled. And his answer wasn't "try harder." It was "pray."

[PAUSE 10 SECONDS]

So let's do what he said. First, tell God what's worrying you. Plainly, like talking to a friend. Name it, silently, now.

[PAUSE 20 SECONDS]

Now ask Him for what you need. Help with the problem. Wisdom for tomorrow. Courage. Or just sleep.

[PAUSE 20 SECONDS]

Now, with thanksgiving. Even in the middle of the worry, find one thing to thank Him for. Something small is fine. A warm bed. Someone who loves you. That you're breathing right now.

[PAUSE 20 SECONDS]

You've handed it over. And here's the promise. The peace of God will guard your heart and your mind. Like a soldier standing at a door, keeping watch through the night.

[PAUSE 15 SECONDS]

You don't have to feel peaceful for this to be true. Let Him stand guard while you rest.

[PAUSE 12 SECONDS]

Let's breathe slowly together. In, and a long, slow breath out.

[BREATHE CALM 4]

If a worry comes back, that's alright. Just say, "Lord, that's yours now," and let it go again.

[PAUSE 15 SECONDS]

If your anxiety is heavy most days, please talk to your doctor or someone you trust. That's also a way God helps.

[PAUSE 12 SECONDS]

For tonight, rest. His peace is standing guard.

[PAUSE 25 SECONDS]

Goodnight.
"""),
)

// ── Wellness wind-downs ───────────────────────────────────────────────────────

internal val MORE_CALM_WIND_DOWNS: List<SanctuaryJourney> = listOf(
    extra("cnight_heavy_warm", "Heavy and Warm", "A slow body scan that lets each part of you sink and soften",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.NIGHT, """
Welcome. Let's let your body fall asleep, one part at a time. Lie down on your back, or however you're most comfortable.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

We'll move slowly through your body. For each part, just notice it, and let it become heavy and warm.

[PAUSE 8 SECONDS]

Start with your feet. Notice your toes, the soles, your heels resting on the bed. Let them grow heavy. Let them feel warm, as if sunlight were resting on them.

[PAUSE 15 SECONDS]

Now your lower legs. Your calves, and your shins. Heavy and warm. Sinking into the mattress.

[PAUSE 15 SECONDS]

Your knees, and your thighs. Let the big muscles let go. Heavy. Warm.

[PAUSE 15 SECONDS]

Your hips, and your lower back. Let the bed hold all of that weight. You don't have to hold anything up.

[PAUSE 15 SECONDS]

Your belly. Let it be soft. Let it rise and fall with your breath, without any effort.

[PAUSE 15 SECONDS]

Your chest. Your upper back. Feel how your breath moves there, slow and easy. Heavy and warm.

[PAUSE 15 SECONDS]

Your hands. Your fingers. Let them uncurl. Your forearms, your elbows, your upper arms. Heavy, as if they were too heavy to lift.

[PAUSE 15 SECONDS]

Your shoulders. Let them drop down, away from your ears. Further than you think they can.

[PAUSE 15 SECONDS]

Your neck. The back of your head, resting on the pillow. Let the pillow take its weight completely.

[PAUSE 15 SECONDS]

Your face. Your jaw, let it go slack, your teeth slightly apart. Your cheeks. The little muscles around your eyes. Your forehead, smooth and wide.

[PAUSE 15 SECONDS]

Now feel your whole body at once. Heavy. Warm. Sinking. Held.

[PAUSE 20 SECONDS]

If your mind wanders, that's fine. Just come back to the feeling of weight, and warmth.

[PAUSE 20 SECONDS]

Heavy, and warm.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("cnight_waves_breath", "Breathing with the Waves", "Matching your breath to slow ocean waves",
        SanctuaryMoment.SLEEP, Soundscape.OCEAN, SceneKind.OCEAN, """
Welcome. Let's slow your breathing down by following the sea. Get comfortable, and close your eyes.

[PAUSE 5 SECONDS]

Listen to the waves for a moment. Each one comes in, and goes out. In, and out. They're in no hurry.

[PAUSE 10 SECONDS]

Let's breathe with them. As a wave comes in, breathe in. As it slides back out, breathe out, slowly, a little longer.

[BREATHE CALM 4]

Good. Keep going, at your own pace. In with the wave. Out with the wave.

[PAUSE 15 SECONDS]

Imagine you're lying on a warm beach at dusk. The sand holds your body. The sky is turning lilac, and then deep blue.

[PAUSE 15 SECONDS]

Each time you breathe out, imagine the wave carrying something away. A bit of tension from your shoulders. A thought from the day. Let the sea take it.

[PAUSE 15 SECONDS]

Breathe in, the wave rises. Breathe out, it carries something away.

[PAUSE 15 SECONDS]

The tension in your jaw. Let the wave take it.

[PAUSE 12 SECONDS]

The tightness in your chest. Let the wave take it.

[PAUSE 12 SECONDS]

The list of things to do tomorrow. Let the wave take it. It will bring it back in the morning, if you need it.

[PAUSE 15 SECONDS]

Your breath is slowing now, all by itself. Longer out-breaths. Slower waves.

[BREATHE CALM 3]

You don't have to count anymore. Just let the sea breathe for you. In, and out.

[PAUSE 20 SECONDS]

The waves keep coming, slow and steady, all night long.

[PAUSE 25 SECONDS]

Goodnight.
"""),
    extra("cnight_worry_shelf", "Putting Worries on a Shelf", "Setting each worry down somewhere safe until morning",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.RAIN, """
Welcome. If your mind is busy tonight, let's give your worries somewhere to go. Get comfortable, and close your eyes.

[PAUSE 5 SECONDS]

Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Imagine a quiet room with a wooden shelf along one wall. It's a strong, sturdy shelf. And on it are some small boxes with lids.

[PAUSE 10 SECONDS]

This shelf is where worries can wait overnight. They'll be safe there. Nothing will be lost. You can pick them up again in the morning, if you still need them.

[PAUSE 12 SECONDS]

What's the first thing on your mind? Something about work, or money, or a person, or tomorrow. Just name it, quietly.

[PAUSE 12 SECONDS]

Now imagine putting it in one of the boxes. Close the lid. Place the box on the shelf. It's there, and it's safe, and you don't have to hold it now.

[PAUSE 15 SECONDS]

Is there another one? Put that in a box too. Close the lid. On the shelf.

[PAUSE 15 SECONDS]

And another, if there is one. In a box. Lid closed. On the shelf.

[PAUSE 15 SECONDS]

If something keeps nagging, it might help to write it down on paper by your bed, then come back here. Writing it down tells your mind it won't be forgotten.

[PAUSE 15 SECONDS]

Now look at the shelf. All those boxes, lined up neatly. Waiting patiently until morning.

[PAUSE 12 SECONDS]

Turn away from the shelf. Walk out of the room, and close the door gently behind you.

[PAUSE 12 SECONDS]

Your hands are empty now. Your mind has a little more space.

[PAUSE 12 SECONDS]

Let's breathe slowly together. In, and a long, slow breath out.

[BREATHE CALM 3]

If a worry slips back in, that's okay. Just say, "Not now, I'll get you in the morning," and put it back on the shelf.

[PAUSE 20 SECONDS]

Rest now. Everything is where it should be.

[PAUSE 25 SECONDS]

Goodnight.
"""),
)
