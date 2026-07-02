package com.example.runningapp.data.model

import com.google.gson.annotations.SerializedName

data class Metric(
    @SerializedName("type") val type: String,
    @SerializedName("values") val values: List<MetricValue>
)
