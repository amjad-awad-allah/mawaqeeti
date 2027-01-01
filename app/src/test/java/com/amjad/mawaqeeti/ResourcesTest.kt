package com.amjad.mawaqeeti

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Finds texts, pictures, sounds and libraries that nothing uses any more, and missing translations. */
class ResourcesTest {

    private val main = File("src/main")
    private val sources = main.walk().filter { it.extension == "kt" || it.extension == "xml" }
        .associate { it.relativeTo(main).path to it.readText() }

    /** Name and text of every string, plural and array in one language. */
    private fun texts(folder: String): Map<String, String> =
        File(main, "res/$folder").listFiles()!!.flatMap { file ->
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement.childNodes
            (0 until nodes.length).map(nodes::item).filterIsInstance<Element>()
                .filter { it.tagName in setOf("string", "plurals", "string-array") }
                .map { it.getAttribute("name") to it.textContent }
        }.toMap()

    private fun isUsed(type: String, name: String) = sources.values.any {
        Regex("(R\\.$type\\.|@$type/)$name\\b").containsMatchIn(it)
    }

    @Test
    fun everyTextIsUsed() {
        val names = texts("values").keys
        assertTrue(names.size > 100)
        val unused = names.filterNot { name -> listOf("string", "plurals", "array").any { isUsed(it, name) } }
        assertEquals(emptyList<String>(), unused)
    }

    @Test
    fun everyTextIsTranslatedWithTheSameBlanks() {
        val blanks = Regex("%\\d+\\\$[sd]")
        fun Map<String, String>.shape() = mapValues { (_, text) -> blanks.findAll(text).map { it.value }.toSortedSet().toList() }
        val same = setOf("app_name") // not translated on purpose
        val english = texts("values") - same
        val arabic = texts("values-ar") - same
        assertEquals(english.keys, arabic.keys)
        assertEquals(english.shape(), arabic.shape())
    }

    /** Phones have a few texts of their own, in place of those that speak of a TV or a remote. */
    @Test
    fun everyTextForPhonesReplacesOneForTvs() {
        val blanks = Regex("%\\d+\\$[sd]")
        fun blanksOf(text: String?) = blanks.findAll(text.orEmpty()).map { it.value }.toSortedSet()
        val english = texts("values-finger")
        val arabic = texts("values-ar-finger")
        assertTrue(english.size > 5)
        assertEquals(english.keys, arabic.keys)
        english.forEach { (name, text) -> assertEquals(name, blanksOf(texts("values")[name]), blanksOf(text)) }
        arabic.forEach { (name, text) -> assertEquals(name, blanksOf(texts("values-ar")[name]), blanksOf(text)) }
        // Base texts that these replace must exist, or a TV would have none
        assertEquals(emptySet<String>(), english.keys - texts("values").keys)
        val aboutTvs = (english + arabic).filterValues { "remote" in it || "This TV" in it || "التلفاز" in it.replace("أذان التلفاز", "") }
        assertEquals(emptyMap<String, String>(), aboutTvs)
    }

    @Test
    fun everyPictureAndSoundIsUsed() {
        val files = File(main, "res").listFiles()!!.filterNot { it.name.startsWith("values") }
            .flatMap { folder -> folder.listFiles()!!.map { folder.name.substringBefore('-') to it.nameWithoutExtension } }
            .distinct()
        assertTrue(files.size > 5)
        // The fallback notification sound is named in a web-like address
        val unused = files.filterNot { (type, name) ->
            isUsed(type, name) || sources.values.any { "/$type/$name\"" in it }
        }
        assertEquals(emptyList<Pair<String, String>>(), unused)
    }

    @Test
    fun everyLibraryInTheListIsUsed() {
        val scripts = File("build.gradle.kts").readText() + File("../build.gradle.kts").readText()
        val names = Regex("^([\\w-]+) = \\{", RegexOption.MULTILINE)
            .findAll(File("../gradle/libs.versions.toml").readText()).map { it.groupValues[1].replace('-', '.') }.toList()
        assertTrue(names.size > 10)
        assertEquals(emptyList<String>(), names.filterNot { Regex("libs\\.(plugins\\.)?${Regex.escape(it)}\\)").containsMatchIn(scripts) })
    }
}
