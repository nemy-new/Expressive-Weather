package io.github.nemynew.expressiveweather.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.StationStrings
import io.github.nemynew.expressiveweather.data.StationStringsProvider
import io.github.nemynew.expressiveweather.data.station.StationConfig
import io.github.nemynew.expressiveweather.data.station.StationCredentials
import io.github.nemynew.expressiveweather.data.station.StationError
import io.github.nemynew.expressiveweather.data.station.StationErrorType
import io.github.nemynew.expressiveweather.data.station.StationFetchResult
import io.github.nemynew.expressiveweather.data.station.StationUiState
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex
import io.github.nemynew.expressiveweather.ui.haptics.ExpressiveHapticPattern
import io.github.nemynew.expressiveweather.ui.haptics.LocalExpressiveHaptics
import kotlinx.coroutines.launch

@Composable
fun StationSettingsScreen(
    language: AppLanguage,
    state: StationUiState,
    initialCredentials: StationCredentials?,
    onSave: (StationCredentials, Int, Boolean) -> Unit,
    onTestConnection: suspend (StationCredentials) -> StationFetchResult,
    onRemove: () -> Unit,
    onRefreshNow: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appStrings = language.strings
    val strings = StationStringsProvider.get(language)
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalExpressiveHaptics.current
    val scope = rememberCoroutineScope()

    var applicationKey by remember(initialCredentials) {
        mutableStateOf(initialCredentials?.applicationKey.orEmpty())
    }
    var apiKey by remember(initialCredentials) {
        mutableStateOf(initialCredentials?.apiKey.orEmpty())
    }
    var mac by remember(initialCredentials) {
        mutableStateOf(initialCredentials?.mac.orEmpty())
    }
    var refreshMinutes by remember(state.refreshIntervalMinutes) {
        mutableStateOf(state.refreshIntervalMinutes)
    }
    var enabled by remember(state.isEnabled) { mutableStateOf(state.isEnabled) }
    var showKeys by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<StationFetchResult?>(null) }
    var showRemoveDialog by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    val macValid = StationCredentials.isValidMac(mac)
    val canSave = applicationKey.isNotBlank() && apiKey.isNotBlank() && macValid
    val credentials = StationCredentials(
        applicationKey = applicationKey.trim(),
        apiKey = apiKey.trim(),
        mac = StationCredentials.normalizeMac(mac)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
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
                Column {
                    Text(
                        text = strings.title,
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = strings.settingsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            StationInfoCard(strings = strings, state = state, onRefreshNow = onRefreshNow)

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.sourceName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.sourceInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = applicationKey,
                        onValueChange = { applicationKey = it.trim() },
                        label = { Text(strings.applicationKey) },
                        singleLine = true,
                        visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it.trim() },
                        label = { Text(strings.apiKey) },
                        singleLine = true,
                        visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mac,
                        onValueChange = { mac = it.uppercase() },
                        label = { Text(strings.macAddress) },
                        placeholder = { Text(strings.macHint) },
                        singleLine = true,
                        isError = mac.isNotBlank() && !macValid,
                        supportingText = if (mac.isNotBlank() && !macValid) {
                            { Text(strings.macInvalid) }
                        } else null,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Ascii
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = { showKeys = !showKeys },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(if (showKeys) strings.hideKeys else strings.showKeys)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.enabled,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = strings.enabledSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }

                    Text(
                        text = strings.refreshInterval,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = strings.refreshIntervalSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StationConfig.SUPPORTED_REFRESH_INTERVALS.forEach { minutes ->
                            FilterChip(
                                selected = refreshMinutes == minutes,
                                onClick = { refreshMinutes = minutes },
                                label = { Text("$minutes min") }
                            )
                        }
                    }
                }
            }

            if (testResult != null) {
                val result = testResult
                val isSuccess = result is StationFetchResult.Success
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSuccess) colorScheme.secondaryContainer else colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (isSuccess) colorScheme.onSecondaryContainer else colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isSuccess) {
                                strings.testSuccess
                            } else {
                                stationErrorMessage(strings, (result as StationFetchResult.Failure).error)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isSuccess) colorScheme.onSecondaryContainer else colorScheme.onErrorContainer
                        )
                    }
                }
            }

            savedMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (!canSave) return@OutlinedButton
                        isTesting = true
                        testResult = null
                        scope.launch {
                            testResult = onTestConnection(credentials)
                            isTesting = false
                        }
                    },
                    enabled = canSave && !isTesting,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isTesting) strings.testing else strings.testConnection)
                }

                Button(
                    onClick = {
                        if (!canSave) return@Button
                        onSave(credentials, refreshMinutes, enabled)
                        savedMessage = strings.saved
                        testResult = null
                        haptics.play(ExpressiveHapticPattern.SWITCH_ON)
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.save)
                }
            }

            if (state.isConfigured) {
                TextButton(
                    onClick = { showRemoveDialog = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(strings.remove, color = colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showRemoveDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveDialog = false },
            title = { Text(strings.remove) },
            text = { Text(strings.removeConfirm) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveDialog = false
                        onRemove()
                        applicationKey = ""
                        apiKey = ""
                        mac = ""
                        testResult = null
                        savedMessage = null
                    }
                ) {
                    Text(strings.remove, color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDialog = false }) {
                    Text(appStrings.cancel)
                }
            }
        )
    }
}

@Composable
private fun StationInfoCard(
    strings: StationStrings,
    state: StationUiState,
    onRefreshNow: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val observation = state.observation
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Sensors,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onPrimaryContainer
                )
            }
            if (!state.isConfigured) {
                Text(
                    text = strings.notConfigured,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onPrimaryContainer
                )
            } else if (observation == null) {
                Text(
                    text = strings.noData,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onPrimaryContainer
                )
            } else {
                val temp = observation.outdoorTempC
                if (temp != null) {
                    Text(
                        text = "${formatOneDecimal(temp)} °C",
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        color = colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = stationUpdatedText(strings, state),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                if (state.isStale) {
                    Text(
                        text = strings.stale,
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.error
                    )
                }
            }
            state.error?.let { error ->
                Text(
                    text = stationErrorMessage(strings, error),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onPrimaryContainer
                )
            }
            if (state.isConfigured) {
                TextButton(onClick = onRefreshNow, enabled = !state.isRefreshing) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.refreshNow)
                }
            }
        }
    }
}

fun stationErrorMessage(strings: StationStrings, error: StationError): String = when (error.type) {
    StationErrorType.NOT_CONFIGURED -> strings.notConfigured
    StationErrorType.DISABLED -> strings.notConfigured
    StationErrorType.INVALID_CREDENTIALS -> strings.errorInvalidCredentials
    StationErrorType.INVALID_API_KEY -> strings.errorInvalidApiKey
    StationErrorType.INVALID_MAC -> strings.errorInvalidMac
    StationErrorType.INVALID_PARAMETER -> strings.errorInvalidParameter
    StationErrorType.PERMISSION -> strings.errorPermission
    StationErrorType.NETWORK -> strings.errorNetwork
    StationErrorType.TIMEOUT -> strings.errorTimeout
    StationErrorType.EMPTY_DATA -> strings.errorEmpty
    StationErrorType.PARSE_ERROR -> strings.errorParse
    StationErrorType.RATE_LIMITED -> strings.errorRateLimited
    StationErrorType.SERVER -> strings.errorServer
    StationErrorType.UNKNOWN -> strings.errorUnknown
}

fun stationUpdatedText(strings: StationStrings, state: StationUiState, nowMillis: Long = System.currentTimeMillis()): String {
    val observation = state.observation ?: return strings.noData
    val ageMinutes = observation.ageMinutes(nowMillis)
    return if (ageMinutes <= 0) {
        strings.updatedJustNow
    } else {
        strings.updatedAgo(formatAge(ageMinutes))
    }
}

private fun formatAge(minutes: Long): String {
    return if (minutes < 60) {
        "$minutes min"
    } else {
        val hours = minutes / 60
        val remainder = minutes % 60
        if (remainder == 0L) "$hours h" else "$hours h $remainder min"
    }
}

private fun formatOneDecimal(value: Double): String = String.format(java.util.Locale.US, "%.1f", value)
