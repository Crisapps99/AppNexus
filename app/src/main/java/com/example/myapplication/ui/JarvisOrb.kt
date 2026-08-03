package com.example.myapplication.ui

import android.graphics.*
import androidx.compose.runtime.withFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.isActive
import kotlin.math.*
import com.example.myapplication.ui.orbs.core.*
import com.example.myapplication.utils.ThemeStateManager
private data class Particle3D(
    val localX: Float, val localY: Float, val localZ: Float,
    val period: Float, val phaseOffset: Float, val size: Float
)
private data class Point3D(val x: Float, val y: Float, val z: Float)

// Estructura para componentes del átomo para ordenación de profundidad
private sealed class AtomDrawable(open val z: Float) {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, override val z: Float) : AtomDrawable(z)
    data class Electron(val x: Float, val y: Float, override val z: Float, val radius: Float) : AtomDrawable(z)
}

// Clase para agrupar las pinturas y evitar que Compose las recree innecesariamente
private class OrbPaints {
    val ambient = Paint(Paint.ANTI_ALIAS_FLAG)
    val particle = Paint(Paint.ANTI_ALIAS_FLAG)
    val prismCore = Paint(Paint.ANTI_ALIAS_FLAG)
    val atomEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val electronPaint = Paint(Paint.ANTI_ALIAS_FLAG)
}

private val geminiColors = intArrayOf(
    android.graphics.Color.parseColor("#4285F4"),
    android.graphics.Color.parseColor("#5C6BC0"),
    android.graphics.Color.parseColor("#7E57C2"),
    android.graphics.Color.parseColor("#64B5F6"),
    android.graphics.Color.parseColor("#00BCD4"),
    android.graphics.Color.parseColor("#4285F4")
)

@Composable
fun JarvisOrb(
    modifier: Modifier = Modifier,
    energy: Float = 0f,
    showLightCore: Boolean = true,
    showParticles: Boolean = true,
    expansionProgress: Float = 0f
) {
    val density = LocalDensity.current.density
    var timeMs by remember { mutableLongStateOf(0L) }
    val particles3D = remember { mutableListOf<Particle3D>() }
    val paints = remember { OrbPaints() }
    val isDark = ThemeStateManager.isDarkTheme

    // Loop de animación
    LaunchedEffect(Unit) {
        val startTime = System.currentTimeMillis()
        while (isActive) {
            withFrameMillis {
                timeMs = System.currentTimeMillis() - startTime
            }
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0 || h <= 0) return@Canvas

        val expScale = 1f + expansionProgress * 0.3f

        // Inicializar partículas si la lista está vacía
        if (particles3D.isEmpty()) {
            val r = min(w, h) * 0.40f
            val count = (25 + (expansionProgress * 25).toInt()).coerceAtLeast(25)
            repeat(count) {
                val theta = (Math.random() * PI).toFloat()
                val phi = (Math.random() * 2.0 * PI).toFloat()
                val mRadius = (0.1f + 0.5f * Math.random().toFloat()) * r
                particles3D.add(Particle3D(
                    mRadius * sin(theta) * cos(phi),
                    mRadius * sin(theta) * sin(phi),
                    mRadius * cos(theta),
                    3000f + (Math.random() * 4000f).toFloat(),
                    (Math.random() * 2.0 * PI).toFloat(),
                    (Math.random().toFloat() * 2.0f + 1.0f) * density
                ))
            }
        }

        drawIntoCanvas { canvas ->
            val nativeCanvas = canvas.nativeCanvas
            val cx = w / 2f
            val cy = h / 2f
            val radius = min(cx, cy) * 0.50f * expScale
            val t = timeMs / 1000.0

            val pulseScale = 1f + 0.05f * sin(t * 1.0 * 2 * PI / 4.0).toFloat()
            val rotationY = (t * 22.0).toFloat()
            val rotationX = 14f * sin(t * 1.1).toFloat()

            val auraAlpha = (35 + (expansionProgress * 45).toInt()).coerceAtMost(80)
            val auraRadius = radius * (1.5f + expansionProgress * 0.5f)
            val auraColor = if (isDark) android.graphics.Color.argb(auraAlpha, 66, 133, 244)
                else android.graphics.Color.argb(auraAlpha, 0, 149, 212)

            // 1. Aura Ambiental expandida
            paints.ambient.shader = RadialGradient(cx, cy, auraRadius,
                intArrayOf(auraColor, android.graphics.Color.TRANSPARENT),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            nativeCanvas.drawCircle(cx, cy, auraRadius, paints.ambient)

            // 2. Esfera de puntos girando
            drawDotSphere(nativeCanvas, cx, cy, radius, timeMs, expansionProgress, density, isDark)

            // 3. Núcleo de Luz (más brillante con expansión)
            if (showLightCore) {
                val coreR = radius * pulseScale * (0.55f + expansionProgress * 0.15f)
                val coreAlpha = (220 + (expansionProgress * 35).toInt()).coerceAtMost(255)
                val coreColor = if (isDark) android.graphics.Color.argb(coreAlpha, 66, 133, 244)
                    else android.graphics.Color.argb(coreAlpha, 0, 149, 212)
                paints.prismCore.shader = RadialGradient(cx, cy, coreR,
                    intArrayOf(android.graphics.Color.WHITE, coreColor, android.graphics.Color.TRANSPARENT),
                    floatArrayOf(0.0f, 0.25f, 1.0f), Shader.TileMode.CLAMP)
                nativeCanvas.drawCircle(cx, cy, coreR, paints.prismCore)
            }

            // 4. Átomo 3D en el centro
            drawAtomStructure(nativeCanvas, cx, cy, radius * pulseScale * (2.8f + expansionProgress * 1.2f), rotationX + expansionProgress * 5f, rotationY + expansionProgress * 5f, density, paints, geminiColors[0], timeMs, isDark)

            // 5. Partículas (enjambre exterior) - eliminadas

            }
    }
}

private fun drawDotSphere(canvas: Canvas, cx: Float, cy: Float, baseRadius: Float, timeMs: Long, expansionProgress: Float, density: Float, dark: Boolean) {
    val t = timeMs / 1000.0
    val yaw = (t * 0.5).toFloat()
    val tilt = 0.3f
    val R = baseRadius * (1.5f + expansionProgress * 0.3f)
    val pt = makeProj(yaw, tilt, cx, cy, 1f)
    val rs = radiusScale(R * 2f, 0.6f)
    val dots = mutableListOf<Dot>()
    val n = 150
    for (i in 0 until n) {
        val d = fibDir(i, n)
        val (px, py, z) = pt(d[0] * R, d[1] * R, d[2] * R)
        val depth = (z / R + 1f) / 2f
        dots.add(Dot(px, py, z, 3.0f * rs, 0.90f, 0.3f + 0.5f * depth))
    }
    paintDots(canvas, dots, dark, 0.3f)
}

// Función para dibujar el átomo 3D en el centro
private fun drawAtomStructure(canvas: Canvas, cx: Float, cy: Float, r: Float, rotX: Float, rotY: Float, density: Float, paints: OrbPaints, color: Int, timeMs: Long, dark: Boolean) {
    val rY = Math.toRadians(rotY.toDouble()).toFloat()
    val rX = Math.toRadians(rotX.toDouble()).toFloat()

    val persCenterZ = r * 2.5f // Profundidad de referencia para la perspectiva
    val atomElements = mutableListOf<AtomDrawable>()

    // Configurar pintura para los bordes del átomo
    paints.atomEdge.color = color
    paints.atomEdge.strokeWidth = 1.0f * density // Rayas finas como el rombo
    paints.atomEdge.alpha = 200

    // Configurar pintura para los electrones
    paints.electronPaint.style = Paint.Style.FILL
    paints.electronPaint.alpha = 255
    paints.electronPaint.color = android.graphics.Color.TRANSPARENT
    val electronRadius = 2.8f * density // Tamaño de las perlitas

    // 1. Núcleo Wireframe (Octaedro pequeño)
    val nucleusRadius = r * 0.35f
    val nucleusVertices = arrayOf(
        Point3D(0f, -nucleusRadius, 0f), Point3D(0f, nucleusRadius, 0f),
        Point3D(-nucleusRadius, 0f, 0f), Point3D(nucleusRadius, 0f, 0f),
        Point3D(0f, 0f, -nucleusRadius), Point3D(0f, 0f, nucleusRadius)
    )
    val nucleusEdges = arrayOf(
        0 to 2, 0 to 3, 0 to 4, 0 to 5,
        1 to 2, 1 to 3, 1 to 4, 1 to 5,
        2 to 4, 4 to 3, 3 to 5, 5 to 2
    )
    // Transformar y añadir líneas del núcleo
    val nucleusScreenX = FloatArray(6)
    val nucleusScreenY = FloatArray(6)
    val nucleusScreenZ = FloatArray(6)
    nucleusVertices.forEachIndexed { i, v ->
        // Rotación
        val ryX = v.x * cos(rY) - v.z * sin(rY)
        val ryZ = v.x * sin(rY) + v.z * cos(rY)
        val fY = v.y * cos(rX) - ryZ * sin(rX)
        val fZ = v.y * sin(rX) + ryZ * cos(rX)
        nucleusScreenZ[i] = fZ
        // Perspectiva
        val pers = persCenterZ / (persCenterZ - fZ)
        nucleusScreenX[i] = cx + ryX * pers
        nucleusScreenY[i] = cy + fY * pers
    }
    nucleusEdges.forEach { (a, b) ->
        val zMid = (nucleusScreenZ[a] + nucleusScreenZ[b]) / 2f
        atomElements.add(AtomDrawable.Line(nucleusScreenX[a], nucleusScreenY[a], nucleusScreenX[b], nucleusScreenY[b], zMid))
    }

    // 2. Órbitas (solo se conservan los electrones; se quitan las líneas wireframe azules)
    val numOrbitals = 4
    val orbitalPeriods = arrayOf(2500f, 3100f, 4000f, 4900f) // Periodos de los electrones
    for (i in 0 until numOrbitals) {
        val orbitR = r * (0.6f + i * 0.1f) // Radios crecientes
        // Ángulos de inclinación para cada órbita
        val orbitalTiltX = Math.toRadians((if (i % 2 == 0) 45.0 else -45.0) + (i * 20.0)).toFloat()
        val orbitalTiltY = Math.toRadians((if (i < 2) 30.0 else -30.0) + (i * 15.0)).toFloat()

        // 3. Electron Moving (Perlita dando vueltas)
        val electronPhase = (timeMs / orbitalPeriods[i]) * 2 * PI.toFloat() // Posición en la órbita
        // Local a orbital plane
        var eLx = orbitR * cos(electronPhase)
        var eLy = 0f
        var eLz = orbitR * sin(electronPhase)
        // Tilted to global space
        val eTyY = eLy * cos(orbitalTiltX) - eLz * sin(orbitalTiltX)
        val eTyZ = eLy * sin(orbitalTiltX) + eLz * cos(orbitalTiltX)
        eLx = eLx * cos(orbitalTiltY) - eTyZ * sin(orbitalTiltY)
        eLy = eTyY
        eLz = eLx * sin(orbitalTiltY) + eTyZ * cos(orbitalTiltY)
        // Global rotation
        val eRyX = eLx * cos(rY) - eLz * sin(rY)
        val eRyZ = eLx * sin(rY) + eLz * cos(rY)
        val eFy = eLy * cos(rX) - eRyZ * sin(rX)
        val eFz = eLy * sin(rX) + eRyZ * cos(rX)
        // Perspectiva
        val persE = persCenterZ / (persCenterZ - eFz)
        atomElements.add(AtomDrawable.Electron(cx + eRyX * persE, cy + eFy * persE, eFz, electronRadius))
    }

    // Dibujar todos los elementos ordenados por profundidad (z)
    atomElements.sortedBy { it.z }.forEach { element ->
        when (element) {
            is AtomDrawable.Line -> canvas.drawLine(element.x1, element.y1, element.x2, element.y2, paints.atomEdge)
            is AtomDrawable.Electron -> canvas.drawCircle(element.x, element.y, element.radius, paints.electronPaint)
        }
    }
}

private fun drawParticles(canvas: Canvas, cx: Float, cy: Float, r: Float, rotX: Float, rotY: Float, particles: List<Particle3D>, time: Long, density: Float, paints: OrbPaints, dark: Boolean) {
    val rY = Math.toRadians(rotY.toDouble()).toFloat()
    val rX = Math.toRadians(rotX.toDouble()).toFloat()
    particles.forEach { p ->
        val phase = (time / p.period) * 2 * PI.toFloat() + p.phaseOffset
        val lx = p.localX + r * 0.05f * sin(phase)
        val ly = p.localY + r * 0.05f * cos(phase)
        val ryX = lx * cos(rY) - p.localZ * sin(rY)
        val ryZ = lx * sin(rY) + p.localZ * cos(rY)
        val fY = ly * cos(rX) - ryZ * sin(rX)
        val fZ = ly * sin(rX) + ryZ * cos(rX)
        val pers = (r * 2.5f) / (r * 2.5f - fZ)
        val ci = (((p.localX * 7 + p.localY * 13).toInt() % geminiColors.size) + geminiColors.size) % geminiColors.size
        paints.particle.color = geminiColors[ci]
        paints.particle.alpha = 200
        canvas.drawCircle(cx + ryX * pers, cy + fY * pers, p.size, paints.particle)
    }
}