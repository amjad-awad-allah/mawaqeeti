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

    /** A small list, so that the order of the results is known. The biggest city comes first. */
    private fun small(vararg cities: String) = CityIndex(
        (listOf("Zone/A\tZone/B") + cities.toList().mapIndexed { i, keys ->
            "City$i\t${if (i == 0) "مدينة" else ""}\tXX\t$i\t0\t${i % 2}\t$keys"
        }).joinToString("\n")
    )

    private fun CityIndex.names(query: String, limit: Int = 8) = search(query, limit).map { it.name }

    @Test
    fun namesThatStartWithTheQueryComeFirst() {
        val cities = small("bad essen", "essen", "hessen", "essenheim|other")
        assertEquals(listOf("City1", "City3", "City0"), cities.names("essen"))
        assertEquals(listOf("City1"), cities.names("essen", limit = 1))
        assertEquals(listOf("City1", "City3"), cities.names("essen", limit = 2))
        assertEquals(listOf("City3"), cities.names("other"))
    }

    @Test
    fun shortQueriesListTheUsualNamesFirst() {
        assertTrue(index.search("d").all { it.name.startsWith("D") })
        assertEquals("Dubai" to "AE", first("du"))
        assertTrue(index.search("د").all { it.nameAr.startsWith("د") || it.nameAr.startsWith("الد") })
        assertEquals("Mumbai" to "IN", first("bombaj"))
    }

    @Test
    fun laterWordsAreLimitedToo() {
        val cities = small("a new", "b new", "c new")
        assertEquals(listOf("City0", "City1"), cities.names("new", limit = 2))
    }

    @Test
    fun aSearchCanBeStopped() {
        var seen = 0
        small("one", "two", "three").search("x") { seen++ }
        assertEquals(3, seen)
        assertThrows(IllegalStateException::class.java) { small("one").search("x") { error("stop") } }
    }

    @Test
    fun theArticleAloneIsNotDropped() {
        val cities = small("الرياض", "العين", "رياض")
        assertEquals(listOf("City0", "City1"), cities.names("ال"))
        assertEquals(listOf("City0", "City2"), cities.names("الرياض"))
        assertEquals(listOf("City0", "City2"), cities.names("رياض"))
        assertEquals(listOf("City0", "City1"), cities.names("الر").plus(cities.names("الع")))
    }

    @Test
    fun brokenLinesAreSkipped() {
        val good = "Good\t\tXX\t1\t2\t1\tgood"
        val index = CityIndex(
            listOf("Zone/A\tZone/B", "short\tline", "Bad\t\tXX\tnorth\t2\t0\tbad", "Bad\t\tXX\t1\teast\t0\tbad", good,
                "NoZone\t\tXX\t1\t2\t9\tnozone").joinToString("\n")
        )
        assertTrue(index.search("short").isEmpty() && index.search("bad").isEmpty())
        assertEquals(listOf(City("Good", "", "XX", 1.0, 2.0, "Zone/B")), index.search("good"))
        assertEquals("", index.search("nozone").single().timeZone)
        assertEquals(listOf("Good", "NoZone"), index.nearest(1.0, 2.0, 5).map { it.name })
        assertTrue(index.inTimeZone("Zone/A").isEmpty())
        assertNull(CityIndex("").nearest(0.0, 0.0))
    }

    @Test
    fun suggestionsAreLimited() {
        val cities = small("a", "b", "c", "d", "e")
        assertEquals(listOf("City0", "City2", "City4"), cities.inTimeZone("Zone/A").map { it.name })
        assertEquals(listOf("City1"), cities.inTimeZone("Zone/B", limit = 1).map { it.name })
    }

    @Test
    fun theArabicNameIsShownOnlyInArabicAndWhenKnown() {
        val (first, second) = small("a", "b").nearest(0.0, 0.0, 2)
        assertEquals("مدينة", first.displayName("ar"))
        assertEquals("City0", first.displayName("en"))
        assertEquals("City1", second.displayName("ar"))
    }

    private companion object {
        val file = File("src/main/assets/cities.tsv")
        val index = CityIndex(file.readText())
    }

    @Test
    fun nearestCitiesStartWithTheClosest() {
        val around = index.nearest(51.457, 7.012, 6)
        assertEquals(6, around.size)
        assertEquals("Essen", around.first().name)
        assertEquals(6, around.distinct().size)
        assertTrue(around.all { it.countryCode == "DE" })
    }
}
