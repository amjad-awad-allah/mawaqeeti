package com.amjad.mawaqeeti.data.city

import java.text.Normalizer
import java.util.Locale
import kotlin.math.cos

data class City(
    val name: String,
    /** Empty when no Arabic name is known. */
    val nameAr: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val timeZone: String
) {
    fun displayName(languageCode: String): String =
        if (languageCode == "ar" && nameAr.isNotEmpty()) nameAr else name
}

/**
 * Finds cities without a network. Pure logic; [CityRepository] reads the file.
 *
 * File format (assets/cities.tsv, biggest cities first): the first line lists the time zones.
 * Every other line is name, Arabic name, country, latitude, longitude, time zone number and
 * the spellings to search in, already normalized and separated by "|". A spelling that another
 * one starts with is left out. Data: GeoNames, CC BY 4.0.
 *
 * The text stays as it is, and only the cities that are found are read from it. Reading all 69,000
 * first took a TV several seconds.
 */
class CityIndex(private val text: String) {

    private val zones = text.substringBefore('\n').split('\t')

    /** The start and the end of every line after the first. */
    private inline fun forEachLine(block: (Int, Int) -> Unit) {
        var start = text.indexOf('\n') + 1
        while (start in 1 until text.length) {
            val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
            block(start, end)
            start = end + 1
        }
    }

    /** Null if the line is broken. */
    private fun cityAt(start: Int, end: Int): City? {
        val parts = text.substring(start, end).split('\t')
        if (parts.size < 7) return null
        return City(
            name = parts[0],
            nameAr = parts[1],
            countryCode = parts[2],
            latitude = number(parts[3]) ?: return null,
            longitude = number(parts[4]) ?: return null,
            timeZone = parts[5].toIntOrNull()?.let(zones::getOrNull).orEmpty()
        )
    }

    /** Faster than toDoubleOrNull(), which checks the text with a regular expression first. */
    private fun number(text: String): Double? = try {
        text.toDouble()
    } catch (e: NumberFormatException) {
        null
    }

    /**
     * Cities that start with [query] in any spelling first, then those where a later word does.
     * One or two letters fit some spelling of most big cities (Mumbai is also "Dakbayan sa Bombay"),
     * so then those come first whose usual name fits.
     *
     * @param onEntry called for every city, so a caller can stop a search nobody waits for by throwing.
     */
    fun search(query: String, limit: Int = 8, onEntry: () -> Unit = {}): List<City> {
        val wanted = normalize(query)
        if (wanted.isEmpty()) return emptyList()
        val withoutArticle = wanted.removePrefix("ال").takeIf { it.length >= 2 } ?: wanted

        fun isStartAt(text: String, at: Int) = text.startsWith(wanted, at) ||
            text.startsWith(withoutArticle, if (text.startsWith("ال", at)) at + 2 else at)

        val first = ArrayList<City>()
        val otherSpellings = ArrayList<City>()
        val later = ArrayList<City>()
        forEachLine { start, end ->
            onEntry()
            // From the tab before the spellings on, every spelling follows a tab or "|", and every later word a space
            var starts = false
            var startsLater = false
            var i = text.lastIndexOf('\t', end - 1)
            while (i in start until end && !starts) {
                when (text[i]) {
                    '\t', '|' -> starts = isStartAt(text, i + 1)
                    ' ' -> startsLater = startsLater || text.startsWith(wanted, i + 1)
                }
                i++
            }
            if (starts) {
                val city = cityAt(start, end) ?: return@forEachLine
                if (wanted.length > 2 || isStartAt(normalize(city.name), 0) || isStartAt(normalize(city.nameAr), 0)) {
                    first += city
                    if (first.size == limit) return first
                } else if (otherSpellings.size < limit) {
                    otherSpellings += city
                }
            } else if (startsLater && later.size < limit) {
                cityAt(start, end)?.let { later += it }
            }
        }
        return (first + otherSpellings + later).take(limit)
    }

    /** The biggest cities in [timeZone]. */
    fun inTimeZone(timeZone: String, limit: Int = 4): List<City> {
        val zone = zones.indexOf(timeZone)
        val found = ArrayList<City>()
        if (zone < 0) return found
        val column = "\t$zone\t"
        forEachLine { start, end ->
            if (found.size == limit) return found
            val at = tab(5, start, end)
            if (at >= 0 && text.startsWith(column, at)) cityAt(start, end)?.let { found += it }
        }
        return found
    }

    /** Where the tab number [count] of a line is, or -1. */
    private fun tab(count: Int, start: Int, end: Int): Int {
        var at = start - 1
        repeat(count) {
            at = text.indexOf('\t', at + 1)
            if (at < 0 || at >= end) return -1
        }
        return at
    }

    fun nearest(latitude: Double, longitude: Double): City? = nearest(latitude, longitude, 1).firstOrNull()

    /** The closest one first. */
    fun nearest(latitude: Double, longitude: Double, limit: Int): List<City> {
        val lonScale = cos(Math.toRadians(latitude))
        val closest = ArrayList<Pair<City, Double>>()
        forEachLine { start, end ->
            val from = tab(3, start, end)
            val middle = if (from < 0) -1 else tab(1, from + 1, end)
            val to = if (middle < 0) -1 else tab(1, middle + 1, end)
            if (to < 0) return@forEachLine
            val cityLatitude = number(text.substring(from + 1, middle)) ?: return@forEachLine
            val dLat = cityLatitude - latitude
            // Most cities are too far to the north or south already
            if (closest.size == limit && dLat * dLat >= closest.last().second) return@forEachLine
            val cityLongitude = number(text.substring(middle + 1, to)) ?: return@forEachLine
            // The short way around the date line
            val dLon = (((cityLongitude - longitude) % 360 + 540) % 360 - 180) * lonScale
            val distance = dLat * dLat + dLon * dLon
            if (closest.size == limit && distance >= closest.last().second) return@forEachLine
            val city = cityAt(start, end) ?: return@forEachLine
            // Of two equally close cities the bigger one, which is earlier in the file, stays first
            closest.add(closest.indexOfFirst { it.second > distance }.let { if (it < 0) closest.size else it }, city to distance)
            if (closest.size > limit) closest.removeAt(limit)
        }
        return closest.map { it.first }
    }

    companion object {
        private val marks = Regex("\\p{Mn}+")
        private val separators = Regex("[^\\p{L}\\p{N}]+")

        /** Makes spellings comparable: no accents, one form of alef, "ة" like "ه", and so on. */
        fun normalize(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFD)
                .replace(marks, "") // also splits أ إ آ ؤ ئ into the letter and a mark
                .lowercase(Locale.ROOT)
                .replace('ٱ', 'ا').replace('ة', 'ه').replace('ى', 'ي')
                .replace("ء", "").replace("ـ", "")
                .replace("ß", "ss").replace('ø', 'o').replace('ł', 'l')
                .replace('đ', 'd').replace('ı', 'i').replace("æ", "ae")
                .replace("œ", "oe").replace('ð', 'd').replace("þ", "th")
                .replace(separators, " ")
                .trim()
    }
}
