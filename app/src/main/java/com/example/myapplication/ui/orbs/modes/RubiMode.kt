package com.example.myapplication.ui.orbs.modes

import android.graphics.Canvas
import com.example.myapplication.ui.orbs.core.*
import kotlin.math.*

private data class Move(val axis: Int, val lo: Float, val hi: Float, val ang: Float)

private fun makeMoves(count: Int): List<Move> {
    val moves = mutableListOf<Move>()
    for (i in 0 until count) {
        val axis = minOf(2, floor(hashD(i.toFloat(), 2.3f) * 3f).toInt())
        val lo = -1.0f + 0.5f * minOf(3, floor(hashD(i.toFloat(), 5.9f) * 4f).toInt())
        val dir = if (hashD(i.toFloat(), 7.7f) < 0.5f) 1f else -1f
        moves.add(Move(axis, lo, lo + 0.5f, (dir * PI.toFloat()) / 2f))
    }
    return moves
}

private data class SolveCycleResult(val amount: FloatArray, val active: Int)

private fun solveCycle(time: Float, count: Int, slotDur: Float, rest: Float): SolveCycleResult {
    val cyc = 2f * count * slotDur + rest
    val tc = time % cyc
    val amount = FloatArray(count) { 0f }
    var active = -1
    if (tc < 2f * count * slotDur) {
        val slot = floor(tc / slotDur).toInt()
        val p = (tc - slot * slotDur) / slotDur
        val cl = minOf(1f, p / 0.7f)
        val ep = 1f - (1f - cl).pow(3)
        if (slot < count) {
            for (i in 0 until slot) amount[i] = 1f
            amount[slot] = ep
            active = slot
        } else {
            val u = 2 * count - 1 - slot
            for (i in 0 until u) amount[i] = 1f
            amount[u] = 1f - ep
            active = u
        }
    }
    return SolveCycleResult(amount, active)
}

private fun applyMoves(
    pt3: FloatArray,
    moves: List<Move>,
    sc: SolveCycleResult
): FloatArray {
    var x = pt3[0]; var y = pt3[1]; var z = pt3[2]
    var inActive = false
    for (i in moves.indices) {
        if (sc.amount[i] <= 0f) continue
        val mv = moves[i]
        val coord = when (mv.axis) { 0 -> x; 1 -> y; else -> z }
        if (coord < mv.lo || coord >= mv.hi) continue
        if (i == sc.active) inActive = true
        val a = mv.ang * sc.amount[i]
        val ca = cos(a); val sa = sin(a)
        when (mv.axis) {
            0 -> { val y2 = y * ca - z * sa; z = y * sa + z * ca; y = y2 }
            1 -> { val x2 = x * ca + z * sa; z = -x * sa + z * ca; x = x2 }
            2 -> { val x2 = x * ca - y * sa; y = x * sa + y * ca; x = x2 }
        }
    }
    return floatArrayOf(x, y, z, if (inActive) 1f else 0f)
}

private fun Float.pow(exp: Float): Float = this.toDouble().pow(exp.toDouble()).toFloat()

fun drawRubik(canvas: Canvas, size: Float, t: Float, dark: Boolean, o: ModeOpts) {
    val cx = size / 2f
    val cy = size / 2f
    val R = (size / 2f) * 0.82f
    val pt = makeProj(t * 0.55f, 0.35f + 0.1f * sin(t * 0.9f), cx, cy, R)
    val rs = radiusScale(size, o.getOrElse("rsPow", 0.6f))
    val moveCount = o.getOrElse("moveCount", 14f).toInt()
    val moves = makeMoves(moveCount)
    val sc = solveCycle(t, moveCount, 0.42f, 1.2f)

    val dots = mutableListOf<Dot>()
    val latRings = o.getOrElse("latRings", 15f).toInt()
    val lonDensity = o.getOrElse("lonDensity", 40f).toInt()
    for (li in 0..latRings) {
        val lat = -PI.toFloat() / 2f + (li.toFloat() / latRings) * PI.toFloat()
        val cosLat = cos(lat)
        val sinLat = sin(lat)
        val lonCount = maxOf(1, round(abs(cosLat) * lonDensity).toInt())
        for (lj in 0 until lonCount) {
            val lon = (lj.toFloat() / lonCount) * 2f * PI.toFloat()
            val result = applyMoves(floatArrayOf(cosLat * cos(lon), sinLat, cosLat * sin(lon)), moves, sc)
            val (px, py, zr) = pt(result[0], result[1], result[2])
            val depth = (zr + 1f) / 2f
            val inActive = result[3] > 0.5f
            dots.add(Dot(px, py, zr,
                (o.getOrElse("rBase", 0.6f) + o.getOrElse("rDepth", 1.7f) * depth + if (inActive) o.getOrElse("rActive", 0.3f) else 0f) * rs,
                o.getOrElse("inkFar", 0.62f) - o.getOrElse("inkSpan", 0.54f) * depth - if (inActive) 0.14f else 0f))
        }
    }
    paintDots(canvas, dots, dark, o.getOrElse("rMin", 0.3f))
}
