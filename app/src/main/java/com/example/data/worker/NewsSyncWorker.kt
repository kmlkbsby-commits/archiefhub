package com.example.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.data.local.ArchiefDatabase
import com.example.data.repository.ArchiefRepository
import java.util.concurrent.TimeUnit

class NewsSyncWorker(appContext: Context, workerParams: WorkerParameters) : Worker(appContext, workerParams) {
    override fun doWork(): Result {
        return try {
            // Arşiv haberlerini ve etkinlikleri internetten çekip yerel veritabanına kaydetme işlemi
            // fetchAndSaveLatestArchiveData()
            val database = ArchiefDatabase.getDatabase(applicationContext)
            val repository = ArchiefRepository(database)
            repository.syncLatestArchiveData()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

// Periyodik görevi tetikleme (Her 6 saatte bir)
fun scheduleNewsSync(context: Context) {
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
