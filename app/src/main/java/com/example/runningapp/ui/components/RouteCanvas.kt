package com.example.runningapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap

@Composable
fun RouteCanvas(
    latitudes: List<Double>,
    longitudes: List<Double>,
    modifier: Modifier = Modifier
) {
    if (latitudes.size < 2 || longitudes.size < 2 || latitudes.size != longitudes.size) return

    val trackColor = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.surfaceVariant

    Canvas(modifier = modifier.background(bgColor)) {
        val padding = 24f
        val latMin = latitudes.min()
        val latMax = latitudes.max()
        val lonMin = longitudes.min()
        val lonMax = longitudes.max()

        val latRange = (latMax - latMin).takeIf { it > 0 } ?: 1.0
        val lonRange = (lonMax - lonMin).takeIf { it > 0 } ?: 1.0

        fun toCanvas(lat: Double, lon: Double): Offset {
            val x = padding + ((lon - lonMin) / lonRange) * (size.width - 2 * padding)
            // Invert Y so north is up
            val y = size.height - padding - ((lat - latMin) / latRange) * (size.height - 2 * padding)
            return Offset(x.toFloat(), y.toFloat())
        }

        val points = latitudes.zip(longitudes).map { (lat, lon) -> toCanvas(lat, lon) }

        for (i in 0 until points.size - 1) {
            drawLine(
                color = trackColor,
                start = points[i],
                end = points[i + 1],
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
        }

        drawCircle(Color.Green, radius = 8f, center = points.first())
        drawCircle(Color.Red, radius = 8f, center = points.last())
    }
}
