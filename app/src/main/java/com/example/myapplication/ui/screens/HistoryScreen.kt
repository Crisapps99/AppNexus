package com.example.myapplication.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.ui.theme.LocalNexusColors

private data class HistoryEntry(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String,
    val time: String
)

@Composable
fun HistoryScreen() {
    val nexusColors = LocalNexusColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 80.dp, bottom = 100.dp)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Historial",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = nexusColors.textPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "Tus interacciones recientes con Nexus",
            fontSize = 14.sp,
            color = nexusColors.textSecondary,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        if (historyItems.isEmpty()) {
            EmptyHistory(nexusColors)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(historyItems) { item ->
                    HistoryCard(item, nexusColors)
                }
            }
        }
    }
}

@Composable
private fun EmptyHistory(nexusColors: com.example.myapplication.ui.theme.NexusColors) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.History,
                contentDescription = null,
                tint = nexusColors.textSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No hay historial aún",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = nexusColors.textSecondary
            )
            Text(
                text = "Tus conversaciones con Nexus aparecerán aquí",
                fontSize = 14.sp,
                color = nexusColors.textSecondary.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun HistoryCard(
    item: HistoryEntry,
    nexusColors: com.example.myapplication.ui.theme.NexusColors
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = nexusColors.settingsCardBg)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(nexusColors.settingsIconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = nexusColors.accentCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = nexusColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    fontSize = 12.sp,
                    color = nexusColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = item.time,
                fontSize = 11.sp,
                color = nexusColors.textTertiary
            )
        }
    }
}

private val historyItems = listOf<HistoryEntry>(
    HistoryEntry(Icons.Outlined.QuestionAnswer, "¿Cómo está el clima?", "Preguntaste sobre el clima hoy", "10:30"),
    HistoryEntry(Icons.Outlined.MusicNote, "Identificar canción", "Reconociste 'Blinding Lights'", "ayer"),
    HistoryEntry(Icons.Outlined.Call, "Llamar a María", "Iniciaste una llamada", "ayer"),
)
