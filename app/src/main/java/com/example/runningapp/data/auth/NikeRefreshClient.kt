package com.example.runningapp.data.auth

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object NikeRefreshClient {
    // NOTE: If the refresh call returns 401/400, Nike may have changed this base URL.
    // Cross-check via chrome://inspect while logging in through the in-app WebView.
    private const val BASE_URL = "https://unite.nike.com/"

    fun create(): NikeRefreshApi {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .build()
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NikeRefreshApi::class.java)
    }
}
