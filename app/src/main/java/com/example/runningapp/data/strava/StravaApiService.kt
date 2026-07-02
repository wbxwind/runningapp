package com.example.runningapp.data.strava

import com.google.gson.JsonObject
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface StravaApiService {
    // Returns runs only (type filter applied in repository)
    @GET("api/v3/athlete/activities")
    suspend fun getActivities(
        @Query("page") page: Int,
        @Query("per_page") perPage: Int
    ): List<StravaActivity>

    @GET("api/v3/activities/{id}")
    suspend fun getActivity(@Path("id") id: Long): StravaDetailedActivity

    @GET("api/v3/athlete")
    suspend fun getAthlete(): JsonObject
}
