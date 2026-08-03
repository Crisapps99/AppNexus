package com.example.myapplication.ui.orbs.modes

import android.graphics.Canvas
import com.example.myapplication.ui.orbs.core.*
import kotlin.math.*

fun drawRibbon(canvas: Canvas, size: Float, t: Float, dark: Boolean, o: ModeOpts) {
    val cx = size / 2f
    val cy = size / 2f
    val R = (size / 2f) * 0.78f
    val spin = o.getOrElse("spin", 1f)
    val pt = makeProj(t * 0.1f * spin, 0.3f, cx, cy, 1f)
    val rs = radiusScale(size, o.getOrElse("rsPow", 0.6f))

    val dots = mutableListOf<Dot>()
    val ghostN = o.getOrElse("ghostN", 150f).toInt()
    for (i in 0 until ghostN) {
        val d = fibDir(i, ghostN)
        val (px, py, z) = pt(d[0] * R, d[1] * R, d[2] * R)
        val depth = (z / R + 1f) / 2f
        dots.add(Dot(px, py, z, 0.8f * rs, 0.78f, 0.1f + 0.22f * depth))
    }

    val ya = t * 0.24f * spin
    val ta = 0.55f + 0.3f * sin(t * 0.18f) * spin
    val ux = cos(ya); val uy = 0f; val uz = sin(ya)
    val vx = -uz * sin(ta); val vy = cos(ta); val vz = ux * sin(ta)
    val nx = uy * vz - uz * vy
    val ny = uz * vx - ux * vz
    val nz = ux * vy - uy * vx

    val baseLanes = o.getOrElse("lanes", 5f).toInt()
    val segs = o.getOrElse("segs", 88f).toInt()
    val lanes = maxOf(1, round(baseLanes * (o.getOrElse("bandMul", 1f))).toInt())
    for (w in 0 until lanes) {
        val laneOff = (w - (lanes - 1f) / 2f) * 0.075f
        val edge = abs(w - (lanes - 1f) / 2f) / maxOf(1f, (lanes - 1f) / 2f)
        for (k in 0 until segs) {
            val a = (k.toFloat() / segs) * 2f * PI.toFloat()
            val wob = (0.16f * sin(a * 3f - t * 1.7f + w * 0.22f) + 0.07f * sin(a * 5f + t * 1.1f)) * (o.getOrElse("wobMul", 1f))
            val off = laneOff + wob
            val x = ux * cos(a) + vx * sin(a) + nx * off
            val y = uy * cos(a) + vy * sin(a) + ny * off
            val z = uz * cos(a) + vz * sin(a) + nz * off
            val l = sqrt(x * x + y * y + z * z)
            val (px, py, zr) = pt((x / l) * R, (y / l) * R, (z / l) * R)
            val depth = (zr / R + 1f) / 2f
            dots.add(Dot(px, py, zr,
                (o.getOrElse("rBase", 1.1f) + o.getOrElse("rDepth", 1.7f) * depth) * (1f - 0.25f * edge) * rs,
                0.52f - 0.44f * depth + 0.18f * edge,
                0.4f + 0.6f * depth))
        }
    }
    paintDots(canvas, dots, dark, o.getOrElse("rMin", 0.3f))
}
