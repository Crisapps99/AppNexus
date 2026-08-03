package com.example.myapplication.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.LocalNexusColors
import com.example.myapplication.utils.getFeaturePermission
import com.example.myapplication.utils.isPermissionGranted

private data class ExploreItem(
    val icon: ImageVector,
    val title: String,
    val desc: String
)

private val exploreItems = listOf(
    ExploreItem(Icons.Outlined.Call, "Llamadas", "Haz llamadas con comandos de voz"),
    ExploreItem(Icons.Outlined.Message, "Mensajes", "Envía y lee mensajes sin manos"),
    ExploreItem(Icons.Outlined.MusicNote, "Música", "Identifica y reproduce música"),
    ExploreItem(Icons.Outlined.LocationOn, "Ubicación", "Busca lugares cerca de ti"),
    ExploreItem(Icons.Outlined.CameraAlt, "Cámara", "Toma fotos por comando de voz"),
    ExploreItem(Icons.Outlined.Alarm, "Alarmas", "Configura alarmas y recordatorios"),
    ExploreItem(Icons.Outlined.Search, "Web", "Busca información en internet"),
    ExploreItem(Icons.Outlined.Translate, "Traducción", "Traduce texto al instante"),
)

@Composable
fun ExploreScreen() {
    val nexusColors = LocalNexusColors.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 80.dp, bottom = 100.dp)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Explorar",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = nexusColors.textPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "Descubre lo que Nexus puede hacer por ti",
            fontSize = 14.sp,
            color = nexusColors.textSecondary,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(exploreItems) { item ->
                ExploreCard(item = item, nexusColors = nexusColors, context = context)
            }
        }
    }
}

@Composable
private fun ExploreCard(
    item: ExploreItem,
    nexusColors: com.example.myapplication.ui.theme.NexusColors,
    context: android.content.Context
) {
    var showRationale by remember { mutableStateOf(false) }
    var grantedMessage by remember { mutableStateOf<String?>(null) }
    val fp = remember(item.title) { getFeaturePermission(item.title) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            grantedMessage = "Permiso concedido. Ahora puedes usar ${item.title}."
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                if (fp != null && !isPermissionGranted(context, fp.permission)) {
                    showRationale = true
                }
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = nexusColors.settingsCardBg)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        color = nexusColors.accentCyan.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = nexusColors.accentCyan,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = item.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = nexusColors.textPrimary
                )
                Text(
                    text = item.desc,
                    fontSize = 13.sp,
                    color = nexusColors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }

    if (showRationale && fp != null) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text("Permiso requerido") },
            text = { Text(fp.rationale) },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    launcher.launch(fp.permission)
                }) {
                    Text("Conceder permiso")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) {
                    Text("Ahora no")
                }
            }
        )
    }

    grantedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { grantedMessage = null },
            title = { Text("Permiso concedido") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { grantedMessage = null }) {
                    Text("OK")
                }
            }
        )
    }
}
