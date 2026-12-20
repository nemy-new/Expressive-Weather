package io.github.nemynew.expressiveweather.data.station

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class StationSnapshot(
    val observation: StationObservation,
    val fetchedAtMillis: Long
)

/**
 * Single source of truth for the personal weather station.
 *
 * The UI only talks to this repository. It owns credential storage, caching,
 * throttling/backoff, stale detection and error mapping; the data source owns
 * the network call.
 */
class StationRepository private constructor(
    context: Context,
    private val dataSource: StationDataSource,
    private val credentialStore: StationCredentialStore,
    private val clock: () -> Long
) {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val mutex = Mutex()

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<StationUiState> = _state.asStateFlow()

    private var lastAttemptMillis: Long
        get() = prefs.getLong(KEY_LAST_ATTEMPT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_ATTEMPT, value).apply()

    private var nextAllowedFetchMillis: Long
        get() = prefs.getLong(KEY_NEXT_ALLOWED, 0L)
        set(value) = prefs.edit().putLong(KEY_NEXT_ALLOWED, value).apply()

    fun currentConfig(): StationConfig = StationConfig(
        sourceType = StationSourceType.fromId(prefs.getString(KEY_SOURCE_TYPE, null)),
        refreshIntervalMinutes = prefs.getInt(KEY_REFRESH_MINUTES, StationConfig.DEFAULT_REFRESH_MINUTES)
            .coerceAtLeast(StationConfig.MIN_REFRESH_MINUTES),
        enabled = prefs.getBoolean(KEY_ENABLED, true)
    )

    fun hasCredentials(): Boolean = credentialStore.hasCredentials()

    fun loadCredentials(): StationCredentials? = credentialStore.load()

    fun saveConfiguration(
        credentials: StationCredentials,
        refreshIntervalMinutes: Int,
        enabled: Boolean
    ) {
        credentialStore.save(credentials.copy(mac = StationCredentials.normalizeMac(credentials.mac)))
        prefs.edit()
            .putString(KEY_SOURCE_TYPE, dataSource.sourceType.id)
            .putInt(
                KEY_REFRESH_MINUTES,
                refreshIntervalMinutes.coerceAtLeast(StationConfig.MIN_REFRESH_MINUTES)
            )
            .putBoolean(KEY_ENABLED, enabled)
            .putLong(KEY_NEXT_ALLOWED, 0L)
            .apply()
        _state.update {
            it.copy(
                isConfigured = true,
                isEnabled = enabled,
                refreshIntervalMinutes = refreshIntervalMinutes.coerceAtLeast(StationConfig.MIN_REFRESH_MINUTES),
                nextRefreshAtMillis = null
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _state.update { it.copy(isEnabled = enabled) }
    }

    fun clearConfiguration() {
        credentialStore.clear()
        prefs.edit()
            .remove(KEY_SNAPSHOT)
            .remove(KEY_LAST_ATTEMPT)
            .remove(KEY_NEXT_ALLOWED)
            .apply()
        _state.value = StationUiState(isConfigured = false, isEnabled = false)
    }

    suspend fun testConnection(credentials: StationCredentials): StationFetchResult {
        if (!StationCredentials.isValidMac(credentials.mac)) {
            return StationFetchResult.Failure(StationError(StationErrorType.INVALID_MAC))
        }
        return try {
            dataSource.fetch(credentials, clock())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            StationFetchResult.Failure(StationError(StationErrorType.UNKNOWN))
        }
    }

    suspend fun refreshIfDue(force: Boolean = false): StationFetchResult? = mutex.withLock {
        val now = clock()
        val credentials = credentialStore.load()
        if (credentials == null) {
            _state.update { it.copy(isConfigured = false, isRefreshing = false) }
            return null
        }
        val config = currentConfig()
        if (!config.enabled) {
            _state.update { it.copy(isEnabled = false, isRefreshing = false) }
            return null
        }
        if (!force && now < nextAllowedFetchMillis) return null
        if (force && lastAttemptMillis > 0L && now - lastAttemptMillis < MIN_FORCE_GAP_MILLIS) return null

        _state.update {
            it.copy(
                isConfigured = true,
                isEnabled = true,
                refreshIntervalMinutes = config.refreshIntervalMinutes,
                isRefreshing = true,
                error = null
            )
        }

        val result = try {
            dataSource.fetch(credentials, now)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            StationFetchResult.Failure(StationError(StationErrorType.UNKNOWN))
        }

        lastAttemptMillis = now
        when (result) {
            is StationFetchResult.Success -> {
                val previousObservationTime = _state.value.observation?.observedAtEpochSeconds
                val unchanged = previousObservationTime == result.observation.observedAtEpochSeconds
                val intervalMillis = config.refreshIntervalMinutes * 60_000L
                val backoffMillis = if (unchanged) intervalMillis * 2L else intervalMillis
                val nextAt = now + backoffMillis.coerceAtLeast(60_000L)
                nextAllowedFetchMillis = nextAt
                saveSnapshot(result.observation, now)
                _state.update {
                    it.copy(
                        isConfigured = true,
                        isEnabled = true,
                        observation = result.observation,
                        isRefreshing = false,
                        error = null,
                        lastAttemptMillis = now,
                        nextRefreshAtMillis = nextAt,
                        isStale = result.observation.isStale(now)
                    )
                }
            }
            is StationFetchResult.Failure -> {
                val retryMillis = (result.error.retryAfterSeconds ?: (config.refreshIntervalMinutes * 60L))
                    .coerceAtLeast(60L) * 1000L
                val nextAt = now + retryMillis
                nextAllowedFetchMillis = nextAt
                _state.update {
                    it.copy(
                        isConfigured = true,
                        isEnabled = true,
                        isRefreshing = false,
                        error = result.error,
                        lastAttemptMillis = now,
                        nextRefreshAtMillis = nextAt,
                        isStale = it.observation?.isStale(now) ?: true
                    )
                }
            }
        }
        result
    }

    suspend fun refreshNow(): StationFetchResult? = refreshIfDue(force = true)

    fun reloadFromStorage() {
        _state.value = loadInitialState()
    }

    private fun loadInitialState(): StationUiState {
        val credentials = credentialStore.load()
        val config = currentConfig()
        val snapshot = readSnapshot()
        val now = clock()
        return StationUiState(
            isConfigured = credentials != null,
            isEnabled = config.enabled,
            refreshIntervalMinutes = config.refreshIntervalMinutes,
            observation = snapshot?.observation,
            isRefreshing = false,
            error = null,
            lastAttemptMillis = lastAttemptMillis.takeIf { it > 0L },
            nextRefreshAtMillis = nextAllowedFetchMillis.takeIf { it > 0L },
            isStale = snapshot?.observation?.isStale(now) ?: true
        )
    }

    private fun saveSnapshot(observation: StationObservation, fetchedAtMillis: Long) {
        try {
            val snapshot = StationSnapshot(observation, fetchedAtMillis)
            prefs.edit()
                .putString(KEY_SNAPSHOT, json.encodeToString(StationSnapshot.serializer(), snapshot))
                .apply()
        } catch (_: Exception) {
            // A failed cache write must not turn a successful fetch into an error.
        }
    }

    private fun readSnapshot(): StationSnapshot? {
        val raw = prefs.getString(KEY_SNAPSHOT, null) ?: return null
        return try {
            json.decodeFromString(StationSnapshot.serializer(), raw)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "expressive_weather_prefs"
        private const val KEY_SOURCE_TYPE = "station_source_type"
        private const val KEY_REFRESH_MINUTES = "station_refresh_minutes"
        private const val KEY_ENABLED = "station_enabled"
        private const val KEY_SNAPSHOT = "station_last_snapshot"
        private const val KEY_LAST_ATTEMPT = "station_last_attempt_millis"
        private const val KEY_NEXT_ALLOWED = "station_next_allowed_millis"
        private const val MIN_FORCE_GAP_MILLIS = 60_000L

        @Volatile
        private var instance: StationRepository? = null

        fun getInstance(context: Context): StationRepository {
            return instance ?: synchronized(this) {
                instance ?: StationRepository(
                    context = context.applicationContext,
                    dataSource = EcowittCloudDataSource(),
                    credentialStore = StationCredentialStore(context.applicationContext),
                    clock = System::currentTimeMillis
                ).also { instance = it }
            }
        }

        fun createForTests(
            context: Context,
            dataSource: StationDataSource,
            credentialStore: StationCredentialStore,
            clock: () -> Long
        ): StationRepository = StationRepository(context, dataSource, credentialStore, clock)
    }
}
