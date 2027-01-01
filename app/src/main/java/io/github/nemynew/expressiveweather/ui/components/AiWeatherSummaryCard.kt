package io.github.nemynew.expressiveweather.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import io.github.nemynew.expressiveweather.data.AiChatSourceTarget
import io.github.nemynew.expressiveweather.data.AiCoreSummaryState
import io.github.nemynew.expressiveweather.data.AiCoreWeatherSummaryEngine
import io.github.nemynew.expressiveweather.data.AiSummarySource
import io.github.nemynew.expressiveweather.data.AiWeatherChatSessionStore
import io.github.nemynew.expressiveweather.data.AiWeatherContextBuilder
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherCondition
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex
import io.github.nemynew.expressiveweather.theme.WeatherAtmosphereTheme
import io.github.nemynew.expressiveweather.ui.haptics.ExpressiveHapticPattern
import io.github.nemynew.expressiveweather.ui.haptics.LocalExpressiveHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Android AICore 専用のオンデバイス AI 天気サマリー＆チャットカード（Material 3 Expressive）。
 *
 * - ルールベースのフォールバック生成は一切表示しない。
 * - AICore 非搭載・非対応・推論失敗時（[AiCoreSummaryState.Unavailable]）はカード自体を完全に非表示とする。
 * - サマリー本文の下にアウトラインなしのトーンピル型クイック質問チップとチャット起動バーを配置し、
 *   タップで [AiWeatherChatSheet] を開く。
 */
@Composable
fun AiWeatherSummaryCard(
    weather: WeatherData,
    temperatureUnit: TemperatureUnit,
    windSpeedUnit: WindSpeedUnit,
    atmosphere: WeatherAtmosphereTheme,
    condition: WeatherCondition,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    isTileMode: Boolean = false,
    isEditMode: Boolean = false,
    onHideInEditMode: (() -> Unit)? = null,
    onNavigateSource: (AiChatSourceTarget) -> Unit = {}
) {
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val colorScheme = MaterialTheme.colorScheme
    val expressHaptics = LocalExpressiveHaptics.current
    val scope = rememberCoroutineScope()

    val cacheKey = remember(weather, language, temperatureUnit, windSpeedUnit) {
        AiCoreWeatherSummaryEngine.buildCacheKey(weather, language, temperatureUnit, windSpeedUnit)
    }

    val showLoadingPlaceholder = remember(context) {
        AiCoreWeatherSummaryEngine.shouldShowLoadingTileImmediately(context)
    }

    // 都市・言語が同じ間の軽微な気象更新（キャッシュ→最新API反映等）では既存要約を維持し、
    // タイルが一度消えたりシマーへ点滅するラグを防ぐ
    var summaryState by remember(weather.city.id, language, temperatureUnit, windSpeedUnit) {
        mutableStateOf<AiCoreSummaryState>(
            AiCoreWeatherSummaryEngine.getCachedReadyState(
                weather = weather,
                language = language,
                temperatureUnit = temperatureUnit,
                windSpeedUnit = windSpeedUnit,
                context = context
            ) ?: if (showLoadingPlaceholder) {
                AiCoreSummaryState.Generating
            } else {
                AiCoreSummaryState.Checking
            }
        )
    }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    var showChatSheet by remember { mutableStateOf(false) }
    var pendingInitialQuestion by remember { mutableStateOf<String?>(null) }
    var activeChatCount by remember(weather.city.id) {
        mutableIntStateOf(AiWeatherChatSessionStore.getMessages(weather.city.id).count { !it.isStreaming && !it.isError })
    }

    val quickQuestions = remember(weather, language) {
        AiWeatherContextBuilder.buildQuickQuestionSuggestions(weather, language)
    }

    LaunchedEffect(cacheKey) {
        downloadJob?.cancel()
        val cachedHit = AiCoreWeatherSummaryEngine.getCachedReadyState(
            weather = weather,
            language = language,
            temperatureUnit = temperatureUnit,
            windSpeedUnit = windSpeedUnit,
            context = context
        )
        if (cachedHit != null) {
            summaryState = cachedHit
            return@LaunchedEffect
        }
        val keepExistingReady = summaryState is AiCoreSummaryState.Ready
        AiCoreWeatherSummaryEngine.observeSummaryGeneration(
            context = context,
            weather = weather,
            language = language,
            temperatureUnit = temperatureUnit,
            windSpeedUnit = windSpeedUnit,
            forceRefresh = false
        ).collect { state ->
            // 既に同都市の要約が表示済みなら、バックグラウンド再生成中の Checking/Generating で上書きしない
            if (keepExistingReady && (state is AiCoreSummaryState.Checking || state is AiCoreSummaryState.Generating)) {
                return@collect
            }
            summaryState = state
        }
    }

    val canRenderCard = when (val s = summaryState) {
        is AiCoreSummaryState.Ready -> s.source == AiSummarySource.AICORE_GEMINI_NANO && s.summary.isNotBlank()
        AiCoreSummaryState.Generating,
        AiCoreSummaryState.DownloadRequired,
        is AiCoreSummaryState.Downloading -> true
        AiCoreSummaryState.Checking -> showLoadingPlaceholder
        AiCoreSummaryState.Idle,
        AiCoreSummaryState.Unavailable -> false
    }
    if (!canRenderCard) return

    val isDark = io.github.nemynew.expressiveweather.theme.LocalDarkTheme.current
    val cardShape = RoundedCornerShape(28.dp)
    val cardColor = getFrostedCardColor(
        isFrosted = isFrostedGlassEnabled,
        isDark = isDark,
        colorScheme = colorScheme
    )
    val cardBorder = if (isEditMode && onHideInEditMode != null) {
        BorderStroke(1.5.dp, colorScheme.primary.copy(alpha = 0.65f))
    } else {
        getFrostedCardBorder(
            isFrosted = isFrostedGlassEnabled,
            isDark = isDark
        )
    }

    val canOpenChat = !isEditMode && (
        summaryState is AiCoreSummaryState.Ready ||
            summaryState is AiCoreSummaryState.Generating ||
            (summaryState is AiCoreSummaryState.Checking && showLoadingPlaceholder)
    )
    val openChat: (String?) -> Unit = { question ->
        expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
        pendingInitialQuestion = question
        showChatSheet = true
    }

    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = cardBorder,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .frostedGlassEffect(
                hazeState = hazeState,
                isFrosted = isFrostedGlassEnabled,
                shape = cardShape
            )
    ) {
        Box(
            modifier = Modifier
                .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .clip(cardShape)
                .then(
                    if (canOpenChat) {
                        Modifier.clickable { openChat(null) }
                    } else {
                        Modifier
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .then(if (isTileMode) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                    .padding(
                        start = if (isTileMode) 16.dp else 18.dp,
                        end = if (isEditMode && onHideInEditMode != null) 46.dp else if (isTileMode) 16.dp else 18.dp,
                        top = if (isTileMode) 14.dp else 15.dp,
                        bottom = if (isTileMode) 14.dp else 15.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isTileMode) 8.dp else 10.dp)
            ) {
                // 本文エリア（ヘッダーなし・タイル全体タップでチャット画面を開く）
                when (val state = summaryState) {
                    AiCoreSummaryState.DownloadRequired -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = aiDownloadPromptText(language),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = GoogleSansFlex,
                                color = colorScheme.onSurfaceVariant,
                                lineHeight = 19.sp
                            )
                            FilledTonalButton(
                                onClick = {
                                    expressHaptics.toggle(true)
                                    downloadJob?.cancel()
                                    downloadJob = scope.launch {
                                        AiCoreWeatherSummaryEngine.downloadModelAndGenerate(
                                            context = context,
                                            weather = weather,
                                            language = language,
                                            temperatureUnit = temperatureUnit,
                                            windSpeedUnit = windSpeedUnit
                                        ).collect { next ->
                                            summaryState = next
                                        }
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = colorScheme.primaryContainer,
                                    contentColor = colorScheme.onPrimaryContainer
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = aiDownloadModelText(language),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = GoogleSansFlex,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    is AiCoreSummaryState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val mb = state.bytesDownloaded / (1024f * 1024f)
                            Text(
                                text = if (mb > 0.1f) {
                                    "${aiDownloadingText(language)} (${String.format(java.util.Locale.US, "%.1f", mb)} MB)"
                                } else {
                                    aiDownloadingText(language)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape),
                                color = colorScheme.primary,
                                trackColor = colorScheme.surfaceContainerHighest
                            )
                        }
                    }

                    AiCoreSummaryState.Checking,
                    AiCoreSummaryState.Generating,
                    is AiCoreSummaryState.Ready -> {
                        val readyText = (state as? AiCoreSummaryState.Ready)?.summary
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // ロード中シマー⇔要約テキストのみを滑らかにクロスフェード（チップとチャットバーはフレーム0から固定表示）
                            AnimatedContent(
                                targetState = readyText,
                                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                                label = "aiWeatherSummaryTextSlot"
                            ) { text ->
                                if (text.isNullOrBlank()) {
                                    AiSummaryLoadingShimmer(label = aiGeneratingText(language))
                                } else {
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = GoogleSansFlex,
                                        color = colorScheme.onSurface.copy(alpha = 0.93f),
                                        lineHeight = 21.sp,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.heightIn(min = 42.dp)
                                    )
                                }
                            }

                            if (!isEditMode) {
                                // アウトラインなしのトーンピル型クイック質問チップ（左右端を滑らかにフェード）
                                if (quickQuestions.isNotEmpty()) {
                                    val cardChipsListState = rememberLazyListState()
                                    LazyRow(
                                        state = cardChipsListState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .lazyRowHorizontalFade(cardChipsListState, fadeWidth = 22.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(quickQuestions, key = { it }) { question ->
                                            Surface(
                                                shape = CircleShape,
                                                color = colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { openChat(question) }
                                            ) {
                                                Text(
                                                    text = question,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontFamily = GoogleSansFlex,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }

                                // Material 3 Expressive ピル型チャット起動バー（アウトラインなし）
                                AiChatLauncherBar(
                                    language = language,
                                    activeMessageCount = activeChatCount,
                                    onClick = { openChat(null) }
                                )
                            }
                        }
                    }

                    AiCoreSummaryState.Idle,
                    AiCoreSummaryState.Unavailable -> Unit
                }
            }

            if (isEditMode && onHideInEditMode != null) {
                Surface(
                    shape = CircleShape,
                    color = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable {
                            expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                            onHideInEditMode()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Hide weather summary",
                            tint = colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showChatSheet) {
        val readySummary = (summaryState as? AiCoreSummaryState.Ready)?.summary
        AiWeatherChatSheet(
            weather = weather,
            temperatureUnit = temperatureUnit,
            windSpeedUnit = windSpeedUnit,
            initialSummary = readySummary,
            initialQuestion = pendingInitialQuestion,
            onInitialQuestionConsumed = { pendingInitialQuestion = null },
            onMessagesCountChanged = { count -> activeChatCount = count },
            onNavigateSource = onNavigateSource,
            onDismiss = {
                showChatSheet = false
                pendingInitialQuestion = null
            }
        )
    }
}

@Composable
private fun AiChatLauncherBar(
    language: AppLanguage,
    activeMessageCount: Int,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = if (activeMessageCount > 0) {
                    aiChatContinueLabel(language)
                } else {
                    aiChatInputPlaceholder(language)
                },
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = GoogleSansFlex,
                fontWeight = if (activeMessageCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                color = if (activeMessageCount > 0) {
                    colorScheme.onSurface
                } else {
                    colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = aiChatSheetTitle(language),
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun AiSummaryLoadingShimmer(label: String) {
    val colorScheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "aiSummaryShimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.32f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )
    val barBrush = Brush.horizontalGradient(
        listOf(
            colorScheme.primaryContainer.copy(alpha = alpha),
            colorScheme.surfaceContainerHighest.copy(alpha = alpha * 0.8f)
        )
    )
    Column(
        modifier = Modifier.heightIn(min = 42.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
            fontFamily = GoogleSansFlex,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .height(10.dp)
                .clip(CircleShape)
                .background(barBrush)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.64f)
                .height(10.dp)
                .clip(CircleShape)
                .background(barBrush)
        )
    }
}

private fun aiChatContinueLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "チャットの続きを開く"
    AppLanguage.KOREAN -> "채팅 이어서 하기"
    AppLanguage.SIMPLIFIED_CHINESE -> "继续天气对话"
    AppLanguage.TRADITIONAL_CHINESE -> "繼續天氣對話"
    AppLanguage.ENGLISH -> "Continue weather chat"
    AppLanguage.SPANISH -> "Continuar chat del clima"
    AppLanguage.FRENCH -> "Reprendre le chat météo"
    AppLanguage.PORTUGUESE -> "Continuar chat de clima"
    AppLanguage.RUSSIAN -> "Продолжить чат о погоде"
    AppLanguage.VIETNAMESE -> "Tiếp tục trò chuyện thời tiết"
    AppLanguage.ITALIAN -> "Continua chat meteo"
}

fun aiSummaryTitle(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "天気サマリー"
    AppLanguage.KOREAN -> "날씨 요약"
    AppLanguage.SIMPLIFIED_CHINESE -> "天气摘要"
    AppLanguage.TRADITIONAL_CHINESE -> "天氣摘要"
    AppLanguage.ENGLISH -> "Weather Summary"
    AppLanguage.SPANISH -> "Resumen del clima"
    AppLanguage.FRENCH -> "Résumé météo"
    AppLanguage.PORTUGUESE -> "Resumo de clima"
    AppLanguage.RUSSIAN -> "Сводка погоды"
    AppLanguage.VIETNAMESE -> "Tóm tắt thời tiết"
    AppLanguage.ITALIAN -> "Riepilogo meteo"
}

private fun aiGeneratingText(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "最新の気象データを要約中…"
    AppLanguage.KOREAN -> "최신 기상 데이터를 요약 중…"
    AppLanguage.SIMPLIFIED_CHINESE -> "正在总结最新气象数据…"
    AppLanguage.TRADITIONAL_CHINESE -> "正在摘要最新氣象資料…"
    AppLanguage.ENGLISH -> "Summarizing live weather data…"
    AppLanguage.SPANISH -> "Resumiendo datos del clima…"
    AppLanguage.FRENCH -> "Synthèse des données météo…"
    AppLanguage.PORTUGUESE -> "Resumindo dados do clima…"
    AppLanguage.RUSSIAN -> "Подготовка сводки погоды…"
    AppLanguage.VIETNAMESE -> "Đang tóm tắt dữ liệu thời tiết…"
    AppLanguage.ITALIAN -> "Sintesi dei dati meteo…"
}

private fun aiDownloadPromptText(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "天気サマリーとチャットを利用するには、端末内モデルのダウンロードが必要です。"
    AppLanguage.KOREAN -> "날씨 요약 및 채팅을 사용하려면 온디바이스 모델을 다운로드해야 합니다."
    AppLanguage.SIMPLIFIED_CHINESE -> "需下载端侧模型才能使用天气摘要与对话。"
    AppLanguage.TRADITIONAL_CHINESE -> "需下載裝置端模型才能使用天氣摘要與對話。"
    AppLanguage.ENGLISH -> "Download the on-device model to use weather summaries and chat."
    AppLanguage.SPANISH -> "Descarga el modelo local para usar los resúmenes y el chat."
    AppLanguage.FRENCH -> "Téléchargez le modèle local pour utiliser les résumés et le chat météo."
    AppLanguage.PORTUGUESE -> "Baixe o modelo local para usar resumos e chat meteorológico."
    AppLanguage.RUSSIAN -> "Загрузите локальную модель для сводок и чата о погоде."
    AppLanguage.VIETNAMESE -> "Tải mô hình trên thiết bị để dùng tóm tắt và trò chuyện thời tiết."
    AppLanguage.ITALIAN -> "Scarica il modello locale per usare riepiloghi e chat meteo."
}

private fun aiDownloadModelText(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "モデルをダウンロード"
    AppLanguage.KOREAN -> "모델 다운로드"
    AppLanguage.SIMPLIFIED_CHINESE -> "下载模型"
    AppLanguage.TRADITIONAL_CHINESE -> "下載模型"
    AppLanguage.ENGLISH -> "Download model"
    AppLanguage.SPANISH -> "Descargar modelo"
    AppLanguage.FRENCH -> "Télécharger le modèle"
    AppLanguage.PORTUGUESE -> "Baixar modelo"
    AppLanguage.RUSSIAN -> "Загрузить модель"
    AppLanguage.VIETNAMESE -> "Tải mô hình"
    AppLanguage.ITALIAN -> "Scarica modello"
}

private fun aiDownloadingText(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "モデルをダウンロード中"
    AppLanguage.KOREAN -> "모델 다운로드 중"
    AppLanguage.SIMPLIFIED_CHINESE -> "正在下载模型"
    AppLanguage.TRADITIONAL_CHINESE -> "正在下載模型"
    AppLanguage.ENGLISH -> "Downloading model"
    AppLanguage.SPANISH -> "Descargando modelo"
    AppLanguage.FRENCH -> "Téléchargement du modèle"
    AppLanguage.PORTUGUESE -> "Baixando modelo"
    AppLanguage.RUSSIAN -> "Загрузка модели"
    AppLanguage.VIETNAMESE -> "Đang tải mô hình"
    AppLanguage.ITALIAN -> "Download modello"
}
