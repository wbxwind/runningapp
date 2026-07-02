package com.example.runningapp.data.strava

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

object StravaConfig {
    const val CLIENT_ID     = "248072"
    const val CLIENT_SECRET = "5555568feaa12d52820e72e64b3289c1efd9acb1"
    const val REDIRECT_URI  = "myapp://strava-callback"
    val AUTH_URL get() =
        "https://www.strava.com/oauth/authorize" +
        "?client_id=$CLIENT_ID" +
        "&redirect_uri=$REDIRECT_URI" +
        "&response_type=code" +
        "&approval_prompt=auto" +
        "&scope=activity:read_all"
}

@Serializable
data class StravaTokenResponse(
    @SerialName("access_token")  val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_at")    val expiresAt: Long
)

@Serializable
data class StravaActivity(
    @SerialName("id")             val id: Long,
    @SerialName("name")           val name: String,
    @SerialName("type")           val type: String,
    @SerialName("sport_type")     val sportType: String? = null,
    @SerialName("distance")       val distance: Float,
    @SerialName("moving_time")    val movingTime: Int,
    @SerialName("elapsed_time")   val elapsedTime: Int,
    @SerialName("total_elevation_gain") val elevationGain: Float,
    @SerialName("start_date")     val startDate: String,
    @SerialName("average_speed")  val averageSpeed: Float? = null,
    @SerialName("average_heartrate") val averageHeartrate: Float? = null,
    @SerialName("map")            val map: StravaMap? = null
) {
    fun distanceKm()        = distance / 1000f
    fun paceMinPerKm(): Float? = averageSpeed?.let { if (it > 0) (1000f / it) / 60f else null }
}

@Serializable
data class StravaMap(
    @SerialName("summary_polyline") val summaryPolyline: String? = null
)

@Serializable
data class StravaDetailedActivity(
    @SerialName("id")             val id: Long,
    @SerialName("name")           val name: String,
    @SerialName("distance")       val distance: Float,
    @SerialName("moving_time")    val movingTime: Int,
    @SerialName("total_elevation_gain") val elevationGain: Float,
    @SerialName("start_date")     val startDate: String,
    @SerialName("average_speed")  val averageSpeed: Float? = null,
    @SerialName("average_heartrate") val averageHeartrate: Float? = null,
    @SerialName("calories")       val calories: Float? = null,
    @SerialName("map")            val map: StravaMap? = null
) {
    fun distanceKm()       = distance / 1000f
    fun paceMinPerKm(): Float? = averageSpeed?.let { if (it > 0) (1000f / it) / 60f else null }
}
