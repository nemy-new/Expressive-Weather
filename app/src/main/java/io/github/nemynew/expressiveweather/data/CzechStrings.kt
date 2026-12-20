package io.github.nemynew.expressiveweather.data

val CzechStrings = AppStrings(
    appName = "Expressive Weather",
    selectLocation = "Vybrat místo",
    currentLocation = "Aktuální poloha",
    currentLocationWithCity = { city -> "Aktuální poloha ($city)" },
    savedLocations = "Uložená místa",
    addLocation = "Přidat místo",
    currentlyViewing = "Právě zobrazeno",
    noSavedLocations = "Žádná uložená místa",
    recentSearches = "Nedávná hledání",
    searchCityPlaceholder = "Hledat města…",
    searchingCities = "Hledání měst…",
    noCitiesFound = "Žádná města nenalezena",
    close = "Zavřít",
    cancel = "Zrušit",
    removeSaved = "Odebrat",
    selected = "Vybráno",

    feelsLike = { temp -> "Pocitově $temp°" },
    high = { temp -> "Max: $temp°" },
    low = { temp -> "Min: $temp°" },
    updated = { time -> "Aktualizováno: $time" },
    justNow = "Právě teď",
    minutesAgo = { mins -> "před ${mins} min" },
    hoursAgo = { hours -> "před ${hours} h" },
    daysAgo = { days -> "před ${days} d" },
    cachedDataBadge = { relative -> "Uloženo: $relative" },
    weatherDataSource = "Data o počasí od Open-Meteo",
    lastUpdatedRelative = { time, relative -> "Aktualizováno: $time ($relative)" },
    cachedDataRelative = { time, relative -> "Uloženo: $time ($relative)" },
    pullToRefreshHint = "Klepnutím obnovíte",
    hourlyForecast = "Hodinová předpověď",
    tapForDetails = "Klepněte pro podrobnosti",
    now = "Nyní",
    sevenDayForecast = "Předpověď na 7 dní",
    today = "Dnes",
    tomorrow = "Zítra",

    wind = "Vítr",
    uvIndex = "UV index",
    airQuality = "Kvalita ovzduší",
    humidity = "Vlhkost",
    sun = "Slunce",
    moonPhase = "Fáze Měsíce",
    pressure = "Tlak",
    visibility = "Viditelnost",
    precipitation = "Srážky",
    dailyPrecipitationSum = "Denní úhrn srážek",
    todayTotalPrecip = "Úhrn za 24 h",
    feelsLikeCard = "Pocitová teplota",

    windGusts = { gusts -> String.format(java.util.Locale.US, "Nárazy: %.1f km/h", gusts) },
    uvDailyMax = { max -> "Denní maximum UV $max" },
    uvAdvice = "Doporučeno opalovací krém",
    uvLevelLow = "Nízké",
    uvLevelModerate = "Střední",
    uvLevelHigh = "Vysoké",
    uvLevelVeryHigh = "Velmi vysoké",
    uvLevelExtreme = "Extrémní",

    aqiLevelGood = "Dobrá",
    aqiLevelModerate = "Střední",
    aqiLevelSensitive = "Citlivá",
    aqiLevelUnhealthy = "Nezdravá",
    aqiLevelHazardous = "Nebezpečná",

    humidityDry = "Suchý",
    humidityComfortable = "Příjemný",
    humidityHumid = "Vlhký",
    dewPoint = { dp -> "Rosný bod $dp °C" },

    sunrise = "Východ slunce",
    sunset = "Západ slunce",
    daylightDuration = { duration -> "Délka dne $duration" },

    pressureLow = "Nízký",
    pressureNormal = "Normální",
    pressureHigh = "Vysoký",

    visibilityClear = "Jasno",
    visibilityGood = "Dobrá",
    visibilityMisty = "Mlhavá",
    visibilityFoggy = "Hustá mlha",
    visibilityExcellent = "Výborný výhled",
    visibilityModerate = "Dobrá viditelnost",
    visibilityPoor = "Špatná viditelnost",

    maxPrecipChance = { prob -> "Max. pravděpodobnost $prob %" },
    noPrecipitation = "Bez srážek",
    rainPrecip = "Déšť",
    snowPrecip = "Sníh",

    tempDiff = { diff -> if (diff >= 0) "+$diff° oproti teplotě" else "$diff° oproti teplotě" },
    tempSame = "Stejné jako teplota",
    feelsHot = "Horko",
    feelsWarm = "Teplo",
    feelsComfortable = "Příjemně",
    feelsCool = "Chladno",
    feelsCold = "Zima",
    feelsChilly = "Pocit chladu",

    windDetailsTitle = "Podrobnosti o větru",
    windSpeedAndDirection = "Rychlost a směr",
    windDirectionLabel = "Směr",
    windSpeedLabel = "Průměrný vítr",
    windGustsLabel = "Nejvyšší nárazy",
    windGustsMultiplier = { mult -> "%.1f× průměrné rychlosti".format(mult) },
    hourlyWindTitle = "Předpověď větru na 24 hodin",
    dailyWindTitle = "Předpověď větru na 7 dní",
    beaufortScaleTitle = "Beaufortova stupnice",
    beaufortScaleLevel = { lvl -> "Stupeň $lvl" },
    lifeInsightsTitle = "Životní a aktivitní rady",
    laundryTitle = "Praní",
    umbrellaTitle = "Deštník",
    cyclingTitle = "Cyklistika",
    outdoorTitle = "Venku a okna",
    peakWindNotice = { time, spd -> "Nejvyšší nárazy %.1f km/h kolem $time".format(spd) },
    dominantWind = "Převládající vítr",
    maxWind = "Max. vítr",
    maxGusts = "Max. nárazy",

    todayWeatherTitle = "Dnešní podrobnosti počasí",
    todayOverview = "Dnešní podmínky a výhled",
    interactive24hChartTitle = "Časová osa",
    interactive24hChartSubtitle = "Posouváním grafu zobrazíte podrobnosti",
    touchScrubberGuide = "Klepněte nebo táhněte po časové ose pro hodinové hodnoty",
    precipitationAndProbability = "Srážky a pravděpodobnost",
    daypartsTitle = "Části dne",
    morningTitle = "Ráno (6:00–12:00)",
    afternoonTitle = "Odpoledne (12:00–18:00)",
    eveningTitle = "Večer (18:00–24:00)",
    overnightTitle = "Noc (0:00–6:00)",
    lifestyleAdvisorTitle = "Životní indexy",
    clothingTitle = "Index oblečení",
    clothingTip = { temp ->
        when {
            temp >= 26 -> "Doporučeno krátké rukávy. Noste lehké, prodyšné oblečení"
            temp >= 20 -> "Ideální je košile s dlouhým rukávem nebo lehký top. Mějte po ruce vrstvu"
            temp >= 15 -> "Doporučeno svetr, kardigan nebo lehká bunda"
            temp >= 10 -> "Pro pohodlí je potřeba bunda nebo trenčkot"
            else -> "Důrazně doporučeno teplý kabát, šála a vrstvy"
        }
    },
    umbrellaAdviceTitle = "Index deštníku",
    umbrellaTip = { prob, mm ->
        when {
            prob >= 60 || mm >= 2.0 -> "Dnes je nezbytný pevný deštník nebo pláštěnka"
            prob >= 30 || mm > 0.0 -> "Mějte v tašce skládací deštník"
            else -> "Dnes deštník nepotřebujete. Cestujte nalehko"
        }
    },
    laundryAdviceTitle = "Index praní",
    laundryTip = { humidity, rainProb ->
        when {
            rainProb >= 40 -> "Kvůli riziku deště doporučujeme sušit uvnitř"
            humidity <= 50 -> "Rychlé schnutí! Ideální počasí na praní i těžšího prádla"
            humidity <= 70 -> "Venkovní sušení je možné. Pozor na odpolední mraky"
            else -> "Vysoká vlhkost. Doporučujeme sušit uvnitř nebo v sušičce"
        }
    },
    uvAdviceTitle = "UV index",
    uvTip = { uv ->
        when {
            uv >= 8 -> "Velmi vysoké UV! Opalovací krém, sluneční brýle a klobouk jsou nutností"
            uv >= 6 -> "Vysoké UV. V poledne hledejte stín a používejte opalovací krém"
            uv >= 3 -> "Střední sluneční záření. Při delším pobytu venku se chraňte"
            else -> "Nízké UV. Zvláštní opatření nejsou nutná"
        }
    },
    ventilationAdviceTitle = "Komfort a větrání",
    ventilationTip = { humidity, aqi ->
        when {
            aqi > 100 -> "Výstraha kvality ovzduší. Větrejte jen krátce"
            humidity in 40..60 -> "Svěží vzduch! Ideální čas na vyvětrání místností"
            humidity > 70 -> "Venkovní vzduch je dusný. Po vyvětrání doporučujeme odvlhčovač nebo klimatizaci"
            else -> "Vzduch je poněkud suchý. Zvažte zvlhčovač"
        }
    },
    detailedMetricsTitle = "Podrobnosti",
    dewPointLabel = "Rosný bod",
    sunScheduleTitle = "Sluneční harmonogram",
    sunRemaining = { remain -> "$remain do západu slunce" },
    daylightLabel = "Délka dne",

    settingsTitle = "Nastavení",
    settingsSubtitle = "Předvolby a konfigurace systému",
    tempUnitTitle = "Jednotka teploty",
    tempUnitSubtitle = { symbol, isC -> "Aktuálně: $symbol (${if (isC) "Celsius" else "Fahrenheit"})" },
    windSpeedUnitTitle = "Jednotka rychlosti větru",
    windSpeedUnitSubtitle = { unit -> "Aktuálně: $unit" },
    windSpeedMatchLanguage = "Podle jazyka",
    refreshTitle = "Obnovit data o počasí",
    refreshSubtitle = { isRef -> if (isRef) "Načítání nejnovějších dat…" else "Synchronizovat aktuální pozorování a předpověď" },
    resetLocationTitle = "Zpět na aktuální polohu",
    resetLocationSubtitle = "Použít polohu GPS nebo výchozí město",
    languageTitle = "Jazyk",
    languageSubtitle = "Změnit jazyk rozhraní",
    changeLanguageTitle = "Změnit jazyk",
    currentLanguageSection = "Aktuální jazyk",
    availableLanguagesSection = "Dostupné jazyky",
    weatherThemeTitle = "Téma podle počasí",
    weatherThemeSubtitle = { enabled -> if (enabled) "Téma aplikace se přizpůsobuje aktuálnímu počasí" else "Používá se výchozí barevné téma systému" },
    themePresetTitle = "Barva a předvolba tématu",
    themePresetSubtitle = { name, isAdaptive -> if (isAdaptive) "Přizpůsobeno počasí ($name)" else "Pevně nastaveno na $name" },
    themePresetDialogTitle = "Vybrat barvu tématu",
    themePresetDialogSubtitle = "Zvolte pevnou předvolbu, nebo zapněte barvy podle počasí",
    appearanceTitle = "Vzhled",
    appearanceSubtitle = "Nastavení barev tématu",
    generalSettingsTitle = "Obecná nastavení",
    generalSettingsSubtitle = "Jazyk a jednotky (teplota a vítr)",
    dataSourcesTitle = "Zdroje dat",
    dataSourcesSubtitle = "Poskytovatelé předpovědi a budoucí přepínání zdrojů",
    dataSourcesSectionTitle = "Poskytovatel dat o počasí",
    dataAndSyncTitle = "Data a synchronizace",
    aboutTitle = "O aplikaci",
    syncNowTitle = "Synchronizovat data o počasí",
    syncNowSubtitle = "Načíst nejnovější pozorování a předpověď",
    clearCacheConfirmMessage = "Uložená data o počasí budou smazána. Nová data se načtou při příštím obnovení.",
    dataSourcesOpenMeteoDesc = "Japonská meteorologická agentura (JMA) a Open-Meteo\nTuzemské počasí se načítá přímo z oficiálních dat JMA (stanice AMeDAS po celé zemi, oficiální regionální předpovědi a přehledy). Pro zahraniční místa se používá globální API Open-Meteo.",
    dataSourcesFutureNotice = "Tuzemská data o počasí se automaticky načítají z oficiálních koncových bodů JMA, globální místa plynule pokrývá Open-Meteo.",
    sourceActiveBadge = "Aktivní",
    sourceComingSoonBadge = "Již brzy",
    sourceJmaTitle = "Japonská meteorologická agentura (JMA)",
    sourceJmaDesc = "Japonský regionální radar s vysokým rozlišením a mezoměřítkový numerický model předpovědi (MSM).",
    sourceEcmwfTitle = "Integrovaný předpovědní systém ECMWF",
    sourceEcmwfDesc = "Špičkový světový globální numerický model střednědobé předpovědi.",
    sourceNoaaTitle = "NOAA GFS (Global Forecast System)",
    sourceNoaaDesc = "Globální provozní model počasí americké Národní meteorologické služby.",
    appVersionTitle = "Verze",
    appVersionValue = "1.0 (Expressive Edition)",
    debugSettingsTitle = "Nastavení ladění",
    debugSettingsSubtitle = "Náhled animace atmosféry a nástroje pro mezipaměť",
    debugSimulationTitle = "Simulace atmosféry",
    debugSimulationSubtitle = "Testujte animace pozadí, mraky, déšť, bouřky, sníh a mlhu",
    backgroundPreviewTitle = "Simulace atmosféry",
    backgroundPreviewSubtitle = "Testujte animace pozadí, mraky, déšť, bouřky, sníh a mlhu",
    debugResetPreview = "Obnovit skutečné počasí",
    clearCacheTitle = "Vymazat mezipaměť aplikace",
    clearCacheSubtitle = "Vymazat uložená data o počasí a místní databázi Room",
    clearCacheSuccess = "Mezipaměť byla úspěšně vymazána",
    forceRefreshTitle = "Vynutit novou synchronizaci",
    forceRefreshSubtitle = "Načíst nejnovější data přímo ze vzdáleného serveru",
    systemDiagnosticsTitle = "Diagnostika systému",
    tabAll = "Vše",
    tabAppearance = "Vzhled",
    tabGeneral = "Obecné",
    tabSources = "Zdroje",
    tabDebug = "Ladění",

    loadingWeather = "Načítání dat o počasí…",
    loadingLocation = "Zjišťování polohy…",
    errorOccurred = "Došlo k chybě",
    retry = "Zkusit znovu"
)
