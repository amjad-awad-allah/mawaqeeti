package com.amjad.mawaqeeti.data.remote

import com.amjad.mawaqeeti.data.model.AladhanResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Both give one entry for every day, the first and the last included. The dates are dd-MM-yyyy. */
interface AladhanApi {
    @GET("calendarByCity/from/{from}/to/{to}")
    suspend fun getTimings(
        @Path("from") from: String,
        @Path("to") to: String,
        @Query("city") city: String,
        @Query("country") country: String,
        @Query("method") method: Int,
        // 2027-04-01T05:11:00+02:00 instead of 05:11, because of the difference to UTC at the end
        @Query("iso8601") withUtcOffset: Boolean = true
    ): AladhanResponse

    @GET("calendar/from/{from}/to/{to}")
    suspend fun getTimingsByLocation(
        @Path("from") from: String,
        @Path("to") to: String,
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("method") method: Int,
        // 2027-04-01T05:11:00+02:00 instead of 05:11, because of the difference to UTC at the end
        @Query("iso8601") withUtcOffset: Boolean = true
    ): AladhanResponse
}
