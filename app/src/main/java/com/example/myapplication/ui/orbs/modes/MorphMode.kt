package com.example.myapplication.ui.orbs.modes

import android.graphics.Canvas
import com.example.myapplication.ui.orbs.core.*
import kotlin.math.*

private typealias Path = (Float) -> FloatArray

private fun smoothE(x: Float): Float = x * x * (3f - 2f * x)

private fun polyPath(verts: List<FloatArray>): Path {
    val V = verts.size
    val L = mutableListOf<Float>()
    var total = 0f
    for (i in 0 until V) {
        val a = verts[i]
        val b = verts[(i + 1) % V]
        val l = sqrt((b[0] - a[0]).pow(2) + (b[1] - a[1]).pow(2))
        L.add(l); total += l
    }
    return { f ->
        var target = f * total
        var i = 0
        while (target > L[i] && i < V - 1) { target -= L[i]; i++ }
        val a = verts[i]; val b = verts[(i + 1) % V]
        val ff = if (L[i] > 0f) minOf(1f, target / L[i]) else 0f
        floatArrayOf(a[0] + (b[0] - a[0]) * ff, a[1] + (b[1] - a[1]) * ff)
    }
}

private fun Float.pow(exp: Float): Float = this.toDouble().pow(exp.toDouble()).toFloat()

private val CIRCLE: Path = { f ->
    val a = -PI.toFloat() / 2f + f * 2f * PI.toFloat()
    floatArrayOf(cos(a) * 0.24f, sin(a) * 0.24f)
}

private val TRIANGLE = polyPath(listOf(
    floatArrayOf(0f, -0.26f), floatArrayOf(0.24f, 0.16f), floatArrayOf(-0.24f, 0.16f)
))

private val SQUARE = polyPath(listOf(
    floatArrayOf(0f, -0.2f), floatArrayOf(0.2f, -0.2f), floatArrayOf(0.2f, 0.2f),
    floatArrayOf(-0.2f, 0.2f), floatArrayOf(-0.2f, -0.2f)
))

private val CYCLE = listOf(CIRCLE, TRIANGLE, SQUARE)

private fun morphN(d: Float): Int = maxOf(6, round(34f * d).toInt())

private const val HOLD = 1.4f
private const val MORPH = 0.9f
private const val SEG = HOLD + MORPH

fun drawMorph(canvas: Canvas, size: Float, t: Float, dark: Boolean, o: ModeOpts) {
    val K = CYCLE.size
    val tc = t % (SEG * K)
    val k = floor(tc / SEG).toInt()
    val local = tc - k * SEG
    val m = if (local > HOLD) smoothE((local - HOLD) / MORPH) else 0f
    val sprd = o.getOrElse("spread", 1f)

    val pA = CYCLE[k]
    val pB = CYCLE[(k + 1) % K]
    val M = 160
    val pts = mutableListOf<FloatArray>()
    for (i in 0 until M) {
        val f = i.toFloat() / M
        val a = pA(f); val b = pB(f)
        pts.add(floatArrayOf(
            (a[0] + (b[0] - a[0]) * m) * sprd,
            (a[1] + (b[1] - a[1]) * m) * sprd
        ))
    }
    val L = mutableListOf<Float>()
    var total = 0f
    for (i in 0 until M) {
        val a = pts[i]; val b = pts[(i + 1) % M]
        val l = sqrt((b[0] - a[0]).pow(2) + (b[1] - a[1]).pow(2))
        L.add(l); total += l
    }

    val n = morphN(o.getOrElse("iconD", 1f))
    val re = (o.getOrElse("rDot", 0.021f)) * 1.35f * sprd
    val pulse = 1f + 0.02f * sin(local * 3.1f)
    val c2 = size / 2f

    val dots = mutableListOf<Dot>()
    var seg = 0; var acc = 0f
    for (k2 in 0 until n) {
        val target = (k2.toFloat() / n) * total
        while (acc + L[seg] < target && seg < M - 1) { acc += L[seg]; seg++ }
        val a = pts[seg]; val b = pts[(seg + 1) % M]
        val f = if (L[seg] > 0f) minOf(1f, (target - acc) / L[seg]) else 0f
        val x = (a[0] + (b[0] - a[0]) * f) * pulse
        val y = (a[1] + (b[1] - a[1]) * f) * pulse
        dots.add(Dot(c2 + x * size, c2 + y * size, 0f,
            maxOf(0.35f, re * size), 0.1f))
    }
    paintDots(canvas, dots, dark, o.getOrElse("rMin", 0.25f))
}