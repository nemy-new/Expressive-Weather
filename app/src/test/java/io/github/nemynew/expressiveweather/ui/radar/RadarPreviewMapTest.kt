package io.github.nemynew.expressiveweather.ui.radar

import io.github.nemynew.expressiveweather.data.RadarDataSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarPreviewMapTest {

    @Test
    fun computeBoundsProjection_tokyoBounds_returnsAccurateTileGrid() {
        // 東京周辺の Google Maps visibleRegion 相当
        val proj = RadarPreviewMath.computeBoundsProjection(
            south = 35.40,
            north = 35.95,
            west = 139.35,
            east = 140.15,
            zoom = 10
        )

        assertEquals(10, proj.zoom)
        assertTrue(proj.xRightPx > proj.xLeftPx)
        assertTrue(proj.yBottomPx > proj.yTopPx)
        assertTrue("Expected compact tile grid, got ${proj.tiles.size}", proj.tiles.size in 4..16)
        val maxCoord = 1 shl 10
        proj.tiles.forEach { tc ->
            assertTrue(tc.wrappedX in 0 until maxCoord)
            assertTrue(tc.y in 0 until maxCoord)
        }

        // 中心（新宿付近）のタイルが含まれること
        val (centerX, centerY) = RadarPreviewMath.latLonToWorldPixel(35.69, 139.70, 10)
        val cx = kotlin.math.floor(centerX / RadarPreviewMath.TILE_SIZE).toInt()
        val cy = kotlin.math.floor(centerY / RadarPreviewMath.TILE_SIZE).toInt()
        assertTrue(proj.tiles.any { it.wrappedX == cx && it.y == cy })
    }

    @Test
    fun computeBoundsProjection_antimeridian_wrapsLongitudeCleanly() {
        val proj = RadarPreviewMath.computeBoundsProjection(
            south = -5.0,
            north = 5.0,
            west = 175.0,
            east = -175.0,
            zoom = 4
        )

        val worldTiles = 1 shl 4
        assertTrue(proj.xRightPx > proj.xLeftPx)
        assertTrue(proj.tiles.isNotEmpty())
        assertTrue(proj.tiles.all { it.wrappedX in 0 until worldTiles })
        assertTrue(proj.tiles.any { it.wrappedX == 0 })
        assertTrue(proj.tiles.any { it.wrappedX == worldTiles - 1 })
    }

    @Test
    fun estimateBoundsFromCamera_producesSymmetricBoundsAroundCenter() {
        val bounds = RadarPreviewMath.estimateBoundsFromCamera(
            latitude = 35.6895,
            longitude = 139.6917,
            zoom = 10f,
            widthPx = 900,
            heightPx = 600,
            density = 3f
        )
        val (south, north, west, east) = bounds
        assertTrue("north ($north) must be > south ($south)", north > south)
        assertTrue("east ($east) must be > west ($west)", east > west)
        assertEquals(35.6895, (south + north) / 2.0, 0.02)
        assertEquals(139.6917, (west + east) / 2.0, 0.02)
    }

    @Test
    fun chooseRadarTileZoom_matchesEachProviderResolution() {
        assertEquals(10, RadarPreviewMath.chooseRadarTileZoom(RadarDataSource.JMA_NOWCAST, 35.4, 36.0))
        assertEquals(8, RadarPreviewMath.chooseRadarTileZoom(RadarDataSource.JMA_NOWCAST, 34.0, 37.5))
        assertEquals(9, RadarPreviewMath.chooseRadarTileZoom(RadarDataSource.US_NEXRAD_HRRR, 40.4, 41.0))
        assertEquals(7, RadarPreviewMath.chooseRadarTileZoom(RadarDataSource.RAIN_VIEWER, 51.2, 51.8))
    }

    @Test
    fun resolveOverlayWindowIndices_minimizesPreviewOverlaysWhenIdle() {
        assertEquals(
            setOf(5),
            RadarPreviewMath.resolveOverlayWindowIndices(
                targetIndex = 5,
                frameCount = 12,
                isInteractive = false,
                isPlaying = false
            )
        )
        assertEquals(
            setOf(4, 5, 6),
            RadarPreviewMath.resolveOverlayWindowIndices(
                targetIndex = 5,
                frameCount = 12,
                isInteractive = false,
                isPlaying = true
            )
        )
        assertEquals(
            setOf(0, 1),
            RadarPreviewMath.resolveOverlayWindowIndices(
                targetIndex = 0,
                frameCount = 12,
                isInteractive = true,
                isPlaying = false
            )
        )
        assertTrue(RadarPreviewMath.resolveOverlayWindowIndices(0, 0, true, false).isEmpty())
        assertTrue(RadarPreviewMath.resolveOverlayWindowIndices(-1, 5, false, false).isEmpty())
    }
}
