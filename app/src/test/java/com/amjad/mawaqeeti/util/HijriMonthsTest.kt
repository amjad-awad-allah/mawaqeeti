package com.amjad.mawaqeeti.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** A missing month would hide the Hijri date, so both languages need all twelve in order. */
class HijriMonthsTest {

    private fun months(folder: String) =
        Regex("<item>(.*?)</item>").findAll(File("src/main/res/$folder/hijri_months.xml").readText())
            .map { it.groupValues[1] }.toList()

    @Test
    fun bothLanguagesHaveAllMonths() {
        listOf("values" to listOf("Rajab", "Ramadan"), "values-ar" to listOf("رجب", "رمضان")).forEach { (folder, known) ->
            val months = months(folder)
            assertEquals(12, months.toSet().size)
            assertEquals(12, months.size)
            assertEquals(known, listOf(months[6], months[8]))
        }
    }
}
