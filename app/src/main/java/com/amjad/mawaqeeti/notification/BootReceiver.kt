package com.amjad.mawaqeeti.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.data.repository.PrayerRepository
import com.amjad.mawaqeeti.util.PrayerMapper
import com.google.gson.Gson
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Reschedules prayer alarms after device reboot.
 *
 * FIXES applied:
 *  1. Uses `goAsync()` — BootReceiver runs on the main thread; async work must
 *     be dispatched via goAsync() to prevent the OS from killing the process.
 *  2. Calls [PrayerRepository.refreshPrayerTimesIfNecessary] BEFORE scheduling —
 *     the device may have been off overnight, so cached times could be stale.
 *  3. Uses [PrayerMapper] to build the prayer list — no duplicated Arabic names.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var dataStore: DataStoreManager
    @Inject lateinit var scheduler: NotificationScheduler
    @Inject lateinit var repository: PrayerRepository
    @Inject lateinit var gson: Gson

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Step 1: Refresh times from network if today's data is stale.
                // This is critical — the device may have rebooted at midnight or
                // after being off for multiple days.
                repository.refreshPrayerTimesIfNecessary()

                // Step 2: Load the (now-fresh) cached prayer times
                val json   = dataStore.prayerTimesJson.first() ?: return@launch
                val states = dataStore.prayerStates.first()

                val offsets = PrayerMapper.buildOffsets(
                    fajr    = dataStore.fajrOffset.first(),
                    dhuhr   = dataStore.dhuhrOffset.first(),
                    asr     = dataStore.asrOffset.first(),
                    maghrib = dataStore.maghribOffset.first(),
                    isha    = dataStore.ishaOffset.first()
                )

                val timings    = gson.fromJson(json, Timings::class.java)
                val prayerList = PrayerMapper.build(timings, offsets, states)

                // Step 3: Schedule alarms using the refreshed, correct times
                scheduler.scheduleAlarmsForPrayers(prayerList)

            } catch (e: Exception) {
                android.util.Log.e("Mawaqeeti", "BootReceiver failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
