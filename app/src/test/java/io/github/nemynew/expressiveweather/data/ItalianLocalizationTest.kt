package io.github.nemynew.expressiveweather.data

import io.github.nemynew.expressiveweather.theme.AccentColorMode
import io.github.nemynew.expressiveweather.theme.ThemeMode
import io.github.nemynew.expressiveweather.theme.ThemePreset
import io.github.nemynew.expressiveweather.ui.components.DashboardTileType
import io.github.nemynew.expressiveweather.ui.widget.MaterialWidgetShape
import io.github.nemynew.expressiveweather.ui.widget.WidgetConfig
import io.github.nemynew.expressiveweather.ui.widget.WidgetStyle
import io.github.nemynew.expressiveweather.ui.widget.WidgetUiModelBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ItalianLocalizationTest {

    private fun assertLocalizedItalian(
        context: String,
        itText: String,
        en: String,
        ja: String
    ) {
        assertTrue("$context should not be blank", itText.isNotBlank())
        assertNotEquals("$context should differ from English ($en)", en, itText)
        assertNotEquals("$context should differ from Japanese ($ja)", ja, itText)
    }

    @Test
    fun appLanguage_resolvesItalianCodesLocaleAndFull11x11DisplayNames() {
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromCode("it"))
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromCode("it-IT"))
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromCode("it_IT"))
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromCode("IT"))
        assertEquals("it", AppLanguage.ITALIAN.code)
        assertEquals("Italiano", AppLanguage.ITALIAN.displayName)
        assertEquals(Locale.ITALY, AppLanguage.ITALIAN.locale)
        assertSame(ItalianStrings, AppLanguage.ITALIAN.strings)

        // Full 11x11 getDisplayNameIn matrix
        assertEquals(11, AppLanguage.entries.size)
        for (target in AppLanguage.entries) {
            for (displayLang in AppLanguage.entries) {
                val name = target.getDisplayNameIn(displayLang)
                assertTrue(
                    "Display name of $target in $displayLang should not be blank",
                    name.isNotBlank()
                )
            }
        }

        // Italian name across all 11 languages
        assertEquals("イタリア語", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.JAPANESE))
        assertEquals("이탈리아어", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.KOREAN))
        assertEquals("意大利语", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.SIMPLIFIED_CHINESE))
        assertEquals("義大利語", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.TRADITIONAL_CHINESE))
        assertEquals("Italian", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.ENGLISH))
        assertEquals("Italiano", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.SPANISH))
        assertEquals("Italien", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.FRENCH))
        assertEquals("Italiano", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.PORTUGUESE))
        assertEquals("Итальянский", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.RUSSIAN))
        assertEquals("Tiếng Ý", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.VIETNAMESE))
        assertEquals("Italiano", AppLanguage.ITALIAN.getDisplayNameIn(AppLanguage.ITALIAN))

        // Other languages displayed in Italian
        assertEquals("Giapponese", AppLanguage.JAPANESE.getDisplayNameIn(AppLanguage.ITALIAN))
        assertEquals("Coreano", AppLanguage.KOREAN.getDisplayNameIn(AppLanguage.ITALIAN))
        assertEquals("Inglese", AppLanguage.ENGLISH.getDisplayNameIn(AppLanguage.ITALIAN))
        assertEquals("Spagnolo", AppLanguage.SPANISH.getDisplayNameIn(AppLanguage.ITALIAN))
        assertEquals("Francese", AppLanguage.FRENCH.getDisplayNameIn(AppLanguage.ITALIAN))
        assertEquals("Portoghese", AppLanguage.PORTUGUESE.getDisplayNameIn(AppLanguage.ITALIAN))
        assertEquals("Russo", AppLanguage.RUSSIAN.getDisplayNameIn(AppLanguage.ITALIAN))
        assertEquals("Vietnamita", AppLanguage.VIETNAMESE.getDisplayNameIn(AppLanguage.ITALIAN))
    }

    @Test
    fun italianStrings_providesNaturalIdiomaticStringsAndFormatters() {
        assertEquals("Impostazioni", ItalianStrings.settingsTitle)
        assertEquals("Fonti dati", ItalianStrings.dataSourcesTitle)
        assertEquals("Cambia lingua", ItalianStrings.changeLanguageTitle)
        assertEquals("Oggi", ItalianStrings.today)
        assertEquals("Domani", ItalianStrings.tomorrow)
        assertEquals("Ora", ItalianStrings.now)
        assertEquals("Vento", ItalianStrings.wind)
        assertEquals("Umidità", ItalianStrings.humidity)
        assertEquals("Precipitazioni", ItalianStrings.precipitation)

        assertLocalizedItalian("settingsTitle", ItalianStrings.settingsTitle, EnglishStrings.settingsTitle, JapaneseStrings.settingsTitle)
        assertLocalizedItalian("dataSourcesTitle", ItalianStrings.dataSourcesTitle, EnglishStrings.dataSourcesTitle, JapaneseStrings.dataSourcesTitle)
        assertLocalizedItalian("changeLanguageTitle", ItalianStrings.changeLanguageTitle, EnglishStrings.changeLanguageTitle, JapaneseStrings.changeLanguageTitle)
        assertLocalizedItalian("loadingWeather", ItalianStrings.loadingWeather, EnglishStrings.loadingWeather, JapaneseStrings.loadingWeather)
        assertLocalizedItalian("errorOccurred", ItalianStrings.errorOccurred, EnglishStrings.errorOccurred, JapaneseStrings.errorOccurred)
        assertLocalizedItalian("retry", ItalianStrings.retry, EnglishStrings.retry, JapaneseStrings.retry)

        assertTrue(ItalianStrings.feelsLike(22).contains("22"))
        assertEquals("1 ora fa", ItalianStrings.hoursAgo(1))
        assertEquals("3 ore fa", ItalianStrings.hoursAgo(3))
        assertEquals("1 giorno fa", ItalianStrings.daysAgo(1))
        assertEquals("5 giorni fa", ItalianStrings.daysAgo(5))
        assertTrue(ItalianStrings.clothingTip(18).isNotBlank())
        assertTrue(ItalianStrings.umbrellaTip(80, 5.0).isNotBlank())
    }

    @Test
    fun weatherConditionsDirectionsDaysAndTime_localizeToItalian() {
        WeatherCondition.entries.forEach { cond ->
            val label = cond.getLocalizedLabel(AppLanguage.ITALIAN)
            val tagline = cond.getLocalizedTagline(AppLanguage.ITALIAN)
            assertLocalizedItalian(
                context = "Condition $cond label",
                itText = label,
                en = cond.getLocalizedLabel(AppLanguage.ENGLISH),
                ja = cond.getLocalizedLabel(AppLanguage.JAPANESE)
            )
            assertLocalizedItalian(
                context = "Condition $cond tagline",
                itText = tagline,
                en = cond.getLocalizedTagline(AppLanguage.ENGLISH),
                ja = cond.getLocalizedTagline(AppLanguage.JAPANESE)
            )
        }
        assertEquals("Sereno", WeatherCondition.CLEAR.getLocalizedLabel(AppLanguage.ITALIAN))
        assertEquals("Pioggia", WeatherCondition.RAIN.getLocalizedLabel(AppLanguage.ITALIAN))
        assertEquals("Temporale", WeatherCondition.THUNDERSTORM.getLocalizedLabel(AppLanguage.ITALIAN))
        assertEquals("Neve", WeatherCondition.SNOW.getLocalizedLabel(AppLanguage.ITALIAN))
        assertEquals("Nebbia", WeatherCondition.FOG.getLocalizedLabel(AppLanguage.ITALIAN))

        // All 16 compass points in Italian (O = Ovest)
        val expectedDirections = listOf(
            "北" to "N",
            "北北東" to "NNE",
            "北東" to "NE",
            "東北東" to "ENE",
            "東" to "E",
            "東南東" to "ESE",
            "南東" to "SE",
            "南南東" to "SSE",
            "南" to "S",
            "南南西" to "SSO",
            "南西" to "SO",
            "西南西" to "OSO",
            "西" to "O",
            "西北西" to "ONO",
            "北西" to "NO",
            "北北西" to "NNO"
        )
        for ((jaDir, itDir) in expectedDirections) {
            assertEquals("Wind direction $jaDir", itDir, getLocalizedWindDirection(jaDir, AppLanguage.ITALIAN))
        }
        assertEquals("O", getLocalizedWindDirection(270f, AppLanguage.ITALIAN))
        assertEquals("SO", getLocalizedWindDirection(225f, AppLanguage.ITALIAN))

        // Bidirectional day labels round-trip
        val dayPairs = listOf(
            Triple("Today", "今日", "Oggi"),
            Triple("Tomorrow", "明日", "Domani"),
            Triple("Mon", "月", "Lun"),
            Triple("Tue", "火", "Mar"),
            Triple("Wed", "水", "Mer"),
            Triple("Thu", "木", "Gio"),
            Triple("Fri", "金", "Ven"),
            Triple("Sat", "土", "Sab"),
            Triple("Sun", "日", "Dom")
        )
        for ((en, ja, itDay) in dayPairs) {
            assertEquals(itDay, getLocalizedDayLabel(en, AppLanguage.ITALIAN))
            assertEquals(itDay, getLocalizedDayLabel(ja, AppLanguage.ITALIAN))
            assertEquals(en, getLocalizedDayLabel(itDay, AppLanguage.ENGLISH))
            assertEquals(ja, getLocalizedDayLabel(itDay, AppLanguage.JAPANESE))
        }

        // Time label ("Ora" / "Adesso") round-trip
        assertEquals("Ora", getLocalizedTimeLabel("Now", AppLanguage.ITALIAN))
        assertEquals("Ora", getLocalizedTimeLabel("現在", AppLanguage.ITALIAN))
        assertEquals("Ora", getLocalizedTimeLabel("Adesso", AppLanguage.ITALIAN))
        assertEquals("Now", getLocalizedTimeLabel("Ora", AppLanguage.ENGLISH))
        assertEquals("現在", getLocalizedTimeLabel("Ora", AppLanguage.JAPANESE))
        assertEquals("Now", getLocalizedTimeLabel("Adesso", AppLanguage.ENGLISH))
        assertEquals("現在", getLocalizedTimeLabel("Adesso", AppLanguage.JAPANESE))
    }

    @Test
    fun cityDictionaryAndMasterSearch_supportItalianAndGlobalCities() {
        assertEquals("Roma", EuropeanCityDictionary.translateToItalian("ローマ", "Rome"))
        assertEquals("Milano", EuropeanCityDictionary.translateToItalian("ミラノ", "Milan"))
        assertEquals("Venezia", EuropeanCityDictionary.translateToItalian("ヴェネツィア", "Venice"))
        assertEquals("Firenze", EuropeanCityDictionary.translateToItalian("フィレンツェ", "Florence"))
        assertEquals("Napoli", EuropeanCityDictionary.translateToItalian("ナポリ", "Naples"))
        assertEquals("Torino", EuropeanCityDictionary.translateToItalian("トリノ", "Turin"))
        assertEquals("Genova", EuropeanCityDictionary.translateToItalian("ジェノヴァ", "Genoa"))
        assertEquals("Londra", EuropeanCityDictionary.translateToItalian("ロンドン", "London"))
        assertEquals("Parigi", EuropeanCityDictionary.translateToItalian("パリ", "Paris"))
        assertEquals("Berlino", EuropeanCityDictionary.translateToItalian("ベルリン", "Berlin"))
        assertEquals("Monaco di Baviera", EuropeanCityDictionary.translateToItalian("ミュンヘン", "Munich"))
        assertEquals("Barcellona", EuropeanCityDictionary.translateToItalian("バルセロナ", "Barcelona"))
        assertEquals("Lisbona", EuropeanCityDictionary.translateToItalian("リスボン", "Lisbon"))
        assertEquals("Praga", EuropeanCityDictionary.translateToItalian("プラハ", "Prague"))
        assertEquals("Atene", EuropeanCityDictionary.translateToItalian("アテネ", "Athens"))
        assertEquals("Mosca", EuropeanCityDictionary.translateToItalian("モスクワ", "Moscow"))
        assertEquals("Pechino", EuropeanCityDictionary.translateToItalian("北京", "Beijing"))
        assertEquals("Tokyo", EuropeanCityDictionary.translateToItalian("東京都", "Tokyo"))

        val rome = City("rome", "ローマ", "Rome", "イタリア", 41.9028, 12.4964)
        val milan = City("milan", "ミラノ", "Milan", "イタリア", 45.4642, 9.1900)
        val venice = City("venice", "ヴェネツィア", "Venice", "イタリア", 45.4408, 12.3155)
        val florence = City("florence", "フィレンツェ", "Florence", "イタリア", 43.7696, 11.2558)
        val naples = City("naples", "ナポリ", "Naples", "イタリア", 40.8518, 14.2681)
        val london = City("london", "ロンドン", "London", "イギリス", 51.5074, -0.1278)
        val paris = City("paris", "パリ", "Paris", "フランス", 48.8566, 2.3522)
        val tokyo = City("tokyo", "東京都", "Tokyo", "日本", 35.6895, 139.6917)

        assertEquals("Roma", rome.localizedName(AppLanguage.ITALIAN))
        assertEquals("Milano", milan.localizedName(AppLanguage.ITALIAN))
        assertEquals("Venezia", venice.localizedName(AppLanguage.ITALIAN))
        assertEquals("Firenze", florence.localizedName(AppLanguage.ITALIAN))
        assertEquals("Napoli", naples.localizedName(AppLanguage.ITALIAN))
        assertEquals("Londra", london.localizedName(AppLanguage.ITALIAN))
        assertEquals("Parigi", paris.localizedName(AppLanguage.ITALIAN))
        assertEquals("Tokyo", tokyo.localizedName(AppLanguage.ITALIAN))

        val romaResults = CitySearchEngine.searchLocalMaster("Roma", AppLanguage.ITALIAN)
        assertTrue("Master search should find Rome for 'Roma'", romaResults.isNotEmpty())
        assertEquals("Roma", romaResults.first().localizedName(AppLanguage.ITALIAN))
        assertFalse(
            isLocationOrCountryInJapan(
                romaResults.first().country,
                romaResults.first().latitude,
                romaResults.first().longitude
            )
        )
    }

    @Test
    fun moonDrynessNowcastAlertsThemesDashboardAndWidgets_localizeToItalian() {
        // Italy standard wind unit is km/h
        assertEquals("km/h", WindSpeedUnit.FOLLOW_LANGUAGE.getDisplayUnit(AppLanguage.ITALIAN))

        // Update intervals & haptics
        WeatherUpdateInterval.entries.forEach { interval ->
            assertLocalizedItalian(
                context = "WeatherUpdateInterval $interval",
                itText = interval.getLabel(AppLanguage.ITALIAN),
                en = interval.getLabel(AppLanguage.ENGLISH),
                ja = interval.getLabel(AppLanguage.JAPANESE)
            )
        }
        HapticIntensity.entries.forEach { haptic ->
            val itLabel = haptic.getLabel(AppLanguage.ITALIAN)
            assertTrue("HapticIntensity $haptic should not be blank", itLabel.isNotBlank())
            assertNotEquals(haptic.getLabel(AppLanguage.JAPANESE), itLabel)
        }
        assertNotEquals(
            HapticIntensity.OFF.getLabel(AppLanguage.ENGLISH),
            HapticIntensity.OFF.getLabel(AppLanguage.ITALIAN)
        )
        assertNotEquals(
            HapticIntensity.GENTLE.getLabel(AppLanguage.ENGLISH),
            HapticIntensity.GENTLE.getLabel(AppLanguage.ITALIAN)
        )
        assertNotEquals(
            HapticIntensity.EXPRESSIVE.getLabel(AppLanguage.ENGLISH),
            HapticIntensity.EXPRESSIVE.getLabel(AppLanguage.ITALIAN)
        )

        // ThemeMode, ThemePreset, AccentColorMode
        ThemeMode.entries.forEach { mode ->
            assertLocalizedItalian(
                context = "ThemeMode $mode displayName",
                itText = mode.displayName(AppLanguage.ITALIAN),
                en = mode.displayName(AppLanguage.ENGLISH),
                ja = mode.displayName(AppLanguage.JAPANESE)
            )
            assertLocalizedItalian(
                context = "ThemeMode $mode description",
                itText = mode.description(AppLanguage.ITALIAN),
                en = mode.description(AppLanguage.ENGLISH),
                ja = mode.description(AppLanguage.JAPANESE)
            )
        }
        ThemePreset.entries.forEach { preset ->
            assertLocalizedItalian(
                context = "ThemePreset $preset displayName",
                itText = preset.displayName(AppLanguage.ITALIAN),
                en = preset.displayName(AppLanguage.ENGLISH),
                ja = preset.displayName(AppLanguage.JAPANESE)
            )
            assertLocalizedItalian(
                context = "ThemePreset $preset description",
                itText = preset.description(AppLanguage.ITALIAN),
                en = preset.description(AppLanguage.ENGLISH),
                ja = preset.description(AppLanguage.JAPANESE)
            )
        }
        AccentColorMode.entries.forEach { mode ->
            assertLocalizedItalian(
                context = "AccentColorMode $mode title",
                itText = mode.title(AppLanguage.ITALIAN),
                en = mode.title(AppLanguage.ENGLISH),
                ja = mode.title(AppLanguage.JAPANESE)
            )
            assertLocalizedItalian(
                context = "AccentColorMode $mode subtitle",
                itText = mode.subtitle(AppLanguage.ITALIAN),
                en = mode.subtitle(AppLanguage.ENGLISH),
                ja = mode.subtitle(AppLanguage.JAPANESE)
            )
        }

        // DashboardTileType
        DashboardTileType.entries.forEach { tile ->
            val itTitle = tile.getLocalizedTitle(ItalianStrings, AppLanguage.ITALIAN)
            assertTrue("DashboardTileType $tile should not be blank", itTitle.isNotBlank())
            assertNotEquals(tile.getLocalizedTitle(JapaneseStrings, AppLanguage.JAPANESE), itTitle)
        }
        assertLocalizedItalian(
            context = "DashboardTileType.WEEKLY_FORECAST",
            itText = DashboardTileType.WEEKLY_FORECAST.getLocalizedTitle(ItalianStrings, AppLanguage.ITALIAN),
            en = DashboardTileType.WEEKLY_FORECAST.getLocalizedTitle(EnglishStrings, AppLanguage.ENGLISH),
            ja = DashboardTileType.WEEKLY_FORECAST.getLocalizedTitle(JapaneseStrings, AppLanguage.JAPANESE)
        )
        assertLocalizedItalian(
            context = "DashboardTileType.RADAR",
            itText = DashboardTileType.RADAR.getLocalizedTitle(ItalianStrings, AppLanguage.ITALIAN),
            en = DashboardTileType.RADAR.getLocalizedTitle(EnglishStrings, AppLanguage.ENGLISH),
            ja = DashboardTileType.RADAR.getLocalizedTitle(JapaneseStrings, AppLanguage.JAPANESE)
        )

        // MoonPhaseCalculator
        val moon = MoonPhaseCalculator.calculate(AppLanguage.ITALIAN)
        val enMoon = MoonPhaseCalculator.calculate(AppLanguage.ENGLISH)
        val jaMoon = MoonPhaseCalculator.calculate(AppLanguage.JAPANESE)
        assertLocalizedItalian("MoonPhaseCalculator.calculate", moon.phaseName, enMoon.phaseName, jaMoon.phaseName)
        MoonPhaseStage.entries.forEach { stage ->
            assertLocalizedItalian(
                context = "MoonPhaseStage $stage",
                itText = MoonPhaseCalculator.getLocalizedPhaseName(stage, AppLanguage.ITALIAN),
                en = MoonPhaseCalculator.getLocalizedPhaseName(stage, AppLanguage.ENGLISH),
                ja = MoonPhaseCalculator.getLocalizedPhaseName(stage, AppLanguage.JAPANESE)
            )
        }

        // DrynessIndexCalculator & DrynessRank
        val drynessResult = DrynessIndexCalculator.calculate(tempC = 5.0, relativeHumidity = 25.0, windSpeedMs = 4.0)
        assertTrue(drynessResult.rank.label(AppLanguage.ITALIAN).isNotBlank())
        DrynessRank.entries.forEach { rank ->
            assertLocalizedItalian(
                context = "DrynessRank $rank label",
                itText = rank.label(AppLanguage.ITALIAN),
                en = rank.label(AppLanguage.ENGLISH),
                ja = rank.label(AppLanguage.JAPANESE)
            )
            assertLocalizedItalian(
                context = "DrynessRank $rank guidance",
                itText = rank.guidance(AppLanguage.ITALIAN),
                en = rank.guidance(AppLanguage.ENGLISH),
                ja = rank.guidance(AppLanguage.JAPANESE)
            )
        }

        // PrecipitationNowcastTranslator & PrecipitationAnalyzer
        val sampleJaHeadlines = listOf(
            "今夜は雨が降るでしょう",
            "まもなく雨が降り始めます",
            "雨雲が接近しています",
            "今日いっぱいは雨の心配はありません"
        )
        for (jaHeadline in sampleJaHeadlines) {
            val itHeadline = PrecipitationNowcastTranslator.translateHeadline(jaHeadline, AppLanguage.ITALIAN)
            assertNotNull("Expected Italian translation for '$jaHeadline'", itHeadline)
            assertLocalizedItalian(
                context = "Nowcast headline '$jaHeadline'",
                itText = itHeadline!!,
                en = PrecipitationNowcastTranslator.translateHeadline(jaHeadline, AppLanguage.ENGLISH).orEmpty(),
                ja = jaHeadline
            )
        }
        val mockNowcast = PrecipitationAnalyzer.createMock(RainStatus.RAIN_APPROACHING)
        val itMockHeadline = mockNowcast.localizedHeadlines[AppLanguage.ITALIAN.code].orEmpty()
        assertLocalizedItalian(
            context = "PrecipitationAnalyzer mock headline",
            itText = itMockHeadline,
            en = mockNowcast.localizedHeadlines[AppLanguage.ENGLISH.code].orEmpty(),
            ja = mockNowcast.localizedHeadlines[AppLanguage.JAPANESE.code].orEmpty()
        )

        // KikikuruModels (AlertLevel & DisasterType)
        AlertLevel.entries.forEach { level ->
            assertLocalizedItalian(
                context = "AlertLevel $level",
                itText = level.getTitle(AppLanguage.ITALIAN),
                en = level.getTitle(AppLanguage.ENGLISH),
                ja = level.getTitle(AppLanguage.JAPANESE)
            )
        }
        DisasterType.entries.forEach { type ->
            assertLocalizedItalian(
                context = "DisasterType $type label",
                itText = type.getLabel(AppLanguage.ITALIAN),
                en = type.getLabel(AppLanguage.ENGLISH),
                ja = type.getLabel(AppLanguage.JAPANESE)
            )
            assertLocalizedItalian(
                context = "DisasterType $type shortLabel",
                itText = type.getShortLabel(AppLanguage.ITALIAN),
                en = type.getShortLabel(AppLanguage.ENGLISH),
                ja = type.getShortLabel(AppLanguage.JAPANESE)
            )
        }

        // JmaWarningMaster
        val heavyRain = JmaWarningMaster.getLocalizedWarningName("大雨警報", AppLanguage.ITALIAN)
        assertLocalizedItalian(
            context = "JMA warning 大雨警報",
            itText = heavyRain,
            en = JmaWarningMaster.getLocalizedWarningName("大雨警報", AppLanguage.ENGLISH),
            ja = "大雨警報"
        )
        assertLocalizedItalian(
            context = "JMA phenomenon 大雨警報",
            itText = JmaWarningMaster.getLocalizedPhenomenon("大雨警報", WarningCategory.WARNING, AppLanguage.ITALIAN, ""),
            en = JmaWarningMaster.getLocalizedPhenomenon("大雨警報", WarningCategory.WARNING, AppLanguage.ENGLISH, ""),
            ja = ""
        )
        assertLocalizedItalian(
            context = "JMA actionGuide 大雨警報",
            itText = JmaWarningMaster.getLocalizedActionGuide("大雨警報", WarningCategory.WARNING, AppLanguage.ITALIAN, ""),
            en = JmaWarningMaster.getLocalizedActionGuide("大雨警報", WarningCategory.WARNING, AppLanguage.ENGLISH, ""),
            ja = ""
        )
        assertTrue(
            JmaWarningMaster.getLocalizedCautionPoints("大雨警報", WarningCategory.WARNING, AppLanguage.ITALIAN, emptyList()).isNotEmpty()
        )

        // GlobalAlertItem translations
        assertLocalizedItalian(
            context = "NWS Tornado Warning",
            itText = GlobalAlertItem.translateNwsEvent("Tornado Warning", AppLanguage.ITALIAN),
            en = GlobalAlertItem.translateNwsEvent("Tornado Warning", AppLanguage.ENGLISH),
            ja = GlobalAlertItem.translateNwsEvent("Tornado Warning", AppLanguage.JAPANESE)
        )
        assertLocalizedItalian(
            context = "GDACS TC",
            itText = GlobalAlertItem.translateGdacsEvent("Test", "TC", AppLanguage.ITALIAN),
            en = GlobalAlertItem.translateGdacsEvent("Test", "TC", AppLanguage.ENGLISH),
            ja = GlobalAlertItem.translateGdacsEvent("Test", "TC", AppLanguage.JAPANESE)
        )
        assertLocalizedItalian(
            context = "WMO Heavy Rain",
            itText = GlobalAlertItem.translateWmoEvent("Heavy Rain", AppLanguage.ITALIAN),
            en = GlobalAlertItem.translateWmoEvent("Heavy Rain", AppLanguage.ENGLISH),
            ja = GlobalAlertItem.translateWmoEvent("Heavy Rain", AppLanguage.JAPANESE)
        )
        assertLocalizedItalian(
            context = "MeteoAlarm Wind",
            itText = GlobalAlertItem.translateMeteoAlarmEvent("Wind", AppLanguage.ITALIAN),
            en = GlobalAlertItem.translateMeteoAlarmEvent("Wind", AppLanguage.ENGLISH),
            ja = GlobalAlertItem.translateMeteoAlarmEvent("Wind", AppLanguage.JAPANESE)
        )

        // Widgets
        WidgetStyle.entries.forEach { style ->
            assertTrue(style.getDisplayName(AppLanguage.ITALIAN).isNotBlank())
            assertLocalizedItalian(
                context = "WidgetStyle $style description",
                itText = style.getDescription(AppLanguage.ITALIAN),
                en = style.getDescription(AppLanguage.ENGLISH),
                ja = style.getDescription(AppLanguage.JAPANESE)
            )
        }
        assertLocalizedItalian(
            context = "MaterialWidgetShape.PILL",
            itText = MaterialWidgetShape.PILL.getDisplayName(AppLanguage.ITALIAN),
            en = MaterialWidgetShape.PILL.getDisplayName(AppLanguage.ENGLISH),
            ja = MaterialWidgetShape.PILL.getDisplayName(AppLanguage.JAPANESE)
        )
        val rome = City("rome", "ローマ", "Rome", "Italia", 41.9028, 12.4964)
        val placeholder = WidgetUiModelBuilder.build(
            config = WidgetConfig(appWidgetId = 1111),
            weather = null,
            language = AppLanguage.ITALIAN,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.FOLLOW_LANGUAGE,
            fallbackCity = rome,
            isRefreshing = false
        )
        val enPlaceholder = WidgetUiModelBuilder.build(
            config = WidgetConfig(appWidgetId = 1111),
            weather = null,
            language = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.CELSIUS,
            windSpeedUnit = WindSpeedUnit.FOLLOW_LANGUAGE,
            fallbackCity = rome,
            isRefreshing = false
        )
        assertEquals("Roma", placeholder.cityName)
        assertTrue(placeholder.conditionLabel.isNotBlank())
        assertNotEquals(enPlaceholder.conditionLabel, placeholder.conditionLabel)

        // BugReportCategory & FeatureRequestCategory
        BugReportCategory.entries.forEach { cat ->
            val label = cat.label(AppLanguage.ITALIAN)
            assertTrue("BugReportCategory.$cat in IT should not be blank", label.isNotBlank())
            assertNotEquals(cat.label(AppLanguage.JAPANESE), label)
        }
        assertNotEquals(
            BugReportCategory.OTHER.label(AppLanguage.ENGLISH),
            BugReportCategory.OTHER.label(AppLanguage.ITALIAN)
        )
        FeatureRequestCategory.entries.forEach { cat ->
            val label = cat.label(AppLanguage.ITALIAN)
            assertTrue("FeatureRequestCategory.$cat in IT should not be blank", label.isNotBlank())
            assertNotEquals(cat.label(AppLanguage.JAPANESE), label)
        }
        assertNotEquals(
            FeatureRequestCategory.RADAR.label(AppLanguage.ENGLISH),
            FeatureRequestCategory.RADAR.label(AppLanguage.ITALIAN)
        )
    }
}
