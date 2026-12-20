package io.github.nemynew.expressiveweather.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StationWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshWorker.ensurePeriodicSchedule(context.applicationContext)
        WidgetRefreshWorker.enqueueRefresh(context.applicationContext)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val appCtx = context.applicationContext
        StationWidgetUpdater.update(appCtx, appWidgetManager, appWidgetIds)
        WidgetRefreshWorker.ensurePeriodicSchedule(appCtx)
        val pendingResult = goAsync()
        scope.launch {
            try {
                StationRepositoryRefresh.refresh(appCtx)
                StationWidgetUpdater.updateAll(appCtx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Station widget update failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        StationWidgetUpdater.updateAll(context.applicationContext)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val appCtx = context.applicationContext
        if (WeatherWidgetUpdater.getActiveWidgets(appCtx).isEmpty() && !StationWidgetUpdater.hasActiveWidgets(appCtx)) {
            WidgetRefreshWorker.cancelPeriodicSchedule(appCtx)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_LOCALE_CHANGED ||
            intent.action == Intent.ACTION_TIME_CHANGED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            StationWidgetUpdater.updateAll(context.applicationContext)
        }
    }

    private companion object {
        const val TAG = "StationWidgetProvider"
    }
}

private object StationRepositoryRefresh {
    suspend fun refresh(context: Context) {
        io.github.nemynew.expressiveweather.data.station.StationRepository
            .getInstance(context)
            .refreshIfDue()
    }
}
