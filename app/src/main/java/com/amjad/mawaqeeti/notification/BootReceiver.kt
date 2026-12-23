package com.amjad.mawaqeeti.notification

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Reschedules alarms when the system has dropped them or made them wrong: after a boot,
 * an app update, or a clock or time zone change. TVs often boot with a wrong clock and
 * correct it once they are online.
 *
 * Stored times are used right away; new ones are fetched in the background, because a
 * receiver only gets a few seconds to run.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var alarms: PrayerAlarmManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in handledActions) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                alarms.rescheduleFromCache()
                PrayerRefreshWorker.enqueueNow(context)
            } catch (e: Exception) {
                Log.e("Mawaqeeti", "BootReceiver failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val handledActions = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
    }
}
