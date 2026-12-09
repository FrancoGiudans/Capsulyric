package com.example.islandlyrics.feature.lastfm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.integration.scrobble.ListeningHistoryScope
import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.StoredFootprint
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException

private const val FOOTPRINT_DAY_PAGE_SIZE = 10

@Composable
internal fun FootprintDayDetails(
    sync: ListeningSyncSettingsState,
    source: ListeningHistoryScope,
    history: StoredFootprint,
    date: LocalDate,
    titleStyle: TextStyle,
    detailStyle: TextStyle,
    action: @Composable (label: String, enabled: Boolean, onClick: () -> Unit) -> Unit,
) {
    val count = history.stats.daily[date] ?: 0L
    if (count == 0L) {
        BasicText(stringResource(R.string.footprint_day_empty), style = detailStyle)
        return
    }

    val calendar = history.stats.calendar
    val pageCount = (count - 1) / FOOTPRINT_DAY_PAGE_SIZE + 1
    var requestedPage by rememberSaveable(source, date.toEpochDay(), calendar.zone.id) { mutableLongStateOf(1L) }
    val page = requestedPage.coerceIn(1L, pageCount)
    var retry by remember(source, date, page) { mutableIntStateOf(0) }
    var records by remember(sync, source, calendar.zone, date) { mutableStateOf<List<ListeningRecord>?>(null) }
    var loadFailed by remember(sync, source, calendar, date, history.revision, page, retry) {
        mutableStateOf(false)
    }
    LaunchedEffect(sync, source, calendar, date, history.revision, page, retry) {
        try {
            val loadedRecords = sync.loadFootprintDay(
                source, calendar, date, (page - 1) * FOOTPRINT_DAY_PAGE_SIZE, FOOTPRINT_DAY_PAGE_SIZE,
            )
            if (loadedRecords == null) {
                loadFailed = true
            } else {
                records = loadedRecords
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
        }
    }

    val dayRecords = records
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val rowHeight = remember(measurer, density, titleStyle, detailStyle) {
        val title = measurer.measure("Ag", style = titleStyle, maxLines = 1).size.height
        val detail = measurer.measure("Ag", style = detailStyle, maxLines = 1).size.height
        with(density) { (title + detail).toDp() }
    }
    val slots = count.coerceAtMost(FOOTPRINT_DAY_PAGE_SIZE.toLong()).toInt()
    val spacing = 8.dp
    // Keep the card and its pager in place while loading and on a partially filled last page.
    val recordsHeight = (rowHeight * slots + spacing * (slots - 1)).coerceAtLeast(48.dp)
    Box(Modifier.fillMaxWidth().height(recordsHeight)) {
        when {
            loadFailed -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BasicText(stringResource(R.string.footprint_day_load_failed), Modifier.weight(1f), style = detailStyle)
                    action(stringResource(R.string.history_transfer_retry), true) { retry++ }
                }
            }
            dayRecords == null -> BasicText(stringResource(R.string.listening_sync_loading_data), style = detailStyle)
            dayRecords.isEmpty() -> BasicText(stringResource(R.string.footprint_day_empty), style = detailStyle)
            else -> Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                for (record in dayRecords.take(slots)) {
                    val time = Instant.ofEpochSecond(record.listenedAt).atZone(calendar.zone).format(timeFormat)
                    Row(Modifier.fillMaxWidth().height(rowHeight), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            BasicText(record.track.title, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicText(record.track.artist, style = detailStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BasicText(time, style = detailStyle, maxLines = 1)
                    }
                }
            }
        }
    }
    if (pageCount > 1) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            action(stringResource(R.string.listening_sync_history_previous), page > 1) {
                requestedPage = (requestedPage.coerceAtMost(pageCount) - 1).coerceAtLeast(1L)
            }
            BasicText(stringResource(R.string.listening_sync_history_page_total,
                listeningCount(page), listeningCount(pageCount)), style = detailStyle, maxLines = 1)
            action(stringResource(R.string.listening_sync_history_next), page < pageCount) {
                requestedPage = (requestedPage.coerceAtLeast(1L) + 1).coerceAtMost(pageCount)
            }
        }
    }
}
