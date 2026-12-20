package io.github.nemynew.expressiveweather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class CzechLocalizationTest {

    @Test
    fun appLanguage_resolvesCzechCodeLocaleAndDisplayName() {
        assertEquals(AppLanguage.CZECH, AppLanguage.fromCode("cs"))
        assertEquals(AppLanguage.CZECH, AppLanguage.fromCode("cs-CZ"))
        assertEquals(AppLanguage.CZECH, AppLanguage.fromCode("CS"))
        assertEquals("Čeština", AppLanguage.CZECH.displayName)
        assertEquals(Locale.forLanguageTag("cs-CZ"), AppLanguage.CZECH.locale)
        assertEquals(11, AppLanguage.entries.size)
        assertEquals("Czech", AppLanguage.CZECH.getDisplayNameIn(AppLanguage.ENGLISH))
        assertEquals("Čeština", AppLanguage.CZECH.getDisplayNameIn(AppLanguage.CZECH))
        assertEquals("Japonština", AppLanguage.JAPANESE.getDisplayNameIn(AppLanguage.CZECH))
    }

    @Test
    fun czechStrings_coverMainUserFacingText() {
        val cs = AppLanguage.CZECH.strings
        val en = AppLanguage.ENGLISH.strings
        assertNotEquals(en.settingsTitle, cs.settingsTitle)
        assertNotEquals(en.hourlyForecast, cs.hourlyForecast)
        assertNotEquals(en.sevenDayForecast, cs.sevenDayForecast)
        assertNotEquals(en.retry, cs.retry)
        assertTrue(cs.loadingWeather.isNotBlank())
        assertTrue(cs.errorOccurred.isNotBlank())
        assertTrue(cs.settingsSubtitle.isNotBlank())
        assertTrue(cs.dataSourcesTitle.isNotBlank())
        assertTrue(cs.tabGeneral.isNotBlank())
    }

    @Test
    fun weatherConditionsDirectionsDaysAndTime_localizeToCzech() {
        WeatherCondition.entries.forEach { condition ->
            val label = condition.getLocalizedLabel(AppLanguage.CZECH)
            val tagline = condition.getLocalizedTagline(AppLanguage.CZECH)
            assertTrue("Condition $condition label", label.isNotBlank())
            assertTrue("Condition $condition tagline", tagline.isNotBlank())
            assertNotEquals(label, condition.getLocalizedLabel(AppLanguage.JAPANESE))
            assertNotEquals(tagline, condition.getLocalizedTagline(AppLanguage.JAPANESE))
        }

        val directions = listOf(
            "北" to "S",
            "北北東" to "SSV",
            "北東" to "SV",
            "東北東" to "VSV",
            "東" to "V",
            "東南東" to "VJV",
            "南東" to "JV",
            "南南東" to "JJV",
            "南" to "J",
            "南南西" to "JJZ",
            "南西" to "JZ",
            "西南西" to "ZJZ",
            "西" to "Z",
            "西北西" to "ZSZ",
            "北西" to "SZ",
            "北北西" to "SSZ"
        )
        for ((ja, cs) in directions) {
            assertEquals("Wind direction $ja", cs, getLocalizedWindDirection(ja, AppLanguage.CZECH))
        }

        val days = listOf(
            "Today" to "Dnes",
            "Tomorrow" to "Zítra",
            "Mon" to "Po",
            "Tue" to "Út",
            "Wed" to "St",
            "Thu" to "Čt",
            "Fri" to "Pá",
            "Sat" to "So",
            "Sun" to "Ne"
        )
        for ((en, cs) in days) {
            assertEquals(cs, getLocalizedDayLabel(en, AppLanguage.CZECH))
            assertEquals(cs, getLocalizedDayLabel(cs, AppLanguage.CZECH))
        }

        assertEquals("Nyní", getLocalizedTimeLabel("Now", AppLanguage.CZECH))
    }

    @Test
    fun stationStrings_areCzech() {
        val cs = StationStringsProvider.get(AppLanguage.CZECH)
        val en = StationStringsProvider.get(AppLanguage.ENGLISH)
        assertEquals("Moje stanice", cs.title)
        assertEquals("Stanice", cs.label)
        assertNotEquals(en.settingsSubtitle, cs.settingsSubtitle)
        assertNotEquals(en.errorNetwork, cs.errorNetwork)
        assertNotEquals(en.rainRate, cs.rainRate)
    }

    @Test
    fun czechResourceStrings_haveNoMissingKeys() {
        val base = File("src/main/res/values/strings.xml")
        val czech = File("src/main/res/values-cs/strings.xml")
        assertTrue("Base strings.xml not found at ${base.absolutePath}", base.isFile)
        assertTrue("Czech strings.xml not found at ${czech.absolutePath}", czech.isFile)

        val baseNames = stringNames(base)
        val czechNames = stringNames(czech)
        val missing = baseNames - czechNames
        assertTrue("Missing Czech strings: $missing", missing.isEmpty())
        assertFalse("Czech strings.xml is empty", czechNames.isEmpty())
    }

    private fun stringNames(file: File): Set<String> {
        val factory = DocumentBuilderFactory.newInstance()
        val document = factory.newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        return buildSet {
            for (index in 0 until nodes.length) {
                val element = nodes.item(index) as Element
                add(element.getAttribute("name"))
            }
        }
    }
}
