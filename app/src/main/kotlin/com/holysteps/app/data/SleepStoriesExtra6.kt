package com.holysteps.app.data

// Bible sleep stories 22-33 and kids' Bible stories 18-29 (December 2026), read by Grace.
// tools/sleep2json.py (iPhone repo) picks these up like the other SleepStories*.kt lists.

private fun story6(id: String, title: String, subtitle: String, moment: SanctuaryMoment, sound: Soundscape, scene: SceneKind, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = moment, script = storyPauses(script.trimIndent()),
        soundscape = sound, scene = scene, breath = if (moment == SanctuaryMoment.KIDS) BreathPattern.CALM else BreathPattern.SLEEP)

internal val MORE4_BIBLE_SLEEP_STORIES: List<SanctuaryJourney> = listOf(

    story6("story_rebekah_well", "Rebekah at the Evening Well", "Kneeling camels, an evening well and a kind heart", SanctuaryMoment.SLEEP,
        Soundscape.NIGHT, SceneKind.DUSK, """
Welcome. Tonight's story begins at the hour when the heat of the day lets go and the evening air turns soft. You can drift off anywhere along the way.

[PAUSE 4 SECONDS]

Let your head sink into the pillow and let your shoulders fall. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breathing find its own slow, easy pace.

[PAUSE 4 SECONDS]

Long ago, an old servant of Abraham set out on a long journey with ten of his master's camels. He'd been sent to find a wife for Abraham's son Isaac, among Abraham's relatives in the faraway city of Nahor.

[PAUSE 5 SECONDS]

At last he reached the city. And the Bible says, "He made the camels kneel down outside the city by the well of water at the time of evening, the time that women go out to draw water."

[PAUSE 5 SECONDS]

Picture it with him. The camels sink down onto the warm ground with tired, rumbling sighs. The stone rim of the well is cool to the touch, and the western sky is turning gold.

[PAUSE 5 SECONDS]

He didn't know what to do, so he prayed for a simple sign. Let the young woman who offers water to me, and to my camels too, be the one.

[PAUSE 5 SECONDS]

Before he'd even finished praying, a young woman named Rebekah came out of the city with a pitcher on her shoulder. She went down to the spring, filled it, and came back up.

[PAUSE 5 SECONDS]

The servant hurried to meet her and asked for a little water. And she said, "Drink, my lord." Then she said, "I will also draw for your camels, until they have finished drinking."

[PAUSE 6 SECONDS]

Ten thirsty camels drink a great deal of water. But Rebekah went back and forth to the well, again and again, while the light faded and the first star came out.

[PAUSE 6 SECONDS]

When the camels had finished, he learned she was Abraham's own family. And the old man bowed his head right there by the well and worshiped God, who'd led him all the way.

[PAUSE 6 SECONDS]

A few days later, Rebekah's family asked if she'd go with him, and she answered simply, "I will go." So she rode away on one of those same camels, toward a home she'd never seen.

[PAUSE 6 SECONDS]

Far away, on the evening she arrived, Isaac was still missing his mother, Sarah. The Bible says, "Isaac went out to meditate in the field at the evening." He looked up, and there were camels coming. He brought Rebekah into his mother's tent, and he loved her, and he was comforted.

[PAUSE 6 SECONDS]

Little kindnesses at the end of a long day are often the very place where God is working. A cup of water. A trough filled one more time.

[PAUSE 7 SECONDS]

The well is quiet now. The camels are kneeling in the dark, breathing slowly. The field where Isaac walked is silver under the moon.

[PAUSE 7 SECONDS]

God led a tired traveler to the right place at the right hour, and He's leading you too, even while you sleep.

[PAUSE 8 SECONDS]

Rest now. Goodnight.
"""
    ),

    story6("story_hagar_well", "Hagar and the Hidden Well", "A mother, a thirsty boy and water in the wilderness", SanctuaryMoment.SLEEP,
        Soundscape.STREAM, SceneKind.DUSK, """
Welcome. This story is for anyone who's felt alone or unseen. Let it carry you gently, and let go of it whenever sleep comes.

[PAUSE 4 SECONDS]

Let your body grow heavy on the bed. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath come and go on its own.

[PAUSE 4 SECONDS]

Hagar was an Egyptian woman who served in Abraham's household. Years before, when she was carrying her son, she'd run away into the wilderness, and the angel of the Lord had found her beside a spring of water. That day she gave the Lord a name. She said, "You are a God who sees."

[PAUSE 5 SECONDS]

Now her son Ishmael was a growing boy, and things in Abraham's tents had become hard. Early one morning, Abraham rose and gave Hagar bread and a skin of water, set it on her shoulder, and sent her and the boy away.

[PAUSE 5 SECONDS]

She wandered out into the wilderness of Beersheba, a wide, pale country of stones and low shrubs, where the sun beats down all day.

[PAUSE 5 SECONDS]

After a while, the water in the skin ran out. Hagar laid her boy down in the shade of one of the shrubs, where it was a little cooler. Then she went and sat down a good way off, about as far as a bow can shoot. She was so afraid for him that she couldn't bear to watch. She lifted up her voice, and she wept.

[PAUSE 6 SECONDS]

If you've ever sat with a fear too big to look at, you know a little of how she felt.

[PAUSE 5 SECONDS]

But here's what the Bible says next. "God heard the voice of the boy." Not only the loud cries of his mother, but the small, tired voice under the shrub.

[PAUSE 5 SECONDS]

And the angel of God called to Hagar out of the sky. "What troubles you, Hagar? Don't be afraid. For God has heard the voice of the boy where he is."

[PAUSE 6 SECONDS]

Where he is. Not somewhere better. Not after things were fixed. Right there, under a dusty shrub in the wilderness, God heard him.

[PAUSE 6 SECONDS]

Then, the Bible says, "God opened her eyes, and she saw a well of water." She ran to it, filled the skin until it was heavy and cool, and gave her son a long drink.

[PAUSE 6 SECONDS]

Imagine the evening that came after. The heat fading from the stones. The sky over the wilderness turning rose, and then deep blue. Hagar sitting by the well with her boy's head in her lap, listening to the water and to his slow, steady breathing.

[PAUSE 6 SECONDS]

The Bible says simply, "God was with the boy, and he grew."

[PAUSE 6 SECONDS]

The God who sees is also the God who hears. He hears the prayers you say out loud, and the ones you can't find words for. He hears you right where you are tonight.

[PAUSE 7 SECONDS]

The stars come out over the wilderness. The well is full. The boy is sleeping, and his mother can rest at last.

[PAUSE 8 SECONDS]

Sleep now. You are seen, and you are heard. Goodnight.
"""
    ),

    story6("story_hannah_prayer", "Hannah's Quiet Prayer", "A lamp in Shiloh, a whispered prayer and a lighter heart", SanctuaryMoment.SLEEP,
        Soundscape.SANCTUARY, SceneKind.NIGHT, """
Welcome. Tonight's story is for anyone carrying something heavy to bed. You don't have to hold it all night. Let's set it down together, slowly.

[PAUSE 4 SECONDS]

Let your jaw soften and your shoulders drop. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breathing settle into its own gentle rhythm.

[PAUSE 4 SECONDS]

Long ago, in the hill country of Ephraim, there lived a man named Elkanah and his wife Hannah. Every year they traveled up to Shiloh, where the house of the Lord stood, to worship and to offer sacrifices.

[PAUSE 5 SECONDS]

Hannah loved God, but she carried a sorrow that went with her everywhere. She longed for a child, and none had come. Elkanah's other wife had children, and year after year she provoked Hannah, until Hannah wept and couldn't eat.

[PAUSE 5 SECONDS]

Elkanah loved her. Once he asked her gently, "Hannah, why do you weep? Why don't you eat? Why is your heart grieved?" But some sorrows are too deep for even the kindest words to reach.

[PAUSE 6 SECONDS]

One evening in Shiloh, after the family meal was over, Hannah got up quietly and went to the house of the Lord. The old priest Eli was sitting on his seat by the doorpost. The courtyard was growing dim, and the lamps inside glowed softly against the stone.

[PAUSE 6 SECONDS]

Hannah stood before the Lord, and she prayed, weeping as she prayed. She poured out everything she'd been holding for years. She asked God to look at her sorrow, and to remember her, and not to forget her.

[PAUSE 6 SECONDS]

She didn't pray out loud. Her lips moved, but no sound came. It was a prayer from the deepest place in her heart, the kind that doesn't need a voice.

[PAUSE 6 SECONDS]

Eli watched her and misunderstood. He thought she'd been drinking. But Hannah answered him softly. She told him she was a woman of a sorrowful spirit, and she said, "I poured out my soul before the Lord."

[PAUSE 5 SECONDS]

Then Eli understood. He said, "Go in peace; and may the God of Israel grant your petition that you have asked of him."

[PAUSE 6 SECONDS]

And the Bible says the woman went her way and ate, and her face wasn't sad anymore. Nothing had changed yet. There was no baby in her arms. But she'd given her sorrow to God, and she'd been sent away in peace.

[PAUSE 6 SECONDS]

Early the next morning, the family worshiped the Lord together and walked home to Ramah. And in time, the Lord remembered Hannah, and she had a son. She named him Samuel, because she had asked him of the Lord.

[PAUSE 6 SECONDS]

Maybe you're carrying a prayer like hers, something you've asked for so long that it hurts to ask again. Not every prayer is answered the way Hannah's was, or as soon as we'd like. But every prayer is heard, even the ones with no words, and you can go your way in peace tonight, just as she did.

[PAUSE 7 SECONDS]

The lamps of Shiloh burn low. The hills are dark and still. Hannah's face is peaceful as she sleeps.

[PAUSE 8 SECONDS]

Go in peace. Rest now, and goodnight.
"""
    ),

    story6("story_kings_table", "A Seat at the King's Table", "A king's kindness, and a place set just for him", SanctuaryMoment.SLEEP,
        Soundscape.RAIN, SceneKind.RAIN, """
Welcome. Tonight's story is about a kindness that came looking for someone who thought he'd been forgotten. Settle in, and let it find you too.

[PAUSE 4 SECONDS]

Let your body be heavy and warm. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath slow down all on its own.

[PAUSE 4 SECONDS]

When David became king, there was someone he couldn't stop thinking about. Jonathan, King Saul's son and David's dearest friend, had died years before. And one day David asked, "Is there yet any who is left of Saul's house, that I may show him kindness for Jonathan's sake?"

[PAUSE 5 SECONDS]

A servant named Ziba knew the answer. Jonathan had a son named Mephibosheth. When he was only five years old, terrible news had come, and his nurse had picked him up and fled. As she hurried, he fell, and ever since, he'd been lame in both his feet.

[PAUSE 5 SECONDS]

Now he was grown, living in someone else's house in a faraway place called Lo Debar, on the edge of things. He may well have thought the world had forgotten him.

[PAUSE 6 SECONDS]

But the king sent for him. Imagine the slow journey up to Jerusalem, the high gates of the city, the long hallway of the palace, and his heart pounding all the way.

[PAUSE 5 SECONDS]

When he came before David, Mephibosheth fell on his face and bowed low, not knowing what to expect. David said his name. "Mephibosheth?" And he answered, "Behold, your servant!"

[PAUSE 5 SECONDS]

Then the king said, "Don't be afraid, for I will surely show you kindness for Jonathan your father's sake, and will restore to you all the land of Saul your father. You will eat bread at my table continually."

[PAUSE 6 SECONDS]

Mephibosheth bowed again. He couldn't understand why a king would look kindly on someone like him. But David had already decided. The family land was given back, servants would farm it for him, and every evening there'd be a place for him at the king's own table.

[PAUSE 6 SECONDS]

Picture one of those evenings. Rain falling softly on the flat roofs of Jerusalem. Inside, lamps glowing along a long table. Bread, and oil, and the voices of the king's sons. And among them all, Mephibosheth, in his own seat, close to the king.

[PAUSE 6 SECONDS]

The Bible says, "So Mephibosheth ate at the king's table like one of the king's sons."

[PAUSE 6 SECONDS]

Like one of the sons. Not a guest who has to earn his place, and not a servant waiting by the wall. Family.

[PAUSE 6 SECONDS]

Maybe you've felt like Mephibosheth. Left out at the edge of things, or carrying an old hurt, or sure you don't belong at the table. God's kindness came looking for you too, and He's set a place with your name on it.

[PAUSE 6 SECONDS]

You don't have to earn it. You don't have to be impressive. You only have to come when He calls.

[PAUSE 7 SECONDS]

The rain is soft on the roof. The lamps burn low. The meal is over, and the king's house is settling down to sleep.

[PAUSE 8 SECONDS]

You're welcome here. Rest now. Goodnight.
"""
    ),

    story6("story_solomon_dream", "Solomon's Dream at Gibeon", "A young king asks God for an understanding heart", SanctuaryMoment.SLEEP,
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight's story is about a dream, and about a young man who didn't feel ready for what was in front of him. Let it carry you toward your own quiet sleep.

[PAUSE 4 SECONDS]

Let your head rest heavy on the pillow. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breathing grow slow and easy.

[PAUSE 4 SECONDS]

Solomon was young when he became king of Israel. His father David had been a great king, a warrior and a poet, loved by the people. And now the whole kingdom was looking at Solomon.

[PAUSE 5 SECONDS]

Solomon loved the Lord. One day he traveled to Gibeon, a hilltop town a few miles from Jerusalem, where there was a great place of worship. There he offered a thousand offerings on the altar, and the smoke rose all day into the sky.

[PAUSE 5 SECONDS]

By evening the work was done. The fires on the altar burned down to embers. The crowds went back to their tents. The air smelled of smoke and cooling earth, and the stars came out over the hills.

[PAUSE 6 SECONDS]

Solomon lay down to sleep. And the Bible says that in Gibeon, the Lord appeared to Solomon in a dream by night. God said, "Ask for what I should give you."

[PAUSE 6 SECONDS]

Imagine being asked that. Anything at all. Solomon could have asked for a long life, or great riches, or victory over every enemy.

[PAUSE 5 SECONDS]

But first he remembered. He thanked God for the great loving kindness He'd shown his father David. And then he said something very honest. "I am just a little child. I don't know how to go out or come in."

[PAUSE 6 SECONDS]

He was a king, and he felt like a child. He didn't pretend to have it all together. He simply told God the truth.

[PAUSE 5 SECONDS]

And then he asked, "Give your servant therefore an understanding heart to judge your people, that I may discern between good and evil."

[PAUSE 6 SECONDS]

The Bible says this request pleased the Lord. God told Solomon that because he hadn't asked for riches or long life for himself, he'd be given a wise and understanding heart. And God gave him what he hadn't asked for too, both riches and honor.

[PAUSE 6 SECONDS]

Then, the Bible says, "Solomon awoke; and behold, it was a dream." The night was still around him. The embers glowed on the hill. But something had changed. He went back to Jerusalem, worshiped before the ark of the Lord, and made a feast for all his servants.

[PAUSE 6 SECONDS]

Maybe there's something in front of you that feels too big. A job, a family, a hard decision. You don't have to pretend you're ready. You can tell God, I'm just a little child here. And you can ask Him for an understanding heart.

[PAUSE 6 SECONDS]

He's glad when we ask. The Bible promises that He gives wisdom generously to anyone who asks Him for it.

[PAUSE 7 SECONDS]

The hills around Gibeon are quiet. The fires are low. Overhead the stars turn slowly, and the young king sleeps.

[PAUSE 8 SECONDS]

Sleep now, and let God hold tomorrow. Goodnight.
"""
    ),

    story6("story_temple_river", "The River from the Temple", "A river that grows deeper and heals all it touches", SanctuaryMoment.SLEEP,
        Soundscape.STREAM, SceneKind.STREAM, """
Welcome. Tonight we're going to walk into water, slowly, a little deeper with every step. It's a vision God gave the prophet Ezekiel, and it's full of quiet and healing.

[PAUSE 4 SECONDS]

Let your body sink into the bed, the way you'd sink into cool water. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath flow in and out, easy and slow.

[PAUSE 4 SECONDS]

Ezekiel was a priest who lived far from home, among God's people in exile in Babylon. Their temple lay in ruins, hundreds of miles away. But God gave Ezekiel visions of a temple made new, and in one of them, a man with a measuring line led him to its door.

[PAUSE 5 SECONDS]

There Ezekiel saw something wonderful. Water was coming out from under the threshold of the temple, flowing toward the east. Just a little at first. A clear, quiet trickle over the stones.

[PAUSE 5 SECONDS]

The man walked out eastward with the line in his hand, and he measured a thousand cubits, a little more than a quarter of a mile. Then he led Ezekiel through the water. It came up to his ankles. Cool, and clear, and moving gently over his feet.

[PAUSE 6 SECONDS]

He measured another thousand and led him through again. Now the water came up to his knees. He could feel it pressing softly against him, steady and kind.

[PAUSE 6 SECONDS]

Another thousand, and the water came up to his waist. The current was stronger now, but it wasn't frightening. It was alive.

[PAUSE 6 SECONDS]

Then one more thousand, and the Bible says, "it was a river that I could not pass through, for the waters had risen, waters to swim in, a river that could not be walked through."

[PAUSE 6 SECONDS]

Imagine letting go there. Your feet lifting off the bottom. The river holding you up and carrying you slowly along, the way this bed is holding you now.

[PAUSE 6 SECONDS]

Then the man brought Ezekiel back to the bank, and he looked around. Along both sides of the river stood trees, very many trees, green and full.

[PAUSE 5 SECONDS]

The man told him where the river was going. Down through the dry country and on toward the sea, and the waters there would be healed. Fish would swim where nothing had lived before, and fishermen would spread their nets along the shore. The Bible says, "everything will live wherever the river comes."

[PAUSE 6 SECONDS]

And the trees on its banks would never wither. They'd bear new fruit every single month. "Its fruit will be for food, and its leaf for healing."

[PAUSE 6 SECONDS]

That's what God's life is like. It starts small, almost too small to notice. It grows deeper the further you go. And everywhere it reaches, things come back to life.

[PAUSE 6 SECONDS]

Maybe part of you feels dry tonight, or tired, or bitter with old hurts. Let the river come there too. You don't have to swim hard. Just let it carry you.

[PAUSE 7 SECONDS]

The river runs on through the dark, wide and slow. The leaves rustle softly on both banks. The water hums over the stones.

[PAUSE 8 SECONDS]

Let it carry you into sleep. Goodnight.
"""
    ),

    story6("story_mary_elizabeth", "Mary Visits Elizabeth", "Two expectant mothers, a hill-country house and a song", SanctuaryMoment.SLEEP,
        Soundscape.NIGHT, SceneKind.MOUNTAIN, """
Welcome. Tonight we're going to a quiet house in the hill country, where two women shared a secret joy. Let yourself arrive there slowly.

[PAUSE 4 SECONDS]

Let your face soften and your hands go still. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breathing find its own slow, steady pace.

[PAUSE 4 SECONDS]

Mary was a young woman in the little town of Nazareth, when an angel came to tell her she'd have a son, and she'd call His name Jesus. And the angel told her something else. Her relative Elizabeth, who'd waited for a child all her life, was going to have a baby too.

[PAUSE 5 SECONDS]

So Mary got up and went with haste, the Bible says, into the hill country of Judah. It was a long journey south, days on foot, along rocky paths and through valleys of olive trees and terraced vineyards.

[PAUSE 5 SECONDS]

Elizabeth was old, and her husband Zacharias was a priest. In those months he couldn't speak at all, so theirs was a quiet house. When Mary came in and greeted Elizabeth, the sound of her voice carried through the rooms.

[PAUSE 6 SECONDS]

And the moment Elizabeth heard it, the baby leaped inside her. She was filled with the Holy Spirit, and she called out, "Blessed are you among women, and blessed is the fruit of your womb!"

[PAUSE 6 SECONDS]

Before Mary could explain anything, Elizabeth knew. "For behold, when the voice of your greeting came into my ears, the baby leaped in my womb for joy!"

[PAUSE 6 SECONDS]

Imagine the two of them in that doorway. The young one, tired from the road and full of questions. The older one, laughing and crying at once. Both of them carrying a promise far bigger than they were.

[PAUSE 6 SECONDS]

And Mary began to sing. "My soul magnifies the Lord. My spirit has rejoiced in God my Savior, for he has looked at the humble state of his servant."

[PAUSE 6 SECONDS]

She sang about a God who lifts up the lowly and fills the hungry with good things. A God whose mercy goes on for generations and generations.

[PAUSE 6 SECONDS]

The Bible says Mary stayed with Elizabeth about three months. Think of all those quiet evenings. Bread baking in the clay oven. Zacharias listening by the lamp. Two women talking softly late into the night, their hands resting on their growing babies, telling each other what God had done.

[PAUSE 6 SECONDS]

God didn't leave Mary to carry her promise alone. He gave her someone who understood. Maybe there's someone like that in your life, someone who listens and is glad with you. And if there isn't right now, God is with you, and He sees what you're carrying.

[PAUSE 7 SECONDS]

The lamps are low in the little house in the hills. A breeze moves through the olive trees outside. Two women sleep under one roof, peaceful and full of hope.

[PAUSE 7 SECONDS]

His mercy is for generations and generations. It's for you, too, tonight.

[PAUSE 8 SECONDS]

Rest now, and let your soul be quiet. Goodnight.
"""
    ),

    story6("story_simeon_anna", "Simeon and Anna in the Temple", "An old man's long wait, a baby and a prayer of peace", SanctuaryMoment.SLEEP,
        Soundscape.SANCTUARY, SceneKind.DAY, """
Welcome. Tonight's story belongs to two very old people who'd waited a long time, and to a prayer that people still pray at the end of the day. Let yourself rest in it.

[PAUSE 4 SECONDS]

Let your shoulders sink and your hands go loose. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath settle, soft and unhurried.

[PAUSE 4 SECONDS]

When Jesus was about six weeks old, Mary and Joseph carried Him up to the temple in Jerusalem to present Him to the Lord, just as the law said. They brought the offering of families who couldn't afford a lamb, a pair of turtledoves, or two young pigeons.

[PAUSE 5 SECONDS]

The temple courts were bright and busy. Sunlight on pale stone. The murmur of prayers, the soft cooing of doves, the shuffle of sandals on the steps. The smell of incense drifted across the courtyard, sweet and smoky.

[PAUSE 5 SECONDS]

In Jerusalem there was an old man named Simeon. He was righteous and devout, and he'd spent his life waiting for God to comfort His people. The Holy Spirit had shown him that he wouldn't die before he'd seen the Lord's Christ.

[PAUSE 5 SECONDS]

That day the Spirit led him into the temple. And there, among all those crowds, he saw a young couple and their baby.

[PAUSE 6 SECONDS]

Simeon took the child into his arms. Imagine those old, careful hands cradling a tiny head. Imagine all those years of waiting, held in one small, warm bundle.

[PAUSE 6 SECONDS]

He blessed God and said, "Now you are releasing your servant, Master, according to your word, in peace; for my eyes have seen your salvation."

[PAUSE 6 SECONDS]

At that very hour, another old friend of God came up. Her name was Anna. She'd been a widow for most of her long life, and she never left the temple. She worshiped there night and day, with fasting and prayer.

[PAUSE 6 SECONDS]

Anna saw the child, and she gave thanks to the Lord. Then she began telling everyone who was waiting for God to redeem Jerusalem all about Him.

[PAUSE 6 SECONDS]

Mary and Joseph stood there marveling at what was said about their son. Then, when everything was done, they gathered Him up and went home to Nazareth. And the child grew, and became strong, and the grace of God was upon Him.

[PAUSE 6 SECONDS]

For hundreds of years, Christians have prayed Simeon's words at the very end of the day. Now you are releasing your servant in peace. It's a prayer for letting go. For setting down the waiting and the work, and trusting God with the rest.

[PAUSE 6 SECONDS]

You can pray it too, right now. Lord, I've seen enough of Your goodness for one day. Let me go to sleep in peace. Whatever you were waiting on today can rest in His hands until morning.

[PAUSE 7 SECONDS]

Evening falls over the temple. The crowds go home. The lamps are lit, and somewhere in the quiet courts, old Anna is still praying.

[PAUSE 8 SECONDS]

Let Him release you into sleep. Goodnight.
"""
    ),

    story6("story_capernaum_evening", "Evening at Capernaum's Door", "A healed mother, a crowd at sunset and quiet prayer", SanctuaryMoment.SLEEP,
        Soundscape.OCEAN, SceneKind.OCEAN, """
Welcome. Tonight we're going to a fishing town by the Sea of Galilee, on an evening when everyone came to one door. Let yourself be there, slowly.

[PAUSE 4 SECONDS]

Let the bed hold all your weight. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath come and go, like small waves on a shore.

[PAUSE 4 SECONDS]

Capernaum sat right at the water's edge. Dark stone houses, fishing boats pulled up on the pebbles, nets drying in the sun. On a Sabbath day, Jesus taught in the synagogue there, and the people were amazed.

[PAUSE 5 SECONDS]

Afterward, He walked with Simon and Andrew, James and John, to the house of Simon and Andrew. But the house was hushed. Simon's mother-in-law lay sick with a fever, and right away they told Jesus about her.

[PAUSE 5 SECONDS]

Jesus went in to where she lay. He took her by the hand and raised her up, and the fever left her at once. The heat drained out of her, her strength came back, and she got up and served them.

[PAUSE 6 SECONDS]

Imagine that afternoon in the little courtyard. The smell of bread and fish. The sound of the lake just beyond the wall. Friends sitting together in the shade, amazed and grateful.

[PAUSE 6 SECONDS]

But word travels fast in a small town. The Bible says, "At evening, when the sun had set, they brought to him all who were sick." And "All the city was gathered together at the door."

[PAUSE 6 SECONDS]

Picture the crowd in the last golden light. Parents carrying children. Neighbors helping neighbors along the narrow street. Old men leaning on sticks. People who'd been sick for years, and people carrying troubles no one else could see.

[PAUSE 6 SECONDS]

And Jesus healed many who were sick, one after another, as the sky over the lake went from gold to rose to deep blue, and lamps were lit along the street.

[PAUSE 6 SECONDS]

Whatever you've brought to bed tonight, you can bring it to His door too. He isn't tired of you. You're not too much for Him.

[PAUSE 6 SECONDS]

Late that night, the crowd went home at last. The street grew quiet. The waves lapped softly against the boats on the shore, and the whole town slept.

[PAUSE 6 SECONDS]

And then, the Bible says, "Early in the morning, while it was still dark, he rose up and went out, and departed into a deserted place, and prayed there."

[PAUSE 6 SECONDS]

After giving so much, Jesus went to be alone with His Father. In the dark, in the quiet, before anyone else was awake. If even He made room for rest and prayer, you can too.

[PAUSE 7 SECONDS]

So rest now. The lamps are out along the street. The lake breathes in and out against the stones, slow and steady.

[PAUSE 7 SECONDS]

Simon's house is dark and peaceful. The woman who was sick this morning is sleeping soundly, well and whole.

[PAUSE 8 SECONDS]

You've come to the right door. Sleep now. Goodnight.
"""
    ),

    story6("story_mary_garden", "Mary in the Garden at Dawn", "An empty tomb, a gardener and her name spoken in love", SanctuaryMoment.SLEEP,
        Soundscape.NIGHT, SceneKind.DAWN, """
Welcome. Tonight's story begins in the dark, just before morning, and it ends with someone hearing her own name. Let it be gentle with you.

[PAUSE 4 SECONDS]

Let your body rest heavy and warm. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath grow quiet and slow.

[PAUSE 4 SECONDS]

Mary Magdalene had followed Jesus for a long time. He'd set her free, and she'd loved Him ever since. She'd stayed near Him to the very end, when He died on the cross and was laid in a new tomb, in a garden close by.

[PAUSE 5 SECONDS]

On the first day of the week, she went early, while it was still dark. The garden was gray and silent. Dew lay on the leaves. The air was cool, and not a single bird was singing yet.

[PAUSE 5 SECONDS]

When she reached the tomb, the stone had been taken away. She ran to tell Peter and another disciple, and they came running and looked, and then they went home again. But Mary stayed.

[PAUSE 5 SECONDS]

She stood outside the tomb, weeping. When she stooped to look inside, she saw two angels in white, sitting where His body had lain. They asked her, "Woman, why are you weeping?" And she told them someone had taken her Lord away, and she didn't know where.

[PAUSE 6 SECONDS]

Then she turned around, and someone was standing there in the half-light. She thought he must be the gardener. He asked her, "Woman, why are you weeping? Who are you looking for?"

[PAUSE 6 SECONDS]

She was so tired and so heartbroken, and her eyes were full of tears. She begged him, if he'd carried the body away, to tell her where, so she could take Him.

[PAUSE 5 SECONDS]

And then He said just one word, her name. "Mary."

[PAUSE 6 SECONDS]

She knew that voice. She turned and cried out, "Rabboni!" which is to say, "Teacher!"

[PAUSE 6 SECONDS]

It was Jesus. Alive. Standing in the garden in the first light of morning, with the dew still on the grass, saying her name. The grief of those last dark days began to melt away, like mist in the sun.

[PAUSE 6 SECONDS]

Then He sent her to tell His friends. And Mary Magdalene went back through the waking streets with the best news the world has ever heard. She'd seen the Lord.

[PAUSE 6 SECONDS]

Whatever you're grieving tonight, He knows. He doesn't hurry you past your tears. He stands close, even when you don't recognize Him yet, and He knows your name.

[PAUSE 7 SECONDS]

Imagine the garden as the sun comes up. Gold light through the olive leaves. The first birds beginning to sing, softly, one by one. Mary standing very still, her tears drying in the warm air, her heart full.

[PAUSE 7 SECONDS]

The darkness didn't last. It never does with Him. Morning came to that garden, and it will come to you. But for now, it's still night, and the night belongs to Him too.

[PAUSE 8 SECONDS]

He's alive, and He's near, and He calls you by name. Sleep now. Goodnight.
"""
    ),

    story6("story_desert_chariot", "The Chariot on the Desert Road", "A traveler, an open scroll and water in the desert", SanctuaryMoment.SLEEP,
        Soundscape.STREAM, SceneKind.DAY, """
Welcome. Tonight we're traveling a long desert road with someone who was searching. You can ride along as long as you like, and drift off whenever you're ready.

[PAUSE 4 SECONDS]

Let your body settle and your hands rest. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath fall into a slow, rocking rhythm.

[PAUSE 4 SECONDS]

There was once an important official from Ethiopia, in charge of all the treasure of Candace, queen of the Ethiopians. He'd traveled more than a thousand miles to Jerusalem to worship God, and now he was riding home.

[PAUSE 5 SECONDS]

His chariot rolled slowly along the road from Jerusalem down toward Gaza, through quiet desert country. The wheels creaked. The horses' hooves fell steady in the dust. And as he rode, he was reading aloud from a scroll of the prophet Isaiah.

[PAUSE 5 SECONDS]

Meanwhile, an angel of the Lord had told a man named Philip to go out to that very road. So Philip went. And when he saw the chariot, the Spirit said, "Go near, and join yourself to this chariot."

[PAUSE 6 SECONDS]

Philip ran alongside and heard the man reading. He called up to him, "Do you understand what you are reading?" And the official answered honestly, "How can I, unless someone explains it to me?"

[PAUSE 6 SECONDS]

So he invited Philip to climb up and sit with him. The passage he'd been reading said, "As a lamb before his shearer is silent, so he doesn't open his mouth."

[PAUSE 6 SECONDS]

He asked Philip who the prophet was talking about. And beginning right there, Philip told him about Jesus. The gentle One who suffered without complaint, who gave His life and rose again, and who opened the way to God for people from every nation.

[PAUSE 6 SECONDS]

The chariot rolled on. The road stretched out ahead. The man listened, and something in him opened like a door.

[PAUSE 6 SECONDS]

Then they came to some water beside the road. The man said, "Behold, here is water. What is keeping me from being baptized?"

[PAUSE 6 SECONDS]

He commanded the chariot to stand still, and they both went down into the water, and Philip baptized him. Picture the cool water in that dry country, the sunlight dancing on it, and the quiet all around.

[PAUSE 6 SECONDS]

When they came up out of the water, Philip was gone. But the Bible says the official "went on his way rejoicing."

[PAUSE 6 SECONDS]

Imagine his long journey home after that. Days of road, and cool evenings by the campfire, with the scroll unrolled on his knees, reading those words again with new eyes.

[PAUSE 6 SECONDS]

You don't have to understand everything tonight. God sends help to people who are searching, and He's never far from anyone who's looking for Him.

[PAUSE 7 SECONDS]

The chariot has stopped for the night. The horses are resting. The desert stars come out, one by one, over a traveler who's found what he was looking for.

[PAUSE 8 SECONDS]

Go on your way rejoicing, and rest now. Goodnight.
"""
    ),

    story6("story_peter_prison", "Peter Sleeps in Prison", "Two chains, a night of prayer and a light in the cell", SanctuaryMoment.SLEEP,
        Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Tonight's story is about a man who slept peacefully on what should've been the most anxious night of his life. Let his peace become yours.

[PAUSE 4 SECONDS]

Let your body go loose and heavy. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath slow down on its own.

[PAUSE 4 SECONDS]

In the early days of the church, King Herod arrested the apostle Peter and put him in prison in Jerusalem. He set sixteen soldiers to guard him, four squads of four, and planned to bring him out before the people after the Passover.

[PAUSE 5 SECONDS]

Meanwhile, the church was praying. The Bible says constant prayer was made to God for him. In houses across the city, lamps burned late, and people knelt and asked God to help their friend.

[PAUSE 6 SECONDS]

And on the very last night, the night before Herod meant to bring him out, where was Peter? He was fast asleep.

[PAUSE 5 SECONDS]

He was sleeping between two soldiers, bound with two chains, with more guards at the door. The cell was cold stone and deep shadow. And Peter slept, the way a child sleeps, as if he had nothing in the world to worry about.

[PAUSE 6 SECONDS]

There's a psalm that could have been written for that night. "In peace I will both lay myself down and sleep, for you alone, Lord, make me live in safety."

[PAUSE 6 SECONDS]

Then a light shone in the cell. An angel of the Lord stood beside Peter, struck him on the side, and woke him up. "Stand up quickly!" And the chains fell off his hands.

[PAUSE 6 SECONDS]

The angel spoke so simply, like someone helping a sleepy friend get ready. "Get dressed and put on your sandals." Then, "Put on your cloak and follow me."

[PAUSE 6 SECONDS]

Peter followed, half sure he was dreaming. They walked past the first guard, and the second. They came to the great iron gate that led into the city, and it swung open by itself.

[PAUSE 6 SECONDS]

Out in the cool night street, the angel was gone. Peter stood still, breathing the night air, and he came to himself. The Lord really had sent His angel to rescue him.

[PAUSE 6 SECONDS]

He went to the house of Mary, the mother of John Mark, where many people were gathered, praying. He knocked at the gate. A servant girl named Rhoda came to answer, and when she heard his voice, she was so happy that she ran inside to tell everyone and forgot to open the gate.

[PAUSE 6 SECONDS]

So Peter kept on knocking in the dark, until at last they opened it, and saw him, and were amazed.

[PAUSE 6 SECONDS]

You don't have to stay awake to keep your life safe. God's people all over the world are praying tonight, and God Himself is watching over you. You can sleep the way Peter slept.

[PAUSE 7 SECONDS]

The prison is quiet. The city is still. Behind a gate in Jerusalem, a lamp is glowing, and a house full of friends is thanking God.

[PAUSE 8 SECONDS]

In peace, lie down and sleep. Goodnight.
"""
    )
)

internal val MORE3_BIBLE_KIDS_STORIES: List<SanctuaryJourney> = listOf(

    story6("kids_sarah_laughs", "Sarah Laughs for Joy", "Three visitors, a big promise and a happy laugh", SanctuaryMoment.KIDS,
        Soundscape.NIGHT, SceneKind.FOREST, """
Hello, little one. Let's get snuggly and warm. Breathe in slowly, and breathe out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about Sarah, and a laugh, and a very happy surprise.

[PAUSE 3 SECONDS]

Sarah and Abraham lived in tents, under big, shady oak trees. They were very, very old. But they'd never had a baby, and they wished for one so much.

[PAUSE 3 SECONDS]

One hot afternoon, three visitors came to Abraham's tent. Abraham jumped up and ran to meet them. Come and rest under the tree, he said, and have some bread.

Sarah hurried to bake soft, warm bread. Abraham brought butter and milk. And the visitors ate in the cool shade.

[PAUSE 3 SECONDS]

Then one of the visitors said something amazing. About this time next year, Sarah will have a baby boy.

Sarah was listening behind the tent door. And she laughed to herself. A baby? Me? I'm much too old for that!

[PAUSE 3 SECONDS]

But the Lord said, "Is anything too hard for the Lord?" And do you know what? Nothing is too hard for God.

[PAUSE 3 SECONDS]

The next year, just as God had promised, Sarah had a baby boy. They named him Isaac, which means he laughs. Sarah held him close and said, "God has made me laugh. Everyone who hears will laugh with me."

[PAUSE 3 SECONDS]

Sarah's first laugh was a not-so-sure laugh. But her new laugh was a happy laugh, full of joy.

God keeps His promises. Even when they take a long time, and even when they seem too big.

[PAUSE 3 SECONDS]

Now the sun is going down over the oak trees. Sarah is rocking baby Isaac, back and forth, back and forth. His giggles are turning into yawns.

Your giggles can turn into yawns too. Let your eyes get heavy. Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_brothers_hug", "Two Brothers Hug", "Jacob comes home, and Esau runs to meet him", SanctuaryMoment.KIDS,
        Soundscape.STREAM, SceneKind.MEADOW, """
Hello, little one. Let's get cozy under the covers. Breathe in, nice and slow, and breathe out, nice and slow.

[BREATHE CALM 2]

Tonight's story is about two brothers, Jacob and Esau.

[PAUSE 3 SECONDS]

A long time ago, Jacob did something unkind to his big brother, Esau. He tricked him. Esau was so upset and angry that Jacob ran away, far, far away, to live with his uncle.

[PAUSE 3 SECONDS]

Jacob stayed there for many years, and he had a big family, with lots of children and lots of animals. But he still felt bad about his brother.

[PAUSE 3 SECONDS]

One day, God said to Jacob, "Return to the land of your fathers, and to your relatives, and I will be with you." So Jacob packed up everything, and his whole family set off for home.

[PAUSE 3 SECONDS]

But Jacob was nervous. Would Esau still be angry? Jacob prayed and asked God to help him. And he sent Esau presents. Goats, and sheep, and camels, and cows, and donkeys!

[PAUSE 3 SECONDS]

Then Jacob looked up, and he saw Esau coming. Jacob bowed down low, again and again, seven times.

And what did Esau do? Esau ran to meet him! He threw his arms around his brother and gave him a great big hug. And they both cried.

[PAUSE 3 SECONDS]

Jacob wanted to give him all those presents, and Esau said, "I have enough, my brother." Having his brother back was the best present of all.

Saying sorry and forgiving can feel hard. But they make hearts feel light and happy again.

[PAUSE 3 SECONDS]

Now Jacob's big family is settling down for the night. The sheep say baa, very softly. The campfire glows. And Jacob is falling asleep, happy and at peace, because his brother has forgiven him.

You can fall asleep in peace too. Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_gideon_fleece", "Gideon's Woolly Fleece", "A nervous farmer, a fuzzy fleece and a patient God", SanctuaryMoment.KIDS,
        Soundscape.NIGHT, SceneKind.NIGHT, """
Hello, little one. Time to wiggle down into bed. Let's breathe in slowly, and out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about Gideon, and a soft, woolly fleece.

[PAUSE 3 SECONDS]

Gideon was a farmer. One day he was hiding down in a winepress, a deep stone pit, beating out his wheat where the raiders wouldn't find it.

Suddenly, an angel came and sat under an oak tree nearby. The angel said, "The Lord is with you, you mighty man of valor!"

[PAUSE 3 SECONDS]

Mighty? Me? Gideon didn't feel brave at all. He felt small and scared.

God wanted Gideon to help set his people free. And God promised, "Surely I will be with you."

[PAUSE 3 SECONDS]

Gideon still wasn't sure. So one evening he laid a fleece on the ground. That's a soft blanket of sheep's wool. He asked God for a sign. In the morning, let the fleece be wet, and the ground all around it be dry.

[PAUSE 3 SECONDS]

All night long, the stars twinkled. And the dew came down, quietly, quietly.

In the morning Gideon went outside. The ground was dry. But the fleece was soaking wet! He squeezed it, and squeezed it, and filled a whole bowl with water.

[PAUSE 3 SECONDS]

Gideon asked God for one more sign, very politely. This time, let the fleece be dry, and the ground be wet. And God did it! In the morning the grass sparkled with dew, but the fleece was dry.

[PAUSE 3 SECONDS]

God was patient and kind with Gideon, and He helped him be brave. When you feel small or scared, you can talk to God about it. He'll be with you too.

Now imagine a soft, woolly fleece tucked all around you. Warm, and fuzzy, and cozy. Outside, the dew is falling, quietly, quietly.

Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_abigail_peace", "Abigail the Peacemaker", "Kind words, a picnic on donkeys and a calm heart", SanctuaryMoment.KIDS,
        Soundscape.NIGHT, SceneKind.MOUNTAIN, """
Hello, little one. Let's get comfy and cozy. Breathe in slowly, and breathe out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about a wise and kind woman named Abigail.

[PAUSE 3 SECONDS]

Long ago, before David became king, he and his men lived in the wild hills. They looked after the shepherds of a rich man named Nabal, like a wall around them, by night and by day.

[PAUSE 3 SECONDS]

One day David's men were hungry, so David sent some of them to ask Nabal politely for food. But Nabal was rude. He said no, and he said unkind things about David.

When David heard, he got very angry. He and his men set off to fight.

[PAUSE 3 SECONDS]

But Nabal's wife, Abigail, was wise. She hurried and packed a great big picnic. Two hundred loaves of bread, lots of raisins, and two hundred fig cakes, all loaded onto donkeys.

[PAUSE 3 SECONDS]

Then she rode her donkey down the mountain path. Clip, clop, clip, clop. And there was David, coming toward her, with a frown on his face.

Abigail got off her donkey and bowed down low. She spoke to David with gentle, humble words. Please, she said, don't do something you'll be sorry for. Take this food for your men.

[PAUSE 3 SECONDS]

David listened. And his angry heart grew calm. He said, "Blessed is the Lord, the God of Israel, who sent you today to meet me!" Then he told her, "Go up in peace to your house."

[PAUSE 3 SECONDS]

Abigail's kind words turned an angry day into a peaceful one. Gentle words are strong. You can be a peacemaker too, with soft and gentle words.

[PAUSE 3 SECONDS]

Now the hills are quiet. The donkeys are munching their hay. And Abigail is home, safe and peaceful.

Let your heart be peaceful too. Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_little_helper", "The Little Girl Who Helped", "A brave little helper, a big soldier and seven splashes", SanctuaryMoment.KIDS,
        Soundscape.STREAM, SceneKind.STREAM, """
Hello, little one. Let's snuggle in. Breathe in slowly, and breathe out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about a little girl who helped.

[PAUSE 3 SECONDS]

The little girl came from the land of Israel. She lived far from home, in the house of a soldier named Naaman, helping Naaman's wife.

Naaman was strong and important. But he had a sickness on his skin that wouldn't go away.

[PAUSE 3 SECONDS]

The little girl knew about God's prophet, Elisha. And she was brave enough to speak up. She told Naaman's wife, "I wish that my lord were with the prophet who is in Samaria! Then he would heal him of his leprosy."

[PAUSE 3 SECONDS]

So Naaman rode with his horses and chariots all the way to Elisha's house. But Elisha didn't even come outside. He just sent a message. "Go and wash in the Jordan seven times."

Naaman was grumpy. Just wash in a river? He started to go home.

[PAUSE 3 SECONDS]

But his helpers said, if the prophet had asked you to do something big and hard, you would have done it. So why not do this one easy thing?

So Naaman went down to the river Jordan. Let's count his splashes together, slowly. One. Two. Three. Four. Five. Six. Seven.

[PAUSE 3 SECONDS]

And when he came up the seventh time, his skin was all better. It was soft and new, like the skin of a little child.

Naaman was so happy. Now he knew there was no God in all the earth except the God of Israel.

[PAUSE 3 SECONDS]

It all started because one little girl was brave enough to speak up. Even little people can help in big ways.

Now the river is quiet. Swish, swish, the water flows by. Let it rock you gently to sleep.

Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_widow_jars", "The Jars That Kept Filling", "A mom, two boys and oil that wouldn't stop pouring", SanctuaryMoment.KIDS,
        Soundscape.RAIN, SceneKind.RAIN, """
Hello, little one. Let's get warm and snug. Breathe in slowly, and out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about a mommy, two boys, and a little pot of oil.

[PAUSE 3 SECONDS]

Long ago, a mommy and her two sons owed some money, and they had no way to pay it back. The mommy was very worried.

So she went to God's prophet, Elisha, for help. Elisha asked her, "What do you have in the house?" She said she had nothing, except one little pot of oil.

[PAUSE 3 SECONDS]

Elisha told her, "Go, borrow empty containers from all your neighbors. Don't borrow just a few containers."

So the boys ran from house to house. Knock, knock. May we borrow your empty jars, please? Big jars, small jars, tall jars, round jars.

[PAUSE 3 SECONDS]

Then they went inside and shut the door. Outside, a soft rain was falling. Inside, it was cozy and quiet.

The mommy picked up her little pot and began to pour. Glug, glug, glug. The first jar was full! So she poured into the next one. Glug, glug, glug.

[PAUSE 3 SECONDS]

The oil kept pouring, jar after jar after jar. It was a gift from God!

At last she said to her son, "Bring me another container." And he said, "There isn't another container." Then the oil stopped.

[PAUSE 3 SECONDS]

Elisha told her to sell the oil and pay what they owed. And there was enough left over for the family to live on.

God took care of that little family. And God takes care of your family too.

[PAUSE 3 SECONDS]

Now the jars are lined up, shiny and full. The rain is pattering on the roof, and the two boys are tucked into bed, side by side.

Let your eyes close, and listen to the rain. Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_mary_says_yes", "Mary Says Yes to God", "An angel's visit and a big, brave yes", SanctuaryMoment.KIDS,
        Soundscape.NIGHT, SceneKind.DUSK, """
Hello, little one. Let's get cozy and still. Breathe in slowly, and breathe out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about a young woman named Mary, and a very special visitor.

[PAUSE 3 SECONDS]

Mary lived in a little town called Nazareth. She was going to marry a carpenter named Joseph.

[PAUSE 3 SECONDS]

Then one day, God sent the angel Gabriel to visit her. The angel said, "Rejoice, you highly favored one! The Lord is with you."

Mary was surprised, and a little bit worried. What could this mean?

[PAUSE 3 SECONDS]

But the angel said, "Don't be afraid, Mary, for you have found favor with God."

Then he told her wonderful news. She would have a baby boy, and she would name Him Jesus. He would be called the Son of God, and His kingdom would never end.

[PAUSE 3 SECONDS]

Mary wondered how this could happen. The angel said God's Holy Spirit would make it happen. And then he said, "For nothing spoken by God is impossible."

[PAUSE 3 SECONDS]

It was a very big thing to say yes to. But Mary trusted God, so she said, "Behold, the servant of the Lord; let it be done to me according to your word."

That was Mary's way of saying, Yes, God. I'll do what You ask. I trust You.

[PAUSE 3 SECONDS]

Then the angel went away. God had chosen Mary, an ordinary young woman in a little town, for a wonderful job.

You don't have to be big or important. You can say yes to God too, by trusting Him and being kind.

[PAUSE 3 SECONDS]

Now the sun is setting over Nazareth. The stars are coming out. Mary is lying down to sleep, thinking about the angel's words.

Let's whisper Mary's yes together, very softly. Yes, God. I trust You.

Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_dove_river", "A Dove at the River", "Jesus at the Jordan, a gentle dove and a loving voice", SanctuaryMoment.KIDS,
        Soundscape.STREAM, SceneKind.STREAM, """
Hello, little one. Let's get snuggled in. Breathe in slowly, and out slowly, two times.

[BREATHE CALM 2]

Tonight, let's go down to a river, the river Jordan.

[PAUSE 3 SECONDS]

By the river there was a man named John. He wore clothes made of camel's hair, and he ate locusts and wild honey. Crunchy bugs and sweet, sticky honey!

Lots of people came to John. He told them to turn back to God, and he baptized them in the river.

[PAUSE 3 SECONDS]

One day, Jesus came walking down to the river. He wanted John to baptize Him too.

John was surprised. He said, "I need to be baptized by you, and you come to me?" But Jesus said it was the right thing to do. So John said yes.

[PAUSE 3 SECONDS]

Jesus stepped into the cool water. Swish, swish. John baptized Him, and Jesus came up out of the river, dripping and shining in the sun.

[PAUSE 3 SECONDS]

And then something beautiful happened. The sky opened up. And the Spirit of God came down, gently, gently, like a dove, and rested on Jesus.

[PAUSE 3 SECONDS]

Then a voice came from heaven. It was God the Father, and He said, "This is my beloved Son, with whom I am well pleased."

[PAUSE 3 SECONDS]

Beloved means loved very, very much. God loves Jesus so much. And because of Jesus, God calls you His dear child too, and He loves you so much.

Can you say it softly? I am loved by God.

[PAUSE 3 SECONDS]

Now the sun is going down over the river. The water is flowing slowly, swish, swish. The little birds in the trees are tucking their heads under their wings.

Tuck yourself in like a little bird. You are loved, and you are safe.

Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_boy_jesus_temple", "Young Jesus in God's House", "Jesus at twelve, asking questions in the temple", SanctuaryMoment.KIDS,
        Soundscape.SANCTUARY, SceneKind.DAY, """
Hello, little one. Let's get comfy. Breathe in slowly, and breathe out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about Jesus when He was a boy, twelve years old.

[PAUSE 3 SECONDS]

Every year, Jesus' family went to the city of Jerusalem for a special holiday called Passover. They walked for days with lots of aunts, uncles, cousins, and friends.

[PAUSE 3 SECONDS]

When the holiday was over, everyone started walking home. Mary and Joseph thought Jesus was somewhere in the big group. But Jesus had stayed behind in Jerusalem.

That evening, they couldn't find Him. So they went back to the city, and looked and looked.

[PAUSE 3 SECONDS]

And where do you think Jesus was? He was in the temple, God's house, sitting with the teachers. He was listening to them, and asking them questions. Everyone was amazed at how much He understood.

[PAUSE 3 SECONDS]

Mary told Him they'd been looking everywhere, and they'd been so worried. And Jesus said, "Why were you looking for me? Didn't you know that I must be in my Father's house?"

[PAUSE 3 SECONDS]

Jesus loved being in God's house, because God is His Father. But He loved Mary and Joseph too. So He went home with them to Nazareth, and He obeyed them.

And the Bible says, "Jesus increased in wisdom and stature, and in favor with God and men." That means He grew taller, and wiser, and more and more loved.

[PAUSE 3 SECONDS]

You're growing too, little one. And while you sleep tonight, your body keeps on growing, just a tiny bit.

You can talk to God, your Father in heaven, any time, just like Jesus did.

[PAUSE 3 SECONDS]

Now the family is walking home together, under the evening stars. Jesus is sleepy after His big trip, and you're sleepy too.

Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_birds_lilies", "God Feeds the Little Birds", "Jesus, a hillside of flowers and no need to worry", SanctuaryMoment.KIDS,
        Soundscape.NIGHT, SceneKind.MEADOW, """
Hello, little one. Let's lie down and get cozy. Breathe in slowly, and out slowly, two times.

[BREATHE CALM 2]

Tonight, let's sit on a grassy hill with Jesus, and look around.

[PAUSE 3 SECONDS]

One day, Jesus sat on a hillside, and lots of people sat down to listen. Some of them were worried. They worried about food, and clothes, and what would happen tomorrow.

So Jesus said, "See the birds of the sky." Little sparrows were flying by. Chirp, chirp.

[PAUSE 3 SECONDS]

Birds don't plant seeds. They don't have farms, or big barns full of food. But Jesus said, "Your heavenly Father feeds them." Then He asked, "Aren't you of much more value than they?"

Yes! God loves the birds. But He loves you even more.

[PAUSE 3 SECONDS]

Next, Jesus talked about the flowers growing all over the fields. Red ones, and white ones, and purple ones, swaying in the breeze. He said, "Consider the lilies of the field, how they grow."

Flowers don't sew. They don't go shopping for clothes. But God dresses them in beautiful colors, more beautiful than a king's robes.

[PAUSE 3 SECONDS]

If God takes such good care of little birds and flowers, He'll surely take care of you.

So Jesus said, "don't be anxious for tomorrow." That means, don't worry about tomorrow. God is already there, and He knows just what you need.

[PAUSE 3 SECONDS]

If you have a worry tonight, you can give it to God. Just say, God, please hold this for me. Then let it go, like a little bird flying away.

[PAUSE 3 SECONDS]

Now the sun is going down over the hill. The sparrows are snug in their nests, all tucked in. Some of the flowers are folding up their petals for the night.

God is taking care of them, and He's taking care of you.

Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_roof_friends", "Four Friends and a Roof", "Good friends who wouldn't give up, and Jesus who helped", SanctuaryMoment.KIDS,
        Soundscape.OCEAN, SceneKind.DAY, """
Hello, little one. Let's settle in and get snug. Breathe in slowly, and breathe out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about four good friends, and a hole in a roof!

[PAUSE 3 SECONDS]

Jesus was at a house in Capernaum, a little town by the lake. So many people came that the house was packed full. Nobody could even get near the door.

[PAUSE 3 SECONDS]

Then four friends came along, carrying a man on a mat. The man couldn't walk, and they wanted Jesus to help him. But they couldn't get in. Too many people!

[PAUSE 3 SECONDS]

So the friends had an idea. They carried him up onto the flat roof and began to dig. Scritch, scratch, scritch, scratch. They made a big hole, right above Jesus.

Little bits of dirt and straw fell down. Then, slowly and carefully, the friends lowered the man down on his mat, right in front of Jesus.

[PAUSE 3 SECONDS]

Jesus saw how much those friends believed in Him. And He said to the man, "Son, your sins are forgiven you." That means every wrong thing was forgiven and gone.

Then Jesus said, "I tell you, arise, take up your mat, and go to your house."

[PAUSE 3 SECONDS]

And the man stood up! He rolled up his mat and walked out the door, in front of everybody. They were all amazed. They praised God and said, "We never saw anything like this!"

[PAUSE 3 SECONDS]

Those friends didn't give up. You can be a good friend like that too, and bring your friends to Jesus when you pray for them.

[PAUSE 3 SECONDS]

Now the man is home, rolling out his mat for bed. Maybe he's lying there, wiggling his toes, and thanking God.

Let's wiggle our toes too. Wiggle, wiggle. And now let them rest, still and sleepy.

Goodnight, little one. Sleep tight.
"""
    ),

    story6("kids_peter_walks", "Peter Walks on the Water", "A windy night, a brave step and a helping hand", SanctuaryMoment.KIDS,
        Soundscape.OCEAN, SceneKind.OCEAN, """
Hello, little one. Let's get cozy and warm. Breathe in slowly, and breathe out slowly, two times.

[BREATHE CALM 2]

Tonight's story is about Peter, and the night he walked on the water.

[PAUSE 3 SECONDS]

One evening, Jesus told His friends to get into their boat and go across the lake. Jesus stayed behind. He went up on a mountain by Himself, to pray.

[PAUSE 3 SECONDS]

Out on the lake, the wind began to blow. Whoo, whoo. The waves went up and down, and the friends had to work hard to row.

Very late in the night, while it was still dark, they saw someone walking toward them, right on top of the water!

[PAUSE 3 SECONDS]

The friends were scared. But Jesus called out, "Cheer up! It is I! Don't be afraid."

Peter said, "Lord, if it is you, command me to come to you on the waters." And Jesus said, "Come!"

[PAUSE 3 SECONDS]

So Peter climbed over the side of the boat. He put one foot on the water. Then the other foot. And he walked! Step, step, step, toward Jesus.

[PAUSE 3 SECONDS]

But then Peter looked at the wind and the waves, and he got scared, and he started to sink. He cried out, "Lord, save me!" And right away, Jesus reached out His hand and caught him. Jesus held Peter tight.

[PAUSE 3 SECONDS]

When Jesus and Peter climbed into the boat, the wind stopped. Everything was calm and still. Jesus' friends said, "You are truly the Son of God!"

[PAUSE 3 SECONDS]

When you feel scared, you can call out to Jesus, just like Peter did. He's always close, ready to hold your hand.

Now the lake is smooth and quiet. The little boat is rocking, gently, gently. The stars are shining on the water.

Let the waves rock you to sleep. Goodnight, little one. Sleep tight.
"""
    )
)
