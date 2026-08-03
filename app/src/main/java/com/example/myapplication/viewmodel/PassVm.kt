package com.example.myapplication.viewmodel

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel

enum class OnboardingStep {
    WELCOME,
    MIC,
    OVERLAY_ACCESS,
    OPTIONAL_PERMISSIONS,
    COMPLETE
}

data class PermissionItem(
    val title: String,
    val description: String,
    val isGranted: Boolean = false
)

class PassVm : ViewModel() {

    var currentStep by mutableStateOf(OnboardingStep.WELCOME)
        private set

    var micGranted by mutableStateOf(false)
        private set
    var overlayGranted by mutableStateOf(false)
        private set
    var accessGranted by mutableStateOf(false)
        private set
    var notifyGranted by mutableStateOf(false)
        private set
    var contactsGranted by mutableStateOf(false)
        private set
    var phoneGranted by mutableStateOf(false)
        private set
    var cameraGranted by mutableStateOf(false)
        private set
    var locationGranted by mutableStateOf(false)
        private set

    val canContinue: Boolean
        get() = micGranted

    val canSkipStep: Boolean
        get() = currentStep != OnboardingStep.MIC

    fun nextStep() {
        currentStep = when (currentStep) {
            OnboardingStep.WELCOME -> OnboardingStep.MIC
            OnboardingStep.MIC -> OnboardingStep.OVERLAY_ACCESS
            OnboardingStep.OVERLAY_ACCESS -> OnboardingStep.OPTIONAL_PERMISSIONS
            OnboardingStep.OPTIONAL_PERMISSIONS -> OnboardingStep.COMPLETE
            OnboardingStep.COMPLETE -> OnboardingStep.COMPLETE
        }
    }

    fun skipStep() {
        if (canSkipStep) nextStep()
    }

    fun finish() {
        currentStep = OnboardingStep.COMPLETE
    }

    fun checkPermissions(context: Context) {
        micGranted = hasPerm(context, Manifest.permission.RECORD_AUDIO)
        overlayGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
            Settings.canDrawOverlays(context) else true
        accessGranted = isAccessEnabled(context)
        notifyGranted = isNotifyEnabled(context)
        contactsGranted = hasPerm(context, Manifest.permission.READ_CONTACTS)
        phoneGranted = hasPerm(context, Manifest.permission.CALL_PHONE)
        cameraGranted = hasPerm(context, Manifest.permission.CAMERA)
        locationGranted = hasPerm(context, Manifest.permission.ACCESS_FINE_LOCATION)
    }

    private fun hasPerm(context: Context, p: String) =
        ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    private fun isAccessEnabled(context: Context): Boolean {
        val expected = ComponentName(context, com.example.myapplication.service.MyAccessibilityService::class.java)
            .flattenToString()
        val enabled = Settings.Secure.getString(context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun isNotifyEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return flat?.contains(context.packageName) == true
    }
}
