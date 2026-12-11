package com.example.islandlyrics.runtime.metadata

import com.example.islandlyrics.rules.FieldOrder
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaMetadataLyricParserTest {

    private fun universalRule(pkg: String = "com.luna.music"): ParserRule =
        ParserRuleHelper.createDefaultRule(pkg).copy(
            usesCarProtocol = false,
            separatorPattern = "-",
            fieldOrder = FieldOrder.TITLE_ARTIST
        )

    private fun carProtocolRule(pkg: String = "com.miui.player"): ParserRule =
        ParserRule(
            packageName = pkg,
            enabled = true,
            usesCarProtocol = true,
            separatorPattern = "-",
            fieldOrder = FieldOrder.TITLE_ARTIST
        )

    @Test
    fun universalRule_sameArtistDynamicLyricsWithStablePositiveDuration_recoversTitleAndArtist() {
        val parser = MediaMetadataLyricParser()
        val rule = universalRule("com.luna.music")

        val frame1 = parser.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "晴天",
                artist = "周杰伦",
                duration = 269_000L,
                playbackPositionMs = 0L
            ),
            rule
        )
        assertEquals("晴天", frame1.title)
        assertEquals("周杰伦", frame1.artist)
        assertNull(frame1.lyric)
        assertFalse(frame1.isDynamicLyricMode)

        val frame2 = parser.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "故事的小黄花",
                artist = "周杰伦",
                duration = 269_000L,
                playbackPositionMs = 15_000L
            ),
            rule
        )
        assertEquals("晴天", frame2.title)
        assertEquals("周杰伦", frame2.artist)
        assertEquals("故事的小黄花", frame2.lyric)
        assertTrue(frame2.isDynamicLyricMode)

        val frame3 = parser.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "从出生那年就飘着",
                artist = "周杰伦",
                duration = 269_000L,
                playbackPositionMs = 19_000L
            ),
            rule
        )
        assertEquals("晴天", frame3.title)
        assertEquals("周杰伦", frame3.artist)
        assertEquals("从出生那年就飘着", frame3.lyric)
        assertTrue(frame3.isDynamicLyricMode)
    }

    @Test
    fun universalRule_lyricTransitionWithEmbeddedTitleInArtist_recoversTitleEvenWithZeroDuration() {
        val parser = MediaMetadataLyricParser()
        val rule = universalRule("com.luna.music")

        val frame1 = parser.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "晴天",
                artist = "周杰伦",
                duration = 0L
            ),
            rule
        )
        assertEquals("晴天", frame1.title)
        assertEquals("周杰伦", frame1.artist)
        assertFalse(frame1.isDynamicLyricMode)

        val frame2 = parser.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "故事的小黄花",
                artist = "晴天 - 周杰伦",
                duration = 0L
            ),
            rule
        )
        assertEquals("晴天", frame2.title)
        assertEquals("周杰伦", frame2.artist)
        assertEquals("故事的小黄花", frame2.lyric)
        assertTrue(frame2.isDynamicLyricMode)

        val frame3 = parser.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "从出生那年就飘着",
                artist = "晴天 - 周杰伦",
                duration = 0L
            ),
            rule
        )
        assertEquals("晴天", frame3.title)
        assertEquals("周杰伦", frame3.artist)
        assertEquals("从出生那年就飘着", frame3.lyric)
        assertTrue(frame3.isDynamicLyricMode)
    }

    @Test
    fun dynamicLyricsKeepPreviouslySplitTitleAndArtist() {
        val parser = MediaMetadataLyricParser()
        val rule = universalRule()
        val track = RawMediaMetadata(rule.packageName, "晴天 - 周杰伦", "周杰伦", duration = 269_000L)
        val initial = parser.resolve(track, rule)
        assertEquals("晴天", initial.title)
        assertEquals("周杰伦", initial.artist)

        val lyric = parser.resolve(track.copy(title = "故事的小黄花"), rule)
        assertEquals("晴天", lyric.title)
        assertEquals("周杰伦", lyric.artist)
        assertEquals("故事的小黄花", lyric.lyric)
        assertTrue(lyric.isDynamicLyricMode)
    }

    @Test
    fun lyricTransitionUsesConfiguredArtistFirstOrderWithPreviouslySplitTitle() {
        val parser = MediaMetadataLyricParser()
        val rule = universalRule().copy(separatorPattern = " | ", fieldOrder = FieldOrder.ARTIST_TITLE)
        val track = RawMediaMetadata(rule.packageName, "周杰伦 | 晴天", null)
        parser.resolve(track, rule)

        val lyric = parser.resolve(track.copy(title = "故事的小黄花", artist = "周杰伦 | 晴天"), rule)
        assertEquals("晴天", lyric.title)
        assertEquals("周杰伦", lyric.artist)
        assertEquals("故事的小黄花", lyric.lyric)
        assertTrue(lyric.isDynamicLyricMode)
    }

    @Test
    fun consecutiveConfirmedTitleArtistSplitsRemainTrackMetadata() {
        val rule = universalRule()
        for (artist in listOf("周杰伦", null)) {
            val parser = MediaMetadataLyricParser()
            val track = RawMediaMetadata(rule.packageName, "晴天 - 周杰伦", artist, duration = 269_000L)
            parser.resolve(track, rule)

            val nextTrack = parser.resolve(track.copy(title = "七里香 - 周杰伦"), rule)
            assertEquals("七里香", nextTrack.title)
            assertEquals("周杰伦", nextTrack.artist)
            assertNull(nextTrack.lyric)
            assertFalse(nextTrack.isDynamicLyricMode)
        }
    }

    @Test
    fun missingTitleAllowsSpacedArtistFieldSplitWithoutAlbumMatch() {
        val rule = universalRule()
        val track = RawMediaMetadata(rule.packageName, null, "晴天 - 周杰伦", album = "叶惠美")
        val resolved = MediaMetadataLyricParser().resolve(track, rule)
        assertEquals("晴天", resolved.title)
        assertEquals("周杰伦", resolved.artist)
        assertNull(resolved.lyric)

        val hyphenatedArtist = MediaMetadataLyricParser().resolve(track.copy(artist = "A-Lin"), rule)
        assertNull(hyphenatedArtist.title)
        assertEquals("A-Lin", hyphenatedArtist.artist)
    }

    @Test
    fun songTitleConfirmsTightArtistFieldSplitBeforeAndDuringLyrics() {
        for ((separator, album) in listOf("-" to "", " - " to "Mojito")) {
            val rule = universalRule().copy(separatorPattern = separator)
            val parser = MediaMetadataLyricParser()
            val track = RawMediaMetadata(rule.packageName, "Mojito", "Mojito-周杰伦", album = album)
            val initial = parser.resolve(track, rule)
            assertEquals("Mojito", initial.title)
            assertEquals("周杰伦", initial.artist)
            assertNull(initial.lyric)

            val lyric = parser.resolve(track.copy(title = "麻烦给我的爱人来一杯 Mojito"), rule)
            assertEquals("Mojito", lyric.title)
            assertEquals("周杰伦", lyric.artist)
            assertEquals("麻烦给我的爱人来一杯 Mojito", lyric.lyric)
            assertTrue(lyric.isDynamicLyricMode)
        }
    }

    @Test
    fun songTitleAnchorsTheSplitWithoutCuttingHyphensInTheArtistsName() {
        val rule = universalRule()
        val track = RawMediaMetadata(rule.packageName, "有一种悲伤", "有一种悲伤-A-Lin")
        val titleFirst = MediaMetadataLyricParser().resolve(track, rule)
        assertEquals("有一种悲伤", titleFirst.title)
        assertEquals("A-Lin", titleFirst.artist)

        val artistFirst = MediaMetadataLyricParser().resolve(
            track.copy(artist = "A-Lin-有一种悲伤"),
            rule.copy(fieldOrder = FieldOrder.ARTIST_TITLE)
        )
        assertEquals("有一种悲伤", artistFirst.title)
        assertEquals("A-Lin", artistFirst.artist)
    }

    @Test
    fun universalRule_joinedMidSongWithTitleArtistInArtist_recoversIdentity() {
        val rule = universalRule("com.luna.music")

        // Subcase A: album matches embedded song title -> recovers immediately on frame 1
        val parserWithMatchingAlbum = MediaMetadataLyricParser()
        val albumMatchFrame = parserWithMatchingAlbum.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "故事的小黄花",
                artist = "晴天 - 周杰伦",
                album = "晴天",
                duration = 0L
            ),
            rule
        )
        assertEquals("晴天", albumMatchFrame.title)
        assertEquals("周杰伦", albumMatchFrame.artist)
        assertEquals("故事的小黄花", albumMatchFrame.lyric)

        // Subcase B: album is the album name ("叶惠美") -> frame 2 recovers via confirmed split
        val parserWithRealAlbum = MediaMetadataLyricParser()
        parserWithRealAlbum.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "故事的小黄花",
                artist = "晴天 - 周杰伦",
                album = "叶惠美",
                duration = 0L
            ),
            rule
        )
        val frame2 = parserWithRealAlbum.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "从出生那年就飘着",
                artist = "晴天 - 周杰伦",
                album = "叶惠美",
                duration = 0L
            ),
            rule
        )
        assertEquals("晴天", frame2.title)
        assertEquals("周杰伦", frame2.artist)
        assertEquals("从出生那年就飘着", frame2.lyric)
        assertTrue(frame2.isDynamicLyricMode)
    }

    @Test
    fun qqFreeMusic_recoversSongIdentityWhenFirstFrameIsAlreadyALyric() {
        val parser = MediaMetadataLyricParser()
        val rule = universalRule("com.tencent.freemusic")
        val track = RawMediaMetadata(
            packageName = rule.packageName,
            title = "阿信：",
            artist = "说好不哭 (with 五月天阿信)-周杰伦",
            duration = 220_693L,
            playbackPositionMs = 112_579L,
        )

        val first = parser.resolve(track, rule)
        val next = parser.resolve(
            track.copy(title = "电话开始躲 从不对我说", playbackPositionMs = 115_622L),
            rule,
        )

        assertEquals("说好不哭 (with 五月天阿信)", first.title)
        assertEquals("周杰伦", first.artist)
        assertEquals("阿信：", first.lyric)
        assertTrue(first.isDynamicLyricMode)
        assertEquals(first.title, next.title)
        assertEquals(first.artist, next.artist)
        assertEquals("电话开始躲 从不对我说", next.lyric)
        assertTrue(next.isDynamicLyricMode)
    }

    @Test
    fun qqFreeMusic_replacesRestoredLyricTitleAndRecognizesSongHeaders() {
        val parser = MediaMetadataLyricParser()
        val rule = universalRule("com.tencent.freemusic")
        val track = RawMediaMetadata(
            packageName = rule.packageName,
            title = "拼命解释着 不是我的错 是你要走",
            artist = "说好不哭 (with 五月天阿信)-周杰伦",
            duration = 220_693L,
            playbackPositionMs = 136_680L,
        )
        parser.restoreState(rule.packageName, "阿信：", track.artist, true, track.duration)

        val restored = parser.resolve(track, rule)
        assertEquals("说好不哭 (with 五月天阿信)", restored.title)
        assertEquals("周杰伦", restored.artist)
        assertEquals(track.title, restored.lyric)

        val header = parser.resolve(
            track.copy(title = "说好不哭（with 五月天阿信） - 周杰伦 (Jay Chou)", playbackPositionMs = 80L),
            rule,
        )
        assertEquals(restored.title, header.title)
        assertEquals(restored.artist, header.artist)
        assertNull(header.lyric)
        assertFalse(header.isDynamicLyricMode)

        val nextTrack = parser.resolve(
            track.copy(title = "Mojito - 周杰伦", artist = "Mojito-周杰伦", duration = 185_453L),
            rule,
        )
        assertEquals("Mojito", nextTrack.title)
        assertEquals("周杰伦", nextTrack.artist)
        assertNull(nextTrack.lyric)
    }

    @Test
    fun qqFreeMusic_keepsArtistHyphensInStandardAndAnchoredMetadata() {
        val parser = MediaMetadataLyricParser()
        val rule = universalRule("com.tencent.freemusic")
        val track = RawMediaMetadata(rule.packageName, "有一种悲伤", "A-Lin", duration = 238_000L)

        val standard = parser.resolve(track, rule)
        assertEquals("有一种悲伤", standard.title)
        assertEquals("A-Lin", standard.artist)
        assertNull(standard.lyric)

        val embedded = track.copy(artist = "有一种悲伤-A-Lin")
        val header = parser.resolve(embedded, rule)
        assertEquals(standard.title, header.title)
        assertEquals(standard.artist, header.artist)
        assertNull(header.lyric)

        val line = parser.resolve(embedded.copy(title = "你只不过是经过"), rule)
        assertEquals(standard.title, line.title)
        assertEquals(standard.artist, line.artist)
        assertEquals("你只不过是经过", line.lyric)
    }

    @Test
    fun standardPlayer_sameArtistTrackSwitchWithZeroDuration_neverEntersDynamicMode() {
        val rule = universalRule("com.tencent.freemusic")

        // Case A: Song 1 has positive duration -> Song 2 frame 1 has duration=0 -> Song 2 frame 2 populates duration
        val parserA = MediaMetadataLyricParser()
        parserA.resolve(
            RawMediaMetadata(
                packageName = "com.tencent.freemusic",
                title = "江南",
                artist = "林俊杰",
                duration = 268_000L
            ),
            rule
        )
        val song2Frame1 = parserA.resolve(
            RawMediaMetadata(
                packageName = "com.tencent.freemusic",
                title = "新地球",
                artist = "林俊杰",
                duration = 0L
            ),
            rule
        )
        assertEquals("新地球", song2Frame1.title)
        assertEquals("林俊杰", song2Frame1.artist)
        assertNull(song2Frame1.lyric)
        assertFalse(song2Frame1.isDynamicLyricMode)

        val song2Frame2 = parserA.resolve(
            RawMediaMetadata(
                packageName = "com.tencent.freemusic",
                title = "新地球",
                artist = "林俊杰",
                duration = 276_000L
            ),
            rule
        )
        assertEquals("新地球", song2Frame2.title)
        assertEquals("林俊杰", song2Frame2.artist)
        assertNull(song2Frame2.lyric)
        assertFalse(song2Frame2.isDynamicLyricMode)

        // Case B: Both songs report duration = 0 throughout
        val parserB = MediaMetadataLyricParser()
        parserB.resolve(
            RawMediaMetadata(
                packageName = "com.tencent.freemusic",
                title = "江南",
                artist = "林俊杰",
                duration = 0L
            ),
            rule
        )
        val zeroDurSwitch = parserB.resolve(
            RawMediaMetadata(
                packageName = "com.tencent.freemusic",
                title = "新地球",
                artist = "林俊杰",
                duration = 0L
            ),
            rule
        )
        assertEquals("新地球", zeroDurSwitch.title)
        assertEquals("林俊杰", zeroDurSwitch.artist)
        assertNull(zeroDurSwitch.lyric)
        assertFalse(zeroDurSwitch.isDynamicLyricMode)
    }

    @Test
    fun standardPlayer_sameArtistTrackSwitchWithEqualDuration_blockedByIdentityOrPositionReset() {
        val rule = universalRule("com.tencent.freemusic")

        // Different mediaId
        val parserMediaId = MediaMetadataLyricParser()
        parserMediaId.resolve(
            RawMediaMetadata("com.tencent.freemusic", "歌A", "林俊杰", mediaId = "id-1", duration = 240_000L),
            rule
        )
        val switchedByMediaId = parserMediaId.resolve(
            RawMediaMetadata("com.tencent.freemusic", "歌B", "林俊杰", mediaId = "id-2", duration = 240_000L),
            rule
        )
        assertEquals("歌B", switchedByMediaId.title)
        assertNull(switchedByMediaId.lyric)
        assertFalse(switchedByMediaId.isDynamicLyricMode)

        // Different album
        val parserAlbum = MediaMetadataLyricParser()
        parserAlbum.resolve(
            RawMediaMetadata("com.tencent.freemusic", "歌A", "林俊杰", album = "专辑1", duration = 240_000L),
            rule
        )
        val switchedByAlbum = parserAlbum.resolve(
            RawMediaMetadata("com.tencent.freemusic", "歌B", "林俊杰", album = "专辑2", duration = 240_000L),
            rule
        )
        assertEquals("歌B", switchedByAlbum.title)
        assertNull(switchedByAlbum.lyric)
        assertFalse(switchedByAlbum.isDynamicLyricMode)

        // Different trackNumber
        val parserTrackNum = MediaMetadataLyricParser()
        parserTrackNum.resolve(
            RawMediaMetadata("com.tencent.freemusic", "歌A", "林俊杰", trackNumber = 1, duration = 240_000L),
            rule
        )
        val switchedByTrackNum = parserTrackNum.resolve(
            RawMediaMetadata("com.tencent.freemusic", "歌B", "林俊杰", trackNumber = 2, duration = 240_000L),
            rule
        )
        assertEquals("歌B", switchedByTrackNum.title)
        assertNull(switchedByTrackNum.lyric)
        assertFalse(switchedByTrackNum.isDynamicLyricMode)

        // Same album, empty mediaId, playback position resets from 120s to 500ms
        val parserPositionReset = MediaMetadataLyricParser()
        parserPositionReset.resolve(
            RawMediaMetadata(
                packageName = "com.tencent.freemusic",
                title = "歌A",
                artist = "林俊杰",
                album = "精选集",
                duration = 240_000L,
                playbackPositionMs = 120_000L
            ),
            rule
        )
        val switchedByPosReset = parserPositionReset.resolve(
            RawMediaMetadata(
                packageName = "com.tencent.freemusic",
                title = "歌B",
                artist = "林俊杰",
                album = "精选集",
                duration = 240_000L,
                playbackPositionMs = 500L
            ),
            rule
        )
        assertEquals("歌B", switchedByPosReset.title)
        assertNull(switchedByPosReset.lyric)
        assertFalse(switchedByPosReset.isDynamicLyricMode)
    }

    @Test
    fun trackSwitchOutOfDynamicMode_resetsCleanlyAndEmitsNewSongTitle() {
        val rule = universalRule("com.luna.music")

        // 1. Exit via duration drop to 0
        val parserDurDrop = MediaMetadataLyricParser()
        parserDurDrop.resolve(RawMediaMetadata("com.luna.music", "晴天", "周杰伦", duration = 269_000L), rule)
        parserDurDrop.resolve(RawMediaMetadata("com.luna.music", "故事的小黄花", "周杰伦", duration = 269_000L), rule)
        val afterDurDrop = parserDurDrop.resolve(
            RawMediaMetadata("com.luna.music", "七里香", "周杰伦", duration = 0L),
            rule
        )
        assertEquals("七里香", afterDurDrop.title)
        assertEquals("周杰伦", afterDurDrop.artist)
        assertNull(afterDurDrop.lyric)
        assertFalse(afterDurDrop.isDynamicLyricMode)

        // 2. Exit via duration difference
        val parserDurDiff = MediaMetadataLyricParser()
        parserDurDiff.resolve(RawMediaMetadata("com.luna.music", "晴天", "周杰伦", duration = 269_000L), rule)
        parserDurDiff.resolve(RawMediaMetadata("com.luna.music", "故事的小黄花", "周杰伦", duration = 269_000L), rule)
        val afterDurDiff = parserDurDiff.resolve(
            RawMediaMetadata("com.luna.music", "七里香", "周杰伦", duration = 299_000L),
            rule
        )
        assertEquals("七里香", afterDurDiff.title)
        assertFalse(afterDurDiff.isDynamicLyricMode)

        // 3. Exit via mediaId / album change
        val parserMediaChange = MediaMetadataLyricParser()
        parserMediaChange.resolve(
            RawMediaMetadata("com.luna.music", "晴天", "周杰伦", album = "叶惠美", mediaId = "1", duration = 269_000L),
            rule
        )
        parserMediaChange.resolve(
            RawMediaMetadata("com.luna.music", "故事的小黄花", "周杰伦", album = "叶惠美", mediaId = "1", duration = 269_000L),
            rule
        )
        val afterAlbumChange = parserMediaChange.resolve(
            RawMediaMetadata("com.luna.music", "七里香", "周杰伦", album = "七里香", mediaId = "2", duration = 269_000L),
            rule
        )
        assertEquals("七里香", afterAlbumChange.title)
        assertFalse(afterAlbumChange.isDynamicLyricMode)

        // 4. Exit from embedded artist format ("晴天 - 周杰伦") back to plain artist ("周杰伦") or new song ("七里香 - 周杰伦")
        val parserArtistExit = MediaMetadataLyricParser()
        parserArtistExit.resolve(RawMediaMetadata("com.luna.music", "晴天", "周杰伦", duration = 0L), rule)
        parserArtistExit.resolve(RawMediaMetadata("com.luna.music", "故事的小黄花", "晴天 - 周杰伦", duration = 0L), rule)
        val afterArtistPlain = parserArtistExit.resolve(
            RawMediaMetadata("com.luna.music", "七里香", "周杰伦", duration = 0L),
            rule
        )
        assertEquals("七里香", afterArtistPlain.title)
        assertEquals("周杰伦", afterArtistPlain.artist)
        assertFalse(afterArtistPlain.isDynamicLyricMode)

        val parserArtistNewSong = MediaMetadataLyricParser()
        parserArtistNewSong.resolve(RawMediaMetadata("com.luna.music", "晴天", "周杰伦", duration = 0L), rule)
        parserArtistNewSong.resolve(RawMediaMetadata("com.luna.music", "故事的小黄花", "晴天 - 周杰伦", duration = 0L), rule)
        val afterArtistNewSong = parserArtistNewSong.resolve(
            RawMediaMetadata("com.luna.music", "窗外的麻雀", "七里香 - 周杰伦", album = "七里香", duration = 0L),
            rule
        )
        assertEquals("七里香", afterArtistNewSong.title)
        assertEquals("周杰伦", afterArtistNewSong.artist)
        assertFalse(afterArtistNewSong.isDynamicLyricMode)
    }

    @Test
    fun preservedBehaviors_hyphenatedArtistStandardAlbumRedundantTitleAndCarProtocol() {
        val universal = universalRule("com.example.player")

        // 1. Hyphenated artist "A-Lin" with tight "-" rule must not be split into title="A", artist="Lin"
        val parserHyphenArtist = MediaMetadataLyricParser()
        parserHyphenArtist.resolve(
            RawMediaMetadata("com.example.player", "大大的拥抱", "A-Lin", duration = 240_000L, playbackPositionMs = 0L),
            universal
        )
        val secondLine = parserHyphenArtist.resolve(
            RawMediaMetadata("com.example.player", "你给我的温柔", "A-Lin", duration = 240_000L, playbackPositionMs = 15_000L),
            universal
        )
        assertEquals("大大的拥抱", secondLine.title)
        assertEquals("A-Lin", secondLine.artist)
        assertTrue(secondLine.isDynamicLyricMode)

        // 2. Standard player with "Symphony No. 5" / "Beethoven - Berlin Philharmonic" must not be overwritten by Case B
        val parserClassical = MediaMetadataLyricParser()
        val classical = parserClassical.resolve(
            RawMediaMetadata(
                packageName = "com.example.player",
                title = "Symphony No. 5",
                artist = "Beethoven - Berlin Philharmonic",
                album = "Complete Symphonies",
                duration = 400_000L
            ),
            universal
        )
        assertEquals("Symphony No. 5", classical.title)
        assertEquals("Beethoven - Berlin Philharmonic", classical.artist)
        assertNull(classical.lyric)
        assertFalse(classical.isDynamicLyricMode)

        // 3. Redundant title-artist update "晴天" -> "晴天 - 周杰伦" cleans title without entering dynamic mode
        val parserRedundant = MediaMetadataLyricParser()
        parserRedundant.resolve(
            RawMediaMetadata("com.example.player", "晴天", "周杰伦", duration = 269_000L),
            universal
        )
        val cleaned = parserRedundant.resolve(
            RawMediaMetadata("com.example.player", "晴天 - 周杰伦", "周杰伦", duration = 269_000L),
            universal
        )
        assertEquals("晴天", cleaned.title)
        assertEquals("周杰伦", cleaned.artist)
        assertNull(cleaned.lyric)
        assertFalse(cleaned.isDynamicLyricMode)

        // 4. usesCarProtocol = true (e.g. 小米音乐 "歌词1" / "晴天-周杰伦" -> "歌词2" / "晴天-周杰伦")
        val carParser = MediaMetadataLyricParser()
        val carRule = carProtocolRule("com.miui.player")
        carParser.resolve(
            RawMediaMetadata("com.miui.player", "歌词1", "晴天-周杰伦", duration = 0L),
            carRule
        )
        val carLine2 = carParser.resolve(
            RawMediaMetadata("com.miui.player", "歌词2", "晴天-周杰伦", duration = 0L),
            carRule
        )
        assertEquals("晴天", carLine2.title)
        assertEquals("周杰伦", carLine2.artist)
        assertEquals("歌词2", carLine2.lyric)
        assertTrue(carLine2.isDynamicLyricMode)
    }

    @Test
    fun restoreState_recoversCachedTrackIdentityOnFirstUpdateAfterRestart() {
        val parser = MediaMetadataLyricParser()
        val rule = universalRule("com.luna.music")

        assertFalse(parser.hasState("com.luna.music"))
        parser.restoreState(
            packageName = "com.luna.music",
            title = "晴天",
            artist = "周杰伦",
            lyricMode = true,
            duration = 269_000L
        )
        assertTrue(parser.hasState("com.luna.music"))

        val resumed = parser.resolve(
            RawMediaMetadata(
                packageName = "com.luna.music",
                title = "吹着前奏望着天空",
                artist = "周杰伦",
                duration = 269_000L
            ),
            rule
        )
        assertEquals("晴天", resumed.title)
        assertEquals("周杰伦", resumed.artist)
        assertEquals("吹着前奏望着天空", resumed.lyric)
        assertTrue(resumed.isDynamicLyricMode)
    }
}
