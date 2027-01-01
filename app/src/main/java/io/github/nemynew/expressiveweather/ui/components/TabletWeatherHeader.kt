package io.github.nemynew.expressiveweather.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppStrings
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.getLocalizedLabel
import io.github.nemynew.expressiveweather.data.localizedName
import io.github.nemynew.expressiveweather.theme.GoogleSansFlexHeroTemp
import io.github.nemynew.expressiveweather.theme.WeatherAtmosphereTheme

/**
 * タブレットおよび大画面デバイス専用の横並びワイド天候ヘッダー
 *
 * レイアウト:
 * 1. 左ブロック: 都市名（太字大） + 天気名称（余白を優先確保しつつ長い地名は省略）
 * 2. 右クラスター: [体感気温 + 最高・最低気温（右揃え）] + [巨大気温数字 (Hero Font) + 天候グラフィックアイコン]
 */
@Composable
fun TabletWeatherHeader(
    weather: WeatherData,
    temperatureUnit: TemperatureUnit,
    atmosphere: WeatherAtmosphereTheme,
    isSaved: Boolean = false,
    isDefault: Boolean = false,
    onToggleSave: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current

    val cityName = weather.city.localizedName(language)
    val conditionName = weather.condition.getLocalizedLabel(language)
    val currentTemp = temperatureUnit.convert(weather.currentTempC)
    val feelsLikeConverted = temperatureUnit.convert(weather.feelsLikeC)
    val maxTempConverted = temperatureUnit.convert(weather.maxTempC)
    val minTempConverted = temperatureUnit.convert(weather.minTempC)

    val shadow = Shadow(
        color = Color.Black.copy(alpha = 0.45f),
        offset = Offset(0f, 2.5f),
        blurRadius = 6f
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isCompactWide = maxWidth < 600.dp
        val horizontalPad = if (isCompactWide) 16.dp else 24.dp
        val sectionGap = if (isCompactWide) 12.dp else 20.dp
        val rightClusterGap = if (isCompactWide) 14.dp else 24.dp
        val tempIconGap = if (isCompactWide) 10.dp else 14.dp
        val heroTempSize = if (isCompactWide) 72.sp else 86.sp
        val heroIconSize = if (isCompactWide) 60.dp else 72.dp
        val feelsLikeFontSize = if (isCompactWide) 15.5.sp else 18.sp
        val highLowFontSize = if (isCompactWide) 15.sp else 17.5.sp

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sectionGap)
        ) {
            // 1. 左側: 都市名 + 天気（weight(1f) で右クラスターと絶対に被らない）
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                val tabletCityFontSize = when {
                    isCompactWide && cityName.length >= 16 -> 22.sp
                    isCompactWide -> 26.sp
                    cityName.length >= 28 -> 20.sp
                    cityName.length >= 22 -> 23.sp
                    cityName.length >= 16 -> 26.sp
                    else -> 32.sp
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = cityName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                        style = TextStyle(
                            fontFamily = MaterialTheme.typography.headlineLarge.fontFamily,
                            fontSize = tabletCityFontSize,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            shadow = shadow
                        )
                    )

                    if (onToggleSave != null && !isDefault) {
                        Surface(
                            shape = CircleShape,
                            color = if (isSaved) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.18f),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleSave)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkAdd,
                                    contentDescription = if (isSaved) strings.removeSaved else strings.addLocation,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = conditionName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                        fontSize = if (isCompactWide) 18.sp else 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f),
                        shadow = shadow
                    )
                )
            }

            // 2. 右側クラスター: 体感気温＋最高・最低気温を巨大気温のすぐ左に右寄せ配置
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(rightClusterGap)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.widthIn(max = if (isCompactWide) 152.dp else 220.dp)
                ) {
                    Text(
                        text = strings.feelsLike(feelsLikeConverted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                            fontSize = feelsLikeFontSize,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.95f),
                            shadow = shadow
                        )
                    )
                    Text(
                        text = "${maxTempConverted}° / ${minTempConverted}°",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            fontFamily = MaterialTheme.typography.titleMedium.fontFamily,
                            fontSize = highLowFontSize,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f),
                            shadow = shadow
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(tempIconGap)
                ) {
                    Text(
                        text = "${currentTemp}°",
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            fontFamily = GoogleSansFlexHeroTemp,
                            fontSize = heroTempSize,
                            color = Color.White,
                            shadow = shadow
                        ),
                        lineHeight = heroTempSize
                    )
                    Icon(
                        painter = painterResource(
                            WeatherIconHelper.getConditionDrawable(weather.condition, weather.resolveLiveIsDay())
                        ),
                        contentDescription = conditionName,
                        tint = WeatherIconHelper.getConditionIconTint(weather.condition),
                        modifier = Modifier.size(heroIconSize)
                    )
                }
            }
        }
    }
}
