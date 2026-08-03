package com.example.myapplication.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

data class FeaturePermission(
    val permission: String,
    val featureName: String,
    val rationale: String
)

private val featurePermissions = mapOf(
    "Llamadas" to FeaturePermission(
        Manifest.permission.CALL_PHONE,
        "Llamadas",
        "Nexus necesita acceso a Teléfono para realizar llamadas por comando de voz."
    ),
    "Mensajes" to FeaturePermission(
        Manifest.permission.READ_CONTACTS,
        "Mensajes",
        "Nexus necesita acceso a Contactos para leer y enviar mensajes."
    ),
    "Música" to FeaturePermission(
        Manifest.permission.RECORD_AUDIO,
        "Música",
        "Nexus necesita el micrófono para identificar canciones."
    ),
    "Ubicación" to FeaturePermission(
        Manifest.permission.ACCESS_FINE_LOCATION,
        "Ubicación",
        "Nexus necesita acceso a Ubicación para buscar lugares cercanos."
    ),
    "Cámara" to FeaturePermission(
        Manifest.permission.CAMERA,
        "Cámara",
        "Nexus necesita acceso a la Cámara para tomar fotos por comando de voz."
    ),
    "Alarmas" to null,
    "Web" to null,
    "Traducción" to null
)

fun getFeaturePermission(featureTitle: String): FeaturePermission? = featurePermissions[featureTitle]

fun isPermissionGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
