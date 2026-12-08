package com.holysteps.app.data

import java.util.Calendar

// ═══════════════════════════════════════════════════════════════════════════════
// Daily Coach — one plan a day that joins body, faith and audio.
//
// Instead of three separate tabs, the coach decides today's energy zone from the
// user's real signals and then picks a workout, a scripture focus and a
// Sanctuary audio journey that all fit that zone:
//   • base rhythm: cycle phase (women with a cycle), weekly training rhythm
//     (post-menopause), or the weekly energy rhythm (men);
//   • today's check-in (energy, sleep, symptoms) overrides the calendar — how
//     someone actually feels always beats what the phase "should" feel like.
// Pure functions only: everything here is deterministic and unit-tested, so the
// plan works offline and without AI. The AI coach note then explains it.
// ═══════════════════════════════════════════════════════════════════════════════

enum class EnergyZone(val label: String, val emoji: String, val colorHex: String, val rank: Int, val headline: String) {
    RECOVER("Rest & restore", "🛌", "#EC4899", 0, "Today is for recovery — rest is part of the plan, not a break from it."),
    LOW("Gentle day", "🌙", "#8B5CF6", 1, "Go gentle today — restorative movement and grounding Scripture."),
    STEADY("Steady day", "🌤️", "#3B82F6", 2, "A steady day — consistent, moderate effort is the win."),
    HIGH("High-energy day", "⚡", "#10B981", 3, "High-energy day — go bold in body and in faith.");

    /** The headline for the user's content mode (Wellness has no Scripture or faith wording). */
    fun headlineFor(faith: Boolean): String = if (faith) headline else when (this) {
        LOW -> "Go gentle today — restorative movement and calming breath."
        HIGH -> "High-energy day — go bold with your body and your goals."
        else -> headline
    }

    fun down(): EnergyZone = values().firstOrNull { it.rank == rank - 1 } ?: this
    fun up(): EnergyZone = values().firstOrNull { it.rank == rank + 1 } ?: this

    companion object {
        fun minOf(a: EnergyZone, b: EnergyZone): EnergyZone = if (a.rank <= b.rank) a else b
    }
}

enum class MoveKind(val label: String, val emoji: String) {
    HIIT("HIIT", "🔥"),
    STRENGTH("Strength", "🏋️"),
    CARDIO("Cardio", "🏃"),
    CORE("Core", "🎯"),
    YOGA("Yoga", "🧘"),
    MOBILITY("Mobility", "🤸"),
    BALANCE("Balance", "🦩"),
    WALK("Walk", "🚶"),
    RESTORE("Restore", "🌙")
}

/** Where a workout is done. EITHER means no equipment or terrain is needed, so it works inside or outside. */
enum class Venue(val label: String, val emoji: String) {
    INDOOR("Indoor", "🏠"),
    OUTDOOR("Outdoor", "🌳"),
    EITHER("Indoor or outdoor", "🏠🌳")
}

data class RoutineStep(val name: String, val seconds: Int, val cue: String, val isRest: Boolean = false)

/**
 * A guided session. Either a timed step list played by the in-app routine player,
 * or — when [externalRoute] is set — a hand-off to an existing tracked feature
 * (the step-counting walk screens), so walks still count steps and points.
 */
data class GuidedRoutine(
    val id: String,
    val title: String,
    val kind: MoveKind,
    val zones: Set<EnergyZone>,
    val summary: String,
    val equipment: String,
    val steps: List<RoutineStep>,
    val caution: String = "",
    val externalRoute: String? = null,
    val nominalMinutes: Int = 0,
    val venue: Venue = Venue.INDOOR
) {
    val minutes: Int get() =
        if (steps.isEmpty()) nominalMinutes else ((steps.sumOf { it.seconds } + 30) / 60).coerceAtLeast(1)
}

// ── Building blocks ────────────────────────────────────────────────────────────

private fun rest(seconds: Int = 15) = RoutineStep("Rest", seconds, "Breathe. Shake it out. Next one's coming.", isRest = true)

private val WARMUP = listOf(
    RoutineStep("March in place", 45, "Drive your knees up and swing your arms — warm, not winded."),
    RoutineStep("Arm circles", 30, "Small circles growing bigger. Switch direction halfway."),
    RoutineStep("Hip circles", 30, "Hands on hips, slow circles both ways."),
    RoutineStep("Easy bodyweight squats", 45, "Sit back like into a chair, chest tall, easy pace."),
    RoutineStep("Torso twists", 30, "Rotate gently side to side and let your arms swing.")
)

private val COOLDOWN = listOf(
    RoutineStep("Slow walk in place", 45, "Let your breathing settle."),
    RoutineStep("Forward fold", 40, "Soft knees. Let your head hang heavy."),
    RoutineStep("World's greatest stretch — left", 35, "Lunge, left hand down, right arm reaches to the sky. Open through your chest."),
    RoutineStep("World's greatest stretch — right", 35, "Switch sides."),
    RoutineStep("Three deep breaths", 25, "In through the nose, long slow exhale. Thank God for this body.")
)

private fun rounds(n: Int, roundRestSeconds: Int, block: List<RoutineStep>): List<RoutineStep> =
    (1..n).flatMap { r ->
        block.map { it.copy(name = if (it.isRest) it.name else "${it.name} · round $r/$n") } +
            if (r < n) listOf(RoutineStep("Round rest", roundRestSeconds, "Sip water. Round ${r + 1} next.", isRest = true)) else emptyList()
    }

private const val LOW_BONE_CAUTION =
    "Skip the jumps if you're pregnant, have joint pain, or have been told you have low bone density — use the low-impact option in each cue."

private const val OSTEO_CAUTION =
    "Have osteoporosis or a past fracture? Skip loaded forward-bending and twisting, and ask your doctor or a physical therapist which moves are right for you."

// ── Routine library ────────────────────────────────────────────────────────────

val ROUTINES: List<GuidedRoutine> = listOf(
    GuidedRoutine(
        id = "hiit_power", title = "HIIT Power", kind = MoveKind.HIIT, zones = setOf(EnergyZone.HIGH),
        summary = "Three fast rounds of 40 seconds on, 20 off. Short, hard, done.",
        equipment = "None",
        caution = LOW_BONE_CAUTION,
        steps = WARMUP + rounds(3, 30, listOf(
            RoutineStep("Squat jumps", 40, "Land softly through your whole foot. Low-impact: squat, then rise onto your toes."),
            rest(20),
            RoutineStep("Mountain climbers", 40, "Hands under shoulders, drive your knees in. Slow down if your hips pop up."),
            rest(20),
            RoutineStep("Push-ups", 40, "Knees down is perfectly fine — keep one straight line from head to knees."),
            rest(20),
            RoutineStep("Skater hops", 40, "Leap side to side. Low-impact: step wide and tap your back foot behind."),
            rest(20)
        )) + COOLDOWN,
        venue = Venue.EITHER
    ),
    GuidedRoutine(
        id = "strength_builder", title = "Strength Builder", kind = MoveKind.STRENGTH,
        zones = setOf(EnergyZone.HIGH, EnergyZone.STEADY),
        summary = "Full-body strength in three rounds — legs, push, pull, hips and core.",
        equipment = "Optional: dumbbells, water jugs, or a loaded backpack",
        steps = WARMUP + rounds(3, 60, listOf(
            RoutineStep("Squats", 45, "Hold a weight at your chest if you have one. Sit back, knees track over toes."),
            rest(),
            RoutineStep("Reverse lunges", 45, "Step back, lower until both knees are about 90°. Alternate legs."),
            rest(),
            RoutineStep("Push-ups", 40, "From the floor, knees, or a counter — pick the version you can do with good form."),
            rest(),
            RoutineStep("Bent-over rows", 45, "Hinge at the hips, flat back, pull the weight to your ribs."),
            rest(),
            RoutineStep("Glute bridges", 45, "Feet flat, press through your heels, squeeze at the top."),
            rest(),
            RoutineStep("Plank", 30, "Elbows under shoulders, long body, breathe. Knees down if you need.")
        )) + COOLDOWN,
        venue = Venue.INDOOR
    ),
    GuidedRoutine(
        id = "tempo_intervals", title = "Walk-Run Intervals", kind = MoveKind.CARDIO, zones = setOf(EnergyZone.HIGH),
        summary = "Six fast efforts with easy recovery between. Outside or in place.",
        equipment = "Good shoes",
        steps = listOf(RoutineStep("Warm-up walk", 240, "Start easy and build to a brisk pace.")) +
            (1..6).flatMap { i ->
                listOf(
                    RoutineStep("Fast effort $i/6", 60, "Run, or power-walk as fast as you can — you should be breathing hard."),
                    RoutineStep("Easy walk", 90, "Slow right down and let your breathing come back.", isRest = true)
                )
            } +
            listOf(
                RoutineStep("Cool-down walk", 180, "Easy pace. Let your heart rate settle."),
                RoutineStep("Calf and quad stretch", 60, "Hold a wall. Thirty seconds each side.")
            ),
        venue = Venue.EITHER
    ),
    GuidedRoutine(
        id = "steady_strength", title = "Steady Strength", kind = MoveKind.STRENGTH, zones = setOf(EnergyZone.STEADY),
        summary = "Two controlled rounds. Slow reps, steady breathing, solid form.",
        equipment = "A sturdy chair",
        steps = WARMUP + rounds(2, 45, listOf(
            RoutineStep("Squat to chair", 45, "Lower slowly until you just touch the chair, then stand. Three seconds down."),
            rest(),
            RoutineStep("Incline push-ups", 40, "Hands on a counter or table. Lower your chest, press away."),
            rest(),
            RoutineStep("Glute bridges", 45, "Pause for a breath at the top of every rep."),
            rest(),
            RoutineStep("Bird dog", 45, "On hands and knees, reach opposite arm and leg long. Alternate slowly."),
            rest(),
            RoutineStep("Side plank — left", 30, "Knees down is fine. Lift your hips and hold."),
            RoutineStep("Side plank — right", 30, "Same on this side. Breathe."),
            rest(),
            RoutineStep("Dead bug", 40, "Low back pressed to the floor, lower opposite arm and leg slowly.")
        )) + COOLDOWN,
        venue = Venue.INDOOR
    ),
    GuidedRoutine(
        id = "pilates_core", title = "Pilates Core Flow", kind = MoveKind.CORE, zones = setOf(EnergyZone.STEADY, EnergyZone.LOW),
        summary = "Controlled core work on the floor — deep strength without the strain.",
        equipment = "A mat or carpet",
        steps = listOf(
            RoutineStep("Breathing warm-up", 45, "On your back, knees bent. Breathe wide into your ribs."),
            RoutineStep("Modified hundred", 45, "Head down or lifted. Pump your arms gently, five counts in, five out."),
            rest(),
            RoutineStep("Dead bug", 45, "Low back stays down. Slow and controlled."),
            rest(),
            RoutineStep("Single-leg stretch", 40, "Hug one knee in, extend the other leg long. Switch smoothly."),
            rest(),
            RoutineStep("Bridge with march", 45, "Lift your hips, then lift one foot at a time without dropping."),
            rest(),
            RoutineStep("Side-lying leg lifts — left", 40, "Lie on your side, lift the top leg slowly."),
            RoutineStep("Side-lying leg lifts — right", 40, "Switch sides."),
            rest(),
            RoutineStep("Swimming", 40, "On your belly, lift opposite arm and leg in small, steady flutters."),
            rest(),
            RoutineStep("Plank shoulder taps", 30, "Knees down if needed. Keep your hips still."),
            RoutineStep("Child's pose", 45, "Sink back and breathe into your back.")
        ),
        venue = Venue.INDOOR
    ),
    GuidedRoutine(
        id = "brisk_prayer_walk", title = "Brisk Prayer Walk", kind = MoveKind.WALK, zones = setOf(EnergyZone.STEADY),
        summary = "A brisk walk with guided prayer prompts. Steps count toward your goal.",
        equipment = "Shoes", steps = emptyList(), externalRoute = "prayer_walk", nominalMinutes = 25,
        venue = Venue.OUTDOOR
    ),
    GuidedRoutine(
        id = "gentle_yoga", title = "Gentle Yoga Flow", kind = MoveKind.YOGA, zones = setOf(EnergyZone.LOW, EnergyZone.RECOVER),
        summary = "Slow, restorative poses to release tension and settle your mind.",
        equipment = "A mat or carpet",
        steps = listOf(
            RoutineStep("Bird dog", 60, "From hands and knees, reach one arm and the opposite leg long. Alternate slowly, breathing with each reach."),
            RoutineStep("Child's pose", 60, "Knees wide, arms long, forehead down. Breathe into your back."),
            RoutineStep("Low lunge — left", 45, "Left foot forward, back knee down. Sink your hips gently."),
            RoutineStep("Low lunge — right", 45, "Switch sides."),
            RoutineStep("World's greatest stretch", 45, "Lunge, one hand down, the other arm reaching to the sky. Switch sides halfway."),
            RoutineStep("Forward fold", 60, "Legs long, knees soft. Fold from the hips, no forcing."),
            RoutineStep("Standing twist — left", 45, "Feet planted, rotate gently to the left. Let your arms swing with you."),
            RoutineStep("Standing twist — right", 45, "Rotate to the right."),
            RoutineStep("Child's pose", 90, "Come back down, knees wide, and settle in longer this time."),
            RoutineStep("Rest", 120, "Lie still. Let the floor hold you. Be still, and know that He is God.")
        ),
        venue = Venue.INDOOR
    ),
    // Offered by itself when someone starts moving in the morning (MorningStretch). Not part of the daily plan.
    GuidedRoutine(
        id = MorningStretch.ROUTINE_ID, title = "Wake-up Stretch", kind = MoveKind.MOBILITY, zones = emptySet(),
        summary = "Three easy minutes to wake your body up. Standing, no mat needed.",
        equipment = "None",
        steps = listOf(
            RoutineStep("Arm circles", 30, "Stand tall, small circles growing bigger. Switch direction halfway."),
            RoutineStep("Neck half-circles", 30, "Chin to chest, then roll slowly from ear to ear."),
            RoutineStep("World's greatest stretch", 30, "Step one foot back into a lunge, hand down, reach your other arm to the sky."),
            RoutineStep("Standing twist", 30, "Feet planted, rotate gently side to side and let your arms swing."),
            RoutineStep("Hip circles", 30, "Hands on hips, slow circles both ways."),
            RoutineStep("Calf raises & breath", 30, "Rise onto your toes, lower slowly. Breathe in: This is the day the Lord has made. Breathe out: I will rejoice.")
        ),
        venue = Venue.EITHER
    ),
    GuidedRoutine(
        id = "mobility_reset", title = "Mobility Reset", kind = MoveKind.MOBILITY, zones = setOf(EnergyZone.LOW, EnergyZone.STEADY),
        summary = "Joint-by-joint mobility. Great on stiff mornings or after sitting all day.",
        equipment = "None",
        steps = listOf(
            RoutineStep("Neck half-circles", 40, "Chin to chest, roll ear to ear. Slowly."),
            RoutineStep("Arm circles", 30, "Small circles growing bigger. Switch direction halfway."),
            RoutineStep("Standing twist — left", 30, "Feet planted, rotate gently to the left. Let your arms swing with you."),
            RoutineStep("Standing twist — right", 30, "Rotate to the right."),
            RoutineStep("Hip circles", 40, "Standing, big slow circles both directions."),
            RoutineStep("Dead bug", 45, "On your back, knees and arms up. Slowly lower opposite arm and leg, keeping your low back still."),
            RoutineStep("World's greatest stretch — left", 40, "Lunge, left hand down, right arm reaches to the sky."),
            RoutineStep("World's greatest stretch — right", 40, "Switch sides."),
            RoutineStep("Forward fold", 40, "Soft knees. Let your head hang heavy and your hamstrings release."),
            RoutineStep("Calf raises", 30, "Hold a wall. Rise onto your toes, lower slowly."),
            RoutineStep("Supported squat hold", 45, "Hold a counter and sink into a comfortable squat. Breathe.")
        ),
        venue = Venue.INDOOR
    ),
    GuidedRoutine(
        id = "easy_walk", title = "Easy Outdoor Walk", kind = MoveKind.WALK, zones = setOf(EnergyZone.LOW, EnergyZone.RECOVER),
        summary = "An easy walk, ideally in daylight. Steps count toward your goal.",
        equipment = "Shoes", steps = emptyList(), externalRoute = "walk_live?venue=outdoor&plan=easy_20", nominalMinutes = 15,
        venue = Venue.OUTDOOR
    ),
    GuidedRoutine(
        id = "restorative_stretch", title = "Restorative Stretch", kind = MoveKind.RESTORE, zones = setOf(EnergyZone.RECOVER, EnergyZone.LOW),
        summary = "Long, supported holds that tell your nervous system it's safe to rest.",
        equipment = "A wall and a pillow",
        steps = listOf(
            RoutineStep("Forward fold", 180, "Soft knees, hang your head heavy and let gravity do the work — a long, slow release for your back and hamstrings."),
            RoutineStep("Child's pose", 120, "Pillow under your chest if you like. Breathe slowly."),
            RoutineStep("Low lunge — left", 60, "Left foot forward, back knee down. Sink your hips gently and let your hips open."),
            RoutineStep("Low lunge — right", 60, "Switch sides."),
            RoutineStep("Standing twist — left", 60, "Feet planted, rotate gently to the left."),
            RoutineStep("Standing twist — right", 60, "Rotate to the right."),
            RoutineStep("Belly breathing", 120, "One hand on your belly. Breathe so it rises and falls slowly.")
        ),
        venue = Venue.INDOOR
    ),
    GuidedRoutine(
        id = "cramp_relief", title = "Cramp Relief Flow", kind = MoveKind.RESTORE, zones = setOf(EnergyZone.RECOVER, EnergyZone.LOW),
        summary = "Gentle movement and warmth for period days. A heating pad pairs well.",
        equipment = "A pillow, and a heating pad if you have one",
        caution = "Pain bad enough to stop your day isn't something to push through — talk to your doctor.",
        steps = listOf(
            RoutineStep("Forward fold", 60, "Fold forward over a pillow in your lap. Let your belly soften and breathe."),
            RoutineStep("Bird dog", 60, "On hands and knees, reach one arm and the opposite leg long. Move slowly, following your breath."),
            RoutineStep("Wide-knee child's pose", 90, "Knees wide, belly soft, forehead down."),
            RoutineStep("Low lunge — left", 60, "Sink your hips gently and let the front of your hip open. Heat on your belly if you have it."),
            RoutineStep("Low lunge — right", 60, "Switch sides."),
            RoutineStep("Standing twist — left", 45, "Feet planted, rotate gently to the left."),
            RoutineStep("Standing twist — right", 45, "Rotate to the right."),
            RoutineStep("Child's pose", 120, "Come back down for this last, long rest before we breathe."),
            RoutineStep("Warm belly breathing", 60, "Hands on your belly. Breathe slowly into the warmth.")
        ),
        venue = Venue.INDOOR
    ),

    // ── Built for post-menopause (also fine for anyone) ─────────────────────
    GuidedRoutine(
        id = "bone_strength", title = "Bone Strength", kind = MoveKind.STRENGTH, zones = setOf(EnergyZone.STEADY, EnergyZone.HIGH),
        summary = "Weight-bearing strength for bones and muscle — chair, stairs and household weights.",
        equipment = "A chair, a stair, and two grocery bags or dumbbells",
        caution = OSTEO_CAUTION,
        steps = WARMUP + rounds(3, 60, listOf(
            RoutineStep("Sit-to-stand", 45, "Stand up from the chair without using your hands, then sit down slowly."),
            rest(),
            RoutineStep("Step-ups", 45, "Bottom stair, hold the rail. Step up, step down, switch the lead leg."),
            rest(),
            RoutineStep("Counter push-ups", 40, "Hands on the counter, body straight. Lower and press away."),
            rest(),
            RoutineStep("Rows", 45, "Band around a doorknob, or a bag in each hand bent over a chair. Squeeze your shoulder blades."),
            rest(),
            RoutineStep("Calf raises", 40, "Hold the counter. Rise up onto your toes, lower slowly."),
            rest(),
            RoutineStep("Farmer's carry", 60, "A heavy bag in each hand. Walk tall around the room."),
            rest(),
            RoutineStep("Glute bridges", 45, "Press through your heels and squeeze.")
        )) + COOLDOWN,
        venue = Venue.INDOOR
    ),
    GuidedRoutine(
        id = "balance_drills", title = "Balance & Fall-Proofing", kind = MoveKind.BALANCE, zones = setOf(EnergyZone.STEADY, EnergyZone.LOW),
        summary = "Short drills that train the balance you use every day. Keep a counter within reach.",
        equipment = "A kitchen counter to hold",
        steps = listOf(
            RoutineStep("Low lunge — left", 30, "Light fingertips on the counter. Sink into a low lunge on your left leg and hold steady."),
            RoutineStep("Low lunge — right", 30, "Switch legs."),
            rest(10),
            RoutineStep("Hip circles", 60, "Hold the counter. Big slow circles both directions — keep your standing leg steady."),
            rest(10),
            RoutineStep("Side-lying leg lifts — left", 40, "Lie on your side, lift the top leg slowly. This builds the hip strength that keeps you steady on one leg."),
            RoutineStep("Side-lying leg lifts — right", 40, "Switch sides."),
            rest(10),
            RoutineStep("Bird dog — left", 45, "On hands and knees, reach your right arm and left leg long. Hold steady."),
            RoutineStep("Bird dog — right", 45, "Switch — left arm and right leg."),
            rest(10),
            RoutineStep("Slow sit-to-stand", 60, "Five seconds down, stand smoothly, no hands if you can."),
            RoutineStep("Glute bridges", 45, "Press through your heels and squeeze — strong hips keep you steady on your feet."),
            RoutineStep("Calf raises", 40, "Up onto your toes, slowly down.")
        ),
        venue = Venue.INDOOR
    ),
    GuidedRoutine(
        id = "heart_walk", title = "Heart Health Walk", kind = MoveKind.CARDIO, zones = setOf(EnergyZone.STEADY),
        summary = "Thirty brisk minutes — talk-but-not-sing pace. Steps count toward your goal.",
        equipment = "Shoes", steps = emptyList(), externalRoute = "walk_live?venue=outdoor&plan=steady_30", nominalMinutes = 30,
        venue = Venue.OUTDOOR
    ),
    GuidedRoutine(
        id = "gentle_intervals", title = "Low-Impact Intervals", kind = MoveKind.CARDIO, zones = setOf(EnergyZone.STEADY, EnergyZone.HIGH),
        summary = "Brisk one-minute efforts with easy minutes between — no jumping.",
        equipment = "None",
        steps = listOf(RoutineStep("Warm-up walk", 180, "In place or outside. Build gently to a brisk pace.")) +
            (1..6).flatMap { i ->
                listOf(
                    RoutineStep("Brisk effort $i/6", 60, "March fast with big arm swings, or walk briskly uphill."),
                    RoutineStep("Easy pace", 60, "Slow down and recover.", isRest = true)
                )
            } +
            listOf(
                RoutineStep("Easy walk", 120, "Let your breathing settle."),
                RoutineStep("Calf and hip stretch", 60, "Hold a wall. Stretch each calf, then each hip.")
            ),
        venue = Venue.EITHER
    ),

    // ── Outdoor and treadmill sessions ───────────────────────────────────────
    GuidedRoutine(
        id = "park_bench_circuit", title = "Park Bench Circuit", kind = MoveKind.STRENGTH,
        zones = setOf(EnergyZone.STEADY, EnergyZone.HIGH),
        summary = "Strength outdoors with nothing but a park bench or a low wall. Three rounds.",
        equipment = "A sturdy park bench or low wall (check it is dry and solid)",
        caution = "Test the bench before you put weight on it, and keep your feet on dry ground.",
        steps = WARMUP + rounds(3, 45, listOf(
            RoutineStep("Bench step-ups", 45, "One whole foot on the bench. Drive up through your heel, step down slowly, switch the lead leg halfway."),
            rest(),
            RoutineStep("Bench incline push-ups", 40, "Hands on the bench edge, body in one straight line. Lower your chest, press away."),
            rest(),
            RoutineStep("Reverse lunges", 45, "Step back, lower until both knees are about 90°. Alternate legs."),
            rest(),
            RoutineStep("Bodyweight squats", 45, "Sit back like into the bench, chest tall, then stand."),
            rest(),
            RoutineStep("Calf raises", 40, "Up onto your toes, slowly down. Hold the bench for balance."),
            rest(),
            RoutineStep("Bench plank", 30, "Forearms on the bench, long body from head to heels. Breathe.")
        )) + COOLDOWN,
        venue = Venue.OUTDOOR
    ),
    GuidedRoutine(
        id = "hill_stair_intervals", title = "Hill & Stair Intervals", kind = MoveKind.CARDIO, zones = setOf(EnergyZone.HIGH),
        summary = "Six hard climbs up a hill or a flight of stairs, with an easy walk down to recover.",
        equipment = "A hill or a flight of stairs, and good shoes",
        caution = "Pick ground with firm footing and a handrail if there is one, and walk the way down. Stop if you feel dizzy or any chest pain.",
        steps = listOf(RoutineStep("Warm-up walk", 240, "Start easy and build to a brisk pace on flat ground.")) +
            (1..6).flatMap { i ->
                listOf(
                    RoutineStep("Fast effort $i/6", 45, "Power up the hill or stairs, arms swinging. Hard, but with good form."),
                    RoutineStep("Easy walk down", 75, "Walk back down slowly and let your breathing come back.", isRest = true)
                )
            } +
            listOf(
                RoutineStep("Cool-down walk", 180, "Easy pace on flat ground. Let your heart rate settle."),
                RoutineStep("Calf and quad stretch", 60, "Hold a wall or railing. Thirty seconds each side.")
            ),
        venue = Venue.OUTDOOR
    ),
    GuidedRoutine(
        id = "outdoor_power_walk", title = "Outdoor Power Walk", kind = MoveKind.WALK, zones = setOf(EnergyZone.STEADY, EnergyZone.HIGH),
        summary = "A brisk, guided walk with a live map, pace bands and a built-in warm-up and cool-down.",
        equipment = "Shoes",
        steps = emptyList(), externalRoute = "walk_live?venue=outdoor&plan=brisk_30", nominalMinutes = 30,
        venue = Venue.OUTDOOR
    ),
    GuidedRoutine(
        id = "treadmill_walk", title = "Treadmill or Indoor Walk", kind = MoveKind.WALK, zones = setOf(EnergyZone.LOW, EnergyZone.STEADY),
        summary = "A steady walk at home or on a treadmill, counted by your steps, with warm-up and cool-down.",
        equipment = "Shoes, and a treadmill if you have one",
        steps = emptyList(), externalRoute = "walk_live?venue=indoor&plan=steady_30", nominalMinutes = 30,
        venue = Venue.INDOOR
    )
)

fun routineById(id: String, faith: Boolean = true): GuidedRoutine? =
    ROUTINES.firstOrNull { it.id == id }?.forMode(faith)

/**
 * The routine as a Wellness user sees it. Only three routines carry faith wording (the prayer walk, one cool-down
 * line and the closing line of gentle yoga); everything else is shared as is.
 */
fun GuidedRoutine.forMode(faith: Boolean): GuidedRoutine {
    if (faith) return this
    if (id == "brisk_prayer_walk") return copy(
        title = "Brisk Mindful Walk",
        summary = "A brisk walk with gentle mindfulness prompts. Steps count toward your goal.",
        externalRoute = "mindful_walk"
    )
    if (steps.none { it.cue.contains("God") || it.cue.contains("the Lord") }) return this
    return copy(steps = steps.map {
        it.copy(cue = it.cue
            .replace("Thank God for this body.", "Thank your body for showing up today.")
            .replace("Be still, and know that He is God.", "Be still and let your breath slow down.")
            .replace("Breathe in: This is the day the Lord has made. Breathe out: I will rejoice.", "Breathe in slowly, breathe out slowly. Set one intention for today."))
    })
}

/**
 * The workout library for one venue filter (null = everything). Workouts that need no gear count for both inside
 * and outside; the ones made for the chosen place come first. Period-cramp relief is only offered to women who still
 * have a cycle.
 */
fun libraryRoutines(venue: Venue?, gender: UserGender, lifeStage: LifeStage, faith: Boolean = true, pregnancyWeek: Int? = null): List<GuidedRoutine> {
    val showCramp = gender == UserGender.FEMALE && lifeStage != LifeStage.POSTMENOPAUSE && pregnancyWeek == null
    return ROUTINES.map { it.forMode(faith) }
        .filter { showCramp || it.id != "cramp_relief" }
        // In pregnancy: no jumping, sprints or fall-risk sessions, and after week 13 nothing with long stretches on the back (ACOG).
        .filter { pregnancyWeek == null || pregnancySafe(it, pregnancyWeek) }
        .map { if (pregnancyWeek != null && it.steps.isNotEmpty()) it.copy(caution = PREGNANCY_STOP_SIGNS) else it }
        .filter { r ->
            when (venue) {
                null -> true
                Venue.EITHER -> r.venue == Venue.EITHER
                else -> r.venue == venue || r.venue == Venue.EITHER
            }
        }
        .sortedBy { if (venue != null && it.venue == venue) 0 else 1 }   // stable: keeps the library order inside each group
}

// ── Spoken coaching cues (shared by the workout player and the Kokoro voice pack) ──

fun getReadyCue(r: GuidedRoutine): String = "Get ready. First up: ${r.steps.first().name}."

/** A length of time the way a coach says it: "45 seconds", "90 seconds", "4 minutes". */
fun spokenDuration(seconds: Int): String = when {
    seconds == 60 -> "1 minute"
    seconds >= 120 && seconds % 60 == 0 -> "${seconds / 60} minutes"
    seconds >= 150 && seconds % 60 == 30 -> "${seconds / 60} and a half minutes"
    else -> "$seconds seconds"
}

/** What the coach says when step [i] starts. */
fun stepAnnouncement(steps: List<RoutineStep>, i: Int): String {
    val s = steps[i]
    val next = steps.drop(i + 1).firstOrNull { !it.isRest }
    return if (s.isRest) "Rest. ${spokenDuration(s.seconds)}.${next?.let { " Next up: ${it.name}." } ?: ""}"
    else "${s.name}. ${spokenDuration(s.seconds)}. ${s.cue}"
}

/** The voice pack holding the coach's lines for one workout. */
fun coachPackId(routineId: String): String = "c_$routineId"

const val TEN_SECONDS_CUE = "Ten seconds."
const val WORKOUT_DONE_CUE = "Workout complete. Well done."

/** Every line the coach can say during [r]. */
fun routineCueTexts(r: GuidedRoutine): List<String> =
    if (r.steps.isEmpty()) emptyList()
    else (listOf(getReadyCue(r), TEN_SECONDS_CUE, WORKOUT_DONE_CUE) + r.steps.indices.map { stepAnnouncement(r.steps, it) }).distinct()

// ── Scripture focus per zone (WEB — public domain) ──────────────────────────────

data class DevotionalFocus(
    val id: String,
    val theme: String,
    val reference: String,
    val verse: String,
    val reflection: String,
    val prayer: String
)

private val BOLD_WORDS = listOf(
    DevotionalFocus("bold_joshua", "Courage", "Joshua 1:9",
        "Haven't I commanded you? Be strong and courageous. Don't be afraid. Don't be dismayed, for the LORD your God is with you wherever you go.",
        "Courage isn't the absence of fear — it's moving forward because God goes with you. Today you have energy to spare; spend it on something that takes courage.",
        "Lord, You go with me today. Make me bold for what matters. Amen."),
    DevotionalFocus("bold_isaiah", "Renewed strength", "Isaiah 40:31",
        "But those who wait for the LORD will renew their strength. They will mount up with wings like eagles. They will run, and not be weary. They will walk, and not faint.",
        "Your strength today is a gift, not an achievement. Run with it — and remember where it comes from.",
        "Father, thank You for strength today. Let me run and not grow weary. Amen."),
    DevotionalFocus("bold_hebrews", "Run your race", "Hebrews 12:1",
        "…let's run with perseverance the race that is set before us,",
        "Your race is yours — not anyone else's pace or distance. Lay down what weighs you down and run today with purpose.",
        "Jesus, help me lay aside what holds me back and run my race well. Amen."),
    DevotionalFocus("bold_timothy", "Power, love, self-control", "2 Timothy 1:7",
        "For God didn't give us a spirit of fear, but of power, love, and self-control.",
        "High-energy days are perfect for the thing you've been avoiding. Fear isn't from God; power, love and self-control are.",
        "Holy Spirit, fill me with Your power and love today. Amen."),
    DevotionalFocus("bold_corinthians", "Run to win", "1 Corinthians 9:24",
        "Don't you know that those who run in a race all run, but one receives the prize? Run like that, so that you may win.",
        "Paul used the athlete's discipline as a picture of faith. Train your body with purpose today — and train your soul the same way.",
        "Lord, let my discipline today honor You, body and soul. Amen."),
    DevotionalFocus("bold_philippians", "All things through Christ", "Philippians 4:13",
        "I can do all things through Christ, who strengthens me.",
        "Paul wrote this about contentment in every circumstance — strong days and hard ones alike. Today is a strong one; give Him the credit.",
        "Christ, You are my strength on the good days too. Amen.")
)

private val STEADY_WORDS = listOf(
    DevotionalFocus("steady_colossians", "Whole-hearted", "Colossians 3:23",
        "And whatever you do, work heartily, as for the Lord, and not for men,",
        "Steady days are where faithfulness is built — the ordinary reps of life done for an audience of One.",
        "Lord, I offer You the ordinary work of today. Amen."),
    DevotionalFocus("steady_galatians", "Don't give up", "Galatians 6:9",
        "Let's not be weary in doing good, for we will reap in due season, if we don't give up.",
        "Consistency rarely feels dramatic. Keep showing up — the harvest comes in due season.",
        "Father, give me patience to keep sowing. Amen."),
    DevotionalFocus("steady_psalm118", "This is the day", "Psalm 118:24",
        "This is the day that the LORD has made. We will rejoice and be glad in it!",
        "Not a perfect day — this day. Find one ordinary thing to rejoice in before lunch.",
        "Lord, open my eyes to the gifts in this ordinary day. Amen."),
    DevotionalFocus("steady_lamentations", "New every morning", "Lamentations 3:22–23",
        "It is because of the LORD's loving kindnesses that we are not consumed, because his compassion doesn't fail. They are new every morning. Great is your faithfulness.",
        "Yesterday doesn't define today. His mercy arrived fresh this morning — start from there.",
        "Thank You for new mercy this morning. Great is Your faithfulness. Amen."),
    DevotionalFocus("steady_romans", "A living offering", "Romans 12:1",
        "…present your bodies a living sacrifice, holy, acceptable to God, which is your spiritual service.",
        "Caring for your body is worship when you offer it to God. Today's movement can be a prayer.",
        "Lord, I offer You this body and this day. Amen."),
    DevotionalFocus("steady_temple", "Your body matters to God", "1 Corinthians 6:19",
        "Or don't you know that your body is a temple of the Holy Spirit which is in you, which you have from God?",
        "Not a project to perfect — a temple to care for. Eat, move and rest today like it belongs to Someone who loves you.",
        "Holy Spirit, help me care for this temple well today. Amen.")
)

private val GROUNDING_WORDS = listOf(
    DevotionalFocus("ground_matthew", "Come and rest", "Matthew 11:28",
        "Come to me, all you who labor and are heavily burdened, and I will give you rest.",
        "Jesus doesn't say \"try harder.\" He says come. On a low-energy day, coming to Him is the whole assignment.",
        "Jesus, I'm tired. I come to You. Give me Your rest. Amen."),
    DevotionalFocus("ground_psalm23", "Still waters", "Psalm 23:2–3",
        "He makes me lie down in green pastures. He leads me beside still waters. He restores my soul.",
        "Sometimes the Shepherd makes us lie down. A slower day isn't a failure — it may be His leading.",
        "Good Shepherd, lead me to still waters today. Restore my soul. Amen."),
    DevotionalFocus("ground_psalm46", "Be still", "Psalm 46:10",
        "Be still, and know that I am God.",
        "Stillness is an act of trust. Give God three quiet minutes today before you reach for your phone.",
        "Lord, I'm choosing stillness. You are God, and I am not. Amen."),
    DevotionalFocus("ground_isaiah30", "Quiet strength", "Isaiah 30:15",
        "You will be saved in returning and rest. Your strength will be in quietness and in confidence.",
        "Strength isn't always loud. Today it may look like quietness and confidence in God.",
        "Father, be my quiet strength today. Amen."),
    DevotionalFocus("ground_corinthians", "Grace in weakness", "2 Corinthians 12:9",
        "My grace is sufficient for you, for my power is made perfect in weakness.",
        "You don't need to feel strong for God to be strong in you. Low days are exactly where His power shows up.",
        "Lord, Your grace is enough for today. Be strong in my weakness. Amen.")
)

private val REST_WORDS = listOf(
    DevotionalFocus("rest_psalm4", "Lie down in peace", "Psalm 4:8",
        "In peace I will both lay myself down and sleep, for you, the LORD alone, make me live in safety.",
        "Rest is trust in action — you lie down because Someone else keeps watch.",
        "Lord, You keep me safe. I lay this day down in peace. Amen."),
    DevotionalFocus("rest_psalm127", "He gives sleep", "Psalm 127:2",
        "…for he gives sleep to his loved ones.",
        "You don't have to earn rest. It's a gift He gives to the people He loves — and that includes you.",
        "Father, I receive Your rest as a gift. Amen."),
    DevotionalFocus("rest_exodus", "Be still", "Exodus 14:14",
        "The LORD will fight for you, and you shall be still.",
        "Some battles are His, not yours. Today, let Him fight while you recover.",
        "Lord, I hand You what I can't carry today. Amen."),
    DevotionalFocus("rest_psalm62", "Rest in God alone", "Psalm 62:1",
        "My soul rests in God alone. My salvation is from him.",
        "Not in productivity, not in a perfect streak — in God alone.",
        "My soul rests in You, Lord. Amen."),
    DevotionalFocus("rest_john", "His peace", "John 14:27",
        "Peace I leave with you. My peace I give to you; not as the world gives, give I to you. Don't let your heart be troubled, neither let it be fearful.",
        "The world's peace depends on circumstances. His doesn't. Receive it on a day you can't produce it yourself.",
        "Jesus, I receive Your peace today. Amen."),
    DevotionalFocus("rest_psalm34", "Near to you", "Psalm 34:18",
        "The LORD is near to those who have a broken heart, and saves those who have a crushed spirit.",
        "If today is heavy, He is not far off. He comes close.",
        "Lord, come close today. I need You. Amen.")
)

/** Post-menopause draws from the Wisdom Season track alongside the zone pool. */
private fun wisdomAsFocus(): List<DevotionalFocus> =
    WISDOM_SEASON.filter { !it.paraphrase }.mapIndexed { i, w ->
        DevotionalFocus("wisdom_$i", "Wisdom season", w.reference, w.verse, w.reflection, "Lord, make this season fruitful. ${w.prompt} Amen.")
    }

fun devotionalPoolFor(zone: EnergyZone): List<DevotionalFocus> = when (zone) {
    EnergyZone.HIGH -> BOLD_WORDS
    EnergyZone.STEADY -> STEADY_WORDS
    EnergyZone.LOW -> GROUNDING_WORDS
    EnergyZone.RECOVER -> REST_WORDS
}

// ── Coach inputs and the plan ──────────────────────────────────────────────────

data class CoachInput(
    val gender: UserGender,
    val lifeStage: LifeStage,
    val cyclePhase: CyclePhase?,          // null when no period is logged (or post-menopause / men)
    val cycleDay: Int,
    val cycleLength: Int,
    val mensPhase: MensPhase,
    val dayOfWeek: Int,                   // Calendar.MONDAY..SUNDAY
    val hour: Int,                        // 0..23 local
    val checkIn: DailyCheckIn?,           // today's check-in, if any
    val symptomsToday: Set<String>,
    val daySeed: Int,
    val workedOutToday: Boolean = false,
    val yesterdayKind: MoveKind? = null,
    /** False for Wellness users: no Bible verse, prayer or faith sessions in the plan. */
    val faith: Boolean = true,
    /** Last night and this morning from a ring or watch, when the person's plan includes those insights. */
    val wear: com.holysteps.app.health.HealthSnapshot? = null,
    /** Today is the person's Sabbath: streaks and the step goal rest, and the plan is about rest. */
    val sabbath: Boolean = false,
    /** Today's latest camera calm check (bpm) and the person's usual resting reading, when both exist. */
    val calmBpm: Int? = null,
    val calmUsualBpm: Int? = null,
    /** Last night's coughs from sleep sounds, and the person's usual count. */
    val coughsLastNight: Int? = null,
    val coughsUsual: Int? = null,
    /** Week of pregnancy, when she's in pregnancy mode: the plan stays gentle and never uses the cycle. */
    val pregnancyWeek: Int? = null,
    /** In the months after a birth: gentle recovery, no cycle phase. */
    val postpartum: Boolean = false,
    /** How the person rated last night on the Adaptive Coach screen ("poor", "okay", "great"), when today's check-in has no sleep answer. */
    val sleepRated: String = "",
    /** Age from the optional birth year (null when not given): 65+ gets no jumping and balance work 3 days a week. */
    val age: Int? = null
)

data class DailyCoachPlan(
    val zone: EnergyZone,
    val rhythmLabel: String,
    val reasons: List<String>,
    val routine: GuidedRoutine,
    val gentler: GuidedRoutine?,
    val stronger: GuidedRoutine?,
    val devotional: DevotionalFocus,
    val journeyId: String,
    val nourish: String,
    val stepTargetMultiplier: Double,
    val needsCheckIn: Boolean
)

private val PAIN_SYMPTOMS = listOf("Cramps", "Headache", "Nausea", "Back pain", "Pelvic pain", "Racing heart")
private val TIRED_SYMPTOMS = listOf("Tired", "Fatigue", "Poor sleep", "Night sweats", "Hot flashes", "Joint aches", "Brain fog")

private fun hasAny(symptoms: Set<String>, words: List<String>): String? =
    symptoms.firstOrNull { s -> words.any { w -> s.contains(w, ignoreCase = true) } }

/** Base zone from the body rhythm alone, plus a one-line explanation. */
internal fun baseZone(input: CoachInput): Pair<EnergyZone, String> {
    if (input.gender == UserGender.MALE) {
        val z = when (input.mensPhase) {
            MensPhase.PEAK -> EnergyZone.HIGH
            MensPhase.BUILD -> EnergyZone.STEADY
            MensPhase.REST -> EnergyZone.LOW
            MensPhase.RESET -> EnergyZone.RECOVER
        }
        return z to "${input.mensPhase.emoji} ${input.mensPhase.label} — ${input.mensPhase.tip}"
    }
    if (input.gender == UserGender.FEMALE && input.lifeStage == LifeStage.POSTMENOPAUSE) {
        val focus = vitalityFocusFor(input.dayOfWeek)
        val z = when (focus) {
            VitalityFocus.STRENGTH, VitalityFocus.CARDIO, VitalityFocus.NATURE -> EnergyZone.STEADY
            VitalityFocus.INTERVALS -> EnergyZone.HIGH
            VitalityFocus.BALANCE -> EnergyZone.LOW
            VitalityFocus.RESTORE -> EnergyZone.RECOVER
        }
        return z to "${focus.emoji} ${focus.description}"
    }
    if (input.postpartum) {
        return EnergyZone.RECOVER to "🍼 After birth: rest when the baby rests, short easy walks, and pelvic-floor breathing. Wait for your doctor's okay (often around six weeks) before harder exercise."
    }
    // ACOG (Committee Opinion 804): about 150 minutes a week of moderate activity unless her doctor says otherwise.
    // A steady (talk-while-you-move) day by default; how she feels can make it gentler, never all-out (see buildDailyCoachPlan).
    input.pregnancyWeek?.let { w ->
        return EnergyZone.STEADY to "🤰 Week $w of pregnancy: aim for about 150 minutes a week of moderate movement, like brisk walking, unless your doctor or midwife advises otherwise. You should still be able to talk while you move."
    }
    // The cycle explains the day but never sets it harder: studies find at most a small, inconsistent difference in
    // performance across the cycle (McNulty 2020; Colenso-Semple 2023). As in Programs.tuneFor: steady by default,
    // lighter on period days and just before one, and her check-in and symptoms decide from there.
    val phase = input.cyclePhase
        ?: return EnergyZone.STEADY to "🌸 Log your last period and this plan syncs to your cycle. Until then, a steady day."
    val daysLeft = input.cycleLength - input.cycleDay + 1
    val feelsGood = (input.checkIn?.energy ?: 0) >= 4
    fun lighter(text: String) = (if (feelsGood) EnergyZone.STEADY else EnergyZone.LOW) to text
    return when (phase) {
        CyclePhase.MENSTRUAL ->
            lighter("🌹 Period day ${input.cycleDay}: go by how you feel today. Gentle movement and heat can ease cramps.")
        CyclePhase.FOLLICULAR ->
            EnergyZone.STEADY to "🌱 Follicular phase (day ${input.cycleDay}): some women feel more energetic now and others notice no change. Go by how you feel."
        CyclePhase.OVULATION ->
            EnergyZone.STEADY to "✨ Around ovulation (day ${input.cycleDay}): some women feel more energetic now and others notice no change. Go by how you feel."
        CyclePhase.LUTEAL ->
            if (daysLeft <= 0) lighter("🌙 Your period is due: energy often dips around now, so gentler training usually feels better.")
            else if (daysLeft <= 5) lighter("🌙 Late luteal ($daysLeft day${if (daysLeft == 1) "" else "s"} before your period): energy often dips — gentler training usually feels better.")
            else EnergyZone.STEADY to "🌙 Luteal phase (day ${input.cycleDay}): progesterone is up, and many find steady, moderate effort feels best."
    }
}

/**
 * Applies today's real signals on top of the rhythm. Rules, in order:
 *  • energy 1 → recover; 2 → at most gentle; 3 → at most steady; 5 → one step up
 *  • poor sleep → at most steady
 *  • pain/nausea symptoms → at most gentle; fatigue-type symptoms → at most steady
 *  • low mood (1–2) → at most steady (movement helps mood, but not a hard session)
 */
internal fun adjustedZone(base: EnergyZone, input: CoachInput): Pair<EnergyZone, List<String>> {
    var zone = base
    val reasons = mutableListOf<String>()
    val c = input.checkIn
    if (c != null) {
        when (c.energy) {
            1 -> { zone = EnergyZone.RECOVER; reasons += "You checked in at energy 1/5 — today is about recovery." }
            2 -> if (zone.rank > EnergyZone.LOW.rank) { zone = EnergyZone.LOW; reasons += "Energy 2/5 — your plan is gentler than your rhythm alone suggests." }
            3 -> if (zone.rank > EnergyZone.STEADY.rank) { zone = EnergyZone.STEADY; reasons += "Energy 3/5 — steady beats all-out today." }
            5 -> if (zone != EnergyZone.HIGH) { zone = zone.up(); reasons += "Energy 5/5 — we've turned it up a notch." }
        }
        if (c.sleep == "poor" && zone.rank > EnergyZone.STEADY.rank) {
            zone = EnergyZone.STEADY; reasons += "Poor sleep logged — recovery beats intensity today."
        }
        if (c.mood <= 2 && zone.rank > EnergyZone.STEADY.rank) {
            zone = EnergyZone.STEADY; reasons += "Low mood today — moderate movement lifts mood without draining you."
        }
    }
    // The sleep answer given on the Adaptive Coach screen counts the same as the one in the daily check-in.
    if (c?.sleep.isNullOrBlank() && input.sleepRated == "poor" && zone.rank > EnergyZone.STEADY.rank) {
        zone = EnergyZone.STEADY; reasons += "Poor sleep logged — recovery beats intensity today."
    }
    // A ring or watch: what last night and this morning actually looked like. A sleep rating the person gave
    // themselves wins over the watch's; heart numbers count only against the person's own usual.
    input.wear?.let { w ->
        val sleepMin = w.sleep?.minutes ?: 0
        val rated = c?.sleep?.isNotBlank() == true || input.sleepRated.isNotBlank()
        if (!rated && sleepMin in 1 until 5 * 60 && zone.rank > EnergyZone.LOW.rank) {
            zone = EnergyZone.LOW; reasons += "Your ring or watch shows ${fmtMinutes(sleepMin)} of sleep, so today is gentler."
        } else if (!rated && sleepMin in 5 * 60 until 6 * 60 && zone.rank > EnergyZone.STEADY.rank) {
            zone = EnergyZone.STEADY; reasons += "Your ring or watch shows ${fmtMinutes(sleepMin)} of sleep: steady beats all-out today."
        }
        val hrUp = w.restingHr != null && w.restingHrBaseline != null && w.restingHr - w.restingHrBaseline >= 5
        val hrvDown = w.hrvMs != null && w.hrvBaseline != null && w.hrvBaseline > 0 && (w.hrvBaseline - w.hrvMs).toDouble() / w.hrvBaseline >= 0.15
        if ((hrUp || hrvDown) && zone.rank > EnergyZone.LOW.rank) {
            zone = EnergyZone.LOW
            reasons += if (hrUp) "Your resting heart rate is ${w.restingHr} bpm, above your usual ${w.restingHrBaseline}: your body may be recovering, so today is gentler."
                else "Your heart rate variability is lower than usual: your body may be recovering, so today is gentler."
        }
    }
    if (input.coughsLastNight != null && input.coughsLastNight >= 10 && input.coughsLastNight >= (input.coughsUsual ?: 0) * 2 + 5 && zone.rank > EnergyZone.LOW.rank) {
        zone = EnergyZone.LOW; reasons += "You coughed a lot last night (${input.coughsLastNight} times), so today is gentler, with extra rest."
    }
    if (input.calmBpm != null && input.calmUsualBpm != null && input.calmBpm - input.calmUsualBpm >= 10 && zone.rank > EnergyZone.STEADY.rank) {
        zone = EnergyZone.STEADY; reasons += "Your calm check showed ${input.calmBpm} bpm, above your usual ${input.calmUsualBpm}: a steady day, and a calm session may help."
    }
    val symptoms = input.symptomsToday + (c?.symptoms ?: emptySet())
    hasAny(symptoms, PAIN_SYMPTOMS)?.let { s ->
        if (zone.rank > EnergyZone.LOW.rank) { zone = EnergyZone.LOW; reasons += "${s.trim()} logged — swapped to gentler movement." }
    }
    hasAny(symptoms, TIRED_SYMPTOMS)?.let { s ->
        if (zone.rank > EnergyZone.STEADY.rank) { zone = EnergyZone.STEADY; reasons += "${s.trim()} logged — capped at a steady effort." }
    }
    return zone to reasons
}

private fun isPostMeno(input: CoachInput) = input.gender == UserGender.FEMALE && input.lifeStage == LifeStage.POSTMENOPAUSE

// ── Safety by age and pregnancy ────────────────────────────────────────────────
// CDC / US guidelines and WHO 2020: adults 65+ should do balance training plus strength (multicomponent activity) on
// 3 or more days a week, and falls are the biggest risk, so the plan skips jumping and running sprints at 65+ and
// leads with low-impact sessions from 50. ACOG (Committee Opinion 804, reaffirmed): moderate activity in pregnancy,
// no contact or fall-risk activity, and no long stretches lying flat on the back after the first trimester.

internal fun isOlderAdult(input: CoachInput) = (input.age ?: 0) >= 65
internal fun isMidlifeAdult(input: CoachInput) = (input.age ?: 0) in 50..64

/** Jumping, running intervals and hill or stair sprints: left out of the plan at 65+, in pregnancy, and by default from 50. */
internal val HIGH_IMPACT_ROUTINES = setOf("hiit_power", "tempo_intervals", "hill_stair_intervals")

/** The week after which long stretches lying flat on the back are left out (end of the first trimester). */
const val PREGNANCY_SUPINE_AFTER_WEEK = 13
private const val SUPINE_LIMIT_SECONDS = 60
private val SUPINE_MOVES = setOf("Glute bridges", "Dead bug", "Bridge with march", "Modified hundred", "Single-leg stretch")

/** Seconds of [r] spent lying flat on the back. */
internal fun supineSeconds(r: GuidedRoutine): Int = r.steps.filter { s ->
    !s.isRest && (s.name.substringBefore(" · round") in SUPINE_MOVES || s.cue.contains("on your back", ignoreCase = true) || s.cue.startsWith("Lie still"))
}.sumOf { it.seconds }

/** Safe for week [week] of pregnancy: no high-impact or fall-risk session, and after week 13 no more than a minute on the back. */
internal fun pregnancySafe(r: GuidedRoutine, week: Int): Boolean =
    r.id !in HIGH_IMPACT_ROUTINES && r.id != "park_bench_circuit" &&
        (week <= PREGNANCY_SUPINE_AFTER_WEEK || supineSeconds(r) <= SUPINE_LIMIT_SECONDS)

/** At 65+: three balance days a week (Mon/Wed/Fri; Tue/Wed/Sat after menopause so the two strength days stay), never on the Sabbath. */
internal fun isBalanceDay(input: CoachInput): Boolean = isOlderAdult(input) && !input.sabbath && input.pregnancyWeek == null &&
    input.dayOfWeek in (if (isPostMeno(input)) setOf(Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.SATURDAY)
        else setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY))

/** ACOG's signs to stop exercising and call the doctor or midwife. */
const val PREGNANCY_STOP_SIGNS =
    "Pregnant? Stop and call your doctor or midwife if you have vaginal bleeding, fluid leaking, regular painful contractions, dizziness or feeling faint, shortness of breath before you start, chest pain, a headache, muscle weakness that affects your balance, or calf pain or swelling. After week 13, do floor moves on your side or on hands and knees instead of flat on your back."

/** Routine candidates for a zone, in preference order for this person, with the age and pregnancy limits applied. */
internal fun routineCandidates(zone: EnergyZone, input: CoachInput): List<GuidedRoutine> {
    fun ids(vararg id: String) = id.mapNotNull { routineById(it) }
    input.pregnancyWeek?.let { w ->
        val list = when (zone) {
            EnergyZone.HIGH -> ids("gentle_intervals", "strength_builder")
            EnergyZone.STEADY -> ids("gentle_intervals", "brisk_prayer_walk", "steady_strength", "strength_builder", "heart_walk")
            EnergyZone.LOW -> ids("treadmill_walk", "easy_walk", "mobility_reset", "restorative_stretch", "gentle_yoga")
            EnergyZone.RECOVER -> ids("restorative_stretch", "easy_walk", "gentle_yoga")
        }
        return list.filter { pregnancySafe(it, w) && zone in it.zones }
    }
    val base = ageFreeCandidates(zone, input)
    if (!isOlderAdult(input) && !isMidlifeAdult(input)) return base
    val older = isOlderAdult(input)
    // After menopause the Vitality week already plans strength and balance: keep its focus, adding balance only on balance days.
    val extra = if (isPostMeno(input)) (if (isBalanceDay(input)) ids("balance_drills") else emptyList()) else when (zone) {
        EnergyZone.HIGH -> ids("strength_builder", "gentle_intervals", "bone_strength")
        EnergyZone.STEADY -> if (older) ids("bone_strength", "balance_drills", "heart_walk") else ids("bone_strength")
        EnergyZone.LOW -> ids("balance_drills")
        EnergyZone.RECOVER -> emptyList()
    }
    val list = (base + extra).distinctBy { it.id }.filter { it.id !in HIGH_IMPACT_ROUTINES && zone in it.zones }
    val balance = list.firstOrNull { it.id == "balance_drills" }
    return if (isBalanceDay(input) && balance != null) listOf(balance) + (list - balance) else list
}

/** The candidates before any age or pregnancy limit. */
private fun ageFreeCandidates(zone: EnergyZone, input: CoachInput): List<GuidedRoutine> {
    fun ids(vararg id: String) = id.mapNotNull { routineById(it) }
    if (isPostMeno(input)) {
        val focus = vitalityFocusFor(input.dayOfWeek)
        val planned = when (focus) {
            VitalityFocus.STRENGTH -> ids("bone_strength", "steady_strength")
            VitalityFocus.CARDIO -> ids("heart_walk", "gentle_intervals")
            VitalityFocus.BALANCE -> ids("balance_drills", "mobility_reset")
            VitalityFocus.INTERVALS -> ids("gentle_intervals", "heart_walk")
            VitalityFocus.NATURE -> ids("brisk_prayer_walk", "easy_walk")
            VitalityFocus.RESTORE -> ids("restorative_stretch", "gentle_yoga")
        }
        // Keep the day's planned focus whenever it fits the zone; otherwise go gentler.
        val fitting = planned.filter { zone in it.zones }
        return fitting.ifEmpty {
            when (zone) {
                EnergyZone.HIGH, EnergyZone.STEADY -> ids("bone_strength", "heart_walk", "balance_drills")
                EnergyZone.LOW -> ids("balance_drills", "mobility_reset", "gentle_yoga", "easy_walk")
                EnergyZone.RECOVER -> ids("restorative_stretch", "gentle_yoga", "easy_walk")
            }
        }
    }
    val menstrual = input.gender == UserGender.FEMALE && input.cyclePhase == CyclePhase.MENSTRUAL
    return when (zone) {
        EnergyZone.HIGH -> ids("hiit_power", "strength_builder", "tempo_intervals")
        EnergyZone.STEADY -> ids("strength_builder", "steady_strength", "pilates_core", "brisk_prayer_walk")
        EnergyZone.LOW -> if (menstrual) ids("cramp_relief", "gentle_yoga", "easy_walk") else ids("gentle_yoga", "mobility_reset", "pilates_core", "easy_walk")
        EnergyZone.RECOVER -> if (menstrual) ids("cramp_relief", "restorative_stretch", "easy_walk") else ids("restorative_stretch", "gentle_yoga", "easy_walk")
    }
}

private fun pickRoutine(candidates: List<GuidedRoutine>, input: CoachInput): GuidedRoutine {
    val rotated = dailyRotation(candidates, candidates.size, input.daySeed)
    // Don't stack the same hard kind two days running when an alternative exists.
    val avoid = input.yesterdayKind?.takeIf { it == MoveKind.HIIT || it == MoveKind.STRENGTH }
    return rotated.firstOrNull { it.kind != avoid } ?: rotated.first()
}

/** Picks today's Sanctuary journey for the time of day, zone and life stage. */
internal fun pickJourney(zone: EnergyZone, input: CoachInput): String {
    val id = pickFaithJourney(zone, input)
    return if (input.faith) id else sessionIdFor(id, ContentMode.WELLNESS)
}

private fun pickFaithJourney(zone: EnergyZone, input: CoachInput): String {
    val symptoms = input.symptomsToday + (input.checkIn?.symptoms ?: emptySet())
    val postMeno = isPostMeno(input)
    val hotFlash = symptoms.any { it.contains("Hot flashes") }
    val nightSweats = symptoms.any { it.contains("Night sweats") || it.contains("Poor sleep") }
    val anxious = symptoms.any { it.contains("Anxious") } || (input.checkIn?.let { it.peace <= 2 || it.mood <= 2 } ?: false)
    val h = input.hour
    return when {
        h >= 21 || h < 4 -> when {
            (postMeno || input.lifeStage == LifeStage.PERIMENOPAUSE) && nightSweats -> "night_sweats_reset"
            input.cyclePhase == CyclePhase.LUTEAL || input.cyclePhase == CyclePhase.MENSTRUAL -> "cycle_sleep_story"
            input.daySeed % 2 == 0 -> "bedtime_stretch_psalm4"
            else -> "psalm23_sleep"
        }
        hotFlash -> "hot_flash_calm"
        input.workedOutToday && h < 21 -> "post_workout_gratitude"
        input.cyclePhase == CyclePhase.MENSTRUAL && input.cycleDay <= 3 -> "cycle_comfort"
        h < 11 -> when {
            anxious -> "anxious_morning_reset"
            zone == EnergyZone.HIGH -> if (input.cyclePhase == CyclePhase.FOLLICULAR) "follicular_fresh_start" else "bold_morning"
            zone == EnergyZone.STEADY -> "morning_awakening"
            else -> "new_day_new_mercy"
        }
        h < 17 -> if (anxious) "anxiety_anchor" else if (input.daySeed % 2 == 0) "midday_breath_reset" else "desk_stretch_breathe"
        else -> when {
            postMeno -> "wisdom_season_evening"
            zone.rank <= EnergyZone.LOW.rank -> "evening_surrender"
            else -> "prayer_of_examen"
        }
    }
}

private fun nourishFor(input: CoachInput, zone: EnergyZone): String = when {
    input.gender == UserGender.MALE -> dailyPick(input.mensPhase.nourishTipsPool, input.daySeed)
    isPostMeno(input) -> dailyPick(VITALITY_NOURISH, input.daySeed)
    input.cyclePhase != null -> phasePlan(input.cyclePhase, input.daySeed).mealIdea
    else -> when (zone) {
        EnergyZone.HIGH -> "Fuel the effort: protein and slow carbs a couple of hours before you train."
        EnergyZone.STEADY -> "Protein at every meal and plenty of water keep a steady day steady."
        EnergyZone.LOW -> "Warm, simple food today — soup, eggs, oats. Be kind to your body."
        EnergyZone.RECOVER -> "Hydrate, eat something nourishing, and don't skip meals on a recovery day."
    }
}

/** The whole daily plan. Deterministic for a given input — same day, same signals, same plan. */
fun buildDailyCoachPlan(input: CoachInput): DailyCoachPlan {
    val (base, rhythmReason) = baseZone(input)
    val (adjusted, adjustReasons0) = adjustedZone(base, input)
    // The Sabbath: rest is the plan. Streaks and the step goal rest too (see DayPlan).
    val restDay = if (input.sabbath) EnergyZone.minOf(adjusted, EnergyZone.LOW) else adjusted
    // Pregnancy: moderate is the goal (ACOG), so an energetic day stays steady. At 65+, a balance day is a steady one.
    val pregnant = input.pregnancyWeek != null
    val zone = if ((pregnant || isBalanceDay(input)) && restDay == EnergyZone.HIGH) EnergyZone.STEADY else restDay
    val adjustReasons = buildList {
        addAll(adjustReasons0)
        if (input.sabbath) add(if (input.faith) "🕊️ Your Sabbath: your streaks and step goal rest today. Walk only if it refreshes you."
            else "🌿 Your rest day: your streaks and step goal rest today. Move only if it refreshes you.")
        if (pregnant && restDay == EnergyZone.HIGH) add("Lots of energy today: keep it moderate, at a pace where you can still talk.")
        if (isOlderAdult(input)) add(if (isBalanceDay(input) && zone in setOf(EnergyZone.STEADY, EnergyZone.LOW)) "🦩 Balance day: at 65 and over, balance and strength work 3 days a week helps prevent falls."
            else "At 65 and over, your plan leaves out jumping and sprints and adds balance work 3 days a week.")
        else if (isMidlifeAdult(input)) add("Over 50, low-impact options come first. Joint-friendly strength keeps muscle and bone strong.")
    }

    val candidates = routineCandidates(zone, input)
    // A balance day at 65+ always gets the balance session (it leads the list).
    val routine = if (isBalanceDay(input) && candidates.firstOrNull()?.id == "balance_drills") candidates.first() else pickRoutine(candidates, input)
    val gentlerZone = zone.down()
    val strongerZone = zone.up()
    val gentler = if (gentlerZone != zone) routineCandidates(gentlerZone, input).firstOrNull { it.id != routine.id } else null
    // No harder option in pregnancy: moderate effort is the goal.
    val stronger = if (strongerZone != zone && !pregnant) routineCandidates(strongerZone, input).firstOrNull { it.id != routine.id } else null
    // In pregnancy every session carries ACOG's signs to stop.
    fun GuidedRoutine.safe() = if (pregnant) copy(caution = PREGNANCY_STOP_SIGNS) else this

    val pool = if (input.sabbath) devotionalPoolFor(EnergyZone.RECOVER) else devotionalPoolFor(zone) + if (isPostMeno(input)) wisdomAsFocus() else emptyList()
    val devotional = if (input.faith) dailyPick(pool, input.daySeed) else reflectionFor(zone, input.daySeed).asFocus()

    val reasons = buildList {
        add(rhythmReason)
        addAll(adjustReasons)
        if (input.checkIn == null) add("Check in (10 seconds) and today's plan adapts to how you actually feel.")
    }

    return DailyCoachPlan(
        zone = zone,
        // The rhythm name alone ("Peak Drive") under a "Gentle day" chip read as a contradiction once the
        // check-in or sleep eased the day, so say that it was eased (or lifted).
        rhythmLabel = rhythmReason.substringBefore(":").substringBefore(" —").let { label ->
            when {
                zone.rank < base.rank -> "$label, eased for how you feel today"
                zone.rank > base.rank -> "$label, lifted for how you feel today"
                else -> label
            }
        },
        reasons = reasons,
        routine = routine.forMode(input.faith).safe(),
        gentler = gentler?.forMode(input.faith)?.safe(),
        stronger = stronger?.forMode(input.faith)?.safe(),
        devotional = devotional,
        journeyId = pickJourney(zone, input),
        nourish = nourishFor(input, zone),
        stepTargetMultiplier = when (zone) {
            EnergyZone.HIGH -> 1.15
            EnergyZone.STEADY -> 1.0
            EnergyZone.LOW -> 0.8
            EnergyZone.RECOVER -> 0.6
        },
        needsCheckIn = input.checkIn == null
    )
}

/** Builds the coach input from live app state at the current moment. */
fun coachInputFrom(state: AppState, now: Calendar = Calendar.getInstance()): CoachInput {
    val today = todayString()
    val todayCheckIn = state.checkIns.lastOrNull { it.date == today }
    val yesterday = shiftDate(today, -1)
    return CoachInput(
        gender = state.user.gender,
        lifeStage = state.user.lifeStage,
        cyclePhase = if (state.hasCycleData() && !state.user.cycleGoal.pausesPredictions) state.cyclePhase else null,
        postpartum = state.user.gender == UserGender.FEMALE && state.user.cycleGoal == CycleGoal.POSTPARTUM,
        pregnancyWeek = state.pregnancyWeekOrNull(),
        age = state.age(),
        cycleDay = state.currentCycleDay,
        cycleLength = state.user.cycleLength,
        mensPhase = state.mensPhase,
        dayOfWeek = now.get(Calendar.DAY_OF_WEEK),
        hour = now.get(Calendar.HOUR_OF_DAY),
        checkIn = todayCheckIn,
        symptomsToday = state.symptomsToday,
        daySeed = todayEpochDay(),
        workedOutToday = state.coachLog.any { it.date == today },
        yesterdayKind = state.coachLog.lastOrNull { it.date == yesterday }?.kind,
        faith = fitnessFaithFull(state),   // the coach plan lives in Fitness: Faith in Fitness decides its word
        wear = state.wearForInsights(),
        sabbath = DayPlan.isSabbath(today, state.user.sabbathDay),
        sleepRated = state.sleepQualityToday,
        calmBpm = state.calmChecks.lastOrNull { it.tag != CalmReading.TAG_AFTER && todayString() == ymdOf(it.atMs) }?.bpm,
        calmUsualBpm = CalmLog.restingAverage(state.calmChecks.filter { ymdOf(it.atMs) != today }, now.timeInMillis, 14),
        coughsLastNight = com.holysteps.app.audio.SleepSoundStore.nights.value?.lastOrNull()?.takeIf { ymdOf(it.endMs) == today && it.countedCoughs }?.coughs,
        coughsUsual = com.holysteps.app.audio.SleepSoundStore.nights.value?.dropLast(1)?.filter { it.countedCoughs }?.takeLast(14)?.takeIf { it.size >= 3 }?.map { it.coughs }?.sorted()?.let { it[it.size / 2] }
    )
}

/** Week of pregnancy when she's in pregnancy mode, else null. */
fun AppState.pregnancyWeekOrNull(): Int? =
    if (user.cycleGoal == CycleGoal.PREGNANT) CycleSigns.weekFromDue(pregnancyDue, todayString()) ?: 1 else null

private fun ymdOf(ms: Long): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(ms))
