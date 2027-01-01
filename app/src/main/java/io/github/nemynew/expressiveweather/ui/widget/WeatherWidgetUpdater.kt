package io.github.nemynew.expressiveweather.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.util.DisplayMetrics
import android.util.Log
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import io.github.nemynew.expressiveweather.MainActivity
import io.github.nemynew.expressiveweather.R
import io.github.nemynew.expressiveweather.data.AirQuality
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.CurrentLocationProvider
import io.github.nemynew.expressiveweather.data.DailyForecast
import io.github.nemynew.expressiveweather.data.HourlyForecast
import io.github.nemynew.expressiveweather.data.SunSchedule
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherCondition
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WeatherRepository
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.data.getLocalizedLabel
import io.github.nemynew.expressiveweather.data.localizedName
import io.github.nemynew.expressiveweather.data.local.LocationKeyNormalizer
import io.github.nemynew.expressiveweather.data.local.WeatherDatabase
import io.github.nemynew.expressiveweather.ui.components.WeatherIconHelper
import io.github.nemynew.expressiveweather.ui.screens.RadarDetailActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 全ホーム画面ウィジェットの状態同期・RemoteViews 生成・OS 反映を一元管理するアップデータ
 */
object WeatherWidgetUpdater {
    private const val TAG = "WeatherWidgetUpdater"
    private const val PREVIEW_LAYOUT_VERSION = 5
    private val asyncScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val previewUpdateMutex = Mutex()

    /**
     * Material Shape 以外の全ホーム画面ウィジェットで統一する Google Sans Flex タイポグラフィ定義
     */
    internal object WidgetTypography {
        const val HERO_TEMP_SIZE_SP = 44f
        const val COMPACT_TEMP_SIZE_SP = 32f
        const val INLINE_HEADER_TEMP_SIZE_SP = 22f
        const val TEMP_WEIGHT = 600

        const val CITY_NAME_SIZE_SP = 15f
        const val CITY_NAME_WEIGHT = 600

        const val SECONDARY_TEXT_SIZE_SP = 13f
        const val SECONDARY_TEXT_WEIGHT = 500

        const val META_TEXT_SIZE_SP = 11f
        const val META_TEXT_WEIGHT = 500
        const val META_ACTIVE_WEIGHT = 600

        const val HOURLY_POP_SIZE_SP = 10f
        const val HOURLY_POP_WEIGHT = 500
        const val HOURLY_TEMP_SIZE_SP = 13.5f
        const val HOURLY_TEMP_WEIGHT = 600

        const val DAILY_TEXT_SIZE_SP = 13f
        const val DAILY_LABEL_WEIGHT = 500
        const val DAILY_MAX_WEIGHT = 600

        const val ALERT_TEXT_SIZE_SP = 11.5f
        const val ALERT_TEXT_WEIGHT = 600

        const val CLOCK_TIME_SIZE_SP = 60f
        const val CLOCK_TIME_COMPACT_SIZE_SP = 36f
        const val CLOCK_TIME_WEIGHT = 600
        const val CLOCK_DATE_SIZE_SP = 21f
        const val CLOCK_DATE_COMPACT_SIZE_SP = 13.5f
        const val CLOCK_DATE_WEIGHT = 500
    }

    data class ActiveWidgetEntry(
        val appWidgetId: Int,
        val defaultTier: WidgetSizeTier,
        val providerComponent: ComponentName,
        val isShapeWidget: Boolean = false,
        val isRadarWidget: Boolean = false,
        val isClockWidget: Boolean = false
    )

    private data class ProviderSpec(
        val clazz: Class<*>,
        val tier: WidgetSizeTier,
        val isShape: Boolean = false,
        val isRadar: Boolean = false,
        val isClock: Boolean = false
    )

    fun getActiveWidgets(context: Context): List<ActiveWidgetEntry> {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return emptyList()
        val providers = listOf(
            ProviderSpec(WeatherWidgetCompactProvider::class.java, WidgetSizeTier.COMPACT),
            ProviderSpec(WeatherWidgetMediumProvider::class.java, WidgetSizeTier.MEDIUM),
            ProviderSpec(WeatherWidgetLargeProvider::class.java, WidgetSizeTier.LARGE),
            ProviderSpec(WeatherWidgetWeeklyProvider::class.java, WidgetSizeTier.WEEKLY),
            ProviderSpec(WeatherWidgetShapeProvider::class.java, WidgetSizeTier.COMPACT, isShape = true),
            ProviderSpec(WeatherWidgetRadarProvider::class.java, WidgetSizeTier.MEDIUM, isRadar = true),
            ProviderSpec(WeatherWidgetClockProvider::class.java, WidgetSizeTier.MEDIUM, isClock = true)
        )
        return buildList {
            for (spec in providers) {
                val component = ComponentName(appCtx, spec.clazz)
                val ids = try {
                    manager.getAppWidgetIds(component)
                } catch (_: Exception) {
                    IntArray(0)
                }
                ids.forEach { id ->
                    add(
                        ActiveWidgetEntry(
                            appWidgetId = id,
                            defaultTier = spec.tier,
                            providerComponent = component,
                            isShapeWidget = spec.isShape,
                            isRadarWidget = spec.isRadar,
                            isClockWidget = spec.isClock
                        )
                    )
                }
            }
        }
    }

    fun getActiveClockWidgetIds(context: Context): IntArray {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return IntArray(0)
        return try {
            manager.getAppWidgetIds(ComponentName(appCtx, WeatherWidgetClockProvider::class.java))
        } catch (_: Exception) {
            IntArray(0)
        }
    }

    internal fun formatClockDateText(language: AppLanguage, now: java.util.Date = java.util.Date()): String {
        return try {
            val dateLocale = java.util.Locale.forLanguageTag(language.code)
            java.text.SimpleDateFormat(resolveClockDatePattern(language), dateLocale).format(now)
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * アプリ内で LocaleManager.applicationLocales や Locale.setDefault(...) が上書きされていても影響を受けない、
     * OS / ランチャー側の実システムロケールを取得する。
     */
    internal fun resolveOsSystemLocale(context: Context? = null): java.util.Locale {
        if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sysLocales = runCatching {
                context.getSystemService(android.app.LocaleManager::class.java)?.systemLocales
            }.getOrNull()
            if (sysLocales != null && !sysLocales.isEmpty) {
                return sysLocales[0]
            }
        }
        return runCatching {
            val locales = android.content.res.Resources.getSystem().configuration.locales
            if (!locales.isEmpty) locales[0] else java.util.Locale.getDefault()
        }.getOrElse { java.util.Locale.getDefault() }
    }

    internal fun isAppLanguageMatchingSystemLocale(
        language: AppLanguage,
        systemLocale: java.util.Locale = resolveOsSystemLocale()
    ): Boolean {
        val sysLang = systemLocale.language.lowercase(java.util.Locale.US)
        val sysScript = systemLocale.script
        val sysCountry = systemLocale.country.uppercase(java.util.Locale.US)
        return when (language) {
            AppLanguage.JAPANESE -> sysLang == "ja"
            AppLanguage.KOREAN -> sysLang == "ko"
            AppLanguage.ENGLISH -> sysLang == "en"
            AppLanguage.SPANISH -> sysLang == "es"
            AppLanguage.FRENCH -> sysLang == "fr"
            AppLanguage.PORTUGUESE -> sysLang == "pt"
            AppLanguage.RUSSIAN -> sysLang == "ru"
            AppLanguage.VIETNAMESE -> sysLang == "vi"
            AppLanguage.ITALIAN -> sysLang == "it"
            AppLanguage.SIMPLIFIED_CHINESE ->
                sysLang == "zh" && (sysScript.equals("Hans", ignoreCase = true) ||
                    (sysScript.isEmpty() && sysCountry !in setOf("TW", "HK", "MO")))
            AppLanguage.TRADITIONAL_CHINESE ->
                sysLang == "zh" && (sysScript.equals("Hant", ignoreCase = true) ||
                    sysCountry in setOf("TW", "HK", "MO"))
        }
    }

    /**
     * ネイティブ TextClock に渡す日付フォーマット文字列を解決する。
     * - アプリ言語と端末ロケールが一致する場合：日付パターンをそのまま渡し、0時ちょうどにランチャー側で自動更新させる。
     * - アプリ言語と端末ロケールが異なる場合：アプリ言語で整形した日付をシングルクォートエスケープ済みリテラルとして渡す
     *   （時刻 TextClock 自体は常にランチャー直結で毎分リアルタイム更新される）。
     */
    internal fun resolveClockDateTextClockFormat(
        language: AppLanguage,
        systemLocale: java.util.Locale = resolveOsSystemLocale(),
        now: java.util.Date = java.util.Date()
    ): String {
        if (isAppLanguageMatchingSystemLocale(language, systemLocale)) {
            return resolveClockDatePattern(language)
        }
        val literal = formatClockDateText(language, now)
        if (literal.isBlank()) return resolveClockDatePattern(language)
        return "'${literal.replace("'", "''")}'"
    }

    internal fun computeClockTextSizesSp(
        isCompact: Boolean,
        targetWidthDp: Float
    ): Pair<Float, Float> {
        val effectiveW = if (targetWidthDp > 0f) targetWidthDp else 310f
        if (isCompact) {
            val scale = (effectiveW / 270f).coerceIn(0.72f, 1.0f)
            val dateSp = (WidgetTypography.CLOCK_DATE_COMPACT_SIZE_SP * scale).coerceIn(10.5f, WidgetTypography.CLOCK_DATE_COMPACT_SIZE_SP)
            val timeSp = (WidgetTypography.CLOCK_TIME_COMPACT_SIZE_SP * scale).coerceIn(24f, WidgetTypography.CLOCK_TIME_COMPACT_SIZE_SP)
            return dateSp to timeSp
        }
        val scale = (effectiveW / 280f).coerceIn(0.68f, 1.0f)
        val dateSp = (WidgetTypography.CLOCK_DATE_SIZE_SP * scale).coerceIn(14f, WidgetTypography.CLOCK_DATE_SIZE_SP)
        val timeSp = (WidgetTypography.CLOCK_TIME_SIZE_SP * scale).coerceIn(38f, WidgetTypography.CLOCK_TIME_SIZE_SP)
        return dateSp to timeSp
    }

    internal fun formatClockTempWithUnit(tempText: String, unit: TemperatureUnit): String {
        val clean = tempText.trim()
        if (clean.isBlank() || clean == "--°") return "--°"
        return if (clean.endsWith("°")) {
            "$clean${if (unit == TemperatureUnit.FAHRENHEIT) "F" else "C"}"
        } else {
            clean
        }
    }

    internal fun formatClockTimeText(context: Context, now: java.util.Date = java.util.Date()): String {
        val is24Hour = try {
            android.text.format.DateFormat.is24HourFormat(context)
        } catch (_: Exception) {
            true
        }
        val pattern = if (is24Hour) "HH:mm" else "h:mm"
        return java.text.SimpleDateFormat(pattern, java.util.Locale.US).format(now)
    }

    private fun bindNativeTextClock(
        context: Context,
        views: RemoteViews,
        isCompact: Boolean,
        targetWidthDp: Float,
        language: AppLanguage,
        primaryTextColor: Int,
        secondaryTextColor: Int
    ) {
        val (dateSp, timeSp) = computeClockTextSizesSp(isCompact, targetWidthDp)
        val dateFormat = resolveClockDateTextClockFormat(language, resolveOsSystemLocale(context))
        views.setViewVisibility(R.id.widget_clock_date, View.VISIBLE)
        views.setViewVisibility(R.id.widget_clock_time, View.VISIBLE)
        views.setViewVisibility(R.id.widget_clock_date_bitmap, View.GONE)
        views.setViewVisibility(R.id.widget_clock_time_bitmap, View.GONE)

        views.setCharSequence(R.id.widget_clock_date, "setFormat24Hour", dateFormat)
        views.setCharSequence(R.id.widget_clock_date, "setFormat12Hour", dateFormat)
        views.setTextColor(R.id.widget_clock_date, secondaryTextColor)
        views.setTextViewTextSize(R.id.widget_clock_date, TypedValue.COMPLEX_UNIT_SP, dateSp)

        views.setCharSequence(R.id.widget_clock_time, "setFormat24Hour", "HH:mm")
        views.setCharSequence(R.id.widget_clock_time, "setFormat12Hour", "h:mm")
        views.setTextColor(R.id.widget_clock_time, primaryTextColor)
        views.setTextViewTextSize(R.id.widget_clock_time, TypedValue.COMPLEX_UNIT_SP, timeSp)
    }

    private fun bindBitmapClock(
        context: Context,
        views: RemoteViews,
        isCompact: Boolean,
        targetWidthDp: Float,
        language: AppLanguage,
        primaryTextColor: Int,
        secondaryTextColor: Int,
        softShadow: Boolean
    ) {
        val now = java.util.Date()
        val timeText = formatClockTimeText(context, now)
        val dateText = formatClockDateText(language, now)
        val effectiveW = if (targetWidthDp > 0f) targetWidthDp else 296f
        val clockColBudgetDp = if (isCompact) {
            ((effectiveW - 36f) * 0.52f).coerceIn(104f, 185f)
        } else {
            ((effectiveW - 32f) * 0.72f).coerceIn(165f, 270f)
        }

        views.setViewVisibility(R.id.widget_clock_date, View.GONE)
        views.setViewVisibility(R.id.widget_clock_time, View.GONE)
        views.setViewVisibility(R.id.widget_clock_date_bitmap, View.VISIBLE)
        views.setViewVisibility(R.id.widget_clock_time_bitmap, View.VISIBLE)

        views.setImageViewBitmap(
            R.id.widget_clock_date_bitmap,
            WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                context = context,
                text = dateText,
                textSizeSp = if (isCompact) WidgetTypography.CLOCK_DATE_COMPACT_SIZE_SP else WidgetTypography.CLOCK_DATE_SIZE_SP,
                colorArgb = secondaryTextColor,
                fontWeight = WidgetTypography.CLOCK_DATE_WEIGHT,
                roundness = 100,
                maxWidthDp = clockColBudgetDp,
                softShadow = softShadow,
                autoFitMinTextSizeSp = if (isCompact) 10.5f else 14f
            )
        )
        views.setImageViewBitmap(
            R.id.widget_clock_time_bitmap,
            WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                context = context,
                text = timeText,
                textSizeSp = if (isCompact) WidgetTypography.CLOCK_TIME_COMPACT_SIZE_SP else WidgetTypography.CLOCK_TIME_SIZE_SP,
                colorArgb = primaryTextColor,
                fontWeight = WidgetTypography.CLOCK_TIME_WEIGHT,
                roundness = 100,
                letterSpacing = -0.02f,
                maxWidthDp = clockColBudgetDp,
                densityDpi = android.util.DisplayMetrics.DENSITY_420,
                softShadow = softShadow,
                autoFitMinTextSizeSp = if (isCompact) 24f else 36f
            )
        )
    }

    fun updateBitmapClockWidgetsAsync(context: Context) {
        val appCtx = context.applicationContext
        asyncScope.launch {
            try {
                updateBitmapClockWidgets(appCtx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "updateBitmapClockWidgetsAsync failed: ${e.message}")
            }
        }
    }

    suspend fun updateBitmapClockWidgets(context: Context) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val targets = getActiveWidgets(appCtx).filter { entry ->
            entry.isClockWidget &&
                WidgetPreferences.getConfig(appCtx, entry.appWidgetId, WidgetStyle.MATERIAL_YOU).useGoogleSansClockFont
        }
        if (targets.isEmpty()) return@withContext
        updateWidgetsFromCache(
            context = appCtx,
            targets = targets,
            refreshingIds = emptySet(),
            allowEnqueueRefresh = false
        )
    }

    fun updateAllFromCacheAsync(context: Context) {
        val appCtx = context.applicationContext
        asyncScope.launch {
            try {
                updateAllFromCache(appCtx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "updateAllFromCacheAsync failed: ${e.message}")
            }
        }
    }

    internal fun isCompactClockSize(widthDp: Float, heightDp: Float): Boolean {
        return heightDp in 1f..104f || (widthDp > 0f && heightDp > 0f && widthDp >= heightDp * 3.1f)
    }

    internal fun resolveClockDatePattern(language: AppLanguage): String = when (language) {
        AppLanguage.JAPANESE -> "M月d日(E)"
        AppLanguage.KOREAN -> "M월 d일 (E)"
        AppLanguage.SIMPLIFIED_CHINESE -> "M月d日 E"
        AppLanguage.TRADITIONAL_CHINESE -> "M月d日 E"
        AppLanguage.ENGLISH -> "EEE, MMM d"
        AppLanguage.SPANISH -> "EEE, d MMM"
        AppLanguage.FRENCH -> "EEE d MMM"
        AppLanguage.PORTUGUESE -> "EEE, d 'de' MMM"
        AppLanguage.RUSSIAN -> "EEE, d MMM"
        AppLanguage.VIETNAMESE -> "EEE, d MMM"
        AppLanguage.ITALIAN -> "EEE d MMM"
    }

    internal fun isTallRadarSize(widthDp: Float, heightDp: Float): Boolean {
        return heightDp >= 210f && (widthDp <= 0f || heightDp >= widthDp * 0.72f)
    }

    internal fun resolveRadarSizeNeeds(
        reportedSizes: List<SizeF>,
        minWidthDp: Float,
        maxHeightDp: Float
    ): Pair<Boolean, Boolean> {
        return if (reportedSizes.isNotEmpty()) {
            val needMedium = reportedSizes.any { !isTallRadarSize(it.width, it.height) }
            val needTall = reportedSizes.any { isTallRadarSize(it.width, it.height) }
            needMedium to needTall
        } else {
            val isTall = isTallRadarSize(minWidthDp, maxHeightDp)
            true to isTall
        }
    }

    private fun getReportedWidgetSizes(options: android.os.Bundle): List<SizeF> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return emptyList()
        @Suppress("DEPRECATION")
        val reported: ArrayList<SizeF>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        } else {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }
        return reported ?: emptyList()
    }

    private fun resolveRadarSizeNeedsForWidget(
        manager: AppWidgetManager?,
        appWidgetId: Int
    ): Pair<Boolean, Boolean> {
        if (manager == null) return true to false
        val opts = manager.getAppWidgetOptions(appWidgetId)
        val reported = getReportedWidgetSizes(opts)
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
        val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
        return resolveRadarSizeNeeds(reported, minW, maxH)
    }

    fun updateWidgetAsync(
        context: Context,
        appWidgetId: Int,
        fetchIfMissing: Boolean = false
    ) {
        val appCtx = context.applicationContext
        asyncScope.launch {
            try {
                val entry = getActiveWidgets(appCtx).firstOrNull { it.appWidgetId == appWidgetId }
                val defaultTier = entry?.defaultTier ?: WidgetSizeTier.MEDIUM
                val isShape = entry?.isShapeWidget == true
                val isRadar = entry?.isRadarWidget == true
                updateWidgetsFromCache(
                    appCtx,
                    listOf(
                        entry ?: ActiveWidgetEntry(
                            appWidgetId = appWidgetId,
                            defaultTier = defaultTier,
                            providerComponent = ComponentName(appCtx, WeatherWidgetMediumProvider::class.java),
                            isShapeWidget = isShape,
                            isRadarWidget = isRadar
                        )
                    ),
                    refreshingIds = emptySet(),
                    allowEnqueueRefresh = !fetchIfMissing
                )
                if (fetchIfMissing) {
                    val repo = createRepository(appCtx)
                    val config = WidgetPreferences.getConfig(appCtx, appWidgetId, WidgetStyle.MATERIAL_YOU)
                    val currentCity = repo.resolveFallbackCurrentCity()
                    val targetCity = WidgetUiModelBuilder.resolveTargetCity(config, currentCity, repo.defaultCity)
                    val isSystemDark = (appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                    val missingWeather = repo.getCachedWeatherOrNull(targetCity) == null
                    val missingRadar = if (isRadar) {
                        val (needMedium, needTall) = resolveRadarSizeNeedsForWidget(
                            AppWidgetManager.getInstance(appCtx),
                            appWidgetId
                        )
                        (needMedium && !WidgetRadarMapRenderer.hasCachedComposite(appCtx, targetCity, isSystemDark, 300, 240)) ||
                            (needTall && !WidgetRadarMapRenderer.hasCachedComposite(appCtx, targetCity, isSystemDark, 420, 220))
                    } else false
                    if (missingWeather || missingRadar) {
                        WidgetRefreshWorker.enqueueRefresh(appCtx, appWidgetId)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "updateWidgetAsync failed for $appWidgetId: ${e.message}")
            }
        }
    }

    suspend fun updateProviderWidgetsFromCache(
        context: Context,
        providerComponent: ComponentName
    ) = withContext(Dispatchers.IO) {
        val entries = getActiveWidgets(context).filter { it.providerComponent == providerComponent }
        if (entries.isEmpty()) return@withContext
        updateWidgetsFromCache(
            context = context,
            targets = entries,
            refreshingIds = emptySet(),
            allowEnqueueRefresh = false
        )
    }

    suspend fun updateSingleWidgetFromCache(
        context: Context,
        appWidgetId: Int,
        fetchIfMissing: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val entry = getActiveWidgets(appCtx).firstOrNull { it.appWidgetId == appWidgetId }
        val defaultTier = entry?.defaultTier ?: WidgetSizeTier.MEDIUM
        val isShape = entry?.isShapeWidget == true
        val isRadar = entry?.isRadarWidget == true
        updateWidgetsFromCache(
            appCtx,
            listOf(
                entry ?: ActiveWidgetEntry(
                    appWidgetId = appWidgetId,
                    defaultTier = defaultTier,
                    providerComponent = ComponentName(appCtx, WeatherWidgetMediumProvider::class.java),
                    isShapeWidget = isShape,
                    isRadarWidget = isRadar
                )
            ),
            refreshingIds = emptySet(),
            allowEnqueueRefresh = !fetchIfMissing
        )
        if (fetchIfMissing) {
            val repo = createRepository(appCtx)
            val config = WidgetPreferences.getConfig(appCtx, appWidgetId, WidgetStyle.MATERIAL_YOU)
            val currentCity = repo.resolveFallbackCurrentCity()
            val targetCity = WidgetUiModelBuilder.resolveTargetCity(config, currentCity, repo.defaultCity)
            val isSystemDark = (appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val missingWeather = repo.getCachedWeatherOrNull(targetCity) == null
            val missingRadar = if (isRadar) {
                val (needMedium, needTall) = resolveRadarSizeNeedsForWidget(
                    AppWidgetManager.getInstance(appCtx),
                    appWidgetId
                )
                (needMedium && !WidgetRadarMapRenderer.hasCachedComposite(appCtx, targetCity, isSystemDark, 300, 240)) ||
                    (needTall && !WidgetRadarMapRenderer.hasCachedComposite(appCtx, targetCity, isSystemDark, 420, 220))
            } else false
            if (missingWeather || missingRadar) {
                WidgetRefreshWorker.enqueueRefresh(appCtx, appWidgetId)
            }
        }
    }

    suspend fun updateAllFromCache(
        context: Context,
        refreshingIds: Set<Int> = emptySet(),
        allowEnqueueRefresh: Boolean = true
    ) = withContext(Dispatchers.IO) {
        // ウィジェット未配置でも Wear OS コンパニオンへ最新スナップショットを自動同期
        io.github.nemynew.expressiveweather.data.WearWeatherSyncPublisher.publishFromCacheAsync(context)
        // Android 15 (API 35)+ の OS ウィジェットピッカーに実ウィジェット同一の Google Sans プレビューを登録
        updateGeneratedWidgetPreviews(context)
        val entries = getActiveWidgets(context)
        if (entries.isEmpty()) return@withContext
        updateWidgetsFromCache(
            context = context,
            targets = entries,
            refreshingIds = refreshingIds,
            allowEnqueueRefresh = allowEnqueueRefresh
        )
    }

    fun updateGeneratedWidgetPreviewsAsync(context: Context, force: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val appCtx = context.applicationContext
        asyncScope.launch {
            try {
                updateGeneratedWidgetPreviews(appCtx, force = force)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "updateGeneratedWidgetPreviewsAsync failed: ${e.message}")
            }
        }
    }

    /**
     * Android 15 (API 35)+ 向けに全7種のホーム画面ウィジェットの OS ピッカープレビューを
     * 実ウィジェットと完全に同一の RemoteViews（Google Sans Flex 描画済み・最新天気反映）で登録する。
     */
    suspend fun updateGeneratedWidgetPreviews(
        context: Context,
        force: Boolean = false
    ) = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return@withContext
        previewUpdateMutex.withLock {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx) ?: return@withLock
            val repo = createRepository(appCtx)
            val language = repo.getLanguage()
            val tempUnit = repo.getTemperatureUnit()
            val windUnit = repo.getWindSpeedUnit()
            val isSystemDark = (appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val is24HourFormat = android.text.format.DateFormat.is24HourFormat(appCtx)
            val myPalette = WidgetCanvasRenderer.resolveMaterialYouPalette(appCtx, isSystemDark)

            val previewCity = repo.resolveFallbackCurrentCity()
            val cachedWeather = repo.getCachedWeatherOrNull(previewCity)
            val isSampleFallback = cachedWeather == null
            val nowMillis = System.currentTimeMillis()
            val previewWeather = cachedWeather ?: buildSamplePreviewWeather(previewCity, language, nowMillis)
            val effectiveCity = previewWeather.city
            val hasCachedRadar = WidgetRadarMapRenderer.hasCachedComposite(appCtx, effectiveCity, isSystemDark, 300, 240)

            val fingerprint = computePreviewFingerprint(
                layoutVersion = PREVIEW_LAYOUT_VERSION,
                language = language,
                tempUnit = tempUnit,
                windUnit = windUnit,
                isSystemDark = isSystemDark,
                is24HourFormat = is24HourFormat,
                surfaceColorArgb = myPalette.cardTopColor,
                accentColorArgb = myPalette.accentColor,
                primaryTextColorArgb = myPalette.primaryTextColor,
                cityId = effectiveCity.id,
                cityName = effectiveCity.localizedName(language),
                currentTempC = previewWeather.currentTempC,
                minTempC = previewWeather.minTempC,
                maxTempC = previewWeather.maxTempC,
                condition = previewWeather.condition,
                isDay = previewWeather.resolveLiveIsDay(nowMillis),
                hasCachedRadar = hasCachedRadar,
                hourBucket = computePreviewHourBucket(nowMillis),
                isSampleFallback = isSampleFallback
            )

            if (!force && WidgetPreferences.getGeneratedPreviewFingerprint(appCtx) == fingerprint) {
                return@withLock
            }

            val previewConfig = WidgetConfig(
                appWidgetId = 0,
                useCurrentLocation = true,
                style = WidgetStyle.MATERIAL_YOU,
                showCityOnClock = true,
                showLocationIcon = true
            )
            val uiModel = WidgetUiModelBuilder.build(
                config = previewConfig,
                weather = previewWeather,
                language = language,
                temperatureUnit = tempUnit,
                windSpeedUnit = windUnit,
                fallbackCity = previewCity,
                isRefreshing = false,
                nowMillis = nowMillis
            )

            val previewEntries: List<Pair<Class<*>, () -> RemoteViews>> = listOf(
                WeatherWidgetCompactProvider::class.java to {
                    val component = ComponentName(appCtx, WeatherWidgetCompactProvider::class.java)
                    buildRemoteViewsForTier(
                        context = appCtx,
                        appWidgetId = 0,
                        tier = WidgetSizeTier.COMPACT,
                        config = previewConfig,
                        model = uiModel,
                        isSystemDark = isSystemDark,
                        providerComponent = component,
                        targetWidthDp = 156f
                    )
                },
                WeatherWidgetMediumProvider::class.java to {
                    val component = ComponentName(appCtx, WeatherWidgetMediumProvider::class.java)
                    buildRemoteViewsForTier(
                        context = appCtx,
                        appWidgetId = 0,
                        tier = WidgetSizeTier.MEDIUM,
                        config = previewConfig,
                        model = uiModel,
                        isSystemDark = isSystemDark,
                        providerComponent = component,
                        targetWidthDp = 310f
                    )
                },
                WeatherWidgetLargeProvider::class.java to {
                    val component = ComponentName(appCtx, WeatherWidgetLargeProvider::class.java)
                    buildRemoteViewsForTier(
                        context = appCtx,
                        appWidgetId = 0,
                        tier = WidgetSizeTier.LARGE,
                        config = previewConfig,
                        model = uiModel,
                        isSystemDark = isSystemDark,
                        providerComponent = component,
                        targetWidthDp = 310f
                    )
                },
                WeatherWidgetWeeklyProvider::class.java to {
                    val component = ComponentName(appCtx, WeatherWidgetWeeklyProvider::class.java)
                    buildRemoteViewsForTier(
                        context = appCtx,
                        appWidgetId = 0,
                        tier = WidgetSizeTier.WEEKLY,
                        config = previewConfig,
                        model = uiModel,
                        isSystemDark = isSystemDark,
                        providerComponent = component,
                        targetWidthDp = 310f
                    )
                },
                WeatherWidgetShapeProvider::class.java to {
                    buildShapeRemoteViews(
                        context = appCtx,
                        appWidgetId = 0,
                        config = previewConfig,
                        model = uiModel
                    )
                },
                WeatherWidgetRadarProvider::class.java to {
                    buildRadarRemoteViewsForTier(
                        context = appCtx,
                        appWidgetId = 0,
                        tier = WidgetSizeTier.MEDIUM,
                        config = previewConfig,
                        model = uiModel,
                        targetCity = effectiveCity,
                        isSystemDark = isSystemDark,
                        language = language,
                        targetWidthDp = 310f
                    )
                },
                WeatherWidgetClockProvider::class.java to {
                    buildClockRemoteViews(
                        context = appCtx,
                        appWidgetId = 0,
                        isCompact = false,
                        config = previewConfig,
                        model = uiModel,
                        isSystemDark = isSystemDark,
                        language = language,
                        temperatureUnit = tempUnit,
                        targetWidthDp = 310f
                    )
                }
            )

            var allSucceeded = true
            for ((providerClass, viewsBuilder) in previewEntries) {
                try {
                    val views = viewsBuilder()
                    val accepted = manager.setWidgetPreview(
                        ComponentName(appCtx, providerClass),
                        AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                        views
                    )
                    if (!accepted) {
                        allSucceeded = false
                        Log.w(TAG, "setWidgetPreview returned false (rate-limited?) for ${providerClass.simpleName}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Log.w(TAG, "setWidgetPreview failed for ${providerClass.simpleName}: ${e.message}")
                }
            }

            if (allSucceeded) {
                WidgetPreferences.saveGeneratedPreviewFingerprint(appCtx, fingerprint)
            }
        }
    }

    internal fun computePreviewHourBucket(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(java.util.Calendar.YEAR) * 10_000 +
            cal.get(java.util.Calendar.DAY_OF_YEAR) * 24 +
            cal.get(java.util.Calendar.HOUR_OF_DAY)
    }

    internal fun computePreviewFingerprint(
        layoutVersion: Int = PREVIEW_LAYOUT_VERSION,
        language: AppLanguage,
        tempUnit: TemperatureUnit,
        windUnit: WindSpeedUnit,
        isSystemDark: Boolean,
        is24HourFormat: Boolean,
        surfaceColorArgb: Int,
        accentColorArgb: Int,
        primaryTextColorArgb: Int,
        cityId: String,
        cityName: String,
        currentTempC: Int,
        minTempC: Int,
        maxTempC: Int,
        condition: WeatherCondition,
        isDay: Boolean,
        hasCachedRadar: Boolean,
        hourBucket: Int,
        isSampleFallback: Boolean
    ): String {
        return listOf(
            "v$layoutVersion",
            language.code,
            tempUnit.name,
            windUnit.name,
            if (isSystemDark) "dark" else "light",
            if (is24HourFormat) "24h" else "12h",
            surfaceColorArgb.toString(16),
            accentColorArgb.toString(16),
            primaryTextColorArgb.toString(16),
            cityId,
            cityName,
            "$currentTempC/$minTempC/$maxTempC",
            condition.name,
            if (isDay) "day" else "night",
            if (hasCachedRadar) "radar1" else "radar0",
            hourBucket.toString(),
            if (isSampleFallback) "sample" else "live"
        ).joinToString("|")
    }

    /**
     * 初回起動直後などキャッシュ未取得時でも OS ウィジェットピッカーが `--°` や空行にならないよう、
     * 現実的なサンプル天気データを構築する。
     */
    internal fun buildSamplePreviewWeather(
        city: City,
        language: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): WeatherData {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val startHour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val isDayNow = startHour in 6..17

        val hourlyTemps = listOf(22, 23, 24, 23, 21, 19)
        val hourlyConditions = listOf(
            WeatherCondition.CLEAR,
            WeatherCondition.CLEAR,
            WeatherCondition.FEW_CLOUDS,
            WeatherCondition.FEW_CLOUDS,
            WeatherCondition.CLOUDY,
            WeatherCondition.CLEAR
        )
        val hourlyPops = listOf(0, 0, 10, 20, 30, 10)
        val hourlyList = List(6) { idx ->
            val h = (startHour + idx) % 24
            val label = if (idx == 0) "現在" else String.format(java.util.Locale.US, "%02d:00", h)
            HourlyForecast(
                timeLabel = label,
                hour = h,
                tempC = hourlyTemps[idx],
                condition = hourlyConditions[idx],
                precipProb = hourlyPops[idx],
                humidity = 50,
                windSpeedKmH = 9.0,
                isDay = h in 6..17
            )
        }

        val dailySpecs = listOf(
            Triple(WeatherCondition.CLEAR, 15 to 24, 0),
            Triple(WeatherCondition.FEW_CLOUDS, 14 to 23, 10),
            Triple(WeatherCondition.CLOUDY, 13 to 21, 20),
            Triple(WeatherCondition.RAIN, 11 to 18, 60),
            Triple(WeatherCondition.FEW_CLOUDS, 12 to 22, 10),
            Triple(WeatherCondition.CLEAR, 14 to 25, 0),
            Triple(WeatherCondition.CLEAR, 15 to 26, 0)
        )
        val dailyList = dailySpecs.mapIndexed { idx, (cond, minMax, pop) ->
            val dCal = (cal.clone() as java.util.Calendar).apply {
                add(java.util.Calendar.DAY_OF_YEAR, idx)
            }
            val dateLabel = "${dCal.get(java.util.Calendar.MONTH) + 1}/${dCal.get(java.util.Calendar.DAY_OF_MONTH)}"
            val fallbackDay = when (idx) {
                0 -> "今日"
                1 -> "明日"
                else -> dateLabel
            }
            DailyForecast(
                dayLabel = fallbackDay,
                dateLabel = dateLabel,
                condition = cond,
                minTempC = minMax.first,
                maxTempC = minMax.second,
                precipProb = pop
            )
        }

        return WeatherData(
            city = city,
            currentTempC = 22,
            feelsLikeC = 22,
            minTempC = 15,
            maxTempC = 24,
            condition = WeatherCondition.CLEAR,
            conditionSummary = WeatherCondition.CLEAR.getLocalizedLabel(language),
            humidity = 50,
            uvIndex = 4,
            uvLabel = "",
            windSpeedKmH = 9.0,
            windDirection = "",
            windDegree = 135f,
            pressureHpa = 1016,
            visibilityKm = 16.0,
            airQuality = AirQuality(22, "", 5.0, 10.0, ""),
            sunSchedule = SunSchedule("06:00", "18:00", 0.5f, "12h 00m"),
            hourlyForecast = hourlyList,
            dailyForecast = dailyList,
            lastUpdatedTime = String.format(java.util.Locale.US, "%02d:00", startHour),
            fetchedAtMillis = nowMillis,
            isDay = isDayNow,
            dataSourceName = ""
        )
    }

    suspend fun refreshActiveRadarWidgets(
        context: Context,
        currentCityOverride: City? = null
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val radarWidgets = getActiveWidgets(appCtx).filter { it.isRadarWidget }
        if (radarWidgets.isEmpty()) return@withContext
        val repo = createRepository(appCtx)
        val effectiveCurrent = currentCityOverride ?: repo.resolveFallbackCurrentCity()
        val radarCityNeeds = collectRadarCityNeeds(appCtx, repo, radarWidgets, effectiveCurrent)
        if (radarCityNeeds.isEmpty()) return@withContext
        renderRadarCachesForNeeds(appCtx, repo, radarCityNeeds)
        updateGeneratedWidgetPreviews(appCtx)
    }

    private data class RadarRenderNeed(
        val city: City,
        var needMedium: Boolean = false,
        var needTall: Boolean = false
    )

    private fun collectRadarCityNeeds(
        appCtx: Context,
        repo: WeatherRepository,
        entries: List<ActiveWidgetEntry>,
        effectiveCurrentCity: City
    ): LinkedHashMap<String, RadarRenderNeed> {
        val radarCityNeeds = LinkedHashMap<String, RadarRenderNeed>()
        val manager = AppWidgetManager.getInstance(appCtx)
        entries.filter { it.isRadarWidget }.forEach { entry ->
            val cfg = WidgetPreferences.getConfig(appCtx, entry.appWidgetId, WidgetStyle.MATERIAL_YOU)
            val city = WidgetUiModelBuilder.resolveTargetCity(cfg, effectiveCurrentCity, repo.defaultCity)
            val key = LocationKeyNormalizer.normalize(city.latitude, city.longitude)
            val (needMedium, needTall) = resolveRadarSizeNeedsForWidget(manager, entry.appWidgetId)
            val need = radarCityNeeds.getOrPut(key) { RadarRenderNeed(city = city) }
            if (needMedium) need.needMedium = true
            if (needTall) need.needTall = true
        }
        return radarCityNeeds
    }

    private suspend fun renderRadarCachesForNeeds(
        appCtx: Context,
        repo: WeatherRepository,
        radarCityNeeds: Map<String, RadarRenderNeed>
    ) = coroutineScope {
        val isSystemDark = (appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val myPalette = WidgetCanvasRenderer.resolveMaterialYouPalette(appCtx, isSystemDark)
        val language = repo.getLanguage()
        radarCityNeeds.values.map { need ->
            async {
                try {
                    if (need.needMedium) {
                        WidgetRadarMapRenderer.fetchAndRenderAndCache(
                            context = appCtx,
                            city = need.city,
                            myPalette = myPalette,
                            isSystemDark = isSystemDark,
                            language = language,
                            forceRefresh = true,
                            widthPx = 300,
                            heightPx = 240
                        )
                    }
                    if (need.needTall) {
                        WidgetRadarMapRenderer.fetchAndRenderAndCache(
                            context = appCtx,
                            city = need.city,
                            myPalette = myPalette,
                            isSystemDark = isSystemDark,
                            language = language,
                            forceRefresh = !need.needMedium,
                            widthPx = 420,
                            heightPx = 220
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (io.github.nemynew.expressiveweather.BuildConfig.DEBUG) {
                        Log.w(TAG, "Widget radar map refresh failed for ${need.city.name}: ${e.message}")
                    } else {
                        Log.w(TAG, "Widget radar map refresh failed: ${e.message}")
                    }
                }
            }
        }.awaitAll()
    }

    suspend fun refreshWidgetsFromNetwork(
        context: Context,
        specificWidgetId: Int? = null
    ) = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val active = getActiveWidgets(appCtx)
        val targets = if (specificWidgetId != null) {
            active.filter { it.appWidgetId == specificWidgetId }
        } else {
            active
        }
        if (targets.isEmpty()) return@withContext

        val repo = createRepository(appCtx)
        val locationProvider = CurrentLocationProvider(appCtx)

        var resolvedCurrentCity = repo.resolveFallbackCurrentCityOrNull()
        val needsCurrentLocation = targets.any { entry ->
            val cfg = WidgetPreferences.getConfig(appCtx, entry.appWidgetId, WidgetStyle.MATERIAL_YOU)
            cfg.useCurrentLocation || cfg.pinnedCity == null
        }
        if (needsCurrentLocation && locationProvider.hasLocationPermission()) {
            try {
                val loc = withTimeoutOrNull(3_000L) {
                    locationProvider.getCurrentLocation(forceFresh = true)
                }
                if (loc != null) {
                    resolvedCurrentCity = locationProvider.resolveCity(loc)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {}
        }
        val effectiveCurrentCity = resolvedCurrentCity ?: repo.resolveFallbackCurrentCity()

        // 各ウィジェットのターゲット都市を重複排除
        val uniqueCities = LinkedHashMap<String, City>()
        targets.forEach { entry ->
            val cfg = WidgetPreferences.getConfig(appCtx, entry.appWidgetId, WidgetStyle.MATERIAL_YOU)
            val city = WidgetUiModelBuilder.resolveTargetCity(cfg, effectiveCurrentCity, repo.defaultCity)
            val key = LocationKeyNormalizer.normalize(city.latitude, city.longitude)
            uniqueCities.putIfAbsent(key, city)
        }
        val radarCityNeeds = collectRadarCityNeeds(appCtx, repo, targets, effectiveCurrentCity)

        // 天気データ更新とレーダー合成を並列実行（8.5s Broadcast 枠内に収める）
        coroutineScope {
            val weatherJob = uniqueCities.values.map { city ->
                async {
                    try {
                        repo.refresh(city)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (io.github.nemynew.expressiveweather.BuildConfig.DEBUG) {
                            Log.w(TAG, "Widget network refresh failed for ${city.name}: ${e.message}")
                        } else {
                            Log.w(TAG, "Widget network refresh failed: ${e.message}")
                        }
                    }
                }
            }
            val radarJob = async {
                if (radarCityNeeds.isNotEmpty()) {
                    renderRadarCachesForNeeds(appCtx, repo, radarCityNeeds)
                }
            }
            weatherJob.awaitAll()
            radarJob.await()
        }

        // 更新完了後、全アクティブウィジェットを最新キャッシュから再描画
        updateAllFromCache(appCtx, allowEnqueueRefresh = false)
    }

    private suspend fun updateWidgetsFromCache(
        context: Context,
        targets: List<ActiveWidgetEntry>,
        refreshingIds: Set<Int>,
        allowEnqueueRefresh: Boolean = true
    ) {
        if (targets.isEmpty()) return
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return
        val repo = createRepository(appCtx)
        val language = repo.getLanguage()
        val tempUnit = repo.getTemperatureUnit()
        val windUnit = repo.getWindSpeedUnit()
        val fallbackCurrent = repo.resolveFallbackCurrentCity()
        val isSystemDark = (appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        val cacheByLocationKey = mutableMapOf<String, WeatherData?>()

        for (entry in targets) {
            val appWidgetId = entry.appWidgetId
            val config = WidgetPreferences.getConfig(appCtx, appWidgetId, WidgetStyle.MATERIAL_YOU)
            val targetCity = WidgetUiModelBuilder.resolveTargetCity(config, fallbackCurrent, repo.defaultCity)
            val locKey = LocationKeyNormalizer.normalize(targetCity.latitude, targetCity.longitude)
            val weather = cacheByLocationKey.getOrPut(locKey) {
                repo.getCachedWeatherOrNull(targetCity)
            }
            val uiModel = WidgetUiModelBuilder.build(
                config = config,
                weather = weather,
                language = language,
                temperatureUnit = tempUnit,
                windSpeedUnit = windUnit,
                fallbackCity = fallbackCurrent,
                isRefreshing = appWidgetId in refreshingIds
            )
            val providerComponent = entry.providerComponent
            var missingRadarCacheForWidget = false

            val remoteViews = if (entry.isShapeWidget) {
                buildShapeRemoteViews(appCtx, appWidgetId, config, uiModel)
            } else if (entry.isClockWidget) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val options = manager.getAppWidgetOptions(appWidgetId)
                    val reportedSizes = getReportedWidgetSizes(options)
                    val builtByCompact = HashMap<Pair<Boolean, Int>, RemoteViews>()
                    fun getOrBuildClock(isCompact: Boolean, widthDp: Float): RemoteViews {
                        val widthBucket = if (widthDp > 0f) widthDp.toInt() else 0
                        return builtByCompact.getOrPut(isCompact to widthBucket) {
                            buildClockRemoteViews(
                                context = appCtx,
                                appWidgetId = appWidgetId,
                                isCompact = isCompact,
                                config = config,
                                model = uiModel,
                                isSystemDark = isSystemDark,
                                language = language,
                                temperatureUnit = tempUnit,
                                targetWidthDp = widthDp
                            )
                        }
                    }
                    val sizeMap: Map<SizeF, RemoteViews> = if (reportedSizes.isNotEmpty()) {
                        reportedSizes.associateWith { sz ->
                            getOrBuildClock(isCompactClockSize(sz.width, sz.height), sz.width)
                        }
                    } else {
                        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
                        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
                        val pairs = buildList {
                            add(SizeF(250f, 56f) to true)
                            add(SizeF(250f, 120f) to false)
                            if (minW > 0f && maxH > 0f) {
                                add(SizeF(minW, maxH) to isCompactClockSize(minW, maxH))
                            }
                        }
                        pairs.associate { (sz, compact) -> sz to getOrBuildClock(compact, sz.width) }
                    }
                    RemoteViews(sizeMap)
                } else {
                    val options = manager.getAppWidgetOptions(appWidgetId)
                    val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
                    val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
                    buildClockRemoteViews(
                        context = appCtx,
                        appWidgetId = appWidgetId,
                        isCompact = isCompactClockSize(minW, maxH),
                        config = config,
                        model = uiModel,
                        isSystemDark = isSystemDark,
                        language = language,
                        temperatureUnit = tempUnit,
                        targetWidthDp = minW
                    )
                }
            } else if (entry.isRadarWidget) {
                val effectiveRadarCity = uiModel.targetCity ?: targetCity
                fun checkMissingCacheForTier(tier: WidgetSizeTier) {
                    val w = if (tier == WidgetSizeTier.LARGE) 420 else 300
                    val h = if (tier == WidgetSizeTier.LARGE) 220 else 240
                    if (!WidgetRadarMapRenderer.hasCachedComposite(appCtx, effectiveRadarCity, isSystemDark, w, h)) {
                        missingRadarCacheForWidget = true
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val options = manager.getAppWidgetOptions(appWidgetId)
                    val reportedSizes = getReportedWidgetSizes(options)
                    val builtByKey = HashMap<Pair<WidgetSizeTier, Int>, RemoteViews>()
                    fun getOrBuildRadarTier(tier: WidgetSizeTier, widthDp: Float): RemoteViews {
                        checkMissingCacheForTier(tier)
                        val widthBucket = if (widthDp > 0f) widthDp.toInt() else 0
                        return builtByKey.getOrPut(tier to widthBucket) {
                            buildRadarRemoteViewsForTier(
                                appCtx, appWidgetId, tier, config, uiModel, targetCity, isSystemDark, language, widthDp
                            )
                        }
                    }
                    val sizeMap: Map<SizeF, RemoteViews> = if (reportedSizes.isNotEmpty()) {
                        reportedSizes.associateWith { sz ->
                            val isTall = isTallRadarSize(sz.width, sz.height)
                            getOrBuildRadarTier(if (isTall) WidgetSizeTier.LARGE else WidgetSizeTier.MEDIUM, sz.width)
                        }
                    } else {
                        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
                        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
                        val pairs = buildList {
                            add(SizeF(230f, 120f) to WidgetSizeTier.MEDIUM)
                            add(SizeF(230f, 230f) to WidgetSizeTier.LARGE)
                            if (minW > 0f && maxH > 0f) {
                                val isTall = isTallRadarSize(minW, maxH)
                                add(SizeF(minW, maxH) to if (isTall) WidgetSizeTier.LARGE else WidgetSizeTier.MEDIUM)
                            }
                        }
                        pairs.associate { (sz, t) -> sz to getOrBuildRadarTier(t, sz.width) }
                    }
                    RemoteViews(sizeMap)
                } else {
                    val options = manager.getAppWidgetOptions(appWidgetId)
                    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
                    val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
                    val resolvedTier = if (isTallRadarSize(minWidth, maxHeight)) WidgetSizeTier.LARGE else WidgetSizeTier.MEDIUM
                    checkMissingCacheForTier(resolvedTier)
                    buildRadarRemoteViewsForTier(
                        appCtx, appWidgetId, resolvedTier, config, uiModel, targetCity, isSystemDark, language, minWidth
                    )
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val options = manager.getAppWidgetOptions(appWidgetId)
                val reportedSizes = getReportedWidgetSizes(options)

                val builtByKey = HashMap<Pair<WidgetSizeTier, Int>, RemoteViews>()
                fun getOrBuildTier(tier: WidgetSizeTier, widthDp: Float): RemoteViews {
                    val widthBucket = if (widthDp > 0f) widthDp.toInt() else 0
                    return builtByKey.getOrPut(tier to widthBucket) {
                        buildRemoteViewsForTier(
                            appCtx, appWidgetId, tier, config, uiModel, isSystemDark, providerComponent, widthDp
                        )
                    }
                }

                val sizeMap: Map<SizeF, RemoteViews> = if (reportedSizes.isNotEmpty()) {
                    reportedSizes.associateWith { sz ->
                        val resolvedTier = WidgetSizeTier.fromSizeDp(sz.width, sz.height, entry.defaultTier)
                        getOrBuildTier(resolvedTier, sz.width)
                    }
                } else {
                    val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
                    val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
                    // Binder IPC 1MB 上限超過（TransactionTooLargeException）を防ぐため、同時生成する tier 数を最小限に制限
                    val fallbackTiers: List<Pair<SizeF, WidgetSizeTier>> = buildList {
                        when (entry.defaultTier) {
                            WidgetSizeTier.COMPACT, WidgetSizeTier.COMPACT_WIDE -> {
                                add(SizeF(110f, 52f) to WidgetSizeTier.COMPACT_WIDE)
                                add(SizeF(110f, 110f) to WidgetSizeTier.COMPACT)
                            }
                            WidgetSizeTier.WIDE_HOURLY -> {
                                add(SizeF(250f, 56f) to WidgetSizeTier.WIDE_HOURLY)
                                add(SizeF(230f, 140f) to WidgetSizeTier.MEDIUM)
                            }
                            WidgetSizeTier.MEDIUM, WidgetSizeTier.MEDIUM_TALL -> {
                                add(SizeF(250f, 56f) to WidgetSizeTier.WIDE_HOURLY)
                                add(SizeF(230f, 140f) to WidgetSizeTier.MEDIUM)
                                add(SizeF(230f, 230f) to WidgetSizeTier.MEDIUM_TALL)
                            }
                            WidgetSizeTier.LARGE -> {
                                add(SizeF(230f, 230f) to WidgetSizeTier.LARGE)
                            }
                            WidgetSizeTier.WEEKLY -> {
                                add(SizeF(230f, 190f) to WidgetSizeTier.WEEKLY)
                            }
                        }
                        if (minW > 0f && maxH > 0f) {
                            val currentTier = WidgetSizeTier.fromSizeDp(minW, maxH, entry.defaultTier)
                            if (none { it.second == currentTier }) {
                                add(SizeF(minW, maxH) to currentTier)
                            }
                        }
                    }
                    fallbackTiers.associate { (sz, t) -> sz to getOrBuildTier(t, sz.width) }
                }
                RemoteViews(sizeMap)
            } else {
                val options = manager.getAppWidgetOptions(appWidgetId)
                val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
                val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
                val resolvedTier = WidgetSizeTier.fromSizeDp(minWidth, minHeight, entry.defaultTier)
                buildRemoteViewsForTier(
                    appCtx, appWidgetId, resolvedTier, config, uiModel, isSystemDark, providerComponent, minWidth
                )
            }

            try {
                manager.updateAppWidget(appWidgetId, remoteViews)
            } catch (e: Exception) {
                val isBinderTooLarge = e is android.os.TransactionTooLargeException ||
                    e.cause is android.os.TransactionTooLargeException ||
                    e.message?.contains("TransactionTooLarge", ignoreCase = true) == true
                if (isBinderTooLarge && !entry.isShapeWidget) {
                    Log.w(TAG, "TransactionTooLargeException on appWidgetId=$appWidgetId; falling back to single-tier RemoteViews")
                    try {
                        val fallbackViews = if (entry.isClockWidget) {
                            buildClockRemoteViews(
                                context = appCtx,
                                appWidgetId = appWidgetId,
                                isCompact = false,
                                config = config,
                                model = uiModel,
                                isSystemDark = isSystemDark,
                                language = language,
                                temperatureUnit = tempUnit
                            )
                        } else if (entry.isRadarWidget) {
                            buildRadarRemoteViewsForTier(
                                appCtx, appWidgetId, WidgetSizeTier.MEDIUM, config, uiModel, targetCity, isSystemDark, language
                            )
                        } else {
                            val opts = manager.getAppWidgetOptions(appWidgetId)
                            val w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
                            val h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
                            val singleTier = WidgetSizeTier.fromSizeDp(w, h, entry.defaultTier)
                            buildRemoteViewsForTier(
                                appCtx, appWidgetId, singleTier, config, uiModel, isSystemDark, providerComponent, w
                            )
                        }
                        manager.updateAppWidget(appWidgetId, fallbackViews)
                    } catch (fallbackEx: Exception) {
                        Log.e(TAG, "Single-tier fallback update also failed for appWidgetId=$appWidgetId: ${fallbackEx.message}", fallbackEx)
                    }
                } else {
                    Log.e(TAG, "Failed updating appWidgetId=$appWidgetId: ${e.message}", e)
                }
            }

            if (allowEnqueueRefresh && missingRadarCacheForWidget) {
                WidgetRefreshWorker.enqueueRefresh(appCtx, appWidgetId)
            }
        }
    }

    internal fun buildClockRemoteViews(
        context: Context,
        appWidgetId: Int,
        isCompact: Boolean,
        config: WidgetConfig,
        model: WidgetUiModel,
        isSystemDark: Boolean,
        language: AppLanguage,
        temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
        targetWidthDp: Float = 0f
    ): RemoteViews {
        val surface = resolveSurfaceColors(context, config, isSystemDark)
        val layoutRes = when {
            isCompact && surface.softShadow -> R.layout.widget_weather_clock_compact_shadow
            isCompact -> R.layout.widget_weather_clock_compact
            surface.softShadow -> R.layout.widget_weather_clock_shadow
            else -> R.layout.widget_weather_clock
        }
        val views = RemoteViews(context.packageName, layoutRes)

        with(surface) {
            if (config.style == WidgetStyle.TRANSPARENT) {
                views.setViewVisibility(R.id.widget_bg_image, View.GONE)
            } else {
                val bgBitmap = WidgetCanvasRenderer.renderBackgroundBitmap(
                    context = context,
                    sizeTier = if (isCompact) WidgetSizeTier.WIDE_HOURLY else WidgetSizeTier.MEDIUM,
                    style = config.style,
                    condition = model.condition,
                    isDay = model.isDay,
                    isSystemDark = isSystemDark,
                    myPalette = myPalette,
                    glassOpacity = glassOpacity
                )
                views.setViewVisibility(R.id.widget_bg_image, View.VISIBLE)
                views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)
            }

            // 時計表示モード切替（デフォルト: OS ランチャー直結のネイティブ TextClock / オプション: Google Sans Flex ビットマップ）
            val effectiveW = if (targetWidthDp > 0f) targetWidthDp else 296f
            if (config.useGoogleSansClockFont) {
                bindBitmapClock(
                    context = context,
                    views = views,
                    isCompact = isCompact,
                    targetWidthDp = effectiveW,
                    language = language,
                    primaryTextColor = primaryTextColor,
                    secondaryTextColor = secondaryTextColor,
                    softShadow = softShadow
                )
            } else {
                bindNativeTextClock(
                    context = context,
                    views = views,
                    isCompact = isCompact,
                    targetWidthDp = effectiveW,
                    language = language,
                    primaryTextColor = primaryTextColor,
                    secondaryTextColor = secondaryTextColor
                )
            }
            WidgetClockTicker.syncWithActiveWidgets(context)

            // アプリ本体と完全同一の天気アイコン（気温のすぐ左に配置）
            val heroIconRes = WeatherIconHelper.getConditionDrawable(model.condition, model.isDay)
            val heroIconTint = WidgetCanvasRenderer.getConditionIconTint(model.condition, model.isDay, isLightSurface)
            views.setImageViewResource(R.id.widget_weather_icon, heroIconRes)
            views.setInt(R.id.widget_weather_icon, "setColorFilter", heroIconTint)

            // Google Sans 気温＋単位（右上に配置）
            val weatherColBudgetDp = if (isCompact) {
                ((effectiveW - 44f) * 0.46f).coerceIn(92f, 165f)
            } else {
                ((effectiveW - 40f) * 0.56f).coerceIn(130f, 225f)
            }
            val tempBudgetDp = (weatherColBudgetDp - if (isCompact) 34f else 54f).coerceAtLeast(68f)
            val tempWithUnit = formatClockTempWithUnit(model.currentTempText, temperatureUnit)
            views.setImageViewBitmap(
                R.id.widget_current_temp,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = tempWithUnit,
                    textSizeSp = if (isCompact) WidgetTypography.COMPACT_TEMP_SIZE_SP else WidgetTypography.HERO_TEMP_SIZE_SP,
                    colorArgb = primaryTextColor,
                    fontWeight = WidgetTypography.TEMP_WEIGHT,
                    roundness = 100,
                    letterSpacing = -0.02f,
                    maxWidthDp = tempBudgetDp,
                    densityDpi = DisplayMetrics.DENSITY_420,
                    softShadow = softShadow,
                    autoFitMinTextSizeSp = if (isCompact) 20f else 30f
                )
            )

            // 最低・最高気温（気温表示のすぐ下に配置・Google Sans）
            val hiLoText = if (model.hasData) model.highLowText else ""
            if (hiLoText.isNotBlank()) {
                views.setViewVisibility(R.id.widget_high_low, View.VISIBLE)
                views.setImageViewBitmap(
                    R.id.widget_high_low,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = hiLoText,
                        textSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                        colorArgb = secondaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        roundness = 100,
                        maxWidthDp = weatherColBudgetDp,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = softShadow,
                        autoFitMinTextSizeSp = if (isCompact) 9.5f else 11f
                    )
                )
            } else {
                views.setViewVisibility(R.id.widget_high_low, View.GONE)
            }

            if (!isCompact) {
                // 天気の下に地点名（設定でオン/オフ可能）
                if (config.showCityOnClock && model.cityName.isNotBlank()) {
                    views.setViewVisibility(R.id.widget_location_row, View.VISIBLE)
                    views.setViewVisibility(
                        R.id.widget_location_icon,
                        if (model.showLocationIcon) View.VISIBLE else View.GONE
                    )
                    views.setInt(R.id.widget_location_icon, "setColorFilter", secondaryTextColor)
                    views.setImageViewBitmap(
                        R.id.widget_city_name,
                        WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                            context = context,
                            text = model.cityName,
                            textSizeSp = WidgetTypography.CITY_NAME_SIZE_SP,
                            colorArgb = secondaryTextColor,
                            fontWeight = WidgetTypography.CITY_NAME_WEIGHT,
                            roundness = 100,
                            maxWidthDp = (weatherColBudgetDp - if (model.showLocationIcon) 14f else 0f).coerceAtLeast(64f),
                            densityDpi = DisplayMetrics.DENSITY_XHIGH,
                            softShadow = softShadow,
                            autoFitMinTextSizeSp = 11f
                        )
                    )
                } else {
                    views.setViewVisibility(R.id.widget_location_row, View.GONE)
                }

                bindAlertBanner(
                    context = context,
                    views = views,
                    alertBanner = model.alertBanner,
                    maxWidthDp = (effectiveW - 48f).coerceIn(180f, 320f)
                )
            }

            // タップ遷移: 時計領域は時計/アラームアプリ、天気パネル・全体は天気アプリを開く
            views.setContentDescription(R.id.widget_root, buildWidgetContentDescription(model))
            val openAppIntent = createOpenAppPendingIntent(context, appWidgetId, model)
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_weather_container, openAppIntent)
            views.setOnClickPendingIntent(
                R.id.widget_clock_container,
                createOpenClockPendingIntent(context, appWidgetId, model)
            )
        }

        return views
    }

    internal fun buildShapeRemoteViews(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfig,
        model: WidgetUiModel
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_weather_shape)
        val bitmap = WidgetMaterialShapeRenderer.renderShapeWidgetBitmap(
            context = context,
            config = config,
            model = model,
            sizePx = 384
        )
        views.setImageViewBitmap(R.id.widget_shape_bitmap, bitmap)
        views.setContentDescription(R.id.widget_root, buildWidgetContentDescription(model))
        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppPendingIntent(context, appWidgetId, model))
        return views
    }

    private fun buildWidgetContentDescription(model: WidgetUiModel): String {
        return buildString {
            append(model.cityName)
            if (model.currentTempText.isNotBlank()) {
                append(", ")
                append(model.currentTempText)
            }
            if (model.conditionLabel.isNotBlank()) {
                append(", ")
                append(model.conditionLabel)
            }
            if (model.highLowText.isNotBlank()) {
                append(", ")
                append(model.highLowText)
            }
            model.alertBanner?.headline?.takeIf { it.isNotBlank() }?.let { alert ->
                append(", ")
                append(alert)
            }
        }
    }

    internal data class CompactFooterBudget(
        val conditionMaxWidthDp: Float,
        val highLowMaxWidthDp: Float,
        val useTightHiLoSpacing: Boolean
    )

    /**
     * 最小 (2x2 COMPACT) ウィジェットの実際の幅 (dp) に応じてフッター左右の描画幅予算を算出 (#29)。
     * 2桁の最高・最低気温（例: "↑28° ↓19°" / "↑-12° ↓-18°"）が見切れないよう右側の幅を優先確保しつつ、
     * 合計幅がウィジェット内側幅を絶対に超えないことを保証する。
     */
    internal fun computeCompactFooterBudget(widgetWidthDp: Float): CompactFooterBudget {
        val effectiveWidgetW = if (widgetWidthDp > 0f) widgetWidthDp else 130f
        // widget_root の左右 padding (12dp * 2 = 24dp) と中央ギャップ (3dp) を差し引いた実有効幅
        val innerWidthDp = (effectiveWidgetW - 24f).coerceIn(84f, 220f)
        val gapDp = 3f
        val availableForTexts = (innerWidthDp - gapDp).coerceAtLeast(80f)
        val highLowBudget = (availableForTexts * 0.56f).coerceIn(50f, 84f)
        val conditionBudget = (availableForTexts - highLowBudget).coerceAtLeast(28f)
        return CompactFooterBudget(
            conditionMaxWidthDp = conditionBudget,
            highLowMaxWidthDp = highLowBudget,
            useTightHiLoSpacing = innerWidthDp <= 118f
        )
    }

    internal fun buildRemoteViewsForTier(
        context: Context,
        appWidgetId: Int,
        tier: WidgetSizeTier,
        config: WidgetConfig,
        model: WidgetUiModel,
        isSystemDark: Boolean,
        providerComponent: ComponentName?,
        targetWidthDp: Float = 0f
    ): RemoteViews {
        val layoutRes = when (tier) {
            WidgetSizeTier.COMPACT_WIDE -> R.layout.widget_weather_compact_wide
            WidgetSizeTier.WIDE_HOURLY -> R.layout.widget_weather_wide_hourly
            WidgetSizeTier.COMPACT -> R.layout.widget_weather_compact
            WidgetSizeTier.MEDIUM -> R.layout.widget_weather_medium
            WidgetSizeTier.MEDIUM_TALL -> R.layout.widget_weather_medium_tall
            WidgetSizeTier.LARGE -> R.layout.widget_weather_large
            WidgetSizeTier.WEEKLY -> R.layout.widget_weather_weekly
        }
        val views = RemoteViews(context.packageName, layoutRes)

        with(resolveSurfaceColors(context, config, isSystemDark)) {
            // 背景スタイル適用（Material You / Material You 半透明 / 背景透過 / 天候連動、枠線なし）
            if (config.style == WidgetStyle.TRANSPARENT) {
                views.setViewVisibility(R.id.widget_bg_image, View.GONE)
            } else {
                val bgBitmap = WidgetCanvasRenderer.renderBackgroundBitmap(
                    context = context,
                    sizeTier = tier,
                    style = config.style,
                    condition = model.condition,
                    isDay = model.isDay,
                    isSystemDark = isSystemDark,
                    myPalette = myPalette,
                    glassOpacity = glassOpacity
                )
                views.setViewVisibility(R.id.widget_bg_image, View.VISIBLE)
                views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)
            }

        // 基本情報バインド（全四角ウィジェットで Google Sans Flex のフォントサイズ・太さを統一）
        val cityMaxW = when (tier) {
            WidgetSizeTier.COMPACT_WIDE -> 128f
            WidgetSizeTier.WIDE_HOURLY -> 98f
            WidgetSizeTier.COMPACT -> 104f
            WidgetSizeTier.MEDIUM -> 116f
            WidgetSizeTier.MEDIUM_TALL -> 185f
            WidgetSizeTier.LARGE -> 168f
            WidgetSizeTier.WEEKLY -> 144f
        }
        val citySizeSp = if (tier == WidgetSizeTier.MEDIUM_TALL) 21f else WidgetTypography.CITY_NAME_SIZE_SP
        views.setImageViewBitmap(
            R.id.widget_city_name,
            WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                context = context,
                text = model.cityName,
                textSizeSp = citySizeSp,
                colorArgb = primaryTextColor,
                fontWeight = WidgetTypography.CITY_NAME_WEIGHT,
                maxWidthDp = cityMaxW,
                densityDpi = DisplayMetrics.DENSITY_XHIGH,
                softShadow = softShadow,
                autoFitMinTextSizeSp = if (tier == WidgetSizeTier.MEDIUM_TALL) 14f else 11f
            )
        )
        val heroTempSizeSp = when (tier) {
            WidgetSizeTier.COMPACT_WIDE, WidgetSizeTier.WIDE_HOURLY -> WidgetTypography.COMPACT_TEMP_SIZE_SP
            WidgetSizeTier.WEEKLY -> WidgetTypography.INLINE_HEADER_TEMP_SIZE_SP
            WidgetSizeTier.MEDIUM_TALL -> 58f
            WidgetSizeTier.COMPACT, WidgetSizeTier.MEDIUM, WidgetSizeTier.LARGE -> WidgetTypography.HERO_TEMP_SIZE_SP
        }
        val heroTempMaxW = when (tier) {
            WidgetSizeTier.COMPACT -> {
                val effW = if (targetWidthDp > 0f) targetWidthDp else 140f
                (effW - 24f - 48f).coerceIn(64f, 130f)
            }
            WidgetSizeTier.COMPACT_WIDE -> 96f
            WidgetSizeTier.WIDE_HOURLY -> 88f
            WidgetSizeTier.MEDIUM -> 132f
            WidgetSizeTier.MEDIUM_TALL -> 178f
            WidgetSizeTier.LARGE -> 148f
            WidgetSizeTier.WEEKLY -> 84f
        }
        val heroTempAutoFitMinSp = when (tier) {
            WidgetSizeTier.WEEKLY -> 16f
            WidgetSizeTier.COMPACT_WIDE, WidgetSizeTier.WIDE_HOURLY -> 20f
            WidgetSizeTier.MEDIUM_TALL -> 36f
            else -> 22f
        }
        views.setImageViewBitmap(
            R.id.widget_current_temp,
            WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                context = context,
                text = model.currentTempText,
                textSizeSp = heroTempSizeSp,
                colorArgb = primaryTextColor,
                fontWeight = WidgetTypography.TEMP_WEIGHT,
                letterSpacing = -0.02f,
                maxWidthDp = heroTempMaxW,
                densityDpi = DisplayMetrics.DENSITY_420,
                softShadow = softShadow,
                autoFitMinTextSizeSp = heroTempAutoFitMinSp
            )
        )
        views.setViewVisibility(
            R.id.widget_location_icon,
            if (model.showLocationIcon) View.VISIBLE else View.GONE
        )
        views.setInt(R.id.widget_location_icon, "setColorFilter", primaryTextColor)

        val heroIconRes = WeatherIconHelper.getConditionDrawable(model.condition, model.isDay)
        val heroIconTint = WidgetCanvasRenderer.getConditionIconTint(model.condition, model.isDay, isLightSurface)
        views.setImageViewResource(R.id.widget_weather_icon, heroIconRes)
        views.setInt(R.id.widget_weather_icon, "setColorFilter", heroIconTint)

        // タップ操作 PendingIntent（本体 → MainActivity 都市起動）
        views.setOnClickPendingIntent(R.id.widget_root, createOpenAppPendingIntent(context, appWidgetId, model))

        when (tier) {
            WidgetSizeTier.COMPACT_WIDE -> {
                val wideSubMaxW = if (targetWidthDp > 0f) {
                    (targetWidthDp - 122f).coerceIn(68f, 160f)
                } else {
                    124f
                }
                val wideSubText = if (wideSubMaxW < 96f && model.hasData) {
                    "${model.conditionLabel} ${model.highLowText.replace(" ", "")}"
                } else {
                    model.compactSubtitle
                }
                views.setImageViewBitmap(
                    R.id.widget_subtitle,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = wideSubText,
                        textSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                        colorArgb = secondaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        letterSpacing = if (wideSubMaxW < 96f) -0.02f else 0f,
                        maxWidthDp = wideSubMaxW,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = softShadow,
                        autoFitMinTextSizeSp = 8.5f
                    )
                )
            }

            WidgetSizeTier.WIDE_HOURLY -> {
                views.setImageViewBitmap(
                    R.id.widget_subtitle,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = model.compactSubtitle,
                        textSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                        colorArgb = secondaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        maxWidthDp = 104f,
                        densityDpi = DisplayMetrics.DENSITY_HIGH,
                        softShadow = softShadow,
                        autoFitMinTextSizeSp = 8.5f
                    )
                )
                bindHourlyTray(
                    context = context,
                    views = views,
                    items = model.hourlyItems,
                    maxCount = 4,
                    includePop = false,
                    trayFillColor = trayFillColor,
                    activeBoxFillColor = activeHourlyFillColor,
                    primaryTextColor = primaryTextColor,
                    mutedTextColor = mutedTextColor,
                    activePrimaryTextColor = activeHourlyPrimaryText,
                    activeMutedTextColor = activeHourlyMutedText,
                    popTextColor = popTextColor,
                    isLightSurface = isLightSurface,
                    activeIsLightSurface = activeHourlyIsLight,
                    softShadow = softShadow
                )
            }

            WidgetSizeTier.COMPACT -> {
                val footerBudget = computeCompactFooterBudget(targetWidthDp)
                views.setImageViewBitmap(
                    R.id.widget_condition_label,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = model.conditionLabel,
                        textSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                        colorArgb = primaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        maxWidthDp = footerBudget.conditionMaxWidthDp,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = softShadow,
                        autoFitMinTextSizeSp = 8.5f
                    )
                )
                val rawCompactHiLo = if (model.hasData) model.highLowText.substringBefore("・").trim() else model.highLowText
                val compactHiLo = if (footerBudget.useTightHiLoSpacing && model.hasData) {
                    rawCompactHiLo.replace(" ", "")
                } else {
                    rawCompactHiLo
                }
                views.setImageViewBitmap(
                    R.id.widget_high_low,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = compactHiLo,
                        textSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                        colorArgb = secondaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        letterSpacing = -0.02f,
                        maxWidthDp = footerBudget.highLowMaxWidthDp,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = softShadow,
                        autoFitMinTextSizeSp = 8.5f
                    )
                )
            }

            WidgetSizeTier.MEDIUM -> {
                val mediumSub = if (model.hasData) "${model.conditionLabel}  ${model.highLowText}" else model.conditionLabel
                views.setImageViewBitmap(
                    R.id.widget_condition_label,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = mediumSub,
                        textSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                        colorArgb = secondaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        maxWidthDp = 175f,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = softShadow
                    )
                )
                views.setImageViewBitmap(
                    R.id.widget_updated_time,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = model.updatedTimeText,
                        textSizeSp = WidgetTypography.META_TEXT_SIZE_SP,
                        colorArgb = mutedTextColor,
                        fontWeight = WidgetTypography.META_TEXT_WEIGHT,
                        maxWidthDp = 46f,
                        densityDpi = DisplayMetrics.DENSITY_HIGH,
                        softShadow = softShadow
                    )
                )
                bindAlertBanner(
                    context = context,
                    views = views,
                    alertBanner = model.alertBanner,
                    maxWidthDp = 260f
                )
                bindHourlyTray(
                    context = context,
                    views = views,
                    items = model.hourlyItems,
                    maxCount = 5,
                    includePop = true,
                    trayFillColor = trayFillColor,
                    activeBoxFillColor = activeHourlyFillColor,
                    primaryTextColor = primaryTextColor,
                    mutedTextColor = mutedTextColor,
                    activePrimaryTextColor = activeHourlyPrimaryText,
                    activeMutedTextColor = activeHourlyMutedText,
                    popTextColor = popTextColor,
                    isLightSurface = isLightSurface,
                    activeIsLightSurface = activeHourlyIsLight,
                    softShadow = softShadow
                )
            }

            WidgetSizeTier.MEDIUM_TALL -> {
                val mediumSub = if (model.hasData) "${model.conditionLabel}  ${model.highLowText}" else model.conditionLabel
                views.setImageViewBitmap(
                    R.id.widget_condition_label,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = mediumSub,
                        textSizeSp = 15.5f,
                        colorArgb = secondaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        maxWidthDp = 225f,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = softShadow,
                        autoFitMinTextSizeSp = 12f
                    )
                )
                views.setImageViewBitmap(
                    R.id.widget_updated_time,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = model.updatedTimeText,
                        textSizeSp = 12f,
                        colorArgb = mutedTextColor,
                        fontWeight = WidgetTypography.META_TEXT_WEIGHT,
                        maxWidthDp = 52f,
                        densityDpi = DisplayMetrics.DENSITY_HIGH,
                        softShadow = softShadow
                    )
                )
                bindAlertBanner(
                    context = context,
                    views = views,
                    alertBanner = model.alertBanner,
                    maxWidthDp = 260f
                )
                bindHourlyTray(
                    context = context,
                    views = views,
                    items = model.hourlyItems,
                    maxCount = 5,
                    includePop = true,
                    trayFillColor = trayFillColor,
                    activeBoxFillColor = activeHourlyFillColor,
                    primaryTextColor = primaryTextColor,
                    mutedTextColor = mutedTextColor,
                    activePrimaryTextColor = activeHourlyPrimaryText,
                    activeMutedTextColor = activeHourlyMutedText,
                    popTextColor = popTextColor,
                    isLightSurface = isLightSurface,
                    activeIsLightSurface = activeHourlyIsLight,
                    softShadow = softShadow,
                    tallScale = true
                )
            }

            WidgetSizeTier.LARGE -> {
                views.setImageViewBitmap(
                    R.id.widget_condition_label,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = model.conditionLabel,
                        textSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                        colorArgb = primaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        maxWidthDp = 140f,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = softShadow
                    )
                )
                views.setImageViewBitmap(
                    R.id.widget_high_low,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = model.highLowText,
                        textSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                        colorArgb = secondaryTextColor,
                        fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                        maxWidthDp = 148f,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = softShadow
                    )
                )
                views.setImageViewBitmap(
                    R.id.widget_updated_time,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = model.updatedTimeText,
                        textSizeSp = WidgetTypography.META_TEXT_SIZE_SP,
                        colorArgb = mutedTextColor,
                        fontWeight = WidgetTypography.META_TEXT_WEIGHT,
                        maxWidthDp = 50f,
                        densityDpi = DisplayMetrics.DENSITY_HIGH,
                        softShadow = softShadow
                    )
                )

                views.setInt(R.id.widget_btn_settings, "setColorFilter", iconControlTint)
                views.setOnClickPendingIntent(R.id.widget_btn_settings, createSettingsPendingIntent(context, appWidgetId))

                bindAlertBanner(
                    context = context,
                    views = views,
                    alertBanner = model.alertBanner,
                    maxWidthDp = 280f
                )

                bindHourlyTray(
                    context = context,
                    views = views,
                    items = model.hourlyItems,
                    maxCount = 6,
                    includePop = true,
                    trayFillColor = trayFillColor,
                    activeBoxFillColor = activeHourlyFillColor,
                    primaryTextColor = primaryTextColor,
                    mutedTextColor = mutedTextColor,
                    activePrimaryTextColor = activeHourlyPrimaryText,
                    activeMutedTextColor = activeHourlyMutedText,
                    popTextColor = popTextColor,
                    isLightSurface = isLightSurface,
                    activeIsLightSurface = activeHourlyIsLight,
                    softShadow = softShadow
                )
                bindDailyTray(
                    context = context,
                    views = views,
                    items = model.dailyItems,
                    weekMin = model.weekMinTemp,
                    weekMax = model.weekMaxTemp,
                    style = config.style,
                    myPalette = myPalette,
                    isSystemDark = isSystemDark,
                    primaryTextColor = primaryTextColor,
                    mutedTextColor = mutedTextColor,
                    isLightSurface = isLightSurface,
                    softShadow = softShadow
                )
            }

            WidgetSizeTier.WEEKLY -> {
                views.setImageViewBitmap(
                    R.id.widget_updated_time,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = model.updatedTimeText,
                        textSizeSp = WidgetTypography.META_TEXT_SIZE_SP,
                        colorArgb = mutedTextColor,
                        fontWeight = WidgetTypography.META_TEXT_WEIGHT,
                        maxWidthDp = 46f,
                        densityDpi = DisplayMetrics.DENSITY_HIGH,
                        softShadow = softShadow
                    )
                )

                views.setInt(R.id.widget_btn_settings, "setColorFilter", iconControlTint)
                views.setOnClickPendingIntent(R.id.widget_btn_settings, createSettingsPendingIntent(context, appWidgetId))

                bindAlertBanner(
                    context = context,
                    views = views,
                    alertBanner = model.alertBanner,
                    maxWidthDp = 280f
                )
                bindDailyTray(
                    context = context,
                    views = views,
                    items = model.dailyItems,
                    weekMin = model.weekMinTemp,
                    weekMax = model.weekMaxTemp,
                    style = config.style,
                    myPalette = myPalette,
                    isSystemDark = isSystemDark,
                    primaryTextColor = primaryTextColor,
                    mutedTextColor = mutedTextColor,
                    isLightSurface = isLightSurface,
                    softShadow = softShadow
                )
            }
        }
        }

        views.setContentDescription(R.id.widget_root, buildWidgetContentDescription(model))
        return views
    }

    internal data class RadarPanelBudget(
        val cityTextSizeSp: Float,
        val cityMaxWidthDp: Float,
        val tempTextSizeSp: Float,
        val conditionTextSizeSp: Float,
        val conditionMaxWidthDp: Float
    )

    internal fun computeRadarPanelBudget(isTall: Boolean, targetWidthDp: Float): RadarPanelBudget {
        if (isTall) {
            val wideBonus = (targetWidthDp - 260f).coerceIn(0f, 100f)
            return RadarPanelBudget(
                cityTextSizeSp = WidgetTypography.CITY_NAME_SIZE_SP,
                cityMaxWidthDp = (180f + wideBonus * 0.55f).coerceIn(150f, 235f),
                tempTextSizeSp = WidgetTypography.HERO_TEMP_SIZE_SP,
                conditionTextSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
                conditionMaxWidthDp = (190f + wideBonus * 0.60f).coerceIn(160f, 250f)
            )
        }
        // 横型レーダーウィジェット (左 1.32 : 右 1.0) の右パネル実幅に追従 (#42: Poco/HyperOS の大画面セル対応)
        val effectiveW = if (targetWidthDp > 0f) targetWidthDp else 300f
        val rightPanelDp = ((effectiveW - 34f) * (1.0f / 2.32f)).coerceIn(104f, 188f)
        return RadarPanelBudget(
            cityTextSizeSp = WidgetTypography.CITY_NAME_SIZE_SP,
            cityMaxWidthDp = (rightPanelDp - 14f).coerceIn(92f, 170f),
            tempTextSizeSp = WidgetTypography.COMPACT_TEMP_SIZE_SP,
            conditionTextSizeSp = WidgetTypography.SECONDARY_TEXT_SIZE_SP,
            conditionMaxWidthDp = (rightPanelDp - 4f).coerceIn(100f, 182f)
        )
    }

    internal fun buildRadarRemoteViewsForTier(
        context: Context,
        appWidgetId: Int,
        tier: WidgetSizeTier,
        config: WidgetConfig,
        model: WidgetUiModel,
        targetCity: City,
        isSystemDark: Boolean,
        language: AppLanguage,
        targetWidthDp: Float = 0f
    ): RemoteViews {
        val isTall = tier == WidgetSizeTier.LARGE
        val panelBudget = computeRadarPanelBudget(isTall, targetWidthDp)
        val layoutRes = if (isTall) R.layout.widget_weather_radar_tall else R.layout.widget_weather_radar
        val views = RemoteViews(context.packageName, layoutRes)

        with(resolveSurfaceColors(context, config, isSystemDark)) {
            if (config.style == WidgetStyle.TRANSPARENT) {
                views.setViewVisibility(R.id.widget_bg_image, View.GONE)
            } else {
                val bgBitmap = WidgetCanvasRenderer.renderBackgroundBitmap(
                    context = context,
                    sizeTier = tier,
                    style = config.style,
                    condition = model.condition,
                    isDay = model.isDay,
                    isSystemDark = isSystemDark,
                    myPalette = myPalette,
                    glassOpacity = glassOpacity
                )
                views.setViewVisibility(R.id.widget_bg_image, View.VISIBLE)
                views.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)
            }

            val effectiveCity = model.targetCity ?: targetCity
            val mapWidthPx = if (isTall) 420 else 300
            val mapHeightPx = if (isTall) 220 else 240
            val cachedRadarBitmap = WidgetRadarMapRenderer.loadCachedCompositeOrNull(
                context = context,
                city = effectiveCity,
                isSystemDark = isSystemDark,
                widthPx = mapWidthPx,
                heightPx = mapHeightPx
            )
            val radarBitmap = cachedRadarBitmap ?: WidgetRadarMapRenderer.renderFallbackMapBitmap(
                context = context,
                myPalette = myPalette,
                isSystemDark = isSystemDark,
                language = language,
                widthPx = mapWidthPx,
                heightPx = mapHeightPx
            )
            views.setImageViewBitmap(R.id.widget_radar_map, radarBitmap)

            val badgeText = WidgetRadarMapRenderer.getCachedBadgeText(context, effectiveCity, language)
            views.setImageViewBitmap(
                R.id.widget_radar_badge,
                WidgetRadarMapRenderer.renderRadarBadgePillBitmap(context, badgeText, myPalette)
            )

            // レーダー領域タップで雨雲レーダー詳細画面へ、右/本体タップで天気詳細へ
            views.setContentDescription(R.id.widget_root, buildWidgetContentDescription(model))
            views.setOnClickPendingIntent(
                R.id.widget_root,
                createOpenAppPendingIntent(context, appWidgetId, model)
            )
            views.setOnClickPendingIntent(
                R.id.widget_radar_container,
                createOpenRadarPendingIntent(context, appWidgetId, effectiveCity)
            )

            views.setViewVisibility(
                R.id.widget_location_icon,
                if (model.showLocationIcon) View.VISIBLE else View.GONE
            )
            views.setInt(R.id.widget_location_icon, "setColorFilter", primaryTextColor)
            views.setImageViewBitmap(
                R.id.widget_city_name,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = model.cityName,
                    textSizeSp = panelBudget.cityTextSizeSp,
                    colorArgb = primaryTextColor,
                    fontWeight = WidgetTypography.CITY_NAME_WEIGHT,
                    maxWidthDp = panelBudget.cityMaxWidthDp,
                    densityDpi = DisplayMetrics.DENSITY_XHIGH,
                    softShadow = softShadow,
                    autoFitMinTextSizeSp = 11f
                )
            )

            val heroIconRes = WeatherIconHelper.getConditionDrawable(model.condition, model.isDay)
            val heroIconTint = WidgetCanvasRenderer.getConditionIconTint(model.condition, model.isDay, isLightSurface)
            views.setImageViewResource(R.id.widget_weather_icon, heroIconRes)
            views.setInt(R.id.widget_weather_icon, "setColorFilter", heroIconTint)

            views.setImageViewBitmap(
                R.id.widget_current_temp,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = model.currentTempText,
                    textSizeSp = panelBudget.tempTextSizeSp,
                    colorArgb = primaryTextColor,
                    fontWeight = WidgetTypography.TEMP_WEIGHT,
                    letterSpacing = -0.02f,
                    maxWidthDp = (panelBudget.cityMaxWidthDp - 24f).coerceAtLeast(78f),
                    densityDpi = DisplayMetrics.DENSITY_420,
                    softShadow = softShadow,
                    autoFitMinTextSizeSp = 20f
                )
            )

            val subLabel = if (model.hasData) "${model.conditionLabel}  ${model.highLowText}" else model.conditionLabel
            views.setImageViewBitmap(
                R.id.widget_condition_label,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = subLabel,
                    textSizeSp = panelBudget.conditionTextSizeSp,
                    colorArgb = secondaryTextColor,
                    fontWeight = WidgetTypography.SECONDARY_TEXT_WEIGHT,
                    maxWidthDp = panelBudget.conditionMaxWidthDp,
                    densityDpi = DisplayMetrics.DENSITY_XHIGH,
                    softShadow = softShadow,
                    autoFitMinTextSizeSp = 9f
                )
            )

            bindHourlyTray(
                context = context,
                views = views,
                items = model.hourlyItems,
                maxCount = if (isTall) 5 else 3,
                includePop = false,
                trayFillColor = trayFillColor,
                activeBoxFillColor = activeHourlyFillColor,
                primaryTextColor = primaryTextColor,
                mutedTextColor = mutedTextColor,
                activePrimaryTextColor = activeHourlyPrimaryText,
                activeMutedTextColor = activeHourlyMutedText,
                popTextColor = popTextColor,
                isLightSurface = isLightSurface,
                activeIsLightSurface = activeHourlyIsLight,
                softShadow = softShadow
            )
        }

        return views
    }

    internal data class WidgetSurfaceColors(
        val myPalette: WidgetMaterialYouPalette,
        val glassOpacity: Float,
        val isLightSurface: Boolean,
        val softShadow: Boolean,
        val primaryTextColor: Int,
        val secondaryTextColor: Int,
        val mutedTextColor: Int,
        val popTextColor: Int,
        val iconControlTint: Int,
        val trayFillColor: Int,
        val activeHourlyFillColor: Int,
        val activeHourlyPrimaryText: Int,
        val activeHourlyMutedText: Int,
        val activeHourlyIsLight: Boolean
    )

    private fun resolveSurfaceColors(
        context: Context,
        config: WidgetConfig,
        isSystemDark: Boolean
    ): WidgetSurfaceColors {
        val myPalette = WidgetCanvasRenderer.resolveMaterialYouPalette(context, isSystemDark)
        return resolveSurfaceColorsFromPalette(myPalette, config, isSystemDark)
    }

    internal fun resolveSurfaceColorsFromPalette(
        myPalette: WidgetMaterialYouPalette,
        config: WidgetConfig,
        isSystemDark: Boolean
    ): WidgetSurfaceColors {
        val glassOpacity = config.glassOpacity.coerceIn(0.15f, 0.95f)
        val isMaterialYou = config.style == WidgetStyle.MATERIAL_YOU
        val isFrosted = config.style == WidgetStyle.FROSTED_GLASS
        val isTransparent = config.style == WidgetStyle.TRANSPARENT
        val isLightSurface = when (config.style) {
            WidgetStyle.MATERIAL_YOU -> myPalette.isLightSurface
            WidgetStyle.FROSTED_GLASS -> myPalette.isLightSurface && glassOpacity >= 0.55f
            WidgetStyle.TRANSPARENT, WidgetStyle.WEATHER_EXPRESSIVE -> false
        }
        val softShadow = isTransparent || (isFrosted && !isLightSurface)
        // 半透明・透過スタイルを含め、文字色は常に不透明 (alpha=255) にして背景の透過が文字に波及しないようにする
        val opaqueLightPrimary = WidgetCanvasRenderer.withAlpha(myPalette.primaryTextColor, 255)
        val opaqueLightSecondary = WidgetCanvasRenderer.withAlpha(myPalette.secondaryTextColor, 255)
        val opaqueDarkSecondary = 0xFFF0F4F8.toInt()
        val opaqueDarkMuted = 0xFFE2E8F0.toInt()
        val primaryTextColor = if (isMaterialYou || (isFrosted && isLightSurface)) {
            opaqueLightPrimary
        } else {
            Color.WHITE
        }
        val secondaryTextColor = if (isMaterialYou || (isFrosted && isLightSurface)) {
            opaqueLightSecondary
        } else {
            opaqueDarkSecondary
        }
        val mutedTextColor = if (isMaterialYou || (isFrosted && isLightSurface)) {
            opaqueLightSecondary
        } else {
            opaqueDarkMuted
        }
        val popTextColor = WidgetCanvasRenderer.withAlpha(
            when {
                isMaterialYou || (isFrosted && isLightSurface) -> myPalette.accentColor
                isFrosted -> WidgetCanvasRenderer.blendColors(myPalette.accentColor, Color.WHITE, 0.35f)
                else -> 0xFF90CAF9.toInt()
            },
            255
        )
        val iconControlTint = if (isLightSurface) primaryTextColor else Color.WHITE
        val trayFillColor = when (config.style) {
            WidgetStyle.MATERIAL_YOU -> myPalette.trayColor
            WidgetStyle.FROSTED_GLASS -> {
                val base = if (isSystemDark) myPalette.trayColor else Color.WHITE
                val trayAlpha = if (isLightSurface) {
                    (glassOpacity * 170f).toInt().coerceIn(56, 175)
                } else {
                    (glassOpacity * 115f + 34f).toInt().coerceIn(42, 148)
                }
                WidgetCanvasRenderer.withAlpha(base, trayAlpha)
            }
            WidgetStyle.TRANSPARENT -> Color.TRANSPARENT
            WidgetStyle.WEATHER_EXPRESSIVE -> 0x26FFFFFF
        }
        val activeHourlyFillColor = when (config.style) {
            WidgetStyle.MATERIAL_YOU -> myPalette.primaryContainerColor
            WidgetStyle.FROSTED_GLASS -> {
                val base = if (isSystemDark) myPalette.primaryContainerColor else Color.WHITE
                val alpha = if (isLightSurface) {
                    (glassOpacity * 210f).toInt().coerceIn(85, 220)
                } else {
                    (glassOpacity * 145f + 54f).toInt().coerceIn(64, 190)
                }
                WidgetCanvasRenderer.withAlpha(base, alpha)
            }
            WidgetStyle.TRANSPARENT -> 0x2EFFFFFF
            WidgetStyle.WEATHER_EXPRESSIVE -> 0x48FFFFFF
        }
        val activeHourlyPrimaryText = if (isMaterialYou || (isFrosted && isLightSurface)) {
            WidgetCanvasRenderer.withAlpha(myPalette.onPrimaryContainerColor, 255)
        } else {
            Color.WHITE
        }
        val activeHourlyMutedText = if (isMaterialYou || (isFrosted && isLightSurface)) {
            WidgetCanvasRenderer.withAlpha(myPalette.onPrimaryContainerColor, 255)
        } else {
            0xFFECF2F8.toInt()
        }
        return WidgetSurfaceColors(
            myPalette = myPalette,
            glassOpacity = glassOpacity,
            isLightSurface = isLightSurface,
            softShadow = softShadow,
            primaryTextColor = primaryTextColor,
            secondaryTextColor = secondaryTextColor,
            mutedTextColor = mutedTextColor,
            popTextColor = popTextColor,
            iconControlTint = iconControlTint,
            trayFillColor = trayFillColor,
            activeHourlyFillColor = activeHourlyFillColor,
            activeHourlyPrimaryText = activeHourlyPrimaryText,
            activeHourlyMutedText = activeHourlyMutedText,
            activeHourlyIsLight = isLightSurface
        )
    }

    private fun applyShapeSurfaceTint(
        views: RemoteViews,
        imageViewId: Int,
        drawableRes: Int,
        fillColorArgb: Int
    ) {
        val opaqueRgb = Color.rgb(
            Color.red(fillColorArgb),
            Color.green(fillColorArgb),
            Color.blue(fillColorArgb)
        )
        views.setImageViewResource(imageViewId, drawableRes)
        views.setInt(imageViewId, "setColorFilter", opaqueRgb)
        views.setInt(imageViewId, "setImageAlpha", Color.alpha(fillColorArgb))
    }

    private fun bindAlertBanner(
        context: Context,
        views: RemoteViews,
        alertBanner: WidgetAlertBanner?,
        maxWidthDp: Float
    ) {
        if (alertBanner == null || alertBanner.headline.isBlank()) {
            views.setViewVisibility(R.id.widget_alert_banner, View.GONE)
            return
        }
        views.setViewVisibility(R.id.widget_alert_banner, View.VISIBLE)
        applyShapeSurfaceTint(
            views = views,
            imageViewId = R.id.widget_alert_bg,
            drawableRes = R.drawable.widget_pill_alert,
            fillColorArgb = WidgetCanvasRenderer.withAlpha(alertBanner.badgeColorArgb, 230)
        )
        views.setImageViewBitmap(
            R.id.widget_alert_text,
            WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                context = context,
                text = "⚠ ${alertBanner.headline}",
                textSizeSp = WidgetTypography.ALERT_TEXT_SIZE_SP,
                colorArgb = Color.WHITE,
                fontWeight = WidgetTypography.ALERT_TEXT_WEIGHT,
                maxWidthDp = maxWidthDp,
                densityDpi = DisplayMetrics.DENSITY_XHIGH,
                softShadow = false
            )
        )
    }

    private fun bindHourlyTray(
        context: Context,
        views: RemoteViews,
        items: List<WidgetHourlyItem>,
        maxCount: Int,
        includePop: Boolean,
        trayFillColor: Int,
        activeBoxFillColor: Int,
        primaryTextColor: Int,
        mutedTextColor: Int,
        activePrimaryTextColor: Int,
        activeMutedTextColor: Int,
        popTextColor: Int,
        isLightSurface: Boolean,
        activeIsLightSurface: Boolean,
        softShadow: Boolean,
        tallScale: Boolean = false
    ) {
        if (items.isEmpty()) {
            views.setViewVisibility(R.id.widget_hourly_tray, View.GONE)
            return
        }
        views.setViewVisibility(R.id.widget_hourly_tray, View.VISIBLE)
        val cols = listOf(
            HourlySlotIds(R.id.hourly_col_0, R.id.hourly_box_bg_0, R.id.hourly_time_0, R.id.hourly_icon_0, R.id.hourly_pop_0, R.id.hourly_temp_0),
            HourlySlotIds(R.id.hourly_col_1, R.id.hourly_box_bg_1, R.id.hourly_time_1, R.id.hourly_icon_1, R.id.hourly_pop_1, R.id.hourly_temp_1),
            HourlySlotIds(R.id.hourly_col_2, R.id.hourly_box_bg_2, R.id.hourly_time_2, R.id.hourly_icon_2, R.id.hourly_pop_2, R.id.hourly_temp_2),
            HourlySlotIds(R.id.hourly_col_3, R.id.hourly_box_bg_3, R.id.hourly_time_3, R.id.hourly_icon_3, R.id.hourly_pop_3, R.id.hourly_temp_3),
            HourlySlotIds(R.id.hourly_col_4, R.id.hourly_box_bg_4, R.id.hourly_time_4, R.id.hourly_icon_4, R.id.hourly_pop_4, R.id.hourly_temp_4),
            HourlySlotIds(R.id.hourly_col_5, R.id.hourly_box_bg_5, R.id.hourly_time_5, R.id.hourly_icon_5, R.id.hourly_pop_5, R.id.hourly_temp_5)
        )
        val timeTextSizeSp = if (tallScale) 12.5f else WidgetTypography.META_TEXT_SIZE_SP
        val popTextSizeSp = if (tallScale) 11.5f else WidgetTypography.HOURLY_POP_SIZE_SP
        val tempTextSizeSp = if (tallScale) 16f else WidgetTypography.HOURLY_TEMP_SIZE_SP
        val count = maxCount.coerceAtMost(cols.size)
        for (i in 0 until count) {
            val ids = cols[i]
            val item = items.getOrNull(i)
            if (item == null) {
                views.setViewVisibility(ids.col, View.INVISIBLE)
                continue
            }
            val isNow = i == 0
            val boxFill = if (isNow) activeBoxFillColor else trayFillColor
            val colPrimary = if (isNow) activePrimaryTextColor else primaryTextColor
            val colMuted = if (isNow) activeMutedTextColor else mutedTextColor
            val colLight = if (isNow) activeIsLightSurface else isLightSurface
            views.setViewVisibility(ids.col, View.VISIBLE)
            applyShapeSurfaceTint(
                views = views,
                imageViewId = ids.boxBg,
                drawableRes = R.drawable.widget_hourly_box,
                fillColorArgb = boxFill
            )
            views.setImageViewBitmap(
                ids.time,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = item.timeLabel,
                    textSizeSp = timeTextSizeSp,
                    colorArgb = colMuted,
                    fontWeight = if (isNow) WidgetTypography.META_ACTIVE_WEIGHT else WidgetTypography.META_TEXT_WEIGHT,
                    densityDpi = DisplayMetrics.DENSITY_XHIGH,
                    softShadow = softShadow
                )
            )
            val iconRes = WeatherIconHelper.getConditionDrawable(item.condition, item.isDay)
            val tint = WidgetCanvasRenderer.getConditionIconTint(item.condition, item.isDay, colLight)
            views.setImageViewResource(ids.icon, iconRes)
            views.setInt(ids.icon, "setColorFilter", tint)
            if (includePop) {
                // 常に高さを保持し、全カラムの気温ベースラインを水平に揃える
                views.setViewVisibility(ids.pop, View.VISIBLE)
                views.setImageViewBitmap(
                    ids.pop,
                    WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                        context = context,
                        text = item.precipProbText.ifEmpty { " " },
                        textSizeSp = popTextSizeSp,
                        colorArgb = popTextColor,
                        fontWeight = WidgetTypography.HOURLY_POP_WEIGHT,
                        densityDpi = DisplayMetrics.DENSITY_XHIGH,
                        softShadow = false
                    )
                )
            }
            views.setImageViewBitmap(
                ids.temp,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = item.tempText,
                    textSizeSp = tempTextSizeSp,
                    colorArgb = colPrimary,
                    fontWeight = WidgetTypography.HOURLY_TEMP_WEIGHT,
                    densityDpi = DisplayMetrics.DENSITY_XHIGH,
                    softShadow = softShadow
                )
            )
        }
    }

    private fun bindDailyTray(
        context: Context,
        views: RemoteViews,
        items: List<WidgetDailyItem>,
        weekMin: Int,
        weekMax: Int,
        style: WidgetStyle,
        myPalette: WidgetMaterialYouPalette,
        isSystemDark: Boolean,
        primaryTextColor: Int,
        mutedTextColor: Int,
        isLightSurface: Boolean,
        softShadow: Boolean
    ) {
        if (items.isEmpty()) {
            views.setViewVisibility(R.id.widget_daily_tray, View.GONE)
            return
        }
        views.setViewVisibility(R.id.widget_daily_tray, View.VISIBLE)
        val useMaterialYouColors = style == WidgetStyle.MATERIAL_YOU || style == WidgetStyle.FROSTED_GLASS
        val dividerColor = when {
            useMaterialYouColors && isLightSurface -> WidgetCanvasRenderer.withAlpha(myPalette.accentColor, 48)
            useMaterialYouColors -> WidgetCanvasRenderer.withAlpha(myPalette.accentColor, 68)
            else -> Color.argb(72, 255, 255, 255)
        }
        applyShapeSurfaceTint(
            views = views,
            imageViewId = R.id.widget_daily_divider,
            drawableRes = R.drawable.widget_pill_white,
            fillColorArgb = dividerColor
        )

        val rows = listOf(
            DailyRowIds(R.id.daily_row_0, R.id.daily_day_0, R.id.daily_icon_0, R.id.daily_min_0, R.id.daily_bar_0, R.id.daily_max_0),
            DailyRowIds(R.id.daily_row_1, R.id.daily_day_1, R.id.daily_icon_1, R.id.daily_min_1, R.id.daily_bar_1, R.id.daily_max_1),
            DailyRowIds(R.id.daily_row_2, R.id.daily_day_2, R.id.daily_icon_2, R.id.daily_min_2, R.id.daily_bar_2, R.id.daily_max_2),
            DailyRowIds(R.id.daily_row_3, R.id.daily_day_3, R.id.daily_icon_3, R.id.daily_min_3, R.id.daily_bar_3, R.id.daily_max_3),
            DailyRowIds(R.id.daily_row_4, R.id.daily_day_4, R.id.daily_icon_4, R.id.daily_min_4, R.id.daily_bar_4, R.id.daily_max_4),
            DailyRowIds(R.id.daily_row_5, R.id.daily_day_5, R.id.daily_icon_5, R.id.daily_min_5, R.id.daily_bar_5, R.id.daily_max_5),
            DailyRowIds(R.id.daily_row_6, R.id.daily_day_6, R.id.daily_icon_6, R.id.daily_min_6, R.id.daily_bar_6, R.id.daily_max_6)
        )
        val (trackColor, pillColor) = when (style) {
            WidgetStyle.MATERIAL_YOU, WidgetStyle.FROSTED_GLASS -> {
                val track = WidgetCanvasRenderer.withAlpha(
                    myPalette.accentColor,
                    if (isLightSurface) 62 else 78
                )
                val indicator = if (isSystemDark || isLightSurface) {
                    myPalette.accentColor
                } else {
                    WidgetCanvasRenderer.blendColors(myPalette.accentColor, Color.WHITE, 0.42f)
                }
                track to indicator
            }
            WidgetStyle.TRANSPARENT, WidgetStyle.WEATHER_EXPRESSIVE -> {
                Color.argb(64, 255, 255, 255) to Color.rgb(228, 236, 244)
            }
        }
        for (i in rows.indices) {
            val ids = rows[i]
            val item = items.getOrNull(i)
            if (item == null) {
                views.setViewVisibility(ids.row, View.GONE)
                continue
            }
            views.setViewVisibility(ids.row, View.VISIBLE)
            views.setImageViewBitmap(
                ids.day,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = item.dayLabel,
                    textSizeSp = WidgetTypography.DAILY_TEXT_SIZE_SP,
                    colorArgb = mutedTextColor,
                    fontWeight = WidgetTypography.DAILY_LABEL_WEIGHT,
                    maxWidthDp = 36f,
                    densityDpi = DisplayMetrics.DENSITY_HIGH,
                    softShadow = softShadow
                )
            )
            val iconRes = WeatherIconHelper.getConditionDrawable(item.condition, isDay = true)
            val tint = WidgetCanvasRenderer.getConditionIconTint(item.condition, isDay = true, isLightSurface)
            views.setImageViewResource(ids.icon, iconRes)
            views.setInt(ids.icon, "setColorFilter", tint)
            views.setImageViewBitmap(
                ids.min,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = item.minTempVal.toString(),
                    textSizeSp = WidgetTypography.DAILY_TEXT_SIZE_SP,
                    colorArgb = mutedTextColor,
                    fontWeight = WidgetTypography.DAILY_LABEL_WEIGHT,
                    maxWidthDp = 26f,
                    densityDpi = DisplayMetrics.DENSITY_HIGH,
                    softShadow = softShadow
                )
            )
            views.setImageViewBitmap(
                ids.bar,
                WidgetCanvasRenderer.renderTempRangeBarBitmap(
                    dayMin = item.minTempVal,
                    dayMax = item.maxTempVal,
                    weekMin = weekMin,
                    weekMax = weekMax,
                    trackColorArgb = trackColor,
                    pillColorArgb = pillColor
                )
            )
            views.setImageViewBitmap(
                ids.max,
                WidgetCanvasRenderer.renderGoogleSansTextBitmap(
                    context = context,
                    text = item.maxTempVal.toString(),
                    textSizeSp = WidgetTypography.DAILY_TEXT_SIZE_SP,
                    colorArgb = primaryTextColor,
                    fontWeight = WidgetTypography.DAILY_MAX_WEIGHT,
                    maxWidthDp = 26f,
                    densityDpi = DisplayMetrics.DENSITY_HIGH,
                    softShadow = softShadow
                )
            )
        }
    }

    private fun createOpenAppPendingIntent(
        context: Context,
        appWidgetId: Int,
        model: WidgetUiModel
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_WIDGET_CITY
            data = android.net.Uri.parse("expressiveweather://widget/$appWidgetId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WIDGET_ID, appWidgetId)
            putExtra(EXTRA_WIDGET_SELECT_CURRENT, model.isCurrentLocation)
            if (!model.isCurrentLocation) {
                WeatherRepository.encodeCityJson(model.targetCity)?.let { cityJson ->
                    putExtra(WeatherRepository.EXTRA_CITY_JSON, cityJson)
                }
            }
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, REQUEST_OPEN_BASE + appWidgetId, intent, flags)
    }

    private fun createOpenRadarPendingIntent(
        context: Context,
        appWidgetId: Int,
        city: City
    ): PendingIntent {
        val intent = Intent(context, RadarDetailActivity::class.java).apply {
            action = ACTION_OPEN_WIDGET_RADAR
            data = android.net.Uri.parse("expressiveweather://widget_radar/$appWidgetId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WIDGET_ID, appWidgetId)
            putExtra("city_name", city.name)
            putExtra("extra_lat", city.latitude)
            putExtra("extra_lon", city.longitude)
            WeatherRepository.encodeCityJson(city)?.let { cityJson ->
                putExtra(WeatherRepository.EXTRA_CITY_JSON, cityJson)
            }
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, REQUEST_RADAR_BASE + appWidgetId, intent, flags)
    }

    private fun createOpenClockPendingIntent(
        context: Context,
        appWidgetId: Int,
        model: WidgetUiModel
    ): PendingIntent {
        val alarmIntent = Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val hasClockApp = try {
            context.packageManager.resolveActivity(alarmIntent, 0) != null
        } catch (_: Exception) {
            false
        }
        if (!hasClockApp) {
            return createOpenAppPendingIntent(context, appWidgetId, model)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, REQUEST_CLOCK_BASE + appWidgetId, alarmIntent, flags)
    }

    private fun createSettingsPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, REQUEST_CONFIG_BASE + appWidgetId, intent, flags)
    }

    private fun createRepository(context: Context): WeatherRepository {
        val db = WeatherDatabase.getInstance(context)
        return WeatherRepository(
            weatherDao = db.weatherDao(),
            savedCityDao = db.savedCityDao(),
            context = context
        )
    }

    private data class HourlySlotIds(val col: Int, val boxBg: Int, val time: Int, val icon: Int, val pop: Int, val temp: Int)
    private data class DailyRowIds(val row: Int, val day: Int, val icon: Int, val min: Int, val bar: Int, val max: Int)

    const val EXTRA_WIDGET_ID = "extra_widget_id"
    const val ACTION_OPEN_WIDGET_CITY = "io.github.nemynew.expressiveweather.action.OPEN_WIDGET_CITY"
    const val ACTION_OPEN_WIDGET_RADAR = "io.github.nemynew.expressiveweather.action.OPEN_WIDGET_RADAR"
    const val EXTRA_WIDGET_SELECT_CURRENT = "extra_widget_select_current"
    private const val REQUEST_OPEN_BASE = 20_000
    private const val REQUEST_CONFIG_BASE = 40_000
    private const val REQUEST_RADAR_BASE = 60_000
    private const val REQUEST_CLOCK_BASE = 80_000
}
