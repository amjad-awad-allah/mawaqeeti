package com.amjad.mawaqeeti.data.local

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.amjad.mawaqeeti.data.model.StoredDay
import com.amjad.mawaqeeti.data.model.StoredTimes
import com.amjad.mawaqeeti.data.model.Timings
import org.junit.Assert.assertEquals
import org.junit.Test

/** The names are written out here on purpose: with another one, an update would lose the user's settings. */
class StoredSettingsTest {

    @Test
    fun whatEarlierVersionsSavedIsStillFound() {
        val prefs = preferencesOf(
            stringPreferencesKey("prayerTimesJson") to
                """{"Fajr":"05:11","Dhuhr":"13:30","Asr":"17:00","Maghrib":"20:00","Isha":"21:50","Sunrise":"06:40"}""",
            stringPreferencesKey("nextDayFajrTime") to "05:09",
            stringPreferencesKey("lastPrayerDataUpdateDate") to "2027-04-01",
            stringPreferencesKey("prayerTimesCity") to "Gaza",
            stringPreferencesKey("prayerTimesUtcOffset") to "+03:00",
            stringPreferencesKey("prayerTimesSource") to "Gaza|Palestine|31.5|34.4|3|2",
            stringPreferencesKey("laterPrayerDaysJson") to """[{"date":"2027-04-02","timings":{"Fajr":"05:09",
                "Dhuhr":"13:30","Asr":"17:01","Maghrib":"20:01","Isha":"21:52"},"utcOffset":"+03:00"}]""",
            longPreferencesKey("lastPrayerDataFetchAt") to 1234L,
            intPreferencesKey("fajrOffset") to 1,
            intPreferencesKey("dhuhrOffset") to 2,
            intPreferencesKey("asrOffset") to 3,
            intPreferencesKey("maghribOffset") to 4,
            intPreferencesKey("ishaOffset") to -5
        )
        assertEquals(
            StoredTimes(
                Timings("05:11", "13:30", "17:00", "20:00", "21:50", Sunrise = "06:40"),
                "05:09", "2027-04-01", "Gaza", 1234L, "+03:00", "Gaza|Palestine|31.5|34.4|3|2",
                mapOf("Fajr" to 1, "Dhuhr" to 2, "Asr" to 3, "Maghrib" to 4, "Isha" to -5),
                listOf(StoredDay("2027-04-02", Timings("05:09", "13:30", "17:01", "20:01", "21:52"), "+03:00"))
            ),
            DataStoreManager.storedTimesOf(prefs)
        )
    }

    @Test
    fun aNewInstallHasNoTimesAndNoAdjustments() = assertEquals(
        StoredTimes(offsets = mapOf("Fajr" to 0, "Dhuhr" to 0, "Asr" to 0, "Maghrib" to 0, "Isha" to 0)),
        DataStoreManager.storedTimesOf(emptyPreferences())
    )
}
