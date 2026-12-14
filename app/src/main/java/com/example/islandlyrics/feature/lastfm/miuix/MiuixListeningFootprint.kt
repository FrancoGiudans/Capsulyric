package com.example.islandlyrics.feature.lastfm.miuix

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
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
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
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

internal fun LazyListScope.MiuixListeningFootprint(
    sync: ListeningSyncSettingsState,
    footprint: ListeningFootprint,
    now: Long,
) {
    val source = footprint.historyScope ?: return
    if (sync.showDeviceFootprintEmpty) {
        item(key = "device-footprint-empty") { MiuixDeviceFootprintEmpty(sync) }
        return
    }
    val history = footprint.history
    val reconfirm = footprint.needsHistoryConfirmation
    if (sync.platform.requiresAccount && (sync.historyOffline || footprint.phase != null ||
        !reconfirm && (footprint.failure != null || footprint.pending?.paused == true))
    ) item(key = "footprint-status") { MiuixFootprintStatus(sync, footprint, now) }

    if (sync.platform.requiresAccount && footprint.phase == null && (reconfirm || history?.revision == null)) item(key = "footprint-intro") {
        MiuixFootprintCard {
            val title = if (reconfirm) R.string.footprint_reconfirm else R.string.footprint_intro
            val body = when {
                reconfirm -> R.string.footprint_reconfirm_body
                history == null -> R.string.footprint_intro_body
                else -> R.string.listening_sync_history_upgrade
            }
            val action = if (!reconfirm && footprint.pending != null) R.string.footprint_resume
                else R.string.listening_sync_history_allow
            Text(stringResource(title), style = MiuixTheme.textStyles.title4)
            Text(stringResource(body), style = MiuixTheme.textStyles.body2)
            TextButton(
                text = stringResource(action),
                onClick = { sync.startFootprint() },
                enabled = !sync.busy,
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
    if (history == null) return

    val stats = history.stats
    if (stats.total == 0L) {
        item(key = "footprint-empty") {
            MiuixFootprintCard {
                Text(stringResource(R.string.footprint_empty_title), style = MiuixTheme.textStyles.title4)
                Text(stringResource(R.string.footprint_empty_body), style = MiuixTheme.textStyles.body2)
            }
        }
        return
    }

    item(key = "footprint-streak") { MiuixStreak(stats) }
    item(key = "footprint-totals") { MiuixFootprintTotals(stats) }
    item(key = "footprint-heatmap") { MiuixHeatmap(sync, history, source) }
    item(key = "footprint-activity-range") {
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.footprint_activity_section), style = MiuixTheme.textStyles.title4)
            MiuixSegments(
                labels = FootprintRange.entries.map { stringResource(it.label) },
                selected = sync.footprintRange.ordinal,
                onSelect = { sync.footprintRange = FootprintRange.entries[it] },
            )
        }
    }
    item(key = "footprint-activity") {
        key(source, sync.footprintRange) {
            MiuixListeningTimes(stats.activity.getValue(sync.footprintRange))
        }
    }
    if (sync.platform.hasRegions) item(key = "footprint-regions") {
        MiuixArtistRegions(footprint.regions[sync.footprintRange], sync.footprintRange, sync.historyOffline, now, sync.userName)
    }
    item(key = "footprint-memories") { MiuixMemories(history) }
}

@Composable
private fun MiuixDeviceFootprintEmpty(sync: ListeningSyncSettingsState) {
    MiuixFootprintCard {
        Text(stringResource(sync.deviceEmptyLabel), style = MiuixTheme.textStyles.title4)
        if (!sync.localSelected) TextButton(text = stringResource(R.string.local_listening_enable),
            onClick = sync::openSettings, colors = ButtonDefaults.textButtonColorsPrimary())
    }
}

@Composable
private fun MiuixFootprintStatus(sync: ListeningSyncSettingsState, footprint: ListeningFootprint, now: Long) {
    MiuixFootprintCard {
        val phase = footprint.phase
        if (sync.historyOffline) Text(stringResource(R.string.footprint_offline), style = MiuixTheme.textStyles.body2)
        if (phase != null) {
            Text(stringResource(phase.label), style = MiuixTheme.textStyles.body2)
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            TextButton(text = stringResource(android.R.string.cancel), onClick = sync::cancelFootprint)
        } else if (!sync.historyOffline) {
            footprint.failure?.let { Text(footprintFailureText(it, now), style = MiuixTheme.textStyles.body2) }
            if (footprint.pending?.paused == true && footprint.failure == null) {
                Text(stringResource(R.string.footprint_paused), style = MiuixTheme.textStyles.body2)
            }
            if (footprint.history?.revision != null) {
                TextButton(
                    text = stringResource(if (footprint.pending != null) R.string.footprint_resume else R.string.listening_sync_refresh),
                    onClick = { sync.startFootprint() },
                )
            }
        }
    }
}

@Composable
private fun MiuixStreak(stats: FootprintStats) {
    val colors = MiuixFootprintColors()
    MiuixFootprintCard {
        Text(stringResource(R.string.footprint_streak), style = MiuixTheme.textStyles.title4)
        Text(stringResource(R.string.footprint_days_value, listeningCount(stats.currentStreak.toLong())),
            style = MiuixTheme.textStyles.title1.copy(fontWeight = FontWeight.Bold), color = MiuixTheme.colorScheme.primary)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.footprint_longest, listeningCount(stats.longestStreak.toLong())),
                Modifier.weight(1f), style = MiuixTheme.textStyles.footnote1)
            Text(stringResource(R.string.footprint_today_count, listeningCount(stats.todayCount)),
                Modifier.weight(1f), style = MiuixTheme.textStyles.footnote1)
        }
        Box(Modifier.padding(top = 4.dp)) { FootprintDots(stats, colors) }
    }
}

@Composable
private fun MiuixFootprintTotals(stats: FootprintStats) {
    val colors = MiuixFootprintColors()
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiuixFootprintMetric(R.string.footprint_total, listeningCount(stats.total), Modifier.weight(1f).fillMaxHeight()) {
                Text(stringResource(R.string.footprint_last_week, listeningCount(stats.week)), style = MiuixTheme.textStyles.footnote1)
                val milestone = stats.milestone
                MiuixFootprintProgress(milestone.progress, colors.active)
                Text(stringResource(R.string.footprint_milestone,
                    listeningCount(milestone.remaining), listeningCount(milestone.next)), style = MiuixTheme.textStyles.footnote1)
            }
            MiuixFootprintMetric(
                R.string.footprint_year_to_date,
                stringResource(R.string.footprint_tracks_value, listeningCount(stats.yearToDate)),
                Modifier.weight(1f).fillMaxHeight(),
            ) {
                Text(
                    stringResource(R.string.footprint_active_day_count, listeningCount(stats.yearActiveDays.toLong())),
                    style = MiuixTheme.textStyles.footnote1,
                )
                Text(
                    stringResource(R.string.footprint_daily_average, footprintNumber(stats.yearDailyAverage)),
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiuixFootprintMetric(R.string.footprint_peak_day, listeningCount(stats.peak?.value ?: 0L), Modifier.weight(1f).fillMaxHeight()) {
                stats.peak?.let { Text(footprintDate(it.key), style = MiuixTheme.textStyles.footnote1) }
            }
            MiuixFootprintMetric(
                R.string.footprint_active_days, stringResource(R.string.footprint_days_since, listeningCount(stats.daysSinceFirst)),
                Modifier.weight(1f).fillMaxHeight(),
            ) {
                Text(stringResource(R.string.footprint_active_day_count, listeningCount(stats.daily.size.toLong())), style = MiuixTheme.textStyles.footnote1)
                Text(stringResource(R.string.footprint_daily_average, footprintNumber(stats.dailyAverage)), style = MiuixTheme.textStyles.footnote1)
            }
        }
    }
}

@Composable
private fun MiuixFootprintMetric(
    label: Int,
    value: String,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    MiuixFootprintCard(modifier, top = 0.dp) {
        Text(stringResource(label), style = MiuixTheme.textStyles.footnote1)
        Text(value, style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.SemiBold))
        content()
    }
}

@Composable
private fun MiuixHeatmap(
    sync: ListeningSyncSettingsState,
    history: StoredFootprint,
    source: ListeningHistoryScope,
) {
    val stats = history.stats
    val colors = MiuixFootprintColors()
    var selectedYear by rememberSaveable(source) { mutableStateOf(stats.today.year) }
    val year = selectedYear.takeIf { it in stats.years } ?: stats.today.year
    var selectedDay by rememberSaveable(source, year) { mutableStateOf<Long?>(null) }
    val selectedDate = selectedDay?.let(LocalDate::ofEpochDay)?.takeIf { it.year == year && it <= stats.today }
    val axisStyle = MiuixTheme.textStyles.footnote1.copy(color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    val textActionColors = ButtonDefaults.textButtonColors(
        color = Color.Transparent,
        disabledColor = Color.Transparent,
        textColor = MiuixTheme.colorScheme.primary,
    )
    val textActionPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
    MiuixFootprintCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.footprint_heatmap), Modifier.weight(1f), style = MiuixTheme.textStyles.title4)
            MiuixChartFilter(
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
            Text(summary, Modifier.weight(1f), style = MiuixTheme.textStyles.footnote1, maxLines = 1)
            if (selectedDate != null) {
                TextButton(
                    text = stringResource(R.string.footprint_clear_day),
                    onClick = { selectedDay = null },
                    minWidth = 48.dp,
                    minHeight = 48.dp,
                    colors = textActionColors,
                    insideMargin = textActionPadding,
                )
            }
        }
        if (selectedDate != null) {
            FootprintDayDetails(
                sync = sync,
                source = source,
                history = history,
                date = selectedDate,
                titleStyle = MiuixTheme.textStyles.body2.copy(color = MiuixTheme.colorScheme.onSurface),
                detailStyle = axisStyle,
            ) { label, enabled, onClick ->
                TextButton(
                    text = label,
                    enabled = enabled,
                    onClick = onClick,
                    minWidth = 48.dp,
                    minHeight = 48.dp,
                    colors = textActionColors,
                    insideMargin = textActionPadding,
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp)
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
private fun MiuixListeningTimes(activity: FootprintActivity) {
    val colors = MiuixFootprintColors()
    val axisStyle = MiuixTheme.textStyles.footnote1.copy(color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    MiuixFootprintCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.footprint_activity), Modifier.weight(1f), style = MiuixTheme.textStyles.title4)
            Text(stringResource(R.string.footprint_listens_count, listeningCount(activity.total)), style = axisStyle)
        }
        if (activity.total == 0L) {
            Text(stringResource(R.string.footprint_activity_empty), style = MiuixTheme.textStyles.body2)
        } else {
            FootprintHourBars(activity, colors, axisStyle)
            val maximum = activity.weekdays[activity.peakDay]
            activity.weekdays.forEachIndexed { day, count ->
                val color = if (day == activity.peakDay) colors.active else MiuixTheme.colorScheme.primary.copy(alpha = 0.48f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(footprintWeekday(day), Modifier.weight(0.25f), style = MiuixTheme.textStyles.footnote1)
                    MiuixFootprintProgress((count.toDouble() / maximum).toFloat(), color, Modifier.weight(0.55f))
                    Text(listeningCount(count), Modifier.weight(0.20f), style = MiuixTheme.textStyles.footnote1,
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
private fun MiuixArtistRegions(
    region: FootprintRegionState?,
    range: FootprintRange,
    offline: Boolean,
    now: Long,
    user: String?,
) {
    val cache = region?.cache
    val map = cache?.value
    val theme = MiuixTheme.colorScheme
    var expanded by rememberSaveable(user, range) { mutableStateOf(false) }
    MiuixFootprintCard {
        Text(stringResource(R.string.footprint_artist_regions), style = MiuixTheme.textStyles.title4)
        if (map != null && map.total > 0) {
            val top = map.top
            val colors = MiuixFootprintColors()
            val topName = top?.name(LocalConfiguration.current.locales[0]) ?: stringResource(R.string.footprint_region_unknown)
            val topShare = footprintNumber((top?.count ?: map.total).toDouble() / map.total, percent = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(topName, Modifier.weight(1f), style = MiuixTheme.textStyles.title2)
                Text(topShare, style = MiuixTheme.textStyles.title2, color = theme.primary)
            }
            val slices = footprintRegionSlices(map, expanded, listOf(theme.primary, colors.active, theme.error, theme.secondary, theme.onSurfaceVariantActions), theme.onSurfaceVariantSummary, colors.empty)
            FootprintRegionBar(slices)
            slices.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { slice ->
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(slice.color))
                            Text(slice.label, Modifier.weight(1f), style = MiuixTheme.textStyles.footnote1)
                            Text(footprintNumber(slice.count.toDouble() / map.total, percent = true), style = MiuixTheme.textStyles.footnote1)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (map.regions.count { it.code != null } > 4) {
                TextButton(
                    text = stringResource(if (expanded) R.string.footprint_region_collapse else R.string.footprint_region_expand),
                    onClick = { expanded = !expanded },
                )
            }
        }
        if (map != null) Text(footprintMapPeriod(map), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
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
        status?.let { Text(it, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary) }
    }
}

@Composable
private fun MiuixMemories(history: StoredFootprint) {
    val stats = history.stats
    MiuixFootprintCard {
        Text(stringResource(R.string.footprint_memories), style = MiuixTheme.textStyles.title4)
        if (stats.memories.isEmpty()) {
            Text(stringResource(R.string.footprint_memories_empty), style = MiuixTheme.textStyles.body2)
        } else stats.memories.forEachIndexed { index, memory ->
            if (index > 0) HorizontalDivider(thickness = 0.5.dp)
            val tracks = history.memories[memory.year]
            if (memory.date != null) {
                Text(stringResource(R.string.footprint_memory_day, footprintDate(memory.date), listeningCount(memory.sameDay)),
                    style = MiuixTheme.textStyles.body2)
            } else Text(memory.year.toString(), style = MiuixTheme.textStyles.body2)
            tracks?.sameDay?.forEach { rank ->
                Text(stringResource(R.string.listening_sync_memory_track, rank.name, rank.artist.orEmpty(), listeningCount(rank.count)),
                    style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            Text(stringResource(R.string.footprint_memory_window, listeningCount(memory.weekAround)),
                style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            tracks?.nearby?.forEach { rank ->
                Text(stringResource(R.string.listening_sync_memory_track, rank.name, rank.artist.orEmpty(), listeningCount(rank.count)),
                    style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        }
    }
}

@Composable
internal fun MiuixFootprintColors() = FootprintColors(
    empty = MiuixTheme.colorScheme.secondaryVariant,
    active = colorResource(R.color.status_active),
    outline = MiuixTheme.colorScheme.onSurface,
)

@Composable
private fun MiuixFootprintCard(
    modifier: Modifier = Modifier,
    top: Dp = ListeningSectionTopSpacing,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier.fillMaxWidth().padding(top = top)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = ListeningCardHorizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun MiuixFootprintProgress(progress: Float, color: Color, modifier: Modifier = Modifier) {
    LinearProgressIndicator(progress = progress, modifier = modifier.fillMaxWidth(), height = 4.dp,
        colors = ProgressIndicatorDefaults.progressIndicatorColors(
            foregroundColor = color, backgroundColor = MiuixTheme.colorScheme.secondaryVariant,
        ))
}
