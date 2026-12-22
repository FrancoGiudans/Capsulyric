package com.example.islandlyrics.feature.navigation

import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.MiuixNavigationBarStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidNavigationTest {
    @Test
    fun oldLiquidPreferenceAndOtherStylesRoundTrip() {
        assertEquals(MiuixNavigationBarStyle.LIQUID, MiuixNavigationBarStyle.fromPreference("liquid"))
        for (style in MiuixNavigationBarStyle.entries) {
            assertEquals(style, MiuixNavigationBarStyle.fromPreference(style.preferenceValue))
        }
        assertEquals(MiuixNavigationBarStyle.NORMAL, MiuixNavigationBarStyle.fromPreference(null))
        assertEquals(MiuixNavigationBarStyle.NORMAL, MiuixNavigationBarStyle.fromPreference("unknown"))
        assertTrue(AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE in BackupCategories.APPEARANCE.keyPatterns)
    }

    @Test
    fun touchPreviewsThePressedTabAndSmallMovementsRemainTaps() {
        val drag = LiquidNavigationDrag(down = 1.53f, lastIndex = 2, slop = 0.08f, visiblePosition = 0f, startIndex = 0)
        assertEquals(2f, drag.position, 0f)
        assertNull(drag.moveTo(1.48f))
        assertEquals(2, drag.release(0f, insideBar = true))
        assertFalse(drag.active)
    }

    @Test
    fun crossingSwitchesImmediatelyAndReversingDoesNotWaitForThePager() {
        val drag = LiquidNavigationDrag(0f, 2, 0.08f, 0f, 0)
        assertNull(drag.moveTo(0.49f))
        assertEquals(1, drag.moveTo(0.51f))
        assertNull(drag.moveTo(1.3f))
        assertEquals(2, drag.moveTo(2.4f))
        assertTrue(drag.position > 2f)
        assertEquals(1, drag.moveTo(1.1f))
        assertEquals(0, drag.moveTo(0.25f))
        assertNull(drag.release(-2f, insideBar = true))
    }

    @Test
    fun outsideReleaseKeepsTheLastCrossingButOutsideTapDoesNotNavigate() {
        val drag = LiquidNavigationDrag(1f, 2, 0.08f, 1f, 1)
        assertEquals(0, drag.moveTo(-5f))
        assertNull(drag.moveTo(-4f))
        assertEquals(2, drag.moveTo(10f))
        assertEquals(1, drag.moveTo(1.25f))
        assertEquals(2, drag.moveTo(1.51f))
        assertNull(drag.release(3f, insideBar = false))
        assertEquals(3f, drag.takeReleaseVelocity(), 0f)
        assertEquals(0f, drag.takeReleaseVelocity(), 0f)
        val tap = LiquidNavigationDrag(2f, 2, 0.08f, 0f, 0)
        assertNull(tap.release(0f, insideBar = false))
    }

    @Test
    fun systemCancelRestoresTheOriginalPageOnlyIfItChanged() {
        val drag = LiquidNavigationDrag(0f, 2, 0.08f, 0f, 0)
        assertEquals(1, drag.moveTo(1f))
        assertEquals(2, drag.moveTo(2f))
        assertEquals(0, drag.cancel())
        assertFalse(drag.active)
        assertEquals(0f, drag.takeReleaseVelocity(), 0f)
        val back = LiquidNavigationDrag(0f, 2, 0.08f, 0f, 0)
        back.moveTo(1f)
        back.moveTo(0f)
        assertNull(back.cancel())
    }

    @Test
    fun grabbingEitherEdgePreservesOneToOneMotionInBothDirections() {
        for (down in listOf(0.6f, 1f, 1.4f)) {
            val drag = LiquidNavigationDrag(down, 2, 0.08f, 1f, 1)
            for (delta in listOf(0.1f, -0.1f, 0.45f, -0.45f, 0f)) {
                assertNull(drag.moveTo(down + delta))
                assertEquals(1f + delta, drag.position, 0.0001f)
            }
            assertEquals(2, drag.moveTo(down + 0.51f))
            assertEquals(0, drag.moveTo(down - 0.51f))
        }
    }

    @Test
    fun regrabUsesTheVisibleSpringPosition() {
        val drag = LiquidNavigationDrag(0.8f, 2, 0.08f, 0.71f, 1)
        assertEquals(0.71f, drag.position, 0.001f)
        assertNull(drag.moveTo(0.9f))
        assertEquals(0.81f, drag.position, 0.001f)
        assertNull(drag.release(0f, insideBar = true))
    }

    @Test
    fun logicalCoordinatesMirrorAcrossTheBarIncludingOuterPadding() {
        for (x in listOf(0f, 54f, 104f, 154f, 254f, 308f)) {
            assertEquals(
                liquidTabPosition(x, 308f, 100f, 3, rtl = false),
                liquidTabPosition(308f - x, 308f, 100f, 3, rtl = true),
                0.001f,
            )
        }
        assertEquals(0f, liquidTabPosition(54f, 308f, 100f, 3, rtl = false), 0.001f)
        assertEquals(2f, liquidTabPosition(54f, 308f, 100f, 3, rtl = true), 0.001f)
    }

    @Test
    fun overscrollIsSymmetricAndLimitedToElevenDpAtEveryBarWidth() {
        for (tabWidth in listOf(72f, 96f, 117f)) {
            assertEquals(1.25f, liquidGlassElasticPosition(1.25f, 2, tabWidth), 0.001f)
            for (over in listOf(0.01f, 0.5f, 5f)) {
                val left = liquidGlassElasticPosition(-over, 2, tabWidth)
                val right = liquidGlassElasticPosition(2f + over, 2, tabWidth)
                assertTrue(left > -over && left < 0f)
                assertTrue(-left * tabWidth < 11f)
                assertEquals(2f - left, right, 0.001f)
            }
        }
    }

    @Test
    fun motionStretchesBothWaysAndRelaxesWhenStill() {
        assertEquals(0f, liquidLensStretch(0f), 0f)
        assertEquals(0.5f, liquidLensStretch(8f), 0.001f)
        assertEquals(liquidLensStretch(12f), liquidLensStretch(-12f), 0f)
        assertTrue(liquidLensStretch(1000f) in 0.9f..1f)
    }

    @Test
    fun releaseCarriesOnlyMomentumTowardsTheFinalTarget() {
        assertEquals(0f, liquidReleaseVelocity(9f, -0.2f), 0f)
        assertEquals(0f, liquidReleaseVelocity(-10f, 0f), 0f)
        assertEquals(-3f, liquidReleaseVelocity(-3f, -0.3f), 0f)
        assertEquals(10f, liquidReleaseVelocity(40f, 0.5f), 0f)
        assertEquals(0.28f, liquidReleaseVelocity(40f, 0.01f), 0.001f)
    }

    @Test
    fun narrowScreensReserveSpaceForTheLiftedEnds() {
        assertEquals(254f, liquidBarWidthDp(320f), 0.001f)
        assertEquals(272f, liquidBarWidthDp(360f), 0.001f)
        assertEquals(360f, liquidBarWidthDp(600f), 0.001f)
        for (width in listOf(280f, 320f, 336f, 360f, 412f, 480f, 600f)) {
            val bar = liquidBarWidthDp(width)
            val pitch = (bar + 12f - 8f) / 3f
            val over = -liquidGlassElasticPosition(-1f, 2, pitch) * pitch
            val cap = pitch * (0.19f + 0.18f * liquidLensStretch(30f)) / 2f
            assertTrue(6f + 4f + over + cap - 4f < (width - bar) / 2f)
        }
    }
}
