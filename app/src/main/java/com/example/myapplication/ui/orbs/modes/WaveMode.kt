package com.example.myapplication.ui.orbs.modes

import android.graphics.Canvas
import com.example.myapplication.ui.orbs.core.*
import kotlin.math.*

fun drawWave(canvas: Canvas, size: Float, t: Float, dark: Boolean, o: ModeOpts) {
    val cx = size / 2f
    val cy = size / 2f
    val R = (size / 2f) * 0.874f
    val pt = makeProj(t * 0.18f, 0.38f, cx, cy, 1f)
    val rs = radiusScale(size, o.getOrElse("rsPow", 0.6f))

    val dots = mutableListOf<Dot>()
    val rings = o.getOrElse("rings", 15f).toInt()
    val lonDensity = o.getOrElse("lonDensity", 40f).toInt()
    for (ri in 0..rings) {
        val lat = -PI.toFloat() / 2f + (ri.toFloat() / rings) * PI.toFloat()
        val cosLat = cos(lat)
        val sinLat = sin(lat)
        val w = 0.62f * sin(t * 2.1f - ri * 0.52f) + 0.38f * sin(t * 1.27f + ri * 0.83f)
        val rr = R * (0.88f + 0.105f * w)
        val lonCount = maxOf(1, round(abs(cosLat) * lonDensity).toInt())
        for (lj in 0 until lonCount) {
            val lon = (lj.toFloat() / lonCount) * 2f * PI.toFloat()
            val (px, py, z) = pt(cosLat * cos(lon) * rr, sinLat * rr, cosLat * sin(lon) * rr)
            val depth = (z / R + 1f) / 2f
            val crest = maxOf(0f, w)
            dots.add(Dot(px, py, z,
                (o.getOrElse("rBase", 0.6f) + o.getOrElse("rDepth", 1.7f) * depth) * (1f + 0.4f * crest) * rs,
                0.66f - 0.56f * depth - 0.1f * crest))
        }
    }
    paintDots(canvas, dots, dark, o.getOrElse("rMin", 0.3f))
}
