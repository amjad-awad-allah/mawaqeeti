package com.amjad.mawaqeeti.ui.city

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.city.City
import com.amjad.mawaqeeti.data.city.CityIndex
import com.amjad.mawaqeeti.data.city.CityRepository
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.notification.PrayerRefreshWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

data class CityPickerState(
    val query: String = "",
    val results: List<City> = emptyList(),
    /** True once [results] belong to [query], so "nothing found" is only said when it is so. */
    val searched: Boolean = false,
    val suggestions: List<City> = emptyList(),
    val language: String = "en",
    val detecting: Boolean = false,
    val detectFailed: Boolean = false,
    /** Location is switched off for the whole device. */
    val locationOff: Boolean = false
)

@HiltViewModel
class CityPickerViewModel @Inject constructor(
    private val dataStore: DataStoreManager,
    cities: CityRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val index = viewModelScope.async { cities.load() }
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var searchJob: Job? = null

    private val _state = MutableStateFlow(
        CityPickerState(
            // LocaleUtils sets this to the app's language, so the right letters show at once
            language = Locale.getDefault().language
        )
    )
    val state: StateFlow<CityPickerState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            dataStore.languageCode.collect { code -> _state.update { it.copy(language = code) } }
        }
        viewModelScope.launch {
            val nearby = onIndex { it.inTimeZone(ZoneId.systemDefault().id) }
            _state.update { it.copy(suggestions = nearby) }
        }
    }

    private suspend fun <T> onIndex(block: (CityIndex) -> T): T {
        val loaded = index.await()
        return withContext(Dispatchers.Default) { block(loaded) }
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query, searched = false, detectFailed = false) }
        searchJob?.cancel() // an older, slower search must not replace a newer one
        searchJob = viewModelScope.launch {
            val found = onIndex { it.search(query) }
            _state.update { it.copy(results = found, searched = query.isNotBlank()) }
        }
    }

    fun append(text: String) = setQuery(_state.value.query + text)

    fun backspace() = setQuery(_state.value.query.dropLast(1))

    fun select(city: City, onSaved: (City) -> Unit) {
        viewModelScope.launch {
            dataStore.setCity(city)
            // A worker, so the fetch still finishes if the user leaves the app
            PrayerRefreshWorker.enqueueNow(context)
            onSaved(city)
        }
    }

    private fun providers(): List<String> =
        listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { runCatching { locationManager.isProviderEnabled(it) }.getOrDefault(false) }

    /** Checked before asking for the permission, which would be of no use then. */
    fun checkLocationOn(): Boolean {
        val on = providers().isNotEmpty()
        _state.update { it.copy(locationOff = !on, detectFailed = false) }
        return on
    }

    /** Call only once the location permission is granted. */
    fun detect(onSaved: (City) -> Unit) {
        if (_state.value.detecting) return
        _state.update { it.copy(detecting = true, detectFailed = false) }
        viewModelScope.launch {
            val place = currentLocation()
            val city = place?.let { found -> onIndex { it.nearest(found.latitude, found.longitude) } }
            _state.update { it.copy(detecting = false, detectFailed = city == null) }
            if (city != null) select(city, onSaved)
        }
    }

    /** Most TVs have no GPS and some never answer, so this gives up after a while. */
    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        val result = CompletableDeferred<Location>()
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { result.complete(location) }
            // These three have no default before Android 11 and would crash
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        return try {
            val providers = providers()
            providers.forEach { locationManager.requestLocationUpdates(it, 0L, 0f, listener, context.mainLooper) }
            withTimeoutOrNull(DETECT_TIMEOUT_MS) { result.await() }
                ?: providers.firstNotNullOfOrNull { locationManager.getLastKnownLocation(it) }
        } catch (e: SecurityException) {
            Log.w("Mawaqeeti", "Location not allowed: ${e.message}")
            null
        } finally {
            locationManager.removeUpdates(listener)
        }
    }

    private companion object {
        const val DETECT_TIMEOUT_MS = 20_000L
    }
}
