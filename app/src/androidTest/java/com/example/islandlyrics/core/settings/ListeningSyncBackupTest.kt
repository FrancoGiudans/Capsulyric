package com.example.islandlyrics.core.settings

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import com.example.islandlyrics.integration.lastfm.LastFmCredentials
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.scrobble.readListeningSample
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile
import kotlinx.coroutines.runBlocking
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

    private fun password() = "fixture backup password".toCharArray()

    private fun archivedRules(name: String) = """
        {"schema_version":2,"categories":{"parser_rules":{
            "parsers":[{"package":"$firstPlayer","name":"$name","sources":{"listenbrainz_scrobble":true}},
                       {"package":"$secondPlayer","name":"Backup B"}],
            "template":{"separator":"backup"}
        }}}
    """.trimIndent()
}
