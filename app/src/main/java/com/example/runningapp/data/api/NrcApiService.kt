package com.example.runningapp.data.api

import com.example.runningapp.data.model.ActivitiesResponse
import com.example.runningapp.data.model.ActivityDetail
import com.google.gson.JsonObject
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface NrcApiService {
    @GET("plus/v3/activities/before_id/v3/{beforeId}")
    suspend fun getActivities(
        @Path("beforeId", encoded = true) beforeId: String,
        @Query("limit") limit: Int,
        @Query("types") types: String,
        @Query("include_deleted") includeDeleted: Boolean
    ): ActivitiesResponse

    @GET("sport/v3/me/activity/{activityId}")
    suspend fun getActivityDetail(
        @Path("activityId") activityId: String,
        @Query("metrics") metrics: String
    ): ActivityDetail

    // Nike profile — try without /me; endpoint varies by API version
    @GET("plus/profile/v2")
    suspend fun getProfile(): JsonObject
}
