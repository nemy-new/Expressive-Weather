package io.github.nemynew.expressiveweather.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WeatherRepository
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.data.local.WeatherDatabase
import io.github.nemynew.expressiveweather.data.localizedName
import io.github.nemynew.expressiveweather.theme.ExpressiveWeatherTheme
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex
import io.github.nemynew.expressiveweather.theme.ThemePreset
import io.github.nemynew.expressiveweather.ui.components.WeatherIconHelper
import io.github.nemynew.expressiveweather.util.LocaleUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * ホーム画面ウィジェットの配置時／再設定用 Activity (Material 3 Expressive)
 */
class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleUtils.applyLocaleToContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocaleUtils.applyLocaleToActivity(this)
        enableEdgeToEdge()

        setResult(RESULT_CANCELED)
        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val db = WeatherDatabase.getInstance(applicationContext)
        val repo = WeatherRepository(
            weatherDao = db.weatherDao(),
            savedCityDao = db.savedCityDao(),
            context = applicationContext
        )

        val providerInfo = AppWidgetManager.getInstance(applicationContext)?.getAppWidgetInfo(appWidgetId)
        val isCompactWidget = (providerInfo?.provider?.className == WeatherWidgetCompactProvider::class.java.name) ||
            (io.github.nemynew.expressiveweather.BuildConfig.DEBUG && intent?.getBooleanExtra("preview_compact", false) == true)
        val isWeeklyWidget = (providerInfo?.provider?.className == WeatherWidgetWeeklyProvider::class.java.name) ||
            (io.github.nemynew.expressiveweather.BuildConfig.DEBUG && intent?.getBooleanExtra("preview_weekly", false) == true)
        val isShapeWidget = (providerInfo?.provider?.className == WeatherWidgetShapeProvider::class.java.name) ||
            (io.github.nemynew.expressiveweather.BuildConfig.DEBUG && intent?.getBooleanExtra("preview_shape", false) == true)
        val isRadarWidget = (providerInfo?.provider?.className == WeatherWidgetRadarProvider::class.java.name) ||
            (io.github.nemynew.expressiveweather.BuildConfig.DEBUG && intent?.getBooleanExtra("preview_radar", false) == true)
        val isClockWidget = (providerInfo?.provider?.className == WeatherWidgetClockProvider::class.java.name) ||
            (io.github.nemynew.expressiveweather.BuildConfig.DEBUG && intent?.getBooleanExtra("preview_clock", false) == true)
        val defaultStyle = WidgetStyle.MATERIAL_YOU
        val initialConfig = WidgetPreferences.getConfig(applicationContext, appWidgetId, defaultStyle)
        val language = repo.getLanguage()
        val tempUnit = repo.getTemperatureUnit()
        val windUnit = repo.getWindSpeedUnit()
        val fallbackCurrent = repo.resolveFallbackCurrentCity()

        setContent {
            ExpressiveWeatherTheme(
                language = language,
                themePreset = ThemePreset.SYSTEM,
                weatherAdaptiveColor = false
            ) {
                WidgetConfigScreen(
                    initialConfig = initialConfig,
                    isCompactWidget = isCompactWidget,
                    isWeeklyWidget = isWeeklyWidget,
                    isShapeWidget = isShapeWidget,
                    isRadarWidget = isRadarWidget,
                    isClockWidget = isClockWidget,
                    language = language,
                    tempUnit = tempUnit,
                    windUnit = windUnit,
                    fallbackCurrentCity = fallbackCurrent,
                    repository = repo,
                    onCancel = { finish() },
                    onSave = { finalConfig ->
                        WidgetPreferences.saveConfig(applicationContext, finalConfig)
                        if (!WeatherRepository.isSetupCompleted(applicationContext)) {
                            finalConfig.pinnedCity?.let { pinned ->
                                repo.setLastSelectedCity(pinned)
                            }
                            WeatherRepository.setSetupCompleted(applicationContext, true)
                        }
                        WidgetClockTicker.syncWithActiveWidgets(applicationContext)
                        WidgetRefreshWorker.ensurePeriodicSchedule(applicationContext)
                        WidgetRefreshWorker.enqueueRefresh(applicationContext, appWidgetId)
                        WeatherWidgetUpdater.updateWidgetAsync(
                            context = applicationContext,
                            appWidgetId = appWidgetId,
                            fetchIfMissing = true
                        )
                        val resultValue = Intent().apply {
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        }
                        setResult(RESULT_OK, resultValue)
                        finish()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WidgetConfigScreen(
    initialConfig: WidgetConfig,
    isCompactWidget: Boolean,
    isWeeklyWidget: Boolean,
    isShapeWidget: Boolean,
    isRadarWidget: Boolean,
    isClockWidget: Boolean,
    language: AppLanguage,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit,
    fallbackCurrentCity: City,
    repository: WeatherRepository,
    onCancel: () -> Unit,
    onSave: (WidgetConfig) -> Unit
) {
    val scope = rememberCoroutineScope()
    var useCurrentLocation by remember { mutableStateOf(initialConfig.useCurrentLocation) }
    var selectedCity by remember { mutableStateOf(initialConfig.pinnedCity) }
    var selectedStyle by remember { mutableStateOf(initialConfig.style) }
    var glassOpacity by remember { mutableFloatStateOf(initialConfig.glassOpacity.coerceIn(0.15f, 0.95f)) }
    var selectedShape by remember { mutableStateOf(initialConfig.shapeType) }
    var showCityOnClock by remember { mutableStateOf(initialConfig.showCityOnClock) }
    var useGoogleSansClockFont by remember { mutableStateOf(initialConfig.useGoogleSansClockFont) }
    var showLocationIcon by remember { mutableStateOf(initialConfig.showLocationIcon) }

    var savedCities by remember { mutableStateOf<List<City>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<City>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var previewWeather by remember { mutableStateOf<WeatherData?>(null) }

    LaunchedEffect(Unit) {
        savedCities = repository.getAllSavedCities()
    }

    LaunchedEffect(searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isBlank()) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(180)
        searchResults = repository.searchCities(trimmed, language)
        isSearching = false
    }

    val activeTargetCity = if (useCurrentLocation || selectedCity == null) fallbackCurrentCity else selectedCity!!
    LaunchedEffect(activeTargetCity) {
        previewWeather = repository.getCachedWeatherOrNull(activeTargetCity)
    }

    val draftConfig = WidgetConfig(
        appWidgetId = initialConfig.appWidgetId,
        useCurrentLocation = useCurrentLocation,
        pinnedCity = if (useCurrentLocation) null else selectedCity,
        style = selectedStyle,
        showAlertsAndNowcast = false,
        showRefreshButton = false,
        shapeType = selectedShape,
        showCityOnShape = false,
        showCityOnClock = showCityOnClock,
        useGoogleSansClockFont = useGoogleSansClockFont,
        glassOpacity = glassOpacity,
        showLocationIcon = showLocationIcon
    )

    val titleText = when (language) {
        AppLanguage.JAPANESE -> "ウィジェット設定"
        AppLanguage.KOREAN -> "위젯 설정"
        AppLanguage.ENGLISH -> "Widget Settings"
        AppLanguage.SIMPLIFIED_CHINESE -> "微件设置"
        AppLanguage.TRADITIONAL_CHINESE -> "小工具設定"
        AppLanguage.SPANISH -> "Ajustes del widget"
        AppLanguage.FRENCH -> "Paramètres du widget"
        AppLanguage.PORTUGUESE -> "Configurações do widget"
        AppLanguage.RUSSIAN -> "Настройки виджета"
        AppLanguage.VIETNAMESE -> "Cài đặt tiện ích"
        AppLanguage.ITALIAN -> "Impostazioni widget"
    }
    val locationSectionTitle = when (language) {
        AppLanguage.JAPANESE -> "表示する地域"
        AppLanguage.KOREAN -> "표시할 지역"
        AppLanguage.ENGLISH -> "Location"
        AppLanguage.SIMPLIFIED_CHINESE -> "显示地区"
        AppLanguage.TRADITIONAL_CHINESE -> "顯示地區"
        AppLanguage.SPANISH -> "Ubicación"
        AppLanguage.FRENCH -> "Lieu"
        AppLanguage.PORTUGUESE -> "Localização"
        AppLanguage.RUSSIAN -> "Местоположение"
        AppLanguage.VIETNAMESE -> "Vị trí"
        AppLanguage.ITALIAN -> "Posizione"
    }
    val currentLocLabel = when (language) {
        AppLanguage.JAPANESE -> "現在地 (GPS自動追従)"
        AppLanguage.KOREAN -> "현재 위치 (GPS 자동 감지)"
        AppLanguage.ENGLISH -> "Current Location (Auto GPS)"
        AppLanguage.SIMPLIFIED_CHINESE -> "当前位置（自动定位）"
        AppLanguage.TRADITIONAL_CHINESE -> "目前位置（自動定位）"
        AppLanguage.SPANISH -> "Ubicación actual (GPS automático)"
        AppLanguage.FRENCH -> "Position actuelle (GPS auto)"
        AppLanguage.PORTUGUESE -> "Localização atual (GPS automático)"
        AppLanguage.RUSSIAN -> "Текущее место (Авто GPS)"
        AppLanguage.VIETNAMESE -> "Vị trí hiện tại (Tự động GPS)"
        AppLanguage.ITALIAN -> "Posizione attuale (GPS auto)"
    }
    val styleSectionTitle = when (language) {
        AppLanguage.JAPANESE -> "外観スタイル"
        AppLanguage.KOREAN -> "위젯 스타일"
        AppLanguage.ENGLISH -> "Appearance Style"
        AppLanguage.SIMPLIFIED_CHINESE -> "外观样式"
        AppLanguage.TRADITIONAL_CHINESE -> "外觀樣式"
        AppLanguage.SPANISH -> "Estilo de apariencia"
        AppLanguage.FRENCH -> "Style d'apparence"
        AppLanguage.PORTUGUESE -> "Estilo de aparência"
        AppLanguage.RUSSIAN -> "Стиль оформления"
        AppLanguage.VIETNAMESE -> "Kiểu giao diện"
        AppLanguage.ITALIAN -> "Stile aspetto"
    }
    val optionsSectionTitle = when (language) {
        AppLanguage.JAPANESE -> "表示オプション"
        AppLanguage.KOREAN -> "표시 옵션"
        AppLanguage.ENGLISH -> "Display Options"
        AppLanguage.SIMPLIFIED_CHINESE -> "显示选项"
        AppLanguage.TRADITIONAL_CHINESE -> "顯示選項"
        AppLanguage.SPANISH -> "Opciones de visualización"
        AppLanguage.FRENCH -> "Options d'affichage"
        AppLanguage.PORTUGUESE -> "Opções de exibição"
        AppLanguage.RUSSIAN -> "Параметры отображения"
        AppLanguage.VIETNAMESE -> "Tùy chọn hiển thị"
        AppLanguage.ITALIAN -> "Opzioni di visualizzazione"
    }
    val alertToggleLabel = when (language) {
        AppLanguage.JAPANESE -> "雨雲接近・キキクル警報を表示"
        AppLanguage.KOREAN -> "강수 실시간 예보 및 기상 특보 표시"
        AppLanguage.ENGLISH -> "Show Rain Nowcast & Alerts"
        AppLanguage.SIMPLIFIED_CHINESE -> "显示降雨临近与灾害预警"
        AppLanguage.TRADITIONAL_CHINESE -> "顯示降雨即時預報與災害警報"
        AppLanguage.SPANISH -> "Mostrar alertas y previsión de lluvia"
        AppLanguage.FRENCH -> "Afficher alertes et pluie imminente"
        AppLanguage.PORTUGUESE -> "Mostrar alertas e previsão de chuva"
        AppLanguage.RUSSIAN -> "Показывать осадки и оповещения"
        AppLanguage.VIETNAMESE -> "Hiển thị dự báo mưa & cảnh báo"
        AppLanguage.ITALIAN -> "Mostra allerte e previsioni pioggia"
    }
    val refreshToggleLabel = when (language) {
        AppLanguage.JAPANESE -> "クイック更新ボタンを表示"
        AppLanguage.KOREAN -> "빠른 새로고침 버튼 표시"
        AppLanguage.ENGLISH -> "Show Quick Refresh Button"
        AppLanguage.SIMPLIFIED_CHINESE -> "显示快速刷新按钮"
        AppLanguage.TRADITIONAL_CHINESE -> "顯示快速重新整理按鈕"
        AppLanguage.SPANISH -> "Mostrar botón de actualización rápida"
        AppLanguage.FRENCH -> "Afficher le bouton d'actualisation rapide"
        AppLanguage.PORTUGUESE -> "Mostrar botão de atualização rápida"
        AppLanguage.RUSSIAN -> "Кнопка быстрого обновления"
        AppLanguage.VIETNAMESE -> "Hiển thị nút làm mới nhanh"
        AppLanguage.ITALIAN -> "Mostra pulsante aggiornamento rapido"
    }
    val searchPlaceholder = when (language) {
        AppLanguage.JAPANESE -> "都市名を検索して固定…"
        AppLanguage.KOREAN -> "도시를 검색하여 고정…"
        AppLanguage.ENGLISH -> "Search a city to pin…"
        AppLanguage.SIMPLIFIED_CHINESE -> "搜索城市并固定…"
        AppLanguage.TRADITIONAL_CHINESE -> "搜尋城市並固定…"
        AppLanguage.SPANISH -> "Buscar una ciudad para fijar…"
        AppLanguage.FRENCH -> "Rechercher une ville à épingler…"
        AppLanguage.PORTUGUESE -> "Pesquisar uma cidade para fixar…"
        AppLanguage.RUSSIAN -> "Поиск города для закрепления…"
        AppLanguage.VIETNAMESE -> "Tìm thành phố để ghim…"
        AppLanguage.ITALIAN -> "Cerca una città da fissare…"
    }
    val applyText = when (language) {
        AppLanguage.JAPANESE -> "ウィジェットを適用"
        AppLanguage.KOREAN -> "위젯 적용"
        AppLanguage.ENGLISH -> "Apply Widget"
        AppLanguage.SIMPLIFIED_CHINESE -> "应用微件"
        AppLanguage.TRADITIONAL_CHINESE -> "套用小工具"
        AppLanguage.SPANISH -> "Aplicar widget"
        AppLanguage.FRENCH -> "Appliquer le widget"
        AppLanguage.PORTUGUESE -> "Aplicar widget"
        AppLanguage.RUSSIAN -> "Применить виджет"
        AppLanguage.VIETNAMESE -> "Áp dụng tiện ích"
        AppLanguage.ITALIAN -> "Applica widget"
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = titleText,
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        val closeDesc = when (language) {
                            AppLanguage.JAPANESE -> "閉じる"
                            AppLanguage.KOREAN -> "닫기"
                            AppLanguage.ENGLISH -> "Close"
                            AppLanguage.SIMPLIFIED_CHINESE -> "关闭"
                            AppLanguage.TRADITIONAL_CHINESE -> "關閉"
                            AppLanguage.SPANISH -> "Cerrar"
                            AppLanguage.FRENCH -> "Fermer"
                            AppLanguage.PORTUGUESE -> "Fechar"
                            AppLanguage.RUSSIAN -> "Закрыть"
                            AppLanguage.VIETNAMESE -> "Đóng"
                            AppLanguage.ITALIAN -> "Chiudi"
                        }
                        Icon(Icons.Rounded.Close, contentDescription = closeDesc)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Button(
                        onClick = { onSave(draftConfig) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(
                            text = applyText,
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Live Interactive Preview Card
            item {
                when {
                    isShapeWidget -> {
                        WidgetShapeLivePreviewCard(
                            config = draftConfig,
                            weather = previewWeather,
                            fallbackCity = activeTargetCity,
                            language = language,
                            tempUnit = tempUnit,
                            windUnit = windUnit
                        )
                    }
                    isRadarWidget -> {
                        WidgetRadarLivePreviewCard(
                            config = draftConfig,
                            weather = previewWeather,
                            fallbackCity = activeTargetCity,
                            language = language,
                            tempUnit = tempUnit,
                            windUnit = windUnit
                        )
                    }
                    isClockWidget -> {
                        WidgetClockLivePreviewCard(
                            config = draftConfig,
                            weather = previewWeather,
                            fallbackCity = activeTargetCity,
                            language = language,
                            tempUnit = tempUnit,
                            windUnit = windUnit
                        )
                    }
                    isCompactWidget -> {
                        WidgetCompactLivePreviewCard(
                            config = draftConfig,
                            weather = previewWeather,
                            fallbackCity = activeTargetCity,
                            language = language,
                            tempUnit = tempUnit,
                            windUnit = windUnit
                        )
                    }
                    isWeeklyWidget -> {
                        WidgetWeeklyLivePreviewCard(
                            config = draftConfig,
                            weather = previewWeather,
                            fallbackCity = activeTargetCity,
                            language = language,
                            tempUnit = tempUnit,
                            windUnit = windUnit
                        )
                    }
                    else -> {
                        WidgetLivePreviewCard(
                            config = draftConfig,
                            weather = previewWeather,
                            fallbackCity = activeTargetCity,
                            language = language,
                            tempUnit = tempUnit,
                            windUnit = windUnit
                        )
                    }
                }
            }

            // 1.5 Material Shape Picker (Shape ウィジェット用)
            if (isShapeWidget) {
                item {
                    val shapeSectionTitle = when (language) {
                        AppLanguage.JAPANESE -> "Material Shape の形"
                        AppLanguage.KOREAN -> "Material Shape 도형"
                        AppLanguage.ENGLISH -> "Material Shape"
                        AppLanguage.SIMPLIFIED_CHINESE -> "Material Shape 形状"
                        AppLanguage.TRADITIONAL_CHINESE -> "Material Shape 形狀"
                        AppLanguage.SPANISH -> "Forma Material"
                        AppLanguage.FRENCH -> "Forme Material"
                        AppLanguage.PORTUGUESE -> "Forma Material"
                        AppLanguage.RUSSIAN -> "Форма Material"
                        AppLanguage.VIETNAMESE -> "Hình khối Material"
                        AppLanguage.ITALIAN -> "Forma Material"
                    }
                    SectionHeader(icon = Icons.Rounded.AutoAwesome, title = shapeSectionTitle)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MaterialWidgetShape.entries.forEach { shape ->
                            FilterChip(
                                selected = selectedShape == shape,
                                onClick = { selectedShape = shape },
                                label = { Text(shape.getDisplayName(language)) }
                            )
                        }
                    }
                }
            }

            // 2. Style Selector
            item {
                SectionHeader(icon = Icons.Rounded.Palette, title = styleSectionTitle)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetStyle.entries.forEach { style ->
                        val isSelected = style == selectedStyle
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .selectable(
                                    selected = isSelected,
                                    onClick = { selectedStyle = style },
                                    role = Role.RadioButton
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.getDisplayName(language),
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = style.getDescription(language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = selectedStyle == WidgetStyle.FROSTED_GLASS) {
                    val opacityTitle = when (language) {
                        AppLanguage.JAPANESE -> "半透明の不透明度（透明度調整）"
                        AppLanguage.KOREAN -> "반투명 불투명도"
                        AppLanguage.ENGLISH -> "Translucent Opacity"
                        AppLanguage.SIMPLIFIED_CHINESE -> "半透明不透明度"
                        AppLanguage.TRADITIONAL_CHINESE -> "半透明不透明度"
                        AppLanguage.SPANISH -> "Opacidad translúcida"
                        AppLanguage.FRENCH -> "Opacité translucide"
                        AppLanguage.PORTUGUESE -> "Opacidade translúcida"
                        AppLanguage.RUSSIAN -> "Непрозрачность"
                        AppLanguage.VIETNAMESE -> "Độ mờ đục"
                        AppLanguage.ITALIAN -> "Opacità traslucida"
                    }
                    val opacityHint = when (language) {
                        AppLanguage.JAPANESE -> "Material You カラーの濃さと透明度を調整します（左：透明寄り / 右：濃いめ）"
                        AppLanguage.KOREAN -> "Material You 색상의 진하기와 투명도를 조절합니다 (왼쪽: 투명 / 오른쪽: 진함)"
                        AppLanguage.ENGLISH -> "Adjust Material You tint density & transparency"
                        AppLanguage.SIMPLIFIED_CHINESE -> "调整 Material You 配色浓度与透明度"
                        AppLanguage.TRADITIONAL_CHINESE -> "調整 Material You 配色濃度與透明度"
                        AppLanguage.SPANISH -> "Ajusta la intensidad y transparencia del color Material You"
                        AppLanguage.FRENCH -> "Ajuste l'intensité et la transparence de la teinte Material You"
                        AppLanguage.PORTUGUESE -> "Ajuste a intensidade e a transparência da cor Material You"
                        AppLanguage.RUSSIAN -> "Настройте насыщенность и прозрачность оттенка Material You"
                        AppLanguage.VIETNAMESE -> "Điều chỉnh độ đậm màu và độ trong suốt của Material You"
                        AppLanguage.ITALIAN -> "Regola intensità e trasparenza del colore Material You"
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = opacityTitle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${(glassOpacity * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = glassOpacity,
                                onValueChange = { glassOpacity = it.coerceIn(0.15f, 0.95f) },
                                valueRange = 0.15f..0.95f
                            )
                            Text(
                                text = opacityHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 時計フォント切替トグル（時計＋天気ウィジェット専用）
                if (isClockWidget) {
                    val clockFontTitle = when (language) {
                        AppLanguage.JAPANESE -> "時計に Google Sans Flex を使用"
                        AppLanguage.KOREAN -> "시계에 Google Sans Flex 사용"
                        AppLanguage.ENGLISH -> "Use Google Sans Flex for clock"
                        AppLanguage.SIMPLIFIED_CHINESE -> "时钟使用 Google Sans Flex"
                        AppLanguage.TRADITIONAL_CHINESE -> "時鐘使用 Google Sans Flex"
                        AppLanguage.SPANISH -> "Usar Google Sans Flex para el reloj"
                        AppLanguage.FRENCH -> "Utiliser Google Sans Flex pour l'horloge"
                        AppLanguage.PORTUGUESE -> "Usar Google Sans Flex no relógio"
                        AppLanguage.RUSSIAN -> "Использовать Google Sans Flex для часов"
                        AppLanguage.VIETNAMESE -> "Dùng Google Sans Flex cho đồng hồ"
                        AppLanguage.ITALIAN -> "Usa Google Sans Flex per l'orologio"
                    }
                    val clockFontDesc = when (language) {
                        AppLanguage.JAPANESE -> "オフ（推奨）：OSネイティブ時計で遅延ゼロ（PixelではGoogle Sans）／オン：丸みのあるGoogle Sans Flexで表示（省電力時に数分遅れる場合があります）"
                        AppLanguage.KOREAN -> "끄기(권장): OS 기본 시계로 지연 없음(Pixel에서는 Google Sans) / 켜기: 둥근 Google Sans Flex 표시(절전 모드에서 몇 분 지연될 수 있음)"
                        AppLanguage.ENGLISH -> "Off (Recommended): Zero-lag OS native clock (Google Sans on Pixel) / On: Rounded Google Sans Flex (may lag slightly during power saving)"
                        AppLanguage.SIMPLIFIED_CHINESE -> "关闭（推荐）：系统原生时钟零延迟（Pixel 使用 Google Sans）／开启：圆润 Google Sans Flex 显示（省电模式下可能延迟几分钟）"
                        AppLanguage.TRADITIONAL_CHINESE -> "關閉（建議）：系統原生時鐘零延遲（Pixel 使用 Google Sans）／開啟：圓潤 Google Sans Flex 顯示（省電模式下可能延遲幾分鐘）"
                        AppLanguage.SPANISH -> "Desactivado (recomendado): reloj nativo sin retraso (Google Sans en Pixel) / Activado: Google Sans Flex redondeado (puede retrasarse en ahorro de energía)"
                        AppLanguage.FRENCH -> "Désactivé (recommandé) : horloge native sans retard (Google Sans sur Pixel) / Activé : Google Sans Flex arrondi (peut prendre du retard en économie d'énergie)"
                        AppLanguage.PORTUGUESE -> "Desativado (recomendado): relógio nativo sem atraso (Google Sans no Pixel) / Ativado: Google Sans Flex arredondado (pode atrasar na economia de energia)"
                        AppLanguage.RUSSIAN -> "Выкл. (рекомендуется): системные часы без задержек (Google Sans на Pixel) / Вкл.: округлый Google Sans Flex (возможна задержка в энергосбережении)"
                        AppLanguage.VIETNAMESE -> "Tắt (Khuyên dùng): đồng hồ hệ thống không trễ (Google Sans trên Pixel) / Bật: Google Sans Flex bo tròn (có thể trễ nhẹ khi tiết kiệm pin)"
                        AppLanguage.ITALIAN -> "Disattivo (consigliato): orologio nativo senza ritardi (Google Sans su Pixel) / Attivo: Google Sans Flex arrotondato (può ritardare in risparmio energetico)"
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = clockFontTitle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = clockFontDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = useGoogleSansClockFont,
                                onCheckedChange = { useGoogleSansClockFont = it }
                            )
                        }
                    }
                }
            }

            // 3. Location Selector + Search
            item {
                SectionHeader(icon = Icons.Rounded.LocationOn, title = locationSectionTitle)
                Spacer(Modifier.height(8.dp))

                // 現在地オプション
                LocationChoiceRow(
                    title = currentLocLabel,
                    subtitle = fallbackCurrentCity.localizedName(language),
                    selected = useCurrentLocation,
                    isCurrent = true,
                    onClick = {
                        useCurrentLocation = true
                    }
                )

                // 地点名表示トグル（時計＋天気ウィジェット専用）
                if (isClockWidget) {
                    val showCityTitle = when (language) {
                        AppLanguage.JAPANESE -> "地点名を表示"
                        AppLanguage.KOREAN -> "지역명 표시"
                        AppLanguage.ENGLISH -> "Show location name"
                        AppLanguage.SIMPLIFIED_CHINESE -> "显示地点名称"
                        AppLanguage.TRADITIONAL_CHINESE -> "顯示地點名稱"
                        AppLanguage.SPANISH -> "Mostrar nombre del lugar"
                        AppLanguage.FRENCH -> "Afficher le nom du lieu"
                        AppLanguage.PORTUGUESE -> "Mostrar nome do local"
                        AppLanguage.RUSSIAN -> "Показывать название места"
                        AppLanguage.VIETNAMESE -> "Hiển thị tên địa điểm"
                        AppLanguage.ITALIAN -> "Mostra nome località"
                    }
                    val showCityDesc = when (language) {
                        AppLanguage.JAPANESE -> "天気の下に現在表示している地点名を表示します"
                        AppLanguage.KOREAN -> "날씨 아래에 현재 표시 중인 지역명을 표시합니다"
                        AppLanguage.ENGLISH -> "Shows the weather location name below the weather"
                        AppLanguage.SIMPLIFIED_CHINESE -> "在天气下方显示当前显示的地点名称"
                        AppLanguage.TRADITIONAL_CHINESE -> "在天氣下方顯示目前顯示的地點名稱"
                        AppLanguage.SPANISH -> "Muestra el nombre de la ubicación debajo del clima"
                        AppLanguage.FRENCH -> "Affiche le nom du lieu sous la météo"
                        AppLanguage.PORTUGUESE -> "Exibe o nome da localização abaixo do clima"
                        AppLanguage.RUSSIAN -> "Отображает название местоположения под погодой"
                        AppLanguage.VIETNAMESE -> "Hiển thị tên địa điểm bên dưới phần thời tiết"
                        AppLanguage.ITALIAN -> "Mostra il nome della località sotto il meteo"
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = showCityTitle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = showCityDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = showCityOnClock,
                                onCheckedChange = { showCityOnClock = it }
                            )
                        }
                    }
                }

                // 現在地アイコン表示トグル（現在地選択時のみ・Shapeウィジェット以外・時計ウィジェットは地点名ON時のみ）
                AnimatedVisibility(visible = useCurrentLocation && !isShapeWidget && (!isClockWidget || showCityOnClock)) {
                    val locationIconToggleTitle = when (language) {
                        AppLanguage.JAPANESE -> "現在地アイコンを表示"
                        AppLanguage.KOREAN -> "현재 위치 아이콘 표시"
                        AppLanguage.ENGLISH -> "Show current location icon"
                        AppLanguage.SIMPLIFIED_CHINESE -> "显示当前位置图标"
                        AppLanguage.TRADITIONAL_CHINESE -> "顯示目前位置圖示"
                        AppLanguage.SPANISH -> "Mostrar icono de ubicación actual"
                        AppLanguage.FRENCH -> "Afficher l'icône de position actuelle"
                        AppLanguage.PORTUGUESE -> "Mostrar ícone de localização atual"
                        AppLanguage.RUSSIAN -> "Показывать значок геолокации"
                        AppLanguage.VIETNAMESE -> "Hiển thị biểu tượng vị trí hiện tại"
                        AppLanguage.ITALIAN -> "Mostra icona posizione attuale"
                    }
                    val locationIconToggleDesc = when (language) {
                        AppLanguage.JAPANESE -> "オフにすると都市名の横の現在地マークを非表示にします"
                        AppLanguage.KOREAN -> "끄면 도시 이름 옆의 현재 위치 아이콘을 숨깁니다"
                        AppLanguage.ENGLISH -> "Turn off to hide the GPS icon next to the city name"
                        AppLanguage.SIMPLIFIED_CHINESE -> "关闭后将隐藏城市名旁边的定位图标"
                        AppLanguage.TRADITIONAL_CHINESE -> "關閉後將隱藏城市名稱旁的定位圖示"
                        AppLanguage.SPANISH -> "Desactívalo para ocultar el icono GPS junto a la ciudad"
                        AppLanguage.FRENCH -> "Désactivez pour masquer l'icône GPS à côté de la ville"
                        AppLanguage.PORTUGUESE -> "Desative para ocultar o ícone de GPS ao lado da cidade"
                        AppLanguage.RUSSIAN -> "Выключите, чтобы скрыть значок GPS рядом с городом"
                        AppLanguage.VIETNAMESE -> "Tắt để ẩn biểu tượng GPS bên cạnh tên thành phố"
                        AppLanguage.ITALIAN -> "Disattiva per nascondere l'icona GPS accanto al nome della città"
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = locationIconToggleTitle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = locationIconToggleDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = showLocationIcon,
                                onCheckedChange = { showLocationIcon = it }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // 都市検索バー
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(searchPlaceholder) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                val clearDesc = when (language) {
                                    AppLanguage.JAPANESE -> "検索をクリア"
                                    AppLanguage.KOREAN -> "검색어 지우기"
                                    AppLanguage.ENGLISH -> "Clear search"
                                    AppLanguage.SIMPLIFIED_CHINESE -> "清除搜索"
                                    AppLanguage.TRADITIONAL_CHINESE -> "清除搜尋"
                                    AppLanguage.SPANISH -> "Borrar búsqueda"
                                    AppLanguage.FRENCH -> "Effacer la recherche"
                                    AppLanguage.PORTUGUESE -> "Limpar pesquisa"
                                    AppLanguage.RUSSIAN -> "Очистить поиск"
                                    AppLanguage.VIETNAMESE -> "Xóa tìm kiếm"
                                    AppLanguage.ITALIAN -> "Cancella ricerca"
                                }
                                Icon(Icons.Rounded.Close, contentDescription = clearDesc)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(visible = searchResults.isNotEmpty()) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        searchResults.take(5).forEach { city ->
                            val isSelected = !useCurrentLocation && selectedCity?.id == city.id &&
                                selectedCity?.latitude == city.latitude
                            LocationChoiceRow(
                                title = city.localizedName(language),
                                subtitle = city.country,
                                selected = isSelected,
                                isCurrent = false,
                                onClick = {
                                    useCurrentLocation = false
                                    selectedCity = city
                                    searchQuery = ""
                                    searchResults = emptyList()
                                    scope.launch {
                                        previewWeather = repository.getCachedWeatherOrNull(city)
                                    }
                                }
                            )
                        }
                    }
                }

                // 保存済み都市リスト
                val pinnedExtraCity = selectedCity?.takeIf { sel ->
                    !useCurrentLocation && savedCities.none { it.id == sel.id }
                }
                val selectableCities = listOfNotNull(pinnedExtraCity) + savedCities
                if (selectableCities.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectableCities.forEach { city ->
                            val isSelected = !useCurrentLocation && selectedCity?.id == city.id &&
                                selectedCity?.latitude == city.latitude
                            LocationChoiceRow(
                                title = city.localizedName(language),
                                subtitle = city.country,
                                selected = isSelected,
                                isCurrent = false,
                                onClick = {
                                    useCurrentLocation = false
                                    selectedCity = city
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = GoogleSansFlex,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LocationChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCurrent) Icons.Rounded.MyLocation else Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun WidgetShapeLivePreviewCard(
    config: WidgetConfig,
    weather: WeatherData?,
    fallbackCity: City,
    language: AppLanguage,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val myPalette = remember(context, isDark) {
        WidgetCanvasRenderer.resolveMaterialYouPalette(context, isDark)
    }
    val model = remember(config, weather, fallbackCity, language, tempUnit, windUnit) {
        WidgetUiModelBuilder.build(
            config = config,
            weather = weather,
            language = language,
            temperatureUnit = tempUnit,
            windSpeedUnit = windUnit,
            fallbackCity = fallbackCity
        )
    }
    val previewBitmap = remember(config, model) {
        WidgetMaterialShapeRenderer.renderShapeWidgetBitmap(
            context = context,
            config = config,
            model = model,
            sizePx = 384
        )
    }

    val isTransparent = config.style == WidgetStyle.TRANSPARENT
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .transparentPreviewBackdrop(enabled = isTransparent, isDark = isDark)
            .background(
                when (config.style) {
                    WidgetStyle.FROSTED_GLASS -> Color(myPalette.wallpaperPrimaryColor).copy(alpha = 0.35f)
                    WidgetStyle.TRANSPARENT -> Color.Transparent
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
            )
            .then(
                if (isTransparent) {
                    Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(26.dp)
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = previewBitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .padding(vertical = 18.dp)
                .size(188.dp)
        )
    }
}

private fun Modifier.transparentPreviewBackdrop(
    enabled: Boolean,
    isDark: Boolean
): Modifier = if (!enabled) this else this.drawBehind {
    val tilePx = 10.dp.toPx()
    val tileA = if (isDark) Color(0xFF2D333D) else Color(0xFF8B93A0)
    val tileB = if (isDark) Color(0xFF3A424F) else Color(0xFFA2AAB7)
    val cols = (size.width / tilePx).toInt() + 1
    val rows = (size.height / tilePx).toInt() + 1
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            drawRect(
                color = if ((r + c) % 2 == 0) tileA else tileB,
                topLeft = androidx.compose.ui.geometry.Offset(c * tilePx, r * tilePx),
                size = androidx.compose.ui.geometry.Size(tilePx, tilePx)
            )
        }
    }
}

private data class PreviewSurfaceColors(
    val myPalette: WidgetMaterialYouPalette,
    val isFrosted: Boolean,
    val isTransparent: Boolean,
    val isLightSurface: Boolean,
    val fgPrimary: Color,
    val fgSecondary: Color,
    val popColor: Color,
    val trayBg: Color,
    val activeBoxBg: Color,
    val activeFgPrimary: Color,
    val activeFgSecondary: Color
) {
    val wallpaperBackdrop: Color
        get() = when {
            isFrosted -> Color(myPalette.wallpaperPrimaryColor).copy(alpha = 0.32f)
            else -> Color.Transparent
        }
}

private fun resolvePreviewSurfaceColors(
    myPalette: WidgetMaterialYouPalette,
    config: WidgetConfig,
    isDark: Boolean
): PreviewSurfaceColors {
    val glassOpacity = config.glassOpacity.coerceIn(0.15f, 0.95f)
    val isMaterialYou = config.style == WidgetStyle.MATERIAL_YOU
    val isFrosted = config.style == WidgetStyle.FROSTED_GLASS
    val isTransparent = config.style == WidgetStyle.TRANSPARENT
    val isLightSurface = when (config.style) {
        WidgetStyle.MATERIAL_YOU -> myPalette.isLightSurface
        WidgetStyle.FROSTED_GLASS -> myPalette.isLightSurface && glassOpacity >= 0.55f
        WidgetStyle.TRANSPARENT, WidgetStyle.WEATHER_EXPRESSIVE -> false
    }
    val fgPrimary = if (isMaterialYou || (isFrosted && isLightSurface)) {
        Color(WidgetCanvasRenderer.withAlpha(myPalette.primaryTextColor, 255))
    } else {
        Color.White
    }
    val fgSecondary = if (isMaterialYou || (isFrosted && isLightSurface)) {
        Color(WidgetCanvasRenderer.withAlpha(myPalette.secondaryTextColor, 255))
    } else {
        Color(0xFFF0F4F8)
    }
    val popColor = Color(
        WidgetCanvasRenderer.withAlpha(
            when {
                isMaterialYou || (isFrosted && isLightSurface) -> myPalette.accentColor
                isFrosted -> WidgetCanvasRenderer.blendColors(myPalette.accentColor, android.graphics.Color.WHITE, 0.35f)
                else -> 0xFF90CAF9.toInt()
            },
            255
        )
    )
    val trayBg = when (config.style) {
        WidgetStyle.MATERIAL_YOU -> Color(myPalette.trayColor)
        WidgetStyle.FROSTED_GLASS -> {
            val base = if (isDark) myPalette.trayColor else android.graphics.Color.WHITE
            val alpha = if (isLightSurface) {
                (glassOpacity * 170f).toInt().coerceIn(56, 175)
            } else {
                (glassOpacity * 115f + 34f).toInt().coerceIn(42, 148)
            }
            Color(WidgetCanvasRenderer.withAlpha(base, alpha))
        }
        WidgetStyle.TRANSPARENT -> Color.Transparent
        WidgetStyle.WEATHER_EXPRESSIVE -> Color.White.copy(alpha = 0.16f)
    }
    val activeBoxBg = when (config.style) {
        WidgetStyle.MATERIAL_YOU -> Color(myPalette.primaryContainerColor)
        WidgetStyle.FROSTED_GLASS -> {
            val base = if (isDark) myPalette.primaryContainerColor else android.graphics.Color.WHITE
            val alpha = if (isLightSurface) {
                (glassOpacity * 210f).toInt().coerceIn(85, 220)
            } else {
                (glassOpacity * 145f + 54f).toInt().coerceIn(64, 190)
            }
            Color(WidgetCanvasRenderer.withAlpha(base, alpha))
        }
        WidgetStyle.TRANSPARENT -> Color.White.copy(alpha = 0.18f)
        WidgetStyle.WEATHER_EXPRESSIVE -> Color.White.copy(alpha = 0.28f)
    }
    val activeFgPrimary = if (isMaterialYou || (isFrosted && isLightSurface)) {
        Color(WidgetCanvasRenderer.withAlpha(myPalette.onPrimaryContainerColor, 255))
    } else {
        Color.White
    }
    val activeFgSecondary = if (isMaterialYou || (isFrosted && isLightSurface)) {
        Color(WidgetCanvasRenderer.withAlpha(myPalette.onPrimaryContainerColor, 255))
    } else {
        Color(0xFFECF2F8)
    }
    return PreviewSurfaceColors(
        myPalette = myPalette,
        isFrosted = isFrosted,
        isTransparent = isTransparent,
        isLightSurface = isLightSurface,
        fgPrimary = fgPrimary,
        fgSecondary = fgSecondary,
        popColor = popColor,
        trayBg = trayBg,
        activeBoxBg = activeBoxBg,
        activeFgPrimary = activeFgPrimary,
        activeFgSecondary = activeFgSecondary
    )
}

@Composable
private fun WidgetRadarLivePreviewCard(
    config: WidgetConfig,
    weather: WeatherData?,
    fallbackCity: City,
    language: AppLanguage,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val model = remember(config, weather, fallbackCity, language, tempUnit, windUnit) {
        WidgetUiModelBuilder.build(
            config = config,
            weather = weather,
            language = language,
            temperatureUnit = tempUnit,
            windSpeedUnit = windUnit,
            fallbackCity = fallbackCity
        )
    }
    val myPalette = remember(context, isDark) {
        WidgetCanvasRenderer.resolveMaterialYouPalette(context, isDark)
    }
    val colors = remember(myPalette, config.style, config.glassOpacity, isDark) {
        resolvePreviewSurfaceColors(myPalette, config, isDark)
    }
    val glassOpacity = config.glassOpacity.coerceIn(0.15f, 0.95f)
    val bgBitmap = remember(config.style, glassOpacity, model.condition, model.isDay, isDark, myPalette) {
        WidgetCanvasRenderer.renderBackgroundBitmap(
            context = context,
            sizeTier = WidgetSizeTier.MEDIUM,
            style = config.style,
            condition = model.condition,
            isDay = model.isDay,
            isSystemDark = isDark,
            myPalette = myPalette,
            glassOpacity = glassOpacity
        )
    }

    val effectiveCity = model.targetCity ?: fallbackCity
    var radarBitmap by remember(effectiveCity, isDark, language, myPalette) {
        mutableStateOf(
            WidgetRadarMapRenderer.loadCachedOrFallbackBitmap(
                context = context,
                city = effectiveCity,
                myPalette = myPalette,
                isSystemDark = isDark,
                language = language,
                widthPx = 300,
                heightPx = 240
            )
        )
    }
    var badgeText by remember(effectiveCity, language) {
        mutableStateOf(WidgetRadarMapRenderer.getCachedBadgeText(context, effectiveCity, language))
    }
    LaunchedEffect(effectiveCity, isDark, language, myPalette) {
        val fetched = withContext(Dispatchers.IO) {
            WidgetRadarMapRenderer.fetchAndRenderAndCache(
                context = context,
                city = effectiveCity,
                myPalette = myPalette,
                isSystemDark = isDark,
                language = language,
                forceRefresh = false,
                widthPx = 300,
                heightPx = 240
            )
        }
        radarBitmap = fetched
        badgeText = WidgetRadarMapRenderer.getCachedBadgeText(context, effectiveCity, language)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(RoundedCornerShape(24.dp))
            .transparentPreviewBackdrop(enabled = colors.isTransparent, isDark = isDark)
            .background(colors.wallpaperBackdrop)
            .then(
                if (colors.isTransparent) {
                    Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(24.dp)
                    )
                } else Modifier
            )
    ) {
        if (!colors.isTransparent) {
            Image(
                bitmap = bgBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1.32f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
            ) {
                Image(
                    bitmap = radarBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(myPalette.primaryContainerColor).copy(alpha = 0.92f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = Color(myPalette.onPrimaryContainerColor),
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (model.showLocationIcon) {
                        Icon(
                            Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = colors.fgPrimary,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        text = model.cityName,
                        color = colors.fgPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(WeatherIconHelper.getConditionDrawable(model.condition, model.isDay)),
                        contentDescription = null,
                        tint = Color(WidgetCanvasRenderer.getConditionIconTint(model.condition, model.isDay, colors.isLightSurface)),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = model.currentTempText,
                        color = colors.fgPrimary,
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 32.sp
                    )
                }
                Text(
                    text = if (model.hasData) "${model.conditionLabel}  ${model.highLowText}" else model.conditionLabel,
                    color = colors.fgSecondary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.weight(1f))
                val previewHours = model.hourlyItems.take(3)
                if (previewHours.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        previewHours.forEachIndexed { index, hour ->
                            val isNow = index == 0
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isNow) colors.activeBoxBg else colors.trayBg)
                                    .padding(horizontal = 2.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = hour.timeLabel,
                                    color = if (isNow) colors.activeFgSecondary else colors.fgSecondary,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                                Icon(
                                    painter = painterResource(WeatherIconHelper.getConditionDrawable(hour.condition, hour.isDay)),
                                    contentDescription = null,
                                    tint = Color(
                                        WidgetCanvasRenderer.getConditionIconTint(
                                            hour.condition,
                                            hour.isDay,
                                            colors.isLightSurface
                                        )
                                    ),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = hour.tempText,
                                    color = if (isNow) colors.activeFgPrimary else colors.fgPrimary,
                                    fontFamily = GoogleSansFlex,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun WidgetCompactLivePreviewCard(
    config: WidgetConfig,
    weather: WeatherData?,
    fallbackCity: City,
    language: AppLanguage,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val model = remember(config, weather, fallbackCity, language, tempUnit, windUnit) {
        WidgetUiModelBuilder.build(
            config = config,
            weather = weather,
            language = language,
            temperatureUnit = tempUnit,
            windSpeedUnit = windUnit,
            fallbackCity = fallbackCity
        )
    }

    val glassOpacity = config.glassOpacity.coerceIn(0.15f, 0.95f)
    val myPalette = remember(context, isDark) {
        WidgetCanvasRenderer.resolveMaterialYouPalette(context, isDark)
    }
    val colors = remember(myPalette, config.style, config.glassOpacity, isDark) {
        resolvePreviewSurfaceColors(myPalette, config, isDark)
    }
    val bgBitmap = remember(config.style, glassOpacity, model.condition, model.isDay, isDark, myPalette) {
        WidgetCanvasRenderer.renderBackgroundBitmap(
            context = context,
            sizeTier = WidgetSizeTier.COMPACT,
            style = config.style,
            condition = model.condition,
            isDay = model.isDay,
            isSystemDark = isDark,
            myPalette = myPalette,
            glassOpacity = glassOpacity
        )
    }
    val compactHiLo = if (model.hasData) model.highLowText.substringBefore("・").trim() else model.highLowText

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .transparentPreviewBackdrop(enabled = colors.isTransparent, isDark = isDark)
            .background(
                when {
                    colors.isTransparent -> Color.Transparent
                    colors.isFrosted -> Color(myPalette.wallpaperPrimaryColor).copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                }
            )
            .then(
                if (colors.isTransparent) {
                    Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(26.dp)
                    )
                } else Modifier
            )
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 188.dp, height = 168.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            Image(
                bitmap = bgBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (model.showLocationIcon) {
                        Icon(
                            Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = colors.fgPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = model.cityName,
                        color = colors.fgPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = model.currentTempText,
                        color = colors.fgPrimary,
                        fontFamily = GoogleSansFlex,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 44.sp,
                        maxLines = 1
                    )
                    Icon(
                        painter = painterResource(WeatherIconHelper.getConditionDrawable(model.condition, model.isDay)),
                        contentDescription = null,
                        tint = Color(WidgetCanvasRenderer.getConditionIconTint(model.condition, model.isDay, colors.isLightSurface)),
                        modifier = Modifier.size(44.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = model.conditionLabel,
                        color = colors.fgPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = compactHiLo,
                        color = colors.fgSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetLivePreviewCard(
    config: WidgetConfig,
    weather: WeatherData?,
    fallbackCity: City,
    language: AppLanguage,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val model = remember(config, weather, fallbackCity, language, tempUnit, windUnit) {
        WidgetUiModelBuilder.build(
            config = config,
            weather = weather,
            language = language,
            temperatureUnit = tempUnit,
            windSpeedUnit = windUnit,
            fallbackCity = fallbackCity
        )
    }

    val glassOpacity = config.glassOpacity.coerceIn(0.15f, 0.95f)
    val myPalette = remember(context, isDark) {
        WidgetCanvasRenderer.resolveMaterialYouPalette(context, isDark)
    }
    val colors = remember(myPalette, config.style, config.glassOpacity, isDark) {
        resolvePreviewSurfaceColors(myPalette, config, isDark)
    }
    val isFrosted = colors.isFrosted
    val isLightSurface = colors.isLightSurface
    val bgBitmap = remember(config.style, glassOpacity, model.condition, model.isDay, isDark, myPalette) {
        WidgetCanvasRenderer.renderBackgroundBitmap(
            context = context,
            sizeTier = WidgetSizeTier.MEDIUM,
            style = config.style,
            condition = model.condition,
            isDay = model.isDay,
            isSystemDark = isDark,
            myPalette = myPalette,
            glassOpacity = glassOpacity
        )
    }

    val fgPrimary = colors.fgPrimary
    val fgSecondary = colors.fgSecondary
    val popColor = colors.popColor
    val trayBg = colors.trayBg

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .transparentPreviewBackdrop(enabled = colors.isTransparent, isDark = isDark)
            .background(colors.wallpaperBackdrop)
            .then(
                if (colors.isTransparent) {
                    Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(24.dp)
                    )
                } else Modifier
            )
    ) {
        if (!colors.isTransparent) {
            Image(
                bitmap = bgBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.FillBounds
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (model.showLocationIcon) {
                            Icon(
                                Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = fgPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = model.cityName,
                            color = fgPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                    Text(
                        text = if (model.hasData) "${model.conditionLabel}  ${model.highLowText}" else model.conditionLabel,
                        color = fgSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    )
                }

                Icon(
                    painter = painterResource(WeatherIconHelper.getConditionDrawable(model.condition, model.isDay)),
                    contentDescription = null,
                    tint = Color(WidgetCanvasRenderer.getConditionIconTint(model.condition, model.isDay, isLightSurface)),
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = model.currentTempText,
                    color = fgPrimary,
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 44.sp
                )
            }

            model.alertBanner?.let { banner ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(banner.badgeColorArgb).copy(alpha = 0.90f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "⚠ ${banner.headline}",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            val previewHours = model.hourlyItems.take(5)
            if (previewHours.isNotEmpty()) {
                val activeBoxBg = colors.activeBoxBg
                val activeFgPrimary = colors.activeFgPrimary
                val activeFgSecondary = colors.activeFgSecondary

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    previewHours.forEachIndexed { index, hour ->
                        val isNow = index == 0
                        val itemBg = if (isNow) activeBoxBg else trayBg
                        val itemPrimary = if (isNow) activeFgPrimary else fgPrimary
                        val itemSecondary = if (isNow) activeFgSecondary else fgSecondary
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(itemBg)
                                .padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = hour.timeLabel,
                                color = itemSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium
                            )
                            Spacer(Modifier.height(3.dp))
                            Icon(
                                painter = painterResource(WeatherIconHelper.getConditionDrawable(hour.condition, hour.isDay)),
                                contentDescription = null,
                                tint = Color(WidgetCanvasRenderer.getConditionIconTint(hour.condition, hour.isDay, isLightSurface)),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = hour.precipProbText.ifEmpty { " " },
                                color = popColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = hour.tempText,
                                color = itemPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetWeeklyLivePreviewCard(
    config: WidgetConfig,
    weather: WeatherData?,
    fallbackCity: City,
    language: AppLanguage,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val model = remember(config, weather, fallbackCity, language, tempUnit, windUnit) {
        WidgetUiModelBuilder.build(
            config = config,
            weather = weather,
            language = language,
            temperatureUnit = tempUnit,
            windSpeedUnit = windUnit,
            fallbackCity = fallbackCity
        )
    }

    val glassOpacity = config.glassOpacity.coerceIn(0.15f, 0.95f)
    val myPalette = remember(context, isDark) {
        WidgetCanvasRenderer.resolveMaterialYouPalette(context, isDark)
    }
    val colors = remember(myPalette, config.style, config.glassOpacity, isDark) {
        resolvePreviewSurfaceColors(myPalette, config, isDark)
    }
    val bgBitmap = remember(config.style, glassOpacity, model.condition, model.isDay, isDark, myPalette) {
        WidgetCanvasRenderer.renderBackgroundBitmap(
            context = context,
            sizeTier = WidgetSizeTier.WEEKLY,
            style = config.style,
            condition = model.condition,
            isDay = model.isDay,
            isSystemDark = isDark,
            myPalette = myPalette,
            glassOpacity = glassOpacity
        )
    }

    val fgPrimary = colors.fgPrimary
    val fgSecondary = colors.fgSecondary
    val accentColor = Color(myPalette.accentColor)
    val weekRange = (model.weekMaxTemp - model.weekMinTemp).coerceAtLeast(1).toFloat()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .transparentPreviewBackdrop(enabled = colors.isTransparent, isDark = isDark)
            .background(colors.wallpaperBackdrop)
            .then(
                if (colors.isTransparent) {
                    Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(24.dp)
                    )
                } else Modifier
            )
    ) {
        if (!colors.isTransparent) {
            Image(
                bitmap = bgBitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (model.showLocationIcon) {
                    Icon(
                        Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = fgPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = model.cityName,
                    color = fgPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    painter = painterResource(WeatherIconHelper.getConditionDrawable(model.condition, model.isDay)),
                    contentDescription = null,
                    tint = Color(WidgetCanvasRenderer.getConditionIconTint(model.condition, model.isDay, colors.isLightSurface)),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = model.currentTempText,
                    color = fgPrimary,
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp
                )
            }

            model.alertBanner?.let { banner ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(banner.badgeColorArgb).copy(alpha = 0.90f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "⚠ ${banner.headline}",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            val previewDays = model.dailyItems.take(7)
            if (previewDays.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    previewDays.forEach { day ->
                        val startFrac = ((day.minTempVal - model.weekMinTemp) / weekRange).coerceIn(0f, 0.9f)
                        val endFrac = ((day.maxTempVal - model.weekMinTemp) / weekRange).coerceIn(startFrac + 0.1f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = day.dayLabel,
                                color = fgSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(42.dp),
                                maxLines = 1
                            )
                            Icon(
                                painter = painterResource(WeatherIconHelper.getConditionDrawable(day.condition, isDay = true)),
                                contentDescription = null,
                                tint = Color(WidgetCanvasRenderer.getConditionIconTint(day.condition, isDay = true, colors.isLightSurface)),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${day.minTempVal}°",
                                color = fgSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.width(30.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.25f))
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (startFrac > 0.01f) {
                                        Spacer(modifier = Modifier.weight(startFrac))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight((endFrac - startFrac).coerceAtLeast(0.08f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(accentColor)
                                    )
                                    if (1f - endFrac > 0.01f) {
                                        Spacer(modifier = Modifier.weight(1f - endFrac))
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${day.maxTempVal}°",
                                color = fgPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(30.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetClockLivePreviewCard(
    config: WidgetConfig,
    weather: WeatherData?,
    fallbackCity: City,
    language: AppLanguage,
    tempUnit: TemperatureUnit,
    windUnit: WindSpeedUnit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val model = remember(config, weather, fallbackCity, language, tempUnit, windUnit) {
        WidgetUiModelBuilder.build(
            config = config,
            weather = weather,
            language = language,
            temperatureUnit = tempUnit,
            windSpeedUnit = windUnit,
            fallbackCity = fallbackCity
        )
    }

    val glassOpacity = config.glassOpacity.coerceIn(0.15f, 0.95f)
    val myPalette = remember(context, isDark) {
        WidgetCanvasRenderer.resolveMaterialYouPalette(context, isDark)
    }
    val colors = remember(myPalette, config.style, config.glassOpacity, isDark) {
        resolvePreviewSurfaceColors(myPalette, config, isDark)
    }
    val bgBitmap = remember(config.style, glassOpacity, model.condition, model.isDay, isDark, myPalette) {
        WidgetCanvasRenderer.renderBackgroundBitmap(
            context = context,
            sizeTier = WidgetSizeTier.MEDIUM,
            style = config.style,
            condition = model.condition,
            isDay = model.isDay,
            isSystemDark = isDark,
            myPalette = myPalette,
            glassOpacity = glassOpacity
        )
    }

    val now = remember { java.util.Date() }
    val is24Hour = remember(context) { android.text.format.DateFormat.is24HourFormat(context) }
    val clockTimeText = remember(now, is24Hour) {
        java.text.SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm", java.util.Locale.getDefault()).format(now)
    }
    val clockDateText = remember(now, language) {
        val pattern = WeatherWidgetUpdater.resolveClockDatePattern(language)
        val locale = java.util.Locale.forLanguageTag(language.code)
        java.text.SimpleDateFormat(pattern, locale).format(now)
    }

    val softShadow = colors.isTransparent || (config.style == WidgetStyle.FROSTED_GLASS && !colors.isLightSurface)
    val primaryColorInt = colors.fgPrimary.toArgb()
    val secondaryColorInt = colors.fgSecondary.toArgb()
    val clockTempText = remember(model.currentTempText, tempUnit) {
        WeatherWidgetUpdater.formatClockTempWithUnit(model.currentTempText, tempUnit)
    }
    val hiLoText = if (model.hasData) model.highLowText else ""
    val dateBitmap = remember(clockDateText, secondaryColorInt, softShadow) {
        WidgetCanvasRenderer.renderGoogleSansTextBitmap(
            context = context,
            text = clockDateText,
            textSizeSp = WeatherWidgetUpdater.WidgetTypography.CLOCK_DATE_SIZE_SP,
            colorArgb = secondaryColorInt,
            fontWeight = WeatherWidgetUpdater.WidgetTypography.CLOCK_DATE_WEIGHT,
            roundness = 100,
            maxWidthDp = 240f,
            softShadow = softShadow,
            autoFitMinTextSizeSp = 14f
        )
    }
    val clockBitmap = remember(clockTimeText, primaryColorInt, softShadow) {
        WidgetCanvasRenderer.renderGoogleSansTextBitmap(
            context = context,
            text = clockTimeText,
            textSizeSp = WeatherWidgetUpdater.WidgetTypography.CLOCK_TIME_SIZE_SP,
            colorArgb = primaryColorInt,
            fontWeight = WeatherWidgetUpdater.WidgetTypography.CLOCK_TIME_WEIGHT,
            roundness = 100,
            letterSpacing = -0.02f,
            maxWidthDp = 240f,
            densityDpi = android.util.DisplayMetrics.DENSITY_420,
            softShadow = softShadow,
            autoFitMinTextSizeSp = 36f
        )
    }
    val tempBitmap = remember(clockTempText, primaryColorInt, softShadow) {
        WidgetCanvasRenderer.renderGoogleSansTextBitmap(
            context = context,
            text = clockTempText,
            textSizeSp = WeatherWidgetUpdater.WidgetTypography.HERO_TEMP_SIZE_SP,
            colorArgb = primaryColorInt,
            fontWeight = WeatherWidgetUpdater.WidgetTypography.TEMP_WEIGHT,
            roundness = 100,
            letterSpacing = -0.02f,
            maxWidthDp = 165f,
            densityDpi = android.util.DisplayMetrics.DENSITY_420,
            softShadow = softShadow,
            autoFitMinTextSizeSp = 30f
        )
    }
    val hiLoBitmap = remember(hiLoText, secondaryColorInt, softShadow) {
        if (hiLoText.isBlank()) null
        else WidgetCanvasRenderer.renderGoogleSansTextBitmap(
            context = context,
            text = hiLoText,
            textSizeSp = WeatherWidgetUpdater.WidgetTypography.SECONDARY_TEXT_SIZE_SP,
            colorArgb = secondaryColorInt,
            fontWeight = WeatherWidgetUpdater.WidgetTypography.SECONDARY_TEXT_WEIGHT,
            roundness = 100,
            maxWidthDp = 190f,
            softShadow = softShadow,
            autoFitMinTextSizeSp = 11f
        )
    }
    val cityBitmap = remember(config.showCityOnClock, model.cityName, secondaryColorInt, softShadow) {
        if (!config.showCityOnClock || model.cityName.isBlank()) null
        else WidgetCanvasRenderer.renderGoogleSansTextBitmap(
            context = context,
            text = model.cityName,
            textSizeSp = WeatherWidgetUpdater.WidgetTypography.CITY_NAME_SIZE_SP,
            colorArgb = secondaryColorInt,
            fontWeight = WeatherWidgetUpdater.WidgetTypography.CITY_NAME_WEIGHT,
            roundness = 100,
            maxWidthDp = 175f,
            softShadow = softShadow,
            autoFitMinTextSizeSp = 11f
        )
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(28.dp))
                .transparentPreviewBackdrop(enabled = colors.isTransparent, isDark = isDark)
                .background(colors.wallpaperBackdrop)
                .then(
                    if (colors.isTransparent) {
                        Modifier.border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            RoundedCornerShape(28.dp)
                        )
                    } else Modifier
                )
        ) {
            if (!colors.isTransparent) {
                Image(
                    bitmap = bgBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.FillBounds
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(146.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.TopEnd),
                        horizontalAlignment = Alignment.End
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                painter = painterResource(
                                    WeatherIconHelper.getConditionDrawable(model.condition, model.isDay)
                                ),
                                contentDescription = model.conditionLabel,
                                tint = Color(
                                    WidgetCanvasRenderer.getConditionIconTint(
                                        model.condition,
                                        model.isDay,
                                        colors.isLightSurface
                                    )
                                ),
                                modifier = Modifier.size(46.dp)
                            )
                            Image(
                                bitmap = tempBitmap.asImageBitmap(),
                                contentDescription = clockTempText,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.height(54.dp)
                            )
                        }
                        if (hiLoBitmap != null) {
                            Spacer(Modifier.height(2.dp))
                            Image(
                                bitmap = hiLoBitmap.asImageBitmap(),
                                contentDescription = hiLoText,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.height(20.dp)
                            )
                        }
                        if (cityBitmap != null) {
                            Spacer(Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (model.showLocationIcon) {
                                    Icon(
                                        Icons.Rounded.MyLocation,
                                        contentDescription = null,
                                        tint = colors.fgSecondary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                Image(
                                    bitmap = cityBitmap.asImageBitmap(),
                                    contentDescription = model.cityName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.height(18.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.align(Alignment.BottomStart),
                        horizontalAlignment = Alignment.Start
                    ) {
                        if (config.useGoogleSansClockFont) {
                            Image(
                                bitmap = dateBitmap.asImageBitmap(),
                                contentDescription = clockDateText,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.height(28.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Image(
                                bitmap = clockBitmap.asImageBitmap(),
                                contentDescription = clockTimeText,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.height(66.dp)
                            )
                        } else {
                            val textShadow = if (softShadow) {
                                androidx.compose.ui.graphics.Shadow(
                                    color = Color(0x73000000),
                                    offset = androidx.compose.ui.geometry.Offset(0f, 3f),
                                    blurRadius = 6f
                                )
                            } else null
                            Text(
                                text = clockDateText,
                                color = colors.fgSecondary,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
                                fontWeight = FontWeight.Medium,
                                fontSize = 20.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = androidx.compose.ui.text.TextStyle(shadow = textShadow)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = clockTimeText,
                                color = colors.fgPrimary,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 56.sp,
                                lineHeight = 58.sp,
                                letterSpacing = (-1.1).sp,
                                maxLines = 1,
                                style = androidx.compose.ui.text.TextStyle(shadow = textShadow)
                            )
                        }
                    }
                }

                model.alertBanner?.let { banner ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(banner.badgeColorArgb).copy(alpha = 0.90f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚠ ${banner.headline}",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
