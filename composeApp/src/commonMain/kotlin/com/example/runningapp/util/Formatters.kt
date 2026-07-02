package com.example.runningapp.util

// String.format() is JVM-only — use padStart for all platforms
fun formatDuration(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0)
        "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    else
        "$m:${s.toString().padStart(2, '0')}"
}

fun formatPace(minPerKm: Double): String {
    val min = minPerKm.toInt()
    val sec = ((minPerKm - min) * 60).toInt()
    return "$min:${sec.toString().padStart(2, '0')} /km"
}

fun formatPaceFromFloat(minPerKm: Float) = formatPace(minPerKm.toDouble())
