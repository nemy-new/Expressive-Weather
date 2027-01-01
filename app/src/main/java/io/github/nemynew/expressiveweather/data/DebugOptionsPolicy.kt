package io.github.nemynew.expressiveweather.data

import android.content.SharedPreferences
import io.github.nemynew.expressiveweather.BuildConfig

/**
 * デバッグオプションの利用可否を一元管理するポリシー。
 *
 * リリースビルド（`BuildConfig.DEBUG == false`）では、バージョン連打によるアンロック、
 * デバッグ設定メニュー表示、および保存済みデバッグフラグ・シミュレーターの適用をすべて無効化する。
 */
object DebugOptionsPolicy {
    @Volatile
    internal var isEnabledOverrideForTest: Boolean? = null

    val isAvailable: Boolean
        get() = isEnabledOverrideForTest ?: BuildConfig.DEBUG

    fun isDebugUnlocked(prefs: SharedPreferences): Boolean {
        if (!isAvailable) return false
        return prefs.getBoolean("debug_settings_unlocked", false)
    }
}
