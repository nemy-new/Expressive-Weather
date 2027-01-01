package io.github.nemynew.expressiveweather.ui.radar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.RadarColorScheme
import io.github.nemynew.expressiveweather.data.RadarDataSource
import io.github.nemynew.expressiveweather.data.RadarFrame
import io.github.nemynew.expressiveweather.data.local.LocationKeyNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * Web Mercator XYZ タイル幾何計算・Google Maps 地理境界 (LatLngBounds) 投影ヘルパー。
 * ユニットテストから直接検証できるよう Android UI 非依存で切り出し。
 */
internal object RadarPreviewMath {
    const val TILE_SIZE = 256.0

    data class TileCoord(
        val rawX: Int,
        val wrappedX: Int,
        val y: Int
    )

    data class BoundsProjection(
        val zoom: Int,
        val xLeftPx: Double,
        val xRightPx: Double,
        val yTopPx: Double,
        val yBottomPx: Double,
        val tiles: List<TileCoord>
    )

    fun latLonToWorldPixel(latitude: Double, longitude: Double, zoom: Int): Pair<Double, Double> {
        val clampedZoom = zoom.coerceIn(0, 18)
        val worldTiles = (1 shl clampedZoom).toDouble()
        val clampedLat = latitude.coerceIn(-85.05112878, 85.05112878)
        val tileX = ((longitude + 180.0) / 360.0) * worldTiles
        val latRad = Math.toRadians(clampedLat)
        val tileY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * worldTiles
        return (tileX * TILE_SIZE) to (tileY * TILE_SIZE)
    }

    /**
     * Google Maps の camera (lat, lon, zoom) と View の実ピクセル寸法・density から、
     * visibleRegion が取得できない場合のフォールバック地理境界 (south, north, west, east) を厳密計算する。
     */
    fun estimateBoundsFromCamera(
        latitude: Double,
        longitude: Double,
        zoom: Float,
        widthPx: Int,
        heightPx: Int,
        density: Float
    ): DoubleArray {
        val safeDensity = density.coerceAtLeast(1f).toDouble()
        val worldPx = TILE_SIZE * safeDensity * 2.0.pow(zoom.toDouble())
        val centerX = ((longitude + 180.0) / 360.0) * worldPx
        val latRad = Math.toRadians(latitude.coerceIn(-85.05112878, 85.05112878))
        val centerY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * worldPx

        val halfW = widthPx.coerceAtLeast(64) / 2.0
        val halfH = heightPx.coerceAtLeast(64) / 2.0

        val westLon = ((centerX - halfW) / worldPx) * 360.0 - 180.0
        val eastLon = ((centerX + halfW) / worldPx) * 360.0 - 180.0
        val northY = ((centerY - halfH) / worldPx).coerceIn(0.0, 1.0)
        val southY = ((centerY + halfH) / worldPx).coerceIn(0.0, 1.0)

        fun yNormToLat(yNorm: Double): Double {
            val n = PI - 2.0 * PI * yNorm
            return Math.toDegrees(kotlin.math.atan(0.5 * (exp(n) - exp(-n))))
        }

        val northLat = yNormToLat(northY)
        val southLat = yNormToLat(southY)
        fun wrapLon(lon: Double): Double {
            var v = lon
            while (v < -180.0) v += 360.0
            while (v > 180.0) v -= 360.0
            return v
        }
        return doubleArrayOf(southLat, northLat, wrapLon(westLon), wrapLon(eastLon))
    }

    /**
     * レーダー配信ソースと表示範囲に応じて最適な雨雲タイルズームを選択する。
     */
    fun chooseRadarTileZoom(
        dataSource: RadarDataSource,
        south: Double,
        north: Double
    ): Int {
        val latSpan = abs(north - south).coerceAtLeast(0.05)
        return when (dataSource) {
            RadarDataSource.JMA_NOWCAST -> if (latSpan <= 1.6) 10 else 8
            RadarDataSource.US_NEXRAD_HRRR -> if (latSpan <= 1.8) 9 else 8
            RadarDataSource.RAIN_VIEWER -> 7
        }
    }

    /**
     * Google Maps の地理境界 (south, north, west, east) を指定ズームの Web Mercator タイル群へ厳密マッピングする。
     */
    fun computeBoundsProjection(
        south: Double,
        north: Double,
        west: Double,
        east: Double,
        zoom: Int
    ): BoundsProjection {
        val clampedZoom = zoom.coerceIn(0, 18)
        val worldTiles = 1 shl clampedZoom
        val worldPx = worldTiles * TILE_SIZE

        val (xLeftRaw, yTopPx) = latLonToWorldPixel(north, west, clampedZoom)
        val (xRightInit, yBottomPx) = latLonToWorldPixel(south, east, clampedZoom)
        val xRightPx = if (xRightInit <= xLeftRaw) xRightInit + worldPx else xRightInit

        val minTileX = floor(xLeftRaw / TILE_SIZE).toInt()
        val maxTileX = floor((xRightPx - 0.001) / TILE_SIZE).toInt()
        val minTileY = floor(yTopPx / TILE_SIZE).toInt().coerceIn(0, worldTiles - 1)
        val maxTileY = floor((yBottomPx - 0.001) / TILE_SIZE).toInt().coerceIn(0, worldTiles - 1)

        val coords = buildList {
            for (ty in minTileY..maxTileY) {
                for (txRaw in minTileX..maxTileX) {
                    val wrapped = ((txRaw % worldTiles) + worldTiles) % worldTiles
                    add(TileCoord(rawX = txRaw, wrappedX = wrapped, y = ty))
                }
            }
        }
        return BoundsProjection(
            zoom = clampedZoom,
            xLeftPx = xLeftRaw,
            xRightPx = xRightPx,
            yTopPx = yTopPx,
            yBottomPx = yBottomPx,
            tiles = coords
        )
    }

    /**
     * プレビューモード（isInteractive = false）で保持すべきアクティブオーバーレイインデックス集合を計算。
     * 停止中は現在フレーム 1 枚のみとし、再生中またはインタラクティブ時のみ ±1 スライディングウィンドウを張る。
     */
    fun resolveOverlayWindowIndices(
        targetIndex: Int,
        frameCount: Int,
        isInteractive: Boolean,
        isPlaying: Boolean
    ): Set<Int> {
        if (frameCount <= 0 || targetIndex !in 0 until frameCount) return emptySet()
        if (!isInteractive && !isPlaying) return setOf(targetIndex)
        return (targetIndex - 1..targetIndex + 1).filter { it in 0 until frameCount }.toSet()
    }
}

/**
 * 任意の Google Maps 地理境界 (south, north, west, east) に合わせて、
 * JMA / US NEXRAD / RainViewer の雨雲タイルを 100% Dispatchers.IO で合成する軽量オーバーレイレンダラー。
 */
internal object RadarOverlayBitmapRenderer {
    private const val MAX_OVERLAY_WIDTH = 720
    private const val MAX_OVERLAY_HEIGHT = 480

    private val overlayMemoryCache = object : LruCache<String, Bitmap>(10 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    suspend fun renderOverlayForBounds(
        context: Context,
        south: Double,
        north: Double,
        west: Double,
        east: Double,
        targetWidthPx: Int,
        targetHeightPx: Int,
        frame: RadarFrame,
        host: String,
        dataSource: RadarDataSource,
        colorScheme: RadarColorScheme,
        isDark: Boolean
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (north <= south + 0.0005) return@withContext null
        RadarTileDiskCache.init(context.applicationContext)

        val scale = minOf(
            1f,
            MAX_OVERLAY_WIDTH.toFloat() / targetWidthPx.coerceAtLeast(120).toFloat(),
            MAX_OVERLAY_HEIGHT.toFloat() / targetHeightPx.coerceAtLeast(100).toFloat()
        )
        val outW = (targetWidthPx.coerceAtLeast(120) * scale).roundToInt().coerceIn(120, MAX_OVERLAY_WIDTH)
        val outH = (targetHeightPx.coerceAtLeast(100) * scale).roundToInt().coerceIn(100, MAX_OVERLAY_HEIGHT)
        val radarZoom = RadarPreviewMath.chooseRadarTileZoom(dataSource, south, north)

        val cacheKey = buildString {
            append(frame.time).append('|')
            append(frame.tileUrlTemplate ?: frame.path).append('|')
            append(LocationKeyNormalizer.normalize((south + north) / 2.0, (west + east) / 2.0)).append('|')
            append(radarZoom).append('|').append(outW).append('x').append(outH).append('|')
            append(if (isDark) 'd' else 'l')
        }
        synchronized(overlayMemoryCache) {
            overlayMemoryCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }
        }

        val proj = RadarPreviewMath.computeBoundsProjection(
            south = south,
            north = north,
            west = west,
            east = east,
            zoom = radarZoom
        )
        val spanX = (proj.xRightPx - proj.xLeftPx).takeIf { it > 0.01 } ?: return@withContext null
        val spanY = (proj.yBottomPx - proj.yTopPx).takeIf { it > 0.01 } ?: return@withContext null

        val provider = RadarTileProvider(frame, host, colorScheme)
        val tileBitmaps = coroutineScope {
            proj.tiles.take(20).map { tc ->
                async {
                    val tile = withTimeoutOrNull(4_500L) {
                        provider.getTile(tc.wrappedX, tc.y, radarZoom)
                    }
                    val bytes = tile?.data
                    val bmp = if (bytes != null && bytes.size > 120) {
                        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                    } else {
                        null
                    }
                    (tc.rawX to tc.y) to bmp
                }
            }.awaitAll().toMap()
        }

        val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)
        val alphaVal = when (dataSource) {
            RadarDataSource.JMA_NOWCAST -> if (isDark) 190 else 204
            RadarDataSource.US_NEXRAD_HRRR -> if (isDark) 196 else 210
            RadarDataSource.RAIN_VIEWER -> if (isDark) 168 else 182
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = alphaVal }
        val scaleX = outW / spanX
        val scaleY = outH / spanY
        var drewAny = false

        for (tc in proj.tiles) {
            val bmp = tileBitmaps[tc.rawX to tc.y] ?: continue
            val tileLeft = tc.rawX * RadarPreviewMath.TILE_SIZE
            val tileTop = tc.y * RadarPreviewMath.TILE_SIZE
            val dstLeft = ((tileLeft - proj.xLeftPx) * scaleX).toFloat()
            val dstTop = ((tileTop - proj.yTopPx) * scaleY).toFloat()
            val dstRight = ((tileLeft + RadarPreviewMath.TILE_SIZE - proj.xLeftPx) * scaleX).toFloat()
            val dstBottom = ((tileTop + RadarPreviewMath.TILE_SIZE - proj.yTopPx) * scaleY).toFloat()
            canvas.drawBitmap(bmp, null, RectF(dstLeft, dstTop, dstRight, dstBottom), paint)
            bmp.recycle()
            drewAny = true
        }

        if (!drewAny) {
            outBitmap.recycle()
            return@withContext null
        }

        synchronized(overlayMemoryCache) {
            overlayMemoryCache.put(cacheKey, outBitmap)
        }
        outBitmap
    }
}

/**
 * キャッシュ済み本物 Google Maps ベース画像＋100% オフスレッド雨雲オーバーレイ＋現在地ピン＋再生アニメーション。
 * MapView を一切起動せずに動作するため、2回目以降の起動・スクロール時はフレーム落ちゼロ。
 */
@Composable
fun GoogleMapOverlayPreviewLayer(
    snapshot: CachedGoogleMapSnapshot?,
    fallbackBounds: DoubleArray?,
    containerWidthPx: Int,
    containerHeightPx: Int,
    radarFrames: List<RadarFrame>,
    host: String,
    dataSource: RadarDataSource,
    isPlaying: Boolean,
    currentFrameIndex: Int,
    colorScheme: RadarColorScheme,
    isDark: Boolean,
    showZoomBadge: Boolean,
    onFrameChanged: (index: Int, timestamp: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pinPrimary = MaterialTheme.colorScheme.primary
    val currentOnFrameChanged by rememberUpdatedState(onFrameChanged)
    val currentFrameIndexState = rememberUpdatedState(currentFrameIndex)
    val radarFramesState = rememberUpdatedState(radarFrames)

    val south = snapshot?.south ?: fallbackBounds?.getOrNull(0)
    val north = snapshot?.north ?: fallbackBounds?.getOrNull(1)
    val west = snapshot?.west ?: fallbackBounds?.getOrNull(2)
    val east = snapshot?.east ?: fallbackBounds?.getOrNull(3)

    val activeFrameIndex = remember(radarFrames, currentFrameIndex) {
        when {
            radarFrames.isEmpty() -> -1
            currentFrameIndex in radarFrames.indices -> currentFrameIndex
            else -> radarFrames.lastIndex
        }
    }

    var radarOverlayImage by remember(south, north, west, east, isDark) {
        mutableStateOf<ImageBitmap?>(null)
    }

    // 1. 表示中フレームの雨雲タイルを 100% Dispatchers.IO で描画＆再生時は次フレーム1枚先読み
    LaunchedEffect(south, north, west, east, containerWidthPx, containerHeightPx, activeFrameIndex, radarFrames, host, dataSource, colorScheme, isDark, isPlaying) {
        if (south == null || north == null || west == null || east == null) {
            radarOverlayImage = null
            return@LaunchedEffect
        }
        val frame = radarFrames.getOrNull(activeFrameIndex)
        if (frame == null) {
            radarOverlayImage = null
            return@LaunchedEffect
        }
        try {
            val bmp = RadarOverlayBitmapRenderer.renderOverlayForBounds(
                context = context,
                south = south,
                north = north,
                west = west,
                east = east,
                targetWidthPx = containerWidthPx,
                targetHeightPx = containerHeightPx,
                frame = frame,
                host = host,
                dataSource = dataSource,
                colorScheme = colorScheme,
                isDark = isDark
            )
            radarOverlayImage = bmp?.takeIf { !it.isRecycled }?.asImageBitmap()

            if (isPlaying && radarFrames.size > 1) {
                val nextIdx = (activeFrameIndex + 1) % radarFrames.size
                val nextFrame = radarFrames.getOrNull(nextIdx)
                if (nextFrame != null) {
                    RadarOverlayBitmapRenderer.renderOverlayForBounds(
                        context = context,
                        south = south,
                        north = north,
                        west = west,
                        east = east,
                        targetWidthPx = containerWidthPx,
                        targetHeightPx = containerHeightPx,
                        frame = nextFrame,
                        host = host,
                        dataSource = dataSource,
                        colorScheme = colorScheme,
                        isDark = isDark
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
        }
    }

    // 2. ミニ再生ボタン連動のアニメーションループ（MapView 非起動のまま滑らかに再生）
    LaunchedEffect(isPlaying, radarFrames.size) {
        if (!isPlaying || radarFrames.size <= 1) return@LaunchedEffect
        var localIndex = currentFrameIndexState.value
        while (isActive) {
            delay(650L)
            val frames = radarFramesState.value
            if (frames.isNotEmpty()) {
                val ext = currentFrameIndexState.value
                val base = when {
                    ext != localIndex && ext in frames.indices -> ext
                    localIndex in frames.indices -> localIndex
                    else -> frames.lastIndex
                }
                val nextIdx = (base + 1) % frames.size
                localIndex = nextIdx
                currentOnFrameChanged(nextIdx, frames[nextIdx].time)
            }
        }
    }

    Box(modifier = modifier) {
        // 1. キャッシュ済み Google Maps ベース地図
        if (snapshot != null && !snapshot.bitmap.isRecycled) {
            val baseImg = remember(snapshot.bitmap) { snapshot.bitmap.asImageBitmap() }
            Image(
                bitmap = baseImg,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. リアルタイム雨雲レーダーオーバーレイ（JMA / NEXRAD / RainViewer）
        radarOverlayImage?.let { overlay ->
            Image(
                bitmap = overlay,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. 現在地ピン（スナップショット表示中または Lite Mode 上に統一表示）
        if (snapshot != null || fallbackBounds != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = pinPrimary.copy(alpha = 0.28f),
                    radius = 14.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = Color.White,
                    radius = 6.5.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = pinPrimary,
                    radius = 4.5.dp.toPx(),
                    center = center
                )
            }
        }

        // 4. デバッグ用ズームバッジ
        if (showZoomBadge && snapshot != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xCC0F172A),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Text(
                    text = "Z ${snapshot.zoom.toInt()} (GMap Cache)",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

/**
 * 初回ベース地図キャプチャ専用の超軽量 Google Maps Lite Mode コンポーザブル。
 *
 * - GoogleMapOptions().liteMode(true) により SurfaceView / OpenGL / Vulkan / GLThread を一切生成しない。
 * - アプリのライト／ダーク JSON スタイルを適用した本物の Google Map を描画し、
 *   onMapLoaded 完了直後に snapshot() と visibleRegion.latLngBounds を取得して親へ返す。
 * - 親はスナップショットをキャッシュ保存した瞬間に本 View をアンマウントするため、
 *   ホーム画面に MapView が常駐せずメモリ・GPU 負荷もゼロになる。
 */
@Composable
internal fun LiteGoogleMapCaptureView(
    latitude: Double,
    longitude: Double,
    zoom: Float = 10f,
    isDark: Boolean,
    containerWidthPx: Int,
    containerHeightPx: Int,
    onSnapshotCaptured: (CachedGoogleMapSnapshot) -> Unit,
    onBoundsMeasured: (DoubleArray) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val baseConfig = androidx.compose.ui.platform.LocalConfiguration.current
    val latestBaseConfig by rememberUpdatedState(baseConfig)
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentLanguage = LocalAppLanguage.current
    val density = context.resources.displayMetrics.density

    val currentOnSnapshotCaptured by rememberUpdatedState(onSnapshotCaptured)
    val currentOnBoundsMeasured by rememberUpdatedState(onBoundsMeasured)
    val currentLat by rememberUpdatedState(latitude)
    val currentLon by rememberUpdatedState(longitude)
    val currentZoom by rememberUpdatedState(zoom)
    val currentIsDark by rememberUpdatedState(isDark)
    val currentW by rememberUpdatedState(containerWidthPx)
    val currentH by rememberUpdatedState(containerHeightPx)

    val mapContext = remember(context, currentLanguage) {
        val targetLocale = currentLanguage.locale
        val config = android.content.res.Configuration(latestBaseConfig)
        config.setLocale(targetLocale)
        config.setLayoutDirection(targetLocale)
        val localized = context.createConfigurationContext(config)
        MapsWarmupManager.ensureInitializedSync(localized.applicationContext)
        localized
    }

    val mapView = remember(mapContext) {
        val options = GoogleMapOptions()
            .liteMode(true)
            .mapType(GoogleMap.MAP_TYPE_NORMAL)
            .compassEnabled(false)
            .mapToolbarEnabled(false)
            .zoomControlsEnabled(false)
            .rotateGesturesEnabled(false)
            .scrollGesturesEnabled(false)
            .tiltGesturesEnabled(false)
            .zoomGesturesEnabled(false)
        MapView(mapContext, options).apply {
            onCreate(Bundle())
        }
    }

    val isDestroyed = remember(mapView) { java.util.concurrent.atomic.AtomicBoolean(false) }

    DisposableEffect(lifecycleOwner, mapView) {
        var isStarted = false
        var isResumed = false
        fun destroySafely() {
            if (!isDestroyed.compareAndSet(false, true)) return
            try {
                if (isResumed) {
                    mapView.onPause()
                    isResumed = false
                }
                if (isStarted) {
                    mapView.onStop()
                    isStarted = false
                }
                mapView.onDestroy()
            } catch (_: Exception) {
            }
        }

        val state = lifecycleOwner.lifecycle.currentState
        if (state.isAtLeast(Lifecycle.State.STARTED)) {
            mapView.onStart()
            isStarted = true
        }
        if (state.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
            isResumed = true
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!isDestroyed.get() && !isStarted) {
                    mapView.onStart()
                    isStarted = true
                }
                Lifecycle.Event.ON_RESUME -> if (!isDestroyed.get() && !isResumed) {
                    mapView.onResume()
                    isResumed = true
                }
                Lifecycle.Event.ON_PAUSE -> if (!isDestroyed.get() && isResumed) {
                    mapView.onPause()
                    isResumed = false
                }
                Lifecycle.Event.ON_STOP -> if (!isDestroyed.get() && isStarted) {
                    mapView.onStop()
                    isStarted = false
                }
                Lifecycle.Event.ON_DESTROY -> destroySafely()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            destroySafely()
        }
    }

    LaunchedEffect(mapView, latitude, longitude, zoom, isDark) {
        mapView.getMapAsync { map ->
            if (isDestroyed.get()) return@getMapAsync
            try {
                map.mapType = GoogleMap.MAP_TYPE_NORMAL
                map.setMapStyle(MapStyleOptions(getRadarGoogleMapStyleJson(currentIsDark)))
            } catch (_: Exception) {
            }
            map.uiSettings.apply {
                isMapToolbarEnabled = false
                isCompassEnabled = false
                isZoomControlsEnabled = false
                isMyLocationButtonEnabled = false
            }
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(currentLat, currentLon), currentZoom))

            map.setOnMapLoadedCallback {
                if (isDestroyed.get()) return@setOnMapLoadedCallback
                val measured = try {
                    val b = map.projection.visibleRegion.latLngBounds
                    if (b.northeast.latitude > b.southwest.latitude + 0.001) {
                        doubleArrayOf(
                            b.southwest.latitude,
                            b.northeast.latitude,
                            b.southwest.longitude,
                            b.northeast.longitude
                        )
                    } else null
                } catch (_: Exception) {
                    null
                } ?: RadarPreviewMath.estimateBoundsFromCamera(
                    latitude = currentLat,
                    longitude = currentLon,
                    zoom = currentZoom,
                    widthPx = currentW,
                    heightPx = currentH,
                    density = density
                )
                currentOnBoundsMeasured(measured)

                try {
                    map.snapshot { bmp ->
                        if (bmp != null && !bmp.isRecycled && !isDestroyed.get() && bmp.width > 0 && bmp.height > 0) {
                            currentOnSnapshotCaptured(
                                CachedGoogleMapSnapshot(
                                    bitmap = bmp,
                                    south = measured[0],
                                    north = measured[1],
                                    west = measured[2],
                                    east = measured[3],
                                    zoom = currentZoom
                                )
                            )
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    key(mapView) {
        AndroidView(
            factory = { mapView },
            modifier = modifier
        )
    }
}
