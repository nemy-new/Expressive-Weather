package io.github.nemynew.expressiveweather.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.StationStrings
import io.github.nemynew.expressiveweather.data.StationStringsProvider
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.data.station.StationObservation
import io.github.nemynew.expressiveweather.data.station.StationRepository
import io.github.nemynew.expressiveweather.data.station.StationUiState
import io.github.nemynew.expressiveweather.ui.screens.stationErrorMessage
import io.github.nemynew.expressiveweather.ui.screens.stationUpdatedText
import io.github.nemynew.expressiveweather.ui.widget.StationWidgetUpdater
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun StationCard(
    language: AppLanguage,
    temperatureUnit: TemperatureUnit,
    windSpeedUnit: WindSpeedUnit,
    isDark: Boolean,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    onClick: () -> Unit,
    onSetupClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember(context) { StationRepository.getInstance(context) }
    val state by repository.state.collectAsState()
    val strings = StationStringsProvider.get(language)
    val shape = RoundedCornerShape(32.dp)

    LaunchedEffect(repository) {
        while (true) {
            repository.refreshIfDue()
            StationWidgetUpdater.updateAll(context)
            delay(60_000L)
        }
    }

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = getFrostedCardColor(isFrostedGlassEnabled, isDark, MaterialTheme.colorScheme)
        ),
        border = getFrostedCardBorder(isFrostedGlassEnabled, isDark),
        elevation = CardDefaults.cardElevation(0.dp),
        modifier = modifier
            .fillMaxWidth()
            .frostedGlassEffect(hazeState, isFrostedGlassEnabled, shape = shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .padding(7.dp)
                            .size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            !state.isConfigured -> strings.notConfigured
                            state.observation != null -> stationUpdatedText(strings, state)
                            else -> strings.noData
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.isConfigured) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = strings.viewDetails,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }

            when {
                !state.isConfigured -> {
                    Text(
                        text = strings.notConfigured,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onSetupClick) {
                        Text(strings.title)
                    }
                }
                state.observation == null -> {
                    Text(
                        text = strings.noData,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    val observation = state.observation!!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        observation.outdoorTempC?.let { temp ->
                            Text(
                                text = formatStationTemperature(temp, temperatureUnit),
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        observation.feelsLikeC?.let { feels ->
                            Text(
                                text = "${strings.feelsLike} ${formatStationTemperature(feels, temperatureUnit)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }

                    StationMetricGrid(
                        observation = observation,
                        strings = strings,
                        language = language,
                        temperatureUnit = temperatureUnit,
                        windSpeedUnit = windSpeedUnit
                    )

                    if (state.isStale) {
                        Text(
                            text = strings.stale,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    state.error?.let { error ->
                        Text(
                            text = stationErrorMessage(strings, error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StationMetricGrid(
    observation: StationObservation,
    strings: StationStrings,
    language: AppLanguage,
    temperatureUnit: TemperatureUnit,
    windSpeedUnit: WindSpeedUnit
) {
    val metrics = buildList {
        observation.outdoorHumidity?.let { add(strings.humidity to "$it %") }
        observation.windSpeedKmH?.let {
            add(strings.wind to "${formatStationWind(it, windSpeedUnit, language)} ${windSpeedUnit.getDisplayUnit(language)}")
        }
        observation.windGustKmH?.let {
            add(strings.windGust to "${formatStationWind(it, windSpeedUnit, language)} ${windSpeedUnit.getDisplayUnit(language)}")
        }
        observation.pressureRelativeHpa?.let { add(strings.pressure to "${formatOneDecimal(it)} hPa") }
        observation.rainRateMmH?.let { add(strings.rainRate to "${formatOneDecimal(it)} mm/h") }
        observation.rainDailyMm?.let { add(strings.rainDaily to "${formatOneDecimal(it)} mm") }
        observation.uvIndex?.let { add(strings.uv to formatOneDecimal(it)) }
        observation.solarRadiationWm2?.let { add(strings.solar to "${formatOneDecimal(it)} W/m²") }
    }
    if (metrics.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        metrics.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { (label, value) ->
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

fun formatStationTemperature(celsius: Double, unit: TemperatureUnit): String {
    val value = if (unit == TemperatureUnit.FAHRENHEIT) celsius * 9.0 / 5.0 + 32.0 else celsius
    return "${formatOneDecimal(value)} ${unit.symbol}"
}

fun formatStationWind(kmh: Double, unit: WindSpeedUnit, language: AppLanguage): String {
    val value = unit.convertFromKmH(kmh, language)
    return formatOneDecimal(value)
}

fun formatOneDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)
