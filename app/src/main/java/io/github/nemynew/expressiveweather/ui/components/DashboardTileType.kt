package io.github.nemynew.expressiveweather.ui.components

import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.AppStrings

/**
 * タブレット・折りたたみ大画面用の統合ダッシュボードタイル種別。
 * 雨が降る見込み・時間別の天気・AI サマリーは最上部に全幅スリム配置し、
 * 週間予報・雨雲レーダー（2×1 / 任意 2×2）と既存 Bento 10 種（1×1）を 4 カラム自由配置グリッドで扱う。
 */
enum class DashboardTileType(
    val id: String,
    val defaultSpanX: Int,
    val defaultSpanY: Int,
    val supportsTallResize: Boolean = false,
    val bentoCardType: BentoCardType? = null
) {
    // --- 2x1 / 2x2 ワイドビジュアルタイル ---
    WEEKLY_FORECAST("weekly_forecast", defaultSpanX = 2, defaultSpanY = 1, supportsTallResize = false),
    RADAR("radar", defaultSpanX = 2, defaultSpanY = 2, supportsTallResize = true),

    // --- 1x1 Bento タイル ---
    WIND("wind", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.WIND),
    UV("uv", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.UV),
    AQI("aqi", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.AQI),
    HUMIDITY("humidity", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.HUMIDITY),
    SUN_CYCLE("sun_cycle", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.SUN_CYCLE),
    PRESSURE("pressure", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.PRESSURE),
    VISIBILITY("visibility", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.VISIBILITY),
    PRECIPITATION("precipitation", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.PRECIPITATION),
    COMFORT("comfort", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.COMFORT),
    MOON_PHASE("moon_phase", defaultSpanX = 1, defaultSpanY = 1, bentoCardType = BentoCardType.MOON_PHASE);

    fun getLocalizedTitle(strings: AppStrings, language: AppLanguage): String {
        bentoCardType?.let { return it.getLocalizedTitle(strings) }
        return when (this) {
            WEEKLY_FORECAST -> when (language) {
                AppLanguage.JAPANESE -> "週間予報"
                AppLanguage.KOREAN -> "주간 예보"
                AppLanguage.SIMPLIFIED_CHINESE -> "每周预报"
                AppLanguage.TRADITIONAL_CHINESE -> "每週預報"
                AppLanguage.ENGLISH -> "7-Day Forecast"
                AppLanguage.SPANISH -> "Pronóstico semanal"
                AppLanguage.FRENCH -> "Prévisions 7 jours"
                AppLanguage.PORTUGUESE -> "Previsão semanal"
                AppLanguage.RUSSIAN -> "Прогноз на 7 дней"
                AppLanguage.VIETNAMESE -> "Dự báo 7 ngày"
                AppLanguage.ITALIAN -> "Previsioni 7 giorni"
            }
            RADAR -> when (language) {
                AppLanguage.JAPANESE -> "雨雲レーダー"
                AppLanguage.KOREAN -> "강수 레이더"
                AppLanguage.SIMPLIFIED_CHINESE -> "降雨雷达"
                AppLanguage.TRADITIONAL_CHINESE -> "降雨雷達"
                AppLanguage.ENGLISH -> "Weather Radar"
                AppLanguage.SPANISH -> "Radar de lluvia"
                AppLanguage.FRENCH -> "Radar météo"
                AppLanguage.PORTUGUESE -> "Radar de chuva"
                AppLanguage.RUSSIAN -> "Радар осадков"
                AppLanguage.VIETNAMESE -> "Radar mưa"
                AppLanguage.ITALIAN -> "Radar meteo"
            }
            else -> id
        }
    }

    companion object {
        val DEFAULT_ORDER: List<DashboardTileType> = listOf(
            WEEKLY_FORECAST,
            RADAR,
            WIND,
            UV,
            AQI,
            HUMIDITY,
            SUN_CYCLE,
            PRESSURE,
            VISIBILITY,
            PRECIPITATION,
            COMFORT,
            MOON_PHASE
        )

        private val byId: Map<String, DashboardTileType> = entries.associateBy { it.id }

        fun fromId(id: String): DashboardTileType? = byId[id]

        fun fromBentoCardType(bento: BentoCardType): DashboardTileType =
            entries.first { it.bentoCardType == bento }

        /**
         * 既存のスマホ版 Bento 並び順を引き継ぎつつ、タブレット統合グリッドの初期順序を生成する。
         */
        fun defaultOrderFromBento(bentoOrder: List<BentoCardType>): List<DashboardTileType> {
            val wideHead = listOf(
                WEEKLY_FORECAST,
                RADAR
            )
            val bentoTiles = bentoOrder.map { fromBentoCardType(it) }
            return (wideHead + bentoTiles + DEFAULT_ORDER).distinct()
        }

        /**
         * 保存済み順序を正規化し、未知・廃止 ID 除外＋未登録タイルの末尾自動補完を行う。
         */
        fun normalizeOrder(saved: List<DashboardTileType>): List<DashboardTileType> {
            return (saved + DEFAULT_ORDER).distinct()
        }
    }
}
