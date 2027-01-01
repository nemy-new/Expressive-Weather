package io.github.nemynew.expressiveweather.ui.radar

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.nemynew.expressiveweather.data.WindFieldBounds
import io.github.nemynew.expressiveweather.data.WindFieldGrid
import io.github.nemynew.expressiveweather.data.WindFieldRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

/**
 * 地図上に風速ヒートマップ + 60fps 流体パーティクル（流線）を描画する透過オーバーレイ。
 * - ヒートマップ Bitmap はグリッド固有の地理範囲（Web Mercator 空間）で1回だけ生成し、
 *   パン・ズーム時は GPU 側で srcRect -> dstRect を 60fps で追従投影するため、
 *   ズームしても色範囲がブレず地図にピタッと張り付いて動く。
 * - タッチイベントを一切消費しないため、下の GoogleMap の操作を一切妨げない。
 */
@Composable
fun WindMapOverlay(
    windField: WindFieldGrid?,
    liveViewportState: State<WindFieldBounds?>,
    fallbackViewport: WindFieldBounds,
    hourIndex: Int,
    isMapMoving: Boolean,
    modifier: Modifier = Modifier
) {
    // 1. グリッド固有の地理空間 Bitmap をバックグラウンドで生成（ズーム・パンでは再生成しない）
    // 気象庁 MSM 5km（505×481）時はネイティブ 5km 解像度で描画し、海岸線・山岳の風速差をくっきり再現
    var gridHeatmapBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(windField, hourIndex) {
        if (windField == null) {
            gridHeatmapBitmap = null
            return@LaunchedEffect
        }
        val targetW = if (windField.isHighResSpatial) windField.cols.coerceIn(192, 720) else 192
        val targetH = if (windField.isHighResSpatial) windField.rows.coerceIn(192, 720) else 192
        val rendered = withContext(Dispatchers.Default) {
            renderGridHeatmapBitmap(
                grid = windField,
                hourIndex = hourIndex,
                widthPx = targetW,
                heightPx = targetH
            )
        }
        gridHeatmapBitmap = rendered
    }

    // 2. カメラ移動中は流線だけ軽くフェードし、ヒートマップは地図に張り付いたまま維持
    val particleGroupAlpha by animateFloatAsState(
        targetValue = if (isMapMoving || windField == null) 0f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "windParticleAlpha"
    )
    val heatmapAlpha by animateFloatAsState(
        targetValue = if (windField == null) 0f else if (isMapMoving) 0.78f else 0.88f,
        animationSpec = tween(durationMillis = 180),
        label = "windHeatmapAlpha"
    )

    // 3. ゼロアロケーションの流体パーティクル状態（500 粒子 + 20点の滑らかな流線軌跡）
    val particleCount = 500
    val particles = remember { WindParticlePool(particleCount) }
    val reusablePath = remember { Path() }
    val scratchX = remember { FloatArray(WindParticlePool.TRAIL_POINTS) }
    val scratchY = remember { FloatArray(WindParticlePool.TRAIL_POINTS) }
    var frameTickNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(windField, hourIndex, isMapMoving) {
        if (windField == null || isMapMoving) return@LaunchedEffect
        val initialVp = liveViewportState.value ?: fallbackViewport
        particles.warmUpIfNeeded(
            grid = windField,
            viewport = initialVp,
            hourIndex = hourIndex
        )
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { nowNanos ->
                val dtSec = if (lastNanos == 0L) {
                    0.016f
                } else {
                    ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                }
                lastNanos = nowNanos
                val vp = liveViewportState.value ?: fallbackViewport
                particles.step(
                    grid = windField,
                    viewport = vp,
                    hourIndex = hourIndex,
                    dtSec = dtSec
                )
                frameTickNanos = nowNanos
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        particles.aspectRatio = (w / h).coerceIn(0.35f, 3.0f)

        val viewport = liveViewportState.value ?: fallbackViewport
        val grid = windField
        val bmp = gridHeatmapBitmap

        // Layer 1: 地理座標固定の風速カラーヒートマップ（パン・ズームに 60fps 完全追従）
        if (grid != null && bmp != null && heatmapAlpha > 0.01f) {
            val bw = bmp.width
            val bh = bmp.height
            val gNorth = latToMercatorY(grid.bounds.north)
            val gSouth = latToMercatorY(grid.bounds.south)
            val gMercSpan = (gNorth - gSouth).coerceAtLeast(1e-6)

            val vNorth = latToMercatorY(viewport.north)
            val vSouth = latToMercatorY(viewport.south)
            val vMercSpan = (vNorth - vSouth).coerceAtLeast(1e-6)

            val ovNorth = min(vNorth, gNorth)
            val ovSouth = max(vSouth, gSouth)
            if (ovNorth > ovSouth + 1e-6) {
                val dstTop = ((vNorth - ovNorth) / vMercSpan * h).roundToInt()
                val dstBottom = ((vNorth - ovSouth) / vMercSpan * h).roundToInt()
                val srcTop = ((gNorth - ovNorth) / gMercSpan * bh).roundToInt().coerceIn(0, bh - 1)
                val srcBottom = ((gNorth - ovSouth) / gMercSpan * bh).roundToInt().coerceIn(srcTop + 1, bh)

                if (dstBottom > dstTop) {
                    val vSpan = viewport.lonSpan
                    val gSpan = grid.bounds.lonSpan
                    var baseDelta = grid.bounds.west - viewport.west
                    while (baseDelta < -360.0) baseDelta += 360.0
                    while (baseDelta >= 360.0) baseDelta -= 360.0

                    // 日付変更線またぎや広域表示にも対応するため -360 / 0 / +360 の3周期をチェック
                    for (shift in -1..1) {
                        val segStart = baseDelta + shift * 360.0
                        val segEnd = segStart + gSpan
                        val ovStart = max(0.0, segStart)
                        val ovEnd = min(vSpan, segEnd)
                        if (ovEnd > ovStart + 1e-5) {
                            val dstLeft = ((ovStart / vSpan) * w).roundToInt()
                            val dstRight = ((ovEnd / vSpan) * w).roundToInt()
                            val srcLeft = (((ovStart - segStart) / gSpan) * bw).roundToInt().coerceIn(0, bw - 1)
                            val srcRight = (((ovEnd - segStart) / gSpan) * bw).roundToInt().coerceIn(srcLeft + 1, bw)
                            if (dstRight > dstLeft) {
                                drawImage(
                                    image = bmp,
                                    srcOffset = IntOffset(srcLeft, srcTop),
                                    srcSize = IntSize(srcRight - srcLeft, srcBottom - srcTop),
                                    dstOffset = IntOffset(dstLeft, dstTop),
                                    dstSize = IntSize(dstRight - dstLeft, dstBottom - dstTop),
                                    alpha = heatmapAlpha,
                                    filterQuality = FilterQuality.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Layer 2: 流れる風の流線パーティクル（単一連続 Path + グラデーションでセグメント重複の粒々を完全排除）
        @Suppress("UNUSED_EXPRESSION")
        frameTickNanos // Re-read to trigger draw invalidation every frame
        if (particleGroupAlpha > 0.01f) {
            val baseStrokePx = 1.75f * density
            val haloExtraPx = 1.15f * density
            val trailCap = WindParticlePool.TRAIL_POINTS
            val maxJumpSq = (w * 0.16f) * (w * 0.16f)
            for (i in 0 until particles.count) {
                val len = particles.trailLen[i]
                if (len < 2) continue
                val age = particles.age[i]
                val maxAge = particles.maxAge[i]
                if (maxAge <= 0f) continue
                val lifeFrac = (age / maxAge).coerceIn(0f, 1f)
                // sqrt(sin) で出現・消滅だけ滑らかにし、生存中は明るく視認性を保つ
                val lifeFade = sqrt(sin(lifeFrac * PI).toFloat().coerceAtLeast(0f))
                val spd = particles.speed[i]
                // 弱風(0〜3m/s)でもはっきり見える下限輝度・太さを確保しつつ、強風(10m/s〜)をさらに力強く強調
                val speedNorm = (spd / 14f).coerceIn(0f, 1f)
                val speedAlpha = 0.64f + 0.34f * speedNorm
                val headAlpha = (lifeFade * speedAlpha * particleGroupAlpha).coerceIn(0f, 0.98f)
                if (headAlpha < 0.05f) continue

                val strokeW = baseStrokePx * (0.78f + 0.64f * speedNorm)
                val base = i * trailCap
                val head = particles.headIdx[i]
                val segCount = len - 1
                val oldestIdx = (head - segCount + trailCap * 2) % trailCap

                // 画面端ラップ等の大ジャンプ以降にある連続区間（尾→頭）だけを抽出
                var ptCount = 0
                var prevIdx = oldestIdx
                var prevX = particles.trailX[base + prevIdx] * w
                var prevY = particles.trailY[base + prevIdx] * h
                scratchX[0] = prevX
                scratchY[0] = prevY
                ptCount = 1
                for (s in 1..segCount) {
                    val curIdx = (prevIdx + 1) % trailCap
                    val cx = particles.trailX[base + curIdx] * w
                    val cy = particles.trailY[base + curIdx] * h
                    val dx = cx - prevX
                    val dy = cy - prevY
                    if (dx * dx + dy * dy > maxJumpSq) {
                        // ジャンプ発生時はここから新しい連続区間としてリセット
                        scratchX[0] = cx
                        scratchY[0] = cy
                        ptCount = 1
                    } else {
                        scratchX[ptCount] = cx
                        scratchY[ptCount] = cy
                        ptCount++
                    }
                    prevIdx = curIdx
                    prevX = cx
                    prevY = cy
                }
                if (ptCount < 2) continue

                val tailX = scratchX[0]
                val tailY = scratchY[0]
                val headX = scratchX[ptCount - 1]
                val headY = scratchY[ptCount - 1]
                val spanDx = headX - tailX
                val spanDy = headY - tailY
                if (spanDx * spanDx + spanDy * spanDy < 0.25f) continue

                // 2次ベジェ補間で滑らかな単一パスを構築（1回の drawPath で描くため頂点重複の粒が出ない）
                reusablePath.reset()
                reusablePath.moveTo(tailX, tailY)
                if (ptCount == 2) {
                    reusablePath.lineTo(headX, headY)
                } else {
                    for (k in 1 until ptCount - 1) {
                        val midX = (scratchX[k] + scratchX[k + 1]) * 0.5f
                        val midY = (scratchY[k] + scratchY[k + 1]) * 0.5f
                        reusablePath.quadraticTo(scratchX[k], scratchY[k], midX, midY)
                    }
                    reusablePath.lineTo(headX, headY)
                }

                val tailOffset = Offset(tailX, tailY)
                val headOffset = Offset(headX, headY)

                // Pass 1: 地形図上で白流線を浮かせる単一パスのソフト縁取り
                drawPath(
                    path = reusablePath,
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFF071626).copy(alpha = 0f),
                        0.35f to Color(0xFF071626).copy(alpha = headAlpha * 0.14f),
                        1.0f to Color(0xFF071626).copy(alpha = headAlpha * 0.26f),
                        start = tailOffset,
                        end = headOffset
                    ),
                    style = Stroke(
                        width = strokeW + haloExtraPx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Pass 2: 尾（透明）→ 頭（白）へ継ぎ目なく滑らかに立ち上がる単一パスの白流線本体
                drawPath(
                    path = reusablePath,
                    brush = Brush.linearGradient(
                        0.0f to Color.White.copy(alpha = 0f),
                        0.45f to Color.White.copy(alpha = headAlpha * 0.48f),
                        1.0f to Color.White.copy(alpha = headAlpha),
                        start = tailOffset,
                        end = headOffset
                    ),
                    style = Stroke(
                        width = strokeW,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

private class WindParticlePool(val count: Int) {
    companion object {
        const val TRAIL_POINTS = 20
        private const val SAMPLE_INTERVAL_SEC = 0.055f
    }

    @Volatile
    var aspectRatio: Float = 1f

    val trailX = FloatArray(count * TRAIL_POINTS)
    val trailY = FloatArray(count * TRAIL_POINTS)
    val headIdx = IntArray(count)
    val trailLen = IntArray(count)
    val age = FloatArray(count)
    val maxAge = FloatArray(count)
    val speed = FloatArray(count)
    private val sampleAccum = FloatArray(count)
    private val curX = FloatArray(count)
    private val curY = FloatArray(count)
    private val rng = Random(20261127)
    private var warmedUp = false

    init {
        for (i in 0 until count) {
            respawn(i, randomAge = true)
        }
    }

    private fun respawn(i: Int, randomAge: Boolean) {
        val nx = rng.nextFloat()
        val ny = rng.nextFloat()
        curX[i] = nx
        curY[i] = ny
        val base = i * TRAIL_POINTS
        trailX[base] = nx
        trailY[base] = ny
        headIdx[i] = 0
        trailLen[i] = 1
        sampleAccum[i] = 0f
        val life = 2.6f + rng.nextFloat() * 1.8f
        maxAge[i] = life
        age[i] = if (randomAge) rng.nextFloat() * (life * 0.65f) else 0f
        speed[i] = 0f
    }

    fun warmUpIfNeeded(
        grid: WindFieldGrid,
        viewport: WindFieldBounds,
        hourIndex: Int
    ) {
        if (warmedUp) return
        warmedUp = true
        repeat(18) {
            step(grid, viewport, hourIndex, SAMPLE_INTERVAL_SEC)
        }
    }

    fun step(
        grid: WindFieldGrid,
        viewport: WindFieldBounds,
        hourIndex: Int,
        dtSec: Float
    ) {
        val lonSpan = viewport.lonSpan
        val mercNorth = latToMercatorY(viewport.north)
        val mercSouth = latToMercatorY(viewport.south)
        val mercSpan = mercNorth - mercSouth
        // Web Mercator は等角投影のため画面ピクセル比（w/h）のみ補正すれば全方向で正確な角度・等速になる
        val aspect = aspectRatio.coerceIn(0.35f, 3.0f)

        for (i in 0 until count) {
            age[i] += dtSec
            if (age[i] >= maxAge[i] || curX[i] < -0.03f || curX[i] > 1.03f || curY[i] < -0.03f || curY[i] > 1.03f) {
                respawn(i, randomAge = false)
                continue
            }

            val lon = WindFieldBounds.normalizeLongitude(viewport.west + curX[i].toDouble() * lonSpan)
            val lat = mercatorYToLat(mercNorth - curY[i].toDouble() * mercSpan)
            val (u, v, spd) = grid.sampleVector(hourIndex, lat, lon)
            speed[i] = spd

            // 弱風(0.5〜2m/s)でも風向きと穏やかな流れが一目で分かる最低軌跡長を確保しつつ、強風(10〜20m/s)は5〜12倍速く長く流す
            // 0.5 m/s -> 0.011, 1 m/s -> 0.0136, 3 m/s -> 0.0248, 6 m/s -> 0.0435, 10 m/s -> 0.0725, 15 m/s -> 0.115, 20 m/s -> 0.165
            val mag = sqrt(u * u + v * v)
            if (mag > 0.02f) {
                val visualSpeed = (0.0085f + 0.0050f * spd + 0.00014f * spd * spd).coerceAtMost(0.20f)
                val dirX = u / mag
                val dirY = -v / mag // 画面Y軸は下がプラスなので北向きvを反転
                curX[i] += (dirX * visualSpeed * dtSec) / aspect
                curY[i] += dirY * visualSpeed * dtSec
            }

            val base = i * TRAIL_POINTS
            sampleAccum[i] += dtSec
            if (sampleAccum[i] >= SAMPLE_INTERVAL_SEC) {
                sampleAccum[i] = 0f
                val nextHead = (headIdx[i] + 1) % TRAIL_POINTS
                headIdx[i] = nextHead
                trailX[base + nextHead] = curX[i]
                trailY[base + nextHead] = curY[i]
                if (trailLen[i] < TRAIL_POINTS) {
                    trailLen[i] = trailLen[i] + 1
                }
            } else {
                // サンプル間隔の途中でも先端を毎フレーム更新して60fpsの滑らかさを維持
                val head = headIdx[i]
                trailX[base + head] = curX[i]
                trailY[base + head] = curY[i]
            }
        }
    }
}

private fun latToMercatorY(latDeg: Double): Double {
    val clamped = latDeg.coerceIn(-85.0511, 85.0511)
    val rad = Math.toRadians(clamped)
    return ln(tan(PI * 0.25 + rad * 0.5))
}

private fun mercatorYToLat(mercY: Double): Double {
    return Math.toDegrees(atan(sinh(mercY))).coerceIn(-85.0511, 85.0511)
}

/**
 * グリッド固有の地理範囲に対応する滑らかな風速ヒートマップ Bitmap を1回だけ生成する
 * （Web Mercator Y 空間で生成するため、パン・ズーム時に GPU 側でそのまま正確に切り出し拡大できる）
 */
private fun renderGridHeatmapBitmap(
    grid: WindFieldGrid,
    hourIndex: Int,
    widthPx: Int,
    heightPx: Int
): ImageBitmap {
    val pixels = IntArray(widthPx * heightPx)
    val bounds = grid.bounds
    val lonSpan = bounds.lonSpan
    val mercNorth = latToMercatorY(bounds.north)
    val mercSouth = latToMercatorY(bounds.south)
    val mercSpan = mercNorth - mercSouth
    val invW = 1.0 / (widthPx - 1).coerceAtLeast(1)
    val invH = 1.0 / (heightPx - 1).coerceAtLeast(1)

    var p = 0
    for (row in 0 until heightPx) {
        val lat = mercatorYToLat(mercNorth - row * invH * mercSpan)
        for (col in 0 until widthPx) {
            val lon = WindFieldBounds.normalizeLongitude(bounds.west + col * invW * lonSpan)
            val (_, _, speedMs) = grid.sampleVector(hourIndex, lat, lon)
            // 地形図の山脈陰影・海岸線を潰さず透過させつつ、強風帯は力強く発色させる風速連動アルファ
            val speedAlpha = when {
                speedMs <= 3f -> (118f + (speedMs / 3f) * 20f)
                speedMs <= 10f -> (138f + ((speedMs - 3f) / 7f) * 34f)
                else -> (172f + ((speedMs - 10f) / 22f).coerceIn(0f, 1f) * 44f)
            }.roundToInt().coerceIn(112, 216)
            pixels[p++] = WindFieldRepository.windSpeedToArgb(speedMs, alpha = speedAlpha)
        }
    }

    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    bmp.setPixels(pixels, 0, widthPx, 0, 0, widthPx, heightPx)
    return bmp.asImageBitmap()
}
