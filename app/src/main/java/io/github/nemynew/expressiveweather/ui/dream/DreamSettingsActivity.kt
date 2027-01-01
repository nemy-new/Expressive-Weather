package io.github.nemynew.expressiveweather.ui.dream

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.CurrentLocationProvider
import io.github.nemynew.expressiveweather.data.DreamPreferences
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppStrings
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WeatherRepository
import io.github.nemynew.expressiveweather.data.local.WeatherDatabase
import io.github.nemynew.expressiveweather.data.resolveDreamActiveCity
import io.github.nemynew.expressiveweather.theme.ExpressiveWeatherTheme
import io.github.nemynew.expressiveweather.theme.ThemeMode
import io.github.nemynew.expressiveweather.theme.ThemePreset
import io.github.nemynew.expressiveweather.ui.screens.SettingsDataHolder
import io.github.nemynew.expressiveweather.util.LocaleUtils
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Android DayDream（スクリーンセーバー）設定画面の独立 Activity。
 * OS の「設定 → ディスプレイ → スクリーンセーバー → ⚙️」およびアプリ内「外観設定」の両方から起動可能。
 */
class DreamSettingsActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleUtils.applyLocaleToContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocaleUtils.applyLocaleToActivity(this)
        enableEdgeToEdge()

        val db = WeatherDatabase.getInstance(applicationContext)
        val weatherRepo = WeatherRepository(
            weatherDao = db.weatherDao(),
            savedCityDao = db.savedCityDao(),
            context = applicationContext
        )
        val locationProvider = CurrentLocationProvider(applicationContext)
        val initialLang = weatherRepo.getLanguage()
        val initialTempUnit = weatherRepo.getTemperatureUnit()
        val initialWindUnit = weatherRepo.getWindSpeedUnit()
        val lastCity = weatherRepo.getLastSelectedCity()
        val lastResolvedLocationCity = weatherRepo.getLastResolvedLocationCity()
        val fallbackCurrentCity = weatherRepo.resolveFallbackCurrentCity()

        val loadedConfig = DreamPreferences.load(applicationContext)
        val initialPreviewCity = if (loadedConfig.alwaysShowCurrentLocation) {
            lastResolvedLocationCity ?: fallbackCurrentCity
        } else {
            lastCity
        }
        val initialWeather = weatherRepo.getMemoryCachedWeatherOrNull(initialPreviewCity)
            ?: SettingsDataHolder.weatherData?.takeIf { it.city.id == initialPreviewCity.id }

        setContent {
            val config by DreamPreferences.configFlow.collectAsState()
            val settingsVersion by WeatherRepository.settingsVersion.collectAsState()
            val isFrostedGlassEnabled = remember(settingsVersion) { weatherRepo.getFrostedGlassEnabled() }
            val frostedGlassOpacity = remember(settingsVersion) { weatherRepo.getFrostedGlassOpacity() }
            val themeMode = remember(settingsVersion) { weatherRepo.getThemeMode() }
            val themePreset = remember(settingsVersion) { weatherRepo.getThemePreset() }
            val accentColorMode = remember(settingsVersion) { weatherRepo.getAccentColorMode() }
            val bentoCardOrder = remember(settingsVersion) { weatherRepo.getBentoCardOrder() }
            val hiddenBentoCards = remember(settingsVersion) { weatherRepo.getHiddenBentoCards() }
            val tabletDashboardOrder = remember(settingsVersion) { weatherRepo.getTabletDashboardOrder() }
            val tabletTileSpanYOverrides = remember(settingsVersion) { weatherRepo.getTabletTileSpanYOverrides() }
            val isHomeHourlyVisible = remember(settingsVersion) { weatherRepo.isHomeHourlyVisible() }
            val isHomeWeeklyVisible = remember(settingsVersion) { weatherRepo.isHomeWeeklyVisible() }
            val isHomeRadarVisible = remember(settingsVersion) { weatherRepo.isHomeRadarVisible() }
            val showRadarSourceBadge = remember(settingsVersion) { weatherRepo.getRadarDebugSourceEnabled() }
            val showRadarZoomBadge = remember(settingsVersion) { weatherRepo.getRadarDebugZoomEnabled() }

            var liveCurrentLocationCity by remember { mutableStateOf<City?>(null) }
            val activePreviewCity = remember(config.alwaysShowCurrentLocation, liveCurrentLocationCity) {
                resolveDreamActiveCity(
                    config = config,
                    liveCurrentLocationCity = liveCurrentLocationCity,
                    lastResolvedLocationCity = lastResolvedLocationCity,
                    fallbackCurrentCity = fallbackCurrentCity,
                    cityQueue = listOf(lastCity),
                    currentCityIndex = 0,
                    lastSelectedCity = lastCity
                )
            }
            var weatherData by remember { mutableStateOf<WeatherData?>(initialWeather) }

            LaunchedEffect(config.alwaysShowCurrentLocation) {
                if (config.alwaysShowCurrentLocation && locationProvider.hasLocationPermission()) {
                    try {
                        val loc = withTimeoutOrNull(4_000L) {
                            locationProvider.getCurrentLocation(forceFresh = false)
                        }
                        if (loc != null) {
                            val resolved = locationProvider.resolveCity(loc)
                            liveCurrentLocationCity = resolved
                            weatherRepo.setLastResolvedLocationCity(resolved)
                        }
                    } catch (_: Exception) {
                    }
                }
            }

            LaunchedEffect(activePreviewCity.id) {
                val memCached = weatherRepo.getMemoryCachedWeatherOrNull(activePreviewCity)
                if (memCached != null) {
                    weatherData = memCached
                    return@LaunchedEffect
                }
                val dbCached = weatherRepo.getCachedWeatherOrNull(activePreviewCity)
                if (dbCached != null) {
                    weatherData = dbCached
                }
                try {
                    weatherData = weatherRepo.getWeatherData(activePreviewCity)
                } catch (_: Exception) {
                }
            }

            val isDark = ThemeMode.resolveIsDark(
                themeMode = themeMode,
                isDay = weatherData?.isDay ?: true,
                isSystemDark = isSystemInDarkTheme()
            )

            ExpressiveWeatherTheme(
                darkTheme = isDark,
                weatherCondition = if (themePreset == ThemePreset.WEATHER) weatherData?.condition else null,
                weatherAdaptiveColor = themePreset == ThemePreset.WEATHER,
                themePreset = themePreset,
                accentColorMode = accentColorMode,
                frostedGlassOpacity = frostedGlassOpacity,
                language = initialLang
            ) {
                CompositionLocalProvider(
                    LocalAppLanguage provides initialLang,
                    LocalAppStrings provides initialLang.strings
                ) {
                    DreamSettingsScreen(
                        weather = weatherData,
                        language = initialLang,
                        temperatureUnit = initialTempUnit,
                        windSpeedUnit = initialWindUnit,
                        config = config,
                        isFrostedGlassEnabled = isFrostedGlassEnabled,
                        themeMode = themeMode,
                        themePreset = themePreset,
                        accentColorMode = accentColorMode,
                        frostedGlassOpacity = frostedGlassOpacity,
                        bentoCardOrder = bentoCardOrder,
                        hiddenBentoCards = hiddenBentoCards,
                        tabletDashboardOrder = tabletDashboardOrder,
                        tabletTileSpanYOverrides = tabletTileSpanYOverrides,
                        isHomeHourlyVisible = isHomeHourlyVisible,
                        isHomeWeeklyVisible = isHomeWeeklyVisible,
                        isHomeRadarVisible = isHomeRadarVisible,
                        showRadarSourceBadge = showRadarSourceBadge,
                        showRadarZoomBadge = showRadarZoomBadge,
                        onBack = { finish() },
                        onOpenOsDreamSettings = {
                            try {
                                startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
                            } catch (_: Exception) {
                                try {
                                    startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                                } catch (_: Exception) {
                                }
                            }
                        },
                        onUpdateConfig = { transform ->
                            DreamPreferences.update(applicationContext, transform)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
