package io.github.nemynew.expressiveweather.ui.screens

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppStrings
import io.github.nemynew.expressiveweather.data.WeatherRepository
import io.github.nemynew.expressiveweather.data.station.StationRepository
import io.github.nemynew.expressiveweather.theme.ExpressiveWeatherTheme
import io.github.nemynew.expressiveweather.theme.ThemeMode
import io.github.nemynew.expressiveweather.theme.ThemePreset
import io.github.nemynew.expressiveweather.util.LocaleUtils
import kotlinx.coroutines.launch

class StationDetailActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleUtils.applyLocaleToContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocaleUtils.applyLocaleToActivity(this)
        enableEdgeToEdge()

        val weatherRepo = WeatherRepository(context = applicationContext)
        val stationRepo = StationRepository.getInstance(applicationContext)
        val initialWeather = SettingsDataHolder.weatherData
            ?: weatherRepo.getMemoryCachedWeatherOrNull(weatherRepo.getLastSelectedCity())

        setContent {
            val scope = rememberCoroutineScope()
            val settingsVersion by WeatherRepository.settingsVersion.collectAsState()
            val language = remember(settingsVersion) { weatherRepo.getLanguage() }
            val themePreset = remember(settingsVersion) { weatherRepo.getThemePreset() }
            val themeMode = remember(settingsVersion) { weatherRepo.getThemeMode() }
            val accentColorMode = remember(settingsVersion) { weatherRepo.getAccentColorMode() }
            val frostedGlassOpacity = remember(settingsVersion) { weatherRepo.getFrostedGlassOpacity() }
            val temperatureUnit = remember(settingsVersion) { weatherRepo.getTemperatureUnit() }
            val windSpeedUnit = remember(settingsVersion) { weatherRepo.getWindSpeedUnit() }
            val stationState by stationRepo.state.collectAsState()

            val isSystemDark = isSystemInDarkTheme()
            val isDark = ThemeMode.resolveIsDark(
                themeMode = themeMode,
                isDay = initialWeather?.isDay ?: true,
                isSystemDark = isSystemDark
            )

            ExpressiveWeatherTheme(
                darkTheme = isDark,
                dynamicColor = themePreset == ThemePreset.SYSTEM,
                weatherCondition = if (themePreset == ThemePreset.WEATHER) initialWeather?.condition else null,
                weatherAdaptiveColor = themePreset == ThemePreset.WEATHER,
                themePreset = themePreset,
                accentColorMode = accentColorMode,
                frostedGlassOpacity = frostedGlassOpacity,
                language = language
            ) {
                CompositionLocalProvider(
                    LocalAppLanguage provides language,
                    LocalAppStrings provides language.strings
                ) {
                    StationDetailScreen(
                        language = language,
                        state = stationState,
                        temperatureUnit = temperatureUnit,
                        windSpeedUnit = windSpeedUnit,
                        onRefresh = {
                            scope.launch {
                                stationRepo.refreshNow()
                                io.github.nemynew.expressiveweather.ui.widget.StationWidgetUpdater.updateAll(applicationContext)
                            }
                        },
                        onOpenSettings = {
                            startActivity(android.content.Intent(this, StationSettingsActivity::class.java))
                        },
                        onBack = { finish() },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
