package com.example.runningapp.data.model

import com.google.gson.annotations.SerializedName

data class ActivitiesResponse(
    @SerializedName("activities") val activities: List<ActivitySummary>,
    @SerializedName("paging") val paging: Paging?
)

data class Paging(
    @SerializedName("before_id") val beforeId: String?,
    @SerializedName("after_id") val afterId: String?
)
