package com.amjad.mawaqeeti.data.city

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Reads the city list. Not a singleton: the list is only in memory while a city is being chosen. */
class CityRepository @Inject constructor(@ApplicationContext private val context: Context) {

    suspend fun load(): CityIndex = withContext(Dispatchers.IO) {
        context.assets.open("cities.tsv").bufferedReader().use { CityIndex(it.readText()) }
    }
}
