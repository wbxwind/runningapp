package com.example.runningapp.data.model

import com.google.gson.annotations.SerializedName

data class ActivityDetail(
    @SerializedName("id") val id: String,
    @SerializedName("type") val type: String,
    @SerializedName("start_epoch_ms") val startEpochMs: Long,
    @SerializedName("active_duration_ms") val activeDurationMs: Long,
    @SerializedName("summaries") val summaries: List<Summary>,
    @SerializedName("metrics") val metrics: List<Metric>?
) {
    fun metricValues(metricType: String): List<MetricValue> =
        metrics?.firstOrNull { it.type == metricType }?.values ?: emptyList()

    fun latitudes(): List<MetricValue> = metricValues("latitude")
    fun longitudes(): List<MetricValue> = metricValues("longitude")
    fun heartRates(): List<MetricValue> = metricValues("heart_rate")

    fun distanceKm(): Double {
        summaries.firstOrNull { it.metric == "distanceInKilometers" }
            ?.value?.let { return it }
        summaries.firstOrNull {
            it.metric.equals("distanceinkilometers", ignoreCase = true) ||
            it.metric.equals("distance_in_km", ignoreCase = true)
        }?.value?.let { return it }
        summaries.firstOrNull { it.metric.equals("distance", ignoreCase = true) }
            ?.value?.let { v -> return if (v > 200) v / 1000.0 else v }
        return 0.0
    }

    fun avgPaceMinPerKm(): Double? = summaries.firstOrNull {
        it.metric == "averagePace" || it.metric.equals("pace", ignoreCase = true)
    }?.value

    fun calories(): Double? = summaries.firstOrNull {
        it.metric == "calories" || it.metric.equals("energyBurned", ignoreCase = true)
    }?.value

    fun avgHeartRate(): Double? = summaries.firstOrNull {
        it.metric == "averageHeartRate" || it.metric.equals("heart_rate", ignoreCase = true)
    }?.value

    fun elevation(): Double? = summaries.firstOrNull {
        it.metric == "totalElevationGain" || it.metric.equals("elevation", ignoreCase = true)
    }?.value
}
