package com.amjad.mawaqeeti.data.model

/** The part of the Aladhan API's answer that the app uses. */
data class AladhanResponse(val data: List<PrayerData>)

data class PrayerData(val timings: Timings)

/** Named as in the answer. Stored as HH:mm. */
data class Timings(
    val Fajr: String,
    val Dhuhr: String,
    val Asr: String,
    val Maghrib: String,
    val Isha: String,
    // Missing in times stored by older versions of the app
    val Sunrise: String? = null,
    val Imsak: String? = null,
    val Sunset: String? = null
)

/** The times of one day. The names are also the ones in the stored JSON. */
data class StoredDay(
    /** yyyy-MM-dd. */
    val date: String,
    val timings: Timings,
    /** The difference between the city and UTC on this day, for example "+02:00". */
    val utcOffset: String?
)

/** The names of the prayers in the code and in the settings. LocaleUtils.getPrayerDisplayName() translates them. */
val PRAYER_KEYS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

/** @param time HH:mm, with the user's adjustment. */
data class PrayerTime(val key: String, val time: String)
