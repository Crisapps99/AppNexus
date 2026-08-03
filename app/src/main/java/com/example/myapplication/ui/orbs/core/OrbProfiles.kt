package com.example.myapplication.ui.orbs.core

import kotlin.math.*

private val COUNT_PAIRS = listOf(
    "latRings" to "lonDensity",
    "rings" to "lonDensity",
    "lanes" to "segs"
)
private val COUNT_KEYS = listOf("orbitN", "ghostN")
private val RADIUS_KEYS = listOf("rBase", "rDepth", "rActive", "rDot", "ghostR", "partR", "partRDepth")

fun scaleCounts(opts: ModeOpts, scale: Float): ModeOpts {
    val out = opts.copy()
    val done = mutableSetOf<String>()
    val rt = sqrt(scale)
    for ((a, b) in COUNT_PAIRS) {
        val va = out[a]
        val vb = out[b]
        if (va != null && vb != null && a !in done && b !in done) {
            out[a] = maxOf(2f, round(va * rt))
            out[b] = maxOf(2f, round(vb * rt))
            done.add(a); done.add(b)
        }
    }
    for (k in COUNT_KEYS) {
        val v = out[k]
        if (v != null && k !in done) out[k] = maxOf(1f, round(v * scale))
    }
    return out
}

fun scaleRadii(opts: ModeOpts, scale: Float): ModeOpts {
    val out = opts.copy()
    for (k in RADIUS_KEYS) {
        val v = out[k]
        if (v != null) out[k] = v * scale
    }
    out["rSizeMul"] = (out["rSizeMul"] ?: 1f) * scale
    return out
}

val BASE_PROFILES = mapOf(
    "globe" to ModeOpts.from(
        "latRings" to 9f, "lonDensity" to 22f,
        "rBase" to 0.55f, "rDepth" to 1.4f, "rBoost" to 0.3f,
        "inkFar" to 0.6f, "inkSpan" to 0.5f, "rsPow" to 0.6f, "rMin" to 0.3f
    ),
    "orbits" to ModeOpts.from(
        "orbitN" to 6f, "ghostN" to 8f, "ghostR" to 0.6f, "ghostA" to 0.4f,
        "particles" to 2f, "partR" to 0.9f, "partRDepth" to 1.1f,
        "rsPow" to 0.6f, "rMin" to 0.3f
    ),
    "rubik" to ModeOpts.from(
        "latRings" to 15f, "lonDensity" to 40f, "moveCount" to 14f,
        "rBase" to 0.6f, "rDepth" to 1.7f, "rActive" to 0.3f,
        "inkFar" to 0.62f, "inkSpan" to 0.54f, "rsPow" to 0.6f, "rMin" to 0.3f
    ),
    "wave" to ModeOpts.from(
        "rings" to 15f, "lonDensity" to 40f,
        "rBase" to 0.6f, "rDepth" to 1.7f, "rsPow" to 0.6f, "rMin" to 0.3f
    ),
    "ribbon" to ModeOpts.from(
        "lanes" to 5f, "segs" to 88f, "ghostN" to 150f,
        "rBase" to 1.1f, "rDepth" to 1.7f, "rsPow" to 0.6f, "rMin" to 0.3f
    ),
    "morph" to ModeOpts.from(
        "rDot" to 0.021f, "iconD" to 1f, "rMin" to 0.25f
    )
)
