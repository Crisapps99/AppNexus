package com.example.myapplication.ui.orbs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.orbs.core.*
import com.example.myapplication.utils.ThemeStateManager
import kotlinx.coroutines.isActive
import kotlin.math.min

private fun resolvePreset(state: OrbState, size: Float,dotScale: Float): Resolved {
    val modeKey = STATE_TO_MODE[state] ?: "orbits"
    val profile = BASE_PROFILES[modeKey] ?: BASE_PROFILES["orbits"]!!
    val rSize = if (size <= 40f) 20f else 64f

    val speed = when {
        size <= 40f -> when (modeKey) {
            "orbits" -> 3.9f; "globe" -> 2.665f; "rubik" -> 1.95f
            "wave" -> 3.998f; "ribbon" -> 3.12f; "morph" -> 2.08f
            else -> 2f
        }
        else -> when (modeKey) {
            "orbits" -> 1.885f; "globe" -> 2.015f; "rubik" -> 1.82f
            "wave" -> 4.388f; "ribbon" -> 2.34f; "morph" -> 2.405f
            else -> 2f
        }
    }
    val sizeScale = size / rSize
    val opts = profile.copy()
    val scaled = scaleRadii(scaleCounts(opts, sizeScale), sizeScale* dotScale)
    return Resolved(modeKey, speed, scaled)
}

private data class Resolved(val mode: String, val speed: Float, val opts: ModeOpts)

private val LABELS = mapOf(
    OrbState.WORKING to "Working…",
    OrbState.SEARCHING to "Searching…",
    OrbState.SOLVING to "Solving…",
    OrbState.LISTENING to "Listening…",
    OrbState.COMPOSING to "Composing…",
    OrbState.SHAPING to "Shaping…"
)

@Composable
fun ThinkingOrbs(
    state: OrbState = OrbState.WORKING,
    size: Dp = 164.dp,
    theme: OrbTheme = OrbTheme.AUTO,
    speed: Float = 1f,
    dotScale: Float = 0.1f,
    paused: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sizePx = with(LocalDensity.current) { size.toPx() }
    val dark = when (theme) {
        OrbTheme.DARK -> true
        OrbTheme.LIGHT -> false
        OrbTheme.AUTO -> ThemeStateManager.isDarkTheme
    }
    var timeMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(paused) {
        if (paused) return@LaunchedEffect
        val start = System.currentTimeMillis()
        while (isActive) {
            withFrameMillis { _: Long ->
                timeMs = System.currentTimeMillis() - start
            }
        }
    }

    val resolved = remember(state, sizePx) { resolvePreset(state, sizePx, dotScale) }
    val draw = remember(resolved.mode) { MODE_DRAWS[resolved.mode] }

    Canvas(modifier = modifier.then(Modifier.size(size))) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val drawSize = min(w, h)
        val t = (timeMs / 1000f) * speed * resolved.speed
        drawIntoCanvas { canvas ->
            draw?.invoke(canvas.nativeCanvas, drawSize, t, dark, resolved.opts)
        }
    }
}