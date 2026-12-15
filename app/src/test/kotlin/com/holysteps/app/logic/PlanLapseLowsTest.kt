package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The plan-lapse audit's Android lows (L1-L4; L5 is narrowed by the H3 fix). */
class PlanLapseLowsTest {
    private val d = WebStore.DAY_MS
    private val now = 1_794_430_000_000L
    private fun src(path: String) = (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()

    @Test fun theLockedJournalCardOffersTheWholeJournal() {
        val j = src("ui/screens/JournalScreen.kt")
        assertTrue(j.contains("Text(JOURNAL_DOWNLOAD_ALL"))
        assertTrue(j.contains("DownloadMyDataDialog(onDismiss = { showDownload = false })"))
    }

    @Test fun myChurchStaysAsALockedTileForSomeoneWhoHadOne() {
        assertEquals(ChurchMemory.Tile.OPEN, ChurchMemory.tile(canUse = true, hadBefore = false))
        assertEquals(ChurchMemory.Tile.LOCKED, ChurchMemory.tile(canUse = false, hadBefore = true))
        assertEquals(ChurchMemory.Tile.HIDDEN, ChurchMemory.tile(canUse = false, hadBefore = false))
        assertTrue(ChurchMemory.LOCKED_SUB.contains("kept"))
        assertTrue(src("ui/screens/FaithScreen.kt").contains("locked = Feature.CHURCH.lockLabel(), lockedFor = Feature.CHURCH"))
    }

    @Test fun listeningRemindersStopSuggestingPaidSessionsOnceThePlanEnds() {
        assertTrue(ListenPlanner.premiumStillOk(true, now + d, now))
        assertFalse(ListenPlanner.premiumStillOk(true, now - 1, now))
        assertFalse(ListenPlanner.premiumStillOk(false, Long.MAX_VALUE, now))
        val faith = UserProfile(planEnds = PlanEnds(faith = now + 3 * d))
        assertEquals(now + 3 * d, faith.accessUntil(Feature.SANCTUARY_FULL, now))
        assertEquals(0L, UserProfile(planEnds = PlanEnds(faith = now - d)).accessUntil(Feature.SANCTUARY_FULL, now))
        assertEquals(Long.MAX_VALUE, UserProfile().accessUntil(Feature.BIBLE_AUDIO, now))
        listOf("ui/screens/AudioPrayerScreen.kt", "ui/screens/HomeParityCards.kt").forEach {
            assertTrue(it, src(it).contains("state.user.accessUntil(Feature.SANCTUARY_FULL)"))
        }
    }
}
