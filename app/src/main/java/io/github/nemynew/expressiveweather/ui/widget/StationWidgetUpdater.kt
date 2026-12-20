package io.github.nemynew.expressiveweather.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import android.widget.RemoteViews
import io.github.nemynew.expressiveweather.R
import io.github.nemynew.expressiveweather.data.StationStringsProvider
import io.github.nemynew.expressiveweather.data.WeatherCondition
import io.github.nemynew.expressiveweather.data.WeatherRepository
import io.github.nemynew.expressiveweather.data.station.StationObservation
import io.github.nemynew.expressiveweather.data.station.StationRepository
import io.github.nemynew.expressiveweather.data.station.StationUiState
import io.github.nemynew.expressiveweather.ui.components.formatStationTemperature
import io.github.nemynew.expressiveweather.ui.components.formatStationWind
import io.github.nemynew.expressiveweather.ui.screens.StationDetailActivity
import io.github.nemynew.expressiveweather.ui.screens.stationUpdatedText
import kotlin.math.roundToInt

object StationWidgetUpdater {

    fun hasActiveWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context.applicationContext) ?: return false
        return manager.getAppWidgetIds(
            ComponentName(context.applicationContext, StationWidgetProvider::class.java)
        ).isNotEmpty()
    }

    fun updateAll(context: Context) {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(appCtx, StationWidgetProvider::class.java))
        update(appCtx, manager, ids)
    }

    fun update(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val appCtx = context.applicationContext
        val repository = StationRepository.getInstance(appCtx)
        val state = repository.state.value
        val weatherRepository = WeatherRepository(context = appCtx)
        val language = weatherRepository.getLanguage()
        val strings = StationStringsProvider.get(language)
        val temperatureUnit = weatherRepository.getTemperatureUnit()
        val windSpeedUnit = weatherRepository.getWindSpeedUnit()
        val isSystemDark = (appCtx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        appWidgetIds.forEach { appWidgetId ->
            val config = WidgetPreferences.getConfig(appCtx, appWidgetId)
            val palette = WidgetCanvasRenderer.resolveMaterialYouPalette(appCtx, isSystemDark)
            val background = WidgetCanvasRenderer.renderBackgroundBitmap(
                context = appCtx,
                sizeTier = WidgetSizeTier.COMPACT,
                style = config.style,
                condition = WeatherCondition.CLEAR,
                isDay = true,
                isSystemDark = isSystemDark,
                myPalette = palette,
                glassOpacity = config.glassOpacity
            )

            val views = RemoteViews(appCtx.packageName, R.layout.widget_station)
            views.setImageViewBitmap(R.id.station_widget_bg, background)
            views.setTextColor(R.id.station_widget_title, palette.primaryTextColor)
            views.setTextColor(R.id.station_widget_updated, palette.secondaryTextColor)
            views.setTextColor(R.id.station_widget_temp, palette.primaryTextColor)
            views.setTextColor(R.id.station_widget_feels, palette.secondaryTextColor)
            views.setTextColor(R.id.station_widget_details1, palette.primaryTextColor)
            views.setTextColor(R.id.station_widget_details2, palette.secondaryTextColor)
            views.setTextViewText(R.id.station_widget_title, strings.label)

            bindState(
                views = views,
                state = state,
                strings = strings,
                temperatureUnit = temperatureUnit,
                windSpeedUnit = windSpeedUnit,
                language = language
            )

            val intent = Intent(appCtx, StationDetailActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                appCtx,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.station_widget_root, pendingIntent)
            manager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun bindState(
        views: RemoteViews,
        state: StationUiState,
        strings: io.github.nemynew.expressiveweather.data.StationStrings,
        temperatureUnit: io.github.nemynew.expressiveweather.data.TemperatureUnit,
        windSpeedUnit: io.github.nemynew.expressiveweather.data.WindSpeedUnit,
        language: io.github.nemynew.expressiveweather.data.AppLanguage
    ) {
        val observation = state.observation
        if (observation == null) {
            views.setTextViewText(
                R.id.station_widget_updated,
                if (state.isConfigured) strings.noData else strings.notConfigured
            )
            views.setTextViewText(R.id.station_widget_temp, "")
            views.setTextViewText(R.id.station_widget_feels, "")
            views.setTextViewText(R.id.station_widget_details1, "")
            views.setTextViewText(R.id.station_widget_details2, "")
            return
        }

        views.setTextViewText(R.id.station_widget_updated, stationUpdatedText(strings, state))
        views.setTextViewText(
            R.id.station_widget_temp,
            observation.outdoorTempC?.let { formatStationTemperature(it, temperatureUnit) }.orEmpty()
        )
        views.setTextViewText(
            R.id.station_widget_feels,
            observation.feelsLikeC?.let {
                "${strings.feelsLike} ${formatStationTemperature(it, temperatureUnit)}"
            }.orEmpty()
        )
        views.setTextViewText(R.id.station_widget_details1, detailsLineOne(observation, strings, windSpeedUnit, language))
        views.setTextViewText(R.id.station_widget_details2, detailsLineTwo(observation, strings))
        views.setViewVisibility(
            R.id.station_widget_feels,
            if (observation.feelsLikeC == null) View.GONE else View.VISIBLE
        )
    }

    private fun detailsLineOne(
        observation: StationObservation,
        strings: io.github.nemynew.expressiveweather.data.StationStrings,
        windSpeedUnit: io.github.nemynew.expressiveweather.data.WindSpeedUnit,
        language: io.github.nemynew.expressiveweather.data.AppLanguage
    ): String {
        val parts = buildList {
            observation.outdoorHumidity?.let { add("$it %") }
            observation.windSpeedKmH?.let {
                add("${formatStationWind(it, windSpeedUnit, language)} ${windSpeedUnit.getDisplayUnit(language)}")
            }
        }
        return parts.joinToString(" · ")
    }

    private fun detailsLineTwo(
        observation: StationObservation,
        strings: io.github.nemynew.expressiveweather.data.StationStrings
    ): String {
        val parts = buildList {
            observation.pressureRelativeHpa?.let { add("${it.roundToInt()} hPa") }
            observation.rainDailyMm?.let { add("${String.format(java.util.Locale.US, "%.1f", it)} mm") }
            observation.uvIndex?.let { add("UV ${String.format(java.util.Locale.US, "%.1f", it)}") }
        }
        return parts.joinToString(" · ")
    }
}
