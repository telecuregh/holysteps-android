package com.holysteps.app.vision

import android.graphics.PointF
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.holysteps.app.data.FormCoachMode
import com.holysteps.app.data.FormExercise
import kotlin.math.abs
import kotlin.math.atan2

/**
 * One update emitted after every analyzed frame. The UI renders this directly — no frame, image, or video is ever
 * kept past this object. With coach-paced reps (the only mode the app offers) [reps] and [goodFormReps] stay 0: the
 * frame only says where the body is ([personDetected], [keyAngleDegrees], [thighRatio]) and the coach does the counting.
 */
data class FormCoachFrame(
    val reps: Int,
    val goodFormReps: Int,
    val formNote: String,
    val personDetected: Boolean,
    val keyAngleDegrees: Int = 0,
    /** Squats and lunges: hip-to-knee height over shoulder-to-hip length (SquatDepth.ratio), when surely seen. */
    val thighRatio: Float? = null
)

/**
 * Reads the body's position for [exercise] from the camera, entirely on-device.
 * Every camera frame is analyzed locally through ML Kit Pose Detection and then
 * discarded immediately — nothing is saved, recorded, or sent anywhere.
 *
 * Coach-paced reps (data/CoachPacedReps.kt, patent design-around P1): each frame only reports whether the whole body
 * is in the picture and the key joint angle (plus the thigh ratio for squats and lunges). It never decides when a rep
 * starts or ends and never counts; the coach calls the reps and checks these readings at each "Hold.".
 *
 * The automatic counting below (the angle state machine in [countAutomatically]) is kept but unreachable while
 * [FormCoachMode.AUTO_COUNT_ENABLED] is false: PENDING ATTORNEY REVIEW (Kaia/Sword US 11,282,298 and 11,328,534).
 *
 * Depth is tracked with the classic three-point joint angle (hip-knee-ankle for
 * squats, shoulder-elbow-wrist for push-ups), using the same angle formula as
 * Google's own ML Kit pose-classification sample: the angle at the middle point
 * between rays to the two outer points, normalized to 0-180°.
 *
 * A rep is counted on the down→up transition. "Good form" additionally requires
 * the deepest angle reached during that rep to be at or beyond [RepThresholds.goodDepth] —
 * so a shallow rep still counts toward the total but isn't counted as clean.
 */
class FormCoachAnalyzer(
    private val exercise: FormExercise,
    private val onFrame: (FormCoachFrame) -> Unit,
    private val onError: (Exception) -> Unit = {}
) : ImageAnalysis.Analyzer {

    private val detector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
    )

    private data class RepThresholds(val downAngle: Int, val upAngle: Int, val goodDepth: Int)

    private val thresholds = when (exercise) {
        // Knee angle: ~180° standing straight, smaller = deeper squat.
        FormExercise.SQUAT -> RepThresholds(downAngle = 140, upAngle = 160, goodDepth = 110)
        // Elbow angle: ~180° arms extended, smaller = lower chest.
        FormExercise.PUSHUP -> RepThresholds(downAngle = 120, upAngle = 155, goodDepth = 95)
        // Front-knee angle: ~180° standing straight, smaller = deeper lunge.
        FormExercise.LUNGE -> RepThresholds(downAngle = 135, upAngle = 160, goodDepth = 100)
        // Elbow angle: ~160° arm hanging extended, smaller = higher curl. Same
        // decreasing-then-increasing shape as a squat/push-up, just inverted in
        // space, so it drops straight into the same state machine.
        FormExercise.BICEP_CURL -> RepThresholds(downAngle = 70, upAngle = 150, goodDepth = 50)
        // Hip angle: ~170° lying flat, smaller = higher crunch toward the knees.
        FormExercise.SIT_UP -> RepThresholds(downAngle = 130, upAngle = 160, goodDepth = 95)
    }

    private enum class RepPhase { STANDING, DESCENDING }
    private var phase = RepPhase.STANDING
    /** The last few angles: the rep counter goes by their median, so one jittery frame can't count or miss a rep. */
    private val recent = ArrayDeque<Int>()
    /** Frames in a row with no body found: a short gap (a blurred frame) keeps the count going instead of resetting the note. */
    private var missed = 0
    /** When the current rep started going down: a "rep" faster than this is a wobble, not a rep. */
    private var downSinceMs = 0L
    /** Reps count only after the person has been seen standing tall (arms out, lying flat): an empty room, a chair or a
     *  person sitting still can look like the bottom of a squat, and used to be "coached" and counted. */
    private var armed = false
    /** Squats and lunges: where the hips are when standing, and the lowest they went this rep (image y grows downward). */
    /** Squats and lunges: hip-to-knee height over shoulder-to-hip length, standing and at the lowest point this rep.
     *  A ratio inside one picture, so stepping closer to or away from the phone can't fake a squat. */
    private var standingThigh = Float.NaN
    private var lowestThigh = Float.NaN
    private var frameW = 0
    private var frameH = 0
    private val legExercise get() = exercise == FormExercise.SQUAT || exercise == FormExercise.LUNGE
    private var reps = 0
    private var goodFormReps = 0
    private var deepestAngleThisRep = 180

    @ExperimentalGetImage
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val rotation = imageProxy.imageInfo.rotationDegrees
        val image = InputImage.fromMediaImage(mediaImage, rotation)
        if (rotation % 180 == 0) { frameW = image.width; frameH = image.height } else { frameW = image.height; frameH = image.width }
        detector.process(image)
            .addOnSuccessListener { pose -> handlePose(pose) }
            .addOnFailureListener { e -> onError(e) }
            .addOnCompleteListener { imageProxy.close() }
    }

    private fun handlePose(pose: Pose) {
        if (FormCoachMode.AUTO_COUNT_ENABLED) countAutomatically(pose) else readPosition(pose)
    }

    /**
     * Coach-paced reps: where the body is right now, and nothing else. The angle is the median of the last few frames
     * so one jittery frame doesn't misread the position. No rep is started, ended or counted here.
     */
    private fun readPosition(pose: Pose) {
        val raw = jointAngleFor(pose)
        if (raw == null) {
            missed++
            if (missed >= LOST_FRAMES) {
                recent.clear()
                onFrame(FormCoachFrame(0, 0, "Step back so your full body is in frame", personDetected = false))
            }
            return
        }
        missed = 0
        recent.addLast(raw)
        while (recent.size > SMOOTH_FRAMES) recent.removeFirst()
        val angle = recent.sorted()[recent.size / 2]
        val stepBack = if (legExercise) "Step back so your whole body, feet included, is in frame" else "Step back so your full body is in frame"
        if (!wholeBodyInView(pose)) { onFrame(FormCoachFrame(0, 0, stepBack, personDetected = false)); return }
        val thigh = if (legExercise) thighRatio(pose) else null
        if (legExercise && thigh == null) { onFrame(FormCoachFrame(0, 0, stepBack, personDetected = false)); return }
        onFrame(FormCoachFrame(0, 0, "", personDetected = true, keyAngleDegrees = angle, thighRatio = thigh))
    }

    /**
     * Automatic camera rep counting. NOT REACHABLE: [FormCoachMode.AUTO_COUNT_ENABLED] is false, pending attorney
     * review (Kaia/Sword US 11,282,298 and 11,328,534). Kept unchanged so the feature isn't lost.
     */
    private fun countAutomatically(pose: Pose) {
        val raw = jointAngleFor(pose)
        if (raw == null) {
            missed++
            if (missed >= LOST_FRAMES) {
                recent.clear()
                armed = false
                onFrame(FormCoachFrame(reps, goodFormReps, "Step back so your full body is in frame", personDetected = false))
            }
            return
        }
        missed = 0
        recent.addLast(raw)
        while (recent.size > SMOOTH_FRAMES) recent.removeFirst()
        val angle = recent.sorted()[recent.size / 2]
        if (!wholeBodyInView(pose)) {
            onFrame(FormCoachFrame(reps, goodFormReps,
                if (legExercise) "Step back so your whole body, feet included, is in frame" else "Step back so your full body is in frame",
                personDetected = false))
            return
        }
        val hipNow = if (legExercise) thighRatio(pose) else null
        if (legExercise && hipNow == null) {
            onFrame(FormCoachFrame(reps, goodFormReps, "Step back so your whole body, feet included, is in frame", personDetected = false))
            return
        }
        if (!armed) {
            if (recent.size >= SMOOTH_FRAMES && angle >= thresholds.upAngle) {
                armed = true
                hipNow?.let { standingThigh = it }
            }
            else {
                onFrame(FormCoachFrame(reps, goodFormReps, startNote(), personDetected = true, keyAngleDegrees = angle))
                return
            }
        }

        if (angle < deepestAngleThisRep) deepestAngleThisRep = angle
        hipNow?.let { ratio ->
            if (phase == RepPhase.STANDING && angle >= thresholds.upAngle) {
                standingThigh = if (standingThigh.isNaN()) ratio else standingThigh * 0.8f + ratio * 0.2f
            }
            if (phase == RepPhase.DESCENDING && (lowestThigh.isNaN() || ratio < lowestThigh)) lowestThigh = ratio
        }

        val note: String
        when (phase) {
            RepPhase.STANDING -> {
                if (angle <= thresholds.downAngle) {
                    phase = RepPhase.DESCENDING
                    deepestAngleThisRep = angle
                    downSinceMs = android.os.SystemClock.elapsedRealtime()
                    lowestThigh = hipNow ?: Float.NaN
                }
                note = when (exercise) {
                    FormExercise.SQUAT -> "Bend your knees — lower into the squat"
                    FormExercise.PUSHUP -> "Lower your chest toward the floor"
                    FormExercise.LUNGE -> "Step forward and bend your front knee"
                    FormExercise.BICEP_CURL -> "Curl up — squeeze at the top"
                    FormExercise.SIT_UP -> "Curl up toward your knees"
                }
            }
            RepPhase.DESCENDING -> {
                if (angle >= thresholds.upAngle && android.os.SystemClock.elapsedRealtime() - downSinceMs < MIN_REP_MS) {
                    // Back up too fast to be a rep: a wobble or a misread frame. Start over without counting.
                    phase = RepPhase.STANDING
                    deepestAngleThisRep = 180
                    note = "Slow and controlled: all the way down, then up"
                } else if (angle >= thresholds.upAngle && legExercise && !hipsReallyDropped()) {
                    // The knee angle moved but the hips didn't: a misread, a fidget or a shuffle, not a squat or lunge.
                    phase = RepPhase.STANDING
                    deepestAngleThisRep = 180
                    lowestThigh = Float.NaN
                    note = if (exercise == FormExercise.SQUAT) "Bend your knees — lower into the squat" else "Step forward and bend your front knee"
                } else if (angle >= thresholds.upAngle) {
                    lowestThigh = Float.NaN
                    reps += 1
                    val cleanRep = deepestAngleThisRep <= thresholds.goodDepth
                    if (cleanRep) goodFormReps += 1
                    val depthWord = if (exercise == FormExercise.BICEP_CURL) "squeeze" else "depth"
                    note = if (cleanRep) "Rep $reps — nice $depthWord!" else "Rep $reps — try going a little further next time"
                    phase = RepPhase.STANDING
                    deepestAngleThisRep = 180
                } else {
                    note = when (exercise) {
                        FormExercise.SQUAT -> "Hold it, then drive back up"
                        FormExercise.PUSHUP -> "Push back up"
                        FormExercise.LUNGE -> "Hold it, then step back up"
                        FormExercise.BICEP_CURL -> "Lower back down with control"
                        FormExercise.SIT_UP -> "Lower back down with control"
                    }
                }
            }
        }

        onFrame(FormCoachFrame(reps, goodFormReps, note, personDetected = true, keyAngleDegrees = angle))
    }

    /** Hip-to-knee height over shoulder-to-hip length (smallest of the surely seen legs), or null when not surely seen. */
    private fun thighRatio(pose: Pose): Float? {
        fun y(type: Int) = pose.getPoseLandmark(type)?.takeIf { it.inFrameLikelihood >= BODY_CONFIDENCE }?.position?.y
        val sh = listOfNotNull(y(PoseLandmark.LEFT_SHOULDER), y(PoseLandmark.RIGHT_SHOULDER)).takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: return null
        val sides = listOf(PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE, PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE)
            .mapNotNull { (h, k) -> val hy = y(h); val ky = y(k); if (hy == null || ky == null) null else SquatDepth.ratio(sh, hy, ky) }
        return sides.minOrNull()
    }

    /** The feet are really inside the picture, not guessed past its bottom edge. */
    private fun feetInPicture(pose: Pose): Boolean {
        if (frameH <= 0) return true
        return listOf(PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE).any { t ->
            pose.getPoseLandmark(t)?.takeIf { it.inFrameLikelihood >= BODY_CONFIDENCE }?.position
                ?.let { it.y in 0f..(frameH * 0.97f) && it.x in 0f..frameW.toFloat() } == true
        }
    }

    private fun startNote(): String = when (exercise) {
        FormExercise.SQUAT, FormExercise.LUNGE -> "Stand up tall to start"
        FormExercise.PUSHUP -> "Start at the top, arms straight"
        FormExercise.BICEP_CURL -> "Let your arm hang straight to start"
        FormExercise.SIT_UP -> "Lie back flat to start"
    }

    /** The points the exercise needs are all surely in the picture: a real person, not a shape the model half-guesses. */
    private fun wholeBodyInView(pose: Pose): Boolean {
        val needed = when (exercise) {
            // Ankles too: with the feet out of the picture the model guesses where they are, and the knee angle jumps
            // about by itself while the person stands still.
            FormExercise.SQUAT, FormExercise.LUNGE -> listOf(PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER,
                PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP, PoseLandmark.LEFT_KNEE, PoseLandmark.RIGHT_KNEE,
                PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE)
            FormExercise.PUSHUP, FormExercise.SIT_UP -> listOf(PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER,
                PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP)
            FormExercise.BICEP_CURL -> listOf(PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER, PoseLandmark.NOSE)
        }
        // Standing sideways one side of each pair can be hidden: at least one of each pair must be surely seen.
        val seen = needed.chunked(2).all { pair -> pair.any { (pose.getPoseLandmark(it)?.inFrameLikelihood ?: 0f) >= BODY_CONFIDENCE } }
        return seen && (!legExercise || feetInPicture(pose))
    }

    /**
     * The side of the body the camera sees best. Standing sideways, the far leg or arm is hidden behind the near one,
     * and ML Kit still guesses where it is; always reading the left side first used the guessed one about half the
     * time, which made the angle jump around and reps go uncounted. Now the side whose three points are most surely
     * in view wins.
     */
    private fun jointAngleFor(pose: Pose): Int? {
        val (l, r) = when (exercise) {
            FormExercise.SQUAT, FormExercise.LUNGE ->
                Triple(PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_ANKLE) to
                    Triple(PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE, PoseLandmark.RIGHT_ANKLE)
            FormExercise.PUSHUP, FormExercise.BICEP_CURL ->
                Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST) to
                    Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST)
            FormExercise.SIT_UP ->
                Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE) to
                    Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE)
        }
        fun sure(t: Triple<Int, Int, Int>) = listOf(t.first, t.second, t.third)
            .minOf { pose.getPoseLandmark(it)?.inFrameLikelihood ?: 0f }
        val best = if (sure(l) >= sure(r)) l else r
        return jointAngle(pose, best.first, best.second, best.third)
    }

    /** Angle at [midType] between rays to [firstType] and [lastType], 0-180°. Null if any landmark is missing/low-confidence. */
    private fun jointAngle(pose: Pose, firstType: Int, midType: Int, lastType: Int): Int? {
        val first = pose.getPoseLandmark(firstType)?.takeIf { it.inFrameLikelihood > MIN_LANDMARK_CONFIDENCE }?.position
        val mid   = pose.getPoseLandmark(midType)?.takeIf { it.inFrameLikelihood > MIN_LANDMARK_CONFIDENCE }?.position
        val last  = pose.getPoseLandmark(lastType)?.takeIf { it.inFrameLikelihood > MIN_LANDMARK_CONFIDENCE }?.position
        if (first == null || mid == null || last == null) return null
        return angleAtMidpoint(first, mid, last).toInt()
    }

    /** A real squat or lunge folds the thigh: the hips come down toward the knees. Standing still, or stepping closer, can't fake that. */
    private fun hipsReallyDropped(): Boolean = SquatDepth.folded(standingThigh, lowestThigh)

    fun reset() {
        phase = RepPhase.STANDING
        armed = false
        standingThigh = Float.NaN
        lowestThigh = Float.NaN
        recent.clear()
        missed = 0
        reps = 0
        goodFormReps = 0
        deepestAngleThisRep = 180
    }

    fun close() = detector.close()

    companion object {
        private const val MIN_LANDMARK_CONFIDENCE = 0.7f
        /** How sure the model must be that a body part is in the picture before the coach believes someone is there. */
        private const val BODY_CONFIDENCE = 0.85f
        /** Frames the angle is smoothed over (about a sixth of a second). */
        private const val SMOOTH_FRAMES = 5
        /** Frames without a body before saying "step back" (about half a second). */
        private const val LOST_FRAMES = 15
        /** The shortest real rep, down and back up. */
        private const val MIN_REP_MS = 600L

        /**
         * Same formula as Google's own ML Kit pose-classification sample: the angle
         * at [mid] between rays mid→[last] and mid→[first], normalized to 0-180°.
         */
        private fun angleAtMidpoint(first: PointF, mid: PointF, last: PointF): Double {
            var result = Math.toDegrees(
                (atan2((last.y - mid.y).toDouble(), (last.x - mid.x).toDouble())
                    - atan2((first.y - mid.y).toDouble(), (first.x - mid.x).toDouble()))
            )
            result = abs(result)
            if (result > 180) result = 360.0 - result
            return result
        }
    }
}

/** Pure squat-depth math, kept apart so it can be unit tested. */
object SquatDepth {
    /** The thigh's height in the picture must shrink to this share of its standing height. */
    const val FOLD = 0.6f

    /** Hip-to-knee height over shoulder-to-hip length, or null when the body reads upside down or squashed. */
    fun ratio(shoulderY: Float, hipY: Float, kneeY: Float): Float? {
        val torso = hipY - shoulderY
        if (torso <= 0f) return null
        return ((kneeY - hipY) / torso).coerceAtLeast(0f)
    }

    fun folded(standing: Float, lowest: Float): Boolean =
        !standing.isNaN() && !lowest.isNaN() && standing > 0.3f && lowest <= standing * FOLD
}
