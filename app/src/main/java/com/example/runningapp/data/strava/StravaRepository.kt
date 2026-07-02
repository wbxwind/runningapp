package com.example.runningapp.data.strava

import com.google.gson.JsonObject

class StravaRepository(private val api: StravaApiService) {
    private val pageSize = 50

    suspend fun getActivities(page: Int = 1): Result<List<StravaActivity>> = runCatching {
        api.getActivities(page, pageSize)
            .filter { it.type == "Run" || it.sportType == "Run" }
    }

    suspend fun getActivity(id: Long): Result<StravaDetailedActivity> = runCatching {
        api.getActivity(id)
    }

    fun isLastPage(pageResults: List<StravaActivity>) = pageResults.size < pageSize

    suspend fun getAthlete(): Result<JsonObject> = runCatching {
        api.getAthlete()
    }
}
