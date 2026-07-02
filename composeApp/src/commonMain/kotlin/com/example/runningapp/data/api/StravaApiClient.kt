package com.example.runningapp.data.api

import com.example.runningapp.data.strava.StravaActivity
import com.example.runningapp.data.strava.StravaConfig
import com.example.runningapp.data.strava.StravaDetailedActivity
import com.example.runningapp.data.strava.StravaTokenResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.parameters
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class StravaApiClient(private val tokenProvider: suspend () -> String?) {
    private val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; isLenient = true })
        }
        install(Logging) { level = LogLevel.BODY }
    }

    // ── Auth ──────────────────────────────────────────────────────────────────

    suspend fun exchangeCode(code: String): StravaTokenResponse =
        client.submitForm(
            url = "https://www.strava.com/oauth/token",
            formParameters = parameters {
                append("client_id",     StravaConfig.CLIENT_ID)
                append("client_secret", StravaConfig.CLIENT_SECRET)
                append("code",          code)
                append("grant_type",    "authorization_code")
            }
        ).body()

    suspend fun refreshToken(refreshToken: String): StravaTokenResponse =
        client.submitForm(
            url = "https://www.strava.com/oauth/token",
            formParameters = parameters {
                append("client_id",     StravaConfig.CLIENT_ID)
                append("client_secret", StravaConfig.CLIENT_SECRET)
                append("refresh_token", refreshToken)
                append("grant_type",    "refresh_token")
            }
        ).body()

    // ── Activities ────────────────────────────────────────────────────────────

    suspend fun getActivities(page: Int = 1): List<StravaActivity> {
        val t = tokenProvider() ?: throw IllegalStateException("No access token")
        return client.get("https://www.strava.com/api/v3/athlete/activities") {
            parameter("page",     page)
            parameter("per_page", 30)
            header("Authorization", "Bearer $t")
        }.body()
    }

    suspend fun getActivityDetail(id: Long): StravaDetailedActivity {
        val t = tokenProvider() ?: throw IllegalStateException("No access token")
        return client.get("https://www.strava.com/api/v3/activities/$id") {
            header("Authorization", "Bearer $t")
        }.body()
    }
}
