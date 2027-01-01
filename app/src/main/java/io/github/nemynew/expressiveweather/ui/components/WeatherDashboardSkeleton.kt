package io.github.nemynew.expressiveweather.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * 高級感のあるシマー（光彩移動）アニメーションブラシを生成
 */
@Composable
fun rememberShimmerBrush(
    isDark: Boolean = isSystemInDarkTheme()
): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer_transition")
    val translateAnim by transition.animateFloat(
        initialValue = -600f,
        targetValue = 1800f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )

    val baseAlpha = if (isDark) 0.12f else 0.22f
    val highlightAlpha = if (isDark) 0.30f else 0.48f
    val color = Color.White

    return Brush.linearGradient(
        colors = listOf(
            color.copy(alpha = baseAlpha),
            color.copy(alpha = highlightAlpha),
            color.copy(alpha = baseAlpha)
        ),
        start = Offset(translateAnim, translateAnim),
        end = Offset(translateAnim + 400f, translateAnim + 400f)
    )
}

fun Modifier.shimmerElement(
    shimmerBrush: Brush,
    shape: Shape = RoundedCornerShape(12.dp)
): Modifier = this
    .clip(shape)
    .background(shimmerBrush)

/**
 * 実画面の配置・カード形状・余白・ユーザーカスタム順序と 1:1 で一致する
 * 天気ダッシュボード読み込みスケルトン（スマホ縦・折りたたみ・大画面タブレット全対応）。
 */
@Composable
fun WeatherDashboardSkeleton(
    modifier: Modifier = Modifier,
    isDark: Boolean = isSystemInDarkTheme(),
    isTabletLayout: Boolean = false,
    isWideLandscapeTablet: Boolean = false,
    isFrostedGlassEnabled: Boolean = true,
    hazeState: HazeState? = null,
    isHomeHourlyVisible: Boolean = true,
    isHomeWeeklyVisible: Boolean = true,
    isHomeRadarVisible: Boolean = true,
    phoneBentoOrder: List<BentoCardType> = BentoCardType.DEFAULT_ORDER,
    tabletVisibleTiles: List<DashboardTileType> = DashboardTileType.DEFAULT_ORDER,
    tabletTileSpanYOverrides: Map<DashboardTileType, Int> = emptyMap()
) {
    val shimmerBrush = rememberShimmerBrush(isDark = isDark)
    val cardColor = getFrostedCardColor(
        isFrosted = isFrostedGlassEnabled,
        isDark = isDark,
        colorScheme = MaterialTheme.colorScheme
    )
    val cardBorder = getFrostedCardBorder(
        isFrosted = isFrostedGlassEnabled,
        isDark = isDark
    )

    if (isTabletLayout) {
        TabletWeatherDashboardSkeleton(
            shimmerBrush = shimmerBrush,
            cardColor = cardColor,
            cardBorder = cardBorder,
            isDark = isDark,
            isWideLandscapeTablet = isWideLandscapeTablet,
            isFrostedGlassEnabled = isFrostedGlassEnabled,
            hazeState = hazeState,
            isHomeHourlyVisible = isHomeHourlyVisible,
            visibleTiles = tabletVisibleTiles,
            tileSpanYOverrides = tabletTileSpanYOverrides,
            modifier = modifier
        )
    } else {
        PhoneWeatherDashboardSkeleton(
            shimmerBrush = shimmerBrush,
            cardColor = cardColor,
            cardBorder = cardBorder,
            isDark = isDark,
            isFrostedGlassEnabled = isFrostedGlassEnabled,
            hazeState = hazeState,
            isHomeHourlyVisible = isHomeHourlyVisible,
            isHomeWeeklyVisible = isHomeWeeklyVisible,
            isHomeRadarVisible = isHomeRadarVisible,
            bentoOrder = phoneBentoOrder,
            modifier = modifier
        )
    }
}

@Composable
private fun TabletWeatherDashboardSkeleton(
    shimmerBrush: Brush,
    cardColor: Color,
    cardBorder: androidx.compose.foundation.BorderStroke?,
    isDark: Boolean,
    isWideLandscapeTablet: Boolean,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    isHomeHourlyVisible: Boolean,
    visibleTiles: List<DashboardTileType>,
    tileSpanYOverrides: Map<DashboardTileType, Int>,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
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
            // 1. TabletWeatherHeader と同じ 3 ブロック横並びヘッダー
            TabletHeaderSkeleton(shimmerBrush = shimmerBrush)

            // 2. 時間別の天気（最上部に全幅横長表示）
            if (isHomeHourlyVisible) {
                HourlyForecastSkeletonCard(
                    shimmerBrush = shimmerBrush,
                    cardColor = cardColor,
                    cardBorder = cardBorder,
                    isDark = isDark,
                    isFrostedGlassEnabled = isFrostedGlassEnabled,
                    hazeState = hazeState
                )
            }

            // 3. TabletDashboardGrid と完全同一の 4 カラム Dense Packing グリッド
            if (visibleTiles.isNotEmpty()) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val totalWidth = maxWidth
                    val columns = DashboardGridLayoutEngine.resolveColumns(totalWidth.value)
                    val spacing = if (totalWidth < 680.dp) 12.dp else 16.dp
                    val cellWidth = (totalWidth - spacing * (columns - 1)) / columns
                    val rowHeight = cellWidth.coerceAtLeast(184.dp)

                    val specs = visibleTiles.map { tile ->
                        val spanY = if (tile.supportsTallResize) {
                            tileSpanYOverrides[tile] ?: tile.defaultSpanY
                        } else {
                            tile.defaultSpanY
                        }
                        DashboardGridSpec(
                            type = tile,
                            spanX = tile.defaultSpanX,
                            spanY = spanY
                        )
                    }
                    val layoutResult = DashboardGridLayoutEngine.layout(specs, columns)
                    val totalRows = layoutResult.totalRows
                    val totalHeight = if (totalRows > 0) {
                        rowHeight * totalRows + spacing * (totalRows - 1)
                    } else {
                        0.dp
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalHeight)
                    ) {
                        layoutResult.placements.forEach { placement ->
                            val offsetX = (cellWidth + spacing) * placement.col
                            val offsetY = (rowHeight + spacing) * placement.row
                            val slotW = cellWidth * placement.spanX + spacing * (placement.spanX - 1)
                            val slotH = rowHeight * placement.spanY + spacing * (placement.spanY - 1)

                            Box(
                                modifier = Modifier
                                    .offset(x = offsetX, y = offsetY)
                                    .size(slotW, slotH),
                                contentAlignment = Alignment.Center
                            ) {
                                val bento = placement.type.bentoCardType
                                when {
                                    bento != null -> {
                                        val squareSize = minOf(slotW, slotH)
                                        BentoTileSkeleton(
                                            type = bento,
                                            shimmerBrush = shimmerBrush,
                                            cardColor = cardColor,
                                            cardBorder = cardBorder,
                                            isFrostedGlassEnabled = isFrostedGlassEnabled,
                                            hazeState = hazeState,
                                            modifier = Modifier.size(squareSize)
                                        )
                                    }
                                    placement.type == DashboardTileType.WEEKLY_FORECAST -> {
                                        WeeklyForecastSkeletonCard(
                                            shimmerBrush = shimmerBrush,
                                            cardColor = cardColor,
                                            cardBorder = cardBorder,
                                            isFrostedGlassEnabled = isFrostedGlassEnabled,
                                            hazeState = hazeState,
                                            isTileMode = true,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    placement.type == DashboardTileType.RADAR -> {
                                        RadarSkeletonCard(
                                            shimmerBrush = shimmerBrush,
                                            cardColor = cardColor,
                                            cardBorder = cardBorder,
                                            isDark = isDark,
                                            isFrostedGlassEnabled = isFrostedGlassEnabled,
                                            hazeState = hazeState,
                                            isTileMode = true,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneWeatherDashboardSkeleton(
    shimmerBrush: Brush,
    cardColor: Color,
    cardBorder: androidx.compose.foundation.BorderStroke?,
    isDark: Boolean,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    isHomeHourlyVisible: Boolean,
    isHomeWeeklyVisible: Boolean,
    isHomeRadarVisible: Boolean,
    bentoOrder: List<BentoCardType>,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp)
            .padding(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. MorphingWeatherHeader 展開時（約 314dp）と一致する Hero スケルトン
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(304.dp)
                .padding(top = 18.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(width = 148.dp, height = 30.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(15.dp))
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .size(width = 108.dp, height = 20.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .size(width = 152.dp, height = 104.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(26.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 18.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(9.dp))
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(width = 128.dp, height = 18.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(9.dp))
            )
        }

        // 2. 時間別の天気（角丸 28dp + 56dp カプセル列）
        if (isHomeHourlyVisible) {
            HourlyForecastSkeletonCard(
                shimmerBrush = shimmerBrush,
                cardColor = cardColor,
                cardBorder = cardBorder,
                isDark = isDark,
                isFrostedGlassEnabled = isFrostedGlassEnabled,
                hazeState = hazeState
            )
        }

        // 3. 週間予報（実画面と同じ 7 カラム横並びグラフカード）
        if (isHomeWeeklyVisible) {
            WeeklyForecastSkeletonCard(
                shimmerBrush = shimmerBrush,
                cardColor = cardColor,
                cardBorder = cardBorder,
                isFrostedGlassEnabled = isFrostedGlassEnabled,
                hazeState = hazeState,
                isTileMode = false
            )
        }

        // 4. 雨雲レーダーカード（実画面と同じ 190dp 地図プレビュー付き）
        if (isHomeRadarVisible) {
            RadarSkeletonCard(
                shimmerBrush = shimmerBrush,
                cardColor = cardColor,
                cardBorder = cardBorder,
                isDark = isDark,
                isFrostedGlassEnabled = isFrostedGlassEnabled,
                hazeState = hazeState,
                isTileMode = false
            )
        }

        // 5. WeatherBentoGrid と同じ 2 列 1:1 正方形グリッド（円形・角丸 44dp を種別ごとに完全再現）
        if (bentoOrder.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                bentoOrder.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { cardType ->
                            BentoTileSkeleton(
                                type = cardType,
                                shimmerBrush = shimmerBrush,
                                cardColor = cardColor,
                                cardBorder = cardBorder,
                                isFrostedGlassEnabled = isFrostedGlassEnabled,
                                hazeState = hazeState,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabletHeaderSkeleton(shimmerBrush: Brush) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 左ブロック: 都市名 + 天気名
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 156.dp, height = 34.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(14.dp))
            )
            Box(
                modifier = Modifier
                    .size(width = 104.dp, height = 20.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(10.dp))
            )
        }

        // 右クラスター: [体感気温 + 最高/最低（右揃え）] + [巨大気温 + 天気アイコン]
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 92.dp, height = 18.dp)
                        .shimmerElement(shimmerBrush, shape = RoundedCornerShape(9.dp))
                )
                Box(
                    modifier = Modifier
                        .size(width = 80.dp, height = 18.dp)
                        .shimmerElement(shimmerBrush, shape = RoundedCornerShape(9.dp))
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 96.dp, height = 68.dp)
                        .shimmerElement(shimmerBrush, shape = RoundedCornerShape(20.dp))
                )
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .shimmerElement(shimmerBrush, shape = CircleShape)
                )
            }
        }
    }
}

@Composable
private fun HourlyForecastSkeletonCard(
    shimmerBrush: Brush,
    cardColor: Color,
    cardBorder: androidx.compose.foundation.BorderStroke?,
    isDark: Boolean,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(28.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .frostedGlassEffect(hazeState, isFrostedGlassEnabled, shape = shape)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val pillWidth = 56.dp
            val gap = 8.dp
            val count = ((maxWidth.value + gap.value) / (pillWidth.value + gap.value))
                .toInt()
                .coerceIn(5, 15)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(count) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .width(pillWidth)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White.copy(alpha = if (isDark) 0.06f else 0.16f))
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 28.dp, height = 11.dp)
                                .shimmerElement(shimmerBrush, shape = RoundedCornerShape(5.dp))
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .shimmerElement(shimmerBrush, shape = CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 13.dp)
                                .shimmerElement(shimmerBrush, shape = RoundedCornerShape(6.dp))
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 26.dp, height = 10.dp)
                                .shimmerElement(shimmerBrush, shape = RoundedCornerShape(5.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyForecastSkeletonCard(
    shimmerBrush: Brush,
    cardColor: Color,
    cardBorder: androidx.compose.foundation.BorderStroke?,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    isTileMode: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(32.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .frostedGlassEffect(hazeState, isFrostedGlassEnabled, shape = shape)
    ) {
        Column(
            modifier = Modifier
                .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(horizontal = if (isTileMode) 14.dp else 16.dp, vertical = if (isTileMode) 12.dp else 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 7 カラム横並び（曜日 + 日付 + アイコン + 最高気温）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                repeat(7) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 12.dp)
                                .shimmerElement(shimmerBrush, shape = RoundedCornerShape(6.dp))
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 22.dp, height = 9.dp)
                                .shimmerElement(shimmerBrush, shape = RoundedCornerShape(4.dp))
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .shimmerElement(shimmerBrush, shape = CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 22.dp, height = 12.dp)
                                .shimmerElement(shimmerBrush, shape = RoundedCornerShape(6.dp))
                        )
                    }
                }
            }

            // 中央の最高・最低折れ線グラフ帯
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = if (isTileMode) 6.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .shimmerElement(shimmerBrush, shape = CircleShape)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .shimmerElement(shimmerBrush, shape = CircleShape)
                )
            }

            // 下部（最低気温 + 降水確率）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                repeat(7) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 20.dp, height = 11.dp)
                                .shimmerElement(shimmerBrush, shape = RoundedCornerShape(5.dp))
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 10.dp)
                                .shimmerElement(shimmerBrush, shape = RoundedCornerShape(5.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RadarSkeletonCard(
    shimmerBrush: Brush,
    cardColor: Color,
    cardBorder: androidx.compose.foundation.BorderStroke?,
    isDark: Boolean,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    isTileMode: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(if (isTileMode) 32.dp else 28.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .frostedGlassEffect(hazeState, isFrostedGlassEnabled, shape = shape)
    ) {
        Column(
            modifier = Modifier
                .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .padding(if (isTileMode) 16.dp else 18.dp)
        ) {
            // 1. ヘッダー: タイトル + サブタイトル + 時刻ピル
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(width = 92.dp, height = 16.dp)
                            .shimmerElement(shimmerBrush, shape = RoundedCornerShape(8.dp))
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 144.dp, height = 11.dp)
                            .shimmerElement(shimmerBrush, shape = RoundedCornerShape(5.dp))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 76.dp, height = 24.dp)
                        .shimmerElement(shimmerBrush, shape = CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(if (isTileMode) 10.dp else 14.dp))

            // 2. 地図プレビュー領域
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isTileMode) Modifier.weight(1f) else Modifier.height(190.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.White.copy(alpha = if (isDark) 0.06f else 0.22f))
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(20.dp))
            )

            Spacer(modifier = Modifier.height(if (isTileMode) 8.dp else 10.dp))

            // 3. フッター: 再生ボタン + タイムラインドット
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .shimmerElement(shimmerBrush, shape = CircleShape)
                )
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(8.dp)
                        .shimmerElement(shimmerBrush, shape = CircleShape)
                )
            }
        }
    }
}

@Composable
private fun BentoTileSkeleton(
    type: BentoCardType,
    shimmerBrush: Brush,
    cardColor: Color,
    cardBorder: androidx.compose.foundation.BorderStroke?,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    val tileShape = when (type) {
        BentoCardType.UV,
        BentoCardType.AQI,
        BentoCardType.SUN_CYCLE,
        BentoCardType.MOON_PHASE -> RoundedCornerShape(44.dp)
        else -> CircleShape
    }
    Card(
        shape = tileShape,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .frostedGlassEffect(hazeState, isFrostedGlassEnabled, shape = tileShape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            // 上部中央タイトルバー（BentoTileHeader に準拠）
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(width = 62.dp, height = 14.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(7.dp))
            )

            // 中央メインメトリクス／グラフィック領域
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = 76.dp, height = 44.dp)
                    .shimmerElement(shimmerBrush, shape = RoundedCornerShape(18.dp))
            )

            // 下部キャプション／ステータスバッジ
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(width = 68.dp, height = 18.dp)
                    .shimmerElement(shimmerBrush, shape = CircleShape)
            )
        }
    }
}
