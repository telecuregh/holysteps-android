package com.holysteps.app.ui.art

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import com.holysteps.app.ui.theme.reduceMotion
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// ═══════════════════════════════════════════════════════════════════════════════
// Human figures — illustrated people drawn from a skeleton.
//
// A pose is a handful of joint angles; the renderer turns it into a person with
// proportioned, tapered limbs, clothing, hair and skin tone, and animates
// smoothly between two poses (a squat going down and up, a march, a breath).
// The same engine draws exercise demonstrations in the workout player and the
// silhouettes that live inside the Sanctuary and coach scenes.
//
// Angles are in degrees: 0 = straight down, 90 = forward (the way the figure
// faces), 180 = straight up, -90 = backward. In FRONT view, "near" limbs are on
// the figure's left of the screen's right side and angles open outward.
// ═══════════════════════════════════════════════════════════════════════════════

enum class FigureView { SIDE, FRONT }

enum class Joint { HEAD, NECK, CHEST, PELVIS, N_SHOULDER, N_ELBOW, N_WRIST, F_SHOULDER, F_ELBOW, F_WRIST,
    N_HIP, N_KNEE, N_ANKLE, N_TOE, F_HIP, F_KNEE, F_ANKLE, F_TOE }

data class Pose(
    val torso: Float = 180f,     // spine direction, pelvis → chest
    val neck: Float = 0f,        // + bows the head forward
    val nThigh: Float = 0f, val nShin: Float = 0f, val nFoot: Float = 90f,
    val fThigh: Float = 0f, val fShin: Float = 0f, val fFoot: Float = 90f,
    val nUpper: Float = 6f, val nFore: Float = 10f,
    val fUpper: Float = -6f, val fFore: Float = 2f,
    val lift: Float = 0f         // raises the whole figure (jumps, calf raises)
)

enum class Prop { MAT, CHAIR, STEP, COUNTER, WALL, WEIGHTS, BOOK }

/** One animated demonstration: two keyframes, the joint that stays planted, and props. */
data class FigureMotion(
    val a: Pose,
    val b: Pose = a,
    val view: FigureView = FigureView.SIDE,
    val anchor: Joint = Joint.N_ANKLE,
    val props: Set<Prop> = emptySet(),
    val periodMs: Int = 1800
)

enum class HairStyle { PONYTAIL, BUN, BOB, SHORT }

data class FigureStyle(
    val skin: Color,
    val hair: Color,
    val hairStyle: HairStyle,
    val top: Color,
    val bottom: Color,
    val shoes: Color = Color(0xFFF8FAFC),
    val silhouette: Color? = null      // non-null → draw the whole figure in one color
) {
    companion object {
        val WOMAN_A = FigureStyle(Color(0xFFC68642), Color(0xFF2B1A12), HairStyle.PONYTAIL, Color(0xFF8B5CF6), Color(0xFF1F2937))
        val WOMAN_B = FigureStyle(Color(0xFF8D5524), Color(0xFF15100E), HairStyle.BUN, Color(0xFFEC4899), Color(0xFF312E81))
        val WOMAN_C = FigureStyle(Color(0xFFF1C27D), Color(0xFF7A4B26), HairStyle.PONYTAIL, Color(0xFF10B981), Color(0xFF1E293B))
        val MATURE_WOMAN = FigureStyle(Color(0xFFE0AC69), Color(0xFFD9DDE3), HairStyle.BOB, Color(0xFF14B8A6), Color(0xFF334155))
        val MATURE_WOMAN_B = FigureStyle(Color(0xFF8D5524), Color(0xFFBFC5CE), HairStyle.SHORT, Color(0xFFA855F7), Color(0xFF1F2937))
        val MAN_A = FigureStyle(Color(0xFF8D5524), Color(0xFF0F0F12), HairStyle.SHORT, Color(0xFF3B82F6), Color(0xFF1F2937))
        val MAN_B = FigureStyle(Color(0xFFF1C27D), Color(0xFF4B3621), HairStyle.SHORT, Color(0xFFF59E0B), Color(0xFF111827))
        val MAN_C = FigureStyle(Color(0xFFC68642), Color(0xFF1B1B1B), HairStyle.SHORT, Color(0xFF22C55E), Color(0xFF0F172A))

        fun silhouette(color: Color, hairStyle: HairStyle) =
            FigureStyle(color, color, hairStyle, color, color, color, silhouette = color)
    }
}

// ── Skeleton ──────────────────────────────────────────────────────────────────

private const val TORSO = 0.27f
private const val NECK = 0.045f
private const val HEAD_R = 0.062f
private const val UPPER_ARM = 0.135f
private const val FORE_ARM = 0.125f
private const val THIGH = 0.235f
private const val SHIN = 0.235f
private const val FOOT = 0.068f

private fun dir(deg: Float): Offset {
    val r = (deg * PI / 180.0)
    return Offset(sin(r).toFloat(), cos(r).toFloat())
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerp(a: Pose, b: Pose, t: Float) = Pose(
    lerp(a.torso, b.torso, t), lerp(a.neck, b.neck, t),
    lerp(a.nThigh, b.nThigh, t), lerp(a.nShin, b.nShin, t), lerp(a.nFoot, b.nFoot, t),
    lerp(a.fThigh, b.fThigh, t), lerp(a.fShin, b.fShin, t), lerp(a.fFoot, b.fFoot, t),
    lerp(a.nUpper, b.nUpper, t), lerp(a.nFore, b.nFore, t), lerp(a.fUpper, b.fUpper, t), lerp(a.fFore, b.fFore, t),
    lerp(a.lift, b.lift, t)
)

internal fun layout(p: Pose, view: FigureView): Map<Joint, Offset> {
    val m = HashMap<Joint, Offset>(20)
    val pelvis = Offset(0f, 0f)
    val spine = dir(p.torso)
    val chest = pelvis + spine * TORSO
    val headDir = dir(p.torso - p.neck)
    val neck = chest + headDir * NECK
    val head = neck + headDir * (HEAD_R * 1.05f)
    m[Joint.PELVIS] = pelvis; m[Joint.CHEST] = chest; m[Joint.NECK] = neck; m[Joint.HEAD] = head

    // Perpendicular to the spine (screen-right when upright), for front-view shoulder/hip width.
    val perp = Offset(-spine.y, spine.x).let { if (it.x < 0) Offset(-it.x, -it.y) else it }
    fun limbDir(deg: Float, near: Boolean): Offset {
        val d = dir(deg)
        return if (view == FigureView.FRONT && !near) Offset(-d.x, d.y) else d
    }
    val nShoulder = if (view == FigureView.FRONT) chest + perp * 0.085f else chest + Offset(0.004f, 0f)
    val fShoulder = if (view == FigureView.FRONT) chest - perp * 0.085f else chest - Offset(0.010f, 0f)
    val nHip = if (view == FigureView.FRONT) pelvis + perp * 0.052f else pelvis + Offset(0.006f, 0f)
    val fHip = if (view == FigureView.FRONT) pelvis - perp * 0.052f else pelvis - Offset(0.010f, 0f)

    val nElbow = nShoulder + limbDir(p.nUpper, true) * UPPER_ARM
    val nWrist = nElbow + limbDir(p.nFore, true) * FORE_ARM
    val fElbow = fShoulder + limbDir(p.fUpper, false) * UPPER_ARM
    val fWrist = fElbow + limbDir(p.fFore, false) * FORE_ARM
    val nKnee = nHip + limbDir(p.nThigh, true) * THIGH
    val nAnkle = nKnee + limbDir(p.nShin, true) * SHIN
    val nToe = nAnkle + limbDir(if (view == FigureView.FRONT) 0f else p.nFoot, true) * FOOT
    val fKnee = fHip + limbDir(p.fThigh, false) * THIGH
    val fAnkle = fKnee + limbDir(p.fShin, false) * SHIN
    val fToe = fAnkle + limbDir(if (view == FigureView.FRONT) 0f else p.fFoot, false) * FOOT

    m[Joint.N_SHOULDER] = nShoulder; m[Joint.F_SHOULDER] = fShoulder
    m[Joint.N_ELBOW] = nElbow; m[Joint.N_WRIST] = nWrist; m[Joint.F_ELBOW] = fElbow; m[Joint.F_WRIST] = fWrist
    m[Joint.N_HIP] = nHip; m[Joint.F_HIP] = fHip
    m[Joint.N_KNEE] = nKnee; m[Joint.N_ANKLE] = nAnkle; m[Joint.N_TOE] = nToe
    m[Joint.F_KNEE] = fKnee; m[Joint.F_ANKLE] = fAnkle; m[Joint.F_TOE] = fToe
    return m
}

private data class Bounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
    val w get() = maxX - minX
    val h get() = maxY - minY
    fun union(o: Bounds) = Bounds(min(minX, o.minX), min(minY, o.minY), max(maxX, o.maxX), max(maxY, o.maxY))
}

private fun boundsOf(m: Map<Joint, Offset>): Bounds {
    var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
    m.forEach { (j, o) ->
        val r = when (j) { Joint.HEAD -> HEAD_R * 1.35f; Joint.PELVIS, Joint.CHEST -> 0.08f; else -> 0.035f }
        minX = min(minX, o.x - r); maxX = max(maxX, o.x + r)
        minY = min(minY, o.y - r); maxY = max(maxY, o.y + r)
    }
    return Bounds(minX, minY, maxX, maxY)
}

/** Lowest body point (feet, knees, hands, hips, back) — what touches the floor. */
private fun floorY(m: Map<Joint, Offset>): Float {
    var y = -Float.MAX_VALUE
    m.forEach { (j, o) ->
        val r = when (j) {
            Joint.N_TOE, Joint.F_TOE, Joint.N_ANKLE, Joint.F_ANKLE -> 0.024f
            Joint.PELVIS -> 0.07f
            Joint.CHEST -> 0.075f
            Joint.HEAD -> HEAD_R
            Joint.N_KNEE, Joint.F_KNEE -> 0.036f
            Joint.N_WRIST, Joint.F_WRIST -> 0.022f
            Joint.N_ELBOW, Joint.F_ELBOW -> 0.026f
            else -> 0f
        }
        y = max(y, o.y + r)
    }
    return y
}

// ── Composable ──────────────────────────────────────────────────────────────────

@Composable
fun HumanFigure(
    motion: FigureMotion,
    style: FigureStyle,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    phase: Float = 0f,
    showFloor: Boolean = true
) {
    // The exercise is shown once (start -> end -> start) and then rests; it never loops.
    // With "Remove animations" on, the figure stays still.
    val still = reduceMotion()
    val t: Float = if (animate && !still && motion.a != motion.b) {
        val anim = androidx.compose.runtime.remember(motion) { androidx.compose.animation.core.Animatable(phase) }
        androidx.compose.runtime.LaunchedEffect(motion) {
            anim.animateTo(1f, tween(motion.periodMs, easing = FastOutSlowInEasing))
            anim.animateTo(0f, tween(motion.periodMs, easing = FastOutSlowInEasing))
        }
        anim.value
    } else phase

    val geometry = remember(motion) { FigureGeometry.of(motion) }
    Canvas(modifier) { drawFigure(geometry, motion, style, t, showFloor) }
}

/** Precomputed framing for a motion: scale-free layout of both keyframes aligned on the anchor. */
private class FigureGeometry(val union: Bounds, val floor: Float, val anchorA: Offset) {
    companion object {
        fun of(m: FigureMotion): FigureGeometry {
            val la = layout(m.a, m.view)
            val lb = layout(m.b, m.view)
            val anchorA = la.getValue(m.anchor)
            val shiftB = anchorA - lb.getValue(m.anchor) - Offset(0f, m.b.lift - m.a.lift)
            val lbAligned = lb.mapValues { it.value + shiftB }
            val la2 = la.mapValues { it.value - Offset(0f, m.a.lift) }
            var union = boundsOf(la2).union(boundsOf(lbAligned))
            val w = la2.getValue(Joint.N_WRIST)
            val p0 = la2.getValue(Joint.PELVIS)
            if (Prop.COUNTER in m.props) union = union.union(Bounds(w.x, w.y, w.x + 0.30f, w.y + 0.05f))
            if (Prop.WALL in m.props) union = union.union(Bounds(union.maxX, union.minY, union.maxX + 0.07f, union.maxY))
            if (Prop.CHAIR in m.props) union = union.union(Bounds(p0.x - 0.14f, p0.y - 0.26f, p0.x + 0.09f, p0.y + 0.06f))
            val floor = max(floorY(la), floorY(lb.mapValues { it.value + anchorA - lb.getValue(m.anchor) }))
            return FigureGeometry(union, floor, anchorA)
        }
    }
}

/** Draws [motion] at progress [t] (0..1) fitted into the current canvas. Shared with scene art. */
internal fun DrawScope.drawFigure(
    geometry: Any,
    motion: FigureMotion,
    style: FigureStyle,
    t: Float,
    showFloor: Boolean,
    box: Pair<Offset, Size>? = null
) {
    val g = geometry as FigureGeometry
    val (origin, area) = box ?: (Offset.Zero to size)
    val bw = max(g.union.w, 0.42f)
    val bh = max(g.union.maxY.coerceAtLeast(g.floor) - g.union.minY, 0.5f)
    val scale = min(area.width / (bw * 1.12f), area.height / (bh * 1.10f))
    // Map unit coords → canvas: union centered horizontally, floor at the bottom of the box.
    val floorPx = origin.y + area.height * 0.965f
    val cx = origin.x + area.width / 2f
    val unionCx = (g.union.minX + g.union.maxX) / 2f
    fun toPx(o: Offset) = Offset(cx + (o.x - unionCx) * scale, floorPx - (g.floor - o.y) * scale)

    val pose = lerp(motion.a, motion.b, t)
    val raw = layout(pose, motion.view)
    val shift = g.anchorA - raw.getValue(motion.anchor) - Offset(0f, pose.lift)
    val j = raw.mapValues { toPx(it.value + shift) }
    val s = scale

    val sil = style.silhouette
    fun c(col: Color, darken: Float = 0f) = sil ?: if (darken == 0f) col else col.shade(darken)

    // Floor shadow and props behind the figure.
    if (showFloor && sil == null) {
        val feetX = listOf(j.getValue(Joint.N_ANKLE).x, j.getValue(Joint.F_ANKLE).x, j.getValue(Joint.PELVIS).x).average().toFloat()
        drawOval(Color.Black.copy(alpha = 0.16f), Offset(feetX - 0.22f * s, floorPx - 0.018f * s), Size(0.44f * s, 0.036f * s))
    }
    drawProps(motion, g, ::toPx, s, floorPx, sil)

    val front = motion.view == FigureView.FRONT
    val pelvis = j.getValue(Joint.PELVIS)
    val chest = j.getValue(Joint.CHEST)
    val spineV = chest - pelvis
    // Far side first (darker, behind).
    drawLeg(j, far = true, s, c(style.bottom, 0.22f), c(style.shoes, 0.18f), front)
    if (front) drawLeg(j, far = false, s, c(style.bottom), c(style.shoes), front)
    drawArm(j, far = true, s, c(style.top, 0.22f), c(style.skin, 0.18f))
    // Hips in pants, then the shirt over them with its hem covering the waist.
    if (front) {
        val across = Offset(-spineV.y, spineV.x).let { v -> val l = sqrt(v.x * v.x + v.y * v.y).coerceAtLeast(1e-3f); Offset(v.x / l, v.y / l) }
        limb(pelvis - across * (0.045f * s), pelvis + across * (0.045f * s), 0.058f * s, 0.058f * s, c(style.bottom))
        limb(pelvis + spineV * 0.22f, chest, 0.070f * s, 0.096f * s, c(style.top))
    } else {
        limb(pelvis, pelvis + spineV * 0.10f, 0.057f * s, 0.057f * s, c(style.bottom))
        limb(pelvis + spineV * 0.20f, chest, 0.060f * s, 0.071f * s, c(style.top))
    }
    limb(chest, j.getValue(Joint.NECK), 0.022f * s, 0.021f * s, c(style.skin))
    if (!front) drawLeg(j, far = false, s, c(style.bottom), c(style.shoes), front)
    drawHead(j, s, style, front)
    drawArm(j, far = false, s, c(style.top), c(style.skin))
    if (Prop.WEIGHTS in motion.props) {
        val iron = sil ?: Color(0xFF374151)
        val rim = sil ?: Color(0xFF6B7280)
        listOf(Joint.N_WRIST to Joint.N_ELBOW, Joint.F_WRIST to Joint.F_ELBOW).forEach { (w, e) ->
            val wr = j.getValue(w); val el = j.getValue(e)
            val hand = wr + (wr - el) * 0.12f
            if (front) {
                drawRoundRect(iron, Offset(hand.x - 0.055f * s, hand.y - 0.008f * s), Size(0.11f * s, 0.016f * s), CornerRadius(0.006f * s))
                drawRoundRect(iron, Offset(hand.x - 0.062f * s, hand.y - 0.026f * s), Size(0.022f * s, 0.052f * s), CornerRadius(0.008f * s))
                drawRoundRect(iron, Offset(hand.x + 0.040f * s, hand.y - 0.026f * s), Size(0.022f * s, 0.052f * s), CornerRadius(0.008f * s))
            } else {
                drawCircle(iron, 0.034f * s, hand)
                drawCircle(rim, 0.018f * s, hand)
            }
        }
    }
    if (Prop.BOOK in motion.props) {
        val a = j.getValue(Joint.N_WRIST); val b = j.getValue(Joint.F_WRIST)
        val mid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
        drawRoundRect(sil ?: Color(0xFFF8FAFC), Offset(mid.x - 0.05f * s, mid.y - 0.03f * s), Size(0.11f * s, 0.024f * s), CornerRadius(0.004f * s))
        drawRoundRect(sil ?: Color(0xFFA78BFA), Offset(mid.x - 0.052f * s, mid.y - 0.008f * s), Size(0.114f * s, 0.008f * s), CornerRadius(0.003f * s))
    }
}

private fun DrawScope.drawLeg(j: Map<Joint, Offset>, far: Boolean, s: Float, cloth: Color, shoe: Color, front: Boolean) {
    val hip = j.getValue(if (far) Joint.F_HIP else Joint.N_HIP)
    val knee = j.getValue(if (far) Joint.F_KNEE else Joint.N_KNEE)
    val ankle = j.getValue(if (far) Joint.F_ANKLE else Joint.N_ANKLE)
    val toe = j.getValue(if (far) Joint.F_TOE else Joint.N_TOE)
    limb(hip, knee, 0.050f * s, 0.037f * s, cloth)
    limb(knee, ankle, 0.035f * s, 0.025f * s, cloth)
    if (front) limb(ankle, ankle + Offset(0f, 0.018f * s), 0.024f * s, 0.022f * s, shoe)
    else limb(ankle + (ankle - toe) * 0.18f, toe, 0.025f * s, 0.018f * s, shoe)
}

private fun DrawScope.drawArm(j: Map<Joint, Offset>, far: Boolean, s: Float, sleeve: Color, skin: Color) {
    val sh = j.getValue(if (far) Joint.F_SHOULDER else Joint.N_SHOULDER)
    val el = j.getValue(if (far) Joint.F_ELBOW else Joint.N_ELBOW)
    val wr = j.getValue(if (far) Joint.F_WRIST else Joint.N_WRIST)
    val mid = sh + (el - sh) * 0.55f
    limb(sh, el, 0.031f * s, 0.025f * s, skin)
    limb(sh, mid, 0.034f * s, 0.030f * s, sleeve)   // short sleeve
    limb(el, wr, 0.024f * s, 0.019f * s, skin)
    drawCircle(skin, 0.022f * s, wr + (wr - el) * 0.12f)
}

private fun DrawScope.drawHead(j: Map<Joint, Offset>, s: Float, style: FigureStyle, front: Boolean) {
    val head = j.getValue(Joint.HEAD)
    val neck = j.getValue(Joint.NECK)
    val up = (head - neck).normalized()
    val fwd = Offset(-up.y, up.x).let { if (front) Offset.Zero else it }
    val r = HEAD_R * s
    val sil = style.silhouette
    val hair = sil ?: style.hair
    val skin = sil ?: style.skin
    when (style.hairStyle) {
        HairStyle.PONYTAIL -> {
            if (!front) {
                val base = head + up * (0.25f * r) - fwd * (0.85f * r)
                limb(base, base - fwd * (0.45f * r) - up * (1.5f * r), 0.30f * r, 0.16f * r, hair)
            }
            drawCircle(hair, r * 1.04f, head + up * (0.16f * r) - fwd * (0.20f * r))
            drawCircle(skin, r * 0.94f, head + fwd * (0.10f * r) - up * (0.08f * r))
        }
        HairStyle.BUN -> {
            drawCircle(hair, r * 0.48f, head + up * (1.0f * r) - fwd * (0.45f * r))
            drawCircle(hair, r * 1.04f, head + up * (0.16f * r) - fwd * (0.20f * r))
            drawCircle(skin, r * 0.94f, head + fwd * (0.10f * r) - up * (0.08f * r))
        }
        HairStyle.BOB -> {
            drawCircle(hair, r * 1.12f, head + up * (0.10f * r) - fwd * (0.22f * r))
            limb(head - fwd * (0.55f * r), head - fwd * (0.55f * r) - up * (0.85f * r), 0.55f * r, 0.42f * r, hair)
            if (front) {
                val side = Offset(up.y, -up.x) * r
                limb(head + side * 0.7f, head + side * 0.75f - up * (0.8f * r), 0.32f * r, 0.26f * r, hair)
                limb(head - side * 0.7f, head - side * 0.75f - up * (0.8f * r), 0.32f * r, 0.26f * r, hair)
            }
            drawCircle(skin, r * 0.92f, head + fwd * (0.12f * r) - up * (0.10f * r))
        }
        HairStyle.SHORT -> {
            drawCircle(hair, r * 1.0f, head + up * (0.14f * r) - fwd * (0.14f * r))
            drawCircle(skin, r * 0.95f, head + fwd * (0.10f * r) - up * (0.08f * r))
        }
    }
}

private fun DrawScope.drawProps(
    m: FigureMotion, g: FigureGeometry, toPx: (Offset) -> Offset, s: Float, floorPx: Float, sil: Color?
) {
    val wood = sil ?: Color(0xFF8B6B4A)
    val pale = sil ?: Color(0xFFCBD5E1)
    val la = layout(m.a, m.view).mapValues { toPx(it.value + g.anchorA - layout(m.a, m.view).getValue(m.anchor) - Offset(0f, m.a.lift)) }
    if (Prop.MAT in m.props) {
        val xs = la.values.map { it.x }
        val l = xs.min() - 0.08f * s; val r = xs.max() + 0.08f * s
        drawRoundRect(sil ?: Color(0xFF8B5CF6).copy(alpha = 0.35f), Offset(l, floorPx - 0.012f * s), Size(r - l, 0.018f * s), CornerRadius(0.01f * s))
    }
    if (Prop.CHAIR in m.props) {
        val p = la.getValue(Joint.PELVIS)
        val seatY = p.y + 0.055f * s
        drawRoundRect(wood, Offset(p.x - 0.12f * s, seatY), Size(0.20f * s, 0.024f * s), CornerRadius(0.008f * s))
        drawRect(wood, Offset(p.x - 0.11f * s, seatY), Size(0.016f * s, floorPx - seatY))
        drawRect(wood, Offset(p.x + 0.06f * s, seatY), Size(0.016f * s, floorPx - seatY))
        drawRect(wood, Offset(p.x - 0.12f * s, seatY - 0.24f * s), Size(0.018f * s, 0.24f * s))
    }
    if (Prop.STEP in m.props) {
        val a = la.getValue(Joint.N_ANKLE)
        val top = a.y + 0.026f * s
        drawRoundRect(pale, Offset(a.x - 0.10f * s, top), Size(0.24f * s, floorPx - top), CornerRadius(0.01f * s))
    }
    if (Prop.COUNTER in m.props) {
        val w = la.getValue(Joint.N_WRIST)
        drawRoundRect(wood, Offset(w.x - 0.04f * s, w.y + 0.018f * s), Size(0.30f * s, 0.03f * s), CornerRadius(0.006f * s))
        drawRect(wood, Offset(w.x + 0.22f * s, w.y + 0.03f * s), Size(0.022f * s, floorPx - w.y - 0.03f * s))
    }
    if (Prop.WALL in m.props) {
        val maxX = la.values.maxOf { it.x }
        drawRect(pale.copy(alpha = if (sil != null) 1f else 0.5f), Offset(maxX + 0.035f * s, floorPx - 1.05f * s), Size(0.02f * s, 1.05f * s))
    }
}

/** A tapered capsule from [a] (radius [ra]) to [b] (radius [rb]). */
private fun DrawScope.limb(a: Offset, b: Offset, ra: Float, rb: Float, color: Color) {
    val d = b - a
    val len = sqrt(d.x * d.x + d.y * d.y)
    if (len < 0.5f) { drawCircle(color, max(ra, rb), a); return }
    val n = Offset(-d.y / len, d.x / len)
    val path = Path().apply {
        moveTo(a.x + n.x * ra, a.y + n.y * ra)
        lineTo(b.x + n.x * rb, b.y + n.y * rb)
        lineTo(b.x - n.x * rb, b.y - n.y * rb)
        lineTo(a.x - n.x * ra, a.y - n.y * ra)
        close()
    }
    drawPath(path, color)
    drawCircle(color, ra, a)
    drawCircle(color, rb, b)
}

private fun Offset.normalized(): Offset {
    val l = sqrt(x * x + y * y)
    return if (l < 1e-6f) Offset(0f, -1f) else Offset(x / l, y / l)
}

private fun Color.shade(f: Float) = Color(red * (1 - f), green * (1 - f), blue * (1 - f), alpha)

/** Draws a figure into a sub-rectangle of any canvas (used by scene art). */
internal fun DrawScope.drawFigureIn(motion: FigureMotion, style: FigureStyle, t: Float, topLeft: Offset, boxSize: Size) {
    drawFigure(FigureGeometry.of(motion), motion, style, t, showFloor = false, box = topLeft to boxSize)
}

// ── Brush helper for soft glows behind figures on cards ──────────────────────
fun figureGlow(color: Color) = Brush.radialGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent))
