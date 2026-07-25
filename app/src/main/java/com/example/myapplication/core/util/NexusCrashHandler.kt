package com.example.myapplication.core.util

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NexusCrashHandler(private val appContext: Context) : Thread.UncaughtExceptionHandler {

    private val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault()).format(Date())
            val crashLog = buildString {
                appendLine("=== NEXUS CRASH ===")
                appendLine("Time: $timestamp")
                appendLine("Thread: ${thread.name} (${thread.id})")
                appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message}")
                appendLine("Stack trace:")
                throwable.stackTrace?.forEach { appendLine("  $it") }
                appendLine("Cause: ${throwable.cause?.message}")
            }

            Log.e("NEXUS_CRASH", crashLog)

            TelemetryClient.sendCrash("${throwable.javaClass.name}: ${throwable.message}")
            saveCrashLog(timestamp, crashLog)
            showCrashNotification(timestamp)
            scheduleServiceRestart()
        } catch (e: Exception) {
            Log.e("NEXUS_CRASH", "Error en crash handler: ${e.message}")
        }

        defaultHandler?.uncaughtException(thread, throwable)
    }

    private fun saveCrashLog(timestamp: String, log: String) {
        try {
            val dir = File(appContext.filesDir, "nexus_crashes")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "crash_$timestamp.txt")
            FileWriter(file).use { it.write(log) }
        } catch (_: Exception) {}
    }

    private fun showCrashNotification(timestamp: String) {
        try {
            val channelId = "nexus_crash_recovery"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId, "Recuperación de Nexus",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notificaciones cuando Nexus se recupera de un error"
                }
                val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.createNotificationChannel(channel)
            }

            val restartIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }

            val pendingIntent = PendingIntent.getActivity(
                appContext, 0, restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = Notification.Builder(appContext, channelId)
                .setContentTitle("Nexus se recuperó")
                .setContentText("La app tuvo un error inesperado y se reiniciará automáticamente")
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(9001, notification)
        } catch (_: Exception) {}
    }

    private fun scheduleServiceRestart() {
        try {
            val intent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            } ?: return

            val pendingIntent = PendingIntent.getActivity(
                appContext, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 2000,
                pendingIntent
            )
        } catch (_: Exception) {}
    }

    companion object {
        fun getSavedCrashLogs(context: Context): List<File> {
            val dir = File(context.filesDir, "nexus_crashes")
            if (!dir.exists()) return emptyList()
            return dir.listFiles()?.sortedByDescending { it.lastModified() }?.take(5) ?: emptyList()
        }

        fun clearOldCrashLogs(context: Context) {
            val dir = File(context.filesDir, "nexus_crashes")
            if (!dir.exists()) return
            dir.listFiles()?.forEach { file ->
                if (System.currentTimeMillis() - file.lastModified() > 7 * 24 * 60 * 60 * 1000L) {
                    file.delete()
                }
            }
        }
    }
}
