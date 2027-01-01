package io.github.nemynew.expressiveweather.data

import android.content.Context
import android.util.Log
import io.github.nemynew.expressiveweather.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * 市区町村単位の警戒レベル・キキクル情報・警報注意報の判定・管理リポジトリ
 */
object JmaAlertRepository {
    private const val TAG = "JmaAlertRepository"
    private const val BASE_URL = "https://www.jma.go.jp/bosai/warning/data/warning"
    private const val USER_AGENT = "ExpressiveWeather/1.0 (Android; +https://github.com/nemy-new/Expressive-Weather)"

    // 直近の取得結果キャッシュ（短期間の重複通信を抑制: 有効期間2分）
    private val alertCache = ConcurrentHashMap<String, Pair<Long, MunicipalityAlertInfo>>()

    // JMA 警報コードマッピング辞書
    val WARNING_CODE_MAP = mapOf(
        // 特別警報
        "32" to Triple("暴風雪特別警報", true, true),
        "33" to Triple("大雨特別警報", true, true),
        "35" to Triple("暴風特別警報", true, true),
        "36" to Triple("大雪特別警報", true, true),
        "37" to Triple("波浪特別警報", true, true),
        "38" to Triple("高潮特別警報", true, true),
        // 警報
        "02" to Triple("暴風雪警報", true, false),
        "03" to Triple("大雨警報", true, false),
        "04" to Triple("洪水警報", true, false),
        "05" to Triple("暴風警報", true, false),
        "06" to Triple("大雪警報", true, false),
        "07" to Triple("波浪警報", true, false),
        "08" to Triple("高潮警報", true, false),
        // 注意報
        "10" to Triple("大雨注意報", false, false),
        "12" to Triple("大雪注意報", false, false),
        "13" to Triple("風雪注意報", false, false),
        "14" to Triple("雷注意報", false, false),
        "15" to Triple("強風注意報", false, false),
        "16" to Triple("波浪注意報", false, false),
        "17" to Triple("融雪注意報", false, false),
        "18" to Triple("洪水注意報", false, false),
        "19" to Triple("高潮注意報", false, false),
        "20" to Triple("濃霧注意報", false, false),
        "21" to Triple("乾燥注意報", false, false),
        "22" to Triple("なだれ注意報", false, false),
        "23" to Triple("低温注意報", false, false),
        "24" to Triple("霜注意報", false, false),
        "25" to Triple("着氷注意報", false, false),
        "26" to Triple("着雪注意報", false, false)
    )

    /**
     * 市区町村の警報・キキクル警戒レベル情報を取得・判定
     * 緯度・経度が指定された場合は JMA キキクル危険度分布タイル（土砂・浸水・洪水）も併せてサンプリングし、
     * 高解像度メッシュ危険度で警戒レベルを補完・引き上げ判定する。
     */
    suspend fun fetchAlertForMunicipality(
        municipality: JmaMunicipality,
        forceFresh: Boolean = false,
        latitude: Double? = null,
        longitude: Double? = null
    ): MunicipalityAlertInfo = withContext(Dispatchers.IO) {
        val cacheKey = if (latitude != null && longitude != null) {
            "${municipality.code}_${(latitude * 100).toInt()}_${(longitude * 100).toInt()}"
        } else {
            municipality.code
        }
        val now = System.currentTimeMillis()
        if (!forceFresh) {
            val cached = alertCache[cacheKey]
            if (cached != null && (now - cached.first) < 120_000L) {
                return@withContext cached.second
            }
        }

        try {
            val warningDeferred = async { fetchOfficeWarningJson(municipality.officeCode) }
            val tileRiskDeferred = async {
                if (latitude != null && longitude != null) {
                    JmaPointTileSampler.sampleKikikuruRisk(latitude, longitude)
                } else {
                    null
                }
            }
            val warningJson = warningDeferred.await()
            val tileRisk = tileRiskDeferred.await()
            val baseAlert = evaluateAlert(warningJson, municipality)
            val alertInfo = mergeWithKikikuruTileRisk(baseAlert, tileRisk)
            alertCache[cacheKey] = Pair(now, alertInfo)
            alertInfo
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to fetch alerts for ${municipality.name} (${municipality.code}): ${e.message}")
            } else {
                Log.w(TAG, "Failed to fetch alerts: ${e.javaClass.simpleName}")
            }
            MunicipalityAlertInfo(
                municipalityCode = municipality.code,
                municipalityName = municipality.name,
                prefectureCode = municipality.officeCode,
                prefectureName = municipality.prefName,
                alertLevel = AlertLevel.LEVEL_0
            )
        }
    }

    /**
     * 複数登録地点（保存地点）の中で最も高い警戒レベルの情報を特定
     */
    suspend fun evaluateAlertsForSavedCities(
        context: Context,
        cities: List<City>
    ): MunicipalityAlertInfo? = withContext(Dispatchers.IO) {
        if (cities.isEmpty()) return@withContext null
        JmaMunicipalityResolver.init(context)

        coroutineScope {
            val alerts = cities.map { city ->
                async {
                    val muni = JmaMunicipalityResolver.resolveFromLocation(
                        latitude = city.latitude,
                        longitude = city.longitude,
                        cityName = city.name,
                        adminArea = city.country,
                        englishName = city.nameEn
                    )
                    fetchAlertForMunicipality(muni)
                }
            }.awaitAll()

            // 警戒レベル降順（レベル5 > 4 > 3 > 2）で最も危険な自治体を返却
            alerts.filter { it.alertLevel.level >= 2 }
                .maxByOrNull { it.alertLevel.level }
        }
    }

    /**
     * 気象庁オフィス Warning JSON から自治体コード配下の警報・危険度フラグ・警戒レベルを精密判定
     */
    fun evaluateAlert(
        warningJson: JSONObject?,
        municipality: JmaMunicipality
    ): MunicipalityAlertInfo {
        return evaluateAlertFromRawJson(warningJson?.toString(), municipality)
    }

    /**
     * 気象庁オフィス Warning JSON 文字列から自治体コード配下の警報・危険度フラグ・警戒レベルを精密判定
     * （kotlinx.serialization.json を用いるため Android/JVM 単体テストの双方で同一挙動を保証）
     */
    fun evaluateAlertFromRawJson(
        rawWarningJson: String?,
        municipality: JmaMunicipality
    ): MunicipalityAlertInfo {
        val root = rawWarningJson?.takeIf { it.isNotBlank() }?.let {
            try {
                Json.parseToJsonElement(it) as? JsonObject
            } catch (_: Exception) {
                null
            }
        } ?: return MunicipalityAlertInfo(
            municipalityCode = municipality.code,
            municipalityName = municipality.name,
            prefectureCode = municipality.officeCode,
            prefectureName = municipality.prefName,
            alertLevel = AlertLevel.LEVEL_0
        )

        val reportDatetime = root.optStr("reportDatetime")
        val publishingOffice = root.optStr("publishingOffice")
        val rawHeadlineText = root.optStr("headlineText")
        val scopedHeadlineText = scopeHeadlineForMunicipality(rawHeadlineText, municipality)

        val activeWarnings = mutableListOf<MunicipalityWarningItem>()
        val clearedWarnings = mutableListOf<MunicipalityWarningItem>()
        val activeAttentions = mutableSetOf<String>()
        var foundMunicipality = false

        // 気象庁 warning/{officeCode}.json の構造:
        // - areaTypes[0]: 一次細分区域 (class10: 6桁コード, 例: 130010 東京地方, 016010 石狩地方)
        // - areaTypes[1]: 市町村等 (class20: 7桁コード, 例: 1310100 千代田区, 1410000 横浜市)
        // ※ areaTypes[1] が存在する場合は必ず市町村等のみを照合対象とし、
        //   areaTypes[0]（一次細分区域）の広域警報や北海道での5桁前方一致衝突を完全に防止する。
        val areaTypes = root.optArr("areaTypes")
        if (areaTypes != null && areaTypes.isNotEmpty()) {
            val municipalityAreaType = (if (areaTypes.size >= 2) areaTypes[1] else areaTypes[0]) as? JsonObject
            val muniAreas = municipalityAreaType?.optArr("areas")
            if (muniAreas != null) {
                // 1. 完全一致する7桁市町村等コード (class20) を最優先探索
                for (elem in muniAreas) {
                    val area = elem as? JsonObject ?: continue
                    if (area.optStr("code") == municipality.code) {
                        foundMunicipality = true
                        extractWarningsInto(area, activeWarnings, clearedWarnings, activeAttentions)
                    }
                }
                // 2. 完全一致がない場合のみ、気象庁公式の統合市コード (先頭5桁 + "00") に限定して探索
                //    例: 神奈川県 1410011(横浜市北部)/1410012(横浜市南部) -> warning.json 側の 1410000(横浜市)
                //    ※ 静岡市南部(2210001) と 静岡市北部(2210002) のような分割区域同士を誤って合算しないこと
                if (!foundMunicipality && municipality.code.length == 7) {
                    val collapsedCityCode = "${municipality.code.take(5)}00"
                    for (elem in muniAreas) {
                        val area = elem as? JsonObject ?: continue
                        val areaCode = area.optStr("code").orEmpty()
                        if (areaCode == collapsedCityCode ||
                            (municipality.jisCode.isNotBlank() && areaCode == municipality.jisCode)
                        ) {
                            foundMunicipality = true
                            extractWarningsInto(area, activeWarnings, clearedWarnings, activeAttentions)
                        }
                    }
                }
            }

            // 3. areaTypes[1]（市町村等）自体が欠損した特殊JSONのみ、当該自治体の一次細分区域コード (class10Code) 厳格一致を許容
            if (!foundMunicipality && areaTypes.size == 1 && municipality.class10Code.isNotBlank()) {
                val areas0 = (areaTypes[0] as? JsonObject)?.optArr("areas")
                if (areas0 != null) {
                    for (elem in areas0) {
                        val area = elem as? JsonObject ?: continue
                        if (area.optStr("code") == municipality.class10Code) {
                            extractWarningsInto(area, activeWarnings, clearedWarnings, activeAttentions)
                        }
                    }
                }
            }
        }

        // 重複を除外した有効な警報一覧および解除一覧
        val distinctActiveWarnings = activeWarnings
            .filter { it.status != "解除" && it.name.isNotBlank() }
            .distinctBy { it.code }

        val distinctClearedWarnings = clearedWarnings
            .filter { it.name.isNotBlank() }
            .distinctBy { it.code }

        // ==========================================
        // 4大キキクル（大雨・土砂・浸水・洪水）個別警戒レベル判定
        // ==========================================
        val landslideTs = extractTimeSeriesMaxRiskLevel(root, municipality.code, listOf("土砂"))
        val inundationTs = extractTimeSeriesMaxRiskLevel(root, municipality.code, listOf("浸水"))
        val floodTs = extractTimeSeriesMaxRiskLevel(root, municipality.code, listOf("洪水"))
        val rainTs = extractTimeSeriesMaxRiskLevel(root, municipality.code, listOf("雨", "大雨"))

        return evaluateParsedWarnings(
            municipality = municipality,
            distinctActiveWarnings = distinctActiveWarnings,
            distinctClearedWarnings = distinctClearedWarnings,
            activeAttentions = activeAttentions,
            headlineText = scopedHeadlineText,
            publishingOffice = publishingOffice,
            reportDatetime = reportDatetime,
            landslideTs = landslideTs,
            inundationTs = inundationTs,
            floodTs = floodTs,
            rainTs = rainTs
        )
    }

    internal fun evaluateParsedWarnings(
        municipality: JmaMunicipality,
        distinctActiveWarnings: List<MunicipalityWarningItem>,
        distinctClearedWarnings: List<MunicipalityWarningItem> = emptyList(),
        activeAttentions: Set<String> = emptySet(),
        headlineText: String? = null,
        publishingOffice: String? = null,
        reportDatetime: String? = null,
        landslideTs: AlertLevel = AlertLevel.LEVEL_0,
        inundationTs: AlertLevel = AlertLevel.LEVEL_0,
        floodTs: AlertLevel = AlertLevel.LEVEL_0,
        rainTs: AlertLevel = AlertLevel.LEVEL_0
    ): MunicipalityAlertInfo {
        val warningCodes = distinctActiveWarnings.map { it.code }.toSet()
        val muniText = distinctActiveWarnings.joinToString { it.name }
        val attentionText = activeAttentions.joinToString(" ")

        val hasAnySpecial = distinctActiveWarnings.any { it.isSpecial }
        val hasAnyWarning = distinctActiveWarnings.any { it.isWarning }
        val hasSpecialRain = warningCodes.contains("33")

        val hasInundationAttention = attentionText.contains("浸水")
        val hasLandslideAttention = attentionText.contains("土砂")
        val isInundationOnly = hasInundationAttention && !hasLandslideAttention

        // 1. 土砂キキクル判定 (境界一致で「東大阪市」が「大阪市」に誤反応するのを防止)
        val headlineMentionsMuni = mentionsMunicipality(headlineText, municipality.name)
        val hasLandslideAlert = headlineText != null && headlineText.contains("土砂災害警戒情報") && headlineMentionsMuni
        val hasLandslideWarning = (warningCodes.contains("03") && !isInundationOnly && !muniText.contains("浸水害のみ")) ||
                hasLandslideAttention ||
                (headlineText != null && headlineText.contains("土砂災害") && headlineMentionsMuni)
        val hasRainAdvisory = warningCodes.contains("10")
        val landslideLevelNum = maxOf(
            landslideTs.level,
            if (hasSpecialRain) 5 else if (hasLandslideAlert) 4 else if (hasLandslideWarning) 3 else if (hasRainAdvisory) 2 else 0
        )
        val landslideLevel = AlertLevel.fromLevel(landslideLevelNum)

        // 2. 浸水キキクル判定（attentions/condition の「浸水害」も判定）
        val hasInundationWarning = hasInundationAttention ||
                (warningCodes.contains("03") && (muniText.contains("浸水") || (headlineText != null && headlineText.contains("浸水") && headlineMentionsMuni))) ||
                muniText.contains("浸水")
        val inundationLevelNum = maxOf(
            inundationTs.level,
            if (hasSpecialRain) 5 else if (hasInundationWarning) 3 else if (hasRainAdvisory) 2 else 0
        )
        val inundationLevel = AlertLevel.fromLevel(inundationLevelNum)

        // 3. 洪水キキクル判定 (都道府県headlineへの反応時は当該自治体名の境界一致を確認)
        val hasFloodSpecial = headlineMentionsMuni && headlineText != null && headlineText.contains("氾濫発生情報")
        val hasFloodLevel4 = headlineMentionsMuni && headlineText != null && headlineText.contains("氾濫危険情報")
        val hasFloodWarning = warningCodes.contains("04") || (headlineMentionsMuni && headlineText != null && headlineText.contains("氾濫警戒情報"))
        val hasFloodAdvisory = warningCodes.contains("18") || (headlineMentionsMuni && headlineText != null && headlineText.contains("氾濫注意情報"))
        val floodLevelNum = maxOf(
            floodTs.level,
            if (hasFloodSpecial) 5 else if (hasFloodLevel4) 4 else if (hasFloodWarning) 3 else if (hasFloodAdvisory) 2 else 0
        )
        val floodLevel = AlertLevel.fromLevel(floodLevelNum)

        // 4. 大雨キキクル判定
        val heavyRainLevelNum = maxOf(
            rainTs.level,
            landslideLevel.level,
            inundationLevel.level,
            floodLevel.level,
            if (hasSpecialRain) 5 else if (warningCodes.contains("03")) 3 else if (warningCodes.contains("10")) 2 else 0
        )
        val heavyRainLevel = AlertLevel.fromLevel(heavyRainLevelNum)

        // 5. 暴風・高潮・大雪・波浪など非大雨系警報の警戒レベル判定
        val nonRainSpecialCodes = setOf("32", "35", "36", "37", "38")
        val nonRainWarningCodes = setOf("02", "05", "06", "07", "08")
        val stormAdvisoryCodes = setOf("13", "15")
        val hasNonRainSpecial = distinctActiveWarnings.any { it.isSpecial && it.code in nonRainSpecialCodes }
        val hasNonRainWarning = distinctActiveWarnings.any { it.isWarning && it.code in nonRainWarningCodes }
        val hasStormAdvisory = distinctActiveWarnings.any { it.code in stormAdvisoryCodes }
        val stormWindLevelNum = when {
            hasNonRainSpecial -> 5
            hasNonRainWarning -> 3
            hasStormAdvisory -> 2
            else -> 0
        }
        val stormWindLevel = AlertLevel.fromLevel(stormWindLevelNum)

        // 総合警戒レベル (暴風・大雪・波浪・高潮等の警報/特別警報も含める)
        val overallLevelNum = maxOf(
            heavyRainLevel.level,
            landslideLevel.level,
            inundationLevel.level,
            floodLevel.level,
            stormWindLevel.level,
            if (hasAnySpecial) 5 else if (hasAnyWarning) 3 else 0
        )
        val overallLevel = AlertLevel.fromLevel(overallLevelNum)

        val flagStormWind = stormWindLevel.level >= 2 ||
                warningCodes.contains("05") ||
                warningCodes.contains("02") ||
                warningCodes.contains("15") ||
                warningCodes.contains("13") ||
                muniText.contains("暴風") ||
                muniText.contains("強風")

        val disasterFlags = DisasterTargetFlags(
            heavyRain = heavyRainLevel.level >= 2,
            landslide = landslideLevel.level >= 2,
            inundation = inundationLevel.level >= 2,
            flood = floodLevel.level >= 2,
            stormWind = flagStormWind
        )

        val nonRainWarnings = distinctActiveWarnings.filter {
            it.code in nonRainSpecialCodes || it.code in nonRainWarningCodes || it.code in stormAdvisoryCodes
        }

        val disasterDetails = buildList {
            add(
                KikikuruDisasterDetail(
                    disasterType = DisasterType.HEAVY_RAIN,
                    alertLevel = heavyRainLevel,
                    activeWarnings = distinctActiveWarnings.filter { it.code in setOf("33", "03", "10") },
                    headlineText = headlineText
                )
            )
            add(
                KikikuruDisasterDetail(
                    disasterType = DisasterType.LANDSLIDE,
                    alertLevel = landslideLevel,
                    activeWarnings = distinctActiveWarnings.filter { it.code in setOf("33", "03", "10") || it.name.contains("土砂") },
                    headlineText = headlineText
                )
            )
            add(
                KikikuruDisasterDetail(
                    disasterType = DisasterType.INUNDATION,
                    alertLevel = inundationLevel,
                    activeWarnings = distinctActiveWarnings.filter { it.code in setOf("33", "03", "10") || it.name.contains("浸水") },
                    headlineText = headlineText
                )
            )
            add(
                KikikuruDisasterDetail(
                    disasterType = DisasterType.FLOOD,
                    alertLevel = floodLevel,
                    activeWarnings = distinctActiveWarnings.filter { it.code in setOf("04", "18") || it.name.contains("洪水") },
                    headlineText = headlineText
                )
            )
            if (stormWindLevel.level >= 2 || nonRainWarnings.isNotEmpty()) {
                add(
                    KikikuruDisasterDetail(
                        disasterType = DisasterType.STORM_WIND,
                        alertLevel = stormWindLevel,
                        activeWarnings = nonRainWarnings,
                        headlineText = headlineText
                    )
                )
            }
        }

        val primaryType = disasterDetails
            .filter { it.alertLevel.level > 0 }
            .maxByOrNull { it.alertLevel.level }?.disasterType
            ?: DisasterType.HEAVY_RAIN

        return MunicipalityAlertInfo(
            municipalityCode = municipality.code,
            municipalityName = municipality.name,
            prefectureCode = municipality.officeCode,
            prefectureName = municipality.prefName,
            alertLevel = overallLevel,
            disasterFlags = disasterFlags,
            activeWarnings = distinctActiveWarnings,
            clearedWarnings = distinctClearedWarnings,
            headlineText = headlineText,
            publishingOffice = publishingOffice,
            reportDatetime = reportDatetime,
            targetDisasterPrimary = primaryType,
            disasterDetails = disasterDetails
        )
    }

    /**
     * 警報JSON評価結果に JMA キキクル危険度分布（タイルPNGサンプリング）結果をマージする。
     * いずれかの災害種別でメッシュ危険度が既存の警報・注意報レベルを上回った場合、警戒レベルを引き上げ、
     * タイル由来フラグ・対象種別を記録しつつ、既存の暴風・強風（STORM_WIND）詳細および公式警報リストを保持する。
     */
    fun mergeWithKikikuruTileRisk(
        base: MunicipalityAlertInfo,
        risk: JmaPointKikikuruRisk?
    ): MunicipalityAlertInfo {
        if (risk == null) return base

        val existingDetails = base.allDisasterDetails
        val existingByType = existingDetails.associateBy { it.disasterType }
        val baseHeavyRain = existingByType[DisasterType.HEAVY_RAIN]?.alertLevel?.level ?: 0
        val baseLandslide = existingByType[DisasterType.LANDSLIDE]?.alertLevel?.level ?: 0
        val baseInundation = existingByType[DisasterType.INUNDATION]?.alertLevel?.level ?: 0
        val baseFlood = existingByType[DisasterType.FLOOD]?.alertLevel?.level ?: 0

        val tileOverallLevel = maxOf(risk.landslideLevel, risk.inundationLevel, risk.floodLevel)
        val landslideElevated = risk.landslideLevel > baseLandslide ||
            (risk.landslideLevel >= 2 && !base.disasterFlags.landslide)
        val inundationElevated = risk.inundationLevel > baseInundation ||
            (risk.inundationLevel >= 2 && !base.disasterFlags.inundation)
        val floodElevated = risk.floodLevel > baseFlood ||
            (risk.floodLevel >= 2 && !base.disasterFlags.flood)

        val upgradedFromTile = landslideElevated || inundationElevated || floodElevated
        if (!upgradedFromTile) {
            return base
        }

        val newLandslide = AlertLevel.fromLevel(maxOf(baseLandslide, risk.landslideLevel))
        val newInundation = AlertLevel.fromLevel(maxOf(baseInundation, risk.inundationLevel))
        val newFlood = AlertLevel.fromLevel(maxOf(baseFlood, risk.floodLevel))
        val newHeavyRain = AlertLevel.fromLevel(maxOf(baseHeavyRain, newLandslide.level, newInundation.level, newFlood.level))
        val heavyRainElevated = newHeavyRain.level > baseHeavyRain ||
            (newHeavyRain.level >= 2 && !base.disasterFlags.heavyRain)

        val elevatedTypes = linkedSetOf<DisasterType>().apply {
            if (heavyRainElevated) add(DisasterType.HEAVY_RAIN)
            if (landslideElevated) add(DisasterType.LANDSLIDE)
            if (inundationElevated) add(DisasterType.INUNDATION)
            if (floodElevated) add(DisasterType.FLOOD)
        }

        val newOverall = AlertLevel.fromLevel(maxOf(base.alertLevel.level, newHeavyRain.level))

        val coreReplacements = mapOf(
            DisasterType.HEAVY_RAIN to KikikuruDisasterDetail(
                disasterType = DisasterType.HEAVY_RAIN,
                alertLevel = newHeavyRain,
                activeWarnings = existingByType[DisasterType.HEAVY_RAIN]?.activeWarnings
                    ?: base.activeWarnings.filter { it.code in setOf("33", "03", "10") },
                headlineText = existingByType[DisasterType.HEAVY_RAIN]?.headlineText ?: base.headlineText,
                isFromKikikuruTileRisk = (existingByType[DisasterType.HEAVY_RAIN]?.isFromKikikuruTileRisk == true) || heavyRainElevated
            ),
            DisasterType.LANDSLIDE to KikikuruDisasterDetail(
                disasterType = DisasterType.LANDSLIDE,
                alertLevel = newLandslide,
                activeWarnings = existingByType[DisasterType.LANDSLIDE]?.activeWarnings
                    ?: base.activeWarnings.filter { it.code in setOf("33", "03", "10") || it.name.contains("土砂") },
                headlineText = existingByType[DisasterType.LANDSLIDE]?.headlineText ?: base.headlineText,
                isFromKikikuruTileRisk = (existingByType[DisasterType.LANDSLIDE]?.isFromKikikuruTileRisk == true) || landslideElevated
            ),
            DisasterType.INUNDATION to KikikuruDisasterDetail(
                disasterType = DisasterType.INUNDATION,
                alertLevel = newInundation,
                activeWarnings = existingByType[DisasterType.INUNDATION]?.activeWarnings
                    ?: base.activeWarnings.filter { it.code in setOf("33", "03", "10") || it.name.contains("浸水") },
                headlineText = existingByType[DisasterType.INUNDATION]?.headlineText ?: base.headlineText,
                isFromKikikuruTileRisk = (existingByType[DisasterType.INUNDATION]?.isFromKikikuruTileRisk == true) || inundationElevated
            ),
            DisasterType.FLOOD to KikikuruDisasterDetail(
                disasterType = DisasterType.FLOOD,
                alertLevel = newFlood,
                activeWarnings = existingByType[DisasterType.FLOOD]?.activeWarnings
                    ?: base.activeWarnings.filter { it.code in setOf("04", "18") || it.name.contains("洪水") },
                headlineText = existingByType[DisasterType.FLOOD]?.headlineText ?: base.headlineText,
                isFromKikikuruTileRisk = (existingByType[DisasterType.FLOOD]?.isFromKikikuruTileRisk == true) || floodElevated
            )
        )

        val updatedDetails = buildList {
            val seen = mutableSetOf<DisasterType>()
            for (existing in existingDetails) {
                add(coreReplacements[existing.disasterType] ?: existing)
                seen.add(existing.disasterType)
            }
            for ((type, detail) in coreReplacements) {
                if (type !in seen) {
                    add(detail)
                }
            }
        }

        val newFlags = base.disasterFlags.copy(
            heavyRain = base.disasterFlags.heavyRain || newHeavyRain.level >= 2,
            landslide = base.disasterFlags.landslide || newLandslide.level >= 2,
            inundation = base.disasterFlags.inundation || newInundation.level >= 2,
            flood = base.disasterFlags.flood || newFlood.level >= 2
        )
        val priorityOrder = listOf(
            DisasterType.LANDSLIDE,
            DisasterType.INUNDATION,
            DisasterType.FLOOD,
            DisasterType.HEAVY_RAIN,
            DisasterType.STORM_WIND
        )
        val newPrimary = priorityOrder
            .mapNotNull { dt -> updatedDetails.firstOrNull { it.disasterType == dt } }
            .maxByOrNull { it.alertLevel.level }
            ?.takeIf { it.alertLevel.level > 0 }
            ?.disasterType
            ?: base.targetDisasterPrimary

        val detectedTileLevel = maxOf(tileOverallLevel, if (elevatedTypes.isNotEmpty()) newHeavyRain.level else 0)
        val updatedHeadline = if (newOverall.level >= 2 && detectedTileLevel >= 2) {
            val suffix = "現在地周辺のキキクル危険度分布（警戒レベル${detectedTileLevel}相当）を検知"
            if (base.headlineText.isNullOrBlank()) suffix else "${base.headlineText}\n$suffix"
        } else {
            base.headlineText
        }

        val mergedTileTypes = base.tileRiskDisasterTypes + elevatedTypes
        val isTileRisk = base.isFromKikikuruTileRisk || mergedTileTypes.isNotEmpty() || tileOverallLevel > base.alertLevel.level

        return base.copy(
            alertLevel = newOverall,
            disasterFlags = newFlags,
            headlineText = updatedHeadline,
            targetDisasterPrimary = newPrimary,
            disasterDetails = updatedDetails,
            isFromKikikuruTileRisk = isTileRisk,
            tileRiskDisasterTypes = mergedTileTypes
        )
    }

    private fun extractWarningsInto(
        areaObj: JsonObject,
        activeDestination: MutableList<MunicipalityWarningItem>,
        clearedDestination: MutableList<MunicipalityWarningItem>,
        activeAttentions: MutableSet<String> = mutableSetOf()
    ) {
        val warningsArr = areaObj.optArr("warnings") ?: return
        for (elem in warningsArr) {
            val w = elem as? JsonObject ?: continue
            val code = w.optStr("code").orEmpty()
            val status = w.optStr("status") ?: "発表"
            if (code.isBlank() || code == "00" || status == "発表警報・注意報はなし") continue

            val mapping = WARNING_CODE_MAP[code]
            val name = mapping?.first ?: "気象情報 ($code)"
            val isWarning = mapping?.second ?: false
            val isSpecial = mapping?.third ?: false

            val item = MunicipalityWarningItem(
                code = code,
                name = name,
                status = status,
                isWarning = isWarning,
                isSpecial = isSpecial
            )

            if (status == "解除") {
                clearedDestination.add(item)
            } else {
                activeDestination.add(item)
                val attentions = w.optArr("attentions")
                if (attentions != null) {
                    for (aElem in attentions) {
                        val att = aElem.jsonPrimitive.contentOrNull?.trim().orEmpty()
                        if (att.isNotBlank()) activeAttentions.add(att)
                    }
                }
                val cond = w.optStr("condition")?.trim().orEmpty()
                if (cond.isNotBlank()) activeAttentions.add(cond)
            }
        }
    }

    private fun JsonObject.optStr(key: String): String? {
        val el = this[key] ?: return null
        val raw = try { el.jsonPrimitive.contentOrNull } catch (_: Exception) { null }
        return raw?.takeIf { it != "null" }
    }

    private fun JsonObject.optArr(key: String): JsonArray? {
        return this[key] as? JsonArray
    }

    private val BOUNDARY_BEFORE_CHARS = setOf(
        '、', '。', '・', ' ', '　', '（', '(', '「', '『', '［', '[', '：', ':', '\n',
        '都', '道', '府', '県', '郡', '方', 'の', 'と', 'や'
    )

    private val BOUNDARY_AFTER_CHARS = setOf(
        '、', '。', '・', ' ', '　', '）', ')', '「', '」', '『', '』', '［', ']', '：', ':', '\n',
        'に', 'で', 'へ', 'の', 'と', 'や', 'は', 'を', 'が', '全'
    )

    private val BROAD_PREF_TOKENS = listOf("県内", "府内", "都内", "道内")

    private val IPPO_SPLIT_REGEX = Regex("(?:、)?一方(?:、)?")

    private val OUTER_SUBJECT_SPLIT_REGEX = Regex("、|および|及び|と")

    private val WARD_DISALLOWED_CHARS = setOf(
        '、', '。', '・', ' ', '　', '（', '(', '）', ')', '「', '」', '『', '』', '［', '[', '］', ']',
        '：', ':', '\n', '市', '町', '村', '都', '道', '府', '県', 'の', 'で', 'に', 'は', 'を', 'が', 'と', 'や'
    )

    private val KNOWN_REGIONAL_SUBAREAS = setOf(
        "23区", "東京23区", "23区東部", "23区西部", "伊豆諸島", "小笠原", "多摩",
        "三八", "三八上北", "三好", "三宅島", "三条地域", "三浦半島",
        "上五島", "上伊那地域", "上北", "上対馬", "上川", "上川中部", "上川北部", "上川南部",
        "上川地方", "上田地域", "上益城", "上越", "上越市", "下五島", "下伊那地域", "下北",
        "下対馬", "下越", "下関", "与那国島", "与那国島地方", "両磐地域", "中・西部", "中予",
        "中北地域", "中南津軽", "中濃", "中空知", "中讃", "中越", "中通り", "中通り中部",
        "中通り北部", "中通り南部", "中部", "中部北", "中部南", "中野飯山地域", "丹後", "久慈地域",
        "久米島", "乗鞍上高地地域", "二戸地域", "五島", "五條・北部吉野", "五泉地域", "井笠地域", "京築",
        "京都・亀岡", "仙北平鹿地域", "伊万里地区", "伊勢崎・太田地域", "伊勢志摩", "伊是名・伊平屋", "伊豆", "伊豆北",
        "伊豆南", "伊豆諸島北部", "伊豆諸島南部", "伊賀", "会津", "会津中部", "会津北部", "会津南部",
        "但馬北部", "但馬南部", "佐世保・東彼地区", "佐久地域", "佐伯市", "佐渡", "佐賀多久地区", "倉吉地区",
        "倉敷地域", "備北", "八丈島", "八頭地区", "内陸", "出水・伊佐", "出雲地区", "利尻・礼文",
        "利根・沼田地域", "前橋・桐生地域", "加賀", "加賀北部", "加賀南部", "勝英地域", "北中部", "北九州",
        "北九州・遠賀地区", "北九州地方", "北五津軽", "北大阪", "北播丹波", "北村山", "北東部", "北秋鹿角地域",
        "北空知", "北西部", "北見", "北見地方", "北部", "北部山沿い", "北部平野部", "十勝",
        "十勝中部", "十勝北部", "十勝南部", "十勝地方", "十島村", "十日町地域", "千葉中央", "南中部",
        "南丹・京丹波", "南予", "南予北部", "南予南部", "南東部", "南河内", "南空知", "南西部",
        "南部", "南部山沿い", "南部平野部", "南魚沼地域", "印旛", "名護地区", "君津", "吾妻地域",
        "周南・下松", "唐津地区", "国頭地区", "壱岐", "壱岐・対馬", "多摩北部", "多摩南部", "多摩西部",
        "多良間島", "大北地域", "大島", "大東島", "大東島地方", "大田邑智地区", "大船渡地域", "大阪市",
        "大阪府", "大隅", "大隅地方", "天草", "天草・芦北", "天草・芦北地方", "天草地方", "夷隅・安房",
        "奄美", "奄美地方", "奥州金ケ崎地域", "奥越", "妙高市", "宇城八代", "宇部・山陽小野田", "安芸",
        "宗谷", "宗谷北部", "宗谷南部", "宗谷地方", "室戸", "宮古地域", "宮古島", "宮古島地方",
        "宮崎地区", "富士五湖", "富士山南東", "富士山南西", "小林・えびの地区", "小笠原諸島", "小豆", "尾張東部",
        "尾張西部", "屋久島", "屋久島地方", "山口・防府", "山城中部", "山城南部", "山武・長生", "山鹿菊池",
        "岐阜・西濃", "岡山地域", "岩国", "岩船地域", "峡南地域", "峡東地域", "島原半島", "嶺北",
        "嶺北北部", "嶺北南部", "嶺南", "嶺南東部", "嶺南西部", "川薩・姶良", "幡多", "平戸・松浦地区",
        "広島・呉", "庄内", "庄内北部", "庄内南部", "延岡・日向地区", "後志", "後志北部", "後志地方",
        "後志西部", "徳島・鳴門", "恩納・金武地区", "慶良間・粟国諸島", "指宿・川辺", "播磨北西部", "播磨南東部", "播磨南西部",
        "新宮・東牟婁", "新島", "新潟地域", "新発田地域", "新見地域", "日光市", "日南・串間地区", "日田玖珠",
        "日野地区", "日高", "日高中部", "日高地方", "日高東部", "日高西部", "曽於", "最上",
        "木曽地域", "本島中南部", "本島北部", "本荘由利地域", "村山", "東三河北部", "東三河南部", "東予",
        "東予東部", "東予西部", "東京", "東京地方", "東備地域", "東南村山", "東南置賜", "東広島・竹原",
        "東濃", "東葛飾", "東讃", "東近江", "東部", "東部・富士五湖", "東部仙南", "東部仙台",
        "東部北", "東部南", "東部大崎", "東部大阪", "東青津軽", "松本地域", "松江地区", "柏崎地域",
        "柳井・光", "根室", "根室中部", "根室北部", "根室南部", "根室地方", "椎葉・美郷地区", "横浜・川崎",
        "檜山", "檜山北部", "檜山南部", "檜山地方", "檜山奥尻島", "武雄地区", "気仙沼地域", "沿岸",
        "沿岸北部", "沿岸南部", "泉州", "津山地域", "津軽", "浜田地区", "浜通り", "浜通り中部",
        "浜通り北部", "浜通り南部", "海部", "淡路島", "渡島", "渡島北部", "渡島地方", "渡島東部",
        "渡島西部", "湖北", "湖東", "湘南", "湯沢雄勝地域", "熊本", "熊本地方", "熊本市",
        "球磨", "球磨地方", "甑島", "田辺・西牟婁", "甲賀", "留萌", "留萌中部", "留萌北部",
        "留萌南部", "留萌地方", "登米・東部栗原", "益田地区", "盛岡地域", "相模原", "県北地域", "県南地域",
        "県央", "県央地域", "県央部", "県西地域", "真庭地域", "知多地域", "石垣島", "石垣島地方",
        "石垣市", "石巻地域", "石狩", "石狩中部", "石狩北部", "石狩南部", "石狩地方", "福山・尾三",
        "福岡", "福岡地方", "福知山", "秋田中央地域", "秩父", "秩父地方", "種子島", "種子島・屋久島",
        "種子島・屋久島地方", "種子島地方", "空知", "空知地方", "竹富町", "竹田市", "筑後", "筑後北部",
        "筑後南部", "筑後地方", "筑豊", "筑豊地方", "米子地区", "糸魚川市", "紀中", "紀勢・東紀州",
        "紀北", "紋別", "紋別北部", "紋別南部", "紋別地方", "網走", "網走南部", "網走地方",
        "網走東部", "網走西部", "置賜", "羊蹄山麓", "美濃", "美濃地方", "美馬北部・阿北", "美馬南部・神山",
        "肝属", "胆振", "胆振中部", "胆振地方", "胆振東部", "胆振西部", "能代山本地域", "能登",
        "能登北部", "能登南部", "舞鶴・綾部", "芦北", "芦北地方", "花北地域", "芸北", "荒尾玉名",
        "萩・美祢", "薩摩", "薩摩地方", "西三河北東部", "西三河北西部", "西三河南部", "西彼杵半島", "西村山",
        "西津軽", "西湘", "西置賜", "西讃", "西部", "西部仙南", "西部仙台", "西部北",
        "西部南", "西部大崎", "西部栗原", "西都・高鍋地区", "諏訪地域", "諫早・大村地区", "豊後大野市", "足柄上",
        "近江南部", "近江西部", "遠州北", "遠州南", "遠野地域", "那賀・勝浦", "那須地域", "都城地区",
        "釜石地域", "釧路", "釧路中部", "釧路北部", "釧路南東部", "釧路南西部", "釧路地方", "長岡地域",
        "長崎地区", "長野地域", "長門", "阪神", "阿南", "阿蘇", "阿蘇地方", "隠岐",
        "雲南地区", "飛騨", "飛騨北部", "飛騨南部", "飛騨地方", "香取・海匝", "香川県", "高千穂地区",
        "高吾北", "高崎・藤岡地域", "高幡", "高松地域", "高梁地域", "高知中央", "魚沼市", "鳥取地区",
        "鳥栖地区", "鹿児島・日置", "鹿島地区", "鹿行地域"
    )

    internal fun extractDesignatedCityParentName(municipalityName: String): String? {
        val norm = normalizeAreaToken(municipalityName)
        val idx = norm.indexOf('市')
        if (idx >= 1 && idx < norm.length - 1 && norm[idx + 1] != '市') {
            return norm.substring(0, idx + 1)
        }
        return null
    }

    private fun hasExactBoundaryMatch(text: String, token: String, checkAfterBoundary: Boolean): Boolean {
        if (token.isBlank()) return false
        var startIdx = 0
        while (startIdx < text.length) {
            val idx = text.indexOf(token, startIdx)
            if (idx < 0) return false
            val prevChar = if (idx > 0) text[idx - 1] else null
            val boundaryBefore = prevChar == null || prevChar in BOUNDARY_BEFORE_CHARS
            val afterIdx = idx + token.length
            val nextChar = if (afterIdx < text.length) text[afterIdx] else null
            val boundaryAfter = !checkAfterBoundary || nextChar == null || nextChar in BOUNDARY_AFTER_CHARS
            if (boundaryBefore && boundaryAfter) return true
            startIdx = idx + 1
        }
        return false
    }

    private fun hasParentCityWardMatch(text: String, parentCity: String): Boolean {
        if (parentCity.isBlank()) return false
        var startIdx = 0
        while (startIdx < text.length) {
            val idx = text.indexOf(parentCity, startIdx)
            if (idx < 0) return false
            val prevChar = if (idx > 0) text[idx - 1] else null
            val boundaryBefore = prevChar == null || prevChar in BOUNDARY_BEFORE_CHARS
            if (boundaryBefore) {
                val afterCityIdx = idx + parentCity.length
                val maxWardPrefixLen = 6
                for (offset in 1..maxWardPrefixLen) {
                    val kuIdx = afterCityIdx + offset
                    if (kuIdx >= text.length) break
                    val midChar = text[kuIdx - 1]
                    if (midChar in WARD_DISALLOWED_CHARS) break
                    if (text[kuIdx] == '区') {
                        val afterKuIdx = kuIdx + 1
                        val nextChar = if (afterKuIdx < text.length) text[afterKuIdx] else null
                        if (nextChar == null || nextChar in BOUNDARY_AFTER_CHARS) {
                            return true
                        }
                        break
                    }
                }
            }
            startIdx = idx + 1
        }
        return false
    }

    /**
     * 日本語テキスト中に指定自治体名が独立語として含まれるか判定する。
     * 例: 「東大阪市」に対して「大阪市」が誤一致する問題や、「北名古屋市」に「名古屋市」が誤一致する問題を防止。
     * 分割自治体（例: 「横浜市北部」「静岡市南部」）では、親自治体名（「横浜市」「静岡市」）および
     * 所属区名（例: 「静岡市葵区」「横浜市中区」）の境界一致も認識する
     * （ただし「横浜市南部」等の他分割区域、および個別区自治体における他区への誤一致は除外）。
     */
    internal fun mentionsMunicipality(text: String?, municipalityName: String): Boolean {
        if (text.isNullOrBlank() || municipalityName.isBlank()) return false
        if (hasExactBoundaryMatch(text, municipalityName, checkAfterBoundary = false)) return true
        val parentCity = extractDesignatedCityParentName(municipalityName)
        if (parentCity != null) {
            if (hasExactBoundaryMatch(text, parentCity, checkAfterBoundary = true)) return true
            val normMuni = normalizeAreaToken(municipalityName)
            if (!normMuni.endsWith("区") && hasParentCityWardMatch(text, parentCity)) {
                return true
            }
        }
        return false
    }

    private fun stripScopeSuffix(rawToken: String): String {
        var cur = rawToken.trim()
        while (true) {
            val next = cur
                .removeSuffix("広い範囲")
                .removeSuffix("全域")
                .removeSuffix("全般")
                .removeSuffix("の")
                .trim()
            if (next == cur) return cur
            cur = next
        }
    }

    private fun isRecognizableRegionalSubArea(rawSeg: String, officeCode: String): Boolean {
        val seg = stripScopeSuffix(rawSeg)
        if (seg.isBlank()) return false
        if (seg in KNOWN_REGIONAL_SUBAREAS) return true
        val segShort = seg.removeSuffix("地方")
        if (segShort in KNOWN_REGIONAL_SUBAREAS) return true
        if (seg != "市町村" && seg != "市区町村" && seg.length >= 2 &&
            (seg.endsWith("市") || seg.endsWith("区") || seg.endsWith("町") || seg.endsWith("村"))
        ) {
            return true
        }
        if (JmaMunicipalityResolver.isInitialized()) {
            if (JmaMunicipalityResolver.resolve(cityName = seg, officeCode = officeCode) != null ||
                JmaMunicipalityResolver.resolve(cityName = seg) != null
            ) {
                return true
            }
        }
        return false
    }

    /**
     * 都道府県/オフィス全体の headlineText から、当該自治体（および属する一次/二次細分区域・府県全体）に
     * 関係する文だけを抽出する。
     * 例: 東京都の headlineText に「伊豆諸島南部では、強風や高波に注意してください。伊豆諸島北部、伊豆諸島南部では、…」とある場合、
     *     大島町（伊豆諸島北部）には2文目のみを残し、新宿区（東京地方）には他地域の文を表示しない。
     * 未知の言い回し等により全抽出が空になった場合は、すべての「では」文・節が明確に他の地域階層を指すときのみ null を返し、
     * それ以外は安全のため元の見出し文へフォールバックする。
     */
    fun scopeHeadlineForMunicipality(
        rawHeadline: String?,
        municipality: JmaMunicipality
    ): String? {
        val trimmed = rawHeadline?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        // 一次細分区域情報が未設定の合成自治体（旧テスト等）は従来通りそのまま返す
        if (municipality.class10Name.isBlank() && municipality.class15Name.isBlank()) {
            return trimmed
        }

        val sentences = trimmed.split("。")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (sentences.isEmpty()) return null

        val normClass10 = normalizeAreaToken(municipality.class10Name)
        val normClass10Short = normClass10.removeSuffix("地方")
        val normClass15 = normalizeAreaToken(municipality.class15Name)
        val normOffice = normalizeAreaToken(municipality.officeName)
        val normOfficeShort = normOffice.removeSuffix("地方")
        val normPref = normalizeAreaToken(municipality.prefName)
        val normMuni = normalizeAreaToken(municipality.name)
        val parentMuni = extractDesignatedCityParentName(normMuni)

        fun tokenMatchesMunicipality(seg: String): Boolean {
            if (seg.isBlank()) return false
            val segShort = seg.removeSuffix("地方")
            val matchesMuni = normMuni.isNotBlank() && (
                seg == normMuni ||
                    mentionsMunicipality(seg, normMuni) ||
                    (parentMuni != null && (
                        seg == parentMuni ||
                            hasExactBoundaryMatch(seg, parentMuni, checkAfterBoundary = true) ||
                            (!normMuni.endsWith("区") && hasParentCityWardMatch(seg, parentMuni))
                        ))
                )
            val matchesTokyo23 = (seg == "東京23区" || seg == "23区") &&
                normClass15.contains("23区") &&
                (normPref.isBlank() || normPref == "東京都" || normClass10 == "東京地方")
            val matchesC15 = matchesTokyo23 || (
                normClass15.isNotBlank() && (
                    seg == normClass15 ||
                        (seg.length >= 2 && normClass15.startsWith(seg)) ||
                        (normClass15.length >= 2 && seg.startsWith(normClass15))
                    )
                )
            val matchesC10 = normClass10.isNotBlank() && (
                seg == normClass10 ||
                    segShort == normClass10Short ||
                    // 例: 「伊豆諸島」は「伊豆諸島北部」「伊豆諸島南部」の親表現として一致、
                    // ただし「伊豆諸島南部」は「伊豆諸島北部」には一致しない
                    (segShort.length >= 3 && normClass10Short.startsWith(segShort))
                )
            val matchesPrefSegment = normPref.isNotBlank() && seg == normPref
            val matchesOfficeSegment = normOffice.isNotBlank() && (seg == normOffice || seg == normOfficeShort)
            return matchesMuni || matchesC15 || matchesC10 || matchesPrefSegment || matchesOfficeSegment
        }

        fun clauseMatchesMunicipality(clause: String): Boolean {
            val dewaIdx = clause.indexOf("では")
            if (dewaIdx <= 0) {
                // 地域限定主語のない文・節（例: 「注意報を解除します。」等）は保持
                return true
            }
            val subject = normalizeAreaToken(clause.substring(0, dewaIdx))
            val strippedSubject = stripScopeSuffix(subject)
            // 1. 都道府県全体・オフィス全体・無修飾の広域表現を対象とする文は保持
            val isDirectBroadPref = BROAD_PREF_TOKENS.any { subject.contains(it) }
            val isUnqualifiedWide = subject in setOf("全域", "全般", "広い範囲") || strippedSubject.isEmpty()
            val isExactPrefOrOffice = (normPref.isNotBlank() && (strippedSubject == normPref || strippedSubject.endsWith(normPref))) ||
                (normOffice.isNotBlank() && (strippedSubject == normOffice || strippedSubject == normOfficeShort))
            if (isDirectBroadPref || isUnqualifiedWide || isExactPrefOrOffice) {
                return true
            }

            // 2. まず「・」を分割せずに外側の列挙トークンで判定（「中・西部」「萩・美祢」等の公式名保護）
            val outerTokens = strippedSubject
                .split(OUTER_SUBJECT_SPLIT_REGEX)
                .map { stripScopeSuffix(it) }
                .filter { it.isNotBlank() }

            return outerTokens.any { outer ->
                if (tokenMatchesMunicipality(outer)) {
                    true
                } else if (outer.contains("・")) {
                    outer.split("・")
                        .map { stripScopeSuffix(it) }
                        .filter { it.isNotBlank() }
                        .any { subSeg -> tokenMatchesMunicipality(subSeg) }
                } else {
                    false
                }
            }
        }

        val allClauses = mutableListOf<String>()
        val kept = mutableListOf<String>()

        for (sentence in sentences) {
            val subClauses = sentence.split(IPPO_SPLIT_REGEX)
                .map { it.trim().trimEnd('、') }
                .filter { it.isNotBlank() }
            if (subClauses.isEmpty()) continue
            if (subClauses.size == 1) {
                val single = subClauses[0]
                allClauses.add(single)
                if (clauseMatchesMunicipality(single)) {
                    kept.add(single)
                }
            } else {
                allClauses.addAll(subClauses)
                val matchedSubs = subClauses.filter { clauseMatchesMunicipality(it) }
                if (matchedSubs.size == subClauses.size) {
                    kept.add(sentence)
                } else if (matchedSubs.isNotEmpty()) {
                    kept.addAll(matchedSubs)
                }
            }
        }

        if (kept.isEmpty()) {
            val allExplicitlyOtherRegion = allClauses.isNotEmpty() && allClauses.all { clause ->
                val dewaIdx = clause.indexOf("では")
                if (dewaIdx <= 0) return@all false
                val subject = normalizeAreaToken(clause.substring(0, dewaIdx))
                val strippedSubject = stripScopeSuffix(subject)
                val outerTokens = strippedSubject
                    .split(OUTER_SUBJECT_SPLIT_REGEX)
                    .map { stripScopeSuffix(it) }
                    .filter { it.isNotBlank() }
                outerTokens.isNotEmpty() && outerTokens.any { outer ->
                    isRecognizableRegionalSubArea(outer, municipality.officeCode) ||
                        (outer.contains("・") && outer.split("・").any { sub ->
                            isRecognizableRegionalSubArea(sub, municipality.officeCode)
                        })
                }
            }
            return if (allExplicitlyOtherRegion) null else trimmed
        }
        return kept.joinToString("。") + "。"
    }

    private fun normalizeAreaToken(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            val mapped = when (ch) {
                in '０'..'９' -> ('0'.code + (ch.code - '０'.code)).toChar()
                '　' -> ' '
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString().replace(" ", "")
    }

    /**
     * timeSeries 内の指定災害危険度コード ("40" = 災害切迫 Lv5, "30" = 危険 Lv4, "20" = 警戒 Lv3, "10" = 注意 Lv2) を抽出
     * ※ areaTypes[1]（市町村等 7桁コード）のみを対象とし、完全一致を最優先。
     *   完全一致がない場合のみ公式統合市コード (先頭5桁+"00") を参照し、
     *   分割自治体（例: 2210001 静岡市南部 vs 2210002 静岡市北部）や一次細分区域 (class10) との混線を防止する。
     */
    fun extractTimeSeriesMaxRiskLevel(
        warningJson: JSONObject?,
        municipalityCode: String,
        riskTypeKeywords: List<String>
    ): AlertLevel {
        val raw = warningJson?.toString()?.takeIf { it.isNotBlank() } ?: return AlertLevel.LEVEL_0
        val root = try {
            Json.parseToJsonElement(raw) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return AlertLevel.LEVEL_0
        return extractTimeSeriesMaxRiskLevel(root, municipalityCode, riskTypeKeywords)
    }

    private fun extractTimeSeriesMaxRiskLevel(
        root: JsonObject,
        municipalityCode: String,
        riskTypeKeywords: List<String>
    ): AlertLevel {
        if (municipalityCode.isBlank()) return AlertLevel.LEVEL_0
        val timeSeries = root.optArr("timeSeries") ?: return AlertLevel.LEVEL_0
        val collapsedCityCode = if (municipalityCode.length == 7) "${municipalityCode.take(5)}00" else null
        var maxLvl = 0

        for (tsElem in timeSeries) {
            val ts = tsElem as? JsonObject ?: continue
            val areaTypes = ts.optArr("areaTypes") ?: continue
            if (areaTypes.isEmpty()) continue
            val targetAt = (if (areaTypes.size >= 2) areaTypes[1] else areaTypes[0]) as? JsonObject ?: continue
            val areas = targetAt.optArr("areas") ?: continue

            // まず完全一致の自治体エントリを収集し、存在しない場合のみ公式統合市コード (5桁+"00") を参照
            val matchedAreas = mutableListOf<JsonObject>()
            for (aElem in areas) {
                val a = aElem as? JsonObject ?: continue
                if (a.optStr("code") == municipalityCode) {
                    matchedAreas.add(a)
                }
            }
            if (matchedAreas.isEmpty() && collapsedCityCode != null) {
                for (aElem in areas) {
                    val a = aElem as? JsonObject ?: continue
                    if (a.optStr("code") == collapsedCityCode) {
                        matchedAreas.add(a)
                    }
                }
            }

            for (a in matchedAreas) {
                val warnings = a.optArr("warnings") ?: continue
                for (wElem in warnings) {
                    val w = wElem as? JsonObject ?: continue
                    val levels = w.optArr("levels") ?: continue
                    for (lElem in levels) {
                        val lvl = lElem as? JsonObject ?: continue
                        val type = lvl.optStr("type").orEmpty()
                        if (riskTypeKeywords.any { type.contains(it) }) {
                            val localAreas = lvl.optArr("localAreas") ?: continue
                            for (laElem in localAreas) {
                                val la = laElem as? JsonObject ?: continue
                                val vals = la.optArr("values") ?: continue
                                for (vElem in vals) {
                                    when (try { vElem.jsonPrimitive.contentOrNull } catch (_: Exception) { null }) {
                                        "40" -> maxLvl = maxOf(maxLvl, 5)
                                        "30" -> maxLvl = maxOf(maxLvl, 4)
                                        "20" -> maxLvl = maxOf(maxLvl, 3)
                                        "10" -> maxLvl = maxOf(maxLvl, 2)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return AlertLevel.fromLevel(maxLvl)
    }

    private suspend fun fetchOfficeWarningJson(officeCode: String): JSONObject? {
        val url = "$BASE_URL/$officeCode.json"
        val raw = AppHttpClient.getTextOrNull(
            url = url,
            headers = mapOf(
                "User-Agent" to USER_AGENT,
                "Accept" to "application/json, text/plain, */*"
            ),
            timeoutMs = 8_000L
        ) ?: return null
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            null
        }
    }
}
