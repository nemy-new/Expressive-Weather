package io.github.nemynew.expressiveweather.data

import io.github.nemynew.expressiveweather.ui.components.getDataSourcesList
import io.github.nemynew.expressiveweather.ui.radar.jmaPublicTilesCountLabel
import io.github.nemynew.expressiveweather.ui.radar.spatialLatestModelBadgeLabel
import io.github.nemynew.expressiveweather.ui.radar.syntheticRadarResTag
import io.github.nemynew.expressiveweather.ui.radar.syntheticRadarTimeLabel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarAndFooterComplianceTest {

    @Test
    fun jmaNowcastRepository_syntheticFallbackSetsFlagOnResponseAndAllFrames() {
        val repo = JmaNowcastRepository()

        val hrpns = repo.generateSyntheticHrpnsAndRasrfData()
        assertTrue(hrpns.isSyntheticFallback)
        assertTrue(hrpns.isSyntheticData)
        assertTrue(hrpns.radar.past.isNotEmpty())
        assertTrue(hrpns.radar.nowcast.isNotEmpty())
        assertTrue(hrpns.radar.past.all { it.isSyntheticFallback })
        assertTrue(hrpns.radar.nowcast.all { it.isSyntheticFallback })

        val other = repo.generateSyntheticRadarData(JmaLayerType.THNS)
        assertTrue(other.isSyntheticFallback)
        assertTrue(other.isSyntheticData)
        assertTrue(other.radar.past.isNotEmpty())
        assertTrue(other.radar.nowcast.isNotEmpty())
        assertTrue(other.radar.past.all { it.isSyntheticFallback })
        assertTrue(other.radar.nowcast.all { it.isSyntheticFallback })
    }

    @Test
    fun radarSyntheticAndModelLabels_allElevenLanguagesAreCompliant() {
        val forbiddenSyntheticTokens = listOf("実況", "予測", "Live", "Now", "Direct")
        val forbiddenWindLatestTokens = listOf("現在", "Direct", "Live", "Now")
        val forbiddenOfficialTileTokens = listOf(
            "公式配信タイル",
            "Official Tiles",
            "공식 타일",
            "Tuiles officielles",
            "Mosaicos oficiales",
            "Blocos oficiais",
            "Официальные тайлы",
            "chính thức",
            "Mappe ufficiali",
            "官方切片",
            "官方圖磚"
        )

        for (lang in AppLanguage.entries) {
            val synTime = syntheticRadarTimeLabel(lang)
            assertTrue("syntheticRadarTimeLabel blank for $lang", synTime.isNotBlank())
            for (token in forbiddenSyntheticTokens) {
                assertFalse(
                    "syntheticRadarTimeLabel for $lang should not contain '$token': $synTime",
                    synTime.contains(token)
                )
            }

            val synRes = syntheticRadarResTag(lang)
            assertTrue("syntheticRadarResTag blank for $lang", synRes.isNotBlank())
            assertFalse(synRes.contains("実況"))
            assertFalse(synRes.contains("予報モデル"))

            val windLatest = spatialLatestModelBadgeLabel(lang)
            assertTrue("spatialLatestModelBadgeLabel blank for $lang", windLatest.isNotBlank())
            for (token in forbiddenWindLatestTokens) {
                assertFalse(
                    "spatialLatestModelBadgeLabel for $lang should not equal '$token': $windLatest",
                    windLatest.equals(token, ignoreCase = true)
                )
            }

            val tilesTitle = jmaPublicTilesCountLabel(12, lang)
            assertTrue("jmaPublicTilesCountLabel blank for $lang", tilesTitle.isNotBlank())
            assertTrue("jmaPublicTilesCountLabel should include count for $lang", tilesTitle.contains("12"))
            for (token in forbiddenOfficialTileTokens) {
                assertFalse(
                    "jmaPublicTilesCountLabel for $lang should not contain '$token': $tilesTitle",
                    tilesTitle.contains(token, ignoreCase = true)
                )
            }
        }
    }

    @Test
    fun footerDataSourcesList_allElevenLanguagesAvoidOverstatements() {
        val forbiddenPatterns = listOf(
            "exact",
            "Official Forecasts",
            "ハイブリッド",
            "雨の降り始め・止み予測",
            "雨の降り始め予測",
            "公式配信サーバー",
            "ほか各種モデル",
            "etc."
        )

        val regions = listOf(
            true to false,  // Japan
            false to true,  // US
            false to false  // World
        )

        for ((isJapan, isUs) in regions) {
            for (lang in AppLanguage.entries) {
                val entries = getDataSourcesList(isJapan = isJapan, isUs = isUs, language = lang)
                assertTrue("Expected non-empty data sources for ($isJapan, $isUs, $lang)", entries.isNotEmpty())
                for (entry in entries) {
                    val combined = "${entry.category} | ${entry.source} | ${entry.detail}"
                    for (forbidden in forbiddenPatterns) {
                        assertFalse(
                            "Footer entry for ($isJapan, $isUs, $lang) contained forbidden '$forbidden': $combined",
                            combined.contains(forbidden, ignoreCase = true)
                        )
                    }
                    assertFalse(
                        "Footer entry for ($isJapan, $isUs, $lang) contained '公式': $combined",
                        combined.contains("公式")
                    )
                }

                if (!isJapan) {
                    val hasExplicitOpenMeteo = entries.any {
                        it.source.contains("Open-Meteo") &&
                            (it.source.contains("ECMWF") || it.source.contains("GFS"))
                    }
                    assertTrue(
                        "Non-Japan footer should name explicit Open-Meteo models for ($isUs, $lang)",
                        hasExplicitOpenMeteo
                    )
                }
            }
        }
    }
}
