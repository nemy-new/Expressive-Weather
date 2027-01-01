package io.github.nemynew.expressiveweather.data

import android.content.Context
import android.util.Log
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class JmaMunicipality(
    val code: String, // 7桁 JMA コード (例: "1310100")
    val jisCode: String, // 6桁 JIS 地方公共団体コード (例: "131016")
    val name: String, // 市区町村名 (例: "千代田区", "札幌市")
    val kana: String, // かな (例: "ちよだく")
    val officeCode: String, // 気象庁オフィスコード (例: "130000")
    val officeName: String, // オフィス名 (例: "東京都")
    val prefName: String, // 都道府県名 (例: "東京都")
    val enName: String = "", // 気象庁公式英語名 (例: "Chiyoda City")
    val class10Code: String = "", // 一次細分区域コード (例: "130010")
    val class10Name: String = "", // 一次細分区域名 (例: "東京地方")
    val class15Code: String = "", // 二次細分区域コード (例: "130011")
    val class15Name: String = "", // 二次細分区域名 (例: "２３区西部")
    val latitude: Double = Double.NaN, // 気象庁 xy.json 公式重心緯度
    val longitude: Double = Double.NaN // 気象庁 xy.json 公式重心経度
) {
    val hasCoordinates: Boolean
        get() = latitude.isFinite() && longitude.isFinite() && !(latitude == 0.0 && longitude == 0.0)
}

/**
 * 日本全国1,805市区町村（気象庁 class20s）のコード・管区気象台オフィス・一次/二次細分区域・座標の高速リゾルバー
 */
object JmaMunicipalityResolver {
    private const val TAG = "JmaMuniResolver"
    private const val MAX_NAME_MATCH_DISTANCE_KM = 120.0
    private const val MAX_SUBSTRING_MATCH_DISTANCE_KM = 80.0

    @Volatile
    private var initialized = false
    private val lock = Any()
    private val codeMap = HashMap<String, JmaMunicipality>(2048)
    private val jisMap = HashMap<String, MutableList<JmaMunicipality>>(2048)
    private val nameMap = HashMap<String, MutableList<JmaMunicipality>>(2048)
    private val baseCityMap = HashMap<String, MutableList<JmaMunicipality>>(256)
    private val enNameMap = HashMap<String, MutableList<JmaMunicipality>>(4096)
    private val allList = ArrayList<JmaMunicipality>(2048)

    private val PREFECTURE_PREFIXES = listOf(
        "北海道", "青森県", "岩手県", "宮城県", "秋田県", "山形県", "福島県",
        "茨城県", "栃木県", "群馬県", "埼玉県", "千葉県", "東京都", "神奈川県",
        "新潟県", "富山県", "石川県", "福井県", "山梨県", "長野県", "岐阜県",
        "静岡県", "愛知県", "三重県", "滋賀県", "京都府", "大阪府", "兵庫県",
        "奈良県", "和歌山県", "鳥取県", "島根県", "岡山県", "広島県", "山口県",
        "徳島県", "香川県", "愛媛県", "高知県", "福岡県", "佐賀県", "長崎県",
        "熊本県", "大分県", "宮崎県", "鹿児島県", "沖縄県"
    )

    private val NON_ADMIN_COUNTRY_NAMES = setOf(
        "日本", "japan", "jp", "일본", "japón", "japon", "japão", "япония", "nhật bản", "giappone"
    )

    fun isInitialized(): Boolean = initialized

    fun init(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            try {
                val assetManager = context.applicationContext.assets
                val inputStream = assetManager.open("jma_municipalities.json")
                val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
                val jsonString = reader.use { it.readText() }
                loadFromJsonLocked(jsonString)
                Log.d(TAG, "Initialized ${allList.size} municipalities successfully.")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load jma_municipalities.json: ${e.message}", e)
            }
        }
    }

    /**
     * JSON 文字列から自治体マスタを読み込む（単体テスト・オフライン初期化兼用）
     */
    fun loadFromJson(jsonString: String) {
        synchronized(lock) {
            loadFromJsonLocked(jsonString)
        }
    }

    private fun loadFromJsonLocked(jsonString: String) {
        val array = Json.parseToJsonElement(jsonString).jsonArray

        codeMap.clear()
        jisMap.clear()
        nameMap.clear()
        baseCityMap.clear()
        enNameMap.clear()
        allList.clear()

        for (element in array) {
            val obj = element.jsonObject
            val code = obj["code"]?.jsonPrimitive?.content ?: continue
            val name = obj["name"]?.jsonPrimitive?.content ?: continue
            val kana = obj["kana"]?.jsonPrimitive?.content.orEmpty()
            val officeCode = obj["officeCode"]?.jsonPrimitive?.content ?: continue
            val officeName = obj["officeName"]?.jsonPrimitive?.content.orEmpty()
            val prefName = obj["prefName"]?.jsonPrimitive?.content.orEmpty()
            val enName = obj["enName"]?.jsonPrimitive?.content.orEmpty()
            val class10Code = obj["class10Code"]?.jsonPrimitive?.content.orEmpty()
            val class10Name = obj["class10Name"]?.jsonPrimitive?.content.orEmpty()
            val class15Code = obj["class15Code"]?.jsonPrimitive?.content.orEmpty()
            val class15Name = obj["class15Name"]?.jsonPrimitive?.content.orEmpty()
            val lat = obj["lat"]?.jsonPrimitive?.doubleOrNull ?: Double.NaN
            val lon = obj["lon"]?.jsonPrimitive?.doubleOrNull ?: Double.NaN
            val jisCode = if (code.length >= 6) code.substring(0, 6) else code

            val item = JmaMunicipality(
                code = code,
                jisCode = jisCode,
                name = name,
                kana = kana,
                officeCode = officeCode,
                officeName = officeName,
                prefName = prefName,
                enName = enName,
                class10Code = class10Code,
                class10Name = class10Name,
                class15Code = class15Code,
                class15Name = class15Name,
                latitude = lat,
                longitude = lon
            )
            codeMap[code] = item
            if (jisCode.length == 6) {
                jisMap.getOrPut(jisCode) { mutableListOf() }.add(item)
            }
            val normName = normalizeJa(name)
            nameMap.getOrPut(normName) { mutableListOf() }.add(item)

            // 分割自治体・政令指定都市の親市区町村名を登録
            // 例: "横浜市北部" -> "横浜市", "静岡市南部" -> "静岡市", "神戸市中央区" -> "神戸市", "日光市今市" -> "日光市"
            extractBaseMunicipalityName(normName)?.let { baseName ->
                if (baseName != normName) {
                    baseCityMap.getOrPut(baseName) { mutableListOf() }.add(item)
                }
            }

            if (enName.isNotBlank()) {
                for (key in buildEnglishIndexKeys(enName)) {
                    enNameMap.getOrPut(key) { mutableListOf() }.add(item)
                }
            }

            allList.add(item)
        }
        initialized = allList.isNotEmpty()
    }

    fun findByCode(code: String): JmaMunicipality? {
        synchronized(lock) {
            return codeMap[code] ?: jisMap[code]?.firstOrNull()
        }
    }

    /**
     * 指定座標から最寄りの気象庁 class20 自治体を返す（座標情報が読み込まれている場合）
     */
    fun findNearestByCoordinates(
        latitude: Double,
        longitude: Double,
        officeCode: String = ""
    ): JmaMunicipality? {
        if (!isValidCoordinate(latitude, longitude)) return null
        synchronized(lock) {
            val pool = if (officeCode.isNotBlank()) {
                val filtered = allList.filter { it.officeCode == officeCode && it.hasCoordinates }
                if (filtered.isNotEmpty()) filtered else allList.filter { it.hasCoordinates }
            } else {
                allList.filter { it.hasCoordinates }
            }
            return pool.minByOrNull { approxDistanceKm(it.latitude, it.longitude, latitude, longitude) }
        }
    }

    fun resolve(
        cityName: String,
        adminArea: String = "",
        officeCode: String = "",
        latitude: Double = Double.NaN,
        longitude: Double = Double.NaN,
        englishName: String = ""
    ): JmaMunicipality? {
        val rawCity = cityName.trim()
        val rawEn = englishName.trim()
        if (rawCity.isBlank() && rawEn.isBlank()) return null

        val hasCoord = isValidCoordinate(latitude, longitude)
        val (extractedPref, strippedCity) = extractPrefecturePrefix(rawCity)
        val sanitizedAdmin = sanitizeAdminArea(adminArea).ifBlank { extractedPref }
        val normalizedFull = normalizeJa(strippedCity)
        val compactFull = normalizedFull.replace(" ", "")

        synchronized(lock) {
            if (allList.isEmpty()) return null

            // 1. 日本語自治体名の完全一致（スペース除去後も含む: 例 "神戸市 中央区" -> "神戸市中央区"）
            val exactCandidates = nameMap[normalizedFull] ?: nameMap[compactFull]
            if (exactCandidates != null) {
                pickBestCandidate(
                    candidates = exactCandidates,
                    prefHint = sanitizedAdmin,
                    officeHint = officeCode,
                    latitude = latitude,
                    longitude = longitude,
                    maxDistanceKm = MAX_NAME_MATCH_DISTANCE_KM
                )?.let { return it }
            }

            // 2. 「市区町村 + 空白/付属文字 + 区/町名」形式（例: "横浜市 港北区", "相模原市 中央区", "静岡市 葵区", "大阪市 中央区", "渋谷区 神南"）
            //    先頭自治体トークンを抽出し、単独自治体または分割自治体の最寄りエリアへ安全に解決する
            //    （※ "相模原市 中央区" の "中央区" が東京都中央区へ誤爆する事故を根本防止）
            val headMuni = extractLeadingMunicipalityToken(normalizedFull)
            if (headMuni != null) {
                nameMap[headMuni]?.let { candidates ->
                    pickBestCandidate(
                        candidates = candidates,
                        prefHint = sanitizedAdmin,
                        officeHint = officeCode,
                        latitude = latitude,
                        longitude = longitude,
                        maxDistanceKm = MAX_NAME_MATCH_DISTANCE_KM
                    )?.let { return it }
                }
                baseCityMap[headMuni]?.let { splitCandidates ->
                    pickBestCandidate(
                        candidates = splitCandidates,
                        prefHint = sanitizedAdmin,
                        officeHint = officeCode,
                        latitude = latitude,
                        longitude = longitude,
                        maxDistanceKm = MAX_NAME_MATCH_DISTANCE_KM
                    )?.let { return it }
                }
            }

            // 3. 分割自治体の親市町村名一致（例: "横浜市", "静岡市", "仙台市", "相模原市", "神戸市", "日光市", "対馬市"）
            baseCityMap[compactFull]?.let { splitCandidates ->
                pickBestCandidate(
                    candidates = splitCandidates,
                    prefHint = sanitizedAdmin,
                    officeHint = officeCode,
                    latitude = latitude,
                    longitude = longitude,
                    maxDistanceKm = MAX_NAME_MATCH_DISTANCE_KM
                )?.let { return it }
            }

            // 4. 気象庁公式英語名（enName）マッチング（例: "Shinjuku City", "Ichikawa", "Katsuura", "Kobe City Chuo Ward"）
            val englishQueries = buildList {
                if (rawEn.isNotBlank()) addAll(buildEnglishQueryKeys(rawEn))
                if (rawCity.isNotBlank() && rawCity.any { it in 'A'..'Z' || it in 'a'..'z' }) {
                    addAll(buildEnglishQueryKeys(rawCity))
                }
            }.distinct()
            for (enKey in englishQueries) {
                enNameMap[enKey]?.let { candidates ->
                    pickBestCandidate(
                        candidates = candidates,
                        prefHint = sanitizedAdmin,
                        officeHint = officeCode,
                        latitude = latitude,
                        longitude = longitude,
                        maxDistanceKm = MAX_NAME_MATCH_DISTANCE_KM
                    )?.let { return it }
                }
            }

            // 5. 日本語部分一致（ただし単一区名・県名のみの誤爆を防ぐため距離ガードと文字長チェックを厳格適用）
            //    都道府県名そのもの（例: "東京都", "神奈川県"）は自治体名ではないため座標フォールバックへ委ねる
            val isBarePrefecture = PREFECTURE_PREFIXES.any { it == compactFull || it.dropLast(1) == compactFull }
            if (!isBarePrefecture && compactFull.length >= 2 && containsJapaneseScript(compactFull)) {
                val substringMatches = allList.filter { item ->
                    val normItem = normalizeJa(item.name)
                    val matched = compactFull.contains(normItem) ||
                        (compactFull.length >= 3 && normItem.contains(compactFull))
                    if (!matched) return@filter false
                    // 座標が有効なら距離ガードを強制し、遠隔都道府県の同名部分一致を完全遮断
                    if (hasCoord && item.hasCoordinates) {
                        approxDistanceKm(item.latitude, item.longitude, latitude, longitude) <= MAX_SUBSTRING_MATCH_DISTANCE_KM
                    } else {
                        true
                    }
                }
                if (substringMatches.isNotEmpty()) {
                    val best = substringMatches.minWithOrNull(
                        compareBy<JmaMunicipality>(
                            { !matchesPrefOrOffice(it, sanitizedAdmin, officeCode) },
                            { -it.name.length },
                            {
                                if (hasCoord && it.hasCoordinates) {
                                    approxDistanceKm(it.latitude, it.longitude, latitude, longitude)
                                } else {
                                    Double.MAX_VALUE
                                }
                            }
                        )
                    )
                    if (best != null) return best
                }
            }

            return null
        }
    }

    fun resolveFromLocation(
        latitude: Double,
        longitude: Double,
        cityName: String,
        adminArea: String = "",
        englishName: String = ""
    ): JmaMunicipality {
        // 1. まず座標＋地名（日本語・英語）で全1,805自治体から直接解決（県境のオフィス誤爆を回避）
        val directMatch = resolve(
            cityName = cityName,
            adminArea = adminArea,
            officeCode = "",
            latitude = latitude,
            longitude = longitude,
            englishName = englishName
        )
        if (directMatch != null) return directMatch

        // 2. 地名で一致しない場合（"東京都"・"現在地"・未登録小字名等）は、公式重心座標から全国最寄り自治体を選択
        findNearestByCoordinates(latitude, longitude)?.let { return it }

        // 3. 座標情報が利用不可な場合のレガシーフォールバック
        val areaInfo = JmaAreaResolver.resolveLegacy(latitude, longitude, cityName, adminArea)
        val officeMatch = resolve(
            cityName = cityName,
            adminArea = adminArea,
            officeCode = areaInfo.officeCode,
            latitude = latitude,
            longitude = longitude,
            englishName = englishName
        )
        if (officeMatch != null) return officeMatch

        synchronized(lock) {
            val officeMatches = allList.filter { it.officeCode == areaInfo.officeCode }
            if (officeMatches.isNotEmpty()) {
                return officeMatches.firstOrNull { it.name.endsWith("市") || it.name.endsWith("区") } ?: officeMatches[0]
            }

            return codeMap["1310100"] ?: JmaMunicipality(
                code = "1310100",
                jisCode = "131016",
                name = "千代田区",
                kana = "ちよだく",
                officeCode = "130000",
                officeName = "東京都",
                prefName = "東京都",
                enName = "Chiyoda City",
                class10Code = "130010",
                class10Name = "東京地方",
                class15Code = "130011",
                class15Name = "２３区西部",
                latitude = 35.6886,
                longitude = 139.75
            )
        }
    }

    private fun pickBestCandidate(
        candidates: List<JmaMunicipality>,
        prefHint: String,
        officeHint: String,
        latitude: Double,
        longitude: Double,
        maxDistanceKm: Double
    ): JmaMunicipality? {
        if (candidates.isEmpty()) return null
        val hasCoord = isValidCoordinate(latitude, longitude)

        val withinDistance = if (hasCoord) {
            candidates.filter { !it.hasCoordinates || approxDistanceKm(it.latitude, it.longitude, latitude, longitude) <= maxDistanceKm }
        } else {
            candidates
        }
        if (withinDistance.isEmpty()) return null
        if (withinDistance.size == 1) return withinDistance[0]

        val prefMatches = if (prefHint.isNotBlank()) {
            withinDistance.filter { matchesPrefecture(it, prefHint) }
        } else {
            emptyList()
        }
        val officeMatches = if (officeHint.isNotBlank()) {
            withinDistance.filter { it.officeCode == officeHint }
        } else {
            emptyList()
        }
        val pool = when {
            prefMatches.isNotEmpty() -> prefMatches
            officeMatches.isNotEmpty() -> officeMatches
            else -> withinDistance
        }

        if (hasCoord) {
            pool.minByOrNull {
                if (it.hasCoordinates) approxDistanceKm(it.latitude, it.longitude, latitude, longitude)
                else Double.MAX_VALUE
            }?.let { return it }
        }
        return pool.first()
    }

    private fun matchesPrefecture(item: JmaMunicipality, prefHint: String): Boolean {
        if (prefHint.isBlank()) return false
        val p = prefHint.trim()
        return item.prefName.isNotBlank() && (
            item.prefName.contains(p) ||
                p.contains(item.prefName) ||
                p.contains(item.prefName.removeSuffix("都").removeSuffix("府").removeSuffix("県"))
            )
    }

    private fun matchesPrefOrOffice(item: JmaMunicipality, prefHint: String, officeHint: String): Boolean {
        val prefOk = prefHint.isBlank() || matchesPrefecture(item, prefHint)
        val officeOk = officeHint.isBlank() || item.officeCode == officeHint
        return (prefHint.isNotBlank() || officeHint.isNotBlank()) && prefOk && officeOk
    }

    private fun sanitizeAdminArea(adminArea: String): String {
        val trimmed = adminArea.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.lowercase(Locale.ROOT) in NON_ADMIN_COUNTRY_NAMES) return ""
        // "日本 千葉県" や "Japan Hokkaido" から国名プレフィックスを除去
        var cleaned = trimmed
        for (prefix in listOf("日本 ", "日本　", "Japan ", "일본 ", "Japón ", "Japon ", "Japão ", "Япония ", "Nhật Bản ", "Giappone ")) {
            if (cleaned.startsWith(prefix, ignoreCase = true)) {
                cleaned = cleaned.substring(prefix.length).trim()
                break
            }
        }
        return if (cleaned.lowercase(Locale.ROOT) in NON_ADMIN_COUNTRY_NAMES) "" else cleaned
    }

    private fun extractPrefecturePrefix(raw: String): Pair<String, String> {
        val normalizedSpace = raw.replace("　", " ").trim()
        for (pref in PREFECTURE_PREFIXES) {
            if (normalizedSpace.startsWith(pref) && normalizedSpace.length > pref.length) {
                val rest = normalizedSpace.substring(pref.length).trim()
                if (rest.isNotBlank()) return pref to rest
            }
        }
        return "" to normalizedSpace
    }

    private fun normalizeJa(raw: String): String {
        return raw.trim()
            .replace("　", " ")
            .replace(Regex("\\s+"), " ")
            .replace('ヶ', 'ケ')
            .replace('ヵ', 'ケ')
            .replace('檜', '桧')
            .replace('竈', '釜')
            .replace('鰺', '鯵')
            .replace('澤', '沢')
    }

    private fun extractBaseMunicipalityName(normName: String): String? {
        for (suffix in listOf('市', '町', '村')) {
            val idx = normName.indexOf(suffix)
            if (idx >= 1 && idx < normName.length - 1) {
                return normName.substring(0, idx + 1)
            }
        }
        return null
    }

    private fun extractLeadingMunicipalityToken(normName: String): String? {
        val tokens = normName.split(" ").filter { it.isNotBlank() }
        val first = tokens.firstOrNull() ?: return null
        if (tokens.size >= 2 && (first.endsWith("市") || first.endsWith("区") || first.endsWith("町") || first.endsWith("村"))) {
            return first
        }
        // スペース無しの「〇〇市△△区」形式（例: "横浜市中区", "静岡市葵区", "大阪市中央区"）
        val cityIdx = first.indexOf('市')
        if (cityIdx >= 1 && cityIdx < first.length - 1 && first.endsWith("区")) {
            return first.substring(0, cityIdx + 1)
        }
        return null
    }

    private fun buildEnglishIndexKeys(enName: String): List<String> {
        val base = normalizeEn(enName)
        if (base.isBlank()) return emptyList()
        val keys = linkedSetOf(base)
        // "Northern Yokohama City" -> "yokohama city", "yokohama"
        val strippedDir = base
            .removePrefix("northern ")
            .removePrefix("southern ")
            .removePrefix("eastern ")
            .removePrefix("western ")
            .removePrefix("central ")
            .trim()
        if (strippedDir.isNotBlank()) keys.add(strippedDir)

        for (candidate in keys.toList()) {
            for (suffix in listOf(" city", " town", " village", " ward")) {
                if (candidate.endsWith(suffix)) {
                    val trimmed = candidate.removeSuffix(suffix).trim()
                    if (trimmed.length >= 2) keys.add(trimmed)
                }
            }
        }
        return keys.toList()
    }

    private fun buildEnglishQueryKeys(raw: String): List<String> {
        val base = normalizeEn(raw)
        if (base.isBlank()) return emptyList()
        val keys = linkedSetOf(base)
        for (suffix in listOf(" city", " town", " village", " ward", "-shi", "-ku", "-cho", "-machi", "-mura", "-son")) {
            if (base.endsWith(suffix)) {
                val trimmed = base.removeSuffix(suffix).trim()
                if (trimmed.length >= 2) keys.add(trimmed)
            }
        }
        // "Chuo Ward, Kobe" -> "kobe city chuo ward", "kobe"
        if (base.contains(",")) {
            val parts = base.split(",").map { it.trim() }.filter { it.isNotBlank() }
            if (parts.size == 2) {
                keys.add("${parts[1]} ${parts[0]}")
                keys.add(parts[1])
            }
        }
        return keys.toList()
    }

    private fun normalizeEn(raw: String): String {
        return raw.trim()
            .lowercase(Locale.ROOT)
            .replace("ō", "o")
            .replace("ū", "u")
            .replace("ā", "a")
            .replace("ī", "i")
            .replace("ē", "e")
            .replace(Regex("\\s+"), " ")
    }

    private fun containsJapaneseScript(text: String): Boolean {
        return text.any { ch ->
            ch in '\u3040'..'\u30FF' || ch in '\u4E00'..'\u9FFF'
        }
    }

    private fun isValidCoordinate(latitude: Double, longitude: Double): Boolean {
        return latitude.isFinite() && longitude.isFinite() && !(latitude == 0.0 && longitude == 0.0)
    }

    internal fun approxDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2.0) * sin(dLon / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return r * c
    }
}
