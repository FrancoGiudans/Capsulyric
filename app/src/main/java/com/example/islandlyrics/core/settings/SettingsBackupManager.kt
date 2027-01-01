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

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import com.example.islandlyrics.integration.applemusic.AppleMusicSecureStore
import com.example.islandlyrics.integration.lastfm.LastFmCredentials
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.scrobble.LISTENING_MANIFEST_ENTRY
import com.example.islandlyrics.integration.scrobble.LISTENING_MANIFEST_LIMIT
import com.example.islandlyrics.integration.scrobble.ListeningBackupUpgradeRequired
import com.example.islandlyrics.integration.scrobble.ListeningCoverStore
import com.example.islandlyrics.integration.scrobble.ListeningDatabaseKind
import com.example.islandlyrics.integration.scrobble.ListeningFootprintStore
import com.example.islandlyrics.integration.scrobble.ListeningSyncReadRepository
import com.example.islandlyrics.integration.scrobble.footprintCalendar
import com.example.islandlyrics.integration.scrobble.listeningDatabaseEntry
import com.example.islandlyrics.integration.scrobble.listeningManifest
import com.example.islandlyrics.integration.scrobble.prepareListeningDatabase
import com.example.islandlyrics.integration.scrobble.readListeningManifest
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsDisplayConfig
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsNeighborAlignment
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsRecovery
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsStyleStore
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextMode
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextWeight
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsVisibility
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandPreferenceMigration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory

object SettingsBackupManager {

    /** How imported parser rules interact with rules already stored on the device. */
    enum class ParserImportMode { Merge, Replace, Initialize }
    enum class ListeningImportMode { Merge, Replace }
    enum class ListeningImportError { INVALID_DATABASE, REQUIRES_UPGRADE, HISTORY_RESTORE, COVER_RESTORE }

    data class ListeningBackupItem(val count: Long, val requiresUpgrade: Boolean)

    private const val PREF_PARSER_RULES = AppPreferences.Keys.PARSER_RULES_JSON
    private const val PREF_PARSER_RULE_TEMPLATE = AppPreferences.Keys.PARSER_RULE_TEMPLATE_JSON
    private const val SCHEMA_VERSION = 2
    private const val SENSITIVE_SCHEMA_VERSION = 1
    const val SENSITIVE_CATEGORY_ID = "sensitive_data"
    const val SENSITIVE_LASTFM_ID = "sensitive_lastfm"
    const val SENSITIVE_APPLE_MUSIC_ID = "sensitive_apple_music"
    const val SENSITIVE_LISTENBRAINZ_ID = "sensitive_listenbrainz"
    private val FILE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HH_mm_ss", Locale.US)
    private val supportedSensitiveItemIds = setOf(
        SENSITIVE_LASTFM_ID, SENSITIVE_APPLE_MUSIC_ID, SENSITIVE_LISTENBRAINZ_ID
    )
    private val floatingLineKeys = setOf(
        FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE, FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE,
        FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES, FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE
    )

    private suspend fun <T> runCatchingSuspend(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (throwable: Throwable) {
            Result.failure(throwable)
        }
    }

    data class ExportResult(
        val success: Boolean,
        val exportedCount: Int,
        val lyricCacheCount: Int = 0,
        val sensitiveItemCount: Int = 0,
        val error: String? = null,
        val listeningHistoryCount: Long? = null,
        val listeningCoverCount: Long? = null,
    )

    data class ImportResult(
        val success: Boolean,
        val importedCount: Int,
        val lyricCacheCount: Int = 0,
        val sensitiveItemCount: Int = 0,
        val error: String? = null,
        /** Parser rule conflicts detected (empty = no conflicts or resolved). */
        val parserConflicts: List<ParserConflict> = emptyList(),
        val pendingParserRules: String? = null,
        val listeningErrors: Set<ListeningImportError> = emptySet(),
        val listeningHistoryCount: Long? = null,
        val listeningCoverCount: Long? = null,
    )

    enum class ImportStage {
        READING_BACKUP,
        VERIFYING_SENSITIVE_DATA,
        EXTRACTING_ARCHIVE,
        VERIFYING_LISTENING_DATABASES,
        MIGRATING_LISTENING_DATABASES,
        IMPORTING_SETTINGS,
        IMPORTING_PARSER_RULES,
        IMPORTING_LYRIC_CACHE,
        RESTORING_SENSITIVE_DATA,
        RESTORING_LISTENING_HISTORY,
        RESTORING_LISTENING_COVERS,
    }

    data class ImportProgress(
        val stage: ImportStage,
    )

    data class ParserConflict(
        val packageName: String,
        val displayName: String
    )

    data class PreviewResult(
        val success: Boolean,
        /** categoryId → key count present in the file */
        val categoryCounts: Map<String, Int> = emptyMap(),
        val totalKeys: Int = 0,
        /** Number of lyric cache entries in the backup (-1 = present but not counted, ZIP only). */
        val lyricCacheEntryCount: Int = 0,
        /** Whether the file is a ZIP archive (vs legacy JSON). */
        val isZip: Boolean = false,
        /** Sensitive item IDs declared by an encrypted ZIP entry. */
        val sensitiveItemIds: Set<String> = emptySet(),
        val error: String? = null,
        val hasParserTemplate: Boolean = false,
        val parserRulesJson: String? = null,
        val listeningHistory: ListeningBackupItem? = null,
        val listeningCovers: ListeningBackupItem? = null,
        val listeningError: ListeningImportError? = null,
    )

    fun buildExportFileName(now: LocalDateTime = LocalDateTime.now()): String {
        return "Capsulyric_${now.format(FILE_TIME_FORMATTER)}.zip"
    }

    fun sensitiveExportCategory(context: Context): BackupCategories.Category? {
        val itemIds = buildSet {
            if (LastFmSecureStore(context).hasBackupData()) add(SENSITIVE_LASTFM_ID)
            if (AppleMusicSecureStore(context).hasMediaUserToken()) add(SENSITIVE_APPLE_MUSIC_ID)
            if (ListenBrainzSecureStore(context).hasAccount()) add(SENSITIVE_LISTENBRAINZ_ID)
        }
        return sensitiveCategory(itemIds)
    }

    fun sensitiveImportCategory(preview: PreviewResult): BackupCategories.Category? {
        return sensitiveCategory(preview.sensitiveItemIds.intersect(supportedSensitiveItemIds))
    }

    fun selectedSensitiveItemIds(leafIds: Set<String>): Set<String> {
        return leafIds.intersect(supportedSensitiveItemIds)
    }

    fun listeningImportCategory(preview: PreviewResult): BackupCategories.Category? {
        val items = mapOf(
            BackupCategories.LISTENING_HISTORY_LEAF_ID to preview.listeningHistory,
            BackupCategories.LISTENING_COVERS_LEAF_ID to preview.listeningCovers,
        )
        val group = BackupCategories.LOCAL_LISTENING
        val leaves = group.subGroups.mapNotNull { leaf ->
            items[leaf.id]?.let { leaf.copy(itemCount = it.count, requiresUpgrade = it.requiresUpgrade) }
        }
        return group.copy(subGroups = leaves).takeIf { leaves.isNotEmpty() }
    }

    private fun selectedListeningKinds(leafIds: Set<String>) = buildSet {
        if (BackupCategories.LISTENING_HISTORY_LEAF_ID in leafIds) add(ListeningDatabaseKind.HISTORY)
        if (BackupCategories.LISTENING_COVERS_LEAF_ID in leafIds) add(ListeningDatabaseKind.COVERS)
    }

    private fun sensitiveCategory(itemIds: Set<String>): BackupCategories.Category? {
        if (itemIds.isEmpty()) return null
        return BackupCategories.Category(
            id = SENSITIVE_CATEGORY_ID,
            keyPatterns = emptyList(),
            subGroups = itemIds.sorted().map { itemId ->
                BackupCategories.SubGroup(itemId, emptyList())
            }
        )
    }

    // ── v1 (legacy, full export) ────────────────────────────────────────

    /** Full export as ZIP. Kept for backward compat callers. */
    @Suppress("unused")
    suspend fun exportToUri(context: Context, uri: Uri): ExportResult {
        val allLeafIds = BackupCategories.ALL_CATEGORIES.flatMap { c ->
            if (c.subGroups.isNotEmpty()) c.subGroups.map { it.id } else listOf(c.id)
        }.toSet()
        val includeLyricCache = allLeafIds.contains("lyric_cache")
        return exportToZip(context, uri, allLeafIds, includeLyricCache)
    }

    // ── ZIP export (always ZIP format) ───────────────────────────────

    /**
     * Export settings (and optionally lyric cache) as a ZIP archive.
     * ZIP contains: settings.json + optionally lyric_cache/ and sensitive_data.json.
     */
    suspend fun exportToZip(
        context: Context,
        uri: Uri,
        selectedLeafIds: Set<String>,
        includeLyricCache: Boolean,
        selectedSensitiveItemIds: Set<String> = emptySet(),
        sensitivePassword: CharArray? = null
    ): ExportResult = withContext(Dispatchers.IO) {
        try {
            runCatching {
                val sensitiveItemIds = validateSensitiveSelection(selectedSensitiveItemIds)
                val encryptedSensitiveData = if (sensitiveItemIds.isEmpty()) {
                    null
                } else {
                    val password = requireNotNull(sensitivePassword) {
                        "A sensitive backup password is required"
                    }
                    require(password.isNotEmpty()) { "A sensitive backup password is required" }
                    SensitiveBackupVault.encrypt(
                        buildSensitivePayload(context, sensitiveItemIds),
                        sensitiveItemIds,
                        password
                    )
                }

                val tempDir = createTempDirectory(context.cacheDir.toPath(), "backup-export-").toFile()
                try {
                    val settingsJson = buildSettingsJson(context, selectedLeafIds)
                    val settingsFile = File(tempDir, "settings.json")
                    settingsFile.writeText(settingsJson.toString(2), Charsets.UTF_8)
                    val settingsCount = countKeysInJson(settingsJson)

                    var cacheCount = 0
                    if (includeLyricCache) {
                        val cacheStore = OnlineLyricCacheStore(context)
                        cacheCount = cacheStore.exportCacheToDir(tempDir)
                    }
                    val listeningFiles = selectedListeningKinds(selectedLeafIds).associateWith { kind ->
                        val destination = File(tempDir, kind.entry.substringAfterLast('/'))
                        val count = when (kind) {
                            ListeningDatabaseKind.HISTORY -> ListeningFootprintStore.of(context).snapshotDevice(destination)
                            ListeningDatabaseKind.COVERS -> ListeningCoverStore.of(context).snapshot(destination)
                        }
                        destination to listeningDatabaseEntry(kind, destination, count)
                    }

                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        ZipOutputStream(output).use { zip ->
                            addFileToZip(zip, settingsFile)
                            if (listeningFiles.isNotEmpty()) {
                                zip.putNextEntry(ZipEntry(LISTENING_MANIFEST_ENTRY))
                                zip.write(listeningManifest(listeningFiles.values.map { it.second },
                                    System.currentTimeMillis()).toByteArray(Charsets.UTF_8))
                                zip.closeEntry()
                                for ((kind, item) in listeningFiles) addFileToZip(zip, item.first, kind.entry)
                            }
                            encryptedSensitiveData?.let {
                                addTextToZip(zip, it)
                            }
                            if (includeLyricCache) {
                                val cacheDir = File(tempDir, "lyric_cache")
                                if (cacheDir.exists()) {
                                    addDirToZip(zip, cacheDir)
                                }
                            }
                            zip.finish()
                            output.flush()
                        }
                    } ?: throw IllegalStateException("openOutputStream returned null")

                    ExportResult(
                        success = true,
                        exportedCount = settingsCount,
                        lyricCacheCount = cacheCount,
                        sensitiveItemCount = sensitiveItemIds.size,
                        listeningHistoryCount = listeningFiles[ListeningDatabaseKind.HISTORY]?.second?.count,
                        listeningCoverCount = listeningFiles[ListeningDatabaseKind.COVERS]?.second?.count,
                    )
                } finally {
                    tempDir.deleteRecursively()
                }
            }.getOrElse {
                ExportResult(success = false, exportedCount = 0, error = it.message)
            }
        } finally {
            sensitivePassword?.fill('\u0000')
        }
    }

    /**
     * Import from a ZIP archive. Extracts settings.json and optionally lyric_cache/.
     */
    suspend fun importFromZip(
        context: Context,
        uri: Uri,
        selectedLeafIds: Set<String>,
        selectedSensitiveItemIds: Set<String> = emptySet(),
        sensitivePassword: CharArray? = null,
        onProgress: suspend (ImportProgress) -> Unit = {},
        parserImportMode: ParserImportMode = ParserImportMode.Merge,
        listeningImportMode: ListeningImportMode = ListeningImportMode.Merge,
    ): ImportResult = withContext(Dispatchers.IO) {
        try {
            runCatchingSuspend {
                onProgress(ImportProgress(ImportStage.READING_BACKUP))
                withBackupArchive(context, uri) { zip, entries ->
                    val settings = zip.readText(requireNotNull(entries["settings.json"]), SETTINGS_JSON_LIMIT)
                    val sensitiveItemIds = validateSensitiveSelection(selectedSensitiveItemIds)
                    val sensitiveImport = if (sensitiveItemIds.isEmpty()) null else {
                        val password = requireNotNull(sensitivePassword)
                        require(password.isNotEmpty())
                        onProgress(ImportProgress(ImportStage.VERIFYING_SENSITIVE_DATA))
                        prepareSensitiveImport(zip, entries, sensitiveItemIds, password)
                    }
                    val temporary = createTempDirectory(context.cacheDir.toPath(), "backup-import-").toFile()
                    try {
                        onProgress(ImportProgress(ImportStage.EXTRACTING_ARCHIVE))
                        val listening = try {
                            prepareListeningImport(zip, entries, temporary, selectedListeningKinds(selectedLeafIds), onProgress)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            val issue = if (failure is ListeningBackupUpgradeRequired) ListeningImportError.REQUIRES_UPGRADE
                                else ListeningImportError.INVALID_DATABASE
                            return@withBackupArchive ImportResult(false, 0, listeningErrors = setOf(issue))
                        }
                        if ("lyric_cache" in selectedLeafIds) {
                            extractLyricCache(zip, entries, temporary, listening.values.sumOf(File::length))
                        }
                        onProgress(ImportProgress(ImportStage.IMPORTING_SETTINGS))
                        val settingsResult = importSettingsFromJson(context, settings, selectedLeafIds, onProgress, parserImportMode)
                        if (!settingsResult.success) return@withBackupArchive settingsResult

                        val cacheDir = File(temporary, "lyric_cache")
                        val cacheCount = if (cacheDir.isDirectory) {
                            onProgress(ImportProgress(ImportStage.IMPORTING_LYRIC_CACHE))
                            OnlineLyricCacheStore(context).importCacheFromDir(temporary)
                        } else 0
                        sensitiveImport?.let {
                            onProgress(ImportProgress(ImportStage.RESTORING_SENSITIVE_DATA))
                            restoreSensitiveImport(context, it)
                        }
                        applyListeningImport(context, listening, listeningImportMode,
                            settingsResult.copy(lyricCacheCount = cacheCount, sensitiveItemCount = sensitiveItemIds.size),
                            onProgress)
                    } finally {
                        temporary.deleteRecursively()
                    }
                }
            }.getOrElse { ImportResult(success = false, importedCount = 0, error = it.message) }
        } finally {
            sensitivePassword?.fill('\u0000')
        }
    }

    private suspend fun prepareListeningImport(
        zip: ZipFile,
        entries: Map<String, ZipEntry>,
        directory: File,
        selected: Set<ListeningDatabaseKind>,
        onProgress: suspend (ImportProgress) -> Unit,
    ): Map<ListeningDatabaseKind, File> {
        if (selected.isEmpty()) return emptyMap()
        onProgress(ImportProgress(ImportStage.VERIFYING_LISTENING_DATABASES))
        val manifest = readListeningManifest(zip.readText(requireNotNull(entries[LISTENING_MANIFEST_ENTRY]),
            LISTENING_MANIFEST_LIMIT.toLong()))
        val scope = currentCoroutineContext()
        return selected.associateWith { kind ->
            val description = requireNotNull(manifest[kind])
            if (description.requiresUpgrade) throw ListeningBackupUpgradeRequired()
            val entry = requireNotNull(entries[kind.entry])
            require(entry.size == description.bytes)
            val file = File(directory, kind.entry.substringAfterLast('/'))
            zip.getInputStream(entry).use { input ->
                file.outputStream().use { copyBounded(input, it, description.bytes, scope::ensureActive) }
            }
            prepareListeningDatabase(file, description, scope::ensureActive) {
                onProgress(ImportProgress(ImportStage.MIGRATING_LISTENING_DATABASES))
            }
            file
        }
    }

    private suspend fun applyListeningImport(
        context: Context,
        incoming: Map<ListeningDatabaseKind, File>,
        mode: ListeningImportMode,
        result: ImportResult,
        onProgress: suspend (ImportProgress) -> Unit,
    ): ImportResult {
        val scope = currentCoroutineContext()
        val calendar = footprintCalendar()
        val errors = mutableSetOf<ListeningImportError>()
        val restored = mutableMapOf<ListeningDatabaseKind, Long>()
        for ((kind, file) in incoming) {
            val history = kind == ListeningDatabaseKind.HISTORY
            val stage = if (history) ImportStage.RESTORING_LISTENING_HISTORY else ImportStage.RESTORING_LISTENING_COVERS
            onProgress(ImportProgress(stage))
            try {
                restored[kind] = when (kind) {
                    ListeningDatabaseKind.HISTORY -> {
                        val store = ListeningFootprintStore.of(context)
                        when (mode) {
                            ListeningImportMode.Merge -> store.mergeDevice(file, calendar, scope::ensureActive)
                            ListeningImportMode.Replace -> store.replaceDevice(file, calendar, scope::ensureActive)
                        }
                    }
                    ListeningDatabaseKind.COVERS -> {
                        val store = ListeningCoverStore.of(context)
                        when (mode) {
                            ListeningImportMode.Merge -> store.merge(file, scope::ensureActive)
                            ListeningImportMode.Replace -> store.replace(file, scope::ensureActive)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errors.add(if (history) ListeningImportError.HISTORY_RESTORE else ListeningImportError.COVER_RESTORE)
            }
        }
        return result.copy(
            success = result.success && errors.isEmpty(),
            listeningErrors = errors,
            listeningHistoryCount = restored[ListeningDatabaseKind.HISTORY],
            listeningCoverCount = restored[ListeningDatabaseKind.COVERS],
        )
    }

    /** Export only the selected leaf items (legacy, kept for internal use). */
    @Suppress("unused")
    suspend fun exportSelected(
        context: Context,
        uri: Uri,
        selectedLeafIds: Set<String>
    ): ExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val root = buildSettingsJson(context, selectedLeafIds)
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(root.toString(2).toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("openOutputStream returned null")
            ExportResult(success = true, exportedCount = countKeysInJson(root))
        }.getOrElse {
            ExportResult(success = false, exportedCount = 0, error = it.message)
        }
    }

    /** Import only the selected leaf items. Handles both v1 (flat) and v2 (structured) JSON files. */
    suspend fun importSelected(
        context: Context,
        uri: Uri,
        selectedLeafIds: Set<String>,
        onProgress: suspend (ImportProgress) -> Unit = {},
        parserImportMode: ParserImportMode = ParserImportMode.Merge
    ): ImportResult = withContext(Dispatchers.IO) {
        runCatchingSuspend {
            onProgress(ImportProgress(ImportStage.READING_BACKUP))
            val text = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: throw IllegalStateException("openInputStream returned null")

            onProgress(ImportProgress(ImportStage.IMPORTING_SETTINGS))
            importSettingsFromJson(context, text, selectedLeafIds, onProgress, parserImportMode)
        }.getOrElse {
            ImportResult(success = false, importedCount = 0, error = it.message)
        }
    }

    /** Read a backup file and return which categories + key counts it contains. Auto-detects ZIP vs JSON. */
    suspend fun previewImportFile(
        context: Context,
        uri: Uri,
        onProgress: suspend (ImportProgress) -> Unit = {}
    ): PreviewResult = withContext(Dispatchers.IO) {
        runCatchingSuspend {
            onProgress(ImportProgress(ImportStage.READING_BACKUP))
            if (isZipFile(context, uri)) {
                onProgress(ImportProgress(ImportStage.EXTRACTING_ARCHIVE))
                previewZipFile(context, uri)
            } else {
                previewJsonFile(context, uri)
            }
        }.getOrElse {
            PreviewResult(success = false, error = it.message)
        }
    }

    suspend fun verifySensitiveImport(
        context: Context,
        uri: Uri,
        selectedSensitiveItemIds: Set<String>,
        sensitivePassword: CharArray
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val sensitiveItemIds = validateSensitiveSelection(selectedSensitiveItemIds)
            if (sensitiveItemIds.isEmpty() || sensitivePassword.isEmpty()) {
                return@withContext false
            }
            withBackupArchive(context, uri) { zip, entries ->
                prepareSensitiveImport(zip, entries, sensitiveItemIds, sensitivePassword)
                true
            }
        } catch (_: Exception) {
            false
        } finally {
            sensitivePassword.fill('\u0000')
        }
    }

    // ── Settings JSON helpers ────────────────────────────────────

    /** Build the settings.json JSONObject from SharedPreferences filtered by leaf IDs. */
    private fun buildSettingsJson(context: Context, selectedLeafIds: Set<String>): JSONObject {
        val prefs = AppPreferences.of(context)
        val all = prefs.all.toMutableMap()
        if ("general_lastfm" in selectedLeafIds) {
            all[AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT] = AppPreferences.localListeningProgressPercent(prefs)
            all[AppPreferences.Keys.LASTFM_ENABLED] = AppPreferences.isLastFmEnabled(prefs)
            all[AppPreferences.Keys.LISTENING_SYNC_ENABLED] = AppPreferences.isListeningSyncEnabled(prefs)
            all[AppPreferences.Keys.LISTENBRAINZ_ENABLED] = AppPreferences.isListenBrainzEnabled(prefs)
        }
        all[AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE] =
            AppPreferences.miuixNavigationBarStyle(prefs).preferenceValue
        all[AppPreferences.Keys.MIUIX_MATERIAL_STYLE] =
            AppPreferences.miuixMaterialStyle(prefs).preferenceValue
        if (BackupCategories.FLOATING_LYRICS_LEAF_ID in selectedLeafIds) {
            // Include both values even when the user is still using their defaults.
            all[LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED] =
                LabFeatureManager.isFloatingLyricsEnabled(prefs)
            all[LabFeatureManager.KEY_FLOATING_WORD_HIGH_FPS_ENABLED] =
                LabFeatureManager.isFloatingWordHighFpsEnabled(prefs)
        }
        val selectedKeys = BackupCategories.collectKeysForLeafIds(all.keys, selectedLeafIds)

        val categoriesJson = JSONObject()
        val grouped = selectedKeys.groupBy { key ->
            BackupCategories.categoryForKey(key)?.id ?: "other"
        }

        for ((catId, keys) in grouped) {
            val entries = JSONObject()
            val catBlock = JSONObject()
            for (key in keys.sorted()) {
                val value = all[key] ?: continue
                if (key in BackupCategories.EXCLUDED_KEYS) continue

                if (key == PREF_PARSER_RULES && value is String) {
                    val parserJson = BackupCategories.filterParserRulesJson(value, selectedLeafIds)
                    val parsers = parserRulesJsonToBackupArray(parserJson)
                    if (parsers.length() > 0) {
                        catBlock.put("parsers", parsers)
                    }
                    continue
                }

                if (key == PREF_PARSER_RULE_TEMPLATE && value is String) {
                    backupTemplateFromInternalJson(value)?.let { template ->
                        catBlock.put("template", template)
                    }
                    continue
                }

                val wrapped = wrapValue(value) ?: continue
                entries.put(key, wrapped)
            }
            if (entries.length() > 0) {
                catBlock.put("preferences", entries)
            }
            if (catBlock.length() > 0) {
                categoriesJson.put(catId, catBlock)
            }
        }

        return JSONObject().apply {
            put("schema_version", SCHEMA_VERSION)
            put("app", "Capsulyric")
            put("exported_at", LocalDateTime.now().toString())
            put("selected_leaf_ids", JSONArray(selectedLeafIds.toList()))
            put("categories", categoriesJson)
        }
    }

    /** Count the number of preference keys in a settings JSON root. */
    private fun countKeysInJson(root: JSONObject): Int {
        val categoriesObj = root.optJSONObject("categories") ?: return 0
        var count = 0
        val catIter = categoriesObj.keys()
        while (catIter.hasNext()) {
            val catId = catIter.next()
            val catBlock = categoriesObj.optJSONObject(catId) ?: continue
            val prefsJson = catBlock.optJSONObject("preferences")
            count += prefsJson?.length() ?: 0
            if (catId == "parser_rules") {
                count += catBlock.optJSONArray("parsers")?.length() ?: 0
                if (catBlock.optJSONObject("template") != null) count += 1
            }
        }
        return count
    }

    private fun validateSensitiveSelection(selectedSensitiveItemIds: Set<String>): Set<String> {
        require(supportedSensitiveItemIds.containsAll(selectedSensitiveItemIds)) {
            "Unsupported sensitive backup item"
        }
        return selectedSensitiveItemIds.toSet()
    }

    private fun buildSensitivePayload(context: Context, itemIds: Set<String>): JSONObject {
        val records = JSONObject()
        if (SENSITIVE_LASTFM_ID in itemIds) {
            val credentials = LastFmSecureStore(context).getCredentials()
            require(credentials.hasApiCredentials) { "No Last.fm credentials are available to export" }

            val lastFmRecord = JSONObject()
                .put("version", 1)
                .put("api_key", credentials.apiKey)
                .put("api_secret", credentials.apiSecret)
            credentials.sessionKey?.takeIf { it.isNotBlank() }?.let {
                lastFmRecord.put("session_key", it)
            }
            credentials.username?.takeIf { it.isNotBlank() }?.let {
                lastFmRecord.put("username", it)
            }
            records.put(SENSITIVE_LASTFM_ID, lastFmRecord)
        }
        if (SENSITIVE_APPLE_MUSIC_ID in itemIds) {
            val mediaUserToken = AppleMusicSecureStore(context).getMediaUserToken()
            require(!mediaUserToken.isNullOrBlank()) { "No Apple Music media-user-token is available to export" }
            records.put(
                SENSITIVE_APPLE_MUSIC_ID,
                JSONObject()
                    .put("version", 1)
                    .put("media_user_token", mediaUserToken)
            )
        }
        if (SENSITIVE_LISTENBRAINZ_ID in itemIds) {
            val account = requireNotNull(ListenBrainzSecureStore(context).getAccount()) {
                "No ListenBrainz account is available to export"
            }
            records.put(SENSITIVE_LISTENBRAINZ_ID, JSONObject().put("version", 1).put("token", account.token))
        }

        return JSONObject()
            .put("schema_version", SENSITIVE_SCHEMA_VERSION)
            .put("records", records)
    }

    private fun prepareSensitiveImport(
        zip: ZipFile,
        entries: Map<String, ZipEntry>,
        selectedSensitiveItemIds: Set<String>,
        sensitivePassword: CharArray
    ): SensitiveImportData {
        val entry = requireNotNull(entries[SensitiveBackupVault.ZIP_ENTRY_NAME])
        val serializedVault = zip.readText(entry, SensitiveBackupVault.MAX_ENVELOPE_BYTES.toLong())
        val decryptedVault = SensitiveBackupVault.decrypt(serializedVault, sensitivePassword)
        require(decryptedVault.itemIds.containsAll(selectedSensitiveItemIds)) {
            "Selected sensitive backup data is not available"
        }

        val payload = decryptedVault.payload
        require(payload.optInt("schema_version", -1) == SENSITIVE_SCHEMA_VERSION) {
            "Unsupported sensitive backup payload"
        }
        val records = payload.optJSONObject("records") ?: throw IllegalArgumentException(
            "Invalid sensitive backup payload"
        )

        val lastFmCredentials = if (SENSITIVE_LASTFM_ID in selectedSensitiveItemIds) {
            parseLastFmCredentials(records)
        } else {
            null
        }
        val appleMusicMediaUserToken = if (SENSITIVE_APPLE_MUSIC_ID in selectedSensitiveItemIds) {
            parseAppleMusicMediaUserToken(records)
        } else {
            null
        }
        val listenBrainzToken = if (SENSITIVE_LISTENBRAINZ_ID in selectedSensitiveItemIds) {
            val record = requireNotNull(records.optJSONObject(SENSITIVE_LISTENBRAINZ_ID)) {
                "ListenBrainz backup data is missing"
            }
            require(record.optInt("version", -1) == 1) { "Unsupported ListenBrainz backup data" }
            requiredString(record, "token", 4 * 1024)
        } else null
        return SensitiveImportData(lastFmCredentials, appleMusicMediaUserToken, listenBrainzToken)
    }

    private fun parseLastFmCredentials(records: JSONObject): LastFmCredentials {
        val record = records.optJSONObject(SENSITIVE_LASTFM_ID)
            ?: throw IllegalArgumentException("Last.fm backup data is missing")
        require(record.optInt("version", -1) == 1) { "Unsupported Last.fm backup data" }

        val apiKey = requiredString(record, "api_key", 4 * 1024)
        val apiSecret = requiredString(record, "api_secret", 4 * 1024)
        val sessionKey = optionalString(record, "session_key", 8 * 1024)
        val username = optionalString(record, "username", 1024)
        require(username == null || sessionKey != null) { "Invalid Last.fm backup data" }
        return LastFmCredentials(apiKey, apiSecret, sessionKey, username)
    }

    private fun parseAppleMusicMediaUserToken(records: JSONObject): String {
        val record = records.optJSONObject(SENSITIVE_APPLE_MUSIC_ID)
            ?: throw IllegalArgumentException("Apple Music backup data is missing")
        require(record.optInt("version", -1) == 1) { "Unsupported Apple Music backup data" }
        return requiredString(record, "media_user_token", 16 * 1024)
    }

    private fun requiredString(record: JSONObject, key: String, maxLength: Int): String {
        return optionalString(record, key, maxLength)
            ?: throw IllegalArgumentException("Invalid sensitive backup data")
    }

    private fun optionalString(record: JSONObject, key: String, maxLength: Int): String? {
        if (!record.has(key) || record.isNull(key)) return null
        val value = record.opt(key) as? String
            ?: throw IllegalArgumentException("Invalid sensitive backup data")
        require(value.isNotBlank() && value.length <= maxLength) { "Invalid sensitive backup data" }
        return value
    }

    private suspend fun restoreSensitiveImport(context: Context, data: SensitiveImportData) {
        data.lastFmCredentials?.let { credentials ->
            LastFmSecureStore(context).restoreFromBackup(credentials)
        }
        data.appleMusicMediaUserToken?.let { token ->
            AppleMusicSecureStore(context).restoreFromBackup(token)
            com.example.islandlyrics.lyrics.online.provider.AppleMusicStateCache.setMediaUserToken(token)
        }
        data.listenBrainzToken?.let { ListeningSyncReadRepository.of(context).restoreCredentials(it) }
    }

    private data class SensitiveImportData(
        val lastFmCredentials: LastFmCredentials?,
        val appleMusicMediaUserToken: String?,
        val listenBrainzToken: String?,
    )

    /**
     * Import settings from raw JSON text (shared by legacy JSON path and ZIP path).
     * Handles v1 (flat) and v2 (structured) formats.
     */
    private suspend fun importSettingsFromJson(
        context: Context,
        text: String,
        selectedLeafIds: Set<String>,
        onProgress: suspend (ImportProgress) -> Unit,
        parserImportMode: ParserImportMode = ParserImportMode.Merge
    ): ImportResult {
        if (selectedLeafIds.isEmpty()) return ImportResult(success = true, importedCount = 0)
        val root = JSONObject(text)
        val prefs = AppPreferences.of(context)
        val editor = prefs.edit()
        val schemaVersion = root.optInt("schema_version", 1)
        val allowedPatterns = BackupCategories.patternsForLeafIds(selectedLeafIds)
        val parserRulesSelected = BackupCategories.hasParserRuleSelection(selectedLeafIds)
        val templateSelected = BackupCategories.PARSER_TEMPLATE_LEAF_ID in selectedLeafIds

        var count = 0
        var ordinaryPreferenceWritten = false
        var restoredLastFmEnabled: Boolean? = null
        var hasListeningSyncEnabled = false
        var legacyFloatingEnabled: Boolean? = null
        var hasFloatingEnabled = false
        var hasFloatingRecovery = false
        var restoredLegacyResumeNextTrack = false
        val restoredLines = mutableMapOf<String, Any?>()
        var availableParserJson: String? = null
        var importedParserJson: String? = null
        var parserRulesStoredAsPreference = false
        fun stageParserRules(rawValue: Any?, storedAsPreference: Boolean = false) {
            val rules = parserRulesJsonFromBackupValue(rawValue) ?: return
            availableParserJson = rules
            importedParserJson = BackupCategories.filterParserRulesJson(rules, selectedLeafIds)
            parserRulesStoredAsPreference = storedAsPreference
        }

        fun applyPreference(key: String, input: Any?) {
            val value = if (key.startsWith("floating_")) validatedFloatingValue(key, input) else input
            if (key == LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED) hasFloatingEnabled = true
            if (key == FloatingLyricsVisibility.RECOVERY) hasFloatingRecovery = true
            if (key in floatingLineKeys) {
                // A valid switch can hide the local second line even if the accompanying mode is invalid.
                restoredLines[key] = value
            } else if (key == PREF_PARSER_RULES) {
                if (parserRulesSelected) stageParserRules(value, storedAsPreference = true)
            } else if (key == PREF_PARSER_RULE_TEMPLATE) {
                val template = unwrapStringValue(value)?.let { raw -> runCatching { JSONObject(raw) }.getOrNull() }
                if (template != null) {
                    editor.putString(key, templatePreservingAuthorization(prefs.getString(key, null), template))
                    count++
                }
            } else if (applyValue(editor, key, value)) {
                count += 1
                ordinaryPreferenceWritten = true
                if (key == AppPreferences.Keys.FLOATING_LYRICS_ENABLED) legacyFloatingEnabled = value as? Boolean
                if (key == FloatingLyricsVisibility.RESUME_NEXT_TRACK) restoredLegacyResumeNextTrack = true
                if (key == AppPreferences.Keys.LISTENING_SYNC_ENABLED) {
                    hasListeningSyncEnabled = true
                } else if (key == AppPreferences.Keys.LASTFM_ENABLED) {
                    val raw = (value as? JSONObject)?.takeIf { it.optString("type") == "boolean" }?.opt("value") ?: value
                    restoredLastFmEnabled = when (raw) {
                        is Boolean -> raw
                        is String -> raw.lowercase().toBooleanStrictOrNull()
                        else -> null
                    }
                }
            }
        }

        if (schemaVersion >= 2 && root.has("categories")) {
            val categoriesObj = root.optJSONObject("categories")
            if (categoriesObj != null) {
                val catIter = categoriesObj.keys()
                while (catIter.hasNext()) {
                    val catId = catIter.next()
                    val catBlock = categoriesObj.optJSONObject(catId) ?: continue
                    val parsers = catBlock.optJSONArray("parsers").takeIf { catId == "parser_rules" }
                    val template = catBlock.optJSONObject("template").takeIf { catId == "parser_rules" }
                    if (templateSelected && template != null) {
                        editor.putString(PREF_PARSER_RULE_TEMPLATE, templatePreservingAuthorization(
                            prefs.getString(PREF_PARSER_RULE_TEMPLATE, null), JSONObject(backupTemplateToInternalJson(template)),
                        ))
                        count += 1
                    }
                    if (parserRulesSelected && parsers != null) {
                        stageParserRules(parsers)
                    }
                    val prefsJson = catBlock.optJSONObject("preferences") ?: continue
                    migrateNavigationBarStyle(prefsJson)
                    val keyIter = prefsJson.keys()
                    while (keyIter.hasNext()) {
                        val key = keyIter.next()
                        if (key in BackupCategories.EXCLUDED_KEYS) continue
                        val selected = if (key in BackupCategories.FLOATING_LYRICS_LAB_KEYS) {
                            when (catId) {
                                BackupCategories.NOTIFICATIONS.id ->
                                    BackupCategories.FLOATING_LYRICS_LEAF_ID in selectedLeafIds
                                BackupCategories.ADVANCED.id ->
                                    BackupCategories.LAB_LEAF_ID in selectedLeafIds
                                else -> false
                            }
                        } else {
                            allowedPatterns.any { BackupCategories.matchesPattern(key, it) }
                        }
                        if (!selected) continue
                        if (key == PREF_PARSER_RULES && parsers != null) continue
                        if (key == PREF_PARSER_RULE_TEMPLATE && template != null) continue
                        applyPreference(key, prefsJson.opt(key))
                    }
                }
            }
        } else {
            val prefsJson = root.optJSONObject("preferences") ?: root
            migrateNavigationBarStyle(prefsJson)
            val iterator = prefsJson.keys()
            while (iterator.hasNext()) {
                val key = iterator.next()
                if (key in BackupCategories.EXCLUDED_KEYS) continue
                val floatingSwitch = key == LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED &&
                    BackupCategories.FLOATING_LYRICS_LEAF_ID in selectedLeafIds
                if (!floatingSwitch && !allowedPatterns.any { BackupCategories.matchesPattern(key, it) }) continue
                applyPreference(key, prefsJson.opt(key))
            }
        }

        if (restoredLastFmEnabled == true && !hasListeningSyncEnabled) {
            editor.putBoolean(AppPreferences.Keys.LISTENING_SYNC_ENABLED, true)
        }
        // The one-time lab migration may already have run on the receiving device.
        if (!hasFloatingEnabled) {
            legacyFloatingEnabled?.let { editor.putBoolean(LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED, it) }
        }
        if (restoredLegacyResumeNextTrack && !hasFloatingRecovery) {
            editor.remove(FloatingLyricsVisibility.RECOVERY)
        }
        if (restoredLines.isNotEmpty() && restoredLines.values.none { it == null }) {
            for ((key, value) in restoredLines) {
                if (applyValue(editor, key, value)) count++
            }
            ordinaryPreferenceWritten = true
            obsoleteFloatingLineKeys(restoredLines).forEach { editor.remove(it) }
        }
        editor.apply()

        if (ordinaryPreferenceWritten) SuperIslandPreferenceMigration.restoreLegacyScrollingPreference(prefs)

        val validatedParserJson = validatedParserRulesJson(importedParserJson)
            ?: return ImportResult(success = true, importedCount = count)
        onProgress(ImportProgress(ImportStage.IMPORTING_PARSER_RULES))
        val parserCount = countParserRules(validatedParserJson)
        count += if (parserRulesStoredAsPreference) 1 else parserCount
        val conflicts = synchronized(ParserRuleHelper) {
            when (parserImportMode) {
                ParserImportMode.Merge -> checkParserConflicts(context, validatedParserJson).also {
                    if (it.isEmpty()) BackupCategories.mergeParserRulesJson(context, validatedParserJson)
                }
                ParserImportMode.Replace -> {
                    BackupCategories.mergeParserRulesJson(context, validatedParserJson)
                    emptyList()
                }
                ParserImportMode.Initialize -> {
                    if (parserCount == countParserRules(validatedParserRulesJson(availableParserJson)) &&
                        ParserRuleHelper.hasOnlyBuiltInRules(prefs)
                    ) {
                        prefs.edit { putString(PREF_PARSER_RULES, validatedParserJson) }
                        ParserRuleHelper.invalidateCache()
                    } else {
                        BackupCategories.mergeParserRulesJson(context, validatedParserJson)
                    }
                    emptyList()
                }
            }
        }

        return ImportResult(
            success = true,
            importedCount = count,
            parserConflicts = conflicts,
            pendingParserRules = validatedParserJson.takeIf { conflicts.isNotEmpty() },
        )
    }

    // ── Format detection ─────────────────────────────────────────

    /** Check whether a URI points to a ZIP file (magic bytes PK\x03\x04). */
    private fun isZipFile(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(4)
                if (input.read(header) == 4) {
                    header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
                        header[2] == 0x03.toByte() && header[3] == 0x04.toByte()
                } else false
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    // ── ZIP preview ──────────────────────────────────────────────

    private suspend fun previewZipFile(context: Context, uri: Uri): PreviewResult =
        withBackupArchive(context, uri) { zip, entries ->
            val settings = zip.readText(requireNotNull(entries["settings.json"]), SETTINGS_JSON_LIMIT)
            val preview = previewJsonFromText(settings)
            val sensitiveItemIds = entries[SensitiveBackupVault.ZIP_ENTRY_NAME]?.let { entry ->
                runCatching { SensitiveBackupVault.readItemIds(zip.readText(entry,
                    SensitiveBackupVault.MAX_ENVELOPE_BYTES.toLong())) }.getOrDefault(emptySet())
            }.orEmpty()
            val manifestEntry = entries[LISTENING_MANIFEST_ENTRY]
            val available = if (manifestEntry == null) emptyMap() else {
                try {
                    readListeningManifest(zip.readText(manifestEntry, LISTENING_MANIFEST_LIMIT.toLong())).also { manifest ->
                        require(manifest.all { (kind, item) -> entries[kind.entry]?.size == item.bytes })
                    }
                } catch (failure: Exception) {
                    val issue = if (failure is ListeningBackupUpgradeRequired) ListeningImportError.REQUIRES_UPGRADE
                        else ListeningImportError.INVALID_DATABASE
                    return@withBackupArchive preview.copy(success = false, isZip = true, listeningError = issue)
                }
            }
            preview.copy(
                lyricCacheEntryCount = if (entries.keys.any { it.startsWith("lyric_cache/") }) -1 else 0,
                isZip = true,
                sensitiveItemIds = sensitiveItemIds,
                listeningHistory = available[ListeningDatabaseKind.HISTORY]?.let { ListeningBackupItem(it.count, it.requiresUpgrade) },
                listeningCovers = available[ListeningDatabaseKind.COVERS]?.let { ListeningBackupItem(it.count, it.requiresUpgrade) },
            )
        }

    /** Preview a legacy JSON backup. */
    private fun previewJsonFile(context: Context, uri: Uri): PreviewResult {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: throw IllegalStateException("openInputStream returned null")
        return previewJsonFromText(text).copy(isZip = false)
    }

    /** Parse JSON text and extract category counts. */
    private fun previewJsonFromText(text: String): PreviewResult {
        val root = JSONObject(text)
        val schemaVersion = root.optInt("schema_version", 1)

        if (schemaVersion >= 2 && root.has("categories")) {
            val categoriesObj = root.optJSONObject("categories")
            if (categoriesObj != null) {
                val counts = mutableMapOf<String, Int>()
                var total = 0
                var hasParserTemplate = false
                val catIter = categoriesObj.keys()
                while (catIter.hasNext()) {
                    val catId = catIter.next()
                    val catBlock = categoriesObj.optJSONObject(catId) ?: continue
                    val prefsJson = catBlock.optJSONObject("preferences")
                    prefsJson?.let { migrateNavigationBarStyle(it) }
                    var n = prefsJson?.length() ?: 0
                    if (catId == "parser_rules") {
                        n += catBlock.optJSONArray("parsers")?.length() ?: 0
                        if (catBlock.optJSONObject("template") != null) n += 1
                        hasParserTemplate = catBlock.optJSONObject("template") != null ||
                            prefsJson?.has(PREF_PARSER_RULE_TEMPLATE) == true
                    }
                    counts[catId] = n
                    total += n
                }
                val parser = categoriesObj.optJSONObject("parser_rules")
                val parserJson = parserRulesJsonFromBackupValue(parser?.optJSONArray("parsers")
                    ?: parser?.optJSONObject("preferences")?.opt(PREF_PARSER_RULES))
                return PreviewResult(
                    success = true, categoryCounts = counts, totalKeys = total, hasParserTemplate = hasParserTemplate,
                    parserRulesJson = parserJson,
                )
            }
            return PreviewResult(success = false, error = "Missing categories in v2 file")
        }
        // v1: detect categories from flat preferences
        val prefsJson = root.optJSONObject("preferences") ?: root
        migrateNavigationBarStyle(prefsJson)
        val counts = BackupCategories.detectCategoriesFromJson(prefsJson)
        var total = 0
        counts.values.forEach { total += it }
        return PreviewResult(
            success = true, categoryCounts = counts, totalKeys = total,
            hasParserTemplate = prefsJson.has(PREF_PARSER_RULE_TEMPLATE),
            parserRulesJson = parserRulesJsonFromBackupValue(prefsJson.opt(PREF_PARSER_RULES)),
        )
    }

    // ── ZIP I/O helpers ──────────────────────────────────────────

    /** Add a single file to a ZIP output stream. */
    private fun addFileToZip(zip: ZipOutputStream, file: File, name: String = "settings.json") {
        zip.putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun addTextToZip(zip: ZipOutputStream, text: String) {
        zip.putNextEntry(ZipEntry(SensitiveBackupVault.ZIP_ENTRY_NAME))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    /** Recursively add lyric cache files to a ZIP output stream. */
    private fun addDirToZip(zip: ZipOutputStream, dir: File) {
        dir.walkTopDown().forEach { file ->
            val relativePath = file.relativeTo(dir).path.replace(File.separatorChar, '/')
            if (file.isDirectory) {
                val dirEntry = if (relativePath.isEmpty()) "lyric_cache/" else "lyric_cache/$relativePath/"
                zip.putNextEntry(ZipEntry(dirEntry))
                zip.closeEntry()
            } else {
                zip.putNextEntry(ZipEntry("lyric_cache/$relativePath"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private suspend fun <T> withBackupArchive(
        context: Context,
        uri: Uri,
        block: suspend (ZipFile, Map<String, ZipEntry>) -> T,
    ): T {
        val scope = currentCoroutineContext()
        val staged = File.createTempFile("settings-backup-", ".zip", context.cacheDir)
        try {
            val stream = requireNotNull(context.contentResolver.openInputStream(uri))
            stream.use { input ->
                staged.outputStream().use { copyBounded(input, it, ZIP_COMPRESSED_LIMIT, scope::ensureActive) }
            }
            return ZipFile(staged).use { zip ->
                require(zip.size() <= MAX_ZIP_ENTRIES)
                val names = mutableSetOf<String>()
                val entries = buildMap {
                    for (entry in zip.entries()) {
                        scope.ensureActive()
                        val name = entry.name.removeSuffix("/")
                        require(isBackupPath(name) && names.add(name))
                        if (name.startsWith("listening/") && !entry.isDirectory) {
                            require(name == LISTENING_MANIFEST_ENTRY || ListeningDatabaseKind.entries.any { it.entry == name })
                        }
                        if (!entry.isDirectory) put(name, entry)
                    }
                }
                block(zip, entries)
            }
        } finally {
            staged.delete()
        }
    }

    private fun isBackupPath(path: String): Boolean =
        path.length in 1..512 && path.none { it == '\\' || it == ':' || it == '\u0000' } &&
            path.split('/').none { it.isEmpty() || it == "." || it == ".." }

    private suspend fun extractLyricCache(zip: ZipFile, entries: Map<String, ZipEntry>, directory: File, listeningBytes: Long) {
        val scope = currentCoroutineContext()
        var budget = LYRIC_ZIP_LIMIT - listeningBytes
        for ((name, entry) in entries) {
            if (!name.startsWith("lyric_cache/")) continue
            val target = File(directory, name)
            val limit = minOf(budget, if (name == "lyric_cache/index.json") SETTINGS_JSON_LIMIT else LYRIC_ENTRY_LIMIT)
            require(entry.size in 0..limit)
            check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
            budget -= zip.getInputStream(entry).use { input ->
                target.outputStream().use { copyBounded(input, it, limit, scope::ensureActive) }
            }
        }
        val index = File(directory, "lyric_cache/index.json").takeIf(File::isFile) ?: return
        val keys = JSONObject(index.readText(Charsets.UTF_8)).optJSONObject("entries")?.keys() ?: return
        while (keys.hasNext()) {
            val key = keys.next()
            require(isBackupPath(key) && '/' !in key)
        }
    }

    private fun ZipFile.readText(entry: ZipEntry, limit: Long): String {
        require(entry.size in 0..limit)
        val output = ByteArrayOutputStream(minOf(entry.size, DEFAULT_BUFFER_SIZE.toLong()).toInt())
        getInputStream(entry).use { copyBounded(it, output, limit) }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun copyBounded(input: InputStream, output: OutputStream, limit: Long, checkActive: () -> Unit = {}): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            checkActive()
            val count = input.read(buffer)
            if (count < 0) return total
            total += count
            require(total <= limit) { "Backup entry is too large" }
            output.write(buffer, 0, count)
        }
    }

    private const val SETTINGS_JSON_LIMIT = 16L * 1024L * 1024L
    private const val LYRIC_ENTRY_LIMIT = 8L * 1024L * 1024L
    private const val LYRIC_ZIP_LIMIT = 512L * 1024L * 1024L
    private const val ZIP_COMPRESSED_LIMIT = 512L * 1024L * 1024L
    private const val MAX_ZIP_ENTRIES = 100_000

    private fun wrapValue(value: Any?): JSONObject? {
        return when (value) {
            is Boolean -> JSONObject().put("type", "boolean").put("value", value)
            is Int -> JSONObject().put("type", "int").put("value", value)
            is Long -> JSONObject().put("type", "long").put("value", value)
            is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
            is String -> JSONObject().put("type", "string").put("value", value)
            is Set<*> -> {
                val array = JSONArray()
                value.forEach { item ->
                    if (item is String) array.put(item)
                }
                JSONObject().put("type", "string_set").put("value", array)
            }
            else -> null
        }
    }

    private fun migrateNavigationBarStyle(prefsJson: JSONObject) {
        val legacyValue = prefsJson.remove(AppPreferences.Keys.MIUIX_FLOATING_BOTTOM_BAR_ENABLED)
        if (prefsJson.has(AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE)) return
        val enabled = if (legacyValue is JSONObject) {
            if (legacyValue.optString("type") != "boolean") return
            legacyValue.opt("value") as? Boolean
        } else {
            legacyValue as? Boolean
        } ?: return
        val style = if (enabled) MiuixNavigationBarStyle.FLOATING else MiuixNavigationBarStyle.NORMAL
        prefsJson.put(AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE, wrapValue(style.preferenceValue))
    }

    // Only successfully restored choices can supersede local lines. A switch alone cannot.
    internal fun obsoleteFloatingLineKeys(restored: Map<String, Any?>): Set<String> {
        if (FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE in restored) return emptySet()
        val secondary = restored[FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES]
        if (secondary != null) {
            // Original and None are modern second-line choices, never legacy priorities.
            val mode = FloatingLyricsTextMode.parseSecondary(unwrapStringValue(secondary))
            if (SecondaryTextMode.from(mode?.value) == null) return emptySet()
        } else if (FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE !in restored) {
            return emptySet()
        }
        return floatingLineKeys - restored.keys
    }

    // Validate both the wrapper and its payload before the generic importer can coerce either.
    internal fun validatedFloatingValue(key: String, raw: Any?): Any? {
        val wrapper = raw as? JSONObject
        val value = if (wrapper == null) raw else wrapper.opt("value")
        val type = when (key) {
            FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE -> if (value is JSONArray) "string_set" else "string"
            FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE, FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES,
            FloatingLyricsDisplayConfig.KEY_NEIGHBOR_ALIGNMENT, FloatingLyricsVisibility.RECOVERY -> "string"
            FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE, FloatingLyricsDisplayConfig.KEY_WORD_HIGHLIGHT,
            AppPreferences.Keys.FLOATING_LYRICS_ENABLED, AppPreferences.Keys.FLOATING_FOLLOW_ALBUM_COLOR,
            AppPreferences.Keys.FLOATING_SHOW_ALBUM_ART, AppPreferences.Keys.FLOATING_TEXT_STROKE,
            AppPreferences.Keys.FLOATING_TEXT_BACKGROUND, FloatingLyricsVisibility.KEEP_ON_PAUSE,
            FloatingLyricsVisibility.RESUME_NEXT_TRACK -> "boolean"
            AppPreferences.Keys.FLOATING_TEXT_WEIGHT, AppPreferences.Keys.FLOATING_TEXT_COLOR,
            AppPreferences.Keys.FLOATING_POS_X, AppPreferences.Keys.FLOATING_POS_Y -> "int"
            AppPreferences.Keys.FLOATING_TEXT_SIZE_SP -> "float"
            else -> return raw
        }
        if (wrapper != null && wrapper.opt("type") != type) return null
        return when (type) {
            "boolean" -> value as? Boolean
            "int" -> (value as? Int)?.takeIf { number ->
                key != AppPreferences.Keys.FLOATING_TEXT_WEIGHT || FloatingLyricsTextWeight.entries.any { it.weight == number }
            }
            "float" -> (value as? Number)?.toFloat()?.takeIf { it in FloatingLyricsStyleStore.TEXT_SIZE_RANGE }
            "string" -> (value as? String)?.takeIf { text ->
                when (key) {
                    FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE -> FloatingLyricsDisplayConfig.parseLegacyLines(text) != null
                    FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE -> FloatingLyricsTextMode.parsePrimary(text) != null
                    FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES -> FloatingLyricsTextMode.parseSecondary(text) != null
                    FloatingLyricsDisplayConfig.KEY_NEIGHBOR_ALIGNMENT -> FloatingLyricsNeighborAlignment.entries.any { it.value == text }
                    FloatingLyricsVisibility.RECOVERY -> FloatingLyricsRecovery.entries.any { it.value == text }
                    else -> false
                }
            }
            "string_set" -> {
                val array = value as? JSONArray ?: return null
                val modes = (0 until array.length()).mapTo(mutableSetOf()) { array.opt(it) as? String ?: return null }
                if (FloatingLyricsDisplayConfig.parseLegacyLines(modes) == null) return null
                wrapper ?: JSONObject().put("type", type).put("value", array)
            }
            else -> null
        }
    }

    private fun applyValue(
        editor: android.content.SharedPreferences.Editor,
        key: String,
        rawValue: Any?
    ): Boolean {
        if (key == AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT) {
            val percent = if (rawValue is JSONObject && rawValue.optString("type") == "int") {
                rawValue.opt("value")
            } else rawValue
            if (percent !is Int || percent !in 1..99) return false
            editor.putInt(key, percent)
            return true
        }
        if (key in BackupCategories.FLOATING_LYRICS_LAB_KEYS ||
            key == AppPreferences.Keys.LISTENING_SYNC_ENABLED ||
            key == AppPreferences.Keys.LASTFM_ENABLED ||
            key == AppPreferences.Keys.LISTENBRAINZ_ENABLED
        ) {
            val value = if (rawValue is JSONObject && rawValue.optString("type") == "boolean") {
                rawValue.opt("value")
            } else {
                rawValue
            }
            val enabled = when (value) {
                is Boolean -> value
                is String -> value.lowercase().toBooleanStrictOrNull() ?: return false
                else -> return false
            }
            editor.putBoolean(key, enabled)
            return true
        }
        if (key == AppPreferences.Keys.MIUIX_THEME_PURE_BLACK ||
            key == AppPreferences.Keys.MATERIAL_THEME_PURE_BLACK ||
            key == AppPreferences.Keys.THEME_PURE_BLACK ||
            key == AppPreferences.Keys.THEME_FOLLOW_SYSTEM ||
            key == AppPreferences.Keys.THEME_DARK_MODE ||
            key == AppPreferences.Keys.THEME_DYNAMIC_COLOR ||
            key == AppPreferences.Keys.THEME_CUSTOM_COLOR_GLOBAL_TINT ||
            key == AppPreferences.Keys.MATERIAL_THEME_FOLLOW_SYSTEM ||
            key == AppPreferences.Keys.MATERIAL_THEME_DARK_MODE ||
            key == AppPreferences.Keys.MATERIAL_THEME_DYNAMIC_COLOR ||
            key == AppPreferences.Keys.MATERIAL_THEME_CUSTOM_COLOR_GLOBAL_TINT ||
            key == AppPreferences.Keys.UI_USE_MIUIX ||
            key == AppPreferences.Keys.CARD_BLUR_ENABLED ||
            key in LabFeatureManager.migrationKeys
        ) {
            editor.putBoolean(key, unwrapBooleanValue(rawValue) ?: return false)
            return true
        }
        if (key == AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE) {
            val value = unwrapStringValue(rawValue) ?: return false
            if (MiuixNavigationBarStyle.entries.none { it.preferenceValue == value }) return false
            editor.putString(key, value)
            editor.remove(AppPreferences.Keys.MIUIX_FLOATING_BOTTOM_BAR_ENABLED)
            return true
        }
        if (key == AppPreferences.Keys.MIUIX_MATERIAL_STYLE) {
            val value = unwrapStringValue(rawValue) ?: return false
            if (MiuixMaterialStyle.entries.none { it.preferenceValue == value }) return false
            editor.putString(key, value)
            return true
        }
        if (rawValue is JSONObject && rawValue.has("type")) {
            val type = rawValue.optString("type")
            val value = rawValue.opt("value")
            return when (type) {
                "boolean" -> {
                    editor.putBoolean(key, when (value) {
                        is Boolean -> value
                        null -> false
                        else -> value.toString().toBoolean()
                    })
                    true
                }
                "int" -> {
                    val parsed = when (value) {
                        is Number -> value.toInt()
                        null -> null
                        else -> value.toString().toIntOrNull()
                    } ?: return false
                    editor.putInt(key, parsed)
                    true
                }
                "long" -> {
                    val parsed = when (value) {
                        is Number -> value.toLong()
                        null -> null
                        else -> value.toString().toLongOrNull()
                    } ?: return false
                    editor.putLong(key, parsed)
                    true
                }
                "float" -> {
                    val parsed = when (value) {
                        is Number -> value.toFloat()
                        null -> null
                        else -> value.toString().toFloatOrNull()
                    } ?: return false
                    editor.putFloat(key, parsed)
                    true
                }
                "string" -> {
                    editor.putString(key, if (value == JSONObject.NULL) null else value?.toString())
                    true
                }
                "string_set" -> {
                    val arr = value as? JSONArray ?: return false
                    val set = linkedSetOf<String>()
                    for (i in 0 until arr.length()) {
                        set.add(arr.optString(i, ""))
                    }
                    editor.putStringSet(key, set)
                    true
                }
                else -> false
            }
        }

        return when (rawValue) {
            is Boolean -> {
                editor.putBoolean(key, rawValue)
                true
            }
            is Int -> {
                editor.putInt(key, rawValue)
                true
            }
            is Long -> {
                editor.putLong(key, rawValue)
                true
            }
            is Float -> {
                editor.putFloat(key, rawValue)
                true
            }
            is String -> {
                editor.putString(key, rawValue)
                true
            }
            else -> false
        }
    }

    // ── Parser rule conflict detection & resolution ────────────────────

    /** Return a non-empty parser-rule array only when every entry has a package name. */
    internal fun validatedParserRulesJson(json: String?): String? {
        if (json.isNullOrBlank()) return null
        return try {
            val array = JSONArray(json)
            if (array.length() == 0) return null
            for (index in 0 until array.length()) {
                val rule = array.optJSONObject(index) ?: return null
                if (!rule.has("pkg") || rule.isNull("pkg") || rule.optString("pkg").isBlank()) return null
            }
            json
        } catch (_: Exception) {
            null
        }
    }

    internal fun parserRulesJsonToBackupArray(json: String): JSONArray {
        val source = runCatching { JSONArray(json) }.getOrNull() ?: return JSONArray()
        val result = JSONArray()
        for (i in 0 until source.length()) {
            val rule = source.optJSONObject(i) ?: continue
            val pkg = rule.optString("pkg", rule.optString("package", ""))
            if (pkg.isBlank()) continue

            val backupRule = JSONObject()
                .put("package", pkg)
                .put("name", optDisplayName(rule, pkg))
                .put("enabled", rule.optBoolean("enabled", true))
                .put("car_protocol", rule.optBoolean("usesCarProtocol", rule.optBoolean("car_protocol", true)))
                .put("separator", rule.optString("separator", "-"))
                .put("field_order", rule.optString("fieldOrder", rule.optString("field_order", "ARTIST_TITLE")))
                .put("sources", JSONObject()
                    .put("local_lyrics", rule.optBoolean("useLocalLyrics", false))
                    .put("online_lyrics", rule.optBoolean("useOnlineLyrics", false))
                    .put("smart_selection", rule.optBoolean("useSmartOnlineLyricSelection", true))
                    .put("use_raw_metadata", rule.optBoolean("useRawMetadataForOnlineMatching", false))
                    .put("lastfm_scrobble", rule.optBoolean("useLastFmScrobble", false))
                    .put("listenbrainz_scrobble", rule.optBoolean("useListenBrainzScrobble", false))
                    .apply { (rule.opt("useLocalListening") as? Boolean)?.let { put("local_listening", it) } })
                .put("online_providers", rule.optJSONArray("onlineLyricProviderOrder") ?: JSONArray())
                .put("online_disabled_providers", rule.optJSONArray("onlineLyricDisabledProviders") ?: JSONArray())
                .put("apis", JSONObject()
                    .put("super_lyric", rule.optBoolean("useSuperLyricApi", false))
                    .put("lyric_getter", rule.optBoolean("useLyricGetterApi", false))
                    .put("lyricon", rule.optBoolean("useLyriconApi", false)))
                .put("translations", JSONObject()
                    .put("super_lyric_translation", rule.optBoolean("receiveSuperLyricTranslation", false))
                    .put("super_lyric_romanization", rule.optBoolean("receiveSuperLyricRomanization", false))
                    .put("online_translation", rule.optBoolean("receiveOnlineTranslation", false))
                    .put("online_romanization", rule.optBoolean("receiveOnlineRomanization", false))
                    .put("lyricon_translation", rule.optBoolean("receiveLyriconTranslation", false))
                    .put("lyricon_romanization", rule.optBoolean("receiveLyriconRomanization", false)))
            result.put(backupRule)
        }
        return result
    }

    internal fun backupTemplateFromInternalJson(json: String): JSONObject? {
        val rule = runCatching { JSONObject(json) }.getOrNull() ?: return null
        return JSONObject()
            .put("car_protocol", rule.optBoolean("usesCarProtocol", true))
            .put("separator", rule.optString("separator", "-"))
            .put("field_order", rule.optString("fieldOrder", "ARTIST_TITLE"))
            .put("sources", JSONObject()
                .put("local_lyrics", rule.optBoolean("useLocalLyrics", false))
                .put("online_lyrics", rule.optBoolean("useOnlineLyrics", false))
                .put("smart_selection", rule.optBoolean("useSmartOnlineLyricSelection", true))
                .put("use_raw_metadata", rule.optBoolean("useRawMetadataForOnlineMatching", false))
                .put("lastfm_scrobble", rule.optBoolean("useLastFmScrobble", false))
                .put("listenbrainz_scrobble", rule.optBoolean("useListenBrainzScrobble", false))
                .apply { (rule.opt("useLocalListening") as? Boolean)?.let { put("local_listening", it) } })
            .put("online_providers", rule.optJSONArray("onlineLyricProviderOrder") ?: JSONArray())
            .put("online_disabled_providers", rule.optJSONArray("onlineLyricDisabledProviders") ?: JSONArray())
            .put("apis", JSONObject()
                .put("super_lyric", rule.optBoolean("useSuperLyricApi", false))
                .put("lyric_getter", rule.optBoolean("useLyricGetterApi", false))
                .put("lyricon", rule.optBoolean("useLyriconApi", false)))
            .put("translations", JSONObject()
                .put("super_lyric_translation", rule.optBoolean("receiveSuperLyricTranslation", false))
                .put("super_lyric_romanization", rule.optBoolean("receiveSuperLyricRomanization", false))
                .put("online_translation", rule.optBoolean("receiveOnlineTranslation", false))
                .put("online_romanization", rule.optBoolean("receiveOnlineRomanization", false))
                .put("lyricon_translation", rule.optBoolean("receiveLyriconTranslation", false))
                .put("lyricon_romanization", rule.optBoolean("receiveLyriconRomanization", false)))
    }

    internal fun backupTemplateToInternalJson(template: JSONObject): String {
        val sources = template.optJSONObject("sources") ?: JSONObject()
        val apis = template.optJSONObject("apis") ?: JSONObject()
        val translations = template.optJSONObject("translations") ?: JSONObject()
        val providers = template.optJSONArray("online_providers")
            ?: template.optJSONArray("onlineLyricProviderOrder")
            ?: JSONArray()
        val disabledProviders = template.optJSONArray("online_disabled_providers")
            ?: template.optJSONArray("onlineLyricDisabledProviders")
            ?: JSONArray()

        return JSONObject()
            .put("pkg", "__parser_rule_template__")
            .put("name", JSONObject.NULL)
            .put("enabled", true)
            .put("usesCarProtocol", template.optBoolean("car_protocol", template.optBoolean("usesCarProtocol", true)))
            .put("separator", template.optString("separator", "-"))
            .put("fieldOrder", template.optString("field_order", template.optString("fieldOrder", "ARTIST_TITLE")))
            .put("useOnlineLyrics", sources.optBoolean("online_lyrics", template.optBoolean("useOnlineLyrics", false)))
            .put("useSmartOnlineLyricSelection", sources.optBoolean("smart_selection", template.optBoolean("useSmartOnlineLyricSelection", true)))
            .put("useRawMetadataForOnlineMatching", sources.optBoolean("use_raw_metadata", template.optBoolean("useRawMetadataForOnlineMatching", false)))
            .put("useLastFmScrobble", sources.optBoolean("lastfm_scrobble", template.optBoolean("useLastFmScrobble", false)))
            .put("useListenBrainzScrobble", sources.optBoolean("listenbrainz_scrobble", template.optBoolean("useListenBrainzScrobble", false)))
            .apply {
                ((sources.opt("local_listening") ?: template.opt("useLocalListening")) as? Boolean)
                    ?.let { put("useLocalListening", it) }
            }
            .put("receiveOnlineTranslation", translations.optBoolean("online_translation", template.optBoolean("receiveOnlineTranslation", false)))
            .put("receiveOnlineRomanization", translations.optBoolean("online_romanization", template.optBoolean("receiveOnlineRomanization", false)))
            .put("onlineLyricProviderOrder", providers)
            .put("onlineLyricDisabledProviders", disabledProviders)
            .put("useSuperLyricApi", apis.optBoolean("super_lyric", template.optBoolean("useSuperLyricApi", false)))
            .put("useLyricGetterApi", apis.optBoolean("lyric_getter", template.optBoolean("useLyricGetterApi", false)))
            .put("useLyriconApi", apis.optBoolean("lyricon", template.optBoolean("useLyriconApi", false)))
            .put("receiveLyriconTranslation", translations.optBoolean("lyricon_translation", template.optBoolean("receiveLyriconTranslation", false)))
            .put("receiveSuperLyricTranslation", translations.optBoolean("super_lyric_translation", template.optBoolean("receiveSuperLyricTranslation", false)))
            .put("receiveSuperLyricRomanization", translations.optBoolean("super_lyric_romanization", template.optBoolean("receiveSuperLyricRomanization", false)))
            .put("receiveLyriconRomanization", translations.optBoolean("lyricon_romanization", template.optBoolean("receiveLyriconRomanization", false)))
            .put("useLocalLyrics", sources.optBoolean("local_lyrics", template.optBoolean("useLocalLyrics", false)))
            .toString()
    }

    internal fun parserRulesJsonFromBackupValue(rawValue: Any?): String? {
        return when (rawValue) {
            is JSONArray -> backupParserArrayToParserRulesJson(rawValue)
            is JSONObject -> {
                if (rawValue.has("type")) {
                    unwrapStringValue(rawValue)
                } else {
                    backupParserArrayToParserRulesJson(JSONArray().put(rawValue))
                }
            }
            is String -> rawValue.takeIf { it.isNotEmpty() }
            else -> null
        }
    }

    internal fun backupParserArrayToParserRulesJson(array: JSONArray): String {
        val result = JSONArray()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val pkg = obj.optString("package", obj.optString("pkg", ""))
            if (pkg.isBlank()) continue

            val sources = obj.optJSONObject("sources") ?: JSONObject()
            val apis = obj.optJSONObject("apis") ?: JSONObject()
            val translations = obj.optJSONObject("translations") ?: JSONObject()
            val providers = obj.optJSONArray("online_providers")
                ?: obj.optJSONArray("onlineLyricProviderOrder")
                ?: JSONArray()
            val disabledProviders = obj.optJSONArray("online_disabled_providers")
                ?: obj.optJSONArray("onlineLyricDisabledProviders")
                ?: JSONArray()

            result.put(JSONObject()
                .put("pkg", pkg)
                .put("name", optDisplayName(obj, pkg))
                .put("enabled", obj.optBoolean("enabled", true))
                .put("usesCarProtocol", obj.optBoolean("car_protocol", obj.optBoolean("usesCarProtocol", true)))
                .put("separator", obj.optString("separator", "-"))
                .put("fieldOrder", obj.optString("field_order", obj.optString("fieldOrder", "ARTIST_TITLE")))
                .put("useOnlineLyrics", sources.optBoolean("online_lyrics", obj.optBoolean("useOnlineLyrics", false)))
                .put("useSmartOnlineLyricSelection", sources.optBoolean("smart_selection", obj.optBoolean("useSmartOnlineLyricSelection", true)))
                .put("useRawMetadataForOnlineMatching", sources.optBoolean("use_raw_metadata", obj.optBoolean("useRawMetadataForOnlineMatching", false)))
                .put("useLastFmScrobble", sources.optBoolean("lastfm_scrobble", obj.optBoolean("useLastFmScrobble", false)))
                .put("useListenBrainzScrobble", sources.optBoolean("listenbrainz_scrobble", obj.optBoolean("useListenBrainzScrobble", false)))
                .apply {
                    ((sources.opt("local_listening") ?: obj.opt("useLocalListening")) as? Boolean)
                        ?.let { put("useLocalListening", it) }
                }
                .put("receiveOnlineTranslation", translations.optBoolean("online_translation", obj.optBoolean("receiveOnlineTranslation", false)))
                .put("receiveOnlineRomanization", translations.optBoolean("online_romanization", obj.optBoolean("receiveOnlineRomanization", false)))
                .put("onlineLyricProviderOrder", providers)
                .put("onlineLyricDisabledProviders", disabledProviders)
                .put("useSuperLyricApi", apis.optBoolean("super_lyric", obj.optBoolean("useSuperLyricApi", false)))
                .put("useLyricGetterApi", apis.optBoolean("lyric_getter", obj.optBoolean("useLyricGetterApi", false)))
                .put("useLyriconApi", apis.optBoolean("lyricon", obj.optBoolean("useLyriconApi", false)))
                .put("receiveLyriconTranslation", translations.optBoolean("lyricon_translation", obj.optBoolean("receiveLyriconTranslation", false)))
                .put("receiveSuperLyricTranslation", translations.optBoolean("super_lyric_translation", obj.optBoolean("receiveSuperLyricTranslation", false)))
                .put("receiveSuperLyricRomanization", translations.optBoolean("super_lyric_romanization", obj.optBoolean("receiveSuperLyricRomanization", false)))
                .put("receiveLyriconRomanization", translations.optBoolean("lyricon_romanization", obj.optBoolean("receiveLyriconRomanization", false)))
                .put("useLocalLyrics", sources.optBoolean("local_lyrics", obj.optBoolean("useLocalLyrics", false))))
        }
        return result.toString()
    }

    private fun countParserRules(json: String?): Int {
        if (json.isNullOrEmpty()) return 0
        return runCatching { JSONArray(json).length() }.getOrDefault(0)
    }

    private fun templatePreservingAuthorization(previous: String?, incoming: JSONObject): String {
        preserveLocalListeningPermission(incoming, previous?.let { runCatching { JSONObject(it) }.getOrNull() })
        return incoming.toString()
    }

    private fun optDisplayName(obj: JSONObject, fallback: String): String {
        return obj.optString("name", fallback)
            .takeUnless { it.isBlank() || it == "null" }
            ?: fallback
    }

    internal fun unwrapBooleanValue(rawValue: Any?): Boolean? {
        if (rawValue !is JSONObject) return rawValue as? Boolean
        if (rawValue.opt("type") != "boolean") return null
        return rawValue.opt("value") as? Boolean
    }

    /**
     * Unwrap a type-wrapped value (e.g. {"type":"string","value":"..."}) to its raw string.
     */
    internal fun unwrapStringValue(rawValue: Any?): String? {
        if (rawValue is JSONObject && rawValue.has("type")) {
            val type = rawValue.optString("type")
            val value = rawValue.opt("value")
            return when (type) {
                "string" -> (value as? String)?.takeIf { it.isNotEmpty() }
                else -> null
            }
        }
        return (rawValue as? String)?.takeIf { it.isNotEmpty() }
    }

    /**
     * Check if the imported parser_rules_json contains apps that already exist.
     * Returns list of conflicting package names with display names.
     */
    private fun checkParserConflicts(context: Context, importedJson: String): List<ParserConflict> {
        val prefs = AppPreferences.of(context)
        return try {
            val existing = prefs.getString(PREF_PARSER_RULES, null)?.let(::JSONArray)
                ?: ParserRuleHelper.builtInRulesJson()
            val imported = JSONArray(importedJson)
            val existingPkgs = (0 until existing.length()).mapNotNull {
                existing.getJSONObject(it).optString("pkg", "").takeIf { pkg -> pkg.isNotEmpty() }
            }.toSet()
            val conflicts = mutableListOf<ParserConflict>()
            for (i in 0 until imported.length()) {
                val obj = imported.getJSONObject(i)
                val pkg = obj.optString("pkg", "")
                if (pkg.isNotEmpty() && pkg in existingPkgs) {
                    val name = if (obj.has("name") && !obj.isNull("name")) obj.getString("name") else pkg
                    conflicts.add(ParserConflict(packageName = pkg, displayName = name))
                }
            }
            conflicts
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Resolve parser rule conflicts after user choice.
     * @param keepExistingPkgs set of package names to keep existing (rest are replaced with imported).
     */
    fun resolveParserConflicts(
        context: Context,
        importedJson: String,
        keepExistingPkgs: Set<String>
    ) {
        BackupCategories.mergeParserRulesJson(context, importedJson, keepExistingPkgs)
    }
}
