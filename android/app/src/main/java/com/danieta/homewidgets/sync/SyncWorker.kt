package com.danieta.homewidgets.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.danieta.homewidgets.DanietaApplication
import java.util.concurrent.TimeUnit

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = runCatching {
        (applicationContext as DanietaApplication).services.sync.sync(inputData.getString("reason") ?: "periodic")
    }.fold({ Result.success() }, { if (runAttemptCount < 5) Result.retry() else Result.failure() })
    companion object {
        private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("danieta-reconcile", ExistingPeriodicWorkPolicy.UPDATE, request)
        }
        fun now(context: Context, reason: String) {
            val data = androidx.work.workDataOf("reason" to reason)
            WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<SyncWorker>().setInputData(data).setConstraints(constraints).build())
        }
    }
}

