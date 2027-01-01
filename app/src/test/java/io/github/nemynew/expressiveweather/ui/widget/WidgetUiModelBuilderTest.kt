package io.github.nemynew.expressiveweather.ui.widget

import io.github.nemynew.expressiveweather.data.AirQuality
import io.github.nemynew.expressiveweather.data.AlertLevel
import io.github.nemynew.expressiveweather.data.AlertSeverity
import io.github.nemynew.expressiveweather.data.AlertSource
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.DailyForecast
import io.github.nemynew.expressiveweather.data.GlobalAlertItem
import io.github.nemynew.expressiveweather.data.HourlyForecast
import io.github.nemynew.expressiveweather.data.MinutelyRainPoint
import io.github.nemynew.expressiveweather.data.MunicipalityAlertInfo
import io.github.nemynew.expressiveweather.data.MunicipalityWarningItem
import io.github.nemynew.expressiveweather.data.PrecipitationNowcast
import io.github.nemynew.expressiveweather.data.RadarDataSource
import io.github.nemynew.expressiveweather.data.RainStatus
import io.github.nemynew.expressiveweather.data.SunSchedule
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherCondition
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WearWeatherSyncPublisher
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.ui.components.WeatherWarningType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetUiModelBuilderTest {

    private val tokyo = City("tokyo", "東京", "Tokyo", "日本", 35.6895, 139.6917)
    private val osaka = City("osaka", "大阪", "Osaka", "日本", 34.6937, 135.5023)

    private fun sampleWeather(
        city: City = tokyo,
        alertInfo: MunicipalityAlertInfo? = null,
        globalAlerts: List<GlobalAlertItem> = emptyList(),
        nowcast: PrecipitationNowcast? = null
    ): WeatherData {
        return WeatherData(
            city = city,
            currentTempC = 20,
            feelsLikeC = 19,
            minTempC = 14,
            maxTempC = 25,
            condition = WeatherCondition.FEW_CLOUDS,
            conditionSummary = "晴れ時々曇り",
            humidity = 55,
            uvIndex = 4,
            uvLabel = "中",
            windSpeedKmH = 10.8,
            windDirection = "南東",
            windDegree = 135f,
            pressureHpa = 1015,
            visibilityKm = 12.0,
            airQuality = AirQuality(22, "良い", 5.0, 10.0, "快適"),
            sunSchedule = SunSchedule("06:10", "17:00", 0.5f, "10h 50m"),
            hourlyForecast = listOf(
                HourlyForecast("現在", 13, 20, WeatherCondition.FEW_CLOUDS, 10, 55, 10.8, isDay = true),
                HourlyForecast("14:00", 14, 22, WeatherCondition.CLEAR, 0, 50, 9.0, isDay = true),
                HourlyForecast("15:00", 15, 21, WeatherCondition.RAIN, 60, 68, 12.0, isDay = true)
            ),
            dailyForecast = listOf(
                DailyForecast("今日", "11/21", WeatherCondition.FEW_CLOUDS, 14, 25, 20),
                DailyForecast("明日", "11/22", WeatherCondition.RAIN, 12, 18, 80)
            ),
            lastUpdatedTime = "13:30",
            isDay = true,
            alertInfo = alertInfo,
            globalAlerts = globalAlerts,
            precipitationNowcast = nowcast
        )
    }

    @Test
    fun sizeTier_mapsResponsiveBreakpointsCorrectly() {
        // 通常の 2x2 コンパクトウィジェットはサイズが広がっても時間別予報レイアウトに昇格しない
        assertEquals(WidgetSizeTier.COMPACT_WIDE, WidgetSizeTier.fromSizeDp(140f, 60f, WidgetSizeTier.COMPACT))
        assertEquals(WidgetSizeTier.COMPACT_WIDE, WidgetSizeTier.fromSizeDp(467f, 89f, WidgetSizeTier.COMPACT))
        assertEquals(WidgetSizeTier.COMPACT, WidgetSizeTier.fromSizeDp(140f, 130f, WidgetSizeTier.COMPACT))
        assertEquals(WidgetSizeTier.COMPACT, WidgetSizeTier.fromSizeDp(280f, 130f, WidgetSizeTier.COMPACT))
        assertEquals(WidgetSizeTier.COMPACT, WidgetSizeTier.fromSizeDp(390f, 260f, WidgetSizeTier.COMPACT))

        // 中ウィジェット（天気&時間別予報）は大ウィジェット（日別予報あり）へ昇格せず、縦長時に2段10時間の MEDIUM_TALL になる
        assertEquals(WidgetSizeTier.WIDE_HOURLY, WidgetSizeTier.fromSizeDp(630f, 105f, WidgetSizeTier.MEDIUM))
        assertEquals(WidgetSizeTier.WIDE_HOURLY, WidgetSizeTier.fromSizeDp(520f, 128f, WidgetSizeTier.MEDIUM))
        assertEquals(WidgetSizeTier.COMPACT, WidgetSizeTier.fromSizeDp(140f, 130f, WidgetSizeTier.MEDIUM))
        assertEquals(WidgetSizeTier.MEDIUM, WidgetSizeTier.fromSizeDp(280f, 130f, WidgetSizeTier.MEDIUM))
        assertEquals(WidgetSizeTier.MEDIUM, WidgetSizeTier.fromSizeDp(280f, 190f, WidgetSizeTier.MEDIUM))
        assertEquals(WidgetSizeTier.MEDIUM_TALL, WidgetSizeTier.fromSizeDp(280f, 240f, WidgetSizeTier.MEDIUM))
        assertEquals(WidgetSizeTier.MEDIUM_TALL, WidgetSizeTier.fromSizeDp(320f, 320f, WidgetSizeTier.MEDIUM))

        // 大ウィジェットはサイズに関わらず常に大ダッシュボード（時間別＋日別）として描画する
        assertEquals(WidgetSizeTier.LARGE, WidgetSizeTier.fromSizeDp(280f, 320f, WidgetSizeTier.LARGE))
        assertEquals(WidgetSizeTier.LARGE, WidgetSizeTier.fromSizeDp(280f, 180f, WidgetSizeTier.LARGE))
        assertEquals(WidgetSizeTier.LARGE, WidgetSizeTier.fromSizeDp(0f, 0f, WidgetSizeTier.LARGE))

        // 週間予報ウィジェット (#20) はサイズに関わらず常に週間予報専用レイアウトとして描画する
        assertEquals(WidgetSizeTier.WEEKLY, WidgetSizeTier.fromSizeDp(280f, 220f, WidgetSizeTier.WEEKLY))
        assertEquals(WidgetSizeTier.WEEKLY, WidgetSizeTier.fromSizeDp(180f, 150f, WidgetSizeTier.WEEKLY))
        assertEquals(WidgetSizeTier.WEEKLY, WidgetSizeTier.fromSizeDp(420f, 360f, WidgetSizeTier.WEEKLY))
        assertEquals(WidgetSizeTier.WEEKLY, WidgetSizeTier.fromSizeDp(0f, 0f, WidgetSizeTier.WEEKLY))
    }

    @Test
    fun resolveTargetCity_usesPinnedCityWhenConfigured() {
        val currentCfg = WidgetConfig(appWidgetId = 1, useCurrentLocation = true, pinnedCity = osaka)
        val pinnedCfg = WidgetConfig(appWidgetId = 2, useCurrentLocation = false, pinnedCity = osaka)

        assertEquals(tokyo, WidgetUiModelBuilder.resolveTargetCity(currentCfg, tokyo, tokyo))
        assertEquals(osaka, WidgetUiModelBuilder.resolveTargetCity(pinnedCfg, tokyo, tokyo))
    }

    @Test
    fun build_nullWeather_producesLocalizedPlaceholder() {
        val cfg = WidgetConfig(appWidgetId = 10, useCurrentLocation = false, pinnedCity = osaka)
        val modelJa = WidgetUiModelBuilder.build(
            config = cfg,
            weather = null,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo,
            isRefreshing = false
        )
        assertFalse(modelJa.hasData)
        assertEquals("大阪", modelJa.cityName)
        assertEquals("--°", modelJa.currentTempText)
        assertEquals("タップして天気を取得", modelJa.conditionLabel)

        val modelEn = WidgetUiModelBuilder.build(
            config = cfg,
            weather = null,
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
            windSpeedUnit = WindSpeedUnit.MPH,
            fallbackCity = tokyo,
            isRefreshing = true
        )
        assertEquals("Osaka", modelEn.cityName)
        assertEquals("Updating…", modelEn.conditionLabel)
    }

    @Test
    fun build_convertsTemperatureUnitsAndLocalizesForecasts() {
        val cfg = WidgetConfig(appWidgetId = 11, useCurrentLocation = true)
        val weather = sampleWeather()

        val sampleCal = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.NOVEMBER, 21, 13, 30) }
        val modelF = WidgetUiModelBuilder.build(
            config = cfg,
            weather = weather,
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
            windSpeedUnit = WindSpeedUnit.KMH,
            fallbackCity = tokyo,
            nowMillis = sampleCal.timeInMillis
        )

        assertTrue(modelF.hasData)
        assertEquals("Tokyo", modelF.cityName)
        assertEquals("68°F", modelF.currentTempText) // 20C = 68F
        assertEquals("↑77° ↓57°", modelF.highLowText)
        assertEquals(3, modelF.hourlyItems.size)
        assertEquals("Now", modelF.hourlyItems[0].timeLabel)
        assertEquals("14:00", modelF.hourlyItems[1].timeLabel)
        assertEquals("60%", modelF.hourlyItems[2].precipProbText)
        assertEquals(2, modelF.dailyItems.size)
        assertEquals("Sat", modelF.dailyItems[0].dayLabel)
        assertEquals("Sun", modelF.dailyItems[1].dayLabel)
    }

    @Test
    fun build_populatesAlertBannerWhenWarningsAreActiveAndNullOtherwise() {
        val cfg = WidgetConfig(appWidgetId = 12, showAlertsAndNowcast = true)

        // 1. 警報・注意報がない平常時はバナーなし
        val calmModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = sampleWeather(),
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        assertNull(calmModel.alertBanner)

        // 2. 気象庁 警報＋注意報が複数発表中 → 警報を優先し件数サフィックス付きで表示 (#25)
        val jmaAlert = MunicipalityAlertInfo(
            municipalityName = "千代田区",
            alertLevel = AlertLevel.LEVEL_3,
            activeWarnings = listOf(
                MunicipalityWarningItem("10", "雷注意報", "発表", isWarning = false),
                MunicipalityWarningItem("03", "大雨警報", "発表", isWarning = true)
            )
        )
        val jmaModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = sampleWeather(alertInfo = jmaAlert),
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        val jmaBanner = jmaModel.alertBanner
        assertNotNull(jmaBanner)
        assertEquals("大雨警報 ほか1件", jmaBanner?.headline)
        assertTrue(jmaBanner?.isDisasterAlert == true)
        assertEquals(0xFFD32F2F.toInt(), jmaBanner?.badgeColorArgb)

        // 3. 注意報のみ (レベル2) → 濃橙バナー・isDisasterAlert=false
        val advisoryInfo = MunicipalityAlertInfo(
            municipalityName = "千代田区",
            alertLevel = AlertLevel.LEVEL_2,
            activeWarnings = listOf(
                MunicipalityWarningItem("10", "雷注意報", "発表", isWarning = false)
            )
        )
        val advisoryModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = sampleWeather(alertInfo = advisoryInfo),
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        assertEquals("雷注意報", advisoryModel.alertBanner?.headline)
        assertFalse(advisoryModel.alertBanner?.isDisasterAlert == true)
        assertEquals(0xFFE65100.toInt(), advisoryModel.alertBanner?.badgeColorArgb)

        // 4. 海外アラート (NWS) のフォールバック表示
        val globalModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = sampleWeather(
                globalAlerts = listOf(
                    GlobalAlertItem(
                        id = "nws1",
                        source = AlertSource.NWS,
                        type = WeatherWarningType.WARNING,
                        severity = AlertSeverity.SEVERE,
                        eventName = "Severe Thunderstorm Warning",
                        headline = "Storm incoming",
                        description = "Details"
                    )
                )
            ),
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
            windSpeedUnit = WindSpeedUnit.MPH,
            fallbackCity = tokyo
        )
        assertNotNull(globalModel.alertBanner)
        assertEquals("Severe Thunderstorm Warning", globalModel.alertBanner?.headline)
        assertTrue(globalModel.alertBanner?.isDisasterAlert == true)
    }

    @Test
    fun widgetConfig_defaultsToMaterialYouStyle() {
        val defaultCfg = WidgetConfig(appWidgetId = 101)
        assertEquals(WidgetStyle.MATERIAL_YOU, defaultCfg.style)
        assertEquals(WidgetStyle.MATERIAL_YOU, WidgetStyle.fromId(null))
        assertEquals(WidgetStyle.MATERIAL_YOU, WidgetStyle.fromId("unknown_style"))
        assertEquals(WidgetStyle.MATERIAL_YOU, WidgetStyle.entries.first())
    }

    @Test
    fun widgetConfig_deserializesLegacyJsonWithoutShapeFields() {
        val legacyJson = """{"appWidgetId":42,"useCurrentLocation":true,"style":"MATERIAL_YOU"}"""
        val decoded = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json.decodeFromString<WidgetConfig>(legacyJson)
        assertEquals(42, decoded.appWidgetId)
        assertEquals(WidgetStyle.MATERIAL_YOU, decoded.style)
        assertEquals(MaterialWidgetShape.PILL, decoded.shapeType)
        assertFalse(decoded.showCityOnShape)
        assertFalse(decoded.useGoogleSansClockFont)
        assertEquals(0.72f, decoded.glassOpacity, 0.001f)
        assertTrue(decoded.showLocationIcon)

        val googleSansClockCfg = WidgetConfig(appWidgetId = 79, useGoogleSansClockFont = true)
        val encodedClock = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json.encodeToString(WidgetConfig.serializer(), googleSansClockCfg)
        val reDecodedClock = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json.decodeFromString<WidgetConfig>(encodedClock)
        assertTrue(reDecodedClock.useGoogleSansClockFont)
        assertEquals(120_150L, WidgetClockTicker.computeNextMinuteTriggerMillis(60_000L))
        assertEquals(120_150L, WidgetClockTicker.computeNextMinuteTriggerMillis(95_000L))

        val hiddenLocCfg = WidgetConfig(
            appWidgetId = 78,
            useCurrentLocation = true,
            showLocationIcon = false
        )
        val hiddenLocModel = WidgetUiModelBuilder.build(
            config = hiddenLocCfg,
            weather = sampleWeather(),
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        assertTrue(hiddenLocModel.isCurrentLocation)
        assertFalse(hiddenLocModel.showLocationIcon)

        val frostedCfg = WidgetConfig(
            appWidgetId = 77,
            style = WidgetStyle.FROSTED_GLASS,
            glassOpacity = 0.42f
        )
        val encoded = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json.encodeToString(WidgetConfig.serializer(), frostedCfg)
        val reDecoded = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json.decodeFromString<WidgetConfig>(encoded)
        assertEquals(WidgetStyle.FROSTED_GLASS, reDecoded.style)
        assertEquals(0.42f, reDecoded.glassOpacity, 0.001f)
        assertFalse(WidgetStyle.FROSTED_GLASS.getDisplayName(AppLanguage.JAPANESE).contains("ガラス"))
        assertFalse(WidgetStyle.FROSTED_GLASS.getDescription(AppLanguage.JAPANESE).contains("ガラス"))
    }

    @Test
    fun build_showsAll7DaysAndAdvancesDayLabelsWhenDateRollsOver() {
        val sevenDays = listOf(
            DailyForecast("今日", "11/21", WeatherCondition.CLEAR, 8, 15, 0),
            DailyForecast("明日", "11/22", WeatherCondition.FEW_CLOUDS, 9, 16, 10),
            DailyForecast("月", "11/23", WeatherCondition.CLOUDY, 10, 14, 20),
            DailyForecast("火", "11/24", WeatherCondition.RAIN, 7, 13, 60),
            DailyForecast("水", "11/25", WeatherCondition.CLEAR, 6, 15, 0),
            DailyForecast("木", "11/26", WeatherCondition.FEW_CLOUDS, 8, 17, 10),
            DailyForecast("金", "11/27", WeatherCondition.CLEAR, 9, 18, 0)
        )
        val weather = sampleWeather().copy(dailyForecast = sevenDays)
        val cfg = WidgetConfig(appWidgetId = 55)

        val nov21Cal = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.NOVEMBER, 21, 10, 0) }
        val sameDayModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = weather,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo,
            nowMillis = nov21Cal.timeInMillis
        )
        assertEquals(listOf("土", "日", "月", "火", "水", "木", "金"), sameDayModel.dailyItems.map { it.dayLabel })

        // 日付が 11/22（日曜）へ進んだ場合はキャッシュ上の 11/21 を除外し、曜日を正しく再計算する
        val nov22Cal = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.NOVEMBER, 22, 0, 5) }
        val nextDayModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = weather,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo,
            nowMillis = nov22Cal.timeInMillis
        )
        assertEquals(listOf("日", "月", "火", "水", "木", "金"), nextDayModel.dailyItems.map { it.dayLabel })

        // 全11言語で「今日」「明日」キャッシュでも短縮曜日へ変換されることを検証 (2026-12-31 = 木曜 / Thu)
        val dec31Millis = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.DECEMBER, 31, 12, 0) }.timeInMillis
        val expectedThu = mapOf(
            AppLanguage.JAPANESE to "木",
            AppLanguage.KOREAN to "목",
            AppLanguage.SIMPLIFIED_CHINESE to "周四",
            AppLanguage.TRADITIONAL_CHINESE to "週四",
            AppLanguage.ENGLISH to "Thu",
            AppLanguage.SPANISH to "Jue",
            AppLanguage.FRENCH to "Jeu",
            AppLanguage.PORTUGUESE to "Qui",
            AppLanguage.RUSSIAN to "Чт",
            AppLanguage.VIETNAMESE to "T5",
            AppLanguage.ITALIAN to "Gio"
        )
        val expectedFri = mapOf(
            AppLanguage.JAPANESE to "金",
            AppLanguage.KOREAN to "금",
            AppLanguage.SIMPLIFIED_CHINESE to "周五",
            AppLanguage.TRADITIONAL_CHINESE to "週五",
            AppLanguage.ENGLISH to "Fri",
            AppLanguage.SPANISH to "Vie",
            AppLanguage.FRENCH to "Ven",
            AppLanguage.PORTUGUESE to "Sex",
            AppLanguage.RUSSIAN to "Пт",
            AppLanguage.VIETNAMESE to "T6",
            AppLanguage.ITALIAN to "Ven"
        )
        AppLanguage.entries.forEach { lang ->
            assertEquals(
                expectedThu[lang],
                io.github.nemynew.expressiveweather.data.getLocalizedWeekdayLabel(
                    dayLabel = "今日",
                    language = lang,
                    dateLabel = "12/31",
                    nowMillis = dec31Millis
                )
            )
            assertEquals(
                expectedFri[lang],
                io.github.nemynew.expressiveweather.data.getLocalizedWeekdayLabel(
                    dayLabel = "明日",
                    language = lang,
                    dateLabel = "1/1",
                    nowMillis = dec31Millis
                )
            )
        }
    }

    @Test
    fun isTallRadarSize_detectsTabletPortraitAndLandscapeBuckets() {
        assertFalse(WeatherWidgetUpdater.isTallRadarSize(360f, 160f))
        assertFalse(WeatherWidgetUpdater.isTallRadarSize(420f, 220f))
        assertTrue(WeatherWidgetUpdater.isTallRadarSize(240f, 240f))
        assertTrue(WeatherWidgetUpdater.isTallRadarSize(260f, 320f))
        assertTrue(WeatherWidgetUpdater.isTallRadarSize(0f, 220f))
    }

    @Test
    fun refineRadarOverlayPixel_softensDarkModeJmaPaleBorderOnly() {
        val jmaPaleMist = (255 shl 24) or (242 shl 16) or (242 shl 8) or 255
        val jmaModerateBlue = (255 shl 24) or (33 shl 16) or (140 shl 8) or 255

        assertEquals(0, WidgetRadarMapRenderer.refineRadarOverlayPixel(0x00FFFFFF, isSystemDark = true))
        assertEquals(jmaPaleMist, WidgetRadarMapRenderer.refineRadarOverlayPixel(jmaPaleMist, isSystemDark = false))

        val darkMist = WidgetRadarMapRenderer.refineRadarOverlayPixel(jmaPaleMist, isSystemDark = true)
        val darkMistAlpha = (darkMist ushr 24) and 0xFF
        assertTrue(darkMistAlpha in 90..130)

        assertEquals(jmaModerateBlue, WidgetRadarMapRenderer.refineRadarOverlayPixel(jmaModerateBlue, isSystemDark = true))
    }

    @Test
    fun clockWidget_switchesBetweenCompactAndStandardSizes() {
        assertTrue(WeatherWidgetUpdater.isCompactClockSize(280f, 68f))
        assertTrue(WeatherWidgetUpdater.isCompactClockSize(360f, 108f))
        assertFalse(WeatherWidgetUpdater.isCompactClockSize(280f, 130f))
        assertFalse(WeatherWidgetUpdater.isCompactClockSize(0f, 0f))
    }

    @Test
    fun clockWidget_datePatternsAreValidAcrossAllLanguages() {
        val sampleDate = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.DECEMBER, 8, 12, 34) }.time
        AppLanguage.entries.forEach { lang ->
            val pattern = WeatherWidgetUpdater.resolveClockDatePattern(lang)
            assertTrue("Expected non-blank date pattern for $lang", pattern.isNotBlank())
            val formatted = java.text.SimpleDateFormat(pattern, java.util.Locale.ENGLISH).format(sampleDate)
            assertTrue("Expected non-blank formatted date for $lang", formatted.isNotBlank())
        }
    }

    @Test
    fun nativeTextClock_resolvesDateFormatAndResponsiveSizes() {
        val sampleDate = java.util.Calendar.getInstance().apply { set(2027, java.util.Calendar.JANUARY, 1, 7, 55) }.time

        // アプリ言語と OS ロケールが一致する場合はネイティブパターンをそのまま返す（ランチャー側で0時自動更新）
        assertEquals(
            "M月d日(E)",
            WeatherWidgetUpdater.resolveClockDateTextClockFormat(
                AppLanguage.JAPANESE,
                java.util.Locale.JAPAN,
                sampleDate
            )
        )
        assertEquals(
            "EEE, MMM d",
            WeatherWidgetUpdater.resolveClockDateTextClockFormat(
                AppLanguage.ENGLISH,
                java.util.Locale.US,
                sampleDate
            )
        )

        // アプリ言語と OS ロケールが異なる場合はクォート済みリテラルを返し、言語混在を防ぐ
        val enOnJa = WeatherWidgetUpdater.resolveClockDateTextClockFormat(
            AppLanguage.ENGLISH,
            java.util.Locale.JAPAN,
            sampleDate
        )
        assertTrue("Expected quoted literal format: $enOnJa", enOnJa.startsWith("'") && enOnJa.endsWith("'"))
        assertTrue("Expected English weekday/month in $enOnJa", enOnJa.contains("Jan"))

        // レスポンシブ文字サイズ計算が標準幅・狭幅で安全範囲に収まること
        val (stdDate, stdTime) = WeatherWidgetUpdater.computeClockTextSizesSp(isCompact = false, targetWidthDp = 310f)
        assertEquals(21f, stdDate, 0.01f)
        assertEquals(60f, stdTime, 0.01f)

        val (narrowDate, narrowTime) = WeatherWidgetUpdater.computeClockTextSizesSp(isCompact = false, targetWidthDp = 200f)
        assertTrue(narrowDate in 14f..21f)
        assertTrue(narrowTime in 38f..60f)

        val (cmpDate, cmpTime) = WeatherWidgetUpdater.computeClockTextSizesSp(isCompact = true, targetWidthDp = 300f)
        assertEquals(13.5f, cmpDate, 0.01f)
        assertEquals(36f, cmpTime, 0.01f)
    }

    @Test
    fun widgetStyle_materialYouHasCleanLabelAndTransparentIsSupported() {
        assertEquals(WidgetStyle.TRANSPARENT, WidgetStyle.fromId("transparent"))
        val transparentCfg = WidgetConfig(appWidgetId = 88, style = WidgetStyle.TRANSPARENT)
        val encoded = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json.encodeToString(WidgetConfig.serializer(), transparentCfg)
        val decoded = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json.decodeFromString<WidgetConfig>(encoded)
        assertEquals(WidgetStyle.TRANSPARENT, decoded.style)

        assertEquals("背景透過", WidgetStyle.TRANSPARENT.getDisplayName(AppLanguage.JAPANESE))
        AppLanguage.entries.forEach { lang ->
            assertEquals("Material You", WidgetStyle.MATERIAL_YOU.getDisplayName(lang))
            assertTrue(WidgetStyle.TRANSPARENT.getDisplayName(lang).isNotBlank())
            assertTrue(WidgetStyle.TRANSPARENT.getDescription(lang).isNotBlank())
        }
    }

    @Test
    fun build_populatesLocalizedSourceAttributionText() {
        val cfg = WidgetConfig(appWidgetId = 120)

        val nullModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = null,
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        assertEquals("", nullModel.sourceAttributionText)

        val blankSourceModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = sampleWeather().copy(dataSourceName = ""),
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        assertEquals("", blankSourceModel.sourceAttributionText)

        val hybridWeather = sampleWeather().copy(dataSourceName = "気象データ提供元: 気象庁 (JMA) ＆ Open-Meteo")
        val enModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = hybridWeather,
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        assertEquals("JMA · Open-Meteo", enModel.sourceAttributionText)

        val jaModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = hybridWeather,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        assertEquals("気象庁 (JMA) · Open-Meteo", jaModel.sourceAttributionText)

        val openMeteoModel = WidgetUiModelBuilder.build(
            config = cfg,
            weather = sampleWeather().copy(dataSourceName = "気象データ提供元: Open-Meteo"),
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo
        )
        assertEquals("Open-Meteo", openMeteoModel.sourceAttributionText)
    }

    @Test
    fun resolveRadarAttributionText_gatesCreditsByActualRenderedTiles() {
        assertEquals(
            "",
            WidgetRadarMapRenderer.resolveRadarAttributionText(
                hasBaseTiles = false,
                radarSource = null,
                language = AppLanguage.JAPANESE
            )
        )
        assertEquals(
            "国土地理院",
            WidgetRadarMapRenderer.resolveRadarAttributionText(
                hasBaseTiles = true,
                radarSource = null,
                language = AppLanguage.JAPANESE
            )
        )
        assertEquals(
            "GSI",
            WidgetRadarMapRenderer.resolveRadarAttributionText(
                hasBaseTiles = true,
                radarSource = null,
                language = AppLanguage.ENGLISH
            )
        )
        assertEquals(
            "RainViewer",
            WidgetRadarMapRenderer.resolveRadarAttributionText(
                hasBaseTiles = false,
                radarSource = RadarDataSource.RAIN_VIEWER,
                language = AppLanguage.ENGLISH
            )
        )
        assertEquals(
            "NEXRAD",
            WidgetRadarMapRenderer.resolveRadarAttributionText(
                hasBaseTiles = false,
                radarSource = RadarDataSource.US_NEXRAD_HRRR,
                language = AppLanguage.ENGLISH
            )
        )
        assertEquals(
            "JMA · 国土地理院",
            WidgetRadarMapRenderer.resolveRadarAttributionText(
                hasBaseTiles = true,
                radarSource = RadarDataSource.JMA_NOWCAST,
                language = AppLanguage.JAPANESE
            )
        )
        assertEquals(
            "JMA · GSI",
            WidgetRadarMapRenderer.resolveRadarAttributionText(
                hasBaseTiles = true,
                radarSource = RadarDataSource.JMA_NOWCAST,
                language = AppLanguage.ENGLISH
            )
        )
    }

    @Test
    fun wearSyncPublisher_normalizesSourceLabelAndPropagatesEstimatedFallbackFlag() {
        val estimatedNowcast = PrecipitationNowcast(
            status = RainStatus.RAINING,
            headline = "降雨中",
            subText = "予報データから推定",
            isEstimatedFallback = true
        )
        val snap = WearWeatherSyncPublisher.buildSnapshot(
            weatherData = sampleWeather(nowcast = estimatedNowcast).copy(
                dataSourceName = "気象データ提供元: 気象庁 (JMA) ＆ Open-Meteo"
            ),
            language = AppLanguage.JAPANESE,
            tempUnit = TemperatureUnit.CELSIUS,
            windUnit = WindSpeedUnit.MS
        )
        assertEquals("気象庁 (JMA) ＆ Open-Meteo", snap.sourceLabel)
        assertTrue(snap.isEstimatedPrecipFallback)

        val openMeteoSnap = WearWeatherSyncPublisher.buildSnapshot(
            weatherData = sampleWeather(nowcast = null).copy(
                dataSourceName = "気象データ提供元: Open-Meteo"
            ),
            language = AppLanguage.ENGLISH,
            tempUnit = TemperatureUnit.CELSIUS,
            windUnit = WindSpeedUnit.KMH
        )
        assertEquals("Open-Meteo", openMeteoSnap.sourceLabel)
        assertFalse(openMeteoSnap.isEstimatedPrecipFallback)
    }

    @Test
    fun generatedWidgetPreview_sampleWeatherBuildsCompleteLocalizedModel() {
        val sampleCal = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.DECEMBER, 31, 14, 25) }
        val nowMillis = sampleCal.timeInMillis
        val sampleJa = WeatherWidgetUpdater.buildSamplePreviewWeather(tokyo, AppLanguage.JAPANESE, nowMillis)
        assertEquals(6, sampleJa.hourlyForecast.size)
        assertEquals(7, sampleJa.dailyForecast.size)
        assertEquals("", sampleJa.dataSourceName)
        assertTrue(sampleJa.isDay)

        val cfg = WidgetConfig(appWidgetId = 0, useCurrentLocation = true, style = WidgetStyle.MATERIAL_YOU, showCityOnClock = true)
        val modelJa = WidgetUiModelBuilder.build(
            config = cfg,
            weather = sampleJa,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            fallbackCity = tokyo,
            nowMillis = nowMillis
        )
        assertTrue(modelJa.hasData)
        assertEquals("東京", modelJa.cityName)
        assertEquals("22°C", modelJa.currentTempText)
        assertEquals(6, modelJa.hourlyItems.size)
        assertEquals(7, modelJa.dailyItems.size)
        assertEquals(listOf("木", "金", "土", "日", "月", "火", "水"), modelJa.dailyItems.map { it.dayLabel })
        assertEquals("", modelJa.sourceAttributionText)

        val modelEn = WidgetUiModelBuilder.build(
            config = cfg,
            weather = WeatherWidgetUpdater.buildSamplePreviewWeather(tokyo, AppLanguage.ENGLISH, nowMillis),
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
            windSpeedUnit = WindSpeedUnit.MPH,
            fallbackCity = tokyo,
            nowMillis = nowMillis
        )
        assertEquals("Tokyo", modelEn.cityName)
        assertEquals("72°F", modelEn.currentTempText)
        assertEquals(listOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed"), modelEn.dailyItems.map { it.dayLabel })
    }

    @Test
    fun generatedWidgetPreview_fingerprintTracksVisualChanges() {
        val base = WeatherWidgetUpdater.computePreviewFingerprint(
            language = AppLanguage.JAPANESE,
            tempUnit = TemperatureUnit.CELSIUS,
            windUnit = WindSpeedUnit.MS,
            isSystemDark = false,
            is24HourFormat = true,
            surfaceColorArgb = 0xFFE8EEF5.toInt(),
            accentColorArgb = 0xFF1967D2.toInt(),
            primaryTextColorArgb = 0xFF111418.toInt(),
            cityId = "tokyo",
            cityName = "東京",
            currentTempC = 22,
            minTempC = 15,
            maxTempC = 24,
            condition = WeatherCondition.CLEAR,
            isDay = true,
            hasCachedRadar = false,
            hourBucket = 20260365 * 24 + 14,
            isSampleFallback = false
        )
        val same = WeatherWidgetUpdater.computePreviewFingerprint(
            language = AppLanguage.JAPANESE,
            tempUnit = TemperatureUnit.CELSIUS,
            windUnit = WindSpeedUnit.MS,
            isSystemDark = false,
            is24HourFormat = true,
            surfaceColorArgb = 0xFFE8EEF5.toInt(),
            accentColorArgb = 0xFF1967D2.toInt(),
            primaryTextColorArgb = 0xFF111418.toInt(),
            cityId = "tokyo",
            cityName = "東京",
            currentTempC = 22,
            minTempC = 15,
            maxTempC = 24,
            condition = WeatherCondition.CLEAR,
            isDay = true,
            hasCachedRadar = false,
            hourBucket = 20260365 * 24 + 14,
            isSampleFallback = false
        )
        assertEquals(base, same)

        val darkChanged = WeatherWidgetUpdater.computePreviewFingerprint(
            language = AppLanguage.JAPANESE,
            tempUnit = TemperatureUnit.CELSIUS,
            windUnit = WindSpeedUnit.MS,
            isSystemDark = true,
            is24HourFormat = true,
            surfaceColorArgb = 0xFFE8EEF5.toInt(),
            accentColorArgb = 0xFF1967D2.toInt(),
            primaryTextColorArgb = 0xFF111418.toInt(),
            cityId = "tokyo",
            cityName = "東京",
            currentTempC = 22,
            minTempC = 15,
            maxTempC = 24,
            condition = WeatherCondition.CLEAR,
            isDay = true,
            hasCachedRadar = false,
            hourBucket = 20260365 * 24 + 14,
            isSampleFallback = false
        )
        val paletteChanged = WeatherWidgetUpdater.computePreviewFingerprint(
            language = AppLanguage.JAPANESE,
            tempUnit = TemperatureUnit.CELSIUS,
            windUnit = WindSpeedUnit.MS,
            isSystemDark = false,
            is24HourFormat = true,
            surfaceColorArgb = 0xFFF2E7FE.toInt(),
            accentColorArgb = 0xFF6750A4.toInt(),
            primaryTextColorArgb = 0xFF111418.toInt(),
            cityId = "tokyo",
            cityName = "東京",
            currentTempC = 22,
            minTempC = 15,
            maxTempC = 24,
            condition = WeatherCondition.CLEAR,
            isDay = true,
            hasCachedRadar = false,
            hourBucket = 20260365 * 24 + 14,
            isSampleFallback = false
        )
        val radarChanged = WeatherWidgetUpdater.computePreviewFingerprint(
            language = AppLanguage.JAPANESE,
            tempUnit = TemperatureUnit.CELSIUS,
            windUnit = WindSpeedUnit.MS,
            isSystemDark = false,
            is24HourFormat = true,
            surfaceColorArgb = 0xFFE8EEF5.toInt(),
            accentColorArgb = 0xFF1967D2.toInt(),
            primaryTextColorArgb = 0xFF111418.toInt(),
            cityId = "tokyo",
            cityName = "東京",
            currentTempC = 22,
            minTempC = 15,
            maxTempC = 24,
            condition = WeatherCondition.CLEAR,
            isDay = true,
            hasCachedRadar = true,
            hourBucket = 20260365 * 24 + 14,
            isSampleFallback = false
        )
        assertTrue(base != darkChanged)
        assertTrue(base != paletteChanged)
        assertTrue(base != radarChanged)
    }

    @Test
    fun materialWidgetShape_excludesOvalAndPuffyAndCoercesLegacyJson() {
        assertEquals(
            listOf(
                MaterialWidgetShape.PILL,
                MaterialWidgetShape.COOKIE_12,
                MaterialWidgetShape.CLOVER_4,
                MaterialWidgetShape.SUNNY
            ),
            MaterialWidgetShape.entries
        )

        val legacyOvalJson = """{"appWidgetId":51,"shapeType":"OVAL"}"""
        val legacyPuffyJson = """{"appWidgetId":52,"shapeType":"PUFFY"}"""
        val decodedOval = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json
            .decodeFromString<WidgetConfig>(legacyOvalJson)
        val decodedPuffy = io.github.nemynew.expressiveweather.data.WeatherJsonSerializer.json
            .decodeFromString<WidgetConfig>(legacyPuffyJson)
        assertEquals(MaterialWidgetShape.PILL, decodedOval.shapeType)
        assertEquals(MaterialWidgetShape.PILL, decodedPuffy.shapeType)
    }

    @Test
    fun frostedGlassSurfaceColors_keepAllTextOpaqueAcrossAllOpacities() {
        val lightPalette = WidgetMaterialYouPalette(
            cardTopColor = 0xFFEAF3FC.toInt(),
            cardBottomColor = 0xFFEAF3FC.toInt(),
            trayColor = 0xFFD6E6F7.toInt(),
            pillColor = 0xFFC2E7FF.toInt(),
            borderColor = 0x46425466,
            primaryTextColor = 0xFF0D1D2A.toInt(),
            secondaryTextColor = 0xFF425466.toInt(),
            accentColor = 0xFF006494.toInt(),
            shapeContainerColor = 0xFFC2E7FF.toInt(),
            shapeTextColor = 0xFF001D35.toInt(),
            wallpaperPrimaryColor = 0xFF006494.toInt(),
            wallpaperSecondaryColor = 0xFFD6E6F7.toInt(),
            isLightSurface = true,
            primaryContainerColor = 0xFFC2E7FF.toInt(),
            onPrimaryContainerColor = 0xFF001D35.toInt()
        )
        val darkPalette = lightPalette.copy(
            cardTopColor = 0xFF13202E.toInt(),
            cardBottomColor = 0xFF13202E.toInt(),
            trayColor = 0xFF1F2F42.toInt(),
            primaryTextColor = 0xFFE2EAF3.toInt(),
            secondaryTextColor = 0xFFA6B6C6.toInt(),
            accentColor = 0xFF8BCEFF.toInt(),
            isLightSurface = false,
            primaryContainerColor = 0xFF004A77.toInt(),
            onPrimaryContainerColor = 0xFFC2E7FF.toInt()
        )

        val opacities = listOf(0.15f, 0.30f, 0.50f, 0.55f, 0.72f, 0.95f)
        for (opacity in opacities) {
            val cfg = WidgetConfig(appWidgetId = 1, style = WidgetStyle.FROSTED_GLASS, glassOpacity = opacity)
            for ((palette, isDark) in listOf(lightPalette to false, darkPalette to true)) {
                val colors = WeatherWidgetUpdater.resolveSurfaceColorsFromPalette(palette, cfg, isDark)
                assertEquals("primaryTextColor must be opaque (opacity=$opacity, dark=$isDark)", 0xFF, (colors.primaryTextColor ushr 24) and 0xFF)
                assertEquals("secondaryTextColor must be opaque (opacity=$opacity, dark=$isDark)", 0xFF, (colors.secondaryTextColor ushr 24) and 0xFF)
                assertEquals("mutedTextColor must be opaque (opacity=$opacity, dark=$isDark)", 0xFF, (colors.mutedTextColor ushr 24) and 0xFF)
                assertEquals("popTextColor must be opaque (opacity=$opacity, dark=$isDark)", 0xFF, (colors.popTextColor ushr 24) and 0xFF)
                assertEquals("activeHourlyPrimaryText must be opaque (opacity=$opacity, dark=$isDark)", 0xFF, (colors.activeHourlyPrimaryText ushr 24) and 0xFF)
                assertEquals("activeHourlyMutedText must be opaque (opacity=$opacity, dark=$isDark)", 0xFF, (colors.activeHourlyMutedText ushr 24) and 0xFF)
                assertEquals("iconControlTint must be opaque (opacity=$opacity, dark=$isDark)", 0xFF, (colors.iconControlTint ushr 24) and 0xFF)
            }
        }
    }

    @Test
    fun widgetRadarMapRenderer_resolvesOverseasSourcesAndAllowedTileUrls() {
        // 手動ソース設定が JMA でも、海外都市では自動的に US NEXRAD / RainViewer へフォールバックする
        assertEquals(
            RadarDataSource.US_NEXRAD_HRRR,
            WidgetRadarMapRenderer.resolveEffectiveWidgetRadarSource(
                io.github.nemynew.expressiveweather.data.RadarSourceMode.JMA,
                40.7128, -74.0060, "United States"
            )
        )
        assertEquals(
            RadarDataSource.RAIN_VIEWER,
            WidgetRadarMapRenderer.resolveEffectiveWidgetRadarSource(
                io.github.nemynew.expressiveweather.data.RadarSourceMode.JMA,
                51.5074, -0.1278, "United Kingdom"
            )
        )
        // 手動ソース設定が US_NEXRAD でも、米国以外の都市では自動解決へフォールバックする
        assertEquals(
            RadarDataSource.RAIN_VIEWER,
            WidgetRadarMapRenderer.resolveEffectiveWidgetRadarSource(
                io.github.nemynew.expressiveweather.data.RadarSourceMode.US_NEXRAD_HRRR,
                48.8566, 2.3522, "France"
            )
        )
        assertEquals(
            RadarDataSource.JMA_NOWCAST,
            WidgetRadarMapRenderer.resolveEffectiveWidgetRadarSource(
                io.github.nemynew.expressiveweather.data.RadarSourceMode.JMA,
                35.6895, 139.6917, "Japan"
            )
        )

        // 海外ベースマップ・参照ラベルタイル候補がすべてセキュリティバリデータで許可されること
        val overseasBase = WidgetRadarMapRenderer.buildBaseTileCandidates(zoom = 7, tx = 37, ty = 48, inJapan = false)
        val overseasOverlay = WidgetRadarMapRenderer.buildOverlayTileCandidates(zoom = 7, tx = 37, ty = 48, inJapan = false)
        assertTrue(overseasBase.size >= 2)
        assertTrue(overseasOverlay.size >= 2)
        assertTrue(overseasBase.first().endsWith("/tile/7/48/37")) // Esri {z}/{y}/{x}
        assertTrue(overseasBase[1].endsWith("/7/37/48.png")) // CartoDB {z}/{x}/{y}
        (overseasBase + overseasOverlay).forEach { url ->
            assertTrue(
                "Expected overseas widget basemap URL to pass RadarUrlValidator: $url",
                io.github.nemynew.expressiveweather.data.RadarUrlValidator.isAllowedRadarUrl(url)
            )
        }
    }
}
