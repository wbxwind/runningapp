package com.example.runningapp.ui.detail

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
import com.example.runningapp.data.model.ActivityDetail
import com.example.runningapp.ui.components.HeartRateChart
import com.example.runningapp.ui.components.RouteCanvas
import com.example.runningapp.util.formatDuration
import com.example.runningapp.util.formatPace

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityDetailScreen(
    activityId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: ActivityDetailViewModel = viewModel(
        factory = ActivityDetailViewModel.Factory(
            context.applicationContext as Application,
            activityId
        )
    )
    val uiState by viewModel.uiState.collectAsState()
    val detail = uiState.detail

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.let { "Activity Details" } ?: "Loading...") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                uiState.error != null -> Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(uiState.error!!, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = viewModel::loadDetail) { Text("Retry") }
                }
                detail != null -> DetailContent(detail)
            }
        }
    }
}

@Composable
private fun DetailContent(detail: ActivityDetail) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StatGrid(detail)

        val lats = detail.latitudes()
        val lons = detail.longitudes()
        if (lats.size >= 2 && lons.size >= 2) {
            Text("Route", style = MaterialTheme.typography.titleMedium)
            RouteCanvas(
                latitudes = lats.map { it.value },
                longitudes = lons.map { it.value },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
            )
        }

        val heartRates = detail.heartRates()
        if (heartRates.size >= 2) {
            Text("Heart Rate", style = MaterialTheme.typography.titleMedium)
            HeartRateChart(
                values = heartRates.map { it.value.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            )
        }
    }
}

@Composable
private fun StatGrid(detail: ActivityDetail) {
    val stats = buildList {
        add("Distance" to "%.2f km".format(detail.distanceKm()))
        add("Duration" to formatDuration(detail.activeDurationMs))
        detail.avgPaceMinPerKm()?.let { add("Avg Pace" to formatPace(it)) }
        detail.calories()?.let { add("Calories" to "%.0f kcal".format(it)) }
        detail.avgHeartRate()?.let { add("Avg HR" to "%.0f bpm".format(it)) }
        detail.elevation()?.let { add("Elevation" to "%.0f m".format(it)) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { (label, value) ->
                    StatCard(label = label, value = value, modifier = Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}
