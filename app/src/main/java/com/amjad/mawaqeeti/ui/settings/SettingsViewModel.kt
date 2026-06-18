package com.amjad.mawaqeeti.ui.settings

import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amjad.mawaqeeti.data.local.DataStoreManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class LocationSuggestion(
    val city: String,
    val country: String,
    val displayName: String
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val dataStore: DataStoreManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val selectedCity = dataStore.selectedCity.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), "Gaza")
    val selectedCountry = dataStore.selectedCountry.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), "Palestine")
    val selectedMethod = dataStore.selectedMethod.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 3)
    val lavaMode = dataStore.lavaPerformanceMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), "BALANCED")

    val fajrOffset = dataStore.fajrOffset.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)
    val dhuhrOffset = dataStore.dhuhrOffset.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)
    val asrOffset = dataStore.asrOffset.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)
    val maghribOffset = dataStore.maghribOffset.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)
    val ishaOffset = dataStore.ishaOffset.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)

    val notificationsEnabled = dataStore.notificationsEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)
    val adhanEnabled = dataStore.adhanEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)
    val languageCode = dataStore.languageCode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), if (java.util.Locale.getDefault().language.startsWith("ar")) "ar" else "en")

    private val _searchSuggestions = MutableStateFlow<List<LocationSuggestion>>(emptyList())
    val searchSuggestions: StateFlow<List<LocationSuggestion>> = _searchSuggestions.asStateFlow()

    private val _isDetectingLocation = MutableStateFlow(false)
    val isDetectingLocation: StateFlow<Boolean> = _isDetectingLocation.asStateFlow()

    fun updateLocation(city: String, country: String, method: Int) {
        viewModelScope.launch {
            dataStore.updateLocation(city, country, method)
        }
    }

    fun setLavaMode(mode: String) {
        viewModelScope.launch {
            dataStore.setLavaMode(mode)
        }
    }

    fun updateOffset(prayer: String, value: Int) {
        viewModelScope.launch {
            when (prayer) {
                "Fajr" -> dataStore.setOffset("Fajr", value)
                "Dhuhr" -> dataStore.setOffset("Dhuhr", value)
                "Asr" -> dataStore.setOffset("Asr", value)
                "Maghrib" -> dataStore.setOffset("Maghrib", value)
                "Isha" -> dataStore.setOffset("Isha", value)
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setNotificationsEnabled(enabled)
        }
    }

    fun setAdhanEnabled(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setAdhanEnabled(enabled)
        }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch {
            dataStore.setLanguageCode(code)
        }
    }

    fun searchCities(query: String) {
        if (query.trim().length < 2) {
            _searchSuggestions.value = emptyList()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocationName(query, 5)
                if (addresses != null) {
                    val list = addresses.mapNotNull { address ->
                        val city = address.locality ?: address.subAdminArea ?: address.adminArea ?: address.featureName
                        val country = address.countryName
                        if (city != null && country != null) {
                            LocationSuggestion(city, country, "$city, $country")
                        } else null
                    }.distinctBy { it.displayName }
                    _searchSuggestions.value = list
                } else {
                    _searchSuggestions.value = emptyList()
                }
            } catch (e: Exception) {
                _searchSuggestions.value = emptyList()
            }
        }
    }

    fun clearSuggestions() {
        _searchSuggestions.value = emptyList()
    }

    fun detectCurrentLocation(
        onSuccess: (city: String, country: String) -> Unit,
        onError: (String) -> Unit
    ) {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

        if (!isGpsEnabled && !isNetworkEnabled) {
            onError(context.getString(com.amjad.mawaqeeti.R.string.location_error, "GPS/Network disabled"))
            return
        }

        _isDetectingLocation.value = true
        val provider = if (isNetworkEnabled) LocationManager.NETWORK_PROVIDER else LocationManager.GPS_PROVIDER

        try {
            val lastKnown = locationManager.getLastKnownLocation(provider)
            if (lastKnown != null && (System.currentTimeMillis() - lastKnown.time) < 3 * 60 * 1000) {
                resolveCoordinates(lastKnown.latitude, lastKnown.longitude, onSuccess, onError)
                return
            }

            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(location: Location) {
                    locationManager.removeUpdates(this)
                    resolveCoordinates(location.latitude, location.longitude, onSuccess, onError)
                }
                override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                override fun onProviderEnabled(p: String) {}
                override fun onProviderDisabled(p: String) {}
            }
            locationManager.requestLocationUpdates(provider, 0L, 0f, listener, context.mainLooper)
        } catch (e: SecurityException) {
            _isDetectingLocation.value = false
            onError(context.getString(com.amjad.mawaqeeti.R.string.location_permission_denied))
        } catch (e: Exception) {
            _isDetectingLocation.value = false
            onError(e.message ?: "Unknown location detection error")
        }
    }

    private fun resolveCoordinates(
        lat: Double,
        lon: Double,
        onSuccess: (String, String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        val address = addresses.firstOrNull()
                        if (address != null) {
                            val city = address.locality ?: address.subAdminArea ?: address.adminArea ?: ""
                            val country = address.countryName ?: ""
                            if (city.isNotEmpty() && country.isNotEmpty()) {
                                viewModelScope.launch(Dispatchers.Main) {
                                    _isDetectingLocation.value = false
                                    onSuccess(city, country)
                                }
                            } else {
                                viewModelScope.launch(Dispatchers.Main) {
                                    _isDetectingLocation.value = false
                                    onError("Could not determine city or country")
                                }
                            }
                        } else {
                            viewModelScope.launch(Dispatchers.Main) {
                                    _isDetectingLocation.value = false
                                    onError("No address found")
                            }
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(lat, lon, 1)
                    val address = addresses?.firstOrNull()
                    viewModelScope.launch(Dispatchers.Main) {
                        _isDetectingLocation.value = false
                        if (address != null) {
                            val city = address.locality ?: address.subAdminArea ?: address.adminArea ?: ""
                            val country = address.countryName ?: ""
                            if (city.isNotEmpty() && country.isNotEmpty()) {
                                onSuccess(city, country)
                            } else {
                                onError("Could not determine city or country")
                            }
                        } else {
                            onError("No address found")
                        }
                    }
                }
            } catch (e: Exception) {
                viewModelScope.launch(Dispatchers.Main) {
                    _isDetectingLocation.value = false
                    onError(e.message ?: "Failed to resolve coordinates")
                }
            }
        }
    }
}
