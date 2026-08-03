package com.example.myapplication.ui.orbs.core

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.*

fun hashD(a: Float, b: Float): Float {
    val h = sin(a * 12.9898f + b * 78.233f) * 43758.5453f
    return h - floor(h)
}

fun fibDir(i: Int, n: Int): FloatArray {
    val golden = PI.toFloat() * (3f - sqrt(5f))
    val y = 1f - (2f * (i + 0.5f)) / n
    val rad = sqrt(1f - y * y)
    val a = i * golden
    return floatArrayOf(rad * cos(a), y, rad * sin(a))
}

fun angleDelta(a: Float, b: Float): Float {
    return atan2(sin(a - b), cos(a - b))
}

fun makeProj(yaw: Float, tilt: Float, cx: Float, cy: Float, scale: Float): (Float, Float, Float) -> FloatArray {
    val st = sin(tilt)
    val ct = cos(tilt)
    val sy = sin(yaw)
    val cyw = cos(yaw)
    return { x, y, z ->
        val x1 = x * cyw + z * sy
        val z1 = -x * sy + z * cyw
        val y1 = y * ct - z1 * st
        val z2 = y * st + z1 * ct
        floatArrayOf(cx + x1 * scale, cy - y1 * scale, z2)
    }
}

fun paintDots(canvas: Canvas, dots: List<Dot>, dark: Boolean, rMin: Float = 0.3f) {
    val sorted = dots.sortedBy { it.z }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    for (d in sorted) {
        if (d.alpha * 0.9f < 0.02f) continue
        val a = (d.alpha * 0.9f * 255).toInt().coerceIn(0, 255)
        paint.color = android.graphics.Color.argb(a, 255, 255, 255)
        canvas.drawCircle(d.x, d.y, maxOf(rMin, d.r), paint)
    }
}

fun radiusScale(size: Float, pow: Float): Float {
    return (size / 300f).pow(pow)
}

private fun Float.pow(exp: Float): Float = this.toDouble().pow(exp.toDouble()).toFloat()
