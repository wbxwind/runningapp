package com.example.runningapp.ui.strava

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.runningapp.data.strava.StravaConfig
import com.example.runningapp.ui.login.StravaOAuthLauncher

private val StravaOrange = Color(0xFFFC4C02)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StravaLoginScreen(
    viewModel: StravaLoginViewModel = viewModel { StravaLoginViewModel() },
    onLoginSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var launchOAuth by remember { mutableStateOf(false) }

    LaunchedEffect(state) {
        if (state is StravaLoginViewModel.State.Success) onLoginSuccess()
    }

    if (launchOAuth) {
        StravaOAuthLauncher(url = StravaConfig.AUTH_URL, onLaunched = { launchOAuth = false })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Connect Strava") },
                navigationIcon = { IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }}
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            when (val s = state) {
                is StravaLoginViewModel.State.Checking,
                is StravaLoginViewModel.State.Success -> CircularProgressIndicator()

                is StravaLoginViewModel.State.ReadyToConnect -> Column(
                    Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Connect your Strava account", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Opens in Chrome. Since you're signed into Google on this device, you'll see a one-tap confirmation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.onConnectClicked(); launchOAuth = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StravaOrange, contentColor = Color.White)
                    ) { Text("Connect with Strava", style = MaterialTheme.typography.titleMedium) }
                }

                is StravaLoginViewModel.State.WaitingForCallback,
                is StravaLoginViewModel.State.Exchanging -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(color = StravaOrange)
                    Text(if (state is StravaLoginViewModel.State.Exchanging) "Connecting…" else "Waiting for Strava…")
                }

                is StravaLoginViewModel.State.Error -> Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(s.message, textAlign = TextAlign.Center)
                    Button(onClick = viewModel::retry) { Text("Try again") }
                    TextButton(onClick = onBack) { Text("Go back") }
                }
            }
        }
    }
}
