package com.amjad.mawaqeeti.notification

import android.content.Context
import androidx.work.*
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.TimeUnit

/** Fetches the day's prayer times in the background and reschedules the alarms. */
class PrayerRefreshWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val alarms = EntryPointAccessors
            .fromApplication(applicationContext, PrayerAlarmEntryPoint::class.java)
            .prayerAlarmManager()
        return if (alarms.refreshAndReschedule()) Result.success() else Result.retry()
    }

    companion object {
        private const val PERIODIC_WORK = "PrayerRefreshPeriodic"
        private const val ONE_TIME_WORK = "PrayerRefreshNow"

        private val onlineOnly = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<PrayerRefreshWorker>(6, TimeUnit.HOURS)
                .setConstraints(onlineOnly)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request
            )
        }

        /** Runs as soon as there is a network. Does nothing if today's times are stored. */
        fun enqueueNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<PrayerRefreshWorker>()
                .setConstraints(onlineOnly)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK, ExistingWorkPolicy.REPLACE, request
            )
        }
    }
}
