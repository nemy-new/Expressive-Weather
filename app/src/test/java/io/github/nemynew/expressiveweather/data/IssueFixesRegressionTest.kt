package io.github.nemynew.expressiveweather.data

import io.github.nemynew.expressiveweather.ui.widget.WeatherWidgetUpdater
import io.github.nemynew.expressiveweather.ui.widget.WidgetCanvasRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.SimpleTimeZone

/**
 * GitHub Issues #31, #28, #29 の再発防止回帰テスト。
 */
class IssueFixesRegressionTest {

    // -------------------------------------------------------------------------
    // Issue #31: 都市検索ランキング & JMA 予報区距離ガード
    // -------------------------------------------------------------------------

    @Test
    fun issue31_searchAsahikawa_ranksHokkaidoMajorCityFirstAndDeduplicates() {
        val hokkaidoMaster = CitySearchEngine.RankedCityCandidate(
            city = City(
                id = "master_asahikawa",
                name = "旭川市",
                nameEn = "Asahikawa",
                country = "日本 北海道",
                latitude = 43.7706,
                longitude = 142.3649
            ),
            isMaster = true
        )
        val geocoderDuplicate = CitySearchEngine.RankedCityCandidate(
            city = City(
                id = "geo_43.77_142.36",
                name = "旭川市",
                nameEn = "Asahikawa",
                country = "日本",
                latitude = 43.7709,
                longitude = 142.3650
            ),
            isMaster = false
        )
        val openMeteoHokkaido = CitySearchEngine.RankedCityCandidate(
            city = City(
                id = "om_asahikawa_hokkaido",
                name = "旭川市",
                nameEn = "Asahikawa",
                country = "日本 北海道",
                latitude = 43.7667,
                longitude = 142.3667
            ),
            isMaster = false,
            population = 356_631L,
            featureCode = "PPLA2"
        )
        val openMeteoOkinawaHamlet = CitySearchEngine.RankedCityCandidate(
            city = City(
                id = "om_asahikawa_okinawa",
                name = "旭川",
                nameEn = "Asahikawa",
                country = "日本 沖縄県 名護市",
                latitude = 26.6205,
                longitude = 127.9534
            ),
            isMaster = false,
            population = 0L,
            featureCode = "PPL"
        )

        val ranked = CitySearchEngine.rankAndDeduplicateCandidates(
            query = "旭川",
            candidates = listOf(
                openMeteoOkinawaHamlet,
                geocoderDuplicate,
                hokkaidoMaster,
                openMeteoHokkaido
            ),
            language = AppLanguage.JAPANESE
        )

        assertTrue("検索結果が空であってはならない", ranked.isNotEmpty())
        assertEquals("1位は北海道の旭川市であること", "旭川市", ranked[0].name)
        assertTrue(
            "1位の緯度が北海道付近であること (actual=${ranked[0].latitude})",
            ranked[0].latitude > 43.0
        )
        assertEquals("北海道の重複候補は 1 件に統合されること", 1, ranked.count { it.latitude > 43.0 })
        assertTrue(
            "沖縄県名護市の旭川は北海道より下位であること",
            ranked.indexOfFirst { it.latitude < 28.0 } > 0
        )
    }

    @Test
    fun issue31_jmaAreaResolver_doesNotMatchHokkaidoOfficeForOkinawaAsahikawa() {
        val okinawaResolved = JmaAreaResolver.resolve(
            latitude = 26.6205,
            longitude = 127.9534,
            cityName = "旭川",
            country = "日本 沖縄県 名護市"
        )

        assertNotEquals(
            "沖縄の座標に対して北海道・上川地方オフィス(012000)が誤爆してはならない",
            "012000",
            okinawaResolved.officeCode
        )
        assertEquals("沖縄本島地方オフィス(471000)に解決されること", "471000", okinawaResolved.officeCode)
        assertTrue(
            "沖縄のアメダス観測所(91xxx)に解決されること (actual=${okinawaResolved.stationCode})",
            okinawaResolved.stationCode.startsWith("91")
        )
    }

    @Test
    fun issue31_jmaAreaResolver_resolvesHokkaidoAsahikawaCorrectly() {
        val hokkaidoResolved = JmaAreaResolver.resolve(
            latitude = 43.7706,
            longitude = 142.3649,
            cityName = "旭川市",
            country = "日本 北海道"
        )

        assertEquals("上川・留萌地方オフィス(012000)に解決されること", "012000", hokkaidoResolved.officeCode)
        assertEquals("旭川アメダス(12442)に解決されること", "12442", hokkaidoResolved.stationCode)
    }

    // -------------------------------------------------------------------------
    // Issue #28: 日没時刻を過ぎた直後の昼夜テーマ即時切り替え
    // -------------------------------------------------------------------------

    private fun epochMillisAtLocalTime(utcOffsetSeconds: Int, hour: Int, minute: Int): Long {
        val tz = SimpleTimeZone(utcOffsetSeconds * 1000, "TestTZ")
        return Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 29, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun issue28_resolveIsDayForSunSchedule_flipsImmediatelyAtSunsetEvenWhenCachedIsDayTrue() {
        val istOffsetSec = 5 * 3600 + 30 * 60 // UTC+05:30

        // 06:29 -> 夜
        assertFalse(
            WeatherData.resolveIsDayForSunSchedule(
                sunrise = "06:30",
                sunset = "17:45",
                utcOffsetSeconds = istOffsetSec,
                fallbackIsDay = true,
                nowMillis = epochMillisAtLocalTime(istOffsetSec, 6, 29)
            )
        )
        // 06:30 (日の出ちょうど) -> 昼
        assertTrue(
            WeatherData.resolveIsDayForSunSchedule(
                sunrise = "06:30",
                sunset = "17:45",
                utcOffsetSeconds = istOffsetSec,
                fallbackIsDay = false,
                nowMillis = epochMillisAtLocalTime(istOffsetSec, 6, 30)
            )
        )
        // 17:44 (日没1分前) -> 昼
        assertTrue(
            WeatherData.resolveIsDayForSunSchedule(
                sunrise = "06:30",
                sunset = "17:45",
                utcOffsetSeconds = istOffsetSec,
                fallbackIsDay = true,
                nowMillis = epochMillisAtLocalTime(istOffsetSec, 17, 44)
            )
        )
        // 17:45 (日没ちょうど) -> キャッシュの fallbackIsDay=true でも即座に夜(false)へ切替
        assertFalse(
            WeatherData.resolveIsDayForSunSchedule(
                sunrise = "06:30",
                sunset = "17:45",
                utcOffsetSeconds = istOffsetSec,
                fallbackIsDay = true,
                nowMillis = epochMillisAtLocalTime(istOffsetSec, 17, 45)
            )
        )
        // 17:48 (日没3分後) -> 夜(false)
        assertFalse(
            WeatherData.resolveIsDayForSunSchedule(
                sunrise = "06:30",
                sunset = "17:45",
                utcOffsetSeconds = istOffsetSec,
                fallbackIsDay = true,
                nowMillis = epochMillisAtLocalTime(istOffsetSec, 17, 48)
            )
        )
    }

    @Test
    fun issue28_resolveIsDayForSunSchedule_fallsBackWhenSunScheduleInvalid() {
        assertTrue(
            WeatherData.resolveIsDayForSunSchedule(
                sunrise = "--:--",
                sunset = "--:--",
                utcOffsetSeconds = 9 * 3600,
                fallbackIsDay = true,
                nowMillis = epochMillisAtLocalTime(9 * 3600, 21, 0)
            )
        )
        assertFalse(
            WeatherData.resolveIsDayForSunSchedule(
                sunrise = "--:--",
                sunset = "--:--",
                utcOffsetSeconds = 9 * 3600,
                fallbackIsDay = false,
                nowMillis = epochMillisAtLocalTime(9 * 3600, 12, 0)
            )
        )
    }

    // -------------------------------------------------------------------------
    // Issue #29: 最小 2x2 コンパクトウィジェット 2桁最高/最低気温の自動フィット
    // -------------------------------------------------------------------------

    @Test
    fun issue29_autoFitTextSizeSp_shrinksOverflowingTwoDigitHighLowWithoutClipping() {
        // 収まる場合は元のサイズを維持
        val fits = WidgetCanvasRenderer.computeAutoFitTextSizeSp(
            textSizeSp = 12.5f,
            minTextSizeSp = 9.0f,
            measuredWidthPx = 140f,
            maxWidthPx = 164f
        )
        assertEquals(12.5f, fits, 0.001f)

        // 2桁×2 (例: "↑28° ↓19°" や "↑-12° ↓-18°") で幅超過時は省略前に自動縮小
        val shrunk = WidgetCanvasRenderer.computeAutoFitTextSizeSp(
            textSizeSp = 12.5f,
            minTextSizeSp = 9.0f,
            measuredWidthPx = 190f,
            maxWidthPx = 164f
        )
        assertTrue("元の 12.5sp より縮小されること (actual=$shrunk)", shrunk < 12.5f)
        assertTrue("下限 9.0sp 以上であること (actual=$shrunk)", shrunk >= 9.0f)
        // 縮小後の見込み幅が maxWidthPx 以下に収まること
        val estimatedWidthAfterShrink = 190f * (shrunk / 12.5f)
        assertTrue(
            "縮小後の幅($estimatedWidthAfterShrink)が maxWidthPx(164) 以下であること",
            estimatedWidthAfterShrink <= 164f
        )

        // 極端に長い文字列でも minTextSizeSp で下限クランプされること
        val clamped = WidgetCanvasRenderer.computeAutoFitTextSizeSp(
            textSizeSp = 12.5f,
            minTextSizeSp = 9.0f,
            measuredWidthPx = 400f,
            maxWidthPx = 164f
        )
        assertEquals(9.0f, clamped, 0.001f)

        // 最小 2x2 ウィジェット (110dp / 130dp / 160dp) のフッター幅予算が内側幅を超えず最高/最低気温の領域を確保すること
        for (widgetW in listOf(110f, 120f, 130f, 160f)) {
            val budget = WeatherWidgetUpdater.computeCompactFooterBudget(widgetW)
            val innerW = (widgetW - 20f).coerceIn(84f, 220f)
            assertTrue(
                "condition(${budget.conditionMaxWidthDp}) + gap(3) + hiLo(${budget.highLowMaxWidthDp}) must fit innerW($innerW)",
                budget.conditionMaxWidthDp + 3f + budget.highLowMaxWidthDp <= innerW + 0.01f
            )
            assertTrue("hiLo budget must be >= 50dp for 2-digit temps", budget.highLowMaxWidthDp >= 50f)
        }
        assertTrue(WeatherWidgetUpdater.computeCompactFooterBudget(110f).useTightHiLoSpacing)
        assertFalse(WeatherWidgetUpdater.computeCompactFooterBudget(160f).useTightHiLoSpacing)
    }

    // -------------------------------------------------------------------------
    // Issue #23: 長大な海外複合地名（Thiruvananthapuram + Pallippuram 等）の簡潔化
    // -------------------------------------------------------------------------

    @Test
    fun issue23_formatDetailedLocationName_shortensLongCompoundNonJapaneseNames() {
        // Thiruvananthapuram + Pallippuram (30文字) -> 主要地区名 "Pallippuram"
        assertEquals(
            "Pallippuram",
            CurrentLocationProvider.formatDetailedLocationName(
                admin = "Kerala",
                locality = "Thiruvananthapuram",
                subLocality = "Pallippuram",
                thoroughfare = ""
            )
        )

        // 無意味な番号区画 ("Ward 4") なら都市名 locality を優先
        assertEquals(
            "Thiruvananthapuram",
            CurrentLocationProvider.formatDetailedLocationName(
                admin = "Kerala",
                locality = "Thiruvananthapuram",
                subLocality = "Ward 4",
                thoroughfare = ""
            )
        )

        // 日本語地名（市＋区、区＋町）は従来通り維持
        assertEquals(
            "横浜市 港北区",
            CurrentLocationProvider.formatDetailedLocationName(
                admin = "神奈川県",
                locality = "横浜市",
                subLocality = "港北区",
                thoroughfare = ""
            )
        )
        assertEquals(
            "新宿区 西新宿",
            CurrentLocationProvider.formatDetailedLocationName(
                admin = "東京都",
                locality = "新宿区",
                subLocality = "西新宿",
                thoroughfare = ""
            )
        )

        // 短い海外複合地名（22文字以内）はそのまま結合維持
        assertEquals(
            "London Soho",
            CurrentLocationProvider.formatDetailedLocationName(
                admin = "England",
                locality = "London",
                subLocality = "Soho",
                thoroughfare = ""
            )
        )
    }

    // -------------------------------------------------------------------------
    // Issue #42: Poco F8 Ultra など大画面・高縦横比ランチャー向けレーダーウィジェット幅予算
    // -------------------------------------------------------------------------

    @Test
    fun issue42_computeRadarPanelBudget_scalesResponsivelyForWideAndNarrowWidgets() {
        val narrow = WeatherWidgetUpdater.computeRadarPanelBudget(isTall = false, targetWidthDp = 250f)
        val widePoco = WeatherWidgetUpdater.computeRadarPanelBudget(isTall = false, targetWidthDp = 365f)
        val tall = WeatherWidgetUpdater.computeRadarPanelBudget(isTall = true, targetWidthDp = 340f)

        assertTrue(
            "大画面ワイドセルでは地名幅予算が拡大すること (narrow=${narrow.cityMaxWidthDp}, wide=${widePoco.cityMaxWidthDp})",
            widePoco.cityMaxWidthDp > narrow.cityMaxWidthDp
        )
        assertTrue(
            "大画面ワイドセルでは天気・最高最低幅予算が拡大すること (narrow=${narrow.conditionMaxWidthDp}, wide=${widePoco.conditionMaxWidthDp})",
            widePoco.conditionMaxWidthDp > narrow.conditionMaxWidthDp
        )
        assertTrue("大画面では気温フォントもバランス良く拡大すること", widePoco.tempTextSizeSp >= narrow.tempTextSizeSp)
        assertTrue("縦長レーダーでも余裕ある幅予算になること", tall.cityMaxWidthDp >= 180f)
    }

    // -------------------------------------------------------------------------
    // Issue #48: 指定都市ウィジェットのタップ起動先解決
    // -------------------------------------------------------------------------

    @Test
    fun issue48_resolveWidgetLaunchTarget_opensPinnedCityEvenWhenExtraMissingOrStale() {
        val osaka = City(
            id = "osaka",
            name = "大阪市",
            nameEn = "Osaka",
            country = "日本 大阪府",
            latitude = 34.6937,
            longitude = 135.5023
        )
        val osakaJson = WeatherRepository.encodeCityJson(osaka)

        // 1. 通常パス: EXTRA_CITY_JSON から指定都市を正しく解決
        val fromExtra = io.github.nemynew.expressiveweather.MainActivity.resolveWidgetLaunchTarget(
            hasSelectCurrentExtra = true,
            selectCurrentExtra = false,
            cityJsonExtra = osakaJson,
            storedConfigUseCurrentLocation = false,
            storedConfigPinnedCity = osaka
        )
        assertEquals(false to osaka, fromExtra)

        // 2. フォールバックパス: ランチャー側で EXTRA_CITY_JSON が欠落しても WidgetConfig の固定都市を復元
        val fromConfigFallback = io.github.nemynew.expressiveweather.MainActivity.resolveWidgetLaunchTarget(
            hasSelectCurrentExtra = false,
            selectCurrentExtra = false,
            cityJsonExtra = null,
            storedConfigUseCurrentLocation = false,
            storedConfigPinnedCity = osaka
        )
        assertEquals(false to osaka, fromConfigFallback)

        // 3. 古い PendingIntent で selectCurrent=true が残っていても、設定が都市固定なら固定都市を優先
        val overrideStaleSelectCurrent = io.github.nemynew.expressiveweather.MainActivity.resolveWidgetLaunchTarget(
            hasSelectCurrentExtra = true,
            selectCurrentExtra = true,
            cityJsonExtra = null,
            storedConfigUseCurrentLocation = false,
            storedConfigPinnedCity = osaka
        )
        assertEquals(false to osaka, overrideStaleSelectCurrent)

        // 4. 現在地ウィジェットの場合は selectCurrent=true
        val currentLocWidget = io.github.nemynew.expressiveweather.MainActivity.resolveWidgetLaunchTarget(
            hasSelectCurrentExtra = true,
            selectCurrentExtra = true,
            cityJsonExtra = null,
            storedConfigUseCurrentLocation = true,
            storedConfigPinnedCity = null
        )
        assertEquals(true to null, currentLocWidget)
    }

    // -------------------------------------------------------------------------
    // Issue #46: ダークモード設定保持 & 読み込み中 (weatherData == null) 時のライト戻り防止
    // -------------------------------------------------------------------------

    @Test
    fun issue46_resolveEffectiveIsDay_retainsNightAndLastKnownStateWhileWeatherLoading() {
        val night22 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 22, 15, 0)
        }.timeInMillis
        val noon12 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 12, 0, 0)
        }.timeInMillis

        // weatherData=null でも夜間 (22:15) は昼(true)にフォールバックせず夜(false)を維持すること
        assertFalse(
            io.github.nemynew.expressiveweather.theme.ThemeMode.resolveEffectiveIsDay(
                weatherData = null,
                lastKnownIsDay = null,
                nowMillis = night22
            )
        )
        assertTrue(
            io.github.nemynew.expressiveweather.theme.ThemeMode.resolveEffectiveIsDay(
                weatherData = null,
                lastKnownIsDay = null,
                nowMillis = noon12
            )
        )

        // 都市切替・更新中 (weatherData=null) は直前既知値 (lastKnownIsDay=false) を維持すること
        assertFalse(
            io.github.nemynew.expressiveweather.theme.ThemeMode.resolveEffectiveIsDay(
                weatherData = null,
                lastKnownIsDay = false,
                nowMillis = noon12
            )
        )

        // ThemeMode.DARK は昼間・システムライト設定でも常にダークを維持
        assertTrue(
            io.github.nemynew.expressiveweather.theme.ThemeMode.resolveIsDark(
                themeMode = io.github.nemynew.expressiveweather.theme.ThemeMode.DARK,
                isDay = true,
                isSystemDark = false
            )
        )
    }
}
