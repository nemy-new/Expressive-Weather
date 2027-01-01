package io.github.nemynew.expressiveweather.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TemperatureComparisonTest {

    private fun sampleWeather(
        currentTempC: Int = 18,
        maxTempC: Int = 21,
        minTempC: Int = 11,
        yesterday: YesterdayWeatherSummary? = YesterdayWeatherSummary(
            condition = WeatherCondition.FEW_CLOUDS,
            maxTempC = 18,
            minTempC = 12,
            sameHourTempC = 16
        ),
        daily: List<DailyForecast> = listOf(
            DailyForecast("今日", "12/8", WeatherCondition.FEW_CLOUDS, minTempC, maxTempC, 20),
            DailyForecast("明日", "12/9", WeatherCondition.RAIN, 8, 13, 80),
            DailyForecast("水", "12/10", WeatherCondition.CLEAR, 5, 13, 10)
        )
    ): WeatherData {
        return WeatherData(
            city = City(id = "tokyo", name = "東京", nameEn = "Tokyo", country = "日本", latitude = 35.68, longitude = 139.69),
            currentTempC = currentTempC,
            feelsLikeC = currentTempC - 1,
            minTempC = minTempC,
            maxTempC = maxTempC,
            condition = WeatherCondition.FEW_CLOUDS,
            conditionSummary = "晴れ時々曇り",
            humidity = 55,
            uvIndex = 3,
            uvLabel = "中程度",
            windSpeedKmH = 10.0,
            windDirection = "北",
            windDegree = 0f,
            pressureHpa = 1015,
            visibilityKm = 10.0,
            airQuality = AirQuality(aqi = 25, levelLabel = "優良", pm25 = 5.0, pm10 = 10.0, advice = "良好"),
            sunSchedule = SunSchedule("06:30", "16:30", 0.5f, "10時間"),
            hourlyForecast = emptyList(),
            dailyForecast = daily,
            lastUpdatedTime = "17:00",
            yesterdayWeather = yesterday
        )
    }

    @Test
    fun convertDelta_celsiusAndFahrenheit_noOffsetBug() {
        assertEquals(3, TemperatureUnit.CELSIUS.convertDelta(21, 18))
        assertEquals(-4, TemperatureUnit.CELSIUS.convertDelta(-2, 2))
        assertEquals(0, TemperatureUnit.CELSIUS.convertDelta(15, 15))

        // 21°C = 70°F, 18°C = 64°F -> +6°F (must NOT add +32)
        assertEquals(
            TemperatureUnit.FAHRENHEIT.convert(21) - TemperatureUnit.FAHRENHEIT.convert(18),
            TemperatureUnit.FAHRENHEIT.convertDelta(21, 18)
        )
        assertEquals(6, TemperatureUnit.FAHRENHEIT.convertDelta(21, 18))
        assertEquals(0, TemperatureUnit.FAHRENHEIT.convertDelta(0, 0))
    }

    @Test
    fun formatSignedTempDelta_formatsSignCleanly() {
        assertEquals("+4°", formatSignedTempDelta(4))
        assertEquals("-3°", formatSignedTempDelta(-3))
        assertEquals("±0°", formatSignedTempDelta(0))
    }

    @Test
    fun yesterdayComparison_computesMaxMinAndSameHourDeltas() {
        val weather = sampleWeather()
        val cmpC = weather.yesterdayComparison(TemperatureUnit.CELSIUS)
        assertNotNull(cmpC)
        cmpC!!
        assertTrue(cmpC.isComparedToYesterday)
        assertEquals(3, cmpC.maxDelta)
        assertEquals(-1, cmpC.minDelta)
        assertEquals(2, cmpC.sameHourDelta)
        assertEquals(18, cmpC.baselineMax)
        assertEquals(12, cmpC.baselineMin)
        assertEquals(16, cmpC.baselineSameHour)
        assertEquals("+3°", cmpC.maxDeltaFormatted)
        assertEquals("-1°", cmpC.minDeltaFormatted)
        assertEquals("+2°", cmpC.sameHourDeltaFormatted)
    }

    @Test
    fun yesterdayComparison_nullWhenYesterdayMissing() {
        val weather = sampleWeather(yesterday = null)
        assertNull(weather.yesterdayComparison(TemperatureUnit.CELSIUS))
        assertNull(weather.dayComparison(0, TemperatureUnit.CELSIUS))
    }

    @Test
    fun dayComparison_forFutureDaysComparesAgainstPreviousForecastDay() {
        val weather = sampleWeather()
        val tomorrowCmp = weather.dayComparison(1, TemperatureUnit.CELSIUS)
        assertNotNull(tomorrowCmp)
        tomorrowCmp!!
        assertFalse(tomorrowCmp.isComparedToYesterday)
        assertEquals(-8, tomorrowCmp.maxDelta) // 13 - 21
        assertEquals(-3, tomorrowCmp.minDelta) // 8 - 11
        assertEquals(21, tomorrowCmp.baselineMax)
        assertEquals(11, tomorrowCmp.baselineMin)
        assertNull(tomorrowCmp.sameHourDelta)

        val day2Cmp = weather.dayComparison(2, TemperatureUnit.CELSIUS)
        assertNotNull(day2Cmp)
        assertEquals(0, day2Cmp!!.maxDelta) // 13 - 13
        assertEquals("±0°", day2Cmp.maxDeltaFormatted)
        assertEquals(-3, day2Cmp.minDelta) // 5 - 8
    }

    @Test
    fun yesterdaySummary_legacyJsonWithoutSameHourTempDeserializesCleanly() {
        val legacyJson = """
            {"condition":"CLEAR","maxTempC":22,"minTempC":13,"precipitationSumMm":0.0,"windSpeedMaxKmH":12.5}
        """.trimIndent()
        val json = Json { ignoreUnknownKeys = true }
        val decoded = json.decodeFromString<YesterdayWeatherSummary>(legacyJson)
        assertEquals(22, decoded.maxTempC)
        assertEquals(13, decoded.minTempC)
        assertNull(decoded.sameHourTempC)
    }

    @Test
    fun localizedLabels_all11LanguagesNonBlank() {
        AppLanguage.entries.forEach { lang ->
            assertTrue("vsYesterday blank for $lang", TemperatureComparisonLabels.vsYesterday(lang).isNotBlank())
            assertTrue("vsPreviousDay blank for $lang", TemperatureComparisonLabels.vsPreviousDay(lang).isNotBlank())
            assertTrue("sameHour blank for $lang", TemperatureComparisonLabels.sameHour(lang).isNotBlank())
            assertTrue("highShort blank for $lang", TemperatureComparisonLabels.highShort(lang).isNotBlank())
            assertTrue("lowShort blank for $lang", TemperatureComparisonLabels.lowShort(lang).isNotBlank())
            assertTrue("yesterday short blank for $lang", TemperatureComparisonLabels.baselineDayShort(true, lang).isNotBlank())
            assertTrue("prev short blank for $lang", TemperatureComparisonLabels.baselineDayShort(false, lang).isNotBlank())
        }
    }
}
