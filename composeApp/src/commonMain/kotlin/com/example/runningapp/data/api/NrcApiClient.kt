package com.example.runningapp.data.api

import com.example.runningapp.data.model.ActivitiesResponse
import com.example.runningapp.data.model.ActivityDetail
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class NrcApiClient(private val tokenProvider: suspend () -> String?) {
    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; isLenient = true })
        }
        install(Logging) { level = LogLevel.BODY }
    }

    private suspend fun token() = tokenProvider()
        ?: throw IllegalStateException("No access token available")

    private fun headers(rb: io.ktor.client.request.HttpRequestBuilder, token: String) {
        rb.header("Authorization", "Bearer $token")
        rb.header("appid", "com.nike.sport.running.droid.3.8")
    }

    suspend fun getActivities(beforeId: String = "*"): ActivitiesResponse {
        val t = token()
        return client.get("https://api.nike.com/plus/v3/activities/before_id/v3/$beforeId") {
            parameter("limit", 30)
            parameter("types", "run,jogging")
            parameter("include_deleted", false)
            headers(this, t)
        }.body()
    }

    suspend fun getActivityDetail(activityId: String): ActivityDetail {
        val t = token()
        return client.get("https://api.nike.com/sport/v3/me/activity/$activityId") {
            parameter("metrics", "ALL")
            headers(this, t)
        }.body()
    }
}
