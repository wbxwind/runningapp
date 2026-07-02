package com.example.runningapp.data.repository

import com.example.runningapp.data.api.NrcApiClient
import com.example.runningapp.data.api.StravaApiClient
import com.example.runningapp.data.model.ActivitiesResponse
import com.example.runningapp.data.model.ActivityDetail
import com.example.runningapp.data.strava.StravaActivity
import com.example.runningapp.data.strava.StravaDetailedActivity

class NrcRepository(private val api: NrcApiClient) {
    suspend fun getActivities(beforeId: String = "*"): Result<ActivitiesResponse> =
        runCatching { api.getActivities(beforeId) }

    suspend fun getActivityDetail(id: String): Result<ActivityDetail> =
        runCatching { api.getActivityDetail(id) }
}

class StravaRepository(private val api: StravaApiClient) {
    suspend fun getActivities(page: Int = 1): Result<List<StravaActivity>> =
        runCatching { api.getActivities(page) }

    suspend fun getActivityDetail(id: Long): Result<StravaDetailedActivity> =
        runCatching { api.getActivityDetail(id) }
}
