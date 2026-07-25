package com.example.myapplication.api

import retrofit2.Response
import retrofit2.http.*

interface BackendClassifierService {
    @POST("classify-action")
    suspend fun classifyAction(@Body request: ClassifyActionRequest): Response<ClassifyActionResponse>
}

data class ClassifyActionRequest(
    val comando: String,
    val session_id: String? = null,
    val contexto: Map<String, Any>? = null
)

data class ClassifyActionResponse(
    val success: Boolean,
    val intent: String,
    val params: Map<String, Any>?,
    val payload: List<Map<String, Any>>?,
    val confianza: Double,
    val response_text: String = "",
    val error: String? = null
)