package com.example.myapplication.ui.orbs.modes

import android.graphics.Canvas
import com.example.myapplication.ui.orbs.core.*
import kotlin.math.*

fun drawGlobe(canvas: Canvas, size: Float, t: Float, dark: Boolean, o: ModeOpts) {
    val spin = 0.5f
    val cx = size / 2f
    val cy = size / 2f
    val radius = (size / 2f) * 0.82f
    val tilt = 0.4f + 0.06f * sin(t * 0.35f)
    val pt = makeProj(t * spin, tilt, cx, cy, radius)
    val scan = t * (spin + (1.7f - spin) * (o.getOrElse("scanMul", 1f)))
    val rs = radiusScale(size, o.getOrElse("rsPow", 0.6f))
    val dimBase = o.getOrElse("dimBase", 1f)

    val dots = mutableListOf<Dot>()
    val latRings = o.getOrElse("latRings", 17f).toInt()
    val lonDensity = o.getOrElse("lonDensity", 44f).toInt()
    for (li in 0..latRings) {
        val lat = -PI.toFloat() / 2f + (li.toFloat() / latRings) * PI.toFloat()
        val cosLat = cos(lat)
        val sinLat = sin(lat)
        val lonCount = maxOf(1, round(abs(cosLat) * lonDensity).toInt())
        for (lj in 0 until lonCount) {
            val lon = (lj.toFloat() / lonCount) * 2f * PI.toFloat()
            val (px, py, z) = pt(cosLat * cos(lon), sinLat, cosLat * sin(lon))
            val depth = (z + 1f) / 2f
            val d = angleDelta(lon + t * spin, scan)
            val boost = exp(-(d * d) / 0.18f) * maxOf(0f, z)
            dots.add(Dot(px, py, z,
                (o.getOrElse("rBase", 0.6f) + o.getOrElse("rDepth", 1.7f) * depth + o.getOrElse("rBoost", 1f) * boost) * rs,
                o.getOrElse("inkFar", 0.62f) - o.getOrElse("inkSpan", 0.54f) * depth,
                dimBase + (1f - dimBase) * minOf(1f, boost)))
        }
    }
    paintDots(canvas, dots, dark, o.getOrElse("rMin", 0.3f))
}
