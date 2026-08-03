package com.example.myapplication.ui.orbs.core

data class Dot(
    val x: Float,
    val y: Float,
    val z: Float,
    val r: Float,
    val white: Float,
    val alpha: Float = 1f
)

class ModeOpts {
    private val data = mutableMapOf<String, Float>()
    operator fun get(key: String): Float? = data[key]
    operator fun set(key: String, value: Float) { data[key] = value }
    fun getOrElse(key: String, default: Float): Float = data[key] ?: default
    fun copy(): ModeOpts {
        val c = ModeOpts()
        c.data.putAll(data)
        return c
    }
    fun plus(other: ModeOpts): ModeOpts {
        val c = copy()
        c.data.putAll(other.data)
        return c
    }
    companion object {
        fun from(vararg pairs: Pair<String, Float>): ModeOpts {
            val m = ModeOpts()
            for ((k, v) in pairs) m[k] = v
            return m
        }
    }
}

enum class OrbState { WORKING, SEARCHING, SOLVING, LISTENING, COMPOSING, SHAPING }
enum class OrbTheme { AUTO, DARK, LIGHT }

typealias ModeDraw = (
    canvas: android.graphics.Canvas,
    size: Float,
    t: Float,
    dark: Boolean,
    opts: ModeOpts
) -> Unit