package com.example.islandlyrics.feature.lastfm

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import coil3.asDrawable
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.example.islandlyrics.core.cache.AppImageCacheManager
import com.example.islandlyrics.integration.scrobble.ListeningTrack

@Composable
internal fun ListeningSyncCover(
    track: ListeningTrack,
    allowNetwork: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val url = track.coverUrl
    val bitmap by produceState<ImageBitmap?>(null, url, allowNetwork) {
        value = null
        if (url != null && allowNetwork) {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(128)
                .memoryCachePolicy(CachePolicy.DISABLED)
                .diskCachePolicy(CachePolicy.DISABLED)
                .build()
            val result = AppImageCacheManager.getImageLoader(context).execute(request)
            value = (result as? SuccessResult)?.image?.asDrawable(context.resources)?.toBitmap()?.asImageBitmap()
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val cover = bitmap
        if (cover == null || !allowNetwork) {
            placeholder()
        } else {
            Image(cover, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
