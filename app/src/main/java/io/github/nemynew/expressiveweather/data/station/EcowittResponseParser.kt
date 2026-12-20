package io.github.nemynew.expressiveweather.data.station

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/**
 * Parses the Ecowitt "Getting Device Real-Time Data" response.
 *
 * The API returns each reading as an object containing `time`, `unit` and `value`.
 * Unit parameters are requested in metric form, but the parser normalizes the
 * documented imperial fallbacks too so a proxy or a future API change cannot
 * silently show wrong values.
 */
object EcowittResponseParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private data class Reading(
        val value: Double,
        val unit: String,
        val time: Long?
    )

    fun parse(raw: String, nowMillis: Long = System.currentTimeMillis()): StationFetchResult {
        val root = try {
            json.parseToJsonElement(raw).jsonObject
        } catch (_: Exception) {
            return failure(StationErrorType.PARSE_ERROR)
        }

        val code = root.string("code")?.toIntOrNull() ?: 0
        if (code != 0) {
            return StationFetchResult.Failure(mapApiCode(code))
        }

        val data = root["data"] as? JsonObject
            ?: return failure(StationErrorType.EMPTY_DATA)
        if (data.isEmpty()) {
            return failure(StationErrorType.EMPTY_DATA)
        }

        val outdoor = data.objectOrNull("outdoor")
        val indoor = data.objectOrNull("indoor")
        val solar = data.objectOrNull("solar_and_uvi")
        val rainfall = data.objectOrNull("rainfall") ?: data.objectOrNull("rainfall_piezo")
        val wind = data.objectOrNull("wind")
        val pressure = data.objectOrNull("pressure")

        val readings = listOfNotNull(
            outdoor?.reading("temperature"),
            outdoor?.reading("feels_like"),
            outdoor?.reading("dew_point"),
            outdoor?.reading("humidity"),
            indoor?.reading("temperature"),
            indoor?.reading("humidity"),
            solar?.reading("solar"),
            solar?.reading("uvi"),
            rainfall?.reading("rain_rate"),
            rainfall?.reading("hourly"),
            rainfall?.reading("daily"),
            wind?.reading("wind_speed"),
            wind?.reading("wind_gust"),
            wind?.reading("wind_direction"),
            pressure?.reading("relative"),
            pressure?.reading("absolute")
        )

        val observation = StationObservation(
            observedAtEpochSeconds = readings.mapNotNull { it.time }.maxOrNull()
                ?: (nowMillis / 1000L),
            receivedAtMillis = nowMillis,
            outdoorTempC = outdoor?.reading("temperature")?.toCelsius(),
            feelsLikeC = outdoor?.reading("feels_like")?.toCelsius(),
            dewPointC = outdoor?.reading("dew_point")?.toCelsius(),
            outdoorHumidity = outdoor?.reading("humidity")?.value?.toIntRounded(),
            indoorTempC = indoor?.reading("temperature")?.toCelsius(),
            indoorHumidity = indoor?.reading("humidity")?.value?.toIntRounded(),
            windSpeedKmH = wind?.reading("wind_speed")?.toKmH(),
            windGustKmH = wind?.reading("wind_gust")?.toKmH(),
            windDirectionDeg = wind?.reading("wind_direction")?.value,
            pressureRelativeHpa = pressure?.reading("relative")?.toHectopascal(),
            pressureAbsoluteHpa = pressure?.reading("absolute")?.toHectopascal(),
            rainRateMmH = rainfall?.reading("rain_rate")?.toMillimetres(),
            rainHourlyMm = rainfall?.reading("hourly")?.toMillimetres(),
            rainDailyMm = rainfall?.reading("daily")?.toMillimetres(),
            uvIndex = solar?.reading("uvi")?.value,
            solarRadiationWm2 = solar?.reading("solar")?.toWattsPerSquareMetre(),
            hasTimestamp = readings.any { it.time != null }
        )

        if (!observation.hasAnyOutdoorValue()) {
            return failure(StationErrorType.EMPTY_DATA)
        }
        return StationFetchResult.Success(observation)
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.objectOrNull(key: String): JsonObject? =
        this[key] as? JsonObject

    private fun JsonObject.reading(key: String): Reading? {
        val obj = this[key] as? JsonObject ?: return null
        val value = obj.string("value")?.trim()?.toDoubleOrNull() ?: return null
        if (!value.isFinite()) return null
        return Reading(
            value = value,
            unit = obj.string("unit").orEmpty(),
            time = (obj["time"] as? JsonPrimitive)?.longOrNull
        )
    }

    private fun Reading.toCelsius(): Double? = when {
        unit.contains("F", ignoreCase = true) -> (value - 32.0) * 5.0 / 9.0
        else -> value
    }

    private fun Reading.toKmH(): Double? = when {
        unit.contains("mph", ignoreCase = true) -> value * 1.609344
        unit.contains("m/s", ignoreCase = true) -> value * 3.6
        unit.contains("kn", ignoreCase = true) || unit.contains("knot", ignoreCase = true) -> value * 1.852
        else -> value
    }

    private fun Reading.toHectopascal(): Double? = when {
        unit.contains("inHg", ignoreCase = true) -> value * 33.8638866667
        unit.contains("mmHg", ignoreCase = true) -> value * 1.33322387415
        else -> value
    }

    private fun Reading.toMillimetres(): Double? = when {
        unit.contains("in", ignoreCase = true) -> value * 25.4
        else -> value
    }

    private fun Reading.toWattsPerSquareMetre(): Double? = when {
        unit.contains("W", ignoreCase = true) -> value
        // The request asks for W/m². Do not invent a conversion for lux/fc.
        else -> null
    }

    private fun Double.toIntRounded(): Int? {
        if (!isFinite()) return null
        return kotlin.math.round(this).toInt().coerceIn(0, 100)
    }

    private fun failure(type: StationErrorType, apiCode: Int? = null): StationFetchResult =
        StationFetchResult.Failure(StationError(type = type, apiCode = apiCode))

    private fun mapApiCode(code: Int): StationError = when (code) {
        -1 -> StationError(StationErrorType.SERVER, apiCode = code, retryAfterSeconds = 60)
        40010, 40017 -> StationError(StationErrorType.INVALID_CREDENTIALS, apiCode = code)
        40011, 40018 -> StationError(StationErrorType.INVALID_API_KEY, apiCode = code)
        40012, 40019 -> StationError(StationErrorType.INVALID_MAC, apiCode = code)
        40000, 40016, 40023, 40024, 40025, 40026, 40027 ->
            StationError(StationErrorType.INVALID_PARAMETER, apiCode = code)
        43001 -> StationError(StationErrorType.PERMISSION, apiCode = code)
        44001 -> StationError(StationErrorType.EMPTY_DATA, apiCode = code)
        45001 -> StationError(StationErrorType.RATE_LIMITED, apiCode = code, retryAfterSeconds = 60)
        46001 -> StationError(StationErrorType.INVALID_PARAMETER, apiCode = code)
        47001 -> StationError(StationErrorType.PARSE_ERROR, apiCode = code)
        48001 -> StationError(StationErrorType.PERMISSION, apiCode = code)
        else -> StationError(StationErrorType.UNKNOWN, apiCode = code)
    }
}
