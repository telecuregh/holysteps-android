package com.holysteps.app.logic

import com.holysteps.app.audio.*
import com.holysteps.app.data.FreedomKind
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class WorshipMusicTest {
    private fun ctx(phase: MusicPhase = MusicPhase.ANY, kind: FreedomKind? = null, asked: MusicNeed? = null, hour: Int = 14, day: Int = 100) =
        MusicContext(phase, kind?.musicNeeds().orEmpty(), asked, hour, day)

    @Test fun everySongHasItsFileAndSaneData() {
        val ids = WORSHIP_TRACKS.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(10, WORSHIP_TRACKS.size)
        WORSHIP_TRACKS.forEach { t ->
            val f = File("src/main/assets/${t.assetPath}")
            assertTrue("missing ${f.path}", f.exists() && f.length() > 1_000_000)
            assertTrue(t.needs.isNotEmpty() && t.needs.size == t.needs.toSet().size)
            assertTrue(t.title.isNotBlank() && t.about.isNotBlank() && t.scripture.isNotBlank())
            assertTrue(t.seconds in 120..400)
        }
    }

    @Test fun everyNeedHasASongAndEveryStruggleHasNeeds() {
        MusicNeed.values().forEach { n -> assertTrue("no song for $n", tracksForNeed(n).isNotEmpty()) }
        FreedomKind.values().forEach { k -> assertTrue(k.musicNeeds().isNotEmpty()) }
    }

    @Test fun urgeAndSlipGetTheirSongs() {
        assertEquals("the_battle_is_not_mine", recommendTracks(ctx(MusicPhase.URGE), 1).single().id)
        val slip = recommendTracks(ctx(MusicPhase.AFTER_SLIP), 2).map { it.id }.toSet()
        assertEquals(setOf("remember_me", "a_second_time"), slip)
    }

    @Test fun struggleShapesTheMatch() {
        assertEquals("manna_in_the_morning", recommendTracks(ctx(kind = FreedomKind.GAMBLING), 1).single().id)
        assertTrue("hold_up_my_arms" in recommendTracks(ctx(MusicPhase.URGE, FreedomKind.ALCOHOL), 3).map { it.id })
        assertTrue("remember_me" in recommendTracks(ctx(MusicPhase.AFTER_SLIP, FreedomKind.PORN), 2).map { it.id })
    }

    @Test fun askedNeedWins() {
        assertEquals("water_into_wine", recommendTracks(ctx(asked = MusicNeed.MARRIAGE), 1).single().id)
        assertEquals("he_sat_down_beside_me", recommendTracks(ctx(asked = MusicNeed.GRIEF, kind = FreedomKind.PORN), 1).first().id)
        // a chosen need beats the time of day
        assertEquals("water_into_wine", recommendTracks(ctx(asked = MusicNeed.MARRIAGE, hour = 2), 1).single().id)
    }

    @Test fun timeOfDayAndWalking() {
        assertEquals("midnight_praise", recommendTracks(ctx(hour = 1), 1).single().id)
        assertEquals("manna_in_the_morning", recommendTracks(ctx(hour = 7), 1).single().id)
        recommendTracks(ctx(MusicPhase.WALKING), 3).forEach { assertNotEquals(MusicFeel.GENTLE, it.feel) }
        assertEquals(MusicFeel.LIFT, recommendTracks(ctx(MusicPhase.WALKING), 1).single().feel)
    }

    @Test fun neverEmptyAndStable() {
        assertEquals(3, recommendTracks(ctx(), 3).size)
        assertEquals(WORSHIP_TRACKS.size, recommendTracks(ctx(), 99).size)
        assertTrue(recommendTracks(ctx(), 0).isEmpty())
        assertEquals(recommendTracks(ctx(day = 5), 3).map { it.id }, recommendTracks(ctx(day = 5), 3).map { it.id })
        // odd hours and day keys never crash
        listOf(-5, 0, 23, 24, 99).forEach { recommendTracks(ctx(hour = it, day = -3), 2) }
    }

    @Test fun assetSourceIsUsedForPlayback() {
        val item = worshipItem(WORSHIP_TRACKS.first())
        assertTrue(item.source is MusicSource.Asset)
        assertTrue(item.id.startsWith("worship:"))
    }
}
