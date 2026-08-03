package com.example.myapplication.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.viewmodel.OnboardingStep
import com.example.myapplication.viewmodel.PassVm
import com.example.myapplication.ui.theme.LocalNexusColors

@Composable
fun LoginScreen(vm: PassVm, onFinish: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val nexusColors = LocalNexusColors.current

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.checkPermissions(context)
    }

    LaunchedEffect(Unit) {
        vm.checkPermissions(context)
        if (vm.micGranted && vm.overlayGranted) vm.nextStep()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NexusBackground()

        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            // Step indicator
            if (vm.currentStep != OnboardingStep.WELCOME && vm.currentStep != OnboardingStep.COMPLETE) {
                StepIndicator(currentStep = vm.currentStep, modifier = Modifier.padding(top = 16.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (vm.currentStep) {
                        OnboardingStep.WELCOME -> WelcomeStep(
                            onContinue = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.nextStep()
                            }
                        )
                        OnboardingStep.MIC -> MicStep(
                            isGranted = vm.micGranted,
                            onRequest = { launcher.launch(android.Manifest.permission.RECORD_AUDIO) },
                            onContinue = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.nextStep() }
                        )
                        OnboardingStep.OVERLAY_ACCESS -> OverlayAccessStep(
                            overlayGranted = vm.overlayGranted,
                            accessGranted = vm.accessGranted,
                            onRequestOverlay = {
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}"))
                                )
                            },
                            onRequestAccess = {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            },
                            onContinue = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.nextStep() },
                            onSkip = { vm.skipStep() }
                        )
                        OnboardingStep.OPTIONAL_PERMISSIONS -> OptionalPermissionsStep(
                            notifyGranted = vm.notifyGranted,
                            contactsGranted = vm.contactsGranted,
                            phoneGranted = vm.phoneGranted,
                            cameraGranted = vm.cameraGranted,
                            locationGranted = vm.locationGranted,
                            onRequestNotify = {
                                context.startActivity(
                                    Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
                                )
                            },
                            onRequestContacts = { launcher.launch(android.Manifest.permission.READ_CONTACTS) },
                            onRequestPhone = { launcher.launch(android.Manifest.permission.CALL_PHONE) },
                            onRequestCamera = { launcher.launch(android.Manifest.permission.CAMERA) },
                            onRequestLocation = { launcher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION) },
                            onContinue = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.finish(); onFinish() },
                            onSkip = { vm.finish(); onFinish() }
                        )
                        OnboardingStep.COMPLETE -> { }
                    }
            }

            // Bottom skip/continue buttons (shown inside each step)
        }
    }
}

@Composable
private fun StepIndicator(currentStep: OnboardingStep, modifier: Modifier = Modifier) {
    val nexusColors = LocalNexusColors.current
    val steps = listOf(OnboardingStep.MIC, OnboardingStep.OVERLAY_ACCESS, OnboardingStep.OPTIONAL_PERMISSIONS)
    val currentIndex = steps.indexOf(currentStep).coerceAtLeast(0) + 1

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Paso $currentIndex de ${steps.size}",
            color = nexusColors.textTertiary,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun WelcomeStep(onContinue: () -> Unit) {
    val nexusColors = LocalNexusColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(64.dp))

        Text(
            text = "Bienvenido a Nexus",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = nexusColors.textPrimary
        )
        Text(
            text = "Tu asistente personal por voz",
            fontSize = 16.sp,
            color = nexusColors.textTertiary,
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.height(48.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = nexusColors.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                FeatureRow(Icons.Outlined.Mic, "Comandos de voz", "Controla tu teléfono con la voz")
                Spacer(modifier = Modifier.height(12.dp))
                FeatureRow(Icons.Outlined.Layers, "Asistente flotante", "Accede desde cualquier app")
                Spacer(modifier = Modifier.height(12.dp))
                FeatureRow(Icons.Outlined.SmartToy, "Gemini AI", "Respuestas inteligentes")
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = nexusColors.accentCyan)
        ) {
            Text("Comenzar", color = nexusColors.textOnPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun MicStep(
    isGranted: Boolean,
    onRequest: () -> Unit,
    onContinue: () -> Unit
) {
    val nexusColors = LocalNexusColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        Box(
            modifier = Modifier
                .size(80.dp)
                .background(nexusColors.chipBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Mic,
                contentDescription = null,
                tint = if (isGranted) nexusColors.success else nexusColors.textTertiary,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Permiso de micrófono",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = nexusColors.textPrimary
        )
        Text(
            text = "Necesitamos acceso al micrófono para escuchar tus comandos de voz. Este permiso es esencial para el funcionamiento de Nexus.",
            fontSize = 14.sp,
            color = nexusColors.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                if (!isGranted) onRequest()
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isGranted) nexusColors.success else nexusColors.accentCyan
            )
        ) {
            Text(
                if (isGranted) "Concedido" else "Activar micrófono",
                color = nexusColors.textOnPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isGranted) {
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = nexusColors.accentCyan)
            ) {
                Text("Continuar", color = nexusColors.textOnPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun OverlayAccessStep(
    overlayGranted: Boolean,
    accessGranted: Boolean,
    onRequestOverlay: () -> Unit,
    onRequestAccess: () -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit
) {
    val nexusColors = LocalNexusColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        Text(
            text = "Funciones flotantes",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = nexusColors.textPrimary
        )
        Text(
            text = "Estos permisos permiten que Nexus aparezca sobre otras aplicaciones",
            fontSize = 14.sp,
            color = nexusColors.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        PermToggle(
            icon = Icons.Outlined.Layers,
            title = "Superposición",
            desc = "Muestra el orbe flotante sobre otras apps",
            isGranted = overlayGranted,
            onClick = { if (!overlayGranted) onRequestOverlay() }
        )
        Spacer(modifier = Modifier.height(12.dp))
        PermToggle(
            icon = Icons.Outlined.AccessibilityNew,
            title = "Accesibilidad",
            desc = "Permite automatizar acciones en la pantalla",
            isGranted = accessGranted,
            onClick = { if (!accessGranted) onRequestAccess() }
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = { onContinue() },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = nexusColors.accentCyan)
        ) {
            Text("Continuar", color = nexusColors.textOnPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        TextButton(onClick = onSkip) {
            Text("Saltar este paso", color = nexusColors.textTertiary)
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun OptionalPermissionsStep(
    notifyGranted: Boolean, contactsGranted: Boolean,
    phoneGranted: Boolean, cameraGranted: Boolean, locationGranted: Boolean,
    onRequestNotify: () -> Unit, onRequestContacts: () -> Unit,
    onRequestPhone: () -> Unit, onRequestCamera: () -> Unit,
    onRequestLocation: () -> Unit,
    onContinue: () -> Unit, onSkip: () -> Unit
) {
    val nexusColors = LocalNexusColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        Text(
            text = "Funciones adicionales",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = nexusColors.textPrimary
        )
        Text(
            text = "Permisos opcionales para una experiencia completa. Puedes activarlos después desde Ajustes.",
            fontSize = 14.sp,
            color = nexusColors.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        PermToggle(Icons.Outlined.Notifications, "Notificaciones", "Lee mensajes entrantes", notifyGranted, onRequestNotify)
        Spacer(modifier = Modifier.height(8.dp))
        PermToggle(Icons.Outlined.Contacts, "Contactos", "Identifica a quién llamar", contactsGranted, onRequestContacts)
        Spacer(modifier = Modifier.height(8.dp))
        PermToggle(Icons.Outlined.Phone, "Teléfono", "Inicia llamadas por voz", phoneGranted, onRequestPhone)
        Spacer(modifier = Modifier.height(8.dp))
        PermToggle(Icons.Outlined.CameraAlt, "Cámara", "Toma fotos por comando", cameraGranted, onRequestCamera)
        Spacer(modifier = Modifier.height(8.dp))
        PermToggle(Icons.Outlined.LocationOn, "Ubicación", "Busca lugares cerca de ti", locationGranted, onRequestLocation)

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = nexusColors.accentCyan)
        ) {
            Text("¡Listo!", color = nexusColors.textOnPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        TextButton(onClick = onSkip) {
            Text("Ahora no", color = nexusColors.textTertiary)
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, desc: String) {
    val nexusColors = LocalNexusColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(nexusColors.chipBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = nexusColors.accentCyan, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(title, color = nexusColors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(desc, color = nexusColors.textTertiary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun PermToggle(icon: ImageVector, title: String, desc: String, isGranted: Boolean, onClick: () -> Unit) {
    val nexusColors = LocalNexusColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = nexusColors.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { if (!isGranted) onClick() }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(nexusColors.chipBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = nexusColors.textTertiary, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = nexusColors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(desc, color = nexusColors.textTertiary, fontSize = 12.sp)
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isGranted) nexusColors.success else nexusColors.chipBorder),
                contentAlignment = Alignment.Center
            ) {
                if (isGranted) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        tint = nexusColors.textOnPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
