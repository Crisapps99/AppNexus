//package com.example.myapplication.core.gemini
//
//import android.util.Base64
//import android.util.Log
//import kotlinx.coroutines.*
//import kotlinx.coroutines.flow.*
//import okhttp3.*
//import okio.ByteString as OkByteString
//import org.json.JSONArray
//import org.json.JSONObject
//import java.util.concurrent.ConcurrentLinkedQueue
//import java.util.concurrent.TimeUnit
//import java.util.concurrent.atomic.AtomicBoolean
//
//class GeminiLiveClient(
//    private val apiKey: String,
//    private val scope: CoroutineScope
//) {
//    private val WS_URL = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$apiKey"
//
//    // ── Estado del WebSocket ──────────────────────────────────────────────
//    private var webSocket: WebSocket? = null
//    private var client: OkHttpClient? = null
//
//    // ── Colas y jobs ──────────────────────────────────────────────────────
//    private val audioInputQueue = ConcurrentLinkedQueue<ByteArray>()
//    private var audioJob: Job? = null
//    private var reconnectJob: Job? = null
//
//    // ── Flags de estado ATÓMICOS (thread-safe) ────────────────────────────
//    private val _setupReady = AtomicBoolean(false)
//    private val setupReady: Boolean get() = _setupReady.get()
//
//    @Volatile private var turnCompleteSent = false
//    @Volatile private var isConnected = false
//    @Volatile private var isConnecting = false
//    @Volatile private var generationCompleteReceived = false
//
//    // ── Contadores ────────────────────────────────────────────────────────
//    private var audioBytesSinceLastTurn = 0L
//    private val MIN_AUDIO_BYTES_FOR_TURN = 4800L // ~150ms a 16kHz/16bit mono
//    private var audioChunksSent = 0
//
//    // ── Reconexión ────────────────────────────────────────────────────────
//    private var reconnectAttempts = 0
//    private val MAX_RECONNECT_ATTEMPTS = 3
//    private val RECONNECT_BASE_DELAY_MS = 1000L
//
//    // ── Flows ─────────────────────────────────────────────────────────────
//    private val _geminiAudio = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
//    val geminiAudio: SharedFlow<ByteArray> = _geminiAudio.asSharedFlow()
//
//    private val _transcript = MutableSharedFlow<String>(extraBufferCapacity = 16)
//    val transcript: SharedFlow<String> = _transcript.asSharedFlow()
//
//    private val _sessionLost = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
//    val sessionLost: SharedFlow<Unit> = _sessionLost.asSharedFlow()
//
//    private val _toolCallReceived = MutableSharedFlow<ToolCallEvent>(extraBufferCapacity = 8)
//    val toolCallReceived: SharedFlow<ToolCallEvent> = _toolCallReceived.asSharedFlow()
//
//    private val _turnComplete = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
//    val turnComplete: SharedFlow<Unit> = _turnComplete.asSharedFlow()
//
//    private val _isSpeaking = MutableStateFlow(false)
//    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()
//
//    private val _connectionError = MutableSharedFlow<String>(extraBufferCapacity = 4)
//    val connectionError: SharedFlow<String> = _connectionError.asSharedFlow()
//
//    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
//    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
//
//    sealed class ConnectionState {
//        object Disconnected : ConnectionState()
//        object Connecting : ConnectionState()
//        object Connected : ConnectionState()
//        data class Reconnecting(val attempt: Int) : ConnectionState()
//        data class Error(val message: String) : ConnectionState()
//    }
//
//    data class ToolCallEvent(val comando: String, val id: String)
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // CONEXIÓN
//    // ═══════════════════════════════════════════════════════════════════════
//
//    suspend fun connect() {
//        if (isConnecting || isConnected) {
//            Log.w(TAG, "Conexión ya en progreso o activa")
//            return
//        }
//
//        isConnecting = true
//        _connectionState.value = ConnectionState.Connecting
//
//        // Limpiar estado previo COMPLETAMENTE
//        disconnectInternal(cleanState = true)
//
//        // Crear cliente OkHttp SIN ping automático (Gemini maneja su propio keepalive)
//        client = OkHttpClient.Builder()
//            .pingInterval(0, TimeUnit.SECONDS) // ← DESACTIVADO: Gemini no responde pings
//            .connectTimeout(15, TimeUnit.SECONDS)
//            .readTimeout(30, TimeUnit.SECONDS)
//            .writeTimeout(30, TimeUnit.SECONDS)
//            .build()
//
//        val request = Request.Builder().url(WS_URL).build()
//
//        webSocket = client!!.newWebSocket(request, object : WebSocketListener() {
//
//            override fun onOpen(ws: WebSocket, response: Response) {
//                Log.d(TAG, "✅ WebSocket conectado")
//                isConnected = true
//                isConnecting = false
//                reconnectAttempts = 0
//                _connectionState.value = ConnectionState.Connected
//                scope.launch { sendSetup(ws) }
//            }
//
//            override fun onMessage(ws: WebSocket, text: String) {
//                Log.d(TAG, "🔎 RAW TEXT: ${text.take(300)}")
//                scope.launch { handleMessage(text) }
//            }
//
//            override fun onMessage(ws: WebSocket, bytes: OkByteString) {
//                val raw = bytes.toByteArray()
//                if (raw.isEmpty()) return
//
//                val preview = raw.toString(Charsets.UTF_8).take(300)
//                Log.d(TAG, "🔎 RAW BINARY: $preview")
//                scope.launch { handleBinary(raw) }
//            }
//
//            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
//                Log.e(TAG, "❌ Error de conexión: ${t.message}", t)
//                isConnected = false
//                isConnecting = false
//                _connectionState.value = ConnectionState.Error(t.message ?: "Error desconocido")
//
//                scope.launch {
//                    _connectionError.emit(t.message ?: "Error desconocido")
//                    _sessionLost.emit(Unit)
//                    intentarReconectar()
//                }
//            }
//
//            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
//                Log.d(TAG, "⚠️ WebSocket cerrándose: $code $reason")
//            }
//
//            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
//                Log.d(TAG, "🔌 WebSocket cerrado: $code $reason")
//                isConnected = false
//                isConnecting = false
//
//                if (code != 1000) { // 1000 = cierre intencional
//                    scope.launch {
//                        _sessionLost.emit(Unit)
//                        intentarReconectar()
//                    }
//                } else {
//                    _connectionState.value = ConnectionState.Disconnected
//                }
//            }
//        })
//    }
//
//    private suspend fun intentarReconectar() {
//        if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
//            Log.e(TAG, "Máximo de reintentos alcanzado")
//            _connectionState.value = ConnectionState.Error("Máximo de reintentos alcanzado")
//            return
//        }
//
//        reconnectAttempts++
//        val backoffMs = RECONNECT_BASE_DELAY_MS * reconnectAttempts
//        _connectionState.value = ConnectionState.Reconnecting(reconnectAttempts)
//
//        Log.d(TAG, "🔄 Reintentando en ${backoffMs}ms (intento $reconnectAttempts/$MAX_RECONNECT_ATTEMPTS)")
//        delay(backoffMs)
//
//        // Limpiar todo antes de reconectar
//        disconnectInternal(cleanState = true)
//
//        connect()
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // SETUP Y CONFIGURACIÓN
//    // ═══════════════════════════════════════════════════════════════════════
//
//    private fun sendSetup(ws: WebSocket) {
//        val setup = JSONObject().apply {
//            put("setup", JSONObject().apply {
//                put("model", "models/gemini-2.5-flash-native-audio-preview-12-2025")
//                put("generationConfig", JSONObject().apply {
//                    put("responseModalities", JSONArray().put("AUDIO"))
//                    put("speechConfig", JSONObject().apply {
//                        put("voiceConfig", JSONObject().apply {
//                            put("prebuiltVoiceConfig", JSONObject().apply {
//                                put("voiceName", "Charon")
//                            })
//                        })
//                    })
//                })
//                put("systemInstruction", JSONObject().apply {
//                    put("parts", JSONArray().put(JSONObject().apply {
//                        put("text",
//                            "Eres Nexus, un asistente de voz conversacional en español. " +
//                                    "Responde de forma natural, breve y amable en la conversación normal. " +
//                                    "\n\nREGLA CRÍTICA PARA ACCIONES: " +
//                                    "Cuando el usuario pida abrir una app, llamar a alguien, enviar mensajes, " +
//                                    "reproducir música, navegar, o cualquier acción en el dispositivo, " +
//                                    "DEBES llamar a la función 'procesar_accion_backend' INMEDIATAMENTE, " +
//                                    "SIN pedir confirmación ni aclaración previa, incluso si la frase es corta " +
//                                    "(ej. 'abre Facebook', 'llama a Juan'). NO esperes a que el usuario complete " +
//                                    "más contexto — si ya mencionó una app o acción reconocible, actúa de inmediato. " +
//                                    "El parámetro 'comando' NO debe ser la transcripción literal del usuario, " +
//                                    "sino un RESUMEN CORTO, LIMPIO y en texto plano de la acción que quiere. " +
//                                    "Ejemplos: usuario dice 'eh nexus este... podrías abrirme facebook porfa' → comando='abrir facebook'. " +
//                                    "Usuario dice 'dile a juan que ya llegué' → comando='enviar whatsapp a juan diciendo ya llegué'. " +
//                                    "NUNCA envíes JSON dentro de 'comando', solo una frase corta en lenguaje natural. " +
//                                    "NUNCA digas que no puedes hacer esas cosas — usa la función. " +
//                                    "Solo pide aclaración si de verdad falta información esencial (ej. el usuario dice " +
//                                    "'abre' sin decir qué app, o 'llama a' sin decir a quién). " +
//                                    "Después de llamar la función, ESPERA el resultado y usa el mensaje que te llegue " +
//                                    "en la respuesta de la función para confirmar brevemente lo que se hizo. " +
//                                    "Para conversación pura (preguntas, charla, saludos), responde directamente sin función."
//                        )
//                    }))
//                })
//                put("inputAudioTranscription", JSONObject())
//                put("tools", JSONArray().put(JSONObject().apply {
//                    put("functionDeclarations", JSONArray().put(JSONObject().apply {
//                        put("name", "procesar_accion_backend")
//                        put("description",
//                            "Ejecuta acciones en el dispositivo Android del usuario: " +
//                                    "abrir apps, llamadas, mensajes WhatsApp/Telegram/SMS, " +
//                                    "reproducir música/YouTube, navegación GPS, ajustes del sistema, " +
//                                    "y cualquier otra acción que no sea conversación pura. " +
//                                    "Úsala SIEMPRE que el usuario pida algo que implique interactuar con el teléfono."
//                        )
//                        put("parameters", JSONObject().apply {
//                            put("type", "object")
//                            put("properties", JSONObject().apply {
//                                put("comando", JSONObject().apply {
//                                    put("type", "string")
//                                    put("description", "Resumen corto en lenguaje natural de la acción a ejecutar, NO la transcripción literal")
//                                })
//                            })
//                            put("required", JSONArray().put("comando"))
//                        })
//                    }))
//                }))
//            })
//        }
//
//        Log.d(TAG, "📤 Enviando setup...")
//        val sent = ws.send(setup.toString())
//        Log.d(TAG, "Setup enviado: $sent")
//
//        // Iniciar el stream de audio DESPUÉS de enviar setup
//        startAudioStream(ws)
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // MANEJO DE MENSAJES
//    // ═══════════════════════════════════════════════════════════════════════
//
//    private suspend fun handleBinary(raw: ByteArray) {
//        try {
//            val jsonStr = raw.toString(Charsets.UTF_8)
//            val json = JSONObject(jsonStr)
//
//            // Setup complete
//            if (json.has("setupComplete")) {
//                _setupReady.set(true)
//                Log.d(TAG, "✅ setupComplete recibido — listo para audio")
//            }
//
//            // Generation complete (Gemini terminó de generar la respuesta completa)
//            if (json.optBoolean("generationComplete", false)) {
//                generationCompleteReceived = true
//                Log.d(TAG, "🎯 generationComplete recibido")
//            }
//
//            // Tool calls
//            if (json.has("toolCall")) {
//                Log.d(TAG, "🔧 toolCall recibido")
//                val functionCalls = json.getJSONObject("toolCall").optJSONArray("functionCalls")
//                if (functionCalls != null) {
//                    for (i in 0 until functionCalls.length()) {
//                        emitirToolCallSiExiste(functionCalls.getJSONObject(i))
//                    }
//                }
//            }
//
//            // Transcript
//            if (json.has("transcript")) {
//                _transcript.emit(json.getJSONObject("transcript").getString("text"))
//            }
//
//            // Server content (audio + turn complete)
//            if (json.has("serverContent")) {
//                val sc = json.getJSONObject("serverContent")
//
//                // Model turn (audio data)
//                if (sc.has("modelTurn")) {
//                    val parts = sc.getJSONObject("modelTurn").optJSONArray("parts")
//                    if (parts != null) {
//                        for (i in 0 until parts.length()) {
//                            val part = parts.getJSONObject(i)
//
//                            if (part.has("inlineData")) {
//                                val inline = part.getJSONObject("inlineData")
//                                val mime = inline.optString("mimeType", "")
//                                val data = inline.optString("data", "")
//                                if (data.isNotEmpty() && mime.contains("audio")) {
//                                    val audioBytes = Base64.decode(data, Base64.DEFAULT)
//                                    val emitted = _geminiAudio.tryEmit(audioBytes)
//                                    if (!emitted) {
//                                        Log.w(TAG, "Buffer audio lleno, descartados ${audioBytes.size} bytes")
//                                    }
//                                }
//                            }
//
//                            if (part.has("functionCall")) {
//                                emitirToolCallSiExiste(part.getJSONObject("functionCall"))
//                            }
//                        }
//                    }
//                }
//
//                // Input transcription
//                sc.optJSONObject("inputTranscription")?.optString("text", "")
//                    ?.takeIf { it.isNotBlank() }?.let { _transcript.tryEmit(it) }
//
//                // Turn complete
//                if (sc.optBoolean("turnComplete", false)) {
//                    Log.d(TAG, "✅ turnComplete desde serverContent")
//                    _turnComplete.emit(Unit)
//                    resetTurnState()
//                }
//            }
//
//            // Turn complete a nivel raíz
//            if (json.optBoolean("turnComplete", false)) {
//                Log.d(TAG, "✅ turnComplete raíz")
//                _turnComplete.emit(Unit)
//                resetTurnState()
//            }
//
//        } catch (e: Exception) {
//            Log.w(TAG, "Error parseando binario: ${e.message}")
//        }
//    }
//
//    private suspend fun handleMessage(text: String) {
//        try {
//            val json = JSONObject(text)
//
//            if (json.has("setupComplete")) {
//                _setupReady.set(true)
//                Log.d(TAG, "✅ setupComplete en texto")
//            }
//
//            if (json.optBoolean("generationComplete", false)) {
//                generationCompleteReceived = true
//                Log.d(TAG, "🎯 generationComplete en texto")
//            }
//
//            if (json.has("toolCall")) {
//                val fc = json.getJSONObject("toolCall")
//                    .getJSONArray("functionCalls").getJSONObject(0)
//                emitirToolCallSiExiste(fc)
//            }
//
//            if (json.has("transcript")) {
//                _transcript.emit(json.getJSONObject("transcript").getString("text"))
//            }
//
//            if (json.has("serverContent")) {
//                val sc = json.getJSONObject("serverContent")
//
//                if (sc.has("modelTurn")) {
//                    val parts = sc.getJSONObject("modelTurn").optJSONArray("parts")
//                    if (parts != null) {
//                        for (i in 0 until parts.length()) {
//                            val part = parts.getJSONObject(i)
//                            if (part.has("functionCall")) {
//                                emitirToolCallSiExiste(part.getJSONObject("functionCall"))
//                            }
//                        }
//                    }
//                }
//
//                sc.optJSONObject("inputTranscription")?.optString("text", "")
//                    ?.takeIf { it.isNotBlank() }?.let { _transcript.tryEmit(it) }
//
//                if (sc.optBoolean("turnComplete", false)) {
//                    _turnComplete.emit(Unit)
//                    resetTurnState()
//                }
//            }
//
//            if (json.optBoolean("turnComplete", false)) {
//                _turnComplete.emit(Unit)
//                resetTurnState()
//            }
//
//        } catch (e: Exception) {
//            Log.w(TAG, "Error en handleMessage: ${e.message}")
//        }
//    }
//
//    private suspend fun emitirToolCallSiExiste(fc: JSONObject) {
//        val id = fc.optString("id", "")
//        val comando = fc.optJSONObject("args")?.optString("comando", "")
//            ?: fc.optString("comando", "")
//
//        if (comando.isBlank() || id.isBlank()) {
//            Log.e(TAG, "functionCall inválido: id='$id' comando='$comando'")
//            return
//        }
//
//        Log.d(TAG, "🔧 Tool call: comando='$comando', id=$id")
//        _toolCallReceived.emit(ToolCallEvent(comando, id))
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // TURN COMPLETE - CRÍTICO PARA CONVERSACIÓN CONTINUA
//    // ═══════════════════════════════════════════════════════════════════════
//
//    /**
//     * Resetea TODO el estado del turno para permitir una nueva conversación
//     */
//    fun resetTurnCompleteState() {
//        turnCompleteSent = false
//        audioBytesSinceLastTurn = 0L
//        generationCompleteReceived = false
//        Log.d(TAG, "🔄 Estado de turno reseteado completo")
//    }
//
//    /**
//     * Resetea solo después de enviar turnComplete exitosamente
//     */
//    private fun resetTurnState() {
//        turnCompleteSent = false
//        // NO resetear audioBytesSinceLastTurn aquí — se resetea al ENVIAR turnComplete
//    }
//
//    fun sendTurnComplete() {
//        // Validar que tenemos suficiente audio para no enviar turnos vacíos
//        if (audioBytesSinceLastTurn < MIN_AUDIO_BYTES_FOR_TURN) {
//            Log.w(TAG, "⏭️ turnComplete omitido: solo $audioBytesSinceLastTurn bytes (mínimo: $MIN_AUDIO_BYTES_FOR_TURN)")
//            return
//        }
//
//        if (turnCompleteSent) {
//            Log.d(TAG, "⏭️ turnComplete ya enviado, omitiendo")
//            return
//        }
//
//        val ws = webSocket ?: run {
//            Log.e(TAG, "❌ sendTurnComplete: webSocket es null")
//            return
//        }
//
//        if (!isConnected) {
//            Log.e(TAG, "❌ sendTurnComplete: no conectado")
//            return
//        }
//
//        val msg = JSONObject().apply {
//            put("client_content", JSONObject().apply {
//                put("turns", JSONArray())
//                put("turn_complete", true)
//            })
//        }
//
//        val sent = ws.send(msg.toString())
//        if (sent) {
//            turnCompleteSent = true
//            audioBytesSinceLastTurn = 0L // ← RESET aquí, después de enviar
//            Log.d(TAG, "✅ Turn complete enviado (audio enviado: ${audioBytesSinceLastTurn + MIN_AUDIO_BYTES_FOR_TURN} bytes)")
//        } else {
//            Log.e(TAG, "❌ Falló al enviar turnComplete")
//        }
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // RESPUESTA DE TOOL CALL
//    // ═══════════════════════════════════════════════════════════════════════
//
//    fun sendToolResponse(id: String, mensaje: String, success: Boolean = true) {
//        val ws = webSocket ?: run {
//            Log.e(TAG, "❌ sendToolResponse: webSocket null, id=$id")
//            return
//        }
//
//        // 1. Enviar resultado de la función
//        val toolResponse = JSONObject().apply {
//            put("tool_response", JSONObject().apply {
//                put("function_responses", JSONArray().put(JSONObject().apply {
//                    put("id", id)
//                    put("name", "procesar_accion_backend")
//                    put("response", JSONObject().apply {
//                        put("result", if (success) "ok" else "error")
//                        put("status", "completed")
//                        put("mensaje", mensaje)
//                    })
//                }))
//            })
//        }
//        ws.send(toolResponse.toString())
//        Log.d(TAG, "📤 ToolResponse enviado para id=$id")
//
//        // 2. Enviar turn_complete para que Gemini responda con voz
//        val clientContent = JSONObject().apply {
//            put("client_content", JSONObject().apply {
//                put("turns", JSONArray().put(JSONObject().apply {
//                    put("role", "user")
//                    put("parts", JSONArray())
//                }))
//                put("turn_complete", true)
//            })
//        }
//        ws.send(clientContent.toString())
//        Log.d(TAG, "📤 ClientContent con turn_complete enviado")
//
//        // Resetear estado para recibir la respuesta de Gemini
//        turnCompleteSent = false
//        generationCompleteReceived = false
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // STREAM DE AUDIO
//    // ═══════════════════════════════════════════════════════════════════════
//
//    private fun startAudioStream(ws: WebSocket) {
//        // Cancelar job anterior si existe
//        audioJob?.cancel()
//
//        audioJob = scope.launch(Dispatchers.IO) {
//            Log.d(TAG, "⏳ Esperando setupComplete...")
//
//            // Timeout de 15 segundos para setup
//            val setupTimeout = 15000L
//            val startTime = System.currentTimeMillis()
//
//            while (!setupReady && isActive) {
//                if (System.currentTimeMillis() - startTime > setupTimeout) {
//                    Log.e(TAG, "❌ Timeout esperando setupComplete")
//                    _connectionError.emit("Timeout esperando setup de Gemini")
//                    return@launch
//                }
//                delay(50)
//            }
//
//            if (!isActive) return@launch
//
//            Log.d(TAG, "🎙️ Audio stream iniciado")
//            audioChunksSent = 0
//
//            while (isActive && isConnected) {
//                // Verificar que el WebSocket sigue abierto
//                if (webSocket == null || !isConnected) {
//                    Log.w(TAG, "WebSocket cerrado, deteniendo audio stream")
//                    break
//                }
//
//                val chunk = audioInputQueue.poll()
//                if (chunk == null) {
//                    delay(20)
//                    continue
//                }
//
//                audioChunksSent++
//                val msg = JSONObject().apply {
//                    put("realtimeInput", JSONObject().apply {
//                        put("mediaChunks", JSONArray().put(JSONObject().apply {
//                            put("data", Base64.encodeToString(chunk, Base64.NO_WRAP))
//                            put("mimeType", "audio/pcm;rate=16000")
//                        }))
//                    })
//                }
//
//                val sent = ws.send(msg.toString())
//                if (!sent) {
//                    Log.w(TAG, "⚠️ Falló envío de chunk, posible desconexión")
//                }
//
//                if (audioChunksSent % 50 == 0) {
//                    Log.d(TAG, "📊 Chunks enviados: $audioChunksSent (cola: ${audioInputQueue.size})")
//                }
//            }
//
//            Log.d(TAG, "🛑 Audio stream finalizado")
//        }
//    }
//
//    fun sendAudioChunk(pcm: ByteArray) {
//        if (!isConnected) {
//            // Bufferizar pero avisar
//            if (audioInputQueue.size < 100) { // límite de seguridad
//                audioInputQueue.offer(pcm)
//            }
//            return
//        }
//        audioInputQueue.offer(pcm)
//        audioBytesSinceLastTurn += pcm.size
//    }
//
//    fun clearAudioInputQueue() {
//        val size = audioInputQueue.size
//        audioInputQueue.clear()
//        Log.d(TAG, "🧹 Cola de audio limpiada ($size chunks descartados)")
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // DESCONECTAR
//    // ═══════════════════════════════════════════════════════════════════════
//
//    /**
//     * Desconexión limpia para cierre intencional
//     */
//    fun disconnect() {
//        disconnectInternal(cleanState = true)
//        Log.d(TAG, "👋 Desconexión intencional completada")
//    }
//
//    /**
//     * Desconexión interna con opción de limpiar o preservar estado
//     */
//    private fun disconnectInternal(cleanState: Boolean) {
//        isConnected = false
//        isConnecting = false
//
//        // Cancelar jobs
//        audioJob?.cancel()
//        audioJob = null
//        reconnectJob?.cancel()
//        reconnectJob = null
//
//        // Cerrar WebSocket
//        try {
//            webSocket?.close(1000, "Disconnect")
//        } catch (e: Exception) {
//            Log.w(TAG, "Error cerrando websocket: ${e.message}")
//        }
//        webSocket = null
//
//        // Limpiar cliente OkHttp
//        client?.dispatcher?.executorService?.shutdown()
//        client = null
//
//        // Limpiar cola de audio
//        audioInputQueue.clear()
//
//        if (cleanState) {
//            // Resetear TODO el estado para una sesión fresca
//            _setupReady.set(false)
//            turnCompleteSent = false
//            generationCompleteReceived = false
//            audioBytesSinceLastTurn = 0L
//            audioChunksSent = 0
//            reconnectAttempts = 0
//            Log.d(TAG, "🧹 Estado completamente reseteado para nueva sesión")
//        }
//    }
//
//    companion object {
//        private const val TAG = "GeminiLive"
//    }
//}