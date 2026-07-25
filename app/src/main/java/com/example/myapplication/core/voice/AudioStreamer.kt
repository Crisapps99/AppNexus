//package com.example.myapplication.core.voice
//
//import android.content.Context
//import android.media.AudioAttributes
//import android.media.AudioFormat
//import android.media.AudioManager
//import android.media.AudioRecord
//import android.media.AudioTrack
//import android.media.MediaRecorder
//import android.util.Log
//import com.example.myapplication.core.gemini.GeminiLiveClient
//import kotlinx.coroutines.CoroutineScope
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.Job
//import kotlinx.coroutines.delay
//import kotlinx.coroutines.isActive
//import kotlinx.coroutines.launch
//import kotlinx.coroutines.flow.*
//import java.util.concurrent.ConcurrentLinkedQueue
//import android.media.ToneGenerator
//
//class AudioStreamer(private val scope: CoroutineScope, private val context: Context) {
//
//    companion object {
//        private const val TAG = "AudioStreamer"
//        private const val SAMPLE_RATE = 16000
//        private const val OUTPUT_SAMPLE_RATE = 24000
//        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
//        private const val OUTPUT_CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_MONO
//        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
//        private const val BUFFER_SIZE_FACTOR = 2
//
//        private const val ENERGY_THRESHOLD: Double = 800.0
//        private const val VOICE_CONFIRM_MS = 400L
//        private const val SPEECH_HOLD_MS = 800L
//
//        private const val JITTER_TARGET_MS = 0L
//        private const val MIN_STARTUP_MS = 80L
//        private const val JITTER_TIMEOUT_MS = 500L
//        private const val MAX_PENDING_MS = 50L
//        private const val WRITE_RETRY_MS = 5L
//        private const val ACCUMULATE_TARGET_BYTES = 3840
//        private const val INTERRUPT_COOLDOWN_MS = 3500L
//    }
//
//    @Volatile
//    private var currentGeminiClient: GeminiLiveClient? = null
//    private var isStreaming = false
//    private var recordJob: Job? = null
//    private var audioRecord: AudioRecord? = null
//    private var geminiClient: GeminiLiveClient? = null
//    private var outputTrack: AudioTrack? = null
//    private var playbackJob: Job? = null
//    private var isSpeaking = false
//    private var lastSpeechTime = 0L
//    private val audioQueue = ConcurrentLinkedQueue<ByteArray>()
//    private var isPlaying = false
//
//    private var runningGain = 1.0f
//    private var lastPacingTs = 0L
//    private var pacedBytesSinceCheck = 0L
//    private var speechStartTime = 0L
//    private var voiceConfirmed = false
//    private var playbackPaused = false
//    private var captureSessionId = 0
//    private var accumulateOffset = 0
//    private var lastInterruptTime = 0L
//    private var turnCompleteReceived = false
//
//    @Volatile
//    private var geminiTransmitting = false
//
//    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
//
//    private val _voiceDetected = MutableSharedFlow<Boolean>(extraBufferCapacity = 8)
//    val voiceDetected: SharedFlow<Boolean> = _voiceDetected.asSharedFlow()
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // ENERGÍA Y UTILIDADES
//    // ═══════════════════════════════════════════════════════════════════════
//
//    private fun calculateEnergy(chunk: ByteArray): Double {
//        if (chunk.size < 2) return 0.0
//        var sum = 0.0
//        for (i in 0 until chunk.size - 1 step 2) {
//            val low = chunk[i].toInt() and 0xFF
//            val high = chunk[i + 1].toInt() and 0xFF
//            val sample = ((high shl 8) or low).toShort()
//            sum += kotlin.math.abs(sample.toDouble())
//        }
//        return sum / (chunk.size / 2)
//    }
//
//    fun resetGeminiTransmitting() {
//        geminiTransmitting = false
//        turnCompleteReceived = false
//        Log.d(TAG, "geminiTransmitting reseteado a false")
//    }
//
//    fun reproducirBeepSesionPerdida() {
//        scope.launch(Dispatchers.IO) {
//            try {
//                val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
//                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 200)
//                delay(300)
//                tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 200)
//                delay(300)
//                tg.release()
//            } catch (e: Exception) {
//                Log.e(TAG, "Error reproduciendo beep: ${e.message}")
//            }
//        }
//    }
//
//    private fun applyGain(chunk: ByteArray, gain: Float): ByteArray {
//        if (gain <= 1.0f) return chunk
//        val amplified = ByteArray(chunk.size)
//        for (i in 0 until chunk.size - 1 step 2) {
//            val low = chunk[i].toInt() and 0xFF
//            val high = chunk[i + 1].toInt() and 0xFF
//            var sample = ((high shl 8) or low).toShort().toInt()
//            var amplifiedSample = (sample * gain).toInt()
//            amplifiedSample = when {
//                amplifiedSample > 32767 -> 32767 - (amplifiedSample - 32767) / 2
//                amplifiedSample < -32768 -> -32768 + (amplifiedSample + 32768) / 2
//                else -> amplifiedSample
//            }
//            amplified[i] = (amplifiedSample and 0xFF).toByte()
//            amplified[i + 1] = ((amplifiedSample shr 8) and 0xFF).toByte()
//        }
//        return amplified
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // INTERRUPCIÓN Y CONEXIÓN
//    // ═══════════════════════════════════════════════════════════════════════
//
//    /**
//     * Interrumpe el playback de audio de Gemini cuando el usuario habla.
//     * NO llama a onConnectionLost() — son responsabilidades separadas.
//     */
//    fun cortarAudioGeminiActual() = interruptPlayback()
//
//    private fun interruptPlayback() {
//        Log.d(TAG, "interruptPlayback() llamado")
//        audioQueue.clear()
//        accumulateOffset = 0
//        outputTrack?.let {
//            if (it.playState == AudioTrack.PLAYSTATE_PLAYING) {
//                it.pause()
//                it.flush()
//            }
//        }
//        playbackPaused = true
//        lastPacingTs = 0L
//        pacedBytesSinceCheck = 0L
//        geminiTransmitting = false
//        turnCompleteReceived = false
//        // ❌ NO llamar a onConnectionLost() aquí — causa recursión infinita
//    }
//
//    /**
//     * Llamado cuando se pierde la conexión WebSocket.
//     * Limpia estado pero NO llama a interruptPlayback() si ya está limpio.
//     */
//    fun onConnectionLost() {
//        Log.d(TAG, "onConnectionLost() llamado")
//        // Solo limpiar la cola y estado, no hacer flush del AudioTrack
//        // si no está reproduciendo (evita operaciones innecesarias)
//        audioQueue.clear()
//        accumulateOffset = 0
//        geminiTransmitting = false
//        turnCompleteReceived = false
//        currentGeminiClient = null
//        playbackPaused = true
//        lastPacingTs = 0L
//        pacedBytesSinceCheck = 0L
//        // ❌ NO llamar a interruptPlayback() aquí — causa recursión infinita
//    }
//
//    fun resumeMicrophone() {
//        if (!isStreaming && geminiClient != null) {
//            Log.d(TAG, "Resumiendo stream de micrófono")
//            startMicrophone(geminiClient!!)
//        }
//    }
//
//    fun pauseMicrophone() {
//        isStreaming = false
//        audioRecord?.stop()
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // MICRÓFONO
//    // ═══════════════════════════════════════════════════════════════════════
//
//    fun startMicrophone(client: GeminiLiveClient) {
//        currentGeminiClient = client
//        geminiClient = client
//        isStreaming = true
//        isSpeaking = false
//        lastSpeechTime = 0L
//        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
//
//        recordJob?.cancel()
//        recordJob = scope.launch(Dispatchers.IO) {
//            try {
//                val bufferSize = maxOf(
//                    AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT),
//                    SAMPLE_RATE / 10 * BUFFER_SIZE_FACTOR
//                )
//
//                audioRecord = AudioRecord(
//                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
//                    SAMPLE_RATE,
//                    CHANNEL_CONFIG,
//                    AUDIO_FORMAT,
//                    bufferSize
//                )
//
//                if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
//                    Log.e(TAG, "AudioRecord no se pudo inicializar")
//                    return@launch
//                }
//
//                val buffer = ByteArray(bufferSize)
//                audioRecord?.startRecording()
//                captureSessionId = audioRecord!!.audioSessionId
//                Log.d(TAG, "Micrófono iniciado, bufferSize=$bufferSize, sessionId=$captureSessionId")
//
//                if (android.media.audiofx.AcousticEchoCanceler.isAvailable()) {
//                    val aec = android.media.audiofx.AcousticEchoCanceler.create(captureSessionId)
//                    aec?.enabled = true
//                    Log.d(TAG, "AEC habilitado: ${aec?.enabled}")
//                }
//                if (android.media.audiofx.NoiseSuppressor.isAvailable()) {
//                    val ns = android.media.audiofx.NoiseSuppressor.create(captureSessionId)
//                    ns?.enabled = true
//                    Log.d(TAG, "NoiseSuppressor habilitado: ${ns?.enabled}")
//                }
//
//                var logTimer = 0L
//                while (isActive && audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
//                    val bytesRead = audioRecord?.read(buffer, 0, buffer.size) ?: 0
//                    if (bytesRead > 0) {
//                        val chunk = buffer.copyOf(bytesRead)
//                        val energy = calculateEnergy(chunk)
//                        val now = System.currentTimeMillis()
//
//                        if (now - logTimer > 2000) {
//                            logTimer = now
//                            Log.v(TAG, "energy=${String.format("%.0f", energy)} isSpeaking=$isSpeaking isPlaying=$isPlaying voiceConfirmed=$voiceConfirmed geminiTransmitting=$geminiTransmitting")
//                        }
//
//                        if (!geminiTransmitting) {
//                            // Verificar que el cliente sigue siendo el actual
//                            val currentClient = currentGeminiClient
//                            if (currentClient != null && currentClient === geminiClient) {
//                                currentClient.sendAudioChunk(chunk)
//                            } else if (currentGeminiClient == null) {
//                                // No hay cliente, solo bufferizar localmente
//                                Log.w(TAG, "No hay cliente Gemini activo, audio descartado")
//                            } else {
//                                Log.w(TAG, "Cliente Gemini cambió, deteniendo stream")
//                                break
//                            }
//
//                            if (energy > ENERGY_THRESHOLD && (now - lastInterruptTime) > INTERRUPT_COOLDOWN_MS) {
//                                if (!isSpeaking) {
//                                    isSpeaking = true
//                                    speechStartTime = now
//                                }
//                                lastSpeechTime = now
//                                if (!voiceConfirmed && (now - speechStartTime) >= VOICE_CONFIRM_MS) {
//                                    voiceConfirmed = true
//                                    Log.d(TAG, "VOZ CONFIRMADA (${now - speechStartTime}ms, energy=${String.format("%.0f", energy)})")
//
//                                    // Interrumpir playback
//                                    interruptPlayback()
//                                    isPlaying = false
//                                    playbackPaused = false
//
//                                    // Limpiar y resetear estado de Gemini
//                                    geminiClient?.clearAudioInputQueue()
//                                    geminiClient?.resetTurnCompleteState()
//
//                                    lastInterruptTime = now
//                                    scope.launch { _voiceDetected.emit(true) }
//                                }
//                            } else {
//                                if (isSpeaking && (now - lastSpeechTime) > SPEECH_HOLD_MS) {
//                                    isSpeaking = false
//                                    if (voiceConfirmed) {
//                                        voiceConfirmed = false
//                                        scope.launch { _voiceDetected.emit(false) }
//                                    }
//                                }
//                            }
//                        }
//                    }
//                }
//            } catch (e: SecurityException) {
//                Log.e(TAG, "Permiso RECORD_AUDIO denegado: ${e.message}")
//            } catch (e: Exception) {
//                Log.e(TAG, "Error en micrófono: ${e.message}", e)
//            }
//        }
//    }
//
//    fun stopMicrophone() {
//        isStreaming = false
//        recordJob?.cancel()
//        recordJob = null
//        try {
//            audioRecord?.let {
//                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
//                    it.stop()
//                }
//                it.release()
//            }
//            audioRecord = null
//        } catch (e: Exception) {
//            Log.e(TAG, "Error al detener micrófono: ${e.message}")
//        }
//        audioManager.mode = AudioManager.MODE_NORMAL
//        Log.d(TAG, "Micrófono detenido")
//    }
//
//    // ═══════════════════════════════════════════════════════════════════════
//    // PLAYBACK
//    // ═══════════════════════════════════════════════════════════════════════
//
//    fun playAudio(audioData: ByteArray) {
//        if (audioData.isEmpty()) return
//        geminiTransmitting = true
//        turnCompleteReceived = false
//        audioQueue.offer(audioData)
//        if (playbackJob == null || playbackJob?.isActive == false) {
//            startPlaybackConsumer()
//        } else if (playbackPaused) {
//            playbackPaused = false
//            Log.d(TAG, "Reanudando playback (data recibida)")
//        }
//    }
//
//    private fun startPlaybackConsumer() {
//        playbackJob = scope.launch(Dispatchers.IO) {
//            val sessionId = if (captureSessionId != 0) captureSessionId
//            else AudioManager.AUDIO_SESSION_ID_GENERATE
//
//            if (outputTrack == null) {
//                val minBuffer = AudioTrack.getMinBufferSize(
//                    OUTPUT_SAMPLE_RATE,
//                    OUTPUT_CHANNEL_CONFIG,
//                    AUDIO_FORMAT
//                )
//                if (minBuffer == AudioTrack.ERROR || minBuffer == AudioTrack.ERROR_BAD_VALUE) {
//                    Log.e(TAG, "Error obteniendo buffer size mínimo")
//                    return@launch
//                }
//
//                val bufferSizeInBytes = maxOf(minBuffer * 2, OUTPUT_SAMPLE_RATE * 2)
//
//                outputTrack = AudioTrack.Builder()
//                    .setAudioAttributes(
//                        AudioAttributes.Builder()
//                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
//                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
//                            .build()
//                    )
//                    .setAudioFormat(
//                        AudioFormat.Builder()
//                            .setEncoding(AUDIO_FORMAT)
//                            .setSampleRate(OUTPUT_SAMPLE_RATE)
//                            .setChannelMask(OUTPUT_CHANNEL_CONFIG)
//                            .build()
//                    )
//                    .setBufferSizeInBytes(bufferSizeInBytes)
//                    .setTransferMode(AudioTrack.MODE_STREAM)
//                    .setSessionId(sessionId)
//                    .build()
//
//                if (outputTrack?.state != AudioTrack.STATE_INITIALIZED) {
//                    Log.e(TAG, "AudioTrack no se inicializó")
//                    outputTrack?.release()
//                    outputTrack = null
//                    return@launch
//                }
//
//                outputTrack?.setVolume(0.7f)
//                Log.d(TAG, "AudioTrack OK: sampleRate=$OUTPUT_SAMPLE_RATE, buffer=$bufferSizeInBytes")
//            }
//
//            val track = outputTrack ?: run {
//                Log.e(TAG, "AudioTrack nulo")
//                return@launch
//            }
//
//            // Jitter buffer
//            val jitterTargetBytes = (OUTPUT_SAMPLE_RATE * 2 * JITTER_TARGET_MS / 1000).toInt()
//            val minStartupBytes = (OUTPUT_SAMPLE_RATE * 2 * MIN_STARTUP_MS / 1000).toInt()
//            var accumulated = 0
//            val jitterBuffer = mutableListOf<ByteArray>()
//            val jitterStart = System.currentTimeMillis()
//
//            while (accumulated < jitterTargetBytes) {
//                val chunk = audioQueue.poll()
//                if (chunk != null) {
//                    jitterBuffer.add(chunk)
//                    accumulated += chunk.size
//                } else {
//                    if (accumulated >= minStartupBytes) break
//                    if (System.currentTimeMillis() - jitterStart > JITTER_TIMEOUT_MS) {
//                        Log.w(TAG, "Jitter timeout: solo $accumulated bytes")
//                        break
//                    }
//                    delay(5)
//                }
//            }
//
//            Log.d(TAG, "Jitter buffer: $accumulated bytes, chunks=${jitterBuffer.size}")
//
//            if (jitterBuffer.isEmpty() && audioQueue.isEmpty()) {
//                Log.d(TAG, "Sin audio inicial, esperando chunks...")
//                var waitAttempts = 0
//                while (jitterBuffer.isEmpty() && audioQueue.isEmpty() && isActive && waitAttempts < 100) {
//                    delay(50)
//                    waitAttempts++
//                }
//                if (jitterBuffer.isEmpty() && audioQueue.isEmpty()) {
//                    Log.w(TAG, "Timeout esperando audio inicial")
//                    return@launch
//                }
//            }
//
//            Log.d(TAG, "Iniciando playback")
//            audioManager.isSpeakerphoneOn = true
//            track.play()
//            isPlaying = true
//            playbackPaused = false
//
//            for (chunk in jitterBuffer) {
//                writeChunk(track, chunk)
//            }
//
//            var lastLogTime = 0L
//            val accumulateBuffer = ByteArray(ACCUMULATE_TARGET_BYTES)
//            accumulateOffset = 0
//            var consecutiveEmpty = 0
//            var lastDataReceivedTime = System.currentTimeMillis()
//            val PLAYBACK_TIMEOUT_MS = 10000L
//
//            while (isActive) {
//                val nowTime = System.currentTimeMillis()
//                if (nowTime - lastDataReceivedTime > PLAYBACK_TIMEOUT_MS) {
//                    Log.w(TAG, "Timeout playback: ${nowTime - lastDataReceivedTime}ms sin datos")
//                    break
//                }
//
//                if (accumulateOffset == 0 && audioQueue.isEmpty()) {
//                    consecutiveEmpty++
//                } else {
//                    consecutiveEmpty = 0
//                }
//
//                if (consecutiveEmpty > 20) {
//                    if (audioQueue.isNotEmpty()) {
//                        consecutiveEmpty = 0
//                        lastDataReceivedTime = nowTime
//                        if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
//                            track.flush()
//                            track.play()
//                            playbackPaused = false
//                            lastPacingTs = 0L
//                            pacedBytesSinceCheck = 0L
//                        }
//                        continue
//                    }
//
//                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
//                        val silence = ByteArray(ACCUMULATE_TARGET_BYTES)
//                        track.write(silence, 0, silence.size)
//                        lastPacingTs = 0L
//                        pacedBytesSinceCheck = 0L
//                    }
//
//                    if (turnCompleteReceived && audioQueue.isEmpty() && accumulateOffset == 0) {
//                        geminiTransmitting = false
//                        Log.d(TAG, "Playback terminado naturalmente (turnComplete + cola vacía)")
//                        break
//                    }
//                    delay(30)
//                    continue
//                }
//
//                val chunk = audioQueue.poll()
//                if (chunk == null) {
//                    if (accumulateOffset > 0) {
//                        writeChunk(track, accumulateBuffer.copyOf(accumulateOffset))
//                        accumulateOffset = 0
//                    }
//                    val now = System.currentTimeMillis()
//                    if (now - lastLogTime > 10000) {
//                        lastLogTime = now
//                        Log.v(TAG, "Buffer bajo, cola=${audioQueue.size}")
//                    }
//                    delay(WRITE_RETRY_MS)
//                    continue
//                }
//
//                lastDataReceivedTime = System.currentTimeMillis()
//
//                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
//                    track.flush()
//                    track.play()
//                    playbackPaused = false
//                    lastPacingTs = 0L
//                    pacedBytesSinceCheck = 0L
//                    Log.d(TAG, "Reanudando AudioTrack")
//                }
//
//                val spaceLeft = ACCUMULATE_TARGET_BYTES - accumulateOffset
//                if (chunk.size <= spaceLeft) {
//                    System.arraycopy(chunk, 0, accumulateBuffer, accumulateOffset, chunk.size)
//                    accumulateOffset += chunk.size
//                    if (accumulateOffset >= ACCUMULATE_TARGET_BYTES) {
//                        writeChunk(track, accumulateBuffer.copyOf(accumulateOffset))
//                        accumulateOffset = 0
//                    }
//                } else {
//                    if (accumulateOffset > 0) {
//                        System.arraycopy(chunk, 0, accumulateBuffer, accumulateOffset, spaceLeft)
//                        writeChunk(track, accumulateBuffer)
//                        System.arraycopy(chunk, spaceLeft, accumulateBuffer, 0, chunk.size - spaceLeft)
//                        accumulateOffset = chunk.size - spaceLeft
//                    } else {
//                        writeChunk(track, chunk)
//                    }
//                }
//
//                if (accumulateOffset > 0 || audioQueue.size > 0) {
//                    consecutiveEmpty = 0
//                }
//            }
//            isPlaying = false
//            playbackPaused = false
//            geminiTransmitting = false
//            Log.d(TAG, "Playback consumer terminado")
//        }
//    }
//
//    fun onGeminiTurnComplete() {
//        turnCompleteReceived = true
//        Log.d(TAG, "onGeminiTurnComplete: turnCompleteReceived=true")
//    }
//
//    private suspend fun writeChunk(track: AudioTrack, chunk: ByteArray) {
//        try {
//            val now = System.currentTimeMillis()
//            if (lastPacingTs == 0L) {
//                lastPacingTs = now
//                pacedBytesSinceCheck = 0
//            }
//
//            pacedBytesSinceCheck += chunk.size
//            val elapsed = now - lastPacingTs
//            val expectedBytes = (elapsed * OUTPUT_SAMPLE_RATE * 2 / 1000).toLong()
//            val excessBytes = pacedBytesSinceCheck - expectedBytes
//            val maxExcess = MAX_PENDING_MS * OUTPUT_SAMPLE_RATE * 2 / 1000
//
//            if (excessBytes > maxExcess) {
//                val sleepMs = (excessBytes * 1000) / (OUTPUT_SAMPLE_RATE * 2)
//                delay(sleepMs.coerceAtMost(200L))
//            }
//
//            var offset = 0
//            var remaining = chunk.size
//            while (remaining > 0) {
//                val written = track.write(chunk, offset, remaining)
//                if (written < 0) {
//                    Log.w(TAG, "AudioTrack.write error=$written")
//                    delay(WRITE_RETRY_MS)
//                    continue
//                }
//                offset += written
//                remaining -= written
//            }
//        } catch (e: Exception) {
//            Log.e(TAG, "Error write audio: ${e.message}")
//        }
//    }
//
//    fun stopPlayback() {
//        audioManager.isSpeakerphoneOn = false
//        playbackJob?.cancel()
//        playbackJob = null
//        audioQueue.clear()
//        try {
//            outputTrack?.let {
//                try {
//                    if (it.playState == AudioTrack.PLAYSTATE_PLAYING) {
//                        it.pause()
//                        it.flush()
//                        it.stop()
//                    }
//                } catch (e: Exception) {
//                    Log.e(TAG, "Error al detener: ${e.message}")
//                }
//                it.release()
//            }
//            outputTrack = null
//            isPlaying = false
//            playbackPaused = false
//            geminiTransmitting = false
//            lastPacingTs = 0L
//            pacedBytesSinceCheck = 0L
//        } catch (e: Exception) {
//            Log.e(TAG, "Error al detener playback: ${e.message}")
//        }
//        Log.d(TAG, "Playback detenido")
//    }
//
//    fun release() {
//        isStreaming = false
//        currentGeminiClient = null
//        geminiClient = null
//        try {
//            audioRecord?.stop()
//            audioRecord?.release()
//        } catch (_: Exception) {}
//        audioRecord = null
//        stopMicrophone()
//        stopPlayback()
//    }
//}