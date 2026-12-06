package com.holysteps.app.ui.art

import com.holysteps.app.data.LifeStage
import com.holysteps.app.data.UserGender

// ═══════════════════════════════════════════════════════════════════════════════
// Exercise and scene poses for HumanFigure.
// Side view faces right. Lying poses have the head on the left.
// ═══════════════════════════════════════════════════════════════════════════════

private val STANDING_POSE = Pose()

object Moves {
    // ── Warm-up / cardio ─────────────────────────────────────────────────────
    val MARCH = FigureMotion(
        Pose(nThigh = 72f, nShin = -6f, fUpper = 38f, fFore = 85f, nUpper = -30f, nFore = -12f),
        Pose(fThigh = 72f, fShin = -6f, nUpper = 38f, nFore = 85f, fUpper = -30f, fFore = -12f),
        anchor = Joint.PELVIS, periodMs = 700
    )
    val WALK = FigureMotion(
        Pose(nThigh = 24f, nShin = 4f, fThigh = -20f, fShin = -32f, nUpper = -22f, nFore = -8f, fUpper = 22f, fFore = 34f),
        Pose(fThigh = 24f, fShin = 4f, nThigh = -20f, nShin = -32f, fUpper = -22f, fFore = -8f, nUpper = 22f, nFore = 34f),
        anchor = Joint.PELVIS, periodMs = 650
    )
    val RUN = FigureMotion(
        Pose(torso = 168f, nThigh = 52f, nShin = -12f, fThigh = -34f, fShin = -105f, fFoot = 10f,
            nUpper = -50f, nFore = 35f, fUpper = 50f, fFore = 145f),
        Pose(torso = 168f, fThigh = 52f, fShin = -12f, nThigh = -34f, nShin = -105f, nFoot = 10f,
            fUpper = -50f, fFore = 35f, nUpper = 50f, nFore = 145f),
        anchor = Joint.PELVIS, periodMs = 520
    )
    val ARM_CIRCLES = FigureMotion(
        Pose(nUpper = 78f, nFore = 82f, fUpper = 78f, fFore = 82f),
        Pose(nUpper = 102f, nFore = 108f, fUpper = 102f, fFore = 108f),
        view = FigureView.FRONT, anchor = Joint.PELVIS, periodMs = 800
    )
    private val HANDS_ON_HIPS = Pose(nUpper = 40f, nFore = -41f, fUpper = 40f, fFore = -41f)
    val HIP_CIRCLES = FigureMotion(
        HANDS_ON_HIPS.copy(torso = 174f), HANDS_ON_HIPS.copy(torso = 186f),
        view = FigureView.FRONT, anchor = Joint.PELVIS, periodMs = 1300
    )
    val TORSO_TWIST = FigureMotion(
        Pose(nUpper = 70f, nFore = 95f, fUpper = -55f, fFore = -30f),
        Pose(fUpper = 70f, fFore = 95f, nUpper = -55f, nFore = -30f),
        anchor = Joint.PELVIS, periodMs = 1100
    )
    val NECK_ROLLS = FigureMotion(Pose(neck = 18f), Pose(neck = -18f), view = FigureView.FRONT, anchor = Joint.PELVIS, periodMs = 2200)
    val SHOULDER_ROLLS = FigureMotion(Pose(nUpper = 4f, fUpper = -4f), Pose(nUpper = -14f, nFore = -6f, fUpper = -18f, fFore = -8f, neck = -4f), anchor = Joint.PELVIS, periodMs = 1400)

    // ── Lower body ───────────────────────────────────────────────────────────
    val SQUAT = FigureMotion(
        Pose(nUpper = 10f, nFore = 14f, fUpper = 4f, fFore = 8f),
        Pose(torso = 146f, nThigh = 82f, nShin = -28f, fThigh = 82f, fShin = -28f,
            nUpper = 95f, nFore = 95f, fUpper = 92f, fFore = 92f),
        periodMs = 1600
    )
    val SQUAT_JUMP = FigureMotion(
        Pose(torso = 146f, nThigh = 82f, nShin = -28f, fThigh = 82f, fShin = -28f,
            nUpper = -40f, nFore = -25f, fUpper = -40f, fFore = -25f),
        Pose(nFoot = 30f, fFoot = 30f, nUpper = 168f, nFore = 172f, fUpper = 165f, fFore = 170f, lift = 0.10f),
        periodMs = 800
    )
    val REVERSE_LUNGE = FigureMotion(
        HANDS_ON_HIPS,
        HANDS_ON_HIPS.copy(nThigh = 85f, nShin = -5f, fThigh = -20f, fShin = -85f, fFoot = 10f),
        periodMs = 1600
    )
    val GLUTE_BRIDGE = FigureMotion(
        Pose(torso = -90f, nThigh = 140f, nShin = 20f, fThigh = 138f, fShin = 22f, nUpper = 90f, nFore = 90f, fUpper = 90f, fFore = 90f),
        Pose(torso = -73f, nThigh = 115f, nShin = 15f, fThigh = 113f, fShin = 17f, nUpper = 75f, nFore = 90f, fUpper = 75f, fFore = 90f),
        anchor = Joint.N_ANKLE, props = setOf(Prop.MAT), periodMs = 1600
    )
    val BRIDGE_MARCH = FigureMotion(
        Pose(torso = -73f, nThigh = 115f, nShin = 15f, fThigh = 113f, fShin = 17f, nUpper = 75f, nFore = 90f, fUpper = 75f, fFore = 90f),
        Pose(torso = -73f, nThigh = 150f, nShin = 88f, fThigh = 113f, fShin = 17f, nUpper = 75f, nFore = 90f, fUpper = 75f, fFore = 90f),
        anchor = Joint.F_ANKLE, props = setOf(Prop.MAT), periodMs = 1200
    )
    val CALF_RAISE = FigureMotion(
        Pose(nUpper = 62f, nFore = 80f),
        Pose(nUpper = 62f, nFore = 80f, nFoot = 35f, fFoot = 35f),
        anchor = Joint.N_TOE, props = setOf(Prop.COUNTER), periodMs = 1300
    )
    val STEP_UP = FigureMotion(
        Pose(nThigh = 70f, nShin = -10f, nUpper = -20f, fUpper = 25f, fFore = 40f),
        Pose(fThigh = 28f, fShin = -24f, nUpper = 20f, nFore = 30f, fUpper = -15f),
        anchor = Joint.N_ANKLE, props = setOf(Prop.STEP), periodMs = 1500
    )
    val SIT_TO_STAND = FigureMotion(
        Pose(torso = 168f, nThigh = 90f, nShin = 0f, fThigh = 90f, fShin = 0f, nUpper = 80f, nFore = 82f, fUpper = 78f, fFore = 80f),
        Pose(nUpper = 70f, nFore = 75f, fUpper = 68f, fFore = 72f),
        props = setOf(Prop.CHAIR), periodMs = 1800
    )
    val FARMER_CARRY = FigureMotion(
        Pose(nThigh = 24f, nShin = 4f, fThigh = -20f, fShin = -30f, nUpper = 2f, nFore = 0f, fUpper = -2f, fFore = 0f),
        Pose(fThigh = 24f, fShin = 4f, nThigh = -20f, nShin = -30f, nUpper = 2f, nFore = 0f, fUpper = -2f, fFore = 0f),
        anchor = Joint.PELVIS, props = setOf(Prop.WEIGHTS), periodMs = 700
    )
    val SKATER = FigureMotion(
        Pose(torso = 140f, nThigh = 45f, nShin = -20f, fThigh = -40f, fShin = -82f, fFoot = 60f,
            nUpper = -40f, nFore = -20f, fUpper = 60f, fFore = 80f),
        Pose(torso = 140f, fThigh = 45f, fShin = -20f, nThigh = -40f, nShin = -82f, nFoot = 60f,
            fUpper = -40f, fFore = -20f, nUpper = 60f, nFore = 80f),
        anchor = Joint.PELVIS, periodMs = 800
    )

    // ── Upper body / core ─────────────────────────────────────────────────────
    private val HIGH_PLANK = Pose(torso = 105f, nThigh = -75f, nShin = -75f, fThigh = -75f, fShin = -75f,
        nFoot = 15f, fFoot = 15f, nUpper = 0f, nFore = 0f, fUpper = 0f, fFore = 0f)
    val PUSH_UP = FigureMotion(
        HIGH_PLANK,
        Pose(torso = 93f, nThigh = -85f, nShin = -85f, fThigh = -85f, fShin = -85f, nFoot = 15f, fFoot = 15f,
            nUpper = -67f, nFore = 56f, fUpper = -67f, fFore = 56f),
        anchor = Joint.N_TOE, props = setOf(Prop.MAT), periodMs = 1500
    )
    val INCLINE_PUSH_UP = FigureMotion(
        Pose(torso = 150f, nThigh = -30f, nShin = -30f, fThigh = -30f, fShin = -30f, nUpper = 60f, nFore = 60f, fUpper = 60f, fFore = 60f),
        Pose(torso = 140f, nThigh = -40f, nShin = -40f, fThigh = -40f, fShin = -40f, nUpper = -10f, nFore = 95f, fUpper = -10f, fFore = 95f),
        anchor = Joint.N_TOE, props = setOf(Prop.COUNTER), periodMs = 1500
    )
    val MOUNTAIN_CLIMBER = FigureMotion(
        HIGH_PLANK.copy(nThigh = 50f, nShin = -85f, nFoot = 0f),
        HIGH_PLANK.copy(fThigh = 50f, fShin = -85f, fFoot = 0f),
        anchor = Joint.N_WRIST, props = setOf(Prop.MAT), periodMs = 520
    )
    val PLANK = FigureMotion(
        Pose(torso = 101f, nThigh = -79f, nShin = -79f, fThigh = -79f, fShin = -79f, nFoot = 15f, fFoot = 15f,
            nUpper = 0f, nFore = 90f, fUpper = 0f, fFore = 90f),
        Pose(torso = 102f, nThigh = -78f, nShin = -78f, fThigh = -78f, fShin = -78f, nFoot = 15f, fFoot = 15f,
            nUpper = 0f, nFore = 90f, fUpper = 0f, fFore = 90f),
        anchor = Joint.N_TOE, props = setOf(Prop.MAT), periodMs = 2400
    )
    val SIDE_PLANK = FigureMotion(
        Pose(torso = 104f, nThigh = -76f, nShin = -76f, fThigh = -76f, fShin = -76f, nFoot = 20f, fFoot = 20f,
            fUpper = 0f, fFore = 90f, nUpper = 178f, nFore = 180f),
        Pose(torso = 106f, nThigh = -74f, nShin = -74f, fThigh = -74f, fShin = -74f, nFoot = 20f, fFoot = 20f,
            fUpper = 0f, fFore = 90f, nUpper = 175f, nFore = 178f),
        anchor = Joint.N_TOE, props = setOf(Prop.MAT), periodMs = 2400
    )
    val SHOULDER_TAPS = FigureMotion(
        HIGH_PLANK,
        HIGH_PLANK.copy(nUpper = 22f, nFore = 150f),
        anchor = Joint.F_WRIST, props = setOf(Prop.MAT), periodMs = 900
    )
    val ROW = FigureMotion(
        Pose(torso = 112f, nThigh = 15f, nShin = -10f, fThigh = 15f, fShin = -10f, neck = -10f,
            nUpper = 0f, nFore = 0f, fUpper = 0f, fFore = 0f),
        Pose(torso = 112f, nThigh = 15f, nShin = -10f, fThigh = 15f, fShin = -10f, neck = -10f,
            nUpper = -60f, nFore = 10f, fUpper = -60f, fFore = 10f),
        props = setOf(Prop.WEIGHTS), periodMs = 1400
    )
    val OVERHEAD_PRESS = FigureMotion(
        Pose(nUpper = 92f, nFore = 178f, fUpper = 92f, fFore = 178f),
        Pose(nUpper = 168f, nFore = 172f, fUpper = 168f, fFore = 172f),
        view = FigureView.FRONT, anchor = Joint.PELVIS, props = setOf(Prop.WEIGHTS), periodMs = 1500
    )
    private val ALL_FOURS = Pose(torso = 90f, nThigh = 0f, nShin = -90f, fThigh = 0f, fShin = -90f,
        nFoot = -90f, fFoot = -90f, nUpper = 0f, nFore = 0f, fUpper = 0f, fFore = 0f)
    val BIRD_DOG = FigureMotion(
        ALL_FOURS,
        ALL_FOURS.copy(nUpper = 92f, nFore = 90f, fThigh = -92f, fShin = -90f),
        anchor = Joint.N_KNEE, props = setOf(Prop.MAT), periodMs = 1800
    )
    val CAT_COW = FigureMotion(
        ALL_FOURS.copy(torso = 92f, neck = -28f),
        ALL_FOURS.copy(torso = 86f, neck = 38f),
        anchor = Joint.N_KNEE, props = setOf(Prop.MAT), periodMs = 2400
    )
    private val ON_BACK = Pose(torso = -90f, nThigh = 140f, nShin = 20f, fThigh = 138f, fShin = 22f,
        nUpper = 90f, nFore = 90f, fUpper = 90f, fFore = 90f)
    val DEAD_BUG = FigureMotion(
        Pose(torso = -90f, nThigh = 180f, nShin = 90f, fThigh = 178f, fShin = 92f, nUpper = 180f, nFore = 180f, fUpper = 178f, fFore = 178f),
        Pose(torso = -90f, nThigh = 180f, nShin = 90f, fThigh = 100f, fShin = 96f, nUpper = -110f, nFore = -105f, fUpper = 178f, fFore = 178f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 1800
    )
    val HUNDRED = FigureMotion(
        Pose(torso = -100f, neck = 25f, nThigh = 180f, nShin = 90f, fThigh = 178f, fShin = 92f, nUpper = 85f, nFore = 88f, fUpper = 85f, fFore = 88f),
        Pose(torso = -100f, neck = 25f, nThigh = 180f, nShin = 90f, fThigh = 178f, fShin = 92f, nUpper = 97f, nFore = 98f, fUpper = 97f, fFore = 98f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 500
    )
    val SINGLE_LEG_STRETCH = FigureMotion(
        Pose(torso = -100f, neck = 25f, nThigh = -150f, nShin = 120f, fThigh = 100f, fShin = 100f, nUpper = 140f, nFore = 120f, fUpper = 140f, fFore = 120f),
        Pose(torso = -100f, neck = 25f, fThigh = -150f, fShin = 120f, nThigh = 100f, nShin = 100f, nUpper = 140f, nFore = 120f, fUpper = 140f, fFore = 120f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 1100
    )
    val SIDE_LYING_LEG_LIFT = FigureMotion(
        Pose(torso = -90f, nThigh = 90f, nShin = 90f, fThigh = 90f, fShin = 90f, nFoot = 150f, fFoot = 150f, nUpper = 40f, nFore = 90f, fUpper = -150f, fFore = -110f),
        Pose(torso = -90f, nThigh = 120f, nShin = 120f, fThigh = 90f, fShin = 90f, nFoot = 170f, fFoot = 150f, nUpper = 40f, nFore = 90f, fUpper = -150f, fFore = -110f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 1500
    )
    private val PRONE = Pose(torso = 90f, neck = -12f, nThigh = -90f, nShin = -90f, fThigh = -90f, fShin = -90f,
        nFoot = -95f, fFoot = -95f, nUpper = 92f, nFore = 92f, fUpper = 92f, fFore = 92f)
    val SWIMMING = FigureMotion(
        PRONE.copy(nUpper = 104f, nFore = 104f, fThigh = -102f, fShin = -102f),
        PRONE.copy(fUpper = 104f, fFore = 104f, nThigh = -102f, nShin = -102f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 700
    )

    // ── Yoga / mobility / restore ─────────────────────────────────────────────
    val CHILDS_POSE = FigureMotion(
        Pose(torso = 70f, neck = 0f, nThigh = 52f, nShin = -90f, fThigh = 50f, fShin = -90f, nFoot = -90f, fFoot = -90f,
            nUpper = 75f, nFore = 80f, fUpper = 73f, fFore = 80f),
        Pose(torso = 73f, neck = 0f, nThigh = 52f, nShin = -90f, fThigh = 50f, fShin = -90f, nFoot = -90f, fFoot = -90f,
            nUpper = 75f, nFore = 80f, fUpper = 73f, fFore = 80f),
        anchor = Joint.N_KNEE, props = setOf(Prop.MAT), periodMs = 3200
    )
    val PUPPY_POSE = FigureMotion(
        Pose(torso = 62f, nThigh = 0f, nShin = -90f, fThigh = 0f, fShin = -90f, nFoot = -90f, fFoot = -90f,
            nUpper = 78f, nFore = 86f, fUpper = 76f, fFore = 86f),
        Pose(torso = 58f, nThigh = 2f, nShin = -90f, fThigh = 2f, fShin = -90f, nFoot = -90f, fFoot = -90f,
            nUpper = 80f, nFore = 88f, fUpper = 78f, fFore = 88f),
        anchor = Joint.N_KNEE, props = setOf(Prop.MAT), periodMs = 3200
    )
    val LOW_LUNGE = FigureMotion(
        Pose(nThigh = 88f, nShin = -15f, fThigh = -30f, fShin = -95f, fFoot = -90f, nUpper = 175f, nFore = 178f, fUpper = 172f, fFore = 176f),
        Pose(nThigh = 92f, nShin = -18f, fThigh = -26f, fShin = -95f, fFoot = -90f, nUpper = 176f, nFore = 179f, fUpper = 173f, fFore = 177f),
        props = setOf(Prop.MAT), periodMs = 3000
    )
    val WORLDS_GREATEST = FigureMotion(
        Pose(torso = 140f, nThigh = 88f, nShin = -15f, fThigh = -30f, fShin = -95f, fFoot = -90f, nUpper = 30f, nFore = 20f, fUpper = 35f, fFore = 10f),
        Pose(torso = 150f, nThigh = 88f, nShin = -15f, fThigh = -30f, fShin = -95f, fFoot = -90f, nUpper = 178f, nFore = 180f, fUpper = 35f, fFore = 10f),
        props = setOf(Prop.MAT), periodMs = 2200
    )
    val SEATED_FOLD = FigureMotion(
        Pose(torso = 165f, nThigh = 90f, nShin = 90f, fThigh = 90f, fShin = 90f, nFoot = 175f, fFoot = 175f, nUpper = 60f, nFore = 90f, fUpper = 58f, fFore = 90f),
        Pose(torso = 112f, neck = 10f, nThigh = 90f, nShin = 90f, fThigh = 90f, fShin = 90f, nFoot = 175f, fFoot = 175f, nUpper = 86f, nFore = 90f, fUpper = 84f, fFore = 90f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 3200
    )
    val FORWARD_FOLD = FigureMotion(
        Pose(torso = 150f, neck = 10f, nThigh = 4f, nShin = -2f, fThigh = 4f, fShin = -2f, nUpper = 20f, nFore = 20f, fUpper = 18f, fFore = 18f),
        Pose(torso = 26f, neck = 18f, nThigh = 6f, nShin = -4f, fThigh = 6f, fShin = -4f, nUpper = 4f, nFore = 0f, fUpper = 2f, fFore = 0f),
        periodMs = 3000
    )
    val SUPINE_TWIST = FigureMotion(
        ON_BACK.copy(nThigh = 120f, nShin = 55f, fThigh = 118f, fShin = 57f, nUpper = -100f, nFore = -95f),
        ON_BACK.copy(nThigh = 110f, nShin = 65f, fThigh = 108f, fShin = 67f, nUpper = -100f, nFore = -95f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 3200
    )
    val RECLINED_BUTTERFLY = FigureMotion(
        ON_BACK.copy(nThigh = 126f, nShin = 62f, fThigh = 124f, fShin = 64f, nUpper = 50f, nFore = 110f, fUpper = 50f, fFore = 110f),
        ON_BACK.copy(nThigh = 124f, nShin = 64f, fThigh = 122f, fShin = 66f, nUpper = 52f, nFore = 112f, fUpper = 52f, fFore = 112f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 3600
    )
    val LEGS_UP_WALL = FigureMotion(
        Pose(torso = -90f, nThigh = 180f, nShin = 180f, fThigh = 179f, fShin = 179f, nFoot = 178f, fFoot = 178f, nUpper = -120f, nFore = -100f, fUpper = -118f, fFore = -100f),
        Pose(torso = -90f, nThigh = 180f, nShin = 180f, fThigh = 179f, fShin = 179f, nFoot = 178f, fFoot = 178f, nUpper = -122f, nFore = -102f, fUpper = -120f, fFore = -102f),
        anchor = Joint.PELVIS, props = setOf(Prop.WALL, Prop.MAT), periodMs = 3600
    )
    val KNEES_TO_CHEST = FigureMotion(
        Pose(torso = -90f, nThigh = -150f, nShin = 135f, fThigh = -152f, fShin = 133f, nUpper = 140f, nFore = 110f, fUpper = 140f, fFore = 110f),
        Pose(torso = -84f, nThigh = -146f, nShin = 138f, fThigh = -148f, fShin = 136f, nUpper = 138f, nFore = 108f, fUpper = 138f, fFore = 108f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 1600
    )
    val BELLY_BREATH = FigureMotion(
        ON_BACK.copy(nUpper = 45f, nFore = 120f, fUpper = 45f, fFore = 118f),
        ON_BACK.copy(torso = -91f, nUpper = 47f, nFore = 122f, fUpper = 47f, fFore = 120f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 4000
    )
    val FIGURE_FOUR = FigureMotion(
        ON_BACK.copy(nThigh = 160f, nShin = 95f, fThigh = 150f, fShin = 60f, nUpper = 150f, nFore = 120f),
        ON_BACK.copy(nThigh = 165f, nShin = 98f, fThigh = 156f, fShin = 64f, nUpper = 152f, nFore = 122f),
        anchor = Joint.PELVIS, props = setOf(Prop.MAT), periodMs = 3200
    )
    val QUAD_STRETCH = FigureMotion(
        Pose(nThigh = -5f, nShin = -175f, nFoot = -100f, nUpper = -15f, nFore = -20f, fUpper = 85f, fFore = 90f),
        Pose(nThigh = -8f, nShin = -176f, nFoot = -100f, nUpper = -18f, nFore = -22f, fUpper = 85f, fFore = 90f),
        anchor = Joint.F_ANKLE, props = setOf(Prop.WALL), periodMs = 3000
    )
    val CHEST_OPENER = FigureMotion(
        Pose(torso = 181f, neck = -6f, nUpper = -30f, nFore = -18f, fUpper = -32f, fFore = -18f),
        Pose(torso = 184f, neck = -12f, nUpper = -40f, nFore = -25f, fUpper = -42f, fFore = -25f),
        periodMs = 2800
    )
    val HAMSTRING_SWEEP = FigureMotion(
        Pose(torso = 150f, nThigh = 28f, nShin = 28f, nFoot = 165f, fThigh = 6f, fShin = -8f, nUpper = 60f, nFore = 62f, fUpper = 58f, fFore = 60f),
        Pose(torso = 115f, nThigh = 28f, nShin = 28f, nFoot = 165f, fThigh = 8f, fShin = -10f, nUpper = 10f, nFore = 8f, fUpper = 8f, fFore = 6f),
        anchor = Joint.F_ANKLE, periodMs = 1700
    )
    val ANKLE_CIRCLES = FigureMotion(
        Pose(nThigh = 28f, nShin = 0f, nFoot = 60f, nUpper = 62f, nFore = 80f),
        Pose(nThigh = 28f, nShin = 0f, nFoot = 125f, nUpper = 62f, nFore = 80f),
        anchor = Joint.F_ANKLE, props = setOf(Prop.COUNTER), periodMs = 900
    )
    val SUPPORTED_SQUAT = FigureMotion(
        Pose(torso = 158f, nThigh = 96f, nShin = -38f, fThigh = 96f, fShin = -38f, nUpper = 80f, nFore = 86f, fUpper = 78f, fFore = 84f),
        Pose(torso = 160f, nThigh = 98f, nShin = -40f, fThigh = 98f, fShin = -40f, nUpper = 81f, nFore = 87f, fUpper = 79f, fFore = 85f),
        props = setOf(Prop.COUNTER), periodMs = 3000
    )

    // ── Balance ───────────────────────────────────────────────────────────────
    val SINGLE_LEG_STAND = FigureMotion(
        Pose(torso = 179f, fThigh = 62f, fShin = -28f, nUpper = 62f, nFore = 80f, fUpper = -8f),
        Pose(torso = 181f, fThigh = 64f, fShin = -30f, nUpper = 62f, nFore = 80f, fUpper = -6f),
        props = setOf(Prop.COUNTER), periodMs = 2600
    )
    val HEEL_TO_TOE = FigureMotion(
        Pose(nThigh = 12f, nShin = 2f, fThigh = -10f, fShin = -14f, nUpper = 45f, nFore = 55f, fUpper = 40f, fFore = 50f),
        Pose(fThigh = 12f, fShin = 2f, nThigh = -10f, nShin = -14f, nUpper = 45f, nFore = 55f, fUpper = 40f, fFore = 50f),
        anchor = Joint.PELVIS, periodMs = 1300
    )
    val TANDEM_STANCE = FigureMotion(
        Pose(nThigh = 7f, fThigh = -7f, nUpper = 25f, nFore = 30f, fUpper = 20f, fFore = 25f),
        Pose(torso = 182f, nThigh = 7f, fThigh = -7f, nUpper = 28f, nFore = 33f, fUpper = 18f, fFore = 22f),
        anchor = Joint.PELVIS, periodMs = 2600
    )
    val SIDE_LEG_RAISE = FigureMotion(
        HANDS_ON_HIPS,
        HANDS_ON_HIPS.copy(nThigh = 34f, nShin = 34f),
        view = FigureView.FRONT, anchor = Joint.F_ANKLE, periodMs = 1500
    )
    val CLOCK_REACH = FigureMotion(
        Pose(nThigh = 22f, nShin = 22f, nUpper = 70f, nFore = 80f, fUpper = 70f, fFore = 80f),
        Pose(nThigh = 46f, nShin = 46f, nUpper = 75f, nFore = 84f, fUpper = 66f, fFore = 76f),
        view = FigureView.FRONT, anchor = Joint.F_ANKLE, periodMs = 1700
    )

    // ── Scenes ────────────────────────────────────────────────────────────────
    val KNEEL_PRAY = FigureMotion(
        Pose(torso = 178f, neck = 24f, nThigh = 5f, nShin = -90f, fThigh = 4f, fShin = -90f, nFoot = -90f, fFoot = -90f,
            nUpper = 25f, nFore = 150f, fUpper = 28f, fFore = 148f),
        Pose(torso = 177f, neck = 28f, nThigh = 5f, nShin = -90f, fThigh = 4f, fShin = -90f, nFoot = -90f, fFoot = -90f,
            nUpper = 25f, nFore = 150f, fUpper = 28f, fFore = 148f),
        anchor = Joint.N_KNEE, periodMs = 4000
    )
    val PRAISE = FigureMotion(
        Pose(neck = -10f, nUpper = 152f, nFore = 158f, fUpper = 152f, fFore = 158f),
        Pose(neck = -12f, nUpper = 156f, nFore = 162f, fUpper = 156f, fFore = 162f),
        view = FigureView.FRONT, anchor = Joint.PELVIS, periodMs = 3000
    )
    val SIT_HUG_KNEES = FigureMotion(
        Pose(torso = 165f, neck = 6f, nThigh = 144f, nShin = 5f, fThigh = 142f, fShin = 7f, nUpper = 35f, nFore = 30f, fUpper = 33f, fFore = 28f),
        Pose(torso = 166f, neck = 4f, nThigh = 144f, nShin = 5f, fThigh = 142f, fShin = 7f, nUpper = 35f, nFore = 30f, fUpper = 33f, fFore = 28f),
        anchor = Joint.PELVIS, periodMs = 4000
    )
    val STARGAZE = FigureMotion(
        Pose(torso = -90f, nThigh = 90f, nShin = 90f, fThigh = 92f, fShin = 92f, nFoot = 170f, fFoot = 170f,
            nUpper = -150f, nFore = 100f, fUpper = -150f, fFore = 100f),
        anchor = Joint.PELVIS
    )
    val JOURNAL = FigureMotion(
        Pose(torso = 172f, neck = 26f, nThigh = 84f, nShin = -100f, fThigh = 82f, fShin = -96f, nFoot = -90f, fFoot = -90f,
            nUpper = 28f, nFore = 95f, fUpper = 26f, fFore = 92f),
        Pose(torso = 171f, neck = 30f, nThigh = 84f, nShin = -100f, fThigh = 82f, fShin = -96f, nFoot = -90f, fFoot = -90f,
            nUpper = 30f, nFore = 98f, fUpper = 26f, fFore = 92f),
        anchor = Joint.PELVIS, props = setOf(Prop.BOOK), periodMs = 3000
    )
    val TREE_POSE = FigureMotion(
        Pose(nThigh = 72f, nShin = -112f, nUpper = 172f, nFore = 186f, fUpper = 172f, fFore = 186f),
        Pose(torso = 181f, nThigh = 72f, nShin = -112f, nUpper = 173f, nFore = 187f, fUpper = 173f, fFore = 187f),
        view = FigureView.FRONT, anchor = Joint.F_ANKLE, periodMs = 3600
    )
    // Friends side by side, arms around each other's shoulders (ends keep the outer arm down).
    val ARM_IN_ARM = FigureMotion(
        Pose(nUpper = 112f, nFore = 78f, fUpper = 112f, fFore = 78f),
        Pose(torso = 181f, nUpper = 113f, nFore = 79f, fUpper = 113f, fFore = 79f),
        view = FigureView.FRONT, anchor = Joint.PELVIS, periodMs = 3000
    )
    val ARM_IN_ARM_LEFT_END = FigureMotion(
        Pose(nUpper = 112f, nFore = 78f, fUpper = 8f, fFore = 4f),
        Pose(torso = 181f, nUpper = 113f, nFore = 79f, fUpper = 8f, fFore = 4f),
        view = FigureView.FRONT, anchor = Joint.PELVIS, periodMs = 3000
    )
    val ARM_IN_ARM_RIGHT_END = FigureMotion(
        Pose(fUpper = 112f, fFore = 78f, nUpper = 8f, nFore = 4f),
        Pose(torso = 181f, fUpper = 113f, fFore = 79f, nUpper = 8f, nFore = 4f),
        view = FigureView.FRONT, anchor = Joint.PELVIS, periodMs = 3000
    )
    val STAND = FigureMotion(STANDING_POSE, Pose(torso = 181f), anchor = Joint.PELVIS, periodMs = 3600)
}

/**
 * The demonstration for a routine step, matched from its name. Every step in the
 * routine library maps to a move; rests show a calm standing breath.
 */
fun motionForStep(stepName: String, isRest: Boolean = false): FigureMotion {
    if (isRest) return Moves.STAND
    val n = stepName.lowercase()
    fun has(vararg words: String) = words.any { it in n }
    return when {
        has("squat jump") -> Moves.SQUAT_JUMP
        has("mountain climber") -> Moves.MOUNTAIN_CLIMBER
        has("skater") -> Moves.SKATER
        has("incline push", "counter push") -> Moves.INCLINE_PUSH_UP
        has("push-up", "push up") -> Moves.PUSH_UP
        has("shoulder tap") -> Moves.SHOULDER_TAPS
        has("side plank") -> Moves.SIDE_PLANK
        has("plank") -> Moves.PLANK
        has("reverse lunge") -> Moves.REVERSE_LUNGE
        has("low lunge") -> Moves.LOW_LUNGE
        has("world's greatest", "worlds greatest") -> Moves.WORLDS_GREATEST
        has("bridge with march", "bridge march") -> Moves.BRIDGE_MARCH
        has("bridge") -> Moves.GLUTE_BRIDGE
        has("row") -> Moves.ROW
        has("farmer") -> Moves.FARMER_CARRY
        has("sit-to-stand", "squat to chair") -> Moves.SIT_TO_STAND
        has("supported squat") -> Moves.SUPPORTED_SQUAT
        has("squat") -> Moves.SQUAT
        has("step-up", "step up") -> Moves.STEP_UP
        has("calf") -> Moves.CALF_RAISE
        has("bird dog") -> Moves.BIRD_DOG
        has("dead bug") -> Moves.DEAD_BUG
        has("hundred") -> Moves.HUNDRED
        has("single-leg stretch") -> Moves.SINGLE_LEG_STRETCH
        has("side-lying") -> Moves.SIDE_LYING_LEG_LIFT
        has("swimming") -> Moves.SWIMMING
        has("cat-cow", "cat cow") -> Moves.CAT_COW
        has("child") -> Moves.CHILDS_POSE
        has("puppy") -> Moves.PUPPY_POSE
        has("forward fold") && has("seated") -> Moves.SEATED_FOLD
        has("forward fold") -> Moves.FORWARD_FOLD
        // A twist is the standing one unless it says it's done lying down ("Standing twist" used to show the
        // lying-down twist, which also has no trainer video).
        has("open book") -> Moves.SUPINE_TWIST
        has("twist") -> if (has("supine", "lying", "reclined", "on your back", "floor")) Moves.SUPINE_TWIST else Moves.TORSO_TWIST
        has("butterfly") -> Moves.RECLINED_BUTTERFLY
        has("legs up") -> Moves.LEGS_UP_WALL
        has("knees-to-chest", "knees to chest") -> Moves.KNEES_TO_CHEST
        has("figure-4", "figure 4") -> Moves.FIGURE_FOUR
        has("breath", "breathing", "rest") -> Moves.BELLY_BREATH
        has("quad stretch") -> Moves.QUAD_STRETCH
        has("chest opener") -> Moves.CHEST_OPENER
        has("hamstring") -> Moves.HAMSTRING_SWEEP
        has("ankle") -> Moves.ANKLE_CIRCLES
        has("single-leg stand") -> Moves.SINGLE_LEG_STAND
        has("heel-to-toe") -> Moves.HEEL_TO_TOE
        has("tandem") -> Moves.TANDEM_STANCE
        has("side leg raise") -> Moves.SIDE_LEG_RAISE
        has("clock reach") -> Moves.CLOCK_REACH
        has("arm circle") -> Moves.ARM_CIRCLES
        has("hip circle") -> Moves.HIP_CIRCLES
        has("neck") -> Moves.NECK_ROLLS
        has("shoulder roll") -> Moves.SHOULDER_ROLLS
        has("march") -> Moves.MARCH
        has("fast effort", "run") -> Moves.RUN
        has("brisk effort", "walk", "easy pace") -> Moves.WALK
        has("stretch") -> Moves.QUAD_STRETCH
        else -> Moves.MARCH
    }
}

/** A figure that looks like the person using the app (or a varied cast when [variant] differs). */
fun figureStyleFor(gender: UserGender, lifeStage: LifeStage, variant: Int = 0): FigureStyle {
    val v = ((variant % 3) + 3) % 3
    return when {
        gender == UserGender.MALE -> listOf(FigureStyle.MAN_A, FigureStyle.MAN_B, FigureStyle.MAN_C)[v]
        gender == UserGender.FEMALE && lifeStage == LifeStage.POSTMENOPAUSE ->
            listOf(FigureStyle.MATURE_WOMAN, FigureStyle.MATURE_WOMAN_B, FigureStyle.MATURE_WOMAN)[v]
        else -> listOf(FigureStyle.WOMAN_A, FigureStyle.WOMAN_B, FigureStyle.WOMAN_C)[v]
    }
}

/** The trainer-photo move for a drawn move, where one exists (photos are made per move for two trainers). */
private val PHOTO_KEYS: Map<FigureMotion, String> by lazy {
    mapOf(
        Moves.MARCH to "MARCH", Moves.WALK to "WALK", Moves.RUN to "RUN", Moves.SQUAT to "SQUAT", Moves.SQUAT_JUMP to "SQUAT_JUMP",
        Moves.REVERSE_LUNGE to "LUNGE_LEFT", Moves.GLUTE_BRIDGE to "GLUTE_BRIDGE", Moves.BRIDGE_MARCH to "GLUTE_BRIDGE",
        Moves.CALF_RAISE to "CALF_RAISE", Moves.STEP_UP to "STEP_UP", Moves.SKATER to "SKATER", Moves.PUSH_UP to "PUSH_UP",
        Moves.MOUNTAIN_CLIMBER to "MOUNTAIN_CLIMBER", Moves.PLANK to "PLANK", Moves.SIDE_PLANK to "SIDE_PLANK_LEFT",
        Moves.BIRD_DOG to "BIRD_DOG", Moves.DEAD_BUG to "DEAD_BUG", Moves.STAND to "STAND",
        // Coach routines (warm-ups, gentle, Pilates, stretch, balance, breathing rests): one clip per move.
        Moves.ARM_CIRCLES to "ARM_CIRCLES", Moves.HIP_CIRCLES to "HIP_CIRCLES", Moves.TORSO_TWIST to "TORSO_TWIST", Moves.ROW to "ROW",
        Moves.SIT_TO_STAND to "SIT_TO_STAND", Moves.SUPPORTED_SQUAT to "SUPPORTED_SQUAT", Moves.INCLINE_PUSH_UP to "INCLINE_PUSH_UP", Moves.SHOULDER_TAPS to "SHOULDER_TAPS",
        Moves.LOW_LUNGE to "LOW_LUNGE", Moves.WORLDS_GREATEST to "WORLDS_GREATEST", Moves.FARMER_CARRY to "FARMER_CARRY", Moves.HUNDRED to "HUNDRED",
        Moves.SINGLE_LEG_STRETCH to "SINGLE_LEG_STRETCH", Moves.SIDE_LYING_LEG_LIFT to "SIDE_LYING_LEG_LIFT", Moves.SWIMMING to "SWIMMING", Moves.CAT_COW to "CAT_COW",
        Moves.CHILDS_POSE to "CHILDS_POSE", Moves.PUPPY_POSE to "PUPPY_POSE", Moves.SEATED_FOLD to "SEATED_FOLD", Moves.FORWARD_FOLD to "FORWARD_FOLD",
        Moves.SUPINE_TWIST to "SUPINE_TWIST", Moves.RECLINED_BUTTERFLY to "RECLINED_BUTTERFLY", Moves.LEGS_UP_WALL to "LEGS_UP_WALL", Moves.KNEES_TO_CHEST to "KNEES_TO_CHEST",
        Moves.FIGURE_FOUR to "FIGURE_FOUR", Moves.QUAD_STRETCH to "QUAD_STRETCH", Moves.CHEST_OPENER to "CHEST_OPENER", Moves.HAMSTRING_SWEEP to "HAMSTRING_SWEEP",
        Moves.ANKLE_CIRCLES to "ANKLE_CIRCLES", Moves.SINGLE_LEG_STAND to "SINGLE_LEG_STAND", Moves.HEEL_TO_TOE to "HEEL_TO_TOE", Moves.TANDEM_STANCE to "TANDEM_STANCE",
        Moves.SIDE_LEG_RAISE to "SIDE_LEG_RAISE", Moves.CLOCK_REACH to "CLOCK_REACH", Moves.NECK_ROLLS to "NECK_ROLLS", Moves.SHOULDER_ROLLS to "SHOULDER_ROLLS",
        Moves.BELLY_BREATH to "BELLY_BREATH",
    )
}

fun photoKeyFor(motion: FigureMotion): String? = PHOTO_KEYS[motion]

/**
 * Moves with no recorded trainer video on the server yet (checked Nov 18, 2026). Rule: an exercise with no video is
 * not offered, so no workout may use one of these; TrainerVideoRuleTest fails the build if one does. Take a move off
 * this list once its clip is uploaded for both trainers.
 */
val UNRECORDED_MOVES: Set<String> = setOf(
    "ANKLE_CIRCLES", "CAT_COW", "CHEST_OPENER", "CLOCK_REACH", "FIGURE_FOUR", "HAMSTRING_SWEEP", "HEEL_TO_TOE", "KNEES_TO_CHEST",
    "LEGS_UP_WALL", "PUPPY_POSE", "QUAD_STRETCH", "RECLINED_BUTTERFLY", "SEATED_FOLD", "SHOULDER_ROLLS", "SIDE_LEG_RAISE",
    "SINGLE_LEG_STAND", "SUPINE_TWIST", "TANDEM_STANCE",
)

/** The trainer video key for a workout step, or null when that move has no recorded video. */
fun recordedVideoKey(stepName: String, isRest: Boolean = false): String? =
    (if (isRest) "BELLY_BREATH" else photoKeyFor(motionForStep(stepName, false)))?.takeIf { it !in UNRECORDED_MOVES }

/** The drawn move for a trainer-photo key ("SQUAT", "LUNGE_LEFT"…), so a program step can show a moving figure too. */
fun motionForPhotoKey(key: String): FigureMotion? = PHOTO_KEYS.entries.firstOrNull { it.value == key }?.key
    ?: PHOTO_KEYS.entries.firstOrNull { it.value.substringBefore('_') == key.substringBefore('_') }?.key
