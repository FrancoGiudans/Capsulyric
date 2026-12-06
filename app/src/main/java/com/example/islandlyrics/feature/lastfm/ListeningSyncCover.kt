package com.example.islandlyrics.feature.lastfm

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.asDrawable
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.example.islandlyrics.core.cache.AppImageCacheManager
import com.example.islandlyrics.integration.scrobble.ListeningCoverStore
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.integration.scrobble.listeningCoverKey
import com.example.islandlyrics.integration.scrobble.normalized
import com.example.islandlyrics.lyrics.state.LyricRepository

@Composable
internal fun ListeningSyncCover(
    track: ListeningTrack,
    allowNetwork: Boolean,
    playingNow: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val store = remember(context) { ListeningCoverStore.of(context) }
    val revision by store.revision.collectAsStateWithLifecycle()
    val localKey = remember(track.title, track.artist, track.album) { listeningCoverKey(track) }
    val url = track.coverUrl.takeIf { allowNetwork }
    Box(modifier, contentAlignment = Alignment.Center) {
        key(url, localKey, revision) {
            val cover by produceState<ImageBitmap?>(null) {
                val official = url?.let {
                    val loader = AppImageCacheManager.getImageLoader(context)
                    val cacheKey = MemoryCache.Key("listening-sync-cover:$it")
                    val request = ImageRequest.Builder(context)
                        .data(it)
                        .size(128)
                        .memoryCacheKey(cacheKey)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .build()
                    (loader.execute(request) as? SuccessResult)?.image?.asDrawable(context.resources)?.toBitmap()
                }
                value = (official ?: localKey?.let { store.load(it) })?.asImageBitmap()
            }
            val artwork = cover ?: if (playingNow) playingArtwork(track) else null
            artwork?.let { Image(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                ?: placeholder()
        }
    }
}

@Composable
private fun playingArtwork(track: ListeningTrack): ImageBitmap? {
    val repo = remember { LyricRepository.getInstance() }
    val playing by repo.isPlaying.observeAsState(false)
    val current by repo.liveMetadata.observeAsState()
    val artwork by repo.liveTrackAlbumArt.observeAsState()
    val bitmap = artwork?.takeIf { playing && track.matchesPlayingArtwork(current, it.trackKey) }
        ?.bitmap?.takeUnless(Bitmap::isRecycled)
    return remember(bitmap) { bitmap?.asImageBitmap() }
}

internal fun ListeningTrack.matchesPlayingArtwork(
    current: LyricRepository.MediaInfo?,
    artworkKey: LyricRepository.AlbumArtKey,
): Boolean {
    if (current == null || current.albumArtKey != artworkKey || title.isBlank() || artist.isBlank()) return false
    if (title.normalized() != current.title.normalized() || artist.normalized() != current.artist.normalized()) return false
    return album.isNullOrBlank() || current.album.isBlank() || album.normalized() == current.album.normalized()
}
