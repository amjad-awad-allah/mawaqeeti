package com.amjad.mawaqeeti.ui.city

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.city.City
import com.amjad.mawaqeeti.data.city.CityIndex
import com.amjad.mawaqeeti.data.city.CityRepository
import com.amjad.mawaqeeti.data.local.DataStoreManager
import com.amjad.mawaqeeti.data.remote.InternetLocationApi
import com.amjad.mawaqeeti.notification.PrayerRefreshWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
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
    /** Cities around the internet connection. That place is only rough, so the user picks one. */
    val nearby: List<City> = emptyList()
)

@HiltViewModel
class CityPickerViewModel @Inject constructor(
    private val dataStore: DataStoreManager,
    cities: CityRepository,
    private val internetLocation: InternetLocationApi,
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
            val found = onIndex { cities -> cities.search(query) { ensureActive() } }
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
        // The approximate location is enough to find a city. Before Android 12 GPS needs the exact one
        listOfNotNull(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }
        )
            .filter { runCatching { locationManager.isProviderEnabled(it) }.getOrDefault(false) }

    /** False on most TVs. Asking for the location permission would be of no use then. */
    fun deviceHasLocation(): Boolean = providers().isNotEmpty()

    /**
     * Saves the city at once if the device knows where it is. Otherwise lists the cities around
     * the internet connection. Call only once the location permission is granted, or if
     * [deviceHasLocation] is false.
     */
    fun detect(onSaved: (City) -> Unit) {
        if (_state.value.detecting) return
        _state.update { it.copy(detecting = true, detectFailed = false, nearby = emptyList()) }
        viewModelScope.launch {
            val place = if (deviceHasLocation()) currentLocation() else null
            val city = place?.let { found -> onIndex { it.nearest(found.latitude, found.longitude) } }
            val nearby = if (city == null) citiesNearConnection() else emptyList()
            _state.update {
                it.copy(detecting = false, detectFailed = city == null && nearby.isEmpty(), nearby = nearby)
            }
            if (city != null) select(city, onSaved)
        }
    }

    private suspend fun citiesNearConnection(): List<City> {
        val place = try {
            withTimeoutOrNull(INTERNET_TIMEOUT_MS) { internetLocation.locate() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Mawaqeeti", "Internet location failed: ${e.message}")
            null
        }
        val latitude = place?.latitude ?: return emptyList()
        val longitude = place.longitude ?: return emptyList()
        if (place.success == false) return emptyList()
        return onIndex { it.nearest(latitude, longitude, NEARBY_COUNT) }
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
        const val DETECT_TIMEOUT_MS = 10_000L
        const val INTERNET_TIMEOUT_MS = 10_000L
        const val NEARBY_COUNT = 6
    }
}
