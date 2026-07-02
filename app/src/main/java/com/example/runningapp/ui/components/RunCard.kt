package com.example.runningapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.runningapp.data.model.ActivitySummary
import com.example.runningapp.util.formatDuration
import com.example.runningapp.util.formatPace
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RunCard(activity: ActivitySummary, onClick: () -> Unit) {
    val dateStr = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        .format(Date(activity.startEpochMs))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(activity.displayName(), style = MaterialTheme.typography.titleMedium)
            Text(
                dateStr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("%.2f km".format(activity.distanceKm()), style = MaterialTheme.typography.bodyMedium)
                Text(formatDuration(activity.activeDurationMs), style = MaterialTheme.typography.bodyMedium)
                activity.avgPaceMinPerKm()?.let {
                    Text(formatPace(it), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
