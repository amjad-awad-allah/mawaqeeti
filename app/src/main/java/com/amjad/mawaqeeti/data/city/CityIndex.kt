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
 */
class CityIndex(lines: Sequence<String>) {

    private class Entry(val city: City, val keys: List<String>)

    private val entries: List<Entry>

    init {
        val iterator = lines.iterator()
        val zones = if (iterator.hasNext()) iterator.next().split('\t') else emptyList()
        entries = iterator.asSequence().mapNotNull { parse(it, zones) }.toList()
    }

    private fun parse(line: String, zones: List<String>): Entry? {
        val parts = line.split('\t')
        if (parts.size < 7) return null
        val city = City(
            name = parts[0],
            nameAr = parts[1],
            countryCode = parts[2],
            latitude = parts[3].toDoubleOrNull() ?: return null,
            longitude = parts[4].toDoubleOrNull() ?: return null,
            timeZone = parts[5].toIntOrNull()?.let(zones::getOrNull).orEmpty()
        )
        return Entry(city, parts[6].split('|'))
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

        fun isStart(key: String) = key.startsWith(wanted) || key.removePrefix("ال").startsWith(withoutArticle)

        val first = ArrayList<City>()
        val otherSpellings = ArrayList<City>()
        val later = ArrayList<City>()
        for (entry in entries) {
            onEntry()
            if (entry.keys.any(::isStart)) {
                val city = entry.city
                if (wanted.length > 2 || isStart(normalize(city.name)) || isStart(normalize(city.nameAr))) {
                    first += city
                    if (first.size == limit) break
                } else if (otherSpellings.size < limit) {
                    otherSpellings += city
                }
            } else if (later.size < limit && entry.keys.any { it.contains(" $wanted") }) {
                later += entry.city
            }
        }
        return (first + otherSpellings + later).take(limit)
    }

    /** The biggest cities in [timeZone]. */
    fun inTimeZone(timeZone: String, limit: Int = 4): List<City> =
        entries.asSequence().map { it.city }.filter { it.timeZone == timeZone }.take(limit).toList()

    fun nearest(latitude: Double, longitude: Double): City? = nearest(latitude, longitude, 1).firstOrNull()

    /** The closest one first. */
    fun nearest(latitude: Double, longitude: Double, limit: Int): List<City> {
        val lonScale = cos(Math.toRadians(latitude))
        return entries.map { entry ->
            val dLat = entry.city.latitude - latitude
            // The short way around the date line
            val dLon = (((entry.city.longitude - longitude) % 360 + 540) % 360 - 180) * lonScale
            entry.city to dLat * dLat + dLon * dLon
        }.sortedBy { it.second }.take(limit).map { it.first }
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
