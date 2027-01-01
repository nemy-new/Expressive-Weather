package io.github.nemynew.expressiveweather

import android.app.Application
import android.content.res.Configuration
import android.util.Log
import io.github.nemynew.expressiveweather.data.JmaMunicipalityResolver
import io.github.nemynew.expressiveweather.data.WeatherBackgroundUpdateManager
import io.github.nemynew.expressiveweather.data.WeatherRepository
import io.github.nemynew.expressiveweather.data.local.WeatherDatabase
import io.github.nemynew.expressiveweather.ui.widget.WeatherWidgetUpdater
import io.github.nemynew.expressiveweather.ui.widget.WidgetClockTicker
import io.github.nemynew.expressiveweather.ui.widget.WidgetRefreshWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ExpressiveWeather アプリケーションクラス
 * - コールドスタート直後は Room DB・直近都市キャッシュのプリウォームを最優先で IO 実行し、初回描画を最短化
 * - 定期更新・ウィジェット登録などのバックグラウンド系初期化は起動 2 秒後へ遅延して起動直後の CPU/IO 競合を防止
 */
class ExpressiveWeatherApp : Application() {

    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "ExpressiveWeatherApp onCreate: Scheduling prioritized async initialization...")

        val appCtx = applicationContext

        // 1. 最優先: Room DB と直近選択都市のキャッシュを IO スレッドで先行プリウォーム（メモリキャッシュ即時ヒット化）
        appInitScope.launch {
            try {
                val db = WeatherDatabase.getInstance(appCtx)
                val repo = WeatherRepository(
                    weatherDao = db.weatherDao(),
                    savedCityDao = db.savedCityDao(),
                    context = appCtx
                )
                val lastCity = repo.getLastSelectedCity()
                repo.getCachedWeatherOrNull(lastCity)
            } catch (t: Throwable) {
                Log.w(TAG, "Cache pre-warm skipped: ${t.message}")
            }
        }

        // 2. 自治体辞書を並列 IO ロードし、バックグラウンド常駐系は初回描画・通信の安定後に起動
        appInitScope.launch {
            JmaMunicipalityResolver.init(appCtx)
            delay(2_000L)
            WeatherBackgroundUpdateManager.init(appCtx)
            if (WeatherWidgetUpdater.getActiveWidgets(appCtx).isNotEmpty()) {
                WidgetRefreshWorker.ensurePeriodicSchedule(appCtx)
            }
            WidgetClockTicker.syncWithActiveWidgets(appCtx)
            WeatherWidgetUpdater.updateGeneratedWidgetPreviews(appCtx)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        WeatherWidgetUpdater.updateAllFromCacheAsync(applicationContext)
    }

    companion object {
        private const val TAG = "ExpressiveWeatherApp"
    }
}
