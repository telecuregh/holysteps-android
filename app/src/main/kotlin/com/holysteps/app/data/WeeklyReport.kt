package com.holysteps.app.data

import java.util.Locale
import kotlin.math.roundToInt

/**
 * The weekly whole-person report: body, sleep, mind and faith side by side, and, the part no single tracker can
 * do, what actually helps this person, found by comparing their own days (mood on days with a walk vs without,
 * energy after a sleep story, sleep after morning light). Everything is computed on the phone from their own logs.
 */
object WeeklyReport {
    data class Input(
        val today: String,
        val faith: Boolean,
        val stepGoal: Int,
        val stepHistory: Map<String, Int>,
        val checkIns: List<DailyCheckIn>,
        val coachDays: Set<String>,
        val sleepByDay: Map<String, Int> = emptyMap(),
        val soundNights: List<SleepSounds.Night> = emptyList(),
        val storyWakeDays: Set<String> = emptySet(),
        val lightDays: Set<String> = emptySet(),
        val calm: List<CalmReading> = emptyList(),
        val breath: List<BreathPace.Reading> = emptyList(),
        val prayerStreak: Int = 0,
        val nowMs: Long = System.currentTimeMillis(),
        /** Last 7 days: active minutes from walks plus workouts, and days with strength work (null = not known). */
        val activeMinutes: Int? = null,
        val strengthDays: Int? = null
    )

    data class Section(val emoji: String, val title: String, val lines: List<String>)
    data class Report(val sections: List<Section>, val helps: List<String>, val focus: String, val hasEnough: Boolean)

    private fun days(today: String, from: Int, to: Int) = (from..to).map { SeasonDates.plusDays(today, -it) }
    private fun f1(x: Double) = "%.1f".format(Locale.US, x)

    /** One comparison: the average of [value] on days in [set] against days not in it, when each side has 3+ days. */
    internal fun compare(days: List<String>, set: Set<String>, value: (String) -> Double?): Pair<Double, Double>? {
        val with = days.filter { it in set }.mapNotNull(value)
        val without = days.filter { it !in set }.mapNotNull(value)
        return if (with.size < 3 || without.size < 3) null else with.average() to without.average()
    }

    fun build(i: Input): Report {
        val week = days(i.today, 0, 6)
        val prev = days(i.today, 7, 13)
        val month = days(i.today, 0, 27)
        val sections = ArrayList<Section>()

        // Body
        val steps = week.mapNotNull { i.stepHistory[it] }
        val stepsPrev = prev.mapNotNull { i.stepHistory[it] }
        val body = ArrayList<String>()
        if (steps.isNotEmpty()) {
            val avg = steps.average().roundToInt()
            body += "Steps: about ${"%,d".format(Locale.US, avg)} a day" + (if (stepsPrev.isNotEmpty()) {
                val p = stepsPrev.average().roundToInt(); val d = avg - p
                if (d >= 500) ", up ${"%,d".format(Locale.US, d)} on last week" else if (d <= -500) ", down ${"%,d".format(Locale.US, -d)} on last week" else ", about the same as last week"
            } else "") + "."
            body += if (steps.size == 1) "Goal reached on ${steps.count { it >= i.stepGoal }} of 1 day." else "Goal reached on ${steps.count { it >= i.stepGoal }} of ${steps.size} days."
        }
        val workouts = week.count { it in i.coachDays }
        if (workouts > 0) body += "Workouts: $workouts this week."
        // The US activity guidelines: 150 active minutes (walks and workouts) and strength work on 2 days a week.
        i.activeMinutes?.takeIf { it > 0 }?.let { m ->
            body += if (m >= WEEKLY_ACTIVE_TARGET_MIN) "Active minutes: $m, past the $WEEKLY_ACTIVE_TARGET_MIN a week guidelines recommend."
                else "Active minutes: $m of $WEEKLY_ACTIVE_TARGET_MIN, from walks and workouts."
        }
        i.strengthDays?.let { d ->
            if (d > 0 || (i.activeMinutes ?: 0) > 0) body += if (d >= WEEKLY_STRENGTH_TARGET_DAYS) "Strength days: $d, the $WEEKLY_STRENGTH_TARGET_DAYS a week guidelines recommend."
                else "Strength days: $d of $WEEKLY_STRENGTH_TARGET_DAYS."
        }
        if (body.isNotEmpty()) sections += Section("💪", "Body", body)

        // Sleep
        val sleep = ArrayList<String>()
        val mins = week.mapNotNull { i.sleepByDay[it] }.filter { it in 120..960 }
        if (mins.isNotEmpty()) sleep += "Sleep: ${hoursMinutes(mins.average().roundToInt())} a night on average (${mins.count { it >= 420 }} nights of 7 hours or more)."
        val nights = i.soundNights.filter { n -> week.any { SeasonDates.daysBetween(it, dateOf(n.endMs)) == 0 } }
        if (nights.isNotEmpty()) {
            // Only what was counted: a night with coughing or snoring switched off adds nothing to that total.
            val parts = listOfNotNull(
                nights.filter { it.countedCoughs }.takeIf { it.isNotEmpty() }?.let { "${it.sumOf { n -> n.coughs }} coughs" },
                nights.filter { it.countedSnoring }.takeIf { it.isNotEmpty() }?.let { "about ${it.sumOf { n -> n.snoreMinutes }} minutes of snoring" })
            if (parts.isNotEmpty()) sleep += "Sleep sounds, ${nights.size} night${if (nights.size == 1) "" else "s"}: ${parts.joinToString(", ")}."
        }
        val stories = week.count { it in i.storyWakeDays }
        if (stories > 0) sleep += "${if (i.faith) "Bible bedtime stories or night prayers" else "Bedtime stories or wind-downs"} on $stories night${if (stories == 1) "" else "s"}."
        if (sleep.isNotEmpty()) sections += Section("🌙", "Sleep", sleep)

        // Mind
        val mind = ArrayList<String>()
        val ci = i.checkIns.filter { it.date in week }
        if (ci.isNotEmpty()) {
            mind += "Mood ${f1(ci.map { it.mood }.average())}/5 · energy ${f1(ci.map { it.energy }.average())}/5 · clarity ${f1(ci.map { it.clarity }.average())}/5, over ${ci.size} check-in${if (ci.size == 1) "" else "s"}."
            val prevCi = i.checkIns.filter { it.date in prev }
            if (prevCi.size >= 2) {
                val d = ci.map { it.mood }.average() - prevCi.map { it.mood }.average()
                if (d >= 0.5) mind += "Your mood is brighter than last week." else if (d <= -0.5) mind += "Your mood is lower than last week. Be gentle with yourself."
            }
        }
        val weekMs = 7 * 86_400_000L
        val calmWeek = i.calm.filter { i.nowMs - it.atMs in 0..weekMs }
        if (calmWeek.isNotEmpty()) {
            mind += "Calm checks: ${calmWeek.size}, resting heart about ${calmWeek.filter { it.tag != CalmReading.TAG_AFTER }.ifEmpty { calmWeek }.map { it.bpm }.average().roundToInt()} bpm."
            val ch = CalmLog.changes(calmWeek)
            if (ch.isNotEmpty()) mind += "Your sessions slowed your heart by ${f1(ch.map { it.bpmDrop.toDouble() }.average().coerceAtLeast(0.0))} bpm on average."
        }
        val br = i.breath.filter { i.nowMs - it.atMs in 0..weekMs }
        if (br.isNotEmpty()) mind += "Breathing pace about ${br.map { it.perMinute }.average().roundToInt()} breaths a minute at rest."
        val light = week.count { it in i.lightDays }
        if (light > 0) mind += "Morning light on $light day${if (light == 1) "" else "s"}."
        if (mind.isNotEmpty()) sections += Section("🧠", "Mind", mind)

        // Faith (or peace)
        val soul = ArrayList<String>()
        val peace = ci.filter { it.peace > 0 }
        if (peace.isNotEmpty()) soul += "${if (i.faith) "Peace with God" else "Inner peace"}: ${f1(peace.map { it.peace }.average())}/5."
        if (i.faith && i.prayerStreak > 0) soul += "Prayer streak: ${i.prayerStreak} day${if (i.prayerStreak == 1) "" else "s"}."
        if (soul.isNotEmpty()) sections += Section(if (i.faith) "🙏" else "🌿", if (i.faith) "Faith" else "Peace", soul)

        // What helps you: the person's own days, compared.
        val mood: (String) -> Double? = { d -> i.checkIns.lastOrNull { it.date == d }?.mood?.toDouble() }
        val energy: (String) -> Double? = { d -> i.checkIns.lastOrNull { it.date == d }?.energy?.toDouble() }
        val sleepMin: (String) -> Double? = { d -> i.sleepByDay[d]?.takeIf { it in 120..960 }?.toDouble() }
        val moved = month.filter { it in i.coachDays || (i.stepHistory[it] ?: 0) >= i.stepGoal }.toSet()
        val helps = ArrayList<String>()
        compare(month, moved, mood)?.let { (w, wo) -> if (w - wo >= 0.4) helps += "On days you move, your mood averages ${f1(w)} vs ${f1(wo)}." }
        compare(month, i.lightDays, mood)?.let { (w, wo) -> if (w - wo >= 0.4) helps += "Morning light lifts you: mood ${f1(w)} on those days vs ${f1(wo)}." }
        compare(month, i.storyWakeDays, energy)?.let { (w, wo) -> if (w - wo >= 0.4) helps += "After a ${if (i.faith) "Bible bedtime story" else "sleep story"}, your energy the next day averages ${f1(w)} vs ${f1(wo)}." }
        compare(month, i.lightDays.map { SeasonDates.plusDays(it, 1) }.toSet(), sleepMin)?.let { (w, wo) -> if (w - wo >= 15) helps += "You sleep about ${(w - wo).roundToInt()} minutes longer after mornings with light." }
        val rested = month.filter { (i.sleepByDay[it] ?: 0) >= 420 }.toSet()
        compare(month, rested, energy)?.let { (w, wo) -> if (w - wo >= 0.4) helps += "After 7+ hours of sleep your energy averages ${f1(w)} vs ${f1(wo)}." }
        CalmLog.whatCalmsMost(CalmLog.changes(i.calm)).firstOrNull()?.let { b ->
            sanctuaryJourneyById(b.sessionId)?.let { j -> if (b.avgBpmDrop >= 2) helps += "\"${j.title}\" calms you most: your heart slows about ${b.avgBpmDrop.roundToInt()} bpm." }
        }

        val avgSleep = mins.takeIf { it.size >= 3 }?.average()
        val moodAvg = ci.takeIf { it.size >= 3 }?.map { it.mood }?.average()
        val stepAvg = steps.takeIf { it.size >= 3 }?.average()
        val focus = when {
            avgSleep != null && avgSleep < 390 -> "This week: protect your sleep. Same bedtime each night, screens down 30 minutes before, and a ${if (i.faith) "night prayer" else "wind-down"} to help you settle."
            moodAvg != null && moodAvg < 2.8 -> "This week: be kind to yourself. A short walk in daylight, a calm session, and one person you talk to each day." +
                " If low mood lasts more than two weeks, talking to a doctor or counselor can really help."
            stepAvg != null && stepAvg < i.stepGoal * 0.6 -> "This week: a little more movement. Add one 10-minute walk a day, ideally in the morning light."
            helps.isNotEmpty() -> "This week: do more of what works for you. ${helps.first()}"
            else -> "This week: keep your rhythm, and check in each day so the report can show what helps you most."
        }
        val enough = sections.sumOf { it.lines.size } >= 3
        return Report(sections, helps, focus, enough)
    }

    private fun dateOf(ms: Long): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(ms))
}

fun AppState.weeklyReport(soundNights: List<SleepSounds.Night>): WeeklyReport.Report = WeeklyReport.build(
    WeeklyReport.Input(
        today = todayString(), faith = user.contentMode.isFaith, stepGoal = user.stepGoal,
        stepHistory = stepHistory + (todayString() to todaySteps), checkIns = checkIns, coachDays = coachLog.map { it.date }.toSet(),
        sleepByDay = wearForInsights()?.sleepByDay ?: emptyMap(), soundNights = soundNights, storyWakeDays = sleepListenDays,
        lightDays = morningLightDays, calm = calmChecks, breath = breathReadings, prayerStreak = prayerStreakDays,
        activeMinutes = lastNDates(todayString(), 7).toSet().let { d -> walkRecords.filter { recordDate(it) in d }.sumOf { it.activeMinutes } + workoutActiveMinutes(coachLog, d) },
        strengthDays = strengthDaysOn(lastNDates(todayString(), 7).toSet())
    )
)
