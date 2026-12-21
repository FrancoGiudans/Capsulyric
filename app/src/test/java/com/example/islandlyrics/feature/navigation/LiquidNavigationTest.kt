package com.example.islandlyrics.feature.navigation

import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.MiuixNavigationBarStyle
import org.junit.Assert.assertEquals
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
    fun switchesOnlyOnCrossingAndReturnsToStartOnCancel() {
        val drag = LiquidNavigationDrag(startIndex = 0, lastIndex = 2)
        assertNull(drag.move(0.49f, rtl = false))
        assertEquals(1, drag.move(0.02f, rtl = false))
        assertNull(drag.move(0.4f, rtl = false))
        assertEquals(2, drag.move(0.7f, rtl = false))
        assertEquals(1, drag.move(-0.3f, rtl = false))
        assertEquals(0, drag.cancel())
        assertEquals(0, drag.move(-1f, rtl = false))
        assertNull(drag.cancel())
    }

    @Test
    fun rtlMirrorsMotionAndBoundsFastDrags() {
        val drag = LiquidNavigationDrag(startIndex = 0, lastIndex = 2)
        assertEquals(2, drag.move(-8f, rtl = true))
        assertNull(drag.move(-1f, rtl = true))
        assertEquals(2.35f, drag.position, 0.001f)
        assertEquals(0, drag.move(8f, rtl = true))
        assertEquals(-0.35f, drag.position, 0.001f)
    }

    @Test
    fun resistanceOnlyCompressesOverscroll() {
        assertEquals(1.25f, liquidGlassElasticPosition(1.25f, 2), 0.001f)
        val left = liquidGlassElasticPosition(-0.35f, 2)
        val right = liquidGlassElasticPosition(2.35f, 2)
        assertTrue(left > -0.35f && left < 0f)
        assertEquals(2f - left, right, 0.001f)
    }
}
