package io.github.nemynew.expressiveweather.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import io.github.nemynew.expressiveweather.BuildConfig
import io.github.nemynew.expressiveweather.util.LocaleUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/**
 * 高精度な現在地情報および詳細な地域名を取得するプロバイダー
 */
class CurrentLocationProvider(context: Context) {

    private val appContext: Context = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            hasLocationPermission()
        }
    }

    fun isBatteryOptimizationIgnored(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false
        } else {
            true
        }
    }

    companion object {
        private val GENERIC_SUBLOCALITY_REGEX = Regex(
            "^(ward|sector|block|phase|stage|zone|area|district|no\\.?|part)\\s*[0-9a-zA-Z-]*$",
            RegexOption.IGNORE_CASE
        )

        /**
         * Geocoder の住所要素から表示に最適な地名を生成する（#23 長大複合地名のはみ出し対策）
         * - 日本語地名（市＋区・区＋町等）は従来通り詳細結合を維持
         * - 海外の長大な「locality + subLocality」（例: "Thiruvananthapuram" + "Pallippuram"）は
         *   22文字を超える場合に主要な短い地名（独立した地区名 subLocality、無意味な番号区画なら locality）へ最適化
         */
        internal fun formatDetailedLocationName(
            admin: String,
            locality: String,
            subLocality: String,
            thoroughfare: String,
            fallback: String = "現在地"
        ): String {
            val cleanAdmin = admin.trim()
            val cleanLocality = locality.trim()
            val cleanSub = subLocality.trim()
            val cleanThoroughfare = thoroughfare.trim()

            // 日本語地名は既存の「市区」「区町」結合をそのまま維持
            if (cleanLocality.endsWith("市") && cleanSub.endsWith("区")) {
                return "$cleanLocality $cleanSub"
            }
            if (cleanLocality.endsWith("区") && cleanSub.isNotBlank() && !cleanSub.endsWith("市")) {
                return "$cleanLocality $cleanSub"
            }

            if (cleanLocality.isNotBlank() && cleanSub.isNotBlank() && !cleanSub.endsWith("市")) {
                if (cleanLocality.equals(cleanSub, ignoreCase = true)) return cleanLocality
                if (cleanLocality.contains(cleanSub, ignoreCase = true)) return cleanLocality
                if (cleanSub.contains(cleanLocality, ignoreCase = true)) return cleanSub

                val combined = "$cleanLocality $cleanSub"
                val isJapaneseLike = cleanLocality.any { it in '\u3040'..'\u30FF' || it in '\u4E00'..'\u9FFF' }
                if (isJapaneseLike || combined.length <= 22) {
                    return combined
                }
                // 海外の長大複合地名（例: Thiruvananthapuram + Pallippuram -> Pallippuram）
                val isMeaningfulSub = cleanSub.length >= 3 &&
                    !cleanSub.all { it.isDigit() || it == '-' || it == ' ' } &&
                    !GENERIC_SUBLOCALITY_REGEX.matches(cleanSub)
                return if (isMeaningfulSub && cleanSub.length <= 22) cleanSub else cleanLocality
            }

            return when {
                cleanLocality.isNotBlank() -> cleanLocality
                cleanSub.isNotBlank() -> cleanSub
                cleanAdmin.isNotBlank() && cleanThoroughfare.isNotBlank() -> {
                    val combined = "$cleanAdmin $cleanThoroughfare"
                    if (combined.length <= 22) combined else cleanAdmin
                }
                cleanAdmin.isNotBlank() -> cleanAdmin
                else -> fallback
            }
        }

        @SuppressLint("BatteryLife")
        fun requestIgnoreBatteryOptimizations(context: Context) {
            if (!BuildConfig.ALLOW_BATTERY_OPTIMIZATION_REQUEST_DIALOG) {
                openAppLocationSettings(context)
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    val intent = android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = android.net.Uri.parse("package:${context.packageName}")
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    try {
                        val fallback = android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(fallback)
                    } catch (_: Exception) {}
                }
            }
        }

        fun openAppLocationSettings(context: Context) {
            try {
                val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {}
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(forceFresh: Boolean = false): Location? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission() || locationManager == null) return@withContext null

        val lastGps = try { locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) } catch (_: Exception) { null }
        val lastNetwork = try { locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) } catch (_: Exception) { null }
        val lastPassive = try { locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER) } catch (_: Exception) { null }
        val allKnown = listOfNotNull(lastGps, lastNetwork, lastPassive)
        val freshestKnown = allKnown.maxByOrNull { it.time }
        val bestLastKnown = allKnown
            .filter { (System.currentTimeMillis() - it.time) < 180_000L }
            .minByOrNull { it.accuracy } ?: freshestKnown

        if (!forceFresh && freshestKnown != null && (System.currentTimeMillis() - freshestKnown.time) < 3_000L) {
            return@withContext freshestKnown
        }

        val candidateProviders = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                    candidateProviders.add(LocationManager.FUSED_PROVIDER)
                }
            } catch (_: Exception) {}
        }
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                candidateProviders.add(LocationManager.GPS_PROVIDER)
            }
        } catch (_: Exception) {}
        try {
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                candidateProviders.add(LocationManager.NETWORK_PROVIDER)
            }
        } catch (_: Exception) {}

        if (candidateProviders.isNotEmpty()) {
            val freshLocation = withTimeoutOrNull(2000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    // プロバイダ毎に個別の CancellationSignal を生成し、1件取得またはタイムアウト時に全プロバイダを確実にキャンセルする
                    @Suppress("DEPRECATION")
                    val signals = candidateProviders.map { androidx.core.os.CancellationSignal() }
                    fun cancelAllSignals() {
                        signals.forEach { sig ->
                            try { sig.cancel() } catch (_: Exception) {}
                        }
                    }
                    cont.invokeOnCancellation { cancelAllSignals() }
                    val returned = AtomicBoolean(false)
                    val remaining = AtomicInteger(candidateProviders.size)

                    candidateProviders.forEachIndexed { idx, provider ->
                        val signal = signals[idx]
                        try {
                            @Suppress("DEPRECATION")
                            LocationManagerCompat.getCurrentLocation(
                                locationManager,
                                provider,
                                signal,
                                ContextCompat.getMainExecutor(appContext)
                            ) { location ->
                                if (location != null && returned.compareAndSet(false, true)) {
                                    cancelAllSignals()
                                    if (cont.isActive) cont.resume(location)
                                } else if (remaining.decrementAndGet() == 0 && returned.compareAndSet(false, true)) {
                                    cancelAllSignals()
                                    if (cont.isActive) cont.resume(null)
                                }
                            }
                        } catch (_: Exception) {
                            if (remaining.decrementAndGet() == 0 && returned.compareAndSet(false, true)) {
                                cancelAllSignals()
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    }
                }
            }
            if (freshLocation != null) {
                return@withContext freshLocation
            }
        }

        bestLastKnown ?: allKnown.maxByOrNull { it.time }
    }

    private fun resolveUpdateProviders(): List<String> {
        val lm = locationManager ?: return emptyList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                    return listOf(LocationManager.FUSED_PROVIDER)
                }
            } catch (_: Exception) {}
        }
        val providers = mutableListOf<String>()
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) providers.add(LocationManager.GPS_PROVIDER)
        } catch (_: Exception) {}
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) providers.add(LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) {}
        try {
            if (providers.isEmpty() && lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                providers.add(LocationManager.PASSIVE_PROVIDER)
            }
        } catch (_: Exception) {}
        return providers
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates(
        minTime: Long = 5_000L,
        minDistance: Float = 30f,
        onLocationChanged: (Location) -> Unit
    ): () -> Unit {
        if (!hasLocationPermission() || locationManager == null) return {}

        val listener = android.location.LocationListener { location ->
            onLocationChanged(location)
        }

        for (provider in resolveUpdateProviders()) {
            try {
                locationManager.requestLocationUpdates(
                    provider,
                    minTime,
                    minDistance,
                    listener,
                    appContext.mainLooper
                )
            } catch (_: Exception) {}
        }

        return {
            try {
                locationManager.removeUpdates(listener)
            } catch (_: Exception) {}
        }
    }

    @SuppressLint("MissingPermission")
    fun registerBackgroundLocationUpdates(
        pendingIntent: android.app.PendingIntent,
        minTime: Long = 5 * 60 * 1000L,
        minDistance: Float = 250f
    ) {
        if (!hasLocationPermission() || !hasBackgroundLocationPermission() || locationManager == null) return

        for (provider in resolveUpdateProviders()) {
            try {
                locationManager.requestLocationUpdates(
                    provider,
                    minTime,
                    minDistance,
                    pendingIntent
                )
            } catch (_: Exception) {}
        }
    }

    @SuppressLint("MissingPermission")
    fun unregisterBackgroundLocationUpdates(pendingIntent: android.app.PendingIntent) {
        if (locationManager == null) return
        try {
            locationManager.removeUpdates(pendingIntent)
        } catch (_: Exception) {}
    }

    suspend fun resolveCity(location: Location): City = withContext(Dispatchers.IO) {
        val lat = location.latitude
        val lon = location.longitude
        val inJapan = isLocationOrCountryInJapan(null, lat, lon)
        val savedLanguage = LocaleUtils.getSavedLanguage(appContext)
        val primaryLocale = when (savedLanguage) {
            AppLanguage.JAPANESE -> Locale.JAPAN
            AppLanguage.KOREAN -> Locale.KOREA
            AppLanguage.SIMPLIFIED_CHINESE -> Locale.SIMPLIFIED_CHINESE
            AppLanguage.TRADITIONAL_CHINESE -> Locale.TRADITIONAL_CHINESE
            AppLanguage.ENGLISH -> Locale.US
            AppLanguage.SPANISH -> Locale("es", "ES")
            AppLanguage.FRENCH -> Locale.FRANCE
            AppLanguage.PORTUGUESE -> Locale("pt", "BR")
            AppLanguage.RUSSIAN -> Locale("ru", "RU")
            AppLanguage.VIETNAMESE -> Locale.forLanguageTag("vi-VN")
            AppLanguage.ITALIAN -> Locale.ITALY
        }
        val fallbackCurrentName = when (savedLanguage) {
            AppLanguage.JAPANESE -> "現在地"
            AppLanguage.KOREAN -> "현재 위치"
            AppLanguage.SIMPLIFIED_CHINESE -> "当前位置"
            AppLanguage.TRADITIONAL_CHINESE -> "目前位置"
            AppLanguage.ENGLISH -> "Current Location"
            AppLanguage.SPANISH -> "Ubicación actual"
            AppLanguage.FRENCH -> "Position actuelle"
            AppLanguage.PORTUGUESE -> "Localização atual"
            AppLanguage.RUSSIAN -> "Текущее местоположение"
            AppLanguage.VIETNAMESE -> "Vị trí hiện tại"
            AppLanguage.ITALIAN -> "Posizione attuale"
        }

        var displayName = ""
        var englishName = ""
        var country = if (inJapan) {
            when (savedLanguage) {
                AppLanguage.JAPANESE, AppLanguage.SIMPLIFIED_CHINESE, AppLanguage.TRADITIONAL_CHINESE -> "日本"
                AppLanguage.KOREAN -> "일본"
                AppLanguage.ENGLISH -> "Japan"
                AppLanguage.SPANISH -> "Japón"
                AppLanguage.FRENCH -> "Japon"
                AppLanguage.PORTUGUESE -> "Japão"
                AppLanguage.RUSSIAN -> "Япония"
                AppLanguage.VIETNAMESE -> "Nhật Bản"
                AppLanguage.ITALIAN -> "Giappone"
            }
        } else ""

        try {
            coroutineScope {
                val primaryDeferred = async {
                    withTimeoutOrNull(2000L) {
                        val primaryGeocoder = Geocoder(appContext, primaryLocale)
                        reverseGeocodeSingle(primaryGeocoder, lat, lon)
                    }
                }
                val enDeferred = async {
                    withTimeoutOrNull(1500L) {
                        val enGeocoder = Geocoder(appContext, Locale.US)
                        reverseGeocodeSingle(enGeocoder, lat, lon)
                    }
                }

                primaryDeferred.await()?.let { addr ->
                    displayName = resolveDetailedName(addr, fallbackCurrentName)
                    country = addr.countryName ?: addr.adminArea ?: country
                }

                enDeferred.await()?.let { addr ->
                    englishName = resolveDetailedName(addr, "Current Location")
                    if (country.isBlank()) {
                        country = addr.countryName ?: addr.adminArea ?: ""
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Geocoder 失敗時はフォールバック
        }

        if (inJapan && (displayName.isBlank() || displayName == fallbackCurrentName || displayName == "現在地")) {
            val jmaInfo = JmaAreaResolver.resolve(lat, lon)
            displayName = jmaInfo.stationName.ifBlank { jmaInfo.officeName }
            if (englishName.isBlank() || englishName == "Current Location") {
                englishName = displayName
            }
        }

        if (englishName.isBlank() || englishName == "Current Location") {
            englishName = if (displayName.isNotBlank() && displayName != fallbackCurrentName && displayName != "現在地") displayName else "Current Location"
        }

        if (displayName.isBlank()) {
            displayName = fallbackCurrentName
        }

        val resolved = City(
            id = "current",
            name = displayName,
            nameEn = englishName,
            country = country,
            latitude = lat,
            longitude = lon,
            isFavorite = false
        )
        WeatherRepository.setLastResolvedLocationCity(appContext, resolved)
        resolved
    }

    private suspend fun reverseGeocodeSingle(
        geocoder: Geocoder,
        lat: Double,
        lon: Double
    ): android.location.Address? {
        if (!Geocoder.isPresent()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(
                    lat,
                    lon,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                )
            }
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
        }
    }

    private fun resolveDetailedName(addr: android.location.Address, fallback: String = "現在地"): String {
        return formatDetailedLocationName(
            admin = addr.adminArea?.trim().orEmpty(),
            locality = addr.locality?.trim().orEmpty(),
            subLocality = addr.subLocality?.trim().orEmpty(),
            thoroughfare = addr.thoroughfare?.trim().orEmpty(),
            fallback = fallback
        )
    }
}
