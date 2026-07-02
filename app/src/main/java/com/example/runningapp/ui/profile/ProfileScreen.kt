package com.example.runningapp.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NikeProfileScreen(viewModel: NikeProfileViewModel) {
    val state by viewModel.state.collectAsState()
    ProfileContent(
        platform = "Nike Run Club",
        platformColor = Color.Black,
        state = when (state) {
            is NikeProfileViewModel.State.Loading -> ProfileState.Loading
            is NikeProfileViewModel.State.Success -> ProfileState.Success((state as NikeProfileViewModel.State.Success).json)
            is NikeProfileViewModel.State.Error   -> ProfileState.Error((state as NikeProfileViewModel.State.Error).message)
        },
        onRetry = viewModel::load
    )
}

@Composable
fun StravaProfileScreen(viewModel: StravaProfileViewModel) {
    val state by viewModel.state.collectAsState()
    ProfileContent(
        platform = "Strava",
        platformColor = Color(0xFFFC4C02),
        state = when (state) {
            is StravaProfileViewModel.State.Loading -> ProfileState.Loading
            is StravaProfileViewModel.State.Success -> ProfileState.Success((state as StravaProfileViewModel.State.Success).json)
            is StravaProfileViewModel.State.Error   -> ProfileState.Error((state as StravaProfileViewModel.State.Error).message)
        },
        onRetry = viewModel::load
    )
}

// ── Shared rendering ──────────────────────────────────────────────────────────

private sealed class ProfileState {
    object Loading : ProfileState()
    data class Success(val json: String) : ProfileState()
    data class Error(val message: String) : ProfileState()
}

@Composable
private fun ProfileContent(
    platform: String,
    platformColor: Color,
    state: ProfileState,
    onRetry: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Platform badge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(platformColor)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = "$platform — User Profile",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall
            )
        }

        when (state) {
            is ProfileState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is ProfileState.Error -> Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(state.message, color = MaterialTheme.colorScheme.error)
                Button(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) {
                    Text("Retry")
                }
            }
            is ProfileState.Success -> {
                val vScroll = rememberScrollState()
                val hScroll = rememberScrollState()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF1E1E1E))
                        .verticalScroll(vScroll)
                        .horizontalScroll(hScroll)
                        .padding(16.dp)
                ) {
                    Text(
                        text = state.json,
                        color = Color(0xFF9CDCFE),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}
