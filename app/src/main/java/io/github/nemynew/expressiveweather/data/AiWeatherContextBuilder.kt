package io.github.nemynew.expressiveweather.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Gemini Nano のトークン予算に応じて気象コンテキストの情報量を段階制御するティア。
 */
enum class ContextDetailTier {
    CORE,
    EXTENDED,
    FULL
}

/**
 * チャット画面で「現在 AI に渡している気象データ」を可視化するためのカテゴリバッジ。
 */
data class AiContextCategoryBadge(
    val id: String,
    val label: String,
    val summaryValue: String
)

/**
 * [WeatherData] から Android AICore (Gemini Nano) 向けの構造化気象コンテキスト、
 * クイック質問候補、およびデータ連携カテゴリ一覧を構築するビルダー。
 */
object AiWeatherContextBuilder {

    internal fun targetLanguageName(language: AppLanguage): String = when (language) {
        AppLanguage.JAPANESE -> "Japanese"
        AppLanguage.KOREAN -> "Korean"
        AppLanguage.ENGLISH -> "English"
        AppLanguage.SIMPLIFIED_CHINESE -> "Simplified Chinese"
        AppLanguage.TRADITIONAL_CHINESE -> "Traditional Chinese"
        AppLanguage.SPANISH -> "Spanish"
        AppLanguage.FRENCH -> "French"
        AppLanguage.PORTUGUESE -> "Portuguese"
        AppLanguage.RUSSIAN -> "Russian"
        AppLanguage.VIETNAMESE -> "Vietnamese"
        AppLanguage.ITALIAN -> "Italian"
    }

    /**
     * 指定ティアに応じた構造化気象コンテキスト文字列を構築する。
     */
    fun buildWeatherContext(
        weather: WeatherData,
        language: AppLanguage,
        temperatureUnit: TemperatureUnit,
        windSpeedUnit: WindSpeedUnit,
        detailTier: ContextDetailTier = ContextDetailTier.FULL
    ): String {
        val unitSym = temperatureUnit.symbol
        val deltaSuffix = if (temperatureUnit == TemperatureUnit.FAHRENHEIT) "°F" else "°C"
        val cur = temperatureUnit.convert(weather.currentTempC)
        val feels = temperatureUnit.convert(weather.feelsLikeC)
        val hi = temperatureUnit.convert(weather.maxTempC)
        val lo = temperatureUnit.convert(weather.minTempC)
        val dew = temperatureUnit.convert(weather.dewPointC)
        val swing = abs(hi - lo)
        val windStr = windSpeedUnit.format(weather.windSpeedKmH, language)
        val gustStr = windSpeedUnit.format(weather.windGustsKmH, language)
        val city = weather.city.localizedName(language)
        val cond = weather.condition.getLocalizedLabel(language)
        val liveIsDay = weather.resolveLiveIsDay()

        fun formatDelta(diff: Int): String = when {
            diff > 0 -> "+$diff$deltaSuffix warmer"
            diff < 0 -> "$diff$deltaSuffix cooler"
            else -> "same"
        }

        val todayDaily = weather.dailyForecast.firstOrNull()
        val tomorrowDaily = weather.dailyForecast.getOrNull(1)
        val maxUvToday = todayDaily?.uvMax?.takeIf { it > 0.0 } ?: weather.uvIndex.toDouble()
        val beaufortName = weather.windDetails.beaufortScale.getName(language)

        return buildString {
            // ================= TIER 1: CORE =================
            append("LOCATION: ").append(city)
            if (weather.city.country.isNotBlank()) {
                append(", ").append(weather.city.country)
            }
            if (weather.lastUpdatedTime.isNotBlank()) {
                append(" | Updated: ").append(weather.lastUpdatedTime)
            }
            append(if (liveIsDay) " (Daytime)" else " (Nighttime)")
            if (weather.dataSourceName.isNotBlank()) {
                append(" | Source: ").append(weather.dataSourceName)
            }
            append('\n')

            append("CURRENT: ").append(cond)
            append(", Temp ").append(cur).append(unitSym)
            append(" (Feels like ").append(feels).append(unitSym).append(")")
            append(", Today High/Low ").append(hi).append(unitSym).append('/').append(lo).append(unitSym)
            append(" (Swing ").append(swing).append(deltaSuffix).append(")")
            append(", Humidity ").append(weather.humidity).append("%")
            append(", Dew point ").append(dew).append(unitSym)
            append(", Pressure ").append(weather.pressureHpa).append("hPa")
            append(", Visibility ").append(String.format(Locale.US, "%.1f", weather.visibilityKm)).append("km")
            append('\n')

            append("PRECIPITATION: Current ")
                .append(String.format(Locale.US, "%.1f", weather.precipitationMm)).append("mm/h")
            append(", Today total ")
                .append(String.format(Locale.US, "%.1f", weather.precipitationSumMm)).append("mm")
            append(", Max rain prob ").append(weather.precipitationProbabilityMax).append("%")
            weather.precipitationNowcast?.let { nc ->
                append(" | Nowcast [").append(nc.status.name).append("]: ")
                append(nc.localizedHeadline(language))
                val sub = nc.localizedSubText(language)
                if (sub.isNotBlank() && sub != nc.localizedHeadline(language)) {
                    append(" - ").append(sub)
                }
                nc.localizedTargetTimeLabel(language)?.takeIf { it.isNotBlank() }?.let {
                    append(" (Target: ").append(it).append(")")
                }
                nc.minutesRemaining?.let { mins ->
                    append(" (~").append(mins).append(" min)")
                }
                if (nc.currentIntensityMm > 0.0 || nc.peakIntensityMm > 0.0) {
                    append(", Intensity now ")
                        .append(String.format(Locale.US, "%.1f", nc.currentIntensityMm))
                        .append("mm/h / peak ")
                        .append(String.format(Locale.US, "%.1f", nc.peakIntensityMm))
                        .append("mm/h")
                }
            }
            append('\n')

            append("WIND: ").append(windStr)
            if (weather.windDirection.isNotBlank()) {
                append(" from ").append(weather.windDirection)
            }
            append(", Gusts ").append(gustStr)
            append(", Scale: ").append(beaufortName)
                .append(" (Bft ").append(weather.windDetails.beaufortScale.level).append(")")
            if (weather.windDetails.peakWindTime.isNotBlank() && weather.windDetails.peakWindSpeedKmH > 0.0) {
                append(", Peak ")
                    .append(windSpeedUnit.format(weather.windDetails.peakWindSpeedKmH, language))
                    .append(" around ").append(weather.windDetails.peakWindTime)
            }
            append('\n')

            append("UV & SUN: Current UV ").append(weather.uvIndex)
            if (weather.uvLabel.isNotBlank()) {
                append(" (").append(weather.uvLabel).append(")")
            }
            append(", Today max UV ").append(String.format(Locale.US, "%.1f", maxUvToday))
            append(" | Sunrise ").append(weather.sunSchedule.sunrise)
            append(", Sunset ").append(weather.sunSchedule.sunset)
            if (weather.sunSchedule.daylightHours.isNotBlank()) {
                append(" (Daylight ").append(weather.sunSchedule.daylightHours).append(")")
            }
            append('\n')

            weather.yesterdayWeather?.let { y ->
                val yHi = temperatureUnit.convert(y.maxTempC)
                val yLo = temperatureUnit.convert(y.minTempC)
                append("YESTERDAY: ").append(y.condition.getLocalizedLabel(language))
                append(", High/Low ").append(yHi).append(unitSym).append('/').append(yLo).append(unitSym)
                if (y.precipitationSumMm >= 0.5) {
                    append(", Rain ").append(String.format(Locale.US, "%.1f", y.precipitationSumMm)).append("mm")
                }
                if (y.windSpeedMaxKmH >= 15.0) {
                    append(", Max wind ").append(windSpeedUnit.format(y.windSpeedMaxKmH, language))
                }
                append(" | Today vs Yesterday: High ").append(formatDelta(hi - yHi))
                append(", Low ").append(formatDelta(lo - yLo))
                y.sameHourTempC?.let { sameC ->
                    val sameConv = temperatureUnit.convert(sameC)
                    append(", Same hour ").append(formatDelta(cur - sameConv))
                }
                append('\n')
            }

            tomorrowDaily?.let { tm ->
                val tHi = temperatureUnit.convert(tm.maxTempC)
                val tLo = temperatureUnit.convert(tm.minTempC)
                append("TOMORROW: ").append(tm.condition.getLocalizedLabel(language))
                append(", High/Low ").append(tHi).append(unitSym).append('/').append(tLo).append(unitSym)
                append(", Rain ").append(tm.precipProb).append("%")
                if (tm.precipitationSumMm >= 0.5) {
                    append(" (").append(String.format(Locale.US, "%.1f", tm.precipitationSumMm)).append("mm)")
                }
                append(" | Tomorrow vs Today: High ").append(formatDelta(tHi - hi))
                append(", Low ").append(formatDelta(tLo - lo))
                append('\n')
            }

            // Core alerts summary (always in Tier 1 so safety info is never dropped)
            val alertSummaryParts = mutableListOf<String>()
            weather.alertInfo?.takeIf { it.hasAnyDisasterInfo }?.let { info ->
                val muni = info.municipalityName.ifBlank { city }
                val activeTypes = info.disasterFlags.activeTypes.joinToString("/") { it.getShortLabel(language) }
                val warnNames = info.activeWarningNames.joinToString(", ")
                val kikikuruStr = buildString {
                    append("Kikikuru Lv").append(info.alertLevel.level)
                    append(" (").append(info.alertLevel.getTitle(language)).append(", ").append(muni).append(")")
                    if (activeTypes.isNotBlank()) append(" Risks: ").append(activeTypes)
                    if (warnNames.isNotBlank()) append(" Warnings: ").append(warnNames)
                }
                alertSummaryParts.add(kikikuruStr)
            }
            if (weather.jmaWarnings.isNotEmpty()) {
                alertSummaryParts.add("JMA: " + weather.jmaWarnings.distinct().joinToString(", "))
            }
            if (weather.globalAlerts.isNotEmpty()) {
                val gSummary = weather.globalAlerts.take(4).joinToString("; ") { a ->
                    "[${a.source.name}/${a.severity.name}] ${a.getLocalizedTitle(language)}"
                }
                alertSummaryParts.add("Global: $gSummary")
            }
            if (alertSummaryParts.isNotEmpty()) {
                append("ALERTS: ").append(alertSummaryParts.joinToString(" | ")).append('\n')
            } else {
                append("ALERTS: None active\n")
            }

            // CORE ティア時は最低限の12時間トレンドだけ残して終了
            if (detailTier == ContextDetailTier.CORE) {
                val quickHourly = selectHourlyCheckpoints(weather.hourlyForecast.take(12), maxPoints = 5)
                if (quickHourly.isNotEmpty()) {
                    append("NEXT 12H: ").append(
                        quickHourly.joinToString(" -> ") { h ->
                            val ht = temperatureUnit.convert(h.tempC)
                            "${h.timeLabel} ${h.condition.getLocalizedLabel(language)} $ht$unitSym(${h.precipProb}%)"
                        }
                    ).append('\n')
                }
                return@buildString
            }

            // ================= TIER 2: EXTENDED (24h, 7-day, Full AQI) =================
            if (weather.airQuality.isAvailable) {
                val aq = weather.airQuality
                append("AIR QUALITY: US AQI ").append(aq.usAqi)
                append(" (").append(aq.levelLabel).append(")")
                append(", EU AQI ").append(aq.europeanAqi)
                append(", PM2.5 ").append(String.format(Locale.US, "%.1f", aq.pm25)).append("µg/m³")
                append(", PM10 ").append(String.format(Locale.US, "%.1f", aq.pm10)).append("µg/m³")
                aq.ozone?.let { append(", O3 ").append(String.format(Locale.US, "%.1f", it)).append("µg/m³") }
                aq.nitrogenDioxide?.let { append(", NO2 ").append(String.format(Locale.US, "%.1f", it)).append("µg/m³") }
                if (aq.advice.isNotBlank()) {
                    append(" | Note: ").append(aq.advice.take(90))
                }
                append('\n')
            }

            val hourly24 = selectHourlyCheckpoints(weather.hourlyForecast.take(24), maxPoints = 10)
            if (hourly24.isNotEmpty()) {
                append("HOURLY (24H): ")
                append(
                    hourly24.joinToString(" | ") { h ->
                        val ht = temperatureUnit.convert(h.tempC)
                        val hw = windSpeedUnit.format(h.windSpeedKmH, language)
                        buildString {
                            append(h.timeLabel).append(' ')
                            append(h.condition.getLocalizedLabel(language)).append(' ')
                            append(ht).append(unitSym)
                            append(" rain:").append(h.precipProb).append('%')
                            if (h.precipitationMm >= 0.2) {
                                append('(').append(String.format(Locale.US, "%.1f", h.precipitationMm)).append("mm)")
                            }
                            append(" hum:").append(h.humidity).append('%')
                            append(" wind:").append(hw)
                            h.uvIndex?.takeIf { it >= 3.0 }?.let { uv ->
                                append(" UV:").append(uv.roundToInt())
                            }
                        }
                    }
                )
                append('\n')
            }

            if (weather.dailyForecast.isNotEmpty()) {
                append("WEEKLY (7-DAY): ")
                append(
                    weather.dailyForecast.take(7).joinToString(" | ") { d ->
                        val dHi = temperatureUnit.convert(d.maxTempC)
                        val dLo = temperatureUnit.convert(d.minTempC)
                        buildString {
                            append(d.dayLabel)
                            if (d.dateLabel.isNotBlank()) append('(').append(d.dateLabel).append(')')
                            append(':').append(d.condition.getLocalizedLabel(language))
                            append(' ').append(dHi).append('/').append(dLo).append(unitSym)
                            append(" rain:").append(d.precipProb).append('%')
                            if (d.precipitationSumMm >= 0.5) {
                                append('(').append(String.format(Locale.US, "%.1f", d.precipitationSumMm)).append("mm)")
                            }
                            if (d.windSpeedMaxKmH >= 10.0) {
                                append(" wind:").append(windSpeedUnit.format(d.windSpeedMaxKmH, language))
                            }
                            if (d.uvMax >= 3.0) {
                                append(" UV:").append(d.uvMax.roundToInt())
                            }
                            d.humidityAvg?.let { append(" hum:").append(it).append('%') }
                            if (d.pressureHpa in 850..1100) {
                                append(" ").append(d.pressureHpa).append("hPa")
                            }
                        }
                    }
                )
                append('\n')
            }

            if (detailTier == ContextDetailTier.EXTENDED) {
                return@buildString
            }

            // ================= TIER 3: FULL (JMA Overview, Alert Details, Minutely Rain) =================
            weather.jmaOverviewText
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { overview ->
                    val clipped = if (overview.length > 340) overview.take(337) + "…" else overview
                    append("JMA OFFICIAL OVERVIEW: ").append(clipped).append('\n')
                }

            weather.alertInfo?.takeIf { it.hasAnyDisasterInfo }?.let { info ->
                val detailLines = info.allDisasterDetails
                    .filter { it.alertLevel.level >= 2 }
                    .joinToString("; ") { detail ->
                        "${detail.disasterType.getLabel(language)} Lv${detail.alertLevel.level}: ${detail.getActionAdvice(language).take(90)}"
                    }
                if (detailLines.isNotBlank()) {
                    append("DISASTER GUIDANCE: ").append(detailLines).append('\n')
                }
                info.headlineText?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotBlank() }?.let { hl ->
                    append("ALERT HEADLINE: ").append(hl.take(180)).append('\n')
                }
            }

            if (weather.globalAlerts.isNotEmpty()) {
                val detailedGlobal = weather.globalAlerts.take(3).joinToString(" || ") { a ->
                    buildString {
                        append(a.getLocalizedTitle(language))
                        val desc = a.getLocalizedDescription(language).replace(Regex("\\s+"), " ").trim()
                        if (desc.isNotBlank()) append(": ").append(desc.take(140))
                        a.effectiveTime?.takeIf { it.isNotBlank() }?.let { append(" (From ").append(it).append(')') }
                        a.expiresTime?.takeIf { it.isNotBlank() }?.let { append(" (Until ").append(it).append(')') }
                        a.instruction?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotBlank() }?.let { inst ->
                            append(" [Action: ").append(inst.take(120)).append(']')
                        }
                    }
                }
                if (detailedGlobal.isNotBlank()) {
                    append("ALERT DETAILS: ").append(detailedGlobal).append('\n')
                }
            }

            weather.precipitationNowcast?.minutelyPoints
                ?.takeIf { pts -> pts.any { it.precipMm > 0.05 } }
                ?.let { pts ->
                    val peakPt = pts.maxByOrNull { it.precipMm }
                    val firstRain = pts.firstOrNull { it.precipMm > 0.05 }
                    val lastRain = pts.lastOrNull { it.precipMm > 0.05 }
                    append("MINUTELY RAIN CURVE: ")
                    firstRain?.let { append("Start/active ").append(it.timeLabel).append(" (").append(String.format(Locale.US, "%.1f", it.precipMm)).append("mm/h)") }
                    peakPt?.let { append(", Peak ").append(it.timeLabel).append(" (").append(String.format(Locale.US, "%.1f", it.precipMm)).append("mm/h)") }
                    lastRain?.let { append(", Until ").append(it.timeLabel) }
                    append('\n')
                }
        }
    }

    private fun selectHourlyCheckpoints(
        hourly: List<HourlyForecast>,
        maxPoints: Int
    ): List<HourlyForecast> {
        if (hourly.size <= maxPoints) return hourly
        val stride = ((hourly.size - 1).toDouble() / (maxPoints - 1).coerceAtLeast(1)).coerceAtLeast(1.0)
        val result = ArrayList<HourlyForecast>(maxPoints)
        var lastAdded = -1
        for (i in 0 until maxPoints) {
            val idx = (i * stride).roundToInt().coerceIn(0, hourly.lastIndex)
            if (idx != lastAdded) {
                result.add(hourly[idx])
                lastAdded = idx
            }
        }
        return result
    }

    /**
     * チャット画面上で AI が参照している気象データカテゴリをバッジ一覧として返す。
     */
    fun buildContextCategories(
        weather: WeatherData,
        language: AppLanguage,
        temperatureUnit: TemperatureUnit,
        windSpeedUnit: WindSpeedUnit
    ): List<AiContextCategoryBadge> {
        val list = mutableListOf<AiContextCategoryBadge>()
        val cur = "${temperatureUnit.convert(weather.currentTempC)}${temperatureUnit.symbol}"
        list.add(
            AiContextCategoryBadge(
                id = "current",
                label = categoryLabelCurrent(language),
                summaryValue = "$cur / ${weather.humidity}% / ${weather.pressureHpa}hPa"
            )
        )
        if (weather.hourlyForecast.isNotEmpty()) {
            list.add(
                AiContextCategoryBadge(
                    id = "hourly",
                    label = categoryLabelHourly(language),
                    summaryValue = "${weather.hourlyForecast.take(24).size}h"
                )
            )
        }
        if (weather.dailyForecast.isNotEmpty()) {
            list.add(
                AiContextCategoryBadge(
                    id = "weekly",
                    label = categoryLabelWeekly(language),
                    summaryValue = "${weather.dailyForecast.take(7).size}d"
                )
            )
        }
        list.add(
            AiContextCategoryBadge(
                id = "wind",
                label = categoryLabelWind(language),
                summaryValue = "${windSpeedUnit.format(weather.windSpeedKmH, language)} ${weather.windDirection}"
            )
        )
        list.add(
            AiContextCategoryBadge(
                id = "sun_uv",
                label = categoryLabelSunUv(language),
                summaryValue = "UV ${weather.uvIndex} · ${weather.sunSchedule.sunrise}-${weather.sunSchedule.sunset}"
            )
        )
        if (weather.airQuality.isAvailable) {
            list.add(
                AiContextCategoryBadge(
                    id = "aqi",
                    label = categoryLabelAqi(language),
                    summaryValue = "AQI ${weather.airQuality.usAqi} · PM2.5 ${String.format(Locale.US, "%.1f", weather.airQuality.pm25)}"
                )
            )
        }
        if (weather.yesterdayWeather != null) {
            list.add(
                AiContextCategoryBadge(
                    id = "yesterday",
                    label = categoryLabelYesterday(language),
                    summaryValue = "${temperatureUnit.convert(weather.yesterdayWeather.maxTempC)}/${temperatureUnit.convert(weather.yesterdayWeather.minTempC)}${temperatureUnit.symbol}"
                )
            )
        }
        val hasAlerts = (weather.alertInfo?.hasAnyDisasterInfo == true) ||
            weather.jmaWarnings.isNotEmpty() ||
            weather.globalAlerts.isNotEmpty() ||
            !weather.jmaOverviewText.isNullOrBlank()
        if (hasAlerts) {
            list.add(
                AiContextCategoryBadge(
                    id = "alerts",
                    label = categoryLabelAlerts(language),
                    summaryValue = (weather.alertInfo?.activeWarningNames?.size ?: 0).let { n ->
                        val total = n + weather.jmaWarnings.size + weather.globalAlerts.size
                        if (total > 0) "$total" else "JMA"
                    }
                )
            )
        }
        return list
    }

    /**
     * 現在の気象条件（雨・警報・強風・高UV・大気質・寒暖差など）に応じたクイック質問チップを返す。
     */
    fun buildQuickQuestionSuggestions(
        weather: WeatherData,
        language: AppLanguage
    ): List<String> {
        val suggestions = LinkedHashSet<String>()
        val hasActiveAlerts = (weather.alertInfo?.hasAnyDisasterInfo == true) ||
            weather.jmaWarnings.isNotEmpty() ||
            weather.globalAlerts.isNotEmpty()
        val isRainRisk = weather.condition.isPrecipitating ||
            (weather.precipitationNowcast != null && weather.precipitationNowcast.status != RainStatus.DRY) ||
            weather.precipitationProbabilityMax >= 40 ||
            weather.hourlyForecast.take(12).any { it.precipProb >= 40 }
        val isHighTempSwing = abs(weather.maxTempC - weather.minTempC) >= 9
        val isPoorAirOrHighUv = (weather.airQuality.isAvailable && weather.airQuality.usAqi >= 80) ||
            weather.uvIndex >= 6

        if (hasActiveAlerts) {
            suggestions.add(quickAlertQuestion(language))
        }
        if (isRainRisk) {
            suggestions.add(quickRainQuestion(language))
        } else {
            suggestions.add(quickLaundryOutingQuestion(language))
        }
        if (isHighTempSwing) {
            suggestions.add(quickTempSwingQuestion(language))
        } else {
            suggestions.add(quickOutfitAdviceQuestion(language))
        }
        suggestions.add(quickWeeklyQuestion(language))
        if (isPoorAirOrHighUv) {
            suggestions.add(quickAirUvQuestion(language))
        } else {
            suggestions.add(quickPressureComfortQuestion(language))
        }
        return suggestions.take(5)
    }

    /**
     * AI 回答が参照したデータ元（他の都市・各詳細ページ）へのクリック可能なソースリンク一覧を生成する。
     * - ユーザー質問に含まれるトピックを最優先でスコアリングし、回答側の否定表現（「雨の心配はありません」等）や
     *   無関係な複合語（「風邪」「適量」等）による誤マッチを除外する。
     * - 他地点単体についての質問では詳細画面リンクにもその地点の City / WeatherData を紐付け、
     *   別都市のレーダー・7日間・時間別・風・各詳細へ直接遷移できるようにする。
     */
    fun buildResponseSourceLinks(
        primaryWeather: WeatherData,
        otherLocationWeathers: List<WeatherData>,
        userMessage: String,
        assistantReply: String,
        language: AppLanguage,
        temperatureUnit: TemperatureUnit,
        otherLocationsCarriedOver: Boolean = false
    ): List<AiChatSourceLink> {
        if (!isWeatherDataReply(assistantReply)) {
            return emptyList()
        }

        val cityLinks = mutableListOf<AiChatSourceLink>()
        val addedIds = HashSet<String>()

        fun textMentionsCity(text: String, city: City): Boolean {
            if (text.isBlank()) return false
            val lower = text.lowercase(Locale.ROOT)
            val terms = buildList {
                add(city.name)
                add(city.nameEn)
                add(city.localizedName(language))
                add(AiChatLocationResolver.stripJapaneseAdminSuffix(city.name))
            }.map { it.trim() }.filter { it.length >= 2 }.distinct()
            return terms.any { term ->
                if (term.all { it.code <= 0x7F }) {
                    term.length >= 3 && Regex("\\b${Regex.escape(term.lowercase(Locale.ROOT))}\\b").containsMatchIn(lower)
                } else {
                    text.contains(term)
                }
            }
        }

        // 履歴から引き継いだ他都市は、今回の質問または回答に実際に登場している場合のみソースに含める
        val activeOtherWeathers = if (otherLocationsCarriedOver) {
            otherLocationWeathers.filter { other ->
                textMentionsCity(userMessage, other.city) ||
                    textMentionsCity(assistantReply, other.city)
            }
        } else {
            otherLocationWeathers
        }

        // 1. 他都市の天気を取得した場合は最優先でその地点の天気画面へのジャンプチップを追加
        activeOtherWeathers.forEach { other ->
            val cityName = other.city.localizedName(language)
            val tempStr = "${temperatureUnit.convert(other.currentTempC)}${temperatureUnit.symbol}"
            val condStr = other.condition.getLocalizedLabel(language)
            val id = "city_${other.city.id}"
            if (addedIds.add(id)) {
                cityLinks.add(
                    AiChatSourceLink(
                        id = id,
                        label = sourceLabelCity(cityName, language),
                        subtitle = "$tempStr · $condStr",
                        target = AiChatSourceTarget.CityWeather(other.city)
                    )
                )
            }
        }

        // 単一の他都市について聞かれている場合（現在地との比較でない場合）は、詳細ページリンクもその都市を対象にする
        val primaryExplicitlyMentioned = textMentionsCity(userMessage, primaryWeather.city) ||
            listOf("ここ", "こちら", "こっち", "現在地", "地元", "here", "my location", "local").any { kw ->
                if (kw.all { it.code <= 0x7F }) {
                    Regex("\\b${Regex.escape(kw)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(userMessage)
                } else {
                    userMessage.contains(kw)
                }
            }
        val focusOtherWeather = if (activeOtherWeathers.size == 1 && !primaryExplicitlyMentioned) {
            activeOtherWeathers.first()
        } else {
            null
        }
        val focusWeather = focusOtherWeather ?: primaryWeather
        val detailCityOverride = focusOtherWeather?.city
        val detailWeatherOverride = focusOtherWeather
        val otherCityShortTag = focusOtherWeather?.city?.localizedName(language)

        fun combineSubtitle(vararg parts: String?): String? {
            val nonBlank = parts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }.distinct()
            return nonBlank.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        }

        val userLower = userMessage.lowercase(Locale.ROOT)
        val replyLower = assistantReply.lowercase(Locale.ROOT)
        val userWindSafe = scrubWindFalsePositives(userLower)
        val replyWindSafe = scrubWindFalsePositives(replyLower)
        val replyRainPositive = scrubNegatedRainClauses(replyLower)

        fun containsKeyword(text: String, keyword: String): Boolean {
            if (text.isBlank()) return false
            return if (keyword.all { it.code <= 0x7F }) {
                Regex("\\b${Regex.escape(keyword)}\\b").containsMatchIn(text)
            } else {
                text.contains(keyword)
            }
        }

        fun matchesAny(text: String, vararg keywords: String): Boolean =
            keywords.any { containsKeyword(text, it) }

        data class ScoredTopic(
            val score: Int,
            val tieBreaker: Int,
            val link: AiChatSourceLink
        )

        val scoredTopics = mutableListOf<ScoredTopic>()
        fun addScored(
            userHit: Boolean,
            replyHit: Boolean,
            tieBreaker: Int,
            link: AiChatSourceLink,
            extraBonus: Int = 0
        ) {
            val score = (if (userHit) 100 else 0) + (if (replyHit) 35 else 0) + extraBonus
            if (score > 0 && addedIds.add(link.id)) {
                scoredTopics.add(ScoredTopic(score = score, tieBreaker = tieBreaker, link = link))
            }
        }

        val hasActiveAlerts = (focusWeather.alertInfo?.hasAnyDisasterInfo == true) ||
            focusWeather.jmaWarnings.isNotEmpty() ||
            focusWeather.globalAlerts.isNotEmpty()

        // 2. 質問・回答のトピックを重み付けスコアリング（ユーザー質問を最優先）
        if (hasActiveAlerts) {
            val alertKws = arrayOf("警報", "注意報", "キキクル", "警戒", "避難", "災害", "alert", "warning", "advisory", "경보", "警报")
            addScored(
                userHit = matchesAny(userLower, *alertKws),
                replyHit = matchesAny(replyLower, *alertKws),
                tieBreaker = 1,
                extraBonus = 20,
                link = AiChatSourceLink(
                    id = "alerts",
                    label = sourceLabelAlerts(language),
                    subtitle = otherCityShortTag,
                    target = AiChatSourceTarget.AlertDetail(city = detailCityOverride, weatherData = detailWeatherOverride)
                )
            )
        }

        val rainUserKws = arrayOf("雨", "降る", "降り", "降水", "傘", "雷", "雪", "レーダー", "雨雲", "rain", "snow", "umbrella", "radar", "storm", "precip", "precipitation", "shower", "비", "눈", "우산", "下雨", "降雨")
        val rainReplyKws = arrayOf("雨が降", "雨となり", "雨の見込", "雨雲", "雷雨", "にわか雨", "小雨", "大雨", "強雨", "雪が降", "傘が必要", "傘を持", "傘があると", "レーダー", "rain", "rainfall", "showers", "thunderstorm", "snow", "umbrella", "radar", "precip", "비가", "눈이", "우산", "下雨", "降雨")
        val userMentionsRain = matchesAny(userLower, *rainUserKws)
        val replyMentionsPositiveRain = matchesAny(replyRainPositive, *rainReplyKws) ||
            (focusWeather.condition.isPrecipitating && matchesAny(replyRainPositive, "雨", "雪", "雷"))
        addScored(
            userHit = userMentionsRain,
            replyHit = replyMentionsPositiveRain,
            tieBreaker = 2,
            link = AiChatSourceLink(
                id = "radar",
                label = sourceLabelRadar(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.RadarDetail(city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val precipAmountKws = arrayOf("降水量", "雨量", "降雨量", "ミリ", "precipitation", "rainfall", "강수량")
        val mmRegex = Regex("\\d+(?:\\.\\d+)?\\s*mm\\b")
        val userMentionsPrecipAmt = matchesAny(userLower, *precipAmountKws) || mmRegex.containsMatchIn(userLower)
        val replyMentionsPrecipAmt = matchesAny(replyRainPositive, *precipAmountKws) || mmRegex.containsMatchIn(replyRainPositive)
        addScored(
            userHit = userMentionsPrecipAmt,
            replyHit = replyMentionsPrecipAmt,
            tieBreaker = 3,
            link = AiChatSourceLink(
                id = "bento_precip",
                label = sourceLabelPrecipitation(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.BentoDetail("PRECIPITATION", city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val windKws = arrayOf("風", "突風", "強風", "暴風", "台風", "風速", "wind", "gust", "breeze", "gale", "바람", "돌풍", "风", "陣風")
        addScored(
            userHit = matchesAny(userWindSafe, *windKws),
            replyHit = matchesAny(replyWindSafe, *windKws),
            tieBreaker = 4,
            link = AiChatSourceLink(
                id = "wind",
                label = sourceLabelWind(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.WindDetail(city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val uvKws = arrayOf("紫外線", "uv", "日焼け", "日焼", "sunscreen", "자외선", "紫外线")
        addScored(
            userHit = matchesAny(userLower, *uvKws),
            replyHit = matchesAny(replyLower, *uvKws),
            tieBreaker = 5,
            link = AiChatSourceLink(
                id = "bento_uv",
                label = sourceLabelUv(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.BentoDetail("UV", city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        if (focusWeather.airQuality.isAvailable) {
            val aqiKws = arrayOf("空気質", "空気", "大気質", "大気", "aqi", "pm2.5", "pm10", "オゾン", "花粉", "黄砂", "air quality", "pollution", "대기질", "미세먼지", "空气", "空氣")
            addScored(
                userHit = matchesAny(userLower, *aqiKws),
                replyHit = matchesAny(replyLower, *aqiKws),
                tieBreaker = 6,
                link = AiChatSourceLink(
                    id = "bento_aqi",
                    label = sourceLabelAqi(language),
                    subtitle = otherCityShortTag,
                    target = AiChatSourceTarget.BentoDetail("AQI", city = detailCityOverride, weatherData = detailWeatherOverride)
                )
            )
        }

        val pressureKws = arrayOf("気圧", "頭痛", "偏頭痛", "hpa", "pressure", "barometric", "barometer", "기압", "气压", "氣壓")
        addScored(
            userHit = matchesAny(userLower, *pressureKws),
            replyHit = matchesAny(replyLower, *pressureKws),
            tieBreaker = 7,
            link = AiChatSourceLink(
                id = "bento_pressure",
                label = sourceLabelPressure(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.BentoDetail("PRESSURE", city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val humidityKws = arrayOf("湿度", "露点", "乾燥", "蒸し暑", "ジメジメ", "じめじめ", "humidity", "dew", "humid", "습도", "이슬점", "濕度")
        addScored(
            userHit = matchesAny(userLower, *humidityKws),
            replyHit = matchesAny(replyLower, *humidityKws),
            tieBreaker = 8,
            link = AiChatSourceLink(
                id = "bento_humidity",
                label = sourceLabelHumidity(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.BentoDetail("HUMIDITY", city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val comfortKws = arrayOf("体感", "服装", "服", "着る", "上着", "コート", "ダウン", "寒暖差", "厚着", "薄着", "feels", "outfit", "wear", "clothes", "clothing", "layer", "체감", "옷차림", "穿搭", "體感")
        addScored(
            userHit = matchesAny(userLower, *comfortKws),
            replyHit = matchesAny(replyLower, *comfortKws),
            tieBreaker = 9,
            link = AiChatSourceLink(
                id = "bento_comfort",
                label = sourceLabelFeelsLike(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.BentoDetail("COMFORT", city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val sunKws = arrayOf("日の出", "日の入", "日没", "日照", "sunrise", "sunset", "daylight", "일출", "일몰", "日出", "日落")
        addScored(
            userHit = matchesAny(userLower, *sunKws),
            replyHit = matchesAny(replyLower, *sunKws),
            tieBreaker = 10,
            link = AiChatSourceLink(
                id = "bento_sun",
                label = sourceLabelSun(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.BentoDetail("SUN_CYCLE", city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val moonKws = arrayOf("月齢", "満月", "新月", "月の満ち欠け", "三日月", "上弦", "下弦", "moon", "lunar", "달", "月相")
        addScored(
            userHit = matchesAny(userLower, *moonKws),
            replyHit = matchesAny(replyLower, *moonKws),
            tieBreaker = 11,
            link = AiChatSourceLink(
                id = "bento_moon",
                label = sourceLabelMoon(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.BentoDetail("MOON_PHASE", city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val visibilityKws = arrayOf("視程", "視界", "濃霧", "霧", "visibility", "fog", "mist", "가시거리", "能见度", "能見度")
        addScored(
            userHit = matchesAny(userLower, *visibilityKws),
            replyHit = matchesAny(replyLower, *visibilityKws),
            tieBreaker = 12,
            link = AiChatSourceLink(
                id = "bento_visibility",
                label = sourceLabelVisibility(language),
                subtitle = otherCityShortTag,
                target = AiChatSourceTarget.BentoDetail("VISIBILITY", city = detailCityOverride, weatherData = detailWeatherOverride)
            )
        )

        val weeklyKws = arrayOf("明日", "あした", "あす", "明後日", "あさって", "今週", "週間", "週末", "来週", "7日", "月曜", "火曜", "水曜", "木曜", "金曜", "土曜", "日曜", "tomorrow", "week", "weekend", "7-day", "7 day", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "내일", "모레", "주간", "주말", "明天", "后天", "後天", "这周", "這週", "周末", "週末")
        val resolvedDayIndex = resolveTargetDayIndex(userMessage, assistantReply, focusWeather.dailyForecast)
        val userMentionsWeekly = matchesAny(userLower, *weeklyKws) || resolvedDayIndex != null
        val replyMentionsWeekly = matchesAny(replyLower, *weeklyKws)
        if (focusWeather.dailyForecast.isNotEmpty()) {
            val dayIdx = (resolvedDayIndex ?: 0).coerceIn(0, focusWeather.dailyForecast.lastIndex)
            val dayTag = if (dayIdx > 0) focusWeather.dailyForecast.getOrNull(dayIdx)?.dayLabel else null
            addScored(
                userHit = userMentionsWeekly,
                replyHit = replyMentionsWeekly,
                tieBreaker = 13,
                link = AiChatSourceLink(
                    id = "weekly",
                    label = sourceLabelWeekly(language),
                    subtitle = combineSubtitle(otherCityShortTag, dayTag),
                    target = AiChatSourceTarget.TodayWeeklyDetail(
                        initialDayIndex = dayIdx,
                        city = detailCityOverride,
                        weatherData = detailWeatherOverride
                    )
                )
            )
        }

        val hourlyKws = arrayOf("何時", "時間", "午後", "午前", "夕方", "今夜", "今晩", "朝", "夜", "日中", "外出", "洗濯", "タイミング", "hour", "hourly", "tonight", "afternoon", "morning", "evening", "laundry", "outing", "시간", "빨래", "几点", "小時", "小时")
        val resolvedHour = resolveTargetHour(userMessage, assistantReply, focusWeather.hourlyForecast)
        val userMentionsHourly = matchesAny(userLower, *hourlyKws) || resolvedHour != null
        val replyMentionsHourly = matchesAny(replyLower, *hourlyKws)
        val hourTag = resolvedHour?.let { String.format(Locale.US, "%02d:00", it) }
        addScored(
            userHit = userMentionsHourly,
            replyHit = replyMentionsHourly,
            tieBreaker = 14,
            link = AiChatSourceLink(
                id = "hourly",
                label = sourceLabelHourly(language),
                subtitle = combineSubtitle(otherCityShortTag, hourTag),
                target = AiChatSourceTarget.HourlyDetail(
                    initialHour = resolvedHour,
                    city = detailCityOverride,
                    weatherData = detailWeatherOverride
                )
            )
        )

        val rankedDetailLinks = scoredTopics
            .sortedWith(compareByDescending<ScoredTopic> { it.score }.thenBy { it.tieBreaker })
            .map { it.link }
            .toMutableList()

        // 3. 一般的な質問で特定トピックに該当しなかった場合も時間別・7日間詳細への導線を提供
        if (rankedDetailLinks.isEmpty()) {
            rankedDetailLinks.add(
                AiChatSourceLink(
                    id = "hourly",
                    label = sourceLabelHourly(language),
                    subtitle = otherCityShortTag,
                    target = AiChatSourceTarget.HourlyDetail(
                        initialHour = null,
                        city = detailCityOverride,
                        weatherData = detailWeatherOverride
                    )
                )
            )
            if (focusWeather.dailyForecast.isNotEmpty()) {
                rankedDetailLinks.add(
                    AiChatSourceLink(
                        id = "weekly",
                        label = sourceLabelWeekly(language),
                        subtitle = otherCityShortTag,
                        target = AiChatSourceTarget.TodayWeeklyDetail(
                            initialDayIndex = 0,
                            city = detailCityOverride,
                            weatherData = detailWeatherOverride
                        )
                    )
                )
            }
        }

        val combinedLinks = buildList {
            addAll(cityLinks)
            addAll(rankedDetailLinks)
        }
        return combinedLinks.take(4)
    }

    private fun scrubWindFalsePositives(lowerText: String): String {
        if (lowerText.isBlank()) return lowerText
        return lowerText.replace(
            Regex("風邪|風景|お風呂|風呂|和風|洋風|中華風|欧風|風味|風習|風情|扇風機"),
            " "
        )
    }

    private fun scrubNegatedRainClauses(lowerText: String): String {
        if (lowerText.isBlank()) return lowerText
        return lowerText.replace(
            Regex(
                "雨の心配はな[いくさ]|雨は降らな|雨の可能性は低|降る心配はな[いくさ]|降る可能性は低|" +
                    "降水確率(?:は|も)?\\s*0%|傘は不要|傘はいらな|傘の心配はな|" +
                    "no rain|won't rain|will not rain|unlikely to rain|no umbrella|stay dry|dry all day"
            ),
            " "
        )
    }

    /**
     * 質問文（優先）または回答文から、7日間詳細画面で最初に選択すべき日インデックス (0..lastIndex) を正確に解決する。
     */
    internal fun resolveTargetDayIndex(
        userMessage: String,
        assistantReply: String,
        dailyForecast: List<DailyForecast>
    ): Int? {
        if (dailyForecast.isEmpty()) return null

        fun resolveFromSingleText(rawText: String): Int? {
            if (rawText.isBlank()) return null
            val lower = rawText.lowercase(Locale.ROOT)

            // 1. 明示的な日付（例: 12/21, 12月21日）
            val dateRegex = Regex("(?:(\\d{1,2})\\s*[/月]\\s*(\\d{1,2})日?)")
            dateRegex.find(rawText)?.let { m ->
                val month = m.groupValues[1].toIntOrNull()
                val day = m.groupValues[2].toIntOrNull()
                if (month != null && day != null) {
                    val idx = dailyForecast.indexOfFirst { d ->
                        val nums = Regex("\\d+").findAll(d.dateLabel).mapNotNull { it.value.toIntOrNull() }.toList()
                        nums.size >= 2 && nums[nums.size - 2] == month && nums.last() == day
                    }
                    if (idx >= 0) return idx
                }
            }

            // 2. 相対日表現（明後日 -> 2, 明日 -> 1, N日後 -> N）
            if (Regex("明後日|あさって|day after tomorrow|모레|后天|後天").containsMatchIn(lower)) {
                return 2.coerceAtMost(dailyForecast.lastIndex)
            }
            Regex("(\\d+)日後|in\\s+(\\d+)\\s+days?").find(lower)?.let { m ->
                val n = (m.groupValues[1].ifBlank { m.groupValues[2] }).toIntOrNull()
                if (n != null && n in 0..dailyForecast.lastIndex) return n
            }
            if (Regex("明日|あした|\\bあす\\b|\\btomorrow\\b|내일|明天").containsMatchIn(lower)) {
                return 1.coerceAtMost(dailyForecast.lastIndex)
            }

            fun matchesJapaneseWeekdayLabel(dayLabel: String, kanji: String): Boolean {
                val t = dayLabel.trim()
                return t == kanji ||
                    t.startsWith("${kanji}曜") ||
                    t.contains("($kanji)") ||
                    t.contains("（$kanji）")
            }

            // 3. 曜日指定（月〜日 / Monday..Sunday）を dailyForecast.dayLabel と照合
            val weekdayPatterns = listOf(
                Triple(listOf("月曜", "monday", "mon", "월", "周一", "星期一", "週一"), "月", listOf("mon", "월", "周一", "星期一", "週一")),
                Triple(listOf("火曜", "tuesday", "tue", "화", "周二", "星期二", "週二"), "火", listOf("tue", "화", "周二", "星期二", "週二")),
                Triple(listOf("水曜", "wednesday", "wed", "수", "周三", "星期三", "週三"), "水", listOf("wed", "수", "周三", "星期三", "週三")),
                Triple(listOf("木曜", "thursday", "thu", "목", "周四", "星期四", "週四"), "木", listOf("thu", "목", "周四", "星期四", "週四")),
                Triple(listOf("金曜", "friday", "fri", "금", "周五", "星期五", "週五"), "金", listOf("fri", "금", "周五", "星期五", "週五")),
                Triple(listOf("土曜", "saturday", "sat", "토", "周六", "星期六", "週六"), "土", listOf("sat", "토", "周六", "星期六", "週六")),
                Triple(listOf("日曜", "sunday", "sun", "일", "周日", "星期日", "週日"), "日", listOf("sun", "일", "周日", "星期日", "週日"))
            )
            for ((queries, jaKanji, otherLabelTokens) in weekdayPatterns) {
                val hit = queries.any { q ->
                    if (q.all { it.code <= 0x7F }) Regex("\\b${Regex.escape(q)}\\b").containsMatchIn(lower)
                    else lower.contains(q)
                }
                if (hit) {
                    val idx = dailyForecast.indexOfFirst { d ->
                        val dl = d.dayLabel.lowercase(Locale.ROOT)
                        matchesJapaneseWeekdayLabel(d.dayLabel, jaKanji) ||
                            otherLabelTokens.any { tok ->
                                if (tok.all { it.code <= 0x7F }) Regex("\\b${Regex.escape(tok)}").containsMatchIn(dl)
                                else dl.contains(tok)
                            }
                    }
                    if (idx >= 0) return idx
                }
            }

            // 4. 週末指定 -> dailyForecast 内で最初に現れる土または日（「今日」「明日」の「日」に誤一致しないよう厳密判定）
            if (Regex("週末|\\bweekend\\b|주말|周末|週末").containsMatchIn(lower)) {
                val idx = dailyForecast.indexOfFirst { d ->
                    val dl = d.dayLabel.lowercase(Locale.ROOT)
                    matchesJapaneseWeekdayLabel(d.dayLabel, "土") ||
                        matchesJapaneseWeekdayLabel(d.dayLabel, "日") ||
                        Regex("\\b(sat|sun)").containsMatchIn(dl) ||
                        dl == "토" || dl == "일" || dl.contains("토요") || dl.contains("일요") ||
                        dl.contains("周六") || dl.contains("週六") || dl.contains("周日") || dl.contains("週日")
                }
                if (idx >= 0) return idx
            }

            // 5. 「今日」明示 -> 0
            if (Regex("今日|きょう|本日|\\btoday\\b|오늘|今天").containsMatchIn(lower)) {
                return 0
            }
            return null
        }

        return resolveFromSingleText(userMessage) ?: resolveFromSingleText(assistantReply)
    }

    /**
     * 質問文（優先）または回答文から、時間別詳細画面で最初に選択すべき時刻 (0..23) を抽出する。
     */
    internal fun resolveTargetHour(
        userMessage: String,
        assistantReply: String,
        hourlyForecast: List<HourlyForecast>
    ): Int? {
        if (hourlyForecast.isEmpty()) return null
        val availableHours = hourlyForecast.take(24).map { it.hour }.toSet()

        fun extractHour(rawText: String): Int? {
            if (rawText.isBlank()) return null
            val lower = rawText.lowercase(Locale.ROOT)

            // 午後/午前 + N時
            Regex("(午前|午後)\\s*(\\d{1,2})\\s*時").find(rawText)?.let { m ->
                val period = m.groupValues[1]
                val h = m.groupValues[2].toIntOrNull() ?: return@let
                val hour24 = when {
                    period == "午後" && h in 1..11 -> h + 12
                    period == "午後" && h == 12 -> 12
                    period == "午前" && h == 12 -> 0
                    h in 0..23 -> h
                    else -> return@let
                }
                if (hour24 in availableHours) return hour24
            }

            // N時 / HH:00
            Regex("(?:^|[^\\d])(\\d{1,2})(?:時|:00\\b)").find(rawText)?.let { m ->
                val h = m.groupValues[1].toIntOrNull()
                if (h != null && h in 0..23 && h in availableHours) return h
            }

            // 英語: 3pm / 9 am
            Regex("\\b(\\d{1,2})\\s*(am|pm)\\b").find(lower)?.let { m ->
                val h = m.groupValues[1].toIntOrNull() ?: return@let
                val ampm = m.groupValues[2]
                val hour24 = when {
                    ampm == "pm" && h in 1..11 -> h + 12
                    ampm == "pm" && h == 12 -> 12
                    ampm == "am" && h == 12 -> 0
                    h in 0..23 -> h
                    else -> return@let
                }
                if (hour24 in availableHours) return hour24
            }

            return null
        }

        return extractHour(userMessage) ?: extractHour(assistantReply)
    }

    /**
     * アシスタントの返信内容が実際に気象データ・天気・体感服装等の内容を含んでいるかを判定する。
     * 挨拶・お礼・範囲外の丁寧なお断りなど天気データに言及していない返信に「データ元: 気象庁...」や
     * 詳細遷移チップが付いてしまうのを防ぐ。
     */
    fun isWeatherDataReply(assistantReply: String): Boolean {
        val text = assistantReply.trim()
        if (text.isBlank()) return false
        val lower = text.lowercase(Locale.ROOT)

        val hasNumericWeatherMetric = Regex(
            "(?:-?\\d+(?:\\.\\d+)?\\s*(?:°[cCfF]|℃|℉|度|%|％|mm|hpa|m/s|km/h|mph|kt))|\\b(?:aqi|uv|pm2\\.5|pm10)\\s*[:：]?\\s*\\d",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(text)

        val refusalOrOffTopicSignals = listOf(
            "お答えできません", "お受けできません", "対応できません", "対応していません", "お答えしかねます",
            "天気専用", "ご相談専用", "天気に関することであれば", "データに含まれていません", "データがありません",
            "取得できませんでした", "確認できませんでした", "分かりかねます", "わかりかねます",
            "can't write", "cannot write", "can't help with", "cannot help with", "cannot assist",
            "can't assist", "only for weather", "only answer weather", "only help with weather",
            "not in the provided data", "not present in the provided data", "don't have data",
            "no data available", "unable to answer",
            "도와드릴 수 없", "답변할 수 없", "无法编写", "無法編寫", "无法回答", "無法回答",
            "no puedo escribir", "je ne peux pas", "não posso", "не могу", "không thể", "non posso"
        )
        if (!hasNumericWeatherMetric && refusalOrOffTopicSignals.any { lower.contains(it) }) {
            return false
        }
        if (hasNumericWeatherMetric) return true

        val jaWeatherContent = listOf(
            "晴れ", "快晴", "曇り", "くもり", "雨が降", "雨となり", "雨の見込", "雨の心配", "雨雲", "大雨", "小雨",
            "にわか雨", "雷雨", "強雨", "雪が降", "大雪", "積雪", "降水", "雨量", "最高気温", "最低気温", "気温は",
            "気温が", "体感温度", "冷え込", "肌寒", "底冷え", "暖かく", "暑く", "猛暑", "真冬", "湿度", "乾燥",
            "露点", "気圧", "強風", "暴風", "突風", "風速", "風も", "風が", "北風", "南風", "東風", "西風",
            "台風", "警報", "注意報", "特別警報", "キキクル", "警戒レベル", "紫外線", "大気質", "空気質",
            "花粉", "黄砂", "視程", "視界", "濃霧", "日の出", "日の入", "日没", "月齢", "月相", "満月", "新月",
            "ナウキャスト", "傘が必要", "傘を持", "傘があると", "厚手", "薄手", "上着", "コート", "ダウン",
            "マフラー", "手袋", "ニット", "ヒートテック", "重ね着", "長袖", "半袖", "洗濯物", "外干し"
        )
        if (jaWeatherContent.any { text.contains(it) }) return true

        val enWeatherRegex = Regex(
            "\\b(sunny|clear sky|mostly clear|partly cloudy|cloudy|overcast|rain|raining|rainy|showers|drizzle|downpour|thunderstorm|snow|snowing|sleet|hail|fog|mist|windy|gusts?|breeze|gale|humid|humidity|dew point|barometric|pressure|temperature|feels like|high of|low of|chilly|freezing|warm|hot|cold|uv index|air quality|pollen|visibility|sunrise|sunset|moon phase|full moon|new moon|lunar|advisory|warning|alert|typhoon|hurricane|umbrella|coat|jacket|sweater|scarf|gloves|layering|layers)\\b",
            RegexOption.IGNORE_CASE
        )
        if (enWeatherRegex.containsMatchIn(lower)) return true

        val intlWeatherContent = listOf(
            "맑", "흐림", "비가", "눈이", "기온", "습도", "기압", "강수", "바람", "경보", "주의보", "우산", "옷차림",
            "晴", "多云", "多雲", "阴天", "陰天", "下雨", "降雪", "气温", "氣溫", "湿度", "濕度", "气压", "氣壓", "风速", "風速", "雨伞", "雨傘",
            "soleado", "nublado", "lluvia", "nieve", "temperatura", "humedad", "viento", "presión",
            "ensoleillé", "nuageux", "pluie", "neige", "température", "humidité", "vent", "pression",
            "ensolarado", "chuva", "vento",
            "ясно", "облачно", "дождь", "снег", "температур", "влажност", "ветер", "давлен",
            "nắng", "mưa", "nhiệt độ", "độ ẩm", "gió",
            "soleggiato", "nuvoloso", "pioggia", "neve", "umidità", "vento", "pressione"
        )
        return intlWeatherContent.any { lower.contains(it) }
    }

    /**
     * データ提供元（JMA / Open-Meteo / NOAA / ECMWF 等）の簡潔かつ多言語対応した出典表記を生成する。
     */
    fun buildProviderAttribution(
        primaryWeather: WeatherData,
        otherLocationWeathers: List<WeatherData>,
        language: AppLanguage
    ): String? {
        val rawSources = buildList {
            if (primaryWeather.dataSourceName.isNotBlank()) add(primaryWeather.dataSourceName.trim())
            otherLocationWeathers.forEach { w ->
                if (w.dataSourceName.isNotBlank()) add(w.dataSourceName.trim())
            }
        }
        if (rawSources.isEmpty()) return null
        val providers = rawSources
            .flatMap { localizeDataSourceNames(it, language) }
            .distinct()
        if (providers.isEmpty()) return null
        val joined = providers.joinToString(" · ")
        val prefix = when (language) {
            AppLanguage.JAPANESE -> "データ元"
            AppLanguage.KOREAN -> "출처"
            AppLanguage.SIMPLIFIED_CHINESE -> "数据来源"
            AppLanguage.TRADITIONAL_CHINESE -> "資料來源"
            AppLanguage.ENGLISH -> "Source"
            AppLanguage.SPANISH -> "Fuente"
            AppLanguage.FRENCH -> "Source"
            AppLanguage.PORTUGUESE -> "Fonte"
            AppLanguage.RUSSIAN -> "Источник"
            AppLanguage.VIETNAMESE -> "Nguồn"
            AppLanguage.ITALIAN -> "Fonte"
        }
        return "$prefix: $joined"
    }

    internal fun localizeDataSourceNames(raw: String, language: AppLanguage): List<String> {
        val stripped = raw
            .replace(
                Regex(
                    "^(?:\\s*(?:気象データ提供元|データ提供元|提供元|データ元|出典|Source|Fuente|Fonte|Источник|Nguồn|数据来源|資料來源|출처)\\s*[:：]\\s*)+",
                    RegexOption.IGNORE_CASE
                ),
                ""
            )
            .trim()
        if (stripped.isEmpty()) return emptyList()

        val matched = mutableListOf<String>()
        val hasJma = stripped.contains("気象庁") || Regex("(?<![A-Za-z0-9_])JMA(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE).containsMatchIn(stripped)
        val hasOpenMeteo = Regex("Open-?Meteo", RegexOption.IGNORE_CASE).containsMatchIn(stripped)
        val hasNoaa = Regex("(?<![A-Za-z0-9_])NOAA(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE).containsMatchIn(stripped) || stripped.contains("米国気象局")
        val hasNws = Regex("(?<![A-Za-z0-9_])NWS(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE).containsMatchIn(stripped)
        val hasEcmwf = Regex("(?<![A-Za-z0-9_])ECMWF(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE).containsMatchIn(stripped) || stripped.contains("欧州中期予報センター")
        val hasMeteoAlarm = Regex("(?<![A-Za-z0-9_])MeteoAlarm(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE).containsMatchIn(stripped)

        if (hasJma) {
            matched.add(
                when (language) {
                    AppLanguage.JAPANESE -> "気象庁 (JMA)"
                    AppLanguage.KOREAN -> "일본 기상청 (JMA)"
                    AppLanguage.SIMPLIFIED_CHINESE -> "日本气象厅 (JMA)"
                    AppLanguage.TRADITIONAL_CHINESE -> "日本氣象廳 (JMA)"
                    AppLanguage.ENGLISH,
                    AppLanguage.SPANISH,
                    AppLanguage.FRENCH,
                    AppLanguage.PORTUGUESE,
                    AppLanguage.RUSSIAN,
                    AppLanguage.VIETNAMESE,
                    AppLanguage.ITALIAN -> "JMA"
                }
            )
        }
        if (hasNoaa && hasNws) {
            matched.add("NOAA/NWS")
        } else if (hasNoaa) {
            matched.add("NOAA")
        } else if (hasNws) {
            matched.add("NWS")
        }
        if (hasOpenMeteo) {
            matched.add("Open-Meteo")
        }
        if (hasEcmwf) {
            matched.add("ECMWF")
        }
        if (hasMeteoAlarm) {
            matched.add("MeteoAlarm")
        }

        return if (matched.isNotEmpty()) matched else listOf(stripped)
    }

    private fun sourceLabelCity(cityName: String, lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "${cityName}の天気"
        AppLanguage.KOREAN -> "$cityName 날씨"
        AppLanguage.SIMPLIFIED_CHINESE -> "${cityName}天气"
        AppLanguage.TRADITIONAL_CHINESE -> "${cityName}天氣"
        AppLanguage.ENGLISH -> "$cityName weather"
        AppLanguage.SPANISH -> "Clima en $cityName"
        AppLanguage.FRENCH -> "Météo à $cityName"
        AppLanguage.PORTUGUESE -> "Clima em $cityName"
        AppLanguage.RUSSIAN -> "Погода: $cityName"
        AppLanguage.VIETNAMESE -> "Thời tiết $cityName"
        AppLanguage.ITALIAN -> "Meteo $cityName"
    }

    private fun sourceLabelRadar(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "雨雲レーダー"
        AppLanguage.KOREAN -> "강수 레이더"
        AppLanguage.SIMPLIFIED_CHINESE -> "降水雷达"
        AppLanguage.TRADITIONAL_CHINESE -> "降雨雷達"
        AppLanguage.ENGLISH -> "Radar"
        AppLanguage.SPANISH -> "Radar"
        AppLanguage.FRENCH -> "Radar"
        AppLanguage.PORTUGUESE -> "Radar"
        AppLanguage.RUSSIAN -> "Радар"
        AppLanguage.VIETNAMESE -> "Radar mưa"
        AppLanguage.ITALIAN -> "Radar"
    }

    private fun sourceLabelHourly(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "時間別予報"
        AppLanguage.KOREAN -> "시간별 예보"
        AppLanguage.SIMPLIFIED_CHINESE -> "逐小时预报"
        AppLanguage.TRADITIONAL_CHINESE -> "逐小時預報"
        AppLanguage.ENGLISH -> "Hourly forecast"
        AppLanguage.SPANISH -> "Por horas"
        AppLanguage.FRENCH -> "Par heure"
        AppLanguage.PORTUGUESE -> "Por hora"
        AppLanguage.RUSSIAN -> "Почасовой"
        AppLanguage.VIETNAMESE -> "Theo giờ"
        AppLanguage.ITALIAN -> "Orarie"
    }

    private fun sourceLabelWeekly(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "7日間予報"
        AppLanguage.KOREAN -> "7일 예보"
        AppLanguage.SIMPLIFIED_CHINESE -> "7天预报"
        AppLanguage.TRADITIONAL_CHINESE -> "7天預報"
        AppLanguage.ENGLISH -> "7-day forecast"
        AppLanguage.SPANISH -> "7 días"
        AppLanguage.FRENCH -> "7 jours"
        AppLanguage.PORTUGUESE -> "7 dias"
        AppLanguage.RUSSIAN -> "На 7 дней"
        AppLanguage.VIETNAMESE -> "7 ngày"
        AppLanguage.ITALIAN -> "7 giorni"
    }

    private fun sourceLabelWind(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "風の詳細"
        AppLanguage.KOREAN -> "바람 상세"
        AppLanguage.SIMPLIFIED_CHINESE -> "风力详情"
        AppLanguage.TRADITIONAL_CHINESE -> "風力詳情"
        AppLanguage.ENGLISH -> "Wind details"
        AppLanguage.SPANISH -> "Viento"
        AppLanguage.FRENCH -> "Vent"
        AppLanguage.PORTUGUESE -> "Vento"
        AppLanguage.RUSSIAN -> "Ветер"
        AppLanguage.VIETNAMESE -> "Chi tiết gió"
        AppLanguage.ITALIAN -> "Vento"
    }

    private fun sourceLabelAlerts(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "警報・防災情報"
        AppLanguage.KOREAN -> "경보 상세"
        AppLanguage.SIMPLIFIED_CHINESE -> "警报详情"
        AppLanguage.TRADITIONAL_CHINESE -> "警報詳情"
        AppLanguage.ENGLISH -> "Weather alerts"
        AppLanguage.SPANISH -> "Alertas"
        AppLanguage.FRENCH -> "Alertes"
        AppLanguage.PORTUGUESE -> "Alertas"
        AppLanguage.RUSSIAN -> "Предупреждения"
        AppLanguage.VIETNAMESE -> "Cảnh báo"
        AppLanguage.ITALIAN -> "Allerte"
    }

    private fun sourceLabelUv(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "紫外線 (UV)"
        AppLanguage.KOREAN -> "자외선"
        AppLanguage.SIMPLIFIED_CHINESE -> "紫外线"
        AppLanguage.TRADITIONAL_CHINESE -> "紫外線"
        AppLanguage.ENGLISH -> "UV Index"
        AppLanguage.SPANISH -> "Índice UV"
        AppLanguage.FRENCH -> "Indice UV"
        AppLanguage.PORTUGUESE -> "Índice UV"
        AppLanguage.RUSSIAN -> "УФ-индекс"
        AppLanguage.VIETNAMESE -> "Chỉ số UV"
        AppLanguage.ITALIAN -> "Indice UV"
    }

    private fun sourceLabelAqi(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "空気質 (AQI)"
        AppLanguage.KOREAN -> "대기질"
        AppLanguage.SIMPLIFIED_CHINESE -> "空气质量"
        AppLanguage.TRADITIONAL_CHINESE -> "空氣品質"
        AppLanguage.ENGLISH -> "Air Quality"
        AppLanguage.SPANISH -> "Calidad del aire"
        AppLanguage.FRENCH -> "Qualité de l'air"
        AppLanguage.PORTUGUESE -> "Qualidade do ar"
        AppLanguage.RUSSIAN -> "Качество воздуха"
        AppLanguage.VIETNAMESE -> "Chất lượng không khí"
        AppLanguage.ITALIAN -> "Qualità dell'aria"
    }

    private fun sourceLabelPressure(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "気圧"
        AppLanguage.KOREAN -> "기압"
        AppLanguage.SIMPLIFIED_CHINESE -> "气压"
        AppLanguage.TRADITIONAL_CHINESE -> "氣壓"
        AppLanguage.ENGLISH -> "Pressure"
        AppLanguage.SPANISH -> "Presión"
        AppLanguage.FRENCH -> "Pression"
        AppLanguage.PORTUGUESE -> "Pressão"
        AppLanguage.RUSSIAN -> "Давление"
        AppLanguage.VIETNAMESE -> "Áp suất"
        AppLanguage.ITALIAN -> "Pressione"
    }

    private fun sourceLabelHumidity(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "湿度・露点"
        AppLanguage.KOREAN -> "습도·이슬점"
        AppLanguage.SIMPLIFIED_CHINESE -> "湿度与露点"
        AppLanguage.TRADITIONAL_CHINESE -> "濕度與露點"
        AppLanguage.ENGLISH -> "Humidity"
        AppLanguage.SPANISH -> "Humedad"
        AppLanguage.FRENCH -> "Humidité"
        AppLanguage.PORTUGUESE -> "Umidade"
        AppLanguage.RUSSIAN -> "Влажность"
        AppLanguage.VIETNAMESE -> "Độ ẩm"
        AppLanguage.ITALIAN -> "Umidità"
    }

    private fun sourceLabelFeelsLike(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "体感温度"
        AppLanguage.KOREAN -> "체감 온도"
        AppLanguage.SIMPLIFIED_CHINESE -> "体感温度"
        AppLanguage.TRADITIONAL_CHINESE -> "體感溫度"
        AppLanguage.ENGLISH -> "Feels like"
        AppLanguage.SPANISH -> "Sensación térmica"
        AppLanguage.FRENCH -> "Ressenti"
        AppLanguage.PORTUGUESE -> "Sensação térmica"
        AppLanguage.RUSSIAN -> "Ощущается как"
        AppLanguage.VIETNAMESE -> "Cảm giác như"
        AppLanguage.ITALIAN -> "Percepita"
    }

    private fun sourceLabelSun(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "日の出・日の入"
        AppLanguage.KOREAN -> "일출·일몰"
        AppLanguage.SIMPLIFIED_CHINESE -> "日出与日落"
        AppLanguage.TRADITIONAL_CHINESE -> "日出與日落"
        AppLanguage.ENGLISH -> "Sunrise & Sunset"
        AppLanguage.SPANISH -> "Amanecer y atardecer"
        AppLanguage.FRENCH -> "Lever & coucher"
        AppLanguage.PORTUGUESE -> "Nascer e pôr do sol"
        AppLanguage.RUSSIAN -> "Восход и закат"
        AppLanguage.VIETNAMESE -> "Mặt trời"
        AppLanguage.ITALIAN -> "Alba e tramonto"
    }

    private fun sourceLabelMoon(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "月の満ち欠け"
        AppLanguage.KOREAN -> "달의 위상"
        AppLanguage.SIMPLIFIED_CHINESE -> "月相"
        AppLanguage.TRADITIONAL_CHINESE -> "月相"
        AppLanguage.ENGLISH -> "Moon phase"
        AppLanguage.SPANISH -> "Fase lunar"
        AppLanguage.FRENCH -> "Phase lunaire"
        AppLanguage.PORTUGUESE -> "Fase da lua"
        AppLanguage.RUSSIAN -> "Фаза луны"
        AppLanguage.VIETNAMESE -> "Tuần trăng"
        AppLanguage.ITALIAN -> "Fase lunare"
    }

    private fun sourceLabelVisibility(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "視程"
        AppLanguage.KOREAN -> "가시거리"
        AppLanguage.SIMPLIFIED_CHINESE -> "能见度"
        AppLanguage.TRADITIONAL_CHINESE -> "能見度"
        AppLanguage.ENGLISH -> "Visibility"
        AppLanguage.SPANISH -> "Visibilidad"
        AppLanguage.FRENCH -> "Visibilité"
        AppLanguage.PORTUGUESE -> "Visibilidade"
        AppLanguage.RUSSIAN -> "Видимость"
        AppLanguage.VIETNAMESE -> "Tầm nhìn"
        AppLanguage.ITALIAN -> "Visibilità"
    }

    private fun sourceLabelPrecipitation(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "降水量"
        AppLanguage.KOREAN -> "강수량"
        AppLanguage.SIMPLIFIED_CHINESE -> "降水量"
        AppLanguage.TRADITIONAL_CHINESE -> "降水量"
        AppLanguage.ENGLISH -> "Precipitation"
        AppLanguage.SPANISH -> "Precipitación"
        AppLanguage.FRENCH -> "Précipitations"
        AppLanguage.PORTUGUESE -> "Precipitação"
        AppLanguage.RUSSIAN -> "Осадки"
        AppLanguage.VIETNAMESE -> "Lượng mưa"
        AppLanguage.ITALIAN -> "Precipitazioni"
    }

    private fun categoryLabelCurrent(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "現在・気圧・露点"
        AppLanguage.KOREAN -> "현재·기압·이슬점"
        AppLanguage.SIMPLIFIED_CHINESE -> "当前·气压·露点"
        AppLanguage.TRADITIONAL_CHINESE -> "目前·氣壓·露點"
        AppLanguage.ENGLISH -> "Current & Pressure"
        AppLanguage.SPANISH -> "Actual y presión"
        AppLanguage.FRENCH -> "Actuel & pression"
        AppLanguage.PORTUGUESE -> "Atual e pressão"
        AppLanguage.RUSSIAN -> "Сейчас и давление"
        AppLanguage.VIETNAMESE -> "Hiện tại & áp suất"
        AppLanguage.ITALIAN -> "Attuale e pressione"
    }

    private fun categoryLabelHourly(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "24時間予報"
        AppLanguage.KOREAN -> "24시간 예보"
        AppLanguage.SIMPLIFIED_CHINESE -> "24小时预报"
        AppLanguage.TRADITIONAL_CHINESE -> "24小時預報"
        AppLanguage.ENGLISH -> "24h Hourly"
        AppLanguage.SPANISH -> "24 h por hora"
        AppLanguage.FRENCH -> "Prévisions 24 h"
        AppLanguage.PORTUGUESE -> "Previsão 24h"
        AppLanguage.RUSSIAN -> "Почасовой (24 ч)"
        AppLanguage.VIETNAMESE -> "Dự báo 24 giờ"
        AppLanguage.ITALIAN -> "Orarie 24h"
    }

    private fun categoryLabelWeekly(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "7日間予報"
        AppLanguage.KOREAN -> "7일 예보"
        AppLanguage.SIMPLIFIED_CHINESE -> "7天预报"
        AppLanguage.TRADITIONAL_CHINESE -> "7天預報"
        AppLanguage.ENGLISH -> "7-Day Forecast"
        AppLanguage.SPANISH -> "Pronóstico 7 días"
        AppLanguage.FRENCH -> "Prévisions 7 jours"
        AppLanguage.PORTUGUESE -> "Previsão 7 dias"
        AppLanguage.RUSSIAN -> "Прогноз на 7 дн."
        AppLanguage.VIETNAMESE -> "Dự báo 7 ngày"
        AppLanguage.ITALIAN -> "Previsioni 7 giorni"
    }

    private fun categoryLabelWind(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "風向・突風"
        AppLanguage.KOREAN -> "풍향·돌풍"
        AppLanguage.SIMPLIFIED_CHINESE -> "风向·阵风"
        AppLanguage.TRADITIONAL_CHINESE -> "風向·陣風"
        AppLanguage.ENGLISH -> "Wind & Gusts"
        AppLanguage.SPANISH -> "Viento y rachas"
        AppLanguage.FRENCH -> "Vent & rafales"
        AppLanguage.PORTUGUESE -> "Vento e rajadas"
        AppLanguage.RUSSIAN -> "Ветер и порывы"
        AppLanguage.VIETNAMESE -> "Gió & gió giật"
        AppLanguage.ITALIAN -> "Vento e raffiche"
    }

    private fun categoryLabelSunUv(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "UV・日の出日没"
        AppLanguage.KOREAN -> "자외선·일출/일몰"
        AppLanguage.SIMPLIFIED_CHINESE -> "紫外线·日出日落"
        AppLanguage.TRADITIONAL_CHINESE -> "紫外線·日出日落"
        AppLanguage.ENGLISH -> "UV & Daylight"
        AppLanguage.SPANISH -> "UV y sol"
        AppLanguage.FRENCH -> "UV & soleil"
        AppLanguage.PORTUGUESE -> "UV e sol"
        AppLanguage.RUSSIAN -> "УФ и солнце"
        AppLanguage.VIETNAMESE -> "UV & mặt trời"
        AppLanguage.ITALIAN -> "UV e sole"
    }

    private fun categoryLabelAqi(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "大気質・PM2.5"
        AppLanguage.KOREAN -> "대기질·PM2.5"
        AppLanguage.SIMPLIFIED_CHINESE -> "空气质量·PM2.5"
        AppLanguage.TRADITIONAL_CHINESE -> "空氣品質·PM2.5"
        AppLanguage.ENGLISH -> "Air Quality"
        AppLanguage.SPANISH -> "Calidad del aire"
        AppLanguage.FRENCH -> "Qualité de l'air"
        AppLanguage.PORTUGUESE -> "Qualidade do ar"
        AppLanguage.RUSSIAN -> "Качество воздуха"
        AppLanguage.VIETNAMESE -> "Chất lượng không khí"
        AppLanguage.ITALIAN -> "Qualità dell'aria"
    }

    private fun categoryLabelYesterday(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "前日比較"
        AppLanguage.KOREAN -> "어제 비교"
        AppLanguage.SIMPLIFIED_CHINESE -> "昨日对比"
        AppLanguage.TRADITIONAL_CHINESE -> "昨日對比"
        AppLanguage.ENGLISH -> "vs Yesterday"
        AppLanguage.SPANISH -> "vs. ayer"
        AppLanguage.FRENCH -> "vs hier"
        AppLanguage.PORTUGUESE -> "vs. ontem"
        AppLanguage.RUSSIAN -> "К вчерашнему"
        AppLanguage.VIETNAMESE -> "So với hôm qua"
        AppLanguage.ITALIAN -> "vs ieri"
    }

    private fun categoryLabelAlerts(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "警報・気象庁概況"
        AppLanguage.KOREAN -> "경보·기상 개황"
        AppLanguage.SIMPLIFIED_CHINESE -> "警报·官方概况"
        AppLanguage.TRADITIONAL_CHINESE -> "警報·官方概況"
        AppLanguage.ENGLISH -> "Alerts & Bulletins"
        AppLanguage.SPANISH -> "Alertas y avisos"
        AppLanguage.FRENCH -> "Alertes & bulletins"
        AppLanguage.PORTUGUESE -> "Alertas e avisos"
        AppLanguage.RUSSIAN -> "Оповещения"
        AppLanguage.VIETNAMESE -> "Cảnh báo & bản tin"
        AppLanguage.ITALIAN -> "Allerte e bollettini"
    }

    private fun quickAlertQuestion(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "警報や注意すべき点は？"
        AppLanguage.KOREAN -> "경보와 주의할 점은?"
        AppLanguage.SIMPLIFIED_CHINESE -> "有哪些警报和注意事项？"
        AppLanguage.TRADITIONAL_CHINESE -> "有哪些警報與注意事項？"
        AppLanguage.ENGLISH -> "What alerts should I watch out for?"
        AppLanguage.SPANISH -> "¿Qué alertas debo tener en cuenta?"
        AppLanguage.FRENCH -> "Quelles alertes dois-je surveiller ?"
        AppLanguage.PORTUGUESE -> "Quais alertas devo observar?"
        AppLanguage.RUSSIAN -> "Какие предупреждения действуют?"
        AppLanguage.VIETNAMESE -> "Cần lưu ý cảnh báo nào?"
        AppLanguage.ITALIAN -> "Quali allerte devo tenere d'occhio?"
    }

    private fun quickRainQuestion(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "雨はいつ降っていつ止む？"
        AppLanguage.KOREAN -> "비는 언제 오고 언제 그치나요?"
        AppLanguage.SIMPLIFIED_CHINESE -> "雨什么时候下、什么时候停？"
        AppLanguage.TRADITIONAL_CHINESE -> "雨什麼時候下、什麼時候停？"
        AppLanguage.ENGLISH -> "When will the rain start or stop?"
        AppLanguage.SPANISH -> "¿Cuándo empezará o parará la lluvia?"
        AppLanguage.FRENCH -> "Quand la pluie va-t-elle commencer ou s'arrêter ?"
        AppLanguage.PORTUGUESE -> "Quando a chuva começa ou para?"
        AppLanguage.RUSSIAN -> "Когда пойдёт и закончится дождь?"
        AppLanguage.VIETNAMESE -> "Khi nào mưa bắt đầu và tạnh?"
        AppLanguage.ITALIAN -> "Quando inizia o smette di piovere?"
    }

    private fun quickLaundryOutingQuestion(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "外出や洗濯に向く時間帯は？"
        AppLanguage.KOREAN -> "외출이나 빨래하기 좋은 시간은?"
        AppLanguage.SIMPLIFIED_CHINESE -> "几点适合外出或晾晒衣服？"
        AppLanguage.TRADITIONAL_CHINESE -> "幾點適合外出或曬衣服？"
        AppLanguage.ENGLISH -> "Best time to go out or dry laundry?"
        AppLanguage.SPANISH -> "¿Mejor hora para salir o tender ropa?"
        AppLanguage.FRENCH -> "Meilleur moment pour sortir ou étendre le linge ?"
        AppLanguage.PORTUGUESE -> "Melhor horário para sair ou secar roupa?"
        AppLanguage.RUSSIAN -> "Когда лучше выйти или сушить бельё?"
        AppLanguage.VIETNAMESE -> "Giờ nào đẹp để ra ngoài hay phơi đồ?"
        AppLanguage.ITALIAN -> "Orario migliore per uscire o stendere?"
    }

    private fun quickTempSwingQuestion(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "朝晩の寒暖差と服装の目安は？"
        AppLanguage.KOREAN -> "일교차와 옷차림 팁을 알려줘"
        AppLanguage.SIMPLIFIED_CHINESE -> "早晚温差大吗？怎么穿合适？"
        AppLanguage.TRADITIONAL_CHINESE -> "早晚溫差大嗎？怎麼穿合適？"
        AppLanguage.ENGLISH -> "How big is the temperature swing today?"
        AppLanguage.SPANISH -> "¿Cómo es el cambio térmico hoy y qué vestir?"
        AppLanguage.FRENCH -> "Quel est l'écart de température aujourd'hui ?"
        AppLanguage.PORTUGUESE -> "Como fica a variação térmica hoje?"
        AppLanguage.RUSSIAN -> "Какой перепад температур и что надеть?"
        AppLanguage.VIETNAMESE -> "Chênh lệch nhiệt độ hôm nay thế nào?"
        AppLanguage.ITALIAN -> "Quanto varia la temperatura oggi?"
    }

    private fun quickOutfitAdviceQuestion(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "今の体感に合う服装は？"
        AppLanguage.KOREAN -> "지금 체감 온도에 맞는 옷차림은?"
        AppLanguage.SIMPLIFIED_CHINESE -> "按现在体感温度穿什么合适？"
        AppLanguage.TRADITIONAL_CHINESE -> "依現在體感溫度穿什麼合適？"
        AppLanguage.ENGLISH -> "What should I wear for how it feels?"
        AppLanguage.SPANISH -> "¿Qué ropa conviene para la sensación actual?"
        AppLanguage.FRENCH -> "Comment s'habiller selon le ressenti actuel ?"
        AppLanguage.PORTUGUESE -> "Que roupa combina com a sensação atual?"
        AppLanguage.RUSSIAN -> "Что лучше надеть по ощущениям?"
        AppLanguage.VIETNAMESE -> "Nên mặc gì theo cảm giác hiện tại?"
        AppLanguage.ITALIAN -> "Come vestirsi in base alla percepita?"
    }

    private fun quickWeeklyQuestion(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "今週の天気の流れを教えて"
        AppLanguage.KOREAN -> "이번 주 날씨 흐름을 알려줘"
        AppLanguage.SIMPLIFIED_CHINESE -> "介绍一下这周的天气趋势"
        AppLanguage.TRADITIONAL_CHINESE -> "介紹一下這週的天氣趨勢"
        AppLanguage.ENGLISH -> "How does the 7-day forecast look?"
        AppLanguage.SPANISH -> "¿Cómo se ve el pronóstico de 7 días?"
        AppLanguage.FRENCH -> "Quelle est la tendance sur 7 jours ?"
        AppLanguage.PORTUGUESE -> "Como está a previsão para os 7 dias?"
        AppLanguage.RUSSIAN -> "Какой прогноз на ближайшие 7 дней?"
        AppLanguage.VIETNAMESE -> "Diễn biến thời tiết 7 ngày tới?"
        AppLanguage.ITALIAN -> "Come sono le previsioni per i 7 giorni?"
    }

    private fun quickAirUvQuestion(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "空気質や紫外線は大丈夫？"
        AppLanguage.KOREAN -> "대기질과 자외선은 괜찮나요?"
        AppLanguage.SIMPLIFIED_CHINESE -> "空气质量和紫外线怎么样？"
        AppLanguage.TRADITIONAL_CHINESE -> "空氣品質和紫外線怎麼樣？"
        AppLanguage.ENGLISH -> "How are air quality and UV today?"
        AppLanguage.SPANISH -> "¿Cómo están la calidad del aire y los rayos UV?"
        AppLanguage.FRENCH -> "Comment sont la qualité de l'air et les UV ?"
        AppLanguage.PORTUGUESE -> "Como estão a qualidade do ar e o UV?"
        AppLanguage.RUSSIAN -> "Как дела с воздухом и УФ-индексом?"
        AppLanguage.VIETNAMESE -> "Chất lượng không khí và tia UV thế nào?"
        AppLanguage.ITALIAN -> "Come sono qualità dell'aria e UV?"
    }

    private fun quickPressureComfortQuestion(lang: AppLanguage) = when (lang) {
        AppLanguage.JAPANESE -> "気圧・湿度・風の過ごしやすさは？"
        AppLanguage.KOREAN -> "기압·습도·바람 상태는 어떤가요?"
        AppLanguage.SIMPLIFIED_CHINESE -> "气压、湿度和风力舒适吗？"
        AppLanguage.TRADITIONAL_CHINESE -> "氣壓、濕度和風力舒適嗎？"
        AppLanguage.ENGLISH -> "How are pressure, humidity, and wind?"
        AppLanguage.SPANISH -> "¿Cómo están la presión, humedad y viento?"
        AppLanguage.FRENCH -> "Comment sont la pression, l'humidité et le vent ?"
        AppLanguage.PORTUGUESE -> "Como estão pressão, umidade e vento?"
        AppLanguage.RUSSIAN -> "Каковы давление, влажность и ветер?"
        AppLanguage.VIETNAMESE -> "Áp suất, độ ẩm và gió hôm nay ra sao?"
        AppLanguage.ITALIAN -> "Come sono pressione, umidità e vento?"
    }
}
