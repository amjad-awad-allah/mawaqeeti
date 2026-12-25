package com.amjad.mawaqeeti.data.repository

import android.util.Log
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.local.SavedLocation
import com.amjad.mawaqeeti.data.model.StoredDay
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.data.remote.AladhanApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrayerRepository @Inject constructor(
    private val api: AladhanApi,
    private val dataStore: DataStoreManager
) {
    private val dateFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

    /**
     * Refreshes prayer times from the network if the stored ones are not for today or
     * not for the selected city and method.
     *
     * @return true if the stored times are now right.
     *
     * Tries again after 2 and 4 seconds, for example on a TV that is not online yet.
     */
    suspend fun refreshPrayerTimesIfNecessary(): Boolean {
        // Before that the city is only our default, and its adhan would ring at the wrong times
        if (!dataStore.welcomeDone.first()) return false

        val today    = LocalDate.now()
        val todayStr = today.toString()
        val location = dataStore.location.first()
        val method   = dataStore.effectiveMethod.first()
        val source   = "${location.timesSource(method)}|$ANSWER_VERSION"

        if (dataStore.lastUpdateDate.first() == todayStr && dataStore.timesSource.first() == source) {
            return true // Already fresh, skip
        }

        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                val days = fetch(today, location, method)
                check(days.firstOrNull()?.date == todayStr) { "The answer does not start today" }
                dataStore.savePrayerTimes(days, source, location.city)
                return true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Mawaqeeti", "Fetching the times failed (${attempt + 1} of $MAX_ATTEMPTS): ${e.message}")
                if (attempt < MAX_ATTEMPTS - 1) delay(FIRST_PAUSE_MS shl attempt)
            }
        }
        return false
    }

    /** By coordinates, which are exact. Places saved by older versions only have a name. */
    private suspend fun fetch(today: LocalDate, location: SavedLocation, method: Int): List<StoredDay> {
        val from = today.format(dateFormatter)
        val to = today.plusDays(DAYS_AHEAD).format(dateFormatter)
        val response = if (location.latitude != null && location.longitude != null) {
            api.getTimingsByLocation(from, to, location.latitude, location.longitude, method)
        } else {
            api.getTimings(from, to, location.city, location.country, method)
        }
        return response.data.map {
            // Isha can be after midnight, but Dhuhr is always on the day itself
            StoredDay(it.timings.Dhuhr.substringBefore('T'), it.timings.withoutDate(), utcOffset(it.timings.Dhuhr))
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
        const val FIRST_PAUSE_MS = 2_000L

        /** Raise it when more of the answer is stored, so that an update of the app fetches the times again. */
        const val ANSWER_VERSION = 3

        /** How long the app has the right times without internet. They are fetched again every day. */
        const val DAYS_AHEAD = 30L

        /** "05:11" from "2027-04-01T05:11:00+02:00". */
        fun clockTime(time: String) = time.substringAfter('T').take(5)

        fun utcOffset(time: String): String? = Regex("[+-]\\d{2}:\\d{2}$").find(time)?.value

        fun Timings.withoutDate() = Timings(
            Fajr = clockTime(Fajr),
            Dhuhr = clockTime(Dhuhr),
            Asr = clockTime(Asr),
            Maghrib = clockTime(Maghrib),
            Isha = clockTime(Isha),
            Sunrise = Sunrise?.let(::clockTime),
            Imsak = Imsak?.let(::clockTime),
            Sunset = Sunset?.let(::clockTime)
        )
    }
}
