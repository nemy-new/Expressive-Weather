package io.github.nemynew.expressiveweather.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import io.github.nemynew.expressiveweather.theme.LocalDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nemynew.expressiveweather.data.AiChatFailureReason
import io.github.nemynew.expressiveweather.data.AiChatMessage
import io.github.nemynew.expressiveweather.data.AiChatRole
import io.github.nemynew.expressiveweather.data.AiChatSourceLink
import io.github.nemynew.expressiveweather.data.AiChatSourceTarget
import io.github.nemynew.expressiveweather.data.AiChatStreamEvent
import io.github.nemynew.expressiveweather.data.AiCoreWeatherSummaryEngine
import io.github.nemynew.expressiveweather.data.AiWeatherChatSessionStore
import io.github.nemynew.expressiveweather.data.AiWeatherContextBuilder
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.theme.GoogleSansFlex
import io.github.nemynew.expressiveweather.ui.haptics.ExpressiveHapticPattern
import io.github.nemynew.expressiveweather.ui.haptics.LocalExpressiveHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Material 3 Expressive 準拠のオンデバイス AI 天気チャット用 ModalBottomSheet。
 * アウトライン枠線を排し、トーン階層と有機的な角丸・ピル形状で構成する。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalHazeMaterialsApi::class, ExperimentalLayoutApi::class)
@Composable
fun AiWeatherChatSheet(
    weather: WeatherData,
    temperatureUnit: TemperatureUnit,
    windSpeedUnit: WindSpeedUnit,
    initialSummary: String?,
    initialQuestion: String? = null,
    onInitialQuestionConsumed: () -> Unit = {},
    onMessagesCountChanged: (Int) -> Unit = {},
    onNavigateSource: (AiChatSourceTarget) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val language = LocalAppLanguage.current
    val colorScheme = MaterialTheme.colorScheme
    val expressHaptics = LocalExpressiveHaptics.current
    val scope = rememberCoroutineScope()
    val cityId = weather.city.id

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val chipsListState = rememberLazyListState()
    val chatHazeState = remember { HazeState() }
    val isDark = LocalDarkTheme.current
    val density = LocalDensity.current
    var bottomDockHeightPx by remember { mutableIntStateOf(0) }
    val bottomDockHeightDp = with(density) { bottomDockHeightPx.toDp() }.coerceAtLeast(92.dp)

    var messages by remember(cityId) {
        mutableStateOf(AiWeatherChatSessionStore.getMessages(cityId))
    }
    var inputText by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var liveStatusText by remember { mutableStateOf<String?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val quickQuestions = remember(weather, language) {
        AiWeatherContextBuilder.buildQuickQuestionSuggestions(weather, language)
    }
    val initialSummarySources = remember(weather, initialSummary, language, temperatureUnit) {
        if (initialSummary.isNullOrBlank()) {
            emptyList()
        } else {
            AiWeatherContextBuilder.buildResponseSourceLinks(
                primaryWeather = weather,
                otherLocationWeathers = emptyList(),
                userMessage = "",
                assistantReply = initialSummary,
                language = language,
                temperatureUnit = temperatureUnit
            )
        }
    }
    val initialSummaryAttribution = remember(weather, language) {
        AiWeatherContextBuilder.buildProviderAttribution(
            primaryWeather = weather,
            otherLocationWeathers = emptyList(),
            language = language
        )
    }

    fun persistMessages(updated: List<AiChatMessage>) {
        messages = updated
        AiWeatherChatSessionStore.saveMessages(cityId, updated.filter { !it.isStreaming })
        onMessagesCountChanged(updated.count { !it.isStreaming && !it.isError })
    }

    fun sendQuestion(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty() || isGenerating) return
        expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)

        val historySnapshot = messages.filter { !it.isStreaming && !it.isError }
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            role = AiChatRole.USER,
            text = question
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderAssistant = AiChatMessage(
            id = assistantMsgId,
            role = AiChatRole.ASSISTANT,
            text = "",
            isStreaming = true
        )

        inputText = ""
        isGenerating = true
        liveStatusText = null
        persistMessages(messages + userMsg + placeholderAssistant)

        activeJob?.cancel()
        activeJob = scope.launch {
            try {
                AiCoreWeatherSummaryEngine.streamChatReply(
                    context = context,
                    weather = weather,
                    language = language,
                    temperatureUnit = temperatureUnit,
                    windSpeedUnit = windSpeedUnit,
                    initialSummary = initialSummary,
                    history = historySnapshot,
                    userMessage = question
                ).collect { event ->
                    when (event) {
                        is AiChatStreamEvent.Status -> {
                            liveStatusText = event.statusText
                        }
                        is AiChatStreamEvent.Delta -> {
                            liveStatusText = null
                            messages = messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(text = event.accumulatedText, isStreaming = true, isError = false)
                                } else msg
                            }
                        }
                        is AiChatStreamEvent.Completed -> {
                            liveStatusText = null
                            val finalized = messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(
                                        text = event.finalText,
                                        isStreaming = false,
                                        isError = false,
                                        sources = event.sources,
                                        providerAttribution = event.providerAttribution
                                    )
                                } else msg
                            }
                            isGenerating = false
                            persistMessages(finalized)
                        }
                        is AiChatStreamEvent.Failed -> {
                            liveStatusText = null
                            val errText = aiChatFailureText(event.reason, language)
                            val failedList = messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(text = errText, isStreaming = false, isError = true)
                                } else msg
                            }
                            isGenerating = false
                            persistMessages(failedList)
                        }
                    }
                }
            } finally {
                liveStatusText = null
                if (isGenerating) {
                    val cleaned = messages.mapNotNull { msg ->
                        if (msg.id == assistantMsgId && msg.isStreaming) {
                            if (msg.text.isNotBlank()) msg.copy(isStreaming = false) else null
                        } else msg
                    }
                    isGenerating = false
                    persistMessages(cleaned)
                }
            }
        }
    }

    fun stopGeneration() {
        expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
        activeJob?.cancel()
        activeJob = null
    }

    fun clearConversation() {
        expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
        activeJob?.cancel()
        activeJob = null
        isGenerating = false
        liveStatusText = null
        AiWeatherChatSessionStore.clearCity(cityId)
        messages = emptyList()
        onMessagesCountChanged(0)
    }

    LaunchedEffect(initialQuestion) {
        val q = initialQuestion?.trim()
        if (!q.isNullOrEmpty()) {
            onInitialQuestionConsumed()
            sendQuestion(q)
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length, liveStatusText) {
        val totalItems = messages.size + (if (!initialSummary.isNullOrBlank()) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = colorScheme.surfaceContainerLow,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // ドラッグハンドル
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colorScheme.onSurfaceVariant.copy(alpha = 0.28f))
                )
            }

            // Material 3 Expressive ヘッダー（アウトライン・区切り線なし）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = aiChatSheetTitle(language),
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = weather.city.localizedName(language),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = GoogleSansFlex,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { clearConversation() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = aiChatClearDesc(language),
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                                onDismiss()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = aiChatCloseDesc(language),
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // チャット本文 + 下部フロート（プロンプト候補＆文字入力の透過ぼかしドック）を同一 Box に重ねる
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // チャット履歴エリア（上下の見切れを滑らかにフェードし、下部ドックの裏へ自然に潜り込む）
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .hazeSource(state = chatHazeState)
                        .lazyColumnVerticalFade(
                            listState = listState,
                            topFadeHeight = 28.dp,
                            bottomFadeHeight = 22.dp
                        ),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 14.dp,
                        bottom = bottomDockHeightDp + 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!initialSummary.isNullOrBlank()) {
                        item(key = "initial_summary") {
                            AiChatBubble(
                                message = AiChatMessage(
                                    id = "initial_summary",
                                    role = AiChatRole.ASSISTANT,
                                    text = initialSummary,
                                    sources = initialSummarySources,
                                    providerAttribution = initialSummaryAttribution
                                ),
                                headerLabel = aiSummaryTitle(language),
                                statusOverride = null,
                                isSummaryCard = true,
                                language = language,
                                onSourceClick = { target ->
                                    expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                                    onDismiss()
                                    onNavigateSource(target)
                                },
                                onRetry = null
                            )
                        }
                    }

                    if (messages.isEmpty()) {
                        item(key = "empty_hint") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = aiChatWelcomeHint(language),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = GoogleSansFlex,
                                    color = colorScheme.onSurfaceVariant,
                                    lineHeight = 20.sp
                                )
                                Text(
                                    text = aiChatDataNotice(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = GoogleSansFlex,
                                    fontSize = 11.sp,
                                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    } else {
                        item(key = "active_data_notice") {
                            Text(
                                text = aiChatDataNotice(language),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = GoogleSansFlex,
                                fontSize = 10.sp,
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                lineHeight = 14.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        val retryQuestion = if (msg.isError) {
                            val idx = messages.indexOfFirst { it.id == msg.id }
                            messages.take(idx.coerceAtLeast(0)).lastOrNull { it.role == AiChatRole.USER }?.text
                        } else null

                        AiChatBubble(
                            message = msg,
                            headerLabel = null,
                            statusOverride = if (msg.isStreaming && msg.text.isBlank()) liveStatusText else null,
                            isSummaryCard = false,
                            language = language,
                            onSourceClick = { target ->
                                expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                                onDismiss()
                                onNavigateSource(target)
                            },
                            onRetry = if (retryQuestion != null && !isGenerating) {
                                {
                                    val cleaned = messages.filterNot { it.id == msg.id }
                                    persistMessages(cleaned)
                                    sendQuestion(retryQuestion)
                                }
                            } else null
                        )
                    }
                }

                // 下部フロートドック：プロンプト候補＋文字入力の背景を透過＆リアルタイムぼかし
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            bottomDockHeightPx = coords.size.height
                        }
                ) {
                    // 上端が滑らかに溶け込む Haze すりガラス背景（プロンプト候補と入力欄の背後を透過ぼかし）
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.26f to Color.Black,
                                        1.0f to Color.Black
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                            .hazeEffect(
                                state = chatHazeState,
                                style = HazeMaterials.ultraThin().copy(
                                    backgroundColor = colorScheme.surfaceContainerLow,
                                    blurRadius = 22.dp,
                                    tints = listOf(
                                        HazeTint(
                                            color = colorScheme.surfaceContainerLow.copy(
                                                alpha = if (isDark) 0.40f else 0.36f
                                            )
                                        )
                                    )
                                )
                            )
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.32f to colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.34f else 0.30f),
                                    1.0f to colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.66f else 0.60f)
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // プロンプト候補チップ（左右見切れを滑らかフェード＋背景透過ぼかしピル）
                        if (!isGenerating && quickQuestions.isNotEmpty()) {
                            LazyRow(
                                state = chipsListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .lazyRowHorizontalFade(chipsListState, fadeWidth = 24.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(quickQuestions, key = { it }) { suggestion ->
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .hazeEffect(
                                                state = chatHazeState,
                                                style = HazeMaterials.ultraThin().copy(
                                                    backgroundColor = colorScheme.secondaryContainer,
                                                    blurRadius = 18.dp,
                                                    tints = listOf(
                                                        HazeTint(
                                                            color = colorScheme.secondaryContainer.copy(
                                                                alpha = if (isDark) 0.56f else 0.64f
                                                            )
                                                        )
                                                    )
                                                )
                                            )
                                            .clickable { sendQuestion(suggestion) }
                                    ) {
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = GoogleSansFlex,
                                            fontWeight = FontWeight.Medium,
                                            color = colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // 文字入力ピルドック（透過＆すりガラスぼかし・アウトラインなし）
                        val inputPillShape = RoundedCornerShape(30.dp)
                        Surface(
                            shape = inputPillShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(inputPillShape)
                                .hazeEffect(
                                    state = chatHazeState,
                                    style = HazeMaterials.ultraThin().copy(
                                        backgroundColor = colorScheme.surfaceContainerHigh,
                                        blurRadius = 24.dp,
                                        tints = listOf(
                                            HazeTint(
                                                color = colorScheme.surfaceContainerHigh.copy(
                                                    alpha = if (isDark) 0.56f else 0.66f
                                                )
                                            )
                                        )
                                    )
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            text = aiChatInputPlaceholder(language),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = GoogleSansFlex,
                                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { if (it.length <= 240) inputText = it },
                                        enabled = !isGenerating,
                                        maxLines = 3,
                                        textStyle = TextStyle(
                                            color = colorScheme.onSurface,
                                            fontFamily = GoogleSansFlex,
                                            fontSize = 15.sp,
                                            lineHeight = 21.sp
                                        ),
                                        cursorBrush = SolidColor(colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                        keyboardActions = KeyboardActions(
                                            onSend = {
                                                if (inputText.isNotBlank() && !isGenerating) {
                                                    sendQuestion(inputText)
                                                }
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (isGenerating) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colorScheme.tertiaryContainer,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable { stopGeneration() }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Stop,
                                                contentDescription = aiChatStopDesc(language),
                                                tint = colorScheme.onTertiaryContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                } else {
                                    val canSend = inputText.isNotBlank()
                                    Surface(
                                        shape = CircleShape,
                                        color = if (canSend) colorScheme.primary else colorScheme.surfaceContainerHighest.copy(alpha = 0.75f),
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = canSend) { sendQuestion(inputText) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = aiChatSendDesc(language),
                                                tint = if (canSend) colorScheme.onPrimary else colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChatBubble(
    message: AiChatMessage,
    headerLabel: String?,
    statusOverride: String?,
    isSummaryCard: Boolean,
    language: AppLanguage,
    onSourceClick: (AiChatSourceTarget) -> Unit,
    onRetry: (() -> Unit)?
) {
    val colorScheme = MaterialTheme.colorScheme
    val isUser = message.role == AiChatRole.USER

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            if (!isUser) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp, end = 8.dp)
                        .size(28.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (message.isError) colorScheme.errorContainer else colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (message.isError) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Surface(
                shape = when {
                    isSummaryCard -> RoundedCornerShape(24.dp)
                    isUser -> RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 8.dp,
                        bottomStart = 24.dp,
                        bottomEnd = 24.dp
                    )
                    else -> RoundedCornerShape(
                        topStart = 8.dp,
                        topEnd = 24.dp,
                        bottomStart = 24.dp,
                        bottomEnd = 24.dp
                    )
                },
                color = when {
                    isUser -> colorScheme.primary
                    message.isError -> colorScheme.errorContainer.copy(alpha = 0.7f)
                    isSummaryCard -> colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    else -> colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.widthIn(max = 316.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!headerLabel.isNullOrBlank()) {
                        Text(
                            text = headerLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSecondaryContainer
                        )
                    }

                    if (message.isStreaming && message.text.isBlank()) {
                        AiTypingIndicator(label = statusOverride ?: aiChatThinkingText(language))
                    } else {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = GoogleSansFlex,
                            color = when {
                                isUser -> colorScheme.onPrimary
                                message.isError -> colorScheme.onErrorContainer
                                isSummaryCard -> colorScheme.onSecondaryContainer
                                else -> colorScheme.onSurface
                            },
                            lineHeight = 22.sp
                        )
                        if (message.isStreaming) {
                            AiTypingIndicator(label = null)
                        }
                    }

                    if (onRetry != null) {
                        Surface(
                            shape = CircleShape,
                            color = colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onRetry() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = aiChatRetryText(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = GoogleSansFlex,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // アシスタント応答完了後：情報ソースへのクリック可能な遷移チップ＆出典表記
        if (!isUser && !message.isStreaming && !message.isError &&
            (message.sources.isNotEmpty() || !message.providerAttribution.isNullOrBlank())
        ) {
            Column(
                modifier = Modifier.padding(start = 36.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (message.sources.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.sources.forEach { link ->
                            AiChatSourceChip(
                                link = link,
                                onClick = { onSourceClick(link.target) }
                            )
                        }
                    }
                }
                message.providerAttribution?.takeIf { it.isNotBlank() }?.let { attr ->
                    Text(
                        text = attr,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = GoogleSansFlex,
                        fontSize = 11.sp,
                        letterSpacing = 0.1.sp,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp, top = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiChatSourceChip(
    link: AiChatSourceLink,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val isOtherCity = link.target is AiChatSourceTarget.CityWeather
    val containerColor = if (isOtherCity) {
        colorScheme.tertiaryContainer
    } else {
        colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
    }
    val contentColor = if (isOtherCity) {
        colorScheme.onTertiaryContainer
    } else {
        colorScheme.onSurface
    }
    val leadingIcon = when (val t = link.target) {
        is AiChatSourceTarget.CityWeather -> Icons.Rounded.LocationOn
        is AiChatSourceTarget.RadarDetail -> Icons.Rounded.Radar
        is AiChatSourceTarget.HourlyDetail -> Icons.Rounded.Schedule
        is AiChatSourceTarget.TodayWeeklyDetail -> Icons.Rounded.CalendarMonth
        is AiChatSourceTarget.WindDetail -> Icons.Rounded.Air
        is AiChatSourceTarget.AlertDetail -> Icons.Rounded.WarningAmber
        is AiChatSourceTarget.BentoDetail -> when (t.cardTypeName) {
            "UV", "SUN_CYCLE" -> Icons.Rounded.WbSunny
            "MOON_PHASE" -> Icons.Rounded.DarkMode
            "AQI", "WIND" -> Icons.Rounded.Air
            "PRESSURE" -> Icons.Rounded.Compress
            "HUMIDITY", "PRECIPITATION" -> Icons.Rounded.WaterDrop
            "COMFORT" -> Icons.Rounded.Thermostat
            "VISIBILITY" -> Icons.Rounded.Visibility
            else -> Icons.Rounded.AutoAwesome
        }
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = link.label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            link.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = GoogleSansFlex,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowOutward,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.72f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun AiTypingIndicator(label: String?) {
    val colorScheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "aiChatTyping")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Reverse),
        label = "d1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600, delayMillis = 150, easing = LinearEasing), RepeatMode.Reverse),
        label = "d2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600, delayMillis = 300, easing = LinearEasing), RepeatMode.Reverse),
        label = "d3"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        listOf(dot1, dot2, dot3).forEach { a ->
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(a)
                    .clip(CircleShape)
                    .background(colorScheme.primary)
            )
        }
        if (!label.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = GoogleSansFlex,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

internal fun aiChatSheetTitle(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "天気チャット"
    AppLanguage.KOREAN -> "날씨 채팅"
    AppLanguage.SIMPLIFIED_CHINESE -> "天气对话"
    AppLanguage.TRADITIONAL_CHINESE -> "天氣對話"
    AppLanguage.ENGLISH -> "Weather Chat"
    AppLanguage.SPANISH -> "Chat del clima"
    AppLanguage.FRENCH -> "Chat météo"
    AppLanguage.PORTUGUESE -> "Chat de clima"
    AppLanguage.RUSSIAN -> "Чат о погоде"
    AppLanguage.VIETNAMESE -> "Trò chuyện thời tiết"
    AppLanguage.ITALIAN -> "Chat meteo"
}

internal fun aiChatInputPlaceholder(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "天気を質問する…"
    AppLanguage.KOREAN -> "날씨를 물어보세요…"
    AppLanguage.SIMPLIFIED_CHINESE -> "询问天气…"
    AppLanguage.TRADITIONAL_CHINESE -> "詢問天氣…"
    AppLanguage.ENGLISH -> "Ask about the weather…"
    AppLanguage.SPANISH -> "Pregunta sobre el clima…"
    AppLanguage.FRENCH -> "Posez une question météo…"
    AppLanguage.PORTUGUESE -> "Pergunte sobre o clima…"
    AppLanguage.RUSSIAN -> "Спросите о погоде…"
    AppLanguage.VIETNAMESE -> "Hỏi về thời tiết…"
    AppLanguage.ITALIAN -> "Chiedi del meteo…"
}

internal fun aiChatWelcomeHint(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "この場所の天気や週間予報はもちろん、大阪や札幌、海外都市など他の場所の天気も自由に質問できます。"
    AppLanguage.KOREAN -> "현재 위치의 날씨와 주간 예보는 물론, 다른 도시나 해외 지역의 날씨도 자유롭게 물어보세요."
    AppLanguage.SIMPLIFIED_CHINESE -> "除了本地实时与未来7天天气，也可以随时询问其他城市或海外地区的天气。"
    AppLanguage.TRADITIONAL_CHINESE -> "除了本地即時與未來7天天氣，也可以隨時詢問其他城市或海外地區的天氣。"
    AppLanguage.ENGLISH -> "Ask about today, the 7-day forecast, outings, or even the weather in another city."
    AppLanguage.SPANISH -> "Pregunta por el clima de hoy, la semana o incluso por el tiempo en otra ciudad."
    AppLanguage.FRENCH -> "Posez vos questions sur la météo locale, les 7 jours à venir ou celle d'une autre ville."
    AppLanguage.PORTUGUESE -> "Pergunte sobre o clima local, os próximos 7 dias ou até o tempo em outra cidade."
    AppLanguage.RUSSIAN -> "Спрашивайте о погоде здесь, на 7 дней вперёд или в любом другом городе."
    AppLanguage.VIETNAMESE -> "Hỏi về thời tiết tại đây, dự báo 7 ngày tới hoặc thời tiết ở bất kỳ thành phố nào khác."
    AppLanguage.ITALIAN -> "Chiedi del meteo di oggi, dei prossimi 7 giorni o del tempo in un'altra città."
}

internal fun aiChatDataNotice(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "※回答は取得済みの公開気象データを要約・解説するものであり、独自の予報・警報を行うものではありません。"
    AppLanguage.KOREAN -> "※답변은 제공된 공개 기상 데이터를 요약·설명하는 것이며, 자체 예보나 경보가 아닙니다."
    AppLanguage.SIMPLIFIED_CHINESE -> "※回答仅对已获取的公开气象数据进行摘要与说明，并非独立预报或官方警报。"
    AppLanguage.TRADITIONAL_CHINESE -> "※回答僅對已取得的公開氣象資料進行摘要與說明，並非獨立預報或官方警報。"
    AppLanguage.ENGLISH -> "Replies summarize and explain retrieved public weather data and are not independent forecasts or official warnings."
    AppLanguage.SPANISH -> "Las respuestas resumen y explican los datos meteorológicos públicos obtenidos y no constituyen un pronóstico independiente ni una alerta oficial."
    AppLanguage.FRENCH -> "Les réponses résument et expliquent les données météorologiques publiques obtenues et ne constituent pas une prévision indépendante ni une alerte officielle."
    AppLanguage.PORTUGUESE -> "As respostas resumem e explicam os dados meteorológicos públicos obtidos e não constituem uma previsão independente nem um alerta oficial."
    AppLanguage.RUSSIAN -> "Ответы обобщают и поясняют полученные открытые метеоданные и не являются самостоятельным прогнозом или официальным предупреждением."
    AppLanguage.VIETNAMESE -> "Câu trả lời chỉ tóm tắt và giải thích dữ liệu thời tiết công khai đã lấy, không phải dự báo độc lập hay cảnh báo chính thức."
    AppLanguage.ITALIAN -> "Le risposte riassumono e spiegano i dati meteo pubblici ottenuti e non costituiscono una previsione indipendente né un'allerta ufficiale."
}

internal fun aiChatThinkingText(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "考え中…"
    AppLanguage.KOREAN -> "생각 중…"
    AppLanguage.SIMPLIFIED_CHINESE -> "思考中…"
    AppLanguage.TRADITIONAL_CHINESE -> "思考中…"
    AppLanguage.ENGLISH -> "Thinking…"
    AppLanguage.SPANISH -> "Pensando…"
    AppLanguage.FRENCH -> "Réflexion…"
    AppLanguage.PORTUGUESE -> "Pensando…"
    AppLanguage.RUSSIAN -> "Думаю…"
    AppLanguage.VIETNAMESE -> "Đang suy nghĩ…"
    AppLanguage.ITALIAN -> "Sto elaborando…"
}

internal fun aiChatFailureText(reason: AiChatFailureReason, lang: AppLanguage): String = when (reason) {
    AiChatFailureReason.DOWNLOAD_REQUIRED -> when (lang) {
        AppLanguage.JAPANESE -> "端末内モデルのダウンロードが必要です。ホームの天気サマリーカードからダウンロードしてください。"
        AppLanguage.KOREAN -> "온디바이스 모델 다운로드가 필요합니다."
        AppLanguage.SIMPLIFIED_CHINESE -> "需要先下载端侧模型。"
        AppLanguage.TRADITIONAL_CHINESE -> "需要先下載裝置端模型。"
        AppLanguage.ENGLISH -> "The on-device model needs to be downloaded first."
        AppLanguage.SPANISH -> "Es necesario descargar primero el modelo local."
        AppLanguage.FRENCH -> "Le modèle local doit d'abord être téléchargé."
        AppLanguage.PORTUGUESE -> "É necessário baixar primeiro o modelo local."
        AppLanguage.RUSSIAN -> "Сначала необходимо загрузить локальную модель."
        AppLanguage.VIETNAMESE -> "Cần tải mô hình trên thiết bị trước."
        AppLanguage.ITALIAN -> "È necessario scaricare prima il modello locale."
    }
    AiChatFailureReason.UNAVAILABLE -> when (lang) {
        AppLanguage.JAPANESE -> "この端末では現在この機能を利用できません。"
        AppLanguage.KOREAN -> "현재 이 기기에서 이 기능을 사용할 수 없습니다."
        AppLanguage.SIMPLIFIED_CHINESE -> "当前此设备无法使用此功能。"
        AppLanguage.TRADITIONAL_CHINESE -> "目前此裝置無法使用此功能。"
        AppLanguage.ENGLISH -> "This feature is currently unavailable on this device."
        AppLanguage.SPANISH -> "Esta función no está disponible actualmente en este dispositivo."
        AppLanguage.FRENCH -> "Cette fonctionnalité est actuellement indisponible sur cet appareil."
        AppLanguage.PORTUGUESE -> "Este recurso está indisponível neste dispositivo no momento."
        AppLanguage.RUSSIAN -> "Эта функция сейчас недоступна на этом устройстве."
        AppLanguage.VIETNAMESE -> "Hiện không thể sử dụng tính năng này trên thiết bị này."
        AppLanguage.ITALIAN -> "Questa funzione non è attualmente disponibile su questo dispositivo."
    }
    AiChatFailureReason.TIMEOUT,
    AiChatFailureReason.GENERATION_ERROR -> when (lang) {
        AppLanguage.JAPANESE -> "回答の生成に失敗しました。もう一度お試しください。"
        AppLanguage.KOREAN -> "응답 생성에 실패했습니다. 다시 시도해 주세요."
        AppLanguage.SIMPLIFIED_CHINESE -> "生成回答失败，请重试。"
        AppLanguage.TRADITIONAL_CHINESE -> "產生回答失敗，請再試一次。"
        AppLanguage.ENGLISH -> "Couldn't generate a reply right now. Please try again."
        AppLanguage.SPANISH -> "No se pudo generar una respuesta. Inténtalo de nuevo."
        AppLanguage.FRENCH -> "Impossible de générer une réponse. Veuillez réessayer."
        AppLanguage.PORTUGUESE -> "Não foi possível gerar uma resposta. Tente novamente."
        AppLanguage.RUSSIAN -> "Не удалось создать ответ. Попробуйте ещё раз."
        AppLanguage.VIETNAMESE -> "Không thể tạo câu trả lời. Vui lòng thử lại."
        AppLanguage.ITALIAN -> "Impossibile generare una risposta. Riprova."
    }
}

internal fun aiChatRetryText(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "再試行"
    AppLanguage.KOREAN -> "다시 시도"
    AppLanguage.SIMPLIFIED_CHINESE -> "重试"
    AppLanguage.TRADITIONAL_CHINESE -> "重試"
    AppLanguage.ENGLISH -> "Retry"
    AppLanguage.SPANISH -> "Reintentar"
    AppLanguage.FRENCH -> "Réessayer"
    AppLanguage.PORTUGUESE -> "Tentar novamente"
    AppLanguage.RUSSIAN -> "Повторить"
    AppLanguage.VIETNAMESE -> "Thử lại"
    AppLanguage.ITALIAN -> "Riprova"
}

internal fun aiChatClearDesc(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "会話をクリア"
    AppLanguage.KOREAN -> "대화 지우기"
    AppLanguage.SIMPLIFIED_CHINESE -> "清除对话"
    AppLanguage.TRADITIONAL_CHINESE -> "清除對話"
    AppLanguage.ENGLISH -> "Clear conversation"
    AppLanguage.SPANISH -> "Borrar conversación"
    AppLanguage.FRENCH -> "Effacer la conversation"
    AppLanguage.PORTUGUESE -> "Limpar conversa"
    AppLanguage.RUSSIAN -> "Очистить чат"
    AppLanguage.VIETNAMESE -> "Xóa cuộc trò chuyện"
    AppLanguage.ITALIAN -> "Cancella conversazione"
}

internal fun aiChatCloseDesc(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "閉じる"
    AppLanguage.KOREAN -> "닫기"
    AppLanguage.SIMPLIFIED_CHINESE -> "关闭"
    AppLanguage.TRADITIONAL_CHINESE -> "關閉"
    AppLanguage.ENGLISH -> "Close"
    AppLanguage.SPANISH -> "Cerrar"
    AppLanguage.FRENCH -> "Fermer"
    AppLanguage.PORTUGUESE -> "Fechar"
    AppLanguage.RUSSIAN -> "Закрыть"
    AppLanguage.VIETNAMESE -> "Đóng"
    AppLanguage.ITALIAN -> "Chiudi"
}

internal fun aiChatSendDesc(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "送信"
    AppLanguage.KOREAN -> "전송"
    AppLanguage.SIMPLIFIED_CHINESE -> "发送"
    AppLanguage.TRADITIONAL_CHINESE -> "傳送"
    AppLanguage.ENGLISH -> "Send"
    AppLanguage.SPANISH -> "Enviar"
    AppLanguage.FRENCH -> "Envoyer"
    AppLanguage.PORTUGUESE -> "Enviar"
    AppLanguage.RUSSIAN -> "Отправить"
    AppLanguage.VIETNAMESE -> "Gửi"
    AppLanguage.ITALIAN -> "Invia"
}

internal fun aiChatStopDesc(lang: AppLanguage): String = when (lang) {
    AppLanguage.JAPANESE -> "生成を停止"
    AppLanguage.KOREAN -> "생성 중지"
    AppLanguage.SIMPLIFIED_CHINESE -> "停止生成"
    AppLanguage.TRADITIONAL_CHINESE -> "停止產生"
    AppLanguage.ENGLISH -> "Stop generating"
    AppLanguage.SPANISH -> "Detener generación"
    AppLanguage.FRENCH -> "Arrêter la génération"
    AppLanguage.PORTUGUESE -> "Parar geração"
    AppLanguage.RUSSIAN -> "Остановить генерацию"
    AppLanguage.VIETNAMESE -> "Dừng tạo"
    AppLanguage.ITALIAN -> "Interrompi generazione"
}
