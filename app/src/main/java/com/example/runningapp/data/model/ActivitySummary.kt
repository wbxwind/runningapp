package com.example.runningapp.data.model

import com.google.gson.annotations.SerializedName

data class ActivitySummary(
    @SerializedName("id") val id: String,
    @SerializedName("type") val type: String,
    @SerializedName("start_epoch_ms") val startEpochMs: Long,
    @SerializedName("end_epoch_ms") val endEpochMs: Long?,
    @SerializedName("active_duration_ms") val activeDurationMs: Long,
    @SerializedName("distance") val distance: Double?,
    @SerializedName("summaries") val summaries: List<Summary>,
    @SerializedName("tags") val tags: Map<String, String>?
) {
    fun displayName(): String = tags?.get("com.nike.name") ?: "Run"

    fun distanceKm(): Double {
        // 1. Explicit km metric (most common)
        summaries.firstOrNull { it.metric == "distanceInKilometers" }
            ?.value?.let { return it }

        // 2. Case-insensitive / alternate spellings Nike has used
        summaries.firstOrNull {
            it.metric.equals("distanceinkilometers", ignoreCase = true) ||
            it.metric.equals("distance_in_km", ignoreCase = true)
        }?.value?.let { return it }

        // 3. Generic "distance" metric — value > 200 almost certainly means meters
        summaries.firstOrNull { it.metric.equals("distance", ignoreCase = true) }
            ?.value?.let { v -> return if (v > 200) v / 1000.0 else v }

        // 4. Top-level distance field (meters per spec)
        val raw = distance ?: 0.0
        if (raw > 0) return raw / 1000.0

        return 0.0
    }

    fun avgPaceMinPerKm(): Double? = summaries.firstOrNull {
        it.metric == "averagePace" || it.metric.equals("pace", ignoreCase = true)
    }?.value

    fun calories(): Double? = summaries.firstOrNull {
        it.metric == "calories" || it.metric.equals("energyBurned", ignoreCase = true)
    }?.value
}
