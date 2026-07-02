package com.example.runningapp.data.model

import com.google.gson.annotations.SerializedName

data class MetricValue(
    @SerializedName("start_epoch_ms") val startEpochMs: Long,
    @SerializedName("value") val value: Double
)
