package com.example.islandlyrics.lyrics.online.parser

import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SharedTranslation
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.TranslationReferenceLine
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

internal object OnlineTranslationAligner {
    data class Binding(val text: String, val shared: SharedTranslation? = null)

    private data class Match(val first: Int, val last: Int = first)
    private data class TextMatch(val match: Match? = null, val ambiguous: Boolean = false)

    fun align(
        main: List<LyricLine>,
        donor: List<TranslationReferenceLine>,
        translations: Map<Long, String>,
        toleranceMs: Long,
    ): Map<Int, Binding> {
        if (main.isEmpty() || translations.isEmpty()) return emptyMap()
        val originalIndices = main.indices.filter { main[it].text.isNotBlank() }
        val primary = originalIndices.map(main::get)
        val references = donor.filter { it.text.isNotBlank() }
        val mainStarts = primary.map { it.startTime }
        if (mainStarts.zipWithNext().any { (a, b) -> a > b } ||
            references.zipWithNext().any { (a, b) -> a.startTime > b.startTime }
        ) return emptyMap()
        val translationStarts = translations.keys.sorted()
        if (references.isEmpty()) {
            if (primary.size < 2 || mainStarts != translationStarts || primary.indices.any { index ->
                    matchingText(primary[index].text).isEmpty() ||
                        !mainStarts.isSeparateLine(index, primary[index].endTime, primary.getOrNull(index - 1)?.endTime)
                }
            ) return emptyMap()
            return originalIndices.associateWith { Binding(translations.getValue(main[it].startTime)) }
        }

        val mainText = primary.map { matchingText(it.text) }
        val donorText = references.map { matchingText(it.text) }
        val uniqueMain = uniqueTextIndices(mainText)
        val uniqueDonor = uniqueTextIndices(donorText)
        val anchors = uncrossed(donorText.mapIndexed { index, text ->
            uniqueMain[text]?.takeIf {
                uniqueDonor[text] == index && primary[it].endTime > primary[it].startTime &&
                    references[index].endTime > references[index].startTime
            }?.let { Match(it) }
        })
        val offsets = anchors.mapIndexedNotNull { index, match ->
            match?.let { mainStarts[it.first] - references[index].startTime }
        }.sorted()
        val offset = offsets.getOrNull(offsets.size / 2)?.takeIf { median ->
            val agreeing = offsets.count { abs(it - median) <= toleranceMs }
            agreeing >= 2 && agreeing > offsets.size / 2
        } ?: 0L
        val timedAnchors = anchors.mapIndexed { index, match ->
            match?.takeIf { abs(mainStarts[it.first] - references[index].startTime - offset) <= toleranceMs }
        }

        val upperBounds = IntArray(references.size)
        var upper = primary.lastIndex
        for (index in references.indices.reversed()) {
            upperBounds[index] = upper
            timedAnchors[index]?.let { upper = it.first - 1 }
        }
        val donorStartCounts = references.groupingBy { it.startTime }.eachCount()
        val donorStarts = donorStartCounts.keys.toList()
        val attached = references.map { reference ->
            translationStarts.nearest(reference.startTime, toleranceMs)
                ?.takeIf { donorStartCounts[reference.startTime] == 1 &&
                    donorStarts.nearest(it, toleranceMs) == reference.startTime }
                ?.let(translations::get)
        }
        var lower = 0
        val proposed = references.mapIndexed { index, reference ->
            val anchor = timedAnchors[index]
            val text = donorText[index]
            val match = when {
                attached[index] == null || text.isEmpty() || reference.endTime <= reference.startTime -> TextMatch()
                anchor != null -> TextMatch(anchor)
                else -> findMatch(
                    primary, mainStarts, mainText, reference, text, offset, toleranceMs, lower, upperBounds[index],
                )
            }
            if (anchor != null) lower = anchor.last + 1
            match
        }
        val accepted = uncrossed(proposed.map { it.match })
        val boundaries = uncrossed(accepted.mapIndexed { index, match -> match ?: timedAnchors[index] })
        val mainKeys = mainText.toHashSet()
        val timingMatches = matchOneToOneByTime(primary, mainStarts, references, boundaries, offset, toleranceMs) { row, index ->
            val search = proposed[index]
            mainText[row].isNotEmpty() && donorText[index].isNotEmpty() && donorText[index] !in mainKeys &&
                search.match == null && !search.ambiguous
        }
        return buildMap {
            for (index in references.indices) {
                val match = accepted[index] ?: timingMatches[index] ?: continue
                val text = attached[index] ?: continue
                val shared = if (match.first == match.last) null else SharedTranslation(
                    text = text,
                    memberStarts = mainStarts.subList(match.first, match.last + 1).toList(),
                    endTime = primary[match.last].endTime,
                )
                val binding = Binding(text, shared)
                for (member in match.first..match.last) put(originalIndices[member], binding)
            }
        }
    }

    /** A whole unmatched span must agree in both directions before any line can borrow a clock match. */
    private fun matchOneToOneByTime(
        primary: List<LyricLine>,
        mainStarts: List<Long>,
        references: List<TranslationReferenceLine>,
        boundaries: List<Match?>,
        offset: Long,
        toleranceMs: Long,
        canUsePair: (row: Int, reference: Int) -> Boolean,
    ): Map<Int, Match> = buildMap {
        val referenceStarts = references.map { it.startTime }
        var firstReference = 0
        var firstRow = 0
        for (nextReference in 0..references.size) {
            val boundary = if (nextReference == references.size) Match(primary.size)
                else boundaries[nextReference] ?: continue
            val count = nextReference - firstReference
            if (count > 0 && count == boundary.first - firstRow) {
                val rows = firstRow until boundary.first
                val donorRows = firstReference until nextReference
                val exact = rows.all { row -> mainStarts[row] == referenceStarts[firstReference + row - firstRow] + offset }
                val bounded = firstReference > 0 && nextReference < references.size
                val startTolerance = if (bounded && !exact) toleranceMs else 0L
                val paired = rows.all { row ->
                    val index = firstReference + row - firstRow
                    val line = primary[row]
                    val reference = references[index]
                    canUsePair(row, index) &&
                        mainStarts.isSeparateLine(row, line.endTime, primary.getOrNull(row - 1)?.endTime) &&
                        referenceStarts.isSeparateLine(index, reference.endTime, references.getOrNull(index - 1)?.endTime) &&
                        mainStarts.isUniqueInWindow(row, rows, reference.startTime + offset, startTolerance) &&
                        referenceStarts.isUniqueInWindow(index, donorRows, line.startTime - offset, startTolerance) &&
                        line.startTime < reference.endTime + offset && reference.startTime + offset < line.endTime &&
                        abs(line.endTime - reference.endTime - offset) <= toleranceMs
                }
                if (paired) for (row in rows) put(firstReference + row - firstRow, Match(row))
            }
            firstReference = nextReference + 1
            firstRow = boundary.last + 1
        }
    }

    private fun List<Long>.isSeparateLine(index: Int, end: Long, previousEnd: Long?): Boolean {
        val start = this[index]
        return start >= 0 && end > start &&
            (index == 0 || this[index - 1] < start) && (previousEnd == null || previousEnd <= start) &&
            (index == lastIndex || end <= this[index + 1])
    }

    private fun List<Long>.isUniqueInWindow(index: Int, span: IntRange, time: Long, toleranceMs: Long): Boolean =
        abs(this[index] - time) <= toleranceMs &&
            (index == span.first || this[index - 1] < time - toleranceMs) &&
            (index == span.last || this[index + 1] > time + toleranceMs)

    private fun findMatch(
        main: List<LyricLine>,
        starts: List<Long>,
        text: List<String>,
        reference: TranslationReferenceLine,
        expected: String,
        offset: Long,
        toleranceMs: Long,
        lower: Int,
        upper: Int,
    ): TextMatch {
        val targetStart = reference.startTime + offset
        val targetEnd = reference.endTime + offset
        val firstPossible = starts.lowerBound(targetStart - toleranceMs).coerceAtLeast(lower)
        var match: Match? = null
        var conflictingBoundary = false
        for (first in firstPossible..upper) {
            if (starts[first] > targetStart + toleranceMs) break
            var offsetInText = 0
            for (last in first..upper) {
                val row = main[last]
                val part = text[last]
                if (starts[last] > targetEnd + toleranceMs || row.endTime <= row.startTime ||
                    part.isEmpty() || !expected.startsWith(part, offsetInText)
                ) break
                if (last > first && (starts[last] <= starts[last - 1] ||
                        starts[last] - main[last - 1].endTime > toleranceMs)
                ) break
                offsetInText += part.length
                if (offsetInText == expected.length) {
                    if (first != last && (starts.getOrNull(first - 1) == starts[first] ||
                            starts.getOrNull(last + 1) == starts[last])
                    ) {
                        conflictingBoundary = true
                        break
                    }
                    if (match != null) return TextMatch(ambiguous = true)
                    match = Match(first, last)
                    break
                }
            }
        }
        return TextMatch(match, conflictingBoundary)
    }

    /** Reject both sides of a conflict when they cannot be placed in a monotonic, non-overlapping order. */
    private fun uncrossed(matches: List<Match?>): List<Match?> {
        val nextStart = IntArray(matches.size)
        var start = Int.MAX_VALUE
        for (index in matches.indices.reversed()) {
            nextStart[index] = start
            matches[index]?.let { start = minOf(start, it.first) }
        }
        var end = -1
        return matches.mapIndexed { index, match ->
            if (match == null) return@mapIndexed null
            val ordered = match.first > end && match.last < nextStart[index]
            end = maxOf(end, match.last)
            match.takeIf { ordered }
        }
    }

    private fun uniqueTextIndices(lines: List<String>): Map<String, Int> {
        val counts = lines.groupingBy { it }.eachCount()
        return buildMap {
            lines.forEachIndexed { index, text ->
                if (text.isNotEmpty() && counts[text] == 1) put(text, index)
            }
        }
    }

    private fun matchingText(text: String): String = buildString {
        val lyrics = OnlineLyricDuetAligner.textWithoutExplicitRole(text)
        val normalized = LyricChineseNormalizer.toSimplified(Normalizer.normalize(lyrics, Normalizer.Form.NFKC))
        normalized.lowercase(Locale.ROOT).codePoints().forEach { codePoint ->
            val type = Character.getType(codePoint)
            if (Character.isLetterOrDigit(codePoint) || type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() || type == Character.ENCLOSING_MARK.toInt()
            ) appendCodePoint(codePoint)
        }
    }

    private fun List<Long>.nearest(time: Long, toleranceMs: Long): Long? {
        val index = lowerBound(time)
        val before = getOrNull(index - 1)
        val after = getOrNull(index)
        val best = when {
            before == null -> after
            after == null -> before
            time - before < after - time -> before
            time - before > after - time -> after
            else -> null
        }
        return best?.takeIf { abs(it - time) <= toleranceMs }
    }

    private fun List<Long>.lowerBound(time: Long): Int {
        var first = 0
        var end = size
        while (first < end) {
            val middle = first + (end - first) / 2
            if (this[middle] < time) first = middle + 1 else end = middle
        }
        return first
    }
}
