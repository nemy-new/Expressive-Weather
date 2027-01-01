package io.github.nemynew.expressiveweather

import android.appwidget.AppWidgetManager
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.RearDisplayPreferences
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WeatherJsonSerializer
import io.github.nemynew.expressiveweather.data.WeatherRepository
import io.github.nemynew.expressiveweather.data.local.WeatherDatabase
import io.github.nemynew.expressiveweather.theme.ExpressiveWeatherTheme
import io.github.nemynew.expressiveweather.theme.ThemeMode
import io.github.nemynew.expressiveweather.ui.rear.RearDisplayController
import io.github.nemynew.expressiveweather.ui.rear.RearDisplayScreen
import io.github.nemynew.expressiveweather.ui.widget.WeatherWidgetUpdater
import io.github.nemynew.expressiveweather.ui.widget.WidgetPreferences
import io.github.nemynew.expressiveweather.util.LocaleUtils
import kotlinx.coroutines.launch

data class WidgetLaunchRequest(
  val eventId: Long,
  val selectCurrentLocation: Boolean,
  val pinnedCity: City?
)

class MainActivity : ComponentActivity() {
  private val currentLanguageState = mutableStateOf(AppLanguage.JAPANESE)
  private val widgetLaunchState = mutableStateOf<WidgetLaunchRequest?>(null)
  private var nextWidgetEventId: Long = 1L
  private var isInitialResume: Boolean = true

  override fun attachBaseContext(newBase: android.content.Context) {
    super.attachBaseContext(LocaleUtils.applyLocaleToContext(newBase))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    LocaleUtils.applyLocaleToActivity(this)
    val appLang = LocaleUtils.getSavedLanguage(this)
    currentLanguageState.value = appLang

    // 重い辞書ロード・バックグラウンド監視初期化はメインスレッドを止めず、初回描画完了後に IO で実行
    val appCtx = applicationContext
    lifecycleScope.launch(Dispatchers.IO) {
      io.github.nemynew.expressiveweather.data.JmaMunicipalityResolver.init(appCtx)
      kotlinx.coroutines.delay(1_800L)
      io.github.nemynew.expressiveweather.data.WeatherBackgroundUpdateManager.init(appCtx)
      io.github.nemynew.expressiveweather.data.KikikuruBackgroundMonitor.getInstance(appCtx)
    }

    enableEdgeToEdge()
    RearDisplayPreferences.load(applicationContext)
    if (savedInstanceState == null) {
      handleWidgetIntent(intent)
    }

    val bootRepo = WeatherRepository(context = applicationContext)
    val initialSysDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val bootThemeMode = bootRepo.getThemeMode()
    val bootCachedWeather = bootRepo.getMemoryCachedWeatherOrNull(bootRepo.getLastSelectedCity())
    val bootIsDark = ThemeMode.resolveIsDark(
      themeMode = bootThemeMode,
      isDay = ThemeMode.resolveEffectiveIsDay(bootCachedWeather),
      isSystemDark = initialSysDark
    )
    window?.setBackgroundDrawable(ColorDrawable(if (bootIsDark) 0xFF131317.toInt() else 0xFFFAF9FD.toInt()))

    setContent {
      val activeLanguage by currentLanguageState
      val widgetLaunch by widgetLaunchState
      val rearConfig by RearDisplayPreferences.configFlow.collectAsState()
      val config = LocalConfiguration.current
      val currentDisplayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        display?.displayId ?: Display.DEFAULT_DISPLAY
      } else {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay?.displayId ?: Display.DEFAULT_DISPLAY
      }
      val shouldShowCompactRearUi = rearConfig.autoCompactOnRearDisplay &&
        RearDisplayController.isCompactRearWindow(
          displayId = currentDisplayId,
          widthDp = config.screenWidthDp,
          heightDp = config.screenHeightDp
        )

      val outerRepo = remember {
        val db = WeatherDatabase.getInstance(applicationContext)
        WeatherRepository(
          weatherDao = db.weatherDao(),
          savedCityDao = db.savedCityDao(),
          context = applicationContext
        )
      }
      val outerSettingsVersion by WeatherRepository.settingsVersion.collectAsState()
      val outerThemeMode = remember(outerSettingsVersion) { outerRepo.getThemeMode() }
      val outerThemePreset = remember(outerSettingsVersion) { outerRepo.getThemePreset() }
      val outerAccentMode = remember(outerSettingsVersion) { outerRepo.getAccentColorMode() }
      val outerFrostedOpacity = remember(outerSettingsVersion) { outerRepo.getFrostedGlassOpacity() }
      val outerCachedWeather = remember(outerSettingsVersion) {
        outerRepo.getMemoryCachedWeatherOrNull(outerRepo.getLastSelectedCity())
      }
      val outerIsDark = ThemeMode.resolveIsDark(
        themeMode = outerThemeMode,
        isDay = ThemeMode.resolveEffectiveIsDay(outerCachedWeather),
        isSystemDark = isSystemInDarkTheme()
      )

      ExpressiveWeatherTheme(
        darkTheme = outerIsDark,
        weatherCondition = outerCachedWeather?.condition,
        weatherAdaptiveColor = outerThemePreset == io.github.nemynew.expressiveweather.theme.ThemePreset.WEATHER,
        themePreset = outerThemePreset,
        accentColorMode = outerAccentMode,
        frostedGlassOpacity = outerFrostedOpacity,
        language = activeLanguage
      ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          if (shouldShowCompactRearUi) {
            val scope = rememberCoroutineScope()
            val repo = outerRepo
            val settingsVersion = outerSettingsVersion
            val isFrostedGlassEnabled = remember(settingsVersion) { repo.getFrostedGlassEnabled() }
            val frostedGlassOpacity = outerFrostedOpacity
            val themeMode = outerThemeMode
            val themePreset = outerThemePreset
            val accentColorMode = outerAccentMode
            var rearWeather by remember {
              mutableStateOf<WeatherData?>(repo.getMemoryCachedWeatherOrNull(repo.getLastSelectedCity()))
            }
            val isSystemDark = isSystemInDarkTheme()
            val isDark = ThemeMode.resolveIsDark(
              themeMode = themeMode,
              isDay = ThemeMode.resolveEffectiveIsDay(rearWeather),
              isSystemDark = isSystemDark
            )
            val refreshRearWeather: () -> Unit = {
              scope.launch {
                val city = repo.getLastSelectedCity()
                if (rearWeather == null) {
                  rearWeather = repo.getCachedWeatherOrNull(city)
                }
                try {
                  rearWeather = repo.getWeatherData(city)
                } catch (_: Exception) {
                }
              }
            }
            LaunchedEffect(Unit) { refreshRearWeather() }
            ExpressiveWeatherTheme(
              darkTheme = isDark,
              weatherCondition = rearWeather?.condition,
              weatherAdaptiveColor = themePreset == io.github.nemynew.expressiveweather.theme.ThemePreset.WEATHER,
              themePreset = themePreset,
              accentColorMode = accentColorMode,
              frostedGlassOpacity = frostedGlassOpacity,
              language = activeLanguage
            ) {
              RearDisplayScreen(
                weather = rearWeather,
                language = activeLanguage,
                temperatureUnit = repo.getTemperatureUnit(),
                windSpeedUnit = repo.getWindSpeedUnit(),
                config = rearConfig,
                isFrostedGlassEnabled = isFrostedGlassEnabled,
                themePreset = themePreset,
                onRefresh = refreshRearWeather,
                modifier = Modifier.fillMaxSize()
              )
            }
          } else {
            MainNavigation(
              widgetLaunchRequest = widgetLaunch,
              onWidgetLaunchHandled = { handledId ->
                if (widgetLaunchState.value?.eventId == handledId) {
                  widgetLaunchState.value = null
                }
              }
            )
          }
        }
      }
    }

    if (savedInstanceState == null && BuildConfig.DEBUG) {
      handleTestIntent(intent)
    }
  }

  override fun onResume() {
    super.onResume()
    val savedLang = LocaleUtils.getSavedLanguage(this)
    if (currentLanguageState.value != savedLang) {
      currentLanguageState.value = savedLang
      LocaleUtils.applyLocaleToActivity(this)
    }
    val appCtx = applicationContext
    if (isInitialResume) {
      isInitialResume = false
      // コールドスタート直後の初回 onResume では、MainScreen の初回描画・初期フェッチと競合する
      // シングルトン生成や WorkManager / AlarmManager / 警報強制再取得をメインスレッドで実行しない。
      lifecycleScope.launch(Dispatchers.IO) {
        kotlinx.coroutines.delay(2_500L)
        io.github.nemynew.expressiveweather.data.WeatherBackgroundUpdateManager.getInstance(appCtx).onAppForegrounded()
        io.github.nemynew.expressiveweather.data.KikikuruBackgroundMonitor.getInstance(appCtx).onAppForegrounded()
      }
    } else {
      lifecycleScope.launch(Dispatchers.IO) {
        io.github.nemynew.expressiveweather.data.WeatherBackgroundUpdateManager.getInstance(appCtx).onAppForegrounded()
        io.github.nemynew.expressiveweather.data.KikikuruBackgroundMonitor.getInstance(appCtx).onAppForegrounded()
      }
    }
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleWidgetIntent(intent)
    if (BuildConfig.DEBUG) {
      handleTestIntent(intent)
    }
  }

  private fun handleWidgetIntent(intent: android.content.Intent?) {
    if (intent == null) return
    val widgetId = intent.getIntExtra(
      WeatherWidgetUpdater.EXTRA_WIDGET_ID,
      AppWidgetManager.INVALID_APPWIDGET_ID
    )
    val hasWidgetSelectCurrent = intent.hasExtra(WeatherWidgetUpdater.EXTRA_WIDGET_SELECT_CURRENT)
    val cityJson = intent.getStringExtra(WeatherRepository.EXTRA_CITY_JSON)
    val isWidgetAction = intent.action == WeatherWidgetUpdater.ACTION_OPEN_WIDGET_CITY
    if (!hasWidgetSelectCurrent && cityJson.isNullOrBlank() && widgetId == AppWidgetManager.INVALID_APPWIDGET_ID && !isWidgetAction) {
      return
    }

    val storedConfig = if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
      runCatching { WidgetPreferences.getConfig(applicationContext, widgetId) }.getOrNull()
    } else null

    val resolved = resolveWidgetLaunchTarget(
      hasSelectCurrentExtra = hasWidgetSelectCurrent,
      selectCurrentExtra = intent.getBooleanExtra(WeatherWidgetUpdater.EXTRA_WIDGET_SELECT_CURRENT, false),
      cityJsonExtra = cityJson,
      storedConfigUseCurrentLocation = storedConfig?.useCurrentLocation,
      storedConfigPinnedCity = storedConfig?.pinnedCity
    ) ?: return

    // ウィジェット経由で初回起動した場合も、以降の起動で初期設定画面が一瞬表示されないようセットアップ完了を永続化
    WeatherRepository.setSetupCompleted(applicationContext, true)

    // コールドスタート時に MainScreenViewModel の初期都市が東京等に戻らないよう即座に永続化 (#48)
    resolved.second?.let { pinnedCity ->
      WeatherRepository(context = applicationContext).setLastSelectedCity(pinnedCity)
    }

    widgetLaunchState.value = WidgetLaunchRequest(
      eventId = nextWidgetEventId++,
      selectCurrentLocation = resolved.first,
      pinnedCity = resolved.second
    )
  }

  companion object {
    internal fun resolveWidgetLaunchTarget(
      hasSelectCurrentExtra: Boolean,
      selectCurrentExtra: Boolean,
      cityJsonExtra: String?,
      storedConfigUseCurrentLocation: Boolean?,
      storedConfigPinnedCity: City?
    ): Pair<Boolean, City?>? {
      val parsedCity = cityJsonExtra?.takeIf { it.isNotBlank() }?.let { raw ->
        try {
          WeatherJsonSerializer.json.decodeFromString<City>(raw).takeIf { city ->
            city.latitude.isFinite() &&
              city.longitude.isFinite() &&
              city.latitude in -90.0..90.0 &&
              city.longitude in -180.0..180.0
          }
        } catch (_: Exception) {
          null
        }
      }
      val validStoredPinned = storedConfigPinnedCity?.takeIf { city ->
        city.latitude.isFinite() &&
          city.longitude.isFinite() &&
          city.latitude in -90.0..90.0 &&
          city.longitude in -180.0..180.0
      }

      // ウィジェット設定で明示的に都市固定されている場合は、古い PendingIntent や欠落 extra より設定を優先補完 (#48)
      if (storedConfigUseCurrentLocation == false && validStoredPinned != null) {
        return false to (parsedCity ?: validStoredPinned)
      }
      if (hasSelectCurrentExtra && selectCurrentExtra) {
        return true to null
      }
      val pinned = parsedCity ?: validStoredPinned
      if (pinned != null) {
        return false to pinned
      }
      if (storedConfigUseCurrentLocation == true) {
        return true to null
      }
      return null
    }
  }

  private fun handleTestIntent(intent: android.content.Intent?) {
    if (!BuildConfig.DEBUG || intent == null) return
    if (intent.getBooleanExtra("trigger_test_alert", false)) {
      val levelInt = intent.getIntExtra("alert_level", 4)
      val level = io.github.nemynew.expressiveweather.data.AlertLevel.fromLevel(levelInt)
      io.github.nemynew.expressiveweather.data.KikikuruNotificationManager.sendTestNotification(this, level)
    }
    if (intent.getBooleanExtra("open_radar", false)) {
      startActivity(android.content.Intent(this, io.github.nemynew.expressiveweather.ui.screens.RadarDetailActivity::class.java))
    }
    if (intent.getBooleanExtra("open_settings", false)) {
      val section = intent.getStringExtra("settings_section") ?: io.github.nemynew.expressiveweather.ui.screens.SettingsDataHolder.SECTION_ALL
      val settingsIntent = android.content.Intent(this, io.github.nemynew.expressiveweather.ui.screens.SettingsActivity::class.java).apply {
        putExtra("initial_section", section)
      }
      startActivity(settingsIntent)
    }
    if (intent.getBooleanExtra("open_setup", false)) {
      startActivity(android.content.Intent(this, io.github.nemynew.expressiveweather.ui.screens.SetupActivity::class.java))
    }
    if (intent.getBooleanExtra("open_rear_settings", false)) {
      startActivity(android.content.Intent(this, io.github.nemynew.expressiveweather.ui.rear.RearDisplaySettingsActivity::class.java))
    }
    if (intent.hasExtra("test_rain_status")) {
      val statusName = intent.getStringExtra("test_rain_status")
      val status = if (statusName.isNullOrBlank() || statusName == "CLEAR" || statusName == "null") {
        null
      } else {
        io.github.nemynew.expressiveweather.data.RainStatus.entries.firstOrNull { it.name == statusName }
      }
      val mock = if (status != null) io.github.nemynew.expressiveweather.data.PrecipitationAnalyzer.createMock(status) else null
      io.github.nemynew.expressiveweather.ui.main.MainScreenViewModel.staticNowcastOverride.value = mock
      if (mock != null && (mock.status == io.github.nemynew.expressiveweather.data.RainStatus.RAIN_APPROACHING || mock.status == io.github.nemynew.expressiveweather.data.RainStatus.RAINING)) {
        io.github.nemynew.expressiveweather.data.PrecipitationLiveNotificationManager.sendTestNotification(this, mock.status)
      } else {
        io.github.nemynew.expressiveweather.data.PrecipitationLiveNotificationManager.cancel(this)
      }
    }
    if (intent.hasExtra("test_nws_alert")) {
      val enabled = intent.getBooleanExtra("test_nws_alert", false)
      val alerts = if (enabled) io.github.nemynew.expressiveweather.data.NwsAlertRepository.createSampleAlerts() else null
      io.github.nemynew.expressiveweather.ui.main.MainScreenViewModel.staticGlobalAlertsOverride.value = alerts
    }
    if (intent.hasExtra("test_gdacs_alert")) {
      val enabled = intent.getBooleanExtra("test_gdacs_alert", false)
      val alerts = if (enabled) io.github.nemynew.expressiveweather.data.GdacsAlertRepository.createSampleAlerts() else null
      io.github.nemynew.expressiveweather.ui.main.MainScreenViewModel.staticGlobalAlertsOverride.value = alerts
    }
  }
}
