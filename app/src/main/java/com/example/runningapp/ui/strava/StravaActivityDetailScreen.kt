package com.example.runningapp.ui.strava

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.runningapp.data.strava.StravaDetailedActivity
import com.example.runningapp.util.formatDuration
import com.example.runningapp.util.formatPace

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StravaActivityDetailScreen(
    activityId: Long,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val vm: StravaActivityDetailViewModel = viewModel(
        factory = StravaActivityDetailViewModel.Factory(
            context.applicationContext as Application,
            activityId
        )
    )
    val uiState by vm.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.activity?.name ?: "Activity") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                uiState.error != null -> Column(
                    Modifier.align(Alignment.Center).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(uiState.error!!)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = vm::loadDetail) { Text("Retry") }
                }
                uiState.activity != null -> StravaDetailContent(uiState.activity!!)
            }
        }
    }
}

@Composable
private fun StravaDetailContent(a: StravaDetailedActivity) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val stats = buildList {
            add("Distance" to "%.2f km".format(a.distanceKm()))
            add("Duration" to formatDuration(a.movingTime * 1000L))
            a.avgPaceMinPerKm()?.let { add("Avg Pace" to formatPace(it)) }
            a.calories?.let { add("Calories" to "%.0f kcal".format(it)) }
            a.averageHeartrate?.let { add("Avg HR" to "%.0f bpm".format(it)) }
            a.maxHeartrate?.let { add("Max HR" to "%.0f bpm".format(it)) }
            add("Elevation" to "%.0f m".format(a.elevationGain))
            a.averageCadence?.let { add("Cadence" to "%.0f spm".format(it * 2)) }
        }
        stats.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value) ->
                    StatCard(label, value, Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}
