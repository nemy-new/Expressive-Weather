package io.github.nemynew.expressiveweather.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class JmaAlertAreaResolutionTest {

    private fun municipality(
        code: String,
        name: String,
        officeCode: String
    ): JmaMunicipality = JmaMunicipality(
        code = code,
        // L'asset ne fournit pas de code JIS réel.
        jisCode = "",
        name = name,
        kana = name,
        officeCode = officeCode,
        officeName = "長野県",
        prefName = "長野県"
    )

    private fun area(
        code: String,
        warnings: List<Pair<String, String>>
    ): JSONObject {
        val warningArray = JSONArray()
        for ((warningCode, status) in warnings) {
            warningArray.put(
                JSONObject()
                    .put("code", warningCode)
                    .put("status", status)
            )
        }
        return JSONObject()
            .put("code", code)
            .put("warnings", warningArray)
    }

    private fun areaArray(
        vararg areas: Pair<String, List<Pair<String, String>>>
    ): JSONArray {
        val result = JSONArray()
        for ((code, warnings) in areas) {
            result.put(area(code, warnings))
        }
        return result
    }

    private fun warningJson(
        vararg areas: Pair<String, List<Pair<String, String>>>
    ): JSONObject = JSONObject().put(
        "areaTypes",
        JSONArray().put(JSONObject().put("areas", areaArray(*areas)))
    )

    private fun warningJsonWithPrimary(
        primaryCode: String,
        primaryWarnings: List<Pair<String, String>>,
        vararg areas: Pair<String, List<Pair<String, String>>>
    ): JSONObject = JSONObject().put(
        "areaTypes",
        JSONArray()
            .put(JSONObject().put("areas", JSONArray().put(area(primaryCode, primaryWarnings))))
            .put(JSONObject().put("areas", areaArray(*areas)))
    )

    private fun riskJson(vararg areas: Pair<String, String>): JSONObject {
        val areaArray = JSONArray()
        for ((code, value) in areas) {
            val level = JSONObject()
                .put("type", "雨危険度")
                .put(
                    "localAreas",
                    JSONArray().put(JSONObject().put("values", JSONArray().put(value)))
                )
            val warning = JSONObject()
                .put("code", "03")
                .put("levels", JSONArray().put(level))
            areaArray.put(
                JSONObject()
                    .put("code", code)
                    .put("warnings", JSONArray().put(warning))
            )
        }
        val timeSeries = JSONObject().put(
            "areaTypes",
            JSONArray().put(JSONObject().put("areas", areaArray))
        )
        return JSONObject().put("timeSeries", JSONArray().put(timeSeries))
    }

    @Test
    fun fuzzyCitySelection_usesParentForSiblingSectors() {
        val north = municipality("1410011", "横浜市北部", "140000")
        val south = municipality("1410012", "横浜市南部", "140000")

        val selected = JmaMunicipalityResolver.selectFuzzyMatch(
            "横浜市",
            listOf(north, south)
        )

        assertEquals("1410000", selected?.code)
        assertEquals("横浜市", selected?.name)
        assertEquals("", selected?.jisCode)
    }

    @Test
    fun fuzzyCitySelection_preservesSingleSpecificSector() {
        val north = municipality("1410011", "横浜市北部", "140000")

        val selected = JmaMunicipalityResolver.selectFuzzyMatch(
            "横浜市北",
            listOf(north)
        )

        assertEquals("1410011", selected?.code)
        assertEquals("横浜市北部", selected?.name)
    }

    @Test
    fun evaluateAlert_exactSectorDoesNotIncludeSiblingWarnings() {
        val municipality = municipality("2020202", "松本市乗鞍上高地", "200000")
        val json = warningJson(
            "2020201" to listOf("03" to "発表"),
            "2020202" to listOf("04" to "発表")
        )

        val result = JmaAlertRepository.evaluateAlert(json, municipality)

        assertEquals(listOf("04"), result.activeWarnings.map { it.code })
    }

    @Test
    fun evaluateAlert_singleParentFallbackKeepsInheritedWarnings() {
        val municipality = municipality("1410011", "横浜市北部", "140000")
        val json = warningJson(
            "1410000" to listOf("03" to "発表")
        )

        val result = JmaAlertRepository.evaluateAlert(json, municipality)

        assertEquals(listOf("03"), result.activeWarnings.map { it.code })
    }

    @Test
    fun evaluateAlert_parentCombinesChildWarnings() {
        val municipality = municipality("2020200", "松本市", "200000")
        val json = warningJson(
            "2020201" to listOf("03" to "発表"),
            "2020202" to listOf("04" to "発表")
        )

        val result = JmaAlertRepository.evaluateAlert(json, municipality)

        assertEquals(listOf("03", "04"), result.activeWarnings.map { it.code })
    }

    @Test
    fun evaluateAlert_ambiguousOrdinaryMunicipalityUsesOfficeFallback() {
        val municipality = municipality("2020203", "松本市", "200000")
        val json = warningJsonWithPrimary(
            "200000",
            listOf("14" to "発表"),
            "2020201" to listOf("03" to "発表"),
            "2020202" to listOf("04" to "発表")
        )

        val result = JmaAlertRepository.evaluateAlert(json, municipality)

        assertEquals(listOf("14"), result.activeWarnings.map { it.code })
    }

    @Test
    fun riskLevel_parentAggregatesChildrenAndExactAreaWins() {
        val json = riskJson(
            "2020201" to "40",
            "2020202" to "10"
        )

        assertEquals(
            AlertLevel.LEVEL_5,
            JmaAlertRepository.extractTimeSeriesMaxRiskLevel(json, "2020200", listOf("雨"))
        )
        assertEquals(
            AlertLevel.LEVEL_5,
            JmaAlertRepository.extractTimeSeriesMaxRiskLevel(json, "2020201", listOf("雨"))
        )
        assertEquals(
            AlertLevel.LEVEL_0,
            JmaAlertRepository.extractTimeSeriesMaxRiskLevel(json, "2020203", listOf("雨"))
        )
    }
}
