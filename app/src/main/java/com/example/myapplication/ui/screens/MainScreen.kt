package com.example.myapplication.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.core.voice.JarvisState
import java.util.Calendar
import com.example.myapplication.ui.*
import com.example.myapplication.viewmodel.JarPhase
import com.example.myapplication.viewmodel.JarVm
import com.example.myapplication.ui.theme.LocalNexusColors
import com.example.myapplication.ui.theme.NexusColors
import com.example.myapplication.viewmodel.JarState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import com.example.myapplication.utils.SettingsManager

enum class Screen { HOME, EXPLORE, HISTORY, SETTINGS }

@Composable
fun MainScreen(
    vm: JarVm,
    onMicClick: () -> Unit,
    onStopListening: () -> Unit
) {
    val state by vm.state.collectAsState()
    val barState = rememberListeningBarState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val isListening = state.phase == JarPhase.LISTENING
    val isSpeaking = state.phase == JarPhase.SPEAKING
    val isThinking = state.phase == JarPhase.THINKING
    val isIdle = state.phase == JarPhase.WAITING_WAKEWORD || state.phase == JarPhase.INTRO

    val isSystemActive = isListening || isSpeaking || isThinking
    val nexusColors = LocalNexusColors.current

    var currentScreen by remember { mutableStateOf(Screen.HOME) }
    var orbSize by remember { mutableIntStateOf(SettingsManager.getOrbSize(context)) }

    LaunchedEffect(state.orbRms) {
        barState.animateWithEnergy(state.orbRms)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(300.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            nexusColors.orbGlow.copy(alpha = 0.4f),
                            nexusColors.orbGlow.copy(alpha = 0.2f),
                            nexusColors.accentCyan.copy(alpha = 0.1f),
                            Color.Transparent
                        ),
                        radius = 1.5f
                    )
                )
        )

        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                fadeIn(animationSpec = tween(300)) togetherWith
                        fadeOut(animationSpec = tween(300))
            },
            modifier = Modifier.fillMaxSize(),
            label = "screenTransition"
        ) { screen ->
            when (screen) {
                Screen.HOME -> {
                    HomeContent(
                        state = state,
                        isSystemActive = isSystemActive,
                        isIdle = isIdle,
                        isListening = isListening,
                        isThinking = isThinking,
                        isSpeaking = isSpeaking,
                        nexusColors = nexusColors,
                        orbSize = orbSize,
                        onMicClick = onMicClick,
                        onStopListening = onStopListening
                    )
                }
                Screen.EXPLORE -> {
                    ExploreScreen()
                }
                Screen.HISTORY -> {
                    HistoryScreen()
                }
                Screen.SETTINGS -> {
                    SettingsScreen(
                        onBackClick = { currentScreen = Screen.HOME },
                        onThemeChanged = { },
                        onOrbSizeChanged = { orbSize = it }
                    )
                }
            }
        }

        // Bottom Navigation Bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
                .width(350.dp)
                .height(76.dp)
                .background(
                    color = nexusColors.navBarBg,
                    shape = CircleShape
                )
        ) {
//            ListeningBar(
//                modifier = Modifier.matchParentSize().clip(CircleShape),
//                state = barState,
//                jarvisState = JarvisState.IDLE,
//                barColorMode = BarColorMode.IDLE
//            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavigationButton(
                    icon = Icons.Outlined.Home,
                    isActive = currentScreen == Screen.HOME,
                    onClick = {
                        if (isListening) onStopListening()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentScreen = Screen.HOME
                    }
                )
                NavigationButton(
                    icon = Icons.Outlined.Explore,
                    isActive = currentScreen == Screen.EXPLORE,
                    onClick = {
                        if (isListening) onStopListening()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentScreen = Screen.EXPLORE
                    }
                )
                NavigationButton(
                    icon = Icons.Outlined.History,
                    isActive = currentScreen == Screen.HISTORY,
                    onClick = {
                        if (isListening) onStopListening()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentScreen = Screen.HISTORY
                    }
                )
                NavigationButton(
                    icon = Icons.Outlined.Settings,
                    isActive = currentScreen == Screen.SETTINGS,
                    onClick = {
                        if (isListening) onStopListening()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentScreen = Screen.SETTINGS
                    }
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    state: JarState,
    isSystemActive: Boolean, isIdle: Boolean,
    isListening: Boolean, isThinking: Boolean, isSpeaking: Boolean,
    nexusColors: NexusColors,
    orbSize: Int,
    onMicClick: () -> Unit, onStopListening: () -> Unit
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Buenos días"
            hour < 18 -> "Buenas tardes"
            else -> "Buenas noches"
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 5.dp, bottom = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isIdle) {
                Text(
                    text = greeting,
                    color = nexusColors.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "¿En qué puedo ayudarte?",
                    color = nexusColors.textSecondary,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(32.dp))
            }

            AnimatedContent(
                targetState = state.phase,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) + slideInVertically { it } togetherWith
                            fadeOut(animationSpec = tween(300)) + slideOutVertically { -it }
                },
                modifier = Modifier.padding(bottom = if (isIdle) 0.dp else 24.dp)
            ) { phase ->
                val text = when (phase) {
                    JarPhase.WAITING_WAKEWORD -> "Da clic en el micrófono para comenzar"
                    JarPhase.INTRO -> "Hola, ¿en qué puedo ayudarte hoy?"
                    JarPhase.LISTENING -> "Di hey Nexus para comenzar"
                    JarPhase.THINKING -> "Pensando..."
                    JarPhase.SPEAKING -> state.transcription.ifEmpty { "Hablando..." }
                    else -> ""
                }
                Box(
                    modifier = Modifier
                        .background(
                            color = nexusColors.cardBg,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .border(1.dp, nexusColors.cardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = text,
                        color = nexusColors.textPrimary,
                        fontSize = if (isIdle) 20.sp else 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            JarvisOrb(
                modifier = Modifier.size((540 * orbSize / 100).dp),
                energy = state.orbRms,
                showLightCore = true,
                showParticles = true
            )

        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 140.dp)
                .wrapContentWidth()
                .height(58.dp)
                .background(
                    color = nexusColors.micBg,
                    shape = CircleShape
                )
                .border(
                    width = 1.dp,
                    color = if (isSystemActive) nexusColors.micIconActive.copy(alpha = 0.2f) else nexusColors.cardBorder,
                    shape = CircleShape
                )
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    if (isListening) onStopListening() else onMicClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = "Mic",
                    modifier = Modifier.size(24.dp),
                    tint = if (isSystemActive) nexusColors.micIconActive else nexusColors.micIconInactive
                )

                MovingGlowLine(isSystemActive = isSystemActive)

                Text(
                    text = when {
                        isListening -> "ESCUCHANDO"
                        isThinking -> "PENSANDO"
                        isSpeaking -> "HABLANDO"
                        else -> "NEXUS LISTO"
                    },
                    color = if (isSystemActive) nexusColors.micIconActive else nexusColors.micIconInactive,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }
}

@Composable
private fun SuggestionChip(text: String, nexusColors: NexusColors) {
    Text(
        text = text,
        color = nexusColors.textSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .background(
                color = nexusColors.cardBg,
                shape = RoundedCornerShape(20.dp)
            )
            .border(1.dp, nexusColors.cardBorder, RoundedCornerShape(20.dp))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
private fun PulseWave(modifier: Modifier = Modifier, color: Color) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "phase"
    )
    Canvas(modifier = modifier) {
        val barCount = 5
        val barWidth = size.width / (barCount * 2.5f)
        val maxH = size.height * 0.65f
        val paint = android.graphics.Paint().apply {
            this.color = android.graphics.Color.argb(180, (color.red * 255).toInt(), (color.green * 255).toInt(), (color.blue * 255).toInt())
            style = android.graphics.Paint.Style.FILL
        }
        drawIntoCanvas { canvas ->
            for (i in 0 until barCount) {
                val x = barWidth + i * barWidth * 2.2f
                val h = maxH * (0.25f + 0.75f * ((kotlin.math.sin((phase + i * 0.9f).toDouble()).toFloat() + 1f) / 2f))
                val top = (size.height - h) / 2f
                canvas.nativeCanvas.drawRoundRect(
                    android.graphics.RectF(x - barWidth / 2f, top, x + barWidth / 2f, top + h),
                    barWidth / 3f, barWidth / 3f, paint
                )
            }
        }
    }
}

@Composable
private fun MovingGlowLine(isSystemActive: Boolean) {
    val density = LocalDensity.current
    val nexusColors = LocalNexusColors.current

    val containerWidthPx = with(density) { 70.dp.toPx() }
    val lineWidthPx = with(density) { 28.dp.toPx() }

    val infiniteTransition = rememberInfiniteTransition(label = "line_movement")
    val travelFraction by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fraction"
    )

    val lineColor = if (isSystemActive) nexusColors.micIconActive else nexusColors.micIconActive.copy(alpha = 0.25f)
    val trackColor = if (isSystemActive) nexusColors.micIconActive.copy(alpha = 0.12f) else nexusColors.cardBorder

    Box(
        modifier = Modifier
            .width(70.dp)
            .height(16.dp)
            .clipToBounds(),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(color = trackColor, shape = CircleShape)
        )

        Box(
            modifier = Modifier
                .width(28.dp)
                .height(5.dp)
                .graphicsLayer {
                    translationX = -lineWidthPx + (containerWidthPx + lineWidthPx) * travelFraction
                }
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.5f),
                            lineColor,
                            lineColor.copy(alpha = 0.5f)
                        )
                    ),
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun NavigationButton(icon: ImageVector, isActive: Boolean, onClick: () -> Unit) {
    val nexusColors = LocalNexusColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(58.dp)
            .then(
                if (isActive) {
                    Modifier
                        .drawBehind {
                            drawCircle(
                                color = nexusColors.navButtonActive.copy(alpha = 0.25f),
                                radius = size.maxDimension / 1.7f
                            )
                        }
                        .background(
                            color = nexusColors.navButtonActive,
                            shape = CircleShape
                        )
                } else {
                    Modifier
                }
            )
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onClick() }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = if (isActive) nexusColors.navBarBg else nexusColors.micIconInactive
        )
    }
}
