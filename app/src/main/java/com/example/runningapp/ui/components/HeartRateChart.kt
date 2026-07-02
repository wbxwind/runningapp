package com.example.runningapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap

@Composable
fun HeartRateChart(
    values: List<Float>,
    modifier: Modifier = Modifier
) {
    if (values.size < 2) return

    val lineColor = MaterialTheme.colorScheme.error
    val bgColor = MaterialTheme.colorScheme.surfaceVariant

    Canvas(modifier = modifier.background(bgColor)) {
        val padding = 16f
        val minVal = values.min()
        val maxVal = values.max()
        val range = (maxVal - minVal).takeIf { it > 0 } ?: 1f

        fun toX(index: Int) =
            padding + (index.toFloat() / (values.size - 1)) * (size.width - 2 * padding)

        fun toY(value: Float) =
            size.height - padding - ((value - minVal) / range) * (size.height - 2 * padding)

        for (i in 0 until values.size - 1) {
            drawLine(
                color = lineColor,
                start = Offset(toX(i), toY(values[i])),
                end = Offset(toX(i + 1), toY(values[i + 1])),
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )
        }
    }
}
