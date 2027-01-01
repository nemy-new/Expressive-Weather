package io.github.nemynew.expressiveweather.ui.dream

import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.DreamConfig
import io.github.nemynew.expressiveweather.data.DreamDisplayStyle
import io.github.nemynew.expressiveweather.data.resolveDreamActiveCity
import io.github.nemynew.expressiveweather.ui.components.BentoCardType
import io.github.nemynew.expressiveweather.ui.components.DashboardTileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DreamPreferencesTest {

    @Test
    fun dreamDisplayStyle_roundTripsIdsAndProvidesAll10LanguageLabels() {
        DreamDisplayStyle.entries.forEach { style ->
            assertEquals(style, DreamDisplayStyle.fromId(style.id))
            AppLanguage.entries.forEach { lang ->
                assertTrue("Blank label for $style / $lang", style.label(lang).isNotBlank())
            }
        }
        assertEquals(DreamDisplayStyle.LIVE_WEATHER, DreamDisplayStyle.fromId("unknown_style"))
        assertEquals(DreamDisplayStyle.LIVE_WEATHER, DreamDisplayStyle.fromId(null))
    }

    @Test
    fun dreamPixelShift_staysWithinSafeOledBoundsAcrossAllSteps() {
        for (step in -2..16) {
            val shift = computeDreamPixelShift(step)
            assertTrue("X shift out of bounds: ${shift.xDp}", abs(shift.xDp) <= 6f)
            assertTrue("Y shift out of bounds: ${shift.yDp}", abs(shift.yDp) <= 4f)
        }
        assertEquals(computeDreamPixelShift(0), computeDreamPixelShift(8))
    }

    @Test
    fun dreamWideLayout_detectsTabletsAndLandscapePhonesCorrectly() {
        // Pixel Tablet landscape & portrait
        assertTrue(isDreamWideLayout(1280f, 800f))
        assertTrue(isDreamWideLayout(800f, 1280f))
        // Phone landscape charging stand
        assertTrue(isDreamWideLayout(840f, 390f))
        // Phone portrait charging stand
        assertFalse(isDreamWideLayout(412f, 915f))
        // Invalid dimensions
        assertFalse(isDreamWideLayout(0f, 0f))
    }

    @Test
    fun resolveDreamVisibleDashboardTiles_inheritsCustomOrderAndVisibility() {
        val customOrder = listOf(
            DashboardTileType.RADAR,
            DashboardTileType.HUMIDITY,
            DashboardTileType.WEEKLY_FORECAST,
            DashboardTileType.WIND,
            DashboardTileType.UV
        )
        val visible = resolveDreamVisibleDashboardTiles(
            tabletDashboardOrder = customOrder,
            hiddenBentoCards = setOf(BentoCardType.WIND),
            isHomeWeeklyVisible = true,
            isHomeRadarVisible = true,
            hasDailyForecast = true,
            config = DreamConfig(showWeeklyCardOnLargeScreen = true, showMetricsCard = true)
        )
        // カスタム順がそのまま引き継がれ、非表示の WIND は除外される
        assertEquals(DashboardTileType.RADAR, visible[0])
        assertEquals(DashboardTileType.HUMIDITY, visible[1])
        assertEquals(DashboardTileType.WEEKLY_FORECAST, visible[2])
        assertEquals(DashboardTileType.UV, visible[3])
        assertFalse(DashboardTileType.WIND in visible)

        // DayDream 側スイッチやホーム表示オフにも連動する
        val withoutMetricsAndRadar = resolveDreamVisibleDashboardTiles(
            tabletDashboardOrder = customOrder,
            hiddenBentoCards = emptySet(),
            isHomeWeeklyVisible = true,
            isHomeRadarVisible = false,
            hasDailyForecast = true,
            config = DreamConfig(showWeeklyCardOnLargeScreen = true, showMetricsCard = false)
        )
        assertEquals(listOf(DashboardTileType.WEEKLY_FORECAST), withoutMetricsAndRadar)
    }

    @Test
    fun alwaysShowCurrentLocation_isEnabledByDefaultAndPrioritizesCurrentLocation() {
        val defaultConfig = DreamConfig()
        assertTrue(defaultConfig.alwaysShowCurrentLocation)
        assertFalse(defaultConfig.rotateSavedCities)

        val liveCity = City("gps_shibuya", "渋谷区", "Shibuya", "日本", 35.66, 139.70)
        val cachedGpsCity = City("gps_shinjuku", "新宿区", "Shinjuku", "日本", 35.69, 139.70)
        val fallbackCity = City("tokyo", "東京", "Tokyo", "日本", 35.6895, 139.6917)
        val viewedCity = City("new_york", "ニューヨーク", "New York", "US", 40.71, -74.00)
        val savedCity = City("osaka", "大阪", "Osaka", "日本", 34.69, 135.50)

        // ON + live GPS available -> uses live GPS city even when another city was viewed
        assertEquals(
            liveCity,
            resolveDreamActiveCity(
                config = defaultConfig,
                liveCurrentLocationCity = liveCity,
                lastResolvedLocationCity = cachedGpsCity,
                fallbackCurrentCity = fallbackCity,
                cityQueue = listOf(viewedCity, savedCity),
                currentCityIndex = 1,
                lastSelectedCity = viewedCity
            )
        )

        // ON + before live GPS resolves -> uses last resolved GPS city
        assertEquals(
            cachedGpsCity,
            resolveDreamActiveCity(
                config = defaultConfig,
                liveCurrentLocationCity = null,
                lastResolvedLocationCity = cachedGpsCity,
                fallbackCurrentCity = fallbackCity,
                cityQueue = listOf(viewedCity, savedCity),
                currentCityIndex = 1,
                lastSelectedCity = viewedCity
            )
        )

        // OFF -> uses lastSelectedCity / cityQueue rotation
        val manualConfig = defaultConfig.copy(alwaysShowCurrentLocation = false, rotateSavedCities = true)
        assertEquals(
            viewedCity,
            resolveDreamActiveCity(
                config = manualConfig,
                liveCurrentLocationCity = liveCity,
                lastResolvedLocationCity = cachedGpsCity,
                fallbackCurrentCity = fallbackCity,
                cityQueue = listOf(viewedCity, savedCity),
                currentCityIndex = 0,
                lastSelectedCity = viewedCity
            )
        )
        assertEquals(
            savedCity,
            resolveDreamActiveCity(
                config = manualConfig,
                liveCurrentLocationCity = liveCity,
                lastResolvedLocationCity = cachedGpsCity,
                fallbackCurrentCity = fallbackCity,
                cityQueue = listOf(viewedCity, savedCity),
                currentCityIndex = 1,
                lastSelectedCity = viewedCity
            )
        )
    }
}
