package io.github.nemynew.expressiveweather.data.station

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EcowittResponseParserTest {

    private val sampleJson: String by lazy {
        javaClass.getResource("/ecowitt/real_time_sample.json")!!.readText()
    }

    private val observedAt = 1768980454L

    @Test
    fun parsesMetricOutdoorIndoorWindRainSolarAndPressure() {
        val result = EcowittResponseParser.parse(sampleJson, nowMillis = (observedAt + 7 * 60) * 1000L)
        assertTrue(result is StationFetchResult.Success)
        val obs = (result as StationFetchResult.Success).observation

        assertEquals(4.2, obs.outdoorTempC!!, 0.001)
        assertEquals(2.1, obs.feelsLikeC!!, 0.001)
        assertEquals(1.8, obs.dewPointC!!, 0.001)
        assertEquals(82, obs.outdoorHumidity)
        assertEquals(21.4, obs.indoorTempC!!, 0.001)
        assertEquals(45, obs.indoorHumidity)

        assertEquals(12.6, obs.windSpeedKmH!!, 0.001)
        assertEquals(24.1, obs.windGustKmH!!, 0.001)
        assertEquals(267.0, obs.windDirectionDeg!!, 0.001)

        assertEquals(1012.8, obs.pressureRelativeHpa!!, 0.001)
        assertEquals(1009.3, obs.pressureAbsoluteHpa!!, 0.001)

        assertEquals(0.0, obs.rainRateMmH!!, 0.001)
        assertEquals(0.2, obs.rainHourlyMm!!, 0.001)
        assertEquals(3.4, obs.rainDailyMm!!, 0.001)

        assertEquals(1.0, obs.uvIndex!!, 0.001)
        assertEquals(101.8, obs.solarRadiationWm2!!, 0.001)
        assertEquals(observedAt, obs.observedAtEpochSeconds)
        assertTrue(obs.hasTimestamp)
        assertEquals(7, obs.ageMinutes((observedAt + 7 * 60) * 1000L))
        assertFalse(obs.isStale((observedAt + 7 * 60) * 1000L))
    }

    @Test
    fun normalizesDocumentedImperialFallbackUnits() {
        val imperial = """
            {
              "code": 0,
              "msg": "success",
              "data": {
                "outdoor": {
                  "temperature": {"time": "1768980454", "unit": "ºF", "value": "50.0"},
                  "humidity": {"time": "1768980454", "unit": "%", "value": "50"}
                },
                "wind": {
                  "wind_speed": {"time": "1768980454", "unit": "mph", "value": "10.0"},
                  "wind_gust": {"time": "1768980454", "unit": "mph", "value": "20.0"}
                },
                "rainfall": {
                  "rain_rate": {"time": "1768980454", "unit": "in/hr", "value": "0.10"},
                  "daily": {"time": "1768980454", "unit": "in", "value": "1.00"}
                },
                "pressure": {
                  "relative": {"time": "1768980454", "unit": "inHg", "value": "29.92"}
                }
              }
            }
        """.trimIndent()

        val obs = (EcowittResponseParser.parse(imperial) as StationFetchResult.Success).observation
        assertEquals(10.0, obs.outdoorTempC!!, 0.001)
        assertEquals(16.09344, obs.windSpeedKmH!!, 0.001)
        assertEquals(32.18688, obs.windGustKmH!!, 0.001)
        assertEquals(2.54, obs.rainRateMmH!!, 0.001)
        assertEquals(25.4, obs.rainDailyMm!!, 0.001)
        assertEquals(1013.2086, obs.pressureRelativeHpa!!, 0.01)
    }

    @Test
    fun mapsInvalidCredentialsAndOtherApiErrorCodes() {
        val invalidKey = """{"code":40010,"msg":"Invalid application Key","time":"1578988481","data":[]}"""
        val result = EcowittResponseParser.parse(invalidKey)
        assertTrue(result is StationFetchResult.Failure)
        assertEquals(StationErrorType.INVALID_CREDENTIALS, (result as StationFetchResult.Failure).error.type)
        assertEquals(40010, result.error.apiCode)

        val invalidApiKey = """{"code":40011,"msg":"Invalid api Key","data":[]}"""
        assertEquals(
            StationErrorType.INVALID_API_KEY,
            (EcowittResponseParser.parse(invalidApiKey) as StationFetchResult.Failure).error.type
        )

        val invalidMac = """{"code":40012,"msg":"Invalid MAC","data":[]}"""
        assertEquals(
            StationErrorType.INVALID_MAC,
            (EcowittResponseParser.parse(invalidMac) as StationFetchResult.Failure).error.type
        )

        val busy = """{"code":-1,"msg":"System is busy","data":[]}"""
        val busyError = (EcowittResponseParser.parse(busy) as StationFetchResult.Failure).error
        assertEquals(StationErrorType.SERVER, busyError.type)
        assertEquals(60L, busyError.retryAfterSeconds)
    }

    @Test
    fun reportsEmptyMalformedAndMissingSensorGroups() {
        val empty = """{"code":0,"msg":"success","data":{}}"""
        assertEquals(
            StationErrorType.EMPTY_DATA,
            (EcowittResponseParser.parse(empty) as StationFetchResult.Failure).error.type
        )

        val malformed = "not json"
        assertEquals(
            StationErrorType.PARSE_ERROR,
            (EcowittResponseParser.parse(malformed) as StationFetchResult.Failure).error.type
        )

        val onlyUnknownGroup = """{"code":0,"msg":"success","data":{"soil_ch1":{"soilmoisture":{"value":"30","unit":"%"}}}}"""
        assertEquals(
            StationErrorType.EMPTY_DATA,
            (EcowittResponseParser.parse(onlyUnknownGroup) as StationFetchResult.Failure).error.type
        )
    }

    @Test
    fun leavesMissingSensorsNullInsteadOfInventingValues() {
        val onlyOutdoor = """
            {
              "code": 0,
              "data": {
                "outdoor": {
                  "temperature": {"time": "1768980454", "unit": "ºC", "value": "9.5"},
                  "humidity": {"time": "1768980454", "unit": "%", "value": "70"}
                }
              }
            }
        """.trimIndent()

        val obs = (EcowittResponseParser.parse(onlyOutdoor) as StationFetchResult.Success).observation
        assertEquals(9.5, obs.outdoorTempC!!, 0.001)
        assertNull(obs.indoorTempC)
        assertNull(obs.windSpeedKmH)
        assertNull(obs.rainDailyMm)
        assertNull(obs.uvIndex)
        assertNull(obs.solarRadiationWm2)
        assertNull(obs.pressureRelativeHpa)
    }

    @Test
    fun marksOldObservationAsStale() {
        val obs = (EcowittResponseParser.parse(sampleJson) as StationFetchResult.Success).observation
        val now = (observedAt + 20 * 60) * 1000L
        assertEquals(20, obs.ageMinutes(now))
        assertTrue(obs.isStale(now))
    }

    @Test
    fun credentialsValidateMacAndRedactSecretsInToString() {
        assertTrue(StationCredentials.isValidMac("AA:BB:CC:DD:EE:FF"))
        assertTrue(StationCredentials.isValidMac("aa:bb:cc:dd:ee:ff"))
        assertFalse(StationCredentials.isValidMac("AA:BB:CC:DD:EE"))
        assertFalse(StationCredentials.isValidMac("AA-BB-CC-DD-EE-FF"))
        assertFalse(StationCredentials.isValidMac("GG:BB:CC:DD:EE:FF"))
        assertEquals("AA:BB:CC:DD:EE:FF", StationCredentials.normalizeMac(" aa:bb:cc:dd:ee:ff "))

        val credentials = StationCredentials("APP_SECRET", "API_SECRET", "AA:BB:CC:DD:EE:FF")
        val text = credentials.toString()
        assertFalse(text.contains("APP_SECRET"))
        assertFalse(text.contains("API_SECRET"))
        assertTrue(text.contains("StationCredentials"))
    }
}
