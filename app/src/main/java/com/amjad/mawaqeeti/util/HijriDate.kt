package com.amjad.mawaqeeti.util

import android.content.Context
import com.amjad.mawaqeeti.R
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/**
 * Like "14 / رجب / 1448", or null if the date cannot be converted.
 *
 * The names are our own: java.time is built into the app for older TVs, and that version only
 * knows the Hijri months by number.
 */
fun hijriDateText(context: Context, date: LocalDate): String? = runCatching {
    val hijri = HijrahDate.from(date)
    val month = context.resources.getStringArray(R.array.hijri_months)[hijri.get(ChronoField.MONTH_OF_YEAR) - 1]
    "${hijri.get(ChronoField.DAY_OF_MONTH)} / $month / ${hijri.get(ChronoField.YEAR)}"
}.getOrNull()
