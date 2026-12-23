package com.amjad.mawaqeeti.util

import androidx.annotation.StringRes
import com.amjad.mawaqeeti.R

/** The calculation methods of the Aladhan API, by the API's own numbers. */
object CalculationMethods {

    /** Follow the country of the chosen city. */
    const val AUTO = -1

    private const val MUSLIM_WORLD_LEAGUE = 3

    val names: Map<Int, Int> = linkedMapOf(
        3 to R.string.method_mwl,
        4 to R.string.method_makkah,
        5 to R.string.method_egypt,
        23 to R.string.method_jordan,
        8 to R.string.method_gulf,
        16 to R.string.method_dubai,
        9 to R.string.method_kuwait,
        10 to R.string.method_qatar,
        18 to R.string.method_tunisia,
        19 to R.string.method_algeria,
        21 to R.string.method_morocco,
        13 to R.string.method_turkey,
        12 to R.string.method_france,
        22 to R.string.method_portugal,
        14 to R.string.method_russia,
        2 to R.string.method_isna,
        1 to R.string.method_karachi,
        11 to R.string.method_singapore,
        17 to R.string.method_malaysia,
        20 to R.string.method_indonesia,
        15 to R.string.method_moonsighting,
        7 to R.string.method_tehran,
        0 to R.string.method_jafari
    )

    @StringRes
    fun nameOf(method: Int): Int = names[method] ?: R.string.method_mwl

    /** Only countries whose own authority has a method. The rest use the Muslim World League. */
    fun forCountry(countryCode: String?): Int = when (countryCode) {
        "SA" -> 4
        "EG" -> 5
        "JO" -> 23
        "BH", "OM" -> 8
        "AE" -> 16
        "KW" -> 9
        "QA" -> 10
        "TN" -> 18
        "DZ" -> 19
        "MA" -> 21
        "TR" -> 13
        "FR" -> 12
        "PT" -> 22
        "RU" -> 14
        "US", "CA" -> 2
        "PK", "IN", "BD", "AF" -> 1
        "SG" -> 11
        "MY" -> 17
        "ID" -> 20
        "IR" -> 7
        else -> MUSLIM_WORLD_LEAGUE
    }

    fun resolve(chosen: Int, countryCode: String?): Int =
        if (chosen == AUTO) forCountry(countryCode) else chosen
}
