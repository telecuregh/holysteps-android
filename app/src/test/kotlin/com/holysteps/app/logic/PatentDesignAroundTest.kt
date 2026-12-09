package com.holysteps.app.logic

import com.holysteps.app.data.Challenge
import com.holysteps.app.data.ChallengeMetric
import com.holysteps.app.data.ChallengeStatus
import com.holysteps.app.data.LegacyStreakBadges
import com.holysteps.app.data.LivingHome
import com.holysteps.app.data.StreakRewards
import com.holysteps.app.data.UpgradeMoments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Patent design-arounds P2 (walking-streak rewards, Nike US 9,375,608 family) and P4 (readiness guardrails, the WHOOP
 * patents in WHOOP v. Bevel), audit report 11 §3.1 and §3.2. These fail if a step-goal streak milestone reward, a
 * step-goal challenge completion bonus or a numeric readiness score comes back.
 */
class PatentDesignAroundTest {

    // ── P2: the walking (step-goal) streak is a plain counter ──

    @Test fun everyStepGoalDayEarnsTheSameFlatPoints() {
        assertEquals(20, StreakRewards.walkGoalDayPoints())
        val award = src("com/holysteps/app/data/AppViewModel.kt")
            .substringAfter("private fun MutablePreferences.awardWalkGoal(").substringBefore("\n}\n")
        assertFalse(award.contains("milestoneBonus"))
        assertFalse(award.contains("walking streak!"))
        assertFalse(award.contains("big = true"))
        assertTrue(award.contains("StreakRewards.walkGoalDayPoints()"))
    }

    @Test fun stepGoalChallengesEarnPerDayWithNoCompletionBonus() {
        assertEquals(5, StreakRewards.challengeDayPoints(ChallengeMetric.STEP_GOAL))
        for (days in listOf(7, 14, 30, 100)) assertEquals(0, StreakRewards.challengeCompletionBonus(ChallengeMetric.STEP_GOAL, days))
        assertFalse(StreakRewards.celebratesCompletion(ChallengeMetric.STEP_GOAL))
        // Prayer (practice) challenges are not athletic activity and keep their bonus and celebration.
        assertEquals(35, StreakRewards.challengeCompletionBonus(ChallengeMetric.PRAYER, 7))
        assertEquals(100, StreakRewards.challengeCompletionBonus(ChallengeMetric.PRAYER, 40))
        assertTrue(StreakRewards.celebratesCompletion(ChallengeMetric.PRAYER))
        val vm = src("com/holysteps/app/data/AppViewModel.kt").substringAfter("private fun maybeAdvanceChallenges()").substringBefore("// ── Real money")
        assertTrue(vm.contains("StreakRewards.challengeDayPoints(c.metric)"))
        assertTrue(vm.contains("completed.filter { StreakRewards.celebratesCompletion(it.metric) }"))
        assertFalse(vm.contains("durationDays * 5"))
    }

    @Test fun noUpgradeMomentForAWalkingStreak() {
        fun pick(walk: Int, prayer: Int, faith: Boolean = true) = UpgradeMoments.pick(UpgradeMoments.Inputs(
            faith = faith, name = "Sam", goals = emptySet(), hasPlan = false, trialOpen = false, walkStreak = walk,
            prayerStreak = prayer, devotionalDay = 1, pending = "", shown = emptySet(), lastShownAt = 0L, now = 10L * 86_400_000L))
        for (n in listOf(3, 7, 14, 30, 60, 100, 365)) {
            assertNull("walk streak $n", pick(walk = n, prayer = 0))
            assertNull("walk streak $n, wellness", pick(walk = n, prayer = 0, faith = false))
        }
        val prayer = pick(walk = 0, prayer = 7)
        assertNotNull(prayer); assertEquals("streak7", prayer!!.kind)
        assertFalse(prayer.body.contains("walk"))
    }

    @Test fun noHomeLineOrBadgeForWalkingStreakMilestones() {
        for (n in LivingHome.MILESTONES) {
            val t = LivingHome.Today(today = "2026-12-04", hour = 15, faith = true, walkStreak = n)
            assertFalse(LivingHome.heroLine(t).contains("walking in a row"))
        }
        val rewards = src("com/holysteps/app/ui/screens/RewardsScreen.kt")
        assertFalse(rewards.contains("walkStreakDays >="))
        // The old walking-streak badges show only for people who had them before the change (never taken back).
        assertTrue(rewards.contains("if (legacy.walk7) Triple(\"🚶\", \"7-Day Walk Streak\", true)"))
        assertTrue(rewards.contains("if (legacy.walk30) Triple(\"🏅\", \"30-Day Walk Streak\", true)"))
        val home = src("com/holysteps/app/ui/screens/HomeScreen.kt")
        assertFalse(home.contains("walkStreakDays in LivingHome.MILESTONES"))
    }

    @Test fun whatWasEarnedBeforeTheChangeIsKept() {
        fun c(id: String, m: ChallengeMetric, st: ChallengeStatus) =
            Challenge(id = id, metric = m, durationDays = 7, stakeCents = 0, bonusPercent = 0, startDate = "2026-11-01", status = st)
        val before = listOf(c("a", ChallengeMetric.STEP_GOAL, ChallengeStatus.SUCCEEDED), c("b", ChallengeMetric.PRAYER, ChallengeStatus.SUCCEEDED),
            c("x", ChallengeMetric.STEP_GOAL, ChallengeStatus.FAILED))
        val snap = LegacyStreakBadges.take(walkStreakDays = 31, challenges = before)
        assertTrue(snap.walk7 && snap.walk30)
        assertEquals(setOf("a"), snap.stepPledgesKept)
        assertEquals(snap, LegacyStreakBadges.parse(LegacyStreakBadges.serialize(snap)))
        assertEquals(LegacyStreakBadges.Snapshot(), LegacyStreakBadges.parse(null))
        // Both pledges kept before still count; a step-goal pledge kept after the change doesn't; prayer ones always do.
        val after = before + c("d", ChallengeMetric.STEP_GOAL, ChallengeStatus.SUCCEEDED) + c("e", ChallengeMetric.PRAYER, ChallengeStatus.SUCCEEDED)
        assertEquals(2, LegacyStreakBadges.challengesWon(before, snap))
        assertEquals(3, LegacyStreakBadges.challengesWon(after, snap))
        // Someone with a short streak at the change gets no walking-streak badge later, however long the streak grows.
        assertFalse(LegacyStreakBadges.take(6, emptyList()).walk7)
    }

    // ── P4: readiness is a word, never a number; no sleep need or time-in-bed target ──

    @Test fun readinessIsNeverShownAsANumber() {
        val card = src("com/holysteps/app/ui/screens/BodyBasicsScreens.kt").substringAfter("fun ReadinessCard(").substringBefore("\n}\n")
        assertFalse(card.contains("r.score"))
        assertFalse(card.contains("readiness number"))
        for (path in listOf("com/holysteps/app/ui/screens/BodyBasicsScreens.kt", "com/holysteps/app/ui/screens/MensHealthScreen.kt",
                "com/holysteps/app/ui/screens/HealthConnectScreens.kt")) {
            assertFalse(path, Regex("""\$\{?\w*[rR]eadiness\w*\.score""").containsMatchIn(src(path)))
        }
    }

    @Test fun noSleepNeedTimeInBedOrRecoveryScoreAnywhere() {
        val banned = Regex("(?i)sleep ?need|sleepNeed|sleep ?debt|time ?in ?bed|timeInBed|recovery ?score|readiness ?score|body ?battery|today'?s reserve")
        val roots = listOf("src/main/kotlin", "app/src/main/kotlin").map(::File).filter { it.isDirectory }
        val hits = roots.flatMap { root -> root.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { f ->
            f.readLines().withIndex().filter { (_, line) ->
                val t = line.trim()
                !t.startsWith("//") && !t.startsWith("*") && !t.startsWith("/*") && banned.containsMatchIn(line)
            }.map { "${f.name}:${it.index + 1}" }
        } }
        assertTrue(hits.joinToString(), hits.isEmpty())
    }

    @Test fun cyclePhaseComesFromLoggedDatesNotHeartData() {
        val vm = src("com/holysteps/app/data/AppViewModel.kt")
        val phase = vm.substringAfter("val cyclePhase = cyclePhaseFor(").substringBefore("\n\n")
        assertFalse(Regex("(?i)heart|hrv|restingHr|rhr|respirat").containsMatchIn(phase))
        for (path in listOf("com/holysteps/app/data/CycleForecast.kt", "com/holysteps/app/data/CycleSigns.kt")) {
            val f = listOf(File("src/main/kotlin/$path"), File("app/src/main/kotlin/$path")).firstOrNull { it.exists() } ?: continue
            assertFalse(path, Regex("(?i)restingHr|hrvMs|heartRate").containsMatchIn(f.readText()))
        }
    }

    private fun src(path: String): String =
        listOf(File("src/main/kotlin/$path"), File("app/src/main/kotlin/$path")).first { it.exists() }.readText()
}
