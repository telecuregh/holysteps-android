package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The bundled daily-motivation content (shared with iOS) and how the widget picks from it. */
class MotivationTest {
    private fun file(path: String) = File(path).takeIf { it.exists() } ?: File("app/$path")
    private val raw = file("src/main/assets/motivation/motivation_v1.json").readText()
    private val content = MotivationContent.parse(raw)
    private val langs = MotivationContent.LANGS

    private val faithWords = Regex(
        "\\b(god|lord|jesus|christ|bible|scripture|pray|prayer|praying|amen|holy spirit|gott|herr|herrn|jesus|bibel|gebet|beten|dios|señor|jesús|biblia|oración|orar|dio|signore|gesù|bibbia|preghiera|pregare|prega)\\b",
        RegexOption.IGNORE_CASE)
    // Teen-safe and no body-image talk anywhere: nothing about weight, calories, dieting or looks.
    private val bodyImage = Regex(
        "\\b(weight|pounds?|calories?|diet|dieting|fat|slim|skinny|thin|bikini|gewicht|kalorien|diät|abnehmen|schlank|peso|calorías|dieta|adelgazar|delgad[oa]|calorie|dimagrire|magr[oa])\\b",
        RegexOption.IGNORE_CASE)
    private val medical = Regex(
        "\\b(cure|cures|treatment|therapy|disease|diagnos\\w*|anxiety disorder|depression|blood pressure|immune|immunity)\\b",
        RegexOption.IGNORE_CASE)
    private val emoji = Regex("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{1F900}-\\x{1F9FF}]")

    @Test fun fileShape() {
        val root = JSONObject(raw)
        assertEquals(1, root.getInt("version"))
        assertEquals(1, content.version)
        assertTrue("about ten topics", content.topics.size in 10..14)
        assertEquals("topic ids are unique", content.topics.size, content.topics.map { it.id }.toSet().size)
        assertEquals("message ids are unique", content.messages.size, content.messages.map { it.id }.toSet().size)
        content.messages.forEach { assertTrue("id ${it.id} starts with its topic", it.id.startsWith(it.topic + "-")) }
    }

    @Test fun everyTopicAndMessageHasAllFiveLanguages() {
        for (t in content.topics) for (l in langs) {
            assertFalse("${t.id} label $l", t.label[l].isNullOrBlank())
            assertFalse("${t.id} blurb $l", t.blurb[l].isNullOrBlank())
        }
        for (m in content.messages) for (l in langs) assertFalse("${m.id} $l", m.text[l].isNullOrBlank())
        // Translated, not English left in place.
        for (m in content.messages) for (l in langs - "en") assertNotEquals("${m.id} $l is English", m.text["en"], m.text[l])
    }

    @Test fun topicIdsAreValidAndEachTopicHasAtLeastFortyMessages() {
        val ids = content.topics.map { it.id }.toSet()
        content.messages.forEach { assertTrue("unknown topic ${it.topic} in ${it.id}", it.topic in ids) }
        content.topics.forEach { assertTrue("${it.id} has ${content.messagesFor(it.id).size}", content.messagesFor(it.id).size >= 40) }
    }

    @Test fun messagesFitAWidget() {
        for (m in content.messages) {
            assertTrue("${m.id} is ${m.text["en"]!!.length} chars in English", m.text["en"]!!.length <= 140)
            for (l in langs) assertTrue("${m.id} $l too long", m.text[l]!!.length <= 175)
        }
        // No longer than the verses the widget already shows (up to 190 characters), so it fits wherever they fit.
        val longestVerse = (ScriptureWidget.MORNING_VERSES + ScriptureWidget.AFTERNOON_VERSES + ScriptureWidget.EVENING_VERSES).maxOf { it.text.length }
        assertTrue(content.messages.maxOf { it.text["en"]!!.length } <= longestVerse)
    }

    @Test fun flagsAreRespected() {
        val faithTopics = content.topics.filter { it.faith }.map { it.id }.toSet()
        assertEquals(setOf("faith", "scripture"), faithTopics)
        assertEquals("only parenting is for adults", setOf("parenting"), content.topics.filter { !it.teen }.map { it.id }.toSet())
        // Faith words only in faith topics (Wellness mode may show the others), in every language.
        content.messages.filter { it.topic !in faithTopics }.forEach { m ->
            for (l in langs) assertFalse("faith word in ${m.id} ($l): ${m.text[l]}", faithWords.containsMatchIn(m.text[l]!!))
        }
        content.topics.filter { !it.faith }.forEach { t ->
            for (l in langs) assertFalse("faith word in ${t.id} label", faithWords.containsMatchIn(t.label[l]!! + " " + t.blurb[l]!!))
        }
        // Bible verses carry a KJV reference, and only scripture has references.
        content.messages.forEach { m ->
            if (m.topic == "scripture") assertTrue("${m.id} needs a KJV reference", m.ref?.endsWith("(KJV)") == true)
            else assertNull("${m.id} is original writing, no reference", m.ref)
        }
    }

    @Test fun wordingRules() {
        for (m in content.messages) for (l in langs) {
            val t = m.text[l]!!
            assertFalse("emoji in ${m.id} $l", emoji.containsMatchIn(t))
            // Bible wording is quoted as written ("peso" is a burden in Riveduta's Psalm 55:22); our own writing is checked.
            if (m.topic != "scripture") {
                assertFalse("body-image words in ${m.id} $l: $t", bodyImage.containsMatchIn(t))
                assertFalse("medical claim in ${m.id} $l: $t", medical.containsMatchIn(t))
            }
            assertFalse("${m.id}: never a health app", t.contains("health app", true) || t.contains("Gesundheits-App", true))
            assertFalse("${m.id}: no AI wording", Regex("\\b(AI|KI|IA)\\b").containsMatchIn(t))
        }
    }

    @Test fun wellnessAndTeenModeHideTopics() {
        val all = content.allowedTopics(faith = true, teen = false).map { it.id }
        assertEquals(content.topics.map { it.id }, all)
        val wellness = content.allowedTopics(faith = false, teen = false).map { it.id }
        assertFalse("faith" in wellness); assertFalse("scripture" in wellness); assertTrue("parenting" in wellness)
        val teen = content.allowedTopics(faith = true, teen = true).map { it.id }
        assertFalse("parenting" in teen); assertTrue("scripture" in teen)
        val teenWellness = content.allowedTopics(faith = false, teen = true)
        assertTrue(teenWellness.none { it.faith || !it.teen })
    }

    @Test fun anEarlierFaithChoiceNeverShowsInWellnessMode() {
        val chosen = setOf("scripture", "gratitude", "parenting")
        assertEquals(listOf("scripture", "gratitude", "parenting"), content.effectiveTopics(chosen, faith = true, teen = false))
        assertEquals(listOf("gratitude", "parenting"), content.effectiveTopics(chosen, faith = false, teen = false))
        assertEquals(listOf("gratitude"), content.effectiveTopics(chosen, faith = false, teen = true))
        assertEquals(emptyList<String>(), content.effectiveTopics(setOf("faith"), faith = false, teen = false))
        // In Wellness mode nothing from a faith topic is ever picked.
        val topics = content.effectiveTopics(setOf("faith", "scripture", "rest"), faith = false, teen = false)
        for (c in 0L until 500L) assertEquals("rest", content.pick(topics, c)!!.topic)
    }

    @Test fun strideIsCoprime() {
        fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
        for (n in 1..300) assertEquals("n=$n", 1L, gcd(MotivationContent.strideFor(n), n.toLong()))
    }

    @Test fun noRepeatsUntilATopicIsUsedUp() {
        for (t in content.topics) {
            val n = content.messagesFor(t.id).size
            for (round in 0 until 3) {
                val seen = (0 until n).map { content.pick(listOf(t.id), round.toLong() * n + it)!!.id }
                assertEquals("${t.id} round $round repeats", n, seen.toSet().size)
            }
            // A new round starts somewhere else.
            assertNotEquals(content.pick(listOf(t.id), 0)!!.id, content.pick(listOf(t.id), n.toLong())!!.id)
        }
        // Several topics take turns, and each still runs through all its messages before repeating.
        val topics = listOf("strength", "gratitude", "rest")
        val picks = (0L until 3L * 40).map { content.pick(topics, it)!! }
        assertEquals(listOf("strength", "gratitude", "rest", "strength"), picks.take(4).map { it.topic })
        for (t in topics) { val ids = picks.filter { it.topic == t }.map { it.id }; assertEquals(ids.size, ids.toSet().size) }
    }

    @Test fun pickIsDeterministicAndSafe() {
        val topics = listOf("faith", "movement")
        assertEquals(content.pick(topics, 12345)!!.id, content.pick(topics, 12345)!!.id)
        assertNull(content.pick(emptyList(), 3))
        assertNull(content.pick(listOf("no-such-topic"), 3))
        assertNotNull(content.pick(topics, -7))
        assertNotNull(content.pick(topics, Long.MAX_VALUE))
    }

    @Test fun appLanguageAndReferences() {
        assertEquals("es-419", MotivationContent.langKey("es"))
        assertEquals("es-419", MotivationContent.langKey("es-419"))
        assertEquals("es-ES", MotivationContent.langKey("es-ES"))
        assertEquals("de", MotivationContent.langKey("de"))
        assertEquals("it", MotivationContent.langKey("it"))
        assertEquals("en", MotivationContent.langKey("fr"))
        val m = content.messagesFor("scripture").first()
        assertEquals(m.text["de"], MotivationContent.text(m.text, "de"))
        assertEquals(m.text["en"], MotivationContent.text(m.text, "pt-BR"))
        assertEquals("Psalm 46:1", MotivationContent.shownRef("Psalm 46:1 (KJV)"))
        assertEquals("“${m.text["en"]}”", ScriptureWidget.motivationText(m, "en"))
        val plain = content.messagesFor("rest").first()
        assertEquals(plain.text["it"], ScriptureWidget.motivationText(plain, "it"))
        assertEquals(content.topic("rest")!!.label["it"], ScriptureWidget.motivationRef(plain, content, "it"))
    }

    // ─── The widget ────────────────────────────────────────────────────────────────────────

    @Test fun offMeansTheWidgetIsExactlyAsBefore() {
        for (day in 20000..20020) for (slot in DaySlot.values()) for (faith in listOf(true, false)) for (large in listOf(true, false)) {
            val p = ScriptureWidget.plan(slot, faith, day, content, emptyList(), large)
            assertNull(p.motivation); assertTrue(p.showsWordToo)
            assertEquals(ScriptureWidget.wordFor(slot, faith, day), p.word)
            assertNull(ScriptureWidget.plan(slot, faith, day, null, listOf("rest"), large).motivation)
        }
    }

    @Test fun smallWidgetTakesTurnsAndLargeShowsBoth() {
        val topics = listOf("gratitude", "hope")
        var turns = 0; var slots = 0
        val counters = mutableListOf<Long>()
        for (day in 20400 until 20460) for (slot in DaySlot.values()) {
            slots++
            val small = ScriptureWidget.plan(slot, true, day, content, topics, large = false)
            if (small.motivation != null) { turns++; assertFalse(small.showsWordToo); counters += ScriptureWidget.motivationCounter(slot, day) }
            else assertTrue(small.showsWordToo)
            val big = ScriptureWidget.plan(slot, true, day, content, topics, large = true)
            assertNotNull(big.motivation); assertTrue(big.showsWordToo)
        }
        assertEquals("half the parts of the day", slots / 2, turns)
        // Turns are numbered one after another, so the no-repeat order holds on the small widget too.
        counters.zipWithNext().forEach { (a, b) -> assertEquals(a + 1, b) }
        // Every part of the day gets a message on alternate days.
        for (slot in DaySlot.values()) {
            assertNotEquals(ScriptureWidget.motivationTurn(slot, 20500), ScriptureWidget.motivationTurn(slot, 20501))
        }
    }

    @Test fun staleScriptureTopicCannotShowVersesWithoutFaith() {
        for (day in 20500..20506) for (large in listOf(true, false)) {
            val result = ScriptureWidget.plan(DaySlot.AFTERNOON, false, day, content, listOf("scripture"), large)
            assertNull(result.motivation)
        }
    }

    @Test fun sameDayAndSlotGiveTheSameMessage() {
        val topics = listOf("strength", "purpose")
        val a = ScriptureWidget.plan(DaySlot.AFTERNOON, false, 20501, content, topics, large = true)
        val b = ScriptureWidget.plan(DaySlot.AFTERNOON, false, 20501, content, topics, large = true)
        assertEquals(a, b)
        assertNotEquals(a.motivation, ScriptureWidget.plan(DaySlot.EVENING, false, 20501, content, topics, large = true).motivation)
    }

    @Test fun choiceIsOffUntilTurnedOnWithATopic() {
        val empty = androidx.datastore.preferences.core.emptyPreferences()
        assertFalse(Motivation.isOn(empty))
        assertTrue(Motivation.topics(empty).isEmpty())
    }
}
