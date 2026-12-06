package com.holysteps.app.data

// ═══════════════════════════════════════════════════════════════════════════════
// Sleep: Bible sleep stories, kids' bedtime stories and night prayers (Faith mode), and calm sleep stories, kids'
// stories and wind-downs (Wellness mode). They are Sanctuary journeys, so they play in the same player, with the
// same soundscapes, screen-off playback and afterglow. Every one is read by Grace (Kokoro af_heart), slower than the
// other journeys, and the pauses grow longer toward the end so the listener can drift off.
//
// Scripture is retold, with short quotations from the World English Bible (public domain).
// ═══════════════════════════════════════════════════════════════════════════════

/** Who reads the sleep library: Kokoro's af_heart ("Grace"), the warmest of the narrators. */
const val SLEEP_NARRATOR = "af_heart"

/** The kinds of sleep audio, as the Sleep screen groups them. */
enum class SleepKind { STORY, KIDS, NIGHT }

object SleepLibrary {
    /** Free for everyone: a taste of each kind. Everything else is in the Faith plan (Calm in Wellness mode). */
    val FREE_IDS = setOf("story_david_stars", "story_calm_storm", "kids_noah_boat", "night_psalm4",
        "cstory_lighthouse", "ckids_owl", "cnight_let_go")

    private fun mark(list: List<SanctuaryJourney>) =
        list.map { it.copy(premium = it.id !in FREE_IDS, narrator = SLEEP_NARRATOR) }

    val FAITH_STORIES: List<SanctuaryJourney> by lazy { mark(BIBLE_SLEEP_STORIES + MORE_BIBLE_SLEEP_STORIES + MORE2_BIBLE_SLEEP_STORIES + MORE3_BIBLE_SLEEP_STORIES + MORE4_BIBLE_SLEEP_STORIES) }
    val FAITH_KIDS: List<SanctuaryJourney> by lazy { mark(BIBLE_KIDS_STORIES + MORE_BIBLE_KIDS_STORIES + MORE2_BIBLE_KIDS_STORIES + MORE3_BIBLE_KIDS_STORIES) }
    val FAITH_NIGHT: List<SanctuaryJourney> by lazy { mark(NIGHT_PRAYERS + MORE_NIGHT_PRAYERS + MORE2_NIGHT_PRAYERS + MORE3_NIGHT_PRAYERS + MORE4_NIGHT_PRAYERS + MORE5_NIGHT_PRAYERS) }
    val CALM_STORIES: List<SanctuaryJourney> by lazy { mark(CALM_SLEEP_STORIES + MORE_CALM_SLEEP_STORIES + MORE2_CALM_SLEEP_STORIES + MORE3_CALM_SLEEP_STORIES) }
    val CALM_KIDS: List<SanctuaryJourney> by lazy { mark(CALM_KIDS_STORIES + MORE_CALM_KIDS_STORIES + MORE2_CALM_KIDS_STORIES) }
    val CALM_NIGHT: List<SanctuaryJourney> by lazy { mark(CALM_WIND_DOWNS + MORE_CALM_WIND_DOWNS + MORE2_CALM_WIND_DOWNS + MORE3_CALM_WIND_DOWNS + MORE4_CALM_WIND_DOWNS + MORE5_CALM_WIND_DOWNS) }

    val FAITH_ALL: List<SanctuaryJourney> by lazy { FAITH_STORIES + FAITH_KIDS + FAITH_NIGHT }
    val CALM_ALL: List<SanctuaryJourney> by lazy { CALM_STORIES + CALM_KIDS + CALM_NIGHT }

    fun list(kind: SleepKind, faith: Boolean): List<SanctuaryJourney> = when (kind) {
        SleepKind.STORY -> if (faith) FAITH_STORIES else CALM_STORIES
        SleepKind.KIDS -> if (faith) FAITH_KIDS else CALM_KIDS
        SleepKind.NIGHT -> if (faith) FAITH_NIGHT else CALM_NIGHT
    }

    fun byId(id: String): SanctuaryJourney? = FAITH_ALL.firstOrNull { it.id == id } ?: CALM_ALL.firstOrNull { it.id == id }

    fun isSleep(id: String): Boolean = byId(id) != null

    /** The Wellness counterpart of a Faith sleep id (or null when [id] isn't one). */
    fun calmFor(id: String): String? = when {
        FAITH_ALL.none { it.id == id } -> null      // only the sleep library itself ("night_sweats_reset" is not one)
        id.startsWith("story_") -> CALM_STORIES[Math.floorMod(id.hashCode(), CALM_STORIES.size)].id
        id.startsWith("kids_") -> CALM_KIDS[Math.floorMod(id.hashCode(), CALM_KIDS.size)].id
        id == "night_review" || id == "night_thankful" -> "cnight_three_good"
        id == "night_tomorrow" -> "cnight_tomorrow_can_wait"
        id == "night_awake" -> "cnight_awake"
        id.startsWith("night_") -> CALM_NIGHT[Math.floorMod(id.hashCode(), CALM_NIGHT.size)].id
        else -> null
    }

    /** Minutes the player's sleep timer offers. 0 = off. */
    val TIMER_MINUTES = listOf(0, 15, 30, 45, 60)

    /**
     * The night you listened, as the morning you woke: listening in the evening counts for the next day's sleep,
     * listening after midnight (before noon) for the same day's. Matches how sleep is filed by wake day.
     */
    fun wakeDayFor(date: String, hour: Int): String = if (hour >= 12) SeasonDates.plusDays(date, 1) else date

    data class SleepInsight(val withMin: Int, val withoutMin: Int, val withNights: Int, val withoutNights: Int) {
        val diffMin: Int get() = withMin - withoutMin
    }

    /**
     * Average sleep on nights after a sleep story or night prayer vs. other nights, over the last [days] days of
     * ring or watch data. Null until there are at least [minEach] nights of each.
     */
    fun insight(sleepByDay: Map<String, Int>, listenedWakeDays: Set<String>, today: String, days: Int = 30, minEach: Int = 3): SleepInsight? {
        val from = SeasonDates.plusDays(today, -days)
        val nights = sleepByDay.filter { (d, m) -> d > from && d <= today && m in 120..960 }
        val with = nights.filterKeys { it in listenedWakeDays }.values
        val without = nights.filterKeys { it !in listenedWakeDays }.values
        if (with.size < minEach || without.size < minEach) return null
        return SleepInsight(with.average().toInt(), without.average().toInt(), with.size, without.size)
    }
}

/** "7h 05m" */
internal fun hoursMinutes(min: Int): String = "${min / 60}h ${"%02d".format(min % 60)}m"

/**
 * Long sleep stories leave longer silences than the other journeys: room to drift off between scenes. The pauses
 * grow through the story, from [factor] × 0.6 at the start to [factor] × 1.4 at the end, so the telling slows down
 * as the listener does. (Silence costs nothing to record; the spoken lines stay exactly as written.)
 */
internal fun stretchPauses(script: String, factor: Double): String {
    val re = Regex("""\[PAUSE (\d+) SECONDS]""")
    val n = re.findAll(script).count().coerceAtLeast(2)
    var i = 0
    return re.replace(script) { m ->
        val f = factor * (0.6 + 0.8 * i++ / (n - 1))
        "[PAUSE ${Math.round(m.groupValues[1].toInt() * f)} SECONDS]"
    }
}

/** How much longer, on average, the silences are in the full-length stories. */
internal const val STORY_PAUSE_STRETCH = 2.4

/**
 * Stories are told with short, natural pauses: each written pause becomes about a third as long, one to four seconds,
 * so the telling flows like a person reading aloud at the bedside instead of stopping for long silences.
 */
internal fun storyPauses(script: String): String =
    Regex("""\[PAUSE (\d+) SECONDS]""").replace(script) { m ->
        "[PAUSE ${Math.round(m.groupValues[1].toInt() * 0.35).toInt().coerceIn(1, 4)} SECONDS]"
    }

private fun story(id: String, title: String, subtitle: String, moment: SanctuaryMoment, sound: Soundscape, scene: SceneKind, script: String) =
    SanctuaryJourney(id = id, title = title, subtitle = subtitle, moment = moment, script = storyPauses(script.trimIndent()),
        soundscape = sound, scene = scene, breath = if (moment == SanctuaryMoment.KIDS) BreathPattern.CALM else BreathPattern.SLEEP)

// ── Bible sleep stories ──────────────────────────────────────────────────────

internal val BIBLE_SLEEP_STORIES: List<SanctuaryJourney> = listOf(
    story("story_david_stars", "David Under the Stars", "A young shepherd, a quiet field and a sky full of stars",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This is a story for falling asleep. You don't have to stay awake for the end of it. Wherever you drift off is exactly the right place.

[PAUSE 5 SECONDS]

Settle your head on the pillow. Let your hands rest wherever they're comfortable. Let's breathe together, slowly. In for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath find its own easy pace, and let the day begin to fall away behind you.

[PAUSE 8 SECONDS]

Long ago, in the hills near Bethlehem, a boy named David kept his father's sheep. He was the youngest of eight brothers, and the sheep were his to care for.

[PAUSE 6 SECONDS]

All day he had walked with them, from one green slope to the next, finding the soft grass and the quiet water. Now the sun was going down behind the hills, and the whole valley was turning gold, and then rose, and then a deep, soft blue.

[PAUSE 8 SECONDS]

David led the flock into the fold, a low ring of stones on the hillside. He stood at the gap in the wall and counted them as they passed. One. Two. Three. Each one brushed past his knees, warm and woolly, and settled down on the cool ground inside.

[PAUSE 8 SECONDS]

When the last lamb was in, David lay down across the opening himself. He was the gate. Nothing could come in without passing him first. The sheep didn't need to keep watch. That was his job. They could simply sleep.

[PAUSE 10 SECONDS]

The evening air smelled of grass and warm earth. A breeze moved slowly over the hill, and somewhere far below, a stream ran over smooth stones with a sound like a whisper that never ends.

[PAUSE 10 SECONDS]

David wrapped his cloak around his shoulders and lay back. Above him, the first star appeared. Then another. Then a handful, scattered across the sky like seeds across a field.

[PAUSE 10 SECONDS]

He loved this hour. The work was done. The flock was safe. And the sky was opening up above him, wider and deeper than anything in the world.

[PAUSE 10 SECONDS]

He took his small harp from his bag and touched the strings, very softly, so as not to wake the sheep. A few gentle notes floated out over the hillside and faded into the dark.

[PAUSE 12 SECONDS]

And as he looked up, words began to come to him, the way songs came to him often, out on the hills at night. "When I consider your heavens, the work of your fingers, the moon and the stars, which you have ordained, what is man, that you think of him?"

[PAUSE 12 SECONDS]

So many stars. And the One who made every one of them, who named them and set them in their places, was thinking of him. A shepherd boy on a hillside. Thinking of him, and watching over him.

[PAUSE 12 SECONDS]

The moon rose slowly over the eastern hills, round and pale, and laid a soft silver light across the fields. The stones of the fold glowed faintly. The sheep breathed slowly in their sleep, a low, steady sound all around him.

[PAUSE 12 SECONDS]

David thought about how he cared for his sheep. How he knew each one. How he went after the ones that wandered. How he never let them out of his sight.

[PAUSE 12 SECONDS]

And he thought, the Lord is like that. The Lord is a shepherd too. He knows me. He goes after me. He watches over me while I sleep.

[PAUSE 15 SECONDS]

The breeze grew softer. The stream kept on with its quiet song. Far away an owl called once, and then the hills were still.

[PAUSE 15 SECONDS]

You can rest like the sheep in the fold tonight. You don't have to keep watch. Someone is already at the gate.

[PAUSE 15 SECONDS]

David's eyes grew heavy. He let the harp rest on his chest. He listened to the breathing of the flock, slow and even, slow and even.

[PAUSE 18 SECONDS]

Above him the stars kept turning, so slowly you could never see them move, the whole sky wheeling gently around through the night.

[PAUSE 18 SECONDS]

The grass was soft. The air was cool. The night was long and kind and quiet.

[PAUSE 20 SECONDS]

And the boy who would one day be a king fell asleep on a hillside, under the stars, safe in the care of the One who made them.

[PAUSE 20 SECONDS]

Sleep now. You are known. You are watched over. You are safe.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_calm_storm", "Jesus Calms the Storm", "A boat on the Sea of Galilee, a sudden wind, and then a great calm",
        SanctuaryMoment.SLEEP, Soundscape.OCEAN, SceneKind.OCEAN, """
Welcome. Let this be the last thing you do today. There's nothing to hold onto now, nothing to finish. Just a story, and the sound of water.

[PAUSE 5 SECONDS]

Let your body sink into the bed. Let your jaw loosen, and your shoulders fall. Breathe with me. In for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Good. Now let your breathing be slow and easy, like small waves arriving on a shore.

[PAUSE 8 SECONDS]

It had been a long day by the Sea of Galilee. Since early morning, crowds had gathered along the shore to hear Jesus teach. He had spoken to them from a fishing boat, pushed out a little way from the land, so that everyone could hear.

[PAUSE 8 SECONDS]

Now evening was coming. The sun hung low over the hills, and the water was turning the color of copper. Jesus turned to His friends and said, "Let's go over to the other side."

[PAUSE 8 SECONDS]

So they left the crowd on the beach and pushed off into the lake. The boat was old and strong, made of cedar and oak, and it rocked gently as the fishermen took up the oars.

[PAUSE 10 SECONDS]

Jesus went to the back of the boat. There was a cushion there, worn smooth by years of use. He lay down on it, and almost at once He was asleep. He had given everything that day. Now He rested.

[PAUSE 10 SECONDS]

The disciples rowed on through the dusk. The oars dipped and rose, dipped and rose. The water slapped softly against the wooden sides.

[PAUSE 10 SECONDS]

But the Sea of Galilee sits low among the hills, and sometimes the wind comes rushing down the valleys all at once. That night, it came.

[PAUSE 8 SECONDS]

The wind rose. The waves grew taller. Spray flew over the sides of the boat, and water began to pool around the fishermen's feet. These were men who had spent their lives on this lake, and they were afraid.

[PAUSE 8 SECONDS]

They looked back, and there was Jesus, still asleep on the cushion, peaceful, as though the boat were rocking in a gentle harbor.

[PAUSE 8 SECONDS]

They woke Him. "Teacher, don't you care that we are dying?"

[PAUSE 8 SECONDS]

Jesus opened His eyes. He stood up in the tossing boat. He looked out at the wind and the dark water. And He spoke, not loudly, just plainly, the way you would speak to a child. "Peace. Be still."

[PAUSE 10 SECONDS]

And the wind stopped.

[PAUSE 8 SECONDS]

The waves sank down. The spray settled. The water spread out flat and smooth in every direction, shining under the first stars. There was a great calm.

[PAUSE 12 SECONDS]

The disciples sat very still, their hearts still pounding, their wet hair dripping. They looked at Jesus, and at the quiet water, and at each other. "Who is this," they whispered, "that even the wind and the sea obey Him?"

[PAUSE 12 SECONDS]

Jesus sat back down on the cushion. The boat drifted gently on the calm lake. The oars rested across the benches. Nobody spoke.

[PAUSE 12 SECONDS]

The moon came up over the eastern hills and laid a long, silver path across the water, all the way to the boat.

[PAUSE 15 SECONDS]

Whatever storm you carried today, you can hand it to Him now. The same voice that spoke to the wind speaks to your heart tonight. Peace. Be still.

[PAUSE 15 SECONDS]

Small waves tapped against the hull, soft and slow. The boat rocked, side to side, side to side, like a cradle.

[PAUSE 15 SECONDS]

One by one the fishermen lay down on the benches and the nets. Their breathing slowed. The night air was cool and gentle on their faces.

[PAUSE 18 SECONDS]

Far across the water, the lights of a village glowed on the shore. The boat drifted slowly toward them, carried by the smallest breeze.

[PAUSE 18 SECONDS]

Peace. Be still.

[PAUSE 20 SECONDS]

The water is calm now. The wind is quiet. You are in the boat with Him, and you can sleep.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_ruth_barley", "Ruth in the Barley Fields", "A long harvest day, a kind field owner and a safe place to rest",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.MEADOW, """
Welcome. Let's leave today behind for a while and walk into a story, slowly, the way you'd walk through a field at the end of summer.

[PAUSE 5 SECONDS]

Find a comfortable position. Let the pillow hold your head, and the bed hold the rest of you. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breathing settle now. There's no hurry tonight.

[PAUSE 8 SECONDS]

A long time ago, two women walked together into the little town of Bethlehem. One was older, named Naomi. The other was younger, named Ruth. They had both lost a great deal, and they had come a long way, and they had very little left.

[PAUSE 8 SECONDS]

Ruth had made Naomi a promise on the road. "Where you go, I will go. Where you stay, I will stay. Your people will be my people, and your God my God."

[PAUSE 10 SECONDS]

It was the beginning of the barley harvest. All around the town, the fields were full and golden, and the reapers were out with their sickles from early morning.

[PAUSE 8 SECONDS]

Ruth said to Naomi, "Let me go into the fields and pick up the grain the reapers leave behind." It was the custom for the poor to gather what was left at the edges.

[PAUSE 8 SECONDS]

So Ruth went out. She walked behind the reapers all morning in the warm sun, bending and gathering, bending and gathering, one stalk at a time, until her arms were full.

[PAUSE 10 SECONDS]

The field belonged to a man named Boaz. When he came out from the town, he greeted his workers. "The Lord be with you." And they answered him, "The Lord bless you."

[PAUSE 8 SECONDS]

He noticed the young woman gathering at the edge of his field, and he asked who she was. And when he heard how she had cared for Naomi, he walked over to her and spoke kindly.

[PAUSE 8 SECONDS]

"Stay in my field," he said. "Don't go anywhere else. When you're thirsty, drink from the water jars. You are safe here."

[PAUSE 10 SECONDS]

At midday, he invited her to sit with the reapers and eat. He passed her roasted grain, and she ate until she was satisfied, and there was some left over.

[PAUSE 10 SECONDS]

And quietly, when she went back to work, Boaz told his reapers, "Let some fall from your bundles on purpose for her. Leave it for her to gather."

[PAUSE 12 SECONDS]

So all afternoon Ruth found more grain than she expected. Little handfuls in her path, as if the field itself were being generous.

[PAUSE 12 SECONDS]

The sun moved slowly across the sky. The shadows of the reapers grew long across the stubble. Swallows dipped low over the field, chasing the last insects of the day.

[PAUSE 12 SECONDS]

In the evening, Ruth sat at the edge of the field and beat out the grain she had gathered. The husks blew away in the soft breeze, and the barley lay in a small golden heap at her feet. More than she had dared to hope for.

[PAUSE 12 SECONDS]

She gathered it up in her shawl and walked home in the twilight, past the low stone walls, past the olive trees turning silver in the dusk, to the little house where Naomi was waiting.

[PAUSE 15 SECONDS]

Naomi saw the grain and her eyes filled with tears. "Blessed be the man who took notice of you," she said. "The Lord has not stopped showing His kindness."

[PAUSE 15 SECONDS]

They ate together by the light of a small clay lamp. Then Ruth lay down on her mat, her arms tired, her heart quiet. Through the window she could see the dark fields, and above them, the stars.

[PAUSE 15 SECONDS]

You worked hard today too. Some of it was seen, and some of it wasn't. But the God who left grain in Ruth's path saw all of it. He is kinder than you know.

[PAUSE 18 SECONDS]

The night breeze moved over the barley fields, and the stalks swayed gently, whispering to each other in the dark.

[PAUSE 18 SECONDS]

Ruth's eyes closed. Tomorrow there would be more fields, more grain, more kindness waiting. But tonight there was only rest.

[PAUSE 20 SECONDS]

Rest now. You are provided for. You are not forgotten.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_elijah_rest", "Elijah Under the Broom Tree", "When a tired prophet needed sleep, bread and a gentle whisper",
        SanctuaryMoment.SLEEP, Soundscape.STREAM, SceneKind.MOUNTAIN, """
Welcome. If you're tired tonight, this story is for you. It's about someone who was very tired too, and about how gently God cared for him.

[PAUSE 5 SECONDS]

Let your body be heavy. Let the bed take all of it. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let the breath come and go on its own.

[PAUSE 8 SECONDS]

Elijah was a prophet, and he had been brave for a very long time. He had stood up when no one else would. He had spoken when it was dangerous to speak. And now he was worn out, all the way through.

[PAUSE 8 SECONDS]

He walked out into the wilderness, a whole day's journey, until the towns were far behind him and there was only sand and stone and the wide, empty sky.

[PAUSE 10 SECONDS]

He came to a broom tree, a small desert tree with thin branches and a little patch of shade beneath it. He sat down in the shade, and he said to God, "It's enough. I can't do any more."

[PAUSE 10 SECONDS]

And then he lay down under the tree, and he fell asleep.

[PAUSE 10 SECONDS]

God didn't scold him. God didn't give him a list of things to do. God let him sleep.

[PAUSE 12 SECONDS]

After a while, a touch on his shoulder woke him. An angel stood beside him and said, simply, "Get up and eat."

[PAUSE 8 SECONDS]

Elijah looked, and there by his head was a cake of bread, baked on hot stones, still warm, and a jar of cool water. He ate, and he drank. And then he lay down and slept again.

[PAUSE 12 SECONDS]

Some time later the angel came back and touched him again. "Get up and eat," he said, "because the journey is too much for you."

[PAUSE 10 SECONDS]

The journey is too much for you. God knew. He wasn't surprised. He simply gave Elijah what he needed: rest, and food, and more rest.

[PAUSE 12 SECONDS]

Strengthened by that food, Elijah walked for many days, until he came to a great mountain, and there he found a cave, and he went inside to spend the night.

[PAUSE 12 SECONDS]

And the Lord said, "Go out and stand on the mountain." So Elijah stood at the mouth of the cave.

[PAUSE 8 SECONDS]

A great wind came, so strong it broke the rocks apart. But the Lord was not in the wind.

[PAUSE 8 SECONDS]

After the wind, the ground shook. But the Lord was not in the earthquake.

[PAUSE 8 SECONDS]

After the earthquake, a fire. But the Lord was not in the fire.

[PAUSE 10 SECONDS]

And after the fire, there was a sound. A still, small voice. A gentle whisper.

[PAUSE 15 SECONDS]

Elijah wrapped his face in his cloak and went out, because he knew. God was in the whisper.

[PAUSE 15 SECONDS]

Sometimes we expect God to be loud. But often He is quiet. Like the whisper at the cave. Like the touch on the shoulder. Like warm bread beside you when you wake.

[PAUSE 15 SECONDS]

The night came down over the mountain, cool and still. Somewhere below, water trickled through the rocks, a small, clear stream finding its way down in the dark.

[PAUSE 18 SECONDS]

Elijah lay down at the back of the cave on a bed of soft dust, his cloak pulled around him. He was not alone. He had never been alone.

[PAUSE 18 SECONDS]

If the journey is too much for you right now, God knows. Rest is not giving up. Rest is what He gives you for the road.

[PAUSE 20 SECONDS]

The stream whispered on. The mountain was quiet. The stars wheeled slowly over the wilderness.

[PAUSE 20 SECONDS]

Sleep now. Listen for the gentle whisper. You are cared for.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_noah_rain", "Noah and the Gentle Rain", "Rain on the roof of the ark, and a promise in the sky",
        SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.RAIN, """
Welcome. Tonight there's rain in this story, soft and steady, the kind of rain that's lovely to fall asleep to. Let it wash the day away.

[PAUSE 5 SECONDS]

Let your eyes close. Let your body feel heavy and warm. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let the rain set the pace for your breathing. Slow and soft.

[PAUSE 8 SECONDS]

Long, long ago, God asked a man named Noah to build a great boat, an ark, out of strong cypress wood. Noah and his sons worked on it for years. They cut the beams and shaped the planks and sealed every seam with pitch, inside and out.

[PAUSE 10 SECONDS]

When it was finished, the animals came. Two by two they came, out of the forests and the fields and the hills. Lions and lambs, foxes and doves, the slow tortoise and the tall giraffe. They walked up the wide ramp and into the ark, and found their places in the stalls and the nests.

[PAUSE 10 SECONDS]

Then Noah and his family went in, and God Himself shut the door behind them.

[PAUSE 10 SECONDS]

And the rain began.

[PAUSE 8 SECONDS]

At first it was only a patter on the roof. Then a steady drumming. Then a deep, endless hush of rain that filled the whole world.

[PAUSE 12 SECONDS]

Inside the ark it was dry and warm. The wood smelled of cedar and hay. Oil lamps glowed in their little niches, throwing soft circles of golden light on the walls.

[PAUSE 12 SECONDS]

The animals grew quiet. The elephants swayed gently in their stalls. The sheep folded their legs beneath them. The birds tucked their heads under their wings. Even the restless monkeys curled up together and closed their eyes.

[PAUSE 12 SECONDS]

The ark lifted and began to float. It rocked, ever so slightly, rising and falling on the water, like a cradle in a careful hand.

[PAUSE 15 SECONDS]

Day after day the rain fell, and night after night Noah walked the long, dim rows with his lamp, checking on each creature. A hand on a warm flank here. A handful of grain there. A soft word to a frightened colt.

[PAUSE 15 SECONDS]

The world outside was wild with water. But inside, everything was held. Everything was safe.

[PAUSE 15 SECONDS]

At last the rain grew softer. The drumming on the roof became a patter, and then a sprinkle, and then only drips from the eaves.

[PAUSE 12 SECONDS]

Noah opened a small window and let a dove fly out over the water. In the evening it came back, and in its beak was a fresh olive leaf. Somewhere, the land was dry again.

[PAUSE 15 SECONDS]

When the day came to open the great door, the air outside was clean and new. The mountains were washed, and the grass was beginning to grow.

[PAUSE 12 SECONDS]

And across the sky, God set a rainbow. Red and gold and green and violet, arching from one side of the world to the other. A promise. "I will remember," God said. "Never again."

[PAUSE 18 SECONDS]

Whatever storm you've been through, God has not let go of you. He shut the door to keep you safe, and He will open it again onto a washed, new morning.

[PAUSE 18 SECONDS]

But that's for tomorrow. Tonight the rain is still falling, soft on the roof. The lamps are low. The animals are sleeping.

[PAUSE 20 SECONDS]

Listen to the rain. Drip, and patter, and hush.

[PAUSE 20 SECONDS]

The ark rocks gently on the water. Rising, and falling. Rising, and falling.

[PAUSE 22 SECONDS]

You are held. You are safe. Sleep now.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_jacob_ladder", "Jacob's Ladder", "A stone for a pillow, a stairway of angels and a promise in the night",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. This story begins with someone far from home, lying down to sleep in an unfamiliar place. If you feel a long way from where you want to be tonight, it's for you.

[PAUSE 5 SECONDS]

Let your body settle. Notice the weight of your head on the pillow. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Let your breathing slow down now, all on its own.

[PAUSE 8 SECONDS]

Jacob had left home in a hurry. He had made mistakes, and things had gone wrong with his brother, and now he was walking alone toward a faraway land, with only a staff and a small bag.

[PAUSE 10 SECONDS]

He walked all day through the hill country. The road was dusty and the hills were rocky, and as the sun went down he had no house to stay in and no one to welcome him.

[PAUSE 10 SECONDS]

So he stopped in an open place among the hills. He found a smooth stone and set it down as a pillow. He wrapped himself in his cloak and lay down on the ground.

[PAUSE 12 SECONDS]

The night was cool and very quiet. Crickets sang in the dry grass. The sky above him was enormous and dark, scattered with more stars than he could ever count.

[PAUSE 12 SECONDS]

And as he slept, Jacob dreamed.

[PAUSE 8 SECONDS]

In his dream he saw a stairway, resting on the earth right beside him, and reaching all the way up into heaven. It was full of soft light. And angels were going up and down on it, unhurried, as if heaven and earth were close neighbors.

[PAUSE 15 SECONDS]

And at the very top stood the Lord, and He spoke to Jacob. "I am with you. I will keep you wherever you go. I will not leave you."

[PAUSE 15 SECONDS]

I will keep you wherever you go. Not only at home. Not only when things go well. Wherever you go. Even here, on a stone pillow, far from everything familiar.

[PAUSE 15 SECONDS]

Jacob slept on through the night, held in that promise. The stars turned slowly overhead. A soft wind moved through the grass. Somewhere an owl called, and was answered, and then the hills were still.

[PAUSE 18 SECONDS]

When Jacob woke at dawn, the sky was pale and gold. He sat up and looked around at the plain hillside, the dusty stones, the ordinary place where he had slept.

[PAUSE 12 SECONDS]

And he said, "Surely the Lord is in this place, and I didn't know it."

[PAUSE 15 SECONDS]

He set up the stone he had slept on as a marker, and he named the place Bethel, which means house of God. An ordinary hillside had become the house of God, because God was there.

[PAUSE 15 SECONDS]

The room you're in tonight is a place like that. God is here, whether you feel it or not. He was here before you lay down, and He'll be here all night long.

[PAUSE 18 SECONDS]

Imagine that stairway of soft light, close beside your bed. Heaven isn't far away. It's near. As near as your next breath.

[PAUSE 20 SECONDS]

I will keep you wherever you go.

[PAUSE 20 SECONDS]

The crickets sing. The stars turn. The night is quiet and kind.

[PAUSE 22 SECONDS]

Sleep now. You are not alone. You are kept.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_shepherds_night", "The Shepherds' Night", "Fields outside Bethlehem, a sky full of angels and a baby in a manger",
        SanctuaryMoment.SLEEP, Soundscape.NIGHT, SceneKind.NIGHT, """
Welcome. Let's go out to the fields outside Bethlehem, on the most wonderful night there has ever been. Let yourself be there, slowly.

[PAUSE 5 SECONDS]

Get comfortable. Let your shoulders soften and your hands rest. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath be quiet and easy.

[PAUSE 8 SECONDS]

On the hillsides outside the little town of Bethlehem, a group of shepherds were keeping watch over their flocks by night. It was cold, and they sat close around a small fire, wrapped in thick wool cloaks.

[PAUSE 10 SECONDS]

The fire crackled softly. The sheep lay in a pale cluster nearby, breathing slow and steady in the dark. One of the shepherds was humming an old song under his breath. Another was nearly asleep, his chin resting on his knees.

[PAUSE 12 SECONDS]

It was an ordinary night. The same as a thousand nights before it. The same stars, the same hills, the same quiet.

[PAUSE 10 SECONDS]

And then the sky opened.

[PAUSE 8 SECONDS]

An angel of the Lord stood before them, and a great light shone all around, brighter than morning. The shepherds scrambled to their feet, terrified.

[PAUSE 8 SECONDS]

But the angel said, "Don't be afraid. I bring you good news of great joy, which will be for all the people. For there is born to you today, in David's city, a Savior, who is Christ the Lord."

[PAUSE 12 SECONDS]

"You'll find a baby wrapped in strips of cloth, lying in a manger."

[PAUSE 10 SECONDS]

And suddenly the whole sky was filled with angels, more than anyone could count, singing, "Glory to God in the highest, and on earth peace, goodwill toward people."

[PAUSE 15 SECONDS]

The song rolled across the hills, and then, as gently as it had come, it faded. The angels were gone. The sky was dark and still and full of stars again.

[PAUSE 15 SECONDS]

The shepherds looked at each other. "Let's go," they said. "Let's go and see."

[PAUSE 10 SECONDS]

They hurried down the hillside along the narrow path, past the sleeping houses, into the town. And there, in a stable lit by a single lamp, they found them. Mary, and Joseph, and the baby, lying in the manger, just as the angel had said.

[PAUSE 15 SECONDS]

The stable was warm and smelled of hay. An ox shifted in its stall. A donkey breathed softly in the corner. And the baby slept, tiny and peaceful, wrapped in cloth.

[PAUSE 15 SECONDS]

The shepherds knelt down on the straw. Nobody said very much. Some things are too wonderful for words.

[PAUSE 18 SECONDS]

God came close. Not to a palace, but to a stable. Not first to kings, but to tired shepherds on an ordinary night. He comes close to ordinary people. He comes close to you.

[PAUSE 18 SECONDS]

Mary looked at her sleeping son, and she treasured all of these things in her heart.

[PAUSE 18 SECONDS]

Later, the shepherds walked slowly back up to their fields, praising God under their breath. The fire was low. The sheep were sleeping. The stars were very bright.

[PAUSE 20 SECONDS]

Peace on earth. Peace in this room. Peace in you tonight.

[PAUSE 22 SECONDS]

Sleep now, as the baby sleeps in the manger. Safe, and loved, and close.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_galilee_breakfast", "Breakfast by the Sea", "A long night of fishing, a fire on the shore and a friend waiting with bread",
        SanctuaryMoment.SLEEP, Soundscape.OCEAN, SceneKind.OCEAN, """
Welcome. If you've had a long day, or a long season, where nothing seemed to work, this story is for you. Let yourself drift into it.

[PAUSE 5 SECONDS]

Let your body rest heavy on the bed. Let your breath slow down. In for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Good. Now just breathe easily, like the tide coming in and going out.

[PAUSE 8 SECONDS]

After everything that had happened in Jerusalem, Peter went home to Galilee. One evening he said to his friends, "I'm going fishing." And they said, "We'll come with you."

[PAUSE 10 SECONDS]

So they pushed the old boat out onto the lake as the sun went down. The water was calm and dark, and the air was cool. They let down their nets and waited.

[PAUSE 10 SECONDS]

They fished all night. They rowed to the deep places and the shallow places, to the north shore and the south. They cast the nets again and again, and every time, the nets came up empty.

[PAUSE 12 SECONDS]

The stars wheeled overhead. The lanterns burned low. The men grew quiet and tired, their arms aching, the boat drifting slowly on the black water.

[PAUSE 12 SECONDS]

Just as the sky began to turn pale, someone was standing on the shore. They couldn't see who it was in the gray light. He called out across the water, "Friends, have you caught anything?"

[PAUSE 8 SECONDS]

"No," they called back.

[PAUSE 6 SECONDS]

"Throw your net on the right side of the boat, and you'll find some."

[PAUSE 8 SECONDS]

So they did. And the net grew so heavy with fish that they couldn't pull it in.

[PAUSE 10 SECONDS]

And John said quietly to Peter, "It's the Lord."

[PAUSE 10 SECONDS]

Peter didn't wait. He jumped into the water and waded to the shore. The others followed in the boat, dragging the full net behind them.

[PAUSE 10 SECONDS]

On the beach, a small fire of coals was burning, with fish already cooking over it, and bread warming beside it. Jesus was there, waiting for them.

[PAUSE 12 SECONDS]

"Come," He said. "Have breakfast."

[PAUSE 12 SECONDS]

They sat down on the warm stones around the fire. The smoke drifted up, smelling of wood and salt and bread. Jesus took the bread and gave it to them, and the fish too. Nobody asked who He was. They knew.

[PAUSE 15 SECONDS]

After a whole night of trying and failing, He didn't ask them to do anything more. He fed them. He let them rest by His fire.

[PAUSE 15 SECONDS]

You may feel like you've worked all night and caught nothing. But He is on the shore. He sees you. He has a fire going, and bread ready, and a place for you to sit.

[PAUSE 18 SECONDS]

The waves came in softly over the pebbles and slid back out. In, and out. In, and out.

[PAUSE 18 SECONDS]

The fire crackled. The sky grew gold over the hills. The friends sat close together, warm and fed and quiet.

[PAUSE 20 SECONDS]

Come and rest. The nets can wait. He has everything you need.

[PAUSE 22 SECONDS]

The water whispers on the shore. Sleep now.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_garden_evening", "The Garden in the Cool of the Day", "Eden at evening, still water and God walking in the garden",
        SanctuaryMoment.SLEEP, Soundscape.STREAM, SceneKind.FOREST, """
Welcome. Tonight let's walk into the most peaceful garden there has ever been, at the most peaceful time of day. Take your time getting there.

[PAUSE 5 SECONDS]

Let your body grow soft and heavy. Let your hands open. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breathing find its own quiet rhythm.

[PAUSE 8 SECONDS]

In the beginning, God planted a garden in Eden, toward the east. He made every kind of tree grow there, trees that were lovely to look at and good for food.

[PAUSE 10 SECONDS]

A river flowed through the garden to water it. You can hear it now, running clear and cool over smooth stones, under the low branches of the trees.

[PAUSE 12 SECONDS]

It's evening in the garden. The heat of the day has gone. A cool breeze moves through the leaves, and the light is soft and golden, slanting between the trunks of the trees.

[PAUSE 12 SECONDS]

Everything is quiet and good. The animals are settling for the night. A deer lifts its head from the riverbank, then lowers it again to drink. Small birds fold themselves into the branches. A rabbit tucks into the long grass.

[PAUSE 15 SECONDS]

Nothing here is afraid. Nothing is in a hurry. Every creature is exactly where it belongs.

[PAUSE 12 SECONDS]

The Bible says that God walked in the garden in the cool of the day. Imagine that. The One who made the stars, walking slowly along the paths of His garden in the evening, the way you might walk around your own home at night, checking that all is well.

[PAUSE 15 SECONDS]

He made this garden for people. He made them for friendship with Him. For walks in the evening. For conversation in the cool of the day.

[PAUSE 15 SECONDS]

You were made for that too. Not to be busy all the time. Not to prove yourself. To walk with God, and to rest.

[PAUSE 15 SECONDS]

The light is fading now, gold to rose, rose to violet. The first stars are coming out above the treetops, one by one.

[PAUSE 15 SECONDS]

The river keeps on, soft and steady. Somewhere a night bird begins to sing, a few quiet notes, and then stops, as if it, too, is getting sleepy.

[PAUSE 18 SECONDS]

Fireflies drift up from the grass, tiny lights rising slowly between the trees, blinking on and off, on and off.

[PAUSE 18 SECONDS]

The air smells of earth and leaves and the cool water. The grass beneath you is soft and deep. There is nowhere else you need to be.

[PAUSE 18 SECONDS]

The garden was lost for a while. But God never stopped walking toward His people. And one day, the Bible says, there will be a garden again, with a river of life, and trees with leaves for healing, and no more tears.

[PAUSE 20 SECONDS]

But tonight, just rest here, by the river, under the trees, in the cool of the evening.

[PAUSE 20 SECONDS]

God is walking in the garden. He knows where you are. He calls you by name.

[PAUSE 22 SECONDS]

Sleep now. All is well.

[PAUSE 25 SECONDS]

Goodnight.
"""),

    story("story_bethany_evening", "An Evening at Bethany", "A house of friends, a quiet supper and a guest who brings peace",
        SanctuaryMoment.SLEEP, Soundscape.SANCTUARY, SceneKind.DUSK, """
Welcome. Tonight we're going to a small village called Bethany, to a house where Jesus loved to stay. Let yourself arrive there slowly, the way you arrive home at the end of a long day.

[PAUSE 5 SECONDS]

Let your body rest. Let your face soften. Breathe in for four, hold for seven, and out for eight.

[BREATHE SLEEP 3]

Now let your breath settle into its own slow pace.

[PAUSE 8 SECONDS]

Bethany sat on the far side of the Mount of Olives, a short walk from Jerusalem. It was a quiet place of stone houses and olive groves, with fig trees growing in the courtyards.

[PAUSE 10 SECONDS]

In one of those houses lived three friends of Jesus: Martha, her sister Mary, and their brother Lazarus. Whenever Jesus came to Jerusalem, their door was open to Him.

[PAUSE 10 SECONDS]

One evening, He came walking up the road from the city as the sun was setting. The olive trees were silver and gold in the last light, and the dust of the road glowed softly.

[PAUSE 12 SECONDS]

Martha saw Him coming and opened the door wide. "Come in," she said. "Come in and rest."

[PAUSE 10 SECONDS]

Inside, the house smelled of baking bread and wood smoke. Lazarus brought water so their guest could wash the dust from His feet. Small oil lamps were lit, one after another, and their light flickered warmly on the walls.

[PAUSE 12 SECONDS]

Martha was busy, as she always was. Stirring the pot, setting out the bowls, fetching more water, more bread, more oil. There was so much to do.

[PAUSE 10 SECONDS]

But Mary sat down at Jesus' feet, and listened.

[PAUSE 12 SECONDS]

After a while Martha came in, flushed and tired. "Lord, don't you care that my sister has left me to do all the work? Tell her to help me."

[PAUSE 10 SECONDS]

And Jesus looked at her with great kindness. "Martha, Martha," He said, gently, saying her name twice the way you would to someone you love. "You're worried and troubled about many things. But only one thing is needed. Mary has chosen the good part."

[PAUSE 15 SECONDS]

He wasn't angry with Martha. He was inviting her. Come and sit down. The work can wait. Be with Me.

[PAUSE 15 SECONDS]

So Martha set down the jug. She wiped her hands. And she sat down too, beside her sister, near the lamp.

[PAUSE 15 SECONDS]

Maybe you're like Martha tonight, with a head full of things still to do. You can set them down now. Only one thing is needed. To be with Him.

[PAUSE 18 SECONDS]

They talked late into the evening, the way old friends do. Sometimes laughing, sometimes quiet. The bread was shared. The lamps burned low.

[PAUSE 18 SECONDS]

Outside, the village grew still. A dog barked once, far away. The olive leaves rustled in the night breeze.

[PAUSE 18 SECONDS]

When it was time to sleep, mats were laid out on the floor, and blankets shaken out. Jesus lay down in the house of His friends, at home, at peace.

[PAUSE 20 SECONDS]

He is at home with you too. You don't have to finish everything first. You can simply rest in His company.

[PAUSE 22 SECONDS]

The lamps flicker and go out, one by one. The house is quiet and warm.

[PAUSE 22 SECONDS]

Sleep now. You've chosen the good part.

[PAUSE 25 SECONDS]

Goodnight.
""")
)
