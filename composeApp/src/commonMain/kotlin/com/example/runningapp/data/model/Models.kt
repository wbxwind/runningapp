package com.example.runningapp.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Summary(
    @SerialName("metric") val metric: String,
    @SerialName("value")  val value: Double
)

@Serializable
data class MetricValue(
    @SerialName("start_epoch_ms") val startEpochMs: Long,
    @SerialName("value")          val value: Double
)

@Serializable
data class Metric(
    @SerialName("type")   val type: String,
    @SerialName("values") val values: List<MetricValue>
)

@Serializable
data class Paging(
    @SerialName("before_id") val beforeId: String? = null,
    @SerialName("after_id")  val afterId: String?  = null
)

@Serializable
data class ActivitiesResponse(
    @SerialName("activities") val activities: List<ActivitySummary>,
    @SerialName("paging")     val paging: Paging? = null
)

@Serializable
data class ActivitySummary(
    @SerialName("id")                  val id: String,
    @SerialName("type")                val type: String,
    @SerialName("start_epoch_ms")      val startEpochMs: Long,
    @SerialName("end_epoch_ms")        val endEpochMs: Long? = null,
    @SerialName("active_duration_ms")  val activeDurationMs: Long,
    @SerialName("distance")            val distance: Double? = null,
    @SerialName("summaries")           val summaries: List<Summary> = emptyList(),
    @SerialName("tags")                val tags: Map<String, String>? = null
) {
    fun displayName(): String = tags?.get("com.nike.name") ?: "Run"

    fun distanceKm(): Double {
        summaries.firstOrNull { it.metric == "distanceInKilometers" }?.value?.let { return it }
        summaries.firstOrNull { it.metric.equals("distanceinkilometers", ignoreCase = true) ||
                                it.metric.equals("distance_in_km", ignoreCase = true) }
            ?.value?.let { return it }
        summaries.firstOrNull { it.metric.equals("distance", ignoreCase = true) }
            ?.value?.let { v -> return if (v > 200) v / 1000.0 else v }
        val raw = distance ?: 0.0
        return if (raw > 0) raw / 1000.0 else 0.0
    }

    fun avgPaceMinPerKm(): Double? = summaries
        .firstOrNull { it.metric == "averagePace" || it.metric.equals("pace", ignoreCase = true) }?.value

    fun calories(): Double? = summaries
        .firstOrNull { it.metric == "calories" || it.metric.equals("energyBurned", ignoreCase = true) }?.value
}

@Serializable
data class ActivityDetail(
    @SerialName("id")                 val id: String,
    @SerialName("type")               val type: String,
    @SerialName("start_epoch_ms")     val startEpochMs: Long,
    @SerialName("active_duration_ms") val activeDurationMs: Long,
    @SerialName("summaries")          val summaries: List<Summary> = emptyList(),
    @SerialName("metrics")            val metrics: List<Metric>? = null
) {
    fun metricValues(t: String) = metrics?.firstOrNull { it.type == t }?.values ?: emptyList()
    fun latitudes()  = metricValues("latitude")
    fun longitudes() = metricValues("longitude")
    fun heartRates() = metricValues("heart_rate")

    fun distanceKm(): Double {
        summaries.firstOrNull { it.metric == "distanceInKilometers" }?.value?.let { return it }
        summaries.firstOrNull { it.metric.equals("distance", ignoreCase = true) }
            ?.value?.let { v -> return if (v > 200) v / 1000.0 else v }
        return 0.0
    }
    fun avgPaceMinPerKm() = summaries.firstOrNull { it.metric == "averagePace" }?.value
    fun calories()        = summaries.firstOrNull { it.metric == "calories" }?.value
    fun avgHeartRate()    = summaries.firstOrNull { it.metric == "averageHeartRate" }?.value
    fun elevation()       = summaries.firstOrNull { it.metric == "totalElevationGain" }?.value
}
