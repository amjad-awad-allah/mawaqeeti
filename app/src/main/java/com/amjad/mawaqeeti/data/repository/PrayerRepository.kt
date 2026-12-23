package com.amjad.mawaqeeti.data.repository

import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.local.SavedLocation
import com.amjad.mawaqeeti.data.model.AladhanResponse
import com.amjad.mawaqeeti.data.remote.AladhanApi
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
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
     * Refreshes prayer times from the network if the stored ones are not for today or
     * not for the selected city and method.
     *
     * @return true if the stored times are now right.
     *
     * Uses exponential back-off retry: 3 attempts with 2s, 4s delays between
     * retries. This guarantees the app recovers from transient network failures
     * (e.g., slow boot, flaky connection) without user intervention.
     */
    suspend fun refreshPrayerTimesIfNecessary(): Boolean {
        // Before that the city is only our default, and its adhan would ring at the wrong times
        if (!dataStore.welcomeDone.first()) return false

        val today    = LocalDate.now()
        val todayStr = today.format(isoFormatter)
        val location = dataStore.location.first()
        val method   = dataStore.effectiveMethod.first()
        val source   = "${location.city}|${location.country}|${location.latitude}|${location.longitude}|$method"

        if (dataStore.lastUpdateDate.first() == todayStr && dataStore.timesSource.first() == source) {
            return true // Already fresh, skip
        }

        val maxAttempts = 3
        val baseDelayMs = 2_000L

        repeat(maxAttempts) { attempt ->
            try {
                // Fetch today's prayer times
                val response = fetch(today, location, method)

                // Fetch tomorrow's Fajr for countdown display
                val tomorrowResponse = fetch(today.plusDays(1), location, method)

                val nextFajr = tomorrowResponse.data.timings.Fajr
                val json     = gson.toJson(response.data.timings)

                dataStore.savePrayerTimes(json, nextFajr, todayStr, source, location.city)
                PrayerWidget().updateAll(context)

                return true // Success – exit the retry loop
            } catch (e: CancellationException) {
                throw e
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
        return false
    }

    /** By coordinates, which are exact. Places saved by older versions only have a name. */
    private suspend fun fetch(date: LocalDate, location: SavedLocation, method: Int): AladhanResponse {
        val day = date.format(dateFormatter)
        return if (location.latitude != null && location.longitude != null) {
            api.getTimingsByLocation(day, location.latitude, location.longitude, method)
        } else {
            api.getTimings(day, location.city, location.country, method)
        }
    }
}
