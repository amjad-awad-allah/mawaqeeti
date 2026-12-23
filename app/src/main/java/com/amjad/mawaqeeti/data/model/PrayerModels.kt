package com.amjad.mawaqeeti.data.model

import com.google.gson.annotations.SerializedName

data class AladhanResponse(
    val code: Int,
    val status: String,
    val data: PrayerData
)

data class PrayerData(
    val timings: Timings,
    val date: DateInfo
)

data class Timings(
    val Fajr: String,
    val Dhuhr: String,
    val Asr: String,
    val Maghrib: String,
    val Isha: String,
    // Missing in times stored by older versions of the app
    val Sunrise: String? = null,
    val Imsak: String? = null
)

data class DateInfo(
    val readable: String,
    val timestamp: String,
    val hijri: HijriDate,
    val gregorian: GregorianDate
)

data class HijriDate(
    val date: String,
    val month: HijriMonth,
    val year: String
)

data class HijriMonth(
    val number: Int,
    val en: String,
    val ar: String
)

data class GregorianDate(
    val date: String,
    val day: String,
    val month: GregorianMonth,
    val year: String
)

data class GregorianMonth(
    val number: Int,
    val en: String
)

// Domain Model
// `key` = stable English identifier used in ALL business logic (Fajr, Dhuhr, Asr, Maghrib, Isha)
// UI layer translates `key` → localized name via LocaleUtils.getPrayerDisplayName()
data class PrayerTime(
    val key: String,       // Stable English key: "Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"
    val time: String,      // HH:mm format
    val isPrayed: Boolean = false
)
