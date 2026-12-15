/*
 *
 *  * Copyright (c) 2026 FrancoGiudans
 *  *
 *  * This file is part of Capsulyric.
 *  *
 *  * Capsulyric is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * Capsulyric is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 *
 *
 */

package com.example.islandlyrics.core.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserRuleBackupTest {

    @Test
    fun validatedParserRulesJson_acceptsValidRules() {
        val json = """[{"pkg":"com.example.player"}]"""

        assertEquals(json, SettingsBackupManager.validatedParserRulesJson(json))
    }

    @Test
    fun validatedParserRulesJson_rejectsEmptyMalformedAndInvalidArrays() {
        assertNull(SettingsBackupManager.validatedParserRulesJson("[]"))
        assertNull(SettingsBackupManager.validatedParserRulesJson("not-json"))
        assertNull(SettingsBackupManager.validatedParserRulesJson("[{}]"))
        assertNull(SettingsBackupManager.validatedParserRulesJson("[null]"))
    }

    @Test
    fun parserRuleSelection_supportsPartialSelectionAndUnderscorePackages() {
        val underscorePackage = "com.example.music_player"
        val dottedPackage = "com.example.music.player"
        val underscoreId = BackupCategories.parserSubGroupId(underscorePackage)
        val dottedId = BackupCategories.parserSubGroupId(dottedPackage)

        assertNotEquals(underscoreId, dottedId)
        assertEquals(
            setOf(underscorePackage),
            BackupCategories.selectedParserPackages(setOf(underscoreId))
        )
        assertEquals(underscorePackage, BackupCategories.packageNameFromParserSubGroupId(underscoreId))
        assertEquals(dottedPackage, BackupCategories.packageNameFromParserSubGroupId(dottedId))
        assertEquals(emptySet<String>(), BackupCategories.selectedParserPackages(setOf("parser_pkg_")))
    }

    @Test
    fun parserRuleSelection_keepsLegacyIdsReadable() {
        assertEquals(
            "com.example.player",
            BackupCategories.packageNameFromParserSubGroupId("parser_com_example_player")
        )
    }

    @Test
    fun parserTemplateHasItsOwnBackupSelection() {
        val player = BackupCategories.parserSubGroupId("com.example.player")
        val template = BackupCategories.PARSER_TEMPLATE_LEAF_ID
        val rules = """[{"pkg":"com.example.player"},{"pkg":"com.example.other"}]"""
        assertEquals(listOf(AppPreferences.Keys.PARSER_RULES_JSON), BackupCategories.patternsForLeafIds(setOf(player)))
        assertEquals(listOf(AppPreferences.Keys.PARSER_RULE_TEMPLATE_JSON), BackupCategories.patternsForLeafIds(setOf(template)))
        assertEquals("""[{"pkg":"com.example.player"}]""", BackupCategories.filterParserRulesJson(rules, setOf(player, template)))
        assertEquals("[]", BackupCategories.filterParserRulesJson(rules, setOf(template)))
    }

    @Test
    fun oldLastFmAndNewListenBrainzRuleFieldsRoundTripIndependently() {
        val oldRule = """[{"pkg":"com.example.old","useLastFmScrobble":true}]"""
        val newRule = """[{"pkg":"com.example.new","useListenBrainzScrobble":true}]"""
        for ((original, lastFm, listenBrainz) in listOf(Triple(oldRule, true, false), Triple(newRule, false, true))) {
            val archive = SettingsBackupManager.parserRulesJsonToBackupArray(original)
            val restored = org.json.JSONArray(SettingsBackupManager.backupParserArrayToParserRulesJson(archive))
                .getJSONObject(0)
            assertEquals(lastFm, restored.getBoolean("useLastFmScrobble"))
            assertEquals(listenBrainz, restored.getBoolean("useListenBrainzScrobble"))
        }
        val template = SettingsBackupManager.backupTemplateFromInternalJson(
            """{"pkg":"__parser_rule_template__","useListenBrainzScrobble":true}"""
        )
        val restoredTemplate = org.json.JSONObject(SettingsBackupManager.backupTemplateToInternalJson(checkNotNull(template)))
        assertEquals(true, restoredTemplate.getBoolean("useListenBrainzScrobble"))
    }

    @Test
    fun restoringOldPlayerRulesPreservesLocalOptInButAnExplicitFalseRevokesIt() {
        fun restore(raw: String): org.json.JSONObject = org.json.JSONArray(
            SettingsBackupManager.backupParserArrayToParserRulesJson(SettingsBackupManager.parserRulesJsonToBackupArray(raw))
        ).getJSONObject(0)

        val prior = org.json.JSONObject("""{"useLocalListening":true}""")
        val old = restore("""[{"pkg":"com.example.player"}]""")
        assertFalse(old.has("useLocalListening"))
        preserveLocalListeningPermission(old, prior)
        assertTrue(old.getBoolean("useLocalListening"))

        val explicit = restore("""[{"pkg":"com.example.player","useLocalListening":false}]""")
        preserveLocalListeningPermission(explicit, prior)
        assertFalse(explicit.getBoolean("useLocalListening"))

        val template = SettingsBackupManager.backupTemplateFromInternalJson("""{"useLocalListening":true}""")
        val roundTrip = org.json.JSONObject(SettingsBackupManager.backupTemplateToInternalJson(checkNotNull(template)))
        assertTrue(roundTrip.getBoolean("useLocalListening"))
    }
}
