package com.example.myapplication

import android.app.Application
import android.util.Log
import com.example.myapplication.core.util.NexusCrashHandler
import com.example.myapplication.core.util.NexusLogger
import com.example.myapplication.core.util.TelemetryClient
import com.example.myapplication.utils.ThemeStateManager
import com.example.myapplication.utils.ThemeUtils
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth


class JarApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        ThemeUtils.applyTheme(this)
        ThemeStateManager.init(this)

        NexusLogger.init(this)
        TelemetryClient.init(this)
        NexusLogger.d("JAR_APP", "Inicializando Nexus...")

        Thread.setDefaultUncaughtExceptionHandler(
            NexusCrashHandler(this)
        )
        NexusLogger.d("JAR_APP", "Crash handler instalado")

        runCatching {
            FirebaseApp.initializeApp(this)
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            FirebaseAuth.getInstance().signInAnonymously()
            NexusLogger.d("JAR_APP", "Firebase inicializado correctamente")
        }.onFailure { e ->
            NexusLogger.e("JAR_APP", "Error inicializando Firebase: ${e.message}", e)
        }
    }
}
