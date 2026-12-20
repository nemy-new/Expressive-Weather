package io.github.nemynew.expressiveweather.data.station

import kotlinx.serialization.Serializable

/**
 * Credentials for a personal weather station cloud account.
 *
 * [toString] is redacted so these values can never leak into logs, crash reports,
 * or diagnostics by accident.
 */
@Serializable
data class StationCredentials(
    val applicationKey: String,
    val apiKey: String,
    val mac: String
) {
    override fun toString(): String =
        "StationCredentials(applicationKey=***, apiKey=***, mac=${maskMac(mac)})"

    companion object {
        private val MAC_REGEX = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")

        fun normalizeMac(raw: String): String = raw.trim().uppercase()

        fun isValidMac(raw: String): Boolean = MAC_REGEX.matches(raw.trim())

        private fun maskMac(mac: String): String {
            val normalized = normalizeMac(mac)
            if (!MAC_REGEX.matches(normalized)) return "***"
            return "**:**:**:**:" + normalized.takeLast(5)
        }
    }
}

enum class StationSourceType(val id: String) {
    ECOWITT_CLOUD("ecowitt_cloud"),
    WEATHER_UNDERGROUND("weather_underground"),
    ECOWITT_LOCAL("ecowitt_local");

    companion object {
        fun fromId(id: String?): StationSourceType =
            entries.firstOrNull { it.id == id } ?: ECOWITT_CLOUD
    }
}

data class StationConfig(
    val sourceType: StationSourceType = StationSourceType.ECOWITT_CLOUD,
    val refreshIntervalMinutes: Int = DEFAULT_REFRESH_MINUTES,
    val enabled: Boolean = true
) {
    companion object {
        const val MIN_REFRESH_MINUTES = 1
        const val DEFAULT_REFRESH_MINUTES = 5
        val SUPPORTED_REFRESH_INTERVALS = listOf(1, 5, 10, 15, 30, 60)
    }
}

/**
 * One complete observation from a personal weather station.
 *
 * Every field is nullable because different stations expose different sensors.
 * The GARNI 940, for example, has outdoor/indoor temperature and humidity, wind,
 * rain, UV, solar radiation and pressure, but no soil, lightning or PM2.5 sensors.
 */
@Serializable
data class StationObservation(
    val observedAtEpochSeconds: Long,
    val receivedAtMillis: Long,
    val outdoorTempC: Double? = null,
    val feelsLikeC: Double? = null,
    val dewPointC: Double? = null,
    val outdoorHumidity: Int? = null,
    val indoorTempC: Double? = null,
    val indoorHumidity: Int? = null,
    val windSpeedKmH: Double? = null,
    val windGustKmH: Double? = null,
    val windDirectionDeg: Double? = null,
    val pressureRelativeHpa: Double? = null,
    val pressureAbsoluteHpa: Double? = null,
    val rainRateMmH: Double? = null,
    val rainHourlyMm: Double? = null,
    val rainDailyMm: Double? = null,
    val uvIndex: Double? = null,
    val solarRadiationWm2: Double? = null,
    val hasTimestamp: Boolean = true
) {
    fun ageMinutes(nowMillis: Long): Long {
        val observedAtMillis = observedAtEpochSeconds * 1000L
        return ((nowMillis - observedAtMillis).coerceAtLeast(0L) / 60_000L)
    }

    fun isStale(nowMillis: Long, staleAfterMinutes: Long = STALE_AFTER_MINUTES): Boolean {
        if (!hasTimestamp) return true
        return ageMinutes(nowMillis) >= staleAfterMinutes
    }

    fun hasAnyOutdoorValue(): Boolean = listOfNotNull(
        outdoorTempC,
        feelsLikeC,
        dewPointC,
        outdoorHumidity,
        windSpeedKmH,
        windGustKmH,
        windDirectionDeg,
        pressureRelativeHpa,
        pressureAbsoluteHpa,
        rainRateMmH,
        rainHourlyMm,
        rainDailyMm,
        uvIndex,
        solarRadiationWm2
    ).isNotEmpty()

    companion object {
        const val STALE_AFTER_MINUTES = 15L
    }
}

enum class StationErrorType {
    NOT_CONFIGURED,
    DISABLED,
    INVALID_CREDENTIALS,
    INVALID_API_KEY,
    INVALID_MAC,
    INVALID_PARAMETER,
    PERMISSION,
    NETWORK,
    TIMEOUT,
    EMPTY_DATA,
    PARSE_ERROR,
    RATE_LIMITED,
    SERVER,
    UNKNOWN
}

data class StationError(
    val type: StationErrorType,
    val apiCode: Int? = null,
    val retryAfterSeconds: Long? = null
)

sealed interface StationFetchResult {
    data class Success(val observation: StationObservation) : StationFetchResult
    data class Failure(val error: StationError) : StationFetchResult
}

data class StationUiState(
    val isConfigured: Boolean = false,
    val isEnabled: Boolean = false,
    val refreshIntervalMinutes: Int = StationConfig.DEFAULT_REFRESH_MINUTES,
    val observation: StationObservation? = null,
    val isRefreshing: Boolean = false,
    val error: StationError? = null,
    val lastAttemptMillis: Long? = null,
    val nextRefreshAtMillis: Long? = null,
    val isStale: Boolean = false
) {
    fun ageMinutes(nowMillis: Long): Long? = observation?.ageMinutes(nowMillis)
}
