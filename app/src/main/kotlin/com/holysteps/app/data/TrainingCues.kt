package com.holysteps.app.data

/**
 * What the voice coach says during a Programs workout and in Form Coach.
 *
 * Only plain text and timing rules live here (no Android), so they can be tested without a phone. The Daily Coach
 * keeps its own lines in DailyCoach.kt ([stepAnnouncement], [getReadyCue], ...) because those also feed the recorded
 * voice packs; this file is for the places that were silent before.
 */
object TrainingCues {

    /** Counted rep numbers are spoken as words so every voice engine reads them the same way. */
    private val NUMBER_WORDS = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty",
    )
    private val TENS = mapOf(20 to "twenty", 30 to "thirty", 40 to "forty", 50 to "fifty", 60 to "sixty", 70 to "seventy", 80 to "eighty", 90 to "ninety")

    /** "7" → "seven", "24" → "twenty four", "100" and up stay as digits. */
    fun spokenNumber(n: Int): String = when {
        n < 0 -> n.toString()
        n < NUMBER_WORDS.size -> NUMBER_WORDS[n]
        n < 100 -> {
            val tens = n / 10 * 10
            val ones = n % 10
            if (ones == 0) TENS.getValue(tens) else "${TENS.getValue(tens)} ${NUMBER_WORDS[ones]}"
        }
        else -> n.toString()
    }

    // ── Programs ──────────────────────────────────────────────────────────────

    /**
     * What the coach says as step [i] starts: the move and how long, "Round 2 of 3" when a new round begins, and a rest
     * says what comes next (a rest step carries the NEXT move's name).
     */
    fun programStep(steps: List<ProgramStep>, i: Int): String {
        val s = steps[i]
        val name = Programs.moveName(s.move)
        if (s.rest) return "Rest. ${spokenDuration(s.seconds)}. Next up: $name."
        val prev = steps.getOrNull(i - 1)
        val hasCircuit = steps.any { it.round > 0 }   // a rest-day walk has no warm-up or cool-down to announce
        val intro = when {
            hasCircuit && s.round == 0 && i == 0 -> "Warm up. "
            hasCircuit && s.round == 0 && prev != null && prev.round > 0 -> "Cool down. "
            s.rounds > 1 && s.round > 0 && prev?.round != s.round ->
                if (s.round == s.rounds) "Last round. " else "Round ${s.round} of ${s.rounds}. "
            else -> ""
        }
        return "$intro$name. ${spokenDuration(s.seconds)}."
    }

    /** "Ten seconds." goes only on work steps long enough to need it. */
    fun wantsTenSecondCue(s: ProgramStep): Boolean = !s.rest && s.seconds >= 30

    fun programDone(day: Int): String = "Day $day complete. Well done."

    // ── Walk plans ────────────────────────────────────────────────────────────

    const val PLAN_DONE = "Plan complete. Nicely done. Keep walking, or finish when you're ready."

    /** How a phase is named when it is coming up: "brisk", "recover", "cool down". */
    fun phaseName(p: WalkPhase): String = when (p.kind) {
        PhaseKind.WARM_UP -> "warm up"
        PhaseKind.MAIN -> p.target.label.lowercase()
        PhaseKind.RECOVER -> "recover"
        PhaseKind.COOL_DOWN -> "cool down"
    }

    /** What the coach says as a phase of a walk plan begins: what to do, for how long, and how to do it. */
    fun phaseStart(p: WalkPhase): String {
        val head = when (p.kind) {
            PhaseKind.WARM_UP -> "Warm up for ${spokenDuration(p.seconds)}."
            PhaseKind.MAIN -> "${p.target.label} pace for ${spokenDuration(p.seconds)}."
            PhaseKind.RECOVER -> "Recover for ${spokenDuration(p.seconds)}."
            PhaseKind.COOL_DOWN -> "Cool down for ${spokenDuration(p.seconds)}."
        }
        return "$head ${p.cue}"
    }

    /**
     * Decides what a walk plan says aloud, tick by tick: each phase as it starts, a ten-second heads-up before a change
     * (only on phases long enough to need one), and a word when the plan is done. Silent for a free walk and while paused.
     * The walk service speaks it, so it works with the screen off and the phone in a pocket.
     */
    class WalkPlanVoice {
        private var lastIndex = -1
        private var warnedIndex = -1
        private var doneSaid = false

        fun onTick(plan: WalkPlan, cursor: PhaseCursor, paused: Boolean): String? {
            if (plan.phases.isEmpty() || paused) return null
            if (cursor.finished) {
                if (doneSaid) return null
                doneSaid = true
                return PLAN_DONE
            }
            val phase = cursor.phase ?: return null
            if (cursor.index != lastIndex) {
                lastIndex = cursor.index
                return phaseStart(phase)
            }
            val next = plan.phases.getOrNull(cursor.index + 1) ?: return null
            if (phase.seconds >= 60 && cursor.secLeftInPhase in 1..10 && warnedIndex != cursor.index) {
                warnedIndex = cursor.index
                return "Ten seconds. Next: ${phaseName(next)}."
            }
            return null
        }
    }

    // ── Form Coach ────────────────────────────────────────────────────────────

    const val FORM_INTRO = "Prop your phone up and step back. I'll count your reps."
    const val FORM_READY = "I can see you. Start when you're ready."
    const val FORM_LOST = "I can't see you. Step back so your whole body is in the picture."

    // ── Form Coach: coach-paced reps (CoachPacedSet, patent design-around P1) ──

    const val PACED_HOLD = "Hold."
    const val PACED_SET_DONE = "Set complete. Nice work."

    /** What the coach says as each rep starts: "Go down.", "Curl up.", "Sit up.". */
    fun pacedMove(exercise: FormExercise): String = CoachPacedSet.moveWord(exercise) + "."

    /** Every line coach-paced reps can say that isn't a rep number (for Grace's recordings, see VoiceManifestTest). */
    fun pacedLines(): List<String> = FormExercise.values().map { pacedMove(it) }.distinct() + PACED_HOLD + PACED_SET_DONE

    /**
     * What the coach says in coach-paced reps: the move as each rep starts, "Hold." at the bottom, then the rep's
     * number as it's time to come back up. A rep the camera saw short of the target gets the same short correction
     * Form Coach always used (never twice within [FormVoice.CORRECTION_GAP_MS]); every fifth rep gets a word of
     * encouragement instead. These are the rep lines Grace already recorded ("seven.", "seven. Go a little deeper.").
     */
    class PacedVoice(private val exercise: FormExercise) {
        private var lastCorrectionAt = NO_TIME
        private var readySaid = false

        /** The line for [call], or null to stay quiet (the countdown is beeps, not words). [nowMs] must only grow. */
        fun onCall(call: CoachPacedSet.Call, nowMs: Long): FormVoice.Say? = when (call) {
            is CoachPacedSet.Call.GetReady -> null
            is CoachPacedSet.Call.Down -> FormVoice.Say(pacedMove(exercise), interrupt = true)
            is CoachPacedSet.Call.Hold -> FormVoice.Say(PACED_HOLD, interrupt = true)
            is CoachPacedSet.Call.Rep -> FormVoice.Say(repLine(call, nowMs), interrupt = true)
            is CoachPacedSet.Call.Paused -> if (call.lost) FormVoice.Say(FORM_LOST, interrupt = false) else null
            CoachPacedSet.Call.SetDone -> FormVoice.Say(PACED_SET_DONE, interrupt = false)
        }

        /** Before the set: "I can see you. Start when you're ready." once, the first time someone is in the picture. */
        fun onSeen(personDetected: Boolean): FormVoice.Say? {
            if (!personDetected || readySaid) return null
            readySaid = true
            return FormVoice.Say(FORM_READY, interrupt = false)
        }

        private fun repLine(c: CoachPacedSet.Call.Rep, nowMs: Long): String {
            var line = "${spokenNumber(c.rep)}."
            if (c.rep % 5 == 0) {
                line += if (c.check == CoachPacedSet.Check.PASS) " Nice work." else " Keep going."
            } else if (c.check == CoachPacedSet.Check.TRY_AGAIN &&
                (lastCorrectionAt == NO_TIME || nowMs - lastCorrectionAt >= FormVoice.CORRECTION_GAP_MS)) {
                lastCorrectionAt = nowMs
                line += " " + shallowCorrection(exercise)
            }
            return line
        }

        private companion object { const val NO_TIME = Long.MIN_VALUE }
    }

    /** The short correction for a rep that counted but was shallow. */
    fun shallowCorrection(exercise: FormExercise): String = when (exercise) {
        FormExercise.SQUAT, FormExercise.LUNGE -> "Go a little deeper."
        FormExercise.PUSHUP -> "Lower your chest a bit more."
        FormExercise.BICEP_CURL -> "Curl a bit higher."
        FormExercise.SIT_UP -> "Come up a bit higher."
    }

    /**
     * The voice for automatic camera rep counting, which is off and unreachable (FormCoachMode.AUTO_COUNT_ENABLED,
     * pending attorney review); coach-paced reps use [PacedVoice]. Kept with the old mode.
     *
     * Decides what Form Coach says aloud, frame by frame. A rep is counted out loud as soon as it lands, a shallow rep
     * gets a short correction (never twice within [CORRECTION_GAP_MS]), every fifth rep gets a word of encouragement,
     * and losing the person for [LOST_AFTER_MS] earns a gentle "I can't see you" that repeats no faster than
     * [LOST_REPEAT_MS]. Nothing is said while nothing changes, so the coach never nags.
     */
    class FormVoice(private val exercise: FormExercise) {
        /** A line to speak. A rep count [interrupt]s whatever is being said; a status line waits its turn. */
        data class Say(val text: String, val interrupt: Boolean)

        private var spokenReps = 0
        private var spokenGood = 0
        private var lastCorrectionAt = NEVER
        private var lostSince = NEVER
        private var lastLostCueAt = NEVER
        private var seenAnyone = false

        /** What to say for this frame, or null to stay quiet. [nowMs] must only ever grow. */
        fun onFrame(reps: Int, goodFormReps: Int, personDetected: Boolean, nowMs: Long): Say? {
            if (reps < spokenReps) { spokenReps = reps; spokenGood = goodFormReps }   // the counter was reset
            if (reps > spokenReps) {
                val clean = goodFormReps > spokenGood
                spokenReps = reps
                spokenGood = goodFormReps
                seenAnyone = true
                lostSince = NEVER
                var line = "${spokenNumber(reps)}."
                if (reps % 5 == 0) {
                    line += if (clean) " Nice work." else " Keep going."
                } else if (!clean && (lastCorrectionAt == NEVER || nowMs - lastCorrectionAt >= CORRECTION_GAP_MS)) {
                    lastCorrectionAt = nowMs
                    line += " " + shallowCorrection(exercise)
                }
                return Say(line, interrupt = true)
            }
            if (personDetected) {
                lostSince = NEVER
                if (!seenAnyone) { seenAnyone = true; return Say(FORM_READY, interrupt = false) }
                return null
            }
            if (lostSince == NEVER) lostSince = nowMs
            if (nowMs - lostSince >= LOST_AFTER_MS && (lastLostCueAt == NEVER || nowMs - lastLostCueAt >= LOST_REPEAT_MS)) {
                lastLostCueAt = nowMs
                return Say(FORM_LOST, interrupt = false)
            }
            return null
        }

        companion object {
            const val CORRECTION_GAP_MS = 12_000L
            const val LOST_AFTER_MS = 4_000L
            const val LOST_REPEAT_MS = 20_000L
            private const val NEVER = Long.MIN_VALUE
        }
    }
}
