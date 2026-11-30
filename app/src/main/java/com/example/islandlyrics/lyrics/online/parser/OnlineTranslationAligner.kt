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

    fun align(
        main: List<LyricLine>,
        donor: List<TranslationReferenceLine>,
        translations: Map<Long, String>,
        toleranceMs: Long,
    ): Map<Int, Binding> {
        if (main.isEmpty() || donor.isEmpty() || translations.isEmpty()) return emptyMap()
        val mainStarts = main.map { it.startTime }
        if (mainStarts.zipWithNext().any { (a, b) -> a > b } ||
            donor.zipWithNext().any { (a, b) -> a.startTime > b.startTime }
        ) return emptyMap()

        val mainText = main.map { matchingText(it.text) }
        val donorText = donor.map { matchingText(it.text) }
        val uniqueMain = uniqueTextIndices(mainText)
        val uniqueDonor = uniqueTextIndices(donorText)
        val anchors = uncrossed(donorText.mapIndexed { index, text ->
            uniqueMain[text]?.takeIf {
                uniqueDonor[text] == index && main[it].endTime > main[it].startTime &&
                    donor[index].endTime > donor[index].startTime
            }?.let { Match(it) }
        })
        val offsets = anchors.mapIndexedNotNull { index, match ->
            match?.let { mainStarts[it.first] - donor[index].startTime }
        }.sorted()
        val offset = offsets.getOrNull(offsets.size / 2)?.takeIf { median ->
            val agreeing = offsets.count { abs(it - median) <= toleranceMs }
            agreeing >= 2 && agreeing > offsets.size / 2
        } ?: 0L
        val timedAnchors = anchors.mapIndexed { index, match ->
            match?.takeIf { abs(mainStarts[it.first] - donor[index].startTime - offset) <= toleranceMs }
        }

        val upperBounds = IntArray(donor.size)
        var upper = main.lastIndex
        for (index in donor.indices.reversed()) {
            upperBounds[index] = upper
            timedAnchors[index]?.let { upper = it.first - 1 }
        }
        val donorStartCounts = donor.groupingBy { it.startTime }.eachCount()
        val donorStarts = donorStartCounts.keys.toList()
        val translationStarts = translations.keys.sorted()
        var lower = 0
        val proposed = donor.mapIndexed { index, reference ->
            val anchor = timedAnchors[index]
            val text = donorText[index]
            val attached = if (donorStartCounts[reference.startTime] != 1) null else {
                translationStarts.nearest(reference.startTime, toleranceMs)
                    ?.takeIf { donorStarts.nearest(it, toleranceMs) == reference.startTime }
                    ?.let(translations::get)
            }
            val match = if (text.isEmpty() || reference.endTime <= reference.startTime) null else attached?.let {
                (anchor ?: findMatch(
                    main, mainStarts, mainText, reference, text, offset, toleranceMs, lower, upperBounds[index],
                ))?.let { match -> match to it }
            }
            if (anchor != null) lower = anchor.last + 1
            match
        }
        val accepted = uncrossed(proposed.map { it?.first })
        return buildMap {
            for ((index, match) in accepted.withIndex()) {
                if (match == null) continue
                val text = checkNotNull(proposed[index]).second
                val shared = if (match.first == match.last) null else SharedTranslation(
                    text = text,
                    memberStarts = mainStarts.subList(match.first, match.last + 1).toList(),
                    endTime = main[match.last].endTime,
                )
                val binding = Binding(text, shared)
                for (member in match.first..match.last) put(member, binding)
            }
        }
    }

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
    ): Match? {
        val targetStart = reference.startTime + offset
        val targetEnd = reference.endTime + offset
        val firstPossible = starts.lowerBound(targetStart - toleranceMs).coerceAtLeast(lower)
        var match: Match? = null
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
                    ) break
                    if (match != null) return null
                    match = Match(first, last)
                    break
                }
            }
        }
        return match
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
        Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT).codePoints().forEach { codePoint ->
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
