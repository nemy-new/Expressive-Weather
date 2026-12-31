package io.github.nemynew.expressiveweather.ui.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetGlassOpacityTest {

    @Test
    fun zeroOpacityProducesFullyTransparentGlass() {
        assertEquals(0f, normalizeWidgetGlassOpacity(0f), 0.001f)
        assertEquals(0, widgetGlassAlphaByte(0f))
        assertTrue(isWidgetGlassTransparent(0f))
    }

    @Test
    fun opacityIsClampedWithoutChangingNormalValues() {
        assertEquals(0.15f, normalizeWidgetGlassOpacity(0.15f), 0.001f)
        assertEquals(38, widgetGlassAlphaByte(0.15f))
        assertEquals(0.95f, normalizeWidgetGlassOpacity(1f), 0.001f)
        assertEquals(242, widgetGlassAlphaByte(1f))
        assertFalse(isWidgetGlassTransparent(0.15f))
    }

    @Test
    fun invalidOpacityFallsBackToTransparent() {
        assertEquals(0f, normalizeWidgetGlassOpacity(Float.NaN), 0.001f)
        assertTrue(isWidgetGlassTransparent(-1f))
    }
}
