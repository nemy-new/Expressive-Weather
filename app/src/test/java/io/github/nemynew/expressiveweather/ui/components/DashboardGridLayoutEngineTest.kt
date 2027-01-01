package io.github.nemynew.expressiveweather.ui.components

import io.github.nemynew.expressiveweather.data.WeatherRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardGridLayoutEngineTest {

    @Test
    fun resolveColumns_returns4ForFoldableAndTabletAnd2ForNarrowSplit() {
        assertEquals(2, DashboardGridLayoutEngine.resolveColumns(400f))
        assertEquals(2, DashboardGridLayoutEngine.resolveColumns(539f))
        assertEquals(4, DashboardGridLayoutEngine.resolveColumns(540f))
        assertEquals(4, DashboardGridLayoutEngine.resolveColumns(620f))
        assertEquals(4, DashboardGridLayoutEngine.resolveColumns(1020f))
    }

    @Test
    fun layout_fourOneByOneTilesFitInSingleRowOfFourColumns() {
        val specs = listOf(
            DashboardGridSpec(DashboardTileType.WIND),
            DashboardGridSpec(DashboardTileType.UV),
            DashboardGridSpec(DashboardTileType.AQI),
            DashboardGridSpec(DashboardTileType.HUMIDITY)
        )
        val result = DashboardGridLayoutEngine.layout(specs, columns = 4)

        assertEquals(1, result.totalRows)
        assertEquals(4, result.placements.size)
        assertEquals(PlacedDashboardTile(DashboardTileType.WIND, col = 0, row = 0, spanX = 1, spanY = 1), result.placements[0])
        assertEquals(PlacedDashboardTile(DashboardTileType.UV, col = 1, row = 0, spanX = 1, spanY = 1), result.placements[1])
        assertEquals(PlacedDashboardTile(DashboardTileType.AQI, col = 2, row = 0, spanX = 1, spanY = 1), result.placements[2])
        assertEquals(PlacedDashboardTile(DashboardTileType.HUMIDITY, col = 3, row = 0, spanX = 1, spanY = 1), result.placements[3])
    }

    @Test
    fun layout_defaultOrderWithRadar2x2PacksIntoExact4x4Grid() {
        val specs = DashboardTileType.DEFAULT_ORDER.map { DashboardGridSpec(it) }
        val result = DashboardGridLayoutEngine.layout(specs, columns = 4)

        assertEquals(4, result.totalRows)
        assertEquals(PlacedDashboardTile(DashboardTileType.WEEKLY_FORECAST, col = 0, row = 0, spanX = 2, spanY = 1), result.placementOf(DashboardTileType.WEEKLY_FORECAST))
        assertEquals(PlacedDashboardTile(DashboardTileType.RADAR, col = 2, row = 0, spanX = 2, spanY = 2), result.placementOf(DashboardTileType.RADAR))
        assertEquals(PlacedDashboardTile(DashboardTileType.WIND, col = 0, row = 1, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.WIND))
        assertEquals(PlacedDashboardTile(DashboardTileType.UV, col = 1, row = 1, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.UV))
        assertEquals(PlacedDashboardTile(DashboardTileType.MOON_PHASE, col = 3, row = 3, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.MOON_PHASE))
        val totalCells = result.placements.sumOf { it.spanX * it.spanY }
        assertEquals(16, totalCells)
    }

    @Test
    fun layout_twoWideTwoByOneTilesSitSideBySideInRow0() {
        val specs = listOf(
            DashboardGridSpec(DashboardTileType.WEEKLY_FORECAST, spanX = 2, spanY = 1),
            DashboardGridSpec(DashboardTileType.RADAR, spanX = 2, spanY = 1)
        )
        val result = DashboardGridLayoutEngine.layout(specs, columns = 4)

        assertEquals(1, result.totalRows)
        assertEquals(PlacedDashboardTile(DashboardTileType.WEEKLY_FORECAST, col = 0, row = 0, spanX = 2, spanY = 1), result.placements[0])
        assertEquals(PlacedDashboardTile(DashboardTileType.RADAR, col = 2, row = 0, spanX = 2, spanY = 1), result.placements[1])
    }

    @Test
    fun layout_densePackingFillsGapNextToWideAndSingleTile() {
        // [2x1, 1x1, 2x1, 1x1] -> 4番目の1x1がRow0 Col3の空きスロットに自動で詰まる
        val specs = listOf(
            DashboardGridSpec(DashboardTileType.WEEKLY_FORECAST, spanX = 2, spanY = 1),
            DashboardGridSpec(DashboardTileType.WIND),
            DashboardGridSpec(DashboardTileType.RADAR, spanX = 2, spanY = 1),
            DashboardGridSpec(DashboardTileType.UV)
        )
        val result = DashboardGridLayoutEngine.layout(specs, columns = 4)

        assertEquals(2, result.totalRows)
        assertEquals(PlacedDashboardTile(DashboardTileType.WEEKLY_FORECAST, col = 0, row = 0, spanX = 2, spanY = 1), result.placementOf(DashboardTileType.WEEKLY_FORECAST))
        assertEquals(PlacedDashboardTile(DashboardTileType.WIND, col = 2, row = 0, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.WIND))
        assertEquals(PlacedDashboardTile(DashboardTileType.RADAR, col = 0, row = 1, spanX = 2, spanY = 1), result.placementOf(DashboardTileType.RADAR))
        assertEquals(PlacedDashboardTile(DashboardTileType.UV, col = 3, row = 0, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.UV))
    }

    @Test
    fun layout_tallTwoByTwoTilePacksFourOneByOneTilesBesideIt() {
        val specs = listOf(
            DashboardGridSpec(DashboardTileType.RADAR, spanX = 2, spanY = 2),
            DashboardGridSpec(DashboardTileType.WIND),
            DashboardGridSpec(DashboardTileType.UV),
            DashboardGridSpec(DashboardTileType.AQI),
            DashboardGridSpec(DashboardTileType.HUMIDITY)
        )
        val result = DashboardGridLayoutEngine.layout(specs, columns = 4)

        assertEquals(2, result.totalRows)
        assertEquals(PlacedDashboardTile(DashboardTileType.RADAR, col = 0, row = 0, spanX = 2, spanY = 2), result.placementOf(DashboardTileType.RADAR))
        assertEquals(PlacedDashboardTile(DashboardTileType.WIND, col = 2, row = 0, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.WIND))
        assertEquals(PlacedDashboardTile(DashboardTileType.UV, col = 3, row = 0, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.UV))
        assertEquals(PlacedDashboardTile(DashboardTileType.AQI, col = 2, row = 1, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.AQI))
        assertEquals(PlacedDashboardTile(DashboardTileType.HUMIDITY, col = 3, row = 1, spanX = 1, spanY = 1), result.placementOf(DashboardTileType.HUMIDITY))
    }

    @Test
    fun layout_twoColumnFallbackKeepsAllTilesInBounds() {
        val specs = listOf(
            DashboardGridSpec(DashboardTileType.WEEKLY_FORECAST, spanX = 2, spanY = 1),
            DashboardGridSpec(DashboardTileType.WIND),
            DashboardGridSpec(DashboardTileType.UV),
            DashboardGridSpec(DashboardTileType.RADAR, spanX = 2, spanY = 1)
        )
        val result = DashboardGridLayoutEngine.layout(specs, columns = 2)

        assertEquals(3, result.totalRows)
        assertTrue(result.placements.all { it.col >= 0 && it.col + it.spanX <= 2 })
        assertEquals(0, result.placementOf(DashboardTileType.WEEKLY_FORECAST)?.row)
        assertEquals(1, result.placementOf(DashboardTileType.WIND)?.row)
        assertEquals(1, result.placementOf(DashboardTileType.UV)?.row)
        assertEquals(2, result.placementOf(DashboardTileType.RADAR)?.row)
    }

    @Test
    fun findSwapTargetIndex_detectsNeighborSlotAndIgnoresFarCoordinates() {
        val specs = listOf(
            DashboardGridSpec(DashboardTileType.WEEKLY_FORECAST, spanX = 2, spanY = 1),
            DashboardGridSpec(DashboardTileType.RADAR, spanX = 2, spanY = 1),
            DashboardGridSpec(DashboardTileType.WIND)
        )
        val layout = DashboardGridLayoutEngine.layout(specs, columns = 4)
        val target = DashboardGridLayoutEngine.findSwapTargetIndex(
            draggingType = DashboardTileType.WEEKLY_FORECAST,
            visualCenterX = 325f,
            visualCenterY = 50f,
            layoutResult = layout,
            cellWidthPx = 100f,
            rowHeightPx = 100f,
            spacingPx = 10f
        )
        assertEquals(1, target)

        val tooFar = DashboardGridLayoutEngine.findSwapTargetIndex(
            draggingType = DashboardTileType.WEEKLY_FORECAST,
            visualCenterX = 1200f,
            visualCenterY = 900f,
            layoutResult = layout,
            cellWidthPx = 100f,
            rowHeightPx = 100f,
            spacingPx = 10f
        )
        assertNull(tooFar)
    }

    @Test
    fun findSwapTargetIndex_respectsInnerRectDeadzoneAndMixed2x2Tile() {
        val specs = listOf(
            DashboardGridSpec(DashboardTileType.WEEKLY_FORECAST, spanX = 2, spanY = 1),
            DashboardGridSpec(DashboardTileType.RADAR, spanX = 2, spanY = 2),
            DashboardGridSpec(DashboardTileType.WIND),
            DashboardGridSpec(DashboardTileType.UV)
        )
        val layout = DashboardGridLayoutEngine.layout(specs, columns = 4)

        // WIND (col=0, row=1) の内側中央に留まっている間はスワップしない
        val stayInOwn = DashboardGridLayoutEngine.findSwapTargetIndex(
            draggingType = DashboardTileType.WIND,
            visualCenterX = 50f,
            visualCenterY = 160f,
            layoutResult = layout,
            cellWidthPx = 100f,
            rowHeightPx = 100f,
            spacingPx = 10f
        )
        assertNull(stayInOwn)

        // WIND を 2x2 RADAR (col=2..3, row=0..1 -> x=220..430, y=0..210) の左上寄り内側へ運ぶと RADAR を検出
        val intoRadar = DashboardGridLayoutEngine.findSwapTargetIndex(
            draggingType = DashboardTileType.WIND,
            visualCenterX = 260f,
            visualCenterY = 150f,
            layoutResult = layout,
            cellWidthPx = 100f,
            rowHeightPx = 100f,
            spacingPx = 10f
        )
        assertEquals(1, intoRadar)
    }

    @Test
    fun mergeVisibleOrder_preservesHiddenTileRelativeSlots() {
        val full = listOf(
            DashboardTileType.WEEKLY_FORECAST,
            DashboardTileType.UV, // hidden
            DashboardTileType.RADAR,
            DashboardTileType.WIND
        )
        val newVisible = listOf(
            DashboardTileType.WIND,
            DashboardTileType.WEEKLY_FORECAST,
            DashboardTileType.RADAR
        )
        val merged = DashboardGridLayoutEngine.mergeVisibleOrder(full, newVisible)

        assertEquals(DashboardTileType.WIND, merged[0])
        assertEquals(DashboardTileType.UV, merged[1])
        assertEquals(DashboardTileType.WEEKLY_FORECAST, merged[2])
        assertEquals(DashboardTileType.RADAR, merged[3])
        assertEquals(DashboardTileType.entries.size, merged.size)
    }

    @Test
    fun repositoryPersistence_roundTripsOrderTallTilesAndReset() {
        val repo = WeatherRepository()
        // 既存の Bento 順を引き継いだ初期順になること
        repo.setBentoCardOrder(listOf(BentoCardType.HUMIDITY, BentoCardType.WIND) + BentoCardType.DEFAULT_ORDER)
        val initial = repo.getTabletDashboardOrder()
        assertEquals(DashboardTileType.WEEKLY_FORECAST, initial[0])
        assertEquals(DashboardTileType.RADAR, initial[1])
        assertTrue(initial.indexOf(DashboardTileType.HUMIDITY) < initial.indexOf(DashboardTileType.WIND))

        // カスタム順序・2x2 設定の保存と復元
        val customOrder = listOf(DashboardTileType.WIND, DashboardTileType.RADAR, DashboardTileType.WEEKLY_FORECAST)
        repo.setTabletDashboardOrder(customOrder)
        assertEquals(DashboardTileType.WIND, repo.getTabletDashboardOrder()[0])
        assertEquals(DashboardTileType.RADAR, repo.getTabletDashboardOrder()[1])

        // スパンオーバーライド（RADAR のみ 2→1 切替を許可、WEEKLY/WIND など supportsTallResize=false は除外される）
        repo.setTabletTileSpanYOverrides(
            mapOf(
                DashboardTileType.RADAR to 1,
                DashboardTileType.WEEKLY_FORECAST to 2,
                DashboardTileType.WIND to 2
            )
        )
        assertEquals(
            mapOf(DashboardTileType.RADAR to 1),
            repo.getTabletTileSpanYOverrides()
        )

        // リセット確認
        repo.resetTabletDashboardLayout()
        assertTrue(repo.getTabletTileSpanYOverrides().isEmpty())
        assertNotNull(repo.getTabletDashboardOrder().firstOrNull())
        assertEquals(DashboardTileType.WEEKLY_FORECAST, repo.getTabletDashboardOrder()[0])
    }
}
