package io.github.nemynew.expressiveweather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/**
 * CRITICAL-1: 出典帰属（JMA / Open-Meteo / NOAA / ECMWF）・フォールバック上書き防止の単体テスト
 */
class ComplianceSourceAttributionTest {

    private val tokyo = City(
        id = "tokyo",
        name = "東京",
        nameEn = "Tokyo",
        country = "日本",
        latitude = 35.6895,
        longitude = 139.6917
    )

    private val newYork = City(
        id = "nyc",
        name = "ニューヨーク",
        nameEn = "New York",
        country = "United States",
        latitude = 40.7128,
        longitude = -74.0060
    )

    private val paris = City(
        id = "paris",
        name = "パリ",
        nameEn = "Paris",
        country = "France",
        latitude = 48.8566,
        longitude = 2.3522
    )

    private fun baseWeather(
        city: City,
        dataSourceName: String,
        nowcast: PrecipitationNowcast? = null
    ): WeatherData = WeatherData(
        city = city,
        currentTempC = 18,
        feelsLikeC = 17,
        minTempC = 12,
        maxTempC = 22,
        condition = WeatherCondition.CLOUDY,
        conditionSummary = "曇り",
        humidity = 60,
        uvIndex = 3,
        uvLabel = "普通",
        windSpeedKmH = 10.0,
        windDirection = "東",
        windDegree = 90f,
        pressureHpa = 1013,
        visibilityKm = 15.0,
        airQuality = AirQuality(25, "良好", 5.0, 10.0, "", isAvailable = false),
        sunSchedule = SunSchedule("06:00", "18:00", 0.5f, "12時間0分"),
        hourlyForecast = emptyList(),
        dailyForecast = emptyList(),
        lastUpdatedTime = "12:00",
        dataSourceName = dataSourceName,
        precipitationNowcast = nowcast
    )

    @Test
    fun enrichWeatherData_preservesOpenMeteoFallbackInJapanWithoutJmaSpoofing() {
        val repo = WeatherRepository()
        val openMeteoFallbackWeather = baseWeather(
            city = tokyo,
            dataSourceName = "気象データ提供元: Open-Meteo ＆ RainViewer"
        )

        val enriched = repo.enrichWeatherData(openMeteoFallbackWeather, 1_700_000_000_000L, tokyo)
        assertEquals("気象データ提供元: Open-Meteo ＆ RainViewer", enriched.dataSourceName)
        assertFalse("Open-Meteo fallback in Japan must never be stamped as JMA", enriched.dataSourceName.contains("気象庁"))
    }

    @Test
    fun enrichWeatherData_preservesCombinedJmaAndOpenMeteoSourceAndFillsBlankDefaults() {
        val repo = WeatherRepository()

        val combined = repo.enrichWeatherData(
            baseWeather(tokyo, "気象データ提供元: 気象庁 (JMA) ＆ Open-Meteo"),
            1_700_000_000_000L,
            tokyo
        )
        assertEquals("気象データ提供元: 気象庁 (JMA) ＆ Open-Meteo", combined.dataSourceName)

        val blankJapan = repo.enrichWeatherData(baseWeather(tokyo, ""), 1_700_000_000_000L, tokyo)
        assertEquals("気象データ提供元: 気象庁 (JMA)", blankJapan.dataSourceName)

        val blankUs = repo.enrichWeatherData(baseWeather(newYork, ""), 1_700_000_000_000L, newYork)
        assertTrue(blankUs.dataSourceName.contains("Open-Meteo"))
        assertTrue(blankUs.dataSourceName.contains("NOAA/NWS"))

        val blankEurope = repo.enrichWeatherData(baseWeather(paris, ""), 1_700_000_000_000L, paris)
        assertTrue(blankEurope.dataSourceName.contains("Open-Meteo"))
        assertTrue(blankEurope.dataSourceName.contains("MeteoAlarm"))
    }

    @Test
    fun enrichWeatherData_doesNotOverwriteEstimatedOrOpenMeteoFallbackNowcastWithJma() {
        val repo = WeatherRepository()

        // 1. 推定フォールバックナウキャストは Japan 都市でも JMA に上書きしない
        val estimatedNowcast = PrecipitationNowcast(
            status = RainStatus.RAINING,
            headline = "雨が続く見込み",
            subText = "時間別予報からの目安表示",
            isJapan = false,
            dataSourceName = "天気予報データ (参考推定)",
            isEstimatedFallback = true,
            hasEstimatedPrecipValues = true
        )
        val enrichedEstimated = repo.enrichWeatherData(
            baseWeather(tokyo, "気象データ提供元: 気象庁 (JMA)", estimatedNowcast),
            1_700_000_000_000L,
            tokyo
        )
        assertFalse(enrichedEstimated.precipitationNowcast!!.isJapan)
        assertEquals("天気予報データ (参考推定)", enrichedEstimated.precipitationNowcast!!.dataSourceName)

        // 2. 日本で Open-Meteo フォールバック由来のナウキャストも JMA に上書きしない
        val openMeteoNowcast = PrecipitationNowcast(
            status = RainStatus.RAIN_APPROACHING,
            headline = "まもなく雨",
            subText = "Open-Meteo 15分データ",
            isJapan = false,
            dataSourceName = "Open-Meteo",
            isEstimatedFallback = false
        )
        val enrichedOpenMeteo = repo.enrichWeatherData(
            baseWeather(tokyo, "気象データ提供元: Open-Meteo ＆ RainViewer", openMeteoNowcast),
            1_700_000_000_000L,
            tokyo
        )
        assertFalse(enrichedOpenMeteo.precipitationNowcast!!.isJapan)
        assertEquals("Open-Meteo", enrichedOpenMeteo.precipitationNowcast!!.dataSourceName)

        // 3. JMA 実測/ナウキャスト由来 (isEstimatedFallback=false) のみ JMA を補完
        val jmaNowcast = PrecipitationNowcast(
            status = RainStatus.RAINING,
            headline = "雨が降っています",
            subText = "17:00頃に止む見込み",
            isJapan = false,
            dataSourceName = null,
            isEstimatedFallback = false
        )
        val enrichedJma = repo.enrichWeatherData(
            baseWeather(tokyo, "気象データ提供元: 気象庁 (JMA)", jmaNowcast),
            1_700_000_000_000L,
            tokyo
        )
        assertTrue(enrichedJma.precipitationNowcast!!.isJapan)
        assertEquals("気象庁 (JMA)", enrichedJma.precipitationNowcast!!.dataSourceName)

        // 4. レガシーキャッシュ: sourceIndicatesOpenMeteoOnly=true かつ nowcast が誤って isJapan=true / "気象庁 (JMA)" を持つ場合もサニタイズする
        val legacySpoofedLive = PrecipitationNowcast(
            status = RainStatus.RAINING,
            headline = "雨が降っています",
            subText = "まもなく止む見込み",
            isJapan = true,
            dataSourceName = "気象庁 (JMA)",
            isEstimatedFallback = false
        )
        val sanitizedLive = repo.enrichWeatherData(
            baseWeather(tokyo, "気象データ提供元: Open-Meteo ＆ RainViewer", legacySpoofedLive),
            1_700_000_000_000L,
            tokyo
        )
        assertFalse(sanitizedLive.precipitationNowcast!!.isJapan)
        assertEquals("Open-Meteo", sanitizedLive.precipitationNowcast!!.dataSourceName)

        val legacySpoofedEstimated = legacySpoofedLive.copy(isEstimatedFallback = true)
        val sanitizedEstimated = repo.enrichWeatherData(
            baseWeather(tokyo, "気象データ提供元: Open-Meteo ＆ RainViewer", legacySpoofedEstimated),
            1_700_000_000_000L,
            tokyo
        )
        assertFalse(sanitizedEstimated.precipitationNowcast!!.isJapan)
        assertEquals("天気予報データ (参考推定)", sanitizedEstimated.precipitationNowcast!!.dataSourceName)
    }

    @Test
    fun analyzeOpenMeteoNowcast_forJapanCity_neverProducesJmaAttribution() {
        val repo = WeatherRepository()
        val jst = TimeZone.getTimeZone("Asia/Tokyo")

        val nowcast = repo.analyzeOpenMeteoNowcast(
            city = tokyo,
            precipMm = 1.8,
            condition = WeatherCondition.RAIN,
            minutelyTimes = null,
            minutelyPrecips = null,
            minutelyCodes = null,
            hourlyForecast = emptyList(),
            conditionName = "雨",
            timeZone = jst
        )

        assertFalse("Open-Meteo fallback in Japan must never set isJapan=true", nowcast.isJapan)
        assertFalse(
            "Open-Meteo fallback in Japan must never attribute JMA: ${nowcast.dataSourceName}",
            nowcast.dataSourceName?.contains("気象庁") == true || nowcast.dataSourceName?.contains("JMA") == true
        )
        assertTrue(
            "Expected Open-Meteo or forecast-estimated attribution, got ${nowcast.dataSourceName}",
            nowcast.dataSourceName == "Open-Meteo" || nowcast.dataSourceName == "天気予報データ (参考推定)"
        )

        val minutelyNowcast = repo.analyzeOpenMeteoNowcast(
            city = tokyo,
            precipMm = 0.0,
            condition = WeatherCondition.CLOUDY,
            minutelyTimes = listOf("2026-11-19T16:00", "2026-11-19T16:15", "2026-11-19T16:30"),
            minutelyPrecips = listOf(0.0, 2.2, 3.0),
            minutelyCodes = listOf(3, 61, 61),
            hourlyForecast = emptyList(),
            conditionName = "くもり",
            timeZone = jst
        )
        assertFalse("Open-Meteo minutely_15 in Japan must never set isJapan=true", minutelyNowcast.isJapan)
        assertEquals("Open-Meteo", minutelyNowcast.dataSourceName)
    }

    @Test
    fun localizeDataSourceNames_normalizesCombinedJmaOpenMeteoAndEcmwfAcrossAll11Languages() {
        assertEquals(11, AppLanguage.entries.size)
        AppLanguage.entries.forEach { lang ->
            val jmaAndOpenMeteo = AiWeatherContextBuilder.localizeDataSourceNames(
                "気象データ提供元: 気象庁 (JMA) ＆ Open-Meteo（補完）",
                lang
            )
            assertEquals("Expected 2 providers for $lang: $jmaAndOpenMeteo", 2, jmaAndOpenMeteo.size)
            assertTrue("Expected JMA token for $lang", jmaAndOpenMeteo[0].contains("JMA"))
            assertEquals("Open-Meteo", jmaAndOpenMeteo[1])

            val ecmwfOpenMeteo = AiWeatherContextBuilder.localizeDataSourceNames(
                "気象データ提供元: Open-Meteo (ECMWF等) ＆ MeteoAlarm ＆ RainViewer",
                lang
            )
            assertTrue("Expected Open-Meteo for $lang", ecmwfOpenMeteo.contains("Open-Meteo"))
            assertTrue("Expected ECMWF for $lang", ecmwfOpenMeteo.contains("ECMWF"))
            assertTrue("Expected MeteoAlarm for $lang", ecmwfOpenMeteo.contains("MeteoAlarm"))

            val dedupPrefix = AiWeatherContextBuilder.localizeDataSourceNames(
                "気象データ提供元: 出典: 気象庁 (JMA)",
                lang
            )
            assertEquals(1, dedupPrefix.size)
            assertFalse(dedupPrefix[0].contains("気象データ提供元"))
            assertFalse(dedupPrefix[0].contains("出典"))
        }
    }
}
