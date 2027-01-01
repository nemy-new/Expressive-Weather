package io.github.nemynew.expressiveweather.ui.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 時計＋天気ウィジェットで「Google Sans Flex（ビットマップ描画）」モードが有効なウィジェットが
 * 1つ以上配置されている場合のみ、毎分 00 秒および画面復帰時に時刻画像を更新するオンデマンドティッカー。
 *
 * デフォルトの OS ネイティブ `<TextClock>` モードのみの場合は一切のアラーム・レシーバーを稼働させず、
 * 遅延ゼロ・電池消費ゼロを維持する。
 */
object WidgetClockTicker {
    private const val TAG = "WidgetClockTicker"
    const val ACTION_CLOCK_TICK = "io.github.nemynew.expressiveweather.action.CLOCK_TICK"
    private const val REQUEST_CLOCK_TICK = 91_234

    private val receiverRegistered = AtomicBoolean(false)

    private val systemTickReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action ?: return
            if (action == Intent.ACTION_TIME_TICK ||
                action == Intent.ACTION_SCREEN_ON ||
                action == Intent.ACTION_USER_PRESENT
            ) {
                val appCtx = context.applicationContext
                if (!hasActiveBitmapClockWidget(appCtx)) {
                    stop(appCtx)
                    return
                }
                scheduleNextMinuteAlarm(appCtx)
                WeatherWidgetUpdater.updateBitmapClockWidgetsAsync(appCtx)
            }
        }
    }

    /**
     * 現在配置されている時計ウィジェットの中に、Google Sans Flex（ビットマップ）モードが有効なものがあるか判定する。
     */
    fun hasActiveBitmapClockWidget(context: Context): Boolean {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return false
        val ids = try {
            manager.getAppWidgetIds(ComponentName(appCtx, WeatherWidgetClockProvider::class.java))
        } catch (_: Exception) {
            IntArray(0)
        }
        return ids.any { id ->
            WidgetPreferences.getConfig(appCtx, id, WidgetStyle.MATERIAL_YOU).useGoogleSansClockFont
        }
    }

    /**
     * アクティブなウィジェット設定に合わせてティッカーを開始または完全停止する。
     */
    fun syncWithActiveWidgets(context: Context) {
        val appCtx = context.applicationContext
        if (hasActiveBitmapClockWidget(appCtx)) {
            registerReceiverIfNeeded(appCtx)
            scheduleNextMinuteAlarm(appCtx)
        } else {
            stop(appCtx)
        }
    }

    /**
     * AlarmManager からの毎分ティック受信時に呼ばれる（WeatherWidgetClockProvider.onReceive 経由）。
     */
    suspend fun onAlarmTick(context: Context) {
        val appCtx = context.applicationContext
        if (!hasActiveBitmapClockWidget(appCtx)) {
            stop(appCtx)
            return
        }
        registerReceiverIfNeeded(appCtx)
        scheduleNextMinuteAlarm(appCtx)
        WeatherWidgetUpdater.updateBitmapClockWidgets(appCtx)
    }

    fun stop(context: Context) {
        val appCtx = context.applicationContext
        unregisterReceiverIfNeeded(appCtx)
        cancelLegacyAlarms(appCtx)
    }

    fun cancelLegacyAlarms(context: Context) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appCtx, WeatherWidgetClockProvider::class.java).apply {
            action = ACTION_CLOCK_TICK
        }
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val existing = PendingIntent.getBroadcast(appCtx, REQUEST_CLOCK_TICK, intent, flags)
        if (existing != null) {
            try {
                alarmManager.cancel(existing)
                existing.cancel()
            } catch (_: Exception) {
            }
        }
    }

    internal fun computeNextMinuteTriggerMillis(nowMillis: Long): Long {
        val remainder = nowMillis % 60_000L
        val delay = if (remainder == 0L) 60_000L else (60_000L - remainder)
        return nowMillis + delay + 150L
    }

    private fun registerReceiverIfNeeded(appCtx: Context) {
        if (!receiverRegistered.compareAndSet(false, true)) return
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(
                appCtx,
                systemTickReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (e: Exception) {
            receiverRegistered.set(false)
            Log.w(TAG, "Failed registering clock tick receiver: ${e.message}")
        }
    }

    private fun unregisterReceiverIfNeeded(appCtx: Context) {
        if (!receiverRegistered.compareAndSet(true, false)) return
        try {
            appCtx.unregisterReceiver(systemTickReceiver)
        } catch (_: Exception) {
        }
    }

    private fun scheduleNextMinuteAlarm(appCtx: Context) {
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appCtx, WeatherWidgetClockProvider::class.java).apply {
            action = ACTION_CLOCK_TICK
        }
        val pi = PendingIntent.getBroadcast(
            appCtx,
            REQUEST_CLOCK_TICK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = computeNextMinuteTriggerMillis(System.currentTimeMillis())
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
            } catch (_: Exception) {
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed scheduling clock tick alarm: ${e.message}")
        }
    }
}
