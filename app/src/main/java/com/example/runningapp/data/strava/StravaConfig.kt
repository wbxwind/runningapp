package com.example.runningapp.data.strava

object StravaConfig {
    // Get these from https://www.strava.com/settings/api
    const val CLIENT_ID = "248072"
    const val CLIENT_SECRET = "5555568feaa12d52820e72e64b3289c1efd9acb1"
    const val REDIRECT_URI = "myapp://strava-callback"

    val AUTH_URL
        get() = "https://www.strava.com/oauth/authorize" +
            "?client_id=$CLIENT_ID" +
            "&redirect_uri=$REDIRECT_URI" +
            "&response_type=code" +
            "&approval_prompt=auto" +
            "&scope=activity:read_all,profile:read_all"
            // Note: Strava does not expose email in any API response.
            // Use athlete.id as the unique identifier for your users.
}
