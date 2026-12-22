package com.amjad.mawaqeeti.data.city

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Runs on the real city file, so it also checks the data that ships with the app. */
class CityIndexTest {

    private fun first(query: String) = index.search(query).firstOrNull()?.let { it.name to it.countryCode }

    @Test
    fun arabicNamesAreFoundHoweverTheyAreWritten() {
        assertEquals("Gaza" to "PS", first("غزة"))
        assertEquals("Gaza" to "PS", first("غزه"))
        assertEquals("Amman" to "JO", first("عمان"))
        assertEquals("Essen" to "DE", first("ايسن"))
        assertEquals("Essen" to "DE", first("إيسن"))
        assertEquals("Cairo" to "EG", first("القاهرة"))
        assertEquals("Cairo" to "EG", first("قاهره"))
        assertEquals("Riyadh" to "SA", first("رياض"))
        assertEquals("Damascus" to "SY", first("دمشق"))
    }

    @Test
    fun latinNamesAreFoundWithoutAccents() {
        assertEquals("Köln" to "DE", first("koln"))
        assertEquals("Köln" to "DE", first("cologne"))
        assertEquals("Munich" to "DE", first("münchen"))
        assertEquals("Essen" to "DE", first("ESSEN"))
        assertEquals("Aleppo" to "SY", first("alepp"))
    }

    @Test
    fun twoLettersAreEnoughForManyResults() {
        assertEquals(8, index.search("غز").size.coerceAtLeast(index.search("be").size))
        assertTrue(index.search("غز").any { it.name == "Gaza" })
    }

    @Test
    fun nonsenseFindsNothing() {
        assertTrue(index.search("").isEmpty())
        assertTrue(index.search("  ").isEmpty())
        assertTrue(index.search("!?").isEmpty())
        assertTrue(index.search("qqzzxx").isEmpty())
    }

    @Test
    fun suggestionsComeFromTheTimeZone() {
        assertTrue(index.inTimeZone("Asia/Gaza").any { it.name == "Gaza" })
        assertEquals("Berlin", index.inTimeZone("Europe/Berlin").first().name)
        assertTrue(index.inTimeZone("No/Where").isEmpty())
    }

    @Test
    fun nearestCityIsRight() {
        assertEquals("PS", index.nearest(31.50, 34.46)!!.countryCode)
        assertEquals("Essen", index.nearest(51.457, 7.012)!!.name)
        // Just across the date line from Fiji's Taveuni
        assertNotNull(index.nearest(-16.8, -179.9))
        assertEquals("FJ", index.nearest(-16.8, -179.9)!!.countryCode)
    }

    @Test
    fun everyCityIsUsable() {
        val lines = file.readLines()
        val zones = lines.first().split('\t').size
        lines.drop(1).forEach { line ->
            val parts = line.split('\t')
            assertEquals(line, 7, parts.size)
            assertTrue(line, parts[0].isNotBlank() && parts[2].length == 2)
            assertTrue(line, parts[3].toDouble() in -90.0..90.0 && parts[4].toDouble() in -180.0..180.0)
            assertTrue(line, parts[5].toInt() in 0 until zones)
            // The file is written by a script, so its spellings must match what the search does
            listOf(parts[0], parts[1]).map(CityIndex::normalize).filter { it.isNotEmpty() }.forEach { name ->
                assertTrue(line, parts[6].split('|').any { it.startsWith(name) })
            }
        }
    }

    private companion object {
        val file = File("src/main/assets/cities.tsv")
        val index = file.bufferedReader().useLines { CityIndex(it) }
    }
}
