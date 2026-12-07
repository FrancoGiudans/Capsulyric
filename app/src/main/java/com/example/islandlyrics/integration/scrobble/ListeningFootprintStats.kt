package com.example.islandlyrics.integration.scrobble

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters.previousOrSame
import java.util.Locale

internal enum class FootprintRange(val artistMapRange: String) {
    MONTH("month"), YEAR("year"), ALL("all_time");

    fun start(today: LocalDate): LocalDate = when (this) {
        MONTH -> today.minusDays(29)
        YEAR -> today.minusYears(1).plusDays(1)
        ALL -> LocalDate.MIN
    }
}

internal data class FootprintCalendar(val today: LocalDate, val zone: ZoneId) {
    fun startOfDay(date: LocalDate): Long = date.atStartOfDay(zone).toEpochSecond()
}

internal data class FootprintListen(val at: Long, val recordingKey: String, val track: ListeningTrack? = null)

internal data class FootprintActivity(val hours: List<Long>, val weekdays: List<Long>) {
    val total get() = hours.sum()
    val peakHour get() = hours.indices.maxBy { hours[it] }
    val quietHour get() = hours.indices.minBy { hours[it] }
    val peakDay get() = weekdays.indices.maxBy { weekdays[it] }
}

internal data class FootprintMilestone(val previous: Long, val next: Long, val total: Long) {
    val remaining get() = next - total
    val progress get() = ((total - previous).toDouble() / (next - previous)).toFloat()
}

internal data class FootprintMemory(val year: Int, val date: LocalDate?, val sameDay: Long, val weekAround: Long) {
    fun center(today: LocalDate): LocalDate = MonthDay.from(today).atYear(year)
}

internal data class FootprintMemoryTracks(val sameDay: List<ListeningRank>, val nearby: List<ListeningRank>)

internal data class FootprintStats(
    val calendar: FootprintCalendar,
    val daily: Map<LocalDate, Long>,
    val activity: Map<FootprintRange, FootprintActivity>,
) {
    val today get() = calendar.today
    val todayCount get() = daily[today] ?: 0L
    val total = daily.values.sum()
    val week = daily.filterKeys { it >= today.minusDays(6) }.values.sum()
    private val yearCounts = daily.filterKeys { it.year == today.year }
    val yearToDate = yearCounts.values.sum()
    val yearActiveDays get() = yearCounts.size
    val yearDailyAverage get() = yearToDate.toDouble() / today.dayOfYear
    val peak = daily.entries.maxWithOrNull(compareBy({ it.value }, { it.key }))
    val daysSinceFirst = daily.keys.minOrNull()?.let { ChronoUnit.DAYS.between(it, today) + 1 } ?: 0L
    val dailyAverage = if (daysSinceFirst == 0L) 0.0 else total.toDouble() / daysSinceFirst
    val years = (today.year downTo (daily.keys.minOrNull()?.year ?: today.year)).toList()
    val recentDates = (13L downTo 0L).map(today::minusDays)

    private val streaks = streaks(daily.keys, today)
    val currentStreak get() = streaks.first
    val longestStreak get() = streaks.second

    val milestone = footprintMilestone(total)

    val memories: List<FootprintMemory> = (1..5).mapNotNull { yearsAgo ->
        val year = today.year - yearsAgo
        val monthDay = MonthDay.from(today)
        val center = monthDay.atYear(year)
        val sameDate = center.takeIf { monthDay.isValidYear(year) }
        val around = (-7L..7L).sumOf { daily[center.plusDays(it)] ?: 0L }
        if (around == 0L) null else FootprintMemory(year, sameDate, sameDate?.let(daily::get) ?: 0L, around)
    }

    fun replacing(before: FootprintStats, after: FootprintStats): FootprintStats {
        val days = daily.toMutableMap()
        before.daily.forEach { (date, count) ->
            val remaining = days.getValue(date) - count
            if (remaining == 0L) days.remove(date) else days[date] = remaining
        }
        after.daily.forEach { (date, count) -> days[date] = (days[date] ?: 0L) + count }
        val windows = activity.mapValues { (range, current) ->
            val old = before.activity.getValue(range)
            val new = after.activity.getValue(range)
            FootprintActivity(current.hours.mapIndexed { index, count -> count - old.hours[index] + new.hours[index] },
                current.weekdays.mapIndexed { index, count -> count - old.weekdays[index] + new.weekdays[index] })
        }
        return FootprintStats(calendar, days, windows)
    }

    fun weeks(year: Int): List<List<LocalDate?>> {
        val first = LocalDate.of(year, 1, 1)
        val last = if (year == today.year) today else LocalDate.of(year, 12, 31)
        val monday = first.with(previousOrSame(DayOfWeek.MONDAY))
        val columns = (ChronoUnit.DAYS.between(monday, last) / 7 + 1).toInt()
        return List(columns) { week ->
            List(7) { weekday ->
                monday.plusDays(week * 7L + weekday).takeIf { it in first..last }
            }
        }
    }
}

internal fun footprintMilestone(total: Long): FootprintMilestone {
    val next = when {
        total < 100 -> 100L
        total < 500 -> 500L
        total < 1_000 -> 1_000L
        total < 10_000 -> (total / 1_000 + 1) * 1_000
        else -> (total / 10_000 + 1) * 10_000
    }
    val previous = when (next) {
        100L -> 0L
        500L -> 100L
        1_000L -> 500L
        in 2_000L..10_000L -> next - 1_000
        else -> next - 10_000
    }
    return FootprintMilestone(previous, next, total)
}

internal fun footprintStats(
    calendar: FootprintCalendar,
    visit: ((Long, Long) -> Unit) -> Unit,
): FootprintStats {
    val daily = mutableMapOf<LocalDate, Long>()
    val windows = FootprintRange.entries.associateWith { range ->
        ActivityCounts(range.start(calendar.today))
    }
    visit { at, count ->
        val time = Instant.ofEpochSecond(at).atZone(calendar.zone)
        val date = time.toLocalDate()
        if (date <= calendar.today) {
            daily[date] = (daily[date] ?: 0L) + count
            windows.values.forEach { window ->
                if (date >= window.start) {
                    window.hours[time.hour] += count
                    window.weekdays[time.dayOfWeek.ordinal] += count
                }
            }
        }
    }
    return FootprintStats(calendar, daily, windows.mapValues { (_, counts) ->
        FootprintActivity(counts.hours.toList(), counts.weekdays.toList())
    })
}

private class ActivityCounts(val start: LocalDate) {
    val hours = LongArray(24)
    val weekdays = LongArray(7)
}

private fun streaks(dates: Set<LocalDate>, today: LocalDate): Pair<Int, Int> {
    var previous: LocalDate? = null
    var run = 0
    var longest = 0
    for (date in dates.sorted()) {
        run = if (previous?.plusDays(1) == date) run + 1 else 1
        longest = maxOf(longest, run)
        previous = date
    }
    val current = if (previous == today || previous == today.minusDays(1)) run else 0
    return current to longest
}

internal data class FootprintRegion(val code: String?, val count: Long) {
    fun name(locale: Locale): String? = code?.let { country ->
        val iso2 = countryCodes[country] ?: country.takeIf { it.length == 2 }
        iso2?.let { Locale.Builder().setRegion(it).build().getDisplayCountry(locale) } ?: country
    }
}

internal data class FootprintArtistMap(
    val from: Long,
    val to: Long,
    val regions: List<FootprintRegion>,
) {
    val total get() = regions.sumOf(FootprintRegion::count)
    val top get() = regions.firstOrNull { it.code != null }
}

internal const val FOOTPRINT_PAGE_LIMIT = 1_000
internal const val FOOTPRINT_OVERLAP_SECONDS = 2 * 60 * 60L

internal fun footprintNeedsExport(pageSize: Int, expected: Long? = null): Boolean =
    pageSize >= FOOTPRINT_PAGE_LIMIT || expected != null && pageSize.toLong() != expected

private val countryCodes by lazy {
    Locale.getISOCountries().associateBy { Locale.Builder().setRegion(it).build().getISO3Country() }
}
