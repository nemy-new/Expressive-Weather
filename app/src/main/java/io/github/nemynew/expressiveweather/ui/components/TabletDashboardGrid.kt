package io.github.nemynew.expressiveweather.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import io.github.nemynew.expressiveweather.R
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.chrisbanes.haze.HazeState
import io.github.nemynew.expressiveweather.data.AppLanguage
import io.github.nemynew.expressiveweather.data.City
import io.github.nemynew.expressiveweather.data.LocalAppLanguage
import io.github.nemynew.expressiveweather.data.LocalAppStrings
import io.github.nemynew.expressiveweather.data.TemperatureUnit
import io.github.nemynew.expressiveweather.data.WeatherCondition
import io.github.nemynew.expressiveweather.data.WeatherData
import io.github.nemynew.expressiveweather.data.WindSpeedUnit
import io.github.nemynew.expressiveweather.data.localizedName
import io.github.nemynew.expressiveweather.theme.LocalDarkTheme
import io.github.nemynew.expressiveweather.theme.WeatherAtmosphereTheme
import io.github.nemynew.expressiveweather.ui.haptics.ExpressiveHapticPattern
import io.github.nemynew.expressiveweather.ui.haptics.LocalExpressiveHaptics
import io.github.nemynew.expressiveweather.ui.radar.RadarCardSection
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * タブレット・折りたたみ大画面向けの統合 4 カラムダッシュボードグリッド。
 *
 * - 週間予報・雨雲レーダーを 2×1 / 2×2 タイル、既存 Bento 10 種を 1×1 タイルとして統合。
 * - 最大 4 カラム（狭いマルチウィンドウは 2 カラム）に Dense Packing で隙間なく整列。
 * - ウィンドウ絶対座標（localToRoot）追跡 ＋ ピンポン防止ヒステリシス ＋ 上下端オートスクロールにより、
 *   移動時のガクつきを完全に排除し、画面端をまたいでも継続して滑らかに移動可能。
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TabletDashboardGrid(
    weather: WeatherData,
    selectedCity: City,
    atmosphere: WeatherAtmosphereTheme,
    condition: WeatherCondition,
    visibleTiles: List<DashboardTileType>,
    hiddenRestoreTiles: List<DashboardTileType>,
    tileSpanYOverrides: Map<DashboardTileType, Int>,
    isEditMode: Boolean,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    isColorful: Boolean,
    temperatureUnit: TemperatureUnit,
    windSpeedUnit: WindSpeedUnit,
    showRadarSourceBadge: Boolean,
    showRadarZoomBadge: Boolean,
    onOrderChange: (List<DashboardTileType>) -> Unit,
    onToggleTileSpanY: (DashboardTileType) -> Unit,
    onSetTileVisibility: (DashboardTileType, Boolean) -> Unit,
    onResetLayout: () -> Unit,
    onExitEditMode: () -> Unit,
    onWeeklyDayClick: (Int) -> Unit,
    onRadarClick: () -> Unit,
    onBentoCardClick: (BentoCardType) -> Unit,
    showRestoreAiSummary: Boolean = false,
    onRestoreAiSummary: () -> Unit = {},
    allowInteraction: Boolean = true,
    scrollState: ScrollState? = null,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val expressHaptics = LocalExpressiveHaptics.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val coroutineScope = rememberCoroutineScope()

    val currentOrder = remember {
        mutableStateListOf<DashboardTileType>().apply { addAll(visibleTiles) }
    }
    // LayoutNode の並び替え（Applier.move）によるポインター中断および MapView 再読み込みを防ぐための不変描画順序
    val renderOrder = remember {
        val visibleSet = visibleTiles.toSet()
        mutableStateListOf<DashboardTileType>().apply {
            addAll(DashboardTileType.entries.filter { it in visibleSet })
        }
    }

    // 絶対座標ベースのドラッグ状態（graphicsLayer によるフィードバックループを完全排除）
    var draggingTile by remember { mutableStateOf<DashboardTileType?>(null) }
    var dragStartTileOffset by remember { mutableStateOf(Offset.Zero) }
    var dragPointerStartRoot by remember { mutableStateOf(Offset.Zero) }
    var dragPointerCurrentRoot by remember { mutableStateOf(Offset.Zero) }
    var dragStartScrollValue by remember { mutableIntStateOf(0) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    // ピンポン往復スワップ抑止用ヒステリシス
    var lastSwapTimeMs by remember { mutableLongStateOf(0L) }
    var lastSwapRootPos by remember { mutableStateOf(Offset.Zero) }

    // タイルごとの独立 Animatable（ドロップ時の1フレーム巻き戻りや連続ドラッグ競合を根絶）
    val tileAnimOffsets = remember {
        mutableMapOf<DashboardTileType, Animatable<Offset, AnimationVector2D>>()
    }
    var settlingTile by remember { mutableStateOf<DashboardTileType?>(null) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var pendingPersistedOrder by remember { mutableStateOf<List<DashboardTileType>?>(null) }

    // ドラッグ・セトリング中および永続化反映待ちの間は古い visibleTiles で巻き戻さない
    LaunchedEffect(visibleTiles, draggingTile, settlingTile, pendingPersistedOrder) {
        fun syncRenderOrderSet(tiles: List<DashboardTileType>) {
            val nextCanonical = DashboardTileType.entries.filter { it in tiles.toSet() }
            if (renderOrder.toList() != nextCanonical) {
                renderOrder.clear()
                renderOrder.addAll(nextCanonical)
            }
        }
        val pending = pendingPersistedOrder
        if (pending != null) {
            if (visibleTiles == pending) {
                pendingPersistedOrder = null
                syncRenderOrderSet(visibleTiles)
            } else if (visibleTiles.toSet() != pending.toSet()) {
                // 非表示切替・リセット等の外部変更が来た場合は優先して同期
                pendingPersistedOrder = null
                if (draggingTile == null && settlingTile == null) {
                    currentOrder.clear()
                    currentOrder.addAll(visibleTiles)
                    syncRenderOrderSet(visibleTiles)
                }
            }
            return@LaunchedEffect
        }
        if (draggingTile == null && settlingTile == null) {
            if (currentOrder.toList() != visibleTiles) {
                currentOrder.clear()
                currentOrder.addAll(visibleTiles)
            }
            syncRenderOrderSet(visibleTiles)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedVisibility(
            visible = isEditMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            TabletEditModeToolbar(
                hiddenRestoreTiles = hiddenRestoreTiles,
                showRestoreAiSummary = showRestoreAiSummary,
                isFrostedGlassEnabled = isFrostedGlassEnabled,
                isDark = isDark,
                hazeState = hazeState,
                language = language,
                strings = strings,
                onRestoreTile = { tile ->
                    expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                    onSetTileVisibility(tile, true)
                },
                onRestoreAiSummary = {
                    expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                    onRestoreAiSummary()
                },
                onResetLayout = {
                    expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                    onResetLayout()
                },
                onDone = {
                    expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                    onExitEditMode()
                }
            )
        }

        if (currentOrder.isNotEmpty()) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val totalWidth = maxWidth
                val columns = DashboardGridLayoutEngine.resolveColumns(totalWidth.value)
                val spacing = if (totalWidth < 680.dp) 12.dp else 16.dp
                val cellWidth = (totalWidth - spacing * (columns - 1)) / columns
                val rowHeight = cellWidth.coerceAtLeast(184.dp)

                val specs = currentOrder.map { tile ->
                    val spanY = if (tile.supportsTallResize) {
                        tileSpanYOverrides[tile] ?: tile.defaultSpanY
                    } else {
                        tile.defaultSpanY
                    }
                    DashboardGridSpec(
                        type = tile,
                        spanX = tile.defaultSpanX,
                        spanY = spanY
                    )
                }
                val layoutResult = DashboardGridLayoutEngine.layout(specs, columns)
                val totalRows = layoutResult.totalRows
                val totalHeight = if (totalRows > 0) {
                    rowHeight * totalRows + spacing * (totalRows - 1)
                } else {
                    0.dp
                }
                val animatedTotalHeight by animateDpAsState(
                    targetValue = totalHeight,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f),
                    label = "TabletGridTotalHeight"
                )

                val spacingPx = with(density) { spacing.toPx() }
                val cellWidthPx = with(density) { cellWidth.toPx() }
                val rowHeightPx = with(density) { rowHeight.toPx() }
                val minSwapMovePx = with(density) { 26.dp.toPx() }
                val viewportHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
                val edgeZonePx = with(density) { 110.dp.toPx() }
                val maxAutoScrollPxPerFrame = with(density) { 16.dp.toPx() }

                val latestLayoutResult by rememberUpdatedState(layoutResult)
                val latestSpacingPx by rememberUpdatedState(spacingPx)
                val latestCellWidthPx by rememberUpdatedState(cellWidthPx)
                val latestRowHeightPx by rememberUpdatedState(rowHeightPx)
                val latestOnOrderChange by rememberUpdatedState(onOrderChange)
                val latestScrollState by rememberUpdatedState(scrollState)
                val latestIsEditMode by rememberUpdatedState(isEditMode)

                fun slotOffsetOf(placement: PlacedDashboardTile): Offset {
                    return Offset(
                        x = placement.col * (latestCellWidthPx + latestSpacingPx),
                        y = placement.row * (latestRowHeightPx + latestSpacingPx)
                    )
                }

                fun slotPixelSizeOf(placement: PlacedDashboardTile): Pair<Float, Float> {
                    val w = placement.spanX * latestCellWidthPx + (placement.spanX - 1) * latestSpacingPx
                    val h = placement.spanY * latestRowHeightPx + (placement.spanY - 1) * latestSpacingPx
                    return w to h
                }

                fun evaluateAndApplySwap(tile: DashboardTileType, currentRoot: Offset, forceCheck: Boolean = false) {
                    val placement = latestLayoutResult.placementOf(tile) ?: return
                    val (slotW, slotH) = slotPixelSizeOf(placement)
                    val visualCenter = dragStartTileOffset + dragOffset + Offset(slotW / 2f, slotH / 2f)

                    val now = SystemClock.uptimeMillis()
                    val movedSinceSwap = (currentRoot - lastSwapRootPos).getDistance()
                    if (!forceCheck && (now - lastSwapTimeMs < 150L && movedSinceSwap < minSwapMovePx)) {
                        return
                    }

                    val targetIdx = DashboardGridLayoutEngine.findSwapTargetIndex(
                        draggingType = tile,
                        visualCenterX = visualCenter.x,
                        visualCenterY = visualCenter.y,
                        layoutResult = latestLayoutResult,
                        cellWidthPx = latestCellWidthPx,
                        rowHeightPx = latestRowHeightPx,
                        spacingPx = latestSpacingPx
                    )
                    val fromIdx = currentOrder.indexOf(tile)
                    if (targetIdx != null && fromIdx >= 0 && targetIdx in currentOrder.indices && targetIdx != fromIdx) {
                        expressHaptics.play(ExpressiveHapticPattern.DRAG_SWAP)
                        currentOrder.removeAt(fromIdx)
                        currentOrder.add(targetIdx, tile)
                        lastSwapTimeMs = now
                        lastSwapRootPos = currentRoot
                    }
                }

                fun startDrag(tile: DashboardTileType, initialRenderOffset: Offset, startRootPos: Offset) {
                    // 進行中のセトリングがあれば即キャンセルして連続ピックアップを妨げない
                    settleJob?.cancel()
                    settleJob = null
                    settlingTile = null

                    expressHaptics.play(ExpressiveHapticPattern.DRAG_PICKUP, bypassThrottle = true)
                    dragStartTileOffset = initialRenderOffset
                    dragPointerStartRoot = startRootPos
                    dragPointerCurrentRoot = startRootPos
                    dragStartScrollValue = latestScrollState?.value ?: 0
                    dragOffset = Offset.Zero
                    lastSwapTimeMs = 0L
                    lastSwapRootPos = startRootPos
                    draggingTile = tile
                }

                fun updateDragAtRoot(tile: DashboardTileType, currentRootPos: Offset) {
                    if (draggingTile != tile) return
                    dragPointerCurrentRoot = currentRootPos
                    val scrollDeltaY = ((latestScrollState?.value ?: 0) - dragStartScrollValue).toFloat()
                    dragOffset = Offset(
                        x = currentRootPos.x - dragPointerStartRoot.x,
                        y = (currentRootPos.y - dragPointerStartRoot.y) + scrollDeltaY
                    )
                    evaluateAndApplySwap(tile, currentRootPos)
                }

                fun finishDrag(tile: DashboardTileType, persist: Boolean) {
                    if (draggingTile != tile) return
                    expressHaptics.play(ExpressiveHapticPattern.DRAG_DROP, bypassThrottle = true)
                    val currentPos = dragStartTileOffset + dragOffset
                    if (!persist) {
                        currentOrder.clear()
                        currentOrder.addAll(visibleTiles)
                    }
                    val finalSnapshot = currentOrder.toList()
                    val finalSpecs = finalSnapshot.map { t ->
                        val spanY = if (t.supportsTallResize) {
                            tileSpanYOverrides[t] ?: t.defaultSpanY
                        } else {
                            t.defaultSpanY
                        }
                        DashboardGridSpec(type = t, spanX = t.defaultSpanX, spanY = spanY)
                    }
                    val finalLayout = DashboardGridLayoutEngine.layout(finalSpecs, columns)
                    val targetPos = finalLayout.placementOf(tile)?.let { slotOffsetOf(it) } ?: currentPos
                    val tileAnim = tileAnimOffsets[tile]

                    draggingTile = null
                    settlingTile = tile
                    if (persist) {
                        pendingPersistedOrder = finalSnapshot
                        latestOnOrderChange(finalSnapshot)
                    }
                    settleJob?.cancel()
                    settleJob = coroutineScope.launch {
                        if (tileAnim != null) {
                            tileAnim.snapTo(currentPos)
                            tileAnim.animateTo(
                                targetValue = targetPos,
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
                            )
                        }
                        if (settlingTile == tile) {
                            settlingTile = null
                        }
                    }
                }

                // ドラッグ中の画面上下端オートスクロール（画面外の行へも指を離さず連続移動可能）
                LaunchedEffect(draggingTile) {
                    val activeTile = draggingTile ?: return@LaunchedEffect
                    while (draggingTile == activeTile) {
                        val scroller = latestScrollState
                        if (scroller != null) {
                            val y = dragPointerCurrentRoot.y
                            val scrollStep = when {
                                y < edgeZonePx && scroller.value > 0 -> {
                                    val ratio = ((edgeZonePx - y) / edgeZonePx).coerceIn(0f, 1f)
                                    -maxAutoScrollPxPerFrame * (0.25f + 0.75f * ratio)
                                }
                                y > viewportHeightPx - edgeZonePx && scroller.value < scroller.maxValue -> {
                                    val ratio = ((y - (viewportHeightPx - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f)
                                    maxAutoScrollPxPerFrame * (0.25f + 0.75f * ratio)
                                }
                                else -> 0f
                            }
                            if (scrollStep != 0f) {
                                val consumed = scroller.scrollBy(scrollStep)
                                if (consumed != 0f) {
                                    val scrollDeltaY = (scroller.value - dragStartScrollValue).toFloat()
                                    dragOffset = Offset(
                                        x = dragPointerCurrentRoot.x - dragPointerStartRoot.x,
                                        y = (dragPointerCurrentRoot.y - dragPointerStartRoot.y) + scrollDeltaY
                                    )
                                    evaluateAndApplySwap(activeTile, dragPointerCurrentRoot, forceCheck = true)
                                }
                            }
                        }
                        delay(16L)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(animatedTotalHeight)
                ) {
                    // ドラッグ中は renderOrder を固定し、Applier.move によるポインター中断とガクつきを根絶
                    renderOrder.toList().forEach { tile ->
                        val placement = layoutResult.placementOf(tile)
                        if (placement != null) {
                            key(tile.id) {
                                val isDragging = draggingTile == tile
                                val isSettling = settlingTile == tile
                                val isElevated = isDragging || isSettling

                                val targetOffsetPx = slotOffsetOf(placement)
                                val tileAnimOffset = remember(tile.id) {
                                    tileAnimOffsets.getOrPut(tile) {
                                        Animatable(targetOffsetPx, Offset.VectorConverter)
                                    }
                                }
                                DisposableEffect(tile.id) {
                                    onDispose {
                                        tileAnimOffsets.remove(tile)
                                    }
                                }
                                LaunchedEffect(targetOffsetPx, isDragging, isSettling) {
                                    if (!isDragging && !isSettling) {
                                        tileAnimOffset.animateTo(
                                            targetValue = targetOffsetPx,
                                            animationSpec = spring(
                                                dampingRatio = 0.82f,
                                                stiffness = 420f
                                            )
                                        )
                                    }
                                }
                                val dragScale by animateFloatAsState(
                                    targetValue = if (isElevated) 1.045f else 1.0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.72f,
                                        stiffness = 500f
                                    ),
                                    label = "TabletTileScale_${tile.id}"
                                )
                                val bentoType = tile.bentoCardType
                                val editInnerScale by animateFloatAsState(
                                    targetValue = when {
                                        !isEditMode || isElevated -> 1.0f
                                        bentoType != null -> 0.93f
                                        else -> 0.94f
                                    },
                                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
                                    label = "TileEditInnerScale_${tile.id}"
                                )

                                val currentRenderOffset = if (isDragging) {
                                    dragStartTileOffset + dragOffset
                                } else {
                                    tileAnimOffset.value
                                }

                                val slotWidthDp = cellWidth * placement.spanX + spacing * (placement.spanX - 1)
                                val slotHeightDp = rowHeight * placement.spanY + spacing * (placement.spanY - 1)
                                val animatedSlotWidth by animateDpAsState(
                                    targetValue = slotWidthDp,
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f),
                                    label = "TabletTileWidth_${tile.id}"
                                )
                                val animatedSlotHeight by animateDpAsState(
                                    targetValue = slotHeightDp,
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f),
                                    label = "TabletTileHeight_${tile.id}"
                                )
                                val isResizing = abs(animatedSlotHeight.value - slotHeightDp.value) > 0.5f ||
                                    abs(animatedSlotWidth.value - slotWidthDp.value) > 0.5f
                                val latestRenderOffset by rememberUpdatedState(currentRenderOffset)

                                // 絶対座標変換用 LayoutCoordinates
                                var tileCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                                val outerShape = when {
                                    bentoType == null -> RoundedCornerShape(32.dp)
                                    bentoType == BentoCardType.UV ||
                                        bentoType == BentoCardType.AQI ||
                                        bentoType == BentoCardType.SUN_CYCLE ||
                                        bentoType == BentoCardType.MOON_PHASE -> RoundedCornerShape(44.dp)
                                    else -> CircleShape
                                }

                                Box(
                                    modifier = Modifier
                                        .size(animatedSlotWidth, animatedSlotHeight)
                                        .graphicsLayer {
                                            translationX = currentRenderOffset.x
                                            translationY = currentRenderOffset.y
                                            scaleX = dragScale
                                            scaleY = dragScale
                                        }
                                        .onGloballyPositioned { tileCoords = it }
                                        .zIndex(if (isDragging) 100f else if (isSettling) 50f else if (isResizing) 10f else 1f)
                                        .then(
                                            if (allowInteraction) {
                                                Modifier.semantics {
                                                    val idx = currentOrder.indexOf(tile)
                                                    val actions = mutableListOf<CustomAccessibilityAction>()
                                                    if (idx > 0) {
                                                        actions.add(
                                                            CustomAccessibilityAction("Move earlier") {
                                                                val cur = currentOrder.indexOf(tile)
                                                                if (cur > 0) {
                                                                    expressHaptics.play(ExpressiveHapticPattern.DRAG_SWAP)
                                                                    currentOrder.removeAt(cur)
                                                                    currentOrder.add(cur - 1, tile)
                                                                    onOrderChange(currentOrder.toList())
                                                                    true
                                                                } else false
                                                            }
                                                        )
                                                    }
                                                    if (idx in 0 until currentOrder.lastIndex) {
                                                        actions.add(
                                                            CustomAccessibilityAction("Move later") {
                                                                val cur = currentOrder.indexOf(tile)
                                                                if (cur in 0 until currentOrder.lastIndex) {
                                                                    expressHaptics.play(ExpressiveHapticPattern.DRAG_SWAP)
                                                                    currentOrder.removeAt(cur)
                                                                    currentOrder.add(cur + 1, tile)
                                                                    onOrderChange(currentOrder.toList())
                                                                    true
                                                                } else false
                                                            }
                                                        )
                                                    }
                                                    if (actions.isNotEmpty()) {
                                                        customActions = actions
                                                    }
                                                }
                                                // ハンドル不要：編集モードでは 165ms 保持または横ドラッグで即ピックアップ、通常モードは長押し
                                                .pointerInput(tile.id) {
                                                    awaitEachGesture {
                                                        val down = awaitFirstDown(requireUnconsumed = false)
                                                        val pointerId = down.id
                                                        val touchSlop = viewConfiguration.touchSlop
                                                        val holdTimeoutMs = if (latestIsEditMode) 165L else viewConfiguration.longPressTimeoutMillis
                                                        var latestPos = down.position
                                                        var immediateHorizontalDrag = false
                                                        var cancelled = false

                                                        val finishedEarly = withTimeoutOrNull(holdTimeoutMs) {
                                                            while (true) {
                                                                val event = awaitPointerEvent()
                                                                val change = event.changes.firstOrNull { it.id == pointerId } ?: run {
                                                                    cancelled = true
                                                                    return@withTimeoutOrNull true
                                                                }
                                                                if (!change.pressed) {
                                                                    cancelled = true
                                                                    return@withTimeoutOrNull true
                                                                }
                                                                latestPos = change.position
                                                                val dx = abs(latestPos.x - down.position.x)
                                                                val dy = abs(latestPos.y - down.position.y)
                                                                if (dx > touchSlop || dy > touchSlop) {
                                                                    // 編集モード中の明確な横ドラッグは待ち時間ゼロで即移動開始
                                                                    if (latestIsEditMode && dx > touchSlop && dx > dy * 1.35f) {
                                                                        immediateHorizontalDrag = true
                                                                        change.consume()
                                                                        return@withTimeoutOrNull true
                                                                    }
                                                                    // 縦スワイプは親の verticalScroll へ自然に譲る
                                                                    cancelled = true
                                                                    return@withTimeoutOrNull true
                                                                }
                                                            }
                                                        }

                                                        val shouldStartDrag = (!cancelled && finishedEarly == null) || immediateHorizontalDrag
                                                        if (shouldStartDrag) {
                                                            val startCoords = tileCoords?.takeIf { it.isAttached } ?: return@awaitEachGesture
                                                            startDrag(tile, latestRenderOffset, startCoords.localToRoot(latestPos))

                                                            var completedNormally = false
                                                            while (true) {
                                                                val event = awaitPointerEvent()
                                                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                                                if (!change.pressed) {
                                                                    change.consume()
                                                                    completedNormally = true
                                                                    break
                                                                }
                                                                change.consume()
                                                                val coords = tileCoords?.takeIf { it.isAttached }
                                                                if (coords != null) {
                                                                    updateDragAtRoot(tile, coords.localToRoot(change.position))
                                                                }
                                                            }
                                                            finishDrag(tile, persist = completedNormally)
                                                        }
                                                    }
                                                }
                                            } else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (bentoType != null) {
                                        // --- 1×1 Bento タイル ---
                                        val squareSize = minOf(slotWidthDp, slotHeightDp)
                                        Box(
                                            modifier = Modifier.size(squareSize),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            BentoCardItem(
                                                type = bentoType,
                                                weather = weather,
                                                tileSize = squareSize,
                                                modifier = Modifier
                                                    .size(squareSize)
                                                    .graphicsLayer {
                                                        scaleX = editInnerScale
                                                        scaleY = editInnerScale
                                                    }
                                                    .frostedGlassEffect(
                                                        hazeState = hazeState,
                                                        isFrosted = isFrostedGlassEnabled,
                                                        shape = outerShape
                                                    )
                                                    .clickable(
                                                        enabled = allowInteraction && !isEditMode,
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        if (!isDragging && !isSettling) {
                                                            expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                                                            onBentoCardClick(bentoType)
                                                        }
                                                    },
                                                isFrostedGlassEnabled = isFrostedGlassEnabled,
                                                isDark = isDark,
                                                isColorful = isColorful,
                                                windSpeedUnit = windSpeedUnit,
                                                temperatureUnit = temperatureUnit
                                            )

                                            // 編集モード（1×1）: 右上に洗練されたフロスト × バッジのみ（＝ハンドルは撤去）
                                            if (isEditMode && !isDragging) {
                                                EditModeHideBadge(
                                                    onClick = {
                                                        expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                                                        onSetTileVisibility(tile, false)
                                                    },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(top = 2.dp, end = 2.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        // --- 2×1 / 2×2 ワイドタイル（重複ヘッダーや6点アイコンを廃し、カード本体をそのまま美しく表示） ---
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        scaleX = editInnerScale
                                                        scaleY = editInnerScale
                                                    }
                                                    .clip(outerShape)
                                            ) {
                                                WideTileContent(
                                                    tile = tile,
                                                    weather = weather,
                                                    selectedCity = selectedCity,
                                                    language = language,
                                                    atmosphere = atmosphere,
                                                    condition = condition,
                                                    temperatureUnit = temperatureUnit,
                                                    isFrostedGlassEnabled = isFrostedGlassEnabled,
                                                    hazeState = hazeState,
                                                    isColorful = isColorful,
                                                    showRadarSourceBadge = showRadarSourceBadge,
                                                    showRadarZoomBadge = showRadarZoomBadge,
                                                    isEditMode = isEditMode,
                                                    onWeeklyDayClick = onWeeklyDayClick,
                                                    onRadarClick = onRadarClick
                                                )
                                            }

                                            // 編集モード（2×1 / 2×2）: カード上端リムに浮かぶサイズ切替ピル ＋ × バッジ（中身に一切被らない配置）
                                            if (isEditMode && !isDragging) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .offset(y = (-8).dp)
                                                        .padding(end = 2.dp)
                                                ) {
                                                    if (tile.supportsTallResize) {
                                                        val currentSpanY = tileSpanYOverrides[tile] ?: tile.defaultSpanY
                                                        val isTall = currentSpanY == 2
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                                                            border = BorderStroke(
                                                                1.dp,
                                                                colorScheme.outlineVariant.copy(alpha = 0.65f)
                                                            ),
                                                            shadowElevation = 4.dp,
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(CircleShape)
                                                                .clickable {
                                                                    expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                                                                    onToggleTileSpanY(tile)
                                                                }
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    painter = painterResource(
                                                                        if (isTall) R.drawable.ic_collapse_content_24
                                                                        else R.drawable.ic_expand_content_24
                                                                    ),
                                                                    contentDescription = if (isTall) "Collapse tile" else "Expand tile",
                                                                    tint = colorScheme.primary,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    EditModeHideBadge(
                                                        onClick = {
                                                            expressHaptics.play(ExpressiveHapticPattern.SOFT_TAP)
                                                            onSetTileVisibility(tile, false)
                                                        }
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
    }
}

@Composable
private fun WideTileContent(
    tile: DashboardTileType,
    weather: WeatherData,
    selectedCity: City,
    language: AppLanguage,
    atmosphere: WeatherAtmosphereTheme,
    condition: WeatherCondition,
    temperatureUnit: TemperatureUnit,
    isFrostedGlassEnabled: Boolean,
    hazeState: HazeState?,
    isColorful: Boolean,
    showRadarSourceBadge: Boolean,
    showRadarZoomBadge: Boolean,
    isEditMode: Boolean,
    onWeeklyDayClick: (Int) -> Unit,
    onRadarClick: () -> Unit
) {
    when (tile) {
        DashboardTileType.WEEKLY_FORECAST -> {
            WeeklyForecastSection(
                dailyList = weather.dailyForecast,
                temperatureUnit = temperatureUnit,
                atmosphere = atmosphere,
                onDayClick = { idx -> if (!isEditMode) onWeeklyDayClick(idx) },
                condition = condition,
                isFrostedGlassEnabled = isFrostedGlassEnabled,
                hazeState = hazeState,
                isColorful = isColorful,
                isTileMode = true,
                modifier = Modifier.fillMaxSize()
            )
        }
        DashboardTileType.RADAR -> {
            RadarCardSection(
                latitude = selectedCity.latitude,
                longitude = selectedCity.longitude,
                cityName = selectedCity.localizedName(language),
                country = selectedCity.country,
                atmosphere = atmosphere,
                onClick = { if (!isEditMode) onRadarClick() },
                condition = condition,
                isFrostedGlassEnabled = isFrostedGlassEnabled,
                hazeState = hazeState,
                isColorful = isColorful,
                showSourceBadge = showRadarSourceBadge,
                showZoomBadge = showRadarZoomBadge,
                isTileMode = true,
                isEditMode = isEditMode,
                modifier = Modifier.fillMaxSize()
            )
        }
        else -> Unit
    }
}

@Composable
private fun EditModeHideBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.65f)),
        shadowElevation = 4.dp,
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Hide tile",
                tint = colorScheme.error,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TabletEditModeToolbar(
    hiddenRestoreTiles: List<DashboardTileType>,
    showRestoreAiSummary: Boolean,
    isFrostedGlassEnabled: Boolean,
    isDark: Boolean,
    hazeState: HazeState?,
    language: AppLanguage,
    strings: io.github.nemynew.expressiveweather.data.AppStrings,
    onRestoreTile: (DashboardTileType) -> Unit,
    onRestoreAiSummary: () -> Unit,
    onResetLayout: () -> Unit,
    onDone: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val title = when (language) {
        AppLanguage.JAPANESE -> "レイアウト編集"
        AppLanguage.KOREAN -> "레이아웃 편집"
        AppLanguage.SIMPLIFIED_CHINESE -> "编辑布局"
        AppLanguage.TRADITIONAL_CHINESE -> "編輯版面"
        AppLanguage.ENGLISH -> "Edit Layout"
        AppLanguage.SPANISH -> "Editar diseño"
        AppLanguage.FRENCH -> "Modifier la disposition"
        AppLanguage.PORTUGUESE -> "Editar layout"
        AppLanguage.RUSSIAN -> "Настройка сетки"
        AppLanguage.VIETNAMESE -> "Chỉnh sửa bố cục"
        AppLanguage.ITALIAN -> "Modifica layout"
    }
    val subtitle = when (language) {
        AppLanguage.JAPANESE -> "タイルをドラッグまたは長押しで並べ替え・サイズ変更・非表示"
        AppLanguage.KOREAN -> "타일을 드래그하거나 길게 눌러 정렬·크기 변경·숨기기"
        AppLanguage.SIMPLIFIED_CHINESE -> "拖动或长按卡片即可重新排列、调整大小或隐藏"
        AppLanguage.TRADITIONAL_CHINESE -> "拖曳或長按卡片即可重新排列、調整大小或隱藏"
        AppLanguage.ENGLISH -> "Drag or press and hold tiles to reorder, resize, or hide"
        AppLanguage.SPANISH -> "Arrastra o mantén pulsado para mover, redimensionar u ocultar"
        AppLanguage.FRENCH -> "Glissez ou maintenez les tuiles pour réorganiser, redimensionner ou masquer"
        AppLanguage.PORTUGUESE -> "Arraste ou pressione e segure para reorganizar, redimensionar ou ocultar"
        AppLanguage.RUSSIAN -> "Перетаскивайте или удерживайте плитки для перемещения и изменения размера"
        AppLanguage.VIETNAMESE -> "Kéo hoặc nhấn giữ ô để sắp xếp, đổi cỡ hoặc ẩn"
        AppLanguage.ITALIAN -> "Trascina o tieni premuti i riquadri per spostarli, ridimensionarli o nasconderli"
    }
    val resetLabel = when (language) {
        AppLanguage.JAPANESE -> "初期配置"
        AppLanguage.KOREAN -> "초기화"
        AppLanguage.SIMPLIFIED_CHINESE -> "重置"
        AppLanguage.TRADITIONAL_CHINESE -> "重設"
        AppLanguage.ENGLISH -> "Reset"
        AppLanguage.SPANISH -> "Restablecer"
        AppLanguage.FRENCH -> "Réinitialiser"
        AppLanguage.PORTUGUESE -> "Redefinir"
        AppLanguage.RUSSIAN -> "Сброс"
        AppLanguage.VIETNAMESE -> "Đặt lại"
        AppLanguage.ITALIAN -> "Ripristina"
    }
    val doneLabel = when (language) {
        AppLanguage.JAPANESE -> "完了"
        AppLanguage.KOREAN -> "완료"
        AppLanguage.SIMPLIFIED_CHINESE -> "完成"
        AppLanguage.TRADITIONAL_CHINESE -> "完成"
        AppLanguage.ENGLISH -> "Done"
        AppLanguage.SPANISH -> "Listo"
        AppLanguage.FRENCH -> "Terminé"
        AppLanguage.PORTUGUESE -> "Concluir"
        AppLanguage.RUSSIAN -> "Готово"
        AppLanguage.VIETNAMESE -> "Xong"
        AppLanguage.ITALIAN -> "Fine"
    }
    val hiddenHeader = when (language) {
        AppLanguage.JAPANESE -> "非表示のタイルを追加"
        AppLanguage.KOREAN -> "숨겨진 타일 추가"
        AppLanguage.SIMPLIFIED_CHINESE -> "添加已隐藏的磁贴"
        AppLanguage.TRADITIONAL_CHINESE -> "新增已隱藏的磚塊"
        AppLanguage.ENGLISH -> "Add hidden tiles"
        AppLanguage.SPANISH -> "Añadir tarjetas ocultas"
        AppLanguage.FRENCH -> "Ajouter les tuiles masquées"
        AppLanguage.PORTUGUESE -> "Adicionar blocos ocultos"
        AppLanguage.RUSSIAN -> "Добавить скрытые плитки"
        AppLanguage.VIETNAMESE -> "Thêm ô đã ẩn"
        AppLanguage.ITALIAN -> "Aggiungi riquadri nascosti"
    }

    val toolbarShape = RoundedCornerShape(28.dp)
    val toolbarColor = getFrostedCardColor(
        isFrosted = isFrostedGlassEnabled,
        isDark = isDark,
        colorScheme = colorScheme
    ).copy(alpha = if (isDark) 0.86f else 0.90f)
    val toolbarBorder = getFrostedCardBorder(
        isFrosted = isFrostedGlassEnabled,
        isDark = isDark
    )

    Surface(
        shape = toolbarShape,
        color = toolbarColor,
        border = toolbarBorder,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlassEffect(
                hazeState = hazeState,
                isFrosted = isFrostedGlassEnabled,
                shape = toolbarShape
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DashboardCustomize,
                            contentDescription = null,
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = onResetLayout,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = resetLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Button(
                        onClick = onDone,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 15.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = doneLabel, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (hiddenRestoreTiles.isNotEmpty() || showRestoreAiSummary) {
                HorizontalDivider(
                    color = colorScheme.outlineVariant.copy(alpha = 0.45f),
                    thickness = 0.8.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = hiddenHeader,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showRestoreAiSummary) {
                            AssistChip(
                                onClick = onRestoreAiSummary,
                                shape = CircleShape,
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    labelColor = colorScheme.onSecondaryContainer,
                                    leadingIconContentColor = colorScheme.onSecondaryContainer
                                ),
                                border = null,
                                label = {
                                    Text(
                                        text = aiSummaryTitle(language),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                        hiddenRestoreTiles.forEach { tile ->
                            AssistChip(
                                onClick = { onRestoreTile(tile) },
                                shape = CircleShape,
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    labelColor = colorScheme.onSecondaryContainer,
                                    leadingIconContentColor = colorScheme.onSecondaryContainer
                                ),
                                border = null,
                                label = {
                                    Text(
                                        text = tile.getLocalizedTitle(strings, language),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
