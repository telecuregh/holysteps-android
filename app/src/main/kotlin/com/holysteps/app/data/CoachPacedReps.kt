package com.holysteps.app.data

import com.holysteps.app.vision.SquatDepth

/**
 * How Form Coach counts reps.
 *
 * Patent design-around P1 (owner rule: never use someone's patent). Kaia Health's US 11,282,298 and 11,328,534 (now
 * Sword Health, in force to about 2038) claim a camera and a neural network that find body points, track a joint
 * angle, detect from that angle alone when each rep starts and ends, and judge each rep's time and depth (audit report
 * 11 §3.4). Form Coach used to do exactly that. It now uses coach-paced reps ([CoachPacedSet]): the coach sets the
 * tempo and calls every rep, and the camera only checks the body's position at each call.
 */
object FormCoachMode {
    /**
     * Automatic camera rep counting (FormCoachAnalyzer's angle state machine, and PoseTracker.track on iOS).
     * OFF, and nothing in the app can turn it on: PENDING ATTORNEY REVIEW of Kaia/Sword US 11,282,298 and 11,328,534.
     * The old code is kept so the feature isn't lost; switching it back on needs a patent attorney's written OK first.
     */
    const val AUTO_COUNT_ENABLED = false

    /** The one-time note for people who already had Form Coach when reps became coach-paced. */
    const val WHAT_CHANGED = "Form Coach now paces your reps. The coach sets the tempo and calls each rep, and at each " +
        "hold the camera checks your position. Your past sets and badges are all still here."
    const val WHAT_CHANGED_SEEN_KEY = "paced_note_seen"
}

/**
 * Coach-paced reps: one set of Form Coach.
 *
 * The coach sets the tempo and calls every rep: the move ("Go down."), "Hold." at the bottom, and the rep's number as
 * it is time to come back up. A rep is counted because the coach called it, never because the camera saw a movement:
 * nothing here works out when a rep starts or ends from the body's motion, and there is no minimum rep time (the
 * tempo sets the speed). At each "Hold." the camera answers one question, over a short window at that moment: is the
 * body in the target position now? The called rep gets a pass, a try-again, or "not seen" when nobody was in the
 * picture. Two calls in a row with nobody in the picture pause the coach until the person taps Resume.
 *
 * Pure Kotlin (no Android, no camera), driven by [tick] with a clock in milliseconds, so it is unit tested on its own
 * (CoachPacedRepsTest). The screen feeds it the camera's position [Reading]s and speaks and shows its [Call]s.
 */
class CoachPacedSet(
    val exercise: FormExercise,
    val tempo: Tempo = Tempo.STEADY,
    /** The coach stops calling after this many reps; null calls until the set is ended. */
    targetReps: Int? = DEFAULT_SET_REPS,
) {
    /** How long each part of a rep lasts. The coach's tempo, not the person's speed, sets it. */
    enum class Tempo(val label: String, val downMs: Long, val holdMs: Long, val upMs: Long) {
        STEADY("Steady pace", 2_000, 1_000, 1_500),
        SLOW("Slow pace", 3_000, 1_500, 2_000);
        val repMs: Long get() = downMs + holdMs + upMs
    }

    /** What the camera said at a rep's "Hold." call. */
    enum class Check { PASS, TRY_AGAIN, NOT_SEEN }

    enum class Phase { IDLE, GET_READY, DOWN, HOLD, UP, PAUSED, DONE }

    /** What the coach does now: show it, say it, and for [Rep] count it. */
    sealed class Call {
        /** The countdown before the first rep (and after Resume): a beep and a number on screen. */
        data class GetReady(val secondsLeft: Int) : Call()
        data class Down(val rep: Int) : Call()
        data class Hold(val rep: Int) : Call()
        /** The coach calls rep [rep]: it counts, with what the camera saw at its hold. */
        data class Rep(val rep: Int, val check: Check) : Call()
        /** The coach stopped by itself: [lost] when nobody was in the picture at two holds in a row. */
        data class Paused(val lost: Boolean) : Call()
        object SetDone : Call()
    }

    /**
     * One look from the camera: whether the whole body is surely in the picture, the key joint angle (knee, elbow or
     * hip, 0-180°) and, for squats and lunges, the thigh's height over the torso's (see SquatDepth). Only where the
     * body is now: no timing, no count.
     */
    data class Reading(val bodyInView: Boolean, val angle: Int?, val thigh: Float? = null)

    /** The position each exercise is checked against. */
    data class Target(
        /** At the hold, a key angle at or below this is in position (the old "good depth"). */
        val inPositionAt: Int,
        /** At or above this the person is at the start (standing, arms straight, lying flat). */
        val startAt: Int,
    )

    val target: Target = targetFor(exercise)
    var targetReps: Int? = targetReps; private set

    var phase: Phase = Phase.IDLE; private set
    /** The rep the coach is on (the last one called while between reps). */
    var rep: Int = 0; private set
    var calledReps: Int = 0; private set
    val passes: Int get() = checks.count { it == Check.PASS }
    private val checks = ArrayList<Check>()
    /** What the camera saw at each called rep, in order. */
    val results: List<Check> get() = checks
    val running: Boolean get() = phase in RUNNING

    private var elapsed = 0L          // active time (paused time doesn't count)
    private var lastNow = 0L
    private var nextAt = 0L
    private var readyLeft = 0
    private var holdStartedAt = 0L
    private val window = ArrayList<Reading>()
    private var standingThigh = Float.NaN
    private var notSeenInARow = 0

    /** Starts the set (or starts again after Resume): a short countdown, then the next rep. */
    fun start(nowMs: Long) {
        if (phase == Phase.DONE) return
        lastNow = nowMs
        phase = Phase.GET_READY
        readyLeft = GET_READY_SECONDS
        nextAt = elapsed
        window.clear()
        notSeenInARow = 0
    }

    /** Pauses the coach. A rep that was under way is called again from the start after Resume. */
    fun pause(nowMs: Long) {
        if (!running) return
        elapsed += (nowMs - lastNow).coerceAtLeast(0)
        lastNow = nowMs
        phase = Phase.PAUSED
        window.clear()
    }

    fun resume(nowMs: Long) { if (phase == Phase.PAUSED || phase == Phase.IDLE) start(nowMs) }

    /** After the set's last rep: keep the coach calling with no end (until the set is ended). */
    fun keepGoing(nowMs: Long) {
        if (phase != Phase.DONE) return
        targetReps = null
        phase = Phase.PAUSED
        start(nowMs)
    }

    /**
     * A camera reading at [nowMs]. Kept only while a hold's check window is open; otherwise it can only update where
     * the person's thighs are when standing tall (squats and lunges), which the hold check compares against.
     */
    fun onReading(r: Reading, nowMs: Long) {
        val at = if (running) elapsed + (nowMs - lastNow).coerceAtLeast(0) else elapsed
        if (phase == Phase.HOLD) {
            if (at >= holdStartedAt + CHECK_SETTLE_MS && at < holdStartedAt + tempo.holdMs) window += r
            return
        }
        val thigh = r.thigh
        if (r.bodyInView && thigh != null && r.angle != null && r.angle >= target.startAt) {
            standingThigh = if (standingThigh.isNaN()) thigh else standingThigh * 0.8f + thigh * 0.2f
        }
    }

    /** Moves the coach's clock to [nowMs] and returns what to call now, in order (usually nothing). */
    fun tick(nowMs: Long): List<Call> {
        val out = ArrayList<Call>()
        if (running) elapsed += (nowMs - lastNow).coerceAtLeast(0)
        lastNow = nowMs
        var guard = 0
        while (running && elapsed >= nextAt && guard++ < 1_000) advance(out)
        return out
    }

    private fun advance(out: MutableList<Call>) {
        when (phase) {
            Phase.GET_READY -> if (readyLeft > 0) {
                out += Call.GetReady(readyLeft)
                readyLeft--
                nextAt += 1_000
            } else beginRep(out)
            Phase.DOWN -> {
                phase = Phase.HOLD
                holdStartedAt = nextAt
                window.clear()
                out += Call.Hold(rep)
                nextAt += tempo.holdMs
            }
            Phase.HOLD -> {
                val check = judge(window)
                window.clear()
                calledReps++
                checks += check
                out += Call.Rep(rep, check)
                notSeenInARow = if (check == Check.NOT_SEEN) notSeenInARow + 1 else 0
                val goal = targetReps
                when {
                    notSeenInARow >= LOST_CHECKS -> { phase = Phase.PAUSED; out += Call.Paused(lost = true) }
                    goal != null && calledReps >= goal -> { phase = Phase.DONE; out += Call.SetDone }
                    else -> { phase = Phase.UP; nextAt += tempo.upMs }
                }
            }
            Phase.UP -> beginRep(out)
            else -> Unit
        }
    }

    private fun beginRep(out: MutableList<Call>) {
        rep = calledReps + 1
        phase = Phase.DOWN
        out += Call.Down(rep)
        nextAt += tempo.downMs
    }

    /** The one question asked at a hold: was the body in the target position during the short check window? */
    internal fun judge(seen: List<Reading>): Check {
        val good = seen.filter { it.bodyInView && it.angle != null }
        if (good.isEmpty()) return Check.NOT_SEEN
        val angle = good.mapNotNull { it.angle }.sorted()[good.size / 2]
        if (angle > target.inPositionAt) return Check.TRY_AGAIN
        // Squats and lunges: the hips must really be down, not just the knee angle misread (when the standing
        // position is known).
        val thighs = good.mapNotNull { it.thigh }.sorted()
        if (exercise.legs && !standingThigh.isNaN() && thighs.isNotEmpty() && !SquatDepth.folded(standingThigh, thighs[thighs.size / 2]))
            return Check.TRY_AGAIN
        return Check.PASS
    }

    companion object {
        const val DEFAULT_SET_REPS = 10
        const val GET_READY_SECONDS = 3
        /** The check looks at the body from this long after "Hold." until the hold ends. */
        const val CHECK_SETTLE_MS = 300L
        /** Holds in a row with nobody in the picture before the coach pauses itself. */
        const val LOST_CHECKS = 2
        private val RUNNING = setOf(Phase.GET_READY, Phase.DOWN, Phase.HOLD, Phase.UP)

        /** The target positions: the same angles the old "good form" depth used (FormCoachAnalyzer's thresholds). */
        fun targetFor(e: FormExercise): Target = when (e) {
            FormExercise.SQUAT -> Target(inPositionAt = 110, startAt = 160)
            FormExercise.PUSHUP -> Target(inPositionAt = 95, startAt = 155)
            FormExercise.LUNGE -> Target(inPositionAt = 100, startAt = 160)
            FormExercise.BICEP_CURL -> Target(inPositionAt = 50, startAt = 150)
            FormExercise.SIT_UP -> Target(inPositionAt = 95, startAt = 160)
        }

        /** The move the coach calls as each rep starts, shown big on screen. */
        fun moveWord(e: FormExercise): String = when (e) {
            FormExercise.SQUAT, FormExercise.PUSHUP, FormExercise.LUNGE -> "Go down"
            FormExercise.BICEP_CURL -> "Curl up"
            FormExercise.SIT_UP -> "Sit up"
        }

        /** Shown while coming back to the start after the coach calls the rep's number. */
        fun returnWord(e: FormExercise): String = when (e) {
            FormExercise.SQUAT, FormExercise.PUSHUP, FormExercise.LUNGE -> "Come up"
            FormExercise.BICEP_CURL -> "Lower down"
            FormExercise.SIT_UP -> "Lie back"
        }

        const val HOLD_WORD = "Hold"
    }
}

private val FormExercise.legs: Boolean get() = this == FormExercise.SQUAT || this == FormExercise.LUNGE
