package io.github.nemynew.expressiveweather.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nemynew.expressiveweather.R
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.data.getLocalizedTimeLabel
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex
import io.github.nemynew.expressiveweather.theme.ThemeMode
import io.github.nemynew.expressiveweather.theme.ThemePreset
import io.github.nemynew.expressiveweather.theme.currentAccentPalette
import io.github.nemynew.expressiveweather.ui.components.DetailMetricType
import io.github.nemynew.expressiveweather.ui.components.DetailScaffold
import io.github.nemynew.expressiveweather.ui.components.getDetailCardColor

/**
 * 体感温度（Feels Like / Comfort）詳細画面 - Material 3 Expressive 準拠、多言語対応、枠線フリー
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FeelsLikeDetailScreen(
    weather: WeatherData?,
    city: City,
    language: AppLanguage,
    temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    windSpeedUnit: WindSpeedUnit = WindSpeedUnit.FOLLOW_LANGUAGE,
    weatherAdaptiveThemeEnabled: Boolean = true,
    themePreset: ThemePreset = ThemePreset.WEATHER,
    themeMode: ThemeMode = ThemeMode.WEATHER,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = language.strings
    val currentTempC = weather?.currentTempC ?: 20
    val feelsLikeC = weather?.feelsLikeC ?: 20
    val currentTempDisplay = temperatureUnit.convert(currentTempC)
    val feelsLikeDisplay = temperatureUnit.convert(feelsLikeC)
    val unitSymbol = temperatureUnit.symbol
    val humidity = weather?.humidity ?: 50
    val windSpeedKmH = weather?.windSpeedKmH ?: 10.0
    val hourlyForecast = weather?.hourlyForecast ?: emptyList()

    val diffC = feelsLikeC - currentTempC
    val diffDisplay = feelsLikeDisplay - currentTempDisplay
    val diffText = when {
        diffDisplay > 0 -> when (language) {
            AppLanguage.ENGLISH -> "+${diffDisplay}${unitSymbol} warmer than actual"
            AppLanguage.KOREAN -> "실제 기온보다 +${diffDisplay}${unitSymbol} 높음"
            AppLanguage.SIMPLIFIED_CHINESE -> "较实际气温偏高 +${diffDisplay}${unitSymbol}"
            AppLanguage.TRADITIONAL_CHINESE -> "較實際氣溫偏高 +${diffDisplay}${unitSymbol}"
            AppLanguage.SPANISH -> "+${diffDisplay}${unitSymbol} más cálido que la real"
            AppLanguage.FRENCH -> "+${diffDisplay}${unitSymbol} plus chaud que le réel"
            AppLanguage.PORTUGUESE -> "+${diffDisplay}${unitSymbol} mais quente que a real"
            AppLanguage.RUSSIAN -> "+${diffDisplay}${unitSymbol} теплее реальной"
            AppLanguage.JAPANESE -> "実気温より +${diffDisplay}${unitSymbol} 高い"
            AppLanguage.VIETNAMESE -> "Ấm hơn nhiệt độ thực +${diffDisplay}${unitSymbol}"
            AppLanguage.ITALIAN -> "+${diffDisplay}${unitSymbol} più caldo della reale"
        }
        diffDisplay < 0 -> when (language) {
            AppLanguage.ENGLISH -> "${diffDisplay}${unitSymbol} cooler than actual"
            AppLanguage.KOREAN -> "실제 기온보다 ${diffDisplay}${unitSymbol} 낮음"
            AppLanguage.SIMPLIFIED_CHINESE -> "较实际气温偏低 ${diffDisplay}${unitSymbol}"
            AppLanguage.TRADITIONAL_CHINESE -> "較實際氣溫偏低 ${diffDisplay}${unitSymbol}"
            AppLanguage.SPANISH -> "${diffDisplay}${unitSymbol} más fresco que la real"
            AppLanguage.FRENCH -> "${diffDisplay}${unitSymbol} plus frais que le réel"
            AppLanguage.PORTUGUESE -> "${diffDisplay}${unitSymbol} mais frio que a real"
            AppLanguage.RUSSIAN -> "${diffDisplay}${unitSymbol} холоднее реальной"
            AppLanguage.JAPANESE -> "実気温より ${diffDisplay}${unitSymbol} 低い"
            AppLanguage.VIETNAMESE -> "Mát hơn nhiệt độ thực ${diffDisplay}${unitSymbol}"
            AppLanguage.ITALIAN -> "${diffDisplay}${unitSymbol} più fresco della reale"
        }
        else -> when (language) {
            AppLanguage.ENGLISH -> "Similar to actual temperature"
            AppLanguage.KOREAN -> "실제 기온과 거의 같음"
            AppLanguage.SIMPLIFIED_CHINESE -> "与实际气温基本一致"
            AppLanguage.TRADITIONAL_CHINESE -> "與實際氣溫基本一致"
            AppLanguage.SPANISH -> "Similar a la temperatura real"
            AppLanguage.FRENCH -> "Proche de la température réelle"
            AppLanguage.PORTUGUESE -> "Semelhante à temperatura real"
            AppLanguage.RUSSIAN -> "Близко к реальной температуре"
            AppLanguage.JAPANESE -> "実気温とほぼ同じ"
            AppLanguage.VIETNAMESE -> "Tương đương nhiệt độ thực"
            AppLanguage.ITALIAN -> "Simile alla temperatura reale"
        }
    }

    val (factorDesc, outfitAdvice) = getFeelsLikeAnalysis(feelsLikeC, diffC, humidity, windSpeedKmH, language)

    DetailScaffold(
        title = strings.feelsLikeCard,
        city = city,
        weather = weather,
        language = language,
        metricType = DetailMetricType.FEELS_LIKE,
        weatherAdaptiveThemeEnabled = weatherAdaptiveThemeEnabled,
        themePreset = themePreset,
        themeMode = themeMode,
        onBack = onBack,
        modifier = modifier
    ) {
        val colorScheme = MaterialTheme.colorScheme
        val accentPalette = currentAccentPalette()
        val isColorful = accentPalette.mode.isColorful
        val cloverShape = MaterialShapes.Cookie4Sided.toShape()
        val cloverColor = if (isColorful) accentPalette.feelsLike.accent else colorScheme.tertiary
        val tempIconColor = if (isColorful) accentPalette.feelsLike.accent else colorScheme.onSurface

        val (comfortPillBg, comfortPillText) = remember(feelsLikeC, isColorful, colorScheme, accentPalette) {
            if (isColorful) {
                val role = accentPalette.temperature(feelsLikeC.toDouble())
                role.accent to role.onAccent
            } else {
                when {
                    feelsLikeC >= 35 -> colorScheme.error to colorScheme.onError
                    feelsLikeC >= 28 -> colorScheme.errorContainer to colorScheme.onErrorContainer
                    feelsLikeC >= 23 -> colorScheme.secondaryContainer to colorScheme.onSecondaryContainer
                    feelsLikeC in 16..22 -> colorScheme.tertiary to colorScheme.onTertiary
                    feelsLikeC in 10..15 -> colorScheme.tertiaryContainer to colorScheme.onTertiaryContainer
                    feelsLikeC in 5..9 -> colorScheme.primaryContainer to colorScheme.onPrimaryContainer
                    else -> colorScheme.surfaceContainerHighest to colorScheme.onSurface
                }
            }
        }

        val comfortTransition = rememberInfiniteTransition(label = "DetailComfortPulse")
        val pulseScale by comfortTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "DetailComfortPulseScale"
        )

        // ================= 1. ヒーローセクション: 体感温度タイルと同一の Cookie4Sided クローバー & 実気温比較 =================
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = getDetailCardColor()
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fluent_temperature_24),
                        contentDescription = null,
                        tint = tempIconColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (language) {
                            AppLanguage.ENGLISH -> "Apparent Temperature (BOM Index)"
                            AppLanguage.KOREAN -> "체감 온도 (체감 지수)"
                            AppLanguage.SIMPLIFIED_CHINESE -> "体感温度 (BOM 体感指数)"
                            AppLanguage.TRADITIONAL_CHINESE -> "體感溫度 (BOM 體感指數)"
                            AppLanguage.SPANISH -> "Sensación térmica (Índice BOM)"
                            AppLanguage.FRENCH -> "Température ressentie (Indice BOM)"
                            AppLanguage.PORTUGUESE -> "Sensação térmica (Índice BOM)"
                            AppLanguage.RUSSIAN -> "Ощущаемая температура (BOM)"
                            AppLanguage.JAPANESE -> "体感温度 (体感指数)"
                            AppLanguage.VIETNAMESE -> "Nhiệt độ cảm nhận (Chỉ số BOM)"
                            AppLanguage.ITALIAN -> "Temperatura percepita (Indice BOM)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = GoogleSansFlex
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 体感温度タイル (ComfortCard) と同一の2層 Cookie4Sided クローバーシェイプ + 体感温度数値
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(188.dp)
                ) {
                    Surface(
                        shape = cloverShape,
                        color = cloverColor.copy(alpha = if (isColorful) 0.22f else 0.15f),
                        modifier = Modifier
                            .fillMaxSize(0.93f)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                            }
                    ) {}
                    Surface(
                        shape = cloverShape,
                        color = cloverColor.copy(alpha = if (isColorful) 0.48f else 0.32f),
                        modifier = Modifier.fillMaxSize(0.76f)
                    ) {}

                    Text(
                        text = "${feelsLikeDisplay}°",
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Bold,
                        fontSize = 46.sp,
                        lineHeight = 46.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = CircleShape,
                    color = comfortPillBg
                ) {
                    Text(
                        text = diffText,
                        color = comfortPillText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 実気温 vs 体感温度の比較カード
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = when (language) {
                                AppLanguage.ENGLISH -> "Actual Temperature"
                                AppLanguage.KOREAN -> "실제 기온"
                                AppLanguage.SIMPLIFIED_CHINESE -> "实际气温"
                                AppLanguage.TRADITIONAL_CHINESE -> "實際氣溫"
                                AppLanguage.SPANISH -> "Temperatura real"
                                AppLanguage.FRENCH -> "Température réelle"
                                AppLanguage.PORTUGUESE -> "Temperatura real"
                                AppLanguage.RUSSIAN -> "Реальная температура"
                                AppLanguage.JAPANESE -> "実際の気温"
                                AppLanguage.VIETNAMESE -> "Nhiệt độ thực tế"
                                AppLanguage.ITALIAN -> "Temperatura reale"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${currentTempDisplay}${unitSymbol}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(36.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = when (language) {
                                AppLanguage.ENGLISH -> "Feels Like"
                                AppLanguage.KOREAN -> "체감 온도"
                                AppLanguage.SIMPLIFIED_CHINESE -> "体感温度"
                                AppLanguage.TRADITIONAL_CHINESE -> "體感溫度"
                                AppLanguage.SPANISH -> "Sensación térmica"
                                AppLanguage.FRENCH -> "Ressenti"
                                AppLanguage.PORTUGUESE -> "Sensação térmica"
                                AppLanguage.RUSSIAN -> "Ощущается как"
                                AppLanguage.JAPANESE -> "体感温度"
                                AppLanguage.VIETNAMESE -> "Cảm giác như"
                                AppLanguage.ITALIAN -> "Percepita"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${feelsLikeDisplay}${unitSymbol}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = getTempColor(feelsLikeC)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = factorDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontFamily = GoogleSansFlex,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }

        // ================= 2. 24時間体感温度推移 =================
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = getDetailCardColor()
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = when (language) {
                        AppLanguage.ENGLISH -> "Today's Apparent Temperature Trend"
                        AppLanguage.KOREAN -> "오늘의 체감 온도 추이"
                        AppLanguage.SIMPLIFIED_CHINESE -> "今日体感温度变化"
                        AppLanguage.TRADITIONAL_CHINESE -> "今日體感溫度變化"
                        AppLanguage.SPANISH -> "Evolución de la sensación térmica"
                        AppLanguage.FRENCH -> "Évolution du ressenti aujourd'hui"
                        AppLanguage.PORTUGUESE -> "Tendência da sensação térmica hoje"
                        AppLanguage.RUSSIAN -> "Ощущаемая температура сегодня"
                        AppLanguage.JAPANESE -> "本日の体感温度推移"
                        AppLanguage.VIETNAMESE -> "Xu hướng nhiệt độ cảm nhận hôm nay"
                        AppLanguage.ITALIAN -> "Andamento della temperatura percepita oggi"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = GoogleSansFlex
                )

                Spacer(modifier = Modifier.height(16.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(hourlyForecast.take(24)) { item ->
                        val tempC = calculateApparentTemperature(item.tempC, item.humidity, item.windSpeedKmH)
                        val tempDisplay = temperatureUnit.convert(tempC)
                        val col = getTempColor(tempC)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(44.dp)
                        ) {
                            Text(
                                text = getLocalizedTimeLabel(item.timeLabel, language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            // 縦バー
                            val barHeight = ((tempC + 5) / 40f).coerceIn(0.12f, 1f) * 60
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height(60.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(barHeight.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${tempDisplay}°",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = col
                            )
                        }
                    }
                }
            }
        }

        // ================= 3. 服装指数・おすすめコーディネート =================
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = getDetailCardColor()
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Checkroom,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (language) {
                            AppLanguage.ENGLISH -> "Clothing & Outfit Recommendations"
                            AppLanguage.KOREAN -> "옷차림 지수 및 추천"
                            AppLanguage.SIMPLIFIED_CHINESE -> "穿衣指数与搭配建议"
                            AppLanguage.TRADITIONAL_CHINESE -> "穿衣指數與搭配建議"
                            AppLanguage.SPANISH -> "Recomendaciones de vestimenta"
                            AppLanguage.FRENCH -> "Conseils vestimentaires"
                            AppLanguage.PORTUGUESE -> "Recomendações de vestuário"
                            AppLanguage.RUSSIAN -> "Рекомендации по одежде"
                            AppLanguage.JAPANESE -> "服装指数とアドバイス"
                            AppLanguage.VIETNAMESE -> "Gợi ý trang phục"
                            AppLanguage.ITALIAN -> "Consigli sull'abbigliamento"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = GoogleSansFlex
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Checkroom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Text(
                            text = outfitAdvice,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (language) {
                                AppLanguage.ENGLISH -> "Recommended dressing based on wind chill, humidity, and thermal comfort."
                                AppLanguage.KOREAN -> "바람과 습도의 영향을 반영한 추천 옷차림입니다."
                                AppLanguage.SIMPLIFIED_CHINESE -> "综合考量风速与湿度后得出的最佳穿搭指南。"
                                AppLanguage.TRADITIONAL_CHINESE -> "綜合考量風速與濕度後得出的最佳穿搭指南。"
                                AppLanguage.SPANISH -> "Vestimenta recomendada según el viento, la humedad y el confort térmico."
                                AppLanguage.FRENCH -> "Tenue recommandée selon le refroidissement éolien, l'humidité et le confort thermique."
                                AppLanguage.PORTUGUESE -> "Vestuário recomendado com base no vento, umidade e conforto térmico."
                                AppLanguage.RUSSIAN -> "Рекомендации с учётом ветра, влажности и теплового комфорта."
                                AppLanguage.JAPANESE -> "風速や湿度の影響を考慮した推奨スタイルです。"
                                AppLanguage.VIETNAMESE -> "Trang phục gợi ý dựa trên gió lạnh, độ ẩm và mức độ thoải mái nhiệt."
                                AppLanguage.ITALIAN -> "Abbigliamento consigliato in base a vento, umidità e comfort termico."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // ================= 4. 体感温度のメカニズム解説 =================
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = getDetailCardColor()
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.HealthAndSafety,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (language) {
                            AppLanguage.ENGLISH -> "Understanding Apparent Temperature"
                            AppLanguage.KOREAN -> "체감 온도의 원리"
                            AppLanguage.SIMPLIFIED_CHINESE -> "体感温度原理"
                            AppLanguage.TRADITIONAL_CHINESE -> "體感溫度原理"
                            AppLanguage.SPANISH -> "Cómo se calcula la sensación térmica"
                            AppLanguage.FRENCH -> "Comprendre la température ressentie"
                            AppLanguage.PORTUGUESE -> "Entendendo a sensação térmica"
                            AppLanguage.RUSSIAN -> "Как рассчитывается ощущение"
                            AppLanguage.JAPANESE -> "体感温度の仕組み"
                            AppLanguage.VIETNAMESE -> "Hiểu về nhiệt độ cảm nhận"
                            AppLanguage.ITALIAN -> "Come si calcola la temperatura percepita"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = GoogleSansFlex
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = when (language) {
                        AppLanguage.ENGLISH ->
                            "Apparent temperature computes thermal sensation by synthesizing ambient temperature, relative humidity, and wind speed (Australian BOM / Steadman formula). Wind accelerates evaporative cooling, whereas high humidity restricts transpiration."
                        AppLanguage.KOREAN ->
                            "체감 온도는 기온에 습도와 풍속을 종합해 산출합니다(호주 기상청 BOM / Steadman 공식). 바람이 강할수록 체열이 빠르게 빠져나가 더 서늘하게 느껴지고, 습도가 높으면 땀 증발이 억제되어 실제 기온보다 무덥게 느껴집니다."
                        AppLanguage.SIMPLIFIED_CHINESE ->
                            "体感温度综合了环境气温、相对湿度与风速等多项物理指标（依据澳大利亚气象局 BOM / Steadman 国际公式）。风速增大会加速带走体表热量，而高湿度则会阻碍汗液自然蒸发使人倍感闷热。"
                        AppLanguage.TRADITIONAL_CHINESE ->
                            "體感溫度綜合了環境氣溫、相對濕度與風速等多項物理指標（依據澳洲氣象局 BOM / Steadman 國際公式）。風速增強會加速帶走體表熱量，高濕度則會阻礙汗液自然蒸發使人倍感悶熱。"
                        AppLanguage.SPANISH ->
                            "La sensación térmica combina la temperatura ambiente, la humedad relativa y la velocidad del viento (fórmula BOM de Australia / Steadman). El viento acelera el enfriamiento corporal, mientras que la humedad alta dificulta la evaporación del sudor."
                        AppLanguage.FRENCH ->
                            "La température ressentie combine la température ambiante, l'humidité relative et la vitesse du vent (formule BOM australienne / Steadman). Le vent accélère le refroidissement, tandis qu'une forte humidité freine l'évaporation de la transpiration."
                        AppLanguage.PORTUGUESE ->
                            "A sensação térmica combina a temperatura ambiente, a umidade relativa e a velocidade do vento (fórmula BOM australiana / Steadman). O vento acelera o resfriamento do corpo, enquanto a alta umidade dificulta a evaporação do suor."
                        AppLanguage.RUSSIAN ->
                            "Ощущаемая температура учитывает температуру воздуха, относительную влажность и скорость ветра (формула BOM / Стедмана). Ветер усиливает охлаждение, а высокая влажность замедляет испарение пота и создаёт ощущение духоты."
                        AppLanguage.JAPANESE ->
                            "体感温度は気温に加え、「湿度」と「風速」を総合して算出されます（オーストラリア気象局/Steadman基準）。風速が強まると風冷効果で体温が奪われ、湿度が高まると発汗による気化熱冷却が阻害されて蒸し暑く感じられます。"
                        AppLanguage.VIETNAMESE ->
                            "Nhiệt độ cảm nhận tính toán cảm giác nóng lạnh bằng cách kết hợp nhiệt độ môi trường, độ ẩm tương đối và tốc độ gió (công thức BOM Úc / Steadman). Gió làm cơ thể tỏa nhiệt nhanh hơn, còn độ ẩm cao cản trở bay hơi mồ hôi khiến trời oi bức hơn."
                        AppLanguage.ITALIAN ->
                            "La temperatura percepita calcola la sensazione termica combinando temperatura dell'aria, umidità relativa e velocità del vento (formula BOM australiana / Steadman). Il vento accelera il raffreddamento corporeo, mentre l'umidità elevata ostacola l'evaporazione del sudore."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun getTempColor(tempC: Int): Color =
    currentAccentPalette().temperature(tempC.toDouble()).accent

private fun getFeelsLikeAnalysis(
    feelsLike: Int,
    diff: Int,
    humidity: Int,
    windSpeedKmH: Double,
    language: AppLanguage
): Pair<String, String> {
    val factor = when {
        diff > 0 && humidity > 60 -> when (language) {
            AppLanguage.ENGLISH -> "Elevated humidity suppresses body heat dissipation, making it feel noticeably warmer and muggy."
            AppLanguage.KOREAN -> "습도가 높아 체열 발산이 억제되면서 실제 기온보다 더 덥고 후텁지근하게 느껴집니다."
            AppLanguage.SIMPLIFIED_CHINESE -> "湿度较高抑制体表排汗散热，体感明显比实际气温更加温热潮湿。"
            AppLanguage.TRADITIONAL_CHINESE -> "濕度較高抑制體表排汗散熱，體感明顯比實際氣溫更加悶熱。"
            AppLanguage.SPANISH -> "La humedad elevada dificulta la disipación del calor corporal, generando una sensación más cálida y bochornosa."
            AppLanguage.FRENCH -> "L'humidité élevée limite la dissipation de la chaleur corporelle, rendant l'air nettement plus chaud et lourd."
            AppLanguage.PORTUGUESE -> "A umidade elevada dificulta a dissipação do calor corporal, deixando a sensação mais quente e abafada."
            AppLanguage.RUSSIAN -> "Повышенная влажность замедляет теплоотдачу, поэтому воздух кажется заметно теплее и душнее."
            AppLanguage.JAPANESE -> "湿度が高めのため、皮膚からの熱放散が抑えられ、実際よりも暖かく（蒸し暑く）感じられます。"
            AppLanguage.VIETNAMESE -> "Độ ẩm cao cản trở cơ thể tỏa nhiệt, khiến cảm giác nóng và oi bức rõ rệt hơn nhiệt độ thực."
            AppLanguage.ITALIAN -> "L'umidità elevata ostacola la dispersione del calore corporeo, rendendo l'aria sensibilmente più calda e afosa."
        }
        diff < 0 && windSpeedKmH > 15.0 -> when (language) {
            AppLanguage.ENGLISH -> "Active airflow enhances evaporative wind chill, creating a cooler sensation than the ambient temperature."
            AppLanguage.KOREAN -> "바람의 영향으로 체열이 빠르게 식어 실제 기온보다 서늘하거나 쌀쌀하게 느껴집니다."
            AppLanguage.SIMPLIFIED_CHINESE -> "受风力与风寒效应影响，体表散热加快，感觉明显比实际温度偏凉。"
            AppLanguage.TRADITIONAL_CHINESE -> "受風力與風寒效應影響，體表散熱加快，感覺明顯比實際溫度偏涼。"
            AppLanguage.SPANISH -> "El viento intensifica la sensación de frío, haciendo que se perciba más fresco que la temperatura real."
            AppLanguage.FRENCH -> "Le vent accentue le refroidissement éolien, donnant une sensation plus fraîche que la température réelle."
            AppLanguage.PORTUGUESE -> "O vento intensifica o resfriamento, criando uma sensação mais fria do que a temperatura ambiente."
            AppLanguage.RUSSIAN -> "Ветер усиливает охлаждение, поэтому на улице ощущается холоднее фактической температуры."
            AppLanguage.JAPANESE -> "風が吹いているため、風冷効果（ウィンドチル）により実際の気温よりも涼しく（肌寒く）感じられます。"
            AppLanguage.VIETNAMESE -> "Gió thổi làm tăng hiệu ứng làm lạnh, tạo cảm giác mát hoặc se lạnh hơn nhiệt độ thực."
            AppLanguage.ITALIAN -> "Il vento accentua il raffreddamento da vento (wind chill), creando una sensazione più fresca della temperatura reale."
        }
        else -> when (language) {
            AppLanguage.ENGLISH -> "Humidity and airflow are well-balanced; the apparent temperature closely tracks the thermometer."
            AppLanguage.KOREAN -> "습도와 풍속의 균형이 적절해 실제 기온과 거의 비슷한 쾌적한 상태입니다."
            AppLanguage.SIMPLIFIED_CHINESE -> "湿度与风速比例适中，体感温度与实际气温非常接近。"
            AppLanguage.TRADITIONAL_CHINESE -> "濕度與風速比例適中，體感溫度與實際氣溫非常接近。"
            AppLanguage.SPANISH -> "La humedad y el viento están equilibrados; la sensación térmica coincide casi con el termómetro."
            AppLanguage.FRENCH -> "L'humidité et le vent sont équilibrés ; le ressenti correspond presque à la température affichée."
            AppLanguage.PORTUGUESE -> "A umidade e o vento estão equilibrados; a sensação térmica acompanha de perto o termômetro."
            AppLanguage.RUSSIAN -> "Влажность и ветер сбалансированы — ощущения близки к показаниям термометра."
            AppLanguage.JAPANESE -> "湿度と風速のバランスが標準的で、ほぼ実際の気温に近い心地よさです。"
            AppLanguage.VIETNAMESE -> "Độ ẩm và gió ở mức cân bằng; nhiệt độ cảm nhận sát với nhiệt kế."
            AppLanguage.ITALIAN -> "Umidità e vento sono ben bilanciati; la temperatura percepita è molto vicina a quella reale."
        }
    }

    val outfit = when {
        feelsLike >= 28 -> when (language) {
            AppLanguage.ENGLISH -> "T-shirt weather. Stay hydrated and stay cool under direct sunlight."
            AppLanguage.KOREAN -> "반팔 차림이 알맞은 무더운 날씨입니다. 온열 질환 예방과 수분 섭취에 신경 쓰세요."
            AppLanguage.SIMPLIFIED_CHINESE -> "短袖或清凉夏装适宜。请注意防暑降温与补充水分。"
            AppLanguage.TRADITIONAL_CHINESE -> "短袖或清涼夏裝適宜。請注意防暑降溫與補充水分。"
            AppLanguage.SPANISH -> "Ideal para camiseta ligera. Mantente hidratado y busca sombra bajo el sol directo."
            AppLanguage.FRENCH -> "Temps de t-shirt. Hydratez-vous bien et restez au frais au soleil."
            AppLanguage.PORTUGUESE -> "Clima para camiseta leve. Hidrate-se bem e proteja-se do sol direto."
            AppLanguage.RUSSIAN -> "Погода для футболки. Пейте больше воды и избегайте прямого солнца."
            AppLanguage.JAPANESE -> "半袖で快適にお過ごしいただけます。熱中症対策・水分補給を心がけてください。"
            AppLanguage.VIETNAMESE -> "Thích hợp mặc áo phông thoáng mát. Hãy uống đủ nước và tránh nắng gắt."
            AppLanguage.ITALIAN -> "Ideale per una maglietta leggera. Mantieniti idratato e riparato dal sole diretto."
        }
        feelsLike >= 23 -> when (language) {
            AppLanguage.ENGLISH -> "Short sleeves or light long sleeves are perfect for comfortable outings."
            AppLanguage.KOREAN -> "반팔이나 얇은 긴팔 셔츠가 알맞은 쾌적한 날씨입니다."
            AppLanguage.SIMPLIFIED_CHINESE -> "短袖或薄长袖衬衫即可，体感舒适宜人。"
            AppLanguage.TRADITIONAL_CHINESE -> "短袖或薄長袖襯衫即可，體感舒適宜人。"
            AppLanguage.SPANISH -> "Manga corta o camisa ligera de manga larga son ideales para salir."
            AppLanguage.FRENCH -> "Manches courtes ou manches longues légères parfaites pour sortir."
            AppLanguage.PORTUGUESE -> "Manga curta ou manga longa leve são ideais para um passeio confortável."
            AppLanguage.RUSSIAN -> "Отлично подойдут футболка или лёгкая рубашка с длинным рукавом."
            AppLanguage.JAPANESE -> "半袖または薄手の長袖シャツが快適な過ごしやすい気候です。"
            AppLanguage.VIETNAMESE -> "Áo ngắn tay hoặc áo dài tay mỏng rất thoải mái khi ra ngoài."
            AppLanguage.ITALIAN -> "Maniche corte o camicia leggera a maniche lunghe sono perfette per uscire."
        }
        feelsLike >= 18 -> when (language) {
            AppLanguage.ENGLISH -> "Long sleeves, casual sweaters, or light cardigans are ideal."
            AppLanguage.KOREAN -> "긴팔 티셔츠나 셔츠, 얇은 카디건을 챙기면 안심입니다."
            AppLanguage.SIMPLIFIED_CHINESE -> "长袖衬衫、卫衣或薄开衫尤为适宜，早晚防风。"
            AppLanguage.TRADITIONAL_CHINESE -> "長袖襯衫、薄長T或薄開衫尤為適宜。"
            AppLanguage.SPANISH -> "Manga larga, suéter ligero o cárdigan fino son lo más adecuado."
            AppLanguage.FRENCH -> "Manches longues, pull léger ou gilet fin sont idéaux."
            AppLanguage.PORTUGUESE -> "Manga longa, suéter leve ou cardigã fino são ideais."
            AppLanguage.RUSSIAN -> "Подойдут лонгслив, лёгкий свитер или тонкий кардиган."
            AppLanguage.JAPANESE -> "長袖シャツやカットソー、薄手のカーディガンがあると安心です。"
            AppLanguage.VIETNAMESE -> "Áo dài tay, áo len mỏng hoặc cardigan nhẹ là lựa chọn lý tưởng."
            AppLanguage.ITALIAN -> "Maniche lunghe, maglione leggero o cardigan fine sono l'ideale."
        }
        feelsLike >= 13 -> when (language) {
            AppLanguage.ENGLISH -> "Layer a thick knit or fleece under a warm jacket or winter coat to stay cozy."
            AppLanguage.KOREAN -> "도톰한 니트나 플리스 위에 따뜻한 재킷이나 겨울 코트를 겹쳐 입으세요."
            AppLanguage.SIMPLIFIED_CHINESE -> "建议内搭厚针织衫或抓绒衣，外穿保暖夹克或冬款外套，注意防风保暖。"
            AppLanguage.TRADITIONAL_CHINESE -> "建議內搭厚針織衫或刷毛衣，外穿保暖外套或冬款大衣，注意防風保暖。"
            AppLanguage.SPANISH -> "Viste un suéter grueso o forro polar debajo de una chaqueta cálida o abrigo de invierno."
            AppLanguage.FRENCH -> "Superposez un pull épais ou une polaire sous une veste chaude ou un manteau d'hiver."
            AppLanguage.PORTUGUESE -> "Use um suéter grosso ou fleece por baixo de uma jaqueta quente ou casaco de inverno."
            AppLanguage.RUSSIAN -> "Наденьте плотный свитер или флис под тёплую куртку или зимнее пальто."
            AppLanguage.JAPANESE -> "厚手のニットやフリースに、冬物のジャケットやコートを重ね着すると安心です。"
            AppLanguage.VIETNAMESE -> "Hãy mặc áo len dày hoặc áo nỉ bên trong áo khoác ấm hay áo măng tô mùa đông."
            AppLanguage.ITALIAN -> "Indossa un maglione spesso o un pile sotto una giacca calda o un cappotto invernale."
        }
        feelsLike >= 8 -> when (language) {
            AppLanguage.ENGLISH -> "Wear a winter coat or padded down jacket with a warm sweater, thermal innerwear, and a scarf."
            AppLanguage.KOREAN -> "겨울 코트나 패딩에 따뜻한 이너웨어, 두꺼운 니트, 목도리를 꼭 챙겨 입으세요."
            AppLanguage.SIMPLIFIED_CHINESE -> "建议穿厚冬大衣或羽绒服，内搭保暖内衣和厚毛衣，并佩戴围巾保暖。"
            AppLanguage.TRADITIONAL_CHINESE -> "建議穿厚冬大衣或羽絨外套，內搭發熱衣與厚毛衣，並配戴圍巾禦寒。"
            AppLanguage.SPANISH -> "Usa un abrigo de invierno o chaqueta acolchada con camiseta térmica, suéter grueso y bufanda."
            AppLanguage.FRENCH -> "Portez un manteau d'hiver ou une doudoune avec sous-vêtement thermique, gros pull et écharpe."
            AppLanguage.PORTUGUESE -> "Use casaco de inverno ou jaqueta acolchoada com segunda pele térmica, suéter grosso e cachecol."
            AppLanguage.RUSSIAN -> "Наденьте зимнее пальто или пуховик с термобельём, тёплым свитером и шарфом."
            AppLanguage.JAPANESE -> "冬物コートやダウンジャケットに、暖かい保温インナー・厚手ニット・マフラーを重ね着してください。"
            AppLanguage.VIETNAMESE -> "Nên mặc áo khoác mùa đông hoặc áo phao cùng áo giữ nhiệt, áo len dày và khăn quàng cổ."
            AppLanguage.ITALIAN -> "Indossa un cappotto invernale o piumino con maglia termica, maglione pesante e sciarpa."
        }
        feelsLike >= 3 -> when (language) {
            AppLanguage.ENGLISH -> "Heavy down coat over thermal base layers and thick knitwear, plus a scarf and gloves."
            AppLanguage.KOREAN -> "두꺼운 패딩과 발열 내의, 기모·니트 겹쳐 입기에 목도리와 장갑까지 든든히 챙기세요."
            AppLanguage.SIMPLIFIED_CHINESE -> "天气寒冷，请穿厚羽绒服配保暖内衣、厚毛衣，并戴好围巾和手套。"
            AppLanguage.TRADITIONAL_CHINESE -> "天氣寒冷，請穿厚羽絨衣搭配發熱衣、厚毛衣，並戴好圍巾與手套。"
            AppLanguage.SPANISH -> "Abrigo de plumas grueso sobre ropa térmica y suéter pesado, más bufanda y guantes."
            AppLanguage.FRENCH -> "Doudoune épaisse sur sous-vêtements thermiques et gros pull, avec écharpe et gants."
            AppLanguage.PORTUGUESE -> "Casaco acolchoado pesado sobre roupa térmica e suéter grosso, além de cachecol e luvas."
            AppLanguage.RUSSIAN -> "Тёплый пуховик поверх термобелья и плотного свитера, обязательно шарф и перчатки."
            AppLanguage.JAPANESE -> "厚手のダウンジャケットやウールコートに、ヒートテック等の保温インナー・厚手ニット・マフラー・手袋をしっかり合わせてください。"
            AppLanguage.VIETNAMESE -> "Cần mặc áo phao dày bên ngoài đồ giữ nhiệt và áo len dày, kèm khăn quàng và găng tay."
            AppLanguage.ITALIAN -> "Piumino pesante sopra intimo termico e maglione spesso, con sciarpa e guanti."
        }
        else -> when (language) {
            AppLanguage.ENGLISH -> "Full deep-winter bundle essential: heavy down parka, thermal layers, thick knit, scarf, gloves, and knit hat."
            AppLanguage.KOREAN -> "한겨울 완전 방한 필수! 롱패딩, 발열 내의, 두꺼운 니트에 목도리·장갑·털모자까지 모두 착용하세요."
            AppLanguage.SIMPLIFIED_CHINESE -> "严寒刺骨，务必全副武装：加厚羽绒服、保暖内衣、厚毛衣，以及围巾、手套和毛线帽。"
            AppLanguage.TRADITIONAL_CHINESE -> "嚴寒刺骨，務必全副武裝：加厚羽絨衣、發熱衣、厚毛衣，以及圍巾、手套和毛帽。"
            AppLanguage.SPANISH -> "Abrigo total de invierno: parka de plumas gruesa, capas térmicas, suéter grueso, bufanda, guantes y gorro."
            AppLanguage.FRENCH -> "Équipement grand froid indispensable : grosse doudoune, couches thermiques, pull épais, écharpe, gants et bonnet."
            AppLanguage.PORTUGUESE -> "Proteção total de inverno: casaco pesado de plumas, camadas térmicas, malha grossa, cachecol, luvas e gorro."
            AppLanguage.RUSSIAN -> "Обязательна максимальная защита от мороза: тёплый пуховик, термобельё, толстый свитер, шарф, перчатки и шапка."
            AppLanguage.JAPANESE -> "真冬の完全防寒が必須です。厚手ダウンコート＋保温インナー＋厚手ニットに、マフラー・手袋・ニット帽やカイロも活用してください。"
            AppLanguage.VIETNAMESE -> "Trời cực lạnh, cần giữ ấm tối đa: áo phao siêu dày, đồ giữ nhiệt, áo len dày, khăn quàng, găng tay và mũ len."
            AppLanguage.ITALIAN -> "Protezione invernale totale: piumino molto pesante, strati termici, maglione grosso, sciarpa, guanti e berretto."
        }
    }

    return Pair(factor, outfit)
}

private fun calculateApparentTemperature(tempC: Int, humidity: Int, windSpeedKmH: Double): Int {
    val windSpeedMs = windSpeedKmH / 3.6
    val e = (humidity / 100.0) * 6.105 * kotlin.math.exp((17.27 * tempC) / (237.7 + tempC))
    val at = tempC + 0.33 * e - 0.70 * windSpeedMs - 4.0
    return kotlin.math.round(at).toInt()
}
