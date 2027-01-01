package io.github.nemynew.expressiveweather.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class JmaWeatherParserAccuracyTest {

    private val jst = TimeZone.getTimeZone("Asia/Tokyo")
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply {
        timeZone = jst
    }

    @Test
    fun testDiurnalCurvePeaksAt14AndBottomsAt05() {
        val f05 = JmaWeatherParser.computeDiurnalFraction(5)
        val f14 = JmaWeatherParser.computeDiurnalFraction(14)
        val f16 = JmaWeatherParser.computeDiurnalFraction(16)
        val f20 = JmaWeatherParser.computeDiurnalFraction(20)
        val f23 = JmaWeatherParser.computeDiurnalFraction(23)

        assertEquals(0.0, f05, 0.001)
        assertEquals(1.0, f14, 0.001)
        assertTrue("16時は20時より高い気温係数であるべき", f16 > f20)
        assertTrue("20時は23時より高い気温係数であるべき", f20 > f23)
    }

    @Test
    fun testJapanNowcastUsesJmaMinutelySeriesWhileBlockingOpenMeteo() {
        val nowMillis = isoFormat.parse("2026-11-19T16:00")!!.time

        // 1. 日本設定で Open-Meteo 側だけ雨を渡しても完全に遮断されること
        val blockedOpenMeteo = PrecipitationAnalyzer.analyze(
            currentPrecipMm = 0.0,
            currentCondition = WeatherCondition.CLOUDY,
            minutelyTimes = listOf("2026-11-19T16:00", "2026-11-19T16:15", "2026-11-19T16:30"),
            minutelyPrecips = listOf(0.0, 3.0, 5.0),
            minutelyCodes = listOf(3, 61, 63),
            hourlyForecast = emptyList(),
            nowMillis = nowMillis,
            country = "日本",
            latitude = 35.90,
            longitude = 139.59,
            jmaMinutelySeries = null
        )
        assertEquals(RainStatus.DRY, blockedOpenMeteo.status)

        // 2. JMA 高解像度降水ナウキャスト (hrpns) の5分刻み時系列を渡せば RAIN_APPROACHING を検出すること
        val jmaSeries = listOf(
            nowMillis to 0.0,
            (nowMillis + 5 * 60_000L) to 0.0,
            (nowMillis + 10 * 60_000L) to 2.5,
            (nowMillis + 15 * 60_000L) to 7.5,
            (nowMillis + 20 * 60_000L) to 7.5
        )
        val jmaDetected = PrecipitationAnalyzer.analyze(
            currentPrecipMm = 0.0,
            currentCondition = WeatherCondition.CLOUDY,
            minutelyTimes = null,
            minutelyPrecips = null,
            minutelyCodes = null,
            hourlyForecast = emptyList(),
            nowMillis = nowMillis,
            country = "日本",
            latitude = 35.90,
            longitude = 139.59,
            jmaMinutelySeries = jmaSeries
        )
        assertEquals(RainStatus.RAIN_APPROACHING, jmaDetected.status)
        assertTrue(jmaDetected.isLiveActive)
        assertEquals(10, jmaDetected.minutesRemaining)
    }

    @Test
    fun testPop50RainForecastTriggersApproaching() {
        val nowMillis = isoFormat.parse("2026-11-19T16:00")!!.time
        val hourly = listOf(
            HourlyForecast("現在", 16, 15, WeatherCondition.CLOUDY, 20, 60, 5.0, 7, false, 0.0),
            HourlyForecast("17:00", 17, 15, WeatherCondition.CLOUDY, 30, 65, 5.0, 8, false, 0.0),
            HourlyForecast("18:00", 18, 14, WeatherCondition.RAIN, 55, 75, 6.0, 9, false, 0.0),
            HourlyForecast("19:00", 19, 13, WeatherCondition.RAIN, 60, 80, 6.0, 9, false, 0.0)
        )

        val nowcast = PrecipitationAnalyzer.analyze(
            currentPrecipMm = 0.0,
            currentCondition = WeatherCondition.CLOUDY,
            minutelyTimes = null,
            minutelyPrecips = null,
            minutelyCodes = null,
            hourlyForecast = hourly,
            nowMillis = nowMillis,
            country = "日本"
        )

        assertEquals(RainStatus.RAIN_APPROACHING, nowcast.status)
        assertTrue(nowcast.minutelyPoints.any { it.precipMm >= PrecipitationAnalyzer.THRESHOLD_RAIN_START })
    }

    @Test
    fun testMergeWithKikikuruTileRiskUpgradesLevelAndFlags() {
        val base = MunicipalityAlertInfo(
            municipalityCode = "1110000",
            municipalityName = "さいたま市",
            prefectureCode = "110000",
            prefectureName = "埼玉県",
            alertLevel = AlertLevel.LEVEL_0
        )

        val risk = JmaPointKikikuruRisk(
            landslideLevel = 3,
            inundationLevel = 2,
            floodLevel = 0,
            sampledAtMillis = 123456789L
        )

        val merged = JmaAlertRepository.mergeWithKikikuruTileRisk(base, risk)
        assertEquals(AlertLevel.LEVEL_3, merged.alertLevel)
        assertTrue(merged.disasterFlags.landslide)
        assertTrue(merged.disasterFlags.inundation)
        assertTrue(merged.disasterFlags.heavyRain)
        assertEquals(DisasterType.LANDSLIDE, merged.targetDisasterPrimary)
        assertEquals(
            AlertLevel.LEVEL_3,
            merged.disasterDetails.first { it.disasterType == DisasterType.LANDSLIDE }.alertLevel
        )
        assertEquals(
            AlertLevel.LEVEL_2,
            merged.disasterDetails.first { it.disasterType == DisasterType.INUNDATION }.alertLevel
        )
    }

    @Test
    fun testRasrfShortRangeForecastPopulatesTier2WithoutHourlyRain() {
        val nowMillis = isoFormat.parse("2026-11-19T16:00")!!.time
        // 0..60分 (hrpns) は 0.0mm、2〜4時間先 (rasrf) で 2.5mm〜7.5mm の雨域を検出
        val combinedJmaSeries = listOf(
            nowMillis to 0.0,
            (nowMillis + 30 * 60_000L) to 0.0,
            (nowMillis + 60 * 60_000L) to 0.0,
            (nowMillis + 120 * 60_000L) to 2.5,
            (nowMillis + 180 * 60_000L) to 7.5,
            (nowMillis + 240 * 60_000L) to 2.5
        )
        // 粗い時間予報は曇り・PoP 20% のまま
        val cloudyHourly = listOf(
            HourlyForecast("現在", 16, 15, WeatherCondition.CLOUDY, 20, 60, 4.0, 7, true, 0.0),
            HourlyForecast("17:00", 17, 15, WeatherCondition.CLOUDY, 20, 62, 4.0, 7, false, 0.0),
            HourlyForecast("18:00", 18, 14, WeatherCondition.CLOUDY, 20, 65, 4.0, 7, false, 0.0)
        )

        val nowcast = PrecipitationAnalyzer.analyze(
            currentPrecipMm = 0.0,
            currentCondition = WeatherCondition.CLOUDY,
            minutelyTimes = null,
            minutelyPrecips = null,
            minutelyCodes = null,
            hourlyForecast = cloudyHourly,
            nowMillis = nowMillis,
            country = "日本",
            latitude = 35.90,
            longitude = 139.59,
            jmaMinutelySeries = combinedJmaSeries
        )

        assertTrue("rasrf の 1〜6時間先雨域により DRY 以外になるべき", nowcast.status != RainStatus.DRY)
        assertTrue(
            "Tier2 (2〜4時間後) に 2.5mm/h 以上の点が存在するべき",
            nowcast.minutelyPoints.any { it.precipMm >= 2.5 }
        )
    }

    @Test
    fun testHrpnsTailBridgesSmoothlyPast60Minutes() {
        val nowMillis = isoFormat.parse("2026-11-19T16:00")!!.time
        // rasrf が欠損し hrpns (+60m = 3.0mm/h) までしか取れなかったケース
        val hrpnsOnly = listOf(
            nowMillis to 0.0,
            (nowMillis + 50 * 60_000L) to 1.5,
            (nowMillis + 60 * 60_000L) to 3.0
        )
        val hourly = listOf(
            HourlyForecast("現在", 16, 15, WeatherCondition.CLOUDY, 20, 60, 4.0, 7, true, 0.0),
            HourlyForecast("17:00", 17, 15, WeatherCondition.CLOUDY, 30, 65, 4.0, 8, false, 0.0),
            HourlyForecast("18:00", 18, 14, WeatherCondition.CLOUDY, 20, 65, 4.0, 7, false, 0.0)
        )

        val nowcast = PrecipitationAnalyzer.analyze(
            currentPrecipMm = 0.0,
            currentCondition = WeatherCondition.CLOUDY,
            minutelyTimes = null,
            minutelyPrecips = null,
            minutelyCodes = null,
            hourlyForecast = hourly,
            nowMillis = nowMillis,
            country = "日本",
            jmaMinutelySeries = hrpnsOnly
        )

        val frame70m = nowcast.minutelyPoints.firstOrNull {
            kotlin.math.abs(it.timestampMillis - (nowMillis + 70 * 60_000L)) <= 2 * 60_000L
        }
        assertTrue(
            "+70分フレームが+60分の 3.0mm/h から滑らかに補間接続されるべき (actual=${frame70m?.precipMm})",
            (frame70m?.precipMm ?: 0.0) >= 2.0
        )
    }

    @Test
    fun testCurrentConditionDoesNotShowRainWhenLiveObservationsAreDry() {
        // 東京の実例: 11時台、予報「くもり 昼過ぎ から 夕方 雨」(code=203)、12時以降PoP=70%、実測0.0mm
        val dryTokyo = JmaWeatherParser.resolveCondition(
            codeStr = "203",
            weatherText = "くもり 昼過ぎ から 夕方 雨",
            hourOfDay = 11,
            pop = 70,
            isDay = true,
            isCurrent = true,
            observedPrecipMm = 0.0,
            nowcastPrecipMm = 0.0,
            hasObservedPrecipData = true
        )
        assertEquals(WeatherCondition.CLOUDY, dryTokyo)

        // ナウキャスト < 1mm/h (0.5mm/h の薄い水色/霧雨未満) かつ AMeDAS 0.0mm でも雨にしない
        val dryMist = JmaWeatherParser.resolveCondition(
            codeStr = "203",
            weatherText = "くもり 昼過ぎ から 夕方 雨",
            hourOfDay = 13,
            pop = 70,
            isDay = true,
            isCurrent = true,
            observedPrecipMm = 0.0,
            nowcastPrecipMm = 0.5,
            hasObservedPrecipData = true
        )
        assertEquals(WeatherCondition.CLOUDY, dryMist)

        // 300系 (雨ベース) でも現在実測が完全に乾いていれば曇りとする
        val dryBeforeRainOn313 = JmaWeatherParser.resolveCondition(
            codeStr = "313",
            weatherText = "雨 夕方 から くもり",
            hourOfDay = 11,
            pop = 80,
            isDay = true,
            isCurrent = true,
            observedPrecipMm = 0.0,
            nowcastPrecipMm = 0.0,
            hasObservedPrecipData = true
        )
        assertEquals(WeatherCondition.CLOUDY, dryBeforeRainOn313)
    }

    @Test
    fun testCurrentConditionShowsRainWhenLiveRadarOrAmedasDetectsRain() {
        // 離れたAMeDASが 0.0mm でも、現在地ナウキャストが 2.5mm/h なら雨
        val radarRain = JmaWeatherParser.resolveCondition(
            codeStr = "203",
            weatherText = "くもり 昼過ぎ から 夕方 雨",
            hourOfDay = 13,
            pop = 70,
            isDay = true,
            isCurrent = true,
            observedPrecipMm = 0.0,
            nowcastPrecipMm = 2.5,
            hasObservedPrecipData = true
        )
        assertEquals(WeatherCondition.RAIN, radarRain)

        // AMeDAS 10分値で降水あり (0.5mm/10分 -> 3.0mm/h) ならレーダー未取得でも雨
        val amedasRain = JmaWeatherParser.resolveCondition(
            codeStr = "203",
            weatherText = "くもり 昼過ぎ から 夕方 雨",
            hourOfDay = 13,
            pop = 70,
            isDay = true,
            isCurrent = true,
            observedPrecipMm = 3.0,
            nowcastPrecipMm = null,
            hasObservedPrecipData = true
        )
        assertEquals(WeatherCondition.RAIN, amedasRain)

        // 10mm/h 以上なら強い雨
        val heavyRain = JmaWeatherParser.resolveCondition(
            codeStr = "300",
            weatherText = "雨",
            hourOfDay = 14,
            pop = 90,
            isDay = true,
            isCurrent = true,
            observedPrecipMm = 0.0,
            nowcastPrecipMm = 15.0,
            hasObservedPrecipData = true
        )
        assertEquals(WeatherCondition.HEAVY_RAIN, heavyRain)
    }

    @Test
    fun testForecastOnlyFallbackRespectsSpacedJmaTimeKeywords() {
        // 実況未取得時でも「昼過ぎ から 夕方 雨」「夕方 から 雨」「夕方 一時 雨」の11時台は雨にしない
        assertEquals(
            WeatherCondition.CLOUDY,
            JmaWeatherParser.resolveCondition(
                codeStr = "203",
                weatherText = "くもり 昼過ぎ から 夕方 雨",
                hourOfDay = 11,
                pop = 70,
                isDay = true,
                isCurrent = false
            )
        )
        assertEquals(
            WeatherCondition.RAIN,
            JmaWeatherParser.resolveCondition(
                codeStr = "203",
                weatherText = "くもり 昼過ぎ から 夕方 雨",
                hourOfDay = 14,
                pop = 70,
                isDay = true,
                isCurrent = false
            )
        )
        assertEquals(
            WeatherCondition.CLOUDY,
            JmaWeatherParser.resolveCondition(
                codeStr = "214",
                weatherText = "くもり 夕方 から 雨",
                hourOfDay = 11,
                pop = 80,
                isDay = true,
                isCurrent = false
            )
        )
        assertEquals(
            WeatherCondition.RAIN,
            JmaWeatherParser.resolveCondition(
                codeStr = "214",
                weatherText = "くもり 夕方 から 雨",
                hourOfDay = 16,
                pop = 80,
                isDay = true,
                isCurrent = false
            )
        )
        assertEquals(
            WeatherCondition.FEW_CLOUDS,
            JmaWeatherParser.resolveCondition(
                codeStr = "202",
                weatherText = "くもり 後 晴れ 夕方 一時 雨",
                hourOfDay = 11,
                pop = 50,
                isDay = true,
                isCurrent = false
            )
        )

        // 未来時間帯でも短時間予報 (nowcastPrecipMm) がある場合はそちらと整合させる
        assertEquals(
            WeatherCondition.CLOUDY,
            JmaWeatherParser.resolveCondition(
                codeStr = "203",
                weatherText = "くもり 昼過ぎ から 夕方 雨",
                hourOfDay = 13,
                pop = 70,
                isDay = true,
                isCurrent = false,
                nowcastPrecipMm = 0.0
            )
        )
        assertEquals(
            WeatherCondition.RAIN,
            JmaWeatherParser.resolveCondition(
                codeStr = "203",
                weatherText = "くもり 昼過ぎ から 夕方 雨",
                hourOfDay = 13,
                pop = 70,
                isDay = true,
                isCurrent = false,
                nowcastPrecipMm = 2.5
            )
        )
    }

    @Test
    fun testParseIncludesOpenMeteoAttributionOnlyWhenSupplementProvided() {
        val tokyo = City("tokyo", "東京", "Tokyo", "日本", 35.6895, 139.6917)
        val muni = JmaMunicipality("1310100", "131016", "千代田区", "ちよだく", "130000", "東京都", "東京都")

        val jmaOnly = JmaWeatherParser.parse(
            city = tokyo,
            forecastArray = JSONArray(),
            amedasJson = null,
            overviewJson = null,
            warningJson = null,
            supplementaryAqiJson = null,
            supplementaryHighResJson = null,
            resolvedMunicipality = muni
        )
        assertEquals("気象データ提供元: 気象庁 (JMA)", jmaOnly.dataSourceName)
        assertFalse(jmaOnly.dataSourceName.contains("Open-Meteo"))

        val withAqiSupplement = JmaWeatherParser.parse(
            city = tokyo,
            forecastArray = JSONArray(),
            amedasJson = null,
            overviewJson = null,
            warningJson = null,
            supplementaryAqiJson = JSONObject(),
            supplementaryHighResJson = null,
            resolvedMunicipality = muni
        )
        assertEquals("気象データ提供元: 気象庁 (JMA) ＆ Open-Meteo", withAqiSupplement.dataSourceName)

        val withHighResSupplement = JmaWeatherParser.parse(
            city = tokyo,
            forecastArray = JSONArray(),
            amedasJson = null,
            overviewJson = null,
            warningJson = null,
            supplementaryAqiJson = null,
            supplementaryHighResJson = JSONObject(),
            resolvedMunicipality = muni
        )
        assertEquals("気象データ提供元: 気象庁 (JMA) ＆ Open-Meteo", withHighResSupplement.dataSourceName)
    }

    @Test
    fun testResolveCurrentVisibilityKmUsesOpenMeteoAndHandlesEdgeCases() {
        val cal = Calendar.getInstance(jst).apply {
            timeInMillis = isoFormat.parse("2026-12-31T20:15")!!.time
        }

        // 1. 現在時刻の hourly.visibility (m) を小数1桁の km へ変換
        assertEquals(
            41.2,
            JmaWeatherParser.resolveCurrentVisibilityKm(
                hourlyVisibilityMetersByKey = mapOf("2026-12-31T20" to 41240.0),
                currentVisibilityMeters = null,
                currentCal = cal,
                timeZone = jst
            ),
            0.001
        )
        assertEquals(
            1.6,
            JmaWeatherParser.resolveCurrentVisibilityKm(
                hourlyVisibilityMetersByKey = mapOf("2026-12-31T20" to 1600.0),
                currentVisibilityMeters = null,
                currentCal = cal,
                timeZone = jst
            ),
            0.001
        )

        // 2. 極小視程は 0.1km に下限クランプ
        assertEquals(
            0.1,
            JmaWeatherParser.resolveCurrentVisibilityKm(
                hourlyVisibilityMetersByKey = mapOf("2026-12-31T20" to 40.0),
                currentVisibilityMeters = null,
                currentCal = cal,
                timeZone = jst
            ),
            0.001
        )

        // 3. 現在時刻スロット欠測時は前後1時間から補完
        assertEquals(
            5.4,
            JmaWeatherParser.resolveCurrentVisibilityKm(
                hourlyVisibilityMetersByKey = mapOf("2026-12-31T19" to 5400.0),
                currentVisibilityMeters = null,
                currentCal = cal,
                timeZone = jst
            ),
            0.001
        )

        // 4. 補完データが無い場合はフォールバック 20.0km
        assertEquals(
            20.0,
            JmaWeatherParser.resolveCurrentVisibilityKm(
                hourlyVisibilityMetersByKey = emptyMap(),
                currentVisibilityMeters = null,
                currentCal = cal,
                timeZone = jst
            ),
            0.001
        )
    }

    @Test
    fun testResolveCurrentVisibilityKmPrefersDirectCurrentAndRejectsInvalidValues() {
        val cal = Calendar.getInstance(jst).apply {
            timeInMillis = isoFormat.parse("2026-12-31T20:15")!!.time
        }

        // direct current.visibility が有効なら最優先で採用
        assertEquals(
            8.4,
            JmaWeatherParser.resolveCurrentVisibilityKm(
                hourlyVisibilityMetersByKey = mapOf("2026-12-31T20" to 15000.0),
                currentVisibilityMeters = 8360.0,
                currentCal = cal,
                timeZone = jst
            ),
            0.001
        )

        // NaN / 0 / 負値は無視して +1h の有効スロットへフォールバック
        assertEquals(
            3.5,
            JmaWeatherParser.resolveCurrentVisibilityKm(
                hourlyVisibilityMetersByKey = mapOf(
                    "2026-12-31T20" to 0.0,
                    "2026-12-31T21" to 3460.0
                ),
                currentVisibilityMeters = Double.NaN,
                currentCal = cal,
                timeZone = jst
            ),
            0.001
        )
    }

    @Test
    fun testResolveDailyWindMaxReturnsDistinctValuesPerDayInsteadOfCurrentWind() {
        val dailyWindMap = mapOf(
            "2026-12-31" to 12.0,
            "2027-01-01" to 28.5,
            "2027-01-02" to 7.2
        )
        val dailyGustMap = mapOf(
            "2026-12-31" to 21.0,
            "2027-01-01" to 46.0,
            "2027-01-02" to 14.0
        )

        val (d0Speed, d0Gust) = JmaWeatherParser.resolveDailyWindMax(
            dateKey = "2026-12-31",
            dailyWindMaxByDate = dailyWindMap,
            dailyWindGustMaxByDate = dailyGustMap,
            fallbackWindSpeedKmH = 10.0,
            fallbackWindGustsKmH = 14.0,
            isToday = true,
            currentObservedWindKmH = 15.0,
            currentObservedGustKmH = 22.0
        )
        assertEquals(15.0, d0Speed, 0.001)
        assertEquals(22.0, d0Gust, 0.001)

        val (d1Speed, d1Gust) = JmaWeatherParser.resolveDailyWindMax(
            dateKey = "2027-01-01",
            dailyWindMaxByDate = dailyWindMap,
            dailyWindGustMaxByDate = dailyGustMap,
            fallbackWindSpeedKmH = 10.0,
            fallbackWindGustsKmH = 14.0
        )
        assertEquals(28.5, d1Speed, 0.001)
        assertEquals(46.0, d1Gust, 0.001)

        val (d2Speed, d2Gust) = JmaWeatherParser.resolveDailyWindMax(
            dateKey = "2027-01-02",
            dailyWindMaxByDate = dailyWindMap,
            dailyWindGustMaxByDate = dailyGustMap,
            fallbackWindSpeedKmH = 10.0,
            fallbackWindGustsKmH = 14.0
        )
        assertEquals(7.2, d2Speed, 0.001)
        assertEquals(14.0, d2Gust, 0.001)
    }

    @Test
    fun testResolveHourlyWindSpeedsAndPeakWindUseOpenMeteoForecast() {
        val hourlySpeeds = mapOf(
            "2026-12-31T20" to 10.0,
            "2026-12-31T21" to 18.0,
            "2026-12-31T22" to 26.0
        )
        val hourlyGusts = mapOf(
            "2026-12-31T20" to 15.0,
            "2026-12-31T21" to 29.0,
            "2026-12-31T22" to 41.5
        )

        // step 0 はアメダス実測を維持
        val (s0, g0) = JmaWeatherParser.resolveHourlyWindSpeeds(
            step = 0,
            hourKey = "2026-12-31T20",
            hourlyWindSpeedByKey = hourlySpeeds,
            hourlyWindGustByKey = hourlyGusts,
            currentWindSpeedKmH = 12.6,
            currentWindGustsKmH = 17.0,
            diurnalFraction = 0.5
        )
        assertEquals(12.6, s0, 0.001)
        assertEquals(17.0, g0, 0.001)

        // step >= 1 は Open-Meteo 予報値を採用
        val (s2, g2) = JmaWeatherParser.resolveHourlyWindSpeeds(
            step = 2,
            hourKey = "2026-12-31T22",
            hourlyWindSpeedByKey = hourlySpeeds,
            hourlyWindGustByKey = hourlyGusts,
            currentWindSpeedKmH = 12.6,
            currentWindGustsKmH = 17.0,
            diurnalFraction = 0.5
        )
        assertEquals(26.0, s2, 0.001)
        assertEquals(41.5, g2, 0.001)

        // ピーク風速は最大突風時間帯を返す
        val (peakTime, peakSpeed) = JmaWeatherParser.resolvePeakWind(
            hourlyWind = listOf(
                HourlyWindItem(timeLabel = "現在", hour = 20, windSpeedKmH = s0, windGustsKmH = g0, windDegree = 90f),
                HourlyWindItem(timeLabel = "21:00", hour = 21, windSpeedKmH = 18.0, windGustsKmH = 29.0, windDegree = 110f),
                HourlyWindItem(timeLabel = "22:00", hour = 22, windSpeedKmH = s2, windGustsKmH = g2, windDegree = 130f)
            ),
            fallbackGustKmH = g0
        )
        assertEquals("22:00", peakTime)
        assertEquals(41.5, peakSpeed, 0.001)
    }
}
