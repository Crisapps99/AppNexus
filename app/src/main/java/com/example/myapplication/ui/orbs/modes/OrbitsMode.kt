package com.example.myapplication.ui.orbs.modes

import android.graphics.Canvas
import com.example.myapplication.ui.orbs.core.*
import kotlin.math.*

fun drawOrbits(canvas: Canvas, size: Float, t: Float, dark: Boolean, o: ModeOpts) {
    val cx = size / 2f
    val cy = size / 2f
    val R = (size / 2f) * 0.82f
    val pt = makeProj(t * 0.12f, 0.3f, cx, cy, 1f)
    val rs = radiusScale(size, o.getOrElse("rsPow", 0.6f))
    val dots = mutableListOf<Dot>()

    val orbitN = o.getOrElse("orbitN", 12f).toInt()
    val ghostN = o.getOrElse("ghostN", 40f).toInt()
    val particles = o.getOrElse("particles", 3f).toInt()

    for (orb in 0 until orbitN) {
        val h1 = hashD(orb.toFloat(), 1.7f)
        val h2 = hashD(orb.toFloat(), 5.2f)
        val h3 = hashD(orb.toFloat(), 8.9f)
        val ro = R * (0.45f + 0.52f * h1)
        val th = h1 * 2f * PI.toFloat()
        val phi = acos(2f * h2 - 1f)
        val nx = sin(phi) * cos(th)
        val ny = cos(phi)
        val nz = sin(phi) * sin(th)
        var ux = -ny
        var uy = nx
        val uz = 0f
        val ul = maxOf(1e-6f, sqrt(ux * ux + uy * uy))
        ux /= ul
        uy /= ul
        val vx = ny * uz - nz * uy
        val vy = nz * ux - nx * uz
        val vz = nx * uy - ny * ux
        val speed = (0.25f + 0.55f * h3) * if (h3 > 0.5f) 1f else -1f

        for (k in 0 until ghostN) {
            val a = (k.toFloat() / ghostN) * 2f * PI.toFloat()
            val (px, py, z) = pt(
                (ux * cos(a) + vx * sin(a)) * ro,
                (uy * cos(a) + vy * sin(a)) * ro,
                (uz * cos(a) + vz * sin(a)) * ro
            )
            val depth = (z / ro + 1f) / 2f
            dots.add(Dot(px, py, z,
                (o.getOrElse("ghostR", 0.9f)) * rs,
                0.72f,
                o.getOrElse("ghostA", 0.5f) * (0.4f + 0.6f * depth)))
        }
        for (m in 0 until particles) {
            val a = t * speed + (m.toFloat() / particles) * 2f * PI.toFloat() + h2 * 6f
            val (px, py, z) = pt(
                (ux * cos(a) + vx * sin(a)) * ro,
                (uy * cos(a) + vy * sin(a)) * ro,
                (uz * cos(a) + vz * sin(a)) * ro
            )
            val depth = (z / ro + 1f) / 2f
            dots.add(Dot(px, py, z,
                (o.getOrElse("partR", 1.2f) + o.getOrElse("partRDepth", 1.6f) * depth) * rs,
                0.3f - 0.22f * depth))
        }
    }
    paintDots(canvas, dots, dark, o.getOrElse("rMin", 0.3f))
}
