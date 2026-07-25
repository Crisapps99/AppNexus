package com.example.myapplication.core.util

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NexusLogger {
    private const val MAX_LOG_SIZE = 1024 * 50
    private const val MAX_LOG_FILES = 3
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(tag, message, throwable)
        } else {
            Log.e(tag, message)
        }
        writeToFile("E", tag, message + (throwable?.let { "\n${it.stackTraceToString()}" } ?: ""))
        TelemetryClient.sendLog("error", "[$tag] $message")
    }

    fun w(tag: String, message: String) {
        Log.w(tag, message)
        writeToFile("W", tag, message)
        TelemetryClient.sendLog("warn", "[$tag] $message")
    }

    fun i(tag: String, message: String) {
        Log.i(tag, message)
    }

    fun d(tag: String, message: String) {
        Log.d(tag, message)
    }

    private fun writeToFile(level: String, tag: String, message: String) {
        val ctx = appContext ?: return
        try {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
            val dateStr = dateFormat.format(Date())
            val timeStr = timeFormat.format(Date())

            val dir = File(ctx.filesDir, "nexus_logs")
            if (!dir.exists()) dir.mkdirs()

            val logFile = File(dir, "nexus_$dateStr.log")
            val entry = "[$timeStr][$level][$tag] $message\n"

            if (logFile.exists() && logFile.length() > MAX_LOG_SIZE) {
                rotateLogs(dir, dateStr)
            }

            FileWriter(logFile, true).use { it.write(entry) }
        } catch (_: Exception) {}
    }

    private fun rotateLogs(dir: File, dateStr: String) {
        val existing = dir.listFiles { f -> f.name.startsWith("nexus_$dateStr") }
        existing?.forEachIndexed { index, file ->
            val rotated = File(dir, "nexus_${dateStr}_$index.log")
            file.renameTo(rotated)
        }
        val allFiles = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (allFiles.size > MAX_LOG_FILES) {
            allFiles.drop(MAX_LOG_FILES).forEach { it.delete() }
        }
    }

    fun getRecentLogs(context: Context, maxLines: Int = 100): String {
        val dir = File(context.filesDir, "nexus_logs")
        if (!dir.exists()) return "No logs available"
        val latestFile = dir.listFiles()?.maxByOrNull { it.lastModified() } ?: return "No log files"
        return try {
            val lines = latestFile.readLines()
            lines.takeLast(maxLines).joinToString("\n")
        } catch (_: Exception) { "Error reading logs" }
    }
}
