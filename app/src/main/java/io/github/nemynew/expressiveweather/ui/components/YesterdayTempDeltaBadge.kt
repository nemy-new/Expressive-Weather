package io.github.nemynew.expressiveweather.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.TemperatureComparison
import io.github.nemynew.expressiveweather.data.TemperatureComparisonLabels
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex
import io.github.nemynew.expressiveweather.theme.LocalDarkTheme

@Composable
private fun detailDeltaColor(delta: Int, isDark: Boolean): Color = when {
    delta > 0 -> if (isDark) Color(0xFFFF8A65) else Color(0xFFC63F17)
    delta < 0 -> if (isDark) Color(0xFF4FC3F7) else Color(0xFF0277BD)
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * 日別詳細画面 (TodayDetailScreen) 用の前日比メトリクスカード (#39)。
 * 今日は「同時刻・最高・最低」、明日以降は「最高・最低」の前日差と基準気温を一覧表示する。
 */
@Composable
fun PreviousDayComparisonStrip(
    comparison: TemperatureComparison,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val headerLabel = if (comparison.isComparedToYesterday) {
        TemperatureComparisonLabels.vsYesterday(language)
    } else {
        TemperatureComparisonLabels.vsPreviousDay(language)
    }
    val baselinePrefix = TemperatureComparisonLabels.baselineDayShort(
        isYesterday = comparison.isComparedToYesterday,
        language = language
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = headerLabel,
                    fontFamily = GoogleSansFlex,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (comparison.sameHourDelta != null && comparison.baselineSameHour != null) {
                    ComparisonMetricCell(
                        title = TemperatureComparisonLabels.sameHour(language),
                        delta = comparison.sameHourDelta,
                        deltaFormatted = comparison.sameHourDeltaFormatted ?: "±0°",
                        baselineText = "$baselinePrefix ${comparison.baselineSameHour}°",
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                }
                ComparisonMetricCell(
                    title = TemperatureComparisonLabels.highShort(language),
                    delta = comparison.maxDelta,
                    deltaFormatted = comparison.maxDeltaFormatted,
                    baselineText = "$baselinePrefix ${comparison.baselineMax}°",
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
                ComparisonMetricCell(
                    title = TemperatureComparisonLabels.lowShort(language),
                    delta = comparison.minDelta,
                    deltaFormatted = comparison.minDeltaFormatted,
                    baselineText = "$baselinePrefix ${comparison.baselineMin}°",
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ComparisonMetricCell(
    title: String,
    delta: Int,
    deltaFormatted: String,
    baselineText: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val deltaColor = detailDeltaColor(delta, isDark)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surface.copy(alpha = if (isDark) 0.42f else 0.72f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontFamily = GoogleSansFlex,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = deltaFormatted,
                fontFamily = GoogleSansFlex,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = deltaColor,
                maxLines = 1
            )
            Text(
                text = baselineText,
                fontFamily = GoogleSansFlex,
                fontSize = 11.sp,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
