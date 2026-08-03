package com.example.myapplication.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import com.example.myapplication.data.ChatRepository
import com.example.myapplication.utils.ThemeStateManager
import kotlinx.coroutines.launch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.LocalNexusColors
import com.example.myapplication.ui.theme.NexusColors
import com.example.myapplication.utils.SettingsManager

private data class PermissionState(
    val title: String,
    val icon: ImageVector,
    val isGranted: Boolean,
    val onClick: () -> Unit,
    val onToggle: () -> Unit = onClick
)

@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onThemeChanged: (Boolean) -> Unit,
    onOrbSizeChanged: (Int) -> Unit
) {
    val nexusColors = LocalNexusColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val repo = remember { ChatRepository(context) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var micGranted by remember { mutableStateOf(checkMicPermission(context)) }
    var overlayGranted by remember { mutableStateOf(checkOverlayPermission(context)) }
    var accessibilityGranted by remember { mutableStateOf(checkAccessibilityPermission(context)) }
    var notificationGranted by remember { mutableStateOf(checkNotificationPermission(context)) }
    var contactsGranted by remember { mutableStateOf(checkContactsPermission(context)) }
    var phoneGranted by remember { mutableStateOf(checkPhonePermission(context)) }
    var cameraGranted by remember { mutableStateOf(checkCameraPermission(context)) }
    var locationGranted by remember { mutableStateOf(checkLocationPermission(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        micGranted = checkMicPermission(context)
        contactsGranted = checkContactsPermission(context)
        phoneGranted = checkPhonePermission(context)
        cameraGranted = checkCameraPermission(context)
        locationGranted = checkLocationPermission(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                micGranted = checkMicPermission(context)
                overlayGranted = checkOverlayPermission(context)
                accessibilityGranted = checkAccessibilityPermission(context)
                notificationGranted = checkNotificationPermission(context)
                contactsGranted = checkContactsPermission(context)
                phoneGranted = checkPhonePermission(context)
                cameraGranted = checkCameraPermission(context)
                locationGranted = checkLocationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var sensitivity by remember { mutableIntStateOf(SettingsManager.getSensitivity(context)) }
    var selectedLanguage by remember { mutableStateOf(SettingsManager.getLanguage(context)) }
    var alwaysListening by remember { mutableStateOf(SettingsManager.isAlwaysListening(context)) }
    var isDarkMode by remember { mutableStateOf(SettingsManager.getDarkMode(context)) }
    var orbSize by remember { mutableIntStateOf(SettingsManager.getOrbSize(context)) }

    val sectionTitleColor = Color.White
    val cardBg = nexusColors.settingsCardBg
    val cardBorder = nexusColors.settingsBorder
    val iconBg = nexusColors.settingsIconBg
    val textPrimary = nexusColors.textPrimary
    val textSecondary = nexusColors.textSecondary

    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        HeaderBar(onBackClick = onBackClick, title = "Ajustes", nexusColors)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            SectionTitle("Permisos esenciales", sectionTitleColor)
            PermissionCard(
                context = context,
                permissions = listOf(
                    PermissionState("Micrófono", Icons.Outlined.Mic, micGranted,
                        onClick = { openAppSettings(context) },
                        onToggle = { permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO) }),
                    PermissionState("Superposición", Icons.Outlined.Layers, overlayGranted,
                        onClick = { openOverlaySettings(context) },
                        onToggle = { openOverlaySettings(context) }),
                    PermissionState("Accesibilidad", Icons.Outlined.AccessibilityNew, accessibilityGranted,
                        onClick = { openAccessibilitySettings(context) },
                        onToggle = { openAccessibilitySettings(context) }),
                    PermissionState("Notificaciones", Icons.Outlined.Notifications, notificationGranted,
                        onClick = { openNotificationSettings(context) },
                        onToggle = { openNotificationSettings(context) }),
                    PermissionState("Contactos", Icons.Outlined.Contacts, contactsGranted,
                        onClick = { openAppSettings(context) },
                        onToggle = { permissionLauncher.launch(android.Manifest.permission.READ_CONTACTS) }),
                    PermissionState("Teléfono", Icons.Outlined.Phone, phoneGranted,
                        onClick = { openAppSettings(context) },
                        onToggle = { permissionLauncher.launch(android.Manifest.permission.CALL_PHONE) }),
                    PermissionState("Cámara", Icons.Outlined.CameraAlt, cameraGranted,
                        onClick = { openAppSettings(context) },
                        onToggle = { permissionLauncher.launch(android.Manifest.permission.CAMERA) }),
                    PermissionState("Ubicación", Icons.Outlined.LocationOn, locationGranted,
                        onClick = { openAppSettings(context) },
                        onToggle = { permissionLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION) }),
                ),
                cardBg = cardBg, cardBorder = cardBorder, iconBg = iconBg,
                textPrimary = textPrimary, textSecondary = textSecondary, nexusColors = nexusColors
            )

            SectionTitle("Configuración del asistente", sectionTitleColor)
            AssistantConfigCard(
                sensitivity = sensitivity,
                onSensitivityChange = { sensitivity = it; SettingsManager.setSensitivity(context, it) },
                selectedLanguage = selectedLanguage,
                onLanguageChange = { selectedLanguage = it; SettingsManager.setLanguage(context, it) },
                alwaysListening = alwaysListening,
                onAlwaysListeningChange = { alwaysListening = it; SettingsManager.setAlwaysListening(context, it) },
                cardBg = cardBg, cardBorder = cardBorder, iconBg = iconBg,
                textPrimary = textPrimary, textSecondary = textSecondary,
                nexusColors = nexusColors
            )

            SectionTitle("Apariencia", sectionTitleColor)
            AppearanceCard(
                isDarkMode = isDarkMode,
                onThemeChange = {
                    isDarkMode = it
                    SettingsManager.setDarkMode(context, it)
                    ThemeStateManager.setDarkTheme(context, it)
                    onThemeChanged(it)
                },
                orbSize = orbSize,
                onOrbSizeChange = {
                    orbSize = it
                    SettingsManager.setOrbSize(context, it)
                    onOrbSizeChanged(it)
                },
                cardBg = cardBg, cardBorder = cardBorder, iconBg = iconBg,
                textPrimary = textPrimary, textSecondary = textSecondary,
                nexusColors = nexusColors
            )

            SectionTitle("Datos y privacidad", sectionTitleColor)
            DataPrivacyCard(
                cardBg = cardBg, cardBorder = cardBorder, iconBg = iconBg,
                textPrimary = textPrimary, textSecondary = textSecondary,
                nexusColors = nexusColors, context = context,
                repo = repo, haptic = haptic,
                showDeleteConfirm = showDeleteConfirm,
                onShowDeleteConfirm = { showDeleteConfirm = it }
            )

            Footer(textSecondary)
        }
    }
}

@Composable
private fun HeaderBar(onBackClick: () -> Unit, title: String, nexusColors: NexusColors) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBackClick) {
            Icon(
                imageVector = Icons.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = nexusColors.accentCyan,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = title,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

@Composable
private fun SectionTitle(text: String, color: Color) {
    Text(
        text = text.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.sp,
        color = color,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun PermissionCard(
    context: Context,
    permissions: List<PermissionState>,
    cardBg: Color, cardBorder: Color, iconBg: Color,
    textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 380.dp)
            .background(cardBg, RoundedCornerShape(16.dp))
            .border(1.dp, cardBorder.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
        ) {
            permissions.forEachIndexed { index, perm ->
                if (index > 0) {
                    HorizontalDivider(
                        color = cardBorder.copy(alpha = 0.15f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                PermissionItem(
                    icon = perm.icon,
                    title = perm.title,
                    isGranted = perm.isGranted,
                    iconBg = iconBg, textPrimary = textPrimary, textSecondary = textSecondary,
                    nexusColors = nexusColors,
                    onClick = { if (!perm.isGranted) perm.onClick() },
                    onToggle = perm.onToggle
                )
            }
        }
    }
}

@Composable
private fun PermissionItem(
    icon: ImageVector, title: String, isGranted: Boolean,
    iconBg: Color, textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors,
    onClick: () -> Unit,
    onToggle: () -> Unit = onClick
) {
    val status = if (isGranted) "Activo" else "Pendiente"
    val statusColor by animateColorAsState(
        targetValue = if (isGranted) nexusColors.success else nexusColors.accentRed,
        label = "statusColor"
    )

    val haptic = LocalHapticFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (!isGranted) onToggle()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(iconBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 16.sp, color = textPrimary)
            Text(text = status, fontSize = 12.sp, color = statusColor)
        }
        Switch(
            checked = isGranted,
            onCheckedChange = { if (!isGranted) onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = nexusColors.accentCyan,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = nexusColors.settingsBorder
            )
        )
    }
}

@Composable
private fun AssistantConfigCard(
    sensitivity: Int,
    onSensitivityChange: (Int) -> Unit,
    selectedLanguage: String,
    onLanguageChange: (String) -> Unit,
    alwaysListening: Boolean,
    onAlwaysListeningChange: (Boolean) -> Unit,
    cardBg: Color, cardBorder: Color, iconBg: Color,
    textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg, RoundedCornerShape(16.dp))
            .border(1.dp, cardBorder.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SensitivitySlider(
            value = sensitivity,
            onValueChange = onSensitivityChange,
            iconBg = iconBg, textPrimary = textPrimary, textSecondary = textSecondary,
            nexusColors = nexusColors
        )
    }
}

@Composable
private fun SensitivitySlider(
    value: Int, onValueChange: (Int) -> Unit,
    iconBg: Color, textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors
) {
    val labels = listOf("Mínima", "Baja", "Media", "Alta", "Máxima")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = "Sensibilidad", fontSize = 16.sp, color = textPrimary, modifier = Modifier.weight(1f))
            Text(
                text = labels[value - 1],
                fontSize = 14.sp,
                color = nexusColors.accentCyan,
                fontWeight = FontWeight.Medium
            )
        }

        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 1f..5f,
            steps = 3,
            colors = SliderDefaults.colors(
                thumbColor = nexusColors.accentCyan,
                activeTrackColor = nexusColors.accentCyan,
                inactiveTrackColor = nexusColors.settingsBorder
            ),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}


@Composable
private fun AppearanceCard(
    isDarkMode: Boolean, onThemeChange: (Boolean) -> Unit,
    orbSize: Int, onOrbSizeChange: (Int) -> Unit,
    cardBg: Color, cardBorder: Color, iconBg: Color,
    textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg, RoundedCornerShape(16.dp))
            .border(1.dp, cardBorder.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    ) {
        ThemeToggle(
            isDarkMode = isDarkMode,
            onThemeChange = onThemeChange,
            iconBg = iconBg, textPrimary = textPrimary, textSecondary = textSecondary,
            nexusColors = nexusColors
        )
        HorizontalDivider(color = cardBorder.copy(alpha = 0.15f), modifier = Modifier.padding(horizontal = 16.dp))
        OrbSizeControl(
            orbSize = orbSize,
            onOrbSizeChange = onOrbSizeChange,
            iconBg = iconBg, textPrimary = textPrimary, textSecondary = textSecondary,
            nexusColors = nexusColors
        )
    }
}

@Composable
private fun ThemeToggle(
    isDarkMode: Boolean, onThemeChange: (Boolean) -> Unit,
    iconBg: Color, textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(iconBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.DarkMode,
                contentDescription = null,
                tint = textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = "Tema", fontSize = 16.sp, color = textPrimary, modifier = Modifier.weight(1f))

        Box(
            modifier = Modifier
                .background(iconBg, RoundedCornerShape(20.dp))
                .padding(2.dp)
        ) {
            Row {
                ThemeChip(
                    text = "Claro",
                    selected = !isDarkMode,
                    nexusColors = nexusColors,
                    textSecondary = textSecondary,
                    onClick = { if (isDarkMode) onThemeChange(false) }
                )
                ThemeChip(
                    text = "Oscuro",
                    selected = isDarkMode,
                    nexusColors = nexusColors,
                    textSecondary = textSecondary,
                    onClick = { if (!isDarkMode) onThemeChange(true) }
                )
            }
        }
    }
}

@Composable
private fun ThemeChip(
    text: String, selected: Boolean,
    nexusColors: NexusColors,
    textSecondary: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) nexusColors.settingsCardBg else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) nexusColors.accentCyan else textSecondary
        )
    }
}

@Composable
private fun OrbSizeControl(
    orbSize: Int, onOrbSizeChange: (Int) -> Unit,
    iconBg: Color, textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(iconBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Circle,
                contentDescription = null,
                tint = textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = "Tamaño del Orbe", fontSize = 16.sp, color = textPrimary, modifier = Modifier.weight(1f))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(
                onClick = { onOrbSizeChange((orbSize - 5).coerceAtLeast(40)) },
                modifier = Modifier
                    .size(32.dp)
                    .background(iconBg, CircleShape)
            ) {
                Icon(
                    Icons.Outlined.Remove,
                    contentDescription = "Decrease",
                    tint = textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = "$orbSize%",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = nexusColors.accentCyan
            )
            IconButton(
                onClick = { onOrbSizeChange((orbSize + 5).coerceAtMost(150)) },
                modifier = Modifier
                    .size(32.dp)
                    .background(iconBg, CircleShape)
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = "Increase",
                    tint = textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DataPrivacyCard(
    cardBg: Color, cardBorder: Color, iconBg: Color,
    textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors,
    context: Context,
    repo: ChatRepository,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    showDeleteConfirm: Boolean,
    onShowDeleteConfirm: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg, RoundedCornerShape(16.dp))
            .border(1.dp , cardBorder.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    ) {
        DataPrivacyItem(
            icon = Icons.Outlined.Delete,
            title = "Borrar historial",
            isDestructive = true,
            iconBg = iconBg, textPrimary = textPrimary, textSecondary = textSecondary,
            nexusColors = nexusColors,
            onClick = { onShowDeleteConfirm(true) }
        )
        HorizontalDivider(color = cardBorder.copy(alpha = 0.15f), modifier = Modifier.padding(horizontal = 16.dp))
        DataPrivacyItem(
            icon = Icons.Outlined.FileUpload,
            title = "Exportar datos",
            isDestructive = false,
            iconBg = iconBg, textPrimary = textPrimary, textSecondary = textSecondary,
            nexusColors = nexusColors,
            onClick = { /* pending implementation */ }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { onShowDeleteConfirm(false) },
            title = {
                Text("Borrar historial", color = textPrimary)
            },
            text = {
                Text("¿Estás seguro de que quieres eliminar todo el historial de conversaciones? Esta acción no se puede deshacer.",
                    color = textSecondary)
            },
            confirmButton = {
                TextButton(onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch {
                        repo.newSession()
                    }
                    onShowDeleteConfirm(false)
                }) {
                    Text("Borrar", color = nexusColors.accentRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { onShowDeleteConfirm(false) }) {
                    Text("Cancelar", color = textSecondary)
                }
            },
            containerColor = nexusColors.settingsCardBg
        )
    }
}

@Composable
private fun DataPrivacyItem(
    icon: ImageVector, title: String, isDestructive: Boolean,
    iconBg: Color, textPrimary: Color, textSecondary: Color,
    nexusColors: NexusColors,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val iconColor = if (isDestructive) nexusColors.accentRed else textSecondary
    val titleColor = if (isDestructive) nexusColors.accentRed else textPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            color = titleColor,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = nexusColors.settingsBorder,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun Footer(textSecondary: Color) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Versión Nexus 2.0 (beta) ",
            fontSize = 12.sp,
            color = textSecondary.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}

// ─── Permission Check Helpers ───

private fun hasPermission(context: Context, perm: String): Boolean {
    return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
}

private fun checkMicPermission(context: Context) = hasPermission(context, android.Manifest.permission.RECORD_AUDIO)

private fun checkOverlayPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Settings.canDrawOverlays(context)
    } else true
}

private fun checkAccessibilityPermission(context: Context): Boolean {
    val expected = ComponentName(
        context,
        com.example.myapplication.service.MyAccessibilityService::class.java
    ).flattenToString()
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
}

private fun checkNotificationPermission(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    )
    return flat?.contains(context.packageName) == true
}

private fun checkContactsPermission(context: Context) =
    hasPermission(context, android.Manifest.permission.READ_CONTACTS)

private fun checkPhonePermission(context: Context) =
    hasPermission(context, android.Manifest.permission.CALL_PHONE)

private fun checkCameraPermission(context: Context) =
    hasPermission(context, android.Manifest.permission.CAMERA)

private fun checkLocationPermission(context: Context) =
    hasPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION)

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(intent)
}

private fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
