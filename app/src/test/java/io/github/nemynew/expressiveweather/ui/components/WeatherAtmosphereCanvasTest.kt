package io.github.nemynew.expressiveweather.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherAtmosphereCanvasTest {

    @Test
    fun frameBudgetSkipsHighRefreshFramesAndAcceptsThirtyFpsBoundary() {
        val lastFrame = 1_000_000L

        assertFalse(shouldAdvanceAtmosphereFrame(0L, 100_000_000L))
        assertFalse(shouldAdvanceAtmosphereFrame(lastFrame, lastFrame + 16_000_000L))
        assertTrue(shouldAdvanceAtmosphereFrame(lastFrame, lastFrame + 33_333_333L))
        assertFalse(shouldAdvanceAtmosphereFrame(lastFrame + 1L, lastFrame))
    }
}
