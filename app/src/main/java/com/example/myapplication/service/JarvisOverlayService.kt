package com.example.myapplication.service

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.*
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.compositionContext
import androidx.lifecycle.*
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.core.app.NotificationCompat
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.myapplication.activity.JarActivity
import com.example.myapplication.core.audio.ContinuousVoiceEngine
import com.example.myapplication.ui.theme.NexusTheme
import com.example.myapplication.core.integrations.SearchResult
import com.example.myapplication.core.memory.ScreenMemory
import com.example.myapplication.core.util.NexusLogger
import com.example.myapplication.core.voice.JarvisState
import com.example.myapplication.core.voice.JarvisUi
import com.example.myapplication.core.voice.JarvisVoiceController
import com.example.myapplication.core.voice.PorcupineController
import com.example.myapplication.data.ChatDatabase
import com.example.myapplication.data.ChatRepository
import com.example.myapplication.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.firstOrNull


class JarvisOverlayService : Service(), JarvisUi, PorcupineController {

    // ── Ventana ──────────────────────────────────────────────────────────────
    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var overlayParams: WindowManager.LayoutParams? = null

    // ── Estado Compose ───────────────────────────────────────────────────────
    private val uiState   = JarvisOverlayUiState()
    private val barState  = ListeningBarState()

    private var stepsJob: Job? = null
    // ── Control ──────────────────────────────────────────────────────────────
    private var controller: JarvisVoiceController? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val mainHandler  = Handler(Looper.getMainLooper())
    private var voiceEngine: ContinuousVoiceEngine? = null

    @Volatile private var wakeWordPaused = false
    @Volatile private var isOverlayReady = false
    private var ultimoResultadoBusqueda: SearchResult? = null

    // Typewriter
    private var typewriterJob: Job? = null

    // Auto-hide timer for results panel
    private var panelAutoHideJob: Job? = null
    private val PANEL_AUTO_HIDE_DELAY_MS = 5000L

    // Watchdog timer global
    private var watchdogJob: Job? = null
    private val WATCHDOG_TIMEOUT_MS = 30_000L

    // Health check
    private var healthCheckJob: Job? = null

    companion object {
        private const val TAG           = "JARVIS_OVERLAY"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID   = "nexus_overlay"
        private const val PREFS_NAME   = "nexus_overlay_state"
    }
    private val chatRepository by lazy { ChatRepository(this) }
    // ── Lifecycle owner para ComposeView (requerido fuera de Activity) ───────
    private val lifecycleOwner = ServiceLifecycleOwner()

    // ────────────────────────────────────────────────────────────────────────
    // LIFECYCLE
    // ────────────────────────────────────────────────────────────────────────
    private val whatsappPreviewReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "JARVIS.SHOW_WHATSAPP_PREVIEW") {
                val contact = intent.getStringExtra("contact") ?: return
                val message = intent.getStringExtra("message") ?: return
                NexusLogger.d(TAG, "Mostrando preview de WhatsApp para $contact")
                mainHandler.post {
                    uiState.pendingWhatsappContact = contact
                    uiState.pendingWhatsappMessage = message
                    uiState.showWhatsappPreview = true
                    uiState.showPanel = true
                    showOverlay()
                    syncOverlayTouchable()
                }
            }
        }
    }

    private val compactModeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val compact = intent?.getBooleanExtra("compact", false) ?: return
            mainHandler.post {
                uiState.showCompactOrb = compact
                syncOverlayTouchable()
            }
        }
    }

    // ── TOUCH PASSTHROUGH: el overlay solo captura toques si hay UI interactiva ──
    // FLAG_NOT_TOUCHABLE → los toques atraviesan la ventana y llegan a la app de abajo.
    private fun setOverlayTouchable(touchable: Boolean) {
        overlayParams?.let { params ->
            params.flags = if (touchable)
                params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            else
                params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            runCatching { windowManager?.updateViewLayout(composeView, params) }
        }
    }

    // Regla: touchable SOLO si hay panel interactivo y NO estamos en modo compacto
    // (modo compacto = ejecutando acciones → nunca bloquear toques).
    private fun syncOverlayTouchable() {
        val interactivo = uiState.showPanel ||
                uiState.showWhatsappPreview ||
                uiState.showConversation ||
                uiState.showMusicResult
        setOverlayTouchable(!uiState.showCompactOrb && interactivo)
    }
    override fun onCreate() {
        super.onCreate()
        NexusLogger.d(TAG, "Servicio creado")
        startForeground(NOTIFICATION_ID, createNotification())
        lifecycleOwner.start()
        restoreSavedState()

        serviceScope.launch {
            delay(300)
            createOverlay()
            delay(600)
            initController()
        }

        registerReceiver(whatsappPreviewReceiver, IntentFilter("JARVIS.SHOW_WHATSAPP_PREVIEW"),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Context.RECEIVER_NOT_EXPORTED else 0)
        registerReceiver(compactModeReceiver, IntentFilter("JARVIS.SET_COMPACT_MODE"),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Context.RECEIVER_NOT_EXPORTED else 0)

        startWatchdog()
        startHealthCheck()
    }

    private fun initController() {
        if (!isOverlayReady) {
            NexusLogger.w(TAG, "Overlay no listo, reintentando en 1s...")
            mainHandler.postDelayed({ initController() }, 1000)
            return
        }
        try {
            controller = JarvisVoiceController(
                context = this,
                ui = this,
                scope = serviceScope,
                porcupineController = this,
                uiState = uiState,
                chatRepository = chatRepository
            )
            controller?.let { ctrl ->
                forceOpenDatabase()
                ctrl.init()
                showOverlay()
            }
            uiState.transcription = "Di 'Hey Nexus' para activarme"
            NexusLogger.d(TAG, "Controlador inicializado correctamente")
        } catch (e: Exception) {
            NexusLogger.e(TAG, "Error iniciando controlador: ${e.message}", e)
            mainHandler.postDelayed({ initController() }, 3000)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        watchdogJob?.cancel()
        healthCheckJob?.cancel()
        runCatching { unregisterReceiver(whatsappPreviewReceiver) }
        runCatching { unregisterReceiver(compactModeReceiver) }
        controller?.destroy()
        controller = null
        composeView?.let {
            runCatching { windowManager?.removeView(it) }
        }
        lifecycleOwner.stop()
        serviceScope.cancel()
        NexusLogger.d(TAG, "Servicio destruido")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun updateUserTranscription(text: String) {
        mainHandler.post {
            if (!isOverlayReady) return@post
            uiState.userTranscription = text
            if (text.isNotBlank()) {
                mainHandler.removeCallbacksAndMessages("HIDE_UI_IDLE")
                resetWatchdog()
            }
        }
    }

    private fun forceOpenDatabase() {
        runCatching {
            val db = ChatDatabase.getDatabase(this)
            val dao = db.chatMessageDao()
            serviceScope.launch {
                val sessionId = chatRepository.getSessionId()
                val count = dao.getMessagesForSession(sessionId).firstOrNull()?.size ?: 0
                NexusLogger.d(TAG, "Base de datos abierta, mensajes: $count")
            }
        }.onFailure { e ->
            NexusLogger.e(TAG, "Error abriendo BD: ${e.message}", e)
        }
    }

    // ────────────────────────────────────────────────────────────────────────
    // CREAR OVERLAY
    // ────────────────────────────────────────────────────────────────────────

    private fun createOverlay() {
        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

            composeView = ComposeView(this).apply {
                setContent {
                    NexusTheme {
                        JarvisOverlayContent(
                            uiState = uiState,
                            barState = barState,
                            chatRepository = chatRepository,
                            onMicClick = { onWakeWordDetected() },
                            onPauseClick = {
                                controller?.let {
                                    it.detenerAudio()
                                    renderState(JarvisState.IDLE)
                                }
                            },
                            onBackgroundClick = { handleBackgroundDismiss() },
                            onPanelTouch = { resetPanelAutoHideTimer() },
                            onOrbClick = {
                                composeView?.apply {
                                    visibility = View.GONE
                                    alpha = 0f
                                }
                                controller?.detenerSesionCompleta()
                                val intent = Intent(this@JarvisOverlayService, JarActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                    putExtra("reset_to_wakeword", true)
                                }
                                startActivity(intent)
                            },
                            onSendMessage = { text ->
                                controller?.enviarComandoAlServidor(text)
                            }
                        )
                    }
                }
            }

            composeView?.let { view ->
                view.setViewTreeLifecycleOwner(lifecycleOwner)
                view.setViewTreeSavedStateRegistryOwner(lifecycleOwner)

                val coroutineContext = AndroidUiDispatcher.CurrentThread
                val runRecomposeScope = CoroutineScope(coroutineContext)
                val recomposer = Recomposer(coroutineContext)
                view.compositionContext = recomposer
                runRecomposeScope.launch { recomposer.runRecomposeAndApplyChanges() }
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            )
            params.gravity = Gravity.BOTTOM
            overlayParams = params

            windowManager?.addView(composeView, params)
            composeView?.visibility = View.GONE
            isOverlayReady = true
            NexusLogger.d(TAG, "Overlay Compose creado")
        } catch (e: Exception) {
            NexusLogger.e(TAG, "Error creando overlay: ${e.message}", e)
            isOverlayReady = false
        }
    }

    private fun handleBackgroundDismiss() {
        NexusLogger.d(TAG, "Clic en fondo - ocultando panel, wake word activo")
        mainHandler.removeCallbacksAndMessages(null)
        resetWatchdog()

        controller?.volverAWakeWordPorClicAfuera()

        mainHandler.post {
            uiState.applyJarvisState(JarvisState.IDLE)
            uiState.clearPanel()
            uiState.clearMusicResult()
            uiState.showWhatsappPreview = false
            uiState.showPanel = false
            uiState.userTranscription = ""
            uiState.processingSteps = emptyList()
            uiState.imageUrls = emptyList()
            uiState.sourceUrls = emptyList()
            uiState.pendingWhatsappContact = ""
            uiState.pendingWhatsappMessage = ""

            syncOverlayTouchable()
            barState.updateProgress(0.15f)

            resumeWakeWordDetection()
        }

        NexusLogger.d(TAG, "Panel ocultado - modo wake word activo con barra visible")
    }

    // ────────────────────────────────────────────────────────────────────────
    // JarvisUi
    // ────────────────────────────────────────────────────────────────────────

    override fun showText(text: String) {
        val t = text.lowercase().trim()
        if (listOf("salir", "salir.", "adiós", "adios", "hasta luego").any { it == t }) {
            endSession(); return
        }
        mainHandler.post {
            if (!isOverlayReady) return@post
            uiState.applyText(text)
            uiState.showPanel = true
            showOverlay()
            syncOverlayTouchable()
            resetWatchdog()
        }
    }

    override fun showImages(urls: List<String>) {
        mainHandler.post {
            if (!isOverlayReady) return@post
            uiState.applyImages(urls)
            resetWatchdog()
        }
    }

    override fun renderState(state: JarvisState) {
        mainHandler.post {
            if (!isOverlayReady) return@post

            if (uiState.showMusicResult && state == JarvisState.IDLE) {
                uiState.showPanel = true; return@post
            }
            if (uiState.showWhatsappPreview && state == JarvisState.IDLE) {
                uiState.showPanel = true; return@post
            }
            if (uiState.fullHtmlText.isNotBlank() && state == JarvisState.IDLE) {
                uiState.showPanel = true; return@post
            }

            uiState.applyJarvisState(state)
            syncOverlayTouchable()
            barState.animateWithEnergy(when (state) {
                JarvisState.LISTENING -> 0.7f
                JarvisState.THINKING  -> 0.4f
                JarvisState.SPEAKING  -> 0.6f
                JarvisState.IDLE      -> 0.15f
            })

            if (state == JarvisState.IDLE) {
                resumeWakeWordDetection()
            }
            resetWatchdog()
            mainHandler.removeCallbacksAndMessages("HIDE_UI_IDLE")
        }
    }

    override fun updateORB(rms: Float) {
        mainHandler.post {
            if (!isOverlayReady) return@post
            val energy = (rms / 15f).coerceIn(0f, 1f)
            barState.updateProgress(energy)
            if (uiState.jarvisState == JarvisState.LISTENING) barState.animateWithEnergy(energy)
        }
    }

    override fun hideOverlayFromTimeout() {
        mainHandler.post {
            if (!isOverlayReady) return@post
            if (uiState.jarvisState != JarvisState.IDLE) {
                renderState(JarvisState.IDLE)
            }
        }
    }

    override fun showSearchResult(
        textoCompleto: String,
        fuentes: List<String>,
        imagenes: List<String>,
        preguntas: List<String>,
        html: String
    ) {
        mainHandler.post {
            if (!isOverlayReady) return@post

            stepsJob?.cancel()
            typewriterJob?.cancel()

            uiState.showPanel = true
            uiState.imageUrls = imagenes.take(6)
            uiState.sourceUrls = fuentes
            uiState.typewriterText = ""
            uiState.fullHtmlText = html.ifBlank { textoCompleto }
            showOverlay()
            syncOverlayTouchable()
            startPanelAutoHideTimer()
            resetWatchdog()
        }
    }

    fun startPanelAutoHideTimer() {
        panelAutoHideJob?.cancel()
        val delayMs = if (uiState.fullHtmlText.length > 100) PANEL_AUTO_HIDE_DELAY_MS * 2 else PANEL_AUTO_HIDE_DELAY_MS
        panelAutoHideJob = serviceScope.launch {
            delay(delayMs)
            if (uiState.showPanel && !uiState.showConversation) {
                uiState.showPanel = false
                syncOverlayTouchable()
            }
        }
    }

    fun resetPanelAutoHideTimer() {
        if (uiState.showPanel) {
            startPanelAutoHideTimer()
        }
    }

    private fun ocultarPanelResultados() {
        uiState.hidePanel()
    }

    // ────────────────────────────────────────────────────────────────────────
    // WATCHDOG — Timeout global de operación
    // ────────────────────────────────────────────────────────────────────────

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = serviceScope.launch {
            while (isActive) {
                delay(WATCHDOG_TIMEOUT_MS)
                if (uiState.jarvisState != JarvisState.IDLE) {
                    //  No interrumpir sesiones de Gemini Live
                    if (controller?.geminiLiveActive == true) {
                        resetWatchdog()
                        continue
                    }
                    NexusLogger.w(TAG, "Watchdog: operación excedió $WATCHDOG_TIMEOUT_MS ms, volviendo a IDLE")
                    mainHandler.post {
                        renderState(JarvisState.IDLE)
                        controller?.resetCompleto()
                    }
                }
            }
        }
    }

    private fun resetWatchdog() {
        watchdogJob?.cancel()
        startWatchdog()
    }

    // ────────────────────────────────────────────────────────────────────────
    // HEALTH CHECK — Verificación periódica de componentes
    // ────────────────────────────────────────────────────────────────────────

    private fun startHealthCheck() {
        healthCheckJob?.cancel()
        healthCheckJob = serviceScope.launch {
            while (isActive) {
                delay(60_000L)
                performHealthCheck()
            }
        }
    }

    private suspend fun performHealthCheck() {
        if (!isOverlayReady) {
            NexusLogger.w(TAG, "HealthCheck: overlay no listo, reintentando...")
            createOverlay()
            return
        }

        val ctrl = controller
        if (ctrl == null) {
            NexusLogger.w(TAG, "HealthCheck: controller nulo, reinicializando...")
            initController()
            return
        }

        if (uiState.jarvisState == JarvisState.IDLE && !wakeWordPaused) {
            NexusLogger.d(TAG, "HealthCheck: todo OK (IDLE, wake word activo)")
        }
    }

    // ────────────────────────────────────────────────────────────────────────
    // STATE PERSISTENCE — Guardar/Restaurar estado del overlay
    // ────────────────────────────────────────────────────────────────────────

    private fun getPrefs(): SharedPreferences {
        return getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun restoreSavedState() {
        val prefs = getPrefs()
        val savedText = prefs.getString("fullHtmlText", "") ?: ""
        if (savedText.isNotBlank()) {
            uiState.fullHtmlText = savedText
            uiState.showPanel = true
            uiState.transcription = prefs.getString("transcription", "") ?: ""
            syncOverlayTouchable()
            NexusLogger.d(TAG, "Estado restaurado desde SharedPreferences")
        }
        prefs.edit().clear().apply()
    }

    // ────────────────────────────────────────────────────────────────────────
    // WAKE WORD / SESIÓN
    // ────────────────────────────────────────────────────────────────────────

    private fun onWakeWordDetected() {
        showOverlay()
        uiState.userTranscription = ""
        uiState.clearPanel()
        uiState.showPanel = false
        uiState.applyJarvisState(JarvisState.LISTENING)
        syncOverlayTouchable()
        barState.animateWithEnergy(0.7f)
        controller?.detenerSesionCompleta()
        serviceScope.launch {
            val ctrl = controller ?: return@launch
            if (ctrl.usarGeminiLive) {
                ctrl.startGeminiLive()
            } else {
                ctrl.startInteraction()
            }
        }
        resetWatchdog()
    }

    // ────────────────────────────────────────────────────────────────────────
    // OVERLAY SHOW / HIDE
    // ────────────────────────────────────────────────────────────────────────
    override fun updateProcessingSteps(steps: List<ProcessingStep>) {
        stepsJob?.cancel()
        stepsJob = serviceScope.launch {
            uiState.processingSteps = steps
        }
        resetWatchdog()
    }

    private fun showOverlay() {
        if (!isOverlayReady) return
        composeView?.let {
            if (it.visibility != View.VISIBLE) {
                it.visibility = View.VISIBLE
                it.alpha = 0f
                it.animate().alpha(1f).setDuration(300).start()
            } else {
                it.alpha = 1f
            }
        }
    }

    private fun hideOverlay() {
        if (!isOverlayReady) return
        setOverlayTouchable(false)
        composeView?.let {
            it.animate().alpha(0f).setDuration(200).withEndAction {
                it.visibility = View.GONE
                controller?.detenerSesionCompleta()
                wakeWordPaused = true
                resumeWakeWordDetection()
            }.start()
        }
    }

    // ────────────────────────────────────────────────────────────────────────
    // Utilidades
    // ────────────────────────────────────────────────────────────────────────

    fun mostrarResultadoBusquedaCompleto(resultado: SearchResult) {
        ultimoResultadoBusqueda = resultado
        showText(resultado.content)
        if (resultado.imageUrls.isNotEmpty()) showImages(resultado.imageUrls)
    }

    fun procesarComandoVozUI(textoHablado: String): Boolean {
        val comando = textoHablado.lowercase().trim()
        if (comando.contains("copiar texto") || comando.contains("copia el texto")) {
            ultimoResultadoBusqueda?.let { ejecutarCopiarTexto(it.content) }
                ?: uiState.transcription.takeIf { it.isNotBlank() }?.let { ejecutarCopiarTexto(it) }
            return true
        }
        if (comando.contains("ver más") || comando.contains("ver mas") || comando.contains("abrir enlaces")) {
            ultimoResultadoBusqueda?.let { ejecutarAbrirNavegador(it.urls) }
                ?: showText("No tengo enlaces guardados.")
            return true
        }
        return false
    }

    private fun ejecutarCopiarTexto(texto: String) {
        if (texto.isBlank()) return
        runCatching {
            (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                .setPrimaryClip(android.content.ClipData.newPlainText("Nexus", texto))
        }
        renderState(JarvisState.IDLE)
        showText("¡Texto copiado!")
    }

    private fun ejecutarAbrirNavegador(urls: List<String>) {
        val query = ultimoResultadoBusqueda?.query ?: ""
        val url = if (query.isNotBlank()) "https://www.google.com/search?q=${Uri.encode(query)}"
        else if (urls.isNotEmpty()) urls.first()
        else "https://www.google.com"
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
            renderState(JarvisState.IDLE)
        }.onFailure { e ->
            NexusLogger.e(TAG, "Error abriendo navegador: ${e.message}", e)
        }
    }

    private fun endSession() { stopSelf() }

    // ────────────────────────────────────────────────────────────────────────
    // PorcupineController
    // ────────────────────────────────────────────────────────────────────────

    override fun pausarPorcupine()      { wakeWordPaused = true }
    override fun reanudarPorcupine()    { if (wakeWordPaused) wakeWordPaused = false }
    override fun esPorcupinePausado()   = wakeWordPaused

    private fun resumeWakeWordDetection() {
        if (wakeWordPaused && composeView?.visibility != View.VISIBLE) {
            wakeWordPaused = false
            NexusLogger.d(TAG, "Wake word reanudado")
        }
    }

    // ────────────────────────────────────────────────────────────────────────
    // JarvisUi — stubs
    // ────────────────────────────────────────────────────────────────────────

    override fun setOrbVisibility(visible: Boolean) {
        if (visible) {
            showOverlay()
            syncOverlayTouchable()
        } else if (!uiState.showMusicResult) {
            hideOverlay()
        }
    }
    override fun onRecognizerReady()                 {}
    override fun getCurrentScreenText(): List<String> = ScreenMemory.lastSeenTexts
    override fun showToast(text: String)             {}
    override fun getDisplayedText(): String          = uiState.transcription

    // ────────────────────────────────────────────────────────────────────────
    // NOTIFICACIÓN
    // ────────────────────────────────────────────────────────────────────────

    private fun createNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Nexus Assistant",
                NotificationManager.IMPORTANCE_LOW).apply { description = "Nexus está activo" }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Nexus Activo")
            .setContentText("Escuchando 'Hey Nexus'")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// LifecycleOwner + SavedStateRegistryOwner para usar ComposeView en un Service
// ─────────────────────────────────────────────────────────────────────────────
internal class ServiceLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry  = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore     = ViewModelStore()
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    fun start() {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }
}