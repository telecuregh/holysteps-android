package com.holysteps.app.qa2

import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.data.BibleStudies
import com.holysteps.app.data.paidJourneyPackIds
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * QA round 2: Grace's Bible studies. The recorder lists every study but the two free ones in the server's premium.json
 * (regenerate_bible_studies.py --gate-premium), and the server answers 403 for them without a plan. The app didn't count
 * them as paid, so "Save every session for offline use" without the Faith plan tried them, always ended with "Some
 * downloads didn't finish", and its count never reached "Every session is saved".
 */
class PaidStudyPacksTest {
    private fun file(vararg candidates: String): File = candidates.map { File(it) }.first { it.exists() }
    private val main get() = file("src/main", "app/src/main")
    private val studies by lazy { BibleStudies.parse(File(main, "assets/bible_studies.json").readText()) }
    private var before: List<BibleStudies.Study> = emptyList()

    @Before fun load() { before = BibleStudies.ALL; BibleStudies.use(studies) }
    @After fun restore() { BibleStudies.use(before) }

    @Test fun paid_studies_are_paid_packs_and_the_free_two_are_not() {
        val paid = paidJourneyPackIds()
        assertEquals(setOf("study_who_is_jesus", "study_prayer"), BibleStudies.FREE)
        studies.forEach { s ->
            val pack = VoicePacks.journeyPackId(s.journey.id)
            assertEquals("j_${s.journey.id}", pack)
            assertEquals(pack, s.journey.id !in BibleStudies.FREE, pack in paid)
        }
        assertTrue(studies.count { VoicePacks.journeyPackId(it.journey.id) in paid } >= 59)
    }

    @Test fun teen_paid_items_are_paid_packs_too() {
        val packs = com.holysteps.app.data.TeenNarration.PACKS.mapNotNull { id ->
            File(main, "assets/teen/${id}_en.json").takeIf { it.exists() }?.let { com.holysteps.app.data.TeenContent.parse(it.readText()) }
        }
        assertEquals(com.holysteps.app.data.TeenNarration.PACKS.size, packs.size)
        val paid = com.holysteps.app.data.TeenNarration.paidPackIds(packs)
        val items = packs.flatMap { it.entries }.filter { it.narrated }
        assertTrue(items.isNotEmpty())
        items.forEach { e -> assertEquals(e.id, !e.free, "j_${e.id}" in paid) }
        assertTrue(paid.size >= 40)
        assertTrue(File(main, "kotlin/com/holysteps/app/data/Sanctuary.kt").readText().contains("TeenNarration.paidPackIds()"))
    }

    @Test fun the_offline_count_leaves_out_what_a_free_account_never_downloads() {
        val packs = mapOf(
            "j_study_prayer" to ("j_study_prayer.0123456789ab.pack" to 100L),
            "j_study_grace" to ("j_study_grace.0123456789ab.pack" to 200L),
            "breath" to ("breath.0123456789ab.pack" to 50L),
        )
        val onPhone = setOf("breath.0123456789ab.pack")
        val free = VoicePacks.missingPacks(packs, setOf("j_study_grace")) { name, _ -> name in onPhone }
        assertEquals(listOf("j_study_prayer.0123456789ab.pack" to 100L), free)
        val all = VoicePacks.missingPacks(packs, emptySet()) { name, _ -> name in onPhone }
        assertEquals(2, all.size)
        // Once the free packs are saved, a free account sees "Every session is saved".
        assertTrue(VoicePacks.missingPacks(packs, setOf("j_study_grace")) { name, _ -> name != "j_study_grace.0123456789ab.pack" }.isEmpty())
    }

    @Test fun the_offline_row_passes_the_plan_to_the_count() {
        val ui = File(main, "kotlin/com/holysteps/app/ui/screens/AudioPrayerScreen.kt").readText()
        assertTrue(ui.contains("VoicePacks.pendingDownload(context, voice, includePaid)"))
        assertFalse(ui.contains("VoicePacks.pendingDownload(context, voice)"))
    }
}
