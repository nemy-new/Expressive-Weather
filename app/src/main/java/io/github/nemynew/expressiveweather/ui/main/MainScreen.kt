package io.github.nemynew.expressiveweather.ui.main

import android.content.Intent
import io.github.nemynew.expressiveweather.data.AiChatSourceTarget
import io.github.nemynew.expressiveweather.data.DebugOptionsPolicy
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.nemynew.expressiveweather.ui.components.BackgroundPreviewPill
import io.github.nemynew.expressiveweather.ui.components.BackgroundPreviewSettings
import io.github.nemynew.expressiveweather.ui.screens.SettingsActivity
import io.github.nemynew.expressiveweather.ui.screens.SettingsDataHolder
import io.github.nemynew.expressiveweather.ui.radar.RadarCardSection
import io.github.nemynew.expressiveweather.ui.radar.RadarTileHttpClient
import io.github.nemynew.expressiveweather.theme.ThemeMode
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import io.github.nemynew.expressiveweather.theme.ThemePreset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import io.github.nemynew.expressiveweather.data.AiCoreWeatherSummaryEngine
import io.github.nemynew.expressiveweather.data.WeatherCondition
import io.github.nemynew.expressiveweather.data.AlertSource
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppStrings
import io.github.nemynew.expressiveweather.ui.haptics.ExpressiveHapticPattern
import io.github.nemynew.expressiveweather.ui.haptics.LocalExpressiveHaptics
import io.github.nemynew.expressiveweather.data.getLocalizedLabel
import io.github.nemynew.expressiveweather.data.localizedName
import io.github.nemynew.expressiveweather.data.PrecipitationAnalyzer
import io.github.nemynew.expressiveweather.data.RadarDataSource
import io.github.nemynew.expressiveweather.data.RadarProviderRegistry
import io.github.nemynew.expressiveweather.data.RadarSourceMode
import io.github.nemynew.expressiveweather.theme.ExpressiveWeatherTheme
import io.github.nemynew.expressiveweather.theme.getAtmosphereTheme
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.nemynew.expressiveweather.data.CurrentLocationProvider
import io.github.nemynew.expressiveweather.data.WeatherRepository
import io.github.nemynew.expressiveweather.data.local.WeatherDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import io.github.nemynew.expressiveweather.ui.components.AiWeatherSummaryCard
import io.github.nemynew.expressiveweather.ui.components.BentoCardType
import io.github.nemynew.expressiveweather.ui.components.DashboardTileType
import io.github.nemynew.expressiveweather.ui.components.TabletDashboardGrid
import io.github.nemynew.expressiveweather.ui.components.ExpressiveFloatingToolbar
import io.github.nemynew.expressiveweather.ui.components.ToolbarMode
import io.github.nemynew.expressiveweather.ui.components.HourlyForecastSection
import io.github.nemynew.expressiveweather.ui.components.MorphingWeatherHeader
import io.github.nemynew.expressiveweather.ui.components.RainForegroundOverlay
import io.github.nemynew.expressiveweather.ui.components.SnowForegroundOverlay
import io.github.nemynew.expressiveweather.ui.components.WeatherAtmosphereCanvas
import io.github.nemynew.expressiveweather.ui.components.hasRainAtmosphere
import io.github.nemynew.expressiveweather.ui.util.LocalDeviceTiltState
import io.github.nemynew.expressiveweather.ui.util.rememberDeviceTiltState
import io.github.nemynew.expressiveweather.ui.components.WeatherBentoGrid
import io.github.nemynew.expressiveweather.ui.components.WeatherCacheStatusBadge
import io.github.nemynew.expressiveweather.ui.components.WeatherDashboardSkeleton
import io.github.nemynew.expressiveweather.BuildConfig
import io.github.nemynew.expressiveweather.data.BugReportSnapshot
import io.github.nemynew.expressiveweather.data.RadarRepository
import io.github.nemynew.expressiveweather.ui.components.BugReportCardSection
import io.github.nemynew.expressiveweather.ui.components.WeatherFooterStatusSection
import io.github.nemynew.expressiveweather.ui.components.TabletNavigationRail
import io.github.nemynew.expressiveweather.ui.components.TabletNavigationDrawer
import io.github.nemynew.expressiveweather.ui.components.TabletWeatherHeader
import androidx.compose.ui.zIndex
import io.github.nemynew.expressiveweather.ui.components.WeeklyForecastSection
import io.github.nemynew.expressiveweather.ui.components.KikikuruWarningBanner
import io.github.nemynew.expressiveweather.ui.components.MunicipalityDisasterBanner
import io.github.nemynew.expressiveweather.ui.components.PrecipitationNowcastCard

import io.github.nemynew.expressiveweather.data.RainStatus
import io.github.nemynew.expressiveweather.data.KikikuruBackgroundMonitor
import io.github.nemynew.expressiveweather.data.MunicipalityAlertInfo
import io.github.nemynew.expressiveweather.data.AlertLevel
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.DisasterTargetFlags
import io.github.nemynew.expressiveweather.data.DisasterType
import io.github.nemynew.expressiveweather.data.KikikuruDisasterDetail
import io.github.nemynew.expressiveweather.data.MunicipalityWarningItem
import androidx.compose.material3.Surface
import androidx.compose.ui.text.style.TextOverflow
import android.os.Build
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.GlobalAlertItem
import io.github.nemynew.expressiveweather.ui.screens.AlertDetailActivity
import io.github.nemynew.expressiveweather.ui.screens.AlertDetailDataHolder

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(
    context: Context = LocalContext.current,
    viewModel: MainScreenViewModel = viewModel(
        factory = remember(context) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val database = WeatherDatabase.getInstance(context.applicationContext)
                    return MainScreenViewModel(
                        repository = WeatherRepository(
                            weatherDao = database.weatherDao(),
                            savedCityDao = database.savedCityDao(),
                            context = context.applicationContext
                        ),
                        locationProvider = CurrentLocationProvider(context.applicationContext)
                    ) as T
                }
            }
        }
    ),
    onNavigateToWindDetail: () -> Unit = {},
    onNavigateToTodayDetail: (selectedDay: Int, initialHour: Int?) -> Unit = { _, _ -> },
    onNavigateToHourlyDetail: (initialHour: Int?) -> Unit = {},
    onNavigateToRadarDetail: () -> Unit = {},
    onNavigateToBentoDetail: (card: BentoCardType) -> Unit = {},
    onNavigateToAlertDetail: (AlertSource?) -> Unit = {},
    modifier: Modifier = Modifier,
    backgroundCondition: WeatherCondition? = null,
    backgroundIsDay: Boolean? = null
) {
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setLiveAlertNotificationEnabled(true)
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notif = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notif) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fine = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fine || coarse) {
            viewModel.refreshCurrentLocation()
        }
        requestNotificationPermissionIfNeeded()
    }

    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fine && !coarse) {
            // セットアップ等で手動都市を選んだ直後に不要な位置情報権限ダイアログを出さない
            if (viewModel.uiState.value.selectedCity.id == "current") {
                locationPermissionLauncher.launch(
                    arrayOf(
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } else {
                requestNotificationPermissionIfNeeded()
            }
        } else {
            viewModel.refreshCurrentLocation()
            requestNotificationPermissionIfNeeded()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.startContinuousLocationUpdates()
                    viewModel.refreshCurrentLocation(forceFresh = true)
                    KikikuruBackgroundMonitor.getInstance(context).onAppForegrounded()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.stopContinuousLocationUpdates()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopContinuousLocationUpdates()
        }
    }

    val uiState by viewModel.uiState.collectAsState()

    // 選択中都市のリージョンに応じたレーダー配信元のみ事前接続（不要な他リージョンへの接続を防止）
    LaunchedEffect(uiState.selectedCity.id, uiState.selectedCity.latitude, uiState.selectedCity.longitude) {
        val city = uiState.selectedCity
        val provider = RadarProviderRegistry.resolveProvider(
            mode = RadarSourceMode.AUTO,
            latitude = city.latitude,
            longitude = city.longitude,
            country = city.country
        )
        when (provider) {
            RadarDataSource.JMA_NOWCAST ->
                RadarTileHttpClient.prewarm("https://www.jma.go.jp/bosai/jmatile/")
            RadarDataSource.US_NEXRAD_HRRR ->
                RadarTileHttpClient.prewarm("https://mesonet.agron.iastate.edu/cache/tile.py/1.0.0/nexrad-n0q-900913/4/3/6.png")
            RadarDataSource.RAIN_VIEWER ->
                RadarTileHttpClient.prewarm("https://tilecache.rainviewer.com")
        }
    }
    var toolbarMode by rememberSaveable { mutableStateOf(ToolbarMode.NORMAL) }
    var isTabletPanelExpanded by rememberSaveable { mutableStateOf(false) }
    // 表示している地域が昼間か夜かに基づいてダークモード/ライトモードを自動判定
    // 昼間の地域なら端末設定にかかわらずライトモード、夜の地域ならダークモードになる
    var previewCondition by rememberSaveable {
        mutableStateOf(if (DebugOptionsPolicy.isAvailable) backgroundCondition else null)
    }
    var previewIsDay by rememberSaveable {
        mutableStateOf(if (DebugOptionsPolicy.isAvailable) backgroundIsDay else null)
    }
    val repoPreview by WeatherRepository.previewConditionOverride.collectAsState()
    LaunchedEffect(repoPreview) {
        if (DebugOptionsPolicy.isAvailable) {
            repoPreview?.let { (cond, isD) ->
                previewCondition = cond
                previewIsDay = isD
            }
        } else {
            previewCondition = null
            previewIsDay = null
        }
    }
    var liveClockMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uiState.weatherData?.sunSchedule) {
        liveClockMillis = System.currentTimeMillis()
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            liveClockMillis = System.currentTimeMillis()
        }
    }
    var lastKnownIsDay by remember {
        mutableStateOf(ThemeMode.resolveEffectiveIsDay(uiState.weatherData, nowMillis = liveClockMillis))
    }
    LaunchedEffect(uiState.weatherData, liveClockMillis) {
        uiState.weatherData?.let { w ->
            lastKnownIsDay = w.resolveLiveIsDay(liveClockMillis)
        }
    }
    val isDay = if (previewCondition != null) {
        previewIsDay ?: ThemeMode.resolveEffectiveIsDay(uiState.weatherData, lastKnownIsDay = lastKnownIsDay, nowMillis = liveClockMillis)
    } else {
        ThemeMode.resolveEffectiveIsDay(uiState.weatherData, lastKnownIsDay = lastKnownIsDay, nowMillis = liveClockMillis)
    }
    val isSystemDark = isSystemInDarkTheme()
    val isDark = ThemeMode.resolveIsDark(
        themeMode = uiState.themeMode,
        isDay = isDay,
        isSystemDark = isSystemDark
    )
    val condition = previewCondition ?: uiState.weatherData?.condition ?: WeatherCondition.CLEAR

    ExpressiveWeatherTheme(
        darkTheme = isDark,
        weatherCondition = condition,
        weatherAdaptiveColor = uiState.weatherAdaptiveThemeEnabled,
        themePreset = uiState.themePreset,
        accentColorMode = uiState.accentColorMode,
        frostedGlassOpacity = uiState.frostedGlassOpacity,
        language = uiState.language
    ) {
        val tiltState = rememberDeviceTiltState()

        CompositionLocalProvider(
            LocalAppLanguage provides uiState.language,
            LocalAppStrings provides uiState.language.strings,
            LocalDeviceTiltState provides tiltState
        ) {
            val strings = LocalAppStrings.current
            val colorScheme = MaterialTheme.colorScheme
            val atmosphere = getAtmosphereTheme(condition, colorScheme, isDay = isDay)

            val backgroundHazeState = remember { HazeState() }
            val toolbarHazeState = remember { HazeState() }

            BoxWithConstraints(
                modifier = modifier.fillMaxSize()
            ) {
                val isTabletLayout = maxWidth >= 600.dp
                val isWideLandscapeTablet = maxWidth >= 900.dp && maxWidth > maxHeight

                // Haze の入力を背景レイヤーだけに限定し、タイル自身をぼかし元へ混ぜない。
                // 下部フローティングツールバー用には背景(zIndex=0)＋カード群(zIndex=1)を合成する toolbarHazeState にも登録する。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(backgroundHazeState)
                        .hazeSource(toolbarHazeState, zIndex = 0f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(atmosphere.skyGradient)
                    )

                    if (uiState.themePreset != ThemePreset.WEATHER) {
                        // 固定テーマカラー選択時は、テーマカラーを極薄くオーバーレイして色調を調和
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            colorScheme.primary.copy(alpha = 0.08f),
                                            colorScheme.surfaceTint.copy(alpha = 0.04f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }

                    val hasCrispAtmosphere = condition.isPrecipitating

                    // ローディング直後のスケルトン中は重い全画面ブラー＆背景Canvasを省略し、データ反映後に描画
                    if (uiState.weatherData != null) {
                        WeatherAtmosphereCanvas(
                            condition = condition,
                            atmosphere = atmosphere,
                            tiltState = tiltState,
                            windSpeedKmH = uiState.weatherData?.windSpeedKmH ?: 0.0,
                            precipitationMm = uiState.weatherData?.precipitationMm ?: 0.0,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (hasCrispAtmosphere) Modifier else Modifier.blur(26.dp))
                        )
                    }

                    // Frosted glass diffusion & Day/Night dimming layer
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (!isDay) {
                                    Color.Black.copy(alpha = 0.32f) // 夜間地域のダーク減光
                                } else {
                                    Color.White.copy(alpha = 0.05f) // 昼間地域の上質な光拡散フロスト
                                }
                            )
                    )
                }

                // Main content
                val expressHaptics = LocalExpressiveHaptics.current
                var wasRefreshing by remember { mutableStateOf(false) }
                LaunchedEffect(uiState.isRefreshing, uiState.errorMessage) {
                    if (wasRefreshing && !uiState.isRefreshing) {
                        if (uiState.errorMessage != null) {
                            expressHaptics.play(ExpressiveHapticPattern.ERROR_REJECT)
                        } else {
                            expressHaptics.play(ExpressiveHapticPattern.REFRESH_SUCCESS)
                        }
                    }
                    wasRefreshing = uiState.isRefreshing
                }

                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                val activeWeatherSignatureKey = remember(previewCondition, uiState.weatherData?.city?.id, uiState.weatherData?.condition) {
                    previewCondition?.let { "preview:${it.name}" }
                        ?: uiState.weatherData?.let { "${it.city.id}:${it.condition.name}" }
                }
                var lastPlayedSignatureKey by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(activeWeatherSignatureKey, lifecycleOwner) {
                    val key = activeWeatherSignatureKey ?: return@LaunchedEffect
                    lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                        if (lastPlayedSignatureKey != key) {
                            lastPlayedSignatureKey = key
                            expressHaptics.playWeatherSignature(condition)
                        }
                    }
                }

                // 雨天時は表示開始時に短時間のみ雨粒の質感ハプティクスを再生（バッテリー・LRA消耗を防ぐため有限回数で終了）
                LaunchedEffect(activeWeatherSignatureKey, condition, lifecycleOwner) {
                    if (condition == WeatherCondition.RAIN || condition == WeatherCondition.HEAVY_RAIN) {
                        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                            val isHeavy = condition == WeatherCondition.HEAVY_RAIN
                            val intervalsMs = if (isHeavy) {
                                longArrayOf(190L, 280L, 150L, 340L, 220L)
                            } else {
                                longArrayOf(340L, 520L, 260L, 480L, 380L)
                            }
                            val strengths = if (isHeavy) {
                                floatArrayOf(0.84f, 0.96f, 0.80f, 0.98f, 0.86f)
                            } else {
                                floatArrayOf(0.76f, 0.88f, 0.72f, 0.92f, 0.78f)
                            }
                            kotlinx.coroutines.delay(550L)
                            for (step in strengths.indices) {
                                expressHaptics.playRaindropPulse(strengths[step])
                                kotlinx.coroutines.delay(intervalsMs[step])
                            }
                        }
                    }
                }

                val onSelectCityAction: (io.github.nemynew.expressiveweather.data.City, Boolean) -> Unit = { city, fromSearch ->
                    if (city.id == uiState.defaultCity.id || city.id == "current") {
                        val fine = ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(
                            context,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!fine && !coarse) {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            viewModel.selectCurrentLocation()
                        }
                    } else {
                        viewModel.selectCity(city, fromSearch)
                    }
                }

                LaunchedEffect(uiState.showCitySheet, isTabletLayout) {
                    if (uiState.showCitySheet) {
                        if (isTabletLayout) {
                            isTabletPanelExpanded = true
                        } else {
                            toolbarMode = ToolbarMode.SAVED_CITIES
                        }
                        viewModel.closeCitySheet()
                    }
                }

                val openSettingsSection: (String) -> Unit = { section ->
                    SettingsDataHolder.weatherData = uiState.weatherData
                    SettingsDataHolder.language = uiState.language
                    SettingsDataHolder.initialSection = section
                    val intent = Intent(context, SettingsActivity::class.java).apply {
                        putExtra("initial_section", section)
                    }
                    context.startActivity(intent)
                }

                val launchSettings: () -> Unit = {
                    openSettingsSection(SettingsDataHolder.SECTION_ALL)
                }

                // キキクルテストモード用: 4大キキクル（大雨・土砂・浸水・洪水）全情報＆多言語対応モックデータ
                val testKikikuruAlertInfo = remember(uiState.language) {
                    val cityName = when (uiState.language) {
                        AppLanguage.ENGLISH -> "Chiyoda (Test)"
                        AppLanguage.KOREAN -> "지요다구 (테스트)"
                        AppLanguage.SIMPLIFIED_CHINESE -> "千代田区 (测试)"
                        AppLanguage.TRADITIONAL_CHINESE -> "千代田區 (測試)"
                        AppLanguage.SPANISH -> "Chiyoda (Prueba)"
                        AppLanguage.FRENCH -> "Chiyoda (Test)"
                        AppLanguage.PORTUGUESE -> "Chiyoda (Teste)"
                        AppLanguage.RUSSIAN -> "Тиёда (Тест)"
                        AppLanguage.VIETNAMESE -> "Chiyoda (Thử nghiệm)"
                        AppLanguage.ITALIAN -> "Chiyoda (Test)"
                        AppLanguage.JAPANESE -> "千代田区 (テスト)"
                    }
                    val mockHeadline = when (uiState.language) {
                        AppLanguage.ENGLISH -> "【Alert Level 4 Equivalent】Extremely dangerous situation. Life-threatening disasters may occur at any moment."
                        AppLanguage.KOREAN -> "【경계 단계 4 상당】생명에 위험이 닥칠 수 있는 산사태·침수 피해가 언제 발생해도 이상하지 않은 매우 위험한 상황입니다."
                        AppLanguage.SIMPLIFIED_CHINESE -> "【相当于警戒等级4】情况极其危险，危及生命的重大灾害随时可能发生。"
                        AppLanguage.TRADITIONAL_CHINESE -> "【相當於警戒等級4】情況極其危險，危及生命的重大災害隨時可能發生。"
                        AppLanguage.SPANISH -> "【Equivalente a Nivel de Alerta 4】Situación extremadamente peligrosa. Pueden ocurrir desastres potencialmente mortales en cualquier momento."
                        AppLanguage.FRENCH -> "【Équivalent Niveau d'alerte 4】Situation extrêmement dangereuse. Des catastrophes mettant la vie en danger peuvent survenir à tout moment."
                        AppLanguage.PORTUGUESE -> "【Equivalente ao Nível de Alerta 4】Situação extremamente perigosa. Desastres com risco de vida podem ocorrer a qualquer momento."
                        AppLanguage.RUSSIAN -> "【Соответствует уровню угрозы 4】Чрезвычайно опасная ситуация. Угрожающие жизни бедствия могут произойти в любой момент."
                        AppLanguage.VIETNAMESE -> "【Tương đương Mức cảnh báo 4】Tình huống cực kỳ nguy hiểm. Thiên tai đe dọa tính mạng có thể xảy ra bất cứ lúc nào."
                        AppLanguage.ITALIAN -> "【Equivalente a Livello di allerta 4】Situazione estremamente pericolosa. Disastri mortali possono verificarsi in qualsiasi momento."
                        AppLanguage.JAPANESE -> "【警戒レベル４相当】これは、命に危険が及ぶ土砂災害や浸水害がいつ発生してもおかしくない極めて危険な状況です。"
                    }
                    MunicipalityAlertInfo(
                        municipalityCode = "1310100",
                        municipalityName = cityName,
                        prefectureCode = "130000",
                        prefectureName = "東京都",
                        alertLevel = AlertLevel.LEVEL_4,
                        disasterFlags = DisasterTargetFlags(
                            heavyRain = true,
                            landslide = true,
                            inundation = true,
                            flood = true
                        ),
                        activeWarnings = listOf(
                            MunicipalityWarningItem("03", "大雨警報", "発表", isWarning = true),
                            MunicipalityWarningItem("04", "洪水警報", "発表", isWarning = true),
                            MunicipalityWarningItem("14", "雷注意報", "継続", isWarning = false)
                        ),
                        headlineText = mockHeadline,
                        targetDisasterPrimary = DisasterType.HEAVY_RAIN,
                        disasterDetails = listOf(
                            KikikuruDisasterDetail(
                                disasterType = DisasterType.HEAVY_RAIN,
                                alertLevel = AlertLevel.LEVEL_4,
                                activeWarnings = listOf(MunicipalityWarningItem("03", "大雨警報", "発表", isWarning = true)),
                                headlineText = mockHeadline
                            ),
                            KikikuruDisasterDetail(
                                disasterType = DisasterType.LANDSLIDE,
                                alertLevel = AlertLevel.LEVEL_4,
                                activeWarnings = listOf(MunicipalityWarningItem("03", "大雨警報", "発表", isWarning = true)),
                                headlineText = mockHeadline
                            ),
                            KikikuruDisasterDetail(
                                disasterType = DisasterType.INUNDATION,
                                alertLevel = AlertLevel.LEVEL_3,
                                activeWarnings = listOf(MunicipalityWarningItem("03", "大雨警報", "発表", isWarning = true)),
                                headlineText = mockHeadline
                            ),
                            KikikuruDisasterDetail(
                                disasterType = DisasterType.FLOOD,
                                alertLevel = AlertLevel.LEVEL_2,
                                activeWarnings = listOf(MunicipalityWarningItem("04", "洪水注意報", "発表", isWarning = false)),
                                headlineText = mockHeadline
                            )
                        )
                    )
                }

                val navigateToAlertDetailPage: (AlertSource?, WeatherData?, MunicipalityAlertInfo?, List<GlobalAlertItem>) -> Unit = { source, wData, aInfo, gAlerts ->
                    val targetCity = wData?.city ?: uiState.selectedCity
                    AlertDetailDataHolder.set(
                        weather = wData,
                        city = targetCity,
                        language = uiState.language,
                        weatherAdaptiveThemeEnabled = uiState.weatherAdaptiveThemeEnabled,
                        themePreset = uiState.themePreset,
                        themeMode = uiState.themeMode,
                        alertInfo = aInfo,
                        jmaWarnings = wData?.jmaWarnings.orEmpty(),
                        jmaOverviewText = wData?.jmaOverviewText,
                        globalAlerts = gAlerts,
                        targetSource = source
                    )
                    val intent = Intent(context, AlertDetailActivity::class.java).apply {
                        if (source != null) {
                            putExtra(AlertDetailActivity.EXTRA_SOURCE, source.name)
                        }
                        putExtra(WeatherRepository.EXTRA_CITY_JSON, WeatherRepository.encodeCityJson(targetCity))
                    }
                    context.startActivity(intent)
                    onNavigateToAlertDetail(source)
                }

                // AI チャットのソースリンク遷移（他都市指定時はその都市の WeatherData / City で直接詳細画面を開く）
                val handleAiSourceNavigation: (AiChatSourceTarget, WeatherData, MunicipalityAlertInfo?, List<GlobalAlertItem>) -> Unit = { target, primaryWeather, primaryAlertInfo, primaryGlobalAlerts ->
                    when (target) {
                        is AiChatSourceTarget.CityWeather -> {
                            viewModel.selectCity(target.city, fromSearch = true)
                        }
                        is AiChatSourceTarget.RadarDetail -> {
                            val targetCity = target.city
                            if (targetCity == null) {
                                onNavigateToRadarDetail()
                            } else {
                                val targetWeather = target.weatherData
                                io.github.nemynew.expressiveweather.ui.radar.RadarDataHolder.set(
                                    city = targetCity,
                                    latitude = targetCity.latitude,
                                    longitude = targetCity.longitude,
                                    cityName = targetCity.localizedName(uiState.language),
                                    country = targetCity.country,
                                    radarResponse = null,
                                    language = uiState.language,
                                    weatherAdaptiveThemeEnabled = uiState.weatherAdaptiveThemeEnabled,
                                    themePreset = uiState.themePreset,
                                    themeMode = uiState.themeMode,
                                    isDay = targetWeather?.resolveLiveIsDay() ?: true,
                                    isRadarDebugZoomEnabled = uiState.isRadarDebugZoomEnabled,
                                    showAllJapanRadarLayers = uiState.showAllJapanRadarLayers,
                                    weatherCondition = targetWeather?.condition
                                )
                                val intent = Intent(context, io.github.nemynew.expressiveweather.ui.screens.RadarDetailActivity::class.java).apply {
                                    putExtra(WeatherRepository.EXTRA_CITY_JSON, WeatherRepository.encodeCityJson(targetCity))
                                    putExtra("extra_lat", targetCity.latitude)
                                    putExtra("extra_lon", targetCity.longitude)
                                    putExtra("city_name", targetCity.localizedName(uiState.language))
                                }
                                context.startActivity(intent)
                            }
                        }
                        is AiChatSourceTarget.HourlyDetail -> {
                            val targetCity = target.city
                            if (targetCity == null) {
                                onNavigateToHourlyDetail(target.initialHour)
                            } else {
                                io.github.nemynew.expressiveweather.ui.screens.HourlyDetailDataHolder.set(
                                    weather = target.weatherData,
                                    city = targetCity,
                                    language = uiState.language,
                                    temperatureUnit = uiState.temperatureUnit,
                                    windSpeedUnit = uiState.windSpeedUnit,
                                    weatherAdaptiveThemeEnabled = uiState.weatherAdaptiveThemeEnabled,
                                    themePreset = uiState.themePreset,
                                    themeMode = uiState.themeMode,
                                    initialSelectedHour = target.initialHour
                                )
                                val intent = Intent(context, io.github.nemynew.expressiveweather.ui.screens.HourlyDetailActivity::class.java).apply {
                                    putExtra(WeatherRepository.EXTRA_CITY_JSON, WeatherRepository.encodeCityJson(targetCity))
                                    target.initialHour?.let { putExtra(WeatherRepository.EXTRA_INITIAL_HOUR, it) }
                                }
                                context.startActivity(intent)
                            }
                        }
                        is AiChatSourceTarget.TodayWeeklyDetail -> {
                            val targetCity = target.city
                            if (targetCity == null) {
                                onNavigateToTodayDetail(target.initialDayIndex, null)
                            } else {
                                io.github.nemynew.expressiveweather.ui.screens.TodayDetailDataHolder.set(
                                    weather = target.weatherData,
                                    city = targetCity,
                                    language = uiState.language,
                                    temperatureUnit = uiState.temperatureUnit,
                                    windSpeedUnit = uiState.windSpeedUnit,
                                    weatherAdaptiveThemeEnabled = uiState.weatherAdaptiveThemeEnabled,
                                    themePreset = uiState.themePreset,
                                    themeMode = uiState.themeMode,
                                    initialSelectedDay = target.initialDayIndex,
                                    initialSelectedHour = null
                                )
                                val intent = Intent(context, io.github.nemynew.expressiveweather.ui.screens.TodayDetailActivity::class.java).apply {
                                    putExtra(WeatherRepository.EXTRA_CITY_JSON, WeatherRepository.encodeCityJson(targetCity))
                                    putExtra(WeatherRepository.EXTRA_INITIAL_DAY, target.initialDayIndex)
                                }
                                context.startActivity(intent)
                            }
                        }
                        is AiChatSourceTarget.WindDetail -> {
                            val targetCity = target.city
                            if (targetCity == null) {
                                onNavigateToWindDetail()
                            } else {
                                io.github.nemynew.expressiveweather.ui.screens.WindDetailDataHolder.set(
                                    weather = target.weatherData,
                                    city = targetCity,
                                    language = uiState.language,
                                    windSpeedUnit = uiState.windSpeedUnit,
                                    weatherAdaptiveThemeEnabled = uiState.weatherAdaptiveThemeEnabled,
                                    themePreset = uiState.themePreset,
                                    themeMode = uiState.themeMode
                                )
                                val intent = Intent(context, io.github.nemynew.expressiveweather.ui.screens.WindDetailActivity::class.java).apply {
                                    putExtra(WeatherRepository.EXTRA_CITY_JSON, WeatherRepository.encodeCityJson(targetCity))
                                }
                                context.startActivity(intent)
                            }
                        }
                        is AiChatSourceTarget.AlertDetail -> {
                            val w = target.weatherData ?: primaryWeather
                            val aInfo = if (target.weatherData != null) target.weatherData.alertInfo else primaryAlertInfo
                            val gAlerts = if (target.weatherData != null) target.weatherData.globalAlerts else primaryGlobalAlerts
                            navigateToAlertDetailPage(null, w, aInfo, gAlerts)
                        }
                        is AiChatSourceTarget.BentoDetail -> {
                            BentoCardType.entries.firstOrNull { it.name == target.cardTypeName }?.let { card ->
                                val targetCity = target.city
                                if (targetCity == null) {
                                    onNavigateToBentoDetail(card)
                                } else {
                                    io.github.nemynew.expressiveweather.ui.screens.BentoDetailDataHolder.set(
                                        weather = target.weatherData,
                                        city = targetCity,
                                        cardType = card,
                                        language = uiState.language,
                                        temperatureUnit = uiState.temperatureUnit,
                                        windSpeedUnit = uiState.windSpeedUnit,
                                        weatherAdaptiveThemeEnabled = uiState.weatherAdaptiveThemeEnabled,
                                        themePreset = uiState.themePreset,
                                        themeMode = uiState.themeMode
                                    )
                                    val intent = Intent(context, io.github.nemynew.expressiveweather.ui.screens.BentoDetailActivity::class.java).apply {
                                        putExtra(io.github.nemynew.expressiveweather.ui.screens.BentoDetailActivity.EXTRA_CARD_TYPE, card.name)
                                        putExtra(WeatherRepository.EXTRA_CITY_JSON, WeatherRepository.encodeCityJson(targetCity))
                                    }
                                    context.startActivity(intent)
                                }
                            }
                        }
                    }
                }

                if (isTabletLayout) {
                    var shouldFocusTabletSearch by remember { mutableStateOf(false) }
                    var isTabletEditMode by rememberSaveable { mutableStateOf(false) }

                    if (isTabletPanelExpanded) {
                        BackHandler {
                            isTabletPanelExpanded = false
                        }
                    } else if (isTabletEditMode) {
                        BackHandler {
                            isTabletEditMode = false
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            // Left Collapsed Side Rail (Always 76dp steady)
                            TabletNavigationRail(
                                onExpandClick = {
                                    shouldFocusTabletSearch = false
                                    isTabletPanelExpanded = true
                                },
                                onAddLocationClick = {
                                    shouldFocusTabletSearch = true
                                    isTabletPanelExpanded = true
                                },
                                isEditMode = isTabletEditMode,
                                onToggleEditMode = {
                                    expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                                    isTabletEditMode = !isTabletEditMode
                                },
                                onSettingsClick = launchSettings
                            )

                        // Right Content Area
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            if (uiState.weatherData != null) {
                                val weather = uiState.weatherData!!
                                val tabletScrollState = rememberScrollState()
                                val pullToRefreshState = rememberPullToRefreshState()
                                val pullThresholdCrossed by remember {
                                    derivedStateOf { pullToRefreshState.distanceFraction >= 1f }
                                }
                                var wasPullThresholdCrossed by remember { mutableStateOf(false) }
                                LaunchedEffect(pullThresholdCrossed) {
                                    if (pullThresholdCrossed && !wasPullThresholdCrossed && !uiState.isRefreshing) {
                                        expressHaptics.play(ExpressiveHapticPattern.PULL_REFRESH_TRIGGER)
                                    }
                                    wasPullThresholdCrossed = pullThresholdCrossed
                                }

                                PullToRefreshBox(
                                    isRefreshing = uiState.isRefreshing,
                                    onRefresh = {
                                        expressHaptics.play(ExpressiveHapticPattern.PULL_REFRESH_TRIGGER)
                                        viewModel.refreshWeather()
                                    },
                                    state = pullToRefreshState,
                                    modifier = Modifier.fillMaxSize(),
                                    indicator = {
                                        PullToRefreshDefaults.LoadingIndicator(
                                            state = pullToRefreshState,
                                            isRefreshing = uiState.isRefreshing,
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .statusBarsPadding()
                                                .padding(top = 8.dp)
                                        )
                                    }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(tabletScrollState)
                                            .statusBarsPadding()
                                            .navigationBarsPadding()
                                            .padding(horizontal = 20.dp)
                                            .padding(bottom = 32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                        Column(
                                            modifier = Modifier
                                                .widthIn(max = if (isWideLandscapeTablet) 1000.dp else 960.dp)
                                                .fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            // 1. Tablet Wide Weather Header (City, FeelsLike/MinMax, Big Temp + Icon)
                                            val isTabletCityDefault = weather.city.id == uiState.defaultCity.id ||
                                                    (weather.city.latitude == uiState.defaultCity.latitude && weather.city.longitude == uiState.defaultCity.longitude) ||
                                                    weather.city.id == "current"
                                            val isTabletCitySaved = uiState.savedCities.any {
                                                it.id == weather.city.id || (it.latitude == weather.city.latitude && it.longitude == weather.city.longitude)
                                            }
                                            TabletWeatherHeader(
                                                weather = weather,
                                                temperatureUnit = uiState.temperatureUnit,
                                                atmosphere = atmosphere,
                                                isSaved = isTabletCitySaved,
                                                isDefault = isTabletCityDefault,
                                                onToggleSave = {
                                                    if (isTabletCitySaved) {
                                                        viewModel.removeSavedCity(weather.city)
                                                    } else {
                                                        viewModel.saveCity(weather.city)
                                                    }
                                                }
                                            )

                                            // Cache Status Badge
                                            WeatherCacheStatusBadge(
                                                fetchedAtMillis = weather.fetchedAtMillis,
                                                isFromCache = uiState.isFromCache,
                                                isStale = uiState.isStale,
                                                isRefreshing = uiState.isRefreshing,
                                                onRefresh = { viewModel.refreshWeather() },
                                                modifier = Modifier.align(Alignment.CenterHorizontally)
                                            )

                                            // Kikikuru Alert Warning Banner
                                            val currentAlertInfo = if (uiState.isKikikuruTestEnabled) testKikikuruAlertInfo else (uiState.currentAlert ?: weather.alertInfo)
                                            KikikuruWarningBanner(
                                                alertInfo = currentAlertInfo,
                                                onNavigateToRadar = { targetLayerId ->
                                                    onNavigateToRadarDetail()
                                                }
                                            )

                                            val activeGlobalAlertsTablet = (uiState.globalAlertsOverride ?: weather.globalAlerts)
                                                .filter { uiState.isGdacsAlertsEnabled || it.source != AlertSource.GDACS }
                                            MunicipalityDisasterBanner(
                                                alertInfo = currentAlertInfo,
                                                jmaWarnings = weather.jmaWarnings,
                                                jmaOverviewText = weather.jmaOverviewText,
                                                globalAlerts = activeGlobalAlertsTablet,
                                                onAlertClick = { source ->
                                                    navigateToAlertDetailPage(source, weather, currentAlertInfo, activeGlobalAlertsTablet)
                                                },
                                                onBannerClick = {
                                                    navigateToAlertDetailPage(null, weather, currentAlertInfo, activeGlobalAlertsTablet)
                                                }
                                            )

                                            // 雨が降る見込み（降雨予測）を事前計算し、AI にも最新の警報・降水状態を渡す
                                            val rawNowcastTablet = uiState.precipitationNowcastOverride ?: weather.precipitationNowcast
                                            val isRainWeatherTablet = PrecipitationAnalyzer.isRainWeather(weather)
                                            val activeNowcastTablet = if (rawNowcastTablet != null && rawNowcastTablet.status != RainStatus.DRY) {
                                                rawNowcastTablet
                                            } else if (isRainWeatherTablet) {
                                                PrecipitationAnalyzer.createFallbackRainNowcast(weather)
                                            } else {
                                                rawNowcastTablet
                                            }
                                            val effectiveWeatherForAiTablet = remember(
                                                weather,
                                                currentAlertInfo,
                                                activeGlobalAlertsTablet,
                                                activeNowcastTablet
                                            ) {
                                                weather.copy(
                                                    alertInfo = currentAlertInfo,
                                                    globalAlerts = activeGlobalAlertsTablet,
                                                    precipitationNowcast = activeNowcastTablet
                                                )
                                            }

                                            // Android AICore (Gemini Nano) 専用天気サマリー＆チャット（対応端末でもレイアウト編集から非表示可能）
                                            val hasAiCorePkgTablet = remember(context) {
                                                AiCoreWeatherSummaryEngine.hasAiCorePackage(context)
                                            }
                                            if (uiState.isAiWeatherSummaryEnabled && uiState.isHomeAiSummaryVisible) {
                                                AiWeatherSummaryCard(
                                                    weather = effectiveWeatherForAiTablet,
                                                    temperatureUnit = uiState.temperatureUnit,
                                                    windSpeedUnit = uiState.windSpeedUnit,
                                                    atmosphere = atmosphere,
                                                    condition = condition,
                                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                                    hazeState = backgroundHazeState,
                                                    isEditMode = isTabletEditMode,
                                                    onHideInEditMode = {
                                                        viewModel.setHomeSectionVisibility(aiSummary = false)
                                                    },
                                                    onNavigateSource = { target ->
                                                        handleAiSourceNavigation(target, weather, currentAlertInfo, activeGlobalAlertsTablet)
                                                    }
                                                )
                                            }

                                            // 雨が降る見込み（降雨予測：従来どおり最上部に全幅スリム表示）
                                            if (activeNowcastTablet != null && activeNowcastTablet.status != RainStatus.DRY) {
                                                PrecipitationNowcastCard(
                                                    nowcast = activeNowcastTablet,
                                                    isDark = isDark,
                                                    condition = condition,
                                                    hazeState = backgroundHazeState,
                                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                                    isTestOverride = uiState.precipitationNowcastOverride != null,
                                                    onCardClick = onNavigateToRadarDetail,
                                                    onRadarClick = onNavigateToRadarDetail,
                                                    onCycleTestMode = { viewModel.cyclePrecipitationDemoState() }
                                                )
                                            }

                                            // 時間別の天気（従来どおり最上部に全幅横長表示）
                                            if (uiState.isHomeHourlyVisible) {
                                                HourlyForecastSection(
                                                    hourlyList = weather.hourlyForecast,
                                                    selectedHour = uiState.selectedHour?.hour,
                                                    temperatureUnit = uiState.temperatureUnit,
                                                    atmosphere = atmosphere,
                                                    onHourSelected = {
                                                        viewModel.selectHourlyForecast(it)
                                                        onNavigateToHourlyDetail(it.hour)
                                                    },
                                                    onCardClick = {
                                                        onNavigateToHourlyDetail(uiState.selectedHour?.hour)
                                                    },
                                                    condition = condition,
                                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                                    hazeState = backgroundHazeState
                                                )
                                            }

                                            // 統合 4 カラム自由配置グリッド（週間予報 2x1 + フル地図レーダー 2x1 + Bento 1x1 最大 4 列）
                                            val visibleDashboardTiles = remember(
                                                uiState.tabletDashboardOrder,
                                                uiState.hiddenBentoCards,
                                                uiState.isHomeWeeklyVisible,
                                                uiState.isHomeRadarVisible
                                            ) {
                                                uiState.tabletDashboardOrder.filter { tile ->
                                                    val bento = tile.bentoCardType
                                                    when {
                                                        bento != null -> bento !in uiState.hiddenBentoCards
                                                        tile == DashboardTileType.WEEKLY_FORECAST -> uiState.isHomeWeeklyVisible
                                                        tile == DashboardTileType.RADAR -> uiState.isHomeRadarVisible
                                                        else -> true
                                                    }
                                                }
                                            }
                                            val hiddenRestoreTiles = remember(
                                                uiState.tabletDashboardOrder,
                                                uiState.hiddenBentoCards,
                                                uiState.isHomeWeeklyVisible,
                                                uiState.isHomeRadarVisible
                                            ) {
                                                uiState.tabletDashboardOrder.filter { tile ->
                                                    val bento = tile.bentoCardType
                                                    when {
                                                        bento != null -> bento in uiState.hiddenBentoCards
                                                        tile == DashboardTileType.WEEKLY_FORECAST -> !uiState.isHomeWeeklyVisible
                                                        tile == DashboardTileType.RADAR -> !uiState.isHomeRadarVisible
                                                        else -> false
                                                    }
                                                }
                                            }

                                            TabletDashboardGrid(
                                                weather = weather,
                                                selectedCity = uiState.selectedCity,
                                                atmosphere = atmosphere,
                                                condition = condition,
                                                visibleTiles = visibleDashboardTiles,
                                                hiddenRestoreTiles = hiddenRestoreTiles,
                                                tileSpanYOverrides = uiState.tabletTileSpanYOverrides,
                                                isEditMode = isTabletEditMode,
                                                isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                                hazeState = backgroundHazeState,
                                                isColorful = uiState.isColorfulShapesEnabled,
                                                temperatureUnit = uiState.temperatureUnit,
                                                windSpeedUnit = uiState.windSpeedUnit,
                                                showRadarSourceBadge = uiState.isRadarDebugSourceEnabled,
                                                showRadarZoomBadge = uiState.isRadarDebugZoomEnabled,
                                                onOrderChange = { viewModel.updateTabletDashboardOrder(it) },
                                                onToggleTileSpanY = { viewModel.toggleTabletTileSpanY(it) },
                                                onSetTileVisibility = { tile, visible ->
                                                    viewModel.setDashboardTileVisibility(tile, visible)
                                                },
                                                onResetLayout = { viewModel.resetTabletDashboardLayout() },
                                                onExitEditMode = { isTabletEditMode = false },
                                                onWeeklyDayClick = { dayIndex ->
                                                    onNavigateToTodayDetail(dayIndex, null)
                                                },
                                                onRadarClick = onNavigateToRadarDetail,
                                                showRestoreAiSummary = hasAiCorePkgTablet && uiState.isAiWeatherSummaryEnabled && !uiState.isHomeAiSummaryVisible,
                                                onRestoreAiSummary = {
                                                    viewModel.setHomeSectionVisibility(aiSummary = true)
                                                },
                                                scrollState = tabletScrollState,
                                                onBentoCardClick = { card ->
                                                    if (card == BentoCardType.WIND) {
                                                        onNavigateToWindDetail()
                                                    } else {
                                                        onNavigateToBentoDetail(card)
                                                    }
                                                }
                                            )

                                            // Footer Status
                                            WeatherFooterStatusSection(
                                                weather = weather,
                                                isFromCache = uiState.isFromCache,
                                                isStale = uiState.isStale,
                                                isRefreshing = uiState.isRefreshing,
                                                onRefresh = { viewModel.refreshWeather() },
                                                condition = condition,
                                                isDark = isDark,
                                                isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                                hazeState = backgroundHazeState
                                            )

                                            // Pre-release Bug Report Card (below all tiles)
                                            if (BuildConfig.ENABLE_PRE_RELEASE_BUG_REPORT) {
                                                BugReportCardSection(
                                                    snapshotProvider = {
                                                        BugReportSnapshot.fromCurrentState(
                                                            weather = weather,
                                                            language = uiState.language,
                                                            themeMode = uiState.themeMode,
                                                            themePreset = uiState.themePreset,
                                                            temperatureUnit = uiState.temperatureUnit,
                                                            windSpeedUnit = uiState.windSpeedUnit,
                                                            radarSourceMode = RadarRepository.getInstance(context).getSourceMode(),
                                                            isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                                            isFromCache = uiState.isFromCache,
                                                            isStale = uiState.isStale
                                                        )
                                                    },
                                                    condition = condition,
                                                    isDark = isDark,
                                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                                    hazeState = backgroundHazeState
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))
                                        }
                                    }
                                }
                            } else if (uiState.errorMessage != null) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Thunderstorm,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(56.dp)
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = uiState.errorMessage ?: strings.errorOccurred,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(modifier = Modifier.height(20.dp))
                                        androidx.compose.material3.Button(
                                            onClick = { viewModel.refreshWeather() },
                                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                                containerColor = Color.White,
                                                contentColor = Color(0xFF1E1A18)
                                            )
                                        ) {
                                            Text(strings.retry, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                val skeletonTabletVisibleTiles = remember(
                                    uiState.tabletDashboardOrder,
                                    uiState.hiddenBentoCards,
                                    uiState.isHomeWeeklyVisible,
                                    uiState.isHomeRadarVisible
                                ) {
                                    uiState.tabletDashboardOrder.filter { tile ->
                                        val bento = tile.bentoCardType
                                        when {
                                            bento != null -> bento !in uiState.hiddenBentoCards
                                            tile == DashboardTileType.WEEKLY_FORECAST -> uiState.isHomeWeeklyVisible
                                            tile == DashboardTileType.RADAR -> uiState.isHomeRadarVisible
                                            else -> true
                                        }
                                    }
                                }
                                WeatherDashboardSkeleton(
                                    modifier = Modifier.fillMaxSize(),
                                    isDark = isDark,
                                    isTabletLayout = true,
                                    isWideLandscapeTablet = isWideLandscapeTablet,
                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                    hazeState = backgroundHazeState,
                                    isHomeHourlyVisible = uiState.isHomeHourlyVisible,
                                    isHomeWeeklyVisible = uiState.isHomeWeeklyVisible,
                                    isHomeRadarVisible = uiState.isHomeRadarVisible,
                                    tabletVisibleTiles = skeletonTabletVisibleTiles,
                                    tabletTileSpanYOverrides = uiState.tabletTileSpanYOverrides
                                )
                            }
                        }
                    }

                    // 2. タブレットドロワー外タップ検知レイヤー（半透明黒ボックスを除去し、クリアな背景を保ったままタップで閉じる）
                    if (isTabletPanelExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(99f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { isTabletPanelExpanded = false }
                                )
                        )
                    }

                    // 3. 展開ナビゲーションドロワー（320dp単体の軽快な Material 3 Expressive スプリングスライド）
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isTabletPanelExpanded,
                        enter = androidx.compose.animation.slideInHorizontally(
                            initialOffsetX = { -it },
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = 0.82f,
                                stiffness = 420f
                            )
                        ) + androidx.compose.animation.fadeIn(
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 150)
                        ),
                        exit = androidx.compose.animation.slideOutHorizontally(
                            targetOffsetX = { -it },
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = 1.0f,
                                stiffness = 600f
                            )
                        ) + androidx.compose.animation.fadeOut(
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 120)
                        ),
                        modifier = Modifier
                            .fillMaxHeight()
                            .zIndex(100f)
                    ) {
                        TabletNavigationDrawer(
                            onCollapseClick = { isTabletPanelExpanded = false },
                            currentCity = uiState.selectedCity,
                            defaultCity = uiState.defaultCity,
                            savedCities = uiState.savedCities,
                            recentSearches = uiState.recentSearches,
                            searchResults = uiState.searchResults,
                            isSearching = uiState.isSearching,
                            onCitySelected = { city, fromSearch ->
                                onSelectCityAction(city, fromSearch)
                                isTabletPanelExpanded = false
                            },
                            onSaveCity = { viewModel.saveCity(it) },
                            onRemoveSavedCity = { viewModel.removeSavedCity(it) },
                            onSearchQueryChange = { viewModel.searchCities(it) },
                            onSettingsClick = {
                                isTabletPanelExpanded = false
                                launchSettings()
                            },
                            initialFocusSearch = shouldFocusTabletSearch,
                            onInitialFocusHandled = { shouldFocusTabletSearch = false }
                        )
                    }
                }
            } else {
                    // Mobile Phone Layout
                    if (uiState.weatherData != null) {
                    val weather = uiState.weatherData!!
                    val scrollState = rememberScrollState()
                    val hazeState = remember { HazeState() }
                    val density = LocalDensity.current
                    val pullToRefreshState = rememberPullToRefreshState()
                    val phonePullThresholdCrossed by remember {
                        derivedStateOf { pullToRefreshState.distanceFraction >= 1f }
                    }
                    var wasPhonePullThresholdCrossed by remember { mutableStateOf(false) }
                    LaunchedEffect(phonePullThresholdCrossed) {
                        if (phonePullThresholdCrossed && !wasPhonePullThresholdCrossed && !uiState.isRefreshing) {
                            expressHaptics.play(ExpressiveHapticPattern.PULL_REFRESH_TRIGGER)
                        }
                        wasPhonePullThresholdCrossed = phonePullThresholdCrossed
                    }

                    // 巨大な気温と天気が画面上部コンパクトヘッダーへとシームレスに変形するスクロール距離（240dp）
                    val collapseDistancePx = with(density) { 240.dp.toPx() }
                    val scrollProgress by remember {
                        derivedStateOf {
                            (scrollState.value.toFloat() / collapseDistancePx).coerceIn(0f, 1f)
                        }
                    }

                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = {
                            expressHaptics.play(ExpressiveHapticPattern.PULL_REFRESH_TRIGGER)
                            viewModel.refreshWeather()
                        },
                        state = pullToRefreshState,
                        modifier = Modifier.fillMaxSize(),
                        indicator = {
                            PullToRefreshDefaults.LoadingIndicator(
                                state = pullToRefreshState,
                                isRefreshing = uiState.isRefreshing,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(top = 8.dp)
                            )
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(hazeState)
                                .hazeSource(toolbarHazeState, zIndex = 1f)
                                .verticalScroll(scrollState)
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 120.dp), // Extra padding for floating toolbar
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                            // 展開時のモーフィングヘッダーの高さ分のスペーサー（ステータスバー余白 + 展開時コンテンツ314dp）
                            Spacer(
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .height(314.dp)
                            )

                            // キャッシュ・古いデータ表示時の上部ステータスピルバッジ
                            WeatherCacheStatusBadge(
                                fetchedAtMillis = weather.fetchedAtMillis,
                                isFromCache = uiState.isFromCache,
                                isStale = uiState.isStale,
                                isRefreshing = uiState.isRefreshing,
                                onRefresh = { viewModel.refreshWeather() },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )

                            val currentAlertInfo = if (uiState.isKikikuruTestEnabled) testKikikuruAlertInfo else (uiState.currentAlert ?: weather.alertInfo)
                            val activeGlobalAlertsMobile = (uiState.globalAlertsOverride ?: weather.globalAlerts)
                                .filter { uiState.isGdacsAlertsEnabled || it.source != AlertSource.GDACS }
                            val rawNowcastMobile = uiState.precipitationNowcastOverride ?: weather.precipitationNowcast
                            val isRainWeatherMobile = PrecipitationAnalyzer.isRainWeather(weather)
                            val activeNowcastMobile = if (rawNowcastMobile != null && rawNowcastMobile.status != RainStatus.DRY) {
                                rawNowcastMobile
                            } else if (isRainWeatherMobile) {
                                PrecipitationAnalyzer.createFallbackRainNowcast(weather)
                            } else {
                                rawNowcastMobile
                            }
                            val effectiveWeatherForAiMobile = remember(
                                weather,
                                currentAlertInfo,
                                activeGlobalAlertsMobile,
                                activeNowcastMobile
                            ) {
                                weather.copy(
                                    alertInfo = currentAlertInfo,
                                    globalAlerts = activeGlobalAlertsMobile,
                                    precipitationNowcast = activeNowcastMobile
                                )
                            }

                            // 1番上のタイル: 警戒レベル & キキクル警報バナー (Level 2以上で該当カラー塗りつぶしカード)
                            KikikuruWarningBanner(
                                alertInfo = currentAlertInfo,
                                onNavigateToRadar = { targetLayerId ->
                                    onNavigateToRadarDetail()
                                }
                            )

                            MunicipalityDisasterBanner(
                                alertInfo = currentAlertInfo,
                                jmaWarnings = weather.jmaWarnings,
                                jmaOverviewText = weather.jmaOverviewText,
                                globalAlerts = activeGlobalAlertsMobile,
                                onAlertClick = { source ->
                                    navigateToAlertDetailPage(source, weather, currentAlertInfo, activeGlobalAlertsMobile)
                                },
                                onBannerClick = {
                                    navigateToAlertDetailPage(null, weather, currentAlertInfo, activeGlobalAlertsMobile)
                                }
                            )

                            // 天気サマリー＆チャット（警報バナーの下に表示・対応端末でもレイアウト編集から非表示可能）
                            if (uiState.isAiWeatherSummaryEnabled && uiState.isHomeAiSummaryVisible) {
                                AiWeatherSummaryCard(
                                    weather = effectiveWeatherForAiMobile,
                                    temperatureUnit = uiState.temperatureUnit,
                                    windSpeedUnit = uiState.windSpeedUnit,
                                    atmosphere = atmosphere,
                                    condition = condition,
                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                    hazeState = backgroundHazeState,
                                    onNavigateSource = { target ->
                                        handleAiSourceNavigation(target, weather, currentAlertInfo, activeGlobalAlertsMobile)
                                    }
                                )
                            }

                            // 降雨予測・接近＆止むまでのカウントダウンボックス (雨天時は確実に表示)
                            if (activeNowcastMobile != null && activeNowcastMobile.status != RainStatus.DRY) {
                                PrecipitationNowcastCard(
                                    nowcast = activeNowcastMobile,
                                    isDark = isDark,
                                    condition = condition,
                                    hazeState = backgroundHazeState,
                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                    isTestOverride = uiState.precipitationNowcastOverride != null,
                                    onCardClick = onNavigateToRadarDetail,
                                    onRadarClick = onNavigateToRadarDetail,
                                    onCycleTestMode = { viewModel.cyclePrecipitationDemoState() }
                                )
                            }

                            // Panel 1: Hourly Forecast (Slim Capsule Shape matching mockup panel 1)
                            if (uiState.isHomeHourlyVisible) {
                                HourlyForecastSection(
                                    hourlyList = weather.hourlyForecast,
                                    selectedHour = uiState.selectedHour?.hour,
                                    temperatureUnit = uiState.temperatureUnit,
                                    atmosphere = atmosphere,
                                    onHourSelected = {
                                        viewModel.selectHourlyForecast(it)
                                        onNavigateToHourlyDetail(it.hour)
                                    },
                                    onCardClick = {
                                        onNavigateToHourlyDetail(uiState.selectedHour?.hour)
                                    },
                                    condition = condition,
                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                    hazeState = backgroundHazeState
                                )
                            }

                            // Panel 2: 7-Day Weekly Forecast (Rounded Rectangle matching mockup panel 2)
                            if (uiState.isHomeWeeklyVisible) {
                                WeeklyForecastSection(
                                    dailyList = weather.dailyForecast,
                                    temperatureUnit = uiState.temperatureUnit,
                                    atmosphere = atmosphere,
                                    onDayClick = { dayIndex ->
                                        onNavigateToTodayDetail(dayIndex, null)
                                    },
                                    condition = condition,
                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                    hazeState = backgroundHazeState,
                                    isColorful = uiState.isColorfulShapesEnabled
                                )
                            }

                            // ファーストビュー外のカード群を 2 段階に分けて段階マウントし、
                            // 起動直後の単一フレーム集中コンポーズによるカクつきを防止（スクロール開始時は即座に展開）
                            var isRadarSlotReady by remember { mutableStateOf(false) }
                            var isBentoGridReady by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) {
                                androidx.compose.runtime.withFrameNanos { }
                                kotlinx.coroutines.delay(60L)
                                isRadarSlotReady = true
                                androidx.compose.runtime.withFrameNanos { }
                                kotlinx.coroutines.delay(200L)
                                isBentoGridReady = true
                            }
                            LaunchedEffect(scrollState.value > 0) {
                                if (scrollState.value > 0) {
                                    isRadarSlotReady = true
                                    isBentoGridReady = true
                                }
                            }

                            if (isRadarSlotReady) {
                                // Precipitation Radar Box (JMA for Japan, RainViewer for Overseas)
                                val currentCity = uiState.selectedCity
                                if (uiState.isHomeRadarVisible) {
                                    RadarCardSection(
                                        latitude = currentCity.latitude,
                                        longitude = currentCity.longitude,
                                        cityName = currentCity.localizedName(uiState.language),
                                        country = currentCity.country,
                                        atmosphere = atmosphere,
                                        onClick = onNavigateToRadarDetail,
                                        condition = condition,
                                        isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                        hazeState = backgroundHazeState,
                                        isColorful = uiState.isColorfulShapesEnabled,
                                        showSourceBadge = uiState.isRadarDebugSourceEnabled,
                                        showZoomBadge = uiState.isRadarDebugZoomEnabled,
                                        isScrollInProgress = scrollState.isScrollInProgress
                                    )
                                }
                            }

                            if (isBentoGridReady) {
                                // Panel 3 & 4: Weather Bento Grid with Material 3 Expressive Shapes & Reorderable Drag
                                val visiblePhoneBentoOrder = remember(uiState.bentoCardOrder, uiState.hiddenBentoCards) {
                                    uiState.bentoCardOrder.filterNot { it in uiState.hiddenBentoCards }
                                }
                                if (visiblePhoneBentoOrder.isNotEmpty()) {
                                    WeatherBentoGrid(
                                        weather = weather,
                                        atmosphere = atmosphere,
                                        cardOrder = visiblePhoneBentoOrder,
                                        onOrderChange = { viewModel.updateBentoOrder(it) },
                                        onCardClick = { card ->
                                            if (card == BentoCardType.WIND) {
                                                onNavigateToWindDetail()
                                            } else {
                                                onNavigateToBentoDetail(card)
                                            }
                                        },
                                        condition = condition,
                                        isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                        hazeState = backgroundHazeState,
                                        isColorful = uiState.isColorfulShapesEnabled,
                                        windSpeedUnit = uiState.windSpeedUnit,
                                        temperatureUnit = uiState.temperatureUnit
                                    )
                                }

                                // Panel 5: Weather Footer Info & Data Source Card
                                WeatherFooterStatusSection(
                                    weather = weather,
                                    isFromCache = uiState.isFromCache,
                                    isStale = uiState.isStale,
                                    isRefreshing = uiState.isRefreshing,
                                    onRefresh = { viewModel.refreshWeather() },
                                    condition = condition,
                                    isDark = isDark,
                                    isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                    hazeState = backgroundHazeState
                                )

                                // Panel 6: Pre-release Bug Report Card (below all tiles)
                                if (BuildConfig.ENABLE_PRE_RELEASE_BUG_REPORT) {
                                    BugReportCardSection(
                                        snapshotProvider = {
                                            BugReportSnapshot.fromCurrentState(
                                                weather = weather,
                                                language = uiState.language,
                                                themeMode = uiState.themeMode,
                                                themePreset = uiState.themePreset,
                                                temperatureUnit = uiState.temperatureUnit,
                                                windSpeedUnit = uiState.windSpeedUnit,
                                                radarSourceMode = RadarRepository.getInstance(context).getSourceMode(),
                                                isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                                isFromCache = uiState.isFromCache,
                                                isStale = uiState.isStale
                                            )
                                        },
                                        condition = condition,
                                        isDark = isDark,
                                        isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                                        hazeState = backgroundHazeState
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        // スクロール量に完全同期して巨大気温・天気表示からコンパクトヘッダーへとシームレスに変形するモーフィングヘッダー
                        MorphingWeatherHeader(
                            weather = weather,
                            temperatureUnit = uiState.temperatureUnit,
                            atmosphere = atmosphere,
                            isDark = isDark,
                            progress = scrollProgress,
                            hazeState = hazeState,
                            onCityClick = { viewModel.openCitySheet() },
                            onDetailClick = { /* 気温部タップによる詳細遷移はユーザー指示により廃止 */ },
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }
                } else if (uiState.errorMessage != null) {
                    // Error State with Retry button (light/dark 両対応のテーマコントラストカード)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                            tonalElevation = 4.dp
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 28.dp, vertical = 28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Thunderstorm,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = uiState.errorMessage ?: strings.errorOccurred,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                androidx.compose.material3.Button(
                                    onClick = { viewModel.refreshWeather() },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = colorScheme.primary,
                                        contentColor = colorScheme.onPrimary
                                    )
                                ) {
                                    Text(strings.retry, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    // Loading State: Skeleton Screen with Shimmer effect mirroring normal weather layout
                    val skeletonPhoneBentoOrder = remember(uiState.bentoCardOrder, uiState.hiddenBentoCards) {
                        uiState.bentoCardOrder.filterNot { it in uiState.hiddenBentoCards }
                    }
                    WeatherDashboardSkeleton(
                        modifier = Modifier.fillMaxSize(),
                        isDark = isDark,
                        isTabletLayout = false,
                        isFrostedGlassEnabled = uiState.isFrostedGlassEnabled,
                        hazeState = backgroundHazeState,
                        isHomeHourlyVisible = uiState.isHomeHourlyVisible,
                        isHomeWeeklyVisible = uiState.isHomeWeeklyVisible,
                        isHomeRadarVisible = uiState.isHomeRadarVisible,
                        phoneBentoOrder = skeletonPhoneBentoOrder
                    )
                }

                // 降雪時のみカード前面を極薄く横切る近景粉雪（タッチ透過・立体奥行き用）
                if (condition == WeatherCondition.SNOW) {
                    SnowForegroundOverlay(
                        isDark = atmosphere.isDark,
                        tiltState = tiltState,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 降雨時のみカード前面を極薄く横切る近景雨粒（タッチ透過・立体パララックス用）
                if (condition.hasRainAtmosphere) {
                    RainForegroundOverlay(
                        condition = condition,
                        isDark = atmosphere.isDark,
                        tiltState = tiltState,
                        windSpeedKmH = uiState.weatherData?.windSpeedKmH ?: 0.0,
                        precipitationMm = uiState.weatherData?.precipitationMm ?: 0.0,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                    // Floating Bottom Toolbar with Morphing Container (エラー時でも都市切替・設定へ遷移可能に常時表示)
                    run {
                        // 登録地名一覧（SAVED_CITIES）または都市検索（SEARCH）表示中、
                        // キーボード・検索欄・候補一覧以外の場所を触ったら通常状態のナビゲーションバーへ戻す全画面透明スクリム
                        if (toolbarMode == ToolbarMode.SAVED_CITIES || toolbarMode == ToolbarMode.SEARCH) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(toolbarMode) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            toolbarMode = ToolbarMode.NORMAL
                                        }
                                    }
                            )
                            BackHandler {
                                toolbarMode = ToolbarMode.NORMAL
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .imePadding()
                                .navigationBarsPadding(),
                            contentAlignment = Alignment.Center
                        ) {
                            ExpressiveFloatingToolbar(
                                currentCity = uiState.selectedCity,
                                defaultCity = uiState.defaultCity,
                                savedCities = uiState.savedCities,
                                recentSearches = uiState.recentSearches,
                                searchResults = uiState.searchResults,
                                isSearching = uiState.isSearching,
                                isDark = isDark,
                                toolbarMode = toolbarMode,
                                onToolbarModeChange = { toolbarMode = it },
                                onCitySelected = onSelectCityAction,
                                onRemoveSavedCity = { viewModel.removeSavedCity(it) },
                                onSaveCity = { viewModel.saveCity(it) },
                                onSearchQueryChange = { viewModel.searchCities(it) },
                                onSettingsClick = { viewModel.openSettingsSheet() },
                                hazeState = toolbarHazeState,
                                isFrostedGlassEnabled = uiState.isFrostedGlassEnabled
                            )
                        }
                    }
                }

                previewCondition?.let { preview ->
                    BackgroundPreviewPill(
                        condition = preview,
                        isDay = isDay,
                        onSettings = launchSettings,
                        onStop = { previewCondition = null },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = if (uiState.weatherData != null) 88.dp else 16.dp)
                    )
                }

                // Settings Modal Bottom Sheet
                if (uiState.showSettingsSheet) {
                    io.github.nemynew.expressiveweather.ui.components.SettingsBottomSheet(
                        currentUnit = uiState.temperatureUnit,
                        currentLanguage = uiState.language,
                        weatherAdaptiveThemeEnabled = uiState.weatherAdaptiveThemeEnabled,
                        onToggleUnit = { viewModel.toggleTemperatureUnit() },
                        onSelectLanguage = { viewModel.setLanguage(it) },
                        onToggleWeatherAdaptiveTheme = { viewModel.toggleWeatherAdaptiveTheme() },
                        onSelectCurrentLocation = {
                            val fine = ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            val coarse = ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!fine && !coarse) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else {
                                viewModel.selectCurrentLocation()
                            }
                        },
                        onNavigateToSettings = { section ->
                            openSettingsSection(section)
                            viewModel.closeSettingsSheet()
                        },
                        onDismiss = { viewModel.closeSettingsSheet() },
                        backgroundPreviewContent = {
                            BackgroundPreviewSettings(
                                condition = previewCondition,
                                isDay = previewIsDay ?: uiState.weatherData?.resolveLiveIsDay(liveClockMillis) ?: true,
                                onConditionChange = { previewCondition = it },
                                onDayChange = { previewIsDay = it }
                            )
                        }
                    )
                }
            }
        }
    }
}
