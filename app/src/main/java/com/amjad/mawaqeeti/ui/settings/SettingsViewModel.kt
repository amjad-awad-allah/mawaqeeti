package com.amjad.mawaqeeti.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.model.AdhanSound
import com.amjad.mawaqeeti.data.model.DhikrKind
import com.amjad.mawaqeeti.data.model.PRAYER_KEYS
import com.amjad.mawaqeeti.notification.AdhanService
import com.amjad.mawaqeeti.notification.CustomAdhan
import com.amjad.mawaqeeti.notification.PrayerAlarmManager
import com.amjad.mawaqeeti.notification.PrayerAlert
import com.amjad.mawaqeeti.notification.PrayerRefreshWorker
import com.amjad.mawaqeeti.util.CalculationMethods
import com.amjad.mawaqeeti.util.Iqama
import com.amjad.mawaqeeti.util.RamadanMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsState(
    val language: String = "en",
    val cityName: String = "",
    val countryCode: String? = null,
    val countryName: String = "",
    val method: Int = CalculationMethods.AUTO,
    val offsets: Map<String, Int> = emptyMap(),
    val iqamaMinutes: Map<String, Int> = Iqama.DEFAULT_MINUTES,
    val iqamaReminder: Boolean = true,
    val sounds: Map<String, AdhanSound> = emptyMap(),
    val customAdhanName: String? = null,
    val notificationsEnabled: Boolean = true,
    val adhanEnabled: Boolean = true,
    val fridayReminder: Boolean = true,
    val ramadanMode: RamadanMode = RamadanMode.AUTO,
    val adhkar: Set<DhikrKind> = DhikrKind.entries.toSet(),
    val backgroundMode: String = "BALANCED",
    /** See [DataStoreManager.displayAfterMinutes]. */
    val displayAfter: Int = 0
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val dataStore: DataStoreManager,
    private val alarms: PrayerAlarmManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    /** Null until the stored settings are read, so that no wrong value ever shows. */
    val state: StateFlow<SettingsState?> = combine(
        combine(dataStore.languageCode, dataStore.location, dataStore.calculationMethod, dataStore.lavaPerformanceMode, dataStore.displayAfterMinutes) {
            language, location, method, background, displayAfter ->
            SettingsState(
                language = language,
                cityName = location.cityName(language),
                countryCode = location.countryCode,
                countryName = location.country,
                method = method,
                backgroundMode = background,
                displayAfter = displayAfter
            )
        },
        combine(dataStore.prayerOffsets, dataStore.iqamaMinutes, dataStore.iqamaReminder, ::Triple),
        combine(dataStore.adhanSounds, dataStore.customAdhanName, ::Pair),
        combine(dataStore.notificationsEnabled, dataStore.adhanEnabled, dataStore.fridayReminder, ::Triple),
        combine(dataStore.ramadanMode, dataStore.adhkar, ::Pair)
    ) { base, (offsets, iqama, iqamaReminder), (sounds, customName), (notifications, adhan, friday), (ramadan, adhkar) ->
        base.copy(
            offsets = offsets,
            iqamaMinutes = iqama,
            iqamaReminder = iqamaReminder,
            sounds = sounds,
            customAdhanName = customName,
            notificationsEnabled = notifications,
            adhanEnabled = adhan,
            fridayReminder = friday,
            ramadanMode = ramadan,
            adhkar = adhkar
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMethod(method: Int) = save {
        dataStore.setCalculationMethod(method)
        PrayerRefreshWorker.enqueueNow(context)
    }

    fun changeOffset(prayer: String, by: Int) = save {
        dataStore.changeOffset(prayer, by)
        alarms.rescheduleFromCache()
    }

    fun changeIqama(prayer: String, by: Int) = save {
        dataStore.changeIqamaMinutes(prayer, by)
        alarms.rescheduleFromCache()
    }

    fun nextSound(prayer: String) = save { dataStore.nextAdhanSound(prayer) }

    /** Uses the recording for all prayers. [onResult] gets false if it cannot be played. */
    fun importAdhan(uri: Uri, onResult: (Boolean) -> Unit) = save {
        val name = CustomAdhan.import(context, uri)
        if (name != null) {
            dataStore.setCustomAdhanName(name)
            PRAYER_KEYS.forEach { dataStore.setAdhanSound(it, AdhanSound.CUSTOM) }
        }
        onResult(name != null)
    }

    fun playAdhan(prayer: String) = save {
        val sound = dataStore.adhanSounds.first()[prayer] ?: AdhanSound.FULL
        if (sound != AdhanSound.SILENT) {
            val alert = PrayerAlert(prayer, 0, 0, dataStore.languageCode.first(), sound)
            runCatching { AdhanService.start(context, alert, fullScreen = false) }
        }
    }

    fun stopAdhan() = AdhanService.stop(context)

    fun setNotificationsEnabled(enabled: Boolean) = save {
        dataStore.setNotificationsEnabled(enabled)
        alarms.rescheduleFromCache() // also starts or ends the service that keeps the app alive
    }

    fun setAdhanEnabled(enabled: Boolean) = save { dataStore.setAdhanEnabled(enabled) }
    fun setIqamaReminder(enabled: Boolean) = save { dataStore.setIqamaReminder(enabled) }
    fun setFridayReminder(enabled: Boolean) = save { dataStore.setFridayReminder(enabled) }
    fun setRamadanMode(mode: RamadanMode) = save { dataStore.setRamadanMode(mode) }
    fun setDhikr(kind: DhikrKind, enabled: Boolean) = save { dataStore.setDhikr(kind, enabled) }
    fun setBackgroundMode(mode: String) = save { dataStore.setLavaMode(mode) }

    fun setDisplayAfter(minutes: Int) = save { dataStore.setDisplayAfterMinutes(minutes) }

    /** [onSaved] runs once the choice is stored, so the app can restart with it. */
    fun setLanguage(code: String, onSaved: () -> Unit) = save {
        dataStore.setLanguageCode(code)
        onSaved()
    }

    fun acceptPolicy(onSaved: () -> Unit) = save {
        dataStore.acceptPolicy()
        onSaved()
    }

    fun finishWelcome(onSaved: () -> Unit) = save {
        dataStore.setWelcomeDone()
        onSaved()
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
