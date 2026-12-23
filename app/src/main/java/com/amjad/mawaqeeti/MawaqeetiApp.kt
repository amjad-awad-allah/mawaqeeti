package com.amjad.mawaqeeti

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MawaqeetiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Left behind by versions that had a home screen widget
        androidx.work.WorkManager.getInstance(this).cancelUniqueWork("WidgetUpdateWorker")
        com.amjad.mawaqeeti.notification.PrayerRefreshWorker.enqueuePeriodic(this)
    }
}
