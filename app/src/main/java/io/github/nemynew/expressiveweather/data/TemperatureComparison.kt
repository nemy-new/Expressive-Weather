package io.github.nemynew.expressiveweather.data

/**
 * 前日との気温差スナップショット (#39)。
 * 数値はすべて指定された [TemperatureUnit] に変換済み。
 */
data class TemperatureComparison(
    val isComparedToYesterday: Boolean,
    val maxDelta: Int,
    val minDelta: Int,
    val baselineMax: Int,
    val baselineMin: Int,
    val sameHourDelta: Int? = null,
    val baselineSameHour: Int? = null
) {
    val maxDeltaFormatted: String get() = formatSignedTempDelta(maxDelta)
    val minDeltaFormatted: String get() = formatSignedTempDelta(minDelta)
    val sameHourDeltaFormatted: String? get() = sameHourDelta?.let { formatSignedTempDelta(it) }
}

fun formatSignedTempDelta(delta: Int): String = when {
    delta > 0 -> "+$delta°"
    delta < 0 -> "$delta°"
    else -> "±0°"
}

/**
 * 今日の気温と前日 ([WeatherData.yesterdayWeather]) の比較を算出する。
 */
fun WeatherData.yesterdayComparison(unit: TemperatureUnit): TemperatureComparison? {
    val yesterday = yesterdayWeather ?: return null
    val todayMaxC = dailyForecast.firstOrNull()?.maxTempC ?: maxTempC
    val todayMinC = dailyForecast.firstOrNull()?.minTempC ?: minTempC
    return TemperatureComparison(
        isComparedToYesterday = true,
        maxDelta = unit.convertDelta(todayMaxC, yesterday.maxTempC),
        minDelta = unit.convertDelta(todayMinC, yesterday.minTempC),
        baselineMax = unit.convert(yesterday.maxTempC),
        baselineMin = unit.convert(yesterday.minTempC),
        sameHourDelta = yesterday.sameHourTempC?.let { unit.convertDelta(currentTempC, it) },
        baselineSameHour = yesterday.sameHourTempC?.let { unit.convert(it) }
    )
}

/**
 * 週間予報の任意の日 ([dayIndex]) とその前日の気温差を算出する。
 * - `dayIndex == 0`: [yesterdayComparison] を使用
 * - `dayIndex >= 1`: `dailyForecast[dayIndex - 1]` と比較
 */
fun WeatherData.dayComparison(dayIndex: Int, unit: TemperatureUnit): TemperatureComparison? {
    if (dayIndex == 0) return yesterdayComparison(unit)
    val target = dailyForecast.getOrNull(dayIndex) ?: return null
    val prev = dailyForecast.getOrNull(dayIndex - 1) ?: return null
    return TemperatureComparison(
        isComparedToYesterday = false,
        maxDelta = unit.convertDelta(target.maxTempC, prev.maxTempC),
        minDelta = unit.convertDelta(target.minTempC, prev.minTempC),
        baselineMax = unit.convert(prev.maxTempC),
        baselineMin = unit.convert(prev.minTempC)
    )
}

object TemperatureComparisonLabels {
    fun vsYesterday(language: AppLanguage): String = when (language) {
        AppLanguage.JAPANESE -> "前日比"
        AppLanguage.KOREAN -> "어제보다"
        AppLanguage.SIMPLIFIED_CHINESE -> "较昨日"
        AppLanguage.TRADITIONAL_CHINESE -> "較昨日"
        AppLanguage.ENGLISH -> "vs. Yesterday"
        AppLanguage.SPANISH -> "vs. ayer"
        AppLanguage.FRENCH -> "vs hier"
        AppLanguage.PORTUGUESE -> "vs. ontem"
        AppLanguage.RUSSIAN -> "к вчера"
        AppLanguage.VIETNAMESE -> "So với hôm qua"
        AppLanguage.ITALIAN -> "vs ieri"
    }

    fun vsPreviousDay(language: AppLanguage): String = when (language) {
        AppLanguage.JAPANESE -> "前日比"
        AppLanguage.KOREAN -> "전일 대비"
        AppLanguage.SIMPLIFIED_CHINESE -> "较前一日"
        AppLanguage.TRADITIONAL_CHINESE -> "較前一日"
        AppLanguage.ENGLISH -> "vs. Prev. Day"
        AppLanguage.SPANISH -> "vs. día ant."
        AppLanguage.FRENCH -> "vs veille"
        AppLanguage.PORTUGUESE -> "vs. dia ant."
        AppLanguage.RUSSIAN -> "к пред. дню"
        AppLanguage.VIETNAMESE -> "So với hôm trước"
        AppLanguage.ITALIAN -> "vs giorno prec."
    }

    fun sameHour(language: AppLanguage): String = when (language) {
        AppLanguage.JAPANESE -> "同時刻"
        AppLanguage.KOREAN -> "동시간"
        AppLanguage.SIMPLIFIED_CHINESE -> "同时刻"
        AppLanguage.TRADITIONAL_CHINESE -> "同時刻"
        AppLanguage.ENGLISH -> "Same hour"
        AppLanguage.SPANISH -> "Misma hora"
        AppLanguage.FRENCH -> "Même heure"
        AppLanguage.PORTUGUESE -> "Mesma hora"
        AppLanguage.RUSSIAN -> "В этот час"
        AppLanguage.VIETNAMESE -> "Cùng giờ"
        AppLanguage.ITALIAN -> "Stessa ora"
    }

    fun highShort(language: AppLanguage): String = when (language) {
        AppLanguage.JAPANESE -> "最高"
        AppLanguage.KOREAN -> "최고"
        AppLanguage.SIMPLIFIED_CHINESE -> "最高"
        AppLanguage.TRADITIONAL_CHINESE -> "最高"
        AppLanguage.ENGLISH -> "High"
        AppLanguage.SPANISH -> "Máx"
        AppLanguage.FRENCH -> "Max"
        AppLanguage.PORTUGUESE -> "Máx"
        AppLanguage.RUSSIAN -> "Макс"
        AppLanguage.VIETNAMESE -> "Cao nhất"
        AppLanguage.ITALIAN -> "Max"
    }

    fun lowShort(language: AppLanguage): String = when (language) {
        AppLanguage.JAPANESE -> "最低"
        AppLanguage.KOREAN -> "최저"
        AppLanguage.SIMPLIFIED_CHINESE -> "最低"
        AppLanguage.TRADITIONAL_CHINESE -> "最低"
        AppLanguage.ENGLISH -> "Low"
        AppLanguage.SPANISH -> "Mín"
        AppLanguage.FRENCH -> "Min"
        AppLanguage.PORTUGUESE -> "Mín"
        AppLanguage.RUSSIAN -> "Мин"
        AppLanguage.VIETNAMESE -> "Thấp nhất"
        AppLanguage.ITALIAN -> "Min"
    }

    fun baselineDayShort(isYesterday: Boolean, language: AppLanguage): String = if (isYesterday) {
        when (language) {
            AppLanguage.JAPANESE -> "昨日"
            AppLanguage.KOREAN -> "어제"
            AppLanguage.SIMPLIFIED_CHINESE -> "昨日"
            AppLanguage.TRADITIONAL_CHINESE -> "昨日"
            AppLanguage.ENGLISH -> "Yest."
            AppLanguage.SPANISH -> "Ayer"
            AppLanguage.FRENCH -> "Hier"
            AppLanguage.PORTUGUESE -> "Ontem"
            AppLanguage.RUSSIAN -> "Вчера"
            AppLanguage.VIETNAMESE -> "Hôm qua"
            AppLanguage.ITALIAN -> "Ieri"
        }
    } else {
        when (language) {
            AppLanguage.JAPANESE -> "前日"
            AppLanguage.KOREAN -> "전일"
            AppLanguage.SIMPLIFIED_CHINESE -> "前日"
            AppLanguage.TRADITIONAL_CHINESE -> "前日"
            AppLanguage.ENGLISH -> "Prev."
            AppLanguage.SPANISH -> "Ant."
            AppLanguage.FRENCH -> "Veille"
            AppLanguage.PORTUGUESE -> "Ant."
            AppLanguage.RUSSIAN -> "Пред."
            AppLanguage.VIETNAMESE -> "Hôm trước"
            AppLanguage.ITALIAN -> "Prec."
        }
    }
}
