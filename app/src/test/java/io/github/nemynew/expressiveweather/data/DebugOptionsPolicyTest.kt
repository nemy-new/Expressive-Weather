package io.github.nemynew.expressiveweather.data

import io.github.nemynew.expressiveweather.ui.screens.SettingsActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugOptionsPolicyTest {

    @After
    fun tearDown() {
        DebugOptionsPolicy.isEnabledOverrideForTest = null
        MoonPhaseSimulator.clear(null)
    }

    @Test
    fun releaseMode_disablesAllDebugRepositoryOptionsAndKeepsRadarSourceAttribution() {
        val repo = WeatherRepository()

        // まずデバッグモードで各種デバッグフラグを ON にする（アップデート前の残留設定を再現）
        DebugOptionsPolicy.isEnabledOverrideForTest = true
        repo.setRadarDebugZoomEnabled(true)
        repo.setRadarDebugSourceEnabled(false)
        repo.setShowAllJapanRadarLayers(true)
        repo.setKikikuruTestEnabled(true)
        repo.setNwsTestEnabled(true)
        repo.setGdacsTestEnabled(true)
        repo.setWmoTestEnabled(true)
        repo.setMeteoAlarmTestEnabled(true)

        assertTrue(repo.getRadarDebugZoomEnabled())
        assertFalse(repo.getRadarDebugSourceEnabled())
        assertTrue(repo.getShowAllJapanRadarLayers())
        assertTrue(repo.getKikikuruTestEnabled())
        assertTrue(repo.getNwsTestEnabled())
        assertTrue(repo.getGdacsTestEnabled())
        assertTrue(repo.getWmoTestEnabled())
        assertTrue(repo.getMeteoAlarmTestEnabled())

        // リリースモード（BuildConfig.DEBUG == false 相当）ではすべて安全値に強制無効化される
        DebugOptionsPolicy.isEnabledOverrideForTest = false
        assertFalse(DebugOptionsPolicy.isAvailable)
        assertFalse(repo.getRadarDebugZoomEnabled())
        assertTrue(repo.getRadarDebugSourceEnabled()) // 出典クレジット表記はリリース版で常時表示
        assertFalse(repo.getShowAllJapanRadarLayers())
        assertFalse(repo.getKikikuruTestEnabled())
        assertFalse(repo.getNwsTestEnabled())
        assertFalse(repo.getGdacsTestEnabled())
        assertFalse(repo.getWmoTestEnabled())
        assertFalse(repo.getMeteoAlarmTestEnabled())

        // リリースモード中の setter 呼び出しも無視される
        repo.setRadarDebugZoomEnabled(true)
        repo.setKikikuruTestEnabled(true)
        assertFalse(repo.getRadarDebugZoomEnabled())
        assertFalse(repo.getKikikuruTestEnabled())
    }

    @Test
    fun releaseMode_ignoresMoonPhaseSimulatorOverrides() {
        DebugOptionsPolicy.isEnabledOverrideForTest = false
        MoonPhaseSimulator.clear(null)
        MoonPhaseSimulator.setSimulatedPhase(null, 0.5f)
        MoonPhaseSimulator.setSimulatedSouthernHemisphere(null, true)

        assertNull(MoonPhaseSimulator.overridePhaseFraction.value)
        assertNull(MoonPhaseSimulator.overrideSouthernHemisphere.value)
        // 強制的に override 引数を渡してもリリースモードでは実緯度（北半球=+35.69 -> false）が優先される
        assertFalse(MoonPhaseSimulator.resolveIsSouthernHemisphere(35.69, overrideValue = true))
        assertTrue(MoonPhaseSimulator.resolveIsSouthernHemisphere(-33.86, overrideValue = false))

        // デバッグモードでは従来どおりシミュレーターが動作する
        DebugOptionsPolicy.isEnabledOverrideForTest = true
        MoonPhaseSimulator.setSimulatedPhase(null, 0.5f)
        MoonPhaseSimulator.setSimulatedSouthernHemisphere(null, true)
        assertEquals(0.5f, MoonPhaseSimulator.overridePhaseFraction.value!!, 0.0001f)
        assertTrue(MoonPhaseSimulator.resolveIsSouthernHemisphere(35.69))
    }

    @Test
    fun settingsActivity_runIfDebugAvailable_blocksCallbackWhenUnavailable() {
        DebugOptionsPolicy.isEnabledOverrideForTest = false
        var executed = false
        SettingsActivity.runIfDebugAvailable {
            executed = true
        }
        assertFalse("Callback must not run when DebugOptionsPolicy.isAvailable is false", executed)

        DebugOptionsPolicy.isEnabledOverrideForTest = true
        SettingsActivity.runIfDebugAvailable {
            executed = true
        }
        assertTrue("Callback should run when DebugOptionsPolicy.isAvailable is true", executed)
    }
}
