/*
 *
 *  * Copyright (c) 2026 FrancoGiudans
 *  *
 *  * This file is part of Capsulyric.
 *  *
 *  * Capsulyric is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * Capsulyric is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 *
 *
 */

package com.example.islandlyrics.runtime.metadata

import com.example.islandlyrics.lyrics.online.selection.MatchNormalizer
import com.example.islandlyrics.rules.FieldOrder
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import java.lang.Character.UnicodeScript

internal data class RawMediaMetadata(
    val packageName: String,
    val title: String?,
    val artist: String?,
    val album: String = "",
    val mediaId: String = "",
    val mediaUri: String = "",
    val trackNumber: Int = 0,
    val duration: Long = 0L,
    val playbackPositionMs: Long = -1L
)

internal data class ResolvedMediaMetadata(
    val title: String?,
    val artist: String?,
    val lyric: String?,
    val isDynamicLyricMode: Boolean
)

internal class MediaMetadataLyricParser {

    private data class PackageState(
        var isDynamicLyricMode: Boolean = false,
        var lastTitle: String? = null,
        var lastArtist: String? = null,
        var lastTrackSplit: ParserRuleHelper.TitleArtistResolution? = null,
        var lastDuration: Long = 0L,
        var lastAlbum: String = "",
        var lastMediaId: String = "",
        var lastMediaUri: String = "",
        var lastTrackNumber: Int = 0,
        var lastPlaybackPositionMs: Long = -1L,
        var realTitle: String? = null,
        var realArtist: String? = null
    )

    private val states = HashMap<String, PackageState>()

    fun hasState(packageName: String): Boolean = states.containsKey(packageName)

    fun restoreState(
        packageName: String,
        title: String?,
        artist: String?,
        lyricMode: Boolean,
        duration: Long
    ) {
        val state = states.getOrPut(packageName) { PackageState() }
        state.realTitle = if (lyricMode) title else null
        state.realArtist = if (lyricMode) artist else null
        state.isDynamicLyricMode = lyricMode
        state.lastDuration = duration
        state.lastArtist = artist
    }

    fun resolve(
        input: RawMediaMetadata,
        rule: ParserRule?,
        logger: ((String, String) -> Unit)? = null
    ): ResolvedMediaMetadata {
        if (rule == null || !rule.enabled) {
            states.remove(input.packageName)
            return ResolvedMediaMetadata(
                title = input.title,
                artist = input.artist,
                lyric = null,
                isDynamicLyricMode = false
            )
        }

        val pkg = input.packageName
        val rawTitle = input.title
        val rawArtist = input.artist
        val album = input.album
        val mediaId = input.mediaId
        val mediaUri = input.mediaUri
        val trackNumber = input.trackNumber
        val duration = input.duration
        val positionMs = input.playbackPositionMs

        val state = states.getOrPut(pkg) { PackageState() }
        val wasDynamicMode = state.isDynamicLyricMode
        var isDynamicLyricMode = wasDynamicMode

        val prevTitle = state.lastTitle
        val prevArtist = state.lastArtist
        val prevTrackSplit = state.lastTrackSplit
        val prevTrackTitle = prevTrackSplit?.title ?: prevTitle
        val prevTrackArtist = prevTrackSplit?.artist ?: prevArtist
        val prevDuration = state.lastDuration
        val prevAlbum = state.lastAlbum
        val prevMediaId = state.lastMediaId
        val prevMediaUri = state.lastMediaUri
        val prevTrackNumber = state.lastTrackNumber
        val prevPositionMs = state.lastPlaybackPositionMs

        // --- Anti-False-Positive Heuristics ---
        val isInstrumental = rawTitle?.contains("Instrument", ignoreCase = true) == true ||
            rawTitle?.contains("纯音乐") == true ||
            rawTitle?.contains("伴奏") == true
        // NOTE: Only compare against album, not display title.
        // On many devices (Xiaomi etc.), DISPLAY_TITLE == TITLE, making the check useless.
        val isLikelyRealTitle = album.isNotEmpty() && rawTitle == album
        val isFalsePositiveLyric = isInstrumental || isLikelyRealTitle

        val artistParse = ParserRuleHelper.parseWithRule(rawArtist ?: "", rule)
        val isRiskySeparator = rule.separatorPattern == "-" && rawArtist?.contains(" - ") != true
        val isAnomalousParse = isRiskySeparator &&
            artistParse.first.contains("/") &&
            !artistParse.second.contains("/")
        val signalAlbumMatch = album.isNotEmpty() && artistParse.first == album
        val signalSafeSeparator = !isRiskySeparator
        val isConfirmedArtistSplit = artistParse.third &&
            artistParse.first.isNotBlank() &&
            artistParse.second.isNotBlank() &&
            !isAnomalousParse &&
            (signalSafeSeparator || signalAlbumMatch)

        val titleResolution = ParserRuleHelper.resolveTitleMetadata(rawTitle.orEmpty(), rawArtist, rule)
        val qqFreeMusicTrack = if (pkg == "com.tencent.freemusic" && rawArtist != null &&
            rule.separatorPattern == "-" && rule.fieldOrder == FieldOrder.TITLE_ARTIST
        ) {
            val knownTitle = (state.realTitle ?: prevTrackSplit?.title).takeIf { rawArtist == prevArtist }
            resolveQqFreeMusicTrack(rawArtist, artistParse, titleResolution.title, knownTitle, rule)
        } else {
            null
        }
        val hasConfirmedTitleSplit = titleResolution.parsed &&
            (!ParserRuleHelper.isPlaceholderArtist(rawArtist) ||
                titleResolution.artist.equals(prevTrackSplit?.artist, ignoreCase = true))

        // --- Hard Track-Identity Change Detection ---
        val durationDiffers = duration > 0L &&
            prevDuration > 0L &&
            kotlin.math.abs(duration - prevDuration) > 1000L
        val mediaIdChanged = mediaId.isNotBlank() &&
            prevMediaId.isNotBlank() &&
            mediaId != prevMediaId
        val mediaUriChanged = mediaUri.isNotBlank() &&
            prevMediaUri.isNotBlank() &&
            mediaUri != prevMediaUri
        val trackNumberChanged = trackNumber > 0 &&
            prevTrackNumber > 0 &&
            trackNumber != prevTrackNumber
        val hardIdentityChanged = durationDiffers ||
            mediaIdChanged ||
            mediaUriChanged ||
            trackNumberChanged

        // --- STRATEGY 1: Transition Detection (highest confidence) ---
        // Some apps enter lyric mode by changing BOTH Title and Artist simultaneously,
        // where the new Artist field embeds the old Title (e.g. "RealTitle - Artist").
        val artistSplitMatchesPreviousTrack = ParserRuleHelper.extractArtistForTitle(rawArtist, prevTrackTitle, rule)
            ?.equals(prevTrackArtist, ignoreCase = true) == true
        val isLyricTransition = !hardIdentityChanged &&
            !prevTrackTitle.isNullOrEmpty() &&
            !prevTrackArtist.isNullOrEmpty() &&
            rawTitle != prevTitle &&
            rawArtist != prevArtist &&
            !isFalsePositiveLyric &&
            !hasConfirmedTitleSplit &&
            (artistSplitMatchesPreviousTrack || containsTitleReference(rawArtist, prevTrackTitle))

        val albumReferencesKnownTitle = containsTitleReference(album, prevTrackTitle) ||
            containsTitleReference(album, state.realTitle)
        val albumChanged = album.isNotBlank() &&
            prevAlbum.isNotBlank() &&
            album != prevAlbum &&
            !isLyricTransition &&
            !albumReferencesKnownTitle
        val durationDroppedToZero = prevDuration > 0L &&
            duration <= 0L &&
            rawTitle != prevTitle &&
            !isLyricTransition
        val artistChangedInDynamicMode = wasDynamicMode &&
            !prevArtist.isNullOrEmpty() &&
            !rawArtist.isNullOrEmpty() &&
            rawArtist != prevArtist &&
            !isLyricTransition &&
            !containsTitleReference(rawArtist, state.realTitle)
        val trackSwitched = hardIdentityChanged ||
            albumChanged ||
            durationDroppedToZero ||
            artistChangedInDynamicMode

        if (trackSwitched || hasConfirmedTitleSplit) {
            isDynamicLyricMode = false
            state.realTitle = null
            state.realArtist = null
        }
        if (trackSwitched) {
            logger?.invoke("Parser", "🔄 New song detected for $pkg, resetting lyric state.")
        }

        val isSameTitleWithRedundantArtist = titleResolution.parsed &&
            (titleResolution.title.equals(prevTrackTitle, ignoreCase = true) ||
                titleResolution.title.equals(state.realTitle, ignoreCase = true))

        // --- Core Dynamic Mode Detection ---
        if (qqFreeMusicTrack == null &&
            !trackSwitched &&
            !isLyricTransition &&
            !hasConfirmedTitleSplit &&
            rawTitle != prevTitle &&
            !rawTitle.isNullOrEmpty() &&
            !prevTitle.isNullOrEmpty() &&
            rawArtist == prevArtist &&
            !isFalsePositiveLyric &&
            !isSameTitleWithRedundantArtist
        ) {
            val playbackPositionReset = !isDynamicLyricMode &&
                prevPositionMs >= 5_000L &&
                positionMs in 0L..2_500L
            val hasStablePositiveDuration = duration > 0L &&
                prevDuration > 0L &&
                kotlin.math.abs(duration - prevDuration) <= 1000L
            val canEnterDynamicMode = if (rule.usesCarProtocol) {
                true
            } else {
                !playbackPositionReset &&
                    (hasStablePositiveDuration || isConfirmedArtistSplit || artistSplitMatchesPreviousTrack)
            }

            if (canEnterDynamicMode) {
                val enteringDynamicMode = !isDynamicLyricMode
                isDynamicLyricMode = true
                logger?.invoke(
                    "Parser",
                    "🔀 Title changed mid-song! Dynamic lyric mode ON. '$prevTitle' → '$rawTitle'"
                )
                if (enteringDynamicMode && state.realTitle.isNullOrEmpty()) {
                    val canRecoverFromArtist = isConfirmedArtistSplit ||
                        (rule.usesCarProtocol && artistParse.third && !isAnomalousParse)
                    if (prevTrackSplit == null && !artistSplitMatchesPreviousTrack && canRecoverFromArtist) {
                        state.realTitle = artistParse.first
                        state.realArtist = artistParse.second
                    } else {
                        state.realTitle = prevTrackTitle
                        state.realArtist = prevTrackArtist
                    }
                }
            }
        }

        var finalTitle = rawTitle
        var finalArtist = rawArtist
        var finalLyric: String? = null

        if (qqFreeMusicTrack != null) {
            finalTitle = qqFreeMusicTrack.title
            finalArtist = qqFreeMusicTrack.artist
            val isTrackHeader = MatchNormalizer.normalizeCompact(titleResolution.title) ==
                MatchNormalizer.normalizeCompact(qqFreeMusicTrack.title)
            finalLyric = rawTitle?.takeIf { it.isNotBlank() && !isTrackHeader && !isFalsePositiveLyric }
            isDynamicLyricMode = finalLyric != null
            state.realTitle = finalTitle.takeIf { isDynamicLyricMode }
            state.realArtist = finalArtist.takeIf { isDynamicLyricMode }
        } else if (isLyricTransition) {
            state.realTitle = prevTrackTitle
            state.realArtist = prevTrackArtist
            isDynamicLyricMode = true
            finalTitle = prevTrackTitle
            finalArtist = prevTrackArtist
            finalLyric = rawTitle
            logger?.invoke("Parser", "🎯 Lyric transition detected for $pkg! RealTitle='$prevTrackTitle'")
        } else if (isDynamicLyricMode) {
            val cachedTitle = state.realTitle
            val cachedArtist = state.realArtist
            if (!cachedTitle.isNullOrEmpty() && !isFalsePositiveLyric) {
                finalTitle = cachedTitle
                finalArtist = cachedArtist ?: rawArtist
                finalLyric = rawTitle
                logger?.invoke("Parser", "🎵 Dynamic lyric (cached identity): '$rawTitle'")
            } else if (!isFalsePositiveLyric) {
                if (isConfirmedArtistSplit || (rule.usesCarProtocol && artistParse.third && !isAnomalousParse)) {
                    val parsedTitle = artistParse.first
                    val parsedArtist = artistParse.second
                    state.realTitle = parsedTitle
                    state.realArtist = parsedArtist
                    finalTitle = parsedTitle
                    finalArtist = parsedArtist
                    finalLyric = rawTitle
                    logger?.invoke(
                        "Parser",
                        "🎯 Dynamic mode: parsed & cached identity from artist field. Title='$parsedTitle' Lyric='$rawTitle'"
                    )
                } else {
                    finalLyric = rawTitle
                    logger?.invoke("Parser", "🎵 Dynamic lyric (no parse, raw artist): '$rawTitle'")
                }
            }
        } else {
            // --- STRATEGY 3: Parse-based detection (fallback for other formats) ---
            if (titleResolution.parsed) {
                finalTitle = titleResolution.title
                finalArtist = titleResolution.artist
            } else if (artistParse.third && !isFalsePositiveLyric && !isAnomalousParse) {
                val allowArtistSplitFallback = isConfirmedArtistSplit &&
                    (rule.usesCarProtocol || signalAlbumMatch || rawTitle.isNullOrBlank())
                if (allowArtistSplitFallback) {
                    finalTitle = artistParse.first
                    finalArtist = artistParse.second
                    if (!rawTitle.isNullOrBlank()) {
                        finalLyric = rawTitle
                        logger?.invoke(
                            "Parser",
                            "💡 Parse-based lyric: safe=$signalSafeSeparator album=$signalAlbumMatch"
                        )
                    }
                } else if (isRiskySeparator) {
                    logger?.invoke("Parser", "🚫 Risky separator, no signals. Title='$rawTitle'")
                }
            }
        }

        // --- Save State ---
        state.lastTitle = rawTitle
        state.lastArtist = rawArtist
        state.lastTrackSplit = (qqFreeMusicTrack ?: titleResolution)
            .takeIf { it.parsed && finalLyric == null && !isDynamicLyricMode }
        state.isDynamicLyricMode = isDynamicLyricMode
        if (trackSwitched) {
            state.lastDuration = duration
            state.lastAlbum = album
            state.lastMediaId = mediaId
            state.lastMediaUri = mediaUri
            state.lastTrackNumber = trackNumber
            state.lastPlaybackPositionMs = positionMs
        } else {
            if (duration > 0L || state.lastDuration <= 0L) {
                state.lastDuration = duration
            }
            if (album.isNotBlank()) {
                state.lastAlbum = album
            }
            if (mediaId.isNotBlank()) {
                state.lastMediaId = mediaId
            }
            if (mediaUri.isNotBlank()) {
                state.lastMediaUri = mediaUri
            }
            if (trackNumber > 0) {
                state.lastTrackNumber = trackNumber
            }
            if (positionMs >= 0L) {
                state.lastPlaybackPositionMs = positionMs
            }
        }

        return ResolvedMediaMetadata(
            title = finalTitle,
            artist = finalArtist,
            lyric = finalLyric,
            isDynamicLyricMode = isDynamicLyricMode
        )
    }

    private fun resolveQqFreeMusicTrack(
        rawArtist: String,
        artistParse: Triple<String, String, Boolean>,
        currentTitle: String,
        knownTitle: String?,
        rule: ParserRule,
    ): ParserRuleHelper.TitleArtistResolution? {
        val (title, artist, parsed) = artistParse
        // QQ Free Music puts the track identity in ARTIST while TITLE rolls through the lyrics.
        // For an unanchored split, require the observed single hyphen before a Han artist name.
        if (parsed && title.isNotBlank() && artist.isNotEmpty() && rawArtist.count { it == '-' } == 1 &&
            " - " !in rawArtist && UnicodeScript.of(artist.codePointAt(0)) == UnicodeScript.HAN
        ) {
            return ParserRuleHelper.TitleArtistResolution(title, artist, parsed = true)
        }

        for (candidate in listOfNotNull(knownTitle, currentTitle)) {
            val anchoredArtist = ParserRuleHelper.extractArtistForTitle(rawArtist, candidate, rule)
            if (anchoredArtist != null) {
                return ParserRuleHelper.TitleArtistResolution(candidate.trim(), anchoredArtist, parsed = true)
            }
        }
        return null
    }

    private fun containsTitleReference(text: String?, candidateTitle: String?): Boolean {
        if (text.isNullOrEmpty() || candidateTitle.isNullOrEmpty()) return false
        return text.startsWith(candidateTitle) ||
            text.startsWith("$candidateTitle-") ||
            text.contains("$candidateTitle-") ||
            text.contains("$candidateTitle ")
    }
}
