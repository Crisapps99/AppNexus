package com.example.myapplication.core.util

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object TelemetryClient {
    private var baseUrl: String = "http://10.0.2.2:8001"
    private val client = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .writeTimeout(2, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val scope = CoroutineScope(Dispatchers.IO)
    private var enabled = true

    fun init(context: Context, host: String = "10.0.2.2", port: Int = 8001) {
        baseUrl = "http://$host:$port"
    }

    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    fun sendState(state: String) {
        if (!enabled) return
        scope.launch {
            try {
                val json = JSONObject().apply { put("state", state) }
                val body = json.toString().toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url("$baseUrl/api/state")
                    .post(body)
                    .build()
                client.newCall(request).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun sendLog(level: String, msg: String) {
        if (!enabled) return
        scope.launch {
            try {
                val json = JSONObject().apply {
                    put("level", level)
                    put("msg", msg)
                }
                val body = json.toString().toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url("$baseUrl/api/log")
                    .post(body)
                    .build()
                client.newCall(request).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun sendMetric(type: String, value: Number) {
        if (!enabled) return
        scope.launch {
            try {
                val json = JSONObject().apply {
                    put("type", type)
                    put("value", value)
                }
                val body = json.toString().toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url("$baseUrl/api/metric")
                    .post(body)
                    .build()
                client.newCall(request).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun sendPeripheral(name: String, status: String) {
        if (!enabled) return
        scope.launch {
            try {
                val json = JSONObject().apply {
                    put("name", name)
                    put("status", status)
                }
                val body = json.toString().toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url("$baseUrl/api/peripheral")
                    .post(body)
                    .build()
                client.newCall(request).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun sendCommand(text: String, confidence: Float? = null, response: String? = null, mode: String? = null) {
        if (!enabled) return
        scope.launch {
            try {
                val json = JSONObject().apply {
                    put("text", text)
                    confidence?.let { put("confidence", it) }
                    response?.let { put("response", it) }
                    mode?.let { put("mode", it) }
                }
                val body = json.toString().toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url("$baseUrl/api/command")
                    .post(body)
                    .build()
                client.newCall(request).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun sendCrash(msg: String) {
        if (!enabled) return
        scope.launch {
            try {
                val json = JSONObject().apply { put("msg", msg) }
                val body = json.toString().toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url("$baseUrl/api/crash")
                    .post(body)
                    .build()
                client.newCall(request).execute().close()
            } catch (_: Exception) {}
        }
    }
}
