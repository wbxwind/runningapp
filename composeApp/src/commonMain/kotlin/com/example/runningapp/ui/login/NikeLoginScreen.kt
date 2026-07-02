package com.example.runningapp.ui.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NikeLoginScreen(
    viewModel: NikeLoginViewModel = viewModel { NikeLoginViewModel() },
    onLoginSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var pageTitle by remember { mutableStateOf("Sign in to Nike") }

    LaunchedEffect(state) {
        if (state is NikeLoginViewModel.State.Success) onLoginSuccess()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(pageTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                is NikeLoginViewModel.State.Checking,
                is NikeLoginViewModel.State.Success -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                is NikeLoginViewModel.State.Saving -> {
                    NikeWebView(
                        onAccessTokenCaptured = viewModel::onAccessTokenCaptured,
                        onTokensReceived = viewModel::onTokensReceived,
                        modifier = Modifier.fillMaxSize()
                    )
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }

                else -> NikeWebView(
                    onAccessTokenCaptured = viewModel::onAccessTokenCaptured,
                    onTokensReceived = viewModel::onTokensReceived,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
