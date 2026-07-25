package com.example.myapplication.core.gemini

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend          // ← en .type, NO en .ai
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI            // ← para @OptIn
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Cliente Gemini Live usando Firebase AI Logic SDK (firebase-ai).
 *
 * API real de LiveSession:
 *   - connect()  → crea la sesión WebSocket
 *   - startAudioConversation(functionCallHandler, transcriptHandler, enableInterruptions)
 *     → maneja micrófono + audio output + tool calls internamente
 *   - stopAudioConversation() → detiene el mic pero mantiene la conexión
 *   - close()  → cierra todo
 *
 * IMPORTANTE — ciclo de tool calls:
 *   El functionCallHandler es una función SUSPENDIDA que debe retornar
 *   FunctionResponsePart de forma síncrona (desde la perspectiva del SDK).
 *   JarvisVoiceController llama a sendToolResponse() para entregar el resultado,
 *   que se envía al Channel interno y desbloquea el handler.
 */
@OptIn(PublicPreviewAPI::class)   // Live API es Public Preview — suprime todos los warnings del archivo
class GeminiLiveSdkClient(
    private val context: Context,
    private val scope: CoroutineScope
) {
    companion object {
        private const val TAG = "GeminiLiveSdk"
        private const val TOOL_TIMEOUT_MS = 12_000L
    }

    // ── Estado ────────────────────────────────────────────────────────────
    private var liveSession: LiveSession? = null
    private var audioJob: Job? = null

    private val _connectionState = MutableStateFlow<SdkConnectionState>(SdkConnectionState.Disconnected)
    val connectionState: StateFlow<SdkConnectionState> = _connectionState.asStateFlow()

    /** Transcripciones de lo que dice el usuario (input audio). */
    private val _transcript = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val transcript: SharedFlow<String> = _transcript.asSharedFlow()

    /** Eventos de tool call para que JarvisVoiceController ejecute la acción. */
    private val _toolCallReceived = MutableSharedFlow<ToolCallEvent>(extraBufferCapacity = 4)
    val toolCallReceived: SharedFlow<ToolCallEvent> = _toolCallReceived.asSharedFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _sessionLost = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val sessionLost: SharedFlow<Unit> = _sessionLost.asSharedFlow()

    /**
     * Canal rendezvous: el handler del SDK suspende aquí hasta que
     * JarvisVoiceController llame a sendToolResponse().
     * Capacidad 1 para evitar acumulación de respuestas huérfanas.
     */
    private val toolResponseChannel = Channel<ToolCallResult>(capacity = 1)

    data class ToolCallEvent(val comando: String, val id: String)
    data class ToolCallResult(val mensaje: String, val success: Boolean)

    sealed class SdkConnectionState {
        object Disconnected : SdkConnectionState()
        object Connecting : SdkConnectionState()
        object Connected : SdkConnectionState()
        data class Error(val message: String) : SdkConnectionState()
    }

    // ── Definición del modelo ─────────────────────────────────────────────

    private val procesarAccionFunction = FunctionDeclaration(
        name = "procesar_accion_backend",
        description = "Ejecuta acciones en el dispositivo Android: abrir apps, llamadas, " +
                "mensajes WhatsApp/Telegram/SMS, reproducir música/YouTube, navegación GPS, " +
                "ajustes del sistema, y cualquier otra acción que implique interactuar con el teléfono. " +
                "Úsala SIEMPRE que el usuario pida algo que no sea conversación pura.",
        parameters = mapOf(
            "comando" to Schema.string(
                description = "Resumen corto en lenguaje natural de la acción. " +
                        "Ej: 'abrir facebook', 'enviar whatsapp a Juan diciendo hola', 'subir volumen'"
            )
        )
    )

    private val systemInstruction = content {
        text(
            "Eres Nexus, un asistente de voz en español. Responde breve y naturalmente.\n\n" +
                    "REGLA CRÍTICA: Cuando el usuario pida abrir una app, llamar a alguien, " +
                    "enviar mensajes, reproducir música, navegar, o CUALQUIER acción en el dispositivo, " +
                    "llam" +
                    "a INMEDIATAMENTE a 'procesar_accion_backend' SIN pedir confirmación. " +
                    "El parámetro 'comando' es texto plano corto, NO JSON, NO transcripción literal."
        )
    }

    private fun createModel() = Firebase.ai(
        backend = GenerativeBackend.googleAI()
    ).liveModel(
        modelName = "gemini-2.5-flash-native-audio-preview-12-2025",
        generationConfig = liveGenerationConfig {
            responseModality = ResponseModality.AUDIO
            speechConfig = SpeechConfig(voice = Voice("Charon"))
            // Habilitar transcripciones de entrada para mostrar en UI
            inputAudioTranscription = AudioTranscriptionConfig()
        },
        systemInstruction = systemInstruction,
        tools = listOf(Tool.functionDeclarations(listOf(procesarAccionFunction)))
    )

    // ── Conexión ──────────────────────────────────────────────────────────

    suspend fun connect() {
        if (liveSession != null) {
            Log.w(TAG, "Sesión ya activa, ignorando connect()")
            return
        }

        _connectionState.value = SdkConnectionState.Connecting
        Log.d(TAG, "Conectando Gemini Live SDK...")

        try {
            val session = createModel().connect()
            liveSession = session
            _connectionState.value = SdkConnectionState.Connected
            Log.d(TAG, "✅ LiveSession creada, iniciando audio...")

            startAudioJob(session)

        } catch (e: Exception) {
            Log.e(TAG, "❌ Error en connect(): ${e.message}", e)
            _connectionState.value = SdkConnectionState.Error(e.message ?: "Error desconocido")
            liveSession = null
            _sessionLost.emit(Unit)
        }
    }

    // ── Tool calls ────────────────────────────────────────────────────────

    /**
     * Handler NO suspend requerido por el SDK.
     * Usa runBlocking para poder esperar en el Channel sin ser suspend.
     * El SDK llama este lambda desde su propio hilo interno, no desde un coroutine,
     * por eso no acepta suspend — runBlocking crea un coroutine bloqueante ahí mismo.
     */
    private fun buildFunctionCallHandler(): (FunctionCallPart) -> FunctionResponsePart = { call ->
        val comando = (call.args["comando"] as? JsonPrimitive)?.content ?: ""
        val callId = call.id ?: "id_${System.currentTimeMillis()}"

        Log.d(TAG, "🔧 Tool call: '$comando' id=$callId")

        // Emitir evento y esperar respuesta — runBlocking bloquea el hilo del SDK
        // hasta que JarvisVoiceController llame sendToolResponse()
        val result = runBlocking {
            // Notificar a JarvisVoiceController
            _toolCallReceived.emit(ToolCallEvent(comando, callId))

            // Esperar resultado con timeout
            withTimeoutOrNull(TOOL_TIMEOUT_MS) {
                toolResponseChannel.receive()
            } ?: ToolCallResult("El servidor tardó demasiado, intenta de nuevo.", success = false)
        }

        Log.d(TAG, "📤 FunctionResponsePart: success=${result.success} msg=${result.mensaje}")

        val responseJson = JsonObject(mapOf(
            "result" to JsonPrimitive(if (result.success) "ok" else "error"),
            "mensaje" to JsonPrimitive(result.mensaje)
        ))
        FunctionResponsePart(
            name = call.name,
            response = responseJson,
            id = callId
        )
    }

    // GeminiLiveSdkClient.kt

    @SuppressLint("MissingPermission")
    private fun startAudioJob(session: LiveSession) {
        audioJob?.cancel()
        audioJob = scope.launch(Dispatchers.IO) { // <-- Cambio clave
            try {
                session.startAudioConversation(
                    functionCallHandler = buildFunctionCallHandler(),
                    transcriptHandler = { inputTranscription, _ ->
                        inputTranscription?.text?.takeIf { it.isNotBlank() }?.let { texto ->
                            scope.launch { _transcript.emit(texto) }
                        }
                    },
                    enableInterruptions = false
                )
            } catch (e: CancellationException) {
                Log.d(TAG, "audioJob cancelado normalmente")
            } catch (e: Exception) {
                Log.e(TAG, "Error en startAudioConversation: ${e.message}", e)
                _connectionState.value = SdkConnectionState.Error(e.message ?: "Error de audio")
                _sessionLost.emit(Unit)
            }
        }
    }

    /**
     * Llamado por JarvisVoiceController para entregar el resultado de una tool call.
     * Desbloquea el handler suspendido en handleFunctionCallSuspending().
     * Usa trySend para que sea llamable desde cualquier contexto (no suspend).
     */
    fun sendToolResponse(id: String, mensaje: String, success: Boolean = true) {
        Log.d(TAG, "📥 sendToolResponse id=$id success=$success")
        val result = toolResponseChannel.trySend(ToolCallResult(mensaje, success))
        if (result.isFailure) {
            Log.w(TAG, "sendToolResponse: canal lleno o cerrado, resultado descartado")
        }
    }

    // ── Control de audio ──────────────────────────────────────────────────

    /**
     * Envía texto al modelo (útil para debug o si se desactiva el micrófono).
     */
    suspend fun sendTextInput(text: String) {
        try {
            liveSession?.send(text)
        } catch (e: Exception) {
            Log.e(TAG, "Error enviando texto: ${e.message}")
        }
    }

    /**
     * Pausa el micrófono deteniendo startAudioConversation.
     * La conexión WebSocket se mantiene.
     */
    fun pauseCapture() {
        try {
            liveSession?.stopAudioConversation()
            audioJob?.cancel()
            audioJob = null
            Log.d(TAG, "⏸️ Mic pausado (stopAudioConversation)")
        } catch (e: Exception) {
            Log.w(TAG, "Error pausando mic: ${e.message}")
        }
    }

    /**
     * Reanuda el micrófono llamando startAudioConversation de nuevo.
     */
    fun resumeCapture() {
        val session = liveSession ?: run {
            Log.w(TAG, "resumeCapture: no hay sesión activa")
            return
        }
        startAudioJob(session)
        Log.d(TAG, "▶️ Mic reanudado (startAudioConversation)")
    }

    // ── Desconexión ───────────────────────────────────────────────────────

    fun disconnect() {
        Log.d(TAG, "👋 Cerrando sesión Gemini Live")
        audioJob?.cancel()
        audioJob = null
        toolResponseChannel.close()

        scope.launch {
            try {
                liveSession?.close()
            } catch (e: Exception) {
                Log.w(TAG, "Error en close(): ${e.message}")
            } finally {
                liveSession = null
                _connectionState.value = SdkConnectionState.Disconnected
                _isSpeaking.value = false
            }
        }
    }
}