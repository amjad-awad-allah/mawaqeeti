package com.amjad.mawaqeeti.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.amjad.mawaqeeti.data.city.City
import com.amjad.mawaqeeti.data.model.AdhanSound
import com.amjad.mawaqeeti.data.model.DhikrKind
import com.amjad.mawaqeeti.data.model.PRAYER_KEYS
import com.amjad.mawaqeeti.data.model.StoredDay
import com.amjad.mawaqeeti.data.model.StoredTimes
import com.amjad.mawaqeeti.data.model.Timings
import com.amjad.mawaqeeti.util.CalculationMethods
import com.amjad.mawaqeeti.util.Countries
import com.amjad.mawaqeeti.util.Iqama
import com.amjad.mawaqeeti.util.RamadanMode
import com.amjad.mawaqeeti.util.LocaleUtils
import com.google.gson.Gson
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

/** Starts again without settings if the file is damaged, for example by a power cut. Otherwise the app could never open again. */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mawaqeeti_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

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

/** Raise it when the policy text changes in a way that matters. Everyone is then asked again. */
const val PRIVACY_POLICY_VERSION = 1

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

    /** Changes with everything that the times depend on. It is stored with them. */
    fun timesSource(method: Int): String = "$city|$country|$latitude|$longitude|$method"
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
        val LATER_DAYS_JSON = stringPreferencesKey("laterPrayerDaysJson")
        val LAST_UPDATE_DATE = stringPreferencesKey("lastPrayerDataUpdateDate")
        val TIMES_SOURCE = stringPreferencesKey("prayerTimesSource")
        val TIMES_CITY = stringPreferencesKey("prayerTimesCity")
        val TIMES_UTC_OFFSET = stringPreferencesKey("prayerTimesUtcOffset")
        val LAST_FETCH_AT = longPreferencesKey("lastPrayerDataFetchAt")
        
        val LAVA_PERFORMANCE_MODE = stringPreferencesKey("lavaPerformanceMode")
        
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ADHAN_ENABLED = booleanPreferencesKey("adhan_enabled")
        val RAMADAN_MODE = stringPreferencesKey("ramadan_mode")
        val IQAMA_REMINDER = booleanPreferencesKey("iqama_reminder")
        val FRIDAY_REMINDER = booleanPreferencesKey("friday_reminder")
        val WELCOME_DONE = booleanPreferencesKey("welcome_done")
        val CUSTOM_ADHAN_NAME = stringPreferencesKey("custom_adhan_name")
        /** Minutes the user moved a prayer by, for example "fajrOffset". */
        private fun offsetKey(prayer: String) = intPreferencesKey("${prayer.lowercase()}Offset")
        private fun iqamaKey(prayer: String) = intPreferencesKey("iqama_$prayer")
        private fun soundKey(prayer: String) = stringPreferencesKey("adhan_sound_$prayer")
        private fun dhikrKey(kind: DhikrKind) = booleanPreferencesKey("dhikr_${kind.name}")

        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val POLICY_ACCEPTED = intPreferencesKey("privacy_policy_accepted")
        val UNSUPPORTED_TOLD = stringSetPreferencesKey("unsupported_permissions_told")
        val DISPLAY_AFTER = intPreferencesKey("display_after_minutes")
        val DISPLAY_BACKGROUND = stringPreferencesKey("display_background")

        /** In the order that the button goes through them. The first is the default. */
        private val DISPLAY_BACKGROUNDS = listOf("LAVALAMP", "DARK", "DYNAMIC")
        private const val MAX_OFFSET_MINUTES = 60

        private val gson = Gson()

        private fun offsetsOf(prefs: Preferences): Map<String, Int> =
            PRAYER_KEYS.associateWith { prefs[offsetKey(it)] ?: 0 }

        internal fun storedTimesOf(prefs: Preferences) = StoredTimes(
            timings = prefs[PRAYER_TIMES_JSON]?.let { gson.fromJson(it, Timings::class.java) },
            nextDayFajr = prefs[NEXT_DAY_FAJR_TIME],
            date = prefs[LAST_UPDATE_DATE],
            city = prefs[TIMES_CITY],
            fetchedAt = prefs[LAST_FETCH_AT],
            utcOffset = prefs[TIMES_UTC_OFFSET],
            source = prefs[TIMES_SOURCE],
            offsets = offsetsOf(prefs),
            laterDays = prefs[LATER_DAYS_JSON]?.let { gson.fromJson(it, Array<StoredDay>::class.java).toList() }.orEmpty()
        )
    }

    // Getters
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

    /** Whether the user agreed to the current text of the privacy policy. */
    val policyAccepted: Flow<Boolean> =
        context.dataStore.freshData.map { (it[POLICY_ACCEPTED] ?: 0) >= PRIVACY_POLICY_VERSION }

    /** Names of the permissions of which the user knows that this TV does not support them. */
    val unsupportedTold: Flow<Set<String>> = context.dataStore.freshData.map { it[UNSUPPORTED_TOLD].orEmpty() }

    /** Minutes without a key press until the display mode opens by itself. 0 means never. */
    val displayAfterMinutes: Flow<Int> = context.dataStore.freshData.map { it[DISPLAY_AFTER] ?: 0 }

    /** Behind the display mode: "LAVALAMP", "DARK" or "DYNAMIC". */
    val displayBackground: Flow<String> = context.dataStore.freshData.map { prefs ->
        prefs[DISPLAY_BACKGROUND]?.takeIf { it in DISPLAY_BACKGROUNDS } ?: DISPLAY_BACKGROUNDS.first()
    }

    /** The last fetched times, all read at once so that they always belong together. */
    val storedTimes: Flow<StoredTimes> = context.dataStore.freshData.map(::storedTimesOf)

    val lastUpdateDate: Flow<String?> = context.dataStore.freshData.map { it[LAST_UPDATE_DATE] }
    /** The city, country and method the stored times were fetched for. */
    val timesSource: Flow<String?> = context.dataStore.freshData.map { it[TIMES_SOURCE] }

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

    /** The kinds of adhkar that show on the home screen and in the display mode. */
    val adhkar: Flow<Set<DhikrKind>> = context.dataStore.freshData.map { prefs ->
        DhikrKind.entries.filter { prefs[dhikrKey(it)] ?: true }.toSet()
    }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.freshData.map { it[NOTIFICATIONS_ENABLED] ?: true }
    val adhanEnabled: Flow<Boolean> = context.dataStore.freshData.map { it[ADHAN_ENABLED] ?: true }
    val languageCode: Flow<String> = context.dataStore.freshData.map { prefs ->
        prefs[LANGUAGE_CODE] ?: LocaleUtils.deviceLanguage()
    }

    val lavaPerformanceMode: Flow<String> = context.dataStore.freshData.map {
        it[LAVA_PERFORMANCE_MODE] ?: "BALANCED"
    }

    /** Minutes the user moved each prayer by, by English prayer key. */
    val prayerOffsets: Flow<Map<String, Int>> = context.dataStore.freshData.map(::offsetsOf)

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

    // The next four count on from the stored value within the write itself. Reading it before
    // would lose a step when the button is pressed quickly.
    suspend fun changeIqamaMinutes(prayer: String, by: Int) {
        context.dataStore.change {
            val before = it[iqamaKey(prayer)] ?: Iqama.DEFAULT_MINUTES[prayer] ?: 0
            it[iqamaKey(prayer)] = (before + by).coerceIn(0, Iqama.MAX_MINUTES)
        }
    }

    suspend fun changeOffset(prayer: String, by: Int) {
        context.dataStore.change {
            it[offsetKey(prayer)] =
                ((it[offsetKey(prayer)] ?: 0) + by).coerceIn(-MAX_OFFSET_MINUTES, MAX_OFFSET_MINUTES)
        }
    }

    suspend fun nextDisplayBackground() {
        context.dataStore.change {
            val current = DISPLAY_BACKGROUNDS.indexOf(it[DISPLAY_BACKGROUND]).coerceAtLeast(0)
            it[DISPLAY_BACKGROUND] = DISPLAY_BACKGROUNDS[(current + 1) % DISPLAY_BACKGROUNDS.size]
        }
    }

    /** The user's own recording is only offered once there is one. */
    suspend fun nextAdhanSound(prayer: String) {
        context.dataStore.change { prefs ->
            val options = AdhanSound.entries.filter {
                it != AdhanSound.CUSTOM || prefs[CUSTOM_ADHAN_NAME] != null
            }
            val current = options.indexOf(AdhanSound.of(prefs[soundKey(prayer)]))
            prefs[soundKey(prayer)] = options[(current + 1) % options.size].name
        }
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

    suspend fun setDhikr(kind: DhikrKind, enabled: Boolean) {
        context.dataStore.change { it[dhikrKey(kind)] = enabled }
    }

    suspend fun acceptPolicy() {
        context.dataStore.change { it[POLICY_ACCEPTED] = PRIVACY_POLICY_VERSION }
    }

    suspend fun addUnsupportedTold(permission: String) {
        context.dataStore.change { it[UNSUPPORTED_TOLD] = it[UNSUPPORTED_TOLD].orEmpty() + permission }
    }

    suspend fun setDisplayAfterMinutes(minutes: Int) {
        context.dataStore.change { it[DISPLAY_AFTER] = minutes }
    }

    suspend fun setWelcomeDone() {
        context.dataStore.change { it[WELCOME_DONE] = true }
    }

    /** @param days in order, from today on. */
    suspend fun savePrayerTimes(days: List<StoredDay>, source: String, city: String) {
        val today = days.first()
        val later = days.drop(1)
        context.dataStore.change { prefs ->
            prefs[PRAYER_TIMES_JSON] = gson.toJson(today.timings)
            prefs.setOrRemove(NEXT_DAY_FAJR_TIME, later.firstOrNull()?.timings?.Fajr)
            prefs[LATER_DAYS_JSON] = gson.toJson(later)
            prefs[LAST_UPDATE_DATE] = today.date
            prefs[TIMES_SOURCE] = source
            prefs[TIMES_CITY] = city
            prefs.setOrRemove(TIMES_UTC_OFFSET, today.utcOffset)
            prefs[LAST_FETCH_AT] = System.currentTimeMillis()
        }
    }

    private fun MutablePreferences.setOrRemove(key: Preferences.Key<String>, value: String?) {
        if (value != null) this[key] = value else remove(key)
    }

    suspend fun setLavaMode(mode: String) {
        context.dataStore.change { prefs ->
            prefs[LAVA_PERFORMANCE_MODE] = mode
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.change { it[NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setAdhanEnabled(enabled: Boolean) {
        context.dataStore.change { it[ADHAN_ENABLED] = enabled }
    }

    suspend fun setLanguageCode(code: String) {
        context.dataStore.change { it[LANGUAGE_CODE] = code }
    }
}
