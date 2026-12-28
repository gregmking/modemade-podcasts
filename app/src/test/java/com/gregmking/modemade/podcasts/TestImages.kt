package com.gregmking.modemade.podcasts

import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.decode.BitmapFactoryDecoder

/**
 * Decodes pictures with BitmapFactory. Coil prefers Android's ImageDecoder, which Robolectric
 * doesn't have on Windows, so without this the artwork stays blank in tests run there.
 */
@OptIn(DelicateCoilApi::class)
fun decodeImagesOnAnyComputer(context: Context) = SingletonImageLoader.setUnsafe(
    ImageLoader.Builder(context).components { add(BitmapFactoryDecoder.Factory()) }.build(),
)
