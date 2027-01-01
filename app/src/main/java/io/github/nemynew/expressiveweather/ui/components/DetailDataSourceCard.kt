package io.github.nemynew.expressiveweather.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.NwsAlertRepository
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex

enum class DetailMetricType {
    WIND,
    UV,
    AIR_QUALITY,
    HUMIDITY,
    SUN_MOON,
    MOON,
    PRESSURE,
    VISIBILITY,
    PRECIPITATION,
    FEELS_LIKE
}

/**
 * 各詳細ページ最下部に設置する情報ソース検証・表示カード。
 * 観測地点（日本国内、米国、全世界）および対象気象項目に応じて
 * 実際に取得しているデータソース（気象庁アメダス、NOAA、Open-Meteo、CAMSなど）を正確に判定・表示する。
 *
 * Material 3 Expressive 準拠:
 * - 枠線（Border）は一切不使用
 * - トナルサーフェスと角丸（24dp）
 * - 全 11 言語（AppLanguage 全エントリ）完全対応
 */
@Composable
fun DetailDataSourceCard(
    metricType: DetailMetricType,
    weather: WeatherData?,
    city: City,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    // 観測地・実データソース判定
    val isJapan = city.country.contains("日本") ||
            city.country.contains("일본") ||
            city.country.equals("Japan", ignoreCase = true) ||
            city.country.equals("Japón", ignoreCase = true) ||
            city.country.equals("Japon", ignoreCase = true) ||
            city.country.equals("Japão", ignoreCase = true) ||
            city.country.equals("Япония", ignoreCase = true) ||
            city.country.equals("Nhật Bản", ignoreCase = true) ||
            city.country.equals("Giappone", ignoreCase = true) ||
            weather?.jmaOverviewText != null ||
            (city.latitude in 20.0..46.0 && city.longitude in 122.0..154.0)
    val isUs = !isJapan && NwsAlertRepository.isUnitedStates(city)
    val rawSource = weather?.dataSourceName.orEmpty()
    val hasOpenMeteo = rawSource.contains("Open-Meteo", ignoreCase = true)
    val hasJma = rawSource.contains("気象庁") || Regex("(?<![A-Za-z0-9_])JMA(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE).containsMatchIn(rawSource)
    val usesOpenMeteoFallbackInJapan = isJapan && hasOpenMeteo && !hasJma

    val sourceTitle: String
    val sourceSubtitle: String
    val sourceDetail: String

    when (metricType) {
        DetailMetricType.WIND -> {
            sourceTitle = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> if (hasOpenMeteo) "気象庁 (JMA) アメダス実測 ＆ Open-Meteo 補完" else "気象庁 (JMA) アメダス実測 ＆ アプリ内補完"
                    AppLanguage.KOREAN -> if (hasOpenMeteo) "일본 기상청 (JMA) AMeDAS 실측 및 Open-Meteo 보완" else "일본 기상청 (JMA) AMeDAS 실측 및 앱 내 보간"
                    AppLanguage.SIMPLIFIED_CHINESE -> if (hasOpenMeteo) "日本气象厅 (JMA) AMeDAS实测与 Open-Meteo 补充" else "日本气象厅 (JMA) AMeDAS实测与应用内插值"
                    AppLanguage.TRADITIONAL_CHINESE -> if (hasOpenMeteo) "日本氣象廳 (JMA) AMeDAS實測與 Open-Meteo 補充" else "日本氣象廳 (JMA) AMeDAS實測與應用內插值"
                    AppLanguage.SPANISH -> if (hasOpenMeteo) "JMA AMeDAS y complemento Open-Meteo" else "JMA AMeDAS e interpolación en la app"
                    AppLanguage.FRENCH -> if (hasOpenMeteo) "JMA AMeDAS et complément Open-Meteo" else "JMA AMeDAS et interpolation locale"
                    AppLanguage.PORTUGUESE -> if (hasOpenMeteo) "JMA AMeDAS e complemento Open-Meteo" else "JMA AMeDAS e interpolação no app"
                    AppLanguage.RUSSIAN -> if (hasOpenMeteo) "JMA AMeDAS и дополнение Open-Meteo" else "JMA AMeDAS и расчётная интерполяция"
                    AppLanguage.VIETNAMESE -> if (hasOpenMeteo) "JMA AMeDAS & bổ sung từ Open-Meteo" else "JMA AMeDAS & nội suy trong ứng dụng"
                    AppLanguage.ITALIAN -> if (hasOpenMeteo) "JMA AMeDAS e integrazione Open-Meteo" else "JMA AMeDAS e interpolazione nell'app"
                    AppLanguage.ENGLISH -> if (hasOpenMeteo) "JMA AMeDAS Stations & Open-Meteo Supplement" else "JMA AMeDAS Stations & App Interpolation"
                }
                isUs -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo ＆ 米海洋大気庁 (NOAA/NWS)"
                    AppLanguage.KOREAN -> "Open-Meteo 및 미국 해양대기청 (NOAA/NWS)"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 与 美国国家气象局 (NOAA/NWS)"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 與 美國國家氣象局 (NOAA/NWS)"
                    AppLanguage.SPANISH -> "Open-Meteo y NOAA / NWS"
                    AppLanguage.FRENCH -> "Open-Meteo et NOAA / NWS"
                    AppLanguage.PORTUGUESE -> "Open-Meteo e NOAA / NWS"
                    AppLanguage.RUSSIAN -> "Open-Meteo и NOAA / NWS"
                    AppLanguage.VIETNAMESE -> "Open-Meteo & NOAA / NWS"
                    AppLanguage.ITALIAN -> "Open-Meteo e NOAA / NWS"
                    AppLanguage.ENGLISH -> "Open-Meteo & NOAA / NWS"
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 数値気象予報モデル (ECMWF / GFS 等)"
                    AppLanguage.KOREAN -> "Open-Meteo 수치 기상 예보 모델 (ECMWF / GFS 등)"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 数值气象模型 (ECMWF / GFS 等)"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 數值氣象模型 (ECMWF / GFS 等)"
                    AppLanguage.SPANISH -> "Modelos numéricos Open-Meteo (ECMWF/GFS)"
                    AppLanguage.FRENCH -> "Modèles numériques Open-Meteo (ECMWF/GFS)"
                    AppLanguage.PORTUGUESE -> "Modelos numéricos Open-Meteo (ECMWF/GFS)"
                    AppLanguage.RUSSIAN -> "Численные модели Open-Meteo (ECMWF/GFS)"
                    AppLanguage.VIETNAMESE -> "Mô hình số Open-Meteo (ECMWF/GFS)"
                    AppLanguage.ITALIAN -> "Modelli numerici Open-Meteo (ECMWF/GFS)"
                    AppLanguage.ENGLISH -> "Open-Meteo Numerical Models (ECMWF / GFS)"
                }
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "地上風向・風速・突風（公開データ ＆ 時間別モデル推移）"
                AppLanguage.KOREAN -> "지상 풍향 · 풍속 · 돌풍 (공개 데이터 및 시간별 모델)"
                AppLanguage.SIMPLIFIED_CHINESE -> "地面风向・风速・阵风（公开数据与逐小时模型）"
                AppLanguage.TRADITIONAL_CHINESE -> "地面風向・風速・陣風（公開資料與逐小時模型）"
                AppLanguage.SPANISH -> "Viento en superficie, rachas y evolución horaria"
                AppLanguage.FRENCH -> "Vent en surface, rafales et évolution horaire"
                AppLanguage.PORTUGUESE -> "Vento na superfície, rajadas e evolução horária"
                AppLanguage.RUSSIAN -> "Приземный ветер, порывы и почасовая динамика"
                AppLanguage.VIETNAMESE -> "Gió bề mặt, gió giật & diễn biến theo giờ"
                AppLanguage.ITALIAN -> "Vento al suolo, raffiche e andamento orario"
                AppLanguage.ENGLISH -> "Surface Wind, Gusts & Hourly Model Trend"
            }
            sourceDetail = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> "現在の風向・風速・最大瞬間風速は気象庁アメダス実測値を優先し、欠測時や時間別の風向・風速推移は Open-Meteo の数値予報データまたは日周変化モデルによるアプリ内計算値で補完しています。"
                    AppLanguage.KOREAN -> "현재 풍향·풍속·최대 순간풍속은 일본 기상청 AMeDAS 실측을 우선 반영하며, 결측 시 및 시간별 추이는 Open-Meteo 수치 데이터 또는 앱 내 일변화 모델 계산값으로 보완합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "当前风向、风速与阵风优先采用日本气象厅 AMeDAS 实测，缺失项及逐小时变化由 Open-Meteo 数值数据或应用内日变化模型插值补充。"
                    AppLanguage.TRADITIONAL_CHINESE -> "目前風向、風速與陣風優先採用日本氣象廳 AMeDAS 實測，缺漏項及逐小時變化由 Open-Meteo 數值資料或應用內日變化模型插值補充。"
                    AppLanguage.SPANISH -> "El viento actual prioriza las observaciones AMeDAS de JMA; los datos horarios faltantes y la dirección horaria se complementan con Open-Meteo o interpolación diurna calculada en la app."
                    AppLanguage.FRENCH -> "Le vent actuel privilégie les mesures AMeDAS de JMA ; les valeurs horaires manquantes sont complétées par Open-Meteo ou par interpolation diurne calculée dans l'application."
                    AppLanguage.PORTUGUESE -> "O vento atual prioriza as medições AMeDAS da JMA; os dados horários ausentes são complementados pelo Open-Meteo ou por interpolação diurna calculada no aplicativo."
                    AppLanguage.RUSSIAN -> "Текущий ветер приоритетно берётся со станций JMA AMeDAS; пропуски и почасовая динамика дополняются данными Open-Meteo или расчётной суточной кривой приложения."
                    AppLanguage.VIETNAMESE -> "Gió hiện tại ưu tiên số đo AMeDAS của JMA; các giờ thiếu dữ liệu được bổ sung từ Open-Meteo hoặc nội suy theo đường cong ngày trong ứng dụng."
                    AppLanguage.ITALIAN -> "Il vento attuale privilegia le misure AMeDAS JMA; i dati orari mancanti sono integrati tramite Open-Meteo o interpolazione diurna calcolata dall'app."
                    AppLanguage.ENGLISH -> "Current wind prioritizes JMA AMeDAS station observations; missing metrics and hourly wind progression are supplemented by Open-Meteo or app-computed diurnal curve interpolation."
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo API 経由で取得した欧州中期予報センター (ECMWF) / 米国気象局 (GFS) 等の数値気象予報モデル値を表示しています。"
                    AppLanguage.KOREAN -> "Open-Meteo API를 통해 제공되는 ECMWF / GFS 등 수치 기상 예보 모델 값을 표시합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "展示通过 Open-Meteo API 获取的 ECMWF / GFS 等数值天气预报模型数据。"
                    AppLanguage.TRADITIONAL_CHINESE -> "顯示透過 Open-Meteo API 取得的 ECMWF / GFS 等數值天氣預報模型資料。"
                    AppLanguage.SPANISH -> "Muestra datos de modelos numéricos globales (ECMWF, GFS, etc.) obtenidos a través de la API de Open-Meteo."
                    AppLanguage.FRENCH -> "Affiche les sorties de modèles numériques mondiaux (ECMWF, GFS, etc.) récupérées via l'API Open-Meteo."
                    AppLanguage.PORTUGUESE -> "Exibe saídas de modelos numéricos globais (ECMWF, GFS, etc.) obtidas pela API Open-Meteo."
                    AppLanguage.RUSSIAN -> "Отображает данные глобальных численных моделей (ECMWF, GFS и др.), получаемые через API Open-Meteo."
                    AppLanguage.VIETNAMESE -> "Hiển thị dữ liệu từ các mô hình số toàn cầu (ECMWF, GFS, v.v.) qua API Open-Meteo."
                    AppLanguage.ITALIAN -> "Mostra i dati dei modelli numerici globali (ECMWF, GFS, ecc.) acquisiti tramite l'API Open-Meteo."
                    AppLanguage.ENGLISH -> "Displays numerical weather model outputs (ECMWF, GFS, etc.) retrieved via the Open-Meteo API."
                }
            }
        }

        DetailMetricType.UV -> {
            sourceTitle = when (language) {
                AppLanguage.JAPANESE -> "Open-Meteo (CAMS) ＆ アプリ内太陽高度推計"
                AppLanguage.KOREAN -> "Open-Meteo (CAMS) 및 앱 내 태양 고도 추정"
                AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo (CAMS) 与端侧太阳高度角估算"
                AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo (CAMS) 與端側太陽高度角估算"
                AppLanguage.SPANISH -> "Open-Meteo (CAMS) y estimación solar local"
                AppLanguage.FRENCH -> "Open-Meteo (CAMS) et estimation solaire locale"
                AppLanguage.PORTUGUESE -> "Open-Meteo (CAMS) e estimativa solar local"
                AppLanguage.RUSSIAN -> "Open-Meteo (CAMS) и локальный солнечный расчёт"
                AppLanguage.VIETNAMESE -> "Open-Meteo (CAMS) & ước tính góc mặt trời"
                AppLanguage.ITALIAN -> "Open-Meteo (CAMS) e stima solare locale"
                AppLanguage.ENGLISH -> "Open-Meteo (CAMS) & On-Device Solar UV Estimate"
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "WMO 基準 UV モデル（欠測時は太陽高度・天気からアプリ内推計）"
                AppLanguage.KOREAN -> "WMO 기준 UV 모델 (결측 시 태양 고도 기반 앱 내 추정)"
                AppLanguage.SIMPLIFIED_CHINESE -> "WMO 标准紫外线模型（缺失时由应用根据太阳高度估算）"
                AppLanguage.TRADITIONAL_CHINESE -> "WMO 標準紫外線模型（缺漏時由應用依太陽高度估算）"
                AppLanguage.SPANISH -> "Modelo UV OMM/WMO (o estimación local por elevación solar)"
                AppLanguage.FRENCH -> "Modèle UV OMM/WMO (ou estimation locale par hauteur solaire)"
                AppLanguage.PORTUGUESE -> "Modelo UV OMM/WMO (ou estimativa local por elevação solar)"
                AppLanguage.RUSSIAN -> "УФ-модель ВМО (или локальный расчёт по высоте Солнца)"
                AppLanguage.VIETNAMESE -> "Mô hình UV chuẩn WMO (hoặc ước tính cục bộ theo góc mặt trời)"
                AppLanguage.ITALIAN -> "Modello UV OMM/WMO (o stima locale da elevazione solare)"
                AppLanguage.ENGLISH -> "WMO UV Model (or app solar-elevation estimate when absent)"
            }
            sourceDetail = when (language) {
                AppLanguage.JAPANESE -> "Open-Meteo（Copernicus CAMS 大気モデル由来）の UV インデックスを優先表示し、未取得の時間帯は緯度経度・時刻・天気状態をもとにアプリ内で太陽高度に基づく参考値を算出しています。"
                AppLanguage.KOREAN -> "Open-Meteo(Copernicus CAMS 대기 모델)의 UV 지수를 우선 표시하며, 미수신 시간대는 위도·경도·시각·날씨를 바탕으로 앱에서 태양 고도 기반 참고값을 산출합니다."
                AppLanguage.SIMPLIFIED_CHINESE -> "优先显示 Open-Meteo（Copernicus CAMS 大气模型）的紫外线指数；未获取时段由应用根据经纬度、时间与天气状况估算参考值。"
                AppLanguage.TRADITIONAL_CHINESE -> "優先顯示 Open-Meteo（Copernicus CAMS 大氣模型）的紫外線指數；未取得時段由應用依經緯度、時間與天氣狀況估算參考值。"
                AppLanguage.SPANISH -> "Prioriza el índice UV de Open-Meteo (Copernicus CAMS); cuando no está disponible, la app calcula una estimación de referencia a partir de la elevación solar y el estado del cielo."
                AppLanguage.FRENCH -> "Privilégie l'indice UV d'Open-Meteo (Copernicus CAMS) ; en cas d'absence, l'app calcule une estimation indicative selon la hauteur du soleil et la couverture nuageuse."
                AppLanguage.PORTUGUESE -> "Prioriza o índice UV do Open-Meteo (Copernicus CAMS); quando ausente, o app calcula uma estimativa de referência com base na elevação solar e na nebulosidade."
                AppLanguage.RUSSIAN -> "Приоритетно использует УФ-индекс Open-Meteo (Copernicus CAMS); при его отсутствии приложение рассчитывает ориентировочное значение по высоте Солнца и облачности."
                AppLanguage.VIETNAMESE -> "Ưu tiên chỉ số UV từ Open-Meteo (Copernicus CAMS); khi thiếu dữ liệu, ứng dụng tự ước tính giá trị tham khảo theo góc mặt trời và trạng thái mây."
                AppLanguage.ITALIAN -> "Utilizza prioritariamente l'indice UV di Open-Meteo (Copernicus CAMS); in assenza di dati, l'app calcola una stima indicativa in base all'elevazione solare e alla nuvolosità."
                AppLanguage.ENGLISH -> "Prioritizes Open-Meteo UV index (Copernicus CAMS); when unavailable, the app computes a reference estimate from solar elevation, time of day, and sky condition."
            }
        }

        DetailMetricType.AIR_QUALITY -> {
            sourceTitle = when (language) {
                AppLanguage.JAPANESE -> "欧州コペルニクス (CAMS) ＆ Open-Meteo Air Quality"
                AppLanguage.KOREAN -> "유럽 코페르니쿠스 (CAMS) 및 Open-Meteo Air Quality"
                AppLanguage.SIMPLIFIED_CHINESE -> "欧洲哥白尼 (CAMS) 与 Open-Meteo 空气质量网"
                AppLanguage.TRADITIONAL_CHINESE -> "歐洲哥白尼 (CAMS) 與 Open-Meteo 空氣品質網"
                AppLanguage.SPANISH -> "Copernicus (CAMS) y Open-Meteo Air Quality"
                AppLanguage.FRENCH -> "Copernicus (CAMS) et Open-Meteo Air Quality"
                AppLanguage.PORTUGUESE -> "Copernicus (CAMS) e Open-Meteo Air Quality"
                AppLanguage.RUSSIAN -> "Copernicus (CAMS) и Open-Meteo Air Quality"
                AppLanguage.VIETNAMESE -> "Copernicus (CAMS) & Open-Meteo Air Quality"
                AppLanguage.ITALIAN -> "Copernicus (CAMS) e Open-Meteo Air Quality"
                AppLanguage.ENGLISH -> "Copernicus (CAMS) & Open-Meteo Air Quality"
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "全球大気化学輸送モデル ＆ 地上観測統合解析"
                AppLanguage.KOREAN -> "전 지구 대기화학 수송 모델 및 지상 관측 통합 분석"
                AppLanguage.SIMPLIFIED_CHINESE -> "全球大气化学传输模型与地基监测综合解析"
                AppLanguage.TRADITIONAL_CHINESE -> "全球大氣化學傳輸模型與地基監測綜合解析"
                AppLanguage.SPANISH -> "Análisis global de transporte químico atmosférico"
                AppLanguage.FRENCH -> "Analyse globale de transport chimique atmosphérique"
                AppLanguage.PORTUGUESE -> "Análise global de transporte químico atmosférico"
                AppLanguage.RUSSIAN -> "Глобальный анализ химического переноса в атмосфере"
                AppLanguage.VIETNAMESE -> "Phân tích vận chuyển hóa học khí quyển toàn cầu"
                AppLanguage.ITALIAN -> "Analisi globale del trasporto chimico atmosferico"
                AppLanguage.ENGLISH -> "Global Atmospheric Chemistry Transport Analysis"
            }
            sourceDetail = when (language) {
                AppLanguage.JAPANESE -> "微小粒子状物質 (PM2.5 / PM10)、二酸化窒素 (NO2)、オゾン (O3) の多層大気シミュレーションと地質観測値を統合し、米国AQIおよび欧州大気質指標をリアルタイム算出しています。"
                AppLanguage.KOREAN -> "초미세먼지 (PM2.5), 미세먼지 (PM10), 이산화질소 (NO2), 오존 (O3)의 다층 대기 시뮬레이션과 지상 관측값을 통합해 미국 AQI 및 유럽 대기질 지수를 실시간으로 산출합니다."
                AppLanguage.SIMPLIFIED_CHINESE -> "综合PM2.5、PM10、NO2及地面臭氧等微细颗粒物化学模型，实时计算美国AQI与欧洲空气质量指数。"
                AppLanguage.TRADITIONAL_CHINESE -> "綜合PM2.5、PM10、NO2及地面臭氧等微細顆粒物化學模型，即時計算美國AQI與歐洲空氣品質指數。"
                AppLanguage.SPANISH -> "Integra modelos de transporte químico multicapa con observaciones en superficie para PM2.5, PM10, NO2 y ozono troposférico."
                AppLanguage.FRENCH -> "Intègre la modélisation chimique multicouche et les observations au sol pour les PM2.5, PM10, NO2 et l'ozone de surface."
                AppLanguage.PORTUGUESE -> "Integra modelagem química atmosférica multicamadas com observações de superfície para PM2.5, PM10, NO2 e ozônio."
                AppLanguage.RUSSIAN -> "Объединяет многослойное химико-транспортное моделирование с наземными наблюдениями для PM2.5, PM10, NO2 и приземного озона."
                AppLanguage.VIETNAMESE -> "Kết hợp mô hình hóa học khí quyển đa tầng với quan trắc mặt đất cho PM2.5, PM10, NO2 và ôzôn tầng mặt."
                AppLanguage.ITALIAN -> "Integra modelli multistrato di trasporto chimico con osservazioni al suolo per PM2.5, PM10, NO2 e ozono troposferico."
                AppLanguage.ENGLISH -> "Integrates multi-layer chemistry transport modeling with ground observations for PM2.5, PM10, NO2, and surface ozone."
            }
        }

        DetailMetricType.HUMIDITY -> {
            sourceTitle = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> if (hasOpenMeteo) "気象庁 (JMA) アメダス実測 ＆ Open-Meteo 補完" else "気象庁 (JMA) アメダス実測 ＆ アプリ内算出"
                    AppLanguage.KOREAN -> if (hasOpenMeteo) "일본 기상청 (JMA) AMeDAS 실측 및 Open-Meteo 보완" else "일본 기상청 (JMA) AMeDAS 실측 및 앱 내 산출"
                    AppLanguage.SIMPLIFIED_CHINESE -> if (hasOpenMeteo) "日本气象厅 (JMA) AMeDAS实测与 Open-Meteo 补充" else "日本气象厅 (JMA) AMeDAS实测与应用内计算"
                    AppLanguage.TRADITIONAL_CHINESE -> if (hasOpenMeteo) "日本氣象廳 (JMA) AMeDAS實測與 Open-Meteo 補充" else "日本氣象廳 (JMA) AMeDAS實測與應用內計算"
                    AppLanguage.SPANISH -> if (hasOpenMeteo) "JMA AMeDAS y complemento Open-Meteo" else "JMA AMeDAS y cálculo en la app"
                    AppLanguage.FRENCH -> if (hasOpenMeteo) "JMA AMeDAS et complément Open-Meteo" else "JMA AMeDAS et calcul local"
                    AppLanguage.PORTUGUESE -> if (hasOpenMeteo) "JMA AMeDAS e complemento Open-Meteo" else "JMA AMeDAS e cálculo no app"
                    AppLanguage.RUSSIAN -> if (hasOpenMeteo) "JMA AMeDAS и дополнение Open-Meteo" else "JMA AMeDAS и расчёт приложения"
                    AppLanguage.VIETNAMESE -> if (hasOpenMeteo) "JMA AMeDAS & bổ sung Open-Meteo" else "JMA AMeDAS & tính toán trong ứng dụng"
                    AppLanguage.ITALIAN -> if (hasOpenMeteo) "JMA AMeDAS e integrazione Open-Meteo" else "JMA AMeDAS e calcolo nell'app"
                    AppLanguage.ENGLISH -> if (hasOpenMeteo) "JMA AMeDAS & Open-Meteo Hourly Supplement" else "JMA AMeDAS & App Thermodynamic Calculation"
                }
                isUs -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo ＆ 米国海洋大気庁 (NOAA/NWS)"
                    AppLanguage.KOREAN -> "Open-Meteo 및 미국 해양대기청 (NOAA/NWS)"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 与 美国国家气象局 (NOAA/NWS)"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 與 美國國家氣象局 (NOAA/NWS)"
                    AppLanguage.SPANISH -> "Open-Meteo y NOAA / NWS"
                    AppLanguage.FRENCH -> "Open-Meteo et NOAA / NWS"
                    AppLanguage.PORTUGUESE -> "Open-Meteo e NOAA / NWS"
                    AppLanguage.RUSSIAN -> "Open-Meteo и NOAA / NWS"
                    AppLanguage.VIETNAMESE -> "Open-Meteo & NOAA / NWS"
                    AppLanguage.ITALIAN -> "Open-Meteo e NOAA / NWS"
                    AppLanguage.ENGLISH -> "Open-Meteo & NOAA / NWS"
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 数値予報モデル (ECMWF IFS 等)"
                    AppLanguage.KOREAN -> "Open-Meteo 수치 예보 모델 (ECMWF IFS 등)"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 数值预报模型 (ECMWF IFS 等)"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 數值預報模型 (ECMWF IFS 等)"
                    AppLanguage.SPANISH -> "Modelos numéricos Open-Meteo (ECMWF IFS, etc.)"
                    AppLanguage.FRENCH -> "Modèles numériques Open-Meteo (ECMWF IFS, etc.)"
                    AppLanguage.PORTUGUESE -> "Modelos numéricos Open-Meteo (ECMWF IFS, etc.)"
                    AppLanguage.RUSSIAN -> "Численные модели Open-Meteo (ECMWF IFS и др.)"
                    AppLanguage.VIETNAMESE -> "Mô hình số Open-Meteo (ECMWF IFS, v.v.)"
                    AppLanguage.ITALIAN -> "Modelli numerici Open-Meteo (ECMWF IFS, ecc.)"
                    AppLanguage.ENGLISH -> "Open-Meteo Numerical Models (ECMWF IFS, etc.)"
                }
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "相対湿度・端末内算出の露点（Magnus-Tetens）＆ 乾燥スコア"
                AppLanguage.KOREAN -> "상대 습도 · 앱 내 산출 이슬점(Magnus-Tetens) · 건조 지수"
                AppLanguage.SIMPLIFIED_CHINESE -> "相对湿度・端侧推导露点（Magnus-Tetens）・干燥指数"
                AppLanguage.TRADITIONAL_CHINESE -> "相對濕度・端側推導露點（Magnus-Tetens）・乾燥指數"
                AppLanguage.SPANISH -> "Humedad relativa, punto de rocío calculado e índice de sequedad"
                AppLanguage.FRENCH -> "Humidité relative, point de rosée calculé et indice de sécheresse"
                AppLanguage.PORTUGUESE -> "Umidade relativa, ponto de orvalho calculado e índice de secura"
                AppLanguage.RUSSIAN -> "Влажность, расчётная точка росы и индекс сухости"
                AppLanguage.VIETNAMESE -> "Độ ẩm tương đối, điểm sương tự tính & chỉ số khô hanh"
                AppLanguage.ITALIAN -> "Umidità relativa, punto di rugiada calcolato e indice di secchezza"
                AppLanguage.ENGLISH -> "Relative Humidity, App-Derived Dew Point & Dryness Score"
            }
            sourceDetail = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> "現在の相対湿度は気象庁アメダス実測値を優先し、時間別湿度の欠測補完には Open-Meteo データまたは日周変化モデルによるアプリ内計算値を使用しています。露点温度・容積絶対湿度（g/m³）・乾燥スコアも取得値からアプリ内で算出しています。"
                    AppLanguage.KOREAN -> "현재 상대 습도는 일본 기상청 AMeDAS 실측을 우선 반영하며, 시간별 습도 결측 보완에는 Open-Meteo 데이터 또는 앱 내 일변화 모델 계산값을 사용합니다. 이슬점·절대습도·건조 지수도 앱 내에서 산출합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "当前相对湿度优先采用日本气象厅 AMeDAS 实测，逐小时缺失项由 Open-Meteo 数据或应用内日变化模型补充。露点温度、绝对湿度与干燥指数均在端侧计算。"
                    AppLanguage.TRADITIONAL_CHINESE -> "目前相對濕度優先採用日本氣象廳 AMeDAS 實測，逐小時缺漏項由 Open-Meteo 資料或應用內日變化模型補充。露點溫度、絕對濕度與乾燥指數均在端側計算。"
                    AppLanguage.SPANISH -> "La humedad actual prioriza AMeDAS de JMA; las horas faltantes se completan con Open-Meteo o interpolación diurna. El punto de rocío, la humedad absoluta y el índice de sequedad se calculan en la app."
                    AppLanguage.FRENCH -> "L'humidité actuelle privilégie AMeDAS de JMA ; les heures manquantes utilisent Open-Meteo ou l'interpolation diurne. Le point de rosée, l'humidité absolue et l'indice de sécheresse sont calculés dans l'app."
                    AppLanguage.PORTUGUESE -> "A umidade atual prioriza o AMeDAS da JMA; horas ausentes usam Open-Meteo ou interpolação diurna. Ponto de orvalho, umidade absoluta e índice de secura são calculados no app."
                    AppLanguage.RUSSIAN -> "Текущая влажность приоритетно берётся из JMA AMeDAS; пропуски по часам дополняются Open-Meteo или суточной кривой. Точка росы, абсолютная влажность и индекс сухости рассчитываются в приложении."
                    AppLanguage.VIETNAMESE -> "Độ ẩm hiện tại ưu tiên số đo JMA AMeDAS; dữ liệu thiếu theo giờ được bổ sung từ Open-Meteo hoặc nội suy theo ngày. Điểm sương, độ ẩm tuyệt đối và chỉ số khô hanh do ứng dụng tự tính."
                    AppLanguage.ITALIAN -> "L'umidità attuale privilegia AMeDAS JMA; le ore mancanti usano Open-Meteo o l'interpolazione diurna. Punto di rugiada, umidità assoluta e indice di secchezza sono calcolati nell'app."
                    AppLanguage.ENGLISH -> "Current humidity prioritizes JMA AMeDAS observations; hourly gaps use Open-Meteo or app-computed diurnal curves. Dew point, volumetric humidity (g/m³), and Dryness Score are derived on-device."
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 経由の相対湿度・気温・風速データをもとに、アプリ内でマグナス・テテンス式により露点温度と容積絶対湿度（g/m³）、乾燥スコア（0〜100）を算出しています。"
                    AppLanguage.KOREAN -> "Open-Meteo의 상대 습도·기온·풍속 데이터를 바탕으로 앱 내에서 마그누스-테텐스 공식으로 이슬점 온도와 용적 절대습도(g/m³), 건조 지수를 산출합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "基于 Open-Meteo 提供的相对湿度、气温与风速，在端侧应用马格努斯-泰滕斯公式推导露点温度、容积绝对湿度（g/m³）与干燥指数（0–100）。"
                    AppLanguage.TRADITIONAL_CHINESE -> "基於 Open-Meteo 提供的相對濕度、氣溫與風速，在端側應用馬格努斯-泰滕斯公式推導露點溫度、容积絕對濕度（g/m³）與乾燥指數（0–100）。"
                    AppLanguage.SPANISH -> "A partir de humedad, temperatura y viento de Open-Meteo, la app calcula el punto de rocío (Magnus-Tetens), la humedad absoluta (g/m³) y el índice de sequedad (0–100)."
                    AppLanguage.FRENCH -> "À partir de l'humidité, température et vent d'Open-Meteo, l'app calcule le point de rosée (Magnus-Tetens), l'humidité absolue (g/m³) et l'indice de sécheresse (0–100)."
                    AppLanguage.PORTUGUESE -> "Com base em umidade, temperatura e vento do Open-Meteo, o app calcula o ponto de orvalho (Magnus-Tetens), a umidade absoluta (g/m³) e o índice de secura (0–100)."
                    AppLanguage.RUSSIAN -> "На основе данных Open-Meteo (влажность, температура, ветер) приложение вычисляет точку росы по Магнусу–Тетенсу, абсолютную влажность (г/м³) и индекс сухости (0–100)."
                    AppLanguage.VIETNAMESE -> "Từ độ ẩm, nhiệt độ và gió của Open-Meteo, ứng dụng tính điểm sương (Magnus-Tetens), độ ẩm tuyệt đối (g/m³) và chỉ số khô hanh (0–100)."
                    AppLanguage.ITALIAN -> "Dai dati Open-Meteo (umidità, temperatura, vento), l'app calcola il punto di rugiada (Magnus-Tetens), l'umidità assoluta (g/m³) e l'indice di secchezza (0–100)."
                    AppLanguage.ENGLISH -> "Uses Open-Meteo humidity, temperature, and wind data to compute dew point (Magnus-Tetens), volumetric absolute humidity (g/m³), and Dryness Score (0–100) on-device."
                }
            }
        }

        DetailMetricType.SUN_MOON -> {
            sourceTitle = when (language) {
                AppLanguage.JAPANESE -> "米国海洋大気庁 (NOAA) 太陽位置計算式 ＆ 気象予報API"
                AppLanguage.KOREAN -> "미국 해양대기청 (NOAA) 태양 위치 계산식 및 기상 예보 API"
                AppLanguage.SIMPLIFIED_CHINESE -> "美国国家海洋和大气管理局 (NOAA) 太阳位置计算式"
                AppLanguage.TRADITIONAL_CHINESE -> "美國國家海洋暨大氣總署 (NOAA) 太陽位置計算式"
                AppLanguage.SPANISH -> "Cálculos de posición solar NOAA"
                AppLanguage.FRENCH -> "Calculs de position solaire NOAA"
                AppLanguage.PORTUGUESE -> "Cálculos de posição solar NOAA"
                AppLanguage.RUSSIAN -> "Расчёты положения Солнца NOAA"
                AppLanguage.VIETNAMESE -> "Tính toán vị trí Mặt Trời NOAA"
                AppLanguage.ITALIAN -> "Calcoli di posizione solare NOAA"
                AppLanguage.ENGLISH -> "NOAA Solar Position Calculations"
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "緯度経度・太陽高度角・大気差（約34'）補正"
                AppLanguage.KOREAN -> "위도·경도 기반 태양 고도각 및 대기 굴절(약 34') 보정"
                AppLanguage.SIMPLIFIED_CHINESE -> "经纬度太阳高度角・大气折射（约34'）修正"
                AppLanguage.TRADITIONAL_CHINESE -> "經緯度太陽高度角・大氣折射（約34'）修正"
                AppLanguage.SPANISH -> "Coordenadas solares locales y refracción atmosférica (~34')"
                AppLanguage.FRENCH -> "Coordonnées solaires locales et réfraction atmosphérique (~34')"
                AppLanguage.PORTUGUESE -> "Coordenadas solares locais e refração atmosférica (~34')"
                AppLanguage.RUSSIAN -> "Местная солнечная геометрия и атмосферная рефракция (~34')"
                AppLanguage.VIETNAMESE -> "Hình học mặt trời cục bộ & khúc xạ khí quyển (~34')"
                AppLanguage.ITALIAN -> "Geometria solare locale e rifrazione atmosferica (~34')"
                AppLanguage.ENGLISH -> "Local Solar Geometry & Atmospheric Refraction (~34')"
            }
            sourceDetail = when (language) {
                AppLanguage.JAPANESE -> "観測地点の緯度経度・タイムゾーンからNOAA太陽位置方程式と大気差補正（約34分角）をもとに、日の出・日の入り時刻および昼の長さ（日照時間）を高精度に算出しています。"
                AppLanguage.KOREAN -> "관측 지점의 위도·경도와 현지 시간대를 바탕으로 NOAA 태양 위치 방정식과 대기 굴절 보정(약 34분각)을 적용해 일출·일몰 시각과 낮 길이를 정밀 계산합니다."
                AppLanguage.SIMPLIFIED_CHINESE -> "根据观测地经纬度与当地时区，结合NOAA太阳位置方程与大气折射修正（约34角分），精确计算日出日落时刻与昼长。"
                AppLanguage.TRADITIONAL_CHINESE -> "根據觀測地經緯度與當地時區，結合NOAA太陽位置方程與大氣折射修正（約34角分），精確計算日出日落時刻與晝長。"
                AppLanguage.SPANISH -> "Calculado a partir de las coordenadas y zona horaria locales mediante las ecuaciones de posición solar de la NOAA con corrección de refracción atmosférica (~34 min de arco)."
                AppLanguage.FRENCH -> "Calculé à partir des coordonnées et du fuseau horaire locaux via les équations de position solaire de la NOAA intégrant la réfraction atmosphérique (~34 minutes d'arc)."
                AppLanguage.PORTUGUESE -> "Calculado a partir das coordenadas e fuso horário locais pelas equações de posição solar da NOAA considerando a refração atmosférica (~34 min de arco)."
                AppLanguage.RUSSIAN -> "Вычисляется по местным координатам и часовому поясу с помощью уравнений положения Солнца NOAA с учётом атмосферной рефракции (~34 угл. мин) для точного расчёта восхода, заката и длины дня."
                AppLanguage.VIETNAMESE -> "Được tính từ tọa độ và múi giờ địa phương bằng phương trình vị trí Mặt Trời của NOAA có hiệu chỉnh khúc xạ khí quyển (~34 phút cung) để xác định chính xác giờ bình minh, hoàng hôn và thời lượng ban ngày."
                AppLanguage.ITALIAN -> "Calcolato dalle coordinate e dal fuso orario locali tramite le equazioni di posizione solare NOAA con rifrazione atmosferica (~34 minuti d'arco) per determinare alba, tramonto e durata del giorno."
                AppLanguage.ENGLISH -> "Computed from local coordinates and time zone using NOAA solar position equations with atmospheric refraction (~34 arcmin) to determine sunrise, sunset, and daylight duration."
            }
        }

        DetailMetricType.MOON -> {
            sourceTitle = when (language) {
                AppLanguage.JAPANESE -> "端末内高精度天文計算（Meeus / USNO 基準）"
                AppLanguage.KOREAN -> "기기 내 고정밀 천체 계산 (Meeus / USNO 기준)"
                AppLanguage.SIMPLIFIED_CHINESE -> "端侧高精度天文演算（Meeus / USNO 标准）"
                AppLanguage.TRADITIONAL_CHINESE -> "端側高精度天文演算（Meeus / USNO 標準）"
                AppLanguage.SPANISH -> "Cálculo astronómico lunar local (Meeus / USNO)"
                AppLanguage.FRENCH -> "Calcul astronomique lunaire local (Meeus / USNO)"
                AppLanguage.PORTUGUESE -> "Cálculo astronômico lunar local (Meeus / USNO)"
                AppLanguage.RUSSIAN -> "Лунные эфемериды на устройстве (Meeus / USNO)"
                AppLanguage.VIETNAMESE -> "Lịch thiên văn Mặt Trăng trên thiết bị (Meeus / USNO)"
                AppLanguage.ITALIAN -> "Effemeridi lunari sul dispositivo (Meeus / USNO)"
                AppLanguage.ENGLISH -> "On-Device Lunar Ephemeris (Meeus / USNO)"
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "月黄経摂動・地平視差・月視半径・大気差（34'）補正"
                AppLanguage.KOREAN -> "달 황경 섭동 · 지평 시차 · 시반경 · 대기 굴절(34') 보정"
                AppLanguage.SIMPLIFIED_CHINESE -> "月球黄经摄动・地平视差・视半径・大气折射(34')修正"
                AppLanguage.TRADITIONAL_CHINESE -> "月球黃經攝動・地平視差・視半徑・大氣折射(34')修正"
                AppLanguage.SPANISH -> "Longitud eclíptica, paralaje horizontal y refracción (34')"
                AppLanguage.FRENCH -> "Longitude écliptique, parallaxe horizontale et réfraction (34')"
                AppLanguage.PORTUGUESE -> "Longitude eclíptica, paralaxe horizontal e refração (34')"
                AppLanguage.RUSSIAN -> "Эклиптические возмущения, параллакс и рефракция (34')"
                AppLanguage.VIETNAMESE -> "Nhiễu loạn hoàng đạo, thị sai chân trời & khúc xạ (34')"
                AppLanguage.ITALIAN -> "Perturbazioni eclittiche lunari, parallasse e rifrazione (34')"
                AppLanguage.ENGLISH -> "Lunar Ecliptic Perturbations, Parallax & Refraction (34')"
            }
            sourceDetail = when (language) {
                AppLanguage.JAPANESE -> "観測地点の緯度経度と現地タイムゾーンから、月の黄経・黄緯・地平視差・視半径・大気差補正をもとに月の出・月の入り時刻、見かけ高度、月齢・輝面比を端末内でリアルタイム演算しています。"
                AppLanguage.KOREAN -> "관측 지점의 위도·경도와 현지 시간대를 바탕으로 달의 황경·황위·지평 시차·시반경·대기 굴절 보정을 적용해 월출·월몰 시각, 겉보기 고도, 월령과 조도를 기기에서 실시간 계산합니다."
                AppLanguage.SIMPLIFIED_CHINESE -> "根据观测地经纬度与当地时区，综合月球黄经黄纬、地平视差、视半径及大气折射修正，在设备端实时计算月出月落时刻、视高度及月龄受光比。"
                AppLanguage.TRADITIONAL_CHINESE -> "根據觀測地經緯度與當地時區，綜合月球黃經黃緯、地平視差、視半徑及大氣折射修正，於裝置端即時計算月出月沒時刻、視高度與月齡受光比。"
                AppLanguage.SPANISH -> "Calcula localmente la salida y puesta de la luna, su altitud aparente, edad lunar e iluminación a partir de las coordenadas del lugar, aplicando paralaje horizontal y refracción atmosférica."
                AppLanguage.FRENCH -> "Calcule localement le lever et le coucher de la lune, sa hauteur apparente, son âge et son illumination à partir des coordonnées du lieu avec parallaxe horizontale et réfraction atmosphérique."
                AppLanguage.PORTUGUESE -> "Calcula localmente o nascer e o pôr da lua, a altitude aparente, a idade lunar e a iluminação a partir das coordenadas do local com paralaxe horizontal e refração atmosférica."
                AppLanguage.RUSSIAN -> "Рассчитывает локально на устройстве время восхода и захода Луны, видимую высоту, возраст и освещённость по координатам с учётом возмущений, горизонтального параллакса и рефракции."
                AppLanguage.VIETNAMESE -> "Tính toán trực tiếp trên thiết bị thời điểm trăng mọc, trăng lặn, độ cao biểu kiến, tuổi trăng và độ chiếu sáng từ tọa độ địa phương có xét đến nhiễu loạn quỹ đạo, thị sai chân trời và khúc xạ khí quyển."
                AppLanguage.ITALIAN -> "Calcola localmente sul dispositivo sorgere e tramonto della Luna, altitudine apparente, età lunare e illuminazione dalle coordinate del luogo con parallasse orizzontale e rifrazione atmosferica."
                AppLanguage.ENGLISH -> "Computes local moonrise, moonset, apparent altitude, lunar age, and illumination directly on-device from location coordinates using lunar perturbations, horizontal parallax, and atmospheric refraction."
            }
        }

        DetailMetricType.PRESSURE -> {
            sourceTitle = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> if (hasOpenMeteo) "気象庁 (JMA) アメダス実測 ＆ Open-Meteo 補完" else "気象庁 (JMA) アメダス気圧データ"
                    AppLanguage.KOREAN -> if (hasOpenMeteo) "일본 기상청 (JMA) AMeDAS 실측 및 Open-Meteo 보완" else "일본 기상청 (JMA) AMeDAS 기압 데이터"
                    AppLanguage.SIMPLIFIED_CHINESE -> if (hasOpenMeteo) "日本气象厅 (JMA) AMeDAS实测与 Open-Meteo 补充" else "日本气象厅 (JMA) AMeDAS气压数据"
                    AppLanguage.TRADITIONAL_CHINESE -> if (hasOpenMeteo) "日本氣象廳 (JMA) AMeDAS實測與 Open-Meteo 補充" else "日本氣象廳 (JMA) AMeDAS氣壓資料"
                    AppLanguage.SPANISH -> if (hasOpenMeteo) "Barómetro AMeDAS de JMA y Open-Meteo" else "Observaciones barométricas AMeDAS de JMA"
                    AppLanguage.FRENCH -> if (hasOpenMeteo) "Baromètre AMeDAS de JMA et Open-Meteo" else "Observations barométriques AMeDAS de JMA"
                    AppLanguage.PORTUGUESE -> if (hasOpenMeteo) "Barômetro AMeDAS da JMA e Open-Meteo" else "Observações barométricas AMeDAS da JMA"
                    AppLanguage.RUSSIAN -> if (hasOpenMeteo) "Барометры JMA AMeDAS и Open-Meteo" else "Барометрические наблюдения JMA AMeDAS"
                    AppLanguage.VIETNAMESE -> if (hasOpenMeteo) "Khí áp JMA AMeDAS & Open-Meteo" else "Quan trắc khí áp JMA AMeDAS"
                    AppLanguage.ITALIAN -> if (hasOpenMeteo) "Barometro AMeDAS JMA e Open-Meteo" else "Osservazioni barometriche AMeDAS JMA"
                    AppLanguage.ENGLISH -> if (hasOpenMeteo) "JMA AMeDAS & Open-Meteo Pressure Supplement" else "JMA AMeDAS Barometric Observations"
                }
                isUs -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo ＆ 米海洋大気庁 (NOAA/NWS)"
                    AppLanguage.KOREAN -> "Open-Meteo 및 미국 해양대기청 (NOAA/NWS)"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 与 美国国家气象局 (NOAA/NWS)"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 與 美國國家氣象局 (NOAA/NWS)"
                    AppLanguage.SPANISH -> "Open-Meteo y NOAA / NWS"
                    AppLanguage.FRENCH -> "Open-Meteo et NOAA / NWS"
                    AppLanguage.PORTUGUESE -> "Open-Meteo e NOAA / NWS"
                    AppLanguage.RUSSIAN -> "Open-Meteo и NOAA / NWS"
                    AppLanguage.VIETNAMESE -> "Open-Meteo & NOAA / NWS"
                    AppLanguage.ITALIAN -> "Open-Meteo e NOAA / NWS"
                    AppLanguage.ENGLISH -> "Open-Meteo & NOAA / NWS"
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 気圧モデル (ECMWF IFS 等)"
                    AppLanguage.KOREAN -> "Open-Meteo 기압 모델 (ECMWF IFS 등)"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 气压模型 (ECMWF IFS 等)"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 氣壓模型 (ECMWF IFS 等)"
                    AppLanguage.SPANISH -> "Modelos de presión Open-Meteo (ECMWF IFS, etc.)"
                    AppLanguage.FRENCH -> "Modèles de pression Open-Meteo (ECMWF IFS, etc.)"
                    AppLanguage.PORTUGUESE -> "Modelos de pressão Open-Meteo (ECMWF IFS, etc.)"
                    AppLanguage.RUSSIAN -> "Модели давления Open-Meteo (ECMWF IFS и др.)"
                    AppLanguage.VIETNAMESE -> "Mô hình khí áp Open-Meteo (ECMWF IFS, v.v.)"
                    AppLanguage.ITALIAN -> "Modelli di pressione Open-Meteo (ECMWF IFS, ecc.)"
                    AppLanguage.ENGLISH -> "Open-Meteo Pressure Models (ECMWF IFS, etc.)"
                }
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "国際標準大気 (ISA) 準拠 海面気圧 (hPa)"
                AppLanguage.KOREAN -> "국제표준대기 (ISA) 기준 해면 기압 (hPa)"
                AppLanguage.SIMPLIFIED_CHINESE -> "国际标准大气 (ISA) 海平面标准气压 (hPa)"
                AppLanguage.TRADITIONAL_CHINESE -> "國際標準大氣 (ISA) 海平面標準氣壓 (hPa)"
                AppLanguage.SPANISH -> "Presión media a nivel del mar estándar ISA (MSLP)"
                AppLanguage.FRENCH -> "Pression moyenne au niveau de la mer standard ISA"
                AppLanguage.PORTUGUESE -> "Pressão média ao nível do mar padrão ISA (MSLP)"
                AppLanguage.RUSSIAN -> "Давление на уровне моря по стандарту ISA (MSLP)"
                AppLanguage.VIETNAMESE -> "Khí áp mực nước biển trung bình chuẩn ISA (MSLP)"
                AppLanguage.ITALIAN -> "Pressione media al livello del mare standard ISA (MSLP)"
                AppLanguage.ENGLISH -> "ISA-Standard Mean Sea Level Pressure (MSLP)"
            }
            sourceDetail = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> "気象庁アメダスの海面更正気圧（normalPressure）を優先し、観測所欠測時は現地気圧または Open-Meteo 地上気圧モデル値で補完しています。"
                    AppLanguage.KOREAN -> "일본 기상청 AMeDAS 해면 기압을 우선 사용하며, 관측소 결측 시 현지 기압 또는 Open-Meteo 지상 기압 모델 값으로 보완합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "优先使用日本气象厅 AMeDAS 海平面气压实测，测站缺失时由本站气压或 Open-Meteo 地面气压模型补充。"
                    AppLanguage.TRADITIONAL_CHINESE -> "優先使用日本氣象廳 AMeDAS 海平面氣壓實測，測站缺漏時由本站氣壓或 Open-Meteo 地面氣壓模型補充。"
                    AppLanguage.SPANISH -> "Prioriza la presión a nivel del mar de JMA AMeDAS; cuando falta en la estación, se complementa con la presión local o el modelo de Open-Meteo."
                    AppLanguage.FRENCH -> "Privilégie la pression réduite au niveau de la mer JMA AMeDAS ; en cas d'absence, complète avec la pression locale ou le modèle Open-Meteo."
                    AppLanguage.PORTUGUESE -> "Prioriza a pressão ao nível do mar do JMA AMeDAS; quando ausente, complementa com a pressão local ou o modelo Open-Meteo."
                    AppLanguage.RUSSIAN -> "Приоритетно использует приведённое к уровню моря давление JMA AMeDAS; при отсутствии — местное давление или модель Open-Meteo."
                    AppLanguage.VIETNAMESE -> "Ưu tiên khí áp mực nước biển JMA AMeDAS; khi trạm thiếu dữ liệu sẽ bổ sung bằng khí áp trạm hoặc mô hình Open-Meteo."
                    AppLanguage.ITALIAN -> "Utilizza prioritariamente la pressione al livello del mare JMA AMeDAS; se assente, integra con la pressione locale o il modello Open-Meteo."
                    AppLanguage.ENGLISH -> "Prioritizes JMA AMeDAS sea-level pressure; when unavailable at a station, falls back to station pressure or Open-Meteo surface pressure."
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo API から取得した地上気圧（surface_pressure）および数値予報モデルの気圧値を表示しています。"
                    AppLanguage.KOREAN -> "Open-Meteo API에서 수신한 지상 기압(surface_pressure) 및 수치 모델 기압 값을 표시합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "显示通过 Open-Meteo API 获取的地面气压（surface_pressure）及数值模型气压数据。"
                    AppLanguage.TRADITIONAL_CHINESE -> "顯示透過 Open-Meteo API 取得的地面氣壓（surface_pressure）及數值模型氣壓資料。"
                    AppLanguage.SPANISH -> "Muestra los valores de presión en superficie obtenidos mediante la API de Open-Meteo."
                    AppLanguage.FRENCH -> "Affiche les valeurs de pression en surface issues des modèles numériques via l'API Open-Meteo."
                    AppLanguage.PORTUGUESE -> "Exibe os valores de pressão na superfície obtidos por modelos numéricos via API Open-Meteo."
                    AppLanguage.RUSSIAN -> "Отображает приземное давление из численных моделей через API Open-Meteo."
                    AppLanguage.VIETNAMESE -> "Hiển thị giá trị khí áp bề mặt từ các mô hình số qua API Open-Meteo."
                    AppLanguage.ITALIAN -> "Mostra i valori di pressione al suolo acquisiti dai modelli numerici tramite l'API Open-Meteo."
                    AppLanguage.ENGLISH -> "Displays surface pressure values from numerical weather models retrieved via the Open-Meteo API."
                }
            }
        }

        DetailMetricType.VISIBILITY -> {
            sourceTitle = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> if (hasOpenMeteo) "Open-Meteo 視程数値モデル（日本補完）" else "参考基準値（気象庁公開データ外項目）"
                    AppLanguage.KOREAN -> if (hasOpenMeteo) "Open-Meteo 시정 수치 모델 (일본 보완)" else "참고 기준값 (기상청 공개 외 항목)"
                    AppLanguage.SIMPLIFIED_CHINESE -> if (hasOpenMeteo) "Open-Meteo 能见度数值模型（日本补充）" else "参考基准值（气象厅未公开项目）"
                    AppLanguage.TRADITIONAL_CHINESE -> if (hasOpenMeteo) "Open-Meteo 能見度數值模型（日本補充）" else "參考基準值（氣象廳未公開項目）"
                    AppLanguage.SPANISH -> if (hasOpenMeteo) "Modelo de visibilidad Open-Meteo (complemento)" else "Valor de referencia (no publicado por JMA)"
                    AppLanguage.FRENCH -> if (hasOpenMeteo) "Modèle de visibilité Open-Meteo (complément)" else "Valeur de référence (hors flux JMA)"
                    AppLanguage.PORTUGUESE -> if (hasOpenMeteo) "Modelo de visibilidade Open-Meteo (complemento)" else "Valor de referência (fora do fluxo JMA)"
                    AppLanguage.RUSSIAN -> if (hasOpenMeteo) "Модель видимости Open-Meteo (дополнение)" else "Базовый ориентир (нет в потоке JMA)"
                    AppLanguage.VIETNAMESE -> if (hasOpenMeteo) "Mô hình tầm nhìn Open-Meteo (bổ sung)" else "Giá trị tham khảo (ngoài dữ liệu JMA)"
                    AppLanguage.ITALIAN -> if (hasOpenMeteo) "Modello di visibilità Open-Meteo (integrazione)" else "Valore di riferimento (assente nei dati JMA)"
                    AppLanguage.ENGLISH -> if (hasOpenMeteo) "Open-Meteo Visibility Model (Supplement)" else "Reference Baseline (Unavailable in JMA Feeds)"
                }
                isUs -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 視程モデル ＆ NOAA / NWS"
                    AppLanguage.KOREAN -> "Open-Meteo 시정 모델 및 NOAA / NWS"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 能见度模型与 NOAA/NWS"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 能見度模型與 NOAA/NWS"
                    AppLanguage.SPANISH -> "Modelo de visibilidad Open-Meteo y NOAA / NWS"
                    AppLanguage.FRENCH -> "Modèle de visibilité Open-Meteo et NOAA / NWS"
                    AppLanguage.PORTUGUESE -> "Modelo de visibilidade Open-Meteo e NOAA / NWS"
                    AppLanguage.RUSSIAN -> "Модель видимости Open-Meteo и NOAA / NWS"
                    AppLanguage.VIETNAMESE -> "Mô hình tầm nhìn Open-Meteo & NOAA / NWS"
                    AppLanguage.ITALIAN -> "Modello di visibilità Open-Meteo e NOAA / NWS"
                    AppLanguage.ENGLISH -> "Open-Meteo Visibility Model & NOAA / NWS"
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 視程数値予報モデル (ECMWF 等)"
                    AppLanguage.KOREAN -> "Open-Meteo 시정 수치 예보 모델 (ECMWF 등)"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 能见度数值模型 (ECMWF 等)"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 能見度數值模型 (ECMWF 等)"
                    AppLanguage.SPANISH -> "Visibilidad numérica Open-Meteo (ECMWF, etc.)"
                    AppLanguage.FRENCH -> "Visibilité numérique Open-Meteo (ECMWF, etc.)"
                    AppLanguage.PORTUGUESE -> "Visibilidade numérica Open-Meteo (ECMWF, etc.)"
                    AppLanguage.RUSSIAN -> "Численная видимость Open-Meteo (ECMWF и др.)"
                    AppLanguage.VIETNAMESE -> "Tầm nhìn số Open-Meteo (ECMWF, v.v.)"
                    AppLanguage.ITALIAN -> "Visibilità numerica Open-Meteo (ECMWF, ecc.)"
                    AppLanguage.ENGLISH -> "Open-Meteo Numerical Visibility (ECMWF, etc.)"
                }
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "水平視程目安 (km)"
                AppLanguage.KOREAN -> "수평 가시거리 참고치 (km)"
                AppLanguage.SIMPLIFIED_CHINESE -> "水平能见度参考值 (km)"
                AppLanguage.TRADITIONAL_CHINESE -> "水平能見度參考值 (km)"
                AppLanguage.SPANISH -> "Visibilidad horizontal estimada (km)"
                AppLanguage.FRENCH -> "Visibilité horizontale estimée (km)"
                AppLanguage.PORTUGUESE -> "Visibilidade horizontal estimada (km)"
                AppLanguage.RUSSIAN -> "Оценочная горизонтальная видимость (км)"
                AppLanguage.VIETNAMESE -> "Tầm nhìn ngang ước tính (km)"
                AppLanguage.ITALIAN -> "Visibilità orizzontale stimata (km)"
                AppLanguage.ENGLISH -> "Estimated Horizontal Visibility (km)"
            }
            sourceDetail = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> "気象庁の一般公開JSON/アメダスには各地点の視程実測値が含まれないため、日本域では Open-Meteo 数値モデルの水平視程推計値（km）を表示しています（未取得時のみ参考基準値）。"
                    AppLanguage.KOREAN -> "일본 기상청 공개 JSON/AMeDAS에는 지점별 시정 실측값이 포함되지 않으므로, 일본 지역에서는 Open-Meteo 수치 모델의 수평 가시거리 추정치(km)를 표시합니다(미수신 시 참고 기준값)."
                    AppLanguage.SIMPLIFIED_CHINESE -> "由于日本气象厅公开 JSON/AMeDAS 不含各站点能见度实测值，日本地区显示 Open-Meteo 数值模型的水平能见度估算值（km，未获取时显示参考基准值）。"
                    AppLanguage.TRADITIONAL_CHINESE -> "由於日本氣象廳公開 JSON/AMeDAS 不含各測站能見度實測值，日本地區顯示 Open-Meteo 數值模型的水平能見度估算值（km，未取得時顯示參考基準值）。"
                    AppLanguage.SPANISH -> "Los datos públicos JMA/AMeDAS no incluyen visibilidad por estación; en Japón se muestra la visibilidad horizontal estimada por el modelo numérico Open-Meteo (o valor de referencia si no está disponible)."
                    AppLanguage.FRENCH -> "Les flux publics JMA/AMeDAS n'incluent pas la visibilité par station ; au Japon, la visibilité horizontale estimée par le modèle Open-Meteo est affichée (ou une valeur de référence si indisponible)."
                    AppLanguage.PORTUGUESE -> "Os dados públicos JMA/AMeDAS não incluem visibilidade por estação; no Japão é exibida a visibilidade horizontal estimada pelo modelo Open-Meteo (ou valor de referência quando indisponível)."
                    AppLanguage.RUSSIAN -> "Публичные данные JMA/AMeDAS не содержат видимость по станциям, поэтому для Японии отображается расчётная видимость модели Open-Meteo в км (или базовый ориентир при недоступности)."
                    AppLanguage.VIETNAMESE -> "Dữ liệu công khai JMA/AMeDAS không có tầm nhìn từng trạm, nên tại Nhật Bản hiển thị tầm nhìn ngang ước tính từ mô hình Open-Meteo (hoặc mức tham khảo khi không có dữ liệu)."
                    AppLanguage.ITALIAN -> "I flussi pubblici JMA/AMeDAS non includono la visibilità per stazione; in Giappone viene mostrata la visibilità orizzontale stimata dal modello Open-Meteo (o un valore di riferimento se non disponibile)."
                    AppLanguage.ENGLISH -> "Public JMA/AMeDAS feeds do not include per-station visibility, so Japan displays Open-Meteo numerical model horizontal visibility in km (falling back to a reference baseline when unavailable)."
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 数値気象モデルが算出する相対湿度・エアロゾル・降水減衰を考慮した水平視程推計値（km）を表示しています。"
                    AppLanguage.KOREAN -> "Open-Meteo 수치 기상 모델이 산출한 상대 습도·에어로졸·강수 감쇠 반영 수평 가시거리 추정치(km)를 표시합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "显示 Open-Meteo 数值气象模型结合湿度、气溶胶与降水衰减计算的水平能见度估算值（km）。"
                    AppLanguage.TRADITIONAL_CHINESE -> "顯示 Open-Meteo 數值氣象模型結合濕度、氣溶膠與降水衰減計算的水平能見度估算值（km）。"
                    AppLanguage.SPANISH -> "Muestra la visibilidad horizontal estimada (km) por los modelos numéricos de Open-Meteo."
                    AppLanguage.FRENCH -> "Affiche la visibilité horizontale estimée (km) issue des modèles numériques d'Open-Meteo."
                    AppLanguage.PORTUGUESE -> "Exibe a visibilidade horizontal estimada (km) dos modelos numéricos do Open-Meteo."
                    AppLanguage.RUSSIAN -> "Отображает расчётную горизонтальную видимость (км) по численным моделям Open-Meteo."
                    AppLanguage.VIETNAMESE -> "Hiển thị tầm nhìn ngang ước tính (km) từ các mô hình số của Open-Meteo."
                    AppLanguage.ITALIAN -> "Mostra la visibilità orizzontale stimata (km) dai modelli numerici di Open-Meteo."
                    AppLanguage.ENGLISH -> "Displays estimated horizontal visibility (km) produced by Open-Meteo numerical weather models."
                }
            }
        }

        DetailMetricType.PRECIPITATION -> {
            sourceTitle = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> if (hasOpenMeteo) "気象庁 (JMA) アメダス・ナウキャスト ＆ Open-Meteo 補完" else "気象庁 (JMA) アメダス・高解像度ナウキャスト"
                    AppLanguage.KOREAN -> if (hasOpenMeteo) "일본 기상청 (JMA) AMeDAS·나우캐스트 및 Open-Meteo 보완" else "일본 기상청 (JMA) AMeDAS 및 고해상도 나우캐스트"
                    AppLanguage.SIMPLIFIED_CHINESE -> if (hasOpenMeteo) "日本气象厅 (JMA) AMeDAS·临近预报与 Open-Meteo 补充" else "日本气象厅 (JMA) AMeDAS与高分辨率降水临近预报"
                    AppLanguage.TRADITIONAL_CHINESE -> if (hasOpenMeteo) "日本氣象廳 (JMA) AMeDAS·臨近預報與 Open-Meteo 補充" else "日本氣象廳 (JMA) AMeDAS與高解析度降水臨近預報"
                    AppLanguage.SPANISH -> if (hasOpenMeteo) "JMA AMeDAS / Nowcast y complemento Open-Meteo" else "Pluviómetros AMeDAS de JMA y nowcast"
                    AppLanguage.FRENCH -> if (hasOpenMeteo) "JMA AMeDAS / Nowcast et complément Open-Meteo" else "Pluviomètres AMeDAS de JMA et nowcast"
                    AppLanguage.PORTUGUESE -> if (hasOpenMeteo) "JMA AMeDAS / Nowcast e complemento Open-Meteo" else "Pluviômetros AMeDAS da JMA e nowcast"
                    AppLanguage.RUSSIAN -> if (hasOpenMeteo) "JMA AMeDAS / Nowcast и дополнение Open-Meteo" else "Осадкомеры JMA AMeDAS и nowcast"
                    AppLanguage.VIETNAMESE -> if (hasOpenMeteo) "JMA AMeDAS / Nowcast & bổ sung Open-Meteo" else "Trạm đo mưa JMA AMeDAS & nowcast"
                    AppLanguage.ITALIAN -> if (hasOpenMeteo) "JMA AMeDAS / Nowcast e integrazione Open-Meteo" else "Pluviometri AMeDAS JMA e nowcast"
                    AppLanguage.ENGLISH -> if (hasOpenMeteo) "JMA AMeDAS / Nowcast & Open-Meteo Supplement" else "JMA AMeDAS Gauges & High-Res Nowcast"
                }
                isUs -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 降水モデル ＆ RainViewer / NOAA"
                    AppLanguage.KOREAN -> "Open-Meteo 강수 모델 및 RainViewer / NOAA"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 降水模型与 RainViewer / NOAA"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 降水模型與 RainViewer / NOAA"
                    AppLanguage.SPANISH -> "Modelos de precipitación Open-Meteo y RainViewer / NOAA"
                    AppLanguage.FRENCH -> "Modèles de précipitations Open-Meteo et RainViewer / NOAA"
                    AppLanguage.PORTUGUESE -> "Modelos de precipitação Open-Meteo e RainViewer / NOAA"
                    AppLanguage.RUSSIAN -> "Модели осадков Open-Meteo и RainViewer / NOAA"
                    AppLanguage.VIETNAMESE -> "Mô hình mưa Open-Meteo & RainViewer / NOAA"
                    AppLanguage.ITALIAN -> "Modelli di precipitazione Open-Meteo e RainViewer / NOAA"
                    AppLanguage.ENGLISH -> "Open-Meteo Precipitation & RainViewer / NOAA"
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo 降水数値モデル (ECMWF 等) ＆ RainViewer"
                    AppLanguage.KOREAN -> "Open-Meteo 강수 수치 모델 (ECMWF 등) 및 RainViewer"
                    AppLanguage.SIMPLIFIED_CHINESE -> "Open-Meteo 降水数值模型 (ECMWF 等) 与 RainViewer"
                    AppLanguage.TRADITIONAL_CHINESE -> "Open-Meteo 降水數值模型 (ECMWF 等) 與 RainViewer"
                    AppLanguage.SPANISH -> "Modelos Open-Meteo (ECMWF, etc.) y radar RainViewer"
                    AppLanguage.FRENCH -> "Modèles Open-Meteo (ECMWF, etc.) et radar RainViewer"
                    AppLanguage.PORTUGUESE -> "Modelos Open-Meteo (ECMWF, etc.) e radar RainViewer"
                    AppLanguage.RUSSIAN -> "Модели Open-Meteo (ECMWF и др.) и радар RainViewer"
                    AppLanguage.VIETNAMESE -> "Mô hình Open-Meteo (ECMWF, v.v.) & radar RainViewer"
                    AppLanguage.ITALIAN -> "Modelli Open-Meteo (ECMWF, ecc.) e radar RainViewer"
                    AppLanguage.ENGLISH -> "Open-Meteo Numerical Models (ECMWF, etc.) & RainViewer"
                }
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "降水量実測・公開ナウキャスト ＆ 時間別推定値"
                AppLanguage.KOREAN -> "강수량 실측 · 공개 나우캐스트 및 시간별 추정치"
                AppLanguage.SIMPLIFIED_CHINESE -> "实测降水量・公开临近预报与逐小时估算"
                AppLanguage.TRADITIONAL_CHINESE -> "實測降水量・公開臨近預報與逐小時估算"
                AppLanguage.SPANISH -> "Lluvia medida, nowcast público y estimaciones horarias"
                AppLanguage.FRENCH -> "Pluie mesurée, nowcast public et estimations horaires"
                AppLanguage.PORTUGUESE -> "Chuva medida, nowcast público e estimativas horárias"
                AppLanguage.RUSSIAN -> "Осадки, публичный nowcast и почасовые оценки"
                AppLanguage.VIETNAMESE -> "Lượng mưa đo được, nowcast công khai & ước tính theo giờ"
                AppLanguage.ITALIAN -> "Pioggia misurata, nowcast pubblico e stime orarie"
                AppLanguage.ENGLISH -> "Measured Rain, Public Nowcast & Hourly Estimates"
            }
            sourceDetail = when {
                isJapan && !usesOpenMeteoFallbackInJapan -> when (language) {
                    AppLanguage.JAPANESE -> "実況は気象庁アメダス雨量計および高解像度降水ナウキャスト公開タイルを使用し、翌日以降の7日間時間別降水量は Open-Meteo 補完値または予報天気コード・降水確率からのアプリ内推定値（mm/h目安）を表示しています。"
                    AppLanguage.KOREAN -> "실황은 일본 기상청 AMeDAS 우량계 및 고해상도 나우캐스트 공개 타일을 사용하며, 이후 시간별 강수량은 Open-Meteo 보완값 또는 예보 코드·강수확률 기반 앱 내 추정치(참고 mm/h)를 표시합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "实况采用日本气象厅 AMeDAS 雨量计与高分辨率降水临近预报瓦片；后续逐小时降水量使用 Open-Meteo 补充数据或由应用根据预报天气代码与降水概率估算的参考值。"
                    AppLanguage.TRADITIONAL_CHINESE -> "實況採用日本氣象廳 AMeDAS 雨量計與高解析度降水臨近預報圖磚；後續逐小時降水量使用 Open-Meteo 補充資料或由應用依預報代碼與降雨機率估算的參考值。"
                    AppLanguage.SPANISH -> "Las lluvias actuales usan pluviómetros AMeDAS de JMA y teselas de nowcast; las horas futuras sin radar muestran datos Open-Meteo o estimaciones en la app según el código del tiempo y la probabilidad."
                    AppLanguage.FRENCH -> "Les pluies actuelles utilisent les pluviomètres AMeDAS de JMA et les tuiles nowcast ; les heures sans radar affichent Open-Meteo ou des estimations calculées dans l'app selon le code météo et la probabilité."
                    AppLanguage.PORTUGUESE -> "A chuva atual usa pluviômetros AMeDAS da JMA e blocos nowcast; horas futuras sem radar exibem Open-Meteo ou estimativas no app por código do tempo e probabilidade."
                    AppLanguage.RUSSIAN -> "Текущие осадки основаны на данных JMA AMeDAS и тайлах nowcast; будущие часы без радара дополняются Open-Meteo или оценочными значениями приложения по коду погоды и вероятности."
                    AppLanguage.VIETNAMESE -> "Mưa hiện tại dùng trạm đo JMA AMeDAS và lớp nowcast; các giờ sau khi thiếu radar sẽ dùng dữ liệu Open-Meteo hoặc ước tính trong ứng dụng từ mã thời tiết và xác suất mưa."
                    AppLanguage.ITALIAN -> "La pioggia attuale usa i pluviometri AMeDAS JMA e i tile nowcast; le ore future senza radar mostrano Open-Meteo o stime calcolate dall'app in base a codice meteo e probabilità."
                    AppLanguage.ENGLISH -> "Current rain uses JMA AMeDAS gauges and JMA High-Res Nowcast tiles; future or uncovered hourly mm/h values use Open-Meteo supplements or app-estimated heuristics derived from forecast weather codes and PoP."
                }
                else -> when (language) {
                    AppLanguage.JAPANESE -> "Open-Meteo の 15分/1時間数値予報モデル値および RainViewer 公開レーダータイルをもとに降水推移を表示しています。データ欠損時は予報値からアプリ内で目安値を補完します。"
                    AppLanguage.KOREAN -> "Open-Meteo의 15분/1시간 수치 예보 모델 값과 RainViewer 공개 레이더 타일을 바탕으로 강수 추이를 표시하며, 결측 시 예보값에서 앱 내 참고치를 보완합니다."
                    AppLanguage.SIMPLIFIED_CHINESE -> "基于 Open-Meteo 的 15 分钟/逐小时数值模型与 RainViewer 公开雷达瓦片展示降水变化，缺失时由应用根据预报数据进行参考估算。"
                    AppLanguage.TRADITIONAL_CHINESE -> "基於 Open-Meteo 的 15 分鐘/逐小時數值模型與 RainViewer 公開雷達圖磚展示降水變化，缺漏時由應用依預報資料進行參考估算。"
                    AppLanguage.SPANISH -> "Muestra la evolución de la lluvia mediante modelos numéricos de Open-Meteo y teselas públicas de radar RainViewer; los vacíos se estiman en la app a partir del pronóstico."
                    AppLanguage.FRENCH -> "Affiche l'évolution des précipitations via les modèles numériques Open-Meteo et les tuiles radar publiques RainViewer ; les lacunes sont estimées localement à partir des prévisions."
                    AppLanguage.PORTUGUESE -> "Exibe a tendência de chuva com modelos numéricos do Open-Meteo e blocos públicos de radar RainViewer; lacunas são estimadas no app a partir da previsão."
                    AppLanguage.RUSSIAN -> "Показывает динамику осадков по численным моделям Open-Meteo и публичным радарным тайлам RainViewer; при пропусках значения ориентировочно оцениваются по прогнозу."
                    AppLanguage.VIETNAMESE -> "Hiển thị diễn biến mưa từ mô hình số Open-Meteo và lớp radar công khai RainViewer; khi thiếu dữ liệu sẽ ước tính tham khảo từ dự báo."
                    AppLanguage.ITALIAN -> "Mostra l'andamento delle precipitazioni dai modelli numerici Open-Meteo e dai tile radar pubblici RainViewer; eventuali lacune sono stimate dall'app dalle previsioni."
                    AppLanguage.ENGLISH -> "Displays precipitation trends using Open-Meteo 15-min/hourly numerical models and public RainViewer radar tiles, with app-computed forecast estimates when radar points are absent."
                }
            }
        }

        DetailMetricType.FEELS_LIKE -> {
            sourceTitle = when (language) {
                AppLanguage.JAPANESE -> "端末内算出（豪州気象局 BOM 体感温度式）"
                AppLanguage.KOREAN -> "기기 내 산출 (호주 기상청 BOM 체감 온도 공식)"
                AppLanguage.SIMPLIFIED_CHINESE -> "端侧计算（澳大利亚气象局 BOM 体感温度公式）"
                AppLanguage.TRADITIONAL_CHINESE -> "端側計算（澳洲氣象局 BOM 體感溫度公式）"
                AppLanguage.SPANISH -> "Cálculo local (fórmula AT del BOM australiano)"
                AppLanguage.FRENCH -> "Calcul local (formule AT du BOM australien)"
                AppLanguage.PORTUGUESE -> "Cálculo local (fórmula AT do BOM australiano)"
                AppLanguage.RUSSIAN -> "Локальный расчёт (формула AT австралийского BOM)"
                AppLanguage.VIETNAMESE -> "Tính toán trên thiết bị (công thức AT của BOM Úc)"
                AppLanguage.ITALIAN -> "Calcolo sul dispositivo (formula AT del BOM australiano)"
                AppLanguage.ENGLISH -> "On-Device Calculation (Australian BOM AT Formula)"
            }
            sourceSubtitle = when (language) {
                AppLanguage.JAPANESE -> "取得済みの気温・相対湿度・風速からアプリ内で算出"
                AppLanguage.KOREAN -> "수신된 기온 · 상대 습도 · 풍속으로 앱 내 산출"
                AppLanguage.SIMPLIFIED_CHINESE -> "由已获取的气温・相对湿度・风速在端侧计算"
                AppLanguage.TRADITIONAL_CHINESE -> "由已取得的氣溫・相對濕度・風速於端側計算"
                AppLanguage.SPANISH -> "Derivada en la app desde temperatura, humedad y viento"
                AppLanguage.FRENCH -> "Calculée dans l'app depuis température, humidité et vent"
                AppLanguage.PORTUGUESE -> "Derivada no app a partir de temperatura, umidade e vento"
                AppLanguage.RUSSIAN -> "Рассчитывается приложением из температуры, влажности и ветра"
                AppLanguage.VIETNAMESE -> "Tự tính từ nhiệt độ, độ ẩm và gió đã thu thập"
                AppLanguage.ITALIAN -> "Derivata dall'app da temperatura, umidità e vento"
                AppLanguage.ENGLISH -> "Derived on-device from retrieved temperature, humidity & wind"
            }
            sourceDetail = when (language) {
                AppLanguage.JAPANESE -> "取得した気温・湿度・風速データをもとに、オーストラリア気象局 (BOM) の Apparent Temperature 公式（海外地点は Open-Meteo 提供の apparent_temperature も併用）を用いてアプリ内で算出しています。"
                AppLanguage.KOREAN -> "수신된 기온·습도·풍속 데이터를 바탕으로 호주 기상청 (BOM)의 Apparent Temperature 공식(해외 지역은 Open-Meteo 제공 apparent_temperature 병용)을 사용해 앱 내에서 산출합니다."
                AppLanguage.SIMPLIFIED_CHINESE -> "基于已获取的气温、湿度与风速数据，在端侧应用澳大利亚气象局 (BOM) 的 Apparent Temperature 公式计算（海外地区亦可结合 Open-Meteo 提供的体感温度）。"
                AppLanguage.TRADITIONAL_CHINESE -> "基於已取得的氣溫、濕度與風速資料，在端側應用澳洲氣象局 (BOM) 的 Apparent Temperature 公式計算（海外地區亦可結合 Open-Meteo 提供的體感溫度）。"
                AppLanguage.SPANISH -> "Calculada en el dispositivo mediante la fórmula de temperatura aparente del Bureau of Meteorology de Australia a partir de los datos obtenidos (o apparent_temperature de Open-Meteo)."
                AppLanguage.FRENCH -> "Calculée sur l'appareil avec la formule de température apparente du BOM australien à partir des données obtenues (ou apparent_temperature d'Open-Meteo)."
                AppLanguage.PORTUGUESE -> "Calculada no dispositivo pela fórmula de temperatura aparente do BOM da Austrália com os dados obtidos (ou apparent_temperature do Open-Meteo)."
                AppLanguage.RUSSIAN -> "Рассчитывается на устройстве по формуле ощущаемой температуры австралийского BOM на основе полученных данных (или apparent_temperature от Open-Meteo)."
                AppLanguage.VIETNAMESE -> "Được tính trên thiết bị theo công thức Nhiệt độ cảm nhận của BOM Úc từ dữ liệu đã thu thập (hoặc apparent_temperature từ Open-Meteo)."
                AppLanguage.ITALIAN -> "Calcolata sul dispositivo con la formula della temperatura apparente del BOM australiano dai dati acquisiti (o apparent_temperature di Open-Meteo)."
                AppLanguage.ENGLISH -> "Derived on-device using the Australian BOM Apparent Temperature equation from retrieved temperature, humidity, and wind speed (or Open-Meteo apparent_temperature outside Japan)."
            }
        }
    }

    val headerLabel = when (language) {
        AppLanguage.JAPANESE -> "情報ソース ＆ 算出手法"
        AppLanguage.KOREAN -> "데이터 출처 및 산출 방식"
        AppLanguage.SIMPLIFIED_CHINESE -> "信息来源与计算方法"
        AppLanguage.TRADITIONAL_CHINESE -> "資料來源與計算方法"
        AppLanguage.SPANISH -> "Fuente de datos y metodología"
        AppLanguage.FRENCH -> "Source de données et méthodologie"
        AppLanguage.PORTUGUESE -> "Fonte de dados e metodologia"
        AppLanguage.RUSSIAN -> "Источник данных и методика"
        AppLanguage.VIETNAMESE -> "Nguồn dữ liệu & Phương pháp"
        AppLanguage.ITALIAN -> "Fonte dati e metodologia"
        AppLanguage.ENGLISH -> "Data Source & Methodology"
    }

    val hasOfficialAgencyFeed = (isJapan && !usesOpenMeteoFallbackInJapan && metricType in setOf(
        DetailMetricType.WIND,
        DetailMetricType.HUMIDITY,
        DetailMetricType.PRESSURE,
        DetailMetricType.PRECIPITATION
    )) || (isUs && metricType in setOf(
        DetailMetricType.WIND,
        DetailMetricType.HUMIDITY,
        DetailMetricType.PRESSURE
    ))

    val verifiedBadge = if (hasOfficialAgencyFeed) {
        when (language) {
            AppLanguage.JAPANESE -> "公開機関データ併用"
            AppLanguage.KOREAN -> "공공 기상 데이터 병용"
            AppLanguage.SIMPLIFIED_CHINESE -> "含公共气象机构数据"
            AppLanguage.TRADITIONAL_CHINESE -> "含公共氣象機構資料"
            AppLanguage.SPANISH -> "Incluye datos públicos oficiales"
            AppLanguage.FRENCH -> "Inclut données publiques officielles"
            AppLanguage.PORTUGUESE -> "Inclui dados públicos oficiais"
            AppLanguage.RUSSIAN -> "Включает данные метеослужб"
            AppLanguage.VIETNAMESE -> "Có dữ liệu cơ quan khí tượng"
            AppLanguage.ITALIAN -> "Include dati pubblici ufficiali"
            AppLanguage.ENGLISH -> "Includes Public Agency Data"
        }
    } else {
        when (language) {
            AppLanguage.JAPANESE -> "公開データ・端末内算出"
            AppLanguage.KOREAN -> "공개 데이터 · 앱 내 산출"
            AppLanguage.SIMPLIFIED_CHINESE -> "公开数据与端侧计算"
            AppLanguage.TRADITIONAL_CHINESE -> "公開資料與端側計算"
            AppLanguage.SPANISH -> "Datos públicos y cálculo local"
            AppLanguage.FRENCH -> "Données publiques et calcul local"
            AppLanguage.PORTUGUESE -> "Dados públicos e cálculo local"
            AppLanguage.RUSSIAN -> "Открытые данные и расчёт"
            AppLanguage.VIETNAMESE -> "Dữ liệu công khai & tự tính"
            AppLanguage.ITALIAN -> "Dati pubblici e calcolo locale"
            AppLanguage.ENGLISH -> "Public Data & On-Device Calc"
        }
    }

    val updatedText = when (language) {
        AppLanguage.JAPANESE -> "取得時刻: ${weather?.lastUpdatedTime ?: "リアルタイム"}"
        AppLanguage.KOREAN -> "관측 시각: ${weather?.lastUpdatedTime ?: "실시간"}"
        AppLanguage.SIMPLIFIED_CHINESE -> "获取时间: ${weather?.lastUpdatedTime ?: "实时"}"
        AppLanguage.TRADITIONAL_CHINESE -> "擷取時間: ${weather?.lastUpdatedTime ?: "即時"}"
        AppLanguage.SPANISH -> "Observado: ${weather?.lastUpdatedTime ?: "En vivo"}"
        AppLanguage.FRENCH -> "Observé : ${weather?.lastUpdatedTime ?: "En direct"}"
        AppLanguage.PORTUGUESE -> "Observado: ${weather?.lastUpdatedTime ?: "Ao vivo"}"
        AppLanguage.RUSSIAN -> "Наблюдение: ${weather?.lastUpdatedTime ?: "В реальном времени"}"
        AppLanguage.VIETNAMESE -> "Quan trắc: ${weather?.lastUpdatedTime ?: "Trực tiếp"}"
        AppLanguage.ITALIAN -> "Rilevato: ${weather?.lastUpdatedTime ?: "In diretta"}"
        AppLanguage.ENGLISH -> "Observed: ${weather?.lastUpdatedTime ?: "Live"}"
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = getDetailCardColor(colorScheme = colorScheme)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // ヘッダー行: Verified アイコン + タイトル + バッジ
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hasOfficialAgencyFeed) Icons.Rounded.Verified else Icons.Rounded.Public,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = GoogleSansFlex,
                        color = colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = verifiedBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = GoogleSansFlex,
                            color = colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 提供元メイン名
            Text(
                text = sourceTitle,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                fontFamily = GoogleSansFlex,
                color = colorScheme.onSurface
            )

            // サブタイトル
            Text(
                text = sourceSubtitle,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                fontFamily = GoogleSansFlex,
                color = colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 詳細解説
            Text(
                text = sourceDetail,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = GoogleSansFlex,
                color = colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            // フッター行: 取得時刻
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = updatedText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontFamily = GoogleSansFlex,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
    }
}
