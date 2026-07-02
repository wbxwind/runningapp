package com.example.runningapp.data.model

import com.google.gson.annotations.SerializedName

data class Summary(
    @SerializedName("metric") val metric: String,
    @SerializedName("value") val value: Double
)
