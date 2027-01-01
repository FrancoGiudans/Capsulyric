package com.example.islandlyrics.core.settings

import com.example.islandlyrics.core.theme.ThemeHelper
import com.example.islandlyrics.ui.overlay.floating.floatingPreferences
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MiuixPureBlackBackupTest {
    private val key = AppPreferences.Keys.MIUIX_THEME_PURE_BLACK

    @Test
    fun acceptsBothRawAndWrappedBooleans() {
        for (value in listOf(true, false)) {
            val wrapped = JSONObject().put("type", "boolean").put("value", value)
            assertEquals(value, SettingsBackupManager.unwrapBooleanValue(value))
            assertEquals(value, SettingsBackupManager.unwrapBooleanValue(wrapped))
        }
    }

    @Test
    fun rejectsWrongTypesAndMalformedWrappersWithoutCoercion() {
        val invalid = listOf(
            null, JSONObject.NULL, "true", "false", 1, 0,
            JSONObject("""{"type":"int","value":1}"""),
            JSONObject("""{"type":"string","value":true}"""),
            JSONObject("""{"type":"boolean","value":"false"}"""),
            JSONObject("""{"type":"boolean","value":1}"""),
            JSONObject("""{"type":"boolean","value":null}"""),
            JSONObject("""{"type":"boolean"}"""),
            JSONObject("""{"value":true}"""),
        )
        for (value in invalid) {
            assertNull("Unexpected boolean for $value", SettingsBackupManager.unwrapBooleanValue(value))
        }
        for (badString in listOf(
            "",
            123,
            JSONObject("""{"type":"string","value":""}"""),
            JSONObject("""{"type":"string","value":123}"""),
            JSONObject("""{"type":"string","value":true}"""),
            JSONObject("""{"type":"int","value":"liquid"}"""),
        )) {
            assertNull("Unexpected string for $badString", SettingsBackupManager.unwrapStringValue(badString))
        }
        assertEquals("liquid", SettingsBackupManager.unwrapStringValue(JSONObject("""{"type":"string","value":"liquid"}""")))
    }

    @Test
    fun invalidNavigationStyleFallsBackToTheLegacyFlagOrDefault() {
        val values = mutableMapOf<String, Any>(AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE to 1)
        val prefs = floatingPreferences(values)
        assertEquals(MiuixNavigationBarStyle.NORMAL, AppPreferences.miuixNavigationBarStyle(prefs))
        values[AppPreferences.Keys.MIUIX_FLOATING_BOTTOM_BAR_ENABLED] = true
        assertEquals(MiuixNavigationBarStyle.FLOATING, AppPreferences.miuixNavigationBarStyle(prefs))
        assertFalse(values.containsKey(AppPreferences.Keys.MIUIX_FLOATING_BOTTOM_BAR_ENABLED))
        assertEquals("floating", values[AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE])
    }

    @Test
    fun invalidMiuixValuesDefaultOffWithoutRewritingPreferences() {
        val values = mutableMapOf<String, Any>(
            AppPreferences.Keys.MATERIAL_THEME_PURE_BLACK to true,
            AppPreferences.Keys.THEME_PURE_BLACK to true,
        )
        val prefs = floatingPreferences(values)
        assertFalse(ThemeHelper.getMiuixPureBlack(prefs))
        for (invalid in listOf("true", 1, 1L, 1f, setOf("true"))) {
            values[key] = invalid
            assertFalse(ThemeHelper.getMiuixPureBlack(prefs))
            assertEquals(invalid, values[key])
        }
        prefs.edit().putBoolean(key, true).apply()
        assertTrue(ThemeHelper.getMiuixPureBlack(prefs))
        prefs.edit().putBoolean(key, false).apply()
        assertFalse(ThemeHelper.getMiuixPureBlack(prefs))
    }
}
