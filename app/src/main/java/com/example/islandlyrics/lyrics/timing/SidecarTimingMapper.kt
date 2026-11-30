package com.example.islandlyrics.lyrics.timing

import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SharedTranslation
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SyllableInfo
import java.text.Normalizer
import java.util.Locale
import kotlin.math.sqrt

internal interface LyricTextAnalysis {
    fun wordBoundaries(text: String): IntArray
    fun graphemeBoundaries(text: String): IntArray
    fun readings(original: String, words: List<String>): List<String?>
}

internal data class TimingSlice(
    val startMs: Double,
    val endMs: Double,
    val startFraction: Float = 0f,
    val endFraction: Float = 1f,
)

internal data class TimedTextRange(
    val startOffset: Int,
    val endOffset: Int,
    val slices: List<TimingSlice>,
) {
    val startMs: Double get() = slices.first().startMs
    val endMs: Double get() = slices.last().endMs

    fun fractionAt(positionMs: Long): Float {
        var completed = 0f
        for (slice in slices) {
            if (positionMs < slice.startMs) return completed
            if (positionMs < slice.endMs) {
                val fraction = (positionMs - slice.startMs) / (slice.endMs - slice.startMs)
                return slice.startFraction + (slice.endFraction - slice.startFraction) * fraction.toFloat()
            }
            completed = slice.endFraction
        }
        return completed
    }
}

internal class TimedSidecarText(
    val text: String,
    val ranges: List<TimedTextRange>,
    val graphemes: IntArray,
) {
    val endMs: Double get() = ranges.last().endMs

    fun currentRange(positionMs: Long): TimedTextRange? = ranges.lastOrNull { positionMs >= it.startMs }

    fun graphemeAt(range: TimedTextRange, positionMs: Long): IntRange {
        val first = graphemes.binarySearch(range.startOffset)
        val end = graphemes.binarySearch(range.endOffset)
        val index = first + ((end - first) * range.fractionAt(positionMs)).toInt().coerceAtMost(end - first - 1)
        return graphemes[index] until graphemes[index + 1]
    }
}

internal data class LineSidecarTimings(val translation: TimedSidecarText?, val romanization: TimedSidecarText?)

/** Timing belongs to the accepted parsed lyrics in memory, never to a cached lyric document. */
class SidecarTimingIndex private constructor(
    private val entries: Map<LineKey, LineSidecarTimings>,
    private val sharedTranslations: Map<SharedTranslation, TimedSidecarText> = emptyMap(),
) {
    internal fun forLine(line: LyricLine?): LineSidecarTimings? = line?.let {
        forLine(it.text, it.startTime, it.endTime, it.syllables, it.translation, it.roma, it.sharedTranslation)
    }

    internal fun forSharedTranslation(shared: SharedTranslation): TimedSidecarText? = sharedTranslations[shared]

    internal fun forLine(
        text: String,
        startTime: Long,
        endTime: Long,
        syllables: List<SyllableInfo>?,
        translation: String?,
        romanization: String?,
        shared: SharedTranslation? = null,
    ): LineSidecarTimings? {
        if (syllables.isNullOrEmpty()) return null
        val line = entries[key(text, startTime, endTime, syllables, translation, romanization)]
        val sharedTiming = shared?.takeIf { it.text == translation }?.let(::forSharedTranslation)
        return if (sharedTiming == null) line else LineSidecarTimings(sharedTiming, line?.romanization)
    }

    private data class LineKey(
        val text: String,
        val startTime: Long,
        val endTime: Long,
        val syllables: List<SyllableInfo>,
        val translation: String?,
        val romanization: String?,
    )

    internal companion object {
        val EMPTY = SidecarTimingIndex(emptyMap())

        fun prepare(
            lines: List<LyricLine>,
            analysis: LyricTextAnalysis,
            receiveTranslation: Boolean,
            receiveRomanization: Boolean,
            checkCancellation: () -> Unit,
        ): SidecarTimingIndex {
            val shared = buildMap {
                if (receiveTranslation) {
                    val groups = lines.filter { it.sharedTranslation != null }.groupBy { checkNotNull(it.sharedTranslation) }
                    for ((group, members) in groups) {
                        checkCancellation()
                        SidecarTimingMapper.mapSharedTranslation(group, members, analysis)?.let { put(group, it) }
                    }
                }
            }
            val entries = buildMap {
                for (line in lines) {
                    checkCancellation()
                    val syllables = line.syllables ?: continue
                    val timing = SidecarTimingMapper.map(line, analysis, receiveTranslation, receiveRomanization) ?: continue
                    put(key(line.text, line.startTime, line.endTime, syllables, line.translation, line.roma), timing)
                }
            }
            return if (entries.isEmpty() && shared.isEmpty()) EMPTY else SidecarTimingIndex(entries, shared)
        }

        private fun key(
            text: String,
            startTime: Long,
            endTime: Long,
            syllables: List<SyllableInfo>,
            translation: String?,
            romanization: String?,
        ) = LineKey(
            text, startTime, endTime, syllables,
            translation?.takeIf(String::isNotBlank), romanization?.takeIf(String::isNotBlank),
        )
    }
}

internal object SidecarTimingMapper {
    private const val MIN_ESTIMATED_STEP_MS = 200L
    private const val MAX_ALIGNMENT_CELLS = 64_000L

    private data class TextRange(val start: Int, val end: Int)
    private data class SourceWord(val timing: SyllableInfo, val offset: Int)
    private data class Anchor(val source: Int, val target: Int)
    private data class Spelling(val text: String, val offsets: Map<Int, Int>)

    fun map(
        line: LyricLine,
        analysis: LyricTextAnalysis,
        receiveTranslation: Boolean = true,
        receiveRomanization: Boolean = true,
    ): LineSidecarTimings? {
        val translation = line.translation?.takeIf { receiveTranslation && line.sharedTranslation == null && it.hasWordText() }
        val romanization = line.roma?.takeIf { receiveRomanization && it.hasWordText() }
        if (translation == null && romanization == null) return null
        val syllables = line.syllables?.takeIf { it.size >= 2 } ?: return null
        val sourceText = syllables.joinToString("") { it.text }
        val words = sourceWords(line, syllables, sourceText)?.takeIf { it.size >= 2 } ?: return null
        val source = words.map { it.timing }
        val identical = if (translation == line.text || romanization == line.text) {
            mapIdenticalText(line.text, sourceText, words, analysis)
        } else null
        return LineSidecarTimings(
            translation = translation?.let {
                identical?.takeIf { exact -> exact.text == it } ?: mapText(it, source, analysis, null)
            },
            romanization = romanization?.let {
                if (identical?.text == it) return@let identical
                val readings = analysis.readings(line.text, source.map { word -> word.text })
                mapText(it, source, analysis, readings.takeIf { it.size == source.size })
            },
        ).takeIf { it.translation != null || it.romanization != null }
    }

    internal fun mapSharedTranslation(
        shared: SharedTranslation,
        members: List<LyricLine>,
        analysis: LyricTextAnalysis,
    ): TimedSidecarText? {
        if (members.size < 2 || members.map { it.startTime } != shared.memberStarts ||
            members.any { it.translation != shared.text } || !shared.text.hasWordText()
        ) return null
        val source = buildList {
            for ((index, line) in members.withIndex()) {
                val syllables = line.syllables ?: return null
                val end = minOf(line.endTime, members.getOrNull(index + 1)?.startTime ?: shared.endTime)
                val words = sourceWords(line.copy(endTime = end), syllables)?.takeIf { it.size >= 2 } ?: return null
                addAll(words.map { it.timing })
            }
        }
        return mapText(shared.text, source, analysis, null)
    }

    private fun sourceWords(
        line: LyricLine,
        syllables: List<SyllableInfo>,
        sourceText: String = syllables.joinToString("") { it.text },
    ): List<SourceWord>? {
        if (line.startTime < 0 || line.endTime <= line.startTime) return null
        if (sungText(sourceText) != sungText(line.text)) return null

        val words = mutableListOf<SourceWord>()
        var offset = 0
        for (part in syllables) {
            val partOffset = offset
            offset += part.text.length
            if (!part.text.hasWordText() || part.startTime < 0 || part.endTime < part.startTime) continue
            val start = maxOf(line.startTime, part.startTime)
            val end = minOf(line.endTime, part.endTime)
            if (end < start) continue
            val previous = words.lastOrNull()
            if (previous != null && start == previous.timing.startTime) {
                val timing = previous.timing
                words[words.lastIndex] = previous.copy(
                    timing = timing.copy(endTime = maxOf(timing.endTime, end), text = timing.text + part.text),
                )
            } else {
                words += SourceWord(SyllableInfo(start, end, part.text), partOffset)
            }
        }
        val usable = words.filter { it.timing.endTime > it.timing.startTime }
        if (usable.zipWithNext().any { (first, second) -> first.timing.startTime >= second.timing.startTime }) {
            return null
        }
        return usable.mapIndexed { index, word ->
            val nextStart = usable.getOrNull(index + 1)?.timing?.startTime ?: line.endTime
            word.copy(timing = word.timing.copy(endTime = minOf(word.timing.endTime, nextStart)))
        }
    }

    private fun mapIdenticalText(
        text: String,
        sourceText: String,
        source: List<SourceWord>,
        analysis: LyricTextAnalysis,
    ): TimedSidecarText? {
        val graphemes = analysis.graphemeBoundaries(text)
        val offsets = if (text == sourceText) {
            source.map { it.offset }
        } else {
            val target = spelling(text, graphemes, ::sungText)
            val boundaries = analysis.graphemeBoundaries(sourceText)
            var index = 0
            var normalizedOffset = 0
            source.map { word ->
                while (boundaries[index] < word.offset) {
                    normalizedOffset += sungText(sourceText.substring(boundaries[index], boundaries[index + 1])).length
                    index++
                }
                if (boundaries[index] != word.offset) return null
                target.offsets[normalizedOffset] ?: return null
            }
        }
        if (offsets.any { graphemes.binarySearch(it) < 0 } ||
            offsets.zipWithNext().any { (first, second) -> first >= second }
        ) return null
        val ranges = source.mapIndexed { index, word ->
            val start = if (index == 0) 0 else offsets[index]
            exactRange(TextRange(start, offsets.getOrNull(index + 1) ?: text.length), word.timing)
        }
        return TimedSidecarText(text, ranges, graphemes)
    }

    private fun mapText(
        text: String,
        source: List<SyllableInfo>,
        analysis: LyricTextAnalysis,
        readings: List<String?>?,
    ): TimedSidecarText? {
        val graphemes = analysis.graphemeBoundaries(text)
        val starts = analysis.wordBoundaries(text).asList().zipWithNext().mapNotNull { (start, end) ->
            start.takeIf { graphemes.binarySearch(start) >= 0 && text.substring(start, end).hasWordText() }
        }
        if (starts.isEmpty()) return null
        val words = starts.mapIndexed { index, start ->
            TextRange(if (index == 0) 0 else start, starts.getOrNull(index + 1) ?: text.length)
        }
        val ranges = readings?.let { alignRomanization(text, source, words, it, graphemes) }
            ?: project(text, words, source, graphemes)
        if (ranges.firstOrNull()?.startOffset != 0 || ranges.lastOrNull()?.endOffset != text.length ||
            ranges.zipWithNext().any { (first, second) -> first.endOffset != second.startOffset }
        ) return null
        return TimedSidecarText(text, ranges, graphemes)
    }

    private fun alignRomanization(
        text: String,
        source: List<SyllableInfo>,
        words: List<TextRange>,
        readings: List<String?>,
        graphemes: IntArray,
    ): List<TimedTextRange>? {
        val pinyin = source.any { word -> word.text.codePoints().anyMatch { Character.UnicodeScript.of(it) == Character.UnicodeScript.HAN } } &&
            source.none { word -> word.text.codePoints().anyMatch { isKana(it) } }
        val normalizedReadings = readings.map { it?.let { reading -> canonical(reading, pinyin) }.orEmpty() }
        val spelling = romanizedSpelling(text, graphemes, pinyin)
        if (normalizedReadings.none(String::isEmpty)) {
            val joined = normalizedReadings.joinToString("")
            val match = spelling.text.indexOf(joined)
            if (match >= 0 && spelling.text.indexOf(joined, match + 1) < 0) {
                exactRomanizationBlock(source, words, normalizedReadings, spelling, match)?.let { return it }
            }
        }

        val targetWords = words.map { canonical(text.substring(it.start, it.end), pinyin) }
        val anchors = unambiguousMatches(normalizedReadings, targetWords)
        if (anchors.isEmpty()) return null
        val result = mutableListOf<TimedTextRange>()
        var sourceIndex = 0
        var targetIndex = 0
        for (anchor in anchors + Anchor(source.size, words.size)) {
            if (targetIndex < anchor.target) {
                val unmatched = words.subList(targetIndex, anchor.target)
                if (sourceIndex == anchor.source) {
                    val boundary = source.getOrNull(anchor.source)?.startTime ?: source.last().endTime
                    result += untimedRange(TextRange(unmatched.first().start, unmatched.last().end), boundary)
                } else {
                    result += project(text, unmatched, source.subList(sourceIndex, anchor.source), graphemes)
                }
            }
            if (anchor.source == source.size) break
            result += exactRange(words[anchor.target], source[anchor.source])
            sourceIndex = anchor.source + 1
            targetIndex = anchor.target + 1
        }
        return result
    }

    private fun exactRomanizationBlock(
        source: List<SyllableInfo>,
        words: List<TextRange>,
        readings: List<String>,
        spelling: Spelling,
        match: Int,
    ): List<TimedTextRange>? {
        var position = match
        val ranges = readings.mapIndexed { index, reading ->
            val start = spelling.offsets[position] ?: return null
            position += reading.length
            val end = spelling.offsets[position] ?: return null
            exactRange(TextRange(start, end), source[index])
        }
        val start = ranges.first().startOffset
        val end = ranges.last().endOffset
        if (words.none { it.start == start } || words.none { it.end == end }) return null
        return buildList {
            if (start > 0) add(untimedRange(TextRange(0, start), source.first().startTime))
            addAll(ranges)
            if (end < words.last().end) {
                add(untimedRange(TextRange(end, words.last().end), source.last().endTime))
            }
        }
    }

    private fun romanizedSpelling(text: String, boundaries: IntArray, pinyin: Boolean): Spelling =
        spelling(text, boundaries) { start, end ->
            val grapheme = text.substring(start, end)
            val tone = grapheme.length == 1 && grapheme[0] in '1'..'5'
            val beforeTone = text.getOrNull(start - 1)
            val uColon = pinyin && grapheme.equals("u", ignoreCase = true) && text.getOrNull(end) == ':'
            val afterUColon = pinyin && beforeTone == ':' && text.getOrNull(start - 2)?.lowercaseChar() == 'u'
            when {
                uColon -> "v"
                pinyin && tone && (afterUColon || (beforeTone != null &&
                    (beforeTone.isLetter() || Character.getType(beforeTone) == Character.NON_SPACING_MARK.toInt()))) -> ""
                else -> canonical(grapheme, false)
            }
        }

    private fun spelling(text: String, boundaries: IntArray, normalize: (String) -> String): Spelling =
        spelling(text, boundaries) { start, end -> normalize(text.substring(start, end)) }

    private fun spelling(text: String, boundaries: IntArray, normalize: (Int, Int) -> String): Spelling {
        val offsets = mutableMapOf(0 to 0)
        val normalized = buildString {
            for (index in 0 until boundaries.lastIndex) {
                val start = boundaries[index]
                val end = boundaries[index + 1]
                val part = normalize(start, end)
                if (part.isEmpty()) continue
                if (isNotEmpty()) offsets[length] = start
                append(part)
            }
            offsets[length] = text.length
        }
        return Spelling(normalized, offsets)
    }

    private fun canonical(value: String, pinyin: Boolean): String {
        val decomposed = Normalizer.normalize(value.lowercase(Locale.ROOT).replace("u:", "ü"), Normalizer.Form.NFKD)
            .replace("u\u0308", "v")
        val withoutToneNumbers = if (pinyin) decomposed.replace(pinyinTone, "") else decomposed
        return buildString {
            withoutToneNumbers.codePoints()
                .filter { Character.UnicodeScript.of(it) == Character.UnicodeScript.LATIN || Character.isDigit(it) }
                .forEach { appendCodePoint(it) }
        }
    }

    private val pinyinTone = Regex("(?<=[a-z\\p{M}])[1-5](?=[a-z\\s\\p{Punct}]|$)")

    /** Retain only matches made at the same location in every optimal ordered alignment. */
    private fun unambiguousMatches(source: List<String>, target: List<String>): List<Anchor> {
        val n = source.size
        val m = target.size
        if (n.toLong() * m > MAX_ALIGNMENT_CELLS) return emptyList()
        val before = Array(n + 1) { IntArray(m + 1) }
        val after = Array(n + 1) { IntArray(m + 1) }
        fun match(i: Int, j: Int) = source[i].isNotEmpty() && source[i] == target[j]
        for (i in 0 until n) for (j in 0 until m) {
            before[i + 1][j + 1] = if (match(i, j)) before[i][j] + 1 else maxOf(before[i + 1][j], before[i][j + 1])
        }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0) {
            after[i][j] = if (match(i, j)) after[i + 1][j + 1] + 1 else maxOf(after[i + 1][j], after[i][j + 1])
        }
        val best = after[0][0]
        return buildList {
            for (i in 0 until n) {
                if ((0..m).any { j -> before[i][j] + after[i + 1][j] == best }) continue
                val targetIndex = (0 until m).singleOrNull { j ->
                    match(i, j) && before[i][j] + 1 + after[i + 1][j + 1] == best
                }
                if (targetIndex != null) add(Anchor(i, targetIndex))
            }
        }
    }

    private fun exactRange(range: TextRange, word: SyllableInfo) = TimedTextRange(
        range.start, range.end, listOf(TimingSlice(word.startTime.toDouble(), word.endTime.toDouble())),
    )

    // Text for which there is no source audio joins an adjacent boundary without advancing during a gap.
    private fun untimedRange(range: TextRange, boundary: Long) = TimedTextRange(
        range.start, range.end, listOf(TimingSlice(boundary.toDouble(), boundary.toDouble())),
    )

    private fun project(
        text: String,
        words: List<TextRange>,
        source: List<SyllableInfo>,
        graphemes: IntArray,
    ): List<TimedTextRange> {
        val groupableWords = joinTitlesToNames(text, words)
        val spokenMs = source.sumOf { it.endTime - it.startTime }
        val maxUnits = minOf(
            groupableWords.size.toLong(), source.size.toLong(), (spokenMs / MIN_ESTIMATED_STEP_MS).coerceAtLeast(1L),
        ).toInt()
        val units = groupWords(text, groupableWords, maxUnits)
        val sourceMass = cumulativeWeights(source.map { sqrt((it.endTime - it.startTime).toDouble()) })
        val targetMass = cumulativeWeights(units.map { unit ->
            val first = graphemes.binarySearch(unit.start)
            val end = graphemes.binarySearch(unit.end)
            val readable = (first until end).count { text.substring(graphemes[it], graphemes[it + 1]).hasWordText() }
            sqrt(readable.coerceAtLeast(1).toDouble())
        })
        val total = sourceMass.last()
        val scale = total / targetMass.last()
        val precision = Math.ulp(total) * 8
        val slices = List(units.size) { mutableListOf<TimingSlice>() }
        var i = 0
        var j = 0
        while (i < source.size && j < units.size) {
            val sourceStart = sourceMass[i]
            val sourceEnd = sourceMass[i + 1]
            val targetStart = targetMass[j] * scale
            val targetEnd = if (j == units.lastIndex) total else targetMass[j + 1] * scale
            val start = maxOf(sourceStart, targetStart)
            val end = minOf(sourceEnd, targetEnd)
            if (end - start > precision) {
                val word = source[i]
                val duration = word.endTime - word.startTime
                val startMs = word.startTime + duration * (start - sourceStart) / (sourceEnd - sourceStart)
                val endMs = word.startTime + duration * (end - sourceStart) / (sourceEnd - sourceStart)
                if (endMs > startMs) {
                    slices[j] += TimingSlice(
                        startMs, endMs,
                        ((start - targetStart) / (targetEnd - targetStart)).toFloat(),
                        ((end - targetStart) / (targetEnd - targetStart)).toFloat(),
                    )
                }
            }
            if (sourceEnd <= targetEnd + precision) i++
            if (targetEnd <= sourceEnd + precision) j++
        }
        return units.zip(slices).mapNotNull { (unit, parts) ->
            if (parts.isEmpty()) return@mapNotNull null
            parts[0] = parts.first().copy(startFraction = 0f)
            parts[parts.lastIndex] = parts.last().copy(endFraction = 1f)
            TimedTextRange(unit.start, unit.end, parts.toList())
        }
    }

    private fun groupWords(text: String, words: List<TextRange>, limit: Int): List<TextRange> {
        if (words.size <= limit) return words
        var start = 0
        return List(limit) { index ->
            val remaining = limit - index - 1
            val ideal = start + (words.size - start + remaining) / (remaining + 1)
            val end = if (remaining == 0) {
                words.size
            } else {
                (maxOf(start + 1, ideal - 1)..minOf(words.size - remaining, ideal + 1))
                    .filter { boundary ->
                        val word = words[boundary - 1]
                        val part = text.substring(word.start, word.end)
                        '\n' in part || part.trimEnd().trimEnd(')', '）', '"', '”', '»')
                            .lastOrNull()?.let { it in ",.!?;:，。！？；：、" } == true
                    }
                    .minByOrNull { kotlin.math.abs(it - ideal) } ?: ideal
            }
            TextRange(words[start].start, words[end - 1].end).also { start = end }
        }
    }

    private val abbreviatedTitles = Regex("(?iu)(?<![\\p{L}\\p{N}])(?:mr|mrs|ms|dr|prof|sr|jr|rev)\\.\\h*$")

    private fun joinTitlesToNames(text: String, words: List<TextRange>): List<TextRange> = buildList {
        for (word in words) {
            val previous = lastOrNull()
            if (previous != null && Character.isLetter(text.codePointAt(word.start)) &&
                abbreviatedTitles.containsMatchIn(text.substring(previous.start, previous.end))
            ) {
                this[lastIndex] = TextRange(previous.start, word.end)
            } else {
                add(word)
            }
        }
    }

    private fun cumulativeWeights(weights: List<Double>): DoubleArray = DoubleArray(weights.size + 1).apply {
        for (index in weights.indices) this[index + 1] = this[index] + weights[index]
    }

    private fun String.hasWordText() = codePoints().anyMatch { Character.isLetterOrDigit(it) }

    private val nonSungCharacters = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    private fun sungText(text: String): String = nonSungCharacters.replace(
        Normalizer.normalize(text, Normalizer.Form.NFC), "",
    )

    private fun isKana(codePoint: Int): Boolean = when (Character.UnicodeScript.of(codePoint)) {
        Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA -> true
        else -> false
    }
}
