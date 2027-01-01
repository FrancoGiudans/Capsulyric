package com.example.islandlyrics.core.settings

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.core.theme.ThemeHelper
import com.example.islandlyrics.feature.main.AppPage
import com.example.islandlyrics.feature.main.MainNavigationViewModel
import com.example.islandlyrics.integration.lastfm.LastFmCredentials
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.LocalProgressEditor
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.scrobble.LISTENING_MANIFEST_ENTRY
import com.example.islandlyrics.integration.scrobble.ListeningCoverStore
import com.example.islandlyrics.integration.scrobble.ListeningDatabaseEntry
import com.example.islandlyrics.integration.scrobble.ListeningDatabaseKind
import com.example.islandlyrics.integration.scrobble.ListeningFootprintStore
import com.example.islandlyrics.integration.scrobble.ListeningDashboard
import com.example.islandlyrics.integration.scrobble.ListeningHistoryScope
import com.example.islandlyrics.integration.scrobble.ListeningPlay
import com.example.islandlyrics.integration.scrobble.ListeningSyncManager
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.integration.scrobble.LocalExclusionReason
import com.example.islandlyrics.integration.scrobble.LocalHistoryRequest
import com.example.islandlyrics.integration.scrobble.LocalListeningCanonicalizer
import com.example.islandlyrics.integration.scrobble.LocalListeningEvent
import com.example.islandlyrics.integration.scrobble.LocalListeningHistoryRepository
import com.example.islandlyrics.integration.scrobble.LocalMergeKind
import com.example.islandlyrics.integration.scrobble.LocalMergeMemberInput
import com.example.islandlyrics.integration.scrobble.addLocalMergeExclusion
import com.example.islandlyrics.integration.scrobble.appendLocalListen
import com.example.islandlyrics.integration.scrobble.createLocalHistorySchema
import com.example.islandlyrics.integration.scrobble.footprintCalendar
import com.example.islandlyrics.integration.scrobble.listeningCoverKey
import com.example.islandlyrics.integration.scrobble.listeningDatabaseEntry
import com.example.islandlyrics.integration.scrobble.listeningManifest
import com.example.islandlyrics.integration.scrobble.listeningTotalCount
import com.example.islandlyrics.integration.scrobble.openListeningDatabase
import com.example.islandlyrics.integration.scrobble.openLocalHistory
import com.example.islandlyrics.integration.scrobble.readListeningSample
import com.example.islandlyrics.integration.scrobble.readLocalMergeOverview
import com.example.islandlyrics.integration.scrobble.replaceListeningDatabase
import com.example.islandlyrics.integration.scrobble.resolveListeningPlay
import com.example.islandlyrics.integration.scrobble.toHexLower
import com.example.islandlyrics.integration.scrobble.upsertLocalMergeGroup
import com.example.islandlyrics.integration.scrobble.writeListeningSnapshot
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.runtime.media.ProgressSyncController
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsDisplayConfig
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsRecovery
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextMode
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsVisibility
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsWindowPositionStore
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningSyncBackupTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "listening_test_${UUID.randomUUID()}"
    private val files = File(app.cacheDir, prefix).apply { mkdirs() }
    private val preferenceNames = mutableSetOf<String>()
    private val context = object : ContextWrapper(app) {
        override fun getApplicationContext() = this
        override fun getCacheDir() = files
        override fun getFilesDir() = files
        override fun getNoBackupFilesDir() = files
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            super.getSharedPreferences("${prefix}_$name".also { preferenceNames += it }, mode)
    }
    private val prefs = AppPreferences.of(context)
    private val lastFm = LastFmSecureStore(context)
    private val listenBrainz = ListenBrainzSecureStore(context)
    private val accountA = LastFmCredentials("fixture-A-key", "fixture-A-secret", "fixture-A-session", "Account A")
    private val accountB = LastFmCredentials("fixture-B-key", "fixture-B-secret", "fixture-B-session", "Account B")
    private val firstPlayer = "com.example.player_a"
    private val secondPlayer = "com.example.player_b"

    @After fun tearDown() {
        preferenceNames.forEach { app.deleteSharedPreferences(it) }
        ParserRuleHelper.invalidateCache()
        files.deleteRecursively()
    }

    @Test fun encryptedRestoreAppliesOnlyTheSelectedAccount() = runBlocking {
        lastFm.restoreFromBackup(accountA)
        listenBrainz.saveVerified("fixture-token-a", "User A", previousAccount = null)
        prefs.edit { putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, true) }
        val zip = File(files, "accounts.zip")
        val uri = Uri.fromFile(zip)
        val lastFmId = SettingsBackupManager.SENSITIVE_LASTFM_ID
        val listenBrainzId = SettingsBackupManager.SENSITIVE_LISTENBRAINZ_ID
        val ids = setOf(lastFmId, listenBrainzId)
        val export = SettingsBackupManager.exportToZip(
            context, uri, setOf("general_lastfm"), false, ids, password()
        )
        assertTrue(export.error, export.success)
        assertEquals(ids, SettingsBackupManager.previewImportFile(context, uri).sensitiveItemIds)
        ZipFile(zip).use { archive ->
            for (entry in listOf("settings.json", SensitiveBackupVault.ZIP_ENTRY_NAME)) {
                val text = archive.getInputStream(archive.getEntry(entry)).bufferedReader().use { it.readText() }
                assertFalse(text.contains("fixture-token-a"))
                assertFalse(text.contains(accountA.sessionKey.orEmpty()))
            }
        }

        lastFm.restoreFromBackup(accountB)
        listenBrainz.restoreFromBackup("fixture-token-b")
        prefs.edit { putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, false) }
        var result = SettingsBackupManager.importFromZip(
            context, uri, setOf("general_lastfm"), ids, "wrong password".toCharArray()
        )
        assertFalse(result.success)
        assertEquals(accountB, lastFm.getCredentials())
        assertEquals("fixture-token-b", listenBrainz.getAccount()?.token)
        assertFalse(AppPreferences.isListeningSyncEnabled(prefs))

        result = SettingsBackupManager.importFromZip(context, uri, emptySet(), setOf(listenBrainzId), password())
        assertTrue(result.error, result.success)
        assertEquals(1, result.sensitiveItemCount)
        assertEquals(accountB, lastFm.getCredentials())
        assertEquals("fixture-token-a", listenBrainz.getAccount()?.token)
        assertNull(listenBrainz.getAccount()?.userName)
        assertFalse(AppPreferences.isListeningSyncEnabled(prefs))

        result = SettingsBackupManager.importFromZip(context, uri, emptySet(), setOf(lastFmId), password())
        assertTrue(result.error, result.success)
        assertEquals(accountA, lastFm.getCredentials())
        assertEquals("fixture-token-a", listenBrainz.getAccount()?.token)
        assertNull(listenBrainz.getAccount()?.userName)
    }

    @Test fun oldFloatingLyricsBackupsRestoreTheirOwnLineChoicesOnlyWhenSelected() = runBlocking {
        val file = File(files, "lyrics.json")
        val uri = Uri.fromFile(file)
        val selected = setOf(BackupCategories.FLOATING_LYRICS_LEAF_ID)
        val local = FloatingLyricsDisplayConfig(FloatingLyricsTextMode.TRANSLATION, FloatingLyricsTextMode.ORIGINAL)
        local.saveLines(prefs)
        file.writeText("""{"floating_display_mode":"lyric,translation"}""")
        val skipped = SettingsBackupManager.importSelected(context, uri, setOf("appearance_blur"))
        assertTrue(skipped.error, skipped.success)
        assertEquals(local, FloatingLyricsDisplayConfig.from(prefs))

        val flat = SettingsBackupManager.importSelected(context, uri, selected)
        assertTrue(flat.error, flat.success)
        assertEquals(1, flat.importedCount)
        val originalAndTranslation = FloatingLyricsDisplayConfig(secondary = FloatingLyricsTextMode.TRANSLATION)
        assertEquals(originalAndTranslation, FloatingLyricsDisplayConfig.from(prefs))

        local.saveLines(prefs)
        file.writeText("""{"floating_display_mode":""}""")
        assertEquals(1, SettingsBackupManager.importSelected(context, uri, selected).importedCount)
        assertFalse(prefs.contains(FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE))
        assertEquals(FloatingLyricsDisplayConfig(), FloatingLyricsDisplayConfig.from(prefs))

        local.saveLines(prefs)
        file.writeText("""
            {"schema_version":2,"categories":{"notifications":{"preferences":{
                "floating_secondary_text_modes":{"type":"string","value":"translation,next_lyric"},
                "floating_show_neighbor_line":{"type":"boolean","value":true}
            }}}}
        """.trimIndent())
        val grouped = SettingsBackupManager.importSelected(context, uri, selected)
        assertTrue(grouped.error, grouped.success)
        assertEquals(2, grouped.importedCount)
        assertEquals(originalAndTranslation, FloatingLyricsDisplayConfig.from(prefs))

        local.saveLines(prefs)
        file.writeText("""{"floating_word_highlight":false}""")
        val style = SettingsBackupManager.importSelected(context, uri, selected)
        assertTrue(style.error, style.success)
        assertEquals(local.copy(wordHighlight = false), FloatingLyricsDisplayConfig.from(prefs))
    }

    @Test fun legacyFloatingSwitchAndCurrentZipRestoreOnAnAlreadyMigratedDevice() = runBlocking {
        val file = File(files, "legacy.json")
        val selected = setOf(BackupCategories.FLOATING_LYRICS_LEAF_ID)
        val legacy = AppPreferences.Keys.FLOATING_LYRICS_ENABLED
        val current = LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED
        LabFeatureManager.ensureInitialized(prefs)
        suspend fun restore(json: String, expected: Boolean) {
            file.writeText(json)
            val result = SettingsBackupManager.importSelected(context, Uri.fromFile(file), selected)
            assertTrue(result.error, result.success)
            assertEquals(expected, LabFeatureManager.isFloatingLyricsEnabled(prefs))
        }
        restore("""{"$legacy":true}""", true)
        restore("""{"$legacy":false}""", false)
        restore("""{"$current":true,"$legacy":false}""", true)
        restore("""{"$legacy":true,"$current":false}""", false)
        restore("""{"$legacy":true,"$current":1}""", false)

        val config = FloatingLyricsDisplayConfig(FloatingLyricsTextMode.ROMANIZATION, FloatingLyricsTextMode.TRANSLATION)
        config.saveLines(prefs)
        prefs.edit { putInt(AppPreferences.Keys.FLOATING_TEXT_WEIGHT, 600) }
        val zip = Uri.fromFile(File(files, "floating.zip"))
        assertTrue(SettingsBackupManager.exportToZip(context, zip, selected, false).success)
        FloatingLyricsDisplayConfig().saveLines(prefs)
        prefs.edit {
            putBoolean(current, true)
            putInt(AppPreferences.Keys.FLOATING_TEXT_WEIGHT, 400)
        }
        assertTrue(SettingsBackupManager.importFromZip(context, zip, selected).success)
        assertFalse(LabFeatureManager.isFloatingLyricsEnabled(prefs))
        assertEquals(config, FloatingLyricsDisplayConfig.from(prefs))
        assertEquals(600, prefs.getInt(AppPreferences.Keys.FLOATING_TEXT_WEIGHT, 0))
    }

    @Test fun malformedFloatingValuesCannotEraseLineChoicesOrCountAsImported() = runBlocking {
        val file = File(files, "floating.json")
        val selected = setOf(BackupCategories.FLOATING_LYRICS_LEAF_ID)
        val local = FloatingLyricsDisplayConfig(FloatingLyricsTextMode.TRANSLATION, FloatingLyricsTextMode.ORIGINAL)
        local.saveLines(prefs)
        suspend fun restore(json: String, count: Int) {
            file.writeText(json)
            val result = SettingsBackupManager.importSelected(context, Uri.fromFile(file), selected)
            assertTrue(result.error, result.success)
            assertEquals(count, result.importedCount)
        }

        restore("""{"floating_show_neighbor_line":"false"}""", 0)
        assertEquals(local, FloatingLyricsDisplayConfig.from(prefs))
        restore("""{"floating_show_neighbor_line":false,"floating_primary_text_mode":"invalid","floating_text_weight":999}""", 0)
        assertEquals(local, FloatingLyricsDisplayConfig.from(prefs))
        assertFalse(prefs.contains(AppPreferences.Keys.FLOATING_TEXT_WEIGHT))
        restore("""{"floating_primary_text_mode":3,"floating_word_highlight":"false","floating_text_size_sp":"bad"}""", 0)
        assertFalse(prefs.contains(AppPreferences.Keys.FLOATING_TEXT_SIZE_SP))
        assertEquals(local, FloatingLyricsDisplayConfig.from(prefs))

        restore("""{"floating_text_size_sp":18}""", 1)
        restore("""{"floating_text_size_sp":999}""", 0)
        assertEquals(18f, prefs.getFloat(AppPreferences.Keys.FLOATING_TEXT_SIZE_SP, 0f))
        restore("""
            {"schema_version":2,"categories":{"notifications":{"preferences":{
                "floating_text_size_sp":{"type":"float","value":9},
                "floating_primary_text_mode":{"type":"string","value":3},
                "floating_secondary_text_modes":{"type":"string_set","value":["translation"]},
                "floating_show_neighbor_line":{"type":"boolean","value":false},
                "floating_neighbor_alignment":{"type":"boolean","value":false},
                "floating_word_highlight":{"type":"boolean","value":false}
            }}}}
        """.trimIndent(), 1)
        assertEquals(18f, prefs.getFloat(AppPreferences.Keys.FLOATING_TEXT_SIZE_SP, 0f))
        assertEquals(local.copy(wordHighlight = false), FloatingLyricsDisplayConfig.from(prefs))
        assertEquals("lyric", prefs.getString(FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES, null))

        restore("""{"floating_show_neighbor_line":false}""", 1)
        assertEquals(FloatingLyricsTextMode.NONE, FloatingLyricsDisplayConfig.from(prefs).secondary)
        restore("""{"floating_secondary_text_modes":"bad","floating_show_neighbor_line":true}""", 0)
        assertEquals(FloatingLyricsTextMode.NONE, FloatingLyricsDisplayConfig.from(prefs).secondary)

        restore("""{"floating_display_mode":{"type":"string_set","value":["romanization"]}}""", 1)
        assertEquals(FloatingLyricsDisplayConfig(FloatingLyricsTextMode.ROMANIZATION, wordHighlight = false),
            FloatingLyricsDisplayConfig.from(prefs))
    }

    @Test fun invalidWindowPositionFallsBackUntilBothCoordinatesAreSaved() {
        val store = FloatingLyricsWindowPositionStore(context)
        val width = context.resources.displayMetrics.widthPixels / 2
        val fallback = store.load(width)
        assertFalse(fallback.fromPrefs)
        for (key in listOf(AppPreferences.Keys.FLOATING_POS_X, AppPreferences.Keys.FLOATING_POS_Y)) {
            store.save(1, 2)
            prefs.edit { putString(key, "0") }
            assertEquals(fallback, store.load(width))
            store.save(1, 2)
            assertEquals(store.clamp(1, 2, width).copy(fromPrefs = true), store.load(width))
        }
    }

    @Test fun playerPermissionsInSettingsDetailReturnToListeningWithoutPushingAFullPage() {
        val navigation = MainNavigationViewModel()
        val listening = AppPage.LastFm()
        navigation.selectSettingsDetail(listening)
        val permissions = SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES)
        navigation.navigateSettingsDetail(permissions)
        navigation.navigateSettingsDetail(permissions)
        assertEquals(listOf(listening, AppPage.ParserRules), navigation.visiblePages(singlePaneSettings = true))
        assertEquals(listening, navigation.selectedSettingsDetail)
        assertTrue(navigation.visiblePages(singlePaneSettings = false).isEmpty())
        navigation.popSettingsDetail()
        assertEquals(listening, navigation.activeSettingsDetail)
    }

    @Test fun invalidStartupPreferencesAreSkippedAndOldBadTypesAreSafeToRead() = runBlocking {
        val file = File(files, "startup.json")
        val selection = setOf("appearance_theme", "appearance_ui_style", BackupCategories.LAB_LEAF_ID)
        val material = AppPreferences.Keys.MATERIAL_THEME_PURE_BLACK
        val legacy = AppPreferences.Keys.THEME_PURE_BLACK
        val navigation = AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE
        prefs.edit {
            putBoolean(material, false)
            putBoolean(legacy, true)
            putString(navigation, "liquid")
            putBoolean(AppPreferences.Keys.THEME_FOLLOW_SYSTEM, true)
            putBoolean(AppPreferences.Keys.UI_USE_MIUIX, true)
            putString(FloatingLyricsVisibility.RECOVERY, FloatingLyricsRecovery.ON_RESUME.value)
        }
        LabFeatureManager.ensureInitialized(prefs)
        file.writeText("""
            {"$material":"true","$legacy":{"type":"int","value":1},
             "$navigation":{"type":"string","value":123},
             "theme_follow_system":"false","ui_use_miuix":0,"card_blur_enabled":"true",
             "lab_super_island_advanced_style_migrated":1,"lab_experiment_updates_migrated":"true"}
        """.trimIndent())
        val result = SettingsBackupManager.importSelected(context, Uri.fromFile(file), selection)
        assertTrue(result.error, result.success)
        assertEquals(0, result.importedCount)
        assertFalse(ThemeHelper.getMaterialPureBlack(context))
        assertTrue(prefs.getBoolean(legacy, false))
        assertTrue(ThemeHelper.getFollowSystem(context))
        assertEquals(MiuixNavigationBarStyle.LIQUID, AppPreferences.miuixNavigationBarStyle(prefs))

        // Malformed modern recovery keeps local recovery; clean legacy floating_resume_next_track clears stale recovery.
        file.writeText("""{"floating_hidden_recovery":"bad","floating_resume_next_track":true}""")
        val badRecovery = SettingsBackupManager.importSelected(
            context, Uri.fromFile(file), setOf(BackupCategories.FLOATING_LYRICS_LEAF_ID)
        )
        assertTrue(badRecovery.error, badRecovery.success)
        assertEquals(FloatingLyricsRecovery.ON_RESUME, FloatingLyricsVisibility.readRecovery(prefs))

        file.writeText("""{"floating_resume_next_track":true}""")
        val legacyRecovery = SettingsBackupManager.importSelected(
            context, Uri.fromFile(file), setOf(BackupCategories.FLOATING_LYRICS_LEAF_ID)
        )
        assertTrue(legacyRecovery.error, legacyRecovery.success)
        assertEquals(1, legacyRecovery.importedCount)
        assertEquals(FloatingLyricsRecovery.NEXT_TRACK, FloatingLyricsVisibility.readRecovery(prefs))

        prefs.edit {
            putInt(material, 1)
            putInt(navigation, 1)
            putString(AppPreferences.Keys.THEME_FOLLOW_SYSTEM, "bad")
            putString(AppPreferences.Keys.THEME_DARK_MODE, "bad")
            putString(AppPreferences.Keys.UI_USE_MIUIX, "bad")
            LabFeatureManager.migrationKeys.forEach { putString(it, "true") }
        }
        assertTrue(ThemeHelper.getMaterialPureBlack(context))
        assertTrue(ThemeHelper.getFollowSystem(context))
        assertFalse(ThemeHelper.getDarkMode(context))
        prefs.edit { putString(legacy, "false") }
        assertFalse(ThemeHelper.getMaterialPureBlack(context))
        assertEquals(MiuixNavigationBarStyle.NORMAL, AppPreferences.miuixNavigationBarStyle(prefs))
        LabFeatureManager.ensureInitialized(prefs)
        for (key in LabFeatureManager.migrationKeys) assertTrue(prefs.getBoolean(key, false))
    }

    @Test fun materialStyleImportSkipsInvalidValuesAndRestoresValidStyles() = runBlocking {
        val file = File(files, "material.json")
        suspend fun restore(value: String, expectedCount: Int) {
            file.writeText("""{"miuix_material_style":$value}""")
            val result = SettingsBackupManager.importSelected(context, Uri.fromFile(file), setOf("appearance_blur"))
            assertTrue(result.error, result.success)
            assertEquals(expectedCount, result.importedCount)
        }

        restore("""{"type":"string","value":"soft_glass"}""", 1)
        assertEquals(MiuixMaterialStyle.SOFT_GLASS, AppPreferences.miuixMaterialStyle(prefs))
        restore("""{"type":"boolean","value":true}""", 0)
        restore("true", 0)
        restore("""{"type":"string","value":"unknown"}""", 0)
        assertEquals(MiuixMaterialStyle.SOFT_GLASS, AppPreferences.miuixMaterialStyle(prefs))
        restore("\"frosted_glass\"", 1)
        assertEquals(MiuixMaterialStyle.FROSTED_GLASS, AppPreferences.miuixMaterialStyle(prefs))
    }

    @Test fun materialStyleFallsBackWhenStoredTypeIsWrong() {
        prefs.edit { putBoolean(AppPreferences.Keys.MIUIX_MATERIAL_STYLE, true) }
        assertEquals(MiuixMaterialStyle.FROSTED_GLASS, AppPreferences.miuixMaterialStyle(prefs))
    }

    @Test fun localProgressRoundTripsOnlyInTheSyncGroupWithoutRestoringRecordingPermission() = runBlocking {
        val key = AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT
        val device = AppPreferences.localListening(context)
        val state = ListeningSyncSettingsState(context)
        assertEquals(50, state.localProgressPercent)
        state.setLocalRecording(true)
        val editor = LocalProgressEditor(state)
        editor.preview(19f)
        editor.preview(20f)
        assertFalse(prefs.contains(key))
        editor.finish()
        assertEquals(20, state.localProgressPercent)
        state.setLocalRecording(false)
        state.updateLocalProgressPercent(80)
        assertEquals(20, prefs.getInt(key, -1))
        assertFalse(device.contains(key))
        val zip = File(files, "progress.zip")
        val uri = Uri.fromFile(zip)
        val selection = setOf("general_lastfm")
        assertTrue(SettingsBackupManager.exportToZip(context, uri, selection, false).success)
        ZipFile(zip).use { archive ->
            val json = archive.getInputStream(archive.getEntry("settings.json")).bufferedReader().use { it.readText() }
            val values = JSONObject(json).getJSONObject("categories").getJSONObject("general").getJSONObject("preferences")
            assertEquals(20, values.getJSONObject(key).getInt("value"))
            assertFalse(values.has(AppPreferences.Keys.LOCAL_LISTENING_ENABLED))
            assertNull(archive.getEntry(LISTENING_MANIFEST_ENTRY))
            assertEquals(1, archive.size())
        }
        assertEquals(4, SettingsBackupManager.previewImportFile(context, uri).categoryCounts["general"])
        prefs.edit { putInt(key, 99) }
        assertTrue(SettingsBackupManager.importFromZip(context, uri, setOf("general_language")).success)
        assertEquals(99, AppPreferences.localListeningProgressPercent(prefs))
        assertTrue(SettingsBackupManager.importFromZip(context, uri, selection).success)
        state.refreshPreferences()
        assertEquals(20, state.localProgressPercent)
        assertFalse(state.localSelected)
        assertFalse(device.contains(key))
    }

    @Test fun malformedOrMissingProgressDoesNotReplaceTheCurrentValue() = runBlocking {
        val key = AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT
        prefs.edit { putString(key, "99") }
        assertEquals(50, AppPreferences.localListeningProgressPercent(prefs))
        prefs.edit { putInt(key, 100) }
        assertEquals(50, AppPreferences.localListeningProgressPercent(prefs))
        prefs.edit { putInt(key, 77) }
        val file = File(files, "legacy-progress.json")
        suspend fun restore(json: String) {
            file.writeText(json)
            val result = SettingsBackupManager.importSelected(context, Uri.fromFile(file), setOf("general_lastfm"))
            assertTrue(result.error, result.success)
        }
        restore("""{"lastfm_enabled":false}""")
        assertEquals(77, prefs.getInt(key, -1))
        for (raw in listOf("0", "100", "20.5", "true", JSONObject.quote("42"), """{"type":"int","value":"50"}""",
            """{"type":"string","value":20}""")) {
            restore("""{"$key":$raw}""")
            assertEquals(77, prefs.getInt(key, -1))
        }
        restore("""{"$key":1,"local_listening_enabled":true}""")
        assertEquals(1, prefs.getInt(key, -1))
        assertFalse(prefs.contains(AppPreferences.Keys.LOCAL_LISTENING_ENABLED))
    }

    @Test fun legacyLastFmOnlyBackupCanStillRestoreCredentialsAndSwitch() = runBlocking {
        lastFm.restoreFromBackup(accountA)
        val uri = Uri.fromFile(File(files, "legacy.json"))
        File(requireNotNull(uri.path)).writeText("""{"lastfm_enabled":true}""")
        val result = SettingsBackupManager.importSelected(context, uri, setOf("general_lastfm"))
        assertTrue(result.error, result.success)
        assertTrue(AppPreferences.isListeningSyncEnabled(prefs))
        assertTrue(AppPreferences.isLastFmEnabled(prefs))
        assertFalse(AppPreferences.isListenBrainzEnabled(prefs))
        assertEquals(accountA, lastFm.getCredentials())
        AppPreferences.setListeningSyncTarget(prefs, AppPreferences.Keys.LISTENBRAINZ_ENABLED, true)
        prefs.edit { putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, false) }
        assertTrue(AppPreferences.isLastFmEnabled(prefs))
        assertTrue(AppPreferences.isListenBrainzEnabled(prefs))
        assertFalse(AppPreferences.isListeningSyncEnabled(prefs))
    }

    @Test fun conflictAndReplaceApplyOnlySelectedPlayersAndTemplates() = runBlocking {
        val file = File(files, "rules.json")
        val uri = Uri.fromFile(file)
        val localRules = listOf(ParserRule(firstPlayer, "Local A"), ParserRule(secondPlayer, "Local B"))
        ParserRuleHelper.saveRules(context, localRules)
        val originalTemplate = """{"pkg":"__parser_rule_template__","separator":"local"}"""
        prefs.edit { putString(AppPreferences.Keys.PARSER_RULE_TEMPLATE_JSON, originalTemplate) }
        file.writeText(archivedRules("Backup A"))
        val preview = SettingsBackupManager.previewImportFile(context, uri)
        assertTrue(preview.hasParserTemplate)
        val onlyA = setOf(BackupCategories.parserSubGroupId(firstPlayer))
        val result = SettingsBackupManager.importSelected(context, uri, onlyA)
        assertTrue(result.error, result.success)
        assertEquals(listOf(firstPlayer), result.parserConflicts.map { it.packageName })
        file.writeText(archivedRules("Changed after preview"))
        SettingsBackupManager.resolveParserConflicts(context, requireNotNull(result.pendingParserRules), emptySet())
        assertEquals("Backup A", ParserRuleHelper.getRuleForPackage(context, firstPlayer)?.customName)
        assertEquals("Local B", ParserRuleHelper.getRuleForPackage(context, secondPlayer)?.customName)
        assertEquals(originalTemplate, prefs.getString(AppPreferences.Keys.PARSER_RULE_TEMPLATE_JSON, null))

        val replaced = SettingsBackupManager.importSelected(
            context, uri, onlyA, parserImportMode = SettingsBackupManager.ParserImportMode.Replace
        )
        assertTrue(replaced.error, replaced.success)
        assertEquals("Changed after preview", ParserRuleHelper.getRuleForPackage(context, firstPlayer)?.customName)
        assertEquals("Local B", ParserRuleHelper.getRuleForPackage(context, secondPlayer)?.customName)

        val template = SettingsBackupManager.importSelected(
            context, uri, setOf(BackupCategories.PARSER_TEMPLATE_LEAF_ID)
        )
        assertTrue(template.error, template.success)
        assertEquals("backup", ParserRuleHelper.loadDefaultTemplate(context)?.separatorPattern)
        assertEquals("Local B", ParserRuleHelper.getRuleForPackage(context, secondPlayer)?.customName)
    }

    @Test fun firstRunInitializesBuiltInRulesOnlyForACompleteSelection() = runBlocking {
        val uri = Uri.fromFile(File(files, "initial.json").apply { writeText(archivedRules("Backup A")) })
        val initial = ParserRuleHelper.loadRules(context).map { it.packageName }.toSet()
        prefs.edit { remove(AppPreferences.Keys.PARSER_RULES_JSON) }
        val onlyA = setOf(BackupCategories.parserSubGroupId(firstPlayer))
        val init = SettingsBackupManager.ParserImportMode.Initialize
        assertTrue(SettingsBackupManager.importSelected(context, uri, onlyA, parserImportMode = init).success)
        assertEquals(initial + firstPlayer, ParserRuleHelper.loadRules(context).map { it.packageName }.toSet())

        prefs.edit { remove(AppPreferences.Keys.PARSER_RULES_JSON) }
        ParserRuleHelper.loadRules(context)
        val both = onlyA + BackupCategories.parserSubGroupId(secondPlayer)
        assertTrue(SettingsBackupManager.importSelected(context, uri, both, parserImportMode = init).success)
        assertEquals(setOf(firstPlayer, secondPlayer), ParserRuleHelper.loadRules(context).map { it.packageName }.toSet())
    }

    @Test fun systemMediaSessionSampleRequiresTheRightTokenAndTrack() {
        val a = MediaSession(app, "Listening test A")
        val b = MediaSession(app, "Listening test B")
        try {
            fun playing(session: MediaSession) {
                session.setMetadata(
                    MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, "track-a")
                        .putString(MediaMetadata.METADATA_KEY_TITLE, "Track A")
                        .putString(MediaMetadata.METADATA_KEY_ARTIST, "Artist")
                        .putLong(MediaMetadata.METADATA_KEY_DURATION, 180_000)
                        .build()
                )
                session.setPlaybackState(
                    PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 10_000, 1f, SystemClock.elapsedRealtime())
                        .build()
                )
                session.isActive = true
            }
            playing(a)
            playing(b)
            val track = LyricRepository.MediaInfo(
                "Track A", "Artist", app.packageName, 180_000,
                mediaId = "track-a", mediaSessionToken = a.sessionToken,
            )
            val stateA = requireNotNull(a.controller.playbackState)
            val stateB = requireNotNull(b.controller.playbackState)
            assertNotNull(readListeningSample(track, a.controller, stateA))
            assertNull(readListeningSample(track, b.controller, stateB))
            assertNull(readListeningSample(track.copy(mediaId = "stale"), a.controller, stateA))
            assertNull(readListeningSample(track.copy(mediaSessionToken = null), a.controller, stateA))
        } finally {
            a.release()
            b.release()
        }
    }

    @Test fun sameSessionMetadataChangeCannotReuseAnEndPositionBeforeThePlayerResetsIt() {
        val session = MediaSession(app, "Listening metadata transition")
        try {
            fun select(title: String): LyricRepository.MediaInfo {
                session.setMetadata(MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, title)
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "Artist")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, 100_000)
                    .build())
                return LyricRepository.MediaInfo(title, "Artist", app.packageName, 100_000,
                    mediaId = title, mediaSessionToken = session.sessionToken)
            }
            fun read(info: LyricRepository.MediaInfo) = checkNotNull(
                readListeningSample(info, session.controller, checkNotNull(session.controller.playbackState))
            )

            val a = select("A")
            val updatedAt = SystemClock.elapsedRealtime()
            session.setPlaybackState(PlaybackState.Builder()
                .setState(PlaybackState.STATE_PLAYING, 100_000, 1f, updatedAt).build())
            val first = read(a)
            val previous = ListeningPlay(first).apply { advance(first, local = true) }

            // Both controller reads still see PLAYING at the end of A, even though metadata is B.
            val b = select("B")
            val stale = read(b)
            assertEquals("B", stale.title)
            assertEquals(100_000L, stale.positionMs)
            assertTrue(stale.positionUpdatedAtMs in updatedAt..stale.sampledAtMs)
            assertNull(resolveListeningPlay(previous, stale, 200_000, 0))
            assertEquals(first, previous.sample)
        } finally {
            session.release()
        }
    }

    @Test fun thresholdHandlerReadsThePlayingSessionAgainBeforeRecordingLocally() = runBlocking {
        prefs.edit {
            putBoolean(AppPreferences.Keys.FULLY_OFFLINE_MODE, true)
            putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, false)
            putInt(AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT, 99)
        }
        ParserRuleHelper.saveRules(context, listOf(ParserRule(app.packageName, useLocalListening = true)))
        val device = LocalListeningHistoryRepository.of(context)
        device.setEnabled(true)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val manager = ListeningSyncManager.of(context)
        val session = MediaSession(app, "Local threshold")
        // No regular controller polls or real players are available to this fixture.
        val progress = ProgressSyncController(LyricRepository.getInstance(), { it }, { null }, { null })
        try {
            val info = LyricRepository.MediaInfo("Short", "Artist", app.packageName, 30_000,
                mediaId = "short", mediaSessionToken = session.sessionToken)
            session.setMetadata(MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, info.mediaId)
                .putString(MediaMetadata.METADATA_KEY_TITLE, info.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, info.artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, info.duration)
                .build())
            progress.start()
            session.setPlaybackState(PlaybackState.Builder()
                .setState(PlaybackState.STATE_PLAYING, 29_100, 1f, SystemClock.elapsedRealtime()).build())
            val scheduled = CompletableDeferred<Unit>()
            manager.observe(info, session.controller, pollWindowMs = progress.controllerPollWindowMs) { poll ->
                scheduled.complete(Unit)
                progress.scheduleListeningSample(poll.atMs) {
                    manager.observe(info, session.controller, extra = poll)
                }
            }
            withTimeout(5_000) {
                scheduled.await()
                device.revision.first { it > 0 }
            }
            val history = ListeningFootprintStore.of(context)
            assertEquals(1L, history.readDevice { db, _ -> db?.listeningTotalCount() })
        } finally {
            progress.destroy()
            manager.interrupt()
            session.release()
        }
    }

    @Test fun listenBrainzValidatesBeforeConnectingAndKeepsTheTwoSubmitFormatsDistinct() = runBlocking {
        val submitted = mutableListOf<JSONObject>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val result = if (request.url.encodedPath.endsWith("/validate-token")) {
                if (request.header("Authorization") == "Token fixture-valid") {
                    """{"valid":true,"user_name":"Fixture account"}"""
                } else """{"valid":false}"""
            } else {
                val buffer = Buffer()
                requireNotNull(request.body).writeTo(buffer)
                submitted += JSONObject(buffer.readUtf8())
                """{"status":"ok"}"""
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(result.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = ListenBrainzApiClient(http) { true }
        val state = ListeningSyncSettingsState(context, api).also { it.loadAccount() }
        state.token = "fixture-invalid"
        assertFalse(state.connect())
        assertNull(listenBrainz.getAccount())
        state.token = "fixture-valid"
        assertTrue(state.connect())
        assertEquals("Fixture account", listenBrainz.getAccount()?.userName)
        assertFalse(AppPreferences.isListeningSyncEnabled(prefs))

        assertTrue(api.submit("fixture-valid", "Track", "Artist", null, 60_000L, null) { true }.isSuccess)
        assertTrue(api.submit("fixture-valid", "Track", "Artist", null, 60_000L, 5L) { true }.isSuccess)
        assertTrue(api.submit("fixture-valid", "Track", "Artist", null, 60_000L, 5L) { false }.isFailure)
        assertEquals(listOf("playing_now", "single"), submitted.map { it.getString("listen_type") })
        assertFalse(submitted[0].getJSONArray("payload").getJSONObject(0).has("listened_at"))
        assertEquals(5L, submitted[1].getJSONArray("payload").getJSONObject(0).getLong("listened_at"))
    }

    @Test fun lyricCacheRestoreStillUsesItsOwnSelection() = runBlocking {
        val cache = OnlineLyricCacheStore(context)
        val track = LyricRepository.MediaInfo("Cache fixture", "Fixture artist", firstPlayer, 120_000)
        cache.saveLyricResult(
            track, track.title, track.artist,
            OnlineLyricFetcher.LyricResult(
                api = "LrcLib", lyrics = "[00:01.00]Fixture line",
                parsedLines = listOf(OnlineLyricFetcher.LyricLine(1_000L, 2_000L, "Fixture line")),
                hasSyllable = false, provider = OnlineLyricProvider.Lrclib,
            )
        )
        val uri = Uri.fromFile(File(files, "cache.zip"))
        assertEquals(1, SettingsBackupManager.exportToZip(context, uri, setOf("lyric_cache"), true).lyricCacheCount)
        cache.clearLyricCache()
        assertEquals(0, SettingsBackupManager.importFromZip(context, uri, emptySet()).lyricCacheCount)
        assertEquals(1, SettingsBackupManager.importFromZip(context, uri, setOf("lyric_cache")).lyricCacheCount)
        assertEquals(track.title, OnlineLyricCacheStore(context).getLyricCacheSummaries().single().title)
    }

    @Test fun listeningBackupIsOptInAndMergeAndReplaceRestoreOnlyTheSelectedDatabases() = runBlocking {
        val history = ListeningFootprintStore.of(context)
        val covers = ListeningCoverStore.of(context)
        val track = ListeningTrack("Fixture song", "Fixture artist", "Fixture album")
        appendListen(history, track, 1)
        val key = checkNotNull(listeningCoverKey(track))
        covers.save(key, Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888), covers.generation) { true }
        val normalZip = File(files, "normal.zip")
        assertTrue(SettingsBackupManager.exportToUri(context, Uri.fromFile(normalZip)).success)
        ZipFile(normalZip).use { zip -> assertNull(zip.getEntry(LISTENING_MANIFEST_ENTRY)) }

        val items = BackupCategories.LISTENING_LEAVES
        val backup = File(files, "listening.zip")
        val uri = Uri.fromFile(backup)
        val exported = SettingsBackupManager.exportToZip(context, uri, items, false)
        assertTrue(exported.error, exported.success)
        assertEquals(1L, exported.listeningHistoryCount)
        assertEquals(1L, exported.listeningCoverCount)
        ZipFile(backup).use { zip ->
            assertEquals(setOf("settings.json", LISTENING_MANIFEST_ENTRY,
                ListeningDatabaseKind.HISTORY.entry, ListeningDatabaseKind.COVERS.entry),
                zip.entries().asSequence().map(ZipEntry::getName).toSet())
        }
        val preview = SettingsBackupManager.previewImportFile(context, uri)
        assertTrue(preview.error, preview.success)
        assertEquals(1L, preview.listeningHistory?.count)
        assertEquals(1L, preview.listeningCovers?.count)
        val merged = SettingsBackupManager.importFromZip(context, uri, items)
        assertTrue(merged.error ?: merged.listeningErrors.toString(), merged.success)
        assertEquals(0L, merged.listeningHistoryCount)
        assertEquals(0L, merged.listeningCoverCount)

        appendListen(history, track.copy(title = "Extra"), 2)
        covers.clear()
        val replaced = SettingsBackupManager.importFromZip(context, uri, setOf(BackupCategories.LISTENING_HISTORY_LEAF_ID),
            listeningImportMode = SettingsBackupManager.ListeningImportMode.Replace)
        assertTrue(replaced.error ?: replaced.listeningErrors.toString(), replaced.success)
        assertEquals(1L, history.readDevice { db, _ -> db?.listeningTotalCount() })
        assertEquals(0L, covers.statistics().count)
        val restoredCovers = SettingsBackupManager.importFromZip(context, uri, setOf(BackupCategories.LISTENING_COVERS_LEAF_ID))
        assertTrue(restoredCovers.error ?: restoredCovers.listeningErrors.toString(), restoredCovers.success)
        assertNotNull(covers.load(key))
        assertFalse(LocalListeningHistoryRepository.of(context).enabled)
    }

    @Test fun changingAnotherPlayerRejectsOnlyTheStaleRequestAndClearingNeverReleasesIt() {
        val device = LocalListeningHistoryRepository.of(context)
        val authorized = ParserRule(firstPlayer, useLocalListening = true)
        device.setEnabled(true)
        ParserRuleHelper.saveRules(context, listOf(authorized))
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        val generation = device.captureGeneration
        val policy = device.policyVersion
        val grant = checkNotNull(device.authorizedSince(authorized))
        val event = LocalListeningEvent(System.currentTimeMillis() / 1_000, ByteArray(16),
            ListeningTrack("Fixture", "Artist"), firstPlayer, 120_000L, 60_000L)
        ParserRuleHelper.saveRules(context, listOf(authorized, ParserRule(secondPlayer)))
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        assertEquals(grant, device.authorizedSince(authorized))

        var rejected = 0
        assertNull(device.capture(event, generation, policy) { rejected++ })
        assertEquals(1, rejected)
        val saved = checkNotNull(device.capture(event, generation, device.policyVersion) { rejected++ })
        assertTrue(saved.changed)
        assertFalse(device.updateEvidence(saved.key, firstPlayer, 61_000, generation, policy) { rejected++ })
        assertEquals(2, rejected)
        assertTrue(device.updateEvidence(saved.key, firstPlayer, 61_000, generation, device.policyVersion) { rejected++ })
        val history = ListeningFootprintStore.of(context)
        assertEquals(1L, history.readDevice { db, _ -> db?.listeningTotalCount() })
        history.clearDevice()
        assertNull(device.capture(event, generation, policy) { rejected++ })
        assertEquals(2, rejected)
    }

    @Test fun cloudPolicyReadsTheSavedRulesInsideTheSynchronousPreferenceCallback() {
        val rule = ParserRule(firstPlayer, useLastFmScrobble = true, useListenBrainzScrobble = true)
        val cloud = ListeningSyncManager.of(context)
        val snapshots = mutableListOf<ParserRule?>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AppPreferences.Keys.PARSER_RULES_JSON) snapshots.add(cloud.currentCloudRules()[firstPlayer])
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            prefs.edit {
                putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, true)
                putBoolean(AppPreferences.Keys.LASTFM_ENABLED, true)
                putBoolean(AppPreferences.Keys.LISTENBRAINZ_ENABLED, true)
            }
            ParserRuleHelper.saveRules(context, listOf(rule))
            prefs.registerOnSharedPreferenceChangeListener(listener)
            try {
                for (next in listOf(rule.copy(useLastFmScrobble = false), rule.copy(enabled = false), rule)) {
                    ParserRuleHelper.getRuleForPackage(context, firstPlayer)
                    ParserRuleHelper.saveRules(context, listOf(next))
                }
                prefs.edit { remove(AppPreferences.Keys.PARSER_RULES_JSON) }
                assertFalse(prefs.contains(AppPreferences.Keys.PARSER_RULES_JSON))
            } finally {
                prefs.unregisterOnSharedPreferenceChangeListener(listener)
            }
        }
        assertEquals(listOf(false, null, true, null), snapshots.map { it?.useLastFmScrobble })
        assertEquals(listOf(true, null, true, null), snapshots.map { it?.useListenBrainzScrobble })
    }

    @Test fun revocationBetweenPollsEndsTheGrantEvenWhenTheRuleCacheIsWarm() {
        val device = LocalListeningHistoryRepository.of(context)
        val rule = ParserRule(firstPlayer, useLocalListening = true)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            device.setEnabled(true)
            ParserRuleHelper.saveRules(context, listOf(rule))
            fun grant() = checkNotNull(device.authorizedSince(ParserRuleHelper.getRuleForPackage(context, firstPlayer)))
            val original = grant()
            ParserRuleHelper.saveRules(context, listOf(rule.copy(useLocalListening = false)))
            ParserRuleHelper.saveRules(context, listOf(rule))
            val renewed = grant()
            assertTrue(renewed > original)
            device.setEnabled(false)
            device.setEnabled(true)
            val reenabled = grant()
            assertTrue(reenabled > renewed)
            prefs.edit { putBoolean("service_enabled", false) }
            prefs.edit { putBoolean("service_enabled", true) }
            assertTrue(grant() > reenabled)
        }
    }

    @Test fun offlineDeviceAuthorizationAndHistoryWorkWithTheCloudSwitchOff() = runBlocking {
        prefs.edit {
            putBoolean(AppPreferences.Keys.FULLY_OFFLINE_MODE, true)
            putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, false)
        }
        val authorized = ParserRule(firstPlayer, useLocalListening = true)
        val other = ParserRule(secondPlayer)
        ParserRuleHelper.saveRules(context, listOf(authorized, other))
        val device = LocalListeningHistoryRepository.of(context)
        val manager = ListeningSyncManager.of(context)
        assertFalse(manager.shouldSample())
        assertFalse(device.canRecord(authorized))
        // As in the settings UI, finish the preference callback before sampling the policy.
        InstrumentationRegistry.getInstrumentation().runOnMainSync { device.setEnabled(true) }
        assertTrue(manager.shouldSample())
        assertTrue(device.canRecord(authorized))
        assertFalse(device.canRecord(other))

        val track = ListeningTrack("Offline fixture", "Artist")
        val now = System.currentTimeMillis() / 1000
        val event = LocalListeningEvent(now, ByteArray(16), track, firstPlayer, 120_000L, 60_000L)
        assertTrue(device.append(event, device.captureGeneration, device.policyVersion))
        val calendar = footprintCalendar(now)
        val dashboard = device.dashboard(ListeningDashboard(), calendar, now, true, null, LocalHistoryRequest(), track)
        assertEquals(ListeningHistoryScope.Device, dashboard.historyScope)
        assertEquals(1L, dashboard.localPlayingCount)
        val storedTrack = dashboard.localPage?.groups?.single()?.records?.single()?.track
        assertEquals(track.title, storedTrack?.title)
        assertEquals(track.artist, storedTrack?.artist)
        assertEquals(track.album, storedTrack?.album)
        assertEquals(1L, device.footprint(calendar).history?.stats?.total)
    }

    @Test fun corruptDigestAndExternalSchemaAreRejectedBeforeAnyRestore() = runBlocking {
        val history = ListeningFootprintStore.of(context)
        appendListen(history, ListeningTrack("Current", "Artist"), 1)
        val snapshot = File(files, "selected.db")
        history.snapshotDevice(snapshot)
        val kind = ListeningDatabaseKind.HISTORY
        var manifest = listeningDatabaseEntry(kind, snapshot, 1)
        val uri = Uri.fromFile(File(files, "invalid.zip"))
        val selected = setOf(BackupCategories.LISTENING_HISTORY_LEAF_ID)

        fun checkError(expected: SettingsBackupManager.ListeningImportError, outcome: SettingsBackupManager.ImportResult) {
            assertFalse(outcome.success)
            assertEquals(setOf(expected), outcome.listeningErrors)
            assertEquals(1L, history.readDevice { db, _ -> db?.listeningTotalCount() })
        }

        writeListeningZip(checkNotNull(uri.path), snapshot, manifest.copy(sha256 = "0".repeat(64)))
        checkError(SettingsBackupManager.ListeningImportError.INVALID_DATABASE,
            SettingsBackupManager.importFromZip(context, uri, selected))

        openLocalHistory(snapshot).use { db ->
            db.execSQL("CREATE VIEW unexpected_listening_view AS SELECT at FROM history_plays")
        }
        manifest = listeningDatabaseEntry(kind, snapshot, 1)
        writeListeningZip(checkNotNull(uri.path), snapshot, manifest)
        checkError(SettingsBackupManager.ListeningImportError.INVALID_DATABASE,
            SettingsBackupManager.importFromZip(context, uri, selected))

        writeListeningZip(checkNotNull(uri.path), snapshot, manifest.copy(schema = kind.version + 1))
        assertEquals(true, SettingsBackupManager.previewImportFile(context, uri).listeningHistory?.requiresUpgrade)
        checkError(SettingsBackupManager.ListeningImportError.REQUIRES_UPGRADE,
            SettingsBackupManager.importFromZip(context, uri, selected))

        val invalidFile = File(files, "broken.db").apply { writeText("Invalid SQLite header") }
        writeListeningZip(checkNotNull(uri.path), invalidFile, listeningDatabaseEntry(kind, invalidFile, 1))
        checkError(SettingsBackupManager.ListeningImportError.INVALID_DATABASE,
            SettingsBackupManager.importFromZip(context, uri, selected))
    }

    @Test fun oldLocalStructureMigratesBeforeReplaceAndAResumedImportDeduplicates() = runBlocking {
        // Use the application's open flags so Android doesn't add an unrelated android_metadata table.
        fun legacyHistory(file: File, schema: Int) = openListeningDatabase(file, ListeningDatabaseKind.HISTORY) {
            it.createLocalHistorySchema(schema)
        }.also { it.version = schema }

        val history = ListeningFootprintStore.of(context)
        val snapshot = File(files, "old.db")
        legacyHistory(snapshot, 3).use { db ->
            db.appendLocalListen(LocalListeningEvent(101L, ByteArray(16) { 1 }, ListeningTrack("From backup", "Artist"), null, null, null))
            for (index in listOf("history_track_credit", "history_track_release", "history_artist_credit")) {
                db.execSQL("DROP INDEX $index")
            }
            for (column in listOf("player_package", "duration_ms", "listened_ms")) {
                db.execSQL("ALTER TABLE history_plays DROP COLUMN $column")
            }
            db.version = 2
        }
        val uri = Uri.fromFile(File(files, "old.zip"))
        writeListeningZip(checkNotNull(uri.path), snapshot,
            listeningDatabaseEntry(ListeningDatabaseKind.HISTORY, snapshot, 1).copy(schema = 2))
        history.clearDevice()
        appendListen(history, ListeningTrack("Replaced", "Artist"), 2)
        val selected = setOf(BackupCategories.LISTENING_HISTORY_LEAF_ID)
        val stages = mutableListOf<SettingsBackupManager.ImportStage>()
        val replaced = SettingsBackupManager.importFromZip(context, uri, selected, onProgress = { stages.add(it.stage) },
            listeningImportMode = SettingsBackupManager.ListeningImportMode.Replace)
        assertTrue(replaced.error ?: replaced.listeningErrors.toString(), replaced.success)
        assertTrue(SettingsBackupManager.ImportStage.MIGRATING_LISTENING_DATABASES in stages)
        val merged = SettingsBackupManager.importFromZip(context, uri, selected)
        assertTrue(merged.error ?: merged.listeningErrors.toString(), merged.success)
        assertEquals(0L, merged.listeningHistoryCount)
        history.readDevice { db, _ ->
            checkNotNull(db).rawQuery("SELECT title FROM history_tracks", null).use { row ->
                assertTrue(row.moveToFirst())
                assertEquals("From backup", row.getString(0))
                assertFalse(row.moveToNext())
            }
        }

        // Also verify schema v3 -> v4 backup migration and raw_artist backfill.
        val v3Db = File(files, "v3.db")
        legacyHistory(v3Db, 3).use { db ->
            db.appendLocalListen(LocalListeningEvent(105L, ByteArray(16) { 5 }, ListeningTrack("V3 Song", "V3 Artist", "V3 Album"), firstPlayer, 90_000L, 45_000L))
        }
        val v3Uri = Uri.fromFile(File(files, "v3.zip"))
        writeListeningZip(checkNotNull(v3Uri.path), v3Db,
            listeningDatabaseEntry(ListeningDatabaseKind.HISTORY, v3Db, 1).copy(schema = 3))
        val v3Merged = SettingsBackupManager.importFromZip(context, v3Uri, selected)
        assertTrue(v3Merged.error ?: v3Merged.listeningErrors.toString(), v3Merged.success)
        assertEquals(1L, v3Merged.listeningHistoryCount)

        val v4Db = File(files, "v4.db")
        legacyHistory(v4Db, 4).use { db ->
            db.appendLocalListen(LocalListeningEvent(107L, ByteArray(16) { 7 },
                ListeningTrack("V4 Song", "V4 Artist"), null, null, null))
        }
        val v4Uri = Uri.fromFile(File(files, "v4.zip"))
        writeListeningZip(checkNotNull(v4Uri.path), v4Db,
            listeningDatabaseEntry(ListeningDatabaseKind.HISTORY, v4Db, 1).copy(schema = 4))
        val v4Merged = SettingsBackupManager.importFromZip(context, v4Uri, selected)
        assertTrue(v4Merged.error ?: v4Merged.listeningErrors.toString(), v4Merged.success)
        assertEquals(1L, v4Merged.listeningHistoryCount)
    }

    @Test fun mergeImportUnionsRulesPreservingDestinationNameAndRejectsTamperedMergeRows() = runBlocking {
        val history = ListeningFootprintStore.of(context)
        val calendar = footprintCalendar()
        val k1 = LocalListeningCanonicalizer.rawSongKey("Song A", "Artist").toHexLower()
        val k2 = LocalListeningCanonicalizer.rawSongKey("Song B", "Artist").toHexLower()
        val k3 = LocalListeningCanonicalizer.rawSongKey("Song C", "Artist").toHexLower()
        appendListen(history, ListeningTrack("Song A", "Artist"), 1)
        appendListen(history, ListeningTrack("Song B", "Artist"), 2)
        history.mutateDeviceRules(calendar) {
            upsertLocalMergeGroup(
                LocalMergeKind.SONG,
                listOf(LocalMergeMemberInput(k1, "Song A", "Artist", isPrimary = true), LocalMergeMemberInput(k2, "Song B", "Artist")),
                displayName = "Backup Name",
                displayArtist = "Artist",
                displayAlbum = null,
                customDisplay = true,
            )
            addLocalMergeExclusion(LocalMergeKind.SONG, k2, "Song B", k3, "Song C", LocalExclusionReason.DISMISSED_SUGGESTION)
            true
        }
        val backupZip = File(files, "merged_rules.zip")
        val uri = Uri.fromFile(backupZip)
        val selected = setOf(BackupCategories.LISTENING_HISTORY_LEAF_ID)
        assertTrue(SettingsBackupManager.exportToZip(context, uri, selected, false).success)

        // Destination already merged k2 + k3 under "Local Preferred Name"; manual merge must override incoming exclusion.
        history.clearDevice()
        appendListen(history, ListeningTrack("Song C", "Artist"), 3)
        history.mutateDeviceRules(calendar) {
            upsertLocalMergeGroup(
                LocalMergeKind.SONG,
                listOf(LocalMergeMemberInput(k2, "Song B", "Artist"), LocalMergeMemberInput(k3, "Song C", "Artist", isPrimary = true)),
                displayName = "Local Preferred Name",
                displayArtist = "Artist",
                displayAlbum = null,
                customDisplay = true,
            )
            true
        }
        val merged = SettingsBackupManager.importFromZip(context, uri, selected)
        assertTrue(merged.error ?: merged.listeningErrors.toString(), merged.success)
        history.readDevice { db, _ ->
            val overview = checkNotNull(db).readLocalMergeOverview(LocalMergeKind.SONG)
            val group = overview.manualGroups.single()
            assertEquals("Local Preferred Name", group.displayName)
            assertEquals(setOf(k1, k2, k3), group.rules.map { it.sourceKeyHex }.toSet())
            assertTrue(overview.exclusions.isEmpty())
        }

        // Tampered exclusion (left_key >= right_key) must be rejected before restore.
        val tampered = File(files, "tampered.db")
        history.snapshotDevice(tampered)
        openLocalHistory(tampered).use { db ->
            val key = ByteArray(32) { 1 }
            db.execSQL(
                "INSERT INTO local_merge_exclusions VALUES (3, ?, ?, 1, 'a', 'a', 100)",
                arrayOf(key, key),
            )
        }
        val badUri = Uri.fromFile(File(files, "tampered.zip"))
        writeListeningZip(checkNotNull(badUri.path), tampered, listeningDatabaseEntry(ListeningDatabaseKind.HISTORY, tampered, 3))
        val bad = SettingsBackupManager.importFromZip(context, badUri, selected)
        assertFalse(bad.success)
        assertEquals(setOf(SettingsBackupManager.ListeningImportError.INVALID_DATABASE), bad.listeningErrors)
    }

    @Test fun failedReplacementVerificationRestoresThePreviousDatabase() {
        val history = ListeningFootprintStore.of(context)
        appendListen(history, ListeningTrack("One", "Artist"), 1)
        val previous = File(files, "previous.db")
        history.snapshotDevice(previous)
        appendListen(history, ListeningTrack("Two", "Artist"), 2)
        val source = File(files, "replacement.db")
        history.snapshotDevice(source)
        val failure = runCatching {
            replaceListeningDatabase(previous, source, { rollback ->
                openLocalHistory(previous).use { it.writeListeningSnapshot(rollback) }
            }) {
                assertEquals(2L, openLocalHistory(previous).use(SQLiteDatabase::listeningTotalCount))
                error("fixture verification failure")
            }
        }.exceptionOrNull()
        assertEquals("fixture verification failure", failure?.message)
        assertEquals(1L, openLocalHistory(previous).use(SQLiteDatabase::listeningTotalCount))
    }

    @Test fun archiveWithAnEscapingEntryIsRejected() = runBlocking {
        val archive = File(files, "outside.zip")
        ZipOutputStream(archive.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("settings.json"))
            zip.write("""{"schema_version":2,"categories":{}}""".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("../escaped-by-backup.json"))
            zip.write("[]".toByteArray())
            zip.closeEntry()
        }
        val uri = Uri.fromFile(archive)
        assertFalse(SettingsBackupManager.previewImportFile(context, uri).success)
        assertFalse(SettingsBackupManager.importFromZip(context, uri, emptySet()).success)
        assertFalse(File(files.parentFile, "escaped-by-backup.json").exists())
    }

    @Test fun legacyFlatAndModernZipBackupsRestoreAllMigratedAndCurrentPreferences() = runBlocking {
        val allLeaves = setOf(
            "appearance_theme", "appearance_blur", "appearance_ui_style",
            BackupCategories.FLOATING_LYRICS_LEAF_ID, "general_lastfm",
        )
        // 1. Legacy v1 flat backup on an already-migrated device
        LabFeatureManager.ensureInitialized(prefs)
        prefs.edit {
            putString(FloatingLyricsVisibility.RECOVERY, FloatingLyricsRecovery.ON_RESUME.value)
        }
        val legacyFile = File(files, "legacy-v1.json")
        legacyFile.writeText("""
            {
              "theme_pure_black": true,
              "miuix_floating_bottom_bar_enabled": true,
              "floating_lyrics_enabled": true,
              "floating_display_mode": "translation",
              "floating_resume_next_track": true,
              "lastfm_enabled": true
            }
        """.trimIndent())
        val legacyResult = SettingsBackupManager.importSelected(context, Uri.fromFile(legacyFile), allLeaves)
        assertTrue(legacyResult.error, legacyResult.success)
        assertTrue(ThemeHelper.getMaterialPureBlack(context))
        assertFalse(ThemeHelper.getMiuixPureBlack(prefs))
        assertEquals(MiuixNavigationBarStyle.FLOATING, AppPreferences.miuixNavigationBarStyle(prefs))
        assertTrue(LabFeatureManager.isFloatingLyricsEnabled(prefs))
        assertEquals(
            FloatingLyricsDisplayConfig(FloatingLyricsTextMode.ORIGINAL, FloatingLyricsTextMode.TRANSLATION),
            FloatingLyricsDisplayConfig.from(prefs)
        )
        assertEquals(FloatingLyricsRecovery.NEXT_TRACK, FloatingLyricsVisibility.readRecovery(prefs))
        assertTrue(AppPreferences.isListeningSyncEnabled(prefs))

        // 2. Modern v2 ZIP backup round-trip
        prefs.edit {
            putBoolean(AppPreferences.Keys.MIUIX_THEME_PURE_BLACK, true)
            putBoolean(AppPreferences.Keys.CARD_BLUR_ENABLED, true)
            putString(AppPreferences.Keys.MIUIX_MATERIAL_STYLE, MiuixMaterialStyle.SOFT_GLASS.preferenceValue)
            putString(AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE, MiuixNavigationBarStyle.LIQUID.preferenceValue)
            putInt(AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT, 80)
            putString(FloatingLyricsVisibility.RECOVERY, FloatingLyricsRecovery.ON_RESUME.value)
            putInt(AppPreferences.Keys.FLOATING_TEXT_WEIGHT, 600)
            putBoolean(FloatingLyricsDisplayConfig.KEY_WORD_HIGHLIGHT, false)
        }
        val modernLines = FloatingLyricsDisplayConfig(
            primary = FloatingLyricsTextMode.ROMANIZATION,
            secondary = FloatingLyricsTextMode.TRANSLATION,
            wordHighlight = false,
        )
        modernLines.saveLines(prefs)
        val zipUri = Uri.fromFile(File(files, "modern-v2.zip"))
        val exportResult = SettingsBackupManager.exportToZip(context, zipUri, allLeaves, false)
        assertTrue(exportResult.error, exportResult.success)

        // Reset local prefs and restore from modern v2 ZIP
        prefs.edit { clear() }
        LabFeatureManager.ensureInitialized(prefs)
        val preview = SettingsBackupManager.previewImportFile(context, zipUri)
        assertTrue(preview.error, preview.success)
        assertTrue(preview.isZip)
        val importResult = SettingsBackupManager.importFromZip(context, zipUri, allLeaves)
        assertTrue(importResult.error, importResult.success)
        assertTrue(ThemeHelper.getMiuixPureBlack(prefs))
        assertEquals(MiuixMaterialStyle.SOFT_GLASS, AppPreferences.miuixMaterialStyle(prefs))
        assertEquals(MiuixNavigationBarStyle.LIQUID, AppPreferences.miuixNavigationBarStyle(prefs))
        assertEquals(80, AppPreferences.localListeningProgressPercent(prefs))
        assertTrue(LabFeatureManager.isFloatingLyricsEnabled(prefs))
        assertEquals(modernLines, FloatingLyricsDisplayConfig.from(prefs))
        assertEquals(FloatingLyricsRecovery.ON_RESUME, FloatingLyricsVisibility.readRecovery(prefs))
        assertEquals(600, prefs.getInt(AppPreferences.Keys.FLOATING_TEXT_WEIGHT, 0))
    }

    private fun appendListen(history: ListeningFootprintStore, track: ListeningTrack, id: Byte) {
        val event = LocalListeningEvent(100L + id, ByteArray(16) { id }, track, firstPlayer, 60_000L, 30_000L)
        assertTrue(history.appendDevice(event, history.localCaptureGeneration, footprintCalendar()) { true })
    }

    private fun writeListeningZip(path: String, source: File, entry: ListeningDatabaseEntry) {
        ZipOutputStream(File(path).outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("settings.json"))
            zip.write("""{"schema_version":2,"categories":{}}""".toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(LISTENING_MANIFEST_ENTRY))
            zip.write(listeningManifest(listOf(entry), 10_000L).toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(entry.kind.entry))
            source.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }

    private fun password() = "fixture backup password".toCharArray()

    private fun archivedRules(name: String) = """
        {"schema_version":2,"categories":{"parser_rules":{
            "parsers":[{"package":"$firstPlayer","name":"$name","sources":{"listenbrainz_scrobble":true}},
                       {"package":"$secondPlayer","name":"Backup B"}],
            "template":{"separator":"backup"}
        }}}
    """.trimIndent()
}
