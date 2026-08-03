package com.example.myapplication


import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.activity.LoginActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.myapplication.ui.NexusBackground
import com.example.myapplication.ui.JarvisOrb
import com.example.myapplication.ui.orbs.ThinkingOrbs
import com.example.myapplication.ui.orbs.core.OrbState
//import com.example.myapplication.ui.JarvisOrb
import com.example.myapplication.ui.theme.LocalNexusColors
import com.example.myapplication.ui.theme.NexusTheme

class MainActivity : ComponentActivity() {

    override fun onResume() {
        super.onResume()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            NexusTheme {
                var energy by remember { mutableFloatStateOf(0f) }

                val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                val pulseValue by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 8f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(3000, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    )
                )

                LaunchedEffect(pulseValue) {
                    energy = pulseValue
                }

                MainComposeScreen(energy = energy)
            }
        }

    }

}

@Composable
fun MainComposeScreen(energy: Float) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val nexusColors = LocalNexusColors.current
    var isTransitioning by remember { mutableStateOf(false) }
    val animScale = remember { Animatable(1f) }
    val animAlpha = remember { Animatable(0f) }
    val skyBlue = Color(0xFF64B5F6)

    val infiniteTransition = rememberInfiniteTransition(label = "neon")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "rotation"
    )

    // Ring progress animation (se activa al presionar)
    val ringProgress = remember { Animatable(0f) }
    var isPressed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        animAlpha.animateTo(1f, tween(1500))
    }

    var started by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (started) {
                isTransitioning = false
                ringProgress.snapTo(0f)
                animAlpha.snapTo(1f)
                animScale.snapTo(1f)
            }
            started = true
        }
    }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            ringProgress.snapTo(0f)
            ringProgress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
            isTransitioning = true
            context.startActivity(Intent(context, LoginActivity::class.java))
        } else {
            ringProgress.snapTo(0f)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        NexusBackground()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(WindowInsets.systemBars.asPaddingValues())
        ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
//            ThinkingOrbs(
//                state = OrbState.WORKING,
//                size = 300.dp,
//                modifier = Modifier
//                    .scale(animScale.value)
//                    .alpha(if (isTransitioning) 0f else animAlpha.value)
//            )
            JarvisOrb(
                modifier = Modifier
                    .size(430.dp)
                    .scale(animScale.value)
                    .alpha(if (isTransitioning) 0f else animAlpha.value),
                energy = energy
            )

            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "NEXUS",
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold,
                color = nexusColors.textPrimary,
                letterSpacing = 4.sp,
                modifier = Modifier
                    .alpha(if (isTransitioning) 0f else animAlpha.value)
            )
            Text(
                text = "Tu asistente de voz inteligente",
                fontSize = 20.sp,
                color = nexusColors.textSecondary,
                modifier = Modifier
                    .alpha(if (isTransitioning) 0f else animAlpha.value)
            )

            Spacer(modifier = Modifier.height(48.dp))

            // --- BOTÓN CIRCULAR CON ANILLO CELESTE POR FUERA ---
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(84.dp)
                    .alpha(if (isTransitioning) 0f else animAlpha.value)
            ) {
                Canvas(modifier = Modifier.size(84.dp)) {
                    val sweepAngle = if (isPressed) ringProgress.value * 360f else 90f
                    drawArc(
                        color = skyBlue,
                        startAngle = rotation,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                        size = androidx.compose.ui.geometry.Size(
                            size.width - 2.dp.toPx(),
                            size.height - 2.dp.toPx()
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(nexusColors.buttonInner)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isPressed = true
                                waitForUpOrCancellation()
                                isPressed = false
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Comenzar",
                        tint = nexusColors.textOnPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (isPressed) "Mantén presionado..." else "Mantén para iniciar",
                fontSize = 14.sp,
                color = nexusColors.textTertiary,
                modifier = Modifier.alpha(if (isTransitioning) 0f else animAlpha.value)
            )
        }
        }

    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070B2C)
@Composable
fun MainPreview() {
    MainComposeScreen(energy = 4f)
}
//fun Modifier.glowingRoundedRect(
//    rotation: Float,
//    energy: Float = 1f,
//    cornerRadius: androidx.compose.ui.unit.Dp = 24.dp,
//    strokeWidthOuter: androidx.compose.ui.unit.Dp = 16.dp,
//    strokeWidthInner: androidx.compose.ui.unit.Dp = 8.dp,
//    blurOuter: Float = 20f,
//    blurInner: Float = 10f
//): Modifier = this.drawWithContent {
//    drawContent()
//    drawIntoCanvas { canvas ->
//        val center = size.center
//        val cornerPx = cornerRadius.toPx()
//
//        val gradientColors = intArrayOf(
//            android.graphics.Color.parseColor("#FF00DAF3"),
//            android.graphics.Color.parseColor("#FF0077FF"),
//            android.graphics.Color.parseColor("#FF00DAF3"),
//            android.graphics.Color.parseColor("#FF1A214D"),
//            android.graphics.Color.parseColor("#FF00DAF3"),
//
//
//        )
//        // Inner glow — rota en sentido contrario, más rápido (igual que ListeningBarView)
//        val shaderInner = android.graphics.SweepGradient(
//            center.x, center.y, gradientColors, null
//        )
//        val matrixInner = android.graphics.Matrix().apply {
//            postRotate(rotation * 2f, center.x, center.y)
//        }
//        shaderInner.setLocalMatrix(matrixInner)
//
//        val rect = android.graphics.RectF(0f, 0f, size.width, size.height)
//
//        val paintInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
//            shader = shaderInner
//            style = Paint.Style.STROKE
//            strokeWidth = strokeWidthInner.toPx()
//            maskFilter = BlurMaskFilter(blurInner, BlurMaskFilter.Blur.NORMAL)
//            alpha = (200 + (energy * 40)).toInt().coerceIn(0, 255)
//        }
//        canvas.nativeCanvas.drawRoundRect(rect, cornerPx, cornerPx, paintInner)
//    }
//}