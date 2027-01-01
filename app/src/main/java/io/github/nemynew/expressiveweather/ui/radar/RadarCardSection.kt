package io.github.nemynew.expressiveweather.ui.radar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nemynew.expressiveweather.R
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppStrings
import io.github.nemynew.expressiveweather.data.RadarColorScheme
import io.github.nemynew.expressiveweather.data.RadarDataSource
import io.github.nemynew.expressiveweather.data.RadarRepository
import io.github.nemynew.expressiveweather.data.RadarSourceMode
import io.github.nemynew.expressiveweather.data.RainViewerRepository
import io.github.nemynew.expressiveweather.data.RainViewerResponse
import io.github.nemynew.expressiveweather.data.RadarProviderRegistry
import io.github.nemynew.expressiveweather.data.WeatherCondition
import io.github.nemynew.expressiveweather.data.isLocationOrCountryInJapan
import io.github.nemynew.expressiveweather.data.isLocationOrCountryInUnitedStates
import io.github.nemynew.expressiveweather.theme.LocalDarkTheme
import io.github.nemynew.expressiveweather.theme.WeatherAtmosphereTheme
import io.github.nemynew.expressiveweather.theme.currentAccentPalette
import io.github.nemynew.expressiveweather.ui.components.frostedGlassEffect
import io.github.nemynew.expressiveweather.ui.components.getFrostedCardBorder
import io.github.nemynew.expressiveweather.ui.components.getFrostedCardColor
import dev.chrisbanes.haze.HazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RadarCardSection(
    latitude: Double,
    longitude: Double,
    cityName: String,
    atmosphere: WeatherAtmosphereTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    country: String? = null,
    condition: WeatherCondition? = null,
    isFrostedGlassEnabled: Boolean = true,
    hazeState: HazeState? = null,
    isColorful: Boolean = true,
    showSourceBadge: Boolean = false,
    showZoomBadge: Boolean = false,
    isTileMode: Boolean = false,
    isScrollInProgress: Boolean = false,
    isEditMode: Boolean = false
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val isAppDark = LocalDarkTheme.current
    val isDark = io.github.nemynew.expressiveweather.theme.LocalDarkTheme.current
    val cardColor = getFrostedCardColor(isFrostedGlassEnabled, isDark, MaterialTheme.colorScheme)
    val cardBorder = getFrostedCardBorder(isFrostedGlassEnabled, isDark)

    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember(context) { RadarRepository.getInstance(context) }
    val sourceMode by repo.sourceModeFlow.collectAsState()

    var radarData by remember { mutableStateOf<RainViewerResponse?>(null) }
    var dataSource by remember(sourceMode, latitude, longitude, country) {
        mutableStateOf(RadarProviderRegistry.resolveProvider(sourceMode, latitude, longitude, country))
    }
    var isLoading by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentFrameIndex by remember { mutableIntStateOf(-1) }
    var currentTimestamp by remember { mutableLongStateOf(0L) }

    // 過去＋未来ナウキャストの全フレーム
    val allFrames = remember(radarData) {
        if (radarData != null) {
            radarData!!.radar.past + radarData!!.radar.nowcast
        } else {
            emptyList()
        }
    }

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val viewportHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val coroutineScope = rememberCoroutineScope()
    val previewZoom = 10f

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var isInViewport by remember { mutableStateOf(isTileMode) }
    var shouldMountLiteCapture by remember { mutableStateOf(false) }
    var liveMeasuredBounds by remember(latitude, longitude, isAppDark, language) {
        mutableStateOf<DoubleArray?>(null)
    }

    // 1. 日本・海外ともに本物の Google Maps ベース地図スナップショットを最優先でメモリ＆ディスクから即時復元。
    //    キャッシュヒット時は Google Maps MapView を一切起動せず（0ms メインスレッドブロック）、
    //    その上に最新雨雲タイル（JMA / NEXRAD / RainViewer）を 100% Dispatchers.IO で重ね描画する。
    var cachedSnapshot by remember(latitude, longitude, isAppDark, language.code, containerSize) {
        val mem = if (containerSize.width > 0 && containerSize.height > 0) {
            MapsWarmupManager.getMemoryCachedSnapshot(
                latitude = latitude,
                longitude = longitude,
                isDark = isAppDark,
                languageCode = language.code,
                widthPx = containerSize.width,
                heightPx = containerSize.height
            )
        } else {
            null
        }
        mutableStateOf(mem)
    }
    var hasCheckedDiskCache by remember(latitude, longitude, isAppDark, language.code, containerSize) {
        mutableStateOf(cachedSnapshot != null)
    }

    LaunchedEffect(latitude, longitude, isAppDark, language.code, containerSize) {
        if (containerSize.width <= 0 || containerSize.height <= 0) return@LaunchedEffect
        if (cachedSnapshot == null) {
            val loaded = MapsWarmupManager.loadCachedSnapshot(
                context = context,
                latitude = latitude,
                longitude = longitude,
                isDark = isAppDark,
                languageCode = language.code,
                widthPx = containerSize.width,
                heightPx = containerSize.height
            )
            if (loaded != null) {
                cachedSnapshot = loaded
            }
        }
        hasCheckedDiskCache = true
    }

    // 2. キャッシュ未作成時（初回都市・テーマ・画面比率変更時）のみ、
    //    スクロール・ドラッグ静止＆段階的 MapsWarmupManager 初期化後に軽量 Lite Mode MapView を一時マウントして
    //    本物の Google Map ベース画像を 1 回だけキャプチャし、完了直後に破棄してメモリ・GPU を解放する。
    LaunchedEffect(
        hasCheckedDiskCache,
        cachedSnapshot,
        isInViewport,
        isTileMode,
        isScrollInProgress,
        isEditMode,
        containerSize
    ) {
        if (!hasCheckedDiskCache || containerSize.width <= 0 || containerSize.height <= 0) return@LaunchedEffect
        if (cachedSnapshot != null) {
            shouldMountLiteCapture = false
            return@LaunchedEffect
        }
        if (isScrollInProgress || isEditMode) return@LaunchedEffect
        if (isTileMode) {
            kotlinx.coroutines.delay(550L)
            MapsWarmupManager.awaitReadyForMapView(context)
            shouldMountLiteCapture = true
        } else if (isInViewport) {
            kotlinx.coroutines.delay(200L)
            MapsWarmupManager.awaitReadyForMapView(context)
            shouldMountLiteCapture = true
        }
    }

    // レーダーメタデータ通信も起動直後の初回描画・現在地天気取得と競合しないよう遅延（表示開始時は即フェッチ）
    var isMetadataFetchAllowed by remember { mutableStateOf(false) }
    LaunchedEffect(isInViewport, cachedSnapshot, shouldMountLiteCapture, isTileMode) {
        if (isMetadataFetchAllowed) return@LaunchedEffect
        if (isTileMode) {
            kotlinx.coroutines.delay(140L)
            isMetadataFetchAllowed = true
        } else if (isInViewport || cachedSnapshot != null || shouldMountLiteCapture) {
            isMetadataFetchAllowed = true
        } else {
            kotlinx.coroutines.delay(1_600L)
            isMetadataFetchAllowed = true
        }
    }

    // 統合レーダーデータフェッチ（地名・国名・設定変更時に即座に厳密判定）
    LaunchedEffect(latitude, longitude, country, sourceMode, isMetadataFetchAllowed) {
        if (!isMetadataFetchAllowed) return@LaunchedEffect
        isLoading = true
        try {
            val (result, source) = repo.getRadarData(latitude, longitude, country)
            dataSource = source
            if (result.isSuccess) {
                val data = result.getOrNull()
                radarData = data
                val frames = if (data != null) data.radar.past + data.radar.nowcast else emptyList()
                if (frames.isNotEmpty()) {
                    // 初期フレームは「現在（past の末尾、または全体の最新）」
                    val initialIndex = if (data?.radar?.past?.isNotEmpty() == true) {
                        data.radar.past.size - 1
                    } else {
                        frames.size - 1
                    }
                    currentFrameIndex = initialIndex
                    currentTimestamp = frames[initialIndex].time
                } else {
                    currentFrameIndex = -1
                    currentTimestamp = 0L
                }
            } else {
                radarData = null
                currentFrameIndex = -1
                currentTimestamp = 0L
            }
        } finally {
            isLoading = false
        }
    }

    val radarTitle = when (language) {
        AppLanguage.JAPANESE -> "雨雲レーダー"
        AppLanguage.KOREAN -> "강수 레이더"
        AppLanguage.ENGLISH -> "Precipitation Radar"
        AppLanguage.SIMPLIFIED_CHINESE -> "降水雷达"
        AppLanguage.TRADITIONAL_CHINESE -> "降水雷達"
        AppLanguage.SPANISH -> "Radar de precipitaciones"
        AppLanguage.FRENCH -> "Radar de précipitations"
        AppLanguage.PORTUGUESE -> "Radar de precipitação"
        AppLanguage.RUSSIAN -> "Радар осадков"
        AppLanguage.VIETNAMESE -> "Radar lượng mưa"
        AppLanguage.ITALIAN -> "Radar delle precipitazioni"
    }

    val timeFormatter = remember(language) {
        SimpleDateFormat("HH:mm", Locale.getDefault())
    }
    val timeLabel = remember(currentTimestamp, currentFrameIndex, allFrames, language, radarData) {
        val frame = allFrames.getOrNull(currentFrameIndex)
        if (radarData?.isSyntheticData == true || frame?.isSyntheticFallback == true) {
            syntheticRadarTimeLabel(language)
        } else if (currentTimestamp > 0 && frame != null) {
            val baseTimeStr = timeFormatter.format(Date(currentTimestamp * 1000L))
            val pastList = radarData?.radar?.past ?: emptyList()
            val currentObsTime = if (pastList.isNotEmpty()) pastList.last().time else currentTimestamp
            val diffSec = currentTimestamp - currentObsTime
            val diffMin = Math.round(diffSec / 60.0).toInt()

            val relativeStr = when {
                diffMin in -4..4 -> when (language) {
                    AppLanguage.JAPANESE -> "現在"
                    AppLanguage.KOREAN -> "현재"
                    AppLanguage.ENGLISH -> "Now"
                    AppLanguage.SIMPLIFIED_CHINESE -> "现在"
                    AppLanguage.TRADITIONAL_CHINESE -> "現在"
                    AppLanguage.SPANISH -> "Ahora"
                    AppLanguage.FRENCH -> "Maintenant"
                    AppLanguage.PORTUGUESE -> "Agora"
                    AppLanguage.RUSSIAN -> "Сейчас"
                    AppLanguage.VIETNAMESE -> "Hiện tại"
                    AppLanguage.ITALIAN -> "Ora"
                }
                diffMin < 0 -> {
                    val absMin = -diffMin
                    if (absMin >= 60) {
                        val hours = absMin / 60
                        val mins = absMin % 60
                        when (language) {
                            AppLanguage.JAPANESE -> if (mins == 0) "${hours}時間前" else "${hours}時間${mins}分前"
                            AppLanguage.KOREAN -> if (mins == 0) "${hours}시간 전" else "${hours}시간 ${mins}분 전"
                            AppLanguage.ENGLISH -> if (mins == 0) "${hours}h ago" else "${hours}h ${mins}m ago"
                            AppLanguage.SIMPLIFIED_CHINESE -> if (mins == 0) "${hours}小时前" else "${hours}小时${mins}分前"
                            AppLanguage.TRADITIONAL_CHINESE -> if (mins == 0) "${hours}小時前" else "${hours}小時${mins}分前"
                            AppLanguage.SPANISH -> if (mins == 0) "Hace ${hours}h" else "Hace ${hours}h ${mins}m"
                            AppLanguage.FRENCH -> if (mins == 0) "Il y a ${hours}h" else "Il y a ${hours}h ${mins}m"
                            AppLanguage.PORTUGUESE -> if (mins == 0) "Há ${hours}h" else "Há ${hours}h ${mins}m"
                            AppLanguage.RUSSIAN -> if (mins == 0) "${hours} ч назад" else "${hours} ч ${mins} мин назад"
                            AppLanguage.VIETNAMESE -> if (mins == 0) "${hours} giờ trước" else "${hours} giờ ${mins} phút trước"
                            AppLanguage.ITALIAN -> if (mins == 0) "${hours}h fa" else "${hours}h ${mins}m fa"
                        }
                    } else {
                        when (language) {
                            AppLanguage.JAPANESE -> "${absMin}分前"
                            AppLanguage.KOREAN -> "${absMin}분 전"
                            AppLanguage.ENGLISH -> "${absMin}m ago"
                            AppLanguage.SIMPLIFIED_CHINESE -> "${absMin}分钟前"
                            AppLanguage.TRADITIONAL_CHINESE -> "${absMin}分鐘前"
                            AppLanguage.SPANISH -> "Hace ${absMin}m"
                            AppLanguage.FRENCH -> "Il y a ${absMin}m"
                            AppLanguage.PORTUGUESE -> "Há ${absMin}m"
                            AppLanguage.RUSSIAN -> "${absMin} мин назад"
                            AppLanguage.VIETNAMESE -> "${absMin} phút trước"
                            AppLanguage.ITALIAN -> "${absMin}m fa"
                        }
                    }
                }
                else -> {
                    if (diffMin >= 60) {
                        val hours = diffMin / 60
                        val mins = diffMin % 60
                        when (language) {
                            AppLanguage.JAPANESE -> if (mins == 0) "+${hours}時間後" else "+${hours}時間${mins}分後"
                            AppLanguage.KOREAN -> if (mins == 0) "+${hours}시간 후" else "+${hours}시간 ${mins}분 후"
                            AppLanguage.ENGLISH -> if (mins == 0) "+${hours}h" else "+${hours}h ${mins}m"
                            AppLanguage.SIMPLIFIED_CHINESE -> if (mins == 0) "+${hours}小时" else "+${hours}小时${mins}分"
                            AppLanguage.TRADITIONAL_CHINESE -> if (mins == 0) "+${hours}小時" else "+${hours}小時${mins}分"
                            AppLanguage.SPANISH -> if (mins == 0) "+${hours}h" else "+${hours}h ${mins}m"
                            AppLanguage.FRENCH -> if (mins == 0) "+${hours}h" else "+${hours}h ${mins}m"
                            AppLanguage.PORTUGUESE -> if (mins == 0) "+${hours}h" else "+${hours}h ${mins}m"
                            AppLanguage.RUSSIAN -> if (mins == 0) "+${hours} ч" else "+${hours} ч ${mins} м"
                            AppLanguage.VIETNAMESE -> if (mins == 0) "+${hours} giờ" else "+${hours} giờ ${mins} phút"
                            AppLanguage.ITALIAN -> if (mins == 0) "+${hours}h" else "+${hours}h ${mins}m"
                        }
                    } else {
                        when (language) {
                            AppLanguage.JAPANESE -> "+${diffMin}分予測"
                            AppLanguage.KOREAN -> "+${diffMin}분 예측"
                            AppLanguage.ENGLISH -> "+${diffMin}m forecast"
                            AppLanguage.SIMPLIFIED_CHINESE -> "+${diffMin}分预测"
                            AppLanguage.TRADITIONAL_CHINESE -> "+${diffMin}分預測"
                            AppLanguage.SPANISH -> "+${diffMin}m prev."
                            AppLanguage.FRENCH -> "+${diffMin}m prév."
                            AppLanguage.PORTUGUESE -> "+${diffMin}m prev."
                            AppLanguage.RUSSIAN -> "+${diffMin} мин прогн."
                            AppLanguage.VIETNAMESE -> "+${diffMin} phút dự báo"
                            AppLanguage.ITALIAN -> "+${diffMin}m prev."
                        }
                    }
                }
            }
            "$baseTimeStr ($relativeStr)"
        } else {
            ""
        }
    }

    val cardShape = RoundedCornerShape(if (isTileMode) 32.dp else 28.dp)
    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .frostedGlassEffect(hazeState, isFrostedGlassEnabled, shape = cardShape)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(if (isTileMode) 16.dp else 18.dp)
        ) {
            // 1. ヘッダー: タイトル + サブタイトル + 時刻バッジ（従来デザイン統一）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = radarTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        maxLines = 1
                    )
                    val sourceLabel = when (dataSource) {
                        RadarDataSource.JMA_NOWCAST -> when (language) {
                            AppLanguage.JAPANESE -> "気象庁 高解像度降水ナウキャスト"
                            AppLanguage.KOREAN -> "일본 기상청 고해상도 강수 나우캐스트"
                            AppLanguage.ENGLISH -> "JMA High-Resolution Nowcast"
                            AppLanguage.SIMPLIFIED_CHINESE -> "日本气象厅 高分辨率降水临近预报"
                            AppLanguage.TRADITIONAL_CHINESE -> "日本氣象廳 高解析度降水臨近預報"
                            AppLanguage.SPANISH -> "JMA Nowcast de alta resolución"
                            AppLanguage.FRENCH -> "JMA Nowcast haute résolution"
                            AppLanguage.PORTUGUESE -> "JMA Nowcast de alta resolução"
                            AppLanguage.RUSSIAN -> "JMA Nowcast высокого разрешения"
                            AppLanguage.VIETNAMESE -> "JMA Nowcast độ phân giải cao"
                            AppLanguage.ITALIAN -> "JMA Nowcast ad alta risoluzione"
                        }
                        RadarDataSource.US_NEXRAD_HRRR -> when (language) {
                            AppLanguage.JAPANESE -> "全米 NEXRAD / HRRR (実況・外挿予測・予報)"
                            AppLanguage.KOREAN -> "미국 NEXRAD / HRRR (실황·외삽 예측·예보)"
                            AppLanguage.ENGLISH -> "US NEXRAD / HRRR (Obs, Nowcast, Forecast)"
                            AppLanguage.SIMPLIFIED_CHINESE -> "全美 NEXRAD / HRRR（实况/外推/预报）"
                            AppLanguage.TRADITIONAL_CHINESE -> "全美 NEXRAD / HRRR（實況/外推/預報）"
                            AppLanguage.SPANISH -> "EE. UU. NEXRAD / HRRR (Obs., Nowcast, Prev.)"
                            AppLanguage.FRENCH -> "É.-U. NEXRAD / HRRR (Obs., Nowcast, Prév.)"
                            AppLanguage.PORTUGUESE -> "EUA NEXRAD / HRRR (Obs., Nowcast, Prev.)"
                            AppLanguage.RUSSIAN -> "США NEXRAD / HRRR (Набл., Nowcast, Прогноз)"
                            AppLanguage.VIETNAMESE -> "Mỹ NEXRAD / HRRR (Thực tế, Nowcast, Dự báo)"
                            AppLanguage.ITALIAN -> "USA NEXRAD / HRRR (Oss., Nowcast, Prev.)"
                        }
                        RadarDataSource.RAIN_VIEWER -> when (language) {
                            AppLanguage.JAPANESE -> "世界レーダー (RainViewer)"
                            AppLanguage.KOREAN -> "글로벌 레이더 (RainViewer)"
                            AppLanguage.ENGLISH -> "Global Radar (RainViewer)"
                            AppLanguage.SIMPLIFIED_CHINESE -> "全球雷达 (RainViewer)"
                            AppLanguage.TRADITIONAL_CHINESE -> "全球雷達 (RainViewer)"
                            AppLanguage.SPANISH -> "Radar global (RainViewer)"
                            AppLanguage.FRENCH -> "Radar mondial (RainViewer)"
                            AppLanguage.PORTUGUESE -> "Radar global (RainViewer)"
                            AppLanguage.RUSSIAN -> "Глобальный радар (RainViewer)"
                            AppLanguage.VIETNAMESE -> "Radar toàn cầu (RainViewer)"
                            AppLanguage.ITALIAN -> "Radar globale (RainViewer)"
                        }
                    }
                    Text(
                        text = sourceLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                if (timeLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isTileMode) 10.dp else 14.dp))

            // 2. 地図プレビュー (ボックス)
            // 日本・海外問わず全地域で本物の Google Maps を使用しつつ：
            // - 2回目以降：WebP＋地理境界キャッシュを 5ms 未満で即時表示（MapView 未起動 = 0ms メインスレッドブロック）
            // - 初回のみ：SurfaceView / OpenGL なしの超軽量 Lite Mode MapView で1回だけベース画像をキャプチャし即解放
            // - 雨雲レイヤー＆再生アニメーション：全フレームを 100% Dispatchers.IO で正確投影＆滑らか描画
            val fallbackBounds = remember(latitude, longitude, previewZoom, containerSize, density) {
                if (containerSize.width > 0 && containerSize.height > 0) {
                    RadarPreviewMath.estimateBoundsFromCamera(
                        latitude = latitude,
                        longitude = longitude,
                        zoom = previewZoom,
                        widthPx = containerSize.width,
                        heightPx = containerSize.height,
                        density = density.density
                    )
                } else null
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isTileMode) Modifier.weight(1f) else Modifier.height(190.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .onSizeChanged { sz ->
                        if (sz.width > 0 && sz.height > 0 &&
                            (kotlin.math.abs(sz.width - containerSize.width) > 24 ||
                                kotlin.math.abs(sz.height - containerSize.height) > 24)
                        ) {
                            containerSize = sz
                        }
                    }
                    .onGloballyPositioned { coords ->
                        if (!isTileMode) {
                            val bounds = coords.boundsInWindow()
                            val visibleNow = bounds.height > 0f &&
                                bounds.top < viewportHeightPx &&
                                bounds.bottom > 0f
                            if (isInViewport != visibleNow) {
                                isInViewport = visibleNow
                            }
                        }
                    }
            ) {
                val frames = allFrames
                val host = radarData?.host ?: "https://tilecache.rainviewer.com"

                // キャッシュ未作成時のみ Lite Mode Google Maps でベース地図を1回キャプチャ（完了後すぐアンマウント）
                if (cachedSnapshot == null && shouldMountLiteCapture && containerSize.width > 0 && containerSize.height > 0) {
                    LiteGoogleMapCaptureView(
                        latitude = latitude,
                        longitude = longitude,
                        zoom = previewZoom,
                        isDark = isAppDark,
                        containerWidthPx = containerSize.width,
                        containerHeightPx = containerSize.height,
                        onBoundsMeasured = { b -> liveMeasuredBounds = b },
                        onSnapshotCaptured = { captured ->
                            val copy = runCatching {
                                captured.bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                            }.getOrNull()
                            if (copy != null) {
                                val savedEntry = captured.copy(bitmap = copy)
                                cachedSnapshot = savedEntry
                                shouldMountLiteCapture = false
                                coroutineScope.launch {
                                    MapsWarmupManager.saveSnapshot(
                                        context = context,
                                        latitude = latitude,
                                        longitude = longitude,
                                        isDark = isAppDark,
                                        languageCode = language.code,
                                        widthPx = containerSize.width,
                                        heightPx = containerSize.height,
                                        snapshot = savedEntry
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 本物 Google Maps スナップショット＋リアルタイム雨雲オーバーレイ＋現在地ピン＋再生ループ
                if (cachedSnapshot != null || shouldMountLiteCapture) {
                    GoogleMapOverlayPreviewLayer(
                        snapshot = cachedSnapshot,
                        fallbackBounds = liveMeasuredBounds ?: fallbackBounds,
                        containerWidthPx = containerSize.width.coerceAtLeast(320),
                        containerHeightPx = containerSize.height.coerceAtLeast(190),
                        radarFrames = frames,
                        host = host,
                        dataSource = dataSource,
                        isPlaying = isPlaying,
                        currentFrameIndex = currentFrameIndex,
                        colorScheme = RadarColorScheme.UNIVERSAL_BLUE,
                        isDark = isAppDark,
                        showZoomBadge = showZoomBadge,
                        onFrameChanged = { index, timestamp ->
                            currentFrameIndex = index
                            currentTimestamp = timestamp
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // 未キャッシュかつ待機中は 120Hz スピナーを回さない静的プレースホルダーを表示
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                // タップで確実に全画面詳細（フル機能 Google Maps）へ遷移するためのオーバーレイ
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onClick() }
                )

                // 右下のデータソースクレジット (デバッグ設定・デフォルトはオフ)
                if (showSourceBadge) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Text(
                            text = when (dataSource) {
                                RadarDataSource.JMA_NOWCAST -> when (language) {
                                    AppLanguage.JAPANESE -> "気象庁 ナウキャスト"
                                    AppLanguage.KOREAN -> "기상청 나우캐스트"
                                    AppLanguage.ENGLISH -> "JMA Nowcast"
                                    AppLanguage.SIMPLIFIED_CHINESE -> "气象厅 临近预报"
                                    AppLanguage.TRADITIONAL_CHINESE -> "氣象廳 臨近預報"
                                    AppLanguage.SPANISH -> "JMA Nowcast"
                                    AppLanguage.FRENCH -> "JMA Nowcast"
                                    AppLanguage.PORTUGUESE -> "JMA Nowcast"
                                    AppLanguage.RUSSIAN -> "JMA Nowcast"
                                    AppLanguage.VIETNAMESE -> "JMA Nowcast"
                                    AppLanguage.ITALIAN -> "JMA Nowcast"
                                }
                                RadarDataSource.US_NEXRAD_HRRR -> when (language) {
                                    AppLanguage.JAPANESE -> "NEXRAD / HRRR (実況・外挿・予報)"
                                    AppLanguage.KOREAN -> "NEXRAD / HRRR (실황·외삽·예보)"
                                    AppLanguage.ENGLISH -> "NEXRAD / HRRR (Obs/Forecast)"
                                    AppLanguage.SIMPLIFIED_CHINESE -> "NEXRAD / HRRR (实况/预报)"
                                    AppLanguage.TRADITIONAL_CHINESE -> "NEXRAD / HRRR (實況/預報)"
                                    AppLanguage.SPANISH -> "NEXRAD / HRRR (Obs./Prev.)"
                                    AppLanguage.FRENCH -> "NEXRAD / HRRR (Obs./Prév.)"
                                    AppLanguage.PORTUGUESE -> "NEXRAD / HRRR (Obs./Prev.)"
                                    AppLanguage.RUSSIAN -> "NEXRAD / HRRR (Набл./Прогн.)"
                                    AppLanguage.VIETNAMESE -> "NEXRAD / HRRR (Thực tế/Dự báo)"
                                    AppLanguage.ITALIAN -> "NEXRAD / HRRR (Oss./Prev.)"
                                }
                                RadarDataSource.RAIN_VIEWER -> "RainViewer"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isTileMode) 8.dp else 10.dp))

            // 3. フッター操作: ミニ再生トグル & ガイド
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp)
                    ) {
                        IconButton(
                            onClick = { isPlaying = !isPlaying },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) {
                                    when (language) {
                                        AppLanguage.JAPANESE -> "一時停止"
                                        AppLanguage.KOREAN -> "일시정지"
                                        AppLanguage.ENGLISH -> "Pause"
                                        AppLanguage.SIMPLIFIED_CHINESE -> "暂停"
                                        AppLanguage.TRADITIONAL_CHINESE -> "暫停"
                                        AppLanguage.SPANISH -> "Pausar"
                                        AppLanguage.FRENCH -> "Pause"
                                        AppLanguage.PORTUGUESE -> "Pausar"
                                        AppLanguage.RUSSIAN -> "Пауза"
                                        AppLanguage.VIETNAMESE -> "Tạm dừng"
                                        AppLanguage.ITALIAN -> "Pausa"
                                    }
                                } else {
                                    when (language) {
                                        AppLanguage.JAPANESE -> "再生"
                                        AppLanguage.KOREAN -> "재생"
                                        AppLanguage.ENGLISH -> "Play"
                                        AppLanguage.SIMPLIFIED_CHINESE -> "播放"
                                        AppLanguage.TRADITIONAL_CHINESE -> "播放"
                                        AppLanguage.SPANISH -> "Reproducir"
                                        AppLanguage.FRENCH -> "Lire"
                                        AppLanguage.PORTUGUESE -> "Reproduzir"
                                        AppLanguage.RUSSIAN -> "Воспроизвести"
                                        AppLanguage.VIETNAMESE -> "Phát"
                                        AppLanguage.ITALIAN -> "Riproduci"
                                    }
                                },
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // フレーム進行インジケーター（選択アクセントモードに準拠）
                    val accentPalette = currentAccentPalette()
                    val framesCount = allFrames.size
                    if (framesCount > 0) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val displayDots = minOf(framesCount, 16)
                            repeat(displayDots) { idx ->
                                val frameIdx = (idx * framesCount) / displayDots
                                val nextFrameIdx = ((idx + 1) * framesCount) / displayDots
                                val targetF = allFrames.getOrNull(frameIdx)
                                val isForecast = targetF?.isForecast == true
                                val isExtrap = targetF?.resolutionInfo?.contains("外挿") == true
                                val isActive = currentFrameIndex in frameIdx until nextFrameIdx
                                Box(
                                    modifier = Modifier
                                        .size(if (isActive) 5.dp else 3.5.dp)
                                        .background(
                                            color = when {
                                                isActive -> MaterialTheme.colorScheme.primary
                                                isExtrap -> accentPalette.radarExtrap.copy(alpha = 0.85f)
                                                isForecast -> accentPalette.radarForecast.copy(alpha = 0.65f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                            },
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
