package com.example.myapplication.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.myapplication.ui.theme.LocalNexusColors

@Composable
fun NexusBackground(modifier: Modifier = Modifier) {
    val nexusColors = LocalNexusColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFE8F0FE))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val rays = listOf(
                -30f to Color(0x254285F4),
                -15f to Color(0x207E57C2),
                0f to Color(0x1D64B5F6),
                15f to Color(0x1D00BCD4),
                30f to Color(0x155C6BC0)
            )
            for ((angle, color) in rays) {
                rotate(angle, Offset.Zero) {
                    drawRect(
                        color = color,
                        topLeft = Offset.Zero,
                        size = Size(w * 2f, h * 1.5f)
                    )
                }
            }
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.5f to Color.Transparent,
                    1f to nexusColors.background
                ),
                topLeft = Offset.Zero,
                size = size
            )
        }
    }
}
