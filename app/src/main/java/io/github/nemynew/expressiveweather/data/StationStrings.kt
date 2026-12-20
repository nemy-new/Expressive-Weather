package io.github.nemynew.expressiveweather.data

/**
 * Strings for the personal weather station feature.
 *
 * Kept out of [AppStrings] because that constructor is already close to the
 * JVM's 255-parameter method limit. New feature strings live here and fall back
 * to English until a translation is supplied.
 */
data class StationStrings(
    val title: String = "My station",
    val settingsSubtitle: String = "Personal weather station via the Ecowitt cloud",
    val sourceName: String = "Ecowitt / WSView Plus",
    val applicationKey: String = "Application Key",
    val apiKey: String = "API Key",
    val macAddress: String = "Station MAC address",
    val macHint: String = "AA:BB:CC:DD:EE:FF",
    val macInvalid: String = "Enter the MAC address as AA:BB:CC:DD:EE:FF",
    val showKeys: String = "Show keys",
    val hideKeys: String = "Hide keys",
    val refreshInterval: String = "Station refresh interval",
    val refreshIntervalSubtitle: String = "Never faster than the station uploads",
    val enabled: String = "Show my station",
    val enabledSubtitle: String = "Show station readings on Home and widgets",
    val testConnection: String = "Test connection",
    val testing: String = "Testing connection…",
    val testSuccess: String = "Connection successful",
    val save: String = "Save",
    val saved: String = "Station settings saved",
    val remove: String = "Remove station",
    val removeConfirm: String = "Remove the saved station keys?",
    val credentialsRequired: String = "Application Key, API Key and MAC are required",
    val errorInvalidCredentials: String = "The Application Key or API Key is invalid.",
    val errorInvalidApiKey: String = "The API Key is invalid.",
    val errorInvalidMac: String = "The MAC address is invalid.",
    val errorInvalidParameter: String = "Ecowitt rejected one of the request parameters.",
    val errorPermission: String = "This account is not allowed to read this station.",
    val errorNetwork: String = "Could not reach Ecowitt. Check your connection.",
    val errorTimeout: String = "The connection to Ecowitt timed out.",
    val errorEmpty: String = "The station returned no data. Check that it is online and uploading.",
    val errorRateLimited: String = "Ecowitt rate limit reached. Try again in a minute.",
    val errorServer: String = "Ecowitt is temporarily unavailable.",
    val errorParse: String = "The station response could not be read.",
    val errorUnknown: String = "Could not read the station data.",
    val notConfigured: String = "Add your station keys to see live readings.",
    val updatedJustNow: String = "Updated just now",
    val updatedAgo: (String) -> String = { age -> "Updated $age ago" },
    val stale: String = "Station data is stale",
    val label: String = "Station",
    val outdoor: String = "Outdoor",
    val indoor: String = "Indoor",
    val temperature: String = "Temperature",
    val feelsLike: String = "Feels like",
    val dewPoint: String = "Dew point",
    val humidity: String = "Humidity",
    val wind: String = "Wind",
    val windGust: String = "Gusts",
    val direction: String = "Direction",
    val pressure: String = "Pressure",
    val relativePressure: String = "Relative",
    val absolutePressure: String = "Absolute",
    val rain: String = "Rain",
    val rainRate: String = "Rain rate",
    val rainHourly: String = "Last hour",
    val rainDaily: String = "Today",
    val uv: String = "UV index",
    val solar: String = "Solar radiation",
    val lastObservation: String = "Last observation",
    val noData: String = "No station data yet",
    val refreshNow: String = "Refresh station",
    val sourceInfo: String = "Ecowitt Device Data API · data from your own station",
    val viewDetails: String = "View station details"
)

object StationStringsProvider {
    private val english = StationStrings()

    fun get(language: AppLanguage): StationStrings = when (language) {
        else -> english
    }
}
