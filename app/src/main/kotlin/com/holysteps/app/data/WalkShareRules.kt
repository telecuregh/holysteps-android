package com.holysteps.app.data

import kotlin.math.hypot

/**
 * Pure rules for walk share pictures (tested on a computer, WalkShareRulesTest), kept apart from the drawing code.
 *
 *  - The visible route's ends fade out instead of ending in a start or finish dot: a dot marks the exact place the hidden
 *    part begins and points straight at it (design audit DC-02). The last [FADE_FRACTION] of the visible line at each end
 *    of every piece fades to almost nothing.
 *  - Walk shares carry no account referral code: one stable code on every walk picture would let anyone tie a person's
 *    walks together and average them toward their home (home-safe sharing, D1).
 */
object WalkShareRules {
    /** How much of the visible line (all pieces together) fades at each end of a piece. */
    const val FADE_FRACTION = 0.06f
    /** Steps in each fade (more is smoother). */
    const val FADE_STEPS = 12

    /** Share kinds that may carry the sharer's referral code. Walk shares never do. */
    fun carriesRef(kind: String): Boolean = !kind.trim().lowercase().startsWith("walk")

    /** One stroke of the route: points in picture pixels and how opaque it is (0..1). */
    data class Stroke(val points: List<Pair<Float, Float>>, val alpha: Float)

    fun length(pts: List<Pair<Float, Float>>): Float {
        var d = 0f
        for (i in 1 until pts.size) d += hypot(pts[i].first - pts[i - 1].first, pts[i].second - pts[i - 1].second)
        return d
    }

    /** The fade length for a picture whose pieces are [pieces] (in pixels): [FADE_FRACTION] of all the visible line. */
    fun fadeLength(pieces: List<List<Pair<Float, Float>>>): Float = pieces.sumOf { length(it).toDouble() }.toFloat() * FADE_FRACTION

    /**
     * One piece as strokes: a fade-in over the first [fadeLen] pixels (in [steps] strokes, faintest at the very end), the
     * solid middle, then the matching fade-out. A piece shorter than two fades is faded in to its middle and out again.
     */
    fun fadedStrokes(pts: List<Pair<Float, Float>>, fadeLen: Float, steps: Int = FADE_STEPS): List<Stroke> {
        if (pts.size < 2) return emptyList()
        val total = length(pts)
        if (total <= 0f) return emptyList()
        val f = minOf(fadeLen.coerceAtLeast(0f), total / 2)
        val n = steps.coerceAtLeast(1)
        val out = ArrayList<Stroke>()
        if (f > 0f) for (k in 0 until n) out += Stroke(slice(pts, f * k / n, f * (k + 1) / n), (k + 0.5f) / n)
        if (total - 2 * f > 0.01f) out += Stroke(slice(pts, f, total - f), 1f)
        if (f > 0f) for (k in n - 1 downTo 0) out += Stroke(slice(pts, total - f * (k + 1) / n, total - f * k / n), (k + 0.5f) / n)
        return out.filter { it.points.size >= 2 }
    }

    /** The part of the line from [from] to [to] pixels along it, with points cut exactly at both distances. */
    fun slice(pts: List<Pair<Float, Float>>, from: Float, to: Float): List<Pair<Float, Float>> {
        val out = ArrayList<Pair<Float, Float>>()
        var walked = 0f
        for (i in 1 until pts.size) {
            val a = pts[i - 1]; val b = pts[i]
            val seg = hypot(b.first - a.first, b.second - a.second)
            val s0 = walked; val s1 = walked + seg
            walked = s1
            if (s1 < from || seg <= 0f) continue
            fun at(d: Float): Pair<Float, Float> { val t = ((d - s0) / seg).coerceIn(0f, 1f); return (a.first + (b.first - a.first) * t) to (a.second + (b.second - a.second) * t) }
            if (out.isEmpty()) out += at(maxOf(from, s0))
            if (s1 >= to) { out += at(to); break }
            out += b
        }
        return out
    }
}
