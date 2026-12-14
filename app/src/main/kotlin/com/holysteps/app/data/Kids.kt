package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Kids profiles: a child's own space with only age-appropriate content (bedtime Bible stories read aloud, short
 * prayers, a verse for the week, and gentle Bible-story summaries). No social features, chat or AI. Leaving kids
 * mode needs the parent's 4-digit PIN. Everything stays on this phone.
 */
object Kids {
    data class Profile(val id: String, val name: String, val age: Int, val emoji: String)

    val EMOJIS = listOf("🦁", "🐑", "🕊️", "🐻", "🦊", "🐢", "🦉", "🐳", "🌟", "🌈")

    fun serialize(list: List<Profile>): String = JSONArray().also { a ->
        list.take(8).forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("a", it.age).put("e", it.emoji)) }
    }.toString()

    fun parse(raw: String?): List<Profile> = try {
        val a = JSONArray(raw ?: "[]")
        (0 until minOf(a.length(), 8)).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val n = o.optString("n").trim().take(24)
            if (n.isBlank()) null else Profile(o.optString("id").take(40).ifBlank { "kid$i" }, n, o.optInt("a", 6).coerceIn(2, 12), o.optString("e", "🌟"))
        }.uniqueIds()
    } catch (_: Exception) { emptyList() }

    /**
     * Every child keeps their own id: the profiles screen keys its rows by id, so two children sharing one (damaged
     * data) would crash it on every open. A repeat gets a suffix; nobody is dropped.
     */
    internal fun List<Profile>.uniqueIds(): List<Profile> {
        val seen = HashSet<String>()
        return map { p ->
            var id = p.id
            var n = 2
            while (!seen.add(id)) id = "${p.id}-${n++}"
            if (id == p.id) p else p.copy(id = id)
        }
    }

    /** The PIN is kept as a salted hash, never as digits. */
    fun hashPin(pin: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray()).joinToString("") { "%02x".format(it) }

    fun validPin(pin: String) = Regex("""\d{4}""").matches(pin)

    /** What a PIN change says, or null when it may go ahead. With a PIN set, the current one must match first. */
    enum class PinChange { OK, WRONG_LENGTH, WRONG_CURRENT, NEEDS_SCREEN_LOCK }

    const val PIN_WRONG_LENGTH = "A PIN is 4 digits."
    const val PIN_WRONG_CURRENT = "That PIN isn't right."
    const val PIN_NEEDS_SCREEN_LOCK = "Unlock with this phone's screen lock first."

    // ── "Forgot the PIN?" ─────────────────────────────────────────────────────
    // A forgotten PIN used to lock the family's whole HolySteps in kids mode (it reopens there on every launch). The
    // phone's own screen lock (fingerprint, face, PIN or pattern, through Android's BiometricPrompt) proves a parent
    // instead; nothing leaves the phone. Then the parent sets a new PIN without the old one.

    const val FORGOT_PIN = "Forgot the PIN? Unlock with this phone's screen lock."
    const val FORGOT_PROMPT_TITLE = "Unlock with your screen lock"
    const val FORGOT_PROMPT_SUBTITLE = "Use this phone's fingerprint, face or screen lock to set a new parent PIN"
    const val NEW_PIN_TITLE = "Set a new parent PIN"
    const val NEW_PIN_BODY = "You unlocked with this phone's screen lock. Choose a new 4-digit PIN for kids mode."

    /** How long after the screen lock is confirmed a new PIN may be saved without the old one. */
    const val SCREEN_LOCK_WINDOW_MS = 2 * 60_000L

    /** "Forgot the PIN?" is offered only with a PIN set and a secure screen lock on the phone: the lock is the proof. */
    fun offerForgotPin(pinSet: Boolean, deviceSecure: Boolean): Boolean = pinSet && deviceSecure

    /** Pure: may the PIN become [newPin] without the old one? Only within [SCREEN_LOCK_WINDOW_MS] of the screen lock. */
    fun pinReset(screenLockAtMs: Long, nowMs: Long, newPin: String): PinChange = when {
        screenLockAtMs <= 0L || nowMs < screenLockAtMs || nowMs - screenLockAtMs > SCREEN_LOCK_WINDOW_MS -> PinChange.NEEDS_SCREEN_LOCK
        !validPin(newPin) -> PinChange.WRONG_LENGTH
        else -> PinChange.OK
    }

    /** Pure: may the parent PIN become [newPin]? [currentMatches] is the check of the PIN typed as the current one. */
    fun pinChange(pinSet: Boolean, currentTyped: String, currentMatches: Boolean, newPin: String): PinChange = when {
        pinSet && !validPin(currentTyped) -> PinChange.WRONG_LENGTH
        pinSet && !currentMatches -> PinChange.WRONG_CURRENT
        !validPin(newPin) -> PinChange.WRONG_LENGTH
        else -> PinChange.OK
    }

    fun pinChangeMessage(r: PinChange): String? = when (r) {
        PinChange.OK -> null
        PinChange.WRONG_LENGTH -> PIN_WRONG_LENGTH
        PinChange.WRONG_CURRENT -> PIN_WRONG_CURRENT
        PinChange.NEEDS_SCREEN_LOCK -> PIN_NEEDS_SCREEN_LOCK
    }

    data class Prayer(val title: String, val text: String, val young: Boolean)

    val PRAYERS = listOf(
        Prayer("Good morning", "Thank you, God, for this new day. Help me be kind and brave. Amen.", true),
        Prayer("Before we eat", "Thank you, God, for this food and for the hands that made it. Amen.", true),
        Prayer("Bedtime", "Now I lay me down to sleep. Thank you, God, for loving me. Keep my family safe tonight. Amen.", true),
        Prayer("When I'm scared", "God, you are with me. You are bigger than anything I'm scared of. Help me feel safe. Amen.", true),
        Prayer("Thank you", "Thank you, God, for my family, my friends, and the world you made. Amen.", true),
        Prayer("For a friend", "Dear God, please help my friend today. Show them how much you love them. Amen.", false),
        Prayer("When I made a mistake", "God, I'm sorry for what I did. Help me make it right, and help me do better. Thank you for forgiving me. Amen.", false),
        Prayer("Before school", "Jesus, be with me at school today. Help me learn, listen, and be a good friend to someone who needs one. Amen.", false),
        Prayer("The Lord's Prayer", "Our Father in heaven, holy is your name. Your kingdom come, your will be done, on earth as in heaven. Give us today our daily bread. Forgive us our sins as we forgive those who sin against us. Lead us not into temptation, but deliver us from evil. Amen.", false)
    )

    data class Verse(val ref: String, val text: String)

    /** Short verses a child can learn in a week (Bible in Basic English wording where it reads more simply). */
    val VERSES = listOf(
        Verse("1 John 4:8", "God is love."),
        Verse("Psalm 56:3", "When I am afraid, I will trust in you."),
        Verse("Ephesians 4:32", "Be kind to one another."),
        Verse("Psalm 118:24", "This is the day which the Lord has made; we will be glad and have joy in it."),
        Verse("Philippians 4:13", "I am able to do all things through him who gives me strength."),
        Verse("Psalm 23:1", "The Lord takes care of me as his sheep; I will not be without any good thing."),
        Verse("Joshua 1:9", "Be strong and of a good heart; have no fear, for the Lord your God is with you."),
        Verse("John 3:16", "For God so loved the world that he gave his only Son."),
        Verse("Matthew 19:14", "Let the little children come to me."),
        Verse("Psalm 136:1", "Give thanks to the Lord, for he is good."),
        Verse("1 Peter 5:7", "Put all your cares on him, for he takes care of you."),
        Verse("Proverbs 3:5", "Trust in the Lord with all your heart."),
        Verse("Luke 6:31", "Do to others as you would have them do to you."),
        Verse("Psalm 4:8", "I will lie down in peace and sleep, for you, Lord, keep me safe.")
    )

    fun verseOfWeek(epochDay: Long): Verse = VERSES[Math.floorMod(epochDay / 7, VERSES.size.toLong()).toInt()]

    data class Story(val title: String, val emoji: String, val ref: String, val summary: String)

    val STORIES = listOf(
        Story("God makes the world", "🌍", "Genesis 1", "God made the light, the sky, the seas, the plants, the animals, and people too. He looked at everything and said it was very good."),
        Story("Noah's big boat", "🚢", "Genesis 6–9", "God asked Noah to build a giant boat. Noah, his family and the animals stayed safe inside, and God put a rainbow in the sky as a promise."),
        Story("Baby Moses in a basket", "🧺", "Exodus 2", "Moses' mother hid him in a little basket by the river. A princess found him and loved him, and God kept him safe."),
        Story("David and the giant", "🪨", "1 Samuel 17", "David was just a boy, but he trusted God. With one small stone he beat the giant Goliath, because God was with him."),
        Story("Daniel and the lions", "🦁", "Daniel 6", "Daniel kept praying to God even when it was against the rules. God shut the lions' mouths and kept Daniel safe all night."),
        Story("Jonah and the big fish", "🐋", "Jonah 1–3", "Jonah ran away from what God asked. A big fish swallowed him, and after three days Jonah said sorry and did what God wanted."),
        Story("Jesus is born", "⭐", "Luke 2", "Jesus was born in a stable in Bethlehem. Angels sang, shepherds came to visit, and a bright star shone in the sky."),
        Story("Jesus calms the storm", "🌊", "Mark 4", "A big storm rocked the boat. Jesus stood up and said, \"Peace, be still,\" and the wind and waves became calm."),
        Story("Five loaves and two fish", "🐟", "John 6", "A boy shared his small lunch. Jesus blessed it and fed more than five thousand people, with food left over."),
        Story("The lost sheep", "🐑", "Luke 15", "A shepherd had one hundred sheep and one got lost. He looked everywhere until he found it, because every one matters to him, just like you matter to God."),
        Story("Jesus loves the children", "🧒", "Mark 10", "The disciples tried to send the children away, but Jesus said, \"Let them come to me,\" and he hugged and blessed them."),
        Story("The good Samaritan", "🤝", "Luke 10", "A man was hurt by the road. Others walked past, but a stranger stopped, helped him, and took care of him. Jesus said, be like him."),
        Story("Zacchaeus in the tree", "🌳", "Luke 19", "Zacchaeus was too short to see Jesus, so he climbed a tree. Jesus called him by name and went to his house, and Zacchaeus changed his heart."),
        Story("Jesus is alive!", "🌅", "Matthew 28", "Jesus died on the cross, but on the third day the tomb was empty. Jesus is alive, and he is with us always.")
    )

    /** Ages 2–5 get the short prayers only. */
    fun prayersFor(age: Int) = PRAYERS.filter { age >= 6 || it.young }
}
