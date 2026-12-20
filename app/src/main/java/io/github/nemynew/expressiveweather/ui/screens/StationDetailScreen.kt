package io.github.nemynew.expressiveweather.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.StationStrings
import io.github.nemynew.expressiveweather.data.StationStringsProvider
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.data.getLocalizedWindDirection
import io.github.nemynew.expressiveweather.data.station.StationObservation
import io.github.nemynew.expressiveweather.data.station.StationUiState
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex
import io.github.nemynew.expressiveweather.ui.components.formatOneDecimal
import io.github.nemynew.expressiveweather.ui.components.formatStationTemperature
import io.github.nemynew.expressiveweather.ui.components.formatStationWind

@Composable
fun StationDetailScreen(
    language: AppLanguage,
    state: StationUiState,
    temperatureUnit: TemperatureUnit,
    windSpeedUnit: WindSpeedUnit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appStrings = language.strings
    val strings = StationStringsProvider.get(language)
    val colorScheme = MaterialTheme.colorScheme
    val observation = state.observation

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surface)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colorScheme.onSurface.copy(alpha = 0.08f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(),
                        onClick = onBack
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = appStrings.close,
                    tint = colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.title,
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = colorScheme.onSurface
                )
                Text(
                    text = if (observation != null) stationUpdatedText(strings, state) else strings.noData,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = strings.title,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(24.dp)
                    .clickable(onClick = onOpenSettings)
            )
        }

        if (observation == null) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Sensors, contentDescription = null, tint = colorScheme.primary)
                    Text(
                        text = if (state.isConfigured) strings.noData else strings.notConfigured,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    state.error?.let {
                        Text(
                            text = stationErrorMessage(strings, it),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.error
                        )
                    }
                    TextButton(onClick = onOpenSettings) { Text(strings.title) }
                }
            }
            return@Column
        }

        if (state.isStale) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.stale,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onErrorContainer
                )
            }
        }

        StationHeroCard(observation, strings, temperatureUnit)

        StationSection(
            title = strings.outdoor,
            rows = listOfNotNull(
                strings.feelsLike to observation.feelsLikeC?.let { formatStationTemperature(it, temperatureUnit) },
                strings.dewPoint to observation.dewPointC?.let { formatStationTemperature(it, temperatureUnit) },
                strings.humidity to observation.outdoorHumidity?.let { "$it %" }
            )
        )

        StationSection(
            title = strings.indoor,
            rows = listOfNotNull(
                strings.temperature to observation.indoorTempC?.let { formatStationTemperature(it, temperatureUnit) },
                strings.humidity to observation.indoorHumidity?.let { "$it %" }
            )
        )

        StationSection(
            title = strings.wind,
            rows = listOfNotNull(
                strings.wind to observation.windSpeedKmH?.let {
                    "${formatStationWind(it, windSpeedUnit, language)} ${windSpeedUnit.getDisplayUnit(language)}"
                },
                strings.windGust to observation.windGustKmH?.let {
                    "${formatStationWind(it, windSpeedUnit, language)} ${windSpeedUnit.getDisplayUnit(language)}"
                },
                strings.direction to observation.windDirectionDeg?.let {
                    "${getLocalizedWindDirection(it.toFloat(), language)} (${it.toInt()}°)"
                }
            )
        )

        StationSection(
            title = strings.pressure,
            rows = listOfNotNull(
                strings.relativePressure to observation.pressureRelativeHpa?.let { "${formatOneDecimal(it)} hPa" },
                strings.absolutePressure to observation.pressureAbsoluteHpa?.let { "${formatOneDecimal(it)} hPa" }
            )
        )

        StationSection(
            title = strings.rain,
            rows = listOfNotNull(
                strings.rainRate to observation.rainRateMmH?.let { "${formatOneDecimal(it)} mm/h" },
                strings.rainHourly to observation.rainHourlyMm?.let { "${formatOneDecimal(it)} mm" },
                strings.rainDaily to observation.rainDailyMm?.let { "${formatOneDecimal(it)} mm" }
            )
        )

        StationSection(
            title = strings.solar,
            rows = listOfNotNull(
                strings.uv to observation.uvIndex?.let { formatOneDecimal(it) },
                strings.solar to observation.solarRadiationWm2?.let { "${formatOneDecimal(it)} W/m²" }
            )
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.sourceInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.refreshNow)
                    }
                    TextButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.title)
                    }
                }
            }
        }
    }
}

@Composable
private fun StationHeroCard(
    observation: StationObservation,
    strings: StationStrings,
    temperatureUnit: TemperatureUnit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.outdoor,
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                observation.outdoorTempC?.let {
                    Text(
                        text = formatStationTemperature(it, temperatureUnit),
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Bold,
                        fontSize = 48.sp,
                        color = colorScheme.onPrimaryContainer
                    )
                }
                observation.feelsLikeC?.let {
                    Text(
                        text = "${strings.feelsLike} ${formatStationTemperature(it, temperatureUnit)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.Sensors,
                contentDescription = null,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.size(54.dp)
            )
        }
    }
}

@Composable
private fun StationSection(
    title: String,
    rows: List<Pair<String, String?>>
) {
    val visibleRows = rows.filter { it.second != null }
    if (visibleRows.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            visibleRows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = value.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
