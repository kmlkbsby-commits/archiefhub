package com.example.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.ArchiefDatabase
import com.example.data.local.PreferencesManager
import com.example.data.repository.ArchiefRepository
import com.example.domain.focus.FocusModeHelper
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface NewsSyncWorkerEntryPoint {
    fun archiefRepository(): ArchiefRepository
}

class NewsSyncWorker(appContext: Context, workerParams: WorkerParameters) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        return try {
            val prefs = runCatching {
                PreferencesManager(applicationContext).userPreferencesFlow.first()
            }.getOrNull()
            if (prefs != null && FocusModeHelper.shouldDeferBackgroundSync(prefs.quietHoursEnabled)) {
                return Result.success()
            }

            val repository = runCatching {
                EntryPointAccessors.fromApplication(
                    applicationContext,
                    NewsSyncWorkerEntryPoint::class.java
                ).archiefRepository()
            }.getOrElse {
                ArchiefRepository(ArchiefDatabase.getDatabase(applicationContext))
            }
            repository.syncLatestArchiveData(force = true)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

fun scheduleNewsSync(context: Context) {
    runCatching {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val syncRequest = PeriodicWorkRequestBuilder<NewsSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "ArchiveNewsSync",
            ExistingPeriodicWorkPolicy.KEEP,
            syncRequest
        )
    }
}
