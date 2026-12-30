package com.holysteps.app.data

// ═══════════════════════════════════════════════════════════════════════════════
// Audio Sanctuary — narrated journeys with live soundscapes and breathwork.
//
// Each journey is a script with light markup the audio engine understands:
//   [PAUSE 6 SECONDS]   → silence (soundscape keeps playing)
//   [BREATHE BOX 4]     → a guided breathing block: pattern + number of cycles,
//                         spoken cues on the beat and the on-screen breath pacer
// Any other line in brackets is a stage direction and is skipped.
// Scripture quotations are from the World English Bible (public domain).
// ═══════════════════════════════════════════════════════════════════════════════

enum class SanctuaryMoment(val label: String, val emoji: String, val colorHex: String) {
    MORNING("Morning", "☀️", "#F59E0B"),
    MIDDAY("Midday reset", "🌤️", "#06B6D4"),
    POST_WORKOUT("After a workout", "💪", "#10B981"),
    EVENING("Evening", "🌙", "#8B5CF6"),
    SLEEP("Sleep", "😴", "#3B82F6"),
    ANXIOUS("Anxious moments", "🫂", "#EF4444"),
    CYCLE("Cycle care", "🌸", "#EC4899"),
    MENOPAUSE("Menopause care", "🌿", "#14B8A6"),
    STRENGTH("Strength & healing", "🛡️", "#22C55E"),
    RELATIONSHIPS("Relationships", "💞", "#F472B6"),
    KIDS("Kids' bedtime", "🧸", "#A78BFA")
}

/** Live, procedurally generated ambience (see audio/AmbientSynth). */
enum class Soundscape(val label: String, val emoji: String, val forBaby: Boolean = false, val sleepOnly: Boolean = false) {
    NONE("Voice only", "🔇"),
    RAIN("Gentle rain", "🌧️"),
    OCEAN("Ocean waves", "🌊"),
    STREAM("Forest stream", "🏞️"),
    NIGHT("Summer night", "🌌"),
    SANCTUARY("Sanctuary pad", "🕯️"),
    // Baby sleep sounds (the baby tracker's white noise). Not offered in the Audio Sanctuary.
    WHITE_NOISE("White noise", "⚪", forBaby = true),
    BROWN_NOISE("Deep hum", "🟤", forBaby = true),
    SHUSH("Shushing", "🤫", forBaby = true),
    HEARTBEAT("Heartbeat", "💓", forBaby = true),
    // Sleep screen only: steadier sounds to fall asleep to. Not offered behind a prayer or session.
    THUNDER("Distant thunderstorm", "⛈️", sleepOnly = true),
    FIRE("Crackling fire", "🔥", sleepOnly = true),
    WIND("Soft wind", "🍃", sleepOnly = true),
    FAN("Fan", "🌀", sleepOnly = true),
    PINK_NOISE("Pink noise", "🌸", sleepOnly = true),
    TENT_RAIN("Rain on a tent", "⛺", sleepOnly = true);

    companion object {
        /** The ambiences offered with an Audio Sanctuary session. */
        val sanctuary: List<Soundscape> get() = values().filterNot { it.forBaby || it.sleepOnly }
        val baby: List<Soundscape> get() = values().filter { it.forBaby }
    }
}

enum class BreathPattern(
    val label: String,
    val inhale: Int,
    val hold: Int,
    val exhale: Int,
    val holdAfter: Int,
    val description: String
) {
    BOX("Box breathing", 4, 4, 4, 4, "In 4 · hold 4 · out 4 · hold 4. Steadies a racing mind."),
    CALM("Calming breath", 4, 0, 6, 0, "In 4 · out 6. A longer exhale slows your heart rate."),
    SLEEP("4-7-8 breath", 4, 7, 8, 0, "In 4 · hold 7 · out 8. Helps your body settle for sleep."),
    PACED("Paced breathing", 5, 0, 5, 0, "In 5 · out 5 — about six breaths a minute. Eases stress and hot flashes.");

    val cycleSeconds: Int get() = inhale + hold + exhale + holdAfter
}

enum class BreathPhase(val cue: String) { INHALE("Breathe in"), HOLD("Hold"), EXHALE("Breathe out"), HOLD_AFTER("Hold") }

sealed class ScriptSegment {
    data class Speech(val text: String) : ScriptSegment()
    data class Pause(val seconds: Int) : ScriptSegment()
    data class Breathe(val pattern: BreathPattern, val cycles: Int) : ScriptSegment()
}

/** Narration pace used for time estimates — a calm guided pace (TTS at 0.9×). */
const val NARRATION_WORDS_PER_MINUTE = 135

private val PAUSE_RE = Regex("""^\[\s*PAUSE\s+(\d+)\s*(SECONDS?|SEC|S)?\s*]$""", RegexOption.IGNORE_CASE)
private val BREATHE_RE = Regex("""^\[\s*BREATHE\s+([A-Z_]+)\s+(\d+)\s*]$""", RegexOption.IGNORE_CASE)

/** Parses journey markup into playable segments. Blank-line separated paragraphs become one Speech each. */
fun parseScript(script: String): List<ScriptSegment> {
    val out = mutableListOf<ScriptSegment>()
    val paragraph = StringBuilder()
    fun flush() {
        val text = paragraph.toString().trim().replace(Regex("\\s+"), " ")
        if (text.isNotEmpty()) out += ScriptSegment.Speech(text)
        paragraph.clear()
    }
    script.lines().forEach { raw ->
        val line = raw.trim()
        when {
            line.isEmpty() -> flush()
            line.startsWith("[") && line.endsWith("]") -> {
                flush()
                PAUSE_RE.matchEntire(line)?.let { m ->
                    out += ScriptSegment.Pause(m.groupValues[1].toInt().coerceIn(1, 120))
                    return@forEach
                }
                BREATHE_RE.matchEntire(line)?.let { m ->
                    val pattern = BreathPattern.values().firstOrNull { it.name.equals(m.groupValues[1], ignoreCase = true) }
                    if (pattern != null) out += ScriptSegment.Breathe(pattern, m.groupValues[2].toInt().coerceIn(1, 20))
                }
                // any other bracketed line is a stage direction — skipped
            }
            else -> { if (paragraph.isNotEmpty()) paragraph.append(' '); paragraph.append(line) }
        }
    }
    flush()
    return out
}

fun estimateSegmentSeconds(segment: ScriptSegment): Int = when (segment) {
    is ScriptSegment.Speech -> ((segment.text.split(Regex("\\s+")).size * 60.0 / NARRATION_WORDS_PER_MINUTE) + 0.8).toInt().coerceAtLeast(2)
    is ScriptSegment.Pause -> segment.seconds
    is ScriptSegment.Breathe -> segment.pattern.cycleSeconds * segment.cycles
}

fun estimateScriptSeconds(segments: List<ScriptSegment>): Int = segments.sumOf { estimateSegmentSeconds(it) }

data class SanctuaryJourney(
    val id: String,
    val title: String,
    val subtitle: String,
    val moment: SanctuaryMoment,
    val script: String,
    val soundscape: Soundscape,
    val scene: SceneKind,
    val breath: BreathPattern? = null,
    val premium: Boolean = false,
    /** A Kokoro narrator who always reads this one (the sleep library is read by Grace); null = the listener's choice. */
    val narrator: String? = null,
    /**
     * A pre-recorded audio file (sermon or kids' story added in the console). When set, the player plays this
     * recording instead of narrating [script], keeping the soundscape, sleep timer and screen-off playback. The
     * URL is a cached local file:// when the item has been saved, otherwise the expiring stream URL.
     */
    val recordedUrl: String? = null,
    /** More than one recording of the same script: the player plays them in turn, one per listen. */
    val recordedTakes: List<String> = emptyList()
) {
    val segments: List<ScriptSegment> by lazy { parseScript(script) }
    val estimatedSeconds: Int by lazy { estimateScriptSeconds(segments) }
    val minutesLabel: String get() = "${((estimatedSeconds + 30) / 60).coerceAtLeast(1)} min"
}

/**
 * Journeys backed by a recorded file that the admins added from the console. They aren't in the bundled lists, so a
 * screen that shows one registers it here first; [sanctuaryJourneyById] then resolves it when the player opens, the
 * same as any built-in journey. Kept in memory for the session.
 */
object SanctuaryExternal {
    private val byId = java.util.concurrent.ConcurrentHashMap<String, SanctuaryJourney>()
    fun register(journey: SanctuaryJourney) { byId[journey.id] = journey }
    fun get(id: String): SanctuaryJourney? = byId[id]

    /** Turns a content-library item into a playable recorded journey: the saved copy if present, else the stream URL. */
    fun journeyFor(context: android.content.Context, item: ContentLibrary.Item): SanctuaryJourney {
        val url = ContentLibrary.cachedFile(context, item)?.let { android.net.Uri.fromFile(it).toString() } ?: item.url
        val kids = item.type == "kids_story"
        return SanctuaryJourney(
            id = "lib_${item.type}_${item.id}",
            title = item.title,
            subtitle = item.author.ifBlank { item.category.ifBlank { if (kids) "Kids' story" else "Sermon" } },
            moment = if (kids) SanctuaryMoment.KIDS else SanctuaryMoment.EVENING,
            script = item.script,
            soundscape = if (kids) Soundscape.NIGHT else Soundscape.NONE,
            scene = if (kids) SceneKind.NIGHT else SceneKind.DUSK,
            premium = item.premium,
            recordedUrl = url,
        ).also { register(it) }
    }
}

/** Illustrated scene drawn behind a journey (see ui/art/SceneArt). */
enum class SceneKind { DAWN, DAY, DUSK, NIGHT, OCEAN, RAIN, FOREST, MEADOW, MOUNTAIN, STREAM }

/** A breathing-only session built on the fly from the Breathe tools. */
fun breathJourney(pattern: BreathPattern, minutes: Int, faith: Boolean = true): SanctuaryJourney {
    val cycles = ((minutes * 60) / pattern.cycleSeconds).coerceIn(3, 40)
    val script = """
Let's breathe together. ${pattern.label}: ${pattern.description}

[PAUSE 2 SECONDS]

Get comfortable and let your shoulders drop. Follow the circle, or just my voice.

[BREATHE ${pattern.name} $cycles]

Let your breathing return to its own easy rhythm. ${if (faith) "\"Be still, and know that I am God.\"" else "Notice how much calmer you feel than when we started."}

[PAUSE 5 SECONDS]

Well done.
""".trimIndent()
    return SanctuaryJourney(
        id = "${if (faith) "breath" else "wbreath"}_${pattern.name.lowercase()}_$minutes",
        title = pattern.label, subtitle = "$minutes-minute breathing session",
        moment = SanctuaryMoment.MIDDAY, script = script, soundscape = Soundscape.STREAM,
        scene = SceneKind.STREAM, breath = pattern
    )
}

// ── Narration items (shared by the player and the Kokoro voice packs) ────────

/** What the player steps through: one spoken line, a silence, or a breathing exercise. */
sealed class NarrationItem {
    data class Say(val text: String) : NarrationItem()
    data class Silence(val seconds: Int) : NarrationItem()
    data class Breathe(val pattern: BreathPattern, val cycles: Int) : NarrationItem()
}

private val SENTENCE_END = Regex("""(?<=[.!?\u2026\u201D"])\s+(?=[A-Z\u201C"(])""")

/**
 * Splits a script into sentence-sized spoken lines (short sentences are joined so
 * nothing sounds clipped). The app's player and the voice-pack renderer both use
 * this, so every line has exactly one recording.
 */
/**
 * [wholeParagraphs]: a sermon is spoken a paragraph at a time, so the voice carries its tone across sentences the way
 * a person talking does, instead of starting fresh at every full stop.
 */
fun narrationItems(segments: List<ScriptSegment>, wholeParagraphs: Boolean = false): List<NarrationItem> {
    val out = ArrayList<NarrationItem>()
    for (seg in segments) when (seg) {
        is ScriptSegment.Speech -> if (wholeParagraphs) out += NarrationItem.Say(seg.text.trim()) else {
            val parts = seg.text.trim().split(SENTENCE_END).map { it.trim() }.filter { it.isNotEmpty() }
            var buffer = ""
            for (p in parts) {
                buffer = if (buffer.isEmpty()) p else "$buffer $p"
                if (buffer.length >= 40) { out += NarrationItem.Say(buffer); buffer = "" }
            }
            if (buffer.isNotEmpty()) out += NarrationItem.Say(buffer)
        }
        is ScriptSegment.Pause -> out += NarrationItem.Silence(seg.seconds)
        is ScriptSegment.Breathe -> out += NarrationItem.Breathe(seg.pattern, seg.cycles)
    }
    return out
}

private val FRACTION = Regex("""(\d+)\s*/\s*(\d+)""")

/**
 * The words actually spoken: captions keep "the LORD" and "round 1/3"; the voice says
 * "the Lord" and "round 1 of 3".
 */
fun spokenText(caption: String): String =
    caption.replace("LORD", "Lord").replace("GOD", "God").replace(" \u2014 ", ", ").replace("\u2014", ", ").replace("\u2026", "...")
        .replace(" \u00B7 ", ", ").replace(FRACTION, "$1 of $2").replace("\u00B0", " degrees")
        .replace(Regex("\\s+"), " ").trim()

/** A recording's id in a voice pack: the first 16 hex digits of SHA-1 of the spoken words. */
fun narrationKey(caption: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-1").digest(spokenText(caption).toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(16)
}

/** Used to let people hear a narrator before choosing them. */
const val VOICE_PREVIEW_LINE = "The LORD is my shepherd; I shall lack nothing. He makes me lie down in green pastures."

/** Breath-tool lengths offered in the Sanctuary (minutes). */
val BREATH_MINUTES = listOf(1, 3, 5, 10)

// ── The library ──────────────────────────────────────────────────────────────

private fun legacyMoment(category: String): SanctuaryMoment = when (category) {
    "Morning" -> SanctuaryMoment.MORNING
    "Midday" -> SanctuaryMoment.MIDDAY
    "Evening" -> SanctuaryMoment.EVENING
    "Sleep" -> SanctuaryMoment.SLEEP
    "Crisis" -> SanctuaryMoment.ANXIOUS
    "Strength" -> SanctuaryMoment.STRENGTH
    "Relationships" -> SanctuaryMoment.RELATIONSHIPS
    else -> SanctuaryMoment.EVENING
}

private fun legacyLook(category: String, index: Int): Pair<Soundscape, SceneKind> = when (category) {
    "Morning" -> Soundscape.SANCTUARY to if (index % 2 == 0) SceneKind.DAWN else SceneKind.MEADOW
    "Evening" -> Soundscape.STREAM to SceneKind.DUSK
    "Midday" -> Soundscape.STREAM to SceneKind.DAY
    "Sleep" -> Soundscape.RAIN to SceneKind.NIGHT
    "Crisis" -> Soundscape.OCEAN to SceneKind.OCEAN
    "Strength" -> Soundscape.SANCTUARY to SceneKind.MOUNTAIN
    else -> Soundscape.STREAM to SceneKind.FOREST
}

private val NEW_JOURNEYS = listOf(
    SanctuaryJourney(
        id = "anxious_morning_reset", title = "Anxious Morning Reset",
        subtitle = "Ground your senses, breathe in a box, hand God the worry",
        moment = SanctuaryMoment.ANXIOUS, soundscape = Soundscape.RAIN, scene = SceneKind.RAIN,
        breath = BreathPattern.BOX,
        script = """
Good morning. If you woke up with your heart already racing, you're not alone — and you're not in trouble. Let's slow this down together.

[PAUSE 3 SECONDS]

First, notice where you are. Feel the weight of your body on the bed or the chair. Feel your feet. You are here, in this room, in this moment — and God is here with you.

[PAUSE 5 SECONDS]

Let's ground your senses. Look around and find five things you can see. Just notice them. A wall. A window. The light.

[PAUSE 10 SECONDS]

Now four things you can feel. The fabric under your hands. The air on your skin. Your feet on the floor.

[PAUSE 10 SECONDS]

Three things you can hear. Even quiet has sounds in it.

[PAUSE 8 SECONDS]

Two things you can smell. And one thing you can taste.

[PAUSE 8 SECONDS]

Now we'll breathe in a box. In for four. Hold for four. Out for four. Hold for four. Follow the circle on your screen, or just my voice.

[BREATHE BOX 4]

Good. Here is what God says to an anxious heart, through the apostle Paul: "In nothing be anxious, but in everything, by prayer and petition with thanksgiving, let your requests be made known to God. And the peace of God, which surpasses all understanding, will guard your hearts and your thoughts in Christ Jesus."

[PAUSE 5 SECONDS]

So let's make our requests known. Name the thing you're worried about today. Say it to Him, plainly. You don't need the right words.

[PAUSE 15 SECONDS]

Now hand it over. Picture yourself placing it in open hands — His hands. You can pick it back up later if you must. For now, let Him hold it.

[PAUSE 8 SECONDS]

And add one thank-you. Something good, however small, that's already true this morning.

[PAUSE 10 SECONDS]

Hear this promise from Isaiah: "Don't you be afraid, for I am with you. Don't be dismayed, for I am your God. I will strengthen you. Yes, I will help you."

[PAUSE 5 SECONDS]

Pray with me. Lord, my mind is running ahead of this day. Bring it back to this moment, where You are. Guard my heart and my thoughts. Give me the next right step, and the grace to take just that one. Amen.

[PAUSE 4 SECONDS]

One more slow breath in. And out.

[PAUSE 4 SECONDS]

You don't have to carry the whole day. Just the next hour. And you're not carrying it alone.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "bold_morning", title = "Bold Morning Commission",
        subtitle = "For high-energy mornings — courage for one bold thing",
        moment = SanctuaryMoment.MORNING, soundscape = Soundscape.SANCTUARY, scene = SceneKind.MOUNTAIN,
        script = """
Good morning. Today you have something many days don't give you — energy. Let's point it in the right direction before the day decides for you.

[PAUSE 3 SECONDS]

Stand up if you can. Feet planted. Shoulders back. Take a big breath in through your nose, and let it go.

[PAUSE 4 SECONDS]

Again — fill your lungs completely, and release.

[PAUSE 4 SECONDS]

One more. Breathe in strength. Breathe out hesitation.

[PAUSE 5 SECONDS]

God spoke these words to Joshua as he stood at the edge of something new: "Haven't I commanded you? Be strong and courageous. Don't be afraid. Don't be dismayed, for the LORD your God is with you wherever you go."

[PAUSE 5 SECONDS]

Wherever you go. Into the meeting. Into the workout. Into the hard conversation. He goes first.

[PAUSE 4 SECONDS]

Now think of one bold thing for today. Not ten — one. The task you've been avoiding. The person you need to call. The thing that takes courage.

[PAUSE 12 SECONDS]

See yourself doing it. Not perfectly — faithfully.

[PAUSE 6 SECONDS]

Isaiah says, "Those who wait for the LORD will renew their strength. They will mount up with wings like eagles. They will run, and not be weary. They will walk, and not faint."

[PAUSE 4 SECONDS]

Your strength today is a gift. Spend it well.

[PAUSE 3 SECONDS]

Pray with me. Lord, thank You for this energy. I don't want to waste it. Make me bold for what matters and gentle with the people I meet. Go before me into every room today. When I feel strong, keep me humble. When I want to quit, remind me You're with me. I'm Yours. Let's go. Amen.

[PAUSE 3 SECONDS]

Go be strong and courageous.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "follicular_fresh_start", title = "Fresh Start Morning",
        subtitle = "Follicular phase — new mercies, new energy, a new beginning",
        moment = SanctuaryMoment.CYCLE, soundscape = Soundscape.STREAM, scene = SceneKind.MEADOW,
        script = """
Good morning. Your period has passed and, for many women, this is the part of the month when energy starts to climb. A fresh start — and God loves fresh starts.

[PAUSE 4 SECONDS]

Take a slow breath in, and out.

[PAUSE 4 SECONDS]

Listen to Lamentations, written in one of the darkest seasons in Israel's history: "It is because of the LORD's loving kindnesses that we are not consumed, because his compassion doesn't fail. They are new every morning. Great is your faithfulness."

[PAUSE 6 SECONDS]

New every morning. Not recycled. Not left over from last week's mistakes. New.

[PAUSE 4 SECONDS]

Is there something from last week you've been carrying — a regret, a frustration, something unfinished? Name it.

[PAUSE 10 SECONDS]

Now leave it there. This is a new morning, and His mercy got here before you did.

[PAUSE 6 SECONDS]

The days ahead are a good time to plan, to start, to try. What's one thing you'd like to begin this week? A habit, a conversation, a project?

[PAUSE 12 SECONDS]

Ask God to bless it.

[PAUSE 6 SECONDS]

Pray with me. Father, thank You for this body and the rhythm You built into it. Thank You for the energy of this season. Help me use it for good — to begin well, to love well, and to rest when the time comes. Your mercies are new this morning. So am I. Amen.

[PAUSE 4 SECONDS]

Go and begin.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "midday_breath_reset", title = "Midday Breath Reset",
        subtitle = "Three minutes, four box breaths, a reset for the afternoon",
        moment = SanctuaryMoment.MIDDAY, soundscape = Soundscape.STREAM, scene = SceneKind.DAY,
        breath = BreathPattern.BOX,
        script = """
This is your midday reset. Three minutes. Wherever you are, you can do this.

[PAUSE 3 SECONDS]

Put down whatever you're holding. Let your shoulders drop away from your ears. Unclench your jaw.

[PAUSE 5 SECONDS]

We'll do four rounds of box breathing. In for four, hold for four, out for four, hold for four.

[BREATHE BOX 4]

Good. Notice how your body feels now compared to a minute ago.

[PAUSE 5 SECONDS]

Hear these words: "Be still, and know that I am God."

[PAUSE 6 SECONDS]

The morning is behind you — whatever happened in it. The afternoon hasn't happened yet. Right now, there's only this moment, and God in it.

[PAUSE 6 SECONDS]

Pray with me. Lord, reset my heart for the rest of this day. Where I'm rushing, slow me down. Where I'm tense, bring Your peace. Where I'm tempted to be short with someone, make me kind. Amen.

[PAUSE 3 SECONDS]

One more slow breath. Then go — refreshed.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "desk_stretch_breathe", title = "Desk Stretch & Breathe",
        subtitle = "A guided seated stretch for neck, shoulders and back",
        moment = SanctuaryMoment.MIDDAY, soundscape = Soundscape.SANCTUARY, scene = SceneKind.DAY,
        breath = BreathPattern.CALM,
        script = """
Let's take five minutes to stretch and breathe. You can stay in your chair for all of this.

[PAUSE 3 SECONDS]

Sit toward the front of your seat, feet flat on the floor. Sit tall, like a string is lifting the top of your head.

[PAUSE 5 SECONDS]

Slowly drop your right ear toward your right shoulder. Don't force it. Just let the weight of your head stretch the side of your neck.

[PAUSE 20 SECONDS]

Bring your head back to center, and drop your left ear toward your left shoulder.

[PAUSE 20 SECONDS]

Back to center. Now roll your shoulders up, back, and down. Slow, big circles.

[PAUSE 15 SECONDS]

Clasp your hands in front of you, press your palms away, and round your upper back like you're hugging a big ball.

[PAUSE 15 SECONDS]

Now place your right hand on the back of your chair and gently twist to the right. Breathe into the twist.

[PAUSE 20 SECONDS]

Come back to center and twist to the left.

[PAUSE 20 SECONDS]

Back to center. Lift your arms overhead, interlace your fingers, and reach up tall. Breathe.

[PAUSE 15 SECONDS]

Let your arms float down. Rest your hands on your thighs, palms up.

[PAUSE 4 SECONDS]

Paul wrote, "Or don't you know that your body is a temple of the Holy Spirit which is in you, which you have from God?" Caring for your body in the middle of a busy day is a small act of worship.

[PAUSE 5 SECONDS]

Let's finish with a few calming breaths — in for four, out for six.

[BREATHE CALM 4]

Pray with me. Lord, thank You for this body that carries me through the day. Help me treat it with care, and treat the people around me with the same kindness. Amen.

[PAUSE 3 SECONDS]

Welcome back.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "post_workout_gratitude", title = "Post-Workout Gratitude",
        subtitle = "Cool down your body and give thanks for it, part by part",
        moment = SanctuaryMoment.POST_WORKOUT, soundscape = Soundscape.OCEAN, scene = SceneKind.OCEAN,
        breath = BreathPattern.CALM,
        script = """
You did it. You moved your body today, and that matters. Let's give thanks while your heart rate comes down.

[PAUSE 4 SECONDS]

Find a comfortable position — standing, sitting, or lying down. Let your breathing slow down on its own.

[PAUSE 5 SECONDS]

We'll lengthen the exhale to help your body recover. In for four, out for six.

[BREATHE CALM 5]

Now let's thank God for this body, part by part. Your legs, that carried you.

[PAUSE 5 SECONDS]

Your heart, still working hard and slowing down now, beating without you even asking.

[PAUSE 5 SECONDS]

Your lungs, filling and emptying.

[PAUSE 5 SECONDS]

Your hands, your arms, your back.

[PAUSE 5 SECONDS]

The Psalmist prayed, "I will give thanks to you, for I am fearfully and wonderfully made."

[PAUSE 5 SECONDS]

Fearfully and wonderfully made. Not perfectly. Not like anyone else. Wonderfully.

[PAUSE 5 SECONDS]

Was there a moment in that workout you wanted to stop and didn't? That's not just fitness. That's perseverance — and God is building it in you, body and soul.

[PAUSE 6 SECONDS]

Pray with me. Father, thank You for the strength to move today. Thank You for a body that grows stronger when I care for it. Let the discipline I practiced today show up in the rest of my life — in patience, in kindness, in faithfulness. Amen.

[PAUSE 4 SECONDS]

Drink some water. You earned it.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "cycle_comfort", title = "Comfort for Hard Cycle Days",
        subtitle = "Warmth, rest and grace for cramps and heavy days",
        moment = SanctuaryMoment.CYCLE, soundscape = Soundscape.RAIN, scene = SceneKind.RAIN,
        breath = BreathPattern.CALM,
        script = """
If today is a hard day in your cycle — cramps, exhaustion, heaviness, tears close to the surface — this time is for you. You don't have to do anything right now except rest.

[PAUSE 4 SECONDS]

If you have a heating pad or a warm drink, let it be close. Get as comfortable as you can.

[PAUSE 6 SECONDS]

Let's slow the breath. In for four, and a long, soft exhale for six.

[BREATHE CALM 5]

Place a hand on your belly, gently. Let the warmth of your hand be a reminder that you are cared for.

[PAUSE 6 SECONDS]

Jesus said, "Come to me, all you who labor and are heavily burdened, and I will give you rest."

[PAUSE 5 SECONDS]

He didn't say "come once you feel better." He said come. Tired, hurting, as you are.

[PAUSE 6 SECONDS]

Your body is doing real work today, even while you rest. Low energy right now isn't laziness, and it isn't failure. It's a season — and seasons pass.

[PAUSE 6 SECONDS]

Paul heard God say, "My grace is sufficient for you, for my power is made perfect in weakness." On days you feel weakest, His strength has the most room to show up.

[PAUSE 6 SECONDS]

Let's breathe once more together. In, and out, slowly.

[PAUSE 6 SECONDS]

Pray with me. Lord, my body hurts today, and I'm tired. Hold me in this. Ease the pain. Give me patience with myself and with the people around me. Thank You that You are near, even here. Amen.

[PAUSE 4 SECONDS]

Rest as long as you need. Gentle is the right pace today.

A note of care: if your period pain regularly stops you from living your life, please talk to your doctor. You deserve real answers.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "cycle_sleep_story", title = "The Shepherd's Hillside",
        subtitle = "A wind-down sleep story with Psalm 23 — made for heavy, tender evenings",
        moment = SanctuaryMoment.SLEEP, soundscape = Soundscape.NIGHT, scene = SceneKind.NIGHT,
        breath = BreathPattern.SLEEP,
        script = """
Settle in for sleep. Let the day go. There's nothing left to do tonight except rest.

[PAUSE 5 SECONDS]

If your body feels heavy or tender this time of the month, let the bed hold all of that weight. You don't need to hold anything up.

[PAUSE 6 SECONDS]

Let's begin with a slow breath. In through your nose for four, hold for seven, and out through your mouth for eight. Follow my voice.

[BREATHE SLEEP 4]

Now let your breathing return to its own easy rhythm.

[PAUSE 6 SECONDS]

Imagine a hillside at the end of the day. The sun has gone down behind the far ridge, and the sky is turning from gold to soft violet. The air is cool and clean, and the grass beneath your feet is thick and green.

[PAUSE 8 SECONDS]

Below you, a flock of sheep is settling for the night. You can hear the soft sound of them shifting in the grass, a low bleat here and there, and then quiet.

[PAUSE 8 SECONDS]

A shepherd walks among them, slowly. He isn't hurried. He counts them, one by one, and every one is there. When he finds a small lamb that's wandered to the edge, he lifts it into his arms and carries it back to the others.

[PAUSE 10 SECONDS]

You find a place to sit at the top of the hill. The ground is soft. Somewhere down in the valley, you can hear a stream, running quietly over stones.

[PAUSE 10 SECONDS]

David wrote about nights like this. "He makes me lie down in green pastures. He leads me beside still waters. He restores my soul."

[PAUSE 10 SECONDS]

He makes me lie down. Sometimes rest is not something we choose. It's something the Shepherd leads us into, because He knows what we need better than we do.

[PAUSE 10 SECONDS]

The first stars are appearing now. One, then three, then too many to count. The shepherd builds a small fire near the flock, and the light flickers softly against the hillside.

[PAUSE 10 SECONDS]

You realize he has been watching you too. Not to judge you. Not to hurry you. Just to keep you safe through the night.

[PAUSE 12 SECONDS]

Let your shoulders soften. Let your jaw loosen. Let your hands rest open.

[PAUSE 12 SECONDS]

The night is cool, and you are warm. The flock is quiet. The stream keeps running, slow and steady, like a long exhale.

[PAUSE 15 SECONDS]

"In peace I will both lay myself down and sleep, for you, the LORD alone, make me live in safety."

[PAUSE 15 SECONDS]

The fire burns low. The stars turn slowly overhead. The Shepherd keeps watch, so you don't have to.

[PAUSE 20 SECONDS]

You are counted. You are known. You are carried.

[PAUSE 20 SECONDS]

Rest now.

[PAUSE 30 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "hot_flash_calm", title = "Hot Flash Calm",
        subtitle = "Paced breathing and cool still waters while the wave passes",
        moment = SanctuaryMoment.MENOPAUSE, soundscape = Soundscape.OCEAN, scene = SceneKind.STREAM,
        breath = BreathPattern.PACED,
        script = """
A hot flash can come on fast. Let's meet it calmly. It will pass — usually within a few minutes.

[PAUSE 3 SECONDS]

If you can, loosen a layer, find some moving air, or hold something cool. Sit or stand comfortably.

[PAUSE 5 SECONDS]

We're going to breathe slowly — about six breaths a minute. In for five, out for five. Slow, paced breathing like this can help take the edge off.

[BREATHE PACED 6]

Keep that slow rhythm going as you listen.

[PAUSE 3 SECONDS]

Imagine stepping into the shade of a tall tree beside a cool, clear river. The air near the water is cooler. You kneel down and put your hands in the current. Cold water runs over your wrists.

[PAUSE 10 SECONDS]

"He leads me beside still waters. He restores my soul."

[PAUSE 8 SECONDS]

Let the heat move through you without fighting it. It's a wave, and waves pass.

[PAUSE 8 SECONDS]

Keep breathing slowly. In for five, out for five.

[PAUSE 15 SECONDS]

Pray with me. Lord, my body is changing, and some days it's uncomfortable. Give me patience and peace in it, and good care when I need it. Thank You that You are with me in every season. Amen.

[PAUSE 4 SECONDS]

Sip some cool water. You did well.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "night_sweats_reset", title = "Night Sweats Sleep Reset",
        subtitle = "For waking warm and wide awake — cool down and drift back",
        moment = SanctuaryMoment.MENOPAUSE, soundscape = Soundscape.RAIN, scene = SceneKind.RAIN,
        breath = BreathPattern.SLEEP,
        script = """
If you've woken up warm, damp, or wide awake, you're not alone — this happens to many women in this season. Let's help your body find its way back to sleep.

[PAUSE 4 SECONDS]

If you need to, change into something dry, flip your pillow to the cool side, or push the covers back. Take care of yourself first. I'll wait.

[PAUSE 15 SECONDS]

Now lie back down. Let your arms rest at your sides, a little away from your body so air can move.

[PAUSE 6 SECONDS]

We'll breathe in the four-seven-eight rhythm. In through your nose for four, hold for seven, and out through your mouth for eight.

[BREATHE SLEEP 4]

Let your breath settle into its own pace.

[PAUSE 6 SECONDS]

Don't worry about falling asleep. Trying hard to sleep usually keeps us awake. Just rest. Rest counts.

[PAUSE 8 SECONDS]

Imagine the window is open to a cool night. A soft rain is falling outside, steady and gentle, cooling the air as it drifts into the room.

[PAUSE 12 SECONDS]

"It is vain for you to rise up early, to stay up late, eating the bread of toil, for he gives sleep to his loved ones."

[PAUSE 10 SECONDS]

Sleep is a gift He gives, not something you have to earn or force. You are one of His loved ones.

[PAUSE 12 SECONDS]

Let your forehead soften. Your eyes. Your jaw. Your shoulders.

[PAUSE 12 SECONDS]

Your chest rises and falls. Your hands are heavy and still.

[PAUSE 12 SECONDS]

"In peace I will both lay myself down and sleep, for you, the LORD alone, make me live in safety."

[PAUSE 20 SECONDS]

Let the rain keep falling. Let the night keep you.

[PAUSE 30 SECONDS]
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "wisdom_season_evening", title = "Wisdom Season Evening",
        subtitle = "Gratitude for fruit in every season — and a story worth passing on",
        moment = SanctuaryMoment.MENOPAUSE, soundscape = Soundscape.SANCTUARY, scene = SceneKind.DUSK,
        script = """
Good evening. Let's close this day by looking back with gratitude — and forward with hope.

[PAUSE 4 SECONDS]

Get comfortable. Take a slow breath in, and out.

[PAUSE 5 SECONDS]

The Psalm says of those planted in God's house, "They will still produce fruit in old age. They will be full of sap and green."

[PAUSE 6 SECONDS]

Still producing fruit. This season of your life isn't an epilogue. God is still growing things in you — and through you.

[PAUSE 6 SECONDS]

Think back over today. Where did you see fruit? A patient word. A wise answer. Someone you helped. A moment you trusted God instead of worrying.

[PAUSE 15 SECONDS]

Thank Him for it.

[PAUSE 8 SECONDS]

Now think back further. Think of one hard season God carried you through, years ago. Remember how it felt then — and how it turned out.

[PAUSE 15 SECONDS]

Through Isaiah, God says, "Even to old age I am he, and even to gray hairs I will carry you. I have made, and I will bear. Yes, I will carry, and will deliver."

[PAUSE 8 SECONDS]

The One who carried you then is carrying you now.

[PAUSE 6 SECONDS]

Is there someone younger in your life who needs to hear your story? Someone in a season you've already walked through? Ask God to bring them to mind.

[PAUSE 15 SECONDS]

Pray with me. Lord, thank You for every year You've given me, and every season You've carried me through. Thank You that my life is still fruitful in Your hands. Use my story to encourage someone else. Give me good rest tonight, and strength for tomorrow. Amen.

[PAUSE 5 SECONDS]

"Strength and dignity are her clothing. She laughs at the time to come." Rest well.
""".trimIndent()
    ),
    SanctuaryJourney(
        id = "bedtime_stretch_psalm4", title = "Bedtime Stretch & Psalm 4",
        subtitle = "Release the day from your body, then lie down in peace",
        moment = SanctuaryMoment.SLEEP, soundscape = Soundscape.NIGHT, scene = SceneKind.NIGHT,
        breath = BreathPattern.SLEEP,
        script = """
Let's release the day from your body before sleep. You can do all of this in bed.

[PAUSE 4 SECONDS]

Lie on your back. Hug both knees to your chest and rock gently from side to side, massaging your lower back.

[PAUSE 25 SECONDS]

Let your feet come back down. Now let both knees fall slowly to the right, and turn your head to the left. Let your shoulders stay heavy.

[PAUSE 30 SECONDS]

Bring your knees back to center, and let them fall to the left. Turn your head to the right.

[PAUSE 30 SECONDS]

Back to center. Place the soles of your feet together and let your knees fall open. Rest your hands on your belly.

[PAUSE 40 SECONDS]

Now stretch your legs out long. Reach your arms overhead and lengthen from your fingertips to your toes.

[PAUSE 10 SECONDS]

And let everything go. Arms by your sides. Palms up.

[PAUSE 8 SECONDS]

Let's breathe in the sleep rhythm: in for four, hold for seven, out for eight.

[BREATHE SLEEP 3]

David wrote this short prayer for the end of the day: "In peace I will both lay myself down and sleep, for you, the LORD alone, make me live in safety."

[PAUSE 10 SECONDS]

You can lie down in peace, because He doesn't sleep. He keeps watch over you.

[PAUSE 10 SECONDS]

Pray with me. Lord, I give You this day — what went well, and what didn't. I lay down my worries and my unfinished lists. Keep me and the people I love safe tonight. Amen.

[PAUSE 15 SECONDS]

Let your body sink into the bed. Rest well.

[PAUSE 30 SECONDS]
""".trimIndent()
    )
)

/** Premium journeys. Comfort and care sessions (anxiety, cycle pain, hot flashes) and every
 *  original prayer stay free; the deeper sleep stories and themed mornings are Premium. */
val PREMIUM_JOURNEY_IDS = setOf(
    "bold_morning", "follicular_fresh_start", "desk_stretch_breathe", "cycle_sleep_story",
    "night_sweats_reset", "wisdom_season_evening", "bedtime_stretch_psalm4"
)

/** Every Sanctuary journey: the new moment-curated journeys plus the original prayer scripts. */
val SANCTUARY_JOURNEYS: List<SanctuaryJourney> by lazy {
    NEW_JOURNEYS.map { if (it.id in PREMIUM_JOURNEY_IDS) it.copy(premium = true) else it } + MORE_SANCTUARY_JOURNEYS + MORE2_SANCTUARY_JOURNEYS + MORE3_SANCTUARY_JOURNEYS + LEGACY_AUDIO_SESSIONS.mapIndexed { i, s ->
        val (sound, scene) = legacyLook(s.category, i)
        SanctuaryJourney(
            id = s.id, title = s.title,
            subtitle = when (s.category) {
                "Crisis" -> "For heavy moments"
                "Strength" -> "Prayer for strength and healing"
                "Relationships" -> "Praying for the people you love"
                else -> "${s.category} prayer"
            },
            moment = legacyMoment(s.category), script = s.scriptText,
            soundscape = sound, scene = scene
        )
    } + SleepLibrary.FAITH_ALL
}

internal const val TODAY_GRACE_ID = "strength_grace_enough"
internal const val TODAY_GRACE_ROUTE = "sanctuary/$TODAY_GRACE_ID"

fun sanctuaryJourneyById(id: String): SanctuaryJourney? =
    SanctuaryExternal.get(id) ?: SANCTUARY_JOURNEYS.firstOrNull { it.id == id } ?: Declarations.byId(id) ?: Sermons.byId(id) ?: FacingSermons.byId(id)?.let { Sermons.resolve(it) } ?: HopeStories.byId(id)?.let { Sermons.resolve(it) } ?: BibleSermons.byId(id)?.let { Sermons.resolve(it) } ?: WELLNESS_SESSIONS.firstOrNull { it.id == id }
        ?: SleepLibrary.CALM_ALL.firstOrNull { it.id == id } ?: MindLibrary.byId(id)?.journey ?: BibleStudies.byId(id) ?: TeenNarration.byId(id) ?: breathJourneyFromId(id)

/** Rebuilds an on-the-fly breathing session from its id ("breath_box_5"). */
fun breathJourneyFromId(id: String): SanctuaryJourney? {
    val m = Regex("""^(w?)breath_([a-z]+)_(\d+)$""").matchEntire(id) ?: return null
    val pattern = BreathPattern.values().firstOrNull { it.name.lowercase() == m.groupValues[2] } ?: return null
    val minutes = m.groupValues[3].toIntOrNull()?.takeIf { it in 1..30 } ?: return null
    return breathJourney(pattern, minutes, faith = m.groupValues[1].isEmpty())
}

/** Which moments to feature right now, most relevant first. */
fun momentsForHour(hour: Int): List<SanctuaryMoment> = when (hour) {
    in 4..10 -> listOf(SanctuaryMoment.MORNING, SanctuaryMoment.ANXIOUS)
    in 11..16 -> listOf(SanctuaryMoment.MIDDAY, SanctuaryMoment.POST_WORKOUT)
    in 17..20 -> listOf(SanctuaryMoment.EVENING, SanctuaryMoment.POST_WORKOUT)
    else -> listOf(SanctuaryMoment.SLEEP, SanctuaryMoment.EVENING)
}


/** Voice packs for paid sessions (the server serves them only to accounts with a plan; the Bible studies but the two
 *  free ones, and Teen Mode's paid narrated items, are on its premium.json list too). */
fun paidJourneyPackIds(): Set<String> =
    (SANCTUARY_JOURNEYS + WELLNESS_SESSIONS + SleepLibrary.CALM_ALL + MindLibrary.ALL.map { it.journey } + Declarations.ALL +
        BibleStudies.ALL.map { it.journey }).filter { it.premium }.map { com.holysteps.app.audio.VoicePacks.journeyPackId(it.id) }.toSet() +
        TeenNarration.paidPackIds()
