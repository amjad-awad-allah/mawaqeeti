package com.amjad.mawaqeeti.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.amjad.mawaqeeti.data.city.City
import com.amjad.mawaqeeti.data.model.AdhanSound
import com.amjad.mawaqeeti.util.CalculationMethods
import com.amjad.mawaqeeti.util.Countries
import com.amjad.mawaqeeti.util.DeviceUtils
import com.amjad.mawaqeeti.util.Iqama
import com.amjad.mawaqeeti.util.RamadanMode
import com.amjad.mawaqeeti.util.LocaleUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mawaqeeti_prefs")

/** Goes up after every change, for all readers in the app. */
private val changes = MutableStateFlow(0)

/**
 * A DataStore reader that starts while a change is being saved can get the old values and never
 * hear of the new ones. So all readers look again after every change.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal val DataStore<Preferences>.freshData: Flow<Preferences>
    get() = changes.flatMapLatest { data }.distinctUntilChanged()

internal suspend fun DataStore<Preferences>.change(block: (MutablePreferences) -> Unit) {
    edit { block(it) }
    changes.update { it + 1 }
}

/** The chosen place. Older versions stored only names, so the rest can be missing. */
data class SavedLocation(
    val city: String,
    val cityAr: String?,
    val country: String,
    val countryCode: String?,
    val latitude: Double?,
    val longitude: Double?
) {
    fun cityName(languageCode: String): String =
        if (languageCode == "ar" && !cityAr.isNullOrEmpty()) cityAr else city
}

@Singleton
class DataStoreManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val SELECTED_CITY = stringPreferencesKey("selectedCity")
        val SELECTED_COUNTRY = stringPreferencesKey("selectedCountry")
        val CITY_AR = stringPreferencesKey("selectedCityAr")
        val COUNTRY_CODE = stringPreferencesKey("selectedCountryCode")
        val LATITUDE = doublePreferencesKey("selectedLatitude")
        val LONGITUDE = doublePreferencesKey("selectedLongitude")
        // Not the old "selectedMethod": that was saved as 3 for everyone, not by choice
        val CALCULATION_METHOD = intPreferencesKey("calculationMethod")
        val PRAYER_TIMES_JSON = stringPreferencesKey("prayerTimesJson")
        val NEXT_DAY_FAJR_TIME = stringPreferencesKey("nextDayFajrTime")
        val LAST_UPDATE_DATE = stringPreferencesKey("lastPrayerDataUpdateDate")
        val TIMES_SOURCE = stringPreferencesKey("prayerTimesSource")
        val TIMES_CITY = stringPreferencesKey("prayerTimesCity")
        val LAST_FETCH_AT = longPreferencesKey("lastPrayerDataFetchAt")
        
        val FAJR_PRAYED = booleanPreferencesKey("fajrPrayed")
        val DHUHR_PRAYED = booleanPreferencesKey("dhuhrPrayed")
        val ASR_PRAYED = booleanPreferencesKey("asrPrayed")
        val MAGHRIB_PRAYED = booleanPreferencesKey("maghribPrayed")
        val ISHA_PRAYED = booleanPreferencesKey("ishaPrayed")
        
        // Streak keys intentionally removed — feature deleted
        
        val LAVA_PERFORMANCE_MODE = stringPreferencesKey("lavaPerformanceMode")
        
        // Manual Offsets (Minutes)
        val FAJR_OFFSET = intPreferencesKey("fajrOffset")
        val DHUHR_OFFSET = intPreferencesKey("dhuhrOffset")
        val ASR_OFFSET = intPreferencesKey("asrOffset")
        val MAGHRIB_OFFSET = intPreferencesKey("maghribOffset")
        val ISHA_OFFSET = intPreferencesKey("ishaOffset")
        
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ADHAN_ENABLED = booleanPreferencesKey("adhan_enabled")
        val RAMADAN_MODE = stringPreferencesKey("ramadan_mode")
        val IQAMA_REMINDER = booleanPreferencesKey("iqama_reminder")
        val FRIDAY_REMINDER = booleanPreferencesKey("friday_reminder")
        val WELCOME_DONE = booleanPreferencesKey("welcome_done")
        val CUSTOM_ADHAN_NAME = stringPreferencesKey("custom_adhan_name")
        private fun iqamaKey(prayer: String) = intPreferencesKey("iqama_$prayer")
        private fun soundKey(prayer: String) = stringPreferencesKey("adhan_sound_$prayer")

        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val TV_MODE = booleanPreferencesKey("tv_mode")
    }

    // Getters
    val selectedCity: Flow<String> = context.dataStore.freshData.map { it[SELECTED_CITY] ?: "Essen" }
    val selectedCountry: Flow<String> = context.dataStore.freshData.map { it[SELECTED_COUNTRY] ?: "Germany" }
    val location: Flow<SavedLocation> = context.dataStore.freshData.map { prefs ->
        val country = prefs[SELECTED_COUNTRY] ?: "Germany"
        SavedLocation(
            city = prefs[SELECTED_CITY] ?: "Essen",
            cityAr = prefs[CITY_AR],
            country = country,
            countryCode = prefs[COUNTRY_CODE] ?: Countries.codeOf(country),
            latitude = prefs[LATITUDE],
            longitude = prefs[LONGITUDE]
        )
    }

    /** What the user chose, which can be [CalculationMethods.AUTO]. */
    val calculationMethod: Flow<Int> =
        context.dataStore.freshData.map { it[CALCULATION_METHOD] ?: CalculationMethods.AUTO }

    /** The method to ask the API for. */
    val effectiveMethod: Flow<Int> = combine(calculationMethod, location) { chosen, place ->
        CalculationMethods.resolve(chosen, place.countryCode)
    }

    /** False until the user has chosen a city or finished the welcome screen. */
    val welcomeDone: Flow<Boolean> =
        context.dataStore.freshData.map { it[WELCOME_DONE] ?: (it[SELECTED_CITY] != null) }

    val prayerTimesJson: Flow<String?> = context.dataStore.freshData.map { it[PRAYER_TIMES_JSON] }
    val nextDayFajrTime: Flow<String?> = context.dataStore.freshData.map { it[NEXT_DAY_FAJR_TIME] }
    val lastUpdateDate: Flow<String?> = context.dataStore.freshData.map { it[LAST_UPDATE_DATE] }
    /** The city, country and method the stored times were fetched for. */
    val timesSource: Flow<String?> = context.dataStore.freshData.map { it[TIMES_SOURCE] }

    /** The city the stored times are for. */
    val timesCity: Flow<String?> = context.dataStore.freshData.map { it[TIMES_CITY] }
    /** When the times were last fetched, in epoch milliseconds. */
    val lastFetchAt: Flow<Long?> = context.dataStore.freshData.map { it[LAST_FETCH_AT] }

    /** Minutes from the adhan to the iqama, by English prayer key. */
    val iqamaMinutes: Flow<Map<String, Int>> = context.dataStore.freshData.map { prefs ->
        Iqama.DEFAULT_MINUTES.mapValues { (prayer, minutes) -> prefs[iqamaKey(prayer)] ?: minutes }
    }
    val adhanSounds: Flow<Map<String, AdhanSound>> = context.dataStore.freshData.map { prefs ->
        Iqama.DEFAULT_MINUTES.mapValues { (prayer, _) -> AdhanSound.of(prefs[soundKey(prayer)]) }
    }
    val customAdhanName: Flow<String?> = context.dataStore.freshData.map { it[CUSTOM_ADHAN_NAME] }
    val ramadanMode: Flow<RamadanMode> = context.dataStore.freshData.map { RamadanMode.of(it[RAMADAN_MODE]) }
    val iqamaReminder: Flow<Boolean> = context.dataStore.freshData.map { it[IQAMA_REMINDER] ?: true }
    val fridayReminder: Flow<Boolean> = context.dataStore.freshData.map { it[FRIDAY_REMINDER] ?: true }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.freshData.map { it[NOTIFICATIONS_ENABLED] ?: true }
    val adhanEnabled: Flow<Boolean> = context.dataStore.freshData.map { it[ADHAN_ENABLED] ?: true }
    val languageCode: Flow<String> = context.dataStore.freshData.map { prefs ->
        prefs[LANGUAGE_CODE] ?: LocaleUtils.deviceLanguage()
    }

    /** Whether to behave as a TV: detected, unless the user chose it in the settings. */
    val tvMode: Flow<Boolean> = context.dataStore.freshData.map { it[TV_MODE] ?: DeviceUtils.isTv(context) }

    val prayerStates: Flow<Map<String, Boolean>> = context.dataStore.freshData.map { prefs ->
        mapOf(
            "Fajr" to (prefs[FAJR_PRAYED] ?: false),
            "Dhuhr" to (prefs[DHUHR_PRAYED] ?: false),
            "Asr" to (prefs[ASR_PRAYED] ?: false),
            "Maghrib" to (prefs[MAGHRIB_PRAYED] ?: false),
            "Isha" to (prefs[ISHA_PRAYED] ?: false)
        )
    }

    // Streak flows intentionally removed — feature deleted
    val lavaPerformanceMode: Flow<String> = context.dataStore.freshData.map {
        it[LAVA_PERFORMANCE_MODE] ?: "BALANCED"
    }

    val fajrOffset: Flow<Int> = context.dataStore.freshData.map { it[FAJR_OFFSET] ?: 0 }
    val dhuhrOffset: Flow<Int> = context.dataStore.freshData.map { it[DHUHR_OFFSET] ?: 0 }
    val asrOffset: Flow<Int> = context.dataStore.freshData.map { it[ASR_OFFSET] ?: 0 }
    val maghribOffset: Flow<Int> = context.dataStore.freshData.map { it[MAGHRIB_OFFSET] ?: 0 }
    val ishaOffset: Flow<Int> = context.dataStore.freshData.map { it[ISHA_OFFSET] ?: 0 }

    /** All offsets by English prayer key. */
    val prayerOffsets: Flow<Map<String, Int>> = context.dataStore.freshData.map { prefs ->
        mapOf(
            "Fajr" to (prefs[FAJR_OFFSET] ?: 0),
            "Dhuhr" to (prefs[DHUHR_OFFSET] ?: 0),
            "Asr" to (prefs[ASR_OFFSET] ?: 0),
            "Maghrib" to (prefs[MAGHRIB_OFFSET] ?: 0),
            "Isha" to (prefs[ISHA_OFFSET] ?: 0)
        )
    }

    // Setters
    suspend fun setCity(city: City) {
        context.dataStore.change { prefs ->
            prefs[SELECTED_CITY] = city.name
            prefs[CITY_AR] = city.nameAr
            prefs[SELECTED_COUNTRY] = Countries.displayName(city.countryCode, "en")
            prefs[COUNTRY_CODE] = city.countryCode
            prefs[LATITUDE] = city.latitude
            prefs[LONGITUDE] = city.longitude
        }
    }

    suspend fun setCalculationMethod(method: Int) {
        context.dataStore.change { it[CALCULATION_METHOD] = method }
    }

    suspend fun setIqamaMinutes(prayer: String, minutes: Int) {
        context.dataStore.change { it[iqamaKey(prayer)] = minutes.coerceIn(0, Iqama.MAX_MINUTES) }
    }

    suspend fun setAdhanSound(prayer: String, sound: AdhanSound) {
        context.dataStore.change { it[soundKey(prayer)] = sound.name }
    }

    suspend fun setCustomAdhanName(name: String) {
        context.dataStore.change { it[CUSTOM_ADHAN_NAME] = name }
    }

    suspend fun setRamadanMode(mode: RamadanMode) {
        context.dataStore.change { it[RAMADAN_MODE] = mode.name }
    }

    suspend fun setIqamaReminder(enabled: Boolean) {
        context.dataStore.change { it[IQAMA_REMINDER] = enabled }
    }

    suspend fun setFridayReminder(enabled: Boolean) {
        context.dataStore.change { it[FRIDAY_REMINDER] = enabled }
    }

    suspend fun setWelcomeDone() {
        context.dataStore.change { it[WELCOME_DONE] = true }
    }

    suspend fun savePrayerTimes(json: String, nextFajr: String, date: String, source: String, city: String) {
        context.dataStore.change { prefs ->
            val lastDate = prefs[LAST_UPDATE_DATE]
            
            prefs[PRAYER_TIMES_JSON] = json
            prefs[NEXT_DAY_FAJR_TIME] = nextFajr
            prefs[LAST_UPDATE_DATE] = date
            prefs[TIMES_SOURCE] = source
            prefs[TIMES_CITY] = city
            prefs[LAST_FETCH_AT] = System.currentTimeMillis()
            
            // Only reset prayer states if the date is actually different from the last update
            if (lastDate != date) {
                resetPrayerStates(prefs)
            }
        }
    }

    private fun resetPrayerStates(prefs: MutablePreferences) {
        prefs[FAJR_PRAYED] = false
        prefs[DHUHR_PRAYED] = false
        prefs[ASR_PRAYED] = false
        prefs[MAGHRIB_PRAYED] = false
        prefs[ISHA_PRAYED] = false
    }

    suspend fun setPrayerPrayed(prayerName: String, prayed: Boolean) {
        context.dataStore.change { prefs ->
            when (prayerName) {
                "Fajr" -> prefs[FAJR_PRAYED] = prayed
                "Dhuhr" -> prefs[DHUHR_PRAYED] = prayed
                "Asr" -> prefs[ASR_PRAYED] = prayed
                "Maghrib" -> prefs[MAGHRIB_PRAYED] = prayed
                "Isha" -> prefs[ISHA_PRAYED] = prayed
            }
        }
    }

    // updateStreak() intentionally removed — streak feature deleted

    suspend fun setLavaMode(mode: String) {
        context.dataStore.change { prefs ->
            prefs[LAVA_PERFORMANCE_MODE] = mode
        }
    }

    suspend fun setOffset(prayerName: String, offset: Int) {
        context.dataStore.change { prefs ->
            when (prayerName) {
                "Fajr" -> prefs[FAJR_OFFSET] = offset
                "Dhuhr" -> prefs[DHUHR_OFFSET] = offset
                "Asr" -> prefs[ASR_OFFSET] = offset
                "Maghrib" -> prefs[MAGHRIB_OFFSET] = offset
                "Isha" -> prefs[ISHA_OFFSET] = offset
            }
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.change { it[NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setAdhanEnabled(enabled: Boolean) {
        context.dataStore.change { it[ADHAN_ENABLED] = enabled }
    }

    suspend fun setTvMode(enabled: Boolean) {
        context.dataStore.change { it[TV_MODE] = enabled }
    }

    suspend fun setLanguageCode(code: String) {
        context.dataStore.change { it[LANGUAGE_CODE] = code }
    }
}
