package com.example.runningapp.data.repository

import com.example.runningapp.data.api.NrcApiService
import com.example.runningapp.data.model.ActivitiesResponse
import com.example.runningapp.data.model.ActivityDetail
import com.google.gson.JsonObject

class NrcRepository(private val api: NrcApiService) {

    suspend fun getActivities(beforeId: String = "*"): Result<ActivitiesResponse> = runCatching {
        api.getActivities(beforeId, 30, "run,jogging", false)
    }

    suspend fun getActivityDetail(activityId: String): Result<ActivityDetail> = runCatching {
        api.getActivityDetail(activityId, "ALL")
    }

    suspend fun getProfile(): Result<JsonObject> = runCatching {
        api.getProfile()
    }
}
