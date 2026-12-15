package com.example.islandlyrics.feature.lastfm.material

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.lastfm.FootprintColors
import com.example.islandlyrics.feature.lastfm.FootprintDayDetails
import com.example.islandlyrics.feature.lastfm.FootprintDots
import com.example.islandlyrics.feature.lastfm.FootprintHeatGrid
import com.example.islandlyrics.feature.lastfm.FootprintHourBars
import com.example.islandlyrics.feature.lastfm.FootprintRegionBar
import com.example.islandlyrics.feature.lastfm.ListeningCardHorizontalPadding
import com.example.islandlyrics.feature.lastfm.ListeningSectionTopSpacing
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.footprintDate
import com.example.islandlyrics.feature.lastfm.footprintDateTime
import com.example.islandlyrics.feature.lastfm.footprintDaySummary
import com.example.islandlyrics.feature.lastfm.footprintFailureText
import com.example.islandlyrics.feature.lastfm.footprintHour
import com.example.islandlyrics.feature.lastfm.footprintMapPeriod
import com.example.islandlyrics.feature.lastfm.footprintNumber
import com.example.islandlyrics.feature.lastfm.footprintRegionSlices
import com.example.islandlyrics.feature.lastfm.footprintWeekday
import com.example.islandlyrics.feature.lastfm.label
import com.example.islandlyrics.feature.lastfm.listeningCount
import com.example.islandlyrics.integration.scrobble.FootprintActivity
import com.example.islandlyrics.integration.scrobble.FootprintRange
import com.example.islandlyrics.integration.scrobble.FootprintRegionState
import com.example.islandlyrics.integration.scrobble.FootprintStats
import com.example.islandlyrics.integration.scrobble.ListeningFootprint
import com.example.islandlyrics.integration.scrobble.ListeningHistoryScope
import com.example.islandlyrics.integration.scrobble.StoredFootprint
import java.time.LocalDate

internal fun LazyListScope.MaterialListeningFootprint(
    sync: ListeningSyncSettingsState,
    footprint: ListeningFootprint,
    now: Long,
) {
    val source = footprint.historyScope ?: return
    if (sync.showDeviceFootprintEmpty) {
        item(key = "device-footprint-empty") { MaterialDeviceFootprintEmpty(sync) }
        return
    }
    val history = footprint.history
    val reconfirm = footprint.needsHistoryConfirmation
    if (sync.platform.requiresAccount && (sync.historyOffline || footprint.phase != null ||
        !reconfirm && (footprint.failure != null || footprint.pending?.paused == true))
    ) item(key = "footprint-status") { MaterialFootprintStatus(sync, footprint, now) }

    if (sync.platform.requiresAccount && footprint.phase == null && (reconfirm || history?.revision == null)) item(key = "footprint-intro") {
        MaterialFootprintCard {
            val title = if (reconfirm) R.string.footprint_reconfirm else R.string.footprint_intro
            val body = when {
                reconfirm -> R.string.footprint_reconfirm_body
                history == null -> R.string.footprint_intro_body
                else -> R.string.listening_sync_history_upgrade
            }
            val action = if (!reconfirm && footprint.pending != null) R.string.footprint_resume
                else R.string.listening_sync_history_allow
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { sync.startFootprint() }, enabled = !sync.busy) {
                Text(stringResource(action))
            }
        }
    }
    if (history == null) return

    val stats = history.stats
    if (stats.total == 0L) {
        item(key = "footprint-empty") {
            MaterialFootprintCard {
                Text(stringResource(R.string.footprint_empty_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.footprint_empty_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    item(key = "footprint-streak") { MaterialStreak(stats) }
    item(key = "footprint-totals") { MaterialFootprintTotals(stats) }
    item(key = "footprint-heatmap") { MaterialHeatmap(sync, history, source) }
    item(key = "footprint-activity-range") {
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.footprint_activity_section), style = MaterialTheme.typography.titleMedium)
            MaterialSegments(
                labels = FootprintRange.entries.map { stringResource(it.label) },
                selected = sync.footprintRange.ordinal,
                onSelect = { sync.footprintRange = FootprintRange.entries[it] },
            )
        }
    }
    item(key = "footprint-activity") {
        key(source, sync.footprintRange) {
            MaterialListeningTimes(stats.activity.getValue(sync.footprintRange))
        }
    }
    if (sync.platform.hasRegions) item(key = "footprint-regions") {
        MaterialArtistRegions(footprint.regions[sync.footprintRange], sync.footprintRange, sync.historyOffline, now, sync.userName)
    }
    item(key = "footprint-memories") { MaterialMemories(history) }
}

@Composable
private fun MaterialDeviceFootprintEmpty(sync: ListeningSyncSettingsState) {
    MaterialFootprintCard {
        Text(stringResource(sync.deviceEmptyLabel), style = MaterialTheme.typography.titleMedium)
        if (!sync.localSelected) Button(onClick = sync::openSettings) {
            Text(stringResource(R.string.local_listening_enable))
        }
    }
}

@Composable
private fun MaterialFootprintStatus(sync: ListeningSyncSettingsState, footprint: ListeningFootprint, now: Long) {
    MaterialFootprintCard {
        val phase = footprint.phase
        if (sync.historyOffline) Text(stringResource(R.string.footprint_offline), style = MaterialTheme.typography.bodyMedium)
        if (phase != null) {
            Text(stringResource(phase.label), style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth())
            TextButton(onClick = sync::cancelFootprint) { Text(stringResource(android.R.string.cancel)) }
        } else if (!sync.historyOffline) {
            footprint.failure?.let { Text(footprintFailureText(it, now), style = MaterialTheme.typography.bodyMedium) }
            if (footprint.pending?.paused == true && footprint.failure == null) {
                Text(stringResource(R.string.footprint_paused), style = MaterialTheme.typography.bodyMedium)
            }
            if (footprint.history?.revision != null) {
                TextButton(onClick = { sync.startFootprint() }) {
                    Text(stringResource(if (footprint.pending != null) R.string.footprint_resume else R.string.listening_sync_refresh))
                }
            }
        }
    }
}

@Composable
private fun MaterialStreak(stats: FootprintStats) {
    val colors = MaterialFootprintColors()
    MaterialFootprintCard {
        Text(stringResource(R.string.footprint_streak), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.footprint_days_value, listeningCount(stats.currentStreak.toLong())),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.footprint_longest, listeningCount(stats.longestStreak.toLong())),
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.footprint_today_count, listeningCount(stats.todayCount)),
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        }
        Box(Modifier.padding(top = 4.dp)) { FootprintDots(stats, colors) }
    }
}

@Composable
private fun MaterialFootprintTotals(stats: FootprintStats) {
    val colors = MaterialFootprintColors()
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MaterialFootprintMetric(R.string.footprint_total, listeningCount(stats.total), Modifier.weight(1f).fillMaxHeight()) {
                Text(stringResource(R.string.footprint_last_week, listeningCount(stats.week)), style = MaterialTheme.typography.bodySmall)
                val milestone = stats.milestone
                MaterialFootprintProgress(milestone.progress, colors.active)
                Text(stringResource(R.string.footprint_milestone,
                    listeningCount(milestone.remaining), listeningCount(milestone.next)), style = MaterialTheme.typography.bodySmall)
            }
            MaterialFootprintMetric(
                R.string.footprint_year_to_date,
                stringResource(R.string.footprint_tracks_value, listeningCount(stats.yearToDate)),
                Modifier.weight(1f).fillMaxHeight(),
            ) {
                Text(
                    stringResource(R.string.footprint_active_day_count, listeningCount(stats.yearActiveDays.toLong())),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.footprint_daily_average, footprintNumber(stats.yearDailyAverage)),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MaterialFootprintMetric(R.string.footprint_peak_day, listeningCount(stats.peak?.value ?: 0L), Modifier.weight(1f).fillMaxHeight()) {
                stats.peak?.let { Text(footprintDate(it.key), style = MaterialTheme.typography.bodySmall) }
            }
            MaterialFootprintMetric(
                R.string.footprint_active_days, stringResource(R.string.footprint_days_since, listeningCount(stats.daysSinceFirst)),
                Modifier.weight(1f).fillMaxHeight(),
            ) {
                Text(stringResource(R.string.footprint_active_day_count, listeningCount(stats.daily.size.toLong())), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.footprint_daily_average, footprintNumber(stats.dailyAverage)), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun MaterialFootprintMetric(
    label: Int,
    value: String,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    MaterialFootprintCard(modifier, top = 0.dp) {
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
        content()
    }
}

@Composable
private fun MaterialHeatmap(
    sync: ListeningSyncSettingsState,
    history: StoredFootprint,
    source: ListeningHistoryScope,
) {
    val stats = history.stats
    val colors = MaterialFootprintColors()
    var selectedYear by rememberSaveable(source) { mutableStateOf(stats.today.year) }
    val year = selectedYear.takeIf { it in stats.years } ?: stats.today.year
    var selectedDay by rememberSaveable(source, year) { mutableStateOf<Long?>(null) }
    val selectedDate = selectedDay?.let(LocalDate::ofEpochDay)?.takeIf { it.year == year && it <= stats.today }
    val axisStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    MaterialFootprintCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.footprint_heatmap), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            MaterialChartFilter(
                labels = stats.years.map(Int::toString),
                selected = stats.years.indexOf(year),
                onSelect = { selectedYear = stats.years[it] },
                selectedLabel = year.toString(),
            )
        }
        FootprintHeatGrid(stats, year, selectedDate, { selectedDay = it.toEpochDay() }, colors, axisStyle)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val summary = selectedDate?.let { footprintDaySummary(it, stats.daily[it] ?: 0L) }
                ?: stringResource(R.string.footprint_heatmap_prompt)
            Text(summary, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.bodySmall.fontSize))
            if (selectedDate != null) {
                TextButton(onClick = { selectedDay = null }) { Text(stringResource(R.string.footprint_clear_day)) }
            }
        }
        if (selectedDate != null) {
            FootprintDayDetails(
                sync = sync,
                source = source,
                history = history,
                date = selectedDate,
                titleStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                detailStyle = axisStyle,
            ) { label, enabled, onClick ->
                TextButton(onClick = onClick, enabled = enabled) { Text(label) }
            }
        }
        HorizontalDivider()
        Text(stringResource(
            if (source == ListeningHistoryScope.Device) R.string.local_listening_last_recorded else R.string.footprint_synced_at,
            footprintDateTime(history.syncedAt, stats.calendar.zone),
        ),
            style = axisStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.footprint_heatmap_less), style = axisStyle)
            colors.levels.forEach { color ->
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(2.dp)).background(color))
            }
            Text(stringResource(R.string.footprint_heatmap_more), style = axisStyle)
        }
    }
}

@Composable
private fun MaterialListeningTimes(activity: FootprintActivity) {
    val colors = MaterialFootprintColors()
    val axisStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    MaterialFootprintCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.footprint_activity), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.footprint_listens_count, listeningCount(activity.total)), style = axisStyle)
        }
        if (activity.total == 0L) {
            Text(stringResource(R.string.footprint_activity_empty), style = MaterialTheme.typography.bodyMedium)
        } else {
            FootprintHourBars(activity, colors, axisStyle)
            val maximum = activity.weekdays[activity.peakDay]
            activity.weekdays.forEachIndexed { day, count ->
                val color = if (day == activity.peakDay) colors.active else MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(footprintWeekday(day), Modifier.weight(0.25f), style = MaterialTheme.typography.bodySmall)
                    MaterialFootprintProgress((count.toDouble() / maximum).toFloat(), color, Modifier.weight(0.55f))
                    Text(listeningCount(count), Modifier.weight(0.20f), style = MaterialTheme.typography.bodySmall,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End)
                }
            }
            Text(stringResource(R.string.footprint_insight,
                footprintHour(activity.peakHour), footprintWeekday(activity.peakDay), footprintHour(activity.quietHour)),
                style = axisStyle)
        }
    }
}

@Composable
private fun MaterialArtistRegions(
    region: FootprintRegionState?,
    range: FootprintRange,
    offline: Boolean,
    now: Long,
    user: String?,
) {
    val cache = region?.cache
    val map = cache?.value
    val theme = MaterialTheme.colorScheme
    var expanded by rememberSaveable(user, range) { mutableStateOf(false) }
    MaterialFootprintCard {
        Text(stringResource(R.string.footprint_artist_regions), style = MaterialTheme.typography.titleMedium)
        if (map != null && map.total > 0) {
            val top = map.top
            val colors = MaterialFootprintColors()
            val topName = top?.name(LocalConfiguration.current.locales[0]) ?: stringResource(R.string.footprint_region_unknown)
            val topShare = footprintNumber((top?.count ?: map.total).toDouble() / map.total, percent = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(topName, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                Text(topShare, style = MaterialTheme.typography.titleLarge, color = theme.primary)
            }
            val slices = footprintRegionSlices(map, expanded, listOf(theme.primary, theme.tertiary, colors.active, theme.error, theme.secondary), theme.outline, colors.empty)
            FootprintRegionBar(slices)
            slices.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { slice ->
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(slice.color))
                            Text(slice.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Text(footprintNumber(slice.count.toDouble() / map.total, percent = true), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (map.regions.count { it.code != null } > 4) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(stringResource(if (expanded) R.string.footprint_region_collapse else R.string.footprint_region_expand))
                }
            }
        }
        if (map != null) Text(footprintMapPeriod(map), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val failure = region?.failure
        val status = when {
            offline && map == null -> stringResource(R.string.footprint_offline)
            offline -> stringResource(R.string.footprint_artist_regions_stale)
            failure != null -> footprintFailureText(failure, now)
            region?.loading == true || region == null -> stringResource(R.string.footprint_artist_regions_loading)
            cache?.notReady == true && map != null -> stringResource(R.string.footprint_artist_regions_stale)
            cache?.notReady == true -> stringResource(R.string.footprint_artist_regions_pending)
            map == null || map.total == 0L -> stringResource(R.string.footprint_artist_regions_empty)
            else -> null
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun MaterialMemories(history: StoredFootprint) {
    val stats = history.stats
    MaterialFootprintCard {
        Text(stringResource(R.string.footprint_memories), style = MaterialTheme.typography.titleMedium)
        if (stats.memories.isEmpty()) {
            Text(stringResource(R.string.footprint_memories_empty), style = MaterialTheme.typography.bodyMedium)
        } else stats.memories.forEachIndexed { index, memory ->
            if (index > 0) HorizontalDivider()
            val tracks = history.memories[memory.year]
            if (memory.date != null) {
                Text(stringResource(R.string.footprint_memory_day, footprintDate(memory.date), listeningCount(memory.sameDay)),
                    style = MaterialTheme.typography.bodyMedium)
            } else Text(memory.year.toString(), style = MaterialTheme.typography.bodyMedium)
            tracks?.sameDay?.forEach { rank ->
                Text(stringResource(R.string.listening_sync_memory_track, rank.name, rank.artist.orEmpty(), listeningCount(rank.count)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(R.string.footprint_memory_window, listeningCount(memory.weekAround)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            tracks?.nearby?.forEach { rank ->
                Text(stringResource(R.string.listening_sync_memory_track, rank.name, rank.artist.orEmpty(), listeningCount(rank.count)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MaterialFootprintColors() = FootprintColors(
    empty = MaterialTheme.colorScheme.surfaceContainerHighest,
    active = colorResource(R.color.status_active),
    outline = MaterialTheme.colorScheme.onSurface,
)

@Composable
private fun MaterialFootprintCard(
    modifier: Modifier = Modifier,
    top: Dp = ListeningSectionTopSpacing,
    content: @Composable ColumnScope.() -> Unit,
) {
    ListeningCard(modifier.fillMaxWidth().padding(top = top)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = ListeningCardHorizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun MaterialFootprintProgress(progress: Float, color: Color, modifier: Modifier = Modifier) {
    LinearProgressIndicator(progress = { progress }, modifier = modifier.fillMaxWidth(),
        color = color, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest)
}
