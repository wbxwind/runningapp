package com.example.runningapp.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.runningapp.RunningApp
import java.util.concurrent.TimeUnit

class NrcSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as RunningApp
        val tokenManager = app.tokenManager
        val repository = app.nrcRepository
        val dataStore = app.tokenDataStore

        val token = tokenManager.getValidAccessToken()
        if (token == null) {
            // Refresh token is also expired — user must log in again.
            // Return failure (not retry) so WorkManager doesn't keep hammering a dead session.
            return Result.failure()
        }

        return repository.getActivities("*").fold(
            onSuccess = { response ->
                dataStore.updateLastSync()
                // TODO: Persist response.activities into your challenge data store (e.g. Room).
                // The list is available here as List<ActivitySummary>.
                Result.success()
            },
            onFailure = {
                // Transient network error — let WorkManager retry with backoff
                Result.retry()
            }
        )
    }

    companion object {
        private const val WORK_NAME = "nrc_periodic_sync"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<NrcSyncWorker>(1, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP, // Don't reset timer if already scheduled
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
