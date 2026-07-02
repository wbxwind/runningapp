package com.example.runningapp.data.auth

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

interface NikeRefreshApi {
    // NOTE: Nike's token endpoint has shifted over time. Verify the exact URL and required
    // fields by logging in via the in-app WebView and watching chrome://inspect network traffic.
    // The endpoint below is the most commonly documented one as of 2024.
    @FormUrlEncoded
    @POST("s3/unite/mobile.html")
    suspend fun refreshToken(
        @Field("refresh_token") refreshToken: String,
        @Field("grant_type") grantType: String = "refresh_token",
        @Field("ux_id") uxId: String = "com.nike.sport.running.droid.3.8",
        @Field("locale") locale: String = "en_US"
    ): NikeTokenResponse
}
