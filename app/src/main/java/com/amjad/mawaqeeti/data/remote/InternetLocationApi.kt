package com.amjad.mawaqeeti.data.remote

import retrofit2.http.GET

data class InternetLocation(val success: Boolean?, val latitude: Double?, val longitude: Double?)

/** Tells roughly where an internet connection is, for TVs that cannot find their own location. */
interface InternetLocationApi {
    @GET("https://ipwho.is/?fields=success,latitude,longitude")
    suspend fun locate(): InternetLocation
}
