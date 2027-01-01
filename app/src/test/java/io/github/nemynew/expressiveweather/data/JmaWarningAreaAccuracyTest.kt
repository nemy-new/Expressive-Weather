package io.github.nemynew.expressiveweather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class JmaWarningAreaAccuracyTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun loadOfficialMunicipalityMaster() {
            val candidates = listOf(
                File("src/main/assets/jma_municipalities.json"),
                File("app/src/main/assets/jma_municipalities.json")
            )
            val assetFile = candidates.firstOrNull { it.exists() }
                ?: error("jma_municipalities.json not found from ${File(".").absolutePath}")
            JmaMunicipalityResolver.loadFromJson(assetFile.readText(Charsets.UTF_8))
            assertTrue(JmaMunicipalityResolver.isInitialized())
        }
    }

    @Test
    fun borderCitiesAndRemoteIslands_resolveToExactOfficialJmaOfficeAndMunicipality() {
        // 千葉県（勝浦・市川・浦安・木更津）が東京(130000)や神奈川(140000)に誤爆しないこと
        val katsuura = JmaMunicipalityResolver.resolveFromLocation(35.1522, 140.3208, "勝浦市", "日本")
        assertEquals("1221800", katsuura.code)
        assertEquals("120000", katsuura.officeCode)
        assertEquals("120000", JmaAreaResolver.resolve(35.1522, 140.3208, "勝浦市", "日本").officeCode)

        val ichikawa = JmaMunicipalityResolver.resolveFromLocation(35.7219, 139.9311, "市川市", "日本")
        assertEquals("1220300", ichikawa.code)
        assertEquals("120000", ichikawa.officeCode)
        assertEquals("120000", JmaAreaResolver.resolve(35.7219, 139.9311, "市川市", "日本").officeCode)

        // 埼玉県南部（越谷市）・茨城県南部（守谷市）が東京(130000)に誤爆しないこと
        val koshigaya = JmaMunicipalityResolver.resolveFromLocation(35.8911, 139.7909, "越谷市", "日本")
        assertEquals("1122200", koshigaya.code)
        assertEquals("110000", koshigaya.officeCode)

        val moriya = JmaMunicipalityResolver.resolveFromLocation(35.9515, 139.9754, "守谷市", "日本")
        assertEquals("0822400", moriya.code)
        assertEquals("080000", moriya.officeCode)

        // 東京都島嶼部（大島町・八丈町・小笠原村）が静岡・神奈川に誤爆せず 130000 となること
        val oshima = JmaMunicipalityResolver.resolveFromLocation(34.7495, 139.3578, "大島町", "日本")
        assertEquals("1336100", oshima.code)
        assertEquals("130000", oshima.officeCode)
        assertEquals("伊豆諸島北部", oshima.class10Name)

        val hachijo = JmaMunicipalityResolver.resolveFromLocation(33.1103, 139.7897, "八丈町", "日本")
        assertEquals("1340100", hachijo.code)
        assertEquals("130000", hachijo.officeCode)
        assertEquals("伊豆諸島南部", hachijo.class10Name)
        assertEquals("130000", JmaAreaResolver.resolve(33.1103, 139.7897, "八丈町", "日本").officeCode)

        val ogasawara = JmaMunicipalityResolver.resolveFromLocation(27.0944, 142.1919, "小笠原村", "日本")
        assertEquals("1342100", ogasawara.code)
        assertEquals("130000", ogasawara.officeCode)
        assertEquals("130000", JmaAreaResolver.resolve(27.0944, 142.1919, "小笠原村", "日本").officeCode)

        // 山口県岩国市(350000)・長崎県対馬市(420000)・兵庫県豊岡市(280000)
        assertEquals("350000", JmaMunicipalityResolver.resolveFromLocation(34.1665, 132.2199, "岩国市", "日本").officeCode)
        assertEquals("420000", JmaMunicipalityResolver.resolveFromLocation(34.2023, 129.2889, "対馬市", "日本").officeCode)
        assertEquals("280000", JmaMunicipalityResolver.resolveFromLocation(35.5444, 134.8201, "豊岡市", "日本").officeCode)
    }

    @Test
    fun designatedCitiesWithSpacesAndSplitWards_neverHijackTokyoChuoWard() {
        // "神戸市 中央区"（Geocoder形式のスペース入り）が東京都中央区(1310200)ではなく神戸市中央区(2811000)になること
        val kobeChuo = JmaMunicipalityResolver.resolveFromLocation(34.6913, 135.1955, "神戸市 中央区", "日本")
        assertEquals("2811000", kobeChuo.code)
        assertEquals("280000", kobeChuo.officeCode)

        // "相模原市 中央区" が東京都中央区(1310200)ではなく相模原市東部/西部(14150xx)になること
        val sagamiharaChuo = JmaMunicipalityResolver.resolveFromLocation(35.5714, 139.3731, "相模原市 中央区", "日本")
        assertTrue("Expected Sagamihara (14150xx), got ${sagamiharaChuo.code}", sagamiharaChuo.code.startsWith("14150"))
        assertEquals("140000", sagamiharaChuo.officeCode)

        // 静岡市の北部（葵区山間部）と南部（駿河区）が座標で正しく分割解決されること
        val shizuokaNorth = JmaMunicipalityResolver.resolveFromLocation(35.30, 138.25, "静岡市 葵区", "日本")
        assertEquals("2210002", shizuokaNorth.code)
        val shizuokaSouth = JmaMunicipalityResolver.resolveFromLocation(34.96, 138.40, "静岡市 駿河区", "日本")
        assertEquals("2210001", shizuokaSouth.code)

        // 横浜市北部（港北区）と横浜市南部（金沢区）
        val yokohamaNorth = JmaMunicipalityResolver.resolveFromLocation(35.52, 139.63, "横浜市 港北区", "日本")
        assertEquals("1410011", yokohamaNorth.code)
        val yokohamaSouth = JmaMunicipalityResolver.resolveFromLocation(35.34, 139.62, "横浜市 金沢区", "日本")
        assertEquals("1410012", yokohamaSouth.code)
    }

    @Test
    fun englishNamesAndDuplicateNames_resolveAccuratelyByEnNameAndCoordinates() {
        // 英語地名でも千代田区フォールバックせず正確な自治体へ解決
        val shinjukuEn = JmaMunicipalityResolver.resolveFromLocation(35.6938, 139.7034, "Shinjuku City", "Japan", "Shinjuku City")
        assertEquals("1310400", shinjukuEn.code)

        val ichikawaEn = JmaMunicipalityResolver.resolveFromLocation(35.7219, 139.9311, "Ichikawa", "Japan", "Ichikawa")
        assertEquals("1220300", ichikawaEn.code)
        assertEquals("120000", ichikawaEn.officeCode)

        // 同名自治体「府中市」: 広島県府中市(3420800) と 東京都府中市(1320600) を座標で厳密に区別
        val fuchuHiroshima = JmaMunicipalityResolver.resolveFromLocation(34.5700, 133.2370, "府中市", "")
        assertEquals("3420800", fuchuHiroshima.code)
        assertEquals("340000", fuchuHiroshima.officeCode)

        val fuchuTokyo = JmaMunicipalityResolver.resolveFromLocation(35.6690, 139.4777, "府中市", "")
        assertEquals("1320600", fuchuTokyo.code)
        assertEquals("130000", fuchuTokyo.officeCode)

        // 広域地名("東京都")のみでも八丈島の座標なら八丈町(1340100)に解決（千代田区に固定されないこと）
        val hachijoByCoord = JmaMunicipalityResolver.resolveFromLocation(33.1103, 139.7897, "東京都", "日本")
        assertEquals("1340100", hachijoByCoord.code)
    }

    @Test
    fun evaluateAlert_collapsedCityCodeMatchesKanagawaWarningJson() {
        // 神奈川県 warning/140000.json は 1410000(横浜市) のみを返し、1410011(横浜市北部) は存在しない
        val yokohamaNorth = JmaMunicipalityResolver.findByCode("1410011")
        assertNotNull(yokohamaNorth)
        val json = """
            {
              "reportDatetime": "2026-06-01T12:00:00+09:00",
              "publishingOffice": "横浜地方気象台",
              "headlineText": "東部では、強風に注意してください。",
              "areaTypes": [
                { "areas": [{ "code": "140010", "warnings": [{ "code": "15", "status": "発表" }] }] },
                { "areas": [
                    { "code": "1410000", "warnings": [{ "code": "15", "status": "発表" }] },
                    { "code": "1413000", "warnings": [{ "status": "発表警報・注意報はなし" }] }
                ] }
              ]
            }
        """.trimIndent()
        val alert = JmaAlertRepository.evaluateAlertFromRawJson(json, yokohamaNorth!!)
        assertEquals(listOf("15"), alert.activeWarnings.map { it.code })
    }

    @Test
    fun evaluateAlert_splitMunicipalitySubAreasDoNotBleedIntoSiblings() {
        // 静岡市北部(2210002)のみ大雨警報・土砂Lv4、静岡市南部(2210001)は警報なし
        val shizuokaSouth = JmaMunicipalityResolver.findByCode("2210001")!!
        val shizuokaNorth = JmaMunicipalityResolver.findByCode("2210002")!!
        val json = """
            {
              "reportDatetime": "2026-06-01T12:00:00+09:00",
              "publishingOffice": "静岡地方気象台",
              "headlineText": "中部北では、土砂災害に警戒してください。",
              "areaTypes": [
                { "areas": [{ "code": "220010", "warnings": [{ "code": "03", "status": "発表" }] }] },
                { "areas": [
                    { "code": "2210001", "warnings": [{ "status": "発表警報・注意報はなし" }] },
                    { "code": "2210002", "warnings": [{ "code": "03", "status": "発表" }] }
                ] }
              ],
              "timeSeries": [
                {
                  "areaTypes": [
                    { "areas": [{ "code": "220010", "warnings": [{ "code": "03", "levels": [{ "type": "土砂危険度", "localAreas": [{ "values": ["30"] }] }] }] }] },
                    { "areas": [{ "code": "2210002", "warnings": [{ "code": "03", "levels": [{ "type": "土砂危険度", "localAreas": [{ "values": ["30"] }] }] }] }] }
                  ]
                }
              ]
            }
        """.trimIndent()

        val southAlert = JmaAlertRepository.evaluateAlertFromRawJson(json, shizuokaSouth)
        assertTrue("静岡市南部に北部の警報が漏れてはならない", southAlert.activeWarnings.isEmpty())
        assertEquals("静岡市南部の警戒レベルは0であること", AlertLevel.LEVEL_0, southAlert.alertLevel)

        val northAlert = JmaAlertRepository.evaluateAlertFromRawJson(json, shizuokaNorth)
        assertEquals(listOf("03"), northAlert.activeWarnings.map { it.code })
        assertEquals(AlertLevel.LEVEL_4, northAlert.alertLevel)
    }

    @Test
    fun evaluateAlert_hokkaidoFiveDigitPrefixCollisionDoesNotLeakClass10Warnings() {
        // 北海道の5桁衝突ケース: 日高町日高(0160101, 胆振・日高015000) vs 石狩地方(016010, class10)
        // 石狩地方(016010)にのみ警報があっても、areaTypes[1]に0160101が無い場合にclass10と衝突しないこと
        val hidaka = JmaMunicipalityResolver.findByCode("0160101")!!
        val json = """
            {
              "areaTypes": [
                { "areas": [{ "code": "016010", "warnings": [{ "code": "03", "status": "発表" }] }] },
                { "areas": [{ "code": "0110000", "warnings": [{ "code": "03", "status": "発表" }] }] }
              ],
              "timeSeries": [
                {
                  "areaTypes": [
                    { "areas": [{ "code": "016010", "warnings": [{ "code": "03", "levels": [{ "type": "土砂危険度", "localAreas": [{ "values": ["30"] }] }] }] }] },
                    { "areas": [{ "code": "0110000", "warnings": [{ "code": "03", "levels": [{ "type": "土砂危険度", "localAreas": [{ "values": ["30"] }] }] }] }] }
                  ]
                }
              ]
            }
        """.trimIndent()
        val alert = JmaAlertRepository.evaluateAlertFromRawJson(json, hidaka)
        assertTrue("class10(016010)の警報が0160101に誤爆してはならない", alert.activeWarnings.isEmpty())
        assertEquals(AlertLevel.LEVEL_0, alert.alertLevel)
    }

    @Test
    fun evaluateAlert_singleClass10PrefectureDoesNotFallbackToPrefectureWideWarnings() {
        // 単一一次細分区域（大阪府 270000）で沿岸部のみ波浪注意報が出ている場合、
        // 内陸市が仮に areaTypes[1] で一致しなくても全府集計(areaTypes[0])へフォールバックしないこと
        val hirakata = JmaMunicipalityResolver.findByCode("2721000")!!
        val json = """
            {
              "areaTypes": [
                { "areas": [{ "code": "270000", "warnings": [{ "code": "16", "status": "発表" }] }] },
                { "areas": [{ "code": "2714000", "warnings": [{ "code": "16", "status": "発表" }] }] }
              ]
            }
        """.trimIndent()
        val alert = JmaAlertRepository.evaluateAlertFromRawJson(json, hirakata)
        assertTrue(alert.activeWarnings.isEmpty())
    }

    @Test
    fun headlineScopingAndBoundaryMatching_preventCrossRegionAndSubstringFalsePositives() {
        val rawTokyoHeadline =
            "伊豆諸島南部では、強風や高波に注意してください。伊豆諸島北部、伊豆諸島南部では、急な強い雨や落雷、濃霧による視程障害に注意してください。"

        val oshima = JmaMunicipalityResolver.findByCode("1336100")!! // 伊豆諸島北部
        val hachijo = JmaMunicipalityResolver.findByCode("1340100")!! // 伊豆諸島南部
        val shinjuku = JmaMunicipalityResolver.findByCode("1310400")!! // 東京地方

        val oshimaHeadline = JmaAlertRepository.scopeHeadlineForMunicipality(rawTokyoHeadline, oshima)
        assertNotNull(oshimaHeadline)
        assertFalse("大島町に伊豆諸島南部のみの文が混入してはならない", oshimaHeadline!!.contains("強風や高波"))
        assertTrue(oshimaHeadline.contains("伊豆諸島北部"))

        val hachijoHeadline = JmaAlertRepository.scopeHeadlineForMunicipality(rawTokyoHeadline, hachijo)
        assertNotNull(hachijoHeadline)
        assertTrue(hachijoHeadline!!.contains("強風や高波"))

        val shinjukuHeadline = JmaAlertRepository.scopeHeadlineForMunicipality(rawTokyoHeadline, shinjuku)
        assertNull("東京地方に伊豆諸島限定の headlineText が表示されてはならない", shinjukuHeadline)

        // 境界一致: 「東大阪市」に「大阪市」が誤一致せず、「北名古屋市」に「名古屋市」が誤一致しないこと
        assertFalse(JmaAlertRepository.mentionsMunicipality("東大阪市に土砂災害警戒情報が発表されました。", "大阪市"))
        assertTrue(JmaAlertRepository.mentionsMunicipality("大阪市に土砂災害警戒情報が発表されました。", "大阪市"))
        assertTrue(JmaAlertRepository.mentionsMunicipality("大阪府大阪市、堺市に土砂災害警戒情報。", "大阪市"))
        assertFalse(JmaAlertRepository.mentionsMunicipality("北名古屋市に氾濫危険情報が発表。", "名古屋市"))

        // 政令指定都市・分割自治体の親自治体名認識（ただし隣接分割区域への誤爆は防止）
        assertTrue(JmaAlertRepository.mentionsMunicipality("横浜市に土砂災害警戒情報が発表されました。", "横浜市北部"))
        assertFalse(JmaAlertRepository.mentionsMunicipality("横浜市南部に土砂災害警戒情報が発表されました。", "横浜市北部"))
        assertTrue(JmaAlertRepository.mentionsMunicipality("静岡市葵区に土砂災害警戒情報が発表されました。", "静岡市北部"))
        assertFalse(JmaAlertRepository.mentionsMunicipality("静岡市南部に土砂災害警戒情報が発表されました。", "静岡市北部"))
        assertFalse(JmaAlertRepository.mentionsMunicipality("神戸市北区に土砂災害警戒情報が発表されました。", "神戸市中央区"))
    }

    @Test
    fun headlineScoping_handlesBroadTokensParentCitiesAndSafeFallback() {
        val shinjuku = JmaMunicipalityResolver.findByCode("1310400")!! // 東京地方 / ２３区西部
        val hachioji = JmaMunicipalityResolver.findByCode("1320100")!! // 東京地方 / 多摩南部
        val oshima = JmaMunicipalityResolver.findByCode("1336100")!!   // 伊豆諸島北部
        val yokohamaNorth = JmaMunicipalityResolver.findByCode("1410011")!! // 東部 / 横浜・川崎
        val kawasaki = JmaMunicipalityResolver.findByCode("1413000")!!      // 東部 / 横浜・川崎
        val hirakata = JmaMunicipalityResolver.findByCode("2721000")!!      // 大阪府 / 東部大阪
        val sapporo = JmaMunicipalityResolver.findByCode("0110000")!!       // 石狩地方 / 石狩中部

        // 1. 「東京２３区」は23区内（新宿区）にのみ残し、多摩（八王子市）・島嶼部（大島町）からは除外
        val tokyo23Headline = "東京２３区では、強風に注意してください。"
        assertNotNull(JmaAlertRepository.scopeHeadlineForMunicipality(tokyo23Headline, shinjuku))
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(tokyo23Headline, hachioji))
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(tokyo23Headline, oshima))

        // 2. 広域トークン（「県内」「都内」「府内」「道内」「全域」「全般」「広い範囲」）を正しく保持
        val kenWide = "県内の広い範囲では、急な強い雨や落雷に注意してください。"
        assertEquals(kenWide, JmaAlertRepository.scopeHeadlineForMunicipality(kenWide, yokohamaNorth))

        val tokyoWide = "都内全域では、強風に注意してください。"
        assertEquals(tokyoWide, JmaAlertRepository.scopeHeadlineForMunicipality(tokyoWide, shinjuku))
        assertEquals(tokyoWide, JmaAlertRepository.scopeHeadlineForMunicipality(tokyoWide, oshima))

        val fuWide = "府内では、突風に注意してください。"
        assertEquals(fuWide, JmaAlertRepository.scopeHeadlineForMunicipality(fuWide, hirakata))

        val doWide = "道内全般では、暴風雪に警戒してください。"
        assertEquals(doWide, JmaAlertRepository.scopeHeadlineForMunicipality(doWide, sapporo))

        // 3. 分割自治体の親市名（「横浜市」）は横浜市北部に残し、隣接の川崎市には出さない
        val yokohamaHeadline = "横浜市では、強風や高波に注意してください。"
        assertEquals(yokohamaHeadline, JmaAlertRepository.scopeHeadlineForMunicipality(yokohamaHeadline, yokohamaNorth))
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(yokohamaHeadline, kawasaki))

        // 4. 未知の言い回し（「沿岸の海上や山沿いでは…」等）は安全のため元の見出し文へフォールバック
        val unrecognized = "沿岸の海上や山沿いでは、突風や急な強い雨に注意してください。"
        assertEquals(unrecognized, JmaAlertRepository.scopeHeadlineForMunicipality(unrecognized, shinjuku))

        val mixedUnknown = "伊豆諸島南部では、強風に注意してください。山沿いでは、落雷に注意してください。"
        assertEquals(mixedUnknown, JmaAlertRepository.scopeHeadlineForMunicipality(mixedUnknown, shinjuku))
    }

    @Test
    fun headlineScoping_handlesMiddotAreasIppoClausesQualifiedWideScopeAndDesignatedCityWards() {
        val kofu = JmaMunicipalityResolver.findByCode("1920100")!!          // 中・西部 / 中北地域
        val fujiyoshida = JmaMunicipalityResolver.findByCode("1920200")!!   // 東部・富士五湖 / 富士五湖
        val hagi = JmaMunicipalityResolver.findByCode("3520400")!!          // 北部 / 萩・美祢
        val shinjuku = JmaMunicipalityResolver.findByCode("1310400")!!      // 東京地方 / ２３区西部
        val oshima = JmaMunicipalityResolver.findByCode("1336100")!!        // 伊豆諸島北部 / 大島
        val hachioji = JmaMunicipalityResolver.findByCode("1320100")!!      // 東京地方 / 多摩南部
        val higashiosaka = JmaMunicipalityResolver.findByCode("2722700")!!  // 大阪府 / 東部大阪
        val shizuokaNorth = JmaMunicipalityResolver.findByCode("2210002")!! // 中部 / 中部北
        val hamamatsuNorth = JmaMunicipalityResolver.findByCode("2213002")!! // 西部 / 遠州北
        val yokohamaSouth = JmaMunicipalityResolver.findByCode("1410012")!! // 東部 / 横浜・川崎
        val kobeChuo = JmaMunicipalityResolver.findByCode("2811000")!!      // 南部 / 阪神

        // 1. 「・」を含む公式 class10 / class15 名を分割前に正確に一致させる（かつ他区域には漏らさない）
        val yamanashiMiddot = "中・西部では、強風に注意してください。"
        assertEquals(yamanashiMiddot, JmaAlertRepository.scopeHeadlineForMunicipality(yamanashiMiddot, kofu))
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(yamanashiMiddot, fujiyoshida))

        val yamaguchiMiddot = "萩・美祢では、強風に注意してください。"
        assertEquals(yamaguchiMiddot, JmaAlertRepository.scopeHeadlineForMunicipality(yamaguchiMiddot, hagi))

        // 2. 「一方、」で連結された単一文内の後続「では」節を正しく保持する
        val ippoCompound = "伊豆諸島北部では、強風や高波に注意し、一方、２３区西部では、濃霧に注意してください。"
        assertEquals(
            "２３区西部では、濃霧に注意してください。",
            JmaAlertRepository.scopeHeadlineForMunicipality(ippoCompound, shinjuku)
        )
        assertEquals(
            "伊豆諸島北部では、強風や高波に注意し。",
            JmaAlertRepository.scopeHeadlineForMunicipality(ippoCompound, oshima)
        )
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(ippoCompound, hachioji))

        // 3. 特定地域に修飾された「〜の広い範囲」は他地域へ漏洩させない
        val izuWide = "伊豆諸島の広い範囲では、強風に注意してください。"
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(izuWide, shinjuku))
        assertEquals(izuWide, JmaAlertRepository.scopeHeadlineForMunicipality(izuWide, oshima))

        val osakaCityWide = "大阪市の広い範囲では、大雨に警戒してください。"
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(osakaCityWide, higashiosaka))

        // 4. 分割自治体の行政区表記（「静岡市葵区」「横浜市中区」）を保持しつつ、他市や別区には漏洩させない
        val shizuokaWard = "静岡市葵区では、土砂災害に警戒してください。"
        assertEquals(shizuokaWard, JmaAlertRepository.scopeHeadlineForMunicipality(shizuokaWard, shizuokaNorth))
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(shizuokaWard, hamamatsuNorth))

        val yokohamaWard = "横浜市中区では、強風に注意してください。"
        assertEquals(yokohamaWard, JmaAlertRepository.scopeHeadlineForMunicipality(yokohamaWard, yokohamaSouth))

        val kobeOtherWard = "神戸市北区では、土砂災害に警戒してください。"
        assertNull(JmaAlertRepository.scopeHeadlineForMunicipality(kobeOtherWard, kobeChuo))
    }
}
