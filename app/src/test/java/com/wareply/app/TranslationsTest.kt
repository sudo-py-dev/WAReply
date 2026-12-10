// Fails the build when a translation is missing, extra, empty, or has different placeholders.
package com.wareply.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class TranslationsTest {
    private val res = File("src/main/res")
    private val placeholder = Regex("%(\\d+\\$)?[sd]")

    private fun catalog(folder: String): Pair<Map<String, String>, Map<String, List<String>>> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val document = factory.newDocumentBuilder().parse(File(res, "$folder/strings.xml"))
        val strings = document.getElementsByTagName("string").let { nodes ->
            (0 until nodes.length).map { nodes.item(it) as Element }.associate { it.getAttribute("name") to it.textContent }
        }
        val plurals = document.getElementsByTagName("plurals").let { nodes ->
            (0 until nodes.length).map { nodes.item(it) as Element }.associate { element ->
                val items = element.getElementsByTagName("item")
                element.getAttribute("name") to (0 until items.length).map { items.item(it).textContent }
            }
        }
        return strings to plurals
    }

    @Test fun everyLanguageMatchesEnglish() {
        val (english, englishPlurals) = catalog("values")
        val languages = res.listFiles().orEmpty().filter { it.name.startsWith("values-") && File(it, "strings.xml").exists() }
        assertTrue("No translations found", languages.isNotEmpty())
        for (folder in languages) {
            val (strings, plurals) = catalog(folder.name)
            assertEquals("${folder.name}: string keys", english.keys, strings.keys)
            assertEquals("${folder.name}: plural keys", englishPlurals.keys, plurals.keys)
            for ((key, value) in strings) {
                assertTrue("${folder.name}/$key is empty", value.isNotBlank())
                assertEquals(
                    "${folder.name}/$key placeholders",
                    placeholder.findAll(english.getValue(key)).map { it.value }.sorted().toList(),
                    placeholder.findAll(value).map { it.value }.sorted().toList(),
                )
            }
            for ((key, items) in plurals) {
                assertTrue("${folder.name}/$key has an empty item", items.isNotEmpty() && items.all { it.isNotBlank() })
            }
            assertTrue("${folder.name}: no em dashes in UI text", strings.values.none { '—' in it })
        }
    }

    /** Text written for the list-redesign screens must really be Hebrew and Arabic, not the English left in place. */
    @Test fun newHomeStringsAreWrittenInTheRightScript() {
        val prefixes = listOf(
            "trigger_chip_", "badge_", "home_status_", "today_", "opted_out_", "doodle_setting",
            "log_why", "rule_switch_turn_",
        )
        val scripts = mapOf("values-iw" to Regex("[\\u0590-\\u05FF]"), "values-ar" to Regex("[\\u0600-\\u06FF]"))
        for ((folder, script) in scripts) {
            val (strings, _) = catalog(folder)
            val checked = strings.filterKeys { key -> prefixes.any { key.startsWith(it) } }
            assertTrue("$folder: no new strings found", checked.isNotEmpty())
            for ((key, value) in checked) assertTrue("$folder/$key is not in its own script", script.containsMatchIn(value))
        }
    }

    /** The build keeps only the locales in localeFilters, so a language missing there would vanish from the APK. */
    @Test fun buildKeepsEveryOfferedLanguage() {
        val offered = Regex("<locale android:name=\"([^\"]+)\"").findAll(File(res, "xml/app_locales.xml").readText())
            .map { it.groupValues[1] }.toSet()
        val translated = res.listFiles().orEmpty().filter { File(it, "strings.xml").exists() }
            .map { it.name.removePrefix("values").removePrefix("-").ifEmpty { "en" } }.toSet()
        val filters = Regex("localeFilters \\+= listOf\\(([^)]*)\\)").find(File("build.gradle.kts").readText())
            ?.groupValues?.get(1)?.split(",")?.map { it.trim().trim('"') }?.toSet()
        assertEquals("app_locales.xml and the strings folders", translated, offered)
        assertEquals("localeFilters in build.gradle.kts", offered, filters)
    }
}
