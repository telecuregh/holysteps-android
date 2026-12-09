package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class MissionsTest {
    @Test fun stepsCountFromTheMissionStart() {
        val h = mapOf("2026-11-10" to 9000, "2026-11-12" to 5000, "2026-11-13" to 4000)
        assertEquals(5000L + 6000L, Missions.stepsSince("2026-11-12", h, 6000, "2026-11-13"))   // today's live count is higher
        assertEquals(5000L + 4000L, Missions.stepsSince("2026-11-12", h, 100, "2026-11-13"))
        assertEquals(0L, Missions.stepsSince("", h, 6000, "2026-11-13"))
        assertEquals(0L, Missions.stepsSince("2026-11-20", h, 6000, "2026-11-13"))                // not started yet
    }

    @Test fun onlyThisMissionsMembersCount() {
        val doc = FaithLeagueDoc(memberUids = listOf("ama", "kofi", "esi"), missionName = "Walk to Kenya", missionKm = 1000, missionStart = "2026-11-12")
        val steps = listOf(
            "ama" to MissionStepDoc("Ama", 10_000, "2026-11-12"),
            "kofi" to MissionStepDoc("Kofi", 50_000, "2026-11-12"),
            "esi" to MissionStepDoc("Esi", 90_000, "2026-10-01"),       // an earlier mission
            "yaw" to MissionStepDoc("Yaw", 70_000, "2026-11-12"),       // left the group
            "abe" to MissionStepDoc("", 1, "2026-11-12")
        )
        val s = Missions.standings(doc, steps, "ama")
        assertEquals(listOf("kofi", "ama"), s.map { it.uid })
        assertTrue(s.first { it.uid == "ama" }.isSelf)
        assertEquals(50_000 * STEP_LENGTH_KM, s[0].km, 1e-9)
        assertTrue(Missions.standings(doc.copy(missionStart = ""), steps, "ama").isEmpty())
    }
}
