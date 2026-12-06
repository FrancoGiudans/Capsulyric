package com.example.islandlyrics.lyrics.timing

import android.icu.text.BreakIterator
import android.icu.text.Transliterator
import java.util.Locale
import java.util.stream.Collectors

/** A preparation job owns its ICU instances. Playback frames consume the prepared ranges. */
internal class AndroidLyricTextAnalysis : LyricTextAnalysis {
    private val words = BreakIterator.getWordInstance(Locale.ROOT)
    private val graphemes = BreakIterator.getCharacterInstance(Locale.ROOT)
    private val transliterators = mutableMapOf<String, Transliterator?>()

    override fun wordBoundaries(text: String): IntArray = boundaries(words, text)

    override fun graphemeBoundaries(text: String): IntArray = boundaries(graphemes, text)

    override fun readings(original: String, words: List<String>): List<String?> {
        val japanese = original.codePoints().anyMatch { script(it) in kanaScripts }
        return words.map { word ->
            val letters = word.codePoints().filter { Character.isLetter(it) }.toArray()
            if (letters.isEmpty()) return@map word
            val scripts = letters.map(::script).toSet()
            val id = when {
                scripts.all { it == Character.UnicodeScript.LATIN } -> return@map word
                scripts.any { it in kanaScripts } && letters.all(::isKanaOrMark) -> KANA_TO_LATIN
                scripts.all { it == Character.UnicodeScript.HANGUL } -> "Hangul-Latin"
                !japanese && scripts.all { it == Character.UnicodeScript.HAN } -> "Han-Latin"
                else -> return@map null
            }
            if (id !in transliterators) {
                transliterators[id] = createTransliterator(id)
            }
            transliterators[id]?.transliterate(word)
        }
    }

    private fun createTransliterator(id: String): Transliterator? {
        if (id == KANA_TO_LATIN) {
            return runCatching { Transliterator.getInstance("Hiragana-Katakana; Katakana-Latin") }.getOrNull()
                ?: runCatching { Transliterator.getInstance("Katakana-Hiragana; Hiragana-Latin") }.getOrNull()
        }
        return runCatching { Transliterator.getInstance(id) }.getOrNull()
    }

    private fun boundaries(iterator: BreakIterator, text: String): IntArray {
        iterator.setText(text)
        return generateSequence(iterator.first()) { iterator.next().takeIf { it != BreakIterator.DONE } }
            .toList().toIntArray()
    }

    private fun isKanaOrMark(codePoint: Int): Boolean =
        script(codePoint) in kanaScripts || codePoint in kanaIterationAndSoundMarks

    private fun script(codePoint: Int): Character.UnicodeScript = Character.UnicodeScript.of(codePoint)

    private val kanaScripts = setOf(Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA)
    private val kanaIterationAndSoundMarks = setOf(0x30FC, 0x309D, 0x309E, 0x30FD, 0x30FE)

    private companion object {
        const val KANA_TO_LATIN = "Hiragana-Katakana; Katakana-Latin"
    }
}
