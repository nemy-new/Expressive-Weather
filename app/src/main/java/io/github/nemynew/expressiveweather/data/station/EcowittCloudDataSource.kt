package io.github.nemynew.expressiveweather.data.station

import io.github.nemynew.expressiveweather.data.AppHttpClient
import kotlinx.coroutines.CancellationException
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import java.net.SocketTimeoutException

interface StationDataSource {
    val sourceType: StationSourceType

    suspend fun fetch(
        credentials: StationCredentials,
        nowMillis: Long = System.currentTimeMillis()
    ): StationFetchResult
}

/**
 * Ecowitt cloud "Getting Device Real-Time Data" client.
 *
 * Unit parameters are sent so values arrive in °C, hPa, km/h, mm and W/m².
 * Credentials are only placed in the request URL and are never logged.
 */
class EcowittCloudDataSource(
    private val endpoint: String = DEFAULT_ENDPOINT,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS
) : StationDataSource {

    override val sourceType: StationSourceType = StationSourceType.ECOWITT_CLOUD

    override suspend fun fetch(
        credentials: StationCredentials,
        nowMillis: Long
    ): StationFetchResult {
        if (!StationCredentials.isValidMac(credentials.mac)) {
            return StationFetchResult.Failure(StationError(StationErrorType.INVALID_MAC))
        }
        if (credentials.applicationKey.isBlank()) {
            return StationFetchResult.Failure(StationError(StationErrorType.INVALID_CREDENTIALS))
        }
        if (credentials.apiKey.isBlank()) {
            return StationFetchResult.Failure(StationError(StationErrorType.INVALID_API_KEY))
        }

        val url = buildUrl(credentials)
        return try {
            val body = AppHttpClient.getText(url = url, timeoutMs = timeoutMillis)
            EcowittResponseParser.parse(body, nowMillis)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            StationFetchResult.Failure(StationError(StationErrorType.TIMEOUT))
        } catch (e: IOException) {
            StationFetchResult.Failure(mapHttpError(e))
        } catch (_: Exception) {
            StationFetchResult.Failure(StationError(StationErrorType.UNKNOWN))
        }
    }

    private fun buildUrl(credentials: StationCredentials): String =
        endpoint.toHttpUrl().newBuilder()
            .addQueryParameter("application_key", credentials.applicationKey)
            .addQueryParameter("api_key", credentials.apiKey)
            .addQueryParameter("mac", StationCredentials.normalizeMac(credentials.mac))
            .addQueryParameter("call_back", "all")
            .addQueryParameter("temp_unitid", "1")
            .addQueryParameter("pressure_unitid", "3")
            .addQueryParameter("wind_speed_unitid", "7")
            .addQueryParameter("rainfall_unitid", "12")
            .addQueryParameter("solar_irradiance_unitid", "16")
            .build()
            .toString()

    private fun mapHttpError(e: IOException): StationError {
        val status = e.message
            ?.substringAfter("HTTP ", missingDelimiterValue = "")
            ?.substringBefore(' ')
            ?.toIntOrNull()
        return when (status) {
            401, 403 -> StationError(StationErrorType.INVALID_CREDENTIALS)
            429 -> StationError(StationErrorType.RATE_LIMITED, retryAfterSeconds = 60)
            in 500..599 -> StationError(StationErrorType.SERVER, retryAfterSeconds = 60)
            else -> StationError(StationErrorType.NETWORK)
        }
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://api.ecowitt.net/api/v3/device/real_time"
        const val DEFAULT_TIMEOUT_MILLIS = 15_000L
    }
}
