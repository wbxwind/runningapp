package com.example.runningapp.data.strava

import com.google.gson.annotations.SerializedName

data class StravaTokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("expires_at") val expiresAt: Long,   // Unix seconds
    @SerializedName("expires_in") val expiresIn: Long,
    @SerializedName("token_type") val tokenType: String
)

data class StravaActivity(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    @SerializedName("distance") val distance: Double,           // meters
    @SerializedName("moving_time") val movingTime: Int,         // seconds
    @SerializedName("elapsed_time") val elapsedTime: Int,
    @SerializedName("total_elevation_gain") val elevationGain: Double,
    @SerializedName("type") val type: String,
    @SerializedName("sport_type") val sportType: String?,
    @SerializedName("start_date_local") val startDateLocal: String,
    @SerializedName("average_speed") val averageSpeed: Double?, // m/s
    @SerializedName("average_heartrate") val averageHeartrate: Double?,
    @SerializedName("max_heartrate") val maxHeartrate: Double?,
    @SerializedName("calories") val calories: Double?,
    @SerializedName("map") val map: StravaMap?
) {
    fun distanceKm(): Double = distance / 1000.0

    // Convert m/s to min/km
    fun avgPaceMinPerKm(): Double? = averageSpeed?.takeIf { it > 0 }?.let { 1000.0 / 60.0 / it }
}

data class StravaMap(
    @SerializedName("summary_polyline") val summaryPolyline: String?
)

data class StravaDetailedActivity(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String,
    @SerializedName("distance") val distance: Double,
    @SerializedName("moving_time") val movingTime: Int,
    @SerializedName("total_elevation_gain") val elevationGain: Double,
    @SerializedName("start_date_local") val startDateLocal: String,
    @SerializedName("average_speed") val averageSpeed: Double?,
    @SerializedName("average_heartrate") val averageHeartrate: Double?,
    @SerializedName("max_heartrate") val maxHeartrate: Double?,
    @SerializedName("calories") val calories: Double?,
    @SerializedName("average_cadence") val averageCadence: Double?,
    @SerializedName("map") val map: StravaMap?
) {
    fun distanceKm(): Double = distance / 1000.0
    fun avgPaceMinPerKm(): Double? = averageSpeed?.takeIf { it > 0 }?.let { 1000.0 / 60.0 / it }
}
