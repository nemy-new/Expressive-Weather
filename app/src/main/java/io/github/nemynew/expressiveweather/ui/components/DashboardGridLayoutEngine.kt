package io.github.nemynew.expressiveweather.ui.components

import kotlin.math.hypot

/**
 * 2D 統合グリッド上の入力タイル仕様。
 */
data class DashboardGridSpec(
    val type: DashboardTileType,
    val spanX: Int = type.defaultSpanX,
    val spanY: Int = type.defaultSpanY
)

/**
 * 2D 統合グリッド上の計算済み配置スロット。
 */
data class PlacedDashboardTile(
    val type: DashboardTileType,
    val col: Int,
    val row: Int,
    val spanX: Int,
    val spanY: Int
)

/**
 * 2D パッキング結果。
 */
data class DashboardGridLayoutResult(
    val columns: Int,
    val totalRows: Int,
    val placements: List<PlacedDashboardTile>
) {
    fun placementOf(type: DashboardTileType): PlacedDashboardTile? =
        placements.firstOrNull { it.type == type }
}

/**
 * タブレット・折りたたみ大画面向けの 2D Dense Packing グリッドレイアウトエンジン（純粋 Kotlin）。
 *
 * - 最大 4 カラム（1x1 が横 4 個、2x1 が横 2 個、または 2x1 + 1x1×2）。
 * - 狭い分割画面では 2 カラムへ自動フォールバック（偶数維持で 2x1 が常に整列）。
 * - Dense Packing により、`2x1` と `1x1` が混在しても空きスロットを先頭から自動で詰めて空洞を防ぐ。
 */
object DashboardGridLayoutEngine {

    /**
     * 利用可能なコンテンツ幅（dp）からグリッド列数を決定する。
     * 折りたたみ開（左レール 76dp 除外後 ~560dp）〜タブレット横まで一貫して 4 列を維持し、
     * 狭いマルチウィンドウ（< 540dp）では 2 列にフォールバックする。
     */
    fun resolveColumns(availableWidthDp: Float): Int {
        return if (availableWidthDp >= 540f) 4 else 2
    }

    /**
     * タイル順序リストを 2D Dense Packing で配置する。
     */
    fun layout(
        tiles: List<DashboardGridSpec>,
        columns: Int
    ): DashboardGridLayoutResult {
        val safeColumns = columns.coerceAtLeast(1)
        if (tiles.isEmpty()) {
            return DashboardGridLayoutResult(
                columns = safeColumns,
                totalRows = 0,
                placements = emptyList()
            )
        }

        // occupied[row][col]
        val occupied = mutableListOf<BooleanArray>()

        fun ensureRows(requiredRows: Int) {
            while (occupied.size < requiredRows) {
                occupied.add(BooleanArray(safeColumns))
            }
        }

        fun canPlace(row: Int, col: Int, spanX: Int, spanY: Int): Boolean {
            if (col < 0 || col + spanX > safeColumns) return false
            ensureRows(row + spanY)
            for (r in row until row + spanY) {
                for (c in col until col + spanX) {
                    if (occupied[r][c]) return false
                }
            }
            return true
        }

        fun markPlaced(row: Int, col: Int, spanX: Int, spanY: Int) {
            ensureRows(row + spanY)
            for (r in row until row + spanY) {
                for (c in col until col + spanX) {
                    occupied[r][c] = true
                }
            }
        }

        val placements = ArrayList<PlacedDashboardTile>(tiles.size)
        var maxRowExclusive = 0

        for (tile in tiles) {
            val effSpanX = tile.spanX.coerceIn(1, safeColumns)
            val effSpanY = tile.spanY.coerceAtLeast(1)

            var placedRow = 0
            var placedCol = 0
            var found = false
            var r = 0
            while (!found) {
                ensureRows(r + effSpanY)
                for (c in 0..(safeColumns - effSpanX)) {
                    if (canPlace(r, c, effSpanX, effSpanY)) {
                        placedRow = r
                        placedCol = c
                        found = true
                        break
                    }
                }
                if (!found) r++
            }

            markPlaced(placedRow, placedCol, effSpanX, effSpanY)
            if (placedRow + effSpanY > maxRowExclusive) {
                maxRowExclusive = placedRow + effSpanY
            }
            placements.add(
                PlacedDashboardTile(
                    type = tile.type,
                    col = placedCol,
                    row = placedRow,
                    spanX = effSpanX,
                    spanY = effSpanY
                )
            )
        }

        return DashboardGridLayoutResult(
            columns = safeColumns,
            totalRows = maxRowExclusive,
            placements = placements
        )
    }

    /**
     * ドラッグ中タイルの視覚中心座標（px）から、入れ替え先タイルのインデックスを返す。
     *
     * 2×2・2×1・1×1 の異サイズ混在でもガクつきやピンポン振動を起こさないよう、
     * まず視覚中心が別タイルの内側矩形（デッドゾーン付き）に入っているかを判定し、
     * 矩形外の隙間上では最近傍スロットへフォールバックする。
     */
    fun findSwapTargetIndex(
        draggingType: DashboardTileType,
        visualCenterX: Float,
        visualCenterY: Float,
        layoutResult: DashboardGridLayoutResult,
        cellWidthPx: Float,
        rowHeightPx: Float,
        spacingPx: Float
    ): Int? {
        val placements = layoutResult.placements
        val fromIdx = placements.indexOfFirst { it.type == draggingType }
        if (fromIdx < 0) return null

        // 1. まず視覚中心が「現在自分以外のタイル矩形（少し内側にデッドゾーンを設けた領域）」に入っているか判定
        val insetX = cellWidthPx * 0.12f
        val insetY = rowHeightPx * 0.12f
        for (i in placements.indices) {
            val p = placements[i]
            val left = p.col * (cellWidthPx + spacingPx)
            val top = p.row * (rowHeightPx + spacingPx)
            val right = left + p.spanX * cellWidthPx + (p.spanX - 1) * spacingPx
            val bottom = top + p.spanY * rowHeightPx + (p.spanY - 1) * spacingPx

            if (visualCenterX in (left + insetX)..(right - insetX) &&
                visualCenterY in (top + insetY)..(bottom - insetY)
            ) {
                return if (i == fromIdx) null else i
            }
        }

        // 2. 隙間（spacing）上にある場合のみ、最近傍スロット中心との距離で判定
        val thresholdPx = minOf(cellWidthPx, rowHeightPx) * 0.55f + spacingPx * 0.5f
        var bestIdx = -1
        var bestDist = Float.MAX_VALUE

        for (i in placements.indices) {
            val p = placements[i]
            val slotLeft = p.col * (cellWidthPx + spacingPx)
            val slotTop = p.row * (rowHeightPx + spacingPx)
            val slotW = p.spanX * cellWidthPx + (p.spanX - 1) * spacingPx
            val slotH = p.spanY * rowHeightPx + (p.spanY - 1) * spacingPx
            val cx = slotLeft + slotW / 2f
            val cy = slotTop + slotH / 2f

            val dist = hypot((visualCenterX - cx).toDouble(), (visualCenterY - cy).toDouble()).toFloat()
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }

        if (bestIdx < 0 || bestIdx == fromIdx) return null
        return if (bestDist <= thresholdPx) bestIdx else null
    }

    /**
     * 表示中タイルの新しい順序を、非表示タイルの相対位置を保ったまま全体リストへ統合する。
     */
    fun mergeVisibleOrder(
        fullOrder: List<DashboardTileType>,
        newVisibleOrder: List<DashboardTileType>
    ): List<DashboardTileType> {
        val visibleSet = newVisibleOrder.toSet()
        val visibleIter = newVisibleOrder.iterator()
        val result = ArrayList<DashboardTileType>(fullOrder.size)
        for (tile in fullOrder) {
            if (tile in visibleSet) {
                if (visibleIter.hasNext()) {
                    result.add(visibleIter.next())
                }
            } else {
                result.add(tile)
            }
        }
        while (visibleIter.hasNext()) {
            result.add(visibleIter.next())
        }
        return DashboardTileType.normalizeOrder(result)
    }
}
