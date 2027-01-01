package io.github.nemynew.expressiveweather.data

import io.github.nemynew.expressiveweather.ui.components.BentoCardType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCustomizationAndOpacityTest {

    @Test
    fun frostedGlassOpacity_defaultsAndClampsWithinValidRange() {
        val repo = WeatherRepository()
        // 未設定ユーザーは新しいデフォルト (85%) を受け取る
        assertEquals(WeatherRepository.DEFAULT_FROSTED_GLASS_OPACITY, repo.getFrostedGlassOpacity(), 0.001f)
        assertEquals(0.85f, repo.getFrostedGlassOpacity(), 0.001f)

        // すでに明示的に設定済みのユーザー値（旧デフォルト 0.72f 等を含む）は維持される
        repo.setFrostedGlassOpacity(0.72f)
        assertEquals(0.72f, repo.getFrostedGlassOpacity(), 0.001f)

        repo.setFrostedGlassOpacity(0.10f)
        assertEquals(0.40f, repo.getFrostedGlassOpacity(), 0.001f)

        repo.setFrostedGlassOpacity(1.25f)
        assertEquals(0.95f, repo.getFrostedGlassOpacity(), 0.001f)

        repo.setFrostedGlassOpacity(0.65f)
        assertEquals(0.65f, repo.getFrostedGlassOpacity(), 0.001f)
    }

    @Test
    fun homeSectionVisibility_defaultsToTrueAndPersistsToggles() {
        val repo = WeatherRepository()
        assertTrue(repo.isHomeHourlyVisible())
        assertTrue(repo.isHomeWeeklyVisible())
        assertTrue(repo.isHomeRadarVisible())

        repo.setHomeHourlyVisible(false)
        repo.setHomeWeeklyVisible(false)
        repo.setHomeRadarVisible(false)

        assertFalse(repo.isHomeHourlyVisible())
        assertFalse(repo.isHomeWeeklyVisible())
        assertFalse(repo.isHomeRadarVisible())
    }

    @Test
    fun hiddenBentoCards_persistsSelectedCardsAndRestoresCleanly() {
        val repo = WeatherRepository()
        assertTrue(repo.getHiddenBentoCards().isEmpty())

        val hidden = setOf(BentoCardType.VISIBILITY, BentoCardType.MOON_PHASE)
        repo.setHiddenBentoCards(hidden)
        assertEquals(hidden, repo.getHiddenBentoCards())

        repo.setHiddenBentoCards(emptySet())
        assertTrue(repo.getHiddenBentoCards().isEmpty())
    }
}
