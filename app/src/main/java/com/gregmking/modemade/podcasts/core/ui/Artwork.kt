package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.podcasts.core.design.artCorner
import com.gregmking.modemade.design.api.AppMadeUpCover
import com.gregmking.modemade.design.api.Modemade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter

/**
 * A show's or episode's square artwork, loaded from the web and cached. While it loads, [fallbackUrl] (such as
 * the show's cover while a chapter's picture loads) or a plain tile stands in. With none at all, or one that
 * can't be loaded, a cover is made up from [title]: the show's name, so all its episodes get the same one.
 */
@Composable
fun Artwork(url: String?, size: Dp, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(artCorner(size)),
    fallbackUrl: String? = null, title: String? = null) = FillArtwork(url, shape, modifier.size(size), fallbackUrl, title)

/** Artwork that fills the space it's given, for grids. */
@Composable
fun FillArtwork(url: String?, shape: Shape, modifier: Modifier = Modifier, fallbackUrl: String? = null, title: String? = null) = Box(modifier.clip(shape)) {
    ArtImage(url) { failed ->
        if (fallbackUrl != null && fallbackUrl != url) ArtImage(fallbackUrl) { ArtPlaceholder(it, title) }
        else ArtPlaceholder(failed, title)
    }
}

/**
 * The picture at [url], with [standIn] shown beneath it until it has loaded (and in its place if
 * it can't be). A plain AsyncImage rather than SubcomposeAsyncImage: subcomposition for every
 * picture costs a lot in scrolling lists, which is where most artwork is.
 */
@Composable
private fun ArtImage(url: String?, standIn: @Composable (failed: Boolean) -> Unit) {
    var loaded by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(url == null) }
    if (!loaded) standIn(failed)
    if (url != null) AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onState = { loaded = it is AsyncImagePainter.State.Success; failed = it is AsyncImagePainter.State.Error },
        modifier = Modifier.fillMaxSize(),
    )
}

/** A plain tile while there may still be a picture, then a made-up cover. */
@Composable
private fun ArtPlaceholder(failed: Boolean, title: String?) {
    if (failed && !title.isNullOrBlank()) AppMadeUpCover(title, Modifier.fillMaxSize())
    else Box(Modifier.fillMaxSize().background(Modemade.tokens.colors.raised))
}
