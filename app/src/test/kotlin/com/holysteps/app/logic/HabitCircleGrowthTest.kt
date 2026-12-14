package com.holysteps.app.logic

import com.holysteps.app.data.ContentMode
import com.holysteps.app.data.HABIT_TEMPLATES
import com.holysteps.app.data.HabitCircleCampaign
import com.holysteps.app.data.HabitProof
import com.holysteps.app.data.PRAY_WALK_HEAL_40_ID
import com.holysteps.app.data.habitTemplatesFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import java.io.File

class HabitCircleGrowthTest {

    @Test
    fun fortyDayCampaignIsTheLeadFreeTemplate() {
        val campaign = HABIT_TEMPLATES.first()
        assertEquals(PRAY_WALK_HEAL_40_ID, campaign.id)
        assertEquals("40 Days: Pray. Walk. Heal.", campaign.title)
        assertEquals(40, campaign.days)
        assertSame(HabitProof.PRAY_AND_MOVE, campaign.proof)
        assertFalse(campaign.premium)
    }

    @Test
    fun wellnessGetsTheSameCampaignWithNeutralCopy() {
        val campaign = habitTemplatesFor(ContentMode.WELLNESS).single { it.id == PRAY_WALK_HEAL_40_ID }
        assertEquals("40 Days: Breathe. Walk. Heal.", campaign.title)
        assertEquals(40, campaign.days)
        assertSame(HabitProof.PRAY_AND_MOVE, campaign.proof)

        val copy = listOf(campaign.title, campaign.habit, campaign.blurb).joinToString(" ")
        assertFalse(copy, Regex("prayer|pray|god|jesus|bible|scripture|church|faith", RegexOption.IGNORE_CASE).containsMatchIn(copy))
    }

    @Test
    fun onlyCompletedCampaignMilestonesCanBeShared() {
        assertEquals(setOf(1, 7, 14, 21, 30, 40), HabitCircleCampaign.milestones)
        HabitCircleCampaign.milestones.forEach { day ->
            assertEquals(day, HabitCircleCampaign.shareableMilestone(PRAY_WALK_HEAL_40_ID, day, checkedIn = true))
            assertNull(HabitCircleCampaign.shareableMilestone(PRAY_WALK_HEAL_40_ID, day, checkedIn = false))
        }
        assertNull(HabitCircleCampaign.shareableMilestone(PRAY_WALK_HEAL_40_ID, 8, checkedIn = true))
        assertNull(HabitCircleCampaign.shareableMilestone("daily_prayer", 7, checkedIn = true))
        assertNull(HabitCircleCampaign.shareableMilestone(PRAY_WALK_HEAL_40_ID, null, checkedIn = true))
        assertTrue(HabitCircleCampaign.completedDaySeven(PRAY_WALK_HEAL_40_ID, 7, newlyCreated = true))
        assertFalse(HabitCircleCampaign.completedDaySeven(PRAY_WALK_HEAL_40_ID, 7, newlyCreated = false))
        assertFalse(HabitCircleCampaign.completedDaySeven(PRAY_WALK_HEAL_40_ID, 8, newlyCreated = true))
    }

    @Test
    fun campaignShareCopyFollowsContentModeAndStaysPrivacySafe() {
        val faithInvite = HabitCircleCampaign.inviteLead(faith = true)
        val neutralInvite = HabitCircleCampaign.inviteLead(faith = false)
        assertTrue(faithInvite.contains("pray", ignoreCase = true))
        assertFalse(neutralInvite.contains("pray", ignoreCase = true))
        assertFalse(neutralInvite.contains("faith", ignoreCase = true))

        for (faith in listOf(true, false)) {
            val copy = HabitCircleCampaign.milestoneMessage(21, faith)
            assertTrue(copy.contains("Day 21 of 40"))
            listOf("step count", "symptom", "location", "cycle", "prayer request").forEach { privateDetail ->
                assertFalse("Milestone copy exposed $privateDetail: $copy", copy.contains(privateDetail, ignoreCase = true))
            }
        }
    }

    @Test
    fun liveSpanishPackCoversEveryCampaignPhrase() {
        val asset = File("src/main/assets/i18n/es.json").takeIf { it.isFile }
            ?: File("app/src/main/assets/i18n/es.json")
        val pack = JSONObject(asset.readText())
        val required = listOf(
            "40 Days: Pray. Walk. Heal.",
            "40 Days: Breathe. Walk. Heal.",
            "Pray, then walk or move every day",
            "Pause, then walk or move every day",
            "A simple daily rhythm for your faith, body and healing — together.",
            "A simple daily rhythm for your mind, body and healing — together.",
            "Take 40 days to pray, walk and heal with me.",
            "Take 40 days to breathe, walk and heal with me.",
            "Day {0} of 40",
            "Day {0} of 40 complete: I prayed, moved and kept showing up.",
            "Day {0} of 40 complete: I paused, moved and kept showing up.",
            "Share your milestone",
            "Share this milestone",
            "Circle: {0}",
            "Invite to your circle"
        )
        required.forEach { key ->
            assertTrue("Spanish campaign translation missing: $key", pack.has(key) && pack.getString(key).isNotBlank())
        }
    }
}
