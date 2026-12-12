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

package com.example.islandlyrics.feature.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.SettingsBackupManager
import com.example.islandlyrics.core.settings.SettingsBackupManager.ImportProgress
import com.example.islandlyrics.core.settings.SettingsBackupManager.ImportResult
import com.example.islandlyrics.core.settings.SettingsBackupManager.ImportStage
import com.example.islandlyrics.core.settings.SettingsBackupManager.PreviewResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

internal fun createExportSelection(context: Context): BackupCategorySelection {
    val publicCategories = BackupCategories.ALL_CATEGORIES.map { category ->
        if (category.id == "parser_rules") {
            category.copy(subGroups = BackupCategories.parserAppSubGroups(context))
        } else category
    }
    val categories = publicCategories + BackupCategories.LOCAL_LISTENING +
        listOfNotNull(SettingsBackupManager.sensitiveExportCategory(context))
    val defaults = publicCategories.flatMap { category ->
        if (category.subGroups.isEmpty()) listOf(category.id) else category.subGroups.map { it.id }
    }.toSet()
    return BackupCategorySelection(categories, defaults)
}

internal class BackupCategorySelection(
    val categories: List<BackupCategories.Category>,
    initialSelected: Set<String>,
) {
    private val selectable = categories.flatMap(::leaves).toSet()
    private val bulk = selectable - BackupCategories.LISTENING_LEAVES
    var selected by mutableStateOf(initialSelected.intersect(selectable))
        private set

    val totalCount get() = selectable.size
    val allBulkSelected get() = bulk.isNotEmpty() && selected.containsAll(bulk)
    val anyBulkSelected get() = selected.any { it in bulk }
    val hasListening get() = selected.any { it in BackupCategories.LISTENING_LEAVES }

    fun toggleAll() {
        selected = if (allBulkSelected) emptySet() else selected + bulk
    }

    fun setLeaf(id: String, checked: Boolean) {
        if (id in selectable) selected = if (checked) selected + id else selected - id
    }

    fun all(category: BackupCategories.Category): Boolean {
        val leaves = leaves(category)
        return leaves.isNotEmpty() && selected.containsAll(leaves)
    }

    fun any(category: BackupCategories.Category) = leaves(category).any { it in selected }

    fun setCategory(category: BackupCategories.Category, checked: Boolean) {
        val leaves = leaves(category)
        selected = if (checked) selected + leaves else selected - leaves.toSet()
    }

    private fun leaves(category: BackupCategories.Category): List<String> =
        if (category.subGroups.isEmpty()) listOf(category.id)
        else category.subGroups.filterNot { it.requiresUpgrade }.map { it.id }
}

internal fun SettingsBackupManager.ListeningImportError.messageRes(): Int = when (this) {
    SettingsBackupManager.ListeningImportError.INVALID_DATABASE -> R.string.backup_listening_invalid
    SettingsBackupManager.ListeningImportError.REQUIRES_UPGRADE -> R.string.backup_listening_upgrade
    SettingsBackupManager.ListeningImportError.HISTORY_RESTORE -> R.string.backup_listening_history_failed
    SettingsBackupManager.ListeningImportError.COVER_RESTORE -> R.string.backup_listening_covers_failed
}

internal fun ImportResult.listeningMessages(context: Context): List<String> = buildList {
    listeningHistoryCount?.let { add(context.getString(R.string.backup_listening_history_restored, it)) }
    listeningCoverCount?.let { add(context.getString(R.string.backup_listening_covers_restored, it)) }
    listeningErrors.forEach { add(context.getString(it.messageRes())) }
}

internal fun SettingsBackupManager.ExportResult.listeningMessages(context: Context): List<String> = buildList {
    listeningHistoryCount?.let { add(context.getString(R.string.backup_listening_history_exported, it)) }
    listeningCoverCount?.let { add(context.getString(R.string.backup_listening_covers_exported, it)) }
}

/** The two user-visible operations that can report backup progress. */
enum class BackupImportOperation {
    PREVIEW,
    IMPORT,
}

/** State shared by the Material and Miuix backup surfaces. */
data class BackupImportStatus(
    val operation: BackupImportOperation,
    val isZip: Boolean,
    val selectedLeafIds: Set<String> = emptySet(),
    val selectedSensitiveItemIds: Set<String> = emptySet(),
    val progress: ImportProgress,
    val migratedListening: Boolean = false,
)

/** Shared progress/lifecycle façade around [SettingsBackupManager]. */
class BackupImportCoordinator(context: Context) {
    private val appContext = context.applicationContext

    var status by mutableStateOf<BackupImportStatus?>(null)
        private set

    val isBusy: Boolean
        get() = status != null

    suspend fun preview(uri: Uri): PreviewResult {
        return runOperation(
            operation = BackupImportOperation.PREVIEW,
            isZip = false,
        ) { onProgress ->
            SettingsBackupManager.previewImportFile(appContext, uri, onProgress)
        }
    }

    suspend fun importSelected(
        uri: Uri,
        preview: PreviewResult,
        selectedLeafIds: Set<String>,
        selectedSensitiveItemIds: Set<String> = emptySet(),
        sensitivePassword: CharArray? = null,
        parserImportMode: SettingsBackupManager.ParserImportMode = SettingsBackupManager.ParserImportMode.Merge,
        listeningImportMode: SettingsBackupManager.ListeningImportMode = SettingsBackupManager.ListeningImportMode.Merge,
    ): ImportResult {
        return runOperation(
            operation = BackupImportOperation.IMPORT,
            isZip = preview.isZip,
            selectedLeafIds = selectedLeafIds,
            selectedSensitiveItemIds = selectedSensitiveItemIds,
        ) { onProgress ->
            if (preview.isZip) {
                SettingsBackupManager.importFromZip(
                    appContext,
                    uri,
                    selectedLeafIds,
                    selectedSensitiveItemIds,
                    sensitivePassword,
                    onProgress,
                    parserImportMode,
                    listeningImportMode,
                )
            } else {
                SettingsBackupManager.importSelected(
                    appContext,
                    uri,
                    selectedLeafIds,
                    onProgress,
                    parserImportMode,
                )
            }
        }
    }

    private suspend fun <T> runOperation(
        operation: BackupImportOperation,
        isZip: Boolean,
        selectedLeafIds: Set<String> = emptySet(),
        selectedSensitiveItemIds: Set<String> = emptySet(),
        block: suspend (suspend (ImportProgress) -> Unit) -> T,
    ): T {
        var archiveDetected = isZip
        var migratedListening = false
        publishStatus(
            BackupImportStatus(
                operation = operation,
                isZip = archiveDetected,
                selectedLeafIds = selectedLeafIds,
                selectedSensitiveItemIds = selectedSensitiveItemIds,
                progress = ImportProgress(ImportStage.READING_BACKUP),
            )
        )

        val onProgress: suspend (ImportProgress) -> Unit = { progress ->
            if (progress.stage == ImportStage.EXTRACTING_ARCHIVE) {
                archiveDetected = true
            }
            if (progress.stage == ImportStage.MIGRATING_LISTENING_DATABASES) migratedListening = true
            publishStatus(
                BackupImportStatus(
                    operation = operation,
                    isZip = archiveDetected,
                    selectedLeafIds = selectedLeafIds,
                    selectedSensitiveItemIds = selectedSensitiveItemIds,
                    progress = progress,
                    migratedListening = migratedListening,
                )
            )
        }

        return try {
            block(onProgress)
        } finally {
            withContext(NonCancellable) { publishStatus(null) }
        }
    }

    private suspend fun publishStatus(value: BackupImportStatus?) {
        withContext(Dispatchers.Main.immediate) {
            status = value
        }
    }
}

/** Keep the progress timeline in one place for both theme-specific dialogs. */
fun BackupImportStatus.visibleStages(): List<ImportStage> {
    return buildList {
        add(ImportStage.READING_BACKUP)
        if (operation == BackupImportOperation.PREVIEW) {
            if (progress.stage == ImportStage.EXTRACTING_ARCHIVE) {
                add(ImportStage.EXTRACTING_ARCHIVE)
            }
            return@buildList
        }

        if (
            selectedSensitiveItemIds.isNotEmpty() ||
                progress.stage == ImportStage.VERIFYING_SENSITIVE_DATA
        ) {
            add(ImportStage.VERIFYING_SENSITIVE_DATA)
        }
        if (isZip || progress.stage == ImportStage.EXTRACTING_ARCHIVE) {
            add(ImportStage.EXTRACTING_ARCHIVE)
        }
        if (selectedLeafIds.any { it in BackupCategories.LISTENING_LEAVES }) {
            add(ImportStage.VERIFYING_LISTENING_DATABASES)
            if (migratedListening) add(ImportStage.MIGRATING_LISTENING_DATABASES)
        }
        add(ImportStage.IMPORTING_SETTINGS)
        if (
            selectedLeafIds.any { it.startsWith("parser_") } ||
                progress.stage == ImportStage.IMPORTING_PARSER_RULES
        ) {
            add(ImportStage.IMPORTING_PARSER_RULES)
        }
        if (
            selectedLeafIds.contains("lyric_cache") ||
                progress.stage == ImportStage.IMPORTING_LYRIC_CACHE
        ) {
            add(ImportStage.IMPORTING_LYRIC_CACHE)
        }
        if (
            selectedSensitiveItemIds.isNotEmpty() ||
                progress.stage == ImportStage.RESTORING_SENSITIVE_DATA
        ) {
            add(ImportStage.RESTORING_SENSITIVE_DATA)
        }
        if (BackupCategories.LISTENING_HISTORY_LEAF_ID in selectedLeafIds) add(ImportStage.RESTORING_LISTENING_HISTORY)
        if (BackupCategories.LISTENING_COVERS_LEAF_ID in selectedLeafIds) add(ImportStage.RESTORING_LISTENING_COVERS)
    }
}
