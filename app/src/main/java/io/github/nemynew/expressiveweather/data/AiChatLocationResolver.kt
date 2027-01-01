package io.github.nemynew.expressiveweather.data

import android.content.Context
import io.github.nemynew.expressiveweather.data.local.WeatherDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.abs

/**
 * AI チャットの質問文から「現在表示中とは別の場所」を検出し、
 * 保存済み都市・オフライン主要都市辞書・オンラインジオコーディング（Open-Meteo / Android Geocoder）で解決するリゾルバー。
 */
object AiChatLocationResolver {

    private val NON_PLACE_STOPWORDS = setOf(
        // 日本語の時間・気象・一般語
        "今日", "きょう", "明日", "あした", "あす", "明後日", "あさって",
        "昨日", "きのう", "今週", "来週", "週末", "平日", "毎日",
        "今朝", "午前", "午後", "夕方", "今夜", "今晩", "夜間", "日中", "朝晩", "朝", "昼", "夜", "今", "現在",
        "ここ", "こちら", "地元", "現在地", "近所", "周辺", "屋外", "屋内", "外出", "洗濯", "服装", "傘",
        "天気", "気温", "体感", "湿度", "気圧", "風", "風速", "突風", "雨", "雪", "雷", "霧", "晴れ", "曇り",
        "紫外線", "日照", "日の出", "日の入", "空気", "空気質", "大気質", "警報", "注意報", "予報", "降水", "降水確率",
        "それ", "これ", "あれ", "どこ", "いつ", "何時", "どれ", "どっち", "どちら",
        // 英語・多言語の時間・一般語
        "today", "tomorrow", "yesterday", "tonight", "morning", "afternoon", "evening", "night",
        "week", "weekend", "this week", "next week", "now", "current", "currently", "here", "there",
        "local", "home", "outside", "indoor", "weather", "forecast", "temperature", "temp", "rain",
        "snow", "wind", "humidity", "pressure", "uv", "aqi", "air", "air quality", "alerts", "alert",
        "umbrella", "laundry", "outfit", "clothes", "wear", "clothing", "sunrise", "sunset",
        "my area", "my city", "this area", "the area", "the city", "my location",
        "오늘", "내일", "어제", "이번 주", "주말", "지금", "여기", "날씨",
        "今天", "明天", "昨天", "这周", "這週", "周末", "週末", "现在", "現在", "这里", "這裡", "天气", "天氣"
    )

    private val JP_LEADING_NOISE = Regex(
        "^(?:じゃあ|では|あと|ちなみに|ところで|もし|明日の|今日の|明後日の|今週の|週末の|来週の|今の|現在の|午後の|今夜の|明日は|今日は|週末は|今週は|来週は|それと|また)+"
    )

    private val EN_TRAILING_NOISE = Regex(
        "(?i)(?:\\s+(?:today|tomorrow|tonight|yesterday|now|right now|this week|next week|this weekend|weather|forecast|temperature|temp|rain|snow|wind))+$"
    )

    /**
     * 2地点が実質的に同一の都市・エリアかを判定する（約 15km 以内または同名の正規化一致）。
     */
    internal fun isSameLocation(a: City, b: City): Boolean {
        if (a.id.isNotBlank() && a.id == b.id) return true
        val latDiff = abs(a.latitude - b.latitude)
        val lonDiff = abs(a.longitude - b.longitude)
        if (latDiff < 0.14 && lonDiff < 0.14) return true
        val aJa = stripJapaneseAdminSuffix(a.name).lowercase(Locale.ROOT)
        val bJa = stripJapaneseAdminSuffix(b.name).lowercase(Locale.ROOT)
        if (aJa.length >= 2 && aJa == bJa) return true
        val aEn = a.nameEn.trim().lowercase(Locale.ROOT)
        val bEn = b.nameEn.trim().lowercase(Locale.ROOT)
        if (aEn.length >= 2 && aEn == bEn) return true
        return false
    }

    internal fun stripJapaneseAdminSuffix(name: String): String {
        val trimmed = name.trim()
        return if (trimmed.length >= 3 && trimmed.last() in charArrayOf('都', '道', '府', '県', '市', '区', '町', '村')) {
            trimmed.dropLast(1)
        } else {
            trimmed
        }
    }

    /**
     * 質問文が保存済み都市に言及しているか高速判定する。
     */
    internal fun findMentionedSavedCities(
        userMessage: String,
        currentCity: City,
        savedCities: List<City>,
        language: AppLanguage
    ): List<City> {
        val raw = userMessage.trim()
        val lower = raw.lowercase(Locale.ROOT)
        val result = mutableListOf<City>()
        for (city in savedCities) {
            if (isSameLocation(city, currentCity)) continue
            val terms = buildList {
                add(city.name)
                add(city.nameEn)
                add(city.localizedName(language))
                add(stripJapaneseAdminSuffix(city.name))
            }.map { it.trim() }.filter { it.length >= 2 }.distinct()

            val hit = terms.any { term ->
                val isAscii = term.all { it.code <= 0x7F }
                if (isAscii) {
                    term.length >= 3 && Regex("\\b${Regex.escape(term.lowercase(Locale.ROOT))}\\b").containsMatchIn(lower)
                } else {
                    raw.contains(term)
                }
            }
            if (hit) {
                result.add(city)
            }
        }
        return result
    }

    /**
     * オフライン辞書に載っていない地名（箱根・軽井沢・立川市・Reykjavik 等）を
     * 自然文パターンから候補抽出する。
     */
    internal fun extractUnmatchedPlaceCandidates(userMessage: String): List<String> {
        val raw = userMessage.trim()
        if (raw.length < 2) return emptyList()
        val candidates = LinkedHashSet<String>()

        fun addIfValid(rawCandidate: String) {
            val cleaned = rawCandidate
                .trim()
                .trim('「', '」', '"', '\'', '(', ')', '（', '）', '、', '。', ',', '.', '?', '？', '!', '！')
                .replace(JP_LEADING_NOISE, "")
                .replace(EN_TRAILING_NOISE, "")
                .trim()
            if (cleaned.length < 2 || cleaned.length > 28) return
            val lower = cleaned.lowercase(Locale.ROOT)
            if (lower in NON_PLACE_STOPWORDS || cleaned in NON_PLACE_STOPWORDS) return
            // 数字・記号のみは除外
            if (cleaned.all { it.isDigit() || !it.isLetterOrDigit() }) return
            candidates.add(cleaned)
        }

        // 1. 日本語: 自治体サフィックス明記（例: 「立川市」「箱根町」「軽井沢町」「新宿区」「長野県」）
        val jpAdminRegex = Regex("([\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}]{2,8}[都道府県市区町村])")
        jpAdminRegex.findAll(raw).forEach { m -> addIfValid(m.groupValues[1]) }

        // 2. 日本語: 「〇〇の天気 / 気温 / 雨 / 予報 / 明日 / 週末…」
        val jpNoWeatherRegex = Regex(
            "([\\p{IsHan}\\p{IsKatakana}A-Za-z][\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}A-Za-z・ー\\s]{1,14}?)の(?:天気|気温|最高|最低|雨|雪|風|予報|降水|台風|湿度|紫外線|空気|大気|警報|明日|あした|今日|きょう|今週|週末|来週)"
        )
        jpNoWeatherRegex.findAll(raw).forEach { m -> addIfValid(m.groupValues[1]) }

        // 3. 日本語: 「〇〇は雨 / 晴れ / 曇り / 寒い / 暑い / どう / 何度…」「〇〇って…」
        val jpWaPredicateRegex = Regex(
            "([\\p{IsHan}\\p{IsKatakana}A-Za-z][\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}A-Za-z・ー]{1,12}?)(?:は|って)(?:天気|雨|雪|晴れ|曇り|寒い|暑い|暖かい|涼しい|どう|どんな|何度|何℃|降)"
        )
        jpWaPredicateRegex.findAll(raw).forEach { m -> addIfValid(m.groupValues[1]) }

        // 4. 日本語: 「〇〇に行く / へ行く / 旅行 / 出張 / 観光」
        val jpTravelRegex = Regex(
            "([\\p{IsHan}\\p{IsKatakana}A-Za-z][\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}A-Za-z・ー]{1,12}?)(?:に行く|へ行く|に旅行|へ旅行|旅行|出張|観光)"
        )
        jpTravelRegex.findAll(raw).forEach { m -> addIfValid(m.groupValues[1]) }

        // 5. 英語・欧州系: "weather in London", "forecast for New York", "rain at Seattle"
        val enPrepRegex = Regex(
            "(?i)\\b(?:in|for|at|around|about)\\s+([A-Za-z][A-Za-z\\-']+(?:\\s+[A-Za-z][A-Za-z\\-']+){0,2}?)(?=\\s*(?:\\?|!|\\.|,|\\btoday\\b|\\btomorrow\\b|\\btonight\\b|\\bthis\\b|\\bnext\\b|\\bnow\\b|\\bright\\b|\\bweather\\b|\\bforecast\\b|\\brain\\b|\\bsnow\\b|\\bwind\\b|\\btemp\\b|$))"
        )
        enPrepRegex.findAll(raw).forEach { m -> addIfValid(m.groupValues[1]) }

        // 6. 英語: "London weather", "New York forecast"
        val enPrefixRegex = Regex(
            "(?i)(?:^|[,.!?]\\s*)([A-Za-z][A-Za-z\\-']+(?:\\s+[A-Za-z][A-Za-z\\-']+){0,2})\\s+(?:weather|forecast|temperature|rain|snow)\\b"
        )
        enPrefixRegex.findAll(raw).forEach { m -> addIfValid(m.groupValues[1]) }

        // 7. 韓国語: "부산 날씨", "제주도의 날씨"
        val koRegex = Regex("([가-힣]{2,10})(?:의)?\\s*(?:날씨|기온|비|눈|예보)")
        koRegex.findAll(raw).forEach { m -> addIfValid(m.groupValues[1]) }

        // 8. 中国語: "上海的天气", "台北天氣"
        val zhRegex = Regex("([\\p{IsHan}]{2,8})(?:的)?(?:天气|天氣|气温|氣溫|预报|預報)")
        zhRegex.findAll(raw).forEach { m -> addIfValid(m.groupValues[1]) }

        return candidates.toList()
    }

    /**
     * ユーザーの質問に含まれる「現在地以外の都市」を最大 [maxLocations] 件まで解決する。
     */
    suspend fun resolveOtherLocations(
        context: Context,
        userMessage: String,
        currentCity: City,
        language: AppLanguage,
        maxLocations: Int = 2
    ): List<City> = withContext(Dispatchers.IO) {
        val resolved = mutableListOf<City>()

        fun addUniqueIfOther(city: City) {
            if (resolved.size >= maxLocations) return
            if (isSameLocation(city, currentCity)) return
            if (resolved.any { isSameLocation(it, city) }) return
            resolved.add(city)
        }

        // 1. ユーザーの保存済み都市から高速一致（0ms）
        val savedCities = try {
            WeatherDatabase.getInstance(context.applicationContext)
                .savedCityDao()
                .getAllSavedCitiesOnce()
                .map { it.toCity() }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            emptyList()
        }
        findMentionedSavedCities(userMessage, currentCity, savedCities, language)
            .forEach(::addUniqueIfOther)

        // 2. オフライン主要都市辞書（日本全国＋世界主要都市）から高速一致（0ms）
        if (resolved.size < maxLocations) {
            CitySearchEngine.findMentionedMasterCities(userMessage, language, maxResults = maxLocations + 1)
                .forEach(::addUniqueIfOther)
        }

        // 3. 辞書にない中小都市・観光地・海外都市をジオコーディング API でオンライン解決
        if (resolved.size < maxLocations) {
            val queries = extractUnmatchedPlaceCandidates(userMessage)
                .filterNot { q ->
                    val qLower = q.lowercase(Locale.ROOT)
                    resolved.any { c ->
                        c.name.contains(q) || c.nameEn.equals(qLower, ignoreCase = true)
                    } || currentCity.name.contains(q) || currentCity.nameEn.equals(qLower, ignoreCase = true)
                }

            for (query in queries) {
                if (resolved.size >= maxLocations) break
                val found = try {
                    withTimeoutOrNull(4_500L) {
                        CitySearchEngine.search(query, language, context.applicationContext)
                    }.orEmpty()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    emptyList()
                }
                found.firstOrNull { !isSameLocation(it, currentCity) }?.let(::addUniqueIfOther)
            }
        }

        resolved
    }
}
