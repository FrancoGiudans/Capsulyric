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

package com.example.islandlyrics.feature.cache

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.islandlyrics.R
import com.example.islandlyrics.core.cache.AppImageCacheManager
import com.example.islandlyrics.lyrics.export.LyricExporter
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.feature.lyric.toUserMessage
import com.example.islandlyrics.integration.scrobble.ListeningCoverStats
import com.example.islandlyrics.integration.scrobble.ListeningCoverStore
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CacheManagementViewModel(application: Application) : AndroidViewModel(application) {

    private val lyricCacheStore = OnlineLyricCacheStore(application)
    private val listeningCovers = ListeningCoverStore.of(application)

    private val _lyricStats = MutableLiveData(OnlineLyricCacheStore.LyricCacheStats())
    val lyricStats: LiveData<OnlineLyricCacheStore.LyricCacheStats> = _lyricStats

    private val _lyricEntries = MutableLiveData<List<OnlineLyricCacheStore.LyricCacheEntrySummary>>(emptyList())
    val lyricEntries: LiveData<List<OnlineLyricCacheStore.LyricCacheEntrySummary>> = _lyricEntries

    private val _lyricCacheClearVersion = MutableLiveData(0)
    val lyricCacheClearVersion: LiveData<Int> = _lyricCacheClearVersion

    private val _imageStats = MutableLiveData(AppImageCacheManager.ImageCacheStats())
    val imageStats: LiveData<AppImageCacheManager.ImageCacheStats> = _imageStats
    private val _coverStats = MutableLiveData(ListeningCoverStats())
    internal val coverStats: LiveData<ListeningCoverStats> = _coverStats

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    private val _statusMessage = MutableLiveData<String?>(null)
    val statusMessage: LiveData<String?> = _statusMessage

    private val _selectedIds = MutableLiveData<Set<String>>(emptySet())
    val selectedIds: LiveData<Set<String>> = _selectedIds

    private val _isSelectionMode = MutableLiveData(false)
    val isSelectionMode: LiveData<Boolean> = _isSelectionMode

    private fun s(id: Int, vararg args: Any): String = getApplication<Application>().getString(id, *args)

    init {
        refresh()
        viewModelScope.launch {
            listeningCovers.revision.drop(1).collect {
                _coverStats.value = withContext(Dispatchers.IO) { listeningCovers.statistics() }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _busy.value = true
            refreshCacheState()
            _busy.value = false
        }
    }

    private suspend fun refreshCacheState() {
        val (lyricStats, lyricEntries, imageStats) = withContext(Dispatchers.IO) {
            Triple(
                lyricCacheStore.getLyricCacheStats(),
                lyricCacheStore.getLyricCacheSummaries(),
                AppImageCacheManager.getStats(getApplication())
            )
        }
        _lyricStats.value = lyricStats
        _lyricEntries.value = lyricEntries
        _imageStats.value = imageStats
        _coverStats.value = withContext(Dispatchers.IO) { listeningCovers.statistics() }
    }

    fun enterSelectionMode(firstId: String) {
        _isSelectionMode.value = true
        _selectedIds.value = setOf(firstId)
    }

    fun exitSelectionMode() {
        _isSelectionMode.value = false
        _selectedIds.value = emptySet()
    }

    fun toggleSelection(id: String) {
        val current = _selectedIds.value.orEmpty().toMutableSet()
        if (current.contains(id)) current.remove(id) else current.add(id)
        _selectedIds.value = current
        if (current.isEmpty()) exitSelectionMode()
    }

    fun selectAll(visibleIds: Set<String>) {
        _selectedIds.value = visibleIds
    }

    suspend fun getEntryDetail(entryId: String): OnlineLyricCacheStore.LyricCacheDetail? {
        return withContext(Dispatchers.IO) {
            lyricCacheStore.getLyricCacheDetail(entryId)
        }
    }

    fun exportEntry(entryId: String) {
        viewModelScope.launch {
            val exportData = withContext(Dispatchers.IO) { lyricCacheStore.getEntryExportData(entryId) }
            if (exportData == null) {
                _statusMessage.value = s(R.string.export_lyric_no_lyrics)
                return@launch
            }
            val result = LyricExporter.exportCacheEntry(
                context = getApplication(),
                title = exportData.title,
                artist = exportData.artist,
                lines = exportData.lines,
                customMatch = exportData.matchOverride?.let {
                    exportData.queryTitle.ifBlank { exportData.title } to
                        exportData.queryArtist.ifBlank { exportData.artist }
                }
            )
            _statusMessage.value = result.toUserMessage(getApplication())
        }
    }

    fun exportSelected() {
        val ids = _selectedIds.value.orEmpty()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            var successCount = 0
            var firstFailure: LyricExporter.ExportResult? = null
            for (id in ids) {
                val exportData = withContext(Dispatchers.IO) { lyricCacheStore.getEntryExportData(id) } ?: continue
                val result = LyricExporter.exportCacheEntry(
                    context = getApplication(),
                    title = exportData.title,
                    artist = exportData.artist,
                    lines = exportData.lines,
                    customMatch = exportData.matchOverride?.let {
                        exportData.queryTitle.ifBlank { exportData.title } to
                        exportData.queryArtist.ifBlank { exportData.artist }
                    }
                )
                if (result.success) {
                    successCount++
                } else if (firstFailure == null) {
                    firstFailure = result
                }
            }
            _statusMessage.value = if (successCount == 0 && firstFailure != null) {
                firstFailure.toUserMessage(getApplication())
            } else {
                s(R.string.cache_management_export_batch_result, successCount, ids.size)
            }
            _busy.value = false
            exitSelectionMode()
        }
    }

    fun deleteSelected() {
        val ids = _selectedIds.value.orEmpty()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            withContext(Dispatchers.IO) {
                for (id in ids) {
                    lyricCacheStore.deleteLyricEntry(id)
                }
            }
            _statusMessage.value = s(R.string.cache_management_delete_batch_result, ids.size)
            exitSelectionMode()
            refresh()
        }
    }

    fun deleteLyricEntry(entryId: String) {
        viewModelScope.launch {
            _busy.value = true
            withContext(Dispatchers.IO) {
                lyricCacheStore.deleteLyricEntry(entryId)
            }
            _statusMessage.value = s(R.string.cache_management_status_deleted)
            refresh()
        }
    }

    fun clearLyricCache() = clearCaches(includeImages = false)

    fun clearImageCache() {
        viewModelScope.launch {
            _busy.value = true
            withContext(Dispatchers.IO) {
                AppImageCacheManager.clear(getApplication())
            }
            _statusMessage.value = s(R.string.cache_management_status_images_cleared)
            refresh()
        }
    }

    fun clearAllCaches() = clearCaches(includeImages = true)

    internal fun clearListeningCovers() {
        viewModelScope.launch {
            _busy.value = true
            try {
                val cleared = withContext(Dispatchers.IO) { runCatching { listeningCovers.clear() }.isSuccess }
                _coverStats.value = withContext(Dispatchers.IO) { listeningCovers.statistics() }
                _statusMessage.value = s(if (cleared) R.string.listening_covers_cleared else R.string.listening_covers_clear_failed)
            } finally {
                _busy.value = false
            }
        }
    }

    private fun clearCaches(includeImages: Boolean) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val coversCleared = withContext(Dispatchers.IO) {
                    lyricCacheStore.clearLyricCache()
                    if (includeImages) {
                        AppImageCacheManager.clear(getApplication())
                        runCatching { listeningCovers.clear() }.isSuccess
                    } else true
                }
                refreshCacheState()
                exitSelectionMode()
                _lyricCacheClearVersion.value = (_lyricCacheClearVersion.value ?: 0) + 1
                _statusMessage.value = s(
                    if (!coversCleared) R.string.listening_covers_clear_failed
                    else if (includeImages) R.string.cache_management_status_all_cleared
                    else R.string.cache_management_status_lyrics_cleared
                )
            } finally {
                _busy.value = false
            }
        }
    }

    fun clearAllAppData() {
        val am = getApplication<Application>().getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.clearApplicationUserData()
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }
}
