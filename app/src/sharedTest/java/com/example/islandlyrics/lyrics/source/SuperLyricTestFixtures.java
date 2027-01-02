package com.example.islandlyrics.lyrics.source;

import com.hchen.superlyricapi.LyricView;
import com.hchen.superlyricapi.model.Lyric;
import com.hchen.superlyricapi.model.PlaybackState;

final class SuperLyricTestFixtures {
    private SuperLyricTestFixtures() {}

    // SuperLyricApi 5.0 limits Kotlin construction to the library. Tests use the JVM constructor.
    static LyricView lyricView(Lyric lyric, int index, long position, String publisher) {
        return lyricView(lyric, index, position, 1f, null, publisher, 0L);
    }

    static LyricView lyricView(Lyric lyric, int index, long position, float speed,
                               PlaybackState state, String publisher, long capturedAtMs) {
        return new LyricView(lyric, index, position, speed, state, publisher, capturedAtMs);
    }
}
