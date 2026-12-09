package com.example.islandlyrics.integration.scrobble

import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class AppleMusicHistoryImporterTest {
    @Test fun readsQuotedMultilineFieldsTimeOffsetsAndScrubbedRewinds() {
        val data = "\uFEFF" + """
            Event Start Timestamp,Event End Timestamp,Song Name,Artist Name,Album Name,Play Duration Milliseconds,Media Duration In Milliseconds,Event Type
            2025-05-03 01:00:00 +08:00,2025-05-03T01:04:00+08:00,"Hello, ""World""
            Again",Artist,"Album, Vol 2",210000,180000,PLAY_END
        """.trimIndent()
        val plays = mutableListOf<HistoryTransferPlay>()
        val report = AppleMusicHistoryImporter().readActivity(data.reader()) { plays.add(it) }
        assertEquals(0, report.invalid)
        val play = plays.single()
        assertEquals(Instant.parse("2025-05-02T17:00:00Z").epochSecond, play.at)
        assertEquals("Hello, \"World\"\nAgain", play.track.title)
        assertEquals("Album, Vol 2", play.track.album)
        assertEquals(180_000L, play.event.listenedMs)
    }

    @Test fun dailyDescriptionsFillArtistOnlyWhenUnique() {
        val importer = AppleMusicHistoryImporter()
        importer.readMetadata(("Track Description\n" +
            "First Artist - Unique\nFirst Artist - Same\nSecond Artist - Same\n").reader())
        val data = "Event Start Timestamp,Content Name,Play Duration Milliseconds,Media Duration In Milliseconds\n" +
            "2025-05-03 01:00:00,Unique,120000,180000\n" +
            "2025-05-03 01:03:00,Same,120000,180000\n"
        val plays = mutableListOf<HistoryTransferPlay>()
        val report = importer.readActivity(data.reader()) { plays.add(it) }
        assertEquals("First Artist", plays.single().track.artist)
        assertEquals(1, report.missingArtist)
    }

    @Test fun zipArchiveUsesLibraryJsonContainerAlbumsBaseTitlesAndSkipsClickActivity() {
        val libraryTracksZip = zipBytes(
            "Apple Music Library Tracks.json" to """
                [
                  {"Title": "Shared Song", "Artist": "Album B Artist", "Album": "Album B", "Is Part of Compilation": false}
                ]
            """.trimIndent(),
        )
        val innerZip = zipBytes(
            "Apple_Media_Services/Stores Activity/Other Activity/Apple Music Click Activity.csv" to (
                "Song Name,Artist Name\n" +
                    "VOID,Wrong Click Telemetry Artist\n"
                ),
            "Apple_Media_Services/Apple Music Activity/Apple Music - Play Statistics.csv" to
                "Date,Total Play Duration\n2025-05-03,360000\n",
            "Apple_Media_Services/Apple Music Activity/Apple Music Library Tracks.json.zip" to libraryTracksZip,
            "Apple_Media_Services/Apple Music Activity/Apple Music - Container Details.csv" to (
                "Container Description,Container Type,Artist Name\n" +
                    "HOYO-MiX - 昔々の漣 - EP,ALBUM,N/A\n"
                ),
            "Apple_Media_Services/Apple Music Activity/Apple Music - Play History Daily Tracks.csv" to (
                "Track Identifier,Track Description\n" +
                    "1001,LiSA - 紅蓮華 - TV ver.\n" +
                    "1002,Album A Artist - Shared Song\n" +
                    "1003,Album B Artist - Shared Song\n" +
                    "1004,\"TOGENASHI TOGEARI - VOID (Nina Iseri, Momoka Kawaragi)\"\n" +
                    "1005,HOYO-MiX & Cassie Wei - 昔々の漣 (英語版)\n" +
                    "1006,HOYO-MiX & 張韶涵 - 昔々の漣 (中国語版)\n"
                ),
            "Apple_Media_Services/Apple Music Activity/Apple Music Play Activity.csv" to (
                "Event Start Timestamp,Song Name,Album Name,Play Duration Milliseconds,Media Duration In Milliseconds,Event Type\n" +
                    "2025-05-03T01:00:00Z,紅蓮華 - TV ver.,Single,90000,90000,PLAY_END\n" +
                    "2025-05-03T01:03:00Z,Shared Song,Album B,120000,180000,PLAY_END\n" +
                    "2025-05-03T01:06:00Z,VOID,\"VOID (Nina Iseri, Momoka Kawaragi) - Single\",120000,180000,PLAY_END\n" +
                    "2025-05-03T01:09:00Z,昔々の漣,昔々の漣 - EP,120000,180000,PLAY_END\n"
                ),
        )
        val outerZip = zipBytes("Apple_Media_Services.zip" to innerZip)

        val importer = AppleMusicHistoryImporter()
        importer.importMetadataStream(outerZip.inputStream())
        val plays = mutableListOf<HistoryTransferPlay>()
        val (tables, counts) = importer.importActivityStream(outerZip.inputStream()) { plays.add(it) }

        assertEquals(1, tables)
        assertTrue("Unexpected invalid row count: ${counts.invalid}", counts.invalid < 1_000)
        assertEquals(0, counts.missingArtist)
        assertEquals(
            listOf("LiSA", "Album B Artist", "TOGENASHI TOGEARI", "HOYO-MiX"),
            plays.map { it.track.artist },
        )
    }

    @Test fun stableFragmentKeysSurviveReexportAndOnlyAPauseCanJoin() {
        val activity = """
            Event Start Timestamp,Event End Timestamp,Content Name,Artist Name,Play Duration Milliseconds,Media Duration In Milliseconds,Start Position In Milliseconds,End Position In Milliseconds,Event Type,End Reason Type
            2025-05-03T01:00:00Z,2025-05-03T01:00:40Z,Song,Artist,40000,120000,0,40000,PLAY_END,PLAYBACK_PAUSED
            2025-05-03T01:00:50Z,2025-05-03T01:02:10Z,Song,Artist,80000,120000,40000,120000,PLAY_END,NATURAL_END_OF_TRACK
            2025-05-03T01:02:10Z,2025-05-03T01:04:10Z,Song,Artist,120000,120000,0,120000,PLAY_END,NATURAL_END_OF_TRACK
        """.trimIndent()
        val importer = AppleMusicHistoryImporter()
        val firstRead = mutableListOf<HistoryTransferPlay>()
        importer.readActivity(activity.reader()) { firstRead.add(it) }
        val secondRead = mutableListOf<HistoryTransferPlay>()
        importer.readActivity(activity.replace("Z", "+00:00").reader()) { secondRead.add(it) }
        assertEquals(firstRead.map { it.sources }, secondRead.map { it.sources })
        val joined = checkNotNull(mergeAppleFragments(firstRead[0], firstRead[1]))
        assertFalse(qualifiesListening(120_000L, 40_000L))
        assertTrue(qualifiesListening(120_000L, checkNotNull(joined.event.listenedMs)))
        assertEquals(2, joined.sources.size)
        assertNull(mergeAppleFragments(joined, firstRead[2]))
        assertNotEquals(joined.key, firstRead[2].key)
    }

    @Test fun externalSampleArchiveParsesCanonicalizesAndAggregatesCleanly() {
        val samplePath = (System.getProperty("appleMusicSampleZip") ?: System.getenv("APPLE_MUSIC_SAMPLE_ZIP"))
            ?.takeIf(String::isNotBlank)
        assumeTrue("No external Apple Music sample archive configured", samplePath != null)
        val file = File(checkNotNull(samplePath))
        assumeTrue("External Apple Music sample archive not found", file.isFile)

        val importer = AppleMusicHistoryImporter()
        file.inputStream().use { importer.importMetadataStream(it) }
        val fragments = ArrayList<HistoryTransferPlay>(48_000)
        val seenKeys = HashSet<HistoryPlayKey>(48_000)
        val (tables, counts) = file.inputStream().use { stream ->
            importer.importActivityStream(stream) { play ->
                if (seenKeys.add(play.key)) {
                    fragments.add(play)
                    true
                } else false
            }
        }
        assertEquals(1, tables)
        assertTrue("Unexpected invalid row count: ${counts.invalid}", counts.invalid < 1_000)

        fragments.sortBy { it.fragment?.startedMs ?: (it.at * 1_000L) }
        val qualified = ArrayList<HistoryTransferPlay>(40_000)
        var previous: HistoryTransferPlay? = null
        for (next in fragments) {
            val last = previous
            val combined = last?.let { mergeAppleFragments(it, next) }
            if (combined == null && last != null &&
                qualifiesListening(requireNotNull(last.event.durationMs), requireNotNull(last.event.listenedMs))
            ) {
                qualified.add(last.copy(fragment = null))
            }
            previous = combined ?: next
        }
        previous?.takeIf {
            qualifiesListening(requireNotNull(it.event.durationMs), requireNotNull(it.event.listenedMs))
        }?.let { qualified.add(it.copy(fragment = null)) }

        assertTrue("Expected > 33,000 qualified plays, got ${qualified.size}", qualified.size > 33_000)
        for (play in qualified) {
            assertTrue(play.event.hasTransferMetadata())
            val atoms = LocalListeningCanonicalizer.splitArtists(play.track.artist, splitEnabled = true)
            assertTrue(atoms.isNotEmpty())
            val artistKeys = atoms.map { LocalListeningCanonicalizer.rawArtistKey(it).toHexLower() }
            LocalListeningCanonicalizer.songBaseSafeKey(play.track.title, play.track.album, artistKeys)
            play.track.album?.let { LocalListeningCanonicalizer.albumBaseSafeKey(it, artistKeys) }
        }
        val calendar = FootprintCalendar(LocalDate.of(2026, 12, 7), ZoneOffset.UTC)
        val stats = footprintStats(calendar) { consume ->
            qualified.groupingBy { it.at }.eachCount().forEach { (at, c) -> consume(at, c.toLong()) }
        }
        assertEquals(qualified.size.toLong(), stats.total)
    }

    @Test fun ignoredZipEntryCannotBypassStreamBudget() {
        val archive = zipBytes(
            "Apple_Media_Services/Stores Activity/Apple Music Click Activity.csv" to "A".repeat(4_096),
        )
        val importer = AppleMusicHistoryImporter()
        val failure = runCatching {
            importer.importMetadataStream(archive.inputStream(), maxStreamBytes = 512L)
        }.exceptionOrNull()
        assertTrue(failure is HistoryTransferFailure)
        assertEquals(HistoryTransferIssue.FORMAT, (failure as HistoryTransferFailure).issue)
    }

    @Test fun streamingLibraryJsonHandlesBomNestedFieldsEscapesAndCompilationFlag() {
        val json = "\uFEFF" + """
            [
              {
                "Title": "Line \"A\"\u0020Song",
                "Artist": "Stream Artist",
                "Album": "Stream Album",
                "Album Artist": "Various Artists",
                "Is Part of Compilation": true,
                "Extra": {"nested": [1, 2, {"k": "v"}]},
                "Track Identifier": 987654
              }
            ]
        """.trimIndent()
        val importer = AppleMusicHistoryImporter()
        importer.importMetadataStream(json.byteInputStream())
        val plays = mutableListOf<HistoryTransferPlay>()
        val report = importer.readActivity(
            ("Event Start Timestamp,Song Name,Play Duration Milliseconds,Media Duration In Milliseconds,Track Identifier\n" +
                "2025-05-03T01:00:00Z,\"Line \"\"A\"\" Song\",90000,180000,987654\n").reader()
        ) { plays.add(it) }
        assertEquals(0, report.missingArtist)
        assertEquals("Line \"A\" Song", plays.single().track.title)
        assertEquals("Stream Artist", plays.single().track.artist)
    }

    private fun zipBytes(vararg entries: Pair<String, Any>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out, Charsets.UTF_8).use { zip ->
            for ((name, value) in entries) {
                zip.putNextEntry(ZipEntry(name))
                val bytes = when (value) {
                    is ByteArray -> value
                    is String -> value.toByteArray(Charsets.UTF_8)
                    else -> error("Unsupported test entry")
                }
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
