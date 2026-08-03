package com.example.myapplication.ui

import MusicResultCard
import android.content.Context
import kotlinx.coroutines.delay
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.Html
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.myapplication.ui.orbs.ThinkingOrbs
import com.example.myapplication.ui.orbs.core.OrbState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.myapplication.activity.ActionExecutor
import com.example.myapplication.core.voice.JarvisState
import com.example.myapplication.data.ChatMessageEntity
import com.example.myapplication.data.ChatRepository
import com.example.myapplication.ui.theme.LocalNexusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.URL
import android.graphics.RectF as AndroidRectF
import android.graphics.Paint as AndroidPaint
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import android.widget.TextView
import android.text.method.LinkMovementMethod
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.PI
import kotlin.math.sin

// ─── COLORES (obtener del tema) ──────────────────────────────────────────

// ─── MODELOS ──────────────────────────────────────────────────────────────
enum class Sender { USER, ASSISTANT }

data class Message(
    val id: Int,
    val text: String,
    val sender: Sender,
    val time: String
)

// ─── ESTADO OBSERVABLE ──────────────────────────────────────────────────
class JarvisOverlayUiState {
    var jarvisState         by mutableStateOf(JarvisState.IDLE)
    var labelText           by mutableStateOf("NEXUS")
    var labelColor          by mutableStateOf(android.graphics.Color.WHITE)
    var showPanel           by mutableStateOf(false)
    var transcription       by mutableStateOf("")
    var imageUrls           by mutableStateOf<List<String>>(emptyList())
    var sourceUrls          by mutableStateOf<List<String>>(emptyList())
    var showPause           by mutableStateOf(false)
    var showWave            by mutableStateOf(false)
    var typewriterText      by mutableStateOf("")
    var fullHtmlText        by mutableStateOf("")
    var processingSteps     by mutableStateOf<List<ProcessingStep>>(emptyList())
    var userTranscription   by mutableStateOf("")
    var pendingWhatsappContact by mutableStateOf("")
    var pendingWhatsappMessage by mutableStateOf("")
    var showWhatsappPreview by mutableStateOf(false)

    var barColors           by mutableStateOf(BarColorMode.IDLE)
    var serverProcessing    by mutableStateOf(false)

    // MÚSICA
    var showMusicResult     by mutableStateOf(false)
    var musicTitle          by mutableStateOf("")
    var musicArtist         by mutableStateOf("")
    var musicAlbum          by mutableStateOf("")
    var musicGenre          by mutableStateOf("")
    var musicDurationMs     by mutableStateOf(0L)
    var musicCoverUrl       by mutableStateOf("")
    var musicExternalUrls   by mutableStateOf<List<String>>(emptyList())
    var spotifyCoverUri     by mutableStateOf("")
    var showConversation    by mutableStateOf(false)
    var modoVisualActivo: Boolean = false

    var isRecognizingMusic by mutableStateOf(false)
    var musicRecognitionProgress by mutableStateOf(0f) // 0..1

    var showCompactOrb by mutableStateOf(false)
}


// ─── PROCESAMIENTO DE PASOS ─────────────────────────────────────────────
enum class StepStatus { DONE, ACTIVE, PENDING }

data class ProcessingStep(
    val text: String,
    val status: StepStatus
)

// ─── PANEL DE RECONOCIMIENTO DE MÚSICA (VERSIÓN ÚNICA Y MEJORADA) ──────
/**
 * Panel que se muestra durante el reconocimiento de música o cuando se ha identificado una canción.
 * Muestra una animación de escucha o la tarjeta con los resultados mejorados (botones de colores).
 */
@Composable
fun MusicRecognitionPanel(uiState: JarvisOverlayUiState) {
    val nexusColors = LocalNexusColors.current
    val context = LocalContext.current

    if (uiState.isRecognizingMusic) {
        // --- PANEL DE GRABACIÓN ---
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .padding(8.dp)
            ) {
//                JarvisOrb(
//                    modifier = Modifier.fillMaxSize(),
//                    energy = 0.7f + 0.3f * sin(uiState.musicRecognitionProgress * 2 * PI.toFloat()),
//                    showLightCore = true,
//                    showParticles = true
//                )
                ThinkingOrbs(
                    state = OrbState.LISTENING,
                    modifier = Modifier.fillMaxSize()
                )

            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "🎵 Escuchando...",
                color = nexusColors.accentCyan,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = uiState.musicRecognitionProgress,
                color = nexusColors.accentCyan,
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${(uiState.musicRecognitionProgress * 10).toInt()}s / 10s",
                color = nexusColors.textSecondary,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Acerca el dispositivo a la fuente de sonido",
                color = nexusColors.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    } else if (uiState.showMusicResult && uiState.musicTitle.isNotBlank()) {
        // --- RESULTADO: TARJETA CON BOTONES DE COLOR ---
        MusicResultCard(
            title = uiState.musicTitle,
            artist = uiState.musicArtist,
            album = uiState.musicAlbum,
            coverUrl = uiState.musicCoverUrl,
            genre = uiState.musicGenre,
            durationMs = uiState.musicDurationMs,
            externalUrls = uiState.musicExternalUrls,
            onLinkClick = { url ->
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) { }
            }
        )
    }
}

// ─── TARJETA DE RESULTADO CON BOTONES DE COLOR (VERSIÓN ÚNICA) ──────────
/**
 * Tarjeta que muestra la información completa de una canción identificada,
 * incluyendo portada, título, artista, álbum, género, duración y botones
 * para abrir en Spotify, YouTube, Apple Music o Deezer con colores distintivos.
 */
@Composable
fun MusicResultCard(
    title: String,
    artist: String,
    album: String,
    coverUrl: String,
    genre: String,
    durationMs: Long,
    externalUrls: List<String>,
    onLinkClick: (String) -> Unit
) {
    val nexusColors = LocalNexusColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .animateContentSize(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = nexusColors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Título de la sección
            Text(
                text = "🎵 Canción identificada",
                color = nexusColors.accentCyan,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Fila superior: portada + información
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Portada circular
                if (coverUrl.isNotBlank()) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = "Portada",
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(nexusColors.bubbleUser),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(nexusColors.bubbleUser),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = "Música",
                            tint = nexusColors.accentCyan,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Información
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = artist,
                        color = nexusColors.textSecondary,
                        fontSize = 16.sp,
                        maxLines = 1
                    )
                    if (album.isNotBlank()) {
                        Text(
                            text = "📀 $album",
                            color = nexusColors.textTertiary,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                    if (genre.isNotBlank()) {
                        Text(
                            text = "🎵 $genre",
                            color = nexusColors.textTertiary,
                            fontSize = 14.sp
                        )
                    }
                    if (durationMs > 0) {
                        val minutes = durationMs / 60000
                        val seconds = (durationMs % 60000) / 1000
                        Text(
                            text = "⏱️ $minutes:${String.format("%02d", seconds)}",
                            color = nexusColors.textTertiary,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            // Botones de enlaces (con colores y emojis)
            if (externalUrls.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Divider(
                    color = nexusColors.bubbleUser,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                Text(
                    text = "▶️ Escuchar en:",
                    color = nexusColors.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                )

                // Fila de botones
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    externalUrls.forEach { url ->
                        val (label, icon, color) = when {
                            url.contains("spotify") -> Triple("Spotify", "🟢", Color(0xFF1DB954))
                            url.contains("youtube") -> Triple("YouTube", "🔴", Color(0xFFFF0000))
                            url.contains("apple") -> Triple("Apple Music", "🔵", Color(0xFFFA243C))
                            url.contains("deezer") -> Triple("Deezer", "🟣", Color(0xFFA238FF))
                            else -> Triple("Abrir", "🔗", nexusColors.accentCyan)
                        }
                        Button(
                            onClick = { onLinkClick(url) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = color.copy(alpha = 0.15f),
                                contentColor = color
                            ),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 2.dp
                            )
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = icon, fontSize = 16.sp)
                                Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─── PROCESAMIENTO DE PASOS ───────────────────────────────────────────────
@Composable
fun ProcessingStepsList(steps: List<ProcessingStep>) {
    val nexusColors = LocalNexusColors.current
    val colorDone    = nexusColors.success
    val colorActive  = nexusColors.accentCyan
    val colorPending = nexusColors.chipBg
    val colorLine    = nexusColors.chipBg

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 20.dp)) {
        Text(
            text = when {
                steps.any { it.status == StepStatus.ACTIVE } -> "PROCESANDO"
                steps.all { it.status == StepStatus.DONE }   -> "COMPLETADO"
                else -> "PREPARANDO"
            },
            color         = colorActive,
            fontSize      = 10.sp,
            fontWeight    = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            modifier      = Modifier.padding(bottom = 10.dp)
        )

        steps.forEachIndexed { index, step ->
            val isLast = index == steps.lastIndex
            var visible by remember(step.text) { mutableStateOf(false) }

            LaunchedEffect(step.text) {
                delay(index * 120L)
                visible = true
            }

            AnimatedVisibility(
                visible = visible,
                enter   = fadeIn(tween(300)) + slideInVertically(
                    animationSpec  = tween(300, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 2 }
                )
            ) {
                Row(
                    modifier          = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier            = Modifier.padding(start = 10.dp)
                    ) {
                        StepDot(
                            status       = step.status,
                            colorDone    = colorDone,
                            colorActive  = colorActive,
                            colorPending = colorPending
                        )
                        if (!isLast) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(colorLine)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text       = step.text,
                        color      = when (step.status) {
                            StepStatus.DONE    -> nexusColors.textTertiary
                            StepStatus.ACTIVE  -> nexusColors.textPrimary
                            StepStatus.PENDING -> nexusColors.bubbleAssistant
                        },
                        fontSize   = 13.sp,
                        fontWeight = if (step.status == StepStatus.ACTIVE) FontWeight.Medium else FontWeight.Normal,
                        modifier   = Modifier.padding(top = 3.dp, bottom = if (!isLast) 12.dp else 0.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepDot(
    status: StepStatus,
    colorDone: Color,
    colorActive: Color,
    colorPending: Color
) {
    val nexusColors = LocalNexusColors.current
    when (status) {
        StepStatus.DONE -> {
            Box(
                modifier         = Modifier.size(14.dp).clip(CircleShape).background(colorDone),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", fontSize = 8.sp, color = nexusColors.background, fontWeight = FontWeight.Bold)
            }
        }
        StepStatus.ACTIVE -> {
            val infiniteTransition = rememberInfiniteTransition(label = "pulse")
            val scale by infiniteTransition.animateFloat(
                initialValue  = 0.85f,
                targetValue   = 1.15f,
                animationSpec = infiniteRepeatable(tween(600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label         = "scale"
            )
            val alpha by infiniteTransition.animateFloat(
                initialValue  = 0.3f,
                targetValue   = 1f,
                animationSpec = infiniteRepeatable(tween(400, easing = LinearEasing), RepeatMode.Reverse),
                label         = "alpha"
            )
            Box(
                modifier         = Modifier.size(14.dp).scale(scale).clip(CircleShape).background(colorActive),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(5.dp).clip(CircleShape)
                        .background(nexusColors.background.copy(alpha = alpha))
                )
            }
        }
        StepStatus.PENDING -> {
            Box(
                modifier = Modifier.size(14.dp).clip(CircleShape).background(colorPending)
            )
        }
    }
}

// ─── TRANSCRIPCIÓN ANIMADA ───────────────────────────────────────────────
@Composable
fun TranscripcionAnimada(
    texto: String,
    color: Color,
    escuchando: Boolean,
    fontSize: androidx.compose.ui.unit.TextUnit = 17.sp,
    modifier: Modifier = Modifier
) {
    var textoMostrado by remember { mutableStateOf("") }
    var resetKey by remember { mutableStateOf(0) }

    LaunchedEffect(texto) {
        when {
            texto.isEmpty() -> {
                textoMostrado = ""
            }
            texto.startsWith(textoMostrado) -> {
                var i = textoMostrado.length
                while (i < texto.length && isActive) {
                    i++
                    textoMostrado = texto.substring(0, i)
                    delay(40)
                }
            }
            else -> {
                resetKey++
                textoMostrado = texto
            }
        }
    }

    var cursorVisible by remember { mutableStateOf(true) }
    LaunchedEffect(escuchando) {
        if (escuchando) {
            while (isActive) {
                cursorVisible = !cursorVisible
                delay(500)
            }
        } else {
            cursorVisible = false
        }
    }

    val estadoAnimacion = remember(resetKey, textoMostrado) { Pair(resetKey, textoMostrado) }

    Crossfade(
        targetState = estadoAnimacion,
        animationSpec = tween(220),
        modifier = modifier,
        label = "transcripcionResetFade"
    ) { (_, textoParaAnimar) ->
        val cursor = if (escuchando && cursorVisible) "▎" else ""
        Text(
            text = textoParaAnimar + cursor,
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ─── CONTENIDO PRINCIPAL DEL OVERLAY ──────────────────────────────────────
@Composable
fun JarvisOverlayContent(
    uiState: JarvisOverlayUiState,
    barState: ListeningBarState,
    chatRepository: ChatRepository? = null,
    onMicClick: () -> Unit,
    onPauseClick: () -> Unit,
    onBackgroundClick: () -> Unit,
    onOrbClick: () -> Unit,
    onSendMessage: (String) -> Unit,
    onPanelTouch: () -> Unit = {}
) {
    val nexusColors = LocalNexusColors.current
    var inputText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val isActive = uiState.jarvisState != JarvisState.IDLE

    val orbExpansionProgress by animateFloatAsState(
        targetValue = when {
            uiState.jarvisState == JarvisState.IDLE -> 0f
            uiState.jarvisState == JarvisState.THINKING -> 1f
            uiState.jarvisState == JarvisState.LISTENING -> 0.6f
            uiState.jarvisState == JarvisState.SPEAKING -> 0.4f
            else -> 0f
        },
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "orbExpansion"
    )

    // Barra se desliza a la derecha en modo compacto (escribir/enviar), solo queda el orbe pequeño
    val compactProgress by animateFloatAsState(
        targetValue = if (uiState.showCompactOrb) 1f else 0f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "compactBar"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Capa de fondo transparente — solo captura clics fuera del panel y la barra
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    onClick = {
                        if (uiState.showConversation) {
                            uiState.showConversation = false
                        } else {
                            onBackgroundClick()
                        }
                    },
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                )
        )

        // ─── PANTALLA DE CONVERSACIÓN ───
        AnimatedVisibility(
            visible = uiState.showConversation,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 40.dp),
                color = nexusColors.background,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                chatRepository?.let { repo ->
                    ConversationViewInsideOverlay(
                        uiState = uiState,
                        chatRepository = repo,
                        onBackClose = { uiState.showConversation = false },
                        onMicClick = onMicClick,
                        onPauseClick = onPauseClick,
                        onSendMessage = onSendMessage
                    )
                }
            }
        }

        // ─── PANEL DE RESULTADOS ───
        AnimatedVisibility(
            visible = !uiState.showConversation && uiState.showPanel &&
                    uiState.jarvisState != JarvisState.LISTENING &&
                    (uiState.processingSteps.isNotEmpty() ||
                            uiState.showMusicResult ||
                            uiState.showWhatsappPreview ||
                            uiState.fullHtmlText.isNotBlank()),
            enter = fadeIn(tween(350)) + slideInVertically(
                animationSpec = tween(450, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ),
            exit = fadeOut(tween(200)) + slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .wrapContentHeight()
                .padding(bottom = if (isActive) 200.dp else 9.dp)
                .align(Alignment.BottomCenter)
        ) {
            ResultsPanel(uiState = uiState, onPanelTouch = onPanelTouch)
        }

        // ─── ORBE INMERSIVO (capa expandida sobre la barra) ───
        AnimatedVisibility(
            visible = !uiState.showConversation && isActive && !uiState.showCompactOrb,
            enter = fadeIn(tween(400)),
            exit = fadeOut(tween(400)),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                val orbSize by animateDpAsState(
                    targetValue = 60.dp + (orbExpansionProgress * 120).dp,
                    animationSpec = tween(700, easing = FastOutSlowInEasing),
                    label = "orbSize"
                )
                val orbOffsetY by animateDpAsState(
                    targetValue = 32.dp + (orbExpansionProgress * (-120f)).dp,
                    animationSpec = tween(700, easing = FastOutSlowInEasing),
                    label = "orbOffset"
                )
                Box(
                    modifier = Modifier
                        .size(orbSize)
                        .graphicsLayer {
                            translationY = orbOffsetY.toPx()
                        }
                ) {
                    ThinkingOrbs(
                        state = uiState.jarvisState.toOrbState(),
                        size = orbSize,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // ─── ORBE PEQUEÑO (modo compacto: solo orbe, barra deslizada) ───
        if (compactProgress > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
                    .size(60.dp)
                    .graphicsLayer {
                        alpha = compactProgress
                        scaleX = 0.85f + 0.15f * compactProgress
                        scaleY = 0.85f + 0.15f * compactProgress
                    }
            ) {
                ThinkingOrbs(
                    state = uiState.jarvisState.toOrbState(),
                    size = 60.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // ─── BARRA INFERIOR UNIFICADA (se desliza a la derecha al escribir/enviar) ───
        UnifiedNexusBottomBar(
            uiState = uiState,
            barState = barState,
            inputText = inputText,
            onInputChange = { inputText = it },
            onMicClick = onMicClick,
            onPauseClick = onPauseClick,
            onOrbClick = onOrbClick,
            onSendClick = {
                if (inputText.isNotBlank()) {
                    onSendMessage(inputText)
                    inputText = ""
                }
            },
            onConversationToggle = {
                uiState.showConversation = !uiState.showConversation
                if (uiState.showConversation) {
                    uiState.showPanel = true
                }
            },
            minimalMode = isActive,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = compactProgress * 1.2f * size.width
                    alpha = 1f - compactProgress
                }
        )
    }
}

// ─── BARRA INFERIOR UNIFICADA ──────────────────────────────────────────
@Composable
fun UnifiedNexusBottomBar(
    uiState: JarvisOverlayUiState,
    barState: ListeningBarState,
    inputText: String,
    onInputChange: (String) -> Unit,
    onMicClick: () -> Unit,
    onPauseClick: () -> Unit,
    onOrbClick: () -> Unit,
    onSendClick: () -> Unit,
    onConversationToggle: () -> Unit,
    minimalMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val nexusColors = LocalNexusColors.current
    val isConversationMode = uiState.showConversation

    val barHeight         = if (minimalMode) 80.dp else 100.dp
    val orbSize           = if (minimalMode) 50.dp else 44.dp
    val campoAltura       = 60.dp
    val iconSize          = if (minimalMode) 22.dp else 26.dp
    val paddingHorizontal = 20.dp
    val borderRadius      = 20.dp
    val spacingEntreItems = if (minimalMode) 10.dp else 15.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .padding(horizontal = 0.dp, vertical = 5.dp)
            .offset(y = barHeight / 2 - 10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(borderRadius))
        ) {
            ListeningBar(
                modifier = Modifier.fillMaxSize(),
                state = barState,
                jarvisState = uiState.jarvisState,
                barColorMode = uiState.barColors
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = paddingHorizontal)
                .offset(y = (-10).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacingEntreItems)
        ) {
//            // Orbe (se atenúa ligeramente en modo inmersivo)
//            val orbAlpha by animateFloatAsState(
//                targetValue = if (minimalMode) 0.7f else 1f,
//                animationSpec = tween(500),
//                label = "orbAlpha"
//            )
//            Box(
//                modifier = Modifier
//                    .size(orbSize)
//                    .graphicsLayer { alpha = orbAlpha }
//                    .clickable(
//                        indication = null,
//                        interactionSource = remember { MutableInteractionSource() }
//                    ) {
//                        if (uiState.jarvisState == JarvisState.IDLE) {
//                            onOrbClick()
//                        }
//                    }
//            ) {
//                ThinkingOrbs(
//                    state = uiState.jarvisState.toOrbState(),
//                    size = orbSize,
//                    modifier = Modifier.fillMaxSize()
//                )
//            }

            if (isConversationMode) {
                // Input para modo conversación
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(campoAltura)
                        .background(
                            nexusColors.bubbleUser.copy(alpha = 0.6f),
                            RoundedCornerShape(24.dp)
                        )
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        textStyle = TextStyle(
                            color = nexusColors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(nexusColors.accentCyan),
                        modifier = Modifier.weight(1f),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = "Escribe un mensaje...",
                                        color = nexusColors.textPrimary.copy(alpha = 0.4f),
                                        fontSize = 16.sp
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { onMicClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Micrófono",
                            tint = nexusColors.textPrimary.copy(alpha = 0.7f),
                            modifier = Modifier.size(iconSize)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                if (inputText.isNotBlank()) nexusColors.navButtonActive else nexusColors.chipBg,
                                CircleShape
                            )
                            .clickable(
                                enabled = inputText.isNotBlank(),
                                onClick = onSendClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Enviar",
                            tint = if (inputText.isNotBlank()) Color.White else nexusColors.textPrimary.copy(alpha = 0.3f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                // Modo normal: texto y controles
                val estaPensandoOProcesando = uiState.jarvisState == JarvisState.THINKING ||
                        uiState.serverProcessing
                val estaEscuchando = uiState.jarvisState == JarvisState.LISTENING

                val colorTextoPrincipal by animateColorAsState(
                    targetValue = when {
                        estaPensandoOProcesando -> Color(uiState.labelColor).copy(alpha = 0.4f)
                        estaEscuchando && uiState.userTranscription.isNotBlank() -> Color(uiState.labelColor).copy(alpha = 1.0f)
                        estaEscuchando -> Color(uiState.labelColor).copy(alpha = 0.8f)
                        uiState.jarvisState == JarvisState.IDLE -> Color(uiState.labelColor).copy(alpha = 1.0f)
                        else -> Color(uiState.labelColor).copy(alpha = 1.0f)
                    },
                    animationSpec = tween(400),
                    label = "textoOpaco"
                )

                TranscripcionAnimada(
                    texto = when {
                        uiState.jarvisState == JarvisState.IDLE -> "¿En qué puedo ayudarte?"
                        uiState.jarvisState == JarvisState.LISTENING ->
                            uiState.userTranscription.ifBlank { "Escuchando..." }
                        uiState.jarvisState == JarvisState.THINKING ->
                            uiState.userTranscription.ifBlank { "Pensando..." }
                        uiState.jarvisState == JarvisState.SPEAKING ->
                            uiState.userTranscription.ifBlank { "Hablando..." }
                        else -> "NEXUS"
                    },
                    color = colorTextoPrincipal,
                    escuchando = uiState.jarvisState == JarvisState.LISTENING,
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            if (!isConversationMode) {
                                onConversationToggle()
                            }
                        }
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedVisibility(
                        visible = !minimalMode && uiState.showPause && uiState.jarvisState == JarvisState.SPEAKING
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clickable { onPauseClick() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Pause,
                                contentDescription = "Pausar",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(if (minimalMode) 40.dp else 46.dp)
                            .clickable {
                                if (uiState.jarvisState == JarvisState.LISTENING) {
                                    onPauseClick()
                                } else {
                                    onMicClick()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (uiState.jarvisState) {
                            JarvisState.LISTENING, JarvisState.SPEAKING -> Icon(
                                Icons.Default.Pause,
                                contentDescription = "Pausar",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(if (minimalMode) 22.dp else 26.dp)
                            )
                            else -> Icon(
                                Icons.Default.Mic,
                                contentDescription = "Micrófono",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(if (minimalMode) 22.dp else 26.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = !minimalMode) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    color = if (isConversationMode) {
                                        nexusColors.accentCyan.copy(alpha = 0.3f)
                                    } else {
                                        Color.White.copy(alpha = 0.1f)
                                    }
                                )
                                .clickable { onConversationToggle() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isConversationMode) Icons.Default.Chat else Icons.Default.ChatBubbleOutline,
                                contentDescription = "Conversación",
                                tint = if (isConversationMode) nexusColors.accentCyan else Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─── VISTA DE CONVERSACIÓN ──────────────────────────────────────────────
@Composable
fun ConversationViewInsideOverlay(
    uiState: JarvisOverlayUiState,
    chatRepository: ChatRepository,
    onBackClose: () -> Unit,
    onMicClick: () -> Unit,
    onPauseClick: () -> Unit,
    onSendMessage: (String) -> Unit
) {
    val messagesFlow = chatRepository.getMessagesForSession().collectAsState(initial = emptyList())
    val nexusColors = LocalNexusColors.current
    val roomMessages = messagesFlow.value
    var inputText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    val uiMessages = remember(roomMessages) {
        roomMessages.map { entity ->
            Message(
                id = entity.id.toInt(),
                text = entity.content,
                sender = if (entity.sender == "USER") Sender.USER else Sender.ASSISTANT,
                time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(entity.timestamp))
            )
        }
    }

    Card(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 40.dp)
            .shadow(elevation = 24.dp, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        colors = CardDefaults.cardColors(containerColor = nexusColors.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(nexusColors.bubbleUser)
                        .clickable { onBackClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Cerrar", tint = nexusColors.accentCyan, modifier = Modifier.size(22.dp))
                }
                Text("Conversación", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Box(modifier = Modifier.size(40.dp))
            }

            // Contador de mensajes
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .background(nexusColors.chipBg, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Text("${uiMessages.size} mensajes", color = nexusColors.textTertiary, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Lista de mensajes
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                if (uiMessages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .background(nexusColors.surfaceVariant, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("💬", fontSize = 40.sp)
                                Text("No hay mensajes aún", color = nexusColors.textTertiary, fontSize = 14.sp)
                                Text("Empieza una conversación", color = nexusColors.textSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    items(uiMessages) { msg ->
                        ChatBubbleStyled(message = msg)
                    }
                    if (uiState.jarvisState == JarvisState.THINKING) {
                        item { TypingIndicatorStyled() }
                    }
                }
            }

            // Barra inferior
            ConversationBottomBar(
                inputText = inputText,
                onInputChange = { inputText = it },
                onSendClick = {
                    if (inputText.isNotBlank()) {
                        onSendMessage(inputText)
                        inputText = ""
                    }
                },
                onMicClick = onMicClick,
                onPauseClick = onPauseClick,
                uiState = uiState
            )
        }
    }
}

@Composable
fun ConversationBottomBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onMicClick: () -> Unit,
    onPauseClick: () -> Unit,
    uiState: JarvisOverlayUiState
) {
    val nexusColors = LocalNexusColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(60.dp)
            .background(nexusColors.surfaceVariant, RoundedCornerShape(30.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = inputText,
            onValueChange = onInputChange,
            textStyle = TextStyle(color = nexusColors.textPrimary, fontSize = 15.sp),
            cursorBrush = SolidColor(nexusColors.accentCyan),
            modifier = Modifier.weight(1f).padding(start = 8.dp),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (inputText.isEmpty()) {
                        Text("Escribe un mensaje...", color = nexusColors.textPrimary.copy(alpha = 0.4f), fontSize = 15.sp)
                    }
                    innerTextField()
                }
            }
        )

        if (uiState.jarvisState == JarvisState.LISTENING) {
            IconButton(onClick = onPauseClick) {
                Icon(Icons.Default.Pause, contentDescription = "Pausar", tint = Color.Red)
            }
        }
        IconButton(onClick = onMicClick) {
            Icon(
                Icons.Default.Mic,
                contentDescription = "Micrófono",
                tint = if (uiState.jarvisState == JarvisState.LISTENING) nexusColors.accentCyan else nexusColors.textPrimary
            )
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    if (inputText.isNotBlank()) nexusColors.navButtonActive else nexusColors.bubbleUser,
                    CircleShape
                )
                .clickable(enabled = inputText.isNotBlank(), onClick = onSendClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Send,
                contentDescription = "Enviar",
                tint = if (inputText.isNotBlank()) Color.White else nexusColors.textPrimary.copy(alpha = 0.3f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ─── BURBUJAS DE CHAT ────────────────────────────────────────────────────
@Composable
fun ChatBubbleStyled(message: Message) {
    val nexusColors = LocalNexusColors.current
    val isUser = message.sender == Sender.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .background(
                    if (isUser) nexusColors.bubbleUser else nexusColors.bubbleAssistant
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = if (isUser) "Tú" else "Nexus",
                color = if (isUser) nexusColors.textTertiary else nexusColors.accentCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            if (!isUser && message.text.contains("<")) {
                HtmlText(html = message.text)
            } else {
                Text(
                    text = message.text,
                    color = nexusColors.textPrimary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }

            Text(
                text = message.time,
                color = nexusColors.textSecondary,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun TypingIndicatorStyled() {
    val nexusColors = LocalNexusColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(nexusColors.bubbleAssistant)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(nexusColors.accentCyan.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "◆",
                color = nexusColors.accentCyan,
                fontSize = 14.sp
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { index ->
                val infiniteTransition = rememberInfiniteTransition(label = "dots")
                val alpha by infiniteTransition.animateFloat(
                    initialValue = 0.2f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(600, delayMillis = index * 150, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "dotAlpha"
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(nexusColors.accentCyan.copy(alpha = alpha))
                )
            }
        }
    }
}

// ─── OTROS COMPONENTES DE CHAT ──────────────────────────────────────────
@Composable
fun ChatBubble(message: Message) {
    val nexusColors = LocalNexusColors.current
    val isUser = message.sender == Sender.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .background(if (isUser) nexusColors.bubbleUser else nexusColors.bubbleAssistant)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .widthIn(max = 280.dp)
        ) {
            Text(text = message.text, color = nexusColors.textPrimary, fontSize = 14.sp)
        }
    }
}

@Composable
fun SuggestionChip(text: String, onClick: () -> Unit) {
    val nexusColors = LocalNexusColors.current
    Box(
        modifier = Modifier
            .border(1.dp, nexusColors.chipBorder, RoundedCornerShape(16.dp))
            .background(nexusColors.chipBg, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text = text, color = nexusColors.textPrimary, fontSize = 12.sp)
    }
}

@Composable
fun TypingIndicator() {
    val nexusColors = LocalNexusColors.current
    Row(
        modifier = Modifier.padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(3) { index ->
            val infiniteTransition = rememberInfiniteTransition(label = "dots")
            val alpha by infiniteTransition.animateFloat(
                initialValue = 0.2f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, delayMillis = index * 150, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ), label = "dotAlpha"
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(nexusColors.accentCyan.copy(alpha = alpha))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomInputBar(text: String, onValueChange: (String) -> Unit, onSendClick: () -> Unit) {
    val nexusColors = LocalNexusColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextField(
            value = text,
            onValueChange = onValueChange,
            placeholder = { Text("Escribe un mensaje...", color = nexusColors.textTertiary) },
            modifier = Modifier.weight(1f),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = nexusColors.surface,
                unfocusedContainerColor = nexusColors.surface,
                focusedTextColor = nexusColors.textPrimary,
                unfocusedTextColor = nexusColors.textPrimary,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            shape = RoundedCornerShape(24.dp)
        )
        FloatingActionButton(
            onClick = onSendClick,
            containerColor = nexusColors.bubbleUser,
            contentColor = nexusColors.accentCyan,
            shape = CircleShape,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(Icons.Default.Send, contentDescription = "Enviar")
        }
    }
}

@Composable
private fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

// ─── PANEL DE RESULTADOS ──────────────────────────────────────────────────
@Composable
fun ResultsPanel(uiState: JarvisOverlayUiState, onPanelTouch: () -> Unit = {}) {
    val context = LocalContext.current
    val nexusColors = LocalNexusColors.current

    var feedback by remember(uiState.fullHtmlText) { mutableStateOf<Boolean?>(null) }

    val hayRespuestaFinal = uiState.fullHtmlText.isNotBlank()
    val mostrandoPasos = uiState.processingSteps.isNotEmpty() && !hayRespuestaFinal

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .clickable(
                onClick = onPanelTouch,
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ),
        color = nexusColors.background,
        shape = RoundedCornerShape(
            topStart = 28.dp,
            topEnd = 28.dp,
            bottomStart = 20.dp,
            bottomEnd = 20.dp
        )
    ) {
        Column(
            modifier = Modifier
                .wrapContentHeight()
                .animateContentSize(
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Manija de arrastre superior
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .background(nexusColors.chipBorder, CircleShape)
                )
            }

            // ─── RECONOCIMIENTO DE MÚSICA ──────────────────────────────────
            if (uiState.isRecognizingMusic || uiState.showMusicResult) {
                MusicRecognitionPanel(uiState)
            }

            // ─── PASOS DE PROCESO ───
            if (mostrandoPasos) {
                ProcessingStepsList(steps = uiState.processingSteps)
            }

            // ─── TEXTO HTML ──────────────────────────────────────────────
            if (hayRespuestaFinal) {
                HtmlText(
                    html = uiState.fullHtmlText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .padding(bottom = 16.dp)
                )
            }

            // ─── BARRA DE ACCIONES ────────────────────────────────────────
            if (hayRespuestaFinal) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Copiar
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val text = android.text.Html.fromHtml(
                                uiState.fullHtmlText,
                                android.text.Html.FROM_HTML_MODE_LEGACY
                            ).toString()
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Nexus", text))
                            android.widget.Toast.makeText(context, "Copiado", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "Copiar",
                            tint = nexusColors.textTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Buscar en Google
                    IconButton(
                        onClick = {
                            try {
                                val text = android.text.Html.fromHtml(
                                    uiState.fullHtmlText,
                                    android.text.Html.FROM_HTML_MODE_LEGACY
                                ).toString()
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://www.google.com/search?q=${Uri.encode(text.take(100))}")
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {}
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Language,
                            contentDescription = "Buscar",
                            tint = nexusColors.textTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Like
                    IconButton(
                        onClick = {
                            feedback = true
                            android.widget.Toast.makeText(context, "¡Gracias por tu feedback!", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.ThumbUp,
                            contentDescription = "Me gusta",
                            tint = if (feedback == true) nexusColors.accentCyan else nexusColors.textTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Dislike
                    IconButton(
                        onClick = {
                            feedback = false
                            android.widget.Toast.makeText(context, "Gracias, lo vamos a mejorar", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.ThumbDown,
                            contentDescription = "No me gusta",
                            tint = if (feedback == false) nexusColors.accentRed else nexusColors.textTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(90.dp))
        }
    }
}

// ─── IMAGEN DE RED ────────────────────────────────────────────────────────
@Composable
private fun NetworkImage(url: String, modifier: Modifier = Modifier) {
    val nexusColors = LocalNexusColors.current
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(url) {
        withContext(Dispatchers.IO) {
            try { bitmap = BitmapFactory.decodeStream(URL(url).openStream()) } catch (_: Exception) {}
        }
    }

    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap             = bitmap!!.asImageBitmap(),
            contentDescription = null,
            contentScale       = ContentScale.Crop,
            modifier           = modifier.clickable {
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {}
            }
        )
    } else {
        Box(modifier = modifier.background(nexusColors.bubbleUser))
    }
}

@Composable
private fun SourceChip(url: String) {
    val context = LocalContext.current
    val nexusColors = LocalNexusColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(nexusColors.chipBg)
            .border(1.dp, nexusColors.chipBorder, RoundedCornerShape(14.dp))
            .clickable {
                try {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(url)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {
                }
            }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(text = " Fuente", color = nexusColors.textSecondary, fontSize = 12.sp)
    }
}

// ─── ONDA DE VOZ ──────────────────────────────────────────────────────────
@Composable
private fun VoiceWaveCompose(modifier: Modifier = Modifier) {
    val nexusColors = LocalNexusColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "wave")
    val phase by infiniteTransition.animateFloat(
        initialValue  = 0f,
        targetValue   = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing)),
        label         = "wavePhase"
    )
    val wavePaint = remember {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = nexusColors.textPrimary.toArgb()
            alpha = 200
            style = AndroidPaint.Style.FILL
        }
    }
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val barCount = 5
        val barWidth = size.width / (barCount * 2f)
        val maxH     = size.height * 0.75f
        drawIntoCanvas { canvas ->
            for (i in 0 until barCount) {
                val x   = barWidth + i * barWidth * 2f
                val h   = maxH * (0.3f + 0.7f * ((kotlin.math.sin((phase + i * 0.8f).toDouble()).toFloat() + 1f) / 2f))
                val top = (size.height - h) / 2f
                canvas.nativeCanvas.drawRoundRect(
                    AndroidRectF(x - barWidth / 2f, top, x + barWidth / 2f, top + h), 4f, 4f, wavePaint
                )
            }
        }
    }
}

// ─── EXTENSIONES DE ESTADO ──────────────────────────────────────────────
fun JarvisOverlayUiState.clearMusicResult() {
    showMusicResult = false
    musicTitle = ""
    musicArtist = ""
    musicAlbum = ""
    musicGenre = ""
    musicDurationMs = 0L
    musicCoverUrl = ""
    musicExternalUrls = emptyList()
}

fun JarvisOverlayUiState.applyJarvisState(state: JarvisState) {
    jarvisState = state
    when (state) {
        JarvisState.LISTENING -> {
            labelText = ""
            labelColor = android.graphics.Color.parseColor("#4DEEE9")
            showWave = false
            showPause = false
            barColors = BarColorMode.LISTENING
            showPanel = false
            serverProcessing = false
            showCompactOrb = false
        }
        JarvisState.THINKING  -> {
            labelText = ""
            labelColor = android.graphics.Color.parseColor("#7BD7F8")
            showWave = false
            showPause = false
            barColors = BarColorMode.THINKING
            showCompactOrb = false
        }
        JarvisState.SPEAKING  -> {
            labelText = ""
            labelColor = android.graphics.Color.parseColor("#1DE0A0")
            showWave = true
            showPause = true
            barColors = BarColorMode.SPEAKING
            showCompactOrb = false
        }

        JarvisState.IDLE      -> {
            labelText = "NEXUS"
            labelColor = android.graphics.Color.WHITE
            showWave = false
            showPause = false
            barColors = BarColorMode.IDLE
            serverProcessing = false
            processingSteps = emptyList()
            showWhatsappPreview = false
            pendingWhatsappContact = ""
            pendingWhatsappMessage = ""
            showCompactOrb = false
        }
    }
}

fun JarvisState.toOrbState(): OrbState = when (this) {
    JarvisState.IDLE      -> OrbState.WORKING
    JarvisState.LISTENING -> OrbState.LISTENING
    JarvisState.THINKING  -> OrbState.SEARCHING
    JarvisState.SPEAKING  -> OrbState.COMPOSING
}


fun JarvisOverlayUiState.applyText(text: String) {
    val formatted = text
        .replace(Regex("\\*\\*(.*?)\\*\\*"), "<b>$1</b>")
        .replace(Regex("» (.*?)"), "<font color='#4DEEE9'><b>» $1</b></font>")
        .replace("•", "<font color='#4DEEE9'>•</font>")
        .replace("\n", "<br/>")
    fullHtmlText   = formatted
    typewriterText = ""
    transcription  = Html.fromHtml(formatted, Html.FROM_HTML_MODE_LEGACY).toString()
    showPanel      = true
}

suspend fun JarvisOverlayUiState.startTypewriter(plainText: String, delayMs: Long = 0) {
    typewriterText = ""
    if (delayMs > 0) delay(delayMs)
    var index = 0
    while (index < plainText.length && kotlinx.coroutines.currentCoroutineContext().isActive) {
        index = minOf(index + 5, plainText.length)
        typewriterText = plainText.substring(0, index)
        delay(10)
    }
    typewriterText = plainText
}

fun JarvisOverlayUiState.applyImages(urls: List<String>) {
    imageUrls = urls.take(6)
    showPanel = true
}

fun JarvisOverlayUiState.applySources(urls: List<String>) {
    sourceUrls = urls
}

fun JarvisOverlayUiState.clearPanel() {
    transcription = ""
    typewriterText = ""
    fullHtmlText = ""
    imageUrls = emptyList()
    sourceUrls = emptyList()
}

fun JarvisOverlayUiState.hidePanel() {
    showPanel = false
    clearPanel()
}

// ─── HTML TEXT ──────────────────────────────────────────────────────────
@Composable
fun HtmlText(html: String, modifier: Modifier = Modifier) {
    if (html.isBlank()) return
    val context = LocalContext.current
    AndroidView(
        factory = {
            android.webkit.WebView(context).apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                settings.javaScriptEnabled = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.layoutAlgorithm = android.webkit.WebSettings.LayoutAlgorithm.NARROW_COLUMNS
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?
                    ): Boolean {
                        val url = request?.url ?: return false
                        return try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                            true
                        } catch (_: Exception) { false }
                    }
                    override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.requestLayout()
                    }
                }
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        update = { webView ->
            val wrapped = """
                <html><head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <style>
                body { 
                    margin: 8px; 
                    padding: 0; 
                    background: transparent; 
                    color: #E8E8F0; 
                    font-family: -apple-system, BlinkMacSystemFont, sans-serif;
                    font-size: 20px;
                    line-height: 1.7;
                }
                a { color: #4DEEE9; }
                p { margin: 8px 0; }
                li { margin: 4px 0; }
                img { max-width: 100%; height: auto; border-radius: 8px; }
                div { max-width: 100%; }
                </style>
                </head><body>$html</body></html>
            """.trimIndent()
            webView.loadDataWithBaseURL(null, wrapped, "text/html", "UTF-8", null)
        }
    )
}

// ─── PREVIEWS ─────────────────────────────────────────────────────────────
@Composable
fun previewUiState(
    state: JarvisState = JarvisState.IDLE,
    mostrarPanel: Boolean = true
): JarvisOverlayUiState {
    return remember {
        JarvisOverlayUiState().apply {
            jarvisState = state
            labelText = "NEXUS"
            showPanel = mostrarPanel
            transcription = "Aquí aparecerán los resultados de búsqueda."
            fullHtmlText = "<b>Resultado de ejemplo</b><br>• Punto 1<br>• Punto 2"
            sourceUrls = listOf("https://ejemplo.com/fuente1", "https://ejemplo.com/fuente2")
            showMusicResult = true
            musicTitle = "Bohemian Rhapsody"
            musicArtist = "Queen"
            musicCoverUrl = "https://i.scdn.co/image/ab67616d0000b273e8b066f70c206551210d4f3b"
            musicExternalUrls = listOf(
                "https://open.spotify.com/track/123",
                "https://music.youtube.com/watch?v=456"
            )
        }
    }
}

@Composable
fun previewBarState(): ListeningBarState {
    return remember { ListeningBarState().apply { animateWithEnergy(0.7f) } }
}

@Preview(
    name = "Overlay Completo (THINKING)",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    backgroundColor = 0xFF0A0E27
)
@Composable
fun PreviewJarvisOverlayThinking() {
    JarvisOverlayContent(
        uiState = previewUiState(state = JarvisState.THINKING),
        barState = previewBarState(),
        chatRepository = null,
        onMicClick = {},
        onPauseClick = {},
        onBackgroundClick = {},
        onOrbClick = {},
        onSendMessage = {}
    )
}

@Preview(
    name = "Overlay Escuchando (LISTENING)",
    showBackground = true,
    widthDp = 412,
    heightDp = 915,
    backgroundColor = 0xFF0A0E27
)
@Composable
fun PreviewJarvisOverlayListening() {
    JarvisOverlayContent(
        uiState = previewUiState(state = JarvisState.LISTENING, mostrarPanel = false),
        barState = previewBarState(),
        chatRepository = null,
        onMicClick = {},
        onPauseClick = {},
        onBackgroundClick = {},
        onOrbClick = {},
        onSendMessage = {}
    )
}

@Preview(
    name = "Overlay Principal",
    showBackground = true,
    widthDp = 400,
    heightDp = 850,
    backgroundColor = 0xFF000000
)
@Composable
fun PreviewJarvisOverlay() {
    JarvisOverlayContent(
        uiState = previewUiState(),
        barState = previewBarState(),
        chatRepository = null,
        onMicClick = {},
        onPauseClick = {},
        onBackgroundClick = {},
        onOrbClick = {},
        onSendMessage = {}
    )
}

@Preview(name = "Panel de Resultados")
@Composable
fun PreviewResultsPanel() {
    val uiState = previewUiState()
    ResultsPanel(uiState = uiState)
}

@Preview(name = "Barra Inferior")
@Composable
fun PreviewUnifiedBottomBar() {
    val uiState = previewUiState()
    val barState = previewBarState()
    UnifiedNexusBottomBar(
        uiState = uiState,
        barState = barState,
        inputText = "",
        onInputChange = {},
        onMicClick = {},
        onPauseClick = {},
        onOrbClick = {},
        onSendClick = {},
        onConversationToggle = {}
    )
}