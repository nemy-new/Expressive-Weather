package io.github.nemynew.expressiveweather.data

import com.google.mlkit.genai.common.FeatureStatus
import io.github.nemynew.expressiveweather.ui.components.WeatherWarningType
import io.github.nemynew.expressiveweather.ui.components.aiChatClearDesc
import io.github.nemynew.expressiveweather.ui.components.aiChatCloseDesc
import io.github.nemynew.expressiveweather.ui.components.aiChatDataNotice
import io.github.nemynew.expressiveweather.ui.components.aiChatFailureText
import io.github.nemynew.expressiveweather.ui.components.aiChatInputPlaceholder
import io.github.nemynew.expressiveweather.ui.components.aiChatRetryText
import io.github.nemynew.expressiveweather.ui.components.aiChatSendDesc
import io.github.nemynew.expressiveweather.ui.components.aiChatSheetTitle
import io.github.nemynew.expressiveweather.ui.components.aiChatStopDesc
import io.github.nemynew.expressiveweather.ui.components.aiChatThinkingText
import io.github.nemynew.expressiveweather.ui.components.aiChatWelcomeHint
import io.github.nemynew.expressiveweather.ui.components.aiSummaryTitle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCoreWeatherSummaryEngineTest {

    private fun sampleWeather(
        cityId: String = "tokyo",
        condition: WeatherCondition = WeatherCondition.FEW_CLOUDS,
        tempC: Int = 18,
        maxC: Int = 22,
        minC: Int = 11,
        uv: Int = 4,
        windKmH: Double = 10.0,
        rainProb: Int = 10
    ): WeatherData {
        val hourly = (0 until 24).map { offset ->
            val hour = (14 + offset) % 24
            HourlyForecast(
                timeLabel = String.format(java.util.Locale.US, "%02d:00", hour),
                hour = hour,
                tempC = tempC - (offset / 4),
                condition = if (offset in 4..6 && rainProb >= 40) WeatherCondition.RAIN else condition,
                precipProb = if (offset in 4..6) rainProb else (rainProb / 2),
                humidity = 55 + (offset % 10),
                windSpeedKmH = windKmH + (offset % 5),
                dewPointC = 9,
                isDay = hour in 6..17,
                precipitationMm = if (offset in 4..6 && rainProb >= 40) 2.4 else 0.0,
                uvIndex = if (hour in 10..15) 6.0 else 0.0
            )
        }
        val daily = listOf(
            DailyForecast("今日", "12/19", condition, minC, maxC, rainProb, uvMax = 5.4, precipitationSumMm = 1.2, windSpeedMaxKmH = 18.0, humidityAvg = 58, pressureHpa = 1014),
            DailyForecast("明日", "12/20", WeatherCondition.CLEAR, 7, 19, 10, uvMax = 6.2, precipitationSumMm = 0.0, windSpeedMaxKmH = 14.0, humidityAvg = 48, pressureHpa = 1020),
            DailyForecast("月", "12/21", WeatherCondition.CLOUDY, 6, 15, 30, uvMax = 3.1, precipitationSumMm = 0.0, windSpeedMaxKmH = 16.0, humidityAvg = 60, pressureHpa = 1016),
            DailyForecast("火", "12/22", WeatherCondition.RAIN, 8, 12, 85, uvMax = 1.5, precipitationSumMm = 14.5, windSpeedMaxKmH = 28.0, humidityAvg = 82, pressureHpa = 1004),
            DailyForecast("水", "12/23", WeatherCondition.CLEAR, 5, 16, 5, uvMax = 5.0, precipitationSumMm = 0.0, windSpeedMaxKmH = 22.0, humidityAvg = 45, pressureHpa = 1019),
            DailyForecast("木", "12/24", WeatherCondition.FEW_CLOUDS, 4, 14, 15, uvMax = 4.2, precipitationSumMm = 0.0, windSpeedMaxKmH = 12.0, humidityAvg = 50, pressureHpa = 1022),
            DailyForecast("金", "12/25", WeatherCondition.CLEAR, 6, 17, 10, uvMax = 4.8, precipitationSumMm = 0.0, windSpeedMaxKmH = 11.0, humidityAvg = 49, pressureHpa = 1021)
        )
        return WeatherData(
            city = City(id = cityId, name = "東京", nameEn = "Tokyo", country = "Japan", latitude = 35.69, longitude = 139.69),
            currentTempC = tempC,
            feelsLikeC = tempC - 1,
            minTempC = minC,
            maxTempC = maxC,
            condition = condition,
            conditionSummary = condition.label,
            humidity = 55,
            uvIndex = uv,
            uvLabel = "Moderate",
            windSpeedKmH = windKmH,
            windDirection = "SW",
            windDegree = 225f,
            pressureHpa = 1014,
            visibilityKm = 12.5,
            airQuality = AirQuality(
                aqi = 36,
                levelLabel = "良好",
                pm25 = 7.4,
                pm10 = 15.2,
                advice = "屋外活動に適しています",
                usAqi = 36,
                europeanAqi = 28,
                isAvailable = true,
                ozone = 54.0,
                nitrogenDioxide = 12.3
            ),
            sunSchedule = SunSchedule(sunrise = "06:46", sunset = "16:31", dayProgress = 0.5f, daylightHours = "9h 45m"),
            hourlyForecast = hourly,
            dailyForecast = daily,
            lastUpdatedTime = "14:00",
            isDay = true,
            dewPointC = 8,
            windGustsKmH = windKmH * 1.6,
            precipitationMm = if (rainProb >= 60) 1.8 else 0.0,
            precipitationSumMm = if (rainProb >= 60) 6.5 else 0.0,
            precipitationProbabilityMax = rainProb,
            windDetails = WindDetails(
                windSpeedKmH = windKmH,
                windGustsKmH = windKmH * 1.6,
                windDegree = 225f,
                windDirectionText = "SW",
                peakWindTime = "17:00",
                peakWindSpeedKmH = windKmH * 2.1
            ),
            dataSourceName = "Open-Meteo / JMA"
        )
    }

    @Test
    fun buildWeatherPrompt_containsRichGroundedMetricsWithoutOutfitSection() {
        val weather = sampleWeather(condition = WeatherCondition.RAIN, tempC = 14, maxC = 17, minC = 10, rainProb = 80)
            .copy(
                jmaOverviewText = "関東甲信地方は低気圧の影響で夕方まで雨が降りやすく、沿岸部では北東の風がやや強まります。",
                jmaWarnings = listOf("強風注意報", "波浪注意報"),
                alertInfo = MunicipalityAlertInfo(
                    municipalityName = "新宿区",
                    alertLevel = AlertLevel.LEVEL_2,
                    disasterFlags = DisasterTargetFlags(heavyRain = true),
                    activeWarnings = listOf(
                        MunicipalityWarningItem(code = "03", name = "大雨注意報", status = "発表", isWarning = false)
                    ),
                    headlineText = "夕方にかけて低い土地の浸水に注意してください。"
                ),
                globalAlerts = listOf(
                    GlobalAlertItem(
                        id = "g1",
                        source = AlertSource.JMA,
                        type = WeatherWarningType.ADVISORY,
                        severity = AlertSeverity.MODERATE,
                        eventName = "大雨注意報",
                        headline = "断続的に強い雨の見込み",
                        description = "夕方まで1時間15mmの雨",
                        instruction = "アンダーパスや河川の増水に注意",
                        effectiveTime = "12:00",
                        expiresTime = "21:00"
                    )
                ),
                precipitationNowcast = PrecipitationNowcast(
                    status = RainStatus.RAINING,
                    headline = "17:00頃に雨は止む見込み",
                    subText = "ピークは15:30頃です",
                    targetTimeLabel = "17:00",
                    minutesRemaining = 95,
                    currentIntensityMm = 2.5,
                    peakIntensityMm = 6.2,
                    maxProbability = 85,
                    minutelyPoints = listOf(
                        MinutelyRainPoint("14:10", 1L, 2.5, 80),
                        MinutelyRainPoint("15:30", 2L, 6.2, 90),
                        MinutelyRainPoint("16:40", 3L, 0.4, 40)
                    )
                )
            )

        val promptJa = AiCoreWeatherSummaryEngine.buildWeatherPrompt(
            weather = weather,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            detailTier = ContextDetailTier.FULL
        )
        // 服装指示が完全に削除され、タイル向けの簡潔な2文ルールが指定されていること
        assertFalse(promptJa.contains("OUTFIT:"))
        assertFalse(promptJa.contains("OUTFIT SIGNALS:"))
        assertTrue(promptJa.contains("2 concise, natural sentences"))
        assertTrue(promptJa.contains("60 to 100 characters"))

        // 拡充された全気象データが含まれること
        assertTrue(promptJa.contains("Japanese"))
        assertTrue(promptJa.contains("14°C"))
        assertTrue(promptJa.contains("17°C/10°C"))
        assertTrue(promptJa.contains("Dew point 8°C"))
        assertTrue(promptJa.contains("Pressure 1014hPa"))
        assertTrue(promptJa.contains("Visibility 12.5km"))
        assertTrue(promptJa.contains("Sunrise 06:46"))
        assertTrue(promptJa.contains("Sunset 16:31"))
        assertTrue(promptJa.contains("AIR QUALITY: US AQI 36"))
        assertTrue(promptJa.contains("PM2.5 7.4"))
        assertTrue(promptJa.contains("O3 54.0"))
        assertTrue(promptJa.contains("NO2 12.3"))
        assertTrue(promptJa.contains("HOURLY (24H):"))
        assertTrue(promptJa.contains("WEEKLY (7-DAY):"))
        assertTrue(promptJa.contains("12/22"))
        assertTrue(promptJa.contains("12/25"))
        assertTrue(promptJa.contains("Kikikuru Lv2"))
        assertTrue(promptJa.contains("JMA OFFICIAL OVERVIEW:"))
        assertTrue(promptJa.contains("ALERT DETAILS:"))
        assertTrue(promptJa.contains("MINUTELY RAIN CURVE:"))

        val promptEn = AiCoreWeatherSummaryEngine.buildWeatherPrompt(
            weather = weather,
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
            windSpeedUnit = WindSpeedUnit.MPH
        )
        assertTrue(promptEn.contains("English"))
        assertTrue(promptEn.contains("°F"))
        assertTrue(promptEn.contains("mph"))
    }

    @Test
    fun sanitizeSummaryText_stripsMarkdownAndRejectsTooShort() {
        assertNull(AiCoreWeatherSummaryEngine.sanitizeSummaryText("ok"))
        val sanitized = AiCoreWeatherSummaryEngine.sanitizeSummaryText(
            "SUMMARY: ## Summary\n- **Today** is sunny and __pleasant__.\n\nBring light layers."
        )
        assertNotNull(sanitized)
        assertFalse(sanitized!!.contains("**"))
        assertFalse(sanitized.contains("##"))
        assertFalse(sanitized.contains("__"))
        assertFalse(sanitized.startsWith("SUMMARY:"))
        assertTrue(sanitized.contains("Today is sunny and pleasant."))
    }

    @Test
    fun sanitizeChatReply_preservesParagraphsAndStripsMarkdown() {
        val raw = "Assistant: **今日は晴れ**です。\n\n午後から風が強まる見込みです。"
        val cleaned = AiCoreWeatherSummaryEngine.sanitizeChatReply(raw, finalize = true)
        assertNotNull(cleaned)
        assertFalse(cleaned!!.contains("**"))
        assertFalse(cleaned.startsWith("Assistant:"))
        assertTrue(cleaned.contains("\n\n"))
    }

    @Test
    fun accumulateStreamChunk_handlesBothDeltaAndCumulativeModes() {
        var text = ""
        text = AiCoreWeatherSummaryEngine.accumulateStreamChunk(text, "今日は")
        text = AiCoreWeatherSummaryEngine.accumulateStreamChunk(text, "晴れです。")
        assertEquals("今日は晴れです。", text)

        // 累積チャンクが来た場合も重複しないこと
        text = AiCoreWeatherSummaryEngine.accumulateStreamChunk(text, "今日は晴れです。夕方は涼しくなります。")
        assertEquals("今日は晴れです。夕方は涼しくなります。", text)
    }

    @Test
    fun aiSummarySource_onlyAllowsGeminiNano() {
        assertEquals(listOf(AiSummarySource.AICORE_GEMINI_NANO), AiSummarySource.entries)
    }

    @Test
    fun buildCacheKey_changesWhenWeatherLanguageOrAqiChanges() {
        val w1 = sampleWeather(tempC = 18)
        val w2 = sampleWeather(tempC = 22)
        val w3 = w1.copy(airQuality = w1.airQuality.copy(usAqi = 140))
        val k1 = AiCoreWeatherSummaryEngine.buildCacheKey(w1, AppLanguage.JAPANESE, TemperatureUnit.CELSIUS, WindSpeedUnit.MS)
        val k2 = AiCoreWeatherSummaryEngine.buildCacheKey(w2, AppLanguage.JAPANESE, TemperatureUnit.CELSIUS, WindSpeedUnit.MS)
        val k3 = AiCoreWeatherSummaryEngine.buildCacheKey(w1, AppLanguage.ENGLISH, TemperatureUnit.CELSIUS, WindSpeedUnit.MS)
        val k4 = AiCoreWeatherSummaryEngine.buildCacheKey(w3, AppLanguage.JAPANESE, TemperatureUnit.CELSIUS, WindSpeedUnit.MS)
        assertEquals(k1, AiCoreWeatherSummaryEngine.buildCacheKey(w1, AppLanguage.JAPANESE, TemperatureUnit.CELSIUS, WindSpeedUnit.MS))
        assertNotEquals(k1, k2)
        assertNotEquals(k1, k3)
        assertNotEquals(k1, k4)
    }

    @Test
    fun mapFeatureStatus_distinguishesSupportedAndUnsupportedDevices() {
        assertEquals(AiCoreDeviceSupport.AVAILABLE, AiCoreWeatherSummaryEngine.mapFeatureStatus(FeatureStatus.AVAILABLE))
        assertTrue(AiCoreWeatherSummaryEngine.mapFeatureStatus(FeatureStatus.AVAILABLE).isSupported)

        assertEquals(AiCoreDeviceSupport.DOWNLOADABLE, AiCoreWeatherSummaryEngine.mapFeatureStatus(FeatureStatus.DOWNLOADABLE))
        assertTrue(AiCoreWeatherSummaryEngine.mapFeatureStatus(FeatureStatus.DOWNLOADABLE).isSupported)

        assertEquals(AiCoreDeviceSupport.DOWNLOADING, AiCoreWeatherSummaryEngine.mapFeatureStatus(FeatureStatus.DOWNLOADING))
        assertTrue(AiCoreWeatherSummaryEngine.mapFeatureStatus(FeatureStatus.DOWNLOADING).isSupported)

        assertEquals(AiCoreDeviceSupport.UNAVAILABLE, AiCoreWeatherSummaryEngine.mapFeatureStatus(FeatureStatus.UNAVAILABLE))
        assertFalse(AiCoreWeatherSummaryEngine.mapFeatureStatus(FeatureStatus.UNAVAILABLE).isSupported)
        assertFalse(AiCoreWeatherSummaryEngine.mapFeatureStatus(-999).isSupported)
    }

    @Test
    fun buildWeatherPrompt_includesYesterdayTodayTomorrowAndSameHourDelta() {
        val base = sampleWeather(condition = WeatherCondition.RAIN, tempC = 9, maxC = 14, minC = 8, rainProb = 80)
        val enriched = base.copy(
            yesterdayWeather = YesterdayWeatherSummary(
                condition = WeatherCondition.CLEAR,
                maxTempC = 20,
                minTempC = 11,
                precipitationSumMm = 0.0,
                windSpeedMaxKmH = 22.0,
                sameHourTempC = 15
            )
        )
        val prompt = AiCoreWeatherSummaryEngine.buildWeatherPrompt(
            weather = enriched,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS
        )
        assertTrue(prompt.contains("YESTERDAY:"))
        assertTrue(prompt.contains("-6°C cooler"))
        assertTrue(prompt.contains("Same hour -6°C cooler"))
        assertTrue(prompt.contains("TOMORROW:"))
        assertTrue(prompt.contains("+5°C warmer"))

        val keyBase = AiCoreWeatherSummaryEngine.buildCacheKey(base, AppLanguage.JAPANESE, TemperatureUnit.CELSIUS, WindSpeedUnit.MS)
        val keyEnriched = AiCoreWeatherSummaryEngine.buildCacheKey(enriched, AppLanguage.JAPANESE, TemperatureUnit.CELSIUS, WindSpeedUnit.MS)
        assertNotEquals(keyBase, keyEnriched)
    }

    @Test
    fun selectChatPromptForBudget_maximizesDataUnderLargeLimitAndTrimsSafelyUnderTightLimit() = runTest {
        val weather = sampleWeather(rainProb = 75).copy(
            jmaOverviewText = "関東甲信地方は湿った空気の影響で雲が広がりやすく、夜遅くにかけて雨が降る見込みです。"
        )
        val longHistory = (1..8).flatMap { turn ->
            listOf(
                AiChatMessage(role = AiChatRole.USER, text = "質問$turn: 今日の天気や風はどうなりますか？詳しく教えてください。"),
                AiChatMessage(role = AiChatRole.ASSISTANT, text = "回答$turn: 今日は雲が多く、夕方から雨の確率が高くなります。風もやや強まります。")
            )
        }

        // 余裕のあるトークン予算（4096系端末）では FULL ティア＋豊富な履歴を維持
        val largeBundle = AiCoreWeatherSummaryEngine.selectChatPromptForBudget(
            weather = weather,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            initialSummary = "今日は夕方から雨の見込みです。",
            history = longHistory,
            userMessage = "火曜日の天気も教えて",
            maxInputTokens = 3500
        )
        assertEquals(ContextDetailTier.FULL, largeBundle.detailTier)
        assertEquals(12, largeBundle.includedHistoryCount)
        assertTrue(largeBundle.systemInstruction.contains("WEEKLY (7-DAY):"))
        assertTrue(largeBundle.systemInstruction.contains("JMA OFFICIAL OVERVIEW:"))

        // 厳しいトークン予算では自動的に履歴トリム→ティア降格して予算内に収める
        val tightBundle = AiCoreWeatherSummaryEngine.selectChatPromptForBudget(
            weather = weather,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            initialSummary = "今日は夕方から雨の見込みです。",
            history = longHistory,
            userMessage = "傘は必要？",
            maxInputTokens = 550
        )
        assertNotEquals(ContextDetailTier.FULL, tightBundle.detailTier)
        assertTrue(tightBundle.includedHistoryCount < 12)
        assertTrue(tightBundle.userTurnPrompt.contains("傘は必要？"))
    }

    @Test
    fun quickQuestionSuggestionsAndContextBadges_workAcrossAllLanguages() {
        val rainyAlertWeather = sampleWeather(condition = WeatherCondition.RAIN, rainProb = 85).copy(
            jmaWarnings = listOf("大雨注意報")
        )
        AppLanguage.entries.forEach { lang ->
            val questions = AiWeatherContextBuilder.buildQuickQuestionSuggestions(rainyAlertWeather, lang)
            assertTrue("Expected >= 4 suggestions for $lang", questions.size >= 4)
            assertTrue("Suggestions should be non-blank for $lang", questions.all { it.isNotBlank() })

            val badges = AiWeatherContextBuilder.buildContextCategories(
                weather = rainyAlertWeather,
                language = lang,
                temperatureUnit = TemperatureUnit.CELSIUS,
                windSpeedUnit = WindSpeedUnit.MS
            )
            assertTrue("Expected >= 6 context categories for $lang", badges.size >= 6)
            assertTrue(badges.any { it.id == "weekly" })
            assertTrue(badges.any { it.id == "aqi" })
            assertTrue(badges.any { it.id == "alerts" })
        }
    }

    @Test
    fun chatSessionStore_isolatesConversationsPerCity() {
        AiWeatherChatSessionStore.clearAll()
        val msgTokyo = listOf(AiChatMessage(role = AiChatRole.USER, text = "東京の傘は必要？"))
        val msgOsaka = listOf(AiChatMessage(role = AiChatRole.USER, text = "大阪の風は強い？"))

        AiWeatherChatSessionStore.saveMessages("tokyo", msgTokyo)
        AiWeatherChatSessionStore.saveMessages("osaka", msgOsaka)

        assertEquals(1, AiWeatherChatSessionStore.getMessages("tokyo").size)
        assertEquals("東京の傘は必要？", AiWeatherChatSessionStore.getMessages("tokyo").first().text)
        assertEquals("大阪の風は強い？", AiWeatherChatSessionStore.getMessages("osaka").first().text)

        AiWeatherChatSessionStore.clearCity("tokyo")
        assertTrue(AiWeatherChatSessionStore.getMessages("tokyo").isEmpty())
        assertEquals(1, AiWeatherChatSessionStore.getMessages("osaka").size)
        AiWeatherChatSessionStore.clearAll()
    }

    @Test
    fun otherLocationResolution_extractsCitiesAndInjectsIntoChatPrompt() {
        val tokyo = sampleWeather(cityId = "tokyo")
        val osaka = sampleWeather(cityId = "osaka", condition = WeatherCondition.RAIN, tempC = 12, maxC = 15, minC = 9, rainProb = 90)
            .copy(city = City(id = "osaka", name = "大阪", nameEn = "Osaka", country = "Japan", latitude = 34.69, longitude = 135.50))

        // 1. オフライン主要都市辞書からの自然文抽出（日本語・英語・誤爆防止）
        val jaHits = CitySearchEngine.findMentionedMasterCities("明日の大阪と札幌の天気はどう？", AppLanguage.JAPANESE, maxResults = 2)
        assertEquals(2, jaHits.size)
        assertTrue(jaHits.any { it.name == "大阪" || it.nameEn == "Osaka" })
        assertTrue(jaHits.any { it.name == "札幌" || it.nameEn == "Sapporo" })

        val enHits = CitySearchEngine.findMentionedMasterCities("How is London looking today?", AppLanguage.ENGLISH, maxResults = 2)
        assertTrue(enHits.any { it.nameEn.equals("London", ignoreCase = true) })

        val falsePositiveCheck = CitySearchEngine.findMentionedMasterCities("Is it nice weather today?", AppLanguage.ENGLISH, maxResults = 2)
        assertTrue("Generic 'nice weather' must not trigger Nice, France", falsePositiveCheck.isEmpty())

        // 2. 辞書外の地名候補抽出とストップワード除外
        val unmatchedJa = AiChatLocationResolver.extractUnmatchedPlaceCandidates("明日の箱根の天気と軽井沢の気温は？")
        assertTrue(unmatchedJa.contains("箱根"))
        assertTrue(unmatchedJa.contains("軽井沢"))

        val unmatchedEn = AiChatLocationResolver.extractUnmatchedPlaceCandidates("What is the weather in Reykjavik tomorrow?")
        assertTrue(unmatchedEn.any { it.equals("Reykjavik", ignoreCase = true) })

        val genericOnly = AiChatLocationResolver.extractUnmatchedPlaceCandidates("明日の天気と今週の雨は？")
        assertTrue("Generic time/weather words should not be treated as place names: $genericOnly", genericOnly.isEmpty())

        // 3. 保存済み都市マッチ（現在地は除外）
        val savedHits = AiChatLocationResolver.findMentionedSavedCities(
            userMessage = "東京より大阪の方が寒い？",
            currentCity = tokyo.city,
            savedCities = listOf(tokyo.city, osaka.city),
            language = AppLanguage.JAPANESE
        )
        assertEquals(1, savedHits.size)
        assertEquals("osaka", savedHits.first().id)

        // 4. 他地点コンテキストがチャットプロンプトへ正しく組み込まれること
        val bundle = AiCoreWeatherSummaryEngine.buildChatPromptBundle(
            weather = tokyo,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            initialSummary = "東京は晴れです。",
            history = emptyList(),
            userMessage = "大阪の天気はどう？",
            detailTier = ContextDetailTier.FULL,
            otherLocationWeathers = listOf(osaka)
        )
        assertTrue(bundle.systemInstruction.contains("PRIMARY LOCATION WEATHER DATA:"))
        assertTrue(bundle.systemInstruction.contains("OTHER REQUESTED LOCATION WEATHER DATA (大阪):"))
        assertTrue(bundle.systemInstruction.contains("Non-forecast compliance rule:"))
        assertTrue(bundle.systemInstruction.contains("12°C"))
        assertTrue(bundle.systemInstruction.contains("90%"))
    }

    @Test
    fun responseSourceLinks_prioritizeOtherCityAndMatchTopicDetailScreens() {
        val tokyo = sampleWeather(cityId = "tokyo")
        val osaka = sampleWeather(cityId = "osaka", condition = WeatherCondition.RAIN, tempC = 12, maxC = 15, minC = 9, rainProb = 90)
            .copy(
                city = City(id = "osaka", name = "大阪", nameEn = "Osaka", country = "Japan", latitude = 34.69, longitude = 135.50),
                dataSourceName = "JMA"
            )

        // 他都市＋雨の質問 -> 先頭に大阪へのジャンプリンク + 大阪指定の雨雲レーダー詳細リンク
        val linksRainOsaka = AiWeatherContextBuilder.buildResponseSourceLinks(
            primaryWeather = tokyo,
            otherLocationWeathers = listOf(osaka),
            userMessage = "大阪は雨降ってる？",
            assistantReply = "大阪は現在12°Cで雨が降っており、降水確率は90%です。",
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS
        )
        assertTrue(linksRainOsaka.first().target is AiChatSourceTarget.CityWeather)
        assertEquals("osaka", (linksRainOsaka.first().target as AiChatSourceTarget.CityWeather).city.id)
        assertTrue(linksRainOsaka.first().label.contains("大阪"))
        val radarLink = linksRainOsaka.firstOrNull { it.target is AiChatSourceTarget.RadarDetail }
        assertNotNull(radarLink)
        assertEquals("osaka", (radarLink!!.target as AiChatSourceTarget.RadarDetail).city?.id)

        // 気圧と空気質の質問 -> 気圧詳細 + 空気質詳細
        val linksHealth = AiWeatherContextBuilder.buildResponseSourceLinks(
            primaryWeather = tokyo,
            otherLocationWeathers = emptyList(),
            userMessage = "今の気圧と空気質は？",
            assistantReply = "気圧は1014hPa、AQIは36で良好です。",
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS
        )
        assertTrue(linksHealth.any { (it.target as? AiChatSourceTarget.BentoDetail)?.cardTypeName == "PRESSURE" })
        assertTrue(linksHealth.any { (it.target as? AiChatSourceTarget.BentoDetail)?.cardTypeName == "AQI" })

        // 出典表記が重複なく正規化・結合されること
        val attr = AiWeatherContextBuilder.buildProviderAttribution(tokyo, listOf(osaka), AppLanguage.JAPANESE)
        assertNotNull(attr)
        assertEquals("データ元: 気象庁 (JMA) · Open-Meteo", attr)
    }

    @Test
    fun responseSourceLinks_ignoreNegatedRainAndPrioritizeUserAskedTopics() {
        val tokyo = sampleWeather(cityId = "tokyo", condition = WeatherCondition.CLEAR, rainProb = 0)

        // 回答に「雨の心配はなく」「明日も晴れ」「午後も穏やか」が含まれても、
        // ユーザーが聞いた「気圧・湿度・風」が最優先で入り、雨雲レーダーは誤提示されないこと
        val links = AiWeatherContextBuilder.buildResponseSourceLinks(
            primaryWeather = tokyo,
            otherLocationWeathers = emptyList(),
            userMessage = "気圧・湿度・風の過ごしやすさは？",
            assistantReply = "今日は雨の心配はなく、午後も穏やかで、明日は晴れです。気圧は1014hPaで安定し、湿度52%、風も弱めです。",
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS
        )
        assertFalse(links.any { it.target is AiChatSourceTarget.RadarDetail })
        assertTrue(links.any { (it.target as? AiChatSourceTarget.BentoDetail)?.cardTypeName == "PRESSURE" })
        assertTrue(links.any { (it.target as? AiChatSourceTarget.BentoDetail)?.cardTypeName == "HUMIDITY" })
        assertTrue(links.any { it.target is AiChatSourceTarget.WindDetail })

        // 風邪・風景・適量などの誤一致で風詳細や降水量が出ないこと
        val falsePositiveLinks = AiWeatherContextBuilder.buildResponseSourceLinks(
            primaryWeather = tokyo,
            otherLocationWeathers = emptyList(),
            userMessage = "風邪をひかない服装は？",
            assistantReply = "雨の心配はありません。厚手の上着が適量です。",
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS
        )
        assertFalse(falsePositiveLinks.any { it.target is AiChatSourceTarget.WindDetail })
        assertFalse(falsePositiveLinks.any { it.target is AiChatSourceTarget.RadarDetail })
        assertFalse(falsePositiveLinks.any { (it.target as? AiChatSourceTarget.BentoDetail)?.cardTypeName == "PRECIPITATION" })
        assertEquals("COMFORT", (falsePositiveLinks.first().target as? AiChatSourceTarget.BentoDetail)?.cardTypeName)
    }

    @Test
    fun responseSourceLinks_resolveExactDayHourMoonAndIgnoreStaleCarriedOverCity() {
        val dailyList = listOf(
            DailyForecast("今日", "12/19", WeatherCondition.CLEAR, 5, 14, 10),
            DailyForecast("明日", "12/20", WeatherCondition.CLOUDY, 6, 15, 20),
            DailyForecast("月", "12/21", WeatherCondition.RAIN, 7, 13, 80),
            DailyForecast("火", "12/22", WeatherCondition.CLEAR, 4, 12, 10),
            DailyForecast("土", "12/26", WeatherCondition.CLEAR, 3, 11, 5),
            DailyForecast("日", "12/27", WeatherCondition.CLEAR, 2, 10, 5)
        )
        val hourlyList = (0..23).map { h ->
            HourlyForecast(
                hour = h,
                timeLabel = String.format("%02d:00", h),
                condition = WeatherCondition.CLEAR,
                tempC = 12,
                precipProb = 10,
                humidity = 50,
                windSpeedKmH = 10.0
            )
        }
        val tokyo = sampleWeather(cityId = "tokyo").copy(dailyForecast = dailyList, hourlyForecast = hourlyList)
        val osaka = sampleWeather(cityId = "osaka").copy(
            city = City(id = "osaka", name = "大阪", nameEn = "Osaka", country = "Japan", latitude = 34.69, longitude = 135.50)
        )

        // 明後日 -> index 2, 週末 -> index 4 (土), 日曜 -> index 5 (「今日」「明日」に誤一致しない), 日付指定 -> index 3 (12/22)
        assertEquals(2, AiWeatherContextBuilder.resolveTargetDayIndex("明後日の天気は？", "", dailyList))
        assertEquals(4, AiWeatherContextBuilder.resolveTargetDayIndex("週末は晴れる？", "", dailyList))
        assertEquals(5, AiWeatherContextBuilder.resolveTargetDayIndex("日曜日の天気は？", "", dailyList))
        assertEquals(3, AiWeatherContextBuilder.resolveTargetDayIndex("12月22日はどう？", "", dailyList))
        // ユーザーが「今日」を聞いたのに回答末尾に「明日」があっても day 0 を維持
        assertEquals(0, AiWeatherContextBuilder.resolveTargetDayIndex("今日の天気は？", "今日は晴れ、明日も晴れです。", dailyList))

        // 時刻指定 -> 午後3時 = 15, 18時 = 18
        assertEquals(15, AiWeatherContextBuilder.resolveTargetHour("午後3時は外出できる？", "", hourlyList))
        assertEquals(18, AiWeatherContextBuilder.resolveTargetHour("18時ごろの天気は？", "", hourlyList))

        // 月齢の質問 -> MOON_PHASE 詳細
        val moonLinks = AiWeatherContextBuilder.buildResponseSourceLinks(
            primaryWeather = tokyo,
            otherLocationWeathers = emptyList(),
            userMessage = "今夜は満月？月齢を教えて",
            assistantReply = "今夜はほぼ満月に近い月相です。",
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS
        )
        assertEquals("MOON_PHASE", (moonLinks.first().target as? AiChatSourceTarget.BentoDetail)?.cardTypeName)

        // 履歴引き継ぎ他都市（大阪）が今回の質問にも回答にも出てこない場合は大阪リンクを出さないこと
        val noStaleCityLinks = AiWeatherContextBuilder.buildResponseSourceLinks(
            primaryWeather = tokyo,
            otherLocationWeathers = listOf(osaka),
            userMessage = "今の体感に合う服装は？",
            assistantReply = "体感温度は10°Cなので厚手のコートがおすすめです。",
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            otherLocationsCarriedOver = true
        )
        assertFalse(noStaleCityLinks.any { it.target is AiChatSourceTarget.CityWeather })
    }

    @Test
    fun masterCityDetection_doesNotFalseMatchJapaneseProseWords() {
        val falsePositives = listOf(
            "外出するなら何時がいい？",
            "夜に気温がさがる？",
            "雲がふえる見込みは？",
            "パリッとした晴れになりますか？",
            "今日は大分寒いですか？",
            "強い日光に注意が必要？"
        )
        for (sentence in falsePositives) {
            val detected = CitySearchEngine.findMentionedMasterCities(sentence, AppLanguage.JAPANESE)
            assertTrue("Should not match city in '$sentence', but got $detected", detected.isEmpty())
        }

        // 正当な地名言及は引き続き検出されること
        assertTrue(CitySearchEngine.findMentionedMasterCities("奈良の天気は？", AppLanguage.JAPANESE).any { it.name == "奈良市" })
        assertTrue(CitySearchEngine.findMentionedMasterCities("佐賀は雨？", AppLanguage.JAPANESE).any { it.name == "佐賀市" })
        assertTrue(CitySearchEngine.findMentionedMasterCities("パリの天気は？", AppLanguage.JAPANESE).any { it.name == "パリ" })
        assertTrue(CitySearchEngine.findMentionedMasterCities("日光の天気は？", AppLanguage.JAPANESE).any { it.name == "日光市" })
        assertTrue(CitySearchEngine.findMentionedMasterCities("大分市の気温は？", AppLanguage.JAPANESE).any { it.name == "大分市" })
    }

    @Test
    fun homeAiSummaryVisibility_persistsAndResetsWithTabletLayout() {
        val repo = WeatherRepository()
        assertTrue(repo.isHomeAiSummaryVisible())
        repo.setHomeAiSummaryVisible(false)
        assertFalse(repo.isHomeAiSummaryVisible())

        repo.resetTabletDashboardLayout()
        assertTrue(repo.isHomeAiSummaryVisible())
    }

    @Test
    fun shouldShowLoadingTileForState_rendersImmediatelyOnlyForSupportedOrUnknownAiCoreDevices() {
        // AICore パッケージ非搭載端末ではロード中タイルを出さない
        assertFalse(AiCoreWeatherSummaryEngine.shouldShowLoadingTileForState(hasAiCorePackage = false, persistedSupport = null))
        assertFalse(AiCoreWeatherSummaryEngine.shouldShowLoadingTileForState(hasAiCorePackage = false, persistedSupport = AiCoreDeviceSupport.AVAILABLE))

        // AICore 導入済みでも UNAVAILABLE 実測済み端末ではロード中タイルを出さない
        assertFalse(AiCoreWeatherSummaryEngine.shouldShowLoadingTileForState(hasAiCorePackage = true, persistedSupport = AiCoreDeviceSupport.UNAVAILABLE))

        // 対応済みまたは未計測の AICore 導入端末ではフレーム 0 からロード中タイルを表示する
        assertTrue(AiCoreWeatherSummaryEngine.shouldShowLoadingTileForState(hasAiCorePackage = true, persistedSupport = AiCoreDeviceSupport.AVAILABLE))
        assertTrue(AiCoreWeatherSummaryEngine.shouldShowLoadingTileForState(hasAiCorePackage = true, persistedSupport = AiCoreDeviceSupport.DOWNLOADABLE))
        assertTrue(AiCoreWeatherSummaryEngine.shouldShowLoadingTileForState(hasAiCorePackage = true, persistedSupport = null))
    }

    @Test
    fun codeGenerationGuard_blocksCodeRequestsAndCodeOutputs() {
        assertTrue(AiCoreWeatherSummaryEngine.isCodeGenerationRequest("Pythonでハローワールドのコードを書いて"))
        assertTrue(AiCoreWeatherSummaryEngine.isCodeGenerationRequest("Write a JavaScript function to sort an array"))
        assertTrue(AiCoreWeatherSummaryEngine.isCodeGenerationRequest("SQLでテーブルを作るクエリを作成して"))
        assertFalse(AiCoreWeatherSummaryEngine.isCodeGenerationRequest("今日の天気と服装を教えて"))
        assertFalse(AiCoreWeatherSummaryEngine.isCodeGenerationRequest("Is it going to rain in London tonight?"))

        assertTrue(AiCoreWeatherSummaryEngine.containsCodeOutput("```python\nprint('hi')\n```"))
        assertTrue(AiCoreWeatherSummaryEngine.containsCodeOutput("def hello():\n    print('hi')"))
        assertFalse(AiCoreWeatherSummaryEngine.containsCodeOutput("今日は10°Cで冷え込むので、厚手のダウンコートとマフラーがおすすめです。"))
    }

    @Test
    fun clothingTierGuidance_recommendsHeavyWinterGearWhenColdAndLightInSummer() {
        val freezing = sampleWeather(tempC = 3, maxC = 6, minC = 0, windKmH = 15.0).copy(feelsLikeC = 1)
        val winter = sampleWeather(tempC = 9, maxC = 12, minC = 4, windKmH = 12.0).copy(feelsLikeC = 7)
        val chilly = sampleWeather(tempC = 13, maxC = 15, minC = 8, windKmH = 8.0).copy(feelsLikeC = 12)
        val summer = sampleWeather(tempC = 28, maxC = 31, minC = 23, windKmH = 6.0).copy(feelsLikeC = 30)

        val freezingGuide = AiCoreWeatherSummaryEngine.buildClothingTierGuidance(freezing)
        assertFalse(freezingGuide.contains("FULL WINTER HEAVY GEAR REQUIRED"))
        assertTrue(freezingGuide.contains("heavy down jacket"))
        assertTrue(freezingGuide.contains("scarf"))
        assertTrue(freezingGuide.contains("gloves"))

        val winterGuide = AiCoreWeatherSummaryEngine.buildClothingTierGuidance(winter)
        assertFalse(winterGuide.contains("COLD WINTER LAYERING"))
        assertTrue(winterGuide.contains("down jacket"))

        val chillyGuide = AiCoreWeatherSummaryEngine.buildClothingTierGuidance(chilly)
        assertFalse(chillyGuide.contains("VERY CHILLY"))
        assertTrue(chillyGuide.contains("winter coat"))

        val summerGuide = AiCoreWeatherSummaryEngine.buildClothingTierGuidance(summer)
        assertFalse(summerGuide.contains("WARM/SUMMER"))
        assertTrue(summerGuide.contains("light and breathable"))
    }

    @Test
    fun sanitizeChatReply_stripsLeakedInternalPromptDirectives() {
        val leaked = "服装についてですが、現在の気温は低いため、FULL WINTER HEAVY GEAR REQUIRED (完全な冬の防寒装備が必要)の推奨に基づき、厚手のダウンジャケットや防寒着、重ね着、帽子、手袋、暖かい靴下などを準備してください。"
        val cleaned = AiCoreWeatherSummaryEngine.sanitizeChatReply(leaked, finalize = true)
        assertNotNull(cleaned)
        assertFalse(cleaned!!.contains("FULL WINTER HEAVY GEAR REQUIRED"))
        assertFalse(cleaned.contains("完全な冬の防寒装備が必要"))
        assertFalse(cleaned.contains("推奨に基づき"))
        assertTrue(cleaned.contains("厚手のダウンジャケット"))
    }

    @Test
    fun buildProviderAttribution_stripsDuplicatePrefixAndLocalizesAcrossLanguages() {
        val jmaWeather = sampleWeather().copy(dataSourceName = "気象データ提供元: 気象庁 (JMA)")
        val usWeather = sampleWeather(cityId = "nyc").copy(dataSourceName = "気象データ提供元: NOAA ＆ Open-Meteo")

        val jaAttr = AiWeatherContextBuilder.buildProviderAttribution(jmaWeather, emptyList(), AppLanguage.JAPANESE)
        assertEquals("データ元: 気象庁 (JMA)", jaAttr)

        val enAttr = AiWeatherContextBuilder.buildProviderAttribution(jmaWeather, emptyList(), AppLanguage.ENGLISH)
        assertEquals("Source: JMA", enAttr)

        val combinedEn = AiWeatherContextBuilder.buildProviderAttribution(jmaWeather, listOf(usWeather), AppLanguage.ENGLISH)
        assertEquals("Source: JMA · NOAA · Open-Meteo", combinedEn)

        val koAttr = AiWeatherContextBuilder.buildProviderAttribution(jmaWeather, emptyList(), AppLanguage.KOREAN)
        assertEquals("출처: 일본 기상청 (JMA)", koAttr)
    }

    @Test
    fun foreignScriptGuard_detectsAndStripsKoreanAndIndicInJapaneseMode() {
        assertTrue(AiCoreWeatherSummaryEngine.containsUnexpectedForeignScript("今日は晴れです。춥습니다", AppLanguage.JAPANESE))
        assertTrue(AiCoreWeatherSummaryEngine.containsUnexpectedForeignScript("今日はमौसम晴れです。", AppLanguage.JAPANESE))
        assertFalse(AiCoreWeatherSummaryEngine.containsUnexpectedForeignScript("今日は10°Cで晴れ、夜は冷え込みます。", AppLanguage.JAPANESE))

        val cleaned = AiCoreWeatherSummaryEngine.stripUnexpectedForeignScript(
            "今日は晴れです。춥습니다 मौसम 厚手のコートがおすすめです。",
            AppLanguage.JAPANESE
        )
        assertFalse(cleaned.contains("今日は晴れです。춥습니다"))
        assertTrue(cleaned.contains("今日は晴れです。"))
        assertTrue(cleaned.contains("厚手のコートがおすすめです。"))
    }

    @Test
    fun buildWeatherPrompt_andCacheKey_enforceNonForecastCompliance() {
        val weather = sampleWeather()
        val key = AiCoreWeatherSummaryEngine.buildCacheKey(
            weather = weather,
            language = AppLanguage.JAPANESE,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS
        )
        assertTrue("Cache key must use brief4 version suffix", key.endsWith("|brief4"))
        assertFalse(key.endsWith("|brief3"))

        val prompt = AiCoreWeatherSummaryEngine.buildWeatherPrompt(
            weather = weather,
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS
        )
        assertFalse("Prompt must not roleplay as meteorologist", prompt.contains("meteorologist", ignoreCase = true))
        assertTrue(prompt.contains("weather summary assistant"))
        assertTrue(prompt.contains("Non-forecast compliance rule:"))
        assertTrue(prompt.contains("Never guess or invent missing numbers"))

        val chatBundle = AiCoreWeatherSummaryEngine.buildChatPromptBundle(
            weather = weather,
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.MS,
            initialSummary = null,
            history = emptyList(),
            userMessage = "What is the UV index?"
        )
        assertTrue(chatBundle.systemInstruction.contains("Non-forecast compliance rule:"))
        assertTrue(chatBundle.systemInstruction.contains("NEVER guess missing numerical values"))
    }

    @Test
    fun weatherSummaryAndChatUiCopy_containsZeroAiTokensAcrossAll11Languages() {
        val weather = sampleWeather().copy(dataSourceName = "気象データ提供元: 気象庁 (JMA) ＆ Open-Meteo")
        val forbiddenWordRegex = Regex("\\b(ai|ia|ии)\\b", RegexOption.IGNORE_CASE)

        fun assertNoAiTokens(label: String, text: String) {
            assertFalse("$label must not contain 'AI': $text", text.contains("AI"))
            assertFalse("$label must not contain 'IA': $text", text.contains("IA"))
            assertFalse("$label must not contain 'ИИ': $text", text.contains("ИИ"))
            assertFalse("$label must not contain standalone AI/IA/ИИ word: $text", forbiddenWordRegex.containsMatchIn(text))
        }

        assertEquals(11, AppLanguage.entries.size)
        AppLanguage.entries.forEach { lang ->
            assertNoAiTokens("aiSummaryTitle($lang)", aiSummaryTitle(lang))
            assertNoAiTokens("aiChatSheetTitle($lang)", aiChatSheetTitle(lang))
            assertNoAiTokens("aiChatInputPlaceholder($lang)", aiChatInputPlaceholder(lang))
            assertNoAiTokens("aiChatWelcomeHint($lang)", aiChatWelcomeHint(lang))
            assertNoAiTokens("aiChatDataNotice($lang)", aiChatDataNotice(lang))
            assertNoAiTokens("aiChatThinkingText($lang)", aiChatThinkingText(lang))
            assertNoAiTokens("aiChatRetryText($lang)", aiChatRetryText(lang))
            assertNoAiTokens("aiChatClearDesc($lang)", aiChatClearDesc(lang))
            assertNoAiTokens("aiChatCloseDesc($lang)", aiChatCloseDesc(lang))
            assertNoAiTokens("aiChatSendDesc($lang)", aiChatSendDesc(lang))
            assertNoAiTokens("aiChatStopDesc($lang)", aiChatStopDesc(lang))

            AiChatFailureReason.entries.forEach { reason ->
                assertNoAiTokens("aiChatFailureText($reason,$lang)", aiChatFailureText(reason, lang))
            }

            AiWeatherContextBuilder.buildQuickQuestionSuggestions(weather, lang).forEach { q ->
                assertNoAiTokens("quickQuestion($lang)", q)
            }
            AiWeatherContextBuilder.buildContextCategories(
                weather = weather,
                language = lang,
                temperatureUnit = TemperatureUnit.CELSIUS,
                windSpeedUnit = WindSpeedUnit.MS
            ).forEach { badge ->
                assertNoAiTokens("contextCategory(${badge.id},$lang)", badge.label)
            }
            AiWeatherContextBuilder.buildProviderAttribution(weather, emptyList(), lang)?.let { attr ->
                assertNoAiTokens("providerAttribution($lang)", attr)
            }
        }
    }

    @Test
    fun isWeatherDataReply_omitsSourceAttributionForNonWeatherChatReplies() {
        val tokyo = sampleWeather(cityId = "tokyo")

        // 挨拶・お礼・範囲外のお断りなど天気データに言及していない返信は false ＆ ソースリンク空
        val nonWeatherReplies = listOf(
            "こんにちは！何かお手伝いできることはありますか？",
            "どういたしまして！また天気に関することであればお気軽にどうぞ。",
            "申し訳ありませんが、料理のレシピについてはお答えできません。",
            "Hello! Feel free to ask me anything about the weather.",
            "Sorry, I can only help with weather questions."
        )
        nonWeatherReplies.forEach { reply ->
            assertFalse("Expected non-weather reply to return false: $reply", AiWeatherContextBuilder.isWeatherDataReply(reply))
            val links = AiWeatherContextBuilder.buildResponseSourceLinks(
                primaryWeather = tokyo,
                otherLocationWeathers = emptyList(),
                userMessage = "こんにちは",
                assistantReply = reply,
                language = AppLanguage.JAPANESE,
                temperatureUnit = TemperatureUnit.CELSIUS
            )
            assertTrue("Expected no source links for non-weather reply: $reply", links.isEmpty())
        }

        // 実際の気象データ・服装アドバイスを含む返信は true
        val weatherReplies = listOf(
            "現在の気温は10°Cで快晴です。夕方以降は冷え込む見込みです。",
            "降水確率は80%で、17時頃に雨が降る見込みです。",
            "体感温度が低いため厚手のコートとマフラーがおすすめです。",
            "It is currently 15°C and partly cloudy with light breeze."
        )
        weatherReplies.forEach { reply ->
            assertTrue("Expected weather reply to return true: $reply", AiWeatherContextBuilder.isWeatherDataReply(reply))
        }
    }
}
