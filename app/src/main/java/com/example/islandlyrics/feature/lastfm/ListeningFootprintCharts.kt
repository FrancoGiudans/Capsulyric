package com.example.islandlyrics.feature.lastfm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.integration.scrobble.FootprintActivity
import com.example.islandlyrics.integration.scrobble.FootprintArtistMap
import com.example.islandlyrics.integration.scrobble.FootprintFailure
import com.example.islandlyrics.integration.scrobble.FootprintIssue
import com.example.islandlyrics.integration.scrobble.FootprintPhase
import com.example.islandlyrics.integration.scrobble.FootprintRange
import com.example.islandlyrics.integration.scrobble.FootprintStats
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.first

internal data class FootprintColors(val empty: Color, val active: Color, val outline: Color) {
    val levels get() = listOf(empty, lerp(empty, active, .35f), lerp(empty, active, .57f),
        lerp(empty, active, .8f), active)
}

internal val ListeningSectionTopSpacing = 8.dp
internal val ListeningCardHorizontalPadding = 16.dp

@Composable
internal fun FootprintDots(stats: FootprintStats, colors: FootprintColors) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (date in stats.recentDates) {
            val count = stats.daily[date] ?: 0L
            val label = footprintDaySummary(date, count)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(9.dp).semantics { contentDescription = label }) {
                    when {
                        count > 0 -> drawCircle(colors.active)
                        date == stats.today -> drawCircle(colors.active, radius = size.minDimension / 2 - 0.75.dp.toPx(),
                            style = Stroke(1.5.dp.toPx()))
                        else -> drawCircle(colors.empty)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FootprintHeatGrid(
    stats: FootprintStats,
    year: Int,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    colors: FootprintColors,
    axisStyle: TextStyle,
) {
    val weeks = remember(stats, year) { stats.weeks(year) }
    val locale = LocalConfiguration.current.locales[0]
    val months = remember(weeks, locale) {
        weeks.mapIndexedNotNull { index, week ->
            week.firstOrNull { it?.dayOfMonth == 1 }?.let {
                index to it.month.getDisplayName(java.time.format.TextStyle.SHORT, locale)
            }
        }
    }
    val scroll = key(year) { rememberScrollState() }
    val step = 16.dp
    val density = LocalDensity.current
    val axisHeight = with(density) { (axisStyle.fontSize * 1.4f).toDp().coerceAtLeast(20.dp) }
    val measureText = rememberTextMeasurer()
    val trailingSpace = remember(months, weeks.size, density, axisStyle, measureText) {
        months.lastOrNull()?.let { (column, label) ->
            val labelWidth = with(density) { measureText.measure(label, axisStyle, maxLines = 1).size.width.toDp() }
            (labelWidth - step * (weeks.size - column)).coerceAtLeast(0.dp)
        } ?: 0.dp
    }
    val levels = colors.levels
    val shape = RoundedCornerShape(2.dp)
    LaunchedEffect(scroll) {
        val measuredEnd = snapshotFlow { scroll.maxValue }.first { it != Int.MAX_VALUE }
        scroll.scrollTo(measuredEnd)
    }
    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(end = 6.dp)) {
            Spacer(Modifier.height(axisHeight))
            repeat(7) { day ->
                Box(Modifier.height(step), contentAlignment = Alignment.CenterStart) {
                    if (day % 2 == 0 && day != 6) {
                        BasicText(DayOfWeek.of(day + 1).getDisplayName(java.time.format.TextStyle.NARROW, locale),
                            style = axisStyle, maxLines = 1)
                    }
                }
            }
        }
        Box(Modifier.weight(1f).horizontalScroll(scroll)) {
            Column(Modifier.width(step * weeks.size + trailingSpace)) {
                Box(Modifier.fillMaxWidth().height(axisHeight)) {
                    months.forEach { (week, label) ->
                        BasicText(label,
                            Modifier.offset(x = step * week).wrapContentSize(Alignment.CenterStart, unbounded = true),
                            style = axisStyle, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (week in weeks) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (date in week) {
                                if (date == null) {
                                    Spacer(Modifier.size(13.dp))
                                } else {
                                    val count = stats.daily[date] ?: 0L
                                    val level = when (count) {
                                        0L -> 0
                                        in 1..4 -> 1
                                        in 5..14 -> 2
                                        in 15..29 -> 3
                                        else -> 4
                                    }
                                    val label = footprintDaySummary(date, count)
                                    val border = if (selected == date) Modifier.border(1.5.dp, colors.outline, shape) else Modifier
                                    Box(Modifier.size(13.dp).clip(shape).background(levels[level]).then(border)
                                        .selectable(selected = selected == date, role = Role.Button, onClick = { onSelect(date) })
                                        .semantics { contentDescription = label })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FootprintHourBars(activity: FootprintActivity, colors: FootprintColors, axisStyle: TextStyle) {
    val peak = activity.peakHour
    val maximum = activity.hours[peak].coerceAtLeast(1)
    val regular = lerp(colors.empty, colors.active, .56f)
    val hourCount = activity.hours.size
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var selectedHour by rememberSaveable { mutableIntStateOf(-1) }
    val hourInFocus = selectedHour.takeIf { it in activity.hours.indices } ?: peak
    BasicText(footprintHourSummary(hourInFocus, activity.hours[hourInFocus]), style = axisStyle)
    Row(
        Modifier.fillMaxWidth().height(80.dp).selectableGroup()
            .pointerInput(hourCount, rtl) {
                fun select(x: Float) {
                    val column = (x * hourCount / size.width).toInt().coerceIn(0, hourCount - 1)
                    selectedHour = if (rtl) hourCount - 1 - column else column
                }
                detectHorizontalDragGestures(
                    onDragStart = { select(it.x) },
                    onHorizontalDrag = { change, _ -> select(change.position.x) },
                )
            },
    ) {
        for ((hour, count) in activity.hours.withIndex()) {
            val selected = hour == hourInFocus
            val label = footprintHourSummary(hour, count)
            Canvas(
                Modifier.weight(1f).fillMaxHeight()
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { selectedHour = hour })
                    .semantics { contentDescription = label },
            ) {
                if (selected) drawRoundRect(colors.active.copy(alpha = 0.16f), cornerRadius = CornerRadius(3.dp.toPx()))
                val width = size.width * .64f
                val height = (size.height * (count.toDouble() / maximum).toFloat()).coerceAtLeast(1.5.dp.toPx())
                val color = when {
                    selected -> colors.outline
                    count == 0L -> colors.empty
                    hour == peak -> colors.active
                    else -> regular
                }
                drawRoundRect(color, Offset((size.width - width) / 2, size.height - height),
                    Size(width, height), CornerRadius(1.5.dp.toPx()))
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (hour in listOf(0, 6, 12, 18, 23)) BasicText(listeningCount(hour.toLong()), style = axisStyle)
    }
}

@Composable
private fun footprintHourSummary(hour: Int, count: Long): String = stringResource(
    R.string.footprint_hour_summary,
    footprintHour(hour),
    footprintHour((hour + 1) % 24),
    stringResource(R.string.footprint_listens_count, listeningCount(count)),
)

internal data class FootprintRegionSlice(val label: String, val count: Long, val color: Color)

@Composable
internal fun FootprintRegionBar(slices: List<FootprintRegionSlice>) {
    val total = slices.sumOf { it.count }.coerceAtLeast(1)
    Canvas(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))) {
        var left = 0f
        for (slice in slices) {
            val width = size.width * (slice.count.toDouble() / total).toFloat()
            drawRect(slice.color, Offset(left, 0f), Size(width, size.height))
            left += width
        }
    }
}

@Composable
internal fun footprintRegionSlices(
    map: FootprintArtistMap,
    expanded: Boolean,
    palette: List<Color>,
    other: Color,
    unknown: Color,
): List<FootprintRegionSlice> {
    val locale = LocalConfiguration.current.locales[0]
    val known = map.regions.filter { it.code != null }
    val displayed = if (expanded) known else known.take(4)
    val unknownCount = map.regions.filter { it.code == null }.sumOf { it.count }
    val omitted = known.drop(displayed.size).sumOf { it.count }
    val unknownLabel = stringResource(R.string.footprint_region_unknown)
    val otherLabel = stringResource(R.string.footprint_region_other)
    return buildList {
        displayed.forEachIndexed { index, item ->
            add(FootprintRegionSlice(item.name(locale) ?: unknownLabel, item.count, palette[index % palette.size]))
        }
        if (omitted > 0) add(FootprintRegionSlice(otherLabel, omitted, other))
        if (unknownCount > 0) add(FootprintRegionSlice(unknownLabel, unknownCount, unknown))
    }
}

internal val FootprintRange.label: Int get() = when (this) {
    FootprintRange.MONTH -> R.string.footprint_range_month
    FootprintRange.YEAR -> R.string.footprint_range_year
    FootprintRange.ALL -> R.string.listening_sync_all_time_short
}

internal val FootprintPhase.label: Int get() = when (this) {
    FootprintPhase.READING -> R.string.footprint_progress_reading
    FootprintPhase.EXPORTING -> R.string.footprint_progress_exporting
    FootprintPhase.DOWNLOADING -> R.string.footprint_progress_downloading
    FootprintPhase.IMPORTING -> R.string.footprint_progress_importing
}

@Composable
internal fun footprintFailureText(failure: FootprintFailure, now: Long): String = when (failure.issue) {
    FootprintIssue.ERROR -> stringResource(R.string.listening_sync_refresh_failed)
    FootprintIssue.VERIFY -> stringResource(R.string.footprint_verify)
    FootprintIssue.EXPORT_FAILED -> stringResource(R.string.footprint_export_failed)
    FootprintIssue.RATE_LIMITED -> {
        val remaining = (failure.retryAt ?: now) - now
        if (remaining <= 0) stringResource(R.string.listening_sync_rate_limited)
        else stringResource(R.string.footprint_rate_limited, listeningCount(remaining))
    }
}

@Composable
internal fun footprintDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0]))

@Composable
internal fun footprintDateTime(at: Long, zone: ZoneId): String =
    Instant.ofEpochSecond(at).atZone(zone).format(
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0]),
    )

@Composable
internal fun footprintDaySummary(date: LocalDate, count: Long) =
    stringResource(R.string.footprint_day_summary, date.format(
        DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0]),
    ), listeningCount(count))

@Composable
internal fun footprintMapPeriod(map: FootprintArtistMap): String {
    val end = footprintDate(Instant.ofEpochSecond(map.to).atZone(ZoneOffset.UTC).toLocalDate())
    if (map.from == 0L) return stringResource(R.string.footprint_artist_regions_until, end)
    val start = footprintDate(Instant.ofEpochSecond(map.from).atZone(ZoneOffset.UTC).toLocalDate())
    return stringResource(R.string.footprint_artist_regions_dates, start, end)
}

@Composable
internal fun footprintHour(hour: Int): String =
    String.format(LocalConfiguration.current.locales[0], "%02d:00", hour)

@Composable
internal fun footprintWeekday(ordinal: Int): String =
    DayOfWeek.of(ordinal + 1).getDisplayName(java.time.format.TextStyle.SHORT, LocalConfiguration.current.locales[0])

@Composable
internal fun footprintNumber(value: Double, percent: Boolean = false): String {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale, percent) {
        val format = if (percent) NumberFormat.getPercentInstance(locale) else NumberFormat.getNumberInstance(locale)
        format.apply { maximumFractionDigits = 1 }
    }
    return formatter.format(value)
}
