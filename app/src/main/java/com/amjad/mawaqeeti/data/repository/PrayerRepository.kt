package com.amjad.mawaqeeti.data.repository

import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.remote.AladhanApi
import com.google.gson.Gson
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import androidx.glance.appwidget.updateAll
import com.amjad.mawaqeeti.widget.PrayerWidget
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext

@Singleton
class PrayerRepository @Inject constructor(
    private val api: AladhanApi,
    private val dataStore: DataStoreManager,
    private val gson: Gson,
    @ApplicationContext private val context: Context
) {
    private val dateFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    private val isoFormatter  = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /**
     * Refreshes prayer times from the network if today's data is not yet stored.
     *
     * Uses exponential back-off retry: 3 attempts with 2s, 4s delays between
     * retries. This guarantees the app recovers from transient network failures
     * (e.g., slow boot, flaky connection) without user intervention.
     */
    suspend fun refreshPrayerTimesIfNecessary() {
        val today    = LocalDate.now()
        val todayStr = today.format(isoFormatter)
        val lastUpdate = dataStore.lastUpdateDate.first()

        if (lastUpdate == todayStr) return // Already fresh, skip

        val maxAttempts = 3
        val baseDelayMs = 2_000L

        repeat(maxAttempts) { attempt ->
            try {
                val city    = dataStore.selectedCity.first()
                val country = dataStore.selectedCountry.first()
                val method  = dataStore.selectedMethod.first()

                // Fetch today's prayer times
                val response = api.getTimings(
                    today.format(dateFormatter),
                    city, country, method
                )

                // Fetch tomorrow's Fajr for countdown display
                val tomorrowResponse = api.getTimings(
                    today.plusDays(1).format(dateFormatter),
                    city, country, method
                )

                val nextFajr = tomorrowResponse.data.timings.Fajr
                val json     = gson.toJson(response.data.timings)

                dataStore.savePrayerTimes(json, nextFajr, todayStr)
                PrayerWidget().updateAll(context)

                return // Success – exit the retry loop
            } catch (e: Exception) {
                val isLastAttempt = attempt == maxAttempts - 1
                if (isLastAttempt) {
                    // All retries exhausted – log and give up gracefully
                    android.util.Log.e(
                        "Mawaqeeti",
                        "Prayer time refresh failed after $maxAttempts attempts: ${e.message}"
                    )
                } else {
                    // Exponential back-off: 2s, 4s
                    val backoffMs = baseDelayMs * (1L shl attempt)
                    android.util.Log.w(
                        "Mawaqeeti",
                        "Prayer time refresh attempt ${attempt + 1} failed, retrying in ${backoffMs}ms: ${e.message}"
                    )
                    delay(backoffMs)
                }
            }
        }
    }
}
