package io.github.nemynew.expressiveweather.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

/**
 * タイル・カード・フローティングボタンのフロスト不透明度 (0.40f 〜 0.95f)
 */
val LocalFrostedGlassOpacity = compositionLocalOf {
    io.github.nemynew.expressiveweather.data.WeatherRepository.DEFAULT_FROSTED_GLASS_OPACITY
}

/**
 * DayDream ピュアブラック (OLED省電力) モード用：
 * すべてのタイル・カードを真っ黒背景 (`Color.Black`) + 白い枠線で統一描画する。
 */
val LocalPureBlackCardStyle = compositionLocalOf { false }

/**
 * フロストすりガラスの透過配色を取得。
 * テーマカラー（primary / surfaceTint）を美しくブレンドし、
 * フロストぼかしが有効な状態でも選択中のテーマカラーが鮮やかに反映されるようにする。
 */
@Composable
fun getFrostedCardColor(
    isFrosted: Boolean,
    isDark: Boolean,
    colorScheme: ColorScheme,
    frostedAlpha: Float? = null
): Color {
    if (LocalPureBlackCardStyle.current) return Color.Black
    val themeColor = colorScheme.primary
    val surfaceColor = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainer
    return if (isFrosted) {
        val baseOpacity = LocalFrostedGlassOpacity.current.coerceIn(0.40f, 0.95f)
        val resolvedAlpha = (frostedAlpha ?: if (isDark) (baseOpacity - 0.04f) else baseOpacity).coerceIn(0.36f, 0.96f)
        // テーマカラーをブレンドした上質なすりガラス半透明（視認性と透過感のバランスを維持）
        val tintFactor = if (isDark) 0.14f else 0.10f
        val r = surfaceColor.red * (1f - tintFactor) + themeColor.red * tintFactor
        val g = surfaceColor.green * (1f - tintFactor) + themeColor.green * tintFactor
        val b = surfaceColor.blue * (1f - tintFactor) + themeColor.blue * tintFactor
        Color(r, g, b, resolvedAlpha)
    } else {
        val tintFactor = if (isDark) 0.08f else 0.06f
        val r = surfaceColor.red * (1f - tintFactor) + themeColor.red * tintFactor
        val g = surfaceColor.green * (1f - tintFactor) + themeColor.green * tintFactor
        val b = surfaceColor.blue * (1f - tintFactor) + themeColor.blue * tintFactor
        Color(r, g, b, 1.0f)
    }
}

/**
 * フロストすりガラスのボーダー（通常時は枠線なし、DayDream ピュアブラック時は白い枠線を表示）
 */
@Composable
fun getFrostedCardBorder(isFrosted: Boolean, isDark: Boolean): BorderStroke? =
    if (LocalPureBlackCardStyle.current) {
        BorderStroke(1.dp, Color.White.copy(alpha = 0.72f))
    } else {
        null
    }

/**
 * 詳細画面カード用の半透明フロストサーフェス色を取得。
 * テーマカラーをほのかにブレンドしつつ、背後の天候グラデーションや大気パーティクルが
 * 透けて見える透過度（白浮きを抑えた上質なすりガラス質感）を維持する。
 */
@Composable
fun getDetailCardColor(
    isDark: Boolean = io.github.nemynew.expressiveweather.theme.LocalDarkTheme.current,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    alpha: Float? = null
): Color {
    val baseOpacity = LocalFrostedGlassOpacity.current.coerceIn(0.40f, 0.95f)
    val resolvedAlpha = alpha ?: if (isDark) (baseOpacity - 0.02f).coerceIn(0.38f, 0.95f) else (baseOpacity + 0.02f).coerceIn(0.42f, 0.96f)
    return getFrostedCardColor(
        isFrosted = true,
        isDark = isDark,
        colorScheme = colorScheme,
        frostedAlpha = resolvedAlpha
    )
}

/**
 * Hazeによる実時間背景光学ぼかし効果を適用する Modifier
 * ウルトラシン材質をベースに光学ぼかしとほのかなテーマカラーティントを重ね、
 * 背後の空・雲・パーティクルが透明感を持って透けるすりガラス表現を実現する。
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.frostedGlassEffect(
    hazeState: HazeState?,
    isFrosted: Boolean,
    tintColor: Color = MaterialTheme.colorScheme.primary,
    blurRadius: Dp = 18.dp,
    shape: Shape? = null
): Modifier {
    if (!isFrosted || hazeState == null || LocalPureBlackCardStyle.current) return this
    val isDark = io.github.nemynew.expressiveweather.theme.LocalDarkTheme.current
    val base = if (shape != null) this.clip(shape) else this
    return base.then(
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeMaterials.ultraThin().copy(
                blurRadius = blurRadius,
                tints = listOf(
                    HazeTint(
                        color = tintColor.copy(alpha = if (isDark) 0.12f else 0.06f)
                    )
                )
            )
        )
    )
}

/**
 * 水平スクロールコンテナの左右見切れ部分を滑らかにフェードアウトする Modifier
 */
fun Modifier.horizontalScrollFade(
    scrollState: ScrollState,
    fadeWidth: Dp = 20.dp
): Modifier = this.then(
    Modifier
        .graphicsLayer {
            val needsFade = scrollState.maxValue > 0 && (scrollState.value > 0 || scrollState.value < scrollState.maxValue)
            compositingStrategy = if (needsFade) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            if (scrollState.maxValue <= 0) return@drawWithContent
            val fadeWidthPx = fadeWidth.toPx()
            val width = size.width
            if (width <= 0f) return@drawWithContent

            val leftAlpha = if (scrollState.value > 0) 0f else 1f
            val rightAlpha = if (scrollState.value < scrollState.maxValue) 0f else 1f

            if (leftAlpha == 0f || rightAlpha == 0f) {
                val leftFadeFraction = (fadeWidthPx / width).coerceIn(0f, 0.45f)
                val rightFadeFraction = (1f - fadeWidthPx / width).coerceIn(0.55f, 1f)

                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = leftAlpha),
                        leftFadeFraction to Color.Black,
                        rightFadeFraction to Color.Black,
                        1.0f to Color.Black.copy(alpha = rightAlpha)
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
        }
)

/**
 * LazyRow の左右見切れ部分を滑らかにフェードアウトする Modifier
 */
fun Modifier.lazyRowHorizontalFade(
    listState: LazyListState,
    fadeWidth: Dp = 22.dp
): Modifier = this.then(
    Modifier
        .graphicsLayer {
            val needsFade = listState.canScrollBackward || listState.canScrollForward
            compositingStrategy = if (needsFade) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            val canLeft = listState.canScrollBackward
            val canRight = listState.canScrollForward
            if (!canLeft && !canRight) return@drawWithContent
            val width = size.width
            if (width <= 0f) return@drawWithContent

            val fadeWidthPx = fadeWidth.toPx()
            val leftAlpha = if (canLeft) 0f else 1f
            val rightAlpha = if (canRight) 0f else 1f
            val leftFadeFraction = (fadeWidthPx / width).coerceIn(0f, 0.45f)
            val rightFadeFraction = (1f - fadeWidthPx / width).coerceIn(0.55f, 1f)

            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to Color.Black.copy(alpha = leftAlpha),
                    leftFadeFraction to Color.Black,
                    rightFadeFraction to Color.Black,
                    1.0f to Color.Black.copy(alpha = rightAlpha)
                ),
                blendMode = BlendMode.DstIn
            )
        }
)

/**
 * LazyColumn の上下見切れ部分を滑らかにフェードアウトする Modifier
 */
fun Modifier.lazyColumnVerticalFade(
    listState: LazyListState,
    topFadeHeight: Dp = 28.dp,
    bottomFadeHeight: Dp = 20.dp
): Modifier = this.then(
    Modifier
        .graphicsLayer {
            val needsFade = listState.canScrollBackward || listState.canScrollForward
            compositingStrategy = if (needsFade) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            val canTop = listState.canScrollBackward
            val canBottom = listState.canScrollForward
            if (!canTop && !canBottom) return@drawWithContent
            val height = size.height
            if (height <= 0f) return@drawWithContent

            val topAlpha = if (canTop && topFadeHeight > 0.dp) 0f else 1f
            val bottomAlpha = if (canBottom && bottomFadeHeight > 0.dp) 0f else 1f
            val topFraction = (topFadeHeight.toPx() / height).coerceIn(0f, 0.35f)
            val bottomFraction = (1f - bottomFadeHeight.toPx() / height).coerceIn(0.65f, 1f)

            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = topAlpha),
                    topFraction to Color.Black,
                    bottomFraction to Color.Black,
                    1.0f to Color.Black.copy(alpha = bottomAlpha)
                ),
                blendMode = BlendMode.DstIn
            )
        }
)
