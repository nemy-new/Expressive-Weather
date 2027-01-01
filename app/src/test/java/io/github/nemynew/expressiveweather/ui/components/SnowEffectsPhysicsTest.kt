package io.github.nemynew.expressiveweather.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnowEffectsPhysicsTest {

    @Test
    fun snowPhase_wrapsPositiveAndNegativeIntoUnitInterval() {
        assertEquals(0.25f, snowPhase(1.25f), 0.0001f)
        assertEquals(0.75f, snowPhase(-0.25f), 0.0001f)
        assertEquals(0.0f, snowPhase(3.0f), 0.0001f)
    }

    @Test
    fun computeSnowHorizontalVelocity_respondsToTiltDirectionAndHandlesNonFinite() {
        // 右傾き (tiltX < 0) で画面右(+X)へ流れる
        val rightTiltVel = computeSnowHorizontalVelocity(
            tiltX = -0.8f,
            baseBreeze = 0f,
            gustDirection = 0f,
            gustEnergy = 0f
        )
        assertTrue(rightTiltVel > 0.2f)

        // 左傾き (tiltX > 0) で画面左(-X)へ流れる
        val leftTiltVel = computeSnowHorizontalVelocity(
            tiltX = 0.8f,
            baseBreeze = 0f,
            gustDirection = 0f,
            gustEnergy = 0f
        )
        assertTrue(leftTiltVel < -0.2f)

        // NaN 耐性
        val safeVel = computeSnowHorizontalVelocity(
            tiltX = Float.NaN,
            baseBreeze = 0.02f,
            gustDirection = 0f,
            gustEnergy = 0f
        )
        assertEquals(0.02f, safeVel, 0.0001f)
    }

    @Test
    fun computeSnowFallMultiplier_loftReducesFallDuringGustAndStaysBounded() {
        val calm = computeSnowFallMultiplier(tiltY = 0f, gustEnergy = 0f)
        val gusting = computeSnowFallMultiplier(tiltY = 0f, gustEnergy = 1.0f)
        assertEquals(1.0f, calm, 0.0001f)
        assertTrue(gusting < calm)
        assertTrue(computeSnowFallMultiplier(tiltY = -1.5f, gustEnergy = 0f) <= 1.85f)
        assertTrue(computeSnowFallMultiplier(tiltY = 1.5f, gustEnergy = 1.0f) >= 0.35f)
    }
}
