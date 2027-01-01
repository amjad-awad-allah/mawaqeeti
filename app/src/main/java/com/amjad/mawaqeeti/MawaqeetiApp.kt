package com.amjad.mawaqeeti

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import com.amjad.mawaqeeti.service.PrayerScreensaverDreamService
import com.amjad.mawaqeeti.util.DeviceUtils
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MawaqeetiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Left behind by versions that had a home screen widget
        androidx.work.WorkManager.getInstance(this).cancelUniqueWork("WidgetUpdateWorker")
        com.amjad.mawaqeeti.notification.PrayerRefreshWorker.enqueuePeriodic(this)
        // The screensaver is drawn for a TV, so a phone should not offer it
        if (DeviceUtils.isPhone(this)) {
            packageManager.setComponentEnabledSetting(
                ComponentName(this, PrayerScreensaverDreamService::class.java),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
            )
        }
    }
}
