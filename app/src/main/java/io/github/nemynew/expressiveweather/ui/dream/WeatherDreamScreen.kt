package io.github.nemynew.expressiveweather.ui.dream

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import io.github.nemynew.expressiveweather.data.AiWeatherContextBuilder
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.DreamConfig
import io.github.nemynew.expressiveweather.data.DreamDisplayStyle
import io.github.nemynew.expressiveweather.data.LocalAppStrings
import io.github.nemynew.expressiveweather.data.PrecipitationAnalyzer
import io.github.nemynew.expressiveweather.data.RainStatus
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherCondition
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.data.getLocalizedLabel
import io.github.nemynew.expressiveweather.data.localizedName
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex
import io.github.nemynew.expressiveweather.theme.GoogleSansFlexHeroTemp
import io.github.nemynew.expressiveweather.theme.LocalDarkTheme
import io.github.nemynew.expressiveweather.theme.ThemePreset
import io.github.nemynew.expressiveweather.theme.WeatherAtmosphereTheme
import io.github.nemynew.expressiveweather.theme.getAtmosphereTheme
import io.github.nemynew.expressiveweather.ui.components.BentoCardType
import io.github.nemynew.expressiveweather.ui.components.DashboardTileType
import io.github.nemynew.expressiveweather.ui.components.HourlyForecastSection
import io.github.nemynew.expressiveweather.ui.components.LocalPureBlackCardStyle
import io.github.nemynew.expressiveweather.ui.components.PrecipitationNowcastCard
import io.github.nemynew.expressiveweather.ui.components.TabletDashboardGrid
import io.github.nemynew.expressiveweather.ui.components.WeatherAtmosphereCanvas
import io.github.nemynew.expressiveweather.ui.components.WeatherBentoGrid
import io.github.nemynew.expressiveweather.ui.components.WeatherIconHelper
import io.github.nemynew.expressiveweather.ui.components.WeeklyForecastSection
import io.github.nemynew.expressiveweather.ui.components.frostedGlassEffect
import io.github.nemynew.expressiveweather.ui.components.getFrostedCardColor
import io.github.nemynew.expressiveweather.ui.haptics.ComposeExpressiveHaptics
import io.github.nemynew.expressiveweather.ui.haptics.LocalExpressiveHaptics
import io.github.nemynew.expressiveweather.ui.radar.RadarCardSection
import io.github.nemynew.expressiveweather.ui.util.LocalDeviceTiltState
import io.github.nemynew.expressiveweather.ui.util.rememberDeviceTiltState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DreamNoOpExpressiveHaptics = ComposeExpressiveHaptics(
    controller = null,
    view = null,
    composeFallback = null
)

private val DreamNoOpHapticFeedback = object : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

internal data class DreamPixelShift(val xDp: Float, val yDp: Float)

internal fun computeDreamPixelShift(step: Int): DreamPixelShift {
    return when (Math.floorMod(step, 8)) {
        0 -> DreamPixelShift(0f, 0f)
        1 -> DreamPixelShift(4f, 2f)
        2 -> DreamPixelShift(6f, -2f)
        3 -> DreamPixelShift(2f, -4f)
        4 -> DreamPixelShift(0f, -2f)
        5 -> DreamPixelShift(-4f, -3f)
        6 -> DreamPixelShift(-6f, 2f)
        else -> DreamPixelShift(-2f, 4f)
    }
}

internal fun isDreamWideLayout(widthDp: Float, heightDp: Float): Boolean {
    if (widthDp <= 0f || heightDp <= 0f) return false
    return widthDp >= 600f || widthDp > heightDp * 1.15f
}

/**
 * メイン画面のタブレット・折りたたみ統合グリッド設定（順序・表示/非表示）と
 * DayDream の表示スイッチを統合し、DayDream で描画するタイル順序を決定する。
 */
internal fun resolveDreamVisibleDashboardTiles(
    tabletDashboardOrder: List<DashboardTileType>,
    hiddenBentoCards: Set<BentoCardType>,
    isHomeWeeklyVisible: Boolean,
    isHomeRadarVisible: Boolean,
    hasDailyForecast: Boolean,
    config: DreamConfig
): List<DashboardTileType> {
    return DashboardTileType.normalizeOrder(tabletDashboardOrder).filter { tile ->
        val bento = tile.bentoCardType
        when {
            bento != null -> config.showMetricsCard && bento !in hiddenBentoCards
            tile == DashboardTileType.WEEKLY_FORECAST ->
                config.showWeeklyCardOnLargeScreen && isHomeWeeklyVisible && hasDailyForecast
            tile == DashboardTileType.RADAR -> isHomeRadarVisible
            else -> true
        }
    }
}

/**
 * Android DayDream（スクリーンセーバー / 充電スタンド / Pixel Tablet ハブモード）専用 UI。
 * メイン画面 (MainScreen.kt) と完全同一の空色・大気ぼかし・Haze 光学フロストガラスに加え、
 * 本物の HourlyForecastSection / WeeklyForecastSection / PrecipitationNowcastCard /
 * WeatherBentoGrid（全 Material 3 Expressive Bento タイル）をそのまま描画する。
 */
@Composable
fun WeatherDreamScreen(
    weather: WeatherData?,
    language: AppLanguage,
    temperatureUnit: TemperatureUnit,
    windSpeedUnit: WindSpeedUnit,
    config: DreamConfig,
    isFrostedGlassEnabled: Boolean = true,
    themePreset: ThemePreset = ThemePreset.WEATHER,
    bentoCardOrder: List<BentoCardType> = BentoCardType.DEFAULT_ORDER,
    hiddenBentoCards: Set<BentoCardType> = emptySet(),
    tabletDashboardOrder: List<DashboardTileType> = DashboardTileType.DEFAULT_ORDER,
    tabletTileSpanYOverrides: Map<DashboardTileType, Int> = emptyMap(),
    isHomeHourlyVisible: Boolean = true,
    isHomeWeeklyVisible: Boolean = true,
    isHomeRadarVisible: Boolean = true,
    showRadarSourceBadge: Boolean = false,
    showRadarZoomBadge: Boolean = false,
    isColorfulShapesEnabled: Boolean = true,
    onExitDream: (() -> Unit)? = null,
    isPreviewMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    // リアルタイム時計（毎秒更新）
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // OLED 焼き付き防止の滑らかなピクセルシフト（60秒ごとに ±6dp ドリフト）
    var shiftStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(config.burnInShiftEnabled, isPreviewMode) {
        if (!config.burnInShiftEnabled || isPreviewMode) {
            shiftStep = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(60_000L)
            shiftStep = (shiftStep + 1) % 8
        }
    }
    val shiftTarget = remember(shiftStep) { computeDreamPixelShift(shiftStep) }
    val offsetX: Dp by animateDpAsState(
        targetValue = shiftTarget.xDp.dp,
        animationSpec = tween(durationMillis = 1800),
        label = "dreamShiftX"
    )
    val offsetY: Dp by animateDpAsState(
        targetValue = shiftTarget.yDp.dp,
        animationSpec = tween(durationMillis = 1800),
        label = "dreamShiftY"
    )

    val condition = weather?.condition ?: WeatherCondition.CLEAR
    val isDay = weather?.resolveLiveIsDay() ?: true
    val isPureBlack = config.style == DreamDisplayStyle.OLED_BLACK
    val isNightDimmed = config.style == DreamDisplayStyle.NIGHT_DIM && !isDay
    val baseColorScheme = MaterialTheme.colorScheme
    val colorScheme = if (isPureBlack) {
        baseColorScheme.copy(
            background = Color.Black,
            onBackground = Color.White,
            surface = Color.Black,
            onSurface = Color.White,
            surfaceVariant = Color.Black,
            onSurfaceVariant = Color.White.copy(alpha = 0.78f),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color.Black,
            surfaceContainer = Color.Black,
            surfaceContainerHigh = Color.Black,
            surfaceContainerHighest = Color.Black,
            outline = Color.White.copy(alpha = 0.72f),
            outlineVariant = Color.White.copy(alpha = 0.36f)
        )
    } else {
        baseColorScheme
    }
    val isDarkTheme = LocalDarkTheme.current || isNightDimmed || isPureBlack
    val atmosphere = getAtmosphereTheme(condition, colorScheme, isDay = if (isPureBlack) false else isDay)
    val tiltState = rememberDeviceTiltState()
    val backgroundHazeState = remember { HazeState() }
    val bottomMistHazeState = remember { HazeState() }
    val hasCrispAtmosphere = condition.isPrecipitating
    val scrollState = rememberScrollState()

    val visibleBentoOrder = remember(bentoCardOrder, hiddenBentoCards) {
        bentoCardOrder.filterNot { it in hiddenBentoCards }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes
    ) {
    CompositionLocalProvider(
        LocalDeviceTiltState provides tiltState,
        LocalDarkTheme provides isDarkTheme,
        LocalPureBlackCardStyle provides isPureBlack,
        LocalExpressiveHaptics provides DreamNoOpExpressiveHaptics,
        LocalHapticFeedback provides DreamNoOpHapticFeedback
    ) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(if (isPureBlack) Color.Black else atmosphere.topSkyColor)
        ) {
            val isWide = isDreamWideLayout(maxWidth.value, maxHeight.value)
            val isWideLandscapeTablet = maxWidth >= 900.dp && maxWidth > maxHeight
            val isCompactPreview = maxWidth < 360.dp || maxHeight < 260.dp

            // 1 + 2. 背景 + メイン画面と完全同一のヒーロー＆カード群（下部モヤ時計用の hazeSource にまとめる）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(bottomMistHazeState)
            ) {
                // 1. MainScreen.kt と完全同一の背景レイヤーをカード用 hazeSource に指定
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(backgroundHazeState)
                ) {
                    if (isPureBlack) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(atmosphere.skyGradient)
                        )

                        if (themePreset != ThemePreset.WEATHER) {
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

                        WeatherAtmosphereCanvas(
                            condition = condition,
                            atmosphere = atmosphere,
                            tiltState = tiltState,
                            windSpeedKmH = weather?.windSpeedKmH ?: 0.0,
                            precipitationMm = weather?.precipitationMm ?: 0.0,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (hasCrispAtmosphere) Modifier
                                    else Modifier.blur(26.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                                )
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    when {
                                        isNightDimmed -> Color.Black.copy(alpha = 0.54f)
                                        !isDay -> Color.Black.copy(alpha = 0.32f)
                                        else -> Color.White.copy(alpha = 0.05f)
                                    }
                                )
                        )
                    }
                }

                // 2. メイン画面と完全同一のヒーロー＆カード＆Bentoタイル群（OLED 焼き付き防止ドリフト付き）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isPreviewMode) Modifier else Modifier.displayCutoutPadding())
                        .offset(x = offsetX, y = offsetY)
                ) {
                    AnimatedContent(
                        targetState = weather,
                        transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(350)) },
                        label = "dreamMainMirrorTransition",
                        modifier = Modifier.fillMaxSize()
                    ) { activeWeather ->
                        val horizontalPad = if (isWide && !isCompactPreview) 24.dp else 16.dp
                        val portraitBottomClearance = if (isCompactPreview) 60.dp else 108.dp
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState, enabled = config.interactiveMode)
                                .padding(horizontal = horizontalPad)
                                .padding(
                                    top = if (isCompactPreview) 8.dp else if (isWide) 18.dp else 28.dp,
                                    bottom = if (isWide) 32.dp else portraitBottomClearance
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isCompactPreview) 10.dp else 16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .then(
                                        if (isWide && !isCompactPreview) {
                                            Modifier.widthIn(max = if (isWideLandscapeTablet) 1000.dp else 960.dp)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(if (isCompactPreview) 10.dp else 16.dp)
                            ) {
                            // 上部：メイン画面と完全同一のヒーローヘッダー（縦型は時計を下部モヤへ移動したため純粋な天気ヒーロー）
                            DreamMainMatchedHeroHeader(
                                weather = activeWeather,
                                nowMillis = nowMillis,
                                language = language,
                                temperatureUnit = temperatureUnit,
                                atmosphere = atmosphere,
                                showSeconds = config.showSeconds,
                                isWide = isWide,
                                isCompact = isCompactPreview,
                                isDark = isDarkTheme,
                                isNightDimmed = isNightDimmed,
                                isPureBlack = isPureBlack
                            )

                            if (activeWeather != null) {
                                // 降雨予測・接近カウントダウン（メイン画面と同一・最上部全幅）
                                val rawNowcast = activeWeather.precipitationNowcast
                                val isRainWeather = PrecipitationAnalyzer.isRainWeather(activeWeather)
                                val activeNowcast = if (rawNowcast != null && rawNowcast.status != RainStatus.DRY) {
                                    rawNowcast
                                } else if (isRainWeather) {
                                    PrecipitationAnalyzer.createFallbackRainNowcast(activeWeather)
                                } else {
                                    rawNowcast
                                }
                                if (activeNowcast != null && activeNowcast.status != RainStatus.DRY) {
                                    PrecipitationNowcastCard(
                                        nowcast = activeNowcast,
                                        isDark = isDarkTheme,
                                        condition = condition,
                                        hazeState = if (isPureBlack) null else backgroundHazeState,
                                        isFrostedGlassEnabled = isFrostedGlassEnabled && !isPureBlack,
                                        isTestOverride = false,
                                        onCardClick = {},
                                        onRadarClick = {},
                                        onCycleTestMode = {}
                                    )
                                }

                                // パネル 1：メイン画面と完全同一の「時間別予報」カード（最上部全幅）
                                if (config.showHourlyCard && isHomeHourlyVisible && activeWeather.hourlyForecast.isNotEmpty()) {
                                    HourlyForecastSection(
                                        hourlyList = activeWeather.hourlyForecast,
                                        selectedHour = null,
                                        temperatureUnit = temperatureUnit,
                                        atmosphere = atmosphere,
                                        onHourSelected = {},
                                        onCardClick = null,
                                        condition = condition,
                                        isFrostedGlassEnabled = isFrostedGlassEnabled && !isPureBlack,
                                        hazeState = if (isPureBlack) null else backgroundHazeState
                                    )
                                }

                                if (isWide && !isCompactPreview) {
                                    // 大画面・タブレット・折りたたみ：メイン画面と 1:1 同期の 4 カラム自由配置グリッド
                                    // タイル順序・雨雲レーダー 2×2/2×1 サイズ・非表示設定をそのまま引き継ぐ
                                    val dreamVisibleTiles = remember(
                                        tabletDashboardOrder,
                                        hiddenBentoCards,
                                        isHomeWeeklyVisible,
                                        isHomeRadarVisible,
                                        activeWeather.dailyForecast.isNotEmpty(),
                                        config.showWeeklyCardOnLargeScreen,
                                        config.showMetricsCard
                                    ) {
                                        resolveDreamVisibleDashboardTiles(
                                            tabletDashboardOrder = tabletDashboardOrder,
                                            hiddenBentoCards = hiddenBentoCards,
                                            isHomeWeeklyVisible = isHomeWeeklyVisible,
                                            isHomeRadarVisible = isHomeRadarVisible,
                                            hasDailyForecast = activeWeather.dailyForecast.isNotEmpty(),
                                            config = config
                                        )
                                    }
                                    if (dreamVisibleTiles.isNotEmpty()) {
                                        TabletDashboardGrid(
                                            weather = activeWeather,
                                            selectedCity = activeWeather.city,
                                            atmosphere = atmosphere,
                                            condition = condition,
                                            visibleTiles = dreamVisibleTiles,
                                            hiddenRestoreTiles = emptyList(),
                                            tileSpanYOverrides = tabletTileSpanYOverrides,
                                            isEditMode = false,
                                            isFrostedGlassEnabled = isFrostedGlassEnabled && !isPureBlack,
                                            hazeState = if (isPureBlack) null else backgroundHazeState,
                                            isColorful = isColorfulShapesEnabled,
                                            temperatureUnit = temperatureUnit,
                                            windSpeedUnit = windSpeedUnit,
                                            showRadarSourceBadge = showRadarSourceBadge,
                                            showRadarZoomBadge = showRadarZoomBadge,
                                            onOrderChange = {},
                                            onToggleTileSpanY = {},
                                            onSetTileVisibility = { _, _ -> },
                                            onResetLayout = {},
                                            onExitEditMode = {},
                                            onWeeklyDayClick = {},
                                            onRadarClick = {},
                                            onBentoCardClick = {},
                                            allowInteraction = false
                                        )
                                    }
                                } else {
                                    // スマホ縦・小型プレビュー：メイン画面と同じ縦並びセクション
                                    if (config.showWeeklyCardOnLargeScreen && isHomeWeeklyVisible && activeWeather.dailyForecast.isNotEmpty()) {
                                        WeeklyForecastSection(
                                            dailyList = activeWeather.dailyForecast,
                                            temperatureUnit = temperatureUnit,
                                            atmosphere = atmosphere,
                                            onDayClick = {},
                                            condition = condition,
                                            isFrostedGlassEnabled = isFrostedGlassEnabled && !isPureBlack,
                                            hazeState = if (isPureBlack) null else backgroundHazeState,
                                            isColorful = isColorfulShapesEnabled
                                        )
                                    }

                                    if (!isCompactPreview && isHomeRadarVisible) {
                                        RadarCardSection(
                                            latitude = activeWeather.city.latitude,
                                            longitude = activeWeather.city.longitude,
                                            cityName = activeWeather.city.localizedName(language),
                                            country = activeWeather.city.country,
                                            atmosphere = atmosphere,
                                            onClick = {},
                                            condition = condition,
                                            isFrostedGlassEnabled = isFrostedGlassEnabled && !isPureBlack,
                                            hazeState = if (isPureBlack) null else backgroundHazeState,
                                            isColorful = isColorfulShapesEnabled,
                                            showSourceBadge = showRadarSourceBadge,
                                            showZoomBadge = showRadarZoomBadge
                                        )
                                    }

                                    if (config.showMetricsCard && visibleBentoOrder.isNotEmpty()) {
                                        WeatherBentoGrid(
                                            weather = activeWeather,
                                            atmosphere = atmosphere,
                                            cardOrder = visibleBentoOrder,
                                            onOrderChange = {},
                                            onCardClick = {},
                                            condition = condition,
                                            isFrostedGlassEnabled = isFrostedGlassEnabled && !isPureBlack,
                                            hazeState = if (isPureBlack) null else backgroundHazeState,
                                            isColorful = isColorfulShapesEnabled,
                                            windSpeedUnit = windSpeedUnit,
                                            temperatureUnit = temperatureUnit
                                        )
                                    }
                                }

                                val localizedSources = remember(activeWeather.dataSourceName, language) {
                                    AiWeatherContextBuilder.localizeDataSourceNames(activeWeather.dataSourceName, language)
                                }
                                if (localizedSources.isNotEmpty()) {
                                    Text(
                                        text = localizedSources.joinToString(" · "),
                                        fontFamily = GoogleSansFlex,
                                        fontSize = 10.sp,
                                        color = (if (isNightDimmed || isPureBlack) Color.White else atmosphere.skyTextColorSecondary)
                                            .copy(alpha = 0.65f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.CenterHorizontally)
                                            .padding(top = 2.dp)
                                    )
                                }
                            }
                            }
                        }
                    }
                }
            }

            // 3. 縦型専用：メイン画面の地名選択・設定バー＆ナビゲーションバーが無い下部中央に
            // モヤのないクリーンなフローティング時計ピルを配置
            if (!isWide) {
                DreamBottomClockPill(
                    nowMillis = nowMillis,
                    language = language,
                    showSeconds = config.showSeconds,
                    hazeState = if (isPureBlack) null else bottomMistHazeState,
                    isFrostedGlassEnabled = isFrostedGlassEnabled && !isPureBlack,
                    isCompact = isCompactPreview,
                    isDarkTheme = isDarkTheme,
                    isPureBlack = isPureBlack,
                    shiftX = offsetX,
                    shiftY = offsetY,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            // 4. インタラクティブ操作モード OFF 時：画面のどこをタップしても即終了（カード上含む）
            if (!config.interactiveMode && !isPreviewMode && onExitDream != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(20f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onExitDream
                        )
                )
            }

            // 5. インタラクティブ操作モード ON 時の右上閉じるボタン
            if (config.interactiveMode && !isPreviewMode && onExitDream != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .zIndex(25f)
                        .displayCutoutPadding()
                        .offset(x = offsetX, y = offsetY)
                        .padding(top = 16.dp, end = 16.dp)
                ) {
                    DreamActionIconButton(
                        icon = Icons.Rounded.Close,
                        hazeState = if (isPureBlack) null else backgroundHazeState,
                        isFrosted = isFrostedGlassEnabled && !isPureBlack,
                        isPureBlack = isPureBlack,
                        isDarkTheme = isDarkTheme,
                        onClick = onExitDream
                    )
                }
            }
        }
    }
    }
}

/**
 * メイン画面の TabletWeatherHeader / MorphingWeatherHeader と完全統一されたヒーローヘッダー。
 * 都市名・天気状態・体感/最高最低・巨大気温・天気アイコンに加え、DayDream 用のライブ時計を表示。
 */
@Composable
private fun DreamMainMatchedHeroHeader(
    weather: WeatherData?,
    nowMillis: Long,
    language: AppLanguage,
    temperatureUnit: TemperatureUnit,
    atmosphere: WeatherAtmosphereTheme,
    showSeconds: Boolean,
    isWide: Boolean,
    isCompact: Boolean,
    isDark: Boolean,
    isNightDimmed: Boolean,
    isPureBlack: Boolean
) {
    val strings = LocalAppStrings.current
    val dateObj = remember(nowMillis / 1000L) { Date(nowMillis) }
    val clockPattern = if (showSeconds) "HH:mm:ss" else "HH:mm"
    val clockText = remember(dateObj, clockPattern) {
        SimpleDateFormat(clockPattern, Locale.getDefault()).format(dateObj)
    }
    val dateText = remember(dateObj, language) {
        SimpleDateFormat("M/d (EEE)", Locale.getDefault()).format(dateObj)
    }

    // 通常画面（MorphingWeatherHeader / TabletWeatherHeader）と同じ白文字＋立体シャドウ
    val primaryColor = if (isNightDimmed || isPureBlack) Color.White.copy(alpha = 0.90f) else Color.White
    val secondaryColor = if (isNightDimmed || isPureBlack) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.92f)
    val heroShadow = Shadow(
        color = if (isDark || isNightDimmed || isPureBlack) Color.Black.copy(alpha = 0.65f) else Color(0xFF0F2644).copy(alpha = 0.48f),
        offset = Offset(0f, 2.5f),
        blurRadius = 10f
    )
    val tabletShadow = Shadow(
        color = Color.Black.copy(alpha = 0.45f),
        offset = Offset(0f, 2.5f),
        blurRadius = 6f
    )

    if (weather == null) {
        if (isWide) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = dateText,
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = secondaryColor,
                    style = TextStyle(shadow = heroShadow)
                )
                Text(
                    text = clockText,
                    fontFamily = GoogleSansFlexHeroTemp,
                    fontSize = 64.sp,
                    color = primaryColor,
                    style = TextStyle(shadow = heroShadow, fontFeatureSettings = "tnum")
                )
            }
        }
        return
    }

    val cityName = weather.city.localizedName(language)
    val conditionName = weather.condition.getLocalizedLabel(language)
    val currentTemp = temperatureUnit.convert(weather.currentTempC)
    val feelsLike = temperatureUnit.convert(weather.feelsLikeC)
    val maxTemp = temperatureUnit.convert(weather.maxTempC)
    val minTemp = temperatureUnit.convert(weather.minTempC)
    val iconTint = WeatherIconHelper.getConditionIconTint(weather.condition)

    if (isWide) {
        // タブレット / 横向き：通常画面 TabletWeatherHeader と 1:1 統一（サイズ・ウェイト・余白・シャドウ）+ 左上にライブ時計
        val tabletCityFontSize = if (isCompact) {
            when {
                cityName.length >= 22 -> 16.sp
                cityName.length >= 16 -> 18.sp
                else -> 22.sp
            }
        } else {
            when {
                cityName.length >= 28 -> 20.sp
                cityName.length >= 22 -> 23.sp
                cityName.length >= 16 -> 26.sp
                else -> 32.sp
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isCompact) 8.dp else 24.dp,
                    vertical = if (isCompact) 6.dp else 18.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = clockText,
                        fontFamily = GoogleSansFlexHeroTemp,
                        fontSize = if (isCompact) 16.sp else 24.sp,
                        color = primaryColor,
                        style = TextStyle(shadow = tabletShadow, fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = dateText,
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Medium,
                        fontSize = if (isCompact) 11.sp else 15.sp,
                        color = secondaryColor,
                        style = TextStyle(shadow = tabletShadow)
                    )
                }
                Text(
                    text = cityName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = MaterialTheme.typography.headlineLarge.fontFamily,
                        fontSize = tabletCityFontSize,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor,
                        shadow = tabletShadow
                    )
                )
                Text(
                    text = conditionName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                        fontSize = if (isCompact) 13.sp else 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = secondaryColor,
                        shadow = tabletShadow
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp),
                    modifier = Modifier.widthIn(max = if (isCompact) 110.dp else 220.dp)
                ) {
                    Text(
                        text = strings.feelsLike(feelsLike),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                            fontSize = if (isCompact) 12.sp else 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryColor.copy(alpha = 0.95f),
                            shadow = tabletShadow
                        )
                    )
                    Text(
                        text = "${maxTemp}° / ${minTemp}°",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                            fontSize = if (isCompact) 12.sp else 17.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryColor.copy(alpha = 0.88f),
                            shadow = tabletShadow
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 14.dp)
                ) {
                    Text(
                        text = "${currentTemp}°",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            fontFamily = GoogleSansFlexHeroTemp,
                            fontSize = if (isCompact) 48.sp else 86.sp,
                            color = primaryColor,
                            shadow = tabletShadow
                        ),
                        lineHeight = if (isCompact) 48.sp else 86.sp
                    )
                    Icon(
                        painter = painterResource(
                            WeatherIconHelper.getConditionDrawable(weather.condition, weather.resolveLiveIsDay())
                        ),
                        contentDescription = conditionName,
                        tint = iconTint,
                        modifier = Modifier.size(if (isCompact) 38.dp else 72.dp)
                    )
                }
            }
        }
    } else if (isCompact) {
        // 設定画面の小型プレビュー：MorphingWeatherHeader と同一比率で縮小表示
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NearMe,
                    contentDescription = null,
                    tint = primaryColor.copy(alpha = 0.90f),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = cityName,
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = primaryColor,
                    style = TextStyle(shadow = heroShadow),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = conditionName,
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = primaryColor.copy(alpha = 0.95f),
                style = TextStyle(shadow = heroShadow),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "°",
                    fontFamily = GoogleSansFlexHeroTemp,
                    fontSize = 28.sp,
                    lineHeight = 28.sp,
                    color = Color.Transparent,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .alpha(0f)
                )
                Text(
                    text = "$currentTemp",
                    fontFamily = GoogleSansFlexHeroTemp,
                    fontSize = 62.sp,
                    lineHeight = 62.sp,
                    letterSpacing = (-1).sp,
                    color = primaryColor,
                    style = TextStyle(shadow = heroShadow)
                )
                Text(
                    text = "°",
                    fontFamily = GoogleSansFlexHeroTemp,
                    fontSize = 28.sp,
                    lineHeight = 28.sp,
                    color = primaryColor.copy(alpha = 0.95f),
                    modifier = Modifier.padding(top = 4.dp),
                    style = TextStyle(shadow = heroShadow)
                )
            }
            Text(
                text = strings.feelsLike(feelsLike),
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = primaryColor.copy(alpha = 0.95f),
                style = TextStyle(shadow = heroShadow)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.high(maxTemp),
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = primaryColor.copy(alpha = 0.95f),
                    style = TextStyle(shadow = heroShadow)
                )
                Text(
                    text = strings.low(minTemp),
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = primaryColor.copy(alpha = 0.90f),
                    style = TextStyle(shadow = heroShadow)
                )
            }
        }
    } else {
        // 縦向きスマホ：通常画面 MorphingWeatherHeader（展開時 progress=0f）と 1:1 完全同一のサイズ・位置・配置
        val cityFontSizeSp = when {
            cityName.length >= 30 -> 17f
            cityName.length >= 24 -> 19f
            cityName.length >= 18 -> 22f
            cityName.length >= 13 -> 25f
            else -> 28f
        }
        Layout(
            content = {
                // [0] 地名テキスト（完全水平中央揃え）
                Text(
                    text = cityName,
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Bold,
                    fontSize = cityFontSizeSp.sp,
                    color = primaryColor,
                    textAlign = TextAlign.Center,
                    letterSpacing = 0.2.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = heroShadow)
                )
                // [1] 矢印アイコン（地名の左に寄り添う）
                Icon(
                    imageVector = Icons.Rounded.NearMe,
                    contentDescription = null,
                    tint = primaryColor.copy(alpha = 0.90f),
                    modifier = Modifier.size(20.dp)
                )
                // [2] 天気名 (24sp Bold)
                Text(
                    text = conditionName,
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = primaryColor.copy(alpha = 0.95f),
                    textAlign = TextAlign.Center,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = heroShadow)
                )
                // [3] 巨大展開気温 (128sp + 上揃え 58sp °、透明左 ° で数字を完全中央揃え)
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = "°",
                        fontFamily = GoogleSansFlexHeroTemp,
                        fontSize = 58.sp,
                        lineHeight = 58.sp,
                        color = Color.Transparent,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .alpha(0f)
                    )
                    Text(
                        text = "$currentTemp",
                        fontFamily = GoogleSansFlexHeroTemp,
                        fontSize = 128.sp,
                        lineHeight = 128.sp,
                        color = primaryColor,
                        letterSpacing = (-2).sp,
                        style = TextStyle(shadow = heroShadow)
                    )
                    Text(
                        text = "°",
                        fontFamily = GoogleSansFlexHeroTemp,
                        fontSize = 58.sp,
                        lineHeight = 58.sp,
                        color = primaryColor.copy(alpha = 0.95f),
                        modifier = Modifier.padding(top = 8.dp),
                        style = TextStyle(shadow = heroShadow)
                    )
                }
                // [4] 体感温度 ＆ 最高・最低気温 (25sp SemiBold)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.feelsLike(feelsLike),
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 25.sp,
                        color = primaryColor.copy(alpha = 0.95f),
                        letterSpacing = 0.3.sp,
                        style = TextStyle(shadow = heroShadow)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = strings.high(maxTemp),
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 25.sp,
                            color = primaryColor.copy(alpha = 0.95f),
                            letterSpacing = 0.2.sp,
                            style = TextStyle(shadow = heroShadow)
                        )
                        Text(
                            text = strings.low(minTemp),
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 25.sp,
                            color = primaryColor.copy(alpha = 0.90f),
                            letterSpacing = 0.2.sp,
                            style = TextStyle(shadow = heroShadow)
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 314.dp)
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val sideMarginPx = 8.dp.roundToPx()
            val iconSpacingPx = 6.dp.roundToPx()

            val placeableIcon = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
            val placeableTemp = measurables[3].measure(constraints.copy(minWidth = 0, minHeight = 0))
            val placeableSubInfo = measurables[4].measure(constraints.copy(minWidth = 0, minHeight = 0))

            val cityMaxW = (width - sideMarginPx * 2 - (placeableIcon.width + iconSpacingPx) * 2).coerceAtLeast(100)
            val placeableCity = measurables[0].measure(
                constraints.copy(minWidth = 0, maxWidth = cityMaxW, minHeight = 0)
            )
            val placeableCondition = measurables[2].measure(
                constraints.copy(minWidth = 0, maxWidth = (width - sideMarginPx * 2).coerceAtLeast(100), minHeight = 0)
            )

            val cityY = 8.dp.roundToPx()
            val condY = maxOf(46.dp.roundToPx(), cityY + placeableCity.height + 4.dp.roundToPx())
            val tempY = maxOf(74.dp.roundToPx(), condY + placeableCondition.height)
            val subInfoY = maxOf(224.dp.roundToPx(), tempY + placeableTemp.height + 10.dp.roundToPx())
            val totalHeight = maxOf(314.dp.roundToPx(), subInfoY + placeableSubInfo.height + 12.dp.roundToPx())

            layout(width, totalHeight) {
                val cityX = ((width - placeableCity.width) / 2).coerceAtLeast(sideMarginPx + placeableIcon.width + iconSpacingPx)
                placeableCity.placeRelative(cityX, cityY)

                val iconX = cityX - placeableIcon.width - iconSpacingPx
                val iconY = cityY + (placeableCity.height - placeableIcon.height) / 2
                placeableIcon.placeRelative(iconX, iconY)

                placeableCondition.placeRelative((width - placeableCondition.width) / 2, condY)
                placeableTemp.placeRelative((width - placeableTemp.width) / 2, tempY)
                placeableSubInfo.placeRelative((width - placeableSubInfo.width) / 2, subInfoY)
            }
        }
    }
}

/**
 * 縦型スクリーンセーバー下部のクリーンなフローティング時計ピル。
 * 背景のモヤ・発光演出は使わず、メイン画面下部のフローティングツールバーと同じ
 * Material 3 Expressive カプセル表現でナビゲーションバー非表示の下端にすっきり配置する。
 */
@Composable
private fun DreamBottomClockPill(
    nowMillis: Long,
    language: AppLanguage,
    showSeconds: Boolean,
    hazeState: HazeState?,
    isFrostedGlassEnabled: Boolean,
    isCompact: Boolean,
    isDarkTheme: Boolean,
    isPureBlack: Boolean,
    shiftX: Dp,
    shiftY: Dp,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val dateObj = remember(nowMillis / 1000L) { Date(nowMillis) }
    val clockPattern = if (showSeconds) "HH:mm:ss" else "HH:mm"
    val clockText = remember(dateObj, clockPattern) {
        SimpleDateFormat(clockPattern, Locale.getDefault()).format(dateObj)
    }
    val dateText = remember(dateObj, language) {
        SimpleDateFormat("M/d (EEE)", Locale.getDefault()).format(dateObj)
    }

    val containerColor = if (isPureBlack) {
        Color.Black
    } else {
        getFrostedCardColor(
            isFrosted = isFrostedGlassEnabled,
            isDark = isDarkTheme,
            colorScheme = colorScheme
        )
    }
    val borderColor = if (isPureBlack) {
        Color.White.copy(alpha = 0.72f)
    } else if (isDarkTheme) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
    val primaryTextColor = if (isPureBlack) Color.White.copy(alpha = 0.94f) else colorScheme.onSurface
    val secondaryTextColor = if (isPureBlack) Color.White.copy(alpha = 0.68f) else colorScheme.onSurfaceVariant

    val clockFontSize = when {
        isCompact && showSeconds -> 16.sp
        isCompact -> 20.sp
        showSeconds -> 30.sp
        else -> 36.sp
    }

    Box(
        modifier = modifier
            .offset(x = shiftX, y = shiftY * 0.65f)
            .padding(bottom = if (isCompact) 8.dp else 18.dp, start = 20.dp, end = 20.dp)
            .frostedGlassEffect(
                hazeState = if (isFrostedGlassEnabled) hazeState else null,
                isFrosted = isFrostedGlassEnabled,
                blurRadius = if (isCompact) 14.dp else 22.dp,
                shape = CircleShape
            )
            .clip(CircleShape)
            .background(containerColor, CircleShape)
            .border(1.dp, borderColor, CircleShape)
            .padding(
                horizontal = if (isCompact) 14.dp else 26.dp,
                vertical = if (isCompact) 6.dp else 11.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 14.dp)
        ) {
            Text(
                text = clockText,
                fontFamily = GoogleSansFlexHeroTemp,
                fontWeight = FontWeight.Black,
                fontSize = clockFontSize,
                lineHeight = clockFontSize,
                letterSpacing = (-0.8).sp,
                color = primaryTextColor,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
            Text(
                text = dateText,
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (isCompact) 10.sp else 15.sp,
                color = secondaryTextColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DreamActionIconButton(
    icon: ImageVector,
    hazeState: HazeState?,
    isFrosted: Boolean,
    isPureBlack: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val bgColor = if (isPureBlack) {
        Color.Black
    } else {
        getFrostedCardColor(isFrosted = isFrosted, isDark = isDarkTheme, colorScheme = colorScheme)
    }
    val borderColor = if (isPureBlack) {
        Color.White.copy(alpha = 0.72f)
    } else if (isDarkTheme) {
        Color.White.copy(alpha = 0.20f)
    } else {
        Color.White.copy(alpha = 0.55f)
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .frostedGlassEffect(
                hazeState = if (isFrosted) hazeState else null,
                isFrosted = isFrosted,
                blurRadius = 18.dp,
                shape = CircleShape
            )
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isPureBlack) Color.White else colorScheme.onSurface,
            modifier = Modifier.size(21.dp)
        )
    }
}
