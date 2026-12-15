/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 *
 * Capsulyric is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Capsulyric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.islandlyrics.integration.scrobble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalListeningCanonicalizerTest {

    @Test
    fun safeNormalizeUnifiesScriptWidthAndPunctuationWhilePreservingKanaAndQuotes() {
        assertEquals(
            LocalListeningCanonicalizer.safeNormalizeText("米津玄師"),
            LocalListeningCanonicalizer.safeNormalizeText("米津玄师"),
        )
        assertEquals(
            LocalListeningCanonicalizer.safeNormalizeText("It’s My Life（２０２１）"),
            LocalListeningCanonicalizer.safeNormalizeText("It's My Life(2021)"),
        )
        assertNotEquals(
            LocalListeningCanonicalizer.safeNormalizeText("はな"),
            LocalListeningCanonicalizer.safeNormalizeText("ばな"),
        )
        assertTrue(LocalListeningCanonicalizer.safeNormalizeText("「僕は...」").contains("「"))
    }

    @Test
    fun splitArtistsHonorsSeparatorsWhitelistBilingualBracketsAndPinnedRules() {
        assertEquals(
            listOf("DAOKO", "米津玄師"),
            LocalListeningCanonicalizer.splitArtists("DAOKO × 米津玄師", splitEnabled = true),
        )
        assertEquals(
            listOf("周杰伦", "费玉清"),
            LocalListeningCanonicalizer.splitArtists("周杰伦&费玉清", splitEnabled = true),
        )
        assertEquals(
            listOf("Jay Chou", "Fei Yu-Ching"),
            LocalListeningCanonicalizer.splitArtists("Jay Chou (feat. Fei Yu-Ching)", splitEnabled = true),
        )
        // Non-feat bilingual alias bracket must stay a single artist to avoid double counting.
        assertEquals(
            listOf("陈奕迅 (Eason Chan)"),
            LocalListeningCanonicalizer.splitArtists("陈奕迅 (Eason Chan)", splitEnabled = true),
        )
        // Built-in indivisible bands must not be split, even inside collaborations.
        assertEquals(
            listOf("AC/DC"),
            LocalListeningCanonicalizer.splitArtists("AC/DC", splitEnabled = true),
        )
        assertEquals(
            listOf("Earth, Wind & Fire", "BoA"),
            LocalListeningCanonicalizer.splitArtists("Earth, Wind & Fire / BoA", splitEnabled = true),
        )
        // Bare English "and" must not be blindly split.
        assertEquals(
            listOf("Florence and the Machine"),
            LocalListeningCanonicalizer.splitArtists("Florence and the Machine", splitEnabled = true),
        )
        // User-pinned manual artist rule disables splitting for that exact raw credit.
        val pinned = setOf(LocalListeningCanonicalizer.rawArtistKey("Custom / Duo").toHexLower())
        assertEquals(
            listOf("Custom / Duo"),
            LocalListeningCanonicalizer.splitArtists("Custom / Duo", splitEnabled = true, pinnedUnsplitRawKeys = pinned),
        )
        // Toggle off keeps credit intact.
        assertEquals(
            listOf("A / B"),
            LocalListeningCanonicalizer.splitArtists("A / B", splitEnabled = false),
        )
    }

    @Test
    fun versionTagsDistinguishHardVariantsFromRemaster() {
        assertTrue(LocalListeningCanonicalizer.hasHardSongVersionConflict("Lemon", null, "Lemon (Live)", null))
        assertTrue(LocalListeningCanonicalizer.hasHardSongVersionConflict("Idol", null, "Idol (TV Size)", null))
        assertTrue(LocalListeningCanonicalizer.hasHardSongVersionConflict("残響散歌", null, "残響散歌 - From THE FIRST TAKE", null))
        assertTrue(LocalListeningCanonicalizer.hasHardSongVersionConflict("Song", null, "Song (Instrumental)", null))
        assertTrue(LocalListeningCanonicalizer.hasHardSongVersionConflict("Song", null, "Song (Sped Up)", null))
        assertTrue(LocalListeningCanonicalizer.hasHardSongVersionConflict("Love Story", null, "Love Story (Taylor's Version)", null))
        // Remaster differs for auto-merge signature, but is NOT a hard conflict for suggestions.
        assertFalse(LocalListeningCanonicalizer.hasHardSongVersionConflict("Beautiful World", null, "Beautiful World (Remastered 2021)", null))
        assertTrue(LocalListeningCanonicalizer.hasRemasterDifference("Beautiful World", null, "Beautiful World (Remastered 2021)", null))
        assertNotEquals(
            LocalListeningCanonicalizer.detectSongVersion("Beautiful World", null),
            LocalListeningCanonicalizer.detectSongVersion("Beautiful World (Remastered 2021)", null),
        )
    }

    @Test
    fun completeLinkageDurationClusteringPreventsChainDrift() {
        val items = listOf(
            LocalDurationBucketItem("a", "01", 180_000L, 1, 1),
            LocalDurationBucketItem("b", "02", 187_000L, 1, 2),
            LocalDurationBucketItem("c", "03", 194_000L, 1, 3),
            LocalDurationBucketItem("u", "04", null, 1, 4),
        )
        val clusters = LocalListeningCanonicalizer.clusterByDuration(items).map { group -> group.map { it.value } }
        // tolerance at 180s = max(8s, 9s) = 9s -> 180s and 187s merge, 194s exceeds 180+9=189s -> split!
        // Unknown duration remains in its own cluster.
        assertEquals(listOf(listOf("a", "b"), listOf("c"), listOf("u")), clusters)
    }

    @Test
    fun partitionWithExclusionsIsDeterministicAndOrderIndependent() {
        val items = listOf(
            LocalDurationBucketItem("a", "aa", 200_000L, 10, 100),
            LocalDurationBucketItem("b", "bb", 200_000L, 5, 90),
            LocalDurationBucketItem("c", "cc", 200_000L, 2, 80),
        )
        val exclusions = setOf(orderedHexPair("aa", "bb"))
        val forward = LocalListeningCanonicalizer.partitionWithExclusions(items, exclusions).map { g -> g.map { it.value } }
        val reversed = LocalListeningCanonicalizer.partitionWithExclusions(items.reversed(), exclusions).map { g -> g.map { it.value } }
        assertEquals(forward, reversed)
        assertEquals(listOf(listOf("a", "c"), listOf("b")), forward)
    }

    @Test
    fun unsignedByteOrderingMatchesSqliteBlobComparison() {
        val low = byteArrayOf(0x7F.toByte())
        val high = byteArrayOf(0x80.toByte())
        assertTrue(compareUnsignedBytes(low, high) < 0)
        val (left, right) = orderedBytePair(high, low)
        assertTrue(left.contentEquals(low) && right.contentEquals(high))
    }

    @Test
    fun songSuggestionsPrioritizeIsrcFlagRemasterAndVetoHardVersions() {
        val s1 = LocalSuggestionEntity(
            kind = LocalMergeKind.SONG,
            canonicalKeyHex = "k1",
            primaryRawKeyHex = "r1",
            rawSourceKeys = setOf("r1"),
            displayName = "アイドル",
            displayArtist = "YOASOBI",
            playCount = 15,
            medianDurationMs = 213_000L,
            resolvedArtistKeys = setOf("art_yoasobi"),
            isrcs = setOf("JPU902300999"),
        )
        val s2 = LocalSuggestionEntity(
            kind = LocalMergeKind.SONG,
            canonicalKeyHex = "k2",
            primaryRawKeyHex = "r2",
            rawSourceKeys = setOf("r2"),
            displayName = "Idol",
            displayArtist = "YOASOBI",
            playCount = 4,
            medianDurationMs = 214_000L,
            resolvedArtistKeys = setOf("art_yoasobi"),
            isrcs = setOf("JPU902300999"),
        )
        val sLive = s2.copy(
            canonicalKeyHex = "k3",
            primaryRawKeyHex = "r3",
            rawSourceKeys = setOf("r3"),
            displayName = "Idol (Live)",
            isrcs = emptySet(),
        )
        val sRemasterBase = LocalSuggestionEntity(
            kind = LocalMergeKind.SONG,
            canonicalKeyHex = "k4",
            primaryRawKeyHex = "r4",
            rawSourceKeys = setOf("r4"),
            displayName = "Beautiful World",
            displayArtist = "Hikaru Utada",
            playCount = 8,
            medianDurationMs = 317_000L,
            resolvedArtistKeys = setOf("art_utada"),
        )
        val sRemaster = sRemasterBase.copy(
            canonicalKeyHex = "k5",
            primaryRawKeyHex = "r5",
            rawSourceKeys = setOf("r5"),
            displayName = "Beautiful World (Remastered 2021)",
            playCount = 3,
        )
        val sBi1 = LocalSuggestionEntity(
            kind = LocalMergeKind.SONG,
            canonicalKeyHex = "k6",
            primaryRawKeyHex = "r6",
            rawSourceKeys = setOf("r6"),
            displayName = "未行之路 The Road Not Taken",
            displayArtist = "周深",
            playCount = 6,
            medianDurationMs = 222_000L,
            resolvedArtistKeys = setOf("art_zs"),
        )
        val sBi2 = sBi1.copy(
            canonicalKeyHex = "k7",
            primaryRawKeyHex = "r7",
            rawSourceKeys = setOf("r7"),
            displayName = "未行之路",
            playCount = 2,
            medianDurationMs = 221_000L,
        )
        val list = LocalListeningCanonicalizer.findSuggestions(
            kind = LocalMergeKind.SONG,
            songs = listOf(s1, s2, sLive, sRemasterBase, sRemaster, sBi1, sBi2),
            artists = emptyList(),
            albums = emptyList(),
            excludedPairs = emptySet(),
        )
        // Highest confidence should be ISRC match; Live must be vetoed.
        assertEquals(3, list.size)
        assertEquals(LocalSuggestionConfidence.HIGH, list[0].confidence)
        assertTrue(LocalSuggestionReason.SAME_ISRC in list[0].reasons)
        assertTrue(list.any { LocalSuggestionReason.BILINGUAL_TITLE in it.reasons })
        assertTrue(list.any { LocalSuggestionReason.REMASTER_VARIANT in it.reasons && it.confidence == LocalSuggestionConfidence.REVIEW })
        assertTrue(list.none { it.left.canonicalKeyHex == "k3" || it.right.canonicalKeyHex == "k3" })

        // Excluding (r1, r2) suppresses the ISRC suggestion.
        val afterIgnore = LocalListeningCanonicalizer.findSuggestions(
            kind = LocalMergeKind.SONG,
            songs = listOf(s1, s2, sLive, sRemasterBase, sRemaster, sBi1, sBi2),
            artists = emptyList(),
            albums = emptyList(),
            excludedPairs = setOf(orderedHexPair("r1", "r2")),
        )
        assertEquals(2, afterIgnore.size)
    }

    @Test
    fun artistAndAlbumSuggestionsDetectBilingualAliasesCoOccurrenceAndEditions() {
        val a1 = LocalSuggestionEntity(LocalMergeKind.ARTIST, "a1", "ra1", setOf("ra1"), "G.E.M. 邓紫棋", playCount = 10, resolvedArtistKeys = setOf("a1"))
        val a2 = LocalSuggestionEntity(LocalMergeKind.ARTIST, "a2", "ra2", setOf("ra2"), "G.E.M.", playCount = 5, resolvedArtistKeys = setOf("a2"))
        val a3 = LocalSuggestionEntity(LocalMergeKind.ARTIST, "a3", "ra3", setOf("ra3"), "陈奕迅", playCount = 9, resolvedArtistKeys = setOf("a3"))
        val a4 = LocalSuggestionEntity(LocalMergeKind.ARTIST, "a4", "ra4", setOf("ra4"), "Eason Chan", playCount = 4, resolvedArtistKeys = setOf("a4"))
        val songCo1 = LocalSuggestionEntity(LocalMergeKind.SONG, "sc1", "rs1", setOf("rs1"), "富士山下", "陈奕迅", playCount = 3, medianDurationMs = 259_000L, resolvedArtistKeys = setOf("a3"), isrcs = setOf("HKUM70600123"))
        val songCo2 = LocalSuggestionEntity(LocalMergeKind.SONG, "sc2", "rs2", setOf("rs2"), "Under Mount Fuji", "Eason Chan", playCount = 2, medianDurationMs = 259_000L, resolvedArtistKeys = setOf("a4"), isrcs = setOf("HKUM70600123"))

        val artistSuggestions = LocalListeningCanonicalizer.findSuggestions(
            LocalMergeKind.ARTIST, listOf(songCo1, songCo2), listOf(a1, a2, a3, a4), emptyList(), emptySet()
        )
        assertTrue(artistSuggestions.any { LocalSuggestionReason.ISRC_CO_OCCURRENCE in it.reasons })
        assertTrue(artistSuggestions.any { LocalSuggestionReason.BILINGUAL_ALIAS in it.reasons })

        val alb1 = LocalSuggestionEntity(LocalMergeKind.ALBUM, "l1", "rl1", setOf("rl1"), "启示录", "G.E.M.", playCount = 12, resolvedArtistKeys = setOf("a1"))
        val alb2 = LocalSuggestionEntity(LocalMergeKind.ALBUM, "l2", "rl2", setOf("rl2"), "启示录 (Deluxe)", "G.E.M.", playCount = 4, resolvedArtistKeys = setOf("a1"))
        val albLive = LocalSuggestionEntity(LocalMergeKind.ALBUM, "l3", "rl3", setOf("rl3"), "启示录 (Live)", "G.E.M.", playCount = 3, resolvedArtistKeys = setOf("a1"))
        val albGeneric = LocalSuggestionEntity(LocalMergeKind.ALBUM, "l4", "rl4", setOf("rl4"), "Single", "G.E.M.", playCount = 2, resolvedArtistKeys = setOf("a1"))

        val albumSuggestions = LocalListeningCanonicalizer.findSuggestions(
            LocalMergeKind.ALBUM, emptyList(), emptyList(), listOf(alb1, alb2, albLive, albGeneric), emptySet()
        )
        assertEquals(1, albumSuggestions.size)
        assertTrue(LocalSuggestionReason.ALBUM_EDITION_VARIANT in albumSuggestions[0].reasons)
    }

    @Test
    fun weightedMedianDurationMatchesExactMedianAndPreservesClusterSeparation() {
        assertEquals(
            LocalListeningCanonicalizer.medianDuration(listOf(180_000L, 180_000L, 240_000L, 300_000L)),
            LocalListeningCanonicalizer.weightedMedianDuration(mapOf(180_000L to 2L, 240_000L to 1L, 300_000L to 1L)),
        )
        assertEquals(
            LocalListeningCanonicalizer.medianDuration(listOf(180_000L, 240_000L, 240_000L)),
            LocalListeningCanonicalizer.weightedMedianDuration(mapOf(180_000L to 1L, 240_000L to 2L)),
        )
        assertEquals(null, LocalListeningCanonicalizer.weightedMedianDuration(mapOf(0L to 5L)))

        assertEquals(
            listOf("AC/DC", "Earth, Wind & Fire"),
            LocalListeningCanonicalizer.splitArtists("AC/DC & Earth, Wind & Fire", splitEnabled = true),
        )

        val rawSet = setOf("rk1", "rk2")
        val shortKey = LocalListeningCanonicalizer.autoCanonicalKey(LocalMergeKind.SONG, "song@180000", rawSet)
        val longKey = LocalListeningCanonicalizer.autoCanonicalKey(LocalMergeKind.SONG, "song@270000", rawSet)
        assertTrue(!shortKey.contentEquals(longKey))
    }

    @Test
    fun toHexLowerMatchesFormattedHexForAllByteValuesAndDigests() {
        assertEquals("", byteArrayOf().toHexLower())
        val allBytes = ByteArray(256) { it.toByte() }
        val expected = allBytes.joinToString("") { "%02x".format(it) }
        assertEquals(expected, allBytes.toHexLower())

        val digest = LocalListeningCanonicalizer.sha256("song:raw:hello\u0000world")
        assertEquals(digest.joinToString("") { "%02x".format(it) }, digest.toHexLower())
    }

    @Test
    fun computeLocalMergeSummaryCountsSuggestionsOutsideSqlite() {
        val songA = LocalSuggestionEntity(
            kind = LocalMergeKind.SONG,
            canonicalKeyHex = "s1",
            primaryRawKeyHex = "rs1",
            rawSourceKeys = setOf("rs1"),
            displayName = "アイドル",
            displayArtist = "YOASOBI",
            playCount = 10,
            medianDurationMs = 213_000L,
            resolvedArtistKeys = setOf("a_yoasobi"),
            isrcs = setOf("JPU902300999"),
        )
        val songB = songA.copy(
            canonicalKeyHex = "s2",
            primaryRawKeyHex = "rs2",
            rawSourceKeys = setOf("rs2"),
            displayName = "Idol",
            playCount = 4,
            medianDurationMs = 214_000L,
        )
        val artistA = LocalSuggestionEntity(
            kind = LocalMergeKind.ARTIST,
            canonicalKeyHex = "a1",
            primaryRawKeyHex = "ra1",
            rawSourceKeys = setOf("ra1"),
            displayName = "G.E.M. 邓紫棋",
            playCount = 8,
            resolvedArtistKeys = setOf("a1"),
        )
        val artistB = LocalSuggestionEntity(
            kind = LocalMergeKind.ARTIST,
            canonicalKeyHex = "a2",
            primaryRawKeyHex = "ra2",
            rawSourceKeys = setOf("ra2"),
            displayName = "G.E.M.",
            playCount = 5,
            resolvedArtistKeys = setOf("a2"),
        )
        val albumA = LocalSuggestionEntity(
            kind = LocalMergeKind.ALBUM,
            canonicalKeyHex = "b1",
            primaryRawKeyHex = "rb1",
            rawSourceKeys = setOf("rb1"),
            displayName = "启示录",
            displayArtist = "G.E.M.",
            playCount = 12,
            resolvedArtistKeys = setOf("a1"),
        )
        val albumB = albumA.copy(
            canonicalKeyHex = "b2",
            primaryRawKeyHex = "rb2",
            rawSourceKeys = setOf("rb2"),
            displayName = "启示录 (Deluxe)",
            playCount = 3,
        )
        val summary = computeLocalMergeSummary(
            LocalMergeSummaryInput(
                manualGroupCount = 2,
                songs = listOf(songA, songB),
                artists = listOf(artistA, artistB),
                albums = listOf(albumA, albumB),
                exclusions = emptyMap(),
            )
        )
        assertEquals(LocalMergeSummary(manualGroupCount = 2, suggestionCount = 3), summary)
    }
}
